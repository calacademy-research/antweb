package test.org.calacademy.antweb.util;

import java.io.File;
import java.nio.file.Files;

import junit.framework.TestCase;

import org.calacademy.antweb.util.MemoryWatch;

/** MemoryWatch (2026-12-25): the warning before AntWeb's memory is full. */
public class MemoryWatchTest extends TestCase {

    private static final long MIN = 60 * 1000L, HOUR = 60 * MIN;

    public void testWarnsAtTheThirdHighReadingAndEverySixHours() {
        MemoryWatch.Judge j = new MemoryWatch.Judge();
        long t = 1_000_000_000L;
        assertFalse(j.due(80, t));
        assertFalse(j.due(85, t += 5 * MIN));
        assertTrue("third in a row", j.due(90, t += 5 * MIN));
        for (int i = 1; i < 72; i++) assertFalse("reading " + i, j.due(90, t + i * 5 * MIN));
        assertTrue("six hours later", j.due(90, t + 6 * HOUR));
        assertFalse(j.due(90, t + 6 * HOUR + 5 * MIN));
    }

    public void testALowReadingStartsAgainAndAnUnknownOneChangesNothing() {
        MemoryWatch.Judge j = new MemoryWatch.Judge();
        long t = 1_000_000_000L;
        j.due(90, t); j.due(90, t);
        assertFalse(j.due(79, t));
        assertFalse(j.due(90, t));
        assertFalse(j.due(-1, t));
        assertFalse(j.due(90, t));
        assertTrue(j.due(90, t));
        // a new rise soon after a warning is told at its third reading, not six hours later
        assertFalse(j.due(10, t + MIN));
        assertFalse(j.due(90, t + MIN)); assertFalse(j.due(90, t + MIN));
        assertTrue(j.due(90, t + MIN));
    }

    public void testPercent() {
        assertEquals(80, MemoryWatch.percent(4_000, 5_000));
        assertEquals(-1, MemoryWatch.percent(4_000, -1));
        assertEquals(-1, MemoryWatch.percent(-1, 5_000));
        long mb = 1024L * 1024;
        assertEquals(99, MemoryWatch.percent(5_686 * mb, 5_687 * mb));
    }

    /** The real reading and list of this JVM: the pool is found and the list names classes, biggest first. */
    public void testThisJvm() throws Exception {
        System.gc();
        int p = MemoryWatch.keptPercent();
        assertTrue("" + p, p >= 0 && p <= 100);
        java.lang.reflect.Method m = MemoryWatch.class.getDeclaredMethod("histogram");
        m.setAccessible(true);
        String h = (String) m.invoke(null);
        assertTrue(h, h.contains("java.lang.String"));
        assertEquals(18, MemoryWatch.top(h, 15).split("\n").length);
    }

    public void testCountsOneClass() {
        String h = " num     #instances         #bytes  class name (module)\n----\n   1:          4330     103920  org.calacademy.antweb.Map\n"
            + "   2:            12        300  org.calacademy.antweb.MapSample (x@1)\nTotal 5 6\n";
        assertEquals(4330, MemoryWatch.count(h, "org.calacademy.antweb.Map"));
        assertEquals(12, MemoryWatch.count(h, "org.calacademy.antweb.MapSample"));
        assertEquals(0, MemoryWatch.count(h, "org.calacademy.antweb.Specimen"));
    }

    public void testKeepsTenFilesAndNeverWritesThroughALink() throws Exception {
        File d = Files.createTempDirectory("memwatch").toFile();
        for (int i = 0; i < 14; i++) MemoryWatch.save(d, "x" + i, 1_000_000_000_000L + i * HOUR);
        String[] names = d.list();
        java.util.Arrays.sort(names);
        assertEquals(10, names.length);
        assertEquals("x13", new String(Files.readAllBytes(new File(d, names[9]).toPath())));
        File target = new File(d, "target");
        long at = 1_100_000_000_000L;
        String name = MemoryWatch.save(d, "a", at);
        Files.delete(new File(d, name).toPath());
        Files.createSymbolicLink(new File(d, name).toPath(), target.toPath());
        MemoryWatch.save(d, "b", at);
        assertFalse(target.exists());
    }

    public void testEmailSaysWhatAndWhereToRead() {
        assertEquals("AntWeb production: memory is filling up", MemoryWatch.subject("production"));
        String b = MemoryWatch.body("production", "long-term memory: 1 of 2 MB", "memory-histogram-1.txt", "top");
        assertTrue(b, b.contains("web/log/memory-histogram-1.txt") && b.contains("docs/runbook.md, \"Memory warning\""));
        assertTrue(MemoryWatch.body("staging", "l", null, "").contains("not saved"));
    }
}
