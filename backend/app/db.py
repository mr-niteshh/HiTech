from motor.motor_asyncio import AsyncIOMotorClient, AsyncIOMotorDatabase

from .config import settings

_db: AsyncIOMotorDatabase | None = None


def init_db() -> None:
    global _db
    client = AsyncIOMotorClient(settings.mongo_uri, tz_aware=True)
    _db = client[settings.mongo_db]


def set_database(database) -> None:
    """Used by tests to inject a mock database."""
    global _db
    _db = database


def get_db() -> AsyncIOMotorDatabase:
    assert _db is not None, "Database not initialised"
    return _db


async def ensure_indexes() -> None:
    db = get_db()
    await db.users.create_index("username", unique=True)
    # roll number must be unique inside a class+section (students only)
    await db.users.create_index(
        [("class_name", 1), ("section", 1), ("roll_no", 1)],
        unique=True,
        partialFilterExpression={"role": "student"},
        name="uniq_roll_per_class",
    )
    await db.refresh_tokens.create_index("jti", unique=True)
    await db.refresh_tokens.create_index("user_id")
    await db.refresh_tokens.create_index("expires_at", expireAfterSeconds=0)
