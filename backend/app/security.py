import secrets
import time
import uuid
from collections import defaultdict, deque
from datetime import datetime, timedelta, timezone

import bcrypt
import jwt
from fastapi import HTTPException
from starlette.concurrency import run_in_threadpool

from .config import settings

# No look-alike characters (0/O, 1/l/I) so teachers can read passwords out loud
_ALPHABET = "abcdefghjkmnpqrstuvwxyzABCDEFGHJKLMNPQRSTUVWXYZ23456789"


def hash_password(password: str) -> str:
    return bcrypt.hashpw(password.encode(), bcrypt.gensalt(rounds=12)).decode()


def verify_password(password: str, hashed: str) -> bool:
    try:
        return bcrypt.checkpw(password.encode(), hashed.encode())
    except ValueError:
        return False


# bcrypt is CPU heavy: never run it directly on the event loop
async def ahash(password: str) -> str:
    return await run_in_threadpool(hash_password, password)


async def averify(password: str, hashed: str) -> bool:
    return await run_in_threadpool(verify_password, password, hashed)


# Used when the username does not exist, so response time does not reveal valid usernames
DUMMY_HASH = hash_password("timing-equalisation-dummy")


def generate_password(length: int = 8) -> str:
    return "".join(secrets.choice(_ALPHABET) for _ in range(length))


def _now() -> datetime:
    return datetime.now(timezone.utc)


def create_access_token(user_id: str) -> str:
    now = _now()
    payload = {
        "sub": user_id,
        "type": "access",
        "iat": now,
        "exp": now + timedelta(minutes=settings.access_token_minutes),
    }
    return jwt.encode(payload, settings.jwt_secret, algorithm="HS256")


def create_refresh_token(user_id: str) -> tuple[str, str, datetime]:
    now = _now()
    jti = uuid.uuid4().hex
    exp = now + timedelta(days=settings.refresh_token_days)
    payload = {"sub": user_id, "type": "refresh", "jti": jti, "iat": now, "exp": exp}
    return jwt.encode(payload, settings.jwt_secret, algorithm="HS256"), jti, exp


def decode_token(token: str, expected_type: str) -> dict:
    """Raises jwt.PyJWTError / ValueError when invalid."""
    payload = jwt.decode(
        token, settings.jwt_secret, algorithms=["HS256"], options={"require": ["exp", "sub"]}
    )
    if payload.get("type") != expected_type:
        raise ValueError("wrong token type")
    return payload


class LoginRateLimiter:
    """In-memory sliding window limiter for FAILED logins.

    Good for a single uvicorn process. With several workers each has its own counter;
    move this to Redis/Mongo if you scale out.
    """

    def __init__(self) -> None:
        self._fails: dict[str, deque[float]] = defaultdict(deque)

    def _prune(self, key: str, window: int) -> deque[float]:
        q = self._fails[key]
        cutoff = time.monotonic() - window
        while q and q[0] < cutoff:
            q.popleft()
        if not q:
            self._fails.pop(key, None)
            return deque()
        return q

    def check(self, key: str, limit: int, window: int) -> None:
        q = self._prune(key, window)
        if len(q) >= limit:
            retry = max(1, int(window - (time.monotonic() - q[0])))
            raise HTTPException(
                status_code=429,
                detail=f"Too many failed attempts. Try again in {retry} seconds.",
                headers={"Retry-After": str(retry)},
            )

    def fail(self, key: str) -> None:
        self._fails[key].append(time.monotonic())
        if len(self._fails) > 20000:  # crude memory guard
            self._fails.clear()

    def reset(self, key: str) -> None:
        self._fails.pop(key, None)


limiter = LoginRateLimiter()
