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

    /** Count again, and the way back to the working list: the Curate page links to that list only (2026-12-23). */
    public void testCountAgainAndTheLinkBackToTheList() {
        String html = OutlierCountsAction.toolsHtml("https://x.test");
        assertTrue(html, html.contains("<a class=\"aw-btn\" id=\"outliers-count-again\" href=\"https://x.test/utilData.do?action=distributionOutliers\">Count again</a>"));
        assertTrue(html, html.contains("<a id=\"outliers-back-to-list\" href=\"https://x.test/possibleOutliers.do\">Possible distribution outliers</a>"));
        assertFalse("no em-dash", html.contains("\u2014"));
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
        c.species = 310;
        c.places = 420;
        c.byDistance.put("1,000 to 2,000 km", 700);
        c.byDistance.put("more than 5,000 km", 500);
        c.bySpecies.put("myrmicinaepheidole megacephala", 90);
        c.bySpecies.put("formicinaecamponotus <x>", 3);
        String html = OutlierCountsAction.countsHtml(c);
        assertTrue(html, html.contains("<span id=\"outliers-total\">1,234</span>"));
        assertTrue(html, html.contains("<span id=\"outliers-species\">310</span> species"));
        assertTrue(html, html.contains("<span id=\"outliers-places\">420</span> places"));
        assertTrue(html, html.contains("<table class=\"aw-table\" id=\"outliers-by-distance\">"));
        assertTrue(html, html.contains("<td>1,000 to 2,000 km</td><td class=\"aw-num\">700</td>"));
        assertTrue(html, html.contains("<table class=\"aw-table\" id=\"outliers-by-species\">"));
        assertTrue("a species as its name reads", html.contains("<td>Pheidole megacephala</td><td class=\"aw-num\">90</td>"));
        assertTrue(html, html.contains("<td>Camponotus &lt;x&gt;</td><td class=\"aw-num\">3</td>"));
        assertTrue(html, html.contains("2026-12-16 18:30"));
        assertTrue(html, html.contains("more than 1,000 km"));
        assertTrue(html, html.contains("more than half the width of its own range"));
        assertTrue(html, html.contains("The country plays no part"));
        assertTrue(html, html.contains("and never less than 500 km"));
        assertTrue(html, html.contains("A far group is proposed only when it holds at most a fifth of the species' places, so for a "
            + "species with few places two far records next to each other can still be read as a second population."));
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
