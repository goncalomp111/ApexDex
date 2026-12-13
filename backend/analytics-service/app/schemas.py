from typing import Dict, List
from pydantic import BaseModel, Field


class ViewRecordResponse(BaseModel):
    content_id: int
    views_count: int


class BatchViewsRequest(BaseModel):
    content_ids: List[int] = Field(default_factory=list)


class BatchViewsResponse(BaseModel):
    views_by_content: Dict[int, int]


class ContentAnalyticsResponse(BaseModel):
    content_id: int
    views_count: int
    likes_count: int
    comments_count: int
    ratings_count: int
    avg_rating: float
    rating_histogram: Dict[str, int]
    degraded_services: List[str] = Field(default_factory=list)


class UserDashboardResponse(BaseModel):
    user_id: int
    total_contents: int
    total_views: int
    total_comments: int
    total_likes: int
    avg_rating: float
    total_ratings: int
    rating_histogram: Dict[str, int]
    total_distance_km: float
    pokedex_by_rarity: Dict[str, int]
    contents_by_category: Dict[str, int]
    degraded_services: List[str] = Field(default_factory=list)
