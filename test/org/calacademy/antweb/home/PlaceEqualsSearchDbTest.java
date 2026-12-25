package test.org.calacademy.antweb.home;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.List;

import junit.framework.TestCase;

import org.calacademy.antweb.home.PlaceImageCountDb;
import org.calacademy.antweb.home.PlaceSpecimens;
import org.calacademy.antweb.home.PlaceTotals;
import org.calacademy.antweb.search.AdvancedSearch;
import org.calacademy.antweb.search.AdvancedSearchResults;
import org.calacademy.antweb.search.SearchTally;

import test.org.calacademy.antweb.util.NumbersTestDb;

import static test.org.calacademy.antweb.util.NumbersTestDb.exec;

/**
 * The place page equals the search (Brian Fisher, 24 Dec 2026 07:05 and 07:21): "'(indet)' and uncurated morphospecies
 * count as specimens; red-flagged specimens and non-ants never do. The place page must equal the search for the same
 * place ... Correct everything on the page that uses the same count: Specimens, Imaged specimens and the specimens by
 * subfamily. The species, genera and subfamily numbers do not change." "One rule for every kind of place." "Unrecognized
 * names: their specimens count on place pages, so that the page equals the search. They never count as species."
 * "Projects: take out red-flagged specimens, nothing else." "Specimens identified only to family: give them their own
 * row in 'specimens by subfamily', so that the rows add up to the total."
 *
 * One set of twelve specimens in a country, a state of it, a bioregion and a museum: three of a valid species on the
 * place's list (one imaged, one with a label image only), one red-flagged (imaged), two of a morphospecies no curator
 * listed (one imaged), an "(indet)" (imaged), an unrecognized and an unidentifiable name, one identified only to family
 * (imaged) and a bee (imaged). The page counts 10 specimens and 4 imaged, as the search does; until this change the
 * country and the state counted 3 and 1 (only the listed name), with the red-flagged one 4.
 */
public class PlaceEqualsSearchDbTest extends TestCase {

    static final int COUNTRY = 9001, STATE = 9002, SUBREGION = 9003;
    static final String PM = "myrmicinaepheidole megacephala";

    private Connection connection;
    private int imageId = 7000;

    private void specimen(String code, String subfamily, String genus, String species, String status, String family, String flag, String shots) throws Exception {
        exec(connection, "insert into specimen (code, taxon_name, status, country, adm1, museum, bioregion, family, subfamily, genus, species, flag, access_group) values ('"
            + code + "', '" + subfamily + genus + " " + species + "', '" + status + "', 'Testland', 'Northstate', 'TSTM', 'Testbio', '" + family + "', '"
            + subfamily + "', '" + genus + "', '" + species + "', " + (flag == null ? "null" : "'" + flag + "'") + ", 1)");
        for (char shot : shots.toCharArray()) exec(connection, "insert into image (id, image_of_id, shot_type, artist) values (" + (++imageId) + ", '" + code + "', '" + shot + "', 1)");
    }

    @Override
    protected void setUp() throws Exception {
        connection = NumbersTestDb.connect();
        NumbersTestDb.create(connection);
        PlaceTotals.clearColumnLengths();
        exec(connection, "alter table specimen add column type_status varchar(64), add column toc varchar(64), add column adm2 varchar(64),"
            + " add column localityname varchar(64), add column life_stage varchar(64), add column subcaste varchar(64), add column medium varchar(64),"
            + " add column specimennotes varchar(64), add column created datetime, add column habitat varchar(64), add column microhabitat varchar(64),"
            + " add column collectedby varchar(64), add column datecollectedstart date, add column determinedby varchar(64), add column method varchar(64),"
            + " add column dnaextractionnotes varchar(64), add column locatedat varchar(64), add column elevation varchar(20), add column decimal_longitude decimal(10, 6)");
        exec(connection, "alter table image add column shot_number int default 1");
        exec(connection, "drop table if exists taxon_prop");
        exec(connection, "create table taxon_prop (taxon_name varchar(128), prop varchar(64), value varchar(128))");
        exec(connection, "insert into ant_group (id, name) values (1, 'CAS')");
        exec(connection, "insert into artist (id, name) values (1, 'A. Photographer')");
        exec(connection, "insert into taxon (taxon_name, taxarank, status, parent_taxon_name, family, subfamily, genus, species) values"
            + " ('myrmicinae', 'subfamily', 'valid', 'formicidae', 'formicidae', 'myrmicinae', null, null),"
            + " ('ponerinae', 'subfamily', 'valid', 'formicidae', 'formicidae', 'ponerinae', null, null),"
            + " ('myrmicinaepheidole', 'genus', 'valid', 'myrmicinae', 'formicidae', 'myrmicinae', 'pheidole', null),"
            + " ('" + PM + "', 'species', 'valid', 'myrmicinaepheidole', 'formicidae', 'myrmicinae', 'pheidole', 'megacephala')");
        exec(connection, "insert into geolocale (id, name, georank, parent, is_valid, is_live) values"
            + " (" + SUBREGION + ", 'Testregion', 'subregion', 'Testworld', 1, 1),"
            + " (" + COUNTRY + ", 'Testland', 'country', 'Testregion', 1, 1),"
            + " (" + STATE + ", 'Northstate', 'adm1', 'Testland', 1, 1)");
        exec(connection, "insert into bioregion (name) values ('Testbio')");
        exec(connection, "insert into museum (code) values ('TSTM')");
        exec(connection, "insert into project (project_name, is_live) values ('testants', 1)");
        // the lists: the valid species only, 4 specimens each (the red-flagged one is in the row, as today)
        for (int id : new int[] {COUNTRY, STATE, SUBREGION}) exec(connection, "insert into geolocale_taxon (geolocale_id, taxon_name, specimen_count) values (" + id + ", '" + PM + "', 4)");
        exec(connection, "insert into bioregion_taxon (bioregion_name, taxon_name, specimen_count) values ('Testbio', '" + PM + "', 4)");
        exec(connection, "insert into museum_taxon (code, taxon_name, specimen_count) values ('TSTM', '" + PM + "', 4)");
        exec(connection, "insert into proj_taxon (project_name, taxon_name, specimen_count) values ('testants', '" + PM + "', 4)");
        specimen("pq1", "myrmicinae", "pheidole", "megacephala", "valid", "formicidae", null, "hpd");
        specimen("pq2", "myrmicinae", "pheidole", "megacephala", "valid", "formicidae", null, "l");      // a label only: not imaged
        specimen("pq3", "myrmicinae", "pheidole", "megacephala", "valid", "formicidae", null, "");
        specimen("pq4", "myrmicinae", "pheidole", "megacephala", "valid", "formicidae", "red", "h");     // red-flagged: never counted
        specimen("pq5", "ponerinae", "hypoponera", "amd_01", "morphotaxon", "formicidae", null, "h");     // on no list
        specimen("pq6", "ponerinae", "hypoponera", "amd_01", "morphotaxon", "formicidae", null, "");
        specimen("pq7", "myrmicinae", "tetramorium", "(indet)", "indetermined", "formicidae", null, "p");
        specimen("pq8", "myrmicinae", "pheidole", "notinantcat", "unrecognized", "formicidae", null, "");
        specimen("pq9", "myrmicinae", "pheidole", "dubia", "unidentifiable", "formicidae", null, "");
        specimen("pq10", "(formicidae)", "(formicidae)", "(indet)", "indetermined", "formicidae", null, "d");   // only to family
        specimen("pq11", "apinae", "apis", "mellifera", "unrecognized", "apidae", null, "h");            // a bee: never counted
        specimen("pq12", "ponerinae", "hypoponera", "(indet)", "indetermined", "formicidae", null, "");
    }

    @Override
    protected void tearDown() throws Exception {
        if (connection != null) {
            exec(connection, "drop table if exists taxon_prop");
            connection.close();
        }
    }

    private AdvancedSearch search() {
        AdvancedSearch search = new AdvancedSearch();
        search.setFamily("formicidae");
        // the search page's own default (FieldValues.formSearch): red-flagged specimens are left out
        search.setRedFlagOption(org.calacademy.antweb.home.SpecimenDb.FLAG_EXCLUDE);
        search.setConnection(connection);
        return search;
    }

    private static SearchTally tally(AdvancedSearch search) throws Exception {
        AdvancedSearchResults results = new AdvancedSearchResults();
        results.setResults(search.getResults(), null, null);
        return SearchTally.of(results.getResults());
    }

    private int stored(String table, String keyColumn, String key, String column) throws Exception {
        try (Statement stmt = connection.createStatement();
             ResultSet r = stmt.executeQuery("select " + column + " from " + table + " where " + keyColumn + " = '" + key + "'")) {
            assertTrue(table + " " + key, r.next());
            return r.getInt(1);
        }
    }

    private String storedText(String table, String keyColumn, String key, String column) throws Exception {
        try (Statement stmt = connection.createStatement();
             ResultSet r = stmt.executeQuery("select " + column + " from " + table + " where " + keyColumn + " = '" + key + "'")) {
            assertTrue(table + " " + key, r.next());
            return r.getString(1);
        }
    }

    /** Writes the three numbers of one place as the daily update and Recalculate do, and compares them with the search. */
    private void pageEqualsSearch(String type, String key, AdvancedSearch search) throws Exception {
        SearchTally tally = tally(search);
        assertEquals("the search for " + type + " " + key + " finds the ten ants that are not red-flagged", 10, tally.specimens);
        assertEquals("the search for " + type + " " + key + ": imaged", 4, tally.imaged);

        String table = PlaceTotals.placeTable(type), k = PlaceTotals.placeKey(type);
        assertEquals("Specimens of " + type + " " + key + " (written)", tally.specimens, PlaceSpecimens.writeSpecimens(connection, type, key));
        assertEquals("Specimens of " + type + " " + key + " (stored)", tally.specimens, stored(table, k, key, "specimen_count"));

        PlaceTotals.writePies(connection, type, key);
        String chart = storedText(table, k, key, "specimen_subfamily_dist_json");
        assertEquals("specimens by subfamily of " + type + " " + key + " add up to Specimens: " + chart, tally.specimens, PlaceTotals.pieSum(chart));
        assertTrue("the specimen identified only to family has its own row: " + chart,
            chart.contains("\"label\": \"" + PlaceSpecimens.FAMILY_ONLY + "\",\"value\": 1,"));
        assertTrue("Myrmicinae 6 (megacephala 3, the (indet), the unrecognized and the unidentifiable name): " + chart,
            chart.contains("\"label\": \"Myrmicinae\",\"value\": 6,"));
        assertTrue("Ponerinae 3 (the morphospecies and its genus's (indet)): " + chart, chart.contains("\"label\": \"Ponerinae\",\"value\": 3,"));

        PlaceImageCountDb.PlaceImages images = new PlaceImageCountDb(connection).updatePlace(type, key);
        assertEquals("Imaged specimens of " + type + " " + key, tally.imaged, images.imagedSpecimens);
        assertEquals("Imaged specimens of " + type + " " + key + " (stored)", tally.imaged, stored(table, k, key, "imaged_specimen_count"));
        assertEquals("the specimen with a label only", 1, images.labelOnlySpecimens);
    }

    public void testACountryPageEqualsTheSearch() throws Exception {
        AdvancedSearch search = search();
        search.setCountry("Testland");
        pageEqualsSearch(PlaceTotals.GEOLOCALE, "" + COUNTRY, search);
    }

    public void testAStatePageEqualsTheSearch() throws Exception {
        AdvancedSearch search = search();
        search.setCountry("Testland");
        search.setAdm1("Northstate");
        pageEqualsSearch(PlaceTotals.GEOLOCALE, "" + STATE, search);
    }

    public void testABioregionPageEqualsTheSearch() throws Exception {
        AdvancedSearch search = search();
        search.setBioregion("Testbio");
        pageEqualsSearch(PlaceTotals.BIOREGION, "Testbio", search);
    }

    public void testAMuseumPageEqualsTheSearch() throws Exception {
        AdvancedSearch search = search();
        search.setMuseumCode("TSTM");
        search.setMuseumCodeSearchType("equals");
        pageEqualsSearch(PlaceTotals.MUSEUM, "TSTM", search);
    }

    /** A region or subregion: the specimens of its countries, by the same rule. */
    public void testASubregionCountsTheSpecimensOfItsCountriesByTheSameRule() throws Exception {
        assertEquals(10, PlaceSpecimens.writeSpecimens(connection, PlaceTotals.GEOLOCALE, "" + SUBREGION));
        assertEquals(4, new PlaceImageCountDb(connection).updatePlace(PlaceTotals.GEOLOCALE, "" + SUBREGION).imagedSpecimens);
    }

    /** "Projects: take out red-flagged specimens, nothing else": the specimens of the names on its list, not red-flagged. */
    public void testAProjectLosesItsRedFlaggedSpecimensAndNothingElse() throws Exception {
        assertEquals("megacephala: 4 specimens, one red-flagged", 3, PlaceSpecimens.writeSpecimens(connection, PlaceTotals.PROJECT, "testants"));
        PlaceTotals.writePies(connection, PlaceTotals.PROJECT, "testants");
        String chart = storedText("project", "project_name", "testants", "specimen_subfamily_dist_json");
        assertEquals(chart, 3, PlaceTotals.pieSum(chart));
        assertEquals("the list row keeps its own number", 4, stored("proj_taxon", "project_name", "testants", "specimen_count"));
    }

    /** The species, genus and subfamily numbers do not change: they are still counted from the list. */
    public void testSpeciesGeneraAndSubfamiliesStillComeFromTheList() throws Exception {
        exec(connection, "insert into geolocale_taxon (geolocale_id, taxon_name) values (" + COUNTRY + ", 'myrmicinaepheidole'), (" + COUNTRY + ", 'myrmicinae')");
        int[] counts = PlaceTotals.writeListedCounts(connection, PlaceTotals.GEOLOCALE, "" + COUNTRY);
        assertEquals("subfamilies", 1, counts[0]);
        assertEquals("genera", 1, counts[1]);
        assertEquals("species: the listed one, never the unrecognized, unidentifiable or (indet) names", 1, counts[2]);
    }

    /** Every place of a kind at once (the count check) gives the numbers of the one-place statements; a state is counted by itself (geo.adm1.country). */
    public void testAllPlacesAtOnceGiveTheSameNumbers() throws Exception {
        for (String type : new String[] {PlaceTotals.GEOLOCALE, PlaceTotals.BIOREGION, PlaceTotals.MUSEUM, PlaceTotals.PROJECT}) {
            java.util.Map<String, Integer> all = PlaceSpecimens.countAll(connection, type);
            List<String> keys = PlaceTotals.GEOLOCALE.equals(type) ? List.of("" + COUNTRY, "" + SUBREGION)
                : PlaceTotals.BIOREGION.equals(type) ? List.of("Testbio") : PlaceTotals.MUSEUM.equals(type) ? List.of("TSTM") : List.of("testants");
            for (String key : keys) {
                assertEquals(type + " " + key, Integer.valueOf(PlaceSpecimens.count(connection, type, key)), all.get(key));
            }
        }
    }
}
