package test.org.calacademy.antweb.search;

import junit.framework.TestCase;

import org.calacademy.antweb.search.AdvancedSearchAction;
import org.calacademy.antweb.search.ResultItem;
import org.calacademy.antweb.search.SearchAction;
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
        assertEquals("Genus is Tapinoma \u00b7 Collected by contains Fisher \u00b7 Only specimens with images \u00b7 Country is Madagascar"
            + " \u00b7 Date collected is at least 2020-01-01", AdvancedSearchAction.getSearchLine(p));
        // a pasted list reads as in the title
        SearchParameters names = new SearchParameters();
        names.setName("Mystrium rogeri\nMystrium mysticum");
        names.setSearchType("equals");
        assertEquals("Name is one of 2 names (Mystrium rogeri, Mystrium mysticum)", AdvancedSearchAction.getSearchLine(names));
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
        assertEquals("Species\tSpecimens\tImaged\tTypes\tComoros\tMayotte\n"
            + "Pheidole megacephala\t1\t0\t0\t1\t0\n"
            + "Tetramorium simillimum\t3\t1\t1\t1\t2\n", TaxonTable.tsv(specimens, taxa, "species"));
        List<ResultItem> genera = Arrays.asList(item("tetramorium", null, null, 0, null));
        assertEquals("Genus\tSpecimens\tImaged\tTypes\tComoros\tMayotte\nTetramorium\t3\t1\t1\t1\t2\n", TaxonTable.tsv(specimens, genera, "genus"));
        // a tab or a line break in a name never breaks a row
        List<ResultItem> odd = Arrays.asList(item("a\tb", "c\nd", null, 0, null));
        assertEquals("Species\tSpecimens\tImaged\tTypes\nA b c d\t0\t0\t0\n", TaxonTable.tsv(Arrays.asList(), odd, "species"));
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
}
