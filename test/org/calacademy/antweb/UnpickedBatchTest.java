package test.org.calacademy.antweb;

import java.util.*;

import junit.framework.TestCase;

import org.calacademy.antweb.Taxon;

/**
 * images.do speed (Brian Fisher, 2026-12-10: "images.do speed (Camponotus page)"). The specimen shown for each species
 * of a genus without a picked default was chosen with two or three queries per species (1,600 species of Camponotus:
 * about 1.5 s). The genus now reads the rows of all its species at once; the choice for each species must stay the
 * one Taxon.getUnpickedDefault made. No database.
 */
public class UnpickedBatchTest extends TestCase {

    private static String[] row(String code, String caste, String subcaste) { return new String[] {code, caste, subcaste}; }

    private static List<String[]> rows(String[]... rows) { return new ArrayList<>(Arrays.asList(rows)); }

    public void testWorkerFirstForTheDefaultCaste() {
        List<String[]> rows = rows(row("a1", "queen", null), row("a2", "worker", null), row("a3", "worker", null));
        assertEquals("a2", Taxon.selectCodeByCaste(rows, null));
        assertEquals("a2", Taxon.selectCodeByCaste(rows, "default"));
    }

    public void testWithoutAWorkerTheLastUndesignatedThenQueenThenMale() {
        // as before: the undesignated code kept is the last one read
        List<String[]> rows = rows(row("m1", "male", null), row("u1", null, null), row("q1", "queen", null), row("u2", "", null));
        assertEquals("u2", Taxon.selectCodeByCaste(rows, "default"));
        assertEquals("q1", Taxon.selectCodeByCaste(rows(row("m1", "male", null), row("q1", "queen", null)), "default"));
        assertEquals("m1", Taxon.selectCodeByCaste(rows(row("m1", "male", null)), "default"));
        assertNull(Taxon.selectCodeByCaste(new ArrayList<>(), "default"));
    }

    public void testAChosenCasteMustBeFoundOrNothing() {
        List<String[]> rows = rows(row("w1", "worker", null), row("q1", "queen", "alate/dealate"));
        assertEquals("q1", Taxon.selectCodeByCaste(rows, "queen"));
        assertNull(Taxon.selectCodeByCaste(rows, "male"));
        assertEquals("q1", Taxon.selectCodeByCaste(rows, "alateDealateQueen"));
    }

    public void testEachNameGetsTheChoiceOfItsOwnRowsHeadShotFirst() {
        List<String> names = Arrays.asList("x a", "x b", "x c", "x d");
        Set<String> eligible = new HashSet<>(Arrays.asList("x a", "x b", "x c"));   // "x d" is not in the place
        Map<String, List<String[]>> head = new HashMap<>();
        head.put("x a", rows(row("a1", "queen", null), row("a2", "worker", null)));
        head.put("x d", rows(row("d1", "worker", null)));
        Map<String, List<String[]>> anyShot = new HashMap<>();
        anyShot.put("x a", rows(row("a0", "worker", null)));
        anyShot.put("x b", rows(row("b1", "male", null)));
        Map<String, String> chosen = Taxon.chooseUnpicked(names, eligible, head, anyShot, "default");
        assertEquals("a2", chosen.get("x a"));      // a head shot wins over any other shot
        assertEquals("b1", chosen.get("x b"));      // no head shot: any shot
        assertTrue(chosen.containsKey("x c"));      // nothing at all: known to have none
        assertNull(chosen.get("x c"));
        assertTrue(chosen.containsKey("x d"));      // not in the place: none, as before
        assertNull(chosen.get("x d"));
        assertEquals(4, chosen.size());
    }

    public void testAHeadShotOfTheWrongCasteFallsBackToAnyShot() {
        // getUnpickedDefault asks again with any shot when the head-shot rows give no code for the caste
        Map<String, List<String[]>> head = new HashMap<>();
        head.put("x a", rows(row("a1", "worker", null)));
        Map<String, List<String[]>> anyShot = new HashMap<>();
        anyShot.put("x a", rows(row("a1", "worker", null), row("a9", "male", null)));
        Map<String, String> chosen = Taxon.chooseUnpicked(Arrays.asList("x a"), new HashSet<>(Arrays.asList("x a")), head, anyShot, "male");
        assertEquals("a9", chosen.get("x a"));
    }
}
