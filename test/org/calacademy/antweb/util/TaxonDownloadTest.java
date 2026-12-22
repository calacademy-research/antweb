package test.org.calacademy.antweb.util;

import junit.framework.TestCase;

import org.calacademy.antweb.util.DownloadLimiter;
import org.calacademy.antweb.util.DownloadLimits;
import org.calacademy.antweb.util.VisitorLimits;

/**
 * The Download of a taxon page (getSpecimenList.do, SpecimenListAction) is open to visitors since 2026-12-22 (Brian
 * Fisher, 21 Dec 2026: a login only where a tool is costly): the cap every user has (5,000 specimens; administrators
 * none), visitors a few at a time, a file name that needs no login, and a line on the page when the taxon has more
 * specimens than the file holds. No database, no servlet.
 */
public class TaxonDownloadTest extends TestCase {

    public void testAVisitorGetsTheCapEveryUserHas() {
        assertEquals(5000, VisitorLimits.downloadCap(false, false));
        assertEquals(5000, VisitorLimits.downloadCap(true, false));
        assertEquals(0, VisitorLimits.downloadCap(true, true));     // administrators: everything
    }

    public void testThePageSaysSoBeforeTheFileIsAskedFor() {
        assertEquals("This taxon has 66,393 specimens; the download gives the first 5,000. " + DownloadLimits.CONTACT,
            VisitorLimits.downloadNote(VisitorLimits.TAXON, 66393, 5000));
        assertEquals("This taxon has 5,001 specimens; the download gives the first 5,000. For larger data sets, contact antweb@antweb.org about API access.",
            VisitorLimits.downloadNote(VisitorLimits.TAXON, 5001, 5000));
        assertNull(VisitorLimits.downloadNote(VisitorLimits.TAXON, 5000, 5000));   // all of them fit
        assertNull(VisitorLimits.downloadNote(VisitorLimits.TAXON, 66393, 0));     // an administrator
        assertNull(VisitorLimits.downloadNote(VisitorLimits.TAXON, 0, 5000));
    }

    public void testTheFileNameNeedsNoLogin() {
        String token = "0123456789abcdef0123456789abcdef";
        // (the action names a visitor's file with visitorFileName, below; this form is for a login)
        assertEquals("/20261222-101500-visitor-Madagascar-formicinaecamponotus-" + token + ".txt",
            DownloadLimits.taxonFileName("20261222-101500", null, "Madagascar", "formicinaecamponotus", token));
        // a logged-in user's file is named as before
        assertEquals("/20261222-101500-22-Comoros-formicinaecamponotus-" + token + ".txt",
            DownloadLimits.taxonFileName("20261222-101500", 22, "Comoros", "formicinaecamponotus", token));
        // names become part of a file name: nothing but letters, digits, dot, dash and underscore
        assertEquals("/s-visitor-C_te_d_Ivoire-myrmicinae_a_b-" + token + ".txt",
            DownloadLimits.taxonFileName("s", null, "C\u00f4te d'Ivoire", "myrmicinae/a b", token));
    }

    // --- a visitor's file is reused for the day, and the folder is bounded (2026-12-22: a crawler could fill the disk) ---

    public void testAVisitorsFileIsNamedByWhatItHolds() {
        // the day, the scope of the page (its parameters) and the taxon: no time, no random part, nothing of the session
        assertEquals("/20261222-visitor-countryName_Madagascar-formicinaecamponotus.txt",
            DownloadLimits.visitorFileName("20261222", "countryName=Madagascar", "formicinaecamponotus"));
        assertEquals(DownloadLimits.visitorFileName("20261222", "countryName=Madagascar", "formicinaecamponotus"),
            DownloadLimits.visitorFileName("20261222", "countryName=Madagascar", "formicinaecamponotus"));
        // two provinces of one name in two countries are two files; so are two days and two taxa
        assertFalse(DownloadLimits.visitorFileName("20261222", "adm1Name=Central&countryName=Kenya", "x")
            .equals(DownloadLimits.visitorFileName("20261222", "adm1Name=Central&countryName=Zambia", "x")));
        assertFalse(DownloadLimits.visitorFileName("20261222", "project=allantwebants", "x")
            .equals(DownloadLimits.visitorFileName("20261223", "project=allantwebants", "x")));
        // nothing but letters, digits, dot, dash and underscore
        assertEquals("/20261222-visitor-countryName_C_te_d_Ivoire-a_b.txt",
            DownloadLimits.visitorFileName("20261222", "countryName=C\u00f4te d'Ivoire", "a/b"));
        assertEquals("/20261222-visitor--x.txt", DownloadLimits.visitorFileName("20261222", null, "x"));
    }

    public void testAFileOfTodayIsServedAgain() {
        long midnight = 1_800_000_000_000L;
        assertTrue(DownloadLimits.visitorFileReusable(true, midnight, midnight));
        assertTrue(DownloadLimits.visitorFileReusable(true, midnight + 3_600_000L, midnight));
        assertFalse("written yesterday", DownloadLimits.visitorFileReusable(true, midnight - 1, midnight));
        assertFalse("no such file", DownloadLimits.visitorFileReusable(false, midnight + 1, midnight));
    }

    public void testTheFileIsWrittenUnderAnotherNameFirst() {
        String token = "0123456789abcdef0123456789abcdef";
        String name = DownloadLimits.visitorFileName("20261222", "countryName=Comoros", "formicinaecamponotus");
        String temp = DownloadLimits.tempFileName(name, token);
        assertEquals("/tmp-" + token + "-20261222-visitor-countryName_Comoros-formicinaecamponotus.txt", temp);
        assertFalse("a half-written file must not count as, or be taken for, a visitor file", DownloadLimits.isVisitorFileOf(temp.substring(1), "20261222"));
        assertTrue("the cleanup of the folder removes files ending in .txt", temp.endsWith(".txt"));
    }

    public void testTheFolderHoldsAtMostSoManyVisitorFilesOfADay() throws Exception {
        assertEquals(2000, DownloadLimits.MAX_VISITOR_FILES_A_DAY);
        assertFalse(DownloadLimits.visitorFilesFull(0));
        assertFalse(DownloadLimits.visitorFilesFull(1999));
        assertTrue(DownloadLimits.visitorFilesFull(2000));
        assertTrue(DownloadLimits.visitorFilesFull(2001));
        assertEquals("Too many downloads were made today; please try again tomorrow, or contact antweb@antweb.org about API access.",
            DownloadLimits.VISITOR_FILES_FULL);

        assertTrue(DownloadLimits.isVisitorFileOf("20261222-visitor-countryName_Comoros-x.txt", "20261222"));
        assertFalse(DownloadLimits.isVisitorFileOf("20261221-visitor-countryName_Comoros-x.txt", "20261222"));
        assertFalse("a logged-in user's file", DownloadLimits.isVisitorFileOf("20261222-101500-22-Comoros-x-0123.txt", "20261222"));
        assertFalse(DownloadLimits.isVisitorFileOf("20261222-visitor-x.tmp", "20261222"));

        java.io.File dir = java.nio.file.Files.createTempDirectory("visitorFiles").toFile();
        try {
            for (String n : new String[] {"20261222-visitor-a-x.txt", "20261222-visitor-b-x.txt", "20261221-visitor-a-x.txt",
                                          "20261222-101500-22-Comoros-x-0123.txt", "tmp-0123-20261222-visitor-c-x.txt"}) {
                assertTrue(new java.io.File(dir, n).createNewFile());
            }
            assertEquals(2, DownloadLimits.countVisitorFiles(dir, "20261222"));
            assertEquals(1, DownloadLimits.countVisitorFiles(dir, "20261221"));
            assertEquals(0, DownloadLimits.countVisitorFiles(new java.io.File(dir, "none"), "20261222"));
        } finally {
            java.io.File[] files = dir.listFiles();
            if (files != null) for (java.io.File f : files) f.delete();
            dir.delete();
        }
    }

    public void testVisitorsAFewAtATimeAndLoggedInUsersNotCounted() {
        int limit = DownloadLimiter.MAX_AT_ONCE;
        assertTrue(limit >= 1 && limit <= 5);
        boolean[] held = new boolean[limit];
        try {
            for (int i = 0; i < limit; i++) {
                held[i] = DownloadLimiter.tryAcquire(false);
                assertTrue("visitor " + (i + 1) + " of " + limit, held[i]);
            }
            assertFalse("one visitor more than the limit", DownloadLimiter.tryAcquire(false));
            assertTrue("a logged-in user is not counted", DownloadLimiter.tryAcquire(true));
            DownloadLimiter.release(true);     // nothing to give back
            assertFalse(DownloadLimiter.tryAcquire(false));
        } finally {
            for (boolean h : held) if (h) DownloadLimiter.release(false);
        }
        assertTrue("slots are given back", DownloadLimiter.tryAcquire(false));
        DownloadLimiter.release(false);
        assertEquals("Too many downloads are running. Please try again in a minute, or log in.", DownloadLimiter.BUSY);
    }
}
