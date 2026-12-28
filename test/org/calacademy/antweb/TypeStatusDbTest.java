package test.org.calacademy.antweb;

import java.sql.*;
import java.util.*;

import junit.framework.TestCase;

import org.calacademy.antweb.TypeStatus;

/**
 * The type status rule in a real MySQL: TypeStatus.groupSql (searches, counts, reports) gives every example value of
 * TypeStatusTest.EXAMPLES the group TypeStatus.groupOf (Java, the pages) gives it, and the SQL conditions built on it
 * (counted, requires review, red-flagged, type search, type category) find the same rows as the Java rule.
 *
 * Runs in CI against MySQL 8.4 (host "mysql"), like CountCheckTest; ANTWEB_TEST_DB_URL overrides. It makes one
 * temporary table and leaves nothing behind.
 */
public class TypeStatusDbTest extends TestCase {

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

    /** The agreed forms: a label that is no type material is group D, found by category D alone; an unresolved one is C. */
    public void testHistoricalLabelsAreFoundByTheirCategoryOnly() throws Exception {
        add(9001, TypeStatusTest.OLD, null);
        add(9002, "holotype of Formica nitida", null);
        add(9003, "holotype of Formica nitida", "red");
        add(9004, TypeStatusTest.NEW, null);
        add(9005, TypeStatusTest.REVIEW, null);
        Map<Integer, String> g = groups(TypeStatus.groupSql("t.type_status"));
        assertEquals("D", g.get(9001));
        assertEquals("D", g.get(9004));
        assertEquals("C", g.get(9005));
        Set<Integer> counted = ids(TypeStatus.sqlCounted("t"));
        assertTrue("a holotype is counted", counted.contains(9002));
        for (int id : new int[] {9001, 9003, 9004, 9005}) assertFalse(id + " is not counted", counted.contains(id));
        for (int id : new int[] {9001, 9004}) {
            assertFalse("a type search does not find it", ids(TypeStatus.designationSql("t")).contains(id));
            assertFalse("no review line", ids(TypeStatus.reviewSql("t")).contains(id));
            assertTrue("category D finds it", ids(TypeStatus.categorySql("t", "d")).contains(id));
            for (String other : new String[] {"a", "b", "c"}) assertFalse(other, ids(TypeStatus.categorySql("t", other)).contains(id));
        }
        assertTrue(ids(TypeStatus.designationSql("t")).contains(9005));
        assertTrue(ids(TypeStatus.reviewSql("t")).contains(9005));
        assertTrue(ids(TypeStatus.categorySql("t", "c")).contains(9005));
    }

    /** The three steps for the agreed forms change nothing else: without them every other value gets the same group. */
    public void testTheStepsMoveOnlyTheAgreedForms() throws Exception {
        String now = TypeStatus.groupSql("t.type_status"), before = now;
        for (String pattern : new String[] {TypeStatus.LABEL_FORM, TypeStatus.REVIEW_FORM, TypeStatus.SERIES_FORM}) {   // REVIEW_TEXT shares the step of REVIEW_FORM
            int at = before.indexOf(pattern);
            assertTrue("the pattern is in the SQL", at > 0);
            before = before.substring(0, before.lastIndexOf(" when ", at)) + before.substring(before.indexOf(" when ", at));
        }
        Map<Integer, String> old = groups(before);
        Map<Integer, String> neu = groups(now);
        int moved = 0;
        for (int i = 0; i < TypeStatusTest.EXAMPLES.length; i++) {
            String v = TypeStatusTest.EXAMPLES[i][0];
            if (TypeStatus.isHistoricalLabel(v) || TypeStatus.statement(v) != null) moved++;
            else assertEquals(v, old.get(i), neu.get(i));
        }
        assertEquals("the examples of the agreed forms", 14, moved);
    }

    /** Counted, requires review, flagged for review, a type search and a type category: the SQL condition finds the
     *  rows the Java rule says, for every example without a flag and with a red one ("RED" too: MySQL has no case). */
    public void testTheConditionsFindTheRowsTheJavaRuleSays() throws Exception {
        int n = TypeStatusTest.EXAMPLES.length;
        for (int i = 0; i < n; i++) {
            add(1000 + i, TypeStatusTest.EXAMPLES[i][0], i % 2 == 0 ? "red" : "RED");
            add(2000 + i, TypeStatusTest.EXAMPLES[i][0], "");
        }
        Set<Integer> counted = new TreeSet<>(), review = new TreeSet<>(), flagged = new TreeSet<>(), designation = new TreeSet<>();
        Map<String, Set<Integer>> category = new TreeMap<>();
        for (int base : new int[] {0, 1000, 2000}) for (int i = 0; i < n; i++) {
            String v = TypeStatusTest.EXAMPLES[i][0];
            String letter = TypeStatus.groupOf(v).letter();
            if (TypeStatus.isTypeSpecimen(v, base == 1000 ? "red" : null)) counted.add(base + i);
            if (letter.equals("C") && base != 1000) review.add(base + i);
            if (TypeStatus.isDesignation(v)) { designation.add(base + i); if (base == 1000) flagged.add(base + i); }
            category.computeIfAbsent(letter, k -> new TreeSet<>()).add(base + i);
        }
        assertEquals(counted, ids(TypeStatus.sqlCounted("t")));
        assertEquals(review, ids(TypeStatus.reviewSql("t")));
        assertEquals(flagged, ids(TypeStatus.flaggedSql("t")));
        assertEquals(designation, ids(TypeStatus.designationSql("t")));
        for (String letter : new String[] {"A", "B", "C", "D"}) assertEquals(letter, category.get(letter), ids(TypeStatus.categorySql("t", letter)));
        assertFalse("the examples hold counted, C and red-flagged ones", counted.isEmpty() || review.isEmpty() || flagged.isEmpty());
    }
}
