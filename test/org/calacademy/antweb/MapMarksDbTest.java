package test.org.calacademy.antweb;

import java.sql.Connection;
import java.util.List;
import java.util.TreeMap;

import junit.framework.TestCase;

import org.calacademy.antweb.MapMarks;
import org.calacademy.antweb.home.OutlierAnswerDb;
import org.calacademy.antweb.home.OutlierDb;
import org.calacademy.antweb.util.DBUtil;
import test.org.calacademy.antweb.util.NumbersTestDb;

import static test.org.calacademy.antweb.util.NumbersTestDb.exec;

/** The marks of a map (Brian Fisher, 27 Dec 2026, D-718): red-flagged specimens and open possible outliers, in MySQL. */
public class MapMarksDbTest extends TestCase {

    private static final String NAME = "myrmicinaeaphaenogaster fulva";
    private static final String ALL = " from specimen as sp where sp.taxon_name = '" + NAME + "'";
    private Connection connection;

    protected void setUp() throws Exception {
        connection = NumbersTestDb.connect();
        NumbersTestDb.fill(connection);
        exec(connection, "alter table specimen add column decimal_longitude double, add column localityname varchar(255)");
        exec(connection, "drop table if exists " + OutlierAnswerDb.TABLE);
        exec(connection, "drop table if exists " + OutlierDb.TABLE);
        new OutlierAnswerDb(connection).ensureSchema();
        new OutlierDb(connection).ensureSchema();
        exec(connection, "delete from specimen where code like 'mark%'");
        specimen("mark1", 33.5, -84.4, null);
        specimen("mark2", -32.26, 57.95, "red");
        specimen("mark3", 45.1, 5.2, null);
        specimen("mark4", 0, 0, "red");      // no coordinates: nowhere on the map
        exec(connection, "insert into " + OutlierDb.TABLE + " (code, taxon_name, reason, km, group_id, computed, place, latitude, longitude)"
            + " values ('mark3', '" + NAME + "', 'far', 6000, 1, now(), '45.10000,5.20000', 45.1, 5.2)");
        forget();
    }

    protected void tearDown() throws Exception {
        exec(connection, "delete from specimen where code like 'mark%'");
        exec(connection, "drop table if exists " + OutlierAnswerDb.TABLE);
        exec(connection, "drop table if exists " + OutlierDb.TABLE);
        forget();
        connection.close();
    }

    private static void forget() throws Exception {
        java.lang.reflect.Method m = MapMarks.class.getDeclaredMethod("forget");
        m.setAccessible(true);
        m.invoke(null);
    }

    private void specimen(String code, double lat, double lon, String flag) throws Exception {
        exec(connection, "insert into specimen (code, taxon_name, family, subfamily, genus, species, decimal_latitude, decimal_longitude, country, localityname, flag)"
            + " values ('" + code + "', '" + NAME + "', 'formicidae', 'myrmicinae', 'aphaenogaster', 'fulva', " + lat + ", " + lon + ", 'Testland', 'Place " + code + "', " + DBUtil.sqlLiteral(flag) + ")");
    }

    private String marks() {
        TreeMap<String, String> m = new TreeMap<>();
        for (MapMarks.Mark mark : MapMarks.read(connection, ALL)) if (mark.code().startsWith("mark")) m.put(mark.code(), mark.kind());
        return m.toString();
    }

    private void answer(String answer) throws Exception {
        exec(connection, "replace into " + OutlierAnswerDb.TABLE + " (taxon_name, place, answer, login_id, answered) values ('" + NAME + "', '45.10000,5.20000', '" + answer + "', 1, now())");
        forget();
    }

    public void testARedFlaggedSpecimenAndAnOpenOutlierAreMarkedAndNoOther() throws Exception {
        assertEquals("{mark2=flagged, mark3=outlier}", marks());
        answer(OutlierAnswerDb.UNSURE);
        assertEquals("{mark2=flagged, mark3=outlier}", marks());
        answer(OutlierAnswerDb.CORRECT);
        assertEquals("the curator says that the record is right", "{mark2=flagged}", marks());
    }

    public void testAnOutlierBelowTheShownDistanceUnderAnotherNameOrMovedIsNotMarked() throws Exception {
        exec(connection, "update " + OutlierDb.TABLE + " set km = 600");
        assertEquals("{mark2=flagged}", marks());
        exec(connection, "update " + OutlierDb.TABLE + " set km = 6000, taxon_name = 'myrmicinaeaphaenogaster rudis'");
        assertEquals("{mark2=flagged}", marks());
        exec(connection, "update " + OutlierDb.TABLE + " set taxon_name = '" + NAME + "', latitude = 44.0");
        assertEquals("the place was corrected since the count", "{mark2=flagged}", marks());
        exec(connection, "update " + OutlierDb.TABLE + " set latitude = 45.1");
        exec(connection, "update specimen set flag = 'red' where code = 'mark3'");
        assertEquals("red-flagged goes before outlier", "{mark2=flagged, mark3=flagged}", marks());
    }

    public void testWithoutTheOutlierTablesTheRedFlagsStay() throws Exception {
        exec(connection, "drop table " + OutlierAnswerDb.TABLE);
        forget();
        assertEquals("{mark2=flagged, mark3=outlier}", marks());
        exec(connection, "drop table " + OutlierDb.TABLE);
        forget();
        assertEquals("{mark2=flagged}", marks());
        assertTrue("a failed query leaves the map without marks", MapMarks.read(connection, " from no_such_table as sp where 1 = 1").isEmpty());
    }

    public void testTheScript() {
        assertEquals("", MapMarks.js("map1", List.of()));
        assertEquals(" antwebMapMarks('map1', [-32.26], [57.95], new Array('flagged'), new Array('Eburopone afrc-za01'), new Array('sam-hym-c027036'), new Array('Asante Sana, South Africa'));",
            MapMarks.js("map1", List.of(new MapMarks.Mark(MapMarks.FLAGGED, "sam-hym-c027036", "Eburopone afrc-za01", -32.26f, 57.95f, "Asante Sana, South Africa"))));
        assertFalse(MapMarks.js("m", List.of(new MapMarks.Mark(MapMarks.FLAGGED, "x'</script>", "A b", 1f, 2f, ""))).contains("</script>"));
    }
}
