from datetime import date


def custom_range():
    dates = []
    for label in ("Начало", "Конец"):
        while True:
            value = input(f"{label} периода (ГГГГ-ММ-ДД, 0 — назад): ").strip()
            if value == "0":
                return None
            try:
                day = date.fromisoformat(value)
                if value != day.isoformat():
                    raise ValueError
            except ValueError:
                print("Введите существующую дату в формате ГГГГ-ММ-ДД.")
                continue
            if dates and day < dates[0]:
                print("Конец периода не может быть раньше начала.")
                continue
            dates.append(day)
            break
    return tuple(dates)
