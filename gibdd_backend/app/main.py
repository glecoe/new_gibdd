"""Точка входа FastAPI.

Запуск:
    uvicorn app.main:app --reload --host 0.0.0.0 --port 8000

При первом старте создаёт таблицы и одноразовый штрих-код активации начальника,
если в БД ещё нет ни одного сотрудника. Код печатается в консоль — его нужно
отсканировать в приложении сотрудника, чтобы привязать устройство начальника.
"""
from fastapi import FastAPI
from fastapi.middleware.cors import CORSMiddleware
from fastapi.staticfiles import StaticFiles

from app.core.config import MEDIA_DIR, FIRST_CHIEF_CODE
from app.core.codes import generate_enrollment_code
from app.core.database import Base, engine, SessionLocal
from app.core.push import init_firebase
from app.models.models import User, Role, EnrollmentToken
from app.routers import auth, incidents, admin, ban

app = FastAPI(title="ГИБДД — оперативное уведомление", version="1.0.0")

# CORS: для разработки разрешаем всё. В проде сузить до адресов клиентов.
app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],
    allow_credentials=True,
    allow_methods=["*"],
    allow_headers=["*"],
)

# Раздача загруженных медиафайлов
app.mount("/media", StaticFiles(directory=str(MEDIA_DIR)), name="media")

app.include_router(auth.router)
app.include_router(incidents.router)
app.include_router(admin.router)
app.include_router(ban.router)


def init_db():
    """Создаёт таблицы и код активации начальника, если сотрудников ещё нет."""
    Base.metadata.create_all(bind=engine)
    db = SessionLocal()
    try:
        has_staff = db.query(User).filter(
            User.role.in_([Role.chief, Role.admin, Role.inspector])
        ).first()
        # Пока в системе нет ни одного сотрудника — нужен код активации начальника.
        # Создаём его при первом старте, а затем печатаем при КАЖДОМ запуске,
        # пока начальник не активирован (чтобы код всегда был под рукой).
        if has_staff is None:
            pending_chief = db.query(EnrollmentToken).filter(
                EnrollmentToken.role == Role.chief,
                EnrollmentToken.used.is_(False),
            ).first()
            if pending_chief is None:
                code = FIRST_CHIEF_CODE or generate_enrollment_code()
                pending_chief = EnrollmentToken(code=code, role=Role.chief)
                db.add(pending_chief)
                db.commit()
                db.refresh(pending_chief)
            print("=" * 60)
            print(f"[seed] Код активации НАЧАЛЬНИКА: {pending_chief.code}")
            print("[seed] Введите его в приложении сотрудника (онбординг → ")
            print("[seed] 'Ввести код вручную') или отсканируйте как QR.")
            print("=" * 60)
    finally:
        db.close()


@app.on_event("startup")
def on_startup():
    init_db()
    init_firebase()


@app.get("/")
def root():
    return {"status": "ok", "service": "gibdd-api"}
