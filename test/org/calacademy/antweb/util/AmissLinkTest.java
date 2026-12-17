package test.org.calacademy.antweb.util;

import junit.framework.TestCase;

import org.calacademy.antweb.util.AmissLink;

/**
 * "See something amiss? Send us an email." on specimen, specimen image, collection and locality pages (Brian Fisher,
 * 2026-12-17: the address of the page was in the subject, not in the text, so reviewing the report was not one click;
 * and a group without a curator address got an email to nobody).
 */
public class AmissLinkTest extends TestCase {

    private static final String PAGE = "https://www.antweb.org/specimen.do?code=casent0203170";

    public void testThePageIsInTheTextOfTheEmailAndTheSubjectSaysWhatItIsAbout() {
        String href = AmissLink.href("curator@museum.org", "specimen CASENT0203170, Strumigenys arrogantia", PAGE);
        assertTrue(href, href.startsWith("mailto:curator@museum.org?subject="));
        assertTrue("the subject names the record, not the address: " + href,
            href.contains("subject=AntWeb%3A%20specimen%20CASENT0203170%2C%20Strumigenys%20arrogantia"));
        assertFalse(href, href.substring(href.indexOf("subject="), href.indexOf("&body=")).contains("antweb.org"));
        String body = href.substring(href.indexOf("&body=") + 6);
        assertTrue("the address of the page opens the text, on a line of its own: " + body,
            body.startsWith("Page%3A%20https%3A%2F%2Fwww.antweb.org%2Fspecimen.do%3Fcode%3Dcasent0203170%0D%0A%0D%0A"));
        assertTrue(body, body.endsWith("What%20is%20amiss%3A%0D%0A"));
        assertFalse("spaces are %20, a plus sign would be shown as a plus", href.contains("+"));
    }

    /** Review of #482: an address with a plus sign is a real address; it was sent to antweb@antweb.org instead. */
    public void testAnAddressWithAPlusSignIsKept() {
        assertTrue(AmissLink.href("curator+antweb@museum.org", "x", PAGE).startsWith("mailto:curator+antweb@museum.org?subject="));
        assertTrue(AmissLink.href(" Curator.Name@Museum.ORG ", "x", PAGE).startsWith("mailto:Curator.Name@Museum.ORG?subject="));
    }

    /** RFC 6068: lines of a mailto body end in CR LF; a missing name reads as nothing, never "null". */
    public void testTheTextHasProperLineBreaksAndNoNull() {
        String href = AmissLink.href("curator@museum.org", "specimen CASENT0203170, " + null, PAGE);
        assertTrue(href, href.contains("&body=Page%3A%20https%3A%2F%2Fwww.antweb.org%2Fspecimen.do%3Fcode%3Dcasent0203170%0D%0A%0D%0AWhat%20is%20amiss%3A%0D%0A"));
        assertFalse(href, href.toLowerCase().contains("null"));
        assertTrue(href, href.contains("subject=AntWeb%3A%20specimen%20CASENT0203170&"));
        assertTrue(AmissLink.href("a@b.org", "locality null", PAGE).contains("subject=AntWeb%3A%20locality&"));
    }

    public void testAGroupWithoutAnAddressSendsToAntWebNotToNobody() {
        for (String none : new String[] {null, "", "  ", "not an address"}) {
            String href = AmissLink.href(none, "locality X", PAGE);
            assertTrue(String.valueOf(none) + ": " + href, href.startsWith("mailto:antweb@antweb.org?subject="));
        }
        assertEquals("antweb@antweb.org", AmissLink.FALLBACK);
    }

    public void testNothingOfTheAddressOrTheSubjectCanEndTheLinkOrAddAHeader() {
        String href = AmissLink.href("a@b.org?cc=evil@x.org", "x\" onclick=\"y&bcc=evil@x.org\r\nBcc: z", PAGE + "&a=\"b\"");
        assertTrue("an address with anything but an address in it is not used", href.startsWith("mailto:antweb@antweb.org?"));
        assertFalse(href, href.contains("\""));
        assertFalse(href, href.contains("\n") || href.contains("\r"));
        assertEquals("one subject and one body, nothing else", 2, href.split("[?&]").length - 1);
    }

    public void testWithoutAPageOrAWordOnWhatTheLinkStillWorks() {
        String href = AmissLink.href("curator@museum.org", null, null);
        assertEquals("mailto:curator@museum.org?subject=AntWeb%3A%20something%20amiss&body=What%20is%20amiss%3A%0D%0A", href);
    }
}
