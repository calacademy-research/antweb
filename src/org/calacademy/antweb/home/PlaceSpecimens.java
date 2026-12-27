package org.calacademy.antweb.home;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.calacademy.antweb.geolocale.Geolocale;
import org.calacademy.antweb.search.IdentificationLevel;

/**
 * The specimens of a place: ONE rule for the Specimens number, the specimens by subfamily and (PlaceImageCountDb) the
 * Imaged specimens and Images of every kind of place page.
 *
 * Brian Fisher, 24 Dec 2026 (07:05 and 07:21): "'(indet)' and uncurated morphospecies count as specimens; red-flagged
 * specimens and non-ants never do. The place page must equal the search for the same place ... Correct everything on
 * the page that uses the same count: Specimens, Imaged specimens and the specimens by subfamily. The species, genera
 * and subfamily numbers do not change." "One rule for every kind of place." "Unrecognized names: their specimens count
 * on place pages, so that the page equals the search. They never count as species." "Projects: take out red-flagged
 * specimens, nothing else." "Specimens identified only to family: give them their own row in 'specimens by
 * subfamily', so that the rows add up to the total."
 *
 * Until then the three numbers were made from the place's LIST (the sum of the specimen counts of its species rows,
 * PlaceTotals.listedSpecimensSql). A country's or state's list has a row only for valid names and for morphospecies a
 * curator listed, so its page left out every specimen of an uncurated morphospecies, of "(indet)" and of a name AntCat
 * does not know: Mayotte showed 1,696 specimens where the search finds 1,801, Madagascar 116,888 against 141,632
 * (production, 24 Dec 2026). Bioregion and museum lists take every name, so those pages differed from the search only
 * by their red-flagged specimens, which no list count left out.
 *
 * The rule:
 *   country      specimen.country = the country                 )
 *   island       specimen.island_country = the island           )  an ant (the family is Formicidae or empty, as the
 *   adm1         specimen.country = its country and             )  search's IdentificationLevel.antSql), not
 *                specimen.adm1 = its name                       )  red-flagged (SpecimenDb.notRedFlagged); any name
 *   region,      the specimens of its valid countries, each     )  and any status
 *   subregion    once (Geolocale.regionPlaceSpecimensSql)       )
 *   bioregion    specimen.bioregion = the bioregion             )
 *   museum       specimen.museum = the museum                   )
 *   project      not a place, so there is no search to equal: as before the specimens, collected anywhere, of the
 *                species and subspecies on its list (a curated project counts a synonym's specimens under the valid
 *                name, PlaceTotals.listSpecimensFrom), now without the red-flagged ones
 *
 * The rows of the lists keep their own specimen counts (the Specimens column of a species list), and Subfamilies,
 * Genera, Species, Valid, Endemic and Introduced are still counted from the list (PlaceTotals): none of them changes.
 */
public final class PlaceSpecimens {

    private PlaceSpecimens() {}

    /**
     * The row of "specimens by subfamily" for the specimens identified only to family (no subfamily to count them
     * under). Short: the chart's label column is as wide as a subfamily name; the row's title says it in full.
     */
    public static final String FAMILY_ONLY = "Family only";
    public static final String FAMILY_ONLY_TITLE = "Specimens identified only to family (no subfamily)";

    private static volatile long s_dailyUpdateCounted = 0;

    /** The daily update has counted every place (called at the end of its set 4, UtilDataAction). */
    public static void dailyUpdateCounted() { s_dailyUpdateCounted = System.currentTimeMillis(); }

    /**
     * Whether a daily update has counted the places since this server started, so the stored numbers of every place
     * page are by the rule of the code that is running. False from a start (a deploy, a restart) until the next daily
     * update ends its set 4. The Specimens row of a place page says it (data-counted), so a test of "the page equals the
     * search" can tell numbers that are still to be counted from numbers that are wrong (tests/e2e/test_place_equals_search.py).
     */
    public static boolean countedSinceStart() { return s_dailyUpdateCounted > 0; }

    /** A specimen (alias) that a place page counts: an ant, not red-flagged. Starts with " and ". */
    public static String counted(String alias) {
        return IdentificationLevel.antSql(alias) + " and " + SpecimenDb.notRedFlagged(alias);
    }

    /** A specimen (alias) with no subfamily: identified only to family ("(formicidae)", "formicidae" or nothing). */
    static String familyOnly(String alias) {
        return "lower(trim(coalesce(" + alias + ".subfamily, ''))) in ('', '(formicidae)', 'formicidae')";
    }

    /** The specimens of one place: " from ... where ..." (specimen alias s; projects also t, the taxon row of the list name) and its parameters. */
    public static final class Specimens {
        final String from;
        final List<Object> params = new ArrayList<>();
        /** The column the subfamily slices are taken from. */
        final String subfamily;
        Specimens(String from, String subfamily) { this.from = from; this.subfamily = subfamily; }
        Specimens(String from, String subfamily, List<Object> params) { this(from, subfamily); this.params.addAll(params); }
    }

    /** The specimens the page of one place counts (type and key as PlaceTotals; a geolocale's key is its id). */
    public static Specimens of(Connection connection, String type, String key) throws SQLException {
        Specimens sp;
        switch (type) {
            case PlaceTotals.GEOLOCALE: {
                String name = null, parent = null, georank = null;
                boolean island = false;
                int id;
                try { id = Integer.parseInt(key.trim()); } catch (RuntimeException e) { throw new SQLException("geolocale id expected: " + key); }
                try (PreparedStatement stmt = connection.prepareStatement("select name, parent, georank, coalesce(is_island, 0) from geolocale where id = ?")) {
                    stmt.setInt(1, id);
                    try (ResultSet r = stmt.executeQuery()) {
                        if (r.next()) { name = r.getString(1); parent = r.getString(2); georank = r.getString(3); island = r.getInt(4) == 1; }
                    }
                }
                if (name == null || georank == null) {
                    sp = new Specimens(" from specimen s where 1 = 0", "s.subfamily");
                } else if (island) {
                    sp = new Specimens(" from specimen s where s.island_country = ?", "s.subfamily");
                    sp.params.add(name);
                } else if ("adm1".equals(georank)) {
                    if (parent == null || parent.isEmpty()) { sp = new Specimens(" from specimen s where 1 = 0", "s.subfamily"); break; }
                    sp = new Specimens(" from specimen s where s.country = ? and s.adm1 = ?", "s.subfamily");   // index country_adm1_idx (B26, 2026-11-09)
                    sp.params.add(parent);
                    sp.params.add(name);
                } else if ("country".equals(georank)) {
                    sp = new Specimens(" from specimen s where s.country = ?", "s.subfamily");
                    sp.params.add(name);
                } else if ("region".equals(georank) || "subregion".equals(georank)) {
                    sp = new Specimens(" from (select distinct rs.code from (" + Geolocale.regionPlaceSpecimensSql(" and r.id = ?", "specimen", "specimen")
                        + ") rs) d join specimen s on s.code = d.code where 1 = 1", "s.subfamily");
                    for (int i = 0; i < 4; i++) sp.params.add(id);
                } else {
                    sp = new Specimens(" from specimen s where 1 = 0", "s.subfamily");   // another rank has no page with numbers
                }
                break;
            }
            case PlaceTotals.BIOREGION:
                sp = new Specimens(" from specimen s where s.bioregion = ?", "s.subfamily");
                sp.params.add(key);
                break;
            case PlaceTotals.MUSEUM:
                sp = new Specimens(" from specimen s where s.museum = ?", "s.subfamily");
                sp.params.add(key);
                break;
            case PlaceTotals.PROJECT: {
                // the specimens of the species and subspecies rows of the list, as the rows count them, not red-flagged
                Specimens p = new Specimens(PlaceTotals.listSpecimensFrom(type, " = ?", " join taxon t on t.taxon_name = m.list_name")
                    + " and t.taxarank in ('species', 'subspecies')" + PlaceTotals.ANTS + " and " + SpecimenDb.notRedFlagged("s"), "t.subfamily");
                p.params.add(key);
                p.params.add(key);
                return p;
            }
            default:
                throw new IllegalArgumentException("place type " + type);
        }
        return new Specimens(sp.from + counted("s"), sp.subfamily, sp.params);
    }

    private static void bind(PreparedStatement stmt, Specimens sp) throws SQLException {
        int i = 1;
        for (Object p : sp.params) {
            if (p instanceof Integer) stmt.setInt(i++, (Integer) p);
            else stmt.setString(i++, (String) p);
        }
    }

    /** The Specimens number of one place. */
    public static int count(Connection connection, String type, String key) throws SQLException {
        Specimens sp = of(connection, type, key);
        try (PreparedStatement stmt = connection.prepareStatement("select count(*)" + sp.from)) {
            bind(stmt, sp);
            try (ResultSet r = stmt.executeQuery()) {
                return r.next() ? r.getInt(1) : 0;
            }
        }
    }

    /** Writes the Specimens number of one place (the daily update, Recalculate, a museum's recount after an upload). */
    public static int writeSpecimens(Connection connection, String type, String key) throws SQLException {
        int n = count(connection, type, key);
        try (PreparedStatement stmt = connection.prepareStatement("update " + PlaceTotals.placeTable(type)
                + " set specimen_count = ? where " + PlaceTotals.placeKey(type) + " = ?")) {
            stmt.setInt(1, n);
            stmt.setString(2, key);
            stmt.executeUpdate();
        }
        return n;
    }

    /**
     * "Specimens by subfamily" of one place: the same specimens by their subfamily, so the slices add up to Specimens. A
     * slice for each subfamily of the taxon table, FAMILY_ONLY for the specimens identified only to family, and
     * PlaceTotals.OTHER for a subfamily value that is no subfamily of the taxon table (an old name, a typing error).
     */
    static List<PlaceTotals.Slice> slices(Connection connection, String type, String key) throws SQLException {
        Specimens sp = of(connection, type, key);
        String label = PlaceTotals.PROJECT.equals(type) ? PlaceTotals.SLICE
            : "case when " + familyOnly("s") + " then '" + FAMILY_ONLY + "' else " + PlaceTotals.SLICE + " end";
        int where = sp.from.lastIndexOf(" where ");
        // the slice's join goes before the place's where (every statement of of() ends with one where)
        String sql = "select " + label + " subfamily, count(*) count" + sp.from.substring(0, where) + PlaceTotals.sliceJoin(sp.subfamily)
            + sp.from.substring(where) + " group by 1 order by 1";
        List<PlaceTotals.Slice> list = new ArrayList<>();
        try (PreparedStatement stmt = connection.prepareStatement(sql)) {
            bind(stmt, sp);
            try (ResultSet r = stmt.executeQuery()) {
                while (r.next()) if (r.getLong(2) > 0) list.add(new PlaceTotals.Slice(r.getString(1), r.getLong(2)));
            }
        }
        return list;
    }

    /** The JSON of "specimens by subfamily" of one place, unlimited length (PlaceTotals.writePies fits it to its column). */
    public static String pieJson(Connection connection, String type, String key) throws SQLException {
        return PlaceTotals.fit(slices(connection, type, key), 0);
    }

    // ------------------------------------------------------------------------------------------ all places at once

    /**
     * Every place of a kind: statements giving (place key, Specimens), a place without specimens is missing. For the
     * count check (CountInvariants place.totals.specimens): each reads the specimen table once. States and provinces
     * are not in it: joined table to table, the database misses specimens whose state is written without its accents
     * (staging 2026-12-24, 13 states), so NumberChecks.adm1ByCountry counts each with its names as parameters.
     */
    public static List<String> countAllSql(String type) {
        List<String> list = new ArrayList<>();
        String n = "count(*)";
        switch (type) {
            case PlaceTotals.GEOLOCALE:
                list.add("select g.id, " + n + " from geolocale g join specimen s on s.island_country = g.name"
                    + " where coalesce(g.is_island, 0) = 1" + counted("s") + " group by g.id");
                list.add("select g.id, " + n + " from geolocale g join specimen s on s.country = g.name"
                    + " where g.georank = 'country' and coalesce(g.is_island, 0) = 0" + counted("s") + " group by g.id");
                list.add("select d.k, " + n + " from (select distinct rs.k, rs.code from (" + Geolocale.regionPlaceSpecimensSql("", "specimen", "specimen")
                    + ") rs) d join specimen s on s.code = d.code where 1 = 1" + counted("s") + " group by d.k");
                break;
            case PlaceTotals.BIOREGION:
                list.add("select b.name, " + n + " from bioregion b join specimen s on s.bioregion = b.name where 1 = 1" + counted("s") + " group by b.name");
                break;
            case PlaceTotals.MUSEUM:
                list.add("select mu.code, " + n + " from museum mu join specimen s on s.museum = mu.code where 1 = 1" + counted("s") + " group by mu.code");
                break;
            case PlaceTotals.PROJECT:
                list.add("select m.pk, " + n + PlaceTotals.listSpecimensFrom(type, null, " join taxon t on t.taxon_name = m.list_name")
                    + " and t.taxarank in ('species', 'subspecies')" + PlaceTotals.ANTS + " and " + SpecimenDb.notRedFlagged("s") + " group by m.pk");
                break;
            default:
                throw new IllegalArgumentException("place type " + type);
        }
        return list;
    }

    /** Every place of a kind: place key to Specimens (a place without specimens is missing). */
    public static Map<String, Integer> countAll(Connection connection, String type) throws SQLException {
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (String sql : countAllSql(type)) {
            try (PreparedStatement stmt = connection.prepareStatement(sql); ResultSet r = stmt.executeQuery()) {
                while (r.next()) counts.merge(r.getString(1), r.getInt(2), Integer::sum);
            }
        }
        return counts;
    }
}
