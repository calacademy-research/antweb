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
    // The title says what the map is of (2026-12-21): "Map of Camponotus - AntWeb", "Map of specimen CASENT0103190 -
    // AntWeb", "Map of Madagascar - AntWeb". Every taxon, specimen and search map was titled "Map of Selected Results
    // from AntWeb" (the session attribute title is null for a taxon map). "selected results" only where rows were
    // ticked (MapResultsAction sets mapOfSelection); "Map - AntWeb" when the page has no name.
    String mapOf = null;
    String mapTaxonName = request.getParameter("taxonName");
    String mapSpecimen = request.getParameter("specimen");
    String mapAdm1 = request.getParameter("adm1Name");
    String mapCountry = request.getParameter("countryName");
    if (!Utility.isBlank(mapTaxonName)) {
        if (taxon != null && taxon.getRank() != null) mapOf = taxon.getPrettyName();
    } else if (!Utility.isBlank(mapSpecimen)) {
        mapOf = "specimen " + mapSpecimen.trim().toUpperCase();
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

    String metaString = "<meta name='keywords' content='" + Html.escAttr(prettyName) + ", AntWeb, ants,ant,formicidae '/>";
    metaString += "<meta name='description' content='" + Html.escAttr(Utility.isBlank(mapOf) ? "Map" : "Map of " + mapOf) + " on AntWeb.'/>";
%>
<tiles:insert beanName="antweb.default" beanScope="request" flush="true">
    <tiles:put name="title" value="<%= titleString %>"/>
    <tiles:put name="meta" value="<%= metaString %>"/>
    <tiles:put name="body-content" value="/dynamicMap-body.jsp"/>
</tiles:insert>

