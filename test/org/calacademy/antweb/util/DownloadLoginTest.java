package test.org.calacademy.antweb.util;

import junit.framework.TestCase;

import org.calacademy.antweb.Login;
import org.calacademy.antweb.util.DownloadLimits;
import org.calacademy.antweb.util.DownloadLogin;

/**
 * Every download of specimen records needs a login (Brian Fisher, 23 Dec 2026: "Downloads need a login again. My
 * 'only if it is costly' of 21 Dec was about server load, not about giving away data."): a visitor is refused and
 * sent to the log-in page with one sentence, then returns to the page they were on; a logged-in user gets at most
 * 5,000 records; an administrator all. No database, no servlet.
 */
public class DownloadLoginTest extends TestCase {

    private static Login login(int id, String name, boolean admin) {
        Login login = new Login();
        login.setId(id);
        login.setName(name);
        login.setIsAdmin(admin);
        return login;
    }

    public void testTheLimitRule() {
        assertEquals(5000, DownloadLimits.MAX_RECORDS);
        assertEquals("a visitor: refused", DownloadLimits.REFUSED, DownloadLimits.capFor(false, false));
        assertEquals("a visitor is refused whatever else is claimed", DownloadLimits.REFUSED, DownloadLimits.capFor(false, true));
        assertEquals("a logged-in user: 5,000", 5000, DownloadLimits.capFor(true, false));
        assertEquals("an administrator: no cap", 0, DownloadLimits.capFor(true, true));
        assertTrue(DownloadLimits.needsLogin(DownloadLimits.capFor(false, false)));
        assertFalse(DownloadLimits.needsLogin(DownloadLimits.capFor(true, false)));
        assertFalse(DownloadLimits.needsLogin(DownloadLimits.capFor(true, true)));
        assertTrue(DownloadLimits.REFUSED < 0);
        // a refused download is never taken for a file without a cap, or for a capped file
        assertFalse(DownloadLimits.isCapped(100000, DownloadLimits.REFUSED));
    }

    public void testWhoHasAnAccount() {
        assertFalse("a visitor", DownloadLogin.hasAccount(null));
        assertTrue(DownloadLogin.hasAccount(login(22, "jdoe", false)));
        assertTrue(DownloadLogin.hasAccount(login(1, "admin", true)));
        // a login without an account (the old "Browse" login, removed 23 Dec 2026; one kept in an open session): a visitor
        assertFalse(DownloadLogin.hasAccount(login(0, "Anonymous", false)));
        assertFalse(DownloadLogin.hasAccount(login(0, "", false)));
        assertFalse(DownloadLogin.hasAccount(login(5, "Anonymous", false)));

        assertEquals(DownloadLimits.REFUSED, DownloadLogin.cap(null));
        assertEquals(DownloadLimits.REFUSED, DownloadLogin.cap(login(0, "Anonymous", false)));
        assertEquals(5000, DownloadLogin.cap(login(22, "jdoe", false)));
        assertEquals(0, DownloadLogin.cap(login(1, "admin", true)));
    }

    public void testTheSentence() {
        assertEquals("Please log in to download specimen records. It is free; the login keeps AntWeb's servers from "
            + "being overloaded by automated downloads.", DownloadLogin.SENTENCE);
        assertEquals(DownloadLogin.SENTENCE, DownloadLogin.sentenceFor("download"));
        assertNull(DownloadLogin.sentenceFor(null));
        assertNull(DownloadLogin.sentenceFor(""));
        assertNull("the page shows no text taken from the address", DownloadLogin.sentenceFor("<b>anything else</b>"));
        assertEquals("You need to log in first; it is free.", DownloadLogin.NEEDS_LOGIN);
        assertEquals("The specimen records of this search as a tab-delimited file. You need to log in first; it is free.", DownloadLogin.SEARCH_TITLE);
        assertEquals("A tab-delimited file of the specimens of this taxon. You need to log in first; it is free.", DownloadLogin.TAXON_TITLE);
        assertFalse(DownloadLogin.SENTENCE.contains("\u2014") || DownloadLogin.NEEDS_LOGIN.contains("\u2014"));
    }

    public void testTheAddressOfTheLogInPage() {
        assertEquals("/login.do?why=download", DownloadLogin.loginPath(null));
        assertEquals("/login.do?why=download", DownloadLogin.loginPath(""));
        assertEquals("/login.do?why=download&target=%2Fdescription.do%3Fgenus%3Dcamponotus%26rank%3Dgenus",
            DownloadLogin.loginPath("/description.do?genus=camponotus&rank=genus"));
        // the target is one parameter: nothing of it reads as a parameter of the log-in page
        String path = DownloadLogin.loginPath("/advancedSearch.do?country=C\u00f4te d'Ivoire&why=x&target=//evil.example");
        assertEquals(1, path.split("&target=", -1).length - 1);
        assertEquals(1, path.split("why=", -1).length - 1);
        assertFalse(path.contains("'") || path.contains(" ") || path.substring(10).contains("?"));
        assertEquals("https://www.antweb.org/login.do?why=download&target=https%3A%2F%2Fwww.antweb.org%2Fdescription.do%3Fgenus%3Dcamponotus",
            DownloadLogin.loginHref("https://www.antweb.org", "https://www.antweb.org/description.do?genus=camponotus"));
    }

    public void testWhatIsADownloadAddress() {
        assertTrue(DownloadLogin.isDownloadAddress("/advancedSearch.do?genus=Mystrium&resultRank=specimen&output=download"));
        assertTrue(DownloadLogin.isDownloadAddress("/getSpecimenList.do?taxonName=formicinaecamponotus"));
        assertTrue(DownloadLogin.isDownloadAddress("/getSearchList.do"));
        assertFalse(DownloadLogin.isDownloadAddress("/advancedSearch.do?genus=Mystrium&output=mapSpecimen"));
        assertFalse(DownloadLogin.isDownloadAddress("/description.do?genus=camponotus&rank=genus"));
        assertFalse(DownloadLogin.isDownloadAddress(null));
    }

    public void testAfterLoginASearchReturnsToTheViewItWasOn() {
        String download = "searchMethod=advancedSearch&advanced=true&genus=Mystrium&resultRank=specimen&output=download";
        // the click on a result view: that view (its address, from the Referer of the same site)
        assertEquals("/advancedSearch.do?searchMethod=advancedSearch&genus=Mystrium&output=mapSpecimen",
            DownloadLogin.searchReturn("/advancedSearch.do?searchMethod=advancedSearch&genus=Mystrium&output=mapSpecimen",
                "/advancedSearch.do", download));
        // a direct request (no page before it): the list of the same search, never the download itself
        assertEquals("/advancedSearch.do?searchMethod=advancedSearch&advanced=true&genus=Mystrium&resultRank=specimen&output=list",
            DownloadLogin.searchReturn(null, "/advancedSearch.do", download));
        // a page before it that is itself a download address, the log-in page or an address without a search: the list
        for (String before : new String[] {"/advancedSearch.do?genus=Mystrium&output=download", "/login.do?why=download",
                "/advancedSearch.do", ""}) {
            String back = DownloadLogin.searchReturn(before, "/advancedSearch.do", download);
            assertEquals(before, "/advancedSearch.do?searchMethod=advancedSearch&advanced=true&genus=Mystrium&resultRank=specimen&output=list", back);
        }
        assertFalse(DownloadLogin.isDownloadAddress(DownloadLogin.searchReturn(null, "/advancedSearch.do", "output=download&genus=Mystrium")));
        assertEquals("/advancedSearch.do?output=list&genus=Mystrium", DownloadLogin.searchReturn(null, "/advancedSearch.do", "output=download&genus=Mystrium"));
        // only the parameter output is changed, not a value that happens to read like it
        assertEquals("/advancedSearch.do?name=xoutput=download&output=list",
            DownloadLogin.searchReturn(null, "/advancedSearch.do", "name=xoutput=download&output=download"));
    }

    public void testAfterLoginATaxonDownloadReturnsToTheTaxonPage() {
        // the click on a taxon page (an old page still open, whose Download asks the address itself)
        assertEquals("/description.do?genus=camponotus&rank=genus&countryName=Comoros",
            DownloadLogin.taxonReturn("/description.do?genus=camponotus&rank=genus&countryName=Comoros", "",
                "countryName=Comoros&taxonName=formicinaecamponotus"));
        // a direct request: the page of that taxon in that place
        assertEquals("/description.do?countryName=Comoros&taxonName=formicinaecamponotus",
            DownloadLogin.taxonReturn(null, "", "countryName=Comoros&taxonName=formicinaecamponotus"));
        assertEquals("/antweb/description.do?taxonName=formicinaecamponotus",
            DownloadLogin.taxonReturn("/antweb/getSpecimenList.do?taxonName=x", "/antweb", "taxonName=formicinaecamponotus"));
        // nothing to return to: the log-in page then leads to the home page
        assertNull(DownloadLogin.taxonReturn(null, "", null));
        assertNull(DownloadLogin.taxonReturn(null, "", ""));
    }
}
