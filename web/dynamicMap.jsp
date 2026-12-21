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
    String taxonRank = null;
    String prettyName = null;
    // bigMap.do (BigMapAction) gives the map, its title and its taxon with the request (2026-12-21): the title of
    // the page names this request's map, not the taxon another page left in the session. So does the search's
    // map output (SearchAction); the map of chosen results (mapResults.do) still comes with the session.
    boolean mapOfThisRequest = request.getAttribute("map") != null;
    Taxon titleTaxon = taxon;
    if (mapOfThisRequest) {
        titleTaxon = null;
        if (request.getAttribute("mapTaxon") instanceof Taxon) titleTaxon = (Taxon) request.getAttribute("mapTaxon");
        else if (request.getAttribute("mapSpecimen") instanceof Taxon) titleTaxon = (Taxon) request.getAttribute("mapSpecimen");
    }
    if (titleTaxon != null) {
        taxonRank = titleTaxon.getRank();
        if (taxonRank == null) {
            A.log("dynamicMap.jsp taxon.getRank() is null. Taxon name: " + titleTaxon.getTaxonName() +
                    " requestInfo:" + HttpUtil.getRequestInfo(request));
        }
        prettyName = mapOfThisRequest ? (String) request.getAttribute("mapTitle") : (String) session.getAttribute("title");  //taxon.getPrettyName();

        if (prettyName == null) {
            // This does show up occasionally. No bad effects it seems. For instance:
            //   https://www.antweb.org/bigMap.do?project=allantwebants&taxonName=myrmicinaeChelaner%20pubescens
            //AntwebUtil.log("warn", "dynamicMap.jsp taxon.getPrettyName() is null. Taxon name: " + taxon.getTaxonName() +
            //        " requestInfo:" + HttpUtil.getRequestInfo(request));
        }
    }
    if ((taxonRank == null) || (prettyName == null)) {
        taxonRank = "Selected Results";
        prettyName = "";
    }
    String titleString = "Map of " + taxonRank + " " + prettyName + " from AntWeb";
    // A specimen's map (bigMap.do?specimen=): "<Taxon> <CODE>: Map - AntWeb", as its Overview and Images views. The
    // specimen is the one BigMapAction loaded for this request.
    Object mapSpecimenObj = request.getAttribute("mapSpecimen");
    if (mapSpecimenObj instanceof Specimen) {
        Specimen mapSpecimen = (Specimen) mapSpecimenObj;
        titleString = SpecimenShow.title(mapSpecimen.getTaxonName(), mapSpecimen.getCode(), "map");
    }

    String metaString = "<meta name='keywords' content='" + Html.escAttr(prettyName) + ", AntWeb, ants,ant,formicidae '/>";
    metaString += "<meta name='description' content='Map of " + Html.escAttr(taxonRank) + " " + Html.escAttr(prettyName) + " from AntWeb.'/>";
%>
<tiles:insert beanName="antweb.default" beanScope="request" flush="true">
    <tiles:put name="title" value="<%= titleString %>"/>
    <tiles:put name="meta" value="<%= metaString %>"/>
    <tiles:put name="body-content" value="/dynamicMap-body.jsp"/>
</tiles:insert>

