<%-- The heading of a place page and its lists, statically included by overview-body.jsp, taxonomicPage-body.jsp and
     taxonomicPageImages-body.jsp (uses their overview): the place's name linked to its list page, the Overview, Taxa
     and Images menus (taxonomicPage.do by rank, the statusSet of the address kept, never the session), and, for
     every kind of place (museums, regions, subregions, countries, adm1s, bioregions; projects other than All AntWeb
     and the AntCat list), View images, Field guide (a menu by rank) and Download (speciesListDownload.do), named as the tools of a taxon page are (2026-12-21). Species links are left out above 700 species (2000 for admins). Stops when there is no
     overview. Docs: docs/flows/places.md, docs/numbers.md rows 36 and 37. --%><%
    if (overview == null) {
      AntwebUtil.log("Overview not found in overviewHeading.jsp");
      return;
    }
    // Brian Fisher, 2026-10-30: a status chosen on this page (statusSet in the address) is kept in its tabs (Overview,
    // Taxa, Images), never in the session: a page opened without statusSet uses its default (StatusSet.getStatusSet).
    String ohStatusParam = request.getParameter("statusSet");
    // the AntCat list and Fossil Ants: one of their views (StatusSet.ownChoice: valid, curated, valid extant, valid
    // fossil; 2026-10-30, no raw value; the old value "Valid (with fossils)" is kept as curated)
    String ohStatus = StatusSet.hasOwnStatusSets(overview.getName())
        ? (ohStatusParam == null || ohStatusParam.trim().isEmpty() ? null : StatusSet.ownChoice(ohStatusParam))
        : StatusSet.listChoice(ohStatusParam);
    String ohKeep = (ohStatus == null || ohStatus.trim().isEmpty()) ? "" : "&statusSet=" + Html.url(ohStatus.trim());
    String overviewUrl = overview.getThisPageTarget() + ohKeep;
    // The Genera and Species links of the Images menu keep the Shot and the map as fourth image (2026-12-22: Species to
    // Genera went back to Shot Head); only known values (ImageRowMaps.keep). The subfamily view has no map.
    String ohImagesKeep = ImageRowMaps.keep(request.getParameter(PageScope.IMG_VIEW), request.getParameter(ImageRowMaps.FOURTH));

    // The species of the place's list in its default view (PlaceViewTotalDb, set by OverviewAction and TaxaPageAction),
    // the number the page and the list's header show; not counted yet: the stored count of every list row (2026-12-21:
    // the Images menu said "6,951 Species" beside a list of 2,893).
    int ohSpecies = overview.getSpeciesCount();
    Object ohTotals = request.getAttribute("placeViewTotals");
    if (ohTotals instanceof int[] && ((int[]) ohTotals).length > 1 && ((int[]) ohTotals)[1] >= 0) ohSpecies = ((int[]) ohTotals)[1];

    int maxSpeciesCount = 700;

//    if (LoginMgr.isCurator(request)) maxSpeciesCount = 2000;    
    if (LoginMgr.isAdmin(request)) maxSpeciesCount = 2000;    
    
    String icon = "";
    if (overview instanceof org.calacademy.antweb.geolocale.Country) {
      String iconFileName = "/image/flag/16/" + ((org.calacademy.antweb.geolocale.Country) overview).getFlagIcon();
      if (AntwebUtil.webFileFound(iconFileName)) {
        icon = "<img src=" + AntwebProps.getDomainApp() + iconFileName + ">&nbsp;";
      }
    }
%>
<br>
<% if (overview instanceof org.calacademy.antweb.geolocale.Adm1) {   // "Diana, Madagascar" (Brian Fisher, 28 Dec 2026, D-732): the country is a link
     String ohParent = ((org.calacademy.antweb.geolocale.Adm1) overview).getParent();
     org.calacademy.antweb.geolocale.Country ohCountry = ohParent == null ? null : GeolocaleMgr.getCountry(ohParent); %>
<h1><%= org.calacademy.antweb.util.Html.esc(overview.getDisplayName()) %><% if (ohParent != null) { %>, <% if (ohCountry != null) { %><a href="<%= Html.escAttr(ohCountry.getThisPageTarget()) %>"><%= Html.esc(ohParent) %></a><% } else { %><%= Html.esc(ohParent) %><% } } %></h1>
<% } else { %>
<h1><%= "<a href='" + AntwebProps.getDomainApp() + "/" + overview.getPluralTargetDo() + "'>" + org.calacademy.antweb.util.Html.esc(overview.getHeading()) + ":</a> " + icon + org.calacademy.antweb.util.Html.esc(overview.getDisplayName()) %> </h1>
<% } %>

	<div class="links">
		<ul>
			<li><a href="<%= overviewUrl %>">Overview</a></li>                
			<li><span class="proj_options" id="project_list">Taxa <img src="<%= AntwebProps.getDomainApp() %>/image/options.png">
				<div class="proj_taxon" id="proj_list">
					<ul>
						<li><a href="<%= AntwebProps.getDomainApp() %>/taxonomicPage.do?rank=subfamily&<%= overview.getParams() %><%= Html.escAttr(ohKeep) %>"><span class="numbers"></span> Subfamilies</a></li>
						<li><a href="<%= AntwebProps.getDomainApp() %>/taxonomicPage.do?rank=genus&<%= overview.getParams() %><%= Html.escAttr(ohKeep) %>"><span class="numbers"></span> Genera</a></li> 
						<li><a href="<%= AntwebProps.getDomainApp() %>/taxonomicPage.do?rank=species&<%= overview.getParams() %><%= Html.escAttr(ohKeep) %>"><span class="numbers"></span> Species</a></li> 
					</ul>
				</div>
			</span></li>
			<li><span class="proj_options" id="project_images">Images <img src="<%= AntwebProps.getDomainApp() %>/image/options.png">
				<div class="proj_taxon" id="proj_images">
					<ul>
						<li><a href="<%= AntwebProps.getDomainApp() %>/taxonomicPage.do?rank=subfamily&<%= overview.getParams() %>&images=true<%= Html.escAttr(ohKeep) %>">Subfamilies</a></li>  
						<li><a id="images_menu_genus" href="<%= AntwebProps.getDomainApp() %>/taxonomicPage.do?rank=genus&<%= overview.getParams() %>&images=true<%= Html.escAttr(ohKeep) %><%= ohImagesKeep %>">Genera</a></li> 

					  <% if (ohSpecies < maxSpeciesCount) { %>                            
						<li><a id="images_menu_species" href="<%= AntwebProps.getDomainApp() %>/taxonomicPage.do?rank=species&<%= overview.getParams() %>&images=true<%= Html.escAttr(ohKeep) %><%= ohImagesKeep %>">Species</a></li> 
					  <% } else {  %>
						<li><%= Formatter.commaFormat(ohSpecies) %> Species</li>   <!--span class="numbers"></span -->
					  <% } %>                          
					</ul>
				</div>
			</span></li>
		</ul>
	</div>
	<div id="antcat_view">
	</div>
	<div class="clear"></div>

<%
    //AntwebUtil.log("overviewHeading.jsp speciesImaged:" + overview.getNumSpeciesImaged() );
    //A.log("overviewHeading.jsp overview:" + overview);

    // Every kind of place has the same tool row (reviews of 21 Dec 2026: regions, subregions and bioregions had none):
    // museums, regions, subregions, countries, adm1s, bioregions and projects other than All AntWeb and the AntCat list.
    boolean ohTools = overview instanceof Museum || overview instanceof Geolocale || overview instanceof Bioregion
        || (overview instanceof Project && !(Project.ALLANTWEBANTS.equals(overview.getName()) || Project.WORLDANTS.equals(overview.getName())));
    if (ohTools) {

%>

    <div id="totals_and_tools_container">
        <div id="totals_and_tools">
            <div class="clear"></div>
            <div id="tools">
<%  // View images of the place's specimens, and Compare images when the place has few (Brian Fisher, 2026-12-18:
    // every kind of entry gets list, view images, map, download; Compare only when there are few species). View images opens with One per species (one=1; Brian
    // Fisher, 2026-12-22: "what if I just want one of each species?"); its button there shows every specimen.
    String ohWhere = org.calacademy.antweb.search.CompareImages.placeSearch(overview.getSearchCriteria());
    // a museum: the search's museum code field, matched exactly (its name is no search field)
    if (overview instanceof Museum && ((Museum) overview).getCode() != null) {
      ohWhere = "&museumCodeSearchType=equals&museumCode=" + Html.url(((Museum) overview).getCode());
    }
    if (ohWhere != null && !ohWhere.isEmpty()) {
      // the choice of the list's switch Names goes along (Brian Fisher, 27 Dec 2026, D-715); from an Overview the choice
      // its list opens with. The list itself goes along too (30 Dec 2026, D-747): the images are of its taxa, those
      // without a specimen from here included
      String ohChoice = StatusSet.getStatusSet(request, overview);
      String ohNames = org.calacademy.antweb.search.CompareImages.namesParam(ohChoice)
          + (java.util.Arrays.asList(StatusSet.LIST_VALID, StatusSet.LIST_VETTED, StatusSet.LIST_ALL).contains(ohChoice)
              ? org.calacademy.antweb.search.Inventory.param(overview) : "");   // the views have no Fossil: from there it stays a search
      String ohSearch = AntwebProps.getDomainApp() + "/advancedSearch.do?searchMethod=advancedSearch&advanced=true&family=formicidae&resultRank=specimen" + ohWhere
          + "&redFlagOption=" + org.calacademy.antweb.search.FieldValues.FORM_RED_FLAG;   // red-flagged specimens stay out (D-571, 27 Dec 2026)
%>
                <div class="tool_label"><a id="place_view_images" rel="nofollow" href="<%= Html.escAttr(ohSearch + "&output=viewImages" + ohNames) %>" title="One specimen of each taxon (species, subspecies or morphospecies): the one picked to stand for it, or the one AntWeb suggests; All specimens is one click away">View images</a></div>
<%    if (ohSpecies > 0 && ohSpecies <= 10) { %>
                <div class="tool_label"><a id="place_compare_species" rel="nofollow" href="<%= Html.escAttr(ohSearch + "&output=compareImages" + ohNames) %>">Compare images</a></div>
<%    }
    } %>
                <div class="tool_label" id="project_fg">
                    <span id="place_field_guide">Field guide</span>
                    <div id="pfg_choices">
                        <ul>
                        <% 
                           String specifics = "";
                           if (overview.getShortDisplayName() != null && !"".equals(overview.getShortDisplayName())) specifics = " of " + overview.getShortDisplayName();
                        %>
                            <li><a href="<%= AntwebProps.getDomainApp() %>/fieldGuide.do?<%= overview.getParams() %>&rank=subfamily<%= Html.escAttr(ohKeep) %>">Subfamilies<%= specifics %></a></li>
                            <li><a href="<%= AntwebProps.getDomainApp() %>/fieldGuide.do?<%= overview.getParams() %>&rank=genus<%= Html.escAttr(ohKeep) %>">Genera<%= specifics %></a></li>
                         <% if (ohSpecies < maxSpeciesCount) { %> 
                            <li><a href="<%= AntwebProps.getDomainApp() %>/fieldGuide.do?<%= overview.getParams() %>&rank=species<%= Html.escAttr(ohKeep) %>">Species<%= specifics %></a></li>
                         <% } %>
                        </ul>
                    </div>
                </div>
                <div class="tool_label"><span id="download_data">Download</span></div>
                <div class="clear"></div>
            </div>
            <div class="clear"></div>

            <div id="download_data_overlay" style="display:none;">
                <div id="download_overlay">
                    <div class="left"><h3>Download the list of taxa</h3></div><div class="right" id="close_download_data">X</div>
                    <div class="clear"></div>
                    <p>To download the list, click the link, or right-click it and save the file.</p>
                    <ul>
                        <li><a href="<%= AntwebProps.getDomainApp() %>/speciesListDownload.do?<%= overview.getParams() %>" target="new">Download the tab-delimited file</a></li>
                    </ul>
                </div>
            </div>
        </div>
    </div>
 <% } %>