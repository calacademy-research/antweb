package test.org.calacademy.antweb.search;

import junit.framework.TestCase;

import org.calacademy.antweb.search.AdvancedSearch;
import org.calacademy.antweb.search.AdvancedSearchAction;
import org.calacademy.antweb.search.AdvancedSearchResults;
import org.calacademy.antweb.search.MapResultsAction;
import org.calacademy.antweb.search.OldNameNote;
import org.calacademy.antweb.search.ResultItem;
import org.calacademy.antweb.search.SearchAction;
import org.calacademy.antweb.search.SearchHints;
import org.calacademy.antweb.search.SearchLinks;
import org.calacademy.antweb.search.SearchPaging;
import org.calacademy.antweb.search.SearchParameters;
import org.calacademy.antweb.search.TaxonTable;

import java.util.Arrays;
import java.util.List;

/**
 * The result views of an advanced search (2026-12-21, Brian Fisher and the reviewers): one tool bar on every view,
 * each button the same search in another view; what was searched in one line; field guide and download from the
 * address. Pure logic only (no database). Run by .github/workflows/tests.yaml.
 */
public class ResultViewsTest extends TestCase {

    private static final String Q = "searchMethod=advancedSearch&genus=Tapinoma&country=Madagascar";

    /** A button of the tool bar carries the whole search and its sort, and drops what belongs to one view. */
    public void testBaseQueryKeepsTheSearchAndItsSort() {
        assertEquals(Q + "&sortBy=country&sortOrder=down",
            SearchLinks.baseQuery("output=list&" + Q + "&resultRank=species&sortBy=country&sortOrder=down&page=3&sorted=1&t=&x=4&y=5&ticked=1"));
        assertEquals(Q, SearchLinks.baseQuery(Q));
        assertEquals("", SearchLinks.baseQuery(null));
        // a pasted list keeps its encoded line breaks
        assertEquals("searchMethod=advancedSearch&name=Mystrium+rogeri%0AMystrium+mysticum",
            SearchLinks.baseQuery("searchMethod=advancedSearch&name=Mystrium+rogeri%0AMystrium+mysticum&output=compareImages"));
    }

    /** The view shown, so its button is marked. */
    public void testCurrentView() {
        assertEquals("list", SearchLinks.current(null, null));
        assertEquals("list", SearchLinks.current("list", "specimen"));
        assertEquals("species", SearchLinks.current("list", "species"));
        assertEquals("species", SearchLinks.current("", "genus"));
        assertEquals("viewImages", SearchLinks.current("viewImages", "species"));
        assertEquals("map", SearchLinks.current("mapSpecimen", null));
        assertEquals("map", SearchLinks.current("mapLocality", null));
        assertEquals("compareImages", SearchLinks.current("compareImages", null));
        assertEquals("fieldGuide", SearchLinks.current("fieldGuide", "species"));
    }

    /** The browser tab of a result view names the view and the search (Brian Fisher, 2026-12-21: two tabs with two
     *  searches read the same, "Search Results by Taxon - AntWeb"): "<View name>: <search line> - AntWeb", the line of
     *  the page (getSearchLine) as plain text, cut at about 80 characters. */
    public void testTabTitleNamesTheViewAndTheSearch() {
        assertEquals("Specimen list", SearchLinks.viewName("list", "specimen"));
        assertEquals("Species list", SearchLinks.viewName("species", "species"));
        assertEquals("Genus list", SearchLinks.viewName("species", "genus"));
        assertEquals("Subfamily list", SearchLinks.viewName("species", "subfamily"));
        assertEquals("View images", SearchLinks.viewName("viewImages", null));
        assertEquals("Map", SearchLinks.viewName("map", null));
        assertEquals("Compare images", SearchLinks.viewName("compareImages", "species"));
        assertEquals("Field guide", SearchLinks.viewName("fieldGuide", null));
        assertEquals("Species list: 2 places: Comoros, Mayotte - AntWeb",
            SearchLinks.viewTitle("Species list", "2 places: Comoros, Mayotte", "old"));
        // a search of everything (no criterion in the line): the view alone
        assertEquals("Map - AntWeb", SearchLinks.viewTitle("Map", " ", "old"));
        // not a result view of a search (no line was made): the page's own title stays
        assertEquals("Field Guide - AntWeb", SearchLinks.viewTitle("Field guide", null, "Field Guide - AntWeb"));
        // a long line is cut at a word, at about 80 characters, with three full stops
        String longLine = "Genus is Tetramorium \u00b7 Country is Madagascar \u00b7 Collected by contains Fisher \u00b7 Method contains sifted litter \u00b7 Habitat contains rainforest";
        String cut = SearchLinks.titleLine(longLine);
        assertEquals("Genus is Tetramorium \u00b7 Country is Madagascar \u00b7 Collected by contains Fisher...", cut);
        assertTrue(cut.length() <= SearchLinks.TITLE_LINE_MAX + 3);
        assertEquals("View images: " + cut + " - AntWeb", SearchLinks.viewTitle("View images", longLine, "old"));
        // one long word: cut at the limit
        assertEquals(SearchLinks.TITLE_LINE_MAX + 3, SearchLinks.titleLine("x".repeat(200)).length());
        // plain text: line breaks and runs of spaces become one space (the layout escapes the title)
        assertEquals("Genus is <i>Mystrium</i> a b", SearchLinks.titleLine("Genus is <i>Mystrium</i>\n a   b"));
    }

    /** The classic form sends its empty choices with every search: genus=none, subfamily=none (the first, blank option
     *  of each list) and redFlagOption=exclude (the default). A search of specimen codes from that form read
     *  "Searched: Genus is None · Subfamily is None · ... · Red flag is exclude", also in the page title (a tester,
     *  23 Dec 2026). Only what the person set is said; the whole value is compared, so a genus is never mistaken. */
    public void testTheFormsEmptyChoicesAreNotSaid() {
        SearchParameters p = new SearchParameters();
        p.setFamily("formicidae");
        p.setFamilySearchType("equals");
        p.setStatusSet("all");
        p.setGenus("none");
        p.setGenusSearchType("equals");
        p.setSubfamily("none");
        p.setSubfamilySearchType("equals");
        p.setSpecimenCode("casent0172015");
        p.setSpecimenCodeSearchType("equals");
        p.setRedFlagOption("exclude");
        assertEquals("Specimen code is casent0172015", AdvancedSearchAction.getSearchLine(p));
        String title = new AdvancedSearchAction().getSearchTitle(p);
        assertFalse(title, title.contains("None") || title.toLowerCase().contains("exclude") || title.toLowerCase().contains("redflag"));
        assertTrue(title, title.contains("Specimen Code is Casent0172015"));
        // whatever the case, and with spaces
        p.setGenus(" None ");
        p.setSubfamily("NONE");
        assertEquals("Specimen code is casent0172015", AdvancedSearchAction.getSearchLine(p));
        // a red flag choice that is not the default is said
        p.setRedFlagOption("only");
        assertEquals("Specimen code is casent0172015 · Only red-flagged specimens", AdvancedSearchAction.getSearchLine(p));
        p.setRedFlagOption("include");
        // Brian Fisher, 23 Dec 2026: the line says nothing by default; when they are shown it says so
        assertEquals("Specimen code is casent0172015 · Red-flagged specimens shown", AdvancedSearchAction.getSearchLine(p));
        // real names that begin or end like the empty choice are said as ever
        p.setRedFlagOption(null);
        p.setGenus("Nothomyrmecia");
        p.setSubfamily("nonexistinae");
        assertEquals("Genus is Nothomyrmecia · Subfamily is Nonexistinae · Specimen code is casent0172015", AdvancedSearchAction.getSearchLine(p));
        assertTrue(AdvancedSearchAction.isEmptyChoice("genus", "none") && AdvancedSearchAction.isEmptyChoice("subfamily", "None"));
        assertTrue(AdvancedSearchAction.isEmptyChoice("redFlagOption", "exclude"));
        assertFalse(AdvancedSearchAction.isEmptyChoice("genus", "Nothomyrmecia") || AdvancedSearchAction.isEmptyChoice("species", "none")
            || AdvancedSearchAction.isEmptyChoice("genus", "exclude") || AdvancedSearchAction.isEmptyChoice("redFlagOption", "only"));
        // the query leaves the empty choice out whatever its case (it compared "none" exactly)
        assertTrue(AdvancedSearch.isNoChoice("none") && AdvancedSearch.isNoChoice("None") && AdvancedSearch.isNoChoice(" NONE "));
        assertFalse(AdvancedSearch.isNoChoice("Nothomyrmecia") || AdvancedSearch.isNoChoice("") || AdvancedSearch.isNoChoice(null));
    }

    /** What was searched, in one line: the title's wording with a middle dot, without what every search has. */
    public void testSearchLine() {
        SearchParameters p = new SearchParameters();
        p.setFamily("formicidae");
        p.setFamilySearchType("equals");
        p.setStatusSet("all");
        p.setGenus("tapinoma");
        p.setGenusSearchType("equals");
        p.setCountry("Madagascar");
        assertEquals("Genus is Tapinoma \u00b7 Country is Madagascar", AdvancedSearchAction.getSearchLine(p));
        // the title keeps its commas and its words (the field guide and the search log use it)
        assertEquals("Genus is Tapinoma, Family is Formicidae, Country is Madagascar, StatusSet is All", new AdvancedSearchAction().getSearchTitle(p));
        p.setCollectedBy("fisher");
        p.setCollectedBySearchType("contains");
        p.setImagesOnly("on");
        p.setTypes("off");
        p.setDateCollected("2020-01-01");
        p.setDateCollectedSearchType("greaterThanOrEqual");
        // values are shown as typed (2026-12-21, C15: "Malaise, sifted litter" read "Malaise, Sifted Litter"); a
        // subfamily or genus keeps its capital, as AntWeb writes the name whatever the case of a link
        assertEquals("Genus is Tapinoma \u00b7 Collected by contains fisher \u00b7 Only specimens with images \u00b7 Country is Madagascar"
            + " \u00b7 Date collected is at least 2020-01-01", AdvancedSearchAction.getSearchLine(p));
        SearchParameters typed = new SearchParameters();
        typed.setMethod("Malaise, sifted litter");
        typed.setMethodSearchType("contains");
        typed.setElevation("high");
        typed.setElevationSearchType("equals");
        assertEquals("Method contains Malaise, sifted litter \u00b7 Elevation is high", AdvancedSearchAction.getSearchLine(typed));
        // a pasted list reads as in the title
        SearchParameters names = new SearchParameters();
        names.setName("Mystrium rogeri\nMystrium mysticum");
        names.setSearchType("equals");
        assertEquals("2 names: Mystrium rogeri, Mystrium mysticum", AdvancedSearchAction.getSearchLine(names));
    }

    /** Edit search opens the form with the search and the view chosen, without the page and the marks of a click. */
    public void testFormQueryKeepsTheView() {
        assertEquals(Q + "&resultRank=species&output=list&sortBy=country",
            SearchLinks.formQuery(Q + "&resultRank=species&output=list&sortBy=country&page=2&sorted=1&ticked=1&x=3&y=4"));
    }

    /** The field guide of a large search is cut at a stated number of species, and says so. */
    public void testFieldGuideCapNote() {
        assertEquals(200, SearchAction.FIELD_GUIDE_MAX_SPECIES);
        assertNull(SearchAction.fieldGuideNote(200));
        assertNull(SearchAction.fieldGuideNote(3));
        assertEquals("This search has 1,412 species; the field guide shows the first 200 by name. Add criteria to the search, or tick species on the Species list, to choose which.",
            SearchAction.fieldGuideNote(1412));
        assertEquals("fieldGuide", SearchLinks.current("fieldGuide", null));
    }

    private static ResultItem item(String genus, String species, String country, int images, String type) {
        ResultItem r = new ResultItem();
        r.setGenus(genus);
        r.setSpecies(species);
        r.setFullName(genus + " " + species);
        r.setSubfamily("myrmicinae");
        r.setCountry(country);
        r.setImageCount(images);
        r.setType(type);
        return r;
    }

    /** The species list downloads its own table: species, specimens, imaged, types and the countries' columns. */
    public void testSpeciesTableFile() {
        List<ResultItem> specimens = Arrays.asList(
            item("tetramorium", "simillimum", "Comoros", 3, null),
            item("tetramorium", "simillimum", "Mayotte", 0, "holotype"),
            item("tetramorium", "simillimum", "Mayotte", 0, ""),
            item("pheidole", "megacephala", "Comoros", 0, null));
        List<ResultItem> taxa = Arrays.asList(item("pheidole", "megacephala", null, 0, null), item("tetramorium", "simillimum", null, 0, null));
        // the countries as on the page: most specimens first (here two each: by name)
        assertEquals("Species\tSpecimens\tImaged\tType specimen records\tComoros\tMayotte\n"
            + "Pheidole megacephala\t1\t0\t0\t1\t0\n"
            + "Tetramorium simillimum\t3\t1\t1\t1\t2\n", TaxonTable.tsv(specimens, taxa, "species"));
        List<ResultItem> genera = Arrays.asList(item("tetramorium", null, null, 0, null));
        assertEquals("Genus\tSpecimens\tImaged\tType specimen records\tComoros\tMayotte\nTetramorium\t3\t1\t1\t1\t2\n", TaxonTable.tsv(specimens, genera, "genus"));
        // a tab or a line break in a name never breaks a row
        List<ResultItem> odd = Arrays.asList(item("a\tb", "c\nd", null, 0, null));
        assertEquals("Species\tSpecimens\tImaged\tType specimen records\nA b c d\t0\t0\t0\n", TaxonTable.tsv(Arrays.asList(), odd, "species"));
    }

    /** The specimen list without a sort is by taxon name, then code; names not identified to species ("(indet)")
     *  come after the named species of their genus. */
    public void testListOrderByTaxonName() {
        String byName = SearchPaging.orderBy("taxonname", null);
        assertEquals("coalesce(sp.genus, '') = '', sp.genus, (sp.species like '(%'), coalesce(sp.species, '') = '', sp.species, "
            + "coalesce(sp.subspecies, '') = '', sp.subspecies, sp.code", byName);
        assertEquals(byName, SearchPaging.orderBy("name", null));
        String down = SearchPaging.orderBy("taxonname", "down");
        assertTrue(down, down.contains("sp.genus desc, (sp.species like '(%'), ") && down.contains("sp.species desc"));
        assertEquals("sp.code", SearchPaging.orderBy(null, null));   // elsewhere a list without a sort is by code, as before
    }

    /** The names and places of a search read as a count and a list (2026-12-22, Brian Fisher: "we need to improve
     *  'Name is one of 3 names': what does that mean"): "3 names: A, B, C" (a view of ticked names shows the whole search's
     *  line), "2 places: Comoros, Mayotte". One name, one place and the other criteria read as before. */
    public void testNameAndPlaceListsReadAsACountAndAList() {
        SearchParameters p = new SearchParameters();
        p.setGenus("Mystrium");
        p.setGenusSearchType("equals");
        p.setName("Mystrium barrybressleri\nMystrium eques\nMystrium janovitzi");
        p.setSearchType("equals");
        p.setPlaces("Madagascar");
        assertEquals("Genus is Mystrium \u00b7 3 names: Mystrium barrybressleri, Mystrium eques, Mystrium janovitzi \u00b7 Place is Madagascar",
            AdvancedSearchAction.getSearchLine(p));
        // a view of ticked names shows the search as typed, without the ticked names (22 Dec 2026; ResultCountsTest)
        assertEquals("Genus is Mystrium \u00b7 Place is Madagascar", AdvancedSearchAction.getSearchLineOfAll(p, null, null));
        // a long list is cut as before, after three names; names stay as typed
        SearchParameters many = new SearchParameters();
        many.setName("mystrium rogeri\nMystrium mysticum\nMystrium eques\nMystrium janovitzi");
        many.setSearchType("equals");
        assertEquals("4 names: mystrium rogeri, Mystrium mysticum, Mystrium eques, ...", AdvancedSearchAction.getSearchLine(many));
        // Contains with a genus alone among the names; every entry a part of a name; none of
        SearchParameters mixed = new SearchParameters();
        mixed.setName("Mystrium rogeri\nStigmatomma");
        mixed.setSearchType("contains");
        assertEquals("2 names (is or contains): Mystrium rogeri, Stigmatomma", AdvancedSearchAction.getSearchLine(mixed));
        mixed.setSearchType("notEquals");
        assertEquals("None of 2 names: Mystrium rogeri, Stigmatomma", AdvancedSearchAction.getSearchLine(mixed));
        // one name stays "Name is X"
        SearchParameters one = new SearchParameters();
        one.setName("Mystrium rogeri");
        one.setSearchType("equals");
        assertEquals("Name is Mystrium rogeri", AdvancedSearchAction.getSearchLine(one));
        // places
        SearchParameters places = new SearchParameters();
        places.setPlaces("Comoros\nMayotte");
        assertEquals("2 places: Comoros, Mayotte", AdvancedSearchAction.getSearchLine(places));
        assertEquals("Species list: 2 places: Comoros, Mayotte - AntWeb",
            SearchLinks.viewTitle("Species list", AdvancedSearchAction.getSearchLine(places), "old"));
        // a type search
        assertEquals("Type of 2 names: Cataulacus regularis, Mystrium rogeri", org.calacademy.antweb.search.TypeOf.line("Cataulacus regularis\nMystrium rogeri"));
        assertEquals("Type of 4 names: Aa bb, Cc dd, Ee ff, ...", org.calacademy.antweb.search.TypeOf.line("Aa bb, Cc dd, Ee ff, Gg hh"));
        assertEquals("Type of Cataulacus regularis", org.calacademy.antweb.search.TypeOf.line("Cataulacus regularis"));
    }

    /** The tool bar keeps the choice of View images' Show switch (one=0 all specimens, one=1) between the views. */
    public void testToolBarKeepsTheShowChoice() {
        assertEquals("&one=0", SearchLinks.keptOne("0"));
        assertEquals("&one=1", SearchLinks.keptOne(" 1 "));
        assertEquals("", SearchLinks.keptOne(null));
        assertEquals("", SearchLinks.keptOne(""));
        assertEquals("", SearchLinks.keptOne("0&x=1"));
        assertEquals("country=Mayotte", SearchLinks.baseQuery("country=Mayotte&output=viewImages&one=0"));
    }

    /** The map of a search leads with the number of names mapped (2026-12-22, Brian Fisher: "26 names mapped"). */
    public void testMapNamesLine() {
        // "species" for a count, "names" only for what was typed or ticked (wording review, 22 Dec 2026)
        assertEquals("26 species: 4,524 specimens at 401 localities; 373 localities have coordinates",
            org.calacademy.antweb.Map.namesLine(26, false, org.calacademy.antweb.Map.statsLine(4524, 401, 373, 373, 8000)));
        assertEquals("1 species: 2 specimens at 1 locality; 1 locality has coordinates",
            org.calacademy.antweb.Map.namesLine(1, false, org.calacademy.antweb.Map.statsLine(2, 1, 1, 1, 8000)));
        assertEquals("3 names: 463 specimens at 106 localities. One dot per locality, split where species share it.",
            org.calacademy.antweb.Map.namesLine(3, true, org.calacademy.antweb.Map.statsLine(463, 0, 106, 106, 8000)));
        assertEquals("1 name: 2 specimens at 1 locality. One dot per locality, split where species share it.",
            org.calacademy.antweb.Map.namesLine(1, true, org.calacademy.antweb.Map.statsLine(2, 0, 1, 1, 8000)));
        assertEquals("1,204 species: 60,000 specimens", org.calacademy.antweb.Map.namesLine(1204, false, "60,000 specimens"));
        // nothing counted (a stored map of a museum), or no line: as it was
        assertEquals("2 specimens", org.calacademy.antweb.Map.namesLine(0, false, "2 specimens"));
        assertNull(org.calacademy.antweb.Map.namesLine(3, true, null));
        // the names are those of the species list of the same search: its species, named and morphospecies, among
        // the specimens mapped; "(indet)" is never a species (Brian Fisher, 23 Dec 2026, the general rule of
        // taxonomic counts; until then "(indet)" names were counted here)
        java.util.ArrayList<ResultItem> rows = new java.util.ArrayList<>();
        rows.add(nameRow("a1", "mystrium", "Mystrium rogeri"));
        rows.add(nameRow("a2", "mystrium", "Mystrium rogeri"));
        rows.add(nameRow("a3", "mystrium", "Mystrium mg01"));
        rows.add(nameRow("a4", "mystrium", "Mystrium (indet)"));
        rows.add(nameRow("a5", "(formicidae)", "(formicidae) (indet)"));   // not identified to genus: not in the species list
        assertEquals(2, MapResultsAction.namesMapped(null, rows));
        assertEquals(new AdvancedSearchResultsProbe(rows).speciesCount(), MapResultsAction.namesMapped(null, rows));
        assertEquals(2, MapResultsAction.namesMapped(java.util.List.of("a1", "a2", "a3"), rows));
        assertEquals(0, MapResultsAction.namesMapped(java.util.List.of(), rows));
    }

    private static ResultItem nameRow(String code, String genus, String fullName) {
        ResultItem item = new ResultItem();
        item.setCode(code);
        item.setGenus(genus);
        item.setFullName(fullName);
        item.setSpecies(fullName.substring(fullName.indexOf(' ') + 1));
        return item;
    }

    private static final class AdvancedSearchResultsProbe {
        private final AdvancedSearchResults results = new AdvancedSearchResults();
        AdvancedSearchResultsProbe(java.util.ArrayList<ResultItem> rows) { results.setResults(rows); }
        int speciesCount() { return results.getSpeciesList().size(); }
    }

    /** The line over the map of a search, in plain words with thousands separators. */
    public void testMapStatsLine() {
        assertEquals("1,033 specimens at 239 localities; 228 localities have coordinates",
            org.calacademy.antweb.Map.statsLine(1033, 239, 228, 228, 8000));
        assertEquals("2 specimens at 1 locality; 1 locality has coordinates", org.calacademy.antweb.Map.statsLine(2, 1, 1, 1, 8000));
        // a map that cannot draw every point says how its points were chosen (2026-12-21, review of #508, C12)
        assertEquals("60,000 specimens at 9,120 localities; the map shows 8,000 of the 9,010 localities with coordinates (the first 8,000 by species name; narrow the search to see the others)",
            org.calacademy.antweb.Map.statsLine(60000, 9120, 8000, 9010, 8000));
        // a map of specimens: one dot per species at each locality; one word, "localities" (wording review, 22 Dec 2026)
        assertEquals("412 specimens at 97 localities. One dot per locality, split where species share it.",
            org.calacademy.antweb.Map.statsLine(412, 0, 97, 97, 8000));
        assertEquals("1 specimen at 1 locality. One dot per locality, split where species share it.", org.calacademy.antweb.Map.statsLine(1, 0, 1, 1, 8000));
        assertEquals("12,000 specimens; the map shows 8,000 of 9,500 localities (the first 8,000 by species name). One dot per locality, split where species share it.",
            org.calacademy.antweb.Map.statsLine(12000, 0, 8000, 9500, 8000));
        // the headings of the lists: lower case nouns
        assertEquals("27 species (from 4,565 specimens)", SearchLinks.listHeading("species", 27, 4565));
        assertEquals("1 genus (from 1 specimen)", SearchLinks.listHeading("genus", 1, 1));
        assertEquals("3 subfamilies (from 12 specimens)", SearchLinks.listHeading("subfamily", 3, 12));
        assertEquals(" (from 12 specimens)", SearchLinks.listHeading("species", null, 12));   // as it was
    }

    private static ResultItem at(String code, String locality, String genus, String species) {
        ResultItem r = item(genus, species, "Madagascar", 0, null);
        r.setCode(code);
        r.setLocalityCode(locality);
        return r;
    }

    /** A locality's popup on the map of a search: the specimens and species of the search there. */
    public void testLocalityCounts() {
        List<ResultItem> results = Arrays.asList(at("c1", "L1", "pheidole", "a"), at("c2", "L1", "pheidole", "a"),
            at("c3", "L1", "pheidole", "b"), at("c4", "L2", "pheidole", "a"), at("c5", "L3", "mystrium", "x"));
        java.util.Map<String, int[]> all = MapResultsAction.localityCounts(null, Arrays.asList("c1", "c4", "c5"), results);
        assertEquals(3, all.get("c1")[0]);
        assertEquals(2, all.get("c1")[1]);
        assertEquals(1, all.get("c4")[0]);
        assertEquals(1, all.get("c5")[1]);
        // only the chosen specimens count
        java.util.Map<String, int[]> some = MapResultsAction.localityCounts(Arrays.asList("c1", "c2", "c4"), Arrays.asList("c1", "c4"), results);
        assertEquals(2, some.get("c1")[0]);
        assertEquals(1, some.get("c1")[1]);
        assertNull(some.get("c5"));
    }

    /** A date that is only a year: the whole year for "on", its first day for "on or after", its last for "on or before". */
    public void testYearOnlyDate() {
        assertEquals("(sp.d >= convert('2007-01-01', DATE) and sp.d <= convert('2007-12-31', DATE))", SearchHints.yearCondition("sp.d", "equals", "2007"));
        assertEquals("sp.d >= convert('2007-01-01', DATE)", SearchHints.yearCondition("sp.d", "greaterThanOrEqual", " 2007 "));
        assertEquals("sp.d <= convert('2007-12-31', DATE)", SearchHints.yearCondition("sp.d", "lessThanOrEqual", "2007"));
        assertEquals("not (sp.d >= convert('2007-01-01', DATE) and sp.d <= convert('2007-12-31', DATE))", SearchHints.yearCondition("sp.d", "notEquals", "2007"));
        assertNull(SearchHints.yearCondition("sp.d", "equals", "2007-05-21"));
        assertNull(SearchHints.yearCondition("sp.d", "equals", "20077"));
        assertNull(SearchHints.yearCondition("sp.d", "contains", "2007"));
        // the line of a result view says how the year was read
        SearchParameters p = new SearchParameters();
        p.setDateCollected("2007");
        p.setDateCollectedSearchType("greaterThanOrEqual");
        assertEquals("Date collected is on or after 1 January 2007", AdvancedSearchAction.getSearchLine(p));
        p.setDateCollectedSearchType("equals");
        assertEquals("Date collected is in 2007", AdvancedSearchAction.getSearchLine(p));
        p.setDateCollectedSearchType("lessThanOrEqual");
        assertEquals("Date collected is on or before 31 December 2007", AdvancedSearchAction.getSearchLine(p));
    }

    /** The hints of a search without results. */
    public void testHints() {
        SearchParameters p = new SearchParameters();
        p.setGenus("tapinoma");
        assertTrue(SearchHints.of(p).isEmpty());
        p.setDateCollected("2007");
        p.setDateCollectedSearchType("greaterThanOrEqual");
        assertEquals(Arrays.asList("A date that is only a year is read as its first day with \"on or after\": 2007 means from 1 January 2007."),
            SearchHints.of(p));
        p.setDateCollectedSearchType("equals");
        assertEquals(Arrays.asList("A date that is only a year is read as the whole year with \"on\": 2007 means 1 January to 31 December 2007."),
            SearchHints.of(p));
        p.setDateCollected("May 2007");
        assertEquals(Arrays.asList("Dates are written year-month-day, for example 2007-05-21; a year alone (2007) also works. \"May 2007\" is not read as a date."),
            SearchHints.of(p));
        p.setDateCollected(null);
        p.setCollectedBy("B.L.Fisher");
        p.setCollectedBySearchType("equals");
        assertEquals(Arrays.asList("Collectors are stored by full name, not by initials. Search the surname with \"contains\": Fisher."),
            SearchHints.of(p));
        p.setCollectedBy("Fisher, B. L.");
        assertEquals(1, SearchHints.of(p).size());
        assertTrue(SearchHints.of(p).get(0).endsWith(": Fisher."));
        p.setCollectedBy("Fisher");
        assertTrue(SearchHints.of(p).isEmpty());
        p.setCollectedBy("Fisher");
        p.setCollectedBySearchType("contains");
        assertTrue(SearchHints.of(p).isEmpty());
    }

    /** A search for an old name that finds nothing (Ochetellus itoi abbotti; a user, 2026-12-21, and D-706): in the Taxon
     *  name box or in Genus, Species and Subspecies, with links to the same search for today's name and to AntCat. */
    public void testAnOldNameIsExplainedWithLinks() {
        java.util.function.Function<String, String[]> old = name -> "ochetellus itoi abbotti".equalsIgnoreCase(name)
            ? new String[] {"Ochetellus itoi abbotti", "Ochetellus glaber", "synonym", "dolichoderinaeochetellus itoi abbotti"} : null;
        assertEquals(1, OldNameNote.oldNames("ochetellus  itoi abbotti", null, null, null, old).size());
        assertEquals(1, OldNameNote.oldNames("Mystrium rogeri\nOchetellus itoi abbotti Wheeler, 1906\nOchetellus itoi abbotti", null, null, null, old).size());
        List<String[]> boxes = OldNameNote.oldNames("", "Ochetellus", "itoi", "abbotti", old);
        assertEquals(1, boxes.size());
        assertTrue(OldNameNote.oldNames(null, "Ochetellus", "itoi", "none", old).isEmpty());
        assertTrue(OldNameNote.oldNames(null, "Ochetellus", "", "", old).isEmpty());
        assertTrue(OldNameNote.oldNames("Mystrium rogeri", null, null, null, old).isEmpty());
        String html = OldNameNote.html(boxes, "searchMethod=advancedSearch&genus=ochetellus&genusSearchType=equals&species=itoi&subspecies=abbotti&country=Japan&page=2&output=list", "https://x.org", o -> 442371);
        assertTrue(html, html.contains("<b><i>Ochetellus itoi abbotti</i> is a synonym of <i>Ochetellus glaber</i>.</b>"));
        assertTrue(html, html.contains("href=\"https://x.org/advancedSearch.do?searchMethod=advancedSearch&amp;country=Japan&amp;output=list&amp;genus=ochetellus&amp;genusSearchType=equals&amp;species=glaber&amp;speciesSearchType=equals\""));
        assertTrue(html, html.contains("href=\"https://www.antcat.org/catalog/442371\">See <i>Ochetellus itoi abbotti</i> in AntCat</a>"));
        assertFalse(OldNameNote.html(boxes, "", "https://x.org", o -> 0).contains("antcat.org"));
        assertEquals("", OldNameNote.html(OldNameNote.oldNames(null, null, null, null, old), "", "", o -> 1));
        assertTrue(SearchLinks.withName("a=1", "Camponotus maculatus foo").endsWith("&subspecies=foo&subspeciesSearchType=equals"));
    }

    /** 2026-12-21 (review of #508, C5): a date that cannot be (2020-02-31) and an elevation that is no number
     *  ("high") found nothing without a reason. The no-results page names the criterion that could not be understood. */
    public void testHintsForADateThatCannotBeAndAnElevationThatIsNoNumber() {
        SearchParameters p = new SearchParameters();
        p.setDateCollected("2020-02-31");
        p.setDateCollectedSearchType("equals");
        assertEquals(Arrays.asList("\"2020-02-31\" is not a date: February 2020 has 29 days."), SearchHints.of(p));
        p.setDateCollected("2020-13-01");
        assertEquals(Arrays.asList("\"2020-13-01\" is not a date: a year has 12 months. Dates are written year-month-day, for example 2007-05-21."), SearchHints.of(p));
        p.setDateCollected("2020-02-29");
        assertTrue(SearchHints.of(p).isEmpty());
        p.setDateCollected(null);
        p.setElevation("high");
        assertEquals(Arrays.asList("Elevation is a number of metres, for example 1200. \"high\" is not a number, so it could not be searched."), SearchHints.of(p));
        p.setElevation("1,200");
        assertTrue(SearchHints.of(p).isEmpty());
        assertNull(SearchHints.dateProblem("2007"));
        assertNull(SearchHints.dateProblem("2007-5-1"));
        assertNull(SearchHints.elevationProblem(" -5 "));
    }

    /** 2026-12-21 (visitor view, C13): after ticking 3 species and opening Map (3), the tool bar's Species list
     *  showed only those 3 and nothing led back to the 158. A view of ticked names carries the name criteria of the
     *  search it came from (allName, allSearchType); allQuery gives that search back. */
    public void testTheSearchBehindAViewOfTickedNames() {
        // the search had no name criterion: the ticked names leave
        assertEquals("searchMethod=advancedSearch&country=Comoros",
            SearchLinks.allQuery("searchMethod=advancedSearch&country=Comoros&searchType=equals&name=A+b%0AC+d&ticked=1&output=mapSpecimen"));
        // it had one: it comes back
        assertEquals("searchMethod=advancedSearch&country=Comoros&name=Mystrium&searchType=contains",
            SearchLinks.allQuery("searchMethod=advancedSearch&country=Comoros&searchType=equals&name=A+b&ticked=1&allName=Mystrium&allSearchType=contains&resultRank=species"));
        // the views of the ticked names keep where they came from; the search form does not get it
        assertTrue(SearchLinks.baseQuery("a=1&allName=Mystrium&allSearchType=contains&ticked=1").contains("allName=Mystrium"));
        assertEquals("a=1", SearchLinks.formQuery("a=1&allName=Mystrium&allSearchType=contains&ticked=1"));
    }

    /** 2026-12-21 (visitor view, C18): a hand-typed output the search does not know (output=speciesList) gave a
     *  blank white page. An unknown output is the list. */
    public void testAnUnknownOutputIsTheList() {
        assertEquals("list", org.calacademy.antweb.search.Output.known("speciesList"));
        assertEquals("list", org.calacademy.antweb.search.Output.known("<x>"));
        for (String known : new String[] {"list", "mapSpecimen", "mapLocality", "compareImages", "viewImages", "fieldGuide", "download"})
            assertEquals(known, org.calacademy.antweb.search.Output.known(known));
        assertNull(org.calacademy.antweb.search.Output.known(null));
        assertEquals("", org.calacademy.antweb.search.Output.known(""));
    }

    /** A visitor, 22 Dec 2026: after Show: One per species, Edit search opened the form with "This search also has:
     *  one = 1" and the next search was forced to one per species. How a view shows things is never a criterion:
     *  one, imagesFrom, fourth, imgView and the field guide's options do not go back to the form. */
    public void testHowAViewShowsThingsDoesNotGoBackToTheForm() {
        assertEquals(Q + "&output=viewImages",
            SearchLinks.formQuery(Q + "&output=viewImages&one=1&imagesFrom=search&fourth=ms&imgView=p&fgNames=all&fgImaged=1&fgCaste=queen"));
        assertEquals(Q, SearchLinks.formQuery("one=0&" + Q));
        // the views themselves keep imagesFrom (Compare images and View images share it)
        assertTrue(SearchLinks.baseQuery(Q + "&imagesFrom=search").contains("imagesFrom=search"));
    }

    /** "N red-flagged specimens not shown: show them." (Brian Fisher, 23 Dec 2026): the link is the same search and
     *  view with red-flagged specimens included, from its first page; every other parameter stays. */
    public void testTheLinkThatShowsRedFlaggedSpecimensIsTheSameSearchAndView() {
        assertEquals("searchMethod=advancedSearch&genus=Mystrium&output=mapSpecimen&resultRank=specimen&sortBy=code&redFlagOption=include",
            SearchLinks.withRedFlagged("searchMethod=advancedSearch&genus=Mystrium&redFlagOption=exclude&output=mapSpecimen&resultRank=specimen&page=3&sortBy=code"));
        assertEquals("genus=Mystrium&redFlagOption=include", SearchLinks.withRedFlagged("genus=Mystrium"));
        assertEquals("redFlagOption=include", SearchLinks.withRedFlagged(""));
        assertEquals("redFlagOption=include", SearchLinks.withRedFlagged(null));
        // a view of ticked names keeps its names and the search it came from
        assertEquals("name=A%20b&ticked=1&allName=Mystrium&one=0&redFlagOption=include",
            SearchLinks.withRedFlagged("name=A%20b&ticked=1&allName=Mystrium&one=0&redFlagOption=exclude"));
    }

    /** From a taxon's Images page to View images or Compare images there was no way back (the Navigator, 27 Dec 2026):
     *  the link carries the page's own address; only an images.do address of this site is taken. */
    public void testTheWayBackToTheImagesPage() {
        String page = "images.do?subfamily=dorylinae&genus=eburopone&rank=genus&project=allantwebants";
        assertEquals(page, SearchLinks.imagesPage("https://www.antweb.org/" + page));
        assertEquals(page, SearchLinks.imagesPage("/" + page));
        assertEquals(page, SearchLinks.imagesPage(page));
        assertEquals("images.do?genus=a&countryName=C%C3%B4te%20d%27Ivoire", SearchLinks.imagesPage("images.do?genus=a&countryName=C%C3%B4te%20d%27Ivoire"));
        for (String no : new String[] {null, "", "/description.do?genus=a", "images.do?", "https://evil.example/x?y=images.do?a=b",
                "javascript:alert(1)//images.do?a=b", "images.do?a=\"><script>", "images.do?a=b#c", "images.do?a=b c", "images.do?a=" + "b".repeat(700)})
            assertNull(String.valueOf(no), SearchLinks.imagesPage(no));
        assertEquals("&imagesPage=images.do%3Fgenus%3Da%26rank%3Dgenus", SearchLinks.imagesPageParam("https://www.antweb.org/images.do?genus=a&rank=genus"));
        assertEquals("", SearchLinks.imagesPageParam("https://www.antweb.org/description.do?genus=a"));
        // kept from view to view, but no criterion of the search form
        assertEquals("genus=a&imagesPage=x", SearchLinks.baseQuery("genus=a&imagesPage=x&output=viewImages"));
        assertEquals("genus=a", SearchLinks.formQuery("genus=a&imagesPage=x"));
    }
}
