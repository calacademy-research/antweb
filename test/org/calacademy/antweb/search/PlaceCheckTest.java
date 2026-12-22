package test.org.calacademy.antweb.search;

import java.util.Arrays;
import java.util.List;

import junit.framework.TestCase;

import org.calacademy.antweb.search.PlaceCheck;

/**
 * The check of the Places box before a search is sent (reviewers 2026-12-21): "Comoros, Madagasgar" searched Comoros
 * only and said nothing; "Georgia" searched the country and the state of the United States together. No database.
 */
public class PlaceCheckTest extends TestCase {

    private static final List<PlaceCheck.Place> PLACES = Arrays.asList(
        new PlaceCheck.Place("Madagascar", "country", "Madagascar"), new PlaceCheck.Place("Comoros", "country", "Madagascar"),
        new PlaceCheck.Place("Georgia", "country", "Western Asia"), new PlaceCheck.Place("Georgia", "adm1", "United States"),
        new PlaceCheck.Place("R\u00E9union", "country", "Madagascar"), new PlaceCheck.Place("California", "adm1", "United States"),
        new PlaceCheck.Place("Amazonas", "adm1", "Brazil"), new PlaceCheck.Place("Amazonas", "adm1", "Colombia"),
        new PlaceCheck.Place("Mali", "country", "Western Africa"), new PlaceCheck.Place("Bali", "adm1", "Indonesia"));

    public void testAKnownPlaceIsOk() {
        assertEquals("ok", PlaceCheck.check("Comoros", PLACES).status);
        assertEquals("ok", PlaceCheck.check(" california ", PLACES).status);
        assertEquals("ok", PlaceCheck.check("Reunion", PLACES).status);          // accents do not count, as in the search
        assertEquals("ok", PlaceCheck.check("Amazonas", PLACES).status);         // one kind of place: searched together, as before
    }

    public void testAMisspeltPlaceIsNamedWithTheNearestName() {
        PlaceCheck.Result r = PlaceCheck.check("Madagasgar", PLACES);
        assertEquals("none", r.status);
        assertEquals("Madagasgar", r.entry);
        assertEquals("Madagascar", r.nearest);
        PlaceCheck.Result far = PlaceCheck.check("Atlantis", PLACES);
        assertEquals("none", far.status);
        assertNull(far.nearest);
        assertEquals("Mali", PlaceCheck.check("Aali", PLACES).nearest);          // as close to Bali: the country comes first
    }

    public void testANameOfACountryAndAnAdm1AsksWhich() {
        PlaceCheck.Result r = PlaceCheck.check("georgia", PLACES);
        assertEquals("choice", r.status);
        assertEquals(2, r.choices.size());
        assertEquals("the country", r.choices.get(0).label);
        assertEquals("country:Georgia", r.choices.get(0).entry);
        assertEquals("Georgia, United States", r.choices.get(1).label);
        assertEquals("adm1:Georgia (United States)", r.choices.get(1).entry);
    }

    public void testAnEntryWithItsKindOrAFormerPlaceIsNotAskedAgain() {
        assertEquals("ok", PlaceCheck.check("country:Georgia", PLACES).status);
        assertEquals("ok", PlaceCheck.check("adm1:Georgia (United States)", PLACES).status);
        assertEquals("ok", PlaceCheck.check("adm2:Marin", PLACES).status);
        assertEquals("ok", PlaceCheck.check("Antsiranana", PLACES).status);      // a former province (FormerPlaces)
    }

    public void testEveryEntryOfTheBoxIsChecked() {
        List<PlaceCheck.Result> all = PlaceCheck.checkAll("Comoros, Madagasgar\nGeorgia", PLACES);
        assertEquals(3, all.size());
        assertEquals("ok", all.get(0).status);
        assertEquals("none", all.get(1).status);
        assertEquals("choice", all.get(2).status);
        assertTrue(PlaceCheck.checkAll(null, PLACES).isEmpty());
    }

    /** A name AntWeb no longer uses (not live) still passes, since specimens may carry it, but is never offered as
     *  the nearest name. */
    public void testAnOldNameIsKnownButNotOffered() {
        List<PlaceCheck.Place> places = new java.util.ArrayList<>(PLACES);
        places.add(new PlaceCheck.Place("Zaire", "country", "Middle Africa", false));
        assertEquals("ok", PlaceCheck.check("Zaire", places).status);
        assertNull(PlaceCheck.check("Zaite", places).nearest);
        assertEquals("Mali", PlaceCheck.check("Malli", places).nearest);
    }

    /** 2026-12-21 (review of #508, C4): "africa" in the Places box said "No place called africa" with no hint. A
     *  region, subregion or bioregion is named as what it is, with its name as AntWeb writes it, so the page can
     *  offer to search it (the search has region=, subregion= and bioregion=). A country or adm1 of the name wins. */
    public void testARegionOrBioregionIsNamedAsSuch() {
        List<PlaceCheck.Place> places = new java.util.ArrayList<>(PLACES);
        places.add(new PlaceCheck.Place("Africa", "region", null));
        places.add(new PlaceCheck.Place("Eastern Africa", "subregion", "Africa"));
        places.add(new PlaceCheck.Place("Malagasy", "bioregion", null));
        places.add(new PlaceCheck.Place("Madagascar", "subregion", "Africa"));
        PlaceCheck.Result r = PlaceCheck.check("africa", places);
        assertEquals("region", r.status);
        assertEquals("region", r.kind);
        assertEquals("Africa", r.name);
        assertEquals("subregion", PlaceCheck.check("Eastern africa", places).kind);
        assertEquals("bioregion", PlaceCheck.check("malagasy", places).kind);
        assertEquals("ok", PlaceCheck.check("Madagascar", places).status);
        // a misspelt country is not corrected to a region
        assertNull(PlaceCheck.check("Afrika", places).nearest);
    }
}
