<%-- Body of the upload groups list: what an upload group is, a link to Add an uploader, the group queries, a
     "New upload group" button (POST to newGroup.do), the groups that still have no short name (required since
     2026-11-30) and every group (session attribute antwebGroups, table ant_group) with links to its form and public
     page. Read-only. Docs: docs/guides/adding-an-uploader.md. --%>
<%@ page errorPage = "/error.jsp" %>
<%@ taglib uri="/WEB-INF/struts-bean.tld" prefix="bean" %>
<%@ taglib uri="/WEB-INF/struts-html.tld" prefix="html" %>
<%@ taglib uri="/WEB-INF/struts-logic.tld" prefix="logic" %>
<%@ page import="java.util.*" %>

<%@ page import="org.calacademy.antweb.Group" %>
<%@ page import="org.calacademy.antweb.Utility" %>
<%@ page import="org.calacademy.antweb.util.*" %>

<% String domainApp = (new Utility()).getDomainApp(); %>


<%@include file="/curate/adminCheck.jsp" %>


<!-- jsp:useBean id="antwebGroups" scope="session" class="java.util.ArrayList<Group>" / -->
<%
  ArrayList<Group> antwebGroups = (ArrayList) session.getAttribute("antwebGroups");
%>

<div class=admin_left>
<h1>Upload groups</h1>
    <hr></hr>

    <p>An <b>upload group</b> is the institution, lab or personal collection that owns specimen records on AntWeb.
    Each specimen record belongs to one upload group; the logins in the group upload its records, and
    <b>an upload replaces all specimens of the uploader's upload group</b>. (Older pages and the database call it a "group".)</p>

    <p><b>Someone wants to upload specimens?</b> Use <a href="<%= domainApp %>/addUploader.do">Add an uploader</a>:
    one form finds or invites the person, chooses or creates their upload group, gives the upload rights and prepares the welcome email.</p>

          <li><b>Relevant Queries</b>
            <%= Queries.getQueryList("Groups") %>

    <br><br>
    <form action="<%= domainApp %>/newGroup.do" method="POST"><%= org.calacademy.antweb.util.Csrf.field(request) %>
    <b>New upload group only (no login): <input type=submit class=submit value="Add &#187;"></b>
    </form>
    
<%
    // Every group needs a short name (Brian Fisher, 2026-11-30): the groups that have none, to fill in on their form.
    ArrayList<Group> noShortName = new ArrayList<>();
    // also a short name that breaks the rule: its form refuses every save until it is corrected (review of #426)
    if (antwebGroups != null) for (Group g : antwebGroups) if (org.calacademy.antweb.curate.group.UploaderOnboarding.abbrevProblem(g.getAbbrev()) != null) noShortName.add(g);
%>
    <div id="groups-without-short-name" style="border:1px solid #ccc;background:#f7f7f7;padding:8px 12px;margin:10px 0;max-width:760px">
<% if (noShortName.isEmpty()) { %>
    <p><b>Short names:</b> every upload group has one that follows the rule.</p>
<% } else { %>
    <p><b><%= noShortName.size() %> upload group<%= noShortName.size() == 1 ? " has" : "s have" %> no short name yet, or one that breaks the rule.</b>
    A short name is required (the AntCat institution code when there is one; a letter first, then letters, digits, - or _, at most 20 characters).
    Until it is set, the group's form cannot be saved. Open each group and fill it in:</p>
    <ul>
<%   for (Group g : noShortName) { %>
      <li><a href="<%= domainApp %>/viewGroup.do?id=<%= g.getId() %>"><%= g.getId() %>. <%= Html.esc(g.getName()) %></a><%= g.getAbbrev() == null || g.getAbbrev().trim().isEmpty() ? "" : " (now: " + Html.esc(g.getAbbrev()) + ")" %></li>
<%   } %>
    </ul>
<% } %>
    </div>

    <br><br>
    <p><h2>Existing upload groups:</h2>

    <table>
    <tr><th>Number</th>
    <th>Name</th>
    <th>Short name</th>
    </tr>

    <% String hrLine = "<tr><td><hr></td><td><hr></td><td><hr></td></tr>"; %>
    <%= hrLine %>
    
    <% for (Group group : antwebGroups) { %>
    <tr>
    <td><%= group.getId() %>.</td>
    <td><a href="<%= domainApp %>/viewGroup.do?id=<%= group.getId() %>"><%= Html.esc(group.getName()) %></a>
    <a href='<%= AntwebProps.getDomainApp() %>/group.do?id=<%= group.getId() %>'><img src="<%= AntwebProps.getDomainApp() %>/image/view_icon.png" height="13" width="13" title="View"></a>
    </td>
    <td><%= Html.esc(group.getAbbrev() == null ? "" : group.getAbbrev()) %></td>
    </tr>

     <% } %>
    </table>

</div>
<div class=right>
<br>
<a href="<%= AntwebProps.getDomainApp() %>/viewLogins.do">Login Manager</a>
<br><a href="<%= AntwebProps.getDomainApp() %>/addUploader.do">Add an uploader</a>

<br><br>

<div class=green_module><span class=module_header>NOTE:</span></div>

</div > 
</div><%-- closes the page body's container, left open until 2026-12-08 --%>
