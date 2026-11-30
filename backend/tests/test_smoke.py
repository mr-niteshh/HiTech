import os

os.environ.setdefault("JWT_SECRET", "x" * 40)

import pytest
from fastapi.testclient import TestClient
from mongomock_motor import AsyncMongoMockClient

from app import db as dbmod
from app.main import app
from app.security import hash_password, limiter


@pytest.fixture()
def client():
    database = AsyncMongoMockClient()["test"]
    dbmod.set_database(database)
    limiter._fails.clear()
    c = TestClient(app)  # no `with`: lifespan (real Mongo) is not started
    import asyncio

    asyncio.get_event_loop_policy()
    c.database = database
    return c


def seed_teacher(c, username="admin", password="Admin@1234"):
    import asyncio

    from app.utils import now

    async def go():
        await c.database.users.insert_one(
            {
                "username": username,
                "full_name": "Admin Teacher",
                "role": "teacher",
                "is_active": True,
                "password_hash": hash_password(password),
                "created_at": now(),
            }
        )

    asyncio.new_event_loop().run_until_complete(go())


def login(c, u, p):
    return c.post("/auth/login", json={"username": u, "password": p})


def auth(tok):
    return {"Authorization": f"Bearer {tok}"}


STUDENT = {
    "full_name": "Rahul Kumar",
    "roll_no": "12",
    "class_name": "10",
    "section": "a",
    "parent_phone": "9876543210",
    "username": "Rahul.K",
}


def test_full_flow(client):
    seed_teacher(client)
    # wrong password
    assert login(client, "admin", "nope").status_code == 401
    r = login(client, "admin", "Admin@1234")
    assert r.status_code == 200
    t = r.json()
    assert "password" not in str(t).lower().replace("refresh", "")
    th = auth(t["access_token"])

    # unauthenticated blocked
    assert client.get("/students").status_code == 401

    # create student with auto password
    r = client.post("/students", json=STUDENT, headers=th)
    assert r.status_code == 201, r.text
    body = r.json()
    assert body["student"]["username"] == "rahul.k"
    assert body["student"]["section"] == "A"
    pw = body["generated_password"]
    assert pw and len(pw) == 8
    assert "password_hash" not in r.text
    sid = body["student"]["id"]

    # duplicates
    assert client.post("/students", json=STUDENT, headers=th).status_code == 409
    dup_roll = {**STUDENT, "username": "other.user"}
    assert client.post("/students", json=dup_roll, headers=th).status_code == 409

    # student logs in; is blocked from teacher endpoints and cannot create accounts
    s = login(client, "rahul.k", pw).json()
    sh = auth(s["access_token"])
    assert client.get("/students", headers=sh).status_code == 403
    assert client.post("/students", json={**STUDENT, "username": "x.y.z", "roll_no": "1"}, headers=sh).status_code == 403
    assert client.post("/teachers", json={"full_name": "Evil", "username": "evil1", "password": "Password1"}, headers=sh).status_code == 403
    assert client.get(f"/students/{sid}", headers=sh).status_code == 403
    assert client.get("/auth/me", headers=sh).json()["role"] == "student"

    # list / search / filter / classes
    r = client.get("/students?search=rah&class_name=10", headers=th).json()
    assert r["total"] == 1 and r["items"][0]["id"] == sid
    assert client.get("/students?search=zzz", headers=th).json()["total"] == 0
    assert client.get("/students/classes", headers=th).json() == ["10"]

    # refresh rotation + replay detection
    r1 = client.post("/auth/refresh", json={"refresh_token": s["refresh_token"]})
    assert r1.status_code == 200
    replay = client.post("/auth/refresh", json={"refresh_token": s["refresh_token"]})
    assert replay.status_code == 401
    # replay killed the whole family
    assert client.post("/auth/refresh", json={"refresh_token": r1.json()["refresh_token"]}).status_code == 401

    # student changes own password
    s = login(client, "rahul.k", pw).json()
    sh = auth(s["access_token"])
    assert client.post("/auth/change-password", json={"old_password": "bad", "new_password": "newpass1"}, headers=sh).status_code == 400
    r = client.post("/auth/change-password", json={"old_password": pw, "new_password": "newpass1"}, headers=sh)
    assert r.status_code == 200
    assert login(client, "rahul.k", pw).status_code == 401
    assert login(client, "rahul.k", "newpass1").status_code == 200

    # edit, disable => immediately locked out
    assert client.patch(f"/students/{sid}", json={"full_name": "Rahul K Sharma"}, headers=th).json()["full_name"] == "Rahul K Sharma"
    s = login(client, "rahul.k", "newpass1").json()
    assert client.patch(f"/students/{sid}", json={"is_active": False}, headers=th).status_code == 200
    assert client.get("/auth/me", headers=auth(s["access_token"])).status_code == 401
    assert client.post("/auth/refresh", json={"refresh_token": s["refresh_token"]}).status_code == 401
    assert login(client, "rahul.k", "newpass1").status_code == 403
    client.patch(f"/students/{sid}", json={"is_active": True}, headers=th)

    # reset password
    r = client.post(f"/students/{sid}/reset-password", json={}, headers=th)
    assert r.status_code == 200 and r.json()["generated_password"]
    r2 = client.post(f"/students/{sid}/reset-password", json={"new_password": "custom123"}, headers=th)
    assert r2.json()["generated_password"] is None
    assert login(client, "rahul.k", "custom123").status_code == 200

    # teachers: create, cannot delete self, new teacher is full admin
    r = client.post("/teachers", json={"full_name": "Second Teacher", "username": "teacher2", "password": "Teacher@123"}, headers=th)
    assert r.status_code == 201
    tid = r.json()["id"]
    t2 = login(client, "teacher2", "Teacher@123").json()
    assert client.get("/students", headers=auth(t2["access_token"])).status_code == 200
    me_id = t["user"]["id"]
    assert client.delete(f"/teachers/{me_id}", headers=th).status_code == 400
    assert client.delete(f"/teachers/{tid}", headers=th).status_code == 200

    # validation message is a readable string
    r = client.post("/students", json={**STUDENT, "parent_phone": "123"}, headers=th)
    assert r.status_code == 422 and isinstance(r.json()["detail"], str)

    # bulk csv
    csv_text = (
        "full_name,roll_no,class_name,section,parent_phone,username,password\n"
        "Amit Singh,1,9,B,9123456780,amit.s,\n"
        "Bad Row,2,9,B,12,bad.row,\n"
        "Amit Again,3,9,B,9123456781,amit.s,\n"
    )
    r = client.post("/students/bulk", files={"file": ("s.csv", csv_text, "text/csv")}, headers=th)
    assert r.status_code == 200, r.text
    assert len(r.json()["created"]) == 1 and len(r.json()["errors"]) == 2

    # delete
    assert client.delete(f"/students/{sid}", headers=th).status_code == 200
    assert client.get(f"/students/{sid}", headers=th).status_code == 404
    assert client.get("/students/not-an-id", headers=th).status_code == 404


def test_login_rate_limit(client):
    seed_teacher(client)
    for _ in range(5):
        assert login(client, "admin", "wrong").status_code == 401
    r = login(client, "admin", "Admin@1234")  # even the right password is blocked now
    assert r.status_code == 429 and "Retry-After" in r.headers


def test_bootstrap_admin(client):
    import asyncio

    from app.bootstrap import bootstrap_admin
    from app.config import settings

    settings.bootstrap_admin_username, settings.bootstrap_admin_password = "admin", "admin@890"
    loop = asyncio.new_event_loop()
    loop.run_until_complete(bootstrap_admin())
    loop.run_until_complete(bootstrap_admin())  # second run must not duplicate
    assert loop.run_until_complete(client.database.users.count_documents({"role": "teacher"})) == 1
    assert login(client, "admin", "admin@890").status_code == 200
