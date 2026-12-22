def read_category():
    while True:
        category = input("Категория: ").strip()
        if category:
            return category
        print("Укажите категорию.")
