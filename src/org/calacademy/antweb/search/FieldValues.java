package org.calacademy.antweb.search;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;

/**
 * The values stored in the specimens' Collector, Method, Habitat and Owned by fields, most frequent first, kept in
 * memory so the All filters page can show them as the user types (reviewers 2026-12-21: Method "sifted litter" and
 * Collector "B.L.Fisher" found nothing because the data says something else). populate() reads each field once with
 * one grouped query (the stored values among the specimens the form's search finds) and suggests the KEEP most frequent; AntwebMgr.postInitialize calls it, so the lists are
 * built at startup and again after the daily update (which reloads the caches). find() only searches the lists in
 * memory: no query is run as the user types. Served by suggest.do?type=... (SuggestAction).
 * Test: test/.../search/FieldValuesTest.java.
 */
public final class FieldValues {

    private static final Log s_log = LogFactory.getLog(FieldValues.class);

    /** Values kept for each field. */
    public static final int KEEP = 5000;
    /** Values shown for what was typed. */
    public static final int SHOW = 12;

    /** The form's field name and its column of the specimen table. */
    public static final Map<String, String> COLUMNS = new LinkedHashMap<>();
    static {
        COLUMNS.put("collectedBy", "collectedby");
        COLUMNS.put("method", "method");
        COLUMNS.put("habitat", "habitat");
        COLUMNS.put("ownedBy", "ownedby");
    }

    /** One stored value and the number of specimens that carry it. */
    public static final class Value {
        public final String value;
        public final int count;
        private final transient String plain;
        private final transient Map<String, Integer> byFamily;   // family (lower case) to its specimens with the value

        public Value(String value, int count) {
            this(value, FORM_FAMILY, count);
        }

        /** With the family of the specimens counted (tests; populate adds the other families with add). */
        public Value(String value, String family, int count) {
            this.value = value;
            this.count = count;
            this.plain = plain(value);
            this.byFamily = new java.util.HashMap<>();
            byFamily.put(family(family), count);
        }

        private Value(Value of, int count) {
            this.value = of.value;
            this.count = count;
            this.plain = of.plain;
            this.byFamily = of.byFamily;
        }

        private int of(String family) {   // "": every family
            if (!family.isEmpty()) return byFamily.getOrDefault(family, 0);
            int n = 0;
            for (int c : byFamily.values()) n += c;
            return n;
        }
    }

    private static String family(String family) {
        return family == null ? "" : family.trim().toLowerCase(Locale.ROOT);
    }

    /** The family the All filters form searches unless the visitor changes or clears its Family box
     *  (web/search/filters-body.jsp; tests/unit/test_definitions_batch.py reads the form). */
    public static final String FORM_FAMILY = "formicidae";
    /** How the form matches these boxes unless the visitor chooses "is exactly". */
    public static final String FORM_MATCH = "contains";
    /** The red flag option the form sends in a hidden field: the classic form's own default, "exclude" (Brian Fisher,
     *  23 Dec 2026, 09:54: "the new search page leaves out red-flagged specimens by default, in every view, count,
     *  suggestion number, map and download"). The result views offer the same search with them shown
     *  (search/resultTop.jsp). Tests: RedFlagDefaultDbTest, tests/unit/test_red_flag_default.py. */
    public static final String FORM_RED_FLAG = org.calacademy.antweb.home.SpecimenDb.FLAG_EXCLUDE;

    /** The search the All filters form starts for a family ("" or null: the Family box cleared, every family) when
     *  nothing else is filled in: its conditions are built in one place, the search itself (AdvancedSearch.buildWhere). */
    public static AdvancedSearch formSearch(String family) {
        AdvancedSearch search = new AdvancedSearch();
        if (!family(family).isEmpty()) {
            search.setFamily(family.trim());
            search.setFamilySearchType("equals");
        }
        search.setIsIgnoreInsufficientCriteria(true);
        search.setRedFlagOption(FORM_RED_FLAG);
        return search;
    }

    /** Distinct pairs of value and family read for a field; a field with more keeps its most frequent ones, and the
     *  numbers of its suggestions may then be a little low. */
    public static final int ALL_MAX = 300000;

    /**
     * The query of a field's list: every stored value with the number of specimens of each family that carry it,
     * most first, AMONG THE SPECIMENS THE FORM'S SEARCH FINDS (Brian Fisher, 23 Dec 2026: "the number beside a
     * suggestion must equal the number of results the search returns when it's clicked ... if the search returns
     * non-ants or red-flagged specimens, the count includes them; if it leaves them out, the count does too").
     * The conditions are the search's own " where ..." for a form with no family (formSearch: red-flagged specimens
     * are left out since 23 Dec 2026, 09:54, as the form's search leaves them out: FORM_RED_FLAG); the family the visitor has in the Family box is applied to the numbers in
     * memory (containsCount), as the search applies it: equal, capitals apart. Until then every specimen of any
     * family was counted under every suggestion.
     */
    public static String countsSql(String column) throws SearchException {
        return "select sp." + column + ", lower(sp.family), count(*) from specimen as sp" + formSearch(null).getPagedWhere()
            + " and sp." + column + " is not null and sp." + column + " != ''"
            + " group by sp." + column + ", lower(sp.family) order by count(*) desc limit " + ALL_MAX;
    }

    private static final Map<String, List<Value>> s_lists = new ConcurrentHashMap<>();   // the KEEP most frequent: suggested
    private static final Map<String, List<Value>> s_all = new ConcurrentHashMap<>();     // every value: counted
    private static final Map<String, Map<String, Integer>> s_sums = new ConcurrentHashMap<>();

    private FieldValues() {}

    public static boolean isField(String field) {
        return field != null && COLUMNS.containsKey(field);
    }

    /** True once the field's list was read. */
    public static boolean isLoaded(String field) {
        return field != null && s_lists.containsKey(field);
    }

    /** Reads every field's list (one grouped query each). A field that fails keeps its last list. */
    public static void populate(Connection connection) {
        for (Map.Entry<String, String> field : COLUMNS.entrySet()) {
            Map<String, Value> byValue = new LinkedHashMap<>();
            try (Statement stmt = connection.createStatement(); ResultSet rset = stmt.executeQuery(countsSql(field.getValue()))) {
                while (rset.next()) {
                    String value = rset.getString(1);
                    if (value == null || value.trim().isEmpty()) continue;
                    Value v = byValue.computeIfAbsent(value.trim(), k -> new Value(k, "\u0000", 0));   // no family yet
                    v.byFamily.merge(family(rset.getString(2)), rset.getInt(3), Integer::sum);
                }
                List<Value> list = new ArrayList<>();
                for (Value v : byValue.values()) list.add(new Value(v, v.of("")));
                list.sort((a, b) -> Integer.compare(b.count, a.count));
                set(field.getKey(), list);
            } catch (Exception e) {
                s_log.warn("populate() field:" + field.getKey() + " e:" + e);
            }
        }
    }

    /** Replaces a field's list (populate; tests). The list is most frequent first: every value is kept for the
     *  numbers (containsCount), the KEEP most frequent are suggested. */
    public static void set(String field, List<Value> list) {
        s_all.put(field, new ArrayList<>(list));
        s_sums.remove(field);
        s_lists.put(field, new ArrayList<>(list.size() > KEEP ? list.subList(0, KEEP) : list));
    }

    /**
     * The number beside a suggestion: the specimens the search finds when the suggestion is clicked, for the family
     * in the form's Family box ("" or null: every family). A click puts the value in the box and the form matches
     * it as "contains" (FORM_MATCH), so every stored value that contains it counts ("B. Fisher" also finds "B.
     * Fisher et al."): the sum over the field's stored values, compared without capitals and accents as the
     * database compares them. Worked out in memory for the few values shown (find), once per value and family.
     * Test: SuggestCountsDbTest compares it with the search's own count.
     */
    public static int containsCount(String field, String value, String family) {
        List<Value> all = field == null ? null : s_all.get(field);
        if (all == null || value == null) return 0;
        String fam = family(family);
        Map<String, Integer> sums = s_sums.computeIfAbsent(field, k -> new ConcurrentHashMap<>());
        String key = fam + "\n" + value;
        Integer known = sums.get(key);
        if (known != null) return known;
        // the entry as the search reads it: spaces in a row are one (GenericSearch.searchEntries)
        String part = plain(value.trim().replaceAll("\\s+", " "));
        long sum = 0;
        for (Value v : all) if (v.plain.contains(part)) sum += v.of(fam);
        int n = (int) Math.min(Integer.MAX_VALUE, sum);
        if (sums.size() < 20000) sums.put(key, n);
        return n;
    }

    /** The field's stored values that contain what was typed, most frequent first, at most SHOW, for the form's
     *  default family. */
    public static List<Value> find(String field, String text) {
        return find(field, text, FORM_FAMILY);
    }

    /**
     * The same for the family in the form's Family box ("" or null: every family): the values that specimens of
     * the family carry, each with the number of results its search returns there (containsCount).
     */
    public static List<Value> find(String field, String text, String family) {
        List<Value> list = field == null ? null : s_lists.get(field);
        List<Value> out = new ArrayList<>();
        if (list == null) return out;
        String fam = family(family);
        for (Value v : find(list, text, Integer.MAX_VALUE)) {
            if (v.of(fam) <= 0) continue;   // no specimen of the family carries it
            out.add(new Value(v, containsCount(field, v.value, fam)));
            if (out.size() >= SHOW) break;
        }
        return out;
    }

    /**
     * The values of a list (most frequent first) that contain every part of the text, in the list's order. Parts are
     * separated by spaces or full stops, so "B.L.Fisher" finds "Brian L. Fisher"; capitals and accents do not count.
     */
    public static List<Value> find(List<Value> list, String text, int max) {
        List<Value> out = new ArrayList<>();
        List<String> parts = new ArrayList<>();
        for (String p : plain(text).split("[\\s.]+")) if (!p.isEmpty()) parts.add(p);
        if (parts.isEmpty()) return out;
        for (Value v : list) {
            boolean every = true;
            for (String p : parts) if (!v.plain.contains(p)) { every = false; break; }
            if (!every) continue;
            out.add(v);
            if (out.size() >= max) break;
        }
        return out;
    }

    private static String plain(String s) {
        if (s == null) return "";
        return Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}+", "").toLowerCase(Locale.ROOT);
    }
}
