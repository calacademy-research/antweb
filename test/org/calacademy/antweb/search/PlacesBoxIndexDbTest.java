package test.org.calacademy.antweb.search;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

import junit.framework.TestCase;

import org.calacademy.antweb.search.AdvancedSearch;

import test.org.calacademy.antweb.util.NumbersTestDb;

import static test.org.calacademy.antweb.util.NumbersTestDb.*;

/**
 * The box of place names of Advanced Search (each name as a country, an island country, an adm1 or an adm2) must be
 * answered from indexes (Brian Fisher, 31 Dec 2026: "It took a very long time to return"). Production had an index that
 * starts with country, island_country and adm2, and none that starts with adm1 (only country_adm1_idx), so MySQL could
 * not join the four lookups and read all 883,873 specimens for every query of the search: 1.7 s each, 29 s for View
 * images of Comoros and Mayotte. With adm1_idx (db/upgrade/9.6.0/2026-12-31-specimen-adm1-index.sql): 5 s.
 *
 * Here, on a table of 20,000 made-up specimens with production's indexes: without adm1_idx the condition reads the
 * whole table (type ALL); with it, indexes answer (on production an index merge of the four). The condition is
 * AdvancedSearch.placesCondition's own. NumbersTestDb.fill drops and makes the tables again, so the column and the
 * indexes added here are gone for the next test. The test cannot see whether production still has the index.
 */
public class PlacesBoxIndexDbTest extends TestCase {

    private Connection connection;

    @Override
    protected void setUp() throws Exception {
        connection = connect();
        fill(connection);
        exec("alter table specimen add column adm2 varchar(64)");
        exec("delete from specimen");
        exec("set session cte_max_recursion_depth = 100000");
        exec("insert into specimen (code, taxon_name, status, country, adm1, adm2, island_country)"
            + " select concat('pb', n), concat('t', n % 500), 'valid', concat('country', n % 200), concat('adm', n % 900), concat('county', n % 1500),"
            + " if(n % 4000 = 0, 'Hawaii', null) from (with recursive s(n) as (select 1 union all select n + 1 from s where n < 20000) select n from s) q");
        exec("update specimen set country = 'Mayotte', adm1 = null where code like 'pb77%'");
        // production's indexes on the place columns before 31 Dec 2026
        exec("alter table specimen add index country_adm1_idx (country, adm1), add index county_idx (adm2), add index island_country_idx (island_country)");
        analyze();
    }

    @Override
    protected void tearDown() throws Exception {
        if (connection != null) {
            fill(connection);   // the table as the other test classes expect it
            connection.close();
        }
    }

    private void exec(String sql) throws Exception { NumbersTestDb.exec(connection, sql); }

    /** The record of what was run on the servers (Blocks 50 and 51, 31 Dec 2026): the index comes from this file. */
    static final String RECORD = "db/upgrade/9.6.0/2026-12-31-specimen-adm1-index.sql";

    /** Runs the statements of the record file on the test table, as they were run on staging and production. */
    private void applyTheRecord() throws Exception {
        java.nio.file.Path file = java.nio.file.Paths.get(System.getProperty("antweb.root", System.getenv().getOrDefault("ANTWEB_ROOT", ".")), RECORD);
        assertTrue("the record file " + file.toAbsolutePath(), java.nio.file.Files.isRegularFile(file));
        StringBuilder sql = new StringBuilder();
        for (String line : java.nio.file.Files.readAllLines(file)) {
            if (!line.trim().startsWith("--")) sql.append(line).append('\n');
        }
        int run = 0;
        for (String statement : sql.toString().split(";")) {
            if (statement.trim().isEmpty()) continue;
            exec(statement.trim());
            ++run;
        }
        assertTrue("the record holds the statement that adds the index", run >= 1 && sql.toString().contains("add index adm1_idx (adm1)"));
    }

    private void analyze() throws Exception {   // it answers with rows
        try (java.sql.Statement s = connection.createStatement()) { s.execute("analyze table specimen"); }
    }

    /** {type, key} of the specimen table in EXPLAIN of the places condition. */
    private String[] plan() throws Exception {
        String sql = "explain select count(distinct sp.code) from specimen sp where " + AdvancedSearch.placesCondition("Mayotte");
        try (PreparedStatement s = connection.prepareStatement(sql); ResultSet r = s.executeQuery()) {
            assertTrue(r.next());
            return new String[] {r.getString("type"), String.valueOf(r.getString("key"))};
        }
    }

    public void testTheConditionIsOnTheFourBareColumns() {
        String condition = AdvancedSearch.placesCondition("Mayotte");
        // the bare columns, with nothing around them that would hide them from an index (how the value is given is free)
        for (String column : new String[] {"sp.country in (", "sp.island_country in (", "sp.adm1 in (", "sp.adm2 in ("})
            assertTrue(column + " in " + condition, condition.contains(column));
    }

    public void testWithoutAnIndexOnAdm1EveryRowIsRead() throws Exception {
        assertEquals("as on production before 31 Dec 2026", "ALL", plan()[0]);
    }

    public void testWithTheIndexOnAdm1TheFourIndexesAnswer() throws Exception {
        applyTheRecord();
        analyze();
        String[] plan = plan();
        // not the exact shape of the plan, which is the optimizer's choice: no full read, and the new index is used
        assertFalse("a full read: " + plan[1], "ALL".equals(plan[0]));
        // by its whole name: country_adm1_idx ends in the same letters (the keys of an index merge are joined by commas)
        assertTrue("adm1_idx in " + plan[1], java.util.Arrays.asList(plan[1].split(",")).contains("adm1_idx"));
    }
}
