package test.org.calacademy.antweb.curate;

import java.sql.Connection;
import java.util.List;
import java.util.Map;

import junit.framework.TestCase;

import org.calacademy.antweb.curate.RedFlagsAction;

import test.org.calacademy.antweb.util.NumbersTestDb;

/**
 * The data of the Red-flagged specimens page (RedFlagsAction, 2026-11-30): only red-flagged specimens, a curator's
 * group only, the counts by reason and by group, the reason filter, and a download row for every specimen with every
 * column. Runs on the NumbersTestDb schema (CI: MySQL 8.4) with two columns the page reads added (issue, longitude).
 */
public class RedFlagsActionTest extends TestCase {

    private Connection connection;

    protected void setUp() throws Exception {
        connection = NumbersTestDb.connect();
        NumbersTestDb.fill(connection);
        NumbersTestDb.exec(connection, "alter table specimen add column issue varchar(128), add column decimal_longitude double");
        NumbersTestDb.exec(connection, "insert into specimen (code, taxon_name, status, country, adm1, access_group, flag, issue,"
            + " decimal_latitude, decimal_longitude, bioregion) values"
            + " ('rf1', 'myrmicinaepheidole a', 'valid', 'Madagascar', 'Atsinanana', 1, 'red', 'latLonNotInCountryBounds', -40.5, 47.1, 'Malagasy'),"
            + " ('rf2', 'myrmicinaepheidole a', 'valid', 'Madagascar', 'Atsinanana', 1, 'red', 'latLonNotInAdm1Bounds', -18.9, 47.5, 'Malagasy'),"
            + " ('rf3', 'myrmicinaepheidole a', 'valid', 'Madagascar', null, 1, 'red', 'latLonNotInCountryBounds', null, null, 'Malagasy'),"
            + " ('rf4', 'myrmicinaepheidole b', 'valid', 'Madagascar', null, 2, 'red', 'genusOutsideNativeBioregion', null, null, 'Malagasy'),"
            + " ('ok1', 'myrmicinaepheidole b', 'valid', 'Madagascar', null, 1, null, null, null, null, 'Malagasy')");
    }

    protected void tearDown() throws Exception {
        if (connection != null) connection.close();
    }

    public void testAGroupsRedFlaggedSpecimensOnly() throws Exception {
        List<RedFlagsAction.Row> rows = RedFlagsAction.rows(connection, 1, null, 0);
        assertEquals(3, rows.size());
        for (RedFlagsAction.Row r : rows) {
            assertTrue(r.code, r.code.startsWith("rf"));
            assertEquals(1, r.groupId);
        }
        assertEquals("every group", 4, RedFlagsAction.rows(connection, 0, null, 0).size());
        assertEquals("one reason", 2, RedFlagsAction.rows(connection, 1, "latLonNotInCountryBounds", 0).size());
        assertEquals("a limit", 1, RedFlagsAction.rows(connection, 1, null, 1).size());
    }

    public void testCountsByReasonAndByGroup() throws Exception {
        Map<String, Integer> byIssue = RedFlagsAction.countsByIssue(connection, 1);
        assertEquals(Integer.valueOf(2), byIssue.get("latLonNotInCountryBounds"));
        assertEquals(Integer.valueOf(1), byIssue.get("latLonNotInAdm1Bounds"));
        assertEquals("the largest first", "latLonNotInCountryBounds", byIssue.keySet().iterator().next());
        Map<Integer, Integer> byGroup = RedFlagsAction.countsByGroup(connection);
        assertEquals(Integer.valueOf(3), byGroup.get(1));
        assertEquals(Integer.valueOf(1), byGroup.get(2));
    }

    public void testTheDownloadHasEveryColumnOfEveryRow() throws Exception {
        String tsv = RedFlagsAction.tsv(RedFlagsAction.rows(connection, 0, null, 0));
        String[] lines = tsv.split("\n");
        assertEquals(RedFlagsAction.TSV_HEADER.trim(), lines[0]);
        assertEquals(5, lines.length);
        int width = lines[0].split("\t", -1).length;
        for (String line : lines) assertEquals(line, width, line.split("\t", -1).length);
        assertTrue(tsv, tsv.contains("rf1\tmyrmicinaepheidole a\tMadagascar\tAtsinanana\t-40.5\t47.1\tMalagasy\t"));
    }

    public void testWhatAViewerMayAskFor() throws Exception {
        org.calacademy.antweb.Group own = new org.calacademy.antweb.Group();
        own.setId(57);
        assertEquals("a curator: own group, whatever is asked", 57, RedFlagsAction.groupId(false, own, "1"));
        assertEquals("a curator without a group sees nothing", -1, RedFlagsAction.groupId(false, null, "1"));
        assertEquals("an admin: the group asked", 1, RedFlagsAction.groupId(true, null, "1"));
        assertEquals("an admin: every group by default", 0, RedFlagsAction.groupId(true, null, null));
        assertEquals(0, RedFlagsAction.groupId(true, null, "x"));
        assertEquals("latLonNotInAdm1Bounds", RedFlagsAction.cleanIssue(" latLonNotInAdm1Bounds "));
        assertNull("longer than the column", RedFlagsAction.cleanIssue("x".repeat(129)));
        assertNull(RedFlagsAction.cleanIssue(" "));
        // execute() keeps a reason only when the list holds it; a value that is not one is no filter at all
        assertFalse(RedFlagsAction.countsByIssue(connection, 1).containsKey("x' or '1'='1"));
    }

    /** A download value never starts like a spreadsheet formula, and stays one cell (review of #425). */
    public void testDownloadCellsAreSafe() throws Exception {
        NumbersTestDb.exec(connection, "update specimen set adm1 = '=HYPERLINK(\"x\")', country = '+1\tline' where code = 'rf1'");
        String tsv = RedFlagsAction.tsv(RedFlagsAction.rows(connection, 1, "latLonNotInCountryBounds", 0));
        assertTrue(tsv, tsv.contains("\t'+1 line\t'=HYPERLINK(\"x\")\t"));
        for (String line : tsv.split("\n")) assertEquals(line, 9, line.split("\t", -1).length);
        assertEquals("'-5", RedFlagsAction.cell("-5"));
        assertEquals("plain", RedFlagsAction.cell("plain"));
        assertEquals("", RedFlagsAction.cell(null));
    }

    /** The page's rows: every value escaped, codes and the reason URL-encoded in the links (review of #425). */
    public void testTheListEscapesAndEncodes() throws Exception {
        RedFlagsAction.Row r = new RedFlagsAction.Row();
        r.code = "a&b #1";
        r.taxonName = "<i>x</i>";
        r.country = "C\"d";
        r.adm1 = null;
        r.issue = "latLonNotInCountryBounds";
        r.groupId = 0;
        String html = RedFlagsAction.rowsHtml(java.util.List.of(r), true, 0, "a&b c");
        assertTrue(html, html.contains("specimen.do?code=a%26b+%231"));
        assertTrue(html, html.contains("&gt;a&amp;b #1</a>") || html.contains(">a&amp;b #1</a>"));
        assertTrue(html, html.contains("&lt;i&gt;x&lt;/i&gt;"));
        assertFalse(html, html.contains("<i>x</i>"));
        assertTrue(html, html.contains("issue=a%26b+c"));
        assertFalse("escaped once", html.contains("&amp;amp;"));
        assertTrue("a specimen with no group", html.contains("(no group)"));
        assertTrue("one shared rule", org.calacademy.antweb.home.SpecimenDb.redFlagged(null).equals("flag = 'red'"));
    }
}
