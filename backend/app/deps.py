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


def is_admin(user: dict) -> bool:
    # Teachers created before class-scoping existed have no flag: they stay admins.
    return user.get("role") == "teacher" and user.get("is_admin", True)


async def require_admin(user: dict = Depends(require_teacher)) -> dict:
    if not is_admin(user):
        raise HTTPException(status_code=403, detail="Admin access required")
    return user


def allowed_pairs(user: dict) -> set[str]:
    return set(user.get("classes", []))


def can_access(user: dict, class_name: str, section: str) -> bool:
    return is_admin(user) or f"{class_name}-{str(section).upper()}" in allowed_pairs(user)


def ensure_access(user: dict, class_name: str, section: str) -> None:
    if not can_access(user, class_name, section):
        raise HTTPException(status_code=403, detail="This class is not assigned to you")


def student_filter(user: dict) -> dict:
    """Mongo filter limiting student documents to those the teacher may see."""
    if is_admin(user):
        return {}
    pairs = [p.split("-", 1) for p in allowed_pairs(user)]
    if not pairs:
        return {"_id": None}
    return {"$or": [{"class_name": c, "section": s} for c, s in pairs]}


async def get_scoped_student(user: dict, student_id: str) -> dict:
    """Fetch a student, or 404/403 if missing / outside the teacher's classes."""
    from .utils import parse_oid
    s = await get_db().users.find_one({"_id": parse_oid(student_id), "role": "student"})
    if not s:
        raise HTTPException(status_code=404, detail="Student not found")
    ensure_access(user, s.get("class_name", ""), s.get("section", ""))
    return s
