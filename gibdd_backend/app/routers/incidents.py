"""Инциденты: создание очевидцем и просмотр сотрудниками.

Сообщение очевидца не имеет статусов и не "принимается" — оно появляется в ленте
у всех сотрудников с включёнными уведомлениями. Заблокированный
очевидец слать не может.
"""
import uuid
from datetime import datetime, timezone
from pathlib import Path
from typing import List, Optional

from fastapi import (
    APIRouter, Depends, HTTPException, status, UploadFile, File, Form, Request
)
from sqlalchemy.orm import Session

from app.core.config import MEDIA_DIR, MAX_UPLOAD_SIZE
from app.core.database import get_db
from app.core.deps import get_current_user, require_roles
from app.core.push import send_push
from app.models.models import User, Role, Incident, MediaFile
from app.schemas.schemas import IncidentOut, MediaOut

router = APIRouter(prefix="/incidents", tags=["incidents"])


def _ban_active_until(db: Session, user: User):
    """Возвращает дату, до которой действует бан для устройства пользователя.

    Учитывает не только сам аккаунт, но и любые другие аккаунты с тем же
    отпечатком устройства (device_fingerprint) — чтобы бан нельзя было обойти
    переустановкой приложения или сменой device_id.
    """
    def naive(dt):
        return dt.replace(tzinfo=None) if dt is not None and dt.tzinfo else dt

    now = datetime.now(timezone.utc).replace(tzinfo=None)
    candidates = []

    if user.is_ban and user.ban_until and naive(user.ban_until) > now:
        candidates.append(naive(user.ban_until))

    if user.device_fingerprint:
        same_device = (
            db.query(User)
            .filter(User.device_fingerprint == user.device_fingerprint, User.is_ban.is_(True))
            .all()
        )
        for u in same_device:
            if u.ban_until and naive(u.ban_until) > now:
                candidates.append(naive(u.ban_until))

    return max(candidates) if candidates else None


def _build_incident_out(incident, request: Request) -> IncidentOut:
    """Собирает ответ, добавляя абсолютные URL к медиафайлам."""
    base = str(request.base_url).rstrip("/")
    media = [
        MediaOut(
            id=m.id,
            filename=m.filename,
            media_type=m.media_type,
            url="{}/media/{}".format(base, m.filename),
        )
        for m in incident.media
    ]
    return IncidentOut(
        id=incident.id,
        author_id=incident.author_id,
        description=incident.description,
        latitude=incident.latitude,
        longitude=incident.longitude,
        created_at=incident.created_at,
        media=media,
    )


@router.post("", response_model=IncidentOut)
async def create_incident(
    request: Request,
    description: Optional[str] = Form(None),
    latitude: Optional[float] = Form(None),
    longitude: Optional[float] = Form(None),
    files: List[UploadFile] = File(default=[]),
    current: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    """Очевидец создаёт инцидент. Можно приложить несколько фото/видео и геолокацию."""
    banned_until = _ban_active_until(db, current)
    if banned_until is not None:
        raise HTTPException(
            status_code=status.HTTP_403_FORBIDDEN,
            detail="Вы заблокированы до {}".format(banned_until.strftime("%d-%m-%Y %H:%M")),
        )

    incident = Incident(
        author_id=current.id,
        description=description,
        latitude=latitude,
        longitude=longitude,
    )
    db.add(incident)
    db.flush()

    for upload in files:
        if not upload.filename:
            continue
        ext = Path(upload.filename).suffix
        stored_name = "{}{}".format(uuid.uuid4().hex, ext)
        dest = MEDIA_DIR / stored_name

        size = 0
        with open(dest, "wb") as buf:
            while True:
                chunk = await upload.read(1024 * 1024)
                if not chunk:
                    break
                size += len(chunk)
                if size > MAX_UPLOAD_SIZE:
                    buf.close()
                    dest.unlink(missing_ok=True)
                    raise HTTPException(
                        status_code=status.HTTP_413_REQUEST_ENTITY_TOO_LARGE,
                        detail="Файл слишком большой",
                    )
                buf.write(chunk)

        content_type = upload.content_type or ""
        media_type = "video" if content_type.startswith("video") else "photo"
        db.add(MediaFile(
            incident_id=incident.id,
            filename=stored_name,
            original_name=upload.filename,
            media_type=media_type,
        ))

    db.commit()
    db.refresh(incident)

    _notify_staff(db, incident)

    return _build_incident_out(incident, request)


def _notify_staff(db: Session, incident):
    """Пуш всем сотрудникам с включёнными уведомлениями.

    Сообщение приходит всем инспекторам, администраторам и начальникам,
    у кого включены уведомления и есть токен устройства.
    """
    staff = (
        db.query(User)
        .filter(
            User.role.in_([Role.inspector, Role.admin, Role.chief]),
            User.is_active.is_(True),
            User.notifications_enabled.is_(True),
            User.fcm_token.isnot(None),
        )
        .all()
    )
    if not staff:
        return

    title = "Новое сообщение от очевидца"
    body = incident.description or "Поступило сообщение о происшествии"
    for user in staff:
        send_push(
            user.fcm_token,
            title,
            body[:120],
            data={"incident_id": incident.id, "type": "new_incident"},
        )


@router.get("/my", response_model=List[IncidentOut])
def my_incidents(
    request: Request,
    current: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    """Очевидец смотрит свои отправленные инциденты."""
    items = (
        db.query(Incident)
        .filter(Incident.author_id == current.id)
        .order_by(Incident.created_at.desc())
        .all()
    )
    return [_build_incident_out(i, request) for i in items]


@router.get("", response_model=List[IncidentOut])
def list_incidents(
    request: Request,
    current: User = Depends(require_roles(Role.inspector, Role.admin, Role.chief)),
    db: Session = Depends(get_db),
):
    """Лента сообщений очевидцев для сотрудников (последние сверху)."""
    items = db.query(Incident).order_by(Incident.created_at.desc()).all()
    return [_build_incident_out(i, request) for i in items]
