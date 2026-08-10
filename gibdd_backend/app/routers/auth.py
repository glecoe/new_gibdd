"""Авторизация.

Сотрудники активируются по коду (/auth/enroll) и затем входят по устройству
(/auth/staff-login). Очевидцы — по идентификатору устройства.
"""
from datetime import datetime, timezone

from fastapi import APIRouter, Depends, HTTPException, status
from sqlalchemy.orm import Session

from app.core.database import get_db
from app.core.security import create_access_token
from app.core.deps import get_current_user
from app.models.models import User, Role, EnrollmentToken
from app.schemas.schemas import (
    TokenResponse, EyewitnessRegisterRequest, UserOut, FcmTokenUpdate,
    StaffEnrollRequest, StaffDeviceLoginRequest,
)

router = APIRouter(prefix="/auth", tags=["auth"])

_STAFF_ROLES = (Role.inspector, Role.admin, Role.chief)


@router.post("/eyewitness", response_model=TokenResponse)
def register_eyewitness(data: EyewitnessRegisterRequest, db: Session = Depends(get_db)):
    """Очевидец входит/регистрируется по идентификатору устройства (без пароля)."""
    user = db.query(User).filter(User.device_id == data.device_id).first()
    if user is None:
        user = User(
            device_id=data.device_id,
            full_name=data.full_name,
            role=Role.eyewitness,
            device_fingerprint=data.device_fingerprint,
        )
        db.add(user)
        db.commit()
        db.refresh(user)
    elif data.device_fingerprint and user.device_fingerprint != data.device_fingerprint:
        user.device_fingerprint = data.device_fingerprint
        db.commit()
        db.refresh(user)
    token = create_access_token(user.id)
    return TokenResponse(access_token=token, user=UserOut.model_validate(user))


@router.post("/enroll", response_model=TokenResponse)
def enroll_staff(data: StaffEnrollRequest, db: Session = Depends(get_db)):
    """Активация сотрудника по штрих-коду.

    Если устройство уже привязано к сотруднику — просто входим. Иначе проверяем
    код, создаём сотрудника с ролью кода и помечаем код использованным.
    """
    existing = db.query(User).filter(User.device_id == data.device_id).first()
    if existing is not None and existing.role in _STAFF_ROLES:
        if not existing.is_active:
            raise HTTPException(status.HTTP_403_FORBIDDEN, "Учётная запись отключена")
        token = create_access_token(existing.id)
        return TokenResponse(access_token=token, user=UserOut.model_validate(existing))

    enrollment = db.query(EnrollmentToken).filter(EnrollmentToken.code == data.code).first()
    if enrollment is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "Код активации не найден")
    if enrollment.used:
        raise HTTPException(status.HTTP_400_BAD_REQUEST, "Код уже использован")
    exp = enrollment.expires_at
    if exp is not None:
        if exp.tzinfo is not None:
            exp = exp.replace(tzinfo=None)
        if exp < datetime.utcnow():
            raise HTTPException(status.HTTP_400_BAD_REQUEST, "Срок действия кода истёк")

    user = User(
        device_id=data.device_id,
        full_name=data.full_name,
        role=enrollment.role,
        created_by_id=enrollment.created_by_id,
    )
    db.add(user)
    db.flush()

    enrollment.used = True
    enrollment.used_by_id = user.id
    enrollment.used_at = datetime.now(timezone.utc)
    db.commit()
    db.refresh(user)

    token = create_access_token(user.id)
    return TokenResponse(access_token=token, user=UserOut.model_validate(user))


@router.post("/staff-login", response_model=TokenResponse)
def staff_login(data: StaffDeviceLoginRequest, db: Session = Depends(get_db)):
    """Повторный вход активированного сотрудника по устройству (без кода)."""
    user = db.query(User).filter(User.device_id == data.device_id).first()
    if user is None or user.role not in _STAFF_ROLES:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "Устройство не активировано")
    if not user.is_active:
        raise HTTPException(status.HTTP_403_FORBIDDEN, "Учётная запись отключена")
    token = create_access_token(user.id)
    return TokenResponse(access_token=token, user=UserOut.model_validate(user))


@router.get("/me", response_model=UserOut)
def me(current: User = Depends(get_current_user)):
    return current


@router.post("/fcm-token", response_model=UserOut)
def update_fcm_token(
    data: FcmTokenUpdate,
    current: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    """Сохраняет/обновляет FCM-токен устройства для пуш-уведомлений."""
    current.fcm_token = data.fcm_token
    db.commit()
    db.refresh(current)
    return current
