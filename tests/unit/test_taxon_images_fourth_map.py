#!/usr/bin/env python3
"""A taxon's Images tab (images.do) has the choice of the fourth image that a place's Images tab has (D-524).

Brian Fisher, 26 Dec 2026, from the images page of Eburopone: Label, Map of specimen, and Map of species on a genus page
or Map of genus on a subfamily page; a species page, whose rows are specimens, has Label and Map of specimen. One switch
(common/fourthImageSwitch.jsp) and one script of the small maps (common/rowMaps.jsp) for both kinds of page. This reads
the sources; the logic is in ImageRowMapsTest, the pages in tests/e2e/test_compare_images.py.
"""
import os
import re
import sys

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..")


def read(*parts):
    with open(os.path.join(ROOT, *parts), encoding="utf-8", errors="replace", newline="") as f:
        return f.read()


SWITCH = '<%@ include file="/common/fourthImageSwitch.jsp" %>'
MAPS = '<jsp:include page="/common/rowMaps.jsp" />'


def test_both_images_tabs_have_the_one_switch_and_the_one_script():
    for page in ("taxonChildImages.jsp", "taxonomicPageImages-body.jsp"):
        text = read("web", page)
        assert text.count(SWITCH) == 1 and text.count(MAPS) == 1, page
        assert 'id="fourth_image"' not in text and 'id="row_maps_data"' not in text, page + " has a copy of its own"
        assert text.count('<p id="row_maps_notice"') == 1, page + ": the line for maps not shown"
        assert text.index(SWITCH) < text.index("taxonChildImageSet.jsp\" %>") < text.index(MAPS), page


def test_the_taxon_page_offers_the_choice_by_its_rows():
    page = read("web", "taxonChildImages.jsp")
    before = page.split(SWITCH)[0][-900:]
    assert "ImageRowMaps.rowsOf(taxon.getRank())" in before and "if (fourthRows != null)" in before
    assert "ImageRowMaps.shownOnTaxon(" in before
    switch = read("web", "common", "fourthImageSwitch.jsp")
    assert re.search(r'<% if \(ImageRowMaps\.mapLabel\(fourthRows\) != null\) \{ %><a id="fourth_map"', switch), \
        "the specimens of a species have no Map of species"


def test_the_action_reads_the_maps_only_for_the_images_tab():
    action = read("src", "org", "calacademy", "antweb", "BrowseAction.java")
    assert re.search(r'if \("images"\.equals\(cacheType\)[^\n]*setRowMaps\(', action)
    body = action.split("private static void setRowMaps(")[1].split("\n    }\n")[0]
    assert body.index("LABEL.equals(kind)) return;") < body.index("ImageRowMaps.loadSpecimens("), "no query for the label"
    assert body.count("ImageRowMaps.loadTaxon(") == 1 and "if (condition == null) return;" in body


def test_a_specimens_row_has_the_map_of_the_specimen_only():
    cell = read("web", "taxonChildImageSet.jsp")
    m = re.search(r"boolean rowMap = (.*?);", cell, re.S)
    assert m and "!isSpecimen ||" in m.group(1) and "ImageRowMaps.SPECIMEN.equals(" in m.group(1), m and m.group(1)


def test_without_a_place_the_words_do_not_say_here():
    maps = read("web", "common", "rowMaps.jsp")
    assert 'request.getAttribute("rowMapsAnywhere") == null' in maps and "'No georeferenced specimens'" in maps
    assert '"in all of AntWeb" : "here"' in read("web", "taxonChildImages.jsp")


def test_maps_of_all_of_antweb_are_limited_and_bigger_map_shows_the_same():
    """Review of #547: without a place the query reads every specimen of the taxon; and on a museum's or a project's page
    the small maps are of all of AntWeb, so Bigger map does not name the museum or project."""
    action = read("src", "org", "calacademy", "antweb", "BrowseAction.java")
    body = action.split("private static void setRowMaps(")[1].split("\n    }\n")[0]
    assert "HttpUtil.isBot(request) || !s_rowMapsLimiter.tryAcquire()" in body
    assert re.search(r"finally \{\s*if \(place == null\) s_rowMapsLimiter\.release\(\);", body)
    page = read("web", "taxonChildImages.jsp")
    assert 'id="row_maps_busy"' in page, "the page says why there is no map"
    # second review, 27 Dec 2026: a museum's or project's page shows maps of all of AntWeb: it says so; and the codes
    # of every specimen of a species are not looked up for robots
    assert 'id="row_maps_anywhere"' in page and "Project.ALLANTWEBANTS.equals(overview.getName())" in page
    assert body.index("HttpUtil.isBot(request)) {") < body.index("loadSpecimens(")
    cell = read("web", "taxonChildImageSet.jsp")
    assert 'request.getAttribute("rowMapsAnywhere") != null ? "" : "&" + overview.getParams()' in cell


def test_the_flow_document_describes_it():
    doc = read("docs", "flows", "taxon-pages.md")
    assert "fourth=map" in doc and "fourth=specimen" in doc and "ImageRowMaps.loadTaxon" in doc


if __name__ == "__main__":
    failed = 0
    for name, fn in sorted(globals().items()):
        if name.startswith("test_") and callable(fn):
            try:
                fn()
                print("ok  ", name)
            except (AssertionError, FileNotFoundError, IndexError, ValueError) as e:
                failed += 1
                print("FAIL", name, "-", e)
    sys.exit(1 if failed else 0)
