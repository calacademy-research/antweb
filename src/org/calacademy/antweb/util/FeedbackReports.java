package org.calacademy.antweb.util;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;

import org.calacademy.antweb.Group;

/**
 * Reports of something amiss (Brian Fisher, 2026-12-29, decision D-743; it replaces the email link of D-468).
 * The link "See something amiss? Let us know." opens the feedback form (common/feedbackButton.jsp) as a report:
 * an answer whose verdict is "err" and whose comment says what is amiss. It is kept in the table feedback like any
 * answer. For the page of a specimen, a collection or a locality the upload group of the record is kept with it
 * (group_id; a collection or locality of more than one group has none), and the curator of that group, who got the
 * old email, gets a notice: the address of the record on its first line, what was reported, who to answer
 * (Reply-To when the reporter left an address). A report without a group goes to the administrator's address.
 *
 * Nothing is lost when a notice cannot be sent (the mail limits of Emailer.sendNotice, or no mail on this server):
 * the report is saved first, stays without notified_at, and the daily update (runNotices) sends one email a
 * recipient with all that still wait.
 *
 * What bounds the mail a visitor can cause: the human check and MAX_PER_HOUR answers a network (FeedbackAction);
 * the limits of Emailer.sendNotice (a day: to one address and in all), beyond which a report waits for the one
 * daily email; only the curator of a group that owns the record is written to, never an address the visitor names
 * (the visitor's own address is the Reply-To alone). A notice is sent at least once: if marking it fails after the
 * mail went out, the daily email repeats it, which is the safe side of "nothing lost".
 *
 * A curator sees and sets the status of the reports of the own group, nothing else (mayHandle); an administrator
 * sees everything. Tests: FeedbackReportTest, FeedbackReportDbTest, tests/e2e/test_feedback_reports.py.
 */
public final class FeedbackReports {

    private FeedbackReports() {}

    private static final Log s_log = LogFactory.getLog(FeedbackReports.class);

    /** The verdict of a report. */
    public static final String REPORT = "err";

    private static final Pattern RECORD_PAGE = Pattern.compile("^(/[A-Za-z0-9/_-]*?)/?(?:(specimen|specimenImages|bigPicture|bigMap)\\.do \\(([A-Za-z0-9._:-]{1,64})\\)"
        + "|(collection|locality)\\.do \\((" + Feedback.RECORD_CODE_CHARS + "{1," + Feedback.CODE_MAX + "})\\))$");

    /** "specimen CASENT0172015", "collection BLF30605" or "locality GALOKO_520" for the kept page of a record
     *  ("/specimen.do (CASENT0172015)"); "" for any other page. */
    public static String record(String page) {
        String[] r = parts(page);
        return r == null ? "" : r[0] + " " + r[1];
    }

    private static String[] parts(String page) {
        if (page == null) return null;
        Matcher m = RECORD_PAGE.matcher(page.trim());
        if (!m.matches()) return null;
        if (m.group(4) != null) return new String[] {m.group(4), m.group(5)};   // a collection or a locality: its code as written
        return new String[] {"specimen", m.group(3)};
    }

    /** The address that opens the record of a kept page; for any other page the site and its path. */
    public static String link(String page, String site) {
        String base = site == null ? "" : site;
        String[] r = parts(page);
        if (r == null) return base + Feedback.pagePath(page == null ? "" : page.replaceAll(" \\(.*$", ""));
        if ("collection".equals(r[0])) return base + "/collection.do?name=" + Html.url(r[1]);
        if ("locality".equals(r[0])) return base + "/locality.do?code=" + Html.url(r[1]);
        return base + "/specimen.do?code=" + Html.url(r[1]);
    }

    public static String subject(String page) {
        String record = record(page);
        return "AntWeb: something amiss " + (record.isEmpty() ? "on a page" : "with " + record);
    }

    /** The notice of one report. The first line is the address of the record, so one click opens it. */
    public static String notice(String site, int id, String page, String comment, String fromEmail) {
        String record = record(page);
        String from = fromEmail == null ? "" : fromEmail.trim();
        StringBuilder sb = new StringBuilder();
        sb.append(link(page, site)).append("\n\n");
        sb.append("A visitor of AntWeb reports something amiss").append(record.isEmpty() ? " on the page " + page : " with " + record).append(":\n\n");
        sb.append(comment == null ? "" : comment.trim()).append("\n\n");
        if (from.isEmpty()) sb.append("The reporter left no address.\n");
        else sb.append("From: ").append(from).append(" (a reply to this email goes there).\n");
        sb.append("\nThe report is kept on AntWeb as number ").append(id).append(": ").append(site == null ? "" : site)
          .append("/feedback.do\nLog in and set it to Done, with a note, when it is dealt with.\n");
        return sb.toString();
    }

    /** As the list names a verdict: a report is "report". */
    public static String verdictLabel(String verdict) {
        return REPORT.equals(verdict) ? "report" : (verdict == null ? "" : verdict);
    }

    /** True when this login may see this row and set its status: an administrator every row, a curator the
     *  reports of the own upload group. */
    public static boolean mayHandle(boolean isAdmin, int loginGroupId, Map<String, String> row) {
        if (isAdmin) return true;
        if (loginGroupId <= 0 || row == null) return false;
        return REPORT.equals(row.get("verdict")) && String.valueOf(loginGroupId).equals(row.get("group_id"));
    }

    // ---- database ----

    /** The upload group of the record of a kept page: a specimen's own; a collection's or a locality's when all
     *  its specimens are of one group; else 0. */
    public static int groupOf(Connection c, String page) throws SQLException {
        String[] r = parts(page);
        if (r == null) return 0;
        String column = "collection".equals(r[0]) ? "collectioncode" : "locality".equals(r[0]) ? "localitycode" : "code";
        int group = 0;
        try (PreparedStatement p = c.prepareStatement("select distinct access_group from specimen where " + column + " = ? limit 2")) {
            p.setString(1, r[1]);
            try (ResultSet rs = p.executeQuery()) {
                int n = 0;
                while (rs.next()) { group = rs.getInt(1); ++n; }
                if (n != 1) group = 0;
            }
        }
        return Math.max(0, group);
    }

    /** Where the notice of a report of this group goes: the group's curator, else the administrator. */
    public static String recipient(int groupId) {
        try {
            if (groupId > 0) {
                Group group = GroupMgr.getGroup(groupId);
                if (group != null && AmissLink.isAddress(group.getAdminEmail())) return group.getAdminEmail().trim();
            }
            String admin = AntwebUtil.getAdminEmail();
            if (AmissLink.isAddress(admin)) return admin.trim();
        } catch (RuntimeException e) {
            s_log.warn("recipient() group:" + groupId + " e:" + e);
        }
        return AmissLink.FALLBACK;
    }

    /** The name of an upload group for the list; "" when there is none. */
    public static String groupName(String groupId) {
        try {
            int id = Integer.parseInt(groupId == null ? "0" : groupId.trim());
            Group group = id > 0 ? GroupMgr.getGroup(id) : null;
            return group == null || group.getName() == null ? "" : group.getName();
        } catch (RuntimeException e) {
            return "";
        }
    }

    /** Sends the notice of a report just saved and marks it; a notice that cannot be sent now (mail limits, no
     *  mail) leaves the report unmarked for runNotices. Never throws: the report is saved whatever happens here. */
    public static void notifyNow(Connection c, int id, int groupId, Feedback.Entry e) {
        try {
            String site = AntwebProps.getDomainApp();
            String replyTo = e.email.isEmpty() ? null : e.email;
            if (Emailer.sendNotice(recipient(groupId), subject(e.page), notice(site, id, e.page, e.comment, e.email), replyTo))
                markNotified(c, id);
        } catch (Exception ex) {
            s_log.warn("notifyNow() report:" + id + " e:" + ex);
        }
    }

    private static void markNotified(Connection c, int id) throws SQLException {
        try (PreparedStatement p = c.prepareStatement("update " + Feedback.TABLE + " set notified_at = now() where id = ?")) {
            p.setInt(1, id);
            p.executeUpdate();
        }
    }

    /** The daily update's step: the open reports nobody was told of, one email a recipient with all of them (it
     *  does not count against the daily limit of notices, so none is held back twice). Returns a line for
     *  compute.log. */
    public static String runNotices(Connection c) throws SQLException {
        Feedback.ensureSchema(c);
        Map<String, List<String[]>> byRecipient = new LinkedHashMap<>();
        try (PreparedStatement p = c.prepareStatement("select id, group_id, page, comment, email from " + Feedback.TABLE
                + " where verdict = '" + REPORT + "' and notified_at is null and status in ('" + Feedback.NEW + "', '" + Feedback.IN_PROGRESS + "')"
                + " order by id desc limit 2000");   // the newest first, so old ones that cannot be sent never crowd out new ones
             ResultSet r = p.executeQuery()) {
            while (r.next())
                byRecipient.computeIfAbsent(recipient(r.getInt(2)), k -> new ArrayList<>())
                    .add(new String[] {r.getString(1), r.getString(3), r.getString(4), r.getString(5)});
        }
        if (byRecipient.isEmpty()) return "feedback notices: none waiting";
        if (!Emailer.isConfigured()) return "feedback notices: " + byRecipient.size() + " recipients wait, no mail on this server";
        String site = AntwebProps.getDomainApp();
        int sent = 0, reports = 0;
        for (Map.Entry<String, List<String[]>> e : byRecipient.entrySet()) {
            StringBuilder sb = new StringBuilder();
            sb.append(e.getValue().size()).append(" reports of something amiss wait on AntWeb: ").append(site).append("/feedback.do\n");
            for (String[] row : e.getValue())
                sb.append("\n----\n").append(notice(site, Integer.parseInt(row[0]), row[1], row[2], row[3]));
            if (!Emailer.sendNoticeOwnLimit(e.getKey(), "AntWeb: reports of something amiss", sb.toString(), null)) continue;
            ++sent;
            for (String[] row : e.getValue()) { markNotified(c, Integer.parseInt(row[0])); ++reports; }
        }
        return "feedback notices: " + reports + " reports sent to " + sent + " of " + byRecipient.size() + " recipients";
    }
}
