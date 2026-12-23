package org.calacademy.antweb.search;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * How the map of a search with more than SMALL_MAP_SPECIMENS specimens is drawn (Brian Fisher, 22 Dec 2026: a typed
 * list of four names, 2,078 specimens at 333 localities, mapped as red dots with no legend: "why are all the dots red
 * and not colored by species with a legend"). The switch to one red dot per locality was the number of specimens
 * alone. It is what the map can show clearly:
 *   a colour per species, with the legend, when the species are 2 to MAX_COLOURED_SPECIES and the dots (one per
 *   species at each locality with coordinates) no more than MAX_COLOURED_DOTS;
 *   else one red dot per locality, no legend, and the count line says why (ResultCounts.mapWhy).
 * The dots come from the rows the search already holds (ResultItem: name, locality, coordinates), so nothing is read
 * per specimen: the map then reads one specimen per dot (Map.setPoints, "code in (...)", at most MAX_COLOURED_DOTS
 * codes by the primary key). Pure: no database, no request. Used by MapResultsAction.getMap. Maps of up to
 * SMALL_MAP_SPECIMENS specimens, taxon maps and place maps do not come here. Docs: docs/flows/search.md. Tests:
 * MapModeTest, tests/unit/test_map_mode.py.
 */
public final class MapMode {

    private MapMode() { }

    /** Up to this many specimens every specimen is read and the map is one of specimens, as it always was. */
    public static final int SMALL_MAP_SPECIMENS = 1000;

    /** The colours of the legend: the length of SPECIES_PALETTE in web/maps/sdk/drawMap.js (ten colours measured to
     *  stay apart for colour-blind readers; an eleventh species would be the grey "other species"). Kept equal by
     *  tests/unit/test_map_mode.py. */
    public static final int MAX_COLOURED_SPECIES = 10;

    /** The most dots a coloured map of many specimens draws. Below the cap of a map of specimens
     *  (Map.SPECIMEN_LIST_MAX_POINTS, 8,000), so a coloured map is never cut, and the page stays small (about 60
     *  bytes a dot: about 300 KB at the limit). */
    public static final int MAX_COLOURED_DOTS = 5000;

    public enum Mode {
        /** A colour per species and the legend; one dot per species at each locality. */
        COLOURED,
        /** One dot per locality: more species than the legend has colours. */
        TOO_MANY_SPECIES,
        /** One dot per locality: more dots than a coloured map draws. */
        TOO_MANY_DOTS,
        /** One dot per locality: one species (or none counted) has nothing to tell apart, and the popup of a
         *  locality counts its specimens. */
        ONE_SPECIES,
        /** Nothing has coordinates. */
        NO_DOTS;

        public boolean coloured() {
            return this == COLOURED;
        }
    }

    /**
     * species: the names mapped; dots: the dots a coloured map would draw (Dots.dots). The species are judged before
     * the dots: ticking fewer species is the plainer advice.
     */
    public static Mode decide(int species, int dots) {
        if (dots <= 0) return Mode.NO_DOTS;
        if (species < 2) return Mode.ONE_SPECIES;
        if (species > MAX_COLOURED_SPECIES) return Mode.TOO_MANY_SPECIES;
        if (dots > MAX_COLOURED_DOTS) return Mode.TOO_MANY_DOTS;
        return Mode.COLOURED;
    }

    /** What a coloured map of some rows would draw. */
    public static final class Dots {
        /** The dots: distinct pairs of a name and a locality with coordinates. */
        public int dots;
        /** The names that have a dot (what the legend would list). */
        public int names;
        /** The localities of the specimens, and those of them with coordinates. */
        public int localities;
        public int localitiesOnMap;
        /** One specimen code per dot, in the order of the rows; no more than MAX_COLOURED_DOTS are kept. */
        public final List<String> codes = new ArrayList<>();
    }

    private static String nameOf(ResultItem item) {
        String name = item.getFullName() != null ? item.getFullName() : item.getGenus() + " " + item.getSpecies();
        return name.toLowerCase(Locale.ROOT);
    }

    /**
     * The dots of the rows: one per name at each locality (ResultItem.getLocalityKey; a specimen without a locality
     * stands at its own coordinates). A row has coordinates when neither is 0, as Map.setPoints reads them.
     * specimenCodes: the specimens mapped; null for every row. One pass over the rows, no query.
     */
    public static Dots dots(Collection<String> specimenCodes, List<ResultItem> rows) {
        Dots result = new Dots();
        if (rows == null) return result;
        Set<String> counted = specimenCodes == null ? null : new HashSet<>(specimenCodes);
        Set<String> localities = new HashSet<>(), onMap = new HashSet<>(), pairs = new HashSet<>(), names = new HashSet<>();
        for (ResultItem item : rows) {
            if (item == null || item.getCode() == null) continue;
            if (counted != null && !counted.contains(item.getCode())) continue;
            float lat = item.getDecimalLatitude(), lon = item.getDecimalLongitude();
            boolean located = lat != 0.0 && lon != 0.0;
            String key = item.getLocalityKey();
            if (key == null) key = "@" + lat + "," + lon;
            localities.add(key);
            if (!located) continue;
            onMap.add(key);
            String name = nameOf(item);
            if (!pairs.add(name + "\t" + key)) continue;
            names.add(name);
            if (result.codes.size() < MAX_COLOURED_DOTS) result.codes.add(item.getCode());
        }
        result.dots = pairs.size();
        result.names = names.size();
        result.localities = localities.size();
        result.localitiesOnMap = onMap.size();
        return result;
    }
}
