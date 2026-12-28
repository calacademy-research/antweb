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
import org.calacademy.antweb.search.IdentificationLevel;
import org.calacademy.antweb.search.MapResultsAction;
import org.calacademy.antweb.search.ResultCounts;
import org.calacademy.antweb.search.ResultItem;
import org.calacademy.antweb.search.SearchLinks;
import org.calacademy.antweb.search.SearchTally;

import test.org.calacademy.antweb.util.NumbersTestDb;

import static test.org.calacademy.antweb.util.NumbersTestDb.exec;

/**
 * The general rule of taxonomic counts in the result views of a search (Brian Fisher, 23 Dec 2026, class 2): "a
 * specimen contributes to taxonomic counts up to the finest rank at which it has been identified, and no further.
 * Each distinct taxon is counted once." The three searches he asked for, read from the database (the specimens of
 * tools/localsite/indet-fixture.sql):
 *   A  genus Lioponera: 2 named species, 2 morphospecies and one "(indet)": 170 specimens of the four species, 10 of
 *      them imaged; 50 "(indet)", 4 imaged: "4 species (2 named, 2 morphospecies) · 220 specimens · 14 imaged
 *      specimens" and "3 species with images · 50 specimens identified only to genus (4 imaged): show them"
 *   B  genus Parasyscia: only "(indet)" specimens, 37, 12 imaged: "0 species · 37 specimens · 12 imaged specimens.
 *      All 37 are identified only to genus."; the specimens and images are shown
 *   C  collection INDETFX-C: a species, an "(indet)", a specimen identified only to subfamily, one only to family,
 *      an unrecognized and an unidentifiable name
 * and the place exception is PlaceIndetGenusDbTest.
 */
public class IndetSearchDbTest extends TestCase {

    private static final String DOT = " \u00b7 ";
    private Connection connection;
    private int imageId = 5000;
    private int codeNo = 0;

    private final StringBuilder specimenRows = new StringBuilder(), imageRows = new StringBuilder();

    /** n specimens of one name in a collection, the first "imaged" of them with a head, a profile and a dorsal image. */
    private List<String> specimens(String collection, String subfamily, String genus, String species, String status, int n, int imaged) {
        List<String> codes = new ArrayList<>();
        for (int i = 1; i <= n; i++) {
            String code = "ix" + (++codeNo);
            codes.add(code);
            specimenRows.append(specimenRows.length() == 0 ? "" : ", ").append("('" + code + "', '" + subfamily + genus + " " + species + "', '" + status
                + "', 'Madagascar', 'formicidae', '" + subfamily + "', '" + genus + "', '" + species + "', 'worker', 1, '" + collection + "')");
            if (i <= imaged) for (String shot : new String[] {"h", "p", "d"})
                imageRows.append(imageRows.length() == 0 ? "" : ", ").append("(" + (++imageId) + ", '" + code + "', '" + shot + "', 1, 1)");
        }
        return codes;
    }

    private void store() throws Exception {
        exec(connection, "insert into specimen (code, taxon_name, status, country, family, subfamily, genus, species, caste, access_group, collectioncode) values " + specimenRows);
        exec(connection, "insert into image (id, image_of_id, shot_type, shot_number, artist) values " + imageRows);
    }

    private List<String> indetA;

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
        // A
        specimens("INDETFX-A", "dorylinae", "lioponera", "longitarsus", "valid", 60, 4);
        specimens("INDETFX-A", "dorylinae", "lioponera", "vespula", "valid", 50, 3);
        specimens("INDETFX-A", "dorylinae", "lioponera", "mg001", "morphotaxon", 40, 3);
        specimens("INDETFX-A", "dorylinae", "lioponera", "mg002", "morphotaxon", 20, 0);
        indetA = specimens("INDETFX-A", "dorylinae", "lioponera", "(indet)", "indetermined", 50, 4);
        // B
        specimens("INDETFX-B", "dorylinae", "parasyscia", "(indet)", "indetermined", 37, 12);
        // C
        specimens("INDETFX-C", "dorylinae", "ooceraea", "biroi", "valid", 2, 1);
        specimens("INDETFX-C", "dorylinae", "ooceraea", "(indet)", "indetermined", 1, 0);
        specimens("INDETFX-C", "dorylinae", "(dorylinae)", "(indet)", "indetermined", 1, 1);
        specimens("INDETFX-C", "(formicidae)", "(formicidae)", "(indet)", "indetermined", 1, 0);
        specimens("INDETFX-C", "dorylinae", "ooceraea", "notinantcat", "unrecognized", 1, 0);
        specimens("INDETFX-C", "dorylinae", "ooceraea", "dubia", "unidentifiable", 1, 1);
        store();
    }

    protected void tearDown() throws Exception {
        if (connection != null) {
            exec(connection, "drop table if exists taxon_prop");
            connection.close();
        }
    }

    private AdvancedSearch search() {
        AdvancedSearch search = new AdvancedSearch();
        search.setFamily("formicidae");
        search.setConnection(connection);
        return search;
    }

    private AdvancedSearch genus(String genus) {
        AdvancedSearch search = search();
        search.setGenus(genus);
        search.setGenusSearchType("equals");
        return search;
    }

    private AdvancedSearch collectionC() {
        AdvancedSearch search = search();
        search.setCollectionCode("INDETFX-C");
        search.setCollectionCodeSearchType("equals");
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

    /** The search of item 3: 2 named species, 2 morphospecies and one "(indet)". */
    public void testFourSpeciesAndFiftyIndetGiveTheCountLinesOfItem3() throws Exception {
        AdvancedSearchResults results = results(genus("Lioponera"));
        // the Species list: the four species; "(indet)" is not among them
        assertEquals(new TreeSet<>(java.util.Arrays.asList("lioponera longitarsus", "lioponera mg001", "lioponera mg002", "lioponera vespula")),
            names(results.getSpeciesList()));
        SearchTally tally = SearchTally.of(results.getResults());
        ResultCounts.SpeciesLines lines = ResultCounts.speciesLines(tally, 0);
        assertEquals("4 taxa (2 species, 2 morphospecies)" + DOT + "220 specimens" + DOT + "14 imaged specimens", lines.first);
        assertEquals("3 taxa with images" + DOT + "50 specimens identified only to genus (4 imaged): show them", lines.second());
        // the numbers add up: 170 specimens of the four species, 10 of them imaged; 50 "(indet)", 4 imaged
        assertEquals(220, tally.specimens);
        assertEquals(14, tally.imaged);
        assertEquals(50, tally.unidentifiedSpecimens());
        assertEquals(4, tally.unidentifiedImaged());
        // Unidentified material: one name, its specimens and imaged specimens, and the criteria that find them
        assertEquals(1, tally.unidentified.size());
        SearchTally.Group indet = tally.unidentified.get(0);
        assertEquals("Lioponera (indet)", indet.name);
        assertEquals(IdentificationLevel.GENUS, indet.level);
        assertEquals(50, indet.specimens);
        assertEquals(4, indet.imaged);
        assertEquals("{species=(indet), speciesSearchType=equals}", String.valueOf(tally.unidentifiedCriteria()));
        // "show them": the same search with species equals "(indet)" finds exactly those 50
        AdvancedSearch shown = genus("Lioponera");
        shown.setSpecies("(indet)");
        shown.setSpeciesSearchType("equals");
        Set<String> codes = new TreeSet<>();
        for (ResultItem item : shown.getResults()) codes.add(item.getCode());
        assertEquals(new TreeSet<>(indetA), codes);
        assertEquals("genus=Lioponera&genusSearchType=equals&species=%28indet%29&speciesSearchType=equals&resultRank=specimen&output=list",
            SearchLinks.narrowed("genus=Lioponera&genusSearchType=equals&resultRank=species&output=list&page=2", tally.unidentifiedCriteria(), false));
        // the map's names: the species
        assertEquals(4, MapResultsAction.namesMapped(null, results.getResults()));
    }

    /** Item 1 and item 2 on View images and Compare images of the same search. */
    @SuppressWarnings("unchecked")
    public void testIndetIsOutOfOnePerSpeciesAndInAllSpecimens() throws Exception {
        // One per species: the three species with images; "(indet)" is never a row
        CompareImages one = genus("Lioponera").viewImages(1, "1", null);
        assertEquals("3 taxa with images \u00b7 One specimen per taxon", String.valueOf(data(one).get("countLine")));
        assertEquals(new TreeSet<>(java.util.Arrays.asList("Lioponera longitarsus", "Lioponera mg001", "Lioponera vespula")), new TreeSet<>(rows(one).values()));
        // All specimens: the 14 imaged specimens, the 4 "(indet)" among them; the species with images stay 3
        CompareImages all = genus("Lioponera").viewImages(1, "0", null);
        assertEquals("3 taxa with images" + DOT + "14 specimens with images", String.valueOf(data(all).get("countLine")));
        Map<String, String> rows = rows(all);
        assertEquals(14, rows.size());
        assertEquals(new TreeSet<>(indetA.subList(0, 4)), new TreeSet<>(keysOf(rows, "Lioponera (indet)")));
        // the view's own tally, counted by the database, is the Species list's
        SearchTally tally = all.getTally();
        assertEquals(220, tally.specimens);
        assertEquals(14, tally.imaged);
        assertEquals(4, tally.species());
        assertEquals(3, tally.speciesImaged);
        assertEquals("50 specimens identified only to genus (4 imaged)", ResultCounts.unidentified(tally.unidentifiedSpecimens(), tally.unidentifiedImaged(), tally.unidentifiedRank()));
        // Images only: specimens with images, "(indet)" too
        AdvancedSearch imaged = genus("Lioponera");
        imaged.setImagesOnly("on");
        assertEquals(14, imaged.countPaged());
        // Compare images: "(indet)" specimens are compared (a column of their own), and are not a species
        Map<String, Object> compare = data(genus("Lioponera").compareImages(1, null, null));
        Set<String> columns = new TreeSet<>();
        for (Map<String, Object> col : (List<Map<String, Object>>) compare.get("columns")) columns.add(String.valueOf(col.get("name")));
        assertTrue(String.valueOf(columns), columns.contains("Lioponera (indet)"));
        assertEquals("220 specimens" + DOT + "14 workers with a head image", ((Map<String, String>) compare.get("countLines")).get("h|worker"));
        assertEquals("220 specimens" + DOT + "3 taxa with a head image \u00b7 One worker per taxon" + DOT + "1 name not identified to species",
            ((Map<String, String>) compare.get("countLinesOne")).get("h|worker"));
        // Compare images by specimen code: an "(indet)" specimen is shown
        AdvancedSearch byCode = search();
        byCode.setSpecimenCode(indetA.get(0) + " " + indetA.get(1));
        byCode.setSpecimenCodeSearchType("equals");
        assertEquals(new TreeSet<>(indetA.subList(0, 2)), new TreeSet<>(rows(byCode.compareImages(1, null, null)).keySet()));
    }

    private static List<String> keysOf(Map<String, String> byCode, String name) {
        List<String> keys = new ArrayList<>();
        for (Map.Entry<String, String> e : byCode.entrySet()) if (name.equals(e.getValue())) keys.add(e.getKey());
        return keys;
    }

    /** Item 5: a result with only unidentified specimens, some with images. */
    @SuppressWarnings("unchecked")
    public void testAResultWithOnlyIndetSpecimensShowsThemAndSaysSo() throws Exception {
        String line = "0 taxa" + DOT + "37 specimens" + DOT + "12 imaged specimens. All 37 are identified only to genus.";
        AdvancedSearchResults results = results(genus("Parasyscia"));
        assertEquals(37, results.getResults().size());
        assertTrue("no species", results.getSpeciesList().isEmpty());
        SearchTally tally = SearchTally.of(results.getResults());
        ResultCounts.SpeciesLines lines = ResultCounts.speciesLines(tally, 0);
        assertEquals(line, lines.first);
        assertEquals("the first line says it all", "", lines.second());
        assertEquals("Parasyscia (indet)", tally.unidentified.get(0).name);
        assertEquals(37, tally.unidentified.get(0).specimens);
        assertEquals(12, tally.unidentified.get(0).imaged);
        // View images opens with All specimens (no species to show one of): the 12 imaged specimens, never empty
        CompareImages view = genus("Parasyscia").viewImages(1, null, null);
        assertEquals(12, rows(view).size());
        assertEquals(line, String.valueOf(data(view).get("countLine")));
        assertEquals(12, rows(genus("Parasyscia").viewImages(1, "0", null)).size());
        // One per species, asked for in the address: no row, and the page says the same sentence with a link to All
        // specimens (SearchAction: resultEmptyLine, resultEmptyShowAll), from this tally
        CompareImages one = genus("Parasyscia").viewImages(1, "1", null);
        assertEquals(0, one.imageCount());
        assertEquals(12, one.getTally().imaged);
        assertEquals(line, ResultCounts.onlyUnidentified(one.getTally().specimens, one.getTally().imaged, one.getTally().unidentifiedRank()));
        // Compare images shows them; its One per species line counts no species
        Map<String, Object> compare = data(genus("Parasyscia").compareImages(1, null, null));
        assertEquals("37 specimens" + DOT + "12 workers with a head image", ((Map<String, String>) compare.get("countLines")).get("h|worker"));
        assertEquals("37 specimens" + DOT + "0 taxa with a head image" + DOT + "1 name not identified to species",
            ((Map<String, String>) compare.get("countLinesOne")).get("h|worker"));
        assertEquals(0, MapResultsAction.namesMapped(null, results.getResults()));
    }

    /** A specimen identified only to subfamily, one only to family, and the names AntCat does not recognize. */
    public void testSubfamilyOnlyFamilyOnlyAndNamesNotRecognizedAreSaidApart() throws Exception {
        AdvancedSearchResults results = results(collectionC());
        assertEquals(7, results.getResults().size());
        assertEquals(new TreeSet<>(java.util.Arrays.asList("ooceraea biroi")), names(results.getSpeciesList()));
        // "A placeholder such as "(myrmicinae)" in the genus field never counts as a genus."
        Set<String> genera = new TreeSet<>();
        for (ResultItem g : results.getGenusList()) genera.add(g.getGenus());
        assertEquals(new TreeSet<>(java.util.Arrays.asList("ooceraea")), genera);
        SearchTally tally = SearchTally.of(results.getResults());
        ResultCounts.SpeciesLines lines = ResultCounts.speciesLines(tally, 0);
        assertEquals("1 taxon (1 species)" + DOT + "7 specimens" + DOT + "3 imaged specimens", lines.first);
        assertEquals("1 taxon with images" + DOT + "3 specimens identified to genus or higher (1 imaged): show them" + DOT
            + "2 unidentifiable or unrecognized names (2 specimens, 1 imaged): listed below", lines.second());
        // the numbers add up: 2 of the species + 3 unidentified + 2 of names not recognized = 7
        assertEquals(7, 2 + tally.unidentifiedSpecimens() + tally.notRecognizedSpecimens());
        List<String> unidentified = new ArrayList<>();
        for (SearchTally.Group g : tally.unidentified) unidentified.add(g.name + "|" + g.level.onlyTo() + "|" + g.specimens + "|" + g.imaged + "|" + g.criteria());
        assertEquals(java.util.Arrays.asList(
            "Ooceraea (indet)|genus|1|0|{genus=ooceraea, genusSearchType=equals, species=(indet), speciesSearchType=equals}",
            "Dorylinae (indet)|subfamily|1|1|{genus=(dorylinae), genusSearchType=equals, subfamily=dorylinae, subfamilySearchType=equals}",
            "Formicidae (indet)|family|1|0|{genus=(formicidae), genusSearchType=equals}"), unidentified);
        List<String> notRecognized = new ArrayList<>();
        for (SearchTally.Group g : tally.notRecognized) notRecognized.add(g.name + "|" + g.status + "|" + g.specimens + "|" + g.imaged + "|" + g.criteria());
        assertEquals(java.util.Arrays.asList("Ooceraea dubia|unidentifiable|1|1|{name=ooceraea dubia, searchType=equals}",
            "Ooceraea notinantcat|unrecognized|1|0|{name=ooceraea notinantcat, searchType=equals}"), notRecognized);
        // the criteria find exactly those specimens within the search
        AdvancedSearch all = collectionC();
        all.setSpecies("(indet)");
        all.setSpeciesSearchType("equals");
        assertEquals(3, all.getResults().size());
        AdvancedSearch sub = collectionC();
        sub.setGenus("(dorylinae)");
        sub.setGenusSearchType("equals");
        sub.setSubfamily("dorylinae");
        sub.setSubfamilySearchType("equals");
        assertEquals(1, sub.getResults().size());
        AdvancedSearch name = collectionC();
        name.setName("ooceraea dubia");
        name.setSearchType("equals");
        assertEquals(1, name.getResults().size());
        // View images: one species; the names not recognized are no rows of One per species, and are in All specimens
        CompareImages one = collectionC().viewImages(1, "1", null);
        assertEquals(new TreeSet<>(java.util.Arrays.asList("Ooceraea biroi")), new TreeSet<>(rows(one).values()));
        CompareImages view = collectionC().viewImages(1, "0", null);
        assertEquals("1 taxon with images" + DOT + "3 specimens with images", String.valueOf(data(view).get("countLine")));
        assertEquals(3, rows(view).size());
        assertEquals("mixed", view.getTally().unidentifiedRank());
    }

    /** The field guide of a search has a page for each species: "(indet)" names, placeholders and names AntCat calls
     *  unidentifiable or unrecognized are not species there either (a reviewer, 23 Dec 2026: "10 valid species of 27
     *  names" with one "(indet)" among the 27, beside a Species list of 26 species). */
    public void testTheFieldGuidesNamesAreTheSpeciesOfTheSearch() throws Exception {
        assertEquals(4, genus("Lioponera").speciesOfSearch(100).size());
        assertEquals(4, genus("Lioponera").countSpeciesOfSearch());
        assertEquals(0, genus("Parasyscia").countSpeciesOfSearch());
        List<String[]> c = collectionC().speciesOfSearch(100);
        assertEquals(1, c.size());
        assertEquals("biroi", c.get(0)[2]);
        assertEquals(1, collectionC().countSpeciesOfSearch());
    }

    /** Item 7: a red-flagged specimen stays out of all of this. */
    public void testRedFlaggedSpecimensStayOut() throws Exception {
        exec(connection, "insert into specimen (code, taxon_name, status, country, family, subfamily, genus, species, caste, access_group, collectioncode, flag)"
            + " values ('ixred', 'dorylinaeparasyscia (indet)', 'indetermined', 'Madagascar', 'formicidae', 'dorylinae', 'parasyscia', '(indet)', 'worker', 1, 'INDETFX-B', 'red')");
        exec(connection, "insert into image (id, image_of_id, shot_type, shot_number, artist) values (9999, 'ixred', 'h', 1, 1)");
        // as the search page and the classic form search: red-flagged specimens left out (30 October, 23 December)
        AdvancedSearch search = genus("Parasyscia");
        search.setRedFlagOption(org.calacademy.antweb.home.SpecimenDb.FLAG_EXCLUDE);
        SearchTally tally = SearchTally.of(results(search).getResults());
        assertEquals(37, tally.specimens);
        assertEquals(12, tally.imaged);
        search = genus("Parasyscia");
        search.setRedFlagOption(org.calacademy.antweb.home.SpecimenDb.FLAG_EXCLUDE);
        CompareImages view = search.viewImages(1, "0", null);
        assertEquals(37, view.getTally().specimens);
        assertEquals(12, view.getTally().imaged);
        assertEquals(12, rows(view).size());
    }
}
