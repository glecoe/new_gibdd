"""Администрирование.

Вход сотрудников — по штрих-коду. Здесь начальник и администратор создают коды
активации, смотрят список сотрудников с аудитом (кто кого и когда добавил) и
управляют ролями.

Права:
  admin  — создаёт коды ТОЛЬКО для инспекторов; видит свои коды; видит сотрудников;
           управляет своими уведомлениями.
  chief  — создаёт коды для инспекторов и администраторов; видит все коды и весь
           аудит; назначает роли; деактивирует пользователей.
"""
from datetime import datetime, timedelta, timezone
from typing import List, Optional

from fastapi import APIRouter, Depends, HTTPException, status
from sqlalchemy.orm import Session

from app.core.config import ENROLLMENT_TTL_HOURS
from app.core.codes import generate_enrollment_code
from app.core.database import get_db
from app.core.deps import require_roles
from app.models.models import User, Role, EnrollmentToken
from app.schemas.schemas import (
    UserOut, RoleUpdate, NotificationsUpdate, EnrollmentCreate, EnrollmentOut,
)

router = APIRouter(prefix="/admin", tags=["admin"])

_STAFF_ROLES = (Role.inspector, Role.admin, Role.chief)


def _unique_code(db: Session) -> str:
    """Случайный код, не совпадающий с уже существующим (на всякий случай)."""
    for _ in range(10):
        code = generate_enrollment_code()
        if db.query(EnrollmentToken).filter(EnrollmentToken.code == code).first() is None:
            return code
    return generate_enrollment_code(14)  # почти невозможный случай — берём длиннее


def _name_of(db: Session, user_id: Optional[int]) -> Optional[str]:
    if user_id is None:
        return None
    u = db.query(User).filter(User.id == user_id).first()
    return (u.full_name or f"#{u.id:06d}") if u else None


def _user_out(db: Session, u: User) -> UserOut:
    out = UserOut.model_validate(u)
    out.created_by_name = _name_of(db, u.created_by_id)
    return out


def _enrollment_out(db: Session, t: EnrollmentToken) -> EnrollmentOut:
    out = EnrollmentOut.model_validate(t)
    out.created_by_name = _name_of(db, t.created_by_id)
    out.used_by_name = _name_of(db, t.used_by_id)
    return out


# ---------- Пользователи ----------
@router.get("/users", response_model=List[UserOut])
def list_users(
    current: User = Depends(require_roles(Role.admin, Role.chief)),
    db: Session = Depends(get_db),
):
    """Список сотрудников с аудитом 'кто добавил'."""
    users = (
        db.query(User)
        .filter(User.role.in_(_STAFF_ROLES))
        .order_by(User.created_at.desc())
        .all()
    )
    return [_user_out(db, u) for u in users]


@router.patch("/users/{user_id}/role", response_model=UserOut)
def update_role(
    user_id: int,
    data: RoleUpdate,
    current: User = Depends(require_roles(Role.admin, Role.chief)),
    db: Session = Depends(get_db),
):
    """Смена роли. Административные роли (admin/chief) — только начальник."""
    target = db.query(User).filter(User.id == user_id).first()
    if target is None:
        raise HTTPException(404, "Пользователь не найден")

    elevated = (Role.admin, Role.chief)
    if (data.role in elevated or target.role in elevated) and current.role != Role.chief:
        raise HTTPException(status.HTTP_403_FORBIDDEN,
                            "Только начальник управляет ролями администраторов")
    if target.id == current.id:
        raise HTTPException(400, "Нельзя менять собственную роль")

    target.role = data.role
    db.commit()
    db.refresh(target)
    return _user_out(db, target)


@router.delete("/users/{user_id}", response_model=UserOut)
def deactivate_user(
    user_id: int,
    current: User = Depends(require_roles(Role.chief)),
    db: Session = Depends(get_db),
):
    """Деактивация пользователя (мягкое удаление). Только начальник."""
    target = db.query(User).filter(User.id == user_id).first()
    if target is None:
        raise HTTPException(404, "Пользователь не найден")
    if target.id == current.id:
        raise HTTPException(400, "Нельзя деактивировать самого себя")
    target.is_active = False
    db.commit()
    db.refresh(target)
    return _user_out(db, target)


# ---------- Штрих-коды активации ----------
@router.post("/enrollments", response_model=EnrollmentOut)
def create_enrollment(
    data: EnrollmentCreate,
    current: User = Depends(require_roles(Role.admin, Role.chief)),
    db: Session = Depends(get_db),
):
    """Создать штрих-код. Начальник — inspector/admin; администратор — только inspector."""
    if data.role == Role.eyewitness:
        raise HTTPException(400, "Очевидцу код не нужен")
    if data.role == Role.chief:
        raise HTTPException(400, "Нельзя выдать код начальника")
    if data.role == Role.admin and current.role != Role.chief:
        raise HTTPException(status.HTTP_403_FORBIDDEN,
                            "Только начальник может добавлять администраторов")

    token = EnrollmentToken(
        code=_unique_code(db),
        role=data.role,
        created_by_id=current.id,
        expires_at=datetime.now(timezone.utc) + timedelta(hours=ENROLLMENT_TTL_HOURS),
    )
    db.add(token)
    db.commit()
    db.refresh(token)
    return _enrollment_out(db, token)


@router.get("/enrollments", response_model=List[EnrollmentOut])
def list_enrollments(
    current: User = Depends(require_roles(Role.admin, Role.chief)),
    db: Session = Depends(get_db),
):
    """Список кодов. Начальник видит все, администратор — только свои."""
    q = db.query(EnrollmentToken)
    if current.role != Role.chief:
        q = q.filter(EnrollmentToken.created_by_id == current.id)
    tokens = q.order_by(EnrollmentToken.created_at.desc()).all()
    return [_enrollment_out(db, t) for t in tokens]


@router.delete("/enrollments/{token_id}", response_model=EnrollmentOut)
def revoke_enrollment(
    token_id: int,
    current: User = Depends(require_roles(Role.admin, Role.chief)),
    db: Session = Depends(get_db),
):
    """Отозвать ещё не использованный код. Админ — только свой."""
    token = db.query(EnrollmentToken).filter(EnrollmentToken.id == token_id).first()
    if token is None:
        raise HTTPException(404, "Код не найден")
    if current.role != Role.chief and token.created_by_id != current.id:
        raise HTTPException(403, "Можно отзывать только свои коды")
    if token.used:
        raise HTTPException(400, "Код уже использован")
    token.used = True
    db.commit()
    db.refresh(token)
    return _enrollment_out(db, token)


# ---------- Уведомления ----------
@router.patch("/notifications", response_model=UserOut)
def toggle_my_notifications(
    data: NotificationsUpdate,
    current: User = Depends(require_roles(*_STAFF_ROLES)),
    db: Session = Depends(get_db),
):
    """Любой сотрудник включает/выключает уведомления ТОЛЬКО для себя."""
    current.notifications_enabled = data.enabled
    db.commit()
    db.refresh(current)
    return _user_out(db, current)
