from pathlib import Path
from tempfile import mkdtemp
from database import open_db, DBError

ID = {"type": "INT", "pk": True}
STUDENTS = {"id": ID, "name": {"type": "STR", "not_null": True},
            "group": {"type": "STR"}, "active": {"type": "BOOL"}}
GRADES = {"id": ID, "student_id": {"type": "INT", "not_null": True},
          "subject": {"type": "STR"}, "score": {"type": "FLOAT", "not_null": True}}


def main():
    folder = mkdtemp(prefix="demo_", dir=Path(__file__).resolve().parent)
    print("Каталог базы:", folder)
    db = open_db(folder)
    db.begin_transaction()
    db.create_table("Students", STUDENTS)
    db.create_table("Grades", GRADES)
    names = "Анна Иван Ольга Олег Мария Илья Дарья Пётр Елена Павел Вера Тимур Алиса Егор Софья Лев Юлия Артём Нина Роман".split()
    for i, name in enumerate(names, 1):
        db.insert("Students", dict(id=i, name=name, group=f"ИС-{21+i%2}", active=True))
    for i in range(30):
        db.insert("Grades", dict(id=i+1, student_id=i%20+1,
                  subject="Базы данных" if i < 20 else "Сети", score=float(5-i%4)))
    db.commit()
    print("Созданы 20 студентов и 30 оценок.")
    print("Группа ИС-21:", db.select("Students", ["name"], {"group": "ИС-21"}))
    print("Отличные оценки:", db.select("Grades", ["student_id"], lambda r: r["score"] > 4))
    print("INNER JOIN")
    for row in db.join("Students", "Grades", "id", "student_id"):
        print(f"{row['Students.name']:10} {row['Grades.subject']:14} {row['Grades.score']:.0f}")
    for op in ("COUNT", "SUM", "AVG", "MIN", "MAX"):
        print(op, db.aggregate("Grades", "score", op))
    try:
        db.insert("Students", {"id": 1, "name": "Иван"})
    except DBError as error:
        print("Проверка уникальности:", error)
    db.begin_transaction()
    db.delete_by_id("Students", 1)
    print("После удаления:", db.select("Students", None, {"id": 1}))
    db.rollback()
    print("После ROLLBACK:", db.select("Students", None, {"id": 1}))
    db.begin_transaction()
    db.update("Students", {"id": 1}, {"group": "ИС-23"})
    db.delete_by_id("Grades", 30)
    db.commit()
    print("COMMIT. Анна переведена в ИС-23, оценка №30 удалена.")
    del db
    db = open_db(folder)
    print("Файлы таблиц:", db.table_dir)
    print("Новый сеанс:", db.select("Students", None, {"id": 1}))
    print("Осталось оценок:", db.aggregate("Grades", "score", "COUNT"))
    print("Оценка №30:", db.select("Grades", None, {"id": 30}))


if __name__ == "__main__":
    try:
        main()
    except (DBError, OSError) as error:
        raise SystemExit(f"Ошибка: {error}")
