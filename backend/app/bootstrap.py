import logging

from pydantic import ValidationError

from .config import settings
from .db import get_db
from .schemas import TeacherCreate
from .security import ahash
from .utils import now

log = logging.getLogger("hitech.bootstrap")


async def bootstrap_admin() -> None:
    """Create the first admin from .env, only when the database has no teacher at all."""
    if not (settings.bootstrap_admin_username and settings.bootstrap_admin_password):
        return
    db = get_db()
    if await db.users.count_documents({"role": "teacher"}, limit=1):
        return
    try:
        data = TeacherCreate(
            full_name=settings.bootstrap_admin_name,
            username=settings.bootstrap_admin_username,
            password=settings.bootstrap_admin_password,
        )
    except ValidationError as e:
        log.error("Bootstrap admin skipped, invalid .env values: %s", e.errors()[0]["msg"])
        return
    await db.users.insert_one(
        {
            "username": data.username,
            "full_name": data.full_name,
            "role": "teacher",
            "is_admin": True,
            "classes": [],
            "is_active": True,
            "password_hash": await ahash(data.password),
            "created_at": now(),
            "created_by": None,
        }
    )
    log.warning("Default admin '%s' created. Change its password after first login.", data.username)
