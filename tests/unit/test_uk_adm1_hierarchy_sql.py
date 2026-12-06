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
LOADER = open(os.path.join(ROOT, "src", "org", "calacademy", "antweb", "home", "GeolocaleDb.java"), encoding="utf-8").read()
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
        if x.startswith("update geolocale o join geolocale c"):
            assert "c.georank='adm1' and c.parent='United Kingdom'" in x and "where o.georank='adm1' and o.parent='United Kingdom'" in x, x
        elif x.startswith("update geolocale"):
            assert "where georank='adm1' and parent='United Kingdom'" in x, x
        if x.startswith("update specimen"):
            assert x.endswith("where s.country='United Kingdom'") and x.count("parent='United Kingdom'") == 2, x


def test_the_nations_are_made_valid_and_every_unit_names_one_nation_once():
    s = statements()
    # review of #428 (third): a nation that kept a valid_name would not be listed as valid (GeographyNames.Row)
    assert s[3].startswith("update geolocale set is_valid=1, valid_name=null where georank='adm1' and parent='United Kingdom' and name in (") and names(s[3]) == NATIONS, s[3]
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
    assert sum(counts.values()) == 214 and len(units) == 223, (sum(counts.values()), len(units))
    assert units["Kent"] == "England" and units["Fife"] == "Scotland" and units["Powys"] == "Wales" and units["Belfast City"] == "Northern Ireland"


def test_old_names_of_a_county_follow_it_and_the_checks_name_what_is_wrong():
    """Review of #428 (third): a row that is another name of a county (valid_name = the county) would point at a row
    that is no longer valid, and its name would stop being read. It becomes an adm2 of the county's nation too, before
    the specimens are moved. The checks show each nation's count and any row that still names no valid adm1."""
    s = statements()
    follow = [i for i, x in enumerate(s) if x.startswith("update geolocale o join geolocale c")]
    specimens = [i for i, x in enumerate(s) if x.startswith("update specimen")]
    assert len(follow) == 1 and len(specimens) == 1 and follow[0] < specimens[0], (follow, specimens)
    x = s[follow[0]]
    assert "c.source='adm2' and c.name=o.valid_name" in x and "set o.valid_name=c.valid_name, o.source='adm2'" in x, x
    assert "o.is_valid=0" in x and "o.id<>c.id" in x, x
    last = [i for i, x in enumerate(s) if x.startswith("update")][-1]
    checks = s[last + 1:]
    assert all(c.startswith("select") for c in checks) and len(checks) == 5, checks
    assert any("group by valid_name" in c for c in checks), checks                      # each nation's adm2 rows
    assert any("not exists" in c and "v.is_valid=1" in c for c in checks), checks        # rows naming no valid adm1
    assert any("is_live" in c for c in checks), checks                                   # the nations as they stand
    assert "England 154, Scotland 32, Wales 23, Northern Ireland 14" in SQL
    # production, 2026-12-05 19:31 PT: 229 rows. Bournemouth, Poole and Northamptonshire (units merged or split since)
    # are old rows that named nothing: adm2s of England. Channel Islands and Isle of Man are not part of the United
    # Kingdom and stay as they are (check c lists exactly those two).
    old = [x for x in s if x.startswith("update geolocale set valid_name='England', source='adm2'")]
    assert len(old) == 1 and names(old[0]) == ["Bournemouth", "Durham", "Greater London", "Northamptonshire", "Poole"], old
    assert "Channel Islands" not in "\n".join(s) and "Isle of Man" not in "\n".join(s)
    assert "Expected: Channel Islands and Isle of Man" in SQL


def test_the_loader_reads_the_marker():
    """Review of #428 (third): the upload reads the marker from the places in memory (Adm1.getSource). The loader
    fills it from the place table: every query that feeds popGeolocale selects all columns."""
    assert LOADER.count('geolocale.setSource(rset.getString("source"));') == 1
    pops = LOADER.count("popGeolocale(geolocale, rset,")
    assert pops == 3 and LOADER.count('query = "select * "') == 3, pops


def test_the_rollback_restores_what_the_backups_hold():
    assert "uploaded after the change" in SQL          # what the rollback does not cover is said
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
