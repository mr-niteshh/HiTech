from datetime import datetime, timezone

from bson import ObjectId
from bson.errors import InvalidId
from fastapi import HTTPException

from .schemas import UserOut


def now() -> datetime:
    return datetime.now(timezone.utc)


def parse_oid(value: str) -> ObjectId:
    try:
        return ObjectId(value)
    except (InvalidId, TypeError):
        raise HTTPException(status_code=404, detail="Not found")


def user_out(doc: dict) -> UserOut:
    """Whitelist fields: password_hash can never leak through this."""
    return UserOut(
        id=str(doc["_id"]),
        username=doc["username"],
        full_name=doc["full_name"],
        role=doc["role"],
        is_active=doc.get("is_active", True),
        roll_no=doc.get("roll_no"),
        class_name=doc.get("class_name"),
        section=doc.get("section"),
        parent_phone=doc.get("parent_phone"),
        created_at=doc.get("created_at"),
        is_admin=(doc.get("is_admin", True) if doc["role"] == "teacher" else None),
        classes=(doc.get("classes", []) if doc["role"] == "teacher" else None),
    )


async def revoke_user_tokens(db, user_id: ObjectId) -> None:
    await db.refresh_tokens.update_many(
        {"user_id": str(user_id), "revoked": False}, {"$set": {"revoked": True}}
    )
