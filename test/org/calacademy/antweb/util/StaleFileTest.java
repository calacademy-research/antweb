package test.org.calacademy.antweb.util;

import junit.framework.TestCase;

import org.calacademy.antweb.util.StaleFile;

/**
 * AntCat's names file is written once a night (antcat-prod, ready about 01:30 Pacific). When a night is skipped the
 * server still gives yesterday's file, and AntWeb's import reported success on it (coordination board, 2026-12-17).
 * A file older than 24 hours is last night's export missing: the download counts as failed.
 */
public class StaleFileTest extends TestCase {

    private static final long HOUR = 3600 * 1000L;
    private static final long NOW = 1797500000000L;   // 2026-12-17 05:00 Pacific, about

    public void testTonightsFileIsFreshAtTheDailyUpdateAndWhenAnAdministratorImportsDuringTheDay() {
        assertNull("written 3.5 hours ago", StaleFile.problem(NOW - 3 * HOUR - HOUR / 2, NOW));
        assertNull("an import by hand at 23:00: 21.5 hours", StaleFile.problem(NOW - 21 * HOUR - HOUR / 2, NOW));
        assertNull("24 hours exactly is still fresh", StaleFile.problem(NOW - 24 * HOUR, NOW));
        assertEquals(24 * HOUR, StaleFile.MAX_AGE_MS);
    }

    public void testYesterdaysFileIsAMissedNight() {
        String problem = StaleFile.problem(NOW - 27 * HOUR - HOUR / 2, NOW);
        assertNotNull(problem);
        assertTrue(problem, problem.contains("27 hours old"));
        assertTrue("it says what that means: " + problem, problem.contains("last night's export did not run"));
        assertTrue("and the file's own date (UTC): " + problem, problem.matches(".*20\\d\\d-\\d\\d-\\d\\d \\d\\d:\\d\\d UTC.*"));
        assertNotNull("a week old", StaleFile.problem(NOW - 7 * 24 * HOUR, NOW));
    }

    public void testAFileWhoseDateIsNotKnownOrLiesAheadIsNotCalledOld() {
        assertNull("the server sent no Last-Modified", StaleFile.problem(0, NOW));
        assertNull(StaleFile.problem(-1, NOW));
        assertNull("the server's clock runs ahead", StaleFile.problem(NOW + 5 * 60 * 1000L, NOW));
    }
}
