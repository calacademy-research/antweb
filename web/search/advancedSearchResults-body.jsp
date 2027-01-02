<%-- Body of the advanced search specimen list: the session's advancedSearchResults, 200 rows a page ("Showing 1-200
     of N"; Previous and Next from SearchPaging or, for an older session list, paged here), the imaged count, the
     tool bar (search/compareImagesLink.jsp) and the rows (specimenReport.jsp).
     With mode=map or compare (Prepare actions) the rows get checkboxes in a POST form to mapResults.do or
     compareResults.do. Docs: docs/flows/search.md. Tests: tests/e2e/test_download_guards.py,
     test_numbers_search.py. --%><%@ page language="java" %>
<%@ page errorPage = "/error.jsp" %>
<%@ taglib uri="/WEB-INF/struts-bean.tld" prefix="bean" %>
<%@ taglib uri="/WEB-INF/struts-html.tld" prefix="html" %>
<%@ taglib uri="/WEB-INF/struts-logic.tld" prefix="logic" %>

<%@ page import="org.calacademy.antweb.Formatter" %>
<%@ page import="org.calacademy.antweb.Taxon" %>
<%@ page import="org.calacademy.antweb.Utility" %>
<%@ page import="org.calacademy.antweb.util.*" %>
<%@ page import="org.calacademy.antweb.*" %>
<%@ page import="org.calacademy.antweb.search.*" %>

<!-- page:advancedSearchResults-body.jsp -->

<% 
    Utility util = new Utility(); 
    Login accessLogin = LoginMgr.getAccessLogin(request);
%>

<script type="text/javascript">
<!--
function selectAll(thisForm) {
  var count = thisForm.chosen.length;
  var checkedVal = thisForm.selectall.checked;
  for (var loop = 0; loop < count; loop++) {
    thisForm.chosen[loop].checked = checkedVal;
  }
}
// -->
</script>

<%
// the rows this request's search made (SearchState, 2026-12-21); the session's only for the follow-up pages
AdvancedSearchResults advancedSearchResults = (AdvancedSearchResults) org.calacademy.antweb.search.SearchState.get(request, "advancedSearchResults");
if (advancedSearchResults == null) {
  String message = "No advanced search results in session.";
  //A.log(message);
  out.println("<br><b>" + message + "</b>");
  return;
}
//A.log("advancedSearchResults-body.jsp advancedSearchResults:" + advancedSearchResults);
%>

<%-- No jsp:setProperty property="*" here (2026-10-29): the action fills the bean; request values must not overwrite it. --%>

<logic:present parameter="mode">
  <bean:parameter id="mode" name="mode"/>
</logic:present>
<logic:notPresent parameter="mode">
  <bean:define id="mode" value=""/>
</logic:notPresent>

<bean:define id="mode" name="mode"/>
<% //AntwebUtil.log("advancedSearchResults-body.jsp mode:" + mode); %>
<% //AntwebUtil.log("advancedSearchResults-body.jsp mode:" + request.getParameter("mode")); %>
<% // String searchMode = request.getParameter("mode"); %>

<%
  // Paged list (SearchPaging, 2026-10-21): 200 specimens a page. After a specimen search
  // (advancedSearch.do) the session holds one page, read from the database, and searchPaging has the
  // total. Otherwise (Map or Compare views of a search, older session results) the session list is
  // shown 200 at a time.
  String pageContainer = "advancedSearchResults";
  SearchPaging searchPaging = (SearchPaging) request.getAttribute("searchPaging");
  int listSize = advancedSearchResults.getResults().size();
  int listFirst = 0;        // first row of the session list shown
  int numberOffset = 0;     // row number of that row in the whole result
  String showingText = null;
  String pagerPrevUrl = null;
  String pagerNextUrl = null;
  // First and Last beside Previous and Next, and "Page 3 of 16" (2026-12-21)
  String pagerFirstUrl = null;
  String pagerLastUrl = null;
  int pagerPage = 1;
  int pagerPages = 1;
  if (searchPaging != null) {
    pagerPage = searchPaging.getPage();
    pagerPages = searchPaging.getLastPage();
    String pagedQuery = HttpUtil.getQueryStringNoQuestionMark(request);
    if (pagedQuery == null || pagedQuery.isEmpty()) pagedQuery = searchPaging.getQueryString();
    String pagedPath = AntwebProps.getDomainApp() + "/advancedSearch.do";
    if (pagedQuery != null && !pagedQuery.isEmpty()) {
      if (pagerPage > 1) pagerFirstUrl = SearchPaging.pageUrl(pagedPath, pagedQuery, 1);
      if (pagerPage < pagerPages) pagerLastUrl = SearchPaging.pageUrl(pagedPath, pagedQuery, pagerPages);
    }
    numberOffset = searchPaging.getOffset();
    showingText = searchPaging.getShowingText();
    pagerPrevUrl = (String) request.getAttribute("searchPagingPrevUrl");
    pagerNextUrl = (String) request.getAttribute("searchPagingNextUrl");
  } else {
    int listPage = SearchPaging.pageFromParam(request.getParameter(SearchPaging.PAGE_PARAM));
    if (listPage > SearchPaging.lastPage(listSize)) listPage = SearchPaging.lastPage(listSize);
    listFirst = SearchPaging.offset(listPage);
    numberOffset = 0;
    showingText = SearchPaging.showingText(listPage, listSize);
    String listPath = new Utility().getDomain() + HttpUtil.getRequestURI(request);
    String listQuery = HttpUtil.getQueryStringNoQuestionMark(request);
    if (listPage > 1) pagerPrevUrl = SearchPaging.pageUrl(listPath, listQuery, listPage - 1);
    if (listPage < SearchPaging.lastPage(listSize)) pagerNextUrl = SearchPaging.pageUrl(listPath, listQuery, listPage + 1);
    pagerPage = listPage;
    pagerPages = SearchPaging.lastPage(listSize);
    if (listPage > 1) pagerFirstUrl = SearchPaging.pageUrl(listPath, listQuery, 1);
    if (listPage < pagerPages) pagerLastUrl = SearchPaging.pageUrl(listPath, listQuery, pagerPages);
  }
  request.setAttribute("specimenReportFirst", listFirst);
  request.setAttribute("specimenReportNumberOffset", numberOffset);
  // Formatted here, so not in a class="numbers" span: antweb.jquery.js keeps only the digits of such a span
  // ("Showing 1–200 of 141,728" was shown as "1,200,141,728" until 2026-10-23).
  String showingHtml = Html.esc(showingText).replace("\u2013", "&ndash;");
  String resultSetModifier = Utility.notBlankValue((String) org.calacademy.antweb.search.SearchState.get(request, "resultSetModifier"));
%>    

<%-- The top part every result view shares (search/resultTop.jsp, 22 Dec 2026): heading, Searched line with Feedback,
     the notice of ticked names, the tools; a search without results has no tools. The count line follows below. --%>
<div id="page_contents">
<%
  // A visitor's search that has to wait (SearchAction.busy): this page with the heading of the view asked for and the
  // tools; the sentence is the count line, with Try again (searchNoResults.jsp).
  boolean rtBusy = request.getAttribute("resultBusy") != null;
  String rtHeading = !rtBusy ? SearchLinks.viewHeading("list", null)
      : SearchLinks.viewHeading(SearchLinks.current(request.getParameter("output"), request.getParameter("resultRank")), request.getParameter("resultRank"));
  boolean rtTools = listSize > 0 || rtBusy;
%>
<%@ include file="/search/resultTop.jsp" %>
<% 
  String note = "";
  if (!HttpUtil.isOnline()) note = "<h2>&nbsp;&nbsp;&nbsp;<font color=red>Warning.</font>  Offline.  Javascript features will not work.</h2>";
%>
<%= note %>
    <div class="clear"></div>
</div>

<%
    //if (AntwebProps.isDevMode() && "".equals(mode)) mode = "compare";

    //A.log("advancedSearchResults-body.jsp mode:" + mode); // + " formVal:" + thisForm.getResultRank()
    
    if ("map".equals(mode)) {
%>
<!-- 0 -->
<form action="<%= util.getDomainApp() %>/mapResults.do" name="taxaFromSearchForm" method="POST"><%= org.calacademy.antweb.util.Csrf.field(request) %>
<!-- 1 -->
<%
      String resultRank = (String) org.calacademy.antweb.search.SearchState.get(request, "resultRank");
      A.log("advancedSearchResults-body.jsp resultRank:" + resultRank);
      if (resultRank != null) { %>
<input type="hidden" name="resultRank" value="<%= Html.escAttr(resultRank) %>"/>
   <% } else { %>
<input type="hidden" name="resultRank" value="specimen"/>
   <% } 
      A.slog("advancedSearchResults-body.jsp resultRank:" + resultRank);
    } // end map mode

    if ("compare".equals(mode)) {
%>
<form action="<%= util.getDomainApp() %>/compareResults.do" name="taxaFromSearchForm" method="POST"><%= org.calacademy.antweb.util.Csrf.field(request) %>
<input type="hidden" name="resultRank" value="specimen"/>
<%  }

    if (("map".equals(mode)) || ("compare".equals(mode))) {
      //AntwebUtil.log("advancedSearchResults-body.jsp mode:" + mode);
%>
Select All
<input type="checkbox" name="selectall" onClick="selectAll(document.taxaFromSearchForm);">
<input type="submit" class="submit" value="<%= (new Formatter()).capitalizeFirstLetter((String) mode) %> Selected &#187;" align="right"/>
<hr></hr>
<%
    }

int size = advancedSearchResults.getResults().size();
if (size < 1) { %>
    <%-- no specimens: the count line "No specimens match this search.  Edit search", the hints, and nothing below
         (searchNoResults.jsp; the heading and the Searched line stand above, without tools) --%>
<%@ include file="/search/searchNoResults.jsp" %>
    <%@ include file="/search/listNotFound.jsp" %>
<% } else if (size > 0) { %> 

<%
    // A paged search comes sorted from the database (the sort applies before paging).
    if (searchPaging == null && request.getParameter("sortBy") != null) {
      advancedSearchResults.sortBy(request.getParameter("sortBy"), request.getParameter("sortOrder"));
    }

    // this page's own rows; left in the session too for the follow-up pages, never read back from it here
    Taxon taxon = advancedSearchResults.getResultsAsTaxon();
    session.setAttribute("taxon", taxon);
    //A.log("advancedSearchResults-body.jsp taxon.class:" + taxon.getClass());
    java.util.ArrayList<Taxon> taxonChildren = taxon.getChildren();
    // Rows listFirst .. listFirst + 199 of the session list (specimenReport.jsp: index <= limit).
    int limit = listFirst + SearchPaging.PAGE_SIZE - 1;
    // the rows of this page with an image ("5 of these with images"): a paged search holds one page; an older
    // session list holds every row, of which this page shows listFirst .. limit
    int imagedSpecimenCount = 0;
    int rowIndex = 0;
    java.util.Set<String> shownStatuses = new java.util.HashSet<>();   // of the rows of this page, for the key of the icons
    for (Taxon t : taxonChildren) {
      if (rowIndex >= listFirst && rowIndex <= limit && t.getStatus() != null) shownStatuses.add(t.getStatus());
      // imaged: an image of the ant, a label image alone does not count (ImageCounts.isImaged; 23 Dec 2026)
      if (rowIndex >= listFirst && rowIndex <= limit && org.calacademy.antweb.ImageCounts.isImaged(t)) ++imagedSpecimenCount;
      ++rowIndex;
    }
    // The count line (22 Dec 2026; one form on every result view, ResultCounts.specimens): "463 specimens · 1–200
    // shown · 5 of these with images", the pager at the right end of the same line. It read "Showing 1–200 of 463
    // specimens (5 imaged on this page)" in a heading.
    int countTotal = searchPaging != null ? searchPaging.getTotal() : listSize;
    int countFirst = (searchPaging != null ? numberOffset : listFirst) + 1;
    int countLast = searchPaging != null ? numberOffset + listSize : Math.min(listFirst + SearchPaging.PAGE_SIZE, listSize);
    // the search's own number with images when the list has more than one page (24 Dec 2026: "5 of these with
    // images" was the first 200 rows, where the search had 183)
    String countLine = ResultCounts.specimens(countTotal, countFirst, countLast, imagedSpecimenCount, searchPaging != null ? searchPaging.getImaged() : -1);
    // a search cut at its limit says so at the end of the line (it was "(Search Results truncated due to result set size).")
    if (request.getAttribute("resultTruncatedAt") instanceof Integer) countLine = ResultCounts.truncated(countLine, (Integer) request.getAttribute("resultTruncatedAt"));
    boolean oldToolPage = "map".equals(mode) || "compare".equals(mode);   // the old prepare pages keep their heading
%>
<!-- 3 -->

<%-- The count once, with First, Previous, Next and Last at the right end of the same line (they are repeated under
     the list). No divider line and no heading here: the count line sits directly under the tools, in the same place
     and size as on the other result views. Not a class="numbers" span: antweb.jquery.js keeps only the digits of one. --%>
<% if (oldToolPage) { %>
<div id="totals_and_tools_container">
    <div id="totals_and_tools">
        <style>#search_count_row { display:flex; flex-wrap:wrap; align-items:baseline; gap:4px 20px; } #search_count_row h2, #search_count_row .search_pager { margin:0 !important; float:none; }</style>
        <div id="search_count_row">
        <h2 class="display_count"><%= showingHtml %> specimens<% if (imagedSpecimenCount > 0) { %> (<span class="numbers"><%= imagedSpecimenCount %></span> imaged)<% } %></h2>
<%@ include file="/search/searchPager.jsp" %>
        </div>
    </div>
</div>
<% } else { %>
<div id="search_count_row" class="result_count_row">
  <%-- the numbers of the line for scripts and tests: data-showing is the old wording ("Showing 1–200 of 463") --%>
  <p id="result_count" class="result_count" data-showing="<%= Html.escAttr(showingText) %>" data-first="<%= countFirst %>" data-last="<%= countLast %>" data-total="<%= countTotal %>" data-imaged="<%= imagedSpecimenCount %>"><%= Html.esc(countLine).replace("\u2013", "&ndash;") %></p>
<%@ include file="/search/namesSwitch.jsp" %>
  <div class="result_count_end">
<%@ include file="/search/searchPager.jsp" %>
  </div>
</div>
<% } %>
<%@ include file="/search/listNotFound.jsp" %>
<%-- What the icons beside the names mean, those on this page only (production review, 26 Dec 2026: the red round icon
     of a specimen identified only to genus read as a red flag). The words of the species list's key (tt_key).
     At the left of the line of "Sort by", so that the list starts no lower. --%>
<% if (!oldToolPage && (shownStatuses.contains(Status.VALID) || shownStatuses.contains(Status.MORPHOTAXON) || shownStatuses.contains(Status.INDETERMINED) || shownStatuses.contains(Status.UNIDENTIFIABLE) || shownStatuses.contains(Status.UNRECOGNIZED))) { %>
<style>
/* over the list's header (specimen_list_header has a white background); on a phone the header is wider than the screen */
#specimen_icon_key { position:relative; z-index:1; float:left; font-size:12px; line-height:1.5; color:#555; margin:5px 12px 0 0; }
@media (max-width: 700px) { #specimen_icon_key { float:none; margin:4px 0; } }
</style>
<p id="specimen_icon_key">Key:<%
     if (shownStatuses.contains(Status.VALID)) { %> &nbsp; <img src="<%= AntwebProps.getDomainApp() %>/image/valid_name.png" width="11" height="12" alt=""> valid name<% }
     if (shownStatuses.contains(Status.MORPHOTAXON)) { %> &nbsp; <img src="<%= AntwebProps.getDomainApp() %>/image/morphoTaxon.gif" width="11" height="12" alt=""> morphospecies<% }
     if (shownStatuses.contains(Status.INDETERMINED)) { %> &nbsp; <img src="<%= AntwebProps.getDomainApp() %>/image/indetermined.png" width="11" height="12" alt=""> not identified to species<% }
     if (shownStatuses.contains(Status.UNIDENTIFIABLE)) { %> &nbsp; <img src="<%= AntwebProps.getDomainApp() %>/image/unidentifiable.jpg" width="11" height="12" alt=""> unidentifiable name<% }
     if (shownStatuses.contains(Status.UNRECOGNIZED)) { %> &nbsp; <img src="<%= AntwebProps.getDomainApp() %>/image/unrecognized.png" width="11" height="12" alt=""> name AntCat does not have<% } %></p>
<% } %>
    <%-- aw-say-scroll: on a phone a line says that the list scrolls sideways (common/responsive.js) --%>
    <div class="aw-say-scroll">
    <%@include file="/specimenReport.jsp" %> 
    </div>
<%@ include file="/search/searchPager.jsp" %>
<% } %> 


<logic:equal name="mode" value="map">
</form>
</logic:equal>
<logic:equal name="mode" value="compare">
</form>
</logic:equal>


