"""Однопользовательская реляционная СУБД."""
import json
import math
import os
from copy import deepcopy
from pathlib import Path
from tempfile import NamedTemporaryFile, mkdtemp
import re

TYPES = {"INT": int, "FLOAT": float, "STR": str, "BOOL": bool}


class DBError(ValueError):
    pass


def check(ok, message):
    if not ok:
        raise DBError(message)


def valid_name(name):
    check(isinstance(name, str) and name.isidentifier(), f"Недопустимое имя: {name}")


class Table:
    def __init__(self, schema, rows):
        check(isinstance(schema, dict) and schema, "Нужна непустая схема")
        self.schema = deepcopy(schema)
        keys = []
        for name, spec in self.schema.items():
            valid_name(name)
            check(isinstance(spec, dict) and set(spec) <= {"type", "pk", "not_null"},
                  f"Ошибка описания поля {name}")
            check(isinstance(spec.get("type"), str) and spec["type"] in TYPES,
                  f"Неизвестный тип поля {name}")
            for flag in ("pk", "not_null"):
                check(type(spec.get(flag, False)) is bool, f"Неверный флаг {flag}")
            if spec.get("pk"):
                keys.append(name)
        check(len(keys) <= 1, "Допускается один первичный ключ")
        self.pk = keys[0] if keys else None
        check(isinstance(rows, list), "Ожидался список строк")
        self.rows = []
        self.index = {}
        for row in rows:
            self.add(row)

    def validate(self, data, partial=False):
        check(isinstance(data, dict), "Ожидался словарь полей")
        check(data.keys() <= self.schema.keys(), "Есть неизвестные столбцы")
        for col, spec in self.schema.items():
            if partial and col not in data:
                continue
            value = data.get(col)
            if value is None:
                check(col != self.pk and not spec.get("not_null"), f"{col}: запрещён NULL")
            else:
                check(type(value) is TYPES[spec["type"]], f"{col}: требуется {spec['type']}")
                if type(value) is float:
                    check(math.isfinite(value), f"{col}: требуется конечное число")

    def add(self, data):
        self.validate(data)
        row = {key: data.get(key) for key in self.schema}
        if self.pk:
            key = row[self.pk]
            check(key not in self.index, f"Повтор первичного ключа: {key}")
            self.index[key] = row
        self.rows.append(row)

    def matching(self, where):
        if where is None:
            return self.rows
        if callable(where):
            return [r for r in self.rows if where(r.copy())]
        self.validate(where, partial=True)
        candidates = self.rows
        if self.pk in where:
            row = self.index.get(where[self.pk])
            candidates = [] if row is None else [row]
        return [r for r in candidates if where.items() <= r.items()]


class Database:
    def __init__(self, directory):
        folder = Path(directory)
        folder.mkdir(parents=True, exist_ok=True)
        self.path = folder / "CURRENT"
        self.tables = {}
        self.pending = None
        legacy = folder / "database.json"
        try:
            if self.path.exists():
                version = self.path.read_text(encoding="utf-8").strip()
                check(re.fullmatch(r"tables_[a-z0-9_]+", version), "Неверная версия базы")
                location = folder / version
                names = json.loads((location / "manifest.json").read_text(encoding="utf-8"))
                check(isinstance(names, list), "Неверный список таблиц")
                for name in names:
                    valid_name(name)
                    check(name not in self.tables, "Повтор таблицы")
                    file = location / f"{name}.table.json"
                    item = json.loads(file.read_text(encoding="utf-8"))
                    self.tables[name] = Table(item["schema"], item["rows"])
            else:
                if legacy.exists():
                    raw = json.loads(legacy.read_text(encoding="utf-8"))
                    check(isinstance(raw, dict), "Ожидался словарь таблиц")
                    for name, item in raw.items():
                        valid_name(name)
                        self.tables[name] = Table(item["schema"], item["rows"])
                self._save(self.tables)
        except (ValueError, KeyError, TypeError, FileNotFoundError) as error:
            raise DBError(f"Ошибка чтения базы {folder}: {error}") from error

    @property
    def table_dir(self):
        return self.path.parent / self.path.read_text(encoding="utf-8").strip()

    @staticmethod
    def _write_json(path, data):
        with path.open("x", encoding="utf-8") as file:
            json.dump(data, file, ensure_ascii=False, indent=2, allow_nan=False)
            file.flush()
            os.fsync(file.fileno())

    def _save(self, tables):
        # Сначала готовим полный набор файлов, затем переключаем версию.
        folder = self.path.parent
        location = Path(mkdtemp(prefix="tables_", dir=folder))
        temp = None
        try:
            for name, table in tables.items():
                self._write_json(location / f"{name}.table.json",
                                 dict(schema=table.schema, rows=table.rows))
            self._write_json(location / "manifest.json", list(tables))
            with NamedTemporaryFile("w", dir=folder, encoding="utf-8",
                                    delete=False) as file:
                temp = Path(file.name)
                file.write(location.name)
                file.flush()
                os.fsync(file.fileno())
            os.replace(temp, self.path)
        except Exception:
            if temp is not None:
                temp.unlink(missing_ok=True)
            raise

    def _current(self):
        return self.tables if self.pending is None else self.pending

    def _table(self, name):
        valid_name(name)
        check(name in self._current(), f"Таблица {name} не найдена")
        return self._current()[name]

    def _put(self, name, table):
        if self.pending is None:
            updated = {**self.tables, name: table}
            self._save(updated)
            self.tables = updated
        else:
            self.pending[name] = table

    def create_table(self, table_name, schema):
        valid_name(table_name)
        check(table_name not in self._current(), "Таблица уже существует")
        self._put(table_name, Table(schema, []))

    def insert(self, table_name, row_data):
        table = self._table(table_name)
        if self.pending is None:
            table = deepcopy(table)
        table.add(row_data)
        self._put(table_name, table)

    def select(self, table_name, columns_list=None, where_condition=None):
        t = self._table(table_name)
        cols = list(t.schema) if columns_list is None else columns_list
        check(isinstance(cols, (list, tuple)) and all(isinstance(c, str) and c in t.schema
              for c in cols), "Неверный список столбцов")
        return [{c: row[c] for c in cols} for row in t.matching(where_condition)]

    def update(self, table_name, where_condition, changes):
        t = self._table(table_name)
        t.validate(changes, partial=True)
        selected = {id(r) for r in t.matching(where_condition)}
        if selected:
            rows = [dict(r, **changes) if id(r) in selected else r for r in t.rows]
            # Проверяем весь результат до замены, включая уникальность новых ключей.
            self._put(table_name, Table(t.schema, rows))
        return len(selected)

    def delete_by_id(self, table_name, pk_value):
        t = self._table(table_name)
        check(t.pk, "Нет первичного ключа")
        t.validate({t.pk: pk_value}, partial=True)
        if pk_value not in t.index:
            return 0
        self._put(table_name, Table(t.schema, [r for r in t.rows if r[t.pk] != pk_value]))
        return 1

    def join(self, table1, table2, key1, key2):
        a, b = self._table(table1), self._table(table2)
        check(key1 in a.schema and key2 in b.schema, "Нет столбца для JOIN")
        check(a.schema[key1]["type"] == b.schema[key2]["type"], "Разные типы ключей")
        buckets = {}
        for row in b.rows:
            if row[key2] is not None:
                buckets.setdefault(row[key2], []).append(row)
        right = table2 if table1 != table2 else table2 + "_2"
        result = []
        for x in a.rows:
            for y in buckets.get(x[key1], []):
                pair = {f"{table1}.{k}": v for k, v in x.items()}
                pair.update({f"{right}.{k}": v for k, v in y.items()})
                result.append(pair)
        return result

    def aggregate(self, table_name, column, operation):
        t = self._table(table_name)
        check(column in t.schema and t.schema[column]["type"] in ("INT", "FLOAT"),
              "Нужен числовой столбец")
        values = [r[column] for r in t.rows if r[column] is not None]
        funcs = {"COUNT": len, "SUM": sum, "AVG": lambda v: sum(v)/len(v),
                 "MIN": min, "MAX": max}
        op = str(operation).upper()
        check(op in funcs, "Неизвестная операция")
        return funcs[op](values) if values or op == "COUNT" else None

    def begin_transaction(self):
        check(self.pending is None, "Транзакция уже открыта")
        self.pending = deepcopy(self.tables)

    def commit(self):
        check(self.pending is not None, "Нет открытой транзакции")
        self._save(self.pending)
        self.tables, self.pending = self.pending, None

    def rollback(self):
        check(self.pending is not None, "Нет открытой транзакции")
        self.pending = None


def open_db(directory_path):
    return Database(directory_path)
