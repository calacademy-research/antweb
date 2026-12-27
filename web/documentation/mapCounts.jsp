<%-- "How are these counted?" (mapCounts.do): what the numbers over a map mean (MapCounts, D-719; definitions D-NUM-9,
     D-NUM-11 to D-NUM-13). Linked under the numbers over every large map (MapLinks) and on the Localities and Collections
     lists of a search. Tests: tests/unit/test_map_counts.py, tests/e2e/test_map_counts.py. --%>
<%@ page errorPage = "/error.jsp" %>
<%@ taglib uri="/WEB-INF/struts-tiles.tld" prefix="tiles" %>
<%@include file="/common/antweb-defs.jsp" %>
<tiles:insert beanName="antweb.default" beanScope="request" flush="true">
	<tiles:put name="title" value="How the numbers over a map are counted - AntWeb" />
	<tiles:put name="body-content" value="/documentation/mapCounts-body.jsp" />
</tiles:insert>
