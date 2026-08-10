"""Блокировка пользователей.

  - блокировать может инспектор, администратор или начальник;
  - первая блокировка — 1 день, повторная — 30 дней;
  - сотрудника (inspector/admin/chief) блокировать нельзя;
  - заблокированный очевидец не может отправлять сообщения (проверка в incidents.py).
"""
from datetime import datetime, timedelta, timezone

from fastapi import APIRouter, Depends, HTTPException, status
from sqlalchemy.orm import Session

from app.core.database import get_db
from app.core.deps import require_roles
from app.models.models import User, Role
from app.schemas.schemas import UserOut

router = APIRouter(prefix="/ban", tags=["ban"])

_STAFF_ROLES = (Role.inspector, Role.admin, Role.chief)


@router.post("/{user_id}", response_model=UserOut)
def ban_user(
    user_id: int,
    current: User = Depends(require_roles(*_STAFF_ROLES)),
    db: Session = Depends(get_db),
):
    """Забанить пользователя. Длительность: 1 день впервые, 30 дней повторно."""
    target = db.query(User).filter(User.id == user_id).first()
    if target is None:
        raise HTTPException(status_code=404, detail="Пользователь не найден")

    # Нельзя банить сотрудника
    if target.role in _STAFF_ROLES:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="Нельзя заблокировать сотрудника",
        )

    now = datetime.utcnow()
    ban_until = target.ban_until
    if ban_until is not None and ban_until.tzinfo is not None:
        ban_until = ban_until.replace(tzinfo=None)
    if target.is_ban and ban_until and ban_until > now:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="Пользователь уже заблокирован",
        )

    days = 30 if target.ban_count > 0 else 1
    target.ban_until = now + timedelta(days=days)
    target.ban_count += 1
    target.is_ban = True
    db.commit()
    db.refresh(target)
    return target


@router.delete("/{user_id}", response_model=UserOut)
def unban_user(
    user_id: int,
    current: User = Depends(require_roles(*_STAFF_ROLES)),
    db: Session = Depends(get_db),
):
    """Снять бан с пользователя досрочно."""
    target = db.query(User).filter(User.id == user_id).first()
    if target is None:
        raise HTTPException(status_code=404, detail="Пользователь не найден")
    target.is_ban = False
    target.ban_until = None
    db.commit()
    db.refresh(target)
    return target
