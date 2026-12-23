<%-- Body of login.jsp: the struts messages, the request attribute loginMessage (Check.loginForFeature) or, for
     why=download, the sentence of a specimen download (util.DownloadLogin, 23 Dec 2026), and the form
     posted to login.do on the secure domain (form token, hidden target from the LoginForm, the request attribute
     loginTarget or this page; userName, password, Keep me logged in; Login, Create Account with the Turnstile check
     when enabled; a sentence that an account is free), then Forgot your password? (forgotPassword.do). Docs:
     docs/flows/email-and-password-reset.md. Tests: tests/e2e/test_login_needed.py, test_curator.py,
     test_password_reset_pages.py::test_login_page_links_forgot_password. --%><%@ page errorPage = "error.jsp" %>
<%@ taglib uri="/WEB-INF/struts-bean.tld" prefix="bean" %>
<%@ taglib uri="/WEB-INF/struts-html.tld" prefix="html" %>
<%@ taglib uri="/WEB-INF/struts-logic.tld" prefix="logic" %>

<%@ page import = "org.calacademy.antweb.*" %>
<%@ page import = "org.calacademy.antweb.util.*" %>

<%
//A.log("login-body.jsp");
%>

<div id="page_contents">
<h1>Login to AntWeb</h1>
	<div class="clear"></div>
	<div class="page_divider"></div>
</div>

<div id="page_data">
    <div id="overview_data">

<html:messages id="message" message="true">
<logic:notEmpty name="message">
<font color="red"><b><bean:write name="message"/><br></b></font>
</logic:notEmpty>

<% if (AntwebProps.isDevMode()) { %>
<logic:empty name="message">
<br><font color="red"><b>Dev Note: empty message</b></font>
</logic:empty>
<% } %>

</html:messages>

<%
// Set by Check.loginForFeature() (the old compare, map and field guide of selected rows).
String loginMessage = (String) request.getAttribute("loginMessage");
// A visitor who asked for a download of specimen records (login.do?why=download, util.DownloadLogin): one sentence
// that says why. The page knows this one reason; no text of the address is shown.
String loginWhy = DownloadLogin.sentenceFor(request.getParameter(DownloadLogin.WHY_PARAM));
if (loginMessage == null) loginMessage = loginWhy;
if (loginMessage != null) {
%>
<p class="login_needed" style="font-size:1.1em; margin:10px 0 16px 0;"><b><%= Html.esc(loginMessage) %></b></p>
<% } %>

<!-- html:form action="login" -->
<form name="loginForm" method="POST" action="<%= AntwebProps.getSecureDomainApp() %>/login.do"><%= org.calacademy.antweb.util.Csrf.field(request) %>

<%
LoginForm loginForm = (LoginForm) request.getAttribute("loginForm");
String target = null;
if (loginForm != null) target = loginForm.getTarget();
if (target == null) target = (String) request.getAttribute("loginTarget");  // same-site relative path, see Check.loginForFeature()
if (target == null && !HttpUtil.isPost(request)) target = HttpUtil.getTarget(request);
if (target != null) {
  out.println("<input type=\"hidden\" name=\"target\" value=\"" + Html.escAttr(target) + "\">");
}
%>
<%
// kept through a wrong password, so the page still says why
if (loginWhy != null) out.println("<input type=\"hidden\" name=\"" + DownloadLogin.WHY_PARAM + "\" value=\"" + DownloadLogin.WHY + "\">");
%>
<input type="hidden" name="isSubmit" value="true">

<p>Username: 
<!-- html :text property="userName" style="border: 1px solid #B9B9B9; font-family: inherit; padding: 2px; position: relative; top: -1px; width: 140px;" / -->
<input type="text" name="userName" value="" style="border: 1px solid #B9B9B9; font-family: inherit; padding: 2px; position: relative; top: -1px; width: 140px;">
</p>

<p>Password: <!-- html :password property="password" style="border: 1px solid #B9B9B9; font-family: inherit; padding: 2px; position: relative; top: -1px; width: 140px;" / -->
<input type="password" name="password" value="" style="border: 1px solid #B9B9B9; font-family: inherit; padding: 2px; position: relative; top: -1px; width: 140px;">
</p>

<p><label><input type="checkbox" name="rememberMe" value="on"> Keep me logged in on this computer (30 days)</label></p>

<p align="center"><input border="0" name="value" type="submit" class="tool_label" style="float:none;" value="Login">

<input border="0" type="submit" name="value" id="create_account" class="tool_label" style="float:none;" value="Create Account">
</p>
<% if (Turnstile.isEnabled()) { %>
<!-- Bot check for Create Account (Cloudflare Turnstile); not needed to log in. -->
<p align="center"><small>New account? Please complete this check first:</small></p>
<div class="cf-turnstile" data-sitekey="<%= Turnstile.getSiteKey() %>" style="display:flex; justify-content:center;"></div>
<script src="https://challenges.cloudflare.com/turnstile/v0/api.js" async defer></script>
<% } %>

<%-- No "Browse" (a login without an account) since 23 Dec 2026, Brian Fisher. An account is made on this page:
     Create Account above (LoginAction.createAccount). --%>
<p id="account_is_free">An AntWeb account is free: enter a user name and a password above and press <a href="#create_account">Create Account</a>.</p>

<script language="JavaScript">
document.loginForm.userName.focus();
</script>

<!-- /html :form -->
</form>

<br>
<hr>
<br>
<p><a href="<%= AntwebProps.getSecureDomainApp() %>/forgotPassword.do">Forgot your password?</a></p>

    </div>
</div>
