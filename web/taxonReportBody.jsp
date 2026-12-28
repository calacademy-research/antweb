<%-- The rows of a place's list of taxa, shared by taxonomicPage.do (taxonomicPage-body.jsp) and browse.do
     (taxonReport.jsp): sorts the children by orderBy (Taxon.sortTaxa), writes the sortable headings, one line per
     row, and the notes under the list (the asterisk counts, Images, specimens identified only to genus). Columns
     (Brian Fisher, 2026-11-02): Taxon name | Author date (narrow) | Species of a genus row in the view (number, or
     "&ndash;") or the row's counts | Not curated (genus rows, views Valid and Curated, countries, adm1s, museums,
     bioregions: the specimens of the genus collected here whose name is not curated, counted nightly, linked to the
     genus page in the view Not curated; empty when 0; ListView.GenusRows, PlaceTaxonNotes.notCuratedCellHtml) | Images
     (genus rows in a place: "N species imaged", the species of the view with an image of the ant) | Map |
     Source (an icon, ListView.sourceIconHtml: specimen, curated, literature; a name with a specimen collected here
     shows specimen even with a literature entry, ListView.sourceKind). Uses the including page's children, overview,
     pageRank, displayGlobal, place flags, genusRows, subfamilyRows and placeSpecimens. Subfamily rows in a place with the
     views (2026-11-03, B77): Genera = the genus rows of the subfamily's browse page in the same view, linked to it
     (ListView.SubfamilyRows). Docs: docs/flows/places.md,
     docs/flows/taxon-pages.md, docs/numbers.md rows 38 to 44. Tests: tests/e2e/test_list_sources.py,
     test_numbers_lists.py, test_numbers_live.py, test_status_choice.py. --%><!-- taxonReportBody.jsp -->
<%
    // Included by showBrowse-body.jsp and 

    // Swap out. Replace the following with taxonReportLines.jsp

    String orderBy = request.getParameter("orderBy");
    // 2026-12-21: a second click on the heading of the current sort reverses it (ListSort; applied below, after every sort)
    String orderDir = request.getParameter("orderDir");
    Taxon.sortTaxa(orderBy, children, overview);

    // Must have defined isSpecimen, pageRank and displayGlobal.
    // Included by taxonomicPage-body.jsp and taxonReport.jsp (showBrowse-body.jsp)

    String nextPluralRank = Rank.getNextPluralRank(pageRank).toLowerCase();
    String locale = overview.toString();
    if (isMuseum) locale = "the " + ((Museum) overview).getCode() + " museum";
    if (isGeolocale) locale = overview.toString();
    if (isBioregion) locale = "the " + overview.toString() + " bioregion";
    if (isProject) locale = "the " + org.calacademy.antweb.util.Html.esc(overview.getTitle()) + " project";
    String asterixTitle = "Counts include " + nextPluralRank + " of all statuses contained within " + locale + "."; 
    // Port of Entry (Brian Fisher, 2026-10-22): a species list only; no specimen, child or image counts per row.
    boolean listOnly = isProject && overview instanceof Project && ((Project) overview).isSpeciesListOnly();
    // Images column (Brian Fisher, 2026-10-28): one number, the images of the ant of the name in AntWeb, from any
    // specimen; the name's images page says which of them come from the place (from 10-27 to 10-28 the cell also
    // showed the place's number, "(0 from Comoros)").
    String imagesFromPhrase = org.calacademy.antweb.ImagesAnywhere.fromPhrase(overview);
    String imagesColumnTitle = "Images of the ant of the name in AntWeb, from any specimen (labels are not counted)."
        + (imagesFromPhrase == null ? "" : " Click the number to see them; the specimens " + imagesFromPhrase + " come first.");
    // The Images note under the list (Brian Fisher, 2026-10-28, list notes): what the one number counts; label
    // images apart (ImageCounts.DEFINITION); where the place's own images are (ImagesAnywhere.fromPhrase).
    String imagesDefinition = "Images: the images of the ant (head, profile, dorsal and other views) of that name in all of"
        + " AntWeb, from specimens collected anywhere. Specimen label images are not counted."
        + (imagesFromPhrase == null ? "" : " Click the number to see the images; those " + imagesFromPhrase + " come first.");
    // Genus rows in a place (Brian Fisher, 2026-11-02, 18:40): "N species imaged", of the species of the genus in this
    // view, those with at least one image of the ant anywhere in AntWeb (labels never count; ListView.GenusRows.imaged);
    // it replaces "N Images" (every image of the genus in AntWeb, e.g. Camponotus 20,663). The link opens the genus's
    // images page in the same view (no place-first order there: that is for species pages).
    boolean genusImagedCells = Rank.GENUS.equals(pageRank) && genusRows != null;
    if (genusImagedCells) {
      imagesColumnTitle = "Taxa of the genus in this view with at least one image of the ant, from any specimen in AntWeb (labels are not counted).";
      imagesDefinition = "Taxa imaged: of the species, subspecies and morphospecies of the genus in this view, how many have at least one image of"
          + " the ant (head, profile, dorsal or another view) from a specimen collected anywhere in AntWeb. Specimen label"
          + " images are not counted. Click the number to see the genus's images.";
      // sorting by Images follows the number shown (most species imaged first; Taxon.sortTaxa sorted by image counts)
      if ("images".equals(orderBy)) {
        final org.calacademy.antweb.ListView.GenusRows sortRows = genusRows;
        children.sort((a, b) -> Integer.compare(sortRows.imaged(b.getSubfamily(), b.getGenus()), sortRows.imaged(a.getSubfamily(), a.getGenus())));
      }
      // the genera without species-level identifications: the column says their specimens, so it sorts by them
      if ("species".equals(orderBy) && "nospecies".equals(request.getAttribute("heldOnly"))) {
        final org.calacademy.antweb.ListView.GenusRows sortRows = genusRows;
        children.sort((a, b) -> Integer.compare(sortRows.specimensOf(java.util.Collections.singletonList(b)), sortRows.specimensOf(java.util.Collections.singletonList(a))));
      }
      // sorting by Not curated (2026-11-02, 21:21: the heading is a sort link like the others): most first
      if ("notCurated".equals(orderBy)) {
        final org.calacademy.antweb.ListView.GenusRows sortRows = genusRows;
        java.util.function.ToIntFunction<Taxon> nc = t -> {
          org.calacademy.antweb.home.PlaceGenusCurationDb.Row row = sortRows.notCurated(t.getSubfamily(), t.getGenus());
          return row == null ? 0 : row.notCurated;
        };
        children.sort((a, b) -> Integer.compare(nc.applyAsInt(b), nc.applyAsInt(a)));
      }
    }
    org.calacademy.antweb.ListSort.apply(children, orderDir);
    // The * note (Brian Fisher, 2026-10-28, list notes). The column marked * is Specimens on a species list, Species on
    // a genus list and Genera on a subfamily list.
    String asterixCounts = "specimens".equals(nextPluralRank) ? "Specimen"
        : "genera".equals(nextPluralRank) ? "Genus"
        : "subfamilies".equals(nextPluralRank) ? "Subfamily"
        : "Species";
    String asterixUnit = "specimens".equals(nextPluralRank) ? "specimen filed under that name"
        : "genera".equals(nextPluralRank) ? "genus under the row"
        : "subfamilies".equals(nextPluralRank) ? "subfamily under the row"
        : nextPluralRank + " name under the row";   // species: "species name"
    String asterixNote = asterixCounts + " counts marked with an asterisk (*) include every " + asterixUnit
        + ("specimens".equals(nextPluralRank)
            ? ", whatever its taxonomic status (valid species, morphospecies, indetermined, unidentifiable or unrecognized names)"
            : ", whatever the name's status")
        + (displayGlobal ? "." : ", in " + locale + ".");
    // Brian Fisher, 2026-10-28: a species is a valid name or a morphospecies. The Species of a genus row count those only.
    // 2026-11-02: in a place with the views, the Species of a genus row are the species and subspecies of the view.
    if (Rank.GENUS.equals(pageRank) && genusRows != null) {
      asterixNote = "Taxa: the species, subspecies and morphospecies of the genus in " + locale + " in this view ("
          + StatusSet.choiceLabel(genusRows.choice, "species") + "); a dash when none."
          + (genusRows.showsNotCurated() ? " Not curated: the specimens of the genus collected here (not red-flagged) whose"
              + " name is not curated: morphospecies no curator has put on a species list, specimens identified only to genus,"
              + " and specimens under names AntCat calls unidentifiable or does not know (unrecognized). Counted once a day (after an upload it catches up the next morning); click the"
              + " number to see those names and their specimens." : "");
      asterixTitle = "The species, subspecies and morphospecies of the genus in this view";
      if ("nospecies".equals(request.getAttribute("heldOnly"))) {   // the column says Specimens (noSpeciesCellHtml)
        asterixNote = "Specimens: the specimen records of the genus in " + locale + " (not red-flagged); none has a species-level identification.";
        asterixTitle = "The specimen records of the genus here";
      }
    } else if (Rank.SUBFAMILY.equals(pageRank) && subfamilyRows != null) {
      // 2026-11-03 (B77): a subfamily row's Genera are the genus rows of its browse page in this view
      asterixNote = "Genera: the genera of the subfamily in " + locale + " in this view ("
          + StatusSet.choiceLabel(subfamilyRows.choice, "genera") + "), the genus rows its page lists in the same view.";
      asterixTitle = "The genera of the subfamily in this view";
    } else if (Rank.GENUS.equals(pageRank)) {
      asterixNote = "Numbers marked * count the taxa of the genus in " + locale
          + ": valid species and subspecies, and morphospecies; names identified only to genus (\"(indet)\") and names AntCat calls"
          + " unidentifiable or does not know (unrecognized) are not counted.";
      asterixTitle = asterixNote;   // the * tooltip says what the note under the list says (it said "all statuses")
    }
    // The specimens identified to genus only (species lists), linked to the place's specimen search (as "List all
    // specimens collected in").
    String genusOnlySearch = null;
    // Each kind of place with a filter Advanced Search reads (PlaceTaxonNotes.specimenSearchCriteria); null without a place.
    if (!HttpUtil.isBot(request)) genusOnlySearch = org.calacademy.antweb.PlaceTaxonNotes.specimensUrl(overview);
    // 2026-11-02: the Not curated column of genus rows (ListView.GenusRows.showsNotCurated): Valid and Curated, on
    // countries, adm1s, museums and bioregions (stored nightly; replaces Other specimens).
    boolean showNotCuratedColumn = Rank.GENUS.equals(pageRank) && genusRows != null && genusRows.showsNotCurated();
%>

<%-- The key of the row icons, visible above the table (2026-12-21; until then only inside "About this list") --%>
<% String keyImg = AntwebProps.getDomainApp() + "/image/"; %>
<div id="list-icon-key" class="list-icon-key" style="font-size:12px; color:#555; margin:6px 0 0;">Row icons:
  <img src="<%= keyImg %>valid_name.png" alt=""> valid name
  &nbsp; <img src="<%= keyImg %>morphoTaxon.gif" width="11" height="12" alt=""> morphospecies
<% if (Rank.getRankLevel(pageRank) <= Rank.getRankLevel("species")) { %>
  &nbsp; <img src="<%= keyImg %>has_type_status_icon.png" width="11" height="12" alt=""> has a type specimen in AntWeb
  &nbsp; <img src="<%= keyImg %>greenE.png" width="11" height="12" alt=""> endemic
  &nbsp; <img src="<%= keyImg %>redI.png" width="11" height="12" alt=""> introduced
<% } %>
<%  // every kind of row can have the yellow ant (isFromSpecimen.jsp); its key only when a row that is shown has it
    final java.util.Set<String> keyShownOnly = isOnlyShowUnImaged ? unimagedNames : null;
    if (overview != null && children.stream().anyMatch(c -> c != null && c.getTaxonSet() != null && !c.getTaxonSet().exists()
        && (keyShownOnly == null || keyShownOnly.contains(c.getTaxonName())))) { %>
  &nbsp; <img src="<%= keyImg %>yellow_ant.png" width="11" height="12" alt=""> added from specimens collected here, not on the list
<% } %>
<% if (!isMuseum) { %>
  &nbsp; Source: <%= org.calacademy.antweb.ListView.sourceIconHtml(org.calacademy.antweb.ListView.SOURCE_SPECIMEN) %> specimen
  &nbsp; <%= org.calacademy.antweb.ListView.sourceIconHtml(org.calacademy.antweb.ListView.SOURCE_CURATED) %> curated
  &nbsp; <%= org.calacademy.antweb.ListView.sourceIconHtml(org.calacademy.antweb.ListView.SOURCE_LITERATURE) %> literature
<% } %>
  &nbsp; (a heading sorts the list; click it again to reverse)
</div>
<%  // A long list of a taxon's children (browse.do; 2026-12-21: the species list of a large genus is 1,600 rows): a box
    // that narrows the rows as you type and, over 200 rows, a letter index (common/listFilter.js). Not on place lists.
    if (thisTarget.contains("browse.do") && children.size() > 30) { %>
    <div class="clear"></div>
    <div id="list_filter" style="margin:8px 0 0 0;">
        <label for="list_filter_box">Filter this list:</label>
        <input type="search" id="list_filter_box" size="24" autocomplete="off" placeholder="part of a name">
        <span id="list_filter_count" aria-live="polite" style="margin-left:8px; color:#555;"></span>
        <span id="list_letters" data-min-rows="200" style="margin-left:14px;"></span>
    </div>
    <script type="text/javascript" src="<%= AntwebProps.getDomainApp() %><%= org.calacademy.antweb.util.Asset.url(application, "/common/listFilter.js") %>"></script>
<%  } %>
<!--  Column Headings -->
    <div class="clear"></div>
<br>
<%-- aw-list-scroll / aw-list: on narrow screens the list scrolls sideways inside this box
     (header and rows together) instead of the whole page; see responsive.css. Plain divs at desktop width. --%>
<div class="aw-list-scroll aw-say-scroll"><div class="aw-list">
    <div class="sd_data">

	  <%
		// Escaped: the link is the request's own address, written into single-quoted attributes below.
		String sortLink = org.calacademy.antweb.util.Html.escAttr(HttpUtil.removeParam(HttpUtil.removeParam(thisTarget, "orderBy"), "orderDir"));
		String underline = "style='border-bottom:1px solid black;text-decoration:none;color:#000001;'";
		String u = "";

        //A.log("taxonReportBody.jsp pageRank:" + pageRank);
	  %>
        <div class="sd_name pad">

        <% if ("status".equals(orderBy)) u = underline; else u = ""; %>
           <a <%= u %> title="Status" id="sort-status" href='<%= sortLink + org.calacademy.antweb.ListSort.params("status", orderBy, orderDir) %>'><img src="<%= AntwebProps.getDomainApp() %>/image/valid_nameBW.png"></a><%= org.calacademy.antweb.ListSort.arrow("status", orderBy, orderDir) %>


          <% if (Rank.getRankLevel(pageRank) <= Rank.getRankLevel("species")) {

               if ("type".equals(orderBy)) u = underline; else u = ""; %>
               <a <%= u %> title="Type" id="sort-type" href='<%= sortLink + org.calacademy.antweb.ListSort.params("type", orderBy, orderDir) %>'><img src="<%= AntwebProps.getDomainApp() %>/image/has_type_status_iconBW.png" width="11"></a><%= org.calacademy.antweb.ListSort.arrow("type", orderBy, orderDir) %>
          <%
           
               if ("ie".equals(orderBy)) u = underline; else u = "";  
               String ieTitle = "Native (default)/Introduced/Endemic";
               if (overview instanceof Bioregion) { 
                        ieTitle = "Native (default)/Introduced";
               } %>
               <a <%= u %> title="<%= ieTitle %>" id="sort-ie" href='<%= sortLink + org.calacademy.antweb.ListSort.params("ie", orderBy, orderDir) %>'><img src="<%= AntwebProps.getDomainApp() %>/image/greenELowBW.png" width="11" height="12" border="0"></a><%= org.calacademy.antweb.ListSort.arrow("ie", orderBy, orderDir) %>
          <% } %>

<%               
		   if (isWithSpecimen) {
			 if ("fromSpecimen".equals(orderBy)) u = underline; else u = "";  %>
			 <a <%= u %> title="From Specimen Data" id="sort-fromSpecimen" href='<%= sortLink + org.calacademy.antweb.ListSort.params("fromSpecimen", orderBy, orderDir) %>'><img src="<%= AntwebProps.getDomainApp() %>/image/yellow_antBW.png" width="11" height="12" border="0"></a><%= org.calacademy.antweb.ListSort.arrow("fromSpecimen", orderBy, orderDir) %>
		<% } else { %>      
			 &nbsp;&nbsp;&nbsp;&nbsp;    
		<% }   
           if ("taxonName".equals(orderBy)) u = underline; else u = "";  %>
           <font size=2><a <%= u %> id="sort-taxonName" href='<%= sortLink + org.calacademy.antweb.ListSort.params("taxonName", orderBy, orderDir) %>'>Taxon Name</a><%= org.calacademy.antweb.ListSort.arrow("taxonName", orderBy, orderDir) %></b></font>
        </div>        
     <% if ("authorDate".equals(orderBy)) u = underline; else u = "";  %>        
        <div class="list_extras author_date"><font size=2><b><a <%= u %> id="sort-authorDate" href='<%= sortLink + org.calacademy.antweb.ListSort.params("authorDate", orderBy, orderDir) %>'>Author date</a><%= org.calacademy.antweb.ListSort.arrow("authorDate", orderBy, orderDir) %></b></font></div>


     <% if (listOnly) { %>
     <% } else if (displayGlobal) { %>
         <% if ("specimensGlobal".equals(orderBy)) u = underline; else u = "";  %>
            <div class="list_extras specimens"><font size=2><b><a <%= u %> id="sort-specimensGlobal" href='<%= sortLink + org.calacademy.antweb.ListSort.params("specimensGlobal", orderBy, orderDir) %>'>Global</a><%= org.calacademy.antweb.ListSort.arrow("specimensGlobal", orderBy, orderDir) %><a title='Counts include specimens of all statuses'>*</a></b></font></div>

         <% if ("specimens".equals(orderBy)) u = underline; else u = "";  
              String heading = overview.toString();
              if (isMuseum) heading = ((Museum)overview).getCode();
         %>
            <div class="list_extras specimens"><font size=2><b><a <%= u %> id="sort-specimens" href='<%= sortLink + org.calacademy.antweb.ListSort.params("specimens", orderBy, orderDir) %>'><%= heading %><a title='<%= Html.escAttr(asterixTitle) %>'>*</a><%= org.calacademy.antweb.ListSort.arrow("specimens", orderBy, orderDir) %></a></b></font></div>
     <% } else { %>
         <% 
            if (Rank.SUBFAMILY.equals(pageRank)) { %>
             <% if ("genera".equals(orderBy)) u = underline; else u = "";  %>
                <div class="list_extras specimens"><font size=2><b><a <%= u %> id="sort-genera" href='<%= sortLink + org.calacademy.antweb.ListSort.params("genera", orderBy, orderDir) %>'>Genera</a><%= org.calacademy.antweb.ListSort.arrow("genera", orderBy, orderDir) %><a title='<%= Html.escAttr(asterixTitle) %>'>*</a></a></b></font></div>
         <% } else if (Rank.GENUS.equals(pageRank)) { %>
             <% if ("species".equals(orderBy)) u = underline; else u = "";  %>
                <div class="list_extras specimens<%= genusImagedCells ? " genus-col" : "" %>"><font size=2><b><a <%= u %> id="sort-species" href='<%= sortLink + org.calacademy.antweb.ListSort.params("species", orderBy, orderDir) %>'><%= "nospecies".equals(request.getAttribute("heldOnly")) ? "Specimens" : "Taxa" %></a><%= org.calacademy.antweb.ListSort.arrow("species", orderBy, orderDir) %><a title='<%= Html.escAttr(asterixTitle) %>'>*</a></b></font></div>
             <% if (genusImagedCells && !listOnly) { u = "images".equals(orderBy) ? underline : ""; %>
                <div class="list_extras images genus-col"><font size=2><b><a <%= u %> title='<%= org.calacademy.antweb.util.Html.escAttr(imagesColumnTitle) %>' id="sort-images" href='<%= sortLink + org.calacademy.antweb.ListSort.params("images", orderBy, orderDir) %>'>Taxa imaged</a><%= org.calacademy.antweb.ListSort.arrow("images", orderBy, orderDir) %></b></font></div>
             <% } %>
             <% if (showNotCuratedColumn) { u = "notCurated".equals(orderBy) ? underline : ""; %>
                <div class="list_extras other genus-col"><font size=2><b><a <%= u %> title="Specimens of the genus collected here whose name is not curated: uncurated morphospecies, specimens identified only to genus, and unidentifiable or unrecognized names (counted once a day)" id="sort-notCurated" href='<%= sortLink + org.calacademy.antweb.ListSort.params("notCurated", orderBy, orderDir) %>'>Not curated</a><%= org.calacademy.antweb.ListSort.arrow("notCurated", orderBy, orderDir) %></b></font></div>
             <% } %>
         <% } else { %>

             <% if ("specimens".equals(orderBy)) u = underline; else u = "";  %>
                <div class="list_extras specimens"><font size=2><b><a <%= u %> id="sort-specimens" href='<%= sortLink + org.calacademy.antweb.ListSort.params("specimens", orderBy, orderDir) %>'>Specimens</a><%= org.calacademy.antweb.ListSort.arrow("specimens", orderBy, orderDir) %></b></font></div>
         <% } %>


     <% } %>
     <% if ("images".equals(orderBy)) u = underline; else u = "";  %>        
     <% if (!listOnly && !genusImagedCells) { %>
        <%-- In the Fossil view the rows of a subfamily or genus list are the names with fossil species, but Images counts
             every image of the name (2026-12-21: the Genera column followed the view, Images did not, without a word). --%>
        <div class="list_extras images"><font size=2><b><a <%= u %> title='<%= org.calacademy.antweb.util.Html.escAttr(imagesColumnTitle) %>' id="sort-images" href='<%= sortLink + org.calacademy.antweb.ListSort.params("images", orderBy, orderDir) %>'><%= StatusSet.LIST_FOSSIL.equals(StatusSet.listChoice(request.getParameter("statusSet"))) && (Rank.SUBFAMILY.equals(pageRank) || Rank.GENUS.equals(pageRank)) ? "Images (all names)" : "Images" %></a><%= org.calacademy.antweb.ListSort.arrow("images", orderBy, orderDir) %></b></font></div>
     <% } %>

     <%-- Map is no sort link (2026-12-21): it sorted by the specimens of the row, as the Specimens heading does --%>
     <div class="list_extras map"><font size=2><b>Map</b></font></div>
	 <% if (!isMuseum) { %>        
		  <% if ("source".equals(orderBy)) u = underline; else u = "";  %>
		  <div class="list_extras source"><font size=2><b><a <%= u %> title="Specimen, curated or literature; see About this list" id="sort-source" href='<%= sortLink + org.calacademy.antweb.ListSort.params("source", orderBy, orderDir) %>'>Source</a><%= org.calacademy.antweb.ListSort.arrow("source", orderBy, orderDir) %></b></font></div>
	 <% } %>

    </div>
    <div class="clear"></div>

    <div class="page_divider taxonomic"></div>

<div id="page_data">
<% 
	int k = 0;
    // A.log("taxonReportBody.jsp " + childTaxonSet.getNextSubtaxon());
	// A.log("taxonReportBody.jsp size:" + children.size());

    int subtaxonTotal = 0;

	for (Taxon child : children) { 
	  Taxon thisChild = child;
	  //AntwebUtil.iLog("thisChild");
	  String browserParams = child.getBrowserParams();
      //A.log("BROWSER PARAMS:" + browserParams);
	  ++k;
  
	 // isImaged=false: only names with no photo of the ant anywhere in AntWeb (Q12, TaxaPage.findUnimaged)
	 boolean showChild = !isOnlyShowUnImaged || unimagedNames == null || unimagedNames.contains(child.getTaxonName());
	 if (showChild) {

	   TaxonSet childTaxonSet = child.getTaxonSet();
	   // A row not on the list (added from specimens, or removed and shown in All specimen names): its name and
	   // specimen links open the name in the place in the view All specimen names, which shows its specimens. The
	   // default view leaves out indetermined and other non-curated names: Temnothorax (indet) in Mozambique opened
	   // with "0 Specimens" (CASENT0849587; Brian Fisher, 2026-11-04).
	   if (childTaxonSet == null || !childTaxonSet.exists()) {
	     browserParams += "&statusSet=" + org.calacademy.antweb.StatusSet.LIST_ALL;
	   }

	   String childDagger = "";
	   if (child.getIsFossil()) childDagger = "&dagger;";
	   //if (AntwebProps.isDevMode()) childTaxonSet.setIsEndemic(true);

  	    //if (childTaxonSet instanceof BioregionTaxon) A.log("taxonReportBody.jsp childTaxonSet:" + child + " pageRank:" + Rank.getRankLevel(pageRank) + " endemic:" + ((BioregionTaxon) childTaxonSet).getIsEndemic());

  	    //A.log("taxonReportBody.jsp k:" + k + " hasCount:" + ((Taxon) child).getHasImagesCount());
		//	   String projectStr = "";
		//	   if (projectName != null) projectStr = "&project=" + projectName;
  	   String mapLink = "bigMap.do?taxonName=" + child.getTaxonName(); // + projectStr;

	   if (true) {   // the unimaged filter is showChild above (was: no image of this place, labels included)
%>
<div class="specimen_layout">

    <div class="sd_data">
        <div class="sd_name pad">
        <%@include file="/common/statusDisplayChild.jsp" %>
<% if (Rank.getRankLevel(pageRank) <= Rank.getRankLevel("species")) { %>
        <%@include file="/common/isType.jsp" %>
        <%@include file="/common/distStatus.jsp" %>
<% } %>
        <%@include file="/common/isFromSpecimen.jsp" %> 

          <a href="<%= AntwebProps.getDomainApp() %>/description.do?<%= browserParams %>"><%= childDagger %><%= org.calacademy.antweb.util.SciName.html(child.getRank(), child.getPrettyName()) %></a><%= org.calacademy.antweb.ListView.removedMarkHtml(listDisputes, child.getTaxonName()) %>
<% String rowAuthor = new Formatter().clearNull(child.getAuthorDate());   // on a phone under the name, not a column (responsive.css, 27 Dec 2026)
   if (rowAuthor != null && !rowAuthor.isBlank()) { %>          <span class="phone_author<%= Rank.getRankLevel(pageRank) <= Rank.getRankLevel("species") ? "" : " fewer_icons" %>"><%= rowAuthor %></span>
<% } %>        </div> 
        <div class="list_extras author_date"><%= rowAuthor %></div>
    <% if (childTaxonSet.exists()) {         

          String childCountStr = null;

          int nextSubtaxonCount = childTaxonSet.getSubtaxonCount(1);
          subtaxonTotal += nextSubtaxonCount;

          String nextSubtaxon = childTaxonSet.getNextSubtaxon(1);
          //A.log("taxonReportBody.jsp nextSubtaxon:" + nextSubtaxon + " Um, nextTaxon should be returning 'No [rank]' instead of :" + childCountStr);
          // 2026-11-02 (Brian Fisher, views): a genus row's Species are its species and subspecies in the view (a number
          // linked to the genus page in the same view, or a dash), and Not curated the stored number of its specimens
          // collected here whose name is not curated, linked to the genus page in the view Not curated (ListView.GenusRows;
          // replaces Other specimens).
          String notCuratedCell = null;
          if (Rank.GENUS.equals(pageRank) && genusRows != null) {
            int viewSpecies = genusRows.species(child.getSubfamily(), child.getGenus());
            subtaxonTotal += viewSpecies - nextSubtaxonCount;
            childCountStr = viewSpecies <= 0 ? "<span class='no-species' title='No taxon of this genus in this view'>&ndash;</span>"
                : "<a href='" + AntwebProps.getDomainApp() + "/browse.do?" + child.getBrowserParams() + "&statusSet=" + Html.url(genusRows.choice) + "'><span class='numbers'>" + viewSpecies + "</span></a>";
            // a genus of a museum without a species-level identification: its specimens, linked (D-725, D-727)
            String noSpeciesCell = genusRows.noSpeciesCellHtml(child, overview);
            if (noSpeciesCell != null) childCountStr = noSpeciesCell;
            // A placeholder genus row ("(dorylinae)", All specimen names): its specimens identified only to subfamily here,
            // linked to them, as "Adetomyrma (indet)" on the species list (Brian Fisher, 2026-11-04)
            String subfamilyOnlyCell = genusRows.subfamilyOnlyCellHtml(child, overview);
            if (subfamilyOnlyCell != null) childCountStr = subfamilyOnlyCell;
            if (showNotCuratedColumn) {
              org.calacademy.antweb.home.PlaceGenusCurationDb.Row ncRow = genusRows.notCurated(child.getSubfamily(), child.getGenus());
              notCuratedCell = ncRow == null ? "" : org.calacademy.antweb.PlaceTaxonNotes.notCuratedCellHtml(ncRow.notCurated,
                  org.calacademy.antweb.PlaceTaxonNotes.notCuratedUrl(child.getSubfamily(), child.getGenus(), overview));
            }
          } else if (Rank.SUBFAMILY.equals(pageRank) && subfamilyRows != null) {
            // 2026-11-03 (B77): the genus rows of the subfamily's browse page in this view (ListView.SubfamilyRows), linked
            // to that page in the same view; the stored genus_count (every counted genus row of the nightly count) is not shown
            int viewGenera = subfamilyRows.genera(child.getSubfamily());
            subtaxonTotal += viewGenera - nextSubtaxonCount;
            childCountStr = viewGenera <= 0 ? "No " + Rank.getNextPluralRank(pageRank, 1)
                : "<a href='" + AntwebProps.getDomainApp() + "/browse.do?" + child.getBrowserParams() + "&statusSet=" + Html.url(subfamilyRows.choice) + "'><span class='numbers'>" + viewGenera + "</span> " + Rank.getNextRankLabel(pageRank, 1, viewGenera) + "</a>";
          } else if (nextSubtaxon != null && nextSubtaxon.contains("No ")) {
            childCountStr = nextSubtaxon; //"No Specimens";
          } else {
            childCountStr = "<a href='" + AntwebProps.getDomainApp() + "/browse.do?" + child.getBrowserParams() + "'>" + nextSubtaxon + "</a>";
          }

          if (listOnly) {
            // no counts (Port of Entry)
          } else if (displayGlobal) {
            String globalChildCountStr = null;
            globalChildCountStr = "<a href='" + AntwebProps.getDomainApp() + "/browse.do?" + child.getBrowserParams() + "&global=true'>" + childTaxonSet.getNextGlobalSubtaxon(pageRank) + "</a>"; 

%>
            <div class="list_extras specimens"> <%= globalChildCountStr %></div>     
            <div class="list_extras specimens"> <%= childCountStr %></div>
<%

          } else {
            %>                
            <div class="list_extras specimens<%= genusImagedCells ? " genus-col" : "" %>"> <%= childCountStr %></div>     
            <% if (showNotCuratedColumn && !genusImagedCells) { %><div class="list_extras other"><%= notCuratedCell == null ? "" : notCuratedCell %></div><% } %>
            <%
          }


         // 2026-10-27 (Brian Fisher): images help identification wherever the specimen came from. The column shows
         // the images of the ant of the name in AntWeb, one number ("153 Images", 2026-10-28); the images page it
         // links to says how many imaged specimens are from the place and shows them first.
         String imagesCell = org.calacademy.antweb.ImagesAnywhere.imagesColumn(childTaxonSet, imagesFromPhrase);
         String imageCountStr = null;
         // genus rows in a place (2026-11-02): "N species imaged", linked to the genus's images page in this view
         int genusImaged = genusImagedCells ? genusRows.imaged(child.getSubfamily(), child.getGenus()) : -1;
         if (genusImaged >= 0) {
           String gi = org.calacademy.antweb.ImagesAnywhere.speciesImagedCell(genusImaged);
           imageCountStr = genusImaged == 0 ? gi : "<a title='" + genusImaged + (genusImaged == 1 ? " taxon" : " taxa") + " of this genus in this view with an image; click to see the images' href='" + AntwebProps.getDomainApp() + "/images.do?" + child.getBrowserParams()
               + "&statusSet=" + Html.url(genusRows.choice) + "'>" + gi + "</a>";
         } else if (imagesCell.startsWith("No ")) {
           imageCountStr = imagesCell;
         } else {
           imageCountStr = "<a href='" + AntwebProps.getDomainApp() + "/images.do?" + child.getBrowserParams() + "'>" + imagesCell + "</a>";
         }
     %>
        <% if (!listOnly) { %><div class="list_extras images<%= genusImagedCells ? " genus-col" : "" %>"><%= imageCountStr %></div><% } %>
        <% if (showNotCuratedColumn && genusImagedCells) { %><div class="list_extras other genus-col"><%= notCuratedCell == null ? "" : notCuratedCell %></div><% } %>

        <div class="list_extras map">
          <% // Brian Fisher, 2026-11-07: curated names with no specimens collected here get the map too (the map shows the
             // name's AntWeb specimens); before, Map was shown only when the place had specimens of the name
             if (childTaxonSet.getSubtaxonCount(1) > 0) { %>
            <a href="<%= mapLink %>">Map</a>
          <% } else if (childTaxonSet.getGlobalChildCount() > 0) { %>
            <a href="<%= mapLink %>" title="Map of the AntWeb specimens of this name (none collected here)">Map</a>
          <% } %>
        </div>
        <% if (!isMuseum) { %>
        <div class="list_extras source">
        <%
          // 2026-11-02: an icon (specimen, curated, literature; AntCat as a word) with the word as title; specimens trump literature
          // (a name with a specimen collected here, not red-flagged, shows specimen). AntCat entries (type localities)
          // have their own AntCat label and link to AntCat; curated entries of a geolocale link to their curation history.
          boolean rowHasSpecimen = (placeSpecimens != null && placeSpecimens.has(child.getTaxonName()))
              || (Rank.GENUS.equals(pageRank) && genusRows != null && genusRows.hasSpecimens(child.getSubfamily(), child.getGenus()));
          String sourceKind = org.calacademy.antweb.ListView.sourceKind(childTaxonSet.getSource(), rowHasSpecimen);
          String sourceDisplay = org.calacademy.antweb.ListView.sourceIconHtml(sourceKind);
          String canonicalSource = Source.getSourceCanonical(childTaxonSet.getSource());
          if (!rowHasSpecimen && Source.ANTCAT.equals(canonicalSource) && child.getAntcatId() > 0) {
            sourceDisplay = "<a target='new' href='https://www.antcat.org/catalog/" + child.getAntcatId() + "'>" + sourceDisplay + "</a>";
          }
          if (!rowHasSpecimen && Source.CURATOR.equals(canonicalSource) && overview instanceof Geolocale) {
            sourceDisplay = "<a href='" + AntwebProps.getDomainApp() + "/curation.do?taxonName=" + Html.escAttr(Html.url(childTaxonSet.getTaxonName())) + "&amp;geolocaleId=" + ((Geolocale) overview).getId() + "'>" + sourceDisplay + "</a>";
          }
        %>
            <%= sourceDisplay %>
        </div>
        <% } %>
    <% } else {
         // A row added from specimens collected here (views Curated, All specimen names and Not curated, 2026-11-02): not
         // on the list, so no list numbers; a species row says how many specimens were collected here (linked to them), a
         // genus row its Species, Not curated and species imaged in the view.
         String addedCount = "&ndash;";
         // the name's specimens in all of AntWeb, as on the list's own rows (it said "-", as if there were none); a name
         // first uploaded since the last daily update is not counted there yet
         String addedGlobal = child.getTaxonSet() != null && child.getTaxonSet().getGlobalChildCount() > 0
             ? "<a href='" + AntwebProps.getDomainApp() + "/browse.do?" + child.getBrowserParams() + "&statusSet=all&global=true'>" + child.getTaxonSet().getNextGlobalSubtaxon(pageRank) + "</a>"
             : "<span title='Not counted yet for all of AntWeb'>&ndash;</span>";
         String addedOther = "";
         String addedImages = "&ndash;";
         // species rows: the images of the name in AntWeb, as on the list's own rows (Brian Fisher, 2026-11-05: Comoros
         // Hypoponera amd_01 showed "-"); AllAntwebMgr holds the AntWeb-wide row of every name (no query per row)
         if (!Rank.GENUS.equals(pageRank) && !listOnly) {
           org.calacademy.antweb.ProjTaxon allRow = org.calacademy.antweb.util.AllAntwebMgr.get(child.getTaxonName());
           String cell = org.calacademy.antweb.ImagesAnywhere.imagesColumn(allRow == null ? 0 : allRow.getImageCount(), 0, imagesFromPhrase);
           addedImages = cell.startsWith("No ") ? cell
               : "<a href='" + AntwebProps.getDomainApp() + "/images.do?" + child.getBrowserParams() + "'>" + cell + "</a>";
         }
         if (placeSpecimens != null && placeSpecimens.has(child.getTaxonName())) {
           // "N specimens", as on the list's own rows (Brian Fisher, 2026-11-03: was "N here")
           int addedN = placeSpecimens.count(child.getTaxonName());
           addedCount = Formatter.commaFormat(addedN) + (addedN == 1 ? " Specimen" : " Specimens");
           // the admin check number adds these up in the view Not curated (every row is added there; its Note 1 read 0,
           // 11-03); in the other views it stays the specimens of the list's rows, as the place's Specimens number
           if (!Rank.GENUS.equals(pageRank) && org.calacademy.antweb.StatusSet.LIST_NOT_CURATED.equals(request.getParameter("statusSet")))
             subtaxonTotal += placeSpecimens.count(child.getTaxonName());
           // on a genus page (rows of species), linked to the name's specimens in the place (its page in the place)
           if (!Rank.GENUS.equals(pageRank)) {
             addedCount = "<a href='" + AntwebProps.getDomainApp() + "/browse.do?" + browserParams + "'>" + addedCount + "</a>";
           }
         }
         if (Rank.GENUS.equals(pageRank) && genusRows != null) {
           int addedSpecies = genusRows.species(child.getSubfamily(), child.getGenus());
           // linked to the genus page in the same view, as on the list's own rows (it was a bare number, 11-03: Phyracaces
           // in Madagascar)
           if (addedSpecies > 0) addedCount = "<a href='" + AntwebProps.getDomainApp() + "/browse.do?" + child.getBrowserParams()
               + "&statusSet=" + Html.url(genusRows.choice) + "'><span class='numbers'>" + addedSpecies + "</span></a>";
           org.calacademy.antweb.home.PlaceGenusCurationDb.Row addedNc = genusRows.notCurated(child.getSubfamily(), child.getGenus());
           if (addedNc != null) addedOther = org.calacademy.antweb.PlaceTaxonNotes.notCuratedCellHtml(addedNc.notCurated,
               org.calacademy.antweb.PlaceTaxonNotes.notCuratedUrl(child.getSubfamily(), child.getGenus(), overview));
           // a placeholder row ("(dorylinae)"): its specimens identified only to subfamily here (Brian Fisher, 2026-11-04)
           String addedSubfamilyOnly = genusRows.subfamilyOnlyCellHtml(child, overview);
           if (addedSubfamilyOnly != null) addedCount = addedSubfamilyOnly;
           int addedImaged = genusRows.imaged(child.getSubfamily(), child.getGenus());
           if (addedImaged > 0) addedImages = "<a href='" + AntwebProps.getDomainApp() + "/images.do?" + child.getBrowserParams()
               + "&statusSet=" + Html.url(genusRows.choice) + "'>" + org.calacademy.antweb.ImagesAnywhere.speciesImagedCell(addedImaged) + "</a>";
         }
    %>
        <% if (displayGlobal) { %><div class="list_extras specimens"><%= addedGlobal %></div><% } %>
        <div class="list_extras specimens<%= genusImagedCells ? " genus-col" : "" %>" title="Not on the list: from specimens collected here"><%= addedCount %></div>
        <% if (showNotCuratedColumn && !genusImagedCells) { %><div class="list_extras other"><%= addedOther %></div><% } %>
        <% if (!listOnly) { %><div class="list_extras images<%= genusImagedCells ? " genus-col" : "" %>"><%= addedImages %></div><% } %>
        <% if (showNotCuratedColumn && genusImagedCells) { %><div class="list_extras other genus-col"><%= addedOther %></div><% } %>
        <div class="list_extras map"><% if (child.getTaxonSet() != null && child.getTaxonSet().getGlobalChildCount() > 0) { %><a href="<%= mapLink %>">Map</a><% } %></div>
        <% if (!isMuseum) { %><div class="list_extras source"><%= org.calacademy.antweb.ListView.sourceIconHtml(org.calacademy.antweb.ListView.SOURCE_SPECIMEN) %></div><% } %>
    <% } %>
    </div>
    <div class="clear"></div>
</div>
<div class="clear"></div>
<% 
   }   
 }
} // end for loop
%>


</div>
</div></div><%-- /aw-list, /aw-list-scroll --%>
<% // Notes under the list (Brian Fisher, 2026-10-28): one block, the admin check number, the * note, the Images note.
   String totalNote = null;
   if (LoginMgr.isAdmin(request)) {
     // The check number adds up each row's own number for this place (the column marked *); the tests read
     // data-subtaxon-total. docs/numbers.md row 45.
     String totalColumn = displayGlobal ? (isMuseum ? ((Museum) overview).getCode() : overview.toString()) : "Specimens";
     if (Rank.SUBFAMILY.equals(pageRank) && subfamilyRows != null) {
       totalNote = "Genera total (administrators only): the Genera column adds up to " + Formatter.commaFormat(subtaxonTotal)
           + " genera of this view; it should equal the header of the genus list in the same view.";
     } else if (Rank.SUBFAMILY.equals(pageRank)) {
       totalNote = "Genera total (administrators only): the Genera column adds up to " + Formatter.commaFormat(subtaxonTotal)
           + " genera; it should equal Genera on the " + locale + " overview page.";
     } else if (Rank.GENUS.equals(pageRank) && genusRows != null) {
       totalNote = "Taxa total (administrators only): the Taxa column adds up to " + Formatter.commaFormat(subtaxonTotal)
           + " taxa of this view; it should equal the header of the species list in the same view.";
     } else if (Rank.GENUS.equals(pageRank)) {
       totalNote = "Taxa total (administrators only): the Taxa column adds up to " + Formatter.commaFormat(subtaxonTotal)
           + " taxa; it should equal Taxa on the " + locale + " overview page.";
     } else {
       totalNote = "Specimen total (administrators only): the " + org.calacademy.antweb.util.Html.esc(totalColumn)
           + " column adds up to " + Formatter.commaFormat(subtaxonTotal) + " specimens. This can be lower than Specimens on the "
           + locale + " overview page, which also counts specimens not on this list, such as those identified only to"
           + " subfamily or family.";
     }
   }
   int noteNum = 0;
%>
<%-- The genus page's line in a place (browse.do; request attribute set by BrowseAction, none on taxonomicPage.do):
     above the notes (Brian Fisher, 2026-11-02; it was under them, from showBrowse-body.jsp). --%>
<%@include file="/common/genusIndetLine.jsp" %>
<% if (listOnly) { %>
<% if (totalNote != null) { %>
<br><span id="subtaxon-total" data-subtaxon-total="<%= subtaxonTotal %>"><%= totalNote %></span>
<% } %>
<BR><span id="port-of-entry-list-note">These are ant species intercepted at ports of entry, not established introductions. They are not counted in any place total or in the introduced species list, and this list shows no specimen or image numbers.</span>
<% } else { %>
<%-- Folded like "About this list" at the top (Brian Fisher, 2026-11-04): click the arrow to read the notes. --%>
<details id="list-notes" class="about-list list-notes"><summary>Notes on specimen and image counts</summary>
<% if (totalNote != null) { %>
<br><%= ++noteNum %>. <span id="subtaxon-total" data-subtaxon-total="<%= subtaxonTotal %>"><%= totalNote %></span>
<% } %>
<% String genusOnlyLine = (Rank.SPECIES.equals(pageRank) && genusOnly != null) ? genusOnly.speciesListText() : null;
   if (genusOnlyLine != null) { %>
<br><%= ++noteNum %>. <span id="genus-only-note" data-genus-only="<%= genusOnly.totalSpecimens() %>"><%= org.calacademy.antweb.util.Html.esc(genusOnlyLine) %><% if (genusOnlySearch != null) { %> <a rel='nofollow' href='<%= org.calacademy.antweb.util.Html.escAttr(genusOnlySearch) %>'>Show all specimens.</a><% } %></span>
<% } %>
<%-- Brian Fisher, 23 Dec 2026 (15:10): unidentifiable and unrecognized names in a line of their own, apart from
     "identified only to genus" (GenusOnly.unresolved, PlaceNameGroups). --%>
<% String unresolvedLine = (Rank.SPECIES.equals(pageRank) && genusOnly != null) ? genusOnly.unresolved().speciesListText() : null;
   if (unresolvedLine != null) { %>
<br><%= ++noteNum %>. <span id="unresolved-names-note" data-unresolved="<%= genusOnly.unresolved().totalSpecimens() %>"><%= org.calacademy.antweb.util.Html.esc(unresolvedLine) %><% if (genusOnlySearch != null) { %> <a rel='nofollow' href='<%= org.calacademy.antweb.util.Html.escAttr(genusOnlySearch) %>'>Show all specimens.</a><% } %></span>
<% } %>
<br><%= ++noteNum %>. <span id="asterisk-note"><%= asterixNote %></span>
<br><%= ++noteNum %>. <span id="images-definition" class="images-definition"><%= org.calacademy.antweb.util.Html.esc(imagesDefinition) %></span>
</details>
<% } %>
