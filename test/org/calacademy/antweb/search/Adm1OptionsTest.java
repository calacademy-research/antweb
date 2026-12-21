package test.org.calacademy.antweb.search;

import java.util.Arrays;
import java.util.Map;

import junit.framework.TestCase;

import org.calacademy.antweb.search.Adm1Options;

/**
 * The Adm1 pick list of the All filters page (reviewers 2026-12-21): the list held names with spaces around them,
 * names whose letters were lost ("Atl\uFFFDntida", "Atl\u00EF\u00BF\u00BDntida"), names ending in a dagger and adm1s
 * without specimens among the others. No database.
 */
public class Adm1OptionsTest extends TestCase {

    public void testJunkNamesAreLeftOutAndTheRestTrimmed() {
        assertNull(Adm1Options.clean(null));
        assertNull(Adm1Options.clean("   "));
        assertNull(Adm1Options.clean("Atl\uFFFDntida"));
        assertNull(Adm1Options.clean("Atl\u00EF\u00BF\u00BDntida"));
        assertNull(Adm1Options.clean("Aerodrom \u2020"));
        assertEquals("Vest-Agder", Adm1Options.clean("  Vest-Agder "));
        assertEquals("Atl\u00E1ntida", Adm1Options.clean("Atl\u00E1ntida"));
    }

    public void testSortedWithoutRegardToAccentsAndCapitals() {
        Adm1Options o = new Adm1Options();
        for (String n : Arrays.asList("Zulia", "\u00C1vila", "Amazonas", "barinas", " Apure", "Atl\uFFFDntida")) o.add("Venezuela", n, 5);
        assertEquals(Arrays.asList("Amazonas", "Apure", "\u00C1vila", "barinas", "Zulia"), o.byCountry().get("Venezuela").have);
    }

    public void testAdm1sWithoutSpecimensComeAfterTheOthers() {
        Adm1Options o = new Adm1Options();
        o.add("Madagascar", "Diana", 1200);
        o.add("Madagascar", "Antsiranana", 0);
        o.add("Madagascar", "Sava", 300);
        o.add("Madagascar", "Diana ", 0);      // the same name once more, without specimens: not listed twice
        o.add(null, "Nowhere", 3);
        o.add("Comoros", "Old name", 0);
        Map<String, Adm1Options.Lists> by = o.byCountry();
        assertEquals(Arrays.asList("Diana", "Sava"), by.get("Madagascar").have);
        assertEquals(Arrays.asList("Antsiranana"), by.get("Madagascar").none);
        assertTrue(by.get("Comoros").have.isEmpty());
        assertEquals(Arrays.asList("Comoros", "Madagascar"), new java.util.ArrayList<>(by.keySet()));
        assertEquals("{\"Comoros\":{\"have\":[],\"none\":[\"Old name\"]},\"Madagascar\":{\"have\":[\"Diana\",\"Sava\"],\"none\":[\"Antsiranana\"]}}", o.toJson());
    }
}
