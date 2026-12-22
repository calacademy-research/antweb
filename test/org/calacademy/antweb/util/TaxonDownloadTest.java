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
        assertEquals("/20261222-101500-visitor-Madagascar-formicinaecamponotus-" + token + ".txt",
            DownloadLimits.taxonFileName("20261222-101500", null, "Madagascar", "formicinaecamponotus", token));
        // a logged-in user's file is named as before
        assertEquals("/20261222-101500-22-Comoros-formicinaecamponotus-" + token + ".txt",
            DownloadLimits.taxonFileName("20261222-101500", 22, "Comoros", "formicinaecamponotus", token));
        // names become part of a file name: nothing but letters, digits, dot, dash and underscore
        assertEquals("/s-visitor-C_te_d_Ivoire-myrmicinae_a_b-" + token + ".txt",
            DownloadLimits.taxonFileName("s", null, "C\u00f4te d'Ivoire", "myrmicinae/a b", token));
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
