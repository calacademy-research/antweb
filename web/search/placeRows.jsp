<%-- The recorded localities or the collections of a search (advancedSearch.do with output=localities or collections,
     SearchAction, search.PlaceRows): tiles wrapper of search/placeRows-body.jsp, title "Localities: <search> - AntWeb".
     Docs: docs/flows/search.md. Tests: tests/unit/test_map_counts.py, tests/e2e/test_map_counts.py. --%>
<%@ page errorPage = "/error.jsp" %>
<%@ taglib uri="/WEB-INF/struts-bean.tld" prefix="bean" %>
<%@ taglib uri="/WEB-INF/struts-html.tld" prefix="html" %>
<%@ taglib uri="/WEB-INF/struts-logic.tld" prefix="logic" %>
<%@ taglib uri="/WEB-INF/struts-tiles.tld" prefix="tiles" %>

<bean:define id="showNav" value="search" toScope="request"/>
<%@include file="/common/antweb-defs.jsp" %>
<%  String placeTitle = org.calacademy.antweb.search.SearchLinks.viewTitle(
        org.calacademy.antweb.search.SearchLinks.viewName(request.getParameter("output"), null), (String) request.getAttribute("searchSummaryLine"), "Search results - AntWeb");
%>
<tiles:insert beanName="antweb.default" beanScope="request" flush="true">
	<tiles:put name="title" value="<%= placeTitle %>" />
	<tiles:put name="body-content" value="/search/placeRows-body.jsp" />
</tiles:insert>
