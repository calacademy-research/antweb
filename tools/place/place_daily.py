#!/usr/bin/env python3
"""The daily place step: every morning, what the coordinates of AntWeb's specimens say their country and state should
be, kept in the table place_update (Places from coordinates, step 1; decided by Brian Fisher 2026-11-16 18:43,
Claude Doc "Places from coordinates: proposal": Decision 1 = A, Decision 2 = report first).

Why: a curator's re-upload writes the file's place again (Madagascar 2026-11-16: 902 specimens moved from the old
provinces to the regions of their coordinates; the next upload of the same files would put the provinces back). From
the apply mode on, this step puts the coordinates' value back the next morning. Until then (one week) it only reports.

  python3 place_daily.py                      report mode: run place_corrections.py for every group, keep its
                                              proposals in place_update (run_date today, mode report)
  python3 place_daily.py --mode apply         as report mode, then writes the proposals that are safe to write (step 2,
                                              2026-11-19; see "Apply mode" below); switched on by the cron line
  python3 place_daily.py --rollback DATE      puts back the states the apply run of DATE (YYYY-MM-DD) wrote
  python3 place_daily.py --dry-run            run and summarise, write nothing to the database

What it does, in report mode:
  1. Takes a lock (/run/antweb-place-daily.lock): two runs never overlap; a second one stops at once.
  2. Runs place_corrections.py (next to it; read-only, every statement a single select) for every upload group,
     into /root/antweb-place-fix/daily/<date> (the last 14 folders are kept).
  3. Loads its corrections.csv into place_update: one row per specimen and field. Today's rows of an earlier run the
     same day are replaced (a rerun is safe). Runs older than 60 days are deleted. These are the only writes, and only
     to place_update.
  4. Prints one summary line (and logs it with logger -t place-daily): proposals by field, by upload group (top 5),
     how long it took. A failed run logs "place-daily FAILED: <why>" there too and exits 1 (run()).
In report mode it never writes to specimen. Rollback: none needed (report rows only); to stop it, remove
/etc/cron.d/antweb-place-daily.

Apply mode (step 2, built 2026-11-19, switched on by Brian after the week of reports): after the report rows are
loaded, the proposals that are safe are written to specimen.adm1 (Decision 1 = A: the state the coordinates give goes
into adm1, which every page reads; the state the curator uploaded is kept in adm1_verbatim). A proposal is written
only when all of these hold (eligible(), unit-tested), otherwise it stays a report row and the summary counts why:
  - it is a state (adm1), never a country: a point that disagrees with its country is more likely wrong than the
    country, so country proposals are for a person (R5 of the place rules);
  - no other state lies within the stated error of the point (the flag column); but an empty state is written
    even so when the border is within 1 km or within a stated error under 50 km (2026-11-25, near_border_only()):
    the best estimate is worth more than a blank, and the row keeps its flag;
  - the country is not in place_daily_skip.txt (countries whose boundary shapes are at another level than AntWeb's
    states, 2026-11-19 state_sets.py: the United Kingdom, Slovenia, Uganda, ...);
  - the proposed name is a valid state of that country now;
  - the specimen still has the country and the state the report read (nothing changed since);
  - the stored state is empty or not a valid state of the country (an old unit: Kenya's Rift Valley). A stored state
    that is valid is never overwritten: it came from the label, so the coordinates are in doubt (Brian Fisher,
    2026-11-22) and the row stays in the report for the coordinates to be corrected.
  - the point lies inside AntWeb's own box of the proposed state, widened by 0.2 degree as the upload report does
    (2026-11-25, after the first run wrote 81 specimens wrongly: a boundary file can be older than a change of
    borders, or name a shape wrongly, and AntWeb's box is the one check that does not come from that file). A state
    with no box is not guarded.
At most MAX_APPLY changes a run (more: nothing is applied, the run logs it, someone looks; --max-apply N raises it
for one run by hand, for the first run after the report week). Once a day: a second apply
run the same day applies nothing. Before writing, the specimens' adm1 and adm1_verbatim go to the backup table
place_apply_bak_<date>; the written rows are recorded in place_update (mode apply, applied 1). Since 2026-11-30 a
specimen with no bioregion whose new state has exactly one gets that bioregion too, as an upload would set it
(bioregion_statements; recorded in place_update, field bioregion, the old value in stored_value; rolled back with the
states).
Rollback of one day: python3 place_daily.py --rollback <date> (from the backup table). To stop applying: the cron line
back to report mode (the --mode apply removed).

The database login is read from <project>/etc/db.properties and goes to docker through the environment (as in
coordinate_country.py). Tests: tests/unit/test_place_daily.py.
"""
import argparse
import collections
import contextlib
import csv
import datetime
import fcntl
import os
import re
import shutil
import subprocess
import sys
import time

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import coordinate_country as cc  # noqa: E402

LOCK = "/run/antweb-place-daily.lock"
OUT_ROOT = "/root/antweb-place-fix/daily"
KEEP_FOLDERS = 14
KEEP_DAYS = 60
BATCH = 500
MAX_APPLY = 5000
SKIP_FILE = os.path.join(HERE, "place_daily_skip.txt")
COLUMNS = ("run_date", "mode", "code", "upload_group", "field", "stored_value", "proposed", "basis", "flag", "note")
WIDTH = {"code": 128, "upload_group": 100, "field": 16, "stored_value": 128, "proposed": 128, "basis": 255, "flag": 255, "note": 255}


def quote(value):
    """A value as a MySQL string literal (utf8mb4; backslashes and quotes escaped), or NULL for None."""
    if value is None:
        return "NULL"
    return "'" + str(value).replace("\\", "\\\\").replace("'", "''").replace("\0", "") + "'"


def number(text):
    """A coordinate as a float, or None."""
    try:
        return float(text)
    except (TypeError, ValueError):
        return None


BOX_GRACE = 0.2   # degrees, as LocalityOverview.isWithinBounds (the upload report's and the daily box check's rule)


def box_of(text):
    """(left, bottom, right, top) of a stored bounding box "left, bottom, right, top", or None for no box (empty,
    "null", not exactly four numbers, or all zero: LocalityOverview reads those as no box)."""
    parts = re.findall(r"-?(?:\d+\.?\d*|\.\d+)", text or "")
    if len(parts) != 4:
        return None
    box = tuple(float(x) for x in parts)
    return None if not any(box) else box


def within_box(box, lat, lon, grace=BOX_GRACE):
    """LocalityOverview.isWithinBounds: inside the box widened by grace; a box whose left is east of its right crosses
    the 180 meridian."""
    left, bottom, right, top = box[0] - grace, box[1] - grace, box[2] + grace, box[3] + grace
    if not bottom <= lat <= top:
        return False
    return left <= lon <= right if left <= right else (lon >= left or lon <= right)


def rows_of(corrections_csv, run_date, mode):
    """The rows for place_update from place_corrections.py's corrections.csv, cut to the columns' widths."""
    out = []
    with open(corrections_csv, encoding="utf-8", newline="") as f:
        for r in csv.DictReader(f):
            if not r.get("specimen_code") or not r.get("proposed_value"):
                continue
            row = {"run_date": run_date, "mode": mode, "code": r["specimen_code"], "upload_group": r.get("upload_group") or None,
                   "field": r.get("field") or "", "stored_value": r.get("current_value") or None, "proposed": r["proposed_value"],
                   "basis": r.get("basis") or None, "flag": r.get("other_state_flag") or None, "note": r.get("note") or None,
                   "country": r.get("country") or "",   # not a column of place_update: for the apply mode
                   "lat": number(r.get("latitude")), "lon": number(r.get("longitude"))}   # for the box guard of the apply mode
            if len(row["code"]) > WIDTH["code"]:   # a cut code would name another specimen: skipped, never cut
                continue
            for k, w in WIDTH.items():
                if row[k] is not None and len(row[k]) > w:
                    row[k] = row[k][:w]
            out.append(row)
    return out


def statements(rows, run_date, mode):
    """The SQL of one load: today's rows of the same mode replaced, then the rows in batches, then old runs removed;
    one transaction."""
    out = ["START TRANSACTION",
           "DELETE FROM place_update WHERE run_date = " + quote(run_date) + " AND mode = " + quote(mode)]
    for i in range(0, len(rows), BATCH):
        values = ",".join("(" + ",".join(quote(r[c]) for c in COLUMNS) + ")" for r in rows[i:i + BATCH])
        out.append("INSERT INTO place_update (" + ",".join(COLUMNS) + ") VALUES " + values)
    out.append("DELETE FROM place_update WHERE run_date < " + quote(run_date) + " - INTERVAL " + str(KEEP_DAYS) + " DAY")
    out.append("COMMIT")
    return out


def skipped_countries(path=None):
    """The countries the apply mode leaves out (SKIP_FILE): one per line; # starts a note. A file that cannot be read
    stops the apply (review of #384: without it the countries at another level would be written)."""
    try:
        with open(path or SKIP_FILE, encoding="utf-8") as f:
            return {l.split("#", 1)[0].strip() for l in f if l.split("#", 1)[0].strip()}
    except OSError as e:
        raise SystemExit("apply refused: the skip file " + (path or SKIP_FILE) + " cannot be read (" + e.__class__.__name__ + ")")


NEAR_BORDER_KM = 50   # a stated error of this many km or more says too little about the state to write it
ALLOWED_KM = 1        # the tolerance of place_corrections.py: "within the allowed 1 km of <state>"


def border_doubt(flag):
    """What a flag says of a point that lies inside the proposed state (the two forms place_corrections.border_flag
    writes): "near" for "within the allowed N km of <state>" with N up to ALLOWED_KM and for "within the stated error
    (N km) of <state>" with N under NEAR_BORDER_KM; "far" for a larger distance; "unread" for any other text."""
    found = re.match(r"within the (allowed|stated error) \(?([0-9][0-9.,]*) km\)? of .", flag or "")
    if not found:
        return "unread"
    try:
        km = float(found.group(2).replace(",", ""))
    except ValueError:
        return "unread"
    if found.group(1) == "allowed":
        return "near" if km <= ALLOWED_KM else "far"
    return "near" if km < NEAR_BORDER_KM else "far"


def near_border_only(flag):
    return border_doubt(flag) == "near"


# place_corrections.NOT_KNOWN, the note of a proposal whose stored state is no unit AntWeb knows (2026-11-25, rule 2);
# the test checks the two are the same text.
NOT_KNOWN = "the stored state is not a unit AntWeb knows: the state of the coordinates replaces it"


def like_empty(row):
    """True for a proposal whose stored state is empty, or is a text that is no unit AntWeb knows (its note says so):
    both follow the coordinates, near a border too (Brian Fisher, 2026-11-25)."""
    return not (row.get("stored_value") or "") or NOT_KNOWN in (row.get("note") or "")


LEFT_OUT = {
    "country": "a country proposal (for a person)",
    "flag": ("another state within the stated error (a state AntWeb knows is filled, the stated error is " + str(NEAR_BORDER_KM)
             + " km or more, or the allowed distance is over " + str(ALLOWED_KM) + " km)"),
    "flagunread": "a flag the daily step cannot read (its wording changed?): for a person",
    "skip": "country left out (its shapes are at another level)",
    "invalid": "the proposed state is not a valid state of the country",
    "gone": "the specimen is gone",
    "moved": "the specimen's country is not the proposal's",
    "changed": "the specimen's state changed since the report",
    "valid": "the stored state is a valid state: the coordinates are in doubt, not the state",
    "box": "the point is outside AntWeb's own box of the proposed state: the boundary file or the box is wrong",
    "nopoint": "the report row has no coordinates to ask the state's box with",
}


def eligible(rows, valid_states, current, skip, boxes=None):
    """The report rows the apply mode writes, and why the others are left out (Counter of LEFT_OUT keys).
    valid_states: {(country, state)} of the valid states now; current: {code: (country, adm1)} as stored now
    ("" for none); skip: countries left out; boxes: {(country, state): (left, bottom, right, top)} of the states that
    have a box in AntWeb (the fixed one where set)."""
    boxes = boxes or {}
    out, why = [], collections.Counter()
    for r in rows:
        stored_now = current.get(r["code"])
        if r["field"] != "adm1":
            why["country"] += 1
        elif r.get("flag") and not like_empty(r):
            why["flag"] += 1   # a state AntWeb knows is filled: a border near the point never moves it
        elif r.get("flag") and border_doubt(r["flag"]) == "unread":
            why["flagunread"] += 1
        elif r.get("flag") and not near_border_only(r["flag"]):
            # Brian Fisher, 2026-11-25: an empty state gets the state its point lies in even when a border is within
            # 1 km or within a stated error under 50 km (1,050 specimens of 198 field sites on a ridge or river that
            # is the border, most of them naming the proposed state in the locality): the best estimate is worth more
            # than a blank, and the row keeps its flag in place_update for the curator. So does a stored text that
            # is no unit AntWeb knows (like_empty).
            why["flag"] += 1
        elif r["country"] in skip:
            why["skip"] += 1
        elif (r["country"], r["proposed"]) not in valid_states:
            why["invalid"] += 1
        elif stored_now is None:
            why["gone"] += 1
        elif stored_now[0] != r["country"]:
            why["moved"] += 1
        elif stored_now[1] != (r["stored_value"] or ""):
            why["changed"] += 1
        elif stored_now[1] and (r["country"], stored_now[1]) in valid_states:
            # Brian Fisher, 2026-11-22 (North Grimston: label North Yorkshire, point in the sea off Northumberland):
            # a state that is valid as written came from the label; when the point lies elsewhere the coordinates
            # are wrong and get corrected at the source. Only an empty state or an old unit follows the point.
            why["valid"] += 1
        elif (r["country"], r["proposed"]) in boxes and (r.get("lat") is None or r.get("lon") is None):
            why["nopoint"] += 1   # a proposal from coordinates always has them: without, the box cannot be asked
        elif (r["country"], r["proposed"]) in boxes and not within_box(boxes[(r["country"], r["proposed"])], r["lat"], r["lon"]):
            # 2026-11-25: the first apply run wrote Tarawa as Phoenix Islands (a mislabeled shape of the boundary file)
            # and West Caprivi as Zambezi (a file older than 2013); AntWeb's boxes were right in both, and the daily box
            # check said so a day late. A state with no box is not guarded.
            why["box"] += 1
        else:
            out.append(r)
    return out, why


def backup_table(run_date):
    return "place_apply_bak_" + run_date.replace("-", "")


def apply_statements(rows, run_date):
    """The SQL of one apply run: the backup table made first (CREATE TABLE commits, so it stands before the
    transaction: review of #384), then one transaction: the specimens' adm1 and adm1_verbatim to the backup table,
    each state written (only if the specimen still has the state the report read), and the rows recorded in
    place_update. A failure inside the transaction writes nothing; the backup table then stays, empty or partly
    filled, and the next run the same day stops at its CREATE TABLE."""
    bak = backup_table(run_date)
    codes = [r["code"] for r in rows]
    out = ["SET SESSION innodb_lock_wait_timeout = 600",
           "CREATE TABLE " + bak + " (code varchar(128) NOT NULL PRIMARY KEY, adm1 varchar(128) NULL, adm1_verbatim varchar(128) NULL)"
           " ENGINE=InnoDB DEFAULT CHARSET=utf8mb4",
           "START TRANSACTION"]
    for i in range(0, len(codes), BATCH):
        out.append("INSERT INTO " + bak + " (code, adm1, adm1_verbatim) SELECT code, adm1, adm1_verbatim FROM specimen WHERE code IN ("
                   + ",".join(quote(c) for c in codes[i:i + BATCH]) + ")")
    for r in rows:
        # adm1_verbatim keeps the text the state replaces when there is one (a curator's old unit or a text AntWeb does
        # not know: review of #419), and what it held otherwise; the day's backup table keeps both.
        out.append("UPDATE specimen SET adm1_verbatim = COALESCE(NULLIF(adm1, ''), adm1_verbatim), adm1 = " + quote(r["proposed"])
                   + " WHERE code = " + quote(r["code"]) + " AND BINARY IFNULL(adm1, '') = BINARY " + quote(r["stored_value"] or ""))
    applied = [dict(r, mode="apply") for r in rows]
    for i in range(0, len(applied), BATCH):
        values = ",".join("(" + ",".join(quote(r[c]) for c in COLUMNS) + ",1)" for r in applied[i:i + BATCH])
        out.append("INSERT INTO place_update (" + ",".join(COLUMNS) + ",applied) VALUES " + values)
    out.extend(bioregion_statements(run_date, codes))
    out.append("COMMIT")
    return out


def blank_sql(column):
    """SQL true when column holds no bioregion: blank, "none" or "null" (Geolocale.noBioregion, no_bioregion)."""
    return "COALESCE(NULLIF(NULLIF(TRIM(" + column + "), 'none'), 'null'), '') = ''"


def bioregion_statements(run_date, codes):
    """The bioregion that follows from a state just written (Brian Fisher, 2026-11-30): a specimen with no bioregion
    whose new state is a valid state with exactly one bioregion (a bioregion and no second one) gets that bioregion,
    as an upload of the same record would (SpecimenUploadParse: GeolocaleMgr.getGeolocaleBioregion). Each one is first
    recorded in place_update (field bioregion, stored_value the old value, applied 1), then written from those rows, in
    the apply run's transaction. A state with two bioregions, or a specimen that has a bioregion, is left alone.
    Rollback: rollback_statements puts these back with the states."""
    if not codes:
        return []
    out = []
    for i in range(0, len(codes), BATCH):
        out.append("INSERT INTO place_update (" + ",".join(COLUMNS) + ",applied)"
                   " SELECT " + quote(run_date) + ", 'apply', s.code, LEFT(g.name, 100), 'bioregion', s.bioregion, TRIM(a.bioregion),"
                   " 'state', NULL, 'the bioregion of the state written', 1"
                   " FROM specimen s JOIN geolocale a ON a.georank = 'adm1' AND a.is_valid = 1 AND a.parent = s.country AND a.name = s.adm1"
                   # only where the specimen now has the state this run wrote (an upload between the read and the write
                   # leaves the state alone, and its bioregion too: review of #426)
                   " JOIN place_update pa ON pa.code = s.code AND pa.run_date = " + quote(run_date) + " AND pa.mode = 'apply'"
                   " AND pa.field = 'adm1' AND pa.applied = 1 AND BINARY s.adm1 = BINARY pa.proposed"
                   " LEFT JOIN ant_group g ON g.id = s.access_group"
                   " WHERE s.code IN (" + ",".join(quote(c) for c in codes[i:i + BATCH]) + ")"
                   " AND " + blank_sql("s.bioregion") + " AND " + blank_sql("a.alt_bioregion") + " AND NOT " + blank_sql("a.bioregion"))
    out.append("UPDATE specimen s JOIN place_update p ON p.code = s.code AND p.run_date = " + quote(run_date)
               + " AND p.mode = 'apply' AND p.applied = 1 AND p.field = 'bioregion' SET s.bioregion = p.proposed WHERE " + blank_sql("s.bioregion"))
    return out


def prune_backups(run_date, keep=KEEP_DAYS, reach=30):
    """DROP TABLE IF EXISTS for the backup tables of the apply runs between keep and keep + reach days before
    run_date (2026-11-29: one table a day was left for ever). Kept as long as place_update keeps the rows a rollback
    reads (KEEP_DAYS); reach covers days the step did not run, so a table is dropped at most reach days late."""
    day = datetime.date.fromisoformat(run_date)
    # place_update keeps the rows of run_date - keep days too (its DELETE is "< run_date - keep"): start one day later
    return ["DROP TABLE IF EXISTS " + backup_table((day - datetime.timedelta(days=d)).isoformat()) for d in range(keep + 1, keep + reach + 2)]


def applied_rows(run_date):
    """The rows of the apply run of run_date still applied (the WHERE of a select on place_update)."""
    return "run_date = " + quote(run_date) + " AND mode = 'apply' AND applied = 1 AND field = 'adm1'"


def put_back_join(run_date):
    """The specimens a rollback puts back: those the run wrote that still have the state it wrote. The rollback's UPDATE
    and the count before it share this text, so the two cannot drift apart (review of #389)."""
    return ("specimen s JOIN " + backup_table(run_date) + " b ON b.code = s.code JOIN place_update p ON p.code = s.code AND p.run_date = "
            + quote(run_date) + " AND p.mode = 'apply' AND p.applied = 1 AND p.field = 'adm1'", "BINARY s.adm1 = BINARY p.proposed")


def rollback_statements(run_date):
    """Puts back adm1 and adm1_verbatim of the specimens the apply run of run_date wrote (from its backup table), only
    where the specimen still has the state that run wrote: a later upload or edit is kept (review of #384). The rows
    still applied are counted, and locked, before the UPDATE and counted again after it in the same transaction: the
    difference is what the rollback put back, the rest was kept (review of #389: the counts before were a prediction)."""
    join, where = put_back_join(run_date)
    count = "SELECT '%s', COUNT(*) FROM place_update WHERE " + applied_rows(run_date) + " FOR UPDATE"
    # one statement: a specimen put back and its place_update row marked not applied together; a kept row stays applied
    return ["SET SESSION innodb_lock_wait_timeout = 600", "START TRANSACTION", count % "before",
            "UPDATE " + join + " SET s.adm1 = b.adm1, s.adm1_verbatim = b.adm1_verbatim, p.applied = 0 WHERE " + where,
            count % "after",
            # the bioregions the run filled (bioregion_statements), only for the specimens whose state this rollback has
            # put back (a specimen kept because it changed since keeps its bioregion too: review of #426), and where
            # the specimen still has the bioregion the run wrote; after the counts, which are of the states
            "UPDATE specimen s JOIN place_update p ON p.code = s.code AND p.run_date = " + quote(run_date)
            + " AND p.mode = 'apply' AND p.applied = 1 AND p.field = 'bioregion'"
            " JOIN place_update pa ON pa.code = s.code AND pa.run_date = p.run_date AND pa.mode = 'apply' AND pa.field = 'adm1'"
            " AND pa.applied = 0"
            " SET s.bioregion = p.stored_value, p.applied = 0 WHERE BINARY s.bioregion = BINARY p.proposed",
            "SELECT 'bioregions', ROW_COUNT()",
            "COMMIT"]


def rollback_counts(run_date):
    """SQL for (rows of the run still applied, specimens a rollback would put back) before a rollback."""
    join, where = put_back_join(run_date)
    return ("SELECT COUNT(*) FROM place_update WHERE " + applied_rows(run_date), "SELECT COUNT(*) FROM " + join + " WHERE " + where)


def backup_exists(run_date):
    return ("SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = DATABASE() AND table_name = "
            + quote(backup_table(run_date)))


def read_state(project, container, codes):
    """(valid states, current values, applied today) from the database: {(country, state)}, {code: (country, adm1)}."""
    valid = {(cc.unhex(r[1]), cc.unhex(r[0])) for r in cc.run_sql(
        project, "select hex(name), hex(parent) from geolocale where georank = 'adm1' and is_valid = 1 and parent is not null", container)}
    current = {}
    codes = sorted(set(codes))
    for i in range(0, len(codes), BATCH):
        for r in cc.run_sql(project, "select hex(code), hex(ifnull(country, '')), hex(ifnull(adm1, '')) from specimen where code in ("
                            + ",".join(quote(c) for c in codes[i:i + BATCH]) + ")", container):
            current[cc.unhex(r[0])] = (cc.unhex(r[1]), cc.unhex(r[2]))
    return valid, current


def read_boxes(project, container):
    """{(country, state): (left, bottom, right, top)} of the valid states that have a box: the fixed box where one is
    set, else the box (LocalityOverview.useBoundingBox)."""
    out = {}
    for r in cc.run_sql(project, "select hex(parent), hex(name), hex(ifnull(bounding_box_fixed, '')), hex(ifnull(bounding_box, ''))"
                        " from geolocale where georank = 'adm1' and is_valid = 1 and parent is not null", container):
        # a fixed box that is no box (cleared to 0, 0, 0, 0) must not hide the box (review of 424d090)
        box = box_of(cc.unhex(r[2])) or box_of(cc.unhex(r[3]))
        if box is not None:
            out[(cc.unhex(r[0]), cc.unhex(r[1]))] = box
    return out


def applied_today(project, container, run_date):
    # the states written today (the bioregion rows that go with them are not counted: review of #426)
    rows = cc.run_sql(project, "select count(*) from place_update where run_date = " + quote(run_date) + " and mode = 'apply'"
                      " and field = 'adm1'", container)
    return int(rows[0][0]) if rows else 0


def write_sql(project, container, sql_statements, database="ant"):
    """Runs the statements in one mysql session (the login from db.properties, through the environment). Returns the
    rows the statements selected (tab separated, no header)."""
    user, password = cc.db_login(project)
    cmd = ["docker", "exec", "-i", "-e", "MYSQL_PWD", container, "mysql", "-u", user, database, "--default-character-set=utf8mb4", "--batch", "-N"]
    text = ";\n".join(sql_statements) + ";\n"
    p = subprocess.run(cmd, input=text.encode("utf-8"), stdout=subprocess.PIPE, stderr=subprocess.PIPE, env=dict(os.environ, MYSQL_PWD=password))
    if p.returncode != 0:
        raise RuntimeError("mysql failed: " + p.stderr.decode("utf-8", "replace").strip()[:500])
    return [line.split("\t") for line in p.stdout.decode("utf-8", "replace").splitlines() if line]


def rollback_bioregions(rows):
    """The bioregions a rollback put back (its "bioregions" line), 0 when it has none."""
    return next((int(r[1]) for r in rows or [] if len(r) == 2 and r[0] == "bioregions"), 0)


def rollback_result(rows):
    """(put back, kept) from what rollback_statements selected: the rows still applied before and after the UPDATE."""
    got = {r[0]: int(r[1]) for r in rows or [] if len(r) == 2 and r[0] in ("before", "after")}
    if set(got) != {"before", "after"}:
        return None
    return got["before"] - got["after"], got["after"]


def summary(rows, seconds, mode):
    by_field = collections.Counter(r["field"] for r in rows)
    by_group = collections.Counter(r["upload_group"] or "(no group)" for r in rows)
    top = ", ".join(g + " " + cc.n(c) for g, c in by_group.most_common(5))
    return ("place-daily " + mode + ": " + cc.n(len(rows)) + " proposals (adm1 " + cc.n(by_field.get("adm1", 0)) + ", country " + cc.n(by_field.get("country", 0)) +
            ") in " + cc.n(len(by_group)) + " groups" + (" (" + top + ")" if top else "") + "; " + str(int(seconds)) + " s")


def prune(root, keep):
    folders = sorted(d for d in os.listdir(root) if os.path.isdir(os.path.join(root, d)))
    for d in folders[:-keep] if keep else folders:
        shutil.rmtree(os.path.join(root, d), ignore_errors=True)


@contextlib.contextmanager
def locked(path):
    with open(path, "w") as f:
        try:
            fcntl.flock(f, fcntl.LOCK_EX | fcntl.LOCK_NB)
        except BlockingIOError:
            raise SystemExit("place-daily: another run holds " + path + "; nothing done")
        yield


def log(line):
    print(line)
    if shutil.which("logger"):
        subprocess.run(["logger", "-t", "place-daily", line], check=False)


def main(argv=None, corrections=None, reader=None, counter=None):
    """reader (the tests): a function (project, container, codes) -> (valid states, current values, applied today).
    counter (the tests): a function (SQL) -> the count it selects, for the rollback's counts."""
    a = argparse.ArgumentParser(description="The daily place step: proposals from coordinates into place_update; in apply mode the safe ones written.")
    a.add_argument("--mode", choices=["report", "apply"], default="report")
    a.add_argument("--rollback", metavar="DATE", default=None, help="put back what the apply run of DATE (YYYY-MM-DD) wrote")
    a.add_argument("--dry-run", action="store_true", help="run and summarise; write nothing to the database")
    a.add_argument("--max-apply", type=int, default=MAX_APPLY, metavar="N",
                   help="the most changes this run may write (default %d); for a first run by hand" % MAX_APPLY)
    a.add_argument("--project", default=None, help="AntWeb project folder (default /root/antweb or /root/antweb-next)")
    a.add_argument("--container", default="antweb_mysql_1")
    a.add_argument("--out-root", default=OUT_ROOT)
    a.add_argument("--lock", default=LOCK)
    args = a.parse_args(argv)
    project = args.project or cc.default_project()
    if args.rollback:
        if not re.fullmatch(r"\d{4}-\d{2}-\d{2}", args.rollback):   # YYYY-MM-DD only (fromisoformat takes 20261123 and week forms too)
            raise ValueError("--rollback takes a date YYYY-MM-DD: " + args.rollback)
        datetime.date.fromisoformat(args.rollback)   # and a real date
        count = counter or (lambda q: int(cc.run_sql(project, q, args.container)[0][0]))
        applied_q, back_q = rollback_counts(args.rollback)
        applied = count(applied_q)
        if not applied:   # review of #388: say so instead of a rollback that puts nothing back
            raise SystemExit("rollback " + args.rollback + ": no applied rows of that day in place_update (no apply run that day, rolled back "
                             "already, or older than " + str(KEEP_DAYS) + " days); nothing put back")
        if not count(backup_exists(args.rollback)):   # review of #389: a dropped backup table, said plainly
            raise SystemExit("rollback " + args.rollback + ": the backup table " + backup_table(args.rollback) + " is missing; cannot roll back")
        back = count(back_q)
        kept = applied - back
        if not back:   # every row left was kept (changed since), or the day was rolled back already
            raise SystemExit("rollback " + args.rollback + ": nothing to put back (" + cc.n(kept) + " applied specimens not put back: changed since or deleted)")
        if args.dry_run:
            log("place-daily rollback " + args.rollback + " (dry run): would put back " + cc.n(back) + " specimens; " + cc.n(kept)
                + " not put back (changed since or deleted)")
            return 0
        selected = write_sql(project, args.container, rollback_statements(args.rollback))
        result = rollback_result(selected)
        if result is None:   # committed, but the counts did not come back: said as a warning, not as a failure (review of #394)
            log("place-daily rollback " + args.rollback + ": committed; its counts were not read. Count with: select count(*) from place_update"
                " where " + applied_rows(args.rollback))
            return 0
        back, kept = result
        if not back:   # an upload loaded the rest between the count and the UPDATE (review of #394)
            raise SystemExit("rollback " + args.rollback + ": nothing put back (" + cc.n(kept) + " applied specimens not put back: changed since or deleted)")
        log("place-daily rollback " + args.rollback + ": " + cc.n(back) + " specimens put back from " + backup_table(args.rollback) + "; "
            + cc.n(kept) + " not put back (changed since, by an upload or edit, or deleted); "
            + cc.n(rollback_bioregions(selected)) + " bioregions put back")
        return 0
    run_date = datetime.date.today().isoformat()
    started = time.time()
    with locked(args.lock):
        os.makedirs(args.out_root, exist_ok=True)
        folder = os.path.join(args.out_root, run_date)
        if corrections is None:   # the tests hand in a corrections.csv instead of running place_corrections.py
            import place_corrections
            shutil.rmtree(folder, ignore_errors=True)
            if place_corrections.main(["--out", folder, "--project", project, "--container", args.container]) not in (0, None):
                sys.exit("place-daily: place_corrections.py failed; nothing written")
            corrections = os.path.join(folder, "corrections.csv")
        rows = rows_of(corrections, run_date, "report")
        if not args.dry_run:
            write_sql(project, args.container, statements(rows, run_date, "report"))
        prune(args.out_root, KEEP_FOLDERS)
        line = summary(rows, time.time() - started, args.mode)
        if args.mode == "apply":
            if reader is None:
                valid, current = read_state(project, args.container, [r["code"] for r in rows])
                done = applied_today(project, args.container, run_date)
                boxes = read_boxes(project, args.container)
            else:   # the tests' reader: (valid, current, done) or (valid, current, done, boxes)
                valid, current, done, *rest = reader(project, args.container, [r["code"] for r in rows])
                boxes = rest[0] if rest else {}
            todo, why = eligible(rows, valid, current, skipped_countries(), boxes)
            left = ", ".join(LEFT_OUT[k] + " " + cc.n(v) for k, v in why.most_common())
            if done:
                line += "; apply: none, today's apply run already wrote " + cc.n(done)
            elif len(todo) > args.max_apply:   # one journal line: run() logs it as FAILED
                raise SystemExit(line + "; apply REFUSED: " + cc.n(len(todo)) + " changes, over the limit of " + cc.n(args.max_apply) + "; nothing applied")
            elif todo and not args.dry_run:
                write_sql(project, args.container, apply_statements(todo, run_date))
                line += "; applied " + cc.n(len(todo)) + " states (backup " + backup_table(run_date) + ")"
            else:
                line += "; would apply " + cc.n(len(todo)) + " states"
            if left:
                line += "; left out: " + left
            if not args.dry_run:
                try:   # housekeeping after the apply has committed: never turns the day's line into FAILED (review of #422)
                    write_sql(project, args.container, prune_backups(run_date))
                except (RuntimeError, OSError, subprocess.SubprocessError) as e:
                    line += "; old backup tables NOT dropped (" + str(e)[:120] + ")"
        log(line + (" (dry run, nothing written)" if args.dry_run else ""))
    return 0


def run(argv=None):
    """main, with every failure logged too (cron sends the output nowhere): the journal shows a line for every run."""
    try:
        return main(argv)
    except SystemExit as e:
        if e.code not in (0, None):
            log("place-daily FAILED: " + str(e.code))
            return 1
        return 0
    except Exception as e:   # noqa: BLE001 - any failure must reach the journal
        log("place-daily FAILED: " + type(e).__name__ + ": " + str(e)[:500])
        return 1


if __name__ == "__main__":
    sys.exit(run())
