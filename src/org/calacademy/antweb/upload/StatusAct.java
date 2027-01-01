package org.calacademy.antweb.upload;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.LinkedHashMap;
import java.util.Map;

import org.calacademy.antweb.util.HtmlSanitizer;

/**
 * The published treatment that supports a name's current taxonomic status (D-766; Brian Fisher, 30 Dec 2026; a visitor could not find who made Iridomyrmex bicknelli
 * formosae a synonym of I. anceps: the paper stood only inside the collapsed history). AntCat's export says it in one
 * finished phrase, its column "status act html", with links to the reference and to the PDF:
 *
 *   "Synonym of Iridomyrmex anceps (Roger, 1863) in Heterick &amp; Shattuck, 2011: 40 PDF"
 *
 * Where AntCat has such a phrase, the note at the top of the page of the old name says it in place of AntWeb's own
 * sentence (TaxonPages.nameNoteHtml), and a type specimen of that name shows it under its type status. Where the cell is
 * empty AntCat has no clear act: nothing extra is shown, and AntWeb never works an act out from the history text.
 *
 * Kept in the table status_act, one row for each filled cell, rewritten whole by every import of AntCat's names
 * (SpeciesListUpload) that read one. No specimen, taxon, image or place record is touched.
 */
public class StatusAct {

    public static final String TABLE = "status_act";
    /** The header of the export's column, as SpeciesListUpload keeps a column that is no column of table taxon. */
    public static final String COLUMN = "status act html";
    /** A phrase names at most two papers. Far longer text is no phrase: left out, never cut (it is HTML). */
    static final int MAX_LENGTH = 8000;

    /** The cell as it may be shown: safe markup only, without a full stop at its end; "" when it says nothing. */
    public static String clean(String cell) {
        if (cell == null || cell.isBlank() || cell.length() > MAX_LENGTH) return "";
        String html = HtmlSanitizer.sanitize(cell.strip());
        html = html == null ? "" : html.strip();
        while (html.endsWith(".")) html = html.substring(0, html.length() - 1).strip();
        return html.replaceAll("<[^>]*>", "").replace("&nbsp;", " ").isBlank() ? "" : html;
    }

    /** The line under the type status of a type specimen; "" without a phrase. */
    public static String typeLineHtml(String actHtml) {
        String act = clean(actHtml);
        return act.isEmpty() ? "" : "<p id=\"type_status_act\" class=\"type_badge\">" + act + ".</p>";
    }

    // ------------------------------------------------------------------------------------------------ the import

    /** Gathers the filled cells of one import; nothing is written until store. */
    public static class Collector {
        private final Map<Integer, String> acts = new LinkedHashMap<>();

        public void add(int antcatId, String cell) {
            String act = clean(cell);
            if (antcatId > 0 && !act.isEmpty()) acts.put(antcatId, act);
        }

        public int size() { return acts.size(); }

        /**
         * Rewrites the table with the phrases gathered. hasColumn: the export had the column. An export without it
         * empties the table: phrases of an earlier day must not contradict today's status. An export with the column
         * and no phrase at all (a partial file) leaves the table as it is. Returns a line for the log.
         */
        public String store(Connection connection, boolean hasColumn) throws SQLException {
            if (hasColumn && acts.isEmpty()) return "status acts: none read, table left as it is";
            ensureSchema(connection);
            // All or nothing, as ReplacedHomonyms: a savepoint in the import's transaction, else one of its own.
            boolean autoCommit = connection.getAutoCommit();
            java.sql.Savepoint savepoint = null;
            if (autoCommit) connection.setAutoCommit(false); else savepoint = connection.setSavepoint("status_act");
            try {
                write(connection);
                if (autoCommit) connection.commit();
                return hasColumn ? "status acts: " + acts.size() + " stored" : "status acts: the export has no such column, table emptied";
            } catch (SQLException e) {
                if (autoCommit) connection.rollback(); else connection.rollback(savepoint);
                throw e;
            } finally {
                if (autoCommit) connection.setAutoCommit(true);
            }
        }

        private void write(Connection connection) throws SQLException {
            try (Statement s = connection.createStatement()) {
                s.executeUpdate("delete from " + TABLE);
            }
            try (PreparedStatement stmt = connection.prepareStatement("insert into " + TABLE + " (antcat_id, act_html) values (?, ?)")) {
                int n = 0;
                for (Map.Entry<Integer, String> act : acts.entrySet()) {
                    stmt.setInt(1, act.getKey());
                    stmt.setString(2, act.getValue());
                    stmt.addBatch();
                    if (++n % 1000 == 0) stmt.executeBatch();
                }
                if (n % 1000 != 0) stmt.executeBatch();
            }
        }
    }

    /**
     * Creates the table only when it is missing: a CREATE commits an open transaction, and the import runs in one. So
     * LoginMgr calls it when the site starts; the call in store is only for a start that could not create it.
     */
    public static void ensureSchema(Connection connection) throws SQLException {
        try (Statement s = connection.createStatement();
             ResultSet r = s.executeQuery("select 1 from information_schema.tables where table_schema = database() and table_name = '" + TABLE + "'")) {
            if (r.next()) return;
        }
        try (Statement s = connection.createStatement()) {
            s.executeUpdate("create table if not exists " + TABLE + " (antcat_id int not null, act_html text not null,"
                + " primary key (antcat_id)) engine=InnoDB default charset=utf8mb4");
        }
    }

    // ------------------------------------------------------------------------------------------------ the pages

    /** The phrase of a name by its AntCat id; "" when there is none, and before the first import with the column. */
    public static String of(Connection connection, int antcatId) {
        if (connection == null || antcatId <= 0) return "";
        try (PreparedStatement stmt = connection.prepareStatement("select act_html from " + TABLE + " where antcat_id = ?")) {
            stmt.setInt(1, antcatId);
            try (ResultSet r = stmt.executeQuery()) { return r.next() ? clean(r.getString(1)) : ""; }
        } catch (SQLException e) {
            return "";   // no table yet: the page says what it said before. Never an error page.
        }
    }
}
