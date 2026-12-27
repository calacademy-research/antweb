package test.org.calacademy.antweb.util;

import java.util.ArrayList;
import java.util.HashMap;

import junit.framework.TestCase;

import org.calacademy.antweb.util.DownloadLimits;
import org.calacademy.antweb.util.VisitorLimits;

/**
 * Login only where a tool is costly (Brian Fisher, 21 Dec 2026: "only need a log in if it is costly: though who log
 * in may be given an override on limits"). The field guides of a taxon and of a place, the Overview of all species
 * and the Maps by species of a taxon are open to visitors, who get the first VisitorLimits.MAX_TAXA taxa and a line
 * that says so; logged-in users get them all. No database, no servlet.
 */
public class VisitorLimitsTest extends TestCase {

    private static ArrayList<String> names(int n) {
        ArrayList<String> list = new ArrayList<>();
        for (int i = 0; i < n; i++) list.add("name" + i);
        return list;
    }

    public void testAVisitorIsCappedAndALoggedInUserIsNot() {
        assertEquals(200, VisitorLimits.MAX_TAXA);
        assertEquals(200, VisitorLimits.capFor(false));
        assertEquals(0, VisitorLimits.capFor(true));
        assertTrue(VisitorLimits.isCapped(201, VisitorLimits.capFor(false)));
        assertFalse(VisitorLimits.isCapped(200, VisitorLimits.capFor(false)));
        assertFalse(VisitorLimits.isCapped(100000, VisitorLimits.capFor(true)));
    }

    public void testTheFirstOfAList() {
        ArrayList<String> all = names(450);
        ArrayList<String> cut = VisitorLimits.first(all, 200);
        assertEquals(200, cut.size());
        assertEquals("name0", cut.get(0));
        assertEquals("name199", cut.get(199));
        assertEquals(450, all.size());                       // the list given is not changed
        assertSame(all, VisitorLimits.first(all, 0));        // no cap
        assertSame(all, VisitorLimits.first(all, 450));
        assertNull(VisitorLimits.first(null, 200));
    }

    public void testTheLineSaysHowManyThereAreAndHowManyAreShown() {
        assertEquals("This taxon has 1,234 species; the field guide shows the first 200.",
            VisitorLimits.note(VisitorLimits.TAXON, 1234, "Species", VisitorLimits.FIELD_GUIDE, 200));
        assertEquals("This place has 512 genera; the field guide shows the first 200.",
            VisitorLimits.note(VisitorLimits.PLACE, 512, "Genera", VisitorLimits.FIELD_GUIDE, 200));
        assertEquals("This taxon has 1,234 species; the overview shows the first 200.",
            VisitorLimits.note(VisitorLimits.TAXON, 1234, "species", VisitorLimits.OVERVIEW, 200));
        assertEquals("This taxon has 5,301 specimens; the maps page shows the first 200.",
            VisitorLimits.note(VisitorLimits.TAXON, 5301, "Specimens", VisitorLimits.MAPS, 200));
        assertNull(VisitorLimits.note(VisitorLimits.TAXON, 200, "species", VisitorLimits.OVERVIEW, 200));
        assertNull(VisitorLimits.note(VisitorLimits.TAXON, 5000, "species", VisitorLimits.OVERVIEW, 0));
        assertEquals("Log in", VisitorLimits.LOGIN_LINK);
        assertEquals("to see all of them.", VisitorLimits.LOGIN_LIFTS);
    }

    /** Each opened tool, visitor and logged in: what the action keeps and what it tells the page. */
    public void testEachOpenedToolForAVisitorAndForALoggedInUser() {
        String[][] tools = {
            {VisitorLimits.TAXON, "Species", VisitorLimits.FIELD_GUIDE},   // fieldGuide.do of a genus
            {VisitorLimits.PLACE, "Species", VisitorLimits.FIELD_GUIDE},   // fieldGuide.do of a place
            {VisitorLimits.TAXON, "Species", VisitorLimits.OVERVIEW},      // getComparison.do, "Overview of all species"
            {VisitorLimits.TAXON, "Species", VisitorLimits.MAPS},          // mapComparison.do, "Maps by species"
        };
        for (String[] tool : tools) {
            HashMap<String, Object> page = new HashMap<>();
            ArrayList<String> visitor = VisitorLimits.limit(names(450), false, tool[0], tool[1], tool[2], page::put);
            assertEquals(tool[2], 200, visitor.size());
            assertEquals(tool[2], tool[0] + " has 450 species; " + tool[2] + " the first 200.", page.get(VisitorLimits.NOTE));

            page.clear();
            ArrayList<String> loggedIn = VisitorLimits.limit(names(450), true, tool[0], tool[1], tool[2], page::put);
            assertEquals(tool[2], 450, loggedIn.size());
            assertFalse(tool[2], page.containsKey(VisitorLimits.NOTE));

            page.clear();
            ArrayList<String> few = VisitorLimits.limit(names(200), false, tool[0], tool[1], tool[2], page::put);
            assertEquals(tool[2], 200, few.size());
            assertFalse(tool[2], page.containsKey(VisitorLimits.NOTE));
        }
    }

    /** The download of a search is not among a visitor's tools (Brian Fisher, 23 Dec 2026): refused without a login. */
    public void testTheDownloadOfASearchIsNotOpenToAVisitor() {
        assertEquals(DownloadLimits.REFUSED, DownloadLimits.capFor(false, false));          // a visitor
        assertEquals(DownloadLimits.MAX_RECORDS, DownloadLimits.capFor(true, false));       // logged in
        assertEquals(0, DownloadLimits.capFor(true, true));                                 // an administrator
        assertNull(VisitorLimits.downloadNote(VisitorLimits.TAXON, 66393, DownloadLimits.capFor(false, false)));
    }
}
