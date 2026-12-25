package test.org.calacademy.antweb.search;

import java.sql.Connection;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import junit.framework.TestCase;

import org.calacademy.antweb.search.AdvancedSearch;
import org.calacademy.antweb.search.AdvancedSearchResults;
import org.calacademy.antweb.search.ResultCounts;
import org.calacademy.antweb.search.ResultItem;
import org.calacademy.antweb.search.SearchAction;
import org.calacademy.antweb.search.SearchLinks;
import org.calacademy.antweb.search.SearchTally;
import org.calacademy.antweb.search.TaxonTable;

import test.org.calacademy.antweb.util.NumbersTestDb;

import static test.org.calacademy.antweb.util.NumbersTestDb.exec;

/**
 * A search larger than the limit of rows a result holds (SearchAction.getSpecimenSearchLimit, 50,000 on the site):
 * the lists by genus and by subfamily counted their rows from the first 50,000 specimens and said "the search stopped
 * at 50,000 specimens, so these counts are incomplete" (final review of the search tools, 24 Dec 2026). Their numbers
 * now come from one grouped count over the whole search (AdvancedSearch.taxonCounts): every genus and subfamily of
 * the search is listed, with all its specimens, imaged specimens, types and countries, and nothing is said to be
 * incomplete. Here the limit is 10 for a search of 89 specimens in four genera of three subfamilies.
 */
public class SearchCapTalliesDbTest extends TestCase {

    private Connection connection;
    private AdvancedSearchResults.GenusStatus before;
    private int codeNo = 0, imageId = 9000;
    private final StringBuilder specimenRows = new StringBuilder(), imageRows = new StringBuilder();

    private void specimens(String subfamily, String genus, String species, String country, int n, int imaged, int types) {
        for (int i = 1; i <= n; i++) {
            String code = "cap" + String.format("%04d", ++codeNo);
            specimenRows.append(specimenRows.length() == 0 ? "" : ", ").append("('" + code + "', '" + subfamily + genus + " " + species + "', 'valid', '" + country
                + "', 'formicidae', '" + subfamily + "', '" + genus + "', '" + species + "', 'worker', 1, 'CAPFX', " + (i <= types ? "'holotype'" : "'cotype'") + ")");
            if (i <= imaged) for (String shot : new String[] {"h", "p", "l"})   // two images of the ant and a label: one imaged specimen
                imageRows.append(imageRows.length() == 0 ? "" : ", ").append("(" + (++imageId) + ", '" + code + "', '" + shot + "', 1, 1)");
        }
    }

    protected void setUp() throws Exception {
        connection = NumbersTestDb.connect();
        NumbersTestDb.create(connection);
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
        specimens("dorylinae", "lioponera", "longitarsus", "Madagascar", 30, 5, 0);
        specimens("dorylinae", "parasyscia", "zimmermani", "Madagascar", 20, 2, 0);
        specimens("myrmicinae", "pheidole", "megacephala", "Madagascar", 25, 4, 3);
        specimens("myrmicinae", "pheidole", "megacephala", "Comoros", 5, 1, 0);
        specimens("myrmicinae", "pheidole", "(indet)", "Comoros", 5, 0, 0);     // counts in its genus and subfamily
        specimens("ponerinae", "anochetus", "grandidieri", "Mayotte", 4, 0, 1);
        exec(connection, "insert into specimen (code, taxon_name, status, country, family, subfamily, genus, species, caste, access_group, collectioncode, type_status) values " + specimenRows);
        exec(connection, "insert into image (id, image_of_id, shot_type, shot_number, artist) values " + imageRows);
        before = AdvancedSearchResults.setGenusStatus((subfamily, genus) -> "valid");
        SearchAction.setTempSpecimenSearchLimit(10);
    }

    protected void tearDown() throws Exception {
        SearchAction.undoSetTempSpecimenSearchLimit();
        AdvancedSearchResults.setGenusStatus(before);
        if (connection != null) {
            exec(connection, "drop table if exists taxon_prop");
            connection.close();
        }
    }

    private AdvancedSearch search() {
        AdvancedSearch search = new AdvancedSearch();
        search.setFamily("formicidae");
        search.setCollectionCode("CAPFX");
        search.setCollectionCodeSearchType("equals");
        search.setConnection(connection);
        return search;
    }

    private static List<String> names(List<ResultItem> taxa, String rank) {
        List<String> names = new ArrayList<>();
        for (ResultItem t : taxa) names.add("genus".equals(rank) ? t.getGenus() : t.getSubfamily());
        return names;
    }

    public void testTheResultItselfIsCutAtTheLimit() throws Exception {
        assertEquals(10, search().getResults().size());
        assertEquals(89, search().countPaged());
    }

    public void testGenusListCountsTheWholeSearch() throws Exception {
        AdvancedSearchResults results = new AdvancedSearchResults();
        results.setResults(search().getResults(), null, null);
        TaxonTable.Whole whole = search().taxonCounts("genus");
        assertEquals(89, whole.specimens);
        results.setTaxaOfSearch(whole.taxa("genus"));
        List<ResultItem> genera = results.getGenusList();
        assertEquals(Arrays.asList("anochetus", "lioponera", "parasyscia", "pheidole"), names(genera, "genus"));
        List<TaxonTable.Row> rows = whole.rows(genera, "genus");
        int[][] want = {{4, 0, 1}, {30, 5, 0}, {20, 2, 0}, {35, 5, 3}};
        for (int i = 0; i < want.length; i++) {
            assertEquals(genera.get(i).getGenus() + " specimens", want[i][0], rows.get(i).specimens);
            assertEquals(genera.get(i).getGenus() + " imaged", want[i][1], rows.get(i).imaged);
            assertEquals(genera.get(i).getGenus() + " types", want[i][2], rows.get(i).types);
        }
        // the countries of the whole search, most specimens first, and a row's specimens in each
        assertEquals(Arrays.asList("Madagascar", "Comoros", "Mayotte"), whole.countries());
        assertEquals(25, rows.get(3).in("Madagascar"));
        assertEquals(10, rows.get(3).in("Comoros"));
        assertEquals(4, rows.get(0).in("Mayotte"));
        // every row has what the page needs to draw it
        for (ResultItem g : genera) assertTrue(g.getGenus() + " has no page", g.getPageParams() != null && !g.getPageParams().isEmpty());
        // the count line: the whole search, nothing "incomplete"
        assertEquals("4 genera \u00b7 89 specimens \u00b7 3 genera with images \u00b7 2 genera with type specimens", ResultCounts.speciesList("genus", genera, rows, whole.specimens, false));
        // the table as a file gives the same numbers
        String tsv = TaxonTable.tsv(whole, genera, "genus");
        assertTrue(tsv, tsv.startsWith("Genus\tSpecimens\tImaged\tType specimen records\tMadagascar\tComoros\tMayotte\n"));
        assertTrue(tsv, tsv.contains("Pheidole\t35\t5\t3\t25\t10\t0\n"));
    }

    public void testSubfamilyListCountsTheWholeSearch() throws Exception {
        // (the list itself asks the names in memory which subfamilies are valid, AdvancedSearchResults
        // .getSubfamilyList; here the rows of the whole search are read by name)
        TaxonTable.Whole whole = search().taxonCounts("subfamily");
        List<ResultItem> subfamilies = whole.taxa("subfamily");
        subfamilies.sort((a, b) -> a.getFullName().compareToIgnoreCase(b.getFullName()));
        assertEquals(Arrays.asList("dorylinae", "myrmicinae", "ponerinae"), names(subfamilies, "subfamily"));
        List<TaxonTable.Row> rows = whole.rows(subfamilies, "subfamily");
        assertEquals(50, rows.get(0).specimens);
        assertEquals(7, rows.get(0).imaged);
        assertEquals(35, rows.get(1).specimens);
        assertEquals(3, rows.get(1).types);
        assertEquals(4, rows.get(2).specimens);
        assertEquals(89, whole.specimens);
    }

    public void testASearchUnderTheLimitCountsTheSameBothWays() throws Exception {
        SearchAction.setTempSpecimenSearchLimit(1000);
        AdvancedSearchResults results = new AdvancedSearchResults();
        results.setResults(search().getResults(), null, null);
        List<ResultItem> genera = results.getGenusList();
        List<TaxonTable.Row> fromRows = TaxonTable.rows(results.getResults(), genera, "genus");
        List<TaxonTable.Row> fromCount = search().taxonCounts("genus").rows(genera, "genus");
        assertEquals(4, genera.size());
        for (int i = 0; i < genera.size(); i++) {
            assertEquals(fromRows.get(i).specimens, fromCount.get(i).specimens);
            assertEquals(fromRows.get(i).imaged, fromCount.get(i).imaged);
            assertEquals(fromRows.get(i).types, fromCount.get(i).types);
            assertEquals(fromRows.get(i).in("Comoros"), fromCount.get(i).in("Comoros"));
        }
        assertEquals(TaxonTable.countries(results.getResults()), search().taxonCounts("genus").countries());
    }

    // ---- one consistent page above the limit (code review of pull request 533, 24 Dec 2026)

    private static final String NOT_A_GENUS = "zzgenus";

    /** More rows, all beyond the limit of 10: an unrecognized genus, a genus known only from "(indet)", a
     *  placeholder in the genus field, a genus of another family with the name of an ant genus of the search. */
    private void odd() throws Exception {
        specimenRows.setLength(0);
        imageRows.setLength(0);
        specimens("myrmicinae", NOT_A_GENUS, "sp1", "Madagascar", 3, 1, 0);
        specimens("formicinae", "lepisiota", "(indet)", "Madagascar", 2, 0, 0);
        specimens("myrmicinae", "(myrmicinae)", "(indet)", "Madagascar", 6, 0, 0);
        exec(connection, "insert into specimen (code, taxon_name, status, country, family, subfamily, genus, species, caste, access_group, collectioncode, type_status) values " + specimenRows);
        exec(connection, "insert into image (id, image_of_id, shot_type, shot_number, artist) values " + imageRows);
        specimenRows.setLength(0);
        imageRows.setLength(0);
        specimens("carabidae_sub", "lioponera", "alia", "Comoros", 2, 0, 0);
        specimens("carabidae_sub", "zzbeetle", "alia", "Comoros", 5, 1, 0);
        exec(connection, "insert into specimen (code, taxon_name, status, country, family, subfamily, genus, species, caste, access_group, collectioncode, type_status) values "
            + specimenRows.toString().replace("'formicidae'", "'carabidae'"));
        exec(connection, "insert into image (id, image_of_id, shot_type, shot_number, artist) values " + imageRows);
        AdvancedSearchResults.setGenusStatus((subfamily, genus) -> NOT_A_GENUS.equals(genus) ? null : "valid");
    }

    private AdvancedSearch everyFamily() {
        AdvancedSearch search = search();
        search.setFamily(null);
        return search;
    }

    private static List<String> sorted(List<String> names) {
        java.util.Collections.sort(names);
        return names;
    }

    public void testEveryKindOfNameIsInTheSameListAboveAndBelowTheLimit() throws Exception {
        odd();
        SearchAction.setTempSpecimenSearchLimit(1000);
        AdvancedSearchResults below = new AdvancedSearchResults();
        below.setResults(everyFamily().getResults(), null, null);
        SearchAction.setTempSpecimenSearchLimit(10);
        AdvancedSearchResults above = new AdvancedSearchResults();
        above.setResults(everyFamily().getResults(), null, null);
        TaxonTable.Whole whole = SearchAction.wholeOfSearch(everyFamily(), "genus", 10, above);
        assertNotNull(whole);
        assertEquals(Arrays.asList("anochetus", "lepisiota", "lioponera", "parasyscia", "pheidole"), names(below.getGenusList(), "genus"));
        assertEquals(names(below.getGenusList(), "genus"), names(above.getGenusList(), "genus"));
        assertEquals(Arrays.asList(NOT_A_GENUS), names(below.getGenusListApart(), "genus"));
        assertEquals(Arrays.asList(NOT_A_GENUS), names(above.getGenusListApart(), "genus"));
        assertEquals(below.allGeneraApartUnrecognized(), above.allGeneraApartUnrecognized());
        // what is said on the second line comes from the whole search too, by the same rule
        SearchTally held = SearchTally.of(below.getResults());
        assertEquals(107, held.specimens);
        assertEquals(held.specimens, whole.specimens);
        assertEquals(held.specimens, whole.tally.specimens);
        assertEquals(7, whole.tally.otherFamilySpecimens());
        assertEquals(held.otherFamilySpecimens(), whole.tally.otherFamilySpecimens());
        assertEquals(held.otherFamilyImaged(), whole.tally.otherFamilyImaged());
        assertEquals(held.otherFamilyCount(), whole.tally.otherFamilyCount());
        // counted first, no specimen read (25 Dec 2026): the same lists from the counts alone
        AdvancedSearchResults none = new AdvancedSearchResults();
        none.setResults(new ArrayList<>(), null, null);
        none.setTaxaOfSearch(whole.taxa("genus"));
        assertEquals(names(below.getGenusList(), "genus"), names(none.getGenusList(), "genus"));
        assertEquals(names(below.getGenusListApart(), "genus"), names(none.getGenusListApart(), "genus"));
        assertEquals(TaxonTable.tsv(below.getResults(), below.getGenusList(), "genus"), TaxonTable.tsv(whole, none.getGenusList(), "genus"));
        // the rows and the file of the genera, and the names apart
        assertEquals(TaxonTable.tsv(below.getResults(), below.getGenusList(), "genus"), TaxonTable.tsv(whole, above.getGenusList(), "genus"));
        assertEquals(TaxonTable.tsv(below.getResults(), below.getGenusListApart(), "genus"), TaxonTable.tsv(whole, above.getGenusListApart(), "genus"));
    }

    /** The heading, the truncation note, the count line, the total for Download: all of the whole search. */
    public void testThePageAboveTheLimitSaysOneNumber() throws Exception {
        for (String rank : new String[] {"genus", "subfamily"}) {
            List<ResultItem> held = search().getResults();
            AdvancedSearchResults results = new AdvancedSearchResults();
            results.setResults(new ArrayList<>(held), null, null);
            TaxonTable.Whole whole = SearchAction.wholeOfSearch(search(), rank, held.size(), results);
            assertNotNull(rank, whole);
            assertEquals(rank, 89, SearchAction.specimensOfList(whole, held.size()));
            assertEquals(rank, 0, SearchAction.truncatedAt(held.size(), whole));
            assertEquals(rank, "4 genera (from 89 specimens)", SearchLinks.listHeading("genus", 4, SearchAction.specimensOfList(whole, held.size())));
            assertEquals(rank, "The first 50 of 89 specimen records of this search as a tab-delimited file.",
                ResultCounts.downloadTitle(SearchAction.specimensOfList(whole, held.size()), 50));
            String line = ResultCounts.truncated(ResultCounts.speciesList(rank, whole.taxa(rank), whole.rows(whole.taxa(rank), rank), whole.specimens, false), SearchAction.truncatedAt(held.size(), whole));
            assertTrue(line, line.contains("89 specimens") && !line.contains("incomplete"));
            assertEquals(rank, "genus".equals(rank), whole.tally != null);
        }
    }

    /** The count was stopped (or failed): nothing of it is used, and the page is the old one with its sentence. */
    public void testAStoppedCountLeavesTheOldPageWhole() throws Exception {
        List<ResultItem> held = search().getResults();
        AdvancedSearchResults results = new AdvancedSearchResults();
        results.setResults(new ArrayList<>(held), null, null);
        List<String> before = names(results.getGenusList(), "genus");
        AdvancedSearch failing = search();
        failing.setConnection(null);
        assertNull(SearchAction.wholeOfSearch(failing, "genus", held.size(), results));
        assertEquals(before, names(results.getGenusList(), "genus"));
        assertEquals(10, SearchAction.specimensOfList(null, held.size()));
        assertEquals(10, SearchAction.truncatedAt(held.size(), null));
        // the two queries share one time: when the first has used it up the second is not started, and nothing is given
        try {
            search().wholeSearch("genus", 0);
            fail("a count without time left gave numbers");
        } catch (java.sql.SQLException expected) {
        }
    }

    public void testBelowTheLimitAndOtherListsAreNotCountedAgain() throws Exception {
        AdvancedSearchResults results = new AdvancedSearchResults();
        assertNull(SearchAction.wholeOfSearch(search(), "genus", 9, results));
        assertNull(SearchAction.wholeOfSearch(search(), "species", 10, results));
        assertNull(SearchAction.wholeOfSearch(search(), "specimen", 10, results));
        assertEquals(0, SearchAction.truncatedAt(9, null));
    }
}
