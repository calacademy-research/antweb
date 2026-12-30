<%@ page errorPage = "/error.jsp" %>
<%@ page import="org.calacademy.antweb.util.*" %>
<%-- Body of the Feedback page (feedback.do, FeedbackAction; wrapper util/feedback.jsp checks for an administrator):
     the answers given with the Feedback button, newest first, by tab: Open (New and In progress; the default),
     Done, No action, All. Data: request attributes feedback (Feedback.list: each row has the answer, the names and
     email of the login that sent it and its status, note, who and when, read in one query), feedbackTab,
     feedbackCounts (Feedback.counts), feedbackFlash (what the last change did) or feedbackError. This page asks the
     database nothing. Each row has one small form (POST op=status with the form token, Csrf.field) whose buttons
     set its status with the note beside them; the action comes back to the same tab at that row. No bulk change
     (Brian Fisher, 2026-12-23: each answer deserves a look). The From cell is built and escaped by
     Feedback.fromHtml (name linked to viewLogin.do?id=); every other value goes through Html.esc or Html.escAttr.
     Tool-page look (common/tools.css, docs/guides/page-style.md).
     Tests: tests/unit/test_feedback_list.py, test_feedback_management.py, tests/e2e/test_feedback_management.py. --%>
<%
    if (org.calacademy.antweb.util.HttpUtil.isStaticCallCheck(request, out)) return;
    String domainApp = AntwebProps.getDomainApp();
    @SuppressWarnings("unchecked")
    java.util.List<java.util.Map<String, String>> rows = (java.util.List<java.util.Map<String, String>>) request.getAttribute("feedback");
    if (rows == null) rows = new java.util.ArrayList<>();
    @SuppressWarnings("unchecked")
    java.util.Map<String, Integer> counts = (java.util.Map<String, Integer>) request.getAttribute("feedbackCounts");
    if (counts == null) counts = new java.util.HashMap<>();
    int yes = 0; for (java.util.Map<String, String> r : rows) if ("yes".equals(r.get("verdict"))) ++yes;
    String tab = Feedback.tabOf((String) request.getAttribute("feedbackTab"));
    String err = (String) request.getAttribute("feedbackError");
    String flash = (String) request.getAttribute("feedbackFlash");
    String ofGroup = (String) request.getAttribute("feedbackOfGroup");   // a curator's view: the own group's reports only
    String[][] tabs = { {"open", "Open"}, {"done", "Done"}, {"noaction", "No action"}, {"all", "All"} };
%>
<%@include file="/common/toolsHead.jsp" %>
<style>
#feedback-page td { vertical-align: top; }
#feedback-page td.fb-comment { min-width: 240px; max-width: 560px; white-space: pre-wrap; overflow-wrap: anywhere; }
#feedback-page td.fb-from { overflow-wrap: anywhere; }
#feedback-page td.fb-status { min-width: 230px; }
#feedback-page .fb-state { display: inline-block; padding: 0 8px; border-radius: 999px; font-weight: 700; font-size: 13px; background: #eef1f4; color: #39424c; }
#feedback-page .fb-state-new { background: #fdecea; color: #b00020; }
#feedback-page .fb-state-progress { background: #fff4d6; color: #7a5200; }
#feedback-page .fb-state-done { background: #e7f5ec; color: #17663a; }
#feedback-page .fb-who { font-size: 13px; color: #5b6570; }
#feedback-page .fb-status-form { margin: 6px 0 0 0; }
#feedback-page .fb-status-form input[type="text"] { width: 100%; box-sizing: border-box; margin: 0 0 4px 0; }
#feedback-page .fb-status-form button { padding: 2px 8px; font-size: 13px; margin: 0 4px 4px 0; }
#feedback-page #feedback-tabs a[aria-current="page"] { font-weight: 700; color: inherit; text-decoration: none; }
#feedback-page tr:target td { background: #fffbe6; }
</style>
<div class="aw-tools" id="feedback-page">
<p class="aw-crumbs"><a href="<%= domainApp %>">Home</a> | <a href="<%= domainApp %>/curate.do">Curator Tools</a> | <a href="<%= domainApp %>/toolUse.do">Tool use</a></p>
<h1>Feedback</h1>
<% if (ofGroup != null) { %><p class="aw-lead" id="feedback-own-group">You see the reports of something amiss on the records of your upload group<%= Html.esc(ofGroup.isEmpty() ? "" : " (" + ofGroup + ")") %>, sent with the link "See something amiss? Let us know." on specimen, collection and locality pages. Correct the record where it is kept, then set the report to Done with a note.</p><% } %>
<% if (ofGroup == null) { %>
<p class="aw-lead">Answers given with the Feedback button on the search, tool, taxon and specimen pages, newest first: <span id="fb-new-count"><%= String.format("%,d", counts.getOrDefault("new", 0)) %></span> new, <span id="fb-progress-count"><%= String.format("%,d", counts.getOrDefault("progress", 0)) %></span> in progress, <%= String.format("%,d", counts.getOrDefault("all", 0)) %> in all. <%= String.format("%,d", rows.size()) %> shown here; <%= String.format("%,d", yes) %> of them said useful.</p>

<p class="aw-lead" id="feedback-how">New means no administrator has set a status yet; the red number beside Feedback on the Curate page and beside Curate in the header counts these answers. Look at an answer, then set its status: setting a status, with a note saying what was done, is how an answer is closed. On Mondays the answers still open are emailed to the administrator.</p>
<% } %>
<% if (err != null) { %><p style="color:#b00020"><%= Html.esc(err) %></p><% } %>
<% if (flash != null) { %><p id="feedback-flash" role="status"><b><%= Html.esc(flash) %></b></p><% } %>
<p id="feedback-tabs">
<% for (int t = 0; t < tabs.length; t++) {
     boolean current = tabs[t][0].equals(tab); %>
<% if (t > 0) { %>| <% } %><a id="<%= Html.escAttr("fb-tab-" + tabs[t][0]) %>" href="<%= domainApp %>/feedback.do?tab=<%= Html.escAttr(tabs[t][0]) %>"<% if (current) { %> aria-current="page"<% } %>><%= Html.esc(tabs[t][1]) %><% if (t == 0) { %> (<span id="fb-open-count"><%= String.format("%,d", counts.getOrDefault("open", 0)) %></span>)<% } %></a>
<% } %>
</p>
<div class="aw-card">
<% if (rows.isEmpty()) { %><p><%= Html.esc("open".equals(tab) ? "No open answers: nothing is waiting." : "No answers here.") %></p><% } else { %>
<table id="feedback-table">
<tr><th>When (Pacific)</th><th>Useful, or report</th><th>Comment</th><th>Page</th><th>Upload group</th><th>From</th><th>Status</th></tr>
<% for (java.util.Map<String, String> r : rows) {
     int rowId = Feedback.rowId(r);
     String status = Feedback.statusOf(r);
     String note = r.get("status_note") == null ? "" : r.get("status_note");
     String statusLine = Feedback.statusLine(r); %>
<tr id="fb-<%= rowId %>" data-status="<%= Html.escAttr(status) %>"><td><%= Html.esc(r.get("created")) %></td><td><%= Html.esc(FeedbackReports.verdictLabel(r.get("verdict"))) %></td><td class="fb-comment"><%= Html.esc(r.get("comment")) %></td><td><% if (!FeedbackReports.record(r.get("page")).isEmpty()) { %><a href="<%= Html.escAttr(FeedbackReports.link(r.get("page"), domainApp)) %>"><%= Html.esc(r.get("page")) %></a><% } else { %><%= Html.esc(r.get("page")) %><% } %></td><td class="fb-group"><%= Html.esc(FeedbackReports.groupName(r.get("group_id"))) %></td><td class="fb-from"><%= Feedback.fromHtml(r, domainApp) %></td>
<td class="fb-status"><span class="fb-state <%= Html.escAttr("fb-state-" + status) %>"><%= Html.esc(Feedback.statusLabel(status)) %></span>
<% if (!statusLine.isEmpty()) { %> <span class="fb-who"><%= Html.esc(statusLine) %></span><% } %>
<form method="post" action="<%= domainApp %>/feedback.do" class="fb-status-form"><%= Csrf.field(request) %>
<input type="hidden" name="op" value="status"><input type="hidden" name="id" value="<%= rowId %>"><input type="hidden" name="tab" value="<%= Html.escAttr(tab) %>">
<input type="text" name="note" maxlength="<%= Feedback.NOTE_MAX %>" value="<%= Html.escAttr(note) %>" placeholder="Note: what was done" aria-label="<%= Html.escAttr("Note for answer " + rowId) %>">
<% for (String to : Feedback.nextStatuses(status)) { %><button class="aw-btn aw-btn-secondary" type="submit" name="status" value="<%= Html.escAttr(to) %>"><%= Html.esc(Feedback.buttonLabel(to)) %></button><% } %>
</form></td></tr>
<% } %>
</table>
<% } %>
</div>
</div>
