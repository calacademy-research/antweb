<%-- The header search bar, statically included by common/academyHeader.jsp (black header): jQuery UI and the autocomplete script and
     style (still used by other forms), and the smart search box (search/smartBox.jsp, 2026-12-19), which replaced the Taxa and
     Places boxes (search/taxonNameSearchBox.jsp, search/placeNameSearchBox.jsp; kept for the old behaviour's tests). Uses domainApp of the including page. Docs: docs/flows/search.md. --%>

        <link rel="stylesheet" type="text/css" href="https://cdnjs.cloudflare.com/ajax/libs/jqueryui/1.13.3/themes/base/jquery-ui.min.css" integrity="sha512-8PjjnSP8Bw/WNPxF6wkklW6qlQJdWJc/3w/ZQPvZ/1bjVDkrrSqLe9mfPYrMxtnzsXFPc434+u4FHLnLjXTSsg==" crossorigin="anonymous" referrerpolicy="no-referrer" />
        <link rel="stylesheet" type="text/css" href="<%= AntwebProps.getDomainApp() %><%= org.calacademy.antweb.util.Asset.url(application, "/search/autocomplete.css") %>"/>
        <% // jQuery 3.7.1 and jQuery Migrate are loaded once by the layout %>
        <script src="<%= AntwebProps.getDomainApp() %><%= org.calacademy.antweb.util.Asset.url(application, "/search/autocomplete.js") %>"></script>
        <link rel="stylesheet" type="text/css" href="<%= AntwebProps.getDomainApp() %><%= org.calacademy.antweb.util.Asset.url(application, "/search/smartBox.css") %>"/>
        <script defer src="<%= AntwebProps.getDomainApp() %><%= org.calacademy.antweb.util.Asset.url(application, "/search/searchForm.js") %>"></script><%-- pasted code lists in the box; the All filters page's helpers (2026-12-21) --%>
        <script defer src="<%= AntwebProps.getDomainApp() %><%= org.calacademy.antweb.util.Asset.url(application, "/search/smartBox.js") %>"></script>

        <div class="searchBoxes2">
            <% if (request.getAttribute("awPageSearchBox") == null) { %>
            <%@ include file="/search/smartBox.jsp" %>
            <% } %>

        </div>

