<%-- What was searched, in one line under the heading of every result view of an advanced search, with a link back to
     the search form filled in from the same parameters (2026-12-21, Brian Fisher: a result page did not say what it
     was a result of, and changing the search meant starting again). The line is the request attribute
     searchSummaryLine (SearchAction, from AdvancedSearchAction.getSearchLine: "Genus is Tapinoma · Country is
     Madagascar"); the link is filters.do with the request's own parameters (SearchLinks.formQuery), which
     filters-body.jsp reads to fill its fields. Included by the tool bar (compareImagesLink.jsp), so it is on every
     view. Tests: tests/unit/test_result_views.py, ResultViewsTest. --%><%
  {
    Object ssLine = request.getAttribute("searchSummaryLine");
    String ssQuery = org.calacademy.antweb.util.HttpUtil.getQueryStringNoQuestionMark(request);
    if (ssQuery != null && ssQuery.contains("searchMethod=")) {
        String ssText = ssLine instanceof String ? ((String) ssLine).trim() : "";
        request.setAttribute("searchSummaryShown", Boolean.TRUE);   // searchNoResults.jsp does not repeat it
        String ssEdit = org.calacademy.antweb.util.AntwebProps.getDomainApp() + "/filters.do?" + org.calacademy.antweb.search.SearchLinks.formQuery(ssQuery);
%>
<p id="search_summary" style="clear:both; margin:6px 0 8px; font-size:14px; color:#333; overflow-wrap:anywhere;"><% if (!ssText.isEmpty()) { %><span id="search_summary_label" style="color:#666">Searched:</span> <span id="search_summary_text"><%= org.calacademy.antweb.util.Html.esc(ssText) %></span> &nbsp; <% } %><a id="edit_search" href="<%= org.calacademy.antweb.util.Html.escAttr(ssEdit) %>" title="Open the search form with these criteria filled in">Edit search</a></p>
<%  }
  } %>
