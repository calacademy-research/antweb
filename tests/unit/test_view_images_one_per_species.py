#!/usr/bin/env python3
"""View images of a search: "One per species" (Brian Fisher, 2026-12-22: "what if I just want one of each species?").

Each species shows one specimen (the curator's pick, else the one AntWeb suggests; a minor worker where there is one)
instead of every imaged specimen of the search. Since later the same day it is the default of View images, with the
switch "Show: One per species | All specimens" (#ci_show; address one=0 for all specimens, one=1 still one per
species: tests/unit/test_view_images_default.py); Compare images has the same switch since 22 Dec 2026 (was #ci_one).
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
    return page[page.index("function bySpecimenPage()"):page.index("// The species compared are named by the notice")]


def test_the_same_words_on_both_pages():
    page = read(*PAGE)
    # one switch for both pages since 22 Dec 2026: Compare images' lone button #ci_one is gone
    assert 'id="ci_one"' not in page and page.count(">One per taxon</button>") == 1
    # View images says the same words in its switch (2026-12-22: a two-choice switch, one per species the default)
    assert re.search(r'<button type="button" id="ci_show_one"[^>]*>One per taxon</button>', page)
    view = by_specimen(page)
    assert "data.fromList === false" in view and "getElementById('ci_show')" in view


def test_the_choice_is_the_address_parameter_one():
    view = by_specimen(read(*PAGE))
    assert re.search(r"replace\(/\(\[\?&\]\)\(one\|page\)=\[\^&\]\*/g", view), "a new choice starts at the first page"
    action = read("src", "org", "calacademy", "antweb", "search", "SearchAction.java")
    assert "request.getParameter(CompareImages.ONE)" in action
    java = read("src", "org", "calacademy", "antweb", "search", "CompareImages.java")
    assert 'ONE = "one"' in java
    assert 'return "1".equals(' in java[java.index("public static boolean isOne("):][:200]
    assert 'return "0".equals(' in java[java.index("public static boolean isAll("):][:200]


def test_the_summary_says_which():
    view = by_specimen(read(*PAGE))
    # the count line of the page's data (ResultCounts.viewImages, 22 Dec 2026)
    assert "line.textContent = data.countLine || '';" in view
    counts = read("src", "org", "calacademy", "antweb", "search", "ResultCounts.java")
    assert 'parts.add(TaxonWords.taxa(species) + " with images" + (fromAll ? FROM_ALL : ""));' in counts and "parts.add(onePerTaxon(caste));" in counts   # "specimen" for every caste (D-699; ResultCountsTest)
    assert 'casteNoun(caste, 1) + " with images", casteNoun(caste, 2) + " with images"' in counts, "every specimen: N specimens, as before"


def test_place_pages_open_view_images_one_per_species():
    heading = read("web", "common", "overviewHeading.jsp")
    # one per species is the default of View images since 2026-12-22: the link names no one=
    assert re.search(r'id="place_view_images"[^>]*ohSearch \+ "&output=viewImages" \+ ohNames\)', heading)
    # the tool bar adds one= only when the address carries a choice (SearchLinks.keptOne)
    bar = read("web", "search", "compareImagesLink.jsp")
    assert "&amp;one=" not in bar and "SearchLinks.keptOne(" in bar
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
    assert "'ci_insearch', 'in this search'" in view


def test_flow_doc_describes_it():
    doc = read("docs", "flows", "search.md")
    assert "one=1" in doc and "One per species" in doc
    places = read("docs", "flows", "places.md")
    assert "one specimen per species" in places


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
