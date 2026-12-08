<%-- The site header (tiles attribute academyHeader of common/antweb-defs.jsp, antwebSecure-defs.jsp and the unused
     overview-defs.jsp). Prints only Server Initializing and stops while AntwebMgr is not populated. Otherwise:
     common/location.jsp (https redirect), the admin alert line for administrators
     (common/adminAlertInc.jsp), the logo, the phone menu button, the Taxa and Places search (common/searchBar.jsp)
     and, on the right, common/loginPanel.jsp above the Advanced search link. The site links (About, Participate,
     Press, Contact, How to cite, Favorite images, Advanced search, API, Facebook, GitHub) and the release number with the deployed commit are in the
     footer (layout.jsp). Docs: docs/guides/page-style.md,
     docs/RELEASING.md. Tests: tests/e2e/test_header_version.py, tests/e2e/test_tool_pages_style.py. --%><%@ page import="java.util.*" %>

<%@ page import="org.calacademy.antweb.Utility" %>
<%@ page import="org.calacademy.antweb.util.*" %>
<%@ page import = "org.calacademy.antweb.Group" %>
<%@ page import = "org.calacademy.antweb.Login" %>

<%-- for html:form in the search boxes (common/searchBar.jsp, a static include) --%>
<%@ taglib uri="/WEB-INF/struts-html.tld" prefix="html" %>

<%@ include file="location.jsp" %>

<%
    if (!AntwebMgr.isPopulated()) { %>
      <b>Server Initializing</b>
<%      return;
    }

    String contextPath = request.getContextPath();
    Utility util = new Utility();
    String domainApp = (new Utility()).getDomainApp();

    String logo = AntwebProps.getDomainApp() + "/image/1x1.gif";
    logo = AntwebProps.getDomainApp() + "/image/AntWeb.png";

    int logoWidth = 0;    

    int n = 1;
    if (true || AntwebProps.isDevMode()) {
      if (n == 1) {
        logo = AntwebProps.getDomainApp() + "/image/antwebHeadIcon1.png";    
        logoWidth = 172;
      }      
      if (n == 2) {
        logo = AntwebProps.getDomainApp() + "/image/antwebHeadIcon2.png";    
        logoWidth = 128;
      }
      if (n == 3) {
        logo = AntwebProps.getDomainApp() + "/image/antwebHeadIcon3.png";    
        logoWidth = 125;
      }
      if (n == 4) {
        logo = AntwebProps.getDomainApp() + "/image/antwebHeadIcon4.png";    
        logoWidth = 125;
      }
    }
    //AntwebUtil.log("academyHeader.jsp logo:" + logo);
/*    */
%>


<%
    Login accessLogin = LoginMgr.getAccessLogin(request);
    Group accessGroup = GroupMgr.getAccessGroup(request);
    //A.log("academyHeader.jsp accessGroup:" + accessGroup);

    if (accessLogin != null && accessLogin.isAdmin()) { %>
      <%@include file="/common/adminAlertInc.jsp" %>    
 <% } %>

<div id="masthead">

    <div class="header">
        <div id="logo"><a href="<%= AntwebProps.getDomainApp() %>/"><img src="<%= logo %>" width='<%= logoWidth %>' title="[AntWeb]"></a></div>

        
        <%-- Phone menu button: hidden at desktop widths (responsive.css); responsive.js toggles body.aw-nav-open,
             which shows login, Advanced search and the Browse menu on small screens. --%>
        <button type="button" id="aw_menu_toggle" class="aw-menu-toggle" aria-controls="browseby header_right" aria-expanded="false" aria-label="Menu" title="Menu">
            <span class="aw-menu-bar"></span><span class="aw-menu-bar"></span><span class="aw-menu-bar"></span>
        </button>


        <%-- Taxa and Places search (common/searchBar.jsp), moved here from the grey menu bar. --%>
        <div class="searchBoxes1">
        <%@ include file="/common/searchBar.jsp" %>
        </div>

        <%-- Right: login above the Advanced Search link. --%>
        <div id="header_right">
            <div id="login">    
                <%@ include file="/common/loginPanel.jsp" %>    
            </div> <!-- login -->
            <div class="advanced_search_link"><a href="<%= domainApp %>/advSearch.do">Advanced search</a></div>
        </div>

    </div> <!-- header -->

</div> <!-- masthead -->



