package test.org.calacademy.antweb;

import java.util.*;

import junit.framework.TestCase;

import org.calacademy.antweb.ListSort;

/**
 * The sortable headings of a place's list (taxonomicPage.do, browse.do; reviews of 21 Dec 2026): a second click on a
 * heading reverses the order, and the heading of the current sort shows an arrow with its direction. No database.
 */
public class ListSortTest extends TestCase {

    public void testAFirstClickSortsASecondClickReverses() {
        // not the current sort: the plain link
        assertEquals("&orderBy=specimens", ListSort.params("specimens", "taxonName", null));
        assertEquals("&orderBy=specimens", ListSort.params("specimens", "images", "rev"));
        // the current sort: the link reverses it; reversed already: back to the first order
        assertEquals("&orderBy=specimens&orderDir=rev", ListSort.params("specimens", "specimens", null));
        assertEquals("&orderBy=specimens", ListSort.params("specimens", "specimens", "rev"));
        // a list opened without orderBy is in name order
        assertEquals("&orderBy=taxonName&orderDir=rev", ListSort.params("taxonName", null, null));
        assertEquals("&orderBy=taxonName", ListSort.params("taxonName", "", "rev"));
        // anything but "rev" is the first order
        assertEquals("&orderBy=images&orderDir=rev", ListSort.params("images", "images", "<script>"));
    }

    public void testTheCurrentHeadingShowsAnArrowWithItsDirection() {
        assertEquals("", ListSort.arrow("specimens", "taxonName", null));
        // names and text: A to Z first, an up arrow; counts: most first, a down arrow
        String up = ListSort.arrow("taxonName", null, null);
        assertTrue(up, up.contains("&#9650;") && up.contains("class=\"sort-arrow\"") && up.contains("data-dir=\"asc\""));
        String down = ListSort.arrow("specimens", "specimens", null);
        assertTrue(down, down.contains("&#9660;") && down.contains("data-dir=\"desc\""));
        assertTrue(ListSort.arrow("specimens", "specimens", "rev").contains("&#9650;"));
        assertTrue(ListSort.arrow("taxonName", "taxonName", "rev").contains("&#9660;"));
        assertTrue(ListSort.arrow("authorDate", "authorDate", null).contains("&#9650;"));
        assertTrue(ListSort.arrow("images", "images", null).contains("&#9660;"));
        assertEquals("", ListSort.arrow("images", null, null));
    }

    public void testReversingTurnsTheRowsAround() {
        List<String> rows = new ArrayList<>(Arrays.asList("a", "b", "c"));
        ListSort.apply(rows, null);
        assertEquals(Arrays.asList("a", "b", "c"), rows);
        ListSort.apply(rows, "rev");
        assertEquals(Arrays.asList("c", "b", "a"), rows);
        ListSort.apply(null, "rev");
        assertTrue(ListSort.isReversed("rev"));
        assertFalse(ListSort.isReversed("REV "));
        assertFalse(ListSort.isReversed(null));
    }
}
