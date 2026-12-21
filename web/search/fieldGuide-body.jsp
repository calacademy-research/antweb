<%-- Body of a field guide (fieldGuide.do, fieldGuideResults.do): the request attribute fieldGuide (FieldGuide) with
     its title, the taxon's heading and tabs when it is of one taxon's children, then per taxon its head and profile
     images, a small map (maps/googleMapInclude.jsp) and the Specimen Habitat Summary; orderBy= sorts the taxa.
     Read-only. Docs: docs/flows/places.md. Tests: tests/e2e/test_field_guide_compare.py. --%><%@ page language="java" %>
<%@ page errorPage = "/error.jsp" %>
<%@ taglib uri="/WEB-INF/struts-bean.tld" prefix="bean" %>
<%@ taglib uri="/WEB-INF/struts-html.tld" prefix="html" %>
<%@ taglib uri="/WEB-INF/struts-logic.tld" prefix="logic" %>

<%@ page import="java.util.*" %>

<%@ page import = "org.calacademy.antweb.util.AntwebProps" %>
<%@ page import="org.calacademy.antweb.Utility" %>
<%@ page import="org.calacademy.antweb.util.*" %>
<%@ page import="org.calacademy.antweb.search.*" %>
<%@ page import="org.calacademy.antweb.search.FieldGuide" %>
<%@ page import="org.calacademy.antweb.*" %>
<%@ page import="org.calacademy.antweb.Formatter" %>

<jsp:useBean id="specimen" scope="session" class="org.calacademy.antweb.Specimen" />
<%-- No jsp:setProperty property="*" here (2026-10-29): the action fills the bean; request values must not overwrite it. --%>

<%
   if (AntwebProps.isDevMode()) {
     if (org.calacademy.antweb.util.HttpUtil.isStaticCallCheck(request, out)) return;
   }
   Overview overview = OverviewMgr.getOverview(request); 
    
   Utility fg_util = new Utility(); 

   FieldGuide fieldGuide = (FieldGuide) request.getAttribute("fieldGuide");

   if (fieldGuide == null) {
       AntwebUtil.log("fieldGuide-body.jsp fieldGuide is null for request:" + HttpUtil.getRequestInfo(request));     
       return;
   }  
   Taxon taxon = fieldGuide.getShowTaxon();
   if (taxon == null) taxon = new DummyTaxon();

   // Escaped: a field guide of search results is titled with the search's own values.
   String fgTitle = Html.esc(fieldGuide.getTitle()); // Sometimes this is null.  After a server restart.  Why?   

   String requestUri = HttpUtil.getQueryString(request);
   boolean from_search = false;
   String search_title = "";
   if (requestUri == null) requestUri = "";
   // The field guide of a search from its address (SearchAction.doFieldGuide, 2026-12-21): "Field guide"; of ticked
   // species, it says so. The field guide of rows posted from a result list (fieldGuideResults.do) keeps its title.
   boolean fgOfSearch = request.getAttribute("fieldGuideOfSearch") != null;
   if (fgOfSearch) {
       from_search = true;
       search_title = request.getAttribute("fieldGuideTicked") != null ? "Field guide of the ticked species" : "Field guide";
   } else if ("".equals(requestUri)) {
       from_search = true;
       search_title = "Field Guide of Selected Results";
   }
   boolean region_fg = false;
   if (!from_search && !requestUri.contains("pr=") && requestUri.contains("rank")) {
       region_fg = true;
   }
   String dagger = "";
   if (taxon.getIsFossil()) dagger = "&dagger;";
   org.calacademy.antweb.Map map_link = taxon.getMap();
   String taxon_object = "taxonName";
   String taxon_objectName = taxon.getTaxonName();
   String rank = request.getParameter("rank");

   if (from_search) {
%>
<div id="page_contents">
  <h1><%= search_title %></h1>
<%@ include file="/search/compareImagesLink.jsp" %>
<%@ include file="/search/listNotFound.jsp" %>
<% if (request.getAttribute("searchEmptyNote") != null) { %>
<%@ include file="/search/searchNoResults.jsp" %>
<% } %>
<% if (request.getAttribute("fieldGuideNote") != null) { %>
  <p id="field_guide_note" class="search_list_not_found" style="clear:both; margin:8px 0; padding:6px 10px; border-left:4px solid #c8a200; background:#fff8dc;"><%= Html.esc((String) request.getAttribute("fieldGuideNote")) %></p>
<% } %>
  <div class="clear"></div>
  <div class="page_divider"></div>
</div>
<!-- /div -->
<%
   } else if (region_fg) {
%>
<div id="page_contents">
  <h1>Field Guide <%= fgTitle %></h1>
  <span class="right"><b><a href="#" onclick="history.back(); return false;">Back</a></b></span>
  <div class="clear"></div>
  <div class="page_divider"></div>
</div>

<%
   } else {
%>
    <div id="page_contents">
    <% if (taxon.getRank() != null) { %>
      <h1>
      <%= new Formatter().capitalizeFirstLetter(taxon.getRank()) %>: <%= dagger %><%= Html.esc(taxon.getPrettyName()) %>
      <% if (taxon.getIsValid()) { %>
        <img src="<%= AntwebProps.getDomainApp() %>/image/valid_name.png" border="0" title="Valid Name">
      <% } %>
      </h1>
    <% } %>

    <%  if (AntwebProps.isDevMode()) AntwebUtil.log("fieldGuide-body.jsp rank:" + taxon.getRank() + " from_search:" + from_search + " region_fg:" + region_fg);

        String link_params = "";

        String taxonRank = taxon.getRank();
        if (Rank.SUBFAMILY.equals(taxonRank)) {
            link_params = "subfamily=" + Html.url(taxon.getSubfamily()) + "&name=" + Html.url(taxon.getSubfamily()) + "&rank=subfamily&" + overview.getParams();
        } else if (Rank.GENUS.equals(taxonRank)) {
            link_params = "subfamily=" + Html.url(taxon.getSubfamily()) + "&genus=" + Html.url(taxon.getGenus()) + "&name=" + Html.url(taxon.getGenus()) + "&rank=genus&" + overview.getParams();
        } else if (Rank.SPECIES.equals(taxonRank)) {
            link_params = "subfamily=" + Html.url(taxon.getSubfamily()) + "&genus=" + Html.url(taxon.getGenus()) + "&name=" + Html.url(taxon.getName()) + "&rank=species&" + overview.getParams();
        } else if (Rank.SPECIMEN.equals(taxonRank)) {
            link_params = "name=" + Html.url(specimen.getName() == null ? "" : specimen.getName().toLowerCase());
        } else {
            link_params = "name=" + Html.url(taxon.getName()) + "&rank=" + Html.url(taxon.getRank()) + "&" + overview.getParams();
        }
    %>

        <div class="links">
            <ul>
                <li><a class="clean_url overview" href="<%= AntwebProps.getDomainApp() %>/description.do?<%= Html.escAttr(link_params) %>">Overview</a></li>
                <% String fgListName = Rank.getNextPluralRank(taxonRank);  // the taxon shown: fieldGuide.do often has no rank= (it printed "null") %>
                <% if (fgListName != null) { %><li><a class="clean_url list" href="<%= AntwebProps.getDomainApp() %>/browse.do?<%= Html.escAttr(link_params) %>"><%= fgListName %></a></li><% } %>
                <li><a class="clean_url images" href="<%= AntwebProps.getDomainApp() %>/images.do?<%= Html.escAttr(link_params) %>">Images</a></li>
            </ul>
        </div>

        <%@ include file="/common/viewInAntCat.jsp" %>

        <div class="clear"></div>
        <!-- /div -->

    <%@ include file="/common/taxonomicHierarchy.jsp" %>

        <div id="totals_and_tools_container">
            <div id="totals_and_tools">
                <h2>Field Guide <%= fgTitle %></h2>
                <div id="thumb_toggle">
                    <a href="<%= Html.escAttr(request.getHeader("Referer")) %>">Back to <%= new Formatter().capitalizeFirstLetter(taxon.getRank()) %>
                        <%= taxon.getTaxonNameDisplay() %>
                    </a>
                </div>
            <div class="clear"></div>
            </div>
        </div>
        <div class="clear"></div>
    </div>
<%
   }
%>
<div id="page_data">
<%-- 2026-12-21 (reviews): the map and the habitat summary of each taxon are of all its AntWeb specimens, wherever
     collected; the page says so once. Printing: no site header, menus, footer or map controls, and a taxon's block
     is not cut by a page break. --%>
<%
   String fgPlace = overview == null || PlaceTaxonNotes.isAllOfAntWeb(overview) ? null : PlaceTaxonNotes.placeName(overview);
   if (fgPlace != null && !from_search) {
%>
<%   if (overview instanceof org.calacademy.antweb.geolocale.Bioregion) {   // its maps show the bioregion's specimens (Map.setPoints) %>
   <p id="fg_scope_note" class="fg_scope_note">Habitat summaries use all AntWeb specimens of each species, not only those from <%= Html.esc(fgPlace) %>.</p>
<%   } else if (overview instanceof Project || overview instanceof Museum) {   // a list or a collection, not a place of collection %>
   <p id="fg_scope_note" class="fg_scope_note">Maps and habitat summaries use all AntWeb specimens of each species.</p>
<%   } else { %>
   <p id="fg_scope_note" class="fg_scope_note">Maps and habitat summaries use all AntWeb specimens of each species, not only those from <%= Html.esc(fgPlace) %>.</p>
<%   } %>
<% } %>
<style>
.fg_scope_note { margin: 6px 0 10px; color: #555; }
.fg_taxon { clear: both; }
@media print {
  #masthead, #navigation, #subnavigation, #site_footer, #ftue_container, #aw_menu_toggle, #fb_open,
  #page_contents .links, #page_contents .right, #thumb_toggle, #for_print, #for_web,
  .leaflet-control-container, .leaflet-control { display: none !important; }
  #contents, #page_data { width: auto; margin: 0; padding: 0; }
  .fg_taxon { break-inside: avoid; page-break-inside: avoid; }
  .fg_taxon h3 { break-after: avoid; page-break-after: avoid; }
  .fg_taxon .slide, .fg_taxon .small_map { -webkit-print-color-adjust: exact; print-color-adjust: exact; }
}
</style>

   <%@include file="/maps/googleMapPreInclude.jsp" %>  

<% 
   // To avoid ConcurrentModificationException
   Taxon[] fieldGuideTaxaArray = fieldGuide.getTaxaArray();

   Integer fieldGuideTaxaHashCode = (Integer) request.getAttribute("fieldGuideTaxaHashCode");
   if ((fieldGuideTaxaHashCode != null) && (!fieldGuideTaxaHashCode.equals(fieldGuide.getTaxa().hashCode()))) {
      /* 
         This is a known issue.  It happens on the first request of a field guide after server starts.
         Very strange.  FieldGuide objectId is consistent, but the taxa within are different.  HashCode has changed and set is empty.
         Subsequent call usually seems to work fine.  This could be related to ConcurrentModificationExceptions which
         occasionally happen on subsequent calls.
      */
      //AntwebUtil.log("fieldGuide-body.jsp Incorrect fieldGuide taxa.  size:" + fieldGuideTaxaArray.size() + " request:" + request + " fieldGuide:" + fieldGuide + " theTaxa:" + fieldGuide.getTaxa() + " hashCode:" + fieldGuideTaxaArray.hashCode());
 %>
      <h2><Font color=red>Apologies, known issue - please attempt Reload!</font></h2>
 <%  
   }

    ArrayList<Taxon> fieldGuideArrayList = new ArrayList(Arrays.asList(fieldGuideTaxaArray));

    String orderBy = (String) request.getParameter("orderBy");
    if (orderBy != null) {
      A.log("fieldGuide-body.jsp sorting...");
      Taxon.sortTaxa(orderBy, fieldGuideArrayList);
    }

    int i = 0;
    for (Taxon fgTaxon : fieldGuideArrayList) {
        ++i;
        if (fgTaxon == null) {
           AntwebUtil.log("fieldGuide-body.jsp no taxon");
           return;
        }

     %>
        <div class="clear"></div>
        <div class="fg_taxon">
        <div class="page_spacer"></div>
        <h3><%= (new Formatter()).capitalizeFirstLetter(fgTaxon.getRank()) %>: <a href="<%= AntwebProps.getDomainApp() %>/description.do?taxonName=<%= Html.escAttr(Html.url(fgTaxon.getTaxonName())) %>"><%= Html.esc(fgTaxon.getPrettyName()) %></a></h3>
    <%
        //if (AntwebProps.isDevMode()) if (map.getGoogleMapFunction() == null) AntwebUtil.log("fieldGuide-body.jsp taxonName:" + fgTaxon.getTaxonName());

        String object = "thirds"; // "taxon";
        String objectName = fgTaxon.getTaxonName();

    //if (AntwebProps.isDevMode()) AntwebUtil.log("fieldGuide-body.jsp taxon:" + fgTaxon.getTaxonName() + " images:" + fgTaxon.getImages());

        if (fgTaxon.getImages() == null) {
           //if (AntwebProps.isDevMode()) AntwebUtil.log("fieldGuide-body.jsp no taxon images for taxon:" + fgTaxon.getTaxonName() );
        } else {
            String shot = "h";
            SpecimenImage image = (org.calacademy.antweb.SpecimenImage) fgTaxon.getImages().get(shot);
            if (image != null) {
    %>
                <div class="slide thirds first" style="background-image:url('<%= AntwebProps.getImgDomainApp() %><%= image.getThumbview() %>');">
                <div class="hover thirds" onclick="window.location='<%= AntwebProps.getDomainApp() %>/bigPicture.do?name=<%= Html.escAttr(Html.js(Html.url(image.getCode()))) %>&shot=<%= shot %>&number=1';"></div>
                </div>
    <%      } else {
                //if (AntwebProps.isDevMode()) AntwebUtil.log("info" ,"fieldGuide-body.jsp image null for taxon:" + taxon.getTaxonName() + " shot:" + shot);
            }
            shot = "p";
            image = (org.calacademy.antweb.SpecimenImage) fgTaxon.getImages().get(shot);
            if (image != null) {
    %>
                <div class="slide thirds" style="background-image:url('<%= AntwebProps.getImgDomainApp() %><%= image.getThumbview() %>');">
                <div class="hover thirds" onclick="window.location='<%= AntwebProps.getDomainApp() %>/bigPicture.do?name=<%= Html.escAttr(Html.js(Html.url(image.getCode()))) %>&shot=<%= shot %>&number=1';"></div>
                </div>
    <%      }
        }

        org.calacademy.antweb.Map map = fgTaxon.getMap();
        if (map != null) {
            String mapType = "FieldGuide";
            %>
            <div class="small_map">

            <%@include file="/maps/googleMapInclude.jsp" %>
            </div>
            <%
        }

        if (fgTaxon.hasSpecimenDataSummary()) {  %>
            <div class="clear"></div>
            <div class="fg_data_summary">
            <h4>Specimen Habitat Summary</h4>
            <p><%= fgTaxon.getSpecimenDataSummary(10) %>
            </div>
     <% } %>
        <div class="clear"></div>
        </div><%-- fg_taxon --%>

<%  } // for each taxon %>

</div><%-- closes the page body's container, left open until 2026-12-08 --%>
