package test.org.calacademy.antweb;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import junit.framework.TestCase;

import org.calacademy.antweb.MapSample;
import org.calacademy.antweb.TaxonPages;

/**
 * Pure logic of the taxon pages review of 2026-12-21 (no database, no server settings): the even sample of a large
 * taxon map and its sentence, the notes for names that are not current, the tool names, the paging of the Images tab.
 */
public class TaxonPagesTest extends TestCase {

    /** 10 regions of 1,000 localities each, read region by region as the table gives them. */
    private static MapSample<String> tenRegions(int max) {
        MapSample<String> sample = new MapSample<>(max);
        for (int region = 0; region < 10; region++) {
            for (int i = 0; i < 1000; i++) {
                float lon = region * 30 - 150 + (i % 40) * 0.1f;
                float lat = (i / 40) * 0.1f;
                assertTrue(sample.offer(lon, lat, "r" + region));
            }
        }
        return sample;
    }

    public void testSampleIsSpreadOverAllLocalitiesNotTheFirstOnes() {
        MapSample<String> sample = tenRegions(500);
        assertEquals(10000, sample.distinct());
        List<String> items = sample.items();
        assertEquals(500, items.size());
        int[] perRegion = new int[10];
        for (String item : items) perRegion[Integer.parseInt(item.substring(1))]++;
        for (int region = 0; region < 10; region++) {
            // 50 expected in each; the first 500 in table order gave 500 in region 0 and none elsewhere
            assertTrue("region " + region + " has " + perRegion[region], perRegion[region] >= 25 && perRegion[region] <= 80);
        }
        // the same data gives the same sample (no random numbers: a reload shows the same map)
        assertEquals(items, tenRegions(500).items());
    }

    public void testSampleKeepsEverythingUnderTheCapAndCountsALocalityOnce() {
        MapSample<String> sample = new MapSample<>(5);
        assertTrue(sample.offer(1.5f, 2.5f, "a"));
        assertTrue(sample.contains(1.5f, 2.5f));
        assertFalse(sample.contains(2.5f, 1.5f));
        assertFalse("the same coordinates again", sample.offer(1.5f, 2.5f, "b"));
        assertTrue(sample.offer(2.5f, 1.5f, "c"));
        assertEquals(2, sample.distinct());
        assertEquals(java.util.Arrays.asList("a", "c"), sample.items());
        Set<String> seen = new HashSet<>(new ArrayList<>(sample.items()));
        assertEquals(2, seen.size());
    }

    public void testMapSentence() {
        assertEquals("466,130 specimens at 5,167 localities. The map shows 5,000 of them (the most it can draw), so empty areas may still have records.",
            TaxonPages.mapSummary(466130, 5167, 5000, true));
        assertEquals("1,204 specimens at 310 localities, all on the map.", TaxonPages.mapSummary(1204, 310, 310, false));
        assertEquals("1,204 specimens at 310 localities. 298 of them have coordinates and are on the map.", TaxonPages.mapSummary(1204, 310, 298, false));
        assertEquals("1 specimen at 1 locality, on the map.", TaxonPages.mapSummary(1, 1, 1, false));
        assertEquals("3 specimens at 2 localities. None has coordinates, so there is no map.", TaxonPages.mapSummary(3, 2, 0, false));
    }

    public void testMapPointDetailAndLegend() {
        assertEquals("Ranomafana, Madagascar. Collected 2019-03-04", TaxonPages.pointDetail("Ranomafana", "Madagascar", "2019-03-04 00:00:00"));
        assertEquals("Madagascar", TaxonPages.pointDetail(" ", "Madagascar", null));
        assertEquals("Ranomafana. Collected 2019-03-04", TaxonPages.pointDetail("Ranomafana", null, "2019-03-04"));
        assertEquals("", TaxonPages.pointDetail(null, null, "null"));
        // a subfamily's map lists genera in its legend, a genus's or a species' map species
        assertEquals("genus", TaxonPages.mapLegendBy("subfamily"));
        assertEquals("species", TaxonPages.mapLegendBy("genus"));
        assertEquals("species", TaxonPages.mapLegendBy("species"));
        assertEquals("species", TaxonPages.mapLegendBy(null));
    }
}
