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

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;

/**
 * The data of the curators' page "Possible distribution outliers" (possibleOutliers.do, curate/OutlierReviewAction;
 * Brian Fisher, proposal of 2026-12-11, https://claude.ai/artifact/W3xNigJ7QtYHFFfwE1NQ4F): the proposed outliers
 * (table distribution_outlier, OutlierDb) with the curators' answers (distribution_outlier_answer, OutlierAnswerDb),
 * one row for a species at a place, the farthest first.
 *
 * The shown limit. Brian, 2026-12-17: "start with the extreme and over time work through them and lower the limit as
 * we work down the list". A far record nearer than the limit to the species' other records is not listed and not
 * counted here (heldBack says how many places wait below the limit). The species' only specimen of a bioregion is
 * always listed. The limit is a setting an administrator changes on the page (OutlierSettingDb, table
 * outlier_setting; from 500 to 20,000 km) and is given to the constructor; without a setting it is SHOWN_KM (1,000 km).
 *
 * The filter (Filter): the upload group (a curator's own, always), open / answered / all (open: no answer, or "not
 * sure"), the bioregion and country of the record, the bioregion that holds most of the species' specimens
 * (MAIN_SQL: one grouped query over the species that have outlier rows), subfamily and genus (taxon), a project (the
 * species is on the project's list, proj_taxon: a project is a list of names, not of specimens), one species, and a
 * minimum distance. Every value is a statement parameter; the action keeps a value only when options() holds it.
 *
 * "Wrong identification or place" (flagWrong): besides the answer, every specimen of that species at that place that
 * has no flag and no issue text of its own (Brian Fisher, 2026-12-23: an earlier flag or issue is kept) is
 * red-flagged, of every upload group (Brian Fisher, 2026-12-17: "if a place is evaluated for a species, it should
 * apply to all the specimens at the place"), also one uploaded since the count: specimen.flag = 'red', the reason in
 * specimen.issue as ISSUE's text with who and when, so they leave searches, counts and maps like every red-flagged
 * specimen. A curator answers only for a place where the curator's group has a proposed specimen (isListed).
 *
 * An upload deletes the group's specimens and inserts them anew without that flag (SpecimenUploadDb.dropSpecimens);
 * for CAS that is every daily update (the TaxonWorks upload). So SpecimenUpload.importSpecimens calls reapplyWrong
 * for the group after its specimens are saved: every answer "wrong" flags again the group's specimens of that species
 * whose place (OutlierDb.placeKey of their coordinates or country) is the answer's. A specimen corrected in the
 * upload, under another name or at another place, no longer matches and stays unflagged: that is the way out.
 *
 * Reopen (administrators, reopen): the answer is deleted, the place is open again, and for an answer "wrong" the red
 * flags that answer set are taken away: exactly the specimens recorded in table distribution_outlier_flagged (one row
 * for each specimen flagged at the answer or again after an upload), where the reason still is the one written.
 *
 * The answered places (answered): "Count again" reads no red-flagged specimen (OutlierDb.SPECIMENS_SQL), so a place
 * answered "wrong" is no row of distribution_outlier after the next count, while its answer stays and flags again at
 * each upload. The recount is left as it is and deletes no answer; the page lists every answer "correct" or "wrong"
 * from the answers table itself ("Answered places"), whether or not the place still is a candidate, with how many
 * specimens the answer flags now, so Reopen is always reachable (Brian Fisher, 2026-12-23).
 *
 * Reads create no table: while the answer table is missing every proposal is open. The same while it has the shape
 * of part 1 (OutlierAnswerDb.oldShape): an empty one is made anew at the first answer, one with rows is left alone
 * (answer() refuses with OLD_SHAPE, reapplyWrong skips with one log line, the page says an administrator must look). Docs: docs/data-model.md.
 * Tests: test/.../home/OutlierReviewDbTest.java.
 */
public class OutlierReviewDb {

    private static final Log s_log = LogFactory.getLog(OutlierReviewDb.class);

    /**
     * A far record is listed from this distance to the species' other records on (km), while no administrator has
     * set another limit on the page (OutlierSettingDb.shownKm).
     */
    public static final int SHOWN_KM = 1000;

    public static final String OPEN = "open";
    public static final String ANSWERED = "answered";
    public static final String ALL = "all";

    /** The reason written to specimen.issue for "wrong", before who and when. */
    public static final String ISSUE = "Distribution outlier: wrong identification or place";
    /** specimen.issue is varchar(128). */
    public static final int ISSUE_MAX = 128;

    /** Which specimens an answer "wrong" red-flagged, so that Reopen clears exactly those. */
    public static final String FLAGGED = "distribution_outlier_flagged";

    private static final String O = OutlierDb.TABLE;
    private static final String A = OutlierAnswerDb.TABLE;

    /** Within the shown limit of km (alias o). */
    public static String shown(int km) {
        return "(o.reason <> 'far' or o.km >= " + km + ")";
    }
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
    /** The shown limit in km. */
    private final int shownKm;

    /** With the constant as the shown limit. */
    public OutlierReviewDb(Connection connection) {
        this(connection, SHOWN_KM);
    }

    /** @param shownKm the shown limit (OutlierSettingDb.shownKm); a number outside its bounds is not used, the constant is */
    public OutlierReviewDb(Connection connection, int shownKm) {
        this.connection = connection;
        this.shownKm = shownKm >= OutlierSettingDb.MIN_KM && shownKm <= OutlierSettingDb.MAX_KM ? shownKm : SHOWN_KM;
    }

    public int shownKm() {
        return shownKm;
    }

    /** What is listed. A null text value: no filter on it. */
    public static final class Filter {
        /** The upload group; 0: every group (administrators). */
        public int groupId;
        public String show = OPEN;
        public String bioregion, mainBioregion, country, subfamily, genus, project, taxonName;
        /** The least distance in km; not above the shown limit: the limit alone (the only-in-bioregion places are listed too). */
        public int minKm;
        /** The shown limit the page works with (the action sets it; the SQL takes the limit of the OutlierReviewDb). */
        public int shownKm = SHOWN_KM;

        public Filter copy() {
            Filter f = new Filter();
            f.groupId = groupId; f.show = show; f.bioregion = bioregion; f.mainBioregion = mainBioregion; f.country = country;
            f.subfamily = subfamily; f.genus = genus; f.project = project; f.taxonName = taxonName; f.minKm = minKm;
            f.shownKm = shownKm;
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
        return new OutlierAnswerDb(connection).usable();
    }

    /** The outliers were counted on this server (the table exists, with the place columns of 2026-12-17). Reads only. */
    public boolean ready() throws SQLException {
        if (!LicenseUpdateDb.tableExists(connection, O)) return false;
        try (Statement stmt = connection.createStatement(); ResultSet r = stmt.executeQuery("select count(*) from information_schema.columns"
                + " where table_schema = database() and table_name = '" + O + "' and column_name = 'place'")) {
            return r.next() && r.getInt(1) > 0;
        }
    }

    /** SQL: the specimen (alias) is of an open proposal of this list, still under the name and at the place it was
     *  proposed for; what a map marks as a possible outlier (MapMarks, D-718). answers: the answer table is usable. */
    public static String openSpecimenSql(String alias, int shownKm, boolean answers) {
        return "exists (select 1" + fromAnswers(answers) + " where o.code = " + alias + ".code and o.taxon_name = " + alias + ".taxon_name"
            + " and abs(o.latitude - " + alias + ".decimal_latitude) < 0.001 and abs(o.longitude - " + alias + ".decimal_longitude) < 0.001"
            + " and " + shown(shownKm) + (answers ? " and " + IS_OPEN : "") + ")";
    }

    private static String fromAnswers(boolean answers) {
        return " from " + O + " o" + (answers ? " left join " + A + " a on a.taxon_name = o.taxon_name and a.place = o.place" : "");
    }

    /** " from ... where ..." of the filter; the values go to params in the order of their marks. */
    private String from(Filter f, boolean answers, List<Object> params) {
        StringBuilder b = new StringBuilder(fromAnswers(answers));
        if (f.subfamily != null || f.genus != null) b.append(" join taxon t on t.taxon_name = o.taxon_name");
        if (f.mainBioregion != null) b.append(" join (").append(MAIN_SQL).append(") m on m.taxon_name = o.taxon_name");
        b.append(" where ").append(shown(shownKm));
        if (OPEN.equals(f.show)) { if (answers) b.append(" and ").append(IS_OPEN); }
        else if (ANSWERED.equals(f.show)) b.append(answers ? " and not " + IS_OPEN : " and 1 = 0");
        if (f.groupId > 0) { b.append(" and o.group_id = ?"); params.add(f.groupId); }
        if (f.minKm > shownKm) { b.append(" and o.km >= ?"); params.add(f.minKm); }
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

    /**
     * When the outliers were last counted: the newest "computed" of the stored rows. Null before the first count, and
     * when the last count found nothing (it leaves no row to carry the time). Reads only.
     */
    public Timestamp lastCounted() throws SQLException {
        if (!ready()) return null;
        try (Statement stmt = connection.createStatement(); ResultSet r = stmt.executeQuery("select max(computed) from " + O)) {
            return r.next() ? r.getTimestamp(1) : null;
        }
    }

    /** Open places of far records below the shown limit, of a group (0: every group): held back for later. */
    public int heldBack(int groupId) throws SQLException {
        if (!ready()) return 0;
        boolean answers = answers();
        try (PreparedStatement stmt = connection.prepareStatement("select count(distinct o.taxon_name, o.place)" + fromAnswers(answers)
                + " where o.reason = 'far' and o.km < " + shownKm + (answers ? " and " + IS_OPEN : "") + (groupId > 0 ? " and o.group_id = ?" : ""))) {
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
                "select o.group_id, count(distinct o.taxon_name, o.place) n" + fromAnswers(answers) + " where " + shown(shownKm)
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
        String where = " where " + shown(shownKm) + (groupId > 0 ? " and o.group_id = ?" : "");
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
        return isListed(taxonName, place, groupId, false);
    }

    /** The same; withinLimit: only a row within the shown limit counts (what a curator's list shows). */
    private boolean isListed(String taxonName, String place, int groupId, boolean withinLimit) throws SQLException {
        if (taxonName == null || place == null || !ready()) return false;
        try (PreparedStatement stmt = connection.prepareStatement("select 1 from " + O + " o where o.taxon_name = ? and o.place = ?"
                + (groupId > 0 ? " and o.group_id = ?" : "") + (withinLimit ? " and " + shown(shownKm) : "") + " limit 1")) {
            stmt.setString(1, taxonName);
            stmt.setString(2, place);
            if (groupId > 0) stmt.setInt(3, groupId);
            try (ResultSet r = stmt.executeQuery()) {
                return r.next();
            }
        }
    }

    /** Has any row this species (the species filter is checked against it)? */
    /** The species a listed specimen is filed under (the link "Review" of a map's yellow dot gives its code); null when the specimen is not on the list. */
    public String speciesOfCode(String code) throws SQLException {
        if (code == null || code.isBlank() || !ready()) return null;
        try (PreparedStatement stmt = connection.prepareStatement("select taxon_name from " + O + " where code = ? limit 1")) {
            stmt.setString(1, code.trim().toLowerCase(java.util.Locale.ROOT));
            try (ResultSet r = stmt.executeQuery()) {
                return r.next() ? r.getString(1) : null;
            }
        }
    }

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

    // ------------------------------------------------------------------------------------------- the specimen records

    /** A specimen as its record reads, for the administrators' download of specimen records. */
    public static final class Detail {
        public String country, adm1, locality, collectedBy, dateCollected, ownedBy, museum, bioregion;
        public Double lat, lon;
        public int groupId;
    }

    /** One listed specimen: why it is listed, its own record and the record of the nearest other specimen of the species. */
    public static final class Record {
        public String code, taxonName, reason, nearestCode, answer;
        public Integer km;
        /** The specimen's record; never null (a specimen deleted since the count has the place of its outlier row). */
        public Detail specimen;
        /** The nearest record's; null without a nearest record or when that specimen is gone. */
        public Detail nearest;
    }

    /**
     * The specimens of the filter's places (every place, no limit), one for each specimen, in the order of the list:
     * the farthest place first. The specimens' own records and those of the nearest records are read by code, 500 at
     * a time (no join between tables whose text columns may differ in collation). Reads only.
     */
    public List<Record> specimens(Filter f) throws SQLException {
        List<Record> records = new ArrayList<>();
        List<Row> rows = rows(f, 0);
        java.util.Set<String> codes = new java.util.LinkedHashSet<>();
        for (Row row : rows) {
            for (String code : row.codes) if (code != null) codes.add(code.toLowerCase(java.util.Locale.ROOT));
            if (row.nearestCode != null && !row.nearestCode.isEmpty()) codes.add(row.nearestCode.toLowerCase(java.util.Locale.ROOT));
        }
        Map<String, Detail> details = details(new ArrayList<>(codes));
        for (Row row : rows) {
            for (String code : row.codes) {
                Record r = new Record();
                r.code = code;
                r.taxonName = row.taxonName;
                r.reason = row.reason;
                r.km = row.km;
                r.nearestCode = row.nearestCode;
                r.answer = row.answer;
                r.specimen = code == null ? null : details.get(code.toLowerCase(java.util.Locale.ROOT));
                if (r.specimen == null) {     // deleted since the count: what the outlier row knows
                    r.specimen = new Detail();
                    r.specimen.country = row.country;
                    r.specimen.lat = row.lat;
                    r.specimen.lon = row.lon;
                    r.specimen.groupId = row.groups.size() == 1 ? row.groups.first() : 0;
                }
                r.specimen.bioregion = row.bioregion;
                r.nearest = row.nearestCode == null ? null : details.get(row.nearestCode.toLowerCase(java.util.Locale.ROOT));
                records.add(r);
            }
        }
        return records;
    }

    /** The records of the specimens of these codes (lower case), by code in lower case. */
    private Map<String, Detail> details(List<String> codes) throws SQLException {
        Map<String, Detail> details = new java.util.HashMap<>();
        for (int from = 0; from < codes.size(); from += 500) {
            List<String> part = codes.subList(from, Math.min(from + 500, codes.size()));
            StringBuilder marks = new StringBuilder();
            for (int i = 0; i < part.size(); i++) marks.append(i == 0 ? "?" : ", ?");
            try (PreparedStatement stmt = connection.prepareStatement("select code, country, adm1, localityname, decimal_latitude,"
                    + " decimal_longitude, collectedby, datecollectedstart, access_group, ownedby, museum from specimen where code in (" + marks + ")")) {
                int i = 1;
                for (String code : part) stmt.setString(i++, code);
                try (ResultSet r = stmt.executeQuery()) {
                    while (r.next()) {
                        Detail d = new Detail();
                        d.country = r.getString(2);
                        d.adm1 = r.getString(3);
                        d.locality = r.getString(4);
                        d.lat = number(r, 5);
                        d.lon = number(r, 6);
                        if (d.lat == null || d.lon == null || (d.lat == 0 && d.lon == 0)) { d.lat = null; d.lon = null; }
                        d.collectedBy = r.getString(7);
                        String date = r.getString(8);
                        d.dateCollected = date != null && date.matches("\\d{4}-\\d\\d-\\d\\d.+") ? date.substring(0, 10) : date;
                        d.groupId = r.getInt(9);
                        d.ownedBy = r.getString(10);
                        d.museum = r.getString(11);
                        details.put(r.getString(1).toLowerCase(java.util.Locale.ROOT), d);
                    }
                }
            }
        }
        return details;
    }

    // ------------------------------------------------------------------------------------------- the answered places

    /** A place that has an answer "correct" or "wrong", whether or not it still is a row of distribution_outlier. */
    public static final class Answered {
        public String taxonName, place, answer, note;
        public int loginId;
        public Timestamp answered;
        /** How many specimens carry the red flag of this answer now (of the group asked for). */
        public int flaggedNow;
        /** The place is a row of distribution_outlier now (of the group asked for). */
        public boolean listed;
    }

    /**
     * The answered places, the last answered first, read from the answers table itself, so a place that left
     * distribution_outlier at a recount (a place answered "wrong": its specimens are red-flagged, and the count reads
     * no red-flagged specimen) keeps its line and its Reopen. Reads only; works before the first count.
     * @param groupId 0: every answer (administrators); a group: the answers for places where the group has a row of
     *                distribution_outlier or a specimen the answer flags now
     */
    public List<Answered> answered(int groupId) throws SQLException {
        List<Answered> list = new ArrayList<>();
        if (!answers()) return list;
        try (PreparedStatement stmt = connection.prepareStatement("select taxon_name, place, answer, note, login_id, answered from " + A
                + " where answer <> ? order by answered desc, taxon_name, place")) {
            stmt.setString(1, OutlierAnswerDb.UNSURE);
            try (ResultSet r = stmt.executeQuery()) {
                while (r.next()) {
                    Answered a = new Answered();
                    a.taxonName = r.getString(1);
                    a.place = r.getString(2);
                    a.answer = r.getString(3);
                    a.note = r.getString(4);
                    a.loginId = r.getInt(5);
                    a.answered = r.getTimestamp(6);
                    list.add(a);
                }
            }
        }
        if (list.isEmpty()) return list;
        java.util.Set<String> listed = new java.util.HashSet<>();
        if (ready()) {
            try (PreparedStatement stmt = connection.prepareStatement("select distinct o.taxon_name, o.place from " + O + " o"
                    + (groupId > 0 ? " where o.group_id = ?" : ""))) {
                if (groupId > 0) stmt.setInt(1, groupId);
                try (ResultSet r = stmt.executeQuery()) {
                    while (r.next()) listed.add(r.getString(1) + "\n" + r.getString(2));
                }
            }
        }
        Map<String, Integer> flaggedNow = flaggedNow(groupId);
        List<Answered> kept = new ArrayList<>();
        for (Answered a : list) {
            String key = a.taxonName + "\n" + a.place;
            a.listed = listed.contains(key);
            Integer n = flaggedNow.get(key);
            a.flaggedNow = n == null ? 0 : n;
            if (groupId <= 0 || a.listed || a.flaggedNow > 0) kept.add(a);
        }
        return kept;
    }

    /**
     * How many specimens (of the group; 0: every group) carry the red flag of each answer now, by species and place:
     * the recorded specimens (distribution_outlier_flagged) whose flag is red and whose reason still is the recorded
     * text. The specimens are read by code, 500 at a time: no join between tables whose text columns may differ in collation.
     */
    private Map<String, Integer> flaggedNow(int groupId) throws SQLException {
        Map<String, Integer> counts = new java.util.HashMap<>();
        if (!flaggedTableExists()) return counts;
        Map<String, String[]> recorded = new LinkedHashMap<>();   // code in lower case -> {species and place, reason}
        try (Statement stmt = connection.createStatement(); ResultSet r = stmt.executeQuery("select code, taxon_name, place, issue from " + FLAGGED)) {
            while (r.next()) {
                recorded.put(r.getString(1).toLowerCase(java.util.Locale.ROOT), new String[] {r.getString(2) + "\n" + r.getString(3), r.getString(4)});
            }
        }
        List<String> codes = new ArrayList<>(recorded.keySet());
        for (int from = 0; from < codes.size(); from += 500) {
            List<String> part = codes.subList(from, Math.min(from + 500, codes.size()));
            StringBuilder marks = new StringBuilder();
            for (int i = 0; i < part.size(); i++) marks.append(i == 0 ? "?" : ", ?");
            try (PreparedStatement stmt = connection.prepareStatement("select code, issue from specimen where flag = 'red'"
                    + (groupId > 0 ? " and access_group = ?" : "") + " and code in (" + marks + ")")) {
                int i = 1;
                if (groupId > 0) stmt.setInt(i++, groupId);
                for (String code : part) stmt.setString(i++, code);
                try (ResultSet r = stmt.executeQuery()) {
                    while (r.next()) {
                        String[] rec = recorded.get(r.getString(1).toLowerCase(java.util.Locale.ROOT));
                        if (rec != null && rec[1].equals(r.getString(2))) counts.merge(rec[0], 1, Integer::sum);
                    }
                }
            }
        }
        return counts;
    }

    // ------------------------------------------------------------------------------------------- the flags of "wrong"

    /**
     * Table distribution_outlier_flagged: one row for each specimen an answer "wrong" red-flagged (at the answer, or
     * again after an upload), with the answer's species and place, the reason written to specimen.issue and when.
     * Reopen clears exactly these specimens, where the reason still is the one written.
     */
    public static String createFlagged(String charset, String collation) {
        return "CREATE TABLE IF NOT EXISTS " + FLAGGED + " ("
            + " code varchar(128) NOT NULL,"
            + " taxon_name varchar(128) NOT NULL,"
            + " place varchar(" + OutlierDb.PLACE_MAX + ") NOT NULL,"
            + " issue varchar(" + ISSUE_MAX + ") NOT NULL,"
            + " flagged datetime NOT NULL,"
            + " PRIMARY KEY (code),"
            + " KEY distribution_outlier_flagged_place (taxon_name, place)"
            + ") ENGINE=InnoDB" + PlaceGenusCurationDb.defaults(charset, collation);
    }

    public boolean flaggedTableExists() throws SQLException {
        return LicenseUpdateDb.tableExists(connection, FLAGGED);
    }

    /**
     * Creates distribution_outlier_flagged when missing (only then: CREATE TABLE commits the caller's transaction), in
     * taxon_name's collation. Called when an answer "wrong" is saved on the page, never in an upload.
     */
    public void ensureFlagged() throws SQLException {
        if (flaggedTableExists()) return;
        String charset = null;
        String collation = null;
        try (Statement stmt = connection.createStatement()) {
            try (ResultSet r = stmt.executeQuery("select character_set_name, collation_name from information_schema.columns"
                    + " where table_schema = database() and table_name = 'taxon' and column_name = 'taxon_name'")) {
                if (r.next()) { charset = r.getString(1); collation = r.getString(2); }
            }
            stmt.executeUpdate(createFlagged(charset, collation));
        }
    }

    private static boolean blank(String s) {
        return s == null || s.trim().isEmpty();
    }

    /**
     * Red-flags the specimens of the species at the place (OutlierDb.placeKey of the specimen's coordinates, 0, 0 or
     * a missing one counting as none, else its country), of the group (0: every group), that have no flag and no
     * issue text, and records each in distribution_outlier_flagged (which must exist). A specimen that has a flag or
     * an issue of its own is not touched (Brian Fisher, 2026-12-23) and counted as left; one this tool flagged before
     * is neither. Returns {flagged, left as it is}.
     */
    private int[] flagAt(String taxonName, String place, int groupId, String issue) throws SQLException {
        List<String> free = new ArrayList<>();
        int left = 0;
        try (PreparedStatement stmt = connection.prepareStatement("select s.code, s.decimal_latitude, s.decimal_longitude, s.country,"
                + " s.flag, s.issue from specimen s where s.taxon_name = ?" + (groupId > 0 ? " and s.access_group = ?" : "") + " order by s.code")) {
            stmt.setString(1, taxonName);
            if (groupId > 0) stmt.setInt(2, groupId);
            try (ResultSet r = stmt.executeQuery()) {
                while (r.next()) {
                    Double lat = r.getDouble(2);
                    if (r.wasNull()) lat = null;
                    Double lon = r.getDouble(3);
                    if (r.wasNull()) lon = null;
                    if (lat == null || lon == null || (lat == 0 && lon == 0)) { lat = null; lon = null; }
                    if (!place.equals(OutlierDb.placeKey(lat, lon, r.getString(4)))) continue;
                    String flag = r.getString(5);
                    String was = r.getString(6);
                    if (blank(flag) && blank(was)) free.add(r.getString(1));
                    else if (!("red".equals(flag) && was != null && was.startsWith(ISSUE))) left++;
                }
            }
        }
        int flagged = 0;
        // by code, one statement each: no join between tables whose text columns may differ in collation
        try (PreparedStatement update = connection.prepareStatement("update specimen set flag = 'red', issue = ?"
                + " where code = ? and taxon_name = ? and (flag is null or flag = '') and (issue is null or trim(issue) = '')");
             PreparedStatement record = connection.prepareStatement("insert into " + FLAGGED
                + " (code, taxon_name, place, issue, flagged) values (?, ?, ?, ?, now()) as new on duplicate key update"
                + " taxon_name = new.taxon_name, place = new.place, issue = new.issue, flagged = new.flagged")) {
            for (String code : free) {
                update.setString(1, issue);
                update.setString(2, code);
                update.setString(3, taxonName);
                if (update.executeUpdate() == 0) continue;
                record.setString(1, code);
                record.setString(2, taxonName);
                record.setString(3, place);
                record.setString(4, issue);
                record.executeUpdate();
                flagged++;
            }
        }
        return new int[] {flagged, left};
    }

    /**
     * "Wrong identification or place": red-flags the specimens of the species at the place, of the group (0: every
     * group), with the reason. A specimen filed under another name, at another place, or with a flag or an issue of
     * its own (those stay) is left alone. Returns how many were flagged; 0 before the first count.
     */
    public int flagWrong(String taxonName, String place, int groupId, String issue) throws SQLException {
        if (taxonName == null || place == null || !ready()) return 0;
        ensureFlagged();
        return flagAt(taxonName, place, groupId, issue)[0];
    }

    /**
     * After an upload of the group (0: every group): every answer "wrong" red-flags again the specimens of that species
     * at that place that have no flag and no issue, with the reason and the day of the answer, and records them.
     * Nothing without the answer table (no table is made); nothing, with one log line, while that table has the old
     * shape and holds rows, or while distribution_outlier_flagged is missing (an upload runs in a transaction, which
     * CREATE TABLE would commit; the table is made with the first answer "wrong" on the page).
     * Returns how many were flagged. Called by SpecimenUpload.importSpecimens, which never lets it stop an upload.
     */
    public int reapplyWrong(int groupId) throws SQLException {
        OutlierAnswerDb answers = new OutlierAnswerDb(connection);
        if (!answers.usable()) {
            if (answers.oldShapeWithRows()) s_log.warn("reapplyWrong() skipped: table " + A + " has an old shape and holds rows");
            return 0;
        }
        List<String[]> wrong = new ArrayList<>();
        try (PreparedStatement stmt = connection.prepareStatement("select taxon_name, place, answered from " + A + " where answer = ?")) {
            stmt.setString(1, OutlierAnswerDb.WRONG);
            try (ResultSet r = stmt.executeQuery()) {
                while (r.next()) {
                    Timestamp t = r.getTimestamp(3);
                    wrong.add(new String[] {r.getString(1), r.getString(2), new SimpleDateFormat("yyyy-MM-dd").format(t == null ? new Date() : t)});
                }
            }
        }
        if (wrong.isEmpty()) return 0;
        if (!flaggedTableExists()) {
            s_log.warn("reapplyWrong() skipped: table " + FLAGGED + " is missing, so the flags could not be recorded");
            return 0;
        }
        int flagged = 0;
        for (String[] w : wrong) flagged += flagAt(w[0], w[1], groupId, ISSUE + " (answered " + w[2] + ")")[0];
        return flagged;
    }

    /**
     * Reopen (administrators only): deletes the answer of the species at the place, so it is open again; for an
     * answer "wrong" the red flags it set are taken away: exactly the specimens recorded for the answer in
     * distribution_outlier_flagged, each only while its flag is red and its reason still is the text recorded. Their
     * records are deleted. No other specimen is touched.
     * Returns false when nothing was reopened (a curator, or no answer).
     */
    public boolean reopen(boolean isAdmin, String taxonName, String place) throws SQLException {
        if (!isAdmin || taxonName == null || place == null) return false;
        OutlierAnswerDb answers = new OutlierAnswerDb(connection);
        OutlierAnswerDb.Answer a = answers.get(taxonName, place);
        if (a == null) return false;
        if (flaggedTableExists()) {
            List<String[]> recorded = new ArrayList<>();
            try (PreparedStatement stmt = connection.prepareStatement("select code, issue from " + FLAGGED + " where taxon_name = ? and place = ?")) {
                stmt.setString(1, taxonName);
                stmt.setString(2, place);
                try (ResultSet r = stmt.executeQuery()) {
                    while (r.next()) recorded.add(new String[] {r.getString(1), r.getString(2)});
                }
            }
            try (PreparedStatement stmt = connection.prepareStatement("update specimen set flag = null, issue = null"
                    + " where code = ? and flag = 'red' and issue = ?")) {
                for (String[] rec : recorded) {
                    stmt.setString(1, rec[0]);
                    stmt.setString(2, rec[1]);
                    stmt.executeUpdate();
                }
            }
            try (PreparedStatement stmt = connection.prepareStatement("delete from " + FLAGGED + " where taxon_name = ? and place = ?")) {
                stmt.setString(1, taxonName);
                stmt.setString(2, place);
                stmt.executeUpdate();
            }
        }
        return answers.delete(taxonName, place);
    }

    /** Result.refused: the species at the place is not on the login's list (or the answer is not one of the three). */
    public static final String NOT_LISTED = "not listed";
    /** Result.refused: the place has an answer already; an administrator reopens it first. */
    public static final String ANSWERED_ALREADY = "answered already";
    /** Result.refused: the answers table has the shape of part 1 and holds rows (OutlierAnswerDb.oldShape). */
    public static final String OLD_SHAPE = "old shape";

    /** What answer() did. */
    public static final class Result {
        /** False: nothing changed; refused says why. */
        public boolean saved;
        /** For "wrong": how many specimens were red-flagged. */
        public int flagged;
        /** For "wrong": how many specimens there already had a flag or an issue of their own and were left as they are. */
        public int leftAsIs;
        /** Why nothing was saved (NOT_LISTED, ANSWERED, OLD_SHAPE), else null. */
        public String refused;
    }

    /**
     * A curator's answer for a species at a place: checked against the rows of distribution_outlier (for a curator:
     * a row of the curator's group within the shown limit; for an administrator: any row), stored
     * (OutlierAnswerDb.save), and for "wrong" the specimens are red-flagged. Only an open place takes an answer (no
     * answer yet, or "not sure"): an answer "correct" or "wrong" is changed through Reopen only, also by an
     * administrator, so the flags of "wrong" are taken away first. A refused request changes nothing and says why
     * (Result.refused); the page shows the sentence and writes it to admin.log (OutlierReviewAction).
     * @param groupId the group the answer is given for: a curator's own (below 1: none, nothing is stored), 0 for an administrator
     */
    public Result answer(boolean isAdmin, int groupId, String taxonName, String place, String answer, String note,
                         int loginId, String loginName) throws SQLException {
        Result result = new Result();
        int group = isAdmin ? 0 : groupId;
        if (!isAdmin && group <= 0) { result.refused = NOT_LISTED; return result; }
        if (!OutlierAnswerDb.isAnswer(answer) || !isListed(taxonName, place, group, !isAdmin)) { result.refused = NOT_LISTED; return result; }
        OutlierAnswerDb answers = new OutlierAnswerDb(connection);
        answers.ensureSchema();     // makes the table, or converts an empty one of the old shape
        if (answers.oldShape()) { result.refused = OLD_SHAPE; return result; }
        // an answer is changed through Reopen only (administrators), which takes the flags of "wrong" away first
        OutlierAnswerDb.Answer was = answers.get(taxonName, place);
        if (was != null && !OutlierAnswerDb.UNSURE.equals(was.answer)) { result.refused = ANSWERED_ALREADY; return result; }
        answers.save(taxonName, place, answer, note, loginId);
        result.saved = true;
        // every specimen of the species at the place, of every group (Brian, 2026-12-17)
        if (OutlierAnswerDb.WRONG.equals(answer)) {
            ensureFlagged();
            int[] n = flagAt(taxonName, place, 0, issue(loginName, new Date()));
            result.flagged = n[0];
            result.leftAsIs = n[1];
        }
        return result;
    }
    /**
     * One answer "Correct record" for every open place of a species in a country (Brian Fisher, 1 Jan 2027: an
     * invasive species correct "for Madagascar and anywhere in Africa" had to be answered place by place). Each place
     * is answered through answer(), so every check of a single answer holds (a curator: only places where the
     * curator's group has a listed specimen; an answered place is left as it is) and each place has its own stored
     * answer, which Reopen undoes one by one. Only "correct": an answer "wrong" red-flags specimens and stays a
     * decision for each place.
     * @param f the list's filter (its group and shown limit); species and country are set here
     * @return how many places were answered
     */
    public int answerCountry(boolean isAdmin, Filter f, String taxonName, String country, String note,
                             int loginId, String loginName) throws SQLException {
        if (taxonName == null || taxonName.isEmpty() || country == null || country.isEmpty()) return 0;
        Filter all = f.copy();
        all.show = OPEN;
        all.taxonName = taxonName;
        all.country = country;
        all.bioregion = null; all.mainBioregion = null; all.subfamily = null; all.genus = null; all.project = null;
        all.minKm = 0;
        int saved = 0;
        for (Row r : rows(all, 0)) {
            if (!taxonName.equals(r.taxonName) || !country.equalsIgnoreCase(r.country)) continue;
            if (answer(isAdmin, f.groupId, r.taxonName, r.place, OutlierAnswerDb.CORRECT, note, loginId, loginName).saved) ++saved;
        }
        return saved;
    }
}
