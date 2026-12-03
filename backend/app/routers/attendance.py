from typing import Literal, Optional

from fastapi import APIRouter, Depends, HTTPException, Query
from pydantic import BaseModel, Field

from ..common import DateStr, MonthStr, class_students, pct, today_ist, valid_date
from ..db import get_db
from ..deps import ensure_access, get_current_user, get_scoped_student, require_teacher, student_filter
from ..schemas import Section, Short
from . import notifications
from ..utils import parse_oid

router = APIRouter(prefix="/attendance", tags=["attendance"])
Status = Literal["present", "absent", "late"]


class Mark(BaseModel):
    student_id: str
    status: Status


class MarkRequest(BaseModel):
    class_name: Short
    section: Section
    date: DateStr
    records: list[Mark] = Field(max_length=300)


class RosterItem(BaseModel):
    student_id: str
    full_name: str
    roll_no: str
    status: Optional[Status] = None


class Roster(BaseModel):
    date: str
    items: list[RosterItem]


class ReportRow(BaseModel):
    student_id: str
    full_name: str
    roll_no: str
    present: int
    absent: int
    late: int
    total: int
    percent: float


class DayStatus(BaseModel):
    date: str
    status: Status


class MySummary(BaseModel):
    percent: float  # all time
    present: int
    absent: int
    late: int
    total: int
    warning: bool  # below 75%
    month: str
    month_percent: float
    days: list[DayStatus]


class TodayStats(BaseModel):
    marked: int
    present: int
    percent: float


@router.get("/class", response_model=Roster)
async def get_class_attendance(class_name: str, section: str, date: str, user: dict = Depends(require_teacher)):
    ensure_access(user, class_name, section)
    db = get_db()
    valid_date(date)
    students = await class_students(db, class_name, section.upper())
    recs = await db.attendance.find(
        {"date": date, "student_id": {"$in": [str(s["_id"]) for s in students]}}
    ).to_list(length=500)
    by_id = {r["student_id"]: r["status"] for r in recs}
    return Roster(
        date=date,
        items=[
            RosterItem(
                student_id=str(s["_id"]), full_name=s["full_name"], roll_no=s.get("roll_no", ""),
                status=by_id.get(str(s["_id"])),
            )
            for s in students
        ],
    )


@router.put("/class")
async def save_class_attendance(body: MarkRequest, user: dict = Depends(require_teacher)):
    ensure_access(user, body.class_name, body.section)
    db = get_db()
    valid_date(body.date)
    students = await class_students(db, body.class_name, body.section)
    allowed = {str(s["_id"]) for s in students}
    saved = 0
    prev = {
        x["student_id"]: x["status"]
        for x in await db.attendance.find({"date": body.date, "student_id": {"$in": list(allowed)}}).to_list(length=500)
    }
    newly_absent = []
    for r in body.records:
        if r.student_id not in allowed:
            raise HTTPException(400, "A student in the list is not part of this class")
        if r.status == "absent" and prev.get(r.student_id) != "absent":
            newly_absent.append(r.student_id)
        await db.attendance.update_one(
            {"student_id": r.student_id, "date": body.date},
            {"$set": {"status": r.status, "class_name": body.class_name, "section": body.section}},
            upsert=True,
        )
        saved += 1
    names = {str(s["_id"]): s["full_name"] for s in students}
    for sid in newly_absent:
        await notifications.push(
            [parse_oid(sid)], "attendance", "Marked absent", f"{names.get(sid, 'You')} was marked absent on {body.date}",
        )
    return {"saved": saved}


@router.get("/report", response_model=list[ReportRow])
async def monthly_report(class_name: str, section: str, month: MonthStr, user: dict = Depends(require_teacher)):
    ensure_access(user, class_name, section)
    db = get_db()
    students = await class_students(db, class_name, section.upper())
    ids = [str(s["_id"]) for s in students]
    recs = await db.attendance.find(
        {"student_id": {"$in": ids}, "date": {"$regex": f"^{month}-"}}
    ).to_list(length=20000)
    counts: dict[str, dict[str, int]] = {i: {"present": 0, "absent": 0, "late": 0} for i in ids}
    for r in recs:
        counts[r["student_id"]][r["status"]] += 1
    rows = []
    for s in students:
        c = counts[str(s["_id"])]
        total = sum(c.values())
        rows.append(
            ReportRow(
                student_id=str(s["_id"]), full_name=s["full_name"], roll_no=s.get("roll_no", ""),
                present=c["present"], absent=c["absent"], late=c["late"], total=total,
                percent=pct(c["present"] + c["late"], total),  # late still counts as attended
            )
        )
    return rows


async def _summary(student_id: str, month: str) -> MySummary:
    db = get_db()
    recs = await db.attendance.find({"student_id": student_id}).to_list(length=5000)
    c = {"present": 0, "absent": 0, "late": 0}
    mc = {"present": 0, "absent": 0, "late": 0}
    days = []
    for r in recs:
        c[r["status"]] += 1
        if r["date"].startswith(month + "-"):
            mc[r["status"]] += 1
            days.append(DayStatus(date=r["date"], status=r["status"]))
    total = sum(c.values())
    percent = pct(c["present"] + c["late"], total)
    return MySummary(
        percent=percent, present=c["present"], absent=c["absent"], late=c["late"], total=total,
        warning=total > 0 and percent < 75, month=month,
        month_percent=pct(mc["present"] + mc["late"], sum(mc.values())),
        days=sorted(days, key=lambda d: d.date),
    )


@router.get("/me", response_model=MySummary)
async def my_attendance(month: Optional[MonthStr] = Query(None), user: dict = Depends(get_current_user)):
    if user["role"] != "student":
        raise HTTPException(403, "Students only")
    return await _summary(str(user["_id"]), month or today_ist()[:7])


@router.get("/student/{student_id}", response_model=MySummary)
async def student_attendance(student_id: str, month: Optional[MonthStr] = Query(None), user: dict = Depends(require_teacher)):
    await get_scoped_student(user, student_id)
    return await _summary(str(parse_oid(student_id)), month or today_ist()[:7])


@router.get("/today", response_model=TodayStats)
async def today_route(user: dict = Depends(require_teacher)):
    return await today_stats(user)


async def today_stats(user: Optional[dict] = None) -> TodayStats:
    q: dict = {"date": today_ist()}
    if user is not None:
        f = student_filter(user)
        if f:
            ids = [str(s["_id"]) for s in await get_db().users.find({"role": "student", **f}, {"_id": 1}).to_list(length=5000)]
            q["student_id"] = {"$in": ids}
    recs = await get_db().attendance.find(q).to_list(length=5000)
    present = sum(1 for r in recs if r["status"] in ("present", "late"))
    return TodayStats(marked=len(recs), present=present, percent=pct(present, len(recs)))
