#!/usr/bin/env python3
"""Fixes after the automatic review of pull request 508 (2026-12-21). Source checks; the pages themselves are
checked by tests/e2e/test_browser.py.

Run: python3 tests/unit/test_review_508_fixes.py   (also in .github/workflows/tests.yaml)
"""
import os
import re
import sys

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..")


def read(path):
    with open(os.path.join(ROOT, path), encoding="utf-8", errors="replace", newline="") as f:
        return f.read()


def test_comparison_pages_read_the_request_and_stand_a_taxon_without_children():
    """getComparison.do and mapComparison.do are BrowseAction: it gives taxon and showTaxon with the request, and the
    three pages read them there. A taxon without a list of children draws an empty page, not an error."""
    action = read("src/org/calacademy/antweb/BrowseAction.java")
    assert 'request.setAttribute("taxon", taxon);' in action and 'request.setAttribute("showTaxon", taxon);' in action
    for page in ("web/oneView-body.jsp", "web/mapComparison-body.jsp", "web/comparison-body.jsp"):
        src = read(page)
        for bean in ("taxon", "showTaxon"):
            assert re.search(r'<jsp:useBean id="%s" scope="request"' % bean, src), (page, bean)
    one = read("web/oneView-body.jsp")
    assert "if (theChildren == null) theChildren = new java.util.ArrayList();" in one
    assert one.index("if (theChildren == null)") < one.index("theChildren.iterator()")
    maps = read("web/mapComparison-body.jsp")
    assert "if (theChildren == null) theChildren = new java.util.ArrayList<Taxon>();" in maps
    assert maps.index("if (theChildren == null)") < maps.index("Taxon.sortTaxa(orderBy, theChildren)") < maps.index("theChildren.size()")
    assert "childrenList == null" in read("web/comparison-body.jsp")


def test_page_titles_are_escaped_once_by_the_layout():
    """The layouts escape the tiles title; the pages hand it over as plain text (escaping there too would show
    &amp;amp; in the browser tab)."""
    for layout in ("web/layouts/layout.jsp", "web/layouts/admLayout.jsp"):
        assert "<title><%= org.calacademy.antweb.util.Html.esc(layoutTitle == null" in read(layout), layout
    pages = {"web/search/smartResults.jsp": "smartResultsTitle", "web/search/advancedSearchResults.jsp": "resultsTitle",
             "web/search/advancedSearchResultsByTaxon.jsp": "resultsTitle", "web/search/compareImages.jsp": "resultsTitle",
             "web/search/fieldGuide.jsp": "resultsTitle", "web/dynamicMap.jsp": "titleString",
             "web/collection.jsp": "collectionTitle", "web/locality.jsp": "localityTitle"}
    for page, name in pages.items():
        src = read(page)
        assert 'beanName="antweb.default"' in src, page
        assert '<tiles:put name="title" value="<%%= %s %%>"' % name in src, page
        for line in src.splitlines():
            if re.search(r"\b%s\s*\+?=" % name, line):
                assert "esc(" not in line, (page, line.strip())
    links = read("src/org/calacademy/antweb/search/SearchLinks.java")
    title = links[links.index("public static String viewTitle("):]
    assert "esc(" not in title[:title.index("\n    }")]
    # the line under the heading is escaped where it is printed
    assert "Html.esc(ssText)" in read("web/search/searchSummary.jsp")


def test_map_page_and_its_body_agree_on_whose_map_it_is():
    check = 'request.getAttribute("map") instanceof Map'
    assert check in read("web/dynamicMap-body.jsp")
    assert 'request.getAttribute("map") instanceof org.calacademy.antweb.Map' in read("web/dynamicMap.jsp")


def test_shot_of_the_address_comes_before_the_remembered_one():
    """Pages without a Shot menu of their own: imgView= of the address decides when it is there, else the shot the
    visitor chose last (the cookie the Shot menu still writes)."""
    for page in ("web/specimenImages-body.jsp", "web/oneView-body.jsp", "web/specimenReport.jsp",
                 "web/search/advancedSearchResultsByTaxon-body.jsp"):
        src = read(page)
        assert 'if (request.getParameter("imgView") != null) use_thumb = org.calacademy.antweb.util.PageScope.shot(request.getParameter("imgView"));' in src, page
        assert src.index('request.getParameter("imgView") != null') < src.index("choice_is = use_thumb"), page
    assert "rememberThumbs('h')" in read("web/common/imageViewsDisplay.jsp")
    crlf = read("web/specimenImages-body.jsp")
    assert crlf.count("\n") == crlf.count("\r\n"), "specimenImages-body.jsp keeps CRLF on every line"


def test_edit_search_from_a_genus_list_reopens_as_genus_list():
    src = read("web/search/filters-body.jsp")
    assert 'var rankViews = {species: "speciesList", genus: "genusList"};' in src
    assert 'rankViews[values.resultRank] || "list"' in src
    assert 'name="output" value="genusList"' in src


def test_download_title_gives_the_cap_of_this_visitor():
    src = read("web/search/compareImagesLink.jsp")
    # 2026-12-22: the cap of this visitor from the one place the download itself reads it (VisitorLimits.downloadCap)
    assert "int ciCap = org.calacademy.antweb.util.VisitorLimits.downloadCap(org.calacademy.antweb.util.LoginMgr.isLoggedIn(request), org.calacademy.antweb.util.LoginMgr.isAdmin(request));" in src
    assert "int ciCap = org.calacademy.antweb.util.DownloadLimits.MAX_RECORDS;" not in src
    # one Download link since 22 Dec 2026 (the specimen records on every view): its title has the phrase
    assert "ResultCounts.downloadTitle(ciTotal, ciCap)" in src, "the link title is not written from the cap of this visitor"
    assert "ciOnList" not in src


def test_map_line_numbers_use_one_locale():
    src = read("src/org/calacademy/antweb/Map.java")
    body = src[src.index("public static String statsLine("):]
    body = body[:body.index("\n    }")]
    assert body.count("String.format(") == body.count("String.format(java.util.Locale.US, ") > 0
    assert "a value of 0 indicates that just run it without sorting" not in src


def test_images_of_names_imaged_elsewhere_do_not_stop_the_page():
    src = read("src/org/calacademy/antweb/TaxaPage.java")
    body = src[src.index("public void findAntImaged(Connection connection)"):src.index("public void findUnimaged(")]
    assert "throws SQLException" not in body.split("{")[0]
    assert "catch (SQLException | RuntimeException e)" in body and 's_log.warn("findAntImaged()' in body
    assert src.count("\n") == src.count("\r\n"), "TaxaPage.java keeps CRLF on every line"


def test_species_of_a_search_are_counted_as_they_are_listed():
    src = read("src/org/calacademy/antweb/search/AdvancedSearch.java")
    body = src[src.index("public int countSpeciesOfSearch()"):]
    body = body[:body.index("Statement stmt")]
    assert "count(distinct" not in body
    assert "select count(*) from (select sp.subfamily, sp.genus, sp.species" in body
    assert "group by sp.subfamily, sp.genus, sp.species) species_of_search" in body


def test_image_size_is_kept_in_the_address_only_when_chosen():
    src = read("web/search/compareImages-body.jsp")
    assert "'#' + (chosenW ? 'w=' + w + '&' : '') + 'x=' + extra" in src
    assert "'#w=' + w + '&x='" not in src


def test_species_list_download_comment_names_bioregions():
    src = read("src/org/calacademy/antweb/SpeciesListDownloadAction.java")
    assert "A bioregion or an" not in src
    assert src.count("\n") == src.count("\r\n"), "SpeciesListDownloadAction.java keeps CRLF on every line"


def test_browser_tests_follow_the_pages():
    live = read("tests/e2e/test_numbers_live.py")
    body = live[live.index("def test_unimaged_names_listed_match_their_number"):live.index("def _specimen_code")]
    assert "min(shown, 50)" not in body and "</details" in body and "links == shown" in body
    browser = read("tests/e2e/test_browser.py")
    tabs = browser[browser.index("def test_specimen_tabs_and_title_on_every_view"):browser.index("def test_specimen_tab_click_opens_the_other_view")]
    assert "No specimen with the code" in tabs
    badge = browser[browser.index("def test_type_specimen_has_a_labelled_badge_on_every_view"):browser.index("def test_collector_link_opens_a_search")]
    assert "has_badge" in badge and "no #type_badge" in badge
    cite = browser[browser.index("def test_collection_and_locality_pages_have_cite_this_page"):browser.index("def test_locality_collections_table")]
    assert "checked" in cite and "pytest.skip(" in cite
    links = read("tests/unit/test_specimen_list_links.py")
    assert 'if "String place = placeWhere();" in search else' not in links


TESTS = [v for k, v in sorted(globals().items()) if k.startswith("test_") and callable(v)]

if __name__ == "__main__":
    failed = 0
    for t in TESTS:
        try:
            t()
            print("ok  ", t.__name__)
        except Exception as e:  # noqa: BLE001
            failed += 1
            print("FAIL", t.__name__, "-", str(e)[:300])
    sys.exit(1 if failed else 0)
