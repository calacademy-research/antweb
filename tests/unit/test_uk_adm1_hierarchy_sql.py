"""tools/place/uk_adm1_hierarchy.sql: the data change that makes the United Kingdom's nations its adm1s (PR #428).

Why: the upload keeps a county as the adm2 only for rows the SQL marks (is_valid 0, valid_name the nation, source the
marker GeolocaleMgr.ADM2_SOURCE). The SQL is run by hand; the automatic review of #428 asked for it in the repository,
so its conditions, backups and rollback can be read, and a typo in the marker cannot drop the county silently.
No database: the file is read as text.
"""
import os
import re

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..")
SQL = open(os.path.join(ROOT, "tools", "place", "uk_adm1_hierarchy.sql"), encoding="utf-8").read()
JAVA = open(os.path.join(ROOT, "src", "org", "calacademy", "antweb", "util", "GeolocaleMgr.java"), encoding="utf-8").read()
NATIONS = ["England", "Scotland", "Wales", "Northern Ireland"]


def statements():
    code = "\n".join(line for line in SQL.splitlines() if not line.lstrip().startswith("--"))
    return [" ".join(s.split()) for s in code.split(";") if s.strip()]


def names(statement):
    inside = statement[statement.index("name in (") + len("name in ("):statement.rindex(")")]
    return [n[1:-1] for n in re.findall(r"'(?:[^']|'')*'", inside)]


def test_the_marker_is_the_one_the_upload_reads():
    marker = re.search(r'ADM2_SOURCE = "([^"]+)"', JAVA).group(1)
    sources = re.findall(r"source='([^']*)'", SQL)
    assert sources and set(sources) == {marker}, (marker, sorted(set(sources)))


def test_the_check_before_and_the_backups_come_first():
    s = statements()
    assert s[0].startswith("select parent, count(*) n from geolocale where georank='adm1' and source='adm2'"), s[0]
    assert s[1].startswith("create table place_uk_hier_bak_20261206 as select * from geolocale where georank='adm1' and parent='United Kingdom'")
    assert s[2].startswith("create table place_uk_hier_spec_20261206 as select code, adm1, adm2 from specimen where country='United Kingdom'")
    assert all(not x.startswith(("update", "delete", "insert")) for x in s[:3])
    assert not any(x.startswith(("delete", "drop", "insert")) for x in s)


def test_every_change_stays_within_the_united_kingdom():
    for x in statements():
        if x.startswith("update geolocale"):
            assert "where georank='adm1' and parent='United Kingdom'" in x, x
        if x.startswith("update specimen"):
            assert x.endswith("where s.country='United Kingdom'") and x.count("parent='United Kingdom'") == 2, x


def test_the_nations_are_made_valid_and_every_unit_names_one_nation_once():
    s = statements()
    assert s[3].startswith("update geolocale set is_valid=1 where georank='adm1' and parent='United Kingdom' and name in (") and names(s[3]) == NATIONS, s[3]
    units = {}                                                   # name -> nation
    counts = {}
    for x in s[4:]:
        m = re.match(r"update geolocale set (is_valid=0, )?valid_name='([^']+)', source='adm2' where georank='adm1' "
                     r"and parent='United Kingdom' and is_valid=([01]) and name in \(", x)
        if not m:
            continue
        # the valid rows are taken off the list of adm1s; rows that were not valid only get the nation and the marker
        assert (m.group(1) is not None) == (m.group(3) == "1"), x
        assert m.group(2) in NATIONS, x
        for n in names(x):
            assert n not in units and n not in NATIONS, n
            units[n] = m.group(2)
        if m.group(3) == "1":
            counts[m.group(2)] = len(names(x))
    assert counts == {"England": 149, "Scotland": 32, "Wales": 22, "Northern Ireland": 11}, counts
    assert sum(counts.values()) == 214 and len(units) == 220, (sum(counts.values()), len(units))
    assert units["Kent"] == "England" and units["Fife"] == "Scotland" and units["Powys"] == "Wales" and units["Belfast City"] == "Northern Ireland"


def test_the_rollback_restores_what_the_backups_hold():
    assert "update geolocale g join place_uk_hier_bak_20261206 b on b.id=g.id" in SQL
    assert "set g.is_valid=b.is_valid, g.valid_name=b.valid_name, g.source=b.source" in SQL
    assert "update specimen s join place_uk_hier_spec_20261206 b on b.code=s.code set s.adm1=b.adm1, s.adm2=b.adm2" in SQL


if __name__ == "__main__":
    n = 0
    for name, fn in sorted(globals().items()):
        if name.startswith("test_") and callable(fn):
            fn()
            n += 1
    print(n, "tests passed")
