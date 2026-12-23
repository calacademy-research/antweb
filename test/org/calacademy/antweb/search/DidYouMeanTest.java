package test.org.calacademy.antweb.search;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import junit.framework.TestCase;

import org.calacademy.antweb.search.DidYouMean;
import org.calacademy.antweb.search.PlaceCheck;

/**
 * "Did you mean ...?" on the not-found page of the header search box (review of #508, 2026-12-21, B3): "Madagscar"
 * and Enter said only "Nothing in AntWeb matches Madagscar." The close names are found as the Places box of the
 * search page finds them (PlaceCheck), for places and for taxon names. No database.
 */
public class DidYouMeanTest extends TestCase {

    private static final List<PlaceCheck.Place> PLACES = Arrays.asList(
        new PlaceCheck.Place("Madagascar", "country", "Madagascar"), new PlaceCheck.Place("California", "adm1", "United States"),
        new PlaceCheck.Place("Mali", "country", "Western Africa"));
    private static final List<String> GENERA = Arrays.asList("Camponotus", "Mystrium", "Pheidole");
    private static final List<String> NAMES = Arrays.asList("Mystrium", "Mystrium rogeri", "Mystrium mysticum", "Mystrium voeltzkowi", "Camponotus hova");

    private static List<String> lookup(String text) {
        List<String> out = new ArrayList<>();
        for (String n : NAMES) if (n.toLowerCase().contains(text.toLowerCase().trim())) out.add(n);
        return out;
    }

    private static List<DidYouMean.Suggestion> of(String typed) {
        return DidYouMean.of(typed, PLACES, GENERA, DidYouMeanTest::lookup);
    }

    public void testAMisspeltCountryIsOffered() {
        List<DidYouMean.Suggestion> s = of("Madagscar");
        assertEquals(1, s.size());
        assertEquals("Madagascar", s.get(0).label);
        assertEquals("place.do?placeName=Madagascar", s.get(0).url);
    }

    public void testAMisspeltAdm1IsOfferedWithItsCountry() {
        List<DidYouMean.Suggestion> s = of("Califronia");
        assertEquals("California, United States", s.get(0).label);
        assertEquals("place.do?placeName=California%2C+United+States", s.get(0).url);
    }

    public void testAMisspeltGenusAndSpeciesAreOffered() {
        assertEquals("Camponotus", of("Camponotis").get(0).label);
        assertEquals("description.do?taxonName=Camponotus", of("Camponotis").get(0).url);
        assertEquals("Mystrium mysticum", of("mystrium mysticm").get(0).label);
        assertEquals("Mystrium rogeri", of("Mystrum rogerii").get(0).label);       // the genus and the species misspelt
        assertEquals("description.do?taxonName=Mystrium+rogeri", of("Mystrum rogerii").get(0).url);
        assertEquals("Mystrium", of("Mystrum zzzzzzzzz").get(0).label);           // no close species: the genus
    }

    public void testNothingCloseGivesNothing() {
        assertTrue(of("zzzzqq").isEmpty());
        assertTrue(of("").isEmpty());
        assertTrue(of(null).isEmpty());
        assertEquals("", DidYouMean.html(of("zzzzqq"), "https://www.antweb.org"));
    }

    public void testTheSentenceLinksEachNameEscaped() {
        assertEquals(" Did you mean <a id=\"did_you_mean_1\" href=\"https://www.antweb.org/place.do?placeName=Madagascar\">Madagascar</a>?",
            DidYouMean.html(of("Madagscar"), "https://www.antweb.org"));
        List<DidYouMean.Suggestion> two = Arrays.asList(new DidYouMean.Suggestion("A <b>", "x.do?a=1&b=2"), new DidYouMean.Suggestion("C", "c.do"));
        assertEquals(" Did you mean <a id=\"did_you_mean_1\" href=\"/x.do?a=1&amp;b=2\">A &lt;b&gt;</a> or <a id=\"did_you_mean_2\" href=\"/c.do\">C</a>?",
            DidYouMean.html(two, ""));
    }

    /** Brian Fisher, 2026-12-23: a place and then a name ("Madagascar Mystrium") is read as a name and then a place
     *  is. With a word misspelt the genus is offered as for the other order ("Mystrium Madagscar": Mystrium). */
    public void testAPlaceAndThenAMisspeltNameOffersTheGenusAsTheOtherOrderDoes() {
        assertEquals("Mystrium", of("Mystrum Madagascar").get(0).label);          // as before
        assertEquals("Mystrium", of("Mystrium Madagscar").get(0).label);          // as before
        assertEquals(1, of("Madagascar Mystrum").size());
        assertEquals("Mystrium", of("Madagascar Mystrum").get(0).label);
        assertEquals("description.do?taxonName=Mystrium", of("Madagascar Mystrum").get(0).url);
        assertEquals("Mystrium", of("Madagscar Mystrium").get(0).label);
        assertTrue(of("Madagascar zzzzqq").isEmpty());
    }
}
