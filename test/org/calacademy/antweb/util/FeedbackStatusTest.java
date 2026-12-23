package test.org.calacademy.antweb.util;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import junit.framework.TestCase;

import org.calacademy.antweb.util.Feedback;

/**
 * Managing the Feedback answers (Brian Fisher, 2026-12-23: "how will I know if there is a new feedback ... a red dot
 * ... a click mark if I dealt with them ... we need a system to manage them"): each answer has a status (New, In
 * progress, Done, No action) with a note, who and when; administrators see the number of New answers as a red badge;
 * the Monday digest lists what is still open; feedback.do?format=tsv gives the open answers as plain lines. The
 * parts without a database.
 */
public class FeedbackStatusTest extends TestCase {

    private static Map<String, String> row(String id, String status, String verdict, String comment) {
        Map<String, String> m = new HashMap<>();
        m.put("id", id);
        m.put("created", "2026-12-20 09:12:00");
        m.put("status", status);
        m.put("verdict", verdict);
        m.put("comment", comment);
        m.put("email", "");
        m.put("page", "/advancedSearch.do (Map)");
        m.put("login_id", "0");
        return m;
    }

    public void testTheFourStatusValuesAndNothingElse() {
        assertEquals(List.of("new", "progress", "done", "noaction"), Feedback.STATUSES);
        for (String s : Feedback.STATUSES) assertTrue(s, Feedback.isStatus(s));
        for (String s : new String[] {null, "", "NEW", "closed", "done ", "new' or 1=1"}) assertFalse(String.valueOf(s), Feedback.isStatus(s));
        assertEquals("New", Feedback.statusLabel("new"));
        assertEquals("In progress", Feedback.statusLabel("progress"));
        assertEquals("Done", Feedback.statusLabel("done"));
        assertEquals("No action", Feedback.statusLabel("noaction"));
    }

    public void testARowWithoutAStatusIsNew() {
        assertEquals("new", Feedback.statusOf(row("1", null, "yes", "")));
        assertEquals("new", Feedback.statusOf(row("1", "", "yes", "")));
        assertEquals("new", Feedback.statusOf(row("1", "something", "yes", "")));
        assertEquals("done", Feedback.statusOf(row("1", "done", "yes", "")));
    }

    public void testTheButtonsOfEachState() {
        assertEquals(List.of("progress", "done", "noaction"), Feedback.nextStatuses("new"));
        assertEquals(List.of("done", "noaction", "new"), Feedback.nextStatuses("progress"));
        assertEquals(List.of("new"), Feedback.nextStatuses("done"));
        assertEquals(List.of("new"), Feedback.nextStatuses("noaction"));
        assertEquals("Reopen", Feedback.buttonLabel("new"));
        assertEquals("In progress", Feedback.buttonLabel("progress"));
        assertEquals("Done", Feedback.buttonLabel("done"));
        assertEquals("No action", Feedback.buttonLabel("noaction"));
    }

    public void testOnlyTheChangesTheButtonsOffer() {
        assertTrue(Feedback.mayChange("new", "done"));
        assertTrue(Feedback.mayChange("new", "progress"));
        assertTrue(Feedback.mayChange("progress", "noaction"));
        assertTrue(Feedback.mayChange("done", "new"));
        assertFalse(Feedback.mayChange("done", "noaction"));
        assertFalse(Feedback.mayChange("new", "new"));
        assertFalse(Feedback.mayChange("new", "closed"));
        assertFalse(Feedback.mayChange("new", null));
        assertFalse(Feedback.mayChange("closed", "done"));
    }

    public void testTheNoteIsOneShortLine() {
        assertEquals("", Feedback.noteText(null));
        assertEquals("Fixed in #514", Feedback.noteText("  Fixed in #514 \n"));
        assertEquals("Replied by email, twice", Feedback.noteText("Replied\tby email,\r\n twice"));
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < Feedback.NOTE_MAX + 50; i++) sb.append('a');
        assertEquals(Feedback.NOTE_MAX, Feedback.noteText(sb.toString()).length());
        assertEquals(500, Feedback.NOTE_MAX);
        // kept as typed (the page escapes it when it shows it)
        assertEquals("<b>x</b> \"q\"", Feedback.noteText("<b>x</b> \"q\""));
    }

    public void testWhoSetTheStatusAndWhenInOneLine() {
        Map<String, String> r = row("7", "done", "no", "x");
        r.put("status_note", "Fixed in #514");
        r.put("status_by", "23");
        r.put("status_by_name", "Jane Doe");
        r.put("status_at", "2026-12-23 08:10:00");
        assertEquals("by Jane Doe, 2026-12-23 08:10", Feedback.statusLine(r));
        r.put("status_by_name", "");
        assertEquals("by login 23, 2026-12-23 08:10", Feedback.statusLine(r));
        assertEquals("", Feedback.statusLine(row("8", "new", "yes", "")));
    }

    public void testTheTabsOfTheList() {
        assertEquals("open", Feedback.tabOf(null));
        assertEquals("open", Feedback.tabOf(""));
        assertEquals("open", Feedback.tabOf("x' or 1=1"));
        assertEquals("done", Feedback.tabOf("done"));
        assertEquals("noaction", Feedback.tabOf("noaction"));
        assertEquals("all", Feedback.tabOf("all"));
    }

    public void testTheBadgeShowsTheNumberOfNewAnswersAndNothingAtZero() {
        assertEquals("", Feedback.badgeHtml(0));
        assertEquals("", Feedback.badgeHtml(-1));
        String three = Feedback.badgeHtml(3);
        assertTrue(three, three.contains("aria-label=\"3 new answers\""));
        assertTrue(three, three.contains(">3</span>"));
        assertTrue(three, three.contains("class=\"fb-new-badge\""));
        assertTrue(Feedback.badgeHtml(1), Feedback.badgeHtml(1).contains("aria-label=\"1 new answer\""));
        assertTrue(Feedback.badgeHtml(1234), Feedback.badgeHtml(1234).contains(">1,234</span>"));
        // never for someone who is not an administrator, and without asking the database
        assertEquals("", Feedback.adminBadge(false));
    }

    public void testTheCountIsKeptForAFewMinutes() {
        Feedback.forgetNewCount();
        int[] asked = {0};
        Feedback.CountSource three = () -> { ++asked[0]; return 3; };
        long t = 1_000_000_000L;
        assertEquals(3, Feedback.newCount(t, three));
        assertEquals(3, Feedback.newCount(t + 1000, three));
        assertEquals(3, Feedback.newCount(t + Feedback.NEW_COUNT_MS - 1, three));
        assertEquals(1, asked[0]);
        assertEquals(3, Feedback.newCount(t + Feedback.NEW_COUNT_MS, three));
        assertEquals(2, asked[0]);
        assertEquals(3_600_000L, Feedback.NEW_COUNT_MS);   // one hour (Brian Fisher, 23 Dec 2026); a new answer or a status change drops the kept number at once
    }

    public void testTheCountIsDroppedWhenAnAnswerOrAStatusChanges() {
        Feedback.forgetNewCount();
        int[] asked = {0};
        int[] value = {3};
        Feedback.CountSource src = () -> { ++asked[0]; return value[0]; };
        long t = 2_000_000_000L;
        assertEquals(3, Feedback.newCount(t, src));
        value[0] = 4;
        assertEquals(3, Feedback.newCount(t + 5, src));
        Feedback.forgetNewCount();
        assertEquals(4, Feedback.newCount(t + 10, src));
        assertEquals(2, asked[0]);
    }

    public void testAMissingTableCountsAsZeroAndIsNotAskedAgainAtOnce() {
        Feedback.forgetNewCount();
        int[] asked = {0};
        Feedback.CountSource broken = () -> { ++asked[0]; throw new java.sql.SQLException("Table 'ant.feedback' doesn't exist"); };
        assertEquals(0, Feedback.newCount(5_000_000L, broken));
        assertEquals(0, Feedback.newCount(5_000_100L, broken));
        assertEquals(1, asked[0]);
        Feedback.forgetNewCount();
    }

    public void testTheDigestListsWhatIsStillOpenOldestFirst() {
        List<Map<String, String>> rows = new ArrayList<>();
        Map<String, String> a = row("3", "new", "no", "The label is too small");
        a.put("created", "2026-12-01 10:00:00");
        Map<String, String> b = row("9", "progress", "yes", "");
        b.put("status_note", "Asked Michele");
        rows.add(a);
        rows.add(b);
        String text = Feedback.digest(rows, 3, 1, "https://www.antweb.org");
        assertTrue(text, text.startsWith("3 new, 1 in progress. Open list: https://www.antweb.org/feedback.do\n"));
        assertTrue(text, text.indexOf("2026-12-01 10:00:00") < text.indexOf("In progress"));
        assertTrue(text, text.contains("New  not useful  /advancedSearch.do (Map)  from visitor"));
        assertTrue(text, text.contains("    The label is too small"));
        assertTrue(text, text.contains("    Note: Asked Michele"));
        assertTrue(text, text.contains("2 of the 4 open answers are listed"));
        assertNull(Feedback.digest(new ArrayList<>(), 0, 0, "https://www.antweb.org"));
        assertNull(Feedback.digest(null, 0, 0, "https://www.antweb.org"));
        String all = Feedback.digest(rows, 1, 1, "https://staging.antweb.org");
        assertTrue(all, all.startsWith("1 new, 1 in progress. Open list: https://staging.antweb.org/feedback.do\n"));
        assertFalse(all, all.contains("are listed"));
    }

    public void testATsvLineHasSevenFieldsWhateverTheCommentHolds() {
        Map<String, String> r = row("12", "new", "no", "first line\nsecond\tline\r\nthird");
        r.put("login_id", "23");
        r.put("login_found", "1");
        r.put("login_first_name", "Jane\t");
        r.put("login_last_name", "Doe");
        String line = Feedback.tsvLine(r);
        assertEquals("12\t2026-12-20 09:12:00\tnew\tno\t/advancedSearch.do (Map)\tJane Doe\tfirst line second line third", line);
        assertEquals(7, line.split("\t", -1).length);
        assertFalse(line.contains("\n"));
        assertEquals("a b", Feedback.tsvField("a\u0000\u000B\u2028b"));
        assertEquals("", Feedback.tsvField(null));
    }

    public void testTheTsvHasAHeaderAndOneLineAnAnswer() {
        List<Map<String, String>> rows = new ArrayList<>();
        rows.add(row("2", "progress", "yes", "ok"));
        rows.add(row("1", null, "no", ""));
        String text = Feedback.tsv(rows);
        String[] lines = text.split("\n", -1);
        assertEquals("id\tcreated\tstatus\tverdict\tpage\tfrom\tcomment", lines[0]);
        assertEquals(4, lines.length);   // header, two answers, the end of the last line
        assertEquals("", lines[3]);
        assertTrue(lines[2], lines[2].startsWith("1\t2026-12-20 09:12:00\tnew\tno\t"));
        assertEquals("id\tcreated\tstatus\tverdict\tpage\tfrom\tcomment\n", Feedback.tsv(new ArrayList<>()));
    }
}
