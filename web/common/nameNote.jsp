<%-- The note at the top of a taxon page whose name is not a current name (2026-12-21; until then a small red "Note:
     Not a Valid Taxon Name" on the Overview tab for all three): a synonym or other old name, in AntCat's words from its status ("Ochetellus itoi
     abbotti is a synonym of Ochetellus glaber.", the current valid name linked, then "See this name in AntCat" when
     its AntCat id is known; a user, 2026-12-21; the page stays, no redirect), a morphospecies
     ("Morphospecies: an undescribed species under a working code name.") or a name identified to genus only
     ("Specimens identified to genus only."). Where AntCat names the published treatment that supports the name's status ("Synonym of Iridomyrmex
     anceps (Roger, 1863) in Heterick & Shattuck, 2011: 40 PDF"), that phrase stands in place of the sentence (30 Dec 2026). Nothing for a current name. Statically included by taxonPage-body.jsp,
     showBrowse-body.jsp and imagePage-body.jsp (uses taxon), and by flagInclude.jsp on a specimen page. Words and rules: TaxonPages.nameKind, nameNoteHtml.
     Tests: test/org/calacademy/antweb/TaxonPagesTest.java, tests/unit/test_taxon_pages_review.py,
     tests/e2e/test_browser.py. --%><%
  {
    String nnKind = org.calacademy.antweb.TaxonPages.nameKind(taxon);
    String nnCurrent = taxon.getCurrentValidName();
    String nnLink = null;
    if (nnCurrent != null && !nnCurrent.strip().isEmpty() && !nnCurrent.equals(taxon.getTaxonName())) {
      String nnShown = org.calacademy.antweb.Taxon.displayTaxonName(nnCurrent);
      if (nnShown != null && !nnShown.strip().isEmpty()) {
        nnLink = "<a href=\"" + AntwebProps.getDomainApp() + "/description.do?taxonName="
            + org.calacademy.antweb.util.Html.escAttr(org.calacademy.antweb.util.Html.url(taxon.getCurrentValidTaxonName())) + "\">"
            + org.calacademy.antweb.util.SciName.html(org.calacademy.antweb.TaxonPages.noteRank(taxon), org.calacademy.antweb.util.Html.esc(nnShown)) + "</a>";
        org.calacademy.antweb.Taxon nnCurrentTaxon = org.calacademy.antweb.util.TaxonMgr.getTaxon(taxon.getCurrentValidTaxonName());
        if (nnCurrentTaxon != null) nnLink = org.calacademy.antweb.TaxonPages.withAuthor(nnLink, nnCurrentTaxon.getAuthorDate());
      }
    }
    String nnHtml = org.calacademy.antweb.TaxonPages.nameNoteHtml(nnKind, org.calacademy.antweb.TaxonPages.noteRank(taxon), org.calacademy.antweb.TaxonPages.noteName(taxon), taxon.getStatus(), nnLink,
        org.calacademy.antweb.TaxonPages.antcatUrl(taxon.getAntcatId()),
        taxon instanceof org.calacademy.antweb.Specimen ? null : taxon.getStatusActHtml());
    if (taxon instanceof org.calacademy.antweb.Specimen) nnHtml = org.calacademy.antweb.TaxonPages.specimenNameNoteHtml(nnHtml);
    if (nnHtml != null) { %>
<%= nnHtml %>
<%  }
  }
%>
