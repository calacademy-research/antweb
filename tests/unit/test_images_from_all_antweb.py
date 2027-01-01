#!/usr/bin/env python3
"""Compare images and View images: "Images from: All AntWeb | This search only" and "One per species".

Brian Fisher, 2026-12-22, from the place page of Mayotte: "if you are trying to ID a species known from Mayotte you
would want to see all images for those species ... that should be the default", and of View images: "what if I just
want one of each species?". The species are those the search finds; with a place among the criteria their images
come from all of AntWeb unless the address says imagesFrom=search; View images shows one specimen per species with
one=1 (the place page's link). This reads the sources for the controls, the words and the address parameters; the
selection is in CompareImagesTest, the pages in tests/e2e/test_compare_images.py and test_browser.py.
"""
import os
import re
import sys

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..")


def read(*parts):
    with open(os.path.join(ROOT, *parts), encoding="utf-8", errors="replace", newline="") as f:
        return f.read().replace("\r\n", "\n")


PAGE = ("web", "search", "compareImages-body.jsp")


def test_the_switch_and_its_words():
    page = read(*PAGE)
    m = re.search(r'<div class="ci_group" id="ci_from"[^>]*>(.*?)</div>', page, re.S)
    assert m, "no Images from group among the controls"
    group = m.group(1)
    # "From: This search | All of AntWeb" (wording review, 22 Dec 2026; was "Images from: All AntWeb | This search only")
    assert ">From<" in group
    assert re.search(r'<button type="button" id="ci_from_all" data-from="all"[^>]*>All of AntWeb</button>', group)
    assert re.search(r'<button type="button" id="ci_from_search" data-from="search"[^>]*>This search</button>', group)
    assert group.index('id="ci_from_search"') < group.index('id="ci_from_all"')
    # inside the controls, which wrap at phone width
    controls = page[page.index('<div id="ci_controls" class="result_controls">'):page.index('<p class="ci_help">')]
    assert 'id="ci_from"' in controls
    # the row of controls of every result view wraps (resultTop.jsp, 22 Dec 2026)
    assert re.search(r"\.result_controls \{[^}]*flex-wrap:wrap", read("web", "search", "resultTop.jsp"))


def test_the_switch_is_shown_only_when_the_page_says_where_images_come_from():
    page = read(*PAGE)
    assert re.search(r'id="ci_from"[^>]*style="display:none"', page), "hidden until the data names imagesFrom"
    assert "if (data.imagesFrom) fromSwitch();" in page


def test_the_choice_is_kept_in_the_address_default_all():
    page = read(*PAGE)
    fn = page[page.index("function fromSwitch()"):page.index("function fromSwitch()") + 2500]
    # (View images of all specimens, where This search is the default, writes either choice: imagesFromExplicit)
    assert "if (mine === 'search' || data.imagesFromExplicit) q += (q ? '&' : '?') + 'imagesFrom=' + mine;" in fn
    # All AntWeb is the default: its address names no imagesFrom
    assert re.search(r"replace\(/\(\[\?&\]\)\(imagesFrom\|page\)=\[\^&\]\*/g", fn), "the old choice and the page are taken out of the address"
    assert "location.hash" in fn, "the view, caste and size after # are kept"
    action = read("src", "org", "calacademy", "antweb", "search", "SearchAction.java")
    assert 'request.getParameter(CompareImages.IMAGES_FROM)' in action
    java = read("src", "org", "calacademy", "antweb", "search", "CompareImages.java")
    assert 'IMAGES_FROM = "imagesFrom"' in java


def test_a_line_under_the_heading_says_which():
    """Since 22 Dec 2026 not a line of its own: in the tooltips of the switch and in Tips."""
    page = read(*PAGE)
    assert '<p id="ci_from_line" class="ci_help" hidden></p>' in page
    tips = page[page.index('<details id="ci_tips"'):page.index("</details>")]
    assert 'id="ci_from_line"' in tips
    assert 'title="Images from all of AntWeb; a specimen this search finds is marked &quot;in this search&quot;."' in page
    # wording review, 22 Dec 2026 (was "Species of this search; images from all of AntWeb.")
    assert "'Images from all of AntWeb; a specimen this search finds is marked \"in this search\".'" in page
    assert "'Images of the specimens this search finds.'" in page


def test_specimens_of_the_search_are_marked():
    page = read(*PAGE)
    assert "ci_insearch" in page and "'in this search'" in page
    assert "sp.inSearch" in page


def test_the_chooser_does_not_count_all_antweb_as_the_search():
    page = read(*PAGE)
    chooser = page[page.index("function chooserPage()"):page.index("if (data.bySpecimen && data.truncated)")]
    assert "data.imagesFrom === 'all'" in chooser
    # the button to View images names no number of its own count (ResultCounts.viewAll, from the page's data)
    assert "data.viewAllLabel || 'View all images'" in chooser


def test_images_are_widened_by_one_more_query_and_maps_are_not():
    src = read("src", "org", "calacademy", "antweb", "search", "AdvancedSearch.java")
    images = src[src.index("private CompareImages images("):src.index("/** Of these codes, the specimens a curator picked")]
    # a place among the criteria, or the list of names the view was opened from (D-747)
    assert "boolean scoped = hasPlaceCriteria() || listed != null;" in images
    assert "CompareImages.imagesFromAll(imagesFrom, scoped)" in images
    assert "CompareImages.widenNames(" in images and "compare.setInSearch(" in images
    # View images without One per species stays the specimens of the search
    assert "boolean widen = " in images and "(!view || one)" in images
    # (unless All of AntWeb is chosen there, imagesFrom=all, or the search has no imaged specimen: ViewImagesFromAllTest)
    assert "boolean widenAll = false;" in images and "if (widenAll) {" in images
    # the maps of View images read the page's own specimens and species, as before
    assert "points(stmt, compare, pagedFrom(pageWhere), pageWhere);" in images


def test_the_tool_bar_keeps_the_choice_between_views():
    links = read("src", "org", "calacademy", "antweb", "search", "SearchLinks.java")
    view_params = re.search(r"VIEW_PARAMS = Set\.of\(([^)]*)\)", links).group(1)
    assert '"imagesFrom"' not in view_params, "the choice goes with the search from Compare images to View images"


def test_flow_doc_describes_it():
    doc = read("docs", "flows", "search.md")
    assert "imagesFrom=search" in doc and "All AntWeb" in doc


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
