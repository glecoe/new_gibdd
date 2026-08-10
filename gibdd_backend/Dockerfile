# Бэкенд ГИБДД — образ для прод-сервера
FROM python:3.11-slim

ENV PYTHONUNBUFFERED=1 \
    PYTHONDONTWRITEBYTECODE=1 \
    PIP_NO_CACHE_DIR=1

WORKDIR /app

# Зависимости отдельно — кешируется слой
COPY requirements.txt .
RUN pip install --no-cache-dir -r requirements.txt

# Код приложения
COPY app ./app

# Каталоги для данных (монтируются томами в docker-compose)
RUN mkdir -p /app/db /app/media

EXPOSE 8000

# Прод-запуск без --reload. Один воркер: SQLite + in-process опрос.
CMD ["uvicorn", "app.main:app", "--host", "0.0.0.0", "--port", "8000"]
