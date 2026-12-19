package test.org.calacademy.antweb.search;

import java.util.Arrays;
import java.util.List;

import junit.framework.TestCase;

import org.calacademy.antweb.search.SmartSuggest;

/**
 * The smart search box (Brian Fisher, 2026-12-19, design brief Option A): one box that suggests names, places and
 * specimen codes as they are typed, grouped, each leading to its page, and "name in place" to the search of that
 * name there. SmartSuggest orders and groups what the name, place and code lookups found.
 */
public class SmartSuggestTest extends TestCase {

    private static final List<String> NAMES = Arrays.asList("Mystrium mysticum", "Mystrium", "Mystrium rogeri", "Camponotus madagascarensis");
    private static final List<String> PLACES = Arrays.asList("Madagascar", "Mahajanga", "Andohahela");

    /** As the lookups do: the entries that contain every word of the text, any case. */
    private static java.util.function.Function<String, List<String>> lookup(List<String> all) {
        return text -> {
            List<String> out = new java.util.ArrayList<>();
            for (String e : all) {
                boolean every = true;
                for (String w : text.toLowerCase().split(" ")) every &= e.toLowerCase().contains(w);
                if (every) out.add(e);
            }
            return out;
        };
    }

    private static SmartSuggest build(String q, List<String> codes) {
        return SmartSuggest.build(q, lookup(NAMES), lookup(PLACES), codes);
    }

    public void testNamesThatStartWithTheWordsComeFirstShortestFirst() {
        List<SmartSuggest.Item> names = build("Myst", List.of()).names;
        assertEquals("Mystrium", names.get(0).label);
        assertEquals("description.do?taxonName=Mystrium", names.get(0).url);
    }

    public void testANameAndAPlaceTogetherSuggestTheNameInThePlace() {
        SmartSuggest s = build("Mystrium Madagascar", List.of());
        assertFalse(s.combos.isEmpty());
        assertEquals("Mystrium in Madagascar", s.combos.get(0).label);
        assertTrue(s.combos.get(0).url, s.combos.get(0).url.contains("places=Madagascar"));
        assertEquals("Mystrium in Madagascar", build("Mystrium in Madagascar", List.of()).combos.get(0).label);
    }

    public void testACodeLeadsToItsSpecimenPage() {
        SmartSuggest s = build("casent0001069", List.of("casent0001069"));
        assertTrue(SmartSuggest.looksLikeCode("casent0001069"));
        assertFalse(SmartSuggest.looksLikeCode("Mystrium"));
        assertEquals("specimen.do?code=casent0001069", s.codes.get(0).url);
        assertEquals("CASENT0001069", s.codes.get(0).label);
    }

    public void testEachGroupIsShortAndPlacesLinkToTheirPage() {
        SmartSuggest s = build("a", List.of());
        assertTrue(s.names.size() <= SmartSuggest.PER_GROUP && s.places.size() <= SmartSuggest.PER_GROUP);
        assertEquals("place.do?placeName=Madagascar", build("Mad", List.of()).places.get(0).url);
        assertTrue(build("   ", List.of()).isEmpty());
    }

    /** Group order (Brian Fisher 19 Dec, eye check): "madag" is a place before it is the end of a species name, so
     *  the group whose first entry starts with the text comes first; codes first for a code; combos always first. */
    public void testGroupOrder() {
        assertEquals(Arrays.asList("combo", "place", "name", "code"),
            SmartSuggest.groupOrder("madag", Arrays.asList("Metapone madagascarica"), Arrays.asList("Madagascar")));
        assertEquals(Arrays.asList("combo", "name", "place", "code"),
            SmartSuggest.groupOrder("campon", Arrays.asList("Camponotus"), Arrays.asList("Campo Grande")));
        assertEquals(Arrays.asList("combo", "code", "name", "place"),
            SmartSuggest.groupOrder("casent0103", Arrays.asList(), Arrays.asList()));
    }
}
