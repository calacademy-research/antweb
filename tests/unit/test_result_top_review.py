#!/usr/bin/env python3
"""A visitor's review of the result views on staging (22 Dec 2026), fixed with the one top part of all views.

R1 how a view shows things (one, imagesFrom, fourth, imgView, the field guide's options) never goes back to the
   search form; R2 ticking a species does not move the rows (the tool buttons keep their labels, the count of ticks
   stands in the controls row); R3 the field guide's caste note names the caste pictured; R4 "Sorted by name";
R5 a search cut at its limit says so plainly at the end of the count line; R6 the answer to too many searches at
   once has the top part of a result view; R7 a capped download says "the first 5,000 of 5,007 specimen records".
This reads the sources; the Java rules are in ResultViewsTest, ResultCountsTest and FieldGuideCasteTest.
"""
import os
import re
import sys

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..")


def read(*parts):
    with open(os.path.join(ROOT, *parts), encoding="utf-8", errors="replace", newline="") as f:
        return f.read().replace("\r\n", "\n")


def code(page):
    return re.sub(r"<%--.*?--%>", "", page, flags=re.S)


SEARCH = ("src", "org", "calacademy", "antweb", "search")
BAR = ("web", "search", "compareImagesLink.jsp")
BY_TAXON = ("web", "search", "advancedSearchResultsByTaxon-body.jsp")
SPECIMENS = ("web", "search", "advancedSearchResults-body.jsp")
COMPARE = ("web", "search", "compareImages-body.jsp")


def test_r1_how_a_view_shows_things_does_not_go_back_to_the_form():
    links = read(*SEARCH, "SearchLinks.java")
    not_for_form = re.search(r"NOT_FOR_THE_FORM = Set\.of\(([^)]*)\)", links).group(1)
    for name in ("one", "imagesFrom", "fourth", "imgView"):
        assert '"%s"' % name in not_for_form, name + " goes back to the search form with Edit search"
    assert "FieldGuideOptions.PARAMS.contains(name)" in links   # fgNames, fgImaged, fgCaste
    # and an old link that carries one is not listed under "This search also has"
    form = read("web", "search", "filters-body.jsp")
    skip = form[form.index("var skip = {"):form.index("};", form.index("var skip = {"))]
    for name in ("one", "imagesFrom", "fourth", "imgView", "fgNames", "fgImaged", "fgCaste", "ticked", "allName", "allSearchType", "ciBack"):
        assert re.search(r"\b%s: 1" % name, skip), name + " would be kept as part of the next search"


if __name__ == "__main__":
    failed = 0
    for name, fn in sorted(globals().items()):
        if name.startswith("test_") and callable(fn):
            try:
                fn()
                print("ok  ", name)
            except (AssertionError, FileNotFoundError, ValueError, AttributeError) as e:
                failed += 1
                print("FAIL", name, "-", e)
    sys.exit(1 if failed else 0)
