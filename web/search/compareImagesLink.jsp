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
        // A view of ticked names (ticked=1, 2026-12-21): its other views stay marked so, and a line says so with a
        // link back to the species list of the whole search (the name criteria it had before the ticks: allName).
        // The link reads "Show all species of the search" (wording review, 22 Dec 2026): the number of species of
        // the whole search is not known on a view of the ticked names without a query of its own.
        boolean ciTicked = "1".equals(request.getParameter("ticked"));
        String ciAllQuery = ciTicked ? org.calacademy.antweb.search.SearchLinks.allQuery(ciQuery) : null;
        // a choice of View images' switch (one=0 all specimens, one=1) is kept from view to view (2026-12-22)
        ciQuery = org.calacademy.antweb.search.SearchLinks.baseQuery(ciQuery) + (ciTicked ? "&ticked=1" : "")
            + org.calacademy.antweb.search.SearchLinks.keptOne(request.getParameter("one"));
        String ciApp = org.calacademy.antweb.util.AntwebProps.getDomainApp();
        String ciEsc = org.calacademy.antweb.util.Html.escAttr(ciQuery);
        // the view shown: specimens, species (genera, subfamilies) when resultRank is not specimen (Brian 2026-12-20),
        // View images, the map, Compare images or the field guide
        String ciCurrent = org.calacademy.antweb.search.SearchLinks.current(request.getParameter("output"), request.getParameter("resultRank"));
        boolean ciByTaxon = "species".equals(ciCurrent);
        String ciMark = " aria-current=\"page\"";   // the style marks it too (.tb_button[aria-current])
%>
<%@ include file="/search/searchSummary.jsp" %>
<%      if (ciTicked) {
            int ciTickedNames = org.calacademy.antweb.search.GenericSearch.searchEntries("sp.taxon_name", request.getParameter("name")).size(); %>
<p id="ticked_note" style="clear:both; margin:6px 0 8px; padding:6px 10px; border-left:4px solid #556b83; background:#eef2f6; font-size:14px;">Showing only the <%= String.format("%,d", ciTickedNames) %> ticked name<%= ciTickedNames == 1 ? "" : "s" %>. <a id="back_to_all" href="<%= org.calacademy.antweb.util.Html.escAttr(org.calacademy.antweb.util.AntwebProps.getDomainApp() + "/advancedSearch.do?" + ciAllQuery + "&resultRank=species&output=list") %>">Show all species of the search</a></p>
<%      } %>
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
     Field guide is a link too (2026-12-21): the species of the whole search, from the address (SearchAction.doFieldGuide). --%>
<nav id="results_tool_bar" class="compare_images_bar" aria-label="Tools for these results">
  <span class="tb_group">
    <a id="tb_list" class="tb_button"<%= "list".equals(ciCurrent) ? ciMark : "" %> href="<%= ciApp %>/advancedSearch.do?<%= ciEsc %>&amp;resultRank=specimen&amp;output=list" title="One row per specimen">Specimens</a>
    <a id="tb_species" class="tb_button"<%= "species".equals(ciCurrent) ? ciMark : "" %> href="<%= ciApp %>/advancedSearch.do?<%= ciEsc %>&amp;resultRank=species&amp;output=list" title="One row per species, with its specimens, images, types and places">Species list</a>
    <a id="tb_view_images" onclick="return tbWithTicked(this);" class="tb_button"<%= "viewImages".equals(ciCurrent) ? ciMark : "" %> href="<%= ciApp %>/advancedSearch.do?<%= ciEsc %>&amp;output=viewImages" title="The images of these results, one row each: head, profile, dorsal, label or map. One specimen per species first; All specimens is one click away">View images</a>
    <a id="tb_map" onclick="return tbWithTicked(this);" class="tb_button"<%= "map".equals(ciCurrent) ? ciMark : "" %> href="<%= ciApp %>/advancedSearch.do?<%= ciEsc %>&amp;output=mapSpecimen" title="The specimens on a map">Map</a>
  </span>
  <span class="tb_sep" aria-hidden="true"></span>
  <span class="tb_group">
    <a id="tb_compare_images" onclick="return tbWithTicked(this);" class="tb_button"<%= "compareImages".equals(ciCurrent) ? ciMark : "" %> href="<%= ciApp %>/advancedSearch.do?<%= ciEsc %>&amp;output=compareImages" title="The images of up to 10 species side by side; with more, choose which">Compare images</a>
    <a id="tb_field_guide" onclick="return tbWithTicked(this);" class="tb_button"<%= "fieldGuide".equals(ciCurrent) ? ciMark : "" %> href="<%= ciApp %>/advancedSearch.do?<%= ciEsc %>&amp;output=fieldGuide" title="A field guide of the species of this search (up to <%= org.calacademy.antweb.search.SearchAction.FIELD_GUIDE_MAX_SPECIES %>): images, a map and the habitats of each.">Field guide</a>
<%      // Download (2026-12-21): a direct link, the tab-delimited file of THIS search from its parameters; a list by
        // species (genus, subfamily) downloads its table, with a second link for the specimen records.
        String ciRank = request.getParameter("resultRank");
        // the cap of this visitor (administrators: none), so the titles do not name a cap that does not apply
        // (VisitorLimits.downloadCap, as SearchAction; no login needed since 2026-12-22)
        int ciCap = org.calacademy.antweb.util.VisitorLimits.downloadCap(org.calacademy.antweb.util.LoginMgr.isLoggedIn(request), org.calacademy.antweb.util.LoginMgr.isAdmin(request));
        String ciUpTo = ciCap > 0 ? " (up to " + org.calacademy.antweb.util.DownloadLimits.count(ciCap) + ")" : "";
        String ciFileRank = ciByTaxon ? org.calacademy.antweb.util.Html.url(ciRank) : "specimen";
        String ciFileTitle = ciByTaxon ? "This table as a tab-delimited file."
            : "The specimen records of this search as a tab-delimited file" + ciUpTo + "."; %>
    <a id="tb_download" class="tb_button" rel="nofollow" href="<%= ciApp %>/advancedSearch.do?<%= ciEsc %>&amp;resultRank=<%= org.calacademy.antweb.util.Html.escAttr(ciFileRank) %>&amp;output=download" title="<%= ciFileTitle %>">Download</a>
  </span>
</nav>
<%      if (ciByTaxon) {
            // "Download the 463 specimen records" (wording review, 22 Dec 2026): the specimens of the search, the
            // number of the heading "(from 463 specimens)", from the rows this request's search made
            Object ciResults = org.calacademy.antweb.search.SearchState.get(request, "advancedSearchResults");
            int ciSpecimens = ciResults instanceof org.calacademy.antweb.search.AdvancedSearchResults && ((org.calacademy.antweb.search.AdvancedSearchResults) ciResults).getResults() != null
                ? ((org.calacademy.antweb.search.AdvancedSearchResults) ciResults).getResults().size() : 0;
            String ciRecords = ciSpecimens == 1 ? "Download the 1 specimen record"
                : ciSpecimens > 1 ? "Download the " + String.format("%,d", ciSpecimens) + " specimen records" : "Download the specimen records"; %>
<p id="tb_download_more" style="margin:0 0 6px; font-size:13px;"><a id="tb_download_specimens" rel="nofollow" href="<%= ciApp %>/advancedSearch.do?<%= ciEsc %>&amp;resultRank=specimen&amp;output=download" title="One row per specimen, as a tab-delimited file<%= ciUpTo %>."><%= ciRecords %></a></p>
<%      }
        // the specimen list knows how many the search finds: say when the file will not hold them all
        if (ciPaging instanceof org.calacademy.antweb.search.SearchPaging) {
            int ciTotal = ((org.calacademy.antweb.search.SearchPaging) ciPaging).getTotal();
            if (org.calacademy.antweb.util.DownloadLimits.isCapped(ciTotal, ciCap)) { %>
<p id="tb_download_cap" style="margin:0 0 6px; font-size:13px; color:#555;">Download gives the first <%= org.calacademy.antweb.util.DownloadLimits.count(ciCap) %> of these <%= org.calacademy.antweb.util.DownloadLimits.count(ciTotal) %> specimens. <%= org.calacademy.antweb.util.DownloadLimits.CONTACT %></p>
<%          }
        } %>
<div style="margin:6px 0"><%@ include file="/common/feedbackButton.jsp" %></div>
<script>
// Ticked species (the species list, advancedSearchResultsByTaxon-body.jsp): View images, Map, Compare images and Field guide use them when any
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
  // The view of the ticked names says so (ticked=1: a line with the way back to the whole search, and the field
  // guide's title) and keeps the name criterion the search had before the ticks (allName=, allSearchType=), once.
  var raw = link.getAttribute('href'), before = '';
  if (!/[?&]allName=/.test(raw)) {
    var n = raw.match(/[?&]name=([^&]*)/), t = raw.match(/[?&]searchType=([^&]*)/);
    if (n && n[1]) before = '&allName=' + n[1] + (t && t[1] ? '&allSearchType=' + t[1] : '');
  }
  var href = raw.replace(/([?&])(name|searchType|ticked)=[^&]*/g, '$1').replace(/&&+/g, '&').replace(/\?&/, '?');
  location.href = href + '&searchType=equals&name=' + encodeURIComponent(names.join('\n')) + '&ticked=1' + before;
  return false;
}
function tbTickedChanged() {
  var n = tbTicked().length;
  [['tb_view_images', 'View images'], ['tb_map', 'Map'], ['tb_compare_images', 'Compare images'], ['tb_field_guide', 'Field guide']].forEach(function (b) {
    var el = document.getElementById(b[0]);
    if (el) el.textContent = n ? b[1] + ' (' + n + ' ticked)' : b[1];
  });
}
</script>
<%  }
  } %>
