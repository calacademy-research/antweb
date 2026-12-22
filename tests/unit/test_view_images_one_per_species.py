#!/usr/bin/env python3
"""View images of a search: "One per species" (Brian Fisher, 2026-12-22: "what if I just want one of each species?").

The same button, with the same words, as Compare images has (#ci_one). On View images it is the address parameter
one=1: each species then shows one specimen (the curator's pick, else the one AntWeb suggests; a minor worker where
there is one) instead of every imaged specimen of the search; default off, on from a place page's View images link.
The summary says which ("One specimen per species" or "N specimens"), the list stays paged, and with a place among
the criteria the one specimen is the best of all AntWeb (the Images from switch). This reads the sources; the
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


def by_specimen(page):
    return page[page.index("function bySpecimenPage()"):page.index("// The line under the title names the species compared")]


def test_one_button_with_the_same_words_on_both_pages():
    page = read(*PAGE)
    assert page.count('id="ci_one"') == 1, "one button serves Compare images and View images"
    assert re.search(r'<button type="button" id="ci_one"[^>]*>One per species</button>', page)
    view = by_specimen(page)
    # View images hid the button with the other controls of a comparison; a search (not a pasted list) now keeps it
    assert "['ci_views', 'ci_castes', 'ci_zoom']" in view
    assert "data.fromList === false" in view and "getElementById('ci_one')" in view


def test_the_choice_is_the_address_parameter_one_default_off():
    view = by_specimen(read(*PAGE))
    assert "'one=1'" in view
    assert re.search(r"replace\(/\(\[\?&\]\)\(one\|page\)=\[\^&\]\*/g", view), "a new choice starts at the first page"
    assert "data.onePerSpecies ? 'true' : 'false'" in view
    action = read("src", "org", "calacademy", "antweb", "search", "SearchAction.java")
    assert "CompareImages.isOne(request.getParameter(CompareImages.ONE))" in action
    java = read("src", "org", "calacademy", "antweb", "search", "CompareImages.java")
    assert 'ONE = "one"' in java
    assert 'return "1".equals(' in java[java.index("public static boolean isOne("):][:200]


def test_the_summary_says_which():
    view = by_specimen(read(*PAGE))
    assert "'One specimen per species: '" in view
    assert "' species with images'" in view
    assert "(data.total === 1 ? ' specimen' : ' specimens') + ' with images'" in view, "every specimen: N specimens, as before"


def test_place_pages_open_view_images_one_per_species():
    heading = read("web", "common", "overviewHeading.jsp")
    assert re.search(r'id="place_view_images"[^>]*ohSearch \+ "&output=viewImages&one=1"', heading)
    # a search from the search page names no one=: the tool bar's View images does not add it
    bar = read("web", "search", "compareImagesLink.jsp")
    assert "one=1" not in bar
    links = read("src", "org", "calacademy", "antweb", "search", "SearchLinks.java")
    view_params = re.search(r"VIEW_PARAMS = Set\.of\(([^)]*)\)", links).group(1)
    assert '"one"' in view_params, "one belongs to View images, not to the search: the other views' links leave it out"


def test_a_large_search_stays_paged():
    src = read("src", "org", "calacademy", "antweb", "search", "AdvancedSearch.java")
    images = src[src.index("private CompareImages images("):src.index("/** Of these codes, the specimens a curator picked")]
    one = images[images.index("} else if (view && one) {"):images.index("} else if (view) {")]
    assert "CompareImages.page(names, p)" in one, "a page of species, MAX_SPECIMENS at a time"
    assert "CompareImages.onePerSpecies(" in one
    assert "CompareImages.MAX_CANDIDATES + 1" in one, "the candidates of a page are bounded"
    assert "compare.setOnePerSpecies(true)" in one
    # the page's images are then read for the chosen specimens only
    assert "sp.code in (\" + quoted(slice) + \")" in one
    # with a place the best of all AntWeb, else of the search
    assert "widen" in one


def test_rows_show_how_the_specimen_was_chosen():
    view = by_specimen(read(*PAGE))
    assert "'ci_picked', 'picked'" in view and "'ci_suggested', 'suggested'" in view
    assert "'ci_insearch', 'this search'" in view


def test_flow_doc_describes_it():
    doc = read("docs", "flows", "search.md")
    assert "one=1" in doc and "One per species" in doc
    places = read("docs", "flows", "places.md")
    assert "one=1" in places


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
