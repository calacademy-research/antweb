package test.org.calacademy.antweb.search;

import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

import junit.framework.TestCase;

import org.calacademy.antweb.search.AdvancedSearch;
import org.calacademy.antweb.search.CompareImages;

/**
 * Compare images, the queries of a search without a place (staging, 22 Dec 2026: three pasted Mystrium names opened
 * the chooser "3 species have images. Tick up to 10" in place of the three columns). The count of the search's
 * specimens, read for the count line, had taken the place of the count of its imaged SPECIES, so any search with
 * more than 10 specimens was sent to the chooser. No database: a connection that records the queries and answers
 * 53 to the count of specimens and 3 to the count of species.
 */
public class CompareImagesQueriesTest extends TestCase {

    private final List<String> queries = new ArrayList<>();

    private ResultSet rows(String query) {
        final String q = query == null ? "" : query;
        final boolean count = q.startsWith("select count(");
        final int[] at = {0};
        return (ResultSet) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[] {ResultSet.class}, (p, m, a) -> {
            switch (m.getName()) {
                case "next": return count && at[0]++ == 0;
                case "getInt": return q.startsWith("select count(distinct sp.code)") ? 53 : 3;
                case "getString": return null;
                case "wasNull": return false;
                case "isClosed": return false;
                default: return null;
            }
        });
    }

    private Object statement(Class<?> type, String prepared) {
        return Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[] {type}, (p, m, a) -> {
            switch (m.getName()) {
                case "executeQuery": {
                    String q = a != null && a.length > 0 ? (String) a[0] : prepared;
                    queries.add(q);
                    return rows(q);
                }
                case "isClosed": return false;
                default: return null;
            }
        });
    }

    private Connection connection() {
        return (Connection) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[] {Connection.class}, (p, m, a) -> {
            switch (m.getName()) {
                case "createStatement": return statement(Statement.class, null);
                case "prepareStatement": return statement(PreparedStatement.class, (String) a[0]);
                case "isClosed": return false;
                default: return null;
            }
        });
    }

    private AdvancedSearch search() {
        AdvancedSearch search = new AdvancedSearch();
        search.setName("Mystrium rogeri\nMystrium mysticum\nMystrium voeltzkowi");
        search.setSearchType("equals");
        search.setFamily("formicidae");
        search.setGenus("Mystrium");
        search.setGenusSearchType("equals");
        search.setConnection(connection());
        return search;
    }

    /** 53 specimens of 3 species with images: the three columns, not the chooser. */
    public void testAFewSpeciesWithManySpecimensAreCompared() throws Exception {
        CompareImages compare = search().compareImages(1, null);
        assertFalse("a search of 3 species with 53 specimens was sent to the chooser", compare.isChooser());
        assertEquals(53, compare.getSearchSpecimens());
        int species = -1, specimens = -1, rows = -1;
        for (int i = 0; i < queries.size(); i++) {
            String q = queries.get(i);
            if (q.startsWith("select count(distinct sp.genus, sp.species)")) species = i;
            if (q.startsWith("select count(distinct sp.code)")) specimens = i;
            if (q.startsWith("select sp.code, sp.genus, sp.species")) rows = i;
        }
        assertTrue("the imaged species of the search are not counted: " + queries, species >= 0);
        assertTrue("the specimens of the search are not counted: " + queries, specimens >= 0);
        assertTrue("the image rows are not read: " + queries, rows > species);
        assertTrue(queries.get(species), queries.get(species).contains("join image on image.image_of_id = sp.code"));
        assertFalse("the count of specimens must not need an image: " + queries.get(specimens), queries.get(specimens).contains("join image"));
    }
}
