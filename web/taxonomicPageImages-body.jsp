<%-- Body of the list with images (taxonomicPage.do?images=true, TaxaPageAction): the place heading, the imaged
     count header in the words of the status choice, the status, view and caste choices, the names with no image
     (unImagedTaxa.jsp), one cell per name (taxonChildImageSet.jsp) and the images definition. Each name shows its
     best images in AntWeb, wherever collected. Reads the request attribute taxaPage. Docs: docs/flows/places.md. --%><%@ page language="java" %>
<%@ page errorPage = "/error.jsp" %>
<%@ page import="java.util.*" %>
<%@ page import="org.calacademy.antweb.*" %>
<%@ page import="org.calacademy.antweb.geolocale.*" %>
<%@ page import="org.calacademy.antweb.Utility" %>
<%@ page import="org.calacademy.antweb.util.*" %>
<%@ page import="org.calacademy.antweb.Taxon" %>
<%@ page import="org.calacademy.antweb.TaxaPage" %>
<%@ taglib uri="/WEB-INF/struts-bean.tld" prefix="bean" %>
<%@ taglib uri="/WEB-INF/struts-html.tld" prefix="html" %>
<%@ taglib uri="/WEB-INF/struts-logic.tld" prefix="logic" %>

<%
    if (org.calacademy.antweb.util.HttpUtil.isStaticCallCheck(request, out)) return;

    String pageRank = request.getParameter("rank");

    TaxaPage taxaPage = (TaxaPage) request.getAttribute("taxaPage");
    // the specimens of the names that are on the page without being on the list (ImagesAnywhere.tileCounts)
    if (taxaPage != null && taxaPage.getPlaceSpecimens() != null) request.setAttribute(PlaceTaxonNotes.PLACE_SPECIMENS, taxaPage.getPlaceSpecimens());
%>

<bean:define id="showNav" value="taxonomic"/>

<%
   //AntwebUtil.log("error", "taxonomicPageImages-body.jsp title:" + title + " project:" + project);  

    // The shot view of the address (imgView=), else the last choice, else Head (D-702).
    String head = "h";
    String thumb_choice = HttpUtil.shotView(request);

    // An overview is a Museum, Bioregion, Geolocale, (Project?).
    Overview overview = OverviewMgr.getOverview(request);
    //A.log("taxonomicPageImages-body.jsp overview:" + overview);

    boolean isOnlyShowUnImaged = false;
%>

<bean:define id="children" name="taxaPage" property="children"/>
<input id="for_print" type="text" value="AntWeb. Available from: <%= Html.escAttr(HttpUtil.getFullJspTarget(request)) %>">
<input id="for_web" type="text" value="URL: <%= Html.escAttr(HttpUtil.getFullJspTarget(request)) %>">

<div id="page_contents">

<%@ include file="/common/overviewHeading.jsp" %>
        
    </div>
    <div class="page_divider taxonomic"></div>

<% 
    ArrayList<Taxon> childrenList = taxaPage.getChildren();
    int childrenCount = childrenList.size();
    // Imaged = children with images (2026-10-21: the header printed childrenCount twice).
    int imagedChildrenCount = 0;
    // 2026-12-21: species without a caste choice are counted by the one rule of the place page (a specimen of the name,
    // anywhere in AntWeb, has an image of the ant; TaxaPage.findAntImaged), so this header, the "no image" line below
    // and the overview's "Species imaged" agree. Other views (a caste, genera, subfamilies): what the page shows.
    java.util.Set<String> ruleImaged = taxaPage.getAntImagedNames();
    for (Taxon imgChild : new ArrayList<Taxon>(childrenList)) {
        if (ImagesAnywhere.isImaged(imgChild, ruleImaged)) ++imagedChildrenCount;
    }
    // All specimen names (27 Dec 2026): "Dolichoderus (indet)" was counted as a species ("192 Species imaged (out of 274
    // species)", 191 and 273 species): only species count (D-NUM-5), the other names are said after them, as on the list.
    String imagedAlsoListed = "";
    int headImaged = imagedChildrenCount, headTotal = childrenCount;   // the header only: the pages of pictures keep every name
    boolean headSaysOtherNames = org.calacademy.antweb.home.PlaceNameGroups.headsAllNames(taxaPage.getStatusSetStr(), Rank.getSingularRank(Rank.getPluralRank(pageRank)), overview == null ? null : overview.getName());
    if (headSaysOtherNames) {
        ArrayList<Taxon> imagedNames = new ArrayList<Taxon>();
        for (Taxon c : new ArrayList<Taxon>(childrenList)) if (ImagesAnywhere.isImaged(c, ruleImaged)) imagedNames.add(c);
        org.calacademy.antweb.home.PlaceNameGroups.Tally listedNames = org.calacademy.antweb.home.PlaceNameGroups.tally(childrenList);
        org.calacademy.antweb.home.PlaceNameGroups.Tally imagedTally = org.calacademy.antweb.home.PlaceNameGroups.tally(imagedNames);
        headImaged = imagedTally.species;
        headTotal = listedNames.species;
        imagedAlsoListed = imagedTally.notSpeciesText();   // of the names with an image: those without are said by the line under it
    }
    // a museum's genera and subfamilies in All specimen names: as its list's header, without the placeholders (D-725)
    org.calacademy.antweb.home.PlaceNameGroups.HeldTally heldListed = org.calacademy.antweb.home.PlaceNameGroups.heldTally(overview, taxaPage.getStatusSetStr(), pageRank, childrenList, null);
    if (heldListed != null) {
        ArrayList<Taxon> heldNames = new ArrayList<Taxon>();
        for (Taxon c : new ArrayList<Taxon>(childrenList)) if (ImagesAnywhere.isImaged(c, ruleImaged)) heldNames.add(c);
        headImaged = org.calacademy.antweb.home.PlaceNameGroups.heldTally(overview, taxaPage.getStatusSetStr(), pageRank, heldNames, null).counted;
        headTotal = heldListed.counted;
    }
    // Brian Fisher, 2026-10-30: the header names the status choice in the words of the list's header (StatusSet.listHeading):
    // "40 Valid species imaged (out of 98 valid species)", "80 Genera imaged (out of 116 valid genera and morphogenera)".
    String imagedHeading = Html.esc(StatusSet.imagedHeading(taxaPage.getStatusSetStr(), headImaged, headTotal,
        Rank.getPluralRank(pageRank), Rank.getSingularRank(Rank.getPluralRank(pageRank)), overview == null ? null : overview.getName(),
        StatusSet.fossilSubfamilies(request)));
%>

  <div id="totals_and_tools_container">
    <div id="totals_and_tools" class="images_head">
        <h2 class="display_count" data-imaged="<%= headImaged %>" data-total="<%= headTotal %>"><%= imagedHeading %><% if (!imagedAlsoListed.isEmpty()) { %> <span id="imaged_also_listed">&middot; also listed: <%= Html.esc(imagedAlsoListed) %></span><% } %></h2>
        <p class="image_source_note">Each name is shown with its best images in AntWeb, which may be of a specimen collected elsewhere.</p>
<%
    if (false && overview instanceof Geolocale) { 
    %> <font color=red>Page Under Maintenance</font> <% 
    } 

      String statusSet = taxaPage.getStatusSetStr();
      String statusSetSize = taxaPage.getStatusSetSize();
      String browserParams = taxaPage.getBrowserParams();
      //A.log("browserParams:" + browserParams + " statusSetStr:" + statusSet + " statusSetSize:" + statusSetSize);
%>

        <%@ include file="/common/statusesDisplay.jsp" %>

<% 
    if (false && AntwebProps.isDevMode()) { 
%> &nbsp;&nbsp;&nbsp;<a href="<%= AntwebProps.getDomainApp() %>/fieldGuide.do?<%= taxaPage.getBrowserParams() %>">Field Guide</a> <% 
    }
%>

        <div id="thumb_toggle">

       <%
          String imagesTrueStr = "&images=true";  %>
        <%@ include file="/common/imageViewsDisplay.jsp" %>

	<%@ include file="/common/casteViewsDisplay.jsp" %>

    </div>
<%  // Fourth image (Brian Fisher, 2026-12-22, from the page of Mayotte): with Shot "All" each row shows head, profile,
    // dorsal and the label; this puts a small map of the row's species (or genus) within the place in the label's
    // place. The choice is in the address (fourth=map; Label when it names none). Species and genus views only
    // (ImageRowMaps.offered); the words and the look of View images' fourth column (common/smallMap.css).
    String fourthPlace = ImageRowMaps.placeCondition(overview == null ? null : overview.getSearchCriteria());
    // 2026-12-22 (visitor on staging): shown whatever the Shot (behind Shot "All" nobody found it; Head is the
    // default). The map choice opens Shot "All" with the map (imgView=a&fourth=map); Label keeps the Shot.
    if (ImageRowMaps.switchOffered(pageRank, fourthPlace)) {
      String fourthRows = pageRank;
      String fourthWhere = "here";
      String fourthShown = ImageRowMaps.shown(thumb_choice, request.getParameter(ImageRowMaps.FOURTH)); %>
    <%@ include file="/common/fourthImageSwitch.jsp" %>
<%  } %>
    <div class="clear"></div>
  </div>

	<% String unImagedChoice = taxaPage.getStatusSetStr(); %>
	<%@ include file="/unImagedTaxa.jsp" %>  

</div>


<div id="page_data">
<%-- One line above the first row when the page has too many map points and some rows have no map (filled by the
     script at the end of the page: AntwebSmallMap.notShownNotice). --%>
<% if (request.getAttribute("rowMapsJson") != null) { %>
<p id="row_maps_notice" style="display:none; clear:both; margin:8px 0; padding:6px 10px; border-left:4px solid #c8a200; background:#fff8dc;"></p>
<% } %>

<%
   if (childrenCount == 0) {
      out.println("No Children.");   
      //AntwebUtil.log("no children");
   }

   int childCount = 0;
   int imgCount = 0;
   int index = 0;
   int position = 0;
   int first = 1;
   int fourth = 4;
   
   
   // Hopefully, to avoid ConcurrentModificationException
   ArrayList<Taxon> childrenList2 = new ArrayList<Taxon>(childrenList);
   
   int i = 0;
   for (Taxon thisChild : childrenList2) { //childrenArray?) {


     //A.log("taxonomicPageImages-body.jsp child:" + thisChild );
     
     if ((!isOnlyShowUnImaged) || (!thisChild.getHasImages())) {
          
       //Taxon thisChild = (Taxon) child; 
       if (isOnlyShowUnImaged) {
         out.println(thisChild.getSubfamily() + " ");
       }
       String dagger = "";
       //AntwebUtil.log("taxonomicPage-body.jsp isFossil:" + ((Taxon)child).getIsFossil());
       
	   String maleSpecimen = thisChild.getDefaultSpecimen(Caste.MALE);                    
	   String workerSpecimen = thisChild.getDefaultSpecimen(Caste.WORKER);                    
	   String queenSpecimen = thisChild.getDefaultSpecimen(Caste.QUEEN);        

++i;

  %>
       <%@include file="/taxonChildImageSet.jsp" %>
  <% }

     // AntwebUtil.log("taxonomicPageImages-body childCount:" + childCount);
     ++childCount;
%>
<%
     int childDisplayCount = 50;

   }
   //A.log("taxonomicPageImages i:" + i);
%>
   
   

<input type="text" id="imaged_taxa_count" value="<%= imgCount %>" />
<div class="clear"></div>
<jsp:include page="/common/rowMaps.jsp" />
<%@ include file="/common/imagesDefinition.jsp" %>
</div>
