package org.calacademy.antweb;

import java.util.Collections;
import java.util.List;
import java.util.Set;

/**
 * The sortable headings of a place's list (web/taxonReportBody.jsp: taxonomicPage.do and browse.do; reviews of
 * 21 Dec 2026). A heading sorts by its column (orderBy=, Taxon.sortTaxa); a second click on the heading of the current
 * sort reverses it (orderDir=rev), a third goes back. The heading of the current sort shows an arrow with the
 * direction of the rows. A list opened without orderBy is in name order (the list's query). Everything is read from
 * the request's own parameters, never the session. Pure helpers: test.org.calacademy.antweb.ListSortTest.
 */
public final class ListSort {

    private ListSort() {
    }

    /** The value of orderDir that reverses the sort. */
    public static final String REVERSED = "rev";

    /** The column of a list opened without orderBy. */
    public static final String DEFAULT = "taxonName";

    /** Columns whose first order is A to Z (or oldest first); every other column sorts most first. */
    private static final Set<String> ASCENDING_FIRST = Set.of("taxonName", "authorDate", "source", "subgenera",
        "lifestage", "medium", "specimennotes");

    public static boolean isReversed(String orderDir) {
        return REVERSED.equals(orderDir);
    }

    /** The column the list is sorted by. */
    public static String current(String orderBy) {
        return orderBy == null || orderBy.trim().isEmpty() ? DEFAULT : orderBy.trim();
    }

    /** The parameters of a heading's link: its column, and the reversal when it is the current sort in its first order. */
    public static String params(String key, String orderBy, String orderDir) {
        String p = "&orderBy=" + key;
        if (key.equals(current(orderBy)) && !isReversed(orderDir)) p += "&orderDir=" + REVERSED;
        return p;
    }

    /** The arrow of a heading: nothing unless it is the current sort; up for A to Z or fewest first, down otherwise. */
    public static String arrow(String key, String orderBy, String orderDir) {
        if (!key.equals(current(orderBy))) return "";
        boolean ascending = ASCENDING_FIRST.contains(key) != isReversed(orderDir);
        return " <span class=\"sort-arrow\" data-dir=\"" + (ascending ? "asc" : "desc") + "\" title=\""
            + (ascending ? "Sorted A to Z or lowest first; click the heading to reverse" : "Sorted Z to A or highest first; click the heading to reverse")
            + "\">" + (ascending ? "&#9650;" : "&#9660;") + "</span>";
    }

    /** Turns the sorted rows around when the sort is reversed. */
    public static <T> void apply(List<T> rows, String orderDir) {
        if (rows != null && isReversed(orderDir)) Collections.reverse(rows);
    }
}
