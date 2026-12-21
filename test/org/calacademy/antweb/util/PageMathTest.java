package test.org.calacademy.antweb.util;

import junit.framework.TestCase;

import org.calacademy.antweb.util.PageMath;

/**
 * Paging of a long page (the Favorite images page, favs.do: 60 tiles a page, Previous and Next) and the start of a
 * chart axis (the Imaging progress trend: an axis that ran from 13,778 to 13,818 made a dip of 40 look like a
 * collapse). Review of 2026-12-20. No database.
 */
public class PageMathTest extends TestCase {

    public void testPageCount() {
        assertEquals(1, PageMath.pageCount(0, 60));
        assertEquals(1, PageMath.pageCount(60, 60));
        assertEquals(2, PageMath.pageCount(61, 60));
        assertEquals(8, PageMath.pageCount(421, 60));
        assertEquals(1, PageMath.pageCount(5, 0));
    }

    public void testPageNumberFromTheAddress() {
        assertEquals(1, PageMath.pageNumber(null, 8));
        assertEquals(1, PageMath.pageNumber("", 8));
        assertEquals(3, PageMath.pageNumber(" 3 ", 8));
        assertEquals(8, PageMath.pageNumber("99", 8));
        assertEquals(1, PageMath.pageNumber("0", 8));
        assertEquals(1, PageMath.pageNumber("-2", 8));
        assertEquals(1, PageMath.pageNumber("x<script>", 8));
        assertEquals(1, PageMath.pageNumber("99999999999999999999", 8));
    }

    public void testFirstAndLastItemOfAPage() {
        assertEquals(0, PageMath.from(1, 60));
        assertEquals(60, PageMath.to(1, 60, 421));
        assertEquals(420, PageMath.from(8, 60));
        assertEquals(421, PageMath.to(8, 60, 421));
        assertEquals(0, PageMath.to(1, 60, 0));
    }

    public void testPagerHasPreviousAndNext() {
        String first = PageMath.pager("favs_pager_top", "https://www.antweb.org/favs.do", 1, 8, 421, "images");
        assertTrue(first, first.contains("id=\"favs_pager_top\""));
        assertTrue(first, first.contains("Page 1 of 8"));
        assertTrue(first, first.contains("421 images"));
        assertFalse(first, first.contains(">Previous</a>"));
        assertTrue(first, first.contains("<a class=\"pager_next\" href=\"https://www.antweb.org/favs.do?page=2\">Next</a>"));
        String middle = PageMath.pager("p", "https://www.antweb.org/favs.do", 4, 8, 421, "images");
        assertTrue(middle, middle.contains("<a class=\"pager_previous\" href=\"https://www.antweb.org/favs.do?page=3\">Previous</a>"));
        assertTrue(middle, middle.contains("favs.do?page=5\">Next</a>"));
        String last = PageMath.pager("p", "https://www.antweb.org/favs.do", 8, 8, 421, "images");
        assertFalse(last, last.contains(">Next</a>"));
        assertTrue(last, last.contains("favs.do?page=7\">Previous</a>"));
        // one page: the number of images, no Previous or Next
        String one = PageMath.pager("p", "https://www.antweb.org/favs.do", 1, 1, 12, "images");
        assertTrue(one, one.contains("12 images") && !one.contains("<a "));
        // thousands separators
        assertTrue(PageMath.pager("p", "x", 1, 20, 1200, "images").contains("1,200 images"));
    }

    public void testAxisStartsAtARoundNumberAtMostFivePercentBelowTheMinimum() {
        assertEquals(13500, PageMath.axisFloor(13778));
        assertEquals(13000, PageMath.axisFloor(13000));
        assertEquals(95, PageMath.axisFloor(99));
        assertEquals(0, PageMath.axisFloor(0));
        assertEquals(1, PageMath.axisFloor(1));
        for (long min : new long[] {7, 42, 163, 999, 1001, 5983, 13418, 13778, 19801, 218836}) {
            long floor = PageMath.axisFloor(min);
            assertTrue(min + ": " + floor, floor <= min && floor >= min * 0.95);
        }
        // and ends at a round number at or above the maximum, at least one step above the start
        assertEquals(14000, PageMath.axisCeil(13818, 13500));
        assertEquals(14000, PageMath.axisCeil(13500, 13500));
        assertEquals(1, PageMath.axisCeil(0, 0));
        // close above the largest value, not the next power of ten
        assertEquals(10400, PageMath.axisCeil(10300, PageMath.axisFloor(10200)));
        assertEquals(10000, PageMath.axisFloor(10200));
    }
}
