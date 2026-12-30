package org.calacademy.antweb.util;

import java.util.Set;

import jakarta.servlet.http.HttpServletRequest;

/**
 * Which public data page gets the Feedback button in its page controls (common/feedbackTool.jsp, by common/siteNav.jsp),
 * the line "See something amiss? Let us know." under its body (common/pageAmiss.jsp, by layouts/layout.jsp) and Cite
 * this page. Brian Fisher, 2026-12-29: all three on every data page, not only on taxon and specimen pages.
 *
 * A page is named by its JSP, the request URI of a page drawn after a forward. A page never gets a second form (its ids
 * are single): common/feedbackButton.jsp leaves the request attribute FORM_DRAWN, and pageAmiss.jsp adds the form only without it.
 * docs/page-inventory.md lists the result for every address. Test: PageToolsTest, tests/unit/test_page_tools.py.
 */
public final class PageTools {

    private PageTools() { }

    /** Set by common/feedbackButton.jsp: the page holds the form. */
    public static final String FORM_DRAWN = "awFeedbackForm";

    /** The pages of a place, museum or project; the form says which one (about()). */
    private static final Set<String> PLACES = Set.of("/country.jsp", "/adm1.jsp", "/bioregion.jsp", "/museum.jsp",
        "/project.jsp", "/region.jsp", "/subregion.jsp", "/taxonomicPage.jsp", "/endemic.jsp", "/introduced.jsp");

    /** The pages of one artist, curator or group: the address says which one by a number. */
    private static final Set<String> PEOPLE = Set.of("/artist.jsp", "/curator.jsp", "/group.jsp");

    /** Data pages that never hold the form: they get the button above, and the form and the line below. */
    private static final Set<String> FORM_BELOW = Set.of("/country.jsp", "/adm1.jsp", "/bioregion.jsp", "/museum.jsp",
        "/project.jsp", "/region.jsp", "/subregion.jsp", "/taxonomicPage.jsp", "/endemic.jsp", "/introduced.jsp",
        "/countries.jsp", "/adm1s.jsp", "/bioregions.jsp", "/museums.jsp", "/projects.jsp", "/regions.jsp", "/subregions.jsp",
        "/reports/bioregionCountryList.jsp", "/reports/countryAdm1List.jsp",
        "/artist.jsp", "/artists.jsp", "/curator.jsp", "/curators.jsp", "/group.jsp", "/groups.jsp",
        "/util/statsPage.jsp", "/util/imagingProgress.jsp", "/documentation/howAntWebCounts.jsp",
        "/imageLikes.jsp", "/search/recentSearchResults.jsp", "/mapComparison.jsp", "/oneView.jsp");

    /** Pages that hold the form for their own line, with its button hidden: they get the button in the page controls. */
    private static final Set<String> BUTTON_ONLY = Set.of("/collection.jsp", "/locality.jsp", "/homonymPage.jsp");

    /** The views of a search and the field guides: after a search they hold the form with its button (Searched line), the
     *  field guide of a taxon or a place does not. A map is one too: that of a taxon or a specimen holds it, that of a
     *  place, a collection or a locality does not. What the page has drawn decides (common/pageAmiss.jsp). */
    private static final Set<String> SEARCH_VIEWS = Set.of("/search/advancedSearchResults.jsp",
        "/search/advancedSearchResultsByTaxon.jsp", "/search/placeRows.jsp", "/search/compareImages.jsp", "/search/fieldGuide.jsp");

    /** Pages of data among those without the place menu (the list in common/siteNav.jsp), which had no Cite this page. */
    private static final Set<String> CITE = Set.of("/collection.jsp", "/locality.jsp", "/countries.jsp", "/bioregions.jsp",
        "/museums.jsp", "/projects.jsp", "/regions.jsp", "/subregions.jsp", "/util/statsPage.jsp",
        "/documentation/howAntWebCounts.jsp", "/mapComparison.jsp", "/search/recentSearchResults.jsp",
        "/curators.jsp", "/imageLikes.jsp");

    private static boolean in(Set<String> pages, String uri) {
        return uri != null && pages.contains(uri);
    }

    /** The Feedback button in the page controls. */
    public static boolean button(String uri) {
        return in(FORM_BELOW, uri) || in(BUTTON_ONLY, uri);
    }

    private static boolean mixed(String uri) {
        return in(SEARCH_VIEWS, uri) || "/dynamicMap.jsp".equals(uri) || "/bigPicture.jsp".equals(uri);
    }

    /** The button in the page controls is written hidden; pageAmiss.jsp shows it when the page drew no form itself. */
    public static boolean buttonWaits(String uri) {
        return mixed(uri);
    }

    /** The line "See something amiss? Let us know." under the body. */
    public static boolean line(String uri) {
        return in(FORM_BELOW, uri) || mixed(uri);
    }

    /** Cite this page on a page without the place menu; ofSearch: the request has a searchMethod (the map of a search). */
    public static boolean cite(String uri, boolean ofSearch) {
        return in(CITE, uri) || in(SEARCH_VIEWS, uri) || ofSearch && "/dynamicMap.jsp".equals(uri);
    }

    /** What the page is about, for a report: the place and its list, or the number of an artist, curator or group. */
    public static String about(HttpServletRequest request) {
        String uri = request.getRequestURI();
        return about(uri, in(PLACES, uri) ? CitationView.inventory(request) : null, request.getParameter("id"));
    }

    public static String about(String uri, String inventory, String id) {
        if (in(PLACES, uri)) return inventory == null ? "" : inventory;
        return in(PEOPLE, uri) && id != null && id.matches("[0-9]{1,9}") ? "id " + id : "";
    }
}
