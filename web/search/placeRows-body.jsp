<%-- Body of search/placeRows.jsp: one row a recorded locality (code, name, country, adm1, coordinates, collections,
     specimens) or one a collection code of a search, 500 a page, by country, adm1 and locality name. The numbers are
     those over the map of the same search (MapCounts); the specimen number of a row with a code opens those specimens. --%><%@ page errorPage = "/error.jsp" %>
<%@ page import="org.calacademy.antweb.*" %>
<%@ page import="org.calacademy.antweb.util.*" %>
<%@ page import="org.calacademy.antweb.search.*" %>
<%
    PlaceRows placeRows = (PlaceRows) request.getAttribute("placeRows");
    if (placeRows == null) return;
    boolean byCollection = placeRows.byCollection();
    String rtHeading = byCollection ? "Collections" : "Localities";
    boolean rtTools = true;
    String prQuery = HttpUtil.getQueryStringNoQuestionMark(request);
    String prApp = AntwebProps.getDomainApp();
    int prPage = Math.min(SearchPaging.pageFromParam(request.getParameter(SearchPaging.PAGE_PARAM)), placeRows.lastPage());
    String prLine = placeRows.line();
    if (request.getAttribute("resultTruncatedAt") instanceof Integer) prLine = ResultCounts.truncated(prLine, (Integer) request.getAttribute("resultTruncatedAt"));
    int pagerPage = prPage, pagerPages = placeRows.lastPage();
    String prPath = prApp + "/advancedSearch.do";
    String pagerPrevUrl = prPage > 1 ? SearchPaging.pageUrl(prPath, prQuery, prPage - 1) : null;
    String pagerFirstUrl = prPage > 1 ? SearchPaging.pageUrl(prPath, prQuery, 1) : null;
    String pagerNextUrl = prPage < pagerPages ? SearchPaging.pageUrl(prPath, prQuery, prPage + 1) : null;
    String pagerLastUrl = prPage < pagerPages ? SearchPaging.pageUrl(prPath, prQuery, pagerPages) : null;
%>
<div id="page_contents">
<%@ include file="/search/resultTop.jsp" %>
<style>
table.pr { border-collapse: collapse; font-size: 13px; }
table.pr th { text-align: left; border-bottom: 2px solid #b8c0c4; padding: 4px 12px 4px 4px; white-space: nowrap; }
table.pr td { padding: 3px 12px 3px 4px; border-bottom: 1px solid #e6eaec; vertical-align: top; overflow-wrap: break-word; }
table.pr .pr_name { min-width: 11em; }
table.pr .pr_n { text-align: right; white-space: nowrap; }
table.pr .pr_at { white-space: nowrap; }
</style>
<div class="result_count_row"><p id="place_rows_line" class="result_count"><%= Html.esc(prLine) %></p>
<span class="result_count_end"><a id="place_rows_other" rel="nofollow" href="<%= Html.escAttr(prPath + "?" + SearchLinks.baseQuery(prQuery) + "&resultRank=specimen&output=" + (byCollection ? Output.LOCALITIES : Output.COLLECTIONS)) %>"><%= byCollection ? "View localities" : "View collections" %></a> &nbsp; <a href="<%= Html.escAttr(prApp + "/mapCounts.do") %>">How are these counted?</a></span></div>
<%@ include file="/search/searchPager.jsp" %>
<div class="aw-say-scroll"><table class="pr" id="place_rows">
<thead><tr><%= byCollection ? "<th>Collection code</th><th>Date collected</th>" : "<th>Locality code</th>" %><th>Locality</th><th>Country</th><th>Adm1</th><th>Coordinates</th><%= byCollection ? "" : "<th class=\"pr_n\">Collections</th>" %><th class="pr_n">Specimens</th></tr></thead>
<tbody>
<%  for (PlaceRows.Row row : placeRows.page(prPage)) {
        // the specimens of the row: the same search with the code
        java.util.Map<String, String> only = new java.util.LinkedHashMap<>();
        if (byCollection) { only.put("collectionCodeSearchType", "equals"); only.put("collectionCode", row.code); }
        else if (!row.code.isEmpty()) { only.put("localityCodeSearchType", "equals"); only.put("localityCode", row.code); }
        // a code with a blank or a comma is read as a list of codes by the search: no link then; nor without a code
        String rowHref = row.code.isEmpty() || row.code.matches("(?s).*[\\s,;].*") ? null : prPath + "?" + SearchLinks.narrowed(prQuery, only, "on".equals(request.getParameter("imagesOnly")));
        String n = Formatter.commaFormat(row.specimens); %>
<tr><td><% if (!row.code.isEmpty()) { %><a href="<%= Html.escAttr(prApp + (byCollection ? "/collection.do?name=" : "/locality.do?code=") + Html.url(row.code)) %>"><%= Html.esc(row.code) %></a><% } else { %>no code<% } %></td>
<%      if (byCollection) { %><td class="pr_at"><%= Html.esc(row.date) %></td><% } %>
<td class="pr_name"><%= Html.esc(row.name) %></td><td><%= Html.esc(row.country) %></td><td><%= Html.esc(row.adm1) %></td><td class="pr_at"<%= row.points.size() > 1 ? " title=\"" + Html.escAttr(String.join("; ", row.points)) + "\"" : "" %>><%= Html.esc(row.coordinates()) %></td>
<%      if (!byCollection) { %><td class="pr_n"><%= Formatter.commaFormat(row.collections.size()) %></td><% } %>
<td class="pr_n"><% if (rowHref == null) { %><%= n %><% } else { %><a rel="nofollow" href="<%= Html.escAttr(rowHref) %>"><%= n %></a><% } %></td></tr>
<%  } %>
</tbody></table></div>
<%@ include file="/search/searchPager.jsp" %>
</div>
