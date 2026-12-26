package org.calacademy.antweb.upload;

import org.calacademy.antweb.util.LogMgr;

import java.sql.*;
import java.util.*;

/**
 * Lists under a name AntCat respelled (Brian Fisher, 2026-12-24: "Historical spelling reconciliation must also cover
 * taxon lists that have no associated specimens ... Its original source and curator decisions must be preserved").
 * The entries of country, state, bioregion, museum and project lists, and the names curators removed from a list, follow
 * the same rules as the specimens (SpellingHistory.Index): only a documented respelling or an approved name, only to a
 * name valid today; a homonym decided for single specimens moves no list. An entry keeps its source. When the list has
 * today's spelling already the two become one, and a source given by a person or a publication wins over "specimen".
 * A name a curator removed from the place is not put back: the entry stays, and is counted.
 * Called by SpecimenNameUpdate.run after the specimens; the counts follow in sets 2 to 5. Moves are in taxonSet.log.
 * Test: SpellingHistoryListsDbTest. Docs: docs/flows/antcat-to-antweb.md ("Old spellings").
 */
final class SpellingHistoryLists {

    static final class Result {
        int moved, keptOut;
    }

    /** table, key column, has a source, the table of the names curators removed (or null), more conditions. */
    private static final String[][] LISTS = {
        {"geolocale_taxon", "geolocale_id", "source", "geolocale_taxon_dispute", ""},
        {"bioregion_taxon", "bioregion_name", "source", null, ""},
        {"museum_taxon", "code", null, null, ""},
        // every AntCat name as it is, and every name with specimens: rebuilt, not edited
        {"proj_taxon", "project_name", "source", "proj_taxon_dispute", " and l.project_name not in ('worldants', 'allantwebants')"}};

    static Result follow(Connection connection, SpellingHistory.Index index, boolean apply) throws SQLException {
        Result result = new Result();
        Set<String> valid = new HashSet<>();
        for (String[] list : LISTS) {
            // the removals first: a removal under the old spelling then keeps out today's
            if (list[3] != null) {
                for (String[] row : rows(connection, list[3], list[1], null, "", index, valid)) {
                    if (!apply) continue;
                    if (exists(connection, list[3], list[1], row[0], row[3])) delete(connection, list[3], list[1], row);
                    else rename(connection, list[3], list[1], row);
                    log(list[3], row, "removal by a curator");
                }
            }
            for (String[] row : rows(connection, list[0], list[1], list[2], list[4], index, valid)) {
                if (list[3] != null && (exists(connection, list[3], list[1], row[0], row[3]))) {
                    result.keptOut++;
                    continue;
                }
                result.moved++;
                if (!apply) continue;
                if (exists(connection, list[0], list[1], row[0], row[3])) {
                    if (list[2] != null && !fromSpecimens(row[2])) keepSource(connection, list[0], list[1], row);
                    delete(connection, list[0], list[1], row);
                } else {
                    rename(connection, list[0], list[1], row);
                }
                log(list[0], row, "source " + row[2]);
            }
        }
        return result;
    }

    /** {key, old name, source, today's name} of the entries whose name AntWeb does not recognize and AntCat respelled. */
    private static List<String[]> rows(Connection connection, String table, String key, String source, String more,
            SpellingHistory.Index index, Set<String> valid) throws SQLException {
        List<String[]> found = new ArrayList<>();
        String query = "select l." + key + ", l.taxon_name, " + (source == null ? "null" : "l." + source) + " from " + table + " l"
            + " left join taxon t on t.taxon_name = l.taxon_name where (t.taxon_name is null or t.status = 'unrecognized')" + more;
        try (Statement stmt = connection.createStatement(); ResultSet r = stmt.executeQuery(query)) {
            while (r.next()) {
                SpellingHistory.Answer a = index.resolveTaxonName(r.getString(2));
                if (a == null || a.held != null || a.target == null) continue;
                found.add(new String[] {r.getString(1), r.getString(2), r.getString(3), a.target.taxonName()});
            }
        }
        for (Iterator<String[]> i = found.iterator(); i.hasNext();) if (!isValid(connection, i.next()[3], valid)) i.remove();
        return found;
    }

    private static boolean isValid(Connection connection, String name, Set<String> valid) throws SQLException {
        if (valid.contains(name)) return true;
        try (PreparedStatement stmt = connection.prepareStatement("select 1 from taxon where taxon_name = ? and status = 'valid'")) {
            stmt.setString(1, name);
            try (ResultSet r = stmt.executeQuery()) {
                if (!r.next()) return false;
            }
        }
        valid.add(name);
        return true;
    }

    private static boolean fromSpecimens(String source) {
        return source == null || source.isEmpty() || source.startsWith("specimen") || source.startsWith("proxy");
    }

    private static boolean exists(Connection connection, String table, String key, String place, String name) throws SQLException {
        try (PreparedStatement stmt = connection.prepareStatement("select 1 from " + table + " where " + key + " = ? and taxon_name = ?")) {
            stmt.setString(1, place);
            stmt.setString(2, name);
            try (ResultSet r = stmt.executeQuery()) { return r.next(); }
        }
    }

    private static void keepSource(Connection connection, String table, String key, String[] row) throws SQLException {
        try (PreparedStatement stmt = connection.prepareStatement("update " + table + " set source = ? where " + key + " = ? and taxon_name = ?"
                + " and (source is null or source = '' or source like 'specimen%' or source like 'proxy%')")) {
            stmt.setString(1, row[2]);
            stmt.setString(2, row[0]);
            stmt.setString(3, row[3]);
            stmt.executeUpdate();
        }
    }

    private static void rename(Connection connection, String table, String key, String[] row) throws SQLException {
        try (PreparedStatement stmt = connection.prepareStatement("update " + table + " set taxon_name = ? where " + key + " = ? and taxon_name = ?")) {
            stmt.setString(1, row[3]);
            stmt.setString(2, row[0]);
            stmt.setString(3, row[1]);
            stmt.executeUpdate();
        }
    }

    private static void delete(Connection connection, String table, String key, String[] row) throws SQLException {
        try (PreparedStatement stmt = connection.prepareStatement("delete from " + table + " where " + key + " = ? and taxon_name = ?")) {
            stmt.setString(1, row[0]);
            stmt.setString(2, row[1]);
            stmt.executeUpdate();
        }
    }

    private static void log(String table, String[] row, String what) {
        LogMgr.appendLog("taxonSet.log", "AntCat respelled: " + table + " " + row[0] + ": " + row[1] + " -> " + row[3] + " (" + what + ")", true);
    }

    private SpellingHistoryLists() { }
}
