package test.org.calacademy.antweb;

import java.util.ArrayList;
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
        assertEquals("&imgView=h", ImageRowMaps.keep("h", "label"));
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

    // 2026-12-22 (Brian Fisher: "what about the map of specimen?"): a third choice, as View images has: the place
    // where the specimen whose photographs the row shows was collected.
    public void testMapOfSpecimenIsAThirdChoice() {
        assertEquals("specimen", ImageRowMaps.fourth("specimen"));
        assertEquals("specimen", ImageRowMaps.fourth(" Specimen "));
        assertEquals("map", ImageRowMaps.fourth("map"));
        assertEquals("label", ImageRowMaps.fourth("specimens"));
        assertEquals("Map of specimen", ImageRowMaps.SPECIMEN_LABEL);
        assertEquals("specimen", ImageRowMaps.shown("a", "specimen"));
        assertEquals("map", ImageRowMaps.shown("a", "map"));
        assertEquals("a map is shown only in Shot All", "label", ImageRowMaps.shown("h", "specimen"));
        assertEquals("label", ImageRowMaps.shown("a", null));
        assertFalse("the species map is not the one shown", ImageRowMaps.mapShown("a", "specimen"));
        assertEquals("/taxonomicPage.do?rank=genus&countryName=Mayotte&images=true&imgView=a&fourth=specimen",
            ImageRowMaps.mapTarget("/taxonomicPage.do?rank=genus&countryName=Mayotte&imgView=p&images=true&fourth=map", "specimen"));
        assertEquals("/taxonomicPage.do?rank=species&countryName=Mayotte&images=true&imgView=a&fourth=map",
            ImageRowMaps.mapTarget("/taxonomicPage.do?rank=species&countryName=Mayotte&images=true&fourth=specimen", "map"));
        // Label from another Shot: Shot All, no fourth= (27 Dec 2026)
        assertEquals("/images.do?rank=genus&genus=a&imgView=a", ImageRowMaps.labelTarget("/images.do?rank=genus&imgView=h&genus=a"));
        assertEquals("only known values", "/x.do?a=1&imgView=a&fourth=map", ImageRowMaps.mapTarget("/x.do?a=1", "zz\"><script>"));
        assertEquals("&imgView=a&fourth=specimen", ImageRowMaps.keep("a", "specimen"));
        assertEquals("&fourth=specimen", ImageRowMaps.keep(null, " Specimen "));
        assertEquals("&imgView=a", ImageRowMaps.keep("a", "specimen\"><script>"));
    }

    public void testSpecimenPointsOfAPageAreOneQuery() {
        String q = ImageRowMaps.specimenQuery(Arrays.asList("casent0101", "CASENT0202", "o'x", "casent0101", null, " "));
        assertNotNull(q);
        assertEquals("one statement for all rows: " + q, 1, q.split("select ").length - 1);
        assertTrue(q, q.contains("code in ('casent0101', 'casent0202', 'o''x')"));
        assertTrue(q, q.contains("decimal_latitude is not null and decimal_longitude is not null"));
        assertFalse("the specimen may have been collected outside the place: " + q, q.contains("country"));
        assertNull("no rows, no query", ImageRowMaps.specimenQuery(new ArrayList<String>()));
        assertNull(ImageRowMaps.specimenQuery(null));
    }

    public void testRowCodeIsTheSpecimenOfTheRowsImages() {
        java.util.Hashtable<String, org.calacademy.antweb.SpecimenImage> images = new java.util.Hashtable<>();
        assertEquals("", ImageRowMaps.rowCode(null));
        assertEquals("", ImageRowMaps.rowCode(images));
        org.calacademy.antweb.SpecimenImage h = new org.calacademy.antweb.SpecimenImage();
        h.setCode("CASENT0101");
        images.put("h1", h);
        assertEquals("casent0101", ImageRowMaps.rowCode(images));
    }

    // 2026-12-22: a small place (Mayotte) is the view of every map of the page; a large one keeps the fit of the points.

    public void testSmallPlaceGivesOneViewForThePage() {
        // stored as "west lon, south lat, east lon, north lat"
        double[] v = ImageRowMaps.placeView("45.0, -13.01, 45.31, -12.63");
        assertNotNull(v);
        assertEquals(-13.01, v[0], 1e-9);   // south
        assertEquals(45.0, v[1], 1e-9);     // west
        assertEquals(-12.63, v[2], 1e-9);   // north
        assertEquals(45.31, v[3], 1e-9);    // east
        assertEquals("[[-13.01,45.0],[-12.63,45.31]]", ImageRowMaps.placeViewJson("45.0, -13.01, 45.31, -12.63"));
        assertEquals("[[-13.01,45.0],[-12.63,45.31]]", ImageRowMaps.placeViewJson("(45.0 -13.01 45.31 -12.63)"));
    }

    public void testLargePlaceKeepsTheFitOfItsPoints() {
        assertEquals(8.0, ImageRowMaps.SMALL_PLACE_MAX_DEGREES, 0);
        assertNull("Madagascar: 13.7 degrees of latitude", ImageRowMaps.placeView("43.2, -25.6, 50.5, -11.9"));
        assertNull("wide: 9 degrees of longitude", ImageRowMaps.placeView("10, 0, 19, 2"));
        assertNotNull("8 degrees is still small", ImageRowMaps.placeView("10, 0, 18, 8"));
        assertNull(ImageRowMaps.placeView("10, 0, 18, 8.01"));
        assertNull(ImageRowMaps.placeViewJson("43.2, -25.6, 50.5, -11.9"));
    }

    public void testNoViewWithoutAUsableBox() {
        assertNull(ImageRowMaps.placeView(null));
        assertNull(ImageRowMaps.placeView(""));
        assertNull(ImageRowMaps.placeView("null"));
        assertNull(ImageRowMaps.placeView("0, 0, 0, 0"));
        assertNull(ImageRowMaps.placeView("45.0, -13.01, 45.31"));
        assertNull(ImageRowMaps.placeView("45.0, -13.01, 45.31, north"));
        assertNull("south above north", ImageRowMaps.placeView("45.0, -12.63, 45.31, -13.01"));
        assertNull("latitude out of range", ImageRowMaps.placeView("45.0, -91, 45.31, -89"));
        assertNull("across longitude 180 (Fiji): the points' own fit", ImageRowMaps.placeView("174.8662, -21.0171, -178.2032, -12.4662"));
    }

    public void testTheBoxIsThePlacesStoredOne() {
        org.calacademy.antweb.geolocale.Geolocale mayotte = new org.calacademy.antweb.geolocale.Geolocale();
        mayotte.setBoundingBox("44.0, -14.0, 46.0, -12.0");
        assertEquals("44.0, -14.0, 46.0, -12.0", ImageRowMaps.placeBox(mayotte));
        mayotte.setBoundingBoxFixed("45.0, -13.01, 45.31, -12.63");   // the one typed on Edit Geolocale wins
        assertEquals("45.0, -13.01, 45.31, -12.63", ImageRowMaps.placeBox(mayotte));
        assertNull("a bioregion has no stored box", ImageRowMaps.placeBox(new org.calacademy.antweb.geolocale.Bioregion()));
        assertNull(ImageRowMaps.placeBox(null));
    }

    // ---- 2026-12-27 (Brian Fisher, 2026-12-26): the same choice on a taxon's Images tab (images.do)

    public void testTheRowsOfATaxonsImagesTab() {
        assertEquals("species", ImageRowMaps.rowsOf("genus"));
        assertEquals("genus", ImageRowMaps.rowsOf("subfamily"));
        assertEquals("specimen", ImageRowMaps.rowsOf("species"));
        assertEquals("specimen", ImageRowMaps.rowsOf("subspecies"));
        assertNull("the subfamilies of the family have no switch, as on a place", ImageRowMaps.rowsOf("family"));
        assertNull(ImageRowMaps.rowsOf(null));
    }

    /** The specimens of a species have the map of the specimen; the map of the species would be the same in every row. */
    public void testTheFourthImageOfATaxonsImagesTab() {
        for (String rank : new String[] {"genus", "subfamily"}) {
            assertEquals("map", ImageRowMaps.shownOnTaxon(rank, "a", "map"));
            assertEquals("specimen", ImageRowMaps.shownOnTaxon(rank, "a", "specimen"));
            assertEquals("label", ImageRowMaps.shownOnTaxon(rank, "a", null));
            assertEquals("Shot Head shows one image a name", "label", ImageRowMaps.shownOnTaxon(rank, "h", "map"));
        }
        assertEquals("specimen", ImageRowMaps.shownOnTaxon("species", "a", "specimen"));
        assertEquals("label", ImageRowMaps.shownOnTaxon("species", "a", "map"));
        assertEquals("label", ImageRowMaps.shownOnTaxon("family", "a", "specimen"));
    }

    public void testTheSpecimensOfATaxonInThePlaceOfThePageOrAnywhere() {
        assertEquals("sp.genus = 'eburopone' and sp.subfamily = 'dorylinae'",
            ImageRowMaps.taxonCondition("genus", "Dorylinae", "Eburopone", null));
        assertEquals("sp.genus = 'eburopone' and sp.subfamily = 'dorylinae' and sp.country = 'Madagascar'",
            ImageRowMaps.taxonCondition("genus", "dorylinae", "eburopone", "sp.country = 'Madagascar'"));
        assertEquals("sp.subfamily = 'dorylinae'", ImageRowMaps.taxonCondition("subfamily", "dorylinae", null, null));
        assertEquals("sp.genus = 'eburopone'", ImageRowMaps.taxonCondition("genus", null, "eburopone", null));
        assertNull("a species' rows are specimens, read by code", ImageRowMaps.taxonCondition("species", "dorylinae", "eburopone", null));
        assertNull("no name, no query over every specimen", ImageRowMaps.taxonCondition("genus", "dorylinae", " ", "sp.country = 'Madagascar'"));
        assertNull(ImageRowMaps.taxonCondition("subfamily", "", null, null));
        String quoted = ImageRowMaps.taxonCondition("genus", null, "x' or '1'='1", null);
        assertFalse("a quote of the address stays inside the text: " + quoted, quoted.contains("x' or"));
    }

    public void testTheGridOfTheMaps() {
        assertEquals(0.01, ImageRowMaps.grid(2), 0);
        assertEquals(0.1, ImageRowMaps.grid(1), 0);
        assertEquals(1.0, ImageRowMaps.grid(0), 0);
    }

    /** Review of #547: the maps of all of AntWeb start one step coarser, so a subfamily costs one query. */
    public void testTheGridTheMapsOfATaxonStartWith() {
        assertEquals(2, ImageRowMaps.finestOfTaxon("species", false));
        assertEquals(1, ImageRowMaps.finestOfTaxon("species", true));
        assertEquals(1, ImageRowMaps.finestOfTaxon("genus", false));
        assertEquals(0, ImageRowMaps.finestOfTaxon("genus", true));
    }
}
