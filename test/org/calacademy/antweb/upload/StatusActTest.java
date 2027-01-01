package test.org.calacademy.antweb.upload;

import junit.framework.TestCase;

import org.calacademy.antweb.TaxonPages;
import org.calacademy.antweb.upload.StatusAct;

/**
 * The published treatment that supports a name's current status (Brian Fisher, 30 Dec 2026): AntCat's phrase from the export, on the page of the
 * old name and under the type status of a specimen. No database, no server settings.
 */
public class StatusActTest extends TestCase {

    private static final String ACT = "Synonym of <i>Iridomyrmex anceps</i> (Roger, 1863) in "
        + "<a href=\"https://www.antcat.org/references/126294\">Heterick &amp; Shattuck, 2011</a>: 40 "
        + "<a href=\"https://www.antcat.org/documents/4000/x.pdf\">PDF</a>";
    private static final String LINK = "<a href=\"x\"><i>Iridomyrmex anceps</i></a>";

    public void testAPhraseKeepsItsLinksAndLosesUnsafeMarkup() {
        assertEquals(ACT, StatusAct.clean(" " + ACT + ". "));
        String unsafe = StatusAct.clean("Synonym of x<script>alert(1)</script> <a href=\"javascript:alert(1)\" onclick=\"a()\">in y</a>");
        assertFalse(unsafe, unsafe.contains("script") || unsafe.contains("onclick"));
        assertTrue(unsafe, unsafe.contains("Synonym of x"));
    }

    public void testAnEmptyCellSaysNothing() {
        for (String empty : new String[] {null, "", "  ", "<i></i>", ".", "&nbsp;"}) {
            assertEquals("", StatusAct.clean(empty));
            assertEquals("", StatusAct.typeLineHtml(empty));
        }
        assertEquals("", StatusAct.clean("a".repeat(8001)));   // no phrase; never cut, it is HTML
    }

    public void testOnlyFilledCellsOfNamesWithAnAntcatIdAreGathered() {
        StatusAct.Collector acts = new StatusAct.Collector();
        acts.add(456001, ACT);
        acts.add(456002, "");
        acts.add(0, ACT);
        acts.add(456001, ACT);
        assertEquals(1, acts.size());
    }

    public void testThePhraseStandsInPlaceOfTheSentence() {
        String antcat = TaxonPages.antcatUrl(456001);
        String note = TaxonPages.nameNoteHtml(TaxonPages.NAME_OLD, "subspecies", "Iridomyrmex bicknelli formosae", "synonym",
            TaxonPages.withAuthor(LINK, "(Roger, 1863)"), antcat, ACT);
        assertTrue(note, note.contains("<b><i>Iridomyrmex bicknelli formosae</i>:</b> <span id=\"name_note_act\">" + ACT + "</span>."));
        assertTrue(note, note.contains(" The current valid name is " + LINK + " (Roger, 1863)."));
        assertTrue(note, note.contains("id=\"name_note_antcat\""));
        assertFalse("the status is said twice: " + note, note.contains("is a synonym of"));
        // an unidentifiable name has no current name
        String unidentifiable = TaxonPages.nameNoteHtml(TaxonPages.NAME_NOT_VALID, "species", "Iridomyrmex luteus", "unidentifiable", null, antcat, ACT);
        assertTrue(unidentifiable, unidentifiable.contains(ACT) && !unidentifiable.contains("The current valid name is"));
    }

    public void testWithoutAPhraseThePageSaysWhatItSaidBefore() {
        String before = TaxonPages.nameNoteHtml(TaxonPages.NAME_OLD, "species", "Aus bus", "synonym", LINK, null);
        assertEquals(before, TaxonPages.nameNoteHtml(TaxonPages.NAME_OLD, "species", "Aus bus", "synonym", LINK, null, ""));
        assertEquals(before, TaxonPages.nameNoteHtml(TaxonPages.NAME_OLD, "species", "Aus bus", "synonym", LINK, null, null));
        assertNull(TaxonPages.nameNoteHtml(TaxonPages.NAME_CURRENT, "species", "Aus bus", "valid", null, null, ACT));
        assertFalse(TaxonPages.nameNoteHtml(TaxonPages.NAME_MORPHO, "species", "Aus sp1", "morphotaxon", null, null, ACT).contains(ACT));
    }

    public void testTheAuthorOfTheCurrentName() {
        assertEquals(LINK + " (Roger, 1863)", TaxonPages.withAuthor(LINK, "(Roger, 1863)"));
        assertEquals(LINK + " Heterick &amp; Shattuck, 2011", TaxonPages.withAuthor(LINK, "Heterick &amp; Shattuck, 2011"));
        assertEquals(LINK, TaxonPages.withAuthor(LINK, null));
        assertNull(TaxonPages.withAuthor(null, "Mayr, 1862"));
    }

    public void testTheLineUnderATypeStatus() {
        assertEquals("<p id=\"type_status_act\" class=\"type_badge\">" + ACT + ".</p>", StatusAct.typeLineHtml(ACT));
    }
}
