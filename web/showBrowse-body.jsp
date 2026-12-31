<%-- Body of browse.do (showBrowse.jsp): the taxon title, View in AntCat, classification and notes; for a taxon above
     species the list of its children (subgenera and status selectors, Tools, taxonReport.jsp), for a species or
     subspecies its specimens (specimenReport.jsp, sortable by sortBy and sortOrder). A direct request of the JSP
     prints "Invalid URL.  Direct JSP calls unsupported." (HttpUtil.isStaticCallCheck). Docs:
     docs/flows/taxon-pages.md, docs/numbers.md rows 38 to 49. Tests: tests/e2e/test_numbers_lists.py,
     test_status_choice.py. --%><%@ page language="java" %>
<%@ page errorPage = "error.jsp" %>
<%@ page import="java.util.ResourceBundle" %>
<%@ page import="org.calacademy.antweb.Formatter" %>
<%@ page import="org.calacademy.antweb.Utility" %>
<%@ page import="org.calacademy.antweb.util.*" %>
<%@ page import="org.calacademy.antweb.Taxon" %>
<%@ page import="org.calacademy.antweb.Species" %>
<%@ page import="org.calacademy.antweb.Specimen" %>
<%@ taglib uri="/WEB-INF/struts-bean.tld" prefix="bean" %>
<%@ taglib uri="/WEB-INF/struts-html.tld" prefix="html" %>
<%@ taglib uri="/WEB-INF/struts-logic.tld" prefix="logic" %>

<!-- showBrownse-body.jsp -->
<% //A.log("showBrowse-body.jsp"); %>

<% if (org.calacademy.antweb.util.HttpUtil.isStaticCallCheck(request, out)) return; 

//A.log("showbrowse.jsp");
%>

<jsp:useBean id="taxon" scope="request" class="org.calacademy.antweb.Taxon" />
<%-- No jsp:setProperty property="*" here (2026-10-27): the action fills the bean; request values must not overwrite what the page shows. --%>

<jsp:useBean id="specimen" scope="request" class="org.calacademy.antweb.Specimen" />

<% 

  //if (AntwebProps.isDevMode()) AntwebUtil.log("showBrowse-body.jsp taxon:" + taxon);

  //Login accessLogin = LoginMgr.getAccessLogin(request);

  String mode = "none";  // This parameter is used in the specimenReport.jsp in cases of advancedSearch.

  String thePage = HttpUtil.getTarget(request);
  String pageContainer = "showBrowse";
 
  String pageType = "browse";
 
  Overview overview = OverviewMgr.getOverview(request); 

  org.calacademy.antweb.Formatter formatter = new Formatter();


  String tMuseumCode = HttpUtil.getParamsString("museumCode", request);

   String dagger = "";
   if (taxon.getIsFossil()) dagger = "&dagger;";
 //  org.calacademy.antweb.Map map = taxon.getMap();
   String object = "taxonName";
   String objectName = taxon.getTaxonName();

   // actually childRank. Shared with taxonomicPage which views objects differently.
   String pageRank = Rank.getChildRank(taxon.getRank());
  //A.log("showBrowse pageRank:" + pageRank);    

  boolean isMuseum = overview instanceof Museum;
  boolean isGeolocale = overview instanceof Geolocale;
  boolean isProject = overview instanceof Project;
  boolean isBioregion = overview instanceof Bioregion;

  boolean displayGlobal = !isProject && (Rank.SPECIES.equals(pageRank) || Rank.SPECIMEN.equals(pageRank)); // was: isGeolocale && 
  //A.log("showBrowse-body.jsp displayGlobal:" + displayGlobal + " pageRank:" + pageRank);
  //A.log("showBrowse-body.jsp isMuseum:" + isMuseum + " museumCode:" + tMuseumCode + " str:" + HttpUtil.getParamsString("museumCode", request) + " overview:" + overview.getClass());

  String global = request.getParameter("global");
  boolean isGlobal = "true".equals(global);  

%>
<input id="for_print" type="text" value="AntWeb. Available from: <%= Html.escAttr(HttpUtil.getFullJspTarget(request)) %>">
<input id="for_web" type="text" value="URL: <%= Html.escAttr(HttpUtil.getFullJspTarget(request)) %>">
<div id="page_contents">


<%@ include file="/common/taxonTitle.jsp" %>

<%  String taxonTab = "list";
    String taxonTabParams = taxon.getBrowserParams(); %>
<%@ include file="/common/taxonTabs.jsp" %>
<%@ include file="/common/pageFeedback.jsp" %>

	<%@ include file="/common/viewInAntCat.jsp" %>
	
	<div class="clear"></div>
</div>

<%@ include file="/common/nameNote.jsp" %>
<%@ include file="/common/typeReviewNote.jsp" %>
<%@include file="/common/notRecorded.jsp" %>
<%@include file="/common/taxonomicHierarchy.jsp" %>  
<%@include file="/common/taxonSetHeaderNotes.jsp" %>  

<!-- showBrowse-body.jsp -->

<logic:present name="taxon" property="nextRank">
<bean:define id="taxonChildCount" name="taxon" property="childrenCount" />
<%
int totalImaged = taxon.getImagedChildrenCount();

//A.log("totalImaged:" + totalImaged + " taxonChildCount:" + taxonChildCount);
String recordCountString = taxonChildCount + " specimens"; 

int imagedSpecimenCount = 0;

java.util.ArrayList<Taxon> childrenList = taxon.getChildren();
if (childrenList != null) {
  //A.log("showBrowse-body.jsp size:" + childrenList.size());
  int childrenCount = childrenList.size();
  Taxon[] childrenArray = new Taxon[childrenCount];
  childrenList.toArray(childrenArray);
  for (Taxon t : childrenArray) {
	// 2026-11-17: imaged = a photo of the ant and no red flag (2026-11-09 rule), as the genus page's indet line counts
	if (org.calacademy.antweb.Specimen.countsAsImaged(t)) {
	   ++imagedSpecimenCount;
	}
  }
  // A.log("showBrowse-body.jsp childrenListSize:" + childrenList.size() + " childrenArraySize:" + childrenArray.length + " imagedSpecimenCount:" + imagedSpecimenCount);
}

%>
<div id="totals_and_tools_container">
    <div id="totals_and_tools">
    
<% int limit = Taxon.MAX_DISPLAY;
   String displayCount = "";
   String limitNote = "";
   // Brian Fisher, 2026-10-30: the header says what the list shows ("40 Species (valid species and morphospecies)",
   // "12 Valid species"; StatusSet.listHeading). A species or subspecies page lists its specimens: no status words.
   String browseChoice = taxon.isSpeciesOrSubspecies() ? null : taxon.getStatusSetStr();
   displayCount = Html.esc(StatusSet.listHeading(browseChoice, taxon.getChildrenCount(), taxon.getNextRank(),
       Rank.getSingularRank(taxon.getNextRank()), -1, overview == null ? null : overview.getName(), StatusSet.fossilSubfamilies(request)));
   // species, subspecies and morphospecies said apart (Brian Fisher, 28 Dec 2026, D-732)
   if ("species".equalsIgnoreCase(taxon.getNextRank()) && taxon.getChildren() != null) {
     org.calacademy.antweb.home.PlaceNameGroups.Tally kindsOfList = org.calacademy.antweb.home.PlaceNameGroups.tally(taxon.getChildren());
     if (kindsOfList.species == taxon.getChildrenCount()) displayCount = Html.esc(StatusSet.withKinds(StatusSet.listHeading(browseChoice, taxon.getChildrenCount(), taxon.getNextRank(),
         Rank.getSingularRank(taxon.getNextRank()), -1, overview == null ? null : overview.getName(), StatusSet.fossilSubfamilies(request)),
         kindsOfList.species - kindsOfList.subspecies - kindsOfList.morphospecies, kindsOfList.subspecies, kindsOfList.morphospecies));
   }
   // A genus in a place in the view Not curated (Brian Fisher, 2026-11-02): the stored breakdown of the genus row's Not
   // curated number ("3,392 specimens not curated: 298 morphospecies (2,820 specimens), 572 identified only to genus"),
   // then the rows listed (BrowseAction, home.PlaceGenusCurationDb).
   // Brian Fisher, 23 Dec 2026 (15:10): the species of a genus in the view All specimen names: the header counts species
   // only, then says what else is listed; its parts add up to the rows (home.PlaceNameGroups, as the place's species list).
   String displayCountAttrs = "";
   if (org.calacademy.antweb.home.PlaceNameGroups.headsAllNames(browseChoice, taxon.getNextRank(), overview == null ? null : overview.getName())) {
     org.calacademy.antweb.home.PlaceNameGroups.Tally allNames = org.calacademy.antweb.home.PlaceNameGroups.tally(taxon.getChildren());
     displayCount = allNames.html();
     displayCountAttrs = " id=\"all-names-head\" data-rows=\"" + allNames.total() + "\"";
   }
   // the genera of a subfamily in a museum, as the museum's genus list (27 Dec 2026, D-725)
   org.calacademy.antweb.home.PlaceNameGroups.HeldTally heldGenera = org.calacademy.antweb.home.PlaceNameGroups.heldTally(overview, browseChoice,
       taxon.getNextRank(), taxon.getChildren(), (org.calacademy.antweb.ListView.GenusRows) request.getAttribute(org.calacademy.antweb.PlaceTaxonNotes.GENUS_ROWS));
   if (heldGenera != null) {
     displayCount = heldGenera.html(null);
     displayCountAttrs = " id=\"held-head\" data-rows=\"" + heldGenera.total() + "\"";
   }
   String notCuratedHeader = StatusSet.LIST_NOT_CURATED.equals(browseChoice) ? (String) request.getAttribute(org.calacademy.antweb.PlaceTaxonNotes.NOT_CURATED_HEADER) : null;
   // 2026-12-23: the rows listed under it are said as what they are ("Listed: 298 species · 1 name identified only to
   // genus · 2 unidentifiable or unrecognized names"; until then "301 Species (not curated)"); the parts add up to the rows.
   if (notCuratedHeader != null && org.calacademy.antweb.home.PlaceNameGroups.headsAllNames(StatusSet.LIST_ALL, taxon.getNextRank(), overview == null ? null : overview.getName())) {
     org.calacademy.antweb.home.PlaceNameGroups.Tally notCuratedRows = org.calacademy.antweb.home.PlaceNameGroups.tally(taxon.getChildren());
     displayCount = "<span id=\"not-curated-listed\" data-rows=\"" + notCuratedRows.total() + "\">Listed: " + notCuratedRows.html() + "</span>";
   }
   if (notCuratedHeader != null) displayCount = Html.esc(notCuratedHeader) + "<br><span class=\"not-curated-rows\" style=\"font-size:smaller;font-weight:normal;\">" + displayCount + "</span>";
   if (taxon.getChildrenCount() > 1) {

     String limitStr = (String) request.getParameter("limit");
     if (limitStr != null) {
       try {
         limit = Integer.parseInt(limitStr.trim());
         if (limit < 1) limit = 1;           // nothing shown otherwise
         if (limit > 10000) limit = 10000;   // the "show all" link's value: never more in one page
       } catch (NumberFormatException e) {
         // not a number: keep the default
       }
     }
     if (taxon.getChildrenCount() > limit) {
       String allUrl = HttpUtil.getTargetReplaceParam(request, "limit", "limit=10000");
       String allLink = " See all: <a href='" + Html.escAttr(allUrl) + "'>here</a>";
       limitNote = "(Only the first " + limit + " of " + taxon.getChildrenCount() + " displayed - " + allLink + ").";
     }
   }

   //A.log("showBrowse-body.jsp c:" + taxon.getChildrenCount() + " displayCount:" + displayCount + " nextRank:" + taxon.getNextRank());   

   // 346 Specimens (6 imaged)
%>

    <h2 class="display_count"<%= displayCountAttrs %>><%= displayCount %><% if (imagedSpecimenCount > 0) { %> (<span class="numbers"><%= imagedSpecimenCount %></span> imaged)<% } %></h2>

        <div id="totalcount" style="display:none;"><span class="numbers"><%= taxonChildCount %></span> <bean:write name="taxon" property="nextRank" /><% if (imagedSpecimenCount > 0) { %> (<span class="numbers"><%= imagedSpecimenCount %></span> imaged)<% } %></div>
        <div id="imagecount" style="display:none;"><span class="numbers"><%= imagedSpecimenCount %></span> Imaged <bean:write name="taxon" property="nextRank" /> (out of <span class="numbers"><%= taxonChildCount %></span> total)</div>

<%         // AntwebUtil.log("showBrowse-body.jsp taxonChildCount:" +  taxonChildCount + " imagedSpecimenCount:" + imagedSpecimenCount );   // XXX     %>

        <!-- For instance, for formicidae:  480 Genera  21,453 Species  179,000 Specimens   -->
        <span id="sub_taxon">
            <ul>
            <% TaxonSet taxonSet = taxon.getTaxonSet(); 
            %>
                <% // In the view Not curated the header gives the specimens counted (2026-11-03): the list's own Specimens
                   // number (specimens of the names on the list) contradicted it ("255 specimens not curated" / "24 Specimens").
                   if (notCuratedHeader == null) { %>
                <li><%= taxonSet.getNextSubtaxon(2) %></li>
                <li><%= taxonSet.getNextSubtaxon(3) %></li>
                <li><%= taxonSet.getNextSubtaxon(4) %></li>
                <% // 2026-12-21: these counts do not follow the view (TaxonPages.subCountsNote)
                   String subCountsNote = taxonSet.getSubtaxonCount(2) > 0 ? TaxonPages.subCountsNote(taxon.getRank()) : "";
                   if (!subCountsNote.isEmpty()) { %>
                <li id="sub_taxon_note" style="color:#555; font-weight:normal;"><%= subCountsNote %></li>
                <% } %>
                <% } %>
                <% if (displayCount.contains("No ") && taxonSet.getSubtaxonCount(1) > 0) { 
                     String showAllLink = HttpUtil.getTargetReplaceParam(request, "statusSet", "statusSet=all");                
                     A.log("showBrowse-body.jsp displayCount:" + displayCount + " subtaxonCount:" + taxonSet.getSubtaxonCount(1) + " target:" + showAllLink);
                %>
                  <li><a href="<%= Html.escAttr(showAllLink) %>">See all</a></li>
                <% } %>

                <% if (displayGlobal) {
                     if (isGlobal) { %>
                       <li><a href="<%= Html.escAttr(HttpUtil.getTargetReplaceParam(request, "global=true", "")) %>">See <%= overview %> only</a></li>
                     <% } else if (!isGlobal) { %>
                       <li><a href="<%= Html.escAttr(HttpUtil.getTarget(request) + "&global=true") %>">See global set</a></li>                
                <%   }
                   } %>
            </ul>
        </span>
<%
      String statusSet = taxon.getStatusSetStr();
      String statusSetSize = taxon.getStatusSetSize();
      //A.log("showBrowse-body.jsp statusSetStr:" + statusSet + " statusSetSize:" + statusSetSize);   
%>

        <%@ include file="/common/subgeneraDisplay.jsp" %>

        <%@ include file="/common/statusesDisplay.jsp" %>
        
        <%  if ("specimen".equals(pageRank) && !"".equals(limitNote)) {
          // Could be implemented for our biggest taxon without too much trouble but it is little over 2000.
          // http://localhost/antweb/browse.do?subfamily=formicinae&genus=camponotus&rank=genus
         %>
           <div class="clear"></div><font color=red><%= limitNote %></font>
         <% }
        
            if (taxon.getChildrenCount() > 0) { %>

            <%@ include file="/common/pageToolLinks.jsp" %>

            <%@ include file="/common/data_download_overlay.jsp" %>

        <%  } %>

        <div class="clear"></div>
    </div>
</div>

<div id="page_data">
<%-- A name no longer in use has no specimens of its own (2026-12-22): where they are, and its types --%>
<%= TaxonPages.oldNameSpecimenLinks(AntwebProps.getDomainApp(), taxon.getRank(), taxon.getChildrenCount(), taxon.getStatus(), taxon.getTaxonName(),
       taxon.getPrettyName(), taxon.getCurrentValidTaxonName(), Taxon.displayTaxonName(taxon.getCurrentValidName())) %>

<% //if (AntwebProps.isDevMode()) AntwebUtil.log("showBrowse-body.jsp rank:" + taxon.getRank()); %>

<%  //AntwebUtil.log("showBrowse-body.jsp rank:" + taxon.getRank()); 
 if (!"species".equals(taxon.getRank()) && !"subspecies".equals(taxon.getRank())) { %>
    <%@include file="/taxonReport.jsp" %>  
<%  } %>

 <% if (taxon.isBaseTaxon()) { %>
     <% // USED TO HAVE THE TAXONCHILDCOUNT HERE %>

     <%
        String sortBy = (String) request.getParameter("sortBy");
		if (sortBy != null) {
		  if (taxon instanceof Species || taxon instanceof Subspecies) {
			((Species) taxon).sortBy(sortBy, request.getParameter("sortOrder"));
            A.log("showBrowse-body rank:" + taxon.getRank() + " sortBy:" + sortBy + " sort:" + request.getParameter("sortOrder"));
          }
		}
		// USED TO HAVE THE RECORDCOUNTSTRING HERE
	  %>
		<input type="hidden" id="project_is" value="<%= overview.getName() %>">

 	 <% if (taxon.getChildrenCount() > 0) {
	 Object child = null;
	 limit = limit - 1;   // specimenReport.jsp takes the last index shown (from 0): limit rows, not limit + 1 (2026-11-02)
	 %>
		<%@include file="/specimenReport.jsp" %>  
	 <% } %> 

 <% }
 %>

</div>
</logic:present>

<div class="clear"></div>
<br /><br />
<a id="amiss-report" class="amiss-report" href="mailto:antweb@antweb.org?subject=Regarding AntWeb page <%= Html.escAttr(thePage) %>">See something amiss? Let us know.</a>

