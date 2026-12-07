package test.org.calacademy.antweb;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import junit.framework.TestCase;

import org.calacademy.antweb.Specimen;
import org.calacademy.antweb.SpecimenImage;

/**
 * A species page (browse.do, images.do) read the image rows and the specimen row of each of its specimens with a query
 * of its own: two queries a specimen, about 4,900 for Pheidole megacephala (2,452 specimens; 2.4 s on production,
 * 4 to 5 s on staging, 2026-12-07, Brian Fisher: "slow species pages"). Species.setChildren now reads both in a few
 * queries for all specimens (Specimen.loadImageRows, Specimen.loadTaxonomicInfo) and gives each specimen its rows.
 * These tests hold the parts without a database: the lists of codes for the queries, and what a specimen makes of its
 * image rows (the same as the one-specimen queries setImages and setHasImages, which use the same code). No database.
 */
public class SpecimenBatchTest extends TestCase {

    private static Specimen.ImageRow row(String shot, int number, boolean tiff) {
        return new Specimen.ImageRow(shot, number, tiff);
    }

    public void testCodesAreAskedForInListsOfLimitedSize() {
        List<String> codes = new ArrayList<>();
        for (int i = 0; i < 1001; i++) codes.add("casent" + i);
        List<List<String>> lists = Specimen.codeLists(codes, 500);
        assertEquals(3, lists.size());
        assertEquals(500, lists.get(0).size());
        assertEquals(500, lists.get(1).size());
        assertEquals(1, lists.get(2).size());
        assertEquals("casent1000", lists.get(2).get(0));
        assertTrue(Specimen.codeLists(new ArrayList<String>(), 500).isEmpty());
    }

    public void testACodeWithAQuoteCannotLeaveTheList() {
        assertEquals("'casent1','o''brien-2'", Specimen.codeInList(Arrays.asList("casent1", "o'brien-2")));
        // review of 206b8cb: MySQL reads a backslash as an escape, so a code ending in one would swallow the closing quote
        assertEquals("'a\\\\','b'", Specimen.codeInList(Arrays.asList("a\\", "b")));
        assertEquals("'say \"x\"'", Specimen.codeInList(Arrays.asList("say \"x\"")));
    }

    public void testCodesMatchWhateverTheirCase() {
        // the one-specimen queries compare with the database's case-insensitive collation
        assertEquals(Specimen.codeKey("CASENT0001"), Specimen.codeKey("casent0001"));
        assertEquals("", Specimen.codeKey(null));
        // and without the spaces at the end (the database's PAD SPACE comparison)
        assertEquals(Specimen.codeKey("casent0001"), Specimen.codeKey("casent0001  "));
    }

    public void testTheImagesOfASpecimenFromItsRows() {
        Specimen s = new Specimen();
        s.setCode("casent0001");
        s.applyImages(Arrays.asList(row("h", 1, true), row("p", 1, false), row("l", 1, false)));
        assertEquals(3, s.getImages().size());
        SpecimenImage head = s.getImages().get("h1");
        assertEquals("h", head.getShot());
        assertEquals("casent0001", head.getCode());
        assertEquals(1, head.getNumber());
        assertTrue(head.getHasTiff());
        assertFalse(s.getImages().get("p1").getHasTiff());

        Specimen none = new Specimen();
        none.setCode("casent0002");
        none.applyImages(null);
        assertTrue("no rows: an empty table, as the query without rows gave", none.getImages().isEmpty());
    }

    public void testTheImageCountsOfASpecimenFromItsRows() {
        Specimen s = new Specimen();
        s.setCode("casent0001");
        s.applyHasImages(Arrays.asList(row("h", 1, true), row("p", 1, false), row("l", 1, false)));
        assertTrue(s.getHasImages());
        assertEquals(3, s.getHasImagesCount());
        assertEquals(1, s.getLabelImageCount());

        Specimen labelOnly = new Specimen();
        labelOnly.setCode("casent0002");
        labelOnly.applyHasImages(Arrays.asList(row("l", 1, false)));
        assertFalse("a label photo does not make a specimen imaged (B71)", labelOnly.getHasImages());
        assertEquals(1, labelOnly.getLabelImageCount());

        Specimen none = new Specimen();
        none.setCode("casent0003");
        none.applyHasImages(new ArrayList<Specimen.ImageRow>());
        assertFalse(none.getHasImages());
        assertEquals(0, none.getLabelImageCount());
    }
}
