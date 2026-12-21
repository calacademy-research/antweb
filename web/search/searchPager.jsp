<%-- Previous / Next links of the advanced search specimen list (included twice by advancedSearchResults-body.jsp,
     beside the count and under the list; it sets pagerPrevUrl and pagerNextUrl). The count itself ("Showing 1-200 of
     N") is in the page's heading only (2026-12-21). nofollow: crawlers do not walk the pages. --%>
<% if (pagerPrevUrl != null || pagerNextUrl != null) { %>
<div class="search_pager" style="margin:8px 0;">
<% if (pagerPrevUrl != null) { %><a class="search_pager_prev" rel="nofollow" href="<%= Html.escAttr(pagerPrevUrl) %>">&laquo; Previous</a><% } %><% if (pagerPrevUrl != null && pagerNextUrl != null) { %>&nbsp;&nbsp;&nbsp;<% } %><% if (pagerNextUrl != null) { %><a class="search_pager_next" rel="nofollow" href="<%= Html.escAttr(pagerNextUrl) %>">Next &raquo;</a><% } %>
</div>
<% } %>
