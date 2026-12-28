<%-- The switch "Fourth image: Label | Map of specimen | Map of species (or genus)" of an images page: links to the page's own
     address (fourth=map or specimen, with Shot "All"; Label names none). In another Shot there is no fourth image: none is
     marked, and Label too opens Shot "All". Static include of
     taxonomicPageImages-body.jsp (a place's Images tab) and taxonChildImages.jsp (a taxon's, 2026-12-27), which set
     fourthRows (the rank of the rows: species, genus or specimen; specimens have no map of the species), fourthShown
     (ImageRowMaps.shown or shownOnTaxon) and fourthWhere (the words of the map's title). Tests:
     tests/unit/test_place_images_fourth_map.py, test_taxon_images_fourth_map.py. --%><%
      // 2026-12-22 (Brian Fisher: "what about the map of specimen?"): three choices, as View images: Label, Map of
      // specimen (fourth=specimen: where the specimen of the row's photographs was collected), Map of species or genus.
      boolean fourthMapShown = ImageRowMaps.MAP.equals(fourthShown);
      boolean fourthSpecimenShown = ImageRowMaps.SPECIMEN.equals(fourthShown);
      String fourthTarget = HttpUtil.getTargetMinusParam(request, ImageRowMaps.FOURTH);
      String fourthMapTarget = ImageRowMaps.mapTarget(fourthTarget, ImageRowMaps.MAP);
      String fourthSpecimenTarget = ImageRowMaps.mapTarget(fourthTarget, ImageRowMaps.SPECIMEN);
      boolean fourthNone = !"a".equals(HttpUtil.shotView(request));   // one image a name: no fourth image is shown
      String fourthLabelTarget = fourthNone ? ImageRowMaps.labelTarget(fourthTarget) : fourthTarget;
      String fourthOn = " aria-current=\"true\""; %>
    <link rel="stylesheet" type="text/css" href="<%= AntwebProps.getDomainApp() %><%= org.calacademy.antweb.util.Asset.url(application, "/common/smallMap.css") %>">
    <div id="fourth_image" role="group" aria-label="Fourth image"><span>Fourth image:</span>
      <span class="fourth_switch"><a id="fourth_label" href="<%= Html.escAttr(fourthLabelTarget) %>" rel="nofollow"<%= fourthMapShown || fourthSpecimenShown || fourthNone ? "" : fourthOn %> title="The specimen's label (shown with Shot: All)">Label</a><a id="fourth_specimen" href="<%= Html.escAttr(fourthSpecimenTarget) %>" rel="nofollow"<%= fourthSpecimenShown ? fourthOn : "" %> title="A small map of where the specimen in the photographs was collected, which may be elsewhere (shown with Shot: All)"><%= ImageRowMaps.SPECIMEN_LABEL %></a><% if (ImageRowMaps.mapLabel(fourthRows) != null) { %><a id="fourth_map" href="<%= Html.escAttr(fourthMapTarget) %>" rel="nofollow"<%= fourthMapShown ? fourthOn : "" %> title="A small map of where each <%= Rank.GENUS.equals(fourthRows) ? "genus" : "species" %> was collected <%= fourthWhere %> (shown with Shot: All)"><%= ImageRowMaps.mapLabel(fourthRows) %></a><% } %></span>
    </div>
