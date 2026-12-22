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

    /** Reviewers 2026-12-21: Enter opened the first suggestion ("campon" the genus Camponotus, the partial code
     *  "CASENT000596" the specimen CASENT0005960). Only what was typed exactly (any case, spaces around) is opened at
     *  once; anything else gets the page that lists the matches. */
    public void testOnlyAnExactNameOrPlaceOrCodeIsOpenedAtOnce() {
        assertNull(build("Myst", List.of()).direct());
        assertNull(build("casent000106", List.of("casent0001069", "casent0001060")).direct());
        assertEquals("description.do?taxonName=Mystrium", build("  mystrium ", List.of()).direct().url);
        assertEquals("description.do?taxonName=Mystrium+rogeri", build("MYSTRIUM  ROGERI", List.of()).direct().url);
        assertEquals("place.do?placeName=Madagascar", build("madagascar", List.of()).direct().url);
        assertEquals("specimen.do?code=casent0001069", build("CASENT0001069", List.of("casent0001069", "casent00010691")).direct().url);
        assertEquals("Mystrium in Madagascar", build("mystrium in madagascar", List.of()).direct().label);
        assertNull(build("zzzzqq", List.of()).direct());
    }

    /** The page that lists the matches shows more of each kind than the box does. */
    public void testTheListPageShowsMoreThanTheBox() {
        List<String> many = new java.util.ArrayList<>(), codes = new java.util.ArrayList<>();
        for (int i = 10; i < 40; i++) { many.add("Camponotus sp" + i); codes.add("casent00059" + i); }
        assertEquals(SmartSuggest.PER_GROUP, SmartSuggest.build("campon", lookup(many), lookup(PLACES), codes).names.size());
        SmartSuggest list = SmartSuggest.build("campon", lookup(many), lookup(PLACES), codes, 50);
        assertEquals(30, list.names.size());
        assertEquals(30, list.codes.size());
    }

    /** Reviewers 2026-12-21: a code typed with a space as printed on labels, "CASENT 0005966", found nothing
     *  ("Specimen:casent 0005966 is not in the AntWeb database"). The text without its spaces is tried as a code. */
    public void testACodeTypedWithASpaceIsThatCode() {
        assertEquals("casent0005966", SmartSuggest.codeText("CASENT 0005966"));
        assertEquals("casent0005966", SmartSuggest.codeText("  casent0005966 "));
        assertNull(SmartSuggest.codeText("Mystrium rogeri"));
        assertNull(SmartSuggest.codeText(null));
        SmartSuggest s = build("CASENT 0005966", List.of("casent0005966", "casent00059660"));
        assertEquals("CASENT0005966", s.codes.get(0).label);
        assertEquals("specimen.do?code=casent0005966", s.direct().url);
        assertNull(build("CASENT 000596", List.of("casent0005960", "casent0005966")).direct());
        assertEquals(Arrays.asList("combo", "code", "name", "place"),
            SmartSuggest.groupOrder("CASENT 0005966", Arrays.asList(), Arrays.asList()));
    }

    /** Reviewers 2026-12-21: the names were ordered by length alone, so a species with a short epithet came before
     *  a genus with a longer name ("las": Lasius ab before Lasiophanes). Genera (one word) come before species. */
    public void testGeneraComeBeforeSpecies() {
        List<String> all = Arrays.asList("Lasius ab", "Lasius niger", "Lasiophanes", "Lasius", "Acropyga lasia");
        List<SmartSuggest.Item> names = SmartSuggest.build("las", lookup(all), lookup(PLACES), List.of()).names;
        List<String> labels = new java.util.ArrayList<>();
        for (SmartSuggest.Item i : names) labels.add(i.label);
        assertEquals(Arrays.asList("Lasius", "Lasiophanes", "Lasius ab", "Lasius niger", "Acropyga lasia"), labels);
    }

    /** 2026-12-21 (review of #508, C7): "rogeri" listed 42 Rogeria names before the species named rogeri, and the
     *  list was cut at 50. A species whose epithet is the typed word exactly comes first. */
    public void testSpeciesNamedExactlyAsTypedComeFirst() {
        List<String> all = new java.util.ArrayList<>(Arrays.asList("Rogeria", "Rogeria alzatei", "Rogeria belti", "Mystrium rogeri", "Rogeria rogeri x", "Camponotus rogeri"));
        List<SmartSuggest.Item> names = SmartSuggest.build("rogeri", lookup(all), lookup(PLACES), List.of(), 50).names;
        assertEquals("Mystrium rogeri", names.get(0).label);      // among them the shorter name first, as everywhere
        assertEquals("Camponotus rogeri", names.get(1).label);
        assertEquals("Rogeria", names.get(2).label);
        // the genus typed in full is still first among its species
        assertEquals("Mystrium", build("Mystrium", List.of()).names.get(0).label);
    }
}
