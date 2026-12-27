<%-- Body of the recent images page: a GET form (upload group, days ago or a date range) back to
     recentSearchResults.do, a link to the newest 5,000 images (query.do?name=imageData), and the session's
     searchResults (RecentImageSearchResults): one row per image, sortable by column, paged with offset and length.
     Logged-in users get checkboxes and "Delete Selected Images" (POST to deleteImages.do, which allows only the
     owning group's curators and admins). Docs: docs/flows/search.md. Tests: tests/e2e/test_numbers_images.py. --%><%@ page language="java" %>
<%@ page import = "org.calacademy.antweb.Formatter" %>
<%@ page import = "org.calacademy.antweb.search.*" %>
<%@ page import = "org.calacademy.antweb.*" %>
<%@ page errorPage = "/error.jsp" %>
<%@ taglib uri="/WEB-INF/struts-bean.tld" prefix="bean" %>
<%@ taglib uri="/WEB-INF/struts-html.tld" prefix="html" %>
<%@ taglib uri="/WEB-INF/struts-logic.tld" prefix="logic" %>
<%@ page import="org.calacademy.antweb.Utility" %>
<%@ page import="org.calacademy.antweb.util.*" %>
<%!
    /** The shot of an image in words; another shot type as it is stored. */
    private static String shotWord(String shot) {
        switch (shot == null ? "" : shot.trim().toLowerCase()) {
            case "h": return "Head";
            case "p": return "Profile";
            case "d": return "Dorsal";
            case "v": return "Ventral";
            case "l": return "Label";
            default: return shot;
        }
    }
%>

<%
     String daysAgo = (String) request.getParameter("daysAgo");
     String group = (String) request.getParameter("group");
     String loggedInGroup = null;
     
     if (daysAgo == null) {
        daysAgo = "30";
     }
   
     Login accessLogin = LoginMgr.getAccessLogin(request);
     Group accessGroup = GroupMgr.getAccessGroup(request);
     if (accessGroup != null) {
	   loggedInGroup = accessGroup.getName();
     }    
     
     boolean ownerPriv = LoginMgr.isCurator(request) || LoginMgr.isAdmin(accessLogin);   // the delete action is for curators (own group) and admins
	  
     Utility util = new Utility();
     String domainApp = util.getDomainApp();	  
%>

<script type="text/javascript">
<!--
 
function selectAll(thisForm) {

  var count = thisForm.chosen.length;
  var checkedVal = thisForm.selectall.checked;
  for (var loop = 0; loop < count; loop++) {
    thisForm.chosen[loop].checked = checkedVal;
  }

}

function checkDate(selectedDate) {
  if (selectedDate == "") {
    document.getElementById("rangeDiv").style.display = "";
  } else {
    document.getElementById("rangeDiv").style.display = "none";
  }
}
// -->
</script>

<jsp:useBean id="searchResults" scope="session" class="org.calacademy.antweb.search.RecentImageSearchResults" />
<%-- No jsp:setProperty property="*" here (2026-10-29): the action fills the bean; request values must not overwrite it. --%>

<jsp:useBean id="groups" scope="session" class="java.util.ArrayList" />

<logic:present parameter="sortBy">
  <bean:parameter id="sortBy" name="sortBy"/>
</logic:present>
<logic:notPresent parameter="sortBy">
  <bean:define id="sortBy" value="uploadDate"/>
</logic:notPresent>

<logic:present parameter="project">
  <bean:parameter id="project" name="project"/>
</logic:present>
<logic:notPresent parameter="project">
  <bean:define id="project" value=""/>
</logic:notPresent>
 
<script src="<%= AntwebProps.getDomainApp() %><%= org.calacademy.antweb.util.Asset.url(application, "/openAndFocus.js") %>" type="text/javascript"></script>

<%
java.lang.String offset = "0";
java.lang.String length = "50";

if ((request.getParameter("offset") != null) && (request.getParameter("offset").length() < 8)) {
	offset = request.getParameter("offset");
}
// Not a number, negative or zero: the defaults (a length of 0 divided by zero below).
int intOffset = 0;
try { intOffset = Math.max(0, Integer.parseInt(offset.trim())); } catch (NumberFormatException e) { intOffset = 0; }
offset = String.valueOf(intOffset);

if ((request.getParameter("length") != null) && (request.getParameter("length").length() < 8)) {
	length = request.getParameter("length");
}
int intLength = 50;
try { intLength = Integer.parseInt(length.trim()); } catch (NumberFormatException e) { intLength = 50; }
if (intLength < 1) intLength = 50;
if (intLength > 1000) intLength = 1000;
length = String.valueOf(intLength);
%>

<div id="page_contents">
    <h1>Recently Added Specimen Images</h1>
    <div class="clear"></div>
    <div class="page_divider"></div>
</div>

<div id="recent_images_form"><html:form method="GET" action="recentSearchResults">
<html:hidden property="searchMethod" value="recentImageSearch"/>

View images uploaded by 

<html:select property="group">
<html:option value="">all institutions</html:option>
<logic:iterate collection="<%= groups %>" id="groupy">
<html:option value="<%= (String) groupy %>"><%= (String) groupy %></html:option>
</logic:iterate>
</html:select>

from
<html:select property="daysAgo" value="<%= daysAgo %>" onchange="checkDate(this.options[this.selectedIndex].value);">
<html:option value="1">the past day</html:option>
<html:option value="7">the past week</html:option>
<html:option value="30">the past month</html:option>
<html:option value="100000">all time</html:option>
<html:option value="">date range</html:option>
</html:select>

<script type="text/javascript">
function clickclear(thisfield, defaulttext) {
    if (thisfield.value == defaulttext) {
        thisfield.value = "";
    }
}

function clickrecall(thisfield, defaulttext) {
    if (thisfield.value == "") {
        thisfield.value = defaulttext;
    }
}
</script>

<% if ("".equals(daysAgo)) { %>
  <span id="rangeDiv">
<% } else { %>
  <span id="rangeDiv" style="display:none">
<% } %>
 <html:text value="YYYY-MM-DD" onclick="clickclear(this, 'YYYY-MM-DD')" onblur="clickrecall(this,'YYYY-MM-DD')" style="width:95px;" property="fromDate"/>  
 to <html:text value="YYYY-MM-DD" onclick="clickclear(this, 'YYYY-MM-DD')" onblur="clickrecall(this,'YYYY-MM-DD')" style="width:95px;" property="toDate"/> 
</span>
<input type="submit" class="submit" name="recent" value="Update">
</html:form></div>
<!-- /div -->
<div id="page_data">

<% if (searchResults.getResults().size() <= intLength) { %>

<%  // 2026-10-27 (Brian Fisher): images of the ant + label images, counted apart (ImageCounts); one row per image file.
    int recentLabels = 0;
    for (Object recentRow : searchResults.getResults()) {
      if (recentRow instanceof org.calacademy.antweb.search.ResultItem && org.calacademy.antweb.ImageCounts.isLabel(((org.calacademy.antweb.search.ResultItem) recentRow).getShotType())) ++recentLabels;
    } %>
<h2 data-images="<%= searchResults.getResults().size() - recentLabels %>" data-labels="<%= recentLabels %>"><%= org.calacademy.antweb.ImageCounts.text(searchResults.getResults().size() - recentLabels, recentLabels) %></h2>


<% } else { 

  String beginning = (new Integer(intOffset + 1)).toString();
  String ending = "";
  int intEnding = intOffset + intLength;
  if (intEnding < searchResults.getResults().size()) {
    ending = (new Integer(intEnding)).toString();
  } else {
    ending = (new Integer(searchResults.getResults().size())).toString();
  }
  
%>

<h2>Showing records <span class="numbers"><%=beginning%></span> to <span class="numbers"><%=ending%></span> of <span class="numbers"><%= searchResults.getResults().size() %></span> records</h2>

<% } %>


<span class="right"><b><a href="<%= AntwebProps.getDomainApp() %>/query.do?name=imageData">Newest 5,000 images (table)</a></b></span>
<%@ include file="/common/imagesDefinition.jsp" %>



<div class="clear"></div>

<% 
  if (daysAgo == null) {
     daysAgo = "1";
  }
  if (group == null) {
     group = "";
  }
%>
<html:form method="POST" action="deleteImages"><%= org.calacademy.antweb.util.Csrf.field(request) %>
<input type="hidden" name = "daysAgo" value = "<%= Html.escAttr(daysAgo) %>" />
<input type="hidden" name="group" value = "<%= Html.escAttr(group) %>" />
<br />

<%-- A table (27 Dec 2026, layout review: the headings were 8 px high and stood over other columns on a phone, a second
     line of an author ran into the next row, and the shots had no key). --%>
<style>
#recent_images_form select { max-width: 100%; }
table.ri { border-collapse: collapse; width: 100%; font-size: 13px; }
table.ri th, table.ri td { float: none; width: auto; margin: 0; text-align: left; vertical-align: top; text-transform: none; padding: 4px 12px 4px 0; border-bottom: 1px solid #e6eaec; }
table.ri th { font-size: 13px; border-bottom: 2px solid #b8c0c4; white-space: nowrap; }
table.ri td.adv_search_recent_image, table.ri td.adv_search_upload_date { white-space: nowrap; }
table.ri input { vertical-align: middle; }
</style>
<div class="aw-say-scroll"><table class="ri" id="recent_images"><thead><tr>
<th class="<logic:equal name="sortBy" value="code">sorted </logic:equal>ri_recent_image">
<%   if (ownerPriv && (searchResults.getResults().size() > 0)) {   %>
<input type="checkbox" name="selectall" onClick="selectAll(document.deleteImagesForm);">
<% } %>
<a href="<%= domainApp %>/recentSearchResults.do?searchMethod=recentImageSearch&sortBy=code">Image</a>
<logic:equal name="sortBy" value="code"><img border="0" src="<%= domainApp %>/image/sort_arrow_down.png" width="13" height="7" alt="Sort"></logic:equal>
</th>

<th class="<logic:equal name="sortBy" value="shotType">sorted </logic:equal>ri_shot"><a href="<%= domainApp %>/recentSearchResults.do?searchMethod=recentImageSearch&sortBy=shotType">Shot</a>
<logic:equal name="sortBy" value="shotType"><img border="0" src="<%= domainApp %>/image/sort_arrow_down.png" width="13" height="7" alt="Sort"></logic:equal>
</th>

<th class="<logic:equal name="sortBy" value="shotNumber">sorted </logic:equal>ri_number"><a href="<%= domainApp %>/recentSearchResults.do?searchMethod=recentImageSearch&sortBy=shotNumber">Number</a>
<logic:equal name="sortBy" value="shotNumber"><img border="0" src="<%= domainApp %>/image/sort_arrow_down.png" width="13" height="7" alt="Sort"></logic:equal>
</th>


<th class="<logic:equal name="sortBy" value="name">sorted </logic:equal>ri_name"><a href="<%= domainApp %>/recentSearchResults.do?searchMethod=recentImageSearch&sortBy=name">Name</a>
<logic:equal name="sortBy" value="name"><img border="0" src="<%= domainApp %>/image/sort_arrow_down.png" width="13" height="7" alt="Sort"></logic:equal>
</th>

<th class="<logic:equal name="sortBy" value="artist">sorted </logic:equal>ri_author"><a href="<%= domainApp %>/recentSearchResults.do?searchMethod=recentImageSearch&sortBy=artist">Author</a>
<logic:equal name="sortBy" value="artist"><img border="0" src="<%= domainApp %>/image/sort_arrow_down.png" width="13" height="7" alt="Sort"></logic:equal>
</th>

<th class="<logic:equal name="sortBy" value="group">sorted </logic:equal>ri_institution"><a href="<%= domainApp %>/recentSearchResults.do?searchMethod=recentImageSearch&sortBy=group">Institution</a>
<logic:equal name="sortBy" value="group"><img border="0" src="<%= domainApp %>/image/sort_arrow_down.png" width="13" height="7" alt="Sort"></logic:equal>
</th>

<th class="<logic:equal name="sortBy" value="uploadDate">sorted </logic:equal>ri_upload_date"><a href="<%= domainApp %>/recentSearchResults.do?searchMethod=recentImageSearch&sortBy=uploadDate">Upload Date</a>
<logic:equal name="sortBy" value="uploadDate"><img border="0" src="<%= domainApp %>/image/sort_arrow_down.png" width="13" height="7" alt="Sort"></logic:equal>
</th>


</tr></thead><tbody>



<% if (searchResults.getResults().size() < 1) { %>

<tr><td colspan="7">Sorry, nothing matches your request.</td></tr>

<% } %>

<% if (request.getParameter("sortBy") != null) {
		searchResults.sortBy(request.getParameter("sortBy")); 
	}
%>

<logic:iterate id="row" name="searchResults" property="results" indexId="index" length="<%= length %>" offset="<%= offset %>" >

<%
  String prettycode = ((ResultItem) row).getCode();
  String prettyshot = ((ResultItem) row).getShotType();  
  String prettynumber = ((ResultItem) row).getShotNumber();
  String prettyname = ((ResultItem) row).getName();
  String prettyartist = ((ResultItem) row).getArtist();
  String prettygroup = ((ResultItem) row).getGroup();
  String prettyGroupName = ((ResultItem) row).getGroupName();
  String prettygenus = ((ResultItem) row).getGenus();
  String prettyspecies = org.calacademy.antweb.util.HybridName.shown(((ResultItem) row).getSpecies());
  String prettysubspecies = ((ResultItem) row).getSubspecies();
  String prettyuploaddate = ((ResultItem) row).getUploadDate();

  //if (AntwebProps.isDevMode()) AntwebUtil.log("recentSearchResults-body.jsp group:" + prettyGroupName);
%>

<!-- bean :define id="prettycode" name="row" property="code"/>
<bean :define id="prettyshot" name="row" property="shotType"/>
<bean :define id="prettynumber" name="row" property="shotNumber"/>
<bean :define id="prettyname" name="row" property="name"/>
<bean :define id="prettyartist" name="row" property="artist"/>
<bean :define id="prettygroup" name="row" property="group"/>
<bean :define id="prettygenus" name="row" property="genus"/>
<bean :define id="prettyspecies" name="row" property="species"/>
<bean :define id="prettyuploaddate" name="row" property="uploadDate"/ -->


<tr>
<td class="adv_search_recent_image">
<logic:notEmpty name="row" property="code">

<%   if (ownerPriv) {   %>
<input type="checkbox" name="chosen" value="<%= Html.escAttr(org.calacademy.antweb.upload.DeleteImagesAction.chosenValue(prettycode, prettyshot, prettynumber)) %>"/>
<% } %>

<!-- <a href="specimen.do?name=<bean:write name="row" property="code"/>"> -->
<a href="<%= domainApp %>/bigPicture.do?name=<%= Html.escAttr(Html.url(prettycode)) %>&number=<logic:notEmpty name="row" property="shotNumber"><%= Html.escAttr(Html.url(prettynumber)) %></logic:notEmpty>&shot=<logic:notEmpty name="row" property="shotType"><%= Html.escAttr(Html.url(prettyshot)) %></logic:notEmpty>">
<b><%= Html.esc(((String) prettycode).toUpperCase()) %></b>
</a>
</logic:notEmpty>
</td>


<td class="adv_search_shot">
<logic:notEmpty name="row" property="shotType">
<%= Html.esc(shotWord(prettyshot)) %>
</logic:notEmpty>
</td>

<td class="adv_search_number">
<logic:notEmpty name="row" property="shotNumber">
<%= Html.esc(prettynumber) %>
</logic:notEmpty>
</td>

<td class="adv_search_name">
<a href="<%= AntwebProps.getDomainApp() %>/description.do?taxonName=<%= Html.escAttr(Html.url(((ResultItem) row).getName())) %>">
<%  // in italics by the site's rule (SciName; 27 Dec 2026): genus, species, subspecies, those the row has
    StringBuilder rowName = new StringBuilder();
    for (String part : new String[] {prettygenus == null ? null : new Formatter().capitalizeFirstLetter(prettygenus), prettyspecies, prettysubspecies}) {
      if (part != null && !part.isBlank()) rowName.append(rowName.length() == 0 ? "" : " ").append(part.trim());
    } %>
<%= SciName.name(Html.esc(rowName.toString())) %>
</a>
</td>

<td class="adv_search_author">
<logic:notEmpty name="row" property="artist">
<%= Html.esc(prettyartist) %>
</logic:notEmpty>
</td>

<td class="adv_search_institution">
<logic:notEmpty name="row" property="group">
<%= Html.esc(prettygroup) %>
</logic:notEmpty>
</td>

<td class="adv_search_upload_date">
<logic:notEmpty name="row" property="uploadDate">
<%= Html.esc(prettyuploaddate) %>
</logic:notEmpty>
</td>

</tr>
</logic:iterate>
</tbody></table></div>

<%
  if (searchResults.getResults().size() > intLength) {
%>
<div class="paging_display">
<%
    int the_page = 0;
    the_page = (intOffset + intLength) / intLength;
    int adjacents = 3;
    int prev = the_page-1;
    int next = the_page+1;

    next = (next*intLength) - intLength;
    prev = (prev*intLength) - intLength;

    // Pages needed for all the results (no empty last page when the count is a multiple of the page length).
    int numNexts = Math.max(1, (searchResults.getResults().size() + intLength - 1) / intLength);
    int nextOffset = 0;
    int index = 1;
    if (numNexts > 1) {
        if (the_page > 1) {
%>
<span class="not_on_page"><a href="<%= domainApp %>/recentSearchResults.do?searchMethod=recentImageSearch&offset=0&length=<%= length %>&sortBy=<%= Html.escAttr(Html.url(request.getParameter("sortBy"))) %>">&lsaquo; FIRST</a></span> <span class="not_on_page"><a href="<%= domainApp %>/recentSearchResults.do?searchMethod=recentImageSearch&offset=<%= prev %>&length=<%= length %>&sortBy=<%= Html.escAttr(Html.url(request.getParameter("sortBy"))) %>">&#171; PREVIOUS</a></span>
<%
        }
        if (numNexts < 7 + (adjacents * 2)) {
            for (int counter = 1; counter <= numNexts; counter++) {
                if (counter == the_page) {
%>
<span class="on_page"><a href="<%= Html.escAttr(HttpUtil.getTarget(request)) %>"><%=counter %></a></span>
<%
                } else {
%>
      <span class="not_on_page"><a href="<%= domainApp %>/recentSearchResults.do?searchMethod=recentImageSearch&offset=<%= (counter*intLength) - intLength %>&length=<%= length %>&sortBy=<%= Html.escAttr(Html.url(request.getParameter("sortBy"))) %>"><%=counter%></a></span>
<%
                }
            }
        } else if (numNexts >= 7 + (adjacents * 2)) {
            if(the_page < 1 + (adjacents * 3)) {
%>
<%
                for (int counter = 1; counter < 4 + (adjacents * 2); counter++) {
                    if (counter == the_page) {
%>
<span class="on_page"><a href="<%= Html.escAttr(HttpUtil.getTarget(request)) %>"><%=counter %></a></span>
<%
                    } else {
%>
      <span class="not_on_page"><a href="<%= domainApp %>/recentSearchResults.do?searchMethod=recentImageSearch&offset=<%= (counter*intLength) - intLength %>&length=<%= length %>&sortBy=<%= Html.escAttr(Html.url(request.getParameter("sortBy"))) %>"><%=counter%></a></span>
<%
                    }
                }		
            } else if (numNexts - (adjacents * 2) > the_page && the_page > (adjacents * 2)) {
                for (int counter = the_page - adjacents; counter <= the_page + adjacents; counter++) {
                    if (counter == the_page) {
%>
<span class="on_page"><a href="<%= Html.escAttr(HttpUtil.getTarget(request)) %>"><%=counter %></a></span>
<%
                    } else {
%>
      <span class="not_on_page"><a href="<%= domainApp %>/recentSearchResults.do?searchMethod=recentImageSearch&offset=<%= (counter*intLength) - intLength %>&length=<%= length %>&sortBy=<%= Html.escAttr(Html.url(request.getParameter("sortBy"))) %>"><%=counter%></a></span>
<%
                    }
                }
            } else {
                for (int counter = numNexts - (1 + (adjacents * 3)); counter <= numNexts; counter++) {
                    if (counter == the_page) {
%>
<span class="on_page"><%=counter %></span>
<%
                    } else {
%>
      <span class="not_on_page"><a href="<%= domainApp %>/recentSearchResults.do?searchMethod=recentImageSearch&offset=<%= (counter*intLength) - intLength %>&length=<%= length %>&sortBy=<%= Html.escAttr(Html.url(request.getParameter("sortBy"))) %>"><%=counter%></a></span>
<%
                    }
                }
            }
        }
        if (the_page < numNexts) {
%>
<span class="not_on_page"><a href="<%= domainApp %>/recentSearchResults.do?searchMethod=recentImageSearch&offset=<%= next %>&length=<%= length %>&sortBy=<%= Html.escAttr(Html.url(request.getParameter("sortBy"))) %>">NEXT &rsaquo;</a></span> <span class="not_on_page"><a href="<%= domainApp %>/recentSearchResults.do?searchMethod=recentImageSearch&offset=<%= (numNexts-1)*intLength %>&length=<%= length %>&sortBy=<%= Html.escAttr(Html.url(request.getParameter("sortBy"))) %>">LAST &#187;</a></span>
<%
        }
    } // end   
%>
</div>
<%  // }  // end for loop
  } // end if 
%>

<%   if (ownerPriv && (searchResults.getResults().size() > 0)) {   %>
<input type="submit" class="submit" name="delete" value="Delete Selected Images">
<% } %>

</html:form> 

<div class="clear"></div>

<!-- form action="mapResults.do" name="taxaFromSearchForm" method="POST" -->
<!-- input type="hidden" name="resultRank" value="specimen"/ -->
<!-- form action="compareResults.do" name="taxaFromSearchForm" method="POST" -->

</div>
