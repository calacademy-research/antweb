<%-- Search results: the names or codes of a pasted list that found no specimens in this search (request
     searchListNotFound, set by SearchAction from AdvancedSearch.listsNotFound; escaped there). 2026-12-09. --%><%
  Object searchListNotFound = request.getAttribute("searchListNotFound");
  if (searchListNotFound instanceof java.util.List) {
    for (Object note : (java.util.List) searchListNotFound) { %>
<p id="search_list_not_found" class="search_list_not_found" style="clear:both; margin:8px 0; padding:6px 10px; border-left:4px solid #c8a200; background:#fff8dc; overflow-wrap:anywhere;"><%= note %></p>
<%  }
  } %>
