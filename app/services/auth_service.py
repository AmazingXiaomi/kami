from __future__ import annotations

import json
import logging
from dataclasses import dataclass
from datetime import datetime, timedelta
from typing import Optional

from sqlalchemy import func, select
from sqlalchemy.orm import Session

from app.models import Card, CardDevice, CardIP, CardStatus, CardType, CardUseLog
from app.redis_client import RedisLike
from app.schemas import AuthRequest, AuthResponse
from app.utils.redis_lock import RedisLock, RedisLockNotAcquired

logger = logging.getLogger(__name__)


class AuthServiceError(Exception):
    status_code: int = 400

    def __init__(self, message: str, status_code: Optional[int] = None) -> None:
        super().__init__(message)
        self.message = message
        if status_code is not None:
            self.status_code = status_code


class DuplicateSubmissionError(AuthServiceError):
    status_code = 429


class CardNotFoundError(AuthServiceError):
    status_code = 404


class CardDisabledError(AuthServiceError):
    status_code = 403


class CardExpiredError(AuthServiceError):
    status_code = 403


class QuotaExceededError(AuthServiceError):
    status_code = 403


class InvalidRequestError(AuthServiceError):
    status_code = 400


@dataclass
class BindingOutcome:
    should_bind: bool
    used_after: Optional[int]
    remaining_after: Optional[int]


class AuthService:
    CACHE_TTL_SECONDS = 300

    def __init__(self, redis_client: RedisLike, lock_ttl_seconds: int = 3) -> None:
        self._redis = redis_client
        self._lock_ttl = lock_ttl_seconds

    def authenticate(self, session: Session, payload: AuthRequest) -> AuthResponse:
        lock_key = self._build_lock_key(payload)
        card: Optional[Card] = None
        try:
            with RedisLock(self._redis, lock_key, self._lock_ttl):
                card = self._load_card(session, payload.card_code)
                response = self._process_transaction(session, card, payload)
                session.commit()
                self._cache_card(card)
                logger.info(
                    "Authorization succeeded for card %s (type=%s) from ip=%s device=%s",
                    card.code,
                    card.type,
                    payload.ip,
                    payload.device_id,
                )
                return response
        except RedisLockNotAcquired as error:
            logger.warning(
                "Duplicate submission attempt for card_code=%s ip=%s device=%s",
                payload.card_code,
                payload.ip,
                payload.device_id,
            )
            session.rollback()
            self._log_failure(session, card, payload, "Duplicate submission", commit=True)
            raise DuplicateSubmissionError("Duplicate submission detected. Please wait and retry.") from error
        except AuthServiceError as auth_error:
            session.rollback()
            self._log_failure(
                session,
                card,
                payload,
                getattr(auth_error, "message", "Authorization failed"),
                commit=True,
            )
            raise
        except Exception as unexpected_error:  # pragma: no cover
            session.rollback()
            logger.exception("Unexpected error during authorization")
            self._log_failure(
                session,
                card,
                payload,
                "Internal authorization error",
                commit=True,
            )
            raise AuthServiceError("Internal authorization error", status_code=500) from unexpected_error

    def _process_transaction(
        self, session: Session, card: Card, payload: AuthRequest
    ) -> AuthResponse:
        self._invalidate_cache(card.code)
        now = datetime.utcnow()
        self._ensure_card_is_active(card)
        self._ensure_not_expired(card, now)

        ip_outcome = self._evaluate_binding(
            session, card, CardIP, "ip", payload.ip, card.ip_limit, "IP"
        )
        device_outcome = self._evaluate_binding(
            session, card, CardDevice, "device_id", payload.device_id, card.device_limit, "Device"
        )

        self._ensure_usage_available(card)

        self._activate_card_if_needed(card, now)
        self._deduct_usage_if_needed(card)

        if ip_outcome.should_bind and payload.ip:
            session.add(CardIP(card_id=card.id, ip=payload.ip))
        if device_outcome.should_bind and payload.device_id:
            session.add(CardDevice(card_id=card.id, device_id=payload.device_id))

        card.updated_at = now
        session.flush()

        response = self._build_response(card, ip_outcome, device_outcome)
        self._append_success_log(session, card, payload, response)
        return response

    def _ensure_card_is_active(self, card: Card) -> None:
        if card.status == CardStatus.DISABLED:
            logger.info("Card %s is disabled", card.code)
            raise CardDisabledError("Card is disabled")
        if card.status == CardStatus.EXPIRED:
            logger.info("Card %s already marked expired", card.code)
            raise CardExpiredError("Card is expired")

    def _ensure_not_expired(self, card: Card, now: datetime) -> None:
        if card.expires_at and card.expires_at < now:
            logger.info("Card %s expired at %s", card.code, card.expires_at)
            raise CardExpiredError("Card is expired")

    def _ensure_usage_available(self, card: Card) -> None:
        if card.type in (CardType.COUNT, CardType.COMBO):
            if card.remaining_uses is None:
                raise InvalidRequestError("Count-based card is missing remaining uses")
            if card.remaining_uses <= 0:
                raise QuotaExceededError("Usage quota exhausted")

    def _activate_card_if_needed(self, card: Card, now: datetime) -> None:
        if card.type in (CardType.DAY, CardType.COMBO) and card.activated_at is None:
            card.activated_at = now
            if card.valid_days and card.valid_days > 0:
                card.expires_at = now + timedelta(days=card.valid_days)
            logger.debug("Activated day-based card %s", card.code)

    def _deduct_usage_if_needed(self, card: Card) -> None:
        if card.type in (CardType.COUNT, CardType.COMBO):
            card.remaining_uses -= 1

    def _evaluate_binding(
        self,
        session: Session,
        card: Card,
        model,
        field_name: str,
        field_value: Optional[str],
        limit: Optional[int],
        label: str,
    ) -> BindingOutcome:
        if field_value is None:
            if limit and limit > 0:
                raise InvalidRequestError(f"{label} value is required for this card")
            return BindingOutcome(False, None, None)

        existing = session.execute(
            select(model).where(
                model.card_id == card.id,
                getattr(model, field_name) == field_value,
            )
        ).scalar_one_or_none()

        limit_value = limit or 0
        used_count = session.execute(
            select(func.count()).select_from(model).where(model.card_id == card.id)
        ).scalar_one()

        if existing:
            remaining_after = (
                max(limit_value - used_count, 0) if limit_value > 0 else None
            )
            return BindingOutcome(False, used_count, remaining_after)

        if limit_value > 0 and used_count >= limit_value:
            raise QuotaExceededError(f"{label} binding limit exceeded")

        used_after = used_count + 1
        remaining_after = (
            max(limit_value - used_after, 0) if limit_value > 0 else None
        )
        return BindingOutcome(True, used_after, remaining_after)

    def _append_success_log(
        self, session: Session, card: Card, payload: AuthRequest, response: AuthResponse
    ) -> None:
        log_entry = CardUseLog(
            card_id=card.id,
            card_code=card.code,
            success=True,
            message="Authorization successful",
            ip=payload.ip,
            device_id=payload.device_id,
            remaining_uses=response.remaining_uses,
            expires_at=response.expires_at,
        )
        session.add(log_entry)

    def _log_failure(
        self,
        session: Session,
        card: Optional[Card],
        payload: AuthRequest,
        message: str,
        *,
        commit: bool = False,
    ) -> None:
        try:
            card_code = card.code if card else payload.card_code
            logger.warning(
                "Authorization failed for card_code=%s ip=%s device=%s reason=%s",
                card_code,
                payload.ip,
                payload.device_id,
                message,
            )
            log_entry = CardUseLog(
                card_id=card.id if card else None,
                card_code=card_code,
                success=False,
                message=message,
                ip=payload.ip,
                device_id=payload.device_id,
                remaining_uses=card.remaining_uses if card else None,
                expires_at=card.expires_at if card else None,
            )
            session.add(log_entry)
            if commit:
                session.commit()
        except Exception:  # pragma: no cover
            session.rollback()
            logger.exception("Failed to log authorization failure")

    def _build_lock_key(self, payload: AuthRequest) -> str:
        device_component = payload.device_id or "no-device"
        return f"lock:auth:{payload.card_code}:{payload.ip}:{device_component}"

    def _load_card(self, session: Session, code: str) -> Card:
        cache_key = self._card_cache_key(code)
        cached = self._redis.get(cache_key)
        if cached:
            try:
                cache_data = json.loads(cached)
                card_id = cache_data.get("id")
                if card_id:
                    card = session.get(Card, card_id)
                    if card:
                        return card
            except (ValueError, TypeError):
                logger.debug("Ignoring corrupt cache entry for %s", code)

        card = session.execute(select(Card).where(Card.code == code)).scalar_one_or_none()
        if not card:
            raise CardNotFoundError("Card not found")
        return card

    def _cache_card(self, card: Card) -> None:
        cache_key = self._card_cache_key(card.code)
        payload = {
            "id": card.id,
            "code": card.code,
            "type": card.type.value,
            "status": card.status.value,
            "remaining_uses": card.remaining_uses,
            "expires_at": card.expires_at.isoformat() if card.expires_at else None,
            "activated_at": card.activated_at.isoformat() if card.activated_at else None,
            "ip_limit": card.ip_limit,
            "device_limit": card.device_limit,
            "valid_days": card.valid_days,
        }
        self._redis.set(cache_key, json.dumps(payload), ex=self.CACHE_TTL_SECONDS)

    def _invalidate_cache(self, code: str) -> None:
        self._redis.delete(self._card_cache_key(code))

    def _card_cache_key(self, code: str) -> str:
        return f"card:{code}"

    def _build_response(
        self, card: Card, ip_outcome: BindingOutcome, device_outcome: BindingOutcome
    ) -> AuthResponse:
        ip_limit = card.ip_limit if card.ip_limit and card.ip_limit > 0 else None
        device_limit = (
            card.device_limit if card.device_limit and card.device_limit > 0 else None
        )
        return AuthResponse(
            card_code=card.code,
            card_type=card.type,
            remaining_uses=card.remaining_uses,
            expires_at=card.expires_at,
            activated_at=card.activated_at,
            ip_limit=ip_limit,
            ip_remaining=ip_outcome.remaining_after,
            device_limit=device_limit,
            device_remaining=device_outcome.remaining_after,
        )
