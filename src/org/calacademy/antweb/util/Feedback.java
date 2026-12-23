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
 * is emailed per answer, so junk never reaches an inbox.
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
 * Who sent it (2026-12-22): the list and the digest name the person. recent() and lastWeek() read the login's
 * names and email with the answers in one query (a left join on login); fromName, fromEmail, fromText and
 * fromHtml make the text from a row.
 *
 * Record and undo: db/upgrade/9.6.0/2026-12-19-feedback.sql. Tests: test/.../util/FeedbackTest.java.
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
            if (!"yes".equals(verdict) && !"no".equals(verdict)) return "Please say whether this was useful.";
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
        if (!code.isEmpty()) {
            if (SPECIMEN_PAGES.contains(key)) text = path + " (" + code + ")";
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

    public static void ensureSchema(Connection c) throws SQLException {
        try (Statement s = c.createStatement()) {
            s.executeUpdate("create table if not exists " + TABLE + " (id int not null auto_increment primary key,"
                + " created datetime not null, verdict varchar(3) not null, comment varchar(" + COMMENT_MAX + ") not null,"
                + " email varchar(" + EMAIL_MAX + ") not null, page varchar(" + PAGE_MAX + ") not null,"
                + " login_id int not null default 0, key (created)) engine=InnoDB default charset=utf8mb4");
        }
    }

    public static void save(Connection c, Entry e, int loginId) throws SQLException {
        ensureSchema(c);
        try (PreparedStatement p = c.prepareStatement("insert into " + TABLE
                + " (created, verdict, comment, email, page, login_id) values (now(), ?, ?, ?, ?, ?)")) {
            p.setString(1, e.verdict);
            p.setString(2, e.comment);
            p.setString(3, e.email);
            p.setString(4, e.page);
            p.setInt(5, loginId);
            p.executeUpdate();
        }
    }

    /** The answers with who sent them, in one query: the login's names and email come with each row (left join,
     *  so a visitor's answer and one whose login was deleted are still listed). */
    private static final String SELECT_WITH_LOGIN = "select f.id, f.created, f.verdict, f.comment, f.email, f.page, f.login_id,"
        + " l.id, l.first_name, l.last_name, l.name, l.email from " + TABLE + " f left join login l on l.id = f.login_id";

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
        return m;
    }

    /** The newest answers first, at most limit. Each: id, created, verdict, comment, email, page, login_id, and of
     *  the login that sent it: login_found (1, or 0 for a visitor or a deleted login), login_first_name,
     *  login_last_name, login_name, login_email. */
    public static List<Map<String, String>> recent(Connection c, int limit) throws SQLException {
        ensureSchema(c);
        List<Map<String, String>> out = new ArrayList<>();
        try (PreparedStatement p = c.prepareStatement(SELECT_WITH_LOGIN + " order by f.id desc limit ?")) {
            p.setInt(1, limit);
            try (ResultSet r = p.executeQuery()) {
                while (r.next()) out.add(rowWithLogin(r));
            }
        }
        return out;
    }

    // Who sent an answer, from a row of recent() or lastWeek(). No database here: one query brought the names.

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
    // emails the past seven days' answers to the administrator; a week without answers sends nothing.

    /** True on the day the digest goes out (Monday). */
    public static boolean isDigestDay(java.time.LocalDate day) {
        return day.getDayOfWeek() == java.time.DayOfWeek.MONDAY;
    }

    /** The digest's text for these answers (newest first), or null when there are none. */
    public static String digest(List<Map<String, String>> rows) {
        if (rows == null || rows.isEmpty()) return null;
        int yes = 0;
        for (Map<String, String> r : rows) if ("yes".equals(r.get("verdict"))) ++yes;
        StringBuilder sb = new StringBuilder();
        sb.append(rows.size()).append(rows.size() == 1 ? " answer" : " answers").append(" in the past week: ")
          .append(yes).append(" useful, ").append(rows.size() - yes).append(" not useful.\n\n");
        for (Map<String, String> r : rows) {
            sb.append(r.get("created")).append("  ").append("yes".equals(r.get("verdict")) ? "useful" : "not useful")
              .append("  ").append(r.get("page")).append("  from ").append(fromText(r)).append("\n");
            String comment = r.get("comment");
            if (comment != null && !comment.isEmpty()) sb.append("    ").append(comment.replace("\n", "\n    ")).append("\n");
        }
        sb.append("\nAll answers: https://www.antweb.org/feedback.do\n");
        return sb.toString();
    }

    /** The answers of the past seven days, newest first, with who sent them (as recent()). */
    public static List<Map<String, String>> lastWeek(Connection c) throws SQLException {
        ensureSchema(c);
        List<Map<String, String>> out = new ArrayList<>();
        try (PreparedStatement p = c.prepareStatement(SELECT_WITH_LOGIN
                + " where f.created >= now() - interval 7 day order by f.id desc limit 2000")) {
            try (ResultSet r = p.executeQuery()) {
                while (r.next()) out.add(rowWithLogin(r));
            }
        }
        return out;
    }

    /** The daily update's step: on a Monday, email the week's answers; returns a line for compute.log. */
    public static String runDigest(Connection c, java.time.LocalDate today) throws SQLException {
        if (!isDigestDay(today)) return "feedback digest: not Monday";
        String text = digest(lastWeek(c));
        if (text == null) return "feedback digest: no answers this week, nothing sent";
        Emailer.sendMail(AntwebUtil.getAdminEmail(), "AntWeb feedback: the past week", text);
        return "feedback digest: sent to " + AntwebUtil.getAdminEmail();
    }
}
