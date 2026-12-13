from datetime import datetime
from typing import List, Optional
from pydantic import BaseModel, EmailStr, Field


class UserRegisterRequest(BaseModel):
    username: str = Field(..., min_length=3, max_length=50)
    email: EmailStr
    password: str = Field(..., min_length=6, max_length=128)
    full_name: Optional[str] = Field(default=None, max_length=100)
    bio: Optional[str] = Field(default=None, max_length=500)
    avatar_url: Optional[str] = Field(default=None, max_length=255)
    interests: List[str] = Field(default_factory=list)


class UserLoginRequest(BaseModel):
    username: str = Field(..., min_length=1)
    password: str = Field(..., min_length=1)


class InterestsUpdateRequest(BaseModel):
    interests: List[str] = Field(default_factory=list)


class UserProfileUpdateRequest(BaseModel):
    full_name: Optional[str] = Field(default=None, max_length=100)
    bio: Optional[str] = Field(default=None, max_length=500)
    avatar_url: Optional[str] = Field(default=None, max_length=255)
    cover_url: Optional[str] = Field(default=None, max_length=255)
    interests: Optional[List[str]] = None


class UserSummary(BaseModel):
    id: int
    username: str
    full_name: Optional[str] = None
    bio: Optional[str] = None
    avatar_url: Optional[str] = None
    cover_url: Optional[str] = None
    interests: List[str] = Field(default_factory=list)
    followers_count: int = 0
    following_count: int = 0


class UserPublicResponse(UserSummary):
    email: Optional[str] = None
    is_following: Optional[bool] = None
    created_at: datetime


class AuthResponse(BaseModel):
    access_token: str
    token_type: str = "bearer"
    user: UserPublicResponse


class FollowActionResponse(BaseModel):
    user_id: int
    following: bool
    followers_count: int
