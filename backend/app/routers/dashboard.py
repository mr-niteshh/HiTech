from typing import Optional

from fastapi import APIRouter, Depends, HTTPException
from pydantic import BaseModel

from ..common import day_abbr, today_ist
from ..db import get_db
from ..deps import get_current_user, is_admin, require_teacher, student_filter
from . import attendance, homework, notices, timetable

router = APIRouter(prefix="/dashboard", tags=["dashboard"])


class TeacherDash(BaseModel):
    students: int
    teachers: int
    attendance_today: attendance.TodayStats
    pending_homework: int
    notices: list[notices.NoticeOut]


class StudentDash(BaseModel):
    attendance_percent: float
    attendance_total: int
    attendance_warning: bool
    today: str
    today_periods: list[timetable.Period]
    homework_pending: int
    homework: list[homework.HomeworkOut]
    notices: list[notices.NoticeOut]


@router.get("/teacher", response_model=TeacherDash, dependencies=[Depends(require_teacher)])
async def teacher_dash(user: dict = Depends(get_current_user)):
    db = get_db()
    return TeacherDash(
        students=await db.users.count_documents({"role": "student", **student_filter(user)}),
        teachers=await db.users.count_documents({"role": "teacher"}) if is_admin(user) else 0,
        attendance_today=await attendance.today_stats(user),
        pending_homework=await db.homework.count_documents({"due_date": {"$gte": today_ist()}, **homework._list_filter(user)}),
        notices=await notices.latest_for(user, 3),
    )


@router.get("/student", response_model=StudentDash)
async def student_dash(user: dict = Depends(get_current_user)):
    if user["role"] != "student":
        raise HTTPException(403, "Students only")
    db = get_db()
    summ = await attendance._summary(str(user["_id"]), today_ist()[:7])
    today = today_ist()
    day = day_abbr(today)
    tt = await timetable.load(user.get("class_name", ""), user.get("section", ""))
    hw = [h for h in await homework.student_homework(db, user) if not h.done]
    return StudentDash(
        attendance_percent=summ.percent, attendance_total=summ.total, attendance_warning=summ.warning,
        today=day, today_periods=tt.days.get(day, []), homework_pending=len(hw),
        homework=hw[:3], notices=await notices.latest_for(user, 3),
    )
