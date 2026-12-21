<%-- The tool bar of an advanced search's result views: Specimens, Species list, View images, Map | Compare images,
     Field guide, Download. The same bar on every view (2026-12-21, Brian Fisher: View images, the map, Compare images
     and the field guide had none, so the only way on was the browser's Back): the specimen list, the lists by taxon,
     View images and Compare images (compareImages-body.jsp), the map of a search (dynamicMap-body.jsp) and the field
     guide of a search (fieldGuide-body.jsp). Each button is the SAME search in another view: the request's own
     parameters (SearchLinks.baseQuery: all but the view's own; the sort is kept), never the session. The button of
     the view shown is marked. Tests: tests/unit/test_result_views.py, test_compare_images_button.py, ResultViewsTest. --%><%
  {
    String ciQuery = org.calacademy.antweb.util.HttpUtil.getQueryStringNoQuestionMark(request);
    Object ciPaging = request.getAttribute("searchPaging");
    if ((ciQuery == null || ciQuery.isEmpty()) && ciPaging instanceof org.calacademy.antweb.search.SearchPaging)
        ciQuery = ((org.calacademy.antweb.search.SearchPaging) ciPaging).getQueryString();
    if (ciQuery != null && ciQuery.contains("searchMethod=")) {
        ciQuery = org.calacademy.antweb.search.SearchLinks.baseQuery(ciQuery);
        String ciApp = org.calacademy.antweb.util.AntwebProps.getDomainApp();
        String ciEsc = org.calacademy.antweb.util.Html.escAttr(ciQuery);
        // the view shown: specimens, species (genera, subfamilies) when resultRank is not specimen (Brian 2026-12-20),
        // View images, the map, Compare images or the field guide
        String ciCurrent = org.calacademy.antweb.search.SearchLinks.current(request.getParameter("output"), request.getParameter("resultRank"));
        boolean ciByTaxon = "species".equals(ciCurrent);
        boolean ciOnList = ciByTaxon || "list".equals(ciCurrent);
        String ciMark = " aria-current=\"page\"";   // the style marks it too (.tb_button[aria-current])
%>
<%@ include file="/search/searchSummary.jsp" %>
<style>
.compare_images_bar { clear: both; margin: 10px 0 12px; display: flex; flex-wrap: wrap; align-items: center; gap: 10px 14px; }
.compare_images_button { display: inline-block; background: #556b83; color: #fff !important; padding: 10px 18px; border-radius: 6px; font-weight: bold; font-size: 15px; text-decoration: none !important; }
.compare_images_button:hover, .compare_images_button:focus { background: #3f5268; }
#results_tool_bar { display: flex; flex-wrap: wrap; align-items: center; gap: 8px 10px; }
#results_tool_bar .tb_group { display: flex; flex-wrap: wrap; gap: 6px; }
#results_tool_bar .tb_sep { width: 1px; align-self: stretch; background: #ccc; margin: 0 4px; }
#results_tool_bar .tb_button { display: inline-block; padding: 8px 14px; border: 1px solid #556b83; border-radius: 6px; color: #556b83 !important; background: #fff; font-weight: bold; font-size: 15px; text-decoration: none !important; }
#results_tool_bar .tb_button:hover, #results_tool_bar .tb_button:focus { background: #eef2f6; }
#results_tool_bar .tb_current, #results_tool_bar .tb_button[aria-current] { background: #556b83; color: #fff !important; }
@media (max-width: 700px) { #results_tool_bar .tb_button { padding: 10px 12px; min-height: 40px; box-sizing: border-box; } #results_tool_bar .tb_sep { display: none; } }
</style>
<%-- One tool bar (results tools plan, Brian Fisher 18 Dec): ways to look at the results (List, View images, Map),
     then things made from them (Compare images, Field guide, Download). The search's criteria are kept in every link.
     Field guide and Download open the existing panels of this page (pageToolsSearch.jsp). --%>
<nav id="results_tool_bar" class="compare_images_bar" aria-label="Tools for these results">
  <span class="tb_group">
    <a id="tb_list" class="tb_button"<%= "list".equals(ciCurrent) ? ciMark : "" %> href="<%= ciApp %>/advancedSearch.do?<%= ciEsc %>&amp;resultRank=specimen&amp;output=list" title="One row per specimen">Specimens</a>
    <a id="tb_species" class="tb_button"<%= "species".equals(ciCurrent) ? ciMark : "" %> href="<%= ciApp %>/advancedSearch.do?<%= ciEsc %>&amp;resultRank=species&amp;output=list" title="One row per species, with its specimens, images, types and places">Species list</a>
    <a id="tb_view_images" onclick="return tbWithTicked(this);" class="tb_button"<%= "viewImages".equals(ciCurrent) ? ciMark : "" %> href="<%= ciApp %>/advancedSearch.do?<%= ciEsc %>&amp;output=viewImages" title="Every image of these specimens, one row each: head, profile, dorsal, label, photographer">View images</a>
    <a id="tb_map" onclick="return tbWithTicked(this);" class="tb_button"<%= "map".equals(ciCurrent) ? ciMark : "" %> href="<%= ciApp %>/advancedSearch.do?<%= ciEsc %>&amp;output=mapSpecimen" title="The specimens on a map">Map</a>
  </span>
  <span class="tb_sep" aria-hidden="true"></span>
  <span class="tb_group">
    <a id="tb_compare_images" onclick="return tbWithTicked(this);" class="tb_button"<%= "compareImages".equals(ciCurrent) ? ciMark : "" %> href="<%= ciApp %>/advancedSearch.do?<%= ciEsc %>&amp;output=compareImages" title="The images of up to 10 species side by side; with more, choose which">Compare images</a>
<%      if (ciOnList || "fieldGuide".equals(ciCurrent)) {   // the two list pages hold the panels these two open %>
    <a id="tb_field_guide" class="tb_button"<%= "fieldGuide".equals(ciCurrent) ? ciMark : "" %> href="#fieldguide_tools" onclick="return tbFieldGuide();" title="A field guide of the species on this page (no rows to tick)">Field guide</a>
<%      }
        if (ciOnList) { %>
    <a id="tb_download" class="tb_button" href="#download" onclick="if (typeof loadSearchResultsData === 'function') { loadSearchResultsData('<%= ciApp %>'); return false; }" title="Download these specimen records">Download</a>
<%      } %>
  </span>
</nav>
<div style="margin:6px 0"><%@ include file="/common/feedbackButton.jsp" %></div>
<script>
// Ticked species (the species list, advancedSearchResultsByTaxon-body.jsp): View images, Map and Compare images use them when any
// are ticked, else the whole search, and say how many (Brian 2026-12-20: the top Compare images ignored the ticks).
function tbTicked() {
  var names = [];
  var boxes = document.querySelectorAll('#taxon_table input[name="chosen"]');
  for (var i = 0; i < boxes.length; i++) if (boxes[i].checked) {
    var td = boxes[i].closest('tr').querySelector('td.tt_name');
    var nm = td ? td.textContent.replace(/\s+/g, ' ').trim() : '';
    if (nm) names.push(nm);
  }
  return names;
}
function tbWithTicked(link) {
  var names = tbTicked();
  if (!names.length) return true;
  var href = link.getAttribute('href').replace(/([?&])(name|searchType)=[^&]*/g, '$1').replace(/&&+/g, '&');
  location.href = href + '&searchType=equals&name=' + encodeURIComponent(names.join('\n'));
  return false;
}
function tbTickedChanged() {
  var n = tbTicked().length;
  [['tb_view_images', 'View images'], ['tb_map', 'Map'], ['tb_compare_images', 'Compare images']].forEach(function (b) {
    var el = document.getElementById(b[0]);
    if (el) el.textContent = n ? b[1] + ' (' + n + ')' : b[1];
  });
}
// Field guide without ticking rows (results tools plan): when no row is ticked, every row of this page is, then the
// page's own Create Field Guide runs (fieldGuideResults.do; it needs a login, as before).
function tbFieldGuide() {
  var form = document.getElementById('theform'), go = document.getElementById('fieldguide_form') || document.getElementById('taxon_fieldguide_form');
  if (!form || !go) { if (typeof showTools === 'function') showTools('fieldguide_tools'); return false; }
  var boxes = form.querySelectorAll('input[name="chosen"]');
  var any = false;
  for (var i = 0; i < boxes.length; i++) if (boxes[i].checked) any = true;
  if (!any) for (var j = 0; j < boxes.length; j++) boxes[j].checked = true;
  go.click();
  return false;
}
</script>
<%  }
  } %>
