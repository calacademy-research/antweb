package test.org.calacademy.antweb.util;

import java.sql.Connection;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import junit.framework.TestCase;

import org.calacademy.antweb.util.CoordinatesCheck;
import org.calacademy.antweb.util.CoordinatesCheck.Tally;

/**
 * The daily coordinates check (CoordinatesCheck, D-773; Brian Fisher, 1 Jan 2027: "it would be good to get a warning
 * for any record that doesn't"): CAS specimens collected in the last five calendar years without latitude or
 * longitude are listed by collection; older specimens and other groups are not. Needs the test database of the
 * workflow (NumbersTestDb).
 */
public class CoordinatesCheckDbTest extends TestCase {

    private static final LocalDate TODAY = LocalDate.of(2027, 1, 2);
    private Connection connection;

    private void exec(String sql) throws Exception {
        try (Statement s = connection.createStatement()) { s.executeUpdate(sql); }
    }

    private void specimen(String code, int group, String collection, String locality, String collected, String lat, String lon) throws Exception {
        exec("insert into specimen (code, taxon_name, status, family, access_group, collectioncode, localitycode, datecollectedstart,"
            + " decimal_latitude, decimal_longitude) values ('" + code + "', 'myrmicinaepheidole x', 'valid', 'formicidae', " + group + ", '"
            + collection + "', '" + locality + "', " + (collected == null ? "null" : "'" + collected + "'") + ", " + lat + ", " + lon + ")");
    }

    protected void setUp() throws Exception {
        connection = NumbersTestDb.connect();
        NumbersTestDb.fill(connection);
        exec("alter table specimen add column decimal_longitude decimal(10, 6), add column datecollectedstart date");
        exec("delete from specimen");
    }

    protected void tearDown() throws Exception {
        if (connection != null) connection.close();
    }

    public void testTheYearsChecked() {
        assertEquals(LocalDate.of(2022, 1, 1), CoordinatesCheck.since(TODAY));
        assertEquals(LocalDate.of(2022, 1, 1), CoordinatesCheck.since(LocalDate.of(2027, 12, 31)));
    }

    public void testRecentCasSpecimensWithoutCoordinatesAreListedByCollection() throws Exception {
        for (int i = 0; i < 5; i++) specimen("casent405331" + i, 1, "BLF44366", "Isalo_1", "2023-03-04", "null", "null");
        specimen("casent4000001", 1, "BLF43303", "Manandriana_1103", "2022-11-20", "null", "null");
        specimen("casent4000002", 1, "BLF43303", "Manandriana_1103", "2022-11-20", "-14.934142", "null");   // half a coordinate is none
        specimen("casent4000003", 1, "BLF43303", "Manandriana_1103", "2022-11-20", "-14.934142", "49.523975");
        specimen("casent4000004", 1, "BLF43303", "Manandriana_1103", "2022-11-20", "0", "49.523975");       // an exact 0 is no coordinates (D-NUM-11)
        specimen("casent0000009", 1, "BLF00100", "Old_1", "1993-05-01", "null", "null");     // before the years checked
        specimen("casent0000010", 1, "BLF00101", "Old_2", null, "null", "null");             // no date: not known to be recent
        specimen("fmnh0000001", 21, "X1", "Y", "2024-01-01", "null", "null");                // another group
        List<Tally> list = CoordinatesCheck.read(connection, TODAY);
        assertEquals(2, list.size());
        assertEquals("BLF44366", list.get(0).collection);
        assertEquals(5, list.get(0).specimens);
        assertEquals("Isalo_1", list.get(0).locality);
        assertEquals("casent4053310", list.get(0).code);
        assertEquals("BLF43303", list.get(1).collection);
        assertEquals(3, list.get(1).specimens);
        String line = CoordinatesCheck.line(list, TODAY);
        assertEquals("Coordinates check: 8 CAS specimens collected since 2022 have no latitude or longitude, in 2 collections: "
            + "BLF44366 (Isalo_1, 5 specimens, for example casent4053310); BLF43303 (Manandriana_1103, 3 specimens, for example casent4000001)."
            + " Add the coordinates to the collecting event in TaxonWorks; the next nightly upload brings them", line);
        assertEquals("8 CAS specimens have no coordinates", CoordinatesCheck.emailSubject(list));
        String body = CoordinatesCheck.emailBody(list, TODAY);
        assertTrue(body, body.startsWith("8 specimens of the California Academy of Sciences collected since 2022 have no latitude or longitude on AntWeb."));
        assertTrue(body, body.contains("  BLF44366  locality Isalo_1  5 specimens  for example casent4053310\n"));
        assertTrue(body, body.contains("add the coordinates to each collecting event in TaxonWorks"));
    }

    public void testNothingListedIsOk() throws Exception {
        specimen("casent4000003", 1, "BLF43303", "Manandriana_1103", "2022-11-20", "-14.934142", "49.523975");
        List<Tally> list = CoordinatesCheck.read(connection, TODAY);
        assertTrue(list.isEmpty());
        assertEquals("Coordinates check: ok (every CAS specimen collected since 2022 has coordinates)", CoordinatesCheck.line(list, TODAY));
    }

    /** One email for a list, none the next day for the same list, one again when a new collection is on it. */
    public void testTheEmailComesOncePerList() {
        CoordinatesCheck.forgetEmailed();
        List<String> subjects = new ArrayList<>();
        CoordinatesCheck.Noter noter = (subject, body) -> { subjects.add(String.valueOf(subject)); return true; };
        List<Tally> one = List.of(new Tally("BLF44366", "Isalo_1", 5, "casent4053315"));
        assertTrue(CoordinatesCheck.tell(one, TODAY, noter));
        // the daily update is still told (the step stays yellow), with no subject: no email (DailyUpdate.noteWarning)
        assertFalse("the same list the next day: yellow, no email", CoordinatesCheck.tell(one, TODAY, noter));
        List<Tally> two = List.of(one.get(0), new Tally("BLF43303", "Manandriana_1103", 1, "casent4000001"));
        assertTrue("a new collection", CoordinatesCheck.tell(two, TODAY, noter));
        assertEquals(List.of("5 CAS specimens have no coordinates", "null", "6 CAS specimens have no coordinates"), subjects);
        assertFalse("nothing listed: nothing is told", CoordinatesCheck.tell(List.of(), TODAY, noter));
        assertEquals(3, subjects.size());
        assertTrue("fixed and wrong again: emailed again", CoordinatesCheck.tell(one, TODAY, noter));
        // a warning the daily update did not take is not remembered as emailed
        CoordinatesCheck.forgetEmailed();
        assertFalse(CoordinatesCheck.tell(one, TODAY, (s, b) -> false));
        assertTrue(CoordinatesCheck.tell(one, TODAY, noter));
        assertEquals("1 CAS specimen has no coordinates", CoordinatesCheck.emailSubject(List.of(new Tally("A", "", 1, "c"))));
        assertEquals("(no collection code)", new Tally(null, null, 1, "c").collection);
    }
}
