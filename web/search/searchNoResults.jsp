<%-- A search that finds nothing (2026-12-21, Brian Fisher and the reviewers): the page said only "Sorry, nothing
     matches your request." It now says what was searched and links Edit search (search/searchSummary.jsp, unless the
     including page has shown that line already: request attribute searchSummaryShown), and gives the hints that
     apply (request attribute searchHints, from SearchHints.of: a date that is only a year, a collector written with
     initials). searchEmptyNote (SearchAction) says more when the search has specimens but the view has nothing to
     show. Included by the specimen list, the lists by taxon, View images and Compare images, and the field guide of a
     search. Tests: tests/unit/test_result_views.py, ResultViewsTest, tests/e2e/test_lucas_feedback.py. --%>
<div id="search_no_results" style="clear:both; margin:10px 0;">
<% if (request.getAttribute("searchSummaryShown") == null) { %>
<%@ include file="/search/searchSummary.jsp" %>
<% } %>
<div id="search_nothing">
    Sorry, nothing matches your request.<% if (request.getAttribute("searchEmptyNote") != null) { %> <%= org.calacademy.antweb.util.Html.esc((String) request.getAttribute("searchEmptyNote")) %><% } %>
</div>
<%
  {
    Object snrHints = request.getAttribute("searchHints");
    if (snrHints instanceof java.util.List && !((java.util.List) snrHints).isEmpty()) { %>
<ul id="search_hints" style="margin:10px 0; padding:8px 12px 8px 28px; border-left:4px solid #c8a200; background:#fff8dc; list-style:disc;">
<%    for (Object snrHint : (java.util.List) snrHints) { %>
  <li><%= org.calacademy.antweb.util.Html.esc(String.valueOf(snrHint)) %></li>
<%    } %>
</ul>
<%  }
  } %>
</div>
