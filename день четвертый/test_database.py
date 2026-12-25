import unittest
from tempfile import TemporaryDirectory
from unittest.mock import patch
from database import open_db, DBError
from demo import STUDENTS, GRADES


class TestDatabase(unittest.TestCase):
    def setUp(self):
        tmp = TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.path = tmp.name
        self.db = open_db(self.path)
        self.db.create_table("s", STUDENTS)
        self.db.insert("s", dict(id=1, name="Анна"))

    def test_validation(self):
        for row in [dict(id=1, name="А"), dict(id=2), dict(id=True, name="А"),
                    dict(id="2", name="А"), dict(id=2, name="А", extra=0),
                    dict(id=2, name="А", active=1), dict(id=None, name="А")]:
            self.assertRaises(DBError, self.db.insert, "s", row)
        self.assertRaises(DBError, self.db.select, "missing")
        self.assertRaises(DBError, self.db.select, "s", ["missing"])

    def test_update(self):
        d = self.db
        d.insert("s", dict(id=2, name="Иван"))
        for changes in [{"id": 2}, {"name": None}, {"name": 5}, {"extra": 1}]:
            self.assertRaises(DBError, d.update, "s", {"id": 1}, changes)
        self.assertEqual(d.update("s", {"id": 1}, {"id": 3}), 1)
        self.assertEqual(d.select("s", ["name"], {"id": 3}), [{"name": "Анна"}])
        self.assertEqual(d.delete_by_id("s", 1), 0)
        self.assertEqual(d.delete_by_id("s", 3), 1)
        self.assertEqual(len(open_db(self.path).select("s")), 1)

    def test_join_stats(self):
        d = self.db
        d.create_table("g", GRADES)
        self.assertIsNone(d.aggregate("g", "score", "AVG"))
        for i in range(3):
            d.insert("g", dict(id=i, student_id=1+i//2, score=3.0+i))
        rows = d.join("s", "g", "id", "student_id")
        self.assertEqual([r["g.score"] for r in rows], [3, 4])
        self.assertEqual([d.aggregate("g", "score", op) for op in
                          "COUNT SUM AVG MIN MAX".split()], [3, 12, 4, 3, 5])

    def test_transaction(self):
        d = self.db
        d.begin_transaction()
        self.assertRaises(DBError, d.begin_transaction)
        d.delete_by_id("s", 1)
        d.create_table("g", GRADES)
        self.assertEqual(d.select("s"), [])
        self.assertEqual(len(open_db(self.path).select("s")), 1)
        d.rollback()
        self.assertRaises(DBError, d.select, "g")
        self.assertRaises(DBError, d.commit)
        d.begin_transaction()
        d.update("s", {}, {"active": True})
        d.commit()
        self.assertTrue(open_db(self.path).select("s")[0]["active"])

    def test_write_failure(self):
        with patch("database.os.replace", side_effect=OSError):
            self.assertRaises(OSError, self.db.delete_by_id, "s", 1)
        self.assertEqual(len(self.db.select("s")), 1)
        self.assertEqual(len(open_db(self.path).select("s")), 1)

    def test_empty_file(self):
        (self.db.table_dir / "s.table.json").write_bytes(b"")
        self.assertRaises(DBError, open_db, self.path)

    def test_separate_files(self):
        d = self.db
        d.create_table("g", GRADES)
        old = d.table_dir
        self.assertEqual({f.name for f in old.glob("*.table.json")},
                         {"s.table.json", "g.table.json"})
        d.begin_transaction()
        d.insert("g", dict(id=1, student_id=1, score=5.0))
        d.update("s", {}, {"active": True})
        self.assertEqual(old, d.table_dir)
        self.assertEqual(open_db(self.path).select("g"), [])
        d.commit()
        other = open_db(self.path)
        self.assertTrue(other.select("s")[0]["active"])
        self.assertEqual(other.select("g")[0]["score"], 5.0)
