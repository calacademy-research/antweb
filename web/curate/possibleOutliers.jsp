<%-- Possible distribution outliers page (possibleOutliers.do, OutlierReviewAction): records far outside their
     species' other records, for the curators of each upload group to check and answer (curators see their own group,
     admins every group); list, filters, download. Tiles wrapper of curate/possibleOutliers-body.jsp.
     Tests: tests/e2e/test_possible_outliers.py. --%>
<%@ page errorPage = "/error.jsp" %>

<%@ taglib uri="/WEB-INF/struts-bean.tld" prefix="bean" %>
<%@ taglib uri="/WEB-INF/struts-tiles.tld" prefix="tiles" %>

<bean:define id="project" value="" toScope="session"/>

<%@include file="/curate/curatorCheck.jsp" %>

<%@include file="/common/antweb_admin-defs.jsp" %>

<tiles:insert beanName="antweb.default" beanScope="request" flush="true">
        <tiles:put name="title" value="Possible distribution outliers" />
        <tiles:put name="body-content" value="/curate/possibleOutliers-body.jsp" />
</tiles:insert>
