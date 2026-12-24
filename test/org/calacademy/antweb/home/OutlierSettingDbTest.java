package test.org.calacademy.antweb.home;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import junit.framework.TestCase;

import org.calacademy.antweb.home.OutlierAnswerDb;
import org.calacademy.antweb.home.OutlierDb;
import org.calacademy.antweb.home.OutlierReviewDb;
import org.calacademy.antweb.home.OutlierReviewDb.Filter;
import org.calacademy.antweb.home.OutlierReviewDb.Row;
import org.calacademy.antweb.home.OutlierSettingDb;

import test.org.calacademy.antweb.util.NumbersTestDb;

import static test.org.calacademy.antweb.util.NumbersTestDb.exec;

/**
 * The shown limit of "Possible distribution outliers" as a setting (OutlierSettingDb, table outlier_setting; since
 * 2026-12-22): without the table the constant holds and a read creates nothing; a saved limit is read back with who
 * and when; the list, its counts, the places held back and the filters' values follow the limit. On the numbers
 * fixture (NumbersTestDb, CI: MySQL 8.4).
 */
public class OutlierSettingDbTest extends TestCase {

    private static final String FULVA = "myrmicinaeaphaenogaster fulva";
    private static final String MEXICO = "19.40000,-99.10000";
    private static final String KANSAS = "39.00000,-98.00000";
    private static final String UTAH = "39.30000,-111.60000";

    private Connection connection;
    private OutlierSettingDb settings;

    private void outlier(String code, String place, int km, String country) throws Exception {
        exec(connection, "insert into " + OutlierDb.TABLE + " (code, taxon_name, reason, km, nearest_code, group_id, computed, place,"
            + " latitude, longitude, country, bioregion) values ('" + code + "', '" + FULVA + "', 'far', " + km + ", 'near1', 1, now(), '"
            + place + "', 1, 1, '" + country + "', 'Nearctic')");
    }

    protected void setUp() throws Exception {
        connection = NumbersTestDb.connect();
        NumbersTestDb.fill(connection);
        exec(connection, "drop table if exists " + OutlierSettingDb.TABLE);
        exec(connection, "drop table if exists " + OutlierAnswerDb.TABLE);
        exec(connection, "drop table if exists " + OutlierDb.TABLE);
        new OutlierDb(connection).ensureSchema();
        settings = new OutlierSettingDb(connection);
        outlier("s1", MEXICO, 1200, "Mexico");
        outlier("s2", KANSAS, 700, "United States");
        outlier("s3", UTAH, 550, "Canada");
    }

    protected void tearDown() throws Exception {
        if (connection != null) {
            exec(connection, "drop table if exists " + OutlierSettingDb.TABLE);
            exec(connection, "drop table if exists " + OutlierAnswerDb.TABLE);
            exec(connection, "drop table if exists " + OutlierDb.TABLE);
            connection.close();
        }
    }

    private String one(String sql) throws Exception {
        try (Statement stmt = connection.createStatement(); ResultSet r = stmt.executeQuery(sql)) {
            return r.next() ? r.getString(1) : null;
        }
    }

    private static List<String> places(List<Row> rows) {
        List<String> places = new ArrayList<>();
        for (Row r : rows) places.add(r.place);
        return places;
    }

    public void testWithoutTheTableTheConstantHoldsAndAReadCreatesNothing() throws Exception {
        assertFalse(settings.tableExists());
        assertNull(settings.get(OutlierSettingDb.SHOWN_KM));
        assertEquals(OutlierReviewDb.SHOWN_KM, settings.shownKm());
        assertFalse("a read creates no table", settings.tableExists());
    }

    public void testASavedLimitIsReadBackWithWhoAndWhen() throws Exception {
        settings.set(OutlierSettingDb.SHOWN_KM, "700", "Ana (id 7)");
        assertTrue(settings.tableExists());
        assertEquals("700", settings.get(OutlierSettingDb.SHOWN_KM));
        assertEquals(700, settings.shownKm());
        assertEquals("Ana (id 7)", one("select changed_by from " + OutlierSettingDb.TABLE + " where name = 'shown_km'"));
        assertNotNull(one("select changed_at from " + OutlierSettingDb.TABLE + " where name = 'shown_km'"));
        settings.set(OutlierSettingDb.SHOWN_KM, "600", "Ben (id 8)");
        assertEquals("one row for a setting: the last value", "1", one("select count(*) from " + OutlierSettingDb.TABLE));
        assertEquals(600, settings.shownKm());
        assertEquals("Ben (id 8)", one("select changed_by from " + OutlierSettingDb.TABLE));
        exec(connection, "update " + OutlierSettingDb.TABLE + " set value = '5'");
        assertEquals("a stored value out of bounds is not used", OutlierReviewDb.SHOWN_KM, settings.shownKm());
        settings.ensureSchema();
        assertEquals("a second call changes nothing", "1", one("select count(*) from " + OutlierSettingDb.TABLE));
    }

    public void testTheListFollowsTheLimit() throws Exception {
        OutlierReviewDb db = new OutlierReviewDb(connection, settings.shownKm());
        assertEquals(Arrays.asList(MEXICO), places(db.rows(new Filter(), 0)));
        assertEquals(2, db.heldBack(0));
        assertEquals(Arrays.asList("Mexico"), db.options(0, db.mainBioregions()).countries);

        settings.set(OutlierSettingDb.SHOWN_KM, "700", "Ana (id 7)");
        db = new OutlierReviewDb(connection, settings.shownKm());
        assertEquals("a record at the limit is listed", Arrays.asList(MEXICO, KANSAS), places(db.rows(new Filter(), 0)));
        assertEquals(2, db.counts(new Filter()).places);
        assertEquals(1, db.heldBack(0));
        assertEquals(Integer.valueOf(2), db.openByGroup().get(1));
        assertEquals(Arrays.asList("Mexico", "United States"), db.options(0, db.mainBioregions()).countries);
        Filter far = new Filter();
        far.minKm = 1000;
        assertEquals("a distance above the limit still filters", Arrays.asList(MEXICO), places(db.rows(far, 0)));

        settings.set(OutlierSettingDb.SHOWN_KM, "500", "Ana (id 7)");
        db = new OutlierReviewDb(connection, settings.shownKm());
        assertEquals(3, db.rows(new Filter(), 0).size());
        assertEquals(0, db.heldBack(0));
    }
}
