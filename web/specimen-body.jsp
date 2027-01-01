<%-- Body of specimen.jsp, the specimen page (specimen.do, SpecimenAction): title and classification, persistent
     identifier, the page text (taxonEditFieldCK.jsp) and its author history, Species Distribution Status, Locality,
     Collection and Specimen Information, the Name History (request attribute nameHistory), Curator and Admin
     Information, the profile image and the map. Reads the request attribute specimen. Docs:
     docs/flows/specimen-and-image-pages.md. Tests: tests/e2e/test_specimen_pages.py, test_specimen_name_history.py,
     test_previous_determinations.py. --%><%@ page import="org.calacademy.antweb.Formatter" %>
<%@ page import="org.calacademy.antweb.util.*" %>
<%@ page import="org.calacademy.antweb.*" %>
<%@ page import="org.calacademy.antweb.geolocale.*" %>
<%@ page import="java.util.ResourceBundle" %>

<%@ page language="java" contentType="text/html; charset=UTF-8" %>
<%@ page errorPage = "error.jsp" %>
<%@ taglib uri="/WEB-INF/struts-bean.tld" prefix="bean" %>
<%@ taglib uri="/WEB-INF/struts-html.tld" prefix="html" %>
<%@ taglib uri="/WEB-INF/struts-logic.tld" prefix="logic" %>
                                                                                                                                   
<%
   Overview overview = OverviewMgr.getOverview(request);
   if (overview == null) overview = ProjectMgr.getProject(Project.ALLANTWEBANTS);

   Specimen specimen = (Specimen) request.getAttribute("specimen");
   Taxon taxon = specimen;

   if (org.calacademy.antweb.util.HttpUtil.isStaticCallCheck(request, out)) return;
  
   String thePage = HttpUtil.getTarget(request);

   org.calacademy.antweb.Formatter formatter = new Formatter();

   boolean hasMap = taxon.hasMap();
   org.calacademy.antweb.Map map = taxon.getMap();
   String object = "specimen";
   String objectName = specimen.getName();
   String mapType = "specimen";
   
   String dagger = "";
   if (specimen.getIsFossil()) dagger = "&dagger;";

   String guiDefaultContent = AntwebProps.guiDefaultContent;

   String thisPageTarget = "specimen.do?name=" + objectName;    // taxon.getBrowserParams();
   Hashtable desc = specimen.getDescription();   
   
   Login accessLogin = LoginMgr.getAccessLogin(request);
   // Only curators and administrators see [Edit] links and the editor.
   boolean canEditDesc = DescEditSafety.canEdit(accessLogin);
   
   // The field open in the editor, or "none" (DescEditSafety: after a refused save, the same field again).
   String editField = DescEditSafety.activeEditField(request);
%>

<% if (canEditDesc && !"none".equals(editField)) { %>
<%@ include file="/common/descEdit/editorScripts.jsp" %>
<% } %>

<%-- The citation names the specimen and gives its persistent address, not the address visited (2026-12-21). --%>
<input id="for_print" type="text" value="<%= Html.escAttr(specimen.getCitation()) %>">
<input id="for_web" type="text" value="URL: <%= Html.escAttr(specimen.getPersistentUrl()) %>">
<div id="page_contents">
<%@ include file="/common/descEdit/descEditNotice.jsp" %>
<%@ include file="/common/backToSearch.jsp" %>
<%@ include file="/common/taxonTitle.jsp" %>

<%-- Overview | Images | Map: the same tabs on the specimen's three views, beside the title as on taxon pages
     (SpecimenShow.tabs); the type status as a labelled badge under the title (was the fifth row of Specimen
     Information, a "Type: yes" row and a red T without a legend). --%>
        <%= SpecimenShow.tabs(AntwebProps.getDomainApp(), specimen.getName(), "overview", hasMap) %>
        <%@ include file="/common/pageFeedback.jsp" %>
        <div class="clear"></div>
        <%= SpecimenShow.typeBadgeFor(AntwebProps.getDomainApp(), specimen.getIsType(), specimen.getTypeStatus(), specimen.getTypeNameAntcatId()) %>
        <%= specimen.getIsType() ? org.calacademy.antweb.upload.StatusAct.typeLineHtml(specimen.getStatusActHtml()) : "" %>
</div>
<%@ include file="/common/editToggle.jsp" %>
<%@ include file="/common/taxonomicHierarchy.jsp" %>

<%  String defaultSpecimenTaxon = (String) session.getAttribute("defaultSpecimenTaxon");
    if (false && defaultSpecimenTaxon != null) { %> 
        <%@ include file="/curate/defaultSpecimen/defaultSpecimenConfirmPanel.jsp" %>
 <% } %>

<div id="page_data">
<%-- The specimen's head, profile, dorsal and label images, whole (object-fit: contain), each opening the big image.
     Was one image cut to a square beside the details, so heads and scale bars were cut off (2026-12-21).
     Tests: tests/e2e/test_specimen_page_image.py, SpecimenShowTest. --%>
<%
if (!HttpUtil.isBot(request)) {
  java.util.List<String> overviewShots = SpecimenShow.overviewShots(specimen.getImages());
  if (!overviewShots.isEmpty()) { %>
    <div id="specimen_shots">
<%  for (String shotKey : overviewShots) {
      SpecimenImage shotImage = specimen.getImages().get(shotKey);
      String shotLabel = org.calacademy.antweb.ImageCounts.isLabel(shotImage.getShot()) ? "Label" : new Formatter().capitalizeFirstLetter(shotImage.getShotText()); %>
      <a id="specimen_shot_<%= Html.escAttr(shotKey) %>" data-shot="<%= Html.escAttr(shotKey) %>" title="<%= Html.escAttr(shotLabel) %>: open the large image" href="<%= AntwebProps.getDomainApp() %>/bigPicture.do?name=<%= Html.escAttr(Html.url(specimen.getName())) %>&amp;shot=<%= Html.escAttr(Html.url(shotImage.getShot())) %>&amp;number=<%= shotImage.getNumber() %>"><img src="<%= AntwebProps.getImgDomainApp() %><%= Html.escAttr(shotImage.getThumbview()) %>" alt="<%= Html.escAttr(shotLabel) %> image of <%= Html.escAttr(specimen.getName().toUpperCase()) %>"><span><%= Html.esc(shotLabel) %></span></a>
<%  } %>
    </div>
    <div class="clear"></div>
<% } else {
    String baseCodeWithImages = (String) request.getAttribute("baseCodeWithImages"); %>
    <p id="specimen_no_images">No images of this specimen.<% if (baseCodeWithImages != null) { %>
      Images of the same specimen: <a href="<%= AntwebProps.getDomainApp() %>/specimenImages.do?name=<%= Html.escAttr(Html.url(baseCodeWithImages)) %>"><%= Html.esc(baseCodeWithImages.toUpperCase()) %></a><% } %></p>
<% }
} %>
    <div id="overview_data" class="plain">
<% 
  String persistentIdentifier = specimen.getPersistentUrl();
%>

<%@ include file="/common/flagInclude.jsp" %>

<h3> Persistent Identifier: </h3><a href="<%= Html.escAttr(persistentIdentifier) %>"><%= Html.esc(persistentIdentifier) %></a>

<% String seeAlso = specimen.getSeeAlso();
   if (seeAlso != null) { %>
     <h3><%= SpecimenShow.partsOfOneSpecimen(specimen.getCode(), specimen.getSeeAlsoCodes()) ? "Other parts of this specimen" : "See Also" %>: </h3> <%= seeAlso %>
<% } %>

<%  if (desc != null) { 
      String thisDesc = null;
      String descHeader = null; 
      String descNotes = null;
      
      boolean hasExtraPrivs = true;
      if ( (accessLogin != null) && (accessLogin.getId() == 2) ) hasExtraPrivs = true;
          // We give extra privs to Jack - he can modify notes
      thisDesc = "notes";       
      descHeader = "Notes"; 
      descNotes = "A category intended as a place for content that is difficult to fit into available subject headings or that contains content intended for a wide variety of subject headings.";   %>
   <%@ include file="/common/descEdit/taxonEditFieldCK.jsp" %>
    
<% } else {
     org.calacademy.antweb.util.AntwebUtil.log("specimen-body.jsp desc is null");
   } %>

   <!-- insert author history here -->
   <% ArrayList<String> hist = (ArrayList) request.getAttribute("descEditHist");
      if (!(hist == null)) {
        if (!hist.isEmpty()) { %>
          <p><h3>Specimen Page Author History</h3>  
        <%
          int eventCount = 0;
          int eventDisplayCount = 3;
          String toolTip = "";
          for (String event : hist) {
            ++eventCount;
            if (eventCount > eventDisplayCount) { 
              int eventDisplayCounter = 0;
              for (String tipEvent : hist) {
                ++eventDisplayCounter;
                if (eventDisplayCounter > eventDisplayCount)   
                  toolTip += "\r\n" + tipEvent;
              }
              break;
            }
            out.println(event + "<br>");
          }
          if (!"".equals(toolTip)) {
            %>  <a title="<%= Html.escAttr(toolTip) %>">...</a><br> <%          
          }
        }
      }
      
boolean bioregionNotNative = false;
String nativeWarning = "";
if (!specimen.getIsFossil()) {
  Taxon genus = TaxonMgr.getGenus(Taxon.getGenusTaxonNameFromName(taxon.getTaxonName()));
  if (genus != null) {
    bioregionNotNative = !TaxonPropMgr.isBioregionNative(specimen.getBioregion(), genus.getBioregionMap());  
  }      
}

// The recorded value is shown as it is; a recorded "Native" in a bioregion outside the genus's
// native range gets a separate note (decided 2026-10-27; before, it was shown as "Possibly introduced").
String speciesDistStatus = specimen.getDistributionStatus();
String distStatusNote = (bioregionNotNative && "Native".equals(speciesDistStatus))
    ? "Note: recorded as Native, but AntWeb does not list this genus as native to the " + Html.esc(specimen.getBioregion()) + " bioregion, so this specimen may be introduced."
    : null;
%>
  <h3>Species Distribution Status: <font size=2><%= Html.esc(speciesDistStatus) %></font></h3>
<% if (distStatusNote != null) { %>  <p class="dist-status-note"><%= distStatusNote %></p>
<% } %>

<h3>Locality Information: </h3>

<ul>
<li><b>Bioregion: </b></li>

<%
  if (bioregionNotNative) nativeWarning = " <font color=red>(Warning: Genus not native)</font>";
%>

<li><%= Html.esc(specimen.getBioregion()) %><%= nativeWarning %></li>
</ul>

<%
String localityLink = specimen.getLocalityLink();
if (localityLink != null) { %>
<ul>
<li><b>Locality name: </b></li>
<li><%= localityLink %></li>
</ul>

<%
   Geolocale country = GeolocaleMgr.getCountry(specimen.getCountry());
   if (country != null) out.println("<ul><li><b>" + country.getHeading() + ":</b></li><li><a href='" + Html.escAttr(country.getThisPageTarget()) + "'>" + Html.esc(country.getName()) + "</a></li></ul>");
   //A.log("specimen-body.jsp islandCountry:" + GeolocaleMgr.getIsland(specimen.getIslandCountry()));
   Geolocale island = GeolocaleMgr.getIsland(specimen.getIslandCountry());
   // 2026-11-11 (Brian Fisher: an oceanic island is its own country): a specimen of Hawaii is stored with country
   // Hawaii, so the line above is the island's already; the island line only for a specimen still stored under its
   // political parent (before the one-time update, tools/place/island_countries.py).
   if (island != null && !island.getName().equals(specimen.getCountry())) {
      out.println("<ul><li><b>" + island.getHeading() + ":</b></li><li><a href='" + Html.escAttr(island.getThisPageTarget()) + "'>" + Html.esc(island.getName()) + "</a></li></ul>");
   }
   //out.println("<ul><li><b>" + specimen.getIslandCountry() + "</b></li><li></ul>");
   Adm1 adm1 = (Adm1) GeolocaleMgr.getAdm1(specimen.getAdm1(), specimen.getCountry());
   
   if (country != null && island == null) {
     //A.log("specimen-body.jsp  adm1:" + adm1);
     if (adm1 != null) {
       String warnNote = "";
       if (!GeolocaleMgr.isAccepted(adm1)) warnNote = "&nbsp;<font color=red>(Not AntWeb valid Adm1)</font>";
       out.println("<ul><li><b>Adm1: </b></li><li><a href='" + Html.escAttr(adm1.getThisPageTarget()) + "'>" + Html.esc(adm1.getName()) + "</a></li></ul>" + warnNote);
     } else {
       String unrecognizedAdm1Value = "";
       if (specimen.getAdm1() != null) {
         unrecognizedAdm1Value = "<li>" + Html.esc(specimen.getAdm1()) + " <font color=red><a title='unrecognized Adm1'>*</a></font></b></li>";
       }
       out.println("<ul><li><b>Adm1: </b></li>" + unrecognizedAdm1Value + "</ul>");
     }
   }
   // an island's specimen keeps the adm1 its file gave (the islands have no adm1 pages yet): shown as text
   if (country != null && island != null && Utility.notBlank(specimen.getAdm1())) out.println("<ul><li><b>Adm1: </b></li><li>" + Html.esc(specimen.getAdm1()) + "</li></ul>");
   // an Adm2 that only repeats Adm1 ("Toliara" under "Toliara") is left out
   if (Utility.notBlank(specimen.getAdm2()) && !SpecimenShow.adm2Repeats(specimen.getAdm1(), specimen.getAdm2())) out.println("<ul><li><b>Adm2: </b></li><li>" + Html.esc(specimen.getAdm2()) + "</a></li></ul>");

   // a missing coordinate is read as 0: 0 and 0 together is no point (as on the locality and collection pages)
   boolean noCoordinates = specimen.getDecimalLatitude() == 0 && specimen.getDecimalLongitude() == 0;
   if (Utility.displayEmptyOrNotBlank(specimen.getLocLatitude()) 
       && Utility.displayEmptyOrNotBlank(specimen.getLocLongitude()) ) { %>
    <ul><li><b>Latitude: </b></li><li><%= noCoordinates ? "" : Html.esc(specimen.getLocLatitude()) %></li></ul>
 
    <ul><li><b>Longitude: </b></li><li><%= noCoordinates ? "" : Html.esc(specimen.getLocLongitude()) %></li></ul>
<% } %>

<%
   if (!"0.0".equals(specimen.getLocLatitude()) && !"0.0".equals(specimen.getLocLongitude()) ) {
     boolean isWithinCountryBounds = true;
     boolean isWithinAdm1Bounds = true;
     Geolocale geoCountry = GeolocaleMgr.getAnyCountry(specimen.getCountry());
     if (geoCountry != null) isWithinCountryBounds = geoCountry.isWithinBounds(specimen.getDoubleLatitude(), specimen.getDoubleLongitude());
     if (specimen.getCountry() == null) {
       AntwebUtil.log("specimen-body.jsp country null for: " + HttpUtil.getTarget(request));
     }
     Geolocale geoAdm1 = GeolocaleMgr.getAnyAdm1(specimen.getAdm1(), specimen.getCountry());
     if (geoAdm1 != null) isWithinAdm1Bounds = geoAdm1.isWithinBounds(specimen.getDoubleLatitude(), specimen.getDoubleLongitude());

     String heading = null;
     String bounds = null;
     if (!isWithinCountryBounds) {
       heading = "<font color=red>Out of Country Bounds: </font>";
       bounds = geoCountry.getTag() + " (left, bottom, right, top): " + geoCountry.useBoundingBox();
     }
     if (!isWithinAdm1Bounds) {
       heading = "<font color=red>Out of Adm1 Bounds: </font>";
       bounds = geoAdm1.getTag() + " (left, bottom, right, top): " + geoAdm1.useBoundingBox();
     }
     if (heading != null) { %>
       <ul><li><%= heading %></li><li><%= bounds %></li></ul>
  <% } 
   }
    %>


<% if (Utility.displayEmptyOrNotBlank(specimen.getLatLonMaxError())) { %>
    <ul><li><b>Lat/Long max error: </b></li><li><bean:write name="specimen" property="latLonMaxError"/></li></ul>
<% } %>

<% if (Utility.displayEmptyOrNotBlank(specimen.getElevation())) { %>    
    <ul><li><b>Elevation</b></li><li><bean:write name="specimen" property="elevation"/> <%= Utility.notBlank(specimen.getElevation()) ? "m" : "" %></li></ul>    
<% } %>

<% if (Utility.displayEmptyOrNotBlank(specimen.getElevationMaxError())) { %> 
    <ul><li><b>Elevation max error: </b></li><li><bean:write name="specimen" property="elevationMaxError"/></li></ul>
<% } %>

<% if (Utility.displayEmptyOrNotBlank(specimen.getLocalityNotes())) { %>
    <ul><li><b>Locality notes: </b></li><li><bean:write name="specimen" property="localityNotes"/></li></ul>
<% } %>
    
<% } else { %>
<% } %>    

<% 
/*
     All sorts of difficulty here resulting from special characters.  See:
       Finaly does work:
         http://localhost/antweb/specimen.do?name=casent0160810
       Always did work:
         http://localhost/antweb/browse.do?subfamily=myrmicinae&genus=tetramorium&name=pacificum&rank=species&project=mauritiusants       

     This is the way output are reported in browse.do:       
       < bean :write name="specimen" property="localityCode" / >

     ... but this was NOT working on this page.  Still not known why.
     
     In short, and in summary, a locality code like "Mah? Mont Copolia 520" which looks like
     "Mahe' Mont Copolia 520" when displayed, should encode as:
     
     http://localhost/antweb/locality.do?name=Mah%E9%20Mont%20Copolia%20520
     
     and the browser would autmatically do this from browse.do but not from specimen.do.  So here, 
     on specimen.do, now, we manually encode the path using the apache commons-httpdclient 
     org.apache.commons.httpclient.util.URIUtil class.  Java.net.URLEncoder is used for url 
     parameters and not for urls themselves (" " -> "+").
*/
%>

<div class="clear"></div> 
<h3>Collection Information: </b></h3>

<ul>
<li><b>Collection code: </b></li>
<% if (specimen.getCollectionCode() == null || specimen.getCollectionCode().trim().isEmpty()) { /* no collection code: in no collection (2026-10-30) */ %>
<li>none &nbsp;</li>
<% } else { %>
<li><a href="<%= AntwebProps.getDomainApp() %>/collection.do?name=<%= Html.escAttr(Html.url(specimen.getCollectionCode())) %>"><%= Html.esc(specimen.getCollectionCode()) %></a> &nbsp;</li>
<% } %>

</ul>

<ul>
<li><b>Collected by: </b></li>
<%-- each collector linked to the search for that collector; "A | B" printed "A, B" (SpecimenShow.collectorLinks) --%>
<li id="specimen_collectors"><%= SpecimenShow.collectorLinks(AntwebProps.getDomainApp(), specimen.getCollectedBy()) %></li>
</ul>

<ul>
<li><b>Date collected start: </b></li>
<li><%= Html.esc(specimen.getDateCollectedStart()) %>
  <% // A.log("loggedin:" + AntwebProps.isLoggedIn(request) + " s:" + specimen.getDateCollectedStart() + " s2:" + specimen.getDateCollectedStartStr()); %>
  <%-- "(Input as: ...)": for curators, and only when the date as typed differs in more than zero padding --%>
  <% if (LoginMgr.isCurator(request) && SpecimenShow.inputDiffers(specimen.getDateCollectedStart(), specimen.getDateCollectedStartStr())) { %>
       (Input as: <%= Html.esc(specimen.getDateCollectedStartStr()) %>)<% } 
   %>
</li>
</ul>
  
<% if (Utility.displayEmptyOrNotBlank(specimen.getDateCollectedEnd())) { %>   
<ul>
<li><b>Date collected end: </b></li>
<li><%= Html.esc(specimen.getDateCollectedEnd()) %>
  <% if (LoginMgr.isCurator(request) && SpecimenShow.inputDiffers(specimen.getDateCollectedEnd(), specimen.getDateCollectedEndStr())) { %>
       (Input as: <%= Html.esc(specimen.getDateCollectedEndStr()) %>)<% } 
   %>
</li>
</ul>
<% } %>

<%-- Museum (administrators): the museum the specimen is filed under, linked by its code as Owned by and Located
     at are; left out when it only repeats Owned by. --%>
<% if (LoginMgr.isAdmin(request) && !SpecimenShow.museumRepeatsOwnedBy(specimen.getMuseumCode(), specimen.getOwnedBy())) { %>
<ul>
<li><b title="The museum AntWeb files the specimen under">Museum: </b></li>
<%
   String museumCodeText = "";
   if (specimen.getMuseumCode() != null) {
     museumCodeText = "<a href='" + Html.escAttr(SpecimenShow.museumHref(AntwebProps.getDomainApp(), specimen.getMuseumCode())) + "'>" + Html.esc(specimen.getMuseumCode()) + "</a>";
   }
%>
   <li><%= museumCodeText %> &nbsp;</li>
   
</ul>
<% } %>

<% if (Utility.displayEmptyOrNotBlank(specimen.getHabitat())) { %>   
<ul>
<li><b>Habitat: </b></li>
<li><%= Html.esc(specimen.getHabitat()) %>&nbsp;</li>
</ul>
<% } %>

<ul>
<li><b>Sampling method: </b></li>
<li><%= Html.esc(specimen.getMethod()) %></li>
</ul>

<% if (specimen.getIsIntroduced()) { %>
<ul>
<li><b>Is Introduced: </b></li>
<li><%= specimen.getIsIntroduced() %></li>
</ul>
<% } %>

<% if (Utility.displayEmptyOrNotBlank(specimen.getMicrohabitat())) { %>   
<ul>
<li><b>Microhabitat: </b></li>
<li><%= Html.esc(specimen.getMicrohabitat()) %></li>   <!-- (String) desc.get("microhabitat") -->
</ul>   <!-- was transecttype -->
<% } %>

<% 
if ((Utility.displayEmptyOrNotBlank(specimen.getCollectionNotes()))) { %>
<ul>
<li><b>Collection notes: </b></li><li><%= Html.esc(SpecimenShow.pipeList(specimen.getCollectionNotes())) %></li>
</ul>
<% } %>


<div class="clear"></div>
<h3>Specimen Information: </b></h3>

<ul>
<li><b>Life stage/sex notes: </b></li>
<li><%= Html.esc(specimen.getLifeStage()) %></li>
</ul>

<%
String casteValue = specimen.getCaste();
if (casteValue == null) casteValue = "undefined";
%>
<ul>
<li><b>Caste: </b></li>
<li><%= Html.esc(casteValue) %></li>
</ul>

<% if (specimen.getSubcaste() != null) { %>
 <ul>
<li><b>Subcaste: </b></li>
<li><%= Html.esc(specimen.getSubcaste()) %></li>
</ul>
<% } %>

<ul>
<li><b title="Where the specimen is kept now, if not in the collection that owns it">Located at: </b></li>
<li><%= specimen.getLocatedAtLink() %></li>
</ul>

<ul>
<li><b title="The collection that owns the specimen">Owned by: </b></li>
<li><%= specimen.getOwnedByLink() %></li>
</ul>
  
<% if (Utility.displayEmptyOrNotBlank(specimen.getDeterminedBy())) { %>   
<ul>
<li><b>Determined by: </b></li>
<li><%= Html.esc(specimen.getDeterminedBy()) %> </li> <!-- (String) desc.get("determinedby") -->
</ul>
<% } %>
  
<ul>
<li><b>Date determined: </b></li>
<li><%= Html.esc(specimen.getDateDetermined()) %>
  <% if (LoginMgr.isCurator(request) && SpecimenShow.inputDiffers(specimen.getDateDetermined(), specimen.getDateDeterminedStr())) { %>
       (Input as: <%= Html.esc(specimen.getDateDeterminedStr()) %>)<% } 
   %>
</li>
</ul>

<%-- Previous determinations: under Name History below (SpecimenNameHistory, 2026-10-21). --%>
  
<%-- Type status: the badge under the title (SpecimenShow.typeBadge, 2026-12-21). The "Type status" row and the
     "Type: yes" row that repeated it were here. --%>

<% if (Utility.displayEmptyOrNotBlank(specimen.getMedium())) { %>   
<ul>
<li><b>Medium: </b></li>
<li><%= Html.esc(specimen.getMedium()) %> </li>  <!-- was (String) desc.get("medium")  -->
</ul>
<% } %>

<% if (Utility.displayEmptyOrNotBlank(specimen.getDnaExtractionNotes())) { %>   
<ul>
<li><b>DNA notes: </b></li>
<li><%= Html.esc(specimen.getDnaExtractionNotes()) %> </li>  <!-- (String) desc.get("dnaextractionnotes") -->
</ul>
<% } %>
  
<% if (Utility.displayEmptyOrNotBlank(specimen.getSpecimenNotes())) { %>
<ul>
<li><b>Specimen notes: </b></li>
<li> <bean:write name="specimen" property="specimenNotes"/></li>
</ul>
<% } %>
<div class="clear"></div>

<% if (specimen.hasOriginalTaxonName()) { %>
<ul>
<li><b>Uploaded As: </b></li>
<li><a href="<%= AntwebProps.getDomainApp() + "/description.do?taxonName=" + Html.escAttr(Html.url(specimen.getOriginalTaxonName())) %>"><%= Html.esc(Taxon.displayTaxonName(specimen.getOriginalTaxonName())) %></a> &nbsp;</li>
</ul>
<% } %>

<% Group specimenGroup = specimen.getGroup();
   if (specimenGroup != null) { 
     Curator specimenCurator = specimen.getCurator();
     if (specimenCurator != null) { %>
       <ul>
       <li><b>Data upload login: </b></li>
       <li><%= specimenCurator.getLink() %> &nbsp;</li>
       </ul>
       <ul>
  <% }
     if (specimenGroup != null) { %>
       <li><b>Data upload group: </b></li>
       <li><%= specimenGroup.getLink() %> &nbsp;</li>
       </ul>
<%   }
   } else { %>
     <ul>
     <li><b>Data uploaded by: </b></li>
     <li></li>
     </ul>
<% } %>

<ul>
<li><b title="When this record last changed in AntWeb (an upload or a name update), not when the specimen was last studied">Record updated in AntWeb: </b></li>
<li><%= DateUtil.dayTime(specimen.getLastModified()) %> &nbsp;</li>
</ul>
<%-- "Show N empty fields" goes here, directly under Specimen Information (common/emptyRows.jsp); it was small text at
     the very end of the page, below the admin block. --%>
<div id="empty_rows_here"></div>

<%-- Name History (road map step 6, 2026-10-21): name updates, uploaded vs filed name, the curator's decision on a
     shared name, previous determinations. Built and escaped in SpecimenNameHistory; "" (no heading) when there is none. --%>
<% String nameHistory = (String) request.getAttribute("nameHistory");
   if (nameHistory == null) nameHistory = org.calacademy.antweb.upload.SpecimenNameHistory.render(specimen.getParentTaxonName(), null,
       specimen.getPreviousDeterminationList(), null, null, null); %>
<%= nameHistory %>

<%
if (LoginMgr.isAdmin(request) || LoginMgr.isCurator(request)) { // any curator, whatever the specimen's group (2026-10-24) %>

<div class="aw_edit_only">
<br>
<h3>Curator Information: </h3> 

<ul>
<li><b>Upload Record: </b></li>
<%-- The specimen's line in its upload file: the one place it is shown (the plain "Line Number" under Admin Information
     was removed 2026-10-24, Brian Fisher). Linked when the upload file is kept. Tested in tests/e2e/test_upload_report_links.py. --%>
<% if (specimen.getBackupFileName() != null) { %>
<li id="upload-file-line">Upload File Line: <a href='<%= AntwebProps.getDomainApp() %>/logMgr.do?action=uploadLog&file=<%= Html.escAttr(Html.url(specimen.getBackupFileName())) %>&line=<%= specimen.getLineNum() %>' title='This specimen&#39;s row as it was uploaded'><%= specimen.getLineNum() %></a> (shows this specimen's data as uploaded)</li>
<% } else if (specimen.getLineNum() > 0) { %>
<li id="upload-file-line">Upload File Line: <%= specimen.getLineNum() %> (the upload file is no longer kept)</li>
<% } %>
</ul>

<% if (UploadMgr.hasUpload(specimen.getUploadId())) { 
  org.calacademy.antweb.upload.Upload upload = UploadMgr.getUpload(specimen.getUploadId());
%>
<ul>
<li><b>Upload Report: </b></li>
<li><a href='<%= AntwebProps.getDomainApp() %>/uploadReport.do?uploadId=<%= specimen.getUploadId() %>'><%= upload.getLogFileName() %></a></li>
</ul>
<% } %>
</div> <!-- aw_edit_only: Curator Information -->
<% 
} 
%>


<%
if (LoginMgr.isAdmin(request)) {
 %>

<div class="aw_edit_only">
<br>
<h3>Admin Information: </h3> 

<ul>
<li><b>TaxonName: </b></li>
<%
  String taxonNameUrl = AntwebProps.getDomainApp() + "/description.do?taxonName=" + specimen.getTaxonName();
  //if (AntwebProps.isDevMode()) AntwebUtil.log("TaxonNameUrl:" + taxonNameUrl);
%>
<li><a href="<%= Html.escAttr(taxonNameUrl) %>"><%= Html.esc(specimen.getTaxonName()) %></a></li>
</ul>

<%-- Upload File (the whole upload file) and Upload Search (a search over the whole upload, ~265,000
     specimens for the TaxonWorks upload) removed 10-17 (Brian): this specimen's own line is under
     Curator Information (Upload File Line) and the whole upload under Upload Report. --%>
<ul>
<li><b>Upload ID: </b></li>
<li><%= specimen.getUploadId() %></li>
</ul>

<ul>
<li><b>Images dir: </b></li>
<%-- Plain text: folder listings are turned off, so a link to the folder leads nowhere. --%>
<li>/images/<%= Html.esc(specimen.getCode()) %></li>
</ul>

<ul>
<li><b>Images: </b></li>
<%-- 2026-10-27 (Brian Fisher): images of the ant + label images (ImageCounts); was "Image Count", every file. --%>
<li><span id="specimen-images"><%= specimen.getImagesText() %></span> &nbsp;</li>
</ul>

<ul>
<li><b>Default Pic for: </b></li>
<% if (specimen.getDefaultFor() != null && !specimen.getDefaultFor().isEmpty()) { %>
<li><a href='<%= AntwebProps.getDomainApp() %>/description.do?taxonName=<%= Html.escAttr(Html.url(specimen.getDefaultFor())) %>'><%= Html.esc(Taxon.getPrettyTaxonName(specimen.getDefaultFor())) %></a></li>
<% } else { %>
<li>&nbsp;</li>
<% } %>
</ul>


<ul>
<li><b>Description: </b></li>
<li><a href='<%= AntwebProps.getDomainApp() %>/logMgr.do?action=specimenDetails&code=<%= Html.escAttr(Html.url(specimen.getCode())) %>'>Link</a> -
<%= Html.esc(specimen.getDetailHash()) %> &nbsp;</li>
</ul>

<ul>
<li><b>Introduced: </b></li>
<li><%= specimen.getIsIntroduced() %> &nbsp;</li>
</ul>


<% if (specimen.getTheXml() != null) { %>
<ul>
<li><b>XML: </b></li>
<li><%= Html.esc(specimen.getTheXml()) %></li>
</ul>
<br><br><p>
<% } %>
</div> <!-- aw_edit_only: Admin Information -->

<% 
} 
%>

<div class="clear"></div>
<br /><br />

    <% if (specimen != null && specimen.getTaxonWorksEditUrl() != null && LoginMgr.isLoggedIn(request)) {
        String TWEditURL = specimen.getTaxonWorksEditUrl(); %>
    <a href="<%= Html.escAttr(TWEditURL) %>">Edit this specimen in TaxonWorks</a>
    <br/><br/>
    <%}%>

<% 
   String amissEmail = AntwebUtil.getAdminEmail();
   if (specimen != null && specimen.getGroup() != null) amissEmail = specimen.getGroup().getAdminEmail();  
%>
<a id="amiss-report" class="amiss-report" href="<%= Html.escAttr(org.calacademy.antweb.util.AmissLink.href(amissEmail, specimen == null || specimen.getCode() == null ? null : "specimen " + specimen.getCode().toUpperCase() + ", " + specimen.getPrettyName(), specimen == null || specimen.getCode() == null ? thePage : AntwebProps.getDomainApp() + "/specimen/" + specimen.getCode().toUpperCase())) %>">See something amiss? Let us know.</a>

</div>

    <div class="left">
<%

if (!HttpUtil.isBot(request)) {
   if (specimen.getImages() != null) { %>
<%-- The image that was here (one, cut to a square) is the row of images at the top of the page (2026-12-21). --%>
        <div class="small_map">
            <%@include file="/maps/googleMapPreInclude.jsp" %>
            <%@include file="/maps/googleMapInclude.jsp" %>
        </div>
    </div>
    <div class="clear"></div>

<% } else { 
     AntwebUtil.log("specimen-body.jsp specimen.getImages() is null. request:" + HttpUtil.getTarget(request)
     );
   } 
}   
%>

</div>

<%@ include file="/common/emptyRows.jsp" %>
