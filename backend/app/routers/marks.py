from typing import Annotated, Literal, Optional

from fastapi import APIRouter, Depends, HTTPException
from pydantic import BaseModel, Field, StringConstraints

from ..common import class_students, pct
from ..db import get_db
from ..deps import ensure_access, get_current_user, get_scoped_student, require_teacher
from ..schemas import Section, Short, UserOut
from ..utils import parse_oid, user_out

router = APIRouter(prefix="/marks", tags=["marks"])

EXAMS = ["Unit Test 1", "Unit Test 2", "Half Yearly", "Unit Test 3", "Annual"]
Exam = Literal["Unit Test 1", "Unit Test 2", "Half Yearly", "Unit Test 3", "Annual"]
Subject = Annotated[str, StringConstraints(strip_whitespace=True, min_length=1, max_length=40)]


def grade_for(percent: float) -> str:
    """CBSE-style 9 point grading by percentage."""
    for floor, g in ((91, "A1"), (81, "A2"), (71, "B1"), (61, "B2"), (51, "C1"), (41, "C2"), (33, "D")):
        if percent >= floor:
            return g
    return "E"


class Entry(BaseModel):
    student_id: str
    marks: Optional[float] = Field(None, ge=0)  # None = not entered / remove


class SaveMarks(BaseModel):
    class_name: Short
    section: Section
    exam: Exam
    subject: Subject
    max_marks: float = Field(gt=0, le=1000)
    entries: list[Entry] = Field(max_length=300)


class MarkRow(BaseModel):
    student_id: str
    full_name: str
    roll_no: str
    marks: Optional[float] = None


class MarkSheet(BaseModel):
    max_marks: Optional[float] = None
    items: list[MarkRow]


class SubjectMark(BaseModel):
    subject: str
    marks: float
    max_marks: float
    percent: float
    grade: str


class ExamCard(BaseModel):
    exam: str
    subjects: list[SubjectMark]
    total: float
    max_total: float
    percent: float
    grade: str


class ReportCards(BaseModel):
    student: UserOut
    exams: list[ExamCard]


@router.get("/exams", response_model=list[str])
async def exams(_: dict = Depends(get_current_user)):
    return EXAMS


@router.get("/class", response_model=MarkSheet)
async def get_sheet(class_name: str, section: str, exam: Exam, subject: str, user: dict = Depends(require_teacher)):
    ensure_access(user, class_name, section)
    db = get_db()
    students = await class_students(db, class_name, section.upper())
    ids = [str(s["_id"]) for s in students]
    recs = await db.marks.find({"student_id": {"$in": ids}, "exam": exam, "subject": subject.strip()}).to_list(length=500)
    by_id = {r["student_id"]: r for r in recs}
    max_marks = next((r["max_marks"] for r in recs), None)
    return MarkSheet(
        max_marks=max_marks,
        items=[
            MarkRow(
                student_id=str(s["_id"]), full_name=s["full_name"], roll_no=s.get("roll_no", ""),
                marks=by_id[str(s["_id"])]["marks"] if str(s["_id"]) in by_id else None,
            )
            for s in students
        ],
    )


@router.put("/class")
async def save_sheet(body: SaveMarks, user: dict = Depends(require_teacher)):
    ensure_access(user, body.class_name, body.section)
    db = get_db()
    allowed = {str(s["_id"]) for s in await class_students(db, body.class_name, body.section)}
    saved = 0
    for e in body.entries:
        if e.student_id not in allowed:
            raise HTTPException(400, "A student in the list is not part of this class")
        key = {"student_id": e.student_id, "exam": body.exam, "subject": body.subject}
        if e.marks is None:
            await db.marks.delete_one(key)
            continue
        if e.marks > body.max_marks:
            raise HTTPException(400, f"Marks cannot be more than {body.max_marks:g}")
        await db.marks.update_one(
            key, {"$set": {"marks": e.marks, "max_marks": body.max_marks,
                           "class_name": body.class_name, "section": body.section}}, upsert=True,
        )
        saved += 1
    return {"saved": saved}


async def build_cards(student: dict) -> ReportCards:
    recs = await get_db().marks.find({"student_id": str(student["_id"])}).to_list(length=1000)
    cards: list[ExamCard] = []
    for exam in EXAMS:
        subs = sorted((r for r in recs if r["exam"] == exam), key=lambda r: r["subject"].lower())
        if not subs:
            continue
        sm = [
            SubjectMark(subject=r["subject"], marks=r["marks"], max_marks=r["max_marks"],
                        percent=pct(r["marks"], r["max_marks"]), grade=grade_for(pct(r["marks"], r["max_marks"])))
            for r in subs
        ]
        total, mx = sum(s.marks for s in sm), sum(s.max_marks for s in sm)
        p = pct(total, mx)
        cards.append(ExamCard(exam=exam, subjects=sm, total=total, max_total=mx, percent=p, grade=grade_for(p)))
    return ReportCards(student=user_out(student), exams=cards)


@router.get("/me", response_model=ReportCards)
async def my_marks(user: dict = Depends(get_current_user)):
    if user["role"] != "student":
        raise HTTPException(403, "Students only")
    return await build_cards(user)


@router.get("/student/{student_id}", response_model=ReportCards)
async def student_marks(student_id: str, user: dict = Depends(require_teacher)):
    s = await get_scoped_student(user, student_id)
    return await build_cards(s)
