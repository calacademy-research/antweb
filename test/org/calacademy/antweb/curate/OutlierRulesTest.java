package test.org.calacademy.antweb.curate;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;

import junit.framework.TestCase;

import org.calacademy.antweb.curate.OutlierRules;
import org.calacademy.antweb.curate.OutlierRules.Outlier;
import org.calacademy.antweb.curate.OutlierRules.Place;

/**
 * Species distribution outliers (Brian Fisher, proposal of 2026-12-11; start 1,000 km and 10 specimens): a specimen
 * is proposed for review when it is far from the species' other records, its country is not in the species' known
 * distribution, and the species is not introduced there. The rules are tested here on made-up records; the fixed
 * example is CASENT8364515, Aphaenogaster occidentalis (western North America) from Pinecrest, Florida.
 */
public class OutlierRulesTest extends TestCase {

    private static Place place(String key, Double lat, Double lon, String country, String bioregion, int specimens) {
        return new Place(key, lat, lon, country, bioregion, specimens);
    }

    /** Aphaenogaster occidentalis: western records and one in Florida. */
    private static List<Place> occidentalis() {
        return new ArrayList<>(Arrays.asList(
            place("ca1", 38.5, -121.7, "United States", "Nearctic", 40),
            place("ca2", 37.9, -122.3, "United States", "Nearctic", 25),
            place("or1", 44.0, -121.3, "United States", "Nearctic", 12),
            place("bc1", 49.3, -123.1, "Canada", "Nearctic", 6),
            place("fl1", 25.76, -80.68, "United States", "Nearctic", 1)));
    }

    public void testDistanceInKilometres() {
        assertEquals(0.0, OutlierRules.km(10, 20, 10, 20), 0.001);
        // San Francisco to New York, about 4,130 km
        assertEquals(4130, OutlierRules.km(37.77, -122.42, 40.71, -74.01), 25);
        // across the date line: 1 degree of longitude at the equator, about 111 km
        assertEquals(222.4, OutlierRules.km(0, 179, 0, -179), 1);
    }

    public void testAFarRecordIsAnOutlier() {
        List<Outlier> found = OutlierRules.find(occidentalis(), new HashSet<>(), new HashSet<>(), 1000, 10);
        assertEquals(1, found.size());
        Outlier o = found.get(0);
        assertEquals("fl1", o.place.key);
        assertEquals(OutlierRules.FAR, o.reason);
        assertEquals("ca1", o.nearest.key);   // the nearest western record (Davis, further east than Berkeley)
        assertTrue(o.km > 3500 && o.km < 4200);
    }

    public void testTwoFarPlacesNextToEachOtherAreNotOutliers() {
        // a second locality 30 km away: the species has two places there, each the other's neighbour
        List<Place> places = occidentalis();
        places.add(place("fl2", 25.5, -80.5, "United States", "Nearctic", 3));
        assertEquals(0, OutlierRules.find(places, new HashSet<>(), new HashSet<>(), 1000, 10).size());
    }

    public void testACountryOfTheKnownDistributionIsNotAnOutlier() {
        List<Place> places = occidentalis();
        places.add(place("mx1", 19.4, -99.1, "Mexico", "Neotropical", 1));   // far from all (about 3,000 km)
        List<Outlier> found = OutlierRules.find(places, new HashSet<>(Arrays.asList("Mexico")), new HashSet<>(), 1000, 10);
        assertEquals(1, found.size());
        assertEquals("fl1", found.get(0).place.key);
    }

    /**
     * The fixed example with the data as AntWeb has them: AntCat's type locality of Aphaenogaster occidentalis is in
     * the United States, and so is Florida. A known country cannot explain a record whose nearest other record is in
     * that same country and still more than the distance away (the country holds both the range and the outlier), so
     * the Florida record is found. (Until 2026-12-16 a known country explained every record in it, and the example
     * that must be found was not.)
     */
    public void testAKnownCountryDoesNotExplainARecordFarFromTheOthersInThatCountry() {
        List<Outlier> found = OutlierRules.find(occidentalis(), new HashSet<>(Arrays.asList("united states")), new HashSet<>(), 1000, 10);
        assertEquals(1, found.size());
        assertEquals("fl1", found.get(0).place.key);
        assertEquals(OutlierRules.FAR, found.get(0).reason);
        // the nearest other record in another country: the known country explains it (described from Canada, say)
        List<Place> places = new ArrayList<>(Arrays.asList(
            place("ca1", 38.5, -121.7, "United States", "Nearctic", 40), place("yt1", 64.0, -139.4, "Canada", "Nearctic", 1)));
        assertEquals(0, OutlierRules.find(places, new HashSet<>(Arrays.asList("Canada")), new HashSet<>(), 1000, 10).size());
        // without coordinates a known country explains the record, whatever the bioregion
        places = occidentalis();
        places.add(place("x1", null, null, "Kenya", "Afrotropical", 1));
        found = OutlierRules.find(places, new HashSet<>(Arrays.asList("Kenya")), new HashSet<>(), 1000, 10);
        assertEquals(1, found.size());
        assertEquals("fl1", found.get(0).place.key);
    }

    public void testAnIntroducedSpeciesIsNotAnOutlierThere() {
        List<Outlier> found = OutlierRules.find(occidentalis(), new HashSet<>(), new HashSet<>(Arrays.asList("United States")), 1000, 10);
        assertEquals(0, found.size());
    }

    public void testWithoutCoordinatesTheOnlyRecordOfABioregionIsAnOutlier() {
        List<Place> places = occidentalis();
        places.add(place("x1", null, null, "Kenya", "Afrotropical", 1));
        List<Outlier> found = OutlierRules.find(places, new HashSet<>(), new HashSet<>(), 1000, 10);
        assertEquals(2, found.size());
        Outlier kenya = found.get(0).place.key.equals("x1") ? found.get(0) : found.get(1);
        assertEquals(OutlierRules.ONLY_IN_BIOREGION, kenya.reason);
        assertNull(kenya.nearest);
        // two specimens there are not "the only specimen"; and a species with fewer than 10 elsewhere is too little to judge
        places.set(places.size() - 1, place("x1", null, null, "Kenya", "Afrotropical", 2));
        assertEquals(1, OutlierRules.find(places, new HashSet<>(), new HashSet<>(), 1000, 10).size());
        List<Place> few = new ArrayList<>(Arrays.asList(
            place("a", null, null, "Kenya", "Afrotropical", 1), place("b", null, null, "Peru", "Neotropical", 9)));
        assertEquals(0, OutlierRules.find(few, new HashSet<>(), new HashSet<>(), 1000, 10).size());
    }

    public void testASpeciesWithOnePlaceHasNoOutlier() {
        List<Place> one = new ArrayList<>(Arrays.asList(place("a", 1.0, 1.0, "Gabon", "Afrotropical", 30)));
        assertEquals(0, OutlierRules.find(one, new HashSet<>(), new HashSet<>(), 1000, 10).size());
    }

    public void testAFarPlaceWithManySpecimensIsStillListedOnce() {
        // the main population is the larger side: of two places 4,000 km apart the smaller one is the outlier
        List<Place> two = new ArrayList<>(Arrays.asList(
            place("west", 38.5, -121.7, "United States", "Nearctic", 40), place("east", 25.76, -80.68, "United States", "Nearctic", 2)));
        List<Outlier> found = OutlierRules.find(two, new HashSet<>(), new HashSet<>(), 1000, 10);
        assertEquals(1, found.size());
        assertEquals("east", found.get(0).place.key);
    }
}
