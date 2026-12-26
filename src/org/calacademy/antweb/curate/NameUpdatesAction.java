package org.calacademy.antweb.curate;

import java.sql.Connection;
import java.sql.SQLException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.List;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import javax.sql.DataSource;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.apache.struts.action.ActionForm;
import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionMapping;

import org.calacademy.antweb.AntwebAction;
import org.calacademy.antweb.Group;
import org.calacademy.antweb.Login;
import org.calacademy.antweb.Taxon;
import org.calacademy.antweb.upload.SharedNameChoices;
import org.calacademy.antweb.upload.SharedNameReport;
import org.calacademy.antweb.upload.SharedNames;
import org.calacademy.antweb.upload.UploadNameReasons;
import org.calacademy.antweb.upload.SpecimenNameUpdate;
import org.calacademy.antweb.upload.SpecimenNameUpdateDb;
import org.calacademy.antweb.util.*;

/**
 * The "Name updates" page (nameUpdates.do): the specimens the nightly name update (SpecimenNameUpdate)
 * moved to the current valid name, or would move (report mode, Preview). Read-only.
 *
 * Curators see their own group only (a groupId parameter is ignored for them); administrators see all
 * groups, can pick one, and get the "Preview now (report only)" button, which runs the step at once
 * in report mode (utilData.do?action=specimenNameUpdatePreview, POST). Newest run first; filters by
 * group and by date (from, to). Each line is "old name -> new name" with the same links as the
 * upload report's "Recognized invalid species" section, the reason with AntCat's reference (linked to
 * the AntCat page of the taxon whose history gave it; NameUpdateReason), the number of specimens and
 * their codes. Rows recorded before the reason existed show the AntCat status of the old name.
 * Lists of the latest run come first: "Needs the curator's decision" (names shared by two or more
 * AntCat taxa) and, collapsed, "Not moved: filed under a name AntCat calls valid" (keptValidHtml) and
 * "Not moved: genus not in AntCat" (noGenusHtml, 2026-11-03) and "Not moved: combination not in AntCat"
 * (noCombinationHtml, with the list for the AntCat editors, 2026-11-03).
 * choose=(name): the page where a curator says which species a shared name means (chooseHtml, POST; SharedNameChoices,
 * 2026-12-25, D-693), for the curator's own group; it writes choices, never a specimen.
 */
public final class NameUpdatesAction extends AntwebAction {

    private static final Log s_log = LogFactory.getLog(NameUpdatesAction.class);

    public static final int MAX_RUNS = 30;

    public ActionForward execute(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
        ActionForward a = Check.initLogin(request, mapping); if (a != null) return a;
        ActionForward c = Check.curator(request, mapping); if (c != null) return c;

        Login accessLogin = LoginMgr.getAccessLogin(request);
        boolean isAdmin = LoginMgr.isAdmin(accessLogin);

        int groupId = 0;
        if (isAdmin) {
            try {
                String g = request.getParameter("groupId");
                if (g != null && !g.isBlank()) groupId = Integer.parseInt(g.trim());
            } catch (NumberFormatException e) {
                groupId = 0;
            }
        } else {
            Group group = accessLogin.getGroup();
            // -1: a curator without a group sees nothing (0 would mean every group)
            groupId = (group == null || group.getId() <= 0) ? -1 : group.getId();
        }
        String from = SpecimenNameUpdateDb.day(request.getParameter("from"));
        String to = SpecimenNameUpdateDb.day(request.getParameter("to"));

        Connection connection = null;
        String dbMethodName = DBUtil.getDbMethodName("NameUpdatesAction.execute()");
        try {
            DataSource dataSource = getDataSource(request, "conPool");
            connection = DBUtil.getConnection(dataSource, dbMethodName);
            // one shared name: the curator says which species it means (Brian Fisher, 25 Dec 2026, D-693)
            String choose = request.getParameter("choose");
            if (choose != null && !choose.isBlank() && groupId > 0) {
                SharedNameChoices choices = new SharedNameChoices(connection);
                SharedNames names = SharedNames.load(connection);
                if (HttpUtil.isPost(request)) {
                    String sentence = saveChoice(request, choices, names, groupId, choose, accessLogin);
                    request.getSession().setAttribute(FLASH, sentence);
                    return new ActionForward("/nameUpdates.do?choose=" + Html.url(choose) + "&groupId=" + groupId, true);
                }
                String said = (String) request.getSession().getAttribute(FLASH);
                request.getSession().removeAttribute(FLASH);
                request.setAttribute("html", chooseHtml(choose, groupId, choices.ready(), choices.choices(names, choose),
                    choices.rows(groupId, choose), said, Csrf.field(request), AntwebProps.getDomainApp()));
                return mapping.findForward("success");
            }
            SpecimenNameUpdateDb db = new SpecimenNameUpdateDb(connection);
            List<SpecimenNameUpdateDb.Run> runs = groupId < 0 ? new ArrayList<>() : db.getRuns(groupId, from, to, MAX_RUNS);
            List<SpecimenNameUpdateDb.Line> lines = groupId < 0 ? new ArrayList<>() : db.getLines(groupId, runs);
            List<SpecimenNameUpdateDb.Line> shared = groupId < 0 ? new ArrayList<>() : db.getShared(groupId);
            List<SpecimenNameUpdateDb.Line> keptValid = groupId < 0 ? new ArrayList<>() : db.getKeptValid(groupId);
            List<SpecimenNameUpdateDb.Line> noGenus = groupId < 0 ? new ArrayList<>() : db.getNoGenus(groupId);
            List<SpecimenNameUpdateDb.Line> noCombination = groupId < 0 ? new ArrayList<>() : db.getNoCombination(groupId);
            List<Integer> groupIds = isAdmin ? db.getGroupIds() : new ArrayList<>();

            StringBuilder html = new StringBuilder();
            html.append(HELP);
            if (isAdmin) html.append(adminBox(request, SpecimenNameUpdate.readSettings()));
            html.append(filterForm(isAdmin, groupIds, Math.max(groupId, 0), from, to));
            // The report in one card (tool-page look, common/tools.css).
            html.append("<div class=\"aw-card\" id=\"name-updates-report\">");
            html.append(sharedHtml(shared, AntwebProps.getDomainApp(), shared.isEmpty() ? SharedNames.none() : SharedNames.load(connection)));
            html.append(keptValidHtml(keptValid, AntwebProps.getDomainApp()));
            html.append(noGenusHtml(noGenus, AntwebProps.getDomainApp()));
            html.append(noCombinationHtml(noCombination, groupId == 0 ? db.getCombinationsForAntcat() : null, AntwebProps.getDomainApp()));
            html.append(linesHtml(runs, lines, AntwebProps.getDomainApp()));
            html.append("</div>");
            request.setAttribute("html", html.toString());
        } catch (SQLException e) {
            s_log.error("execute() e:" + e);
            request.setAttribute("message", "The name updates could not be read. Please try again later.");
            return mapping.findForward("message");
        } finally {
            DBUtil.close(connection, this, dbMethodName);
        }
        return mapping.findForward("success");
    }

    public static final String HELP = ReportHelp.box(
        "Specimens that AntWeb moved to another name because AntCat changed a name after the specimens were uploaded: "
            + "for example a species that AntCat has since made a synonym, or moved to another genus. "
            + "Each night, after the AntCat names are loaded (05:00 Pacific), AntWeb applies the rule every specimen upload uses: "
            + "a specimen uploaded under a name that is no longer valid is filed under the current valid name. "
            + "The name in the curator's file is kept and shown on the specimen page as \"Uploaded As\". "
            + "A line reads: old name -> new name, why (from AntCat's taxonomic history, for example \"synonym: junior synonym of "
            + "Strumigenys pilinasis (Booher 2019)\", with the publication linked to the AntCat page it comes from), and the specimens. "
            + "\"Valid again\" means AntCat restored the name in the curator's file, so the specimens go back to it. "
            + "\"Would change (report only)\" lists what the step would do; nothing has been changed for those.",
        "Without this, a specimen whose name AntCat changed after the upload drops out of both species pages (the old and the "
            + "valid one) and its counts and maps stay under the old name until the group uploads its data again.",
        "Usually nothing: the counts, lists and maps follow by the end of the daily update (about 8 AM). If a move looks wrong, "
            + "check the name in AntCat first. If the identification itself is out of date, correct it in TaxonWorks (CAS) or in "
            + "your upload file; the next upload or daily update uses it. Morphospecies and indets are never moved, nor are "
            + "specimens whose name belongs to two or more AntCat taxa (homonyms and the like): those are listed under \"Needs the curator's decision\". "
            + "Specimens filed under a name AntCat calls valid are not moved either; they are listed under "
            + "\"Not moved: filed under a name AntCat calls valid\".");

    static String adminBox(HttpServletRequest request, SpecimenNameUpdate.Settings settings) {
        String domainApp = AntwebProps.getDomainApp();
        return "<div class=\"aw-card aw-admin\" id=\"name-updates-admin\">"
            + "<p><b>Setting on this server:</b> " + Html.esc(settings.mode)
            + (settings.note != null ? " (" + Html.esc(settings.note) + ")" : "")
            + ", maxChanges " + settings.maxChanges
            + ". File etc/name-update.properties: mode=off, report or apply. In apply mode the daily update changes nothing "
            + "if more than maxChanges specimens would move; they are then listed here as \"would change\".</p>"
            + "<form method=\"post\" action=\"" + domainApp + "/utilData.do\" style=\"margin:4px 0\">" + Csrf.field(request)
            + "<input type=\"hidden\" name=\"action\" value=\"specimenNameUpdatePreview\">"
            + "<input type=\"submit\" value=\"Preview now (report only)\"> "
            + "Runs the name update now in report mode, whatever the setting: lists what would change, changes no specimen, "
            + "and replaces the previous preview. Takes about a minute; then come back to this page.</form>"
            + "</div>";
    }

    static String filterForm(boolean isAdmin, List<Integer> groupIds, int groupId, String from, String to) {
        StringBuilder b = new StringBuilder("<form method=\"get\" action=\"" + AntwebProps.getDomainApp() + "/nameUpdates.do\" class=\"aw-card aw-row\" id=\"name-updates-filter\">");
        if (isAdmin) {
            b.append("Group: <select name=\"groupId\" aria-label=\"Group\"><option value=\"0\">All groups</option>");
            for (Integer id : groupIds) {
                b.append("<option value=\"").append(id).append("\"").append(id == groupId ? " selected" : "").append(">")
                 .append(Html.esc(groupName(id))).append("</option>");
            }
            b.append("</select> ");
        }
        b.append("From: <input type=\"date\" name=\"from\" value=\"").append(from == null ? "" : Html.escAttr(from)).append("\" aria-label=\"From\"> ");
        b.append("To: <input type=\"date\" name=\"to\" value=\"").append(to == null ? "" : Html.escAttr(to)).append("\" aria-label=\"To\"> ");
        b.append("<input type=\"submit\" value=\"Show\"></form>");
        return b.toString();
    }

    static String groupName(int groupId) {
        try {
            Group g = GroupMgr.getGroup(groupId);
            if (g != null && g.getName() != null) return g.getName();
        } catch (RuntimeException e) {
            // not loaded
        }
        return "Group " + groupId;
    }

    /** One upload-report style line: old -> new with the links of Taxon.makeDescriptionLink. */
    public static String nameLine(String oldName, String newName) {
        return Taxon.makeDescriptionLink(oldName) + " -> " + Taxon.makeDescriptionLink(newName);
    }

    /**
     * "Needs the curator's decision": specimens the nightly step did not move because their name belongs
     * to two or more AntCat taxa (latest run), per group, with the candidates and the codes.
     */
    /** Section headings (Needs the curator's decision, each run): the site's h3 is small and grey; these are green
     *  like the group names (h4) and larger, so the sections stand out the same way (Brian, 2026-10-20). */
    static final String SECTION_STYLE = "color:#a3c76d;font-size:16px;font-weight:bold;margin:18px 0 6px";

    public static String sharedHtml(List<SpecimenNameUpdateDb.Line> lines, String domainApp) {
        return sharedHtml(lines, domainApp, SharedNames.none());
    }

    /**
     * shared: the names shared by two or more AntCat taxa as the nightly step and the upload read them
     * (SharedNames.load); each line is SharedNameReport.line(), the same text as the upload report's
     * "Needs the curator's decision" section, followed by the specimens.
     */
    public static String sharedHtml(List<SpecimenNameUpdateDb.Line> lines, String domainApp, SharedNames shared) {
        if (lines.isEmpty()) return "";
        StringBuilder b = new StringBuilder("<h3 style=\"" + SECTION_STYLE + "\">" + SharedNameReport.HEADING + "</h3>"
            + "<p>" + SharedNameReport.EXPLANATION + "</p>");   // constants, plain text
        int lastGroup = Integer.MIN_VALUE;
        boolean open = false;
        for (SpecimenNameUpdateDb.Line line : lines) {
            if (line.groupId != lastGroup) {
                if (open) b.append("</ul>");
                b.append("<h4>").append(Html.esc(groupName(line.groupId))).append("</h4><ul>");
                open = true;
                lastGroup = line.groupId;
            }
            b.append("<li class=\"name-update-shared\">").append(SharedNameReport.line(line.oldName, line.uploadedName, shared, line.reason));
            appendCodes(b, line, domainApp);
            b.append(SharedNameChoices.linkHtml(line.uploadedName == null || line.uploadedName.isEmpty() ? line.oldName : line.uploadedName, line.groupId));
            b.append("</li>");
        }
        if (open) b.append("</ul>");
        return b.toString();
    }

    // ---------------------------------------------------------------- which species a shared name means (D-693)

    private static final String FLASH = "nameUpdatesFlash";
    /** Specimens listed with a tick box; the button for all of them has no limit. */
    static final int MAX_CHOICE_ROWS = 1000;

    /** The POST of the form (its token is checked by SessionRequestFilter): one sentence for the page and admin.log. */
    private static String saveChoice(HttpServletRequest request, SharedNameChoices choices, SharedNames names, int groupId, String taxonName, Login login) throws SQLException {
        String[] ticked = request.getParameterValues("code");
        boolean all = "all".equals(request.getParameter("which")) && (ticked == null || ticked.length == 0);   // ticks count more than an untouched "All"
        int antcatId;
        try {
            antcatId = Integer.parseInt(String.valueOf(request.getParameter("antcatId")).trim());
        } catch (NumberFormatException e) {
            return "Nothing was changed: please choose a species.";
        }
        if (!all && (ticked == null || ticked.length == 0)) return "Nothing was changed: please tick the specimens, or choose all of them.";
        if (!choices.ready()) return "Nothing was changed: AntWeb does not follow choices on this server yet.";
        int n = choices.save(groupId, names, taxonName, all ? null : java.util.Arrays.asList(ticked), antcatId, login.getName());
        String sentence = savedSentence(n, antcatId == SharedNameChoices.TAKEN_BACK);
        LogMgr.appendLog("admin.log", "nameUpdates choice by " + login.getName() + " (id " + login.getId() + "), group " + groupId + ", "
            + taxonName.replaceAll("[\\r\\n]", " ") + ", AntCat " + antcatId + ": " + sentence, true);
        return sentence;
    }

    static String savedSentence(int n, boolean takenBack) {
        if (n == 0) return "Nothing was changed.";
        String specimens = String.format(java.util.Locale.US, "%,d", n) + (n == 1 ? " specimen" : " specimens");
        return takenBack ? "Not sure again for " + specimens + ". The daily update files " + (n == 1 ? "it" : "them") + " under the uploaded name."
            : "Saved for " + specimens + ". The daily update (05:00 Pacific) moves " + (n == 1 ? "it" : "them") + " to this species.";
    }

    /** The page of one shared name: the species it can mean, and the group's specimens under it with tick boxes. No database. */
    public static String chooseHtml(String taxonName, int groupId, boolean ready, List<SharedNameChoices.Choice> species,
                                    List<SharedNameChoices.Row> rows, String said, String csrf, String domainApp) {
        String name = Html.esc(Taxon.getPrettyTaxonName(taxonName));
        StringBuilder b = new StringBuilder("<div class=\"aw-card\" id=\"choose-species\"><h2>Which species is <i>").append(name).append("</i>?</h2>");
        if (said != null) b.append("<p id=\"choice-saved\" role=\"status\"><b>").append(Html.esc(said)).append("</b></p>");
        String back = "<p><a href=\"" + domainApp + "/nameUpdates.do?groupId=" + groupId + "\">Back to the name update report</a></p></div>";
        if (species.size() < 2) return b.append("<p>AntCat has no second species under this name today, so there is nothing to choose.</p>").append(back).toString();
        if (rows.isEmpty()) return b.append("<p>").append(Html.esc(groupName(groupId))).append(" has no specimen uploaded under this name.</p>").append(back).toString();
        b.append("<p>AntCat has more than one species under this name, and the upload gave no author and year that decides. Choose the species "
            + "these specimens are. The name in your file stays on the specimen page as \"Uploaded As\". The choice also holds at your next upload; "
            + "an author and year in the column NameAuthorYear of a later file, or another name, replaces it.</p>");
        if (!ready) b.append("<p><b>Choices are not followed on this server yet.</b></p>");
        b.append("<form method=\"post\" action=\"").append(domainApp).append("/nameUpdates.do\">").append(csrf)
         .append("<input type=\"hidden\" name=\"choose\" value=\"").append(Html.escAttr(taxonName)).append("\">")
         .append("<input type=\"hidden\" name=\"groupId\" value=\"").append(groupId).append("\">");
        b.append("<fieldset id=\"choice-species\"><legend><b>Species</b></legend>");
        for (SharedNameChoices.Choice c : species) {
            b.append("<div><label><input type=\"radio\" name=\"antcatId\" value=\"").append(c.antcatId).append("\" required> <i>")
             .append(name).append("</i> ").append(Html.esc(String.join("; ", c.authors))).append(": now <i>").append(Html.esc(c.validName))
             .append("</i></label> (<a href=\"https://www.antcat.org/catalog/").append(c.antcatId).append("\">AntCat</a>)</div>");
        }
        b.append("<div><label><input type=\"radio\" name=\"antcatId\" value=\"").append(SharedNameChoices.TAKEN_BACK)
         .append("\"> Not sure (takes back an earlier choice)</label></div></fieldset>");
        String all = String.format(java.util.Locale.US, "%,d", rows.size());
        b.append("<fieldset id=\"choice-which\"><legend><b>Specimens</b></legend>")
         .append("<div><label><input type=\"radio\" name=\"which\" value=\"all\" checked> All ").append(all).append(rows.size() == 1 ? " specimen" : " specimens").append("</label></div>")
         .append("<div><label><input type=\"radio\" name=\"which\" value=\"ticked\"> Only the ticked ones</label></div></fieldset>")
         .append("<p><input type=\"submit\" class=\"aw-btn\" value=\"Save\"></p>")
         .append("<div class=\"aw-scroll\" style=\"overflow-x:auto\"><table class=\"aw-table\" id=\"choice-specimens\"><tr><th></th><th>Specimen</th><th>Place</th><th>Determined by</th><th>Filed under</th><th>Choice</th></tr>");
        int shown = 0;
        for (SharedNameChoices.Row r : rows) {
            if (shown++ == MAX_CHOICE_ROWS) break;
            String place = (r.country == null ? "" : r.country) + (r.adm1 == null || r.adm1.isEmpty() ? "" : ": " + r.adm1);
            String chosen = "";
            for (SharedNameChoices.Choice c : species) if (r.antcatId != null && c.antcatId == r.antcatId) chosen = c.validName;
            b.append("<tr><td><input type=\"checkbox\" name=\"code\" value=\"").append(Html.escAttr(r.code)).append("\" aria-label=\"").append(Html.escAttr(r.code)).append("\"></td><td><a href=\"")
             .append(domainApp).append("/specimen.do?code=").append(Html.url(r.code)).append("\">").append(Html.esc(r.code.toUpperCase(java.util.Locale.ROOT))).append("</a></td><td>")
             .append(Html.esc(place)).append("</td><td>").append(Html.esc(r.determinedBy == null ? "" : r.determinedBy)).append("</td><td>")
             .append(Taxon.makeDescriptionLink(r.filed)).append("</td><td>");
            if (!chosen.isEmpty()) b.append("<i>").append(Html.esc(chosen)).append("</i> (").append(Html.esc((r.decidedBy == null ? "" : r.decidedBy + ", ") + (r.decidedOn == null ? "" : r.decidedOn))).append(")");
            b.append("</td></tr>");
        }
        b.append("</table></div>");
        if (rows.size() > MAX_CHOICE_ROWS) b.append("<p>The first ").append(String.format(java.util.Locale.US, "%,d", MAX_CHOICE_ROWS)).append(" of ").append(all).append(" are listed. \"All\" covers every one.</p>");
        return b.append("</form>").append(back).toString();
    }

    /** The one line under the "Not moved: filed under a name AntCat calls valid" heading. */
    public static final String KEPT_VALID_HELP = "These specimens are filed under a name AntCat calls valid, but the name in the "
        + "curator's file now points to another name in AntCat. The daily update leaves them where they are; check that the "
        + "name they are filed under is right.";

    /**
     * "Not moved: filed under a name AntCat calls valid (N names)", collapsed (details/summary): specimens the
     * latest run left on a valid name although their uploaded name now points elsewhere (Brian Fisher,
     * 2026-10-20: to spot-check before apply). One line per group, name and uploaded name: the name they are
     * filed under, the uploaded name, where AntCat points the uploaded name, and the specimens.
     */
    public static String keptValidHtml(List<SpecimenNameUpdateDb.Line> lines, String domainApp) {
        if (lines.isEmpty()) return "";
        StringBuilder b = new StringBuilder("<details class=\"name-update-kept-valid-section\" style=\"margin:18px 0 6px\">"
            + "<summary style=\"" + SECTION_STYLE + ";cursor:pointer\">Not moved: filed under a name AntCat calls valid ("
            + String.format("%,d", lines.size()) + (lines.size() == 1 ? " name" : " names") + ")</summary>"
            + "<p>" + Html.esc(KEPT_VALID_HELP) + "</p>");
        int lastGroup = Integer.MIN_VALUE;
        boolean open = false;
        for (SpecimenNameUpdateDb.Line line : lines) {
            if (line.groupId != lastGroup) {
                if (open) b.append("</ul>");
                b.append("<h4>").append(Html.esc(groupName(line.groupId))).append("</h4><ul>");
                open = true;
                lastGroup = line.groupId;
            }
            b.append("<li class=\"name-update-kept-valid\">").append(Taxon.makeDescriptionLink(line.oldName));
            if (line.uploadedName != null && !line.uploadedName.isEmpty()) {
                b.append(" (uploaded as ").append(Taxon.makeDescriptionLink(line.uploadedName));
                if (line.newName != null && !line.newName.isEmpty()) {
                    b.append(", which AntCat now gives as ").append(Taxon.makeDescriptionLink(line.newName));
                }
                b.append(")");
            }
            appendCodes(b, line, domainApp);
            b.append("</li>");
        }
        if (open) b.append("</ul>");
        return b.append("</details>").toString();
    }

    static final String NO_GENUS_HELP = "These specimens were uploaded without a subfamily, and AntCat has no genus of the name given"
        + " (often a misspelling). They are not corrected by guess: please correct the genus in your data and upload again.";

    /**
     * Brian Fisher, 2026-11-03: names filed without a subfamily whose genus AntCat does not have ("(formicidae)stumigenys
     * ..."), collapsed, for the curator to correct (SpecimenNameUpdate.NO_GENUS).
     */
    public static String noGenusHtml(List<SpecimenNameUpdateDb.Line> lines, String domainApp) {
        if (lines.isEmpty()) return "";
        StringBuilder b = new StringBuilder("<details class=\"name-update-no-genus-section\" style=\"margin:18px 0 6px\">"
            + "<summary style=\"" + SECTION_STYLE + ";cursor:pointer\">Not moved: genus not in AntCat ("
            + String.format("%,d", lines.size()) + (lines.size() == 1 ? " name" : " names") + ")</summary>"
            + "<p>" + Html.esc(NO_GENUS_HELP) + "</p>");
        int lastGroup = Integer.MIN_VALUE;
        boolean open = false;
        for (SpecimenNameUpdateDb.Line line : lines) {
            if (line.groupId != lastGroup) {
                if (open) b.append("</ul>");
                b.append("<h4>").append(Html.esc(groupName(line.groupId))).append("</h4><ul>");
                open = true;
                lastGroup = line.groupId;
            }
            b.append("<li class=\"name-update-no-genus\">").append(Taxon.makeDescriptionLink(line.oldName));
            if (line.uploadedName != null && !line.uploadedName.isEmpty() && !line.uploadedName.equals(line.oldName)) {
                b.append(" (uploaded as ").append(Taxon.makeDescriptionLink(line.uploadedName)).append(")");
            }
            appendCodes(b, line, domainApp);
            b.append("</li>");
        }
        if (open) b.append("</ul>");
        return b.append("</details>").toString();
    }

    static final String NO_COMBINATION_HELP = "These specimens are filed under a genus AntCat now treats as a junior synonym,"
        + " with a species name AntCat has no record of in that genus. They are not moved by guess (the same epithet in the"
        + " senior genus may be another species). The list goes to the AntCat editors; once AntCat has the combination,"
        + " the specimens move to the current valid name the next night.";

    /**
     * Brian Fisher, 2026-11-03: names left under a synonym genus because AntCat does not have the combination
     * (SpecimenNameUpdate.NO_COMBINATION), collapsed; for all groups also the list for the AntCat editors
     * (old genus, epithet, senior genus, specimens, groups). combinations: null to leave that list out.
     */
    public static String noCombinationHtml(List<SpecimenNameUpdateDb.Line> lines, List<String[]> combinations, String domainApp) {
        if (lines.isEmpty()) return "";
        StringBuilder b = new StringBuilder("<details class=\"name-update-no-combination-section\" style=\"margin:18px 0 6px\">"
            + "<summary style=\"" + SECTION_STYLE + ";cursor:pointer\">Not moved: combination not in AntCat ("
            + String.format("%,d", lines.size()) + (lines.size() == 1 ? " name" : " names") + ")</summary>"
            + "<p>" + Html.esc(NO_COMBINATION_HELP) + "</p>");
        if (combinations != null && !combinations.isEmpty()) {
            b.append("<table class=\"name-update-combinations\"><tr><th>Genus (synonym)</th><th>Species part</th><th>Senior genus in AntCat</th>"
                + "<th>Specimens</th><th>Groups</th></tr>");
            for (String[] c : combinations) {
                b.append("<tr><td><i>").append(Html.esc(c[0])).append("</i></td><td>").append(Html.esc(c[1])).append("</td><td><i>")
                 .append(Html.esc(c[2])).append("</i></td><td>").append(Html.esc(c[3])).append("</td><td>").append(Html.esc(c[4])).append("</td></tr>");
            }
            b.append("</table>");
        }
        int lastGroup = Integer.MIN_VALUE;
        boolean open = false;
        for (SpecimenNameUpdateDb.Line line : lines) {
            if (line.groupId != lastGroup) {
                if (open) b.append("</ul>");
                b.append("<h4>").append(Html.esc(groupName(line.groupId))).append("</h4><ul>");
                open = true;
                lastGroup = line.groupId;
            }
            b.append("<li class=\"name-update-no-combination\">").append(Taxon.makeDescriptionLink(line.oldName));
            if (line.uploadedName != null && !line.uploadedName.isEmpty() && !line.uploadedName.equals(line.oldName)) {
                b.append(" (uploaded as ").append(Taxon.makeDescriptionLink(line.uploadedName)).append(")");
            }
            if (line.newName != null && !line.newName.isEmpty()) {
                b.append(", genus now <i>").append(Html.esc(Taxon.getPrettyTaxonName(line.newName))).append("</i>");
            }
            appendCodes(b, line, domainApp);
            b.append("</li>");
        }
        if (open) b.append("</ul>");
        return b.append("</details>").toString();
    }

    /** "N specimens" and the codes, collapsed: the same markup as the upload report's lines (SpecimenCodes). */
    private static void appendCodes(StringBuilder b, SpecimenNameUpdateDb.Line line, String domainApp) {
        b.append(SpecimenCodes.html(line.count, line.codes, domainApp, true));
    }

    public static String linesHtml(List<SpecimenNameUpdateDb.Run> runs, List<SpecimenNameUpdateDb.Line> lines, String domainApp) {
        if (runs.isEmpty()) {
            return "<p><b>No name updates</b> for this selection.</p>";
        }
        SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd HH:mm");
        StringBuilder b = new StringBuilder();
        for (SpecimenNameUpdateDb.Run run : runs) {
            boolean changed = SpecimenNameUpdate.CHANGED.equals(run.mode);
            b.append("<h3 style=\"" + SECTION_STYLE + "\">").append(f.format(run.runDate)).append(": ")
             .append(changed ? "Recognized invalid species. Specimens moved to the current valid name from AntCat.org"
                             : "Would change (report only). Nothing was changed")
             .append(" (").append(String.format("%,d", run.specimens)).append(run.specimens == 1 ? " specimen" : " specimens").append(")</h3>");
            int lastGroup = Integer.MIN_VALUE;
            boolean open = false;
            for (SpecimenNameUpdateDb.Line line : lines) {
                if (!line.runDate.equals(run.runDate) || !line.mode.equals(run.mode)) continue;
                if (line.groupId != lastGroup) {
                    if (open) b.append("</ul>");
                    b.append("<h4>").append(Html.esc(groupName(line.groupId))).append("</h4><ul>");
                    open = true;
                    lastGroup = line.groupId;
                }
                b.append("<li class=\"name-update\">").append(nameLine(line.oldName, line.newName));
                if (line.reason != null) {
                    // The same code as the upload report's "Recognized invalid species" lines.
                    b.append(UploadNameReasons.reasonPart(line.reason, line.antcatId, line.uploadedName, line.oldName, line.newName));
                    for (int i = 0; i < line.moreReasons.size(); i++) {   // merged specimens with another reason
                        String more = UploadNameReasons.reasonPart(line.moreReasons.get(i), line.moreAntcatIds.get(i), line.uploadedName, line.oldName, line.newName);
                        if (!more.isEmpty()) b.append("; ").append(more.substring(2));   // without the leading ": "
                    }
                } else if (line.antcatStatus != null) {
                    b.append(" (AntCat: ").append(Html.esc(line.antcatStatus)).append(")");
                }
                appendCodes(b, line, domainApp);
                b.append("</li>");
            }
            if (open) b.append("</ul>");
        }
        return b.toString();
    }
}
