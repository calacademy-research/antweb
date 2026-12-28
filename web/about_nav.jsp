<%-- The About menu (About AntWeb, Citing AntWeb, User Guide, Tools, Technology, Staff, Curators, Upload groups),
     jsp:included by about-body.jsp, citing_antweb-body.jsp, user_guide-body.jsp, tools-body.jsp and tech-body.jsp.
     Tests: tests/e2e/test_curate_page_layout.py. --%><%
        String domainApp = (new org.calacademy.antweb.Utility()).getDomainApp();
%>
<div class="links">
<ul>
<li><a href="<%= domainApp %>/about.do">About AntWeb</a></li>
<li><a href="<%= domainApp %>/citing_antweb.jsp">Citing AntWeb</a></li>
<li><a href="<%= domainApp %>/user_guide.jsp">User Guide</a></li>
<li><a href="<%= domainApp %>/howAntWebCounts.do">How AntWeb counts</a></li>
<li><a href="<%= domainApp %>/tools.do">Tools</a></li>
<li><a href="<%= domainApp %>/tech.do">Technology</a></li>
<li><a href="<%= domainApp %>/staff.do">Staff</a></li>
<li><a href="<%= domainApp %>/curators.do">Curators</a></li>
<li><a href="<%= domainApp %>/groups.do">Upload groups</a></li>
</ul>
</div>
