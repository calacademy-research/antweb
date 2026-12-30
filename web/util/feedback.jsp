<%-- /feedback.do, GET (FeedbackAction): the answers given with the Feedback button of the tool pages, newest
     first (at most 500), with who sent each. Administrators see all; a curator the reports of something amiss of the own upload group (D-743). Tiles wrapper of util/feedback-body.jsp in the
     administrators' layout (until 2026-12-22 a bare page without the site's header). Started 2026-12-19.
     Tests: tests/unit/test_feedback_list.py, tests/e2e/test_tool_pages_style.py. --%>
<%@ page errorPage = "/error.jsp" %>

<%@ taglib uri="/WEB-INF/struts-bean.tld" prefix="bean" %>
<%@ taglib uri="/WEB-INF/struts-tiles.tld" prefix="tiles" %>

<bean:define id="project" value="" toScope="session"/>

<%-- A curator sees the reports of something amiss of the own upload group and nothing else: FeedbackAction decides
     what is listed (2026-12-29, D-743); a login without a group is turned away there. --%>
<%@include file="/curate/curatorCheck.jsp" %>

<%@include file="/common/antweb_admin-defs.jsp" %>

<tiles:insert beanName="antweb.default" beanScope="request" flush="true">
        <tiles:put name="title" value="Feedback - AntWeb" />
        <tiles:put name="body-content" value="/util/feedback-body.jsp" />
</tiles:insert>
