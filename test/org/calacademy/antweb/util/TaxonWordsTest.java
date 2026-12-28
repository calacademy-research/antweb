package test.org.calacademy.antweb.util;

import org.calacademy.antweb.util.TaxonWords;

import junit.framework.TestCase;

/** The words of the taxon counts (Brian Fisher, 28 Dec 2026, D-732; definition D-TAX-1). */
public class TaxonWordsTest extends TestCase {

    public TaxonWordsTest(String name) { super(name); }

    /** His examples: 26 taxa of three kinds, of two, of one. */
    public void testTheKindsAreSaidApart() {
        assertEquals("26 taxa (9 species, 1 subspecies, 16 morphospecies)", TaxonWords.taxa(9, 1, 16));
        assertEquals("26 taxa (10 species, 16 morphospecies)", TaxonWords.taxa(10, 0, 16));
        assertEquals("26 taxa (24 species, 2 subspecies)", TaxonWords.taxa(24, 2, 0));
        assertEquals("the word stays when only one kind is left", "26 taxa (26 species)", TaxonWords.taxa(26, 0, 0));
        assertEquals("8,881 taxa (4,168 species, 80 subspecies, 4,633 morphospecies)", TaxonWords.taxa(4168, 80, 4633));
    }

    /** Ten species and three of their subspecies are 13 taxa: nested taxa are both counted, and never called species. */
    public void testNestedSpeciesAndSubspecies() {
        assertEquals("13 taxa (10 species, 3 subspecies)", TaxonWords.taxa(10, 3, 0));
    }

    public void testOneAndNone() {
        assertEquals("1 taxon (1 species)", TaxonWords.taxa(1, 0, 0));
        assertEquals("1 taxon", TaxonWords.taxa(1));
        assertEquals("0 taxa", TaxonWords.taxa(0, 0, 0));
        assertEquals("", TaxonWords.kinds(0, 0, 0));
    }

    public void testAShareIsNeverRoundedToNoneOrAll() {
        assertEquals("61%", TaxonWords.percent(17, 28));
        assertEquals("90%", TaxonWords.percent(1219, 1354));
        assertEquals("less than 1%", TaxonWords.percent(1, 500));
        assertEquals("more than 99%", TaxonWords.percent(4236, 4250));
        assertEquals("100%", TaxonWords.percent(28, 28));
        assertEquals("0%", TaxonWords.percent(0, 28));
        assertEquals("0%", TaxonWords.percent(0, 0));
    }

    /** The sentence he settled, and the link to the page that explains it. */
    public void testTheSentenceBesideTheCounts() {
        assertEquals("Taxon counts include species, subspecies and eligible morphospecies. These counts describe the inventory and may differ from species richness.", TaxonWords.NOTE);
        String html = TaxonWords.noteHtml("https://x", true);
        assertTrue(html, html.startsWith(TaxonWords.NOTE) && html.contains("href=\"https://x/howAntWebCounts.do\"") && html.contains("How AntWeb counts"));
        assertFalse(TaxonWords.noteHtml("https://x", false).contains("morphospecies"));
        assertTrue(TaxonWords.museumNoteHtml("https://x").startsWith("Taxon counts include species, subspecies and morphospecies. "));
    }
}
