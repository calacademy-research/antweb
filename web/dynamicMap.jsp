<%@ page errorPage="error.jsp" %>
<%@ taglib uri="/WEB-INF/struts-bean.tld" prefix="bean" %>
<%@ taglib uri="/WEB-INF/struts-html.tld" prefix="html" %>
<%@ taglib uri="/WEB-INF/struts-logic.tld" prefix="logic" %>
<%@ taglib uri="/WEB-INF/struts-tiles.tld" prefix="tiles" %>

<%@ page import="org.calacademy.antweb.*" %>
<%@ page import="org.calacademy.antweb.util.*" %>

<jsp:useBean id="taxon" scope="session" class="org.calacademy.antweb.Taxon"/>
<%-- No jsp:setProperty property="*" here (2026-10-29): the action fills the bean; request values must not overwrite it. --%>

<bean:define id="showNav" value="search" toScope="request"/>

<%@include file="/common/antweb-defs.jsp" %>
<%
    // The title says what the map is of (2026-12-21): "Map of Camponotus - AntWeb", "Map of Madagascar - AntWeb".
    // Every taxon, specimen and search map was titled "Map of Selected Results from AntWeb". "selected results" only
    // where rows were ticked (MapResultsAction sets mapOfSelection); "Map - AntWeb" when the page has no name.
    // bigMap.do (BigMapAction) gives the map and its taxon with the request: the title names this request's taxon
    // (mapTaxon), not the one another page left in the session; so does the search's map output (SearchAction). The
    // map of chosen results (mapResults.do) still comes with the session.
    boolean mapOfThisRequest = request.getAttribute("map") instanceof org.calacademy.antweb.Map;
    Taxon titleTaxon = taxon;
    if (mapOfThisRequest) {
        titleTaxon = request.getAttribute("mapTaxon") instanceof Taxon ? (Taxon) request.getAttribute("mapTaxon") : null;
    }
    String mapOf = null;
    String mapTaxonName = request.getParameter("taxonName");
    String mapSpecimenCode = request.getParameter("specimen");
    String mapAdm1 = request.getParameter("adm1Name");
    String mapCountry = request.getParameter("countryName");
    if (!Utility.isBlank(mapTaxonName)) {
        if (titleTaxon != null && titleTaxon.getRank() != null) mapOf = titleTaxon.getPrettyName();
    } else if (!Utility.isBlank(mapSpecimenCode)) {
        mapOf = "specimen " + mapSpecimenCode.trim().toUpperCase();
    } else if (!Utility.isBlank(mapAdm1)) {
        mapOf = mapAdm1.trim() + (Utility.isBlank(mapCountry) ? "" : ", " + mapCountry.trim());
    } else if (!Utility.isBlank(mapCountry)) {
        mapOf = mapCountry.trim();
    } else if (!Utility.isBlank(request.getParameter("locality"))) {
        mapOf = "locality " + request.getParameter("locality").trim();
    } else if (!Utility.isBlank(request.getParameter("collection"))) {
        mapOf = "collection " + request.getParameter("collection").trim();
    } else if (!Utility.isBlank(request.getParameter("museumCode"))) {
        mapOf = "museum " + request.getParameter("museumCode").trim();
    } else if (Boolean.TRUE.equals(request.getAttribute("mapOfSelection"))) {
        mapOf = "selected results";
    } else if (request.getParameter("searchMethod") != null) {
        mapOf = "search results";
    }
    String prettyName = Utility.isBlank(mapOf) ? "" : mapOf;
    String titleString = Utility.isBlank(mapOf) ? "Map - AntWeb" : "Map of " + mapOf + " - AntWeb";
    // A specimen's map (bigMap.do?specimen=): "<Taxon> <CODE>: Map - AntWeb", as its Overview and Images views. The
    // specimen is the one BigMapAction loaded for this request.
    Object mapSpecimenObj = request.getAttribute("mapSpecimen");
    if (Utility.isBlank(mapTaxonName) && mapSpecimenObj instanceof Specimen) {
        Specimen mapSpecimen = (Specimen) mapSpecimenObj;
        titleString = SpecimenShow.title(mapSpecimen.getTaxonName(), mapSpecimen.getCode(), "map");
    }

    // The map of a search names the search, as its other views do: "Map: Genus is Mystrium - AntWeb" (SearchLinks.viewTitle).
    if (request.getParameter("searchMethod") != null) {
        titleString = org.calacademy.antweb.search.SearchLinks.viewTitle("Map", (String) request.getAttribute("searchSummaryLine"), titleString);
    }

    String metaString = "<meta name='keywords' content='" + Html.escAttr(prettyName) + ", AntWeb, ants,ant,formicidae '/>";
    metaString += "<meta name='description' content='" + Html.escAttr(Utility.isBlank(mapOf) ? "Map" : "Map of " + mapOf) + " on AntWeb.'/>";
%>
<tiles:insert beanName="antweb.default" beanScope="request" flush="true">
    <%-- The title is not escaped here: the page layout (web/layouts/layout.jsp) escapes the tiles title; pinned by tests/unit/test_review_508_fixes.py (test_page_titles_are_escaped_once_by_the_layout). --%>
    <tiles:put name="title" value="<%= titleString %>"/>
    <tiles:put name="meta" value="<%= metaString %>"/>
    <tiles:put name="body-content" value="/dynamicMap-body.jsp"/>
</tiles:insert>

