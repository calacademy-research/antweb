<%-- The Download Specimen Data overlay of taxon pages, statically included by showBrowse-body.jsp,
     taxonPage-body.jsp and taxonChildImages.jsp (uses taxon): the overlay whose iframe tab_data starts blank and gets
     the Download link's address (antweb.jquery.js). Open to visitors without a login since 2026-12-22 (it showed
     Login.MUST_LOGIN_MESSAGE to them); when the taxon has more specimens here than the file holds, a line says so
     (VisitorLimits.downloadNote; the number the page already has, no query). Docs: docs/guides/downloads.md.
     Tests: tests/unit/test_taxon_download_open.py. --%><!-- data_download_overlay.jsp -->
<%
  Login ddoLogin = LoginMgr.getAccessLogin(request);
  String ddoNote = org.calacademy.antweb.util.VisitorLimits.downloadNote(org.calacademy.antweb.util.VisitorLimits.TAXON,
      taxon == null || taxon.getTaxonSet() == null ? 0 : taxon.getTaxonSet().getSpecimenCount(),
      org.calacademy.antweb.util.VisitorLimits.downloadCap(ddoLogin != null, LoginMgr.isAdmin(ddoLogin)));
%>
<div id="download_data_overlay" style="display:none;">
    <div id="download_overlay">
        <div class="left"><h3>Download Specimen Data</h3></div>
        <div class="right" id="close_download_data">X</div>
        <div class="clear"></div>
        <p>To download specimen data, click the link, or right-click it and save the file.</p>
<% if (ddoNote != null) { %>
        <p id="download_cap_note"><%= org.calacademy.antweb.util.Html.esc(ddoNote) %></p>
<% } %>
        <ul><!-- data_download_overlay.jsp 2 -->
                <%-- Starts blank: the Download Data link sets the real src (antweb.jquery.js). It used to load
                     loading_search_results_data.jsp on every page view, hidden, even when nobody opened it. --%>
                <iframe id="tab_data" width="100%" border="0" src="about:blank"></iframe>
        </ul>
    </div>
</div>
