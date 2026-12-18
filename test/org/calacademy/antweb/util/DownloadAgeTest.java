package test.org.calacademy.antweb.util;

import java.io.File;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

import com.sun.net.httpserver.HttpServer;

import junit.framework.TestCase;

import org.calacademy.antweb.util.HttpUtil;
import org.calacademy.antweb.util.StaleFile;

/**
 * Review of #483: the age of AntCat's names file is read from the same answer that brings the file (Last-Modified of
 * the GET), before the file is written, so a stale file never replaces the local copy and is not downloaded at all;
 * a file without a date is downloaded. A web server on localhost serves the three cases.
 */
public class DownloadAgeTest extends TestCase {

    private HttpServer server;
    private String base;
    private File dir;

    private static String httpDate(long ms) {
        SimpleDateFormat f = new SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss 'GMT'", Locale.US);
        f.setTimeZone(TimeZone.getTimeZone("GMT"));
        return f.format(new Date(ms));
    }

    private void serve(String path, String body, Long modified) {
        server.createContext(path, ex -> {
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            if (modified != null) ex.getResponseHeaders().add("Last-Modified", httpDate(modified));
            ex.sendResponseHeaders(200, bytes.length);
            try (OutputStream out = ex.getResponseBody()) { out.write(bytes); }
        });
    }

    protected void setUp() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        long now = System.currentTimeMillis();
        serve("/fresh.txt", "tonight's names", now - 3 * 3600 * 1000L);
        serve("/stale.txt", "yesterday's names", now - 28 * 3600 * 1000L);
        serve("/undated.txt", "names without a date", null);
        server.start();
        base = "http://127.0.0.1:" + server.getAddress().getPort();
        dir = Files.createTempDirectory("downloadAge").toFile();
    }

    protected void tearDown() {
        server.stop(0);
        for (File f : dir.listFiles()) f.delete();
        dir.delete();
    }

    private String local(File f) throws Exception {
        return new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
    }

    public void testAFreshFileReplacesTheLocalCopy() throws Exception {
        File target = new File(dir, "worldants.txt");
        Files.write(target.toPath(), "the last good file".getBytes(StandardCharsets.UTF_8));
        assertNull(HttpUtil.downloadToFile(base + "/fresh.txt", target.getPath(), StaleFile.MAX_AGE_MS));
        assertEquals("tonight's names", local(target));
    }

    public void testAStaleFileFailsAndTheLocalCopyStays() throws Exception {
        File target = new File(dir, "worldants.txt");
        Files.write(target.toPath(), "the last good file".getBytes(StandardCharsets.UTF_8));
        String error = HttpUtil.downloadToFile(base + "/stale.txt", target.getPath(), StaleFile.MAX_AGE_MS);
        assertNotNull(error);
        assertTrue(error, error.contains("hours old: last night's export did not run"));
        assertEquals("the local copy is not replaced", "the last good file", local(target));
        assertFalse("no part file is left", new File(target.getPath() + ".part").exists());
    }

    public void testAFileWithoutADateIsDownloadedAndNoLimitChecksNothing() throws Exception {
        File target = new File(dir, "worldants.txt");
        assertNull(HttpUtil.downloadToFile(base + "/undated.txt", target.getPath(), StaleFile.MAX_AGE_MS));
        assertEquals("names without a date", local(target));
        File other = new File(dir, "other.txt");
        assertNull("no limit: the old two-argument download", HttpUtil.downloadToFile(base + "/stale.txt", other.getPath()));
        assertEquals("yesterday's names", local(other));
    }
}
