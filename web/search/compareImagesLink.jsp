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
<style>
.compare_images_bar { clear: both; margin: 10px 0 12px; display: flex; flex-wrap: wrap; align-items: center; gap: 10px 14px; }
.compare_images_button { display: inline-block; background: #556b83; color: #fff !important; padding: 10px 18px; border-radius: 6px; font-weight: bold; font-size: 15px; text-decoration: none !important; }
.compare_images_button:hover, .compare_images_button:focus { background: #3f5268; }
.compare_images_bar span { color: #444; font-size: 14px; }
</style>
<p class="compare_images_link compare_images_bar"><a id="view_images_link" class="compare_images_button" href="<%= org.calacademy.antweb.util.AntwebProps.getDomainApp() %>/advancedSearch.do?<%= org.calacademy.antweb.util.Html.escAttr(ciQuery) %>&amp;output=viewImages">View images</a><span>every image of these specimens, one row each: head, profile, dorsal, label, photographer</span></p>
<p class="compare_images_link compare_images_bar"><a id="compare_images_link" class="compare_images_button" href="<%= org.calacademy.antweb.util.AntwebProps.getDomainApp() %>/advancedSearch.do?<%= org.calacademy.antweb.util.Html.escAttr(ciQuery) %>&amp;output=compareImages">Compare images</a><span>the images of these species side by side: head, profile, dorsal; worker, queen, male (up to 10 species)</span></p>
<%  }
  } %>
