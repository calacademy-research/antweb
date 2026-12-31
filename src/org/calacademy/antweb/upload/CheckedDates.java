package org.calacademy.antweb.upload;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.calacademy.antweb.home.LicenseUpdateDb;
import org.calacademy.antweb.util.DateUtil;

/**
 * The dates of 1905 that may be a year changed by a spreadsheet (D-690), and the curators' mark "Checked, right"
 * (Brian Fisher, 2026-12-29, D-742: "list until confirmed").
 *
 * The upload report lists such a date until a curator marks it on datesToCheck.do (DatesToCheckAction). One row a
 * date field of a specimen in specimen_date_checked: the date that was checked, who and when. A mark holds only for
 * that date: when a later upload brings another date of 1905, the new one is listed again. A specimen record is never
 * changed here; a wrong date is corrected in the source data.
 * Tests: CheckedDatesTest, CheckedDatesDbTest, tests/e2e/test_dates_to_check.py.
 */
public final class CheckedDates {

    public static final String TABLE = "specimen_date_checked";

    /** The three date fields, as stored in the table; labels as the upload report writes them. */
    public static final String START = "start", END = "end", DETERMINED = "determined";
    private static final Map<String, String> LABELS = Map.of(START, "Date collected start", END, "Date collected end", DETERMINED, "Date determined");

    /** How likely a listed date is wrong: the order of the sheet. */
    public static final int DOES_NOT_FIT = 1, PROBABLY_WRONG = 2, NOT_KNOWN = 3, MAY_BE_RIGHT = 4;

    /** 1850 as a day number. No year does before it; which later days are listed says DateUtil.yearReadAsDayNumber. */
    private static final String FIRST = "1905-01-23", LAST = "1905-12-31";
    /** A person's other dates of these years speak for a date of 1905. */
    static final int NEAR_FROM = 1895, NEAR_TO = 1915;

    /** One listed date of one specimen. */
    public static final class Row {
        public String code, taxonName, country, adm1, collectedBy, determinedBy;
        /** START, END or DETERMINED; the date stored (1905-04-23) and as the file has it. */
        public String field, date, asWritten;
        /** The year a spreadsheet makes this date of. */
        public int year;
        /** The specimen's three dates as stored; null or empty when there is none. */
        public String start, end, determined;
        /** The collector's (determiner's) other dates in the group: from 1895 to 1915, and all. */
        public int near, others;
        public int likelihood;
        public String reason;
        /** Who marked it "Checked, right" and when; null while it is open. */
        public String checkedBy, checkedOn;

        /** What the form sends for this date: code|field|date. */
        public String key() { return CheckedDates.key(code, field, date); }
        public String person() { return DETERMINED.equals(field) ? determinedBy : collectedBy; }
    }

    private final Connection connection;

    public CheckedDates(Connection connection) {
        this.connection = connection;
    }

    public static String label(String field) { return LABELS.getOrDefault(field, field); }

    /** A mark holds for this date of this field of this specimen, and for no other. */
    static String key(String code, String field, String date) {
        return (code == null ? "" : code.trim().toLowerCase(Locale.ROOT)) + "|" + field + "|" + date;
    }

    /** True when a curator marked this date "Checked, right": the upload report leaves it out. */
    static boolean isChecked(Set<String> marks, String code, String field, String date) {
        return marks != null && marks.contains(key(code, field, date));
    }

    /** Every mark. Empty before the first one is made (the table is made with it). */
    public Set<String> marks() throws SQLException {
        return new HashSet<>(markRows().keySet());
    }

    private Map<String, String[]> markRows() throws SQLException {
        Map<String, String[]> out = new HashMap<>();
        if (!LicenseUpdateDb.tableExists(connection, TABLE)) return out;
        try (Statement s = connection.createStatement();
             ResultSet r = s.executeQuery("select code, field, date_value, checked_by, date(checked_on) from " + TABLE)) {
            while (r.next()) out.put(key(r.getString(1), r.getString(2), r.getString(3)), new String[] {r.getString(4), r.getString(5)});
        }
        return out;
    }

    private void ensureSchema() throws SQLException {
        try (Statement s = connection.createStatement()) {
            s.executeUpdate("create table if not exists " + TABLE + " (code varchar(128) not null, field varchar(10) not null,"
                + " date_value varchar(20) not null, checked_by varchar(60) not null, checked_on datetime not null,"
                + " primary key (code, field)) engine=InnoDB default charset=utf8mb4");
        }
    }

    // ---------------------------------------------------------------- the sheet

    private static String window(String column) { return column + " between '" + FIRST + "' and '" + LAST + "'"; }

    private static final String ANY_LISTED = "(" + window("datecollectedstart") + " or " + window("datecollectedend") + " or " + window("datedetermined") + ")";
    private static final String COLUMNS = "code, taxon_name, country, adm1, collectedby, determinedby, datecollectedstart, datecollectedstartstr,"
        + " datecollectedend, datecollectedendstr, datedetermined, datedeterminedstr, access_group";

    /** The listed dates of an upload group, marked ones included, the likeliest wrong first. Group 0: none. */
    public List<Row> rows(int groupId) throws SQLException {
        List<Row> rows = new ArrayList<>();
        if (groupId <= 0) return rows;
        Map<String, String[]> marks = markRows();
        try (PreparedStatement stmt = connection.prepareStatement("select " + COLUMNS + " from specimen where access_group = ? and " + ANY_LISTED)) {
            stmt.setInt(1, groupId);
            try (ResultSet r = stmt.executeQuery()) {
                while (r.next()) rows.addAll(rowsOf(r));
            }
        }
        countOthers(groupId, rows, true);
        countOthers(groupId, rows, false);
        for (Row row : rows) {
            judge(row);
            String[] mark = marks.get(row.key());
            if (mark != null) {
                row.checkedBy = mark[0];
                row.checkedOn = mark[1];
            }
        }
        rows.sort(Comparator.comparingInt((Row r) -> r.likelihood).thenComparing(r -> r.person() == null ? "" : r.person())
            .thenComparing(r -> r.code).thenComparing(r -> r.field));
        return rows;
    }

    /** The listed dates of one specimen (none to three): the rule of the upload report (DateUtil.yearReadAsDayNumber). */
    private static List<Row> rowsOf(ResultSet r) throws SQLException {
        List<Row> rows = new ArrayList<>();
        String[] fields = {START, END, DETERMINED};
        for (int i = 0; i < 3; i++) {
            String date = r.getString(7 + 2 * i), written = r.getString(8 + 2 * i);
            int year = DateUtil.yearReadAsDayNumber(written, date);
            if (year == 0) continue;
            Row row = new Row();
            row.code = r.getString(1);
            row.taxonName = r.getString(2);
            row.country = r.getString(3);
            row.adm1 = r.getString(4);
            row.collectedBy = r.getString(5);
            row.determinedBy = r.getString(6);
            row.start = r.getString(7);
            row.end = r.getString(9);
            row.determined = r.getString(11);
            row.field = fields[i];
            row.date = date;
            row.asWritten = written;
            row.year = year;
            rows.add(row);
        }
        return rows;
    }

    /** Specimens with a listed date that is not marked, by upload group, the largest first (administrators' group list). It reads the whole table. */
    public Map<Integer, Integer> countsByGroup() throws SQLException {
        Map<Integer, Integer> n = new HashMap<>();
        Set<String> marks = marks();
        try (Statement s = connection.createStatement();
             ResultSet r = s.executeQuery("select " + COLUMNS + " from specimen where access_group > 0 and " + ANY_LISTED)) {
            while (r.next()) {
                List<Row> listed = rowsOf(r);
                if (listed.isEmpty()) continue;
                boolean open = false;
                for (Row row : listed) open |= !marks.contains(row.key());
                n.merge(r.getInt(13), open ? 1 : 0, Integer::sum);   // 0: all marked, the group stays in the list
            }
        }
        Map<Integer, Integer> out = new LinkedHashMap<>();
        n.entrySet().stream().sorted(Map.Entry.<Integer, Integer>comparingByValue(Comparator.reverseOrder()).thenComparing(Map.Entry.comparingByKey()))
            .forEach(e -> out.put(e.getKey(), e.getValue()));
        return out;
    }

    /** The other dates of the collectors (or the determiners) of the rows, in the group's specimens: one query. */
    private void countOthers(int groupId, List<Row> rows, boolean collectors) throws SQLException {
        Set<String> people = new HashSet<>();
        for (Row row : rows) if (collectors != DETERMINED.equals(row.field) && row.person() != null && !row.person().isBlank()) people.add(row.person());
        if (people.isEmpty()) return;
        String person = collectors ? "collectedby" : "determinedby", date = collectors ? "datecollectedstart" : "datedetermined";
        Map<String, int[]> found = new HashMap<>();
        try (PreparedStatement stmt = connection.prepareStatement("select " + person + ", count(*), sum(" + date + " between '" + NEAR_FROM + "-01-01' and '" + NEAR_TO + "-12-31')"
                + " from specimen where access_group = ? and " + person + " in (" + String.join(",", Collections.nCopies(people.size(), "?")) + ")"
                + " and " + date + " regexp '^[12][0-9]{3}-' and not (" + window(date) + ") group by " + person)) {
            int i = 1;
            stmt.setInt(i++, groupId);
            for (String p : people) stmt.setString(i++, p);
            try (ResultSet r = stmt.executeQuery()) {
                while (r.next()) found.merge(personKey(r.getString(1)), new int[] {r.getInt(2), r.getInt(3)}, (a, b) -> new int[] {a[0] + b[0], a[1] + b[1]});
            }
        }
        for (Row row : rows) {
            int[] n = collectors != DETERMINED.equals(row.field) && row.person() != null ? found.get(personKey(row.person())) : null;
            if (n == null) continue;
            row.others = n[0];
            row.near = n[1];
        }
    }

    /** The database compares names without regard to capitals and accents: so do the counts. */
    private static String personKey(String person) {
        return java.text.Normalizer.normalize(person, java.text.Normalizer.Form.NFD).replaceAll("\\p{M}", "").trim().toLowerCase(Locale.ROOT);
    }

    /** The year of a stored date, 0 for none. Only years are compared: a year alone in the file is stored as 1 January. */
    private static int yearOf(String date) {
        return date != null && date.matches("[12]\\d{3}-.*") ? Integer.parseInt(date.substring(0, 4)) : 0;
    }

    /**
     * How likely the date is wrong, and why, in words for the curator. First the specimen's own other dates, then the
     * other dates of its collector (for a determination, its determiner) in the same uploads. It only sorts the sheet.
     */
    public static void judge(Row r) {
        int year = yearOf(r.date), start = yearOf(r.start), end = yearOf(r.end), determined = yearOf(r.determined);
        if (DETERMINED.equals(r.field) && start > year) {
            set(r, DOES_NOT_FIT, "Determined before it was collected (" + r.start + ").");
        } else if (!DETERMINED.equals(r.field) && determined > 0 && determined < year) {
            set(r, DOES_NOT_FIT, "Determined before it was collected (" + r.determined + ").");
        } else if (END.equals(r.field) && start > year) {
            set(r, DOES_NOT_FIT, "The collecting ends before it starts (" + r.start + ").");
        } else if (START.equals(r.field) && end > 0 && end < year) {
            set(r, DOES_NOT_FIT, "The collecting ends before it starts (" + r.end + ").");
        } else if (START.equals(r.field) && end > year + 1) {
            set(r, DOES_NOT_FIT, "The collecting runs from " + year + " to " + r.end + ".");
        } else if (END.equals(r.field) && start > 0 && start < year - 1) {
            set(r, DOES_NOT_FIT, "The collecting runs from " + r.start + " to " + year + ".");
        } else if (r.near > 0) {
            set(r, MAY_BE_RIGHT, who(r) + dates(r.near) + " from " + NEAR_FROM + " to " + NEAR_TO + ".");
        } else if (r.others > 0) {
            set(r, PROBABLY_WRONG, who(r) + dates(r.others) + " in these uploads, none from " + NEAR_FROM + " to " + NEAR_TO + ".");
        } else {
            set(r, NOT_KNOWN, "Nothing else here shows whether it is right.");
        }
    }

    private static void set(Row r, int likelihood, String reason) {
        r.likelihood = likelihood;
        r.reason = reason;
    }

    private static String who(Row r) { return (DETERMINED.equals(r.field) ? "Determined by " : "Collected by ") + r.person() + ": "; }

    private static String dates(int n) { return String.format(Locale.US, "%,d", n) + (n == 1 ? " other date" : " other dates"); }

    // ---------------------------------------------------------------- the marks

    /** The rows of the group these keys (Row.key) name: a date that is not listed now, or not the group's, is left out. */
    private List<Row> chosen(int groupId, Collection<String> keys) throws SQLException {
        List<Row> chosen = new ArrayList<>();
        if (groupId <= 0 || keys == null || keys.isEmpty()) return chosen;
        Set<String> asked = new HashSet<>(keys);
        for (Row row : rows(groupId)) if (asked.contains(row.key())) chosen.add(row);
        return chosen;
    }

    /** Marks dates of the group "Checked, right"; returns how many were open and are marked now. */
    public int mark(int groupId, Collection<String> keys, String who) throws SQLException {
        int n = 0;
        List<Row> chosen = chosen(groupId, keys);
        if (chosen.isEmpty()) return 0;
        ensureSchema();
        try (PreparedStatement stmt = connection.prepareStatement("replace into " + TABLE + " (code, field, date_value, checked_by, checked_on) values (?, ?, ?, ?, now())")) {
            for (Row row : chosen) {
                if (row.checkedBy != null) continue;
                stmt.setString(1, row.code.toLowerCase(Locale.ROOT));
                stmt.setString(2, row.field);
                stmt.setString(3, row.date);
                stmt.setString(4, who == null ? "" : who.substring(0, Math.min(60, who.length())));
                stmt.addBatch();
                n++;
            }
            if (n > 0) stmt.executeBatch();
        }
        return n;
    }

    /** Takes marks of the group back: the dates are listed again. Returns how many. */
    public int takeBack(int groupId, Collection<String> keys) throws SQLException {
        int n = 0;
        if (!LicenseUpdateDb.tableExists(connection, TABLE)) return 0;
        try (PreparedStatement stmt = connection.prepareStatement("delete from " + TABLE + " where code = ? and field = ? and date_value = ?")) {
            for (Row row : chosen(groupId, keys)) {
                stmt.setString(1, row.code.toLowerCase(Locale.ROOT));
                stmt.setString(2, row.field);
                stmt.setString(3, row.date);
                n += stmt.executeUpdate();
            }
        }
        return n;
    }
}
