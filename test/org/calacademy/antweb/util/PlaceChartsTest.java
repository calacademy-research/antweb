package test.org.calacademy.antweb.util;

import java.util.*;

import junit.framework.TestCase;

import org.calacademy.antweb.util.PlaceCharts;

/**
 * Place-page charts, option A (Brian Fisher, 2026-12-10: "I like A ... switch them now to A bars and progress"):
 * bars for species and specimens per subfamily, the endemic / native / introduced bar and the imaging progress bar,
 * drawn on the server from the numbers of the page's statistics table. No database.
 */
public class PlaceChartsTest extends TestCase {

    private static final String JSON = "{\"label\": \"Amblyoponinae\",\"value\": 35,\"color\": \"#daca61\"},"
        + "{\"label\": \"Myrmicinae\",\"value\": 713,\"color\": \"#4daa4b\"},{\"label\": \"Ponerinae\",\"value\": 260,\"color\": \"#e98125\"}";

    public void testSlicesAreReadAndSortedLargestFirst() {
        List<PlaceCharts.Slice> s = PlaceCharts.slices(JSON);
        assertEquals(3, s.size());
        assertEquals("Myrmicinae", s.get(0).label);
        assertEquals(713, s.get(0).value);
        assertEquals("Amblyoponinae", s.get(2).label);
        assertTrue(PlaceCharts.slices(null).isEmpty());
        assertTrue(PlaceCharts.slices("").isEmpty());
        assertTrue(PlaceCharts.slices("not json").isEmpty());
    }

    public void testBarsScaleToTheLargestAndLinkEachSubfamily() {
        String html = PlaceCharts.bars("Species per subfamily", "note", PlaceCharts.slices(JSON), "https://x/taxonomicPage.do?countryName=Madagascar&rank=species&subfamily=");
        assertTrue(html.contains("Species per subfamily"));
        assertTrue(html.contains("width:100.0%"));
        assertTrue(html.contains("width:36.5%"));
        assertTrue(html.contains(">713<"));
        assertTrue(html.contains("subfamily=myrmicinae"));
        assertTrue(html.indexOf("Myrmicinae") < html.indexOf("Ponerinae"));
        assertEquals("", PlaceCharts.bars("t", "n", new ArrayList<>(), "x"));
    }

    public void testEndemicBarSplitsTheValidSpecies() {
        String html = PlaceCharts.endemism(869, 731, 40);
        assertTrue(html.contains("Endemic 731 (84%)"));
        assertTrue(html.contains("Native, also elsewhere 98"));
        assertTrue(html.contains("Introduced 40"));
        assertTrue(html.contains("width:84.1%"));
        assertEquals("", PlaceCharts.endemism(0, 0, 0));
        assertEquals("", PlaceCharts.endemism(10, 9, 5));     // numbers that do not add up draw nothing
        assertEquals("", PlaceCharts.endemism(-1, 0, 0));
    }

    public void testProgressBar() {
        String html = PlaceCharts.progress("Specimens imaged", 6166, 116882);
        assertTrue(html.contains("6,166 of 116,882 (5%)"));
        assertTrue(html.contains("width:5.3%"));
        assertTrue(PlaceCharts.progress("x", 1, 2000).contains("(less than 1%)"));
        assertEquals("", PlaceCharts.progress("x", 0, 0));
        assertEquals("", PlaceCharts.progress("x", 5, 3));
    }

    public void testLabelsAreEscaped() {
        String html = PlaceCharts.bars("t", "n", PlaceCharts.slices("{\"label\": \"<b>x</b>\",\"value\": 3}"), "u");
        assertFalse(html.contains("<b>x</b>"));
        assertTrue(html.contains("&lt;b&gt;x&lt;/b&gt;"));
    }

    /**
     * Brian Fisher 2026-12-11: a country's species by adm1, a bioregion's and a subregion's by country ("for afrotropics
     * you can quickly see what country has the most species"): most first, each label and number opens that place,
     * at most max bars and a line for the rest.
     */
    public void testRichnessBars() {
        java.util.List<PlaceCharts.Bar> bars = new java.util.ArrayList<>();
        bars.add(new PlaceCharts.Bar("Kenya", "https://x/country.do?name=Kenya", 600));
        bars.add(new PlaceCharts.Bar("Madagascar", "https://x/country.do?name=Madagascar", 1354));
        bars.add(new PlaceCharts.Bar("Comoros", "https://x/country.do?name=Comoros", 0));
        bars.add(new PlaceCharts.Bar("Gabon <b>", "https://x/country.do?name=Gabon", 450));
        String html = PlaceCharts.richness("Species per country", "note", bars, 2);
        assertTrue(html, html.contains("Species per country"));
        assertTrue(html, html.indexOf("Madagascar") < html.indexOf("Kenya"));
        assertTrue(html, html.contains("1,354"));
        assertTrue(html, html.contains("href=\"https://x/country.do?name=Madagascar\""));
        // beyond max: folded away, a click shows all (Brian Fisher 2026-12-12: "show the first 30 and then an option
        // to expand to see all")
        int fold = html.indexOf("<details class=\"pc_more\">");
        assertTrue(html, fold > html.indexOf(">Kenya<"));
        assertTrue(html, html.contains("<summary>Show all 3</summary>"));
        assertTrue("the rest inside the fold", html.indexOf(">Gabon &lt;b&gt;<") > fold);
        assertFalse(html.contains("and 1 more"));
        // the whole width of the charts, its bars in two columns (Brian Fisher 2026-12-12: no large white space
        // beside a long chart)
        assertTrue(html, html.startsWith("<div class=\"pc_section pc_wide\">"));
        assertTrue(html, html.contains("<div class=\"pc_bars pc_cols\">"));
        assertFalse("no bar for 0", html.contains(">Comoros<"));
        assertFalse(html.contains("<b>"));
        assertEquals("", PlaceCharts.richness("t", "n", new java.util.ArrayList<>(), 10));
        java.util.List<PlaceCharts.Bar> one = new java.util.ArrayList<>();
        one.add(new PlaceCharts.Bar("Only", "u", 5));
        assertEquals("one place is no comparison", "", PlaceCharts.richness("t", "n", one, 10));
    }

    /** Brian Fisher 2026-12-11: "we care how many of the species from that place are imaged" (valid and morphospecies). */
    public void testSpeciesImagedSection() {
        String html = PlaceCharts.speciesImaged(742, 1354, "country", "https://x/taxonomicPage.do?countryName=Madagascar&rank=species&statusSet=curated&images=true");
        assertTrue(html, html.contains("Imaging progress"));
        assertTrue(html, html.contains("Species imaged"));
        assertTrue(html, html.contains("742 of 1,354 (55%)"));
        assertTrue(html, html.contains("Species and morphospecies on this country&#39;s list") || html.contains("Species and morphospecies on this country's list"));
        assertTrue(html, html.contains("Label images are not counted"));
        assertTrue(html, html.contains("images=true"));
        assertFalse(html, html.contains("Specimens imaged"));
        assertEquals("", PlaceCharts.speciesImaged(0, 0, "country", "x"));
        assertEquals("", PlaceCharts.speciesImaged(-1, 10, "country", "x"));
    }

    /**
     * Species and specimens per subfamily in one chart, two columns (Brian Fisher 2026-12-12: "combine the species
     * and specimens per subfamily into one chart with two columns rather than two long charts"): one row a subfamily,
     * in the order of its species; a subfamily with specimens and no species comes last, its species cell empty.
     */
    public void testSubfamiliesInOneChart() {
        List<PlaceCharts.Slice> species = PlaceCharts.slices("{\"label\":\"Myrmicinae\",\"value\":900},{\"label\":\"Ponerinae\",\"value\":200}");
        List<PlaceCharts.Slice> specimens = PlaceCharts.slices("{\"label\":\"Ponerinae\",\"value\":5000},{\"label\":\"Myrmicinae\",\"value\":3000},{\"label\":\"Leptanillinae\",\"value\":4}");
        String html = PlaceCharts.subfamilies(species, specimens, "https://x/d.do?rank=subfamily&subfamily=");
        assertTrue(html, html.contains("Species and specimens per subfamily"));
        assertTrue(html, html.contains("<span class=\"pc_colhead\">Species</span>") && html.contains("<span class=\"pc_colhead\">Specimens</span>"));
        int my = html.indexOf(">Myrmicinae<"), po = html.indexOf(">Ponerinae<"), le = html.indexOf(">Leptanillinae<");
        assertTrue(html, my > 0 && my < po && po < le);
        assertEquals("one row a subfamily", 3, html.split("class=\"pc_row2\"", -1).length - 1);
        assertTrue(html, html.contains(">5,000<") && html.contains(">900<"));
        assertTrue(html, html.contains("href=\"https://x/d.do?rank=subfamily&amp;subfamily=myrmicinae\""));
        assertEquals("", PlaceCharts.subfamilies(new java.util.ArrayList<>(), new java.util.ArrayList<>(), "b"));
        // without specimens (a species-list-only place): the species column alone
        String only = PlaceCharts.subfamilies(species, new java.util.ArrayList<>(), "b");
        assertTrue(only, only.contains("Species per subfamily") && !only.contains("Specimens"));
    }
}
