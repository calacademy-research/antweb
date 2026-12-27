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
        // the SHOW most frequent values that match (rainforest 0 to 11), the largest number shown first: a search
        // for "rainforest 1" also returns rainforest 10 to 19
        assertEquals("rainforest 1", FieldValues.find("habitat", "RAIN").get(0).value);
        List<FieldValues.Value> shown = FieldValues.find("habitat", "RAIN");
        for (int i = 1; i < shown.size(); i++) assertTrue(shown.get(i - 1).count >= shown.get(i).count);
    }
    /** Brian Fisher, 23 Dec 2026: "the number beside a suggestion must equal the number of results the search
     *  returns when it's clicked". A click searches the box as "contains", so the number of a value is the sum of
     *  the stored values that contain it (capitals and accents apart), and the list's query has the search's own
     *  conditions (no copy). With a database: SuggestCountsDbTest. */
    public void testTheNumberOfASuggestionIsTheSumOfTheValuesThatContainIt() throws Exception {
        FieldValues.set("collectedBy", Arrays.asList(new FieldValues.Value("B. Fisher et al.", 90), new FieldValues.Value("B. Fisher", 50),
            new FieldValues.Value("b. fisher; P. Ward", 7), new FieldValues.Value("J. Longino", 5), new FieldValues.Value("Fr\u00E8re B. Fisher", 2)));
        List<FieldValues.Value> found = FieldValues.find("collectedBy", "fisher");
        // most frequent first by the number shown (the staging run of 23 Dec 2026: 53,568 stood above 138,186, the
        // order of the exact values): "B. Fisher" is stored 50 times and its search returns 149
        assertEquals(Arrays.asList("B. Fisher", "B. Fisher et al.", "b. fisher; P. Ward", "Fr\u00E8re B. Fisher"), names(found));
        assertEquals("B. Fisher: itself and the three values that contain it", 149, found.get(0).count);
        assertEquals(90, found.get(1).count);
        assertEquals(7, found.get(2).count);
        assertEquals(149, FieldValues.containsCount("collectedBy", "b.  FISHER", FieldValues.FORM_FAMILY));
        String sql = FieldValues.countsSql("collectedby");
        assertTrue(sql, sql.contains(FieldValues.formSearch(null).getPagedWhere()));
        assertTrue(sql, sql.contains("group by sp.collectedby, lower(sp.family)"));
        assertTrue(FieldValues.formSearch("Apidae").getPagedWhere().contains("sp.family = 'Apidae'"));
    }

    /** The numbers follow the family in the form's Family box (Brian Fisher, 23 Dec 2026: "Suggestion counts follow
     *  the family chosen: ants only by default"): ants by default, another family when chosen, every family when
     *  the box is cleared; a value no specimen of the family carries is not suggested. */
    public void testTheNumbersFollowTheFamilyChosen() {
        FieldValues.Value fisher = new FieldValues.Value("B. Fisher", "formicidae", 50);
        FieldValues.set("collectedBy", Arrays.asList(fisher, new FieldValues.Value("B. Fisher et al.", "apidae", 4), new FieldValues.Value("J. Longino", 5)));
        assertEquals(Arrays.asList("B. Fisher"), names(FieldValues.find("collectedBy", "fisher")));
        assertEquals(50, FieldValues.find("collectedBy", "fisher").get(0).count);
        assertEquals(Arrays.asList("B. Fisher et al."), names(FieldValues.find("collectedBy", "fisher", "Apidae")));
        assertEquals(4, FieldValues.find("collectedBy", "fisher", "Apidae").get(0).count);
        List<FieldValues.Value> any = FieldValues.find("collectedBy", "fisher", "");
        assertEquals(Arrays.asList("B. Fisher", "B. Fisher et al."), names(any));
        assertEquals(54, any.get(0).count);
        assertEquals(4, any.get(1).count);
    }
    /** 23 Dec 2026: every stored value is kept for the numbers (containsCount), and production has fields with
     *  100,000 and more distinct values. They are kept compact (one string and one number for a value and family, no
     *  map for each value) and bounded: at most ALL_MAX pairs and ALL_CHARS characters for a field, the most frequent
     *  first; what is left out are the rarest values. */
    public void testTheValuesKeptForTheNumbersAreBounded() {
        List<FieldValues.Value> many = new ArrayList<>();
        StringBuilder pad = new StringBuilder();
        while (pad.length() < 90) pad.append('x');
        for (int i = 0; i < 2000; i++) many.add(new FieldValues.Value(String.format("habitat %04d %s", i, pad).substring(0, 100), 5000 - i));
        FieldValues.set("habitat", many, FieldValues.ALL_MAX, 50000);
        assertEquals("50,000 characters: the 500 most frequent values of 100", 500, FieldValues.keptPairs("habitat"));
        assertTrue(FieldValues.isCut("habitat"));
        assertEquals(5000, FieldValues.containsCount("habitat", many.get(0).value, FieldValues.FORM_FAMILY));
        assertEquals(4501, FieldValues.containsCount("habitat", many.get(499).value, FieldValues.FORM_FAMILY));
        assertEquals("left out", 0, FieldValues.containsCount("habitat", many.get(1999).value, FieldValues.FORM_FAMILY));
        FieldValues.set("habitat", many, 100, Long.MAX_VALUE);
        assertEquals(100, FieldValues.keptPairs("habitat"));
        assertTrue(FieldValues.isCut("habitat"));
        assertTrue("no more than 56 bytes and its characters twice for a pair: " + FieldValues.heldBytes("habitat"),
            FieldValues.heldBytes("habitat") <= 100 * (56L + 2 * 100));
        FieldValues.set("habitat", many);
        assertEquals(2000, FieldValues.keptPairs("habitat"));
        assertFalse(FieldValues.isCut("habitat"));
        assertEquals(FieldValues.SHOW, FieldValues.find("habitat", "habitat").size());
        // the bounds of a field on the server: all four fields at their bounds hold less than 200 MB
        assertEquals(300000, FieldValues.ALL_MAX);
        assertEquals(16000000L, FieldValues.ALL_CHARS);
        assertTrue(4 * (56L * FieldValues.ALL_MAX + 2 * FieldValues.ALL_CHARS) < 200L * 1024 * 1024);
    }
}
