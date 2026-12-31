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
    # 2026-12-22: the close names are added in one place for every not-found path (NotFound.withSuggestions)
    assert "NotFound.withSuggestions(" in empty[:empty.index("request.setAttribute(")], "no close names on the not-found page"
    assert "DidYouMean.html(" in read("src/org/calacademy/antweb/util/NotFound.java")
    mean = read("src/org/calacademy/antweb/search/DidYouMean.java")
    assert "PlaceCheck.nearest(" in mean and "PlaceCheck.distance(" in mean, "the place check of filters.do is not reused"


def test_c1_the_comparison_tool_has_one_name():
    """C1: the link "Compare side by side" (taxon pages) opened a page headed "Compare images side by side" whose
    tool bar button and tab said "Compare images". One name in all three: Compare images."""
    tools = read("web/common/pageToolLinks.jsp")
    assert 'id="taxon_compare_species"' in tools and ">Compare images</a>" in tools and ">Compare side by side<" not in tools
    assert '"Compare images - AntWeb"' in read("web/search/compareImages.jsp")
    body = read("web/search/compareImages-body.jsp")
    # the heading is the view's name alone, written by the shared top part (resultTop.jsp, 22 Dec 2026)
    assert 'String rtHeading = request.getAttribute("viewImages") != null ? "View images" : "Compare images";' in body
    for page in ("web/common/pageToolLinks.jsp", "web/search/compareImages.jsp"):
        assert "Compare images side by side" not in read(page), page
    assert "<h1>" not in [l for l in body.split("\n") if "side by side" in l and "<h1>" in l], "the heading still says side by side"


def test_c2_the_old_compare_selected_tool_is_gone_from_the_overview_of_all():
    """C2 (Brian Fisher, 21 Dec 2026: "it is time to remove the old compare selected tool: so yes remove"): "Overview
    of all species" opened "Comparison within genus ..." with tick boxes and a Compare Selected button, titled
    "Comparison Tool". The page stays as the overview its link names (head, profile, dorsal and label of every
    species at a glance), without the tick boxes, the button and their form; heading and title say what the link says."""
    body = read("web/comparison-body.jsp")
    for old in ("Compare Selected", 'name="chosen"', 'name="selectall"', 'id="getComparison"', "chooseTarget", "submitAndFocus",
                'name="shot"', "Comparison within"):
        assert old not in body, old + " is still on the page"
    assert "TaxonPages.overviewOfAllHeading(" in body and 'id="overview_of_all_heading"' in body
    page = read("web/comparison.jsp")
    assert "Comparison Tool - AntWeb" not in page and "TaxonPages.overviewOfAllHeading(" in page
    pages = read("src/org/calacademy/antweb/TaxonPages.java")
    assert 'public static String overviewOfAllHeading(String nextRank, String prettyName)' in pages
    # the old addresses still answer: the mappings stay
    config = read("WEB-INF/struts-config.xml")
    for path in ('path="/getComparison"', 'path="/mapComparison"', '<forward name="oneView" path="/oneView.jsp"/>'):
        assert path in config, path
    # the link of the taxon pages is unchanged
    # D-739 (29 Dec 2026): the button opens the Images tab; the old address is redirected there (BrowseAction)
    assert '<a id="taxon_overview_of_all" href="images.do?' in read("web/common/pageToolLinks.jsp")
    assert "TaxonPages.imagesTabOfOldOverview(" in read("src/org/calacademy/antweb/BrowseAction.java")


def test_c3_result_views_are_headed_with_their_view_names():
    """C3: the list of specimens was headed "Advanced Search Results", the species list "Advanced Search Species
    Results" and the map "Mapping Search Results", while the tool bar and the tabs say Specimens, Species list and
    Map. The headings are the view names (SearchLinks.viewHeading); the search line follows (the tool bar)."""
    links = read("src/org/calacademy/antweb/search/SearchLinks.java")
    assert "public static String viewHeading(String view, String resultRank)" in links
    spec = read("web/search/advancedSearchResults-body.jsp")
    assert "Advanced Search Results" not in spec and 'SearchLinks.viewHeading("list", null)' in spec
    taxa = read("web/search/advancedSearchResultsByTaxon-body.jsp")
    assert "Advanced Search <%=" not in taxa and 'SearchLinks.viewHeading("species", resultRank)' in taxa
    for src in ("src/org/calacademy/antweb/search/SearchAction.java", "src/org/calacademy/antweb/search/MapResultsAction.java"):
        assert "Mapping Search Results" not in read(src), src


def test_c4_a_region_in_the_places_box_is_offered_and_unmatched_places_are_named():
    """C4: "africa" in the Places box said "No place called africa". The check names a region, subregion or
    bioregion as such (PlaceCheck status "region") and the page offers to search it; after "Search anyway" the
    results name the entered places that matched nothing (AdvancedSearch.listsNotFound, SearchListCheck.placesNotFound)."""
    jsp = read("web/search/filters-body.jsp")
    assert 'r.status === "region"' in jsp and '"af_place_region_"' in jsp, "the page does not offer the region"
    assert " is a " in jsp and "not a country or adm1" in jsp
    suggest = read("src/org/calacademy/antweb/search/SuggestAction.java")
    assert '"region"' in suggest and '"subregion"' in suggest and '"bioregion"' in suggest, "regions and bioregions are not given to the check"
    search = read("src/org/calacademy/antweb/search/AdvancedSearch.java")
    notes = method(search, "public List<String> listsNotFound()")
    assert "SearchListCheck.placesNotFound(" in notes and '"places"' in notes


def _js(expression):
    """The value of an expression over F = the functions of web/search/searchForm.js (node)."""
    import json, shutil, subprocess
    node = shutil.which("node")
    assert node, "node is needed (it is on the GitHub runners)"
    script = "const F = require(" + json.dumps(os.path.join(ROOT, "web", "search", "searchForm.js")) + ");\nprocess.stdout.write(JSON.stringify(" + expression + "));\n"
    out = subprocess.run([node, "-e", script], capture_output=True, text=True, timeout=30)
    assert out.returncode == 0, out.stderr
    return json.loads(out.stdout)


def test_c5_the_form_says_why_a_date_or_an_elevation_cannot_be_searched():
    """C5: 2020-02-31 and an elevation "high" were sent and found nothing without a reason. The form checks both
    like its other date checks and says why; the no-results page names them too (SearchHints, ResultViewsTest)."""
    assert _js('F.dateError("2020-02-31")') == "2020-02-31 is not a date: February 2020 has 29 days."
    assert _js('F.dateError("2021-02-29")') == "2021-02-29 is not a date: February 2021 has 28 days."
    assert "year-month-day" in _js('F.dateError("May 2007")')
    assert "12 months" in _js('F.dateError("2020-13-01")')
    for good in ("", "2007", "2020-02-29", "2007-5-1", " 2007-05-21 "):
        assert _js("F.dateError(%r)" % good) is None, good
    assert _js('F.elevationError("high")') == "Elevation is a number of metres, for example 1200."
    for good in ("", "1200", "1,200", " -5 "):
        assert _js("F.elevationError(%r)" % good) is None, good
    jsp = read("web/search/filters-body.jsp")
    assert 'id="af_elev_msg"' in jsp and "F.elevationError(" in jsp.replace("window.AntwebSearchForm.", "F.") and "dateError(" in jsp


def test_c6_the_images_tab_letters_are_in_order_and_a_new_shot_keeps_the_page():
    """C6: the letter index of a genus' Images tab was out of order and its bold letters did not match the names
    shown; a new shot went back to page 1 though the list of names is the same for every shot. The names are in the
    order of the alphabet when the index is shown, bold are the letters of the page (TaxonPagesTest), and the shot
    links keep the page."""
    images = read("web/taxonChildImages.jsp")
    assert "TaxonPages.sortByName(drawnChildren)" in images and "TaxonPages.lettersOnPage(" in images
    views = read("web/common/imageViewsDisplay.jsp")
    assert 'HttpUtil.getTargetMinusParam(HttpUtil.getTargetMinusParam(request, "imgView"), "imgPage")' not in views, "a new shot still drops the page"
    assert 'String imgViewTarget = HttpUtil.getTargetMinusParam(request, "imgView");' in views


def test_c7_the_matches_page_says_how_to_see_the_rest_of_a_cut_list():
    """C7: the list of matches was cut at 50 with "Type more to narrow the list". It also links the search that
    lists every name holding the typed text (species named exactly as typed come first: SmartSuggestTest)."""
    body = read("web/search/smartResults-body.jsp")
    assert 'id="smart_all_names"' in body and "resultRank=species" in body and "searchType=contains" in body
    assert "SmartSuggest.PER_GROUP_LIST" in body


def test_c8_compare_images_shows_another_caste_when_the_chosen_one_has_no_image():
    """C8: a species with images showed "No head image of a worker" because the view opens on Worker. A column
    whose species has no image of the chosen caste and shot shows its image of another caste, with the caste named."""
    body = read("web/search/compareImages-body.jsp")
    assert "function otherCaste(c)" in body and "ci_other_caste" in body
    draw = body[body.index("var list = chosen(c);"):]
    assert draw.index("otherCaste(c)") < draw.index("list.forEach(function (sp)"), "the other caste is not drawn as a tile"
    assert "' is shown.'" in body


def test_c9_the_large_image_page_keeps_the_map_tab_and_goes_back_to_the_images_tab():
    """C9: the large image page of a specimen had no Map tab, and "Back to specimen" opened the Overview when the
    image was opened from the Images tab. The tabs are those of the specimen's other views (SpecimenShow.tabs, Map
    when the specimen has coordinates); the Images tab's links say where they come from (from=images), and Back,
    Previous, Next and the thumbnails keep it."""
    big = read("web/bigPicture-body.jsp")
    assert "SpecimenShow.tabs(" in big and "SpecimenShow.hasPoint(" in big
    assert 'SpecimenShow.backUrl(AntwebProps.getDomainApp(), specimenCode, request.getParameter("from"))' in big
    assert big.count("bigPictureFrom") >= 4, "Previous, Next and the thumbnails do not keep where the page was opened from"
    images = read("web/specimenImages-body.jsp")
    assert images.count("bigPicture.do?name=") == images.count("&amp;from=images") == 3


def test_c10_the_specimen_list_pager_has_first_and_last():
    """C10: the pages of a search result had only Previous and Next. First, Last and "Page 3 of 16" stand beside them."""
    pager = read("web/search/searchPager.jsp")
    for mark in ('class="search_pager_first"', 'class="search_pager_last"', 'class="search_pager_page"', "pagerFirstUrl", "pagerLastUrl"):
        assert mark in pager, mark
    assert 'class="search_pager_prev"' in pager and 'class="search_pager_next"' in pager
    body = read("web/search/advancedSearchResults-body.jsp")
    assert "String pagerFirstUrl = null;" in body and "String pagerLastUrl = null;" in body
    assert "searchPaging.getLastPage()" in body and "SearchPaging.pageUrl(" in body


def test_c11_the_search_page_has_a_clear_form_control_and_an_example_shows_its_fields():
    """C11: the search page had no visible way to empty the form, and an example button scrolled to the Search
    button, away from the fields it had filled. "Clear form" stands beside Search; an example scrolls to its first
    filled field. The view to open is named as everywhere: Compare images (C1)."""
    jsp = read("web/search/filters-body.jsp")
    assert '<button type="button" id="af_clear"' in jsp and ">Clear form</button>" in jsp
    assert "function afClear(form)" in jsp and 'input.af_kept' in jsp[jsp.index("function afClear(form)"):]
    example = jsp[jsp.index("// Example searches"):jsp.index("// Edit search")]
    assert "go.scrollIntoView" not in example, "an example still scrolls to the Search button"
    assert "firstFilled.scrollIntoView(" in example and "preventScroll: true" in example
    assert "> Compare images</label>" in jsp and "> Compare species</label>" not in jsp


def test_c13_a_view_of_ticked_names_says_so_and_links_back_to_the_whole_search():
    """C13: after ticking 3 species and opening Map (3), Species list showed the 3 and the way back to all 158 was
    the browser's Back. Every view of ticked names says "Only the N ticked names: A, B, C." (22 Dec 2026) with a link to the species
    list of the whole search (the tool bar; SearchLinks.allQuery, ResultViewsTest)."""
    bar = read("web/search/compareImagesLink.jsp")
    assert 'id="ticked_note"' in bar and 'id="back_to_all"' in bar and "SearchLinks.allQuery(" in bar
    assert "allName=" in bar and "allSearchType=" in bar, "the ticked links do not carry the search they came from"
    ticked = bar[bar.index("function tbWithTicked(link)"):bar.index("function tbTickedChanged()")]
    assert "'&ticked=1'" in ticked and "link.id === 'tb_field_guide' ? '&ticked=1'" not in ticked, "only the field guide says it is of ticked names"


def test_b4_a_search_is_built_from_its_own_request_not_from_the_session():
    """B4: three searches loaded at once in one visit dropped the Country filter from one of them (4,792 results
    instead of 4,565). The action /advancedSearch had no scope, and Struts then keeps the form bean (every criterion
    of the search) in the HTTP session: one bean for all requests of a visitor, reset and filled again by each request
    while another still reads it. The search form is a bean of its request on every mapping that uses it, and the
    result pages read the rows, the rank and the counts their own request made (SearchState), the session's only for
    the old follow-up pages that have none."""
    config = read("WEB-INF/struts-config.xml")
    wrong = []
    for tag in re.findall(r"<action\s[^>]*?>", config, re.S):
        if re.search(r'name\s*=\s*"advancedSearchForm"', tag) and not re.search(r'scope\s*=\s*"request"', tag):
            wrong.append(re.search(r'path\s*=\s*"([^"]+)"', tag).group(1))
    assert not wrong, "the search form is kept in the session (add scope=\"request\"): " + ", ".join(wrong)
    assert '<jsp:useBean id="advancedSearchForm" scope="request"' in read("web/search/advancedSearch-body.jsp")
    action = read("src/org/calacademy/antweb/search/SearchAction.java")
    for name in ("advancedSearchResults", "taxonList", "resultSetModifier", "resultRank"):
        assert 'session.setAttribute("%s"' % name not in action, name + " goes to the session only"
        assert 'SearchState.keep(request, "%s"' % name in action, name
    for page in ("web/search/advancedSearchResults-body.jsp", "web/search/advancedSearchResultsByTaxon-body.jsp"):
        src = read(page)
        for name in ("advancedSearchResults", "taxonList", "resultSetModifier", "resultRank"):
            assert 'session.getAttribute("%s")' % name not in src, page + " reads " + name + " from the session"
        assert 'scope="session"' not in src.replace('<!-- jsp:useBean id="map" scope="session"', ""), page
        assert "SearchState.get(request, " in src, page
    state = read("src/org/calacademy/antweb/search/SearchState.java")
    get = state[state.index("public static Object get("):]
    assert get.index("request.getAttribute(name)") < get.index("getSession"), "the session comes before the request's own search"


def test_c14_c19_coordinates_in_a_specimen_list():
    """C14: a specimen without coordinates showed a stray "°,°" in the lists of specimens. C19: a long locality ran
    into the coordinates ("Parc National-24.76389"). Nothing is printed unless both coordinates are there, and the
    location column keeps a gap before the next."""
    report = read("web/specimenReport.jsp")
    cell = report[report.index('<div class="sd_latlong"'):report.index('<div class="sd_elevation"')]
    assert "srHasPoint" in cell and cell.index("if (srHasPoint)") < cell.index("&deg;"), "the degree signs are printed without coordinates"
    css = read("web/common/antweb.css")
    rule = css[css.index("\n.sd_location {"):]
    rule = rule[:rule.index("}")]
    assert "padding-right:8px" in rule and "width:236px" in rule, "no gap between the location and the coordinates"


def test_c16_the_field_guide_of_a_search_needs_no_login():
    """C16 (Brian Fisher, 21 Dec 2026, as relayed by the coordinator): the field guide of a search opens without a
    login, like Compare images and Map of a search (it holds at most 200 species). The message of
    Check.loginForFeature names only the pages that keep it (since 2026-12-22 the old tools for ticked rows only:
    tests/unit/test_login_only_where_costly.py)."""
    action = read("src/org/calacademy/antweb/search/SearchAction.java")
    guide = method(action, "private ActionForward doFieldGuide(")
    assert "loginForFeature" not in guide.replace("as fieldGuideResults.do", ""), "the field guide of a search still asks for a login"
    assert "FIELD_GUIDE_MAX_SPECIES" in guide
    bar = read("web/search/compareImagesLink.jsp")
    link = re.search(r'<a id="tb_field_guide"[^\n]*', bar).group(0)
    assert "logged in" not in link, "the Field guide button still says a login is needed"
    check = read("src/org/calacademy/antweb/util/Check.java")
    message = check[check.index("FEATURE_LOGIN_MESSAGE ="):check.index(";", check.index("FEATURE_LOGIN_MESSAGE ="))]
    assert "maps of search results" not in message and "Field guides, image comparisons" not in message
    # the download of a search is open too (2026-12-22)
    assert "loginForFeature" not in action[action.index("if (Output.DOWNLOAD.equals(output)) {"):][:400]


def test_c17_every_taxon_not_found_path_shows_the_not_found_page():
    """C17: a taxon that does not exist was answered with the raw line "Taxon not found for family:null
    subfamily:null genus:..." (or a bare "Taxon not found.") on the plain message page. Every such path of the taxon
    pages and of a taxon's field guide answers with the not-found page (title, plain sentence, links: NotFound)."""
    for src in ("src/org/calacademy/antweb/BrowseAction.java", "src/org/calacademy/antweb/search/FieldGuideAction.java"):
        code = read(src)
        assert '"Taxon not found for "' not in code and '"Taxon not found."' not in code and '"Taxon not found"' not in code, src
        assert "NotFound.taxon(" in code and "NotFound.forward(" in code, src


def test_c18_an_unknown_output_is_answered_with_the_list():
    """C18: output=speciesList typed by hand returned a blank white page (no forward). The search reads an unknown
    output as the list (Output.known, ResultViewsTest)."""
    action = read("src/org/calacademy/antweb/search/SearchAction.java")
    assert "String output = Output.known(advancedSearchForm.getOutput());" in action


def test_c20_the_result_views_share_one_header_block():
    """C20: the tool bar stood 7 px lower on the two lists than on the other views (a divider line, 1 px and 6 px
    of margin, between the heading and the bar) and only the map of a search showed the "Current View" and "Cite
    this page" lines. The bar follows the heading on every view, and the map of a search has no Current View bar."""
    for page in ("web/search/advancedSearchResults-body.jsp", "web/search/advancedSearchResultsByTaxon-body.jsp"):
        src = read(page)
        bar = src.index('<%@ include file="/search/resultTop.jsp" %>')   # heading and tool bar in one include since 22 Dec 2026
        assert "page_divider" not in src[bar:src.index("/search/listNotFound.jsp", bar)], page + ": a divider between the tool bar and the count line"
        assert '<div class="page_divider project"></div>' not in src[bar - 200:bar], page + ": a divider between the heading and the tool bar"
    nav = read("web/common/siteNav.jsp")
    assert 'uri.contains("dynamicMap.jsp") && request.getParameter("searchMethod") != null' in nav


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
