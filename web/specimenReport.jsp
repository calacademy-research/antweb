<%-- The specimen rows of a list: static include of showBrowse-body.jsp (browse.do of a species or subspecies),
     search/advancedSearchResults-body.jsp and collection-body.jsp. The sort form (worked by specimen_list.js), then
     one row per specimen with its code, name and the other columns, from the rows the including page chose. Docs:
     docs/flows/taxon-pages.md, docs/flows/search.md, docs/flows/specimen-and-image-pages.md (collection.do). Tests:
     tests/e2e/test_taxon_pages.py, test_search_pages.py. --%><%@ page import = "org.calacademy.antweb.Login" %>
<%@ page import = "java.util.ArrayList" %>
<%@ page import = "org.calacademy.antweb.search.SearchPaging" %>

<!-- specimenReport.jsp -->

<%
/*
Legacy Merge Sort: true

The sort will fail with: java.lang.IllegalArgumentException: Comparison method violates its general contract!
if the server is not configured to use Legacy Merge Sort.
To fix this proper would involve rewriting Species.sort().
*/

//AntwebUtil.log("specimenReport.jsp: MODE IS:" + mode);
    
int index = -1;
boolean isBrowsePage = false;
String target = HttpUtil.getTarget(request); 
String requestUri = HttpUtil.getRequestURI(request);
if ( (requestUri != null) && requestUri.contains("browse.do") ) isBrowsePage = true;
boolean isAdvancedSearchPage = false;
if (pageContainer.equals("advancedSearchResults")) isAdvancedSearchPage = true;
String for_chosen = "";

String sortedBy = (String) request.getParameter("sortBy");
// a pasted list of specimen codes (29 Dec 2026): in the pasted order until a sort is chosen (SearchPaging.listSort)
SearchPaging listPaging = isAdvancedSearchPage ? (SearchPaging) request.getAttribute("searchPaging") : null;
boolean codeListShown = listPaging != null && listPaging.isCodeList();
boolean pastedOrder = codeListShown && SearchPaging.PASTED.equals(listPaging.getSortBy());
if (pastedOrder) sortedBy = SearchPaging.PASTED;
if (sortedBy == null) {
  if (isAdvancedSearchPage) {
    sortedBy = "name";
  } else {
    sortedBy = "code";
  }
}

//A.log("specimenReport.jsp sortedBy:" + sortedBy); // + " name:" + name + " code:" + code);
%>

</style>
<![endif]-->
<logic:notPresent parameter="mode">
<div id="specimen_list_header_container">
<div id="specimen_list_header">

    <div id="thumb_toggle">
     <% if (isBrowsePage) { 
          // See basicLayout.jsp conditions for inclusion of necessary javascript code
          //A.log("specimenReport.jsp queryStringNoQestionMark:" + HttpUtil.getQueryStringNoQuestionMark(request));
          %>
          <form id="sortby">
            <input type="hidden" id="sortby_action" name="sortby_action" value="<%= AntwebProps.getDomainApp() %>/browse.do" />
            <%
            //A.log("specimenReport ADJUST DOCUMENTATION. This code is used.");
            /*
            Warning crazy here! Is this sortByExtras even used? See layout.jsp and layoutMobile and search on sortByExtras. Also see:
            specimen_list.js. Javascript is modifying the value of ns_sortby_extras. Very hard to debug.
            */
            //String sortByExtras = HttpUtil.getQueryStringNoQuestionMark(request);
            // Be nice if we could just do this here but the javascript needs to be contended with.
            //String targetMinusSort = HttpUtil.getTargetMinusParam(request, "sortOrder");
            String targetMinusSort = HttpUtil.getTargetMinusParam(request, "sortBy");
            String sortByExtras = HttpUtil.getAfterQuestionMark(targetMinusSort);

            %>
            <input type="hidden" id="ns_sortby_extras" name="b" value="<%= Html.escAttr(sortByExtras) %>" />
            <input type="hidden" id="show_tool" name="t" value="" />
            <span class="label">Sort by:</span>
            <select name="sortBy" id="sortBy_select">
     <% } else { %>
          <form id="sortby">
            <%-- A paged search sorts in the database: the sort runs the search again (advancedSearch.do). --%>
            <input type="hidden" id="sortby_action" name="sortby_action" value="<%= AntwebProps.getDomainApp() %><%= request.getAttribute("searchPaging") != null ? "/advancedSearch.do" : "/advancedSearchResults.do" %>" />
            <input type="hidden" id="sortby_extras" name="b" value="" />
            <input type="hidden" id="show_tool" name="t" value="" />
            <span class="label">Sort by:</span>
            <select name="sortBy" id="sortBy_select">
     <% } %>

        <% if (codeListShown) { %>
          <option value="pasted" <%= (pastedOrder ? "selected" : "") %>>Pasted order</option>
        <% } %>
          <option value="bioregion" <%= ("bioregion".equals(sortedBy) ? "selected" : "") %>>Bioregion</option>
          <option value="caste" <%= ("caste".equals(sortedBy) ? "selected" : "") %>>Caste</option>
          <option value="collectedby" <%= ("collectedby".equals(sortedBy) ? "selected" : "") %>>Collected By</option>
        <% if (!pageContainer.equals("collection")) { %>
          <option value="collection" <%= ("collection".equals(sortedBy) ? "selected" : "") %>>Collection</option>
        <% } %>
          <option value="datecollected" <%= ("datecollected".equals(sortedBy) ? "selected" : "") %>>Date Collected</option>
          <option value="country" <%= ("country".equals(sortedBy) ? "selected" : "") %>>Country</option>
          <option value="databy" <%= ("databy".equals(sortedBy) ? "selected" : "") %>>Data Provided By</option>
          <option value="determinedby" <%= ("determinedby".equals(sortedBy) ? "selected" : "") %>>Determined By</option>
          <option value="dna" <%= ("dna".equals(sortedBy) ? "selected" : "") %>>DNA Notes</option>
          <option value="elevation" <%= ("elevation".equals(sortedBy) ? "selected" : "") %>>Elevation</option>
          <option value="habitat" <%= ("habitat".equals(sortedBy) ? "selected" : "") %>>Habitat</option>
          <option value="latitude" <%= ("latitude".equals(sortedBy) ? "selected" : "") %>>Latitude</option>
          <option value="lifestage" <%= ("lifestage".equals(sortedBy) ? "selected" : "") %>>Life Stage</option>
          <option value="location" <%= ("location".equals(sortedBy) ? "selected" : "") %>>Location</option>
          <option value="locatedat" <%= ("locatedat".equals(sortedBy) ? "selected" : "") %>>Located At</option>
          <option value="longitude" <%= ("longitude".equals(sortedBy) ? "selected" : "") %>>Longitude</option>
          <option value="medium" <%= ("medium".equals(sortedBy) ? "selected" : "") %>>Medium</option>
          <option value="method" <%= ("method".equals(sortedBy) ? "selected" : "") %>>Method</option>
          <option value="microhabitat" <%= ("microhabitat".equals(sortedBy) ? "selected" : "") %>>Microhabitat</option>
          <!-- option value="museum" < %= ("museum".equals(sortedBy) ? "selected" : "") % >>Museum</option -->
          <option value="images" <%= ("images".equals(sortedBy) ? "selected" : "") %>>Number of Images</option>
          <option value="ownedby" <%= ("ownedby".equals(sortedBy) ? "selected" : "") %>>Owned By</option>
          <option value="code" <%= ("code".equals(sortedBy) ? "selected" : "") %>>Specimen Code</option>
          <option value="specimennotes" <%= ("specimennotes".equals(sortedBy) ? "selected" : "") %>>Specimen Notes</option>
          <!-- option value="subcaste" < %= ("subcaste".equals(sortedBy) ? "selected" : "") % >>Subcaste</option -->
        <% if (!pageContainer.equals("showBrowse")) { %>
            <option value="taxonname" <%= ("taxonname".equals(sortedBy) || "name".equals(sortedBy) ? "selected" : "") %>>Taxon Name</option>
        <% } %>
          <option value="type" <%= ("type".equals(sortedBy) ? "selected" : "") %>>Type Status</option>
          <option value="created" <%= ("created".equals(sortedBy) ? "selected" : "") %>>Uploaded</option>
          <!-- option value="uploadid" < %= ("uploadId".equals(sortedBy) ? "selected" : "") % >>Upload ID</option -->
        </select>

<%
          //A.log("specimenReport.jsp sortedBy:" + sortedBy);
          String addIn = "";
          // the arrow keeps the order shown: a search list without a sort is by taxon name (2026-12-21)
          if (request.getParameter("sortBy") == null) addIn = "&sortBy=" + (pastedOrder ? SearchPaging.PASTED : isAdvancedSearchPage ? "taxonname" : "code");
          if (sortedBy != null) {
            String sortImgLink = null;
            String sortOrder = (String) request.getParameter("sortOrder");
            if (sortOrder != null) {
              if (sortOrder.equals("up")) {
                sortImgLink = "<a href='" + Html.escAttr(HttpUtil.getTargetMinusParam(request, "sortOrder=up") + addIn) + "&amp;sortOrder=down'><img src='" + AntwebProps.getDomainApp() + "/image/downArrow.jpg' width=12></a>";
              } else {
                sortImgLink = "<a href='" + Html.escAttr(HttpUtil.getTargetMinusParam(request, "sortOrder=down") + addIn) + "&amp;sortOrder=up'><img src='" + AntwebProps.getDomainApp() + "/image/upArrow.jpg' width=12></a>";
              }
            } else {
              sortImgLink = "<a href='" + Html.escAttr(HttpUtil.getTargetMinusParam(request, "sortOrder=up") + addIn) + "&amp;sortOrder=down'><img src='" + AntwebProps.getDomainApp() + "/image/downArrow.jpg' width=12></a>";
            }
            //sortImgLink = HttpUtil.getTargetMinusParam(sortImgLink, "t"); // Does not seem to get rid of the extra &t= that are added by the sort drop down.
            if (sortImgLink != null) { %>
              <%= sortImgLink %>
         <% }
          }
         %>
        </form>
    </div>
    <div class="clear"></div> 
</div>
</div>
<div class="clear"></div>
</logic:notPresent>
<div id="domain" style="display:none;"><%= AntwebProps.getDomainApp() %></div>
<%
    String use_thumb = null; // new String();
    String the_cookie = "thumbs";
    Cookie the_cookies [] = request.getCookies ();
    Cookie reallyCookie = null;
       if (the_cookies != null) {
           for (Cookie theCookie : the_cookies) {
               if (theCookie.getName().equals(the_cookie)) {
                   reallyCookie = theCookie;
                   break;
               }
           }
    }
    if (reallyCookie == null) {
       use_thumb = "h";   
    } else {
       use_thumb = reallyCookie.getValue();   
    }
    //A.log("specimenReport.jsp use_thumb:" + use_thumb + " reallyCookie:" + reallyCookie);
    // the shot the address names (imgView=) comes first; else the one chosen last (cookie thumbs)
    if (request.getParameter("imgView") != null) use_thumb = org.calacademy.antweb.util.PageScope.shot(request.getParameter("imgView"));
    String choice_is = use_thumb;
    String profile = "p";
    String dorsal = "d";    
    String ventral = "v";    
    String label = "l";
    //String head = "h";

    boolean useShot = true;
    // This same code is in searchResultsByTaxon-body.jsp.
    if (use_thumb.equals(profile)) {
        choice_is = "Profile";
    } else if (use_thumb.equals(dorsal)) {
        choice_is = "Dorsal";
    } else if (use_thumb.equals(ventral)) {
        choice_is = "Ventral";
    } else if (use_thumb.equals(label)) {
        choice_is = "Label";
    } else if (use_thumb.equals("a")) {
        useShot = false;
    } else {
        choice_is = "Head";
    }
     
    if (isAdvancedSearchPage) { %> 

    <form id="theform" name="taxaFromSearchForm" method="POST"><%= org.calacademy.antweb.util.Csrf.field(request) %>
<%    
      Login srAccessLogin = LoginMgr.getAccessLogin(request);

      String username = null;
      if (srAccessLogin != null) {
        username = srAccessLogin.getName();
      } 
      // Compared with equals (2026-10-29): "!=" on strings was always true, so only visitors who were not logged
      // in kept their chosen view (shot) when they compared from a search.
      if (!("photo_review".equals(username) && Boolean.TRUE.equals(srAccessLogin.isUploadImages()))) { 

        if (useShot) { %>
    <input id="thumb_choice" type="hidden" name="shot" value="<%= Html.escAttr(choice_is) %>" checked>
     <% }
      }
    } else { %>
<form id="theform" name="browseForm" method="POST"><%= org.calacademy.antweb.util.Csrf.field(request) %>
<%
	  // Probably caused by direct JSP access.
	  if (taxon.toString() == null) {
	    AntwebUtil.log("specimenReport() Why is taxon.toString() null for:" + taxon.getTaxonName() + "");
	    // Correlates with getFullName being blank, and showTaxon below undefined.
	    // Happens: http://localhost/antweb/showBrowse.jsp?genus=tapinoma&species=melanocephalum&rank=species&project=floridaants
	    return;
	  }
%>

<input type="hidden" name="name" value="<bean:write name="showTaxon" property="name"/>">
<input type="hidden" name="rank" value="<bean:write name="showTaxon" property="rank"/>">
<logic:equal value="species" name="showTaxon" property="rank">
<input type="hidden" name="genus" value="<bean:write name="showTaxon" property="genus" />">
</logic:equal>
<input type="hidden" id="the_project" name="project" value="">

<% 
      if (useShot) { %>
<input id="thumb_choice" type="hidden" name="shot" value="<%= Html.escAttr(choice_is) %>" checked>
   <% } %>
<%  } // if advancedSearch or else

    if (taxon.getChildren() == null) {
      AntwebUtil.log("specimenReport.jsp taxon.getChildren() is null. No display of specimenReport for taxon:" + taxon);
      return;
    }

    // Paged advanced search list (advancedSearchResults-body.jsp): first row shown and the number of its first row.
    int srFirst = request.getAttribute("specimenReportFirst") instanceof Integer ? (Integer) request.getAttribute("specimenReportFirst") : 0;
    int srNumberOffset = request.getAttribute("specimenReportNumberOffset") instanceof Integer ? (Integer) request.getAttribute("specimenReportNumberOffset") : 0;

    // A type search (2026-12-21, Brian Fisher; TypeOf): each row has a line with its Protonym, its full Type status and
    // its Current valid name. From the request's own parameters, never the session.
    String srTypeOf = request.getParameter("typeOf");
    boolean srTypeSearch = isAdvancedSearchPage
        && org.calacademy.antweb.search.TypeOf.isTypeSearch(org.calacademy.antweb.TypeStatus.typesOrCategory(request.getParameter("types"), request.getParameter("typeCategory")), request.getParameter("type"), srTypeOf);

    // To avoid ConcurrentModificationException
    ArrayList<Taxon> specimenReportTaxa = taxon.getChildren();
    int specimenReportTaxaSize = specimenReportTaxa.size();
    Taxon[] specimenReportTaxaArray = new Taxon[specimenReportTaxaSize];
    specimenReportTaxa.toArray(specimenReportTaxaArray);
    //A.log("specimenReport.jsp specimenReportTaxaArray:" + specimenReportTaxaArray.length + " taxonChildren:" + taxon.getChildren().size());

%>
<%-- aw-list-scroll / aw-list: on narrow screens the rows scroll sideways inside this box instead of
     the whole page; see responsive.css. Plain divs at desktop width. --%>
<div class="aw-list-scroll aw-say-scroll"><div class="aw-list">
<%
 for (Taxon thisSpecimen : specimenReportTaxaArray) {
    Specimen thisChild = (Specimen) thisSpecimen;
    //AntwebUtil.log("specimenReport.jsp children code:" + ((Specimen) child).getCode() + " groupName:" + ((Specimen) child).getGroupName());

    ++index;
    //A.log("specimenReport.jsp index:" + index + " thisChild:" + thisChild);
    if (index >= srFirst && index <= limit) { // limit: set in showBrowse-body.jsp from Taxon.MAX_DISPLAY or override; srFirst: paged search list.

      // Note the advancedSearchResults-body.jsp also has a hardcoded 2000
      //A.log("specimenReport.jsp index:" + index); }

      //Specimen thisChild = (Specimen) child;
      String specimenDagger = "";
      if (thisChild.getIsFossil()) specimenDagger = "&dagger;";
      
      String specimenIntroduced = "";    
      if (thisChild.getIsIntroduced()) specimenIntroduced = "<a href='" + AntwebProps.getDomainApp() + "/common/distStatusDisplayPage.jsp' target='new'><img src='" + AntwebProps.getDomainApp() + "/image/redI.png' width='11' height='12' border='0' title='Introduced'></a>";    

      String redFlagged = "";
      // Will not happen. Not yet implemented in GenericSearch resultItem.
      if ("red".equals(thisChild.getFlag())) redFlagged = "<a title='Red Flag: " + org.calacademy.antweb.util.Html.escAttr(thisChild.getIssue()) + "'><font color=red>*</font></a>";
      // A row of a search that shows red-flagged specimens (Brian Fisher, 23 Dec 2026: "When shown, each row is marked
      // as red-flagged"): the word, written under the code (the rows of the taxon pages keep the star).
      String redFlaggedWord = "";
      if (isAdvancedSearchPage && thisChild.isRedFlagged()) {
          redFlagged = "";
          // (styled by search/resultTop.jsp, as Compare images' .ci_red_flag)
          redFlaggedWord = "<span class='red_flagged_mark'>" + org.calacademy.antweb.search.ResultCounts.RED_FLAGGED + "</span><br />";
      }
	  //A.log("specimenReport.jsp redFlagged:" + thisChild.getFlag());

      if (!thisChild.getName().equals("\"\"")) { 
          String moreData = "";
          if ((thisChild.getTypeStatus() != null) && !"".equals(thisChild.getTypeStatus())) moreData += "type:" + thisChild.getTypeStatus() + ", ";
          if ((thisChild.getUploadDate() != null) && !"".equals(thisChild.getUploadDate())) moreData += "uploadDate:" + thisChild.getUploadDate();
          //AntwebUtil.log("More data:" + moreData);
          /* It seems that childrenCount is > -1 with no mode and = 0 with a mode */ 
          if (isBrowsePage) {
            for_chosen = thisChild.getName();
          }
          if (isAdvancedSearchPage) {
            for_chosen = new Integer(index).toString();
          }
	      //A.log("specimenReport.jsp thisChild.getImageCount:" + ((Taxon) thisChild).getImageCount());

          if (thisChild.getChildrenCount() < 0) {
%>
            <!-- logic:lessThan name="thisSpecimen" property="childrenCount" value="0" --> 
            <!-- specimenReport.jsp search and specimen list -->
<%          // no-photos mark exactly where the row says "No Images": a specimen with label images only is not marked (2026-10-30)
            boolean srNoPhotos = !thisChild.getHasImages()
                && !(thisChild instanceof Specimen && ((Specimen) thisChild).getLabelImageCount() > 0);
            // 2026-11-17: a red-flagged specimen keeps its photos but is not counted as imaged (2026-11-09 rule); the row
            // says so to the tests (data-red-flag), which recount the header's "(M imaged)" from the rows.
            boolean srRedFlag = thisChild instanceof Specimen && ((Specimen) thisChild).isRedFlagged(); %>
            <div class="specimen_layout<% if (srNoPhotos) { %> no_photos<% } %>"<% if (srRedFlag) { %> data-red-flag="1"<% } %>>
                <div class="sd_checkbox">
                <% String indexNote = "";
                   if (LoginMgr.isAdmin(request)) indexNote = (srNumberOffset + index + 1) + ".&nbsp;&nbsp;";
                %>
                    <b><%= indexNote %></b><span class="sdcb<% if (srNoPhotos) { %> np<% } %>"><input type="checkbox" class="thecb" name="chosen" value="<%= Html.escAttr(for_chosen) %>"></span>
                </div>
                <div class="sd_data">
                    <div class="sd_specimen_code">
                        <%= specimenDagger %><%= specimenIntroduced %><%= redFlagged %>
                        <a href="<%= AntwebProps.getDomainApp() %>/specimen.do?code=<%= Html.escAttr(Html.url(thisChild.getName())) %>"><span class="
                          <%= ("code".equals(sortedBy) ? "sorted_by" : "") %>"><%= Html.esc(thisChild.getPrettyName()) %></span></a><br />
                            <%= redFlaggedWord %><span class="<%= ("images".equals(sortedBy) ? "sorted_by" : "") %>">

                   <% if (thisChild instanceof Specimen) {
                        // 2026-10-27 (Brian Fisher): images of the ant + label images, "5 Images + label" (ImageCounts). %>
                                 <%= ((Specimen) thisChild).getImagesText() %>

                          <%  // Not sure if this functionality is ever reached. 
                      } else {
                        AntwebUtil.log("specimenReport functionality not deprecated!!!!!!");
                        if (((Taxon) thisChild).getTaxonSet().getImageCount() > 0) { %>
                          <a href="<%= AntwebProps.getDomainApp() %>/specimenImages.do?name=<%= thisChild %>">
                            <%= ((Taxon) thisChild).getTaxonSet().getImageCountStr() %>
                          </a>              
                     <% } else { %>
                            <%= ((Taxon) thisChild).getTaxonSet().getImageCountStr() %>              
                     <% }
                      } // is Specimen %>
                        </span>
                    </div>
                    <%
                      if (!pageContainer.equals("showBrowse")) {
                       %>
                      <div class="sd_specimen_name"><%@include file="/common/statusDisplayChild.jsp" %><a href="<%= AntwebProps.getDomainApp() %>/description.do?<%= thisChild.getBrowserParams() %>"><span class="<%= ("name".equals(sortedBy) || "taxonname".equals(sortedBy) ? "sorted_by" : "") %>"><%= org.calacademy.antweb.util.SciName.specimenHtml(thisChild.getGenus(), new Formatter().capitalizeFirstLetter(thisChild.getSimpleName())) %></span></a></div>
                   <% } else { %>
                      <div class="sd_specimen_name">&nbsp;</div>
                   <% } %>

                   <% if (!pageContainer.equals("collection")) {
                        String collectionCode = thisChild.getCollectionCode();
                        String collectionCodeLink = collectionCode;
                        if (null == collectionCode) {
                           collectionCodeLink = "";
                        } else {
                           collectionCodeLink = "<a href=\"" + AntwebProps.getDomainApp() + "/collection.do?name=" + Html.escAttr(Html.url(collectionCode)) + "\">" + Html.esc(collectionCode) + "</a>";
                           // if (collectionCode == null) A.log("collectionCode:" + collectionCode + " collectionCodeLink:" + collectionCodeLink);
                        }
                   %>
                      <div class="sd_collection_code"><span class="<%= ("collection".equals(sortedBy) ? "sorted_by" : "") %>">Collection: <%= collectionCodeLink %></span></div>
                   <% } else { %>
                      <div class="sd_specimen_name">&nbsp;</div>
                   <% } %>

                    <div class="sd_location">
                   <%
                     String infoType = null;
                     if ("location".equals(sortedBy)) infoType = "locality";
                     if ("country".equals(sortedBy)) infoType = "country";

                     String localityInfo = ((Specimen) thisChild).getLocalityInfoString(infoType);
                  %>

                     <span class="<%= ("location".equals(sortedBy) ? "sorted_by" : "") %>">Location: <%= localityInfo %></span>

                     <% // A.log("specimenReport.jsp localityInfo:" + localityInfo); %>

                     <div class="clear"></div>
                    </div>
<%                  // Nothing unless both coordinates are there (2026-12-21: a specimen without them showed "°,°").
                    boolean srHasPoint = !Utility.notBlankValue(thisChild.getDecimalLatitude()).isEmpty() && !Utility.notBlankValue(thisChild.getDecimalLongitude()).isEmpty(); %>
                    <div class="sd_latlong" title="Latitude/Longitude"><% if (srHasPoint) { %><span class="<%= ("latitude".equals(sortedBy) ? "sorted_by" : "") %>"><%= Html.esc(Utility.notBlankValue(thisChild.getDecimalLatitude())) %></span>&deg;, <span class="<%= ("longitude".equals(sortedBy) ? "sorted_by" : "") %>"><%= Html.esc(Utility.notBlankValue(thisChild.getDecimalLongitude())) %>&deg;</span><% } else { %>&nbsp;<% } %></div>
                    <div class="sd_elevation"><span class="<%= ("elevation".equals(sortedBy) ? "sorted_by" : "") %>"><% if (Utility.notBlank(thisChild.getElevation())) { %>Elevation: <%= Html.esc(thisChild.getElevation()) %>m<% } %></span></div>
                    <div class="clear"></div>
                </div>
                <div class="clear"></div>
            <% 
                      if ("specimen".equals(thisChild.getRank())) {
                        int maxStrLength = 24;
                        //A.iLog("specimenReport.jsp results:" + ((Specimen)child).getDateCollectedStart());

            %>
                <div class="sd_subdata">
                    <div class="sd_subdata_items">
                     <% String habitatStr = ((Specimen) thisChild).getHabitat();
                        if (habitatStr != null && habitatStr.length() > maxStrLength) habitatStr = habitatStr.substring(0, maxStrLength) + "...";
                         %>
                        <span class="<%= ("habitat".equals(sortedBy) ? "sorted_by" : "") %>">Habitat: <%= Html.esc(Utility.notBlankValue(habitatStr)) %></span><br />
                        <span class="<%= ("microhabitat".equals(sortedBy) ? "sorted_by" : "") %>">Microhabitat: <%= Html.esc(Utility.notBlankValue(thisChild.getMicrohabitat())) %></span><br />
                     <% String specNotes = ((Specimen) thisChild).getSpecimenNotes();
                        if (specNotes != null && specNotes.length() > maxStrLength) specNotes = specNotes.substring(0, maxStrLength) + "...";
                        %>
                        <span class="<%= ("specimennotes".equals(sortedBy) ? "sorted_by" : "") %>">Notes: <%= Html.esc(Utility.notBlankValue(specNotes)) %></span><br />
                        <span class="<%= ("medium".equals(sortedBy) ? "sorted_by" : "") %>">Medium: <%= Html.esc(Utility.notBlankValue(thisChild.getMedium())) %></span><br />
                    </div>
                    <div class="sd_subdata_items">      
                        <span class="<%= ("collectedby".equals(sortedBy) ? "sorted_by" : "") %>">Collected By: <%= Html.esc(Utility.notBlankValue(thisChild.getCollectedBy())) %></span><br />
<% //A.log("specimenReport.jsp code:" + thisChild.getCode() + " sortedBy:" + sortedBy + " dateCollectedStart:" + thisChild.getDateCollectedStart()); %>
                        <span class="<%= ("datecollected".equals(sortedBy) ? "sorted_by" : "") %>">Date Collected: <%= Html.esc(Utility.notBlankValue(thisChild.getDateCollectedStart())) %></span><br />
                        <span class="<%= ("created".equals(sortedBy) ? "sorted_by" : "") %>">Uploaded: <%= org.calacademy.antweb.util.DateUtil.day(thisChild.getCreated()) %></span><br />
                        <% String groupLink = "";
                           if (thisChild.getGroup() != null) groupLink = thisChild.getGroup().getLink();   // a specimen without a group no longer breaks the list (2026-10-29)
                           //groupLink = thisChild.getGroupName();
                        %>
                        <span class="<%= ("databy".equals(sortedBy) ? "sorted_by" : "") %>">Data Provided By: <%= Utility.notBlankValue(groupLink) %></span>
                    </div>
                     <% //A.log("specimenReport.jsqp code:" + ((Specimen)thisChild).getCode() + " created:" + ((Specimen)thisChild).getCreated()); %>
                    <div class="sd_subdata_items">
                        <span class="<%= ("ownedby".equals(sortedBy) ? "sorted_by" : "") %>">Owned By: <%= thisChild.getOwnedByLink() %></span><br />

                        <span class="<%= ("locatedat".equals(sortedBy) ? "sorted_by" : "") %>">Located At: <%= thisChild.getLocatedAtLink() %></span><br />
                        <span class="<%= ("determinedby".equals(sortedBy) ? "sorted_by" : "") %>">Determined By: <%= Html.esc(Utility.notBlankValue(thisChild.getDeterminedBy())) %></span><br />
                    </div>
                    <div class="sd_subdata_items">
                        <span class="<%= ("method".equals(sortedBy) ? "sorted_by" : "") %>">Method: <%= Html.esc(Utility.notBlankValue(thisChild.getMethod())) %></span><br />
                        <span class="<%= ("dna".equals(sortedBy) ? "sorted_by" : "") %>">DNA Notes: <%= Html.esc(Utility.notBlankValue(thisChild.getDnaExtractionNotes())) %></span><br />
                        <span class="<%= ("bioregion".equals(sortedBy) ? "sorted_by" : "") %>">Bioregion: <% if (!Utility.isBlank(((Specimen) thisChild).getBioregion())) { %><%= Html.esc(((Specimen) thisChild).getBioregion()) %><% } %></span><br />
                    </div>
                    <div class="sd_subdata_items">
                        <% if (!srTypeSearch) { %><span class="<%= ("type".equals(sortedBy) ? "sorted_by" : "") %>">Type Status: <% if (thisChild.getIsType()) { %><img style="top:1px;position:relative;" src="<%= AntwebProps.getDomainApp() %>/image/has_type_status_icon.png"><% } %> <%= org.calacademy.antweb.util.SpecimenShow.typeStatusCell(thisChild.getTypeStatus()) %></span><br /><% } %>
                        <% // A.log("specimenReport.jsp sortedBy:" + sortedBy); %>
                        <span class="<%= ("lifestage".equals(sortedBy) ? "sorted_by" : "") %>">Life Stage: <%= Html.esc(Utility.notBlankValue(new Formatter().capitalizeFirstLetter((String) thisChild.getLifeStage()))) %></span><br />
                        <span class="<%= ("caste".equals(sortedBy) ? "sorted_by" : "") %>">Caste: <%= Html.esc(Utility.notBlankValue(new Formatter().capitalizeFirstLetter((String) thisChild.getCaste()))) %></span><br />
                        <span class="<%= ("caste".equals(sortedBy) ? "sorted_by" : "") %>">Subcaste: <%= Html.esc(Utility.notBlankValue(new Formatter().capitalizeFirstLetter((String) thisChild.getSubcaste()))) %></span><br />
                    </div>
                 <% if (srTypeSearch) { %>
                    <div class="sd_type_line" style="clear:both; display:flex; flex-wrap:wrap; gap:2px 24px; padding:3px 0 0;">
                        <span class="sd_protonym" style="flex:1 1 220px;">Protonym: <%= Html.esc(org.calacademy.antweb.search.TypeOf.protonym(thisChild.getTypeStatus(), srTypeOf, thisChild.getTaxonName())) %></span>
                        <span class="sd_type_status <%= ("type".equals(sortedBy) ? "sorted_by" : "") %>" style="flex:2 1 320px;">Type status: <% if (thisChild.getIsType()) { %><img style="top:1px;position:relative;" src="<%= AntwebProps.getDomainApp() %>/image/has_type_status_icon.png" alt=""><% } %> <%= org.calacademy.antweb.util.SpecimenShow.typeStatusCell(thisChild.getTypeStatus()) %></span>
                        <span class="sd_current_valid" style="flex:1 1 220px;">Current valid name: <%= org.calacademy.antweb.search.TypeOf.currentValidLink(thisChild.getTaxonName(), thisChild.getStatus()) %></span>
                    </div>
                 <% } %>
                </div>
                   <% } // "specimen".equals(thisChild.getRank() %>

            <div class="clear"></div>
            </div>
<%
          } %>
<!-- /logic:lessThan -->

       <% if (thisChild.getChildrenCount() > -1) { %>
            <!-- and now for the browse -->
            <%@include file="/common/statusDisplayChild.jsp" %>
         <% if ("specimen".equals(thisChild.getRank())) { %>            
                <%= specimenDagger %>&nbsp<%= specimenIntroduced %>&nbsp;
                <div class=browse_col_one><a href="specimen.do?name=<%= Html.escAttr(Html.url(thisChild.getName())) %>">
         <% } else { 
                if (thisChild.getHasImages()) {
         %>
                    <div class=browse_span_col><a href="description.do?<%= thisChild.getBrowserParams() %>">
                    <img src="<%= AntwebProps.getDomainApp() %>/image/has_photo.gif" border="0" title="<%= Html.escAttr(((Specimen) thisChild).getImagesText().replaceAll("<[^>]+>", "")) %>"></a>
             <% } else { %>
                    <div class=browse_span_col><img src="<%= AntwebProps.getDomainApp() %>/image/no_photo.gif" border="0">
             <% } 
                if (thisChild.getChildrenCount() > 0) { %>
                    <a href="<%= AntwebProps.getDomainApp() %>/description.do?<%= thisChild.getBrowserParams() %>">
             <% } %>
         <% } %>
            <%= Html.esc(thisChild.getPrettyName()) %>

            <!-- Close the anchor tag -->
         <% if ("species".equals(thisChild.getRank()) || "specimen".equals(thisChild.getRank())) { %>
                </a>
         <% } %>
         <% if (!"species".equals(thisChild.getRank()) && !"specimen".equals(thisChild.getRank()) && thisChild.getChildrenCount() > 0) { %>
                </a>
         <% } %>
         <% if (!"specimen".equals(thisChild.getRank())) { %>
                &nbsp;&nbsp;&nbsp;<a href="<%= AntwebProps.getDomainApp() %>/browse.do?<%= thisChild.getBrowserParams() %>"><img src="<%= AntwebProps.getDomainApp() %>/image/browse_icon.png" border=0 alt="Browse"/></a></div>
         <% } %>
        <div id=col_line><hr></hr></div>
       <% } // childrenCount > -1 %>
  <%  } else { // Name is not empty quotes
        if (AntwebProps.isDevMode()) AntwebUtil.log("name:" + thisChild.getName());
      } 
    }  // Index < taxon.MAX_DISPLAY. Only display N records.

} // For loop
%>
</div></div><%-- /aw-list, /aw-list-scroll --%>
<%@ include file="/common/imagesDefinition.jsp" %>

</form>
