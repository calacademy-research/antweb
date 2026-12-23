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
%>

<bean:define id="showNav" value="taxonomic"/>

<%
   //AntwebUtil.log("error", "taxonomicPageImages-body.jsp title:" + title + " project:" + project);  

    // The shot view of the address (imgView=), Head when it names none; not a cookie (2026-12-21).
    String head = "h";
    String thumb_choice = PageScope.shot(request.getParameter(PageScope.IMG_VIEW));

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
    // Brian Fisher, 2026-10-30: the header names the status choice in the words of the list's header (StatusSet.listHeading):
    // "40 Valid species imaged (out of 98 valid species)", "80 Genera imaged (out of 116 valid genera and morphogenera)".
    String imagedHeading = Html.esc(StatusSet.imagedHeading(taxaPage.getStatusSetStr(), imagedChildrenCount, childrenCount,
        Rank.getPluralRank(pageRank), Rank.getSingularRank(Rank.getPluralRank(pageRank)), overview == null ? null : overview.getName(),
        StatusSet.fossilSubfamilies(request)));
%>

  <div id="totals_and_tools_container">
    <div id="totals_and_tools">
        <h2 class="display_count" data-imaged="<%= imagedChildrenCount %>" data-total="<%= childrenCount %>"><%= imagedHeading %></h2>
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
      // 2026-12-22 (Brian Fisher: "what about the map of specimen?"): three choices, as View images: Label, Map of
      // specimen (fourth=specimen: where the specimen of the row's photographs was collected), Map of species or genus.
      String fourthShown = ImageRowMaps.shown(thumb_choice, request.getParameter(ImageRowMaps.FOURTH));
      boolean fourthMapShown = ImageRowMaps.MAP.equals(fourthShown);
      boolean fourthSpecimenShown = ImageRowMaps.SPECIMEN.equals(fourthShown);
      String fourthTarget = HttpUtil.getTargetMinusParam(request, ImageRowMaps.FOURTH);
      String fourthMapTarget = ImageRowMaps.mapTarget(fourthTarget, ImageRowMaps.MAP);
      String fourthSpecimenTarget = ImageRowMaps.mapTarget(fourthTarget, ImageRowMaps.SPECIMEN);
      String fourthOn = " aria-current=\"true\""; %>
    <link rel="stylesheet" type="text/css" href="<%= AntwebProps.getDomainApp() %><%= org.calacademy.antweb.util.Asset.url(application, "/common/smallMap.css") %>">
    <div id="fourth_image" role="group" aria-label="Fourth image"><span>Fourth image:</span>
      <span class="fourth_switch"><a id="fourth_label" href="<%= Html.escAttr(fourthTarget) %>" rel="nofollow"<%= fourthMapShown || fourthSpecimenShown ? "" : fourthOn %> title="The specimen's label">Label</a><a id="fourth_specimen" href="<%= Html.escAttr(fourthSpecimenTarget) %>" rel="nofollow"<%= fourthSpecimenShown ? fourthOn : "" %> title="A small map of where the specimen in the photographs was collected, which may be elsewhere (shown with Shot: All)"><%= ImageRowMaps.SPECIMEN_LABEL %></a><a id="fourth_map" href="<%= Html.escAttr(fourthMapTarget) %>" rel="nofollow"<%= fourthMapShown ? fourthOn : "" %> title="A small map of where each <%= Rank.GENUS.equals(pageRank) ? "genus" : "species" %> was collected here (shown with Shot: All)"><%= ImageRowMaps.mapLabel(pageRank) %></a></span>
    </div>
<%  } %>
    <div class="clear"></div>
  </div>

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
<%  // The small maps of the rows (fourth=map, fourth=specimen): the places of every row from one query (TaxaPageAction,
    // ImageRowMaps.load, loadSpecimens), drawn as each row scrolls into view (common/smallMap.js, as View images).
    String rowMapsJson = (String) request.getAttribute("rowMapsJson");
    String rowMapsView = (String) request.getAttribute("rowMapsView");   // numbers only (ImageRowMaps.placeViewJson)
    if (rowMapsJson != null) { %>
<script id="row_maps_data" type="application/json"><%= rowMapsJson %></script>
<script src="<%= AntwebProps.getDomainApp() %><%= org.calacademy.antweb.util.Asset.url(application, "/common/smallMap.js") %>"></script>
<script>
(function () {
  var data = JSON.parse(document.getElementById('row_maps_data').textContent);
  var boxes = document.querySelectorAll('.row_map');
  var ofSpecimen = <%= ImageRowMaps.SPECIMEN.equals(request.getAttribute("rowMapsKind")) %>;
  // a small place: its box, the one view of every map of the page (ImageRowMaps.placeView); null for a large place
  var placeView = <%= rowMapsView == null ? "null" : rowMapsView %>;
  // cut: the page has more map points than its maps hold; the rows left out say so, and one line above the first
  // row counts them (a map of the specimen is never cut)
  var rowKeys = [];
  for (var k = 0; k < boxes.length; k++) rowKeys.push(boxes[k].getAttribute('data-key'));
  var notShown = ofSpecimen ? [] : AntwebSmallMap.notShownKeys(data, rowKeys);
  var notice = document.getElementById('row_maps_notice');
  var noticeLine = AntwebSmallMap.notShownNotice(notShown.length, boxes.length);
  if (notice && noticeLine) { notice.textContent = noticeLine; notice.style.display = ''; }
  for (var i = 0; i < boxes.length; i++) {
    var box = boxes[i], key = box.getAttribute('data-key'), pts = (data.points || {})[key];
    // one place: its surroundings stay in view (a species' place zoom 8, as the small maps of taxon pages; a
    // specimen's place, which may be anywhere, zoom 6, as View images' map of the specimen)
    if (pts && pts.length && ofSpecimen) { AntwebSmallMap.draw(box, { points: [], marker: pts[0], markerTip: key.toUpperCase(), zoomOne: 6 }); continue; }
    if (pts && pts.length) { AntwebSmallMap.draw(box, { points: pts, zoomOne: 8, view: placeView }); continue; }
    var note = document.createElement('div');
    note.className = 'row_map_note';
    if (ofSpecimen) { note.textContent = 'No coordinates for this specimen'; box.appendChild(note); box.parentNode.className += ' row_map_none'; continue; }
    if (data.cut) {
      // the words, then the row's own Bigger map link
      var words = document.createElement('span');
      words.textContent = AntwebSmallMap.NOT_SHOWN + ' ';
      var rowBig = box.parentNode.querySelector('.row_map_link a');
      if (rowBig) {
        var big = document.createElement('a');
        big.rel = 'nofollow';
        big.href = rowBig.href;
        big.textContent = 'Bigger map';
        words.appendChild(big);
      }
      note.appendChild(words);
      box.parentNode.className += ' row_map_cut';
    } else note.textContent = 'No georeferenced specimens here';
    box.appendChild(note);
  }
})();
</script>
<%  } %>
<%@ include file="/common/imagesDefinition.jsp" %>
</div>
