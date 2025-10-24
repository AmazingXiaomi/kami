import fakeredis
import pytest
from fastapi.testclient import TestClient
from sqlalchemy import create_engine, select
from sqlalchemy.orm import Session, sessionmaker

from app.database import Base, get_db
from app.main import app, get_auth_service
from app.models import Card, CardStatus, CardType, CardUseLog, CardIP
from app.services.auth_service import AuthService


@pytest.fixture
def test_client() -> TestClient:
    engine = create_engine("sqlite:///:memory:", connect_args={"check_same_thread": False}, future=True)
    TestingSessionLocal = sessionmaker(bind=engine, autocommit=False, autoflush=False, future=True)
    Base.metadata.create_all(bind=engine)

    redis_client = fakeredis.FakeStrictRedis(decode_responses=True)
    auth_service = AuthService(redis_client)

    def override_get_db():
        db = TestingSessionLocal()
        try:
            yield db
        finally:
            db.close()

    app.dependency_overrides[get_db] = override_get_db
    app.dependency_overrides[get_auth_service] = lambda: auth_service

    client = TestClient(app)
    client.testing_session_factory = TestingSessionLocal  # type: ignore[attr-defined]
    client.redis_client = redis_client  # type: ignore[attr-defined]
    yield client

    client.close()
    app.dependency_overrides.clear()
    Base.metadata.drop_all(bind=engine)


def _session(client: TestClient) -> Session:
    return client.testing_session_factory()  # type: ignore[attr-defined]


def test_authorize_combo_card_success(test_client: TestClient) -> None:
    client = test_client
    with _session(client) as session:
        card = Card(
            code="CARD-001",
            type=CardType.COMBO,
            status=CardStatus.ACTIVE,
            valid_days=2,
            total_uses=5,
            remaining_uses=5,
            ip_limit=2,
            device_limit=2,
        )
        session.add(card)
        session.commit()

    response = client.post(
        "/api/card/auth",
        json={"card_code": "CARD-001", "ip": "203.0.113.1", "device_id": "dev-1"},
    )

    assert response.status_code == 200
    payload = response.json()
    assert payload["remaining_uses"] == 4
    assert payload["ip_remaining"] == 1
    assert payload["device_remaining"] == 1
    assert payload["expires_at"] is not None

    with _session(client) as session:
        db_card: Card = session.execute(
            select(Card).where(Card.code == "CARD-001")
        ).scalar_one()
        assert db_card.remaining_uses == 4
        assert db_card.activated_at is not None
        assert db_card.expires_at is not None
        ip_entries = session.execute(
            select(CardIP).where(CardIP.card_id == db_card.id, CardIP.ip == "203.0.113.1")
        ).scalars().all()
        assert len(ip_entries) == 1
        logs = session.execute(
            select(CardUseLog).where(CardUseLog.card_id == db_card.id)
        ).scalars().all()
        assert len(logs) == 1
        assert logs[0].success is True

    cached = client.redis_client.get("card:CARD-001")  # type: ignore[attr-defined]
    assert cached is not None


def test_authorize_ip_limit_exceeded(test_client: TestClient) -> None:
    client = test_client
    with _session(client) as session:
        card = Card(
            code="CARD-002",
            type=CardType.COUNT,
            status=CardStatus.ACTIVE,
            total_uses=3,
            remaining_uses=3,
            ip_limit=1,
            device_limit=5,
        )
        session.add(card)
        session.commit()

    first = client.post(
        "/api/card/auth",
        json={"card_code": "CARD-002", "ip": "198.51.100.10", "device_id": "dev-A"},
    )
    assert first.status_code == 200

    second = client.post(
        "/api/card/auth",
        json={"card_code": "CARD-002", "ip": "198.51.100.11", "device_id": "dev-B"},
    )
    assert second.status_code == 403
    assert second.json()["detail"] == "IP binding limit exceeded"

    with _session(client) as session:
        db_card: Card = session.execute(
            select(Card).where(Card.code == "CARD-002")
        ).scalar_one()
        # remaining uses should have been deducted only once
        assert db_card.remaining_uses == 2
        failure_logs = session.execute(
            select(CardUseLog).where(CardUseLog.card_code == "CARD-002").order_by(CardUseLog.timestamp)
        ).scalars().all()
        assert len(failure_logs) == 2
        assert failure_logs[-1].success is False
        assert failure_logs[-1].message == "IP binding limit exceeded"


def test_authorize_invalid_card_returns_404(test_client: TestClient) -> None:
    client = test_client
    response = client.post(
        "/api/card/auth",
        json={"card_code": "UNKNOWN", "ip": "192.0.2.1", "device_id": "dev-X"},
    )

    assert response.status_code == 404
    assert response.json()["detail"] == "Card not found"

    with _session(client) as session:
        logs = session.execute(select(CardUseLog)).scalars().all()
        assert len(logs) == 1
        assert logs[0].success is False
        assert logs[0].card_code == "UNKNOWN"
