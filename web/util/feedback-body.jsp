<%@ page errorPage = "/error.jsp" %>
<%@ page import="org.calacademy.antweb.util.*" %>
<%-- Body of the Feedback page (feedback.do, FeedbackAction; wrapper util/feedback.jsp checks for an administrator):
     the answers given with the Feedback button, newest first. Data: request attributes feedback (Feedback.recent:
     each row has the answer and the names and email of the login that sent it, read in one query) or
     feedbackError. The From cell is built and escaped by Feedback.fromHtml (name linked to viewLogin.do?id=);
     every other value goes through Html.esc. Tool-page look (common/tools.css, docs/guides/page-style.md). --%>
<%
    if (org.calacademy.antweb.util.HttpUtil.isStaticCallCheck(request, out)) return;
    String domainApp = AntwebProps.getDomainApp();
    @SuppressWarnings("unchecked")
    java.util.List<java.util.Map<String, String>> rows = (java.util.List<java.util.Map<String, String>>) request.getAttribute("feedback");
    if (rows == null) rows = new java.util.ArrayList<>();
    int yes = 0; for (java.util.Map<String, String> r : rows) if ("yes".equals(r.get("verdict"))) ++yes;
    String err = (String) request.getAttribute("feedbackError");
%>
<%@include file="/common/toolsHead.jsp" %>
<style>
#feedback-page td { vertical-align: top; }
#feedback-page td.fb-comment { min-width: 240px; max-width: 560px; white-space: pre-wrap; overflow-wrap: anywhere; }
#feedback-page td.fb-from { overflow-wrap: anywhere; }
</style>
<div class="aw-tools" id="feedback-page">
<p class="aw-crumbs"><a href="<%= domainApp %>">Home</a> | <a href="<%= domainApp %>/curate.do">Curator Tools</a> | <a href="<%= domainApp %>/toolUse.do">Tool use</a></p>
<h1>Feedback</h1>
<p class="aw-lead">Answers given with the Feedback button on the search, tool, taxon and specimen pages, newest first. <%= String.format("%,d", rows.size()) %> shown; <%= String.format("%,d", yes) %> said useful. On Mondays the past week's answers are emailed to the administrator.</p>
<% if (err != null) { %><p style="color:#b00020"><%= Html.esc(err) %></p><% } %>
<div class="aw-card">
<% if (rows.isEmpty()) { %><p>No answers yet.</p><% } else { %>
<table id="feedback-table">
<tr><th>When (Pacific)</th><th>Useful</th><th>Comment</th><th>Page</th><th>From</th></tr>
<% for (java.util.Map<String, String> r : rows) { %>
<tr><td><%= Html.esc(r.get("created")) %></td><td><%= Html.esc(r.get("verdict")) %></td><td class="fb-comment"><%= Html.esc(r.get("comment")) %></td><td><%= Html.esc(r.get("page")) %></td><td class="fb-from"><%= Feedback.fromHtml(r, domainApp) %></td></tr>
<% } %>
</table>
<% } %>
</div>
</div>
