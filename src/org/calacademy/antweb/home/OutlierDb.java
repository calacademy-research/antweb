package org.calacademy.antweb.home;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;

import org.calacademy.antweb.curate.OutlierRules;

/**
 * Species distribution outliers, the data (Brian Fisher, proposal of 2026-12-11,
 * https://claude.ai/artifact/W3xNigJ7QtYHFFfwE1NQ4F): reads the specimens of every valid ant species, asks the rules
 * (curate/OutlierRules; start 1,000 km and 10 specimens) which of a species' places lie far outside its other records,
 * and stores one row for each specimen of such a place in table distribution_outlier. counts() gives the proposal's
 * "one count before building" (total, by reason, by subfamily, by upload group), shown to administrators on
 * distributionOutliers.do (OutlierCountsAction), where they also start fill() as a data job
 * (utilData.do?action=distributionOutliers). It is not part of the daily update and has no schedule yet: the weekly
 * run is set once the first run on staging shows how long it takes. The curators' page follows.
 *
 * What is read:
 *   the species      taxon rows of status valid, rank species or subspecies, not fossil (so no morphospecies: "their
 *                    range is one curator's list"); each name is judged on the specimens filed under it
 *   its specimens    of family formicidae and not red-flagged (SpecimenDb.notRedFlagged)
 *   its places       the specimens grouped by latitude, longitude, country and bioregion (a locality); 0, 0 and a
 *                    missing latitude or longitude are no coordinates: judged by bioregion only
 *   known countries  AntCat's type locality: taxon.country of the name and of every name whose current valid name it
 *                    is (the daily AntCat import files a name on the list of that country, SpeciesListUpload). AntCat
 *                    writes "Mexico (Veracruz)": the whole text, the country before the parentheses and the place in
 *                    them all count (countryNames). geolocale_taxon.source = 'antcat' is not read: set 3 of the daily
 *                    update turns it into 'specimen' as soon as the country has a specimen of the name
 *                    (TaxonSetDb.updateTaxonSetSource), so it never names a country where the species has records.
 *   introduced       a country where a specimen of the species is marked introduced (specimen.is_introduced, the one
 *                    rule of TaxonPropMgr.isIntroducedIn), or whose list marks the species introduced
 *                    (geolocale_taxon.is_introduced of a country)
 *
 * Table distribution_outlier, one row per specimen, replaced whole by fill() in one transaction:
 *   code          specimen.code
 *   taxon_name    the species
 *   reason        OutlierRules.FAR or ONLY_IN_BIOREGION
 *   km            far: the distance to the nearest other place of the species, in whole kilometres; else null
 *   nearest_code  far: a specimen of that nearest place (the first by code); else null
 *   group_id      specimen.access_group, the upload group that answers for the record
 *   computed      when the row was written
 *
 * The application creates the table when it is missing (ensureSchema, in the character set and collation of
 * taxon.taxon_name). Record and undo: db/upgrade/9.6.0/2026-12-16-distribution-outlier.sql. Docs: docs/data-model.md.
 * Tests: test/.../home/OutlierDbTest.java, test/.../curate/OutlierRulesTest.java.
 */
public class OutlierDb {

    private static final Log s_log = LogFactory.getLog(OutlierDb.class);

    public static final String TABLE = "distribution_outlier";
    /** Written to compute.log by the data job (utilData.do?action=distributionOutliers). */
    public static final String LOG = "Distribution outliers counted";

    /** Brian Fisher, 2026-12-11: start at 1,000 km and 10 specimens, lower them if little is found. */
    public static final double MIN_KM = 1000;
    public static final int MIN_SPECIMENS = 10;

    private final Connection connection;

    public OutlierDb(Connection connection) {
        this.connection = connection;
    }

    /** The stored rows counted, each map the largest count first, then by name: the proposal's "one count before building". */
    public static final class Counts {
        public int total;
        /** When the rows were written; null when the table is empty. */
        public Timestamp computed;
        public final Map<String, Integer> byReason = new LinkedHashMap<>();
        public final Map<String, Integer> bySubfamily = new LinkedHashMap<>();
        /** The upload group as "name (id)", or "group id" when the group is gone. */
        public final Map<String, Integer> byGroup = new LinkedHashMap<>();
        /** How many species and how many places (a species at one latitude, longitude and country) the specimens are. */
        public int species, places;
        /** Specimens listed as far, by the distance to the nearest other place, the nearest band first; empty bands left out. */
        public final Map<String, Integer> byDistance = new LinkedHashMap<>();
        /** The TOP_SPECIES species with most specimens listed (taxon_name), the largest first, then by name. */
        public final Map<String, Integer> bySpecies = new LinkedHashMap<>();
    }

    public static final int TOP_SPECIES = 30;
    /** The distance bands of Counts.byDistance: upper limits in km and their labels. */
    private static final int[] BAND_LIMITS = {2000, 5000};
    private static final String[] BAND_LABELS = {"1,000 to 2,000 km", "2,000 to 5,000 km", "more than 5,000 km"};

    /** One specimen proposed for review. km and nearestCode are null unless the reason is OutlierRules.FAR. */
    public static final class Row {
        public final String code, taxonName, reason, nearestCode;
        public final Integer km;
        public final int groupId;

        Row(String code, String taxonName, String reason, Integer km, String nearestCode, int groupId) {
            this.code = code; this.taxonName = taxonName; this.reason = reason; this.km = km; this.nearestCode = nearestCode;
            this.groupId = groupId;
        }
    }

    // ------------------------------------------------------------------------------------------- table

    public static String createTable(String charset, String collation) {
        return "CREATE TABLE IF NOT EXISTS " + TABLE + " ("
            + " code varchar(128) NOT NULL,"
            + " taxon_name varchar(128) NOT NULL,"
            + " reason varchar(20) NOT NULL,"
            + " km int NULL,"
            + " nearest_code varchar(128) NULL,"
            + " group_id int NOT NULL DEFAULT 0,"
            + " computed datetime NULL,"
            + " PRIMARY KEY (code),"
            + " KEY distribution_outlier_group (group_id),"
            + " KEY distribution_outlier_taxon (taxon_name)"
            + ") ENGINE=InnoDB" + PlaceGenusCurationDb.defaults(charset, collation);
    }

    public boolean tableExists() throws SQLException {
        return LicenseUpdateDb.tableExists(connection, TABLE);
    }

    /** Creates the table when missing (only then: CREATE TABLE commits the caller's transaction), in taxon_name's collation. */
    public void ensureSchema() throws SQLException {
        if (tableExists()) return;
        String charset = null;
        String collation = null;
        try (Statement stmt = connection.createStatement()) {
            try (ResultSet r = stmt.executeQuery("select character_set_name, collation_name from information_schema.columns"
                    + " where table_schema = database() and table_name = 'taxon' and column_name = 'taxon_name'")) {
                if (r.next()) { charset = r.getString(1); collation = r.getString(2); }
            }
            stmt.executeUpdate(createTable(charset, collation));
        }
    }

    // ------------------------------------------------------------------------------------------- what is read

    /** A valid ant species or subspecies, not fossil (alias t): a morphospecies has status morphotaxon. */
    static final String SPECIES = "t.status = 'valid' and t.taxarank in ('species', 'subspecies') and (t.fossil is null or t.fossil = 0)";

    /** Every specimen of those names that is an ant and not red-flagged, a species after the other. */
    static final String SPECIMENS_SQL = "select s.taxon_name, s.code, s.decimal_latitude, s.decimal_longitude, s.country, s.bioregion,"
        + " s.access_group, s.is_introduced from specimen s join taxon t on t.taxon_name = s.taxon_name"
        + " where " + SPECIES + " and s.family = 'formicidae' and " + SpecimenDb.notRedFlagged("s")
        + " order by s.taxon_name, s.code";

    /** AntCat's type locality of a name, filed under its current valid name (the name itself when it has none). */
    static final String KNOWN_SQL = "select case when current_valid_name is null or current_valid_name = '' then taxon_name"
        + " else current_valid_name end, country from taxon where country is not null and country != ''";

    /** The countries whose list marks a name introduced. */
    static final String INTRODUCED_SQL = "select gt.taxon_name, g.name from geolocale_taxon gt join geolocale g on g.id = gt.geolocale_id"
        + " where gt.is_introduced = 1 and g.georank = 'country'";

    /**
     * The country names of a type locality as AntCat writes it, in lower case: "Mexico (Veracruz)" gives the whole
     * text, "mexico" and "veracruz" (an island that is its own country in AntWeb is written in the parentheses:
     * "Ecuador (Galapagos Is)"). Generous on purpose: a name too many explains a record, it never proposes one.
     */
    public static Set<String> countryNames(String locality) {
        Set<String> names = new LinkedHashSet<>();
        if (locality == null) return names;
        String text = locality.trim().toLowerCase(Locale.ROOT);
        if (text.isEmpty()) return names;
        names.add(text);
        int open = text.indexOf('(');
        if (open >= 0) {
            String before = text.substring(0, open).trim();
            if (!before.isEmpty()) names.add(before);
            int close = text.indexOf(')', open);
            String inside = (close > open ? text.substring(open + 1, close) : text.substring(open + 1)).trim();
            if (!inside.isEmpty()) names.add(inside);
        }
        return names;
    }

    private Map<String, Set<String>> countriesOf(String sql, boolean locality) throws SQLException {
        Map<String, Set<String>> map = new HashMap<>();
        try (Statement stmt = connection.createStatement(); ResultSet r = stmt.executeQuery(sql)) {
            while (r.next()) {
                String name = r.getString(1);
                String country = r.getString(2);
                if (name == null || country == null) continue;
                Set<String> set = map.computeIfAbsent(name, k -> new HashSet<>());
                if (locality) set.addAll(countryNames(country));
                else set.add(country.trim().toLowerCase(Locale.ROOT));
            }
        }
        return map;
    }

    /** The specimens of one place of one species, while the species is read. */
    private static final class Spot {
        final Double lat, lon;
        final String country, bioregion;
        final List<String> codes = new ArrayList<>();
        final List<Integer> groups = new ArrayList<>();
        boolean introduced;

        Spot(Double lat, Double lon, String country, String bioregion) {
            this.lat = lat; this.lon = lon; this.country = country; this.bioregion = bioregion;
        }
    }

    private static void judge(String taxonName, Map<String, Spot> spots, Set<String> known, Set<String> listIntroduced, List<Row> rows) {
        if (taxonName == null || spots.size() < 2) return;
        List<OutlierRules.Place> places = new ArrayList<>();
        Set<String> introduced = new HashSet<>();
        if (listIntroduced != null) introduced.addAll(listIntroduced);
        for (Map.Entry<String, Spot> e : spots.entrySet()) {
            Spot s = e.getValue();
            places.add(new OutlierRules.Place(e.getKey(), s.lat, s.lon, s.country, s.bioregion, s.codes.size()));
            if (s.introduced && s.country != null) introduced.add(s.country);
        }
        Set<String> knownCountries = known == null ? new HashSet<>() : known;
        for (OutlierRules.Outlier o : OutlierRules.find(places, knownCountries, introduced, MIN_KM, MIN_SPECIMENS)) {
            Spot s = spots.get(o.place.key);
            boolean far = OutlierRules.FAR.equals(o.reason) && o.nearest != null;
            Integer km = far ? Integer.valueOf((int) Math.round(o.km)) : null;
            String nearestCode = far ? spots.get(o.nearest.key).codes.get(0) : null;
            for (int i = 0; i < s.codes.size(); i++) {
                rows.add(new Row(s.codes.get(i), taxonName, o.reason, km, nearestCode, s.groups.get(i)));
            }
        }
    }

    private static Double coordinate(ResultSet r, int column) throws SQLException {
        double d = r.getDouble(column);
        return r.wasNull() ? null : Double.valueOf(d);
    }

    /** The outliers as of now, by species and code. Reads only. */
    public List<Row> compute() throws SQLException {
        Map<String, Set<String>> known = countriesOf(KNOWN_SQL, true);
        Map<String, Set<String>> introduced = countriesOf(INTRODUCED_SQL, false);
        List<Row> rows = new ArrayList<>();
        try (Statement stmt = connection.createStatement(ResultSet.TYPE_FORWARD_ONLY, ResultSet.CONCUR_READ_ONLY)) {
            stmt.setFetchSize(Integer.MIN_VALUE);   // MySQL: row by row, the specimens are not all held in memory
            try (ResultSet r = stmt.executeQuery(SPECIMENS_SQL)) {
                String current = null;
                Map<String, Spot> spots = new LinkedHashMap<>();
                while (r.next()) {
                    String taxonName = r.getString(1);
                    if (taxonName == null) continue;
                    if (!taxonName.equals(current)) {
                        judge(current, spots, known.get(current), introduced.get(current), rows);
                        current = taxonName;
                        spots = new LinkedHashMap<>();
                    }
                    Double lat = coordinate(r, 3);
                    Double lon = coordinate(r, 4);
                    if (lat == null || lon == null || (lat == 0 && lon == 0)) { lat = null; lon = null; }
                    String country = r.getString(5);
                    String bioregion = r.getString(6);
                    String key = lat + "|" + lon + "|" + country + "|" + bioregion;
                    Spot spot = spots.get(key);
                    if (spot == null) { spot = new Spot(lat, lon, country, bioregion); spots.put(key, spot); }
                    spot.codes.add(r.getString(2));
                    spot.groups.add(r.getInt(7));
                    if (r.getInt(8) == 1) spot.introduced = true;
                }
                judge(current, spots, known.get(current), introduced.get(current), rows);
            }
        }
        return rows;
    }

    /** The counts of the stored rows; null when the table does not exist (nothing computed on this server yet). Reads only. */
    public Counts counts() throws SQLException {
        if (!tableExists()) return null;
        Counts c = new Counts();
        try (Statement stmt = connection.createStatement()) {
            try (ResultSet r = stmt.executeQuery("select count(*), max(computed) from " + TABLE)) {
                if (r.next()) { c.total = r.getInt(1); c.computed = r.getTimestamp(2); }
            }
            try (ResultSet r = stmt.executeQuery("select reason, count(*) n from " + TABLE + " group by reason order by n desc, reason")) {
                while (r.next()) c.byReason.put(r.getString(1), r.getInt(2));
            }
            try (ResultSet r = stmt.executeQuery("select ifnull(t.subfamily, '(no subfamily)') sf, count(*) n from " + TABLE + " o"
                    + " left join taxon t on t.taxon_name = o.taxon_name group by sf order by n desc, sf")) {
                while (r.next()) c.bySubfamily.put(r.getString(1), r.getInt(2));
            }
            try (ResultSet r = stmt.executeQuery("select o.group_id, g.name, count(*) n from " + TABLE + " o"
                    + " left join ant_group g on g.id = o.group_id group by o.group_id, g.name order by n desc, g.name, o.group_id")) {
                while (r.next()) {
                    String name = r.getString(2);
                    c.byGroup.put(name == null ? "group " + r.getInt(1) : name + " (" + r.getInt(1) + ")", r.getInt(3));
                }
            }
            try (ResultSet r = stmt.executeQuery("select count(distinct taxon_name) from " + TABLE)) {
                if (r.next()) c.species = r.getInt(1);
            }
            try (ResultSet r = stmt.executeQuery("select count(*) from (select distinct o.taxon_name, s.decimal_latitude, s.decimal_longitude,"
                    + " s.country from " + TABLE + " o join specimen s on s.code = o.code) p")) {
                if (r.next()) c.places = r.getInt(1);
            }
            try (ResultSet r = stmt.executeQuery("select case when km < " + BAND_LIMITS[0] + " then 0 when km < " + BAND_LIMITS[1]
                    + " then 1 else 2 end band, count(*) n from " + TABLE + " where km is not null group by band order by band")) {
                while (r.next()) c.byDistance.put(BAND_LABELS[r.getInt(1)], r.getInt(2));
            }
            try (ResultSet r = stmt.executeQuery("select taxon_name, count(*) n from " + TABLE
                    + " group by taxon_name order by n desc, taxon_name limit " + TOP_SPECIES)) {
                while (r.next()) c.bySpecies.put(r.getString(1), r.getInt(2));
            }
        }
        return c;
    }

    /**
     * Computes the outliers and replaces the table's rows with them, in one transaction (a reader sees the old rows or
     * the new ones). Creates the table when it is missing. Returns the number of rows written.
     */
    public int fill() throws SQLException {
        ensureSchema();
        List<Row> rows = compute();
        Timestamp now = new Timestamp(System.currentTimeMillis() / 1000 * 1000);
        boolean autoCommit = connection.getAutoCommit();
        connection.setAutoCommit(false);
        try {
            try (Statement stmt = connection.createStatement()) {
                stmt.executeUpdate("delete from " + TABLE);
            }
            try (PreparedStatement ps = connection.prepareStatement("insert into " + TABLE
                    + " (code, taxon_name, reason, km, nearest_code, group_id, computed) values (?, ?, ?, ?, ?, ?, ?)")) {
                int n = 0;
                for (Row row : rows) {
                    ps.setString(1, row.code);
                    ps.setString(2, row.taxonName);
                    ps.setString(3, row.reason);
                    if (row.km == null) ps.setNull(4, java.sql.Types.INTEGER); else ps.setInt(4, row.km);
                    ps.setString(5, row.nearestCode);
                    ps.setInt(6, row.groupId);
                    ps.setTimestamp(7, now);
                    ps.addBatch();
                    if (++n % 500 == 0) ps.executeBatch();
                }
                ps.executeBatch();
            }
            connection.commit();
        } catch (SQLException e) {
            try { connection.rollback(); } catch (SQLException ignored) { s_log.warn("fill() rollback e:" + ignored); }
            throw e;
        } finally {
            connection.setAutoCommit(autoCommit);
        }
        s_log.warn("Distribution outliers: " + rows.size() + " specimens");
        return rows.size();
    }
}
