package test.org.calacademy.antweb.geolocale;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;

import junit.framework.TestCase;

import org.calacademy.antweb.geolocale.Bioregion;

/**
 * The line of places on a bioregion's page (Brian Fisher, 31 Dec 2026, D-761): every valid country and territory is
 * named, under "Countries and territories"; a place whose own page is not published is plain text, a place with a
 * page is a link. Found on Malagasy, where the chart had Chagos Islands and the line of countries did not.
 */
public class BioregionPlacesTest extends TestCase {

    private static Bioregion malagasy(String... withoutPage) {
        Bioregion b = new Bioregion();
        b.setCountries(new ArrayList<>(Arrays.asList("Chagos Islands", "Comoros", "Madagascar")));
        b.setCountriesWithoutPage(new HashSet<>(Arrays.asList(withoutPage)));
        return b;
    }

    public void testAPlaceWithoutAPageIsPlainTextAndTheOthersAreLinks() {
        String line = malagasy("Chagos Islands").getChildrenListDisplay("live", "overview", "country");
        assertTrue(line, line.contains("<span class=\"place-without-page\">Chagos Islands</span>"));
        assertFalse(line, line.contains("country.do?name=Chagos"));
        assertTrue(line, line.matches("(?s).*<a href='[^']*/country\\.do\\?name=Madagascar'>Madagascar</a>.*"));
        assertTrue(line, line.matches("(?s).*<a href='[^']*/country\\.do\\?name=Comoros'>Comoros</a>.*"));
        assertFalse(line, line.contains(">Madagascar</span>"));
    }

    public void testTheHeadingAndEveryPlaceInOrder() {
        String line = malagasy("Chagos Islands").getChildrenListDisplay("live", "overview", "country");
        assertTrue(line, line.startsWith("<br><b>Countries and territories:</b> "));
        assertFalse(line, line.contains("<b>Countries:</b>"));
        int chagos = line.indexOf("Chagos Islands"), comoros = line.indexOf(">Comoros<"), mada = line.indexOf(">Madagascar<");
        assertTrue(line, chagos > 0 && chagos < comoros && comoros < mada);
        assertEquals(line, 2, line.split(", ").length - 1);
    }

    public void testOnceItsPageIsPublishedThePlaceIsALink() {
        String line = malagasy().getChildrenListDisplay("live", "overview", "country");
        assertFalse(line, line.contains("place-without-page"));
        assertTrue(line, line.contains("/country.do?name=Chagos"));
    }

    public void testNoSetMeansEveryPlaceIsALinkAndANameIsEscaped() {
        Bioregion b = new Bioregion();
        b.setCountries(new ArrayList<>(Arrays.asList("A<b>", "C\u00f4te d'Ivoire")));
        b.setCountriesWithoutPage(null);
        String line = b.getChildrenListDisplay("live", "overview", "country");
        assertFalse(line, line.contains("A<b>"));
        assertTrue(line, line.contains("A&lt;b&gt;"));
        b.setCountriesWithoutPage(new HashSet<>(Arrays.asList("A<b>")));
        line = b.getChildrenListDisplay("live", "overview", "country");
        assertTrue(line, line.contains("<span class=\"place-without-page\">A&lt;b&gt;</span>"));
    }

    public void testABioregionWithoutPlacesHasNoLine() {
        Bioregion b = new Bioregion();
        b.setCountries(new ArrayList<>());
        assertEquals("", b.getChildrenListDisplay("live", "overview", "country"));
    }
}
