from __future__ import annotations

from datetime import datetime
from typing import Optional

from pydantic import BaseModel, ConfigDict, Field

from .models import CardType


class AuthRequest(BaseModel):
    card_code: str = Field(..., min_length=1)
    ip: str = Field(..., min_length=1)
    device_id: Optional[str] = Field(default=None, max_length=128)


class AuthResponse(BaseModel):
    card_code: str
    card_type: CardType
    remaining_uses: Optional[int] = None
    expires_at: Optional[datetime] = None
    activated_at: Optional[datetime] = None
    ip_limit: Optional[int] = None
    ip_remaining: Optional[int] = None
    device_limit: Optional[int] = None
    device_remaining: Optional[int] = None

    model_config = ConfigDict(json_encoders={CardType: lambda value: value.value})
