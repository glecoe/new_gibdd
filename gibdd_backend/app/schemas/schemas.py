"""Pydantic-схемы запросов и ответов."""
from datetime import datetime
from typing import Optional, List

from pydantic import BaseModel

from app.models.models import Role


# ---------- Авторизация ----------
class EyewitnessRegisterRequest(BaseModel):
    """Очевидец входит по идентификатору устройства, без пароля."""
    device_id: str
    full_name: Optional[str] = None
    device_fingerprint: Optional[str] = None


class StaffEnrollRequest(BaseModel):
    """Активация сотрудника по штрих-коду: код + устройство."""
    code: str
    device_id: str
    full_name: Optional[str] = None


class StaffDeviceLoginRequest(BaseModel):
    """Повторный вход уже активированного сотрудника по устройству."""
    device_id: str


class TokenResponse(BaseModel):
    access_token: str
    token_type: str = "bearer"
    user: "UserOut"


# ---------- Пользователи ----------
class UserOut(BaseModel):
    id: int
    phone: Optional[str]
    full_name: Optional[str]
    role: Role
    notifications_enabled: bool
    is_active: bool
    created_at: datetime
    is_ban: bool
    ban_until: Optional[datetime]
    created_by_id: Optional[int] = None
    created_by_name: Optional[str] = None  # заполняется в роутере для аудита

    class Config:
        from_attributes = True


class RoleUpdate(BaseModel):
    role: Role


class NotificationsUpdate(BaseModel):
    enabled: bool


class FcmTokenUpdate(BaseModel):
    fcm_token: str


# ---------- Штрих-коды активации ----------
class EnrollmentCreate(BaseModel):
    """Создание штрих-кода под роль (inspector / admin)."""
    role: Role = Role.inspector


class EnrollmentOut(BaseModel):
    id: int
    code: str
    role: Role
    created_by_id: Optional[int]
    created_by_name: Optional[str] = None
    created_at: datetime
    expires_at: Optional[datetime]
    used: bool
    used_by_id: Optional[int]
    used_by_name: Optional[str] = None
    used_at: Optional[datetime]

    class Config:
        from_attributes = True


# ---------- Медиа ----------
class MediaOut(BaseModel):
    id: int
    filename: str
    media_type: Optional[str]
    url: str  # вычисляется на лету в роутере

    class Config:
        from_attributes = True


# ---------- Инциденты ----------
class IncidentOut(BaseModel):
    id: int
    author_id: int
    description: Optional[str]
    latitude: Optional[float]
    longitude: Optional[float]
    created_at: datetime
    media: List[MediaOut] = []

    class Config:
        from_attributes = True


TokenResponse.model_rebuild()
