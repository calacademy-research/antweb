<%-- The line of a page that was cut for a visitor without a login (util.VisitorLimits, 2026-12-22; Brian Fisher,
     21 Dec 2026: a login only where a tool is costly, and logging in lifts the limit): "This taxon has 1,234 species;
     the overview shows the first 200. Log in to see all of them." The link opens the log-in page and comes back
     here. Included by search/fieldGuide-body.jsp, comparison-body.jsp, oneView-body.jsp and mapComparison-body.jsp;
     shows nothing when the request has no such line. Tests: tests/unit/test_login_only_where_costly.py,
     tests/e2e/test_login_needed.py. --%>
<%  {
      Object vlNote = request.getAttribute(org.calacademy.antweb.util.VisitorLimits.NOTE);
      if (vlNote != null) {
        String vlTarget = org.calacademy.antweb.util.HttpUtil.getTarget(request);
        String vlLogin = org.calacademy.antweb.util.AntwebProps.getDomainApp() + "/login.do?target="
            + org.calacademy.antweb.util.Html.url(vlTarget == null ? "" : vlTarget); %>
<p id="visitor_limit_note" class="search_list_not_found" style="clear:both; margin:8px 0; padding:6px 10px; border-left:4px solid #c8a200; background:#fff8dc;"><%= org.calacademy.antweb.util.Html.esc(vlNote.toString()) %> <a id="visitor_limit_login" rel="nofollow" href="<%= org.calacademy.antweb.util.Html.escAttr(vlLogin) %>"><%= org.calacademy.antweb.util.VisitorLimits.LOGIN_LINK %></a> <%= org.calacademy.antweb.util.VisitorLimits.LOGIN_LIFTS %></p>
<%    }
    } %>
