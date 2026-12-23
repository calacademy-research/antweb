package test.org.calacademy.antweb.search;

import junit.framework.TestCase;

import org.calacademy.antweb.search.MapMode;
import org.calacademy.antweb.search.ResultItem;

import java.util.ArrayList;
import java.util.List;

/**
 * How the map of a search with more than 1,000 specimens is drawn (Brian Fisher, 22 Dec 2026: four species, 2,078
 * specimens, "why are all the dots red and not colored by species with a legend"). The switch was the number of
 * specimens; it is what the map can show clearly: a colour per species when the species are no more than the
 * legend's colours and the dots no more than the map draws well, else one red dot per locality. Pure: no database.
 */
public class MapModeTest extends TestCase {

    /** The decision: species and dots in, the mode (and so the reason) out. */
    public void testDecide() {
        assertEquals(10, MapMode.MAX_COLOURED_SPECIES);   // the colours of drawMap.js's SPECIES_PALETTE
        assertEquals(5000, MapMode.MAX_COLOURED_DOTS);
        assertTrue(MapMode.MAX_COLOURED_DOTS <= org.calacademy.antweb.Map.SPECIMEN_LIST_MAX_POINTS);
        assertEquals(MapMode.Mode.COLOURED, MapMode.decide(4, 520));          // his four Mystrium
        assertEquals(MapMode.Mode.COLOURED, MapMode.decide(2, 2));
        assertEquals(MapMode.Mode.COLOURED, MapMode.decide(10, 5000));        // both limits are included
        assertEquals(MapMode.Mode.TOO_MANY_SPECIES, MapMode.decide(11, 40));
        assertEquals(MapMode.Mode.TOO_MANY_SPECIES, MapMode.decide(27, 900)); // Mystrium of Madagascar
        assertEquals(MapMode.Mode.TOO_MANY_DOTS, MapMode.decide(10, 5001));
        assertEquals(MapMode.Mode.TOO_MANY_SPECIES, MapMode.decide(300, 9000));   // the species are said first
        // one species (or none counted) has nothing to tell apart: one dot per locality, whose popup counts its specimens
        assertEquals(MapMode.Mode.ONE_SPECIES, MapMode.decide(1, 90));
        assertEquals(MapMode.Mode.ONE_SPECIES, MapMode.decide(0, 90));
        // no dot to draw: nothing to colour
        assertEquals(MapMode.Mode.NO_DOTS, MapMode.decide(4, 0));
        assertTrue(MapMode.Mode.COLOURED.coloured());
        for (MapMode.Mode mode : MapMode.Mode.values())
            if (mode != MapMode.Mode.COLOURED) assertFalse(mode.name(), mode.coloured());
    }

    private static ResultItem row(String code, String fullName, String localityCode, float lat, float lon) {
        ResultItem item = new ResultItem();
        item.setCode(code);
        item.setGenus(fullName.split(" ")[0].toLowerCase());
        item.setFullName(fullName);
        item.setLocalityCode(localityCode);
        item.setDecimalLatitude(lat);
        item.setDecimalLongitude(lon);
        return item;
    }

    /** The dots of a coloured map, from the rows the search already holds: one specimen per species at each locality. */
    public void testDotsFromRows() {
        List<ResultItem> rows = new ArrayList<>();
        rows.add(row("a1", "mystrium rogeri", "L1", -18.1f, 47.2f));
        rows.add(row("a2", "mystrium rogeri", "L1", -18.1f, 47.2f));     // the same species at the same locality: no new dot
        rows.add(row("a3", "mystrium mysticum", "L1", -18.1f, 47.2f));   // another species there: a dot
        rows.add(row("a4", "mystrium rogeri", "L2", -19.0f, 46.0f));
        rows.add(row("a5", "mystrium camillae", "L3", 0f, 0f));          // no coordinates: counted, not drawn
        rows.add(row("a6", "mystrium rogeri", "L4", 0f, 46.0f));         // half a coordinate is none (as Map.setPoints)
        rows.add(null);
        MapMode.Dots dots = MapMode.dots(null, rows);
        assertEquals(3, dots.dots);
        assertEquals(java.util.List.of("a1", "a3", "a4"), dots.codes);
        assertEquals(2, dots.names);                 // the names with a dot: what the legend lists
        assertEquals(4, dots.localities);
        assertEquals(2, dots.localitiesOnMap);
        // only the specimens mapped (the specimens of ticked names)
        dots = MapMode.dots(java.util.List.of("a2", "a4", "a5"), rows);
        assertEquals(java.util.List.of("a2", "a4"), dots.codes);
        assertEquals(1, dots.names);
        assertEquals(3, dots.localities);
        assertEquals(2, dots.localitiesOnMap);
        // nothing
        dots = MapMode.dots(null, new ArrayList<>());
        assertEquals(0, dots.dots);
        assertTrue(dots.codes.isEmpty());
        assertEquals(0, MapMode.dots(null, null).localities);
    }

    /** A big search does not build a list it will not use: the codes stop at the limit, the count goes on. */
    public void testDotsStopCollectingOverTheLimit() {
        List<ResultItem> rows = new ArrayList<>();
        for (int i = 0; i < MapMode.MAX_COLOURED_DOTS + 25; i++)
            rows.add(row("c" + i, i % 2 == 0 ? "pheidole a" : "pheidole b", "L" + i, 1f + i * 0.001f, 2f));
        MapMode.Dots dots = MapMode.dots(null, rows);
        assertEquals(MapMode.MAX_COLOURED_DOTS + 25, dots.dots);
        assertEquals(MapMode.MAX_COLOURED_DOTS, dots.codes.size());
        assertEquals(MapMode.Mode.TOO_MANY_DOTS, MapMode.decide(dots.names, dots.dots));
    }
}
