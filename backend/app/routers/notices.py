from datetime import datetime
from typing import Annotated, Optional

from fastapi import APIRouter, Depends, HTTPException, Query
from pydantic import BaseModel, Field, StringConstraints

from ..db import get_db
from ..deps import get_current_user, is_admin, require_teacher
from ..utils import now, parse_oid
from . import notifications

router = APIRouter(prefix="/notices", tags=["notices"])


class NoticeIn(BaseModel):
    title: Annotated[str, StringConstraints(strip_whitespace=True, min_length=1, max_length=120)]
    body: Annotated[str, StringConstraints(strip_whitespace=True, min_length=1, max_length=3000)]
    class_name: Optional[Annotated[str, StringConstraints(strip_whitespace=True, max_length=20)]] = Field(
        None, description="empty = whole school"
    )


class NoticeOut(BaseModel):
    id: str
    title: str
    body: str
    class_name: Optional[str] = None
    author: str
    created_at: datetime


def _out(d: dict) -> NoticeOut:
    return NoticeOut(
        id=str(d["_id"]), title=d["title"], body=d["body"], class_name=d.get("class_name"),
        author=d.get("author", ""), created_at=d["created_at"],
    )


async def latest_for(user: dict, limit: int) -> list[NoticeOut]:
    q: dict = {}
    if user["role"] == "student":
        q = {"$or": [{"class_name": None}, {"class_name": user.get("class_name")}]}
    elif not is_admin(user):
        classes = sorted({c.split("-", 1)[0] for c in user.get("classes", [])})
        q = {"$or": [{"class_name": None}, {"class_name": {"$in": classes}}, {"created_by": user["_id"]}]}
    docs = await get_db().notices.find(q).sort("created_at", -1).limit(limit).to_list(length=limit)
    return [_out(d) for d in docs]


@router.get("", response_model=list[NoticeOut])
async def list_notices(limit: int = Query(50, ge=1, le=100), user: dict = Depends(get_current_user)):
    return await latest_for(user, limit)


@router.post("", response_model=NoticeOut, status_code=201)
async def create_notice(body: NoticeIn, teacher: dict = Depends(require_teacher)):
    if not is_admin(teacher):
        mine = {c.split("-", 1)[0] for c in teacher.get("classes", [])}
        if not body.class_name or body.class_name not in mine:
            raise HTTPException(403, "You can post notices only to your own classes")
    doc = {
        "title": body.title, "body": body.body, "class_name": body.class_name or None,
        "author": teacher["full_name"], "created_at": now(), "created_by": teacher["_id"],
    }
    res = await get_db().notices.insert_one(doc)
    doc["_id"] = res.inserted_id
    ids = await notifications.class_student_ids(body.class_name) if body.class_name else await notifications.all_student_ids()
    await notifications.push(ids, "notice", f"Notice: {body.title}", body.body[:140])
    return _out(doc)


@router.delete("/{notice_id}")
async def delete_notice(notice_id: str, user: dict = Depends(require_teacher)):
    q: dict = {"_id": parse_oid(notice_id)}
    if not is_admin(user):
        q["created_by"] = user["_id"]
    res = await get_db().notices.delete_one(q)
    if res.deleted_count == 0:
        raise HTTPException(404, "Notice not found")
    return {"ok": True}
