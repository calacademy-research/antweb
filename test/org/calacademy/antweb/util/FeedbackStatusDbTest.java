package test.org.calacademy.antweb.util;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.List;
import java.util.Map;

import junit.framework.TestCase;

import org.calacademy.antweb.util.Feedback;

import static test.org.calacademy.antweb.util.NumbersTestDb.exec;

/**
 * The status of a Feedback answer in the database (Brian Fisher, 2026-12-23): the four columns are added to a table
 * made before them, its rows read as New; a status is set with a note, who and when; the lists and counts of the
 * tabs; the count of the red badge. CI: MySQL 8.4 (NumbersTestDb.connect).
 */
public class FeedbackStatusDbTest extends TestCase {

    private Connection connection;

    protected void setUp() throws Exception {
        connection = NumbersTestDb.connect();
        exec(connection, "drop table if exists " + Feedback.TABLE);
        // the login table may be there from another test of the step (it is left as found, but for the two rows of this test)
        exec(connection, "create table if not exists login (id int not null primary key, name varchar(100), first_name varchar(100),"
            + " last_name varchar(100), email varchar(200))");
        exec(connection, "delete from login where id in (9023, 9024)");
        exec(connection, "insert into login (id, name, first_name, last_name, email) values (9023, 'jdoe', 'Jane', 'Doe', 'jane@example.org')");
        // the table as it was made from 2026-12-19 to 2026-12-22, with three answers
        exec(connection, "create table " + Feedback.TABLE + " (id int not null auto_increment primary key, created datetime not null,"
            + " verdict varchar(3) not null, comment varchar(2000) not null, email varchar(200) not null, page varchar(300) not null,"
            + " login_id int not null default 0, key (created)) engine=InnoDB default charset=utf8mb4");
        for (int i = 1; i <= 3; i++)
            exec(connection, "insert into " + Feedback.TABLE + " (created, verdict, comment, email, page, login_id) values"
                + " (now() - interval " + (10 - i) + " day, '" + (i == 2 ? "no" : "yes") + "', 'answer " + i + "', '', '/advancedSearch.do', " + (i == 1 ? 9023 : 0) + ")");
        Feedback.resetSchemaCheck();
        Feedback.forgetNewCount();
    }

    protected void tearDown() throws Exception {
        exec(connection, "drop table if exists " + Feedback.TABLE);
        exec(connection, "delete from login where id in (9023, 9024)");
        Feedback.resetSchemaCheck();
        Feedback.forgetNewCount();
        connection.close();
    }

    private int count(String sql) throws Exception {
        try (Statement s = connection.createStatement(); ResultSet r = s.executeQuery(sql)) {
            r.next();
            return r.getInt(1);
        }
    }

    public void testTheColumnsAreAddedToATableWithRowsAndTheRowsAreNew() throws Exception {
        assertEquals(0, count("select count(*) from information_schema.columns where table_schema = database() and table_name = 'feedback' and column_name like 'status%'"));
        Feedback.ensureSchema(connection);
        assertEquals(4, count("select count(*) from information_schema.columns where table_schema = database() and table_name = 'feedback' and column_name like 'status%'"));
        assertEquals(3, count("select count(*) from feedback where status = 'new' and status_note = '' and status_by = 0 and status_at is null"));
        assertEquals("answer 1", Feedback.list(connection, "open", 500).get(2).get("comment"));   // nothing lost
        // a second and third call change nothing (also when the check is made again)
        Feedback.ensureSchema(connection);
        Feedback.resetSchemaCheck();
        Feedback.ensureSchema(connection);
        assertEquals(4, count("select count(*) from information_schema.columns where table_schema = database() and table_name = 'feedback' and column_name like 'status%'"));
        assertEquals(3, Feedback.countNew(connection));
    }

    public void testANewTableHasTheColumnsAndANewAnswerIsNew() throws Exception {
        exec(connection, "drop table " + Feedback.TABLE);
        Feedback.resetSchemaCheck();
        Feedback.save(connection, new Feedback.Entry("yes", "fresh", "", "/advancedSearch.do"), 0);
        List<Map<String, String>> rows = Feedback.list(connection, "open", 500);
        assertEquals(1, rows.size());
        assertEquals("new", Feedback.statusOf(rows.get(0)));
        assertEquals(1, Feedback.countNew(connection));
    }

    public void testAStatusIsSetWithANoteWhoAndWhen() throws Exception {
        List<Map<String, String>> rows = Feedback.list(connection, "open", 500);
        assertEquals(3, rows.size());
        int id = Integer.parseInt(rows.get(0).get("id"));   // the newest first
        assertEquals("answer 3", rows.get(0).get("comment"));
        assertNull(Feedback.setStatus(connection, id, "done", "  Fixed in #514\n", 9023));
        Map<String, String> row = null;
        for (Map<String, String> r : Feedback.list(connection, "done", 500)) if (r.get("id").equals(String.valueOf(id))) row = r;
        assertNotNull(row);
        assertEquals("done", row.get("status"));
        assertEquals("Fixed in #514", row.get("status_note"));
        assertEquals("9023", row.get("status_by"));
        assertEquals("Jane Doe", row.get("status_by_name"));
        assertNotNull(row.get("status_at"));
        assertTrue(Feedback.statusLine(row), Feedback.statusLine(row).startsWith("by Jane Doe, 20"));
        assertEquals(2, Feedback.list(connection, "open", 500).size());
        // only what the buttons offer; an unknown answer or status changes nothing
        assertNotNull(Feedback.setStatus(connection, id, "noaction", "", 9023));
        assertNotNull(Feedback.setStatus(connection, id, "closed", "", 9023));
        assertNotNull(Feedback.setStatus(connection, 999999, "done", "", 9023));
        assertEquals(1, count("select count(*) from feedback where status = 'done'"));
        // reopened: New again, with who reopened it
        assertNull(Feedback.setStatus(connection, id, "new", "came back", 9024));
        assertEquals(3, Feedback.countNew(connection));
        assertEquals(1, count("select count(*) from feedback where id = " + id + " and status_by = 9024 and status_note = 'came back'"));
    }

    public void testTheTabsAndTheirCounts() throws Exception {
        List<Map<String, String>> rows = Feedback.list(connection, "all", 500);
        int a = Integer.parseInt(rows.get(0).get("id")), b = Integer.parseInt(rows.get(1).get("id"));
        assertNull(Feedback.setStatus(connection, a, "progress", "", 9023));
        assertNull(Feedback.setStatus(connection, b, "noaction", "junk", 9023));
        Map<String, Integer> counts = Feedback.counts(connection);
        assertEquals(Integer.valueOf(1), counts.get("new"));
        assertEquals(Integer.valueOf(1), counts.get("progress"));
        assertEquals(Integer.valueOf(0), counts.get("done"));
        assertEquals(Integer.valueOf(1), counts.get("noaction"));
        assertEquals(Integer.valueOf(2), counts.get("open"));
        assertEquals(Integer.valueOf(3), counts.get("all"));
        assertEquals(2, Feedback.list(connection, "open", 500).size());
        assertEquals(0, Feedback.list(connection, "done", 500).size());
        assertEquals(1, Feedback.list(connection, "noaction", 500).size());
        assertEquals(3, Feedback.list(connection, "all", 500).size());
        assertEquals(3, Feedback.list(connection, "x' or 1=1", 500).size() + 1);   // an unknown tab is Open
        // the digest's rows: what is open, the oldest first
        List<Map<String, String>> open = Feedback.open(connection, 200);
        assertEquals(2, open.size());
        assertEquals("answer 1", open.get(0).get("comment"));
        assertEquals("Jane Doe", Feedback.fromName(open.get(0)));
        assertEquals(1, Feedback.open(connection, 1).size());
    }

    public void testTheBadgeCountsNewAnswersAndFollowsAChangeAtOnce() throws Exception {
        Feedback.ensureSchema(connection);
        Feedback.CountSource db = () -> Feedback.countNew(connection);
        long t = System.currentTimeMillis();
        assertEquals(3, Feedback.newCount(t, db));
        int id = Integer.parseInt(Feedback.list(connection, "open", 1).get(0).get("id"));
        assertNull(Feedback.setStatus(connection, id, "progress", "", 9023));
        assertEquals(2, Feedback.newCount(t + 1, db));     // In progress is not New
        Feedback.save(connection, new Feedback.Entry("no", "another", "", "/specimen.do"), 0);
        assertEquals(3, Feedback.newCount(t + 2, db));
    }

    public void testBeforeTheColumnsExistEveryAnswerCountsAsNewAndAMissingTableAsNone() throws Exception {
        assertEquals(3, Feedback.countNew(connection));     // the old table: no status column yet
        exec(connection, "drop table " + Feedback.TABLE);
        assertEquals(0, Feedback.countNew(connection));
    }
}
