package test.org.calacademy.antweb.util;

import junit.framework.TestCase;
import org.calacademy.antweb.util.PostOnly;

/** The page that asks before an administrator's job runs: "Run it" looks like a button, and Cancel leads back. */
public class PostOnlyTest extends TestCase {

    private static final String HTML = PostOnly.page("<input type=\"hidden\" name=\"_csrf\" value=\"t\">",
        "/utilData.do?action=genGoogleMapFunction&num=2", "Draw the map of Comoros <again>.", "/country.do?name=Comoros&x=1");

    public void testRunItLooksLikeAButton() {
        String run = HTML.substring(HTML.indexOf("<button type=\"submit\""), HTML.indexOf("Run it</button>"));
        assertTrue("a colored ground: " + run, run.contains("background:#1f63c6"));
        assertTrue("white letters: " + run, run.contains("color:#fff"));
        assertTrue("room around the words: " + run, run.contains("padding:"));
        assertTrue("a hand under the mouse: " + run, run.contains("cursor:pointer"));
    }

    public void testItStillPostsTheSameRequest() {
        assertTrue(HTML, HTML.contains("<form method=\"post\" action=\"/utilData.do?action=genGoogleMapFunction&amp;num=2\">"));
        assertTrue(HTML, HTML.contains("name=\"_csrf\""));
        assertTrue(HTML, HTML.contains("This changes data, so it runs only from a button on AntWeb."));
    }

    public void testWordsAreEscapedAndCancelLeadsBack() {
        assertTrue(HTML, HTML.contains("Draw the map of Comoros &lt;again&gt;."));
        assertTrue(HTML, HTML.contains("href=\"/country.do?name=Comoros&amp;x=1\""));
    }
}
