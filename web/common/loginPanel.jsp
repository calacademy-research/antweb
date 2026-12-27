<%-- The log-in corner of the header, statically included by common/academyHeader.jsp. Logged in: the display name
     (curators link viewLogin.do?id=, other logins editLogin.do?id=, on the secure domain), Curate (not for
     photo_review logins, Anonymous or groups with a negative id) and Logout (logout.do?target=<this page>). Not
     logged in: a red dot with the server message (AntwebMgr.getPublicServerMessage, plain text; during the daily update
     "AntWeb is running its daily update (about N minutes left).") and Login (login.do?target=). While the daily update
     runs, curators see "Daily update running" (its hover names the step); administrators get it as a link to
     dailyUpdate.do (admins only since 2026-11-19). Ends
     with the sanitized text of /data/antweb/web/siteWarning.txt, if that file exists. Tests:
     tests/e2e/test_curator.py, tests/e2e/test_login_needed.py. --%><%@ page import="java.text.*" %>
<%
	String groupName = null;
	String email = null; 
	String displayName = null; 
	String username = null; 
	String accessLoginId = null;

    Login tAccessLogin = LoginMgr.getAccessLogin(request);
    Group tAccessGroup = GroupMgr.getAccessGroup(request);
	if (tAccessGroup != null) {
	  groupName = tAccessGroup.getName();
	  if (tAccessLogin != null) {
//A.log("loginPanel.jsp accessGroupLogin:" + accessGroupLogin);	  
		email = tAccessLogin.getEmail();
		username = tAccessLogin.getName();
		displayName = tAccessLogin.getDisplayName(); 
		accessLoginId = "" + tAccessLogin.getId();
	  }
	}
	
    String target = HttpUtil.getTarget(request);

    String aTarget = null;
    if ( target != null && !target.contains("logout.do")){
      aTarget = "?target=" + java.net.URLEncoder.encode(target);
    } else {
      target = "";
      aTarget = "";    
    }
    
    String nowTimeStamp = new SimpleDateFormat("yyyy.MM.dd.HH.mm.ss").format(new Date());
    //String testBeginDisplay = "2017.12.10.16.0.0";
    String beginDisplay = "2018.12.11.16.0.0";
    String endDisplay = "2018.12.12.10.30.0";
    int after = nowTimeStamp.compareTo(beginDisplay);
    int before = nowTimeStamp.compareTo(endDisplay);
    boolean display = after == 1 && before == -1;
    String siteWarning = AntwebUtil.readFile("/data/antweb/web/siteWarning.txt");
    if (siteWarning == null) siteWarning = "";
    //A.log("academyHeader now:" + nowTimeStamp + " display:" + display + " after:" + after + " before:" + before);
    //if (siteWarning != null) out.println("<li><br>" + siteWarning + "</li>");    
    %>

    <%
	if (tAccessLogin != null) { 
	  //A.log("academyHeader.jsp displayName:" + displayName + " id:" + tAccessGroup.getId());
        
        if ("Anonymous".equals(displayName)) { %>
			<span id="login_small">Anonymous    
     <% } else { 
            String displayNameLink = null;
			if (tAccessLogin.isCurator()) {
			  displayNameLink = "<a href=\"" + AntwebProps.getSecureDomainApp() + "/viewLogin.do?id=" + accessLoginId + "\">" + org.calacademy.antweb.util.Html.esc(displayName) + "</a>";
			} else {
			  displayNameLink = "<a href=\"" + AntwebProps.getSecureDomainApp() + "/editLogin.do?id=" + accessLoginId + "\">" + org.calacademy.antweb.util.Html.esc(displayName) + "</a>";
			} 
			//AntwebUtil.log("academyHeader.jsp displayNameLink:" + displayNameLink);
			%>
			<span id="login_small"><%= displayNameLink %>  
 	 <% } // anonymous

        //A.log("academyHeader.jsp userName:" + username);
        if (username != null && (username.contains("photo_review") || "Anonymous".equals(displayName) || (tAccessGroup.getId() < 0)) ) {
          // do nothing
	    } else { %>
          &nbsp;|&nbsp;
          
          <!-- The redDot.png code was here -->
          
          <a href="<%= domainApp %>/curate.do">Curate</a><%= org.calacademy.antweb.util.Feedback.adminBadge(tAccessLogin.isAdmin()) %><%-- administrators: the number of New Feedback answers (kept in memory, Feedback.adminBadge) --%>
       <% if (tAccessLogin.isCurator()) {
            // During the daily update: the running step (hover) and a link to the Daily update page (DailyUpdate).
            String dailyUpdateLink = AntwebMgr.getDailyUpdateLink(tAccessLogin.isAdmin());
            if (dailyUpdateLink != null) { %>&nbsp;|&nbsp;<img src="<%= domainApp %>/image/redDot.png" width="10" alt=""> <%= dailyUpdateLink %><% }
          } %>
     <% } %>
        &nbsp;| &nbsp;<a href="<%= domainApp %>/logout.do<%= aTarget %>">Logout</a></span>
 <% } else { %>
        <div class="curator_login">

     <!-- redDot.png code -->             
	 <% 
		if (AntwebMgr.hasServerMessage()) { 
		 // A.log("loginPanel.jsp serverMessage:" + AntwebMgr.getServerMessage());
		%> 
		<img src="<%= domainApp %>/image/redDot.png" width="10" title="<%= org.calacademy.antweb.util.Html.escAttr(AntwebMgr.getPublicServerMessage()) %>">
	 <% } %>
        
     <%-- One login form for everyone: the full login page (it has "Keep me logged in"),
          then back to this page. --%>
     <a href="<%= AntwebProps.getSecureDomainApp() %>/login.do<%= org.calacademy.antweb.util.Html.escAttr(aTarget) %>">Login</a>
        </div>
 <% } %>

                     

        <%= org.calacademy.antweb.util.HtmlSanitizer.sanitize(siteWarning) %>




