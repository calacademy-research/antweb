<%-- The switch "Names: Valid 1 | Curated 17 | All specimen names 32" of a result view (Brian Fisher, 27 Dec 2026, D-715:
     "yes; great solution"): the choices of every list of names (common/statusesDisplay.jsp), with the number of species
     each shows. It opens with the choice of the page the search was opened from (pageToolLinks.jsp, namesView=) and
     with all specimen names otherwise. The request attribute namesSwitch (CompareImages: getNamesChoice,
     getNamesCounts; SearchAction) is set where the choices differ; each choice is this address with namesView=
     replaced, from the first page. Static include: compareImages-body.jsp, at the right of the count line, whose
     number it changes (every result view has that line), or under the line that says there is nothing to show. The look: .fourth_switch (common/smallMap.css).
     The label says what the numbers count (Brian Fisher, 29 Dec 2026, D-738): "Names (taxa with images)" on View
     images and Compare images, whose numbers are the taxa with an image (the word of D-TAX-1); "Names" on a field
     guide, set by fieldGuide-body.jsp (namesSwitchOfFieldGuide), and on the Species list, Map and Specimens of a search,
     whose numbers are its species with or without images (namesSwitchPlain, SearchAction.namesSwitch, D-770).
     Tests: ImagedSpeciesAgreeDbTest, tests/unit/test_names_switch.py, tests/e2e/test_names_switch.py. --%><%
  if (request.getAttribute("namesSwitch") instanceof org.calacademy.antweb.search.CompareImages) {
    org.calacademy.antweb.search.CompareImages nsCompare = (org.calacademy.antweb.search.CompareImages) request.getAttribute("namesSwitch");
    String nsQuery = org.calacademy.antweb.util.HttpUtil.getQueryStringNoQuestionMark(request);
    nsQuery = (nsQuery == null ? "" : nsQuery.replaceAll("(^|&)(namesView|page|fgNames)=[^&]*", "")).replaceFirst("^&", "");
%><div class="names_switch" id="ci_names" role="group" aria-label="Names shown"><span class="ci_label"><%= Boolean.TRUE.equals(request.getAttribute("namesSwitchOfFieldGuide")) || Boolean.TRUE.equals(request.getAttribute("namesSwitchPlain")) ? "Names" : "Names (taxa with images)" %></span> <span class="fourth_switch"><%
    for (java.util.Map.Entry<String, Integer> nsOne : nsCompare.getNamesCounts().entrySet()) {
      boolean nsOn = nsOne.getKey().equals(nsCompare.getNamesChoice());
      String nsHref = org.calacademy.antweb.util.AntwebProps.getDomainApp() + "/advancedSearch.do?" + nsQuery + org.calacademy.antweb.search.CompareImages.namesParam(nsOne.getKey());
%><a data-names="<%= org.calacademy.antweb.util.Html.escAttr(nsOne.getKey()) %>" rel="nofollow" href="<%= org.calacademy.antweb.util.Html.escAttr(nsHref) %>"<%= nsOn ? " aria-current=\"true\"" : "" %> title="<%= org.calacademy.antweb.util.Html.escAttr(org.calacademy.antweb.ListView.choiceTitle(nsOne.getKey(), "species")) %>"><%= org.calacademy.antweb.StatusSet.choiceLabel(nsOne.getKey(), "species", null) %> <b class="ci_n"><%= org.calacademy.antweb.Formatter.commaFormat(nsOne.getValue()) %></b></a><%
    } %></span></div><%
  } %>
