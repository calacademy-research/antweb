package org.calacademy.antweb.search;

import java.util.ArrayList;
import java.util.List;

/**
 * Help for a search that finds nothing (2026-12-21, Brian Fisher and the reviewers): the page said only "Sorry,
 * nothing matches your request." Two entries often cause it: a date that is only a year, and a collector written with
 * initials. A year alone is now read as a date (yearCondition: the whole year for "on", its first day for "on or
 * after", its last for "on or before"), and the page says so; a collector with initials gets a hint, because collectors
 * are stored by full name. An old name in the taxon name box gets a hint too (oldNames). Plain text (the page escapes it). No database. Tests: ResultViewsTest.
 */
public final class SearchHints {

    private SearchHints() { }

    /** "2007", or null when the value is not a year alone. */
    static String year(String value) {
        String v = value == null ? "" : value.trim();
        return v.matches("(1[5-9]|20)[0-9]{2}") ? v : null;
    }

    /**
     * The SQL condition of a date box that holds only a year; null when the value is not a year alone or the
     * comparison is not one of on, not on, on or after, on or before (the caller then compares as before).
     */
    public static String yearCondition(String property, String searchType, String value) {
        String y = year(value);
        if (y == null || searchType == null) return null;
        String first = property + " >= convert('" + y + "-01-01', DATE)";
        String last = property + " <= convert('" + y + "-12-31', DATE)";
        switch (searchType) {
            case "equals": case "equal": return "(" + first + " and " + last + ")";
            case "notEquals": case "notEqual": return "not (" + first + " and " + last + ")";
            case "greaterThanOrEqual": return first;
            case "lessThanOrEqual": return last;
            default: return null;
        }
    }

    /** How a year alone was read, for the line of a result view ("is in 2007"); null when the value is not a year alone. */
    public static String yearWords(String searchType, String value) {
        String y = year(value);
        if (y == null || searchType == null) return null;
        switch (searchType) {
            case "equals": case "equal": return "is in " + y;
            case "notEquals": case "notEqual": return "is not in " + y;
            case "greaterThanOrEqual": return "is on or after 1 January " + y;
            case "lessThanOrEqual": return "is on or before 31 December " + y;
            default: return null;
        }
    }

    /** The surname of a collector written with initials ("B.L.Fisher", "Fisher, B. L."): its longest word; null when
     *  the entry has no initial (a letter followed by a full stop, or standing alone). */
    static String surnameOfInitials(String collector) {
        String c = collector == null ? "" : collector.trim();
        if (!c.matches("(?s).*(^|[\\s,.])\\p{L}(\\.|\\s|,|$).*")) return null;
        String best = null;
        for (String word : c.split("[\\s,.;]+")) {
            if (word.length() >= 3 && (best == null || word.length() > best.length())) best = word;
        }
        return best;
    }

    /**
     * Hints for the old names in the taxon name box (a user, 2026-12-21): the specimens of a synonym or obsolete
     * combination are filed under the current valid name, so a search for the old name finds nothing. For each entry
     * that is exactly an old name (lookup: TaxonMgr.getOldName, {name, current valid name, status}), what the name
     * is in AntCat's words and which name to search; at most five, none twice.
     */
    public static List<String> oldNames(String nameValue, java.util.function.Function<String, String[]> lookup) {
        List<String> hints = new ArrayList<>();
        if (nameValue == null || nameValue.isBlank() || lookup == null) return hints;
        for (String entry : nameValue.replace('\t', ' ').split("[,\\r\\n]+")) {
            if (entry.isBlank() || hints.size() >= 5) continue;
            String[] old = lookup.apply(String.join(" ", GenericSearch.nameWords(entry)));
            if (old == null || old.length < 3) continue;
            String hint = org.calacademy.antweb.TaxonPages.oldNameSentence(old[0], old[2], old[1])
                + " Specimens are filed under the current valid name: search " + old[1] + ".";
            if (!hints.contains(hint)) hints.add(hint);
        }
        return hints;
    }

    /** The hints that apply to this search, in plain words; empty when none does. */
    public static List<String> of(SearchParameters p) {
        List<String> hints = new ArrayList<>();
        if (p == null) return hints;
        String date = p.getDateCollected() == null ? "" : p.getDateCollected().trim();
        String dateType = p.getDateCollectedSearchType();
        if (!date.isEmpty()) {
            String y = year(date);
            if (y != null && ("greaterThanOrEqual".equals(dateType)))
                hints.add("A date that is only a year is read as its first day with \"on or after\": " + y + " means from 1 January " + y + ".");
            else if (y != null && ("lessThanOrEqual".equals(dateType)))
                hints.add("A date that is only a year is read as its last day with \"on or before\": " + y + " means up to 31 December " + y + ".");
            else if (y != null)
                hints.add("A date that is only a year is read as the whole year with \"on\": " + y + " means 1 January to 31 December " + y + ".");
            else if (!date.matches("[0-9]{4}-[0-9]{1,2}-[0-9]{1,2}"))
                hints.add("Dates are written year-month-day, for example 2007-05-21; a year alone (2007) also works. \"" + date + "\" is not read as a date.");
        }
        String surname = surnameOfInitials(p.getCollectedBy());
        if (surname != null)
            hints.add("Collectors are stored by full name, not by initials. Search the surname with \"contains\": " + surname + ".");
        return hints;
    }
}
