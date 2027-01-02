package test.org.calacademy.antweb.search;

import java.sql.Connection;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

import junit.framework.TestCase;

import org.calacademy.antweb.StatusSet;
import org.calacademy.antweb.search.AdvancedSearch;
import org.calacademy.antweb.search.AdvancedSearchResults;
import org.calacademy.antweb.search.ResultItem;

import test.org.calacademy.antweb.util.NumbersTestDb;

import static test.org.calacademy.antweb.util.NumbersTestDb.exec;

/**
 * The switch Names on the Species list and the Map of a search (Brian Fisher, 29 Dec 2026, page inventory; 1 Jan 2027
 * "I though we had a cool way to switch all these views from valide, curated to all specimens? I think it would be
 * useful here"; D-SYS-1: "Every view preserves the underlying selection"). AdvancedSearch.restrictToNames restricts
 * the search itself to the names chosen, so the rows, each number, each place column and the download are of those
 * names, and returns the numbers of the switch, which are of the whole search whatever the choice.
 *
 * The search here: six names in two countries. Two valid species (one only in Mayotte), a fossil's valid name, a
 * curated morphospecies (a curator's entry on a list), a morphospecies no curator entered, and specimens identified
 * only to genus, which are no species in any choice.
 */
public class SearchNamesChoiceDbTest extends TestCase {

    private Connection connection;
    private AdvancedSearchResults.GenusStatus before;
    private int codeNo = 0;

    private void specimens(String species, String status, String country, int n) throws Exception {
        for (int i = 0; i < n; i++)
            exec(connection, "insert into specimen (code, taxon_name, status, country, family, subfamily, genus, species, caste, access_group, collectioncode) values ('snc"
                + (++codeNo) + "', 'myrmicinaepheidole " + species + "', '" + status + "', '" + country + "', 'formicidae', 'myrmicinae', 'pheidole', '" + species
                + "', 'worker', 1, 'SNCFX')");
    }

    private void taxon(String species, String status, int fossil) throws Exception {
        exec(connection, "insert into taxon (taxon_name, taxarank, status, parent_taxon_name, family, subfamily, genus, species, fossil) values ('myrmicinaepheidole "
            + species + "', 'species', '" + status + "', 'myrmicinaepheidole', 'formicidae', 'myrmicinae', 'pheidole', '" + species + "', " + fossil + ")");
    }

    @Override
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
        taxon("snvalid", "valid", 0);
        taxon("snmayotte", "valid", 0);
        taxon("snfossil", "valid", 1);
        taxon("sncur01", "morphotaxon", 0);
        taxon("snraw01", "morphotaxon", 0);
        specimens("snvalid", "valid", "Comoros", 3);
        specimens("snvalid", "valid", "Mayotte", 1);
        specimens("snmayotte", "valid", "Mayotte", 2);
        specimens("snfossil", "valid", "Comoros", 1);
        specimens("sncur01", "morphotaxon", "Comoros", 4);
        specimens("snraw01", "morphotaxon", "Mayotte", 5);
        specimens("(indet)", "indetermined", "Comoros", 2);
        exec(connection, "insert into geolocale (id, name, georank, is_valid, is_live) values (9951, 'Snland', 'country', 1, 1)");
        exec(connection, "insert into geolocale_taxon (geolocale_id, taxon_name, source) values (9951, 'myrmicinaepheidole sncur01', 'curator')");
        before = AdvancedSearchResults.setGenusStatus((subfamily, genus) -> "valid");
    }

    @Override
    protected void tearDown() throws Exception {
        AdvancedSearchResults.setGenusStatus(before);
        if (connection != null) {
            exec(connection, "drop table if exists taxon_prop");
            connection.close();
        }
    }

    private AdvancedSearch search() {
        AdvancedSearch search = new AdvancedSearch();
        search.setFamily("formicidae");
        search.setCollectionCode("SNCFX");
        search.setCollectionCodeSearchType("equals");
        search.setConnection(connection);
        return search;
    }

    private static TreeSet<String> species(List<ResultItem> rows) {
        TreeSet<String> names = new TreeSet<>();
        for (ResultItem r : rows) names.add(r.getSpecies());
        return names;
    }

    private static TreeSet<String> set(String... names) {
        return new TreeSet<>(List.of(names));
    }

    public void testTheNumbersOfTheSwitchAreOfTheWholeSearchWhateverTheChoice() throws Exception {
        for (String choice : new String[] {null, "valid", "curated", "all", "nonsense"}) {
            Map<String, Integer> counts = search().restrictToNames(choice);
            assertEquals(choice + ": valid (the fossil's name is not among them)", Integer.valueOf(2), counts.get(StatusSet.LIST_VALID));
            assertEquals(choice + ": curated", Integer.valueOf(3), counts.get(StatusSet.LIST_VETTED));
            assertEquals(choice + ": all specimen names ((indet) is no species)", Integer.valueOf(5), counts.get(StatusSet.LIST_ALL));
            assertEquals(new ArrayList<>(List.of(StatusSet.LIST_VALID, StatusSet.LIST_VETTED, StatusSet.LIST_ALL)), new ArrayList<>(counts.keySet()));
        }
    }

    public void testAChoiceRestrictsTheRowsTheSearchReads() throws Exception {
        AdvancedSearch all = search();
        all.restrictToNames(null);
        assertEquals("all specimen names: every specimen", 18, all.getResults().size());
        assertEquals(set("(indet)", "sncur01", "snfossil", "snmayotte", "snraw01", "snvalid"), species(all.getResults()));

        AdvancedSearch valid = search();
        valid.restrictToNames("valid");
        assertEquals(set("snmayotte", "snvalid"), species(valid.getResults()));
        assertEquals("the specimens of the valid names only", 6, valid.getResults().size());

        AdvancedSearch curated = search();
        curated.restrictToNames("curated");
        assertEquals(set("sncur01", "snmayotte", "snvalid"), species(curated.getResults()));
        assertEquals(10, curated.getResults().size());
    }

    public void testEveryCountOfTheSearchFollowsTheChoice() throws Exception {
        // the number in the switch is the number of species the restricted search counts, choice by choice
        Map<String, Integer> counts = search().restrictToNames(null);
        for (String choice : new String[] {"valid", "curated"}) {
            AdvancedSearch s = search();
            s.restrictToNames(choice);
            int[] taxa = s.countTaxaOfSearch();
            assertEquals(choice, counts.get(choice).intValue(), taxa[0] + taxa[1] + taxa[2]);
        }
        AdvancedSearch s = search();
        s.restrictToNames("valid");
        assertEquals("the paged count is of the chosen names too", 6, s.countPaged());
        AdvancedSearch unrestricted = search();
        assertEquals("a search nobody restricted is as before", 18, unrestricted.countPaged());
    }

    public void testASearchWithoutCuratedMorphospeciesShowsTheSameForValidAndCurated() throws Exception {
        exec(connection, "delete from geolocale_taxon where geolocale_id = 9951");
        Map<String, Integer> counts = search().restrictToNames("curated");
        assertEquals(counts.get(StatusSet.LIST_VALID), counts.get(StatusSet.LIST_VETTED));
        AdvancedSearch curated = search();
        curated.restrictToNames("curated");
        assertEquals(set("snmayotte", "snvalid"), species(curated.getResults()));
    }
}
