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

    /**
     * The grey line "other species (N)" (the names beyond the legend's colours): Brian Fisher, 23 Dec 2026, the audit
     * rows, item 6: "Map legend, "other species": count a shared locality once." The page added up the localities
     * of each of those names, so a place two of them share was counted twice. Twelve names: nine with three dots
     * each have a colour; b1, b2 and b3 are the others, at three places, two of them shared.
     */
    public void testOtherSpeciesCountALocalityTheyShareOnce() {
        Map.LegendCounts counts = new Map.LegendCounts();
        java.util.List<String> dots = new java.util.ArrayList<>();   // the name of each dot: the first specimen read at a place
        for (int a = 1; a <= 9; a++) for (int place = 1; place <= 3; place++) {
            counts.add("mystrium", "a" + a, null, a, place);
            dots.add("Mystrium a" + a);
        }
        counts.add("mystrium", "b1", null, 50f, 1f);   // place 1: b1 is the dot
        dots.add("Mystrium b1");
        counts.add("mystrium", "b2", null, 50f, 1f);   // b2 was there too
        counts.add("mystrium", "b2", null, 50f, 2f);   // place 2: b2 is the dot
        dots.add("Mystrium b2");
        counts.add("mystrium", "b3", null, 50f, 2f);   // b3 was there too
        counts.add("mystrium", "b3", null, 50f, 3f);   // place 3: b3 is the dot
        dots.add("Mystrium b3");
        assertEquals("each name counts its own places", Integer.valueOf(2), counts.counts("species").get("Mystrium b2"));
        assertEquals("three places, not 1 + 2 + 2", 3, counts.otherLocalities(dots, "species", 10));
        // by genus: one genus, no grey line
        assertEquals(-1, counts.otherLocalities(dots, "genus", 10));
        // ten names or fewer: every name has its colour, no grey line
        assertEquals(-1, counts.otherLocalities(dots.subList(0, 28), "species", 10));
        assertEquals(-1, new Map.LegendCounts().otherLocalities(new java.util.ArrayList<>(), "species", 10));
    }

    /** The colours go to the names with most dots, then by name, as the page's script orders them (drawMap.js,
     *  speciesColours): the others are the rest, whatever the order the specimens were read in. */
    public void testTheOthersAreTheNamesWithoutAColourOfTheirOwn() {
        Map.LegendCounts counts = new Map.LegendCounts();
        java.util.List<String> dots = new java.util.ArrayList<>();
        // eleven genera with one dot each: the first nine by name have a colour; "Xenus" and "Yenus" are the others
        String[] genera = {"yenus", "xenus", "aenus", "benus", "cenus", "denus", "eenus", "fenus", "genus", "henus", "ienus"};
        for (int g = 0; g < genera.length; g++) {
            counts.add(genera[g], "sp", null, 10f + g, 1f);
            dots.add(Character.toUpperCase(genera[g].charAt(0)) + genera[g].substring(1) + " sp");
        }
        counts.add("yenus", "other", null, 10f + 1, 1f);   // Yenus also at the place of Xenus
        assertEquals("Xenus at one place, Yenus at two, one of them shared", 2, counts.otherLocalities(dots, "genus", 10));
    }

    public void testTheNamesAreTheLegendsNames() {
        Map.LegendCounts counts = new Map.LegendCounts();
        counts.add("pheidole", "(indet)", null, 1f, 2f);
        assertEquals("the name as the map's points carry it", "{Pheidole (indet)=1}", counts.counts("species").toString());
        assertTrue(new Map.LegendCounts().counts("species").isEmpty());
    }
}
