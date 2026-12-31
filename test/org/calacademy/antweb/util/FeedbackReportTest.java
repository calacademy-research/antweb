package test.org.calacademy.antweb.util;

import java.util.HashMap;
import java.util.Map;

import junit.framework.TestCase;

import org.calacademy.antweb.util.Feedback;
import org.calacademy.antweb.util.FeedbackReports;

/**
 * "See something amiss? Let us know." (Brian Fisher, 2026-12-29, D-743): the link opens the feedback form, the report
 * is kept on AntWeb with the upload group of its record, and the curator who got the old email gets a notice with
 * the record's address on its first line. A curator sees and closes the reports of the own group only.
 */
public class FeedbackReportTest extends TestCase {

    public void testAReportNeedsWordsAndIsNotAVerdict() {
        assertNull(new Feedback.Entry("err", "The collector is misspelled", "", "/specimen.do").problem());
        assertNotNull("a report without a word says nothing", new Feedback.Entry("err", "  ", "", "/specimen.do").problem());
        assertNull("yes and no stay as they were", new Feedback.Entry("yes", "", "", "/specimen.do").problem());
        assertNotNull(new Feedback.Entry("maybe", "x", "", "/specimen.do").problem());
    }

    public void testCollectionAndLocalityPagesKeepTheirCode() {
        assertEquals("/collection.do (BLF30605)", Feedback.pageText("/collection.do", null, null, null, null, "BLF30605"));
        assertEquals("as written: these codes are not all capitals", "/locality.do (Galoko_520)", Feedback.pageText("/locality.do", null, null, null, null, " Galoko_520 "));
        assertEquals(" data-fb-code=\"Galoko_520\"", Feedback.recordData("Galoko_520"));
        assertEquals("a code with a quote is not handed over", "", Feedback.recordData("x\" onclick=\"y"));
        assertEquals("", Feedback.recordData(null));
        // review of 361e0ec: real codes have commas, spaces, slashes and accents (codes AntWeb makes from coordinates,
        // old collection codes); they keep their routing. Quotes, angle brackets, brackets and control characters do not.
        assertEquals("/locality.do (loc-12.5,49.25)", Feedback.pageText("/locality.do", null, null, null, null, "loc-12.5,49.25"));
        assertEquals("/collection.do (JTL 4/1998 Vi\u00e7osa)", Feedback.pageText("/collection.do", null, null, null, null, "JTL 4/1998 Vi\u00e7osa"));
        assertEquals("collection JTL 4/1998 Vi\u00e7osa", FeedbackReports.record("/collection.do (JTL 4/1998 Vi\u00e7osa)"));
        assertEquals("a specimen page keeps the strict code", "", FeedbackReports.record("/specimen.do (CASENT 1,2)"));
        assertEquals(" data-fb-code=\"A &amp; B, 3\"", Feedback.recordData("A & B, 3"));
        for (String bad : new String[] {"a(b)", "a<b", "a>b", "a'b", "a\\b", "a\nb", "a\tb"})
            assertEquals(bad, "/locality.do", Feedback.pageText("/locality.do", null, null, null, null, bad));
        assertEquals("a specimen code stays strict", "/specimen.do", Feedback.pageText("/specimen.do", null, null, null, null, "CASENT 1,2"));
        assertEquals("the short address of a specimen", "/specimen.do (CASENT0172015)",
            Feedback.pageText("/specimen/CASENT0172015", null, null, null, null, "casent0172015"));
        assertEquals("only its own code", "/specimen/CASENT0172015",
            Feedback.pageText("/specimen/CASENT0172015", null, null, null, null, "casent0000001"));
        assertEquals("a code with other characters is not kept", "/locality.do",
            Feedback.pageText("/locality.do", null, null, null, null, "a b\"<script>"));
    }

    public void testTheRecordOfAPage() {
        assertEquals("specimen CASENT0172015", FeedbackReports.record("/specimen.do (CASENT0172015)"));
        assertEquals("specimen CASENT0172015", FeedbackReports.record("/specimenImages.do (CASENT0172015)"));
        assertEquals("collection BLF30605", FeedbackReports.record("/collection.do (BLF30605)"));
        assertEquals("locality Galoko_520", FeedbackReports.record("/locality.do (Galoko_520)"));
        assertEquals("", FeedbackReports.record("/description.do (species: Mystrium rogeri, tab Images)"));
        assertEquals("", FeedbackReports.record(null));
    }

    public void testTheLinkOfARecord() {
        String site = "https://www.antweb.org";
        assertEquals(site + "/specimen.do?code=CASENT0172015", FeedbackReports.link("/specimen.do (CASENT0172015)", site));
        assertEquals(site + "/collection.do?name=BLF30605", FeedbackReports.link("/collection.do (BLF30605)", site));
        assertEquals(site + "/locality.do?code=Galoko_520", FeedbackReports.link("/locality.do (Galoko_520)", site));
        assertEquals("another page: its path", site + "/description.do",
            FeedbackReports.link("/description.do (species: Mystrium rogeri, tab Images)", site));
    }

    public void testTheNoticeStartsWithTheLinkAndCarriesTheReport() {
        String text = FeedbackReports.notice("https://www.antweb.org", 41, "/specimen.do (CASENT0172015)",
            "The collector is B.L. Fisher,\nnot Fischer.", "visitor@example.org");
        String[] lines = text.split("\n");
        assertEquals("the first line opens the record", "https://www.antweb.org/specimen.do?code=CASENT0172015", lines[0]);
        assertTrue(text.contains("specimen CASENT0172015"));
        assertTrue(text.contains("The collector is B.L. Fisher,"));
        assertTrue(text.contains("not Fischer."));
        assertTrue("who to answer", text.contains("visitor@example.org"));
        assertTrue("where it is kept", text.contains("https://www.antweb.org/feedback.do"));
        assertTrue(text.contains("41"));
        String anonymous = FeedbackReports.notice("https://www.antweb.org", 42, "/collection.do (BLF30605)", "wrong date", "");
        assertTrue(anonymous.contains("left no address"));
        assertEquals("AntWeb: something amiss with specimen CASENT0172015", FeedbackReports.subject("/specimen.do (CASENT0172015)"));
        assertEquals("AntWeb: something amiss on a page", FeedbackReports.subject("/description.do"));
    }

    public void testACuratorHandlesTheReportsOfTheOwnGroupOnly() {
        Map<String, String> own = row("err", "21");
        Map<String, String> other = row("err", "2");
        Map<String, String> none = row("err", "0");
        Map<String, String> answer = row("no", "21");
        assertTrue(FeedbackReports.mayHandle(false, 21, own));
        assertFalse(FeedbackReports.mayHandle(false, 21, other));
        assertFalse("a report without a group is the administrator's", FeedbackReports.mayHandle(false, 21, none));
        assertFalse("an answer about the site is the administrator's", FeedbackReports.mayHandle(false, 21, answer));
        assertFalse("a login without a group handles none", FeedbackReports.mayHandle(false, 0, none));
        assertTrue(FeedbackReports.mayHandle(true, 1, other));
        assertTrue(FeedbackReports.mayHandle(true, 0, answer));
    }

    public void testAReportIsNamedInTheList() {
        assertEquals("report", FeedbackReports.verdictLabel("err"));
        assertEquals("yes", FeedbackReports.verdictLabel("yes"));
        assertEquals("no", FeedbackReports.verdictLabel("no"));
    }

    private static Map<String, String> row(String verdict, String group) {
        Map<String, String> m = new HashMap<>();
        m.put("verdict", verdict);
        m.put("group_id", group);
        return m;
    }
}
