package test.org.calacademy.antweb.home;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.Map;

import junit.framework.TestCase;

import org.calacademy.antweb.home.OutlierAnswerDb;
import org.calacademy.antweb.home.OutlierDb;
import org.calacademy.antweb.home.OutlierReviewDb;
import org.calacademy.antweb.home.OutlierReviewDb.Filter;
import org.calacademy.antweb.home.OutlierReviewDb.Row;

import test.org.calacademy.antweb.util.NumbersTestDb;

import static test.org.calacademy.antweb.util.NumbersTestDb.exec;

/**
 * The data of the page "Possible distribution outliers" (OutlierReviewDb, possibleOutliers.do; Brian Fisher, proposal
 * of 2026-12-11; 2026-12-17: start with the extremes, so far records under 1,000 km are held back). On the numbers
 * fixture (NumbersTestDb, CI: MySQL 8.4) with specimen.issue added and made-up outlier rows:
 *
 *   Aphaenogaster occidentalis  mainly Nearctic   Florida   3,900 km  c1, c2 (group 1), c7 (group 2)
 *                                                 Texas     2,500 km  c3 (group 2)
 *   Aphaenogaster fulva         mainly Nearctic   Mexico    1,200 km  c4 (group 1)
 *                                                 Kansas      700 km  c5 (group 1): below the shown limit
 *   Ponera x                    mainly Malagasy   Kenya     the only specimen of its bioregion, c6 (group 2); on
 *                                                           the list of project madants
 */
public class OutlierReviewDbTest extends TestCase {

    private static final String OCC = "myrmicinaeaphaenogaster occidentalis";
    private static final String FULVA = "myrmicinaeaphaenogaster fulva";
    private static final String PONX = "ponerinaeponera x";
    private static final String FLORIDA = "25.76000,-80.68000";
    private static final String TEXAS = "30.30000,-97.70000";
    private static final String MEXICO = "19.40000,-99.10000";
    private static final String KANSAS = "39.00000,-98.00000";
    private static final String KENYA = "none:kenya";

    private Connection connection;
    private OutlierReviewDb db;
    private OutlierAnswerDb answers;

    private void taxon(String name, String subfamily, String genus) throws Exception {
        exec(connection, "insert into taxon (taxon_name, taxarank, status, family, subfamily, genus) values ('" + name
            + "', 'species', 'valid', 'formicidae', '" + subfamily + "', '" + genus + "')");
    }

    private void specimen(String code, String name, String bioregion, int group) throws Exception {
        exec(connection, "insert into specimen (code, taxon_name, status, family, bioregion, access_group) values ('" + code + "', '"
            + name + "', 'valid', 'formicidae', '" + bioregion + "', " + group + ")");
    }

    private void outlier(String code, String name, String place, String reason, Integer km, int group, Double lat, Double lon,
                         String country, String bioregion) throws Exception {
        specimen(code, name, bioregion, group);
        exec(connection, "update specimen set decimal_latitude = " + lat + ", decimal_longitude = " + lon + ", country = '" + country
            + "' where code = '" + code + "'");
        exec(connection, "insert into " + OutlierDb.TABLE + " (code, taxon_name, reason, km, nearest_code, group_id, computed, place,"
            + " latitude, longitude, country, bioregion) values ('" + code + "', '" + name + "', '" + reason + "', " + km + ", "
            + (km == null ? "null" : "'near1'") + ", " + group + ", now(), '" + place + "', " + lat + ", " + lon + ", '" + country + "', '"
            + bioregion + "')");
    }

    protected void setUp() throws Exception {
        connection = NumbersTestDb.connect();
        NumbersTestDb.fill(connection);
        exec(connection, "drop table if exists " + OutlierAnswerDb.TABLE);
        exec(connection, "drop table if exists " + OutlierReviewDb.FLAGGED);
        exec(connection, "drop table if exists " + OutlierDb.TABLE);
        exec(connection, "alter table specimen add column issue varchar(128), add column decimal_longitude double");
        new OutlierDb(connection).ensureSchema();
        db = new OutlierReviewDb(connection);
        answers = new OutlierAnswerDb(connection);
        taxon(OCC, "myrmicinae", "aphaenogaster");
        taxon(FULVA, "myrmicinae", "aphaenogaster");
        taxon(PONX, "ponerinae", "ponera");
        for (int i = 0; i < 5; i++) specimen("occ" + i, OCC, "Nearctic", 1);
        for (int i = 0; i < 4; i++) specimen("ful" + i, FULVA, "Nearctic", 1);
        for (int i = 0; i < 11; i++) specimen("pon" + i, PONX, "Malagasy", 2);
        outlier("c1", OCC, FLORIDA, "far", 3900, 1, 25.76, -80.68, "United States", "Nearctic");
        outlier("c2", OCC, FLORIDA, "far", 3900, 1, 25.76, -80.68, "United States", "Nearctic");
        outlier("c7", OCC, FLORIDA, "far", 3900, 2, 25.76, -80.68, "United States", "Nearctic");
        outlier("c3", OCC, TEXAS, "far", 2500, 2, 30.3, -97.7, "United States", "Nearctic");
        outlier("c4", FULVA, MEXICO, "far", 1200, 1, 19.4, -99.1, "Mexico", "Neotropical");
        outlier("c5", FULVA, KANSAS, "far", 700, 1, 39.0, -98.0, "United States", "Nearctic");
        outlier("c6", PONX, KENYA, "only in bioregion", null, 2, null, null, "Kenya", "Afrotropical");
        exec(connection, "insert into proj_taxon (project_name, taxon_name) values ('madants', '" + PONX + "')");
    }

    protected void tearDown() throws Exception {
        if (connection != null) {
            exec(connection, "drop table if exists " + OutlierAnswerDb.TABLE);
            exec(connection, "drop table if exists " + OutlierReviewDb.FLAGGED);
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

    private List<String> places(Filter f) throws Exception {
        return places(db.rows(f, 0));
    }

    /** When the list was last counted: the newest time of the rows; nothing before a count or when it found no row. */
    public void testWhenTheListWasLastCounted() throws Exception {
        exec(connection, "update " + OutlierDb.TABLE + " set computed = '2026-12-16 18:30:00'");
        exec(connection, "update " + OutlierDb.TABLE + " set computed = '2026-12-20 07:05:00' where code = 'c6'");
        assertEquals(java.sql.Timestamp.valueOf("2026-12-20 07:05:00"), db.lastCounted());
        exec(connection, "delete from " + OutlierDb.TABLE);
        assertNull("a count that found nothing leaves no time", db.lastCounted());
        exec(connection, "drop table " + OutlierDb.TABLE);
        assertNull("not counted on this server yet", db.lastCounted());
    }

    /** The farthest first, a place without a distance last; a far record under 1,000 km is not listed and not counted. */
    public void testTheShownLimitAndTheOrder() throws Exception {
        assertEquals(1000, OutlierReviewDb.SHOWN_KM);
        Filter f = new Filter();
        List<Row> rows = db.rows(f, 0);
        assertEquals(Arrays.asList(FLORIDA, TEXAS, MEXICO, KENYA), places(rows));
        Row florida = rows.get(0);
        assertEquals(OCC, florida.taxonName);
        assertEquals("far", florida.reason);
        assertEquals(Integer.valueOf(3900), florida.km);
        assertEquals("near1", florida.nearestCode);
        assertEquals(Arrays.asList("c1", "c2", "c7"), florida.codes);
        assertEquals("[1, 2]", florida.groups.toString());
        assertEquals("United States", florida.country);
        assertEquals("Nearctic", florida.bioregion);
        assertEquals(25.76, florida.lat, 0.0001);
        assertEquals(-80.68, florida.lon, 0.0001);
        assertNull(florida.answer);
        assertTrue(florida.isOpen());
        Row kenya = rows.get(3);
        assertEquals("only in bioregion", kenya.reason);
        assertNull(kenya.km);
        assertNull(kenya.lat);
        assertNull(kenya.nearestCode);

        OutlierReviewDb.Counts c = db.counts(f);
        assertEquals(4, c.places);
        assertEquals(6, c.specimens);
        assertEquals("Kansas, 700 km, waits below the limit", 1, db.heldBack(0));
        assertEquals(1, db.heldBack(1));
        assertEquals(0, db.heldBack(2));
        assertEquals("a limit on the places, not on the specimens", Arrays.asList(FLORIDA, TEXAS), places(db.rows(f, 2)));
        assertEquals(3, db.rows(f, 2).get(0).codes.size());
    }

    /** A curator's group: its places, and of a place shared with another group its own specimens. */
    public void testAGroupSeesItsOwnRecordsOnly() throws Exception {
        Filter f = new Filter();
        f.groupId = 1;
        List<Row> rows = db.rows(f, 0);
        assertEquals(Arrays.asList(FLORIDA, MEXICO), places(rows));
        assertEquals(Arrays.asList("c1", "c2"), rows.get(0).codes);
        assertEquals("[1]", rows.get(0).groups.toString());
        assertEquals(2, db.counts(f).places);
        assertEquals(3, db.counts(f).specimens);
        f.groupId = 2;
        assertEquals(Arrays.asList(FLORIDA, TEXAS, KENYA), places(f));
        f.groupId = 99;
        assertEquals(0, places(f).size());
        assertEquals(0, db.counts(f).places);
    }

    public void testEachFilter() throws Exception {
        Filter f = new Filter();
        f.bioregion = "Neotropical";
        assertEquals("the bioregion of the record", Arrays.asList(MEXICO), places(f));
        f = new Filter();
        f.country = "United States";
        assertEquals(Arrays.asList(FLORIDA, TEXAS), places(f));
        f = new Filter();
        f.subfamily = "ponerinae";
        assertEquals(Arrays.asList(KENYA), places(f));
        f = new Filter();
        f.genus = "aphaenogaster";
        assertEquals(Arrays.asList(FLORIDA, TEXAS, MEXICO), places(f));
        assertEquals(3, db.counts(f).places);
        f = new Filter();
        f.taxonName = FULVA;
        assertEquals(Arrays.asList(MEXICO), places(f));
        f = new Filter();
        f.project = "madants";
        assertEquals("the species is on the project's list", Arrays.asList(KENYA), places(f));
        f.project = "nosuchproject";
        assertEquals(0, places(f).size());
        f = new Filter();
        f.minKm = 2500;
        assertEquals("at least that far: a place without a distance is left out", Arrays.asList(FLORIDA, TEXAS), places(f));
        f.minKm = 2501;
        assertEquals(Arrays.asList(FLORIDA), places(f));
        f.minKm = 500;
        assertEquals("never below the shown limit", Arrays.asList(FLORIDA, TEXAS, MEXICO, KENYA), places(f));
        f = new Filter();
        f.country = "United States";
        f.groupId = 2;
        f.minKm = 3000;
        assertEquals("filters together", Arrays.asList(FLORIDA), places(f));
        assertEquals(1, db.counts(f).specimens);
        // a value with quotes is a value, not SQL
        f = new Filter();
        f.country = "x' or '1'='1";
        assertEquals(0, places(f).size());
    }

    /** "Species mainly in": the bioregion that holds most of the species' specimens, from one grouped query. */
    public void testTheMainBioregionOfASpecies() throws Exception {
        Map<String, String> main = db.mainBioregions();
        assertEquals("Nearctic", main.get(OCC));
        assertEquals("5 of its 6 specimens", "Nearctic", main.get(FULVA));
        assertEquals("Malagasy", main.get(PONX));
        assertEquals("only the species that have outlier rows", 3, main.size());
        Filter f = new Filter();
        f.mainBioregion = "Malagasy";
        assertEquals(Arrays.asList(KENYA), places(f));
        assertEquals(1, db.counts(f).places);
        f.mainBioregion = "Nearctic";
        assertEquals("the Mexican record is Neotropical, its species mainly Nearctic", Arrays.asList(FLORIDA, TEXAS, MEXICO), places(f));
        f.bioregion = "Neotropical";
        assertEquals(Arrays.asList(MEXICO), places(f));
        // a red-flagged specimen is not a record: with five more in the Neotropics, all red-flagged, fulva stays Nearctic
        for (int i = 0; i < 5; i++) specimen("fulred" + i, FULVA, "Neotropical", 1);
        exec(connection, "update specimen set flag = 'red' where code like 'fulred%'");
        assertEquals("Nearctic", db.mainBioregions().get(FULVA));
    }

    public void testOpenAnsweredAndAll() throws Exception {
        Filter f = new Filter();
        assertEquals("open is the default", OutlierReviewDb.OPEN, f.show);
        // before the first answer there is no answer table: everything is open, nothing answered, and no table is made
        assertFalse(answers.tableExists());
        f.show = OutlierReviewDb.ANSWERED;
        assertEquals(0, places(f).size());
        assertEquals(0, db.counts(f).places);
        f.show = OutlierReviewDb.ALL;
        assertEquals(4, places(f).size());
        assertEquals(2, db.openByGroup().size());
        assertFalse("reading made the answer table", answers.tableExists());

        answers.save(OCC, FLORIDA, OutlierAnswerDb.CORRECT, "seen", 7);
        answers.save(OCC, TEXAS, OutlierAnswerDb.UNSURE, "label?", 8);
        f.show = OutlierReviewDb.OPEN;
        List<Row> open = db.rows(f, 0);
        assertEquals("not sure stays open", Arrays.asList(TEXAS, MEXICO, KENYA), places(open));
        assertEquals(OutlierAnswerDb.UNSURE, open.get(0).answer);
        assertEquals("label?", open.get(0).note);
        assertEquals(8, open.get(0).answerLoginId);
        assertNotNull(open.get(0).answered);
        assertTrue(open.get(0).isOpen());
        assertEquals(3, db.counts(f).places);
        assertEquals(3, db.counts(f).specimens);
        f.show = OutlierReviewDb.ANSWERED;
        List<Row> answered = db.rows(f, 0);
        assertEquals(Arrays.asList(FLORIDA), places(answered));
        assertEquals(OutlierAnswerDb.CORRECT, answered.get(0).answer);
        assertEquals(7, answered.get(0).answerLoginId);
        assertFalse(answered.get(0).isOpen());
        f.show = OutlierReviewDb.ALL;
        assertEquals(4, places(f).size());
        // an answer for a place below the limit takes it off the held-back count
        assertEquals(1, db.heldBack(0));
        answers.save(FULVA, KANSAS, OutlierAnswerDb.CORRECT, null, 7);
        assertEquals(0, db.heldBack(0));
    }

    /** Administrators: open places by upload group, within the shown limit, the group with most first. */
    public void testOpenPlacesByGroup() throws Exception {
        Map<Integer, Integer> open = db.openByGroup();
        assertEquals("Florida, Texas and Kenya", Integer.valueOf(3), open.get(2));
        assertEquals("Florida and Mexico; Kansas is below the limit", Integer.valueOf(2), open.get(1));
        assertEquals(Integer.valueOf(2), open.keySet().iterator().next());
        answers.save(OCC, FLORIDA, OutlierAnswerDb.WRONG, null, 7);
        open = db.openByGroup();
        assertEquals(Integer.valueOf(2), open.get(2));
        assertEquals(Integer.valueOf(1), open.get(1));
    }

    /** The filters offer the values the listed rows hold, for a curator those of the group. */
    public void testTheValuesTheFiltersOffer() throws Exception {
        OutlierReviewDb.Options o = db.options(0, db.mainBioregions());
        assertEquals(Arrays.asList("Afrotropical", "Nearctic", "Neotropical"), o.bioregions);
        assertEquals(Arrays.asList("Kenya", "Mexico", "United States"), o.countries);
        assertEquals(Arrays.asList("myrmicinae", "ponerinae"), o.subfamilies);
        assertEquals(Arrays.asList("aphaenogaster", "ponera"), o.genera);
        assertEquals(Arrays.asList("madants"), o.projects);
        assertEquals(Arrays.asList("Malagasy", "Nearctic"), o.mainBioregions);
        o = db.options(1, db.mainBioregions());
        assertEquals(Arrays.asList("Nearctic", "Neotropical"), o.bioregions);
        assertEquals(Arrays.asList("Mexico", "United States"), o.countries);
        assertEquals(Arrays.asList("myrmicinae"), o.subfamilies);
        assertEquals(0, o.projects.size());
        assertTrue(db.hasSpecies(OCC));
        assertFalse(db.hasSpecies("myrmicinaeaphaenogaster nosuch"));
        assertFalse(db.hasSpecies(null));
        // the species of a listed specimen, for the link "Review" of a map's yellow dot
        String listed = null;
        try (java.sql.Statement st = connection.createStatement(); java.sql.ResultSet r = st.executeQuery("select code from " + OutlierDb.TABLE + " where taxon_name = '" + OCC + "' limit 1")) {
            if (r.next()) listed = r.getString(1);
        }
        assertNotNull(listed);
        assertEquals(OCC, db.speciesOfCode(listed));
        assertEquals("a code as a link writes it", OCC, db.speciesOfCode(" " + listed.toUpperCase() + " "));
        assertNull(db.speciesOfCode("nosuchcode"));
        assertNull(db.speciesOfCode(null));
    }

    /** An answer is for a row of distribution_outlier; a curator answers for the curator's own group only. */
    public void testAnAnswerIsCheckedAgainstTheListAndTheGroup() throws Exception {
        assertTrue(db.isListed(OCC, FLORIDA, 0));
        assertTrue(db.isListed(OCC, FLORIDA, 1));
        assertFalse(db.isListed(OCC, TEXAS, 1));
        assertFalse(db.isListed(OCC, "1.00000,1.00000", 0));
        assertFalse(db.isListed(null, FLORIDA, 0));

        assertFalse("another group's place", db.answer(false, 1, OCC, TEXAS, OutlierAnswerDb.CORRECT, null, 7, "ana").saved);
        assertFalse("a curator without a group", db.answer(false, 0, OCC, FLORIDA, OutlierAnswerDb.CORRECT, null, 7, "ana").saved);
        assertFalse("not a place of the list", db.answer(true, 0, OCC, "1.00000,1.00000", OutlierAnswerDb.CORRECT, null, 7, "ana").saved);
        assertFalse("not one of the three answers", db.answer(true, 0, OCC, FLORIDA, "maybe", null, 7, "ana").saved);
        assertFalse("nothing was stored", answers.tableExists());

        OutlierReviewDb.Result r = db.answer(false, 2, OCC, TEXAS, OutlierAnswerDb.UNSURE, " label? ", 8, "ben");
        assertTrue(r.saved);
        assertEquals(0, r.flagged);
        assertEquals(OutlierAnswerDb.UNSURE, answers.get(OCC, TEXAS).answer);
        assertEquals("label?", answers.get(OCC, TEXAS).note);
        assertEquals(8, answers.get(OCC, TEXAS).loginId);
        assertTrue("an administrator answers for any group", db.answer(true, 0, OCC, TEXAS, OutlierAnswerDb.CORRECT, null, 1, "admin").saved);
        assertEquals("correct and not sure flag nothing", "0", one("select count(*) from specimen where flag = 'red'"));
    }

    /**
     * A hand-made POST (Brian Fisher, 2026-12-23): a curator's answer is accepted only for an open place of the
     * curator's group within the shown limit; an administrator answers any listed place. A place that has an answer
     * (correct or wrong) takes no other answer from anyone until an administrator reopens it, which clears the flags.
     */
    public void testAnAnswerIsAcceptedOnlyForAnOpenPlaceWithinTheLimit() throws Exception {
        OutlierReviewDb.Result r = db.answer(false, 1, FULVA, KANSAS, OutlierAnswerDb.CORRECT, null, 7, "ana");
        assertFalse("700 km: below the shown limit, not on the curator's list", r.saved);
        assertEquals(OutlierReviewDb.NOT_LISTED, r.refused);
        assertFalse("nothing was stored", answers.tableExists());
        assertEquals(OutlierReviewDb.NOT_LISTED, db.answer(false, 1, OCC, TEXAS, OutlierAnswerDb.CORRECT, null, 7, "ana").refused);
        OutlierReviewDb limit1500 = new OutlierReviewDb(connection, 1500);
        assertFalse("1,200 km under a limit of 1,500", limit1500.answer(false, 1, FULVA, MEXICO, OutlierAnswerDb.CORRECT, null, 7, "ana").saved);
        assertTrue("the only specimen of a bioregion is always listed", limit1500.answer(false, 2, PONX, KENYA, OutlierAnswerDb.UNSURE, null, 8, "ben").saved);
        assertTrue("an administrator answers any listed place", db.answer(true, 0, FULVA, KANSAS, OutlierAnswerDb.CORRECT, null, 1, "admin").saved);

        r = db.answer(false, 1, OCC, FLORIDA, OutlierAnswerDb.WRONG, null, 7, "ana");
        assertTrue(r.saved);
        assertNull(r.refused);
        assertEquals(3, r.flagged);
        r = db.answer(false, 2, OCC, FLORIDA, OutlierAnswerDb.CORRECT, "it is fine", 8, "ben");
        assertFalse("an answered place takes no other answer", r.saved);
        assertEquals(OutlierReviewDb.ANSWERED_ALREADY, r.refused);
        r = db.answer(true, 0, OCC, FLORIDA, OutlierAnswerDb.CORRECT, null, 1, "admin");
        assertFalse("nor from an administrator, before Reopen", r.saved);
        assertEquals(OutlierReviewDb.ANSWERED_ALREADY, r.refused);
        assertEquals(OutlierAnswerDb.WRONG, answers.get(OCC, FLORIDA).answer);
        assertEquals(7, answers.get(OCC, FLORIDA).loginId);
        assertNull(answers.get(OCC, FLORIDA).note);
        assertEquals("the flags stay", "3", one("select count(*) from specimen where flag = 'red'"));
        assertFalse("wrong again flags nothing twice", db.answer(false, 1, OCC, FLORIDA, OutlierAnswerDb.WRONG, null, 7, "ana").saved);

        assertTrue(db.reopen(true, OCC, FLORIDA));
        assertEquals("Reopen cleared the flags first", "0", one("select count(*) from specimen where flag = 'red'"));
        assertTrue(db.answer(false, 2, OCC, FLORIDA, OutlierAnswerDb.CORRECT, null, 8, "ben").saved);

        assertTrue("not sure leaves the place open", db.answer(false, 2, OCC, TEXAS, OutlierAnswerDb.UNSURE, null, 8, "ben").saved);
        assertTrue("so it takes an answer", db.answer(false, 2, OCC, TEXAS, OutlierAnswerDb.CORRECT, null, 8, "ben").saved);
        assertEquals(OutlierAnswerDb.CORRECT, answers.get(OCC, TEXAS).answer);
    }

    /** "Wrong" red-flags exactly the specimens of that species at that place, with the reason, who and when. */
    public void testWrongRedFlagsTheSpecimensOfThatSpeciesAndPlace() throws Exception {
        OutlierReviewDb.Result r = db.answer(true, 0, OCC, FLORIDA, OutlierAnswerDb.WRONG, "a Florida label on a California ant", 1, "admin");
        assertTrue(r.saved);
        assertEquals(3, r.flagged);
        assertEquals(OutlierAnswerDb.WRONG, answers.get(OCC, FLORIDA).answer);
        assertEquals("c1,c2,c7", one("select group_concat(code order by code) from specimen where flag = 'red'"));
        String issue = one("select issue from specimen where code = 'c1'");
        String today = new java.text.SimpleDateFormat("yyyy-MM-dd").format(new Date());
        assertEquals("Distribution outlier: wrong identification or place (answered by admin, " + today + ")", issue);
        assertEquals("the other place of the species is not touched", null, one("select flag from specimen where code = 'c3'"));
        assertEquals("answered, so no longer open", Arrays.asList(TEXAS, MEXICO, KENYA), places(new Filter()));
    }

    /**
     * Brian Fisher, 2026-12-17: "if a place is evaluated for a species, it should apply to all the specimens at the
     * place". A curator answers for a place where the curator's group has a specimen; "wrong" then flags every
     * specimen of that species there, of every group, also one uploaded since the count.
     */
    public void testACuratorsWrongFlagsEverySpecimenOfThatSpeciesAtThePlace() throws Exception {
        specimen("c8", OCC, "Nearctic", 3);
        exec(connection, "update specimen set decimal_latitude = 25.76, decimal_longitude = -80.68, country = 'United States' where code = 'c8'");
        OutlierReviewDb.Result r = db.answer(false, 1, OCC, FLORIDA, OutlierAnswerDb.WRONG, null, 7, "ana");
        assertTrue(r.saved);
        assertEquals(4, r.flagged);
        assertEquals("c1,c2,c7,c8", one("select group_concat(code order by code) from specimen where flag = 'red'"));
    }

    /** An upload puts the group's specimens back without their flag: the answers "wrong" set it again. */
    public void testTheFlagsOfWrongAnswersAreSetAgainAfterAnUpload() throws Exception {
        db.answer(true, 0, OCC, FLORIDA, OutlierAnswerDb.WRONG, null, 1, "admin");
        // group 1 uploads: its specimens are deleted and inserted anew, unflagged; one new at Florida, one corrected
        exec(connection, "delete from specimen where access_group = 1");
        for (String code : new String[] {"c1", "c2", "c9"}) {
            specimen(code, OCC, "Nearctic", 1);
            exec(connection, "update specimen set decimal_latitude = 25.76, decimal_longitude = -80.68, country = 'United States' where code = '" + code + "'");
        }
        specimen("c10", OCC, "Nearctic", 1);
        exec(connection, "update specimen set decimal_latitude = 38.5, decimal_longitude = -121.7, country = 'United States' where code = 'c10'");
        specimen("c11", FULVA, "Nearctic", 1);
        exec(connection, "update specimen set decimal_latitude = 25.76, decimal_longitude = -80.68, country = 'United States' where code = 'c11'");
        exec(connection, "update specimen set flag = null, issue = null where code = 'c7'");

        assertEquals("the group's own: c1, c2 and the new c9", 3, db.reapplyWrong(1));
        assertEquals("c1,c2,c9", one("select group_concat(code order by code) from specimen where flag = 'red'"));
        String today = new java.text.SimpleDateFormat("yyyy-MM-dd").format(new Date());
        assertEquals("Distribution outlier: wrong identification or place (answered " + today + ")", one("select issue from specimen where code = 'c9'"));
        assertNull("corrected to another place", one("select flag from specimen where code = 'c10'"));
        assertNull("another species at the place", one("select flag from specimen where code = 'c11'"));
        assertNull("another group's specimen waits for that group's upload", one("select flag from specimen where code = 'c7'"));
        assertEquals("every group", 1, db.reapplyWrong(0));
        assertEquals("red", one("select flag from specimen where code = 'c7'"));
        assertEquals("nothing twice", 0, db.reapplyWrong(0));
    }

    /** Without answers there is nothing to set again, and no table is made. */
    public void testNothingIsSetAgainWithoutAnswers() throws Exception {
        assertEquals(0, db.reapplyWrong(1));
        assertFalse(answers.tableExists());
        db.answer(true, 0, OCC, FLORIDA, OutlierAnswerDb.CORRECT, null, 1, "admin");
        exec(connection, "update specimen set flag = null");
        assertEquals("a correct record flags nothing", 0, db.reapplyWrong(0));
    }

    /**
     * Reopen (administrators, Brian 2026-12-17): the answer is taken away, the place is open again, and the red
     * flags that answer set are taken away; a flag with another reason stays. A curator cannot reopen.
     */
    public void testAnAdministratorReopensAnAnswer() throws Exception {
        db.answer(true, 0, OCC, FLORIDA, OutlierAnswerDb.WRONG, null, 1, "admin");
        exec(connection, "update specimen set issue = 'latLonNotInCountryBounds' where code = 'c7'");
        assertFalse("a curator cannot reopen", db.reopen(false, OCC, FLORIDA));
        assertNotNull(answers.get(OCC, FLORIDA));
        assertTrue(db.reopen(true, OCC, FLORIDA));
        assertNull(answers.get(OCC, FLORIDA));
        assertEquals("only the flag of another reason stays", "c7", one("select group_concat(code order by code) from specimen where flag = 'red'"));
        assertNull(one("select issue from specimen where code = 'c1'"));
        assertTrue("open again", places(new Filter()).contains(FLORIDA));
        assertFalse("nothing to reopen", db.reopen(true, OCC, FLORIDA));
        db.answer(true, 0, OCC, TEXAS, OutlierAnswerDb.CORRECT, null, 1, "admin");
        assertTrue(db.reopen(true, OCC, TEXAS));
        assertNull(answers.get(OCC, TEXAS));
    }

    /**
     * The administrators' download of specimen records (Brian Fisher, 2026-12-23: a file of the listed specimens for a
     * working group, the Nearctic ants first): one record for each specimen of the filter's places, with the
     * specimen's own data and the nearest other record's place.
     */
    public void testTheSpecimenRecordsOfTheListedPlaces() throws Exception {
        exec(connection, "alter table specimen add column localityname varchar(255), add column collectedby varchar(128),"
            + " add column datecollectedstart varchar(32)");
        exec(connection, "update specimen set adm1 = 'Florida', localityname = 'Pinecrest', collectedby = 'B. Fisher', datecollectedstart = '1990-05-12',"
            + " ownedBy = 'CAS, San Francisco', museum = 'CASC' where code = 'c1'");
        specimen("near1", OCC, "Nearctic", 1);
        exec(connection, "update specimen set decimal_latitude = 38.5, decimal_longitude = -121.7, country = 'United States', adm1 = 'California',"
            + " localityname = 'Davis' where code = 'near1'");
        Filter f = new Filter();
        f.bioregion = "Nearctic";
        List<OutlierReviewDb.Record> records = db.specimens(f);
        List<String> codes = new ArrayList<>();
        for (OutlierReviewDb.Record r : records) codes.add(r.code);
        assertEquals("Florida's three, then Texas; Kansas waits below the limit, Mexico is Neotropical", Arrays.asList("c1", "c2", "c7", "c3"), codes);
        OutlierReviewDb.Record c1 = records.get(0);
        assertEquals(OCC, c1.taxonName);
        assertEquals("far", c1.reason);
        assertEquals(Integer.valueOf(3900), c1.km);
        assertEquals("near1", c1.nearestCode);
        assertNull(c1.answer);
        assertEquals("United States", c1.specimen.country);
        assertEquals("Florida", c1.specimen.adm1);
        assertEquals("Pinecrest", c1.specimen.locality);
        assertEquals(25.76, c1.specimen.lat, 0.0001);
        assertEquals(-80.68, c1.specimen.lon, 0.0001);
        assertEquals("B. Fisher", c1.specimen.collectedBy);
        assertEquals("1990-05-12", c1.specimen.dateCollected);
        assertEquals("CAS, San Francisco", c1.specimen.ownedBy);
        assertEquals("CASC", c1.specimen.museum);
        assertEquals("Nearctic", c1.specimen.bioregion);
        assertEquals(1, c1.specimen.groupId);
        assertEquals("United States", c1.nearest.country);
        assertEquals("California", c1.nearest.adm1);
        assertEquals("Davis", c1.nearest.locality);
        assertEquals(38.5, c1.nearest.lat, 0.0001);
        assertEquals(-121.7, c1.nearest.lon, 0.0001);
        assertEquals("each specimen has its own group", 2, records.get(2).specimen.groupId);

        // the other filters hold, and the answer of the place is on each of its specimens
        answers.save(OCC, TEXAS, OutlierAnswerDb.UNSURE, null, 8);
        f.groupId = 2;
        records = db.specimens(f);
        assertEquals(2, records.size());
        assertEquals("c7", records.get(0).code);
        assertEquals("c3", records.get(1).code);
        assertEquals(OutlierAnswerDb.UNSURE, records.get(1).answer);
        // the only specimen of a bioregion has no nearest record; a specimen deleted since the count keeps its row's place
        exec(connection, "delete from specimen where code = 'c6'");
        f = new Filter();
        f.bioregion = "Afrotropical";
        records = db.specimens(f);
        assertEquals(1, records.size());
        assertEquals("c6", records.get(0).code);
        assertNull(records.get(0).km);
        assertNull(records.get(0).nearest);
        assertEquals("Kenya", records.get(0).specimen.country);
        assertEquals(2, records.get(0).specimen.groupId);
        assertNull(records.get(0).specimen.locality);
    }

    private static OutlierReviewDb.Answered at(List<OutlierReviewDb.Answered> answered, String place) {
        for (OutlierReviewDb.Answered a : answered) if (a.place.equals(place)) return a;
        return null;
    }

    /**
     * Brian Fisher, 2026-12-23: Reopen must stay reachable. "Count again" leaves red-flagged specimens out, so a place
     * answered "wrong" is no row of distribution_outlier afterwards; the answer stays (and flags again at each upload),
     * and the page's list "Answered places" reads the answers table itself: every answered place, with how many
     * specimens its answer flags now, listed or not, for Reopen.
     */
    public void testAnAnsweredPlaceStaysReachableAfterARecount() throws Exception {
        assertEquals("no answers table, no error", 0, db.answered(0).size());
        db.answer(false, 1, OCC, FLORIDA, OutlierAnswerDb.WRONG, "label of another vial", 7, "ana");
        db.answer(false, 2, OCC, TEXAS, OutlierAnswerDb.CORRECT, null, 8, "ben");
        db.answer(false, 1, FULVA, MEXICO, OutlierAnswerDb.UNSURE, null, 7, "ana");
        List<OutlierReviewDb.Answered> all = db.answered(0);
        assertEquals("not sure is open, not answered", 2, all.size());
        OutlierReviewDb.Answered florida = at(all, FLORIDA);
        assertEquals(OCC, florida.taxonName);
        assertEquals(OutlierAnswerDb.WRONG, florida.answer);
        assertEquals("label of another vial", florida.note);
        assertEquals(7, florida.loginId);
        assertNotNull(florida.answered);
        assertEquals(3, florida.flaggedNow);
        assertTrue(florida.listed);
        assertEquals(0, at(all, TEXAS).flaggedNow);
        assertTrue(at(all, TEXAS).listed);
        // a curator: the answers for places of the curator's group, with the group's own specimens
        assertEquals(1, db.answered(1).size());
        assertEquals("c1 and c2", 2, at(db.answered(1), FLORIDA).flaggedNow);
        assertEquals(2, db.answered(2).size());
        assertEquals("c7", 1, at(db.answered(2), FLORIDA).flaggedNow);
        assertEquals(0, db.answered(99).size());

        // "Count again": the real recount (OutlierDb.fill) reads no red-flagged specimen
        exec(connection, "alter table specimen add column is_introduced tinyint default 0");
        new OutlierDb(connection).fill();
        assertFalse("Florida is no candidate any more", db.isListed(OCC, FLORIDA, 0));
        Filter f = new Filter();
        f.show = OutlierReviewDb.ALL;
        assertFalse("so the list above has no row for it", places(f).contains(FLORIDA));
        assertEquals("the recount keeps the answer", OutlierAnswerDb.WRONG, answers.get(OCC, FLORIDA).answer);
        assertEquals("and the flags", "3", one("select count(*) from specimen where flag = 'red'"));
        florida = at(db.answered(0), FLORIDA);
        assertNotNull("the answered list still has it", florida);
        assertFalse(florida.listed);
        assertEquals(3, florida.flaggedNow);
        assertEquals("the group's curators still see it, by their flagged specimens", 2, at(db.answered(1), FLORIDA).flaggedNow);
        assertNotNull(at(db.answered(2), FLORIDA));

        assertTrue("and Reopen works for a place that is not listed", db.reopen(true, OCC, FLORIDA));
        assertEquals("0", one("select count(*) from specimen where flag = 'red'"));
        assertNull(at(db.answered(0), FLORIDA));
        assertNull(answers.get(OCC, FLORIDA));
    }

    private void atFlorida(String code, int group) throws Exception {
        specimen(code, OCC, "Nearctic", group);
        exec(connection, "update specimen set decimal_latitude = 25.76, decimal_longitude = -80.68, country = 'United States' where code = '" + code + "'");
    }

    /**
     * Brian Fisher, 2026-12-23: an earlier flag or issue is kept. "Wrong" flags only a specimen that has no flag and
     * no issue text, says how many it left as they are, and records each specimen it flagged
     * (distribution_outlier_flagged), so Reopen clears exactly those.
     */
    public void testWrongLeavesAnEarlierFlagOrIssueAndRecordsWhatItFlagged() throws Exception {
        exec(connection, "update specimen set flag = 'yellow', issue = 'elevation out of range' where code = 'c1'");
        exec(connection, "update specimen set issue = 'curator: label checked' where code = 'c2'");
        OutlierReviewDb.Result r = db.answer(true, 0, OCC, FLORIDA, OutlierAnswerDb.WRONG, null, 1, "admin");
        assertTrue(r.saved);
        assertEquals("only c7 had neither flag nor issue", 1, r.flagged);
        assertEquals("c1 and c2", 2, r.leftAsIs);
        assertEquals("yellow", one("select flag from specimen where code = 'c1'"));
        assertEquals("elevation out of range", one("select issue from specimen where code = 'c1'"));
        assertNull(one("select flag from specimen where code = 'c2'"));
        assertEquals("curator: label checked", one("select issue from specimen where code = 'c2'"));
        assertEquals("red", one("select flag from specimen where code = 'c7'"));
        assertEquals("c7", one("select group_concat(code order by code) from " + OutlierReviewDb.FLAGGED
            + " where taxon_name = '" + OCC + "' and place = '" + FLORIDA + "'"));
        assertEquals(one("select issue from specimen where code = 'c7'"), one("select issue from " + OutlierReviewDb.FLAGGED + " where code = 'c7'"));
        assertNotNull(one("select flagged from " + OutlierReviewDb.FLAGGED + " where code = 'c7'"));

        assertTrue(db.reopen(true, OCC, FLORIDA));
        assertNull(one("select flag from specimen where code = 'c7'"));
        assertNull(one("select issue from specimen where code = 'c7'"));
        assertEquals("the earlier flag is kept", "yellow", one("select flag from specimen where code = 'c1'"));
        assertEquals("elevation out of range", one("select issue from specimen where code = 'c1'"));
        assertEquals("the earlier issue is kept", "curator: label checked", one("select issue from specimen where code = 'c2'"));
        assertEquals("the record of the answer is gone with it", "0", one("select count(*) from " + OutlierReviewDb.FLAGGED));
    }

    /** Reopen clears the specimens the answer recorded, where the reason still is the one it wrote, and nothing else. */
    public void testReopenClearsExactlyTheRecordedSpecimens() throws Exception {
        assertEquals(3, db.answer(true, 0, OCC, FLORIDA, OutlierAnswerDb.WRONG, null, 1, "admin").flagged);
        assertEquals(1, db.answer(true, 0, OCC, TEXAS, OutlierAnswerDb.WRONG, null, 1, "admin").flagged);
        // a specimen there red-flagged by someone else with a reason that begins like this tool's: not recorded
        atFlorida("c8", 3);
        exec(connection, "update specimen set flag = 'red', issue = '" + OutlierReviewDb.ISSUE + " (by hand)' where code = 'c8'");
        // a recorded specimen whose reason was rewritten since
        exec(connection, "update specimen set issue = 'latLonNotInCountryBounds' where code = 'c2'");
        assertTrue(db.reopen(true, OCC, FLORIDA));
        assertNull(one("select flag from specimen where code = 'c1'"));
        assertNull(one("select flag from specimen where code = 'c7'"));
        assertEquals("not recorded: not this answer's", "red", one("select flag from specimen where code = 'c8'"));
        assertEquals("another reason now", "red", one("select flag from specimen where code = 'c2'"));
        assertEquals("latLonNotInCountryBounds", one("select issue from specimen where code = 'c2'"));
        assertEquals("the other answer's flag stays", "red", one("select flag from specimen where code = 'c3'"));
        assertEquals("c3", one("select group_concat(code order by code) from " + OutlierReviewDb.FLAGGED));
    }

    /** The upload step records what it flags the same way and leaves a specimen with another flag or issue alone. */
    public void testTheUploadStepKeepsAnEarlierFlagAndRecordsWhatItFlags() throws Exception {
        db.answer(true, 0, OCC, FLORIDA, OutlierAnswerDb.WRONG, null, 1, "admin");
        // group 1 uploads: c1 as before, c2 comes with a flag of the upload's own checks, c9 is new there
        exec(connection, "delete from specimen where access_group = 1 and code in ('c1', 'c2')");
        atFlorida("c1", 1);
        atFlorida("c2", 1);
        atFlorida("c9", 1);
        exec(connection, "update specimen set flag = 'yellow', issue = 'upload check' where code = 'c2'");
        assertEquals("c1 and c9", 2, db.reapplyWrong(1));
        assertEquals("yellow", one("select flag from specimen where code = 'c2'"));
        assertEquals("upload check", one("select issue from specimen where code = 'c2'"));
        assertEquals("red", one("select flag from specimen where code = 'c9'"));
        assertEquals(one("select issue from specimen where code = 'c9'"), one("select issue from " + OutlierReviewDb.FLAGGED + " where code = 'c9'"));
        assertEquals(one("select issue from specimen where code = 'c1'"), one("select issue from " + OutlierReviewDb.FLAGGED + " where code = 'c1'"));
        assertTrue(db.reopen(true, OCC, FLORIDA));
        assertEquals("only the upload's own flag is left", "c2", one("select group_concat(code order by code) from specimen where flag is not null"));
        assertEquals("upload check", one("select issue from specimen where code = 'c2'"));
    }

    /** An upload runs in a transaction: the step makes no table there (CREATE TABLE would commit the upload). */
    public void testTheUploadStepMakesNoTable() throws Exception {
        answers.save(OCC, FLORIDA, OutlierAnswerDb.WRONG, null, 1);
        assertEquals("0", one("select count(*) from information_schema.tables where table_schema = database() and table_name = '" + OutlierReviewDb.FLAGGED + "'"));
        assertEquals("nothing can be recorded, so nothing is flagged", 0, db.reapplyWrong(1));
        assertEquals("0", one("select count(*) from specimen where flag = 'red'"));
        assertEquals("0", one("select count(*) from information_schema.tables where table_schema = database() and table_name = '" + OutlierReviewDb.FLAGGED + "'"));
    }

    /** A specimen filed under another name since the count, or red-flagged already for its own reason, is left alone. */
    public void testWrongLeavesAMovedOrAlreadyFlaggedSpecimenAlone() throws Exception {
        exec(connection, "update specimen set taxon_name = '" + FULVA + "' where code = 'c1'");
        exec(connection, "update specimen set flag = 'red', issue = 'latLonNotInCountryBounds' where code = 'c2'");
        assertEquals(1, db.flagWrong(OCC, FLORIDA, 0, "x"));
        assertEquals(null, one("select flag from specimen where code = 'c1'"));
        assertEquals("latLonNotInCountryBounds", one("select issue from specimen where code = 'c2'"));
        assertEquals("x", one("select issue from specimen where code = 'c7'"));
    }

    /**
     * The answers table in the shape of part 1 (key code), with rows: the page lists every place as open and reads
     * without an error, an answer is refused with the reason, and the upload step does nothing.
     */
    public void testAnAnswersTableInTheOldShapeWithRowsStopsNothing() throws Exception {
        exec(connection, "create table " + OutlierAnswerDb.TABLE + " (code varchar(128) not null, taxon_name varchar(128) not null,"
            + " answer varchar(10) not null, note varchar(500) null, login_id int not null default 0, answered datetime not null,"
            + " primary key (code))");
        exec(connection, "insert into " + OutlierAnswerDb.TABLE + " (code, taxon_name, answer, answered) values ('c1', '" + OCC + "', 'wrong', now())");
        Filter f = new Filter();
        assertEquals(Arrays.asList(FLORIDA, TEXAS, MEXICO, KENYA), places(f));
        assertEquals(4, db.counts(f).places);
        assertEquals(1, db.heldBack(0));
        assertEquals(2, db.openByGroup().size());
        f.show = OutlierReviewDb.ANSWERED;
        assertEquals(0, places(f).size());
        OutlierReviewDb.Result r = db.answer(true, 0, OCC, FLORIDA, OutlierAnswerDb.WRONG, null, 1, "admin");
        assertFalse(r.saved);
        assertEquals(OutlierReviewDb.OLD_SHAPE, r.refused);
        assertEquals("nothing was flagged", "0", one("select count(*) from specimen where flag = 'red'"));
        assertEquals("the upload step skips", 0, db.reapplyWrong(1));
        assertFalse(db.reopen(true, OCC, FLORIDA));
        assertEquals("the old row is kept", "1", one("select count(*) from " + OutlierAnswerDb.TABLE + " where code = 'c1'"));
    }

    /** The reason fits specimen.issue (128 characters) and holds nothing a page would read as HTML. */
    public void testTheReasonStoredWithTheRedFlag() throws Exception {
        Date day = new java.text.SimpleDateFormat("yyyy-MM-dd").parse("2026-12-17");
        assertEquals("Distribution outlier: wrong identification or place (answered by ana, 2026-12-17)", OutlierReviewDb.issue("ana", day));
        assertEquals("Distribution outlier: wrong identification or place (answered by scriptx, 2026-12-17)",
            OutlierReviewDb.issue("<script>'x\"&", day));
        StringBuilder longName = new StringBuilder();
        while (longName.length() < 200) longName.append("n");
        String issue = OutlierReviewDb.issue(longName.toString(), day);
        assertEquals(OutlierReviewDb.ISSUE_MAX, issue.length());
        assertTrue(issue, issue.endsWith("n, 2026-12-17)"));
        assertTrue(OutlierReviewDb.issue(null, day).contains("(answered by , 2026-12-17)"));
    }

    /** Before the first count there is nothing: no error, no table made. */
    public void testNothingIsListedBeforeTheFirstCount() throws Exception {
        exec(connection, "drop table " + OutlierDb.TABLE);
        assertFalse(db.ready());
        Filter f = new Filter();
        assertEquals(0, db.rows(f, 0).size());
        assertEquals(0, db.counts(f).places);
        assertEquals(0, db.heldBack(0));
        assertTrue(db.openByGroup().isEmpty());
        assertTrue(db.mainBioregions().isEmpty());
        assertEquals(0, db.options(0, db.mainBioregions()).countries.size());
        assertFalse(db.isListed(OCC, FLORIDA, 0));
        assertFalse(db.answer(true, 0, OCC, FLORIDA, OutlierAnswerDb.CORRECT, null, 1, "admin").saved);
        assertEquals(0, db.flagWrong(OCC, FLORIDA, 0, "x"));
        assertFalse(new OutlierDb(connection).tableExists());
    }
    /** One answer for a species in a whole country (Brian Fisher, 1 Jan 2027): every open place there, and nothing else. */
    public void testOneAnswerForASpeciesInAWholeCountry() throws Exception {
        Filter curator = new Filter();
        curator.groupId = 1;
        assertEquals("a curator: only the places with a specimen of the curator's group", 1,
            db.answerCountry(false, curator, OCC, "United States", "introduced", 7, "ana"));
        assertEquals(OutlierAnswerDb.CORRECT, answers.get(OCC, FLORIDA).answer);
        assertEquals("introduced", answers.get(OCC, FLORIDA).note);
        assertNull("the other group's place stays open", answers.get(OCC, TEXAS));
        Filter admin = new Filter();
        assertEquals("an administrator: the places still open; the answered one is left as it is", 1,
            db.answerCountry(true, admin, OCC, "United States", null, 9, "adm"));
        assertEquals(OutlierAnswerDb.CORRECT, answers.get(OCC, TEXAS).answer);
        assertEquals("the first answer stays", "introduced", answers.get(OCC, FLORIDA).note);
        assertNull("another species of the country", answers.get(FULVA, KANSAS));
        assertNull("another country", answers.get(FULVA, MEXICO));
        assertEquals("nothing is red-flagged by correct", "0", one("select count(*) from specimen where issue is not null"));
        assertEquals(0, db.answerCountry(true, admin, OCC, "Mexico", null, 9, "adm"));
        assertEquals(0, db.answerCountry(true, admin, OCC, "", null, 9, "adm"));
        assertEquals(0, db.answerCountry(true, admin, null, "United States", null, 9, "adm"));
    }
}
