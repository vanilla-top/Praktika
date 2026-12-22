from datetime import timedelta


def year_range(today):
    return today - timedelta(days=364), today
