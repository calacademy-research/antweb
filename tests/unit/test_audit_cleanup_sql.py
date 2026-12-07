"""tools/place/audit_cleanup_20261207.sql: duplicate and outdated adm1 rows of Bangladesh, Estonia, Guinea-Bissau and
Ghana (Brian Fisher, 2026-12-07). The SQL is run by hand; this test reads it and applies its statements to
production's rows as read on 2026-12-07 (name: valid, valid name).

Run: python3 tests/unit/test_audit_cleanup_sql.py
"""
import os
import re

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..")
SQL = open(os.path.join(ROOT, "tools", "place", "audit_cleanup_20261207.sql"), encoding="utf-8").read()
CODE = [l for l in SQL.splitlines() if l.strip() and not l.lstrip().startswith("--")]

V, N = True, False
ROWS = {   # production, 2026-12-07
    "Bangladesh": {"Barisal": (N, None), "Barisal Division": (V, None), "Barisāl": (V, None), "Chattogram": (V, None),
                   "Chittagong": (N, "Chattogram"), "Dhaka": (V, None), "Dhaka Division": (V, None), "Khulna": (V, None),
                   "Khulna Division": (V, None), "Mymensingh": (V, None), "Rajshahi": (N, None), "Rangpur": (V, None),
                   "Rangpur Division": (V, None), "Rājshāhi": (V, None), "Rājshāhi Division": (V, None), "Sylhet": (V, None),
                   "Sylhet Division": (V, None)},
    "Estonia": {**{n: (V, None) for n in ("Harjumaa", "Hiiumaa", "Ida-Virumaa", "Järvamaa", "Jõgevamaa", "Lääne-Virumaa", "Läänemaa",
                                          "Pärnumaa", "Põlvamaa", "Raplamaa", "Saaremaa", "Tartu", "Tartumaa", "Valgamaa", "Viljandimaa",
                                          "Võrumaa")},
                **{n + " County": (N, None) for n in ("Harju", "Hiiu", "Ida-Viru", "Jarva", "Jogeva", "Laane", "Laane-Viru", "Parnu", "Polva",
                                                       "Rapla", "Saare", "Tartu", "Valga", "Viljandi", "Voru")},
                "Lääne": (N, "Läänemaa"), "Saare": (N, "Saaremaa")},
    "Guinea-Bissau": {"Bafata": (N, "Bafatá"), "Bafatá": (V, None), "Biombo": (V, None), "Bissau": (V, None), "Bolama": (N, None),
                      "Bolama and Bijagos": (V, None), "Bolama/Bijagós": (V, None), "Cacheu": (V, None), "Gabu": (N, "Gabú"),
                      "Gabú": (V, None), "Oio": (V, None), "Quinara": (V, None), "Tombali": (V, None)},
    "Ghana": {"Ashanti": (V, None), "Brong-Ahafo": (N, None), "Central": (V, None), "Eastern": (V, None), "Eastern Reg.": (N, "Eastern"),
              "Eastern Region": (N, "Eastern"), "Greater Accra": (V, None), "Northern": (V, None), "Upper East": (V, None),
              "Upper West": (V, None), "Volta": (V, None), "Western": (V, None)},
}
UPDATE = re.compile(r"^update geolocale set is_valid=0, valid_name='([^']+)' where georank='adm1' and parent='([^']+)' and binary name = binary '([^']+)';$")
INSERT = re.compile(r"^  select '([^']+)', 'adm1', 1, parent, region, subregion, country, bioregion, alt_bioregion, 'iso_20261207'$")


def after():
    rows = {c: dict(r) for c, r in ROWS.items()}
    for line in CODE:
        m = UPDATE.match(line)
        if m:
            valid_name, country, name = m.groups()
            assert name in rows[country], "no such row on production: " + country + ", " + name
            rows[country][name] = (N, valid_name)
        m = INSERT.match(line)
        if m:
            assert m.group(1) not in rows["Ghana"]
            rows["Ghana"][m.group(1)] = (V, None)
    return rows


def valid(rows, country):
    return sorted(n for n, (v, _) in rows[country].items() if v)


def test_the_check_and_the_backup_come_first():
    assert CODE[0] == "set names utf8mb4;"
    assert CODE[1].startswith("select country, adm1, count(*) n from specimen where ")
    assert CODE[2].startswith("create table place_audit_cleanup_bak_20261207 as select * from geolocale where georank='adm1' and parent in (")
    changing = [l for l in CODE if l.startswith(("update ", "insert ", "delete "))]
    assert all(UPDATE.match(l) or l.startswith("insert into geolocale (name, georank, is_valid, parent,") for l in changing), "only the two kinds of change"
    assert not any(l.startswith("delete ") for l in CODE)


def test_every_statement_is_run():
    lines = [l for l in CODE if l.startswith("update geolocale")]
    assert len(lines) == 26 and all(UPDATE.match(l) for l in lines), [l for l in lines if not UPDATE.match(l)]
    assert sum(1 for l in CODE if INSERT.match(l)) == 7


def test_one_valid_row_a_place():
    rows = after()
    assert valid(rows, "Bangladesh") == ["Barisāl", "Chattogram", "Dhaka", "Khulna", "Mymensingh", "Rangpur", "Rājshāhi", "Sylhet"]
    assert len(valid(rows, "Estonia")) == 15 and "Tartu" not in valid(rows, "Estonia") and "Tartumaa" in valid(rows, "Estonia")
    assert len(valid(rows, "Guinea-Bissau")) == 9 and "Bolama/Bijagós" in valid(rows, "Guinea-Bissau")
    assert valid(rows, "Ghana") == ["Ahafo", "Ashanti", "Bono", "Bono East", "Central", "Eastern", "Greater Accra", "North East", "Northern",
                                   "Oti", "Savannah", "Upper East", "Upper West", "Volta", "Western", "Western North"]


def test_every_other_name_names_a_valid_row():
    rows = after()
    for country, names in rows.items():
        loose = sorted(n for n, (v, to) in names.items() if not v and to not in valid(rows, country))
        assert loose == (["Brong-Ahafo"] if country == "Ghana" else []), (country, loose)


def test_the_names_that_stop_being_valid_are_checked_for_specimens():
    stopped = {(m.group(2), m.group(3)) for m in map(UPDATE.match, CODE) if m}
    checked = set(re.findall(r"\(country='([^']+)' and binary adm1 = binary '([^']+)'\)", CODE[1]))
    assert stopped == checked


def test_the_rollback_restores_and_removes_the_new_rows():
    assert "update geolocale g join place_audit_cleanup_bak_20261207 b on b.id=g.id set g.is_valid=b.is_valid, g.valid_name=b.valid_name;" in SQL
    assert "delete from geolocale where georank='adm1' and parent='Ghana' and source='iso_20261207';" in SQL


if __name__ == "__main__":
    for name, test in sorted(globals().items()):
        if name.startswith("test_") and callable(test):
            test()
    print("ok")
