package org.calacademy.antweb.upload;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.calacademy.antweb.Status;
import org.calacademy.antweb.Taxon;
import org.calacademy.antweb.util.AntwebProps;
import org.calacademy.antweb.util.Html;

/**
 * The curator says which species a shared name means (Brian Fisher, 25 Dec 2026, D-693: "we need a mechanisms in the
 * specimen report for the uploader to choose which homonym it refers to if they author and date are not provided").
 *
 * A name of two or more AntCat taxa is held (SharedNameReport). An author and year in the file decide by themselves
 * (byAuthor). Without them the curator chooses on nameUpdates.do?choose=(name): for all specimens the group uploaded
 * under the name, or for ticked ones. A choice is one row a specimen in specimen_name_decision (SpellingHistoryDb),
 * with who and when. It holds while the specimen is uploaded under that name, at later uploads too, and follows the
 * AntCat number of the chosen species. The next upload or daily update files the specimen; nothing is moved here.
 * "Not sure" takes a choice back: the row then says 0, and the daily update files the specimen under the uploaded name.
 * No choice is a rule for the name: another specimen of that name is asked about again.
 * Tests: SharedNameChoicesTest, SharedNameChoicesDbTest.
 */
public final class SharedNameChoices {

    /** The antcat_id of a choice taken back: file it under the uploaded name again. */
    public static final int TAKEN_BACK = 0;

    /** One species a shared name can mean. */
    public static final class Choice {
        /** AntCat's number of the valid species today. */
        public final int antcatId;
        /** Its name: Cryptopone sauteri. */
        public final String validName;
        /** The AntCat taxa of the shared name that stand for it: "Wheeler, 1906". */
        public final List<String> authors = new ArrayList<>();
        public Choice(int antcatId, String validName) {
            this.antcatId = antcatId;
            this.validName = validName;
        }
    }

    /** One specimen the group uploaded under the name. */
    public static final class Row {
        public String code, filed, country, adm1, determinedBy, decidedBy, decidedOn;
        /** The choice made for it, or null. */
        public Integer antcatId;
    }

    private final Connection connection;

    public SharedNameChoices(Connection connection) {
        this.connection = connection;
    }

    // ---------------------------------------------------------------- the author and year of the file

    private static final Pattern YEAR = Pattern.compile("\\b(1[789]\\d\\d|20\\d\\d)[a-z]?\\b");

    /** "(Forel, 1912)", "Forel 1912b" and "Forel, in Emery, 1912" give "forel 1912": first surname and year; or null. */
    public static String authorKey(String authorDate) {
        if (authorDate == null) return null;
        Matcher year = YEAR.matcher(authorDate);
        String y = null;
        int at = -1;
        while (year.find()) { y = year.group(1); if (at < 0) at = year.start(); }
        if (y == null || at < 1) return null;
        String names = java.text.Normalizer.normalize(authorDate.substring(0, at), java.text.Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        String first = names.replaceAll("[()\\[\\]]", " ").trim().split("\\s*(?:,|&|;|\\bet\\b|\\band\\b|\\bin\\b)\\s*")[0];
        first = first.replaceAll("\\b\\p{L}\\.", " ").replaceAll("[^\\p{L}\\s-]", " ").trim().replaceAll("\\s+", " ");   // initials: "W.M. Wheeler"
        return first.isEmpty() ? null : first.toLowerCase(Locale.ROOT) + " " + y;
    }

    /** The one valid name the author and year of the file point to, or null: none, or still two of them. */
    public static String byAuthor(List<SharedNames.AntcatTaxon> taxa, String authorDate) {
        String key = authorKey(authorDate);
        if (key == null || taxa == null) return null;
        Set<String> found = new HashSet<>();
        for (SharedNames.AntcatTaxon t : taxa) if (key.equals(authorKey(t.authorDate))) found.add(t.validName == null ? "" : t.validName);
        return found.size() == 1 && !found.contains("") ? found.iterator().next() : null;
    }

    /**
     * An uploaded line with an author and year whose name is shared: when they point to one valid species, that is
     * stored as the choice for this specimen (over an older one: the file is the newer word). Anything else does nothing.
     */
    void fromFile(String code, String taxonName, String authorYear, SharedNames shared) throws SQLException {
        if (code == null || taxonName == null || authorYear == null || authorYear.isEmpty() || shared == null) return;
        List<String> candidates = shared.candidatesOf(Taxon.getPrettyTaxonName(taxonName));
        if (candidates == null || candidates.size() < 2 || !ready()) return;
        String valid = byAuthor(shared.taxaOf(Taxon.getPrettyTaxonName(taxonName)), authorYear);
        int id = valid == null ? 0 : validId(valid);
        if (id <= 0) return;
        Integer had = decided(code, key(taxonName));
        if (valid.equalsIgnoreCase(Taxon.getPrettyTaxonName(taxonName))) {
            // the valid species of exactly this name: the ordinary rule files it there; only an older other choice goes
            if (had != null && had > 0 && had != id) new SpellingHistoryDb(connection).decide(code, key(taxonName), id, "upload file", "author and year in the file: " + cut(authorYear, 200));
            return;
        }
        if (had == null || had != id) new SpellingHistoryDb(connection).decide(code, key(taxonName), id, "upload file", "author and year in the file: " + cut(authorYear, 200));
    }

    private Integer decided(String code, String oldName) throws SQLException {
        try (PreparedStatement stmt = connection.prepareStatement("select antcat_id from " + SpellingHistoryDb.BY_SPECIMEN + " where code = ? and old_name = ?")) {
            stmt.setString(1, code);
            stmt.setString(2, oldName);
            try (ResultSet r = stmt.executeQuery()) {
                return r.next() ? (Integer) r.getInt(1) : null;
            }
        }
    }

    private static String cut(String s, int n) { return s.length() <= n ? s : s.substring(0, n); }

    /** The link of the upload report and of nameUpdates.do to the choice, or "" where choices are not followed yet. */
    public static String linkHtml(String taxonName, int groupId) {
        if (!SpecimenNameUpdate.APPLY.equals(SpellingHistoryDb.mode())) return "";
        return " <a class=\"shared-name-choose\" href=\"" + Html.escAttr(AntwebProps.getDomainApp() + "/nameUpdates.do?choose=" + Html.url(taxonName)
            + (groupId > 0 ? "&groupId=" + groupId : "")) + "\">Choose which species is meant</a>";
    }

    // ---------------------------------------------------------------- the choices of a name

    /** The species a shared name can mean, in AntCat's order; empty when the name is not shared. */
    public List<Choice> choices(SharedNames shared, String taxonName) throws SQLException {
        List<SharedNames.AntcatTaxon> taxa = shared == null || taxonName == null ? null : shared.taxaOf(Taxon.getPrettyTaxonName(taxonName));
        Map<String, Choice> byName = new LinkedHashMap<>();
        if (taxa != null) for (SharedNames.AntcatTaxon t : taxa) {
            if (t.validName == null) continue;
            Choice c = byName.get(t.validName);
            if (c == null) {
                int id = validId(t.validName);
                if (id <= 0) continue;   // not a valid species in AntWeb: nothing can be filed there
                byName.put(t.validName, c = new Choice(id, t.validName));
            }
            if (!t.authorDate.isEmpty() && !c.authors.contains(t.authorDate)) c.authors.add(t.authorDate);
        }
        return new ArrayList<>(byName.values());
    }

    /** AntCat's number of a valid species of AntWeb, or 0: also when two of them have the name. */
    int validId(String displayName) throws SQLException {
        String[] w = displayName.toLowerCase(Locale.ROOT).trim().split("\\s+");
        if (w.length < 2 || w.length > 3) return 0;
        try (PreparedStatement stmt = connection.prepareStatement("select antcat_id from taxon where genus = ? and species = ? and coalesce(subspecies, '') = ?"
                + " and status = '" + Status.VALID + "' and antcat_id > 0")) {
            stmt.setString(1, w[0]);
            stmt.setString(2, w[1]);
            stmt.setString(3, w.length == 3 ? w[2] : "");
            try (ResultSet r = stmt.executeQuery()) {
                if (!r.next()) return 0;
                int id = r.getInt(1);
                return r.next() ? 0 : id;
            }
        }
    }

    // ---------------------------------------------------------------- the specimens and their choices



    /** The key a decision is stored under ("pachycondyla sauteri"): the name in small letters without its subfamily. */
    static String key(String taxonName) {
        return Taxon.getPrettyTaxonName(taxonName).toLowerCase(Locale.ROOT).trim();
    }

    /** The specimens the group uploaded under the name, with the choice made for each. */
    public List<Row> rows(int groupId, String taxonName) throws SQLException {
        List<Row> rows = new ArrayList<>();
        try (PreparedStatement stmt = connection.prepareStatement("select s.code, s.taxon_name, s.country, s.adm1, s.determinedby, d.antcat_id, d.decided_by, d.decided_on"
                + " from specimen s left join " + SpellingHistoryDb.BY_SPECIMEN + " d on d.code = s.code and d.old_name = ?"
                + " where s.access_group = ? and (s.original_taxon_name = ? or (s.taxon_name = ? and coalesce(s.original_taxon_name, '') = '')) order by s.code")) {
            stmt.setString(1, key(taxonName));
            stmt.setInt(2, groupId);
            stmt.setString(3, taxonName);
            stmt.setString(4, taxonName);
            try (ResultSet r = stmt.executeQuery()) {
                while (r.next()) {
                    Row row = new Row();
                    row.code = r.getString(1);
                    row.filed = r.getString(2);
                    row.country = r.getString(3);
                    row.adm1 = r.getString(4);
                    row.determinedBy = r.getString(5);
                    int id = r.getInt(6);
                    row.antcatId = r.wasNull() || id == TAKEN_BACK ? null : (Integer) id;
                    row.decidedBy = r.getString(7);
                    row.decidedOn = r.getString(8);
                    rows.add(row);
                }
            }
        }
        return rows;
    }

    /**
     * Stores a choice for specimens of the group; returns how many. codes: the ticked ones, null for all of the name.
     * antcatId: one of choices(), or TAKEN_BACK. A code that is not the group's, or not uploaded under the name, is
     * left out; an antcatId that is not one of the name's species changes nothing.
     */
    public int save(int groupId, SharedNames shared, String taxonName, Collection<String> codes, int antcatId, String who) throws SQLException {
        boolean known = antcatId == TAKEN_BACK;
        for (Choice c : choices(shared, taxonName)) if (c.antcatId == antcatId) known = true;
        if (!known) return 0;
        Set<String> ticked = codes == null ? null : new HashSet<>();
        if (codes != null) for (String c : codes) if (c != null) ticked.add(c.trim().toLowerCase(Locale.ROOT));
        int n = 0;
        try (PreparedStatement stmt = connection.prepareStatement("replace into " + SpellingHistoryDb.BY_SPECIMEN
                + " (code, old_name, antcat_id, decided_by, decided_on, note) values (?, ?, ?, ?, current_date, ?)")) {
            for (Row row : rows(groupId, taxonName)) {
                if (ticked != null && !ticked.contains(row.code.toLowerCase(Locale.ROOT))) continue;
                if (antcatId == TAKEN_BACK && row.antcatId == null) continue;   // nothing to take back
                stmt.setString(1, row.code);
                stmt.setString(2, key(taxonName));
                stmt.setInt(3, antcatId);
                stmt.setString(4, who == null ? null : who.substring(0, Math.min(60, who.length())));
                stmt.setString(5, antcatId == TAKEN_BACK ? "taken back by the curator" : "chosen by the curator among the species of a shared name (D-693)");
                stmt.addBatch();
                n++;
            }
            if (n > 0) stmt.executeBatch();
        }
        if (n > 0) SpellingHistoryDb.clearCache();
        return n;
    }

    /** True where choices are followed: etc/name-update.properties has spelling=apply, and the table is there. */
    public boolean ready() throws SQLException {
        return SpecimenNameUpdate.APPLY.equals(SpellingHistoryDb.mode()) && new SpellingHistoryDb(connection).tablesExist();
    }
}
