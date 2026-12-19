<%-- /feedback.do, GET (FeedbackAction): the answers given with the Feedback button of the tool pages, newest
     first (at most 500). Admins only. Data: request attributes feedback (Feedback.recent) or feedbackError.
     Started 2026-12-19. --%>
<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>

<%@ page import="org.calacademy.antweb.util.*" %>
<%@include file="/curate/adminCheck.jsp" %>
<%
  @SuppressWarnings("unchecked")
  java.util.List<java.util.Map<String, String>> rows = (java.util.List<java.util.Map<String, String>>) request.getAttribute("feedback");
  if (rows == null) rows = new java.util.ArrayList<>();
  int yes = 0; for (java.util.Map<String, String> r : rows) if ("yes".equals(r.get("verdict"))) ++yes;
  String err = (String) request.getAttribute("feedbackError");
%>
<!DOCTYPE html>
<html><head><meta charset="UTF-8"><title>Feedback - AntWeb</title>
<style>
body { font-family: Arial, sans-serif; margin: 20px; color: #222; }
table { border-collapse: collapse; }
th, td { border: 1px solid #ccc; padding: 4px 10px; text-align: left; vertical-align: top; }
th { background: #f3f3f3; }
td.c { max-width: 560px; white-space: pre-wrap; overflow-wrap: anywhere; }
.note { color: #555; max-width: 760px; }
</style></head><body>
<h1>Feedback</h1>
<p class="note">Answers given with the Feedback button on the search and tool pages, newest first. <%= rows.size() %> shown; <%= yes %> said useful.</p>
<% if (err != null) { %><p style="color:#b00020"><%= Html.esc(err) %></p><% } %>
<% if (rows.isEmpty()) { %><p>No answers yet.</p><% } else { %>
<table>
<tr><th>When (Pacific)</th><th>Useful</th><th>Comment</th><th>Email</th><th>Page</th><th>Signed in</th></tr>
<% for (java.util.Map<String, String> r : rows) { %>
<tr><td><%= Html.esc(r.get("created")) %></td><td><%= Html.esc(r.get("verdict")) %></td><td class="c"><%= Html.esc(r.get("comment")) %></td><td><%= Html.esc(r.get("email")) %></td><td><%= Html.esc(r.get("page")) %></td><td><%= "0".equals(r.get("login_id")) ? "" : Html.esc(r.get("login_id")) %></td></tr>
<% } %>
</table>
<% } %>
</body></html>
