<%-- Notes at the top of taxon and specimen pages, statically included by specimen-body.jsp and taxonPage-body.jsp:
     Not an ant, on a specimen page what kind of name it has when that is no valid name (common/nameNote.jsp:
     hybrid, genus only, morphospecies, old name; until 26 Dec 2026 a red "Not a Valid Taxon Name" for all), and Red Flag with the specimen's issue
     (MessageMgr.getMessageDisplay) for a specimen flagged red. Docs: docs/flows/specimen-and-image-pages.md. --%>
<%@ page import="org.calacademy.antweb.upload.MessageMgr" %>

<%
    // Should not be above Classification
    // Was in web/common/taxonomicHierarchy.jsp
   if (!taxon.isAnt()) { %>
<h3><font color=red>Note</font>: Not an ant</h3>
<% } else if (taxon instanceof Specimen && taxon.addNotValidWarning()) {
     // specimen pages only: a taxon page has the same note at its top (2026-12-21) %>
<%@ include file="/common/nameNote.jsp" %>
<% }
   //A.log("specimen-body.jsp flag:" + specimen.getFlag());
   if (specimen != null && "red".equals(specimen.getFlag())) {
    %>
<h3><font color=red>Red Flag<a title='Until resolved, specimen will not be available through advanced search and other AntWeb features'>*</a>: <%= MessageMgr.getMessageDisplay(specimen.getIssue()) %></font></h3>
<p id="red_flag_note" style="margin:0 0 8px">Left out of the lists and of the numbers of names and places until this is resolved.</p>
<% } %>