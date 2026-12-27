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
 *
 * Memory and time (23 Dec 2026; production has about 920,000 specimens and fields with 100,000 and more distinct
 * values). Two things are kept for a field: the KEEP most frequent values as Value objects (suggested), and EVERY
 * value for the numbers (Counted: one string and one number for a value and family, in arrays; no object or map
 * for each value), at most ALL_MAX pairs and ALL_CHARS characters, the most frequent first: about 56 bytes and its
 * characters for a pair, so a field holds 33 MB at its bounds (49 MB if every value had letters outside Latin-1)
 * and all four less than 200 MB; 100,000 values of 40 characters are 10 MB. populate() reads the rows as a
 * stream (the driver does not hold the whole answer) in the thread of postInitialize: no request waits for it,
 * suggest.do answers "loaded": false with no values until a field is read. The query is one pass over the
 * specimen table for a field, as it was when only the KEEP most frequent were read. A request searches memory only:
 * the values suggested (KEEP), then one pass over the field's pairs for each of the SHOW values shown, remembered
 * (s_sums). Test: test/.../search/FieldValuesTest.java; with a database SuggestCountsDbTest.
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

        private Value(String value, Map<String, Integer> byFamily, int count) {   // populate
            this.value = value;
            this.count = count;
            this.plain = plain(value);
            this.byFamily = byFamily;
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
    /** Characters of the values kept for a field's numbers; as ALL_MAX, the most frequent are kept. */
    public static final long ALL_CHARS = 16000000L;

    /**
     * Every stored value of a field for the numbers, compact: pair i is the value as it is compared (plain[i]), its
     * family (families.get(family[i])) and its specimens (count[i]), most frequent first. No object for a value.
     */
    static final class Counted {
        private String[] plain = new String[1024];
        private short[] family = new short[1024];
        private int[] count = new int[1024];
        private int size = 0;
        private long chars = 0;
        private boolean cut = false;
        private final List<String> families = new ArrayList<>();
        private final int maxPairs;
        private final long maxChars;
        private String last, lastPlain;   // the pairs of a value follow one another in set(): one string for them

        Counted(int maxPairs, long maxChars) {
            this.maxPairs = maxPairs;
            this.maxChars = maxChars;
        }

        /** Adds a pair; false (and cut) when the field is at a bound: the pair is left out. */
        boolean add(String value, String fam, int n) {
            String p = value.equals(last) ? lastPlain : FieldValues.plain(value);
            boolean again = p == lastPlain && value.equals(last);
            if (size >= maxPairs || (!again && chars + p.length() > maxChars) || families.size() >= Short.MAX_VALUE) {
                cut = true;
                return false;
            }
            int f = families.indexOf(fam);
            if (f < 0) {
                families.add(fam);
                f = families.size() - 1;
            }
            if (size == plain.length) {
                int longer = (int) Math.min((long) maxPairs, size * 2L);
                plain = java.util.Arrays.copyOf(plain, longer);
                family = java.util.Arrays.copyOf(family, longer);
                count = java.util.Arrays.copyOf(count, longer);
            }
            plain[size] = p;
            family[size] = (short) f;
            count[size] = n;
            ++size;
            if (!again) chars += p.length();
            last = value;
            lastPlain = p;
            return true;
        }

        Counted done() {
            plain = java.util.Arrays.copyOf(plain, size);
            family = java.util.Arrays.copyOf(family, size);
            count = java.util.Arrays.copyOf(count, size);
            last = lastPlain = null;
            return this;
        }

        /** The specimens of the family ("": every family) whose value contains the part. */
        long sum(String part, String fam) {
            int f = fam.isEmpty() ? -1 : families.indexOf(fam);
            if (f < 0 && !fam.isEmpty()) return 0;
            long sum = 0;
            for (int i = 0; i < size; i++) if ((f < 0 || family[i] == f) && plain[i].contains(part)) sum += count[i];
            return sum;
        }

        /** An upper estimate of the memory held: 56 bytes for a pair (the string's two headers, its reference, the
         *  family and the number) and two bytes for a character (one when the value is Latin-1, as nearly all are). */
        long bytes() {
            return 56L * size + 2 * chars;
        }
    }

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
    private static final Map<String, Counted> s_all = new ConcurrentHashMap<>();         // every value: counted
    private static final Map<String, Map<String, Integer>> s_sums = new ConcurrentHashMap<>();

    private FieldValues() {}

    public static boolean isField(String field) {
        return field != null && COLUMNS.containsKey(field);
    }

    /** True once the field's list was read. */
    public static boolean isLoaded(String field) {
        return field != null && s_lists.containsKey(field);
    }

    /** A value while a field is read: its total, and where it stands among the values first seen. */
    private static final class Seen {
        final String value;
        final int order;
        long total = 0;
        Map<String, Integer> byFamily;   // only of the KEEP most frequent

        Seen(String value, int order) {
            this.value = value;
            this.order = order;
        }
    }

    /**
     * Reads every field's list (one grouped query each, read as a stream). A field that fails keeps its last list.
     * While a field is read a value costs its string and a small object; what stays are the pairs (Counted) and
     * the KEEP most frequent values.
     */
    public static void populate(Connection connection) {
        for (Map.Entry<String, String> field : COLUMNS.entrySet()) {
            long start = System.currentTimeMillis();
            Counted counted = new Counted(ALL_MAX, ALL_CHARS);
            Map<String, Seen> seen = new java.util.HashMap<>();
            int[] owner = new int[1024];        // pair i belongs to the value first seen as number owner[i]
            int pairs = 0;
            try (Statement stmt = connection.createStatement()) {
                try {
                    stmt.setFetchSize(Integer.MIN_VALUE);   // MySQL: rows as a stream, not the whole answer in memory
                } catch (java.sql.SQLException e) {
                    // another driver: its own default
                }
                try (ResultSet rset = stmt.executeQuery(countsSql(field.getValue()))) {
                    while (rset.next()) {
                        String value = rset.getString(1);
                        if (value == null || value.trim().isEmpty()) continue;
                        value = value.trim();
                        int n = rset.getInt(3);
                        if (!counted.add(value, family(rset.getString(2)), n)) break;   // at a bound: the rest are rarer
                        Seen v = seen.get(value);
                        if (v == null) {
                            v = new Seen(value, seen.size());
                            seen.put(value, v);
                        }
                        v.total += n;
                        if (pairs == owner.length) owner = java.util.Arrays.copyOf(owner, pairs * 2);
                        owner[pairs++] = v.order;
                    }
                }
                List<Seen> top = new ArrayList<>(seen.values());
                seen = null;
                top.sort((a, b) -> a.total != b.total ? Long.compare(b.total, a.total) : Integer.compare(a.order, b.order));
                if (top.size() > KEEP) top = new ArrayList<>(top.subList(0, KEEP));
                Map<Integer, Seen> kept = new java.util.HashMap<>();
                for (Seen v : top) {
                    v.byFamily = new java.util.HashMap<>();
                    kept.put(v.order, v);
                }
                for (int i = 0; i < pairs; i++) {
                    Seen v = kept.get(owner[i]);
                    if (v != null) v.byFamily.merge(counted.families.get(counted.family[i]), counted.count[i], Integer::sum);
                }
                List<Value> list = new ArrayList<>(top.size());
                for (Seen v : top) list.add(new Value(v.value, v.byFamily, (int) Math.min(Integer.MAX_VALUE, v.total)));
                put(field.getKey(), list, counted.done());
                s_log.warn("populate() field:" + field.getKey() + " suggested:" + list.size() + " pairs kept for the numbers:" + pairs
                    + (counted.cut ? " (at its bound: the rarest values are left out)" : "") + " about " + (counted.bytes() >> 20) + " MB"
                    + " in " + (System.currentTimeMillis() - start) + " ms");
            } catch (Exception e) {
                s_log.warn("populate() field:" + field.getKey() + " e:" + e);
            }
        }
    }

    /** Replaces a field's list (tests). The list is most frequent first: every value is kept for the
     *  numbers (containsCount) within the bounds, the KEEP most frequent are suggested. */
    public static void set(String field, List<Value> list) {
        set(field, list, ALL_MAX, ALL_CHARS);
    }

    /** The same with the bounds given: pairs of value and family, and characters. */
    public static void set(String field, List<Value> list, int maxPairs, long maxChars) {
        Counted counted = new Counted(maxPairs, maxChars);
        fill:
        for (Value v : list) {
            for (Map.Entry<String, Integer> e : v.byFamily.entrySet()) if (!counted.add(v.value, e.getKey(), e.getValue())) break fill;
        }
        put(field, new ArrayList<>(list.size() > KEEP ? list.subList(0, KEEP) : list), counted.done());
    }

    private static void put(String field, List<Value> suggested, Counted counted) {
        s_all.put(field, counted);
        s_sums.remove(field);
        s_lists.put(field, suggested);
    }

    /** Pairs of value and family kept for a field's numbers (0: not read). */
    public static int keptPairs(String field) {
        Counted c = field == null ? null : s_all.get(field);
        return c == null ? 0 : c.size;
    }

    /** True when the field was at a bound and its rarest values were left out. */
    public static boolean isCut(String field) {
        Counted c = field == null ? null : s_all.get(field);
        return c != null && c.cut;
    }

    /** An upper estimate of the memory the field's values for the numbers hold, in bytes. */
    public static long heldBytes(String field) {
        Counted c = field == null ? null : s_all.get(field);
        return c == null ? 0 : c.bytes();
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
        Counted all = field == null ? null : s_all.get(field);
        if (all == null || value == null) return 0;
        String fam = family(family);
        Map<String, Integer> sums = s_sums.computeIfAbsent(field, k -> new ConcurrentHashMap<>());
        String key = fam + "\n" + value;
        Integer known = sums.get(key);
        if (known != null) return known;
        // the entry as the search reads it: spaces in a row are one (GenericSearch.searchEntries)
        String part = plain(value.trim().replaceAll("\\s+", " "));
        int n = (int) Math.min(Integer.MAX_VALUE, all.sum(part, fam));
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
     * the family carry, each with the number of results its search returns there (containsCount), the largest
     * number first.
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
        // Most frequent first BY THE NUMBER SHOWN (the staging run of 23 Dec 2026 read 53,568 above 138,186: the
        // list is in the order of the specimens with exactly the value, the number beside it is the results of a
        // "contains" search). The values shown are still the SHOW most frequent stored values that match; equal
        // numbers keep that order (the sort is stable).
        out.sort((a, b) -> Integer.compare(b.count, a.count));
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
