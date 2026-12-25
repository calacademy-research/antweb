package test.org.calacademy.antweb.util;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Map;

import junit.framework.TestCase;

import org.calacademy.antweb.Museum;
import org.calacademy.antweb.geolocale.Bioregion;
import org.calacademy.antweb.home.StatisticsDb;
import org.calacademy.antweb.util.CountCheck;
import org.calacademy.antweb.util.NumberChecks;
import org.calacademy.antweb.util.StatSet;

import static test.org.calacademy.antweb.util.NumbersTestDb.*;

/**
 * The count check's checks of the numbers that are not place totals (NumberChecks, 2026-10-22): statsPage tables,
 * admin pages, API /taxa, endemic flags, the suspect B25 (taxon parents) and the adm1 recount (B26, fixed 2026-11-09). On the database
 * of NumbersTestDb every number agrees (CountInvariantsTest.testRightNumbersGiveNoDifference); here each check finds
 * one wrong number, as a real difference, and the statsPage queries the check uses for all places at once give the
 * same numbers as the page's own code for one place.
 *
 * Runs in CI against MySQL 8.4 (host "mysql"); ANTWEB_TEST_DB_URL overrides.
 */
public class NumberChecksTest extends TestCase {

    private Connection connection;

    @Override
    protected void setUp() throws Exception {
        connection = connect();
        fill(connection);
    }

    @Override
    protected void tearDown() throws Exception {
        if (connection != null) connection.close();
    }

    private void exec(String sql) throws Exception {
        NumbersTestDb.exec(connection, sql);
    }

    private CountCheck.Result check() throws Exception {
        return check(curatorNumbers(), artistNumbers());
    }

    private CountCheck.Result check(Map<Integer, int[]> curators, Map<Integer, int[]> artists) throws Exception {
        CountCheck check = new CountCheck(connection);
        check.curatorNumbers = curators;
        check.artistNumbers = artists;
        return check.run(new ArrayList<>(), new ArrayList<>(), 0, Timestamp.valueOf("2021-01-01 08:15:00"), true, true, true, null);
    }

    private static String list(CountCheck.Result r) {
        StringBuilder b = new StringBuilder();
        for (CountCheck.Mismatch m : r.mismatches) b.append("\n  ").append(m.check).append(": ").append(m);
        return b.toString();
    }

    private static int real(CountCheck.Result r, String check) {
        int n = 0;
        for (CountCheck.Mismatch m : r.mismatches) if (m.isReal() && m.check.equals(check)) ++n;
        return n;
    }

    private static CountCheck.Mismatch first(CountCheck.Result r, String check) {
        for (CountCheck.Mismatch m : r.mismatches) if (m.check.equals(check)) return m;
        return null;
    }

    public void testRightNumbersGiveNoDifferenceAndTheExpectedValues() throws Exception {
        CountCheck.Result r = check();
        assertEquals(list(r), 0, r.mismatches.size());
        Map<String, Object> e = r.invariants.expected;
        assertTrue(e.toString(), e.containsKey("statsPage") && e.containsKey("groups") && e.containsKey("curators") && e.containsKey("artists"));
        String json = NumberChecks.json(e);
        // 2 images of the ant, all of specimens without a caste (Other), and 2 label images (2026-10-27)
        assertTrue(json, json.contains("\"imagesSum\":[2,0,0,0,2,2]"));
        assertTrue(json, json.contains("\"extant\":[2,2,2,1]"));
    }

    public void testStatsPageGlobalDataAndHomeNumber() throws Exception {
        exec("update taxon set fossil = null where taxon_name = '" + PAX + "'");   // in neither Extant nor Fossil
        CountCheck.Result r = check();
        assertTrue(list(r), real(r, "stats.global") > 0);
        assertTrue(first(r, "stats.global").taxonName.contains("extant + fossil species and subspecies"));
    }

    public void testStatsPageImagesSumLeavesOutSpecimensWithoutStatus() throws Exception {
        exec("insert into specimen (code, taxon_name, status, country, upload_id, family) values ('nostatus1', '" + PA + "', null, 'Madagascar', 1, 'formicidae')");
        exec("insert into image (id, image_of_id, shot_type, upload_date) values (50, 'nostatus1', 'h', '2020-01-01 10:00:00')");
        CountCheck.Result r = check();
        // the Sum plus the images in no row add up; the images in no row are the finding
        assertEquals(list(r), 1, real(r, "stats.images"));
        CountCheck.Mismatch m = first(r, "stats.images");
        assertTrue(m.taxonName, m.taxonName.contains("without a status") && m.taxonName.contains("not in the Sum"));
        assertEquals(1, m.stored);
        assertEquals(0, m.recount);
    }

    public void testStatsPageBioregionAndMuseumData() throws Exception {
        // a valid wasp on the Malagasy list: statsPage counts it, the bioregion page (ants only) does not
        exec("insert into taxon (taxon_name, taxarank, status, parent_taxon_name, family, fossil) values ('vespidaepolistes a', 'species', 'valid', 'vespidaepolistes', 'vespidae', 0)");
        exec("insert into bioregion_taxon (bioregion_name, taxon_name, created) values ('Malagasy', 'vespidaepolistes a', '2020-01-01')");
        exec("update museum set valid_species_count = 1 where code = 'CASC'");
        CountCheck.Result r = check();
        // Q7 (2026-10-22): statsPage counts ants only, so the wasp is in neither the page's numbers nor the bioregion's
        // (until then it was B31, a difference of stats.nonants)
        assertEquals(list(r), 0, real(r, "stats.bioregions"));
        assertEquals(list(r), 0, real(r, "stats.nonants"));
        Bioregion b = new Bioregion();
        b.setName("Malagasy");
        assertEquals("pheidole a and hypoponera b; not the wasp", 2, new StatisticsDb(connection).getBioregionData(b).getValue(3));
        assertTrue(list(r), real(r, "stats.museums") > 0);
        CountCheck.Mismatch m = first(r, "stats.museums");
        assertEquals("museum CASC", m.place.label);
        assertEquals(2, m.stored);
        assertEquals(1, m.recount);
    }

    /** The grouped statsPage queries of the check give what the page's code gives for one bioregion or museum. */
    public void testStatsPagePlaceQueriesMatchThePageCode() throws Exception {
        StatisticsDb db = new StatisticsDb(connection);
        Bioregion b = new Bioregion();
        b.setName("Malagasy");
        StatSet page = db.getBioregionData(b);
        long[] grouped = grouped(NumberChecks.statsPlacesSql("bioregion"), "Malagasy", 0);
        for (int i = 0; i < 4; i++) assertEquals("bioregion value " + (i + 1), page.getValue(i + 1), grouped[i]);
        Museum m = new Museum();
        m.setCode("CASC");
        StatSet extant = db.getExtantMuseumData(m);
        StatSet fossil = db.getFossilMuseumData(m);
        long[] ge = grouped(NumberChecks.statsPlacesSql("museum"), "CASC", 0);
        long[] gf = grouped(NumberChecks.statsPlacesSql("museum"), "CASC", 1);
        for (int i = 0; i < 4; i++) {
            assertEquals("museum extant " + (i + 1), extant.getValue(i + 1), ge[i]);
            assertEquals("museum fossil " + (i + 1), fossil.getValue(i + 1), gf[i]);
        }
        assertEquals(1, extant.getValue(4));   // pheidole a x
    }

    /**
     * Brian Fisher, 2026-11-06: the Fossil lists show the genera and subfamilies with fossil species, living ones too, and
     * statsPage Valid Fossil (Global Data and Museum Data) counts them so. Pheidole a made fossil: CASC's living
     * Myrmicinae and Pheidole have a fossil species on its list.
     */
    public void testValidFossilCountsTheGeneraAndSubfamiliesWithFossilSpecies() throws Exception {
        exec("update taxon set genus = 'pheidole' where taxon_name in ('" + NumbersTestDb.PHEIDOLE + "', '" + NumbersTestDb.PA + "')");
        exec("update taxon set fossil = 1 where taxon_name = '" + NumbersTestDb.PA + "'");
        StatisticsDb db = new StatisticsDb(connection);
        Museum m = new Museum();
        m.setCode("CASC");
        StatSet fossil = db.getFossilMuseumData(m);
        assertEquals("subfamilies with fossil species", 1, fossil.getValue(1));
        assertEquals("genera with fossil species", 1, fossil.getValue(2));
        assertEquals("fossil species", 1, fossil.getValue(3));
        long[] gf = grouped(NumberChecks.statsPlacesSql("museum"), "CASC", 1);
        for (int i = 0; i < 4; i++) assertEquals("museum fossil " + (i + 1), fossil.getValue(i + 1), gf[i]);
        m.setCode("MCZC");
        assertEquals("no fossil species at MCZC", 0, db.getFossilMuseumData(m).getValue(2));
        StatSet global = db.getFossilData();
        assertEquals("Global Data Fossil subfamilies", 1, global.getValue(1));
        assertEquals("Global Data Fossil genera", 1, global.getValue(2));
        CountCheck.Result r = check();
        assertEquals(list(r), 0, real(r, "stats.global"));
        // CASC's stored Valid species (2) still counts Pheidole a as living: that compare differs; the <= ones count a living
        // genus or subfamily once
        assertEquals(list(r), 1, real(r, "stats.museums"));
    }

    private long[] grouped(String sql, String key, int fossil) throws Exception {
        long[] a = new long[4];
        String[] ranks = {"subfamily", "genus", "species", "subspecies"};
        try (Statement s = connection.createStatement(); ResultSet r = s.executeQuery(sql)) {
            while (r.next()) {
                // fossil 2: a living genus or subfamily with a fossil species on the list, in the Valid Fossil row (2026-11-06)
                if (!key.equalsIgnoreCase(r.getString(1)) || Math.min(r.getInt(2), 1) != fossil) continue;
                a[java.util.Arrays.asList(ranks).indexOf(r.getString(3))] += r.getLong(4);
            }
        }
        return a;
    }

    public void testAdminNumbers() throws Exception {
        exec("update statistics set proj_taxa = 1");
        exec("update group_count set specimens = 9 where group_id = 1");
        exec("update image_upload set image_count = 5");
        exec("update ant_group set upload_count = 3");
        Map<Integer, int[]> curators = curatorNumbers();
        curators.get(5)[0] = 7;
        Map<Integer, int[]> artists = artistNumbers();
        artists.get(1)[1] = 1;
        CountCheck.Result r = check(curators, artists);
        for (String id : new String[] {"admin.statistics", "admin.groups", "admin.imageUploads", "admin.curators", "admin.artists"}) {
            assertTrue(id + list(r), real(r, id) > 0);
        }
        CountCheck.Mismatch m = first(r, "admin.curators");
        assertEquals(7, m.stored);
        assertEquals(1, m.recount);
    }

    /** Between a reload of the artists and their numbers (postInitialize) every artist shows 0: not compared (2026-10-24). */
    public void testArtistsNotComparedBeforeTheirNumbersAreLoaded() {
        java.util.List<org.calacademy.antweb.Artist> artists = new java.util.ArrayList<>();
        artists.add(new org.calacademy.antweb.Artist(1, "A"));
        assertNull(org.calacademy.antweb.util.CountCheckAction.artistNumbers(artists, false));
        assertEquals(1, org.calacademy.antweb.util.CountCheckAction.artistNumbers(artists, true).size());
    }

    /** An image upload batch whose artist was deleted (production 2026-10-23: "id 514" on the upload list) is a finding. */
    public void testImageUploadWithDeletedArtist() throws Exception {
        // The fixture: image upload 1 by artist 1, who exists.
        assertEquals(list(check()), 0, real(check(), "admin.imageUploadArtists"));
        exec("update image_upload set artist_id = 514");
        CountCheck.Result r = check();
        assertEquals(list(r), 1, real(r, "admin.imageUploadArtists"));
    }

    /** Another group's upload does not change this group's numbers; the nightly name update of its specimens may. */
    public void testGroupNumbersArePendingAfterItsSpecimensWereRenamed() throws Exception {
        exec("update group_count set specimens = 9 where group_id = 1");
        exec("insert into upload (upload_id, created, group_id) values (2, now(), 2)");
        CountCheck.Result r = check();
        assertEquals(list(r), 1, real(r, "admin.groups"));
        exec("create table specimen_name_update (id int auto_increment primary key, run_date datetime, mode varchar(12), code varchar(128),"
            + " access_group int, old_name varchar(128), new_name varchar(128))");
        exec("insert into specimen_name_update (run_date, mode, code, access_group, old_name, new_name) values (now(), 'changed', 'casent3', 1, 'x', 'y')");
        r = check();
        assertEquals(list(r), 0, real(r, "admin.groups"));
    }

    public void testAGenusRowWithFewerImagesThanItsSpeciesIsFound() throws Exception {
        exec("update museum_taxon set image_count = 1 where code = 'CASC' and taxon_name = '" + PHEIDOLE + "'");
        CountCheck.Result r = check();
        CountCheck.Mismatch m = first(r, "list.images");
        assertNotNull(list(r), m);
        assertTrue(m.isReal());
        assertEquals(1, m.stored);
        assertEquals("pheidole a 1 and b 1 (ant images; 2026-10-27)", 2, m.recount);
    }

    /**
     * The sample of places the count check recounts each morning always ends (review of #340: with 13 rows of a
     * kind the steps of 13 reached 2 rows, never 6, and the count check would not have finished).
     */
    public void testImagingSampleAlwaysEndsAndHasTheRightSize() {
        for (int size : new int[] {0, 1, 2, 5, 6, 7, 13, 26, 39, 52, 65, 78, 100, 301}) {
            for (int day = 1; day <= 366; day++) {
                java.util.Set<Integer> pick = NumberChecks.imagingSample(day, size);
                assertEquals("size " + size + " day " + day, Math.min(6, size), pick.size());
                if (size > 0) assertTrue("the largest row is always in the sample", pick.contains(0));
                for (int i : pick) assertTrue("row " + i + " of " + size, i >= 0 && i < size);
            }
        }
        // the sample changes with the day
        assertFalse(NumberChecks.imagingSample(1, 100).equals(NumberChecks.imagingSample(2, 100)));
    }

    public void testApiTaxaCountsAreTheGlobalRow() throws Exception {
        exec("update taxon set specimen_count = 0 where taxon_name = '" + PA + "'");
        CountCheck.Result r = check();
        assertEquals(list(r), 1, real(r, "api.taxa"));
    }

    /** B11 (2026-10-26): the nightly copies each name's Global row into the taxon columns the API reads; then none differ. */
    public void testNightlyCopyMakesApiTaxaCountsTheGlobalRow() throws Exception {
        exec("update taxon set subfamily_count = 0, genus_count = 0, species_count = 0, specimen_count = 0");
        exec("update taxon set specimen_count = 7 where taxon_name not in (select taxon_name from proj_taxon where project_name = 'allantwebants') limit 1");
        assertTrue(real(check(), "api.taxa") > 0);
        String line = org.calacademy.antweb.home.TaxonApiCountDb.copyGlobalCounts(connection);
        assertTrue(line, line.startsWith("API taxon counts: ") && line.contains("names updated"));
        CountCheck.Result r = check();
        assertEquals(list(r), 0, real(r, "api.taxa"));
        try (java.sql.Statement q = connection.createStatement(); java.sql.ResultSet rs = q.executeQuery("select count(*) from taxon"
                + " where specimen_count <> 0 and taxon_name not in (select taxon_name from proj_taxon where project_name = 'allantwebants')")) {
            rs.next();
            assertEquals("a name with no Global row gets 0", 0, rs.getInt(1));
        }
        assertEquals("a second copy changes nothing", "API taxon counts: 0 names updated",
            org.calacademy.antweb.home.TaxonApiCountDb.copyGlobalCounts(connection).replaceAll(" from.*", ""));
    }

    /** The nightly's own check (06:10) is after today's run ended: not "rebuilding the counts now" (2026-10-26). */
    public void testNightlyEndedTodayIsNotTheWindow() {
        java.time.LocalDateTime now = java.time.LocalDateTime.of(2026, 10, 26, 6, 12);
        assertTrue(CountCheck.nightlyEndedToday(java.sql.Timestamp.valueOf("2026-10-26 06:10:28"), now));
        assertFalse("yesterday's run", CountCheck.nightlyEndedToday(java.sql.Timestamp.valueOf("2026-10-25 06:07:57"), now));
        assertFalse("no run in compute.log", CountCheck.nightlyEndedToday(null, now));
    }

    public void testEndemicFlagsByTheRule() throws Exception {
        exec("update geolocale_taxon set is_endemic = 0 where geolocale_id = " + MADAGASCAR + " and taxon_name = '" + PAX + "'");
        CountCheck.Result r = check();
        assertTrue(list(r), real(r, "place.endemic.flags") > 0);
    }

    /** The adm1 rule uses the recounted country endemics, not the stored country flags it would otherwise inherit. */
    public void testAdm1EndemicFlagsAreRecountedIndependently() throws Exception {
        exec("insert into geolocale_taxon (geolocale_id, taxon_name, is_endemic, created) values (" + ATSINANANA + ", '" + PA + "', 1, '2020-01-01')");
        exec("update geolocale_taxon set is_endemic = 0 where geolocale_id = " + MADAGASCAR + " and taxon_name = '" + PA + "'");
        CountCheck.Result r = check();
        boolean country = false;
        for (CountCheck.Mismatch m : r.mismatches) {
            if (!"place.endemic.flags".equals(m.check)) continue;
            assertEquals(list(r), "Madagascar", m.place.label);
            country = true;
        }
        assertTrue(list(r), country);
    }

    /** Staging 2026-10-22 (6,503 differences): a synonym takes the parent of its current valid name, not a finding. */
    public void testSynonymsKeepTheParentOfTheirValidName() throws Exception {
        exec("insert into taxon (taxon_name, taxarank, status, parent_taxon_name, family) values"
            + " ('myrmicinaetetramorium a', 'species', 'synonym', '" + PHEIDOLE + "', 'formicidae')");
        assertEquals(0, real(check(), "taxon.parents"));
        exec("update taxon set status = 'valid' where taxon_name = 'myrmicinaetetramorium a'");
        assertEquals("a counted name under another genus", 1, real(check(), "taxon.parents"));
    }

    /** Staging 2026-10-22: the curator numbers are read after the nightly run; rows added since are pending. */
    public void testCuratorRowsAfterTheNumbersWereReadArePending() throws Exception {
        exec("insert into upload (upload_id, created, login_id, group_id) values (3, '2021-06-01 10:00:00', 5, 2)");
        CountCheck cc = new CountCheck(connection);
        cc.curatorNumbers = curatorNumbers();
        cc.curatorsRead = Timestamp.valueOf("2021-05-01 10:00:00");
        CountCheck.Result r = cc.run(new ArrayList<>(), new ArrayList<>(), 0, Timestamp.valueOf("2021-01-01 08:15:00"), true, true, true, null);
        assertEquals(list(r), 0, real(r, "admin.curators"));
        cc.curatorsRead = Timestamp.valueOf("2021-07-01 10:00:00");
        r = cc.run(new ArrayList<>(), new ArrayList<>(), 0, Timestamp.valueOf("2021-01-01 08:15:00"), true, true, true, null);
        assertEquals(list(r), 1, real(r, "admin.curators"));
    }

    /** Before a nightly run with the rules of 2026-10-21 the place pages' numbers are pending. */
    public void testStatsPageAgainstPlacePagesIsPendingUntilTheNewRules() throws Exception {
        exec("update museum set valid_species_count = 1 where code = 'CASC'");
        CountCheck.Result r = new CountCheck(connection).run(new ArrayList<>(), new ArrayList<>(), 0, Timestamp.valueOf("2021-01-01 08:15:00"),
            true, false, true, null);
        assertEquals(list(r), 0, real(r, "stats.museums"));
    }

    /** B25: a subspecies whose parent is its species. */
    public void testSubspeciesUnderItsSpeciesIsFound() throws Exception {
        exec("update taxon set parent_taxon_name = '" + PA + "' where taxon_name = '" + PAX + "'");
        CountCheck.Result r = check();
        assertTrue(list(r), real(r, "taxon.parents") > 0);
        boolean b25 = false;
        for (CountCheck.Mismatch m : r.mismatches) if ("taxon.parents".equals(m.check) && m.taxonName.contains("B25")) b25 = true;
        assertTrue(list(r), b25);
    }

    /**
     * B26 (fixed 2026-11-09): an adm1's Specimens are recounted by its country and name. A stored number that took a state
     * of the same name in another country, or a specimen with no country (the rule before the fix: 3), differs from the
     * recount (2); the number by the rule does not.
     */
    public void testAdm1SpecimensAreRecountedByCountryAndName() throws Exception {
        exec("update geolocale set specimen_count = 3 where id = " + ATSINANANA);
        exec("insert into geolocale_taxon (geolocale_id, taxon_name, specimen_count, created) values (" + ATSINANANA + ", '" + PA + "', 3, '2020-01-01')");
        exec("update specimen set adm1 = 'Atsinanana' where code in ('casent1', 'casent2')");
        exec("insert into specimen (code, taxon_name, status, country, adm1, upload_id, family) values ('kenya1', '" + PA + "', 'valid', 'Kenya', 'Atsinanana', 1, 'formicidae'),"
            + " ('nocountry1', '" + PA + "', 'valid', null, 'Atsinanana', 1, 'formicidae')");
        CountCheck.Result r = check();
        CountCheck.Mismatch m = first(r, "geo.adm1.country");
        assertNotNull(list(r), m);
        assertTrue(m.isReal());
        assertEquals(3, m.stored);
        assertEquals("casent1 and casent2; not the one of Kenya, not the one with no country", 2, m.recount);
        exec("update geolocale set specimen_count = 2 where id = " + ATSINANANA);
        assertNull("counted by the rule: no difference", first(check(), "geo.adm1.country"));
        // since 2026-12-24 every ant specimen of the state, whatever its name; a red-flagged one never
        exec("insert into specimen (code, taxon_name, status, country, adm1, upload_id, family, flag) select 'notlisted1', 'myrmicinaepheidole (indet)', 'indetermined', country, adm1, 1, 'formicidae', null from specimen where code = 'casent1'");
        exec("insert into specimen (code, taxon_name, status, country, adm1, upload_id, family, flag) select 'red1', '" + PA + "', 'valid', country, adm1, 1, 'formicidae', 'red' from specimen where code = 'casent1'");
        m = first(check(), "geo.adm1.country");
        assertNotNull(m);
        assertEquals("the specimen whose name is on no list counts, the red-flagged one does not", 3, m.recount);
    }

    /** At most LIST_CAP differences of one check are listed; the others are counted (API /taxa can differ for every taxon). */
    public void testManyDifferencesOfOneCheckAreCountedNotListed() throws Exception {
        StringBuilder values = new StringBuilder();
        for (int i = 0; i < 320; i++) {
            if (i > 0) values.append(", ");
            values.append("('myrmicinaepheidole x").append(i).append("', 'species', 'valid', '").append(PHEIDOLE).append("', 'formicidae', 0, 5)");
        }
        exec("insert into taxon (taxon_name, taxarank, status, parent_taxon_name, family, fossil, specimen_count) values " + values);
        exec("insert into proj_taxon (project_name, taxon_name, created) select 'allantwebants', taxon_name, '2020-01-01' from taxon where taxon_name like 'myrmicinaepheidole x%'");
        CountCheck.Result r = check();
        assertTrue(list(r).length() > 0);
        assertTrue(r.unlisted.toString(), r.unlisted.containsKey("api.taxa"));
        assertTrue(r.real() >= 320);
    }

    /**
     * place.view.totals (row 129; Brian Fisher, 2026-11-11: "how did we not get an alert that the counts were not
     * true"): a place page with a list and no list totals (the Fossil Ants and AntCat list pages were never counted, so
     * they showed the project's stored counts beside lists that said otherwise), or with totals older than
     * PlaceViewTotalDb.FRESH_DAYS days, or with fewer than the three, is a real difference, never pending. The places
     * are the daily update's own (PlaceViewTotalDb.places(); given here, the place managers are not loaded in a test).
     */
    public void testAPlacePageWithoutFreshListTotalsIsARealDifference() throws Exception {
        org.calacademy.antweb.geolocale.Country madagascar = new org.calacademy.antweb.geolocale.Country();
        madagascar.setId(MADAGASCAR);
        madagascar.setName("Madagascar");
        madagascar.setGeorank("country");
        org.calacademy.antweb.Project fossil = new org.calacademy.antweb.Project();
        fossil.setName(org.calacademy.antweb.Project.FOSSILANTS);
        exec("drop table if exists place_view_total");
        try {
            // without the table nothing was ever counted: both places are differences (the check is not left out)
            NumberChecks.setPlaceListForTests(java.util.Arrays.<org.calacademy.antweb.Overview>asList(madagascar, fossil));
            assertEquals(2, real(check(), "place.view.totals"));
            exec(org.calacademy.antweb.home.PlaceViewTotalDb.createTable(null, null));
            String totals = "insert into place_view_total (list_type, list_key, taxarank, view_name, n, counted) values ";
            exec(totals + "('geolocale', '" + MADAGASCAR + "', 'subfamily', 'curated', 2, now()), ('geolocale', '" + MADAGASCAR
                + "', 'genus', 'curated', 2, now()), ('geolocale', '" + MADAGASCAR + "', 'species', 'curated', 4, now())");
            // Fossil Ants was never counted: one real difference, at that place, with what the page then shows
            CountCheck.Result r = check();
            assertEquals(list(r), 1, real(r, "place.view.totals"));
            CountCheck.Mismatch m = first(r, "place.view.totals");
            assertTrue(m.isReal());
            assertEquals("project", m.place.type);
            assertEquals(org.calacademy.antweb.Project.FOSSILANTS, m.place.key);
            assertTrue(m.taxonName, m.taxonName.contains("none stored; the page shows the place's stored counts"));
            assertEquals(0, m.stored);
            assertEquals("Fossil Ants has four list totals: its Valid species is one too", 4, m.recount);
            assertTrue(m.taxonName, m.taxonName.contains("(Subfamilies, Genera, Species, Valid species)"));
            assertEquals("a real difference that is no known finding: the daily update's alert counts it", 1,
                r.realOutside(org.calacademy.antweb.util.CountInvariants.KNOWN_FINDINGS) - before(r));
            // the three totals of the default view without the Valid species (2026-11-11: 856 beside 868): still a difference
            exec(totals + "('project', 'fossilants', 'subfamily', 'curated', 19, now()), ('project', 'fossilants', 'genus',"
                + " 'curated', 258, now()), ('project', 'fossilants', 'species', 'curated', 868, now())");
            r = check();
            assertEquals(list(r), 1, real(r, "place.view.totals"));
            assertTrue(first(r, "place.view.totals").taxonName, first(r, "place.view.totals").taxonName.contains("only 3 of 4 stored"));
            // counted: none
            exec(totals + "('project', 'fossilants', 'validspecies', 'valid', 856, now())");
            assertEquals(0, real(check(), "place.view.totals"));
            // only three of the four
            exec("delete from place_view_total where list_key = 'fossilants' and taxarank = 'genus'");
            r = check();
            assertEquals(1, real(r, "place.view.totals"));
            assertTrue(first(r, "place.view.totals").taxonName.contains("only 3 of 4 stored"));
            exec(totals + "('project', 'fossilants', 'genus', 'curated', 258, now())");
            // another place has three: a Valid species row there is not asked for
            assertEquals(3, org.calacademy.antweb.home.PlaceViewTotalDb.expectedTotals(madagascar));
            // counted nine days ago: the daily update has not counted the place for over a week
            exec("update place_view_total set counted = now() - interval 9 day where list_type = 'geolocale'");
            r = check();
            assertEquals(1, real(r, "place.view.totals"));
            assertEquals("geolocale", first(r, "place.view.totals").place.type);
            assertTrue(first(r, "place.view.totals").taxonName.contains("counted in the last 8 days"));
            exec("update place_view_total set counted = now() - interval 7 day where list_type = 'geolocale'");
            assertEquals("a week is the daily update's own limit", 0, real(check(), "place.view.totals"));
            // no place given and no place manager loaded: nothing to compare
            NumberChecks.setPlaceListForTests(null);
            r = check();
            assertEquals(list(r), 0, real(r, "place.view.totals"));
        } finally {
            NumberChecks.setPlaceListForTests(null);
            exec("drop table if exists place_view_total");
        }
    }

    /** The real differences of the other checks that are no known finding (the fixture has its own). */
    private static int before(CountCheck.Result r) {
        int n = 0;
        for (CountCheck.Mismatch m : r.mismatches) {
            if (m.isReal() && !"place.view.totals".equals(m.check) && !org.calacademy.antweb.util.CountInvariants.KNOWN_FINDINGS.contains(m.check)) ++n;
        }
        return n;
    }

    /** The alert counts the real differences outside the known findings, listed and unlisted; pending ones never. */
    public void testRealDifferencesOutsideTheKnownFindings() throws Exception {
        exec("update geolocale set specimen_count = specimen_count + 1 where id = " + MADAGASCAR);   // a place total that is wrong
        CountCheck.Result r = check();
        int all = r.real();
        int outside = r.realOutside(org.calacademy.antweb.util.CountInvariants.KNOWN_FINDINGS);
        assertTrue(list(r), outside >= 1 && outside <= all);
        int known = 0;
        for (CountCheck.Mismatch m : r.mismatches) if (m.isReal() && org.calacademy.antweb.util.CountInvariants.KNOWN_FINDINGS.contains(m.check)) ++known;
        assertEquals(all - known, outside);
        assertEquals("every check a known finding: nothing left", 0, r.realOutside(checks(r)));
        r.unlisted.put("api.taxa", 20);
        r.unlisted.put("place.totals.genus", 5);
        r.unlisted.put("place.totals.species (pending)", 7);
        assertEquals("unlisted ones by their check; pending ones never", outside + 5, r.realOutside(org.calacademy.antweb.util.CountInvariants.KNOWN_FINDINGS));
        assertEquals(java.util.Arrays.asList("api.taxa", "stats.nonants", "taxon.parents"), org.calacademy.antweb.util.CountInvariants.KNOWN_FINDINGS);
    }

    private static java.util.Set<String> checks(CountCheck.Result r) {
        java.util.Set<String> out = new java.util.HashSet<>();
        for (CountCheck.Mismatch m : r.mismatches) out.add(m.check);
        return out;
    }
}
