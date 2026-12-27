package org.calacademy.antweb.search;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import org.calacademy.antweb.MapCounts;

/**
 * The recorded localities of a search, or its collections, one row each: advancedSearch.do with output=localities or
 * output=collections (Brian Fisher, 27 Dec 2026, D-719: "View localities", "View collections" under the numbers over a
 * map). The localities are those the map counts (MapCounts.localityKey), so the number of rows is the number over the
 * map. A collection is a distinct collection code; the specimens without a code are counted apart, not made into
 * collections. From the rows the search holds, no query. Nothing is merged or changed. Tests: MapCountsTest.
 */
public final class PlaceRows {

    public static final int PAGE_SIZE = 500;

    /** One recorded locality or one collection. */
    public static final class Row {
        public String code = "", name = "", country = "", adm1 = "", date = "";
        public int specimens = 0;
        /** Specimens without coordinates among them. */
        public int without = 0;
        /** The coordinates as shown, each pair once. */
        public final Set<String> points = new TreeSet<>();
        public final Set<String> collections = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        public final Set<String> localities = new TreeSet<>();
        String localityCode = "";

        /** "-18.9333, 48.4167"; "none"; "3 pairs"; with specimens lacking them: "... (2 specimens without)". */
        public String coordinates() {
            if (points.isEmpty()) return "none";
            String shown = points.size() == 1 ? points.iterator().next() : points.size() + " pairs";
            return without == 0 ? shown : shown + " (" + ResultCounts.count(without, "specimen", "specimens") + " without)";
        }

        public String localityCode() { return localityCode; }
    }

    private final boolean byCollection;
    private final List<Row> rows;
    private final int specimens;
    private final int unnamed;

    private PlaceRows(boolean byCollection, List<Row> rows, int specimens, int unnamed) {
        this.byCollection = byCollection; this.rows = rows; this.specimens = specimens; this.unnamed = unnamed;
    }

    private static String v(String value) {
        String s = value == null ? "" : value.strip();
        return "null".equals(s) ? "" : s;
    }

    private static String first(String kept, String value) {
        return kept.isEmpty() ? v(value) : kept;
    }

    public static PlaceRows of(Collection<ResultItem> items, boolean byCollection) {
        Map<String, Row> byKey = new HashMap<>();
        int specimens = 0, unnamed = 0;
        for (ResultItem item : items) {
            if (item == null) continue;
            ++specimens;
            String locality = MapCounts.localityKey(item.getLocalityCode(), item.getLocalityName(), item.getCountry(), item.getAdm1());
            String collection = v(item.getCollectionCode());
            String key = byCollection ? (collection.isEmpty() ? null : collection.toLowerCase(Locale.ROOT)) : locality;
            if (key == null) { ++unnamed; continue; }
            Row row = byKey.computeIfAbsent(key, k -> new Row());
            ++row.specimens;
            row.code = first(row.code, byCollection ? collection : item.getLocalityCode());
            row.localityCode = first(row.localityCode, item.getLocalityCode());
            row.name = first(row.name, item.getLocalityName());
            row.country = first(row.country, item.getCountry());
            row.adm1 = first(row.adm1, item.getAdm1());
            row.date = first(row.date, item.getDateCollectedStart());
            float lon = item.getDecimalLongitude(), lat = item.getDecimalLatitude();
            if (MapCounts.located(lon, lat)) row.points.add(lat + ", " + lon); else ++row.without;
            if (!collection.isEmpty()) row.collections.add(collection);
            if (locality != null) row.localities.add(locality);
        }
        List<Row> rows = new ArrayList<>(byKey.values());
        rows.sort(Comparator.comparing((Row r) -> r.country, String.CASE_INSENSITIVE_ORDER).thenComparing(r -> r.adm1, String.CASE_INSENSITIVE_ORDER)
            .thenComparing(r -> r.name, String.CASE_INSENSITIVE_ORDER).thenComparing(r -> r.code, String.CASE_INSENSITIVE_ORDER));
        return new PlaceRows(byCollection, rows, specimens, unnamed);
    }

    public boolean byCollection() { return byCollection; }
    public int size() { return rows.size(); }

    public int lastPage() {
        return Math.max(1, (rows.size() + PAGE_SIZE - 1) / PAGE_SIZE);
    }

    /** The rows of a page (1 is the first; beyond the last: the last). */
    public List<Row> page(int page) {
        int from = (Math.max(1, Math.min(page, lastPage())) - 1) * PAGE_SIZE;
        return rows.subList(Math.min(from, rows.size()), Math.min(from + PAGE_SIZE, rows.size()));
    }

    /** "333 recorded localities · 1,404 specimens"; "688 collections · 1,404 specimens · 1 specimen without a collection code". */
    public String line() {
        String what = byCollection ? ResultCounts.count(rows.size(), "collection", "collections") : ResultCounts.count(rows.size(), "recorded locality", "recorded localities");
        String line = what + " \u00b7 " + ResultCounts.count(specimens, "specimen", "specimens");
        if (unnamed == 0) return line;
        return line + " \u00b7 " + ResultCounts.count(unnamed, "specimen", "specimens") + (byCollection ? " without a collection code" : " without a locality code or name");
    }
}
