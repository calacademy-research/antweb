package org.calacademy.antweb;

import java.util.Locale;

/**
 * Words and small rules of the taxon pages (description.do, browse.do, images.do, the taxon map and the old
 * comparison tools), kept apart from the pages so they can be tested without a server (review of 2026-12-21).
 * Tests: test/org/calacademy/antweb/TaxonPagesTest.java. Docs: docs/flows/taxon-pages.md.
 */
public final class TaxonPages {

    private TaxonPages() {}

    /** Request attribute (Boolean): the taxon has a specimen with coordinates in the place, so its pages show the Map tab. */
    public static final String HAS_MAP = "taxonHasMap";
    /** Request attribute (Boolean.TRUE): the taxon is not drawn on one map (the family); the page offers the subfamily maps. */
    public static final String MAP_TOO_LARGE = "mapTooLarge";

    /** The family is not drawn on one map: its Map tab leads to the maps of its subfamilies. */
    public static boolean isMapTooLarge(String rank) {
        return Rank.FAMILY.equals(rank);
    }

    /** 466130 -> "466,130". */
    public static String number(long n) {
        return String.format(Locale.US, "%,d", n);
    }

    private static String count(long n, String one, String many) {
        return number(n) + " " + (n == 1 ? one : many);
    }

    /**
     * The line above a taxon's large map. capped: the taxon has more localities with coordinates than the map draws.
     * "466,130 specimens at 5,167 localities. The map shows 5,000 of them (the most it can draw), so empty areas may
     * still have records."
     */
    public static String mapSummary(int specimens, int localities, int mapped, boolean capped) {
        String start = count(specimens, "specimen", "specimens") + " at " + count(localities, "locality", "localities");
        if (capped) {
            return start + ". The map shows " + number(mapped) + " of them (the most it can draw), so empty areas may still have records.";
        }
        if (mapped == 0) return start + ". None has coordinates, so there is no map.";
        if (mapped >= localities) return start + (localities == 1 ? ", on the map." : ", all on the map.");
        return start + ". " + number(mapped) + " of them have coordinates and are on the map.";
    }

    private static String clean(String value) {
        if (value == null) return "";
        String v = value.strip();
        return "null".equals(v) ? "" : v;
    }

    /**
     * The line of detail in the popup of a point on a taxon map: "Ranomafana, Madagascar. Collected 2019-03-04"
     * (the locality name, the country and the day collected, each only when known; "" when none is).
     */
    public static String pointDetail(String localityName, String country, String dateCollected) {
        String place = clean(localityName);
        String c = clean(country);
        if (!c.isEmpty()) place = place.isEmpty() ? c : place + ", " + c;
        String date = clean(dateCollected);
        if (date.length() > 10) date = date.substring(0, 10);
        if (date.isEmpty()) return place;
        return place.isEmpty() ? "Collected " + date : place + ". Collected " + date;
    }

    /** What the legend of a taxon's map lists: the genera of a subfamily, else species. */
    public static String mapLegendBy(String rank) {
        return Rank.SUBFAMILY.equals(rank) ? "genus" : "species";
    }
}
