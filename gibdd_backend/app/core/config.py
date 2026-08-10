"""Конфигурация приложения. Значения берутся из переменных окружения с дефолтами.

Если рядом с проектом есть файл .env — он подхватывается автоматически
(см. .env.example).
"""
import os
from pathlib import Path

BASE_DIR = Path(__file__).resolve().parent.parent.parent

# Подхватываем .env, если он есть (python-dotenv). Не падаем, если пакета нет.
try:
    from dotenv import load_dotenv
    load_dotenv(BASE_DIR / ".env")
except Exception:
    pass

# Папка для загруженных медиафайлов (фото/видео от очевидцев)
MEDIA_DIR = BASE_DIR / "media"
MEDIA_DIR.mkdir(exist_ok=True)

# Путь к базе SQLite
DATABASE_URL = os.getenv("DATABASE_URL", f"sqlite:///{BASE_DIR / 'gibdd.db'}")

# JWT
SECRET_KEY = os.getenv("SECRET_KEY", "CHANGE_ME_IN_PRODUCTION_please_use_env_var")
ALGORITHM = "HS256"
ACCESS_TOKEN_EXPIRE_MINUTES = int(os.getenv("ACCESS_TOKEN_EXPIRE_MINUTES", "10080"))  # 7 дней

# Сид первого начальника. При пустой БД создаётся одноразовый код активации
# начальника. По умолчанию он СЛУЧАЙНЫЙ (генерится при первом старте и печатается
# в консоль). Можно зафиксировать свой код через переменную FIRST_CHIEF_CODE.
FIRST_CHIEF_CODE = os.getenv("FIRST_CHIEF_CODE")  # None → сгенерировать случайно
FIRST_CHIEF_NAME = os.getenv("FIRST_CHIEF_NAME", "Главный начальник")

# Сколько времени действует созданный штрих-код активации (часов)
ENROLLMENT_TTL_HOURS = int(os.getenv("ENROLLMENT_TTL_HOURS", "72"))

# Лимит размера загружаемого файла (50 МБ)
MAX_UPLOAD_SIZE = 50 * 1024 * 1024
