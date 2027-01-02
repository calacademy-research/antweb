package test.org.calacademy.antweb.home;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import junit.framework.TestCase;

import org.calacademy.antweb.curate.OutlierRules;
import org.calacademy.antweb.home.OutlierDb;

import test.org.calacademy.antweb.util.NumbersTestDb;

import static test.org.calacademy.antweb.util.NumbersTestDb.exec;

/**
 * Species distribution outliers read from the database (OutlierDb; Brian Fisher, proposal of 2026-12-11, start 1,000 km
 * and 10 specimens) on the numbers fixture (NumbersTestDb, CI: MySQL 8.4) with the columns the job reads added
 * (specimen.decimal_longitude, is_introduced; taxon.country) and made-up records of five species:
 *
 *   Aphaenogaster occidentalis  described from the United States; 6 records in California, Oregon and British Columbia
 *                               and CASENT8364515 from Pinecrest, Florida: the fixed example, which must be found.
 *                               A second Florida record is red-flagged (not a record), one is filed under a
 *                               morphospecies of the genus (not judged).
 *   Aphaenogaster mexicana      a synonym of it was described from Mexico (AntCat's type locality): a far record
 *                               in Mexico is found all the same, the country plays no part (Brian, 2026-12-17).
 *   Aphaenogaster vaga          a far record in Hawaii, where its specimens are marked introduced, and a far record
 *                               in Fiji, which Fiji's list marks introduced: neither is an outlier.
 *   Aphaenogaster sola          11 records without coordinates in the Nearctic and one in the Afrotropical: the only
 *                               specimen of its bioregion.
 *   a bee                       far records of a specimen that is not an ant are not judged.
 */
public class OutlierDbTest extends TestCase {

    private static final String G = "myrmicinaeaphaenogaster";
    private static final String OCC = G + " occidentalis";
    private static final String MEX = G + " mexicana";
    private static final String VAGA = G + " vaga";
    private static final String SOLA = G + " sola";

    private Connection connection;

    private void taxon(String name, String rank, String status, String currentValidName, String country) throws Exception {
        exec(connection, "insert into taxon (taxon_name, taxarank, status, family, subfamily, fossil, current_valid_name, country) values ('"
            + name + "', '" + rank + "', '" + status + "', 'formicidae', 'myrmicinae', 0, "
            + (currentValidName == null ? "null" : "'" + currentValidName + "'") + ", " + (country == null ? "null" : "'" + country + "'") + ")");
    }

    private int n = 0;

    private void specimens(String prefix, int count, String name, Double lat, Double lon, String country, String bioregion, int group)
            throws Exception {
        for (int i = 0; i < count; i++) specimen(prefix + (++n), name, lat, lon, country, bioregion, group);
    }

    private void specimen(String code, String name, Double lat, Double lon, String country, String bioregion, int group) throws Exception {
        exec(connection, "insert into specimen (code, taxon_name, status, family, subfamily, decimal_latitude, decimal_longitude, country,"
            + " bioregion, access_group) values ('" + code + "', '" + name + "', 'valid', 'formicidae', 'myrmicinae', "
            + lat + ", " + lon + ", '" + country + "', '" + bioregion + "', " + group + ")");
    }

    protected void setUp() throws Exception {
        connection = NumbersTestDb.connect();
        NumbersTestDb.fill(connection);
        exec(connection, "drop table if exists " + OutlierDb.TABLE);
        exec(connection, "alter table specimen add column decimal_longitude double, add column is_introduced tinyint default 0");
        exec(connection, "alter table taxon add column country varchar(128)");
        taxon(G, "genus", "valid", G, null);

        taxon(OCC, "species", "valid", OCC, "United States");
        specimens("occ", 3, OCC, 38.5, -121.7, "United States", "Nearctic", 1);    // Davis, California
        specimens("occ", 2, OCC, 44.0, -121.3, "United States", "Nearctic", 1);    // Oregon
        specimens("occ", 1, OCC, 49.3, -123.1, "Canada", "Nearctic", 2);           // British Columbia
        specimen("casent8364515", OCC, 25.76, -80.68, "United States", "Nearctic", 21);   // Pinecrest, Florida
        specimen("redfl", OCC, 27.9, -82.4, "United States", "Nearctic", 1);
        exec(connection, "update specimen set flag = 'red' where code = 'redfl'");
        taxon(G + " mg01", "species", "morphotaxon", G + " mg01", null);
        specimens("mg", 5, G + " mg01", 38.5, -121.7, "United States", "Nearctic", 1);
        specimen("mgfar", G + " mg01", 25.76, -80.68, "United States", "Nearctic", 1);

        taxon(MEX, "species", "valid", MEX, "United States");
        taxon(G + " azteca", "species", "synonym", MEX, "Mexico (Veracruz)");
        specimens("mex", 4, MEX, 38.5, -121.7, "United States", "Nearctic", 1);

        taxon(VAGA, "species", "valid", VAGA, "United States");
        specimens("vaga", 4, VAGA, 38.5, -121.7, "United States", "Nearctic", 1);
        specimen("vagahi", VAGA, 21.3, -157.8, "Hawaii", "Oceania", 1);
        exec(connection, "update specimen set is_introduced = 1 where code = 'vagahi'");
        specimen("vagafj", VAGA, -17.7, 178.0, "Fiji", "Oceania", 1);
        exec(connection, "insert into geolocale (id, name, georank, parent, is_valid, is_live) values (30, 'Fiji', 'country', 'Melanesia', 1, 1)");
        exec(connection, "insert into geolocale_taxon (geolocale_id, taxon_name, is_introduced, source) values (30, '" + VAGA + "', 1, 'specimen')");

        taxon(SOLA, "species", "valid", SOLA, null);
        specimens("sola", 11, SOLA, null, null, "United States", "Nearctic", 1);
        specimen("solake", SOLA, null, null, "Kenya", "Afrotropical", 3);

        exec(connection, "insert into taxon (taxon_name, taxarank, status, family, subfamily, fossil, current_valid_name) values"
            + " ('apinaeapis mellifera', 'species', 'valid', 'apidae', 'apinae', 0, 'apinaeapis mellifera')");
        for (int i = 0; i < 4; i++) exec(connection, "insert into specimen (code, taxon_name, status, family, decimal_latitude, decimal_longitude,"
            + " country, bioregion, access_group) values ('bee" + i + "', 'apinaeapis mellifera', 'valid', 'apidae', 38.5, -121.7, 'United States', 'Nearctic', 1)");
        exec(connection, "insert into specimen (code, taxon_name, status, family, decimal_latitude, decimal_longitude, country, bioregion, access_group)"
            + " values ('beefar', 'apinaeapis mellifera', 'valid', 'apidae', 25.76, -80.68, 'United States', 'Nearctic', 1)");
    }

    protected void tearDown() throws Exception {
        if (connection != null) {
            exec(connection, "drop table if exists " + OutlierDb.TABLE);
            connection.close();
        }
    }

    private static Map<String, OutlierDb.Row> byCode(List<OutlierDb.Row> rows) {
        Map<String, OutlierDb.Row> m = new HashMap<>();
        for (OutlierDb.Row r : rows) m.put(r.code, r);
        return m;
    }

    public void testTheFloridaRecordAndTheOnlySpecimenOfABioregionAreFound() throws Exception {
        List<OutlierDb.Row> rows = new OutlierDb(connection).compute();
        Map<String, OutlierDb.Row> found = byCode(rows);
        assertEquals(found.keySet().toString(), 2, rows.size());

        OutlierDb.Row fl = found.get("casent8364515");
        assertNotNull("the fixed example", fl);
        assertEquals(OCC, fl.taxonName);
        assertEquals(OutlierRules.FAR, fl.reason);
        assertTrue("" + fl.km, fl.km > 3500 && fl.km < 4200);
        assertTrue("a specimen of the nearest place, Davis: " + fl.nearestCode, fl.nearestCode.matches("occ[123]"));
        assertEquals(21, fl.groupId);

        OutlierDb.Row kenya = found.get("solake");
        assertNotNull(kenya);
        assertEquals(OutlierRules.ONLY_IN_BIOREGION, kenya.reason);
        assertNull(kenya.km);
        assertNull(kenya.nearestCode);
        assertEquals(3, kenya.groupId);
    }

    /**
     * Brian Fisher, 1 Jan 2027 (Lepisiota capensis, established in Madagascar, was listed at 18 places): "we need to
     * ignore introduced species from the check"; "a species on the Introduced ants list is left out of the check
     * everywhere".
     */
    public void testASpeciesOnTheIntroducedAntsListIsNotJudgedAnywhere() throws Exception {
        assertNotNull("listed before", byCode(new OutlierDb(connection).compute()).get("casent8364515"));
        exec(connection, "insert into proj_taxon (project_name, taxon_name, source) values ('introducedants', '" + OCC + "', 'curator')");
        List<OutlierDb.Row> rows = new OutlierDb(connection).compute();
        for (OutlierDb.Row row : rows) assertFalse(row.code + " of a species on the Introduced ants list", OCC.equals(row.taxonName));
        assertNotNull("the other species are judged as before", byCode(rows).get("solake"));
        // another project's list leaves nothing out
        exec(connection, "delete from proj_taxon where project_name = 'introducedants'");
        exec(connection, "insert into proj_taxon (project_name, taxon_name, source) values ('bayareaants', '" + OCC + "', 'curator')");
        assertNotNull(byCode(new OutlierDb(connection).compute()).get("casent8364515"));
    }

    public void testWhatIsNotAnOutlier() throws Exception {
        Map<String, OutlierDb.Row> found = byCode(new OutlierDb(connection).compute());
        assertNull("a red-flagged specimen is not listed", found.get("redfl"));
        assertNull("a morphospecies is not judged", found.get("mgfar"));
        assertNull("specimens marked introduced there", found.get("vagahi"));
        assertNull("the country's list marks the species introduced", found.get("vagafj"));
        assertNull("not an ant", found.get("beefar"));
    }

    public void testARedFlaggedRecordIsNotOneOfTheSpeciesPlaces() throws Exception {
        // with its flag gone the second Florida record is 300 km from the first: two places next to each other, no outlier
        exec(connection, "update specimen set flag = null where code = 'redfl'");
        Map<String, OutlierDb.Row> found = byCode(new OutlierDb(connection).compute());
        assertNull(found.get("casent8364515"));
        assertNull(found.get("redfl"));
    }

    public void testEverySpecimenOfAnOutlierPlaceHasARow() throws Exception {
        // a second specimen at Pinecrest (fewer than the 6 elsewhere): both are listed, each under its own upload group
        specimen("casent8364516", OCC, 25.76, -80.68, "United States", "Nearctic", 1);
        Map<String, OutlierDb.Row> found = byCode(new OutlierDb(connection).compute());
        assertNotNull(found.get("casent8364515"));
        assertNotNull(found.get("casent8364516"));
        assertEquals(1, found.get("casent8364516").groupId);
    }

    /** 2026-12-17: a row says where its place is, so the list can be filtered and an answer can be given for a place. */
    public void testARowCarriesItsPlace() throws Exception {
        Map<String, OutlierDb.Row> found = byCode(new OutlierDb(connection).compute());
        OutlierDb.Row fl = found.get("casent8364515");
        assertEquals(25.76, fl.lat, 0.0001);
        assertEquals(-80.68, fl.lon, 0.0001);
        assertEquals("United States", fl.country);
        assertEquals("Nearctic", fl.bioregion);
        assertEquals("25.76000,-80.68000", fl.place);
        OutlierDb.Row kenya = found.get("solake");
        assertNull(kenya.lat);
        assertEquals("a place without coordinates is its country", "none:kenya", kenya.place);
        assertEquals("25.76000,-80.68000", OutlierDb.placeKey(25.76, -80.68, "x"));
        assertEquals("-0.50000,179.12346", OutlierDb.placeKey(-0.5, 179.123456, null));
        assertEquals("none:", OutlierDb.placeKey(null, null, null));
    }

    /** The table of 2026-12-16 had no place columns: it holds nothing that cannot be counted again, so it is made anew. */
    public void testAnOlderTableIsReplacedByFill() throws Exception {
        exec(connection, "create table " + OutlierDb.TABLE + " (code varchar(128) not null primary key, taxon_name varchar(128) not null,"
            + " reason varchar(20) not null, km int null, nearest_code varchar(128) null, group_id int not null default 0, computed datetime null)");
        exec(connection, "insert into " + OutlierDb.TABLE + " (code, taxon_name, reason, group_id) values ('old1', 'x', 'far', 1)");
        OutlierDb db = new OutlierDb(connection);
        assertEquals(2, db.fill());
        try (Statement s = connection.createStatement();
             ResultSet r = s.executeQuery("select place, latitude, longitude, country, bioregion from " + OutlierDb.TABLE + " where code = 'casent8364515'")) {
            assertTrue(r.next());
            assertEquals("25.76000,-80.68000", r.getString(1));
            assertEquals(25.76, r.getDouble(2), 0.0001);
            assertEquals(-80.68, r.getDouble(3), 0.0001);
            assertEquals("United States", r.getString(4));
            assertEquals("Nearctic", r.getString(5));
        }
        assertNotNull("counts read the new table", db.counts());
    }

    public void testFillCreatesTheTableAndReplacesItsRows() throws Exception {
        OutlierDb db = new OutlierDb(connection);
        assertFalse(db.tableExists());
        assertEquals(2, db.fill());
        assertTrue(db.tableExists());
        exec(connection, "insert into " + OutlierDb.TABLE + " (code, taxon_name, reason, group_id, computed, place) values ('old1', 'x', 'far', 1, now(), 'p')");
        // the record corrected since the last run (as on production after 11 December): its row is gone
        exec(connection, "update specimen set taxon_name = '" + G + " mg01' where code = 'casent8364515'");
        assertEquals(1, db.fill());
        try (Statement s = connection.createStatement();
             ResultSet r = s.executeQuery("select code, taxon_name, reason, km, nearest_code, group_id, computed from " + OutlierDb.TABLE)) {
            assertTrue(r.next());
            assertEquals("solake", r.getString(1));
            assertEquals(SOLA, r.getString(2));
            assertEquals(OutlierRules.ONLY_IN_BIOREGION, r.getString(3));
            r.getInt(4);
            assertTrue(r.wasNull());
            assertNull(r.getString(5));
            assertEquals(3, r.getInt(6));
            assertNotNull(r.getTimestamp(7));
            assertFalse(r.next());
        }
        assertTrue("the caller's auto-commit is put back", connection.getAutoCommit());
    }

    /** The "one count before building" of the proposal: total, by reason, by subfamily, by upload group. */
    public void testCountsOfTheStoredRows() throws Exception {
        OutlierDb db = new OutlierDb(connection);
        assertNull("not computed yet: no table", db.counts());
        exec(connection, "replace into ant_group (id, name) values (21, 'Florida Museum'), (3, 'Nairobi')");
        exec(connection, "insert into taxon (taxon_name, taxarank, status, family, subfamily, fossil) values"
            + " ('ponerinaeponera far', 'species', 'valid', 'formicidae', 'ponerinae', 0)");
        specimens("pon", 3, "ponerinaeponera far", 38.5, -121.7, "United States", "Nearctic", 1);
        specimen("ponfar1", "ponerinaeponera far", -33.9, 18.4, "South Africa", "Afrotropical", 21);
        assertEquals(3, db.fill());
        OutlierDb.Counts c = db.counts();
        assertEquals(3, c.total);
        assertNotNull(c.computed);
        assertEquals("{far=2, only in bioregion=1}", c.byReason.toString());
        assertEquals("the largest first, then by name", "{myrmicinae=2, ponerinae=1}", c.bySubfamily.toString());
        assertEquals("{Florida Museum (21)=2, Nairobi (3)=1}", c.byGroup.toString());
        // 2026-12-16, after the first count on staging (4,164 specimens): curators work by species and place, and the
        // distances show what a higher limit would leave
        assertEquals("species", 3, c.species);
        assertEquals("places", 3, c.places);
        assertEquals("{2,000 to 5,000 km=1, more than 5,000 km=1}", c.byDistance.toString());
        assertEquals("one specimen each: by name", "[" + OCC + ", " + SOLA + ", ponerinaeponera far]", c.bySpecies.keySet().toString());
        exec(connection, "insert into " + OutlierDb.TABLE + " (code, taxon_name, reason, km, nearest_code, group_id, computed, place)"
            + " values ('ponfar2', 'ponerinaeponera far', 'far', 1500, 'pon1', 21, now(), 'p2')");
        OutlierDb.Counts more = db.counts();
        assertEquals("the species with most specimens first", "ponerinaeponera far", more.bySpecies.keySet().iterator().next());
        assertEquals("{1,000 to 2,000 km=1, 2,000 to 5,000 km=1, more than 5,000 km=1}", more.byDistance.toString());
        exec(connection, "delete from " + OutlierDb.TABLE + " where code = 'ponfar2'");
        // a group that is gone keeps its number; an empty table is a count of nothing, with no date
        exec(connection, "delete from ant_group where id = 3");
        assertEquals("{Florida Museum (21)=2, group 3=1}", db.counts().byGroup.toString());
        exec(connection, "delete from " + OutlierDb.TABLE);
        c = db.counts();
        assertEquals(0, c.total);
        assertNull(c.computed);
        assertTrue(c.byReason.isEmpty());
    }

    /** Until 2026-12-17 the country of a type locality (AntCat) explained a record in it. */
    public void testTheCountryOfTheTypeLocalityPlaysNoPart() throws Exception {
        specimen("mexfar", MEX, 19.2, -96.1, "Mexico", "Neotropical", 1);
        Map<String, OutlierDb.Row> found = byCode(new OutlierDb(connection).compute());
        assertNotNull("described from Mexico, and still far from the species' other records", found.get("mexfar"));
        assertEquals(OutlierRules.FAR, found.get("mexfar").reason);
        assertTrue(found.get("mexfar").nearestCode.startsWith("mex"));
    }
    /** A subspecies of a species on the Introduced ants list is left out with it (review of #577). */
    public void testASubspeciesOfAListedSpeciesIsNotJudged() throws Exception {
        String sub = OCC + " borealis";
        exec(connection, "insert into taxon (taxon_name, taxarank, status, family, subfamily, fossil, current_valid_name) values ('" + sub
            + "', 'subspecies', 'valid', 'formicidae', 'myrmicinae', 0, '" + sub + "')");
        specimens("sub", 4, sub, 38.5, -121.7, "United States", "Nearctic", 1);
        specimen("subfar", sub, 25.76, -80.68, "United States", "Nearctic", 1);
        assertNotNull("judged while its species is not on the list", byCode(new OutlierDb(connection).compute()).get("subfar"));
        exec(connection, "insert into proj_taxon (project_name, taxon_name, source) values ('introducedants', '" + OCC + "', 'curator')");
        List<OutlierDb.Row> rows = new OutlierDb(connection).compute();
        assertNull("the subspecies of a listed species", byCode(rows).get("subfar"));
        assertNotNull("another species is judged as before", byCode(rows).get("solake"));
    }
}
