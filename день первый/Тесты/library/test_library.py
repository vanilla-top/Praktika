"""Запуск из папки Тесты/library: python test_library.py. Проверяется library.exe."""
import subprocess
import tempfile
import unittest
from pathlib import Path

PROGRAM = Path(__file__).resolve().parents[2] / "library" / "library.exe"


class LibraryTests(unittest.TestCase):
    def setUp(self):
        self.folder = tempfile.TemporaryDirectory()
        self.addCleanup(self.folder.cleanup)

    def menu(self, *commands):
        # Каждый вызов запускает программу заново в тестовой папке.
        result = subprocess.run(
            [str(PROGRAM)], cwd=self.folder.name, encoding="utf-8",
            input="\n".join((*commands, "0", "")), capture_output=True,
            check=True, timeout=10)
        return result.stdout

    def add_book(self):
        self.menu("1", "Война и мир", "Толстой")

    def test_empty(self):
        """Новый каталог пуст."""
        self.assertIn("Книг не найдено", self.menu("2"))

    def test_save(self):
        """Книга сохраняется после перезапуска."""
        self.add_book()
        self.assertIn("1. Война и мир — Толстой | В наличии", self.menu("2"))

    def test_search(self):
        """Поиск по автору и части названия исключает другие книги."""
        self.add_book()
        self.menu("1", "Идиот", "Достоевский")
        for query in ("Толстой", "Война"):
            text = self.menu("3", query)
            self.assertIn("Война и мир", text)
            self.assertNotIn("Идиот", text)

    def test_issue(self):
        """После выдачи в каталоге видно имя читателя."""
        self.add_book()
        self.menu("4", "1", "Анна")
        self.assertIn("На руках у: Анна", self.menu("2"))

    def test_duplicate(self):
        """Повторная выдача не меняет читателя."""
        self.add_book()
        self.menu("4", "1", "Анна")
        self.assertIn("Книга уже выдана", self.menu("4", "1", "Иван"))
        self.assertIn("На руках у: Анна", self.menu("2"))

    def test_return(self):
        """Возврат освобождает книгу и убирает её из списка выдач."""
        self.add_book()
        self.menu("4", "1", "Анна", "5", "1")
        self.assertIn("В наличии", self.menu("2"))
        self.assertIn("Все книги в библиотеке", self.menu("6"))

    def test_invalid_number(self):
        """Несуществующий номер отклоняется."""
        self.add_book()
        self.assertIn("Такого номера нет", self.menu("4", "99", "Анна"))
        self.assertIn("В наличии", self.menu("2"))

    def test_loans(self):
        """Две книги одного читателя выводятся под одним именем."""
        self.add_book()
        self.menu("1", "Идиот", "Достоевский", "4", "1", "Анна", "4", "2", "Анна")
        text = self.menu("6")
        self.assertEqual(text.count("Анна:"), 1)
        self.assertIn("№1 Война и мир", text)
        self.assertIn("№2 Идиот", text)


if __name__ == "__main__":
    unittest.main(verbosity=2)

