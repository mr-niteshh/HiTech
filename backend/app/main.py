from contextlib import asynccontextmanager

from fastapi import FastAPI, Request
from fastapi.exceptions import RequestValidationError
from fastapi.middleware.cors import CORSMiddleware
from fastapi.responses import JSONResponse

from .config import settings
from .bootstrap import bootstrap_admin
from .db import ensure_indexes, init_db
from .routers import attendance, auth, files, dashboard, fees, homework, marks, notices, notifications, students, teachers, timetable


@asynccontextmanager
async def lifespan(app: FastAPI):
    init_db()
    await ensure_indexes()
    await bootstrap_admin()
    yield


app = FastAPI(
    title="HiTech School API",
    version="0.1.0",
    lifespan=lifespan,
    docs_url="/docs" if settings.enable_docs else None,
    redoc_url=None,
    openapi_url="/openapi.json" if settings.enable_docs else None,
)

if settings.cors_origins.strip():
    app.add_middleware(
        CORSMiddleware,
        allow_origins=[o.strip() for o in settings.cors_origins.split(",") if o.strip()],
        allow_methods=["*"],
        allow_headers=["*"],
    )


@app.exception_handler(RequestValidationError)
async def validation_handler(request: Request, exc: RequestValidationError):
    """Return ONE readable string in `detail` so the app can show it directly."""
    first = exc.errors()[0]
    field = str(first["loc"][-1]) if first.get("loc") else "input"
    msg = first.get("msg", "Invalid value").removeprefix("Value error, ")
    return JSONResponse(status_code=422, content={"detail": f"{field}: {msg}"})


@app.get("/health", tags=["meta"])
async def health():
    return {"status": "ok"}


app.include_router(auth.router)
app.include_router(students.router)
app.include_router(teachers.router)
for _r in (files, attendance, homework, notices, marks, timetable, fees, dashboard, notifications):
    app.include_router(_r.router)
