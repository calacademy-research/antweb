<%-- Distribution outliers, the counts (distributionOutliers.do, OutlierCountsAction): how many specimens the outlier
     rules propose for review, by reason, subfamily and upload group. Administrators only. Tiles wrapper of
     curate/distributionOutliers-body.jsp. Tests: tests/e2e/test_distribution_outliers.py. --%>
<%@ page errorPage = "/error.jsp" %>

<%@ taglib uri="/WEB-INF/struts-bean.tld" prefix="bean" %>
<%@ taglib uri="/WEB-INF/struts-tiles.tld" prefix="tiles" %>

<bean:define id="project" value="" toScope="session"/>

<%@include file="/curate/curatorCheck.jsp" %>

<%@include file="/common/antweb_admin-defs.jsp" %>

<tiles:insert beanName="antweb.default" beanScope="request" flush="true">
        <tiles:put name="title" value="Distribution outliers: the counts" />
        <tiles:put name="body-content" value="/curate/distributionOutliers-body.jsp" />
</tiles:insert>
