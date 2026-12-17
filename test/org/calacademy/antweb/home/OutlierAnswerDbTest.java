package test.org.calacademy.antweb.home;

import java.sql.Connection;
import java.util.Map;

import junit.framework.TestCase;

import org.calacademy.antweb.home.OutlierAnswerDb;
import org.calacademy.antweb.home.OutlierDb;

import test.org.calacademy.antweb.util.NumbersTestDb;

import static test.org.calacademy.antweb.util.NumbersTestDb.exec;

/**
 * The curators' answers to proposed distribution outliers (OutlierAnswerDb, table distribution_outlier_answer; Brian
 * Fisher, proposal of 2026-12-11: each upload group answers for its own specimens, three answers, and an answer must
 * survive the weekly recount and a re-upload). On the numbers fixture (NumbersTestDb, CI: MySQL 8.4).
 */
public class OutlierAnswerDbTest extends TestCase {

    private static final String OCC = "myrmicinaeaphaenogaster occidentalis";
    private static final String FULVA = "myrmicinaeaphaenogaster fulva";

    private Connection connection;
    private OutlierAnswerDb db;

    protected void setUp() throws Exception {
        connection = NumbersTestDb.connect();
        NumbersTestDb.fill(connection);
        exec(connection, "drop table if exists " + OutlierAnswerDb.TABLE);
        exec(connection, "drop table if exists " + OutlierDb.TABLE);
        db = new OutlierAnswerDb(connection);
        db.ensureSchema();
        new OutlierDb(connection).ensureSchema();
    }

    protected void tearDown() throws Exception {
        exec(connection, "drop table if exists " + OutlierAnswerDb.TABLE);
        exec(connection, "drop table if exists " + OutlierDb.TABLE);
        connection.close();
    }

    private int count(String sql) throws Exception {
        try (java.sql.Statement stmt = connection.createStatement(); java.sql.ResultSet r = stmt.executeQuery(sql)) {
            r.next();
            return r.getInt(1);
        }
    }

    private void outlier(String code, String name, int group) throws Exception {
        exec(connection, "insert into " + OutlierDb.TABLE + " (code, taxon_name, reason, km, nearest_code, group_id, computed)"
            + " values ('" + code + "', '" + name + "', 'far', 3000, 'near1', " + group + ", now())");
    }

    public void testTheTableIsCreatedOnceAndASecondCallChangesNothing() throws Exception {
        assertTrue(db.tableExists());
        db.ensureSchema();
        assertTrue(db.tableExists());
    }

    public void testOnlyTheThreeAnswersAreStored() throws Exception {
        assertTrue(OutlierAnswerDb.isAnswer(OutlierAnswerDb.CORRECT));
        assertTrue(OutlierAnswerDb.isAnswer(OutlierAnswerDb.WRONG));
        assertTrue(OutlierAnswerDb.isAnswer(OutlierAnswerDb.UNSURE));
        assertFalse(OutlierAnswerDb.isAnswer("maybe"));
        assertFalse(OutlierAnswerDb.isAnswer(null));
        try {
            db.save("c1", OCC, "maybe", null, 7);
            fail("an answer that is not one of the three was stored");
        } catch (IllegalArgumentException expected) {
            assertNull(db.get("c1"));
        }
    }

    public void testAnAnswerIsStoredWithWhoAndWhenAndASecondAnswerReplacesIt() throws Exception {
        db.save("c1", OCC, OutlierAnswerDb.UNSURE, "label hard to read", 7);
        OutlierAnswerDb.Answer a = db.get("c1");
        assertEquals(OutlierAnswerDb.UNSURE, a.answer);
        assertEquals(OCC, a.taxonName);
        assertEquals("label hard to read", a.note);
        assertEquals(7, a.loginId);
        assertNotNull(a.answered);

        db.save("c1", OCC, OutlierAnswerDb.CORRECT, null, 9);
        a = db.get("c1");
        assertEquals(OutlierAnswerDb.CORRECT, a.answer);
        assertNull(a.note);
        assertEquals(9, a.loginId);
        assertEquals("one row for one specimen", 1, count("select count(*) from " + OutlierAnswerDb.TABLE));
    }

    public void testALongNoteIsCutAndQuotesAreStoredAsText() throws Exception {
        StringBuilder longNote = new StringBuilder("it's \"so\"; drop table x -- ");
        while (longNote.length() < 700) longNote.append('x');
        db.save("c'1", OCC, OutlierAnswerDb.WRONG, longNote.toString(), 7);
        OutlierAnswerDb.Answer a = db.get("c'1");
        assertEquals(OutlierAnswerDb.NOTE_MAX, a.note.length());
        assertTrue(a.note.startsWith("it's \"so\"; drop table x -- "));
    }

    /** The recount replaces every row of distribution_outlier; the answers are in their own table and stay. */
    public void testAnswersSurviveTheRecountAndSayWhichOutliersAreStillOpen() throws Exception {
        outlier("c1", OCC, 1);
        outlier("c2", OCC, 1);
        outlier("c3", OCC, 2);
        db.save("c1", OCC, OutlierAnswerDb.CORRECT, null, 7);

        exec(connection, "delete from " + OutlierDb.TABLE);            // the recount
        outlier("c1", OCC, 1);
        outlier("c2", OCC, 1);
        outlier("c3", OCC, 2);

        assertEquals(OutlierAnswerDb.CORRECT, db.get("c1").answer);
        Map<Integer, Integer> open = db.openByGroup();
        assertEquals("c2 of group 1 is open, c1 is answered", Integer.valueOf(1), open.get(1));
        assertEquals(Integer.valueOf(1), open.get(2));
        assertEquals(2, db.open());
    }

    /** "Correct record" was said of the specimen under that name: identified as another species, it is asked again. */
    public void testAnAnswerGivenUnderAnotherNameDoesNotAnswerTheSpecimenUnderItsNewName() throws Exception {
        outlier("c1", FULVA, 1);
        db.save("c1", OCC, OutlierAnswerDb.CORRECT, null, 7);
        assertEquals("answered as occidentalis, now proposed as fulva: open again", 1, db.open());
        db.save("c1", FULVA, OutlierAnswerDb.CORRECT, null, 7);
        assertEquals(0, db.open());
    }

    public void testNothingIsOpenWhenNothingIsProposedAndTheTablesMayBeMissing() throws Exception {
        assertEquals(0, db.open());
        assertTrue(db.openByGroup().isEmpty());
        exec(connection, "drop table " + OutlierDb.TABLE);
        assertEquals("no outlier table yet: nothing open, no error", 0, db.open());
        assertTrue(db.openByGroup().isEmpty());
    }
}
