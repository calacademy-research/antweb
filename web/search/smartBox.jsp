<%-- One smart search box (static include): in the header (common/searchBar.jsp) and, larger, on the home page
     (index-body.jsp, with smartBoxClass "smart_box_home"). Typing asks /suggest.do (search.SuggestAction) and shows names,
     places, specimen codes and "name in place" searches in groups; Enter or a choice opens it. Without script, or when
     nothing is suggested, the form goes to description.do?taxonName= as the old Taxa box did. "All filters" (home page
     box only: the header has "Advanced search" beside it) opens the All filters page (filters.do); "Browse taxa" keeps the
     old Taxa label's link (browse.do of all ants). On the home page the header box is left out (common/searchBar.jsp,
     request attribute awPageSearchBox from index.jsp and search/filters.jsp): one search box per page (Brian Fisher 2026-12-19, "lots of boxes"). Script: search/smartBox.js. Design: claude/search-and-tools-design-brief.md (option A, 2026-12-19).
     Tests: tests/e2e/test_smart_box.py, test/org/calacademy/antweb/search/SmartSuggestTest.java. --%><%
    String smartBoxClassValue = (String) pageContext.getAttribute("smartBoxClass");
    if (smartBoxClassValue == null) smartBoxClassValue = "smart_box_header";
    String smartBoxApp = org.calacademy.antweb.util.AntwebProps.getDomainApp();
%>
            <div class="smart_box <%= smartBoxClassValue %>">
                <form method="GET" action="<%= smartBoxApp %>/description.do" role="search" data-app="<%= smartBoxApp %>">
                    <input type="text" class="input_200 smart_box_input" name="taxonName" autocomplete="off" enterkeyhint="go"
                           role="combobox" aria-autocomplete="list" aria-expanded="false"
                           aria-label="Search names, places or specimen codes"
                           placeholder="Search a name, place or specimen code"/>
                    <div class="smart_box_list" role="listbox" hidden></div>
                    <% if ("smart_box_home".equals(smartBoxClassValue)) { %><a class="smart_box_filters" href="<%= smartBoxApp %>/filters.do">All filters</a><% } %>
                    <% if (!"smart_box_filters_page".equals(smartBoxClassValue)) { %><a class="smart_box_filters smart_box_browse" href="<%= smartBoxApp %>/browse.do?name=formicidae&amp;rank=family&amp;project=allantwebants" title="Browse all ant taxa">Browse taxa</a><% } %>
                </form>
            </div>
