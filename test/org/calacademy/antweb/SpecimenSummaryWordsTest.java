package test.org.calacademy.antweb;

import java.util.Arrays;
import java.util.Vector;

import junit.framework.TestCase;

import org.calacademy.antweb.Taxon;

/**
 * The words of the specimen data summary of a species (Taxon.getSpecimenDataSummary: the species page and each entry
 * of a field guide; visitor reviews, 22 Dec 2026): "1 times found in ..." reads "found once in ...", and an entry
 * without type specimens has no empty "Type specimens:" line. No database.
 */
public class SpecimenSummaryWordsTest extends TestCase {

    private static Taxon taxon(String... habitats) {
        Taxon t = new Taxon();
        t.setHabitats(new Vector<>(Arrays.asList(habitats)));
        return t;
    }

    public void testOnceAndNTimes() {
        assertEquals("found once in ", Taxon.foundTimes("1"));
        assertEquals("found 2 times in ", Taxon.foundTimes("2"));
        assertEquals("found 1,234 times in ", Taxon.foundTimes("1234"));
        assertEquals("found in ", Taxon.foundTimes(""));          // a count that could not be read: no number
        assertEquals("found in ", Taxon.foundTimes(null));
        assertEquals("1 time ", Taxon.times("1"));
        assertEquals("14 times ", Taxon.times("14"));
        assertEquals("1,234 times ", Taxon.times("1234"));
        assertEquals("", Taxon.times("x"));
    }

    public void testHabitatsOfASpecies() {
        String s = taxon("rainforest:12", "Forest: primary:1", "littoral forest:1").getSpecimenDataSummary(10);
        assertTrue(s, s.contains("<b>Found most commonly in these habitats: </b>found 12 times in rainforest, found once in Forest: primary, found once in littoral forest."));
        assertFalse(s, s.contains("1 times"));
        // more than the page shows: the list goes on
        assertTrue(taxon("a:3", "b:2", "c:1").getSpecimenDataSummary(2).contains("found 3 times in a, found 2 times in b, ..."));
    }

    public void testMethodsSayOneTime() {
        Taxon t = taxon();
        t.setMethods(new Vector<>(Arrays.asList("MW 25 sample transect:3", "hand collecting:1")));
        String s = t.getSpecimenDataSummary(10);
        assertTrue(s, s.contains("3 times MW 25 sample transect, 1 time hand collecting. "));
    }

    public void testNoEmptyTypeSpecimensLine() {
        Taxon t = taxon("rainforest:2");
        for (String none : new String[] {null, "", "  ", "null"}) {
            t.setTypes(none);
            assertFalse("types '" + none + "'", t.getSpecimenDataSummary(10).contains("Type specimen"));
        }
        t.setTypes("holotype of Camponotus aro: casent0101234");
        assertTrue(t.getSpecimenDataSummary(10).endsWith("<p><b>Type specimen records: </b>holotype of Camponotus aro: casent0101234"));
    }
}
