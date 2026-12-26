package test.org.calacademy.antweb.upload;

import java.util.ArrayList;
import java.util.List;

import junit.framework.TestCase;

import org.calacademy.antweb.Status;
import org.calacademy.antweb.curate.NameUpdatesAction;
import org.calacademy.antweb.upload.CurrentValidNameRule;
import org.calacademy.antweb.upload.SharedNameChoices;
import org.calacademy.antweb.upload.SharedNames;
import org.calacademy.antweb.upload.SpellingHistory;

/**
 * The curator says which species a shared name means (Brian Fisher, 25 Dec 2026, D-693); the author and year of the
 * file decide by themselves. Without a database; the database half is in SpellingHistoryDbTest.
 */
public class SharedNameChoicesTest extends TestCase {

    private static final List<SharedNames.AntcatTaxon> SAUTERI = List.of(
        new SharedNames.AntcatTaxon(1, "Pachycondyla sauteri", "Wheeler, 1906", "obsolete combination", "Cryptopone sauteri"),
        new SharedNames.AntcatTaxon(2, "Pachycondyla sauteri", "Forel, 1912", "obsolete combination", "Ectomomyrmex sauteri"));

    public void testTheAuthorAndYearInTheirManyForms() {
        for (String form : new String[] {"Forel, 1912", "(Forel, 1912)", "Forel 1912b", "Forel, in Emery, 1912", "A. Forel, 1912", "FOREL, 1912", "Forel & Emery, 1912"})
            assertEquals(form, "forel 1912", SharedNameChoices.authorKey(form));
        assertEquals("andre 1881", SharedNameChoices.authorKey("Andr\u00e9, 1881"));
        assertEquals("wheeler 1906", SharedNameChoices.authorKey("(Wheeler, W.M., 1906)"));
        for (String none : new String[] {null, "", "Forel", "1912", "sp. 1"}) assertNull(none, SharedNameChoices.authorKey(none));
    }

    public void testTheAuthorAndYearDecideOnlyWhenOneSpeciesIsLeft() {
        assertEquals("Ectomomyrmex sauteri", SharedNameChoices.byAuthor(SAUTERI, "(Forel, 1912)"));
        assertEquals("Cryptopone sauteri", SharedNameChoices.byAuthor(SAUTERI, "Wheeler, 1906"));
        assertNull("another year", SharedNameChoices.byAuthor(SAUTERI, "Forel, 1913"));
        assertNull("no author", SharedNameChoices.byAuthor(SAUTERI, ""));
        List<SharedNames.AntcatTaxon> twice = new ArrayList<>(SAUTERI);
        twice.add(new SharedNames.AntcatTaxon(3, "Pachycondyla sauteri", "Forel, 1912", "homonym", "Bothroponera sauteri"));
        assertNull("one author, one year, two species", SharedNameChoices.byAuthor(twice, "Forel, 1912"));
    }

    /** The choice comes before the rule for the name, and only while its species is valid. */
    public void testTheChoiceComesBeforeTheRuleOfTheName() throws Exception {
        for (String status : new String[] {Status.VALID, Status.SYNONYM}) {
            CurrentValidNameRule.Result r = CurrentValidNameRule.decide(SharedNameReportTest.SAUTERI, new CurrentValidNameRule.Lookup() {
                public CurrentValidNameRule.TaxonRow getTaxon(String n) {
                    if (SharedNameReportTest.SAUTERI.equals(n)) return new CurrentValidNameRule.TaxonRow(Status.OBSOLETE_COMBINATION, "ponerinaecryptopone sauteri");
                    return new CurrentValidNameRule.TaxonRow(n.contains("ectomomyrmex") ? status : Status.VALID, null);
                }
                public String getCurrentValidTaxonName(String n) { return n; }
                public boolean isHomonym(String n) { return false; }
                public SpellingHistory.Answer chosen(String n) {
                    SpellingHistory.Name now = new SpellingHistory.Name(2, "ponerinae", "ectomomyrmex", "sauteri", "", "valid");
                    return new SpellingHistory.Answer(now, new SpellingHistory.Row(2, "pachycondyla sauteri", now.key(), null, "valid", SpellingHistory.Kind.OTHER, null, "yes"), null);
                }
            });
            assertEquals(Status.VALID.equals(status) ? "ponerinaeectomomyrmex sauteri" : "ponerinaecryptopone sauteri", r.taxonName);
            assertEquals(SharedNameReportTest.SAUTERI, r.originalTaxonName);
        }
    }

    public void testThePage() throws Exception {
        SharedNameChoices.Choice a = new SharedNameChoices.Choice(11, "Cryptopone sauteri"), b = new SharedNameChoices.Choice(22, "Ectomomyrmex sauteri");
        a.authors.add("Wheeler, 1906");
        b.authors.add("Forel, 1912");
        SharedNameChoices.Row row = new SharedNameChoices.Row();
        row.code = "casent0009<x>";
        row.filed = SharedNameReportTest.SAUTERI;
        row.country = "Taiwan";
        row.antcatId = 22;
        row.decidedBy = "Curator";
        row.decidedOn = "2026-12-26";
        String html = NameUpdatesAction.chooseHtml(SharedNameReportTest.SAUTERI, 1, true, List.of(a, b), List.of(row), "Saved for 1 specimen.", "", "https://x");
        assertTrue(html, html.contains("Wheeler, 1906: now <i>Cryptopone sauteri</i>") && html.contains("Forel, 1912: now <i>Ectomomyrmex sauteri</i>"));
        assertTrue(html, html.contains("value=\"22\" required") && html.contains("Not sure") && html.contains("All 1 specimen<"));
        assertTrue(html, html.contains("<i>Ectomomyrmex sauteri</i> (Curator, 2026-12-26)"));
        assertFalse("a code is escaped", html.contains("<x>"));
        assertFalse("one species left: no form", NameUpdatesAction.chooseHtml(SharedNameReportTest.SAUTERI, 1, true, List.of(a), List.of(row), null, "", "").contains("<form"));
        assertFalse("no specimens: no form", NameUpdatesAction.chooseHtml(SharedNameReportTest.SAUTERI, 1, true, List.of(a, b), List.of(), null, "", "").contains("<form"));
    }
}
