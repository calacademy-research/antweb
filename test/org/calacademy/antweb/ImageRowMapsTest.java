package test.org.calacademy.antweb;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

import junit.framework.TestCase;

import com.google.gson.Gson;

import org.calacademy.antweb.ImageRowMaps;

/**
 * The Images tab of a place, Shot "All": the fourth image of a row is the label or a small map of the row's species
 * or genus within the place (Brian Fisher, 2026-12-22). The choice, where it is offered, the place's condition, the
 * one query of a page and its data. No database.
 */
public class ImageRowMapsTest extends TestCase {

    public void testTheChoiceIsLabelUnlessTheAddressSaysMap() {
        assertEquals("label", ImageRowMaps.fourth(null));
        assertEquals("label", ImageRowMaps.fourth(""));
        assertEquals("label", ImageRowMaps.fourth("anything"));
        assertEquals("map", ImageRowMaps.fourth("map"));
        assertEquals("map", ImageRowMaps.fourth(" Map "));
    }

    public void testOfferedOnSpeciesAndGenusViewsOfShotAllOnly() {
        String place = "sp.country = 'Mayotte'";
        assertTrue(ImageRowMaps.offered("a", "species", place));
        assertTrue(ImageRowMaps.offered("a", "genus", place));
        assertFalse("a subfamily's map of a place is nearly the place's map", ImageRowMaps.offered("a", "subfamily", place));
        assertFalse("Head, Profile and Dorsal show one image a name: no fourth image", ImageRowMaps.offered("h", "species", place));
        assertFalse("a project or a museum has no specimens of a place", ImageRowMaps.offered("a", "species", null));
        assertEquals("Map of species", ImageRowMaps.mapLabel("species"));
        assertEquals("Map of genus", ImageRowMaps.mapLabel("genus"));
        assertNull(ImageRowMaps.mapLabel("subfamily"));
    }

    /** 2026-12-22 (visitor on staging): the switch is shown whatever the Shot; the map choice opens Shot All. */
    public void testTheSwitchIsShownForEveryShotAndTheMapOpensShotAll() {
        String place = "sp.country = 'Mayotte'";
        assertTrue(ImageRowMaps.switchOffered("species", place));
        assertTrue(ImageRowMaps.switchOffered("genus", place));
        assertFalse(ImageRowMaps.switchOffered("subfamily", place));
        assertFalse(ImageRowMaps.switchOffered("species", null));
        assertEquals("/taxonomicPage.do?rank=species&countryName=Mayotte&images=true&imgView=a&fourth=map",
            ImageRowMaps.mapTarget("/taxonomicPage.do?rank=species&countryName=Mayotte&images=true"));
        assertTrue("the map is the choice shown only in Shot All", ImageRowMaps.mapShown("a", "map"));
        assertFalse(ImageRowMaps.mapShown("h", "map"));
        assertFalse(ImageRowMaps.mapShown("a", null));
    }

    /** 2026-12-22: Species to Genera kept neither the Shot nor the map. */
    public void testTheLinksBetweenSpeciesAndGeneraKeepTheShotAndTheMap() {
        assertEquals("", ImageRowMaps.keep(null, null));
        assertEquals("", ImageRowMaps.keep("h", "label"));
        assertEquals("", ImageRowMaps.keep("zz\"><script>", "x"));
        assertEquals("&imgView=a", ImageRowMaps.keep("a", null));
        assertEquals("&imgView=p", ImageRowMaps.keep(" P ", ""));
        assertEquals("&imgView=a&fourth=map", ImageRowMaps.keep("a", "map"));
        assertEquals("&fourth=map", ImageRowMaps.keep(null, "map"));
    }

    public void testThePlaceConditionReadsTheFieldsAsAdvancedSearchDoes() {
        assertEquals("sp.country = 'Madagascar'", ImageRowMaps.placeCondition("subregion=Eastern Africa&country=Madagascar", n -> false));
        assertEquals("an island country is read from island_country", "sp.island_country = 'Mayotte'",
            ImageRowMaps.placeCondition("subregion=Eastern Africa&country=Mayotte", n -> "Mayotte".equals(n)));
        assertEquals("sp.country = 'Madagascar' and sp.adm1 = 'Toliara'", ImageRowMaps.placeCondition("country=Madagascar&adm1=Toliara", n -> false));
        assertEquals("sp.bioregion = 'Malagasy'", ImageRowMaps.placeCondition("bioregion=Malagasy", null));
        assertEquals("sp.country = 'Cote d''Ivoire'", ImageRowMaps.placeCondition("country=Cote d'Ivoire", null));
        String region = ImageRowMaps.placeCondition("region=Africa", null);
        assertTrue(region, region.contains("sp.country in (") && region.contains("'Africa'"));
        String subregion = ImageRowMaps.placeCondition("subregion=Eastern Africa", null);
        assertTrue(subregion, subregion.contains("'Eastern Africa'"));
        assertNull(ImageRowMaps.placeCondition("project=madagascarants", null));
        assertNull(ImageRowMaps.placeCondition("museumCode=CASC", null));
        assertNull(ImageRowMaps.placeCondition(null, null));
        assertNull(ImageRowMaps.placeCondition("country=", null));
    }

    public void testOneQueryForAllRowsOfAPage() {
        String species = ImageRowMaps.query("species", "sp.country = 'Mayotte'", 2, 20001);
        assertTrue(species, species.startsWith("select sp.taxon_name, round(sp.decimal_latitude, 2), round(sp.decimal_longitude, 2) from specimen as sp where"));
        assertTrue(species, species.contains("sp.country = 'Mayotte'"));
        assertTrue("red-flagged specimens are left out", species.contains("flag"));
        assertTrue(species, species.endsWith("group by 1, 2, 3 order by 1 limit 20001"));
        assertFalse("no list of names: the place's specimens are read once", species.contains(" in ("));
        String genus = ImageRowMaps.query("genus", "sp.bioregion = 'Malagasy'", 1, 5);
        assertTrue(genus, genus.startsWith("select lower(sp.genus), round(sp.decimal_latitude, 1)"));
    }

    public void testARowsKey() {
        assertEquals("myrmicinaepheidole megacephala", ImageRowMaps.key("species", "myrmicinaepheidole megacephala", "pheidole"));
        assertEquals("pheidole", ImageRowMaps.key("genus", "myrmicinaepheidole", "Pheidole"));
        assertEquals("", ImageRowMaps.key("genus", "x", null));
    }

    @SuppressWarnings("unchecked")
    public void testThePointsOfAPageEachPlaceOnce() {
        ImageRowMaps.Points p = new ImageRowMaps.Points(10);
        assertTrue(p.add("ponerinaeanochetus grandidieri", -12.78, 45.1));
        assertTrue(p.add("ponerinaeanochetus grandidieri", -12.78, 45.1));
        assertTrue(p.add("ponerinaeanochetus grandidieri", -12.8, 45.2));
        assertTrue(p.add("ponerinaeanochetus madagascarensis", -12.9, 45.15));
        assertEquals(3, p.count());
        assertFalse(p.isCut());
        Map<String, Object> data = new Gson().fromJson(p.toJson(), Map.class);
        Map<String, List<List<Double>>> points = (Map<String, List<List<Double>>>) data.get("points");
        assertEquals(2, points.get("ponerinaeanochetus grandidieri").size());
        assertEquals(Arrays.asList(-12.78, 45.1), points.get("ponerinaeanochetus grandidieri").get(0));
        assertEquals(Boolean.FALSE, data.get("cut"));
    }

    public void testOverTheLimitTheNameBeingReadIsDroppedNotShownInPart() {
        ImageRowMaps.Points p = new ImageRowMaps.Points(3);
        p.add("a", 1, 1);
        p.add("b", 2, 2);
        p.add("b", 3, 3);
        assertFalse(p.add("b", 4, 4));
        assertTrue(p.isCut());
        assertEquals("a is whole; b was read in part", java.util.Collections.singleton("a"), p.keys());
        assertFalse("nothing is added after the cut", p.add("c", 5, 5));
        assertTrue(p.toJson().contains("\"cut\":true"));
    }

    public void testOverTheLimitAtANewNameTheNamesReadStay() {
        ImageRowMaps.Points p = new ImageRowMaps.Points(2);
        p.add("a", 1, 1);
        p.add("b", 2, 2);
        assertFalse(p.add("c", 3, 3));
        assertEquals(2, p.keys().size());
    }

    public void testWithAMapTheRowKeepsHeadProfileAndDorsal() {
        // getImagesSorted("h|h1,p|p1,d|d1,l|l1,*", true): head, profile, dorsal, label, then every other shot
        assertEquals(Arrays.asList("h", "p", "d"), ImageRowMaps.antShots(Arrays.asList("h", "p", "d", "l", "v", "h2")));
        assertEquals(Arrays.asList("h", "blank", "d"), ImageRowMaps.antShots(Arrays.asList("h", "blank", "d", "l")));
        assertEquals(Arrays.asList("h"), ImageRowMaps.antShots(Arrays.asList("h")));
        assertTrue(ImageRowMaps.antShots(null).isEmpty());
    }
}
