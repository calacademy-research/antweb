package test.org.calacademy.antweb.search;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import junit.framework.TestCase;

import org.calacademy.antweb.search.AdvancedSearchAction;
import org.calacademy.antweb.search.CompareImages;
import org.calacademy.antweb.search.ResultCounts;
import org.calacademy.antweb.search.SearchParameters;

/**
 * Brian Fisher, 25 Dec 2026 (D-699): View images shows one caste when asked ("don't we want a way to just view one
 * caste?"), and the names and places of the "Searched:" line of a result open their pages.
 */
public class ViewImagesCasteTest extends TestCase {

    private static final String DOT = " \u00b7 ";

    public void testTheChoiceInTheAddress() {
        for (String caste : CompareImages.CASTE_CHOICES) assertEquals(caste, CompareImages.casteChoice(caste));
        assertEquals("queen", CompareImages.casteChoice(" Queen "));
        for (String none : new String[] {null, "", "all", "default", "other", "queen' or '1'='1"}) {
            assertNull(none, CompareImages.casteChoice(none));
            assertEquals(none, "", CompareImages.casteSql(none));
        }
        assertTrue(CompareImages.casteSql("queen").endsWith(" = 'queen'"));
    }

    /** The caste chosen on a species image page (images.do?caste=...) goes along to View images. */
    public void testTheChoiceOfASpeciesImagePage() {
        assertEquals("worker", CompareImages.casteChoiceOfPage("normal"));
        assertEquals("worker", CompareImages.casteChoiceOfPage("worker"));
        assertEquals("major", CompareImages.casteChoiceOfPage("majorSoldier"));
        assertEquals("queen", CompareImages.casteChoiceOfPage("queen"));
        assertEquals("queen", CompareImages.casteChoiceOfPage("ergatoidQueen"));
        assertEquals("male", CompareImages.casteChoiceOfPage("ergatoidMale"));
        assertNull(CompareImages.casteChoiceOfPage("default"));
        assertNull(CompareImages.casteChoiceOfPage(null));
    }

    private static String[] row(String species, int specimens, String caste) {
        return new String[] {"adetomyrma", species, null, String.valueOf(specimens), "amblyoponinaeadetomyrma " + species, "valid", "formicidae", caste};
    }

    /** The numbers on the buttons: specimens, or species when one each; All also holds the specimens without a caste. */
    public void testTheNumbersOnTheButtons() {
        List<String[]> rows = new ArrayList<>(Arrays.asList(row("caputleae", 12, "worker"), row("caputleae", 1, "queen"), row("caputleae", 11, "male"),
            row("caputleae", 1, "other"), row("goblin", 3, "worker")));
        assertEquals("{worker=15, major=0, queen=1, male=11, all=28}", CompareImages.casteCounts(rows, false).toString());
        assertEquals("{worker=2, major=0, queen=1, male=1, all=2}", CompareImages.casteCounts(rows, true).toString());
        assertEquals(2, CompareImages.ofCaste(rows, null).size());
        assertEquals("25", CompareImages.ofCaste(rows, null).get(0)[3]);
        assertEquals("the rows read are not changed", "12", rows.get(0)[3]);
    }

    public void testTheCountLineNamesTheCaste() {
        assertEquals("1 taxon with images" + DOT + "12 workers with images", ResultCounts.viewImages(1, 12, false, 1, 12, 25, false, "worker"));
        assertEquals("1 taxon with images" + DOT + "1 queen with images", ResultCounts.viewImages(1, 1, false, 1, 1, 25, false, "queen"));
        assertEquals("5 taxa with images \u00b7 One queen per taxon", ResultCounts.viewImages(5, 5, true, 1, 5, 90, false, "queen"));
        assertEquals("No queen with images.", ResultCounts.viewImages(0, 0, false, 1, 0, 90, false, "queen"));
        assertEquals("5 taxa with images \u00b7 One specimen per taxon", ResultCounts.viewImages(5, 5, true, 1, 5, 90, false, null));
    }

    private static SearchParameters search(String genus, String genusType, String species, String speciesType) {
        SearchParameters p = new SearchParameters();
        p.setGenus(genus);
        p.setGenusSearchType(genusType);
        p.setSpecies(species);
        p.setSpeciesSearchType(speciesType);
        return p;
    }

    private static String html(SearchParameters p) {
        String html = AdvancedSearchAction.getSearchLineHtml(p, false, null, null, "https://x");
        assertEquals("the links do not change the line", AdvancedSearchAction.getSearchLine(p),
            html.replaceAll("<[^>]*>", "").replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&#39;", "'").replace("&amp;", "&"));
        return html;
    }

    public void testTheNamesOfTheLineOpenTheirPages() {
        assertEquals("Genus is <a href=\"https://x/description.do?genus=adetomyrma&amp;rank=genus\"><i>Adetomyrma</i></a>" + DOT
            + "Species is <a href=\"https://x/description.do?genus=adetomyrma&amp;species=caputleae&amp;rank=species\"><i>caputleae</i></a>",
            html(search("Adetomyrma", "equals", "caputleae", "equals")));
    }

    public void testOneWholeNameOpensItsPage() {
        SearchParameters p = search("", "equals", "", "equals");
        p.setName("Mystrium rogeri");
        p.setSearchType("equals");
        assertEquals("Name is <a href=\"https://x/description.do?taxonName=Mystrium+rogeri\"><i>Mystrium rogeri</i></a>", html(p));
        p.setName("Myrmicinae");
        assertFalse("a subfamily is not in italics", html(p).contains("<i>"));
        p.setName("Mystrium rogeri");
        p.setSearchType("contains");
        assertFalse(html(p).contains("<a "));
    }

    /** A part of a name, a species without its genus, a list and "is not" have no one page. */
    public void testNoLinkWithoutOnePage() {
        assertTrue(html(search("Adetomyrma", "equals", "cap", "contains")).endsWith("Species contains cap"));
        assertFalse(html(search("", "equals", "caputleae", "equals")).contains("<a "));
        assertFalse(html(search("Adeto", "begins", "", "equals")).contains("<a "));
        assertFalse(html(search("Adetomyrma", "notEquals", "", "equals")).contains("<a "));
        assertFalse(html(search("Adetomyrma,Mystrium", "equals", "", "equals")).contains("<a "));
        String bad = html(search("<script>alert(1)</script>", "equals", "", "equals"));
        assertFalse(bad, bad.contains("<script") || bad.contains("<a "));
    }

    public void testThePlacesOfTheLineOpenTheirPages() {
        SearchParameters p = search("", "equals", "", "equals");
        p.setCountry("Papua New Guinea");
        p.setAdm1("Madang");
        String html = html(p);
        assertTrue(html, html.contains("/country.do?name=Papua") && html.contains(">Papua New Guinea</a>"));
        assertTrue(html, html.contains("/adm1.do?name=Madang&amp;country=Papua") && html.contains(">Madang</a>"));
        p = search("", "equals", "", "equals");
        p.setAdm1("Madang");
        assertFalse("a first division without its country can be one of several", html(p).contains("<a "));
    }

    /** "No queen with images." is said only when another caste has images; else the page says that none has. */
    public void testAnyCasteImaged() {
        CompareImages c = new CompareImages(java.util.List.of());
        assertFalse(c.anyCasteImaged());
        c.setImagedByCaste(new ArrayList<>());
        assertFalse(c.anyCasteImaged());
        c.setImagedByCaste(Arrays.asList(row("caputleae", 12, "worker"), row("goblin", 1, "male")));
        assertTrue(c.anyCasteImaged());
        // One per species: "(indet)" is no species, so All reads 0, and yet its specimens have images
        List<String[]> indet = new ArrayList<>(Arrays.asList(row("(indet)", 4, "worker"), row("(indet)", 2, "male")));
        assertEquals(Integer.valueOf(0), CompareImages.casteCounts(indet, true).get("all"));
        c.setImagedByCaste(indet);
        assertTrue(c.anyCasteImaged());
    }
}
