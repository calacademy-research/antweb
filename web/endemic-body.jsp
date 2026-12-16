<%-- Body of endemic.do: Endemics for <place>, the names flagged endemic on the place's list (request attributes
     endemic and overview), each linked to description.do. Docs: docs/numbers.md row 78. --%>

<%@ page import="java.net.URLEncoder" %>
<%@ page import="java.util.*" %>
<%@ page import="org.calacademy.antweb.*" %>
<%@ page import="org.calacademy.antweb.Formatter" %>
<%@ page import="org.calacademy.antweb.util.*" %>
<%@ page import="org.calacademy.antweb.geolocale.*" %>

<%@ page language="java" %>
<%@ page errorPage = "error.jsp" %>
<%@ taglib uri="/WEB-INF/struts-bean.tld" prefix="bean" %>
<%@ taglib uri="/WEB-INF/struts-html.tld" prefix="html" %>
<%@ taglib uri="/WEB-INF/struts-logic.tld" prefix="logic" %>

<%
    if (org.calacademy.antweb.util.HttpUtil.isStaticCallCheck(request, out)) return;

    String thePage = HttpUtil.getTarget(request);

    ArrayList<String> endemics = (ArrayList<String>)request.getAttribute("endemic");       
    
    String e = Check.requestAttribute(request, "overview"); if (e != null) { out.println("<br><br><b>Error:" + e + "</b>"); return; }
    Overview overview = (Overview) request.getAttribute("overview");
%>

<!-- endemic-body.jsp -->

<input id="for_print" type="text" value="AntWeb. Available from: <%= Html.escAttr(HttpUtil.getFullJspTarget(request)) %>">
<input id="for_web" type="text" value="URL: <%= Html.escAttr(HttpUtil.getFullJspTarget(request)) %>">
<div id="page_contents">


<div id="page_data">
    <div id="overview_data">

<%  // "Burundi", "Analamanga"; a bioregion reads "the Malagasy bioregion" (Brian 2026-12-09)
    String place = "Bioregion".equals(overview.getHeading()) ? "the " + Html.esc(overview.getName()) + " bioregion" : Html.esc(overview.getName());
%>
<br><h2>Endemic ants of <%= place %></h2>
<p class="endemic-definition">Species and subspecies recorded in <%= place %> but nowhere else in AntWeb within the same geographic category. This list excludes morphospecies, indeterminate or unidentifiable specimens, unrecognized names, fossils, and introduced populations.</p>

<%
    int count = 0;
    for (String taxonName : endemics) {
      ++count;
      String prettyTaxonName = Taxon.getPrettyTaxonName(taxonName);
      Taxon listed = TaxonMgr.getTaxon(taxonName);
      String author = SciName.authorHtml(listed == null ? null : listed.getAuthorDate());
      %>
      <br><%= count %>. <a href='<%= AntwebProps.getDomainApp() %>/description.do?taxonName=<%= taxonName %>'><%= SciName.name(prettyTaxonName) %></a><%= author %>
      <%
    }

%>
<br><br>
    </div>
</div>
</div><%-- closes the page body's container, left open until 2026-12-08 --%>
