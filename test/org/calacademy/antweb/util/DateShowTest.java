package test.org.calacademy.antweb.util;

import java.sql.Timestamp;

import junit.framework.TestCase;

import org.calacademy.antweb.util.DateUtil;

/**
 * DateUtil.day and DateUtil.dayTime (2026-12-09): pages showed raw database timestamps to visitors
 * ("collected between 1887-12-31 00:00:00.0 and 2026-01-20 00:00:00.0", "Uploaded: 2022-10-19 00:00:00.0",
 * "Last Modified: 2026-12-05 05:08:16.0"). A day shows as 2026-01-20, a moment as 2026-12-05 05:08.
 */
public class DateShowTest extends TestCase {

    public void testDayDropsTheTime() {
        assertEquals("1887-12-31", DateUtil.day(Timestamp.valueOf("1887-12-31 00:00:00.0")));
        assertEquals("2022-10-19", DateUtil.day(Timestamp.valueOf("2022-10-19 13:45:10.0")));
    }

    public void testDayTimeKeepsHourAndMinute() {
        assertEquals("2026-12-05 05:08", DateUtil.dayTime(Timestamp.valueOf("2026-12-05 05:08:16.0")));
    }

    public void testNoDateShowsNothing() {
        assertEquals("", DateUtil.day(null));
        assertEquals("", DateUtil.dayTime(null));
    }

    public void testAPlainDateWorksToo() {
        assertEquals("2026-01-20", DateUtil.day(new java.util.Date(Timestamp.valueOf("2026-01-20 00:00:00.0").getTime())));
    }
}
