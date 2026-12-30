<%-- Body of the list without images (taxonomicPage.do, TaxaPageAction): the place heading (overviewHeading.jsp), the
     header in the words of the view, its number the rows of the view (StatusSet.listHeading), or the unimaged count
     with isImaged=false, the four view buttons (statusesDisplay.jsp; Brian Fisher, 2026-11-02: they replace the status
     menu and the "Names from" selector), a line of links (List all specimens collected in <place>; Edit Species List
     for curators and administrators), "About this list" (taxonSetHeaderNotes.jsp) and the rows (taxonReportBody.jsp,
     with the genus rows' numbers and the place's specimens of TaxaPage). Reads the request attribute taxaPage. Docs:
     docs/flows/places.md, docs/numbers.md rows 38 and 39. Tests: tests/e2e/test_list_sources.py,
     test_numbers_lists.py, test_status_choice.py, test_numbers_live.py. --%><%@ page language="java" %>
<%@ page errorPage = "/error.jsp" %>
<%@ page import="java.util.ResourceBundle" %>
<%@ page import="java.util.*" %>
<%@ page import="org.calacademy.antweb.Formatter" %>
<%@ page import="org.calacademy.antweb.sort.*" %>
<%@ page import="org.calacademy.antweb.util.*" %>
<%@ page import="org.calacademy.antweb.geolocale.*" %>
<%@ page import="org.calacademy.antweb.*" %>
<%@ taglib uri="/WEB-INF/struts-bean.tld" prefix="bean" %>
<%@ taglib uri="/WEB-INF/struts-html.tld" prefix="html" %>
<%@ taglib uri="/WEB-INF/struts-logic.tld" prefix="logic" %>

<%
    if (org.calacademy.antweb.util.HttpUtil.isStaticCallCheck(request, out)) return;

    Login accessLogin = LoginMgr.getAccessLogin(request);
    Group accessGroup = GroupMgr.getAccessGroup(request);
    
//  Feb2020    
//    TaxaPage taxaPage = (TaxaPage) session.getAttribute("taxaPage");     
      TaxaPage taxaPage = (TaxaPage) request.getAttribute("taxaPage");     

    // An overview is a Museum, Bioregion, Geolocale, Project.
    Overview overview = OverviewMgr.getOverview(request);
    boolean isMuseum = overview instanceof Museum;
    boolean isGeolocale = overview instanceof Geolocale;
    boolean isProject = overview instanceof Project;
    boolean isBioregion = overview instanceof Bioregion;

    String pageRank = request.getParameter("rank");
    //String pageRank = taxaPage.getRank();
    //String georank = taxaPage.getGeorank();
    //A.log("taxonomicPage-body.jsp pageRank:" + pageRank);
    
    String pageType = "taxaPage";

    boolean displayGlobal = !isProject && (Rank.SPECIES.equals(pageRank)); // was: isGeolocale && 
    //A.log("taxonomicPage-body.jsp displayGlobal:" + displayGlobal + " pageRank:" + pageRank);
    //A.log("taxonomicPage-body.jsp isMuseum:" + isMuseum + " str:" + HttpUtil.getParamsString("museumCode", request) + " overview:" + overview.getClass());
     
    
    String title = "";
    String thisTarget = HttpUtil.getTarget(request);
    
    boolean isOnlyShowUnImaged = false;
    String isImaged = request.getParameter("isImaged");    
    if ((isImaged != null) && (isImaged.equals("false"))) {
      isOnlyShowUnImaged = true;
//      AntwebUtil.log("taxonomicPage-body.jsp 3 isImaged:" + isImaged);
    }
%>

<bean:define id="showNav" value="taxonomic"/>
<input id="for_print" type="text" value="AntWeb. Available from: <%= Html.escAttr(HttpUtil.getFullJspTarget(request)) %>">
<input id="for_web" type="text" value="URL: <%= Html.escAttr(HttpUtil.getFullJspTarget(request)) %>">

<div id="page_contents">

<%@ include file="/common/overviewHeading.jsp" %>

<% if (LoginMgr.isAdmin(request)) { %>
  <%-- the administrators' list of the place's parts: a tool, shown with "Edit page" (D-745) --%>
  <div class="aw_edit_only" id="admin-children-list">
  <% if (LoginMgr.isCurator(request)) { %>
  <%= overview.getChildrenListDisplay("valid", "list", pageRank) %>
  <% } else { %>
  <%= overview.getChildrenListDisplay("live", "list", pageRank) %>
  <% } %>
  </div>
<% } %>

</div>

<div class="page_divider taxonomic"></div>

<%
	// To avoid ConcurrentModificationException
	ArrayList<Taxon> childrenList = taxaPage.getChildren();
	int childrenCount = childrenList.size();
	Taxon[] childrenArray = new Taxon[childrenCount];
	childrenList.toArray(childrenArray);
    ArrayList<Taxon> children = new ArrayList<Taxon>(childrenList);

    //A.log("taxonomicPage-body.jsp 4 childrenCount:" + childrenCount);

	// Brian Fisher, 2026-10-30 and 2026-11-02: the header says what the list shows, its number the rows of the view
	// ("2,672 Valid species (of 6,960 species and morphospecies)", "116 Genera (valid and curated)"). StatusSet.listHeading.
	String childHeading = StatusSet.listHeading(taxaPage.getStatusSetStr(), childrenCount, Rank.getPluralRank(pageRank),
	    Rank.getPluralRank(pageRank), overview == null ? -1 : (request.getAttribute("placeViewTotals") instanceof int[] && ((int[]) request.getAttribute("placeViewTotals"))[1] >= 0
	        ? ((int[]) request.getAttribute("placeViewTotals"))[1] : overview.getSpeciesCount()), overview == null ? null : overview.getName(),
	    StatusSet.fossilSubfamilies(request));
	// a museum's Species are every species it holds (Brian Fisher, 27 Dec 2026, D-725)
	if (overview instanceof Museum && StatusSet.LIST_VALID.equals(taxaPage.getStatusSetStr())) childHeading = StatusSet.validHeadingOfMuseum(childHeading);
	// species, subspecies and morphospecies said apart (Brian Fisher, 28 Dec 2026, D-732)
	if ("species".equals(pageRank)) {
	    org.calacademy.antweb.home.PlaceNameGroups.Tally kindsOfList = org.calacademy.antweb.home.PlaceNameGroups.tally(children);
	    if (kindsOfList.species == childrenCount) childHeading = StatusSet.withKinds(childHeading, kindsOfList.species - kindsOfList.subspecies - kindsOfList.morphospecies, kindsOfList.subspecies, kindsOfList.morphospecies);
	}
	String childSizeStr = Html.esc(childHeading);
	// Brian Fisher, 23 Dec 2026 (15:10): All specimen names of a species list "counts species only, then says what else
	// is listed, for example "120 species · 14 names identified only to genus · 2 unidentifiable or unrecognized names".
	// The parts must add up to the rows shown." (home.PlaceNameGroups; until then "136 Species (all specimen names)")
	String childHeadAttrs = "";
	if (org.calacademy.antweb.home.PlaceNameGroups.headsAllNames(taxaPage.getStatusSetStr(), pageRank, overview == null ? null : overview.getName())) {
	    org.calacademy.antweb.home.PlaceNameGroups.Tally allNames = org.calacademy.antweb.home.PlaceNameGroups.tally(children);
	    childSizeStr = allNames.html();
	    childHeadAttrs = " id=\"all-names-head\" data-rows=\"" + allNames.total() + "\"";
	    if (request.getAttribute("onlyUnidentified") != null) {   // the list of the link under the header (D-728)
	        int records = (Integer) request.getAttribute("unidentifiedRecords");
	        childSizeStr = "<span id=\"unidentified-records\" data-n=\"" + records + "\">" + org.calacademy.antweb.home.PlaceNameGroups.records(records) + " " + request.getAttribute("unidentifiedWords") + "</span>";
	    }
	}

	// Genus and subfamily lists in All specimen names (the view a museum's lists open with): every genus recorded is counted, the
	// ones without a species-level identification are said after it and linked ("308 genera · 5 without species-level
	// identifications"; D-725, D-LST-14); under it a link to the specimens identified only to subfamily or family.
	String heldUrl = AntwebProps.getDomainApp() + "/taxonomicPage.do?" + (overview == null ? "" : overview.getParams()) + "&rank=genus&statusSet=" + StatusSet.LIST_ALL + "&genera=";
	Object heldOnly = request.getAttribute("heldOnly");
	org.calacademy.antweb.home.PlaceNameGroups.HeldTally held = org.calacademy.antweb.home.PlaceNameGroups.heldTally(overview,
	    taxaPage.getStatusSetStr(), pageRank, children, taxaPage.getGenusRows());
	if (held != null) {
	    if ("higher".equals(heldOnly)) {
	        int heldSpecimens = 0;
	        for (Taxon t : children) heldSpecimens += taxaPage.getGenusRows().subfamilyOnlySpecimens(t.getTaxonName());
	        childSizeStr = "<span id=\"held-higher\" data-n=\"" + heldSpecimens + "\">" + (heldSpecimens > 0 ? org.calacademy.antweb.home.PlaceNameGroups.records(heldSpecimens) : "Specimens") + " identified only to subfamily or family</span>";
	    } else
	    childSizeStr = heldOnly != null ? "<span id=\"held-no-species\" data-n=\"" + held.counted + "\">" + Formatter.commaFormat(held.counted) + (held.counted == 1 ? " genus" : " genera") + " without species-level identifications</span>" + (taxaPage.getGenusRows().specimensOf(children) > 0 ? " &middot; <span id=\"held-no-species-records\">" + org.calacademy.antweb.home.PlaceNameGroups.records(taxaPage.getGenusRows().specimensOf(children)) + "</span>" : "") : held.html(heldUrl + "nospecies");
	    childHeadAttrs = " id=\"held-head\" data-rows=\"" + children.size() + "\"";
	}

	// Q12 (Brian Fisher, 2026-10-22): "Unimaged" = no photo of the ant anywhere in AntWeb; a name whose specimens have only
	// label photos is unimaged (TaxaPage.findUnimaged, the rule of the API's /unimagedGeolocaleTaxa). Until then it meant
	// no image of the name from this place, labels included, and the header fell back to the list size when none (B21).
	java.util.Set<String> unimagedNames = taxaPage == null ? null : taxaPage.getUnimagedNames();
	String unImagedNote = "";
	if (isOnlyShowUnImaged && unimagedNames != null) {
	    int unImagedCount = 0;
	    for (Taxon child : childrenArray) {
	        if (unimagedNames.contains(child.getTaxonName())) ++unImagedCount;
	    }
	    childHeadAttrs = "";   // this header counts the unimaged rows, not the parts of All specimen names
	    // the words of the view (D-TAX-1): Valid and Fossil have no morphospecies; All specimen names has rows that are no taxa ("(indet)", unrecognized)
	    String unImagedView = StatusSet.listChoice(taxaPage.getStatusSetStr());
	    String unImagedWords = !"species".equals(pageRank) ? "Unimaged " + Rank.getPluralRank(pageRank)
	        : StatusSet.LIST_VALID.equals(unImagedView) ? "valid species and subspecies without images"
	        : StatusSet.LIST_FOSSIL.equals(unImagedView) ? "fossil species and subspecies without images"
	        : StatusSet.LIST_VETTED.equals(unImagedView) ? "taxa without images" : "names without images";
	    childSizeStr = "<span class=\"numbers\">" + unImagedCount + "</span> " + unImagedWords + " (out of <span class=\"numbers\">" + childrenCount + "</span>)";
	    unImagedNote = "<p id=\"unimaged-note\">Unimaged: no photo of the ant anywhere in AntWeb, from any place. A name whose specimens have only label photos counts as unimaged.</p>";
    }

	// The header in two lines (Brian Fisher, 2026-10-30): line 1 the header with the view buttons on the right; line 2
	// small links (List all specimens collected in <place>; Edit Species List for curators and administrators: any
	// curator may edit any place's or project's list, 2026-11-02). The notes on the list's sources, views and icons are
	// under "About this list" (a details element, web/common/taxonSetHeaderNotes.jsp). The view All specimen names
	// replaces "Names from: Specimens collected here"; specimen=true still opens it (TaxaPageAction).
	boolean canShowSpeciesListTool = false;
	String editSpeciesListUrl = null;
	String allSpecimensUrl = null;     // null: no link (a bot, or the Bolton World Catalog page)
	String allSpecimensLabel = null;
	if (overview instanceof Geolocale || overview instanceof Project) {
      canShowSpeciesListTool = overview.isCanShowSpeciesListTool(accessLogin) || LoginMgr.isAdmin(accessLogin);
      thisTarget = HttpUtil.removeParam(thisTarget, "specimen");
      if (canShowSpeciesListTool) {
        String searchCriteria = "";
        if (overview instanceof Geolocale) {
          // Encoded: a place name such as Cote d'Ivoire must not end the link early.
          if (overview instanceof org.calacademy.antweb.geolocale.Country) searchCriteria = "&refSpeciesListType=advSearch&doSearch=searchResults&country=" + Html.url(overview.getName());
          if (overview instanceof Adm1) searchCriteria = "&refSpeciesListType=advSearch&doSearch=searchResults&country=" + Html.url(((Adm1) overview).getParent()) + "&adm1=" + Html.url(overview.getName());
        }
        String mapSpeciesList1Name = (overview instanceof Adm1) ? "" + ((Adm1) overview).getId() : overview.getName();
        editSpeciesListUrl = AntwebProps.getDomainApp() + "/speciesListTool.do?mapSpeciesList1Name=" + Html.url(mapSpeciesList1Name) + searchCriteria + "&isFreshen=true";
      }
      // Public, as on the overview page (Brian 2026-10-20): the specimen records of this place, any name.
      // Only fields the search filters on; a project by its title, not its key (PlaceTaxonNotes, 2026-12-21).
      if (!HttpUtil.isBot(request)) {
        allSpecimensUrl = org.calacademy.antweb.PlaceTaxonNotes.allSpecimensUrl(overview);
        allSpecimensLabel = org.calacademy.antweb.PlaceTaxonNotes.allSpecimensLabel(overview);
      }
    }
%>

<div id="totals_and_tools_container">
    <div id="totals_and_tools">
      <div id="list-head" class="list-head">
        <h2 class="display_count"<%= childHeadAttrs %>><%= childSizeStr %></h2>
        <div id="list-choices" class="list-choices">
<%
      String statusSet = taxaPage.getStatusSetStr();
      String statusSetSize = taxaPage.getStatusSetSize();
      //A.log("taxonomicPage-body.jsp statusSetStr:" + statusSet + " statusSetSize:" + statusSetSize);
%>
        <%@ include file="/common/statusesDisplay.jsp" %>
        </div>
      </div>
      <div class="clear"></div>
        <%= unImagedNote %>
<%    if (held != null) { %>
      <div id="held-links" class="list-links"><% if (heldOnly != null) { %><a href="<%= Html.escAttr(heldUrl.substring(0, heldUrl.indexOf("&genera="))) %>">All genera</a><% } else if (request.getAttribute("higherRecords") instanceof Integer && (Integer) request.getAttribute("higherRecords") != 0) { int higherRecords = (Integer) request.getAttribute("higherRecords"); %><a id="held-higher-link" href="<%= Html.escAttr(heldUrl + "higher") %>"><%= higherRecords > 0 ? org.calacademy.antweb.home.PlaceNameGroups.records(higherRecords) : "Specimens" %> identified only to subfamily or family</a><% } %></div>
<%    }
      if (request.getAttribute("unidentifiedRecords") instanceof Integer) {   // species list, All specimen names (D-728)
        int unidentifiedRecords = (Integer) request.getAttribute("unidentifiedRecords");
        String speciesUrl = AntwebProps.getDomainApp() + "/taxonomicPage.do?" + overview.getParams() + "&rank=species&statusSet=" + StatusSet.LIST_ALL; %>
      <div id="unidentified-links" class="list-links"><% if (request.getAttribute("onlyUnidentified") != null) { %><a href="<%= Html.escAttr(speciesUrl) %>">All species</a><% } else if (unidentifiedRecords > 0) { %><a id="unidentified-link" data-n="<%= unidentifiedRecords %>" href="<%= Html.escAttr(speciesUrl + "&identified=genus") %>"><%= org.calacademy.antweb.home.PlaceNameGroups.records(unidentifiedRecords) %> <%= request.getAttribute("unidentifiedWords") %></a><% } %></div>
<%    } %>
<%    // Edit Species List is a curator tool: shown with "Edit page" (Brian Fisher 2026-12-29 18:13, D-745; the server
      // check of the tool itself is unchanged)
      boolean canEditDesc = false;
      String editField = "none";
      request.setAttribute("awEditOnlyIf", editSpeciesListUrl != null || LoginMgr.isAdmin(request));
      request.setAttribute("awEditStrip", editSpeciesListUrl != null ? "Editing tools are shown: Edit Species List." : "Editing tools are shown."); %>
<%@ include file="/common/editToggle.jsp" %>
<%    if (allSpecimensUrl != null || editSpeciesListUrl != null) { %>
      <div id="list-links" class="list-links">
<%      if (allSpecimensUrl != null) { %><a rel='nofollow' href='<%= Html.escAttr(allSpecimensUrl) %>' title='Every specimen record, under any name'><%= Html.esc(allSpecimensLabel) %></a><% } %>
<%      if (editSpeciesListUrl != null) { %><span class="aw_edit_only" id="edit-species-list"><% if (allSpecimensUrl != null) { %> &nbsp;|&nbsp; <% } %><a rel='nofollow' href='<%= Html.escAttr(editSpeciesListUrl) %>'>Edit Species List</a></span><% } %>
      </div>
<%    } %>
    </div>
    <div class="clear"></div>
</div>

<%@include file="/common/taxonSetHeaderNotes.jsp" %>
<%
  
  boolean isWithSpecimen = taxaPage.isWithSpecimen();
  // 2026-10-28: the place's specimens identified to genus only (the line under the species list)
  org.calacademy.antweb.home.GenusOnly genusOnly = taxaPage.getGenusOnly();
  // 2026-11-02: genus lists, the genus rows' numbers in the view (Species, Other specimens); species lists, the
  // place's specimens by name (source icons, the rows added from specimens)
  ListView.GenusRows genusRows = taxaPage.getGenusRows();
  // 2026-11-03 (B77): subfamily lists, the subfamily rows' Genera in the view (the genus rows of their browse pages)
  ListView.SubfamilyRows subfamilyRows = taxaPage.getSubfamilyRows();
  ListView.PlaceSpecimens placeSpecimens = taxaPage.getPlaceSpecimens();
  // 2026-11-03: All specimen names, the names removed from the list (marked "removed from the list (date)")
  java.util.Map<String, ListView.Removal> listDisputes = taxaPage.getDisputes();
%>

    <%@ include file="/taxonReportBody.jsp" %>

