from validate_date import validate_date


def add_entry(db, day, category, cents, comment=""):
    day = validate_date(day)
    category = category.strip()
    if not category:
        raise ValueError("Укажите категорию.")
    with db:
        db.execute("INSERT INTO entries (day, category, cents, comment) VALUES (?, ?, ?, ?)",
                   (day.isoformat(), category.casefold(), cents, comment.strip()))
