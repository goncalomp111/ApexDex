from datetime import datetime, timezone
from sqlalchemy import Column, DateTime, Integer
from .database import Base


class ContentView(Base):
    __tablename__ = "content_views"

    id = Column(Integer, primary_key=True, index=True)
    content_id = Column(Integer, nullable=False, index=True)
    viewer_user_id = Column(Integer, nullable=True, index=True)
    viewed_at = Column(DateTime, default=lambda: datetime.now(timezone.utc), nullable=False, index=True)
