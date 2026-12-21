package test.org.calacademy.antweb.util;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

import junit.framework.TestCase;

import org.calacademy.antweb.util.ToolUse;

/**
 * Usage count per results tool (Brian Fisher, 2026-12-18: "I wonder if anyone uses the field guide"; the request logs
 * cannot tell people from crawlers). Each use writes one line, date, tool and signed in or not; the admin page
 * toolUse.do sums them by week.
 */
public class ToolUseTest extends TestCase {

    public void testWhichToolARequestIs() {
        assertEquals("View images", ToolUse.tool("/advancedSearch.do", "viewImages"));
        assertEquals("Compare images", ToolUse.tool("/advancedSearch.do", "compareImages"));
        assertEquals("Map (search)", ToolUse.tool("/advancedSearch.do", "mapSpecimen"));
        assertEquals("Map (search)", ToolUse.tool("/advancedSearch.do", "mapLocality"));
        assertEquals("List (search)", ToolUse.tool("/advancedSearch.do", null));
        // 2026-12-21: the field guide and the download of a search are views of advancedSearch.do
        assertEquals("Field guide", ToolUse.tool("/advancedSearch.do", "fieldGuide"));
        assertEquals("Download", ToolUse.tool("/advancedSearch.do", "download"));
        assertEquals("Old compare", ToolUse.tool("/getComparison.do", null));
        assertEquals("Field guide", ToolUse.tool("/fieldGuide.do", null));
        assertEquals("Field guide", ToolUse.tool("/fieldGuideResults.do", null));
        assertEquals("Map", ToolUse.tool("/bigMap.do", null));
        assertEquals("Map", ToolUse.tool("/mapComparison.do", null));
        assertEquals("Download", ToolUse.tool("/getSearchList.do", null));
        assertNull(ToolUse.tool("/description.do", null));
        assertNull(ToolUse.tool("/advSearch.do", null));
    }

    public void testCrawlersAreNotCounted() {
        assertTrue(ToolUse.isCrawler("Mozilla/5.0 (compatible; Googlebot/2.1)"));
        assertTrue(ToolUse.isCrawler(""));
        assertTrue(ToolUse.isCrawler(null));
        assertTrue(ToolUse.isCrawler("python-requests/2.31"));
        assertFalse(ToolUse.isCrawler("Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36 Chrome/120 Safari/537.36"));
    }

    public void testWeeklySums() {
        List<String> lines = Arrays.asList(
            "2026-12-14\tField guide\tvisitor",
            "2026-12-18\tField guide\tsigned in",
            "2026-12-18\tView images\tvisitor",
            "2026-12-21\tField guide\tvisitor",
            "garbage line");
        Map<String, Map<String, int[]>> weeks = ToolUse.byWeek(lines);
        assertEquals(2, weeks.size());
        int[] fg = weeks.get("2026-12-14").get("Field guide");   // the week starts on Monday 14 Dec
        assertEquals(1, fg[0]);   // visitors
        assertEquals(1, fg[1]);   // signed in
        assertEquals(1, weeks.get("2026-12-21").get("Field guide")[0]);
        assertEquals("2026-12-21", weeks.keySet().iterator().next());   // newest week first
    }

    /** Review of #489: one use is the first look, not each page, re-sort or map opened from a View images row. */
    public void testOnlyTheFirstLookCounts() {
        assertTrue(ToolUse.firstLook(null, null, null));
        assertTrue(ToolUse.firstLook("1", null, null));
        assertFalse(ToolUse.firstLook("2", null, null));
        assertFalse(ToolUse.firstLook(null, "1", null));
        assertFalse(ToolUse.firstLook(null, null, "viewImages"));
    }
}
