from fastapi import APIRouter, Depends, HTTPException
from pymongo.errors import DuplicateKeyError

from ..db import get_db
from ..deps import require_admin
from ..schemas import TeacherCreate, TeacherUpdate, UserOut
from ..security import ahash
from ..utils import now, parse_oid, revoke_user_tokens, user_out

router = APIRouter(prefix="/teachers", tags=["teachers"], dependencies=[Depends(require_admin)])


@router.get("", response_model=list[UserOut])
async def list_teachers():
    docs = await get_db().users.find({"role": "teacher"}).sort("full_name", 1).to_list(length=500)
    return [user_out(d) for d in docs]


@router.post("", response_model=UserOut, status_code=201)
async def create_teacher(body: TeacherCreate, me: dict = Depends(require_admin)):
    db = get_db()
    if await db.users.find_one({"username": body.username}, {"_id": 1}):
        raise HTTPException(409, f"Username '{body.username}' is already taken")
    doc = {
        "username": body.username,
        "full_name": body.full_name,
        "role": "teacher",
        "is_active": True,
        "is_admin": body.is_admin,
        "classes": body.classes,
        "password_hash": await ahash(body.password),
        "created_at": now(),
        "created_by": me["_id"],
    }
    try:
        res = await db.users.insert_one(doc)
    except DuplicateKeyError:
        raise HTTPException(409, "Username already taken")
    doc["_id"] = res.inserted_id
    return user_out(doc)


@router.patch("/{teacher_id}", response_model=UserOut)
async def update_teacher(teacher_id: str, body: TeacherUpdate, me: dict = Depends(require_admin)):
    db = get_db()
    oid = parse_oid(teacher_id)
    patch = {k: v for k, v in body.model_dump(exclude_unset=True).items() if v is not None}
    if not patch:
        raise HTTPException(400, "Nothing to update")
    if oid == me["_id"] and (patch.get("is_active") is False or patch.get("is_admin") is False):
        raise HTTPException(400, "You cannot disable or demote your own account")
    doc = await db.users.find_one({"_id": oid, "role": "teacher"})
    if not doc:
        raise HTTPException(404, "Teacher not found")
    await db.users.update_one({"_id": oid}, {"$set": patch})
    if patch.get("is_active") is False:
        await revoke_user_tokens(db, oid)
    return user_out({**doc, **patch})


@router.delete("/{teacher_id}")
async def delete_teacher(teacher_id: str, me: dict = Depends(require_admin)):
    db = get_db()
    oid = parse_oid(teacher_id)
    if oid == me["_id"]:
        # Also guarantees at least one admin always remains
        raise HTTPException(400, "You cannot delete your own account")
    res = await db.users.delete_one({"_id": oid, "role": "teacher"})
    if res.deleted_count == 0:
        raise HTTPException(404, "Teacher not found")
    await db.refresh_tokens.delete_many({"user_id": str(oid)})
    return {"ok": True}
