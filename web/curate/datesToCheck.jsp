<%-- Dates of 1905 to check (datesToCheck.do, DatesToCheckAction; D-742): dates a spreadsheet may have made from a year,
     with the mark "Checked, right" (curators their own group, admins pick one). Tiles wrapper of
     curate/datesToCheck-body.jsp. Tests: tests/e2e/test_dates_to_check.py. --%>
<%@ page errorPage = "/error.jsp" %>

<%@ taglib uri="/WEB-INF/struts-bean.tld" prefix="bean" %>
<%@ taglib uri="/WEB-INF/struts-tiles.tld" prefix="tiles" %>

<bean:define id="project" value="" toScope="session"/>

<%@include file="/curate/curatorCheck.jsp" %>

<%@include file="/common/antweb_admin-defs.jsp" %>

<tiles:insert beanName="antweb.default" beanScope="request" flush="true">
        <tiles:put name="title" value="Dates of 1905 to check" />
        <tiles:put name="body-content" value="/curate/datesToCheck-body.jsp" />
</tiles:insert>
