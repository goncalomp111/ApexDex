from datetime import datetime, timezone
from sqlalchemy import Column, Integer, String, Float, Text, DateTime
from .database import Base


class Content(Base):
    __tablename__ = "contents"

    id = Column(Integer, primary_key=True, index=True)
    author_id = Column(Integer, nullable=False, index=True)
    author_username = Column(String(50), nullable=False)
    title = Column(String(160), nullable=False, index=True)
    description = Column(Text, nullable=False)
    category = Column(String(30), nullable=False, index=True)
    capture_mode = Column(String(20), nullable=False, default="LOCAL")
    image_url = Column(String(255), nullable=True)
    media_urls_json = Column(Text, nullable=True)
    video_url = Column(String(255), nullable=True)

    latitude = Column(Float, nullable=True)
    longitude = Column(Float, nullable=True)
    location_name = Column(String(150), nullable=True)

    distance_km = Column(Float, nullable=True, default=0.0)
    avg_speed_kmh = Column(Float, nullable=True, default=0.0)
    max_g_force = Column(Float, nullable=True, default=0.0)
    road_smoothness = Column(Float, nullable=True, default=0.0)
    route_points_json = Column(Text, nullable=True)

    vehicle_make = Column(String(80), nullable=True)
    vehicle_model = Column(String(80), nullable=True)
    vehicle_year = Column(Integer, nullable=True)
    rarity = Column(String(20), nullable=True, index=True)

    created_at = Column(DateTime, default=lambda: datetime.now(timezone.utc), nullable=False, index=True)
