package test.org.calacademy.antweb.search;

import java.util.Arrays;

import junit.framework.TestCase;

import org.calacademy.antweb.search.AdvancedSearch;

/**
 * Advanced Search, the box of place names (Brian Fisher, 2026-12-11: "could it be possible to paste a series of adm1s?
 * like Marin, Sonoma, or a couple of countries? Or Comoros / Mayotte"). Each name, one per line or separated by commas
 * or semicolons, finds the specimens whose country, island country, adm1 or adm2 is that name. No database.
 */
public class PlaceListSearchTest extends TestCase {

    public void testNamesSeparatedByLinesCommasAndSemicolons() {
        assertEquals(Arrays.asList("Marin", "Sonoma", "Comoros", "Mayotte", "California"),
            AdvancedSearch.placeNames("Marin, Sonoma\nComoros;Mayotte\r\n\n  California  \t"));
        assertEquals(Arrays.asList("Marin"), AdvancedSearch.placeNames("Marin\nmarin\nMARIN"));
        assertTrue(AdvancedSearch.placeNames(null).isEmpty());
        assertTrue(AdvancedSearch.placeNames(" , \n ").isEmpty());
    }

    public void testEachNameMatchesCountryIslandAdm1OrAdm2() {
        String c = AdvancedSearch.placesCondition("Marin, Sonoma");
        assertEquals("(sp.country in ('Marin','Sonoma') or sp.island_country in ('Marin','Sonoma')"
            + " or sp.adm1 in ('Marin','Sonoma') or sp.adm2 in ('Marin','Sonoma'))", c);
        assertNull(AdvancedSearch.placesCondition(""));
        assertNull(AdvancedSearch.placesCondition(null));
    }

    public void testQuotesCannotLeaveTheList() {
        String c = AdvancedSearch.placesCondition("Cote d'Ivoire\nx') or 1=1 -- \\");
        assertTrue(c, c.contains("'Cote d''Ivoire'"));
        assertTrue(c, c.contains("'x'') or 1=1 -- \\\\'"));
    }

    public void testAtMostTwoHundredNames() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 250; i++) sb.append("Place").append(i).append('\n');
        assertEquals(200, AdvancedSearch.placeNames(sb.toString()).size());
    }

    /** Lucas Ralambo 2026-12-14: "Antsiranana, Mahajanga" with Pheidole found nothing; the specimens carry the regions. */
    public void testAFormerProvinceIsSearchedAsItsRegions() {
        String c = AdvancedSearch.placesCondition("Antsiranana, Mahajanga");
        assertTrue(c, c.contains("'Antsiranana'") && c.contains("'Diana'") && c.contains("'Sava'") && c.contains("'Boeny'"));
        assertTrue(AdvancedSearch.placesCondition("tamatave").contains("'Atsinanana'"));
        assertFalse(AdvancedSearch.placesCondition("Diana").contains("'Sava'"));
        java.util.List<String> notes = org.calacademy.antweb.search.FormerPlaces.notes(AdvancedSearch.placeNames("Antsiranana\nMarin"));
        assertEquals(1, notes.size());
        assertEquals("Antsiranana is a former province of Madagascar; AntWeb searched its regions too: Diana, Sava.", notes.get(0));
    }
}
