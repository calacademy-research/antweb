#!/usr/bin/env python3
"""The review fixes of 2026-12-21 were made on nine branches and combined on fix/review-batch-2026-12-21. Where two
branches changed the same page, this checks that both changes are there and agree (source checks; the browser tests
are in tests/e2e/test_browser.py).

Run: python3 tests/unit/test_review_batch_combined.py   (also in .github/workflows/tests.yaml)
"""
import os
import re
import sys

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..")


def read(path):
    with open(os.path.join(ROOT, path), encoding="utf-8", errors="replace", newline="") as f:
        return f.read()


def test_image_filters_keep_each_other_and_start_at_page_one():
    """Images tab: the shot (imgView=) and the caste (caste=) are in the address, the names are paged (imgPage=).
    Every filter link is the page's own address without its own parameter, so it keeps the others; a new caste or
    choice of names starts at the first page; a new shot keeps the page (the names are the same for every shot,
    second review of 2026-12-21); the pager keeps every filter."""
    shot = read("web/common/imageViewsDisplay.jsp")
    assert 'String imgViewTarget = HttpUtil.getTargetMinusParam(request, "imgView");' in shot
    assert '<div class="left">Shot:</div>' in shot and 'id="which_view"' in shot and "View:</div>" not in shot
    assert shot.count("imgViewTarget + \"&imgView=") == 4
    caste = read("web/common/casteViewsDisplay.jsp")
    assert 'HttpUtil.getTargetMinusParam(HttpUtil.getTargetMinusParam(request, "caste"), "imgPage")' in caste
    assert 'id="caste_label"' in caste and 'id="caste_help"' in caste
    names = read("web/common/statusesDisplay.jsp")
    assert 'HttpUtil.removeParam(sdTarget, "imgPage")' in names and 'id="names_label"' in names
    assert 'HttpUtil.getTargetMinusParam(subgeneraTarget, "imgPage")' in read("web/common/subgeneraDisplay.jsp")
    images = read("web/taxonChildImages.jsp")
    assert 'String imagesPagerBase = HttpUtil.getTargetMinusParam(request, "imgPage");' in images, "the pager does not keep the filters of the address"
    assert images.count('HttpUtil.getTargetMinusParam(HttpUtil.getTargetMinusParam(request, ImagesAnywhere.PLACE_ONLY), "imgPage")') == 2
    # the shot and the caste are read from the address only
    assert "PageScope.shot(request.getParameter(PageScope.IMG_VIEW))" in images


def test_one_way_to_reverse_a_list():
    """browse.do and the place lists share taxonReportBody.jsp: one parameter (orderDir=rev) and one helper (ListSort)."""
    rows = read("web/taxonReportBody.jsp")
    assert "ListSort.apply(children, orderDir)" in rows and "orderRev" not in rows
    assert 'HttpUtil.removeParam(HttpUtil.removeParam(thisTarget, "orderBy"), "orderDir")' in rows
    assert "orderRev" not in read("src/org/calacademy/antweb/TaxonPages.java")
    assert "sorted_up" not in read("web/common/antweb.css")
    assert 'id="list_filter_box"' in rows and 'id="list-icon-key"' in rows, "the filter box or the key of the row icons is gone"
    assert '"Images (all names)"' in rows


def test_the_no_image_line_names_the_caste_and_lists_every_name():
    src = read("web/unImagedTaxa.jsp")
    assert '<details id=\\"unimaged_names\\"' in src and "PageScope.noImageHeading(" in src
    assert "ImagesAnywhere.isImaged(thisChild, ruleImaged)" in src and "unImagedCount > 50" not in src


def test_the_map_page_takes_its_taxon_from_the_request():
    action = read("src/org/calacademy/antweb/BigMapAction.java")
    assert 'Taxon mapTaxon = Utility.notBlank(taxonName) ? (Taxon) session.getAttribute("taxon")' not in action
    assert 'request.getAttribute("mapTaxon") instanceof Taxon ? (Taxon) request.getAttribute("mapTaxon") : null' in action
    assert "TaxonPages.MAP_TOO_LARGE" in action and 'request.setAttribute("mapTitle", title)' in action


def test_map_call_arguments_do_not_collide():
    """A search's map of localities adds the counts of each popup, a taxon's map of specimens the popup details and
    the legend's rank: two more arguments each, to two different functions, never both."""
    src = read("src/org/calacademy/antweb/Map.java")
    assert "if (isMapLocalities() && !isLocality && !isCollection && localityCounts != null) theString.append(localityCountArrays());" in src
    assert "if (pointDetails != null && legendBy != null && !isLocality && !isCollection && !isMapLocalities()) {" in src


def test_search_box_sends_a_pasted_code_list_before_anything_else():
    """Two or more specimen codes pasted into the search box go to the code-list search (search/searchForm.js) before
    the box looks at its suggestions or sends the text to description.do (the Enter rules of the same day)."""
    js = read("web/search/smartBox.js")
    submit = js[js.index('form.addEventListener("submit"'):]
    code_list = submit.index("window.AntwebSearchForm.codeListUrl(q, app)")
    assert code_list < submit.index("var it = (lastQ === q || active >= 0) ? pick() : null;")
    assert "if (codeList && active < 0) { e.preventDefault(); window.location.href = codeList; return; }" in submit
    assert "fetchSuggest(q).then(function () {\n                var it = pick();" not in submit, "Enter still opens the first suggestion"
    bar = read("web/common/searchBar.jsp")
    assert bar.index("/search/searchForm.js") < bar.index("/search/smartBox.js"), "searchForm.js must load before smartBox.js"


def test_places_of_every_kind_link_their_specimens_with_a_filter_the_search_reads():
    notes = read("src/org/calacademy/antweb/PlaceTaxonNotes.java")
    body = notes[notes.index("public static String specimenSearchCriteria(Overview overview)"):notes.index("public static String allSpecimensUrl(")]
    for field in ('"museumCode="', '"country="', '"bioregion="', '"region="', '"subregion="', '"project="'):
        assert field in body, field
    search = read("src/org/calacademy/antweb/search/AdvancedSearch.java")
    assert "public static String regionCondition(String region, String subregion)" in search
    assert "public static String projectCondition(String project)" in search


TESTS = [v for k, v in sorted(globals().items()) if k.startswith("test_") and callable(v)]

if __name__ == "__main__":
    failed = 0
    for t in TESTS:
        try:
            t()
            print("ok  ", t.__name__)
        except AssertionError as e:
            failed += 1
            print("FAIL", t.__name__, "-", e)
    sys.exit(1 if failed else 0)
