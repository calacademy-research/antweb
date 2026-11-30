<%-- Red-flagged specimens page (redFlags.do, RedFlagsAction): the specimens AntWeb red-flagged at upload and why
     (curators see their own group, admins every group); list, filter, download. Tiles wrapper of
     curate/redFlags-body.jsp. Tests: tests/e2e/test_red_flags.py. --%>
<%@ page errorPage = "/error.jsp" %>

<%@ taglib uri="/WEB-INF/struts-bean.tld" prefix="bean" %>
<%@ taglib uri="/WEB-INF/struts-tiles.tld" prefix="tiles" %>

<bean:define id="project" value="" toScope="session"/>

<%@include file="/curate/curatorCheck.jsp" %>

<%@include file="/common/antweb_admin-defs.jsp" %>

<tiles:insert beanName="antweb.default" beanScope="request" flush="true">
        <tiles:put name="title" value="Red-flagged specimens" />
        <tiles:put name="body-content" value="/curate/redFlags-body.jsp" />
</tiles:insert>
