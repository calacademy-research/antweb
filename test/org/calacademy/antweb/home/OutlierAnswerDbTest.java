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
 * Fisher, proposal of 2026-12-11: each upload group answers for its own specimens, three answers; 2026-12-17: one
 * answer for a species at a place covers all its specimens there). An answer must survive the weekly recount and a
 * re-upload. On the numbers fixture (NumbersTestDb, CI: MySQL 8.4).
 */
public class OutlierAnswerDbTest extends TestCase {

    private static final String OCC = "myrmicinaeaphaenogaster occidentalis";
    private static final String FULVA = "myrmicinaeaphaenogaster fulva";
    private static final String FLORIDA = "25.76000,-80.68000";
    private static final String TEXAS = "30.30000,-97.70000";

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

    private void outlier(String code, String name, String place, int group) throws Exception {
        exec(connection, "insert into " + OutlierDb.TABLE + " (code, taxon_name, reason, km, nearest_code, group_id, computed, place)"
            + " values ('" + code + "', '" + name + "', 'far', 3000, 'near1', " + group + ", now(), '" + place + "')");
    }

    public void testTheTableIsCreatedOnceAndASecondCallChangesNothing() throws Exception {
        assertTrue(db.tableExists());
        db.ensureSchema();
        assertTrue(db.tableExists());
    }

    /** The table as part 1 described it (key code), which may have been made by hand from its SQL file. */
    private void oldShape() throws Exception {
        exec(connection, "drop table if exists " + OutlierAnswerDb.TABLE);
        exec(connection, "create table " + OutlierAnswerDb.TABLE + " (code varchar(128) not null, taxon_name varchar(128) not null,"
            + " answer varchar(10) not null, note varchar(500) null, login_id int not null default 0, answered datetime not null,"
            + " primary key (code))");
    }

    /** An empty table in the old shape is made anew in today's shape at the first answer. */
    public void testAnEmptyTableInTheOldShapeIsConverted() throws Exception {
        oldShape();
        assertTrue(db.oldShape());
        assertFalse("reads take an old table as no answers", db.usable());
        assertNull(db.get(OCC, FLORIDA));
        assertFalse(db.delete(OCC, FLORIDA));
        assertEquals(OutlierAnswerDb.ALL_OPEN_FROM, db.openFrom());
        assertTrue("a read converts nothing", db.oldShape());
        db.save(OCC, FLORIDA, OutlierAnswerDb.CORRECT, null, 7);
        assertFalse(db.oldShape());
        assertTrue(db.usable());
        assertEquals(OutlierAnswerDb.CORRECT, db.get(OCC, FLORIDA).answer);
        assertEquals(1, count("select count(*) from information_schema.columns where table_schema = database() and table_name = '"
            + OutlierAnswerDb.TABLE + "' and column_name = 'place'"));
    }

    /** An old table that holds rows is left alone: nothing is dropped, nothing is saved, and no read fails. */
    public void testATableInTheOldShapeWithRowsIsLeftAlone() throws Exception {
        oldShape();
        exec(connection, "insert into " + OutlierAnswerDb.TABLE + " (code, taxon_name, answer, answered) values ('c1', '" + OCC + "', 'wrong', now())");
        outlier("c1", OCC, FLORIDA, 1);
        db.ensureSchema();
        assertTrue(db.oldShape());
        assertFalse(db.usable());
        assertEquals("the row is kept", 1, count("select count(*) from " + OutlierAnswerDb.TABLE + " where code = 'c1'"));
        assertNull(db.get(OCC, FLORIDA));
        assertFalse(db.delete(OCC, FLORIDA));
        assertEquals("every proposal counts as open", 1, db.open());
        assertEquals(1, db.openPlaces());
        assertEquals(1, db.openByGroup().size());
        try {
            db.save(OCC, FLORIDA, OutlierAnswerDb.CORRECT, null, 7);
            fail("an answer was saved into a table of the old shape");
        } catch (java.sql.SQLException expected) {
            assertTrue(expected.getMessage(), expected.getMessage().contains("old shape"));
        }
        assertEquals(1, count("select count(*) from " + OutlierAnswerDb.TABLE));
    }

    public void testOnlyTheThreeAnswersAreStored() throws Exception {
        assertTrue(OutlierAnswerDb.isAnswer(OutlierAnswerDb.CORRECT));
        assertTrue(OutlierAnswerDb.isAnswer(OutlierAnswerDb.WRONG));
        assertTrue(OutlierAnswerDb.isAnswer(OutlierAnswerDb.UNSURE));
        assertFalse(OutlierAnswerDb.isAnswer("maybe"));
        assertFalse(OutlierAnswerDb.isAnswer(null));
        try {
            db.save(OCC, FLORIDA, "maybe", null, 7);
            fail("an answer that is not one of the three was stored");
        } catch (IllegalArgumentException expected) {
            assertNull(db.get(OCC, FLORIDA));
        }
    }

    public void testAnAnswerIsStoredWithWhoAndWhenAndASecondAnswerReplacesIt() throws Exception {
        db.save(OCC, FLORIDA, OutlierAnswerDb.UNSURE, "label hard to read", 7);
        OutlierAnswerDb.Answer a = db.get(OCC, FLORIDA);
        assertEquals(OutlierAnswerDb.UNSURE, a.answer);
        assertEquals(OCC, a.taxonName);
        assertEquals(FLORIDA, a.place);
        assertEquals("label hard to read", a.note);
        assertEquals(7, a.loginId);
        assertNotNull(a.answered);

        db.save(OCC, FLORIDA, OutlierAnswerDb.CORRECT, null, 9);
        a = db.get(OCC, FLORIDA);
        assertEquals(OutlierAnswerDb.CORRECT, a.answer);
        assertNull(a.note);
        assertEquals(9, a.loginId);
        assertEquals("one row for one species at one place", 1, count("select count(*) from " + OutlierAnswerDb.TABLE));
        assertNull("another place of the species is not answered", db.get(OCC, TEXAS));
    }

    public void testALongNoteIsCutAndQuotesAreStoredAsText() throws Exception {
        StringBuilder longNote = new StringBuilder("it's \"so\"; drop table x -- ");
        while (longNote.length() < 700) longNote.append('x');
        db.save(OCC, "none:c\u00f4te d'ivoire", OutlierAnswerDb.WRONG, longNote.toString(), 7);
        OutlierAnswerDb.Answer a = db.get(OCC, "none:c\u00f4te d'ivoire");
        assertEquals(OutlierAnswerDb.NOTE_MAX, a.note.length());
        assertTrue(a.note.startsWith("it's \"so\"; drop table x -- "));
    }

    /** The cut is on a whole character: a note whose 500th char is the first half of an emoji loses the emoji. */
    public void testALongNoteIsNotCutInsideACharacter() throws Exception {
        StringBuilder note = new StringBuilder();
        while (note.length() < OutlierAnswerDb.NOTE_MAX - 1) note.append('x');
        note.append("\uD83D\uDC1C and more");                  // an ant: chars 500 and 501
        assertEquals(note.substring(0, OutlierAnswerDb.NOTE_MAX - 1), OutlierAnswerDb.cut(note.toString()));
        assertEquals("a note that fits is kept", "ok \uD83D\uDC1C", OutlierAnswerDb.cut(" ok \uD83D\uDC1C "));
        assertNull(OutlierAnswerDb.cut("   "));
        assertNull(OutlierAnswerDb.cut(null));
        db.save(OCC, FLORIDA, OutlierAnswerDb.UNSURE, note.toString(), 7);
        String stored = db.get(OCC, FLORIDA).note;
        assertEquals(OutlierAnswerDb.NOTE_MAX - 1, stored.length());
        assertEquals('x', stored.charAt(stored.length() - 1));
    }

    /**
     * Counting what is open creates nothing (review of 2026-12-17: a page that only reads ran CREATE TABLE): without
     * the answer table every proposal is open, and the table is still missing afterwards. Only save() creates it.
     */
    public void testCountingWhatIsOpenCreatesNoTable() throws Exception {
        exec(connection, "drop table " + OutlierAnswerDb.TABLE);
        outlier("c1", OCC, FLORIDA, 1);
        outlier("c2", OCC, FLORIDA, 1);
        outlier("c3", OCC, TEXAS, 2);
        assertEquals(3, db.open());
        assertEquals(2, db.openPlaces());
        Map<Integer, Integer> open = db.openByGroup();
        assertEquals(Integer.valueOf(2), open.get(1));
        assertEquals(Integer.valueOf(1), open.get(2));
        assertNull(db.get(OCC, FLORIDA));
        assertFalse("reading created the answer table", db.tableExists());
        db.save(OCC, FLORIDA, OutlierAnswerDb.CORRECT, null, 7);
        assertTrue("the first answer creates it", db.tableExists());
        assertEquals(1, db.open());
    }

    /**
     * One answer covers every specimen of the species at the place, also one uploaded later; the recount replaces
     * every row of distribution_outlier, and the answers, in their own table, stay.
     */
    public void testOneAnswerCoversEverySpecimenOfThePlaceAndSurvivesTheRecount() throws Exception {
        outlier("c1", OCC, FLORIDA, 1);
        outlier("c2", OCC, FLORIDA, 1);
        outlier("c3", OCC, TEXAS, 2);
        assertEquals("three specimens", 3, db.open());
        assertEquals("at two places", 2, db.openPlaces());
        db.save(OCC, FLORIDA, OutlierAnswerDb.CORRECT, null, 7);
        assertEquals(1, db.open());
        assertEquals(1, db.openPlaces());

        exec(connection, "delete from " + OutlierDb.TABLE);            // the recount, with a specimen uploaded since
        outlier("c1", OCC, FLORIDA, 1);
        outlier("c2", OCC, FLORIDA, 1);
        outlier("c9", OCC, FLORIDA, 1);
        outlier("c3", OCC, TEXAS, 2);

        assertEquals(OutlierAnswerDb.CORRECT, db.get(OCC, FLORIDA).answer);
        Map<Integer, Integer> open = db.openByGroup();
        assertNull("Florida is answered, also for the new specimen", open.get(1));
        assertEquals(Integer.valueOf(1), open.get(2));
        assertEquals(1, db.open());
    }

    /** "Not sure" is an answer that leaves the place on the list: it is looked at, not settled. */
    public void testNotSureLeavesThePlaceOpen() throws Exception {
        outlier("c1", OCC, FLORIDA, 1);
        db.save(OCC, FLORIDA, OutlierAnswerDb.UNSURE, null, 7);
        assertEquals(1, db.open());
        db.save(OCC, FLORIDA, OutlierAnswerDb.WRONG, null, 7);
        assertEquals(0, db.open());
    }

    /** "Correct record" was said of that species at the place: a specimen there identified as another species is asked again. */
    public void testAnAnswerForOneSpeciesDoesNotAnswerAnotherSpeciesAtThePlace() throws Exception {
        outlier("c1", FULVA, FLORIDA, 1);
        db.save(OCC, FLORIDA, OutlierAnswerDb.CORRECT, null, 7);
        assertEquals("answered for occidentalis, proposed as fulva: open", 1, db.open());
        db.save(FULVA, FLORIDA, OutlierAnswerDb.CORRECT, null, 7);
        assertEquals(0, db.open());
    }

    public void testNothingIsOpenWhenNothingIsProposedAndTheTablesMayBeMissing() throws Exception {
        assertEquals(0, db.open());
        assertEquals(0, db.openPlaces());
        assertTrue(db.openByGroup().isEmpty());
        exec(connection, "drop table " + OutlierDb.TABLE);
        assertEquals("no outlier table yet: nothing open, no error", 0, db.open());
        assertEquals(0, db.openPlaces());
        assertTrue(db.openByGroup().isEmpty());
    }
}
