package test.org.calacademy.antweb.curate;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import junit.framework.TestCase;

import org.calacademy.antweb.curate.OutlierRules;
import org.calacademy.antweb.curate.OutlierRules.Outlier;
import org.calacademy.antweb.curate.OutlierRules.Place;

/**
 * Species distribution outliers (Brian Fisher, proposal of 2026-12-11; rule of 2026-12-17): a specimen is proposed
 * for review when it lies far outside the species' other records, measured against the species' own range, and the
 * species is not introduced there. The country plays no part ("If a species is not known to be introduced, any record
 * far from another should be highlighted", Brian 2026-12-17). Tested on made-up records; the fixed example is
 * CASENT8364515, Aphaenogaster occidentalis (western North America) from Pinecrest, Florida.
 */
public class OutlierRulesTest extends TestCase {

    private static final Set<String> NONE = new HashSet<>();

    private static Place place(String key, Double lat, Double lon, String country, String bioregion, int specimens) {
        return new Place(key, lat, lon, country, bioregion, specimens);
    }

    private static List<Outlier> find(List<Place> places) {
        return OutlierRules.find(places, NONE, 1000, 10);
    }

    private static List<String> keys(List<Outlier> found) {
        List<String> keys = new ArrayList<>();
        for (Outlier o : found) keys.add(o.place.key);
        return keys;
    }

    /** Aphaenogaster occidentalis: western records (five sites) and one in Florida. */
    private static List<Place> occidentalis() {
        return new ArrayList<>(Arrays.asList(
            place("ca1", 38.5, -121.7, "United States", "Nearctic", 40),
            place("ca2", 37.9, -122.3, "United States", "Nearctic", 25),
            place("or1", 44.0, -121.3, "United States", "Nearctic", 12),
            place("wa1", 47.6, -122.3, "United States", "Nearctic", 5),
            place("bc1", 49.3, -123.1, "Canada", "Nearctic", 6),
            place("fl1", 25.76, -80.68, "United States", "Nearctic", 1)));
    }

    /** A species of eastern Madagascar: ten sites about 55 km apart along 500 km, from -24.0 to -19.5 at longitude 47. */
    private static List<Place> endemic() {
        List<Place> places = new ArrayList<>();
        for (int i = 0; i < 10; i++) places.add(place("mg" + i, -24.0 + 0.5 * i, 47.0, "Madagascar", "Malagasy", 3));
        return places;
    }

    /** A widespread species: twelve sites about 555 km apart along 6,100 km of the equator, longitude -75 to -20. */
    private static List<Place> widespread() {
        List<Place> places = new ArrayList<>();
        for (int i = 0; i < 12; i++) places.add(place("w" + i, 0.0, -75.0 + 5.0 * i, "Brazil", "Neotropical", 4));
        return places;
    }

    public void testDistanceInKilometres() {
        assertEquals(0.0, OutlierRules.km(10, 20, 10, 20), 0.001);
        // San Francisco to New York, about 4,130 km
        assertEquals(4130, OutlierRules.km(37.77, -122.42, 40.71, -74.01), 25);
        // across the date line: 1 degree of longitude at the equator, about 111 km
        assertEquals(222.4, OutlierRules.km(0, 179, 0, -179), 1);
    }

    public void testTheFixedExampleIsFoundWhateverItsCountry() {
        // Florida is in the United States, where the species was described and has its range: the country says nothing
        List<Outlier> found = find(occidentalis());
        assertEquals(Arrays.asList("fl1"), keys(found));
        Outlier o = found.get(0);
        assertEquals(OutlierRules.FAR, o.reason);
        assertEquals("ca1", o.nearest.key);   // the nearest western record (Davis, further east than Berkeley)
        assertTrue(o.km > 3500 && o.km < 4200);
    }

    /** The distance is measured against the species' own range: 600 km is far for a species whose range is 500 km long. */
    public void testARecordFarForANarrowRangeIsFoundBelowAThousandKilometres() {
        List<Place> places = endemic();
        places.add(place("north", -14.0, 47.0, "Madagascar", "Malagasy", 1));   // about 610 km north of the last site
        List<Outlier> found = find(places);
        assertEquals(Arrays.asList("north"), keys(found));
        assertEquals("mg9", found.get(0).nearest.key);
        assertEquals(611, found.get(0).km, 5);
    }

    /** No range is so narrow that less than 500 km is far (Brian, 2026-12-17: start with the extremes; 300 km until then). */
    public void testARecordLessThanFiveHundredKilometresOutIsNotFound() {
        List<Place> places = endemic();
        places.add(place("near", -15.5, 47.0, "Madagascar", "Malagasy", 1));   // about 445 km north of the last site
        assertEquals(0, find(places).size());
        places.set(places.size() - 1, place("far", -14.8, 47.0, "Madagascar", "Malagasy", 1));   // about 523 km
        assertEquals(Arrays.asList("far"), keys(find(places)));
        assertEquals(500.0, OutlierRules.MIN_SCALED_KM, 0.001);
    }

    /** For a widespread species 1,200 km is within its normal spread (half its width is more). */
    public void testARecordWithinTheSpreadOfAWidespreadSpeciesIsNotFound() {
        List<Place> places = widespread();
        places.add(place("edge", 0.0, -9.0, "Brazil", "Neotropical", 1));   // about 1,220 km beyond the last site
        assertEquals(0, find(places).size());
        places.set(places.size() - 1, place("far", 0.0, 25.0, "Gabon", "Afrotropical", 1));   // about 5,000 km beyond
        assertEquals(Arrays.asList("far"), keys(find(places)));
    }

    /** Two wrong records next to each other do not excuse one another: the group is far, so both are proposed. */
    public void testTwoFarPlacesNextToEachOtherAreBothFound() {
        List<Place> places = endemic();
        places.add(place("n1", -13.0, 49.0, "Madagascar", "Malagasy", 1));
        places.add(place("n2", -13.1, 49.1, "Madagascar", "Malagasy", 2));
        List<Outlier> found = find(places);
        assertEquals(Arrays.asList("n1", "n2"), keys(found));
        assertEquals("the distance to the nearest record outside the group", "mg9", found.get(0).nearest.key);
        assertEquals("mg9", found.get(1).nearest.key);
        assertTrue(found.get(0).km > 700 && found.get(1).km > 700);
    }

    /** A second population is not an outlier: a far group with more than a fifth of the species' places is left alone. */
    public void testALargeFarGroupIsASecondPopulationNotAnOutlier() {
        List<Place> places = endemic();
        for (int i = 0; i < 4; i++) places.add(place("s" + i, -13.0 + 0.3 * i, 49.0, "Madagascar", "Malagasy", 1));
        assertEquals("4 of 14 places", 0, find(places).size());
    }

    /** The main population is where most specimens are, not where most places are. */
    public void testTheMainPopulationIsTheGroupWithMostSpecimens() {
        List<Place> places = endemic();                                   // 10 places, 30 specimens
        places.add(place("big", -13.0, 49.0, "Madagascar", "Malagasy", 200));
        List<Outlier> found = find(places);
        assertEquals("one place with 200 specimens is the main group; the ten are too many to be outliers", 0, found.size());
    }

    public void testAnIntroducedSpeciesIsNotAnOutlierThere() {
        Set<String> introduced = new HashSet<>(Arrays.asList("united states"));
        assertEquals(0, OutlierRules.find(occidentalis(), introduced, 1000, 10).size());
        List<Place> places = occidentalis();
        places.add(place("hi1", 21.3, -157.9, "Hawaii", "Oceania", 2));
        assertEquals("introduced in Hawaii: Florida is still found", Arrays.asList("fl1"),
            keys(OutlierRules.find(places, new HashSet<>(Arrays.asList("Hawaii")), 1000, 10)));
    }

    /** A species introduced in Tanzania (twelve sites, 120 specimens) and native in southern Madagascar (two places). */
    private static List<Place> introducedAndNative() {
        List<Place> places = new ArrayList<>();
        for (int i = 0; i < 12; i++) places.add(place("tz" + i, -10.0 + 0.5 * i, 39.0, "Tanzania", "Afrotropical", 10));
        places.add(place("mgA", -24.0, 47.0, "Madagascar", "Malagasy", 5));
        places.add(place("mgB", -23.9, 47.0, "Madagascar", "Malagasy", 5));
        return places;
    }

    /**
     * The range is built from the places where the species is not introduced: a large introduced population is not the
     * main population, so the native records far from it are not outliers.
     */
    public void testALargeIntroducedPopulationDoesNotMakeTheNativeRecordsOutliers() {
        Set<String> introduced = new HashSet<>(Arrays.asList("Tanzania"));
        assertEquals(0, OutlierRules.find(introducedAndNative(), introduced, 1000, 10).size());
    }

    /** A far record where the species is not introduced is judged against the native places only. */
    public void testAFarRecordIsJudgedAgainstTheNativePlacesOnly() {
        Set<String> introduced = new HashSet<>(Arrays.asList("Tanzania"));
        List<Place> places = introducedAndNative();
        places.add(place("ke", -2.5, 39.0, "Kenya", "Afrotropical", 1));   // 280 km from the introduced records, 2,500 km from the native
        List<Outlier> found = OutlierRules.find(places, introduced, 1000, 10);
        assertEquals(Arrays.asList("ke"), keys(found));
        assertEquals(OutlierRules.FAR, found.get(0).reason);
        assertEquals("the nearest native place, not the nearer introduced one", "mgB", found.get(0).nearest.key);
        assertTrue("" + found.get(0).km, found.get(0).km > 2300 && found.get(0).km < 2700);
    }

    /** Fewer than five sites say too little about the range: there the fixed distance (1,000 km) decides. */
    public void testWithFewSitesTheFixedDistanceDecides() {
        List<Place> two = new ArrayList<>(Arrays.asList(
            place("west", 38.5, -121.7, "United States", "Nearctic", 40), place("east", 25.76, -80.68, "United States", "Nearctic", 2)));
        List<Outlier> found = find(two);
        assertEquals("of two places 4,000 km apart the smaller is the outlier", Arrays.asList("east"), keys(found));
        assertEquals("west", found.get(0).nearest.key);

        List<Place> three = new ArrayList<>(Arrays.asList(
            place("a", -24.0, 47.0, "Madagascar", "Malagasy", 5), place("b", -23.5, 47.0, "Madagascar", "Malagasy", 5),
            place("c", -17.0, 47.0, "Madagascar", "Malagasy", 1)));   // about 720 km from b
        assertEquals("720 km is under the fixed distance", 0, find(three).size());
        assertEquals(5, OutlierRules.MIN_SITES);
    }

    /** Places within 50 km of each other are one collecting site: many places at one site do not make a range. */
    public void testManyPlacesAtOneSiteAreOneSite() {
        List<Place> places = new ArrayList<>();
        for (int i = 0; i < 8; i++) places.add(place("p" + i, -24.0 + 0.01 * i, 47.0, "Madagascar", "Malagasy", 2));   // one site
        places.add(place("c", -17.0, 47.0, "Madagascar", "Malagasy", 1));   // about 770 km away: two sites, the fixed rule
        assertEquals(0, find(places).size());
    }

    public void testWithoutCoordinatesTheOnlyRecordOfABioregionIsAnOutlier() {
        List<Place> places = occidentalis();
        places.add(place("x1", null, null, "Kenya", "Afrotropical", 1));
        List<Outlier> found = find(places);
        assertEquals(2, found.size());
        Outlier kenya = found.get(0).place.key.equals("x1") ? found.get(0) : found.get(1);
        assertEquals(OutlierRules.ONLY_IN_BIOREGION, kenya.reason);
        assertNull(kenya.nearest);
        // two specimens there are not "the only specimen"; and a species with fewer than 10 elsewhere is too little to judge
        places.set(places.size() - 1, place("x1", null, null, "Kenya", "Afrotropical", 2));
        assertEquals(1, find(places).size());
        List<Place> few = new ArrayList<>(Arrays.asList(
            place("a", null, null, "Kenya", "Afrotropical", 1), place("b", null, null, "Peru", "Neotropical", 9)));
        assertEquals(0, find(few).size());
    }

    public void testASpeciesWithOnePlaceHasNoOutlier() {
        List<Place> one = new ArrayList<>(Arrays.asList(place("a", 1.0, 1.0, "Gabon", "Afrotropical", 30)));
        assertEquals(0, find(one).size());
    }

    public void testTheWidthOfARangeIsTheThirdQuartileOfTheDistancesBetweenItsSites() {
        // four sites on the equator at 0, 1, 2 and 3 degrees: distances 111 (x3), 222 (x2), 334 (x1); third quartile 222
        assertEquals(222.4, OutlierRules.quartile3(new double[] {111.2, 222.4, 111.2, 333.6, 222.4, 111.2}), 0.01);
        assertEquals(0.0, OutlierRules.quartile3(new double[] {}), 0.001);
        assertEquals(7.0, OutlierRules.quartile3(new double[] {7.0}), 0.001);
        assertEquals("between the two", 8.5, OutlierRules.quartile3(new double[] {4.0, 10.0}), 0.001);
    }
}
