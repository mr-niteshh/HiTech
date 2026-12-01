from datetime import datetime, timedelta, timezone
from typing import Annotated, Optional

from fastapi import HTTPException
from pydantic import StringConstraints

IST = timezone(timedelta(hours=5, minutes=30))
DAYS = ["Mon", "Tue", "Wed", "Thu", "Fri", "Sat"]

DateStr = Annotated[str, StringConstraints(pattern=r"^\d{4}-\d{2}-\d{2}$")]
MonthStr = Annotated[str, StringConstraints(pattern=r"^\d{4}-\d{2}$")]
TimeStr = Annotated[str, StringConstraints(pattern=r"^([01]\d|2[0-3]):[0-5]\d$")]


def today_ist() -> str:
    return datetime.now(IST).strftime("%Y-%m-%d")


def day_abbr(date_str: str) -> str:
    return datetime.strptime(date_str, "%Y-%m-%d").strftime("%a")


def valid_date(date_str: str) -> str:
    try:
        datetime.strptime(date_str, "%Y-%m-%d")
    except ValueError:
        raise HTTPException(422, "date: invalid calendar date")
    return date_str


def roll_key(doc: dict):
    r = str(doc.get("roll_no", ""))
    return (0, int(r), "") if r.isdigit() else (1, 0, r.lower())


async def class_students(db, class_name: str, section: str) -> list[dict]:
    docs = await db.users.find(
        {"role": "student", "class_name": class_name, "section": section, "is_active": {"$ne": False}}
    ).to_list(length=500)
    return sorted(docs, key=roll_key)


def pct(part: float, whole: float) -> float:
    return round(part * 100.0 / whole, 1) if whole else 0.0


def student_class(user: dict) -> tuple[str, str]:
    return user.get("class_name", ""), user.get("section", "")


def opt(v: Optional[str]) -> Optional[str]:
    return v.strip() if isinstance(v, str) and v.strip() else None
