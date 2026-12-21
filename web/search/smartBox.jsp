<%-- One smart search box (static include): in the header (common/searchBar.jsp) and, larger, on the home page
     (index-body.jsp, with smartBoxClass "smart_box_home"). Typing asks /suggest.do (search.SuggestAction) and shows names,
     places, specimen codes and "name in place" searches in groups; a choice opens it. Enter opens a suggestion only
     when it is highlighted or is exactly what was typed (2026-12-21); otherwise, and without script, the form goes to
     description.do?taxonName=, which opens a taxon, place or specimen of exactly that name or code, or lists what
     matches (search.SmartSearch, search/smartResults.jsp), or shows the not-found page (util.NotFound). No "All filters" link here:
     the header's "Advanced search" opens the All filters page on every page (reviewer 2026-12-19: two links for one page).
     "Browse taxa" keeps the old Taxa label's link (browse.do of all ants). On the home page the header box is left out (common/searchBar.jsp,
     request attribute awPageSearchBox from index.jsp and search/filters.jsp): one search box per page (Brian Fisher 2026-12-19, "lots of boxes"). Script: search/smartBox.js. Design: claude/search-and-tools-design-brief.md (option A, 2026-12-19).
     Tests: tests/e2e/test_smart_box.py, test/org/calacademy/antweb/search/SmartSuggestTest.java. --%><%
    String smartBoxClassValue = (String) pageContext.getAttribute("smartBoxClass");
    if (smartBoxClassValue == null) smartBoxClassValue = "smart_box_header";
    String smartBoxApp = org.calacademy.antweb.util.AntwebProps.getDomainApp();
    // What the visitor typed, kept in the box on the page that answers it (the not-found page, util.NotFound).
    Object smartBoxTyped = request.getAttribute("awSearchText");
%>
            <div class="smart_box <%= smartBoxClassValue %>">
                <form method="GET" action="<%= smartBoxApp %>/description.do" role="search" data-app="<%= smartBoxApp %>">
                    <input type="text" class="input_200 smart_box_input" name="taxonName" autocomplete="off" enterkeyhint="go"
                           role="combobox" aria-autocomplete="list" aria-expanded="false"
                           aria-label="Search names, places or specimen codes"
                           placeholder="Search a name, place or specimen code"
                           value="<%= org.calacademy.antweb.util.Html.escAttr(smartBoxTyped == null ? "" : smartBoxTyped.toString()) %>"/>
                    <div class="smart_box_list" role="listbox" hidden></div>
                    <% if (!"smart_box_filters_page".equals(smartBoxClassValue)) { %><a class="smart_box_filters smart_box_browse" href="<%= smartBoxApp %>/browse.do?name=formicidae&amp;rank=family&amp;project=allantwebants" title="Browse all ant taxa">Browse taxa</a><% } %>
                </form>
            </div>
