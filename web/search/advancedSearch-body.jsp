<%-- Body of the advanced search form (advSearch.do, SearchPageAction; tiles wrapper search/advancedSearch.jsp): the
     Google search box (searchBox3.jsp), the help text (instruct.jsp) and the form, sent by GET to
     advancedSearch.do: names, place (pick lists from the action), collection and specimen fields, type status,
     images only, red flag, "Group by" and output. Admins get subfamily and genus pick lists. Docs:
     docs/flows/search.md. Tests: tests/e2e/test_search_pages.py::test_advanced_search_form. --%><%@ page language="java" %>
<%@ page errorPage = "/error.jsp" %>
<%@ page import="java.util.ArrayList" %>
<%@ page import="org.calacademy.antweb.search.AdvancedSearchForm" %>
<%@ page import="org.calacademy.antweb.util.*" %>
<%@ page import="org.calacademy.antweb.Group" %>
<%@ taglib uri="/WEB-INF/struts-bean.tld" prefix="bean" %>
<%@ taglib uri="/WEB-INF/struts-html.tld" prefix="html" %>
<%@ taglib uri="/WEB-INF/struts-logic.tld" prefix="logic" %>

<%-- The form of this request (2026-12-21: it was the session's, shared by every search of the visit). --%>
<jsp:useBean id="advancedSearchForm" scope="request" class="org.calacademy.antweb.search.AdvancedSearchForm" />
<%-- No jsp:setProperty property="*" here (2026-10-29): the action fills the bean; request values must not overwrite it. --%>
    
<% 
Login accessLogin = LoginMgr.getAccessLogin(request);
%>
   
<% // for autocomplete %>

   
<script type="text/javascript">

var sections = new Array("coll", "type", "geo", "spec");
window.onload=setSectionOpens;

function toggleSection(section_name) {
  var the_element = eval("document.advancedSearchForm." + section_name + "GroupOpen");
  var section = document.getElementById(section_name);
  if (section.style.display == "") {
    section.style.display = "none";
    the_element.value = "none";
  } else {
    section.style.display = "";
    the_element.value = "";
  }
}
  
function setSection(section, value) {
  var this_section = document.getElementById(section);
  this_section.style.display = value;
}

function setSectionOpens() {
  setSection("coll", "<%= Html.js(advancedSearchForm.getCollGroupOpen()) %>");
  setSection("spec", "<%= Html.js(advancedSearchForm.getSpecGroupOpen()) %>");
  setSection("geo", "<%= Html.js(advancedSearchForm.getGeoGroupOpen()) %>");
  setSection("type", "<%= Html.js(advancedSearchForm.getTypeGroupOpen()) %>");
//  setSection("other", "< %= advancedSearchForm.getOtherGroupOpen() % >");
}
	
</script>




<div id="page_contents">


<% // for autocomplete 
  if (false) { %>

    <% // for autocomplete %>
    <link rel="stylesheet" type="text/css" href="https://cdnjs.cloudflare.com/ajax/libs/jqueryui/1.13.3/themes/base/jquery-ui.min.css" integrity="sha512-8PjjnSP8Bw/WNPxF6wkklW6qlQJdWJc/3w/ZQPvZ/1bjVDkrrSqLe9mfPYrMxtnzsXFPc434+u4FHLnLjXTSsg==" crossorigin="anonymous" referrerpolicy="no-referrer" />
    <link rel="stylesheet" type="text/css" href="<%= AntwebProps.getDomainApp() %><%= org.calacademy.antweb.util.Asset.url(application, "/search/autocomplete.css") %>"/>
    <% // jQuery 3.7.1 and jQuery Migrate are loaded once by the layout %>
    <script src="https://cdnjs.cloudflare.com/ajax/libs/jqueryui/1.13.3/jquery-ui.min.js" integrity="sha512-Ww1y9OuQ2kehgVWSD/3nhgfrb424O3802QYP/A5gPXoM4+rRjiKrjHdGxQKrMGQykmsJ/86oGdHszfcVgUr4hA==" crossorigin="anonymous" referrerpolicy="no-referrer"></script>
    <script src="<%= AntwebProps.getDomainApp() %><%= org.calacademy.antweb.util.Asset.url(application, "/search/autocomplete.js") %>"></script>

	<html:form method="GET" action="description">
	<table>
	  <tr>
	    <td>
   	      <h1>Taxon Name Search:</h1>
	    </td>
	    <td>
		  <table border=1 bordercolor=lightgrey>
		    <tr><td>
	  	 	  <input type="text" class="input_200" id="taxonName" name="taxonName" size=40/>
		    </td></tr>
		  </table>
        </td>
        <td>
          <input src="<%= AntwebProps.getDomainApp() %>/image/magnifyGlassButton.png" border="0" type=image value="Search &#187;">
        </td>	
	  </tr>
	</table>

	<script>
		$("#taxonName").autocomplete("<%= AntwebProps.getDomainApp() %>/search/autoCompleteKeys.jsp"); 
	</script>
		
    </html:form>
<% } %>


<%-- Basic Search (Google, the whole site): small and without blank lines around it, so Advanced Search starts high
     on the page (Brian Fisher 2026-12-11: "too much white space above and below"; he rarely uses it). --%>
<style>#basic_search { margin:6px 0 4px; } #basic_search .basic_search_title { font-size:16px; margin:0 0 2px; }
#basic_search .gsc-control-cse { padding:4px 0 !important; } #basic_search .gsc-search-box { margin-bottom:0 !important; }</style>
<div id="basic_search">
	<h2 class="basic_search_title">Basic Search <span style="font-weight:normal;font-size:13px;color:#555">(Google, the whole site)</span></h2>
	<%@ include file="/search/searchBox3.jsp" %>
</div>

<%-- The Feedback button at the right end of the heading row "Advanced Search" (a curator, 22 Dec 2026: the form had
     none). Before the search form, not in it: the button's dialog has a form of its own. --%>
<div id="adv_feedback" style="float:right; margin:6px 0 0 16px;"><%@ include file="/common/feedbackButton.jsp" %></div>
	<html:form method="GET" action="advancedSearch">
	<input type="hidden" name="searchMethod" value="advancedSearch">
	<input type="hidden" name="advanced" value="true">
	<input type="hidden" name="isIgnoreInsufficientCriteria" value="false">
	<input type="hidden" name="sortBy" value="taxonname">
	
	<html:hidden property="collGroupOpen"/>
	<html:hidden property="specGroupOpen"/>
	<html:hidden property="geoGroupOpen"/>
	<html:hidden property="typeGroupOpen"/>
	<!-- html: hidden property="otherGroupOpen"/ -->

	<html:hidden property="typeGroupOpen"/>

	<h1>Advanced Search</h1>
	<p id="adv_try_new" style="margin:4px 0 8px;padding:6px 10px;font-size:13px;background:#eef2f6;border:1px solid #c8d3dc;border-radius:4px">This is the classic search form. <a href="<%= AntwebProps.getDomainApp() %>/filters.do"><b>Try the new search page</b></a>: all filters on one screen.</p>
    <div class="clear"></div>
    <div class="page_divider"></div>
</div>
<!-- /div -->

<div id="page_data">
    <div id="overview_data">

Search the AntWeb database for world ants, including types. 
Click <b>SHOW | HIDE</b> to add more criteria to your search.

<%-- The long help text is closed at first and opens on a click (Brian Fisher 2026-12-10); the boxes that take
     a list carry their own short hints. --%>
<details id="search_help" style="margin:8px 0;">
<summary style="cursor:pointer; font-weight:bold; color:#556b83;">How to search: exact searches, several entries, pasted lists</summary>
<jsp:include page="/search/instruct.jsp" flush="true"/>
</details>

<%-- Design review 2026-12-10, Brian Fisher 2026-12-11: the four boxes that take a pasted list, open together at the
     top (the code boxes were in closed sections, as Compare images once was), large enough to check a list by eye,
     with a count under each (script adv_list_counts). Tests: tests/unit/test_search_form_layout.py,
     tests/e2e/test_search_code_lists.py, test_search_name_lists.py. --%>
<div id="adv_paste_lists">
<style>
#adv_paste_lists { margin:10px 0 14px; }
#adv_paste_lists h3 { margin-bottom:2px; }
.adv_paste_note { font-size:13px; color:#555; margin-bottom:8px; }
.adv_paste_grid { display:grid; grid-template-columns:repeat(auto-fit, minmax(260px, 1fr)); gap:14px 28px; max-width:900px; }
.adv_paste_cell { min-width:0; }
.adv_paste_label { display:block; font-weight:bold; margin-bottom:4px; }
.adv_paste_cell select { margin-bottom:4px; }
textarea.adv_list { display:block; width:100%; max-width:420px; box-sizing:border-box; font:13px/1.35 Menlo, Consolas, "Courier New", monospace; color:#222; padding:6px; border:1px solid #999; border-radius:3px; }
.adv_paste_cell .adv_list_hint { font-size:12px; color:#555; margin-top:2px; max-width:420px; }
.adv_list_count { font-size:12px; color:#1d4f80; font-weight:bold; min-height:1em; }
</style>
<h3>Names and codes</h3>
<div class="adv_paste_note">Each box takes one entry, or a list pasted from a spreadsheet, one per line.</div>
<div class="adv_paste_grid">
  <div class="adv_paste_cell">
    <label class="adv_paste_label" for="adv_list_name">Taxonomic name</label>
    <html:select styleClass="input_150" property="searchType">
		<html:option value="equals">Equals</html:option>
		  <html:option value="contains">Contains</html:option>
		</html:select>
    <html:textarea styleId="adv_list_name" styleClass="adv_list" property="name" rows="8" title="One name, or a list of names, one per line: genus and species (Mystrium rogeri). In a pasted list a genus and species finds that species only; to find a subspecies, add its full name (Pheidole megacephala atrox). Authors and years are ignored."/>
    <div class="adv_list_hint">One name, or paste a list of names, one per line (genus and species, as copied from Excel; an author and year are ignored). In a pasted list a name of two or three words finds that name only, also with Contains; a single word finds the names that contain it (Contains) or a genus or last word (Equals).</div>
    <div class="adv_list_count" data-for="name" data-unit="names" aria-live="polite"></div>
  </div>
  <div class="adv_paste_cell">
    <label class="adv_paste_label" for="adv_list_specimenCode">Specimen code</label>
    <html:select styleClass="input_150" property="specimenCodeSearchType">
			  <html:option value="equals">Equals</html:option>
			  <html:option value="contains">Contains</html:option>
			</html:select>
    <html:textarea styleId="adv_list_specimenCode" styleClass="adv_list" property="specimenCode" rows="8" title="One specimen code, or a list of codes, one per line or separated by spaces or commas"/>
    <div class="adv_list_hint">One code, or paste a list, one per line (several CASENT codes at once).</div>
    <div class="adv_list_count" data-for="specimenCode" data-unit="codes" aria-live="polite"></div>
  </div>
  <div class="adv_paste_cell">
    <label class="adv_paste_label" for="adv_list_collectionCode">Collection code</label>
    <html:select styleClass="input_150" property="collectionCodeSearchType">
			  <html:option value="equals">Equals</html:option>
			  <html:option value="contains">Contains</html:option>
			</html:select>
    <html:textarea styleId="adv_list_collectionCode" styleClass="adv_list" property="collectionCode" rows="8" title="One collection code, or a list of codes, one per line or separated by spaces or commas"/>
    <div class="adv_list_hint">One code, or paste a list, one per line.</div>
    <div class="adv_list_count" data-for="collectionCode" data-unit="codes" aria-live="polite"></div>
  </div>
  <div class="adv_paste_cell">
    <label class="adv_paste_label" for="adv_list_places">Places</label>
    <html:textarea styleId="adv_list_places" styleClass="adv_list" property="places" rows="8" title="Countries, states or provinces (adm1) or counties (adm2): one per line or separated by commas. Each name finds the specimens collected there."/>
    <div class="adv_list_hint">Countries, states, provinces or counties, one per line or separated by commas (Marin, Sonoma).</div>
    <div class="adv_list_count" data-for="places" data-unit="places" aria-live="polite"></div>
  </div>
</div>
</div><%-- end adv_paste_lists --%>

<p><h3>Scientific Name:</h3>


		<div class=adv_left_col>
		Family:
		</div>
		
		<div class=adv_mid_col>
		<html:select styleClass="input_150" property="familySearchType" value="equals">
          <html:option value="equals">Equals</html:option>
          <html:option value="notEquals">Not Equals</html:option>
		  <html:option value="contains">Contains</html:option>
		</html:select>
		</div>
		
		<div class=adv_right_col>
		<html:text styleClass="input_150" property="family" value="Formicidae"/>
		</div>

		<br clear=all>

		<div class=adv_left_col>
		Subfamily:
		</div>
		
		<div class=adv_mid_col>
		<html:select styleClass="input_150" property="subfamilySearchType" value="equals">
		<html:option value="equals">Equals</html:option>
		  <html:option value="contains">Contains</html:option>
		</html:select>
		</div>
		
<% if (LoginMgr.isAdmin(request)) { %>
		<div class=adv_mid_col>
		<html:select styleClass="input_150" property="subfamily">
		  <html:option value="none">&nbsp;</html:option>
		  <html:option value="agroecomyrmecinae">Agroecomyrmecinae</html:option>
		  <html:option value="amblyoponinae">Amblyoponinae</html:option>
		  <html:option value="aneuretinae">Aneuretinae</html:option>
		  <html:option value="apomyrminae">Apomyrminae</html:option>
		  <html:option value="dolichoderinae">Dolichoderinae</html:option>
		  <html:option value="dorylinae">Dorylinae</html:option>
		  <html:option value="ectatomminae">Ectatomminae</html:option>
		  <html:option value="formicinae">Formicinae</html:option>
		  <html:option value="heteroponerinae">Heteroponerinae</html:option>
		  <html:option value="leptanillinae">Leptanillinae</html:option>
		  <html:option value="martialinae">Martialinae</html:option>
		  <html:option value="myrmeciinae">Myrmeciinae</html:option>
		  <html:option value="myrmicinae">Myrmicinae</html:option>
		  <html:option value="paraponerinae">Paraponerinae</html:option>
		  <html:option value="ponerinae">Ponerinae</html:option>
		  <html:option value="proceratiinae">Proceratiinae</html:option>
		  <html:option value="pseudomyrmecinae">Pseudomyrmecinae</html:option>
		</html:select>
		</div>
<% } else { %>				
		<div class=adv_right_col>
		<html:text styleClass="input_150" property="subfamily" />
		</div>
<% } %>
		<br clear=all>

		<div class=adv_left_col>
		Genus:
		</div>
		
		<div class=adv_mid_col>
		<html:select styleClass="input_150" property="genusSearchType" value="equals">
		  <html:option value="equals">Equals</html:option>
		  <html:option value="contains">Contains</html:option>
		</html:select>
		</div>
		
<% if (LoginMgr.isAdmin(request)) { %>
		<div class=adv_mid_col>
		<html:select styleClass="input_150" property="genus">
		  <html:option value="none">&nbsp;</html:option>
<%
     for (Genus genus : TaxonMgr.getGenera()) { 
       if (genus.isValid()) { %>
		  <html:option value="<%= genus.getName() %>"><%= Formatter.initCap(genus.getName()) %></html:option>       
  <%   } %>		  
<%   } %>		  
		</html:select>
		</div>
<% } else { %>						
		<div class=adv_right_col>
		<html:text styleClass="input_150" property="genus" />
		</div>
<% } %>


		<br clear=all>

		<div class=adv_left_col>
		Species:
		</div>
		
		<div class=adv_mid_col>
		<html:select styleClass="input_150" property="speciesSearchType">
		  <html:option value="equals">Equals</html:option>
		  <html:option value="contains">Contains</html:option>
		</html:select>
		</div>
		
		<div class=adv_right_col>
		<html:text styleClass="input_150" property="species" />
		</div>

		<br clear=all>

		<div class=adv_left_col>
		Subspecies:
		</div>
		
		<div class=adv_mid_col>
		<html:select styleClass="input_150" property="subspeciesSearchType">
		  <html:option value="equals">Equals</html:option>
		  <html:option value="contains">Contains</html:option>
		</html:select>
		</div>
		
		<div class=adv_right_col>
		<html:text styleClass="input_150" property="subspecies" />
		</div>
		<br clear=all>


		<p><h3>Geographic Distribution: <a class=footer_href href=# onclick="toggleSection('geo'); return false;" title="SHOW | HIDE">SHOW | HIDE</a></h3>
		<div id="geo" style="display:none;">
			<div class=adv_left_col>
			Biogeographic region:
			</div>
		
			<div class=adv_span_col>

			<%  if (false) { %>
			<!-- !AntwebProps.isDevMode() -->
			<html:select styleClass="input_150" property ="bioregion"> 
			<html:option value="">Any!</a></html:option>
			<html:option value="Afrotropical">Afrotropical</html:option>
			<html:option value="Australian">Australian</html:option>
			<html:option value="Eurasian">Eurasian</html:option>
			<html:option value="Indo-Australian">Indo-Australian</html:option>
			<html:option value="Malagasy">Malagasy</html:option>
			<html:option value="Nearctic">Nearctic</html:option>
			<html:option value="Neotropical">Neotropical</html:option>
			<html:option value="Oriental">Oriental</html:option>
			<html:option value="Palearctic">Palearctic</html:option>
			<html:option value="Paleotropical">Paleotropical</html:option>
			</html:select>
			<% } else { %>
			<%= request.getAttribute("bioregionGenInc") %>
			<% } %>

			</div>

			<br clear=all>

			<div class=adv_left_col>
			Country/Island:
			</div>
			<div class=adv_span_col>
			<%= request.getAttribute("countryGenInc") %>
			</div>

			<br clear=all>

			<div class=adv_left_col>
			Primary administrative division:
			</div>
			<div class=adv_span_col>
			<%= request.getAttribute("adm1GenInc") %>
			</div>

			<br clear=all>

			<div class=adv_left_col>
			Secondary administrative division:
			</div>
			<div class=adv_mid_col>
			<html:select styleClass="input_150" property="adm2SearchType">
			  <html:option value="equals">Equals</html:option>
			  <html:option value="contains">Contains</html:option>
			</html:select>
			</div>
			<div class=adv_right_col>
			<html:text styleClass="input_150" property="adm2"/>
			</div>

			<br clear=all>

			<div class=adv_left_col>
			Location:
			</div>
			<div class=adv_mid_col>
			<html:select styleClass="input_150" property="localityNameSearchType">
			  <html:option value="equals">Equals</html:option>
			  <html:option value="contains">Contains</html:option>
			</html:select>
			</div>
			<div class=adv_right_col>
			<html:text styleClass="input_150" property="localityName"/>
			</div>

			<br clear=all>


			<div class=adv_left_col>
			Locality code:
			</div>
			<div class=adv_mid_col>
			<html:select styleClass="input_150" property="localityCodeSearchType">
			  <html:option value="equals">Equals</html:option>
			  <html:option value="contains">Contains</html:option>
			</html:select>
			</div>
			<div class=adv_right_col>
			<html:textarea styleClass="input_150" property="localityCode" rows="1" style="resize:vertical" title="One locality code, or a list of codes, one per line or separated by spaces or commas"/>
			<div class="adv_list_hint" style="font-size:12px; color:#555; margin-top:2px;">One code, or paste a list, one per line.</div>
			</div>

			<br clear=all>

			<div class=adv_left_col>
			Habitat:
			</div>
			<div class=adv_mid_col>
			<html:select styleClass="input_150" property="habitatSearchType">
			  <html:option value="equals">Equals</html:option>
			  <html:option value="contains">Contains</html:option>
			</html:select>
			</div>
			<div class=adv_right_col>
			<html:text styleClass="input_150" property="habitat"/>
			</div>

			<br clear=all>

			<div class=adv_left_col>
			Elevation (m):
			</div>
			<div class=adv_mid_col>
			<html:select styleClass="input_150" property="elevationSearchType">
			  <html:option value="equals">Equals</html:option>
			  <html:option value="greaterThanOrEqual">Greater than or equal</html:option>
			  <html:option value="lessThanOrEqual">Less than or equal</html:option>
			</html:select>
			</div>
			<div class=adv_right_col>
			<html:text styleClass="input_150" property="elevation"/>
			</div>

			<br clear=all>    
		</div>

		<p><h3>Collection Information: <a class=footer_href href=# onclick="toggleSection('coll'); return false;" title="SHOW | HIDE">SHOW | HIDE</a></h3>
		<div id="coll" style="display:none;">
			<div class=adv_left_col>
			Method:
			</div>
			<div class=adv_mid_col>
			<html:select styleClass="input_150" property="methodSearchType">
			  <html:option value="equals">Equals</html:option>
			  <html:option value="contains">Contains</html:option>
			</html:select>
			</div>
			<div class=adv_right_col>
			<html:text styleClass="input_150" property="method"/>
			</div>

			<br clear=all>

			<div class=adv_left_col>
			Microhabitat:
			</div>
			<div class=adv_mid_col>
			<html:select styleClass="input_150" property="microhabitatSearchType">
			  <html:option value="equals">Equals</html:option>
			  <html:option value="contains">Contains</html:option>
			</html:select>
			</div>
			<div class=adv_right_col>
			<html:text styleClass="input_150" property="microhabitat"/>
			</div>

			<br clear=all>
			<div class=adv_left_col>
			Collected by:
			</div>
			<div class=adv_mid_col>
			<html:select styleClass="input_150" property="collectedBySearchType">
			  <html:option value="equals">Equals</html:option>
			  <html:option value="contains">Contains</html:option>
			</html:select>
			</div>
			<div class=adv_right_col>
			<html:text styleClass="input_150" property="collectedBy"/>
			</div>

			<br clear=all>

			<%-- A curator looked here for the collection code (22 Dec 2026); its box is with the list boxes at the top. One
			     field only, so this row leads to it. --%>
			<div class=adv_left_col>
			Collection code:
			</div>
			<div class=adv_mid_col>&nbsp;</div>
			<div class=adv_right_col>
			<a id="adv_coll_code_link" href="#adv_list_collectionCode" onclick="var b = document.getElementById('adv_list_collectionCode'); if (b) { b.scrollIntoView({block: 'center'}); b.focus(); return false; }">In the box Collection code</a>, under Names and codes at the top of this form (one code or a list).
			</div>

			<br clear=all>

			<div class=adv_left_col>
			Date collected:
			</div>
			<div class=adv_mid_col>
			<html:select styleClass="input_150" property="dateCollectedSearchType">
			  <html:option value="equals">Equals</html:option>
			  <html:option value="greaterThanOrEqual">On or after</html:option>
			  <html:option value="lessThanOrEqual">On or before</html:option>
			</html:select>
			</div>
			<div class=adv_right_col>
			<html:text styleClass="input_150" property="dateCollected"/> (format yyyy-mm-dd)
			</div>

			<br clear=all>

		</div>

		<p><h3>Specimen Information: <a class=footer_href href=# onclick="toggleSection('spec'); return false;" title="SHOW | HIDE">SHOW | HIDE</a></h3>
		<div id="spec" style="display:none;">
		

			<div class=adv_left_col>
			Located at:
			</div>
		
			<div class=adv_mid_col>
			<html:select styleClass="input_150" property="locatedAtSearchType">
			  <html:option value="equals">Equals</html:option>
			  <html:option value="contains">Contains</html:option>
			</html:select>
			</div>
		
			<div class=adv_right_col>
			<html:text styleClass="input_150" property="locatedAt"/>
			</div>

			<br clear=all>

			<div class=adv_left_col>
			Life Stage:
			</div>
			<div class=adv_mid_col>
			<html:select styleClass="input_150" property="lifeStageSearchType">
			  <html:option value="contains">Contains</html:option>
			</html:select>
			</div>
			<div class=adv_right_col>
			<html:text styleClass="input_150" property="lifeStage"/>
			</div>
			<br clear=all>
			
			<div class=adv_left_col>
			Caste/Subcaste:
			</div>
			<div class=adv_span_col>
			<html:hidden property="casteSearchType" value="contains"/>
			<html:select styleClass="input_150" property="caste">
			  <html:option value="">Any</html:option> 
			  <html:option value="male">&nbsp;&nbsp;Male</html:option>
			  <html:option value="ergatoidMale">&nbsp;&nbsp;&nbsp;&nbsp;ergatoid</html:option>
			  <html:option value="alateMale">&nbsp;&nbsp;&nbsp;&nbsp;alate</html:option>
			  <html:option value="queen">&nbsp;&nbsp;Queen</html:option>
			  <html:option value="ergatoidQueen">&nbsp;&nbsp;&nbsp;&nbsp;ergatoid</html:option>
			  <html:option value="alateDealateQueen">&nbsp;&nbsp;&nbsp;&nbsp;alate/dealate</html:option>
			  <html:option value="brachypterous">&nbsp;&nbsp;&nbsp;&nbsp;brachypterous</html:option>
			  <html:option value="worker">&nbsp;&nbsp;Worker</html:option>
			  <html:option value="majorSoldier">&nbsp;&nbsp;&nbsp;&nbsp;major/soldier</html:option>
			  <html:option value="normal">&nbsp;&nbsp;&nbsp;&nbsp;normal</html:option>
			  <html:option value="other">&nbsp;&nbsp;Other</html:option>
			  <html:option value="intercaste">&nbsp;&nbsp;&nbsp;&nbsp;intercaste</html:option>
			  <html:option value="gynandromorph">&nbsp;&nbsp;&nbsp;&nbsp;gynandromorph</html:option>
			  <html:option value="larvaPupa">&nbsp;&nbsp;&nbsp;&nbsp;larva/pupa</html:option>
			</html:select>
			</div>

			<br clear=all>

			<div class=adv_left_col>
			Medium:
			</div>
		
			<div class=adv_mid_col>
			<html:select styleClass="input_150" property="mediumSearchType">
			  <html:option value="equals">Equals</html:option>
			  <html:option value="contains">Contains</html:option>
			</html:select>
			</div>
		
			<div class=adv_right_col>
			<html:text styleClass="input_150" property="medium"/>
			</div>

			<br clear=all>
			<div class=adv_left_col>
			Specimen Notes:
			</div>		
			<div class=adv_mid_col>
			<html:select styleClass="input_150" property="specimenNotesSearchType">
			  <html:option value="contains">Contains</html:option>
			</html:select>
			</div>
		
			<div class=adv_right_col>
			<html:text styleClass="input_150" property="specimenNotes"/>
			</div>
			<br clear=all>

			<div class=adv_left_col>
			DNA Extraction Notes:
			</div>
			<div class=adv_mid_col>
			<html:select styleClass="input_150" property="dnaExtractionNotesSearchType">
			  <html:option value="contains">Contains</html:option>
			</html:select>
			</div>
			<div class=adv_right_col>
			<html:text styleClass="input_150" property="dnaExtractionNotes"/>
			</div>
			
			<br clear=all>
			<div class=adv_left_col>
			Museum:
			</div>
			<div class=adv_span_col>
			<html:hidden property="museumCodeSearchType" value="equals"/>
			<html:select styleClass="input_150" property="museumCode">
			  <html:option value="">Any</html:option> 
			  <%
			    ArrayList<Museum> museums = MuseumMgr.getMuseums();
			    for (Museum museum : museums) { %>
                  <html:option value="<%= museum.getCode() %>">&nbsp;&nbsp;<%= museum.getCode() %></html:option> 
			 <% } %>
			</html:select>
			</div>			
			
			<br clear=all>
			<div class=adv_left_col>
			Owned by:
			</div>
		
			<div class=adv_mid_col>
			<html:select styleClass="input_150" property="ownedBySearchType">
			  <html:option value="equals">Equals</html:option>
			  <html:option value="contains">Contains</html:option>
			</html:select>
			</div>
		
			<div class=adv_right_col>
			<html:text styleClass="input_150" property="ownedBy"/>
			</div>

			<br clear=all>

			<div class=adv_left_col>
			Uploaded:
			</div>
		
			<div class=adv_mid_col>
			<html:select styleClass="input_150" property="createdSearchType">
			  <html:option value="equals">Equals</html:option>
			  <html:option value="greaterThanOrEqual">On or after</html:option>
			  <html:option value="lessThanOrEqual">On or before</html:option>
			</html:select>
			</div>
		
			<div class=adv_right_col>
			<html:text styleClass="input_150" property="created"/> (format yyyy-mm-dd)
			</div>

		<br clear=all>

			<div class=adv_left_col>
			Uploaded by:
			</div>
			<div class=adv_span_col>
			<html:select styleClass="input_150" property="groupName">
			  <html:option value="">Any</html:option> 			  
			<% ArrayList<Group> groups = GroupMgr.getUploadGroups(); 
			   for (Group group : groups ) {
				 out.println("<option value='" + group.getName() + "'>" + group.getName() + "</option>");
			   } %>						
			</html:select>
			</div>

		<br clear=all>

			<div class=adv_left_col>
			Upload ID:
			</div>
			<div class=adv_right_col>
			<html:text styleClass="input_150" property="uploadId"/>
			</div>

		<br clear=all>

        </div>

		<p><h3>Type Information: <a class=footer_href href=# onclick="toggleSection('type'); return false;" title="SHOW | HIDE">SHOW | HIDE</a></h3>
		<div id="type" style="display:none;">

			<div class=adv_left_col>
			Type status contains:
			</div>
			<div class=adv_right_col>
			<html:text styleClass="input_150" property="type"/>
			</div>

			<br clear=all>

			<%-- Type of (protonym), 2026-12-21 (Brian Fisher): the type specimens of a name as first described (TypeOf) --%>
			<div class=adv_left_col>
			<label for="typeOf">Type of (protonym):</label>
			</div>
			<div class=adv_right_col>
			<html:text styleClass="input_150" styleId="typeOf" property="typeOf"/>
			</div>
			<br clear=all>
			<div id="typeOf_hint" style="font-size:12px; color:#555; margin:2px 0 6px;">The name as first described, or a later combination of it, without subgenus, var. or subsp.</div>

			<br clear=all>

			<div class=adv_left_col>
				<% 
				//if (AntwebProps.isDevMode()) AntwebUtil.log("images:" + advancedSearchForm.getImages()); 
				String typesOnSelected = "";
				String typesOffSelected = " selected ";
				if (advancedSearchForm.getTypes() != null && advancedSearchForm.getTypes().equals("on")) {
				  typesOnSelected = " selected ";
				  typesOffSelected = "";
				}
				%>
				Types only: 
				<select name="types" class="input_150" property="types">
				  <option value="on" <%= typesOnSelected %>>On</option>
				  <option value="off" <%= typesOffSelected %>>Off</option>
				</select>
			</div>

			<br clear=all>
        </div>

		<p><h3>Other Information:</h3>
			<div class=adv_left_col>
			<% String statusSetDefault = advancedSearchForm.getStatusSet(); %>
			<%@include file="/common/statusSetSelectDisplay.jsp" %>
			</div><%-- this column was left open: everything below it sat in its 250 px (2026-12-10) --%>

			<%
			A.log("images:" + advancedSearchForm.getImagesOnly()); 
			String imagesOnSelected = "";
			String imagesOffSelected = " selected ";
			if (advancedSearchForm.getImagesOnly() != null && advancedSearchForm.getImagesOnly().equals("on")) {
			  imagesOnSelected = " selected ";
			  imagesOffSelected = "";
			}
			%>

			<br clear=all>

			<div class=adv_left_col>
			Images only:
			<select name="imagesOnly" class="input_150" property="imagesOnly">
			  <option value="on" <%= imagesOnSelected %>>On</option>
			  <option value="off" <%= imagesOffSelected %>>Off</option>
			</select>
			</div>

			<br clear=all>

			<div class=adv_left_col>
			Red Flag: <html:select styleClass="input_150" property="redFlagOption" value="exclude">
			  <html:option value="exclude">Exclude</html:option>
			  <html:option value="include">Include</html:option>
			  <html:option value="only">Only</html:option>
			</html:select>
			</div>

			<br clear=all>

			<!-- p>Images only <html :checkbox property="images"/ -->

			 <!-- <br>Species Only: <html :checkbox property="speciesOnly"/> -->
			<div class=adv_left_col>
			Group by: <html:select styleClass="input_150" property="resultRank" value="specimen">
			<% 
			   if (LoginMgr.isAdmin(accessLogin)) { %>
			  <html:option value="locality">Locality</html:option>
			<% } %>
			  <html:option value="subfamily">Subfamily</html:option>
			  <html:option value="genus">Genus</html:option>
			  <html:option value="species">Species</html:option>
			  <html:option value="specimen">Specimen</html:option>
			</html:select>
			</div>

			<br clear=all>

			<%-- Show results as (Brian Fisher 2026-12-10): the four outputs were a pulldown at the very bottom that
			     the ant team did not open. Now visible choices (radio buttons drawn as buttons) beside a Search
			     button with a word, in a bar that stays at the bottom of the window while the form is filled in
			     (position:sticky: at the end of the form it rests in its place). --%>
			<style>
			#adv_submit_bar { position:sticky; bottom:0; z-index:5; clear:both; display:flex; flex-wrap:nowrap; gap:6px 6px; align-items:center; font-size:13px;
			    background:#fff; border-top:1px solid #ccc; box-shadow:0 -6px 8px -8px rgba(0,0,0,.35); padding:10px 0; margin-top:10px; }
			#adv_submit_bar .adv_bar_label { font-weight:bold; margin-right:4px; white-space:nowrap; font-size:13px; }
			label.adv_out { position:relative; }
			label.adv_out input { position:absolute; opacity:0; width:1px; height:1px; }
			label.adv_out span { display:inline-block; padding:5px 9px; font-size:13px; white-space:nowrap; border:1px solid #999; border-radius:4px; background:#fff; color:#222; cursor:pointer; }
			label.adv_out input:checked + span { border:2px solid #2a6db0; color:#1d4f80; font-weight:bold; padding:4px 8px; }
			label.adv_out input:checked + span::before { content:"\2713\00a0"; }
			label.adv_out input:focus-visible + span { outline:2px solid #253035; outline-offset:1px; }
			#adv_search_button { margin-left:auto; flex:none; padding:7px 22px; font-size:14px; border:0; border-radius:4px; background:#2a6db0; color:#fff; font:inherit; font-weight:bold; cursor:pointer; }
			#adv_search_button:hover { background:#1d4f80; }
			html { scroll-padding-bottom:80px; }
			#page_data .input_150 { font-size:14px; color:#222; padding:4px 6px; min-height:30px; box-sizing:border-box; }
			#adv_output_notes { clear:both; font-size:12px; color:#555; padding:4px 0 0; }
			@media (max-width: 900px) { #adv_submit_bar { flex-wrap:wrap; } }
			@media (max-width: 700px) { #page_data .input_150 { min-height:40px; } label.adv_out span, #adv_search_button { min-height:40px; box-sizing:border-box; padding-top:10px; padding-bottom:10px; } #adv_search_button { margin-left:auto; } }
			</style>
			<div id="adv_output_notes">
			View images: every image of the specimens found, one row a specimen (head, profile, dorsal, label, photographer), 300 a page; pasted specimen codes keep their order.<br>
			Map defaults to locality if count &gt; 1000.<br>
			Compare images: the images of up to 10 species side by side (paste their names, one per line, into Taxonomic name).
			</div>
			<div id="adv_submit_bar">
			  <span class="adv_bar_label" id="adv_bar_label">Show results as</span>
			  <span role="radiogroup" aria-labelledby="adv_bar_label" style="display:contents">
			  <label class="adv_out"><input type="radio" name="output" value="list" checked><span>List</span></label>
			  <label class="adv_out"><input type="radio" name="output" value="viewImages"><span>View images</span></label>
			  <label class="adv_out"><input type="radio" name="output" value="mapSpecimen"><span>Map specimens</span></label>
			  <label class="adv_out"><input type="radio" name="output" value="mapLocality"><span>Map localities</span></label>
			  <label class="adv_out"><input type="radio" name="output" value="compareImages"><span>Compare images</span></label>
			  </span>
			  <button type="submit" id="adv_search_button">Search</button>
			</div><%-- end adv_submit_bar --%>
		
    </div>
</div>

</html:form>
<%-- The boxes that take a pasted list show an example while they are empty (the Struts tag has no placeholder attribute). --%>
<%-- How many names or codes each list box holds, as it is filled (design review 2026-12-10). Codes: separated by
     line breaks, tabs, spaces or commas, as GenericSearch reads them; names: one per line. --%>
<script id="adv_list_counts">
(function () {
  function n(box, unit) {
    var v = box.value.trim();
    if (!v) return 0;
    var parts = unit === 'names' ? v.split(/\n+/) : unit === 'places' ? v.split(/[\n,;\t]+/) : v.split(/[\s,]+/);
    return parts.filter(function (x) { return x.trim(); }).length;
  }
  Array.prototype.slice.call(document.querySelectorAll('.adv_list_count')).forEach(function (out) {
    var box = document.querySelector('textarea[name="' + out.getAttribute('data-for') + '"]');
    if (!box) return;
    var unit = out.getAttribute('data-unit');
    function show() { var k = n(box, unit); out.textContent = k > 1 ? k.toLocaleString('en-US') + ' ' + unit : ''; }
    box.addEventListener('input', show);
    show();
  });
})();
</script>
<script id="adv_list_placeholders">
(function () {
  var examples = { name: 'Mystrium rogeri\nMystrium mysticum', specimenCode: 'CASENT0101670\nCASENT0104561',
                   collectionCode: 'BLF01234\nBLF01235', localityCode: 'one code per line', places: 'Comoros\nMayotte' };
  for (var box in examples) {
    var e = document.querySelector('textarea[name="' + box + '"]');
    if (e) e.placeholder = examples[box];
  }
})();
</script>


