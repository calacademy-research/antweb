<%-- The line "Taxa with no image in AntWeb (N):" of an images view: the children with no image, all of them, each
     linked to its page, in a block that opens on a click (2026-12-21; until then 50 names and "..."); nothing for
     specimens. Static include of taxonChildImages.jsp and taxonomicPageImages-body.jsp (variables childrenList and
     ruleImaged: the names imaged by the one rule, or null to list the children the page shows no image for). Wording
     decided by Brian Fisher, 2026-10-27 (finding B45). With a caste chosen in the address the line names it ("Species
     with no male image in AntWeb (N)", 2026-12-21: the children then carry images of that caste only).
     PageScope.noImageHeading; the word follows the including page's view, unImagedChoice (D-TAX-1). --%><!-- unImagedTaxa.jsp -->

<%
    ArrayList<Taxon> unImagedTaxa = new ArrayList<Taxon>();

    for (Taxon thisChild : childrenList) {
      if (!ImagesAnywhere.isImaged(thisChild, ruleImaged)) {
        unImagedTaxa.add(thisChild);
      }
    }

	int unImagedCount = 0;
    String unImagedList = "";
    String etcList = "";
    if (unImagedTaxa.size() > 0) {
      String unImagedRank = unImagedTaxa.get(0).getRank();
      if (!Rank.SPECIMEN.equals(unImagedRank)) {
		String pluralUnImagedRank = Rank.getPluralRank(unImagedRank).toLowerCase();
		//AntwebUtil.log("taxonomicPageImages-body.jsp unImagedTaxa.size:" + unImagedTaxa.size() + " unImagedTaxa:" + unImagedTaxa);
		// The pictures of a name come from its best specimen anywhere in AntWeb (Taxon.setImages), so a name listed here
		// has no image in AntWeb at all (Brian Fisher, 2026-10-27, finding B45, option A: "with no image from this
		// place" said otherwise; a local picture for a list is chosen with the image picker).
		// 2026-12-21: every name, in a block that opens on a click (the line listed 50 names and ended in a dead "...").
		// The heading names the caste chosen in the address (PageScope.noImageHeading; the number with separators).
		// "(indet)" and unrecognized names are no species (D-NUM-5): listed, and said apart (27 Dec 2026)
		int unImagedSpecies = unImagedTaxa.size();
		String unImagedOthers = "";
		if (headSaysOtherNames) {   // the page's header, by the same rule (All specimen names)
		  org.calacademy.antweb.home.PlaceNameGroups.Tally unImagedTally = org.calacademy.antweb.home.PlaceNameGroups.tally(unImagedTaxa);
		  unImagedSpecies = unImagedTally.species;
		  unImagedOthers = unImagedTally.notSpeciesText();
		}
		unImagedList += "<br><details id=\"unimaged_names\" class=\"unimaged_names\"><summary style=\"cursor:pointer;\"><b>"
		    + Html.esc(org.calacademy.antweb.util.PageScope.noImageHeading(org.calacademy.antweb.Formatter.initCap(pluralUnImagedRank), Caste.getDisplayCaste(request), unImagedSpecies, unImagedChoice, headSaysOtherNames)) + ":</b>"
		    + (unImagedOthers.isEmpty() ? "" : " also listed: " + Html.esc(unImagedOthers)) + "</summary> ";
		StringBuilder unImagedNames = new StringBuilder();
		boolean isTaxonomicPage = HttpUtil.getTarget(request).contains("taxonomicPage");
		for (Taxon unImagedTaxon : unImagedTaxa) {      
		  ++unImagedCount;
		  String prettyTaxonName = Taxon.getPrettyTaxonName(unImagedTaxon.getTaxonName());
		  if (unImagedTaxon.isSpeciesOrSubspecies() && !isTaxonomicPage) {
		    prettyTaxonName = unImagedTaxon.getSpeciesSubspecies();
		  }
		  if (unImagedCount > 1) unImagedNames.append(", ");
		  unImagedNames.append("<a href='").append(AntwebProps.getDomainApp()).append("/description.do?taxonName=").append(unImagedTaxon.getTaxonName()).append("'>").append(prettyTaxonName).append("</a>");
		}
		unImagedList += unImagedNames + "</details>";
      }
    }
    out.print(unImagedList);

%>
