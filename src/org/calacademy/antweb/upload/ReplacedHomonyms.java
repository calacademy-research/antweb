package org.calacademy.antweb.upload;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

import org.calacademy.antweb.util.Html;

/**
 * Names that replaced a homonym (Brian Fisher, 30 Dec 2026; a user's report: Anoplolepis gracilipes shows no "Status as
 * species" references between 1893 and 1995). In those years the species was called Anoplolepis longipes (Jerdon,
 * 1851), a junior homonym that Bolton replaced with gracilipes in 1995. AntCat keeps the references of those years on
 * the record of the homonym, and AntWeb has no page for a homonym unless a living name shares its spelling. So the page
 * of the current name says where that history is:
 *
 *   "For the history of this species under the replaced name Anoplolepis longipes (Jerdon, 1851), see AntCat"
 *
 * and a search for the homonym answers "X is a homonym, replaced by Y" instead of "AntWeb has no taxon named X".
 *
 * From AntCat's export, once a day with the import of the names (SpeciesListUpload): the rows of status homonym, whose
 * column "homonym replaced by" names the current name ("Formicinae Anoplolepis gracilipes", never with a subgenus).
 * Kept in the table replaced_homonym, rewritten whole by every import that read at least one such row. No specimen,
 * taxon, image or place record is touched.
 *
 * Pure parts (the rule, the names, the sentences) have no database: ReplacedHomonymsTest.
 */
public class ReplacedHomonyms {

    public static final String TABLE = "replaced_homonym";
    /** The header of the export's column, as SpeciesListUpload keeps a column that is no column of table taxon. */
    public static final String COLUMN = "homonym replaced by";

    /** One homonym and the name that replaced it. */
    public static class Row {
        public int antcatId;            // of the homonym: https://www.antcat.org/catalog/<id>
        public String name;             // "Anoplolepis longipes"
        public String authorDate;       // "(Jerdon, 1851)", plain text
        public String currentTaxonName; // AntWeb's key of the current name: "formicinaeanoplolepis gracilipes"
        public String currentName;      // "Anoplolepis gracilipes"
        public boolean hasHistory;      // the homonym has a status history of its own (hasStatusHistory)
    }

    // ------------------------------------------------------------------------------------------------ pure

    private static final Pattern TAGS = Pattern.compile("<[^>]*>");
    private static final Pattern STATUS_WORDS =
        Pattern.compile("Status as species|Status as subspecies|Subspecies of|Senior synonym of|Material referred");

    /**
     * The homonym was in use as a name: its taxonomic history (AntCat's text, HTML) has a line about its status besides
     * "Junior ... homonym of" and "Replacement name". Only then does AntCat's record of the homonym hold references the
     * page of the current name lacks (30 Dec 2026: 255 of the 374 species-group homonyms, checked against AntCat's own
     * list of homonyms with citations).
     */
    public static boolean hasStatusHistory(String historyHtml) {
        if (historyHtml == null || historyHtml.isEmpty()) return false;
        return STATUS_WORDS.matcher(TAGS.matcher(historyHtml).replaceAll(" ").replaceAll("\\s+", " ")).find();
    }

    /**
     * AntWeb's key of the name in the export's column: "Formicinae Anoplolepis gracilipes" is
     * "formicinaeanoplolepis gracilipes"; null when the cell does not hold a subfamily, a genus and a species.
     */
    public static String currentTaxonName(String cell) {
        if (cell == null) return null;
        String[] words = cell.trim().split("\\s+");
        if (words.length < 3 || words.length > 4) return null;
        for (String word : words) if (!word.matches("[A-Za-z][A-Za-z_-]*")) return null;
        StringBuilder key = new StringBuilder(words[0].toLowerCase()).append(words[1].toLowerCase());
        for (int i = 2; i < words.length; i++) key.append(' ').append(words[i].toLowerCase());
        return key.toString();
    }

    /** "Anoplolepis gracilipes" from the export's cell "Formicinae Anoplolepis gracilipes"; null as currentTaxonName. */
    public static String currentName(String cell) {
        if (currentTaxonName(cell) == null) return null;
        String[] words = cell.trim().split("\\s+");
        return displayName(words[1], words[2], words.length > 3 ? words[3] : null);
    }

    /**
     * The link to the page of the current name on AntWeb ("Anoplolepis gracilipes"), HTML; null without a name.
     * domainApp: the site's address (AntwebProps.getDomainApp()).
     */
    public static String currentLink(String domainApp, String currentName) {
        if (currentName == null) return null;
        String[] words = currentName.trim().split("\\s+");
        if (words.length < 2 || words.length > 3) return null;
        for (String word : words) if (!word.matches("[A-Za-z][A-Za-z_-]*")) return null;
        String href = (domainApp == null ? "" : domainApp) + "/description.do?genus=" + words[0].toLowerCase() + "&species=" + words[1]
            + (words.length == 3 ? "&subspecies=" + words[2] + "&rank=subspecies" : "&rank=species");
        return "<a href=\"" + Html.esc(href) + "\"><i>" + Html.esc(currentName.trim()) + "</i></a>";
    }

    /** "Anoplolepis longipes" from the genus, species and subspecies of the homonym's row; null without genus or species. */
    public static String displayName(String genus, String species, String subspecies) {
        if (genus == null || genus.trim().isEmpty() || species == null || species.trim().isEmpty()) return null;
        String g = genus.trim().toLowerCase();
        String name = Character.toUpperCase(g.charAt(0)) + g.substring(1) + " " + species.trim().toLowerCase();
        if (subspecies != null && !subspecies.trim().isEmpty()) name += " " + subspecies.trim().toLowerCase();
        return name;
    }

    /** The author and year as plain text: the export's cell can hold markup. */
    public static String plain(String authorDate) {
        if (authorDate == null) return "";
        return TAGS.matcher(authorDate).replaceAll("").replace("&amp;", "&").replace("&#39;", "'").replace("&quot;", "\"").trim();
    }

    public static String antcatUrl(int antcatId) {
        return "https://www.antcat.org/catalog/" + antcatId;
    }

    private static String named(Row row) {
        String author = row.authorDate == null || row.authorDate.isEmpty() ? "" : " " + Html.esc(row.authorDate);
        return "<i>" + Html.esc(row.name) + "</i>" + author;
    }

    /**
     * The line under the taxonomic history of the current name, one sentence for each homonym it replaced that has a
     * history of its own; "" when there is none. subspecies: the current name is a subspecies.
     */
    public static String lineHtml(List<Row> rows, boolean subspecies) {
        StringBuilder html = new StringBuilder();
        for (Row row : rows) {
            if (!row.hasHistory || row.antcatId <= 0 || row.name == null) continue;
            html.append("<p class=\"replaced_homonym\">For the history of this ").append(subspecies ? "subspecies" : "species")
                .append(" under the replaced name ").append(named(row)).append(", see <a href=\"").append(antcatUrl(row.antcatId))
                .append("\" target=\"_blank\" rel=\"noopener\">AntCat</a>.</p>");
        }
        return html.length() == 0 ? "" : "<div id=\"replaced_homonyms\">" + html + "</div>";
    }

    /**
     * For a name AntWeb has no page for: "X (author) is a homonym, replaced by Y." with the link to Y (currentLink: the
     * finished link, HTML; null when AntWeb has no page for the current name: then Y is plain text) and to the homonym in AntCat.
     */
    public static String notFoundHtml(Row row, String currentLink) {
        if (row == null || row.name == null) return "";
        String html = named(row) + " is a homonym";
        // The current name is said also when AntWeb has no page for it (D-NAM-11): then as text, without a link.
        if (currentLink != null) html += ", replaced by " + currentLink;
        else if (row.currentName != null && !row.currentName.trim().isEmpty()) html += ", replaced by <i>" + Html.esc(row.currentName.trim()) + "</i>";
        html += ".";
        if (row.antcatId > 0) {
            html += " Its history is in <a href=\"" + antcatUrl(row.antcatId) + "\" target=\"_blank\" rel=\"noopener\">AntCat</a>.";
        }
        // A span, not a paragraph: the not-found page puts its sentence inside a paragraph of its own.
        return "<span class=\"replaced_homonym\" style=\"display:block\">" + html + "</span>";
    }

    // ------------------------------------------------------------------------------------------------ the import

    /** Gathers the homonym rows of one import; nothing is written until store. */
    public static class Collector {
        private final List<Row> rows = new ArrayList<>();

        /** One row of status homonym; a row without a readable current name or without a species is left out. */
        public void add(int antcatId, String genus, String species, String subspecies, String authorDate, String replacedByCell,
                        String historyHtml) {
            String current = currentTaxonName(replacedByCell);
            String name = displayName(genus, species, subspecies);
            // A subspecies-rank row without a species reaches here with "(genus)" as its species: no name to show.
            if (species == null || !species.trim().matches("[A-Za-z][A-Za-z_-]*")) return;
            if (antcatId <= 0 || current == null || name == null) return;
            Row row = new Row();
            row.antcatId = antcatId;
            row.name = name;
            row.authorDate = plain(authorDate);
            row.currentTaxonName = current;
            row.currentName = currentName(replacedByCell);
            row.hasHistory = hasStatusHistory(historyHtml);
            rows.add(row);
        }

        public int size() { return rows.size(); }

        /**
         * Rewrites the table with the rows gathered. An import that read no such row (an older export without the
         * column, a partial file) leaves the table as it is. Returns a line for the log.
         */
        public String store(Connection connection) throws SQLException {
            if (rows.isEmpty()) return "replaced homonyms: none read, table left as it is";
            boolean inTransaction = !connection.getAutoCommit();
            // A CREATE TABLE commits the open transaction: inside the import's transaction a missing table is not
            // created (the site creates it at its next start); the rows are stored by the import after that.
            if (inTransaction && !tableExists(connection)) return "replaced homonyms: table " + TABLE + " is missing, nothing stored (it is created when the site starts)";
            ensureSchema(connection);
            // All or nothing: a failed insert must not leave the table empty (every page would lose its line until the
            // next import). Inside the import's transaction: a savepoint; with autocommit: a transaction of its own.
            boolean autoCommit = connection.getAutoCommit();
            java.sql.Savepoint savepoint = null;
            if (autoCommit) connection.setAutoCommit(false); else savepoint = connection.setSavepoint("replaced_homonym");
            try {
                int history = write(connection);
                if (autoCommit) connection.commit(); else connection.releaseSavepoint(savepoint);
                return "replaced homonyms: " + rows.size() + " stored, " + history + " with a status history of their own";
            } catch (SQLException | RuntimeException e) {
                if (autoCommit) connection.rollback(); else connection.rollback(savepoint);
                throw e;
            } finally {
                if (autoCommit) connection.setAutoCommit(true);
            }
        }

        private int write(Connection connection) throws SQLException {
            try (Statement s = connection.createStatement()) {
                s.executeUpdate("delete from " + TABLE);
            }
            int history = 0;
            try (PreparedStatement stmt = connection.prepareStatement("insert into " + TABLE
                    + " (antcat_id, name, author_date, current_taxon_name, current_name, has_history) values (?, ?, ?, ?, ?, ?)"
                    + " on duplicate key update name = values(name), author_date = values(author_date),"
                    + " current_taxon_name = values(current_taxon_name), current_name = values(current_name),"
                    + " has_history = values(has_history)")) {
                for (Row row : rows) {
                    stmt.setInt(1, row.antcatId);
                    stmt.setString(2, cut(row.name, 128));
                    stmt.setString(3, cut(row.authorDate, 100));
                    stmt.setString(4, cut(row.currentTaxonName, 128));
                    stmt.setString(5, cut(row.currentName, 128));
                    stmt.setInt(6, row.hasHistory ? 1 : 0);
                    stmt.addBatch();
                    if (row.hasHistory) history++;
                }
                stmt.executeBatch();
            }
            return history;
        }
    }

    private static String cut(String text, int max) {
        return text == null ? "" : text.length() <= max ? text : text.substring(0, max);
    }

    static boolean tableExists(Connection connection) throws SQLException {
        try (Statement s = connection.createStatement();
             ResultSet r = s.executeQuery("select 1 from information_schema.tables where table_schema = database() and table_name = '" + TABLE + "'")) {
            return r.next();
        }
    }

    /**
     * Creates the table only when it is missing: a CREATE commits an open transaction, and the import runs in one. So
     * LoginMgr calls it when the site starts; store creates it only outside a transaction.
     */
    public static void ensureSchema(Connection connection) throws SQLException {
        if (tableExists(connection)) return;
        try (Statement s = connection.createStatement()) {
            s.executeUpdate("create table if not exists " + TABLE + " (antcat_id int not null, name varchar(128) not null,"
                + " author_date varchar(100) not null default '', current_taxon_name varchar(128) not null,"
                + " current_name varchar(128) not null default '',"
                + " has_history tinyint not null default 0, primary key (antcat_id), key rh_current (current_taxon_name),"
                + " key rh_name (name)) engine=InnoDB default charset=utf8mb4");
        }
    }

    // ------------------------------------------------------------------------------------------------ the pages

    private static List<Row> read(Connection connection, String where, String value) {
        List<Row> rows = new ArrayList<>();
        if (connection == null || value == null || value.isEmpty()) return rows;
        try (PreparedStatement stmt = connection.prepareStatement(
                "select antcat_id, name, author_date, current_taxon_name, has_history, current_name from " + TABLE + " where " + where
                + " order by name, antcat_id")) {
            stmt.setString(1, value);
            try (ResultSet r = stmt.executeQuery()) {
                while (r.next()) {
                    Row row = new Row();
                    row.antcatId = r.getInt(1);
                    row.name = r.getString(2);
                    row.authorDate = r.getString(3);
                    row.currentTaxonName = r.getString(4);
                    row.hasHistory = r.getInt(5) == 1;
                    row.currentName = r.getString(6);
                    rows.add(row);
                }
            }
        } catch (SQLException e) {
            // No table yet (before the first import with the column): the page shows no line. Never an error page.
            return new ArrayList<>();
        }
        return rows;
    }

    /** The homonyms the name replaced (AntWeb's key of the current name). Empty without the table. */
    public static List<Row> replacedBy(Connection connection, String currentTaxonName) {
        return read(connection, "current_taxon_name = ?", currentTaxonName);
    }

    /** AntWeb has a page for the current name: a valid name in table taxon. False without a connection. */
    public static boolean hasPage(Connection connection, String currentTaxonName) {
        if (connection == null || currentTaxonName == null) return false;
        try (PreparedStatement stmt = connection.prepareStatement("select 1 from taxon where taxon_name = ? and status = 'valid'")) {
            stmt.setString(1, currentTaxonName);
            try (ResultSet r = stmt.executeQuery()) { return r.next(); }
        } catch (SQLException e) {
            return false;
        }
    }

    /** The homonyms of this spelling ("Anoplolepis longipes", any case). Empty without the table. */
    public static List<Row> named(Connection connection, String name) {
        return read(connection, "name = ?", name == null ? null : name.trim().replaceAll("\\s+", " "));
    }
}
