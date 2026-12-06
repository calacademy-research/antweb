"""tools/place/six_adm1_gadm_level1.sql: Lithuania, Latvia, Malta, Kosovo, Azerbaijan and Slovenia take GADM level 1
as the adm1 (Brian Fisher, 2026-12-05/06). The SQL is run by hand; this test reads it.

Run: python3 tests/unit/test_six_gadm_level1_sql.py
"""
import os
import re

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..")
SQL = open(os.path.join(ROOT, "tools", "place", "six_adm1_gadm_level1.sql"), encoding="utf-8").read()
JAVA = open(os.path.join(ROOT, "src", "org", "calacademy", "antweb", "util", "GeolocaleMgr.java"), encoding="utf-8").read()
COUNTRIES = {"Azerbaijan": (10, 73), "Kosovo": (7, 37), "Latvia": (5, 65), "Lithuania": (10, 60), "Malta": (5, 61),
             "Slovenia": (12, 211)}
CODE = "\n".join(line for line in SQL.splitlines() if not line.lstrip().startswith("--"))
STATEMENTS = [s.strip() for s in CODE.split(";\n") if s.strip()]
ROW = re.compile(r"\('((?:[^']|'')*)', '((?:[^']|'')*)', '((?:[^']|'')*)'\)")


def units():
    """(country, unit, adm1) of every row of the mapping."""
    rows = []
    for s in STATEMENTS:
        if s.startswith("insert into gadm1_map"):
            rows += ROW.findall(s)
    return rows


def test_the_marker_is_the_one_the_upload_reads():
    assert re.search(r'ADM2_SOURCE\s*=\s*"adm2"', JAVA)
    assert "g.source='adm2'" in CODE


def test_the_check_and_the_backups_come_before_any_change():
    kinds = [s.split()[0] + (" " + s.split()[1] if s.split()[0] == "create" else "") for s in STATEMENTS]
    first_change = min(i for i, s in enumerate(STATEMENTS) if re.match(r"(update|insert into geolocale|delete)", s))
    before = STATEMENTS[:first_change]
    assert before[0].startswith("set names utf8mb4"), kinds[:3]
    assert before[1].startswith("select") and "source='adm2'" in before[1]
    assert any(s.startswith("create table place_six_gadm1_bak_20261206") for s in before)
    assert any(s.startswith("create table place_six_gadm1_spec_20261206") for s in before)
    assert not re.search(r"\b(drop|truncate|delete)\b", CODE), "the file deletes nothing"


def test_every_change_stays_within_the_six_countries():
    quoted = "(" + ", ".join("'%s'" % c for c in sorted(COUNTRIES)) + ")"
    for s in STATEMENTS:
        if s.startswith(("update geolocale", "insert into geolocale")):
            assert "gadm1_map" in s or "gadm1_adm1" in s or re.search(r"parent='(%s)'" % "|".join(COUNTRIES), s), s[:90]
        if s.startswith("update specimen"):
            assert "s.country in " + quoted in s, s[:90]
    assert {c for c, _, _ in units()} == set(COUNTRIES)


def test_each_unit_names_one_adm1_once_and_no_unit_is_an_adm1():
    rows = units()
    for country, (adm1s, n) in COUNTRIES.items():
        mine = [(u, a) for c, u, a in rows if c == country]
        names = [u for u, _ in mine]
        assert len(names) == len(set(names)) == n, (country, len(names))
        assert len({a for _, a in mine}) == adm1s, country
        assert not ({a for _, a in mine} & set(names)), country
    listed = re.search(r"insert into gadm1_adm1 \(country, adm1\) values(.*)", CODE, re.S).group(1).split(";")[0]
    pairs = set(re.findall(r"\('((?:[^']|'')*)', '((?:[^']|'')*)'\)", listed))
    assert pairs == {(c, a) for c, _, a in rows}


def test_names_are_compared_letter_for_letter():
    """The place table's collation ignores accents (Riga = Rīga): the adm1 and unit joins compare the bytes."""
    for s in STATEMENTS:
        if s.startswith(("update geolocale g join", "insert into geolocale")):
            assert "binary" in s, s[:90]
    assert ("'Latvia', 'Rīga')") in CODE and "'Riga'" not in CODE
    assert "'Saint Lucia''s'" in CODE and "'Ta'' Xbiex'" in CODE


def test_a_specimen_takes_the_units_own_name_as_adm2():
    s = [x for x in STATEMENTS if x.startswith("update specimen")]
    assert len(s) == 1
    assert "set s.adm2=u.name, s.adm1=u.valid_name" in s[0] and "g.valid_name" in s[0]


def test_the_rollback_is_written_down():
    assert "-- Rollback" in SQL and "place_six_gadm1_bak_20261206 b on b.id=g.id" in SQL
    assert "source='gadm1_20261206'" in SQL


def test_the_daily_place_step_leaves_the_six_alone():
    with open(os.path.join(ROOT, "tools", "place", "place_daily_skip.txt"), encoding="utf-8") as f:
        names = {line.split("#")[0].strip() for line in f}
    assert set(COUNTRIES) <= names


def test_the_box_file_backs_up_first_and_writes_only_the_fixed_box():
    """adm1_boxes_from_units.sql: the box of an adm1 that got its units is the box around its units' boxes."""
    sql = open(os.path.join(ROOT, "tools", "place", "adm1_boxes_from_units.sql"), encoding="utf-8").read()
    code = "\n".join(line for line in sql.splitlines() if not line.lstrip().startswith("--"))
    st = [s.strip() for s in code.split(";\n") if s.strip()]
    assert st[0].startswith("create table place_adm1_box_bak_20261206")
    updates = [s for s in st if s.startswith("update")]
    assert len(updates) == 1 and "then concat(u.l, ', ', u.bo, ', ', u.r, ', ', u.t)" in updates[0]
    # a box only when every unit has one: a box around some of the units would flag correct specimens
    assert "when u.units = u.boxes" in updates[0] and "else a.bounding_box_fixed end" in updates[0]
    assert "a.is_valid=1" in updates[0] and "source='adm2'" in updates[0] and "regexp" in updates[0]
    assert "'Fiji'" not in code and "'United Kingdom'" not in code
    assert "-- Rollback" in sql and not re.search(r"\b(drop|truncate|delete|insert)\b", code)


if __name__ == "__main__":
    n = 0
    for name, fn in sorted(globals().items()):
        if name.startswith("test_") and callable(fn):
            fn()
            n += 1
    print(n, "tests passed")
