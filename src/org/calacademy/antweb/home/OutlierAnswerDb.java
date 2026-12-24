package org.calacademy.antweb.home;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The curators' answers to proposed distribution outliers (Brian Fisher, proposal of 2026-12-11,
 * https://claude.ai/artifact/W3xNigJ7QtYHFFfwE1NQ4F: each upload group answers for its own specimens, administrators
 * for any; three answers; 2026-12-17: one answer for a species at a place covers all its specimens there). Table
 * distribution_outlier_answer, one row for a species at a place (OutlierDb.placeKey): the last answer given.
 *
 * The answers are kept apart from distribution_outlier because OutlierDb.fill replaces every row there at each
 * recount, and because a specimen's row in specimen is replaced by each upload: an answer must survive both.
 *
 * An answer is for the species at the place: it covers every specimen of that species there, also one uploaded
 * later, and says nothing of a specimen there that is identified as another species. A proposal is open while its
 * species and place have no answer, or the answer "not sure" (open, openPlaces, openByGroup).
 *
 * The application creates the table when the first answer is saved (save calls ensureSchema; nothing that only reads
 * creates it: while it is missing every proposal is open). Record and undo:
 * db/upgrade/9.6.0/2026-12-17-distribution-outlier-answer.sql. Docs: docs/data-model.md.
 * Tests: test/.../home/OutlierAnswerDbTest.java.
 */
public class OutlierAnswerDb {

    public static final String TABLE = "distribution_outlier_answer";

    /** The record is right: the species was collected there. */
    public static final String CORRECT = "correct";
    /** The identification or the place is wrong. */
    public static final String WRONG = "wrong";
    /** Cannot say yet. */
    public static final String UNSURE = "unsure";

    public static final int NOTE_MAX = 500;

    private final Connection connection;

    public OutlierAnswerDb(Connection connection) {
        this.connection = connection;
    }

    public static boolean isAnswer(String answer) {
        return CORRECT.equals(answer) || WRONG.equals(answer) || UNSURE.equals(answer);
    }

    /** The last answer for one species at one place. */
    public static final class Answer {
        public final String taxonName, place, answer, note;
        public final int loginId;
        public final Timestamp answered;

        Answer(String taxonName, String place, String answer, String note, int loginId, Timestamp answered) {
            this.taxonName = taxonName; this.place = place; this.answer = answer; this.note = note; this.loginId = loginId;
            this.answered = answered;
        }
    }

    public static String createTable(String charset, String collation) {
        return "CREATE TABLE IF NOT EXISTS " + TABLE + " ("
            + " taxon_name varchar(128) NOT NULL,"
            + " place varchar(" + OutlierDb.PLACE_MAX + ") NOT NULL,"
            + " answer varchar(10) NOT NULL,"
            + " note varchar(" + NOTE_MAX + ") NULL,"
            + " login_id int NOT NULL DEFAULT 0,"
            + " answered datetime NOT NULL,"
            + " PRIMARY KEY (taxon_name, place)"
            + ") ENGINE=InnoDB" + PlaceGenusCurationDb.defaults(charset, collation);
    }

    public boolean tableExists() throws SQLException {
        return LicenseUpdateDb.tableExists(connection, TABLE);
    }

    /** The table exists in today's shape (key taxon_name, place). What every read asks. */
    public boolean usable() throws SQLException {
        return tableExists() && hasPlace();
    }

    /**
     * The table exists in the shape of part 1 (2026-12-16: key code, no place column; no code used it, but its SQL
     * file may have been run by hand). Reads take such a table as no answers: every proposal is open.
     */
    public boolean oldShape() throws SQLException {
        return tableExists() && !hasPlace();
    }

    /** An old-shape table that holds rows: nothing converts it, an administrator must look (the page says so). */
    public boolean oldShapeWithRows() throws SQLException {
        if (!oldShape()) return false;
        try (Statement stmt = connection.createStatement(); ResultSet r = stmt.executeQuery("select 1 from " + TABLE + " limit 1")) {
            return r.next();
        }
    }

    private boolean hasPlace() throws SQLException {
        try (Statement stmt = connection.createStatement(); ResultSet r = stmt.executeQuery("select count(*) from information_schema.columns"
                + " where table_schema = database() and table_name = '" + TABLE + "' and column_name = 'place'")) {
            return r.next() && r.getInt(1) > 0;
        }
    }

    /**
     * Creates the table when missing (only then: CREATE TABLE commits the caller's transaction), in taxon_name's
     * collation. A table in the old shape is dropped and made anew only when it is empty (as OutlierDb.ensureSchema
     * does for the candidates); one that holds rows is left as it is, and save then stores nothing.
     */
    public void ensureSchema() throws SQLException {
        if (tableExists()) {
            if (hasPlace() || oldShapeWithRows()) return;
            try (Statement stmt = connection.createStatement()) { stmt.executeUpdate("drop table " + TABLE); }
        }
        String charset = null;
        String collation = null;
        try (Statement stmt = connection.createStatement()) {
            try (ResultSet r = stmt.executeQuery("select character_set_name, collation_name from information_schema.columns"
                    + " where table_schema = database() and table_name = 'taxon' and column_name = 'taxon_name'")) {
                if (r.next()) { charset = r.getString(1); collation = r.getString(2); }
            }
            stmt.executeUpdate(createTable(charset, collation));
        }
    }

    /**
     * A note as it is stored: trimmed, null when empty, at most NOTE_MAX chars, cut on a whole character (a pair of
     * surrogates, an emoji for one, is not split: half of one is not a character the database can store).
     */
    public static String cut(String note) {
        if (note == null) return null;
        String t = note.trim();
        if (t.isEmpty()) return null;
        if (t.length() <= NOTE_MAX) return t;
        int end = NOTE_MAX;
        if (Character.isHighSurrogate(t.charAt(end - 1)) && Character.isLowSurrogate(t.charAt(end))) end--;
        return t.substring(0, end);
    }

    /**
     * Stores the answer for the species at the place, replacing an earlier one.
     * @param place the place as distribution_outlier.place has it (OutlierDb.placeKey)
     * @throws IllegalArgumentException when the answer is not one of the three; nothing is stored
     * @throws SQLException also when the table has the old shape and holds rows (oldShapeWithRows); nothing is stored
     */
    public void save(String taxonName, String place, String answer, String note, int loginId) throws SQLException {
        if (!isAnswer(answer)) throw new IllegalArgumentException("not an answer: " + answer);
        if (taxonName == null || taxonName.isEmpty() || place == null || place.isEmpty()) throw new IllegalArgumentException("no place");
        ensureSchema();
        if (oldShape()) throw new SQLException(TABLE + " has an old shape and holds rows: the answer was not saved");
        // the row alias (MySQL 8.0.19 and later), not VALUES(), which is deprecated in this place
        try (PreparedStatement stmt = connection.prepareStatement("insert into " + TABLE
                + " (taxon_name, place, answer, note, login_id, answered) values (?, ?, ?, ?, ?, now()) as new"
                + " on duplicate key update answer = new.answer, note = new.note,"
                + " login_id = new.login_id, answered = new.answered")) {
            stmt.setString(1, taxonName);
            stmt.setString(2, place);
            stmt.setString(3, answer);
            stmt.setString(4, cut(note));
            stmt.setInt(5, loginId);
            stmt.executeUpdate();
        }
    }

    /** The last answer for the species at the place, or null. */
    public Answer get(String taxonName, String place) throws SQLException {
        if (!usable()) return null;
        try (PreparedStatement stmt = connection.prepareStatement(
                "select taxon_name, place, answer, note, login_id, answered from " + TABLE + " where taxon_name = ? and place = ?")) {
            stmt.setString(1, taxonName);
            stmt.setString(2, place);
            try (ResultSet r = stmt.executeQuery()) {
                if (!r.next()) return null;
                return new Answer(r.getString(1), r.getString(2), r.getString(3), r.getString(4), r.getInt(5), r.getTimestamp(6));
            }
        }
    }

    /** Deletes the answer of the species at the place (Reopen). Returns whether there was one. No table is made. */
    public boolean delete(String taxonName, String place) throws SQLException {
        if (taxonName == null || place == null || !usable()) return false;
        try (PreparedStatement stmt = connection.prepareStatement("delete from " + TABLE + " where taxon_name = ? and place = ?")) {
            stmt.setString(1, taxonName);
            stmt.setString(2, place);
            return stmt.executeUpdate() > 0;
        }
    }

    /** A proposal whose species and place have no answer, or "not sure" (aliases o and a). Needs the answer table: openFrom(). */
    public static final String OPEN_FROM = " from " + OutlierDb.TABLE + " o left join " + TABLE
        + " a on a.taxon_name = o.taxon_name and a.place = o.place where (a.answer is null or a.answer = '" + UNSURE + "')";
    /** The same before the first answer, when there is no answer table: every proposal is open (alias o). */
    public static final String ALL_OPEN_FROM = " from " + OutlierDb.TABLE + " o where 1 = 1";

    /** OPEN_FROM, or ALL_OPEN_FROM while the answer table is missing or has the old shape. Reads only: a count creates no table. */
    public String openFrom() throws SQLException {
        return usable() ? OPEN_FROM : ALL_OPEN_FROM;
    }

    private boolean ready() throws SQLException {
        if (!LicenseUpdateDb.tableExists(connection, OutlierDb.TABLE)) return false;
        try (Statement stmt = connection.createStatement(); ResultSet r = stmt.executeQuery("select count(*) from information_schema.columns"
                + " where table_schema = database() and table_name = '" + OutlierDb.TABLE + "' and column_name = 'place'")) {
            if (!r.next() || r.getInt(1) == 0) return false;      // the table of 2026-12-16: not counted again yet
        }
        return true;
    }

    /** How many places (a species at a place) are open. */
    public int openPlaces() throws SQLException {
        if (!ready()) return 0;
        try (Statement stmt = connection.createStatement();
             ResultSet r = stmt.executeQuery("select count(*) from (select distinct o.taxon_name, o.place" + openFrom() + ") p")) {
            r.next();
            return r.getInt(1);
        }
    }

    /** How many proposed specimens are open. 0 when nothing was counted yet. */
    public int open() throws SQLException {
        if (!ready()) return 0;
        try (Statement stmt = connection.createStatement(); ResultSet r = stmt.executeQuery("select count(*)" + openFrom())) {
            r.next();
            return r.getInt(1);
        }
    }

    /** The same by upload group (distribution_outlier.group_id), the group with most first. */
    public Map<Integer, Integer> openByGroup() throws SQLException {
        Map<Integer, Integer> open = new LinkedHashMap<>();
        if (!ready()) return open;
        try (Statement stmt = connection.createStatement(); ResultSet r = stmt.executeQuery(
                "select o.group_id, count(*) n" + openFrom() + " group by o.group_id order by n desc, o.group_id")) {
            while (r.next()) open.put(r.getInt(1), r.getInt(2));
        }
        return open;
    }
}
