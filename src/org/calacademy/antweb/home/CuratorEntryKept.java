package org.calacademy.antweb.home;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;

/**
 * A curator's entry on the list of a place is kept beside stronger evidence (Brian Fisher, 30 and 31 Dec 2026, D-754:
 * "should not invalidate independent evidence").
 *
 * geolocale_taxon has one row for a name on a place's list, with one source. When a specimen or AntCat gives the name
 * too, the row's source becomes "specimen" or "antcat" (Source.aTrumpsB), and those rows are deleted and rebuilt by
 * every daily update. So a curator's entry of a valid species was gone with the specimen: the specimen is red-flagged
 * or renamed, the row is not rebuilt, and nothing says a curator had entered the name.
 *
 * Table geolocale_taxon_kept (geolocale_id, taxon_name, source): the curator's source of a row at the moment another
 * source replaced it (keep, called by GeolocaleTaxonDb where it changes a source). The daily update, after it has
 * deleted the rows from specimens and before it adds them again, puts back every kept entry whose row is gone
 * (GeolocaleTaxonDb.restoreKeptCuratorEntries). A curator who removes the name removes the kept entry too (forget).
 * A name that becomes a synonym takes its kept entry along to the valid name (followNames).
 * What a list shows does not change while the specimen is there: the row still says "specimen".
 *
 * Only a curator's own entry is kept (curator, speciesList, speciesListTool, speciesListUpload), not a row that a
 * place below passed up ("proxy...").
 *
 * The table is created when the site starts (LoginMgr), never inside the daily update's transaction; the record of
 * the change is db/upgrade/9.6.0/2026-12-31-geolocale-taxon-kept.sql. Docs: docs/data-model.md.
 */
public final class CuratorEntryKept {

    private static final Log s_log = LogFactory.getLog(CuratorEntryKept.class);

    public static final String TABLE = "geolocale_taxon_kept";

    private CuratorEntryKept() {
    }

    /** A curator's own entry: not a row passed up from a place below, not a specimen, AntCat or literature row. */
    public static boolean isCuratorsOwn(String source) {
        return "curator".equals(source) || "speciesList".equals(source) || "speciesListTool".equals(source)
            || "speciesListUpload".equals(source);
    }

    static boolean tableExists(Connection connection) throws SQLException {
        try (Statement s = connection.createStatement();
             ResultSet r = s.executeQuery("select 1 from information_schema.tables where table_schema = database() and table_name = '" + TABLE + "'")) {
            return r.next();
        }
    }

    /** Creates the table only when it is missing (a CREATE commits an open transaction). */
    public static void ensureSchema(Connection connection) throws SQLException {
        if (tableExists(connection)) return;
        // taxon_name as in table taxon (character set and collation), so the joins need no conversion (ListRemovalLog)
        String charset = null;
        String collation = null;
        try (Statement s = connection.createStatement();
             ResultSet r = s.executeQuery("select character_set_name, collation_name from information_schema.columns"
                 + " where table_schema = database() and table_name = 'taxon' and column_name = 'taxon_name'")) {
            if (r.next()) {
                charset = r.getString(1);
                collation = r.getString(2);
            }
        }
        boolean named = charset != null && collation != null && charset.matches("[A-Za-z0-9_]+") && collation.matches("[A-Za-z0-9_]+");
        String nameType = "varchar(128)" + (named ? " character set " + charset + " collate " + collation : "");
        try (Statement s = connection.createStatement()) {
            s.executeUpdate("create table if not exists " + TABLE + " (geolocale_id int not null, taxon_name " + nameType + " not null,"
                + " source varchar(30) not null, created timestamp not null default current_timestamp,"
                + " primary key (geolocale_id, taxon_name)) engine=InnoDB");
        }
    }

    /**
     * Called before the source of a row changes from oldSource to newSource. Keeps the curator's entry; an entry
     * already kept stays as it is. A missing table (before the first start with this code) is logged and nothing is
     * kept; every other failure is passed on, as a deadlock or a lock timeout has undone the caller's transaction.
     */
    public static void keep(Connection connection, int geolocaleId, String taxonName, String oldSource, String newSource)
            throws SQLException {
        if (!isCuratorsOwn(oldSource) || isCuratorsOwn(newSource) || taxonName == null) return;
        try (PreparedStatement stmt = connection.prepareStatement("insert ignore into " + TABLE
                + " (geolocale_id, taxon_name, source) values (?, ?, ?)")) {
            stmt.setInt(1, geolocaleId);
            stmt.setString(2, taxonName);
            stmt.setString(3, oldSource);
            stmt.executeUpdate();
        } catch (SQLException e) {
            if (!tableMissing(e)) throw e;
            s_log.warn("keep() not kept, no table yet. geolocaleId:" + geolocaleId + " taxonName:" + taxonName);
        }
    }

    /** The curator removed the name from the place's list: nothing is put back later. */
    public static void forget(Connection connection, int geolocaleId, String taxonName) throws SQLException {
        if (taxonName == null) return;
        try (PreparedStatement stmt = connection.prepareStatement("delete from " + TABLE + " where geolocale_id = ? and taxon_name = ?")) {
            stmt.setInt(1, geolocaleId);
            stmt.setString(2, taxonName);
            stmt.executeUpdate();
        } catch (SQLException e) {
            if (!tableMissing(e)) throw e;
        }
    }

    /**
     * The kept entries of names that are now a synonym go on under the current valid name, as the rows of the lists do
     * (GeolocaleTaxonDb.updateTaxonNames, which calls this; same condition). A kept entry the valid name already has in
     * that place stays as it is. An entry whose valid name AntWeb does not have stays under the old name, so nothing is
     * lost. Returns the number of entries moved.
     */
    public static int followNames(Connection connection) throws SQLException {
        String renamed = " from " + TABLE + " k join taxon t on t.taxon_name = k.taxon_name"
            + " join taxon v on v.taxon_name = t.current_valid_name"
            + " where t.status != 'valid' and t.current_valid_name != t.taxon_name";
        try (Statement s = connection.createStatement()) {
            s.executeUpdate("insert ignore into " + TABLE + " (geolocale_id, taxon_name, source, created)"
                + " select k.geolocale_id, v.taxon_name, k.source, k.created" + renamed);
            int moved = s.executeUpdate("delete k" + renamed);
            if (moved > 0) s_log.info("followNames() moved to the current valid name:" + moved);
            return moved;
        } catch (SQLException e) {
            if (!tableMissing(e)) throw e;
            s_log.warn("followNames() no table yet");
            return 0;
        }
    }

    /** One kept entry whose row is gone from the place's list. */
    public static final class Entry {
        public final int geolocaleId;
        public final String taxonName;
        public final String source;

        Entry(int geolocaleId, String taxonName, String source) {
            this.geolocaleId = geolocaleId;
            this.taxonName = taxonName;
            this.source = source;
        }
    }

    /** MySQL 1146: the table does not exist (the site has not started with this code yet). */
    static boolean tableMissing(SQLException e) {
        return e.getErrorCode() == 1146;
    }

    /**
     * The kept entries whose row is not on the place's list now, for a name that is still a name of its own in AntWeb
     * (not a synonym: the daily update moves the list row of a synonym to its valid name, and a synonym is never
     * listed) and that is not in dispute there. Empty when the table is missing; every other failure is passed on.
     */
    public static List<Entry> missing(Connection connection) throws SQLException {
        List<Entry> entries = new ArrayList<>();
        try (Statement s = connection.createStatement();
             ResultSet r = s.executeQuery("select k.geolocale_id, k.taxon_name, k.source from " + TABLE + " k"
                 + " join taxon t on t.taxon_name = k.taxon_name"
                 + " left join geolocale_taxon gt on gt.geolocale_id = k.geolocale_id and gt.taxon_name = k.taxon_name"
                 + " left join geolocale_taxon_dispute d on d.geolocale_id = k.geolocale_id and d.taxon_name = k.taxon_name"
                 + " where gt.taxon_name is null and d.taxon_name is null"
                 + " and (t.current_valid_name is null or t.current_valid_name = '' or t.current_valid_name = t.taxon_name)"
                 + " order by k.geolocale_id, k.taxon_name")) {
            while (r.next()) entries.add(new Entry(r.getInt(1), r.getString(2), r.getString(3)));
        } catch (SQLException e) {
            if (!tableMissing(e)) throw e;
            s_log.warn("missing() no table yet");
        }
        return entries;
    }
}
