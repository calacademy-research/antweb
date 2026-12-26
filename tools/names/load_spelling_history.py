#!/usr/bin/env python3
"""The spelling history of the archived AntCat files, as SQL (Brian Fisher, 24 Dec 2026; D-613).

  python3 tools/names/load_spelling_history.py history.tsv [decisions.tsv] > load.sql
  python3 tools/names/load_spelling_history.py --approved names.tsv codes.tsv > load.sql

history.tsv is the list the historical dry run wrote from AntWeb's archived AntCat files (columns antcat_id,
old_spelling, new_spelling, first_seen, kind, old_status, new_status). decisions.tsv, optional, holds what a person
decided for a change that is held (columns antcat_id, old_spelling, decision yes or no, decided_by, decided_on, note):
such a row must be in the history, or nothing is printed.

--approved takes the list the AntCat names chat makes and Brian approves: names.tsv (name_on_antweb,
original_antcat_id, destination_antcat_id, destination_name_today, category, status, scope, reason_and_evidence) and
codes.tsv (specimen_code, name_on_antweb, destination_antcat_id, status). A row whose scope allows future uploads or
is a permanent ID mapping becomes a rule for the name (decision yes); a row for "Existing specimens only" becomes one
decision per listed specimen code and never a rule. Rows on HOLD are left out.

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


def note(name, code):
    """What is kept with a specimen's decision. The columns after evidence came with the list's second version (24 Dec
    2026, 15:50): the original determination and its determiner, the basis, how strong it is, and whether anyone looked
    at the specimen again. No determination is made here and none is attributed to a person."""
    if not (code.get("original_determination") or "").strip():
        return name["category"] + ": " + name["reason_and_evidence"]
    parts = [name["category"], "original determination " + code["original_determination"].strip()
             + " (determiner: " + ((code.get("original_determiner") or "").strip() or "none recorded") + ")",
             (code.get("basis") or "").strip()]
    if (code.get("evidence_strength") or "").strip():
        parts.append("evidence " + code["evidence_strength"].strip())
    parts.append("specimen reexamined: " + ((code.get("specimen_reexamined") or "").strip().lower() or "not said"))
    return "; ".join(x for x in parts if x)


def approved(names, codes, by="Brian Fisher", on="2026-12-24"):
    """(rows for antcat_spelling_history, rows for specimen_name_decision) of an approved list."""
    low = lambda v: " ".join(v.lower().split())
    rules, only = [], {}
    for n in names:
        if n["status"].startswith("HOLD"):
            continue
        if n["status"] != "approved" or not n["destination_antcat_id"].isdigit():
            raise SystemExit(f"neither approved nor on hold: {n}")
        old, new, scope = low(n["name_on_antweb"]), low(n["destination_name_today"].split(",")[0]), n["scope"]
        if scope.startswith("Existing specimens only"):
            only[(old, n["destination_antcat_id"])] = n
        elif scope.startswith("May be reused for future uploads") or scope.startswith("Permanent ID mapping"):
            if any(w in n["category"] for w in ("homonym", "divided", "concept")):
                raise SystemExit(f"a homonym or a historical concept (a species since divided) is never a rule: {n}")
            if any(r[0] == old for r in rules):
                raise SystemExit(f"two rules for one name: {old}")
            rules.append((old, "(" + ", ".join([n["destination_antcat_id"], q(old, 128), q(new, 128), "'other'", "NULL", "'valid'", q(on, 10),
                          "now()", "'yes'", q(by, 60), q(on, 10), q((n["category"] + ": " + n["reason_and_evidence"])[:300], 300)]) + ")"))
        else:
            raise SystemExit(f"scope not understood: {n}")
    decided, count = [], {}
    for c in codes:
        if c["status"].startswith("HOLD"):
            continue
        key = (low(c["name_on_antweb"]), c["destination_antcat_id"])
        if c["status"] != "approved" or key not in only:
            raise SystemExit(f"a specimen without an approved name row: {c}")
        count[key] = count.get(key, 0) + 1
        decided.append("(" + ", ".join([q(c["specimen_code"].lower(), 128), q(key[0], 128), key[1], q(by, 60), q(on, 10),
                       q(note(only[key], c)[:300], 300)]) + ")")
    for key, n in only.items():
        if count.get(key, 0) != int(n["specimens"]):
            raise SystemExit(f"{key}: {n['specimens']} specimens on the list, {count.get(key, 0)} codes")
    return [r[1] for r in rules], decided


DECISION_HEAD = "insert ignore into specimen_name_decision (code, old_name, antcat_id, decided_by, decided_on, note) values\n"


def sql(rows, decided=()):
    if not rows:
        raise SystemExit("no rows")
    head = ("insert ignore into antcat_spelling_history (antcat_id, old_name, new_name, kind, old_status, new_status,"
            " first_seen, recorded, decision, decided_by, decided_on, note) values\n")
    parts = [head + ",\n".join(rows[i:i + 200]) + ";" for i in range(0, len(rows), 200)]
    parts += [DECISION_HEAD + ",\n".join(decided[i:i + 200]) + ";" for i in range(0, len(decided), 200)]
    return "start transaction;\n" + "\n".join(parts) + "\ncommit;\n"


if __name__ == "__main__":
    if len(sys.argv) == 4 and sys.argv[1] == "--approved":
        sys.stdout.write(sql(*approved(read(sys.argv[2]), read(sys.argv[3]))))
        sys.exit(0)
    if len(sys.argv) not in (2, 3):
        raise SystemExit(__doc__)
    sys.stdout.write(sql(rows_of(read(sys.argv[1]), read(sys.argv[2]) if len(sys.argv) == 3 else [])))
