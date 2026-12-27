<%-- "< Back to the search results" above the title of a specimen's Overview and Images pages (specimen-body.jsp,
     specimenImages-body.jsp), shown by common/backToSearch.js only to a visitor who came from a result of the search
     (2026-12-22). Needs the page's variable specimen. Tests: tests/unit/test_back_to_search.py,
     tests/e2e/test_browser_next_batch.py. --%>
<%-- 14 px, 8 px above and below (review of #515, 23 Dec 2026: at 13 px with 6 px under it it was very small and did
     not read as a link at the top of the page). No colour of its own: the page's rule for links (common/base.css)
     gives it the colour of the page's other links (it had the blue of the old style sheet). --%>
<p id="back_to_search" style="display:none; margin:8px 0; font-size:14px; line-height:1.4;"><a id="back_to_search_link" style="font-size:14px;"></a></p>
<script src="<%= AntwebProps.getDomainApp() %><%= org.calacademy.antweb.util.Asset.url(application, "/common/backToSearch.js") %>"></script>
<script>AntwebBackToSearch.init('back_to_search', '<%= org.calacademy.antweb.util.Html.js(specimen.getName()) %>');</script>
