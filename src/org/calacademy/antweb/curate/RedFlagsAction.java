package org.calacademy.antweb.curate;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import javax.sql.DataSource;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.apache.struts.action.ActionForm;
import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionMapping;

import org.calacademy.antweb.AntwebAction;
import org.calacademy.antweb.Formatter;
import org.calacademy.antweb.Group;
import org.calacademy.antweb.Login;
import org.calacademy.antweb.upload.MessageMgr;
import org.calacademy.antweb.util.*;

/**
 * The "Red-flagged specimens" page (redFlags.do; Brian Fisher, 2026-11-30: list, filter, download; CAS first). Read-only.
 *
 * A specimen is red-flagged at upload when AntWeb's checks find a problem with its data (specimen.flag = 'red', the
 * reason in specimen.issue: coordinates outside the country or the adm1, a genus outside its native bioregion). A
 * red-flagged specimen still has its page but is left out of searches and counts until the data is fixed; maps mark it (D-718).
 * Nothing is fixed here: the curator corrects the source data (TaxonWorks for CAS, the upload file for others) and
 * the next upload clears the flag.
 *
 * Curators see their own group only (a groupId parameter is ignored for them); administrators see the count of every
 * group and can pick one (default: every group). Filter by reason. The list shows the first MAX_ROWS specimens;
 * format=tsv downloads every one, tab-separated, with the same columns. Tests: RedFlagsActionTest (unit),
 * tests/e2e/test_red_flags.py.
 */
public final class RedFlagsAction extends AntwebAction {

    private static final Log s_log = LogFactory.getLog(RedFlagsAction.class);

    public static final int MAX_ROWS = 2000;

    /** One red-flagged specimen. */
    public static final class Row {
        public String code, taxonName, country, adm1, bioregion, issue;
        public Double lat, lon;
        public int groupId;
    }

    public ActionForward execute(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
        ActionForward a = Check.initLogin(request, mapping); if (a != null) return a;
        ActionForward c = Check.curator(request, mapping); if (c != null) return c;

        Login accessLogin = LoginMgr.getAccessLogin(request);
        boolean isAdmin = LoginMgr.isAdmin(accessLogin);
        int groupId = groupId(isAdmin, accessLogin == null ? null : accessLogin.getGroup(), request.getParameter("groupId"));
        String issueParam = cleanIssue(request.getParameter("issue"));
        boolean tsv = "tsv".equals(request.getParameter("format"));

        Connection connection = null;
        String dbMethodName = DBUtil.getDbMethodName("RedFlagsAction.execute()");
        try {
            DataSource dataSource = getDataSource(request, "conPool");
            connection = DBUtil.getConnection(dataSource, dbMethodName);
            Map<String, Integer> byIssue = groupId < 0 ? new LinkedHashMap<>() : countsByIssue(connection, groupId);
            // a reason is one the list holds (review of #425: the stored values decide, not a pattern)
            String issue = issueParam != null && byIssue.containsKey(issueParam) ? issueParam : null;
            if (tsv) {
                List<Row> rows = groupId < 0 ? new ArrayList<>() : rows(connection, groupId, issue, 0);
                response.setContentType("text/tab-separated-values;charset=UTF-8");
                response.setHeader("Content-disposition", "attachment; filename=antweb-red-flags"
                    + (groupId > 0 ? "-group" + groupId : "") + ".tsv");
                response.getWriter().write(tsv(rows));
                return null;
            }
            Map<Integer, Integer> byGroup = isAdmin ? countsByGroup(connection) : new LinkedHashMap<>();
            List<Row> rows = groupId < 0 ? new ArrayList<>() : rows(connection, groupId, issue, MAX_ROWS + 1);

            StringBuilder html = new StringBuilder(HELP);
            html.append(filterForm(isAdmin, byGroup, Math.max(groupId, 0), byIssue, issue));
            html.append("<div class=\"aw-card\" id=\"red-flags-report\">");
            if (groupId < 0) {
                html.append("<p>Your login has no upload group, so there are no specimens to list.</p>");
            } else {
                html.append(summaryHtml(byIssue, groupId));
                html.append(rowsHtml(rows, isAdmin && groupId == 0, groupId, issue));
            }
            html.append("</div>");
            request.setAttribute("html", html.toString());
        } catch (SQLException | java.io.IOException e) {
            s_log.error("execute() e:" + e);
            request.setAttribute("message", "The red-flagged specimens could not be read. Please try again later.");
            return mapping.findForward("message");
        } finally {
            DBUtil.close(connection, this, dbMethodName);
        }
        return mapping.findForward("success");
    }

    /** The group shown: an administrator's choice (0 = every group), a curator's own group (-1: none, nothing shown). */
    public static int groupId(boolean isAdmin, Group own, String param) {
        if (!isAdmin) return (own == null || own.getId() <= 0) ? -1 : own.getId();
        try {
            return param == null || param.isBlank() ? 0 : Math.max(0, Integer.parseInt(param.trim()));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /** The reason asked for, trimmed (at most the column's 128 characters), else null (every reason). execute() keeps it
     *  only when it is one of the stored reasons of the list (countsByIssue). */
    public static String cleanIssue(String issue) {
        if (issue == null || issue.isBlank()) return null;
        String t = issue.trim();
        return t.length() <= 128 ? t : null;
    }

    /** The red-flagged specimens of a group (0: every group), of one reason (null: every reason); limit 0 = all. */
    public static List<Row> rows(Connection connection, int groupId, String issue, int limit) throws SQLException {
        String sql = "select code, taxon_name, country, adm1, decimal_latitude, decimal_longitude, bioregion, issue, access_group"
            + " from specimen where " + org.calacademy.antweb.home.SpecimenDb.redFlagged(null) + (groupId > 0 ? " and access_group = ?" : "") + (issue != null ? " and issue = ?" : "")
            + " order by issue, country, adm1, code" + (limit > 0 ? " limit " + limit : "");
        List<Row> rows = new ArrayList<>();
        try (PreparedStatement stmt = connection.prepareStatement(sql)) {
            int i = 1;
            if (groupId > 0) stmt.setInt(i++, groupId);
            if (issue != null) stmt.setString(i, issue);
            try (ResultSet r = stmt.executeQuery()) {
                while (r.next()) {
                    Row row = new Row();
                    row.code = r.getString(1);
                    row.taxonName = r.getString(2);
                    row.country = r.getString(3);
                    row.adm1 = r.getString(4);
                    double lat = r.getDouble(5);
                    row.lat = r.wasNull() ? null : lat;
                    double lon = r.getDouble(6);
                    row.lon = r.wasNull() ? null : lon;
                    row.bioregion = r.getString(7);
                    row.issue = r.getString(8);
                    row.groupId = r.getInt(9);
                    rows.add(row);
                }
            }
        }
        return rows;
    }

    /** Red-flagged specimens of a group (0: every group) by reason, the largest first. */
    public static Map<String, Integer> countsByIssue(Connection connection, int groupId) throws SQLException {
        String sql = "select coalesce(issue, '') i, count(*) n from specimen where " + org.calacademy.antweb.home.SpecimenDb.redFlagged(null) + (groupId > 0 ? " and access_group = ?" : "")
            + " group by i order by n desc, i";
        Map<String, Integer> out = new LinkedHashMap<>();
        try (PreparedStatement stmt = connection.prepareStatement(sql)) {
            if (groupId > 0) stmt.setInt(1, groupId);
            try (ResultSet r = stmt.executeQuery()) {
                while (r.next()) out.put(r.getString(1), r.getInt(2));
            }
        }
        return out;
    }

    /** Red-flagged specimens by group, the largest first (administrators' group list). */
    public static Map<Integer, Integer> countsByGroup(Connection connection) throws SQLException {
        Map<Integer, Integer> out = new LinkedHashMap<>();
        try (PreparedStatement stmt = connection.prepareStatement(
                "select access_group, count(*) n from specimen where " + org.calacademy.antweb.home.SpecimenDb.redFlagged(null) + " and access_group is not null"
                + " group by access_group order by n desc, access_group");
             ResultSet r = stmt.executeQuery()) {
            while (r.next()) out.put(r.getInt(1), r.getInt(2));
        }
        return out;
    }

    /** The reason as the specimen page and the upload report say it (MessageMgr), or "(no reason recorded)". */
    static String reason(String issue) {
        if (issue == null || issue.isEmpty()) return "(no reason recorded)";
        String heading = MessageMgr.getMessageDisplay(issue);
        return heading == null ? issue : heading.replaceAll("<[^>]*>", "");
    }

    public static final String TSV_HEADER = "code\ttaxon_name\tcountry\tadm1\tdecimal_latitude\tdecimal_longitude\tbioregion\treason\tgroup_id\n";

    /** Every row, tab-separated; tabs and line breaks inside a value become spaces. */
    public static String tsv(List<Row> rows) {
        StringBuilder b = new StringBuilder(TSV_HEADER);
        for (Row r : rows) {
            b.append(cell(r.code)).append('\t').append(cell(r.taxonName)).append('\t').append(cell(r.country)).append('\t')
             .append(cell(r.adm1)).append('\t').append(r.lat == null ? "" : r.lat).append('\t').append(r.lon == null ? "" : r.lon)
             .append('\t').append(cell(r.bioregion)).append('\t').append(cell(reason(r.issue))).append('\t').append(r.groupId).append('\n');
        }
        return b.toString();
    }

    /** A value for the file: tabs and line breaks become spaces; a value that a spreadsheet would read as a formula
     *  (=, +, -, @ first) gets a ' in front (review of #425: the values come from upload files). */
    public static String cell(String s) {
        if (s == null) return "";
        String v = s.replaceAll("[\\t\\r\\n\\x0B\\x0C\\x1C-\\x1E\\x85\\u2028\\u2029]+", " ");
        return !v.isEmpty() && "=+-@".indexOf(v.charAt(0)) >= 0 ? "'" + v : v;
    }

    public static final String HELP = ReportHelp.box(
        "Specimens that AntWeb red-flagged when they were uploaded, and why: coordinates outside the stated country or adm1, "
            + "or a genus recorded outside the bioregions where it is native. Curators see their own group's specimens; "
            + "administrators see every group.",
        "A red-flagged specimen keeps its page, but it is left out of searches, lists and species and place counts (maps mark it) until "
            + "its data is corrected, so one wrong coordinate or place name can hide a real record.",
        "Correct the data where it comes from (TaxonWorks for CAS, your upload file for other collections); the next upload "
            + "clears the flag. Nothing is changed on this page. \"Download\" gives the whole list as a tab-separated file "
            + "(opens in Excel).");

    static String filterForm(boolean isAdmin, Map<Integer, Integer> byGroup, int groupId, Map<String, Integer> byIssue, String issue) {
        String domainApp = AntwebProps.getDomainApp();
        StringBuilder b = new StringBuilder("<form method=\"get\" action=\"" + domainApp + "/redFlags.do\" class=\"aw-card aw-row\" id=\"red-flags-filter\">");
        if (isAdmin) {
            b.append("Group: <select name=\"groupId\" aria-label=\"Group\"><option value=\"0\">All groups</option>");
            for (Map.Entry<Integer, Integer> e : byGroup.entrySet()) {
                b.append("<option value=\"").append(e.getKey()).append("\"").append(e.getKey() == groupId ? " selected" : "").append(">")
                 .append(Html.esc(NameUpdatesAction.groupName(e.getKey()))).append(" (").append(Formatter.commaFormat(e.getValue())).append(")</option>");
            }
            b.append("</select> ");
        }
        b.append("Reason: <select name=\"issue\" aria-label=\"Reason\"><option value=\"\">Every reason</option>");
        for (Map.Entry<String, Integer> e : byIssue.entrySet()) {
            if (e.getKey().isEmpty()) continue;
            b.append("<option value=\"").append(Html.escAttr(e.getKey())).append("\"").append(e.getKey().equals(issue) ? " selected" : "").append(">")
             .append(Html.esc(reason(e.getKey()))).append("</option>");
        }
        b.append("</select> <input type=\"submit\" value=\"Show\"></form>");
        return b.toString();
    }

    static String summaryHtml(Map<String, Integer> byIssue, int groupId) {
        int total = 0;
        for (int n : byIssue.values()) total += n;
        StringBuilder b = new StringBuilder("<h2>")
            .append(groupId > 0 ? Html.esc(NameUpdatesAction.groupName(groupId)) : "All groups").append(": ")
            .append(Formatter.commaFormat(total)).append(total == 1 ? " red-flagged specimen" : " red-flagged specimens").append("</h2>");
        if (total == 0) return b.append("<p>None. Nothing to do.</p>").toString();
        b.append("<table class=\"aw-table\" id=\"red-flags-by-reason\"><tr><th>Reason</th><th>Specimens</th></tr>");
        for (Map.Entry<String, Integer> e : byIssue.entrySet()) {
            b.append("<tr><td>").append(Html.esc(reason(e.getKey()))).append("</td><td>")
             .append(Formatter.commaFormat(e.getValue())).append("</td></tr>");
        }
        return b.append("</table>").toString();
    }

    public static String rowsHtml(List<Row> rows, boolean showGroup, int groupId, String issue) {
        if (rows.isEmpty()) return "";
        String domainApp = AntwebProps.getDomainApp();
        // the reason URL-encoded, the whole address escaped once (review of #425)
        String download = domainApp + "/redFlags.do?format=tsv" + (groupId > 0 ? "&groupId=" + groupId : "")
            + (issue != null ? "&issue=" + java.net.URLEncoder.encode(issue, java.nio.charset.StandardCharsets.UTF_8) : "");
        StringBuilder b = new StringBuilder("<p><a href=\"").append(Html.escAttr(download)).append("\" id=\"red-flags-download\">Download</a>")
            .append(" (every specimen of this list, tab-separated)");
        if (rows.size() > MAX_ROWS) b.append(". The first ").append(Formatter.commaFormat(MAX_ROWS)).append(" are shown below.");
        b.append("</p><table class=\"aw-table\" id=\"red-flags-list\"><tr><th>Specimen</th><th>Name</th><th>Country</th><th>Adm1</th>")
         .append("<th>Latitude, longitude</th><th>Bioregion</th><th>Reason</th>").append(showGroup ? "<th>Group</th>" : "").append("</tr>");
        int n = 0;
        for (Row r : rows) {
            if (++n > MAX_ROWS) break;
            b.append("<tr><td><a href=\"").append(Html.escAttr(domainApp + "/specimen.do?code="
                + java.net.URLEncoder.encode(r.code == null ? "" : r.code, java.nio.charset.StandardCharsets.UTF_8))).append("\">").append(Html.esc(r.code)).append("</a></td>")
             .append("<td>").append(Html.esc(r.taxonName)).append("</td>")
             .append("<td>").append(Html.esc(r.country)).append("</td>")
             .append("<td>").append(Html.esc(r.adm1)).append("</td>")
             .append("<td>").append(r.lat == null || r.lon == null ? "" : r.lat + ", " + r.lon).append("</td>")
             .append("<td>").append(Html.esc(r.bioregion)).append("</td>")
             .append("<td>").append(Html.esc(reason(r.issue))).append("</td>")
             .append(showGroup ? "<td>" + Html.esc(r.groupId > 0 ? NameUpdatesAction.groupName(r.groupId) : "(no group)") + "</td>" : "").append("</tr>");
        }
        return b.append("</table>").toString();
    }
}
