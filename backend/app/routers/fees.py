import uuid
from typing import Annotated, Optional

from fastapi import APIRouter, Depends, HTTPException, Query
from pydantic import BaseModel, Field, StringConstraints

from ..common import DateStr, opt, valid_date
from ..db import get_db
from ..deps import get_current_user, require_admin
from ..schemas import UserOut
from ..utils import parse_oid, user_out
from . import notifications

router = APIRouter(prefix="/fees", tags=["fees"])


class Payment(BaseModel):
    id: str
    amount: float
    date: str
    note: Optional[str] = None


class FeeStatus(BaseModel):
    student: UserOut
    total: float
    paid: float
    due: float
    payments: list[Payment]


class FeeRow(BaseModel):
    student_id: str
    full_name: str
    class_name: str
    section: str
    roll_no: str
    total: float
    paid: float
    due: float


class TotalBody(BaseModel):
    total_fee: float = Field(ge=0, le=10_000_000)


class PaymentBody(BaseModel):
    amount: float = Field(gt=0, le=10_000_000)
    date: DateStr
    note: Optional[Annotated[str, StringConstraints(max_length=120)]] = None


def _status(student: dict, fee: Optional[dict]) -> FeeStatus:
    fee = fee or {}
    pays = [Payment(**p) for p in fee.get("payments", [])]
    paid = sum(p.amount for p in pays)
    total = float(fee.get("total_fee", 0))
    return FeeStatus(
        student=user_out(student), total=total, paid=paid, due=max(total - paid, 0),
        payments=sorted(pays, key=lambda p: p.date, reverse=True),
    )


async def _get(student: dict) -> FeeStatus:
    return _status(student, await get_db().fees.find_one({"student_id": str(student["_id"])}))


async def _student(student_id: str) -> dict:
    s = await get_db().users.find_one({"_id": parse_oid(student_id), "role": "student"})
    if not s:
        raise HTTPException(404, "Student not found")
    return s


@router.get("/me", response_model=FeeStatus)
async def my_fees(user: dict = Depends(get_current_user)):
    if user["role"] != "student":
        raise HTTPException(403, "Students only")
    return await _get(user)


@router.get("/overview", response_model=list[FeeRow], dependencies=[Depends(require_admin)])
async def overview(class_name: Optional[str] = None, only_due: bool = False, page: int = Query(1, ge=1)):
    db = get_db()
    q: dict = {"role": "student"}
    if class_name:
        q["class_name"] = class_name
    size = 100
    students = (
        await db.users.find(q).sort([("class_name", 1), ("section", 1), ("full_name", 1)])
        .skip((page - 1) * size).limit(size).to_list(length=size)
    )
    fees = {f["student_id"]: f for f in await db.fees.find({"student_id": {"$in": [str(s["_id"]) for s in students]}}).to_list(length=size)}
    rows = []
    for s in students:
        st = _status(s, fees.get(str(s["_id"])))
        if only_due and st.due <= 0:
            continue
        rows.append(FeeRow(
            student_id=st.student.id, full_name=s["full_name"], class_name=s.get("class_name", ""),
            section=s.get("section", ""), roll_no=s.get("roll_no", ""), total=st.total, paid=st.paid, due=st.due,
        ))
    return rows


@router.get("/student/{student_id}", response_model=FeeStatus, dependencies=[Depends(require_admin)])
async def student_fees(student_id: str):
    return await _get(await _student(student_id))


@router.put("/student/{student_id}", response_model=FeeStatus, dependencies=[Depends(require_admin)])
async def set_total(student_id: str, body: TotalBody):
    s = await _student(student_id)
    await get_db().fees.update_one({"student_id": str(s["_id"])}, {"$set": {"total_fee": body.total_fee}}, upsert=True)
    return await _get(s)


@router.post("/student/{student_id}/payments", response_model=FeeStatus, status_code=201,
             dependencies=[Depends(require_admin)])
async def add_payment(student_id: str, body: PaymentBody):
    s = await _student(student_id)
    valid_date(body.date)
    pay = {"id": uuid.uuid4().hex, "amount": body.amount, "date": body.date, "note": opt(body.note)}
    await get_db().fees.update_one({"student_id": str(s["_id"])}, {"$push": {"payments": pay}}, upsert=True)
    status = await _get(s)
    await notifications.push(
        [s["_id"]], "fees", "Payment received",
        f"Rs. {body.amount:,.0f} received on {body.date}." + (f" Balance due Rs. {status.due:,.0f}." if status.due > 0 else " No dues left."),
    )
    return status


@router.delete("/student/{student_id}/payments/{payment_id}", response_model=FeeStatus,
               dependencies=[Depends(require_admin)])
async def delete_payment(student_id: str, payment_id: str):
    s = await _student(student_id)
    await get_db().fees.update_one({"student_id": str(s["_id"])}, {"$pull": {"payments": {"id": payment_id}}})
    return await _get(s)
