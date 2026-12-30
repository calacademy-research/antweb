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
        return f.read().replace("\r\n", "\n")   # some sources have Windows line ends


BAR = "web/search/compareImagesLink.jsp"
# the top part every view shares, which includes the tool bar (22 Dec 2026; tests/unit/test_result_top.py)
INCLUDE = '<%@ include file="/search/resultTop.jsp" %>'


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


def test_every_view_says_what_was_searched_and_offers_edit_search():
    """Item 5: one line under the heading ("Genus is Tapinoma · Country is Madagascar") and an Edit search link that
    opens the form filled in from the same parameters. The tool bar includes the line, so every view has it."""
    bar = read(BAR)
    assert '<%@ include file="/search/searchSummary.jsp" %>' in bar, "the tool bar does not include the search line"
    assert bar.index("/search/searchSummary.jsp") < bar.index('<nav id="results_tool_bar"'), "the line is not above the bar"
    line = read("web/search/searchSummary.jsp")
    for needed in ('request.getAttribute("searchSummaryLine")', 'id="search_summary"', 'id="edit_search"', "/filters.do?",
                   "SearchLinks.formQuery("):
        assert needed in line, needed
    assert "session." not in line.split("--%>", 1)[1], "the line reads the session"
    action = read("src/org/calacademy/antweb/search/SearchAction.java")
    # on a view of ticked names the line is the whole search's (22 Dec 2026; tests/unit/test_result_top.py)
    assert 'request.setAttribute("searchSummaryLine", "1".equals(request.getParameter("ticked"))' in action
    assert ": AdvancedSearchAction.getSearchLine(searchParameters));" in action


def test_the_search_form_fills_itself_from_the_address():
    src = read("web/search/filters-body.jsp")
    assert "function afPrefill(" in src and "afPrefill(document.getElementById(\"af_form\"), location.search" in src
    fill = src[src.index("function afPrefill("):src.index("// Adm1 lists only the chosen country's")]
    for needed in ("URLSearchParams", 'el.type === "checkbox"', 'el.tagName === "SELECT"', "rankViews[values.resultRank]",
                   "input[name='output']", "af_kept"):
        assert needed in fill, needed
    assert 'id="af_kept_note"' in src, "no place to name the criteria the page has no field for"
    assert 'name="places"' in src and "<textarea" in src   # the places box is found by its name like any field


def test_field_guide_of_a_search_comes_from_the_address():
    """Item 3: the tool bar's Field guide covered only the species on the page of 200 shown and read the session's last
    result (fieldGuideResults.do: "Request Error" from any other view). It is a link now: the species of the whole
    search, run by species from the request's parameters; the ticked species only when some are ticked."""
    bar = read(BAR)
    link = re.search(r'<a id="tb_field_guide"[^\n]*', bar).group(0)
    assert "output=fieldGuide" in link and "advancedSearch.do?" in link, "Field guide is not a link to the search's field guide"
    assert "tbFieldGuide" not in bar and "#fieldguide_tools" not in bar, "Field guide still works through the page's hidden form"
    assert "ciOnList ||" not in bar, "Field guide is offered on the list pages only"
    assert "'&ticked=1'" in bar[bar.index("function tbWithTicked(link)"):], "a view of ticked species does not say so in its address"
    action = read("src/org/calacademy/antweb/search/SearchAction.java")
    guide = action[action.index("private ActionForward doFieldGuide("):]
    guide = guide[:guide.index("\n    }\n") + 7]
    assert "Check.loginForFeature(request)" not in guide, "the field guide of a search is open to every visitor (Brian Fisher, 21 Dec 2026)"
    assert "speciesOfSearch(" in guide and "FIELD_GUIDE_MAX_SPECIES" in guide
    assert "getSession" not in guide and "session." not in guide, "the field guide of a search reads the session"
    assert "FIELD_GUIDE_MAX_SPECIES = 200" in action
    assert '<forward name="fieldGuide" path="/search/fieldGuide.jsp"/>' in read("WEB-INF/struts-config.xml")
    body = read("web/search/fieldGuide-body.jsp")
    assert 'request.getAttribute("fieldGuideOfSearch")' in body
    # always "Field guide": the notice over the tool bar says when it is of ticked names (wording review, 22 Dec 2026)
    assert '"Field guide"' in body and "Field guide of the ticked species" not in body
    assert 'request.getAttribute("fieldGuideNote")' in body, "a capped field guide does not say so"


def test_field_guide_species_query_covers_the_whole_search():
    src = read("src/org/calacademy/antweb/search/AdvancedSearch.java")
    q = src[src.index("public List<String[]> speciesOfSearch("):]
    q = q[:q.index("\n    }\n")]
    assert "getPagedWhere()" in q and "group by sp.subfamily, sp.genus, sp.species" in q and "limit" in q
    assert "offset" not in q, "the species come from one page of the search"


def test_download_is_a_direct_link_of_this_search():
    """Item 4: Download opened a popup with a frame that read the session's last search (getSearchList.do). It is a
    direct link now: the tab-delimited file of THIS search from its parameters, with the old login rule and cap."""
    bar = read(BAR)
    link = re.search(r'<a id="tb_download"[^\n]*', bar).group(0)
    assert "output=download" in link and "advancedSearch.do?" in link, "Download is not a link to this search's file"
    assert "loadSearchResultsData" not in bar and "onclick" not in link, "Download still opens the popup"
    # the specimen records on every view (22 Dec 2026); the species list links its own table at the end of its count line
    assert "resultRank=specimen&amp;output=download" in link, "Download does not give the specimen records"
    assert 'id="tb_download_table"' in read("web/search/advancedSearchResultsByTaxon-body.jsp"), "the species list has no link to its table"
    for body in ("web/search/advancedSearchResults-body.jsp", "web/search/advancedSearchResultsByTaxon-body.jsp"):
        assert "/search/download_results.jsp" not in read(body), body + " still holds the download popup"
    action = read("src/org/calacademy/antweb/search/SearchAction.java")
    dl = action[action.index("private ActionForward doDownloadSpecimens("):]
    dl = dl[:dl.index("\n    }\n")]
    assert "DownloadLogin.cap(" in dl, "the specimen download lost its cap (5,000; administrators all)"
    assert "DownloadLimits.capFor(" in read("src/org/calacademy/antweb/util/DownloadLogin.java")
    assert "startFile(response" in dl and 'response.setHeader("Content-Disposition", "attachment;' in action
    assert "getSession" not in dl and "session." not in dl, "the download reads the session"
    assert "Specimen.getDataHeader()" in dl, "the file lost the columns of the old download"
    # (open to every visitor for one day, 2026-12-22; tests/unit/test_downloads_need_login.py)
    gate = action[action.index("if (Output.DOWNLOAD.equals(output))"):][:900]
    # 23 Dec 2026: the specimen records need a login again, with the log-in page of a download (util.DownloadLogin)
    assert "Check.loginForFeature(request)" not in gate and "DownloadLogin.forSearch(request)" in gate


def test_species_list_downloads_the_species_table():
    action = read("src/org/calacademy/antweb/search/SearchAction.java")
    assert "TaxonTable.tsv(" in action, "the species list does not download its table"
    table = read("src/org/calacademy/antweb/search/TaxonTable.java")
    assert "public static String tsv(" in table


def test_the_old_second_row_of_tools_is_gone():
    """Item 2: the specimen list had a second row (Compare Images, Map Results, Create Field Guide, Download Data, each
    with a "select rows then press" panel). Compare Selected and Map Selected answered "Request Error" and the tick
    boxes sat on the specimen-code links. The tool bar does all of it from the address, so the row and its panels go,
    on the specimen list and (hidden there since 2026-12-20) on the lists by taxon."""
    for body in ("web/search/advancedSearchResults-body.jsp", "web/search/advancedSearchResultsByTaxon-body.jsp"):
        src = read(body)
        for gone in ("pageToolsSearch.jsp", "pageToolsTaxonSearch.jsp", 'id="totalcount"', 'id="imagecount"'):
            assert gone not in src.split("--%>", 1)[1], body + " still has " + gone
    for rel in ("web/common/pageToolsSearch.jsp", "web/common/pageToolsTaxonSearch.jsp"):
        assert not os.path.exists(os.path.join(ROOT, rel)), rel + " is still there"
    bar = read(BAR)
    for old in ("showTools(", "compare_tools", "map_tools", "fieldguide_tools", "Compare Selected", "Map Selected"):
        assert old not in bar, "the tool bar still uses " + old


def test_the_specimen_list_shows_its_count_once():
    """Item 7: "Showing 1–200 of N Specimens (k imaged on this page)" and again "Showing 1–200 of N" in the pager.
    The count is shown once, with Previous and Next beside it; Previous and Next are repeated under the list. Since
    22 Dec 2026 the count is the view's count line ("463 specimens · 1–200 shown · 5 of these with images",
    ResultCounts.specimens), the pager at its right end; the old prepare pages keep the heading."""
    body = read("web/search/advancedSearchResults-body.jsp").split("--%>", 1)[1]
    shown = body[body.index('<div id="page_contents">'):]
    assert shown.count("<%= showingHtml %>") == 1, "the count is printed %d times" % shown.count("<%= showingHtml %>")
    assert shown.count("Html.esc(countLine)") == 1, "the count line is printed %d times" % shown.count("Html.esc(countLine)")
    old, new = shown.index("<% if (oldToolPage) { %>"), shown.index('<div id="search_count_row" class="result_count_row">')
    assert old < shown.index("<%= showingHtml %>") < new < shown.index("Html.esc(countLine)"), "the heading and the count line are not either or"
    pager = read("web/search/searchPager.jsp").split("--%>", 1)[1]
    assert "showingHtml" not in pager and "search_pager_showing" not in pager, "the pager repeats the count"
    assert 'class="search_pager_prev"' in pager and 'class="search_pager_next"' in pager
    # beside the count (the old prepare pages' heading or the count line, one of the two) and under the list
    assert shown.count('<%@ include file="/search/searchPager.jsp" %>') == 3, "Previous and Next are not at the top and the bottom"
    row = shown[new:shown.index('/specimenReport.jsp')]
    assert 'class="result_count"' in row and "/search/searchPager.jsp" in row, "Previous and Next are not beside the count"
    assert shown.index('/specimenReport.jsp') < shown.rindex("/search/searchPager.jsp")


def test_the_specimen_list_is_in_the_order_its_sort_box_says():
    """Item 6: the Sort by box of a new search says "Taxon Name" while the rows came by specimen code. The list is by
    taxon name, then code, when no sort is given; a sort or Next no longer scrolls the page past its heading."""
    action = read("src/org/calacademy/antweb/search/SearchAction.java")
    paged = action[action.index("private ActionForward doPagedSpecimenSearch("):]
    assert 'String sortBy = SearchPaging.listSort(request.getParameter("sortBy"), ' in paged, "the list's order without a sort is not the default sort"
    paging = read("src/org/calacademy/antweb/search/SearchPaging.java")
    assert 'return none ? "taxonname" : sortBy;' in paging
    report = read("web/specimenReport.jsp")
    assert 'if (request.getParameter("sortBy") == null) addIn = "&sortBy=" + (pastedOrder ? SearchPaging.PASTED : isAdvancedSearchPage ? "taxonname" : "code");' in report, \
        "the arrow beside the sort box turns a list by name, or in pasted order, into a list by code"
    # 29 Dec 2026: a pasted list of specimen codes is in the pasted order, and the Sort by box says so; the classic
    # form no longer sends a sort nobody chose, and the downloads have the order of the page
    assert 'value="pasted"' in report and ">Pasted order</option>" in report, "the Sort by box does not name the pasted order"
    assert 'name="sortBy"' not in read("web/search/advancedSearch-body.jsp"), "the classic form sends a sort nobody chose"
    assert action.count("search.pageOrder(") == 2, "the page and its download do not share one order"
    assert "search.pageOrder(" in read("src/org/calacademy/antweb/search/SearchListAction.java")
    js = read("web/common/specimen_list.js")
    scroll = js[js.index("var sort_by ="):js.index("var open_tool")]
    assert "#results_tool_bar" in scroll, "a sorted search result still scrolls past its heading and tool bar"


VIEW = "web/search/compareImages-body.jsp"


def test_view_images_is_ordered_as_its_line_says():
    """Item 8f: the line says "By name, then code", but the page's specimens were ordered by the stored taxon name,
    which starts with the subfamily. They are ordered by genus, species, subspecies, then code."""
    src = read("src/org/calacademy/antweb/search/AdvancedSearch.java")
    q = src[src.index("} else if (view) {"):src.index("} else {   // Compare images: a few species")]
    assert "min(sp.taxon_name)" not in q, "View images is ordered by subfamily first"
    assert "order by min(sp.genus), min(sp.species like '(%'), min(sp.species), min(sp.subspecies), sp.code" in q


def test_view_images_scrolls_with_the_page_inside_the_window():
    """Item 8a, 8b, 8g: no inner scroll box (two scrollbars); the table within the window (centred when wider than the
    content column), every column in view; the maps' zoom control small, bottom right, hidden at the smallest size."""
    src = read(VIEW)
    css = re.search(r"#compare_images\.ci_view \{([^}]*)\}", src)
    assert css, "View images has no style of its own"
    for rule in ("overflow:visible", "max-height:none", "width:auto", "margin-left:0"):
        assert rule in css.group(1), rule
    page = src[src.index("function bySpecimenPage()"):src.index("// The species compared are named by the notice")]
    assert "box.classList.add('ci_view')" in page
    assert "function fitW()" in page and "function place()" in page, "the columns are not fitted to the window"
    assert "document.documentElement.clientWidth" in page
    # the small maps are drawn by common/smallMap.js since 2026-12-22 (shared with the Images tab of a place)
    maps = read("web/common/smallMap.js")
    assert "AntwebSmallMap.draw(" in page
    assert "zoomControl: false" in maps and "L.control.zoom({ position: 'bottomright' })" in maps
    assert "ci_nozoom" in page and ".ci_nozoom .leaflet-control-zoom" in src


def test_view_images_pager_counts_and_missing_rows():
    """Item 8c, 8d, 8e: the pager also under the rows; "N species on this page" only with more than one page (since
    22 Dec 2026 the count line counts the species of the whole search and says "1–300 shown" when there are pages:
    ResultCounts.viewImages); "Show only rows with something missing" changes the counts shown and is kept in the
    address."""
    src = read(VIEW)
    page = src[src.index("function bySpecimenPage()"):src.index("// The species compared are named by the notice")]
    assert "ci_pager_bottom" in page, "no pager under the rows"
    assert "line.textContent = data.countLine || '';" in page and "species on this page" not in page
    assert "(onlyMissing ? '&m=1' : '')" in page and "/(^|[#&])m=1\\b/.test(location.hash)" in page, "the missing-rows choice is not in the address"
    assert "have something missing" in page, "the counts do not follow the missing-rows choice"


def test_compare_images_chooser_and_change_species():
    """Item 9: the chooser by name with a box to narrow it and the button also under the list; from the comparison a
    Change species link back to the chooser with the same species ticked; a column says when the caste filter leaves
    out some of its specimens ("7 worker specimens of 13")."""
    src = read(VIEW)
    chooser = src[src.index("function chooserPage()"):src.index("if (data.bySpecimen && data.truncated)")]
    assert "data.chooser.slice().sort(" in chooser and "a.name.toLowerCase()" in chooser, "the chooser is not sorted by name"
    assert "ci_filter" in chooser and "addEventListener('input'" in chooser, "no box to narrow the chooser"
    assert "ci_compare_chosen_bottom" in chooser, "the Compare button is only above a long list"
    # the chosen species are ticked names (ticked=1, 22 Dec 2026; before, the chooser's own mark ciBack)
    assert "'&ticked=1' + before" in chooser and "pick=" in chooser, "the chooser cannot be reopened with the same species ticked"
    compare = src[src.index("  changeSpeciesLink(data.columns || []);"):]   # the link at the right end of the count line (22 Dec 2026)
    assert "ci_change_species" in src and "'#pick='" in src, "the comparison has no Change species link"
    assert "' specimens') + ' of ' +" in compare or "+ ' of ' + " in compare, "a column does not say how many specimens the caste filter leaves out"
    assert '"ciBack"' in read("src/org/calacademy/antweb/search/SearchLinks.java"), "the tool bar would carry the chooser's mark to other views"


def test_the_map_of_a_search_says_its_counts_in_plain_words():
    """Item 10: "Specimens:1033 Localities:239 Unique Mappable:228" reads "1,033 specimens at 239 localities; 228
    localities have coordinates"; since 27 Dec 2026 "1,033 specimens · 228 unique map points" (MapCountsTest); a locality's popup gets the counts of the search
    there (tests/unit/test_map_popups.py runs the scripts)."""
    java = read("src/org/calacademy/antweb/Map.java")
    # the old shorthand is only read (Map.subtitleHtml: maps kept in the database before the change), never written
    written = [l for l in java.splitlines() if "Unique Mappable" in l and "LIST_SUBTITLE" not in l
               and "(Unique Mappable|Mapped)" not in l and not l.strip().startswith(("//", "*"))]
    assert not written, written
    assert 'setSubtitle(counted.text("", MapCounts.cutNote(pointsDrawn, counted.points(), false)));' in java
    assert "map.setLocalityCounts(localityCounts(" in read("src/org/calacademy/antweb/search/MapResultsAction.java")
    # written as list literals: "new Array(3)" for a map of one locality would be three empty places, not the number 3
    assert 'return ",[" + specimens + "],[" + species + "]";' in java
    assert "localityCountsHtml(" in read("web/maps/sdk/drawMap.js")


def test_the_map_of_a_search_leads_with_the_number_of_names():
    """2026-12-22 (Brian Fisher: "the number of names should also be listed in bold: 26 names mapped"): the heading of
    a search's map reads "26 names: 4,524 specimens at 401 localities; 373 localities have coordinates". The names are
    counted from the rows the action already holds (no query), by the species list's rule; the stored maps of
    museums and places (AdvancedSearchAction.getGoogleMap) have no number of names."""
    # "27 species: ..." for a count, "3 names: ..." for ticked names (wording review, 22 Dec 2026)
    counts = read("src/org/calacademy/antweb/search/ResultCounts.java")
    assert "static String mapLead(int names, boolean ticked)" in counts and "counts.text(mapLead(names, ticked), " in counts
    action = read("src/org/calacademy/antweb/search/MapResultsAction.java")
    assert "public static int namesMapped(" in action and "AdvancedSearchResults.countsAsSpecies(item)" in action
    assert "map.setSubtitle(ResultCounts.map(names, ticked, counts, " in action
    body = action[action.index("public static int namesMapped("):]
    body = body[:body.index("\n    }\n")]
    assert "connection" not in body and "Statement" not in body, "the names count asks the database"
    # only the maps of a search: both callers of a search's map ask for the names, the stored maps do not
    assert "getMap(results.getResults(), null, null, resultRank, output, title, true," in read("src/org/calacademy/antweb/search/SearchAction.java")
    assert "getMap(searchResults, null, null, resultRank, output, title, connection)" in read("src/org/calacademy/antweb/search/AdvancedSearchAction.java")
    assert 'id=\\"map_summary\\"' in read("web/maps/googleMapInclude.jsp")


def test_name_and_place_lists_read_as_a_count_and_a_list():
    """2026-12-22 (Brian Fisher: "we need to improve 'Name is one of 3 names': what does that mean"): the Searched
    line and the tab title say "3 names: A, B, C" (a view of ticked names shows the whole search's line since 22 Dec 2026),
    "2 places: Comoros, Mayotte", "Type of 2 names: A, B" (ResultViewsTest has the words)."""
    action = read("src/org/calacademy/antweb/search/AdvancedSearchAction.java")
    assert '" names ("' not in action and '"Place is one of "' not in action
    assert 'entries.size() + " names"' in action and '" places: "' in action
    assert "Type of one of" not in read("src/org/calacademy/antweb/search/TypeOf.java").split("public static String line(")[1]
    # the view of ticked names is known from the address, and shows the search as typed
    assert '"1".equals(request.getParameter("ticked"))' in read("src/org/calacademy/antweb/search/SearchAction.java")
    assert "AdvancedSearchAction.getSearchLineOfAll(searchParameters" in read("src/org/calacademy/antweb/search/SearchAction.java")


def test_a_search_with_no_results_says_what_was_searched_and_gives_hints():
    """Item 11: "Sorry, nothing matches your request." and nothing else. The page says what was searched, offers Edit
    search, and gives hints when they apply (a date that is only a year, a collector written with initials)."""
    empty = read("web/search/searchNoResults.jsp")
    for needed in ("Sorry, nothing matches your request.", 'request.getAttribute("searchHints")', 'id="search_hints"',
                   '<%@ include file="/search/searchSummary.jsp" %>'):
        assert needed in empty, needed
    for body in ("web/search/advancedSearchResults-body.jsp", "web/search/advancedSearchResultsByTaxon-body.jsp",
                 "web/search/compareImages-body.jsp", "web/search/fieldGuide-body.jsp"):
        assert '/search/searchNoResults.jsp' in read(body), body + ": an empty result gives no hints"
    action = read("src/org/calacademy/antweb/search/SearchAction.java")
    assert 'SearchHints.of(searchParameters)' in action and 'request.setAttribute("searchHints", searchHints)' in action
    assert "search.OldNameNote.html(request)" in empty, "an old name gets no note (D-706)"
    generic = read("src/org/calacademy/antweb/search/GenericSearch.java")
    date = generic[generic.index("protected String getDateSearchString("):]
    assert "SearchHints.yearCondition(" in date[:date.index("\n    }\n")], "a year alone is still compared as a date"


def test_the_tab_title_of_a_result_view_names_the_view_and_the_search():
    """Brian Fisher, 2026-12-21: two tabs with two searches could not be told apart ("Search Results by Taxon -
    AntWeb" on both). Every result view is titled "<View name>: <search line> - AntWeb" (SearchLinks.viewTitle,
    ResultViewsTest), from the line the page shows (request attribute searchSummaryLine); a page that is not a result
    view of a search keeps its own title."""
    for page, old in (("web/search/advancedSearchResults.jsp", "Advanced Specimen Search - AntWeb"),
                      ("web/search/advancedSearchResultsByTaxon.jsp", "Search Results by Taxon - AntWeb"),
                      ("web/search/compareImages.jsp", "Compare images - AntWeb"),
                      ("web/search/fieldGuide.jsp", "Field Guide - AntWeb")):
        src = read(page)
        assert '<tiles:put name="title" value="%s" />' % old not in src, page + " still has one title for every search"
        assert "SearchLinks.viewTitle(" in src and 'request.getAttribute("searchSummaryLine")' in src, page
        assert '"%s"' % old in src, page + ": the title of a page that is not a result view is gone"
        assert re.search(r'<tiles:put name="title" value="<%= \w+ %>"\s*/>', src), page
    # the list pages and the no-results page name the view of the request (a map or View images of nothing is
    # answered by the list page)
    for page in ("web/search/advancedSearchResults.jsp", "web/search/advancedSearchResultsByTaxon.jsp"):
        assert 'SearchLinks.current(request.getParameter("output"), request.getParameter("resultRank"))' in read(page), page
    compare = read("web/search/compareImages.jsp")
    assert 'request.getAttribute("viewImages") != null ? "viewImages" : "compareImages"' in compare
    # the map of a search
    map_page = read("web/dynamicMap.jsp")
    assert 'SearchLinks.viewTitle("Map", (String) request.getAttribute("searchSummaryLine"), titleString)' in map_page
    # the script of View images no longer rewrites a title the server has already made
    assert "document.title.replace('Compare images side by side', 'View images')" not in read("web/search/compareImages-body.jsp")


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
