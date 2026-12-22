from money import money


def history(db):
    print("\nИстория операций")
    rows = db.execute("""SELECT day, category, cents, comment FROM entries
                         ORDER BY day DESC, rowid DESC""")
    count = 0
    for day, category, cents, comment in rows:
        count += 1
        kind = "Доход" if cents > 0 else "Расход"
        print(f"{day} | {kind} | {category} | {money(cents)}")
        if comment:
            print(f"  Комментарий: {comment}")
    if not count:
        print("Операций пока нет.")
