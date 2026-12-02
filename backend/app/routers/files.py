import mimetypes
import re
from urllib.parse import quote

from bson import Binary
from fastapi import APIRouter, Depends, File, HTTPException, UploadFile
from fastapi.responses import Response
from pydantic import BaseModel

from ..db import get_db
from ..deps import get_current_user, require_teacher
from ..utils import now, parse_oid

router = APIRouter(prefix="/files", tags=["files"])

MAX_BYTES = 5 * 1024 * 1024  # stored in MongoDB, so keep it small
ALLOWED_EXT = {"pdf", "png", "jpg", "jpeg", "webp", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "csv"}


class FileOut(BaseModel):
    id: str
    name: str
    size: int
    content_type: str


def clean_name(name: str) -> str:
    name = re.sub(r"[^\w.\- ]+", "_", (name or "file").split("/")[-1].split("\\")[-1]).strip() or "file"
    return name[:100]


@router.post("", response_model=FileOut, status_code=201)
async def upload(file: UploadFile = File(...), teacher: dict = Depends(require_teacher)):
    name = clean_name(file.filename or "file")
    ext = name.rsplit(".", 1)[-1].lower() if "." in name else ""
    if ext not in ALLOWED_EXT:
        raise HTTPException(400, "Allowed files: PDF, images, Word, Excel, PowerPoint, text")
    data = await file.read(MAX_BYTES + 1)
    if len(data) > MAX_BYTES:
        raise HTTPException(413, "File is too large (max 5 MB)")
    if not data:
        raise HTTPException(400, "File is empty")
    ctype = mimetypes.guess_type(name)[0] or "application/octet-stream"
    res = await get_db().files.insert_one(
        {"name": name, "content_type": ctype, "size": len(data), "data": Binary(data),
         "created_at": now(), "created_by": teacher["_id"]}
    )
    return FileOut(id=str(res.inserted_id), name=name, size=len(data), content_type=ctype)


@router.get("/{file_id}")
async def download(file_id: str, _: dict = Depends(get_current_user)):
    doc = await get_db().files.find_one({"_id": parse_oid(file_id)})
    if not doc:
        raise HTTPException(404, "File not found")
    return Response(
        content=bytes(doc["data"]),
        media_type=doc["content_type"],
        headers={
            "Content-Disposition": f"attachment; filename*=UTF-8''{quote(doc['name'])}",
            "X-Content-Type-Options": "nosniff",
        },
    )
