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
    String pcImaged = isSpeciesListOnly || placeImages == null ? "" : org.calacademy.antweb.util.PlaceCharts.progress(
        "Specimens imaged", placeImages.imagedSpecimens, overview.getSpecimenCount());
    if (!pcImaged.isEmpty()) {
        pcImaged = "<div class=\"pc_section\"><h3 class=\"pc_title\">Imaging progress</h3>" + pcImaged
            + "<div class=\"pc_note\">Label images are not counted. Which species have an image: <a href=\""
            + Html.escAttr(listBase + "species" + curatedView + "&images=true") + "\">the species list's images view</a>.</div></div>";
    }
    if (!(pcSpecies + pcSpecimens + pcEndemism + pcImaged).isEmpty()) {
%>
<%= org.calacademy.antweb.util.PlaceCharts.CSS %>
<div class="place_charts" id="place_charts">
<%= pcSpecies %>
<div><%= pcImaged %><%= pcEndemism %></div>
<%= pcSpecimens %>
</div>
<%
    }
  }
%>
