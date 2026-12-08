<%-- Body of citing_antweb.jsp: the About menu, the licence (common/licenseStatement.jsp), how to credit images in
     print and on websites, and the citation of AntWeb as a whole (common/citeInclude.jsp). Tests:
     tests/unit/test_license_statement.py. --%><%@ page errorPage = "error.jsp" %>
<%@ taglib uri="/WEB-INF/struts-bean.tld" prefix="bean" %>
<%@ taglib uri="/WEB-INF/struts-html.tld" prefix="html" %>
<%@ taglib uri="/WEB-INF/struts-logic.tld" prefix="logic" %>
<%@ page import="org.calacademy.antweb.Utility" %>
<%@ page import="org.calacademy.antweb.util.AntwebProps" %>
<%
  java.util.Calendar today = java.util.Calendar.getInstance();
  int year = today.get(java.util.Calendar.YEAR);

  Utility util = new Utility();
  String domainApp = util.getDomainApp();
%>

<div id="page_contents">
<h1>Citing AntWeb</h1>
<jsp:include page="about_nav.jsp" />
    <div class="clear"></div>
     <div class="page_divider"></div>
</div>
<!-- /div -->

<div id="page_data">
<div id="overview_data">

<p><jsp:include page="/common/licenseStatement.jsp" flush="true"/> We encourage use of AntWeb images.</p> 

<p>In print, each image must include attribution to its photographer, the specimen code of the image, and "from <a href="https://www.antweb.org/">www.antweb.org</a>" in each figure caption. 
<p>For websites, images must include photographer attribution and be clearly identified as coming from www.antweb.org, with a backward link to the respective source page. Photographer and other copyright information is provided on the big image page. Some photos and drawings belong to the indicated persons or organizations and have their own copyright statements; where such a statement differs, follow it.</p>

<p>We've made it easier to cite AntWeb by providing a "Cite this page" tool at the top right of each page. By clicking on that, you'll be able to copy the citation to use.</p>

<p><b>To cite AntWeb as a whole (example):</b></p>

<p><jsp:include page="/common/citeInclude.jsp" flush="true"/></p>

<p>In both cases, the "Accessed" date should be the date you accessed the content, in "day Month Year" format.</p>

</div>
</div><%-- closes the page body's container, left open until 2026-12-08 --%>
