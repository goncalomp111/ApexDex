from datetime import datetime
from typing import List, Optional
from pydantic import BaseModel, Field


class NotificationCreateRequest(BaseModel):
    user_id: int = Field(..., ge=1)
    actor_id: Optional[int] = Field(default=None, ge=1)
    actor_username: Optional[str] = Field(default=None, max_length=50)
    type: str = Field(default="SYSTEM", max_length=30)
    title: str = Field(..., min_length=1, max_length=120)
    message: str = Field(..., min_length=1, max_length=500)
    reference_id: Optional[int] = Field(default=None)


class NotificationResponse(BaseModel):
    id: int
    user_id: int
    actor_id: Optional[int] = None
    actor_username: Optional[str] = None
    type: str
    title: str
    message: str
    reference_id: Optional[int] = None
    is_read: bool
    created_at: datetime


class NotificationListResponse(BaseModel):
    user_id: int
    unread_count: int
    notifications: List[NotificationResponse]
