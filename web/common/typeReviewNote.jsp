<%-- "Type status requires review" (Brian Fisher, 2026-12-24): a species or subspecies whose type specimen records
     include a historical or uncertain designation (TypeStatus group C) says so in a line of its own, apart from the
     type mark in the title, with a link to those records. Nothing when there are none. Statically included after
     common/nameNote.jsp by taxonPage-body.jsp, showBrowse-body.jsp and imagePage-body.jsp (uses taxon).
     Words and rules: TaxonPages.typeReviewHtml; the count: Species.setTypes (TypeStatus.reviewSql). --%><%
  {
    String trHtml = org.calacademy.antweb.TaxonPages.typeReviewHtml(AntwebProps.getDomainApp(), taxon.getRank(), taxon.getSubfamily(), taxon.getGenus(),
        taxon.getSpecies(), taxon.getSubspecies(), taxon.getTypeReviewCount());
    if (!trHtml.isEmpty()) { %>
<%= trHtml %>
<%  }
    // "Type records flagged for review" (Brian Fisher, 2026-12-24 07:21): the name's red-flagged type records, in a
    // line of its own; not counted, no type mark. Words and rules: TaxonPages.typeFlaggedHtml; the count: Species.setTypes.
    String tfHtml = org.calacademy.antweb.TaxonPages.typeFlaggedHtml(AntwebProps.getDomainApp(), taxon.getRank(), taxon.getSubfamily(), taxon.getGenus(),
        taxon.getSpecies(), taxon.getSubspecies(), taxon.getTypeFlaggedCount());
    if (!tfHtml.isEmpty()) { %>
<% if (!trHtml.isEmpty()) { %><br><% } %><%= tfHtml %>
<%  }
  }
%>
