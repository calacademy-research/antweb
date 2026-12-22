package org.calacademy.antweb.search;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

/**
 * What a search made for the page of its own request (2026-12-21: three searches loaded at once in one visit showed
 * one of them without its Country filter). The rows, the list by taxon, the rank and the count line of a search go
 * with the request that made them (keep); a result page reads them there (get). They are also left in the session,
 * as before, only for the old follow-up pages that are sent no search of their own (advancedSearchResults.do,
 * mapResults.do, compareResults.do, fieldGuideResults.do, the Download Data box): get falls back to the session
 * when the request made none. The criteria themselves are the form bean of the request (struts-config.xml:
 * scope="request" on every mapping with advancedSearchForm). Test: tests/unit/test_review_round_two.py.
 */
public final class SearchState {

    private SearchState() {}

    /** Keeps a value of this request's search for its page, and in the session for the follow-up pages. */
    public static void keep(HttpServletRequest request, String name, Object value) {
        request.setAttribute(name, value);
        request.getSession().setAttribute(name, value);
    }

    /** The value this request's search made; the session's when this request made no search. */
    public static Object get(HttpServletRequest request, String name) {
        Object own = request.getAttribute(name);
        if (own != null) return own;
        HttpSession session = request.getSession(false);
        return session == null ? null : session.getAttribute(name);
    }
}
