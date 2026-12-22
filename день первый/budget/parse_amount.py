import re

def parse_amount(value):
    value = value.strip().replace(",", ".")
    if not re.fullmatch(r"[0-9]{1,12}(\.[0-9]{1,2})?", value):
        raise ValueError("Введите сумму до 12 цифр и не более двух знаков после запятой.")
    rubles, _, fraction = value.partition(".")
    cents = int(rubles) * 100 + int(fraction.ljust(2, "0"))
    if cents == 0:
        raise ValueError("Сумма должна быть больше нуля.")
    return cents
