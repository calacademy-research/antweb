package test.org.calacademy.antweb.upload;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.List;
import java.util.Map;
import java.util.Set;

import junit.framework.TestCase;

import org.calacademy.antweb.upload.AntwebUpload;
import org.calacademy.antweb.upload.CheckedDates;
import test.org.calacademy.antweb.util.NumbersTestDb;

import static test.org.calacademy.antweb.util.NumbersTestDb.exec;

/**
 * "Checked, right" for a date of 1905 (Brian Fisher, 2026-12-29, D-742): the upload report lists a date until a
 * curator confirms it, and again when the date itself changes. CI: MySQL 8.4 (NumbersTestDb.connect).
 */
public class CheckedDatesDbTest extends TestCase {

    private Connection connection;

    protected void setUp() throws Exception {
        connection = NumbersTestDb.connect();
        exec(connection, "drop table if exists " + CheckedDates.TABLE);
        exec(connection, "drop table if exists specimen");
        exec(connection, "create table specimen (code varchar(64) not null primary key, taxon_name varchar(128), access_group int, country varchar(100),"
            + " adm1 varchar(100), collectedby varchar(200), determinedby varchar(200), datecollectedstart varchar(20), datecollectedstartstr varchar(60),"
            + " datecollectedend varchar(20), datecollectedendstr varchar(60), datedetermined varchar(20), datedeterminedstr varchar(60)) engine=InnoDB default charset=utf8mb4");
        // a1: determined in 1905, collected in 1969; a2: Forel collected in 1903 too; a3: Ward's other dates are all later;
        // a4: nothing to compare with; a5: "May 1905" has no day; a6: 1 December is no year; b1: another group
        row("a1", 1, null, "Brown", "1969-08-01", "1969-08-01", "1905-05-22", "22 May 1905");
        row("a2", 1, "Forel", null, "1905-04-23", "1905-04-23", null, null);
        row("a2x", 1, "Forel", null, "1903-02-01", "1903-02-01", null, null);
        row("a3", 1, "Ward", null, "1905-06-07", "6/7/1905", null, null);
        row("a3x", 1, "Ward", null, "1984-02-01", "1984-02-01", null, null);
        row("a4", 1, "Nobody", null, "1905-06-08", "1905-06-08", null, null);
        row("a5", 1, "Forel", null, "1905-05-01", "May 1905", null, null);
        row("a6", 1, "Forel", null, "1905-12-01", "1905-12-01", null, null);
        row("b1", 2, "Mann", null, "1905-06-08", "1905-06-08", null, null);
    }

    protected void tearDown() throws Exception {
        exec(connection, "drop table if exists " + CheckedDates.TABLE);
        exec(connection, "drop table if exists specimen");
        connection.close();
    }

    private static String q(String s) { return s == null ? "null" : "'" + s + "'"; }

    private void row(String code, int group, String collector, String determiner, String start, String startStr, String det, String detStr) throws Exception {
        exec(connection, "insert into specimen (code, taxon_name, access_group, collectedby, determinedby, datecollectedstart, datecollectedstartstr,"
            + " datedetermined, datedeterminedstr) values (" + q(code) + ", 'myrmicinaepheidole a', " + group + ", " + q(collector) + ", " + q(determiner)
            + ", " + q(start) + ", " + q(startStr) + ", " + q(det) + ", " + q(detStr) + ")");
    }

    private int count(String sql) throws Exception {
        try (Statement s = connection.createStatement(); ResultSet r = s.executeQuery(sql)) {
            r.next();
            return r.getInt(1);
        }
    }

    private static String listed(Set<String> marks, String code, String iso) {
        return AntwebUpload.yearMadeADateRow(marks, code, CheckedDates.START, iso, iso);
    }

    public void testWithoutATableNothingIsMarkedAndEveryDateIsListed() throws Exception {
        CheckedDates db = new CheckedDates(connection);
        assertTrue(db.marks().isEmpty());
        assertNotNull(listed(db.marks(), "a2", "1905-04-23"));
        assertEquals("the page reads without the table too", 4, db.rows(1).size());
        assertEquals("reading makes no table", 0, count("select count(*) from information_schema.tables where table_schema = database() and table_name = '" + CheckedDates.TABLE + "'"));
    }

    public void testTheSheetHoldsTheListedDatesOfTheGroupTheLikeliestWrongFirst() throws Exception {
        List<CheckedDates.Row> rows = new CheckedDates(connection).rows(1);
        StringBuilder codes = new StringBuilder();
        for (CheckedDates.Row r : rows) codes.append(r.code).append(' ');
        assertEquals("a1 a3 a4 a2 ", codes.toString());
        assertEquals(CheckedDates.DETERMINED, rows.get(0).field);
        assertEquals("1969 as a day number is 22 May 1905", 1969, rows.get(0).year);
        assertEquals(CheckedDates.DOES_NOT_FIT, rows.get(0).likelihood);
        assertEquals(CheckedDates.PROBABLY_WRONG, rows.get(1).likelihood);
        assertEquals(CheckedDates.NOT_KNOWN, rows.get(2).likelihood);
        assertEquals(CheckedDates.MAY_BE_RIGHT, rows.get(3).likelihood);
        assertTrue(new CheckedDates(connection).rows(0).isEmpty());
        Map<Integer, Integer> groups = new CheckedDates(connection).countsByGroup();
        assertEquals("specimens with a listed date", Integer.valueOf(4), groups.get(1));
        assertEquals(Integer.valueOf(1), groups.get(2));
    }

    public void testACollectorWrittenWithAndWithoutAccentsKeepsTheCounts() throws Exception {
        row("m1", 3, "Müller", null, "1905-06-08", "1905-06-08", null, null);
        row("m2", 3, "Muller", null, "1984-02-01", "1984-02-01", null, null);
        row("m3", 3, "MÜLLER", null, "1984-02-01", "1984-02-01", null, null);
        assertEquals(2, new CheckedDates(connection).rows(3).get(0).others);
    }

    public void testAMarkedDateIsNotListedAgainUnlessTheDateChanges() throws Exception {
        CheckedDates db = new CheckedDates(connection);
        assertEquals(1, db.mark(1, List.of("a2|start|1905-04-23"), "michele"));
        Set<String> marks = db.marks();
        assertNull("marked: not listed", listed(marks, "a2", "1905-04-23"));
        assertNull("the code in capitals is the same specimen", listed(marks, "A2", "1905-04-23"));
        assertNotNull("another date of 1905: listed again", listed(marks, "a2", "1905-04-24"));
        assertNotNull("another specimen", listed(marks, "a4", "1905-04-23"));
        assertNotNull("another field of the specimen", AntwebUpload.yearMadeADateRow(marks, "a2", CheckedDates.END, "1905-04-23", "1905-04-23"));
        assertEquals("the group list counts what is open", Integer.valueOf(3), db.countsByGroup().get(1));
        CheckedDates.Row last = db.rows(1).get(3);
        assertEquals("a2", last.code);
        assertEquals("michele", last.checkedBy);
        exec(connection, "update specimen set datecollectedstart = '1905-04-24', datecollectedstartstr = '1905-04-24' where code = 'a2'");
        for (CheckedDates.Row r : db.rows(1)) assertNull("the date changed: open again", r.checkedBy);
        assertEquals(1, db.mark(1, List.of("a2|start|1905-04-24"), "michele"));
        assertEquals("one mark a date field", 1, count("select count(*) from " + CheckedDates.TABLE));
    }

    public void testOnlyAListedDateOfTheOwnGroupIsMarked() throws Exception {
        CheckedDates db = new CheckedDates(connection);
        assertEquals(0, db.mark(1, List.of("b1|start|1905-06-08", "a2|start|1905-04-30", "a2|end|1905-04-23", "a6|start|1905-12-01", "nonsense", ""), "michele"));
        assertEquals(0, db.mark(0, List.of("b1|start|1905-06-08"), "michele"));
        assertTrue(db.marks().isEmpty());
        assertEquals("the specimens are untouched", 9, count("select count(*) from specimen"));
        assertEquals("1905-04-23", new CheckedDates(connection).rows(1).get(3).date);
    }

    public void testAMarkIsTakenBackByItsOwnGroupOnly() throws Exception {
        CheckedDates db = new CheckedDates(connection);
        assertEquals("before the first mark there is nothing to take back", 0, db.takeBack(1, List.of("a2|start|1905-04-23")));
        db.mark(1, List.of("a2|start|1905-04-23", "a4|start|1905-06-08"), "michele");
        db.mark(2, List.of("b1|start|1905-06-08"), "michele");
        assertEquals("a group with every date marked can still be chosen", Integer.valueOf(0), db.countsByGroup().get(2));
        assertEquals(0, db.takeBack(2, List.of("a2|start|1905-04-23")));
        assertEquals(1, db.takeBack(1, List.of("a2|start|1905-04-23")));
        assertNotNull(listed(db.marks(), "a2", "1905-04-23"));
        assertNull(listed(db.marks(), "a4", "1905-06-08"));
    }
}
