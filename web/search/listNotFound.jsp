<%-- Search results: the names or codes of a pasted list that found no specimens in this search (request
     searchListNotFound, set by SearchAction from AdvancedSearch.listsNotFound; escaped there). 2026-12-09. --%><%
  {
    Object snfNotes = request.getAttribute("searchListNotFound");
    if (snfNotes instanceof java.util.List) {
      int snfNumber = 0;
      for (Object snfNote : (java.util.List) snfNotes) { %>
<p id="search_list_not_found<%= snfNumber++ == 0 ? "" : "_" + snfNumber %>" class="search_list_not_found" style="clear:both; margin:8px 0; padding:6px 10px; border-left:4px solid #c8a200; background:#fff8dc; overflow-wrap:anywhere;"><%= snfNote %></p>
<%    }
    }
  } %>
