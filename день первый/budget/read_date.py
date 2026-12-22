from validate_date import validate_date


def read_date():
    while True:
        try:
            return validate_date(input("Дата ГГГГ-ММ-ДД: ").strip()).isoformat()
        except ValueError as error:
            print(error)
