from datetime import date, timedelta
import re


def validate_date(value):
    today = date.today()
    if not re.fullmatch(r"[0-9]{4}-[0-9]{2}-[0-9]{2}", value):
        raise ValueError(f"Введите полную дату ГГГГ-ММ-ДД, например {today}.")
    try:
        day = date.fromisoformat(value)
    except ValueError:
        raise ValueError("Такой даты не существует.") from None
    earliest = today - timedelta(days=14)
    if not earliest <= day <= today:
        raise ValueError(f"Допустимые даты с {earliest} по {today} включительно.")
    return day

