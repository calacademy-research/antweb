package org.calacademy.antweb.util;

import jakarta.servlet.http.HttpServletRequest;

import org.apache.struts.action.ActionForward;

import org.calacademy.antweb.Login;

/**
 * Every download of specimen records needs a login (Brian Fisher, 23 Dec 2026: "Downloads need a login again. My
 * 'only if it is costly' of 21 Dec was about server load, not about giving away data. Every download of specimen
 * records, from search results and from taxon pages, requires a login: 5,000 limit for logged-in users, none for
 * administrators. A visitor who clicks Download gets the login page with one sentence saying why, then returns to the
 * same page. Field guides, maps and Compare images stay open to visitors.").
 *
 * One place for: who has an account (hasAccount: a login with an id; the login without one that "Browse" on the
 * log-in page gives is a visitor), the cap of a login (cap: DownloadLimits.capFor), the sentence of the log-in page
 * (SENTENCE, shown by login-body.jsp for why=download and for nothing else of the address), what the Download
 * controls tell a visitor (SEARCH_TITLE, TAXON_TITLE) and the redirect of a visitor's request for a download address
 * (forSearch, forTaxon, forSearchList): /login.do?why=download&target=<the page to return to>. That page is the
 * result view or taxon page the visitor was on (the Referer of the same site), else the list of the same search or
 * the page of the taxon; never a download address, never another site (Check.relativeTarget; LoginAction checks
 * the target again). Nothing is read from or kept in the session.
 *
 * Used by search.SearchAction (advancedSearch.do?output=download), util.SpecimenListAction (getSpecimenList.do),
 * search.SearchListAction (getSearchList.do), search/compareImagesLink.jsp, common/pageToolLinks.jsp,
 * common/data_download_overlay.jsp. Docs: docs/guides/downloads.md. Tests: test/.../util/DownloadLoginTest.java,
 * tests/unit/test_downloads_need_login.py, tests/e2e/test_downloads_need_login.py, test_browser_clicks.py.
 */
public final class DownloadLogin {

    private DownloadLogin() {}

    /** The one sentence of the log-in page a visitor gets in place of a download. */
    public static final String SENTENCE = "Please log in to download specimen records. It is free; the login keeps AntWeb's servers from being overloaded by automated downloads.";

    /** What a Download control tells a visitor (its title), after what the file is. */
    public static final String NEEDS_LOGIN = "You need to log in first; it is free.";
    public static final String SEARCH_TITLE = "The specimen records of this search as a tab-delimited file. " + NEEDS_LOGIN;
    public static final String TAXON_TITLE = "A tab-delimited file of the specimens of this taxon. " + NEEDS_LOGIN;

    /** The parameter of the log-in page that says why it is shown, and its one value. */
    public static final String WHY_PARAM = "why";
    public static final String WHY = "download";

    /** A login with an account: not a visitor,, and not a login without an id (the old "Browse" login, removed 23 Dec 2026). */
    public static boolean hasAccount(Login login) {
        if (login == null) return false;
        if (login.getId() <= 0) return false;
        return !"Anonymous".equals(login.getName());
    }

    /** The cap of this login (DownloadLimits.capFor): REFUSED for a visitor, 5,000 for a user, 0 for an administrator. */
    public static int cap(Login login) {
        return DownloadLimits.capFor(hasAccount(login), login != null && Boolean.TRUE.equals(login.isAdmin()));
    }

    /** The sentence for the reason the address gives; null for any other. Nothing of the address itself is shown. */
    public static String sentenceFor(String why) {
        return WHY.equals(why) ? SENTENCE : null;
    }

    /** "/login.do?why=download&target=..." (the target URL-encoded; none: the log-in page leads to the home page). */
    public static String loginPath(String returnTarget) {
        String path = "/login.do?" + WHY_PARAM + "=" + WHY;
        if (returnTarget == null || returnTarget.isEmpty()) return path;
        return path + "&target=" + Html.url(returnTarget);
    }

    /** The address of the log-in page for a link of a page (domainApp: AntwebProps.getDomainApp()). */
    public static String loginHref(String domainApp, String returnTarget) {
        return (domainApp == null ? "" : domainApp) + loginPath(returnTarget);
    }

    /** An address that answers with a file of specimen records (or its link), not a page to return to. */
    public static boolean isDownloadAddress(String path) {
        if (path == null) return false;
        return isDownloadQuery(path.indexOf('?') < 0 ? "" : path.substring(path.indexOf('?') + 1))
            || path.contains("getSpecimenList.do") || path.contains("getSearchList.do");
    }

    private static boolean isDownloadQuery(String query) {
        for (String part : query.split("&")) if (part.equals("output=download")) return true;
        return false;
    }

    /** A page the visitor was on that can be returned to: with a query, not a download, not the log-in page. */
    private static boolean isPage(String path) {
        return path != null && path.contains("?") && !isDownloadAddress(path) && !path.contains("login.do");
    }

    /**
     * Where a visitor who asked for the download of a search lands after logging in: the result view they were on
     * (before: its path and query), else the list of the same search (the request with output=list).
     */
    public static String searchReturn(String before, String requestUri, String query) {
        if (isPage(before)) return before;
        StringBuilder list = new StringBuilder();
        for (String part : (query == null ? "" : query).split("&")) {
            if (part.isEmpty()) continue;
            if (list.length() > 0) list.append('&');
            list.append(part.equals("output=download") ? "output=list" : part);
        }
        return list.length() == 0 ? requestUri : requestUri + "?" + list;
    }

    /**
     * Where a visitor who asked for the download of a taxon lands after logging in: the taxon page they were on,
     * else the page of that taxon in that place (description.do with the parameters of the request: taxonName and
     * the place); null when the request names nothing.
     */
    public static String taxonReturn(String before, String contextPath, String query) {
        if (isPage(before)) return before;
        if (query == null || query.isEmpty()) return null;
        return (contextPath == null ? "" : contextPath) + "/description.do?" + query;
    }

    // --- with the request ---------------------------------------------------------------------------------------

    /** The path and query of the page the request came from, when it is a page of this site; else null. */
    private static String before(HttpServletRequest request) {
        return Check.relativeTarget(Check.sameSitePath(request.getHeader("Referer"), request.getServerName()));
    }

    private static ActionForward redirect(String returnTarget) {
        return new ActionForward(loginPath(Check.relativeTarget(returnTarget)), true);
    }

    /**
     * The download of a search: null for a login with an account, else the redirect to the log-in page.
     * ActionForward f = DownloadLogin.forSearch(request); if (f != null) return f;
     */
    public static ActionForward forSearch(HttpServletRequest request) {
        if (hasAccount(LoginMgr.getAccessLogin(request))) return null;
        return redirect(searchReturn(before(request), request.getRequestURI(), request.getQueryString()));
    }

    /** The download of a taxon page (getSpecimenList.do): null for a login with an account, else the redirect. */
    public static ActionForward forTaxon(HttpServletRequest request) {
        if (hasAccount(LoginMgr.getAccessLogin(request))) return null;
        return redirect(taxonReturn(before(request), request.getContextPath(), request.getQueryString()));
    }

    /**
     * For a visitor who asked for a generated download file by its address (DownloadFileFilter): the path of the
     * log-in page, which returns to the page the link was on (none: the home page). Without the context path.
     */
    public static String fileLoginPath(HttpServletRequest request) {
        String before = before(request);
        return loginPath(isPage(before) ? before : null);
    }

    /** The old download of the last search (getSearchList.do): null for a login with an account, else the redirect. */
    public static ActionForward forSearchList(HttpServletRequest request) {
        if (hasAccount(LoginMgr.getAccessLogin(request))) return null;
        String before = before(request);
        return redirect(isPage(before) ? before : null);
    }
}
