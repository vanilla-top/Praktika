from datetime import date

from report import report
from week_range import week_range
from month_range import month_range
from year_range import year_range
from custom_range import custom_range


def report_menu(db):
    periods = {"1": week_range, "2": month_range, "3": year_range}
    while True:
        print("\nОтчёт\n1. Неделя (7 дней)\n2. Месяц (31 день)\n3. Год (365 дней)\n4. Свой диапазон\n0. Назад")
        choice = input("Выберите период: ").strip()
        if choice == "0":
            return
        if choice == "4":
            period = custom_range()
        elif choice in periods:
            period = periods[choice](date.today())
        else:
            print("Выберите пункт из меню.")
            continue
        if period:
            report(db, *period)

