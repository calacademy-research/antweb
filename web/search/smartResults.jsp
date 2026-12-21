<%-- The page that lists what matches text typed in the search box (reviewers 2026-12-21), public: Enter in the box
     with no choice highlighted and no exact match comes here through description.do?taxonName= (BrowseAction,
     search.SmartSearch; global forward smartResults) instead of opening the first suggestion. Tiles wrapper of
     search/smartResults-body.jsp, title "Search: <typed> - AntWeb"; the header's box keeps the typed text (request
     attribute awSearchText). Tests: tests/unit/test_smart_box_enter.py, tests/e2e/test_smart_box.py, test_browser.py. --%>
<%@ page language="java" contentType="text/html; charset=UTF-8" %>
<%@ page errorPage = "/error.jsp" %>
<%@ taglib uri="/WEB-INF/struts-bean.tld" prefix="bean" %>
<%@ taglib uri="/WEB-INF/struts-tiles.tld" prefix="tiles" %>

<%  response.setHeader ("pragma", "no-cache");
	response.setHeader ("Cache-Control", "no-cache");
	response.setHeader ("Expires", "-1"); %>

<bean:define id="showNav" value="search" toScope="page"/>

<%@include file="/common/antweb-defs.jsp" %>
<%
    Object smartResultsTyped = request.getAttribute("awSearchText");
    String smartResultsTitle = "Search: " + (smartResultsTyped == null ? "" : smartResultsTyped.toString()) + " - AntWeb";
%>
<tiles:insert beanName="antweb.default" beanScope="request" flush="true">
	<tiles:put name="title" value="<%= smartResultsTitle %>" />
	<tiles:put name="body-content" value="/search/smartResults-body.jsp" />
</tiles:insert>
