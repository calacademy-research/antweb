<%-- The small print at the bottom of the site footer (tiles attribute copyright of common/antweb-defs.jsp,
     antwebSecure-defs.jsp and the unused overview-defs.jsp, placed in footer#site_footer by layouts/layout.jsp; also
     jsp:included by displayOneShot.jsp and displaySpecimenImage.jsp): the citation (common/citeInclude.jsp), the
     licence (common/licenseStatement.jsp) with a link to citing_antweb.jsp (the image-use rules are there), the
     funding line, and the copyright year with the Academy privacy and terms links. Tests:
     tests/unit/test_license_statement.py. --%><%@ taglib uri="/WEB-INF/struts-bean.tld" prefix="bean" %>
<%@ taglib uri="/WEB-INF/struts-html.tld" prefix="html" %>
<%@ taglib uri="/WEB-INF/struts-logic.tld" prefix="logic" %>
<%@ page import="org.calacademy.antweb.Utility" %>
<%@ page import="org.calacademy.antweb.util.*" %>
<%@ page import="java.util.Date" %>
<% 
  java.util.Calendar today = java.util.Calendar.getInstance();
  int year = today.get(java.util.Calendar.YEAR);

  Utility util = new Utility();
  String domainApp = util.getDomainApp();
%>

<div class="footer_legal">
<p><jsp:include page="/common/citeInclude.jsp" flush="true"/></p>
<p><jsp:include page="/common/licenseStatement.jsp" flush="true"/> <a href="<%= AntwebProps.getDomainApp() %>/citing_antweb.jsp">How to cite AntWeb and its images</a>.</p>
<p>AntWeb is funded by private donations and by National Science Foundation grants DEB-0344731, EF-0431330 and DEB-0842395.</p>
<p class="footer_copyright">&copy; <%= year %> California Academy of Sciences. All rights reserved.
  <span class="footer_sep">&middot;</span> <a href="https://www.calacademy.org/privacy-policy">Privacy Policy</a>
  <span class="footer_sep">&middot;</span> <a href="https://www.calacademy.org/privacy-policy/#rights">Your California Privacy Rights</a>
  <span class="footer_sep">&middot;</span> <a href="https://www.calacademy.org/terms-of-use">Terms of Use</a></p>
</div>
