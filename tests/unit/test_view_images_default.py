#!/usr/bin/env python3
"""View images opens with one specimen per species (Brian Fisher, 2026-12-22: "should View images be one per species,
which I think is what most people want to see first, and then give the option for all specimens?").

The switch "Show: One per species | All specimens" stands among the controls of View images (#ci_show), in the style
of "Images from: All AntWeb | This search only"; Compare images keeps its own "One per species" button (#ci_one).
Address: no parameter is one per species, one=0 all specimens, one=1 (old links, a place page's link) one per
species. A search with one species, and a pasted list of codes, open with all specimens. The heading and the line
under it say which. This reads the sources; the rule is in CompareImagesTest, the pages in tests/e2e.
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


def test_the_switch_has_two_choices_in_the_style_of_images_from():
    page = read(*PAGE)
    m = re.search(r'<div class="ci_group" id="ci_show" role="group" aria-label="Show" style="display:none">'
                  r'<span class="ci_label">Show</span>'
                  r'<button type="button" id="ci_show_one" data-show="one" aria-pressed="false"[^>]*>One per taxon</button>'
                  r'<button type="button" id="ci_show_all" data-show="all" aria-pressed="false"[^>]*>All specimens</button></div>', page)
    assert m, "no Show switch with the words One per taxon | All specimens"
    # first among the controls, so it is seen without scrolling
    controls = page[page.index('<div id="ci_controls" class="result_controls">'):]
    assert controls.index('id="ci_show"') < controls.index('id="ci_views"')
    # Compare images has the same switch since 22 Dec 2026, in place of its lone button #ci_one
    assert 'id="ci_one"' not in page


def test_view_images_shows_the_switch_not_the_button():
    view = by_specimen(read(*PAGE))
    assert "data.oneOffered" in view and "getElementById('ci_show')" in view
    # the View and Caste switches of a comparison are not shown on View images; Zoom all to one part is (a curator
    # through Feedback, 22 Dec 2026: tests/unit/test_compare_images_feedback.py)
    assert "['ci_views', 'ci_castes'].forEach" in view
    assert "data.onePerSpecies ? 'one' : 'all'" in view, "the choice shown is the one the server made"


def test_the_address_says_one_0_for_all_specimens():
    view = by_specimen(read(*PAGE))
    assert "'one=' + (mine === 'one' ? '1' : '0')" in view
    assert re.search(r"replace\(/\(\[\?&\]\)\(one\|page\)=\[\^&\]\*/g", view), "a new choice starts at the first page"
    action = read("src", "org", "calacademy", "antweb", "search", "SearchAction.java")
    assert "search.viewImages(imagesPage, request.getParameter(CompareImages.ONE), imagesFrom)" in action
    java = read("src", "org", "calacademy", "antweb", "search", "CompareImages.java")
    assert "public static boolean showsOne(String param, boolean codeList, int imagedNames)" in java
    search = read("src", "org", "calacademy", "antweb", "search", "AdvancedSearch.java")
    assert "CompareImages.showsOne(oneParam, listMode, names.size())" in search
    assert "compare.setOneOffered(CompareImages.oneOffered(oneParam, listMode, " in search


def test_the_heading_and_the_line_say_which():
    page = read(*PAGE)
    # 22 Dec 2026: the heading is the view's name alone; the Show switch and the count line say which
    # ("13 species with images, one specimen each" / "13 species with images · 184 specimens with images")
    assert 'id="ci_mode"' not in page
    view = by_specimen(page)
    assert "line.textContent = data.countLine || '';" in view
    counts = read("src", "org", "calacademy", "antweb", "search", "ResultCounts.java")
    assert 'parts.add(TaxonWords.taxa(species) + " with images" + (fromAll ? FROM_ALL : ""));' in counts and "parts.add(onePerTaxon(caste));" in counts   # "specimen" when every caste is shown (D-699; ResultCountsTest)
    assert 'casteNoun(caste, 1) + " with images", casteNoun(caste, 2) + " with images"' in counts


def test_images_from_is_shown_whenever_the_search_has_a_place():
    search = read("src", "org", "calacademy", "antweb", "search", "AdvancedSearch.java")
    images = search[search.index("private CompareImages images("):search.index("/** Of these codes, the specimens a curator picked")]
    assert images.index("CompareImages.showsOne(") < images.index("compare.setImagesFrom(")
    # 22 Dec 2026 (a tester: one ticked species in Mayotte, no From and "0 specimens with images"): a search that
    # opens with all specimens has the switch too; before, only One per species had it
    assert "boolean scoped = hasPlaceCriteria() || listed != null;" in images   # or a list of names (D-747)
    assert "boolean offersFrom = scoped && !listMode;" in images
    # all specimens stay those of the search by default; All of AntWeb when chosen there or when the search has no
    # imaged specimen, for a number of names one query can list (ViewImagesFromAllTest)
    assert "widen = widen && one;" in images and "CompareImages.MAX_WIDEN_NAMES" in images


def test_tool_bar_and_tick_keys_keep_the_choice():
    bar = read("web", "search", "compareImagesLink.jsp")
    assert 'SearchLinks.keptOne(request.getParameter("one"))' in bar
    links = read("src", "org", "calacademy", "antweb", "search", "SearchLinks.java")
    assert '"one"' in re.search(r"VIEW_PARAMS = Set\.of\(([^)]*)\)", links).group(1)
    species = read("web", "search", "advancedSearchResultsByTaxon-body.jsp")
    assert "var key = tbTicksKey(location.search);" in species   # the key of the ticks is the tool bar's rule
    assert '"one"' in re.search(r"var VIEW = \[([^\]]*)\]", bar).group(1)


def test_place_pages_link_view_images_without_a_parameter():
    heading = read("web", "common", "overviewHeading.jsp")
    assert re.search(r'id="place_view_images"[^>]*ohSearch \+ "&output=viewImages" \+ ohNames\)', heading)


def test_flow_docs_describe_the_default():
    doc = read("docs", "flows", "search.md")
    assert "one=0" in doc and "All specimens" in doc and "#ci_show" in doc
    assert "one=0" in read("docs", "flows", "places.md") or "one per species by default" in read("docs", "flows", "places.md")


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
