<%@ page language="java" %>
<%@ page errorPage = "error.jsp" %>
<%@ page import = "java.awt.*" %>
<%@ page import = "javax.swing.ImageIcon" %>
<%@ page import = "org.calacademy.antweb.Formatter" %>
<%@ page import = "org.calacademy.antweb.util.*" %>
<%@ page import="org.calacademy.antweb.*" %>

<%@ page import="java.util.ResourceBundle" %>
<%@ page import="org.calacademy.antweb.Utility" %>
<%@ page import="java.util.*" %>

<%@ taglib uri="/WEB-INF/struts-bean.tld" prefix="bean" %>
<%@ taglib uri="/WEB-INF/struts-html.tld" prefix="html" %>
<%@ taglib uri="/WEB-INF/struts-logic.tld" prefix="logic" %>

<jsp:useBean id="theImage" scope="session" type="org.calacademy.antweb.SpecimenImage" />
<jsp:useBean id="theImageTaxon" scope="session" type="org.calacademy.antweb.Specimen" />
<%-- No jsp:setProperty property="*" here (2026-10-27): the action fills the bean; request values must not overwrite what the page shows. --%>

<jsp:useBean id="specimen" scope="session" class="org.calacademy.antweb.Specimen" />

<%
    Login accessLogin = LoginMgr.getAccessLogin(request);
    Group accessGroup = GroupMgr.getAccessGroup(request);

    Overview overview = OverviewMgr.getOverview(request);
    Taxon taxon = (Taxon) session.getAttribute("theImageTaxon"); %>

<!--
If the page is accessed directly then a java.lang.InstantiationException is thrown.  Error.jsp
is called which displays a short stacktrace.  Remove session variables.  Mark, Feb 8, 2011.File
-->

<%
	String imagePath = AntwebProps.getDocRoot() + theImage.getHighres();
	//AntwebUtil.log("bigPicture-body.jsp imagePath:" + imagePath);
	
	Formatter formatter = new Formatter();

    //if (AntwebProps.isDevMode()) AntwebUtil.log("bigPicture.jsp imgDomainApp:" + AntwebProps.getImgDomainApp() + " domainApp:" + AntwebProps.getDomainApp()); 
    boolean localImage = false;
    if (AntwebProps.getImgDomainApp().equals(AntwebProps.getDomainApp())) {
      localImage = true;
    }    
// Removed the "localImage" check as it was causing 
// the EXIF data to never be read, on either stage OR the live site. 

// if (localImage) {
    if (imagePath.contains("/null")) {
      AntwebUtil.log("WSS.  Image path contains null in bigPicture-body.jsp:" + imagePath);
      String reqInfo = HttpUtil.getRequestInfo(request);
      AntwebUtil.log("  - Request Info:" + reqInfo); 
      return;
    }

    String photographer = null;
    String date = null;

    // EXIF is read from the image file when the page is shown (nothing is stored).
    // Needed for the admin section, and for the photographer when the image has no artist.
    Exif exif = null;
    if (LoginMgr.isAdmin(request) || theImage.getArtist() == null) {
      exif = new Exif(imagePath);
      if (exif.isFound()) {
        if (Utility.notBlank(exif.getArtist())) photographer = exif.getArtist();
      } else {
        A.log("exif not found:" + imagePath);
      }
    }
    
  //if (photographer == null) {
    Artist artist = theImage.getArtist();
    if (artist != null) photographer = artist.getName();
  
    if (theImage.getDate() != null) {
      date = theImage.getDate();
    }

  String object = "taxonName";
  String objectName = taxon.getTaxonName();

  A.log("bigPicture.jsp taxon:" + taxon.getFullName() + " specimen:" + specimen.getName() + " theImage:" + theImage);
%>

<div id="page_contents">

<h1>
<% if (specimen != null && (!"null".equals(specimen)) && !(specimen.getName() == null)) { %>
 <%  if (Utility.notBlank(taxon.getFullName())) { %>
   Specimen: <%= specimen.getName().toUpperCase() %>
   <span class="spec_name"><%= specimen.getTaxonNameDisplay() %> <% if (specimen.getIsValid()) { %><img src="image/valid_name.png" border="0" title="Valid Name"><% } %></span>
  <% } %>
<% } %>
</h1>
<%-- The tabs of the specimen's other views (SpecimenShow.tabs). Map whenever the specimen has coordinates
     (2026-12-21: this page loads the specimen without its map, so the Map tab was missing here). --%>
        <%= org.calacademy.antweb.util.SpecimenShow.tabs(AntwebProps.getDomainApp(), theImage.getCode(), "", theImageTaxon.hasMap() || org.calacademy.antweb.util.SpecimenShow.hasPoint(theImageTaxon.getDecimalLatitude(), theImageTaxon.getDecimalLongitude())) %>
        <%@ include file="/common/pageFeedback.jsp" %>
        <div id="antcat_view"></div>
        <div class="clear"></div>


<% //A.log("bigPicture.jsp 0 taxon:" + taxon.getTaxonName()); %>
<br>
<%@include file="/common/taxonomicHierarchy.jsp" %>

<%
  // The specimen's images in the order shown: head, profile, dorsal, ventral, label, field of number 1, then the
  // further numbers (ImageShots.ordered). Each thumbnail has its shot name under it and the current one is marked;
  // the same order gives the Previous and Next links above the image (2026-12-21).
  java.util.List<String> shotsToShow = new java.util.ArrayList<String>();
  Hashtable shotImages = specimen == null ? null : specimen.getImages();
  if (shotImages != null) {
    // Picture like action will fail to display the slideshow images when getImages() is null.
    synchronized (shotImages) { shotsToShow = ImageShots.ordered(new java.util.ArrayList<Object>(shotImages.keySet())); }
  }
  String currentKey = ImageShots.key(theImage.getShot(), theImage.getNumber());
  String specimenCode = theImage.getCode() == null ? "" : theImage.getCode();
  // opened from the specimen's Images tab (from=images): the links of this page keep it, and Back returns there
  String bigPictureFrom = org.calacademy.antweb.util.SpecimenShow.fromParam(request.getParameter("from"));
  for (String thisKey : shotsToShow) {
    SpecimenImage specimenImage = (SpecimenImage) shotImages.get(thisKey);
    if (specimenImage == null) continue;
    boolean isCurrentShot = thisKey.equals(currentKey);
    String shotUrl = ImageShots.url(specimenCode, thisKey) + bigPictureFrom;
%>
    <div class="shot_cell<% if (isCurrentShot) { %> current<% } %>">
      <div class="slide vsmall" style="background-image:url('<%= AntwebProps.getImgDomainApp() %><%= specimenImage.getThumbview() %>');">
        <div class="<% if (isCurrentShot) { %>darken<% } else { %>hover<% } %> vsmall" onclick="window.location='<%= Html.escAttr(Html.js(shotUrl)) %>'"></div>
        <div class="clear"></div>
      </div>
<%  if (isCurrentShot) { %>
      <span class="shot_label current" aria-current="true"><%= Html.esc(ImageShots.label(thisKey)) %></span>
<%  } else { %>
      <a class="shot_label" href="<%= Html.escAttr(shotUrl) %>"><%= Html.esc(ImageShots.label(thisKey)) %></a>
<%  } %>
    </div>
<%
  }
%>

<div class="clear"></div>

<span class="left" id="photo_metadata">

<% //if (AntwebProps.isDevMode()) AntwebUtil.log("bigPicture.jsp 1 taxon:" + taxon.getTaxonName()); %>

<% 

  //A.log("bigPicture.jsp theImage:" + theImage); 


String which_shot = theImage.getShot();
String the_shot = "";
if (which_shot.equals("p")) {
   the_shot = "Profile"; 
} else if (which_shot.equals("h")) { 
   the_shot = "Head"; 
} else if (which_shot.equals("d")) { 
   the_shot = "Dorsal"; 
} else if (which_shot.equals("v")) { 
   the_shot = "Ventral"; 
} else if (which_shot.equals("l")) { 
   the_shot = "Label";
} else if (which_shot.equals("f")) {
   the_shot = "Field";
} else {
  the_shot = "";
}
if (theImage.getCode() == null) {
  AntwebUtil.log("bigPicture code is null for imagePath:" + imagePath);
} else { %>
<% } 

String numberTitle = "";
if (theImage.getNumber() > 1) {
  numberTitle = " (Number " + theImage.getNumber() + ")";
}
%>

    <br><h3><b><%= the_shot %> View <%= numberTitle %></b></h3>
    <br> 


<ul>
<%
   // The JPEG shown on this page at its full size, and the original file, which is often a TIFF: browsers download
   // a TIFF instead of showing it, so the link says so (2026-12-21).
   String origFileUrl = theImage.getOrigUrl();
   if (theImage.getHighres() != null) { %>
    <li><a id="large_jpeg" href="<%= Html.escAttr(AntwebProps.getImgDomainApp() + theImage.getHighres()) %>" target="new">Large JPEG</a></li>
<% }
   if (origFileUrl != null) { %>
    <li><a id="original_file" href="<%= Html.escAttr(AntwebProps.getDomainApp() + origFileUrl) %>" target="new"><%= Html.esc(ImageShots.originalLabel(origFileUrl)) %></a></li>
<% } %>

<%
   // if ((AntwebProps.isDevOrStageMode()) || ) { 
   boolean displayLikeLink = true;

   if (accessLogin == null) displayLikeLink = false;
   if (!HttpUtil.getTarget(request).contains("bigPicture")) displayLikeLink = false;  // no like button on a pictureLike to avoid double posts.
   if ("l".equals(theImage.getShot())) displayLikeLink = false;

   if (displayLikeLink) {  %>
   <li><%= org.calacademy.antweb.util.Csrf.postButton(request, AntwebProps.getDomainApp() + "/pictureLike.do?code=" + Html.url(theImage.getCode()) + "&shot=" + Html.url(theImage.getShot()) + "&number=" + theImage.getNumber(), "Add to Favorites<img src='" + AntwebProps.getDomainApp() + "/image/yellow-star-md.png' width=10/>") %></li>
<% } %>

</ul>
<br>
<ul>
<%
    Group imageGroup = theImage.getGroup();
    if (imageGroup == null) {
      A.log("bigPicture-body.jsp imageGroup is null for request:" + HttpUtil.getTarget(request));
    } else { %>
      <li><b>Uploaded By:</b> <%= imageGroup.getLink() %></li>
 <% }
    String photographerLink = "";
    if (artist != null) photographerLink = artist.getLink();
    %>
    <li><b>Photographer:</b> <%= photographerLink %></li>
<%  // The day, without the time; no line for an image without a date (the page printed null).
    String uploadDay = ImageShots.uploadDay(date);
    if (!uploadDay.isEmpty()) { %>
    <li><b>Date Uploaded:</b> <%= Html.esc(uploadDay) %></li>
<%  } %>
</ul>
</span>
<span class="right"><b><a id="back_to_specimen" href="<%= Html.escAttr(org.calacademy.antweb.util.SpecimenShow.backUrl(AntwebProps.getDomainApp(), specimenCode, request.getParameter("from"))) %>">Back to specimen</a></b></span>
<div class="clear"></div>

</div>

<div id="page_data">

<%-- Previous and Next over the specimen's images, in the order of the thumbnails; the left and right arrow keys
     follow the two links (not while typing in a box, not with Alt, Ctrl, Shift or the command key). 2026-12-21 --%>
<% int shotPosition = ImageShots.position(shotsToShow, currentKey);
   String prevKey = ImageShots.previous(shotsToShow, currentKey);
   String nextKey = ImageShots.next(shotsToShow, currentKey);
   if (shotsToShow.size() > 1 && shotPosition > 0) { %>
<div id="image_nav" class="image_nav">
<% if (prevKey != null) { %><a id="image_prev" rel="prev" href="<%= Html.escAttr(ImageShots.url(specimenCode, prevKey) + bigPictureFrom) %>" title="Previous image: <%= Html.escAttr(ImageShots.label(prevKey)) %> (left arrow key)">&larr; Previous</a><% } else { %><span class="image_nav_off">&larr; Previous</span><% } %>
<span id="image_position"><%= shotPosition %> of <%= shotsToShow.size() %></span>
<% if (nextKey != null) { %><a id="image_next" rel="next" href="<%= Html.escAttr(ImageShots.url(specimenCode, nextKey) + bigPictureFrom) %>" title="Next image: <%= Html.escAttr(ImageShots.label(nextKey)) %> (right arrow key)">Next &rarr;</a><% } else { %><span class="image_nav_off">Next &rarr;</span><% } %>
</div>
<script id="image_keys">
(function () {
  document.addEventListener("keydown", function (e) {
    if (e.defaultPrevented || e.altKey || e.ctrlKey || e.metaKey || e.shiftKey) return;
    var t = e.target, tag = t && t.tagName ? t.tagName.toLowerCase() : "";
    if (tag === "input" || tag === "textarea" || tag === "select" || (t && t.isContentEditable)) return;
    var id = e.key === "ArrowLeft" ? "image_prev" : (e.key === "ArrowRight" ? "image_next" : null);
    var link = id ? document.getElementById(id) : null;
    if (link && link.href) window.location.href = link.href;
  });
})();
</script>
<% } %>

<div class="big_picture">
    <img src="<%= AntwebProps.getImgDomainApp() %><%= theImage.getHighres() %>" alt="<%= Html.escAttr(ImageShots.alt(theImage.getShot(), theImage.getNumber(), specimen == null ? "" : specimen.getCitationTaxonName(), specimenCode)) %>">
</div>
<%-- the photographer and the licence, right under the image (the site footer states this licence for all images) --%>
<p id="image_licence" class="image_licence"><% if (Utility.notBlank(photographer)) { %>Photo by <%= Html.esc(photographer) %>. <% } %>From www.antweb.org. License: <a rel="license" href="<%= org.calacademy.antweb.util.License.URL %>" target="_blank"><%= org.calacademy.antweb.util.License.NAME %></a></p>
<%-- how to credit the image, under the image people copy (Brian 2026-12-08) --%>
<jsp:include page="/common/imageUse.jsp" flush="true"/>

<%-- Curator and Admin Information and Delete are tools: shown with "Edit page" (Brian Fisher 2026-12-29 18:13, D-745:
     "when you are logged in as an administrator, you should normally see AntWeb as a researcher sees it") --%>
<% boolean canEditDesc = false;
   String editField = "none";
   request.setAttribute("awEditOnlyIf", LoginMgr.isCurator(request) || LoginMgr.isAdmin(request));
   request.setAttribute("awEditStrip", "The editing tools you have for this image are shown."); %>
<%@ include file="/common/editToggle.jsp" %>
<% if (LoginMgr.isCurator(request)) { %>
    <div id="overview_data" class="plain aw_edit_only">
 
<br>
<h3>Curator Information:</h3>
<ul>
<li><b>Images Directory:</b></li>
<li><a href='<%= AntwebProps.getDomainApp() %>/images/<%= specimen.getCode() %>'>/images/<%= specimen.getCode() %></a></li>
</ul>
<ul>
<% if (theImage.getUploadId() > 0) { %>
<li><b>Upload Report:</b></li>
<li><a href='<%= AntwebProps.getDomainApp() %>/imageUploadReport.do?id=<%= theImage.getUploadId() %>'><%= theImage.getUploadId() %></a></li>
</ul>
<% } %>

<ul>
    </div>
<div class="clear"></div>
<% } %>

   
<% if (LoginMgr.isAdmin(request)) { %>
    <div id="overview_data" class="plain aw_edit_only">
 
<br>
<h3>Admin Information:</h3>
<ul>
<li><b>Description:</b></li>
<li><%= theImage.getDescription() %></li>
</ul>
<ul>

<li><b>Artist:</b></li>
<li><%= theImage.getArtist() %></li>
</ul>
<ul>

<li><b>image:</b></li>
<li><%= theImage %></li>
</ul>

<ul>
<li><b>EXIF data:</b></li>
<li class="exif_data">
<p class="exif_note">EXIF is information the camera and imaging software store inside the image file:
camera and lens, exposure (shutter speed, aperture, ISO), the date the photo was taken, the software used,
and often the photographer and copyright. It is read from the high resolution file each time this page
is shown. Camera maker's notes and the embedded thumbnail are binary data and are not shown.</p>
<% if (exif == null || !exif.isFound()) { %>
  <p>The image file could not be read.</p>
<% } else if (exif.getRows().isEmpty()) { %>
  <p>This image has no EXIF data.</p>
<% } else { %>
  <table class="exif_table" style="border-collapse:collapse">
  <% for (ExifText.Row row : exif.getRows()) { %>
    <tr><td style="padding:2px 12px 2px 0;vertical-align:top;white-space:nowrap"><%= Html.esc(row.label) %></td><td style="padding:2px 0"><%= Html.esc(row.value) %></td></tr>
  <% } %>
  </table>
<% } %>
</li>
</ul>

<ul>
<li><b>High Res Path:</b></li>
<li><%= theImage.getOrigUrl()  %></li>
</ul>

<ul>
<li><b>Orig File data:</b></li>
<li><%= theImage.getOrigFileData()  %></li>
<% if (true && AntwebProps.isDevMode()) { %> * <%= theImage.getOrigFileData() %> <% } %>

</ul>

<ul>
<li><b>High Res File data:</b></li>
<li><a href='<%= AntwebProps.getImgDomainApp() + theImage.getHighres() %>'><img width = 12 src='<%= AntwebProps.getDomainApp() %>/image/upRight.png'></a> <%= theImage.getHighResData()  %></li>
</ul>

<ul>
<li><b>Med Res File data:</b></li>
<li><a href='<%= AntwebProps.getImgDomainApp() + theImage.getMedres() %>'><img width = 12 src='<%= AntwebProps.getDomainApp() %>/image/upRight.png'></a> <%= theImage.getMedResData()  %></li>
</ul>

<ul>
<li><b>Low Res File data:</b></li>
<li><a href='<%= AntwebProps.getImgDomainApp() + theImage.getLowres() %>'><img width = 12 src='<%= AntwebProps.getDomainApp() %>/image/upRight.png'></a> <%= theImage.getLowResData()  %></li>
</ul>

<ul>
<li><b>Thumb Res File data:</b></li>
<li><a href='<%= AntwebProps.getImgDomainApp() + theImage.getThumbview() %>'><img width = 12 src='<%= AntwebProps.getDomainApp() %>/image/upRight.png'></a> <%= theImage.getThumbData()  %></li>
</ul>


    </div>
<div class="clear"></div>
<% }

   if (LoginMgr.isCurator(request)) {
     //A.log("execute() group:" + theImage.getGroup().getId());
     // Null-safe (2026-11-02): an image without a group, or a curator without one, gave the error page.
     if (LoginMgr.isAdmin(request) || (theImage.getGroup() != null && accessGroup != null && theImage.getGroup().getId() == accessGroup.getId())) { 
       // Delete is a curator tool: shown with "Edit page" (Brian Fisher 2026-12-29 18:13, D-745: "Retain the existing
       // permissions and require confirmation for deletion"); who may delete, and the question before it, are unchanged
     %>
<div class="aw_edit_only" id="image-delete">
<br><form method="POST" action="<%= AntwebProps.getDomainApp() %>/bigPicture.do" style="display:inline" onsubmit="return confirm('Delete this image? This cannot be undone.');"><%= org.calacademy.antweb.util.Csrf.field(request) %>
<input type="hidden" name="action" value="delete"><input type="hidden" name="code" value="<%= Html.escAttr(theImage.getCode()) %>"><input type="hidden" name="shot" value="<%= Html.escAttr(theImage.getShot()) %>"><input type="hidden" name="number" value="<%= theImage.getNumber() %>">
<b><input type="submit" value="Delete" style="font-size:13px;font-weight:600;padding:6px 14px;border:1px solid #b3261e;border-radius:6px;background:#fff;color:#b3261e;cursor:pointer"> this image (irreversible!)</b></form>
</div>

<%   }
   }           
              

  java.util.Calendar today = java.util.Calendar.getInstance();
  int year = today.get(java.util.Calendar.YEAR);
%>
<input id="for_print" type="text" value="Photo by <%= Html.escAttr(photographer) %> / From www.antweb.org">
<input id="for_web" type="text" value="Photo by <%= Html.escAttr(photographer) %> / URL: <%= Html.escAttr(HttpUtil.getFullJspTarget(request)) %>">
<input id="extra_copyright" type="text" value="Image Copyright &copy; AntWeb 2002 - <%= year %>.  Licensing: <%= Html.escAttr(org.calacademy.antweb.util.License.LINE) %>">
</div>
