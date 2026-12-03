# HiTech School Management (Full app)

Backend (FastAPI + MongoDB) and Android app (Kotlin, Compose), package `com.hitech`.

**Covers:** secure login, teacher-only account creation, students, teachers, profile/password, **attendance (daily + monthly report), homework (done tracking), marks + report card PDF, timetable, notices, fees/payments, teacher and student dashboards**. UI is Neo-Brutalist (Archivo Black / Space Grotesk / Space Mono bundled), light + dark, phone bottom bar and tablet side rail.
No push notifications: notices are shown in-app.

```
backend/   FastAPI server
android/   Files to copy into your HiTech Android project
```

---

## 1. Backend (on your VPS)

```bash
cd backend
python3 -m venv .venv && source .venv/bin/activate
pip install -r requirements.txt

cp .env.example .env
# edit .env: set MONGO_URI and a real JWT_SECRET:
python -c "import secrets; print(secrets.token_urlsafe(48))"

# The first admin is created automatically from .env (BOOTSTRAP_ADMIN_*) when the server starts.
# Default: admin / admin@890  -> change it in the app after first login.
# Or create one manually (asks for password, hidden). Works only once:
python -m app.seed --username admin --name "Your Name"

# run
uvicorn app.main:app --host 127.0.0.1 --port 8000 --proxy-headers --forwarded-allow-ips="127.0.0.1"
```

Check: `curl http://127.0.0.1:8000/health` -> `{"status":"ok"}`. With `ENABLE_DOCS=true` Swagger is at `/docs`.

**Production checklist**
- Put nginx + Let's Encrypt in front (HTTPS only) and proxy to 127.0.0.1:8000. The app sends passwords, so never use plain http in production.
- Do not expose MongoDB publicly. Bind it to localhost or use a firewall + auth.
- Set `ENABLE_DOCS=false`.
- Run under systemd/pm2 so it restarts.
- Login rate limit is in-memory: use ONE uvicorn worker (or move it to Redis later).

Run tests (optional): `pip install -r requirements-dev.txt && JWT_SECRET=$(python -c "print('x'*40)") pytest`

### API summary

| Method | Path | Who |
|---|---|---|
| POST | /auth/login, /auth/refresh, /auth/logout | anyone |
| GET | /auth/me | logged in |
| POST | /auth/change-password | logged in (own) |
| GET/POST | /students | teacher |
| GET/PATCH/DELETE | /students/{id} | teacher |
| POST | /students/{id}/reset-password | teacher |
| GET | /students/classes | teacher |
| POST | /students/bulk (CSV upload) | teacher |
| GET/POST | /teachers | teacher |
| PATCH/DELETE | /teachers/{id} | teacher |

Bulk CSV header: `full_name,roll_no,class_name,section,parent_phone,username,password` (password optional; empty = auto-generate; max 200 rows). The CSV upload screen in the app comes later; for now use `/docs` or curl.

---

## 2. Android app

1. Your project is `HiTech` / package `com.hitech`. Copy the contents of `android/` into your project root and **overwrite** when asked:
   - `settings.gradle.kts`, `build.gradle` (root), `app/build.gradle`
   - `app/src/main/AndroidManifest.xml`
   - `app/src/main/res/values/themes.xml` and `values-night/themes.xml`
   - `app/src/main/java/com/hitech/**` (also delete any old template files under `ui/theme` that are not replaced, and any old `MainActivity.kt`)
2. Open `app/build.gradle` and set your server URL on the `apiBaseUrl` line (must end with `/`).
3. Sync Gradle, build, install.
4. Log in with the admin you created in the seed step.

**Version note:** `build.gradle` pins AGP 8.5.2, Kotlin 1.9.24, KSP 1.9.24-1.0.20, Hilt 2.51.1, Compose compiler 1.5.14. If your IDE already uses other versions, keep yours, but KSP must match your Kotlin version and the Compose compiler must match Kotlin ([compatibility map](https://developer.android.com/jetpack/androidx/releases/compose-kotlin)).

---

## Security decisions

- Passwords: bcrypt (cost 12), never stored or returned in plain text. The ONLY time a plain password leaves the server is the auto-generated/reset password in the create/reset response, so the teacher can hand it to the student. It is shown once in the app.
- Every endpoint checks the user on the backend. Role and "active" flag are read from the database on every request (not trusted from the token), so disabling a user locks them out immediately.
- Students cannot reach any `/students` or `/teachers` endpoint (403). There is no signup endpoint at all.
- Refresh tokens are single-use and rotated; reusing an old one revokes all sessions of that user. Password change, reset, disable, delete all revoke sessions.
- Login: 5 failed attempts per username+IP per 10 minutes, then HTTP 429. Unknown usernames take the same time as wrong passwords.
- Android: tokens in app-private DataStore, backups disabled, HTTP logging never prints bodies, cleartext traffic only if you configure an `http://` URL.


### New endpoints
| Path | Who |
|---|---|
| GET/PUT /attendance/class, GET /attendance/report, /attendance/today | teacher |
| GET /attendance/me, GET /attendance/student/{id} | student / teacher |
| /homework (CRUD), /homework/me, POST /homework/{id}/done | teacher / student |
| /notices (GET all, POST/DELETE teacher) | all / teacher |
| /marks/class (GET/PUT), /marks/me, /marks/student/{id}, /marks/exams | teacher / student |
| /timetable (GET all, PUT teacher) | all / teacher |
| /fees/overview, /fees/student/{id}(+payments), /fees/me | teacher / student |
| /dashboard/teacher, /dashboard/student | per role |
| /students/sections?class_name= | teacher |

## Two apps from one project (flavors)

| Build variant | App name | Package | Who can log in |
|---|---|---|---|
| `studentDebug` / `studentRelease` | HiTech School | `com.hitech` | students only |
| `adminDebug` / `adminRelease` | HiTech Admin | `com.hitech.admin` | admin + teachers only |

Build one: `./gradlew assembleStudentDebug` or `./gradlew assembleAdminDebug`
(plain `assembleDebug` builds both). Push notifications exist only in the student app.
