<%-- First / Previous / "Page 3 of 16" / Next / Last of the advanced search specimen list (included twice by
     advancedSearchResults-body.jsp, beside the count and under the list; it sets pagerPrevUrl, pagerNextUrl,
     pagerFirstUrl, pagerLastUrl, pagerPage and pagerPages). First and Last since 2026-12-21. The count itself
     ("Showing 1-200 of N") is in the page's heading only. nofollow: crawlers do not walk the pages. --%>
<% if (pagerPrevUrl != null || pagerNextUrl != null) { %>
<div class="search_pager" style="margin:8px 0;">
<% if (pagerFirstUrl != null) { %><a class="search_pager_first" rel="nofollow" href="<%= Html.escAttr(pagerFirstUrl) %>" title="The first page">First</a>&nbsp;&nbsp;&nbsp;<% } %><% if (pagerPrevUrl != null) { %><a class="search_pager_prev" rel="nofollow" href="<%= Html.escAttr(pagerPrevUrl) %>">&laquo; Previous</a>&nbsp;&nbsp;&nbsp;<% } %><span class="search_pager_page">Page <%= String.format("%,d", pagerPage) %> of <%= String.format("%,d", pagerPages) %></span><% if (pagerNextUrl != null) { %>&nbsp;&nbsp;&nbsp;<a class="search_pager_next" rel="nofollow" href="<%= Html.escAttr(pagerNextUrl) %>">Next &raquo;</a><% } %><% if (pagerLastUrl != null) { %>&nbsp;&nbsp;&nbsp;<a class="search_pager_last" rel="nofollow" href="<%= Html.escAttr(pagerLastUrl) %>" title="The last page">Last</a><% } %>
</div>
<% } %>
