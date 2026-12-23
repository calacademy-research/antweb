package test.org.calacademy.antweb.search;

import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

import com.google.gson.Gson;

import junit.framework.TestCase;

import org.calacademy.antweb.search.AdvancedSearch;
import org.calacademy.antweb.search.CompareImages;

/**
 * A pasted list of specimen codes whose view is narrowed by ticks on the Species list (a tester on the live site,
 * 22 Dec 2026: 14 codes of 8 species, 2 species ticked; Compare images said "9 of 14 specimen codes found no
 * specimens in this search" and showed "No match in this search" for the codes of the species not ticked). A code
 * is "not found" only when the WHOLE search (without the ticked names) does not find it; the codes of the species
 * not ticked are left out of the view and are not reported. No database: a connection that answers the codes
 * A1 and A3 to a query narrowed to the ticked name, and A1 to A4 to the whole search.
 */
public class TickedCodeListTest extends TestCase {

    private final List<String> queries = new ArrayList<>();

    private ResultSet rows(String query) {
        final String q = query == null ? "" : query;
        final boolean codes = q.startsWith("select distinct sp.code from");
        final boolean count = q.startsWith("select count(");
        final List<String> found = !codes ? new ArrayList<>()
            : q.contains("mysticum") ? Arrays.asList("A1", "A3") : Arrays.asList("A1", "A2", "A3", "A4");
        final int[] at = {0};
        return (ResultSet) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[] {ResultSet.class}, (p, m, a) -> {
            switch (m.getName()) {
                case "next": return codes ? at[0]++ < found.size() : count && at[0]++ == 0;
                case "getInt": return 0;
                case "getDouble": return 0.0;
                case "getString": return codes ? found.get(at[0] - 1) : null;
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

    private AdvancedSearch search(String codes, boolean ticked) {
        AdvancedSearch search = new AdvancedSearch();
        search.setFamily("formicidae");
        search.setSpecimenCode(codes);
        search.setSpecimenCodeSearchType("contains");
        if (ticked) {
            search.setName("Mystrium mysticum\nMystrium rogeri");
            search.setSearchType("equals");
            search.setTickedView(null, null);   // the search had no name criterion before the ticks
        }
        search.setConnection(connection());
        return search;
    }

    @SuppressWarnings("unchecked")
    private List<String> entries(CompareImages compare, String status) {
        Map<String, Object> data = new Gson().fromJson(compare.toJson(), Map.class);
        List<String> out = new ArrayList<>();
        for (Map<String, Object> e : (List<Map<String, Object>>) data.get("entries"))
            if (status == null || status.equals(e.get("status"))) out.add(String.valueOf(e.get("code")).toUpperCase());
        return out;
    }

    /** The codes a ticked view lists: those it finds and those the whole search does not find, in the pasted order. */
    public void testTheCodesOfATickedView() {
        List<String> pasted = Arrays.asList("A4", "A1", "bogus", "A3", "A2");
        assertEquals(Arrays.asList("A1", "bogus", "A3"), CompareImages.codesOfTickedView(pasted,
            new HashSet<>(Arrays.asList("a1", "A3")), new HashSet<>(Arrays.asList("A1", "a2", "A3", "A4"))));
        // nothing known of the whole search: the list as pasted
        assertEquals(pasted, CompareImages.codesOfTickedView(pasted, new HashSet<>(Arrays.asList("A1")), null));
    }

    /** No "found no specimens" note for codes the ticks narrowed away. */
    public void testNoNoteForCodesOfSpeciesNotTicked() throws Exception {
        List<String> notes = search("A1, A2, A3, A4", true).listsNotFound();
        assertTrue("codes of species not ticked were reported as not found: " + notes, notes.isEmpty());
    }

    /** A code the whole search does not find is still reported, counted among all the pasted codes. */
    public void testACodeThatMatchesNothingIsStillReported() throws Exception {
        List<String> notes = search("A1, A2, A3, A4, NOSUCH1", true).listsNotFound();
        assertEquals(notes.toString(), 1, notes.size());
        assertEquals("1 of 5 specimen codes found no specimens in this search: NOSUCH1", notes.get(0));
    }

    /** Without ticks nothing changes: a code the search does not find is reported. */
    public void testWithoutTicksAsBefore() throws Exception {
        List<String> notes = search("A1, A2, A3, A4, NOSUCH1", false).listsNotFound();
        assertEquals("1 of 5 specimen codes found no specimens in this search: NOSUCH1", notes.get(0));
        assertEquals(Arrays.asList("A1", "A2", "A3", "A4", "NOSUCH1"), entries(search("A1, A2, A3, A4, NOSUCH1", false).compareImages(1, null), null));
    }

    /** The rows of the ticked view: its own codes in the pasted order; a made-up code keeps its "no match" row. */
    public void testRowsOfATickedView() throws Exception {
        CompareImages compare = search("A4, A3, NOSUCH1, A2, A1", true).compareImages(1, null);
        assertEquals(Arrays.asList("A3", "NOSUCH1", "A1"), entries(compare, null));
        assertEquals(Arrays.asList("NOSUCH1"), entries(compare, "noMatch"));
        compare = search("A4, A3, A2, A1", true).viewImages(1, null, null);
        assertEquals(Arrays.asList("A3", "A1"), entries(compare, null));
        assertTrue(entries(compare, "noMatch").isEmpty());
    }
}
