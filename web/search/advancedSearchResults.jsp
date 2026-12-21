<%-- Advanced search results by specimen (advancedSearch.do, advancedSearchResults.do; mode=compare or map from
     prepareCompareResults.do and prepareMapResults.do), public: tiles wrapper of
     search/advancedSearchResults-body.jsp, title "Specimen list: <search> - AntWeb" ("Advanced Specimen Search - AntWeb" when it is not an advanced search); a direct request of this JSP
     is refused (isStaticCallCheck). Docs: docs/flows/search.md. Tests: tests/e2e/test_search_pages.py,
     test_download_guards.py. --%>
<%@ page errorPage = "/error.jsp" %>
<%@ taglib uri="/WEB-INF/struts-bean.tld" prefix="bean" %>
<%@ taglib uri="/WEB-INF/struts-html.tld" prefix="html" %>
<%@ taglib uri="/WEB-INF/struts-logic.tld" prefix="logic" %>
<%@ taglib uri="/WEB-INF/struts-tiles.tld" prefix="tiles" %>

<bean:define id="showNav" value="search" toScope="request"/>
<% session.removeAttribute("taxon"); 

   if (org.calacademy.antweb.util.HttpUtil.isStaticCallCheck(request, out)) return;
%>

<%@include file="/common/antweb-defs.jsp" %>

<%  // The browser tab names the view and the search (2026-12-21): "Specimen list: Country is Comoros - AntWeb"
    // (SearchLinks.viewTitle; the line is the one the page shows, request attribute searchSummaryLine). Without that
    // line the page is not a result view of an advanced search and keeps its title.
    String resultsTitle = org.calacademy.antweb.search.SearchLinks.viewTitle(
        org.calacademy.antweb.search.SearchLinks.viewName(org.calacademy.antweb.search.SearchLinks.current(request.getParameter("output"), request.getParameter("resultRank")), request.getParameter("resultRank")),
        (String) request.getAttribute("searchSummaryLine"), "Advanced Specimen Search - AntWeb");
%>
<tiles:insert beanName="antweb.default" beanScope="request" flush="true">
	<tiles:put name="title" value="<%= resultsTitle %>" />
	<tiles:put name="body-content" value="/search/advancedSearchResults-body.jsp" />	
</tiles:insert>
