from typing import Optional

from bson import ObjectId
from fastapi import APIRouter, Depends, HTTPException, Query
from pydantic import AfterValidator, BaseModel, Field, StringConstraints
from typing import Annotated

from ..common import DateStr, opt, student_class, today_ist, valid_date
from ..db import get_db
from ..deps import ensure_access, get_current_user, is_admin, require_teacher, student_filter
from ..schemas import Section, Short
from ..utils import now, parse_oid
from . import notifications

router = APIRouter(prefix="/homework", tags=["homework"])

Subject = Annotated[str, StringConstraints(strip_whitespace=True, min_length=1, max_length=40)]
Title = Annotated[str, StringConstraints(strip_whitespace=True, min_length=1, max_length=100)]


def _url(v: Optional[str]) -> Optional[str]:
    v = opt(v)
    if v and not v.lower().startswith(("http://", "https://")):
        raise ValueError("attachment link must start with http:// or https://")
    return v


class HomeworkIn(BaseModel):
    class_name: Short
    section: Section  # a section letter, or "ALL" for every section of the class
    subject: Subject
    title: Title
    description: str = Field("", max_length=2000)
    due_date: DateStr
    attachment_url: Annotated[Optional[str], AfterValidator(_url), Field(max_length=500)] = None
    attachment_id: Optional[str] = Field(None, max_length=40)
    attachment_name: Optional[str] = Field(None, max_length=120)


class HomeworkOut(BaseModel):
    id: str
    class_name: str
    section: str
    subject: str
    title: str
    description: str
    due_date: str
    attachment_url: Optional[str] = None
    attachment_id: Optional[str] = None
    attachment_name: Optional[str] = None
    done: Optional[bool] = None  # student view
    overdue: bool = False
    done_count: Optional[int] = None  # teacher view


class DoneBody(BaseModel):
    done: bool


def _out(d: dict, **extra) -> HomeworkOut:
    return HomeworkOut(
        id=str(d["_id"]), class_name=d["class_name"], section=d["section"], subject=d["subject"],
        title=d["title"], description=d.get("description", ""), due_date=d["due_date"],
        attachment_url=d.get("attachment_url"), attachment_id=d.get("attachment_id"),
        attachment_name=d.get("attachment_name"), overdue=d["due_date"] < today_ist(), **extra,
    )


def _scope_check(user: dict, class_name: str, section: str) -> None:
    if section == "ALL":
        # every section of the class: only admins, or a teacher who has all its sections
        if not is_admin(user) and not any(p.startswith(f"{class_name}-") for p in user.get("classes", [])):
            raise HTTPException(403, "This class is not assigned to you")
        return
    ensure_access(user, class_name, section)


def _list_filter(user: dict) -> dict:
    if is_admin(user):
        return {}
    ors = []
    for p in user.get("classes", []):
        c, s = p.split("-", 1)
        ors.append({"class_name": c, "section": {"$in": [s, "ALL"]}})
    return {"$or": ors} if ors else {"_id": None}


async def _check_file(file_id: Optional[str]):
    if file_id and not await get_db().files.find_one({"_id": parse_oid(file_id)}, {"_id": 1}):
        raise HTTPException(400, "Attached file not found. Upload it again.")


@router.post("", response_model=HomeworkOut, status_code=201)
async def create(body: HomeworkIn, teacher: dict = Depends(require_teacher)):
    valid_date(body.due_date)
    _scope_check(teacher, body.class_name, body.section)
    await _check_file(body.attachment_id)
    doc = {**body.model_dump(), "created_at": now(), "created_by": teacher["_id"]}
    res = await get_db().homework.insert_one(doc)
    doc["_id"] = res.inserted_id
    await notifications.push(
        await notifications.class_student_ids(body.class_name, body.section), "homework",
        f"New homework: {body.title}", f"{body.subject} · due {body.due_date}",
    )
    return _out(doc, done_count=0)


@router.get("", response_model=list[HomeworkOut])
async def list_all(
    user: dict = Depends(require_teacher),
    class_name: Optional[str] = None,
    section: Optional[str] = None,
    page: int = Query(1, ge=1),
    page_size: int = Query(30, ge=1, le=100),
):
    db = get_db()
    q: dict = _list_filter(user)
    if class_name:
        q["class_name"] = class_name
    if section:
        q["section"] = section.upper()
    docs = (
        await db.homework.find(q).sort("due_date", -1).skip((page - 1) * page_size).limit(page_size)
        .to_list(length=page_size)
    )
    out = []
    for d in docs:
        n = await db.homework_done.count_documents({"homework_id": str(d["_id"])})
        out.append(_out(d, done_count=n))
    return out


@router.put("/{hw_id}", response_model=HomeworkOut)
async def update(hw_id: str, body: HomeworkIn, user: dict = Depends(require_teacher)):
    valid_date(body.due_date)
    _scope_check(user, body.class_name, body.section)
    await _check_file(body.attachment_id)
    db = get_db()
    oid = parse_oid(hw_id)
    old = await db.homework.find_one({"_id": oid})
    if not old:
        raise HTTPException(404, "Homework not found")
    _scope_check(user, old["class_name"], old["section"])
    res = await db.homework.find_one_and_update({"_id": oid}, {"$set": body.model_dump()}, return_document=True)
    if not res:
        raise HTTPException(404, "Homework not found")
    return _out(res)


@router.delete("/{hw_id}")
async def delete(hw_id: str, user: dict = Depends(require_teacher)):
    db = get_db()
    oid = parse_oid(hw_id)
    old = await db.homework.find_one({"_id": oid})
    if not old:
        raise HTTPException(404, "Homework not found")
    _scope_check(user, old["class_name"], old["section"])
    hw = await db.homework.find_one_and_delete({"_id": oid})
    if not hw:
        raise HTTPException(404, "Homework not found")
    if hw.get("attachment_id"):
        await db.files.delete_one({"_id": parse_oid(hw["attachment_id"])})
    await db.homework_done.delete_many({"homework_id": str(oid)})
    return {"ok": True}


async def student_homework(db, user: dict) -> list[HomeworkOut]:
    cls, sec = student_class(user)
    docs = await db.homework.find(
        {"class_name": cls, "section": {"$in": [sec, "ALL"]}}
    ).to_list(length=300)
    done = {
        d["homework_id"]
        for d in await db.homework_done.find({"student_id": str(user["_id"])}).to_list(length=2000)
    }
    docs.sort(key=lambda d: d["due_date"])
    return [_out(d, done=str(d["_id"]) in done) for d in docs]


@router.get("/me", response_model=list[HomeworkOut])
async def my_homework(user: dict = Depends(get_current_user)):
    if user["role"] != "student":
        raise HTTPException(403, "Students only")
    return await student_homework(get_db(), user)


@router.post("/{hw_id}/done")
async def mark_done(hw_id: str, body: DoneBody, user: dict = Depends(get_current_user)):
    if user["role"] != "student":
        raise HTTPException(403, "Students only")
    db = get_db()
    oid = parse_oid(hw_id)
    hw = await db.homework.find_one({"_id": oid})
    cls, sec = student_class(user)
    if not hw or hw["class_name"] != cls or hw["section"] not in (sec, "ALL"):
        raise HTTPException(404, "Homework not found")
    key = {"student_id": str(user["_id"]), "homework_id": str(oid)}
    if body.done:
        await db.homework_done.update_one(key, {"$set": {"at": now()}}, upsert=True)
    else:
        await db.homework_done.delete_one(key)
    return {"done": body.done}
