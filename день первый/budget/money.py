def money(cents):
    rubles, fraction = divmod(abs(cents), 100)
    return f"{'-' if cents < 0 else ''}{rubles},{fraction:02d} руб."
