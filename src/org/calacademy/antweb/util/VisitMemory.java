package org.calacademy.antweb.util;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

import org.calacademy.antweb.Taxon;

/**
 * What a page leaves in the visit (the session) when it has been sent. A map holds up to 5,000 specimens
 * (Map.MAXMAPPOINTS), and a taxon page leaves its taxon, with that map, in the session for the 30 minutes a session
 * lives. Robots open a new session for every page: on 25 December 2026 4,330 maps with 2.1 million specimens filled
 * production's memory within 45 minutes, and AntWeb gave no answer twice that night. A page draws the map of its own
 * request, so nothing is lost: release() drops the map from the taxon of this request (and from its children, map comparison) and the session's own "map".
 * The taxon stays (site menu, "back" links). bigMap.do without parameters, which drew the last map of the visit, now
 * says that it needs a parameter, as it does for a first visit. Called at the end of every request
 * (SessionRequestFilter). Test: VisitMemoryTest.
 */
public final class VisitMemory {

    /**
     * How long a visit of one page is kept, in seconds (2026-12-25; was 30 minutes for every visit). A robot's visit is
     * always one page, and thousands of them an hour each held their taxon for half an hour. The second page of the
     * same visit brings back the 30 minutes. Search results and collections (activeSession: Compare and Map of a list
     * need them) and logged-in visits always have the full time.
     */
    public static final int ONE_PAGE_SECONDS = 5 * 60;

    private VisitMemory() {}

    /** Sets how long the visit is kept: short after its first page, the site's usual time from the second on. */
    static void setLife(HttpSession session, int usualSeconds) {
        boolean needed = session.getAttribute("activeSession") != null || session.getAttribute("accessLogin") != null;
        if (session.isNew() && !needed) {
            if (usualSeconds > ONE_PAGE_SECONDS) session.setMaxInactiveInterval(ONE_PAGE_SECONDS);
        } else if (session.getMaxInactiveInterval() == ONE_PAGE_SECONDS) {
            session.setMaxInactiveInterval(usualSeconds);
        }
    }

    /** Never throws: the page has been sent. */
    public static void release(HttpServletRequest request) {
        try {
            for (String name : new String[] {"taxon", "showTaxon", "mapTaxon"}) {
                Object value = request.getAttribute(name);
                if (value instanceof Taxon) {
                    Taxon taxon = (Taxon) value;
                    taxon.setMap(null);
                    if (taxon.getChildren() != null) for (Taxon child : taxon.getChildren()) child.setMap(null);   // map comparison
                }
            }
            HttpSession session = request.getSession(false);
            if (session != null && session.getAttribute("map") != null) session.removeAttribute("map");
            if (session != null) setLife(session, session.getServletContext().getSessionTimeout() * 60);
        } catch (RuntimeException e) {   // a session that ended meanwhile
        }
    }
}
