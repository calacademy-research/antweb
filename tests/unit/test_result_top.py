#!/usr/bin/env python3
"""One top part for the seven result views of a search (approved by Brian Fisher, 22 Dec 2026).

Specimens, Species list, View images, Map, Compare images, Field guide (and what Download gives) had grown apart: the
first result started between 303 and 532 px from the top of the page. Every view now has the same rows in the same
order: 1 the heading (the view's name), 2 the Searched line with Feedback at its right end, 3 the notice of a view
narrowed by ticks, 4 the tools, written by ONE include (web/search/resultTop.jsp); then 5 one count line in one form,
6 one row of controls, 7 the help closed behind "Tips".

This reads the sources, each piece where it is written. The words of the count lines are tested in ResultCountsTest
(Java), the pages in tests/e2e/test_browser.py (test_every_result_view_has_the_same_top_part and the tests after it).
"""
import os
import re
import sys

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..")


def read(*parts):
    with open(os.path.join(ROOT, *parts), encoding="utf-8", errors="replace", newline="") as f:
        return f.read().replace("\r\n", "\n")


TOP = ("web", "search", "resultTop.jsp")
BAR = ("web", "search", "compareImagesLink.jsp")
SUMMARY = ("web", "search", "searchSummary.jsp")
SPECIMENS = ("web", "search", "advancedSearchResults-body.jsp")
BY_TAXON = ("web", "search", "advancedSearchResultsByTaxon-body.jsp")
COMPARE = ("web", "search", "compareImages-body.jsp")   # View images and Compare images
GUIDE = ("web", "search", "fieldGuide-body.jsp")
MAP = ("web", "dynamicMap-body.jsp")
VIEWS = (SPECIMENS, BY_TAXON, COMPARE, GUIDE, MAP)
INCLUDE = '<%@ include file="/search/resultTop.jsp" %>'


def code(page):
    """A JSP without its comments."""
    return re.sub(r"<%--.*?--%>", "", page, flags=re.S)


def test_01_every_view_includes_the_shared_top_part_once():
    for view in VIEWS:
        page = code(read(*view))
        assert page.count(INCLUDE) == 1, "/".join(view) + ": the shared top part is not included exactly once"
        # nothing of rows 1 to 4 is written by the view itself
        assert "/search/compareImagesLink.jsp" not in page, "/".join(view) + " writes the tools itself"
        assert "/search/searchSummary.jsp" not in page and "/common/feedbackButton.jsp" not in page, "/".join(view)
        # the view says its heading and whether it has tools, before the include
        before = page[:page.index(INCLUDE)]
        assert "String rtHeading = " in before and "boolean rtTools = " in before, "/".join(view)


def test_02_the_rows_come_in_one_order():
    top = code(read(*TOP))
    assert top.count('<h1 id="view_heading"><%= rtHeading %></h1>') == 1, "the heading is not the view's name alone"
    assert top.index('id="view_heading"') < top.index('/search/compareImagesLink.jsp')
    bar = code(read(*BAR))
    order = [bar.index('/search/searchSummary.jsp'), bar.index('id="ticked_note"'), bar.index('<nav id="results_tool_bar"')]
    assert order == sorted(order), "Searched line, notice bar and tools are not in this order"
    # nothing else of the page stands between them: the Feedback button has no line of its own under the tools
    assert "/common/feedbackButton.jsp" not in bar
    # one h1 a page: the views have no heading of their own left
    for view in VIEWS:
        page = code(read(*view))
        if view == MAP:   # the page of every big map: only its search branch is a result view
            page = page[page.index("} else if (isSearch) {"):page.index("} else if (isSpecimen) {")]
        elif view == GUIDE:
            page = page[page.index("if (from_search) {"):page.index("} else if (region_fg) {")]
        assert "<h1" not in page, "/".join(view) + " has a second heading"


def test_03_the_feedback_button_is_at_the_right_end_of_the_searched_line():
    line = code(read(*SUMMARY))
    start = line.index('<div id="search_summary"')
    row = line[start:line.index("</div>", line.index("/common/feedbackButton.jsp"))]
    assert 'id="search_summary_text"' in row and 'id="edit_search"' in row
    assert row.index('id="edit_search"') < row.index('/common/feedbackButton.jsp'), "Feedback is not after Edit search"
    assert 'id="search_feedback" style="margin-left:auto;"' in row, "Feedback is not pushed to the right end"
    assert "display:flex" in row[:row.index(">")], "the line is not one row"
    assert "<p id=\"search_summary\"" not in line   # a p cannot hold the button's dialog


def test_04_the_searched_line_is_not_changed_by_ticking():
    action = read("src", "org", "calacademy", "antweb", "search", "SearchAction.java")
    assert 'AdvancedSearchAction.getSearchLineOfAll(searchParameters, request.getParameter("allName"), request.getParameter("allSearchType"))' in action
    words = read("src", "org", "calacademy", "antweb", "search", "AdvancedSearchAction.java")
    assert '" ticked names"' not in words, 'the Searched line still says "N ticked names"'
    assert 'String count = entries.size() + " names";' in words and '" places: "' in words, "a typed list lost its wording"


def test_05_the_notice_names_the_ticked_names_and_leads_back():
    bar = code(read(*BAR))
    note = bar[bar.index('<p id="ticked_note"'):bar.index("</p>", bar.index('<p id="ticked_note"'))]
    assert "ResultCounts.noticeHtml(ciTickedNames)" in note and 'id="back_to_all"' in note
    assert ">Show all taxa of the search</a>" in note
    assert "Showing only the" not in read(*BAR), "the old notice text is still there"
    assert "ResultCounts.noticeAll(ciTickedNames)" in bar and "NOTICE_MAX_NAMES" in bar, "a long list has no tooltip with every name"
    assert bar.index("if (ciTicked) {") < bar.index('<p id="ticked_note"'), "the notice is not only on a view of ticked names"
    java = read("src", "org", "calacademy", "antweb", "search", "ResultCounts.java")
    assert '"Only the " + n(names) + (names == 1 ? " ticked name" : " ticked names")' in java
    assert 'SciName.html("species", org.calacademy.antweb.util.Html.esc(name))' in java, "the names are not in italics by the site's rule"


def test_06_the_tools_keep_their_labels_and_shorten_on_a_phone():
    bar = code(read(*BAR))
    nav = bar[bar.index('<nav id="results_tool_bar"'):bar.index("</nav>")]
    ids = ["tb_list", "tb_species", "tb_view_images", "tb_map", "tb_compare_images", "tb_field_guide", "tb_download"]
    places = [nav.index('id="%s"' % i) for i in ids]
    assert places == sorted(places), "the order of the tools changed"
    # the list button names the list that is shown (24 Dec 2026): Species list, Genus list or Subfamily list
    assert '<span class="tb_full"><%= ciListName %></span><span class="tb_short" aria-hidden="true"><%= ciListShort %></span>' in nav
    assert 'aria-label="<%= ciListName %>"' in nav and 'SearchLinks.viewName("species", ciListRank)' in nav
    assert '"genus".equals(ciListRank) ? "Genera" : "subfamily".equals(ciListRank) ? "Subfamilies" : "Species"' in nav
    for full, short in (("View images", "Images"), ("Compare images", "Compare"), ("Field guide", "Guide")):
        assert '<span class="tb_full">%s</span><span class="tb_short" aria-hidden="true">%s</span>' % (full, short) in nav, full
        assert 'aria-label="%s"' % full in nav, full + ": the full label is not kept for a screen reader"
    for same in ("Specimens", "Map", "Download"):
        assert 'aria-label="%s">%s' % (same, same) in nav, same
    # two spans swapped by the style at the site's narrow tier (common/responsive.css: 760 px), not by script
    style = bar[bar.index("<style>"):bar.index("</style>")]
    assert "#results_tool_bar .tb_short { display: none; }" in style
    phone = style[style.index("@media (max-width: 760px)"):]
    assert "#results_tool_bar .tb_full { display: none; }" in phone and "#results_tool_bar .tb_short { display: inline; }" in phone
    # the divider forces no line break after Map: the two groups are one run of buttons there
    assert "#results_tool_bar .tb_sep { display: none; }" in phone and "#results_tool_bar .tb_group { display: contents; }" in phone
    assert "@media (max-width: 760px)" in read("web", "common", "responsive.css")
    # the labels are constant: the ticks are said in the species list's controls row (tests/unit/test_result_top_review.py, R2)
    script = bar[bar.index("function tbTickedChanged()"):]
    assert "el.textContent =" not in script and "tb_ticked" not in bar, "a tick changes the label of a button"


def test_07_download_gives_the_specimen_records_on_every_view():
    bar = code(read(*BAR))
    button = bar[bar.index('<a id="tb_download"'):bar.index("</a>", bar.index('<a id="tb_download"'))]
    assert "&amp;resultRank=specimen&amp;output=download" in button, "Download of the species list still gives its table"
    assert "ResultCounts.downloadTitle(ciTotal, ciCap)" in bar   # one wording, with the cap of the visitor (review, R7)
    assert "ciByTaxon ?" not in bar and 'id="tb_download_specimens"' not in bar and "Download the " not in bar
    # the cap of a logged-in user is still said: in the tooltip and, when the search has more, under the tools
    # (a visitor is told that a login is needed: 23 Dec 2026, tests/unit/test_downloads_need_login.py)
    assert "DownloadLogin.cap(" in bar and 'id="tb_download_cap"' in bar
    # the table itself: a small link at the right end of the species list's count line
    page = code(read(*BY_TAXON))
    row = page[page.index('<div id="tt_count_row" class="result_count_row">'):]
    row = row[:row.index("</div>")]
    assert 'id="tb_download_table"' in row and ">Download this table</a>" in row
    assert row.index('id="result_count"') < row.index('class="result_count_end"') < row.index('id="tb_download_table"')
    assert '"&resultRank=" + Html.url(resultRank) + "&output=download"' in row


def test_08_every_view_has_one_count_line_in_one_style():
    top = read(*TOP)
    assert ".result_count_row .result_count {" in top and "font-size:15px; font-weight:bold;" in top, "the count line has no one style"
    lines = {
        SPECIMENS: 'ResultCounts.specimens(countTotal, countFirst, countLast, imagedSpecimenCount, searchPaging != null ? searchPaging.getImaged() : -1)',
        BY_TAXON: 'ResultCounts.speciesList(resultRank, ttTaxa, ttRows, ttSpecimenCount, ttTicked)',
        GUIDE: 'request.getAttribute("fieldGuideCounts")',
        MAP: 'Map.subtitleHtml(map.getSubtitle())',
    }
    for view, source in lines.items():
        page = code(read(*view))
        assert source in page, "/".join(view) + ": the count line is not built by " + source
        assert re.search(r'<p id="\w+" class="result_count( ci_search)?"', page), "/".join(view) + ": no count line"
        assert page.index(INCLUDE) < page.index('class="result_count_row"'), "/".join(view) + ": the count line is not under the tools"
    # View images and Compare images: from the page's data, the words from the same builders
    page = code(read(*COMPARE))
    assert '<div class="result_count_row"><p id="result_count" class="result_count ci_search"></p>' in page
    assert '<div id="ci_count_end" class="result_count_end"></div></div>' in page
    assert "line.textContent = data.countLine || '';" in page
    # it follows the Caste choice, and Show = One per species (countLinesOne)
    assert "var lines = state.one && data.countLinesOne ? data.countLinesOne : data.countLines;" in page
    assert "countLine.textContent = lines[state.view + '|' + state.caste] || '';" in page, "Compare images' line does not follow the Caste choice"
    java = read("src", "org", "calacademy", "antweb", "search", "CompareImages.java")
    assert 'data.put("countLine", countLine())' in java and 'data.put("countLines", countLines())' in java
    assert "ResultCounts.viewImages(" in java and "ResultCounts.compareImagesLines(" in java
    # the count line is not a heading: one h1 a page, and the lists' h2 is kept only for the old prepare pages
    assert '<p id="result_count" class="result_count"' in code(read(*SPECIMENS))
    assert '<p id="map_summary" class="result_count">' in code(read(*MAP))
    # the map's line is not written a second time over the map
    assert 'request.setAttribute("mapSummaryShown", Boolean.TRUE)' in read(*MAP)
    assert 'request.getAttribute("mapSummaryShown") == null' in read("web", "maps", "googleMapInclude.jsp")


def test_09_what_stands_at_the_right_end_of_the_count_line():
    page = code(read(*SPECIMENS))
    row = page[page.index('<div id="search_count_row" class="result_count_row">'):]
    row = row[:row.index("</div>\n<% } %>")]
    assert row.index('id="result_count"') < row.index('class="result_count_end"') < row.index("/search/searchPager.jsp"), "the pager is not at the right end of the count line"
    assert page.count("/search/searchPager.jsp") >= 2, "Previous and Next are not repeated under the list"
    view = code(read(*COMPARE))
    assert "countEnd.appendChild(pager)" in view, "View images' pager is not at the right end of its count line"
    assert "below.classList.add('ci_pager_bottom');" in view
    assert "a.id = 'ci_change_species';" in view and "end.appendChild(a);" in view, "Change species is not at the right end of Compare images' count line"
    assert "' species: '" not in view, 'Compare images still writes the line "3 species: A, B, C"'


def test_10_one_row_of_controls_in_a_fixed_order():
    page = code(read(*COMPARE))
    row = page[page.index('<div id="ci_controls" class="result_controls">'):page.index('<details id="ci_tips"')]
    ids = ["ci_show", "ci_views", "ci_castes", "ci_from", "ci_zoom", "ci_size", "ci_sorted"]
    places = [row.index('id="%s"' % i) for i in ids]
    assert places == sorted(places), "the controls are not in the order Show, View, Caste, From, Zoom, Size"
    # Compare images has the same Show switch as View images, not a lone button
    assert 'id="ci_one"' not in page and "getElementById('ci_one')" not in page
    assert ">One per taxon</button>" in row and ">All specimens</button>" in row and row.count("One per taxon</button>") == 1
    assert "showOne.addEventListener('click'" in page and "showAll.addEventListener('click'" in page
    assert "showOne.setAttribute('aria-pressed', state.one ? 'true' : 'false');" in page
    assert "var state = { view: 'h', caste: null, w: 0, fit: true, one: false," in page, "Compare images' default is no longer all specimens"
    # View images' order is said at the right end of the row, not in the count line
    assert "sorted.textContent = data.onePerSpecies ? 'Sorted by name' : 'Sorted by name, then code';" in page
    assert '<span id="ci_sorted" class="result_controls_end"></span>' in row
    # each labelled group stays whole when the row wraps
    top = read(*TOP)
    assert ".result_controls { clear:both; display:flex; flex-wrap:wrap;" in top and ".result_controls > * { flex:0 0 auto; }" in top
    # the field guide's options and the species list's Select all are their rows of controls
    assert '<div id="fg_options" class="result_controls">' in code(read(*GUIDE))
    taxon = code(read(*BY_TAXON))
    assert '<div id="tt_select" class="result_controls">' in taxon
    assert "ResultCounts.untickedHint(resultRank)" in taxon and "ResultCounts.tickHint(resultRank)" in taxon   # "Tick genera" on a list by genus (24 Dec 2026)
    assert 'id="tt_summary"' not in taxon, "the species list still has a second line of counts"
    for view in (COMPARE, GUIDE, BY_TAXON):
        text = code(read(*view))
        count, controls = text.index('class="result_count_row"'), text.index('class="result_controls"')
        assert count < controls, "/".join(view) + ": the controls are not under the count line"


def test_11_the_help_is_closed_behind_tips():
    page = code(read(*COMPARE))
    tips = page[page.index('<details id="ci_tips" class="result_tips">'):page.index("</details>")]
    assert "<summary>Tips</summary>" in tips, "no Tips disclosure"
    assert " open" not in tips[:tips.index(">")], "Tips opens by itself"
    # Compare images' paragraph, unchanged, and the place of the sentence on where the images come from
    assert '<p class="ci_help">Click an image to enlarge it<span class="ci_keys">; the arrow keys then step to the next taxon or specimen</span>. To compare one part (the eye, say), press Zoom all to one part' in tips
    assert "Then type specimens.</p>" in tips and '<p id="ci_from_line" class="ci_help" hidden></p>' in tips
    assert page.index('id="ci_controls"') < page.index('id="ci_tips"') < page.index('<div id="compare_images" tabindex="0">')
    # View images' paragraph is written into it by the script, unchanged
    assert "'One row per specimen. ')" in page and "'Checking an upload? Show only rows with something missing'" in page
    assert "var help = document.querySelector('#compare_images_page .ci_help');" in page
    # the same look as "How to search" on the search form
    form = read("web", "search", "advancedSearch-body.jsp")
    assert '<summary style="cursor:pointer; font-weight:bold; color:#556b83;">How to search' in form
    assert ".result_tips > summary { cursor:pointer; font-weight:bold; color:#556b83; }" in read(*TOP)
    # the From sentence is in the switch's tooltips, not a line of its own
    assert 'title="Images from all of AntWeb; a specimen this search finds is marked &quot;in this search&quot;."' in page
    assert 'title="Images of the specimens this search finds."' in page
    assert '<p id="ci_from_line" class="ci_search"' not in page


def test_12_a_view_with_nothing_to_show_says_so_in_its_count_line():
    empty = code(read("web", "search", "searchNoResults.jsp"))
    assert "Sorry, nothing matches your request." not in empty
    assert "ResultCounts.NO_SPECIMENS" in empty and ">Edit search</a>" not in empty   # once, in the Searched line (D-708)
    assert 'id="search_nothing" class="result_count_row"' in empty, "the id tests look for is gone"
    assert 'request.getAttribute("resultEmptyLine")' in empty
    java = read("src", "org", "calacademy", "antweb", "search", "ResultCounts.java")
    assert 'NO_SPECIMENS = "No specimens match this search."' in java
    assert '"None of these " + n(specimens) + " specimens has images."' in java
    assert '"None of these " + n(specimens) + " specimens has coordinates."' in java
    action = read("src", "org", "calacademy", "antweb", "search", "SearchAction.java")
    assert 'request.setAttribute("resultEmptyLine"' in action and "compare.noImagesLine()" in action
    images = read("src", "org", "calacademy", "antweb", "search", "CompareImages.java")
    assert ": ResultCounts.noImages(searchSpecimens);" in images   # a view opened from a list says its place instead (D-747)
    # a search without results has the heading and the Searched line, no tools, nothing below
    for view in (SPECIMENS, BY_TAXON):
        page = code(read(*view))
        # (the specimen list is also the page of a search that has to wait, which keeps its tools: review R6)
        # (a list by genus or subfamily counted by the database holds no specimens: ttFound, 25 Dec 2026)
        assert re.search(r"boolean rtTools = (\w+(\.getResults\(\)\.size\(\))? > 0( \|\| rtBusy)?|ttFound);", page), "/".join(view)
        assert "/search/searchNoResults.jsp" in page
    assert "if (rtTools) {" in code(read(*BAR))
    page = code(read(*COMPARE))
    assert '<div id="ci_top_rows"<%= ciEmpty ? " hidden style=\\"display:none\\"" : "" %>>' in page


def test_13_the_map_of_many_specimens_says_it_once():
    action = read("src", "org", "calacademy", "antweb", "search", "MapResultsAction.java")
    # (later on 22 Dec 2026: the line also says why a map of many specimens is not coloured by species, or reads like
    # the small map's when it is: tests/unit/test_map_mode.py)
    assert "int names = namesMapped(mappedCodes, searchResults);" in action
    assert "map.setSubtitle(ResultCounts.map(names, ticked, counts, map.getPointsDrawn(), !mapLocalities," in action
    assert "map.setNote(" not in action, "the yellow bar still repeats the line"
    page = code(read(*MAP))
    assert 'id="map_note"' in page, "no place left for a real warning"
    assert page.index(INCLUDE) < page.index('id="map_summary"') < page.index('id="map_note"')


def test_14_ids_that_scripts_and_tests_use_are_kept():
    bar = read(*BAR)
    for needed in ('id="ticked_note"', 'id="back_to_all"', 'id="tb_map"', 'id="results_tool_bar"', "function tbWithTicked(link)", "function tbTicked()"):
        assert needed in bar, needed
    assert 'id="view_heading"' in read(*TOP)
    page = read(*COMPARE)
    for needed in ('id="ci_show"', 'id="ci_show_one"', 'id="ci_show_all"', 'id="ci_from"', 'id="ci_views"', 'id="ci_castes"', 'id="ci_zoom"', 'id="ci_size"'):
        assert needed in page, needed
    assert 'id="ci_mode"' not in page and "getElementById('ci_mode')" not in page, "View images' mode is still in the heading"
    taxon = read(*BY_TAXON)
    bar = read(*BAR)   # the key of the ticks is made by the tool bar's tbTicksKey
    for needed in ('"tt_ticks:"', 'var SHOWN = ["imagesFrom", "fourth", "imgView"];'):
        assert needed in bar, needed
    for needed in ('id="tt_selectall"', 'id="tt_hint"', 'id="taxon_table"', 'tbTicksKey(location.search)'):
        assert needed in taxon, needed
    # the tool bar still keeps imagesFrom and a choice of Show between the views
    assert "SearchLinks.keptOne(request.getParameter(\"one\"))" in bar and "SearchLinks.baseQuery(ciQuery)" in bar


def test_15_the_tool_bar_is_on_no_page_that_is_not_a_result_view():
    """Taxon and place pages have tool rows of their own: nothing of this top part reaches them."""
    users = []
    for folder, _, files in os.walk(os.path.join(ROOT, "web")):
        for name in files:
            if not name.endswith(".jsp"):
                continue
            path = os.path.join(folder, name)
            with open(path, encoding="utf-8", errors="replace") as f:
                text = code(f.read())
            if "/search/resultTop.jsp" in text or "/search/compareImagesLink.jsp" in text:
                users.append(os.path.relpath(path, os.path.join(ROOT, "web")).replace(os.sep, "/"))
    assert sorted(users) == sorted(["search/resultTop.jsp", "search/advancedSearchResults-body.jsp", "search/advancedSearchResultsByTaxon-body.jsp",
                                    "search/compareImages-body.jsp", "search/fieldGuide-body.jsp", "search/placeRows-body.jsp", "dynamicMap-body.jsp"]), users
    # the map page of a taxon, a place or a specimen and the field guide of a taxon or a place keep their own headings
    page = code(read(*MAP))
    assert page.count(INCLUDE) == 1 and page.index("} else if (isSearch) {") < page.index(INCLUDE) < page.index("} else if (isSpecimen) {")
    guide = code(read(*GUIDE))
    assert guide.index("if (from_search) {") < guide.index(INCLUDE) < guide.index("} else if (region_fg) {")
    # a request that is not a view of a search gets the heading alone
    assert 'ciQuery.contains("searchMethod=")' in code(read(*BAR))


def test_16_the_flow_doc_describes_the_top_part():
    doc = read("docs", "flows", "search.md")
    for needed in ("search/resultTop.jsp", "ResultCounts", "Only the 3 ticked names", "Tips", "Download this table"):
        assert needed in doc, needed


def test_17_the_species_list_of_a_search_gets_the_new_count_line():
    """Found on staging, 22 Dec 2026: every search stores its heading in the request too (SearchState.keep), so the
    species list took 'a preparation counted it' for true and kept the old heading '27 species (from 4,565
    specimens)'. Only a Compare or Map preparation, which says so itself, keeps the old heading."""
    taxon = read(*BY_TAXON)
    assert 'request.getAttribute("resultSetPrepared") != null' in taxon
    assert "if (ttPrepared || !ttOfSearch)" in taxon
    assert 'preparedModifier.trim().length() > 0 || !ttOfSearch' not in taxon
    for action in ("PrepareCompareResultsAction.java", "PrepareMapResultsAction.java"):
        text = read("src", "org", "calacademy", "antweb", "search", action)
        assert text.count('request.setAttribute("resultSetModifier"') == text.count('request.setAttribute("resultSetPrepared", Boolean.TRUE)') > 0, action
    search = read("src", "org", "calacademy", "antweb", "search", "SearchAction.java")
    assert "resultSetPrepared" not in search



def test_18_ticks_on_a_list_of_ticked_names_are_not_taken_for_the_search():
    """Staging run, 22 Dec 2026: from the species list of three ticked names (ticked=1, the search had no name
    criterion) View images read "Searched: Genus is Mystrium · 3 names: A, B, C · Country is Madagascar". The
    tool bar's script took the list's own name criterion, the ticks, for the names of the whole search."""
    bar = read("web", "search", "compareImagesLink.jsp")
    assert "if (!/[?&]allName=/.test(raw) && !/[?&]ticked=1(&|$)/.test(raw)) {" in bar
    assert "if (!/[?&]allName=/.test(raw)) {" not in bar


def test_19_view_images_keeps_its_controls_on_one_row_with_zoom():
    """Run of #514, 23 Dec 2026: Zoom all to one part, new on View images, made its controls 1,091 px wide in a
    column of 976 px; "Sorted by name" went to a row of its own and the first result started 23 px lower (394 px,
    limit 380). On the pages of rows (View images, a pasted list of codes) the controls stand closer: Show, From,
    Zoom all to one part, Image size and the order are about 944 px in the site's font. Not on a phone, and not on
    Compare images, whose controls take more rows by design."""
    page = code(read(*COMPARE))
    style = page[page.index("<style>"):page.index("</style>")]
    rule = style[style.index("@media (min-width: 701px) {\n  #ci_controls.ci_one_row"):]
    rule = rule[:rule.index("\n}") + 2]
    for piece in ("#ci_controls.ci_one_row { gap:4px 10px; }", "#ci_controls.ci_one_row .ci_label { min-width:0; }",
                  "#ci_controls.ci_one_row button { padding:5px 7px; }", "#ci_controls.ci_one_row #ci_size { width:80px; }"):   # closer still, 23 Dec: "Sorted by name, then code"
        assert piece in rule, piece
    # set by the script of the pages of rows only, before anything is drawn
    rows = page[page.index("box.classList.add('ci_view');"):page.index("function showShot(c, n)")]
    assert "document.getElementById('ci_controls').classList.add('ci_one_row');" in rows
    assert page.count("classList.add('ci_one_row')") == 1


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
