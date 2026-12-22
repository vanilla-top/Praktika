from datetime import timedelta


def week_range(today):
    return today - timedelta(days=6), today
