import logging
import os
from collections import defaultdict
from typing import Dict, List, Optional
import httpx
from fastapi import Depends, FastAPI, HTTPException, status
from fastapi.middleware.cors import CORSMiddleware
from sqlalchemy import and_, or_
from sqlalchemy.orm import Session
from .auth import TokenUser, get_current_user, get_optional_user
from .database import Base, engine, get_db
from .models import Collection, CollectionItem, Comment, Like, Message, Rating
from .schemas import (
    BatchStatsRequest,
    BatchStatsResponse,
    CollectionAddItemRequest,
    CollectionCreateRequest,
    CollectionResponse,
    CommentCreateRequest,
    CommentResponse,
    ContentRatingsSummaryResponse,
    ContentStatsEntry,
    InboxConversationResponse,
    LikeToggleResponse,
    MessageResponse,
    RateRequest,
    RatingItemResponse,
    ShareMessageRequest,
)

logging.basicConfig(level=logging.INFO)
logger = logging.getLogger("social-service")

Base.metadata.create_all(bind=engine)

CONTENT_SERVICE_URL = os.getenv("CONTENT_SERVICE_URL", "http://content-service:8002")
NOTIFICATION_SERVICE_URL = os.getenv("NOTIFICATION_SERVICE_URL", "http://notification-service:8005")
USER_SERVICE_URL = os.getenv("USER_SERVICE_URL", "http://user-service:8001")

app = FastAPI(title="ApexDex Social Service", version="1.0.0")

app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],
    allow_credentials=True,
    allow_methods=["*"],
    allow_headers=["*"],
)


async def _get_content_author_id(content_id: int) -> Optional[int]:
    try:
        async with httpx.AsyncClient(timeout=1.5) as client:
            resp = await client.get(f"{CONTENT_SERVICE_URL}/contents/{content_id}")
            if resp.status_code == 200:
                return int(resp.json()["author_id"])
    except Exception as exc:
        logger.warning("Graceful degradation: falha ao obter autor do conteúdo %s (%s)", content_id, exc)
    return None


async def _notify(
    target_user_id: int,
    actor: TokenUser,
    notif_type: str,
    title: str,
    message: str,
    reference_id: Optional[int],
) -> None:
    if target_user_id == actor.id:
        return
    try:
        async with httpx.AsyncClient(timeout=2.0) as client:
            await client.post(
                f"{NOTIFICATION_SERVICE_URL}/notifications",
                json={
                    "user_id": target_user_id,
                    "actor_id": actor.id,
                    "actor_username": actor.username,
                    "type": notif_type,
                    "title": title,
                    "message": message,
                    "reference_id": reference_id,
                },
            )
    except Exception as exc:
        logger.warning("Graceful degradation: falha ao enviar notificação (%s)", exc)


async def _resolve_username(user_id: int) -> Optional[str]:
    try:
        async with httpx.AsyncClient(timeout=1.5) as client:
            resp = await client.get(f"{USER_SERVICE_URL}/users/{user_id}")
            if resp.status_code == 200:
                return resp.json().get("username")
    except Exception:
        return None
    return None


def _build_histogram(ratings: List[Rating]) -> Dict[str, int]:
    histogram = {str(i): 0 for i in range(6)}
    for r in ratings:
        if 0 <= r.score <= 5:
            histogram[str(r.score)] += 1
    return histogram


def _to_collection_response(col: Collection, db: Session) -> CollectionResponse:
    items = (
        db.query(CollectionItem)
        .filter(CollectionItem.collection_id == col.id)
        .order_by(CollectionItem.added_at.asc())
        .all()
    )
    content_ids = [item.content_id for item in items]
    return CollectionResponse(
        id=col.id,
        user_id=col.user_id,
        username=col.username,
        name=col.name,
        description=col.description,
        is_public=col.is_public,
        items_count=len(content_ids),
        content_ids=content_ids,
        created_at=col.created_at,
    )


@app.get("/health")
def health():
    return {"status": "ok", "service": "social-service"}


@app.post("/contents/{content_id}/rate", response_model=ContentRatingsSummaryResponse)
async def rate_content(
    content_id: int,
    payload: RateRequest,
    current_user: TokenUser = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    existing = (
        db.query(Rating)
        .filter(Rating.content_id == content_id, Rating.user_id == current_user.id)
        .first()
    )
    if existing:
        existing.score = payload.score
        existing.username = current_user.username
    else:
        db.add(
            Rating(
                content_id=content_id,
                user_id=current_user.id,
                username=current_user.username,
                score=payload.score,
            )
        )
    db.commit()

    author_id = await _get_content_author_id(content_id)
    if author_id is not None:
        await _notify(
            target_user_id=author_id,
            actor=current_user,
            notif_type="RATE",
            title="Nova avaliação",
            message=f"{current_user.username} avaliou a tua publicação com {payload.score}/5.",
            reference_id=content_id,
        )

    return _build_ratings_summary(content_id, db, viewer_id=current_user.id)


def _build_ratings_summary(
    content_id: int,
    db: Session,
    viewer_id: Optional[int] = None,
) -> ContentRatingsSummaryResponse:
    ratings = (
        db.query(Rating)
        .filter(Rating.content_id == content_id)
        .order_by(Rating.created_at.desc())
        .all()
    )
    total = len(ratings)
    avg = round(sum(r.score for r in ratings) / total, 2) if total > 0 else 0.0
    liked_by_me = False
    if viewer_id is not None:
        liked_by_me = (
            db.query(Like)
            .filter(Like.content_id == content_id, Like.user_id == viewer_id)
            .first()
            is not None
        )
    return ContentRatingsSummaryResponse(
        content_id=content_id,
        avg_rating=avg,
        total_ratings=total,
        histogram=_build_histogram(ratings),
        ratings=[
            RatingItemResponse(
                id=r.id,
                content_id=r.content_id,
                user_id=r.user_id,
                username=r.username,
                score=r.score,
                created_at=r.created_at,
            )
            for r in ratings
        ],
        liked_by_me=liked_by_me,
    )


@app.get("/contents/{content_id}/ratings", response_model=ContentRatingsSummaryResponse)
def get_content_ratings(
    content_id: int,
    current_user: Optional[TokenUser] = Depends(get_optional_user),
    db: Session = Depends(get_db),
):
    return _build_ratings_summary(
        content_id=content_id,
        db=db,
        viewer_id=current_user.id if current_user else None,
    )


@app.post("/contents/{content_id}/like", response_model=LikeToggleResponse)
async def toggle_like(
    content_id: int,
    current_user: TokenUser = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    existing = (
        db.query(Like)
        .filter(Like.content_id == content_id, Like.user_id == current_user.id)
        .first()
    )
    if existing:
        db.delete(existing)
        db.commit()
        liked = False
    else:
        db.add(Like(content_id=content_id, user_id=current_user.id, username=current_user.username))
        db.commit()
        liked = True
        author_id = await _get_content_author_id(content_id)
        if author_id is not None:
            await _notify(
                target_user_id=author_id,
                actor=current_user,
                notif_type="LIKE",
                title="Novo gosto",
                message=f"{current_user.username} gostou da tua publicação.",
                reference_id=content_id,
            )

    likes_count = db.query(Like).filter(Like.content_id == content_id).count()
    return LikeToggleResponse(content_id=content_id, liked=liked, likes_count=likes_count)


@app.get("/contents/{content_id}/comments", response_model=List[CommentResponse])
def list_comments(content_id: int, db: Session = Depends(get_db)):
    comments = (
        db.query(Comment)
        .filter(Comment.content_id == content_id)
        .order_by(Comment.created_at.asc())
        .all()
    )
    return [
        CommentResponse(
            id=c.id,
            content_id=c.content_id,
            user_id=c.user_id,
            username=c.username,
            text=c.text,
            created_at=c.created_at,
        )
        for c in comments
    ]


@app.post("/contents/{content_id}/comments", response_model=CommentResponse, status_code=status.HTTP_201_CREATED)
async def create_comment(
    content_id: int,
    payload: CommentCreateRequest,
    current_user: TokenUser = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    comment = Comment(
        content_id=content_id,
        user_id=current_user.id,
        username=current_user.username,
        text=payload.text.strip(),
    )
    db.add(comment)
    db.commit()
    db.refresh(comment)

    author_id = await _get_content_author_id(content_id)
    if author_id is not None:
        await _notify(
            target_user_id=author_id,
            actor=current_user,
            notif_type="COMMENT",
            title="Novo comentário",
            message=f"{current_user.username} comentou: \"{comment.text[:60]}\"",
            reference_id=content_id,
        )

    return CommentResponse(
        id=comment.id,
        content_id=comment.content_id,
        user_id=comment.user_id,
        username=comment.username,
        text=comment.text,
        created_at=comment.created_at,
    )


@app.get("/users/{user_id}/collections", response_model=List[CollectionResponse])
def list_user_collections(user_id: int, db: Session = Depends(get_db)):
    collections = (
        db.query(Collection)
        .filter(Collection.user_id == user_id)
        .order_by(Collection.created_at.desc())
        .all()
    )
    return [_to_collection_response(c, db) for c in collections]


@app.post("/collections", response_model=CollectionResponse, status_code=status.HTTP_201_CREATED)
def create_collection(
    payload: CollectionCreateRequest,
    current_user: TokenUser = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    col = Collection(
        user_id=current_user.id,
        username=current_user.username,
        name=payload.name.strip(),
        description=payload.description,
        is_public=payload.is_public,
    )
    db.add(col)
    db.commit()
    db.refresh(col)
    return _to_collection_response(col, db)


@app.post("/collections/{collection_id}/items", response_model=CollectionResponse)
def add_collection_item(
    collection_id: int,
    payload: CollectionAddItemRequest,
    current_user: TokenUser = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    col = db.query(Collection).filter(Collection.id == collection_id).first()
    if not col:
        raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="Coleção não encontrada.")
    if col.user_id != current_user.id:
        raise HTTPException(status_code=status.HTTP_403_FORBIDDEN, detail="Sem permissão para alterar esta coleção.")

    existing = (
        db.query(CollectionItem)
        .filter(
            CollectionItem.collection_id == collection_id,
            CollectionItem.content_id == payload.content_id,
        )
        .first()
    )
    if not existing:
        db.add(CollectionItem(collection_id=collection_id, content_id=payload.content_id))
        db.commit()

    return _to_collection_response(col, db)


@app.delete("/collections/{collection_id}/items/{content_id}", response_model=CollectionResponse)
def remove_collection_item(
    collection_id: int,
    content_id: int,
    current_user: TokenUser = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    col = db.query(Collection).filter(Collection.id == collection_id).first()
    if not col:
        raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="Coleção não encontrada.")
    if col.user_id != current_user.id:
        raise HTTPException(status_code=status.HTTP_403_FORBIDDEN, detail="Sem permissão para alterar esta coleção.")

    item = (
        db.query(CollectionItem)
        .filter(
            CollectionItem.collection_id == collection_id,
            CollectionItem.content_id == content_id,
        )
        .first()
    )
    if item:
        db.delete(item)
        db.commit()

    return _to_collection_response(col, db)


@app.post("/messages/share", response_model=MessageResponse, status_code=status.HTTP_201_CREATED)
async def share_message(
    payload: ShareMessageRequest,
    current_user: TokenUser = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    if payload.recipient_id == current_user.id:
        raise HTTPException(status_code=status.HTTP_400_BAD_REQUEST, detail="Não podes enviar mensagens a ti próprio.")

    msg = Message(
        sender_id=current_user.id,
        sender_username=current_user.username,
        recipient_id=payload.recipient_id,
        content_id=payload.content_id,
        message=payload.message.strip(),
    )
    db.add(msg)
    db.commit()
    db.refresh(msg)

    if payload.content_id is not None:
        notif_type = "SHARE"
        notif_title = "Conteúdo partilhado"
        notif_ref = payload.content_id
    else:
        notif_type = "MESSAGE"
        notif_title = "Nova mensagem"
        notif_ref = current_user.id

    await _notify(
        target_user_id=payload.recipient_id,
        actor=current_user,
        notif_type=notif_type,
        title=notif_title,
        message=f"{current_user.username}: {msg.message[:60]}",
        reference_id=notif_ref,
    )

    return MessageResponse(
        id=msg.id,
        sender_id=msg.sender_id,
        sender_username=msg.sender_username,
        recipient_id=msg.recipient_id,
        content_id=msg.content_id,
        message=msg.message,
        created_at=msg.created_at,
    )


@app.get("/messages/inbox", response_model=List[InboxConversationResponse])
async def get_inbox(
    current_user: TokenUser = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    messages = (
        db.query(Message)
        .filter(or_(Message.sender_id == current_user.id, Message.recipient_id == current_user.id))
        .order_by(Message.created_at.desc())
        .all()
    )

    threads: Dict[int, List[Message]] = defaultdict(list)
    for m in messages:
        other_id = m.recipient_id if m.sender_id == current_user.id else m.sender_id
        threads[other_id].append(m)

    inbox: List[InboxConversationResponse] = []
    for other_id, msgs in threads.items():
        latest = msgs[0]
        other_username = (
            latest.sender_username
            if latest.sender_id == other_id
            else await _resolve_username(other_id)
        )
        inbox.append(
            InboxConversationResponse(
                other_user_id=other_id,
                other_username=other_username,
                last_message=MessageResponse(
                    id=latest.id,
                    sender_id=latest.sender_id,
                    sender_username=latest.sender_username,
                    recipient_id=latest.recipient_id,
                    content_id=latest.content_id,
                    message=latest.message,
                    created_at=latest.created_at,
                ),
                messages_count=len(msgs),
            )
        )
    return inbox


@app.get("/messages/thread/{other_user_id}", response_model=List[MessageResponse])
def get_thread(
    other_user_id: int,
    current_user: TokenUser = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    messages = (
        db.query(Message)
        .filter(
            or_(
                and_(Message.sender_id == current_user.id, Message.recipient_id == other_user_id),
                and_(Message.sender_id == other_user_id, Message.recipient_id == current_user.id),
            )
        )
        .order_by(Message.created_at.asc())
        .all()
    )
    return [
        MessageResponse(
            id=m.id,
            sender_id=m.sender_id,
            sender_username=m.sender_username,
            recipient_id=m.recipient_id,
            content_id=m.content_id,
            message=m.message,
            created_at=m.created_at,
        )
        for m in messages
    ]


@app.post("/stats/contents/summary", response_model=BatchStatsResponse)
def get_batch_content_stats(payload: BatchStatsRequest, db: Session = Depends(get_db)):
    ids = list(set(payload.content_ids))
    if not ids:
        return BatchStatsResponse(
            per_content={},
            total_likes=0,
            total_comments=0,
            total_ratings=0,
            avg_rating=0.0,
            rating_histogram={str(i): 0 for i in range(6)},
        )

    likes = db.query(Like).filter(Like.content_id.in_(ids)).all()
    comments = db.query(Comment).filter(Comment.content_id.in_(ids)).all()
    ratings = db.query(Rating).filter(Rating.content_id.in_(ids)).all()

    likes_map: Dict[int, int] = defaultdict(int)
    for lk in likes:
        likes_map[lk.content_id] += 1

    comments_map: Dict[int, int] = defaultdict(int)
    for cm in comments:
        comments_map[cm.content_id] += 1

    ratings_map: Dict[int, List[int]] = defaultdict(list)
    for rt in ratings:
        ratings_map[rt.content_id].append(rt.score)

    per_content: Dict[int, ContentStatsEntry] = {}
    for cid in ids:
        scores = ratings_map.get(cid, [])
        avg = round(sum(scores) / len(scores), 2) if scores else 0.0
        per_content[cid] = ContentStatsEntry(
            likes_count=likes_map.get(cid, 0),
            comments_count=comments_map.get(cid, 0),
            ratings_count=len(scores),
            avg_rating=avg,
        )

    total_ratings = len(ratings)
    global_avg = round(sum(r.score for r in ratings) / total_ratings, 2) if total_ratings > 0 else 0.0

    return BatchStatsResponse(
        per_content=per_content,
        total_likes=len(likes),
        total_comments=len(comments),
        total_ratings=total_ratings,
        avg_rating=global_avg,
        rating_histogram=_build_histogram(ratings),
    )
