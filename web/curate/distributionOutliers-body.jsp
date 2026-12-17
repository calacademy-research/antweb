<%@ page errorPage = "/error.jsp" %>
<%@ page import="org.calacademy.antweb.util.*" %>
<%-- Distribution outliers, the counts: built by org.calacademy.antweb.curate.OutlierCountsAction (every value
     escaped there). --%>
<%
    if (org.calacademy.antweb.util.HttpUtil.isStaticCallCheck(request, out)) return;
    String domainApp = AntwebProps.getDomainApp();
    String html = (String) request.getAttribute("html");
%>
<%-- Tool-page look (common/tools.css, docs/guides/page-style.md). The explanation at the top is the
     report-help box (OutlierCountsAction.HELP). --%>
<%@include file="/common/toolsHead.jsp" %>
<div class="aw-tools" id="distribution-outliers-page">
<p class="aw-crumbs"><a href="<%= domainApp %>">Home</a> | <a href="<%= domainApp %>/curate.do">Curator Tools</a></p>
<h1>Distribution outliers: the counts</h1>
<%= html == null ? "" : html %>
</div>
