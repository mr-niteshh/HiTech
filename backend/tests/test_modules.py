from .test_smoke import STUDENT, auth, client, login, seed_teacher  # noqa: F401

D = "2026-12-01"


def setup(client):
    seed_teacher(client)
    th = auth(login(client, "admin", "Admin@1234").json()["access_token"])
    r = client.post("/students", json=STUDENT, headers=th).json()
    sid, pw = r["student"]["id"], r["generated_password"]
    sh = auth(login(client, "rahul.k", pw).json()["access_token"])
    return th, sh, sid


def test_attendance(client):
    th, sh, sid = setup(client)
    r = client.get(f"/attendance/class?class_name=10&section=a&date={D}", headers=th).json()
    assert r["items"][0]["status"] is None
    body = {"class_name": "10", "section": "A", "date": D, "records": [{"student_id": sid, "status": "present"}]}
    assert client.put("/attendance/class", json=body, headers=th).json() == {"saved": 1}
    body["records"][0]["status"] = "absent"
    client.put("/attendance/class", json=body, headers=th)  # upsert, no duplicate
    rep = client.get("/attendance/report?class_name=10&section=A&month=2026-12", headers=th).json()
    assert rep[0]["absent"] == 1 and rep[0]["total"] == 1 and rep[0]["percent"] == 0
    me = client.get("/attendance/me?month=2026-12", headers=sh).json()
    assert me["warning"] is True and me["days"][0]["status"] == "absent"
    assert client.put("/attendance/class", json=body, headers=sh).status_code == 403
    bad = {**body, "records": [{"student_id": "0" * 24, "status": "present"}]}
    assert client.put("/attendance/class", json=bad, headers=th).status_code == 400
    assert client.put("/attendance/class", json={**body, "date": "2026-13-45"}, headers=th).status_code == 422


def test_homework(client):
    th, sh, sid = setup(client)
    hw = {"class_name": "10", "section": "ALL", "subject": "Maths", "title": "Ex 4", "due_date": "2099-01-01"}
    r = client.post("/homework", json=hw, headers=th)
    assert r.status_code == 201, r.text
    hid = r.json()["id"]
    assert client.post("/homework", json=hw, headers=sh).status_code == 403
    assert client.post("/homework", json={**hw, "attachment_url": "ftp://x"}, headers=th).status_code == 422
    mine = client.get("/homework/me", headers=sh).json()
    assert len(mine) == 1 and mine[0]["done"] is False
    assert client.post(f"/homework/{hid}/done", json={"done": True}, headers=sh).status_code == 200
    assert client.get("/homework/me", headers=sh).json()[0]["done"] is True
    assert client.get("/homework", headers=th).json()[0]["done_count"] == 1
    assert client.delete(f"/homework/{hid}", headers=th).json() == {"ok": True}
    assert client.get("/homework/me", headers=sh).json() == []


def test_notices_and_dashboards(client):
    th, sh, sid = setup(client)
    assert client.post("/notices", json={"title": "Holiday", "body": "Closed"}, headers=th).status_code == 201
    client.post("/notices", json={"title": "Class 9", "body": "x", "class_name": "9"}, headers=th)
    titles = [n["title"] for n in client.get("/notices", headers=sh).json()]
    assert titles == ["Holiday"]  # other class's notice hidden
    assert client.post("/notices", json={"title": "a", "body": "b"}, headers=sh).status_code == 403
    t = client.get("/dashboard/teacher", headers=th).json()
    assert t["students"] == 1 and t["teachers"] == 1 and len(t["notices"]) == 2
    s = client.get("/dashboard/student", headers=sh).json()
    assert s["homework_pending"] == 0 and len(s["notices"]) == 1
    assert client.get("/dashboard/teacher", headers=sh).status_code == 403


def test_marks_timetable_fees(client):
    th, sh, sid = setup(client)
    save = {"class_name": "10", "section": "A", "exam": "Half Yearly", "subject": "Maths", "max_marks": 100,
            "entries": [{"student_id": sid, "marks": 92}]}
    assert client.put("/marks/class", json=save, headers=th).json() == {"saved": 1}
    save["entries"][0]["marks"] = 101
    assert client.put("/marks/class", json=save, headers=th).status_code == 400
    sheet = client.get("/marks/class?class_name=10&section=A&exam=Half Yearly&subject=Maths", headers=th).json()
    assert sheet["max_marks"] == 100 and sheet["items"][0]["marks"] == 92
    card = client.get("/marks/me", headers=sh).json()["exams"][0]
    assert card["grade"] == "A1" and card["percent"] == 92.0
    assert client.put("/marks/class", json=save, headers=sh).status_code == 403

    tt = {"class_name": "10", "section": "A", "day": "Mon",
          "periods": [{"subject": "Maths", "start": "09:00", "end": "09:40"}]}
    assert client.put("/timetable", json=tt, headers=th).status_code == 200
    assert client.get("/timetable", headers=sh).json()["days"]["Mon"][0]["subject"] == "Maths"
    tt["periods"][0]["end"] = "08:00"
    assert client.put("/timetable", json=tt, headers=th).status_code == 400

    assert client.put(f"/fees/student/{sid}", json={"total_fee": 5000}, headers=th).status_code == 200
    r = client.post(f"/fees/student/{sid}/payments", json={"amount": 2000, "date": D}, headers=th)
    assert r.status_code == 201 and r.json()["due"] == 3000
    me = client.get("/fees/me", headers=sh).json()
    assert me["paid"] == 2000
    pid = me["payments"][0]["id"]
    assert client.delete(f"/fees/student/{sid}/payments/{pid}", headers=th).json()["due"] == 5000
    assert client.get("/fees/overview?only_due=true", headers=th).json()[0]["due"] == 5000
    assert client.get("/fees/overview", headers=sh).status_code == 403


def test_sections(client):
    th, sh, sid = setup(client)
    assert client.get("/students/sections?class_name=10", headers=th).json() == ["A"]
    assert client.get("/students/sections?class_name=10", headers=sh).status_code == 403


def test_files_and_homework_attachment(client):
    th, sh, sid = setup(client)
    r = client.post("/files", files={"file": ("sheet.pdf", b"%PDF-1.4 hello", "application/pdf")}, headers=th)
    assert r.status_code == 201, r.text
    fid = r.json()["id"]
    assert client.post("/files", files={"file": ("a.pdf", b"x")}, headers=sh).status_code == 403
    assert client.post("/files", files={"file": ("a.exe", b"x")}, headers=th).status_code == 400
    hw = {"class_name": "10", "section": "ALL", "subject": "Maths", "title": "Ex", "due_date": "2099-01-01",
          "attachment_id": fid, "attachment_name": "sheet.pdf"}
    assert client.post("/homework", json={**hw, "attachment_id": "0" * 24}, headers=th).status_code == 400
    assert client.post("/homework", json=hw, headers=th).status_code == 201
    mine = client.get("/homework/me", headers=sh).json()[0]
    assert mine["attachment_id"] == fid
    d = client.get(f"/files/{fid}", headers=sh)
    assert d.status_code == 200 and d.content == b"%PDF-1.4 hello"
    assert client.get(f"/files/{fid}").status_code == 401
