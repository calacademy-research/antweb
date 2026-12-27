<%-- Field guide page (fieldGuide.do, FieldGuideAction; fieldGuideResults.do, FieldGuideResultsAction; the first for every
     visitor with the limit of util.VisitorLimits, the second for logged-in users): tiles wrapper of search/fieldGuide-body.jsp, title "Field Guide for Species of Genus ... - AntWeb" (its heading), or "Field guide: <search> - AntWeb" for the field guide of a search.
     Docs: docs/flows/places.md. Tests: tests/e2e/test_field_guide_compare.py. --%>
<%@ page errorPage = "/error.jsp" %>
<%@ taglib uri="/WEB-INF/struts-bean.tld" prefix="bean" %>
<%@ taglib uri="/WEB-INF/struts-html.tld" prefix="html" %>
<%@ taglib uri="/WEB-INF/struts-logic.tld" prefix="logic" %>
<%@ taglib uri="/WEB-INF/struts-tiles.tld" prefix="tiles" %>


<%@ page import="org.calacademy.antweb.util.*" %>

<bean:define id="showNav" value="search" toScope="request"/>
<% session.removeAttribute("taxon"); %>

<%@include file="/common/antweb-defs.jsp" %>

<%  // The field guide of a search names the search in the browser tab (2026-12-21): "Field guide: Country is Comoros -
    // AntWeb" (SearchLinks.viewTitle, the line the page shows). The field guide of a taxon or of a place has its own
    // heading (27 Dec 2026: it did not name its taxon); of rows posted from a list the title they came with.
    org.calacademy.antweb.search.FieldGuide fgOfTitle = request.getAttribute("fieldGuide") instanceof org.calacademy.antweb.search.FieldGuide ? (org.calacademy.antweb.search.FieldGuide) request.getAttribute("fieldGuide") : null;
    boolean fgOwnTitle = fgOfTitle != null;
    String resultsTitle = org.calacademy.antweb.search.SearchLinks.viewTitle("Field guide",
        request.getAttribute("fieldGuideOfSearch") != null ? (String) request.getAttribute("searchSummaryLine") : null, fgOwnTitle ? org.calacademy.antweb.TaxonPages.fieldGuideTitle(fgOfTitle.getTitle()) : "Field Guide - AntWeb");
%>
<tiles:insert beanName="antweb.default" beanScope="request" flush="true">
	<tiles:put name="title" value="<%= resultsTitle %>" />
	<tiles:put name="body-content" value="/search/fieldGuide-body.jsp" />	
</tiles:insert>
