import logging

from fastapi import Depends, FastAPI, HTTPException
from sqlalchemy.orm import Session

from app.database import Base, engine, get_db
from app.redis_client import create_redis_client
from app.schemas import AuthRequest, AuthResponse
from app.services.auth_service import AuthService, AuthServiceError

logging.basicConfig(level=logging.INFO)

app = FastAPI(title="Card Authorization Service", version="1.0.0")

Base.metadata.create_all(bind=engine)

_redis_client = create_redis_client()
_auth_service = AuthService(_redis_client)


def get_auth_service() -> AuthService:
    return _auth_service


@app.post("/api/card/auth", response_model=AuthResponse)
def authorize_card(
    request: AuthRequest,
    db: Session = Depends(get_db),
    service: AuthService = Depends(get_auth_service),
) -> AuthResponse:
    try:
        return service.authenticate(db, request)
    except AuthServiceError as exc:
        raise HTTPException(status_code=exc.status_code, detail=exc.message)
