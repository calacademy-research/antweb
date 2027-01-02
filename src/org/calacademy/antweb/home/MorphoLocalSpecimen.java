package org.calacademy.antweb.home;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * A morphospecies is on a place's list only while an AntWeb specimen from that place carries the name (D-767, Brian
 * Fisher, 1 Jan 2027): "a valid species can be added based on a source outside of a speicmen (antcat, another
 * publiation, another museum) but a morphospecies requires a speicmen"; "Also remove the morphospecies from the country
 * or higher region if there is no actual specimen to back it up". A morphospecies code means something only through the
 * specimens that carry it; when they are identified as something else, or the species is described, the code has no
 * evidence left in the place.
 *
 * The daily update (GeolocaleTaxonDb.generateGeolocaleTaxaFromSpecimens) calls remove: a curator's entry of a
 * morphospecies (species or subspecies of status morphotaxon; a curator's source or the row passed up from one) leaves
 * the list of a country or of a state when no eligible specimen from there has the name (an ant, not red-flagged, as the
 * rows from specimens are made). Then the rows above: a subregion's row goes when no country of it has the name, a
 * region's when no subregion has it. Valid names are never touched.
 *
 * Two safeguards:
 *  - A place AntWeb can give no specimen at all is left alone (Borneo: its specimens are recorded under Malaysia,
 *    Indonesia and Brunei): there the rule cannot tell, so the curator's list stands.
 *  - Recognition is not withdrawn. A morphospecies is "curated" through a curator's entry somewhere (ListView
 *    .vettedCondition); before an entry goes, the name is written to morphospecies_recognized, which that condition
 *    also reads. So the name stays curated wherever its specimens are.
 * A name leaves the table only by an administrator's hand (delete from morphospecies_recognized where taxon_name = ...):
 * that, with the removal of its curators' entries, is the un-curating of D-SP-4; there is no page for it.
 * Every removal is recorded first in list_removal_log. A record that cannot be written stops the step with its error:
 * the row and those after it stay, and the daily update reports the failure.
 */
public class MorphoLocalSpecimen {

    private static final Logger s_log = LogManager.getLogger(MorphoLocalSpecimen.class);

    /**
     * Places the rule leaves alone: each is a "country" in AntWeb that is an island or a region, whose specimens are
     * recorded under the political countries (production, 1 Jan 2027: Borneo's under Malaysia, Indonesia and Brunei;
     * the names on Micronesia's list under Palau; none tied to Barrow Island or Macaronesia). Until AntWeb can tell
     * which specimens belong to them, their curators' lists stand (D-767).
     */
    public static final Set<String> PLACES_LEFT_ALONE = Set.of("Borneo", "Micronesia", "Barrow Island", "Macaronesia");

    public static final String TABLE = "morphospecies_recognized";
    public static final String JOB = "daily update: morphospecies with no specimen from this place";
    public static final String REASON = "a morphospecies stays on a place's list only while an AntWeb specimen from the place has the name (D-767)";

    /** The sources of a curator's entry and of the row passed up from one, as a SQL list. */
    static String curatorAndProxySources() {
        StringBuilder b = new StringBuilder("(");
        for (String source : CuratorTaxonSetDb.CURATOR_SOURCES) {
            b.append(b.length() == 1 ? "" : ", ").append("'").append(source).append("', 'proxy").append(source).append("'");
        }
        return b.append(")").toString();
    }

    /** The sources of a row a curator's entry made above or beside it (the genus row, the rows of places above). */
    static String proxyCuratorSources() {
        StringBuilder b = new StringBuilder("(");
        for (String source : CuratorTaxonSetDb.CURATOR_SOURCES) b.append(b.length() == 1 ? "" : ", ").append("'proxy").append(source).append("'");
        return b.append(")").toString();
    }

    /**
     * Whether the table is known to exist. Until it is (the minutes after a deploy before LoginMgr's start-up thread
     * reaches ensureSchema, or for good if that step failed), the Curated views must not read it: they would all fail
     * with "table doesn't exist". They then recognize a morphospecies by its list entries alone, as before D-767.
     */
    private static volatile boolean s_tableKnown = false;

    /** For tests: as after a restart, before the start-up step has run. */
    public static void forgetSchema() {
        s_tableKnown = false;
    }

    /** Created when the site starts (LoginMgr): a CREATE inside the daily update would commit its transaction. */
    public static void ensureSchema(Connection connection) throws SQLException {
        try (Statement s = connection.createStatement();
             ResultSet r = s.executeQuery("select 1 from information_schema.tables where table_schema = database() and table_name = '" + TABLE + "'")) {
            if (r.next()) { s_tableKnown = true; return; }
        }
        String defaults = "";
        try (Statement s = connection.createStatement();
             ResultSet r = s.executeQuery("select character_set_name, collation_name from information_schema.columns"
                 + " where table_schema = database() and table_name = 'taxon' and column_name = 'taxon_name'")) {
            if (r.next()) defaults = PlaceGenusCurationDb.defaults(r.getString(1), r.getString(2));
        }
        try (Statement s = connection.createStatement()) {
            s.executeUpdate("create table if not exists " + TABLE + " (taxon_name varchar(128) not null, geolocale_id int null,"
                + " source varchar(64) null, recorded datetime not null, primary key (taxon_name)) engine=InnoDB" + defaults);
        }
        s_tableKnown = true;
    }

    /**
     * SQL: a morphospecies of the genus of the row (alias a, a genus row) is recognized that way. A morphogenus is
     * curated through its curated morphospecies (ListView.vettedCondition); that must outlive the entry too.
     */
    public static String recognizedSpeciesOfGenusCondition(String alias) {
        if (!s_tableKnown) return "(1 = 0)";
        return "exists (select 1 from " + TABLE + " vmg join taxon vmt on vmt.taxon_name = vmg.taxon_name where vmt.genus = " + alias + ".genus"
            + " and vmt.subfamily = " + alias + ".subfamily and vmt.status = 'morphotaxon' and vmt.taxarank in ('species', 'subspecies'))";
    }

    /** SQL: the name (alias a) was recognized by a curator's entry that the rule has since taken off a list. */
    public static String recognizedCondition(String alias) {
        if (!s_tableKnown) return "(1 = 0)";
        return "exists (select 1 from " + TABLE + " vmr where vmr.taxon_name = " + alias + ".taxon_name)";
    }

    /**
     * The names eligible specimens from the place carry; null when AntWeb has no specimen from the place at all.
     * One indexed condition for each query (docs/data-model.md, "Indexes and the place queries"): a country by
     * country and again by island_country, a state by its country (or island country) and name.
     */
    static Set<String> namesOfSpecimensFrom(Connection connection, String georank, String name, String parent) throws SQLException {
        boolean state = "adm1".equals(georank);
        // a state of an island country is also filed with the island in island_country (the second branch of the
        // union in GeolocaleTaxonDb.insertGeolocaleTaxaFromSpecimens): both, as for a country (review of #575)
        String[] places = state ? new String[] {"s.country = ? and s.adm1 = ?", "s.island_country = ? and s.adm1 = ?"}
            : new String[] {"s.country = ?", "s.island_country = ?"};
        Set<String> names = new HashSet<>();
        for (String place : places) {
            try (PreparedStatement stmt = connection.prepareStatement("select distinct s.taxon_name from specimen s where " + place
                    + " and " + SpecimenDb.getAntSpecimenCriteria("s") + " and " + SpecimenDb.notRedFlagged("s"))) {
                stmt.setString(1, state ? parent : name);
                if (state) stmt.setString(2, name);
                try (ResultSet r = stmt.executeQuery()) { while (r.next()) if (r.getString(1) != null) names.add(r.getString(1)); }
            }
        }
        if (!names.isEmpty()) return names;
        for (String place : places) {
            try (PreparedStatement stmt = connection.prepareStatement("select 1 from specimen s where " + place + " limit 1")) {
                stmt.setString(1, state ? parent : name);
                if (state) stmt.setString(2, name);
                try (ResultSet r = stmt.executeQuery()) { if (r.next()) return names; }
            }
        }
        return null;
    }

    /** The rows the rule takes off the lists of countries and states today: {geolocale_id, taxon_name, source, place, georank}. */
    public static List<String[]> withoutLocalSpecimen(Connection connection) throws SQLException {
        List<String[]> rows = withoutLocalSpecimen(connection, "adm1");
        rows.addAll(withoutLocalSpecimen(connection, "country"));
        return rows;
    }

    /**
     * The same for one rank. A country's row stays while a state of it still has the name on its list: lists add up
     * upward (D-749), so a state the rule leaves alone (no specimen at all from it) holds its country's row, and the
     * daily update does not take out each day what the state's entry puts back. The states are done first (remove).
     */
    static List<String[]> withoutLocalSpecimen(Connection connection, String georank) throws SQLException {
        List<String[]> candidates = new ArrayList<>();
        try (Statement stmt = connection.createStatement();
             ResultSet r = stmt.executeQuery("select gt.geolocale_id, gt.taxon_name, gt.source, g.name, g.georank, g.parent from geolocale_taxon gt"
                 + " join geolocale g on g.id = gt.geolocale_id and g.georank = '" + georank + "' and g.is_valid = 1"
                 + " join taxon t on t.taxon_name = gt.taxon_name and t.status = 'morphotaxon' and t.taxarank in ('species', 'subspecies')"
                 + " where gt.source in " + curatorAndProxySources()
                 + ("country".equals(georank) ? " and not exists (select 1 from geolocale_taxon st join geolocale sg on sg.id = st.geolocale_id"
                     + " and sg.georank = 'adm1' and sg.is_valid = 1 and sg.parent = g.name where st.taxon_name = gt.taxon_name)" : "")
                 + " order by gt.geolocale_id, gt.taxon_name")) {
            while (r.next()) candidates.add(new String[] {r.getString(1), r.getString(2), r.getString(3), r.getString(4), r.getString(5), r.getString(6)});
        }
        Map<String, Set<String>> byPlace = new HashMap<>();
        List<String[]> rows = new ArrayList<>();
        for (String[] c : candidates) {
            if (PLACES_LEFT_ALONE.contains(c[3]) || ("adm1".equals(c[4]) && PLACES_LEFT_ALONE.contains(c[5]))) continue;
            if (!byPlace.containsKey(c[0])) byPlace.put(c[0], namesOfSpecimensFrom(connection, c[4], c[3], c[5]));
            Set<String> names = byPlace.get(c[0]);
            if (names == null) continue;             // AntWeb has no specimen from this place at all: the rule cannot tell
            if (!names.contains(c[1])) rows.add(new String[] {c[0], c[1], c[2], c[3], c[4]});
        }
        return rows;
    }

    /**
     * Rows of morphospecies that curators' entries below passed up to subregions (then regions) and that no valid
     * place below has any more (a region's places: its subregions and countries): {geolocale_id, taxon_name, source,
     * place, georank}. Only passed-up rows (a proxy source): a curator's own entry on a subregion or region stays,
     * because the lists below cannot say whether a specimen from there has the name (specimens make no list rows for
     * a morphospecies).
     */
    static List<String[]> aboveWithoutSupport(Connection connection, String georank, String below) throws SQLException {
        List<String[]> rows = new ArrayList<>();
        try (Statement stmt = connection.createStatement();
             ResultSet r = stmt.executeQuery("select gt.geolocale_id, gt.taxon_name, gt.source, g.name, g.georank from geolocale_taxon gt"
                 + " join geolocale g on g.id = gt.geolocale_id and g.georank = '" + georank + "'"
                 + " join taxon t on t.taxon_name = gt.taxon_name and t.status = 'morphotaxon' and t.taxarank in ('species', 'subspecies')"
                 + " where gt.source in " + proxyCuratorSources()
                 + " and not exists (select 1 from geolocale_taxon c join geolocale cg on cg.id = c.geolocale_id and cg.georank in " + below
                 + " and cg.is_valid = 1 and cg.parent = g.name where c.taxon_name = gt.taxon_name)"
                 + " order by gt.geolocale_id, gt.taxon_name")) {
            while (r.next()) rows.add(new String[] {r.getString(1), r.getString(2), r.getString(3), r.getString(4), r.getString(5)});
        }
        return rows;
    }

    /** Records and removes the rows; returns the number removed. */
    private static int take(Connection connection, List<String[]> rows) throws SQLException {
        int removed = 0;
        try (PreparedStatement recognize = connection.prepareStatement("insert ignore into " + TABLE + " (taxon_name, geolocale_id, source, recorded) values (?, ?, ?, now())");
             PreparedStatement delete = connection.prepareStatement("delete from geolocale_taxon where geolocale_id = ? and taxon_name = ?")) {
            for (String[] row : rows) {
                int geolocaleId = Integer.parseInt(row[0]);
                // the record first, not swallowed: without its record the row stays (Brian Fisher, 2026-11-03), and a
                // name is written as recognized only for a removal that is on record
                ListRemovalLog.recordWhereOnce(connection, ListRemovalLog.GEOLOCALE, "l.geolocale_id = " + geolocaleId + " and l.taxon_name = "
                    + org.calacademy.antweb.util.DBUtil.sqlLiteral(row[1]), JOB, REASON);
                recognize.setString(1, row[1]);
                recognize.setInt(2, geolocaleId);
                recognize.setString(3, row[2]);
                recognize.executeUpdate();
                delete.setInt(1, geolocaleId);
                delete.setString(2, row[1]);
                removed += delete.executeUpdate();
                CuratorEntryKept.forget(connection, geolocaleId, row[1]);   // never put back by the kept entries (D-759)
                removed += takeGenusRowLeftAlone(connection, geolocaleId, row[1]);
            }
        }
        return removed;
    }

    /**
     * The genus row a curator's entry made with it (a proxy source) goes too when no species of the genus is left on
     * that list; a genus row with any other source (a specimen's, AntCat's, a curator's own) stays. Recorded first.
     */
    private static int takeGenusRowLeftAlone(Connection connection, int geolocaleId, String speciesName) throws SQLException {
        String genus = null;
        try (PreparedStatement stmt = connection.prepareStatement("select t.parent_taxon_name from taxon t where t.taxon_name = ?")) {
            stmt.setString(1, speciesName);
            try (ResultSet r = stmt.executeQuery()) { if (r.next()) genus = r.getString(1); }
        }
        if (genus == null || genus.isBlank()) return 0;
        String genusSql = org.calacademy.antweb.util.DBUtil.sqlLiteral(genus);
        String where = "l.geolocale_id = " + geolocaleId + " and l.taxon_name = " + genusSql + " and l.source in " + proxyCuratorSources()
            + " and not exists (select 1 from (select gs.geolocale_id, ts.parent_taxon_name from geolocale_taxon gs join taxon ts on ts.taxon_name = gs.taxon_name"
            + " where gs.geolocale_id = " + geolocaleId + " and ts.parent_taxon_name = " + genusSql + ") left_species)";
        // recorded first, as the species row (an exception stops the step: the row stays); a removal already the
        // newest record of this row is not written twice, and the row goes all the same
        ListRemovalLog.recordWhereOnce(connection, ListRemovalLog.GEOLOCALE, where, JOB, REASON);
        try (Statement stmt = connection.createStatement()) {
            return stmt.executeUpdate("delete l from geolocale_taxon l where " + where);
        }
    }

    /** The daily step. Returns a line for the log. */
    public static String remove(Connection connection) throws SQLException {
        // without the table of recognized names nothing is taken: the step would stop at its first row, day after
        // day, and with it the rest of set 2 (review of #575)
        // (looked for, not made: a CREATE here would commit the daily update's transaction; the site makes it at start-up)
        if (!s_tableKnown) {
            try (Statement s = connection.createStatement();
                 ResultSet r = s.executeQuery("select 1 from information_schema.tables where table_schema = database() and table_name = '" + TABLE + "'")) {
                if (r.next()) s_tableKnown = true;
            } catch (SQLException e) {
                s_log.warn("remove() the table " + TABLE + " e:" + e);
            }
        }
        if (!s_tableKnown) return "morphospeciesWithoutLocalSpecimen: skipped, the table " + TABLE + " is not there ";
        int places = take(connection, withoutLocalSpecimen(connection, "adm1"));
        places += take(connection, withoutLocalSpecimen(connection, "country"));
        int subregions = take(connection, aboveWithoutSupport(connection, "subregion", "('country')"));
        int regions = take(connection, aboveWithoutSupport(connection, "region", "('subregion', 'country')"));
        String line = "morphospeciesWithoutLocalSpecimen: " + places + " on countries and states, " + subregions + " on subregions, " + regions + " on regions ";
        if (places + subregions + regions > 0) s_log.info("remove() " + line);
        return line;
    }
}
