"""Генерация кодов активации сотрудников.

Код — случайный бессмысленный набор символов (без префиксов вроде GIBDD/INSP),
чтобы по нему нельзя было понять роль или угадать его. Роль хранится отдельно
в записи EnrollmentToken, а не в самом коде.
"""
import secrets

# Алфавит без визуально похожих символов (0/O, 1/I/L) — легче считать/ввести вручную.
_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"


def generate_enrollment_code(length: int = 10) -> str:
    """Случайный код из заглавных букв и цифр, напр. 'K7QF2M9XPB'."""
    return "".join(secrets.choice(_ALPHABET) for _ in range(length))
