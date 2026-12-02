import csv
import io
import re

from fastapi import APIRouter, Depends, File, HTTPException, Query, UploadFile
from pydantic import ValidationError
from pymongo.errors import DuplicateKeyError

from ..db import get_db
from ..deps import ensure_access, get_scoped_student, is_admin, require_teacher, student_filter
from ..schemas import (
    BulkError,
    BulkResult,
    Page,
    PasswordResetRequest,
    PasswordResetResponse,
    StudentCreate,
    StudentCreated,
    StudentUpdate,
    UserOut,
)
from ..security import ahash, generate_password
from ..utils import now, parse_oid, revoke_user_tokens, user_out

# Every route in this file is teacher-only
router = APIRouter(prefix="/students", tags=["students"], dependencies=[Depends(require_teacher)])

MAX_CSV_BYTES = 1_000_000
MAX_CSV_ROWS = 200  # bcrypt is slow on purpose; keep a bulk import short


async def _create_student(db, data: StudentCreate, teacher: dict) -> StudentCreated:
    if await db.users.find_one({"username": data.username}, {"_id": 1}):
        raise HTTPException(409, f"Username '{data.username}' is already taken")
    if await db.users.find_one(
        {
            "role": "student",
            "class_name": data.class_name,
            "section": data.section,
            "roll_no": data.roll_no,
        },
        {"_id": 1},
    ):
        raise HTTPException(
            409, f"Roll no {data.roll_no} already exists in class {data.class_name}-{data.section}"
        )

    generated = None if data.password else generate_password()
    doc = {
        "username": data.username,
        "full_name": data.full_name,
        "role": "student",
        "is_active": True,
        "roll_no": data.roll_no,
        "class_name": data.class_name,
        "section": data.section,
        "parent_phone": data.parent_phone,
        "password_hash": await ahash(data.password or generated),
        "created_at": now(),
        "created_by": teacher["_id"],
    }
    try:
        res = await db.users.insert_one(doc)
    except DuplicateKeyError:
        raise HTTPException(409, "Username or roll number already exists")
    doc["_id"] = res.inserted_id
    return StudentCreated(student=user_out(doc), generated_password=generated)


@router.post("", response_model=StudentCreated, status_code=201)
async def create_student(body: StudentCreate, teacher: dict = Depends(require_teacher)):
    ensure_access(teacher, body.class_name, body.section)
    return await _create_student(get_db(), body, teacher)


@router.get("", response_model=Page)
async def list_students(
    user: dict = Depends(require_teacher),
    search: str | None = Query(None, max_length=60),
    class_name: str | None = Query(None, max_length=20),
    page: int = Query(1, ge=1),
    page_size: int = Query(20, ge=1, le=100),
):
    db = get_db()
    q: dict = {"role": "student", **student_filter(user)}
    if class_name:
        q = {"$and": [q, {"class_name": class_name}]}
    if search and search.strip():
        pat = re.escape(search.strip())
        q = {"$and": [q, {"$or": [
            {f: {"$regex": pat, "$options": "i"}} for f in ("full_name", "username", "roll_no")
        ]}]}
    total = await db.users.count_documents(q)
    cursor = (
        db.users.find(q)
        .sort([("class_name", 1), ("section", 1), ("full_name", 1)])
        .skip((page - 1) * page_size)
        .limit(page_size)
    )
    docs = await cursor.to_list(length=page_size)
    return Page(items=[user_out(d) for d in docs], total=total, page=page, page_size=page_size)


# NOTE: static paths must be declared before "/{student_id}"
@router.get("/classes", response_model=list[str])
async def list_classes(user: dict = Depends(require_teacher)):
    values = await get_db().users.distinct("class_name", {"role": "student", **student_filter(user)})
    return sorted((v for v in values if v), key=lambda s: (len(s), s))


@router.get("/sections", response_model=list[str])
async def list_sections(class_name: str, user: dict = Depends(require_teacher)):
    values = await get_db().users.distinct(
        "section", {"role": "student", "class_name": class_name, **student_filter(user)}
    )
    return sorted(v for v in values if v)


@router.get("/class-sections", response_model=list[str])
async def list_class_sections(user: dict = Depends(require_teacher)):
    """All "10-A" style pairs. Admin: every pair in use; teacher: only assigned ones."""
    docs = await get_db().users.find({"role": "student"}, {"class_name": 1, "section": 1}).to_list(length=20000)
    pairs = {f"{d['class_name']}-{d['section']}" for d in docs if d.get("class_name") and d.get("section")}
    if not is_admin(user):
        pairs |= set(user.get("classes", []))
        pairs &= set(user.get("classes", []))
    return sorted(pairs, key=lambda s: (len(s.split("-")[0]), s))


@router.post("/bulk", response_model=BulkResult)
async def bulk_create(file: UploadFile = File(...), teacher: dict = Depends(require_teacher)):
    """CSV columns: full_name,roll_no,class_name,section,parent_phone,username[,password]"""
    raw = await file.read(MAX_CSV_BYTES + 1)
    if len(raw) > MAX_CSV_BYTES:
        raise HTTPException(413, "CSV file is too large (max 1 MB)")
    try:
        reader = csv.DictReader(io.StringIO(raw.decode("utf-8-sig")))
        headers = {h.strip().lower() for h in (reader.fieldnames or [])}
    except (UnicodeDecodeError, csv.Error):
        raise HTTPException(400, "Could not read the file. Save it as UTF-8 CSV.")
    required = {"full_name", "roll_no", "class_name", "section", "parent_phone", "username"}
    if not required <= headers:
        raise HTTPException(400, f"Missing columns: {', '.join(sorted(required - headers))}")

    db = get_db()
    created: list[StudentCreated] = []
    errors: list[BulkError] = []
    for i, row in enumerate(reader, start=2):  # row 1 is the header
        if i - 1 > MAX_CSV_ROWS:
            errors.append(BulkError(row=i, error=f"Stopped: max {MAX_CSV_ROWS} rows per upload"))
            break
        clean = {(k or "").strip().lower(): (v or "").strip() for k, v in row.items()}
        clean["password"] = clean.get("password") or None
        try:
            data = StudentCreate(**{k: clean.get(k) for k in required | {"password"}})
            ensure_access(teacher, data.class_name, data.section)
            created.append(await _create_student(db, data, teacher))
        except ValidationError as e:
            first = e.errors()[0]
            errors.append(BulkError(row=i, error=f"{first['loc'][-1]}: {first['msg']}"))
        except HTTPException as e:
            errors.append(BulkError(row=i, error=str(e.detail)))
    return BulkResult(created=created, errors=errors)


@router.get("/{student_id}", response_model=UserOut)
async def get_student(student_id: str, user: dict = Depends(require_teacher)):
    return user_out(await get_scoped_student(user, student_id))


@router.patch("/{student_id}", response_model=UserOut)
async def update_student(student_id: str, body: StudentUpdate, user: dict = Depends(require_teacher)):
    db = get_db()
    oid = parse_oid(student_id)
    patch = {k: v for k, v in body.model_dump(exclude_unset=True).items() if v is not None}
    if not patch:
        raise HTTPException(400, "Nothing to update")
    doc = await db.users.find_one({"_id": oid, "role": "student"})
    if not doc:
        raise HTTPException(404, "Student not found")
    ensure_access(user, doc.get("class_name", ""), doc.get("section", ""))
    ensure_access(user, patch.get("class_name", doc.get("class_name", "")), patch.get("section", doc.get("section", "")))

    merged = {**doc, **patch}
    if any(k in patch for k in ("roll_no", "class_name", "section")):
        clash = await db.users.find_one(
            {
                "_id": {"$ne": oid},
                "role": "student",
                "class_name": merged["class_name"],
                "section": merged["section"],
                "roll_no": merged["roll_no"],
            },
            {"_id": 1},
        )
        if clash:
            raise HTTPException(
                409,
                f"Roll no {merged['roll_no']} already exists in class "
                f"{merged['class_name']}-{merged['section']}",
            )
    try:
        await db.users.update_one({"_id": oid}, {"$set": patch})
    except DuplicateKeyError:
        raise HTTPException(409, "Roll number already exists in that class")
    if patch.get("is_active") is False:
        await revoke_user_tokens(db, oid)  # kick the student out immediately
    return user_out(merged)


@router.post("/{student_id}/reset-password", response_model=PasswordResetResponse)
async def reset_password(student_id: str, body: PasswordResetRequest | None = None, user: dict = Depends(require_teacher)):
    db = get_db()
    oid = (await get_scoped_student(user, student_id))["_id"]
    custom = body.new_password if body else None
    generated = None if custom else generate_password()
    await db.users.update_one(
        {"_id": oid}, {"$set": {"password_hash": await ahash(custom or generated)}}
    )
    await revoke_user_tokens(db, oid)
    return PasswordResetResponse(generated_password=generated)


@router.delete("/{student_id}")
async def delete_student(student_id: str, user: dict = Depends(require_teacher)):
    db = get_db()
    oid = (await get_scoped_student(user, student_id))["_id"]
    res = await db.users.delete_one({"_id": oid, "role": "student"})
    if res.deleted_count == 0:
        raise HTTPException(404, "Student not found")
    await db.refresh_tokens.delete_many({"user_id": str(oid)})
    return {"ok": True}
