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
 *              page (the path of the page it was given on, no query), login_id (0 when not signed in)
 *
 * Record and undo: db/upgrade/9.6.0/2026-12-19-feedback.sql. Tests: test/.../util/FeedbackTest.java.
 */
public final class Feedback {

    public static final String TABLE = "feedback";
    public static final int COMMENT_MAX = 2000;
    public static final int EMAIL_MAX = 200;
    public static final int PAGE_MAX = 300;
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
            this.verdict = verdict == null ? null : verdict.trim().toLowerCase();
            this.comment = comment == null ? "" : comment.trim();
            this.email = email == null ? "" : email.trim();
            this.page = pagePath(page);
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

    /** The newest answers first, at most limit. Each: id, created, verdict, comment, email, page, login_id. */
    public static List<Map<String, String>> recent(Connection c, int limit) throws SQLException {
        ensureSchema(c);
        List<Map<String, String>> out = new ArrayList<>();
        try (PreparedStatement p = c.prepareStatement("select id, created, verdict, comment, email, page, login_id from "
                + TABLE + " order by id desc limit ?")) {
            p.setInt(1, limit);
            try (ResultSet r = p.executeQuery()) {
                while (r.next()) {
                    Map<String, String> m = new HashMap<>();
                    m.put("id", r.getString(1));
                    m.put("created", r.getString(2));
                    m.put("verdict", r.getString(3));
                    m.put("comment", r.getString(4));
                    m.put("email", r.getString(5));
                    m.put("page", r.getString(6));
                    m.put("login_id", r.getString(7));
                    out.add(m);
                }
            }
        }
        return out;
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
              .append("  ").append(r.get("page"));
            String email = r.get("email");
            if (email != null && !email.isEmpty()) sb.append("  (reply to ").append(email).append(")");
            sb.append("\n");
            String comment = r.get("comment");
            if (comment != null && !comment.isEmpty()) sb.append("    ").append(comment.replace("\n", "\n    ")).append("\n");
        }
        sb.append("\nAll answers: https://www.antweb.org/feedback.do\n");
        return sb.toString();
    }

    /** The answers of the past seven days, newest first. */
    public static List<Map<String, String>> lastWeek(Connection c) throws SQLException {
        ensureSchema(c);
        List<Map<String, String>> out = new ArrayList<>();
        try (PreparedStatement p = c.prepareStatement("select created, verdict, comment, email, page, login_id from " + TABLE
                + " where created >= now() - interval 7 day order by id desc limit 2000")) {
            try (ResultSet r = p.executeQuery()) {
                while (r.next()) {
                    Map<String, String> m = new HashMap<>();
                    m.put("created", r.getString(1));
                    m.put("verdict", r.getString(2));
                    m.put("comment", r.getString(3));
                    m.put("email", r.getString(4));
                    m.put("page", r.getString(5));
                    m.put("login_id", r.getString(6));
                    out.add(m);
                }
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
