from .test_smoke import STUDENT, auth, client, login, seed_teacher  # noqa: F401

D = "2026-12-01"


def test_class_scoping(client):
    seed_teacher(client)  # legacy-style teacher: no is_admin field -> admin
    ah = auth(login(client, "admin", "Admin@1234").json()["access_token"])
    sid = client.post("/students", json=STUDENT, headers=ah).json()["student"]["id"]
    other = {**STUDENT, "username": "amit.s", "full_name": "Amit S", "section": "B", "roll_no": "3"}
    sid2 = client.post("/students", json=other, headers=ah).json()["student"]["id"]

    # admin creates a limited teacher for 10-A
    r = client.post("/teachers", json={"full_name": "Mrs Rao", "username": "rao", "password": "Teach@1234",
                                       "classes": ["10-a"]}, headers=ah)
    assert r.status_code == 201 and r.json()["classes"] == ["10-A"] and r.json()["is_admin"] is False
    th = auth(login(client, "rao", "Teach@1234").json()["access_token"])

    # own class works, other class forbidden
    assert client.get(f"/attendance/class?class_name=10&section=A&date={D}", headers=th).status_code == 200
    assert client.get(f"/attendance/class?class_name=10&section=B&date={D}", headers=th).status_code == 403
    body = {"class_name": "10", "section": "B", "date": D, "records": [{"student_id": sid2, "status": "present"}]}
    assert client.put("/attendance/class", json=body, headers=th).status_code == 403
    assert client.get(f"/marks/student/{sid2}", headers=th).status_code == 403
    assert client.get(f"/marks/student/{sid}", headers=th).status_code == 200
    assert client.get(f"/students/{sid2}", headers=th).status_code == 403
    assert client.delete(f"/students/{sid2}", headers=th).status_code == 403

    # student lists are filtered
    items = client.get("/students", headers=th).json()["items"]
    assert [s["id"] for s in items] == [sid]
    assert client.get("/students/sections?class_name=10", headers=th).json() == ["A"]
    assert client.get("/students/class-sections", headers=th).json() == ["10-A"]
    assert client.get("/students/class-sections", headers=ah).json() == ["10-A", "10-B"]

    # homework
    hw = {"class_name": "10", "section": "A", "subject": "Maths", "title": "Ex 1", "due_date": "2026-12-30"}
    hid = client.post("/homework", json=hw, headers=th).json()["id"]
    assert client.post("/homework", json={**hw, "section": "B"}, headers=th).status_code == 403
    assert client.post("/homework", json={**hw, "section": "ALL", "class_name": "9"}, headers=th).status_code == 403
    client.post("/homework", json={**hw, "section": "B", "title": "B only"}, headers=ah)
    assert [h["title"] for h in client.get("/homework", headers=th).json()] == ["Ex 1"]
    assert len(client.get("/homework", headers=ah).json()) == 2
    assert client.delete(f"/homework/{hid}", headers=th).json() == {"ok": True}

    # marks / timetable
    m = {"class_name": "10", "section": "B", "exam": "Annual", "subject": "Maths", "max_marks": 100, "entries": []}
    assert client.put("/marks/class", json=m, headers=th).status_code == 403
    tt = {"class_name": "10", "section": "B", "day": "Mon", "periods": []}
    assert client.put("/timetable", json=tt, headers=th).status_code == 403

    # admin-only areas
    assert client.get("/fees/overview", headers=th).status_code == 403
    assert client.get("/teachers", headers=th).status_code == 403
    assert client.get("/fees/overview", headers=ah).status_code == 200

    # notices: only own classes, no school-wide
    n = {"title": "T", "body": "B", "class_name": "10"}
    assert client.post("/notices", json=n, headers=th).status_code == 201
    assert client.post("/notices", json={**n, "class_name": None}, headers=th).status_code == 403
    assert client.post("/notices", json={**n, "class_name": "9"}, headers=th).status_code == 403

    # dashboard counts only own class
    d = client.get("/dashboard/teacher", headers=th).json()
    assert d["students"] == 1 and d["teachers"] == 0

    # reassign and demote rules
    tid = client.get("/teachers", headers=ah).json()[-1]["id"]
    r = client.patch(f"/teachers/{tid}", json={"classes": ["10-A", "10-B"]}, headers=ah)
    assert r.json()["classes"] == ["10-A", "10-B"]
    assert client.get(f"/attendance/class?class_name=10&section=B&date={D}", headers=th).status_code == 200


def test_notifications(client):
    seed_teacher(client)
    ah = auth(login(client, "admin", "Admin@1234").json()["access_token"])
    created = client.post("/students", json=STUDENT, headers=ah).json()
    sh = auth(login(client, STUDENT["username"], created["generated_password"]).json()["access_token"])
    sid = created["student"]["id"]

    hw = {"class_name": "10", "section": "A", "subject": "Maths", "title": "Ex 1", "due_date": "2026-12-30"}
    client.post("/homework", json=hw, headers=ah)
    client.post("/notices", json={"title": "Holiday", "body": "Closed on 10 Dec"}, headers=ah)
    client.put("/attendance/class", json={"class_name": "10", "section": "A", "date": D,
                                          "records": [{"student_id": sid, "status": "absent"}]}, headers=ah)
    client.put("/attendance/class", json={"class_name": "10", "section": "A", "date": D,
                                          "records": [{"student_id": sid, "status": "absent"}]}, headers=ah)  # resave: no duplicate
    client.post(f"/fees/student/{sid}/payments", json={"amount": 500, "date": D}, headers=ah)

    r = client.get("/notifications", headers=sh).json()
    assert [n["kind"] for n in r["items"]] == ["fees", "attendance", "notice", "homework"]
    assert r["unread"] == 4
    assert client.get("/notifications?kind=homework", headers=sh).json()["items"][0]["title"] == "New homework: Ex 1"

    client.post("/notifications/read", headers=sh)
    assert client.get("/notifications?unread_only=true", headers=sh).json()["unread"] == 0

    # muted kinds are skipped
    assert client.put("/notifications/prefs", json={"homework": False}, headers=sh).status_code == 200
    client.post("/homework", json={**hw, "title": "Ex 2"}, headers=ah)
    assert client.get("/notifications?kind=homework", headers=sh).json()["items"].__len__() == 1


def test_push_devices(client, monkeypatch):
    from app import fcm

    seed_teacher(client)
    ah = auth(login(client, "admin", "Admin@1234").json()["access_token"])
    created = client.post("/students", json=STUDENT, headers=ah).json()
    sh = auth(login(client, STUDENT["username"], created["generated_password"]).json()["access_token"])
    tok = "x" * 40
    assert client.post("/notifications/devices", json={"token": tok}, headers=sh).json() == {"ok": True}
    assert client.post("/notifications/devices", json={"token": "short"}, headers=sh).status_code == 422

    sent = []
    monkeypatch.setattr(fcm, "enabled", lambda: True)

    async def fake(user_ids, items):
        sent.extend(items)

    monkeypatch.setattr(fcm, "notify_users", fake)
    hw = {"class_name": "10", "section": "A", "subject": "Maths", "title": "Ex 1", "due_date": "2026-12-30"}
    client.post("/homework", json=hw, headers=ah)
    assert len(sent) == 1 and sent[0]["kind"] == "homework" and sent[0]["user_id"] == created["student"]["id"]
