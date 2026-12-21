#!/usr/bin/env python3
"""Second round of the review of 2026-12-21 (the review team on staging, pull request 508): the blocking and
confusing findings B1 to B3 and C1 to C12. Each test names its finding.

These tests read the sources. Run: python3 tests/unit/test_review_round_two.py
"""
import os
import re
import sys

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))


def read(rel):
    with open(os.path.join(ROOT, rel), encoding="utf-8", newline="") as f:
        return f.read().replace("\r\n", "\n")   # some sources have Windows line ends


def method(src, signature):
    """The text of a Java method from its signature to the next javadoc or method at the same indent."""
    start = src.index(signature)
    end = re.search(r"\n    (/\*\*|public |private |protected |static )", src[start + len(signature):])
    return src[start:start + len(signature) + end.start()] if end else src[start:]


def test_b1_one_species_without_a_page_does_not_fail_the_field_guide():
    """B1: the field guide of Genus is Camponotus (2,411 species) answered a bare "The field guide could not be made"
    every time: one species of the first 200 whose name has no single taxon row (TaxonDb.getFullTaxon throws for none
    and for two) failed all of them. Such a species is left out; the others are shown."""
    body = method(read("src/org/calacademy/antweb/search/FieldGuideResultsAction.java"), "public static ArrayList<Taxon> speciesTaxa(")
    loop = body[body.index("for (String[] row : species)"):]
    assert re.search(r"try \{\s*taxon = taxonDb\.getFullTaxon\(", loop), "getFullTaxon is not tried per species"
    assert re.search(r"catch \(AntwebException \w+\) \{[^}]*continue;", loop, re.S), "a species without a single taxon row still fails the guide"


def test_b1_a_failed_field_guide_keeps_the_tool_bar():
    """B1: should it fail all the same, the answer is the field guide page (tool bar, Searched line, Edit search) with
    the reason, not a bare message page."""
    action = read("src/org/calacademy/antweb/search/SearchAction.java")
    guide = method(action, "private ActionForward doFieldGuide(")
    assert "HttpUtil.sendMessage(" not in guide, "the failure is still a bare message page"
    assert 'request.setAttribute("fieldGuideFailed"' in guide
    page = read("web/search/fieldGuide-body.jsp")
    assert 'request.getAttribute("fieldGuideFailed")' in page and 'id="field_guide_failed"' in page
    assert "FIELD_GUIDE_FAILED" in action and "could not be made" in action


def test_b3_the_not_found_page_of_the_header_box_offers_close_names():
    """B3: "Madagscar" and Enter said only "Nothing in AntWeb matches Madagscar." The not-found answer of the box
    (SmartSearch) adds "Did you mean ...?" (DidYouMean, which uses the place check of the search page)."""
    smart = read("src/org/calacademy/antweb/search/SmartSearch.java")
    empty = smart[smart.index("if (s.isEmpty())"):]
    assert "DidYouMean.html(" in empty[:empty.index("request.setAttribute(")], "no close names on the not-found page"
    mean = read("src/org/calacademy/antweb/search/DidYouMean.java")
    assert "PlaceCheck.nearest(" in mean and "PlaceCheck.distance(" in mean, "the place check of filters.do is not reused"


def test_c1_the_comparison_tool_has_one_name():
    """C1: the link "Compare side by side" (taxon pages) opened a page headed "Compare images side by side" whose
    tool bar button and tab said "Compare images". One name in all three: Compare images."""
    tools = read("web/common/pageToolLinks.jsp")
    assert 'id="taxon_compare_species"' in tools and ">Compare images</a>" in tools and ">Compare side by side<" not in tools
    assert '"Compare images - AntWeb"' in read("web/search/compareImages.jsp")
    body = read("web/search/compareImages-body.jsp")
    assert '"View images" : "Compare images" %></h1>' in body
    for page in ("web/common/pageToolLinks.jsp", "web/search/compareImages.jsp"):
        assert "Compare images side by side" not in read(page), page
    assert "<h1>" not in [l for l in body.split("\n") if "side by side" in l and "<h1>" in l], "the heading still says side by side"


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
