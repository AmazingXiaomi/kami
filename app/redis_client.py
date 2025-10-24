import logging
import os
from typing import Protocol

import fakeredis
from redis import Redis

logger = logging.getLogger(__name__)


class RedisLike(Protocol):
    def get(self, name: str): ...

    def set(self, name: str, value, ex=None, px=None, nx=False, xx=False): ...

    def setex(self, name: str, time, value): ...

    def delete(self, *names): ...

    def eval(self, script: str, numkeys: int, *keys_and_args): ...


def create_redis_client() -> RedisLike:
    url = os.getenv("REDIS_URL")
    if url:
        logger.info("Connecting to redis using REDIS_URL")
        return Redis.from_url(url, decode_responses=True)
    logger.warning("REDIS_URL not provided; falling back to in-memory fakeredis instance")
    return fakeredis.FakeStrictRedis(decode_responses=True)
