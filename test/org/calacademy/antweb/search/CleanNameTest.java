package test.org.calacademy.antweb.search;

import junit.framework.TestCase;

import org.calacademy.antweb.search.CleanName;

/**
 * The cleaned name, as AntCat defines it: the examples of AntCat's own spec (spec/services/names/clean_name_spec.rb in
 * the antcat repository), so AntWeb's type search and AntCat clean a protonym the same way.
 */
public class CleanNameTest extends TestCase {

    public void testCapitalizesTheFirstLetterDowncasingTheRest() {
        assertEquals("Formica subspinosa", CleanName.clean("formica Subspinosa"));
    }

    public void testASubgenusNameKeepsTheSubgenusPart() {
        assertEquals("Forelophilus", CleanName.clean("Formica (Forelophilus)"));
    }

    public void testRemovesWordsInParentheses() {
        assertEquals("Formica subspinosa", CleanName.clean("Formica (Hypochira) subspinosa"));
    }

    public void testRemovesKnownConnectingTermsFullWordsAnyCase() {
        assertEquals("Formica fusca flavus", CleanName.clean("Formica fusca var. flavus"));
        assertEquals("Formica fusca flavus", CleanName.clean("Formica fusca Var. flavus"));
        assertEquals("Formica fusca avar. flavus", CleanName.clean("Formica fusca avar. flavus"));
    }

    public void testEveryKnownConnectingTerm() {
        String[] terms = {"ab.", "f.", "f.interm.", "form.", "m.", "morph.", "n.", "nat.", "r.", "ssp.", "st.", "subp.", "subsp.", "v.", "var."};
        assertEquals(terms.length, CleanName.CONNECTING_TERMS.size());
        for (String term : terms) {
            assertEquals(term, "Formica fusca flavus", CleanName.clean("Formica fusca " + term + " flavus"));
            assertTrue(CleanName.isConnectingTerm(term.toUpperCase()));
        }
        assertFalse(CleanName.isConnectingTerm("var"));
    }

    public void testAllOfTheAboveAtTheSameTime() {
        assertEquals("Formica fusca flavus alba", CleanName.clean("formica (Forelophilus) FUSCA Var. flavus st. alba"));
    }

    public void testAnEmptyNameHasNoCleanedForm() {
        assertNull(CleanName.clean(null));
        assertNull(CleanName.clean("  "));
    }
}
