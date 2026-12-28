package test.org.calacademy.antweb.search;

import java.sql.Connection;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import com.google.gson.Gson;

import junit.framework.TestCase;

import org.calacademy.antweb.search.AdvancedSearch;
import org.calacademy.antweb.search.AdvancedSearchResults;
import org.calacademy.antweb.search.CompareImages;
import org.calacademy.antweb.search.ResultCounts;
import org.calacademy.antweb.search.ResultItem;
import org.calacademy.antweb.search.SearchTally;

import test.org.calacademy.antweb.util.NumbersTestDb;

import static test.org.calacademy.antweb.util.NumbersTestDb.exec;

/**
 * The audit rows of the general rule of taxonomic counts, in search (Brian Fisher, 23 Dec 2026, 15:10, part A), read
 * from the database: the specimens of collections AUDITFX-D and AUDITFX-E of tools/localsite/indet-fixture.sql.
 *   D  2 specimens of Ooceraea biroi (1 imaged); 2 of "Notagenus xyz", an unrecognized name in a genus AntCat does
 *      not know (1 imaged); and, not ants: 3 "Teleogryllus (indet)" (Gryllidae, 1 imaged) and 1 "Pristocera sp1"
 *      (Bethylidae), both stored with the status "unrecognized" (the May clean-up)
 *   E  ten species of Eusphinctus, one imaged specimen each, one "Eusphinctus (indet)" and one unrecognized name, imaged
 */
public class AuditRowsDbTest extends TestCase {

    private static final String DOT = " \u00b7 ";
    private Connection connection;
    private int imageId = 7000;
    private int codeNo = 0;

    private final StringBuilder specimenRows = new StringBuilder(), imageRows = new StringBuilder();

    /** n specimens of one name in a collection, the first "imaged" of them with a head, a profile and a dorsal image. */
    private List<String> specimens(String collection, String family, String subfamily, String genus, String species, String status, int n, int imaged) {
        List<String> codes = new ArrayList<>();
        for (int i = 1; i <= n; i++) {
            String code = "ax" + (++codeNo);
            codes.add(code);
            specimenRows.append(specimenRows.length() == 0 ? "" : ", ").append("('" + code + "', '" + subfamily + genus + " " + species + "', '" + status
                + "', 'Madagascar', '" + family + "', '" + subfamily + "', '" + genus + "', '" + species + "', 'worker', 1, '" + collection + "')");
            if (i <= imaged) for (String shot : new String[] {"h", "p", "d"})
                imageRows.append(imageRows.length() == 0 ? "" : ", ").append("(" + (++imageId) + ", '" + code + "', '" + shot + "', 1, 1)");
        }
        return codes;
    }

    private List<String> cricket, speciesE = new ArrayList<>(), indetE;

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
        // D
        specimens("AUDITFX-D", "formicidae", "dorylinae", "ooceraea", "biroi", "valid", 2, 1);
        specimens("AUDITFX-D", "formicidae", "myrmicinae", "notagenus", "xyz", "unrecognized", 2, 1);
        cricket = specimens("AUDITFX-D", "gryllidae", "gryllinae", "teleogryllus", "(indet)", "unrecognized", 3, 1);
        specimens("AUDITFX-D", "bethylidae", "pristocerinae", "pristocera", "sp1", "unrecognized", 1, 0);
        // E
        for (int i = 1; i <= 10; i++) speciesE.addAll(specimens("AUDITFX-E", "formicidae", "dorylinae", "eusphinctus", String.format("e%02d", i), "valid", 1, 1));
        indetE = specimens("AUDITFX-E", "formicidae", "dorylinae", "eusphinctus", "(indet)", "indetermined", 1, 1);
        specimens("AUDITFX-E", "formicidae", "dorylinae", "eusphinctus", "notinantcat", "unrecognized", 1, 1);
        exec(connection, "insert into specimen (code, taxon_name, status, country, family, subfamily, genus, species, caste, access_group, collectioncode) values " + specimenRows);
        exec(connection, "insert into image (id, image_of_id, shot_type, shot_number, artist) values " + imageRows);
    }

    protected void tearDown() throws Exception {
        if (connection != null) {
            exec(connection, "drop table if exists taxon_prop");
            connection.close();
        }
    }

    /** A search by collection code; family: "formicidae" as the search page sends it, null for the Family box cleared,
     *  or another family. */
    private AdvancedSearch collection(String code, String family) {
        AdvancedSearch search = new AdvancedSearch();
        if (family != null) { search.setFamily(family); search.setFamilySearchType("equals"); }
        search.setCollectionCode(code);
        search.setCollectionCodeSearchType("equals");
        search.setConnection(connection);
        return search;
    }

    private static AdvancedSearchResults results(AdvancedSearch search) throws Exception {
        AdvancedSearchResults results = new AdvancedSearchResults();
        results.setResults(search.getResults(), null, null);
        return results;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> data(CompareImages compare) {
        return new Gson().fromJson(compare.toJson(), Map.class);
    }

    /** The rows of a View images page: code to name. */
    @SuppressWarnings("unchecked")
    private static Map<String, String> rows(CompareImages compare) {
        Map<String, String> byCode = new LinkedHashMap<>();
        for (Map<String, Object> row : (List<Map<String, Object>>) data(compare).get("rows")) byCode.put(String.valueOf(row.get("code")), String.valueOf(row.get("name")));
        return byCode;
    }

    private static Set<String> names(List<ResultItem> taxa) {
        Set<String> names = new TreeSet<>();
        for (ResultItem t : taxa) names.add(t.getFullName().toLowerCase());
        return names;
    }

    // ---- item 1: "Compare images: "(indet)" does not count toward the 10 species."

    @SuppressWarnings("unchecked")
    public void testTenSpeciesAndAnIndetAreComparedWithoutTheChooser() throws Exception {
        CompareImages compare = collection("AUDITFX-E", "formicidae").compareImages(1, null, null);
        assertFalse("ten species, an \"(indet)\" and an unrecognized name were sent to the chooser", compare.isChooser());
        Set<String> columns = new TreeSet<>();
        for (Map<String, Object> col : (List<Map<String, Object>>) data(compare).get("columns")) columns.add(String.valueOf(col.get("name")));
        assertEquals("the ten species, and the \"(indet)\" and unrecognized specimens, which stay in Compare images", 12, columns.size());
        assertTrue(String.valueOf(columns), columns.contains("Eusphinctus (indet)") && columns.contains("Eusphinctus e10") && columns.contains("Eusphinctus notinantcat"));
        assertEquals("12 specimens" + DOT + "10 taxa with a head image \u00b7 One worker per taxon" + DOT + "2 names not identified to species",
            ((Map<String, String>) data(compare).get("countLinesOne")).get("h|worker"));
        // an eleventh species: the chooser, with the species only
        exec(connection, "insert into specimen (code, taxon_name, status, country, family, subfamily, genus, species, caste, access_group, collectioncode)"
            + " values ('ax-e11', 'dorylinaeeusphinctus e11', 'valid', 'Madagascar', 'formicidae', 'dorylinae', 'eusphinctus', 'e11', 'worker', 1, 'AUDITFX-E')");
        exec(connection, "insert into image (id, image_of_id, shot_type, shot_number, artist) values (9901, 'ax-e11', 'h', 1, 1)");
        CompareImages eleven = collection("AUDITFX-E", "formicidae").compareImages(1, null, null);
        assertTrue(eleven.isChooser());
        assertEquals(11, ((List<Object>) data(eleven).get("chooser")).size());
    }

    // ---- item 2: "Pasted code list: "(5 species)" counts species only. The "(indet)" specimens stay in the list and
    //      get their own part of the line."

    @SuppressWarnings("unchecked")
    public void testAPastedListOfSixCodesOfFiveSpeciesAndAnIndetSaysFiveSpecies() throws Exception {
        List<String> codes = new ArrayList<>(speciesE.subList(0, 5));
        codes.add(indetE.get(0));
        AdvancedSearch search = new AdvancedSearch();
        search.setFamily("formicidae");
        search.setConnection(connection);
        search.setSpecimenCode(String.join(" ", codes));
        search.setSpecimenCodeSearchType("equals");
        CompareImages list = search.viewImages(1, null, null);
        Map<String, Object> report = (Map<String, Object>) data(list).get("report");
        assertEquals(6, ((Number) report.get("pasted")).intValue());
        assertEquals(6, ((Number) report.get("imaged")).intValue());
        assertEquals("6 codes pasted. 6 specimens with images \u00b7 5 species", 5, ((Number) report.get("species")).intValue());
        assertEquals(java.util.Arrays.asList("1 specimen identified only to genus"), report.get("others"));
        assertEquals("the \"(indet)\" specimen stays in the list", codes, new ArrayList<>(rows(list).keySet()));
        assertEquals("Eusphinctus (indet)", rows(list).get(indetE.get(0)));
    }

    // ---- item 3: "Search, list by genus: count valid genera and morphogenera only. Unrecognized genera are shown
    //      apart, never hidden."

    public void testTheListByGenusOfASearchLeavesTheUnrecognizedGenusOutOfItsCountAndShowsItApart() throws Exception {
        AdvancedSearchResults.GenusStatus before = AdvancedSearchResults.setGenusStatus(
            (subfamily, genus) -> "ooceraea".equals(genus) ? "valid" : "unrecognized");   // the genus rows of the fixture
        try {
            AdvancedSearchResults results = results(collection("AUDITFX-D", null));
            List<String> counted = new ArrayList<>(), apart = new ArrayList<>();
            for (ResultItem g : results.getGenusList()) counted.add(g.getGenus());
            for (ResultItem g : results.getGenusListApart()) apart.add(g.getGenus());
            assertEquals("1 genus", java.util.Arrays.asList("ooceraea"), counted);
            assertEquals("Notagenus is shown apart; the cricket and the wasp are not genera of ants at all", java.util.Arrays.asList("notagenus"), apart);
            assertTrue(results.allGeneraApartUnrecognized());
        } finally {
            AdvancedSearchResults.setGenusStatus(before);
        }
    }

    // ---- item 5: "Field guide: "of N species", with the same number as the other views."

    /** The taxa of a search counted by the database (species + subspecies + morphospecies). */
    private static int taxa(AdvancedSearch search) throws Exception {
        int[] kinds = search.countTaxaOfSearch();
        return kinds[0] + kinds[1] + kinds[2];
    }

    /** The kinds counted by the database are those of the tally of the specimens (D-732): the field guide and the Species list say the same. */
    public void testTheKindsOfTheFieldGuideAreThoseOfTheSpeciesList() throws Exception {
        exec(connection, "insert into specimen (code, taxon_name, status, country, family, subfamily, genus, species, subspecies, caste, access_group, collectioncode)"
            + " values ('ax-ssp', 'dorylinaeooceraea biroi minor', 'valid', 'Madagascar', 'formicidae', 'dorylinae', 'ooceraea', 'biroi', 'minor', 'worker', 1, 'AUDITFX-D')");
        for (String code : new String[] {"AUDITFX-D", "AUDITFX-E"}) {
            SearchTally tally = SearchTally.of(results(collection(code, "formicidae")).getResults());
            int[] kinds = collection(code, "formicidae").countTaxaOfSearch();
            assertEquals(code + " species and subspecies", tally.named, kinds[0] + kinds[1]);
            assertEquals(code + " subspecies", tally.subspecies, kinds[1]);
            assertEquals(code + " morphospecies", tally.morpho, kinds[2]);
        }
    }

    public void testTheFieldGuideCountsTheSpeciesOfTheSearchAsTheSpeciesListDoes() throws Exception {
        // a subspecies: its own name on the Species list, one page with its species in the guide
        exec(connection, "insert into specimen (code, taxon_name, status, country, family, subfamily, genus, species, subspecies, caste, access_group, collectioncode)"
            + " values ('ax-ssp', 'dorylinaeooceraea biroi minor', 'valid', 'Madagascar', 'formicidae', 'dorylinae', 'ooceraea', 'biroi', 'minor', 'worker', 1, 'AUDITFX-D')");
        for (String family : new String[] {"formicidae", null}) {
            int list = SearchTally.of(results(collection("AUDITFX-D", family)).getResults()).species();
            assertEquals("Ooceraea biroi and Ooceraea biroi minor", 2, list);
            assertEquals("the number of the Species list (family " + family + ")", list, taxa(collection("AUDITFX-D", family)));
            assertEquals("the pages of the guide", 1, collection("AUDITFX-D", family).countSpeciesOfSearch());
        }
        // "(indet)", names not recognized and other families are not among them
        assertEquals(10, taxa(collection("AUDITFX-E", "formicidae")));
        assertEquals(SearchTally.of(results(collection("AUDITFX-E", "formicidae")).getResults()).species(), taxa(collection("AUDITFX-E", "formicidae")));
    }

    // ---- item 4: non-ant genera stored with the status "unrecognized" (Teleogryllus, Pristocera): "A search that
    //      finds non-ants must say they are not ants, not call them unrecognized names, and must still show them."

    public void testASearchWithTheFamilyClearedSaysTheNonAntsApartAndShowsThem() throws Exception {
        AdvancedSearchResults results = results(collection("AUDITFX-D", null));
        assertEquals("every specimen is found", 8, results.getResults().size());
        assertEquals("the species are the ants'", new TreeSet<>(java.util.Arrays.asList("ooceraea biroi")), names(results.getSpeciesList()));
        SearchTally tally = SearchTally.of(results.getResults());
        ResultCounts.SpeciesLines lines = ResultCounts.speciesLines(tally, 0);
        assertEquals("1 taxon (1 species)" + DOT + "8 specimens" + DOT + "3 imaged specimens", lines.first);
        assertEquals("1 taxon with images" + DOT + "1 unrecognized name (2 specimens, 1 imaged): listed below" + DOT
            + "4 specimens in other families (not ants; 1 imaged): listed below", lines.second());
        // the unrecognized names are the ants' only: "Notagenus xyz"; the cricket and the wasp are not among them
        List<String> notRecognized = new ArrayList<>(), others = new ArrayList<>();
        for (SearchTally.Group g : tally.notRecognized) notRecognized.add(g.name);
        for (SearchTally.Group g : tally.otherFamilies) others.add(g.name + "|" + g.family + "|" + g.specimens + "|" + g.imaged);
        assertEquals(java.util.Arrays.asList("Notagenus xyz"), notRecognized);
        assertEquals(java.util.Arrays.asList("Pristocera sp1|Bethylidae|1|0", "Teleogryllus (indet)|Gryllidae|3|1"), others);
        assertEquals("the numbers add up", 8, 2 + tally.notRecognizedSpecimens() + tally.otherFamilySpecimens());
        // the criteria of a row find exactly its specimens within the search
        AdvancedSearch shown = collection("AUDITFX-D", "gryllidae");
        shown.setGenus("teleogryllus");
        shown.setGenusSearchType("equals");
        shown.setSpecies("(indet)");
        shown.setSpeciesSearchType("equals");
        Set<String> codes = new TreeSet<>();
        for (ResultItem item : shown.getResults()) codes.add(item.getCode());
        assertEquals(new TreeSet<>(cricket), codes);
        // View images counts the same by the database, and shows the imaged cricket among all specimens
        CompareImages view = collection("AUDITFX-D", null).viewImages(1, "0", null);
        SearchTally counted = view.getTally();
        assertEquals(8, counted.specimens);
        assertEquals(1, counted.species());
        assertEquals(4, counted.otherFamilySpecimens());
        assertEquals(1, counted.otherFamilyImaged());
        assertEquals(1, counted.notRecognized.size());
        assertEquals("1 taxon with images" + DOT + "3 specimens with images", String.valueOf(data(view).get("countLine")));
        assertTrue(String.valueOf(rows(view)), rows(view).containsKey(cricket.get(0)));
        // One per species: the ant species only
        assertEquals(new TreeSet<>(java.util.Arrays.asList("Ooceraea biroi")), new TreeSet<>(rows(collection("AUDITFX-D", null).viewImages(1, "1", null)).values()));
        // the field guide's species are the ants'
        assertEquals(1, collection("AUDITFX-D", null).speciesOfSearch(100).size());
        assertEquals(1, collection("AUDITFX-D", null).countSpeciesOfSearch());
    }

    public void testASearchForAnotherFamilySaysTheyAreNotAntsAndShowsThem() throws Exception {
        AdvancedSearchResults results = results(collection("AUDITFX-D", "gryllidae"));
        assertEquals(3, results.getResults().size());
        assertTrue(results.getSpeciesList().isEmpty());
        assertTrue("a cricket is no genus of ants", results.getGenusList().isEmpty());
        SearchTally tally = SearchTally.of(results.getResults());
        ResultCounts.SpeciesLines lines = ResultCounts.speciesLines(tally, 0);
        assertEquals("0 taxa" + DOT + "3 specimens" + DOT + "1 imaged specimen. All 3 are in another family (not ants).", lines.first);
        assertEquals("", lines.second());
        assertTrue("never an unrecognized name", tally.notRecognized.isEmpty());
        assertTrue("never unidentified material of the ants", tally.unidentified.isEmpty());
        // the specimens and their images are shown
        CompareImages view = collection("AUDITFX-D", "gryllidae").viewImages(1, null, null);
        assertEquals(1, rows(view).size());
        assertEquals("0 taxa" + DOT + "3 specimens" + DOT + "1 imaged specimen. All 3 are in another family (not ants).", String.valueOf(data(view).get("countLine")));
    }

    public void testASearchForAntsOnlyIsAsItWas() throws Exception {
        SearchTally tally = SearchTally.of(results(collection("AUDITFX-D", "formicidae")).getResults());
        ResultCounts.SpeciesLines lines = ResultCounts.speciesLines(tally, 0);
        assertEquals("1 taxon (1 species)" + DOT + "4 specimens" + DOT + "2 imaged specimens", lines.first);
        assertEquals("1 taxon with images" + DOT + "1 unrecognized name (2 specimens, 1 imaged): listed below", lines.second());
        assertTrue(tally.otherFamilies.isEmpty());
    }
}
