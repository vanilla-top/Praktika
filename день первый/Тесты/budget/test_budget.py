"""Запуск из папки Тесты/budget: python test_budget.py"""
import sqlite3
import unittest
from datetime import date, timedelta
from io import StringIO
from unittest.mock import patch

import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[2] / "budget"))

from add_entry import add_entry
from history import history
from parse_amount import parse_amount
from prepare_database import prepare_database
from report import report
from validate_date import validate_date
from week_range import week_range
from month_range import month_range
from year_range import year_range


class BudgetTests(unittest.TestCase):
    def setUp(self):
        self.db = sqlite3.connect(":memory:")
        self.addCleanup(self.db.close)
        prepare_database(self.db)
        self.today = date.today()

    def test_allowed_dates(self):
        """Сегодня и ровно 14 дней назад разрешены."""
        for n in (0, 14):
            day = self.today - timedelta(days=n)
            self.assertEqual(validate_date(str(day)), day)

    def test_invalid_dates(self):
        """Будущее, давность 15 дней и ошибочные даты запрещены."""
        for day in (self.today + timedelta(days=1), self.today - timedelta(days=15),
                    "", "2025", "0000-01-01", "2025-02-30"):
            with self.subTest(day=day), self.assertRaises(ValueError):
                validate_date(str(day))

    def test_amount(self):
        """Сумма с запятой или точкой переводится в копейки."""
        self.assertEqual(parse_amount("12,5"), 1250)
        self.assertEqual(parse_amount("0.01"), 1)

    def test_invalid_amount(self):
        """Нулевые, отрицательные и некорректные суммы отклоняются."""
        for value in ("0", "-1", "1.234", "abc", ""):
            with self.subTest(value=value), self.assertRaises(ValueError):
                parse_amount(value)

    def test_category(self):
        """Пустая категория не попадает в базу."""
        with self.assertRaises(ValueError):
            add_entry(self.db, str(self.today), "  ", 100)
        self.assertEqual(self.db.execute("SELECT COUNT(*) FROM entries").fetchone()[0], 0)

    def test_history(self):
        """История показывает новые записи первыми и сохраняет комментарий."""
        add_entry(self.db, str(self.today), "Обед", -500, "Кафе")
        add_entry(self.db, str(self.today - timedelta(days=1)), "Доходы", 900)
        with patch("sys.stdout", new_callable=StringIO) as out:
            history(self.db)
        text = out.getvalue()
        self.assertLess(text.index("обед"), text.index("доходы"))
        self.assertIn("Кафе", text)
        self.assertEqual(text.count("Комментарий"), 1)

    def test_periods(self):
        """Все три периода включают сегодня и имеют точную длину."""
        for func, days in ((week_range, 7), (month_range, 31), (year_range, 365)):
            start, end = func(self.today)
            self.assertEqual(end, self.today)
            self.assertEqual((end - start).days + 1, days)

    def test_balance(self):
        """Отчёт учитывает обе границы и исключает более ранние операции."""
        start, end = week_range(self.today)
        add_entry(self.db, str(start), "Доход", 10000)
        add_entry(self.db, str(end), "Еда", -2050)
        add_entry(self.db, str(start - timedelta(days=1)), "Такси", -100)
        with patch("sys.stdout", new_callable=StringIO) as out:
            report(self.db, start, end)
        self.assertIn("Баланс за период: 79,50", out.getvalue())
        self.assertIn("еда: 20,50", out.getvalue())
        self.assertNotIn("такси", out.getvalue())


if __name__ == "__main__":
    unittest.main(verbosity=2)

