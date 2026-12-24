#!/usr/bin/env python3
"""The spelling history of the archived AntCat files, as SQL (Brian Fisher, 24 Dec 2026; D-613).

  python3 tools/names/load_spelling_history.py history.tsv [decisions.tsv] > load.sql

history.tsv is the list the historical dry run wrote from AntWeb's archived AntCat files (columns antcat_id,
old_spelling, new_spelling, first_seen, kind, old_status, new_status). decisions.tsv, optional, holds what a person
decided for a change that is held (columns antcat_id, old_spelling, decision yes or no, decided_by, decided_on, note):
such a row must be in the history, or nothing is printed.

It prints SQL and touches no database. The SQL only adds rows (insert ignore): a second run changes nothing. The two
tables are made by the application (SpellingHistoryDb) or by db/upgrade/9.6.0/2026-12-24-antcat-spelling-history.sql.
"""
import csv
import re
import sys

KINDS = (("respelling with a status change", "respelling_status"), ("respelling", "respelling"),
         ("combination change", "combination"), ("rank change", "rank"), ("other change", "other"))


def kind(text):
    for start, code in KINDS:
        if text.startswith(start):
            return code
    raise SystemExit(f"unknown kind of change: {text!r}")


def q(value, longest):
    value = (value or "").strip()
    if len(value) > longest:
        raise SystemExit(f"longer than {longest} characters: {value!r}")
    return "'" + value.replace("\\", "\\\\").replace("'", "''") + "'" if value else "NULL"


def read(path):
    with open(path, encoding="utf-8", newline="") as f:
        return list(csv.DictReader(f, delimiter="\t", quoting=csv.QUOTE_NONE))


def rows_of(history, decisions):
    decided = {}
    for d in decisions:
        if d["decision"] not in ("yes", "no"):
            raise SystemExit(f"a decision is yes or no: {d}")
        decided[(d["antcat_id"], d["old_spelling"])] = d
    out, used = [], set()
    for h in history:
        if not re.fullmatch(r"\d+", h["antcat_id"]) or not re.fullmatch(r"\d{4}-\d\d-\d\d", h["first_seen"]):
            raise SystemExit(f"not a history row: {h}")
        key = (h["antcat_id"], h["old_spelling"])
        d = decided.get(key, {})
        if d:
            used.add(key)
        out.append("(" + ", ".join([h["antcat_id"], q(h["old_spelling"], 128), q(h["new_spelling"], 128), q(kind(h["kind"]), 24),
                                    q(h["old_status"], 40), q(h["new_status"], 40), q(h["first_seen"], 10), "now()",
                                    q(d.get("decision"), 3), q(d.get("decided_by"), 60), q(d.get("decided_on"), 10),
                                    q(d.get("note"), 300)]) + ")")
    left = [k for k in decided if k not in used]
    if left:
        raise SystemExit(f"decided, but not in the history: {left}")
    return out


def sql(rows):
    if not rows:
        raise SystemExit("no rows")
    head = ("insert ignore into antcat_spelling_history (antcat_id, old_name, new_name, kind, old_status, new_status,"
            " first_seen, recorded, decision, decided_by, decided_on, note) values\n")
    parts = [head + ",\n".join(rows[i:i + 200]) + ";" for i in range(0, len(rows), 200)]
    return "start transaction;\n" + "\n".join(parts) + "\ncommit;\n"


if __name__ == "__main__":
    if len(sys.argv) not in (2, 3):
        raise SystemExit(__doc__)
    sys.stdout.write(sql(rows_of(read(sys.argv[1]), read(sys.argv[2]) if len(sys.argv) == 3 else [])))
