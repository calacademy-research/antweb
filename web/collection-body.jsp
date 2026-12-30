<%-- Body of the Collection page (collection.do, CollectionAction; session attribute collection): "Collection:
     <code>", the collecting data, the locality (bioregion, locality code and name linked to locality.do, country,
     island or adm1 linked to their pages, coordinates with 0, 0 shown as none, elevation, notes), the small map
     (maps/googleMapInclude.jsp, collection.getMap()), "N specimens of M species" (names not identified to genus are
     not species) and one row per specimen: image flag, code, name, type status, caste. mode=map or mode=compare adds
     checkboxes and a button posting to mapResults.do or compareResults.do. Stops after the collecting data when the
     collection has no locality. Docs: docs/flows/places.md, docs/numbers.md row 65. Tests:
     tests/e2e/test_specimen_pages.py::test_collection_page_lists_the_specimen, test_numbers_search.py::
     test_collection_counts_equal_a_search_and_the_api. --%><%@ page language="java" %>
<%@ page import = "java.util.*" %>
<%@ page import = "org.calacademy.antweb.*" %>
<%@ page import = "org.calacademy.antweb.geolocale.*" %>
<%@ page import = "org.calacademy.antweb.Formatter" %>
<%@ page import = "org.calacademy.antweb.util.*" %>
<%@ page import="org.calacademy.antweb.Taxon" %>
<%@ page import="org.calacademy.antweb.Collection" %>
<%@ page import="org.calacademy.antweb.search.ResultItem" %>
<%@ page errorPage = "error.jsp" %>
<%@ taglib uri="/WEB-INF/struts-bean.tld" prefix="bean" %>
<%@ taglib uri="/WEB-INF/struts-html.tld" prefix="html" %>
<%@ taglib uri="/WEB-INF/struts-logic.tld" prefix="logic" %>

<%@ page import="org.calacademy.antweb.Overview" %>
<%@ page import="org.calacademy.antweb.util.*" %>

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
   String projectName = "";
   //Login accessLogin = LoginMgr.getAccessLogin(request);

   String the_page = HttpUtil.getTarget(request);

   if (org.calacademy.antweb.util.HttpUtil.isStaticCallCheck(request, out)) return;

   Overview overview = OverviewMgr.getOverview(request);
   if (overview == null) overview = ProjectMgr.getProject(Project.ALLANTWEBANTS);
%>

<logic:present parameter="mode">
  <bean:parameter id="mode" name="mode"/>
</logic:present>
<logic:notPresent parameter="mode">
  <bean:define id="mode" value=""/>
</logic:notPresent>

<%
  // the collection of this request (CollectionAction); the session's for Compare and Map of a collection
  Collection collection = (Collection) request.getAttribute("collection");
  if (collection == null) collection = (Collection) session.getAttribute("collection");
  //A.log("collection-body.jsp collection:" + collection);
  Taxon taxon = (Taxon) session.getAttribute("taxon");
  
  // If page is accessed directly (perhaps by a bot) the specimen will be null.
  Specimen specimen = (Specimen) session.getAttribute("specimen");

  Formatter formatter = new Formatter();
%>

<input id="for_print" type="text" value="AntWeb. Available from: <%= Html.escAttr(HttpUtil.getFullJspTarget(request)) %>">
<input id="for_web" type="text" value="URL: <%= Html.escAttr(HttpUtil.getFullJspTarget(request)) %>">
<br>
<div class="page_contents">
<h1>Collection: <%= Html.esc(collection.getCode()) %>	</h1>
</div>

<div class="page_divider"></div>

<div id="page_data">
<div id="overview_data" class="plain">
<ul>
<li><b>Collection code: </b></li>
<li><bean:write name="collection" property="collectionCode"/></li>
</ul>

<% if (Utility.displayEmptyOrNotBlank(collection.getCollectedBy())) { %>
<ul>
<li><b>Collected by: </b></li>
<li id="collection_collectors"><%= SpecimenShow.collectorLinks(AntwebProps.getDomainApp(), collection.getCollectedBy()) %></li>
</ul>
<% } %>


<% if (Utility.displayEmptyOrNotBlank(collection.getDateCollectedStart())) { %>
<ul>
<li><b>Date collected start: </b></li>
<li><bean:write name="collection" property="dateCollectedStart"/></li>
</ul>
<% } %>

<% if (Utility.displayEmptyOrNotBlank(collection.getDateCollectedEnd())) { %>   
<ul>
<li><b>Date collected end: </b></li>
<li><%= Html.esc(collection.getDateCollectedEnd()) %></li>
</ul>
<% } %>

<% if (Utility.displayEmptyOrNotBlank(collection.getMethod())) { %>
<ul>
<li><b>Sampling method: </b></li>
<li><bean:write name="collection" property="method"/></li>
</ul>

<% } %>
<% if (Utility.displayEmptyOrNotBlank(collection.getHabitat())) { %>
<ul>
<li><b>Habitat: </b></li>
<li><bean:write name="collection" property="habitat"/></li>
</ul>
<% } %>
<% if (Utility.displayEmptyOrNotBlank(collection.getMicrohabitat())) { %>
<ul>
<li><b>Microhabitat: </b></li>
<li><bean:write name="collection" property="microhabitat"/></li>
</ul>
<% }

   Locality locality = collection.getLocality();
   if (locality == null) {
     AntwebUtil.log("collection-body.jsp collection:" + collection + " has null locality for request:" + request.getQueryString());
     // the page ends here: the empty-row script, which the end of the page would have included
     %><%@ include file="/common/emptyRows.jsp" %><%
     return;
   }
   if (Utility.displayEmptyOrNotBlank(locality.getLocalityCode())) { %>

<ul>
<li><b>Bioregion: </b></li>
  <li><%= Html.esc(locality.getBioregion()) %></li>
</ul>

<ul>
<li><b>Locality code: </b></li>
<li><a href='locality.do?code=<%= Html.escAttr(Html.url(locality.getLocalityCode())) %>'><%= Html.esc(locality.getLocalityCode()) %></a></li>
</ul>

<% } %>
<% if (Utility.displayEmptyOrNotBlank(locality.getLocalityName())) { %>

<ul>
<li><b>Locality name: </b></li>
<% if (locality.getLocalityCode() != null) { %>
<li><%= Html.esc(locality.getLocalityName()) %></li>
<% } else { %>
<li><a href='locality.do?name=<%= Html.escAttr(Html.url(locality.getLocalityName())) %>'><%= Html.esc(locality.getLocalityName()) %></a></li>
<% } %>
</ul>

<% } %>

<%-- 2026-11-11 (Brian Fisher: an oceanic island is its own country): a collection of Hawaii has country Hawaii and
     island Hawaii; the Island line below is enough. --%>
<% if (Utility.displayEmptyOrNotBlank(locality.getCountry()) && !(locality.getCountry() != null && locality.getCountry().equals(locality.getIslandCountry()))) { %>
<ul>
<li><b>Country: </b></li>
<%
   String countryLink = "";
   if (locality.getCountry() != null) {
     countryLink = "<a href='" + AntwebProps.getDomainApp() + "/country.do?name=" + Html.escAttr(Html.url(locality.getCountry())) + "'>" + Html.esc(locality.getCountry()) + "</a>";
   } %>
<li><%= countryLink %></li>
</ul>
<% }


     if (locality.getIslandCountry() != null) { %>
		<ul><li><b>Island: </b></li>
		<%
		   String islandCountryLink = "";
		     Geolocale island = GeolocaleMgr.getIsland(locality.getIslandCountry());
		     //A.log("locality-body.jsp adm1:" + adm1 + " country:" + locality.getCountry() + " adm1:" + locality.getAdm1());
		     if (island != null) {
  	 	       //A.log("locality-body.jsp parent:" + adm1.getParent() + " adm1:" + adm1.getName());
  			   islandCountryLink = "<a href='" + AntwebProps.getDomainApp() + "/island.do?name=" + Html.escAttr(Html.url(island.getName())) + "'>" + Html.esc(island.getName()) + "</a>";
  		     } %>
		<li><%= islandCountryLink %></li></ul>
  <% } else {
        if (Utility.displayEmptyOrNotBlank(locality.getAdm1())) { %>
        <ul>
        <li><b>Adm1: </b></li>
        <%
           String adm1Link = "";
           if (locality.getAdm1() != null) {
             adm1Link = "<a href='" + AntwebProps.getDomainApp() + "/adm1.do?name=" + Html.escAttr(Html.url(locality.getAdm1())) + "&amp;country=" + Html.escAttr(Html.url(locality.getCountry())) + "'>" + Html.esc(locality.getAdm1()) + "</a>";
           } %>
        <li><%= adm1Link %></li>
        </ul>
        <%
        } %>
        <%-- an Adm2 that only repeats Adm1 is left out, as on the specimen page --%>
        <% if (Utility.displayEmptyOrNotBlank(locality.getAdm2()) && !SpecimenShow.adm2Repeats(locality.getAdm1(), locality.getAdm2())) { %>
        <ul>
        <li><b>Adm2: </b></li>
        <li><bean:write name="collection" property="locality.adm2"/></li>
        </ul>
        <% }
      } %>

		<% 
		//Locality locality = collection.getLocality();
		
		// 0, 0 is how a locality without coordinates is stored: show none rather than a point in the Gulf of Guinea.
		boolean noCoordinates = locality.getDecimalLatitude() == 0 && locality.getDecimalLongitude() == 0;
		String lat = noCoordinates ? "" : new Float(locality.getDecimalLatitude()).toString();
		if (Utility.displayEmptyOrNotBlank(lat)) { %>
		<ul>
		<li><b>Latitude: </b></li>
		<li><%= Html.esc(Utility.notBlankValue(lat)) %></li>
		</ul>
		<% } %>

		<% 
		String lon = noCoordinates ? "" : new Float(locality.getDecimalLongitude()).toString();		
		if (Utility.displayEmptyOrNotBlank(lon)) { %>
		<ul>
		<li><b>Longitude: </b></li>
		<li><%= Html.esc(Utility.notBlankValue(lon)) %></li>
		</ul>
		<% } %>

		<% if (Utility.displayEmptyOrNotBlank(locality.getLatLonMaxError())) { %>
		<ul>
		<li><b>Lat/Long max error: </b></li>
		<li><%= Html.esc(Utility.notBlankValue(locality.getLatLonMaxError())) %></li>
		</ul>
		<% } %>

		<% if (Utility.displayEmptyOrNotBlank(locality.getElevation())) { %>
		<ul>
		<li><b>Elevation: </b></li>
		<li><%= Html.esc(Utility.notBlankValue(locality.getElevation())) %> <%= Utility.notBlank(locality.getElevation()) ? "m" : "" %></li>   
		</ul>
		<% } %>

		<% if (Utility.displayEmptyOrNotBlank(locality.getElevationMaxError())) { %>
		<ul>
		<li><b>Elevation max error: </b></li>
		<li><%= Html.esc(Utility.notBlankValue(locality.getElevationMaxError())) %></li>
		</ul>
		<% } %>

		<% if (Utility.displayEmptyOrNotBlank(locality.getLocalityNotes())) { %>
		<ul>
		<li><b>Locality notes: </b></li>
		<li><%= Html.esc(Utility.notBlankValue(locality.getLocalityNotes())) %></li>
		</ul>
		<% } %>



        <% if (Utility.displayEmptyOrNotBlank(collection.getCollectionNotes())) { %>
        <ul>
        <li><b>Collection notes: </b></li>
        <li><%= Html.esc(SpecimenShow.pipeList(collection.getCollectionNotes())) %></li>
        </ul>
        <% } %>

</div>
<div class="left">

<% 
    Map map = collection.getMap(); 
    String object = "collection";
    String objectName = collection.getCode();
    String mapType = "collection";
%> 
        <div class="small_map">         
            <%@include file="/maps/googleMapPreInclude.jsp" %>  
            <%@include file="/maps/googleMapInclude.jsp" %>  
        </div>

    </div>
</div>
<div class="clear"></div>
<div id="page_data">
<br /><br />
<%-- Red-flagged specimens are not counted or listed (D-NUM-6), as in every search; the line says how many and shows them. --%>
<% if (collection.getRedFlagged() > 0 && !HttpUtil.isBot(request)) { %>
<p id="red_flags_not_shown"><%= Html.esc(org.calacademy.antweb.search.ResultCounts.redFlaggedNotShown(collection.getRedFlagged())) %> <a rel="nofollow" href="<%= Html.escAttr(SpecimenShow.collectionSearchHref(AntwebProps.getDomainApp(), collection.getCode(), org.calacademy.antweb.home.SpecimenDb.FLAG_INCLUDE)) %>"><%= org.calacademy.antweb.search.ResultCounts.redFlaggedShowLink(collection.getRedFlagged()) %></a>.</p>
<% } %>
<% if (collection.getResults().size() < 1) { //.getSpecimens() %>

<%= collection.getRedFlagged() > 0 ? "All specimens of this collection are red-flagged; they are not counted." : "No specimens in this collection." %>

<% } else if (collection.getResults().size() > 0) { //getSpecimens(). 

     String recordCountString = A.commaFormat(collection.getResults().size()) + " specimens";  

     int speciesCount = 0;
     if (collection.getResults().size() > 0) {
       HashSet speciesSet = new HashSet();
       ArrayList<ResultItem> results = collection.getResults();
       for (ResultItem resultItem : results) {
         // Names not identified to genus are not species (Brian Fisher, 2026-10-22; B52, 2026-10-27).
         if (org.calacademy.antweb.home.PlaceTotals.isIdentifiedToGenus(resultItem.getGenus())) speciesSet.add(resultItem.getFullName());
       }
       speciesCount = speciesSet.size();
     }
     if (speciesCount > 0) {
       //A.log("collection-body.jsp speciesCount:" + speciesCount);
       recordCountString += " of " + A.commaFormat(speciesCount) + " species";
     }

     boolean useSpecimenReport = AntwebProps.isDevMode();
     // the following is a workaround for antweb_test...
     boolean reallyUseSpecimenReport = false;
     if (reallyUseSpecimenReport) {
 
       String pageContainer = "collection";
 
       if (request.getParameter("sortBy") != null) {
        collection.sortBy(request.getParameter("sortBy")); 
       }

       session.setAttribute("taxon", collection.getResultsAsTaxon());

       int limit = 1000 - 1;   // the last index shown (specimenReport.jsp shows index 0 to limit): 1000 rows
 %>
       <%@include file="/specimenReport.jsp" %> 

 <%  } else { %>

<h3><%= recordCountString %></h3>  <!-- getSpecimens(). -->

<%-- The specimens in a real table (2026-12-21; floated divs of a fixed width before: a cell that wrapped pushed its
     words into the next column). A click on a heading sorts, the box filters (common/sortTable.js); the link opens
     the same specimens in the advanced search, which has the map, the images and the download. --%>
<p class="aw-list-tools">
<label for="specimen_filter">Filter these specimens: </label><input type="search" id="specimen_filter" data-filter-for="specimen_table" placeholder="code, taxon, caste, type" autocomplete="off">
<span id="specimen_filter_count" data-filter-count="specimen_table" aria-live="polite"></span>
<% if (!HttpUtil.isBot(request)) { %>
<a id="collection_in_search" rel="nofollow" href="<%= Html.escAttr(SpecimenShow.collectionSearchHref(AntwebProps.getDomainApp(), collection.getCode(), org.calacademy.antweb.home.SpecimenDb.FLAG_EXCLUDE)) %>">Open these specimens in search</a> (map, images, download)
<% } %>
</p>

<% // the request's mode= (the bean "mode" above): Map or Compare of the ticked specimens
   boolean selectable = "map".equals(request.getParameter("mode")) || "compare".equals(request.getParameter("mode")); %>
<logic:equal name="mode" value="map">
<form action="mapResults.do" name="taxaFromSearchForm" method="POST"><%= org.calacademy.antweb.util.Csrf.field(request) %>
<input type="hidden" name="resultRank" value="specimen"/>
</logic:equal>
<logic:equal name="mode" value="compare">
<form action="compareResults.do" name="taxaFromSearchForm" method="POST"><%= org.calacademy.antweb.util.Csrf.field(request) %>
<input type="hidden" name="resultRank" value="specimen"/>
</logic:equal>

<logic:equal name="mode" value="map">
<b>SELECT ALL</b>
<input type="checkbox" name="selectall" onClick="selectAll(document.taxaFromSearchForm);">
<input type="submit" class="submit" value="Map &#187;" align="right"/>
</logic:equal>
<logic:equal name="mode" value="compare"> 
<b>SELECT ALL</b>
<input type="checkbox" name="selectall" onClick="selectAll(document.taxaFromSearchForm);">
<input type="submit" class="submit" value="Compare &#187;" align="right"/>
</logic:equal>

<table id="specimen_table" class="aw-list aw-sortable">
<thead><tr><% if (selectable) { %><th data-sort="none"></th><% } %><th data-sort="natural">Code</th><th>Taxon</th><th>Caste</th><th>Type status</th><th data-sort="number">Images</th><th>Owned by</th></tr></thead>
<tbody>
<%
   int rowIndex = -1;
   for (ResultItem resultItem : collection.getResults()) {
     ++rowIndex;   // the index in the results: what Map and Compare are sent for a ticked row
     String rowCode = resultItem.getCode() == null ? "" : resultItem.getCode();
     int antImages = Math.max(0, resultItem.getImageCount());
     int labelImages = Math.max(0, resultItem.getLabelCount());
     String rowOwnedBy = Html.esc(resultItem.getOwnedBy());
     if (Utility.notBlank(resultItem.getMuseumCode()) && !rowOwnedBy.isEmpty()) {
       rowOwnedBy = "<a href=\"" + Html.escAttr(SpecimenShow.museumHref(AntwebProps.getDomainApp(), resultItem.getMuseumCode())) + "\">" + rowOwnedBy + "</a>";
     }
%>
<tr>
<% if (selectable) { %><td><input type="checkbox" name="chosen" value="<%= rowIndex %>"/></td><% } %>
<td><% if (!rowCode.isEmpty()) { %><a href="specimen.do?name=<%= Html.escAttr(Html.url(rowCode)) %>"><b><%= Html.esc(rowCode.toUpperCase()) %></b></a><% } %></td>
<td><% if (Utility.notBlank(resultItem.getPageParams())) { %><a href="description.do?<%= Html.escAttr(resultItem.getPageParams()) %>"><%= SciName.specimenHtml(resultItem.getGenus(), Html.esc(SpecimenShow.rowTaxon(resultItem.getGenus(), resultItem.getSpecies()))) %></a><% } %></td>
<td><%= Html.esc(resultItem.getCaste()) %></td>
<td><%= Html.esc(resultItem.getType()) %></td>
<td class="num" data-v="<%= antImages %>"><% if ((antImages > 0 || labelImages > 0) && !rowCode.isEmpty()) { %><a href="specimenImages.do?name=<%= Html.escAttr(Html.url(rowCode)) %>" title="Images of <%= Html.escAttr(rowCode.toUpperCase()) %>"><%= A.commaFormat(antImages) %></a><%= org.calacademy.antweb.ImageCounts.labels(labelImages) %><% } else { %>0<% } %></td>
<td><%= rowOwnedBy %></td>
</tr>
<% } %>
</tbody>
</table>
<%@ include file="/common/imagesDefinition.jsp" %>
<script type="text/javascript" src="<%= AntwebProps.getDomainApp() %><%= org.calacademy.antweb.util.Asset.url(application, "/common/sortTable.js") %>"></script>
  <% } %>

<% } %>

<logic:equal name="mode" value="map">
</form>
</logic:equal>
<logic:equal name="mode" value="compare">
</form>
</logic:equal>

<% 
   String institutionsStr = collection.getInstitutionsStr();
   // example with multiple attributions: /collection.do?name=Ma-D-02-1-01
   
   String amissEmail = collection.getAmissEmail();
 %>
<div class=clear></div>
<br />
<%-- The form the link "See something amiss? Let us know." opens (2026-12-29, D-743); its own button is not shown here. --%><div id="page_feedback" class="fb_no_pill"<%= org.calacademy.antweb.util.Feedback.pageData(null, null, collection.getCode()) %>><%@ include file="/common/feedbackButton.jsp" %></div>
<p>Specimen data uploaded by <%= institutionsStr %> | <a id="amiss-report" class="amiss-report" href="<%= Html.escAttr(org.calacademy.antweb.util.AmissLink.href(amissEmail, "collection " + collection.getCode(), the_page)) %>">See something amiss? Let us know.</a></p>
</div>

<%@ include file="/common/emptyRows.jsp" %>
