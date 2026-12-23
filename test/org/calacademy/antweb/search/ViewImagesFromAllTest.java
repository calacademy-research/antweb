package test.org.calacademy.antweb.search;

import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.google.gson.Gson;

import junit.framework.TestCase;

import org.calacademy.antweb.search.AdvancedSearch;
import org.calacademy.antweb.search.CompareImages;
import org.calacademy.antweb.search.ResultCounts;

/**
 * View images of a search with a place whose one species has no image among the search's specimens (a tester on
 * the live site, 22 Dec 2026: Mystrium in Mayotte, "Mystrium voeltzkowi_complex" ticked: View images said "0
 * specimens with images" and offered no From switch, while Compare images showed the species' images from all of
 * AntWeb). With one species View images opens with all specimens; that view now reads the species' images from all
 * of AntWeb too, and offers From. No database: a connection that records the queries; the search has 2 specimens
 * and one name, which has images elsewhere in AntWeb.
 */
public class ViewImagesFromAllTest extends TestCase {

    private static final String NAME = "amblyoponinaemystrium voeltzkowi_complex";
    private final List<String> queries = new ArrayList<>();

    private ResultSet rows(String query) {
        final String q = query == null ? "" : query;
        final boolean names = q.startsWith("select t.taxon_name from");
        final boolean count = q.startsWith("select count(");
        final int[] at = {0};
        return (ResultSet) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[] {ResultSet.class}, (p, m, a) -> {
            switch (m.getName()) {
                case "next": return (names || count) && at[0]++ == 0;
                case "getInt": return q.startsWith("select count(distinct sp.code) from") ? 2 : 0;
                case "getDouble": return 0.0;
                case "getString": return names ? NAME : null;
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
        search.setFamily("formicidae");
        search.setGenus("Mystrium");
        search.setGenusSearchType("equals");
        search.setAdm1("Mayotte");
        search.setConnection(connection());
        queries.clear();
        return search;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> data(CompareImages compare) {
        return new Gson().fromJson(compare.toJson(), Map.class);
    }

    private String imageRowsQuery() {
        for (String q : queries) if (q.startsWith("select sp.code, sp.genus, sp.species")) return q;
        return null;
    }

    private String pageCodesQuery() {
        for (String q : queries) if (q.startsWith("select sp.code from")) return q;
        return null;
    }

    /** One species: all its specimens, from all of AntWeb, and From is offered. */
    public void testOneSpeciesOfASearchWithAPlaceShowsItsAntWebImages() throws Exception {
        Map<String, Object> data = data(search().viewImages(1, null, null));
        assertEquals("View images of a search with a place offers From, All of AntWeb first", "all", data.get("imagesFrom"));
        assertNull("one species: all its specimens", data.get("onePerSpecies"));
        String codes = pageCodesQuery();
        assertNotNull("the page's specimens are not read: " + queries, codes);
        assertTrue("the specimens of the species are not read from all of AntWeb: " + codes, codes.contains("sp.taxon_name in ('" + NAME + "')"));
    }

    /** Show: All specimens (one=0) keeps From, and reads the species' specimens from all of AntWeb by default. */
    public void testAllSpecimensKeepsTheFromSwitch() throws Exception {
        Map<String, Object> data = data(search().viewImages(1, "0", null));
        assertEquals("all", data.get("imagesFrom"));
        assertTrue(String.valueOf(pageCodesQuery()), pageCodesQuery().contains("sp.taxon_name in ('" + NAME + "')"));
        data = data(search().viewImages(1, "0", "search"));
        assertEquals("search", data.get("imagesFrom"));
        assertFalse("From: This search reads the search's own specimens: " + pageCodesQuery(), pageCodesQuery().contains("sp.taxon_name in ("));
    }

    /** From: This search, on the same search: its own specimens, with From still offered. */
    public void testThisSearchKeepsTheFromSwitch() throws Exception {
        Map<String, Object> data = data(search().viewImages(1, null, "search"));
        assertEquals("search", data.get("imagesFrom"));
    }

    /** A search without a place has no From, as before. */
    public void testNoPlaceNoFrom() throws Exception {
        AdvancedSearch search = search();
        search.setAdm1("");
        assertNull(data(search.viewImages(1, "0", null)).get("imagesFrom"));
    }

    /** The count line says where the specimens come from. */
    public void testCountLineSaysFromAllOfAntWeb() {
        assertEquals("1 species with images \u00b7 9 specimens with images, from all of AntWeb",
            ResultCounts.viewImages(1, 9, false, 1, 9, 2, true));
        assertEquals("1 species with images \u00b7 9 specimens with images", ResultCounts.viewImages(1, 9, false, 1, 9, 2, false));
        assertEquals("None of these 2 specimens has images.", ResultCounts.viewImages(0, 0, false, 1, 0, 2, true));
    }
}
