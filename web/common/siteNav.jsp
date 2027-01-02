<%-- The navigation under the header (tiles attribute siteNav of common/antweb-defs.jsp and antwebSecure-defs.jsp).
     Reads the request's taxon (the session's only where the page has none) and the request's overview (OverviewMgr.getOverview), includes common/menuBar.jsp, then:
     nothing more on the home page (request URI with index.jsp or without .jsp); an empty page_context on the pages
     in its list (about, login, the World Ant Collections pages, the list pages, search pages ...); elsewhere the
     place navigation (projectNav, bioregionNav, museumNav, regionNav, subregionNav, countryNav or adm1Nav.jsp), then
     taxonNav.jsp when the session holds a taxon, else allNav.jsp, and on the right View in AntCat (for the
     request's taxon) and Cite this page with its overlay (common/citeInclude.jsp). Exceptions are logged, not shown. Docs: docs/flows/places.md,
     docs/flows/taxon-pages.md. Tests: tests/e2e/test_login_needed.py. --%>
<%@ taglib uri="/WEB-INF/struts-bean.tld" prefix="bean" %>
<%@ taglib uri="/WEB-INF/struts-html.tld" prefix="html" %>
<%@ taglib uri="/WEB-INF/struts-logic.tld" prefix="logic" %>
<%@ page import="java.io.File" %>
<%@ page import="java.util.*" %>
<%@ page import="org.calacademy.antweb.*" %>
<%@ page import="org.calacademy.antweb.Formatter" %>
<%@ page import="org.calacademy.antweb.util.*" %>
<%@ page import="java.util.*" %>

<%
	// The taxon of this request when its action set one (BrowseAction, BigMapAction). The taxon left in the session
	// by another page is used only where the page itself has none, and never on a place's list (taxonomicPage.do)
	// or a specimen page (specimen.do, specimenImages.do), nor on a map made for this request (request attribute
	// map): their Change View menu opened the genus another tab was browsing (2026-12-21).
	Taxon taxon = null;
	if (request.getAttribute("taxon") instanceof Taxon) {
	  taxon = (Taxon) request.getAttribute("taxon");
	} else if (request.getAttribute("mapTaxon") instanceof Taxon) {
	  taxon = (Taxon) request.getAttribute("mapTaxon");
	} else if (request.getAttribute("map") == null && (request.getRequestURI() == null
	    || (!request.getRequestURI().contains("taxonomicPage") && !request.getRequestURI().contains("/specimen")))) {
	  taxon = (Taxon) session.getAttribute("taxon");
	}

	Overview overview = OverviewMgr.getOverview(request);

	//A.log("siteNav.jsp overview:" + overview + " taxon:" + taxon);

	String uri = null;

	try {
		uri = request.getRequestURI();

		org.calacademy.antweb.Formatter format = new org.calacademy.antweb.Formatter();

		Utility util = new Utility();
		String domainApp = util.getDomainApp();

        // Phones get the same header and search bar as desktop (responsive.css); the separate
        // mobileSearchBar.jsp served by user agent was removed.
      %>

	  <%@ include file="menuBar.jsp" %>

	  <%
		HashMap<String, Project> allProjects = ProjectMgr.getAllProjectsHash();

		//String queryString = HttpUtil.getQueryString(request);
		boolean isChangableView = true;
		//if (uri.contains("bigPicture.jsp")) {
		//  isChangableView = false;
		//} 
		//if (AntwebProps.isDevMode()) AntwebUtil.log("siteNav.jsp requestURI:" + uri);

 	    //String facet = HttpUtil.getFacet(request);
	    //String strutsTarget = facet;
 
		boolean hasIndexStuff = false;
		hasIndexStuff = (uri.indexOf("index.jsp") != -1) || (uri.indexOf(".jsp") == -1);  

        // NPE possibility.
	    //A.log("siteNav.jsp overview:" + overview + " class:" + overview.getClass() + " hasIndexStuff:" + hasIndexStuff + " uri:" + uri);

		if (hasIndexStuff) {
		     // do not display current view stuff
		} else {
			// Do not Cite or add Current View to header on these pages...
			if ( // in page list
				(uri.contains("index.jsp")) 
			 || (uri.contains("about.jsp")) 
			 || (uri.contains("citing_antweb.jsp")) 
			 || (uri.contains("user_guide.jsp")) 
			 || (uri.contains("tools.jsp")) 
			 || (uri.contains("tech.jsp")) 
			 || (uri.contains("staff.jsp")) 
			 || (uri.contains("curators.jsp")) 
			 || (uri.contains("documentation.jsp")) 
			 || (uri.contains("apiV3_1.jsp"))   // the API documentation: no "Current View: allantwebants" (2026-12-09)
			 || (uri.contains("releaseNotes.jsp")) 
			 || (uri.contains("placeRows.jsp"))      // the localities or collections of a search, as its other views (2026-12-27)
			 || (uri.contains("howAntWebCounts.jsp")) 
			 || (uri.contains("press.jsp")) 
			 || (uri.contains("contact.jsp")) 
			 || (uri.contains("comparison.jsp")) 
			 || (uri.contains("mapComparison.jsp")) 
			 || (uri.contains("fieldGuide.jsp")) 
			 || (uri.contains("multiTaxaComparison.jsp")) 
			 || (uri.contains("multiTaxaOneView.jsp")) 
			 || (uri.contains("descEditReport.jsp")) 
			 || (uri.contains("recentSearchResults.jsp")) 
			 // The log-in page (also shown in place of a page that needs a login, Check.loginForFeature): no Change View
			 // menu. Its links were built from the page asked for, minus name= (removeOverview), so an anonymous
			 // getComparison.do?name=formicidae&rank=family got a link without the taxon ("Taxon not found"; 2026-10-27).
			 || (uri.contains("login.jsp")) 
			 || (uri.contains("notLoggedIn.jsp")) 
			 || (uri.contains("geneva.jsp")) 
			 || (uri.contains("genoa.jsp")) 
			 || (uri.contains("basel.jsp")) 
			 || (uri.contains("oxford.jsp")) 
			 || (uri.contains("berlin.jsp")) 
			 || (uri.contains("copenhagen.jsp")) 
			 || (uri.contains("worldants.jsp")) 
			 || (uri.contains("imageLikes.jsp")) 
			 || (uri.contains("editProject.do"))  // Should this be jsp?

			 || (uri.contains("subregions.jsp")) 
			 || (uri.contains("regions.jsp")) 
			 || (uri.contains("countries.jsp")) 
			 || (uri.contains("museums.jsp")) 
			 || (uri.contains("projects.jsp")) 
	 
			 || (uri.contains("message.jsp")) 
			 || (uri.contains("collection.jsp"))
			 || (uri.contains("locality.jsp"))
			 || (uri.contains("advancedSearch.jsp")) 
			 || (uri.contains("filters.jsp"))   // the All filters page: the search does not use the view (Brian 2026-12-20)
			 || (uri.contains("compareImages.jsp"))   // View images of a search, same reason
			 // the map of a search: a result view like the others (2026-12-21: it alone had Current View and Cite this page)
			 || (uri.contains("dynamicMap.jsp") && request.getParameter("searchMethod") != null)
			 || (uri.contains("advancedSearchResults.jsp")) 
			 || (uri.contains("advancedSearchResultsByTaxon.jsp")) 
             || (uri.contains("statsPage.jsp"))
			 ) {
		%>

		<div id="page_context">
		  <div id="view"></div>
		<%  // Collection and locality pages: no place menu, but the Cite this page control every other page has (2026-12-21).
		    // Since 2026-12-29 (Brian Fisher) the lists of places, the numbers and the views of a search too: PageTools.
		    boolean citeOnly = PageTools.cite(uri, request.getParameter("searchMethod") != null);
		    if (citeOnly || PageTools.button(uri) || PageTools.buttonWaits(uri)) { %>
			  <%-- a view of a search: at the right end of the heading's line, no row of its own (antweb.css; 2 Jan 2027) --%>
			  <div id="page_tools"<%= citeOnly && request.getParameter("searchMethod") != null ? " class=\"beside_heading\"" : "" %>>
				<%@ include file="feedbackTool.jsp" %>
				<% if (citeOnly) { %><%@ include file="citeTool.jsp" %><% } %>
			  </div>
			  <% if (citeOnly) { %><%@ include file="citeOverlay.jsp" %><% } %>
		<%  } %>

		<%
			} else { // not in page list
		%>
		<div id="page_context">
		  <!-- div id="view" was causing everything after to be bold -->
		<%      
				// Display some Nav stuff.  Maybe for a Taxon, a Project or an (other kind of) Overview.
				if (overview instanceof Project) {
				  %> <%@ include file="projectNav.jsp" %> <%
				} else 
				if (overview instanceof Bioregion) { %>
				  <%@ include file="bioregionNav.jsp" %> <%
				} else 
				if (overview instanceof Museum) { %> 
				  <%@ include file="museumNav.jsp" %> <%
				} else
				if (overview instanceof Geolocale) {
				  String georank = ((Geolocale) overview).getGeorank();

				  //A.log("siteNav.jsp 2 overview:" + overview + " taxon:" + taxon);

				  if ("region".equals(georank)) {
		%> <%@ include file="regionNav.jsp" %> <%
				  } else 
				  if ("subregion".equals(georank)) {
		%> <%@ include file="subregionNav.jsp" %> <%
				  }
				  if ("country".equals(georank)) {
		%> <%@ include file="countryNav.jsp" %> <%
				  }
				  if ("adm1".equals(georank)) {
	    %> <%@ include file="adm1Nav.jsp" %> <%
				  }
				}

				if (taxon != null) { %>
				  <%@ include file="taxonNav.jsp" %> <%
				} else { %>
				  <%@ include file="allNav.jsp" %> <%
				}

		  %>
			  <%-- Page tools on the right: View in AntCat (for the request's taxon; viewInAntCat.jsp in the body then
			       shows nothing) and Cite this page. --%>
			  <div id="page_tools"><%
				// In its own try, and only for a Taxon: a failure here must not leave page_context unclosed or drop Cite this page.
				String antcatName = "";
				try {
				  Object antcatObj = request.getAttribute("taxon");
				  if (antcatObj instanceof Taxon) {
				    Taxon antcatTaxon = (Taxon) antcatObj;
				    String antcatToolName = java.util.Objects.toString(antcatTaxon.getPrettyConciseName(), "").trim();
				    // not for a morphospecies or an "(indet)" name: AntCat does not have code names (2026-12-21)
				    if (!antcatToolName.isEmpty() && org.calacademy.antweb.home.PlaceTotals.isIdentifiedToGenus(antcatTaxon.getGenus())
				        && org.calacademy.antweb.TaxonPages.inCatalogues(org.calacademy.antweb.TaxonPages.nameKind(antcatTaxon))) antcatName = antcatToolName;
				  }
				} catch (Exception antcatEx) {
				  antcatName = "";
				}
				if (!antcatName.isEmpty()) {
				  // the name, so viewInAntCat.jsp in the body hides its link only when it is the same name
				  request.setAttribute("awAntcatInPageTools", antcatName); %>
				<a class="page_tool" id="antcat_tool" href="https://www.antcat.org/catalog/search?utf8=%E2%9C%93&st=m&qq=<%= java.net.URLEncoder.encode(antcatName, java.nio.charset.StandardCharsets.UTF_8) %>&commit=Go" target="new"><img class="aw-ico" src="<%= AntwebProps.getDomainApp() %>/image/antcat_favicon.png" width="14" height="14" alt="">View in AntCat</a><%
				} %>
				<%@ include file="feedbackTool.jsp" %>
				<%@ include file="citeTool.jsp" %>
			  </div>
			  <%@ include file="citeOverlay.jsp" %>
		<%
			} // end not in page list
		%>

		</div>
	  <% 
		} // hasIndexStuff
	} catch (Exception e) {
	  String message = "siteNav.jsp e:" + e + " trapped on target:" + HttpUtil.getTarget(request) + " taxon:" + taxon;
	  AntwebUtil.log(message);
	  if (AntwebProps.isDevMode()) AntwebUtil.logStackTrace(e);
	  //out.println(message);
	  //throw e;
	}

	//AntwebUtil.logAntwebStackTrace();
%>
