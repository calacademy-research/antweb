<%-- Body of editLogin.jsp: the form posted to editLogin.do?id= on the secure domain for the session's thisLogin
     (username, current password when editing one's own login, new password twice with PasswordPolicy.MIN_LENGTH,
     email, first and last name), with the struts error messages and the request attribute message. Tests:
     tests/e2e/test_login_form.py. --%><%@ page errorPage = "/error.jsp" %>
<%@ taglib uri="/WEB-INF/struts-bean.tld" prefix="bean" %>
<%@ taglib uri="/WEB-INF/struts-html.tld" prefix="html" %>
<%@ taglib uri="/WEB-INF/struts-logic.tld" prefix="logic" %>
<%@ page import="org.calacademy.antweb.*" %>
<%@ page import="java.util.*" %>
<%@ page import="org.calacademy.antweb.util.*" %>
<%@ page import="org.calacademy.antweb.Utility" %>

<!-- editLogin-body.jsp -->

<% 
    String secureDomainApp = AntwebProps.getSecureDomainApp();
    String domainApp = AntwebProps.getDomainApp();
    Login accessLogin = LoginMgr.getAccessLogin(request);
    Login thisLogin = (Login) session.getAttribute("thisLogin");
    if (thisLogin == null) {
         out.println("No Login.");
         //AntwebUtil.logStackTrace();
         return;            
    }

    String message = (String) request.getAttribute("message");
    if (message != null) out.println("<h2><font color=green>" + message + "</font></h2><br>");
%>
 
<div class=admin_left>
<logic:messagesPresent property="error">
    <h2>Sorry, you need to correct the following errors:</h2>
    <font color="red">
    <html:messages property="error" id="errMsg">
        <bean:write name="errMsg"/><br>
    </html:messages>
    </font>
</logic:messagesPresent>

<br>
<h2>AntWeb User: <%= Html.esc(thisLogin.getDisplayName()) %></h2>
<br>

<form name="editLoginForm" action="<%= secureDomainApp %>/editLogin.do?id=<%= thisLogin.getId() %>" method="POST"><%= org.calacademy.antweb.util.Csrf.field(request) %>
<p>

<input type="hidden" name="isSubmit" value="true">

<h3>Username:
<br>
<input type="text" class="login_input" name="name" value="<%= Html.escAttr(thisLogin.getName()) %>">
</h3>
<p>

<% if (accessLogin != null && accessLogin.getId() == thisLogin.getId()) { %>
<h3>Current Password (needed to change your password or email):
<br>
<input type="password" class="login_input" name="currentPassword" value="" autocomplete="current-password">
</h3>
<p>
<% } %>

<h3>New Password (at least <%= PasswordPolicy.MIN_LENGTH %> characters):
<br>
<input type="password" class="login_input" name="password" value="" autocomplete="new-password" placeholder="leave blank to keep">
</h3>
<p>

<h3>Retype Password:
<br>
<input type="password" class="login_input" name="retypePassword" value="" autocomplete="new-password" placeholder="leave blank to keep">
</h3>
<p>

<h3>Email:
<br>
<input type="text" class="login_input" name="email" value="<%= Html.escAttr(thisLogin.getEmail()) %>">
</h3>
<p>

<h3>First Name:
<br>
<input type="text" class="login_input" name="firstName" value="<%= Html.escAttr(thisLogin.getFirstName()) %>">
</h3>
<p>

<h3>Last Name:
<br>
<input type="text" class="login_input" name="lastName" value="<%= Html.escAttr(thisLogin.getLastName()) %>">
</h3>
<p>
<p>
<p>
<br><br>

<h1>
<input border="0" type="image" src="<%= secureDomainApp %>/image/orange_done.gif" width="98" height="36" value="Done">
<a href="<%= domainApp %>/"><img border=0" src="<%= secureDomainApp %>/image/grey_cancel.gif" width="123" height="36"></a>

</form>




</div><%-- closes the page body's container, left open until 2026-12-08 --%>
