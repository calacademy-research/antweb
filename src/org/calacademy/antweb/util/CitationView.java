package org.calacademy.antweb.util;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

import javax.sql.DataSource;

import jakarta.servlet.ServletContext;
import jakarta.servlet.http.HttpServletRequest;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.calacademy.antweb.Overview;
import org.calacademy.antweb.Project;
import org.calacademy.antweb.StatusSet;

/**
 * What the citation line says besides AntWeb's version and the day (common/citeInclude.jsp; Brian Fisher, 28 Dec 2026, D-732:
 * "Add the inventory view and AntCat import date to the citation information"): the inventory of the page ("Madagascar, species list
 * (Curated)") and the day of the last AntCat names imported (worldants_upload). The day is read at most once in ten minutes; when it cannot be read it is
 * left out. Test: CitationViewTest.
 */
public final class CitationView {

    private static final Log s_log = LogFactory.getLog(CitationView.class);
    static final long KEEP_MS = 10L * 60 * 1000;

    private static volatile String s_day = null;
    private static volatile long s_readAt = 0;

    private CitationView() { }

    /** The last AntCat file that was read without a fault. */
    public static final String IMPORT_SQL = "select max(created) from worldants_upload where validate_message like 'success%'";

    /** "Madagascar, species list (Curated)" on a list of a place; "Madagascar" on its other pages; null for all of AntWeb. */
    public static String inventory(HttpServletRequest request) {
        try {
            Overview overview = OverviewMgr.getOverview(request);
            String target = HttpUtil.getTarget(request);
            boolean list = target != null && target.contains("taxonomicPage.do");
            String place = overview == null || Project.ALLANTWEBANTS.equals(overview.getName()) ? null : overview.getTitle();
            String rank = request.getParameter("rank");
            return words(place == null && list ? "All AntWeb" : place, list ? rank : null,
                list && overview != null ? StatusSet.choiceLabel(StatusSet.getStatusSet(request, overview), rank, overview.getName()) : null);
        } catch (RuntimeException e) {
            s_log.warn("inventory() e:" + e);
            return null;
        }
    }

    /** place, rank ("species", "genus", "subfamily") and the view of the list; rank null: not a list. */
    public static String words(String place, String rank, String view) {
        if (place == null || place.isBlank()) return null;
        if (!"species".equals(rank) && !"genus".equals(rank) && !"subfamily".equals(rank)) return place.strip();
        return place.strip() + ", " + rank + " list" + (view == null || view.isBlank() ? "" : " (" + view + ")");
    }

    /** "28 December 2026", the day in California of the last AntCat import; null when not known. */
    public static String antcatDay(ServletContext application) {
        long now = System.currentTimeMillis();
        if (now - s_readAt < KEEP_MS) return s_day;
        s_readAt = now;   // one reader; a failure is not tried again for ten minutes
        Connection connection = null;
        String dbMethodName = DBUtil.getDbMethodName("CitationView.antcatDay()");
        try {
            DataSource dataSource = AntwebDataSources.get(application, "conPool");
            connection = DBUtil.getConnection(dataSource, dbMethodName);
            s_day = read(connection);
        } catch (SQLException | RuntimeException e) {
            s_log.warn("antcatDay() e:" + e);
        } finally {
            DBUtil.close(connection, CitationView.class, dbMethodName);
        }
        return s_day;
    }

    static String read(Connection connection) throws SQLException {
        try (Statement stmt = connection.createStatement(); ResultSet r = stmt.executeQuery(IMPORT_SQL)) {
            return r.next() ? day(r.getTimestamp(1)) : null;
        }
    }

    public static String day(Date date) {
        if (date == null) return null;
        SimpleDateFormat f = new SimpleDateFormat("d MMMM yyyy", Locale.US);
        f.setTimeZone(TimeZone.getTimeZone("America/Los_Angeles"));
        return f.format(date);
    }
}
