package org.calacademy.antweb.util;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

import org.calacademy.antweb.Taxon;

/**
 * What a page leaves in the visit (the session) when it has been sent. A map holds up to 5,000 specimens
 * (Map.MAXMAPPOINTS), and a taxon page leaves its taxon, with that map, in the session for the 30 minutes a session
 * lives. Robots open a new session for every page: on 25 December 2026 4,330 maps with 2.1 million specimens filled
 * production's memory within 45 minutes, and AntWeb gave no answer twice that night. A page draws the map of its own
 * request, so nothing is lost: release() drops the map from the taxon of this request and the session's own "map".
 * The taxon stays (site menu, "back" links). bigMap.do without parameters, which drew the last map of the visit, now
 * says that it needs a parameter, as it does for a first visit. Called at the end of every request
 * (SessionRequestFilter). Test: VisitMemoryTest.
 */
public final class VisitMemory {

    private VisitMemory() {}

    /** Never throws: the page has been sent. */
    public static void release(HttpServletRequest request) {
        try {
            for (String name : new String[] {"taxon", "showTaxon", "mapTaxon"}) {
                Object value = request.getAttribute(name);
                if (value instanceof Taxon) ((Taxon) value).setMap(null);
            }
            HttpSession session = request.getSession(false);
            if (session != null && session.getAttribute("map") != null) session.removeAttribute("map");
        } catch (RuntimeException e) {   // a session that ended meanwhile
        }
    }
}
