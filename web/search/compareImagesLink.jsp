<%-- Search results: the link to the same search as Compare images (output=compareImages; CompareImages, 2026-12-10).
     Included by the specimen list and the lists by taxon. --%><%
  {
    String ciQuery = org.calacademy.antweb.util.HttpUtil.getQueryStringNoQuestionMark(request);
    Object ciPaging = request.getAttribute("searchPaging");
    if ((ciQuery == null || ciQuery.isEmpty()) && ciPaging instanceof org.calacademy.antweb.search.SearchPaging)
        ciQuery = ((org.calacademy.antweb.search.SearchPaging) ciPaging).getQueryString();
    if (ciQuery != null && ciQuery.contains("searchMethod=")) {
        ciQuery = ciQuery.replaceAll("(^|&)(output|resultRank|sortBy|sortOrder|page)=[^&]*", "").replaceFirst("^&", "");
        String ciApp = org.calacademy.antweb.util.AntwebProps.getDomainApp();
        String ciEsc = org.calacademy.antweb.util.Html.escAttr(ciQuery);
%>
<style>
.compare_images_bar { clear: both; margin: 10px 0 12px; display: flex; flex-wrap: wrap; align-items: center; gap: 10px 14px; }
.compare_images_button { display: inline-block; background: #556b83; color: #fff !important; padding: 10px 18px; border-radius: 6px; font-weight: bold; font-size: 15px; text-decoration: none !important; }
.compare_images_button:hover, .compare_images_button:focus { background: #3f5268; }
#results_tool_bar { display: flex; flex-wrap: wrap; align-items: center; gap: 8px 10px; }
#results_tool_bar .tb_group { display: flex; flex-wrap: wrap; gap: 6px; }
#results_tool_bar .tb_sep { width: 1px; align-self: stretch; background: #ccc; margin: 0 4px; }
#results_tool_bar .tb_button { display: inline-block; padding: 8px 14px; border: 1px solid #556b83; border-radius: 6px; color: #556b83 !important; background: #fff; font-weight: bold; font-size: 15px; text-decoration: none !important; }
#results_tool_bar .tb_button:hover, #results_tool_bar .tb_button:focus { background: #eef2f6; }
#results_tool_bar .tb_current { background: #556b83; color: #fff !important; }
@media (max-width: 700px) { #results_tool_bar .tb_button { padding: 10px 12px; min-height: 40px; box-sizing: border-box; } #results_tool_bar .tb_sep { display: none; } }
</style>
<%-- One tool bar (results tools plan, Brian Fisher 18 Dec): ways to look at the results (List, View images, Map),
     then things made from them (Compare images, Field guide, Download). The search's criteria are kept in every link.
     Field guide and Download open the existing panels of this page (pageToolsSearch.jsp). --%>
<nav id="results_tool_bar" class="compare_images_bar" aria-label="Tools for these results">
  <span class="tb_group">
    <a id="tb_list" class="tb_button tb_current" aria-current="page" href="<%= ciApp %>/advancedSearch.do?<%= ciEsc %>&amp;output=list">List</a>
    <a id="tb_view_images" class="tb_button" href="<%= ciApp %>/advancedSearch.do?<%= ciEsc %>&amp;output=viewImages" title="Every image of these specimens, one row each: head, profile, dorsal, label, photographer">View images</a>
    <a id="tb_map" class="tb_button" href="<%= ciApp %>/advancedSearch.do?<%= ciEsc %>&amp;output=mapSpecimen" title="The specimens on a map">Map</a>
  </span>
  <span class="tb_sep" aria-hidden="true"></span>
  <span class="tb_group">
    <a id="tb_compare_images" class="tb_button" href="<%= ciApp %>/advancedSearch.do?<%= ciEsc %>&amp;output=compareImages" title="The images of up to 10 species side by side; with more, choose which">Compare images</a>
    <a id="tb_field_guide" class="tb_button" href="#fieldguide_tools" onclick="if (typeof showTools === 'function') { showTools('fieldguide_tools'); return false; }" title="A field guide of these species">Field guide</a>
    <a id="tb_download" class="tb_button" href="#download" onclick="if (typeof loadSearchResultsData === 'function') { loadSearchResultsData('<%= ciApp %>'); return false; }" title="Download these specimen records">Download</a>
  </span>
</nav>
<%  }
  } %>
