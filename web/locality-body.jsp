<%-- Body of the Locality page (locality.do, LocalityAction; request attribute locality): "Locality: <name>", code,
     name, bioregion, museum, country, island or adm1 (linked to their pages), coordinates (0, 0 shown as none),
     elevation, errors and notes; Show All Species and Show All Specimens links to the advanced search by locality
     code, else name (not for bots); the small map (maps/googleMapInclude.jsp, locality.getMap()); and one row per
     collection code, linked to collection.do; red-flagged specimens are not counted, and a line says how many (D-NUM-6). Docs: docs/flows/places.md, docs/numbers.md row 66. Tests:
     tests/e2e/test_specimen_pages.py::test_locality_page_lists_the_specimens_collection, test_numbers_search.py::
     test_locality_collections_equal_the_codes_of_its_specimens. --%><%@ page language="java" %>
<%@ page import = "java.util.ResourceBundle" %>
<%@ page import = "java.util.ArrayList" %>
<%@ page import = "org.calacademy.antweb.*" %>
<%@ page import = "org.calacademy.antweb.util.*" %>
<%@ page import = "org.calacademy.antweb.geolocale.*" %>
<%@ page import="org.calacademy.antweb.Utility" %>

<%@ page errorPage = "error.jsp" %>
<%@ taglib uri="/WEB-INF/struts-bean.tld" prefix="bean" %>
<%@ taglib uri="/WEB-INF/struts-html.tld" prefix="html" %>
<%@ taglib uri="/WEB-INF/struts-logic.tld" prefix="logic" %>

<% 
    Locality locality = (Locality) request.getAttribute("locality");
    
    Taxon taxon = (Taxon) session.getAttribute("taxon");
    Specimen specimen = (Specimen) session.getAttribute("specimen");

    Overview overview = OverviewMgr.getOverview(request);
    if (overview == null) overview = ProjectMgr.getProject(Project.ALLANTWEBANTS);
    
    String the_page = HttpUtil.getTarget(request);
    String pageContainer = "showBrowse";
%>
<input id="for_print" type="text" value="AntWeb. Available from: <%= Html.escAttr(HttpUtil.getFullJspTarget(request))%>">
<input id="for_web" type="text" value="URL: <%= Html.escAttr(HttpUtil.getFullJspTarget(request))%>">
<div class="page_contents">
    <h1>Locality: <bean:write name="locality" property="localityName"/></h1>
</div>

<div class="page_divider"></div>

<div id="page_data">
    <div id="overview_data" class="plain">
		<ul>
		<li><b>Locality code: </b></li>
		<li><%= Html.esc(locality.getLocalityCode()) %></li>
		</ul>

		<ul>
		<li><b>Locality name: </b></li>
		<li><bean:write name="locality" property="localityName"/></li>
		</ul>
		
		<ul>
		<li><b>Bioregion: </b></li>
		<li><bean:write name="locality" property="bioregion"/></li>
		</ul>		

		<ul>
		<li><b>Museum: </b></li>
		  <li><a href="<%= Html.escAttr(SpecimenShow.museumHref(AntwebProps.getDomainApp(), locality.getMuseumCode())) %>"><%= Html.esc(locality.getMuseumName()) %></a></li>
		</ul>

		<%-- 2026-11-11 (Brian Fisher: an oceanic island is its own country): a locality of Hawaii has country Hawaii and
		     island Hawaii; the Island line below is enough. --%>
		<% if (Utility.displayEmptyOrNotBlank(locality.getCountry()) && !(locality.getCountry() != null && locality.getCountry().equals(locality.getIslandCountry()))) { %>
		<ul><li><b>Country: </b></li>
		<%
		   String countryLink = "";
		   if (locality.getCountry() != null) {
			 countryLink = "<a href='" + AntwebProps.getDomainApp() + "/country.do?name=" + Html.escAttr(Html.url(locality.getCountry())) + "'>" + Html.esc(locality.getCountry()) + "</a>";
		   } %>
		<li><%= countryLink %></li></ul>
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
		<ul><li><b>Adm1: </b></li>
		<%
		   String adm1Link = "";
           Geolocale adm1 = GeolocaleMgr.getAdm1(locality.getAdm1(), locality.getCountry());
           A.log("locality-body.jsp adm1:" + adm1 + " country:" + locality.getCountry() + " adm1:" + locality.getAdm1());
           if (adm1 == null) {
             adm1Link = Html.esc(locality.getAdm1());
           } else {
             //A.log("locality-body.jsp parent:" + adm1.getParent() + " adm1:" + adm1.getName());
             adm1Link = "<a href='" + AntwebProps.getDomainApp() + "/adm1.do?id=" + adm1.getId() + "'>" + adm1.getName() + "</a>";
           } %>
		<li><%= adm1Link %></li></ul>
		<% } %>

		<%-- an Adm2 that only repeats Adm1 is left out, as on the specimen page --%>
		<% if (Utility.displayEmptyOrNotBlank(locality.getAdm2()) && !SpecimenShow.adm2Repeats(locality.getAdm1(), locality.getAdm2())) { %>
		<ul><li><b>Adm2: </b></li>
		<li><bean:write name="locality" property="adm2"/></li></ul>
		<% }
     }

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
		<li><bean:write name="locality" property="latLonMaxError"/></li>
		</ul>
		<% } %>

		<% if (Utility.displayEmptyOrNotBlank(locality.getElevation())) { %>
		<ul>
		<li><b>Elevation: </b></li>
		<li><bean:write name="locality" property="elevation"/> <%= Utility.notBlank(locality.getElevation()) ? "m" : "" %></li>   
		</ul>
		<% } %>

		<% if (Utility.displayEmptyOrNotBlank(locality.getElevationMaxError())) { %>
		<ul>
		<li><b>Elevation max error: </b></li>
		<li><bean:write name="locality" property="elevationMaxError"/></li>
		</ul>
		<% } %>

		<% if (Utility.displayEmptyOrNotBlank(locality.getLocalityNotes())) { %>
		<ul>
		<li><b>Locality notes: </b></li>
		<li><bean:write name="locality" property="localityNotes"/></li>
		</ul>
		<% } %>

<% 
   // Show All Species and Show All Specimens.

   // The searches of this locality (SpecimenShow.localitySearchHref): red-flagged specimens stay out, as in every view
   // (D-571, D-NUM-6), and the line under them says how many, with a link that shows them. A locality with red-flagged
   // specimens only opens its searches with them, never an empty list.
   if (!HttpUtil.isBot(request)) {
     // Found by its name, the page counts every locality of that name: its searches go by the name too.
     String codeSearched = locality.isFoundByName() ? null : locality.getLocalityCode();
     String redFlagOption = locality.getSpecimenCount() == 0 && locality.getRedFlagged() > 0 ? org.calacademy.antweb.home.SpecimenDb.FLAG_INCLUDE : org.calacademy.antweb.home.SpecimenDb.FLAG_EXCLUDE;
     String speciesSearchUrl = SpecimenShow.localitySearchHref(AntwebProps.getDomainApp(), codeSearched, locality.getLocalityName(), "species", redFlagOption);
     String specimenSearchUrl = SpecimenShow.localitySearchHref(AntwebProps.getDomainApp(), codeSearched, locality.getLocalityName(), "specimen", redFlagOption);
     if (specimenSearchUrl != null) {
       out.println("<br><br><b><a rel='nofollow' href='" + Html.escAttr(speciesSearchUrl) + "'>Show All Species</a></b>");
       out.println(" | <b><a rel='nofollow' href='" + Html.escAttr(specimenSearchUrl) + "'>Show All Specimens</a></b>");
       // only where the two links above leave them out (a locality with red-flagged specimens only shows them already)
       if (locality.getRedFlagged() > 0 && locality.getSpecimenCount() > 0) {
         String withRedFlagged = SpecimenShow.localitySearchHref(AntwebProps.getDomainApp(), codeSearched, locality.getLocalityName(), "specimen", org.calacademy.antweb.home.SpecimenDb.FLAG_INCLUDE);
         out.println("<p id=\"red_flags_not_shown\">" + Html.esc(org.calacademy.antweb.search.ResultCounts.redFlaggedNotShown(locality.getRedFlagged()))
           + " <a rel='nofollow' href='" + Html.escAttr(withRedFlagged) + "'>" + org.calacademy.antweb.search.ResultCounts.redFlaggedShowLink(locality.getRedFlagged()) + "</a>.</p>");
       }
     }
   }
   %>

    </div>


    <div class="left">
		<%
		if (locality != null) {
		  if (locality.getMap() != null) {
			Map map = locality.getMap(); 
			String object = "locality";
			String objectName = locality.getObjectName();
			String mapType = "locality";
		%>
			<div class="small_map">
				<%@include file="/maps/googleMapPreInclude.jsp" %>  
				<%@include file="/maps/googleMapInclude.jsp" %>  
			</div>
		<%    } else {
			AntwebUtil.log("locality-body.jsp WSS.  No map for locality:" + locality.getLocalityName());
		  }
		} else {
		  AntwebUtil.log("locality-body.jsp WSS.  locality is null.  QueryString:" + request.getQueryString());
		}
		%>
    </div>
</div>

<div class="clear"></div>

<div id="page_data">
	<br /><br />
	<% if (locality.getCollections().size() < 1) { %>

	<%= locality.getSpecimenCount() == 0 && locality.getRedFlagged() > 0 ? "All specimens of this locality are red-flagged; they are not counted." : "No collection codes are recorded for the specimens of this locality." %>

	<% } else {
	  String pluralStr = (locality.getCollections().size() > 1) ? "s" : "";
	 %>

	<h3><%= A.commaFormat(locality.getCollections().size()) + "&nbsp;collection" + pluralStr  %> </h3>

	<div class="clear"></div>

	<%-- The collections in a real table (2026-12-21; floated divs before), with the dates and the number of specimens
	     of each from the one grouped query of LocalityDb. A click on a heading sorts (common/sortTable.js). --%>
	<p class="aw-list-tools">
	<label for="collection_filter">Filter these collections: </label><input type="search" id="collection_filter" data-filter-for="collection_table" placeholder="code, collector, method" autocomplete="off">
	<span id="collection_filter_count" data-filter-count="collection_table" aria-live="polite"></span>
	</p>
	<table id="collection_table" class="aw-list aw-sortable">
	<thead><tr><th data-sort="natural">Collection</th><th>Date collected</th><th>Collected by</th><th>Sampling method</th><th>Habitat</th><th data-sort="number">Specimens</th></tr></thead>
	<tbody>
<%  for (Collection row : locality.getCollections()) {
      String rowCode = row.getCollectionCode() == null ? "" : row.getCollectionCode();
      String rowHabitat = Utility.notBlank(row.getHabitat()) ? row.getHabitat() : "";
      if (Utility.notBlank(row.getMicrohabitat())) rowHabitat += (rowHabitat.isEmpty() ? "" : " - ") + row.getMicrohabitat(); %>
	<tr class="collection_row">
	<td><% if (!rowCode.isEmpty()) { %><a href="collection.do?name=<%= Html.escAttr(Html.url(rowCode)) %>"><b><%= Html.esc(rowCode.toUpperCase()) %></b></a><% } %></td>
	<td><%= Html.esc(SpecimenShow.dateRange(row.getDateCollectedStart(), row.getDateCollectedEnd())) %></td>
	<td><%= SpecimenShow.collectorLinks(AntwebProps.getDomainApp(), row.getCollectedBy()) %></td>
	<td><%= Html.esc(row.getMethod()) %></td>
	<td><%= Html.esc(rowHabitat) %></td>
	<td class="num" data-v="<%= row.getSpecimenCount() %>"><%= A.commaFormat(row.getSpecimenCount()) %></td>
	</tr>
<%  } %>
	</tbody>
	</table>
	<script type="text/javascript" src="<%= AntwebProps.getDomainApp() %><%= org.calacademy.antweb.util.Asset.url(application, "/common/sortTable.js") %>"></script>
	<% } %>

	<div class=clear></div>

	<% 
	  // For example of multiple "uploaded by" locality: /locality.do?name=JTL049770
	   String institutionsStr = locality.getInstitutionsStr();
	   String amissEmail = locality.getAmissEmail();
	%>
	<br />
<%-- The form the link "See something amiss? Let us know." opens (2026-12-29, D-743); its own button is not shown here. A locality found by its name shows every locality of that name, so it hands over no code and its reports go to the administrator. --%><div id="page_feedback" class="fb_no_pill"<%= org.calacademy.antweb.util.Feedback.recordData(locality.isFoundByName() ? null : locality.getLocalityCode()) %>><%@ include file="/common/feedbackButton.jsp" %></div>
	<p>Specimen data uploaded by <%= institutionsStr %> | <a id="amiss-report" class="amiss-report" href="<%= Html.escAttr(org.calacademy.antweb.util.AmissLink.href(amissEmail, "locality " + (locality.getLocalityCode() != null ? locality.getLocalityCode() : locality.getLocalityName()), the_page)) %>">See something amiss? Let us know.</a></p>
</div>

<%@ include file="/common/emptyRows.jsp" %>
