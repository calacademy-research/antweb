package test.org.calacademy.antweb.util;

import org.calacademy.antweb.util.CitationView;

import junit.framework.TestCase;

/** The inventory and the AntCat day of the citation line (Brian Fisher, 28 Dec 2026, D-732). */
public class CitationViewTest extends TestCase {

    public CitationViewTest(String name) { super(name); }

    public void testTheInventory() {
        assertEquals("Madagascar, species list (Curated)", CitationView.words("Madagascar", "species", "Curated"));
        assertEquals("Madagascar, genus list (Valid)", CitationView.words("Madagascar", "genus", "Valid"));
        assertEquals("a page that is no list", "Diana, Madagascar", CitationView.words("Diana, Madagascar", null, null));
        assertEquals("a value that is no rank is never repeated", "Madagascar", CitationView.words("Madagascar", "<b>", "x"));
        assertNull("all of AntWeb", CitationView.words(null, null, null));
    }

    public void testTheDayIsTheDayInCalifornia() {
        assertEquals("28 December 2026", CitationView.day(new java.util.Date(1798466400000L)));   // 28 Dec 2026, 14:00 UTC
        assertEquals("27 December 2026", CitationView.day(new java.util.Date(1798441200000L)));   // 07:00 UTC is 23:00 of the day before
        assertNull(CitationView.day(null));
    }

    public void testOnlyAnImportWithoutAFaultCounts() {
        assertTrue(CitationView.IMPORT_SQL.contains("validate_message like 'success%'"));
    }
}
