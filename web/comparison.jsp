<%-- Tiles page of getComparison.do's success forward (BrowseAction getChildImages; a visitor without a login gets the first 200, util.VisitorLimits): the image
     overview of a taxon's children, "Overview of all species of <taxon> - AntWeb", body comparison-body.jsp. Puts the project
     parameter (or "") in the session attribute project. Docs: docs/flows/places.md (Compare tools). Tests:
     tests/e2e/test_field_guide_compare.py. --%><%@ page errorPage = "error.jsp" %>

<%@ taglib uri="/WEB-INF/struts-bean.tld" prefix="bean" %>
<%@ taglib uri="/WEB-INF/struts-logic.tld" prefix="logic" %>
<%@ taglib uri="/WEB-INF/struts-tiles.tld" prefix="tiles" %>

<logic:present parameter="project"> 
	<bean:parameter id="tempProject" name="project" />
	<bean:define id="project" name="tempProject" toScope="session" />
</logic:present>
<logic:notPresent parameter="project">
  <bean:define id="project" value="" toScope="session"/>
</logic:notPresent>

<%@include file="common/antweb-defs.jsp" %>

<%  // The title says what the link says: "Overview of all species of Mystrium - AntWeb" (2026-12-21; was "Comparison Tool").
    Object overviewTaxon = request.getAttribute("showTaxon");
    String overviewTitle = (overviewTaxon instanceof org.calacademy.antweb.Taxon
        ? org.calacademy.antweb.TaxonPages.overviewOfAllHeading(((org.calacademy.antweb.Taxon) overviewTaxon).getNextRank(), ((org.calacademy.antweb.Taxon) overviewTaxon).getPrettyName())
        : "Overview") + " - AntWeb";
%>
<tiles:insert beanName="antweb.default" beanScope="request" flush="true">
	<tiles:put name="title" value="<%= overviewTitle %>" />
	<tiles:put name="body-content" value="/comparison-body.jsp" />	
</tiles:insert>
