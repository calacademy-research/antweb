<%@ page language="java" %>
<%@ page import = "org.calacademy.antweb.Formatter" %>
<%@ page import = "org.calacademy.antweb.*" %>
<%@ page import = "org.calacademy.antweb.util.*" %>
<%@ page errorPage = "error.jsp" %>
<%@ taglib uri="/WEB-INF/struts-bean.tld" prefix="bean" %>
<%@ taglib uri="/WEB-INF/struts-html.tld" prefix="html" %>
<%@ taglib uri="/WEB-INF/struts-logic.tld" prefix="logic" %>

<jsp:useBean id="showTaxon" scope="request" class="org.calacademy.antweb.Taxon" /> 
<jsp:useBean id="taxon" scope="request" class="org.calacademy.antweb.Taxon" /> 

<jsp:useBean id="specimen" scope="session" class="org.calacademy.antweb.Specimen" />
<%-- No jsp:setProperty property="*" here (2026-10-27): the action fills the bean; request values must not overwrite what the page shows. --%>

<%-- The overview of a taxon's children (getComparison.do, linked "Overview of all species / genera / specimens"):
     head, profile, dorsal and label image of each child with images, at a glance. Until 2026-12-21 this was the old
     comparison (headed as a comparison within the genus, with tick boxes and a button that opened one view of the
     ticked children): removed (Brian Fisher, 21 Dec 2026), Compare images has replaced it. The one-view address
     (getComparison.do?...&shot=Head, oneView.jsp) still answers. Tests: tests/unit/test_review_round_two.py,
     tests/e2e/test_field_guide_compare.py. --%>

<%
    java.util.ArrayList<String> allShots = new java.util.ArrayList<String>();
    allShots.add("h");
    allShots.add("p");
    allShots.add("d");
    allShots.add("l");

    java.util.ArrayList<String> allSpecimenShots = new java.util.ArrayList<String>();
    allSpecimenShots.add("h1");
    allSpecimenShots.add("p1");
    allSpecimenShots.add("d1");
    allSpecimenShots.add("l1");

    java.util.ArrayList<String> shotsToShow;


    String rank = request.getParameter("rank");
    String showRank = request.getParameter("showRank");
    if (showRank == null) { showRank = rank; }

    Overview overview = OverviewMgr.getOverview(request);
    
   if (Rank.SPECIES.equals(showRank) || Rank.SUBSPECIES.equals(showRank)) {
     shotsToShow = allSpecimenShots;
   } else {
     shotsToShow = allShots;
   }

   String dagger = "";
   if (taxon.getIsFossil()) dagger = "&dagger;";
   //org.calacademy.antweb.Map map = taxon.getMap();
   String object = "taxonName";
   String objectName = taxon.getTaxonName();

   if (rank == null) {
     rank = showTaxon.getRank();  // This can happen with the old style urls: /getComparison.do?name=ragusai&genus=hypoponera& ...
     //AntwebUtil.log("comparison-body.jsp Problem with rank?  rank:" + rank + " Request:" + HttpUtil.getTarget(request));
   } 
%>

<bean:define id="prettyrank" name="showTaxon" property="rank"/>

<div id="page_contents">
<%-- The title and tabs of the taxon's other pages (2026-12-21: this page had a header of its own). --%>
<%@ include file="/common/taxonTitle.jsp" %>
<%  String taxonTab = "";
    String taxonTabParams = taxon.getTaxonomicBrowserParams(overview); %>
<%@ include file="/common/taxonTabs.jsp" %>

	<%@ include file="/common/viewInAntCat.jsp" %>
	
	<div class="clear"></div>
</div>

<%@ include file="/common/taxonomicHierarchy.jsp" %>

<div id="totals_and_tools_container">
    <div id="totals_and_tools">
		<h2 class="display_count" id="overview_of_all_heading"><%= org.calacademy.antweb.util.Html.esc(org.calacademy.antweb.TaxonPages.overviewOfAllHeading(taxon.getNextRank(), showTaxon.getPrettyName())) %></h2>
		<br>
		<div id="thumb_toggle"><a href="<%= util.getDomainApp() %><%= facet %>?<%=taxon.getBrowserParams()%>">Back to <%= new Formatter().capitalizeFirstLetter((String) prettyrank) %> <bean:write name="showTaxon" property="prettyName" /></a></div>
		<div class="clear"></div>
		<p id="overview_of_all_hint" style="margin:6px 0;">Head, profile, dorsal and label image of each. Click an image to see it larger.<% if (org.calacademy.antweb.TaxonPages.offersCompareSideBySide(taxon.getRank())) { %> To put chosen <%= org.calacademy.antweb.util.Html.esc(taxon.getNextRank() == null ? "names" : taxon.getNextRank().toLowerCase()) %> side by side, use Compare images on the <%= org.calacademy.antweb.util.Html.esc(String.valueOf(prettyrank)) %> page.<% } %></p>
	</div>
</div>

<div id="page_data">
<%-- a visitor without a login gets the first 200, and the page says so (util.VisitorLimits, 2026-12-22) --%>
<%@ include file="/common/visitorLimitNote.jsp" %>
<% 
  int position = 0; 
  int first = 1; 
  int fourth = 4; 

  // To avoid concurrentModificationException
  ArrayList<Taxon> childrenList = showTaxon.getChildren();
  if (childrenList == null) {
    AntwebUtil.log("comparision-body.jsp ChildrenList is null");
    return;
  }

  int childrenCount = childrenList.size();
  Taxon[] childrenArray = new Taxon[childrenCount];
  childrenList.toArray(childrenArray);

  ArrayList<Taxon> childrenArrayList = new ArrayList(Arrays.asList(childrenArray));
  String orderBy = (String) request.getParameter("orderBy"); // "subgenera";
  if (orderBy != null) {
    Taxon.sortTaxa(orderBy, childrenArrayList);
  }

  for (Taxon child : childrenArrayList) {
    if (child.getHasImages()) { 
      String displayName = child.getFullName(); 
%>

  <logic:equal name="showTaxon" property="nextRank" value="Specimens"> 
    <div class="ratio_name"><a href="specimen.do?code=<%= child.getCode() %>&<%= overview.getParams() %>"><%= child.getPrettyName() %></a>
    <a href="<%= AntwebProps.getDomainApp() %>/description.do?taxonName=<%= child.getTaxonName() %>&<%= overview.getParams() %>"><%= Taxon.getPrettyTaxonName(child.getParentTaxonName()) %></a> 
    </div>
  </logic:equal>

  <logic:notEqual name="showTaxon" property="nextRank" value="Specimens"> 
    <div class="ratio_name"><a href="description.do?<%= child.getBrowserParams() %>"><%= org.calacademy.antweb.TaxonPages.daggerName(child) %></a></div>
  </logic:notEqual>

  <div class="clear"></div>

  <% // if (AntwebProps.isDevMode()) AntwebUtil.log("comparison-body.jsp name:" + child.getPrettyName() + " browserParams:" + child.getBrowserParams()); %>

  <%  for (String shot : shotsToShow) {
        ++position;
        if (position == 5) {
          position = 1;
        } %>

        <logic:iterate id="element" collection="<%= child.getImages() %>">
          <logic:equal value="<%= (String) shot %>" name="element" property="key">

            <div class="slide medium <% if (position == first) { %> first<% } %><% if (position == fourth) { %> last<% } %> ratio">
  
            <bean:define id="imgCode" name="element" property="value.code" />
            <% String bigImgLink = AntwebProps.getDomainApp() + "/bigPicture.do?code=" + imgCode + "&shot=" + ((String) shot).substring(0, 1) + "&number=" + ((String) shot).substring(1) + "&" + overview.getParams(); %>
            <div class="adjust"><img class="medres" src="<%= AntwebProps.getImgDomainApp() %><bean:write name="element" property="value.thumbview" />" onclick="window.location='<%= bigImgLink %>';"></div>
            </div>
          </logic:equal>
        </logic:iterate>

   <% } %>

  <div class="clear"></div>

 <% } // child.getHasImages() %>

<% 
  } // for children 
%>

<div class="clear"></div>
<div class="page_spacer"></div>

</div>
