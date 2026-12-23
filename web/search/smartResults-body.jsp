<%-- Body of search/smartResults.jsp: the names, places and specimen codes that match the text typed in the search box
     (request attributes awSearchText and smartSuggest, a search.SmartSuggest built by search.SmartSearch with up to
     SmartSuggest.PER_GROUP_LIST entries a group), each with its link, in the order of the box's groups; the typed
     text is shown escaped. Names: genera, then species and subspecies by the alphabet; when more match than are shown,
     a link (smart_all_names) opens the same page with all of them (&matches=names, up to SmartSuggest.ALL_NAMES). Links to the search page (filters.do) and Browse taxa. --%><%@ page language="java" %>
<%@ page errorPage = "/error.jsp" %>
<%@ page import="java.util.ArrayList" %>
<%@ page import="java.util.List" %>
<%@ page import="org.calacademy.antweb.search.SmartSuggest" %>
<%@ page import="org.calacademy.antweb.util.AntwebProps" %>
<%@ page import="org.calacademy.antweb.util.Html" %>
<%
    String domainApp = AntwebProps.getDomainApp();
    Object typedObject = request.getAttribute("awSearchText");
    String typed = typedObject == null ? "" : typedObject.toString();
    SmartSuggest found = (SmartSuggest) request.getAttribute("smartSuggest");
    List<String> nameLabels = new ArrayList<>(), placeLabels = new ArrayList<>();
    if (found != null) {
        for (SmartSuggest.Item i : found.names) nameLabels.add(i.label);
        for (SmartSuggest.Item i : found.places) placeLabels.add(i.label);
    }
%>
<%-- The Feedback button of the search and tool pages, at the right end of the heading row (22 Dec 2026). Before the
     list, not in it: tests read the list up to its first closing div. --%>
<div id="smart_feedback" style="float:right; margin:4px 0 0 16px;"><%@ include file="/common/feedbackButton.jsp" %></div>
<div class="wide_left aw-smart-results">
<h1>Search</h1>
<p class="aw-smart-typed">Matches for <b>&ldquo;<%= Html.esc(typed) %>&rdquo;</b>. Choose one, or type more in the search box.</p>
<%  if (found != null) {
      for (String kind : SmartSuggest.groupOrder(typed, nameLabels, placeLabels)) {
        List<SmartSuggest.Item> items = "combo".equals(kind) ? found.combos : "name".equals(kind) ? found.names
            : "place".equals(kind) ? found.places : found.codes;
        if (items.isEmpty()) continue;
        String heading = "combo".equals(kind) ? "Search" : "name".equals(kind) ? "Names" : "place".equals(kind) ? "Places" : "Specimens";
%>
<h3><%= heading %></h3>
<ul class="aw-smart-list aw-smart-<%= kind %>">
<%      for (SmartSuggest.Item item : items) { %>
  <li><a href="<%= Html.escAttr(domainApp + "/" + item.url) %>"><%= Html.esc(item.label) %></a></li>
<%      } %>
</ul>
<%      if ("name".equals(kind) && found.moreNames != null) { %>
<p class="aw-smart-more">The first <%= String.format(java.util.Locale.US, "%,d", items.size()) %> of <%= String.format(java.util.Locale.US, "%,d", found.namesTotal) %> names are shown. <a id="smart_all_names" href="<%= Html.escAttr(domainApp + "/" + found.moreNames.url) %>">Show all <%= String.format(java.util.Locale.US, "%,d", found.namesTotal) %> names</a>, or type more to narrow the list.<%-- the species list of every name that holds the typed text (review C7, 2026-12-21) --%> Or <a id="smart_species_list" rel="nofollow" href="<%= Html.escAttr(domainApp + "/advancedSearch.do?searchMethod=advancedSearch&advanced=true&family=formicidae&searchType=contains&name=" + Html.url(typed) + "&resultRank=species&output=list") %>">list every species whose name contains &ldquo;<%= Html.esc(typed) %>&rdquo;</a>.</p>
<%      } else if ("name".equals(kind) ? found.namesTotal > items.size() : items.size() >= SmartSuggest.PER_GROUP_LIST) { %>
<p class="aw-smart-more">The first <%= String.format(java.util.Locale.US, "%,d", items.size()) %> are shown. Type more to narrow the list.<% if ("name".equals(kind)) { %><%-- the species list of every name that holds the typed text (review C7, 2026-12-21) --%> Or <a id="smart_species_list" rel="nofollow" href="<%= Html.escAttr(domainApp + "/advancedSearch.do?searchMethod=advancedSearch&advanced=true&family=formicidae&searchType=contains&name=" + Html.url(typed) + "&resultRank=species&output=list") %>">list every species whose name contains &ldquo;<%= Html.esc(typed) %>&rdquo;</a>.<% } %></p>
<%      }
      }
    } %>
<p class="aw-smart-links">Not here? Try the <a href="<%= domainApp %>/filters.do">search page</a> or <a href="<%= domainApp %>/browse.do?name=formicidae&amp;rank=family&amp;project=allantwebants">Browse taxa</a>.</p>
</div>
