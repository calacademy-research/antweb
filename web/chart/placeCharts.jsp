<%-- Place-page charts, option A (Brian Fisher 2026-12-10; PlaceCharts): species and specimens per subfamily as
     bars, the endemic / native / introduced bar and the imaging progress bar, drawn on the server from the numbers
     of the statistics table above. Statically included by overview-body.jsp (uses overview, placeImages,
     validShown, showEndemism, isSpeciesListOnly, listBase, curatedView). Replaced the d3pie pies (chart/pieChart.jsp,
     still used by overviews-body.jsp). Tests: PlaceChartsTest, tests/e2e/test_place_charts.py. --%>
<%
  {
    String pcSubfamilyBase = AntwebProps.getDomainApp() + "/description.do?" + overview.getParams() + "&rank=subfamily&subfamily=";
    String pcSpecies = org.calacademy.antweb.util.PlaceCharts.bars("Species per subfamily",
        "Species and morphospecies on this place's list, largest first; a name opens that subfamily here.",
        org.calacademy.antweb.util.PlaceCharts.slices(overview.getTaxonSubfamilyDistJson()), pcSubfamilyBase);
    String pcSpecimens = isSpeciesListOnly ? "" : org.calacademy.antweb.util.PlaceCharts.bars("Specimens per subfamily",
        "Specimens in AntWeb from this place, largest first.",
        org.calacademy.antweb.util.PlaceCharts.slices(overview.getSpecimenSubfamilyDistJson()), pcSubfamilyBase);
    String pcEndemism = showEndemism ? org.calacademy.antweb.util.PlaceCharts.endemism(validShown,
        overview.getEndemicSpeciesCount(), overview.getIntroducedSpeciesCount()) : "";
    // Brian Fisher 2026-12-11: "we care how many of the species from that place are imaged", not the specimens; the
    // specimens-imaged bar is gone until a species-imaged bar (valid names and morphospecies of the list) replaces it.
    int[] pcImagedSpecies = (int[]) request.getAttribute("placeImagedSpecies");   // {imaged, names}, OverviewAction
    String pcImaged = pcImagedSpecies == null ? "" : org.calacademy.antweb.util.PlaceCharts.speciesImaged(
        pcImagedSpecies[0], pcImagedSpecies[1], placeWord, listBase + "species" + curatedView + "&images=true");
    // species per adm1 (country) or per country (subregion, bioregion), Brian Fisher 2026-12-11; OverviewAction.setPlaceRichness
    String pcRichness = (String) request.getAttribute("placeRichness");
    if (pcRichness == null) pcRichness = "";
    if (!(pcSpecies + pcSpecimens + pcEndemism + pcImaged + pcRichness).isEmpty()) {
%>
<%= org.calacademy.antweb.util.PlaceCharts.CSS %>
<div class="place_charts" id="place_charts">
<%= pcSpecies %>
<div><%= pcImaged %><%= pcEndemism %></div>
<%= pcSpecimens %>
<%= pcRichness %>
</div>
<%
    }
  }
%>
