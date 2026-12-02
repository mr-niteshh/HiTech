from datetime import datetime
from typing import Annotated, Literal, Optional

from pydantic import AfterValidator, BaseModel, BeforeValidator, Field, StringConstraints


def _max_72_bytes(v: str) -> str:
    # bcrypt only looks at the first 72 bytes
    if len(v.encode()) > 72:
        raise ValueError("Password is too long")
    return v


def _norm_username(v):
    return v.strip().lower() if isinstance(v, str) else v


def _upper(v):
    return v.strip().upper() if isinstance(v, str) else v


Username = Annotated[
    str,
    BeforeValidator(_norm_username),
    StringConstraints(pattern=r"^[a-z0-9._]{3,30}$"),
]
StudentPassword = Annotated[str, Field(min_length=6, max_length=64), AfterValidator(_max_72_bytes)]
TeacherPassword = Annotated[str, Field(min_length=8, max_length=64), AfterValidator(_max_72_bytes)]
Name = Annotated[str, StringConstraints(strip_whitespace=True, min_length=2, max_length=80)]
Short = Annotated[str, StringConstraints(strip_whitespace=True, min_length=1, max_length=20)]
Section = Annotated[str, BeforeValidator(_upper), StringConstraints(min_length=1, max_length=10)]
Phone = Annotated[str, StringConstraints(strip_whitespace=True, pattern=r"^\+?\d{10,13}$")]


class UserOut(BaseModel):
    id: str
    username: str
    full_name: str
    role: Literal["teacher", "student"]
    is_active: bool = True
    roll_no: Optional[str] = None
    class_name: Optional[str] = None
    section: Optional[str] = None
    parent_phone: Optional[str] = None
    created_at: Optional[datetime] = None
    is_admin: Optional[bool] = None  # teachers only
    classes: Optional[list[str]] = None  # teachers only, e.g. ["10-A"]


class LoginRequest(BaseModel):
    username: str = Field(min_length=1, max_length=64)
    password: str = Field(min_length=1, max_length=128)


class RefreshRequest(BaseModel):
    refresh_token: str = Field(min_length=10, max_length=2048)


class TokenResponse(BaseModel):
    access_token: str
    refresh_token: str
    token_type: str = "bearer"
    user: UserOut


class ChangePasswordRequest(BaseModel):
    old_password: str = Field(min_length=1, max_length=128)
    new_password: StudentPassword  # teachers get an extra min-8 check in the route


class StudentCreate(BaseModel):
    full_name: Name
    roll_no: Short
    class_name: Short
    section: Section
    parent_phone: Phone
    username: Username
    password: Optional[StudentPassword] = None  # None -> auto-generate


class StudentUpdate(BaseModel):
    full_name: Optional[Name] = None
    roll_no: Optional[Short] = None
    class_name: Optional[Short] = None
    section: Optional[Section] = None
    parent_phone: Optional[Phone] = None
    is_active: Optional[bool] = None


class StudentCreated(BaseModel):
    student: UserOut
    # Shown ONCE so the teacher can hand it over. Only the hash is stored.
    generated_password: Optional[str] = None


class PasswordResetRequest(BaseModel):
    new_password: Optional[StudentPassword] = None


class PasswordResetResponse(BaseModel):
    generated_password: Optional[str] = None


class Page(BaseModel):
    items: list[UserOut]
    total: int
    page: int
    page_size: int


class BulkError(BaseModel):
    row: int
    error: str


class BulkResult(BaseModel):
    created: list[StudentCreated]
    errors: list[BulkError]


ClassSection = Annotated[str, BeforeValidator(_upper), StringConstraints(pattern=r"^[A-Z0-9]{1,10}-[A-Z0-9]{1,10}$")]


class TeacherCreate(BaseModel):
    full_name: Name
    username: Username
    password: TeacherPassword
    is_admin: bool = False
    classes: list[ClassSection] = Field(default_factory=list, max_length=60)


class TeacherUpdate(BaseModel):
    full_name: Optional[Name] = None
    is_active: Optional[bool] = None
    is_admin: Optional[bool] = None
    classes: Optional[list[ClassSection]] = Field(None, max_length=60)
