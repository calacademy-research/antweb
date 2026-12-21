<%-- Compare images (advancedSearch.do with output=compareImages, public, 2026-12-10): the images of a few species
     side by side. Tiles wrapper of search/compareImages-body.jsp, title "Compare images - AntWeb"; a direct request
     of this JSP is refused (isStaticCallCheck). Docs: docs/flows/search.md. Tests: tests/e2e/test_compare_images.py,
     test_browser.py (test_compare_images_switches). --%>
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

<tiles:insert beanName="antweb.default" beanScope="request" flush="true">
	<tiles:put name="title" value="Compare images side by side - AntWeb" />
	<tiles:put name="body-content" value="/search/compareImages-body.jsp" />
</tiles:insert>
