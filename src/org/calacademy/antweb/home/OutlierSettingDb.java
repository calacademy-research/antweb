package org.calacademy.antweb.home;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

import org.calacademy.antweb.curate.OutlierRules;

/**
 * The settings of the species distribution outliers that an administrator changes on the page, without a deploy
 * (table outlier_setting: name, value, changed_by, changed_at; one row for a setting, the last value). The only
 * setting so far is the shown limit of the curators' page "Possible distribution outliers" (possibleOutliers.do,
 * curate/OutlierReviewAction): a far record is listed from this distance to the species' other records on (Brian
 * Fisher, 2026-12-17: "start with the extreme and over time work through them and lower the limit as we work down
 * the list"). The application had no table of settings to put it in (the table server holds two switches as columns).
 *
 * The limit is a whole number of km from MIN_KM (the rule's own floor, OutlierRules.MIN_SCALED_KM: nothing nearer is
 * ever proposed as far for a species with a known range) to MAX_KM. While the table or the row is missing, or the
 * stored value is no such number, the limit is the constant OutlierReviewDb.SHOWN_KM.
 *
 * The application creates the table when the first setting is saved (set calls ensureSchema; a read creates
 * nothing). Record and undo: db/upgrade/9.6.0/2026-12-22-outlier-setting.sql. Docs: docs/data-model.md.
 * Tests: test/.../home/OutlierSettingDbTest.java, test/.../curate/OutlierLimitTest.java.
 */
public class OutlierSettingDb {

    public static final String TABLE = "outlier_setting";

    /** The name of the shown limit's row. */
    public static final String SHOWN_KM = "shown_km";

    /** The limit is never below the rule's own floor. */
    public static final int MIN_KM = (int) OutlierRules.MIN_SCALED_KM;
    public static final int MAX_KM = 20000;

    public static final int NAME_MAX = 64;
    public static final int VALUE_MAX = 255;
    public static final int CHANGED_BY_MAX = 128;

    private final Connection connection;

    public OutlierSettingDb(Connection connection) {
        this.connection = connection;
    }

    /** A typed or stored limit: a whole number of km from MIN_KM to MAX_KM ("1,500" is 1500), else null. */
    public static Integer cleanLimit(String value) {
        if (value == null) return null;
        String digits = value.trim().replace(",", "");
        if (!digits.matches("[0-9]{1,6}")) return null;
        int km = Integer.parseInt(digits);
        return km >= MIN_KM && km <= MAX_KM ? Integer.valueOf(km) : null;
    }

    /** The limit of a stored value; the constant when nothing is stored or the value is no limit. */
    public static int limit(String stored) {
        Integer km = cleanLimit(stored);
        return km == null ? OutlierReviewDb.SHOWN_KM : km;
    }

    public static String createTable(String charset, String collation) {
        return "CREATE TABLE IF NOT EXISTS " + TABLE + " ("
            + " name varchar(" + NAME_MAX + ") NOT NULL,"
            + " value varchar(" + VALUE_MAX + ") NOT NULL,"
            + " changed_by varchar(" + CHANGED_BY_MAX + ") NULL,"
            + " changed_at datetime NOT NULL,"
            + " PRIMARY KEY (name)"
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

    /** The stored value of a setting; null while the table or the row is missing (no table is made). */
    public String get(String name) throws SQLException {
        if (name == null || !tableExists()) return null;
        try (PreparedStatement stmt = connection.prepareStatement("select value from " + TABLE + " where name = ?")) {
            stmt.setString(1, name);
            try (ResultSet r = stmt.executeQuery()) {
                return r.next() ? r.getString(1) : null;
            }
        }
    }

    private static String cut(String s, int max) {
        return s == null || s.length() <= max ? s : s.substring(0, max);
    }

    /**
     * Stores the value of a setting, replacing an earlier one, with who changed it and when.
     * @param changedBy who, as the admin log names a login ("Ana (id 7)")
     */
    public void set(String name, String value, String changedBy) throws SQLException {
        if (name == null || name.isEmpty() || name.length() > NAME_MAX || value == null || value.length() > VALUE_MAX) {
            throw new IllegalArgumentException("not a setting: " + name);
        }
        ensureSchema();
        // the row alias (MySQL 8.0.19 and later), not VALUES(), which is deprecated in this place
        try (PreparedStatement stmt = connection.prepareStatement("insert into " + TABLE
                + " (name, value, changed_by, changed_at) values (?, ?, ?, now()) as new"
                + " on duplicate key update value = new.value, changed_by = new.changed_by, changed_at = new.changed_at")) {
            stmt.setString(1, name);
            stmt.setString(2, value);
            stmt.setString(3, cut(changedBy, CHANGED_BY_MAX));
            stmt.executeUpdate();
        }
    }

    /** The shown limit of possibleOutliers.do in km: the stored one, else the constant. Reads only. */
    public int shownKm() throws SQLException {
        return limit(get(SHOWN_KM));
    }
}
