import logging
import os
from collections import defaultdict
from typing import Dict, List, Optional
import httpx
import jwt
from fastapi import Depends, FastAPI, status
from fastapi.middleware.cors import CORSMiddleware
from fastapi.security import HTTPAuthorizationCredentials, HTTPBearer
from sqlalchemy import func
from sqlalchemy.orm import Session
from .database import Base, engine, get_db
from .models import ContentView
from .schemas import (
    BatchViewsRequest,
    BatchViewsResponse,
    ContentAnalyticsResponse,
    UserDashboardResponse,
    ViewRecordResponse,
)

logging.basicConfig(level=logging.INFO)
logger = logging.getLogger("analytics-service")

Base.metadata.create_all(bind=engine)

JWT_SECRET = os.getenv("JWT_SECRET", "apexdex-dev-secret-key-2026")
JWT_ALGORITHM = "HS256"
CONTENT_SERVICE_URL = os.getenv("CONTENT_SERVICE_URL", "http://content-service:8002")
SOCIAL_SERVICE_URL = os.getenv("SOCIAL_SERVICE_URL", "http://social-service:8003")

bearer_scheme = HTTPBearer(auto_error=False)

app = FastAPI(title="ApexDex Analytics Service", version="1.0.0")

app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],
    allow_credentials=True,
    allow_methods=["*"],
    allow_headers=["*"],
)


def _get_optional_viewer_id(
    credentials: Optional[HTTPAuthorizationCredentials] = Depends(bearer_scheme),
) -> Optional[int]:
    if credentials is None or not credentials.credentials:
        return None
    try:
        payload = jwt.decode(credentials.credentials, JWT_SECRET, algorithms=[JWT_ALGORITHM])
        return int(payload["sub"])
    except Exception:
        return None


@app.get("/health")
def health():
    return {"status": "ok", "service": "analytics-service"}


@app.post("/analytics/views/summary", response_model=BatchViewsResponse)
def batch_views_summary(payload: BatchViewsRequest, db: Session = Depends(get_db)):
    ids = list(set(payload.content_ids))
    if not ids:
        return BatchViewsResponse(views_by_content={})
    rows = (
        db.query(ContentView.content_id, func.count(ContentView.id))
        .filter(ContentView.content_id.in_(ids))
        .group_by(ContentView.content_id)
        .all()
    )
    counts = {cid: 0 for cid in ids}
    for cid, cnt in rows:
        counts[int(cid)] = int(cnt)
    return BatchViewsResponse(views_by_content=counts)


@app.post("/analytics/views/{content_id}", response_model=ViewRecordResponse, status_code=status.HTTP_201_CREATED)
def record_view(
    content_id: int,
    viewer_id: Optional[int] = Depends(_get_optional_viewer_id),
    db: Session = Depends(get_db),
):
    db.add(ContentView(content_id=content_id, viewer_user_id=viewer_id))
    db.commit()
    total_views = db.query(ContentView).filter(ContentView.content_id == content_id).count()
    return ViewRecordResponse(content_id=content_id, views_count=total_views)


@app.get("/analytics/contents/{content_id}", response_model=ContentAnalyticsResponse)
async def get_content_analytics(content_id: int, db: Session = Depends(get_db)):
    views_count = db.query(ContentView).filter(ContentView.content_id == content_id).count()
    degraded: List[str] = []

    likes_count = 0
    comments_count = 0
    ratings_count = 0
    avg_rating = 0.0
    rating_histogram = {str(i): 0 for i in range(6)}

    try:
        async with httpx.AsyncClient(timeout=2.5) as client:
            resp = await client.post(
                f"{SOCIAL_SERVICE_URL}/stats/contents/summary",
                json={"content_ids": [content_id]},
            )
            resp.raise_for_status()
            data = resp.json()
            entry = data.get("per_content", {}).get(str(content_id), {})
            likes_count = int(entry.get("likes_count", 0))
            comments_count = int(entry.get("comments_count", 0))
            ratings_count = int(entry.get("ratings_count", 0))
            avg_rating = float(entry.get("avg_rating", 0.0))
            rating_histogram = data.get("rating_histogram", rating_histogram)
    except Exception as exc:
        logger.warning("Graceful degradation: social-service indisponível (%s)", exc)
        degraded.append("social-service")

    return ContentAnalyticsResponse(
        content_id=content_id,
        views_count=views_count,
        likes_count=likes_count,
        comments_count=comments_count,
        ratings_count=ratings_count,
        avg_rating=avg_rating,
        rating_histogram=rating_histogram,
        degraded_services=degraded,
    )


@app.get("/analytics/users/{user_id}/dashboard", response_model=UserDashboardResponse)
async def get_user_dashboard(user_id: int, db: Session = Depends(get_db)):
    degraded: List[str] = []
    contents: List[dict] = []

    try:
        async with httpx.AsyncClient(timeout=2.5) as client:
            c_resp = await client.get(
                f"{CONTENT_SERVICE_URL}/contents",
                params={"user_id": user_id, "limit": 200, "enrich": "false"},
            )
            c_resp.raise_for_status()
            contents = c_resp.json().get("items", [])
    except Exception as exc:
        logger.warning("Graceful degradation: content-service indisponível (%s)", exc)
        degraded.append("content-service")

    content_ids = [int(c["id"]) for c in contents]
    total_contents = len(contents)
    total_distance_km = round(sum(float(c.get("distance_km") or 0.0) for c in contents), 2)

    pokedex_by_rarity: Dict[str, int] = {
        "COMMON": 0,
        "RARE": 0,
        "EPIC": 0,
        "LEGENDARY": 0,
    }
    contents_by_category: Dict[str, int] = {
        "ROAD_TRIP": 0,
        "CAR_SPOTTING": 0,
        "MOTO_SPOTTING": 0,
        "SCENIC_SPOT": 0,
    }

    for c in contents:
        cat = str(c.get("category") or "")
        if cat in contents_by_category:
            contents_by_category[cat] += 1
        rarity = c.get("rarity")
        if rarity and str(rarity) in pokedex_by_rarity:
            pokedex_by_rarity[str(rarity)] += 1

    total_views = 0
    if content_ids:
        total_views = db.query(ContentView).filter(ContentView.content_id.in_(content_ids)).count()

    total_comments = 0
    total_likes = 0
    total_ratings = 0
    avg_rating = 0.0
    rating_histogram = {str(i): 0 for i in range(6)}

    if content_ids:
        try:
            async with httpx.AsyncClient(timeout=2.5) as client:
                s_resp = await client.post(
                    f"{SOCIAL_SERVICE_URL}/stats/contents/summary",
                    json={"content_ids": content_ids},
                )
                s_resp.raise_for_status()
                s_data = s_resp.json()
                total_likes = int(s_data.get("total_likes", 0))
                total_comments = int(s_data.get("total_comments", 0))
                total_ratings = int(s_data.get("total_ratings", 0))
                avg_rating = float(s_data.get("avg_rating", 0.0))
                raw_hist = s_data.get("rating_histogram", {})
                for star in range(6):
                    rating_histogram[str(star)] = int(raw_hist.get(str(star), 0))
        except Exception as exc:
            logger.warning("Graceful degradation: social-service indisponível (%s)", exc)
            degraded.append("social-service")

    return UserDashboardResponse(
        user_id=user_id,
        total_contents=total_contents,
        total_views=total_views,
        total_comments=total_comments,
        total_likes=total_likes,
        avg_rating=avg_rating,
        total_ratings=total_ratings,
        rating_histogram=rating_histogram,
        total_distance_km=total_distance_km,
        pokedex_by_rarity=pokedex_by_rarity,
        contents_by_category=contents_by_category,
        degraded_services=degraded,
    )
