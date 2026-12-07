"""tools/place/rs_adm1_gadm_level1.sql: Serbia takes GADM level 1 as the adm1 (24 districts and Beograd; Brian Fisher,
2026-12-05/06 rule, 2026-12-07 place follow-ups). The SQL is run by hand; this test reads it and applies its
statements to production's 177 rows as read on 2026-12-07 (fixtures_rs_adm1_rows.json: name, valid, valid name).

Run: python3 tests/unit/test_rs_gadm_level1_sql.py
"""
import json
import os
import re

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.join(HERE, "..", "..")
SQL = open(os.path.join(ROOT, "tools", "place", "rs_adm1_gadm_level1.sql"), encoding="utf-8").read()
SIX = open(os.path.join(ROOT, "tools", "place", "six_adm1_gadm_level1.sql"), encoding="utf-8").read()
ROWS = json.load(open(os.path.join(HERE, "fixtures_rs_adm1_rows.json"), encoding="utf-8"))
CODE = "\n".join(line for line in SQL.splitlines() if not line.lstrip().startswith("--"))
STATEMENTS = [s.strip() for s in CODE.split(";\n") if s.strip()]
PAIR = re.compile(r"\('Serbia', '((?:[^']|'')*)', '((?:[^']|'')*)'\)")
ONE = re.compile(r"\('Serbia', '((?:[^']|'')*)'\)")
OLD = re.compile(r"^update geolocale set valid_name='([^']+)' where georank='adm1' and parent='Serbia' and is_valid=0 and "
                 r"ifnull\(source,''\)<>'adm2' and binary name = binary '([^']+)'$")


def statement(start):
    found = [s for s in STATEMENTS if s.startswith(start)]
    assert len(found) == 1, (start, len(found))
    return found[0]


def units():
    return PAIR.findall(statement("insert into gadm1_map"))


def adm1s():
    return ONE.findall(statement("insert into gadm1_adm1"))


def after():
    """{name: [valid, valid name, source]} once the file ran on production's rows."""
    rows = {name: [valid, to, None] for name, valid, to in ROWS}
    for a in adm1s():                       # 3
        rows[a] = [True, None, rows[a][2] if a in rows else "gadm1_20261207"]
    for unit, adm1 in units():              # 4
        assert unit in rows, "no such row on production: " + unit
        rows[unit] = [False, adm1, "adm2"]
    for s in STATEMENTS:                    # 5
        m = OLD.match(s)
        if m:
            to, name = m.groups()
            assert name in rows and not rows[name][0] and rows[name][2] != "adm2", name
            rows[name][1] = to
    assert "update geolocale set is_valid=0, valid_name=null where georank='adm1' and parent='Serbia' and binary name = binary 'Vojvodina'" in STATEMENTS
    rows["Vojvodina"] = [False, None, None]
    return rows


def test_the_check_and_the_backups_come_before_any_change():
    first_change = min(i for i, s in enumerate(STATEMENTS) if re.match(r"(update|insert into geolocale|delete)", s))
    before = STATEMENTS[:first_change]
    assert before[0].startswith("set names utf8mb4")
    assert before[1].startswith("select") and "source='adm2'" in before[1] and "parent='Serbia'" in before[1]
    # review of 24b63b5: specimens under a name step 5 changes are looked for before anything changes
    stopped = {m.group(2) for m in map(OLD.match, STATEMENTS) if m} | {"Vojvodina"}
    assert before[2].startswith("select adm1, count(*) n from specimen where country='Serbia' and adm1 in (")
    assert set(re.findall(r"'([^']+)'", before[2].split(" in (")[1])) == stopped and len(stopped) == 23
    assert any(s.startswith("create table place_rs_gadm1_bak_20261207") for s in before)
    assert any(s.startswith("create table place_rs_gadm1_spec_20261207") for s in before)
    assert not re.search(r"\b(drop|truncate|delete)\b", CODE), "the file deletes nothing"


def test_every_change_stays_within_serbia():
    for s in STATEMENTS:
        if s.startswith(("update geolocale", "insert into geolocale")):
            assert "gadm1_map" in s or "gadm1_adm1" in s or "parent='Serbia'" in s, s[:90]
        if s.startswith("update specimen"):
            assert "s.country='Serbia'" in s, s[:90]
    assert all(line.startswith("  ('Serbia', ") for line in statement("insert into gadm1_map").splitlines()[1:])


def test_the_adm1s_are_the_25_units_as_iso_writes_them():
    names = adm1s()
    assert len(names) == len(set(names)) == 25
    assert "Beograd" in names and sum(1 for n in names if n.endswith(" okrug")) == 24
    for n in ("Borski okrug", "Južnobanatski okrug", "Srednjebanatski okrug", "Šumadijski okrug"):
        assert n in names, n
    assert {a for _, a in units()} == set(names) - {"Beograd"}, "every district has units here; Beograd's are not AntWeb rows"


def test_each_unit_is_a_row_once_and_no_unit_is_an_adm1():
    rows = units()
    names = [u for u, _ in rows]
    assert len(names) == len(set(names)) == 144
    assert not (set(names) & set(adm1s()))
    assert dict(rows)["Vršac"] == "Južnobanatski okrug" and dict(rows)["Bor"] == "Borski okrug"
    assert dict(rows)["Bečej"] == "Južnobački okrug" and dict(rows)["Novi Bečej"] == "Srednjebanatski okrug"
    assert dict(rows)["Petrovac na Mlavi"] == "Braničevski okrug"


def test_the_result_on_productions_rows():
    rows = after()
    valid = sorted(n for n, (v, _, _) in rows.items() if v)
    assert valid == sorted(adm1s()), "the valid rows are the 25 adm1s and nothing else"
    assert sum(1 for r in rows.values() if r[2] == "adm2") == 144
    good = {n for n, (v, _, src) in rows.items() if v or src == "adm2"}
    loose = sorted(n for n, (v, to, src) in rows.items() if not v and src != "adm2" and to not in good)
    assert loose == ["Central Serbia", "Kosovska Mitrovica", "Kosovsko Pomoravlje", "Pech", "Prizren", "Vojvodina"], loose
    assert rows["Borski okrug"][:2] == [True, None] and rows["Bor"] == [False, "Borski okrug", "adm2"]
    assert rows["Juzhni Banat"][1] == "Južnobanatski okrug" and rows["Syrmia"][1] == "Sremski okrug"
    assert len(rows) == 177 + 20, "20 new district rows; the other five adm1s were rows already"


def test_names_are_compared_letter_for_letter_and_specimens_move_as_in_the_six_countries():
    for s in STATEMENTS:
        if s.startswith(("update geolocale g join", "insert into geolocale")):
            assert "binary" in s, s[:90]
    mine = statement("update specimen s join geolocale g")
    theirs = [s.strip() for s in "\n".join(l for l in SIX.splitlines() if not l.lstrip().startswith("--")).split(";\n")
              if s.strip().startswith("update specimen s join geolocale g")][0]
    assert mine.split("where s.country")[0] == theirs.split("where s.country")[0], "the same statement, for Serbia"


def test_the_rollback_restores_rows_and_specimens():
    assert "update geolocale g join place_rs_gadm1_bak_20261207 b on b.id=g.id" in SQL
    assert "delete from geolocale where georank='adm1' and parent='Serbia' and source='gadm1_20261207';" in SQL
    assert "update specimen s join place_rs_gadm1_spec_20261207 b on b.code=s.code set s.adm1=b.adm1, s.adm2=b.adm2\n" in SQL
    assert "binary u.name = binary s.adm2 and binary u.valid_name = binary s.adm1" in SQL, "only the specimens step 6 moved"
    # review of e39449d: the specimen statement reads source='adm2', which the row restore removes: it must come first
    rollback = SQL[SQL.index("-- Rollback"):]
    assert rollback.index("update specimen s join place_rs_gadm1_spec_20261207") < rollback.index("update geolocale g join place_rs_gadm1_bak_20261207") \
        < rollback.index("delete from geolocale where georank='adm1' and parent='Serbia'")


def test_the_daily_place_step_leaves_serbia_alone():
    skip = open(os.path.join(ROOT, "tools", "place", "place_daily_skip.txt"), encoding="utf-8").read().splitlines()
    assert "Serbia" in [l.split("#")[0].strip() for l in skip]


if __name__ == "__main__":
    for name, test in sorted(globals().items()):
        if name.startswith("test_") and callable(test):
            test()
    print("ok")
