<%-- ONE TOP PART for the seven result views of a search (Specimens, Species list, View images, Map, Compare images,
     Field guide, and what Download gives; approved by Brian Fisher, 22 Dec 2026: the views had grown apart, the
     first result started between 303 and 532 px from the top of the page). This include writes rows 1 to 4, always
     in this order, for every view, so they cannot drift apart again:
       1 the heading: the view's name only (h1#view_heading; View images' mode is said by its Show switch),
       2 the Searched line: the search as typed, Edit search and, at its right end, Feedback (search/searchSummary.jsp),
       3 the notice bar, only on a view narrowed by ticks (#ticked_note, #back_to_all),
       4 the tools (#results_tool_bar; rows 2 to 4 are search/compareImagesLink.jsp).
     Each view then writes, directly under it and with the styles given here: 5 its count line (.result_count_row
     with p.result_count, the text from search.ResultCounts; a link or the pager at the right end, .result_count_end),
     6 one row of controls (.result_controls) and 7 its help closed behind "Tips" (details.result_tips, the pattern
     of "How to search" on the search form, search/advancedSearch-body.jsp).
     The includer declares before the include: String rtHeading (the heading, HTML) and boolean rtTools (false for a
     search without results: no tools). A request that is not a view of a search (no searchMethod= in its address:
     rows posted to fieldGuideResults.do, the old prepare pages) gets the heading alone.
     Included by search/advancedSearchResults-body.jsp, advancedSearchResultsByTaxon-body.jsp, compareImages-body.jsp
     (View images and Compare images), fieldGuide-body.jsp (the field guide of a search) and dynamicMap-body.jsp (the
     map of a search). Docs: docs/flows/search.md. Tests: tests/unit/test_result_top.py, ResultCountsTest,
     tests/e2e/test_browser.py (test_every_result_view_has_the_same_top_part and the tests after it). --%>
<style>
/* No new colours or controls: the slate blue of the tools, the notice of the ticked names, the switches of the views. */
#result_top h1 { float:none; padding-right:0; margin:0 0 2px; }   /* the same gap to the Searched line on every view (it was 37 or 43 px) */
#result_top .result_notice { clear:both; margin:6px 0 8px; padding:6px 10px; border-left:4px solid #556b83; background:#eef2f6; font-size:14px; overflow-wrap:anywhere; }
/* the count line: one size and weight on every view (it was a heading on the lists, a small grey line elsewhere) */
.result_count_row { clear:both; display:flex; flex-wrap:wrap; align-items:baseline; gap:2px 20px; margin:6px 0; }
.result_count_row .result_count { flex:1 1 auto; min-width:0; margin:0; padding:0; float:none; font-size:15px; font-weight:bold; color:#253035; overflow-wrap:anywhere; }
.result_count_row .result_count a { font-weight:normal; }
.result_count_row .result_count_end { margin-left:auto; font-size:13px; font-weight:normal; }
.result_count_row .result_count_end:empty { display:none; }
.result_count_row .search_pager, .result_count_row .ci_pager { margin:0 !important; float:none; }
/* the controls: one row, each labelled group whole when the row wraps */
.result_controls { clear:both; display:flex; flex-wrap:wrap; align-items:center; gap:8px 24px; margin:6px 0; font-size:13px; }
.result_controls > * { flex:0 0 auto; }
.result_controls .result_controls_end { margin-left:auto; color:#555; }
/* the help of a view, closed at first (the search form's "How to search") */
.result_tips { clear:both; margin:6px 0; }
.result_tips > summary { cursor:pointer; font-weight:bold; color:#556b83; }
.result_tips p { margin:6px 0; color:#555; }
/* red-flagged specimens not shown: a quiet line over the count line (no new colour) */
#result_top .result_red_flags { clear:both; margin:6px 0 0; font-size:13px; color:#555; }
/* a red-flagged row of the Specimens view, when the search shows them: the word, outlined in the red of the specimen
   page's Red Flag (View images and Compare images: .ci_red_flag, the same look) */
.red_flagged_mark { display:inline-block; border:1px solid #b00020; color:#b00020; background:#fff; border-radius:3px; padding:0 5px; font-size:12px; line-height:1.4; white-space:nowrap; }
@media (max-width: 760px) { .result_count_row .result_count { font-size:14px; } .result_tips > summary { padding:8px 0; } }
</style>
<div id="result_top">
<h1 id="view_heading"><%= rtHeading %></h1>
<%@ include file="/search/compareImagesLink.jsp" %>
<%-- Red-flagged specimens the search left out (Brian Fisher, 23 Dec 2026: "When some are left out, say so in one
     line with a link, for example '12 red-flagged specimens not shown: show them.'"): one line under the tools,
     directly over the view's count line, on every view; none when no specimen was left out. The number is the
     request attribute redFlaggedNotShown (SearchAction, AdvancedSearch.countRedFlaggedNotShown: exact for this
     search); the link is this request's own address with red-flagged specimens shown, from the first page
     (SearchLinks.withRedFlagged). Words: ResultCounts.redFlaggedNotShown. --%><%
  {
    Object rfCount = request.getAttribute("redFlaggedNotShown");
    String rfQuery = org.calacademy.antweb.util.HttpUtil.getQueryStringNoQuestionMark(request);
    String rfWords = rfCount instanceof Integer ? org.calacademy.antweb.search.ResultCounts.redFlaggedNotShown((Integer) rfCount) : null;
    String rfOutput = request.getParameter("output");
    if (rfWords != null && rfOutput != null && rfOutput.startsWith("map")) {   // the Map marks them (D-718)
%><p id="red_flags_not_shown" class="result_red_flags"><%= org.calacademy.antweb.util.Html.esc(org.calacademy.antweb.search.ResultCounts.redFlaggedOnMap((Integer) rfCount)) %></p><%
    } else if (rfWords != null && rfQuery != null && rfQuery.contains("searchMethod=")) {
        String rfHref = org.calacademy.antweb.util.AntwebProps.getDomainApp() + "/advancedSearch.do?" + org.calacademy.antweb.search.SearchLinks.withRedFlagged(rfQuery);
%><p id="red_flags_not_shown" class="result_red_flags"><%= org.calacademy.antweb.util.Html.esc(rfWords) %> <a id="red_flags_show" rel="nofollow" href="<%= org.calacademy.antweb.util.Html.escAttr(rfHref) %>"><%= org.calacademy.antweb.search.ResultCounts.redFlaggedShowLink((Integer) rfCount) %></a> or <a id="red_flags_only" rel="nofollow" href="<%= org.calacademy.antweb.util.Html.escAttr(org.calacademy.antweb.util.AntwebProps.getDomainApp() + "/advancedSearch.do?" + org.calacademy.antweb.search.SearchLinks.onlyRedFlagged(rfQuery)) %>"><%= org.calacademy.antweb.search.ResultCounts.redFlaggedOnlyLink((Integer) rfCount) %></a>.</p><%
    } else if (rfQuery != null && rfQuery.contains("searchMethod=")   // they are shown: the way back (review of #557, 29 Dec 2026); a list of codes always shows every code
        && org.calacademy.antweb.home.SpecimenDb.FLAG_INCLUDE.equals(request.getParameter("redFlagOption"))
        && !org.calacademy.antweb.search.AdvancedSearch.isSpecimenCodeList(request.getParameter("specimenCode"), request.getParameter("specimenCodeSearchType"))) {
%><p id="red_flags_shown" class="result_red_flags">Red-flagged specimens shown: <a id="red_flags_hide" rel="nofollow" href="<%= org.calacademy.antweb.util.Html.escAttr(org.calacademy.antweb.util.AntwebProps.getDomainApp() + "/advancedSearch.do?" + org.calacademy.antweb.search.SearchLinks.withoutRedFlagged(rfQuery)) %>">hide them</a>.</p><%
    }
  } %>
</div>
