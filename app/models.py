from __future__ import annotations

from datetime import datetime
from enum import Enum as PyEnum

from sqlalchemy import (
    Boolean,
    Column,
    DateTime,
    Enum,
    ForeignKey,
    Integer,
    String,
    UniqueConstraint,
)
from sqlalchemy.orm import relationship

from .database import Base


class CardType(str, PyEnum):
    DAY = "DAY"
    COUNT = "COUNT"
    COMBO = "COMBO"


class CardStatus(str, PyEnum):
    ACTIVE = "ACTIVE"
    DISABLED = "DISABLED"
    EXPIRED = "EXPIRED"


class Card(Base):
    __tablename__ = "card"

    id = Column(Integer, primary_key=True, index=True)
    code = Column(String(64), unique=True, nullable=False, index=True)
    type = Column(Enum(CardType), nullable=False)
    status = Column(Enum(CardStatus), nullable=False, default=CardStatus.ACTIVE)
    total_uses = Column(Integer, nullable=True)
    remaining_uses = Column(Integer, nullable=True)
    valid_days = Column(Integer, nullable=True)
    activated_at = Column(DateTime, nullable=True)
    expires_at = Column(DateTime, nullable=True)
    ip_limit = Column(Integer, nullable=True, default=0)
    device_limit = Column(Integer, nullable=True, default=0)
    created_at = Column(DateTime, default=datetime.utcnow, nullable=False)
    updated_at = Column(
        DateTime,
        default=datetime.utcnow,
        nullable=False,
        onupdate=datetime.utcnow,
    )

    ips = relationship("CardIP", back_populates="card", cascade="all, delete-orphan")
    devices = relationship(
        "CardDevice", back_populates="card", cascade="all, delete-orphan"
    )
    logs = relationship("CardUseLog", back_populates="card", cascade="all, delete-orphan")


class CardIP(Base):
    __tablename__ = "card_ip"

    id = Column(Integer, primary_key=True)
    card_id = Column(Integer, ForeignKey("card.id", ondelete="CASCADE"), nullable=False)
    ip = Column(String(64), nullable=False)
    created_at = Column(DateTime, default=datetime.utcnow, nullable=False)

    card = relationship("Card", back_populates="ips")

    __table_args__ = (UniqueConstraint("card_id", "ip", name="uq_card_ip"),)


class CardDevice(Base):
    __tablename__ = "card_device"

    id = Column(Integer, primary_key=True)
    card_id = Column(Integer, ForeignKey("card.id", ondelete="CASCADE"), nullable=False)
    device_id = Column(String(128), nullable=False)
    created_at = Column(DateTime, default=datetime.utcnow, nullable=False)

    card = relationship("Card", back_populates="devices")

    __table_args__ = (UniqueConstraint("card_id", "device_id", name="uq_card_device"),)


class CardUseLog(Base):
    __tablename__ = "card_use_log"

    id = Column(Integer, primary_key=True)
    card_id = Column(Integer, ForeignKey("card.id", ondelete="SET NULL"), nullable=True)
    card_code = Column(String(64), nullable=False)
    success = Column(Boolean, nullable=False)
    message = Column(String(255), nullable=True)
    ip = Column(String(64), nullable=True)
    device_id = Column(String(128), nullable=True)
    remaining_uses = Column(Integer, nullable=True)
    expires_at = Column(DateTime, nullable=True)
    timestamp = Column(DateTime, nullable=False, default=datetime.utcnow)

    card = relationship("Card", back_populates="logs")
