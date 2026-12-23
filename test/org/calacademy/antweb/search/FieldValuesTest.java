package test.org.calacademy.antweb.search;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import junit.framework.TestCase;

import org.calacademy.antweb.search.FieldValues;

/**
 * The stored values suggested under Collector, Method, Habitat and Owned by on the All filters page (reviewers
 * 2026-12-21: Collector "B.L.Fisher" found nothing because the stored name is "Brian L. Fisher"). The lists are kept
 * in memory, most frequent first; this tests the search of a list. No database.
 */
public class FieldValuesTest extends TestCase {

    private static final List<FieldValues.Value> COLLECTORS = Arrays.asList(
        new FieldValues.Value("Brian L. Fisher", 120000), new FieldValues.Value("B.L.Fisher et al.", 90000),
        new FieldValues.Value("J. Longino", 50000), new FieldValues.Value("Fisher, Griswold et al.", 40000),
        new FieldValues.Value("P. S. Ward", 30000), new FieldValues.Value("H. G. Robertson", 20000),
        new FieldValues.Value("Fr\u00E8re Apollinaire", 10));

    private static List<String> names(List<FieldValues.Value> found) {
        List<String> out = new ArrayList<>();
        for (FieldValues.Value v : found) out.add(v.value);
        return out;
    }

    public void testValuesThatContainTheTextMostFrequentFirst() {
        List<FieldValues.Value> found = FieldValues.find(COLLECTORS, "fisher", 12);
        assertEquals(Arrays.asList("Brian L. Fisher", "B.L.Fisher et al.", "Fisher, Griswold et al."), names(found));
        assertEquals(120000, found.get(0).count);
    }

    public void testInitialsWithFullStopsFindTheStoredName() {
        assertEquals("Brian L. Fisher", names(FieldValues.find(COLLECTORS, "B.L.Fisher", 12)).get(0));
        assertEquals(Arrays.asList("Fr\u00E8re Apollinaire"), names(FieldValues.find(COLLECTORS, "frere", 12)));
    }

    public void testAtMostTheNumberAskedForAndNothingForNoText() {
        assertEquals(2, FieldValues.find(COLLECTORS, "fisher", 2).size());
        assertTrue(FieldValues.find(COLLECTORS, "  ", 12).isEmpty());
        assertTrue(FieldValues.find(COLLECTORS, null, 12).isEmpty());
        assertTrue(FieldValues.find(COLLECTORS, "nobody", 12).isEmpty());
    }

    public void testFieldsAndTheirLists() {
        assertEquals(Arrays.asList("collectedBy", "method", "habitat", "ownedBy"), new ArrayList<>(FieldValues.COLUMNS.keySet()));
        assertTrue(FieldValues.isField("method"));
        assertFalse(FieldValues.isField("code"));
        assertFalse(FieldValues.isField(null));
        assertTrue(FieldValues.find("habitat", "forest").isEmpty());    // not read yet: nothing, no error
        List<FieldValues.Value> many = new ArrayList<>();
        for (int i = 0; i < 40; i++) many.add(new FieldValues.Value("rainforest " + i, 1000 - i));
        FieldValues.set("habitat", many);
        assertTrue(FieldValues.isLoaded("habitat"));
        assertEquals(FieldValues.SHOW, FieldValues.find("habitat", "rainforest").size());
        assertEquals("rainforest 0", FieldValues.find("habitat", "RAIN").get(0).value);
    }
    /** The definitions audit, 23 Dec 2026: the numbers beside the suggested values count ants only (D-NUM-4,
     *  settled 22 Oct) and never a red-flagged specimen (D-NUM-6), by the conditions the lists and the search use
     *  (SpecimenDb.getAntSpecimenCriteria, SpecimenDb.notRedFlagged); they counted every specimen. */
    public void testTheCountsAreOfAntsThatAreNotRedFlagged() {
        String sql = FieldValues.countsSql("collectedby");
        assertTrue(sql, sql.contains(org.calacademy.antweb.home.SpecimenDb.getAntSpecimenCriteria("specimen").trim()));
        assertTrue(sql, sql.contains(org.calacademy.antweb.home.SpecimenDb.notRedFlagged("specimen")));
        assertTrue(sql, sql.startsWith("select collectedby, count(*) from specimen where "));
        assertTrue(sql, sql.endsWith(" group by collectedby order by count(*) desc limit " + FieldValues.KEEP));
    }
}
