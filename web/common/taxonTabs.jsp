<%-- The tab row of a taxon: Overview (description.do), the list of its children (browse.do: Subfamilies, Genera,
     Species or Specimens), Images (images.do) and Map (bigMap.do). One row for every page of a taxon (2026-12-21:
     each page built its own, and the Map tab came and went from tab to tab), statically included by
     taxonPage-body.jsp, showBrowse-body.jsp, imagePage-body.jsp, dynamicMap-body.jsp and the tool pages
     comparison-body.jsp, oneView-body.jsp, mapComparison-body.jsp and search/fieldGuide-body.jsp. The including page
     defines taxon, overview, taxonTab ("overview", "list", "images", "map"; "" on a tool page, where every tab is a
     link) and taxonTabParams (the taxon's and the place's parameters, not escaped). Map is shown when the taxon has
     a specimen with coordinates in the place: the request attribute TaxonPages.HAS_MAP, set by BrowseAction,
     BigMapAction and FieldGuideAction. Docs: docs/flows/taxon-pages.md. Tests:
     tests/unit/test_taxon_pages_review.py, tests/e2e/test_browser.py. --%><%
  {
    Object ttHasMapAttr = request.getAttribute(org.calacademy.antweb.TaxonPages.HAS_MAP);
    boolean ttHasMap = ttHasMapAttr instanceof Boolean ? ((Boolean) ttHasMapAttr).booleanValue() : taxon.hasMap();
    String ttApp = AntwebProps.getDomainApp();
    String ttParams = org.calacademy.antweb.util.Html.escAttr(taxonTabParams == null ? "" : taxonTabParams);
    String ttListName = Rank.getNextPluralRank(taxon.getRank());
    String ttMapHref = ttApp + "/bigMap.do?taxonName=" + org.calacademy.antweb.util.Html.url(taxon.getTaxonName())
        + (overview == null ? "" : "&" + overview.getParams());
%>
        <div class="links" id="taxon_tabs">
            <ul>
                <li id="taxon_tab_overview"><% if ("overview".equals(taxonTab)) { %>Overview<% } else { %><a class="clean_url overview" href="<%= ttApp %>/description.do?<%= ttParams %>">Overview</a><% } %></li>
<%  if (ttListName != null) { %>
                <li id="taxon_tab_list"><% if ("list".equals(taxonTab)) { %><%= ttListName %><% } else { %><a class="clean_url list" href="<%= ttApp %>/browse.do?<%= ttParams %>"><%= ttListName %></a><% } %></li>
<%  } %>
                <li id="taxon_tab_images"><% if ("images".equals(taxonTab)) { %>Images<% } else { %><a class="clean_url images" href="<%= ttApp %>/images.do?<%= ttParams %>">Images</a><% } %></li>
<%  if (ttHasMap || "map".equals(taxonTab)) { %>
                <li id="taxon_tab_map"><% if ("map".equals(taxonTab)) { %>Map<% } else { %><a class="clean_url map" href="<%= org.calacademy.antweb.util.Html.escAttr(ttMapHref) %>">Map</a><% } %></li>
<%  } %>
            </ul>
        </div>
<%
  }
%>
