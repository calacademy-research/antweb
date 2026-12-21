package test.org.calacademy.antweb.util;

import junit.framework.TestCase;

import org.calacademy.antweb.util.NotFound;

/**
 * The not-found page (reviewers, 2026-12-21): a missing specimen code or name is answered in plain words on a normal
 * page with a real title, never with "overview:<place>", and with links to the search page and Browse taxa. NotFound
 * writes the sentences and the page text; SpecimenAction and BrowseAction use it. No database.
 */
public class NotFoundTest extends TestCase {

    public void testAMissingSpecimenCodeIsNamedInPlainWords() {
        assertEquals("No specimen with the code casent9995966.", NotFound.specimen("casent9995966"));
    }

    public void testAMissingNameIsNamedInPlainWords() {
        assertEquals("Nothing in AntWeb matches zzzzqq.", NotFound.nothing("zzzzqq"));
    }

    public void testWhatWasTypedIsEscaped() {
        assertEquals("No specimen with the code &lt;b&gt;x.", NotFound.specimen("<b>x"));
        assertEquals("Nothing in AntWeb matches a&amp;b &quot;c&quot;.", NotFound.nothing("a&b \"c\""));
    }

    public void testThePageHasARealTitleAndLinksToSearchAndBrowse() {
        assertEquals("Not found - AntWeb", NotFound.TITLE);
        String body = NotFound.body(NotFound.specimen("casent9995966"), "https://www.antweb.org");
        assertTrue(body, body.contains("No specimen with the code casent9995966."));
        assertTrue(body, body.contains("href=\"https://www.antweb.org/filters.do\""));
        assertTrue(body, body.contains("href=\"https://www.antweb.org/browse.do?name=formicidae&amp;rank=family&amp;project=allantwebants\""));
        assertTrue(body, body.contains(">Browse taxa</a>"));
        assertFalse(body, body.toLowerCase().contains("overview"));
    }
}
