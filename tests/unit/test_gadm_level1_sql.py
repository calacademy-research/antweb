"""tools/place/be_adm1_gadm_level1.sql, fj_adm1_gadm_level1.sql, uk_adm2_other_names.sql: the data changes that make
GADM level 1 the adm1 of Belgium and Fiji (Brian Fisher, 2026-12-05) and point five United Kingdom names at their
county again.

Why: they are run by hand on production; the test reads them as text (no database): the marker is the one the upload
reads, the check and the backups come first, nothing outside the country is touched, every unit names one adm1 once,
the rollback is there. Rehearsed on a local database built from production's rows of 2026-12-06.
"""
import os
import re

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..")
JAVA = open(os.path.join(ROOT, "src", "org", "calacademy", "antweb", "util", "GeolocaleMgr.java"), encoding="utf-8").read()
MARKER = re.search(r'ADM2_SOURCE = "([^"]+)"', JAVA).group(1)


def read(name):
    return open(os.path.join(ROOT, "tools", "place", name), encoding="utf-8").read()


def statements(sql):
    code = "\n".join(line for line in sql.splitlines() if not line.lstrip().startswith("--"))
    return [" ".join(s.split()) for s in code.split(";") if s.strip()]


def names(statement):
    inside = statement[statement.index("name in (") + len("name in ("):]
    inside = inside[:inside.index(")")]
    return [n[1:-1].replace("''", "'") for n in re.findall(r"'(?:[^']|'')*'", inside)]


COUNTRIES = {
    "be_adm1_gadm_level1.sql": ("Belgium", "be", {"Vlaams Gewest": ["Antwerpen", "Limburg", "Oost-Vlaanderen", "Vlaams-Brabant", "West-Vlaanderen"]}),
    "fj_adm1_gadm_level1.sql": ("Fiji", "fj", {"Central": ["Naitasiri", "Namosi", "Rewa", "Serua", "Tailevu"], "Eastern": ["Kadavu", "Lau", "Lomaiviti"],
                                              "Northern": ["Bua", "Cakaudrove", "Macuata"], "Western": ["Ba", "Nadroga and Navosa", "Ra"]}),
}


def test_the_marker_the_check_before_and_the_backups():
    for name, (country, code, _) in COUNTRIES.items():
        sql = read(name)
        s = statements(sql)
        assert set(re.findall(r"source='(adm2[^']*)'", sql)) | set(re.findall(r"source = '(adm2[^']*)'", sql)) == {MARKER}, name
        assert s[0] == f"select name, valid_name from geolocale where georank='adm1' and parent='{country}' and source='adm2'", s[0]
        assert s[1] == f"create table place_{code}_gadm1_bak_20261206 as select * from geolocale where georank='adm1' and parent='{country}'", s[1]
        assert s[2] == f"create table place_{code}_gadm1_spec_20261206 as select code, adm1, adm2 from specimen where country='{country}'", s[2]
        assert not any(x.startswith(("delete", "drop")) for x in s), name
        assert f"update geolocale g join place_{code}_gadm1_bak_20261206 b on b.id=g.id" in sql                     # the rollback
        assert f"update specimen s join place_{code}_gadm1_spec_20261206 b on b.code=s.code set s.adm1=b.adm1, s.adm2=b.adm2" in sql


def test_every_statement_stays_within_its_country():
    for name, (country, _, _) in COUNTRIES.items():
        for x in statements(read(name)):
            if x.startswith(("update geolocale", "insert into geolocale")):
                assert f"parent='{country}'" in x and "georank='adm1'" in x, x
                assert not re.search(r"parent='(?!%s')" % re.escape(country), x), x
            if x.startswith("update specimen"):
                assert x.endswith(f"where s.country='{country}'") and x.count(f"parent='{country}'") == 2, x


def test_each_unit_names_one_adm1_once():
    for name, (country, _, units) in COUNTRIES.items():
        s = statements(read(name))
        seen = {}
        for x in s:
            m = re.match(r"update geolocale set is_valid=0, valid_name='([^']+)', source='adm2' where georank='adm1' and parent='[^']+' and is_valid=1 and name in \(", x)
            if m:
                for n in names(x):
                    assert n not in seen, n
                    seen[n] = m.group(1)
        for adm1, of in units.items():
            assert sorted(n for n, a in seen.items() if a == adm1) == sorted(of), (name, adm1)
        assert len(seen) == sum(len(v) for v in units.values()), (name, seen)


def test_belgium_names_with_an_accent_do_not_depend_on_the_client():
    """The mysql client on the servers is not UTF-8 (the read-only look of 2026-12-06 printed Li?ge): an accented
    letter is matched with "_" and the Walloon Region's name is taken from its own row."""
    sql = read("be_adm1_gadm_level1.sql")
    code = "\n".join(statements(sql))
    assert all(ord(ch) < 128 for ch in code), [ch for ch in code if ord(ch) >= 128][:5]
    assert "r.name like 'R_gion wallonne'" in code and "u.name like 'Li_ge'" in code and "u.valid_name=r.name" in code
    assert "'Brabant wallon', 'Hainaut', 'Luxembourg', 'Namur'" in code
    insert = [x for x in statements(sql) if x.startswith("insert into geolocale")]
    assert len(insert) == 1 and "'Vlaams Gewest', 'adm1', 1" in insert[0] and "not exists" in insert[0], insert
    assert "delete from geolocale where georank='adm1' and parent='Belgium' and source='gadm1_20261206'" in sql   # the rollback of the new row


def test_specimens_take_the_units_own_name_also_under_another_name_of_it():
    for name in COUNTRIES:
        s = [x for x in statements(read(name)) if x.startswith("update specimen")]
        assert len(s) == 2, s
        assert "u.source='adm2' and u.name=if(ifnull(g.source,'')='adm2', g.name, g.valid_name)" in s[0] and "set s.adm2=u.name, s.adm1=u.valid_name" in s[0], s[0]
        assert "g.is_valid=0" in s[1] and "r.is_valid=1 and r.name=g.valid_name" in s[1] and "set s.adm1=r.name" in s[1], s[1]


def test_fiji_other_names_and_what_is_left_alone():
    s = statements(read("fj_adm1_gadm_level1.sql"))
    assert s[3].startswith("update geolocale set is_valid=1, valid_name=null where georank='adm1' and parent='Fiji' and name in (") \
        and names(s[3]) == ["Central", "Eastern", "Northern", "Western"], s[3]
    other = {}
    for x in s:
        m = re.match(r"update geolocale set valid_name='([^']+)' where georank='adm1' and parent='Fiji' and is_valid=0 and name in \(", x)
        if m:
            for n in names(x):
                other[n] = m.group(1)
    assert other == {"Naitaisri": "Naitasiri", "Sera": "Serua", "Navosa": "Nadroga and Navosa", "Vuda": "Ba", "Vunda": "Ba", "Yasawa": "Ba",
                     "Wainikeli": "Cakaudrove", "Taveuni": "Cakaudrove", "Cicia": "Lau", "Ovalau": "Lomaiviti",
                     "Western Division": "Western", "Vanua Levu": "Northern"}, other
    assert "Viti Levu" not in "\n".join(s) and "Rotuma" not in "\n".join(x for x in s if x.startswith("update"))


def test_the_five_united_kingdom_names_point_at_their_county():
    sql = read("uk_adm2_other_names.sql")
    s = statements(sql)
    pairs = {}
    for x in s:
        m = re.match(r"update geolocale set valid_name='([^']+)' where georank='adm1' and parent='United Kingdom' and is_valid=0 and source='adm2' and name in \(", x)
        if m:
            for n in names(x):
                pairs[n] = m.group(1)
    assert pairs == {"Durham": "Durham, County", "Belfast": "Belfast City", "Mid Ulster": "Mid-Ulster", "Vale of Glamorgan": "Vale of Glamorgan, The",
                     "Armagh, Banbridge and Craigavon": "Armagh City, Banbridge and Craigavon"}, pairs
    uk = read("uk_adm1_hierarchy.sql")
    for county in pairs.values():                      # each target is a county the first data change converted
        assert "'" + county + "'" in uk, county
    assert not any(x.startswith(("delete", "drop", "insert")) for x in s)
    assert "Rollback" in sql and "set valid_name='England'" in sql


def test_daily_place_step_leaves_belgium_and_fiji_alone():
    """A proposal of the daily place step could be a province, which is now an adm2: both countries are skipped."""
    path = os.path.join(os.path.dirname(__file__), "..", "..", "tools", "place", "place_daily_skip.txt")
    with open(path, encoding="utf-8") as f:
        names = {line.split("#")[0].strip() for line in f}
    assert {"Belgium", "Fiji", "United Kingdom"} <= names


if __name__ == "__main__":
    n = 0
    for name, fn in sorted(globals().items()):
        if name.startswith("test_") and callable(fn):
            fn()
            n += 1
    print(n, "tests passed")
