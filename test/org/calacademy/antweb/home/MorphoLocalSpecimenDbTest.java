package test.org.calacademy.antweb.home;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;

import junit.framework.TestCase;

import org.calacademy.antweb.ListView;
import org.calacademy.antweb.home.ListRemovalLog;
import org.calacademy.antweb.home.MorphoLocalSpecimen;

import test.org.calacademy.antweb.util.NumbersTestDb;

import static test.org.calacademy.antweb.util.NumbersTestDb.*;

/**
 * A morphospecies needs a specimen from the place; a valid species does not (D-767, Brian Fisher, 1 Jan 2027: "a valid
 * species can be added based on a source outside of a speicmen (antcat, another publiation, another museum) but a
 * morphospecies requires a speicmen"). The daily step home.MorphoLocalSpecimen on the NumbersTestDb database.
 */
public class MorphoLocalSpecimenDbTest extends TestCase {

    private static final int LAND = 9921, SUB = 9922, REG = 9923, OTHER = 9924, STATE = 9925, NOLAND = 9926;
    private static final String GONE = "myrmicinaepheidole mlgone";       // a curator's entry, no specimen from Testland
    private static final String HERE = "myrmicinaepheidole mlhere";       // a specimen from Testland
    private static final String FLAGGED = "myrmicinaepheidole mlflag";    // only a red-flagged specimen from Testland
    private static final String ELSE = "myrmicinaepheidole mlelse";       // on Testland and Otherland; a specimen only from Otherland
    private static final String VALID = "myrmicinaepheidole mlvalid";     // a valid species, no specimen anywhere

    private Connection connection;

    @Override
    protected void setUp() throws Exception {
        connection = connect();
        fill(connection);
        ListRemovalLog.forgetSchema();
        ListRemovalLog.ensureSchema(connection);
        org.calacademy.antweb.home.CuratorEntryKept.ensureSchema(connection);
        // the table as the site makes it at start-up, not the fixture's copy
        exec("drop table if exists " + MorphoLocalSpecimen.TABLE);
        MorphoLocalSpecimen.forgetSchema();
        MorphoLocalSpecimen.ensureSchema(connection);
        for (String t : new String[] {"list_removal_log", MorphoLocalSpecimen.TABLE, "geolocale_taxon_kept"}) exec("delete from " + t);
        exec("insert into geolocale (id, name, georank, parent, is_valid, is_live) values"
            + " (" + LAND + ", 'Testland', 'country', 'Testsub', 1, 1), (" + SUB + ", 'Testsub', 'subregion', 'Testreg', 1, 1),"
            + " (" + REG + ", 'Testreg', 'region', null, 1, 1), (" + OTHER + ", 'Otherland', 'country', 'Testsub', 1, 1),"
            + " (" + STATE + ", 'Teststate', 'adm1', 'Testland', 1, 1), (" + NOLAND + ", 'Noland', 'country', 'Testsub', 1, 1)");
        for (String m : new String[] {GONE, HERE, FLAGGED, ELSE}) taxon(m, "morphotaxon");
        taxon(VALID, "valid");
        specimen("ml1", HERE, "Testland", "Teststate", null);
        specimen("ml2", FLAGGED, "Testland", "Teststate", "red");
        specimen("ml3", ELSE, "Otherland", null, null);
        specimen("ml4", GONE, "Otherland", null, null);   // the code lives on elsewhere
    }

    @Override
    protected void tearDown() throws Exception {
        if (connection != null) {
            for (String t : new String[] {"list_removal_log", MorphoLocalSpecimen.TABLE, "geolocale_taxon_kept"}) {
                try { exec("delete from " + t); } catch (Exception e) { /* not created in this run */ }
            }
            connection.close();
        }
    }

    private void exec(String sql) throws Exception { NumbersTestDb.exec(connection, sql); }

    private void taxon(String name, String status) throws Exception {
        exec("insert into taxon (taxon_name, taxarank, status, parent_taxon_name, family, subfamily, genus, species) values ('" + name
            + "', 'species', '" + status + "', '" + PHEIDOLE + "', 'formicidae', '" + MYRM + "', 'pheidole', '" + name.substring(name.indexOf(' ') + 1) + "')");
    }

    private void specimen(String code, String name, String country, String adm1, String flag) throws Exception {
        exec("insert into specimen (code, taxon_name, status, country, adm1, family, subfamily, genus, flag) values ('" + code + "', '" + name
            + "', 'morphotaxon', '" + country + "', " + (adm1 == null ? "null" : "'" + adm1 + "'") + ", 'formicidae', '" + MYRM + "', 'pheidole', "
            + (flag == null ? "null" : "'" + flag + "'") + ")");
    }

    private void entry(int place, String name, String source) throws Exception {
        exec("insert into geolocale_taxon (geolocale_id, taxon_name, source) values (" + place + ", '" + name + "', '" + source + "')");
    }

    private int count(String sql) throws Exception {
        try (Statement s = connection.createStatement(); ResultSet r = s.executeQuery(sql)) { r.next(); return r.getInt(1); }
    }

    private boolean onList(int place, String name) throws Exception {
        return count("select count(*) from geolocale_taxon where geolocale_id = " + place + " and taxon_name = '" + name + "'") == 1;
    }

    public void testAMorphospeciesWithoutASpecimenFromThePlaceLeavesItsList() throws Exception {
        entry(LAND, GONE, "speciesListTool");
        entry(LAND, HERE, "curator");
        entry(LAND, FLAGGED, "curator");
        entry(STATE, HERE, "curator");
        entry(STATE, GONE, "curator");
        MorphoLocalSpecimen.remove(connection);
        assertFalse("no specimen from Testland has the name", onList(LAND, GONE));
        assertFalse("nor from its state", onList(STATE, GONE));
        assertTrue("a specimen from Testland has it", onList(LAND, HERE));
        assertTrue("and from the state", onList(STATE, HERE));
        assertFalse("a red-flagged specimen is no evidence (D-754)", onList(LAND, FLAGGED));
        // every removal is recorded, with the job and the source the entry had
        assertEquals(1, count("select count(*) from list_removal_log where list_key = '" + LAND + "' and taxon_name = '" + GONE
            + "' and source = 'speciesListTool' and removed_by_job = '" + MorphoLocalSpecimen.JOB + "'"));
        assertEquals(3, count("select count(*) from list_removal_log where removed_by_job = '" + MorphoLocalSpecimen.JOB + "'"));
        // a second run removes and records nothing more
        MorphoLocalSpecimen.remove(connection);
        assertEquals(3, count("select count(*) from list_removal_log"));
    }

    public void testTheNameStaysRecognizedAfterItsOnlyEntryWent() throws Exception {
        entry(LAND, GONE, "curator");
        String vetted = "select count(*) from taxon a where a.taxon_name = '" + GONE + "' and " + ListView.vettedCondition("a");
        assertEquals(1, count(vetted));
        MorphoLocalSpecimen.remove(connection);
        assertFalse(onList(LAND, GONE));
        assertEquals("curation recognizes the code; specimens give its distribution", 1, count(vetted));
        // a morphospecies no curator ever entered is not recognized by this
        assertEquals(0, count("select count(*) from taxon a where a.taxon_name = '" + HERE + "' and " + ListView.vettedCondition("a")));
    }

    public void testAValidSpeciesKeepsACuratorsEntryWithoutASpecimen() throws Exception {
        entry(LAND, VALID, "curator");
        entry(STATE, VALID, "speciesListTool");
        MorphoLocalSpecimen.remove(connection);
        assertTrue(onList(LAND, VALID));
        assertTrue(onList(STATE, VALID));
        assertEquals(0, count("select count(*) from list_removal_log"));
    }

    public void testTheGenusRowMadeWithTheEntryGoesWhenNoSpeciesOfItIsLeft() throws Exception {
        String genus = "myrmicinaemlgenus", only = "myrmicinaemlgenus ml01";
        exec("insert into taxon (taxon_name, taxarank, status, parent_taxon_name, family, subfamily, genus) values ('" + genus
            + "', 'genus', 'valid', '" + MYRM + "', 'formicidae', '" + MYRM + "', 'mlgenus')");
        exec("insert into taxon (taxon_name, taxarank, status, parent_taxon_name, family, subfamily, genus, species) values ('" + only
            + "', 'species', 'morphotaxon', '" + genus + "', 'formicidae', '" + MYRM + "', 'mlgenus', 'ml01')");
        entry(LAND, only, "curator");
        entry(LAND, genus, "proxycurator");
        entry(LAND, GONE, "curator");
        entry(LAND, HERE, "curator");
        entry(LAND, PHEIDOLE, "proxycurator");
        MorphoLocalSpecimen.remove(connection);
        assertFalse(onList(LAND, only));
        assertFalse("no species of the genus is left on the list", onList(LAND, genus));
        assertTrue("Pheidole still has a species on the list", onList(LAND, PHEIDOLE));
        assertEquals(1, count("select count(*) from list_removal_log where taxon_name = '" + genus + "' and removed_by_job = '" + MorphoLocalSpecimen.JOB + "'"));
    }

    public void testAPlaceAntWebHasNoSpecimenFromIsLeftAlone() throws Exception {
        // Noland has no specimen at all in AntWeb, so the rule cannot tell which names were collected there
        entry(NOLAND, GONE, "speciesListTool");
        MorphoLocalSpecimen.remove(connection);
        assertTrue(onList(NOLAND, GONE));
    }

    public void testAStateLeftAloneHoldsItsCountrysRowDayAfterDay() throws Exception {
        // Emptystate has no specimen at all, so its curator's entry stands; the row it puts on the country stands with it
        exec("insert into geolocale (id, name, georank, parent, is_valid, is_live) values (9929, 'Emptystate', 'adm1', 'Testland', 1, 1)");
        entry(9929, GONE, "curator");
        entry(LAND, GONE, "proxycurator");
        entry(LAND, PHEIDOLE, "proxycurator");
        for (int day = 1; day <= 2; day++) {
            MorphoLocalSpecimen.remove(connection);
            assertTrue("state, day " + day, onList(9929, GONE));
            assertTrue("country, day " + day, onList(LAND, GONE));
            assertEquals("nothing recorded, day " + day, 0, count("select count(*) from list_removal_log"));
        }
    }

    public void testAGenusRowGoesOnTheSecondDayToo() throws Exception {
        String genus = "myrmicinaemlgenus", only = "myrmicinaemlgenus ml01";
        exec("insert into taxon (taxon_name, taxarank, status, parent_taxon_name, family, subfamily, genus) values ('" + genus
            + "', 'genus', 'valid', '" + MYRM + "', 'formicidae', '" + MYRM + "', 'mlgenus')");
        exec("insert into taxon (taxon_name, taxarank, status, parent_taxon_name, family, subfamily, genus, species) values ('" + only
            + "', 'species', 'morphotaxon', '" + genus + "', 'formicidae', '" + MYRM + "', 'mlgenus', 'ml01')");
        for (int day = 1; day <= 2; day++) {   // the same entry made again, as a curator could
            entry(LAND, only, "curator");
            entry(LAND, genus, "proxycurator");
            MorphoLocalSpecimen.remove(connection);
            assertFalse("species, day " + day, onList(LAND, only));
            assertFalse("genus, day " + day, onList(LAND, genus));
        }
        // the morphogenus stays curated through its recognized morphospecies
        assertEquals(1, count("select count(*) from taxon a where a.taxon_name = '" + genus + "' and " + ListView.vettedCondition("a")));
    }

    public void testTheNamedIslandAndRegionPlacesAreLeftAlone() throws Exception {
        // Borneo has a few specimens of its own, yet most of its fauna is recorded under Malaysia, Indonesia and Brunei;
        // each named place is left alone even with a specimen of another name recorded under it, and so are its states
        int id = 9930;
        for (String place : new String[] {"Borneo", "Micronesia", "Barrow Island", "Macaronesia"}) {
            int country = id++, state = id++;
            exec("insert into geolocale (id, name, georank, parent, is_valid, is_live) values (" + country + ", '" + place + "', 'country', 'Testsub', 1, 1),"
                + " (" + state + ", 'State of " + place + "', 'adm1', '" + place + "', 1, 1)");
            specimen("mlc" + country, HERE, place, "State of " + place, null);
            entry(country, GONE, "speciesListTool");
            entry(state, GONE, "curator");
            MorphoLocalSpecimen.remove(connection);
            assertTrue(place, onList(country, GONE));
            assertTrue(place + ", its state", onList(state, GONE));
        }
        assertEquals(0, count("select count(*) from list_removal_log"));
    }

    public void testAPlaceWhoseOnlySpecimensAreRedFlaggedIsNotLeftAlone() throws Exception {
        // AntWeb has specimens from Flagland, all red-flagged: no eligible specimen has the name, so the entry goes
        // ("they would need to be removed until somone looks at the specimen", Brian Fisher, 1 Jan 2027)
        exec("insert into geolocale (id, name, georank, parent, is_valid, is_live) values (9940, 'Flagland', 'country', 'Testsub', 1, 1)");
        specimen("ml10", FLAGGED, "Flagland", null, "red");
        entry(9940, FLAGGED, "curator");
        MorphoLocalSpecimen.remove(connection);
        assertFalse(onList(9940, FLAGGED));
        assertEquals(1, count("select count(*) from list_removal_log where list_key = '9940'"));
    }

    public void testACuratorsOwnEntryOnASubregionOrRegionStays() throws Exception {
        // specimens make no list rows for a morphospecies, so the lists below cannot say whether a specimen from the
        // subregion has the name: only the rows passed up (a proxy source) follow the places below
        entry(SUB, HERE, "curator");
        entry(REG, HERE, "speciesListTool");
        entry(SUB, GONE, "curator");
        MorphoLocalSpecimen.remove(connection);
        assertTrue("a specimen from Testland, no row on Testland's list", onList(SUB, HERE));
        assertTrue(onList(REG, HERE));
        assertTrue("a curator's own entry above the countries is not judged by this step", onList(SUB, GONE));
        assertEquals(0, count("select count(*) from list_removal_log"));
    }

    public void testAPlaceThatIsNotValidIsLeftAlone() throws Exception {
        // an old name of a place (D-PL-1 keeps it as a row that is not valid): its list is not judged
        exec("insert into geolocale (id, name, georank, parent, is_valid, is_live) values (9941, 'Oldland', 'country', 'Testsub', 0, 0)");
        specimen("ml11", HERE, "Oldland", null, null);
        entry(9941, GONE, "curator");
        MorphoLocalSpecimen.remove(connection);
        assertTrue(onList(9941, GONE));
    }

    public void testTheCuratedViewsWorkBeforeTheTableExists() throws Exception {
        // the minutes after a deploy: the start-up step has not run yet and the table is not there
        entry(LAND, HERE, "curator");
        exec("drop table " + MorphoLocalSpecimen.TABLE);
        MorphoLocalSpecimen.forgetSchema();
        String vetted = "select count(*) from taxon a where a.taxon_name = '" + HERE + "' and " + ListView.vettedCondition("a");
        assertEquals("by its list entry, as before D-767", 1, count(vetted));
        MorphoLocalSpecimen.ensureSchema(connection);
        assertEquals(1, count(vetted));
        assertEquals(1, count("select count(*) from information_schema.columns where table_schema = database() and table_name = '"
            + MorphoLocalSpecimen.TABLE + "' and column_name = 'taxon_name' and collation_name = (select collation_name from information_schema.columns"
            + " where table_schema = database() and table_name = 'taxon' and column_name = 'taxon_name')"));
    }

    public void testARemovalIsOnRecordBeforeTheNameIsWrittenAsRecognized() throws Exception {
        // without the log table the step stops with its error: the row stays and nothing is written as recognized
        entry(LAND, GONE, "curator");
        exec("rename table list_removal_log to list_removal_log_away");
        try {
            MorphoLocalSpecimen.remove(connection);
            fail("the step must stop when a removal cannot be recorded");
        } catch (java.sql.SQLException expected) {
            assertTrue(onList(LAND, GONE));
            assertEquals(0, count("select count(*) from " + MorphoLocalSpecimen.TABLE));
        } finally {
            exec("rename table list_removal_log_away to list_removal_log");
        }
    }

    public void testARegionIsHeldByACountryDirectlyUnderIt() throws Exception {
        exec("insert into geolocale (id, name, georank, parent, is_valid, is_live) values (9928, 'Directland', 'country', 'Testreg', 1, 1)");
        specimen("ml8", ELSE, "Directland", null, null);
        entry(9928, ELSE, "curator");
        entry(REG, ELSE, "proxycurator");
        MorphoLocalSpecimen.remove(connection);
        assertTrue("a country whose parent is the region holds the region's row", onList(REG, ELSE));
    }

    public void testTheRowsAboveGoWhenNoPlaceBelowHasTheName() throws Exception {
        entry(LAND, GONE, "curator");
        entry(SUB, GONE, "proxycurator");
        entry(REG, GONE, "proxycurator");
        entry(LAND, ELSE, "curator");
        entry(OTHER, ELSE, "curator");
        entry(SUB, ELSE, "proxycurator");
        entry(REG, ELSE, "proxycurator");
        entry(SUB, VALID, "proxycurator");
        MorphoLocalSpecimen.remove(connection);
        assertFalse(onList(SUB, GONE));
        assertFalse(onList(REG, GONE));
        assertFalse("no specimen from Testland", onList(LAND, ELSE));
        assertTrue("a specimen from Otherland", onList(OTHER, ELSE));
        assertTrue("Otherland still has it", onList(SUB, ELSE));
        assertTrue(onList(REG, ELSE));
        assertTrue("valid names are never touched", onList(SUB, VALID));
    }
    /** A state of an island country: its specimens may name the island only in island_country (review of #575). */
    public void testAStateOfAnIslandCountryCountsSpecimensFiledByIslandCountry() throws Exception {
        exec("insert into specimen (code, taxon_name, status, country, island_country, adm1, family, subfamily, genus) values"
            + " ('ml9', '" + GONE + "', 'morphotaxon', 'Mainland', 'Testland', 'Teststate', 'formicidae', '" + MYRM + "', 'pheidole')");
        entry(STATE, GONE, "curator");
        MorphoLocalSpecimen.remove(connection);
        assertTrue("a specimen from the state, filed by its island country, keeps the entry", onList(STATE, GONE));
    }

    /** Without the table of recognized names the daily step takes nothing and says so; it does not stop set 2 (review of #575). */
    public void testTheDailyStepLeavesEverythingWithoutItsTableAndFindsATableMadeSince() throws Exception {
        entry(LAND, GONE, "curator");
        exec("drop table " + MorphoLocalSpecimen.TABLE);
        MorphoLocalSpecimen.forgetSchema();
        assertEquals("morphospeciesWithoutLocalSpecimen: skipped, the table morphospecies_recognized is not there ", MorphoLocalSpecimen.remove(connection));
        assertTrue("nothing is taken", onList(LAND, GONE));
        assertEquals(0, count("select count(*) from list_removal_log"));
        // the table is there but this server never noted it (the start-up step ran on another connection, or failed after making it)
        MorphoLocalSpecimen.ensureSchema(connection);
        MorphoLocalSpecimen.forgetSchema();
        String line = MorphoLocalSpecimen.remove(connection);
        assertTrue(line, line.startsWith("morphospeciesWithoutLocalSpecimen: 1 on countries and states"));
        assertFalse(onList(LAND, GONE));
    }
}
