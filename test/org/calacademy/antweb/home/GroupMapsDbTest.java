package test.org.calacademy.antweb.home;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

import junit.framework.TestCase;

import org.calacademy.antweb.home.ObjectMapDb;

/**
 * The daily update makes every stored group map again (ObjectMapDb.genStoredGroupObjectMaps, 28 Dec 2026). A group's map
 * was made only by the group's own uploads: after the new words of the numbers over a map (D-719) the page of group 8
 * still said "79,846 specimens at 5,135 localities" beside its own 3,735.
 *
 * The test drops and recreates a small object_map and refuses to run when it holds more than 100 rows (a real
 * database). Runs in CI against MySQL 8.4 (host "mysql"); ANTWEB_TEST_DB_URL overrides.
 */
public class GroupMapsDbTest extends TestCase {

    private Connection connection;

    @Override
    protected void setUp() throws Exception {
        connection = DriverManager.getConnection(System.getenv().getOrDefault("ANTWEB_TEST_DB_URL",
            "jdbc:mysql://mysql:3306/ant?useSSL=false&allowPublicKeyRetrieval=true"), System.getenv().getOrDefault("ANTWEB_TEST_DB_USER", "antweb"),
            System.getenv().getOrDefault("ANTWEB_TEST_DB_PASSWORD", "CHANGE_ME"));
        try (Statement s = connection.createStatement(); ResultSet r = s.executeQuery("select count(*) from object_map")) {
            if (r.next() && r.getInt(1) > 100) fail("object_map holds " + r.getInt(1) + " rows: not a test database");
        } catch (SQLException noTable) { /* made below */ }
        exec("drop table if exists object_map");
        exec("create table object_map (id int NOT NULL AUTO_INCREMENT, geolocale_id int, museum_code varchar(30), group_id int,"
            + " google_map_function mediumtext, title text, subtitle text, info text, PRIMARY KEY (id))");
        exec("insert into object_map (geolocale_id, museum_code, group_id) values (7, null, null), (null, 'CASC', null),"
            + " (null, null, 57), (null, null, 8), (null, null, 8), (null, null, 0), (null, null, 1)");
    }

    @Override
    protected void tearDown() throws Exception {
        exec("drop table if exists object_map");
        connection.close();
    }

    private void exec(String sql) throws SQLException {
        try (Statement s = connection.createStatement()) { s.executeUpdate(sql); }
    }

    /** Each group with a stored map once; one that fails does not keep the next from being made. */
    public void testEveryStoredGroupMapIsMadeAgain() throws SQLException {
        final List<Integer> made = new ArrayList<>();
        new ObjectMapDb(connection) {
            @Override
            public void genGroupObjectMap(int groupId) throws SQLException {
                made.add(groupId);
                if (groupId == 8) throw new SQLException("a group that fails");
            }
        }.genStoredGroupObjectMaps();
        assertEquals("[1, 8, 57]", made.toString());
    }
}
