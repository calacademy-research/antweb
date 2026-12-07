"""tools/place/adm1_boxes_gadm.py: the bounding boxes of the adm1s of the nine countries whose adm1 is GADM level 1
(Brian Fisher, 2026-12-07: "bounding boxes from the GADM outlines (many current ones are too small)"). The tool reads
GADM's level 1 outlines and writes SQL that is run by hand. No network here: the tests give it outlines.

Run: python3 tests/unit/test_adm1_boxes_gadm.py
"""
import importlib.util
import os
import re

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..")
spec = importlib.util.spec_from_file_location("adm1_boxes_gadm", os.path.join(ROOT, "tools", "place", "adm1_boxes_gadm.py"))
tool = importlib.util.module_from_spec(spec)
spec.loader.exec_module(tool)


def read(name):
    return open(os.path.join(ROOT, "tools", "place", name), encoding="utf-8").read()


def square(left, bottom, right, top):
    return [[[left, bottom], [right, bottom], [right, top], [left, top], [left, bottom]]]


def feature(name, geometry, varname="NA", nl="NA"):
    return {"type": "Feature", "properties": {"NAME_1": name, "VARNAME_1": varname, "NL_NAME_1": nl}, "geometry": geometry}


def test_the_box_of_an_outline():
    polygon = {"type": "Polygon", "coordinates": square(14.18, 35.80, 14.35, 36.08)}
    assert tool.box(polygon) == (14.18, 35.80, 14.35, 36.08)
    islands = {"type": "MultiPolygon", "coordinates": [square(14.18, 35.80, 14.35, 36.08), square(14.50, 35.70, 14.57, 35.90)]}
    assert tool.box(islands) == (14.18, 35.70, 14.57, 36.08), "every part of the outline counts"


def test_an_outline_across_the_date_line_gets_no_box():
    """Fiji's Eastern and Northern divisions lie on both sides of 180 degrees: a box of the smallest and largest
    longitude would span the world. AntWeb's own boxes of Fiji stay."""
    across = {"type": "MultiPolygon", "coordinates": [square(178.2, -17.0, 179.9, -16.1), square(-179.9, -17.5, -178.3, -16.0)]}
    assert tool.crosses_date_line(tool.box(across))
    assert not tool.crosses_date_line((14.18, 35.70, 14.57, 36.08))


def test_names_are_compared_without_accents_spaces_and_the_word_for_the_unit():
    key = tool.key
    assert key("Northern Ireland") == key("NorthernIreland"), "GADM writes some names without their spaces"
    assert key("Klaipėdos apskritis") == key("Klaipėdos") == key("Klaipedos")
    assert key("Đakovica") == key("Dakovica") and key("Għawdex") == key("Ghawdex") and key("Ċentrali") == key("Centrali")
    assert key("Goriška") == key("Goriska") and key("Rīga") == key("Riga")
    assert key("Kurzeme") != key("Zemgale")


def test_every_adm1_finds_one_outline_by_its_names():
    features = [feature("Bruxelles", {"type": "Polygon", "coordinates": square(4.24, 50.76, 4.48, 50.91)}, varname="Brussels|Brussel"),
                feature("Vlaanderen", {"type": "Polygon", "coordinates": square(2.54, 50.67, 5.92, 51.51)}),
                feature("Wallonie", {"type": "Polygon", "coordinates": square(2.84, 49.50, 6.41, 50.81)})]
    found, missing = tool.match("Belgium", features)
    assert missing == [], missing
    assert found["Vlaams Gewest"] == (2.54, 50.67, 5.92, 51.51)
    assert found["Région wallonne"] == (2.84, 49.50, 6.41, 50.81)
    assert set(found) == set(tool.ADM1S["Belgium"])
    found, missing = tool.match("Belgium", features[:2])
    assert missing == ["Région wallonne"], "an adm1 without an outline is named, not guessed"


def test_lithuanias_two_counties_gadm_writes_by_their_town():
    """Production, 2026-12-07 (--names): GADM 4.1 has "Šiauliai" and "Telšiai" where the other eight counties are
    "Alytaus", "Kauno" ...: the two had no outline."""
    names = ["Alytaus", "Kauno", "Klaipedos", "Marijampoles", "Panevezio", "Šiauliai", "Taurages", "Telšiai", "Utenos", "Vilniaus"]
    features = [feature(n, {"type": "Polygon", "coordinates": square(21.0 + i, 54.0, 22.0 + i, 55.0)}) for i, n in enumerate(names)]
    found, missing = tool.match("Lithuania", features)
    assert missing == [], missing
    assert found["Šiaulių apskritis"] == (26.0, 54.0, 27.0, 55.0) and found["Telšių apskritis"] == (28.0, 54.0, 29.0, 55.0)


def test_serbias_districts_find_gadms_names():
    """GADM 4.1 (staging, --units SRB, 2026-12-07): "Južno-Banatski", "GradBeograd", "Šumadijski"; AntWeb writes them as
    ISO does: "Južnobanatski okrug", "Beograd", "Šumadijski okrug"."""
    gadm = ["Borski", "Braničevski", "GradBeograd", "Jablanički", "Južno-Banatski", "Južno-Bački", "Kolubarski", "Mačvanski",
            "Moravički", "Nišavski", "Pirotski", "Podunavski", "Pomoravski", "Pčinjski", "Rasinski", "Raški", "Severno-Banatski",
            "Severno-Bački", "Srednje-Banatski", "Sremski", "Toplički", "Zaječarski", "Zapadno-Bački", "Zlatiborski", "Šumadijski"]
    features = [feature(n, {"type": "Polygon", "coordinates": square(19.0 + i * 0.1, 43.0, 19.1 + i * 0.1, 44.0)}) for i, n in enumerate(gadm)]
    found, missing = tool.match("Serbia", features)
    assert missing == [] and len(found) == 25, missing
    assert found["Beograd"][0] == 19.2 and round(found["Južnobanatski okrug"][0], 1) == 19.4
    assert "Serbia" not in tool.DEFAULT_COUNTRIES


def test_the_countries_written_are_the_seven_with_boxes_from_units():
    assert tool.DEFAULT_COUNTRIES == ["Azerbaijan", "Belgium", "Kosovo", "Latvia", "Lithuania", "Malta", "Slovenia"]
    asked = []
    sql, problems = tool.build(lambda iso: asked.append(iso) or [], "20261207")
    assert sorted(asked) == ["AZE", "BEL", "LTU", "LVA", "MLT", "SVN", "XKO"], "the United Kingdom and Fiji keep their own boxes"
    assert sql is None and len(problems) == 7


def test_the_units_of_a_country_are_listed_with_their_level_1():
    """--units ISO: GADM's level 2 with the level 1 each unit lies in, for a country whose adm1s are still to be set
    (Serbia, 2026-12-07): one line a unit, level 1 first, sorted."""
    features = [{"properties": {"NAME_1": "Borski", "NAME_2": "Negotin", "VARNAME_2": "NA", "TYPE_2": "Opština"}},
                {"properties": {"NAME_1": "Borski", "NAME_2": "Bor", "VARNAME_2": "Bor Grad", "TYPE_2": "Grad"}},
                {"properties": {"NAME_1": "GradBeograd", "NAME_2": "Barajevo", "VARNAME_2": "", "TYPE_2": "Opština"}}]
    assert tool.unit_lines(features) == ["Borski\tBor\tBor Grad\tGrad", "Borski\tNegotin\t\tOpština", "GradBeograd\tBarajevo\t\tOpština"]


def test_the_audit_says_which_level_a_countrys_adm1s_are():
    """--audit (Brian Fisher, 2026-12-07: every country at once, not one at a time): AntWeb's valid adm1s of a country
    against GADM's level 1 and level 2 names."""
    level1 = ["Borski", "Raški", "GradBeograd"]
    level2 = ["Bor", "Negotin", "Raška", "NoviPazar", "Kraljevo"]
    assert tool.verdict(["Borski okrug", "Raški okrug", "Beograd"], level1 + ["Beograd"], level2)[0] == "level 1"
    v = tool.verdict(["Bor", "Negotin", "Novi Pazar", "Kraljevo", "Vojvodina"], level1, level2)
    assert v[0] == "LEVEL 2" and v[1] == 0 and v[2] == 4, v
    assert tool.verdict(["Bor", "Borski okrug", "Raški okrug", "Elsewhere", "Other"], level1, level2)[0] == "MIXED"
    assert tool.verdict(["A", "B"], [], [])[0] == "no GADM level 1"
    # names from a GADM file's text, without reading its outlines
    text = '{"type":"FeatureCollection","features":[{"type":"Feature","properties":{"GID_1":"SRB.1_1","NAME_1":"Borski","VARNAME_1":"Bor|Borski okrug","NL_NAME_1":"NA"},"geometry":{"type":"MultiPolygon","coordinates":[[[[1,2],[3,4]]]]}},{"type":"Feature","properties":{"GID_1":"SRB.2_1","NAME_1":"Raški","VARNAME_1":"NA","NL_NAME_1":"NA"},"geometry":{"type":"Polygon","coordinates":[[[1,2]]]}}]}'
    assert tool.names_in_text(text, 1) == [["Borski", "Bor", "Borski okrug"], ["Raški"]]


def test_a_date_that_cannot_be_a_table_name_is_refused_and_null_counts_are_none():
    import io
    assert tool.main(["--date", "2026-12-07", "--cache", "/nonexistent"]) == 1
    out = io.StringIO()
    tool.audit(["Nowhere\t\tA\tNULL\n", "Nowhere\t\tB\t3\n"], "/nonexistent", out=out)
    assert out.getvalue().splitlines()[1].split("\t") == ["Nowhere", "", "no ISO code", "2", "", "", "", "3"]


def test_the_adm1s_are_those_of_the_files_that_made_them():
    six = read("six_adm1_gadm_level1.sql")
    block = six[six.index("insert into gadm1_adm1 (country, adm1) values"):]
    block = block[:block.index(";")]
    by_country = {}
    for country, adm1 in re.findall(r"\('((?:[^']|'')*)', '((?:[^']|'')*)'\)", block):
        by_country.setdefault(country, set()).add(adm1.replace("''", "'"))
    for country, names in by_country.items():
        assert set(tool.ADM1S[country]) == names, country
    serbia = read("rs_adm1_gadm_level1.sql")
    block = serbia[serbia.index("insert into gadm1_adm1 (country, adm1) values"):]
    assert set(tool.ADM1S["Serbia"]) == set(re.findall(r"\('Serbia', '([^']+)'\)", block[:block.index(";")]))
    assert sorted(tool.ADM1S["United Kingdom"]) == ["England", "Northern Ireland", "Scotland", "Wales"]
    assert sorted(tool.ADM1S["Fiji"]) == ["Central", "Eastern", "Northern", "Rotuma", "Western"]
    assert "Vlaams Gewest" in read("be_adm1_gadm_level1.sql") and len(tool.ADM1S["Belgium"]) == 3
    assert len(tool.ADM1S) == 10 and sum(len(v) for v in tool.ADM1S.values()) == 86


def test_the_sql_backs_up_first_writes_each_box_once_and_can_be_undone():
    boxes = {"Malta": {"Għawdex": (14.18, 36.00, 14.35, 36.08), "Xlokk": (14.45, 35.80, 14.58, 35.90)},
             "Fiji": {"Eastern": (-180.0, -21.0, 180.0, -16.0)}}
    sql = tool.sql(boxes, "20261207", margin=0.01)
    code = [l for l in sql.splitlines() if l.strip() and not l.startswith("--")]
    assert code[0] == "set names utf8mb4;"
    assert code[1].startswith("create table place_adm1_box_bak_20261207 as select id, parent, name, bounding_box, bounding_box_fixed from geolocale")
    updates = [l for l in code if l.startswith("update geolocale set bounding_box_fixed")]
    assert len(updates) == 2, "the box across the date line is left out"
    assert updates[0] == ("update geolocale set bounding_box_fixed='14.170000, 35.990000, 14.360000, 36.090000' "
                          "where georank='adm1' and is_valid=1 and parent='Malta' and binary name = binary 'Għawdex';")
    assert "Fiji: Eastern" in sql and "date line" in sql
    assert "-- Rollback" in sql and "place_adm1_box_bak_20261207 b on b.id=g.id set g.bounding_box_fixed=b.bounding_box_fixed" in sql
    assert tool.sql({"Malta": {"O'Test": (1.0, 2.0, 3.0, 4.0)}}, "20261207", margin=0).count("'O''Test'") == 1


def test_nothing_is_written_while_an_adm1_has_no_outline():
    def fetch(iso):
        return [feature("Central", {"type": "Polygon", "coordinates": square(177.9, -18.4, 178.8, -17.5)})] if iso == "FJI" else []
    sql, problems = tool.build(fetch, "20261207", countries=["Fiji"])
    assert sql is None
    assert any("Fiji" in p and "Rotuma" in p for p in problems), problems


if __name__ == "__main__":
    for name, test in sorted(globals().items()):
        if name.startswith("test_") and callable(test):
            test()
    print("ok")
