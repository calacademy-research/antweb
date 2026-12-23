package test.org.calacademy.antweb.search;

import java.sql.Connection;
import java.util.List;

import junit.framework.TestCase;

import org.calacademy.antweb.search.AdvancedSearch;
import org.calacademy.antweb.search.FieldValues;

import test.org.calacademy.antweb.util.NumbersTestDb;

import static test.org.calacademy.antweb.util.NumbersTestDb.exec;

/**
 * Brian Fisher, 23 Dec 2026: "the number beside a suggestion must equal the number of results the search returns
 * when it's clicked. On 21 October I decided that non-ant specimens stay findable by search and are kept off place
 * pages. So if the search returns non-ants or red-flagged specimens, the count includes them; if it leaves them out,
 * the count does too. Don't change what the search returns."
 *
 * The suggestions under Collector, Method, Habitat and Owned by on the All filters page (FieldValues), with a
 * database (the numbers fixture's tables, MySQL): ants, a specimen of another family, a red-flagged ant, and values
 * that contain one another, differ in capitals or accents, or hold a comma. For every suggestion of each field the
 * number beside it is the number of specimens the search finds with the value in the box as the click puts it
 * there (a value with a comma in double quotes), the form's family and "contains".
 *
 * What the search returns, and this test holds: the form sends family = formicidae, so a specimen of another
 * family is not found; it sends the red flag option "exclude", as the classic form does (Brian Fisher, 23 Dec 2026,
 * 09:54: "the new search page leaves out red-flagged specimens by default, in every view, count, suggestion number,
 * map and download"; until then it sent none and a red-flagged specimen was found), so a red-flagged specimen is
 * not found and not counted. Before, the number was the specimens of the exact value in every family: 5 beside
 * "B. Fisher" (3 ants, the red-flagged one and the bee), whose search finds 6.
 */
public class SuggestCountsDbTest extends TestCase {

    private Connection connection;
    private int n = 0;

    private void specimen(String family, String flag, String collector, String method, String habitat, String owner) throws Exception {
        exec(connection, "insert into specimen (code, taxon_name, status, country, family, subfamily, genus, species, flag, collectedby, method, habitat, ownedBy)"
            + " values ('sg" + (++n) + "', 'myrmicinaepheidole a', 'valid', 'Madagascar', '" + family + "', 'myrmicinae', 'pheidole', 'a', "
            + (flag == null ? "null" : "'" + flag + "'") + ", " + q(collector) + ", " + q(method) + ", " + q(habitat) + ", " + q(owner) + ")");
    }

    private static String q(String v) {
        return v == null ? "null" : "'" + v.replace("'", "''") + "'";
    }

    protected void setUp() throws Exception {
        connection = NumbersTestDb.connect();
        NumbersTestDb.create(connection);
        exec(connection, "alter table specimen add column collectedby varchar(128), add column method varchar(128), add column habitat varchar(128)");
        for (int i = 0; i < 3; i++) specimen("formicidae", null, "B. Fisher", "sifted litter", "rainforest", "CAS");
        for (int i = 0; i < 2; i++) specimen("formicidae", null, "B. Fisher et al.", "Sifted litter (leaf mold)", "montane rainforest", "CASC");
        specimen("formicidae", null, "b. fisher", "hand collected", "Rainforest", "MCZ");
        specimen("formicidae", "red", "B. Fisher", "sifted litter", "rainforest", "CAS");          // red-flagged
        specimen("apidae", null, "B. Fisher", "sifted litter", "rainforest", "CAS");               // not an ant
        for (int i = 0; i < 2; i++) specimen("formicidae", null, "Fisher, Griswold et al.", "pitfall", "for\u00EAt humide", "CAS");
        specimen("formicidae", null, "Fr\u00E8re Apollinaire", "pitfall trap", "foret humide", "MNHN");
        specimen("formicidae", null, null, null, null, null);
        // genus Apis, family Apidae: three specimens (Brian Fisher's test of the Family box, 23 Dec 2026)
        for (int i = 0; i < 3; i++)
            exec(connection, "insert into specimen (code, taxon_name, status, country, family, subfamily, genus, species, collectedby)"
                + " values ('apis" + i + "', 'apinaeapis mellifera', 'valid', 'Madagascar', 'apidae', 'apinae', 'apis', 'mellifera', 'A. Beekeeper')");
        FieldValues.populate(connection);
    }

    protected void tearDown() throws Exception {
        if (connection != null) connection.close();
    }

    /** The search a click on the suggestion starts: the value in the box as the page writes it, the form's defaults. */
    private int searchCount(String field, String value) throws Exception {
        return searchCount(field, value, FieldValues.FORM_FAMILY);
    }

    private int searchCount(String field, String value, String family) throws Exception {
        AdvancedSearch search = new AdvancedSearch();
        if (!family.isEmpty()) {
            search.setFamily(family);
            search.setFamilySearchType("equals");
        } else search.setIsIgnoreInsufficientCriteria(true);
        search.setRedFlagOption("exclude");   // the form's hidden field (FieldValues.FORM_RED_FLAG; RedFlagDefaultDbTest)
        String box = value.indexOf(',') >= 0 ? '"' + value.replace("\"", "") + '"' : value;   // searchForm.js withChosen
        switch (field) {
            case "collectedBy": search.setCollectedBy(box); search.setCollectedBySearchType(FieldValues.FORM_MATCH); break;
            case "method": search.setMethod(box); search.setMethodSearchType(FieldValues.FORM_MATCH); break;
            case "habitat": search.setHabitat(box); search.setHabitatSearchType(FieldValues.FORM_MATCH); break;
            default: search.setOwnedBy(box); search.setOwnedBySearchType(FieldValues.FORM_MATCH);
        }
        search.setConnection(connection);
        return search.countPaged();
    }

    public void testTheNumberBesideASuggestionIsTheNumberOfResultsOfItsSearch() throws Exception {
        String[][] typed = {{"collectedBy", "fisher"}, {"collectedBy", "fr"}, {"method", "litter"}, {"method", "pit"}, {"habitat", "forest"},
                            {"habitat", "foret"}, {"ownedBy", "cas"}, {"ownedBy", "m"}};
        int checked = 0;
        for (String[] t : typed) {
            List<FieldValues.Value> found = FieldValues.find(t[0], t[1]);
            assertFalse(t[0] + " " + t[1] + ": no suggestion", found.isEmpty());
            for (FieldValues.Value v : found) {
                assertEquals(t[0] + " \"" + v.value + "\": the number beside the suggestion and the results of its search", searchCount(t[0], v.value), v.count);
                ++checked;
            }
        }
        assertTrue(checked >= 14);
    }

    private AdvancedSearch apis(String family) {
        AdvancedSearch search = new AdvancedSearch();
        if (family != null) {
            search.setFamily(family);
            search.setFamilySearchType("equals");
        }
        search.setGenus("Apis");
        search.setGenusSearchType("equals");
        search.setConnection(connection);
        return search;
    }

    /** Genus Apis: with the form's default (ants) nothing, and the sentence counts the three bees; with Family
     *  Apidae and with the Family box cleared the three are found. */
    public void testGenusApisWithTheDefaultWithApidaeAndWithTheFamilyCleared() throws Exception {
        assertEquals("the default: ants only", 0, apis(FieldValues.FORM_FAMILY).countPaged());
        assertEquals(3, org.calacademy.antweb.search.OtherFamilies.count(apis(FieldValues.FORM_FAMILY)));
        assertEquals("No ants found. 3 specimens in other families match:", org.calacademy.antweb.search.OtherFamilies.words(3));
        assertEquals("Family Apidae", 3, apis("Apidae").countPaged());
        assertEquals("Family cleared: a genus alone is enough to search", 3, apis("").countPaged());
        assertEquals(3, apis(null).countPaged());
        // an ant genus: its search finds ants, and no other family has it
        AdvancedSearch pheidole = apis(FieldValues.FORM_FAMILY);
        pheidole.setGenus("Pheidole");
        assertTrue(pheidole.countPaged() > 0);
        assertEquals(0, org.calacademy.antweb.search.OtherFamilies.count(pheidole) - pheidole.countPaged());
        // suggestions: the beekeeper is suggested for Apidae and for every family, not for ants
        assertTrue(FieldValues.find("collectedBy", "beek").isEmpty());
        assertEquals(3, FieldValues.find("collectedBy", "beek", "Apidae").get(0).count);
        assertEquals(3, FieldValues.find("collectedBy", "beek", "").get(0).count);
    }

    /** The numbers follow the family in the form's Family box: another family, and the box cleared (every family). */
    public void testTheNumbersFollowTheFamilyChosen() throws Exception {
        for (String family : new String[] {"Apidae", ""}) {
            for (String[] t : new String[][] {{"collectedBy", "fisher"}, {"method", "litter"}, {"habitat", "forest"}, {"ownedBy", "cas"}}) {
                List<FieldValues.Value> found = FieldValues.find(t[0], t[1], family);
                assertFalse(family + " " + t[0] + ": no suggestion", found.isEmpty());
                for (FieldValues.Value v : found)
                    assertEquals("family \"" + family + "\" " + t[0] + " \"" + v.value + "\"", searchCount(t[0], v.value, family), v.count);
            }
        }
        assertEquals("the bee", 1, FieldValues.find("collectedBy", "fisher", "Apidae").get(0).count);
        assertEquals("3 + 2 + 1 ants and the bee; not the red-flagged ant", 7, FieldValues.containsCount("collectedBy", "B. Fisher", ""));
    }

    /** What the search returns, in numbers: "B. Fisher" finds the 3 + 2 + 1 ants whose collector contains it, not
     *  the red-flagged ant nor the two of "Fisher, Griswold et al."; the specimen of another family is not found. */
    public void testWhatTheSearchReturnsForNonAntsAndRedFlags() throws Exception {
        assertEquals("3 B. Fisher + 2 et al. + 1 b. fisher; not the red-flagged ant, not the specimen of another family", 6, searchCount("collectedBy", "B. Fisher"));
        assertEquals(6, FieldValues.containsCount("collectedBy", "B. Fisher", FieldValues.FORM_FAMILY));
        assertEquals(2, searchCount("collectedBy", "Fisher, Griswold et al."));
        assertEquals(2, FieldValues.containsCount("collectedBy", "Fisher, Griswold et al.", FieldValues.FORM_FAMILY));
        // another family is found when the search asks for it: nothing here changes that
        AdvancedSearch bees = new AdvancedSearch();
        bees.setFamily("apidae");
        bees.setFamilySearchType("equals");
        bees.setCollectedBy("B. Fisher");
        bees.setCollectedBySearchType("contains");
        bees.setConnection(connection);
        assertEquals(1, bees.countPaged());
    }
}
