package test.org.calacademy.antweb;

import java.util.Arrays;

import junit.framework.TestCase;

import org.calacademy.antweb.Specimen;

/**
 * The image beside a specimen page's details (specimen-body.jsp). Until 2026-12-10 it showed only the first profile
 * image (p1), so a specimen whose profile is number 2, or with label images only, looked image-less until "Images"
 * was clicked (Bradley Reynolds, 2026-12-10: antweb1008429 has h1 d1 l1 h2 p2 d2, ANTWEB1008430 h1 d1 l1 p2 d2).
 * Specimen.getPageImageKey picks profile, then head, then dorsal (each its lowest number), then any other view of the
 * ant, then a label image;
 * isPageImageLabel says when the page should caption it "Label". No database.
 */
public class SpecimenPageImageTest extends TestCase {

    private static Specimen withRows(Specimen.ImageRow... rows) {
        Specimen s = new Specimen();
        s.setCode("casent0001");
        s.applyImages(Arrays.asList(rows));
        return s;
    }

    private static Specimen.ImageRow row(String shot, int number) {
        return new Specimen.ImageRow(shot, number, false);
    }

    public void testProfileFirst() {
        Specimen s = withRows(row("h", 1), row("p", 1), row("d", 1), row("l", 1));
        assertEquals("p1", s.getPageImageKey());
        assertFalse(s.isPageImageLabel());
    }

    public void testAProfileOfAnyNumberFirst() {
        Specimen s = withRows(row("h", 1), row("d", 1), row("l", 1), row("h", 2), row("p", 10), row("p", 2), row("d", 2));
        assertEquals("p2", s.getPageImageKey());
        assertFalse(s.isPageImageLabel());
    }

    public void testHeadThenDorsalWithoutProfile() {
        assertEquals("h1", withRows(row("d", 1), row("h", 1), row("l", 1)).getPageImageKey());
        assertEquals("d1", withRows(row("d", 1), row("l", 1)).getPageImageKey());
    }

    public void testAnotherViewOfTheAntBeforeALabel() {
        Specimen s = withRows(row("l", 1), row("v", 2));
        assertEquals("v2", s.getPageImageKey());
        assertFalse(s.isPageImageLabel());
    }

    public void testLabelOnlyShowsTheLabel() {
        Specimen s = withRows(row("l", 2), row("l", 1));
        assertEquals("l1", s.getPageImageKey());
        assertTrue(s.isPageImageLabel());
    }

    public void testNoImagesNoKey() {
        Specimen s = new Specimen();
        s.setCode("casent0002");
        s.applyImages(null);
        assertNull(s.getPageImageKey());
        assertFalse(s.isPageImageLabel());
        assertNull("images never loaded", new Specimen().getPageImageKey());
    }
}
