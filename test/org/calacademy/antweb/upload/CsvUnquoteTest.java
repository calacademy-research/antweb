package test.org.calacademy.antweb.upload;

import junit.framework.TestCase;

import org.calacademy.antweb.upload.UploadUtil;

/** Quotation marks in an uploaded text are stored once, as the curator wrote them (25 Dec 2026, CASENT0056016). */
public class CsvUnquoteTest extends TestCase {

    private static void same(String expected, String field) { assertEquals(expected, UploadUtil.csvUnquote(field)); }

    public void testQuotingOfTheFileIsUndone() {
        same("From field notes: \"Pygmy forest\": stunted Pinus", "\"From field notes: \"\"Pygmy forest\"\": stunted Pinus\"");
        same("\"Picada\" near the road", "\"\"\"Picada\"\" near the road\"");
        same("near the \"barrage\"", "\"near the \"\"barrage\"\"\"");
        same("4\u00b011'54.0\"N", "\"4\u00b011'54.0\"\"N\"");
        same("Madagascar", "\"Madagascar\"");
        same("", "\"\"");
    }

    public void testATextQuotedTwiceIsReadTwice() {
        same("label states \"Penang\" as province", "\"\"\"label states \"\"\"\"Penang\"\"\"\" as province\"\"\"");
    }

    public void testOtherFieldsAreLeftAlone() {
        for (String f : new String[] {"12\" sq", "\"Gully", "\"Gully\" and \"Creek\"", "plain", "\"", ""}) assertNull(f, UploadUtil.csvUnquote(f));
        assertNull(UploadUtil.csvUnquote(null));
    }
}
