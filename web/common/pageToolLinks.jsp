<%-- The Tools bar of taxon pages, statically included by showBrowse-body.jsp, taxonPage-body.jsp and
     taxonChildImages.jsp (uses taxon, overview, util). One set of names (2026-12-21): View images and Compare side by
     side (the new tools: an Advanced Search of the taxon in the page's place; Compare from genus rank down), Overview
     of all species / genera (the old Compare Images, getComparison.do), Maps by species / genus (the old
     mapComparison.do; not for species and not for the family), Field guide (fieldGuide.do, genus and subfamily),
     Download (getSpecimenList.do, when the taxon has a genus; a visitor: a link to the log-in page). Image Search,
     an administrators' button that listed every specimen, was removed on 2026-12-26 (D-712). No tools for an old name with no specimens. Docs: docs/flows/taxon-pages.md,
     docs/guides/downloads.md. --%> <!-- pageToolLinks.jsp -->
<%
  String coming_from = null;
  if (request.getRequestURI().contains("showBrowse.jsp")) {
      coming_from = "&pr=b";
  } else if (request.getRequestURI().contains("specimenImages.jsp")) {
      coming_from = "&pr=i";
  } else if (request.getRequestURI().contains("imagePage.jsp")) {
      coming_from = "&pr=i";
  } else if (request.getRequestURI().contains("taxonPage.jsp")) {
      coming_from = "&pr=d";
  } else {
      coming_from = "";
  }
%>
        <div class="clear"></div>
        <div id="tools">
<% // An old name with no specimens of its own (a synonym reached from search) has nothing to view, compare, map or
   // download: no tools (2026-12-21). TaxonPages.hidesImageTools.
   boolean ptNoTools = org.calacademy.antweb.TaxonPages.hidesImageTools(org.calacademy.antweb.TaxonPages.nameKind(taxon),
       taxon.getTaxonSet() == null ? 0 : taxon.getTaxonSet().getSpecimenCount());
   if (!ptNoTools) {
   // View images and Compare images (results tools plan, 18 Dec): the taxon as an Advanced Search within the page's
   // place or project. Each criterion value is URL-encoded; the whole href is attribute-escaped.
  // Only the place fields Advanced Search has (CompareImages.placeSearch): a region, subregion or museum page shows no
  // link rather than a world-wide search under its name.
  String ptSpeciesGuide = null;   // the field guide of a genus' species, below
  String tqWhere = org.calacademy.antweb.search.CompareImages.placeSearch(overview == null ? null : overview.getSearchCriteria());
  if (Utility.notBlank(taxon.getSubfamily()) && tqWhere != null) {
    StringBuilder tq = new StringBuilder("advancedSearch.do?searchMethod=advancedSearch&advanced=true&family=formicidae&resultRank=specimen");
    tq.append("&subfamilySearchType=equals&subfamily=").append(org.calacademy.antweb.util.Html.url(taxon.getSubfamily()));
    if (Utility.notBlank(taxon.getGenus())) tq.append("&genusSearchType=equals&genus=").append(org.calacademy.antweb.util.Html.url(taxon.getGenus()));
    if (Utility.notBlank(taxon.getSpecies())) tq.append("&speciesSearchType=equals&species=").append(org.calacademy.antweb.util.Html.url(taxon.getSpecies()));
    tq.append(tqWhere);
    // red-flagged specimens stay out of the lists and counts these links lead to (D-571): without the option a search
    // lists them (27 Dec 2026: the Specimens tab after View images of Eburopone had one the genus page does not count)
    tq.append("&redFlagOption=").append(org.calacademy.antweb.search.FieldValues.FORM_RED_FLAG);
    String tqTarget = HttpUtil.getTarget(request);
    boolean tqTabHasNames = tqTarget != null && (tqTarget.contains("/images.do") || tqTarget.contains("/browse.do")) && !Rank.SPECIES.equals(taxon.getRank()) && !Rank.SUBSPECIES.equals(taxon.getRank());
    String tqBase = AntwebProps.getDomainApp() + "/" + tq;
    // the caste chosen on this page goes along to View images (D-699)
    String tqCasteChoice = org.calacademy.antweb.search.CompareImages.casteChoiceOfPage(org.calacademy.antweb.Caste.getCaste(request));
    // from an Images page its address goes along, so the result has a link back to it (SearchLinks.imagesPage, 27 Dec 2026)
    String tqImagesPage = org.calacademy.antweb.search.SearchLinks.imagesPageParam(HttpUtil.getTarget(request));
    // the choice of the page's switch Names goes along (D-715); the Overview and Map tabs have no such switch
    String tqNames = tqTabHasNames ? org.calacademy.antweb.search.CompareImages.namesParam(taxon.getStatusSetStr()) : "";
    if (Rank.GENUS.equals(taxon.getRank())) ptSpeciesGuide = tqBase + "&output=fieldGuide" + tqNames + tqImagesPage;
    String tqCaste = tqCasteChoice == null ? "" : "&" + org.calacademy.antweb.search.CompareImages.VIEW_CASTE + "=" + tqCasteChoice;
%>
            <div class="tool_label"><a id="taxon_view_images" rel="nofollow" href="<%= org.calacademy.antweb.util.Html.escAttr(tqBase + "&output=viewImages" + tqCaste + tqNames + tqImagesPage) %>">View images</a></div>
<%   // Compare images (the link said "Compare side by side" until 2026-12-21: one name everywhere) lists every species of the taxon to choose from: from genus rank down (2026-12-21: a
     // subfamily listed thousands, 9,635 checkboxes on Myrmicinae). TaxonPages.offersCompareSideBySide.
     if (org.calacademy.antweb.TaxonPages.offersCompareSideBySide(taxon.getRank())) { %>
            <div class="tool_label"><a id="taxon_compare_species" rel="nofollow" href="<%= org.calacademy.antweb.util.Html.escAttr(tqBase + "&output=compareImages" + tqNames + tqImagesPage) %>">Compare images</a></div>
<%   }
   } %>
<%-- "Overview of all species / genera / specimens" opens the Images tab of the taxon (Brian Fisher, 29 Dec 2026,
     D-739): the old page behind it (getComparison.do, the old Compare Images) showed the same four pictures without
     the choices Names, Caste, Shot and Fourth image. Maps by species (was Map Species) is still the old tool. --%>
            <div class="tool_label"><a id="taxon_overview_of_all" href="images.do?<bean:write name="taxon" property="browserParams" />"><%= org.calacademy.antweb.TaxonPages.overviewOfAllLabel(taxon.getNextRank()) %></a></div>
<% // Not at family rank (2026-12-21): the family's subfamilies are not mapped on one page (it showed a heading and
   // nothing else); the family's Map tab offers each subfamily's map.
   if (!Rank.SPECIES.equals(taxon.getRank()) && !Rank.SUBSPECIES.equals(taxon.getRank()) && !Rank.FAMILY.equals(taxon.getRank())) { %>
            <div class="tool_label"><a id="taxon_maps_by" href="mapComparison.do?<bean:write name="taxon" property="browserParams" /><%= coming_from %>"><%= org.calacademy.antweb.TaxonPages.mapsByLabel(taxon.getNextRank()) %></a></div>
<% }

      //if (AntwebProps.isDevMode()) AntwebUtil.log("pageToolLinks.jsp childrenHaveImages:" + taxon.getChildrenHaveImages()); 
      // + " childrenHaveImages(p):" + taxon.getChildrenHaveImages("p")); // + " childImagesCount:" + taxon.getChildImagesCount("p"));      

    String ptRank = request.getParameter("rank");

    if ((Rank.GENUS.equals(taxon.getRank())) || (Rank.SUBFAMILY.equals(taxon.getRank())) 
      // && taxon.getChildrenHaveImages()
      //&& (taxon.getChildImagesCount("p") > 1)
      ) {
      
     // There will only be a field guide option for genus and subfamily, and if there are more than a single item to be printed.
      String fieldGuideParams = "";
      if (taxon.getSubfamily() != null) {
        fieldGuideParams += "subfamily=" + taxon.getSubfamily()  + "&";
      }
      if (taxon.getGenus() != null) {
        fieldGuideParams += "genus=" + taxon.getGenus()  + "&";
      }
      if (taxon.getSpecies() != null) {
        fieldGuideParams += "species=" + taxon.getSpecies()  + "&";
      }
      // The species of a genus: the field guide of the search, with the names this page shows and the switch Names, as
      // View images and Compare images (27 Dec 2026, D-715: fieldGuide.do listed every name whatever the page's
      // choice). A subfamily keeps fieldGuide.do, its genera; so does a page whose place is no search criterion.
      String fieldGuideUrl = ptSpeciesGuide != null ? org.calacademy.antweb.util.Html.escAttr(ptSpeciesGuide)
          : AntwebProps.getDomainApp() + "/fieldGuide.do?" + fieldGuideParams + overview.getParams() + "&rank=" + org.calacademy.antweb.util.Html.escAttr(org.calacademy.antweb.util.Html.url(ptRank)) + coming_from;
%>
            <div class="tool_label"><a id="taxon_field_guide" href="<%= fieldGuideUrl %>" rel="nofollow">Field guide</a></div>
<% } %>
<% if (Utility.notBlank(taxon.getGenus())) { %>
<%   // The file needs a login (Brian Fisher, 23 Dec 2026; DownloadLogin). A visitor sees Download too: its title says
     // that a login is needed, and it leads to the log-in page, which says why and returns to this page (as the
     // header's Login link, common/loginPanel.jsp). A logged-in user: the box (data_download_overlay.jsp); when the
     // taxon has more specimens here than the file holds, the tool says so before the click
     // (VisitorLimits.downloadNote; the same line is in the box).
     Login ptDownloadLogin = LoginMgr.getAccessLogin(request);
     int ptDownloadCap = org.calacademy.antweb.util.DownloadLogin.cap(ptDownloadLogin);
     if (org.calacademy.antweb.util.DownloadLimits.needsLogin(ptDownloadCap)) {
       String ptLoginHref = org.calacademy.antweb.util.DownloadLogin.loginHref(util.getDomainApp(), HttpUtil.getTarget(request)); %>
            <div class="tool_label"><a id="download_data_login" rel="nofollow" href="<%= org.calacademy.antweb.util.Html.escAttr(ptLoginHref) %>" title="<%= org.calacademy.antweb.util.Html.escAttr(org.calacademy.antweb.util.DownloadLogin.TAXON_TITLE) %>">Download</a></div>
<%   } else {
     String ptDownloadNote = org.calacademy.antweb.util.VisitorLimits.downloadNote(org.calacademy.antweb.util.VisitorLimits.TAXON,
         taxon.getTaxonSet() == null ? 0 : taxon.getTaxonSet().getSpecimenCount(), ptDownloadCap);
     if (ptDownloadNote == null) ptDownloadNote = "A tab-delimited file of the specimens of this taxon"; %>
            <div class="tool_label"><span id="download_data" title="<%= org.calacademy.antweb.util.Html.escAttr(ptDownloadNote) %>" onclick="loadTabData('<%= util.getDomainApp() %>', 'getSpecimenList.do?<%= org.calacademy.antweb.util.Html.escAttr(org.calacademy.antweb.util.Html.js(overview.getParams())) %>&taxonName=<%= org.calacademy.antweb.util.Html.escAttr(org.calacademy.antweb.util.Html.js(taxon.getTaxonName())) %>'); return false;">Download</span></div>
<%   }
   }

   } // !ptNoTools
 %>
            <div class="clear"></div>
        </div>
        <div class="clear"></div>
