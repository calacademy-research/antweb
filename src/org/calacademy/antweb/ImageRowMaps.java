package org.calacademy.antweb;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Predicate;

import com.google.gson.Gson;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;

import org.calacademy.antweb.home.SpecimenDb;
import org.calacademy.antweb.search.AdvancedSearch;
import org.calacademy.antweb.util.DBUtil;

/**
 * The Images tab of a place (taxonomicPage.do?images=true), Shot "All": the fourth image of each row is the label, or
 * a small map of the row's species or genus within the place (Brian Fisher, 2026-12-22, from the page of Mayotte), or
 * a small map of where the specimen of the row's photographs was collected (fourth=specimen; one more query a page,
 * the rows' specimens by code). The choice is in the address (fourth=map; Label when the address names none). Offered on the species and genus
 * views of a country, adm1, bioregion, region or subregion; not on the subfamily view (a subfamily's map of a place
 * is nearly the place's map), and not for a project or a museum, whose specimens are not those of a place.
 *
 * The maps of ONE page come from ONE query: the places of the place's georeferenced specimens, by taxon name (species
 * view) or genus (genus view), each place once, rounded to 0.01 degree; a place with more than MAX_POINTS such places
 * is read again at 0.1 degree, and beyond that the names not read say so. The page draws the maps in the browser
 * (web/common/smallMap.js, the small maps of View images), each when its row scrolls into view.
 * The Images tab of a taxon (images.do) has the same choice since 2026-12-27 (Brian Fisher, 2026-12-26): the species of
 * a genus "Map of species", the genera of a subfamily "Map of genus", and both, with the specimens of a species, the
 * map of the specimen. The maps are of the page's place, or of all of AntWeb when the page has none (taxonCondition).
 * Tests: ImageRowMapsTest, tests/unit/test_place_images_fourth_map.py, tests/unit/test_taxon_images_fourth_map.py,
 * tests/e2e/test_compare_images.py.
 */
public final class ImageRowMaps {

    private static final Log s_log = LogFactory.getLog(ImageRowMaps.class);

    private ImageRowMaps() { }

    /** The parameter of the choice. */
    public static final String FOURTH = "fourth";
    public static final String LABEL = "label";
    public static final String MAP = "map";
    /** The map of the specimen whose photographs the row shows (fourth=specimen; Brian Fisher, 2026-12-22, as View
     *  images' "Map of specimen"): one place, which may lie outside the place of the page. */
    public static final String SPECIMEN = "specimen";
    public static final String SPECIMEN_LABEL = "Map of specimen";

    /** Places kept for one page. */
    public static final int MAX_POINTS = 20000;

    /** The fourth image the address asks for: map (of the species or genus), specimen (its map), else label. */
    public static String fourth(String param) {
        String p = param == null ? "" : param.trim().toLowerCase(Locale.ROOT);
        return MAP.equals(p) ? MAP : SPECIMEN.equals(p) ? SPECIMEN : LABEL;
    }

    /** The fourth image the page shows: the one the address asks for in Shot "All", the label in every other Shot. */
    public static String shown(String shot, String fourthParam) {
        return "a".equals(shot) ? fourth(fourthParam) : LABEL;
    }

    /** The words of the Map choice, as View images names its maps: "Map of species", "Map of genus"; null for a rank
     *  that has no map choice (subfamily). */
    public static String mapLabel(String rank) {
        if (Rank.SPECIES.equals(rank)) return "Map of species";
        if (Rank.GENUS.equals(rank)) return "Map of genus";
        return null;
    }

    /** The switch is shown (2026-12-22: whatever the Shot; behind Shot "All" nobody found it): a species or genus
     *  view, a place with specimens of its own. */
    public static boolean switchOffered(String rank, String placeCondition) {
        return mapLabel(rank) != null && placeCondition != null;
    }

    /** What the rows of a taxon's Images tab are: the species of a genus, the genera of a subfamily, the specimens of a
     *  species or subspecies; null for another rank (the family's subfamilies: no switch, as on a place). */
    public static String rowsOf(String taxonRank) {
        if (Rank.GENUS.equals(taxonRank)) return Rank.SPECIES;
        if (Rank.SUBFAMILY.equals(taxonRank)) return Rank.GENUS;
        if (Rank.SPECIES.equals(taxonRank) || Rank.SUBSPECIES.equals(taxonRank)) return Rank.SPECIMEN;
        return null;
    }

    /** The fourth image a taxon's Images tab shows: as shown(), but a species' specimens have no map of the species
     *  (it would be the same map in every row): the label; the label too for a rank without the switch. */
    public static String shownOnTaxon(String taxonRank, String shot, String fourthParam) {
        String rows = rowsOf(taxonRank);
        String shown = rows == null ? LABEL : shown(shot, fourthParam);
        return MAP.equals(shown) && mapLabel(rows) == null ? LABEL : shown;
    }

    /** The specimens (alias sp) of a genus or a subfamily, in the place of the page when it has one (placeCondition),
     *  else in all of AntWeb; null for another rank, or without the name. */
    public static String taxonCondition(String taxonRank, String subfamily, String genus, String placeCondition) {
        String condition = null;
        if (Rank.GENUS.equals(taxonRank) && notBlank(genus)) {
            condition = "sp.genus = " + DBUtil.sqlLiteral(genus.trim().toLowerCase(Locale.ROOT))
                + (notBlank(subfamily) ? " and sp.subfamily = " + DBUtil.sqlLiteral(subfamily.trim().toLowerCase(Locale.ROOT)) : "");
        } else if (Rank.SUBFAMILY.equals(taxonRank) && notBlank(subfamily)) {
            condition = "sp.subfamily = " + DBUtil.sqlLiteral(subfamily.trim().toLowerCase(Locale.ROOT));
        }
        return condition == null || placeCondition == null ? condition : condition + " and " + placeCondition;
    }

    private static boolean notBlank(String s) {
        return s != null && !s.trim().isEmpty();
    }

    /** The maps are read and drawn: Shot "All" (the view with a fourth image) of a view that has the switch. */
    public static boolean offered(String shot, String rank, String placeCondition) {
        return "a".equals(shot) && switchOffered(rank, placeCondition);
    }

    /** The map of the species or genus is what the page shows: the address asks for it and the Shot is "All". */
    public static boolean mapShown(String shot, String fourthParam) {
        return MAP.equals(shown(shot, fourthParam));
    }

    /** The address of the Map choice: the page's own address in Shot "All" with the map, whatever its Shot was. */
    public static String mapTarget(String target) {
        return mapTarget(target, MAP);
    }

    /** The address of a map choice (map or specimen; anything else is map): Shot "All" with that fourth image. */
    public static String mapTarget(String target, String choice) {
        String t = target == null ? "" : target;
        t = t.replaceAll("([?&])(imgView|fourth)=[^&]*", "$1").replaceAll("&&+", "&").replace("?&", "?").replaceAll("[?&]$", "");
        return t + (t.contains("?") ? "&" : "?") + "imgView=a&fourth=" + (SPECIMEN.equals(choice) ? SPECIMEN : MAP);
    }

    /** The address of the Label choice from another Shot than "All" (27 Dec 2026: there "Label" was marked as chosen
     *  though the page showed no fourth image, and the link did nothing): Shot "All" with the labels. */
    public static String labelTarget(String target) {
        return mapTarget(target, MAP).replaceAll("&fourth=" + MAP + "$", "");
    }

    /** What the Species and Genera links of the Images menu keep of the address: the Shot it names
     *  and the map as fourth image; only known values, so nothing of the address is copied into the page. */
    public static String keep(String imgViewParam, String fourthParam) {
        String fourth = fourth(fourthParam);
        return (org.calacademy.antweb.util.PageScope.namesShot(imgViewParam) ? "&imgView=" + org.calacademy.antweb.util.PageScope.shot(imgViewParam) : "") + (LABEL.equals(fourth) ? "" : "&fourth=" + fourth);
    }

    /**
     * The specimens (alias sp) collected in a place, from its search criteria (Overviewable.getSearchCriteria(), not
     * URL-encoded: "subregion=Eastern Africa&country=Mayotte", "country=Madagascar&adm1=Toliara", "bioregion=Malagasy",
     * "region=Africa"), as Advanced Search reads the same fields: an island country by specimen.island_country; a
     * region or subregion (without a country) by its countries. null for a place without such a field (a project, a museum).
     */
    public static String placeCondition(String searchCriteria, Predicate<String> isIsland) {
        if (searchCriteria == null) return null;
        Map<String, String> f = new LinkedHashMap<>();
        for (String part : searchCriteria.split("&")) {
            int eq = part.indexOf('=');
            if (eq <= 0) continue;
            String value = part.substring(eq + 1).trim();
            if (!value.isEmpty() && !"null".equals(value)) f.put(part.substring(0, eq), value);
        }
        List<String> terms = new ArrayList<>();
        String country = f.get("country");
        if (country != null) {
            boolean island = isIsland != null && isIsland.test(country);
            terms.add((island ? "sp.island_country = " : "sp.country = ") + DBUtil.sqlLiteral(country));
        }
        if (f.get("adm1") != null && country != null) terms.add("sp.adm1 = " + DBUtil.sqlLiteral(f.get("adm1")));
        if (f.get("bioregion") != null) terms.add("sp.bioregion = " + DBUtil.sqlLiteral(f.get("bioregion")));
        if (country == null && terms.isEmpty()) {
            String region = AdvancedSearch.regionCondition(f.get("region"), f.get("subregion"));
            if (region != null) terms.add(region);
        }
        return terms.isEmpty() ? null : String.join(" and ", terms);
    }

    /** The place's condition, islands as the site knows them (GeolocaleMgr). */
    public static String placeCondition(String searchCriteria) {
        return placeCondition(searchCriteria, org.calacademy.antweb.util.GeolocaleMgr::isIsland);
    }

    /** A place is small when its stored box spans no more than this many degrees either way (Mayotte 0.4, Reunion
     *  0.6, Mauritius 0.7; Madagascar 13.7): the one threshold of the shared view. */
    public static final double SMALL_PLACE_MAX_DEGREES = 8;

    /** The place's stored box ("west lon, south lat, east lon, north lat"; the one typed on Edit Geolocale first):
     *  a country, adm1, region or subregion has one, read with the place when the site loads its places, so this
     *  costs no query. null for a bioregion, a project or a museum, and for a place without a box. */
    public static String placeBox(Object overview) {
        if (!(overview instanceof org.calacademy.antweb.geolocale.Geolocale)) return null;
        String box = ((org.calacademy.antweb.geolocale.Geolocale) overview).useBoundingBox();
        return box == null || box.trim().isEmpty() ? null : box;
    }

    /**
     * The view every small map of a small place's page takes (Brian Fisher, 2026-12-22: Mayotte was tiny in open sea,
     * its places one cluster): {south, west, north, east} of the place's box. null, and so the fit of each row's own
     * places as before, for a place whose box spans more than SMALL_PLACE_MAX_DEGREES either way (one view of
     * Madagascar or of a region would make every map look alike), for a box across longitude 180 (Fiji) and for a
     * missing or unusable box. No database.
     */
    public static double[] placeView(String boundingBox) {
        if (boundingBox == null) return null;
        String[] parts = boundingBox.replace("(", " ").replace(")", " ").trim().split("[,\\s]+");
        if (parts.length != 4) return null;
        double[] n = new double[4];
        try {
            for (int i = 0; i < 4; i++) n[i] = Double.parseDouble(parts[i]);
        } catch (NumberFormatException e) {
            return null;
        }
        double west = n[0], south = n[1], east = n[2], north = n[3];
        for (double d : n) if (Double.isNaN(d) || Double.isInfinite(d)) return null;
        if (south < -90 || north > 90 || west < -180 || east > 180) return null;
        if (!(south < north) || !(west < east)) return null;
        if (north - south > SMALL_PLACE_MAX_DEGREES || east - west > SMALL_PLACE_MAX_DEGREES) return null;
        return new double[] { south, west, north, east };
    }

    /** The view as the page's script takes it, Leaflet's order: [[south, west], [north, east]]; null when there is
     *  none. Numbers only, so it is safe in a script. */
    public static String placeViewJson(String boundingBox) {
        double[] v = placeView(boundingBox);
        return v == null ? null : "[[" + v[0] + "," + v[1] + "],[" + v[2] + "," + v[3] + "]]";
    }

    /** The key of a row in the page's map data: a species row its taxon name, a genus row its genus, lower case. */
    public static String key(String rank, String taxonName, String genus) {
        String k = Rank.GENUS.equals(rank) ? genus : taxonName;
        return k == null ? "" : k.trim().toLowerCase(Locale.ROOT);
    }

    /** The places of a page's rows, read in the order of their keys. No database. */
    public static final class Points {
        private final int max;
        private final Map<String, LinkedHashSet<List<Double>>> points = new LinkedHashMap<>();
        private int count = 0;
        private boolean cut = false;
        private String last = null;
        private double grid = 0.01;

        public Points(int max) {
            this.max = max;
        }

        /** One place of a key; false when the limit is reached: the key being read is dropped (its places were not all read). */
        public boolean add(String key, double lat, double lon) {
            if (cut || key == null) return false;
            String k = key.trim().toLowerCase(Locale.ROOT);
            if (count >= max) {
                cut = true;
                if (k.equals(last)) points.remove(k);   // read in part: not shown as if it were whole
                return false;
            }
            if (points.computeIfAbsent(k, x -> new LinkedHashSet<>()).add(java.util.Arrays.asList(lat, lon))) ++count;
            last = k;
            return true;
        }

        public boolean isCut() { return cut; }
        public int count() { return count; }
        public java.util.Set<String> keys() { return points.keySet(); }
        public void setGrid(double grid) { this.grid = grid; }

        /** {"points": {key: [[lat, lon], ...]}, "cut": true when some keys were not read, "grid": degrees}; safe in a script element. */
        public String toJson() {
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("points", points);
            data.put("cut", cut);
            data.put("grid", grid);
            return new Gson().toJson(data);
        }
    }

    /** The one query of a page: key, latitude, longitude, each place once, by key. decimals: 2 (0.01 degree), 1 or 0. */
    public static String query(String rank, String placeCondition, int decimals, int limit) {
        String key = Rank.GENUS.equals(rank) ? "lower(sp.genus)" : "sp.taxon_name";
        return "select " + key + ", round(sp.decimal_latitude, " + decimals + "), round(sp.decimal_longitude, " + decimals + ")"
            + " from specimen as sp where " + SpecimenDb.getFlagCriteria() + " and " + placeCondition
            + " and sp.decimal_latitude is not null and sp.decimal_longitude is not null"
            + (Rank.GENUS.equals(rank) ? " and sp.genus is not null and sp.genus != ''" : "")
            + " group by 1, 2, 3 order by 1 limit " + limit;
    }

    /**
     * The places of every species (or genus) of the place: one query; a second, at 0.1 degree, when the first finds
     * more than MAX_POINTS. A failure gives null: the page then shows the labels, never an error.
     */
    public static Points load(Connection connection, String rank, String placeCondition) {
        return load(connection, rank, placeCondition, 2, 1);
    }

    /**
     * The places of the rows of a taxon's Images tab (condition: taxonCondition), from the grid of finestOfTaxon to 1
     * degree when a finer one has too many places (Pheidole).
     */
    public static Points loadTaxon(Connection connection, String rowRank, String condition, boolean anywhere) {
        return load(connection, rowRank, condition, finestOfTaxon(rowRank, anywhere), 0);
    }

    /** The decimals the maps of a taxon's Images tab start with. In all of AntWeb (no place) one step coarser, so a genus
     *  costs at most two queries and a subfamily one (review of #547): those maps hold a continent or the world. */
    public static int finestOfTaxon(String rowRank, boolean anywhere) {
        return (Rank.GENUS.equals(rowRank) ? 1 : 2) - (anywhere ? 1 : 0);
    }

    /** From the finest grid (decimals of a degree) to the coarsest: the first that fits in MAX_POINTS, else the coarsest. */
    private static Points load(Connection connection, String rank, String placeCondition, int finest, int coarsest) {
        if (mapLabel(rank) == null || placeCondition == null) return null;
        String query = null;
        try (Statement stmt = connection.createStatement()) {
            stmt.setQueryTimeout(30);
            Points points = null;
            for (int decimals = finest; decimals >= coarsest; decimals--) {
                points = new Points(MAX_POINTS);
                points.setGrid(grid(decimals));
                query = query(rank, placeCondition, decimals, MAX_POINTS + 1);
                java.util.Date startTime = new java.util.Date();
                try (ResultSet rset = stmt.executeQuery(query)) {
                    while (rset.next()) {
                        if (!points.add(rset.getString(1), rset.getDouble(2), rset.getDouble(3))) break;
                    }
                }
                DBUtil.profileQuery("ImageRowMaps.load", startTime, query);
                if (!points.isCut()) break;
            }
            return points;
        } catch (SQLException e) {
            s_log.warn("load() e:" + e + " query:" + query);
            return null;
        }
    }

    /** The size in degrees of a grid of so many decimals. */
    public static double grid(int decimals) {
        return decimals >= 2 ? 0.01 : decimals == 1 ? 0.1 : 1;
    }

    /** The specimen whose photographs a row shows: the code of its images (taxonChildImageSet.jsp takes the same),
     *  lower case; "" for a row without images. */
    public static String rowCode(java.util.Hashtable<?, ?> images) {
        if (images == null || images.isEmpty()) return "";
        Object first = images.elements().nextElement();
        String code = first instanceof SpecimenImage ? ((SpecimenImage) first).getCode() : null;
        return code == null ? "" : code.trim().toLowerCase(Locale.ROOT);
    }

    /** The one query of a page's specimen maps: code, latitude, longitude of the rows' specimens, wherever they were
     *  collected (not only in the place). null when no row has a specimen. */
    public static String specimenQuery(java.util.Collection<String> codes) {
        if (codes == null) return null;
        LinkedHashSet<String> in = new LinkedHashSet<>();
        for (String code : codes) {
            if (code != null && !code.trim().isEmpty()) in.add(DBUtil.sqlLiteral(code.trim().toLowerCase(Locale.ROOT)));
        }
        if (in.isEmpty()) return null;
        return "select code, decimal_latitude, decimal_longitude from specimen where code in (" + String.join(", ", in) + ")"
            + " and decimal_latitude is not null and decimal_longitude is not null";
    }

    /**
     * The place of each row's specimen (key: its code): one query for the page, by primary key. A failure gives null:
     * the page then shows the labels, never an error.
     */
    public static Points loadSpecimens(Connection connection, java.util.Collection<String> codes) {
        String query = specimenQuery(codes);
        Points points = new Points(Integer.MAX_VALUE);
        if (query == null) return points;
        try (Statement stmt = connection.createStatement()) {
            stmt.setQueryTimeout(30);
            java.util.Date startTime = new java.util.Date();
            try (ResultSet rset = stmt.executeQuery(query)) {
                while (rset.next()) points.add(rset.getString(1), rset.getDouble(2), rset.getDouble(3));
            }
            DBUtil.profileQuery("ImageRowMaps.loadSpecimens", startTime, query);
            return points;
        } catch (SQLException e) {
            s_log.warn("loadSpecimens() e:" + e + " query:" + query);
            return null;
        }
    }

    /** The codes of the specimens whose photographs the rows of a page show. */
    public static List<String> rowCodes(java.util.Collection<? extends Taxon> rows) {
        List<String> codes = new ArrayList<>();
        if (rows == null) return codes;
        for (Taxon row : rows) {
            String code = row == null ? "" : rowCode(row.getImages());
            if (!code.isEmpty()) codes.add(code);
        }
        return codes;
    }

    /** Head, profile and dorsal of a row's images as Taxon.getImagesSorted("h|h1,p|p1,d|d1,l|l1,*", true) lists them:
     *  its first three places (a missing view is a blank the page skips); the label and further shots are left out. */
    public static <T> List<T> antShots(List<T> sorted) {
        if (sorted == null) return new ArrayList<>();
        return new ArrayList<>(sorted.subList(0, Math.min(3, sorted.size())));
    }
}
