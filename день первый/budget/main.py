from pathlib import Path
import sqlite3

from history import history
from prepare_database import prepare_database
from add_income import add_income
from add_expense import add_expense
from report_menu import report_menu


def main():
    path = Path(__file__).with_name("budget.db")
    with sqlite3.connect(path) as db:
        prepare_database(db)
        while True:
            print("\n1. Доход   2. Расход   3. Отчёт   4. История операций   0. Выход")
            choice = input("Выберите пункт: ").strip()
            if choice == "0":
                return
            try:
                if choice == "1":
                    add_income(db)
                elif choice == "2":
                    add_expense(db)
                elif choice == "3":
                    report_menu(db)
                elif choice == "4":
                    history(db)
                else:
                    print("Выберите пункт из меню.")
            except ValueError as error:
                print("Ошибка:", error)


if __name__ == "__main__":
    main()
