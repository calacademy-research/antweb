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
 * The application creates the table when it is missing (ensureSchema). Record and undo:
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

    /** Creates the table when missing (only then: CREATE TABLE commits the caller's transaction), in taxon_name's collation. */
    public void ensureSchema() throws SQLException {
        if (tableExists()) return;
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
     * Stores the answer for the species at the place, replacing an earlier one.
     * @param place the place as distribution_outlier.place has it (OutlierDb.placeKey)
     * @throws IllegalArgumentException when the answer is not one of the three; nothing is stored
     */
    public void save(String taxonName, String place, String answer, String note, int loginId) throws SQLException {
        if (!isAnswer(answer)) throw new IllegalArgumentException("not an answer: " + answer);
        if (taxonName == null || taxonName.isEmpty() || place == null || place.isEmpty()) throw new IllegalArgumentException("no place");
        if (note != null) {
            note = note.trim();
            if (note.isEmpty()) note = null;
            else if (note.length() > NOTE_MAX) note = note.substring(0, NOTE_MAX);
        }
        ensureSchema();
        try (PreparedStatement stmt = connection.prepareStatement("insert into " + TABLE
                + " (taxon_name, place, answer, note, login_id, answered) values (?, ?, ?, ?, ?, now())"
                + " on duplicate key update answer = values(answer), note = values(note),"
                + " login_id = values(login_id), answered = values(answered)")) {
            stmt.setString(1, taxonName);
            stmt.setString(2, place);
            stmt.setString(3, answer);
            stmt.setString(4, note);
            stmt.setInt(5, loginId);
            stmt.executeUpdate();
        }
    }

    /** The last answer for the species at the place, or null. */
    public Answer get(String taxonName, String place) throws SQLException {
        if (!tableExists()) return null;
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

    /** A proposal whose species and place have no answer, or "not sure" (aliases o and a). */
    public static final String OPEN_FROM = " from " + OutlierDb.TABLE + " o left join " + TABLE
        + " a on a.taxon_name = o.taxon_name and a.place = o.place where (a.answer is null or a.answer = '" + UNSURE + "')";

    private boolean ready() throws SQLException {
        if (!LicenseUpdateDb.tableExists(connection, OutlierDb.TABLE)) return false;
        try (Statement stmt = connection.createStatement(); ResultSet r = stmt.executeQuery("select count(*) from information_schema.columns"
                + " where table_schema = database() and table_name = '" + OutlierDb.TABLE + "' and column_name = 'place'")) {
            if (!r.next() || r.getInt(1) == 0) return false;      // the table of 2026-12-16: not counted again yet
        }
        ensureSchema();
        return true;
    }

    /** How many places (a species at a place) are open. */
    public int openPlaces() throws SQLException {
        if (!ready()) return 0;
        try (Statement stmt = connection.createStatement();
             ResultSet r = stmt.executeQuery("select count(*) from (select distinct o.taxon_name, o.place" + OPEN_FROM + ") p")) {
            r.next();
            return r.getInt(1);
        }
    }

    /** How many proposed specimens are open. 0 when nothing was counted yet. */
    public int open() throws SQLException {
        if (!ready()) return 0;
        try (Statement stmt = connection.createStatement(); ResultSet r = stmt.executeQuery("select count(*)" + OPEN_FROM)) {
            r.next();
            return r.getInt(1);
        }
    }

    /** The same by upload group (distribution_outlier.group_id), the group with most first. */
    public Map<Integer, Integer> openByGroup() throws SQLException {
        Map<Integer, Integer> open = new LinkedHashMap<>();
        if (!ready()) return open;
        try (Statement stmt = connection.createStatement(); ResultSet r = stmt.executeQuery(
                "select o.group_id, count(*) n" + OPEN_FROM + " group by o.group_id order by n desc, o.group_id")) {
            while (r.next()) open.put(r.getInt(1), r.getInt(2));
        }
        return open;
    }
}
