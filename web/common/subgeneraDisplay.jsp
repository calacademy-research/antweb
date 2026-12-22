<%-- The Subgenera selector of a genus's lists, statically included by showBrowse-body.jsp and taxonChildImages.jsp
     (uses taxon and childrenList): sort by subgenera or species (orderBy), and select all, Unassigned
     (subgenus=none) or one of the genus's subgenera found on the page (TaxonMgr.getSubgenera). Shown only when the
     genus has subgenera. Docs: docs/flows/taxon-pages.md. --%><%@ page import="org.calacademy.antweb.util.*" %>

<% 
    String subgeneraTarget = HttpUtil.getTargetMinusParam(request, "subgenus"); 
    subgeneraTarget = HttpUtil.getTargetMinusParam(subgeneraTarget, "orderBy");
    subgeneraTarget = HttpUtil.getTargetMinusParam(subgeneraTarget, "imgPage");   // another choice: first page of the Images tab    
 
    String displaySubgenera = request.getParameter("subgenus");
    // Showing the species with no subgenus (subgenus=none). The label below replaces the value, so the checks
    // further down use this (until 2026-10-27 they compared the label with "none" and the Unassigned option vanished).
    boolean isUnassignedSubgenus = "none".equals(request.getParameter("subgenus"));
    if (displaySubgenera != null) {
      if (isUnassignedSubgenus) {
        displaySubgenera = "Unassigned";
      } else if (!"all".equals(displaySubgenera)) {
        displaySubgenera = "(" + displaySubgenera + ")";
      }
    } else {
      String sDOrderBy = request.getParameter("orderBy");
      // what the list shows, in whole words (2026-12-21: the label read "Subgenera: By")
      if ("subgenera".equals(sDOrderBy)) displaySubgenera = "All, sorted by subgenus";
      if (displaySubgenera == null) displaySubgenera = "All";
    }
    //displaySubgenera = "all";
    //A.log("displaySubgenera:" + displaySubgenera);

    List<String> fullSetSubgenera = TaxonMgr.getSubgenera(taxon.getGenus());

    // Only on a genus's own list and Images tab (2026-12-21: it also stood on a species' Images tab, where it means nothing).
    if (Rank.GENUS.equals(taxon.getRank()) && fullSetSubgenera != null && fullSetSubgenera.size() > 0) {
    
      List<String> subgenera = new ArrayList<String>();
    
      if (!isUnassignedSubgenus) {
        // Remove if not in the childrenList.
        for (String subgenus : fullSetSubgenera) {
          boolean existsOnPage = false;
          for (Taxon child : childrenList) {
            if (subgenus.equals(child.getSubgenus())) {
              subgenera.add(subgenus);
              break;
            }
          }
        }
      }
      //A.log("subgeneraDisplay.jsp displaySubgenera:" + displaySubgenera + " size:" + subgenera.size() + " full:" + fullSetSubgenera.size());

      %>

        <div id="subgenera_toggle">
            <div class="left">Subgenera:</div>

            <div id="change_subgenera" class="has_options">
                <span id="which_subgenera"><span style="text-transform:capitalize;"><%= Html.esc(displaySubgenera) %></span></span>
                <div id="subgenera_choices" class="options">
                    <ul>              
                        <li><span style="text-transform:capitalize;">Sort</span></li>
                        <li><a href="<%= Html.escAttr(subgeneraTarget + "&orderBy=subgenera") %>"><span style="text-transform:capitalize;">&nbsp;&nbsp;By Subgenera</span></a></li>
                        <li><a href="<%= Html.escAttr(subgeneraTarget + "&orderBy=species") %>"><span style="text-transform:capitalize;">&nbsp;&nbsp;By Species</span></a></li>
                        <li><span style="text-transform:capitalize;">Select</span></li>
                        <li><a href="<%= Html.escAttr(subgeneraTarget + "&subgenus=all") %>"><span style="text-transform:capitalize;">&nbsp;&nbsp;All</span></a></li>
<%
      if (subgenera != null && (subgenera.size() > 0 || isUnassignedSubgenus)) {
          //A.log("subgeneraDisplay.jsp subgenera:" + subgenera + " genus:" + taxon.getGenus());
%>
                        <li><a href="<%= Html.escAttr(subgeneraTarget + "&subgenus=none") %>"><span style="text-transform:capitalize;">&nbsp;&nbsp;Unassigned</span></a></li>
                     <% for (String subgenus : subgenera) { %>
                            <li><a href="<%= Html.escAttr(subgeneraTarget + "&subgenus=" + Html.url(subgenus)) %>"><span style="text-transform:capitalize;">&nbsp;&nbsp;(<%= Html.esc(subgenus) %>)</span></a></li>
                     <% } %>
 <% } %>

                    </ul>
                </div>
                <div class="clear"></div>
            </div>
        </div>


 <% } %>