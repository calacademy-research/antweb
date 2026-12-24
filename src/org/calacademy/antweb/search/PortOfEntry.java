package org.calacademy.antweb.search;

import jakarta.servlet.http.HttpServletRequest;

import org.calacademy.antweb.Project;
import org.calacademy.antweb.util.Html;

/**
 * "Port of Entry" in the Country list of the search forms (Brian Fisher, 23 Dec 2026: it stays in the list; "If it
 * finds nothing, tell me where interceptions are recorded and make the choice search there."). No specimen has the
 * country "Port of Entry": interceptions are recorded only as the species list of the project Port of Entry
 * (Project.PORT_OF_ENTRY, a species list only: docs/definitions.md D-PL-6). A search with that country that finds no
 * specimens says so in one sentence with a link to the project's page (html, written by search/searchNoResults.jsp).
 * Tests: tests/unit/test_port_of_entry_search.py, tests/e2e/test_browser.py.
 */
public final class PortOfEntry {

    private PortOfEntry() { }

    /** The choice of the Country list (SearchIncludeFactory.getCountryGenInc). */
    public static final String COUNTRY = "Port of Entry";

    public static final String WORDS = "AntWeb has no specimen records with the country Port of Entry."
        + " Species intercepted at ports of entry are listed here:";

    public static final String LINK_WORDS = "Port of Entry species list";

    /** The search's Country is Port of Entry. */
    public static boolean chosen(String country) {
        return country != null && COUNTRY.equalsIgnoreCase(country.trim().replaceAll("\\s+", " "));
    }

    /** The page of the project Port of Entry. */
    public static String href(String domainApp) {
        return domainApp + "/project.do?name=" + Project.PORT_OF_ENTRY;
    }

    /**
     * For the page of a search that found nothing: the sentence with its link, as HTML, or "" when the search's
     * Country is not Port of Entry. The search's parameters are those SearchAction left for the page (request
     * attribute otherFamiliesSearch).
     */
    public static String html(HttpServletRequest request, String domainApp) {
        Object o = request.getAttribute("otherFamiliesSearch");
        if (!(o instanceof SearchParameters) || !chosen(((SearchParameters) o).getCountry())) return "";
        return "<p id=\"port_of_entry_note\" style=\"margin:8px 0; font-size:15px;\">" + Html.esc(WORDS)
            + " <a id=\"port_of_entry_link\" href=\"" + Html.escAttr(href(domainApp)) + "\">" + Html.esc(LINK_WORDS) + "</a>.</p>";
    }
}
