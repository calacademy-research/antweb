package org.calacademy.antweb.util;

import jakarta.servlet.http.HttpServletRequest;

import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionMapping;

/**
 * Actions that change data must not run on a GET: SessionRequestFilter checks the CSRF token
 * only on POST, and a browser sends the session cookie on a top-level cross-site GET.
 *
 * Admin pages still have many plain links to such actions. Instead of running, a GET now gets a
 * short page with a button that sends the same request again by POST, with the form token.
 * Server-to-server calls (the Scheduler's secureCode) are checked by the caller before this.
 */
public final class PostOnly {

    private PostOnly() {}

    /**
     * Null for a POST (go ahead). For any other method, a forward to the "message" page with a
     * button that repeats this request as a POST. what is plain text describing the action.
     */
    public static ActionForward confirm(HttpServletRequest request, ActionMapping mapping, String what) {
        if (HttpUtil.isPost(request)) return null;
        request.setAttribute("message", confirmHtml(request, what));
        return mapping.findForward("message");
    }

    /** The url of this request (path and query string, any _csrf parameter removed). */
    static String selfUrl(HttpServletRequest request) {
        String uri = request.getRequestURI();
        if (uri == null) uri = "";
        String query = request.getQueryString();
        String url = (query == null || query.isEmpty()) ? uri : uri + "?" + query;
        return Csrf.stripParam(url);
    }

    static String confirmHtml(HttpServletRequest request, String what) {
        // Cancel leads back to the page the link stands on; without one, to the Curate page
        String back = Check.relativeTarget(Check.sameSitePath(request.getHeader("Referer"), request.getServerName()));
        return page(Csrf.field(request), selfUrl(request), what, back != null ? back : AntwebProps.getDomainApp() + "/curate.do");
    }

    // The page's own style: base.css takes the ground, border and room from every button, and the public layout does
    // not load tools.css, so "Run it" looked like plain text (Brian Fisher, 27 Dec 2026). The colors are tools.css's.
    private static final String BUTTON = "display:inline-block;font-size:14px;font-weight:600;line-height:1.2;padding:9px 20px;border:1px solid #1f63c6;border-radius:6px;cursor:pointer;text-decoration:none;";

    /** The question: what will run, the button that posts it, and the way back. hidden: the form token's field. */
    public static String page(String hidden, String url, String what, String cancel) {
        return "<div style=\"margin:1em 0\"><p>" + Html.esc(what) + "</p>"
            + "<p style=\"font-weight:normal\">This changes data, so it runs only from a button on AntWeb.</p>"
            + "<form method=\"post\" action=\"" + Html.escAttr(url) + "\">" + hidden
            + "<button type=\"submit\" style=\"" + BUTTON + "background:#1f63c6;color:#fff\">Run it</button> &nbsp; "
            + "<a href=\"" + Html.escAttr(cancel) + "\" style=\"" + BUTTON + "background:#fff;color:#1f63c6\">Cancel</a>"
            + "</form></div>";
    }
}
