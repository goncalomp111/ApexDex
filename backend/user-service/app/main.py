import json
import logging
import os
import shutil
import uuid
from pathlib import Path
from typing import List, Optional
import httpx
from fastapi import Depends, FastAPI, File, HTTPException, Query, UploadFile, status
from fastapi.middleware.cors import CORSMiddleware
from fastapi.staticfiles import StaticFiles
from sqlalchemy import inspect, or_, text
from sqlalchemy.orm import Session
from .auth import (
    create_access_token,
    get_current_user,
    get_optional_user,
    hash_password,
    verify_password,
)
from .database import Base, engine, get_db
from .models import Follow, User
from .schemas import (
    AuthResponse,
    FollowActionResponse,
    InterestsUpdateRequest,
    UserLoginRequest,
    UserProfileUpdateRequest,
    UserPublicResponse,
    UserRegisterRequest,
    UserSummary,
)

logging.basicConfig(level=logging.INFO)
logger = logging.getLogger("user-service")

Base.metadata.create_all(bind=engine)


def _ensure_user_columns() -> None:
    inspector = inspect(engine)
    if "users" not in inspector.get_table_names():
        return
    existing = {col["name"] for col in inspector.get_columns("users")}
    with engine.begin() as conn:
        if "cover_url" not in existing:
            conn.execute(text("ALTER TABLE users ADD COLUMN cover_url VARCHAR(255)"))


_ensure_user_columns()

USER_UPLOAD_DIR = Path(os.getenv("USER_UPLOAD_DIR", "/app/data/uploads"))
USER_UPLOAD_DIR.mkdir(parents=True, exist_ok=True)
ALLOWED_IMAGE_EXTENSIONS = {".jpg", ".jpeg", ".png", ".webp"}

NOTIFICATION_SERVICE_URL = os.getenv("NOTIFICATION_SERVICE_URL", "http://notification-service:8005")

app = FastAPI(title="ApexDex User Service", version="1.0.0")

app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],
    allow_credentials=True,
    allow_methods=["*"],
    allow_headers=["*"],
)

app.mount("/user-uploads", StaticFiles(directory=str(USER_UPLOAD_DIR)), name="user-uploads")


def _parse_interests(raw: Optional[str]) -> List[str]:
    if not raw:
        return []
    try:
        data = json.loads(raw)
        return [str(x) for x in data] if isinstance(data, list) else []
    except json.JSONDecodeError:
        return []


def _to_user_public(
    user: User,
    db: Session,
    include_email: bool = False,
    viewer_id: Optional[int] = None,
) -> UserPublicResponse:
    followers_count = db.query(Follow).filter(Follow.following_id == user.id).count()
    following_count = db.query(Follow).filter(Follow.follower_id == user.id).count()
    is_following: Optional[bool] = None
    if viewer_id is not None and viewer_id != user.id:
        is_following = (
            db.query(Follow)
            .filter(Follow.follower_id == viewer_id, Follow.following_id == user.id)
            .first()
            is not None
        )
    return UserPublicResponse(
        id=user.id,
        username=user.username,
        email=user.email if include_email else None,
        full_name=user.full_name,
        bio=user.bio,
        avatar_url=user.avatar_url,
        cover_url=user.cover_url,
        interests=_parse_interests(user.interests_json),
        followers_count=followers_count,
        following_count=following_count,
        is_following=is_following,
        created_at=user.created_at,
    )


def _to_user_summary(user: User, db: Session) -> UserSummary:
    followers_count = db.query(Follow).filter(Follow.following_id == user.id).count()
    following_count = db.query(Follow).filter(Follow.follower_id == user.id).count()
    return UserSummary(
        id=user.id,
        username=user.username,
        full_name=user.full_name,
        bio=user.bio,
        avatar_url=user.avatar_url,
        cover_url=user.cover_url,
        interests=_parse_interests(user.interests_json),
        followers_count=followers_count,
        following_count=following_count,
    )


async def _send_follow_notification(target_user_id: int, actor: User) -> None:
    try:
        async with httpx.AsyncClient(timeout=2.0) as client:
            await client.post(
                f"{NOTIFICATION_SERVICE_URL}/notifications",
                json={
                    "user_id": target_user_id,
                    "actor_id": actor.id,
                    "actor_username": actor.username,
                    "type": "FOLLOW",
                    "title": "Novo seguidor",
                    "message": f"{actor.username} começou a seguir-te.",
                    "reference_id": actor.id,
                },
            )
    except Exception as exc:
        logger.warning("Graceful degradation: falha ao notificar follow (%s)", exc)


@app.get("/health")
def health():
    return {"status": "ok", "service": "user-service"}


@app.post("/auth/register", response_model=AuthResponse, status_code=status.HTTP_201_CREATED)
def register(payload: UserRegisterRequest, db: Session = Depends(get_db)):
    existing = (
        db.query(User)
        .filter(or_(User.username == payload.username, User.email == payload.email))
        .first()
    )
    if existing:
        raise HTTPException(
            status_code=status.HTTP_409_CONFLICT,
            detail="Username ou email já registado.",
        )

    user = User(
        username=payload.username.strip(),
        email=payload.email.strip().lower(),
        password_hash=hash_password(payload.password),
        full_name=payload.full_name,
        bio=payload.bio,
        avatar_url=payload.avatar_url,
        interests_json=json.dumps(payload.interests),
    )
    db.add(user)
    db.commit()
    db.refresh(user)

    token = create_access_token(user.id, user.username)
    return AuthResponse(
        access_token=token,
        user=_to_user_public(user, db, include_email=True),
    )


@app.post("/auth/login", response_model=AuthResponse)
def login(payload: UserLoginRequest, db: Session = Depends(get_db)):
    identifier = payload.username.strip()
    user = (
        db.query(User)
        .filter(or_(User.username == identifier, User.email == identifier.lower()))
        .first()
    )
    if not user or not verify_password(payload.password, user.password_hash):
        raise HTTPException(
            status_code=status.HTTP_401_UNAUTHORIZED,
            detail="Credenciais inválidas.",
        )

    token = create_access_token(user.id, user.username)
    return AuthResponse(
        access_token=token,
        user=_to_user_public(user, db, include_email=True),
    )


@app.get("/users/me", response_model=UserPublicResponse)
def get_me(current_user: User = Depends(get_current_user), db: Session = Depends(get_db)):
    return _to_user_public(current_user, db, include_email=True)


@app.put("/users/me", response_model=UserPublicResponse)
def update_profile(
    payload: UserProfileUpdateRequest,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    fields_set = payload.model_fields_set
    if "full_name" in fields_set:
        cleaned_name = (payload.full_name or "").strip()
        current_user.full_name = cleaned_name if cleaned_name else None
    if "bio" in fields_set:
        cleaned_bio = (payload.bio or "").strip()
        current_user.bio = cleaned_bio if cleaned_bio else None
    if "avatar_url" in fields_set:
        cleaned_avatar = (payload.avatar_url or "").strip()
        current_user.avatar_url = cleaned_avatar if cleaned_avatar else None
    if "cover_url" in fields_set:
        cleaned_cover = (payload.cover_url or "").strip()
        current_user.cover_url = cleaned_cover if cleaned_cover else None
    if "interests" in fields_set and payload.interests is not None:
        cleaned_interests = [i.strip().upper() for i in payload.interests if i.strip()]
        current_user.interests_json = json.dumps(list(dict.fromkeys(cleaned_interests)))
    db.commit()
    db.refresh(current_user)
    return _to_user_public(current_user, db, include_email=True)


@app.post("/users/me/cover", response_model=UserPublicResponse)
async def upload_profile_cover(
    file: UploadFile = File(...),
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    ext = Path(file.filename or "").suffix.lower()
    if ext not in ALLOWED_IMAGE_EXTENSIONS:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="Formato de imagem inválido. Usa JPG, PNG ou WEBP.",
        )

    safe_filename = f"cover_{current_user.id}_{uuid.uuid4().hex}{ext}"
    dest = USER_UPLOAD_DIR / safe_filename
    with dest.open("wb") as buffer:
        shutil.copyfileobj(file.file, buffer)

    current_user.cover_url = f"/user-uploads/{safe_filename}"
    db.commit()
    db.refresh(current_user)
    return _to_user_public(current_user, db, include_email=True)


@app.put("/users/me/interests", response_model=UserPublicResponse)
def update_interests(
    payload: InterestsUpdateRequest,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    cleaned = [i.strip().upper() for i in payload.interests if i.strip()]
    current_user.interests_json = json.dumps(list(dict.fromkeys(cleaned)))
    db.commit()
    db.refresh(current_user)
    return _to_user_public(current_user, db, include_email=True)


@app.get("/users", response_model=List[UserSummary])
def search_users(
    q: str = Query(default="", description="Termo de pesquisa por username ou nome"),
    limit: int = Query(default=20, ge=1, le=100),
    db: Session = Depends(get_db),
):
    query = db.query(User)
    if q.strip():
        term = f"%{q.strip()}%"
        query = query.filter(
            or_(
                User.username.ilike(term),
                User.full_name.ilike(term),
                User.bio.ilike(term),
            )
        )
    users = query.order_by(User.username.asc()).limit(limit).all()
    return [_to_user_summary(u, db) for u in users]


@app.get("/users/{user_id}", response_model=UserPublicResponse)
def get_user(
    user_id: int,
    viewer: Optional[User] = Depends(get_optional_user),
    db: Session = Depends(get_db),
):
    user = db.query(User).filter(User.id == user_id).first()
    if not user:
        raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="Utilizador não encontrado.")
    return _to_user_public(user, db, include_email=False, viewer_id=viewer.id if viewer else None)


@app.post("/users/{user_id}/follow", response_model=FollowActionResponse)
async def follow_user(
    user_id: int,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    if user_id == current_user.id:
        raise HTTPException(status_code=status.HTTP_400_BAD_REQUEST, detail="Não podes seguir-te a ti próprio.")
    target = db.query(User).filter(User.id == user_id).first()
    if not target:
        raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="Utilizador não encontrado.")

    existing = (
        db.query(Follow)
        .filter(Follow.follower_id == current_user.id, Follow.following_id == user_id)
        .first()
    )
    if not existing:
        db.add(Follow(follower_id=current_user.id, following_id=user_id))
        db.commit()
        await _send_follow_notification(user_id, current_user)

    followers_count = db.query(Follow).filter(Follow.following_id == user_id).count()
    return FollowActionResponse(user_id=user_id, following=True, followers_count=followers_count)


@app.delete("/users/{user_id}/follow", response_model=FollowActionResponse)
def unfollow_user(
    user_id: int,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    target = db.query(User).filter(User.id == user_id).first()
    if not target:
        raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="Utilizador não encontrado.")

    existing = (
        db.query(Follow)
        .filter(Follow.follower_id == current_user.id, Follow.following_id == user_id)
        .first()
    )
    if existing:
        db.delete(existing)
        db.commit()

    followers_count = db.query(Follow).filter(Follow.following_id == user_id).count()
    return FollowActionResponse(user_id=user_id, following=False, followers_count=followers_count)


@app.get("/users/{user_id}/followers", response_model=List[UserSummary])
def list_followers(user_id: int, db: Session = Depends(get_db)):
    user = db.query(User).filter(User.id == user_id).first()
    if not user:
        raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="Utilizador não encontrado.")
    follower_ids = [
        row.follower_id for row in db.query(Follow).filter(Follow.following_id == user_id).all()
    ]
    if not follower_ids:
        return []
    followers = db.query(User).filter(User.id.in_(follower_ids)).all()
    return [_to_user_summary(u, db) for u in followers]


@app.get("/users/{user_id}/following", response_model=List[UserSummary])
def list_following(user_id: int, db: Session = Depends(get_db)):
    user = db.query(User).filter(User.id == user_id).first()
    if not user:
        raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="Utilizador não encontrado.")
    following_ids = [
        row.following_id for row in db.query(Follow).filter(Follow.follower_id == user_id).all()
    ]
    if not following_ids:
        return []
    following = db.query(User).filter(User.id.in_(following_ids)).all()
    return [_to_user_summary(u, db) for u in following]
