<%-- The Download Specimen Data overlay of taxon pages, statically included by showBrowse-body.jsp,
     taxonPage-body.jsp and taxonChildImages.jsp (uses taxon): the overlay whose iframe tab_data starts blank and gets
     the Download link's address (antweb.jquery.js). For logged-in users only (Brian Fisher, 23 Dec 2026: downloads
     of specimen records need a login; util.DownloadLogin): a visitor's page has no box, its Download leads to the
     log-in page (pageToolLinks.jsp). When the taxon has more specimens here than the file holds, a line says so
     (VisitorLimits.downloadNote; the number the page already has, no query). Docs: docs/guides/downloads.md.
     Tests: tests/unit/test_downloads_need_login.py. --%><!-- data_download_overlay.jsp -->
<%
  Login ddoLogin = LoginMgr.getAccessLogin(request);
  int ddoCap = org.calacademy.antweb.util.DownloadLogin.cap(ddoLogin);
  if (!org.calacademy.antweb.util.DownloadLimits.needsLogin(ddoCap)) {
  String ddoNote = org.calacademy.antweb.util.VisitorLimits.downloadNote(org.calacademy.antweb.util.VisitorLimits.TAXON,
      taxon == null || taxon.getTaxonSet() == null ? 0 : taxon.getTaxonSet().getSpecimenCount(), ddoCap);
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
<% } %>
