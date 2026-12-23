package test.org.calacademy.antweb.util;

import junit.framework.TestCase;

import org.calacademy.antweb.util.DownloadLimits;
import org.calacademy.antweb.util.VisitorLimits;

/**
 * The Download of a taxon page (getSpecimenList.do, SpecimenListAction) needs a login again (Brian Fisher, 23 Dec
 * 2026: "Downloads need a login again"; it was open to visitors for a day, 2026-12-22): a visitor is refused, a
 * logged-in user gets at most 5,000 specimens, an administrator all; the page says so when the taxon has more
 * specimens than the file of this user holds; the file is named by the login. No database, no servlet. The log-in
 * page a visitor is sent to: DownloadLoginTest.
 */
public class TaxonDownloadTest extends TestCase {

    public void testAVisitorIsRefusedAUserGetsTheCapAnAdministratorAll() {
        assertEquals(DownloadLimits.REFUSED, DownloadLimits.capFor(false, false));
        assertEquals(5000, DownloadLimits.capFor(true, false));
        assertEquals(0, DownloadLimits.capFor(true, true));     // administrators: everything
    }

    public void testThePageSaysSoBeforeTheFileIsAskedFor() {
        assertEquals("This taxon has 66,393 specimens; the download gives the first 5,000. " + DownloadLimits.CONTACT,
            VisitorLimits.downloadNote(VisitorLimits.TAXON, 66393, 5000));
        assertEquals("This taxon has 5,001 specimens; the download gives the first 5,000. For larger data sets, contact antweb@antweb.org about API access.",
            VisitorLimits.downloadNote(VisitorLimits.TAXON, 5001, 5000));
        assertNull(VisitorLimits.downloadNote(VisitorLimits.TAXON, 5000, 5000));   // all of them fit
        assertNull(VisitorLimits.downloadNote(VisitorLimits.TAXON, 66393, 0));     // an administrator
        assertNull(VisitorLimits.downloadNote(VisitorLimits.TAXON, 0, 5000));
        // a visitor gets no file, so no line about what a file would hold
        assertNull(VisitorLimits.downloadNote(VisitorLimits.TAXON, 66393, DownloadLimits.REFUSED));
    }

    public void testTheFileIsNamedByTheLogin() {
        String token = "0123456789abcdef0123456789abcdef";
        assertEquals("/20261222-101500-22-Comoros-formicinaecamponotus-" + token + ".txt",
            DownloadLimits.taxonFileName("20261222-101500", 22, "Comoros", "formicinaecamponotus", token));
        // nothing but letters, digits, dot, dash and underscore of the place and the taxon
        assertEquals("/s-22-C_te_d_Ivoire-myrmicinae_a_b-" + token + ".txt",
            DownloadLimits.taxonFileName("s", 22, "C\u00f4te d'Ivoire", "myrmicinae/a b", token));
    }

    public void testAFileIsWrittenUnderAnotherNameUntilItIsComplete() {
        String name = DownloadLimits.taxonFileName("20261222-101500", 22, "Comoros", "formicinaecamponotus", "0123");
        String temp = DownloadLimits.tempFileName(name, "abcd");
        assertEquals("/tmp-abcd-20261222-101500-22-Comoros-formicinaecamponotus-0123.txt", temp);
        assertTrue("the cleanup of the folder removes one left behind", temp.endsWith(".txt"));
    }
}
