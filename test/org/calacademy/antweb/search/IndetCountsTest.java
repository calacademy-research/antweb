package test.org.calacademy.antweb.search;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import junit.framework.TestCase;

import org.calacademy.antweb.search.ResultCounts;
import org.calacademy.antweb.search.ResultItem;
import org.calacademy.antweb.search.SearchLinks;
import org.calacademy.antweb.search.SearchTally;

/**
 * The count lines of a search by the general rule of taxonomic counts (Brian Fisher, 23 Dec 2026), without a
 * database: his examples word for word, "identified to genus or higher" when the ranks are mixed, a part left out
 * when it counts nothing, and the links that narrow a search to its unidentified material. The same searches read
 * from the database: IndetSearchDbTest.
 */
public class IndetCountsTest extends TestCase {

    private static final String DOT = " \u00b7 ";

    private static void add(List<ResultItem> rows, String subfamily, String genus, String species, String status, int n, int imaged, int types) {
        for (int i = 0; i < n; i++) {
            ResultItem r = new ResultItem();
            r.setCode("c" + rows.size());
            r.setSubfamily(subfamily);
            r.setGenus(genus);
            r.setSpecies(species);
            r.setFullName(genus + " " + species);
            r.setStatus(status);
            r.setAntImageCount(i < imaged ? 3 : 0);
            r.setType(i < types ? "holotype" : null);
            rows.add(r);
        }
    }

    private static List<ResultItem> item3() {
        List<ResultItem> rows = new ArrayList<>();
        add(rows, "dorylinae", "lioponera", "longitarsus", "valid", 60, 4, 0);
        add(rows, "dorylinae", "lioponera", "vespula", "valid", 50, 3, 0);
        add(rows, "dorylinae", "lioponera", "mg001", "morphotaxon", 40, 3, 0);
        add(rows, "dorylinae", "lioponera", "mg002", "morphotaxon", 20, 0, 0);
        add(rows, "dorylinae", "lioponera", "(indet)", "indetermined", 50, 4, 0);
        return rows;
    }

    public void testTheExampleOfItem3WordForWord() {
        ResultCounts.SpeciesLines lines = ResultCounts.speciesLines(SearchTally.of(item3()), 0);
        assertEquals("4 taxa (2 species, 2 morphospecies) \u00b7 220 specimens \u00b7 14 imaged specimens", lines.first);
        assertEquals("3 taxa with images \u00b7 50 specimens identified only to genus (4 imaged): show them", lines.second());
        assertEquals("3 taxa with images", lines.withImages);
        assertEquals("50 specimens identified only to genus (4 imaged)", lines.unidentified);
        assertNull(lines.notRecognized);
    }

    public void testTheExampleOfItem5WordForWord() {
        List<ResultItem> rows = new ArrayList<>();
        add(rows, "dorylinae", "parasyscia", "(indet)", "indetermined", 37, 12, 0);
        ResultCounts.SpeciesLines lines = ResultCounts.speciesLines(SearchTally.of(rows), 0);
        assertEquals("0 taxa \u00b7 37 specimens \u00b7 12 imaged specimens. All 37 are identified only to genus.", lines.first);
        assertEquals("", lines.second());
        assertEquals(lines.first, ResultCounts.onlyUnidentified(37, 12, "genus"));
        assertEquals("0 taxa" + DOT + "1 specimen. It is identified only to subfamily.", ResultCounts.onlyUnidentified(1, 0, "subfamily"));
        assertEquals("0 taxa" + DOT + "1,200 specimens" + DOT + "400 imaged specimens" + DOT + "1\u2013300 shown. All 1,200 are identified to genus or higher.",
            ResultCounts.onlyUnidentified(1200, 400, "mixed", "1\u2013300 shown"));
    }

    public void testAPartThatCountsNothingIsLeftOut() {
        List<ResultItem> rows = new ArrayList<>();
        add(rows, "myrmicinae", "pheidole", "megacephala", "valid", 3, 0, 0);
        ResultCounts.SpeciesLines lines = ResultCounts.speciesLines(SearchTally.of(rows), 0);
        assertEquals("1 taxon (1 species)" + DOT + "3 specimens", lines.first);
        assertEquals("no image, no type, nothing unidentified: no second line", "", lines.second());
        add(rows, "myrmicinae", "pheidole", "megacephala", "valid", 1, 1, 1);
        lines = ResultCounts.speciesLines(SearchTally.of(rows), 0);
        assertEquals("1 taxon (1 species)" + DOT + "4 specimens" + DOT + "1 imaged specimen", lines.first);
        assertEquals("1 taxon with images" + DOT + "1 with type specimens", lines.second());
        assertEquals("no specimen: the one sentence of every view", ResultCounts.NO_SPECIMENS, ResultCounts.speciesLines(SearchTally.of(new ArrayList<>()), 0).first);
        // only morphospecies: the kinds are said
        rows.clear();
        add(rows, "myrmicinae", "pheidole", "mg01", "morphotaxon", 2, 0, 1);
        lines = ResultCounts.speciesLines(SearchTally.of(rows), 0);
        assertEquals("1 taxon (1 morphospecies)" + DOT + "2 specimens", lines.first);
        assertEquals("1 taxon with type specimens", lines.second());
    }

    /** Species, subspecies and morphospecies apart (Brian Fisher, 28 Dec 2026, D-732); a morphospecies with a third name is a morphospecies. */
    public void testSpeciesAndSubspeciesAreSaidApart() {
        List<ResultItem> rows = new ArrayList<>();
        add(rows, "myrmicinae", "pheidole", "megacephala", "valid", 2, 0, 0);
        addSubspecies(rows, "megacephala", "rotundata", "valid");
        addSubspecies(rows, "megacephala", "null", "valid");
        add(rows, "myrmicinae", "pheidole", "mg01", "morphotaxon", 1, 0, 0);
        addSubspecies(rows, "mg02", "a", "morphotaxon");
        SearchTally tally = SearchTally.of(rows);
        assertEquals(4, tally.species());
        assertEquals("4 taxa (1 species, 1 subspecies, 2 morphospecies)" + DOT + "6 specimens", ResultCounts.speciesLines(tally, 0).first);
    }

    private static void addSubspecies(List<ResultItem> rows, String species, String subspecies, String status) {
        add(rows, "myrmicinae", "pheidole", species, status, 1, 0, 0);
        ResultItem r = rows.get(rows.size() - 1);
        r.setSubspecies(subspecies);
        if (!"null".equals(subspecies)) r.setFullName("pheidole " + species + " " + subspecies);
    }

    public void testRanksAndMixedRanks() {
        List<ResultItem> rows = new ArrayList<>();
        add(rows, "myrmicinae", "pheidole", "megacephala", "valid", 2, 0, 0);
        add(rows, "myrmicinae", "(myrmicinae)", "(indet)", "indetermined", 1, 0, 0);
        SearchTally tally = SearchTally.of(rows);
        assertEquals("subfamily", tally.unidentifiedRank());
        assertEquals("1 specimen identified only to subfamily: show it", ResultCounts.speciesLines(tally, 0).second());
        assertEquals("Myrmicinae (indet)", tally.unidentified.get(0).name);
        add(rows, "(formicidae)", "(formicidae)", "(indet)", "indetermined", 2, 1, 0);
        tally = SearchTally.of(rows);
        assertEquals("mixed", tally.unidentifiedRank());
        assertEquals("3 specimens identified to genus or higher (1 imaged): show them", ResultCounts.speciesLines(tally, 0).second());
        assertEquals("5 specimens identified only to family", ResultCounts.unidentified(5, 0, "family"));
        assertNull(ResultCounts.unidentified(0, 0, null));
        // the species count never has them
        assertEquals(1, tally.species());
        assertEquals("1 taxon (1 species)" + DOT + "5 specimens" + DOT + "1 imaged specimen", ResultCounts.speciesLines(tally, 0).first);
    }

    /** Item 6: on their own part of the line, so the numbers add up. */
    public void testNamesAntCatCallsUnidentifiableOrUnrecognized() {
        List<ResultItem> rows = item3();
        add(rows, "dorylinae", "lioponera", "notinantcat", "unrecognized", 5, 1, 0);
        SearchTally tally = SearchTally.of(rows);
        ResultCounts.SpeciesLines lines = ResultCounts.speciesLines(tally, 0);
        assertEquals("not a species", "4 taxa (2 species, 2 morphospecies)" + DOT + "225 specimens" + DOT + "15 imaged specimens", lines.first);
        assertEquals("not \"(indet)\" either", "3 taxa with images" + DOT + "50 specimens identified only to genus (4 imaged): show them" + DOT
            + "1 unrecognized name (5 specimens, 1 imaged): listed below", lines.second());
        assertEquals(225, 170 + tally.unidentifiedSpecimens() + tally.notRecognizedSpecimens());
        add(rows, "dorylinae", "lioponera", "dubia", "unidentifiable", 2, 0, 0);
        assertEquals("2 unidentifiable or unrecognized names (7 specimens, 1 imaged)", ResultCounts.speciesLines(SearchTally.of(rows), 0).notRecognized);
        assertEquals("1 unidentifiable name (2 specimens)", ResultCounts.notRecognized(1, 2, 0, true, false));
        assertNull(ResultCounts.notRecognized(0, 0, 0, false, false));
    }

    public void testASearchCutAtItsLimitSaysSoOnTheFirstLine() {
        assertEquals("4 taxa (2 species, 2 morphospecies)" + DOT + "220 specimens" + DOT + "14 imaged specimens" + DOT
            + "the search stopped at 220 specimens, so these counts are incomplete", ResultCounts.speciesLines(SearchTally.of(item3()), 220).first);
    }

    public void testTheLinksNarrowTheSearchToThoseSpecimens() {
        SearchTally tally = SearchTally.of(item3());
        String query = "searchMethod=advancedSearch&family=Formicidae&genus=Lioponera&genusSearchType=equals&species=&speciesSearchType=contains&imagesOnly=off"
            + "&resultRank=species&output=list&page=3&ticked=1";
        assertEquals("searchMethod=advancedSearch&family=Formicidae&genus=Lioponera&genusSearchType=equals&species=%28indet%29&speciesSearchType=equals"
            + "&resultRank=specimen&output=list", SearchLinks.narrowed(query, tally.unidentifiedCriteria(), false));
        assertEquals("searchMethod=advancedSearch&family=Formicidae&genus=lioponera&genusSearchType=equals&species=%28indet%29&speciesSearchType=equals"
            + "&imagesOnly=on&resultRank=specimen&output=list", SearchLinks.narrowed(query, tally.unidentified.get(0).criteria(), true));
        Map<String, String> name = new LinkedHashMap<>();
        name.put("name", "lioponera dubia");
        name.put("searchType", "equals");
        assertEquals("a name replaces the names of a view of ticked names", "country=Kenya&name=lioponera+dubia&searchType=equals&resultRank=specimen&output=list",
            SearchLinks.narrowed("country=Kenya&name=a%2Cb&searchType=contains&allName=x&allSearchType=contains&output=viewImages&one=1", name, false));
        // unidentified specimens that differ in their epithet: no criterion of the form says them all
        List<ResultItem> rows = item3();
        add(rows, "dorylinae", "lioponera", "sp", "indetermined", 1, 0, 0);
        tally = SearchTally.of(rows);
        assertNull(tally.unidentifiedCriteria());
        assertNull(tally.unidentified.get(0).criteria());
        assertEquals(51, tally.unidentifiedSpecimens());
    }

    /** Production review of 9.5.0 (23 Dec 2026): Compare images' column heads and the Species list's Imaged column
     *  differed for one search. A column's imaged specimens are those with an image of the ant, the Species list's
     *  rule (a specimen with only a ventral or field image too), though its tiles show head, profile and dorsal. */
    @SuppressWarnings("unchecked")
    public void testACompareColumnCountsEverySpecimenWithAnImageOfTheAnt() {
        org.calacademy.antweb.search.CompareImages c = new org.calacademy.antweb.search.CompareImages(java.util.Arrays.asList("Mystrium oberthueri"));
        c.add("a1", "mystrium", "oberthueri", null, "worker", null, null, "Madagascar", "h", 1);
        c.add("a1", "mystrium", "oberthueri", null, "worker", null, null, "Madagascar", "l", 1);
        c.add("a2", "mystrium", "oberthueri", null, "worker", null, null, "Madagascar", "f", 1);    // a field image only
        c.add("a3", "mystrium", "oberthueri", null, "worker", null, null, "Madagascar", "l", 1);    // a label only: not imaged
        Map<String, Object> data = new com.google.gson.Gson().fromJson(c.toJson(), Map.class);
        Map<String, Object> column = ((List<Map<String, Object>>) data.get("columns")).get(0);
        assertEquals(1, ((List<Object>) column.get("specimens")).size());
        assertEquals("the head's number: imaged specimens by the one rule", 2, ((Number) column.get("imaged")).intValue());
    }

    public void testCompareImagesAndViewImagesSayWhatIsNotASpeciesApart() {
        assertEquals("220 specimens" + DOT + "3 taxa with images \u00b7 One worker per taxon" + DOT + "1 name not identified to species",
            ResultCounts.compareImagesOne(220, "worker", 3, 1, false));
        assertEquals("37 specimens" + DOT + "0 taxa with images" + DOT + "2 names not identified to species", ResultCounts.compareImagesOne(37, "all", 0, 2, false));
        assertEquals("nothing unnamed: the line as before", ResultCounts.compareImagesOne(463, "queen", 3, false), ResultCounts.compareImagesOne(463, "queen", 3, 0, false));
        assertEquals("None of the 2 taxa of this search has images. 4 imaged specimens are not identified to species.", ResultCounts.noSpeciesImaged(2, 4));
        assertEquals("The 1 taxon of this search has no images. 1 imaged specimen is not identified to species.", ResultCounts.noSpeciesImaged(1, 1));
    }
}
