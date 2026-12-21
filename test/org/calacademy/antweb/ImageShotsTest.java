package test.org.calacademy.antweb;

import java.util.Arrays;
import java.util.List;

import junit.framework.TestCase;

import org.calacademy.antweb.ImageShots;

/**
 * The shots of a specimen's images on the large image page (bigPicture-body.jsp) and the Images tab
 * (specimenImages-body.jsp), 2026-12-21: their names (Head, Profile, Dorsal, Label), their order (head, profile,
 * dorsal, label of number 1, then the extra numbers) for the Previous and Next links, the upload day without the
 * time (nothing for no date: the page printed "Date Uploaded: null"), the image's alt text and the label of the
 * original file. No database.
 */
public class ImageShotsTest extends TestCase {

    public void testShotNames() {
        assertEquals("Head", ImageShots.name("h"));
        assertEquals("Profile", ImageShots.name("p"));
        assertEquals("Dorsal", ImageShots.name("d"));
        assertEquals("Ventral", ImageShots.name("v"));
        assertEquals("Label", ImageShots.name("l"));
        assertEquals("Field", ImageShots.name("f"));
        assertEquals("", ImageShots.name("x"));
        assertEquals("", ImageShots.name(null));
        assertEquals("Head", ImageShots.label("h1"));
        assertEquals("the second head image is told apart", "Head 2", ImageShots.label("h2"));
        assertEquals("", ImageShots.label(null));
    }

    public void testOrderIsHeadProfileDorsalLabelThenTheExtraNumbers() {
        List<String> keys = ImageShots.ordered(Arrays.asList("l1", "d2", "h1", "p10", "d1", "p2", "h2", "p1", "v1"));
        assertEquals(Arrays.asList("h1", "p1", "d1", "v1", "l1", "h2", "p2", "d2", "p10"), keys);
        assertTrue(ImageShots.ordered(null).isEmpty());
        assertEquals("keys that are not a shot and a number are left out", Arrays.asList("h1"), ImageShots.ordered(Arrays.asList("h1", "", "zz", "h")));
    }

    public void testPreviousAndNextStopAtTheEnds() {
        List<String> keys = Arrays.asList("h1", "p1", "d1", "l1");
        assertNull(ImageShots.previous(keys, "h1"));
        assertEquals("p1", ImageShots.next(keys, "h1"));
        assertEquals("p1", ImageShots.previous(keys, "d1"));
        assertEquals("l1", ImageShots.next(keys, "d1"));
        assertNull(ImageShots.next(keys, "l1"));
        assertNull("an image not among the specimen's", ImageShots.next(keys, "f3"));
        assertNull(ImageShots.previous(keys, "f3"));
        assertEquals(3, ImageShots.position(keys, "d1"));
        assertEquals(0, ImageShots.position(keys, "f3"));
    }

    public void testImagePageAddress() {
        assertEquals("p2", ImageShots.key("p", 2));
        assertEquals("bigPicture.do?name=casent0106322&shot=p&number=2", ImageShots.url("CASENT0106322", "p2"));
        assertEquals("bigPicture.do?name=a+b&shot=h&number=1", ImageShots.url("a b", "h1"));
    }

    public void testUploadDayHasNoTimeAndNothingForNoDate() {
        assertEquals("2011-06-13", ImageShots.uploadDay("2011-06-13 13:45:02.0"));
        assertEquals("2011-06-13", ImageShots.uploadDay("2011-06-13T13:45:02"));
        assertEquals("2011-06-13", ImageShots.uploadDay("2011-06-13"));
        assertEquals("", ImageShots.uploadDay(null));
        assertEquals("", ImageShots.uploadDay(""));
        assertEquals("", ImageShots.uploadDay("null"));
        assertEquals("a date before any image was uploaded is no date", "", ImageShots.uploadDay("0000-00-00 00:00:00"));
    }

    public void testAltTextNamesShotTaxonAndSpecimen() {
        assertEquals("Head view of Camponotus hagensii, specimen CASENT0106322", ImageShots.alt("h", 1, "Camponotus hagensii", "casent0106322"));
        assertEquals("Profile view (number 2) of Camponotus hagensii, specimen CASENT0106322", ImageShots.alt("p", 2, "Camponotus hagensii", "casent0106322"));
        assertEquals("Label of specimen CASENT0106322", ImageShots.alt("l", 1, "Camponotus hagensii", "casent0106322"));
        assertEquals("Image of specimen X1", ImageShots.alt("x", 1, "", "x1"));
    }

    public void testOriginalFileLabelSaysWhatTheFileIs() {
        assertEquals("Original file (TIFF, downloads)", ImageShots.originalLabel("/images/casent0106322/CASENT0106322_H_1.tif"));
        assertEquals("Original file (TIFF, downloads)", ImageShots.originalLabel("/images/x/X_H.TIFF"));
        assertEquals("Original file (JPEG)", ImageShots.originalLabel("/images/casent0106322/CASENT0106322_H_1.jpg"));
        assertEquals("Original file", ImageShots.originalLabel(null));
    }
}
