package org.calacademy.antweb.search;

import java.util.Set;

/**
 * The links between the views of one advanced search (2026-12-21, Brian Fisher: one tool bar on every result view,
 * each button the same search in another view, so nobody needs the browser's Back). A view is the specimen list, the
 * species list, View images, the map, Compare images, the field guide or a download; all are advancedSearch.do with
 * the same search parameters and another output (and resultRank). Works on the request's own query string, still
 * encoded: nothing is read from the session. Used by web/search/compareImagesLink.jsp (the tool bar) and
 * web/search/searchSummary.jsp (Edit search). No database. Tests: ResultViewsTest, tests/unit/test_result_views.py.
 */
public final class SearchLinks {

    private SearchLinks() { }

    /** Parameters that belong to one view of a search, not to the search: a link to another view leaves them out.
     *  The sort (sortBy, sortOrder) is kept. */
    static final Set<String> VIEW_PARAMS = Set.of("output", "resultRank", "page", "sorted", "t", "x", "y", "ticked", "ciBack", "mode", "chosen");

    /** What the search form does not need back: the page, the marks of a click and of a ticked choice. */
    static final Set<String> NOT_FOR_THE_FORM = Set.of("page", "sorted", "t", "x", "y", "ticked", "ciBack", "mode", "chosen");

    private static String without(String query, Set<String> names) {
        StringBuilder q = new StringBuilder();
        if (query == null) return "";
        for (String part : query.split("&")) {
            if (part.isEmpty()) continue;
            int eq = part.indexOf('=');
            String name = eq < 0 ? part : part.substring(0, eq);
            if (names.contains(name)) continue;
            if (q.length() > 0) q.append('&');
            q.append(part);
        }
        return q.toString();
    }

    /** The search of a query string, for a link to any of its views: every parameter but those of one view. */
    public static String baseQuery(String query) {
        return without(query, VIEW_PARAMS);
    }

    /** The search of a query string for the search form (filters.do): the view chosen (output, resultRank) is kept. */
    public static String formQuery(String query) {
        return without(query, NOT_FOR_THE_FORM);
    }

    /** The view a request shows: list (specimens), species (a list by species, genus or subfamily), viewImages, map,
     *  compareImages or fieldGuide. */
    public static String current(String output, String resultRank) {
        if (Output.VIEW_IMAGES.equals(output)) return "viewImages";
        if (Output.COMPARE_IMAGES.equals(output)) return "compareImages";
        if (Output.MAP_SPECIMEN.equals(output) || Output.MAP_LOCALITY.equals(output)) return "map";
        if (Output.FIELD_GUIDE.equals(output)) return "fieldGuide";
        boolean byTaxon = resultRank != null && !resultRank.isEmpty() && !ResultRank.SPECIMEN.equals(resultRank);
        return byTaxon ? "species" : "list";
    }
}
