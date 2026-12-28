<%-- The tool bar of an advanced search's result views: Specimens, Species list, View images, Map | Compare images,
     Field guide, Download. The same bar on every view (2026-12-21, Brian Fisher: View images, the map, Compare images
     and the field guide had none, so the only way on was the browser's Back): the specimen list, the lists by taxon,
     View images and Compare images (compareImages-body.jsp), the map of a search (dynamicMap-body.jsp) and the field
     guide of a search (fieldGuide-body.jsp). Each button is the SAME search in another view: the request's own
     parameters (SearchLinks.baseQuery: all but the view's own; the sort is kept), never the session. The button of
     the view shown is marked.
     Rows 2 to 4 of the top part every result view shares (web/search/resultTop.jsp, Brian Fisher, 22 Dec 2026): the
     Searched line with Feedback at its right end (search/searchSummary.jsp), the notice of a view narrowed by ticks
     ("Only the 3 ticked names: A, B, C.  Show all taxa of the search", ResultCounts.noticeHtml) and the tools.
     Included by resultTop.jsp only, which gives rtTools (false: a search without results has no tools).
     Tests: tests/unit/test_result_views.py, test_result_top.py, test_compare_images_button.py, ResultViewsTest. --%><%
  {
    String ciQuery = org.calacademy.antweb.util.HttpUtil.getQueryStringNoQuestionMark(request);
    Object ciPaging = request.getAttribute("searchPaging");
    if ((ciQuery == null || ciQuery.isEmpty()) && ciPaging instanceof org.calacademy.antweb.search.SearchPaging)
        ciQuery = ((org.calacademy.antweb.search.SearchPaging) ciPaging).getQueryString();
    if (ciQuery != null && ciQuery.contains("searchMethod=")) {
        // A view of ticked names (ticked=1, 2026-12-21): its other views stay marked so, and a line says so with a
        // link back to the species list of the whole search (the name criteria it had before the ticks: allName).
        // The link reads "Show all taxa of the search" (wording review, 22 Dec 2026): the number of species of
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
            // The notice bar (row 3), only on a view narrowed by ticks: it names the ticked names once, for every view
            // (the Searched line above shows the whole search). Over 6 names: the first three "and 23 more", all of
            // them in the tooltip. Names in italics by the site's rule (ResultCounts.noticeHtml, SciName).
            java.util.List<String> ciTickedNames = org.calacademy.antweb.search.GenericSearch.searchEntries("sp.taxon_name", request.getParameter("name"));
            String ciAllNames = ciTickedNames.size() > org.calacademy.antweb.search.ResultCounts.NOTICE_MAX_NAMES
                ? " title=\"" + org.calacademy.antweb.util.Html.escAttr(org.calacademy.antweb.search.ResultCounts.noticeAll(ciTickedNames)) + "\"" : ""; %>
<%-- Show all taxa of the search keeps these names ticked on the whole list (22 Dec 2026: so a fourth can be
     added; after a choice made in Compare images' chooser nothing was ticked there): tbKeepTicks stores them. --%>
<p id="ticked_note" class="result_notice"<%= ciAllNames %>><span id="ticked_names"><%= org.calacademy.antweb.search.ResultCounts.noticeHtml(ciTickedNames) %></span> &nbsp;<a id="back_to_all" onclick="return tbKeepTicks(this);" data-ticked="<%= org.calacademy.antweb.util.Html.escAttr(new com.google.gson.Gson().toJson(ciTickedNames)) %>" href="<%= org.calacademy.antweb.util.Html.escAttr(org.calacademy.antweb.util.AntwebProps.getDomainApp() + "/advancedSearch.do?" + ciAllQuery + "&resultRank=species&output=list") %>">Show all taxa of the search</a></p>
<%      } %>
<script>
// The key under which the Species list keeps the ticks of a search (sessionStorage): the search, not the address
// (2026-12-21): the parameters without the view's own (SearchLinks.VIEW_PARAMS), without those that only say how a
// view shows things, and without empty ones, sorted. One rule, used by the Species list and by the two ways back
// to the whole list from a view of ticked names (Show all taxa of the search, Clear ticks).
function tbTicksKey(search) {
  var VIEW = ["output", "resultRank", "page", "sorted", "t", "x", "y", "ticked", "ciBack", "mode", "chosen", "one"];
  var SHOWN = ["imagesFrom", "fourth", "imgView"];
  var parts = [];
  try {
    new URLSearchParams(search).forEach(function (v, k) { if (v !== "" && VIEW.indexOf(k) < 0 && SHOWN.indexOf(k) < 0) parts.push(k + "=" + v); });
  } catch (e) { parts = [search]; }
  parts.sort();
  return "tt_ticks:" + parts.join("&");
}
// Show all taxa of the search: the ticked names stay ticked on the whole list.
function tbKeepTicks(link) {
  try {
    var href = link.getAttribute('href'), at = href.indexOf('?');
    sessionStorage.setItem(tbTicksKey(at < 0 ? '' : href.slice(at)), link.getAttribute('data-ticked') || '[]');
  } catch (e) {}
  return true;
}
</script>
<%      if (rtTools) { %>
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
/* A phone (the site's narrow tier, common/responsive.css): the seven buttons flow as one run, so the divider forces
   no line break after Map, and the labels shorten (Species, Images, Compare, Guide): two spans swapped here, no
   script; the full label stays in aria-label. */
#results_tool_bar .tb_short { display: none; }
@media (max-width: 760px) {
  #results_tool_bar { gap: 6px; }
  #results_tool_bar .tb_button { padding: 10px 10px; min-height: 40px; box-sizing: border-box; }
  #results_tool_bar .tb_sep { display: none; }
  #results_tool_bar .tb_group { display: contents; }
  #results_tool_bar .tb_full { display: none; }
  #results_tool_bar .tb_short { display: inline; }
}
</style>
<%-- One tool bar (results tools plan, Brian Fisher 18 Dec): ways to look at the results (List, View images, Map),
     then things made from them (Compare images, Field guide, Download). The search's criteria are kept in every link.
     Field guide is a link too (2026-12-21): the species of the whole search, from the address (SearchAction.doFieldGuide). --%>
<nav id="results_tool_bar" class="compare_images_bar" aria-label="Tools for these results">
  <span class="tb_group">
    <a id="tb_list" class="tb_button"<%= "list".equals(ciCurrent) ? ciMark : "" %> href="<%= ciApp %>/advancedSearch.do?<%= ciEsc %>&amp;resultRank=specimen&amp;output=list" title="One row per specimen" aria-label="Specimens">Specimens</a>
<%  // The button names the list that is shown (final review, 24 Dec 2026: on a list by genus or by subfamily the marked
    // button still read "Species list"). On those two lists it leads to the list shown; everywhere else to the Species list.
    String ciListRank = "species".equals(ciCurrent) && ("genus".equals(request.getParameter("resultRank")) || "subfamily".equals(request.getParameter("resultRank"))) ? request.getParameter("resultRank") : "species";
    String ciListName = org.calacademy.antweb.search.SearchLinks.viewName("species", ciListRank);
    String ciListShort = "genus".equals(ciListRank) ? "Genera" : "subfamily".equals(ciListRank) ? "Subfamilies" : "Species";
    String ciListRow = "genus".equals(ciListRank) ? "genus" : "subfamily".equals(ciListRank) ? "subfamily" : "species, subspecies or morphospecies"; %>
    <a id="tb_species" class="tb_button"<%= "species".equals(ciCurrent) ? ciMark : "" %> href="<%= ciApp %>/advancedSearch.do?<%= ciEsc %>&amp;resultRank=<%= ciListRank %>&amp;output=list" title="One row per <%= ciListRow %>, with its specimens, images, types and places" aria-label="<%= ciListName %>"><span class="tb_full"><%= ciListName %></span><span class="tb_short" aria-hidden="true"><%= ciListShort %></span></a>
    <a id="tb_view_images" onclick="return tbWithTicked(this);" class="tb_button"<%= "viewImages".equals(ciCurrent) ? ciMark : "" %> href="<%= ciApp %>/advancedSearch.do?<%= ciEsc %>&amp;output=viewImages" title="The images of these results, one row each: head, profile, dorsal, label or map. One specimen per taxon first; All specimens is one click away" aria-label="View images"><span class="tb_full">View images</span><span class="tb_short" aria-hidden="true">Images</span></a>
    <a id="tb_map" onclick="return tbWithTicked(this);" class="tb_button"<%= "map".equals(ciCurrent) ? ciMark : "" %> href="<%= ciApp %>/advancedSearch.do?<%= ciEsc %>&amp;output=mapSpecimen" title="The specimens on a map" aria-label="Map">Map</a>
  </span>
  <span class="tb_sep" aria-hidden="true"></span>
  <span class="tb_group">
    <a id="tb_compare_images" onclick="return tbWithTicked(this);" class="tb_button"<%= "compareImages".equals(ciCurrent) ? ciMark : "" %> href="<%= ciApp %>/advancedSearch.do?<%= ciEsc %>&amp;output=compareImages" title="The images of up to 10 taxa side by side; with more, choose which" aria-label="Compare images"><span class="tb_full">Compare images</span><span class="tb_short" aria-hidden="true">Compare</span></a>
    <a id="tb_field_guide" onclick="return tbWithTicked(this);" class="tb_button"<%= "fieldGuide".equals(ciCurrent) ? ciMark : "" %> href="<%= ciApp %>/advancedSearch.do?<%= ciEsc %>&amp;output=fieldGuide" title="A field guide of the taxa of this search (up to <%= org.calacademy.antweb.search.SearchAction.FIELD_GUIDE_MAX_SPECIES %>): images, a map and the habitats of each." aria-label="Field guide"><span class="tb_full">Field guide</span><span class="tb_short" aria-hidden="true">Guide</span></a>
<%      // Download (22 Dec 2026): the SPECIMEN RECORDS of the search on every view, a direct link to the tab-delimited
        // file of this search from its parameters. The species list offers its own table by a small link at the end
        // of its count line ("Download this table", advancedSearchResultsByTaxon-body.jsp); before, Download gave
        // the table there and a second link gave the records.
        // the cap of this login (5,000; administrators: none), so the title does not name a cap that does not apply
        // (DownloadLogin.cap, as SearchAction). The file needs a login (Brian Fisher, 23 Dec 2026): a visitor sees
        // the same button, its title says that a login is needed, and the click leads to the log-in page, which
        // says why and returns to this view (SearchAction, DownloadLogin.forSearch).
        int ciCap = org.calacademy.antweb.util.DownloadLogin.cap(org.calacademy.antweb.util.LoginMgr.getAccessLogin(request));
        boolean ciNeedsLogin = org.calacademy.antweb.util.DownloadLimits.needsLogin(ciCap);
        // What the file will hold, in one wording from one place (ResultCounts.downloadTitle; a visitor, 22 Dec 2026:
        // the species list's link promised 5,007 specimen records, more than the 5,000 the file holds): the specimens of the
        // search where the view knows them (the page of the specimen list, or request attribute resultSpecimenTotal).
        int ciTotal = ciPaging instanceof org.calacademy.antweb.search.SearchPaging ? ((org.calacademy.antweb.search.SearchPaging) ciPaging).getTotal()
            : request.getAttribute("resultSpecimenTotal") instanceof Integer ? (Integer) request.getAttribute("resultSpecimenTotal") : -1;
        String ciFileTitle = ciNeedsLogin ? org.calacademy.antweb.util.DownloadLogin.SEARCH_TITLE : org.calacademy.antweb.search.ResultCounts.downloadTitle(ciTotal, ciCap);
        String ciFirstOf = ciNeedsLogin ? null : org.calacademy.antweb.search.ResultCounts.firstOf(ciTotal, ciCap); %>
    <a id="tb_download" class="tb_button" rel="nofollow" href="<%= ciApp %>/advancedSearch.do?<%= ciEsc %>&amp;resultRank=specimen&amp;output=download" title="<%= ciFileTitle %>" aria-label="Download">Download</a>
  </span>
</nav>
<%
        // a view that knows how many specimens the search finds says when the file will not hold them all
        if (ciFirstOf != null) { %>
<p id="tb_download_cap" style="margin:0 0 6px; font-size:13px; color:#555;">Download gives <%= ciFirstOf %>. <%= org.calacademy.antweb.util.DownloadLimits.CONTACT %></p>
<%      } %>
<script>
// Ticked species (the species list, advancedSearchResultsByTaxon-body.jsp): View images, Map, Compare images and Field guide use them when any
// are ticked, else the whole search (Brian 2026-12-20: the top Compare images ignored the ticks).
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
  if (!/[?&]allName=/.test(raw) && !/[?&]ticked=1(&|$)/.test(raw)) {
    var n = raw.match(/[?&]name=([^&]*)/), t = raw.match(/[?&]searchType=([^&]*)/);
    if (n && n[1]) before = '&allName=' + n[1] + (t && t[1] ? '&allSearchType=' + t[1] : '');
  }
  var href = raw.replace(/([?&])(name|searchType|ticked)=[^&]*/g, '$1').replace(/&&+/g, '&').replace(/\?&/, '?');
  location.href = href + '&searchType=equals&name=' + encodeURIComponent(names.join('\n')) + '&ticked=1' + before;
  return false;
}
// The ticks are said once, in the species list's controls row ("3 ticked: the buttons above now show only these.
// Clear ticks"), not on the buttons (a visitor, 22 Dec 2026: "View images (1 ticked)" made the tool bar wrap at about
// 750 px, the table dropped 33 px and the next click hit another row). The buttons keep their labels, and Clear ticks
// keeps its room when it is not shown, so nothing moves when a row is ticked.
function tbTickedChanged() {
  var n = tbTicked().length, hint = document.getElementById('tt_hint'), clear = document.getElementById('tt_clear');
  if (hint) hint.textContent = n ? n.toLocaleString('en-US') + ' ticked: the buttons above now show only these.' : hint.getAttribute('data-hint');
  // on the list of ticked names Clear ticks is always there: it leads back to all species of the search
  if (clear) clear.style.visibility = n || <%= ciTicked %> ? 'visible' : 'hidden';
}
</script>
<%      }   // rtTools
    }
  } %>
