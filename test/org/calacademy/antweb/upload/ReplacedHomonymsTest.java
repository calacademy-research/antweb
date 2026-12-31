package test.org.calacademy.antweb.upload;

import java.util.ArrayList;
import java.util.List;

import junit.framework.TestCase;

import org.calacademy.antweb.upload.ReplacedHomonyms;

/**
 * Names that replaced a homonym (Brian Fisher, 30 Dec 2026): which homonyms get the line, AntWeb's key of the current
 * name, and the two sentences. No database, no server settings.
 */
public class ReplacedHomonymsTest extends TestCase {

    private static final String LONGIPES = "<div>[Junior primary homonym of <i>Formica longipes</i> Latreille, 1802.]</div>"
        + "<div>Combination in <i>Anoplolepis</i>: Emery, 1925: 17.</div>"
        + "<div>Status as species: Mayr, 1862: 698; Forel, 1894: 414.</div>"
        + "<div>Replacement name: <i>Anoplolepis gracilipes</i> (Smith, 1857).</div>";
    private static final String NEVER_USED = "<div>[Junior primary homonym of <i>Daceton cordatum</i> (Fabricius, 1804).]</div>"
        + "<div>Replacement name: <i>Myrmecia cardigaster</i> Brown, 1953.</div>";

    public void testOnlyAHomonymThatWasInUseHasAHistoryOfItsOwn() {
        assertTrue(ReplacedHomonyms.hasStatusHistory(LONGIPES));
        assertFalse(ReplacedHomonyms.hasStatusHistory(NEVER_USED));
        assertTrue(ReplacedHomonyms.hasStatusHistory("<div>Subspecies of <i>amblyops</i>: Arnold, 1944: 9.</div>"));
        assertTrue(ReplacedHomonyms.hasStatusHistory("Status as <i>species</i>: Forel, 1894"));   // markup between the words
        assertTrue(ReplacedHomonyms.hasStatusHistory("<div>Status as subspecies: Emery, 1921: 60.</div>"));
        assertTrue(ReplacedHomonyms.hasStatusHistory("<div>Senior synonym of <i>x</i>: Brown, 1953: 2.</div>"));
        assertTrue(ReplacedHomonyms.hasStatusHistory("<div>Material referred to <i>x</i> by Wilson, 1958: 3.</div>"));
        assertFalse(ReplacedHomonyms.hasStatusHistory(null));
        assertFalse(ReplacedHomonyms.hasStatusHistory(""));
    }

    public void testTheCurrentNameOfTheExportIsAntWebsKey() {
        assertEquals("formicinaeanoplolepis gracilipes", ReplacedHomonyms.currentTaxonName("Formicinae Anoplolepis gracilipes"));
        assertEquals("myrmicinaetrichomyrmex oscaris", ReplacedHomonyms.currentTaxonName(" Myrmicinae  Trichomyrmex oscaris "));
        assertEquals("ponerinaemyopias malignus punctiger", ReplacedHomonyms.currentTaxonName("Ponerinae Myopias malignus punctiger"));
        assertNull(ReplacedHomonyms.currentTaxonName("Formicinae Anoplolepis"));        // a genus: no line
        assertNull(ReplacedHomonyms.currentTaxonName(""));
        assertNull(ReplacedHomonyms.currentTaxonName(null));
        assertNull(ReplacedHomonyms.currentTaxonName("Formicinae Anoplolepis <b>x</b>"));
    }

    public void testNames() {
        assertEquals("Anoplolepis longipes", ReplacedHomonyms.displayName("anoplolepis", "longipes", ""));
        assertEquals("Monomorium amblyops bulawayense", ReplacedHomonyms.displayName("Monomorium", "amblyops", "bulawayense"));
        assertNull(ReplacedHomonyms.displayName("Anoplolepis", "", null));
        assertEquals("(Jerdon, 1851)", ReplacedHomonyms.plain("<span title=\"Jerdon, T. C. 1851.\">(Jerdon, 1851)</span>"));
        assertEquals("Wheeler & Mann, 1914", ReplacedHomonyms.plain("Wheeler &amp; Mann, 1914"));
    }

    private static ReplacedHomonyms.Row row(int id, String name, String author, boolean history) {
        ReplacedHomonyms.Row r = new ReplacedHomonyms.Row();
        r.antcatId = id;
        r.name = name;
        r.authorDate = author;
        r.currentTaxonName = "formicinaeanoplolepis gracilipes";
        r.hasHistory = history;
        return r;
    }

    public void testTheLineOfTheCurrentName() {
        List<ReplacedHomonyms.Row> rows = new ArrayList<>();
        assertEquals("", ReplacedHomonyms.lineHtml(rows, false));
        rows.add(row(431004, "Anoplolepis longipes", "(Jerdon, 1851)", true));
        assertEquals("<div id=\"replaced_homonyms\"><p class=\"replaced_homonym\">For the history of this species under the replaced"
            + " name <i>Anoplolepis longipes</i> (Jerdon, 1851), see <a href=\"https://www.antcat.org/catalog/431004\""
            + " target=\"_blank\" rel=\"noopener\">AntCat</a>.</p></div>", ReplacedHomonyms.lineHtml(rows, false));
        assertTrue(ReplacedHomonyms.lineHtml(rows, true).contains("history of this subspecies under"));
        // a homonym that was never in use has nothing more in AntCat: no line
        rows.clear();
        rows.add(row(441028, "Myrmecia cordata", "Clark, 1951", false));
        assertEquals("", ReplacedHomonyms.lineHtml(rows, false));
        // two homonyms replaced by one name (Monomorium creticum): two sentences
        rows.add(row(1, "Monomorium a", "X, 1900", true));
        rows.add(row(2, "Monomorium b", "Y, 1901", true));
        assertEquals(2, ReplacedHomonyms.lineHtml(rows, false).split("class=\"replaced_homonym\"").length - 1);
    }

    public void testNothingFromAntCatReachesThePageUnescaped() {
        List<ReplacedHomonyms.Row> rows = new ArrayList<>();
        rows.add(row(5, "Anoplolepis <script>", "(\"Jerdon\" <b>, 1851)", true));
        String html = ReplacedHomonyms.lineHtml(rows, false);
        assertFalse(html.contains("<script>"));
        assertFalse(html.contains("<b>"));
    }

    public void testTheAnswerForAHomonymWithoutAPage() {
        ReplacedHomonyms.Row r = row(431004, "Anoplolepis longipes", "(Jerdon, 1851)", true);
        assertEquals("<span class=\"replaced_homonym\" style=\"display:block\"><i>Anoplolepis longipes</i> (Jerdon, 1851) is a homonym, replaced by <a href=\"x\">"
            + "<i>Anoplolepis gracilipes</i></a>. Its history is in <a href=\"https://www.antcat.org/catalog/431004\" target=\"_blank\""
            + " rel=\"noopener\">AntCat</a>.</span>",
            ReplacedHomonyms.notFoundHtml(r, "<a href=\"x\"><i>Anoplolepis gracilipes</i></a>"));
        // AntWeb has no page for the current name: the name is still said, as text (D-NAM-11).
        r.currentName = "Anoplolepis gracilipes";
        assertTrue(ReplacedHomonyms.notFoundHtml(r, null).contains("is a homonym, replaced by <i>Anoplolepis gracilipes</i>. Its history"));
        r.currentName = "";
        assertTrue(ReplacedHomonyms.notFoundHtml(r, null).contains("is a homonym. Its history"));
        assertEquals("", ReplacedHomonyms.notFoundHtml(null, null));
    }

    public void testTheLinkToTheCurrentName() {
        assertEquals("Anoplolepis gracilipes", ReplacedHomonyms.currentName("Formicinae Anoplolepis gracilipes"));
        assertEquals("Myopias malignus punctiger", ReplacedHomonyms.currentName("Ponerinae Myopias malignus punctiger"));
        assertNull(ReplacedHomonyms.currentName("Formicinae Anoplolepis"));
        assertEquals("<a href=\"https://www.antweb.org/description.do?genus=anoplolepis&amp;species=gracilipes&amp;rank=species\">"
            + "<i>Anoplolepis gracilipes</i></a>", ReplacedHomonyms.currentLink("https://www.antweb.org", "Anoplolepis gracilipes"));
        assertTrue(ReplacedHomonyms.currentLink("", "Myopias malignus punctiger").contains("subspecies=punctiger&amp;rank=subspecies"));
        assertNull(ReplacedHomonyms.currentLink("", "Anoplolepis"));
        assertNull(ReplacedHomonyms.currentLink("", "Anoplolepis <x>"));
        assertNull(ReplacedHomonyms.currentLink("", null));
    }

    public void testTheImportKeepsOnlyRowsItCanRead() {
        ReplacedHomonyms.Collector c = new ReplacedHomonyms.Collector();
        c.add(431004, "Anoplolepis", "longipes", "", "(Jerdon, 1851)", "Formicinae Anoplolepis gracilipes", LONGIPES);
        c.add(0, "Anoplolepis", "longipes", "", "", "Formicinae Anoplolepis gracilipes", LONGIPES);      // no AntCat id
        c.add(7, "Anoplolepis", "", "", "", "Formicinae Anoplolepis gracilipes", LONGIPES);              // a genus-group homonym
        c.add(8, "Anoplolepis", "longipes", "", "", "", LONGIPES);                                       // no replacement
        c.add(9, "Anoplolepis", "(anoplolepis)", "sub", "", "Formicinae Anoplolepis gracilipes", LONGIPES);   // a row without a species
        assertEquals(1, c.size());
    }
}
