<%-- /toolUse.do (ToolUseAction): how often each results tool is used, by week, people only (crawlers left out).
     Admins only. Data: request attribute toolUseWeeks (ToolUse.byWeek). Started 2026-12-18. --%>
<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>

<%@ page import="org.calacademy.antweb.util.*" %>
<%@include file="/curate/adminCheck.jsp" %>
<%
  @SuppressWarnings("unchecked")
  java.util.Map<String, java.util.Map<String, int[]>> weeks = (java.util.Map<String, java.util.Map<String, int[]>>) request.getAttribute("toolUseWeeks");
  if (weeks == null) weeks = new java.util.TreeMap<>();
  String[] tools = {"List (search)", "View images", "Compare images", "Old compare", "Map (search)", "Map", "Field guide", "Download"};
%>
<!DOCTYPE html>
<html><head><meta charset="UTF-8"><title>Tool use - AntWeb</title>
<style>
body { font-family: Arial, sans-serif; margin: 20px; color: #222; }
table { border-collapse: collapse; }
th, td { border: 1px solid #ccc; padding: 4px 10px; text-align: right; }
th:first-child, td:first-child { text-align: left; }
th { background: #f3f3f3; }
.note { color: #555; max-width: 760px; }
</style></head><body>
<h1>Tool use by week</h1>
<p class="note">Each use of a results tool by a person's browser (crawlers and scripts left out), counted since 18 December 2026. Each cell: visitors + signed in. Weeks start on Monday.</p>
<% if (weeks.isEmpty()) { %><p>No use recorded yet.</p><% } else { %>
<table>
<tr><th>Week of</th><% for (String t : tools) { %><th><%= Html.esc(t) %></th><% } %></tr>
<% for (java.util.Map.Entry<String, java.util.Map<String, int[]>> w : weeks.entrySet()) { %>
<tr><td><%= Html.esc(w.getKey()) %></td><% for (String t : tools) { int[] n = w.getValue().get(t); %><td><%= n == null ? "0" : (n[0] + " + " + n[1]) %></td><% } %></tr>
<% } %>
</table>
<% } %>
</body></html>
