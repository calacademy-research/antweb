package test.org.calacademy.antweb.search;

import junit.framework.TestCase;

import org.calacademy.antweb.search.AdvancedSearchAction;
import org.calacademy.antweb.search.OtherFamilies;
import org.calacademy.antweb.search.SearchParameters;

/**
 * Brian Fisher, 23 Dec 2026: "The new search page (filters.do) sends family=formicidae in a hidden field, so it finds
 * ants only and never says so. On 21 October I decided that non-ant specimens stay findable by search." The page
 * now has a Family box, filled in "Formicidae (ants)", that can be changed or cleared; a search for ants that finds
 * nothing says when other families match, with a link ("No ants found. 12 specimens in other families match: show
 * them."); the Searched line names the family when it is not Formicidae, and says "Any family" when the box was
 * cleared. No database here (with one: SuggestCountsDbTest).
 */
public class OtherFamiliesTest extends TestCase {

    public void testTheFamilyBoxAsTheSearchReadsIt() {
        assertEquals("formicidae", OtherFamilies.family("Formicidae (ants)"));
        assertEquals("formicidae", OtherFamilies.family(" formicidae "));
        assertEquals("formicidae", OtherFamilies.family("Ants"));
        assertEquals("Apidae", OtherFamilies.family(" Apidae "));
        assertEquals("", OtherFamilies.family(""));
        assertEquals("", OtherFamilies.family(null));
    }

    public void testWhichSearchesAreForAntsOnly() {
        assertTrue(OtherFamilies.antsOnly("formicidae", "equals"));
        assertTrue(OtherFamilies.antsOnly("Formicidae", null));
        assertFalse(OtherFamilies.antsOnly("Apidae", "equals"));
        assertFalse(OtherFamilies.antsOnly("", "equals"));
        assertFalse(OtherFamilies.antsOnly(null, null));
        assertFalse(OtherFamilies.antsOnly("formicidae", "notEquals"));
        // An address without familySearchType (the search page leaves the default out of its addresses) reaches the
        // search as "contains", the form bean's default (production, 23 Dec 2026: genus Apis with family=formicidae
        // and no match type had no sentence). The whole family name with any positive match finds the ants only.
        assertTrue(OtherFamilies.antsOnly("formicidae", "contains"));
        assertTrue(OtherFamilies.antsOnly("formicidae", "begins"));
        assertTrue(OtherFamilies.antsOnly("formicidae", "ends"));
        assertTrue(OtherFamilies.antsOnly("formicidae", ""));
        assertFalse(OtherFamilies.antsOnly("formicidae", "notEqual"));
        assertFalse(OtherFamilies.antsOnly("formic", "contains"));
    }

    public void testTheSentence() {
        assertEquals("No ants found. 12 specimens in other families match:", OtherFamilies.words(12));
        assertEquals("show them", OtherFamilies.linkWords(12));
        assertEquals("No ants found. 1,204 specimens in other families match:", OtherFamilies.words(1204));
        assertEquals("No ants found. 1 specimen in another family matches:", OtherFamilies.words(1));
        assertEquals("show it", OtherFamilies.linkWords(1));
        assertNull(OtherFamilies.words(0));
    }

    /** The link runs the same search in every family: the address without its family (sent empty, so the result
     *  says "Any family"), from its first page. */
    public void testTheLinkIsTheSameSearchWithoutItsFamily() {
        assertEquals("searchMethod=advancedSearch&advanced=true&genus=Apis&genusSearchType=equals&resultRank=specimen&family=",
            OtherFamilies.query("searchMethod=advancedSearch&advanced=true&family=formicidae&familySearchType=equals&genus=Apis&genusSearchType=equals&resultRank=specimen&page=3"));
        assertEquals("genus=Apis&output=viewImages&family=", OtherFamilies.query("family=Formicidae&genus=Apis&output=viewImages"));
        assertEquals("family=", OtherFamilies.query(null));
    }

    private static SearchParameters search(String family, boolean cleared) {
        SearchParameters p = new SearchParameters();
        p.setFamily(family);
        p.setFamilySearchType("equals");
        p.setFamilyCleared(cleared);
        p.setGenus("Apis");
        p.setGenusSearchType("equals");
        return p;
    }

    public void testTheSearchedLineNamesTheFamilyWhenItIsNotFormicidae() {
        assertEquals("Genus is Apis", AdvancedSearchAction.getSearchLine(search("formicidae", false)));
        assertEquals("Genus is Apis \u00b7 Family is Apidae", AdvancedSearchAction.getSearchLine(search("Apidae", false)));
        assertEquals("Genus is Apis \u00b7 Any family", AdvancedSearchAction.getSearchLine(search("", true)));
        // a search that never had a family (a link of another page) reads as before
        assertEquals("Genus is Apis", AdvancedSearchAction.getSearchLine(search("", false)));
    }
}
