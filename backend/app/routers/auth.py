import jwt
from fastapi import APIRouter, Depends, HTTPException, Request

from ..config import settings
from ..db import get_db
from ..deps import get_current_user
from ..schemas import (
    ChangePasswordRequest,
    LoginRequest,
    RefreshRequest,
    TokenResponse,
    UserOut,
)
from ..security import (
    DUMMY_HASH,
    ahash,
    averify,
    create_access_token,
    create_refresh_token,
    decode_token,
    limiter,
)
from ..utils import revoke_user_tokens, user_out

router = APIRouter(prefix="/auth", tags=["auth"])


async def _issue_tokens(user: dict) -> TokenResponse:
    uid = str(user["_id"])
    refresh, jti, exp = create_refresh_token(uid)
    await get_db().refresh_tokens.insert_one(
        {"jti": jti, "user_id": uid, "expires_at": exp, "revoked": False}
    )
    return TokenResponse(
        access_token=create_access_token(uid), refresh_token=refresh, user=user_out(user)
    )


@router.post("/login", response_model=TokenResponse)
async def login(body: LoginRequest, request: Request):
    username = body.username.strip().lower()
    ip = request.client.host if request.client else "unknown"
    user_key, ip_key = f"u:{ip}:{username}", f"ip:{ip}"
    limit, window = settings.login_max_attempts, settings.login_window_seconds
    limiter.check(user_key, limit, window)
    limiter.check(ip_key, limit * 5, window)  # one IP hammering many usernames

    user = await get_db().users.find_one({"username": username})
    ok = await averify(body.password, user["password_hash"] if user else DUMMY_HASH)
    if not user or not ok:
        limiter.fail(user_key)
        limiter.fail(ip_key)
        raise HTTPException(status_code=401, detail="Invalid username or password")
    if not user.get("is_active", True):
        raise HTTPException(status_code=403, detail="This account is disabled. Contact your teacher.")

    limiter.reset(user_key)
    return await _issue_tokens(user)


@router.post("/refresh", response_model=TokenResponse)
async def refresh(body: RefreshRequest):
    db = get_db()
    bad = HTTPException(status_code=401, detail="Session expired. Please log in again.")
    try:
        payload = decode_token(body.refresh_token, "refresh")
    except (jwt.PyJWTError, ValueError):
        raise bad
    jti, uid = payload.get("jti"), payload["sub"]

    # Atomic "use once": only one caller can flip revoked False -> True
    doc = await db.refresh_tokens.find_one_and_update(
        {"jti": jti, "revoked": False}, {"$set": {"revoked": True}}
    )
    if doc is None:
        # Unknown or already-used token => possible theft/replay: kill every session of that user
        if await db.refresh_tokens.find_one({"jti": jti}):
            await db.refresh_tokens.update_many({"user_id": uid}, {"$set": {"revoked": True}})
        raise bad

    from bson import ObjectId

    user = await db.users.find_one({"_id": ObjectId(uid)})
    if not user or not user.get("is_active", True):
        raise bad
    return await _issue_tokens(user)


@router.post("/logout")
async def logout(body: RefreshRequest):
    """Unauthenticated on purpose: works even if the access token already expired."""
    try:
        payload = decode_token(body.refresh_token, "refresh")
        await get_db().refresh_tokens.update_one(
            {"jti": payload.get("jti")}, {"$set": {"revoked": True}}
        )
    except (jwt.PyJWTError, ValueError):
        pass
    return {"ok": True}


@router.get("/me", response_model=UserOut)
async def me(user: dict = Depends(get_current_user)):
    return user_out(user)


@router.post("/change-password", response_model=TokenResponse)
async def change_password(body: ChangePasswordRequest, user: dict = Depends(get_current_user)):
    db = get_db()
    if not await averify(body.old_password, user["password_hash"]):
        # 400 (not 401) so the mobile client does not treat it as an expired session
        raise HTTPException(status_code=400, detail="Current password is incorrect")
    if user["role"] == "teacher" and len(body.new_password) < 8:
        raise HTTPException(status_code=400, detail="Teacher passwords need at least 8 characters")
    if body.new_password == body.old_password:
        raise HTTPException(status_code=400, detail="New password must be different")

    await db.users.update_one(
        {"_id": user["_id"]}, {"$set": {"password_hash": await ahash(body.new_password)}}
    )
    await revoke_user_tokens(db, user["_id"])  # log out every other device
    return await _issue_tokens(user)  # fresh pair keeps this device signed in
