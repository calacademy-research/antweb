package test.org.calacademy.antweb.search;

import java.util.ArrayList;
import java.util.List;

import junit.framework.TestCase;

import org.calacademy.antweb.search.AdvancedSearchResults;
import org.calacademy.antweb.search.CompareImages;
import org.calacademy.antweb.search.IdentificationLevel;
import org.calacademy.antweb.search.ResultCounts;
import org.calacademy.antweb.search.ResultItem;
import org.calacademy.antweb.search.SearchTally;

/**
 * The audit rows of the general rule of taxonomic counts, in search (Brian Fisher, 23 Dec 2026, 15:10, part A: "Fix
 * eight of the nine rows and leave one. Class 2, and this is my yes."), without a database. The same searches read
 * from the database: AuditRowsDbTest. Every count here is IdentificationLevel's.
 */
public class AuditRowsTest extends TestCase {

    private static final String DOT = " \u00b7 ";

    static void add(List<ResultItem> rows, String family, String subfamily, String genus, String species, String status, int n, int imaged) {
        for (int i = 0; i < n; i++) {
            ResultItem r = new ResultItem();
            r.setCode("c" + rows.size());
            r.setFamily(family);
            r.setSubfamily(subfamily);
            r.setGenus(genus);
            r.setSpecies(species);
            r.setFullName(genus + " " + species);
            r.setStatus(status);
            r.setAntImageCount(i < imaged ? 3 : 0);
            rows.add(r);
        }
    }

    // ---- item 1: "Compare images: "(indet)" does not count toward the 10 species."

    public void testIndetAndNamesNotRecognizedDoNotCountTowardTheTenSpeciesOfCompareImages() {
        // {genus, species, subspecies, imaged specimens, taxon name, status, family}: CompareImages.imagedByNameSql
        List<String[]> rows = new ArrayList<>();
        for (int i = 1; i <= 10; i++) rows.add(new String[] {"lioponera", "e" + i, null, "1", "dorylinaelioponera e" + i, i % 2 == 0 ? "morphotaxon" : "valid", "formicidae"});
        assertEquals(10, CompareImages.imagedSpecies(rows));
        rows.add(new String[] {"lioponera", "(indet)", null, "4", "dorylinaelioponera (indet)", "indetermined", "formicidae"});
        rows.add(new String[] {"lioponera", "notinantcat", null, "1", "dorylinaelioponera notinantcat", "unrecognized", "formicidae"});
        rows.add(new String[] {"lioponera", "dubia", null, "1", "dorylinaelioponera dubia", "unidentifiable", "formicidae"});
        rows.add(new String[] {"(dorylinae)", "(indet)", null, "1", "dorylinae(dorylinae) (indet)", "indetermined", "formicidae"});
        rows.add(new String[] {"teleogryllus", "commodus", null, "2", "gryllinaeteleogryllus commodus", "unrecognized", "gryllidae"});
        assertEquals("only species count toward the " + CompareImages.MAX_SPECIES, 10, CompareImages.imagedSpecies(rows));
        assertFalse("ten species and unidentified material need no chooser", CompareImages.imagedSpecies(rows) > CompareImages.MAX_SPECIES);
        // a species and its subspecies are one species, as before; a species without an image is none
        rows.add(new String[] {"lioponera", "e1", "minor", "1", "dorylinaelioponera e1 minor", "valid", "formicidae"});
        rows.add(new String[] {"lioponera", "e99", null, "0", "dorylinaelioponera e99", "valid", "formicidae"});
        assertEquals(10, CompareImages.imagedSpecies(rows));
        rows.add(new String[] {"lioponera", "e11", null, "1", "dorylinaelioponera e11", "valid", "formicidae"});
        assertEquals("an eleventh species does", 11, CompareImages.imagedSpecies(rows));
        // the count the search makes in the database follows the same rule
        assertTrue(CompareImages.imagedSpeciesCountSql(" from specimen as sp", " where 1 = 1").startsWith("select count(distinct sp.genus, sp.species)"));
        assertTrue(CompareImages.imagedSpeciesCountSql(" from specimen as sp", " where 1 = 1").endsWith(IdentificationLevel.speciesSql("sp")));
    }

    // ---- item 2: "Pasted code list: "(5 species)" counts species only. The "(indet)" specimens stay in the list and
    //      get their own part of the line."

    @SuppressWarnings("unchecked")
    private static java.util.Map<String, Object> pastedList(String[][] specimens) {
        List<String> codes = new ArrayList<>();
        for (String[] s : specimens) codes.add(s[0]);
        CompareImages list = new CompareImages(null);
        list.setSpecimenOrder(codes);
        // {code, genus, species, status, family}
        for (String[] s : specimens)
            list.add(s[0], s[1], s[2], null, "worker", null, null, "Madagascar", "h", 1, "x" + s[1] + " " + s[2], s[3], s[4]);
        return new com.google.gson.Gson().fromJson(list.toJson(), java.util.Map.class);
    }

    @SuppressWarnings("unchecked")
    public void testAPastedCodeListCountsSpeciesOnlyAndSaysTheOthersApart() {
        java.util.Map<String, Object> data = pastedList(new String[][] {
            {"c1", "lioponera", "longitarsus", "valid", "formicidae"}, {"c2", "lioponera", "vespula", "valid", "formicidae"},
            {"c3", "lioponera", "mg001", "morphotaxon", "formicidae"}, {"c4", "ooceraea", "biroi", "valid", "formicidae"},
            {"c5", "lioponera", "e01", "valid", "formicidae"}, {"c6", "lioponera", "(indet)", "indetermined", "formicidae"}});
        java.util.Map<String, Object> report = (java.util.Map<String, Object>) data.get("report");
        assertEquals("six specimens with images", 6, ((Number) report.get("imaged")).intValue());
        assertEquals("\"(indet)\" is not a species", 5, ((Number) report.get("species")).intValue());
        assertEquals(java.util.Arrays.asList("1 specimen identified only to genus"), report.get("others"));
        // it stays in the list
        assertEquals(6, ((List<Object>) data.get("rows")).size());
        // each kind of specimen that is not of a species has its own part, in the words of the Species list's count line
        report = (java.util.Map<String, Object>) pastedList(new String[][] {
            {"c1", "lioponera", "longitarsus", "valid", "formicidae"},
            {"c2", "lioponera", "(indet)", "indetermined", "formicidae"}, {"c3", "(dorylinae)", "(indet)", "indetermined", "formicidae"},
            {"c4", "ooceraea", "notinantcat", "unrecognized", "formicidae"}, {"c5", "ooceraea", "notinantcat", "unrecognized", "formicidae"},
            {"c6", "teleogryllus", "(indet)", "unrecognized", "gryllidae"}}).get("report");
        assertEquals(1, ((Number) report.get("species")).intValue());
        assertEquals(java.util.Arrays.asList("2 specimens identified to genus or higher", "1 unrecognized name (2 specimens)", "1 specimen in another family (not an ant)"),
            report.get("others"));
        // only species: no part
        report = (java.util.Map<String, Object>) pastedList(new String[][] {{"c1", "lioponera", "longitarsus", "valid", "formicidae"}}).get("report");
        assertEquals(1, ((Number) report.get("species")).intValue());
        assertTrue(((List<Object>) report.get("others")).isEmpty());
    }

    // ---- item 3: "Search, list by genus: count valid genera and morphogenera only. Unrecognized genera are shown
    //      apart, never hidden."

    private static List<String> genera(List<ResultItem> list) {
        List<String> names = new ArrayList<>();
        for (ResultItem g : list) names.add(g.getGenus());
        return names;
    }

    public void testTheListByGenusCountsValidGeneraAndMorphogeneraAndShowsTheOthersApart() {
        ArrayList<ResultItem> rows = new ArrayList<>();
        add(rows, "formicidae", "dorylinae", "ooceraea", "biroi", "valid", 2, 1);
        add(rows, "formicidae", "dorylinae", "ooceraea", "(indet)", "indetermined", 1, 0);          // its genus counts (the rule's third row)
        add(rows, "formicidae", "formicinae", "form_gen01", "mg01", "morphotaxon", 1, 0);           // a morphogenus
        add(rows, "formicidae", "myrmicinae", "notagenus", "xyz", "unrecognized", 2, 1);            // AntCat does not know the genus
        add(rows, "formicidae", "myrmicinae", "oldname", "abc", "valid", 1, 0);                     // a genus that is a synonym
        add(rows, "formicidae", "myrmicinae", "nogenusrow", "sp1", "morphotaxon", 3, 0);            // no genus row at all
        add(rows, "formicidae", "dorylinae", "(dorylinae)", "(indet)", "indetermined", 1, 0);       // a placeholder: no genus
        add(rows, "gryllidae", "gryllinae", "teleogryllus", "(indet)", "unrecognized", 3, 1);       // not an ant
        java.util.Map<String, String> statuses = new java.util.HashMap<>();
        statuses.put("ooceraea", "valid");
        statuses.put("form_gen01", "morphotaxon");
        statuses.put("notagenus", "unrecognized");
        statuses.put("oldname", "synonym");
        statuses.put("teleogryllus", "unrecognized");
        AdvancedSearchResults.GenusStatus before = AdvancedSearchResults.setGenusStatus((subfamily, genus) -> statuses.get(genus));
        try {
            AdvancedSearchResults results = new AdvancedSearchResults();
            results.setResults(rows);
            assertEquals("valid genera and morphogenera only", java.util.Arrays.asList("form_gen01", "ooceraea"), genera(results.getGenusList()));
            assertEquals("shown apart, never hidden; not the placeholder, not the cricket",
                java.util.Arrays.asList("nogenusrow", "notagenus", "oldname"), genera(results.getGenusListApart()));
            assertEquals("unrecognized", results.genusStatusShown(results.getGenusListApart().get(0)));   // no genus row: AntCat does not know it
            assertEquals("unrecognized", results.genusStatusShown(results.getGenusListApart().get(1)));
            assertEquals("synonym", results.genusStatusShown(results.getGenusListApart().get(2)));
            assertFalse(results.allGeneraApartUnrecognized());
        } finally {
            AdvancedSearchResults.setGenusStatus(before);
        }
        // the names in memory not loaded (a unit test, a server starting): the list is as it was, nothing apart
        AdvancedSearchResults results = new AdvancedSearchResults();
        results.setResults(rows);
        assertEquals(java.util.Arrays.asList("form_gen01", "nogenusrow", "notagenus", "oldname", "ooceraea"), genera(results.getGenusList()));
        assertTrue(results.getGenusListApart().isEmpty());
    }

    public void testTheWordsOfThePartOfGenusNamesShownApart() {
        assertNull(ResultCounts.generaApart(0, 0, 0, true));
        assertEquals("1 unrecognized genus name (2 specimens, 1 imaged)", ResultCounts.generaApart(1, 2, 1, true));
        assertEquals("3 unrecognized genus names (1,204 specimens)", ResultCounts.generaApart(3, 1204, 0, true));
        assertEquals("2 genus names that are not valid genera (5 specimens, 1 imaged)", ResultCounts.generaApart(2, 5, 1, false));
        assertEquals("1 genus name that is not a valid genus (1 specimen)", ResultCounts.generaApart(1, 1, 0, false));
    }

    // ---- item 5: "Field guide: "of N species", with the same number as the other views."

    public void testTheFieldGuideSaysOfNSpeciesWithTheNumberOfTheOtherViews() {
        // Names: Valid (the default): the species of the search, as the Species list and the Map count them
        assertEquals("10 valid species and subspecies of 26 taxa", ResultCounts.fieldGuide(26, 10, 10, "valid", false, 26));
        assertEquals("1 valid species and subspecies of 2 taxa", ResultCounts.fieldGuide(2, 1, 1, "valid", false, 2));
        assertEquals("10 valid species and subspecies of 26 taxa" + DOT + "6 with images", ResultCounts.fieldGuide(26, 10, 6, "valid", true, 26));
        assertEquals("0 valid species and subspecies of 15 taxa", ResultCounts.fieldGuide(15, 0, 0, "valid", false, 15));
        // a species and its subspecies have one page in the guide and are two names on the Species list: the line
        // says the number of the other views
        assertEquals("10 valid species and subspecies of 27 taxa", ResultCounts.fieldGuide(26, 10, 10, "valid", false, 27));
        assertEquals("27 taxa", ResultCounts.fieldGuide(26, 26, 26, null, false, 27));
        assertEquals("27 taxa" + DOT + "13 with images", ResultCounts.fieldGuide(26, 26, 13, null, true, 27));
        // every species is valid: nothing to add
        assertEquals("15 valid species and subspecies", ResultCounts.fieldGuide(15, 15, 15, "valid", false, 15));
        // without that number (not read): the guide's own
        assertEquals("10 valid species and subspecies of 26 taxa", ResultCounts.fieldGuide(26, 10, 10, "valid", false));
        assertFalse(ResultCounts.fieldGuide(26, 10, 10, "valid", false).contains("names"));
        assertNull(ResultCounts.fieldGuide(0, 0, 0, "valid", false, 0));
        // the yellow bars say species too
        assertEquals("The field guide shows the first 200 valid species and subspecies by name. Add criteria to the search, or tick taxa on the Species list, to choose which.",
            org.calacademy.antweb.search.FieldGuideOptions.note(1104, 2087, "valid", false, 200));
        assertEquals("None of the 15 taxa of this search is among the valid species and subspecies with images. Choose All specimen names, or switch off Only taxa with images, to see them.",
            org.calacademy.antweb.search.FieldGuideOptions.note(0, 15, "valid", true, 200));
        assertEquals("The 1 taxon of this search is not among the valid species and subspecies. Choose All specimen names to see it.", org.calacademy.antweb.search.FieldGuideOptions.note(0, 1, "valid", false, 200));
    }

    // ---- item 4: "A search that finds non-ants must say they are not ants, not call them unrecognized names, and
    //      must still show them (21 October)."

    public void testASpecimenOfAnotherFamilyIsNotAnAntWhateverTheStatusOfItsName() {
        for (String status : new String[] {"unrecognized", "unidentifiable", "valid", "morphotaxon", "indetermined", null}) {
            for (String species : new String[] {"(indet)", "commodus", ""}) {
                IdentificationLevel level = IdentificationLevel.of("gryllidae", "gryllinae", "teleogryllus", species, status);
                assertEquals("Teleogryllus " + species + ", " + status, IdentificationLevel.OTHER_FAMILY, level);
                assertTrue("it is a specimen", level.countsAsSpecimen());
                assertFalse("no ant subfamily", level.countsAsSubfamily());
                assertFalse("no ant genus", level.countsAsGenus());
                assertFalse("no species", level.countsAsSpecies());
                assertFalse("not unidentified material of the ants", level.isUnidentified());
            }
        }
        // the ants are as they were, whatever the letters of the family; a row read without its family is not called "not an ant"
        assertEquals(IdentificationLevel.NAMED_SPECIES, IdentificationLevel.of("Formicidae", "myrmicinae", "pheidole", "megacephala", "valid"));
        assertEquals(IdentificationLevel.NOT_RECOGNIZED, IdentificationLevel.of("formicidae", "myrmicinae", "pheidole", "xyz", "unrecognized"));
        assertEquals(IdentificationLevel.GENUS, IdentificationLevel.of(null, "myrmicinae", "pheidole", "(indet)", "indetermined"));
        assertTrue(IdentificationLevel.isAnt(" FORMICIDAE "));
        assertTrue(IdentificationLevel.isAnt(""));
        assertFalse(IdentificationLevel.isAnt("bethylidae"));
        // the same rule for a query: an ant, and with it a species
        assertTrue(IdentificationLevel.antSql("sp").contains("sp.family"));
        assertTrue("the species of a query are ants", IdentificationLevel.speciesSql("sp").contains(IdentificationLevel.antSql("sp")));
    }

    private static List<ResultItem> antsAndOthers() {
        List<ResultItem> rows = new ArrayList<>();
        add(rows, "formicidae", "dorylinae", "ooceraea", "biroi", "valid", 2, 1);
        add(rows, "gryllidae", "gryllinae", "teleogryllus", "(indet)", "unrecognized", 3, 1);
        add(rows, "bethylidae", "pristocerinae", "pristocera", "sp1", "unrecognized", 1, 0);
        add(rows, "apidae", "apinae", "apis", "mellifera", "valid", 2, 0);
        return rows;
    }

    public void testTheCountLineSaysNonAntsApartAndNeverCallsThemUnrecognizedNames() {
        SearchTally tally = SearchTally.of(antsAndOthers());
        ResultCounts.SpeciesLines lines = ResultCounts.speciesLines(tally, 0);
        assertEquals("the species are the ants'; every specimen is a specimen", "1 taxon (1 species)" + DOT + "8 specimens" + DOT + "2 imaged specimens", lines.first);
        assertEquals("1 taxon with images" + DOT + "6 specimens in other families (not ants; 1 imaged): listed below", lines.second());
        assertEquals("6 specimens in other families (not ants; 1 imaged)", lines.otherFamilies);
        assertNull("a non-ant name is not an unrecognized name", lines.notRecognized);
        assertNull("nor unidentified material of the ants", lines.unidentified);
        assertTrue(tally.notRecognized.isEmpty());
        assertTrue(tally.unidentified.isEmpty());
        // they are still shown: each name with its family, its specimens and imaged specimens, and the criteria that find them
        List<String> shown = new ArrayList<>();
        for (SearchTally.Group g : tally.otherFamilies) shown.add(g.name + "|" + g.family + "|" + g.specimens + "|" + g.imaged + "|" + g.criteria());
        assertEquals(java.util.Arrays.asList(
            "Apis mellifera|Apidae|2|0|{family=apidae, familySearchType=equals, genus=apis, genusSearchType=equals, species=mellifera, speciesSearchType=equals}",
            "Pristocera sp1|Bethylidae|1|0|{family=bethylidae, familySearchType=equals, genus=pristocera, genusSearchType=equals, species=sp1, speciesSearchType=equals}",
            "Teleogryllus (indet)|Gryllidae|3|1|{family=gryllidae, familySearchType=equals, genus=teleogryllus, genusSearchType=equals, species=(indet), speciesSearchType=equals}"),
            shown);
        // the numbers add up: 2 of the species + 6 in other families = 8
        assertEquals(8, 2 + tally.otherFamilySpecimens());
        assertEquals(1, tally.otherFamilyImaged());
    }

    public void testTheWordsOfThePartOfOtherFamilies() {
        assertNull(ResultCounts.otherFamilies(0, 0, 0));
        assertEquals("1 specimen in another family (not an ant)", ResultCounts.otherFamilies(1, 0, 1));
        assertEquals("1 specimen in another family (not an ant; 1 imaged)", ResultCounts.otherFamilies(1, 1, 1));
        assertEquals("3 specimens in another family (not ants)", ResultCounts.otherFamilies(3, 0, 1));
        assertEquals("1,204 specimens in other families (not ants; 12 imaged)", ResultCounts.otherFamilies(1204, 12, 3));
    }

    public void testAResultWithOnlyNonAntsSaysSoAndShowsThem() {
        List<ResultItem> rows = new ArrayList<>();
        add(rows, "gryllidae", "gryllinae", "teleogryllus", "(indet)", "unrecognized", 3, 1);
        SearchTally tally = SearchTally.of(rows);
        ResultCounts.SpeciesLines lines = ResultCounts.speciesLines(tally, 0);
        assertEquals("0 taxa" + DOT + "3 specimens" + DOT + "1 imaged specimen. All 3 are in another family (not ants).", lines.first);
        assertEquals("the first line says it all", "", lines.second());
        assertEquals(1, tally.otherFamilies.size());
        add(rows, "apidae", "apinae", "apis", "mellifera", "valid", 2, 0);
        assertEquals("0 taxa" + DOT + "5 specimens" + DOT + "1 imaged specimen. All 5 are in other families (not ants).",
            ResultCounts.speciesLines(SearchTally.of(rows), 0).first);
        rows = new ArrayList<>();
        add(rows, "apidae", "apinae", "apis", "mellifera", "valid", 1, 0);
        assertEquals("0 taxa" + DOT + "1 specimen. It is in another family (not an ant).", ResultCounts.speciesLines(SearchTally.of(rows), 0).first);
    }

    public void testTheTallyCountedByTheDatabaseReadsTheFamilyToo() {
        // {subfamily, genus, species, subspecies, status, specimens, imaged, family}: AdvancedSearch.tally
        List<String[]> counts = new ArrayList<>();
        counts.add(new String[] {"dorylinae", "ooceraea", "biroi", null, "valid", "2", "1", "formicidae"});
        counts.add(new String[] {"gryllinae", "teleogryllus", "(indet)", null, "unrecognized", "3", "1", "gryllidae"});
        counts.add(new String[] {"myrmicinae", "pheidole", "xyz", null, "unrecognized", "1", "0", "formicidae"});
        SearchTally tally = SearchTally.ofCounts(counts);
        assertEquals(1, tally.species());
        assertEquals(1, tally.notRecognized.size());
        assertEquals("Pheidole xyz", tally.notRecognized.get(0).name);
        assertEquals(1, tally.otherFamilies.size());
        assertEquals("Teleogryllus (indet)", tally.otherFamilies.get(0).name);
        assertEquals(3, tally.otherFamilySpecimens());
        assertTrue(SearchTally.COUNT_SQL_FAMILY.contains("family"));
    }
}
