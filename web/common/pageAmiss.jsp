<%-- Under the body of a public data page (jsp:included by layouts/layout.jsp): the line "See something amiss? Let us
     know." and, where the page does not hold it, the form that this line and the Feedback button open. Which page gets
     what: PageTools (Brian Fisher, 2026-12-29). The report goes to the AntWeb address: these pages are no record of an upload
     group (D-743). Without the script the line is the email link it was. Tests: PageToolsTest,
     tests/unit/test_page_tools.py. --%><%@ page import="org.calacademy.antweb.util.*" %><%
   String paUri = request.getRequestURI();
   if (PageTools.line(paUri)) {
     String paAbout = PageTools.about(request); %>
<div class="page_amiss">
<% if (PageTools.formBelow(paUri)) { %><div id="page_feedback" class="fb_no_pill"<%= Feedback.placeData(paAbout) %>><%@ include file="/common/feedbackButton.jsp" %></div>
<% } %><p><a id="amiss-report" class="amiss-report" href="<%= Html.escAttr(AmissLink.href(null, paAbout, HttpUtil.getTarget(request))) %>">See something amiss? Let us know.</a></p>
</div>
<% } %>
