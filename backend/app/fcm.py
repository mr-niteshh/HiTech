"""Firebase Cloud Messaging (HTTP v1). Completely optional: without FIREBASE_SERVICE_ACCOUNT_JSON
every function is a no-op and the app falls back to its periodic background check."""
import asyncio
import json
import logging
from typing import Optional

from .config import settings
from .db import get_db

log = logging.getLogger("hitech.fcm")
_SCOPE = "https://www.googleapis.com/auth/firebase.messaging"
_creds = None
_project_id: Optional[str] = None
_tasks: set = set()


def enabled() -> bool:
    return bool(settings.firebase_service_account_json.strip())


def _token() -> str:
    """Blocking: returns a fresh OAuth access token (cached by google-auth)."""
    global _creds, _project_id
    from google.auth.transport.requests import Request
    from google.oauth2 import service_account

    if _creds is None:
        info = json.loads(settings.firebase_service_account_json)
        _project_id = info["project_id"]
        _creds = service_account.Credentials.from_service_account_info(info, scopes=[_SCOPE])
    if not _creds.valid:
        _creds.refresh(Request())
    return _creds.token


def _send_blocking(token: str, data: dict) -> str:
    """Returns 'ok', 'invalid' (token should be deleted) or 'error'."""
    import requests

    access = _token()
    r = requests.post(
        f"https://fcm.googleapis.com/v1/projects/{_project_id}/messages:send",
        headers={"Authorization": f"Bearer {access}"},
        json={"message": {"token": token, "data": data, "android": {"priority": "HIGH"}}},
        timeout=10,
    )
    if r.status_code == 200:
        return "ok"
    if r.status_code in (400, 404) and ("UNREGISTERED" in r.text or "INVALID_ARGUMENT" in r.text):
        return "invalid"
    log.warning("FCM send failed: %s %s", r.status_code, r.text[:200])
    return "error"


async def _send_many(jobs: list[tuple[str, dict]]) -> None:
    db = get_db()
    for token, data in jobs:
        try:
            res = await asyncio.to_thread(_send_blocking, token, data)
            if res == "invalid":
                await db.devices.delete_one({"token": token})
        except Exception:
            log.exception("FCM send crashed")


async def notify_users(user_ids: list[str], items: list[dict]) -> None:
    """items: [{"user_id", "id", "title", "body", "kind"}]. Fire-and-forget; never raises."""
    try:
        if not enabled() or not items:
            return
        db = get_db()
        devices = await db.devices.find({"user_id": {"$in": user_ids}}).to_list(length=20000)
        by_user: dict[str, list[str]] = {}
        for d in devices:
            by_user.setdefault(d["user_id"], []).append(d["token"])
        jobs = []
        for it in items:
            for tok in by_user.get(it["user_id"], []):
                jobs.append((tok, {"id": it["id"], "title": it["title"], "body": it["body"], "kind": it["kind"]}))
        if jobs:
            t = asyncio.create_task(_send_many(jobs))
            _tasks.add(t)
            t.add_done_callback(_tasks.discard)
    except Exception:
        log.exception("could not queue FCM messages")
