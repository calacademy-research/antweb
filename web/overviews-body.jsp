<%-- Body of the place list pages (countries.do, regions.do, subregions.do, adm1s.do, projects.do, museums.do,
     bioregions.do): one row per place of the request attribute overviews with valid species, specimens and image
     files (common/imagesDefinition.jsp), what a museum is on the museums list, an admin note, and the bars of specimens
     and image files per place (PlaceCharts.richness; pies until 2026-12-29). Docs: docs/flows/places.md, docs/numbers.md rows 73 to 77. Tests:
     tests/e2e/test_place_pages.py. --%><%@ page errorPage = "/error.jsp" %>

<%@ taglib uri="/WEB-INF/struts-bean.tld" prefix="bean" %>
<%@ taglib uri="/WEB-INF/struts-tiles.tld" prefix="tiles" %>
<%@ taglib uri="/WEB-INF/struts-html.tld" prefix="html" %>
<%@ taglib uri="/WEB-INF/struts-logic.tld" prefix="logic" %>

<%@ page import="org.calacademy.antweb.util.*" %>
<%@ page import="org.calacademy.antweb.*" %>
<%@ page import="org.calacademy.antweb.Formatter" %>

<%@ page import="java.util.*" %>


<%-- Not floated: a float is as wide as its widest content, so on a phone the whole page was 990 px wide and the table was
     never put in its own scroll box (responsive.js). Look: "Lists of places" in common/antweb.css. --%>
<div id="place_list" class="aw-say-scroll">
<%
    //String domainApp = AntwebProps.getDomainApp();
    ArrayList<Overview> overviews = (ArrayList<Overview>) request.getAttribute("overviews"); 
    
    String message = null; // (String) request.getAttribute("message"); 

    if (overviews == null) message = "Overviews is null";
    
    if (message != null) out.println("<h2>" + message + "</h2>");

    if (overviews.get(0) == null) AntwebUtil.log("overviews-body.jsp get(0) is null.");

%>
<br>
<% 
String heading = overviews.get(0).getHeading();
if ("Country".equals(heading)) heading = "Countries";
else heading = heading + "s";
%>
<h1><%= heading %></h1>
<br>

<% if (overviews.get(0) instanceof Museum) { %>
<%-- Brian Fisher, 31 Dec 2026 (D-760): "Research Collections" throughout (Projects are another thing in AntWeb); the shorter introduction --%>
<br><span id="museums-intro">AntWeb includes specimens from institutional, personal and research collections. Specimens are associated with a collection through the 'Owned by' field in their specimen records.</span>
<br><br><br>
<h3><u>Kinds of Collections AntWeb</u></h3>
<ul>
<li><b>&nbsp;&nbsp;&nbsp;Institutional Collections</b> are those that have been formally accessioned into an institution and are curated and cared for by the institution.  Example: BMNH
</li>
<br>
<li><b>&nbsp;&nbsp;&nbsp;Personal Collections</b> are under the control of an individual researcher and are not formally associated with or accessioned into an institution. They may be the personal property of a private collector.  We hope all private collectors have a plan to eventually donate their collection to an institution which will provide long-term care for the specimens. Example: PSWC, Ward
</li>
<br>
<li><b>&nbsp;&nbsp;&nbsp;Research Collections</b> are those collected by a researcher or research team that may not be formally accessioned into its collections. Research Collections may eventually become part of the Institutional Collections or remain under the management and control of the individual researchers. Example: EcoFoG, Kourou
</li>
</ul>
<br><br><br>
<% } %>

<%
    boolean titleIsName = true;
    for (Overview overview : overviews) {
        if (!overview.getName().equals(overview.getTitle())) {
          titleIsName = false;
          A.log("Setting title isName:" + titleIsName + " name:" + overview.getName() + " title:" + overview.getTitle());
          continue;
        }
    }
    out.println("<table><tr><th>Name</th>");
    if (!titleIsName) out.println("<th>Title</th>");
    // The column is the Valid species number of the place pages (2026-10-21: it was labelled "Species").
    // "Image files" (2026-10-27, Brian Fisher: "Images" means images of the ant): the place's image_count, every
    // image file of its specimens, labels included; the place page shows images of the ant and label images apart.
    out.println("<th>Valid species</th><th>Specimens</th><th title='Every image file of the specimens, label images included'>Image files</th></tr>");
    for (Overview overview : overviews) {
      if ("Antarctica_region".equals(overview.getName())) continue;
      out.println(
          "<tr>"
          + "<td><a href=\"" + overview.getThisPageTarget() + "\">" + overview.getKeyStr() + "</a></td>");
       if (!titleIsName) out.println("<td>" + org.calacademy.antweb.util.Html.esc(overview.getTitle()) + "</td>");
       out.println("<td>" + Formatter.commaFormat(overview.getValidSpeciesCount()) + "</td>");
       // Port of Entry (2026-10-22): a species list only, no specimen or image numbers (Project.isSpeciesListOnly).
       boolean listOnly = overview instanceof Project && ((Project) overview).isSpeciesListOnly();
       out.println("<td>" + (listOnly ? "<span title='a list of species intercepted at ports of entry; no specimen numbers'>-</span>" : Formatter.commaFormat(overview.getSpecimenCount())) + "</td>"
        + "<td>" + (listOnly ? "-" : Formatter.commaFormat(overview.getImageCount())) + "</td>"
        + "</tr>");
    }
    out.println("</table>");
    request.setAttribute("imagesDefinitionFiles", Boolean.TRUE);
%>
<%@ include file="/common/imagesDefinition.jsp" %>
<%

    if (LoginMgr.isAdmin(request)) {
      // the Admin Note is a tool of administrators: shown with "Edit page" (Brian Fisher 2026-12-29 18:13, D-745)
      boolean canEditDesc = false;
      String editField = "none";
      Login accessLogin = LoginMgr.getAccessLogin(request);
      request.setAttribute("awEditOnlyIf", Boolean.TRUE);
      request.setAttribute("awEditStrip", "Editing tools are shown: Admin Note."); %>
<%@ include file="/common/editToggle.jsp" %>
      <div class="aw_edit_only" id="admin-note"><br><br><b>Admin Note:</b> Data comes from the specimen_count, image_count fields of the appropriate overview table.</div>

<%  }
%>
<%-- Bars, as on a place page (Brian Fisher, 2026-12-29 18:13: "this still has pie charts and they should have been
     converted to bar charts ... make the data presenation uniform, like we do now for countries and adm1"): the
     specimens and the image files of each place of the list, most first, drawn on the server from the numbers of the
     table above (PlaceCharts.richness: 20 bars, the rest behind "Show all"); a name opens the place. A species list
     without specimens (Project.isSpeciesListOnly) has no bar. Tests: tests/unit/test_no_pie_charts.py,
     tests/e2e/test_place_charts.py. --%>
<%
  {
    String ocWord = overviews.get(0).getHeading() == null ? "place" : overviews.get(0).getHeading().toLowerCase();
    java.util.List<org.calacademy.antweb.util.PlaceCharts.Bar> ocSpecimens = new java.util.ArrayList<>();
    java.util.List<org.calacademy.antweb.util.PlaceCharts.Bar> ocImages = new java.util.ArrayList<>();
    for (Overview overview : overviews) {
      if ("Antarctica_region".equals(overview.getName())) continue;   // the rows of the table above, no other
      if (overview instanceof Project && ((Project) overview).isSpeciesListOnly()) continue;
      String ocName = overview.getDisplayName() == null ? overview.getName() : overview.getDisplayName();
      ocSpecimens.add(new org.calacademy.antweb.util.PlaceCharts.Bar(ocName, overview.getThisPageTarget(), overview.getSpecimenCount()));
      ocImages.add(new org.calacademy.antweb.util.PlaceCharts.Bar(ocName, overview.getThisPageTarget(), overview.getImageCount()));
    }
    String ocSpecimenChart = org.calacademy.antweb.util.PlaceCharts.richness("Specimens by " + ocWord,
        "The Specimens column of the table above, most first; a name opens its page.", ocSpecimens, 20);
    String ocImageChart = org.calacademy.antweb.util.PlaceCharts.richness("Image files by " + ocWord,
        "The Image files column of the table above (every image file, label images included), most first; a name opens its page.", ocImages, 20);
    if (!(ocSpecimenChart + ocImageChart).isEmpty()) {
%>
<br><br>
<%= org.calacademy.antweb.util.PlaceCharts.CSS %>
<div class="place_charts" id="place_charts">
<%= ocSpecimenChart %>
<%= ocImageChart %>
</div>
<%
    }
  }
%>

</div > 


