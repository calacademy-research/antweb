<%-- The View in AntCat link (an AntCat search for taxon.getPrettyConciseName()), statically included by the taxon,
     image, comparison and map bodies (showBrowse-body.jsp, taxonPage-body.jsp, imagePage-body.jsp,
     comparison-body.jsp ...). Not shown for names not identified to genus (PlaceTotals.isIdentifiedToGenus). Docs:
     docs/flows/taxon-pages.md. --%><%
    // The View in AntCat link searches AntCat for the name. A name not identified to genus (a placeholder such as
    // "(camponotini)", or indet / undet) has no AntCat entry and its concise name is empty, so no link is shown
    // (PlaceTotals.isIdentifiedToGenus, Brian Fisher's rule of 2026-10-22).
    String antcatViewName = java.util.Objects.toString(taxon.getPrettyConciseName(), "").trim();
    // Already shown at the top right by common/siteNav.jsp (page tools) for the request's taxon: not again here.
    // (only when it is the same name: image, comparison and map bodies can show another taxon)
    if (!antcatViewName.equals(request.getAttribute("awAntcatInPageTools"))
        && !antcatViewName.isEmpty() && org.calacademy.antweb.home.PlaceTotals.isIdentifiedToGenus(taxon.getGenus())
        // not for a morphospecies or an "(indet)" name: AntCat does not have code names (2026-12-21)
        && org.calacademy.antweb.TaxonPages.inCatalogues(org.calacademy.antweb.TaxonPages.nameKind(taxon))) {
%>
<div id="antcat_view">
    <a href="https://www.antcat.org/catalog/search?utf8=%E2%9C%93&st=m&qq=<%= java.net.URLEncoder.encode(antcatViewName, java.nio.charset.StandardCharsets.UTF_8) %>&commit=Go" target="new">View in AntCat</a>
</div>
<% } %>
