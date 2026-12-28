#!/usr/bin/env python3
"""The numbers over every map (Brian Fisher, 27 Dec 2026, D-719): one class counts and words them (MapCounts), every
large map shows them with the links to the same specimens (MapLinks), and a page explains them (mapCounts.do). Text
checks of the sources; the counting itself: MapCountsTest. Run: python3 tests/unit/test_map_counts.py"""
import os
import re

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..")


def read(path):
    with open(os.path.join(ROOT, path), encoding="utf-8") as f:
        return f.read()


def code(text):
    return re.sub(r"<%--.*?--%>|/\*.*?\*/|(?<!:)//[^\n]*", "", text, flags=re.S)


def test_a_collections_row_without_a_code_has_no_link():
    """An empty code as a criterion is no criterion: the link would open every specimen of the search."""
    page = open(os.path.join(ROOT, "web", "search", "placeRows-body.jsp"), encoding="utf-8").read()
    assert "String rowHref = row.code.isEmpty() ||" in page


def test_one_class_writes_the_line_of_every_map():
    """The genus map said 306 localities and the search map 333 for the same specimens: each counted by itself."""
    for path in ("src/org/calacademy/antweb/Map.java", "src/org/calacademy/antweb/TaxonPages.java",
                 "src/org/calacademy/antweb/search/ResultCounts.java", "src/org/calacademy/antweb/search/MapResultsAction.java"):
        text = code(read(path))
        assert "unique map point" not in text and "specimens at " not in text, path + " writes the numbers itself"
        assert re.search(r"[cC]ounts\.text\(|counted\.text\(|MapCounts\.of\(", text), path + " does not use MapCounts"


def test_a_map_with_its_line_has_the_links():
    for path in ("web/dynamicMap-body.jsp", "web/maps/googleMapInclude.jsp"):
        page = code(read(path))
        assert "MapCounts.html(" in page and "MapLinks.html(" in page and "MapLinks.withoutHref(" in page, path


def test_on_a_phone_the_links_are_buttons():
    css = read("web/common/responsive.css")
    rule = css[css.index("body #map_links a {"):]
    assert "border: 1px solid" in rule[:rule.index("}")] and "padding: 8px 10px" in rule[:rule.index("}")]
    before = css[:css.index("body #map_links a {")]
    assert before.rindex("@media (max-width: 760px)") > before.rindex("==== ") or "@media (max-width: 760px)" in before[-400:]


def test_the_list_of_genera_without_species_is_headed_specimens_and_the_ant_is_explained():
    page = read("web/taxonReportBody.jsp")
    assert '"nospecies".equals(request.getAttribute("heldOnly")) ? "Specimens" : "Species"' in page
    key = page[page.index('id="list-icon-key"'):page.index("<!--  Column Headings -->")]
    assert "yellow_ant.png" in key and "added from specimens collected here, not on the list" in key


def test_the_page_that_explains_them():
    page = read("web/documentation/mapCounts-body.jsp")
    for needed in ("Unique map points", "Recorded localities", "Specimens without coordinates", "AntWeb never merges them", "One code with different coordinates",
                   "One code used by several institutions", "Neither code nor name"):
        assert needed in page, needed
    assert '<action path="/mapCounts" forward="/documentation/mapCounts.jsp"/>' in read("WEB-INF/struts-config.xml")
    assert "/mapCounts.do" in read("src/org/calacademy/antweb/MapLinks.java")


def test_coordinates_none_is_a_criterion_of_every_view():
    search = read("src/org/calacademy/antweb/search/AdvancedSearch.java")
    where = search[search.index("buildWhere()"):]
    assert "if (withoutCoordinates) where.add(NO_COORDINATES);" in where
    for column in ("sp.decimal_latitude", "sp.decimal_longitude"):
        assert column + " is null" in search and column + " = 0" in search, "a missing " + column + " is null or 0 (BLOCK 39 counted only one of them)"
    # it is a criterion, not a setting of a view: the tool bar and Edit search keep it
    links = read("src/org/calacademy/antweb/search/SearchLinks.java")
    assert '"coordinates"' not in links
    assert "Only specimens without coordinates" in read("src/org/calacademy/antweb/search/AdvancedSearchAction.java")


def test_the_stored_maps_never_count_red_flagged_specimens():
    """Review of #552: the maps of places, museums and groups searched without a red flag option, which is "include", so
    the new line over them counted specimens their dots leave out (D-NUM-6)."""
    import pathlib
    src = (pathlib.Path(__file__).resolve().parents[2] / "src/org/calacademy/antweb/search/AdvancedSearchAction.java").read_text(encoding="utf-8")
    maps = src[src.index("public Map getGoogleMap(String country"):src.index("private Map withMarks(")]
    assert maps.count("new SearchParameters()") == 3
    assert maps.count("searchParameters.setRedFlagOption(org.calacademy.antweb.home.SpecimenDb.FLAG_EXCLUDE);") == 3


if __name__ == "__main__":
    for name, fn in sorted(globals().items()):
        if name.startswith("test_") and callable(fn):
            fn()
            print("ok", name)
