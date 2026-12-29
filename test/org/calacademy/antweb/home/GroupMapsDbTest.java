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
        } catch (SQLException e) {
            if (e.getErrorCode() != 1146) throw e;   // 1146: no such table, made below
        }
        exec("drop table if exists object_map");
        exec("create table object_map (id int NOT NULL AUTO_INCREMENT, geolocale_id int, museum_code varchar(30), group_id int,"
            + " google_map_function mediumtext, title text, subtitle text, info text, PRIMARY KEY (id))");
        exec("insert into object_map (geolocale_id, museum_code, group_id) values (7, null, null), (null, 'CASC', null),"
            + " (null, null, 57), (null, null, 8), (null, null, 8), (null, null, 0), (null, null, 1)");
    }

    @Override
    protected void tearDown() throws Exception {
        if (!connection.getAutoCommit()) { connection.rollback(); connection.setAutoCommit(true); }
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

    private int count(String where) throws SQLException {
        try (Statement s = connection.createStatement(); ResultSet r = s.executeQuery("select count(*) from object_map where " + where)) {
            r.next();
            return r.getInt(1);
        }
    }

    /** Set 5 runs in one transaction: a group whose map fails after its old row was deleted keeps the old row. */
    public void testAGroupThatFailsAfterTheDeleteKeepsItsMap() throws SQLException {
        connection.setAutoCommit(false);
        new ObjectMapDb(connection) {
            @Override
            public void genGroupObjectMap(int groupId) throws SQLException {
                exec("delete from object_map where group_id = " + groupId);
                if (groupId == 8) throw new SQLException("the insert fails");
                exec("insert into object_map (group_id, title) values (" + groupId + ", 'new')");
            }
        }.genStoredGroupObjectMaps();
        connection.rollback();   // what is not saved by now is lost
        assertEquals("the old rows of group 8", 2, count("group_id = 8 and title is null"));
        assertEquals("the other groups have their new map", 2, count("group_id in (1, 57) and title = 'new'"));
        connection.setAutoCommit(true);
    }

    /** A deadlock rolls back the whole transaction in MySQL: the country and museum maps made before must be saved by then. */
    public void testADeadlockInAGroupDoesNotUndoTheMapsMadeBefore() throws SQLException {
        connection.setAutoCommit(false);
        exec("update object_map set title = 'made this morning' where geolocale_id = 7");
        new ObjectMapDb(connection) {
            @Override
            public void genGroupObjectMap(int groupId) throws SQLException {
                if (groupId == 8) {
                    connection.rollback();   // what the server does to the victim of a deadlock
                    throw new SQLException("Deadlock found when trying to get lock", "40001");
                }
            }
        }.genStoredGroupObjectMaps();
        connection.rollback();
        assertEquals(1, count("geolocale_id = 7 and title = 'made this morning'"));
        connection.setAutoCommit(true);
    }
}
