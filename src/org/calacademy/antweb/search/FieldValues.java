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
 * one grouped query and keeps the KEEP most frequent values; AntwebMgr.postInitialize calls it, so the lists are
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

        public Value(String value, int count) {
            this.value = value;
            this.count = count;
            this.plain = plain(value);
        }
    }

    private static final Map<String, List<Value>> s_lists = new ConcurrentHashMap<>();

    private FieldValues() {}

    public static boolean isField(String field) {
        return field != null && COLUMNS.containsKey(field);
    }

    /** True once the field's list was read. */
    public static boolean isLoaded(String field) {
        return field != null && s_lists.containsKey(field);
    }

    /** The query of a field's list: each stored value with the number of specimens that carry it, most first. */
    public static String countsSql(String column) {
        return "select " + column + ", count(*) from specimen where " + column + " is not null and " + column + " != ''"
            + " group by " + column + " order by count(*) desc limit " + KEEP;
    }

    /** Reads every field's list (one grouped query each). A field that fails keeps its last list. */
    public static void populate(Connection connection) {
        for (Map.Entry<String, String> field : COLUMNS.entrySet()) {
            String column = field.getValue();
            String query = countsSql(column);
            List<Value> list = new ArrayList<>();
            try (Statement stmt = connection.createStatement(); ResultSet rset = stmt.executeQuery(query)) {
                while (rset.next()) {
                    String value = rset.getString(1);
                    if (value != null && !value.trim().isEmpty()) list.add(new Value(value.trim(), rset.getInt(2)));
                }
                set(field.getKey(), list);
            } catch (Exception e) {
                s_log.warn("populate() field:" + field.getKey() + " e:" + e);
            }
        }
    }

    /** Replaces a field's list (populate; tests). The list is most frequent first. */
    public static void set(String field, List<Value> list) {
        s_lists.put(field, new ArrayList<>(list));
    }

    /** The field's stored values that contain what was typed, most frequent first, at most SHOW. */
    public static List<Value> find(String field, String text) {
        List<Value> list = field == null ? null : s_lists.get(field);
        return list == null ? new ArrayList<>() : find(list, text, SHOW);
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
