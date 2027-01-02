package org.calacademy.antweb.util;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Feedback on the new search and tools (Brian Fisher, 2026-12-19: "there must be some way to get feedback"). A short
 * form on the tool pages (common/feedbackButton.jsp): was this useful (yes, no), an optional comment, an optional
 * email for a reply. FeedbackAction takes it after the human check (Turnstile) and at most MAX_PER_HOUR from one
 * network; it is stored in the table feedback (created when missing) and listed for admins on feedback.do. Nothing
 * is emailed per answer about the site, so junk never reaches an inbox. Since 2026-12-29 (D-743) a report of
 * something amiss (verdict "err", FeedbackReports) is the exception: the curator of the reported record is told.
 *
 *   feedback   id (auto), created (datetime), verdict (yes, no), comment (up to COMMENT_MAX), email (may be empty),
 *              page (the path of the page it was given on, no query; for a search with the name of the view it
 *              showed: "/advancedSearch.do (Compare images)"; for a page of a taxon its rank, name and tab:
 *              "/description.do (species: Mystrium rogeri, tab Images)"; for a page of a specimen its code:
 *              "/specimen.do (CASENT0172015)"; pageText), login_id (0 when not signed in)
 *
 * Taxon and specimen pages (Brian Fisher, 2026-12-23): the form is on them too (common/pageFeedback.jsp, at the
 * right end of the heading row). The page hands the form the rank and catalogue name of its taxon, or its specimen
 * code (pageData); the answer keeps them in fixed patterns only (pageText), never the address's query.
 *
 * Who sent it (2026-12-22): the list and the digest name the person. list() and open() read the login's
 * names and email with the answers in one query (a left join on login); fromName, fromEmail, fromText and
 * fromHtml make the text from a row.
 *
 * Managing the answers (Brian Fisher, 2026-12-23: "how will I know if there is a new feedback ... a red dot ... a
 * click mark if I dealt with them ... we need a system to manage them"). Each answer has a status: New (as it
 * arrives), In progress, Done or No action, with a short note ("Fixed in #514"), who set it and when (columns
 * status, status_note, status_by, status_at; added to an existing table when missing, its rows are New). Only an
 * administrator sets it, one answer at a time, by POST from feedback.do (setStatus). "New" does not depend on when
 * someone last looked: an answer stops being New when an administrator sets a status. Administrators see the number
 * of New answers as a red badge beside the Feedback link of the Curate page and beside Curate in the header
 * (adminBadge): one count(*), kept in memory for NEW_COUNT_MS and dropped when an answer is saved or a status
 * changes, so ordinary page loads ask the database nothing. The Monday digest lists what is still open, oldest
 * first; feedback.do?format=tsv gives the open answers as tab-separated lines (tsv) for the daily review.
 *
 * Record and undo: db/upgrade/9.6.0/2026-12-19-feedback.sql, 2026-12-23-feedback-status.sql.
 * Tests: test/.../util/FeedbackTest.java, FeedbackStatusTest.java, FeedbackStatusDbTest.java,
 * tests/unit/test_feedback_management.py, tests/e2e/test_feedback_management.py.
 */
public final class Feedback {

    public static final String TABLE = "feedback";
    public static final int COMMENT_MAX = 2000;
    public static final int EMAIL_MAX = 200;
    public static final int PAGE_MAX = 300;
    /** The most of a taxon's name kept with an answer (a longer one ends in "..."). */
    public static final int TAXON_MAX = 120;
    /** The longest specimen code kept with an answer (a longer one is not kept). */
    public static final int CODE_MAX = 64;
    /** The longest note kept with a status (2026-12-23). */
    public static final int NOTE_MAX = 500;
    /** Answers an hour from one network address. */
    public static final int MAX_PER_HOUR = 10;

    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    private Feedback() {}

    /** One answer as typed. */
    public static final class Entry {
        public final String verdict;
        public final String comment;
        public final String email;
        public final String page;

        public Entry(String verdict, String comment, String email, String page) {
            this(verdict, comment, email, page, null, null);
        }

        /** With the view of a search the form was on: the page's own output and resultRank parameters. */
        public Entry(String verdict, String comment, String email, String page, String output, String resultRank) {
            this(verdict, comment, email, page, output, resultRank, null, null, null);
        }

        /** With what the page showed: the view of a search (output, resultRank), the taxon of a taxon page (its
         *  rank and name) or the code of a specimen page. */
        public Entry(String verdict, String comment, String email, String page, String output, String resultRank,
                     String pageRank, String pageTaxon, String pageCode) {
            this.verdict = verdict == null ? null : verdict.trim().toLowerCase();
            this.comment = comment == null ? "" : comment.trim();
            this.email = email == null ? "" : email.trim();
            this.page = pageText(page, output, resultRank, pageRank, pageTaxon, pageCode);
        }

        /** What is wrong with the answer, for the person to fix; null when it can be kept. */
        public String problem() {
            if (FeedbackReports.REPORT.equals(verdict)) {   // a report of something amiss (D-743): its words are the report
                if (comment.isEmpty()) return "Please say what is amiss.";
            } else if (!"yes".equals(verdict) && !"no".equals(verdict)) return "Please say whether this was useful.";
            if (comment.length() > COMMENT_MAX) return "Please keep the comment under " + COMMENT_MAX + " characters.";
            if (!email.isEmpty() && (email.length() > EMAIL_MAX || !EMAIL.matcher(email).matches()))
                return "The email address does not look right (or leave it empty).";
            return null;
        }
    }

    /** The path of a page on this site, without the query or the host; "" for anything else. */
    public static String pagePath(String page) {
        if (page == null) return "";
        String p = page.trim();
        p = p.replaceFirst("^https?://[^/]+", "");
        if (!p.startsWith("/") || p.startsWith("//")) return "";
        int q = p.indexOf('?');
        if (q >= 0) p = p.substring(0, q);
        int h = p.indexOf('#');
        if (h >= 0) p = p.substring(0, h);
        return p.length() > PAGE_MAX ? p.substring(0, PAGE_MAX) : p;
    }

    private static final java.util.Set<String> VIEW_OUTPUTS = java.util.Set.of("", "list", "viewImages", "compareImages",
        "mapSpecimen", "mapLocality", "fieldGuide");
    private static final java.util.Set<String> VIEW_RANKS = java.util.Set.of("", "specimen", "species", "genus", "subfamily");

    /** The name of the view of a search these two parameters of its address show (Specimens, Species list, View
     *  images, Map, Compare images, Field guide); "" when neither is given or either is not a value the site uses.
     *  Only these fixed names are ever returned, never what was sent. */
    public static String searchView(String output, String resultRank) {
        String o = output == null ? "" : output.trim();
        String r = resultRank == null ? "" : resultRank.trim();
        if (o.isEmpty() && r.isEmpty()) return "";
        if (!VIEW_OUTPUTS.contains(o) || !VIEW_RANKS.contains(r)) return "";
        String name = org.calacademy.antweb.search.SearchLinks.viewName(org.calacademy.antweb.search.SearchLinks.current(o, r), r);
        return "Specimen list".equals(name) ? "Specimens" : name;
    }

    /** What is kept as the page of an answer: its path (pagePath) and, for a search, the view it showed:
     *  "/advancedSearch.do (Compare images)". The query is not kept (it can hold names a person typed). At most
     *  PAGE_MAX characters. */
    public static String pageText(String page, String output, String resultRank) {
        String path = pagePath(page);
        if (!path.endsWith("/advancedSearch.do")) return path;
        String view = searchView(output, resultRank);
        if (view.isEmpty()) return path;
        String text = path + " (" + view + ")";
        return text.length() > PAGE_MAX ? path : text;
    }

    // Taxon and specimen pages (2026-12-23). Fixed patterns only: the rank is one of the site's ranks, the tab comes
    // from the path, the name keeps only the characters of a catalogue name, a code is kept whole or not at all.

    /** The tab of a taxon each of its pages shows; "list" is named by the rank (Genera, Species, Specimens). */
    private static final Map<String, String> TAXON_TABS = Map.of("/description.do", "Overview", "/browse.do", "list",
        "/images.do", "Images", "/bigMap.do", "Map");
    private static final java.util.Set<String> SPECIMEN_PAGES = java.util.Set.of("/specimen.do", "/specimenImages.do",
        "/bigPicture.do", "/bigMap.do");
    /** The ranks of a taxon page and the name of the list tab of each. */
    private static final Map<String, String> RANK_LISTS = Map.of("family", "Subfamilies", "subfamily", "Genera",
        "tribe", "Genera", "genus", "Species", "subgenus", "Species", "species", "Specimens", "subspecies", "Specimens");
    /** The pages of a collection and of a locality: their code is kept as a specimen's is (2026-12-29, D-743). */
    private static final java.util.Set<String> RECORD_PAGES = java.util.Set.of("/collection.do", "/locality.do");
    private static final Pattern CODE = Pattern.compile("^[A-Za-z0-9._:-]{1," + CODE_MAX + "}$");

    /** The rank as the site writes it (family ... subspecies); "" for anything else. */
    public static String taxonRank(String rank) {
        String r = rank == null ? "" : rank.trim().toLowerCase(java.util.Locale.ROOT);
        return RANK_LISTS.containsKey(r) ? r : "";
    }

    /** A taxon's name as kept with an answer: letters, digits, spaces, dots, hyphens and parentheses only (what
     *  the names of the catalogue and the code names of morphospecies are made of; anything else is taken out),
     *  runs of spaces as one, at most TAXON_MAX characters (a longer name ends in "..."). "" when nothing is left. */
    public static String taxonNameText(String name) {
        if (name == null) return "";
        StringBuilder b = new StringBuilder();
        boolean space = false;
        for (int i = 0; i < name.length() && b.length() <= TAXON_MAX; ) {
            int c = name.codePointAt(i);
            i += Character.charCount(c);
            if (Character.isWhitespace(c) || Character.isSpaceChar(c)) { space = b.length() > 0; continue; }
            if (!(Character.isLetterOrDigit(c) || c == '.' || c == '-' || c == '(' || c == ')')) continue;
            if (space) b.append(' ');
            space = false;
            b.appendCodePoint(c);
        }
        String t = b.toString();
        if (t.length() <= TAXON_MAX) return t;
        int cut = TAXON_MAX - 3;
        if (Character.isHighSurrogate(t.charAt(cut - 1))) --cut;   // never half of a character
        return t.substring(0, cut).trim() + "...";
    }

    /** A specimen code as kept with an answer, in capitals: letters, digits, dot, underscore, colon and hyphen, at
     *  most CODE_MAX; "" for anything else (it is kept whole or not at all). */
    public static String specimenCodeText(String code) {
        String c = code == null ? "" : code.trim();
        return CODE.matcher(c).matches() ? c.toUpperCase(java.util.Locale.ROOT) : "";
    }

    /** The characters of a collection or locality code: these codes are uploaded text (and AntWeb's own codes of
     *  localities hold coordinates), so letters of any language, digits, spaces and punctuation; never a control
     *  character, a quote, an angle bracket, a backslash or a round bracket (the kept page is "path (code)").
     *  Used by FeedbackReports.RECORD_PAGE too (review of 361e0ec: a code with a comma lost its routing). */
    public static final String RECORD_CODE_CHARS = "[^\\p{Cntrl}\"'<>()\\\\]";
    private static final Pattern RECORD_CODE = Pattern.compile("^" + RECORD_CODE_CHARS + "{1," + CODE_MAX + "}$");

    /** The code of a collection or a locality as kept with an answer: as written, at most CODE_MAX characters of
     *  RECORD_CODE_CHARS; "" for anything else (the report then goes to the administrator). */
    public static String recordCodeText(String code) {
        String c = code == null ? "" : code.trim();
        return RECORD_CODE.matcher(c).matches() ? c : "";
    }

    /** What a collection or locality page hands the form: its code as written (data-fb-code), checked and
     *  escaped; "" when there is none or it has other characters (the report then goes to the administrator). */
    public static String recordData(String code) {
        String c = recordCodeText(code);
        return c.isEmpty() ? "" : " data-fb-code=\"" + Html.escAttr(c) + "\"";
    }

    /** The pages of a place, museum or project, and of one artist, curator or group: what each is about is kept, for
     *  its path does not say it (PageTools.about, 2026-12-29). They are no record of an upload group. */
    private static final java.util.Set<String> PLACE_PAGES = java.util.Set.of("/country.do", "/adm1.do", "/bioregion.do", "/museum.do",
        "/project.do", "/region.do", "/subregion.do", "/island.do", "/taxonomicPage.do", "/endemic.do", "/introduced.do",
        "/artist.do", "/curator.do", "/group.do");
    private static final Pattern PLACE = Pattern.compile("^[\\p{L}\\p{M}\\p{N} .,'\u2019&()/:-]{1,160}$");

    /** The name of a place and its list as kept with an answer; "" for anything with another character. */
    public static String placeText(String place) {
        String p = place == null ? "" : place.trim();
        return PLACE.matcher(p).matches() ? p : "";
    }

    /** What such a page hands the form (common/pageAmiss.jsp): data-fb-code, checked and escaped; "" for nothing. */
    public static String placeData(String place) {
        String p = placeText(place);
        return p.isEmpty() ? "" : " data-fb-code=\"" + Html.escAttr(p) + "\"";
    }

    /** What a taxon or specimen page hands the form (common/pageFeedback.jsp), as attributes of the pill's box:
     *  for a specimen (a code is given) data-fb-code, else data-fb-rank and data-fb-taxon. Every value is checked as
     *  pageText checks it and escaped; "" when there is nothing to say. */
    public static String pageData(String rank, String taxonName, String code) {
        if (code != null && !code.trim().isEmpty()) {
            String c = specimenCodeText(code);
            return c.isEmpty() ? "" : " data-fb-code=\"" + Html.escAttr(c.toLowerCase(java.util.Locale.ROOT)) + "\"";
        }
        String r = taxonRank(rank);
        String n = taxonNameText(taxonName);
        if (r.isEmpty() || n.isEmpty()) return "";
        return " data-fb-rank=\"" + Html.escAttr(r) + "\" data-fb-taxon=\"" + Html.escAttr(n) + "\"";
    }

    /** What is kept as the page of an answer (at most PAGE_MAX characters): the path and
     *  for a search its view: "/advancedSearch.do (Compare images)" (pageText of three);
     *  for a page of a specimen (specimen.do, specimenImages.do, bigPicture.do, its bigMap.do) the code:
     *  "/specimen.do (CASENT0172015)";
     *  for a page of a taxon (description.do, browse.do, images.do, its bigMap.do) the rank, the name and the tab:
     *  "/description.do (species: Mystrium rogeri, tab Images)".
     *  Only these patterns: nothing of the address's query, and on any other page the path alone. */
    public static String pageText(String page, String output, String resultRank, String pageRank, String pageTaxon, String pageCode) {
        String path = pagePath(page);
        if (path.endsWith("/advancedSearch.do")) return pageText(page, output, resultRank);
        String file = path.substring(path.lastIndexOf('/') + 1);
        String key = "/" + file;
        String text = path;
        String code = specimenCodeText(pageCode);
        if (RECORD_PAGES.contains(key)) {
            // a collection or a locality: its code as it is written (these codes are not all capitals), checked as a specimen's is
            String record = recordCodeText(pageCode);
            if (!record.isEmpty()) text = path + " (" + record + ")";
        } else if (PLACE_PAGES.contains(key)) {
            String place = placeText(pageCode);
            if (!place.isEmpty()) text = path + " (" + place + ")";
        } else if (!code.isEmpty()) {
            if (SPECIMEN_PAGES.contains(key)) text = path + " (" + code + ")";
            // the short address of a specimen, /specimen/CASENT0172015, is kept as its page is (2026-12-29)
            else if (path.endsWith("/specimen/" + file) && file.equalsIgnoreCase(code))
                text = path.substring(0, path.length() - ("/specimen/" + file).length()) + "/specimen.do (" + code + ")";
        } else if (TAXON_TABS.containsKey(key)) {
            String rank = taxonRank(pageRank);
            String name = taxonNameText(pageTaxon);
            if (!rank.isEmpty() && !name.isEmpty()) {
                String tab = TAXON_TABS.get(key);
                if ("list".equals(tab)) tab = RANK_LISTS.get(rank);
                text = path + " (" + rank + ": " + name + ", tab " + tab + ")";
            }
        }
        return text.length() > PAGE_MAX ? path : text;
    }

    private static final Map<String, Deque<Long>> s_recent = new HashMap<>();

    /** True when one more answer from this network address is allowed now (at most MAX_PER_HOUR an hour). */
    public static synchronized boolean allow(String ip, long now) {
        String key = ip == null ? "" : ip;
        Deque<Long> times = s_recent.computeIfAbsent(key, k -> new ArrayDeque<>());
        while (!times.isEmpty() && now - times.peekFirst() >= 3_600_000L) times.pollFirst();
        if (times.size() >= MAX_PER_HOUR) return false;
        times.addLast(now);
        if (s_recent.size() > 10000) s_recent.clear();   // bounded: a flood of addresses forgets, never grows
        return true;
    }

    /** For tests. */
    public static synchronized void resetLimits() {
        s_recent.clear();
    }

    /** The columns of the status (2026-12-23), in the order they are added to a table made before them. */
    private static final String[][] STATUS_COLUMNS = {
        {"status", "status varchar(10) not null default 'new'"},
        {"status_note", "status_note varchar(" + NOTE_MAX + ") not null default ''"},
        {"status_by", "status_by int not null default 0"},
        {"status_at", "status_at datetime null"},
        // 2026-12-29 (D-743): the upload group of a reported record, and when its curator was told
        {"group_id", "group_id int not null default 0"},
        {"notified_at", "notified_at datetime null"},
    };

    /** True once this server has seen the status columns (they are never taken away while it runs). */
    private static volatile boolean s_statusColumnsSeen = false;

    /** For tests: look for the status columns again at the next ensureSchema. */
    public static void resetSchemaCheck() {
        s_statusColumnsSeen = false;
    }

    /** Creates the table when it is missing; on a table made before 2026-12-23 adds the status columns that are
     *  missing (each "alter table ... add column" with its default, so the rows it has become New; nothing else of
     *  them changes). Safe to call again: a column that is there is left alone, and after the first look the columns
     *  are not looked for again. */
    public static void ensureSchema(Connection c) throws SQLException {
        try (Statement s = c.createStatement()) {
            s.executeUpdate("create table if not exists " + TABLE + " (id int not null auto_increment primary key,"
                + " created datetime not null, verdict varchar(3) not null, comment varchar(" + COMMENT_MAX + ") not null,"
                + " email varchar(" + EMAIL_MAX + ") not null, page varchar(" + PAGE_MAX + ") not null,"
                + " login_id int not null default 0, " + STATUS_COLUMNS[0][1] + ", " + STATUS_COLUMNS[1][1] + ", "
                + STATUS_COLUMNS[2][1] + ", " + STATUS_COLUMNS[3][1] + ", " + STATUS_COLUMNS[4][1] + ", " + STATUS_COLUMNS[5][1]
                + ", key (created), key (status))"
                + " engine=InnoDB default charset=utf8mb4");
            if (s_statusColumnsSeen) return;
            java.util.Set<String> have = new java.util.HashSet<>();
            try (ResultSet r = s.executeQuery("select column_name from information_schema.columns"
                    + " where table_schema = database() and table_name = '" + TABLE + "'")) {
                while (r.next()) have.add(r.getString(1).toLowerCase(java.util.Locale.ROOT));
            }
            boolean added = false;
            for (String[] col : STATUS_COLUMNS) {
                if (have.contains(col[0])) continue;
                s.executeUpdate("alter table " + TABLE + " add column " + col[1]);
                added = true;
            }
            if (added && !have.contains("status")) s.executeUpdate("alter table " + TABLE + " add key (status)");
            s_statusColumnsSeen = true;
            if (added) forgetNewCount();
        }
    }

    public static void save(Connection c, Entry e, int loginId) throws SQLException {
        save(c, e, loginId, 0);
    }

    /** Keeps an answer with the upload group of its record (0: none); returns its id (0 when the database gave none). */
    public static int save(Connection c, Entry e, int loginId, int groupId) throws SQLException {
        ensureSchema(c);
        int id = 0;
        try (PreparedStatement p = c.prepareStatement("insert into " + TABLE
                + " (created, verdict, comment, email, page, login_id, group_id) values (now(), ?, ?, ?, ?, ?, ?)", Statement.RETURN_GENERATED_KEYS)) {
            p.setString(1, e.verdict);
            p.setString(2, e.comment);
            p.setString(3, e.email);
            p.setString(4, e.page);
            p.setInt(5, loginId);
            p.setInt(6, Math.max(0, groupId));
            p.executeUpdate();
            try (ResultSet keys = p.getGeneratedKeys()) {
                if (keys.next()) id = keys.getInt(1);
            }
        }
        forgetNewCount();   // the red badge follows at the next page
        return id;
    }

    /** The answers with who sent them, in one query: the login's names and email come with each row (left join,
     *  so a visitor's answer and one whose login was deleted are still listed). */
    private static final String SELECT_WITH_LOGIN = "select f.id, f.created, f.verdict, f.comment, f.email, f.page, f.login_id,"
        + " l.id, l.first_name, l.last_name, l.name, l.email,"
        + " f.status, f.status_note, f.status_by, f.status_at, s.first_name, s.last_name, s.name, f.group_id"
        + " from " + TABLE + " f left join login l on l.id = f.login_id left join login s on s.id = f.status_by";

    private static Map<String, String> rowWithLogin(ResultSet r) throws SQLException {
        Map<String, String> m = new HashMap<>();
        m.put("id", r.getString(1));
        m.put("created", r.getString(2));
        m.put("verdict", r.getString(3));
        m.put("comment", r.getString(4));
        m.put("email", r.getString(5));
        m.put("page", r.getString(6));
        m.put("login_id", r.getString(7));
        m.put("login_found", r.getString(8) == null ? "0" : "1");
        m.put("login_first_name", r.getString(9));
        m.put("login_last_name", r.getString(10));
        m.put("login_name", r.getString(11));
        m.put("login_email", r.getString(12));
        m.put("status", r.getString(13));
        m.put("status_note", r.getString(14));
        m.put("status_by", r.getString(15));
        m.put("status_at", r.getString(16));
        String by = ((r.getString(17) == null ? "" : r.getString(17).trim()) + " " + (r.getString(18) == null ? "" : r.getString(18).trim())).trim();
        if (by.isEmpty() && r.getString(19) != null) by = r.getString(19).trim();
        m.put("status_by_name", by);
        m.put("group_id", r.getString(20));
        return m;
    }

    /** The answers of a tab of the list (tabOf: open = New and In progress, done, noaction, all), the newest first,
     *  at most limit. Each: id, created, verdict, comment, email, page, login_id; of the login that sent it:
     *  login_found (1, or 0 for a visitor or a deleted login), login_first_name, login_last_name, login_name,
     *  login_email; and its status: status, status_note, status_by, status_at, status_by_name. One query. */
    public static List<Map<String, String>> list(Connection c, String tab, int limit) throws SQLException {
        ensureSchema(c);
        return rows(c, SELECT_WITH_LOGIN + tabWhere(tabOf(tab)) + " order by f.id desc limit ?", limit);
    }

    /** The reports of something amiss of one upload group, of a tab, the newest first: all a curator sees
     *  (FeedbackReports.mayHandle; 2026-12-29, D-743). */
    public static List<Map<String, String>> listOfGroup(Connection c, String tab, int groupId, int limit) throws SQLException {
        ensureSchema(c);
        if (groupId <= 0) return new ArrayList<>();   // no group: nothing, never the reports without a group
        String where = tabWhere(tabOf(tab));
        String own = "f.verdict = '" + FeedbackReports.REPORT + "' and f.group_id = " + Math.max(0, groupId);
        return rows(c, SELECT_WITH_LOGIN + (where.isEmpty() ? " where " + own : where + " and " + own) + " order by f.id desc limit ?", limit);
    }

    /** counts() of the reports of one upload group. */
    public static Map<String, Integer> countsOfGroup(Connection c, int groupId) throws SQLException {
        return counts(c, groupId <= 0 ? " where 1 = 0" : " where verdict = '" + FeedbackReports.REPORT + "' and group_id = " + groupId);
    }

    /** What still waits (New and In progress), the oldest first, at most limit: the rows of the digest. */
    public static List<Map<String, String>> open(Connection c, int limit) throws SQLException {
        ensureSchema(c);
        return rows(c, SELECT_WITH_LOGIN + tabWhere("open") + " order by f.id asc limit ?", limit);
    }

    /** The newest answers of any status first, at most limit (list of the tab all). */
    public static List<Map<String, String>> recent(Connection c, int limit) throws SQLException {
        return list(c, "all", limit);
    }

    private static List<Map<String, String>> rows(Connection c, String sql, int limit) throws SQLException {
        List<Map<String, String>> out = new ArrayList<>();
        try (PreparedStatement p = c.prepareStatement(sql)) {
            p.setInt(1, limit);
            try (ResultSet r = p.executeQuery()) {
                while (r.next()) out.add(rowWithLogin(r));
            }
        }
        return out;
    }

    /** The where of a tab; only these four fixed texts (the tab is one of TABS). */
    private static String tabWhere(String tab) {
        switch (tab) {
            case "done": return " where f.status = '" + DONE + "'";
            case "noaction": return " where f.status = '" + NO_ACTION + "'";
            case "all": return "";
            default: return " where f.status in ('" + NEW + "', '" + IN_PROGRESS + "')";
        }
    }

    /** How many answers have each status (new, progress, done, noaction; 0 when none), with open (new and
     *  progress) and all. One query. */
    public static Map<String, Integer> counts(Connection c) throws SQLException {
        return counts(c, "");
    }

    /** where: "" or one of the fixed texts of countsOfGroup (never anything typed). */
    private static Map<String, Integer> counts(Connection c, String where) throws SQLException {
        ensureSchema(c);
        Map<String, Integer> out = new HashMap<>();
        for (String st : STATUSES) out.put(st, 0);
        int all = 0;
        try (Statement s = c.createStatement(); ResultSet r = s.executeQuery("select status, count(*) from " + TABLE + where + " group by status")) {
            while (r.next()) {
                String st = isStatus(r.getString(1)) ? r.getString(1) : NEW;
                out.put(st, out.get(st) + r.getInt(2));
                all += r.getInt(2);
            }
        }
        out.put("open", out.get(NEW) + out.get(IN_PROGRESS));
        out.put("all", all);
        return out;
    }

    /** Sets the status of one answer, with the note, who and when. Only a change the buttons offer (mayChange) of
     *  an answer that exists; returns null when it was made, else what was wrong (nothing is changed then). */
    public static String setStatus(Connection c, int id, String status, String note, int loginId) throws SQLException {
        return setStatus(c, id, status, note, loginId, true, 0);
    }

    /** As setStatus of five, for this login: an administrator any answer, a curator a report of the own upload
     *  group (FeedbackReports.mayHandle); any other answer is "not found" to them, as if it did not exist. */
    public static String setStatus(Connection c, int id, String status, String note, int loginId, boolean isAdmin, int loginGroupId) throws SQLException {
        ensureSchema(c);
        if (!isStatus(status)) return "That is not a status.";
        String from = null;
        try (PreparedStatement p = c.prepareStatement("select status, verdict, group_id from " + TABLE + " where id = ?")) {
            p.setInt(1, id);
            try (ResultSet r = p.executeQuery()) {
                if (!r.next()) return "That answer was not found.";
                from = isStatus(r.getString(1)) ? r.getString(1) : NEW;
                Map<String, String> row = new HashMap<>();
                row.put("verdict", r.getString(2));
                row.put("group_id", r.getString(3));
                if (!FeedbackReports.mayHandle(isAdmin, loginGroupId, row)) return "That answer was not found.";
            }
        }
        if (!mayChange(from, status)) return "This answer is " + statusLabel(from) + " now; it cannot be set to " + statusLabel(status) + " from there.";
        try (PreparedStatement p = c.prepareStatement("update " + TABLE
                + " set status = ?, status_note = ?, status_by = ?, status_at = now() where id = ?")) {
            p.setString(1, status);
            p.setString(2, noteText(note));
            p.setInt(3, Math.max(0, loginId));
            p.setInt(4, id);
            p.executeUpdate();
        }
        forgetNewCount();   // the red badge follows at the next page
        return null;
    }

    // The status of an answer (2026-12-23). No database from here to the digest: values, labels, the changes the
    // buttons offer, the note, the tabs, the lines of the export.

    public static final String NEW = "new";
    public static final String IN_PROGRESS = "progress";
    public static final String DONE = "done";
    public static final String NO_ACTION = "noaction";
    /** The four values of the column status, in the order they are shown. */
    public static final List<String> STATUSES = List.of(NEW, IN_PROGRESS, DONE, NO_ACTION);
    /** The tabs of the list: open is New and In progress. */
    public static final List<String> TABS = List.of("open", "done", "noaction", "all");

    public static boolean isStatus(String status) {
        return status != null && STATUSES.contains(status);
    }

    /** The status of a row; New when it has none (or anything that is not a status). */
    public static String statusOf(Map<String, String> row) {
        String st = val(row, "status");
        return isStatus(st) ? st : NEW;
    }

    /** As people read it: New, In progress, Done, No action. */
    public static String statusLabel(String status) {
        if (IN_PROGRESS.equals(status)) return "In progress";
        if (DONE.equals(status)) return "Done";
        if (NO_ACTION.equals(status)) return "No action";
        return "New";
    }

    /** The text of the button that sets this status: as statusLabel, but New is "Reopen". */
    public static String buttonLabel(String to) {
        return NEW.equals(to) ? "Reopen" : statusLabel(to);
    }

    /** The statuses an answer of this status can be set to, in the order of its buttons: a New one In progress,
     *  Done or No action; one In progress Done, No action or back to New (Reopen); a closed one (Done, No action)
     *  only Reopen. Nothing for anything that is not a status. */
    public static List<String> nextStatuses(String from) {
        if (NEW.equals(from)) return List.of(IN_PROGRESS, DONE, NO_ACTION);
        if (IN_PROGRESS.equals(from)) return List.of(DONE, NO_ACTION, NEW);
        if (DONE.equals(from) || NO_ACTION.equals(from)) return List.of(NEW);
        return List.of();
    }

    public static boolean mayChange(String from, String to) {
        return to != null && nextStatuses(from).contains(to);
    }

    /** The note as kept: one line (line breaks, tabs and other control characters become a space, runs of spaces
     *  one), trimmed, at most NOTE_MAX characters. Kept as typed otherwise; the page escapes it. */
    public static String noteText(String note) {
        String n = tsvField(note);
        if (n.length() <= NOTE_MAX) return n;
        int cut = NOTE_MAX;
        if (Character.isHighSurrogate(n.charAt(cut - 1))) --cut;   // never half of a character
        return n.substring(0, cut);
    }

    /** Who set the status and when: "by Jane Doe, 2026-12-23 08:10" ("by login 23" when the login has no name or is
     *  gone); "" for an answer nobody set a status of. Plain text: the page escapes it. */
    public static String statusLine(Map<String, String> row) {
        String at = val(row, "status_at");
        int by = 0;
        try {
            by = Math.max(0, Integer.parseInt(val(row, "status_by")));
        } catch (NumberFormatException e) {
            // 0
        }
        if (at.isEmpty() && by == 0) return "";
        String name = val(row, "status_by_name");
        if (name.isEmpty()) name = by > 0 ? "login " + by : "";
        if (at.length() >= 16) at = at.substring(0, 16);   // to the minute
        return ((name.isEmpty() ? "" : "by " + name) + (name.isEmpty() || at.isEmpty() ? "" : ", ") + at).trim();
    }

    /** The tab of the list this parameter names; open for none or anything else. */
    public static String tabOf(String tab) {
        return tab != null && TABS.contains(tab) ? tab : "open";
    }

    /** The id of a row as a number; 0 when it is not one. */
    public static int rowId(Map<String, String> row) {
        try {
            return Math.max(0, Integer.parseInt(val(row, "id")));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    // The export for the daily review (feedback.do?format=tsv, administrators): the open answers, one line each.

    public static final String TSV_HEADER = "id\tcreated\tstatus\tverdict\tpage\tfrom\tcomment";

    /** A value as one field of a line: tabs, line breaks and every other control or separator character become a
     *  space, runs of spaces one, trimmed; "" for null. */
    public static String tsvField(String value) {
        if (value == null) return "";
        StringBuilder b = new StringBuilder(value.length());
        boolean space = false;
        for (int i = 0; i < value.length(); ) {
            int ch = value.codePointAt(i);
            i += Character.charCount(ch);
            if (Character.isWhitespace(ch) || Character.isSpaceChar(ch) || Character.isISOControl(ch)) { space = b.length() > 0; continue; }
            if (space) b.append(' ');
            space = false;
            b.appendCodePoint(ch);
        }
        return b.toString();
    }

    /** One answer as a line of seven fields: id, created, status, verdict, page, who sent it (the name), comment. */
    public static String tsvLine(Map<String, String> row) {
        return rowId(row) + "\t" + tsvField(val(row, "created")) + "\t" + statusOf(row) + "\t" + tsvField(val(row, "verdict"))
            + "\t" + tsvField(val(row, "page")) + "\t" + tsvField(fromName(row)) + "\t" + tsvField(val(row, "comment"));
    }

    /** The header and one line an answer, each ended by a line feed. */
    public static String tsv(List<Map<String, String>> rows) {
        StringBuilder sb = new StringBuilder(TSV_HEADER).append('\n');
        if (rows != null) for (Map<String, String> r : rows) sb.append(tsvLine(r)).append('\n');
        return sb.toString();
    }

    // The red badge (2026-12-23): the number of New answers, for administrators, beside the Feedback link of the
    // Curate page and beside Curate in the header. The count is kept in memory, so a page load asks the database
    // only when the kept number is older than NEW_COUNT_MS or was dropped (an answer saved, a status changed).

    /** How long the number of New answers is kept: an hour (Brian Fisher, 23 Dec 2026: "once an hour might be useful").
     *  A new answer and a status change drop it at once, so the badge is never an hour late for those. */
    public static final long NEW_COUNT_MS = 60 * 60_000L;

    /** Where the number comes from (the database; a fixed number in tests). */
    public interface CountSource {
        int count() throws Exception;
    }

    private static volatile int s_newCount = -1;       // -1: not known
    private static volatile long s_newCountAt = 0L;

    /** The number of New answers: the kept one while it is younger than NEW_COUNT_MS, else asked of the source and
     *  kept. A source that fails (no table, no database) counts as 0, kept as long, so a broken table is not asked
     *  at every page. */
    public static int newCount(long now, CountSource source) {
        int kept = s_newCount;
        if (kept >= 0 && now - s_newCountAt < NEW_COUNT_MS && now >= s_newCountAt) return kept;
        int n;
        try {
            n = Math.max(0, source.count());
        } catch (Exception e) {
            n = 0;
        }
        s_newCountAt = now;
        s_newCount = n;
        return n;
    }

    /** Drops the kept number: the next badge asks again. Called when an answer is saved or a status changes. */
    public static void forgetNewCount() {
        s_newCount = -1;
    }

    /** select count(*) of the New answers. On a table made before the status columns every answer is New; 0 when
     *  there is no table. Never creates or changes anything. */
    public static int countNew(Connection c) {
        try (Statement s = c.createStatement();
             ResultSet r = s.executeQuery("select count(*) from " + TABLE + " where status = 'new'")) {
            return r.next() ? r.getInt(1) : 0;
        } catch (SQLException noColumn) {
            try (Statement s = c.createStatement(); ResultSet r = s.executeQuery("select count(*) from " + TABLE)) {
                return r.next() ? r.getInt(1) : 0;
            } catch (SQLException noTable) {
                return 0;
            }
        }
    }

    /** The count for the badge, on a connection of its own (the header has none). */
    static int countNewFromDb() throws Exception {
        try (Connection c = DBUtilSimple.getDataSource().getConnection()) {
            return countNew(c);
        }
    }

    /** The badge: the number of New answers in a small red pill, read out as "3 new answers"; "" at zero. */
    public static String badgeHtml(int n) {
        if (n <= 0) return "";
        String number = String.format("%,d", n);
        String label = number + (n == 1 ? " new answer" : " new answers");
        return "<span class=\"fb-new-badge\" role=\"img\" aria-label=\"" + label + "\" title=\"" + label + " (Feedback)\""
            + " style=\"display:inline-block;min-width:1.3em;padding:0 5px;margin-left:3px;border-radius:999px;background:#c62828;"
            + "color:#fff;font-size:11px;font-weight:bold;line-height:1.5;text-align:center;vertical-align:middle\">" + number + "</span>";
    }

    /** The badge for the person looking at the page: "" for anyone who is not an administrator (nothing is asked
     *  then), else badgeHtml of the kept count. */
    public static String adminBadge(boolean isAdmin) {
        if (!isAdmin) return "";
        return badgeHtml(newCount(System.currentTimeMillis(), Feedback::countNewFromDb));
    }

    // Who sent an answer, from a row of list() or open(). No database here: one query brought the names.

    private static String val(Map<String, String> row, String key) {
        String v = row == null ? null : row.get(key);
        return v == null || "null".equals(v) ? "" : v.trim();
    }

    /** The login id of a row; 0 for a visitor (or anything that is not a number). */
    public static int loginId(Map<String, String> row) {
        try {
            return Math.max(0, Integer.parseInt(val(row, "login_id")));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /** Who sent it: the first and last name of the login, its user name when it has neither, "login 23" when it has
     *  none of them, "login 23 (deleted)" when the login is gone, "visitor" when the person was not signed in. */
    public static String fromName(Map<String, String> row) {
        int id = loginId(row);
        if (id == 0) return "visitor";
        if (!"1".equals(val(row, "login_found"))) return "login " + id + " (deleted)";
        String name = (val(row, "login_first_name") + " " + val(row, "login_last_name")).trim();
        if (name.isEmpty()) name = val(row, "login_name");
        return name.isEmpty() ? "login " + id : name;
    }

    /** Where to reply: the email typed with the answer, else the login's own; "" when there is neither. */
    public static String fromEmail(Map<String, String> row) {
        String email = val(row, "email");
        if (!email.isEmpty()) return email;
        return loginId(row) > 0 && "1".equals(val(row, "login_found")) ? val(row, "login_email") : "";
    }

    /** For the digest (plain text): "Jane Doe <jane@example.org>", "visitor", "login 23 (deleted)". */
    public static String fromText(Map<String, String> row) {
        String email = fromEmail(row);
        return fromName(row) + (email.isEmpty() ? "" : " <" + email + ">");
    }

    /** For the administrators' list (HTML, every value escaped): the name, linked to the person's login page
     *  (viewLogin.do?id=, as the Login Manager links it) when the login exists, then the email on its own line. */
    public static String fromHtml(Map<String, String> row, String domainApp) {
        int id = loginId(row);
        String email = fromEmail(row);
        StringBuilder sb = new StringBuilder();
        if (id > 0 && "1".equals(val(row, "login_found")))
            sb.append("<a href=\"").append(Html.escAttr((domainApp == null ? "" : domainApp) + "/viewLogin.do?id=" + id))
              .append("\">").append(Html.esc(fromName(row))).append("</a>");
        else sb.append(Html.esc(fromName(row)));
        if (!email.isEmpty()) sb.append("<br>").append(Html.esc(email));
        return sb.toString();
    }

    // The weekly digest (Brian Fisher, 2026-12-19): on Mondays the daily update (Scheduler, step feedbackDigest)
    // emails the administrator. Since 2026-12-23 it lists the answers still open (New, In progress), oldest first,
    // not only the past week's; a Monday with nothing open sends nothing. No email per answer and none daily.

    /** How many open answers the digest lists at most (the oldest). */
    public static final int DIGEST_MAX = 200;

    /** True on the day the digest goes out (Monday). */
    public static boolean isDigestDay(java.time.LocalDate day) {
        return day.getDayOfWeek() == java.time.DayOfWeek.MONDAY;
    }

    /** The digest's text for these open answers (oldest first), or null when there are none. First line:
     *  "3 new, 1 in progress. Open list: <site>/feedback.do" (the counts of all open answers; when rows holds fewer,
     *  a line says so). Then each answer: when, status, useful or not, page, from; its comment; its note. */
    public static String digest(List<Map<String, String>> rows, int newCount, int progressCount, String site) {
        if (rows == null || rows.isEmpty()) return null;
        StringBuilder sb = new StringBuilder();
        sb.append(String.format("%,d", newCount)).append(" new, ").append(String.format("%,d", progressCount))
          .append(" in progress. Open list: ").append(site == null ? "" : site).append("/feedback.do\n\n");
        int open = newCount + progressCount;
        if (open > rows.size())
            sb.append("The oldest ").append(String.format("%,d", rows.size())).append(" of the ").append(String.format("%,d", open))
              .append(" open answers are listed.\n\n");
        for (Map<String, String> r : rows) {
            sb.append(r.get("created")).append("  ").append(statusLabel(statusOf(r))).append("  ")
              .append(FeedbackReports.REPORT.equals(r.get("verdict")) ? "report of something amiss" : "yes".equals(r.get("verdict")) ? "useful" : "not useful")
              .append("  ").append(r.get("page")).append("  from ").append(fromText(r)).append("\n");
            String comment = r.get("comment");
            if (comment != null && !comment.isEmpty()) sb.append("    ").append(comment.replace("\n", "\n    ")).append("\n");
            String note = val(r, "status_note");
            if (!note.isEmpty()) sb.append("    Note: ").append(note).append("\n");
        }
        sb.append("\nAn answer leaves this list when an administrator sets its status to Done or No action on that page.\n");
        return sb.toString();
    }

    /** The daily update's step: on a Monday, email the answers still open; returns a line for compute.log. */
    public static String runDigest(Connection c, java.time.LocalDate today) throws SQLException {
        String notices;   // every day: the reports of something amiss whose curator could not be told at once (D-743)
        try {
            notices = FeedbackReports.runNotices(c) + "; ";
        } catch (Exception e) {
            notices = "feedback notices: not sent e:" + e + "; ";
        }
        if (!isDigestDay(today)) return notices + "feedback digest: not Monday";
        Map<String, Integer> counts = counts(c);
        String text = digest(open(c, DIGEST_MAX), counts.get(NEW), counts.get(IN_PROGRESS), AntwebProps.getDomainApp());
        if (text == null) return notices + "feedback digest: no open answers, nothing sent";
        Emailer.sendMail(AntwebUtil.getAdminEmail(), "AntWeb feedback: answers waiting", text);
        return notices + "feedback digest: sent to " + AntwebUtil.getAdminEmail();
    }
}
