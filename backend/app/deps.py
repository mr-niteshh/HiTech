from bson import ObjectId
from bson.errors import InvalidId
from fastapi import Depends, HTTPException
from fastapi.security import HTTPAuthorizationCredentials, HTTPBearer
import jwt

from .db import get_db
from .security import decode_token

_bearer = HTTPBearer(auto_error=False)


def _unauth(detail: str = "Invalid or expired token") -> HTTPException:
    return HTTPException(status_code=401, detail=detail, headers={"WWW-Authenticate": "Bearer"})


async def get_current_user(creds: HTTPAuthorizationCredentials | None = Depends(_bearer)) -> dict:
    if creds is None:
        raise _unauth("Not authenticated")
    try:
        payload = decode_token(creds.credentials, "access")
        oid = ObjectId(payload["sub"])
    except (jwt.PyJWTError, ValueError, InvalidId, KeyError):
        raise _unauth()
    # Role and active flag come from the DB on every request, so disabling a user
    # or changing a role takes effect immediately, not when the token expires.
    user = await get_db().users.find_one({"_id": oid})
    if not user or not user.get("is_active", True):
        raise _unauth("Account not found or disabled")
    return user


async def require_teacher(user: dict = Depends(get_current_user)) -> dict:
    if user.get("role") != "teacher":
        raise HTTPException(status_code=403, detail="Teacher access required")
    return user
