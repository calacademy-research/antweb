package test.org.calacademy.antweb.util;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.List;
import java.util.Map;

import junit.framework.TestCase;

import org.calacademy.antweb.util.Feedback;
import org.calacademy.antweb.util.FeedbackReports;

import static test.org.calacademy.antweb.util.NumbersTestDb.exec;

/**
 * Reports of something amiss in the database (Brian Fisher, 2026-12-29, D-743): the upload group of the reported
 * record is found and kept; a curator lists and closes the reports of the own group only; a report whose notice
 * cannot be sent is kept and still waits. CI: MySQL 8.4 (NumbersTestDb.connect).
 */
public class FeedbackReportDbTest extends TestCase {

    private Connection connection;

    protected void setUp() throws Exception {
        connection = NumbersTestDb.connect();
        exec(connection, "drop table if exists " + Feedback.TABLE);
        exec(connection, "drop table if exists specimen");
        exec(connection, "create table specimen (code varchar(64) not null primary key, access_group int, collectioncode varchar(64),"
            + " localitycode varchar(64)) engine=InnoDB default charset=utf8mb4");
        exec(connection, "insert into specimen (code, access_group, collectioncode, localitycode) values"
            + " ('casent0900001', 21, 'BLF100', 'Galoko_1'), ('casent0900002', 21, 'BLF100', 'Galoko_1'), ('sam-hym-c000003', 2, 'SAM7', 'Galoko_1')");
        exec(connection, "create table if not exists login (id int not null primary key, name varchar(100), first_name varchar(100),"
            + " last_name varchar(100), email varchar(200))");
        Feedback.resetSchemaCheck();
        Feedback.forgetNewCount();
    }

    protected void tearDown() throws Exception {
        exec(connection, "drop table if exists " + Feedback.TABLE);
        exec(connection, "drop table if exists specimen");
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

    private int report(String page, String code, String words) throws Exception {
        Feedback.Entry e = new Feedback.Entry("err", words, "", page, null, null, null, null, code);
        return Feedback.save(connection, e, 0, FeedbackReports.groupOf(connection, e.page));
    }

    public void testTheUploadGroupOfARecord() throws Exception {
        assertEquals(21, FeedbackReports.groupOf(connection, "/specimen.do (CASENT0900001)"));
        assertEquals(2, FeedbackReports.groupOf(connection, "/specimenImages.do (SAM-HYM-C000003)"));
        assertEquals("a collection of one group", 21, FeedbackReports.groupOf(connection, "/collection.do (BLF100)"));
        assertEquals("a locality of two groups has none", 0, FeedbackReports.groupOf(connection, "/locality.do (GALOKO_1)"));
        assertEquals(0, FeedbackReports.groupOf(connection, "/specimen.do (CASENT0999999)"));
        assertEquals(0, FeedbackReports.groupOf(connection, "/description.do (species: Mystrium rogeri, tab Images)"));
        assertEquals(0, FeedbackReports.groupOf(connection, "/advancedSearch.do"));
    }

    public void testAReportIsKeptWithItsGroupAndAnAnswerWithNone() throws Exception {
        int id = report("/specimen/CASENT0900001", "casent0900001", "The collector is misspelled");
        assertTrue(id > 0);
        assertEquals(1, count("select count(*) from feedback where id = " + id + " and verdict = 'err' and group_id = 21"
            + " and page = '/specimen.do (CASENT0900001)' and status = 'new' and notified_at is null"));
        Feedback.save(connection, new Feedback.Entry("yes", "", "", "/specimen.do", null, null, null, null, "casent0900001"), 0);
        assertEquals(1, count("select count(*) from feedback where verdict = 'yes' and group_id = 0"));
    }

    public void testTheColumnsAreAddedToATableMadeBeforeThem() throws Exception {
        exec(connection, "create table " + Feedback.TABLE + " (id int not null auto_increment primary key, created datetime not null,"
            + " verdict varchar(3) not null, comment varchar(2000) not null, email varchar(200) not null, page varchar(300) not null,"
            + " login_id int not null default 0, status varchar(10) not null default 'new', status_note varchar(500) not null default '',"
            + " status_by int not null default 0, status_at datetime null, key (created), key (status)) engine=InnoDB default charset=utf8mb4");
        exec(connection, "insert into " + Feedback.TABLE + " (created, verdict, comment, email, page) values (now(), 'no', 'old answer', '', '/advancedSearch.do')");
        Feedback.resetSchemaCheck();
        Feedback.ensureSchema(connection);
        assertEquals(1, count("select count(*) from feedback where comment = 'old answer' and group_id = 0 and notified_at is null and status = 'new'"));
        Feedback.ensureSchema(connection);   // again: nothing to add
        assertEquals(1, count("select count(*) from feedback"));
    }

    public void testACuratorListsTheReportsOfTheOwnGroupOnly() throws Exception {
        int own = report("/specimen.do", "casent0900001", "own group");
        report("/specimen.do", "sam-hym-c000003", "another group");
        report("/locality.do", "Galoko_1", "two groups: the administrator's");
        Feedback.save(connection, new Feedback.Entry("no", "an answer about the site", "", "/specimen.do", null, null, null, null, "casent0900001"), 0, 21);
        List<Map<String, String>> rows = Feedback.listOfGroup(connection, "open", 21, 100);
        assertEquals(1, rows.size());
        assertEquals(String.valueOf(own), rows.get(0).get("id"));
        assertEquals("21", rows.get(0).get("group_id"));
        assertEquals(1, Feedback.listOfGroup(connection, "all", 21, 100).size());
        assertEquals(0, Feedback.listOfGroup(connection, "done", 21, 100).size());
        assertEquals(0, Feedback.listOfGroup(connection, "open", 0, 100).size());
        assertEquals(Integer.valueOf(1), Feedback.countsOfGroup(connection, 21).get("open"));
        assertEquals(Integer.valueOf(4), Feedback.counts(connection).get("all"));
        assertEquals("the administrator's list has all", 4, Feedback.list(connection, "all", 100).size());
    }

    public void testACuratorClosesAReportOfTheOwnGroupOnly() throws Exception {
        int own = report("/specimen.do", "casent0900001", "own group");
        int other = report("/specimen.do", "sam-hym-c000003", "another group");
        int none = report("/locality.do", "Galoko_1", "no group");
        assertNull(Feedback.setStatus(connection, own, "done", "corrected in the next upload", 9024, false, 21));
        assertEquals(1, count("select count(*) from feedback where id = " + own + " and status = 'done' and status_by = 9024"));
        assertNotNull("another group's report", Feedback.setStatus(connection, other, "done", "", 9024, false, 21));
        assertNotNull("a report without a group", Feedback.setStatus(connection, none, "done", "", 9024, false, 21));
        assertNotNull("a login without a group", Feedback.setStatus(connection, none, "done", "", 9024, false, 0));
        assertEquals(2, count("select count(*) from feedback where status = 'new'"));
        assertNull("an administrator closes any", Feedback.setStatus(connection, other, "noaction", "", 1, true, 1));
        assertNull(Feedback.setStatus(connection, none, "done", "", 1));
    }

    public void testAReportWhoseNoticeCannotBeSentIsKeptAndWaits() throws Exception {
        int id = report("/specimen.do", "casent0900001", "nothing may be lost");
        Feedback.Entry e = new Feedback.Entry("err", "nothing may be lost", "", "/specimen.do", null, null, null, null, "casent0900001");
        FeedbackReports.notifyNow(connection, id, 21, e);   // no mail on a test machine: not sent, never thrown
        assertEquals(1, count("select count(*) from feedback where id = " + id + " and notified_at is null and status = 'new'"));
        String line = FeedbackReports.runNotices(connection);
        assertTrue(line, line.startsWith("feedback notices: 1 recipients wait"));
        assertEquals("it still waits for the next day", 1, count("select count(*) from feedback where notified_at is null"));
        Feedback.setStatus(connection, id, "done", "", 1);
        assertEquals("feedback notices: none waiting", FeedbackReports.runNotices(connection));
    }
}
