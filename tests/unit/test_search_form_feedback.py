#!/usr/bin/env python3
"""Two reports of a curator (Michele Esposito, CAS, 22 Dec 2026) about the search form.

1. "There is no Feedback button on the Advanced Search page." The Feedback pill (web/common/feedbackButton.jsp) was
   only on the result views (search/searchSummary.jsp). It is now also at the right end of the heading row of the
   search page (filters.do), of the classic form (advSearch.do) and of the page of matches of the search box
   (search/smartResults-body.jsp), once on each page and never inside another form (its dialog has a form of its own).
2. "Under Collecting there is no place to add a collection code." The search page had no collection code field at all
   (only the classic form, in its list boxes). The Collecting box now has a Collection code row after Collector, with
   the classic form's parameters (collectionCode, collectionCodeSearchType: equals or contains); the classic form's
   Collection Information section points to its Collection code box. A list of codes of a search opened again by Edit
   search goes into a one-line field with commas (a text field drops line breaks: two codes became one).

This reads the sources. The pages are tested in tests/e2e/test_browser.py
(test_search_forms_have_the_feedback_button, test_collection_code_in_the_collecting_box).
"""
import os
import re
import sys

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..")
PILL = '<%@ include file="/common/feedbackButton.jsp" %>'
FILTERS = ("web", "search", "filters-body.jsp")
CLASSIC = ("web", "search", "advancedSearch-body.jsp")
SMART = ("web", "search", "smartResults-body.jsp")


def read(*parts):
    with open(os.path.join(ROOT, *parts), encoding="utf-8", errors="replace", newline="") as f:
        return f.read().replace("\r\n", "\n")


def code(*parts):
    """A JSP without its comments."""
    return re.sub(r"<%--.*?--%>", "", read(*parts), flags=re.S)


def test_01_the_search_page_has_the_feedback_button_once_in_its_heading_row():
    page = code(*FILTERS)
    assert page.count(PILL) == 1, "filters-body.jsp does not include the Feedback button exactly once"
    row = page[page.index('<div id="af_heading_row"'):page.index('<p class="af_intro">')]
    assert "<h1>Search AntWeb</h1>" in row and PILL in row and row.index("<h1>") < row.index(PILL)
    assert page.index(PILL) < page.index('<form id="af_form"'), "the button's dialog would be a form inside the search form"


def test_02_the_classic_form_has_it_once_and_outside_the_search_form():
    page = code(*CLASSIC)
    assert page.count(PILL) == 1, "advancedSearch-body.jsp does not include the Feedback button exactly once"
    form = page.index('<html:form method="GET" action="advancedSearch">')
    at = page.index(PILL)
    # between the Basic Search box and the form whose first row is the heading "Advanced Search"
    assert page.index('<div id="basic_search">') < at < form, "the Feedback button is not just before the search form"
    assert page.rindex("</html:form>", 0, at) > page.rindex("<html:form", 0, at), "the Feedback button is inside a form"
    assert 'id="adv_feedback"' in page[at - 200:at]
    assert page.index("<h1>Advanced Search</h1>") > form


def test_03_the_matches_of_the_search_box_have_it_once():
    page = code(*SMART)
    assert page.count(PILL) == 1
    # floated to the right of the heading, just before the list (tests read the list up to its first closing div)
    row = page[page.index('<div id="smart_feedback" style="float:right;'):page.index('<p class="aw-smart-typed">')]
    assert PILL in row and row.index(PILL) < row.index('<div class="wide_left aw-smart-results">') < row.index("<h1>Search</h1>")


def test_03b_the_heading_of_the_matches_is_as_wide_as_its_word():
    """Run of #514, 23 Dec 2026: the heading "Search" was a box as wide as the page (976 px), so the button stood in
    the heading's box, not to the right of it as on the other two pages. The heading is as wide as its word; the
    button, floated right before the list, is then at the right end of the heading's row."""
    css = read("web", "search", "smartBox.css")
    assert re.search(r"\.aw-smart-results h1 \{\s*width: fit-content;\s*\}", css), "the heading of the matches page spans the row"
    # the page of a name not found keeps its heading as it is (it has no button)
    assert not re.search(r"\.aw-not-found h1 \{\s*width", css)


def test_04_no_page_gets_the_button_twice():
    """The form pages include nothing that brings the button itself (the Searched line of the result views), and the
    result views and the "no results" part include no form page."""
    for form in (FILTERS, CLASSIC, SMART):
        page = code(*form)
        for other in ("/search/searchSummary.jsp", "/search/resultTop.jsp", "/search/compareImagesLink.jsp", "/search/searchNoResults.jsp"):
            assert other not in page, "/".join(form) + " includes " + other
    web = os.path.join(ROOT, "web")
    direct = []
    for folder, _, files in os.walk(web):
        for name in files:
            if not name.endswith(".jsp"):
                continue
            rel = os.path.relpath(os.path.join(folder, name), web).replace(os.sep, "/")
            page = code("web", *rel.split("/"))
            if PILL in page:
                direct.append(rel)
            if rel not in ("search/filters.jsp", "search/advancedSearch.jsp", "search/smartResults.jsp"):
                for body in ("filters-body.jsp", "advancedSearch-body.jsp", "smartResults-body.jsp"):
                    assert "/search/" + body not in page, rel + " includes " + body
    # common/pageFeedback.jsp: the pill of taxon and specimen pages (23 Dec 2026), which include no search part
    # collection, locality and homonym pages (29 Dec 2026, D-743): the form alone, for "See something amiss? Let us know."
    # common/pageAmiss.jsp (29 Dec 2026): under the body of the pages of PageTools.FORM_BELOW, none of which holds the form
    # itself (tests/unit/test_page_tools.py, test_no_page_has_two_forms)
    assert sorted(direct) == ["collection-body.jsp", "common/pageAmiss.jsp", "common/pageFeedback.jsp", "homonymPage-body.jsp", "locality-body.jsp", "search/advancedSearch-body.jsp", "search/filters-body.jsp",
                              "search/searchSummary.jsp", "search/smartResults-body.jsp"], direct


def test_05_the_collecting_box_has_a_collection_code_row():
    page = code(*FILTERS)
    start = page.index("<legend>Collecting</legend>")
    box = page[start:page.index("</fieldset>", start)]
    assert '<label for="af_ccode">Collection code</label>' in box, "no Collection code row in the Collecting box"
    assert box.index('name="collectedBy"') < box.index('name="collectionCode"') < box.index('name="dateCollected"'), "not after Collector"
    field = re.search(r'<input type="text" id="af_ccode" name="collectionCode" placeholder="([^"]*)">', box)
    assert field and field.group(1) == "e.g. BLF01234", "the field or its example is missing"
    match = re.search(r'<select name="collectionCodeSearchType"[^>]*>(.*?)</select>', box, re.S)
    assert match and re.findall(r'<option value="(\w+)"', match.group(1)) == ["equals", "contains"], "not the classic form's match types"


def test_06_one_field_of_each_name_is_sent():
    page = code(*FILTERS)
    assert len(re.findall(r'name="collectionCode"', page)) == 1
    assert len(re.findall(r'name="collectionCodeSearchType"', page)) == 1
    # the match type goes only with a code (empty fields are not sent)
    paired = page[page.index("var paired = {"):page.index("};", page.index("var paired = {"))]
    assert re.search(r"\bcollectionCode: 1\b", paired), "collectionCodeSearchType would be sent without a code"
    classic = code(*CLASSIC)
    assert len(re.findall(r'property="collectionCode"', classic)) == 1
    assert len(re.findall(r'property="collectionCodeSearchType"', classic)) == 1
    assert 'name="collectionCode"' not in classic


def test_07_the_classic_form_points_from_collection_information_to_its_box():
    page = code(*CLASSIC)
    start = page.index('<div id="coll"')
    section = page[start:page.index('<h3>Specimen Information:', start)]
    assert "Collection code:" in section, "Collection Information does not name the collection code"
    assert '<a id="adv_coll_code_link" href="#adv_list_collectionCode"' in section
    assert section.index("Collected by:") < section.index("Collection code:") < section.index("Date collected:")
    assert 'styleId="adv_list_collectionCode"' in page


def test_08_a_list_of_codes_opened_by_edit_search_stays_a_list():
    """A text field drops line breaks ("BLF01234\\nBLF01235" became BLF01234BLF01235): the codes of a list are joined
    with ", ", which the search reads as the same list (GenericSearch.searchEntries, CODE_PROPERTIES)."""
    page = code(*FILTERS)
    fill = page[page.index("function afPrefill("):page.index("return filled + kept.length;")]
    assert "var oneLineLists = {collectionCode: 1, localityCode: 1};" in fill
    assert 'if (el && el.type === "text" && oneLineLists[name]) v = v.trim().split(/\\s*[\\r\\n]+\\s*/).join(", ");' in fill
    java = read("src", "org", "calacademy", "antweb", "search", "GenericSearch.java")
    props = java[java.index("CODE_PROPERTIES ="):java.index(";", java.index("CODE_PROPERTIES ="))]
    assert "sp.collectioncode" in props and "sp.localitycode" in props, props
    # the intro no longer sends people to the classic form for collection codes
    assert "pasted lists of collection codes" not in page


if __name__ == "__main__":
    failed = 0
    for name, fn in sorted(globals().items()):
        if name.startswith("test_") and callable(fn):
            try:
                fn()
                print("ok  ", name)
            except Exception as e:  # noqa: BLE001
                failed += 1
                print("FAIL", name, "-", repr(e)[:300])
    sys.exit(1 if failed else 0)
