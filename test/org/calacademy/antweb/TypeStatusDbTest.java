package test.org.calacademy.antweb;

import java.sql.*;
import java.util.*;

import junit.framework.TestCase;

import org.calacademy.antweb.TypeStatus;

/**
 * The type status rule in a real MySQL: TypeStatus.groupSql (searches, counts, reports) gives every example value of
 * TypeStatusTest.EXAMPLES the group TypeStatus.groupOf (Java, the pages) gives it. Brian Fisher, 2026-12-24 12:05, on
 * the old type labels ("type of ... (historical type label; not type material)"): "the extra step is also tested in
 * SQL"; "They land in group C and are not counted. If any other specimen gets a type status or changes group, stop".
 *
 * Runs in CI against MySQL 8.4 (host "mysql"), like CountCheckTest; ANTWEB_TEST_DB_URL overrides. It makes one
 * temporary table and leaves nothing behind.
 */
public class TypeStatusDbTest extends TestCase {

    static final String LABEL = "type of Formica nitida Razoumowsky, 1789 (historical type label; not type material)";

    private Connection connection;

    @Override
    protected void setUp() throws Exception {
        String url = System.getenv().getOrDefault("ANTWEB_TEST_DB_URL",
            "jdbc:mysql://mysql:3306/ant?useSSL=false&allowPublicKeyRetrieval=true");
        connection = DriverManager.getConnection(url, System.getenv().getOrDefault("ANTWEB_TEST_DB_USER", "antweb"),
            System.getenv().getOrDefault("ANTWEB_TEST_DB_PASSWORD", "CHANGE_ME"));
        try (Statement st = connection.createStatement()) {
            st.execute("create temporary table type_values (id int primary key, type_status varchar(255), flag varchar(20))");
        }
        for (int i = 0; i < TypeStatusTest.EXAMPLES.length; i++) add(i, TypeStatusTest.EXAMPLES[i][0], null);
    }

    @Override
    protected void tearDown() throws Exception {
        if (connection != null) connection.close();
    }

    private void add(int id, String typeStatus, String flag) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement("insert into type_values values (?, ?, ?)")) {
            ps.setInt(1, id);
            ps.setString(2, typeStatus);
            ps.setString(3, flag);
            ps.executeUpdate();
        }
    }

    /** The group a SQL case gives each row, by id. */
    private Map<Integer, String> groups(String expression) throws SQLException {
        Map<Integer, String> m = new TreeMap<>();
        try (Statement st = connection.createStatement();
             ResultSet rs = st.executeQuery("select t.id, " + expression + " from type_values t order by t.id")) {
            while (rs.next()) m.put(rs.getInt(1), rs.getString(2));
        }
        return m;
    }

    private Set<Integer> ids(String where) throws SQLException {
        Set<Integer> s = new TreeSet<>();
        try (Statement st = connection.createStatement();
             ResultSet rs = st.executeQuery("select t.id from type_values t where " + where)) {
            while (rs.next()) s.add(rs.getInt(1));
        }
        return s;
    }

    /** The SQL form, the Java form and the table of examples agree for every value. */
    public void testSqlAndJavaGiveEveryExampleTheSameGroup() throws Exception {
        Map<Integer, String> sql = groups(TypeStatus.groupSql("t.type_status"));
        assertEquals("one row for each example", TypeStatusTest.EXAMPLES.length, sql.size());
        List<String> wrong = new ArrayList<>();
        for (int i = 0; i < TypeStatusTest.EXAMPLES.length; i++) {
            String[] e = TypeStatusTest.EXAMPLES[i];
            String java = TypeStatus.groupOf(e[0]).letter();
            if (!e[1].equals(sql.get(i)) || !e[1].equals(java))
                wrong.add("\"" + e[0] + "\": expected " + e[1] + ", SQL " + sql.get(i) + ", Java " + java);
        }
        assertEquals("values with different groups: " + wrong, 0, wrong.size());
    }

    /** No value at all (null) is "none" in both forms. */
    public void testNullIsNone() throws Exception {
        add(9000, null, null);
        assertEquals("none", groups(TypeStatus.groupSql("t.type_status")).get(9000));
        assertEquals("none", TypeStatus.groupOf(null).letter());
    }

    /** The agreed wording lands in group C, is found by a type search and by category C, and is never counted. */
    public void testHistoricalLabelIsGroupCAndNotCounted() throws Exception {
        add(9001, LABEL, null);
        add(9002, "holotype of Formica nitida", null);
        add(9003, "holotype of Formica nitida", "red");
        assertEquals("C", groups(TypeStatus.groupSql("t.type_status")).get(9001));
        Set<Integer> counted = ids(TypeStatus.sqlCounted("t"));
        assertFalse("an old type label is not counted", counted.contains(9001));
        assertTrue("a holotype is counted", counted.contains(9002));
        assertFalse("a red-flagged holotype is not counted", counted.contains(9003));
        assertTrue("a type search finds it", ids(TypeStatus.designationSql("t")).contains(9001));
        assertTrue("category C finds it", ids(TypeStatus.categorySql("t", "c")).contains(9001));
        assertFalse("category A does not", ids(TypeStatus.categorySql("t", "a")).contains(9001));
        assertFalse("category B does not", ids(TypeStatus.categorySql("t", "b")).contains(9001));
    }

    /**
     * The step for the wording changes nothing else: without it (the rule before it) every value gets the same group,
     * except the wording itself, which was "not a type".
     */
    public void testTheStepMovesOnlyTheWording() throws Exception {
        String now = TypeStatus.groupSql("t.type_status");
        int at = now.indexOf(TypeStatus.HISTORICAL_LABEL);
        assertTrue("the pattern is in the SQL", at > 0);
        String before = now.substring(0, now.lastIndexOf(" when ", at)) + now.substring(now.indexOf(" when ", at));
        assertFalse("the step is taken out", before.contains(TypeStatus.HISTORICAL_LABEL));
        Map<Integer, String> old = groups(before);
        Map<Integer, String> neu = groups(now);
        int moved = 0;
        for (int i = 0; i < TypeStatusTest.EXAMPLES.length; i++) {
            String v = TypeStatusTest.EXAMPLES[i][0];
            if (TypeStatus.isHistoricalLabel(v)) {
                assertEquals(v, "C", neu.get(i));
                if (!"C".equals(old.get(i))) { assertEquals(v, "not", old.get(i)); moved++; }
            } else {
                assertEquals(v, old.get(i), neu.get(i));
            }
        }
        assertEquals("the four examples of the wording move from not a type to C", 4, moved);
    }
}
