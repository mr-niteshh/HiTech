"""In-app notifications. Events are written when homework / notices / attendance / fees change;
the Android app shows them in the notification center and as system notifications."""
import logging
from typing import Optional

from bson import ObjectId
from fastapi import APIRouter, Depends, Query
from pydantic import BaseModel, Field

from .. import fcm
from ..db import get_db
from ..deps import get_current_user
from ..utils import now

router = APIRouter(prefix="/notifications", tags=["notifications"])
log = logging.getLogger("hitech.notify")

KINDS = ("homework", "attendance", "notice", "fees")


class NotificationOut(BaseModel):
    id: str
    kind: str
    title: str
    body: str
    created_at: str
    read: bool


class NotificationList(BaseModel):
    items: list[NotificationOut]
    unread: int


class Prefs(BaseModel):
    homework: bool = True
    attendance: bool = True
    notice: bool = True
    fees: bool = True


async def push(user_ids: list, kind: str, title: str, body: str) -> None:
    """Create a notification for each user who has not muted this kind. Never raises."""
    try:
        if not user_ids:
            return
        db = get_db()
        users = await db.users.find({"_id": {"$in": user_ids}, "is_active": {"$ne": False}}, {"notify_prefs": 1}).to_list(length=5000)
        t = now()
        docs = [
            {"user_id": str(u["_id"]), "kind": kind, "title": title, "body": body, "created_at": t, "read": False}
            for u in users
            if u.get("notify_prefs", {}).get(kind, True)
        ]
        if docs:
            res = await db.notifications.insert_many(docs)
            if fcm.enabled():
                await fcm.notify_users(
                    [d["user_id"] for d in docs],
                    [{"user_id": d["user_id"], "id": str(i), "title": title, "body": body, "kind": kind}
                     for d, i in zip(docs, res.inserted_ids)],
                )
    except Exception:  # a failed alert must never break the real action
        log.exception("could not create notifications")


async def class_student_ids(class_name: str, section: Optional[str] = None) -> list:
    q: dict = {"role": "student", "class_name": class_name}
    if section and section != "ALL":
        q["section"] = section
    docs = await get_db().users.find(q, {"_id": 1}).to_list(length=5000)
    return [d["_id"] for d in docs]


async def all_student_ids() -> list:
    docs = await get_db().users.find({"role": "student"}, {"_id": 1}).to_list(length=20000)
    return [d["_id"] for d in docs]


def _out(d: dict) -> NotificationOut:
    return NotificationOut(
        id=str(d["_id"]), kind=d["kind"], title=d["title"], body=d["body"],
        created_at=d["created_at"].isoformat() if hasattr(d["created_at"], "isoformat") else str(d["created_at"]),
        read=d.get("read", False),
    )


@router.get("", response_model=NotificationList)
async def list_mine(
    kind: Optional[str] = None,
    unread_only: bool = False,
    limit: int = Query(50, ge=1, le=100),
    user: dict = Depends(get_current_user),
):
    db = get_db()
    uid = str(user["_id"])
    q: dict = {"user_id": uid}
    if kind in KINDS:
        q["kind"] = kind
    if unread_only:
        q["read"] = False
    docs = await db.notifications.find(q).sort("_id", -1).limit(limit).to_list(length=limit)
    unread = await db.notifications.count_documents({"user_id": uid, "read": False})
    return NotificationList(items=[_out(d) for d in docs], unread=unread)


@router.post("/read")
async def mark_all_read(user: dict = Depends(get_current_user)):
    await get_db().notifications.update_many({"user_id": str(user["_id"]), "read": False}, {"$set": {"read": True}})
    return {"ok": True}


@router.post("/{notification_id}/read")
async def mark_read(notification_id: str, user: dict = Depends(get_current_user)):
    try:
        oid = ObjectId(notification_id)
    except Exception:
        return {"ok": False}
    await get_db().notifications.update_one({"_id": oid, "user_id": str(user["_id"])}, {"$set": {"read": True}})
    return {"ok": True}


@router.get("/prefs", response_model=Prefs)
async def get_prefs(user: dict = Depends(get_current_user)):
    return Prefs(**{k: v for k, v in user.get("notify_prefs", {}).items() if k in KINDS})


@router.put("/prefs", response_model=Prefs)
async def set_prefs(body: Prefs, user: dict = Depends(get_current_user)):
    await get_db().users.update_one({"_id": user["_id"]}, {"$set": {"notify_prefs": body.model_dump()}})
    return body


class DeviceIn(BaseModel):
    token: str = Field(min_length=20, max_length=4096)


@router.post("/devices")
async def register_device(body: DeviceIn, user: dict = Depends(get_current_user)):
    """Remember this phone's push token for the signed-in user (a token belongs to one user at a time)."""
    await get_db().devices.update_one(
        {"token": body.token}, {"$set": {"user_id": str(user["_id"]), "updated_at": now()}}, upsert=True,
    )
    return {"ok": True}
