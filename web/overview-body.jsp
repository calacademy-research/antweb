<%-- Body of every place page (country, island, adm1, region, subregion, bioregion, museum and project pages; their
     tiles pages adm1.jsp, country.jsp ...). For the request's overview (OverviewMgr.getOverview): the heading with
     Overview, Taxa and Images menus (common/overviewHeading.jsp), the statistics table (each number with its
     definition; request attribute placeImages), the place charts (chart/placeCharts.jsp: bars and progress, 2026-12-10),
     curator and admin sections, the page-text fields with [Edit] for curators and admins
     (common/descEdit/descEditFieldCK.jsp, imageDescEditField.jsp), and the map. A direct request of a place JSP
     prints "Invalid URL.  Direct JSP calls unsupported." (HttpUtil.isStaticCallCheck). Docs: docs/flows/places.md,
     docs/numbers.md rows 20 to 37. Tests: tests/e2e/test_place_pages.py, test_numbers_pages.py. --%><%@ page language="java" %>
<%@ page errorPage = "/error.jsp" %>
<%@ taglib uri="/WEB-INF/struts-bean.tld" prefix="bean" %>
<%@ taglib uri="/WEB-INF/struts-html.tld" prefix="html" %>
<%@ taglib uri="/WEB-INF/struts-logic.tld" prefix="logic" %>

<%@ page import = "org.calacademy.antweb.*" %>
<%@ page import = "org.calacademy.antweb.util.*" %>
<%@ page import = "org.calacademy.antweb.geolocale.*" %>
<%@ page import="org.calacademy.antweb.Formatter" %>
<%@ page import="org.calacademy.antweb.Utility" %>
<%@ page import="org.calacademy.antweb.Project" %>
<%@ page import="org.calacademy.antweb.upload.UploadFile" %>

<%@ page import="java.util.Hashtable" %>

<!-- overview-body.jsp -->
<%

    if (org.calacademy.antweb.util.HttpUtil.isStaticCallCheck(request, out)) return;

    java.util.Calendar today = java.util.Calendar.getInstance();
    int year = today.get(java.util.Calendar.YEAR);
  
    Overview overview = OverviewMgr.getOverview(request);
    String overviewType = overview.getTable();

    //A.log("overview-body.jsp overview:" + overview + " class:" + overview.getClass() ); // + " map:" + overview.getMap());

    Login accessLogin = LoginMgr.getAccessLogin(request);

    String mapType = "overview"; // Temporary. Used in googleMapInclude.jsp

    boolean isMuseum = (overview instanceof Museum);    
    boolean isGeolocale = (overview instanceof Geolocale);
    boolean isBioregion = (overview instanceof Bioregion);

    Hashtable desc = overview.getDescription();   
    //if (AntwebProps.isDevMode()) AntwebUtil.log("overview-body.jsp desc:" + desc);
    if (desc == null) desc = new Hashtable();

    String guiDefaultContent = AntwebProps.guiDefaultContent;  //AntwebProps.getProp("gui.default.content"); 
    String thisDesc = null;
    String descHeader = null;
    String descNotes = null;   

    boolean hasExtraPrivs = false;     

    String thisPageTarget = overview.getThisPageTarget();
    // The field open in the editor, or "none" (DescEditSafety: after a refused save, the same field again).
    String editField = DescEditSafety.activeEditField(request);
    // Only curators and administrators see [Edit] links and the editor.
    boolean canEditDesc = DescEditSafety.canEdit(accessLogin);
        
    if (canEditDesc && !"none".equals(editField)) { %>
<%@ include file="/common/descEdit/editorScripts.jsp" %>
 <% } 

%>

<div id="page_contents">
<%@ include file="/common/descEdit/descEditNotice.jsp" %>

<%@ include file="/common/overviewHeading.jsp" %>

<%-- Logged-in viewers see the page as visitors do (Brian Fisher 2026-12-11: "the logged in viewer sees an ugly screen
     ... click edit and the edit view is shown"). "Edit page" shows the tools (class aw_edit_only: Admin Info, Curator
     Info, [Edit] and history links, empty fields, image upload forms); the choice is kept per viewer (localStorage).
     The page opens editing when a field is open in the editor. Only hides: the server checks are those of each tool.
     Test: tests/unit/test_place_edit_toggle.py. --%>
<%  boolean awEditForced = !"none".equals(editField);
    boolean awCanEdit = canEditDesc || LoginMgr.isCurator(request) || LoginMgr.isAdmin(accessLogin); %>
<style>
body:not(.aw-editing) .aw_edit_only { display: none !important; }
#aw_edit_toggle { float: right; margin: -4px 0 6px 10px; padding: 5px 14px; border: 1px solid #2a6db0; border-radius: 16px; background: #fff; color: #1d4f80; font: inherit; font-weight: bold; cursor: pointer; }
body.aw-editing #aw_edit_toggle { background: #2a6db0; color: #fff; }
#aw_edit_strip { display: none; clear: both; margin: 4px 0 8px; padding: 6px 10px; background: #fff4d6; border: 1px solid #e0b84a; border-radius: 4px; font-size: 13px; }
body.aw-editing #aw_edit_strip { display: block; }
</style>
<% if (awCanEdit) { %>
<button type="button" id="aw_edit_toggle" aria-pressed="false">Edit page</button>
<div id="aw_edit_strip">Editing tools are shown: [Edit] links, Admin and Curator Info, empty fields. <a href="#" id="aw_edit_done">Done editing</a></div>
<script>
(function () {
  var KEY = 'aw.placeEdit', forced = <%= awEditForced ? "true" : "false" %>, on = forced;
  try { if (!forced) on = localStorage.getItem(KEY) === '1'; } catch (e) {}
  var btn = document.getElementById('aw_edit_toggle');
  function apply() {
    document.body.classList.toggle('aw-editing', on);
    btn.textContent = on ? 'Done editing' : 'Edit page';
    btn.setAttribute('aria-pressed', on ? 'true' : 'false');
  }
  function flip(e) { if (e) e.preventDefault(); on = !on; try { localStorage.setItem(KEY, on ? '1' : '0'); } catch (err) {} apply(); }
  btn.addEventListener('click', flip);
  document.getElementById('aw_edit_done').addEventListener('click', flip);
  apply();
})();
</script>
<% } %>

<%
    String childrenList = "";
    if (LoginMgr.isCurator(request)) {
      childrenList = overview.getChildrenListDisplay("valid", "overview", null);
    } else {
      childrenList = overview.getChildrenListDisplay("live", "overview", null);
    }

  if (overview instanceof Geolocale) {
    out.println(childrenList);
  }
%>

<br><br>

    <div class="page_divider project"></div>
    
  <div id="page_data">

    <div id="overview_data">

<%
  if (isBioregion) {
    out.println(childrenList + "<br>");
  }
%>


<% if (isMuseum) { %>
  <% String museumName = overview.getName();
     mapType = "museum";
     out.println("<h2>" + org.calacademy.antweb.util.Html.esc(overview.getTitle()) + "</h2>");
   }

  Geolocale geolocale = null;
  if (overview instanceof Geolocale) {
    geolocale = (Geolocale) overview;
    if (!geolocale.getIsValid() || !geolocale.getIsLive()) {
        String invalidStr = "<font color=red>This location is ";
		if (!geolocale.getIsValid()) {
		 invalidStr += "Invalid";
	    }
		if (!geolocale.getIsLive()) {
		  if (!geolocale.getIsValid()) invalidStr += ", not live.";
		  else invalidStr += "Not Live.";
	    }
	    
        Geolocale validGeolocale = null;
        if ("country".equals(geolocale.getGeorank()) || geolocale.isIsland()) {
          validGeolocale = GeolocaleMgr.getValidCountry(geolocale.getValidName());
        } else {
          validGeolocale = GeolocaleMgr.getValidAdm1(geolocale.getParent(), geolocale.getValidName());
        }

        invalidStr += "</font>";
        invalidStr += "<br>";        
        out.println(invalidStr);
    }
  }

   if (isGeolocale) {
     if (geolocale.getValidName() != null) {
       Geolocale validNameGeolocale = null;
       if (geolocale instanceof Country) {
         validNameGeolocale = GeolocaleMgr.getCountry(geolocale.getValidName());
       } else if (geolocale instanceof Adm1) {
         validNameGeolocale = GeolocaleMgr.getAdm1(geolocale.getValidName(), geolocale.getParent());
       }
       if (validNameGeolocale != null) out.println("<b>Valid Name:</b>&nbsp;<a href='" + AntwebProps.getDomainApp() + "/geolocale.do?id=" + validNameGeolocale.getId() + "'>" + validNameGeolocale.getName() + "</a><br>");
     }
     
     if (!"".equals(geolocale.getAlternatives())) out.println("<b>Alternative Place Names:</b>&nbsp;" + geolocale.getAlternatives());

     // Brian Fisher, 2026-11-11: an oceanic island with its own ant fauna is its own country; its specimens never count
     // toward the political parent. The parent's page says so, with a link (the wording: Country.ownPagesNote).
     if (geolocale instanceof Country && !geolocale.isIsland()) {
       String ownPagesNote = Country.ownPagesNote(GeolocaleMgr.getIslandsOf(geolocale.getName()));
       if (!"".equals(ownPagesNote)) out.println("<p id=\"own-islands-note\">" + ownPagesNote + "</p>");
     }

     mapType = "geolocale";
     if ("country".equals(geolocale.getGeorank())) {
       if (geolocale.isIsland()) {
            mapType = "Island";
       } else {
            mapType = "country";
       }
     } else {
       mapType = "adm1";
     }
   }
%>

<%
  // Each number is followed by what it counts (Brian Fisher, 2026-10-20). The rules are those of the
  // nightly counts: GeolocaleDb, ProjectDb, MuseumDb, BioregionDb, PlaceImageCountDb, CountDb.
  org.calacademy.antweb.home.PlaceImageCountDb.PlaceImages placeImages =
      (org.calacademy.antweb.home.PlaceImageCountDb.PlaceImages) request.getAttribute("placeImages");
  boolean isProjectOverview = (overview instanceof Project);
  // Port of Entry (Brian Fisher, 2026-10-22): a species list only, without specimen and image numbers (Project.isSpeciesListOnly).
  boolean isSpeciesListOnly = isProjectOverview && ((Project) overview).isSpeciesListOnly();
  String georank = isGeolocale ? geolocale.getGeorank() : null;
  boolean isListOnlyPlace = isGeolocale && geolocale.isCountedFromCountries();   // region or subregion
  String placeWord = "place";
  if (isGeolocale) {
    if (geolocale.isIsland()) placeWord = "island";
    else if ("adm1".equals(georank)) placeWord = "adm1";
    else if (georank != null) placeWord = georank;
  } else if (isBioregion) placeWord = "bioregion";
  else if (isMuseum) placeWord = "museum";
  else if (isProjectOverview) placeWord = "project";

  int imagesShown = overview.getImageCount();
  int imagedShown = overview.getImagedSpecimenCount();
  if (placeImages != null) {
    imagesShown = placeImages.allImages;
    imagedShown = placeImages.imagedSpecimens;
  }
%>
<%
  // Statistics table (Brian Fisher, 2026-10-20, "AntWeb Country Pages"): four sections, each number with
  // its definition. Rules are those of the nightly counts (GeolocaleDb, ProjectDb, MuseumDb, BioregionDb,
  // PlaceImageCountDb, CountDb). Each row carries data-stat and data-n for the tests.
  String pw = placeWord;
  boolean isAdm1 = isGeolocale && "adm1".equals(georank);
  String listName = "this " + pw + "'s AntWeb list";
  // Each Taxonomic diversity number opens its list (Brian Fisher, 2026-11-04; the Species number went to the admin
  // count report). The views are those of claude/antweb-list-design-rules.md ("The four views"): Subfamilies, Genera
  // and Species, subspecies and morphospecies open the default view Curated (valid names and curated morphospecies;
  // California 2026-11-04: Species 340 = "340 Species (valid and curated)"); Valid species opens the view Valid.
  // A museum (Brian Fisher, 27 Dec 2026, D-725: "for museums: it is an uncurated view to what they have"): its lists open
  // with All specimen names, and its numbers count every genus and species it holds.
  String listBase = AntwebProps.getDomainApp() + "/taxonomicPage.do?" + overview.getParams() + "&rank=";
  // The rule of these lines (Brian Fisher, 2026-11-11; docs/numbers.md, "The rule of the place page's list numbers"):
  //  1. Every number on a place page is the header of the list its link opens.
  //  2. The species lines are in the same order on every place page: first "Valid species and subspecies", then
  //     "Species, subspecies and morphospecies".
  //  3. "Valid species and subspecies" = the rows of the list's view Valid (statusSet=valid).
  //  4. "Species, subspecies and morphospecies" = the rows of the list's default view, Curated (statusSet=curated); a museum's: All specimen names (D-725).
  // The same lines and links on every place page. The AntCat list and Fossil Ants have the same two views, counted
  // with their fossil names (StatusSet.OWN_SET_CHOICES), so only their texts differ: no "living (non-fossil)" (Brian
  // Fisher: "fossil ants are fossil: how can you mention living in the same phrase"), and no mention of the view All
  // specimen names, which they do not have. Their Valid species is the stored list total of their view Valid
  // (PlaceViewTotalDb.VALID_SPECIES; Fossil Ants 856 valid names, 868 with its 12 morphospecies), not
  // valid_species_count (valid names that are not fossils: 3 on Fossil Ants, shown until 2026-11-11 beside a list of 868).
  boolean ownViews = org.calacademy.antweb.StatusSet.hasOwnStatusSets(overview.getName());
  String openView = "&statusSet=" + org.calacademy.antweb.StatusSet.defaultChoice(overview);   // Curated; a museum: all
  // Subfamilies, Genera and Species: the rows of the lists in the default view, counted by the daily update with the
  // list's own code (PlaceViewTotalDb, 2026-11-04); a place not counted yet shows its stored total.
  int[] viewTotals = (int[]) request.getAttribute("placeViewTotals");
  int generaShown = viewTotals != null && viewTotals[0] >= 0 ? viewTotals[0] : overview.getGenusCount();
  int speciesShown = viewTotals != null && viewTotals[1] >= 0 ? viewTotals[1] : overview.getSpeciesCount();
  int subfamiliesShown = viewTotals != null && viewTotals.length > 2 && viewTotals[2] >= 0 ? viewTotals[2] : overview.getSubfamilyCount();
  String subfamilyCell = "<a href=\"" + Html.escAttr(listBase + "subfamily" + openView) + "\">" + Formatter.commaFormat(subfamiliesShown) + "</a>";
  String genusCell = "<a href=\"" + Html.escAttr(listBase + "genus" + openView) + "\">" + Formatter.commaFormat(generaShown) + "</a>";
  // the two lists: the stored rows of their view Valid; not counted yet: no line (never valid_species_count there)
  int validShown = !ownViews ? overview.getValidSpeciesCount()
      : viewTotals != null && viewTotals.length > 3 ? viewTotals[3] : -1;
  String validCell = "<a href=\"" + Html.escAttr(listBase + "species&statusSet=" + org.calacademy.antweb.StatusSet.LIST_VALID) + "\">" + Formatter.commaFormat(validShown) + "</a>";
  // The words (Brian Fisher, 27 Dec 2026, D-726: "to me that phrase does not make sense"): no "(the number opens it)" and
  // no name of a view; one line above the table says that a number opens its list. His words of 16:00: a museum page "should describe the
  // collection and help visitors discover material of interest"; the numbers are holdings recorded in AntWeb.
  String statsIntro = isMuseum ? "These counts reflect the museum's specimens recorded in AntWeb."
      : isProjectOverview ? "These counts reflect this project's species list in AntWeb."
      : "This page documents the ants known from this " + pw + ". The counts reflect the specimens and published records in AntWeb.";
  // a museum whose lists are not counted by the rule of D-725 yet (until the first count after the release): its page
  // shows the totals of its record, which the lists may differ from, and says so (Brian Fisher, 17:50: the new wording
  // not "alongside incompatible old counts")
  boolean museumNotCounted = isMuseum && generaShown > 0 && (viewTotals == null || viewTotals[0] < 0);
  if (museumNotCounted) statsIntro += " <span id=\"museum-not-counted\">Genera and species are being counted again; until that is done they can differ from the lists.</span>";
  int[] held = isMuseum && request.getAttribute("museumHeld") instanceof int[] ? (int[]) request.getAttribute("museumHeld") : new int[] {-1, -1, -1, -1};
  String subfamiliesDef = "Valid subfamilies. Specimens identified only to family, and subfamily names not in AntCat, are not counted.";
  String generaDef = ownViews ? "Valid genera, and the morphogenera on the list."
      : isMuseum ? "Genera represented in the collection, including specimens identified only to genus."
          + (held[0] > 0 ? " " + Formatter.commaFormat(generaShown - held[0]) + " extant and " + Formatter.commaFormat(held[0]) + " fossil." : "")
      : "Valid genera, and morphogenera with a curated morphospecies here. Genera represented here only by specimens without species-level identifications are not counted; they are listed under All specimen names.";
  // a museum's fossil species are counted apart, so its line says extant (Brian Fisher, 27 Dec 2026, 17:50, D-731)
  String validName = isMuseum ? "Valid extant species and subspecies" : "Valid species and subspecies";
  String validDef = "Currently valid, formally named" + (ownViews ? "" : ", extant") + " species and subspecies on " + listName
      + ". Excludes morphospecies and unidentified taxa.";
  // species, subspecies and morphospecies said apart (Brian Fisher, 28 Dec 2026, D-732); only when they add up to the number shown
  int[] kinds = request.getAttribute("placeTaxonKinds") instanceof int[] ? (int[]) request.getAttribute("placeTaxonKinds") : null;
  if (kinds != null && kinds[0] + kinds[1] + kinds[2] != speciesShown) kinds = null;
  String kindsDef = kinds == null ? "" : "<span id=\"taxon-kinds\" data-species=\"" + kinds[0] + "\" data-subspecies=\"" + kinds[1] + "\" data-morphospecies=\"" + kinds[2] + "\">"
      + org.calacademy.antweb.util.TaxonWords.kinds(kinds[0], kinds[1], kinds[2]) + (isMuseum && held[3] > 0 ? "; " + Formatter.commaFormat(held[3]) + (held[3] == 1 ? " of the species and subspecies is a fossil" : " of the species and subspecies are fossils") : "") + "</span>. ";
  String speciesDef = kindsDef + (ownViews ? "Valid species and subspecies, and the morphospecies on the list."
      : isMuseum ? (kinds != null || held[2] < 0 ? "" : Formatter.commaFormat(held[2]) + (held[2] == 1 ? " valid extant species or subspecies, " : " valid extant species and subspecies, ") + Formatter.commaFormat(speciesShown - held[2] - Math.max(0, held[3])) + " morphospecies"
          + (held[3] > 0 ? " and " + Formatter.commaFormat(held[3]) + " valid fossil species" : "") + ". ") + "A museum page documents the collection, so every morphospecies is included, whether or not it is on a curated list."
      : "Valid species and subspecies, and curated morphospecies (morphospecies a curator has added to a list). "
          + (isProjectOverview ? "Other names are not counted; they" : "Other morphospecies are not counted, because codes assigned independently can stand for the same species; they")
          + " are listed under All specimen names, and their specimens are counted under Specimens.");
  String noSpeciesCell = "<a href=\"" + Html.escAttr(listBase + "genus" + openView + "&genera=nospecies") + "\">" + Formatter.commaFormat(held[1]) + "</a>";
  String speciesCount = Formatter.commaFormat(speciesShown);
  String speciesCell = "<a href=\"" + Html.escAttr(listBase + "species" + openView) + "\">" + speciesCount + "</a>";
  String introducedListLink = "<a href='" + AntwebProps.getDomainApp() + "/taxonomicPage.do?rank=species&project=introducedants'>introduced-species list</a>";

  boolean showEndemism = isBioregion || (isGeolocale && ("country".equals(georank) || isAdm1));
  String endemicCell = Formatter.commaFormat(overview.getEndemicSpeciesCount());
  String introducedCell = Formatter.commaFormat(overview.getIntroducedSpeciesCount());
  String endemicDef = "";
  String introducedDef = "";
  if (showEndemism) {
    if (isBioregion) {
      String bn = ((Bioregion) overview).getName();
      if (overview.getEndemicSpeciesCount() > 0) endemicCell = "<a href='" + AntwebProps.getDomainApp() + "/endemic.do?bioregionName=" + bn + "'>" + endemicCell + "</a>";
      if (overview.getIntroducedSpeciesCount() > 0) introducedCell = "<a href='" + AntwebProps.getDomainApp() + "/introduced.do?bioregionName=" + bn + "'>" + introducedCell + "</a>";
      endemicDef = "Valid species and subspecies recorded for this bioregion and no other bioregion in AntWeb. Excludes morphospecies, indetermined, unidentifiable and unrecognized names, fossils, and records of introduced populations. Endemism is calculated from AntWeb records only.";
      introducedDef = "Species introduced by humans that are not native to this bioregion, based on AntWeb's " + introducedListLink + ".";
    } else {
      int gid = ((Geolocale) overview).getId();
      if (overview.getEndemicSpeciesCount() > 0) endemicCell = "<a href='" + AntwebProps.getDomainApp() + "/endemic.do?geolocaleId=" + gid + "'>" + endemicCell + "</a>";
      if (overview.getIntroducedSpeciesCount() > 0) introducedCell = "<a href='" + AntwebProps.getDomainApp() + "/introduced.do?geolocaleId=" + gid + "'>" + introducedCell + "</a>";
      endemicDef = isAdm1
        ? "Valid species and subspecies recorded for this adm1 and no other adm1 in AntWeb. Excludes morphospecies, indetermined, unidentifiable and unrecognized names, fossils, and records of introduced populations. Endemism is calculated from AntWeb records only."
        : "Valid species and subspecies recorded for this country and no other country in AntWeb. Excludes morphospecies, indetermined, unidentifiable and unrecognized names, fossils, and records of introduced populations. Endemism is calculated from AntWeb records only.";
      introducedDef = "Species introduced by humans that are not native to this " + pw + "'s bioregion, based on AntWeb's " + introducedListLink + ".";
    }
  }

  // Brian Fisher, 24 Dec 2026 (PlaceSpecimens): the place page equals the search for the same place, one rule for every
  // kind of place: every ant specimen of the place that is not red-flagged, whatever its name ("(indet)", a
  // morphospecies no curator listed, a name AntCat does not know). Until then only the specimens under a name of the
  // place's list. A project has no place: the specimens of the names on its list, not red-flagged.
  String whateverName = ", under any name: species, morphospecies, specimens identified only to genus or family, and names not in AntCat. Red-flagged specimens are not counted.";
  String specimensFullDef;
  if (isListOnlyPlace) specimensFullDef = "Ant specimens collected in this " + pw + "'s countries" + whateverName + " Each specimen is counted once.";
  else if (isGeolocale) specimensFullDef = "Ant specimens collected in this " + pw + whateverName + " The same number as a search for this " + pw + ".";
  else if (isBioregion) specimensFullDef = "Ant specimens collected in this bioregion" + whateverName + " The same number as a search for this bioregion.";
  else if (isMuseum) specimensFullDef = "Ant specimens recorded as held by this museum" + whateverName + " The same number as a search for this museum.";
  else specimensFullDef = "Specimens, collected anywhere, of the species and subspecies on this project's list. Red-flagged specimens are not counted.";
  String fromWhere = isMuseum ? "held by this museum" : (isProjectOverview ? "of this project's species" : "from this " + pw);

  String specimenListLink = null;
  // The link passes only fields Advanced Search filters on (a museum: its code; a region, subregion or curated
  // project: region=, subregion=, project=, which the search reads since 2026-12-21; PlaceTaxonNotes.specimenSearchCriteria).
  if (!HttpUtil.isBot(request)) {
    String allSpecimensUrl = org.calacademy.antweb.PlaceTaxonNotes.allSpecimensUrl(overview);
    // 24 Dec 2026 (the place page equals the search): the link runs as the search page does, red-flagged specimens
    // left out (the search says how many and offers to show them), so it lists the records the number counts. Without
    // the option a link "runs as it did" and lists red-flagged specimens too (AdvancedSearch.redFlagOptionUsed).
    if (allSpecimensUrl != null) allSpecimensUrl += "&redFlagOption=" + org.calacademy.antweb.search.FieldValues.FORM_RED_FLAG;
    if (allSpecimensUrl != null) {
      specimenListLink = "<a rel=\"nofollow\" href=\"" + Html.escAttr(allSpecimensUrl) + "\">" + Html.esc(org.calacademy.antweb.PlaceTaxonNotes.allSpecimensLabel(overview)) + "</a>" + (isProjectOverview ? " (every record, under any name)" : " (the records counted above)");
    }
  }
  // Countries, islands and states: every name their specimens are filed under (the view All specimen names of the
  // species list, 2026-11-02; it replaces Show Specimen Taxa).
  if (specimenListLink != null && isGeolocale && geolocale.isCanShowSpecimenTaxa()) {
    String listParams = isAdm1
        ? "countryName=" + Html.url(geolocale.getParent()) + "&adm1Name=" + Html.url(geolocale.getName())
        : "countryName=" + Html.url(geolocale.getName());
    String specimenTaxaUrl = AntwebProps.getDomainApp() + "/taxonomicPage.do?rank=species&" + listParams + "&statusSet=" + org.calacademy.antweb.StatusSet.LIST_ALL;
    specimenListLink += "<br>Names of all specimens collected here, including those not on the list: <a id=\"specimen-taxa-link\" href=\"" + Html.escAttr(specimenTaxaUrl) + "\">All specimen names</a>.";
  }
  // 2026-12-21 (reviews; adm1.do?name=Abkhazia&country=Georgia): a place that is not live and has nothing recorded
  // gets one sentence, not a table of zeros with their definitions and empty charts.
  boolean emptyNotLive = isGeolocale && !geolocale.getIsLive() && overview.getSpecimenCount() == 0
      && speciesShown <= 0 && generaShown <= 0 && imagesShown <= 0;
%>
<% if (emptyNotLive) { %>
<p id="place-empty">No specimens in AntWeb are recorded from <%= Html.esc(overview.getName()) %>.</p>
<% } else { // a place with data, or live %>
<div id="place-stats" data-view-counted="<%= viewTotals != null && viewTotals[0] >= 0 %>"<% if (placeImages != null && !isSpeciesListOnly) { %> data-images="<%= placeImages.allImages %>" data-ant="<%= placeImages.antImages %>" data-labels="<%= placeImages.labelImages() %>" data-imaged="<%= placeImages.imagedSpecimens %>" data-label-only="<%= placeImages.labelOnlySpecimens %>"<% } %>>
<p id="place-stats-intro"><%= statsIntro %> Select a number to view the corresponding list.</p>
<table class="place_stats">
<tr class="ps_head"><th colspan="3">Taxonomic diversity</th></tr>
<tr data-stat="subfamilies" data-n="<%= subfamiliesShown %>"><td class="ps_name">Subfamilies</td><td class="ps_num"><%= subfamilyCell %></td><td class="ps_def"><%= subfamiliesDef %></td></tr>
<tr data-stat="genera" data-n="<%= generaShown %>"><td class="ps_name">Genera</td><td class="ps_num"><%= genusCell %></td><td class="ps_def"><%= generaDef %></td></tr>
<% if (held[1] > 0) { // a museum, D-725: "how can we know they actually have these exciting records that need to be studied" %>
<tr data-stat="genera-no-species" data-n="<%= held[1] %>" class="ps_sub"><td class="ps_name">Genera without species-level identifications</td><td class="ps_num"><%= noSpeciesCell %></td><td class="ps_def">Genera represented only by specimens that have not been assigned to a recognized species, subspecies or morphospecies.</td></tr>
<% } %>
<% if (validShown > 0) { %>
<tr data-stat="valid" data-n="<%= validShown %>"><td class="ps_name"><%= validName %></td><td class="ps_num"><%= validCell %></td><td class="ps_def"><%= validDef %></td></tr>
<% } %>
<tr data-stat="species" data-n="<%= speciesShown %>"><td class="ps_name">Taxa: species, subspecies and morphospecies</td><td class="ps_num"><%= speciesCell %></td><td class="ps_def"><%= speciesDef %></td></tr>
<% if (showEndemism) { %>
<tr class="ps_head"><th colspan="3">Endemism and introduced species</th></tr>
<tr data-stat="endemic" data-n="<%= overview.getEndemicSpeciesCount() %>"><td class="ps_name">Endemic</td><td class="ps_num"><%= endemicCell %></td><td class="ps_def"><%= endemicDef %></td></tr>
<tr data-stat="introduced" data-n="<%= overview.getIntroducedSpeciesCount() %>"><td class="ps_name">Introduced</td><td class="ps_num"><%= introducedCell %></td><td class="ps_def"><%= introducedDef %></td></tr>
<% } %>
<% if (isSpeciesListOnly) { %>
<tr class="ps_head"><th colspan="3">About this list</th></tr>
<tr data-stat="species-list-only"><td colspan="3" class="ps_def" id="port-of-entry-note">These are ant species that have been intercepted at ports of entry (for example in cargo or plant shipments). They are not established introductions, and they are not counted in any place total or in the introduced species list. This page lists the species only; it shows no specimen or image numbers.</td></tr>
<% } else { %>
<tr class="ps_head"><th colspan="3">Specimen holdings</th></tr>
<tr data-stat="specimens" data-n="<%= overview.getSpecimenCount() %>" data-counted="<%= org.calacademy.antweb.home.PlaceSpecimens.countedSinceStart() %>"><td class="ps_name">Specimens</td><td class="ps_num"><%= Formatter.commaFormat(overview.getSpecimenCount()) %></td><td class="ps_def"><%= specimensFullDef %><% if (specimenListLink != null) { %><br><%= specimenListLink %><% } %></td></tr>
<% if (placeImages != null) { %>
<tr data-stat="imaged" data-n="<%= placeImages.imagedSpecimens %>"><td class="ps_name">Imaged specimens</td><td class="ps_num"><%= Formatter.commaFormat(placeImages.imagedSpecimens) %></td><td class="ps_def">Specimens with at least one image of the ant.<% if (placeImages.labelOnlySpecimens > 0) { %> Excludes specimens with only label images (<span data-label-only-shown="<%= placeImages.labelOnlySpecimens %>"><%= Formatter.commaFormat(placeImages.labelOnlySpecimens) %></span> additional <%= placeImages.labelOnlySpecimens == 1 ? "specimen" : "specimens" %>).<% } %></td></tr>
<tr class="ps_head"><th colspan="3">Image documentation</th></tr>
<%-- 2026-10-27 (Brian Fisher): "Images" means images of the ant everywhere (ImageCounts); every file is "Image files". --%>
<tr data-stat="images" data-n="<%= placeImages.allImages %>"><td class="ps_name">Image files</td><td class="ps_num"><%= Formatter.commaFormat(placeImages.allImages) %></td><td class="ps_def">Every image file of specimens <%= fromWhere %>: images of the ant and label images.</td></tr>
<tr data-stat="ant-images" data-n="<%= placeImages.antImages %>" class="ps_sub"><td class="ps_name">Images</td><td class="ps_num"><%= Formatter.commaFormat(placeImages.antImages) %></td><td class="ps_def" id="image-breakdown">Images showing the ant<%= org.calacademy.antweb.home.PlaceImageCountDb.antViews(placeImages) %>.</td></tr>
<tr data-stat="label-images" data-n="<%= placeImages.labelImages() %>" class="ps_sub"><td class="ps_name">Label images</td><td class="ps_num"><%= Formatter.commaFormat(placeImages.labelImages()) %></td><td class="ps_def">Images showing specimen labels rather than the ant.</td></tr>
<% } else { %>
<% if (imagedShown != 0) { %>
<tr data-stat="imaged" data-n="<%= imagedShown %>"><td class="ps_name">Imaged specimens</td><td class="ps_num"><%= Formatter.commaFormat(imagedShown) %></td><td class="ps_def">Specimens with at least one image of the ant. Label images do not count.</td></tr>
<% } %>
<tr class="ps_head"><th colspan="3">Image documentation</th></tr>
<tr data-stat="images" data-n="<%= imagesShown %>"><td class="ps_name">Image files</td><td class="ps_num"><%= Formatter.commaFormat(imagesShown) %></td><td class="ps_def">Every image file of these specimens: images of the ant and label images.</td></tr>
<% } %>
<% } // not a species list only %>
</table>
<p id="place-stats-names"><%= org.calacademy.antweb.util.TaxonWords.noteHtml(AntwebProps.getDomainApp(), true) %></p>
</div>
<style>
#place-stats .place_stats { border-collapse: collapse; margin: 10px 0; width: 100%; max-width: 760px; }
#place-stats .place_stats th { text-align: left; padding: 10px 6px 4px; font-size: 1.05em; border-bottom: 1px solid #ccc; }
#place-stats .place_stats td { padding: 4px 6px; vertical-align: top; border-bottom: 1px solid #eee; }
#place-stats .ps_name { font-weight: bold; white-space: nowrap; }
#place-stats .ps_num { text-align: right; white-space: nowrap; font-variant-numeric: tabular-nums; }
#place-stats .ps_def { color: #555; font-size: 0.92em; }
#place-stats-names { margin: 4px 0 12px; max-width: 760px; color: #555; font-size: 0.92em; }
#place-stats-intro { margin: 10px 0 0; max-width: 760px; }
#place-stats .ps_sub .ps_name { font-weight: normal; padding-left: 20px; }
@media (max-width: 600px) { #place-stats .ps_name { white-space: normal; } }
</style>
<%-- charts, option A (2026-12-10): bars drawn on the server, no d3; right under the table since 2026-12-11 (design
     review: they came after the page text and the author) --%>
<div style="clear:both"></div>
<%@ include file="/chart/placeCharts.jsp" %>
<% } // emptyNotLive %>



<%
  if (HttpUtil.isOffline()) { %>
<br>Taxa:
		<ul>
			<li><a href="<%= AntwebProps.getDomainApp() %>/taxonomicPage.do?rank=subfamily&<%= overview.getParams() %>"><span class="numbers"></span> Subfamilies</a></li>
			<li><a href="<%= AntwebProps.getDomainApp() %>/taxonomicPage.do?rank=genus&<%= overview.getParams() %>"><span class="numbers"></span> Genera</a></li> 
			<li><a href="<%= AntwebProps.getDomainApp() %>/taxonomicPage.do?rank=species&<%= overview.getParams() %>"><span class="numbers"></span> Species</a></li> 
		</ul>
Images:
		<ul>
			<li><a href="<%= AntwebProps.getDomainApp() %>/taxonomicPage.do?rank=subfamily&<%= overview.getParams() %>&images=true">Subfamilies</a></li>  
			<li><a href="<%= AntwebProps.getDomainApp() %>/taxonomicPage.do?rank=genus&<%= overview.getParams() %>&images=true">Genera</a></li> 

		  <% if (overview.getSpeciesCount() < maxSpeciesCount) { // || LoginMgr.isCurator(request)) { %>                            
			<li><a href="<%= AntwebProps.getDomainApp() %>/taxonomicPage.do?rank=species&<%= overview.getParams() %>&images=true">Species</a></li> 
		  <% } else {  %>
			<li><%= Formatter.commaFormat(overview.getSpeciesCount()) %> Species</li>   <!--span class="numbers"></span -->
		  <% } %>                          
		</ul>
<% 
  }
  
  if (isMuseum) {
    Museum museum = (Museum) overview;
    String code = museum.getCode();
    
  		 out.println("<br><br><b>List of species with types at the museum: <a rel='nofollow' href='" + AntwebProps.getDomainApp() + "/advancedSearch.do?searchMethod=advancedSearch&advanced=true&ownedBy=" + code + "&types=on&redFlagOption=exclude&resultRank=species&output=list'>here</a></b>");
		 out.println("<br><b>List of type specimen records from the museum: <a rel='nofollow' href='" + AntwebProps.getDomainApp() + "/advancedSearch.do?searchMethod=advancedSearch&advanced=true&ownedBy=" + code + "&types=on&redFlagOption=exclude&resultRank=specimen&output=list'>here</a></b>");
  }

    // For the notes field
    String targetDo = overview.getTargetDo();
    String objectName = overview.getName();  // Used?

    if (LoginMgr.isCurator(request)) {
      // (No "Edit project settings" link for curators: editProject.do is for administrators, who get it under Admin Info.)
      if (overview instanceof Museum) { %>
        <div class="aw_edit_only">
        <br><br><h2>Curator Info</h2>
        Museum counts are computed daily and may not reflect most recent specimen uploads.

          <br><b><%= overview.getRecalcButton(request) %></b> (curators and admins: recounts this museum's specimens, images and taxa now instead of in the daily update; takes a few minutes)
        </div>
     <%
      }
    }

	if (LoginMgr.isAdmin(accessLogin)) { %>
	<div class="aw_edit_only">
	<br><br>
	<h2>Admin Info</h2>
	<%
       if (overview instanceof Project) { %>
         <a href="<%= AntwebProps.getDomainApp() %>/editProject.do?projectName=<%= overview.getName() %>">Edit Project</a><br>
    <% }
       if (overview instanceof Geolocale) { %>
         ID:<%= ((Geolocale) overview).getId() %>
         <br><a href="<%= AntwebProps.getDomainApp() %>/editGeolocale.do?id=<%= ((Geolocale) overview).getId() %>">Edit Geolocale</a><br>
    <% }

	   if (isGeolocale) {
		 out.println("Parent: " + geolocale.getParent());
         if (geolocale.isIsland()) {
        	out.println("<br>Country: " + geolocale.getCountry());
         }
		 out.println("<br>Bioregion: " + geolocale.getBioregion());
		 out.println("<br>Alt Bioregion: " + geolocale.getAltBioregion());
		 out.println("<br><b>Geo Data</b>");
		 out.println("<br>&nbsp;&nbsp;Centroid: " + geolocale.getCentroid());
		 out.println("<br>&nbsp;&nbsp;Centroid (Fixed): " + geolocale.getCentroidFixed());
		 out.println("<br>&nbsp;&nbsp;&nbsp;&nbsp;<b>Use</b>: " + geolocale.useCentroid());
		 out.println("<br>&nbsp;&nbsp;Bounding Box: " + geolocale.getBoundingBox());
		 out.println("<br>&nbsp;&nbsp;Bounding Box (Fixed): " + geolocale.getBoundingBoxFixed());
		 out.println("<br>&nbsp;&nbsp;&nbsp;&nbsp;<b>Use</b>: " + geolocale.useBoundingBox());
		 //out.println("<br><b>Admin Notes</b>: " + geolocale.getAdminNotes());
	   }

	   if (LoginMgr.isAdmin(request)) { %>

	   
         <br><b><%= overview.getRecalcButton(request) %></b> (recalculates all statistics on this page, including specimen and image counts, and redraws the charts using current records; also runs automatically each night; takes a minute or two)
         <% if ("geolocale".equals(overviewType)) { %>
         <br><b><%= overview.getGoogleMapFunctionLink() %></b><%= overview.getGoogleMapFunctionLinkDesc() %>
         <% } %>
	     <br>
	<% } %>
	</div>
<%  }

	%>

	<%-- the author was printed twice, here above the text and under Author (design review 2026-12-11) --%>
<%
    
    thisDesc = "contents"; 
    descHeader = "Contents"; 
    descNotes = ""; %>    
   <br><%@ include file="/common/descEdit/descEditFieldCK.jsp" %>

 <% thisDesc = "specimenImage1";
    descHeader = "Project Page Image 1"; %>
 <br><%@ include file="/common/descEdit/imageDescEditField.jsp" %>

 <% thisDesc = "specimenImage2";
    descHeader = "Project Page Image 2"; %>
 <%@ include file="/common/descEdit/imageDescEditField.jsp" %>

 <% thisDesc = "specimenImage3";
    descHeader = "Project Page Image 3"; %>
 <%@ include file="/common/descEdit/imageDescEditField.jsp" %>

 <% thisDesc = "authorImage";
    descHeader = "Author Image"; %>
 <%@ include file="/common/descEdit/imageDescEditField.jsp" %>

<%  thisDesc = "author"; 
    descHeader = "Author"; 
    descNotes = "";   %>
   <%@ include file="/common/descEdit/descEditFieldCK.jsp" %>

<%  thisDesc = "authorBio"; 
    descHeader = "Author Bio"; 
    descNotes = "";   %>
   <%@ include file="/common/descEdit/descEditFieldCK.jsp" %>

<%

String author = ""; 
String title = "";
String citeTarget = overview.getThisPageTarget();
if (overview instanceof Project) {
  Project project = (Project) overview;
  author = ((Project) overview).getAuthor();
  title = ((Project) overview).getTitle();
  mapType = "project";
} else {
  title = overview.getTitle(); //getName();
}
if (overview instanceof Bioregion) {
  mapType = "bioregion";
}
if (overview instanceof Geolocale) {
  author = ((Geolocale) overview).getAuthor();
}

%>
<input id="for_print" type="text" value="<%= org.calacademy.antweb.util.Html.esc(author) %>, (<%= year %>). AntWeb: Ants of <%= org.calacademy.antweb.util.Html.esc(title) %>. Available from: <%= org.calacademy.antweb.util.Html.esc(citeTarget) %>">
<input id="for_web" type="text" value="URL: <%= citeTarget %>">
<% // } %>

    </div> <!-- end page_contents -->

<%
// Use a Map object if defined (stored in object_map and loaded on server).
//   Otherwise use the centroid to map.
//     Otherwise use a map image.
if (!HttpUtil.isBot(request)) {
    //A.log("overview-body.jsp 1 overview:" + overview);

    if (overview instanceof LocalityOverview) {

      LocalityOverview localityOverview = (LocalityOverview) overview;
      Map map = localityOverview.getMap();

      // causes npe on server...
      //if (overview != null) A.log("overview-body.jsp 2 overview:" + overview);
      //A.log("overview-body.jsp 3 map:" + map);
      if (map != null) {
        //if (map.getGoogleMapFunction() != null) A.log("overview-body.jsp len:" + map.getGoogleMapFunction().length());

        String object = "localityOverview";
        if ("overview".equals(mapType)) {
          // Then we failed to assign the specific mapType.
          AntwebUtil.log("overview-body.jsp overview:" + mapType + " name:" + overview.getName());
        }
        //objectName is set above	

//A.log("mapType:" + mapType);
    %>
        <div class="left">
          <div class="small_map">
            <%@include file="/maps/googleMapPreInclude.jsp" %>  
            <%@include file="/maps/googleMapInclude.jsp" %>  
          </div>
        </div>
    <%  
      } else {

          String centroid = localityOverview.useCentroid();
          if (centroid != null  && !"".equals(centroid)) {
            //A.log("overview-body with centroid:" + centroid);
            LocalityOverview mapOverview = localityOverview; %>        
            <%@include file="/maps/includeMap.jsp" %>
       <% } else { 
            String mapImg = localityOverview.getMapImage();

            //A.log("overview-body map with mapImg:" + mapImg);
            if (mapImg != null && !"".equals(mapImg)) { %>
               <img src="<%= AntwebProps.getDomainApp() %>/image/<%= mapImg %>">
         <% }
          } 

      }
    }
} else {
// do nothing for bots.
}
%>

   </div> <!-- page_data -->
   
</div> <!-- overview_data -->

<%
 if (false && LoginMgr.isAdmin(request)) {
//A.log("Hi!");
 %>
(Admin only) Data flow : this page displays data from the geolocale_taxon table.
<% } %>