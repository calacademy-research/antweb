package org.calacademy.antweb.upload;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;

import org.calacademy.antweb.home.LicenseUpdateDb;

/**
 * The tables of SpellingHistory (db/upgrade/9.6.0/2026-12-24-antcat-spelling-history.sql is the record):
 *   antcat_spelling_history  one row per AntCat ID and change of name between two complete files; rows are only added
 *                            by the import, and a person's decision (yes, no) is written on a row;
 *   specimen_name_decision   a person's decision for one specimen under one uploaded name (homonyms, divided species:
 *                            "do not turn specimen-specific homonym decisions into unrestricted replacement rules",
 *                            24 Dec 2026). It holds while the specimen is uploaded under that name; another
 *                            identification by the curator is not touched.
 *   antcat_last_names        the species and subspecies names of the last complete AntCat file, by ID.
 *
 * Switch: spelling=off|report|apply in etc/name-update.properties, no line = off. Off reads nothing, creates no table
 * and writes nothing. report records the history and lists what would move on the Name updates page. apply moves.
 */
public class SpellingHistoryDb {

    private static final Log s_log = LogFactory.getLog(SpellingHistoryDb.class);

    public static final String HISTORY = "antcat_spelling_history";
    public static final String LAST_NAMES = "antcat_last_names";
    /** What a person decided for one specimen (a homonym, a divided species): never a rule for the name. */
    public static final String BY_SPECIMEN = "specimen_name_decision";

    private final Connection connection;

    public SpellingHistoryDb(Connection connection) {
        this.connection = connection;
    }

    // ---------------------------------------------------------------- the switch

    /** off, report or apply; anything else is off. */
    public static String mode(Properties p) {
        String v = p == null ? null : p.getProperty("spelling");
        if (v == null) return SpecimenNameUpdate.OFF;
        int hash = v.indexOf('#');
        v = (hash >= 0 ? v.substring(0, hash) : v).trim().toLowerCase();
        return SpecimenNameUpdate.REPORT.equals(v) || SpecimenNameUpdate.APPLY.equals(v) ? v : SpecimenNameUpdate.OFF;
    }

    public static String mode() { return mode(new File(SpecimenNameUpdate.CONFIG)); }

    static String mode(File file) {
        if (!file.isFile()) return SpecimenNameUpdate.OFF;
        Properties p = new Properties();
        try (InputStream in = new FileInputStream(file)) {
            p.load(in);
        } catch (IOException e) {
            s_log.error("mode() could not read " + file + " e:" + e);
            return SpecimenNameUpdate.OFF;
        }
        return mode(p);
    }

    // ---------------------------------------------------------------- the tables

    public static String[] createTables(String charset, String collation) {
        String defaults = "";
        if (charset != null && charset.matches("[a-z0-9_]+")) defaults += " DEFAULT CHARSET=" + charset;
        if (collation != null && collation.matches("[a-z0-9_]+")) defaults += " COLLATE=" + collation;
        return new String[] {
            "CREATE TABLE IF NOT EXISTS " + HISTORY + " ("
                + " id int NOT NULL AUTO_INCREMENT,"
                + " antcat_id int NOT NULL,"
                + " old_name varchar(128) NOT NULL,"
                + " new_name varchar(128) NOT NULL,"
                + " kind varchar(24) NOT NULL,"
                + " old_status varchar(40) NULL,"
                + " new_status varchar(40) NULL,"
                + " first_seen date NOT NULL,"
                + " recorded datetime NOT NULL,"
                + " decision varchar(3) NULL,"
                + " decided_by varchar(60) NULL,"
                + " decided_on date NULL,"
                + " note varchar(300) NULL,"
                + " PRIMARY KEY (id),"
                + " UNIQUE KEY one_change (antcat_id, old_name, new_name, first_seen),"
                + " KEY by_old_name (old_name)"
                + ") ENGINE=InnoDB" + defaults,
            "CREATE TABLE IF NOT EXISTS " + LAST_NAMES + " ("
                + " antcat_id int NOT NULL,"
                + " subfamily varchar(64) NOT NULL,"
                + " genus varchar(64) NOT NULL,"
                + " species varchar(64) NOT NULL,"
                + " subspecies varchar(64) NOT NULL,"
                + " status varchar(40) NOT NULL,"
                + " PRIMARY KEY (antcat_id)"
                + ") ENGINE=InnoDB" + defaults,
            "CREATE TABLE IF NOT EXISTS " + BY_SPECIMEN + " ("
                + " code varchar(128) NOT NULL,"
                + " old_name varchar(128) NOT NULL,"
                + " antcat_id int NOT NULL,"
                + " decided_by varchar(60) NULL,"
                + " decided_on date NULL,"
                + " note varchar(300) NULL,"
                + " PRIMARY KEY (code, old_name)"
                + ") ENGINE=InnoDB" + defaults
        };
    }

    /** Created only when missing: CREATE TABLE commits the caller's transaction. */
    public void ensureSchema() throws SQLException {
        if (tablesExist()) return;
        String charset = null;
        String collation = null;
        try (Statement stmt = connection.createStatement();
             ResultSet r = stmt.executeQuery("select character_set_name, collation_name from information_schema.columns"
                + " where table_schema = database() and table_name = 'taxon' and column_name = 'taxon_name'")) {
            if (r.next()) {
                charset = r.getString(1);
                collation = r.getString(2);
            }
        }
        try (Statement stmt = connection.createStatement()) {
            for (String sql : createTables(charset, collation)) stmt.executeUpdate(sql);
        }
    }

    public boolean tablesExist() throws SQLException {
        return LicenseUpdateDb.tableExists(connection, HISTORY) && LicenseUpdateDb.tableExists(connection, LAST_NAMES)
            && LicenseUpdateDb.tableExists(connection, BY_SPECIMEN);
    }

    // ---------------------------------------------------------------- reading

    /** The species and subspecies names of an AntCat file, by ID. */
    public static Map<Integer, SpellingHistory.Name> readFile(String fileLoc, String encoding) throws IOException {
        Map<Integer, SpellingHistory.Name> names = new HashMap<>();
        try (BufferedReader in = Files.newBufferedReader(Paths.get(fileLoc), Charset.forName(encoding))) {
            String line = in.readLine();
            if (line == null) return names;
            String[] head = line.toLowerCase().split("\t", -1);
            Map<String, Integer> at = new HashMap<>();
            for (int i = 0; i < head.length; i++) at.putIfAbsent(head[i].trim(), i);
            for (String c : new String[] {"antcat id", "subfamily", "genus", "species", "subspecies", "status"}) {
                if (!at.containsKey(c)) throw new IOException("the AntCat file has no column \"" + c + "\"");
            }
            int id = at.get("antcat id"), sf = at.get("subfamily"), g = at.get("genus"), sp = at.get("species"),
                ss = at.get("subspecies"), st = at.get("status");
            int last = Math.max(Math.max(Math.max(id, sf), Math.max(g, sp)), Math.max(ss, st));
            while ((line = in.readLine()) != null) {
                String[] p = line.split("\t", last + 2);
                if (p.length <= last || p[g].isBlank() || p[sp].isBlank() || !p[id].trim().matches("[0-9]{1,9}")) continue;
                int antcatId = Integer.parseInt(p[id].trim());
                names.put(antcatId, new SpellingHistory.Name(antcatId, p[sf], p[g], p[sp], p[ss], p[st]));
            }
        }
        return names;
    }

    /** The names of the last complete file. */
    public Map<Integer, SpellingHistory.Name> lastNames() throws SQLException {
        return names("select antcat_id, subfamily, genus, species, subspecies, status from " + LAST_NAMES + " where antcat_id > 0");
    }

    /** The AntCat names AntWeb holds now: what the first file is compared with. */
    Map<Integer, SpellingHistory.Name> namesOfTaxonTable() throws SQLException {
        return names("select antcat_id, subfamily, genus, species, subspecies, status from taxon"
            + " where antcat_id > 0 and antcat = 1 and taxarank in ('species', 'subspecies') and genus is not null and species is not null");
    }

    private Map<Integer, SpellingHistory.Name> names(String query) throws SQLException {
        Map<Integer, SpellingHistory.Name> names = new HashMap<>();
        try (Statement stmt = connection.createStatement(); ResultSet r = stmt.executeQuery(query)) {
            while (r.next()) names.put(r.getInt(1), new SpellingHistory.Name(r.getInt(1), r.getString(2), r.getString(3), r.getString(4), r.getString(5), r.getString(6)));
        }
        return names;
    }

    public List<SpellingHistory.Row> rows() throws SQLException {
        List<SpellingHistory.Row> rows = new ArrayList<>();
        try (Statement stmt = connection.createStatement(); ResultSet r = stmt.executeQuery("select antcat_id, old_name, new_name, old_status, new_status,"
                + " kind, first_seen, decision from " + HISTORY + " order by first_seen, id")) {
            while (r.next()) rows.add(new SpellingHistory.Row(r.getInt(1), r.getString(2), r.getString(3), r.getString(4), r.getString(5),
                SpellingHistory.Kind.of(r.getString(6)), r.getString(7), r.getString(8)));
        }
        return rows;
    }

    /** The history ready to answer; empty when the tables are not there. */
    public SpellingHistory.Index index() throws SQLException {
        if (!tablesExist()) return SpellingHistory.Index.EMPTY;
        List<SpellingHistory.Row> rows = rows();
        return rows.isEmpty() ? SpellingHistory.Index.EMPTY : new SpellingHistory.Index(rows, lastNames());
    }

    /**
     * Today's valid name of an old spelling ("Monomorium mictilis" -> monomorium mictile), or null when AntCat never
     * respelled this name or the change is held (the spelling stood for several taxa, or a person has not decided).
     * An address or a search with the old spelling opens today's page (D-675). The one row is asked for first: most
     * names nobody has are typing errors, and the whole history is not read for them.
     */
    public SpellingHistory.Name todaysName(String typed) throws SQLException {
        String old = typed == null ? "" : typed.trim().toLowerCase(java.util.Locale.ROOT).replaceAll("\\s+", " ");
        if (!old.matches("[a-z]+( [a-z-]+){1,2}") || !tablesExist()) return null;
        try (PreparedStatement stmt = connection.prepareStatement("select 1 from " + HISTORY + " where old_name = ? limit 1")) {
            stmt.setString(1, old);
            try (ResultSet r = stmt.executeQuery()) {
                if (!r.next()) return null;
            }
        }
        SpellingHistory.Answer answer = index().resolve(old);
        return answer == null || answer.held != null ? null : answer.target;
    }

    /** One specimen whose uploaded name a person placed: where it is filed and the AntCat ID it belongs under. */
    public static final class SpecimenDecision {
        public final String code, bioregion, uploaded, filed, oldName, note;
        public final int groupId, antcatId;
        SpecimenDecision(String code, int groupId, String bioregion, String uploaded, String filed, String oldName, int antcatId, String note) {
            this.code = code;
            this.groupId = groupId;
            this.bioregion = bioregion;
            this.uploaded = uploaded;
            this.filed = filed;
            this.oldName = oldName;
            this.antcatId = antcatId;
            this.note = note;
        }
    }

    /** The decided specimens that are in AntWeb; the caller checks that they are still uploaded under the decided name. */
    List<SpecimenDecision> specimenDecisions() throws SQLException {
        List<SpecimenDecision> list = new ArrayList<>();
        if (!tablesExist()) return list;
        try (Statement stmt = connection.createStatement(); ResultSet r = stmt.executeQuery("select s.code, s.access_group, s.bioregion,"
                + " coalesce(nullif(s.original_taxon_name, ''), s.taxon_name), s.taxon_name, d.old_name, d.antcat_id, d.note"
                + " from " + BY_SPECIMEN + " d join specimen s on s.code = d.code where s.taxon_name is not null order by s.access_group, s.code")) {
            while (r.next()) list.add(new SpecimenDecision(r.getString(1), r.getInt(2), r.getString(3), r.getString(4), r.getString(5), r.getString(6), r.getInt(7), r.getString(8)));
        }
        return list;
    }

    /** The answer for one uploaded specimen: a person's decision for this code and this name, or null. */
    SpellingHistory.Answer decidedFor(String code, String taxonName, SpellingHistory.Index index) throws SQLException {
        String name = code == null || index.isEmpty() ? null : index.withoutSubfamily(taxonName);
        if (name == null) return null;
        try (PreparedStatement stmt = connection.prepareStatement("select antcat_id, note from " + BY_SPECIMEN + " where code = ? and old_name = ?")) {
            stmt.setString(1, code);
            stmt.setString(2, name);
            try (ResultSet r = stmt.executeQuery()) {
                if (!r.next()) return null;
                SpellingHistory.Name now = index.valid(r.getInt(1));
                if (now == null) return null;
                SpellingHistory.Answer a = decided(name, now);
                a.row.note = r.getString(2) == null ? "" : r.getString(2);
                return a;
            }
        }
    }

    static SpellingHistory.Answer decided(String oldName, SpellingHistory.Name now) {
        return new SpellingHistory.Answer(now, new SpellingHistory.Row(now.antcatId, oldName, now.key(), null, now.status,
            SpellingHistory.Kind.OTHER, null, "yes"), null);
    }

    // ---------------------------------------------------------------- recording

    /**
     * Compares a new AntCat file with the last complete one and records the changes; called by the import before it
     * deletes last night's names. An incomplete file records nothing and stays out of antcat_last_names. Returns the
     * line for compute.log. A line starting "spelling history: nothing recorded" means the file was not used.
     */
    public String record(Map<Integer, SpellingHistory.Name> now, String fileDate) throws SQLException {
        ensureSchema();
        Map<Integer, SpellingHistory.Name> last = lastNames();
        boolean first = last.isEmpty();
        Map<Integer, SpellingHistory.Name> compare = first ? namesOfTaxonTable() : last;
        String why = SpellingHistory.incomplete(compare, now);
        if (why != null) return stopAndRemember("the AntCat file looks incomplete (" + why + ")");
        List<SpellingHistory.Row> rows = SpellingHistory.changes(compare, now, fileDate);
        why = SpellingHistory.unexpected(rows);
        if (why != null) return stopAndRemember("the AntCat file changed unexpectedly (" + why + ")");
        s_stopped = null;
        try (Statement stmt = connection.createStatement()) { stmt.executeUpdate("delete from " + LAST_NAMES + " where antcat_id = " + STOPPED_ROW); }
        int added = insert(rows);
        saveLastNames(last, now);
        clearCache();
        Map<SpellingHistory.Kind, Integer> kinds = new java.util.EnumMap<>(SpellingHistory.Kind.class);
        for (SpellingHistory.Row r : rows) kinds.merge(r.kind, 1, Integer::sum);
        StringBuilder line = new StringBuilder("spelling history: ").append(added).append(" changes of name recorded");
        for (Map.Entry<SpellingHistory.Kind, Integer> k : kinds.entrySet()) line.append(", ").append(k.getValue()).append(" ").append(k.getKey().code);
        return line.append(first ? " (first file: compared with the names AntWeb held)" : "").toString();
    }

    /**
     * Set when the last AntCat file could not be trusted: the nightly name update then leaves old spellings alone and
     * says why ("must cause the reconciliation to stop safely and report the problem", Brian Fisher, 2026-12-24).
     * Cleared by the next complete file.
     */
    private static volatile String s_stopped = null;

    public static String stopped() { return s_stopped; }

    /** Nothing is recorded, and old spellings stay where they are until a complete file comes. */
    public static String stop(String why) {
        s_stopped = why;
        return "spelling history: STOPPED, nothing recorded: " + why;
    }

    // A stop outlives a restart (every merge restarts AntWeb): one row of antcat_last_names with this number, no name.
    private static final int STOPPED_ROW = -1;

    /** stop(), kept in the database until a complete file is recorded. */
    String stopAndRemember(String why) throws SQLException {
        try (PreparedStatement stmt = connection.prepareStatement("replace into " + LAST_NAMES
                + " (antcat_id, subfamily, genus, species, subspecies, status) values (?, ?, ?, ?, '', 'stopped')")) {
            stmt.setInt(1, STOPPED_ROW);
            for (int i = 0; i < 3; i++) stmt.setString(2 + i, part(why, i));
            stmt.executeUpdate();
        }
        return stop(why);
    }

    // The reason in three columns of 60 characters, the rest cut off.
    private static String part(String why, int i) { return why.length() <= 60 * i ? "" : why.substring(60 * i, Math.min(why.length(), 60 * i + 60)); }

    /** Why the reconciliation is stopped, also when AntWeb was restarted since; null when it is not. */
    String stoppedNow() throws SQLException {
        if (s_stopped != null || !tablesExist()) return s_stopped;
        try (Statement stmt = connection.createStatement(); ResultSet r = stmt.executeQuery("select concat(subfamily, genus, species) from "
                + LAST_NAMES + " where antcat_id = " + STOPPED_ROW)) {
            if (r.next()) s_stopped = r.getString(1);
        }
        return s_stopped;
    }

    int insert(List<SpellingHistory.Row> rows) throws SQLException {
        int n = 0;
        try (PreparedStatement stmt = connection.prepareStatement("insert ignore into " + HISTORY
                + " (antcat_id, old_name, new_name, kind, old_status, new_status, first_seen, recorded) values (?, ?, ?, ?, ?, ?, ?, now())")) {
            for (SpellingHistory.Row r : rows) {
                stmt.setInt(1, r.antcatId);
                stmt.setString(2, r.oldName);
                stmt.setString(3, r.newName);
                stmt.setString(4, r.kind.code);
                stmt.setString(5, r.oldStatus);
                stmt.setString(6, r.newStatus);
                stmt.setString(7, r.firstSeen);
                n += stmt.executeUpdate();
            }
        }
        return n;
    }

    private void saveLastNames(Map<Integer, SpellingHistory.Name> last, Map<Integer, SpellingHistory.Name> now) throws SQLException {
        try (PreparedStatement gone = connection.prepareStatement("delete from " + LAST_NAMES + " where antcat_id = ?")) {
            int n = 0;
            for (Integer id : last.keySet()) if (!now.containsKey(id)) { gone.setInt(1, id); gone.addBatch(); n++; }
            if (n > 0) gone.executeBatch();
        }
        try (PreparedStatement stmt = connection.prepareStatement("replace into " + LAST_NAMES
                + " (antcat_id, subfamily, genus, species, subspecies, status) values (?, ?, ?, ?, ?, ?)")) {
            int n = 0;
            for (SpellingHistory.Name name : now.values()) {
                SpellingHistory.Name old = last.get(name.antcatId);
                if (old != null && old.sameAs(name)) continue;
                stmt.setInt(1, name.antcatId);
                stmt.setString(2, name.subfamily);
                stmt.setString(3, name.genus);
                stmt.setString(4, name.species);
                stmt.setString(5, name.subspecies);
                stmt.setString(6, name.status);
                stmt.addBatch();
                if (++n % 1000 == 0) stmt.executeBatch();
            }
            stmt.executeBatch();
        }
    }

    // ---------------------------------------------------------------- for the specimen upload

    private static volatile SpellingHistory.Index s_index;
    private static volatile long s_indexUntil = 0;

    static void clearCache() { s_indexUntil = 0; }

    // The codes with a decision, read with the index: an upload asks the table only for these.
    private static volatile java.util.Set<String> s_decidedCodes = java.util.Set.of();

    static boolean hasDecision(String code) { return code != null && s_decidedCodes.contains(code.toLowerCase(java.util.Locale.ROOT)); }

    /** Stores one decision during an upload (the author and year of the file), without reading the history again. */
    void decide(String code, String oldName, int antcatId, String who, String note) throws SQLException {
        try (PreparedStatement stmt = connection.prepareStatement("replace into " + BY_SPECIMEN
                + " (code, old_name, antcat_id, decided_by, decided_on, note) values (?, ?, ?, ?, current_date, ?)")) {
            stmt.setString(1, code);
            stmt.setString(2, oldName);
            stmt.setInt(3, antcatId);
            stmt.setString(4, who == null ? null : who.substring(0, Math.min(60, who.length())));
            stmt.setString(5, note);
            stmt.executeUpdate();
        }
        java.util.Set<String> codes = s_decidedCodes;
        if (!codes.contains(code.toLowerCase(java.util.Locale.ROOT))) {
            codes = java.util.concurrent.ConcurrentHashMap.newKeySet();
            codes.addAll(s_decidedCodes);
            codes.add(code.toLowerCase(java.util.Locale.ROOT));
            s_decidedCodes = codes;
        }
    }

    /** Deletes the row of a choice taken back; a choice that stands is never deleted here. */
    void forgetTakenBack(String code, String oldName) throws SQLException {
        try (PreparedStatement stmt = connection.prepareStatement("delete from " + BY_SPECIMEN + " where code = ? and old_name = ? and antcat_id = 0")) {
            stmt.setString(1, code);
            stmt.setString(2, oldName);
            stmt.executeUpdate();
        }
    }

    private java.util.Set<String> decidedCodes() throws SQLException {
        java.util.Set<String> codes = java.util.concurrent.ConcurrentHashMap.newKeySet();
        try (Statement stmt = connection.createStatement(); ResultSet r = stmt.executeQuery("select distinct code from " + BY_SPECIMEN + " where antcat_id > 0")) {
            while (r.next()) codes.add(r.getString(1).toLowerCase(java.util.Locale.ROOT));
        }
        return codes;
    }

    /**
     * The history for an upload: only with spelling=apply, otherwise empty. Asked for every line of a file, so kept
     * for five minutes. A history that cannot be read leaves the upload as it is without it, and so does an import that
     * stopped (stopped()): the daily update files those lines when the next complete AntCat file is in.
     */
    static synchronized SpellingHistory.Index forUpload(Connection connection) {
        if (stopped() != null) return SpellingHistory.Index.EMPTY;
        if (s_index != null && System.currentTimeMillis() < s_indexUntil) return s_index;
        SpellingHistory.Index index = SpellingHistory.Index.EMPTY;
        try {
            if (SpecimenNameUpdate.APPLY.equals(mode())) {
                SpellingHistoryDb db = new SpellingHistoryDb(connection);
                index = db.stoppedNow() != null ? SpellingHistory.Index.EMPTY : db.index();
                s_decidedCodes = index.isEmpty() ? java.util.Set.of() : db.decidedCodes();
            }
        } catch (SQLException e) {
            s_log.error("forUpload() the spelling history was not read: " + e);
        }
        s_index = index;
        s_indexUntil = System.currentTimeMillis() + 5 * 60 * 1000;
        return index;
    }
}
