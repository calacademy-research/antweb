#!/usr/bin/env python3
"""The result views of an advanced search (Brian Fisher and the reviewers, 2026-12-21): the specimen list, the species
list, View images, the map, Compare images and the field guide of a search are views of ONE search. Each has the same
tool bar, says what was searched, and takes the search from the address, never from the session's last result.

These tests read the sources. Run: python3 tests/unit/test_result_views.py
"""
import os
import re
import sys

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))


def read(rel):
    with open(os.path.join(ROOT, rel), encoding="utf-8", newline="") as f:
        return f.read()


BAR = "web/search/compareImagesLink.jsp"
INCLUDE = '<%@ include file="/search/compareImagesLink.jsp" %>'


def test_every_result_view_has_the_tool_bar():
    """Item 1: View images, the Compare chooser and comparison (one JSP), the map of a search and the field guide of a
    search had no tool bar; the map had only a Back link."""
    for body in ("web/search/advancedSearchResults-body.jsp", "web/search/advancedSearchResultsByTaxon-body.jsp",
                 "web/search/compareImages-body.jsp", "web/dynamicMap-body.jsp", "web/search/fieldGuide-body.jsp"):
        assert INCLUDE in read(body), body + ": no tool bar"


def test_the_map_of_a_search_needs_no_back_link():
    src = read("web/dynamicMap-body.jsp")
    branch = src[src.index("} else if (isSearch) {"):src.index("} else if (isSpecimen) {")]
    assert "history.back" not in branch, "the map of a search still relies on the browser's Back"
    assert INCLUDE in branch


def test_the_tool_bar_marks_the_view_shown_and_keeps_the_sort():
    src = read(BAR)
    assert "SearchLinks.baseQuery(" in src, "the bar's links are not built by SearchLinks"
    assert "sortBy|sortOrder" not in src, "the bar drops the sort"
    for view in ("list", "species", "viewImages", "map", "compareImages", "fieldGuide"):
        assert '"%s".equals(ciCurrent)' % view in src, view + " is never marked as the view shown"
    java = read("src/org/calacademy/antweb/search/SearchLinks.java")
    assert '"sortBy"' not in java.split("VIEW_PARAMS")[1].split(";")[0], "sortBy is treated as belonging to one view"


TESTS = [v for k, v in sorted(globals().items()) if k.startswith("test_") and callable(v)]

if __name__ == "__main__":
    failed = 0
    for t in TESTS:
        try:
            t()
            print("ok  ", t.__name__)
        except Exception as e:   # a missing file is a failure too
            failed += 1
            print("FAIL", t.__name__, "-", e)
    sys.exit(1 if failed else 0)
