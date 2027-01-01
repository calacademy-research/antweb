<%-- What was searched, in one line under the heading of every result view of an advanced search, with a link back to
     the search form filled in from the same parameters (2026-12-21, Brian Fisher: a result page did not say what it
     was a result of, and changing the search meant starting again). The line is the request attribute
     searchSummaryLine (SearchAction, from AdvancedSearchAction.getSearchLine: "Genus is Tapinoma · Country is
     Madagascar"); the link is filters.do with the request's own parameters (SearchLinks.formQuery), which
     filters-body.jsp reads to fill its fields. Included by the tool bar (compareImagesLink.jsp), so it is on every
     view. Tests: tests/unit/test_result_views.py, test_result_top.py, ResultViewsTest. --%><%
  {
    Object ssLine = request.getAttribute("searchSummaryLine");
    String ssQuery = org.calacademy.antweb.util.HttpUtil.getQueryStringNoQuestionMark(request);
    if (ssQuery != null && ssQuery.contains("searchMethod=")) {
        String ssText = ssLine instanceof String ? ((String) ssLine).trim() : "";
        // the line with its names and places linked (AdvancedSearchAction.getSearchLineHtml escapes every part)
        Object ssHtml = request.getAttribute("searchSummaryHtml");
        request.setAttribute("searchSummaryShown", Boolean.TRUE);   // searchNoResults.jsp does not repeat it
        String ssImagesPage = org.calacademy.antweb.search.SearchLinks.imagesPage(request.getParameter(org.calacademy.antweb.search.SearchLinks.IMAGES_PAGE));
        String ssEdit = org.calacademy.antweb.util.AntwebProps.getDomainApp() + "/filters.do?" + org.calacademy.antweb.search.SearchLinks.formQuery(ssQuery);
%>
<%-- Row 2 of the top part (22 Dec 2026): "Searched: <the search as typed>   Edit search" and, at the right end of the
     same line, the Feedback button (it had a line of its own under the tools). A div, not a p: the button's dialog
     and form are blocks. On a view narrowed by ticks the line still shows the whole search
     (AdvancedSearchAction.getSearchLineOfAll); the notice under it names the ticked names. --%>
<div id="search_summary" style="clear:both; display:flex; flex-wrap:wrap; align-items:baseline; gap:2px 16px; margin:6px 0 8px; font-size:14px; color:#333;"><span id="search_summary_line" style="flex:1 1 auto; min-width:0; overflow-wrap:anywhere;"><% if (ssImagesPage != null) { %><a id="back_to_images_page" href="<%= org.calacademy.antweb.util.Html.escAttr(org.calacademy.antweb.util.AntwebProps.getDomainApp() + "/" + ssImagesPage) %>">&lt; Back to the Images page</a> &nbsp; <% } %><% if (!ssText.isEmpty()) { %><span id="search_summary_label" style="color:#666">Searched:</span> <span id="search_summary_text"><%= ssHtml instanceof String ? (String) ssHtml : org.calacademy.antweb.util.Html.esc(ssText) %></span> &nbsp; <% } %><a id="edit_search" href="<%= org.calacademy.antweb.util.Html.escAttr(ssEdit) %>" title="Open the search form with these criteria filled in">Edit search</a></span><span id="search_feedback" style="margin-left:auto;"><%@ include file="/common/feedbackButton.jsp" %></span></div>
<%      // the address names a list of names (D-747) and this view is a specimen search: said on every view (D-SYS-1)
        String ssLeft = org.calacademy.antweb.search.Inventory.leftLine(request.getParameterMap());
        if (ssLeft != null) { %><p id="list_left" style="clear:both; margin:0 0 8px; font-size:14px;"><%= org.calacademy.antweb.util.Html.esc(ssLeft) %></p>
<%      }
    }
  } %>
