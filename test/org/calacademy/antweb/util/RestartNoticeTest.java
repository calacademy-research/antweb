package test.org.calacademy.antweb.util;

import java.io.File;
import java.nio.file.Files;

import junit.framework.TestCase;

import org.calacademy.antweb.util.RestartNotice;

/**
 * RestartNotice (2026-12-18): bin/reboot_checker.sh restarts AntWeb after three empty answers and leaves
 * logs/web/restart-notice.txt; the application reads it once it is up again, emails the administrators and removes it.
 */
public class RestartNoticeTest extends TestCase {

    private File tmp() throws Exception {
        File d = Files.createTempDirectory("restartnotice").toFile();
        d.deleteOnExit();
        return d;
    }

    public void testNoFileNoNotice() throws Exception {
        assertNull(RestartNotice.take(new File(tmp(), RestartNotice.FILE)));
    }

    public void testNoticeIsReadOnceAndRemoved() throws Exception {
        File f = new File(tmp(), RestartNotice.FILE);
        Files.write(f.toPath(), "2026-12-18T05:30:00-0800 restarted: no answer from the application for 15 minutes\n".getBytes("UTF-8"));
        String n = RestartNotice.take(f);
        assertNotNull(n);
        assertTrue(n, n.contains("15 minutes"));
        assertFalse(f.exists());
        assertNull(RestartNotice.take(f));
    }

    public void testALinkIsNotRead() throws Exception {
        File d = tmp();
        File target = new File(d, "other.txt");
        Files.write(target.toPath(), "secret\n".getBytes("UTF-8"));
        File f = new File(d, RestartNotice.FILE);
        Files.createSymbolicLink(f.toPath(), target.toPath());
        assertNull(RestartNotice.take(f));
        assertTrue(target.exists());
    }

    public void testLongNoticeIsCut() throws Exception {
        File f = new File(tmp(), RestartNotice.FILE);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 2000; i++) sb.append('x');
        Files.write(f.toPath(), sb.toString().getBytes("UTF-8"));
        String n = RestartNotice.take(f);
        assertTrue(n.length() <= RestartNotice.MAX_CHARS);
    }

    /** Review of #484: the log line and the admin alert do not depend on the email. */
    public void testRecordBeforeEmail() throws Exception {
        java.util.List<String> steps = new java.util.ArrayList<>();
        RestartNotice.report("note", "production",
            () -> steps.add("log"), () -> steps.add("alert"), () -> { steps.add("email"); throw new RuntimeException("mail down"); });
        assertEquals(java.util.Arrays.asList("log", "alert", "email"), steps);
    }

    public void testEmailText() {
        String body = RestartNotice.body("2026-12-18T05:30:00-0800 restarted: no answer from the application for 15 minutes", "production");
        assertTrue(body, body.contains("restarted AntWeb production"));
        assertTrue(body, body.contains("docs/runbook.md"));
        assertEquals("AntWeb production: restarted automatically (no answer)", RestartNotice.subject("production"));
    }
}
