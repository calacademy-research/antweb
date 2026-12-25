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
   // The field guide of a search from its address (SearchAction.doFieldGuide, 2026-12-21): always "Field guide" (the
   // notice of the tool bar says when it is of ticked names, wording review 22 Dec 2026). The field guide of rows posted from a result list (fieldGuideResults.do) keeps its title.
   boolean fgOfSearch = request.getAttribute("fieldGuideOfSearch") != null;
   if (fgOfSearch) {
       from_search = true;
       search_title = "Field guide";
   } else if ("".equals(requestUri)) {
       from_search = true;
       // "selected results" only where rows were ticked (FieldGuideResultsAction, 2026-12-21)
       search_title = Boolean.TRUE.equals(request.getAttribute("fieldGuideOfSelection")) ? "Field guide of selected results" : "Field guide";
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
<%-- The top part every result view shares (search/resultTop.jsp, 22 Dec 2026): heading, Searched line with Feedback,
     the notice of ticked names, the tools. Then the count line and the guide's options, its row of controls. --%>
<%
   String rtHeading = search_title;
   // a search with no specimens at all has no tools and no options, as every other view (final review, 24 Dec 2026)
   boolean fgNoSpecimens = request.getAttribute("resultNoSpecimens") != null;
   boolean rtTools = !fgNoSpecimens;
%>
<%@ include file="/search/resultTop.jsp" %>
<%-- The guide's options (Brian Fisher, 2026-12-22), one row under the tool bar: Names, Only species with images,
     Caste. Links: the choice is a parameter of the address (FieldGuideOptions: fgNames, fgImaged, fgCaste; a default
     writes nothing: Valid names since 22 Dec 2026, All names writes fgNames=all) and each link keeps the other choices; the tool bar's other views drop them (SearchLinks). The
     look is the switch of View images and of a place's Images tab (.fourth_switch, common/smallMap.css). Only the
     field guide of a search run from its address has them (fieldGuide.do, of a taxon or a place, does not). --%>
<%
   FieldGuideOptions fgOptions = fgOfSearch && request.getAttribute("fieldGuideOptions") instanceof FieldGuideOptions ? (FieldGuideOptions) request.getAttribute("fieldGuideOptions") : null;
   if (fgOptions != null && request.getAttribute("fieldGuideFailed") == null && !fgNoSpecimens) {
       String fgQuery = HttpUtil.getQueryStringNoQuestionMark(request);
       String fgHere = AntwebProps.getDomainApp() + "/advancedSearch.do?";
       String fgOn = " aria-current=\"true\"";
%>
<link rel="stylesheet" type="text/css" href="<%= AntwebProps.getDomainApp() %><%= org.calacademy.antweb.util.Asset.url(application, "/common/smallMap.css") %>">
<%-- the count line (22 Dec 2026): what the guide shows after its own choices, "10 valid species of 27 species", and as
     plain text on the same line how to see the names left out (ResultCounts.fieldGuide, fieldGuideHint) --%>
<%     if (request.getAttribute("fieldGuideCounts") != null) { %>
<div class="result_count_row"><p id="fg_counts" class="result_count"><%= Html.esc((String) request.getAttribute("fieldGuideCounts")) %><% if (request.getAttribute("fieldGuideHint") != null) { %> &nbsp; <span id="fg_hint" style="font-weight:normal;"><%= Html.esc((String) request.getAttribute("fieldGuideHint")) %></span><% } %></p></div>
<%     } %>
<div id="fg_options" class="result_controls">
  <span id="fg_names" role="group" aria-label="<%= FieldGuideOptions.NAMES_LABEL %>"><span class="view-switch-label"><%= FieldGuideOptions.NAMES_LABEL %> <a id="fg_names_help" href="<%= AntwebProps.getDomainApp() %>/statusDisplayPage.do" target="new" title="What the name statuses (valid, morphospecies, indet ...) mean">?</a>:</span><span class="fourth_switch"><a id="fg_names_valid" rel="nofollow"<%= fgOptions.validOnly ? fgOn : "" %> title="<%= Html.escAttr(FieldGuideOptions.VALID_TITLE) %>" href="<%= Html.escAttr(fgHere + fgOptions.names(true).query(fgQuery)) %>"><%= FieldGuideOptions.VALID_LABEL %></a><a id="fg_names_all" rel="nofollow"<%= fgOptions.validOnly ? "" : fgOn %> title="<%= Html.escAttr(FieldGuideOptions.ALL_NAMES_TITLE) %>" href="<%= Html.escAttr(fgHere + fgOptions.names(false).query(fgQuery)) %>"><%= FieldGuideOptions.ALL_NAMES_LABEL %></a></span></span>
  <span id="fg_images"><span class="fourth_switch"><a id="fg_imaged" rel="nofollow" role="button" aria-pressed="<%= fgOptions.imagedOnly %>"<%= fgOptions.imagedOnly ? fgOn : "" %> title="<%= Html.escAttr(FieldGuideOptions.IMAGED_TITLE) %>" href="<%= Html.escAttr(fgHere + fgOptions.imaged(!fgOptions.imagedOnly).query(fgQuery)) %>"><%= FieldGuideOptions.IMAGED_LABEL %></a></span></span>
  <span id="fg_caste" role="group" aria-label="<%= FieldGuideOptions.CASTE_LABEL %>"><span class="view-switch-label"><%= FieldGuideOptions.CASTE_LABEL %>:</span><span class="fourth_switch"><% for (String fgCaste : FieldGuideOptions.CASTES) { %><a id="fg_caste_<%= fgCaste %>" rel="nofollow"<%= fgCaste.equals(fgOptions.caste) ? fgOn : "" %> title="The picture of each species: its <%= fgCaste %> (the specimen a curator picked, else the one AntWeb suggests)" href="<%= Html.escAttr(fgHere + fgOptions.caste(fgCaste).query(fgQuery)) %>"><%= FieldGuideOptions.casteLabel(fgCaste) %></a><% } %></span></span>
</div>
<% } %>
<%@ include file="/search/listNotFound.jsp" %>
<% if (request.getAttribute("searchEmptyNote") != null) { %>
<%@ include file="/search/searchNoResults.jsp" %>
<% } %>
<% if (request.getAttribute("fieldGuideFailed") != null) { %>
  <p id="field_guide_failed" class="search_list_not_found" style="clear:both; margin:8px 0; padding:6px 10px; border-left:4px solid #b00020; background:#fdecea;"><%= Html.esc((String) request.getAttribute("fieldGuideFailed")) %></p>
<% } %>
<% if (request.getAttribute("fieldGuideNote") != null) { %>
  <p id="field_guide_note" class="search_list_not_found" style="clear:both; margin:8px 0; padding:6px 10px; border-left:4px solid #c8a200; background:#fff8dc;"><%= Html.esc((String) request.getAttribute("fieldGuideNote")) %></p>
<% } %>
  <div class="clear"></div>
<%-- the divider line only where the page has no top part of a search (rows posted to fieldGuideResults.do) --%>
<% if (!fgOfSearch) { %>  <div class="page_divider"></div>
<% } %>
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
    <%-- The title and tabs of the taxon's other pages (2026-12-21: this page had a header of its own, without Map). --%>
    <%@ include file="/common/taxonTitle.jsp" %>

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

    <%  String taxonTab = "";
        String taxonTabParams = link_params; %>
    <%@ include file="/common/taxonTabs.jsp" %>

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
<%-- a visitor without a login gets the first 200, and the page says so (util.VisitorLimits, 2026-12-22) --%>
<%@ include file="/common/visitorLimitNote.jsp" %>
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
/* a species without an image of the caste chosen: the look of Compare images' note (.ci_other_caste) */
.fg_other_caste { clear: both; color:#555; background:#fff8dc; border-left:4px solid #c8a200; padding:4px 8px; margin:0 0 4px; font-size:12px; }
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
        <div class="fg_taxon" data-photos="<%= FieldGuideResultsAction.shotsShown(fgTaxon).size() %>">
        <div class="page_spacer"></div>
        <h3><%= (new Formatter()).capitalizeFirstLetter(fgTaxon.getRank()) %>: <a href="<%= AntwebProps.getDomainApp() %>/description.do?taxonName=<%= Html.escAttr(Html.url(fgTaxon.getTaxonName())) %>"><%= Html.esc(fgTaxon.getPrettyName()) %></a></h3>
    <%
        //if (AntwebProps.isDevMode()) if (map.getGoogleMapFunction() == null) AntwebUtil.log("fieldGuide-body.jsp taxonName:" + fgTaxon.getTaxonName());

        String object = "thirds"; // "taxon";
        String objectName = fgTaxon.getTaxonName();

    //if (AntwebProps.isDevMode()) AntwebUtil.log("fieldGuide-body.jsp taxon:" + fgTaxon.getTaxonName() + " images:" + fgTaxon.getImages());

        // Head and profile; dorsal or ventral only when the specimen has neither (FieldGuideResultsAction.shotsShown).
        // A species without an image of the caste chosen shows another and says which (2026-12-22, fieldGuideCasteNotes).
        Object fgCasteNotes = request.getAttribute("fieldGuideCasteNotes");
        Object fgCasteNote = fgCasteNotes instanceof java.util.Map ? ((java.util.Map) fgCasteNotes).get(fgTaxon.getTaxonName()) : null;
        if (fgCasteNote != null) {
    %>
        <p class="fg_other_caste"><%= Html.esc((String) fgCasteNote) %></p>
    <%  }
        boolean fgFirstShot = true;
        for (String shot : FieldGuideResultsAction.shotsShown(fgTaxon)) {
            SpecimenImage image = (org.calacademy.antweb.SpecimenImage) fgTaxon.getImages().get(shot);
    %>
                <div class="slide thirds<%= fgFirstShot ? " first" : "" %>" style="background-image:url('<%= AntwebProps.getImgDomainApp() %><%= image.getThumbview() %>');">
                <div class="hover thirds" onclick="window.location='<%= AntwebProps.getDomainApp() %>/bigPicture.do?name=<%= Html.escAttr(Html.js(Html.url(image.getCode()))) %>&shot=<%= shot %>&number=1';"></div>
                </div>
    <%      fgFirstShot = false;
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
