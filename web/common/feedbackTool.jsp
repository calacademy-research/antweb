<%-- The Feedback button of the page controls (top right, beside Cite this page), on the data pages of
     PageTools.button (Brian Fisher, 2026-12-29). Static include of common/siteNav.jsp, twice; uses its uri. Opens the form
     that the page holds (common/feedbackButton.jsp, which listens for .fb-open). Tests: PageToolsTest,
     tests/unit/test_page_tools.py. --%><% if (org.calacademy.antweb.util.PageTools.button(uri)) { %><button type="button" class="page_tool fb-open">Feedback</button><% } %>
