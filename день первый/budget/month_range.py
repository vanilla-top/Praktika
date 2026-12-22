from datetime import timedelta


def month_range(today):
    return today - timedelta(days=30), today
