<%-- Search results: the link to the same search as Compare images (output=compareImages; CompareImages, 2026-12-10).
     Included by the specimen list and the lists by taxon. --%><%
  {
    String ciQuery = org.calacademy.antweb.util.HttpUtil.getQueryStringNoQuestionMark(request);
    Object ciPaging = request.getAttribute("searchPaging");
    if ((ciQuery == null || ciQuery.isEmpty()) && ciPaging instanceof org.calacademy.antweb.search.SearchPaging)
        ciQuery = ((org.calacademy.antweb.search.SearchPaging) ciPaging).getQueryString();
    if (ciQuery != null && ciQuery.contains("searchMethod=")) {
        ciQuery = ciQuery.replaceAll("(^|&)(output|resultRank|sortBy|sortOrder|page)=[^&]*", "").replaceFirst("^&", "");
%>
<p class="compare_images_link" style="clear:both; margin:6px 0;"><a id="compare_images_link" href="<%= org.calacademy.antweb.util.AntwebProps.getDomainApp() %>/advancedSearch.do?<%= org.calacademy.antweb.util.Html.escAttr(ciQuery) %>&amp;output=compareImages">Compare images</a>: the images of these species side by side (up to 10 species).</p>
<%  }
  } %>
