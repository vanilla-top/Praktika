def prepare_database(db):
    with db:
        db.execute("""CREATE TABLE IF NOT EXISTS entries (
            day TEXT NOT NULL, category TEXT NOT NULL, cents INTEGER NOT NULL,
            comment TEXT NOT NULL DEFAULT ''
        )""")
        columns = {row[1] for row in db.execute("PRAGMA table_info(entries)")}
        if "comment" not in columns:
            db.execute("ALTER TABLE entries ADD COLUMN comment TEXT NOT NULL DEFAULT ''")
