<%-- Body of the results by subfamily, genus or species: "N Genera (from M specimens)" (session resultSetModifier,
     or the Prepare action's count), the session's taxonList with a checkbox each (row numbers used by
     compareResults.do, mapResults.do and the field guide results page through common/specimen_list.js), and for a search by
     species the line on specimens not identified to genus (B54) with a link to the specimen view. Docs:
     docs/flows/search.md. Tests: tests/e2e/test_numbers_search.py, tests/unit/test_numbers_search_fixes.py. --%><%@ page language="java" %>
<%@ page import = "org.calacademy.antweb.Formatter" %>
<%@ page import = "org.calacademy.antweb.*" %>
<%@ page import = "org.calacademy.antweb.util.*" %>
<%@ page import="org.calacademy.antweb.Utility" %>
<%@ page import="org.calacademy.antweb.search.*" %>

<%@ page errorPage = "/error.jsp" %>
<%@ taglib uri="/WEB-INF/struts-bean.tld" prefix="bean" %>
<%@ taglib uri="/WEB-INF/struts-html.tld" prefix="html" %>
<%@ taglib uri="/WEB-INF/struts-logic.tld" prefix="logic" %>

<!-- page:advancedSearchResultsByTaxon-body.jsp -->

<%
    Utility util = new Utility();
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

<%  // the rows this request's search made (SearchState, 2026-12-21: the session's were another search's when two
    // loaded at once); the session's only for the follow-up pages; none: an empty list
    AdvancedSearchResults advancedSearchResults = (AdvancedSearchResults) org.calacademy.antweb.search.SearchState.get(request, "advancedSearchResults");
    if (advancedSearchResults == null) advancedSearchResults = new AdvancedSearchResults(); %>
<%-- No jsp:setProperty property="*" here (2026-10-29): the action fills the bean; request values must not overwrite it. --%>

<!-- jsp:useBean id="map" scope="session" class="org.calacademy.antweb.Map" / -->
<!-- jsp:setProperty name="map" property="*" / -->


<logic:present parameter="mode">
  <bean:parameter id="mode" name="mode"/>
</logic:present>
<logic:notPresent parameter="mode">
  <bean:define id="mode" value=""/>
</logic:notPresent>

<%
    String resultRank = (java.lang.String) org.calacademy.antweb.search.SearchState.get(request, "resultRank");
    if (resultRank == null) resultRank = "";   // session expired: no NullPointerException below (2026-10-29)
%>

<!-- Body of Text Begins -->
<%-- The top part every result view shares (search/resultTop.jsp, 22 Dec 2026): heading, Searched line with Feedback,
     the notice of ticked names, the tools; a search without results has no tools. The count line follows below. --%>
<div id="page_contents">
<%
    String rtHeading = org.calacademy.antweb.search.SearchLinks.viewHeading("species", resultRank);
    // a list counted over the whole search by the database holds no specimens (SearchAction, 25 Dec 2026)
    boolean ttFound = advancedSearchResults.getResults().size() > 0
        || (request.getAttribute("taxonCountsOfSearch") instanceof TaxonTable.Whole && ((TaxonTable.Whole) request.getAttribute("taxonCountsOfSearch")).specimens > 0);
    boolean rtTools = ttFound;
%>
<%@ include file="/search/resultTop.jsp" %>
    <div class="clear"></div>
</div>


<%
	java.util.ArrayList taxonList = (java.util.ArrayList) org.calacademy.antweb.search.SearchState.get(request, "taxonList");  //advancedSearchResults.getSpeciesList();

    String resultSetModifier = Utility.notBlankValue((String) org.calacademy.antweb.search.SearchState.get(request, "resultSetModifier"));
    // After Compare or Map of a search by species the list holds the imaged or georeferenced species only, and the
    // preparation counts them (request attribute); the session still has the search's count (B50, 2026-10-27).
    String preparedModifier = (String) request.getAttribute("resultSetModifier");
    if ("species".equals(resultRank) && preparedModifier != null && preparedModifier.trim().length() > 0) resultSetModifier = preparedModifier.trim();
%>

<logic:equal name="mode" value="">
</logic:equal>

<logic:equal name="mode" value="compare">
<input type=button class="adv_top_submit" onClick="javascript:history.back();" value="Back to Search Results &#187;">
</logic:equal>
<logic:equal name="mode" value="map">
<input type=button class="adv_top_submit" onClick="javascript:history.back();" value="Back to Search Results &#187;">
</logic:equal>

<logic:equal name="mode" value="map">
<form action="<%= AntwebProps.getDomainApp() %>/mapResults.do" name="taxaFromSearchForm" method="POST"><%= org.calacademy.antweb.util.Csrf.field(request) %>
<input type="hidden" name="resultRank" value="species"/>
</logic:equal>
<logic:equal name="mode" value="compare">
<form action="<%= AntwebProps.getDomainApp() %>/compareResults.do" name="taxaFromSearchForm" method="POST"><%= org.calacademy.antweb.util.Csrf.field(request) %>
<input type="hidden" name="resultRank" value="species"/>
</logic:equal>

<logic:equal name="mode" value="map">
Select All
<input type="checkbox" name="selectall" onClick="selectAll(document.taxaFromSearchForm);">
<input type="submit" class="submit" value="Map Selected &#187;" align="right"/>
<hr></hr>
</logic:equal>
<logic:equal name="mode" value="compare"> 
Select All
<input type="checkbox" name="selectall" onClick="selectAll(document.taxaFromSearchForm);">
<input type="submit" class="submit" value="Compare Selected &#187;" align="right"/>
<hr></hr>
</logic:equal>

<% if (!ttFound) { %>
<%-- A Compare or Map preparation that leaves nothing still says its count ("0 georeferenced species (from 0
     specimens)"), as when it leaves some (B50, B75; 2026-10-27). --%>
<%-- only a preparation: a plain search that finds nothing says its one sentence, as every view (it read "0 species
     (from 0 specimens)" over "No specimens match this search."; final review, 24 Dec 2026) --%>
<% if ("species".equals(resultRank) && request.getAttribute("resultSetPrepared") != null && preparedModifier != null && preparedModifier.trim().length() > 0) { %>
<h2 class="display_count"><%= preparedModifier.trim() %></h2>
<% } %>
<%@ include file="/search/listNotFound.jsp" %>
<%-- what was searched, Edit search and hints (2026-12-21) --%>
<%@ include file="/search/searchNoResults.jsp" %>
<% } else { %>

<logic:equal name="mode" value="compare">
<div class="adv_search_checkbox">&nbsp;</div>
</logic:equal>
<logic:equal name="mode" value="map">
<div class="adv_search_checkbox">&nbsp;</div>
</logic:equal>

<%-- The count line (22 Dec 2026; one form on every result view, ResultCounts.speciesList): "27 species (10 named, 16
     morphospecies, 1 not identified) · 4,565 specimens · 13 with images · 10 with type specimens"; on a view of
     ticked names the count of species is left out (the notice above names them). It was a heading "27 species (from
     4,565 specimens)" and a second line under it (#tt_summary). At its right end the link to the table itself as a
     file: the tool bar's Download gives the specimen records here as on every other view. The pages of the old
     Compare and Map preparations keep their heading (preparedModifier). --%>
<%
    java.util.List<ResultItem> ttTaxa = (java.util.List<ResultItem>) taxonList;
    java.util.List<ResultItem> ttSpecimens = advancedSearchResults.getResults();
    // A list by genus or subfamily of a search with more specimens than the result holds: its rows, countries and
    // totals are counted over the whole search by the database (SearchAction, AdvancedSearch.taxonCounts; 24 Dec
    // 2026: it was counted from the first 50,000 specimens and said that its counts were incomplete).
    final TaxonTable.Whole ttWhole = !"species".equals(resultRank) && request.getAttribute("taxonCountsOfSearch") instanceof TaxonTable.Whole
        ? (TaxonTable.Whole) request.getAttribute("taxonCountsOfSearch") : null;
    int ttSpecimenCount = ttWhole != null ? ttWhole.specimens : ttSpecimens.size();
    java.util.List<TaxonTable.Row> ttRows = ttWhole != null ? ttWhole.rows(ttTaxa, resultRank) : TaxonTable.rows(ttSpecimens, ttTaxa, resultRank);
    // what the specimens of the search add up to by the one rule (a list by species of a search; not the old
    // Compare and Map preparations, whose list is a part of the search's)
    // (a list by genus reads it too, for what is not a genus of ants: the audit rows of 23 Dec 2026, items 3 and 4)
    SearchTally ttAll = ("species".equals(resultRank) || "genus".equals(resultRank)) && request.getAttribute("resultSetPrepared") == null
        ? (ttWhole != null ? ttWhole.tally : SearchTally.of(ttSpecimens)) : null;
    SearchTally ttTally = "species".equals(resultRank) ? ttAll : null;
    boolean ttNoSpecies = ttAll != null && (ttTaxa == null || ttTaxa.isEmpty());
    java.util.List<String> ttCountries = ttWhole != null ? ttWhole.countries() : TaxonTable.countries(ttSpecimens);
    // The list of ticked names (ticked=1, "Only the 3 ticked names: ..."): its rows ARE the ticked names, so they
    // are shown ticked (22 Dec 2026: they came with empty boxes) and the line says what a tick does there.
    boolean ttTicked = "1".equals(request.getParameter("ticked"));
    String ttNameHead = "genus".equals(resultRank) ? "Genus" : "subfamily".equals(resultRank) ? "Subfamily" : "Species";
    String ttQuery = HttpUtil.getQueryStringNoQuestionMark(request);
    boolean ttOfSearch = ttQuery != null && ttQuery.contains("searchMethod=");
    // Every search stores its heading in the request too (SearchState.keep), so "the request has one" does not mean a
    // Compare or Map preparation counted the list: the preparation says so itself (22 Dec 2026, found on staging).
    boolean ttPrepared = request.getAttribute("resultSetPrepared") != null;
    if (ttPrepared || !ttOfSearch) { %>
<div id="totals_and_tools_container">    
    <div id="totals_and_tools">
        <h2 class="display_count"><%= resultSetModifier %></h2>
    </div>
</div>
<%  } else {
        String ttTableQuery = SearchLinks.baseQuery(ttQuery) + (ttTicked ? "&ticked=1" : "");
        // One line, with a search cut at its limit said plainly at its end: "... · the search stopped at 50,000
        // specimens, so these counts are incomplete" (a visitor, 22 Dec 2026: the heading read "2,128 species (from
        // 50,000 specimens) (Search Results truncated due to result set size)." and split the summary around it).
        int ttTruncatedAt = request.getAttribute("resultTruncatedAt") instanceof Integer ? (Integer) request.getAttribute("resultTruncatedAt") : 0;
        String ttCountLine = ResultCounts.truncated(ResultCounts.speciesList(resultRank, ttTaxa, ttRows, ttSpecimenCount, ttTicked), ttTruncatedAt);
        // A list by species (Brian Fisher, 23 Dec 2026, the general rule of taxonomic counts): two lines from the
        // tally of the search's specimens (SearchTally, ResultCounts.speciesLines): "4 species (2 named, 2
        // morphospecies) · 220 specimens · 14 imaged specimens" and under it "3 species with images · 50 specimens
        // identified only to genus (4 imaged): show them". "(indet)" is never among the species.
        ResultCounts.SpeciesLines ttLines = ttTally == null ? null : ResultCounts.speciesLines(ttTally, ttTruncatedAt);
        if (ttLines != null) ttCountLine = ttLines.first;
        // A list by genus (the audit rows, items 3 and 4): what is not a genus of ants is said on a second line and
        // listed under the genera; a result with only specimens of other families says so.
        boolean ttGenusList = "genus".equals(resultRank) && ttAll != null;
        String ttOtherFamilies = !ttGenusList ? null : ResultCounts.otherFamilies(ttAll.otherFamilySpecimens(), ttAll.otherFamilyImaged(), ttAll.otherFamilyCount());
        if (ttGenusList && ttAll.specimens > 0 && ttAll.otherFamilySpecimens() == ttAll.specimens) {
            ttCountLine = ResultCounts.onlyOtherFamilies(ttAll.specimens, ttAll.imaged, ttAll.otherFamilyCount(), null, "genera");
            ttOtherFamilies = null;
        }
        // the genus names that are not genera (AntCat does not know them): not in the list above or its count
        java.util.List<ResultItem> ttGeneraApart = ttGenusList ? advancedSearchResults.getGenusListApart() : new java.util.ArrayList<ResultItem>();
        java.util.List<TaxonTable.Row> ttApartRows = ttWhole != null ? ttWhole.rows(ttGeneraApart, "genus") : TaxonTable.rows(ttSpecimens, ttGeneraApart, "genus");
        boolean ttApartUnrecognized = ttGenusList && advancedSearchResults.allGeneraApartUnrecognized();
        int ttApartSpecimens = 0, ttApartImaged = 0;
        for (TaxonTable.Row ttApartRow : ttApartRows) { ttApartSpecimens += ttApartRow.specimens; ttApartImaged += ttApartRow.imaged; }
        String ttGeneraApartPart = ResultCounts.generaApart(ttGeneraApart.size(), ttApartSpecimens, ttApartImaged, ttApartUnrecognized); %>
<%-- on a phone "Download this table" stays at the right of the first count line; it wrapped to a line of its own
     between the two count lines (24 Dec 2026) --%>
<style>@media (max-width: 760px) { #tt_count_row { flex-wrap:nowrap; align-items:flex-start; } #tt_count_row .result_count_end { flex:0 0 auto; white-space:nowrap; } }</style>
<div id="tt_count_row" class="result_count_row">
  <p id="result_count" class="result_count" data-taxa="<%= ttTaxa == null ? 0 : ttTaxa.size() %>" data-specimens="<%= ttSpecimenCount %>"><%= Html.esc(ttCountLine) %></p>
<%@ include file="/search/namesSwitch.jsp" %>
  <span class="result_count_end"><a id="tb_download_table" rel="nofollow" href="<%= Html.escAttr(AntwebProps.getDomainApp() + "/advancedSearch.do?" + ttTableQuery + "&resultRank=" + Html.url(resultRank) + "&output=download") %>" title="This table as a tab-delimited file.">Download this table</a></span>
</div>
<%      if (ttLines != null && !ttLines.second().isEmpty()) {
            // "show them": the same search, its unidentified material only, by specimen (species equals "(indet)");
            // when no criterion of the search form can say it (the specimens differ in their epithet), the link
            // leads to the section under the species instead, and says so.
            java.util.Map<String, String> ttAllCriteria = ttTally.unidentifiedCriteria();
            String ttShowHref = ttAllCriteria == null ? "#unidentified_material" : AntwebProps.getDomainApp() + "/advancedSearch.do?" + SearchLinks.narrowed(ttQuery, ttAllCriteria, false);
            boolean ttFirstPart = true; %>
<p id="result_count_more" class="result_count_more"><%
            if (ttLines.withImages != null) { ttFirstPart = false; %><span id="species_with_images"><%= Html.esc(ttLines.withImages) %></span><% }
            if (ttLines.unidentified != null) { %><%= ttFirstPart ? "" : Html.esc(ResultCounts.DOT) %><span id="unidentified_count"><%= Html.esc(ttLines.unidentified) %></span>: <a id="unidentified_show" rel="nofollow" href="<%= Html.escAttr(ttShowHref) %>"><%= ttAllCriteria == null ? ResultCounts.LISTED_BELOW : ResultCounts.showThem(ttTally.unidentifiedSpecimens()) %></a><% ttFirstPart = false; }
            if (ttLines.notRecognized != null) { %><%= ttFirstPart ? "" : Html.esc(ResultCounts.DOT) %><span id="not_recognized_count"><%= Html.esc(ttLines.notRecognized) %></span>: <a id="not_recognized_show" href="#names_not_recognized"><%= ResultCounts.LISTED_BELOW %></a><% ttFirstPart = false; }
            if (ttLines.otherFamilies != null) { %><%= ttFirstPart ? "" : Html.esc(ResultCounts.DOT) %><span id="other_families_count"><%= Html.esc(ttLines.otherFamilies) %></span>: <a id="other_families_show" href="#other_families"><%= ResultCounts.LISTED_BELOW %></a><% } %></p>
<%      }
        if (ttGenusList && (ttOtherFamilies != null || ttGeneraApartPart != null)) {
            boolean ttFirstPart = true; %>
<p id="result_count_more" class="result_count_more"><%
            if (ttGeneraApartPart != null) { ttFirstPart = false; %><span id="genera_apart_count"><%= Html.esc(ttGeneraApartPart) %></span>: <a id="genera_apart_show" href="#genera_apart"><%= ResultCounts.LISTED_BELOW %></a><% }
            if (ttOtherFamilies != null) { %><%= ttFirstPart ? "" : Html.esc(ResultCounts.DOT) %><span id="other_families_count"><%= Html.esc(ttOtherFamilies) %></span>: <a id="other_families_show" href="#other_families"><%= ResultCounts.LISTED_BELOW %></a><% } %></p>
<%      }
    } %>
<%@ include file="/search/listNotFound.jsp" %>

<div id="domain" style="display:none;"><%= AntwebProps.getDomainApp() %></div>
<%
    String use_thumb = new String();
    String the_cookie = "thumbs";
    Cookie the_cookies [] = request.getCookies ();
    Cookie reallyCookie = null;
       if (the_cookies != null) {
           for (Cookie theCookie : the_cookies) {
               if (theCookie.getName().equals(the_cookie)) {
                   reallyCookie = theCookie;
                   break;
               }
           }
    }
    if (reallyCookie == null) {
       use_thumb = "h";   
    } else {
       use_thumb = reallyCookie.getValue();   
    }
    // the shot the address names (imgView=) comes first; else the one chosen last (cookie thumbs)
    if (request.getParameter("imgView") != null) use_thumb = org.calacademy.antweb.util.PageScope.shot(request.getParameter("imgView"));
    String choice_is = use_thumb;
    String profile = "p";
    String dorsal = "d";    
    String label = "l";
    String ventral = "v";
     
    boolean useShot = true;
    /* Shot being in the request is what determines which page to return in CompareResultsAction.java.
       single image page(multiTaxaOneView-body.jsp) or a multi image page (multiTaxaComparison-body.jsp)(h, p, d , l).
       This code is triplicated (Luke, this is your legacy) Also found in specimenReport.jsp, taxonChildImages.jsp.
       Was that if a user was logged in they would see the all. Still that way, for some reason on the live site. 
       On the local machine the use_thumb was "a" when users not logged in. On the live site it is "d". 
       Comes from reallyCookie? Do not understand this.       
    */    
    if (use_thumb.equals(profile)) {
        choice_is = "Profile";
    } else if (use_thumb.equals(dorsal)) {
        choice_is = "Dorsal";
    } else if (use_thumb.equals(ventral)) {
        choice_is = "Ventral";    
    } else if (use_thumb.equals(label)) {
        choice_is = "Label";    
    } else if (use_thumb.equals("a")) {
        useShot = false;
    } else {
        choice_is = "Head";    
    }
    
    //A.log("advancedSearchResultsByTaxon-body.jsp use_thumb:" + use_thumb);
    
%>
<div id="page_data">
<form id="theform" name="taxaFromSearchForm" method="POST"><%= org.calacademy.antweb.util.Csrf.field(request) %>
    <input type="hidden" name="resultRank" value="species"/>
<% if (useShot) { %>
    <input id="thumb_choice" type="hidden" name="shot" value="<%= Html.escAttr(choice_is) %>" checked> 
<% } %>

<%-- Compact table (2026-12-19, Brian Fisher: the Comoros and Mayotte list was tall rows of names only): one row per
     species (genus, subfamily) with its specimens, imaged specimens and type specimens in this search, and for a
     search of 2 to 8 countries a column per country (search.TaxonTable). The old row of
     Compare Images, Map Results, Create Field Guide and Download Data is gone
     (2026-12-21); the tool bar above (compareImagesLink.jsp) uses the names of the ticked rows (Brian 2026-12-20: the "With selected" bar had a second Compare
     images that opened the old one-specimen page). The ticks are kept for this search in sessionStorage, so Back
     keeps them. --%>
<style>
#tt_select { display: flex; flex-wrap: wrap; gap: 6px 10px; align-items: center; margin: 0 0 6px; font-size: 13px; }
#tt_select button { padding: 3px 10px; font-size: 13px; border: 1px solid #8a9aa8; border-radius: 4px; background: #fff; cursor: pointer; }
#tt_select button:hover { background: #eef2f6; }
/* a phone: one layout whether or not species are ticked, so the table does not move with the first tick (staging,
   22 Dec 2026: at 400 px it moved 21 px, the shorter hint of a ticked list took one line less). Select all and
   Clear ticks share the first line; the hint has the line under them, with room for two lines of text. */
@media (max-width: 760px) {
  #tt_select #tt_clear { margin-left: auto; }
  #tt_select #tt_hint { order: 3; flex: 0 0 100%; line-height: 1.4; min-height: 2.8em; }
}
.tt_wrap { overflow-x: auto; }
table.tt { border-collapse: collapse; font-size: 13px; min-width: 420px; }
table.tt th { text-align: left; font-weight: bold; color: #333; border-bottom: 2px solid #b8c0c4; padding: 4px 10px 4px 4px; white-space: nowrap; position: sticky; top: 0; background: #fff; }
table.tt th.tt_n, table.tt td.tt_n { text-align: right; }
/* A long header stands on two lines so its column is no wider than its numbers need (Brian Fisher, 1 Jan 2027:
   "we need to shorten the column width: maybe two rows of texts for the header"). The words stay: D-TYP-3. */
table.tt th.tt_two { white-space: normal; width: 7.5em; min-width: 7.5em; line-height: 1.2; vertical-align: bottom; }
table.tt th { vertical-align: bottom; }
table.tt td { padding: 2px 10px 2px 4px; border-bottom: 1px solid #e6eaec; vertical-align: middle; white-space: nowrap; }
table.tt tbody tr:nth-child(even) td { background: #f7f9fa; }
table.tt tbody tr:hover td { background: #eef2f6; }
table.tt td.tt_name img { vertical-align: -3px; margin-right: 4px; width: 14px; height: 14px; }
table.tt td.tt_cb { width: 18px; }
table.tt .sdcb { display: inline !important; }
table.tt td.tt_zero { color: #bbb; }
table.tt th.tt_place { color: #556b83; }
/* the second count line, and the material that is not species: apart from the species, under them (23 Dec 2026) */
.result_count_more { clear: both; margin: -2px 0 8px; font-size: 14px; color: #253035; overflow-wrap: anywhere; }
.tt_apart { clear: both; margin: 26px 0 0; padding: 12px 0 0; border-top: 3px solid #b8c0c4; }
.tt_apart h2 { float: none; margin: 0 0 2px; padding: 0; font-size: 16px; color: #253035; }
.tt_apart p.tt_apart_note { margin: 0 0 8px; font-size: 13px; color: #555; }
.tt_apart table.tt td.tt_name { font-style: normal; }
.tt_apart table.tt { min-width: 0; }   /* four short columns: they fit a phone without scrolling sideways */
</style>
<%-- the controls row of the species list: Select all and what a tick does --%>
<div id="tt_species_part"<%= ttNoSpecies ? " hidden style=\"display:none\"" : "" %>>
<div id="tt_select" class="result_controls">
  <label><input type="checkbox" name="selectall" id="tt_selectall"> Select all</label>
<%  // the list of ticked names with every box emptied by hand: the buttons still show its species (their links name
    // them), which is what the line says (a visitor, 22 Dec 2026: the line said ticks narrow the list further, which was not true)
    String ttHint = ttTicked ? ResultCounts.untickedHint(resultRank)
        : ResultCounts.tickHint(resultRank); %>
  <%-- with ticks the script writes "3 ticked: the buttons above now show only these." here (compareImagesLink.jsp,
       tbTickedChanged) and shows Clear ticks, which keeps its room, so the row and the table under it do not move --%>
  <span id="tt_hint" aria-live="polite" data-hint="<%= Html.escAttr(ttHint) %>"><%= ttHint %></span>
  <button type="button" id="tt_clear" style="visibility:hidden" title="<%= ttTicked ? "Untick every taxon and go back to all taxa of the search" : "Untick every taxon" %>">Clear ticks</button>
</div>
<div class="tt_wrap aw-say-scroll"><table class="tt" id="taxon_table">
  <thead><tr><th class="tt_cb"></th><th><%= ttNameHead %></th><th class="tt_n">Specimens</th><th class="tt_n">Imaged</th><th class="tt_n tt_two" title="Type specimen records in this search: name-bearing types and other type material. A record is one catalogued specimen or part, not always one individual.">Type specimen records</th><%
    for (String c : ttCountries) { %><th class="tt_n tt_place"><%= Html.esc(c) %></th><% } %></tr></thead>
  <tbody>
    <logic:iterate id="row" collection="<%=taxonList%>" indexId="index">
		<logic:notEmpty name="row" property="pageParams">
<%      TaxonTable.Row ttRow = ((Integer) index) < ttRows.size() ? ttRows.get((Integer) index) : new TaxonTable.Row(); %>
			<tr class="tt_row">
				<td class="tt_cb"><span class="sdcb"><input type="checkbox" name="chosen" value="<bean:write name="index"/>"<%= ttTicked ? " checked" : "" %> aria-label="Select"/></span></td>
				<td class="tt_name"><%@include file="/common/statusDisplayRow.jsp" %><%
				  if (resultRank.equals("species")) { %><bean:define id="prettyname" name="row" property="fullName"/><a href="<%= AntwebProps.getDomainApp() %>/description.do?<bean:write name="row" property="pageParams"/>"><%= org.calacademy.antweb.util.SciName.html("species", org.calacademy.antweb.util.Html.esc(new Formatter().capitalizeFirstLetter((String) prettyname))) %></a><%
				  } else if (resultRank.equals("genus")) { %><bean:define id="genus" name="row" property="genus"/><a href="<%= AntwebProps.getDomainApp() %>/description.do?name=<%= org.calacademy.antweb.util.Html.escAttr(org.calacademy.antweb.util.Html.url(genus)) %>&rank=genus"><%= org.calacademy.antweb.util.SciName.html("genus", org.calacademy.antweb.util.Html.esc(new Formatter().capitalizeFirstLetter((String) genus))) %></a><%
				  } else if (resultRank.equals("subfamily")) { %><bean:define id="subfamily" name="row" property="subfamily"/><a href="<%= AntwebProps.getDomainApp() %>/description.do?name=<%= org.calacademy.antweb.util.Html.escAttr(org.calacademy.antweb.util.Html.url(subfamily)) %>&rank=subfamily"><%= org.calacademy.antweb.util.Html.esc(new Formatter().capitalizeFirstLetter((String) subfamily)) %></a><%
				  } else {
				    A.log("advancedSearchResultsByTaxon-body.jsp rank not found:" + resultRank);
				  } %></td>
				<td class="tt_n"><%= Formatter.commaFormat(ttRow.specimens) %></td>
				<td class="tt_n<%= ttRow.imaged == 0 ? " tt_zero" : "" %>"><%= Formatter.commaFormat(ttRow.imaged) %></td>
				<td class="tt_n<%= ttRow.types == 0 ? " tt_zero" : "" %>"><%= Formatter.commaFormat(ttRow.types) %></td><%
				for (String c : ttCountries) { int ttIn = ttRow.in(c); %><td class="tt_n<%= ttIn == 0 ? " tt_zero" : "" %>"><%= ttIn == 0 ? "&ndash;" : Formatter.commaFormat(ttIn) %></td><% } %>
			</tr>
		</logic:notEmpty>
	</logic:iterate>
  </tbody>
</table></div>
<p id="tt_key" style="font-size:12px;color:#555;margin:6px 0 0">Key: <img src="<%= AntwebProps.getDomainApp() %>/image/valid_name.png" width="11" height="12" alt=""> valid name<%-- the entries follow the rows: a subfamily is never a morphotaxon, and the red icon is named when a row carries it (24 Dec 2026) --%><% if (!"subfamily".equals(resultRank)) { %> &nbsp; <img src="<%= AntwebProps.getDomainApp() %>/image/morphoTaxon.gif" width="11" height="12" alt=""> <%= "genus".equals(resultRank) ? "morphogenus" : "morphospecies" %><% } if (request.getAttribute("ttKeyUnrecognized") != null) { %> &nbsp; <img id="tt_key_unrecognized" src="<%= AntwebProps.getDomainApp() %>/image/unrecognized.png" width="11" height="12" alt=""> name AntCat does not have<% } %>.<span class="aw-hover-only"> Point at an icon for the name's status.</span></p>
</div>
<script>
// Keep the ticked species of this search across Back and reloads (Brian 2026-12-20: Back lost the three Anochetus).
(function () {
  // The key is the search, not the address (2026-12-21): the list opened from the form and the one "Show all
  // species of the search" opens are the same search with the parameters in another order. So: the parameters
  // without the view's own (SearchLinks.VIEW_PARAMS) and without empty ones, sorted.
  // Nor the parameters that only say how a view shows things (2026-12-22): the tool bar keeps imagesFrom between the
  // views, so the address coming back from Compare images after "This search only" carries imagesFrom=search.
  // The rule is the tool bar's (tbTicksKey, compareImagesLink.jsp: VIEW and SHOWN there).
  var key = tbTicksKey(location.search);
  function wholeKey(href) { var at = href.indexOf('?'); return tbTicksKey(at < 0 ? '' : href.slice(at)); }
  function boxes() { return document.querySelectorAll('#taxon_table input[name="chosen"]'); }
  function nameOf(cb) { var td = cb.closest("tr").querySelector("td.tt_name"); return td ? td.textContent.replace(/\s+/g, " ").trim() : ""; }
  function save() {
    var names = [];
    Array.prototype.forEach.call(boxes(), function (cb) { if (cb.checked) names.push(nameOf(cb)); });
    try { sessionStorage.setItem(key, JSON.stringify(names)); } catch (e) {}
    if (typeof tbTickedChanged === "function") tbTickedChanged();
  }
  // The list of ticked names (ticked=1) has a key of its own: its name criterion is the ticked names, so the ticks
  // stored for the whole search are not read or written here. With nothing stored for it yet, its rows stay ticked
  // as the page wrote them; once a box is changed there, that choice is what Back restores.
  var TICKED_VIEW = <%= ttTicked %>;
  function restore() {
    var names = [], stored = null;
    try { stored = sessionStorage.getItem(key); } catch (e) {}
    if (stored === null && TICKED_VIEW) {
      Array.prototype.forEach.call(boxes(), function (cb) { cb.checked = true; });
      if (typeof tbTickedChanged === "function") tbTickedChanged();
      return;
    }
    try { names = JSON.parse(stored || "[]"); } catch (e) {}
    Array.prototype.forEach.call(boxes(), function (cb) { var n = nameOf(cb); cb.checked = n !== "" && names.indexOf(n) >= 0; });
    if (typeof tbTickedChanged === "function") tbTickedChanged();
  }
  document.addEventListener("change", function (e) {
    if (e.target && (e.target.name === "chosen" || e.target.name === "selectall")) {
      if (typeof tbTickedChanged === "function") tbTickedChanged();
      setTimeout(save, 0);
    }
  });
  document.addEventListener("click", function (e) { if (e.target && e.target.name === "selectall") setTimeout(save, 0); });
  // Clear ticks: every row unticked, and that is what Back restores
  // On the list of ticked names (a visitor, 22 Dec 2026: the boxes emptied, but the bar "Only the 3 ticked names"
  // and the 3 rows stayed): Clear ticks ends with all species of the search and nothing ticked, so it clears the
  // ticks kept for the whole search and goes where "Show all species of the search" goes.
  document.getElementById('tt_clear').addEventListener('click', function () {
    Array.prototype.forEach.call(boxes(), function (cb) { cb.checked = false; });
    var all = document.getElementById("tt_selectall"); if (all) all.checked = false;
    save();
    var whole = TICKED_VIEW ? document.getElementById('back_to_all') : null;
    if (whole) {
      var href = whole.getAttribute('href');
      try { sessionStorage.setItem(wholeKey(href), '[]'); sessionStorage.removeItem(key); } catch (e) {}
      location.href = href;
    }
  });
  // Only for a page that came back from the back/forward cache: pageshow also fires at the end of a normal load, and
  // restoring then cleared a tick made while the page was still loading (2026-12-21).
  window.addEventListener("pageshow", function (e) { if (e && e.persisted) restore(); });
  restore();
})();
</script>
<%-- Select all: specimen_list.js ticks the .sdcb boxes for any input named selectall. --%>
</form>
<%
    // What is not a species, under the species and apart from them (Brian Fisher, 23 Dec 2026, items 4 and 6): the
    // unidentified material of the search ("(indet)": specimens identified only to genus, subfamily or family) and
    // the names AntCat calls unidentifiable or unrecognized, each name with its specimens and imaged specimens of
    // this search, every number a link to those specimens (SearchLinks.narrowed). Never in the species count. It
    // replaces the line "N specimens not identified to genus (not counted as species)" of 2026-10-27 (B54).
    if (ttTally != null && ttOfSearch && !ttTally.unidentified.isEmpty()) { %>
<div id="unidentified_material" class="tt_apart">
<h2>Unidentified material</h2>
<%-- Not ticked like the species (the audit rows of 23 Dec 2026, item 7: a tick passes a species name to the views,
     and "Myrmicinae (indet)" is no name a search can ask for; they stay out of the Compare images chooser): each
     number is a link to those specimens by specimen, where the tool bar's Map, View images and Download are theirs. --%>
<p class="tt_apart_note">Specimens identified only to genus, subfamily or family. They are specimens of this search, and are not counted as species. A number opens those specimens, where Map, View images and Download work on them alone.</p>
<div class="tt_wrap aw-say-scroll"><table class="tt" id="unidentified_table">
  <thead><tr><th>Name</th><th>Identified to</th><th class="tt_n">Specimens</th><th class="tt_n">Imaged</th></tr></thead>
  <tbody>
<%      for (SearchTally.Group ttGroup : ttTally.unidentified) {
            java.util.Map<String, String> ttCriteria = ttGroup.criteria();
            String ttGroupHref = ttCriteria == null ? null : AntwebProps.getDomainApp() + "/advancedSearch.do?" + SearchLinks.narrowed(ttQuery, ttCriteria, false);
            String ttGroupImagedHref = ttCriteria == null ? null : AntwebProps.getDomainApp() + "/advancedSearch.do?" + SearchLinks.narrowed(ttQuery, ttCriteria, true); %>
    <tr class="tt_unidentified_row">
      <td class="tt_name"><% if (ttGroupHref != null) { %><a rel="nofollow" href="<%= Html.escAttr(ttGroupHref) %>"><%= Html.esc(ttGroup.name) %></a><% } else { %><%= Html.esc(ttGroup.name) %><% } %></td>
      <td><%= ttGroup.level.onlyTo() %></td>
      <td class="tt_n"><% if (ttGroupHref != null) { %><a class="tt_unidentified_specimens" rel="nofollow" href="<%= Html.escAttr(ttGroupHref) %>"><%= Formatter.commaFormat(ttGroup.specimens) %></a><% } else { %><%= Formatter.commaFormat(ttGroup.specimens) %><% } %></td>
      <td class="tt_n<%= ttGroup.imaged == 0 ? " tt_zero" : "" %>"><% if (ttGroupImagedHref != null && ttGroup.imaged > 0) { %><a class="tt_unidentified_imaged" rel="nofollow" href="<%= Html.escAttr(ttGroupImagedHref) %>"><%= Formatter.commaFormat(ttGroup.imaged) %></a><% } else { %><%= Formatter.commaFormat(ttGroup.imaged) %><% } %></td>
    </tr>
<%      } %>
  </tbody>
</table></div>
</div>
<%  }
    if (ttTally != null && ttOfSearch && !ttTally.notRecognized.isEmpty()) { %>
<div id="names_not_recognized" class="tt_apart">
<h2>Unidentifiable and unrecognized names</h2>
<p class="tt_apart_note">Names AntCat calls unidentifiable, or does not recognize. Their specimens are specimens of this search; the names are not counted as species and are not unidentified material.</p>
<div class="tt_wrap aw-say-scroll"><table class="tt" id="not_recognized_table">
  <thead><tr><th>Name</th><th>Status</th><th class="tt_n">Specimens</th><th class="tt_n">Imaged</th></tr></thead>
  <tbody>
<%      for (SearchTally.Group ttGroup : ttTally.notRecognized) {
            java.util.Map<String, String> ttCriteria = ttGroup.criteria();
            String ttGroupHref = AntwebProps.getDomainApp() + "/advancedSearch.do?" + SearchLinks.narrowed(ttQuery, ttCriteria, false);
            String ttGroupImagedHref = AntwebProps.getDomainApp() + "/advancedSearch.do?" + SearchLinks.narrowed(ttQuery, ttCriteria, true); %>
    <tr class="tt_not_recognized_row">
      <td class="tt_name"><% if (ttGroup.pageParams != null && !ttGroup.pageParams.isEmpty()) { %><a href="<%= AntwebProps.getDomainApp() %>/description.do?<%= Html.escAttr(ttGroup.pageParams) %>"><%= Html.esc(ttGroup.name) %></a><% } else { %><%= Html.esc(ttGroup.name) %><% } %></td>
      <td><%= Html.esc(ttGroup.status == null ? "" : ttGroup.status) %></td>
      <td class="tt_n"><a class="tt_not_recognized_specimens" rel="nofollow" href="<%= Html.escAttr(ttGroupHref) %>"><%= Formatter.commaFormat(ttGroup.specimens) %></a></td>
      <td class="tt_n<%= ttGroup.imaged == 0 ? " tt_zero" : "" %>"><% if (ttGroup.imaged > 0) { %><a class="tt_not_recognized_imaged" rel="nofollow" href="<%= Html.escAttr(ttGroupImagedHref) %>"><%= Formatter.commaFormat(ttGroup.imaged) %></a><% } else { %>0<% } %></td>
    </tr>
<%      } %>
  </tbody>
</table></div>
</div>
<%  }
    // A list by genus: the genus names that are not genera (Brian Fisher, 23 Dec 2026, the audit rows, item 3: "count
    // valid genera and morphogenera only. Unrecognized genera are shown apart, never hidden."), each with its
    // status, its specimens and imaged specimens of this search, the numbers links to those specimens.
    if ("genus".equals(resultRank) && ttAll != null && ttOfSearch) {
        java.util.List<ResultItem> ttApart = advancedSearchResults.getGenusListApart();
        java.util.List<TaxonTable.Row> ttApartCounts = ttWhole != null ? ttWhole.rows(ttApart, "genus") : TaxonTable.rows(ttSpecimens, ttApart, "genus");
        if (!ttApart.isEmpty()) { %>
<div id="genera_apart" class="tt_apart">
<h2><%= ResultCounts.generaApartHeading(advancedSearchResults.allGeneraApartUnrecognized()) %></h2>
<p class="tt_apart_note">Genus names that AntCat does not recognize as a valid genus. Their specimens are specimens of this search; the names are not counted as genera.</p>
<div class="tt_wrap aw-say-scroll"><table class="tt" id="genera_apart_table">
  <thead><tr><th>Genus name</th><th>Status</th><th class="tt_n">Specimens</th><th class="tt_n">Imaged</th></tr></thead>
  <tbody>
<%          for (int ttI = 0; ttI < ttApart.size(); ttI++) {
                ResultItem ttGenus = ttApart.get(ttI);
                TaxonTable.Row ttCount = ttApartCounts.get(ttI);
                java.util.Map<String, String> ttCriteria = new java.util.LinkedHashMap<String, String>();
                ttCriteria.put("genus", ttGenus.getGenus());
                ttCriteria.put("genusSearchType", "equals");
                String ttGroupHref = AntwebProps.getDomainApp() + "/advancedSearch.do?" + SearchLinks.narrowed(ttQuery, ttCriteria, false);
                String ttGroupImagedHref = AntwebProps.getDomainApp() + "/advancedSearch.do?" + SearchLinks.narrowed(ttQuery, ttCriteria, true); %>
    <tr class="tt_genus_apart_row">
      <td class="tt_name"><a rel="nofollow" href="<%= Html.escAttr(ttGroupHref) %>"><%= Html.esc(new Formatter().capitalizeFirstLetter(ttGenus.getGenus())) %></a></td>
      <td><%= Html.esc(advancedSearchResults.genusStatusShown(ttGenus)) %></td>
      <td class="tt_n"><a class="tt_genus_apart_specimens" rel="nofollow" href="<%= Html.escAttr(ttGroupHref) %>"><%= Formatter.commaFormat(ttCount.specimens) %></a></td>
      <td class="tt_n<%= ttCount.imaged == 0 ? " tt_zero" : "" %>"><% if (ttCount.imaged > 0) { %><a class="tt_genus_apart_imaged" rel="nofollow" href="<%= Html.escAttr(ttGroupImagedHref) %>"><%= Formatter.commaFormat(ttCount.imaged) %></a><% } else { %>0<% } %></td>
    </tr>
<%          } %>
  </tbody>
</table></div>
</div>
<%      }
    }
    // The specimens of other families (Brian Fisher, 21 October and 23 December 2026, the audit rows, item 4: "A
    // search that finds non-ants must say they are not ants, not call them unrecognized names, and must still show
    // them"): each name with its family, its specimens and imaged specimens of this search, every number a link.
    // Under a list by species and a list by genus. Never among the species, the genera or the unrecognized names.
    if (ttAll != null && ttOfSearch && !ttAll.otherFamilies.isEmpty()) { %>
<div id="other_families" class="tt_apart">
<h2>Other families (not ants)</h2>
<p class="tt_apart_note">Specimens of this search that are not ants: their family is not Formicidae. They are specimens of this search, and are not counted as species or genera of ants.</p>
<div class="tt_wrap aw-say-scroll"><table class="tt" id="other_families_table">
  <thead><tr><th>Name</th><th>Family</th><th class="tt_n">Specimens</th><th class="tt_n">Imaged</th></tr></thead>
  <tbody>
<%      for (SearchTally.Group ttGroup : ttAll.otherFamilies) {
            java.util.Map<String, String> ttCriteria = ttGroup.criteria();
            String ttGroupHref = ttCriteria == null ? null : AntwebProps.getDomainApp() + "/advancedSearch.do?" + SearchLinks.narrowed(ttQuery, ttCriteria, false);
            String ttGroupImagedHref = ttCriteria == null ? null : AntwebProps.getDomainApp() + "/advancedSearch.do?" + SearchLinks.narrowed(ttQuery, ttCriteria, true); %>
    <tr class="tt_other_family_row">
      <td class="tt_name"><% if (ttGroupHref != null) { %><a rel="nofollow" href="<%= Html.escAttr(ttGroupHref) %>"><%= Html.esc(ttGroup.name) %></a><% } else { %><%= Html.esc(ttGroup.name) %><% } %></td>
      <td><%= Html.esc(ttGroup.family == null ? "" : ttGroup.family) %></td>
      <td class="tt_n"><% if (ttGroupHref != null) { %><a class="tt_other_family_specimens" rel="nofollow" href="<%= Html.escAttr(ttGroupHref) %>"><%= Formatter.commaFormat(ttGroup.specimens) %></a><% } else { %><%= Formatter.commaFormat(ttGroup.specimens) %><% } %></td>
      <td class="tt_n<%= ttGroup.imaged == 0 ? " tt_zero" : "" %>"><% if (ttGroupImagedHref != null && ttGroup.imaged > 0) { %><a class="tt_other_family_imaged" rel="nofollow" href="<%= Html.escAttr(ttGroupImagedHref) %>"><%= Formatter.commaFormat(ttGroup.imaged) %></a><% } else { %><%= Formatter.commaFormat(ttGroup.imaged) %><% } %></td>
    </tr>
<%      } %>
  </tbody>
</table></div>
</div>
<%  } %>

</div>

<% } %>
