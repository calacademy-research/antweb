<%-- The Tools bar of taxon pages, statically included by showBrowse-body.jsp, taxonPage-body.jsp and
     taxonChildImages.jsp (uses taxon, overview, util): Compare Images (getComparison.do), Map (mapComparison.do, not
     for species), Field Guide (fieldGuide.do, genus and subfamily), Download Data (getSpecimenList.do, when the
     taxon has a genus) and, for admins on a genus images.do page, Image Search. Docs: docs/flows/taxon-pages.md,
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
   // View images and Compare species (results tools plan, 18 Dec): the taxon as an Advanced Search within the page's
   // place or project. Each criterion value is URL-encoded; the whole href is attribute-escaped.
  // Only the place fields Advanced Search has (CompareImages.placeSearch): a region, subregion or museum page shows no
  // link rather than a world-wide search under its name.
  String tqWhere = org.calacademy.antweb.search.CompareImages.placeSearch(overview == null ? null : overview.getSearchCriteria());
  if (Utility.notBlank(taxon.getSubfamily()) && tqWhere != null) {
    StringBuilder tq = new StringBuilder("advancedSearch.do?searchMethod=advancedSearch&advanced=true&family=formicidae&resultRank=specimen");
    tq.append("&subfamilySearchType=equals&subfamily=").append(org.calacademy.antweb.util.Html.url(taxon.getSubfamily()));
    if (Utility.notBlank(taxon.getGenus())) tq.append("&genusSearchType=equals&genus=").append(org.calacademy.antweb.util.Html.url(taxon.getGenus()));
    if (Utility.notBlank(taxon.getSpecies())) tq.append("&speciesSearchType=equals&species=").append(org.calacademy.antweb.util.Html.url(taxon.getSpecies()));
    tq.append(tqWhere);
    String tqBase = AntwebProps.getDomainApp() + "/" + tq;
%>
            <div class="tool_label"><a id="taxon_view_images" rel="nofollow" href="<%= org.calacademy.antweb.util.Html.escAttr(tqBase + "&output=viewImages") %>">View images</a></div>
            <div class="tool_label"><a id="taxon_compare_species" rel="nofollow" href="<%= org.calacademy.antweb.util.Html.escAttr(tqBase + "&output=compareImages") %>">Compare species</a></div>
<% } %>
            <div class="tool_label"><a href="getComparison.do?<bean:write name="taxon" property="browserParams" /><%= coming_from %>">Compare Images</a></div>
<% // Not at family rank (2026-12-21): the family's subfamilies are not mapped on one page (it showed a heading and
   // nothing else); the family's Map tab offers each subfamily's map.
   if (!Rank.SPECIES.equals(taxon.getRank()) && !Rank.SUBSPECIES.equals(taxon.getRank()) && !Rank.FAMILY.equals(taxon.getRank())) { %>
            <div class="tool_label"><a href="mapComparison.do?<bean:write name="taxon" property="browserParams" /><%= coming_from %>">Map <bean:write name="taxon" property="nextRank"/></a></div>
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
      String fieldGuideUrl = AntwebProps.getDomainApp() + "/fieldGuide.do";
%>
            <div class="tool_label"><a href="<%= fieldGuideUrl %>?<%= fieldGuideParams %><%= overview.getParams() %>&rank=<%= org.calacademy.antweb.util.Html.escAttr(org.calacademy.antweb.util.Html.url(ptRank)) %><%= coming_from %>">Create Field Guide</a></div>
<% } %>
<% if (Utility.notBlank(taxon.getGenus())) { %>
            <div class="tool_label"><span id="download_data" onclick="loadTabData('<%= util.getDomainApp() %>', 'getSpecimenList.do?<%= org.calacademy.antweb.util.Html.escAttr(org.calacademy.antweb.util.Html.js(overview.getParams())) %>&taxonName=<%= org.calacademy.antweb.util.Html.escAttr(org.calacademy.antweb.util.Html.js(taxon.getTaxonName())) %>'); return false;">Download Data</span></div>
<% }

  if (LoginMgr.isAdmin(request)) {
    //A.log("pageToolLinks.jsp target:" + HttpUtil.getTarget(request));
    if (Rank.GENUS.equals(taxon.getRank()) && HttpUtil.getTarget(request).contains("images.do")) { 
      String overviewCriteria = "&" + overview.getSearchCriteria();
      if (!overviewCriteria.contains("museum=") || (!overviewCriteria.contains("project=") || overviewCriteria.contains("project=allantwebants"))) {
        String imageSearchUrl = AntwebProps.getDomainApp() + "/advancedSearch.do?searchMethod=advancedSearch&advanced=true"
          + "&subfamilySearchType=equals&subfamily=" + taxon.getSubfamily() 
          + "&genusSearchType=equals&genus=" + taxon.getGenus()
          + "&images=on&resultRank=specimen"
          + overviewCriteria;
   %> <div class="tool_label"><a target="_blank" rel="nofollow" href="<%= imageSearchUrl %>">Image Search</a></div> <%
      }
      A.log("pageToolLinks.jsp overview:" + overviewCriteria);     
    }
  }

   } // !ptNoTools
 %>
            <div class="clear"></div>
        </div>
        <div class="clear"></div>
