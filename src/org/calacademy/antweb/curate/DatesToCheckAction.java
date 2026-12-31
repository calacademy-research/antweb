package org.calacademy.antweb.curate;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.Arrays;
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
import org.calacademy.antweb.Login;
import org.calacademy.antweb.Taxon;
import org.calacademy.antweb.upload.CheckedDates;
import org.calacademy.antweb.util.*;

/**
 * The page "Dates of 1905 to check" (datesToCheck.do; Brian Fisher, 2026-12-29, D-742): every date of 1905 of a group's
 * specimens that a spreadsheet may have made from a year, the likeliest wrong first, with a tick box. "Checked, right"
 * keeps a date off the later upload reports until the date itself changes; a mark can be taken back. format=tsv gives
 * the same sheet as a file. Curators work on their own group only (a groupId parameter is ignored for them);
 * administrators pick a group. Only marks are written (CheckedDates), never a specimen.
 * Tests: CheckedDatesTest, CheckedDatesDbTest, tests/e2e/test_dates_to_check.py.
 */
public final class DatesToCheckAction extends AntwebAction {

    private static final Log s_log = LogFactory.getLog(DatesToCheckAction.class);

    private static final String FLASH = "datesToCheckFlash";
    /** Dates shown with a tick box; the download has every one. */
    static final int MAX_ROWS = 500;

    public ActionForward execute(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
        ActionForward a = Check.initLogin(request, mapping); if (a != null) return a;
        ActionForward c = Check.curator(request, mapping); if (c != null) return c;

        Login accessLogin = LoginMgr.getAccessLogin(request);
        boolean isAdmin = LoginMgr.isAdmin(accessLogin);
        int groupId = RedFlagsAction.groupId(isAdmin, accessLogin.getGroup(), request.getParameter("groupId"));

        Connection connection = null;
        String dbMethodName = DBUtil.getDbMethodName("DatesToCheckAction.execute()");
        try {
            DataSource dataSource = getDataSource(request, "conPool");
            connection = DBUtil.getConnection(dataSource, dbMethodName);
            CheckedDates dates = new CheckedDates(connection);
            if (HttpUtil.isPost(request)) {
                request.getSession().setAttribute(FLASH, save(request, dates, groupId, accessLogin));
                return new ActionForward("/datesToCheck.do" + (isAdmin && groupId > 0 ? "?groupId=" + groupId : ""), true);
            }
            List<CheckedDates.Row> rows = dates.rows(groupId);
            if ("tsv".equals(request.getParameter("format"))) {
                response.setContentType("text/tab-separated-values;charset=UTF-8");
                response.setHeader("Content-disposition", "attachment; filename=antweb-dates-of-1905" + (groupId > 0 ? "-group" + groupId : "") + ".tsv");
                response.getWriter().write(tsv(rows));
                return null;
            }
            String said = (String) request.getSession().getAttribute(FLASH);
            request.getSession().removeAttribute(FLASH);
            StringBuilder html = new StringBuilder(HELP);
            // the group list reads the whole specimen table: only where a group is to be chosen
            if (isAdmin && groupId == 0) html.append(groupForm(dates.countsByGroup()));
            if (isAdmin && groupId > 0) html.append("<p><a id=\"dates-other-group\" href=\"" + Html.escAttr(AntwebProps.getDomainApp()) + "/datesToCheck.do\">Choose another group</a></p>");
            if (groupId < 0) html.append("<div class=\"aw-card\"><p>Your login has no upload group, so there are no dates to list.</p></div>");
            else if (groupId > 0) html.append(sheetHtml(rows, groupId, said, Csrf.field(request), AntwebProps.getDomainApp()));
            request.setAttribute("html", html.toString());
        } catch (SQLException | java.io.IOException e) {
            s_log.error("execute() e:" + e);
            request.setAttribute("message", "The dates to check could not be read or saved. Please try again later.");
            return mapping.findForward("message");
        } finally {
            DBUtil.close(connection, this, dbMethodName);
        }
        return mapping.findForward("success");
    }

    /** The POST of the form (its token is checked by SessionRequestFilter): one sentence for the page and admin.log. */
    private static String save(HttpServletRequest request, CheckedDates dates, int groupId, Login login) throws SQLException {
        String[] ticked = request.getParameterValues("date");
        boolean takeBack = "takeBack".equals(request.getParameter("do"));
        if (groupId <= 0) return "Nothing was changed: please choose a group.";
        if (ticked == null || ticked.length == 0) return "Nothing was changed: please tick the dates first.";
        int n = takeBack ? dates.takeBack(groupId, Arrays.asList(ticked)) : dates.mark(groupId, Arrays.asList(ticked), login.getName());
        String sentence = savedSentence(n, takeBack);
        LogMgr.appendLog("admin.log", "datesToCheck by " + login.getName() + " (id " + login.getId() + "), group " + groupId + ": " + sentence, true);
        return sentence;
    }

    static String savedSentence(int n, boolean takenBack) {
        if (n == 0) return "Nothing was changed.";
        if (takenBack) return count(n, "mark") + " taken back. The next upload report lists " + (n == 1 ? "the date" : "the dates") + " again.";
        return count(n, "date") + " marked \"Checked, right\". Later upload reports do not list " + (n == 1 ? "it" : "them") + " as a date in 1905 again unless the date changes.";
    }

    private static String count(int n, String what) { return Formatter.commaFormat(n) + " " + what + (n == 1 ? "" : "s"); }

    public static final String HELP = ReportHelp.box(
        "Dates of 1905 in your uploads that may be a year changed by a spreadsheet: a cell with only the year 1940, shown as a date, "
            + "becomes 23 April 1905. The dates that are most likely wrong come first, with the reason.",
        "A wrong date puts a specimen in the wrong year on its page, in searches and in downloads. A date you have checked should not be "
            + "listed at every upload.",
        "Compare each date with the label. If it is right, tick it and press \"Checked, right\": it is not listed as a date in 1905 again unless "
            + "the date changes. If it is wrong, correct it where the data comes from (TaxonWorks for CAS, your upload file for other collections); "
            + "the next upload brings the correction. Nothing in a specimen record is changed on this page.");

    static String groupForm(Map<Integer, Integer> byGroup) {
        StringBuilder b = new StringBuilder("<form method=\"get\" action=\"" + AntwebProps.getDomainApp() + "/datesToCheck.do\" class=\"aw-card aw-row\" id=\"dates-filter\">"
            + "Group: <select name=\"groupId\" aria-label=\"Group\"><option value=\"0\">Choose a group</option>");
        for (Map.Entry<Integer, Integer> e : byGroup.entrySet()) {
            b.append("<option value=\"").append(e.getKey()).append("\">")
             .append(Html.esc(NameUpdatesAction.groupName(e.getKey()))).append(" (").append(count(e.getValue(), "specimen")).append(")</option>");
        }
        return b.append("</select> <input type=\"submit\" value=\"Show\"></form>").toString();
    }

    static String likelihood(int likelihood) {
        switch (likelihood) {
            case CheckedDates.DOES_NOT_FIT: return "Does not fit the specimen's other dates";
            case CheckedDates.PROBABLY_WRONG: return "Probably wrong";
            case CheckedDates.MAY_BE_RIGHT: return "May be right";
            default: return "Not known";
        }
    }

    /** The sheet of one group: the open dates with "Checked, right", then the marked ones with "Take back". No database. */
    public static String sheetHtml(List<CheckedDates.Row> rows, int groupId, String said, String csrf, String domainApp) {
        List<CheckedDates.Row> open = new java.util.ArrayList<>(), done = new java.util.ArrayList<>();
        for (CheckedDates.Row r : rows) (r.checkedBy == null ? open : done).add(r);
        StringBuilder b = new StringBuilder("<div class=\"aw-card\" id=\"dates-to-check\"><h2>").append(Html.esc(NameUpdatesAction.groupName(groupId)))
            .append(": ").append(count(open.size(), "date")).append(" to check</h2>");
        if (said != null) b.append("<p id=\"dates-saved\" role=\"status\"><b>").append(Html.esc(said)).append("</b></p>");
        if (!rows.isEmpty()) b.append("<p><a id=\"dates-download\" href=\"").append(Html.escAttr(domainApp + "/datesToCheck.do?format=tsv&groupId=" + groupId))
            .append("\">Download</a> (every date below, tab-separated; opens in Excel)</p>");
        if (open.isEmpty()) b.append("<p>No dates to check.</p>");
        else table(b, open, "dates-open", groupId, "mark", "Checked, right", csrf, domainApp);
        b.append("</div>");
        if (!done.isEmpty()) {
            b.append("<details class=\"aw-card\" id=\"dates-done\"><summary>").append(count(done.size(), "date")).append(" checked, right</summary>")
             .append("<p>The upload report no longer lists these, unless the date changes.</p>");
            table(b, done, "dates-checked", groupId, "takeBack", "Take the mark back", csrf, domainApp);
            b.append("</details>");
        }
        return b.toString();
    }

    private static void table(StringBuilder b, List<CheckedDates.Row> rows, String id, int groupId, String action, String button, String csrf, String domainApp) {
        boolean marked = "takeBack".equals(action);
        b.append("<form method=\"post\" action=\"").append(domainApp).append("/datesToCheck.do\">").append(csrf)
         .append("<input type=\"hidden\" name=\"groupId\" value=\"").append(groupId).append("\"><input type=\"hidden\" name=\"do\" value=\"").append(action).append("\">");
        if (rows.size() > MAX_ROWS) b.append("<p>The first ").append(MAX_ROWS).append(" of ").append(Formatter.commaFormat(rows.size())).append(" are shown; the download has every one.</p>");
        String submit = "<p><input type=\"submit\" class=\"aw-btn\" value=\"" + button + "\"> for the ticked dates</p>";
        b.append(submit).append("<div class=\"aw-table-wrap\"><table class=\"aw-table\" id=\"").append(id).append("\"><tr><th></th><th>Specimen</th><th>Name</th><th>Date</th><th>In your file</th>")
         .append("<th>Year it may be</th><th>Is it wrong?</th><th>Collected by</th><th>Determined by</th><th>Place</th>").append(marked ? "<th>Checked</th>" : "").append("</tr>");
        int n = 0;
        for (CheckedDates.Row r : rows) {
            if (++n > MAX_ROWS) break;
            String what = CheckedDates.label(r.field) + " of " + (r.code == null ? "" : r.code.toUpperCase(java.util.Locale.ROOT));
            b.append("<tr><td><input type=\"checkbox\" name=\"date\" value=\"").append(Html.escAttr(r.key())).append("\" aria-label=\"").append(Html.escAttr(what)).append("\"></td>")
             .append("<td><a href=\"").append(domainApp).append("/specimen.do?code=").append(Html.url(r.code)).append("\">").append(Html.esc(r.code == null ? "" : r.code.toUpperCase(java.util.Locale.ROOT))).append("</a></td>")
             .append("<td><i>").append(Html.esc(r.taxonName == null ? "" : Taxon.getPrettyTaxonName(r.taxonName))).append("</i></td>")
             .append("<td>").append(CheckedDates.label(r.field)).append(": ").append(Html.esc(DateUtil.longDate(r.date))).append("</td>")
             .append("<td>").append(Html.esc(r.asWritten)).append("</td><td>").append(r.year).append("</td>")
             .append("<td>").append(likelihood(r.likelihood)).append(". ").append(Html.esc(r.reason)).append("</td>")
             .append("<td>").append(Html.esc(text(r.collectedBy))).append("</td><td>").append(Html.esc(text(r.determinedBy))).append("</td>")
             .append("<td>").append(Html.esc(place(r))).append("</td>");
            if (marked) b.append("<td>").append(Html.esc(text(r.checkedBy) + ", " + text(r.checkedOn))).append("</td>");
            b.append("</tr>");
        }
        b.append("</table></div>").append(submit).append("</form>");
    }

    private static String text(String s) { return s == null ? "" : s; }

    private static String place(CheckedDates.Row r) { return text(r.country) + (text(r.adm1).isEmpty() ? "" : ": " + r.adm1); }

    public static final String TSV_HEADER = "code\ttaxon_name\tdate_field\tdate\tdate_in_file\tyear_it_may_be\tis_it_wrong\treason\tcollected_by\tdetermined_by\tcountry\tadm1\tchecked_right_by\tchecked_on\n";

    /** Every date of the sheet, tab-separated (cells as in the red-flag download: no tab, no line break, no formula). */
    public static String tsv(List<CheckedDates.Row> rows) {
        StringBuilder b = new StringBuilder(TSV_HEADER);
        for (CheckedDates.Row r : rows) {
            String[] cells = {r.code, r.taxonName, CheckedDates.label(r.field), r.date, r.asWritten, String.valueOf(r.year), likelihood(r.likelihood), r.reason,
                r.collectedBy, r.determinedBy, r.country, r.adm1, r.checkedBy, r.checkedOn};
            for (int i = 0; i < cells.length; i++) b.append(i == 0 ? "" : "\t").append(RedFlagsAction.cell(cells[i]));
            b.append('\n');
        }
        return b.toString();
    }
}
