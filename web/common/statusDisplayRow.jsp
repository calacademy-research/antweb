<%-- The status icon of a search result row: thisStatus from the including page's row (ResultItem), then
     common/statusDisplayCore.jsp. Statically included by search/advancedSearchResultsByTaxon-body.jsp. --%><% 

if (true) {  // This allows multiple includes of statusDisplay on a single page without duplicated thisStatus declarations.

  // See titleStatusDisplay.jsp  duplicated code
  // See also: web/common/statusDisplayPage.jsp
  
  //if (AntwebProps.isDevMode()) AntwebUtil.log("statusDisplay.jsp status:" + thisChild.getStatus());

  // by genus or subfamily the genus's or subfamily's own status, not that of the row's specimen (24 Dec 2026:
  // AdvancedSearchResults.rowStatusShown; Camponotus carried the red icon of one unrecognized species name)
  String thisStatus = advancedSearchResults.rowStatusShown((ResultItem) row, resultRank);
  // the key under the table names the red icon when a row carries it (24 Dec 2026: the key had no entry for it)
  if (Status.UNRECOGNIZED.equals(thisStatus)) request.setAttribute("ttKeyUnrecognized", Boolean.TRUE);
  String statusNote = "";   // the title is the status alone: it named this file (wording review, 22 Dec 2026)
%>
  
  <%@include file="/common/statusDisplayCore.jsp" %>

<% 
} %>
