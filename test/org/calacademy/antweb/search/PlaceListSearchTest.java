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

    /** Reviewers 2026-12-21: "Georgia" is a country and a state of the United States; an entry written with its kind
     *  is searched as that kind only. */
    public void testAnEntryWithItsKindIsSearchedAsThatKindOnly() {
        assertEquals("(sp.country = 'Georgia' or sp.island_country = 'Georgia')", AdvancedSearch.placesCondition("country:Georgia"));
        assertEquals("(sp.adm1 = 'Georgia')", AdvancedSearch.placesCondition("adm1:Georgia"));
        assertEquals("((sp.adm1 = 'Georgia' and (sp.country = 'United States' or sp.island_country = 'United States')))",
            AdvancedSearch.placesCondition("adm1:Georgia (United States)"));
        assertEquals("(sp.adm2 = 'Marin')", AdvancedSearch.placesCondition("ADM2: Marin"));
        assertEquals("(sp.country in ('Comoros') or sp.island_country in ('Comoros') or sp.adm1 in ('Comoros') or sp.adm2 in ('Comoros')"
            + " or sp.country = 'Georgia' or sp.island_country = 'Georgia')", AdvancedSearch.placesCondition("Comoros\ncountry:Georgia"));
        String c = AdvancedSearch.placesCondition("adm1:O'Higgins (x') or 1=1 -- )");
        assertEquals("(sp.adm1 = 'O''Higgins (x'') or 1=1 -- )')", c);   // quotes cannot leave the name
        assertEquals("((sp.adm1 = 'O''Higgins' and (sp.country = 'Cote d''Ivoire' or sp.island_country = 'Cote d''Ivoire')))",
            AdvancedSearch.placesCondition("adm1:O'Higgins (Cote d'Ivoire)"));
    }

    public void testAnEntryWithItsKindIsReadAndNamed() {
        assertNull(AdvancedSearch.qualifiedPlace("Georgia"));
        assertNull(AdvancedSearch.qualifiedPlace("Saint: Helena"));
        assertEquals(Arrays.asList("country", "Korea (South)", null), Arrays.asList(AdvancedSearch.qualifiedPlace("country:Korea (South)")));
        assertEquals(Arrays.asList("adm1", "Georgia", "United States"), Arrays.asList(AdvancedSearch.qualifiedPlace(" adm1:Georgia (United States) ")));
        assertEquals("Georgia (country)", AdvancedSearch.placeLabel("country:Georgia"));
        assertEquals("Georgia (adm1, United States)", AdvancedSearch.placeLabel("adm1:Georgia (United States)"));
        assertEquals("Marin", AdvancedSearch.placeLabel("Marin"));
    }

    // Reviews of 21 Dec: "List all specimens collected in Africa" (region=Africa), in Eastern Africa (subregion=...) and
    // of a project (project=floridakeysants) returned every specimen in AntWeb: the search ignored the three fields.

    /** A region's specimens are those of the valid countries of its subregions; islands by specimen.island_country. */
    public void testARegionIsSearchedAsItsCountries() {
        String c = AdvancedSearch.regionCondition("Africa", null);
        assertEquals("(sp.country in (select c.name from geolocale c where c.georank = 'country' and c.is_valid = 1"
            + " and coalesce(c.is_island, 0) = 0 and c.parent in (select sr.name from geolocale sr where sr.georank = 'subregion' and sr.parent = 'Africa'))"
            + " or sp.island_country in (select c.name from geolocale c where c.georank = 'country' and c.is_valid = 1"
            + " and coalesce(c.is_island, 0) = 1 and c.parent in (select sr.name from geolocale sr where sr.georank = 'subregion' and sr.parent = 'Africa')))", c);
        assertNull(AdvancedSearch.regionCondition(null, null));
        assertNull(AdvancedSearch.regionCondition(" ", ""));
    }

    /** A subregion's specimens are those of its valid countries; the subregion is the narrower of the two fields. */
    public void testASubregionIsSearchedAsItsCountries() {
        String c = AdvancedSearch.regionCondition("Africa", "Eastern Africa");
        assertEquals("(sp.country in (select c.name from geolocale c where c.georank = 'country' and c.is_valid = 1"
            + " and coalesce(c.is_island, 0) = 0 and c.parent in ('Eastern Africa'))"
            + " or sp.island_country in (select c.name from geolocale c where c.georank = 'country' and c.is_valid = 1"
            + " and coalesce(c.is_island, 0) = 1 and c.parent in ('Eastern Africa')))", c);
        String q = AdvancedSearch.regionCondition(null, "x') or 1=1 -- \\");
        assertTrue(q, q.contains("('x'') or 1=1 -- \\\\')"));
    }

    /** A project's specimens: those of the names on its list, and those filed under a name renamed to one of them. */
    public void testAProjectIsSearchedAsItsSpeciesList() {
        String c = AdvancedSearch.projectCondition("floridakeysants");
        assertEquals("(sp.taxon_name in (select pt.taxon_name from proj_taxon pt where pt.project_name = 'floridakeysants')"
            + " or sp.taxon_name in (select st.taxon_name from proj_taxon pt join taxon st on st.current_valid_name = pt.taxon_name"
            + " where pt.project_name = 'floridakeysants' and (st.status <> 'valid' and coalesce(st.current_valid_name, '') <> ''"
            + " and st.current_valid_name <> st.taxon_name)))", c);
        // the AntCat list holds every name as AntCat has it: the names themselves only
        assertEquals("(sp.taxon_name in (select pt.taxon_name from proj_taxon pt where pt.project_name = 'worldants'))",
            AdvancedSearch.projectCondition("worldants"));
        // all of AntWeb is no filter; neither is a value that is no project name
        assertNull(AdvancedSearch.projectCondition("allantwebants"));
        assertNull(AdvancedSearch.projectCondition("default"));
        assertNull(AdvancedSearch.projectCondition(""));
        assertNull(AdvancedSearch.projectCondition(null));
        assertNull(AdvancedSearch.projectCondition("x' or '1'='1"));
    }

    /** The three fields reach the search's where clause; a country given with them is the narrower place and wins. */
    public void testTheSearchUsesRegionSubregionAndProject() throws Exception {
        AdvancedSearch s = new AdvancedSearch();
        s.setFamily("Formicidae");
        s.setRegion("Africa");
        assertTrue(s.placeWhere(), s.placeWhere().contains("sr.parent = 'Africa'"));
        s.setSubregion("Eastern Africa");
        assertTrue(s.placeWhere(), s.placeWhere().contains("c.parent in ('Eastern Africa')"));
        s.setCountry("Comoros");
        assertNull(s.placeWhere());
        AdvancedSearch p = new AdvancedSearch();
        p.setListProject("bayareaants");
        assertTrue(p.projectWhere(), p.projectWhere().contains("pt.project_name = 'bayareaants'"));
    }
}
