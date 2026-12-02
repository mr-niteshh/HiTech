from typing import Annotated, Literal, Optional

from fastapi import APIRouter, Depends, HTTPException
from pydantic import BaseModel, Field, StringConstraints

from ..common import DAYS, TimeStr, student_class
from ..db import get_db
from ..deps import ensure_access, get_current_user, require_teacher
from ..schemas import Section, Short

router = APIRouter(prefix="/timetable", tags=["timetable"])
Day = Literal["Mon", "Tue", "Wed", "Thu", "Fri", "Sat"]


class Period(BaseModel):
    subject: Annotated[str, StringConstraints(strip_whitespace=True, min_length=1, max_length=40)]
    start: TimeStr
    end: TimeStr
    teacher: Optional[Annotated[str, StringConstraints(strip_whitespace=True, max_length=60)]] = None


class SaveDay(BaseModel):
    class_name: Short
    section: Section
    day: Day
    periods: list[Period] = Field(max_length=12)


class Timetable(BaseModel):
    class_name: str
    section: str
    days: dict[str, list[Period]]


async def load(class_name: str, section: str) -> Timetable:
    docs = await get_db().timetable.find({"class_name": class_name, "section": section}).to_list(length=10)
    days: dict[str, list[Period]] = {d: [] for d in DAYS}
    for d in docs:
        days[d["day"]] = [Period(**p) for p in d["periods"]]
    return Timetable(class_name=class_name, section=section, days=days)


@router.get("", response_model=Timetable)
async def get_timetable(
    class_name: Optional[str] = None, section: Optional[str] = None, user: dict = Depends(get_current_user)
):
    if user["role"] == "student":  # students can only ever see their own class
        class_name, section = student_class(user)
    elif not class_name or not section:
        raise HTTPException(400, "class_name and section are required")
    else:
        ensure_access(user, class_name, section)
    return await load(class_name, section.upper())


@router.put("", response_model=Timetable)
async def save_day(body: SaveDay, user: dict = Depends(require_teacher)):
    ensure_access(user, body.class_name, body.section)
    for p in body.periods:
        if p.end <= p.start:
            raise HTTPException(400, f"{p.subject}: end time must be after start time")
    periods = sorted((p.model_dump() for p in body.periods), key=lambda p: p["start"])
    await get_db().timetable.update_one(
        {"class_name": body.class_name, "section": body.section, "day": body.day},
        {"$set": {"periods": periods}}, upsert=True,
    )
    return await load(body.class_name, body.section)
