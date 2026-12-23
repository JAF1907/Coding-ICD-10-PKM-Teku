import argparse
import csv
import json
import re
import sqlite3
from pathlib import Path

SCHEMA_SQL = """
PRAGMA journal_mode = OFF;
PRAGMA synchronous = OFF;

DROP TABLE IF EXISTS icd10_fts;
DROP TABLE IF EXISTS icd10_master;
DROP TABLE IF EXISTS pkm_shortcuts;
DROP TABLE IF EXISTS favorites;

CREATE TABLE icd10_master (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    code TEXT NOT NULL UNIQUE,
    code_nodot TEXT NOT NULL,
    parent_code TEXT,
    chapter TEXT,
    desc_en TEXT NOT NULL,
    desc_id TEXT DEFAULT '',
    is_billable INTEGER DEFAULT 1,
    notes TEXT DEFAULT ''
);

CREATE INDEX idx_icd10_code_nodot ON icd10_master(code_nodot);
CREATE INDEX idx_icd10_parent ON icd10_master(parent_code);

CREATE VIRTUAL TABLE icd10_fts USING fts5(
    code,
    code_nodot,
    desc_en,
    desc_id,
    notes,
    content='icd10_master',
    content_rowid='id',
    tokenize='unicode61 remove_diacritics 2'
);

CREATE TABLE pkm_shortcuts (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    alias TEXT NOT NULL,
    code TEXT NOT NULL,
    unit TEXT DEFAULT 'Umum',
    note TEXT DEFAULT ''
);

CREATE INDEX idx_shortcuts_alias ON pkm_shortcuts(alias);

CREATE TABLE favorites (
    code TEXT PRIMARY KEY,
    unit TEXT DEFAULT 'Umum',
    pinned_at INTEGER DEFAULT (strftime('%s', 'now'))
);
"""


def normalize_code(raw_code: str) -> tuple[str, str, str | None, str | None]:
    code = (raw_code or "").strip().upper()
    code_nodot = re.sub(r"[^A-Z0-9]", "", code)
    if len(code_nodot) > 3:
        parent = (
            f"{code_nodot[:3]}.{code_nodot[3]}"
            if len(code_nodot) == 4
            else code_nodot[:3]
        )
    else:
        parent = None
    chapter = code_nodot[0] if code_nodot else None
    return code, code_nodot, parent, chapter


def pick_field(row: dict, candidates: list[str], default: str = "") -> str:
    lowered = {k.lower().strip(): v for k, v in row.items()}
    for key in candidates:
        if key in lowered and lowered[key] is not None:
            val = str(lowered[key]).strip()
            if val:
                return val
    return default


def parse_billable(raw_val: str, code_nodot: str) -> int:
    if raw_val != "":
        value = raw_val.strip().lower()
        if value in {"0", "false", "no", "n", "header"}:
            return 0
        if value in {"1", "true", "yes", "y", "billable"}:
            return 1
    return 0 if len(code_nodot) == 3 else 1


def load_rows(input_path: Path) -> list[dict]:
    ext = input_path.suffix.lower()
    if ext == ".csv":
        with input_path.open("r", encoding="utf-8-sig", newline="") as file:
            sample = file.read(2048)
            file.seek(0)
            dialect = (
                csv.Sniffer().sniff(sample, delimiters=",;\t|")
                if sample
                else csv.excel
            )
            return list(csv.DictReader(file, dialect=dialect))
    if ext == ".json":
        with input_path.open("r", encoding="utf-8") as file:
            data = json.load(file)
        if isinstance(data, list):
            return data
        if isinstance(data, dict):
            for key in ("data", "items", "records", "icd10", "codes"):
                if isinstance(data.get(key), list):
                    return data[key]
        raise ValueError("Format JSON tidak dikenali; harapkan list of objects.")
    raise ValueError(f"Ekstensi file tidak didukung: {ext}")


def seed_default_shortcuts(conn: sqlite3.Connection) -> None:
    defaults = [
        ("ht", "I10", "Klaster 4 / Prolanis", "Hipertensi esensial"),
        ("dm2", "E11.9", "Klaster 4 / Prolanis", "DM tipe 2 tanpa komplikasi"),
        ("ispa", "J06.9", "Umum", "Infeksi saluran napas atas akut"),
        ("gastritis", "K29.7", "Umum", "Gastritis unspecified"),
        ("diare", "A09", "Umum / Klaster 4", "Gastroenteritis & kolitis"),
    ]
    conn.executemany(
        "INSERT INTO pkm_shortcuts (alias, code, unit, note) VALUES (?, ?, ?, ?)",
        defaults,
    )


def build_db(input_path: Path, output_path: Path, with_seeds: bool = True) -> None:
    rows = load_rows(input_path)
    output_path.parent.mkdir(parents=True, exist_ok=True)
    if output_path.exists():
        output_path.unlink()

    conn = sqlite3.connect(output_path)
    try:
        conn.executescript(SCHEMA_SQL)

        inserted = 0
        skipped = 0
        for row in rows:
            raw_code = pick_field(
                row, ["code", "kode", "icd_code", "icd10", "icd_10"]
            )
            desc_en = pick_field(
                row, ["desc_en", "description", "name_en", "en", "title"]
            )
            desc_id = pick_field(
                row, ["desc_id", "nama_id", "indonesia", "id", "deskripsi"]
            )
            notes = pick_field(row, ["notes", "note", "includes", "excludes", "catatan"])
            raw_bill = pick_field(
                row, ["is_billable", "billable", "valid", "selectable"]
            )

            code, code_nodot, parent, chapter = normalize_code(raw_code)
            if not code_nodot or (not desc_en and not desc_id):
                skipped += 1
                continue

            is_billable = parse_billable(raw_bill, code_nodot)
            conn.execute(
                """
                INSERT OR REPLACE INTO icd10_master
                    (code, code_nodot, parent_code, chapter, desc_en, desc_id,
                     is_billable, notes)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """,
                (
                    code,
                    code_nodot,
                    parent,
                    chapter,
                    desc_en or desc_id,
                    desc_id,
                    is_billable,
                    notes,
                ),
            )
            inserted += 1

        conn.execute(
            """
            INSERT INTO icd10_fts(rowid, code, code_nodot, desc_en, desc_id, notes)
            SELECT id, code, code_nodot, desc_en, desc_id, notes FROM icd10_master;
            """
        )

        if with_seeds:
            seed_default_shortcuts(conn)

        conn.commit()
        conn.execute("VACUUM;")
        conn.commit()
        print(f"Selesai: {inserted} kode masuk, {skipped} baris dilewati -> {output_path}")
    finally:
        conn.close()


if __name__ == "__main__":
    parser = argparse.ArgumentParser(
        description="Konversi ICD-10 CSV/JSON ke SQLite FTS5 untuk Android."
    )
    parser.add_argument("input", type=Path, help="Path file icd10.csv atau icd10.json")
    parser.add_argument(
        "-o",
        "--output",
        type=Path,
        default=Path("out/icd10.db"),
        help="Path output .db",
    )
    parser.add_argument(
        "--no-seeds",
        action="store_true",
        help="Jangan isi contoh alias PKM awal",
    )
    args = parser.parse_args()
    build_db(args.input, args.output, with_seeds=not args.no_seeds)
