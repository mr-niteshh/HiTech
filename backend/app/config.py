from pydantic import field_validator
from pydantic_settings import BaseSettings, SettingsConfigDict


class Settings(BaseSettings):
    model_config = SettingsConfigDict(env_file=".env", extra="ignore")

    mongo_uri: str = "mongodb://localhost:27017"
    mongo_db: str = "hitech_school"
    jwt_secret: str  # required, no default on purpose
    access_token_minutes: int = 30
    refresh_token_days: int = 30
    login_max_attempts: int = 5
    login_window_seconds: int = 600
    enable_docs: bool = False
    cors_origins: str = ""
    # Optional: auto-create the first admin on startup if NO teacher exists yet
    bootstrap_admin_username: str = ""
    bootstrap_admin_password: str = ""
    bootstrap_admin_name: str = "Admin"
    # Optional: Firebase service-account JSON (whole file content) to enable instant push notifications
    firebase_service_account_json: str = ""

    @field_validator("jwt_secret")
    @classmethod
    def _strong_secret(cls, v: str) -> str:
        if len(v) < 32 or v.startswith("CHANGE_ME"):
            raise ValueError("JWT_SECRET must be a random string of at least 32 characters")
        return v


settings = Settings()  # type: ignore[call-arg]
