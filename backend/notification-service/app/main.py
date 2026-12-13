import os
from typing import Optional
import jwt
from fastapi import Depends, FastAPI, HTTPException, status
from fastapi.middleware.cors import CORSMiddleware
from fastapi.security import HTTPAuthorizationCredentials, HTTPBearer
from sqlalchemy.orm import Session
from .database import Base, engine, get_db
from .models import Notification
from .schemas import (
    NotificationCreateRequest,
    NotificationListResponse,
    NotificationResponse,
)

Base.metadata.create_all(bind=engine)

JWT_SECRET = os.getenv("JWT_SECRET", "apexdex-dev-secret-key-2026")
JWT_ALGORITHM = "HS256"
bearer_scheme = HTTPBearer(auto_error=False)

app = FastAPI(title="ApexDex Notification Service", version="1.0.0")

app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],
    allow_credentials=True,
    allow_methods=["*"],
    allow_headers=["*"],
)


def _get_optional_user_id(
    credentials: Optional[HTTPAuthorizationCredentials] = Depends(bearer_scheme),
) -> Optional[int]:
    if credentials is None or not credentials.credentials:
        return None
    try:
        payload = jwt.decode(credentials.credentials, JWT_SECRET, algorithms=[JWT_ALGORITHM])
        return int(payload["sub"])
    except Exception as exc:
        raise HTTPException(
            status_code=status.HTTP_401_UNAUTHORIZED,
            detail="Token inválido ou expirado.",
        ) from exc


def _to_response(n: Notification) -> NotificationResponse:
    return NotificationResponse(
        id=n.id,
        user_id=n.user_id,
        actor_id=n.actor_id,
        actor_username=n.actor_username,
        type=n.type,
        title=n.title,
        message=n.message,
        reference_id=n.reference_id,
        is_read=n.is_read,
        created_at=n.created_at,
    )


@app.get("/health")
def health():
    return {"status": "ok", "service": "notification-service"}


@app.post("/notifications", response_model=NotificationResponse, status_code=status.HTTP_201_CREATED)
def create_notification(payload: NotificationCreateRequest, db: Session = Depends(get_db)):
    notif = Notification(
        user_id=payload.user_id,
        actor_id=payload.actor_id,
        actor_username=payload.actor_username,
        type=payload.type.strip().upper(),
        title=payload.title.strip(),
        message=payload.message.strip(),
        reference_id=payload.reference_id,
    )
    db.add(notif)
    db.commit()
    db.refresh(notif)
    return _to_response(notif)


@app.get("/notifications/{user_id}", response_model=NotificationListResponse)
def list_notifications(user_id: int, db: Session = Depends(get_db)):
    notifications = (
        db.query(Notification)
        .filter(Notification.user_id == user_id)
        .order_by(Notification.created_at.desc(), Notification.id.desc())
        .all()
    )
    unread_count = sum(1 for n in notifications if not n.is_read)
    return NotificationListResponse(
        user_id=user_id,
        unread_count=unread_count,
        notifications=[_to_response(n) for n in notifications],
    )


@app.patch("/notifications/{notification_id}/read", response_model=NotificationResponse)
def mark_as_read(
    notification_id: int,
    caller_id: Optional[int] = Depends(_get_optional_user_id),
    db: Session = Depends(get_db),
):
    notif = db.query(Notification).filter(Notification.id == notification_id).first()
    if not notif:
        raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="Notificação não encontrada.")
    if caller_id is not None and notif.user_id != caller_id:
        raise HTTPException(status_code=status.HTTP_403_FORBIDDEN, detail="Sem permissão para alterar esta notificação.")

    notif.is_read = True
    db.commit()
    db.refresh(notif)
    return _to_response(notif)
