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
 * AntWeb). With one species View images opens with all specimens. That view keeps its default, the specimens of the
 * search, and offers From; only when the search has no imaged specimen at all does it open with the species' images
 * from all of AntWeb, and its count line says why. No database: a connection that records the queries; the search has 2 specimens
 * and one name, which has images elsewhere in AntWeb.
 */
public class ViewImagesFromAllTest extends TestCase {

    private static final String NAME = "amblyoponinaemystrium voeltzkowi_complex";
    private final List<String> queries = new ArrayList<>();
    /** The search's own specimens with an image (0: the case of Mayotte); 9 in all of AntWeb. */
    private int imagedHere = 0;

    /** The search's own imaged specimens by taxon name, when a test sets them: {genus, species, subspecies, specimens, taxon name}. */
    private List<String[]> namesHere = null;

    /** What the view reads to count: one row a taxon name with its imaged specimens (CompareImages.speciesWithImages). */
    static final String BY_NAME = "select min(sp.genus), min(sp.species), min(sp.subspecies), count(distinct sp.code), sp.taxon_name";

    private List<String[]> byName(String q) {
        List<String[]> rows = new ArrayList<>();
        if (q.contains("sp.taxon_name in (")) rows.add(new String[] {"mystrium", "voeltzkowi_complex", null, "9", NAME});
        else if (namesHere != null) rows.addAll(namesHere);
        else if (imagedHere > 0) rows.add(new String[] {"mystrium", "voeltzkowi_complex", null, String.valueOf(imagedHere), NAME});
        return rows;
    }

    private ResultSet rows(String query) {
        final String q = query == null ? "" : query;
        final boolean names = q.startsWith("select t.taxon_name from");
        final boolean count = q.startsWith("select count(");
        final List<String[]> byName = q.startsWith(BY_NAME) ? byName(q) : null;
        final int[] at = {0};
        return (ResultSet) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[] {ResultSet.class}, (p, m, a) -> {
            switch (m.getName()) {
                case "next": return byName != null ? at[0]++ < byName.size() : (names || count) && at[0]++ == 0;
                case "getInt": return byName != null ? (Object) Integer.parseInt(byName.get(at[0] - 1)[(Integer) a[0] - 1])
                    : q.startsWith("select count(distinct sp.code) from") ? 2
                    : !q.startsWith("select count(distinct sp.code), count(distinct sp.genus, sp.species)") ? 0
                    : q.contains("sp.taxon_name in (") ? 9 : imagedHere;
                case "getDouble": return 0.0;
                case "getString": return byName != null ? byName.get(at[0] - 1)[(Integer) a[0] - 1] : names ? NAME : null;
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

    private static final String WHY = "None of these 2 specimens has images; showing images of the same species from all of AntWeb.";

    /** Nothing imaged in the search: not a dead end. All of AntWeb is shown and pressed, and the line says why. */
    public void testNoImageInTheSearchShowsAntWebsAndSaysWhy() throws Exception {
        imagedHere = 0;
        Map<String, Object> data = data(search().viewImages(1, null, null));
        assertEquals("all", data.get("imagesFrom"));
        assertNull("one species: all its specimens", data.get("onePerSpecies"));
        assertTrue(String.valueOf(data.get("countLine")), String.valueOf(data.get("countLine")).startsWith(WHY));
        String codes = pageCodesQuery();
        assertNotNull("the page's specimens are not read: " + queries, codes);
        assertTrue("the specimens of the species are not read from all of AntWeb: " + codes, codes.contains("sp.taxon_name in ('" + NAME + "')"));
        // the same with Show = All specimens in the address
        data = data(search().viewImages(1, "0", null));
        assertEquals("all", data.get("imagesFrom"));
        assertTrue(String.valueOf(data.get("countLine")).startsWith(WHY));
    }

    /** The search has imaged specimens: All specimens stays the specimens of the search, with From offered. */
    public void testAllSpecimensStayTheSpecimensOfTheSearch() throws Exception {
        imagedHere = 5;
        for (String one : new String[] {null, "0"}) {
            Map<String, Object> data = data(search().viewImages(1, one, null));
            assertEquals("the default of All specimens is This search", "search", data.get("imagesFrom"));
            assertEquals("the switch writes its choice in the address", Boolean.TRUE, data.get("imagesFromExplicit"));
            assertFalse("the specimens are read from all of AntWeb by default: " + pageCodesQuery(), pageCodesQuery().contains("sp.taxon_name in ("));
            assertFalse(String.valueOf(data.get("countLine")).contains("all of AntWeb"));
        }
    }

    /** From: All of AntWeb chosen (imagesFrom=all): the specimens of the search's species in all of AntWeb. */
    public void testAllOfAntWebWhenChosen() throws Exception {
        imagedHere = 5;
        Map<String, Object> data = data(search().viewImages(1, "0", "all"));
        assertEquals("all", data.get("imagesFrom"));
        assertTrue(String.valueOf(pageCodesQuery()), pageCodesQuery().contains("sp.taxon_name in ('" + NAME + "')"));
        assertTrue(String.valueOf(data.get("countLine")), String.valueOf(data.get("countLine")).endsWith("9 specimens with images, from all of AntWeb"));
    }

    /** From: This search chosen (imagesFrom=search) is kept, also with nothing to show. */
    public void testThisSearchWhenChosen() throws Exception {
        imagedHere = 0;
        Map<String, Object> data = data(search().viewImages(1, null, "search"));
        assertEquals("search", data.get("imagesFrom"));
        assertNull(pageCodesQuery() == null ? null : pageCodesQuery().contains("sp.taxon_name in (") ? "widened" : null);
    }

    /** A reviewer on staging, 23 Dec 2026: the chooser of Compare images said "14 species with images", View images
     *  of all specimens opened from it "13". The view counted distinct genus and species, so a species and its
     *  subspecies were one; it counts the taxon names with an image, as the chooser and One per species do. */
    public void testSpeciesWithImagesAreTheTaxonNames() throws Exception {
        imagedHere = 5;
        namesHere = new ArrayList<>();
        namesHere.add(new String[] {"mystrium", "mysticum", null, "3", "amblyoponinaemystrium mysticum"});
        namesHere.add(new String[] {"mystrium", "mysticum", "minor", "2", "amblyoponinaemystrium mysticum minor"});
        Map<String, Object> data = data(search().viewImages(1, "0", "search"));
        assertEquals("2 species with images \u00b7 5 specimens with images", data.get("countLine"));
    }

    /** A search without a place has no From, as before. */
    public void testNoPlaceNoFrom() throws Exception {
        AdvancedSearch search = search();
        search.setAdm1("");
        assertNull(data(search.viewImages(1, "0", null)).get("imagesFrom"));
    }

    /** The words, in one place. */
    public void testCountLines() {
        assertEquals("1 species with images \u00b7 9 specimens with images, from all of AntWeb", ResultCounts.viewImages(1, 9, false, 1, 9, 2, true));
        assertEquals("1 species with images \u00b7 9 specimens with images", ResultCounts.viewImages(1, 9, false, 1, 9, 2, false));
        assertEquals(WHY + " 1 species with images \u00b7 9 specimens with images", ResultCounts.viewImagesInstead(2, ResultCounts.viewImages(1, 9, false, 1, 9, 2, false)));
        assertEquals("The 1 specimen of this search has no images; showing images of the same species from all of AntWeb. x", ResultCounts.viewImagesInstead(1, "x"));
        // All of AntWeb chosen for a search of more names than one query lists: the search's own, and the line says so
        assertEquals("412 species with images \u00b7 3,000 specimens with images \u00b7 All of AntWeb is not offered for more than 300 species: these are this search's own specimens",
            ResultCounts.fromCapped("412 species with images \u00b7 3,000 specimens with images", 300));
    }
}
