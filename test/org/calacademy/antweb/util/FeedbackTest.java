package test.org.calacademy.antweb.util;

import java.util.Arrays;

import junit.framework.TestCase;

import org.calacademy.antweb.util.Feedback;

/**
 * Feedback on the new search and tools (Brian Fisher, 2026-12-19: "there must be some way to get feedback"): a short
 * form on the tool pages (useful or not, an optional comment, an optional email), human-checked, rate-limited per
 * network, stored in the database and listed on feedback.do for admins; nothing is emailed per answer.
 */
public class FeedbackTest extends TestCase {

    public void testAnAnswerNeedsAVerdictAndKeepsWithinLimits() {
        assertNull(new Feedback.Entry("yes", "", "", "/advancedSearch.do").problem());
        assertNull(new Feedback.Entry("no", "The label is too small", "me@example.org", "/advancedSearch.do").problem());
        assertNotNull(new Feedback.Entry("maybe", "", "", "/x.do").problem());
        assertNotNull(new Feedback.Entry(null, "", "", "/x.do").problem());
        assertNotNull(new Feedback.Entry("yes", "", "not an email", "/x.do").problem());
        char[] longText = new char[Feedback.COMMENT_MAX + 1];
        Arrays.fill(longText, 'a');
        assertNotNull(new Feedback.Entry("yes", new String(longText), "", "/x.do").problem());
    }

    public void testThePageIsAPathOnThisSiteOnly() {
        assertEquals("/advancedSearch.do", Feedback.pagePath("/advancedSearch.do?output=viewImages&name=x"));
        assertEquals("/advancedSearch.do", Feedback.pagePath("https://www.antweb.org/advancedSearch.do?x=1"));
        assertEquals("", Feedback.pagePath("javascript:alert(1)"));
        assertEquals("", Feedback.pagePath(null));
    }

    public void testAtMostTenAnswersAnHourFromOneNetwork() {
        Feedback.resetLimits();
        long now = 1_000_000L;
        for (int i = 0; i < Feedback.MAX_PER_HOUR; i++) assertTrue(Feedback.allow("203.0.113.5", now + i));
        assertFalse(Feedback.allow("203.0.113.5", now + 100));
        assertTrue(Feedback.allow("198.51.100.7", now + 100));
        assertTrue(Feedback.allow("203.0.113.5", now + 3_600_001L));
    }

    // The weekly digest (Brian Fisher, 2026-12-19): on Mondays the daily update emails the past week's answers.
    public void testTheDigestIsSentOnMondaysOnly() {
        assertTrue(Feedback.isDigestDay(java.time.LocalDate.of(2026, 12, 21)));    // a Monday
        assertFalse(Feedback.isDigestDay(java.time.LocalDate.of(2026, 12, 19)));   // a Saturday
    }

    public void testTheDigestSumsTheWeekAndListsEachAnswer() {
        java.util.List<java.util.Map<String, String>> rows = new java.util.ArrayList<>();
        rows.add(java.util.Map.of("created", "2026-12-20 09:12:00", "verdict", "yes", "comment", "", "email", "", "page", "/advancedSearch.do", "login_id", "0"));
        rows.add(java.util.Map.of("created", "2026-12-18 17:40:00", "verdict", "no", "comment", "The label is too small", "email", "a@b.org", "page", "/advancedSearch.do", "login_id", "12"));
        String text = Feedback.digest(rows);
        assertTrue(text, text.startsWith("2 answers in the past week: 1 useful, 1 not useful."));
        assertTrue(text, text.contains("The label is too small"));
        assertTrue(text, text.contains("a@b.org"));
        assertNull(Feedback.digest(new java.util.ArrayList<>()));
    }
}
