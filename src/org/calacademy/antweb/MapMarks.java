package org.calacademy.antweb;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;

import org.calacademy.antweb.home.OutlierAnswerDb;
import org.calacademy.antweb.home.OutlierReviewDb;
import org.calacademy.antweb.home.OutlierSettingDb;
import org.calacademy.antweb.home.SpecimenDb;
import org.calacademy.antweb.util.DBUtil;

/**
 * The specimens a map marks (Brian Fisher, 27 Dec 2026, D-718; it builds D-466 of 17 Dec): red-flagged ones, a black
 * dot with a white cross, and possible distribution outliers, a yellow dot with a dark ring. One map for everyone:
 * "the proposed curator map is what the public gets". A red-flagged specimen is on the map and is not counted
 * anywhere: the map's own dots, its count line and its legend stay without it. A possible outlier is an ordinary dot
 * that the list of possible outliers proposes (OutlierReviewDb: beyond the shown distance, no answer yet or "not
 * sure"); answered "correct" it is an ordinary dot, answered "wrong" it is red-flagged. The page says "Possible
 * outlier" and nothing of an answer, a curator or a note.
 *
 * read asks for the marks of a set of specimens with one query beside the map's own; Map.addMarks puts them after the
 * map's function (drawMap.js, antwebMapMarks), so a stored map (object_map) holds them as they were when it was made.
 * A failed query leaves the map without marks, never without its dots.
 * Docs: docs/flows/places.md (Maps). Tests: MapMarksDbTest, tests/unit/test_map_marks.py, tests/e2e/test_map_marks.py.
 */
public final class MapMarks {

    private static final Log s_log = LogFactory.getLog(MapMarks.class);

    private MapMarks() { }

    /** The marks of one map at most: the farthest wrong set of records does not make a page of a megabyte. */
    public static final int MAX = 500;

    public static final String FLAGGED = "flagged", OUTLIER = "outlier";

    /** One marked specimen. detail: its locality and country for the popup. */
    public record Mark(String kind, String code, String name, float lat, float lon, String detail) { }

    // Which outliers are open: the tables and the shown distance are asked once in five minutes, not for each of the
    // 200 small maps of a page.
    private static final long KEEP_MS = 5 * 60 * 1000;
    private static volatile long readAt = 0;
    private static volatile String openOutlier = null;

    /** For the tests: the next read asks again. */
    static void forget() {
        readAt = 0;
    }

    private static String openOutlier(Connection connection) throws SQLException {
        if (System.currentTimeMillis() - readAt < KEEP_MS) return openOutlier;
        String sql = null;
        if (new OutlierReviewDb(connection).ready())
            sql = OutlierReviewDb.openSpecimenSql("sp", new OutlierSettingDb(connection).shownKm(), new OutlierAnswerDb(connection).usable());
        openOutlier = sql;
        readAt = System.currentTimeMillis();
        return sql;
    }

    /**
     * The marks among the specimens of " from specimen as sp ... where ..." (alias sp), which must not leave out
     * red-flagged specimens itself. Only those with coordinates.
     */
    public static List<Mark> read(Connection connection, String fromWhere) {
        List<Mark> marks = new ArrayList<>();
        if (connection == null || fromWhere == null) return marks;
        String query = null;
        try {
            String outlier = openOutlier(connection);
            query = "select sp.code, sp.genus, sp.species, sp.subspecies, sp.decimal_latitude, sp.decimal_longitude, sp.localityname, sp.country, "
                + SpecimenDb.redFlagged("sp") + " as red" + fromWhere
                + " and sp.decimal_latitude != 0 and sp.decimal_longitude != 0 and (" + SpecimenDb.redFlagged("sp") + (outlier == null ? "" : " or " + outlier) + ")"
                + " order by sp.code limit " + MAX;
            java.util.Date startTime = new java.util.Date();
            try (Statement stmt = connection.createStatement(); ResultSet r = stmt.executeQuery(query)) {
                DBUtil.profileQuery("MapMarks.read", startTime, query);
                while (r.next()) {
                    Specimen s = new Specimen();
                    s.setGenus(r.getString(2));
                    s.setSpecies(r.getString(3));
                    s.setSubspecies(r.getString(4));
                    marks.add(new Mark(r.getBoolean(9) ? FLAGGED : OUTLIER, r.getString(1), Map.specimenName(s), r.getFloat(5), r.getFloat(6),
                        TaxonPages.pointDetail(r.getString(7), r.getString(8), null)));
                }
            }
        } catch (SQLException e) {
            s_log.error("read() the map has no marks e:" + e + " query:" + query);
            marks.clear();
        }
        return marks;
    }

    /** The marks as a JavaScript call after the map's own; "" for none. */
    public static String js(String divName, List<Mark> marks) {
        if (marks == null || marks.isEmpty() || divName == null) return "";
        StringBuilder lat = new StringBuilder(), lon = new StringBuilder();
        List<String> kinds = new ArrayList<>(), codes = new ArrayList<>(), names = new ArrayList<>(), details = new ArrayList<>();
        for (Mark m : marks) {
            lat.append(lat.length() == 0 ? "" : ",").append(m.lat());
            lon.append(lon.length() == 0 ? "" : ",").append(m.lon());
            kinds.add(m.kind());
            codes.add(m.code());
            names.add(m.name());
            details.add(m.detail());
        }
        return " antwebMapMarks(" + Map.jsString(divName) + ", [" + lat + "], [" + lon + "], " + Map.jsStringArray(kinds) + ", " + Map.jsStringArray(names)
            + ", " + Map.jsStringArray(codes) + ", " + Map.jsStringArray(details) + ");";
    }
}
