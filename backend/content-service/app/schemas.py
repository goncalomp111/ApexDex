from datetime import datetime
from enum import Enum
from typing import List, Optional
from pydantic import BaseModel, Field


class ContentCategory(str, Enum):
    ROAD_TRIP = "ROAD_TRIP"
    CAR_SPOTTING = "CAR_SPOTTING"
    MOTO_SPOTTING = "MOTO_SPOTTING"
    SCENIC_SPOT = "SCENIC_SPOT"


class CaptureMode(str, Enum):
    LIVE = "LIVE"
    LOCAL = "LOCAL"


class VehicleRarity(str, Enum):
    COMMON = "COMMON"
    RARE = "RARE"
    EPIC = "EPIC"
    LEGENDARY = "LEGENDARY"


class RoutePointSchema(BaseModel):
    lat: float = Field(..., ge=-90.0, le=90.0)
    lng: float = Field(..., ge=-180.0, le=180.0)
    alt: Optional[float] = 0.0
    speedKmh: Optional[float] = Field(default=None, alias="speedKmh")
    speed: Optional[float] = None
    g: Optional[float] = 0.0
    timestamp: Optional[int] = 0

    model_config = {"populate_by_name": True}


class ContentCreateRequest(BaseModel):
    title: str = Field(..., min_length=2, max_length=160)
    description: str = Field(..., min_length=1, max_length=2000)
    category: ContentCategory
    capture_mode: CaptureMode = CaptureMode.LOCAL
    image_url: Optional[str] = Field(default=None, max_length=255)
    media_urls: List[str] = Field(default_factory=list)
    video_url: Optional[str] = Field(default=None, max_length=255)

    latitude: Optional[float] = Field(default=None, ge=-90.0, le=90.0)
    longitude: Optional[float] = Field(default=None, ge=-180.0, le=180.0)
    location_name: Optional[str] = Field(default=None, max_length=150)

    distance_km: Optional[float] = Field(default=0.0, ge=0.0)
    avg_speed_kmh: Optional[float] = Field(default=0.0, ge=0.0)
    max_g_force: Optional[float] = Field(default=0.0, ge=0.0)
    road_smoothness: Optional[float] = Field(default=0.0, ge=0.0)
    route_points_json: Optional[str] = None
    route_points: Optional[List[RoutePointSchema]] = None

    vehicle_make: Optional[str] = Field(default=None, max_length=80)
    vehicle_model: Optional[str] = Field(default=None, max_length=80)
    vehicle_year: Optional[int] = Field(default=None, ge=1885, le=2035)
    rarity: Optional[VehicleRarity] = None


class ContentUpdateRequest(BaseModel):
    title: Optional[str] = Field(default=None, min_length=2, max_length=160)
    description: Optional[str] = Field(default=None, min_length=1, max_length=2000)
    category: Optional[ContentCategory] = None
    image_url: Optional[str] = Field(default=None, max_length=255)
    media_urls: Optional[List[str]] = None
    video_url: Optional[str] = Field(default=None, max_length=255)

    latitude: Optional[float] = Field(default=None, ge=-90.0, le=90.0)
    longitude: Optional[float] = Field(default=None, ge=-180.0, le=180.0)
    location_name: Optional[str] = Field(default=None, max_length=150)

    distance_km: Optional[float] = Field(default=None, ge=0.0)
    avg_speed_kmh: Optional[float] = Field(default=None, ge=0.0)
    max_g_force: Optional[float] = Field(default=None, ge=0.0)
    road_smoothness: Optional[float] = Field(default=None, ge=0.0)
    route_points_json: Optional[str] = None
    route_points: Optional[List[RoutePointSchema]] = None

    vehicle_make: Optional[str] = Field(default=None, max_length=80)
    vehicle_model: Optional[str] = Field(default=None, max_length=80)
    vehicle_year: Optional[int] = Field(default=None, ge=1885, le=2035)
    rarity: Optional[VehicleRarity] = None


class ContentDeleteResponse(BaseModel):
    deleted: bool = True
    id: int


class ContentResponse(BaseModel):
    id: int
    author_id: int
    author_username: str
    title: str
    description: str
    category: ContentCategory
    capture_mode: CaptureMode
    image_url: Optional[str] = None
    media_urls: List[str] = Field(default_factory=list)
    video_url: Optional[str] = None
    latitude: Optional[float] = None
    longitude: Optional[float] = None
    location_name: Optional[str] = None
    distance_km: float = 0.0
    avg_speed_kmh: float = 0.0
    max_g_force: float = 0.0
    road_smoothness: float = 0.0
    route_points_json: Optional[str] = None
    route_points: List[RoutePointSchema] = Field(default_factory=list)
    vehicle_make: Optional[str] = None
    vehicle_model: Optional[str] = None
    vehicle_year: Optional[int] = None
    rarity: Optional[VehicleRarity] = None
    likes_count: int = 0
    comments_count: int = 0
    ratings_count: int = 0
    avg_rating: float = 0.0
    views_count: int = 0
    created_at: datetime


class ContentListResponse(BaseModel):
    items: List[ContentResponse]
    total: int
    degraded_services: List[str] = Field(default_factory=list)


class PersonalizedFeedItem(ContentResponse):
    relevance_score: float = 0.0
    match_reasons: List[str] = Field(default_factory=list)


class PersonalizedFeedResponse(BaseModel):
    items: List[PersonalizedFeedItem]
    total: int
    degraded_services: List[str] = Field(default_factory=list)


class UploadResponse(BaseModel):
    filename: str
    image_url: str
    media_type: str = "image"


class VehicleIdentifyRequest(BaseModel):
    labels: List[str] = Field(default_factory=list)
    ocr_text: List[str] = Field(default_factory=list)
    hint: Optional[str] = Field(default=None, max_length=200)
    category: ContentCategory = ContentCategory.CAR_SPOTTING


class VehicleIdentifyResponse(BaseModel):
    vehicle_make: Optional[str] = None
    vehicle_model: Optional[str] = None
    vehicle_year: Optional[int] = None
    brand: Optional[str] = None
    model: Optional[str] = None
    year: Optional[int] = None
    rarity: VehicleRarity = VehicleRarity.COMMON
    confidence: float = 0.55
    is_exact_match: bool = False
    detected_type_label: Optional[str] = None
    ocr_text_detected: List[str] = Field(default_factory=list)
    matched_labels: List[str] = Field(default_factory=list)
    notes: Optional[str] = None
    source: str = "local_fallback"
