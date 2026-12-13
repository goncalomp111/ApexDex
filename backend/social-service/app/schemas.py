from datetime import datetime
from typing import Dict, List, Optional
from pydantic import AliasChoices, BaseModel, Field


class RateRequest(BaseModel):
    score: int = Field(..., ge=0, le=5)


class RatingItemResponse(BaseModel):
    id: int
    content_id: int
    user_id: int
    username: str
    score: int
    created_at: datetime


class ContentRatingsSummaryResponse(BaseModel):
    content_id: int
    avg_rating: float
    total_ratings: int
    histogram: Dict[str, int]
    ratings: List[RatingItemResponse]
    liked_by_me: bool = False


class LikeToggleResponse(BaseModel):
    content_id: int
    liked: bool
    likes_count: int


class CommentCreateRequest(BaseModel):
    text: str = Field(..., min_length=1, max_length=1000, validation_alias=AliasChoices("text", "body"))


class CommentResponse(BaseModel):
    id: int
    content_id: int
    user_id: int
    username: str
    text: str
    created_at: datetime


class CollectionCreateRequest(BaseModel):
    name: str = Field(..., min_length=1, max_length=100)
    description: Optional[str] = Field(default=None, max_length=500)
    is_public: bool = True


class CollectionAddItemRequest(BaseModel):
    content_id: int = Field(..., ge=1)


class CollectionResponse(BaseModel):
    id: int
    user_id: int
    username: str
    name: str
    description: Optional[str] = None
    is_public: bool
    items_count: int
    content_ids: List[int]
    created_at: datetime


class ShareMessageRequest(BaseModel):
    recipient_id: int = Field(..., ge=1)
    content_id: Optional[int] = Field(default=None, ge=1)
    message: str = Field(..., min_length=1, max_length=1500)


class MessageResponse(BaseModel):
    id: int
    sender_id: int
    sender_username: str
    recipient_id: int
    content_id: Optional[int] = None
    message: str
    created_at: datetime


class InboxConversationResponse(BaseModel):
    other_user_id: int
    other_username: Optional[str] = None
    last_message: MessageResponse
    messages_count: int


class BatchStatsRequest(BaseModel):
    content_ids: List[int] = Field(default_factory=list)


class ContentStatsEntry(BaseModel):
    likes_count: int = 0
    comments_count: int = 0
    ratings_count: int = 0
    avg_rating: float = 0.0


class BatchStatsResponse(BaseModel):
    per_content: Dict[int, ContentStatsEntry]
    total_likes: int
    total_comments: int
    total_ratings: int
    avg_rating: float
    rating_histogram: Dict[str, int]
