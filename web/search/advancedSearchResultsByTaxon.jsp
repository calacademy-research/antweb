<%-- Advanced search results by subfamily, genus or species (advancedSearch.do with resultRank; mode=compare or map
     from the Prepare actions), public: tiles wrapper of search/advancedSearchResultsByTaxon-body.jsp, title
     "Species list: <search> - AntWeb" (or Genus list, Subfamily list). Docs: docs/flows/search.md. Tests:
     tests/e2e/test_search_pages.py::test_search_by_genus_rank_lists_genera. --%>
<%@ page errorPage = "/error.jsp" %>
<%@ taglib uri="/WEB-INF/struts-bean.tld" prefix="bean" %>
<%@ taglib uri="/WEB-INF/struts-html.tld" prefix="html" %>
<%@ taglib uri="/WEB-INF/struts-logic.tld" prefix="logic" %>
<%@ taglib uri="/WEB-INF/struts-tiles.tld" prefix="tiles" %>

<bean:define id="showNav" value="search" toScope="request"/>
<% session.removeAttribute("taxon"); %>

<%@include file="/common/antweb-defs.jsp" %>

<%  // The browser tab names the view and the search (2026-12-21): "Species list: Country is Comoros - AntWeb"
    // (SearchLinks.viewTitle; the line is the one the page shows, request attribute searchSummaryLine). Without that
    // line the page is not a result view of an advanced search and keeps its title.
    String resultsTitle = org.calacademy.antweb.search.SearchLinks.viewTitle(
        org.calacademy.antweb.search.SearchLinks.viewName(org.calacademy.antweb.search.SearchLinks.current(request.getParameter("output"), request.getParameter("resultRank")), request.getParameter("resultRank")),
        (String) request.getAttribute("searchSummaryLine"), "Search Results by Taxon - AntWeb");
%>
<tiles:insert beanName="antweb.default" beanScope="request" flush="true">
	<tiles:put name="title" value="<%= resultsTitle %>" />
	<tiles:put name="body-content" value="/search/advancedSearchResultsByTaxon-body.jsp" />	
</tiles:insert>
