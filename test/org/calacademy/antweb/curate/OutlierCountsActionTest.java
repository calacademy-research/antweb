package test.org.calacademy.antweb.curate;

import java.sql.Timestamp;

import junit.framework.TestCase;

import org.calacademy.antweb.curate.OutlierCountsAction;
import org.calacademy.antweb.home.OutlierDb;

/**
 * The administrators' page of the distribution outlier counts (distributionOutliers.do, OutlierCountsAction; the
 * proposal's "one count before building"): what it shows before the first count, and the total with the three tables
 * (by reason, by subfamily, by upload group). No database: the counts are OutlierDbTest's.
 */
public class OutlierCountsActionTest extends TestCase {

    public void testBeforeTheFirstCountThePageSaysSo() {
        String html = OutlierCountsAction.countsHtml(null);
        assertTrue(html, html.contains("id=\"outliers-not-counted\""));
        assertTrue(html, html.contains("not been counted on this server yet"));
        assertFalse(html, html.contains("<table"));
    }

    public void testTheTotalAndTheThreeTables() {
        OutlierDb.Counts c = new OutlierDb.Counts();
        c.total = 1234;
        c.computed = Timestamp.valueOf("2026-12-16 18:30:00");
        c.byReason.put("far", 1200);
        c.byReason.put("only in bioregion", 34);
        c.bySubfamily.put("myrmicinae", 1000);
        c.bySubfamily.put("ponerinae", 234);
        c.byGroup.put("California Academy of Sciences (1)", 1230);
        c.byGroup.put("R&D <Lab> (57)", 4);
        String html = OutlierCountsAction.countsHtml(c);
        assertTrue(html, html.contains("<span id=\"outliers-total\">1,234</span>"));
        assertTrue(html, html.contains("2026-12-16 18:30"));
        assertTrue(html, html.contains("more than 1,000 km"));
        assertTrue(html, html.contains("at least 10 specimens elsewhere"));
        for (String id : new String[] {"outliers-by-reason", "outliers-by-subfamily", "outliers-by-group"}) {
            assertTrue(id, html.contains("<table class=\"aw-table\" id=\"" + id + "\">"));
        }
        // Html.esc writes an apostrophe as &#39;
        assertTrue(html, html.contains("<td>Far from the species&#39; other records</td><td class=\"aw-num\">1,200</td>"));
        assertTrue(html, html.contains("<td>The species&#39; only specimen of its bioregion</td><td class=\"aw-num\">34</td>"));
        assertTrue("a subfamily starts with a capital", html.contains("<td>Myrmicinae</td><td class=\"aw-num\">1,000</td>"));
        assertTrue("names are escaped", html.contains("<td>R&amp;D &lt;Lab&gt; (57)</td><td class=\"aw-num\">4</td>"));
        // counted, nothing found
        OutlierDb.Counts none = new OutlierDb.Counts();
        html = OutlierCountsAction.countsHtml(none);
        assertTrue(html, html.contains("<span id=\"outliers-total\">0</span>"));
        assertFalse(html, html.contains("<table"));
    }
}
