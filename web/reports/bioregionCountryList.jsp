<%-- Tiles page of bioregionCountryList.do (util.ReportAction, public): "Country and adm1 names - AntWeb", body
     reports/bioregionCountryList-body.jsp. Docs: docs/catalog/actions.csv. --%><%@ page errorPage = "error.jsp" %>
<%@ taglib uri="/WEB-INF/struts-bean.tld" prefix="bean" %>
<%@ taglib uri="/WEB-INF/struts-html.tld" prefix="html" %>
<%@ taglib uri="/WEB-INF/struts-logic.tld" prefix="logic" %>
<%@ taglib uri="/WEB-INF/struts-tiles.tld" prefix="tiles" %>

<bean:define id="showNav" value="search" toScope="request"/>

<%@include file="/common/antweb-defs.jsp" %>

<tiles:insert beanName="antweb.default" beanScope="request" flush="true">
	<tiles:put name="title" value="Country and adm1 names - AntWeb" />
	<tiles:put name="body-content" value="/reports/bioregionCountryList-body.jsp" />	
</tiles:insert>
