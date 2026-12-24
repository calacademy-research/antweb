package test.org.calacademy.antweb.maps;

import junit.framework.TestCase;

import org.calacademy.antweb.Map;

/**
 * The legend of a taxon's map counts the localities of each name (production review of 9.5.0, 23 Dec 2026: the
 * legend of a genus page's enlarged map had lost "(N localities)"). The map itself has one dot per pair of
 * coordinates, of the first specimen read there, so the page cannot count them from its dots (a reviewer, 23 Dec:
 * "Mystrium rogeri (78 localities)" where the map of the search said 149): the server counts, for every name, the
 * distinct coordinates of all its specimens, also where another name's specimen was read first.
 */
public class MapLegendCountsTest extends TestCase {

    public void testEveryNameCountsItsOwnDistinctCoordinates() {
        Map.LegendCounts counts = new Map.LegendCounts();
        counts.add("mystrium", "rogeri", null, 47.5f, -18.9f);
        counts.add("mystrium", "rogeri", null, 47.5f, -18.9f);        // the same place again
        counts.add("mystrium", "mysticum", null, 47.5f, -18.9f);      // another species at that place: not the dot, but counted
        counts.add("mystrium", "rogeri", null, 49.0f, -13.2f);
        counts.add("mystrium", "mysticum", "minor", 49.0f, -13.2f);
        counts.add("stigmatomma", "besucheti", null, 46.9f, -25.0f);
        assertEquals("{Mystrium rogeri=2, Mystrium mysticum=1, Mystrium mysticum minor=1, Stigmatomma besucheti=1}", counts.counts("species").toString());
        assertEquals("a genus counts its places once, whatever the species", "{Mystrium=2, Stigmatomma=1}", counts.counts("genus").toString());
    }

    public void testTheNamesAreTheLegendsNames() {
        Map.LegendCounts counts = new Map.LegendCounts();
        counts.add("pheidole", "(indet)", null, 1f, 2f);
        assertEquals("the name as the map's points carry it", "{Pheidole (indet)=1}", counts.counts("species").toString());
        assertTrue(new Map.LegendCounts().counts("species").isEmpty());
    }
}
