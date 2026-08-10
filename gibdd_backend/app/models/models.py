"""Модели базы данных.

Роли:
  - eyewitness — очевидец: отправляет сообщения о происшествиях
  - inspector  — инспектор: читает обращения, блокирует нарушителей
  - admin      — администратор: + добавляет инспекторов, свои уведомления
  - chief      — начальник: + добавляет администраторов и инспекторов, аудит

Сообщение очевидца сразу появляется в ленте у всех сотрудников с включёнными
уведомлениями.
"""
import enum
from datetime import datetime, timezone

from sqlalchemy import (
    Column, Integer, String, DateTime, Boolean, ForeignKey, Enum, Text, Float
)
from sqlalchemy.orm import relationship

from app.core.database import Base


def utcnow():
    return datetime.now(timezone.utc)


class Role(str, enum.Enum):
    eyewitness = "eyewitness"
    inspector = "inspector"
    admin = "admin"
    chief = "chief"


class User(Base):
    __tablename__ = "users"

    id = Column(Integer, primary_key=True, index=True)
    # Телефон — устаревший логин (вход теперь по штрих-коду). Оставлен для совместимости.
    phone = Column(String, unique=True, nullable=True, index=True)
    password_hash = Column(String, nullable=True)
    full_name = Column(String, nullable=True)
    role = Column(Enum(Role), default=Role.eyewitness, nullable=False)

    # Идентификатор устройства: у очевидца — анонимная привязка, у сотрудника —
    # устройство, привязанное при активации штрих-кода (один номер на устройство).
    device_id = Column(String, unique=True, nullable=True, index=True)

    # Кто завёл этого сотрудника (аудит): начальник или администратор.
    created_by_id = Column(Integer, ForeignKey("users.id"), nullable=True)
    created_by = relationship("User", remote_side=[id], foreign_keys=[created_by_id])

    # Любой сотрудник может заглушить уведомления только себе.
    notifications_enabled = Column(Boolean, default=True, nullable=False)

    is_active = Column(Boolean, default=True, nullable=False)
    created_at = Column(DateTime, default=utcnow, nullable=False)

    fcm_token = Column(String, nullable=True)

    # Отпечаток устройства (ANDROID_ID + поля Build), хэш. Нужен, чтобы бан
    # следовал за устройством, даже если очевидец сменил аккаунт/device_id.
    device_fingerprint = Column(String, index=True, nullable=True)

    # Блокировка: первый раз на 1 день, повторно на 30 дней
    is_ban = Column(Boolean, default=False, nullable=False)
    ban_count = Column(Integer, default=0, nullable=False)
    ban_until = Column(DateTime, nullable=True)

    incidents = relationship("Incident", back_populates="author", foreign_keys="Incident.author_id")


class Incident(Base):
    """Сообщение очевидца о происшествии. Пересылается сотрудникам, без статусов."""
    __tablename__ = "incidents"

    id = Column(Integer, primary_key=True, index=True)
    author_id = Column(Integer, ForeignKey("users.id"), nullable=False)

    description = Column(Text, nullable=True)
    latitude = Column(Float, nullable=True)
    longitude = Column(Float, nullable=True)

    created_at = Column(DateTime, default=utcnow, nullable=False)

    author = relationship("User", back_populates="incidents", foreign_keys=[author_id])
    media = relationship("MediaFile", back_populates="incident", cascade="all, delete-orphan")


class MediaFile(Base):
    """Фото или видео, прикреплённое к инциденту."""
    __tablename__ = "media_files"

    id = Column(Integer, primary_key=True, index=True)
    incident_id = Column(Integer, ForeignKey("incidents.id"), nullable=False)
    filename = Column(String, nullable=False)
    original_name = Column(String, nullable=True)
    media_type = Column(String, nullable=True)
    created_at = Column(DateTime, default=utcnow, nullable=False)

    incident = relationship("Incident", back_populates="media")


class EnrollmentToken(Base):
    """Штрих-код для активации сотрудника.

    Начальник/администратор создаёт код под роль. Сотрудник сканирует его и
    привязывает устройство — создаётся учётка с этой ролью. Код одноразовый.
    """
    __tablename__ = "enrollment_tokens"

    id = Column(Integer, primary_key=True, index=True)
    code = Column(String, unique=True, nullable=False, index=True)
    role = Column(Enum(Role), nullable=False)

    created_by_id = Column(Integer, ForeignKey("users.id"), nullable=True)
    created_at = Column(DateTime, default=utcnow, nullable=False)
    expires_at = Column(DateTime, nullable=True)

    used = Column(Boolean, default=False, nullable=False)
    used_by_id = Column(Integer, ForeignKey("users.id"), nullable=True)
    used_at = Column(DateTime, nullable=True)

    created_by = relationship("User", foreign_keys=[created_by_id])
    used_by = relationship("User", foreign_keys=[used_by_id])
