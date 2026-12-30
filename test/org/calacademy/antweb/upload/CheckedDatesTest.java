package test.org.calacademy.antweb.upload;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import junit.framework.TestCase;

import org.calacademy.antweb.Group;
import org.calacademy.antweb.curate.DatesToCheckAction;
import org.calacademy.antweb.upload.AntwebUpload;
import org.calacademy.antweb.upload.CheckedDates;
import org.calacademy.antweb.upload.MessageMgr;

/** The page of the dates of 1905 to check and its order (Brian Fisher, 2026-12-29, D-742). No database. */
public class CheckedDatesTest extends TestCase {

    private static CheckedDates.Row row(String code, String field, String date) {
        CheckedDates.Row r = new CheckedDates.Row();
        r.code = code; r.field = field; r.date = date; r.asWritten = date; r.taxonName = "myrmicinaepheidole a";
        return r;
    }

    public void testTheOtherDatesOfTheSpecimenDecideFirst() {
        CheckedDates.Row r = row("a", CheckedDates.DETERMINED, "1905-05-22");
        r.start = "1969-08-01";
        r.near = 5; r.others = 5;
        CheckedDates.judge(r);
        assertEquals(CheckedDates.DOES_NOT_FIT, r.likelihood);
        assertEquals("Determined before it was collected (1969-08-01).", r.reason);

        r = row("a", CheckedDates.START, "1905-05-22");
        r.determined = "1901-01-01";
        CheckedDates.judge(r);
        assertEquals(CheckedDates.DOES_NOT_FIT, r.likelihood);

        r = row("a", CheckedDates.END, "1905-05-22");
        r.start = "1969-08-01";
        CheckedDates.judge(r);
        assertEquals("The collecting ends before it starts (1969-08-01).", r.reason);
    }

    public void testTwoDatesBothMadeFromAYearSayNothingAboutEachOther() {
        CheckedDates.Row r = row("a", CheckedDates.DETERMINED, "1905-05-22");
        r.start = "1905-05-30";
        CheckedDates.judge(r);
        assertEquals(CheckedDates.NOT_KNOWN, r.likelihood);
    }

    /** "1905" alone is stored as 1905-01-01 and "2011" as 2011-01-01: only the years are compared (code review, 30 Dec 2026). */
    public void testAYearAloneIsNotReadAsTheFirstOfJanuary() {
        CheckedDates.Row r = row("a", CheckedDates.START, "1905-06-08");
        r.determined = "1905-01-01";
        CheckedDates.judge(r);
        assertEquals(r.reason, CheckedDates.NOT_KNOWN, r.likelihood);
    }

    public void testACollectingOfManyYearsDoesNotFit() {
        CheckedDates.Row r = row("a", CheckedDates.START, "1905-04-23");
        r.end = "1940-06-30";
        r.near = 3; r.others = 3;
        CheckedDates.judge(r);
        assertEquals(CheckedDates.DOES_NOT_FIT, r.likelihood);
        assertEquals("The collecting lasts 35 years (1905 to 1940-06-30).", r.reason);
        r = row("a", CheckedDates.END, "1905-04-23");
        r.start = "1904-11-30";
        CheckedDates.judge(r);
        assertEquals("a trip over the new year is no reason", CheckedDates.NOT_KNOWN, r.likelihood);
    }

    public void testThePersonsOtherDatesDecideNext() {
        CheckedDates.Row r = row("a", CheckedDates.START, "1905-05-22");
        r.collectedBy = "Ward"; r.others = 12;
        CheckedDates.judge(r);
        assertEquals(CheckedDates.PROBABLY_WRONG, r.likelihood);
        assertEquals("Collected by Ward: 12 other dates in these uploads, none from 1895 to 1915.", r.reason);
        r.near = 3;
        CheckedDates.judge(r);
        assertEquals(CheckedDates.MAY_BE_RIGHT, r.likelihood);
        assertEquals("Collected by Ward: 3 other dates from 1895 to 1915.", r.reason);
    }

    public void testThePageEscapesAndMarks() {
        CheckedDates.Row open = row("x<1", CheckedDates.START, "1905-04-23");
        open.year = 1940; open.collectedBy = "<b>Forel</b>"; CheckedDates.judge(open);
        CheckedDates.Row done = row("a2", CheckedDates.START, "1905-04-23");
        done.year = 1940; CheckedDates.judge(done); done.checkedBy = "michele"; done.checkedOn = "2026-12-30";
        String html = DatesToCheckAction.sheetHtml(List.of(open, done), 21, null, "<csrf>", "https://x");
        assertFalse(html, html.contains("<b>Forel</b>"));
        assertTrue(html, html.contains("value=\"x&lt;1|start|1905-04-23\""));
        assertTrue(html, html.contains("Checked, right"));
        assertTrue(html, html.contains("1 date to check"));
        assertTrue(html, html.contains("1 date checked, right"));
        assertTrue("a marked date can be taken back", html.contains("value=\"takeBack\""));
        String none = DatesToCheckAction.sheetHtml(new ArrayList<>(), 21, null, "", "https://x");
        assertTrue(none, none.contains("No dates to check."));
    }

    public void testTheDownloadHoldsWhatThePageShows() {
        CheckedDates.Row r = row("a2", CheckedDates.START, "1905-04-23");
        r.year = 1940; r.collectedBy = "=cmd"; CheckedDates.judge(r);
        String[] lines = DatesToCheckAction.tsv(List.of(r)).split("\n");
        assertEquals(lines[0].split("\t", -1).length, lines[1].split("\t", -1).length);
        assertTrue(lines[1], lines[1].contains("'=cmd"));
    }

    public void testTheReportOfAnUploadLinksThePageOfItsGroup() {
        Set<String> none = Set.of();
        assertEquals("the row's words are those of D-690", AntwebUpload.yearMadeADateRow("Date collected start", "1905-04-23", "1905-04-23"),
            AntwebUpload.yearMadeADateRow(none, "a2", CheckedDates.START, "1905-04-23", "1905-04-23"));
        MessageMgr m = new MessageMgr();
        Group g = new Group();
        g.setId(21);
        m.addToMessages(MessageMgr.dateMadeFromYear, "Date collected start: 1905-04-23.");
        m.compileMessages(g);
        String href = null;
        for (MessageMgr.ReportSection s : m.reportSections()) if (MessageMgr.dateMadeFromYear.equals(s.key)) href = s.listHref;
        assertNotNull(href);
        assertTrue(href, href.endsWith("/datesToCheck.do?groupId=21"));
    }
}
