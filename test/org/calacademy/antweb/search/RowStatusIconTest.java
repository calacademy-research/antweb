package test.org.calacademy.antweb.search;

import junit.framework.TestCase;

import org.calacademy.antweb.search.AdvancedSearchResults;
import org.calacademy.antweb.search.ResultItem;

/**
 * The status icon of a row of a search's list by genus or by subfamily is the genus's or the subfamily's own status,
 * the same whatever the search (Brian Fisher, 24 Dec 2026: one of the seven worst faults of the search tools). The row
 * is one specimen of the genus, and the icon showed that specimen's status: Camponotus carried the red icon of one
 * unrecognized species name and Tetramorium the "M" of a morphospecies, and the icon changed with the search.
 * Without a database.
 */
public class RowStatusIconTest extends TestCase {

    private static ResultItem item(String subfamily, String genus, String species, String status) {
        ResultItem r = new ResultItem();
        r.setFamily("formicidae");
        r.setSubfamily(subfamily);
        r.setGenus(genus);
        r.setSpecies(species);
        r.setStatus(status);
        return r;
    }

    // 1. Comoros by genus: Camponotus carried a red icon and Tetramorium an "M", because the row is a specimen of the
    //    genus and the icon showed that specimen's status (an unrecognized name, a morphospecies).
    public void testTheIconOfAGenusRowIsTheGenussOwnStatusNotItsSpecimens() {
        java.util.Map<String, String> statuses = new java.util.HashMap<>();
        statuses.put("camponotus", "valid");
        statuses.put("form_gen01", "morphotaxon");
        AdvancedSearchResults.GenusStatus before = AdvancedSearchResults.setGenusStatus((subfamily, genus) -> statuses.get(genus));
        try {
            AdvancedSearchResults results = new AdvancedSearchResults();
            assertEquals("valid", results.rowStatusShown(item("formicinae", "camponotus", "notinantcat", "unrecognized"), "genus"));
            assertEquals("valid", results.rowStatusShown(item("formicinae", "camponotus", "cm01", "morphotaxon"), "genus"));
            assertEquals("morphotaxon", results.rowStatusShown(item("formicinae", "form_gen01", "sp1", "morphotaxon"), "genus"));
            assertEquals("a genus AntWeb has no row for", "unrecognized", results.rowStatusShown(item("formicinae", "nogenus", "x", "valid"), "genus"));
            // a species row keeps its own status
            assertEquals("unrecognized", results.rowStatusShown(item("formicinae", "camponotus", "notinantcat", "unrecognized"), "species"));
            assertEquals("morphotaxon", results.rowStatusShown(item("formicinae", "camponotus", "cm01", "morphotaxon"), ""));
        } finally {
            AdvancedSearchResults.setGenusStatus(before);
        }
    }

    public void testTheIconOfASubfamilyRowIsTheSubfamilysOwnStatus() {
        java.util.Map<String, String> statuses = new java.util.HashMap<>();
        statuses.put("formicinae", "valid");
        statuses.put("dolichoderinae", "valid");
        java.util.function.Function<String, String> before = AdvancedSearchResults.setSubfamilyStatus(statuses::get);
        try {
            AdvancedSearchResults results = new AdvancedSearchResults();
            assertEquals("valid", results.rowStatusShown(item("formicinae", "camponotus", "notinantcat", "unrecognized"), "subfamily"));
            assertEquals("valid", results.rowStatusShown(item("dolichoderinae", "tapinoma", "tm01", "morphotaxon"), "subfamily"));
            assertEquals("unrecognized", results.rowStatusShown(item("gryllinae", "teleogryllus", "x", "valid"), "subfamily"));
        } finally {
            AdvancedSearchResults.setSubfamilyStatus(before);
        }
    }

    // The reviewers, 24 Dec 2026, on production: Lepisiota green for the Comoros, Formicinae red for the Comoros and
    // green for Madagascar, Ponerinae the reverse. A row's icon is the same whatever the search found of it.
    public void testAGenusOrSubfamilyRowShowsTheSameStatusWhateverTheSearch() {
        java.util.Map<String, String> genera = new java.util.HashMap<>();
        genera.put("lepisiota", "valid");
        java.util.Map<String, String> subfamilies = new java.util.HashMap<>();
        subfamilies.put("formicinae", "valid");
        AdvancedSearchResults.GenusStatus beforeGenus = AdvancedSearchResults.setGenusStatus((subfamily, genus) -> genera.get(genus));
        java.util.function.Function<String, String> beforeSubfamily = AdvancedSearchResults.setSubfamilyStatus(subfamilies::get);
        try {
            AdvancedSearchResults results = new AdvancedSearchResults();
            // the specimen that stands for the row differs from search to search: every status a specimen's name can have
            String[] ofTheSpecimen = {"valid", "morphotaxon", "indetermined", "unrecognized", "synonym", "homonym",
                "unidentifiable", "unavailable", "original combination", "obsolete combination", "", null};
            for (String status : ofTheSpecimen) {
                assertEquals("genus row, specimen " + status, "valid", results.rowStatusShown(item("formicinae", "lepisiota", "x", status), "genus"));
                assertEquals("subfamily row, specimen " + status, "valid", results.rowStatusShown(item("formicinae", "lepisiota", "x", status), "subfamily"));
            }
        } finally {
            AdvancedSearchResults.setGenusStatus(beforeGenus);
            AdvancedSearchResults.setSubfamilyStatus(beforeSubfamily);
        }
    }
}
