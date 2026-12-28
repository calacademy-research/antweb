<%-- "How AntWeb counts" (howAntWebCounts.do; mapCounts.do, its first address, opens it too): the public methodology of the
     counts (D-732), with the numbers over a map (MapCounts, D-719; definitions D-TAX-1, D-NUM-9,
     D-NUM-11, D-NUM-12). Linked under the numbers over every large map (MapLinks) and on the Localities and Collections
     lists of a search. Tests: tests/unit/test_map_counts.py, tests/e2e/test_map_counts.py. --%>
<%@ page errorPage = "/error.jsp" %>
<%@ taglib uri="/WEB-INF/struts-tiles.tld" prefix="tiles" %>
<%@include file="/common/antweb-defs.jsp" %>
<tiles:insert beanName="antweb.default" beanScope="request" flush="true">
	<tiles:put name="title" value="How AntWeb counts" />
	<tiles:put name="body-content" value="/documentation/howAntWebCounts-body.jsp" />
</tiles:insert>
