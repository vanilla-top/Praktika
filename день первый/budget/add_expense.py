from read_date import read_date
from read_category import read_category
from add_entry import add_entry
from parse_amount import parse_amount


def add_expense(db):
    day = read_date()
    category = read_category()
    amount = parse_amount(input("Сумма в рублях: "))
    comment = input("Комментарий (Enter — пропустить): ").strip()
    add_entry(db, day, category, -amount, comment)
    print("Операция сохранена.")
