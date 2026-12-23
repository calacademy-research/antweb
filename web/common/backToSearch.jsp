<%-- "< Back to the search results" above the title of a specimen's Overview and Images pages (specimen-body.jsp,
     specimenImages-body.jsp), shown by common/backToSearch.js only to a visitor who came from a result of the search
     (2026-12-22). Needs the page's variable specimen. Tests: tests/unit/test_back_to_search.py,
     tests/e2e/test_browser_next_batch.py. --%>
<p id="back_to_search" style="display:none; margin:0 0 6px 0; font-size:13px;"><a id="back_to_search_link"></a></p>
<script src="<%= AntwebProps.getDomainApp() %><%= org.calacademy.antweb.util.Asset.url(application, "/common/backToSearch.js") %>"></script>
<script>AntwebBackToSearch.init('back_to_search', '<%= org.calacademy.antweb.util.Html.js(specimen.getName()) %>');</script>
