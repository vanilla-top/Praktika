from money import money


def report(db, start, end):
    income = expense = 0
    categories = {}
    rows = db.execute("SELECT category, cents FROM entries WHERE day BETWEEN ? AND ?",
                      (start.isoformat(), end.isoformat()))
    for category, cents in rows:
        if cents > 0:
            income += cents
        else:
            expense -= cents
            categories[category] = categories.get(category, 0) - cents

    print(f"\nЗа период с {start} по {end}: доходы {money(income)}, расходы {money(expense)}")
    print("Баланс за период:", money(income - expense))
    if categories:
        print("Расходы по категориям:")
        for name in sorted(categories, key=categories.get, reverse=True):
            print(f"  {name}: {money(categories[name])}")
