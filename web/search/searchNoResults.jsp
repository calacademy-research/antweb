<%-- A search that finds nothing (2026-12-21, Brian Fisher and the reviewers): the page said only "Sorry, nothing
     matches your request." It now says "No specimens match this search." (22 Dec 2026), what was searched and links Edit search once (search/searchSummary.jsp, unless the
     including page has shown that line already: request attribute searchSummaryShown), and gives the hints that
     apply (request attribute searchHints, from SearchHints.of: a date that is only a year, a collector written with
     initials). searchEmptyNote (SearchAction) says more when the search has specimens but the view has nothing to
     show. Included by the specimen list, the lists by taxon, View images and Compare images, and the field guide of a
     search. Tests: tests/unit/test_result_views.py, ResultViewsTest, tests/e2e/test_lucas_feedback.py. --%>
<div id="search_no_results" style="clear:both; margin:10px 0;">
<% if (request.getAttribute("searchSummaryShown") == null) { %>
<%@ include file="/search/searchSummary.jsp" %>
<% } %>
<%-- The count line of a view with nothing to show (22 Dec 2026; it read "Sorry, nothing matches your request."): "No
     specimens match this search." (Edit search stands in the Searched line above and only there: Brian Fisher, 26 Dec 2026), or what the view lacks when the search has specimens (request
     attribute resultEmptyLine: "None of these 4,565 specimens has images."; searchEmptyNote for the field guide).
     Nothing follows it but the hints. --%>
<%
  {
    Object snrLine = request.getAttribute("resultEmptyLine");
    if (!(snrLine instanceof String)) snrLine = request.getAttribute("searchEmptyNote");
    boolean snrNone = !(snrLine instanceof String) || org.calacademy.antweb.search.ResultCounts.NO_SPECIMENS.equals(snrLine);
    String snrQuery = org.calacademy.antweb.util.HttpUtil.getQueryStringNoQuestionMark(request);
%>
<%
    // A search for ants only that finds nothing, while other families match (Brian Fisher, 23 Dec 2026, D-568): one
    // sentence, "No ants found. 12 specimens in other families match: show them.", which is then the count line: the
    // page said "No specimens match this search." and under it that 12 match (final review, 24 Dec 2026). One count,
    // made only here (search.OtherFamilies).
    String snrOther = snrNone && request.getAttribute("resultBusy") == null
        ? org.calacademy.antweb.search.OtherFamilies.html(request, application, org.calacademy.antweb.util.AntwebProps.getDomainApp(), "") : "";
    // a type search by name that finds nothing: whether the other fields leave the types out or AntWeb has none (D-710)
    String snrTypes = snrNone && snrOther.isEmpty() && request.getAttribute("resultBusy") == null
        ? org.calacademy.antweb.search.TypesNote.html(request, application, org.calacademy.antweb.util.AntwebProps.getDomainApp()) : "";
    if (!snrTypes.isEmpty()) { %>
<%-- one block: the row sets its children side by side --%><div id="search_nothing" class="result_count_row"><div id="types_note" style="font-size:15px;"><%= snrTypes %></div>
</div>
<%  } else if (!snrOther.isEmpty()) { %>
<div id="search_nothing" class="result_count_row"><%= snrOther %></div>
<%  } else { %>
<div id="search_nothing" class="result_count_row"><p class="result_count" style="margin:0; font-size:15px; font-weight:bold;"><%= snrNone ? org.calacademy.antweb.search.ResultCounts.NO_SPECIMENS : org.calacademy.antweb.util.Html.esc((String) snrLine) %><%
    // a visitor's search that has to wait (SearchAction.busy): the same address again
    if (request.getAttribute("resultBusy") != null && snrQuery != null) { %> &nbsp;<a id="try_again" rel="nofollow" style="font-weight:normal;" href="<%= org.calacademy.antweb.util.Html.escAttr(org.calacademy.antweb.util.AntwebProps.getDomainApp() + "/advancedSearch.do?" + snrQuery) %>">Try again</a><% } %></p></div>
<%  }
    if (snrNone && request.getAttribute("resultBusy") == null) { %>
<%-- Country = Port of Entry (Brian Fisher, 23 Dec 2026): no specimen has that country; where interceptions are listed --%>
<%= org.calacademy.antweb.search.PortOfEntry.html(request, org.calacademy.antweb.util.AntwebProps.getDomainApp()) %>
<%-- an old name (a synonym, an obsolete combination ...): what it is, the search for the current valid name, AntCat (D-706) --%>
<%= org.calacademy.antweb.search.OldNameNote.html(request) %>
<%  }
  } %>
<%
  {
    // the hints are for a search that finds nothing, not for one that has to wait
    Object snrHints = request.getAttribute("resultBusy") != null ? null : request.getAttribute("searchHints");
    if (snrHints instanceof java.util.List && !((java.util.List) snrHints).isEmpty()) { %>
<ul id="search_hints" style="margin:10px 0; padding:8px 12px 8px 28px; border-left:4px solid #c8a200; background:#fff8dc; list-style:disc;">
<%    for (Object snrHint : (java.util.List) snrHints) { %>
  <li><%= org.calacademy.antweb.util.Html.esc(String.valueOf(snrHint)) %></li>
<%    } %>
</ul>
<%  }
  } %>
</div>
