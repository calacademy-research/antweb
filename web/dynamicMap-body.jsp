<%-- Body of the large map page (dynamicMap.jsp) of bigMap.do (BigMapAction), mapResults.do and advancedSearch.do's
     map: a heading by kind (search results with searchMethod, country or adm1, locality, collection, specimen,
     museum, else taxon), the taxon's or specimen's links and hierarchy, the map (maps/googleMapInclude.jsp, large),
     a link to the same map limited to the country or adm1 (geolocaleFocus=true), and, unless the map was made in the
     last minute, the cache note with Refresh map for curators. Reads the session attributes map, taxon, specimen and
     title for mapResults.do, the request attributes map, mapTitle, mapTaxon and mapSpecimen for bigMap.do and the
     search's map; ends without output when mapResults.do finds no taxon in the session. Docs: docs/flows/places.md (Maps). Tests:
     tests/e2e/test_specimen_pages.py (test_specimen_map, test_taxon_and_place_maps), tests/unit/test_map_popups.py. --%><%@ page language="java" %>
<%@ page errorPage = "error.jsp" %>
<%@ taglib uri="/WEB-INF/struts-bean.tld" prefix="bean" %>
<%@ taglib uri="/WEB-INF/struts-html.tld" prefix="html" %>
<%@ taglib uri="/WEB-INF/struts-logic.tld" prefix="logic" %>
<%@ page import="java.util.ArrayList" %>
<%@ page import="java.util.ResourceBundle" %>
<%@ page import="org.calacademy.antweb.Map" %>
<%@ page import="org.calacademy.antweb.util.*" %>

<%@ page import="org.calacademy.antweb.Utility" %>
<%@ page import="org.calacademy.antweb.Formatter" %>
<%@ page import="java.util.HashMap" %>
<%@ page import="org.calacademy.antweb.*" %>
<%@ page import="org.calacademy.antweb.geolocale.	*" %>

<!-- dynamicMap-body.jsp -->

<%
// title, map, chosenList

   // bigMap.do (BigMapAction) gives the map, its title, its taxon and its specimen with the request (2026-12-21):
   // the page shows this request's map, not what another page left in the session (a specimen's map was headed
   // with another taxon, a collection's with another country). So does the search's map output (SearchAction);
   // the map of chosen results (mapResults.do) still comes with the session.
   boolean mapOfThisRequest = request.getAttribute("map") instanceof Map;
   Map map = mapOfThisRequest ? (Map) request.getAttribute("map") : (Map) session.getAttribute("map");
   //A.log("dynamicMap-body.jsp map:" + map + " isMapLocalities:" + map.isMapLocalities());

   Taxon taxon = null;
   if (request.getAttribute("mapTaxon") instanceof Taxon) {
     taxon = (Taxon) request.getAttribute("mapTaxon");
   } else if (mapOfThisRequest) {
     taxon = new Taxon();   // a map of a specimen, a place, a collection or a locality: no taxon of its own
   } else {
     taxon = (Taxon) session.getAttribute("taxon");
   }
   if (taxon == null) {
     AntwebUtil.log("dyanamicMap-body.jsp taxon not found");
     return;
   }
   //A.log("dynamicMap-body.jsp taxon:" + taxon.getClass());
   Specimen specimen = null;
   if (request.getAttribute("mapSpecimen") instanceof Specimen) {
     specimen = (Specimen) request.getAttribute("mapSpecimen");
   } else {
     specimen = (Specimen) session.getAttribute("specimen");
   }

   if (org.calacademy.antweb.util.HttpUtil.isStaticCallCheck(request, out)) return;
   
   
   String the_page = HttpUtil.getTarget(request);
   String dagger = "";
   if (taxon.getIsFossil()) dagger = "&dagger;";
%>
<%@include file="/maps/googleMapPreInclude.jsp" %>
<%
    String object = "dynamic";
    String objectName = null;
    String mapType = "dynPage";

    Overview overview = OverviewMgr.getOverview(request);
    //if (overview == null) overview = ProjectMgr.getProject(Project.ALLANTWEBANTS);
    
    String rank = taxon.getRank();
    String taxonPrettyName = null;
    if (rank != null) {
      taxonPrettyName = taxon.getPrettyName();

      if (taxonPrettyName == null || "".equals(taxonPrettyName)) AntwebUtil.log("dynamicMap-body.jsp taxonPrettyName:" + taxonPrettyName + " requestInfo:" + HttpUtil.getRequestInfo(request));
    }
    
    boolean isSearch = false;
 
	String title = mapOfThisRequest ? (String) request.getAttribute("mapTitle") : (String) session.getAttribute("title");

    String cacheNote = "";
    boolean justCached = false;
    if (map.getCached() != null) justCached = (AntwebUtil.secsSince(map.getCached()) < 60);

    //A.log("justCached:" + justCached + " date:" + map.getCached());
    // Only for a map that was kept from an earlier request (none is since MapMgr was switched off; until 2026-12-21
    // every map that was never kept said "This map was cached."), and for administrators only (2026-12-21: visitors
    // were shown the note and told to log in as a curator).
    if (map.getCached() != null && !justCached && LoginMgr.isAdmin(request)) {
      String linkStr = " <font color=green>" + map.getCached() + "</font>.";
      cacheNote = "<b>*</b>This map was cached" + linkStr;
      cacheNote += " <a href='" + Html.escAttr(HttpUtil.getTarget(request) + "&refresh=true") + "'>Refresh map</a>.";
    }

    boolean isLocality = false;
    boolean isSpecimen = false;
    boolean isTaxon = request.getParameter("taxonName") != null;
    // A map of a specimen, a collection or a locality is headed with that alone, also when an old link carries a
    // place (2026-12-21: Enlarge Map of a specimen added the place of the session, and the page was headed
    // "Country: ...").
    boolean namesOwnObject = !isTaxon && (request.getParameter("specimen") != null
        || request.getParameter("collection") != null || request.getParameter("locality") != null);
    String link_params = "";

    boolean isGeolocale = false;
    String adm1Name = request.getParameter("adm1Name");
    String countryName = request.getParameter("countryName");
    if (!isTaxon && !namesOwnObject && (adm1Name != null || countryName != null)) isGeolocale = true;
    
    boolean isMuseum = false;
    if (request.getParameter("museumCode") != null) isMuseum = true;

    A.log("dynamicMap-body.jsp mapType:" + mapType + " title:" + title); // if not null + " overview:" + overview.getTitle());

    //if ((rank == null) || (taxonPrettyName == null)) {
    String searchParam = (String) request.getParameter("searchMethod");
    if (searchParam != null) {
        isSearch = true;
        if (title == null) title = map.getTitle(); //"Map of Selected Results"; 
        mapType += "Search";     
    } else if (!namesOwnObject && (adm1Name != null || countryName != null)) {
      if (countryName != null) {
        mapType += "Country";
        title = "Country: " + Html.esc(request.getParameter("countryName")); 
      }
      if (adm1Name != null) {
        mapType += "Adm1";
        title = "Adm1: " + Html.esc(request.getParameter("adm1Name"));
        if (overview != null) title = "Adm1: " + org.calacademy.antweb.util.Html.esc(overview.getTitle()); 
      } 
    } else if (request.getParameter("locality") != null) {
        isLocality = true;
        title = "Locality: " + Html.esc(request.getParameter("locality")); // sloppy. Not pretty title. The overview is Project:Allantwebants.
        mapType += "Locality";
    } else if (request.getParameter("collection") != null) {
        isLocality = true;
        title = "Collection: " + Html.esc(request.getParameter("collection")); 
        mapType += "Collection";
    } else if (request.getParameter("taxonName") != null) {
        String taxonName = request.getParameter("taxonName");
        //title = "Map of Taxon: " + taxonName; 
        mapType += "Taxon";
    } else if (request.getParameter("specimen") != null) {
        isSpecimen = true;
        String specimenCode = request.getParameter("specimen"); 
        taxon = specimen;
        title = "Map of Specimen: " + Html.esc(specimenCode); 
        if (specimen == null) A.log("dynamicMap-body.jsp null specimen:" + specimenCode);
        mapType += "Specimen";
    } else if (isMuseum) {
      // No need.
    } else {
        AntwebUtil.log("dynamicMap-body.jsp unrecognized queryString:" + HttpUtil.getQueryString(request));    
    }
   
    A.log("dynamicMap-body.jsp mapType:" + mapType + " title:" + title + " isLocality:" + isLocality + " fromSearch:" + isSearch); //  + " isGoogleMapFunction:" + map.getIsGoogleMapFunction());

    if (isLocality) {
%>
<input id="for_print" type="text" value="AntWeb. Available from: <%= Html.escAttr(HttpUtil.getFullJspTarget(request))%>">
<input id="for_web" type="text" value="URL: <%= Html.escAttr(HttpUtil.getFullJspTarget(request))%>">
<div id="page_contents">
	<h1><%= title %></h1>
	<span class="right"><b><a href="#" onclick="history.back(); return false;">Back</a></b></span>
	<div class="clear"></div>
	<div class="page_divider"></div>
</div>
<div id="page_data">
	<div id="map">
		<%@include file="/maps/googleMapInclude.jsp" %>
		<div class="clear"></div>
	</div>
</div>
<%
    } else if (isSearch) {
      //if (AntwebProps.isDevOrStageMode()) AntwebUtil.log("dynamicMap-body.jsp from search");
%>
	<div id="page_contents">
	<%-- The top part every result view shares (search/resultTop.jsp, 22 Dec 2026): heading, Searched line with
	     Feedback, the notice of ticked names, the tools (the map had only a Back link until 2026-12-21). Then the
	     count line, in the same place and size as on the other views: the map's own line ("27 species: 4,565
	     specimens · 375 unique map points · 28 specimens without coordinates", MapCounts, search.ResultCounts.map)
	     and the links to the same specimens (MapLinks); it stood as a heading over the map (maps/googleMapInclude.jsp, which leaves it
	     out when it is shown here). A yellow bar only for a real warning (Map.getNote). No divider line. --%>
<%
      String rtHeading = title;
      boolean rtTools = true;
%>
<%@ include file="/search/resultTop.jsp" %>
<%    if (map != null && map.getSubtitle() != null) {
        request.setAttribute("mapSummaryShown", Boolean.TRUE); %>
	<div class="result_count_row"><p id="map_summary" class="result_count"><%
        // "tick up to 10 on the species list": the two words lead to that list of the same search (24 Dec 2026)
        String msQuery = HttpUtil.getQueryStringNoQuestionMark(request);
        String msList = msQuery != null && msQuery.contains("searchMethod=") ? AntwebProps.getDomainApp() + "/advancedSearch.do?"
            + org.calacademy.antweb.search.SearchLinks.baseQuery(msQuery) + "&resultRank=species&output=list" : null;
%><%= org.calacademy.antweb.search.ResultCounts.linkSpeciesList(MapCounts.html(Map.subtitleHtml(map.getSubtitle()), MapLinks.withoutHref(MapLinks.query(request, taxon, overview))), msList) %></p><%@ include file="/search/namesSwitch.jsp" %></div>
	<%= MapLinks.html(MapLinks.query(request, taxon, overview)) %>
<%    }
      if (map != null && map.getNote() != null) { %>
	<p id="map_note" class="search_list_not_found" style="clear:both; margin:8px 0; padding:6px 10px; border-left:4px solid #c8a200; background:#fff8dc;"><%= Html.esc(map.getNote()) %></p>
<%    } %>
		<div class="clear"></div>
	</div>
	<div id="page_data">
		<div id="map">
			<%@include file="/maps/googleMapInclude.jsp" %>
			<div class="clear"></div>
		</div>
	</div>
<%
    } else if (isSpecimen) {
      if (AntwebProps.isDevOrStageMode()) AntwebUtil.log("dynamicMap-body.jsp from specimen");
%>

<input id="for_print" type="text" value="AntWeb. Available from: <%= Html.escAttr(HttpUtil.getFullJspTarget(request))%>">
<input id="for_web" type="text" value="URL: <%= Html.escAttr(HttpUtil.getFullJspTarget(request))%>">
<div id="page_contents">
<%@ include file="/common/taxonTitle.jsp" %>

<%-- The same tabs as the Overview and Images views, Map current (SpecimenShow.tabs). Until 2026-12-21 this page
     left its own tab out: the specimen loaded here has no map of its own, so hasMap() was false. --%>
        <%= SpecimenShow.tabs(AntwebProps.getDomainApp(), specimen.getName(), "map", true) %>
        <%@ include file="/common/pageFeedback.jsp" %>
        <div class="clear"></div>
        <%= SpecimenShow.typeBadgeFor(AntwebProps.getDomainApp(), specimen.getIsType(), specimen.getTypeStatus(), specimen.getTypeNameAntcatId()) %>
        <%= specimen.getIsType() ? org.calacademy.antweb.upload.StatusAct.typeLineHtml(specimen.getStatusActHtml()) : "" %>
<%
    String specimenPrettyName = specimen.getPrettyName();
    if (specimenPrettyName == null || "".equals(specimenPrettyName)) AntwebUtil.log("dynamicMap-body.jsp specimenPrettyName:" + specimenPrettyName + " requestInfo:" + HttpUtil.getRequestInfo(request));
%>
    <%-- Debug comment with the specimen's raw fields removed (2026-12-21): uploaded text must not reach the page unescaped. --%>
<%@ include file="/common/taxonomicHierarchy.jsp" %>
	
	
	<div id="page_data">
		<div id="map">
			<% if (map == null || map.getGoogleMapFunction() == null || map.getGoogleMapFunction().isEmpty()) { // the page was empty (review of #557); wording of D-753
			     if (!org.calacademy.antweb.MapCounts.located(specimen.getDecimalLongitude(), specimen.getDecimalLatitude())) { // the maps' own rule (D-NUM-11) %><p id="no_map_point">No geographic coordinates recorded in AntWeb.</p><% } else { %><p id="no_map_point">This specimen has coordinates but is not shown on a map.</p><% } } %>
			<%@include file="/maps/googleMapInclude.jsp" %>
			<div class="clear"></div>
		</div>
	</div>
</div><%-- page_contents of the specimen branch (was left open) --%>
<%
    } else {  
      //A.log("Must be a taxon or Geolocale, or museum?");
%>

<input id="for_print" type="text" value="AntWeb. Available from: <%= Html.escAttr(HttpUtil.getFullJspTarget(request))%>">
<input id="for_web" type="text" value="URL: <%= Html.escAttr(HttpUtil.getFullJspTarget(request))%>">

<div id="page_contents">
    <% if (isGeolocale) { %>
        <br><h2><%= title %></h2>
    <% } else if (isMuseum) { %>
        <br><h2><%= title %></h2>    
    <% } else { // Taxon! %> 
        <%@ include file="/common/taxonTitle.jsp" %>
        <%
          taxon.generateBrowserParams(overview);
          //if (AntwebProps.isDevMode()) AntwebUtil.log("dynamicMap.jsp taxon:" + taxon + " browserParams:" + taxon.getBrowserParams());
          if (taxon.toString() != null || "null".equals(taxon)) {
            //A.log("dynamicMap-body.jsp taxon:" + taxon + " overview:" + overview);      
        %>
        <%  String taxonTab = "map";
            String taxonTabParams = taxon.getBrowserParams(); %>
        <%@ include file="/common/taxonTabs.jsp" %>
        <%@ include file="/common/pageFeedback.jsp" %>
        <%@ include file="/common/viewInAntCat.jsp" %>
        <div class="clear"></div>

        <%@ include file="/common/taxonomicHierarchy.jsp" %>

       <% } %>
    <% } %>	
	 
    <div id="totals_and_tools_container">
        <div id="totals_and_tools">
            <!-- %@ include file="/common/pageToolsMap.jsp" % -->
          <% if (true) { 
               boolean isGeolocaleFocus = "true".equals(request.getParameter("geolocaleFocus"));
               String url = HttpUtil.getTarget(request);
               if (isTaxon && !isGeolocaleFocus && (adm1Name != null || countryName != null)) {
                 url += "&geolocaleFocus=true";

                 String prettyStr = "";
                 if (taxon.getPrettyName() != null) {
                   prettyStr += " the " + taxon.getPrettyName() + " in";
            %>
            <br>To see a map of <%= prettyStr %> <%= title %>, click: <a href='<%= Html.escAttr(url) %>'>here</a>
          <%
                 } else {
                   AntwebUtil.log("dynamicMap-body.jsp taxonPrettyName is null for request:" + HttpUtil.getTarget(request));
                 }
               }
             } %>
           <%= cacheNote %>  
        </div>
    </div>

</div>

<div id="page_data">
<%  // The family is not drawn on one map (2026-12-21: the page was a cache note and a map of no height): say so and
    // offer each living subfamily's map in the same place.
    if (isTaxon && Boolean.TRUE.equals(request.getAttribute(org.calacademy.antweb.TaxonPages.MAP_TOO_LARGE))) {
      String tooLargeParams = overview == null ? "" : "&" + overview.getParams();
%>
    <div id="map_too_large" style="margin:12px 0; padding:10px 14px; border-left:4px solid #c8a200; background:#fff8dc;">
        <p><b><%= Html.esc(taxon.getPrettyName()) %> has too many records to draw on one map.</b> Choose a subfamily to see its map:</p>
        <p>
<%    int tooLargeCount = 0;
      for (Taxon mapSubfamily : TaxonMgr.getSubfamilies()) {
        if (mapSubfamily == null || !mapSubfamily.isValid() || mapSubfamily.getIsFossil()) continue;
        ++tooLargeCount;
%><%= tooLargeCount > 1 ? ", " : "" %><a href="<%= Html.escAttr(AntwebProps.getDomainApp() + "/bigMap.do?taxonName=" + Html.url(mapSubfamily.getTaxonName()) + tooLargeParams) %>"><%= Html.esc(mapSubfamily.getPrettyName()) %></a><%
      } %>
        </p>
    </div>
<%  } else if (isTaxon && !map.hasPoints()) { %>
    <p id="map_none">No specimen of <%= Html.esc(taxon.getPrettyName()) %><%= overview == null || Project.ALLANTWEBANTS.equals(overview.getName()) ? "" : " in " + Html.esc(overview.getTitle()) %> has coordinates, so there is no map.</p>
<%  } else { %>
    <div id="map">
        <%@include file="/maps/googleMapInclude.jsp" %>
        <div class="clear"></div>
    </div>
<%  } %>

    <div class="clear"></div>

<br><br>
<a id="amiss-report" class="amiss-report" href="mailto:antweb@antweb.org?subject=Regarding AntWeb page <%= Html.escAttr(the_page) %>">See something amiss? Let us know.</a>
</div>
<%
    }
%>
