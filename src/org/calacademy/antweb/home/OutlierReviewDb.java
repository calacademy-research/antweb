package org.calacademy.antweb.home;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

/**
 * The data of the curators' page "Possible distribution outliers" (possibleOutliers.do, curate/OutlierReviewAction;
 * Brian Fisher, proposal of 2026-12-11, https://claude.ai/artifact/W3xNigJ7QtYHFFfwE1NQ4F): the proposed outliers
 * (table distribution_outlier, OutlierDb) with the curators' answers (distribution_outlier_answer, OutlierAnswerDb),
 * one row for a species at a place, the farthest first.
 *
 * The shown limit. Brian, 2026-12-17: "start with the extreme and over time work through them and lower the limit as
 * we work down the list". A far record nearer than SHOWN_KM (1,000 km) to the species' other records is not listed and
 * not counted here (heldBack says how many places wait below the limit). The species' only specimen of a bioregion
 * is always listed. Lower SHOWN_KM as the list is worked down.
 *
 * The filter (Filter): the upload group (a curator's own, always), open / answered / all (open: no answer, or "not
 * sure"), the bioregion and country of the record, the bioregion that holds most of the species' specimens
 * (MAIN_SQL: one grouped query over the species that have outlier rows), subfamily and genus (taxon), a project (the
 * species is on the project's list, proj_taxon: a project is a list of names, not of specimens), one species, and a
 * minimum distance. Every value is a statement parameter; the action keeps a value only when options() holds it.
 *
 * "Wrong identification or place" (flagWrong): besides the answer, the specimens of that species at that place that
 * are in distribution_outlier are red-flagged (specimen.flag = 'red', the reason in specimen.issue as ISSUE's text
 * with who and when), so they leave searches, counts and maps like every red-flagged specimen. A curator flags the
 * specimens of the curator's own group; an administrator those of every group. The flag does NOT survive an upload:
 * a group's upload deletes the group's specimens and inserts them anew (SpecimenUploadDb.dropSpecimens,
 * AntwebUpload.saveSpecimen), with the flag only the upload's own checks set; for CAS that is every daily update
 * (the TaxonWorks upload). The answer row stays, so a later change can set the flag again at the end of an upload
 * (for each answer "wrong": the group's specimens of that species whose place key is the answer's). Nothing here
 * takes a red flag away: after a changed answer the specimens stay red-flagged until the next upload.
 *
 * Reads create no table: while the answer table is missing every proposal is open. Docs: docs/data-model.md.
 * Tests: test/.../home/OutlierReviewDbTest.java.
 */
public class OutlierReviewDb {

    /** A far record is listed from this distance to the species' other records on (km). Lowered as the list is worked down. */
    public static final int SHOWN_KM = 1000;

    public static final String OPEN = "open";
    public static final String ANSWERED = "answered";
    public static final String ALL = "all";

    /** The reason written to specimen.issue for "wrong", before who and when. */
    public static final String ISSUE = "Distribution outlier: wrong identification or place";
    /** specimen.issue is varchar(128). */
    public static final int ISSUE_MAX = 128;

    private static final String O = OutlierDb.TABLE;
    private static final String A = OutlierAnswerDb.TABLE;

    /** Within the shown limit (alias o). */
    static final String SHOWN = "(o.reason <> 'far' or o.km >= " + SHOWN_KM + ")";
    private static final String IS_OPEN = "(a.answer is null or a.answer = '" + OutlierAnswerDb.UNSURE + "')";

    /**
     * The bioregion that holds most of a species' specimens (not red-flagged; of two with as many, the first by
     * name), for the species that have outlier rows: one grouped query.
     */
    static final String MAIN_SQL = "select taxon_name, bioregion from (select s.taxon_name, s.bioregion,"
        + " row_number() over (partition by s.taxon_name order by count(*) desc, s.bioregion) rn from specimen s"
        + " where s.taxon_name in (select taxon_name from " + O + ") and s.bioregion is not null and s.bioregion <> ''"
        + " and " + SpecimenDb.notRedFlagged("s") + " group by s.taxon_name, s.bioregion) x where rn = 1";

    private final Connection connection;

    public OutlierReviewDb(Connection connection) {
        this.connection = connection;
    }

    /** What is listed. A null text value: no filter on it. */
    public static final class Filter {
        /** The upload group; 0: every group (administrators). */
        public int groupId;
        public String show = OPEN;
        public String bioregion, mainBioregion, country, subfamily, genus, project, taxonName;
        /** The least distance in km; SHOWN_KM: the shown limit alone (the only-in-bioregion places are listed too). */
        public int minKm = SHOWN_KM;

        public Filter copy() {
            Filter f = new Filter();
            f.groupId = groupId; f.show = show; f.bioregion = bioregion; f.mainBioregion = mainBioregion; f.country = country;
            f.subfamily = subfamily; f.genus = genus; f.project = project; f.taxonName = taxonName; f.minKm = minKm;
            return f;
        }
    }

    /** One species at one place, with its specimens (those of the filter's group) and the last answer. */
    public static final class Row {
        public String taxonName, place, reason, nearestCode, country, bioregion;
        public Integer km;
        public Double lat, lon;
        public final List<String> codes = new ArrayList<>();
        public final TreeSet<Integer> groups = new TreeSet<>();
        /** The last answer, or null; with its note, who and when. */
        public String answer, note;
        public int answerLoginId;
        public Timestamp answered;

        /** No answer, or "not sure". */
        public boolean isOpen() {
            return answer == null || OutlierAnswerDb.UNSURE.equals(answer);
        }
    }

    public static final class Counts {
        public int places, specimens;
    }

    /** The values a filter may take: those the listed rows hold. */
    public static final class Options {
        public final List<String> bioregions = new ArrayList<>(), mainBioregions = new ArrayList<>(), countries = new ArrayList<>(),
            subfamilies = new ArrayList<>(), genera = new ArrayList<>(), projects = new ArrayList<>();
    }

    private boolean answers() throws SQLException {
        return LicenseUpdateDb.tableExists(connection, A);
    }

    /** The outliers were counted on this server (the table exists, with the place columns of 2026-12-17). Reads only. */
    public boolean ready() throws SQLException {
        if (!LicenseUpdateDb.tableExists(connection, O)) return false;
        try (Statement stmt = connection.createStatement(); ResultSet r = stmt.executeQuery("select count(*) from information_schema.columns"
                + " where table_schema = database() and table_name = '" + O + "' and column_name = 'place'")) {
            return r.next() && r.getInt(1) > 0;
        }
    }

    private static String fromAnswers(boolean answers) {
        return " from " + O + " o" + (answers ? " left join " + A + " a on a.taxon_name = o.taxon_name and a.place = o.place" : "");
    }

    /** " from ... where ..." of the filter; the values go to params in the order of their marks. */
    private static String from(Filter f, boolean answers, List<Object> params) {
        StringBuilder b = new StringBuilder(fromAnswers(answers));
        if (f.subfamily != null || f.genus != null) b.append(" join taxon t on t.taxon_name = o.taxon_name");
        if (f.mainBioregion != null) b.append(" join (").append(MAIN_SQL).append(") m on m.taxon_name = o.taxon_name");
        b.append(" where ").append(SHOWN);
        if (OPEN.equals(f.show)) { if (answers) b.append(" and ").append(IS_OPEN); }
        else if (ANSWERED.equals(f.show)) b.append(answers ? " and not " + IS_OPEN : " and 1 = 0");
        if (f.groupId > 0) { b.append(" and o.group_id = ?"); params.add(f.groupId); }
        if (f.minKm > SHOWN_KM) { b.append(" and o.km >= ?"); params.add(f.minKm); }
        if (f.bioregion != null) { b.append(" and o.bioregion = ?"); params.add(f.bioregion); }
        if (f.country != null) { b.append(" and o.country = ?"); params.add(f.country); }
        if (f.taxonName != null) { b.append(" and o.taxon_name = ?"); params.add(f.taxonName); }
        if (f.subfamily != null) { b.append(" and t.subfamily = ?"); params.add(f.subfamily); }
        if (f.genus != null) { b.append(" and t.genus = ?"); params.add(f.genus); }
        if (f.mainBioregion != null) { b.append(" and m.bioregion = ?"); params.add(f.mainBioregion); }
        if (f.project != null) {
            b.append(" and exists (select 1 from proj_taxon pt where pt.project_name = ? and pt.taxon_name = o.taxon_name)");
            params.add(f.project);
        }
        return b.toString();
    }

    private static void set(PreparedStatement stmt, List<Object> params) throws SQLException {
        int i = 1;
        for (Object p : params) {
            if (p instanceof Integer) stmt.setInt(i++, (Integer) p); else stmt.setString(i++, (String) p);
        }
    }

    private static Double number(ResultSet r, int column) throws SQLException {
        double d = r.getDouble(column);
        return r.wasNull() ? null : Double.valueOf(d);
    }

    /**
     * The places of the filter: the farthest first (a place without a distance last), then by species and place.
     * @param limit at most this many places; 0: every place
     */
    public List<Row> rows(Filter f, int limit) throws SQLException {
        Map<String, Row> rows = new LinkedHashMap<>();
        if (!ready()) return new ArrayList<>();
        boolean answers = answers();
        List<Object> params = new ArrayList<>();
        String sql = "select o.taxon_name, o.place, o.reason, o.km, o.nearest_code, o.latitude, o.longitude, o.country, o.bioregion,"
            + " o.group_id, o.code, " + (answers ? "a.answer, a.note, a.login_id, a.answered" : "null, null, 0, null")
            + from(f, answers, params) + " order by (o.km is null), o.km desc, o.taxon_name, o.place, o.code";
        try (PreparedStatement stmt = connection.prepareStatement(sql)) {
            set(stmt, params);
            try (ResultSet r = stmt.executeQuery()) {
                while (r.next()) {
                    String key = r.getString(1) + "\n" + r.getString(2);
                    Row row = rows.get(key);
                    if (row == null) {
                        if (limit > 0 && rows.size() >= limit) break;
                        row = new Row();
                        row.taxonName = r.getString(1);
                        row.place = r.getString(2);
                        row.reason = r.getString(3);
                        int km = r.getInt(4);
                        row.km = r.wasNull() ? null : Integer.valueOf(km);
                        row.nearestCode = r.getString(5);
                        row.lat = number(r, 6);
                        row.lon = number(r, 7);
                        row.country = r.getString(8);
                        row.bioregion = r.getString(9);
                        row.answer = r.getString(12);
                        row.note = r.getString(13);
                        row.answerLoginId = r.getInt(14);
                        row.answered = r.getTimestamp(15);
                        rows.put(key, row);
                    }
                    row.groups.add(r.getInt(10));
                    row.codes.add(r.getString(11));
                }
            }
        }
        return new ArrayList<>(rows.values());
    }

    /** How many places and specimens the filter holds. */
    public Counts counts(Filter f) throws SQLException {
        Counts c = new Counts();
        if (!ready()) return c;
        boolean answers = answers();
        List<Object> params = new ArrayList<>();
        try (PreparedStatement stmt = connection.prepareStatement(
                "select count(distinct o.taxon_name, o.place), count(*)" + from(f, answers, params))) {
            set(stmt, params);
            try (ResultSet r = stmt.executeQuery()) {
                if (r.next()) { c.places = r.getInt(1); c.specimens = r.getInt(2); }
            }
        }
        return c;
    }

    /** Open places of far records below the shown limit, of a group (0: every group): held back for later. */
    public int heldBack(int groupId) throws SQLException {
        if (!ready()) return 0;
        boolean answers = answers();
        try (PreparedStatement stmt = connection.prepareStatement("select count(distinct o.taxon_name, o.place)" + fromAnswers(answers)
                + " where o.reason = 'far' and o.km < " + SHOWN_KM + (answers ? " and " + IS_OPEN : "") + (groupId > 0 ? " and o.group_id = ?" : ""))) {
            if (groupId > 0) stmt.setInt(1, groupId);
            try (ResultSet r = stmt.executeQuery()) {
                return r.next() ? r.getInt(1) : 0;
            }
        }
    }

    /** Open places within the shown limit by upload group, the group with most first (administrators). */
    public Map<Integer, Integer> openByGroup() throws SQLException {
        Map<Integer, Integer> open = new LinkedHashMap<>();
        if (!ready()) return open;
        boolean answers = answers();
        try (Statement stmt = connection.createStatement(); ResultSet r = stmt.executeQuery(
                "select o.group_id, count(distinct o.taxon_name, o.place) n" + fromAnswers(answers) + " where " + SHOWN
                + (answers ? " and " + IS_OPEN : "") + " group by o.group_id order by n desc, o.group_id")) {
            while (r.next()) open.put(r.getInt(1), r.getInt(2));
        }
        return open;
    }

    /** The bioregion holding most specimens of each species that has outlier rows (MAIN_SQL), by taxon_name. */
    public Map<String, String> mainBioregions() throws SQLException {
        Map<String, String> main = new LinkedHashMap<>();
        if (!ready()) return main;
        try (Statement stmt = connection.createStatement(); ResultSet r = stmt.executeQuery(MAIN_SQL)) {
            while (r.next()) main.put(r.getString(1), r.getString(2));
        }
        return main;
    }

    private void distinct(String sql, int groupId, List<String> into) throws SQLException {
        try (PreparedStatement stmt = connection.prepareStatement(sql)) {
            if (groupId > 0) stmt.setInt(1, groupId);
            try (ResultSet r = stmt.executeQuery()) {
                while (r.next()) {
                    String v = r.getString(1);
                    if (v != null && !v.isEmpty()) into.add(v);
                }
            }
        }
    }

    /**
     * The values the filters offer: those of the rows within the shown limit, of the group (0: every group).
     * @param mainBioregions mainBioregions(), read once for the request
     */
    public Options options(int groupId, Map<String, String> mainBioregions) throws SQLException {
        Options o = new Options();
        if (!ready()) return o;
        String where = " where " + SHOWN + (groupId > 0 ? " and o.group_id = ?" : "");
        distinct("select distinct o.bioregion v from " + O + " o" + where + " order by v", groupId, o.bioregions);
        distinct("select distinct o.country v from " + O + " o" + where + " order by v", groupId, o.countries);
        distinct("select distinct t.subfamily v from " + O + " o join taxon t on t.taxon_name = o.taxon_name" + where + " order by v", groupId, o.subfamilies);
        distinct("select distinct t.genus v from " + O + " o join taxon t on t.taxon_name = o.taxon_name" + where + " order by v", groupId, o.genera);
        distinct("select distinct pt.project_name v from " + O + " o join proj_taxon pt on pt.taxon_name = o.taxon_name"
            + " join project p on p.project_name = pt.project_name and p.is_live = 1" + where + " order by v", groupId, o.projects);
        o.mainBioregions.addAll(new TreeSet<>(mainBioregions.values()));
        return o;
    }

    /** Is the species an outlier at the place, for the group (0: any group)? What an answer is checked against. */
    public boolean isListed(String taxonName, String place, int groupId) throws SQLException {
        if (taxonName == null || place == null || !ready()) return false;
        try (PreparedStatement stmt = connection.prepareStatement("select 1 from " + O + " where taxon_name = ? and place = ?"
                + (groupId > 0 ? " and group_id = ?" : "") + " limit 1")) {
            stmt.setString(1, taxonName);
            stmt.setString(2, place);
            if (groupId > 0) stmt.setInt(3, groupId);
            try (ResultSet r = stmt.executeQuery()) {
                return r.next();
            }
        }
    }

    /** Has any row this species (the species filter is checked against it)? */
    public boolean hasSpecies(String taxonName) throws SQLException {
        if (taxonName == null || !ready()) return false;
        try (PreparedStatement stmt = connection.prepareStatement("select 1 from " + O + " where taxon_name = ? limit 1")) {
            stmt.setString(1, taxonName);
            try (ResultSet r = stmt.executeQuery()) {
                return r.next();
            }
        }
    }

    /**
     * The reason stored in specimen.issue: ISSUE, then who and when, "(answered by Ana, 2026-12-17)". At most
     * ISSUE_MAX characters (the name is cut). The specimen page prints the reason as it is stored (flagInclude.jsp),
     * so the characters of HTML are left out of the name.
     */
    public static String issue(String loginName, Date when) {
        String name = loginName == null ? "" : loginName.replaceAll("[<>&\"'\\p{Cntrl}]", "").trim();
        String tail = ", " + new SimpleDateFormat("yyyy-MM-dd").format(when == null ? new Date() : when) + ")";
        String head = ISSUE + " (answered by ";
        int room = ISSUE_MAX - head.length() - tail.length();
        if (name.length() > room) {
            int end = room;
            if (end > 0 && Character.isHighSurrogate(name.charAt(end - 1))) end--;
            name = name.substring(0, end);
        }
        return head + name + tail;
    }

    /**
     * "Wrong identification or place": red-flags the specimens of the species at the place that are in
     * distribution_outlier, of the group (0: every group), with the reason. A specimen filed under another name
     * since the count, or red-flagged already (its own reason stays), is left alone. Returns how many were flagged.
     */
    public int flagWrong(String taxonName, String place, int groupId, String issue) throws SQLException {
        if (taxonName == null || place == null || !ready()) return 0;
        List<String> codes = new ArrayList<>();
        try (PreparedStatement stmt = connection.prepareStatement("select code from " + O + " where taxon_name = ? and place = ?"
                + (groupId > 0 ? " and group_id = ?" : "") + " order by code")) {
            stmt.setString(1, taxonName);
            stmt.setString(2, place);
            if (groupId > 0) stmt.setInt(3, groupId);
            try (ResultSet r = stmt.executeQuery()) {
                while (r.next()) codes.add(r.getString(1));
            }
        }
        int flagged = 0;
        // by code, one statement each: no join between tables whose text columns may differ in collation
        try (PreparedStatement stmt = connection.prepareStatement("update specimen set flag = 'red', issue = ?"
                + " where code = ? and taxon_name = ? and (flag is null or flag <> 'red')")) {
            for (String code : codes) {
                stmt.setString(1, issue);
                stmt.setString(2, code);
                stmt.setString(3, taxonName);
                flagged += stmt.executeUpdate();
            }
        }
        return flagged;
    }

    /** What answer() did. */
    public static final class Result {
        /** False: the species at the place is not listed for the group, or the answer is not one of the three; nothing changed. */
        public boolean saved;
        /** For "wrong": how many specimens were red-flagged. */
        public int flagged;
    }

    /**
     * A curator's answer for a species at a place: checked against the rows of distribution_outlier (for a curator:
     * of the curator's group), stored (OutlierAnswerDb.save), and for "wrong" the specimens are red-flagged.
     * @param groupId the group the answer is given for: a curator's own (below 1: none, nothing is stored), 0 for an administrator
     */
    public Result answer(boolean isAdmin, int groupId, String taxonName, String place, String answer, String note,
                         int loginId, String loginName) throws SQLException {
        Result result = new Result();
        int group = isAdmin ? 0 : groupId;
        if (!isAdmin && group <= 0) return result;
        if (!OutlierAnswerDb.isAnswer(answer) || !isListed(taxonName, place, group)) return result;
        new OutlierAnswerDb(connection).save(taxonName, place, answer, note, loginId);
        result.saved = true;
        if (OutlierAnswerDb.WRONG.equals(answer)) result.flagged = flagWrong(taxonName, place, group, issue(loginName, new Date()));
        return result;
    }
}
