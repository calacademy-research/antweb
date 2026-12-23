package test.org.calacademy.antweb.util;

import java.io.File;
import java.nio.file.Files;

import junit.framework.TestCase;

import org.calacademy.antweb.util.DownloadFiles;

/**
 * Generated download files (web/data/specimenData, web/data/search) are fetched only by the login that made them or
 * by an administrator, and the cleanup removes generated files older than a day and every file a visitor's download
 * left (Brian Fisher, 23 Dec 2026). The selection by name; no database, no servlet.
 */
public class DownloadFilesTest extends TestCase {

    static final String HEX = "0123456789abcdef0123456789abcdef";
    static final String USER = "20261223-081500-22-Comoros-formicinaecamponotus-" + HEX + ".txt";
    static final String VISITOR = "20261222-visitor-countryName_Madagascar-formicinaecamponotus.txt";
    static final String SEARCH = "2026-12-23 08:15:02-22-" + HEX + "search.txt";
    static final long DAY = 24L * 60 * 60 * 1000;

    public void testTheMakerIsReadFromTheName() {
        assertEquals(22, DownloadFiles.makerOf(DownloadFiles.TAXON_DIR, USER));
        assertEquals(22, DownloadFiles.makerOf(DownloadFiles.SEARCH_DIR, SEARCH));
        assertEquals(7, DownloadFiles.makerOf(DownloadFiles.SEARCH_DIR, "2026-10-20 08:15:02-7search.txt"));   // before the random part
        // no maker: a visitor's file, a file still being written, a cached page, anything else
        assertEquals(0, DownloadFiles.makerOf(DownloadFiles.TAXON_DIR, VISITOR));
        assertEquals(0, DownloadFiles.makerOf(DownloadFiles.TAXON_DIR, "tmp-" + HEX + "-" + USER));
        assertEquals(0, DownloadFiles.makerOf(DownloadFiles.TAXON_DIR, "Comoros-formicinaecamponotus.txt"));
        assertEquals(0, DownloadFiles.makerOf(DownloadFiles.TAXON_DIR, "20261223-081500-22-Comoros-x.txt"));          // no random part
        assertEquals(0, DownloadFiles.makerOf(DownloadFiles.TAXON_DIR, "sub/" + USER));
        assertEquals(0, DownloadFiles.makerOf(DownloadFiles.TAXON_DIR, "../search/" + SEARCH));
        assertEquals(0, DownloadFiles.makerOf(DownloadFiles.SEARCH_DIR, USER));                                       // the other folder's form
        assertEquals(0, DownloadFiles.makerOf(DownloadFiles.TAXON_DIR, SEARCH));
        assertEquals(0, DownloadFiles.makerOf("/web/data/other", USER));
        assertEquals(0, DownloadFiles.makerOf(DownloadFiles.TAXON_DIR, null));
        assertEquals(0, DownloadFiles.makerOf(DownloadFiles.TAXON_DIR, "20261223-081500-99999999999999999999-a-b-" + HEX + ".txt"));
    }

    /** A file of the taxon folder that no login made (a cached page of a taxon in a place): any logged-in user, as it
     *  is not personal; never a visitor (the filter asks for a login first), and never a visitor's or half-written file. */
    public void testWhoFetchesAFileByItsName() {
        String t = DownloadFiles.TAXON_DIR, s = DownloadFiles.SEARCH_DIR;
        assertTrue(DownloadFiles.mayFetch(t, USER, 22, false));
        assertFalse(DownloadFiles.mayFetch(t, USER, 23, false));
        assertTrue(DownloadFiles.mayFetch(t, USER, 1, true));
        assertTrue(DownloadFiles.mayFetch(s, SEARCH, 22, false));
        assertFalse(DownloadFiles.mayFetch(s, SEARCH, 23, false));
        assertTrue("a cached page: any logged-in user", DownloadFiles.mayFetch(t, "Comoros-formicinaecamponotus.txt", 23, false));
        assertFalse("without a login id: nobody", DownloadFiles.mayFetch(t, "Comoros-formicinaecamponotus.txt", 0, false));
        assertFalse(DownloadFiles.mayFetch(t, VISITOR, 23, false));
        assertTrue(DownloadFiles.mayFetch(t, VISITOR, 1, true));
        assertFalse(DownloadFiles.mayFetch(t, "tmp-" + HEX + "-" + USER, 22, false));
        assertFalse(DownloadFiles.mayFetch(t, "sub/" + USER, 22, false));
        assertFalse(DownloadFiles.mayFetch(t, "x.jsp", 22, false));
        assertFalse(DownloadFiles.mayFetch(s, "notes.txt", 22, false));
        assertFalse(DownloadFiles.mayFetch(null, null, 22, false));
    }

    public void testOnlyTheMakerOrAnAdministratorFetchesAFile() {
        assertTrue("the maker", DownloadFiles.mayFetch(22, 22, false));
        assertFalse("another user", DownloadFiles.mayFetch(22, 23, false));
        assertTrue("an administrator", DownloadFiles.mayFetch(22, 1, true));
        assertFalse("a file of no login, for a user", DownloadFiles.mayFetch(0, 23, false));
        assertFalse("a login without an id never matches a file of no login", DownloadFiles.mayFetch(0, 0, false));
        assertTrue("a file of no login, for an administrator", DownloadFiles.mayFetch(0, 1, true));
    }

    public void testWhatTheCleanupDeletes() {
        long now = 1_800_000_000_000L;
        long cutoff = now - DAY;
        long fresh = now - 60_000, old = now - DAY - 60_000;
        String t = DownloadFiles.TAXON_DIR, s = DownloadFiles.SEARCH_DIR;
        // older than a day: every generated file
        assertTrue(DownloadFiles.deletes(t, USER, old, cutoff));
        assertTrue(DownloadFiles.deletes(s, SEARCH, old, cutoff));
        assertTrue(DownloadFiles.deletes(s, "2026-10-20 08:15:02-7search.txt", old, cutoff));
        assertTrue(DownloadFiles.deletes(t, "tmp-" + HEX + "-" + USER, old, cutoff));
        // made within a day by a login: kept
        assertFalse(DownloadFiles.deletes(t, USER, fresh, cutoff));
        assertFalse(DownloadFiles.deletes(s, SEARCH, fresh, cutoff));
        assertFalse("a file being written now", DownloadFiles.deletes(t, "tmp-" + HEX + "-" + USER, fresh, cutoff));
        // made by a visitor (22 and 23 Dec 2026): deleted whatever its age, also one left half written
        assertTrue(DownloadFiles.deletes(t, VISITOR, fresh, cutoff));
        assertTrue(DownloadFiles.deletes(t, VISITOR, old, cutoff));
        assertTrue(DownloadFiles.deletes(t, "20261223-visitor-project_allantwebants-myrmicinaepheidole.txt", fresh, cutoff));
        assertTrue(DownloadFiles.deletes(t, "20261223-visitor--x.txt", fresh, cutoff));
        assertTrue(DownloadFiles.deletes(t, "tmp-" + HEX + "-" + VISITOR, fresh, cutoff));
        // any other .txt of the taxon folder (a cached page "<place>-<taxon>.txt", a file of an older name form): after a
        // day, as the cleanup of the folder always did (it removed every .txt older than a day), never before
        for (String other : new String[] {"Comoros-formicinaecamponotus.txt", "allantwebants-myrmicinae.txt", "readme.txt", "visitor.txt"}) {
            assertTrue(other, DownloadFiles.deletes(t, other, old, cutoff));
            assertFalse(other, DownloadFiles.deletes(t, other, fresh, cutoff));
        }
        // and in the search folder what ends in search.txt, as before
        assertTrue(DownloadFiles.deletes(s, "oldsearch.txt", old, cutoff));
        assertFalse(DownloadFiles.deletes(s, "oldsearch.txt", fresh, cutoff));
        // nothing else: never, whatever its age
        for (String other : new String[] {"20261222-visitor-x.tmp", "20261223-081500-22-Comoros-x.csv", ".htaccess", "search.txt.bak",
                "sub/" + USER, "../specimenData/" + VISITOR}) {
            assertFalse(other, DownloadFiles.deletes(t, other, old, cutoff));
            assertFalse(other, DownloadFiles.deletes(t, other, fresh, cutoff));
        }
        assertFalse(DownloadFiles.deletes(s, "notes.txt", old, cutoff));
        assertFalse("the form of the other folder", DownloadFiles.deletes(s, VISITOR, old, cutoff));
        // nothing outside the two folders
        assertFalse(DownloadFiles.deletes("/web/data", USER, old, cutoff));
        assertFalse(DownloadFiles.deletes("/web/data/fieldGuide", VISITOR, old, cutoff));
        assertFalse(DownloadFiles.deletes(null, VISITOR, old, cutoff));
    }

    public void testTheCleanupOfTheTwoFolders() throws Exception {
        File root = Files.createTempDirectory("downloadFiles").toFile();
        long now = System.currentTimeMillis();
        try {
            File taxon = new File(root, "web/data/specimenData"), search = new File(root, "web/data/search"),
                other = new File(root, "web/data/fieldGuide");
            taxon.mkdirs(); search.mkdirs(); other.mkdirs(); new File(taxon, "sub").mkdirs();
            String[][] files = {   // folder, name, age in hours, "gone" or "kept"
                {"t", USER, "1", "kept"}, {"t", "20261221-081500-22-Comoros-x-" + HEX + ".txt", "30", "gone"},
                {"t", VISITOR, "1", "gone"}, {"t", "20261223-visitor-a-b.txt", "0", "gone"},
                {"t", "Comoros-formicinaecamponotus.txt", "300", "gone"}, {"t", "Madagascar-formicinaecamponotus.txt", "3", "kept"},
                {"t", "notes.csv", "300", "kept"}, {"t", "sub/" + VISITOR, "300", "kept"},
                {"s", SEARCH, "2", "kept"}, {"s", "2026-12-20 08:15:02-22-" + HEX + "search.txt", "70", "gone"},
                {"s", "notes.txt", "300", "kept"},
                {"o", VISITOR, "300", "kept"}, {"o", USER, "300", "kept"},
            };
            for (String[] f : files) {
                File file = new File(f[0].equals("t") ? taxon : f[0].equals("s") ? search : other, f[1]);
                Files.write(file.toPath(), "x".getBytes());
                assertTrue(file.setLastModified(now - Long.parseLong(f[2]) * 60 * 60 * 1000));
            }
            assertEquals(5, DownloadFiles.cleanUp(root, now));
            for (String[] f : files) {
                File file = new File(f[0].equals("t") ? taxon : f[0].equals("s") ? search : other, f[1]);
                assertEquals(f[0] + " " + f[1], f[3].equals("kept"), file.exists());
            }
            assertEquals("a second run finds nothing", 0, DownloadFiles.cleanUp(root, now));
            assertEquals("folders that do not exist", 0, DownloadFiles.cleanUp(new File(root, "none"), now));
        } finally {
            try (java.util.stream.Stream<java.nio.file.Path> walk = Files.walk(root.toPath())) {
                walk.sorted(java.util.Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
            }
        }
    }
}
