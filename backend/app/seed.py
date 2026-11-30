"""One-time creation of the FIRST teacher (admin).

Usage (from the backend/ folder):
    python -m app.seed --username admin --name "Principal Sharma"

The password is asked interactively (hidden). For automation set HITECH_ADMIN_PASSWORD.
The script refuses to run if any teacher already exists, so it cannot be abused later.
All further teachers/students are created from inside the app by an existing teacher.
"""
import argparse
import asyncio
import getpass
import os
import sys

from pydantic import ValidationError

from .db import ensure_indexes, get_db, init_db
from .schemas import TeacherCreate
from .security import hash_password
from .utils import now


async def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--username", required=True)
    ap.add_argument("--name", required=True, help="Full name")
    args = ap.parse_args()

    password = os.environ.get("HITECH_ADMIN_PASSWORD")
    if not password:
        password = getpass.getpass("Password (min 8 chars): ")
        if password != getpass.getpass("Repeat password: "):
            print("Passwords do not match.")
            return 1
    try:
        data = TeacherCreate(full_name=args.name, username=args.username, password=password)
    except ValidationError as e:
        print("Invalid input:", e.errors()[0]["msg"])
        return 1

    init_db()
    await ensure_indexes()
    db = get_db()
    if await db.users.count_documents({"role": "teacher"}, limit=1):
        print("A teacher already exists. Seeding refused.")
        return 1
    await db.users.insert_one(
        {
            "username": data.username,
            "full_name": data.full_name,
            "role": "teacher",
            "is_active": True,
            "password_hash": hash_password(data.password),
            "created_at": now(),
            "created_by": None,
        }
    )
    print(f"Admin '{data.username}' created. You can now log in from the app.")
    return 0


if __name__ == "__main__":
    sys.exit(asyncio.run(main()))
