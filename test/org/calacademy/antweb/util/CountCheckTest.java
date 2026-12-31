package test.org.calacademy.antweb.util;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

import junit.framework.TestCase;

import org.calacademy.antweb.upload.SpecimenNameUpdateDb;
import org.calacademy.antweb.util.ChangedPlaces;
import org.calacademy.antweb.util.CountCheck;
import org.calacademy.antweb.util.CountCheckAction;

/**
 * The count check (countCheck.do) against a database: stored list counts are compared with a
 * recount from the specimen and taxon tables; a difference is "pending" only when something changed
 * after the last nightly count run, otherwise "real".
 *
 * Runs in CI against MySQL 8.4 (host "mysql"), like CuratorTaxonSetTest; ANTWEB_TEST_DB_URL overrides.
 */
public class CountCheckTest extends TestCase {

    static final String GENUS = "myrmicinaepheidole";
    static final String SP_A = "myrmicinaepheidole a1";       // morphospecies: 2 specimens in Madagascar
    static final String SP_B = "myrmicinaepheidole megacephala";
    static final String SUBFAMILY = "myrmicinae";

    private Connection connection;
    private CountCheck.Place madagascar;
    private CountCheck.Place project;

    @Override
    protected void setUp() throws Exception {
        String url = System.getenv().getOrDefault("ANTWEB_TEST_DB_URL",
            "jdbc:mysql://mysql:3306/ant?useSSL=false&allowPublicKeyRetrieval=true");
        connection = DriverManager.getConnection(url, System.getenv().getOrDefault("ANTWEB_TEST_DB_USER", "antweb"),
            System.getenv().getOrDefault("ANTWEB_TEST_DB_PASSWORD", "CHANGE_ME"));
        connection.setAutoCommit(true);
        exec("drop table if exists specimen");
        exec("drop table if exists taxon");
        exec("drop table if exists geolocale_taxon");
        exec("drop table if exists proj_taxon");
        exec("drop table if exists upload");
        exec("drop table if exists geolocale");   // left by PlaceImageCountDbTest or RegionCountDbTest: no place totals here
        exec("drop table if exists project");     // left by CountInvariantsTest or PlaceTotalsDbTest: no project totals here
        exec("drop table if exists place_image_count");   // the same: no place image numbers here
        exec("create table taxon (taxon_name varchar(128) primary key, taxarank varchar(20), status varchar(40), parent_taxon_name varchar(128))");
        exec("create table specimen (code varchar(128) primary key, taxon_name varchar(128), status varchar(40), country varchar(64),"
            + " adm1 varchar(64), island_country varchar(64), museum varchar(64), bioregion varchar(64), upload_id int)");
        exec("create table geolocale_taxon (geolocale_id int, taxon_name varchar(128), subfamily_count int default 0, genus_count int default 0,"
            + " species_count int default 0, specimen_count int default 0, created timestamp null, primary key (geolocale_id, taxon_name))");
        exec("create table proj_taxon (project_name varchar(64), taxon_name varchar(128), subfamily_count int default 0, genus_count int default 0,"
            + " species_count int default 0, specimen_count int default 0, created timestamp null, primary key (project_name, taxon_name))");
        exec("create table upload (upload_id int primary key, created timestamp null)");
        exec(SpecimenNameUpdateDb.createTable(null, null));
        exec("delete from specimen_name_update");

        exec("insert into taxon values ('" + SUBFAMILY + "', 'subfamily', 'valid', 'formicidae')");
        exec("insert into taxon values ('" + GENUS + "', 'genus', 'valid', '" + SUBFAMILY + "')");
        exec("insert into taxon values ('" + SP_A + "', 'species', 'morphotaxon', '" + GENUS + "')");
        exec("insert into taxon values ('" + SP_B + "', 'species', 'valid', '" + GENUS + "')");
        // current valid names (2026-10-22: museum, bioregion and project lists count a synonym's specimens under the valid name)
        exec("alter table taxon add column current_valid_name varchar(128)");
        // the genus column of the live table (the species counts read it: PlaceTotals.identifiedToGenus); invisible, so
        // the inserts by position stay as they are
        exec("alter table taxon add column genus varchar(64) invisible");
        // and its family (the nightly count adds missing parent rows of ant names, ParentRows, 2026-11-03)
        exec("alter table taxon add column family varchar(40) invisible default 'formicidae'");
        exec("insert into upload values (1, '2020-01-01 10:00:00')");
        exec("insert into specimen values ('casent1', '" + SP_A + "', 'morphotaxon', 'Madagascar', null, 'Madagascar', null, 'Malagasy', 1)");
        exec("insert into specimen values ('casent2', '" + SP_A + "', 'morphotaxon', 'Madagascar', null, 'Madagascar', null, 'Malagasy', 1)");
        exec("insert into specimen values ('casent3', '" + SP_B + "', 'valid', 'Madagascar', null, 'Madagascar', null, 'Malagasy', 1)");
        exec("insert into specimen values ('casent4', '" + SP_B + "', 'valid', 'Mauritius', null, 'Mauritius', null, 'Malagasy', 1)");
        exec("insert into specimen values ('casent5', '" + SP_B + "', 'synonym', 'Madagascar', null, 'Madagascar', null, 'Malagasy', 1)");

        // The Madagascar list, with the counts the nightly run would store (all right).
        String old = "'2020-01-01 10:00:00'";
        exec("insert into geolocale_taxon values (7, '" + SUBFAMILY + "', 0, 1, 2, 3, " + old + ")");
        exec("insert into geolocale_taxon values (7, '" + GENUS + "', 0, 0, 2, 3, " + old + ")");
        exec("insert into geolocale_taxon values (7, '" + SP_A + "', 0, 0, 0, 2, " + old + ")");
        exec("insert into geolocale_taxon values (7, '" + SP_B + "', 0, 0, 0, 1, " + old + ")");   // the synonym-status specimen does not count
        // Global (allantwebants): all specimens of the name, any status.
        exec("insert into proj_taxon values ('allantwebants', '" + SP_A + "', 0, 0, 0, 2, " + old + ")");
        exec("insert into proj_taxon values ('allantwebants', '" + SP_B + "', 0, 0, 0, 3, " + old + ")");
        // A curated project: all specimens of its names.
        exec("insert into proj_taxon values ('madants', '" + GENUS + "', 0, 0, 2, 5, " + old + ")");
        exec("insert into proj_taxon values ('madants', '" + SP_A + "', 0, 0, 0, 2, " + old + ")");
        exec("insert into proj_taxon values ('madants', '" + SP_B + "', 0, 0, 0, 3, " + old + ")");

        madagascar = new CountCheck.Place(CountCheck.GEOLOCALE, "7", "Madagascar", "island_country", "Madagascar");
        project = new CountCheck.Place(CountCheck.PROJECT, "madants", "project madants", null, null);
    }

    @Override
    protected void tearDown() throws Exception {
        if (connection != null) connection.close();
    }

    private void exec(String sql) throws SQLException {
        try (Statement s = connection.createStatement()) { s.executeUpdate(sql); }
    }

    private CountCheck.Result check() throws SQLException {
        List<CountCheck.Place> places = new ArrayList<>();
        places.add(madagascar);
        places.add(project);
        return new CountCheck(connection).run(places);
    }

    public void testLastCompletedRunFromComputeLog() {
        List<String> log = new ArrayList<>();
        assertNull(CountCheck.lastCompletedRun(log));
        log.add("2026-10-18 05:00:00 Begin run");
        log.add("2026-10-18 07:58:12 End run");
        log.add("2026-10-19 05:00:01 Begin run");
        log.add("2026-10-19 05:40:00 Scheduler FAILED (remaining sets skipped) url:x e:y");
        log.add("2026-10-19 05:40:01 End run");
        assertEquals("a failed run does not count", java.sql.Timestamp.valueOf("2026-10-18 07:58:12"), CountCheck.lastCompletedRun(log));
        log.add("2026-10-20 05:00:00 Begin run");
        log.add("2026-10-20 05:31:00   name update: FAILED, nothing changed (x)");
        log.add("2026-10-20 07:50:00 End run");
        assertEquals("a failed name update does not stop the counts", java.sql.Timestamp.valueOf("2026-10-20 07:50:00"), CountCheck.lastCompletedRun(log));
        log.add("2026-10-21 05:00:00 Begin run");
        assertEquals("a run still going does not count", java.sql.Timestamp.valueOf("2026-10-20 07:50:00"), CountCheck.lastCompletedRun(log));
        // 2026-11-06: the counts are taken from set 4 on, so a run with "Set 3 done" counted from then (the place list
        // totals keep the run going about 40 minutes after set 4; images added then are pending, not real differences)
        log.add("2026-10-21 05:17:17   Set 3 done (endemic rule of 2026-10-28)");
        log.add("2026-10-21 05:30:20   Set 4 done (numbers counted)");
        log.add("2026-10-21 06:10:00   Place list totals counted: 1987 places in 2333 s");
        log.add("2026-10-21 06:10:01 End run");
        assertEquals(java.sql.Timestamp.valueOf("2026-10-21 05:17:17"), CountCheck.lastCompletedRun(log));
        log.add("2026-10-22 05:00:00 Begin run");
        log.add("2026-10-22 06:17:39 Scheduler FAILED in set 4 after 77 mins");
        log.add("2026-10-22 06:17:39 End run");
        assertEquals("a failed run with set 3 done still does not count", java.sql.Timestamp.valueOf("2026-10-21 05:17:17"), CountCheck.lastCompletedRun(log));
    }

    public void testCountedUntilIsTheLastRun() throws Exception {
        List<CountCheck.Place> places = new ArrayList<>();
        places.add(madagascar);
        // The last completed run was long ago: the upload of 2020-06-01 came after it.
        exec("update upload set created = '2020-06-01 10:00:00' where upload_id = 1");
        exec("update geolocale_taxon set specimen_count = 1 where taxon_name = '" + SP_A + "'");
        CountCheck.Result r = new CountCheck(connection).run(places, java.sql.Timestamp.valueOf("2020-05-01 08:00:00"));
        // From 05:00 to 08:15 Pacific (database time) the nightly run is going on and the given run end
        // is not used (CountCheck.run); this test checks the rest of the day only.
        if (r.inNightlyWindow) return;
        assertEquals(java.sql.Timestamp.valueOf("2020-05-01 08:00:00"), r.countedUntil);
        assertEquals(r.mismatches.toString(), 0, r.real());
        assertTrue(r.pending() >= 1);
    }

    public void testRightCountsGiveNoMismatch() throws Exception {
        CountCheck.Result r = check();
        assertEquals(r.mismatches.toString(), 0, r.mismatches.size());
        assertTrue(r.rowsChecked.get(madagascar) >= 5);
        assertNotNull(r.countedUntil);
    }

    public void testStaleCountsAreReal() throws Exception {
        // Specimens that left the name (e.g. moved to another name) while the stored count stayed.
        exec("update geolocale_taxon set specimen_count = 9 where taxon_name = '" + SP_A + "'");
        exec("update geolocale_taxon set species_count = 5 where taxon_name = '" + GENUS + "'");
        exec("update geolocale_taxon set genus_count = 0 where taxon_name = '" + SUBFAMILY + "'");
        exec("update proj_taxon set specimen_count = 7 where project_name = 'allantwebants' and taxon_name = '" + SP_B + "'");
        exec("update proj_taxon set specimen_count = 1 where project_name = 'madants' and taxon_name = '" + SP_B + "'");
        CountCheck.Result r = check();
        assertEquals(r.mismatches.toString(), 5, r.real());
        assertEquals(0, r.pending());
        boolean found = false;
        for (CountCheck.Mismatch m : r.mismatches) {
            if ("specimens".equals(m.check) && m.place == madagascar && SP_A.equals(m.taxonName)) {
                assertEquals(9, m.stored);
                assertEquals(2, m.recount);
                found = true;
            }
        }
        assertTrue(found);
    }

    /** The nightly recount of project lists (set 3) makes the stored counts match the recount, stale or missing. */
    public void testProjectRecountFixesStaleCounts() throws Exception {
        exec("update proj_taxon set specimen_count = 1, species_count = 9 where project_name = 'madants'");
        exec("insert into taxon values ('myrmicinaepheidole gone', 'species', 'valid', '" + GENUS + "', null)");
        exec("insert into proj_taxon values ('madants', 'myrmicinaepheidole gone', 0, 0, 0, 12, '2020-01-01 10:00:00')");
        List<CountCheck.Place> places = new ArrayList<>();
        places.add(project);
        assertTrue(new CountCheck(connection).run(places).real() >= 3);
        org.calacademy.antweb.Project p = new org.calacademy.antweb.Project();
        p.setName("madants");
        new org.calacademy.antweb.home.ProjTaxonCountDb(connection).recount(p);
        CountCheck.Result r = new CountCheck(connection).run(places);
        assertEquals(r.mismatches.toString(), 0, r.mismatches.size());
    }

    public void testChangesAfterTheNightlyArePending() throws Exception {
        exec("update geolocale_taxon set specimen_count = 1 where taxon_name = '" + SP_A + "'");
        // casent2 came with an upload after the last nightly count run.
        exec("insert into upload values (2, now())");
        exec("update specimen set upload_id = 2 where code = 'casent2'");
        CountCheck.Result r = check();
        assertTrue(r.uploadSinceNightly);
        assertEquals(r.mismatches.toString(), 0, r.real());
        assertTrue(r.pending() >= 1);
    }

    /**
     * Brian Fisher, 2026-11-03 (audit of 2026-11-02): a difference is pending only when an upload touched the place or the
     * name. An upload of a specimen in Mauritius leaves Madagascar's stale numbers real; it touches Mauritius, its
     * subregion and region and the bioregion. The same upload in Madagascar makes them pending.
     */
    public void testAnUploadElsewhereLeavesTheDifferenceReal() throws Exception {
        // geolocale rows (ChangedPlaces finds a specimen's places by name); no place-total columns, so no place checks here
        exec("create table geolocale (id int primary key, name varchar(128), georank varchar(20), parent varchar(128))");
        exec("insert into geolocale values (7, 'Madagascar', 'country', 'Indian Ocean'), (8, 'Mauritius', 'country', 'Indian Ocean'),"
            + " (9, 'Kenya', 'country', 'Eastern Africa'), (3, 'Indian Ocean', 'subregion', 'Africa'), (1, 'Africa', 'region', null)");
        exec("update geolocale_taxon set specimen_count = 9 where taxon_name = '" + SP_A + "'");   // higher than the recount
        exec("update geolocale_taxon set species_count = 5 where taxon_name = '" + GENUS + "'");
        exec("insert into taxon values ('myrmicinaepheidole mu1', 'species', 'morphotaxon', '" + GENUS + "', null)");
        exec("insert into upload values (2, now())");
        exec("insert into specimen values ('casent9', 'myrmicinaepheidole mu1', 'morphotaxon', 'Mauritius', null, 'Mauritius', null, 'Malagasy', 2)");
        CountCheck.Result r = check();
        assertTrue(r.uploadSinceNightly);
        assertEquals(r.mismatches.toString(), 2, r.real());
        assertEquals(r.mismatches.toString(), 0, r.pending());
        assertFalse(r.changed.specimens(CountCheck.GEOLOCALE, "7"));
        assertFalse(r.changed.specimens(CountCheck.GEOLOCALE, "9"));
        assertFalse("not a name of its list", r.changed.specimens(CountCheck.PROJECT, "madants"));
        for (String id : new String[] {"8", "3", "1"}) assertTrue(id, r.changed.specimens(CountCheck.GEOLOCALE, id));
        assertTrue(r.changed.specimens(CountCheck.BIOREGION, "Malagasy"));

        exec("update specimen set country = 'Madagascar', island_country = 'Madagascar' where code = 'casent9'");
        r = check();
        assertTrue(r.changed.specimens(CountCheck.GEOLOCALE, "7"));
        assertEquals(r.mismatches.toString(), 0, r.real());
        assertEquals(r.mismatches.toString(), 2, r.pending());
    }

    /**
     * 2026-11-29: the daily place step (09:10, after the nightly count) writes adm1 from the coordinates. The places a
     * specimen moved to and the one it left keep the nightly's numbers until the next run: pending, not real.
     */
    public void testThePlaceStepMakesThePlacesItMovedPending() throws Exception {
        exec("create table geolocale (id int primary key, name varchar(128), georank varchar(20), parent varchar(128))");
        exec("insert into geolocale values (7, 'Madagascar', 'country', 'Indian Ocean'), (8, 'Mauritius', 'country', 'Indian Ocean'),"
            + " (3, 'Indian Ocean', 'subregion', 'Africa'), (1, 'Africa', 'region', null),"
            + " (21, 'Analamanga', 'adm1', 'Madagascar'), (22, 'Antananarivo', 'adm1', 'Madagascar'), (23, 'Port Louis', 'adm1', 'Mauritius')");
        exec("drop table if exists place_update");
        exec("create table place_update (id bigint auto_increment primary key, run_date date, mode varchar(8), code varchar(128),"
            + " field varchar(16), stored_value varchar(128), proposed varchar(128), applied tinyint default 0, created timestamp default current_timestamp)");
        try {
            exec("update specimen set adm1 = 'Analamanga' where code = 'casent1'");
            exec("insert into place_update (run_date, mode, code, field, stored_value, proposed, applied)"
                + " values (current_date, 'apply', 'casent1', 'adm1', 'Antananarivo', 'Analamanga', 1),"
                + " (current_date, 'report', 'casent2', 'adm1', 'Port Louis', 'Analamanga', 0)");
            CountCheck.Result r = check();
            assertTrue("the place it moved to", r.changed.specimens(CountCheck.GEOLOCALE, "21"));
            assertTrue("the place it left", r.changed.specimens(CountCheck.GEOLOCALE, "22"));
            assertFalse("an adm1 write leaves its country, subregion and region as counted (review of #421)",
                r.changed.specimens(CountCheck.GEOLOCALE, "7") || r.changed.specimens(CountCheck.GEOLOCALE, "3") || r.changed.specimens(CountCheck.GEOLOCALE, "1"));
            assertFalse("a report row moves nothing", r.changed.specimens(CountCheck.GEOLOCALE, "23"));
            assertFalse("an adm1 write changes no project number (review of #421)", r.changed.specimens(CountCheck.PROJECT, "madants"));
            assertFalse("nor a bioregion number", r.changed.specimens(CountCheck.BIOREGION, "Malagasy"));
            assertTrue(ChangedPlaces.SPECIMENS_REASON.contains("placed from their coordinates"));
            // 2026-11-30: a bioregion the step filled with the state it wrote makes that bioregion pending
            exec("insert into place_update (run_date, mode, code, field, stored_value, proposed, applied)"
                + " values (current_date, 'apply', 'casent1', 'bioregion', null, 'Malagasy', 1)");
            r = check();
            assertTrue("the bioregion filled", r.changed.specimens(CountCheck.BIOREGION, "Malagasy"));
            assertFalse("still no project number", r.changed.specimens(CountCheck.PROJECT, "madants"));
            exec("update place_update set created = '2020-01-01 09:10:00'");   // before the last nightly count: counted
            r = check();
            assertFalse(r.changed.specimens(CountCheck.GEOLOCALE, "21"));
        } finally {
            exec("drop table if exists place_update");
        }
    }

    public void testListRowAddedAfterTheNightlyIsPending() throws Exception {
        // A curator added a species to the list today: its count and its genus's count wait for the nightly.
        exec("insert into taxon values ('myrmicinaepheidole new1', 'species', 'morphotaxon', '" + GENUS + "', null)");
        exec("insert into geolocale_taxon values (7, 'myrmicinaepheidole new1', 0, 0, 0, 0, now())");
        exec("insert into specimen values ('casent6', 'myrmicinaepheidole new1', 'morphotaxon', 'Madagascar', null, 'Madagascar', null, 'Malagasy', 1)");
        CountCheck.Result r = check();
        assertEquals(r.mismatches.toString(), 0, r.real());
        assertEquals(r.mismatches.toString(), 2, r.pending());
    }

    /** Reviewers of the site, 28 Dec 2026: opening "Check the counts" from the Curate page started a job on
     *  production by itself (after a restart no report is kept, and the page then ran the check). Only the link
     *  "Run the check now" (run=1) starts one. */
    public void testAPlainVisitNeverStartsACheck() {
        assertFalse(CountCheckAction.startsACheck(null));
        assertFalse(CountCheckAction.startsACheck(""));
        assertFalse(CountCheckAction.startsACheck("0"));
        assertTrue(CountCheckAction.startsACheck("1"));
    }
}
