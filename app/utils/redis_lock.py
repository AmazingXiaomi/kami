import logging
import uuid

from app.redis_client import RedisLike

logger = logging.getLogger(__name__)


class RedisLockNotAcquired(RuntimeError):
    """Raised when a redis lock cannot be acquired."""


class RedisLock:
    def __init__(self, redis_client: RedisLike, key: str, ttl_seconds: int = 3) -> None:
        self._redis = redis_client
        self._key = key
        self._ttl = ttl_seconds
        self._token = str(uuid.uuid4())

    def __enter__(self) -> "RedisLock":
        acquired = self._redis.set(self._key, self._token, ex=self._ttl, nx=True)
        if not acquired:
            logger.debug("Redis lock not acquired for key %s", self._key)
            raise RedisLockNotAcquired(f"Lock for key {self._key} already held")
        return self

    def __exit__(self, exc_type, exc, exc_tb) -> None:  # type: ignore[override]
        try:
            self.release()
        except Exception as release_error:  # pragma: no cover
            logger.warning(
                "Failed releasing redis lock for key %s: %s", self._key, release_error
            )

    def release(self) -> None:
        unlock_script = """
        if redis.call('get', KEYS[1]) == ARGV[1] then
            return redis.call('del', KEYS[1])
        else
            return 0
        end
        """
        self._redis.eval(unlock_script, 1, self._key, self._token)
