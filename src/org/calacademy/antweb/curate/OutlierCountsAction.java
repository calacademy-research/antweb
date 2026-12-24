package org.calacademy.antweb.curate;

import java.sql.Connection;
import java.sql.SQLException;
import java.text.SimpleDateFormat;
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
import org.calacademy.antweb.home.OutlierDb;
import org.calacademy.antweb.util.*;

/**
 * The administrators' page "Distribution outliers: the counts" (distributionOutliers.do; Brian Fisher, proposal of
 * 2026-12-11, https://claude.ai/artifact/W3xNigJ7QtYHFFfwE1NQ4F, "Before building: one count"). Read-only: how many
 * specimens the outlier rules propose for review (table distribution_outlier, OutlierDb.counts): the total, by
 * reason, by subfamily and by upload group, and when they were counted. If the list is in the thousands, the distance
 * or the 10-specimen rule is tightened. The curators' page is possibleOutliers.do (OutlierReviewAction): the Curate
 * page links to that page only, and administrators come here from its link "Counts by reason, subfamily and upload
 * group" (Brian Fisher, 2026-12-23); this page links back to it.
 *
 * The count itself is a data job an administrator starts from this page or from possibleOutliers.do:
 * utilData.do?action=distributionOutliers (OutlierDb.fill, in the background; not part of the daily update).
 * Administrators only: nothing here is for curators or visitors yet. Tests: OutlierCountsActionTest, OutlierDbTest (unit), tests/e2e/test_distribution_outliers.py.
 */
public final class OutlierCountsAction extends AntwebAction {

    private static final Log s_log = LogFactory.getLog(OutlierCountsAction.class);

    public static final String HELP = ReportHelp.box(
        "How many specimens AntWeb would propose for review as possible distribution outliers: records of a valid ant "
            + "species far outside the species' other records, where the species is not introduced. Far is measured against "
            + "the species' own range. Counts only, for administrators.",
        "A record far outside a species' range is often a wrong identification or a wrong locality. The counts show "
            + "whether the rules find a list that curators can work through.",
        "Nothing here. Each upload group answers for its own records on the page \"Possible distribution outliers\". "
            + "\"Count again\" recomputes the list from the specimens as they are now (a background job).");

    public ActionForward execute(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
        ActionForward a = Check.initLogin(request, mapping); if (a != null) return a;
        ActionForward c = Check.admin(request, mapping); if (c != null) return c;

        Connection connection = null;
        String dbMethodName = DBUtil.getDbMethodName("OutlierCountsAction.execute()");
        try {
            DataSource dataSource = getDataSource(request, "conPool");
            connection = DBUtil.getConnection(dataSource, dbMethodName);
            OutlierDb.Counts counts = new OutlierDb(connection).counts();
            String domainApp = AntwebProps.getDomainApp();
            request.setAttribute("html", HELP + toolsHtml(domainApp)
                + "<div class=\"aw-card\" id=\"outliers-counts\">" + countsHtml(counts) + "</div>");
        } catch (SQLException e) {
            s_log.error("execute() e:" + e);
            request.setAttribute("message", "The distribution outlier counts could not be read. Please try again later.");
            return mapping.findForward("message");
        } finally {
            DBUtil.close(connection, this, dbMethodName);
        }
        return mapping.findForward("success");
    }

    /** "Count again" and the link back to the working list (the Curate page links to that list only). */
    public static String toolsHtml(String domainApp) {
        return "<div class=\"aw-actions\"><a class=\"aw-btn\" id=\"outliers-count-again\" href=\"" + domainApp
            + "/utilData.do?action=distributionOutliers\">Count again</a> <a id=\"outliers-back-to-list\" href=\"" + domainApp
            + "/possibleOutliers.do\">Possible distribution outliers</a> <span class=\"aw-note\" style=\"margin:0\">The list to work through.</span></div>";
    }

    /** A reason as a person reads it. */
    static String reason(String reason) {
        if (OutlierRules.FAR.equals(reason)) return "Far from the species' other records";
        if (OutlierRules.ONLY_IN_BIOREGION.equals(reason)) return "The species' only specimen of its bioregion";
        return reason == null ? "" : reason;
    }

    /** A taxon_name as its name reads: "myrmicinaepheidole megacephala" is "Pheidole megacephala" (the subfamily, which
     *  ends in "inae", is cut off the first word). */
    static String speciesName(String taxonName) {
        if (taxonName == null) return "";
        int space = taxonName.indexOf(' ');
        String first = space < 0 ? taxonName : taxonName.substring(0, space);
        int inae = first.indexOf("inae");
        if (inae >= 0 && inae + 4 < first.length()) first = first.substring(inae + 4);
        return capital(first) + (space < 0 ? "" : taxonName.substring(space));
    }

    private static String capital(String s) {
        return s == null || s.isEmpty() ? "" : s.substring(0, 1).toUpperCase(java.util.Locale.ROOT) + s.substring(1);
    }

    private static String table(String id, String heading, String column, Map<String, Integer> rows, int kind) {
        StringBuilder b = new StringBuilder("<h2>" + heading + "</h2><table class=\"aw-table\" id=\"" + id + "\">"
            + "<tr><th>" + column + "</th><th class=\"aw-num\">Specimens</th></tr>");
        for (Map.Entry<String, Integer> e : rows.entrySet()) {
            String label = kind == 0 ? reason(e.getKey()) : kind == 1 ? capital(e.getKey()) : kind == 3 ? speciesName(e.getKey()) : e.getKey();
            b.append("<tr><td>").append(Html.esc(label)).append("</td><td class=\"aw-num\">")
             .append(String.format(java.util.Locale.US, "%,d", e.getValue())).append("</td></tr>");
        }
        return b.append("</table>").toString();
    }

    /** The counts as HTML, every value escaped: null = not counted on this server yet. No database, no settings. */
    public static String countsHtml(OutlierDb.Counts c) {
        if (c == null) {
            return "<p id=\"outliers-not-counted\">The distribution outliers have not been counted on this server yet. "
                + "\"Count again\" counts them.</p>";
        }
        StringBuilder b = new StringBuilder("<p>Specimens proposed for review: <b><span id=\"outliers-total\">"
            + String.format(java.util.Locale.US, "%,d", c.total) + "</span></b>, of <span id=\"outliers-species\">"
            + String.format(java.util.Locale.US, "%,d", c.species) + "</span> species at <span id=\"outliers-places\">"
            + String.format(java.util.Locale.US, "%,d", c.places) + "</span> places");
        if (c.computed != null) b.append(" (counted ").append(new SimpleDateFormat("yyyy-MM-dd HH:mm").format(c.computed)).append(", server time)");
        b.append(".</p><p>The rules now: for a species with at least " + OutlierRules.MIN_SITES + " collecting sites, far is more than half "
            + "the width of its own range, and never less than " + (long) OutlierRules.MIN_SCALED_KM + " km: places that far from the species' main "
            + "population are proposed, unless they are more than a fifth of its places (a second population). A far group is "
            + "proposed only when it holds at most a fifth of the species' places, so for a species with few places two far "
            + "records next to each other can still be read as a second population. For a species with "
            + "fewer sites, a place more than " + String.format(java.util.Locale.US, "%,d", (long) OutlierDb.MIN_KM)
            + " km from its nearest other place, with fewer specimens than the species has elsewhere. Also the species' only "
            + "specimen of a bioregion while it has at least " + OutlierDb.MIN_SPECIMENS + " specimens elsewhere. The country plays no "
            + "part. Records where the species is introduced, morphospecies, fossils and red-flagged specimens are left out.</p>");
        if (c.total == 0) return b.toString();
        b.append(table("outliers-by-reason", "By reason", "Reason", c.byReason, 0));
        if (!c.byDistance.isEmpty()) b.append(table("outliers-by-distance", "Far records by distance to the nearest record outside their group", "Distance", c.byDistance, 2));
        b.append(table("outliers-by-subfamily", "By subfamily", "Subfamily", c.bySubfamily, 1));
        b.append(table("outliers-by-group", "By upload group", "Upload group", c.byGroup, 2));
        if (!c.bySpecies.isEmpty()) b.append(table("outliers-by-species", "The " + OutlierDb.TOP_SPECIES + " species with most specimens listed", "Species", c.bySpecies, 3));
        return b.toString();
    }
}
