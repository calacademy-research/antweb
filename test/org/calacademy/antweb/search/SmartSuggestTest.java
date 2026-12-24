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

    private static final List<String> OCHETELLUS = Arrays.asList("Ochetellus vinsoni", "Ochetellus glaber sommeri", "Ochetellus",
        "Ochetellus glaber", "Ochetellus sororis", "Ochetellus democles", "Ochetellus glaber clarithorax", "Ochetellus epinotalis",
        "Ochetellus flavipes", "Ochetellus punctatissimus", "Ochetellus glaber consimilis");

    private static List<String> labels(List<SmartSuggest.Item> items) {
        List<String> labels = new java.util.ArrayList<>();
        for (SmartSuggest.Item i : items) labels.add(i.label);
        return labels;
    }

    /** A user, 2026-12-21: "I don't like that sub-species names don't show when you type in the genus." The names
     *  were ordered by length, so a name of three words was never among the first six. After the genus, its species
     *  and subspecies come together by the alphabet, a subspecies directly after its species. */
    public void testSpeciesAndSubspeciesOfAGenusComeTogetherByTheAlphabet() {
        SmartSuggest s = SmartSuggest.build("ochetellus", lookup(OCHETELLUS), lookup(PLACES), List.of());
        assertEquals(Arrays.asList("Ochetellus", "Ochetellus democles", "Ochetellus epinotalis", "Ochetellus flavipes",
            "Ochetellus glaber", "Ochetellus glaber clarithorax"), labels(s.names));
        // a species whose epithet starts with another's stays after that one's subspecies
        List<String> all = Arrays.asList("Formica rufa", "Formica rufibarbis", "Formica rufa obscura", "Formica");
        assertEquals(Arrays.asList("Formica", "Formica rufa", "Formica rufa obscura", "Formica rufibarbis"),
            labels(SmartSuggest.build("formica", lookup(all), lookup(PLACES), List.of()).names));
    }

    /** When more names match than the box shows, its last line says how many more and opens the page that lists
     *  them all (description.do?taxonName=<typed>&matches=names), subspecies included. */
    public void testTheLastLineSaysHowManyMoreNamesAndListsThemAll() {
        SmartSuggest s = SmartSuggest.build("ochetellus", lookup(OCHETELLUS), lookup(PLACES), List.of());
        assertEquals(11, s.namesTotal);
        assertNotNull(s.moreNames);
        assertEquals("5 more names: show all", s.moreNames.label);
        assertEquals("description.do?taxonName=ochetellus&matches=names", s.moreNames.url);
        assertNull("the line of more names is never what was typed", SmartSuggest.build("5 more names: show all", lookup(OCHETELLUS), lookup(PLACES), List.of()).direct());
        SmartSuggest all = SmartSuggest.build("ochetellus", lookup(OCHETELLUS), lookup(PLACES), List.of(), SmartSuggest.PER_GROUP_LIST, SmartSuggest.ALL_NAMES);
        assertEquals(11, all.names.size());
        assertNull(all.moreNames);
        assertEquals("Ochetellus glaber sommeri", all.names.get(7).label);
        // thousands separators
        List<String> many = new java.util.ArrayList<>();
        for (int i = 0; i < 1240; i++) many.add("Camponotus sp" + i);
        assertEquals("1,234 more names: show all", SmartSuggest.build("campon", lookup(many), lookup(PLACES), List.of()).moreNames.label);
        assertNull(SmartSuggest.build("vinsoni", lookup(OCHETELLUS), lookup(PLACES), List.of()).moreNames);
    }

    private static final List<String[]> OLD = Arrays.asList(
        new String[] {"Ochetellus itoi abbotti", "Ochetellus glaber", "synonym"},
        new String[] {"Ochetellus itoi", "Ochetellus glaber", "synonym"},
        new String[] {"Ochetellus rostrinotus", "Ochetellus flavipes", "synonym"});

    private static java.util.function.Function<String, List<String[]>> oldLookup() {
        return text -> {
            List<String[]> out = new java.util.ArrayList<>();
            for (String[] e : OLD) {
                boolean every = true;
                for (String w : text.toLowerCase().split(" ")) every &= e[0].toLowerCase().contains(w);
                if (every) out.add(e);
            }
            return out;
        };
    }

    private static SmartSuggest withOld(String q, int nameLimit) {
        return SmartSuggest.build(q, lookup(OCHETELLUS), oldLookup(), lookup(PLACES), List.of(), SmartSuggest.PER_GROUP_LIST, nameLimit);
    }

    /** A user, 2026-12-21: an old name ("Ochetellus itoi abbotti", a synonym of Ochetellus glaber) answered only that
     *  nothing matches. A name AntWeb knows with a current valid name is suggested, marked "<old>: now <current>",
     *  leads to its own page (which says what it is) and is opened at once when typed exactly, in any case. */
    public void testAnOldNameIsSuggestedWithItsCurrentValidName() {
        SmartSuggest s = withOld("ochetellus itoi", SmartSuggest.PER_GROUP);
        assertEquals(Arrays.asList("Ochetellus itoi: now Ochetellus glaber", "Ochetellus itoi abbotti: now Ochetellus glaber"), labels(s.names));
        assertEquals("description.do?taxonName=Ochetellus+itoi+abbotti", s.names.get(1).url);
        assertEquals("Ochetellus itoi abbotti", s.names.get(1).match);
        assertEquals("description.do?taxonName=Ochetellus+itoi", s.direct().url);
        assertEquals("description.do?taxonName=Ochetellus+itoi+abbotti", withOld("  OCHETELLUS itoi  abbotti ", SmartSuggest.PER_GROUP).direct().url);
        assertNull("the marked line is not what was typed", withOld("Ochetellus itoi: now Ochetellus glaber", SmartSuggest.PER_GROUP).direct());
        // with its taxon_name (TaxonMgr) the link opens the page without a lookup of the genus
        SmartSuggest.Item keyed = SmartSuggest.build("iridomyrmex humilis", lookup(NAMES), t -> java.util.Collections.singletonList(
            new String[] {"Iridomyrmex humilis", "Linepithema humile", "obsolete combination", "dolichoderinaeiridomyrmex humilis"}),
            lookup(PLACES), List.of(), 6, 6).direct();
        assertEquals("Iridomyrmex humilis: now Linepithema humile", keyed.label);
        assertEquals("description.do?taxonName=dolichoderinaeiridomyrmex+humilis", keyed.url);
        // without old names (the older entry points) nothing changes
        assertTrue(SmartSuggest.build("ochetellus itoi", lookup(OCHETELLUS), lookup(PLACES), List.of()).isEmpty());
    }

    /** Current names that start with the text come before old names; the count of more names holds both. */
    public void testCurrentNamesComeBeforeOldNames() {
        SmartSuggest s = withOld("ochetellus", SmartSuggest.PER_GROUP);
        assertEquals("Ochetellus", s.names.get(0).label);
        assertEquals("Ochetellus glaber clarithorax", s.names.get(5).label);
        assertEquals(14, s.namesTotal);
        assertEquals("8 more names: show all", s.moreNames.label);
        List<String> all = labels(withOld("ochetellus", SmartSuggest.ALL_NAMES).names);
        assertEquals(14, all.size());
        assertEquals("Ochetellus vinsoni", all.get(10));
        assertEquals(Arrays.asList("Ochetellus itoi: now Ochetellus glaber", "Ochetellus itoi abbotti: now Ochetellus glaber",
            "Ochetellus rostrinotus: now Ochetellus flavipes"), all.subList(11, 14));
        // an old name that starts with the text comes before a current name that only holds it
        List<String> mixed = labels(SmartSuggest.build("itoi", lookup(Arrays.asList("Aphaenogaster kitoi")), t -> java.util.Collections.singletonList(
            new String[] {"Itoi", "Linepithema", "synonym"}), lookup(PLACES), List.of(), 6, 6).names);
        assertEquals(Arrays.asList("Itoi: now Linepithema", "Aphaenogaster kitoi"), mixed);
    }

    private static final List<String> BIOREGIONS = Arrays.asList("Malagasy", "Afrotropical", "Neotropical", "Oceania");

    private static SmartSuggest withBioregions(String q, List<String> places) {
        return SmartSuggest.build(q, lookup(NAMES), null, lookup(places), lookup(BIOREGIONS), List.of(), SmartSuggest.PER_GROUP, SmartSuggest.PER_GROUP);
    }

    /** Brian Fisher, 2026-12-21: any georegion name works in the box, a bioregion name such as "Malagasy" did not
     *  (the place lookup held regions, subregions, countries and adm1 only). A bioregion is suggested with the
     *  places, labelled, opens bioregion.do?name= and is opened at once when typed exactly. */
    public void testABioregionIsSuggestedWithThePlacesAndLabelled() {
        SmartSuggest s = withBioregions("malag", PLACES);
        assertEquals(Arrays.asList("Malagasy (bioregion)"), labels(s.places));
        assertEquals("bioregion.do?name=Malagasy", s.places.get(0).url);
        assertEquals("Malagasy", s.places.get(0).match);
        assertEquals("bioregion.do?name=Malagasy", withBioregions("  MALAGASY ", PLACES).direct().url);
        assertNull(withBioregions("malag", PLACES).direct());
        assertEquals(Arrays.asList("combo", "place", "name", "code"),
            SmartSuggest.groupOrder("malag", labels(s.names), labels(s.places)));
        // with the places, in their order: shorter first
        assertEquals(Arrays.asList("Malagasy (bioregion)", "Mahajanga", "Madagascar"), labels(withBioregions("ma a", PLACES).places));
        // without a bioregion lookup nothing changes
        assertTrue(SmartSuggest.build("malag", lookup(NAMES), lookup(PLACES), List.of()).places.isEmpty());
    }

    /** A bioregion and a place of one name (Oceania is a region and a bioregion): both, each labelled, the place first. */
    public void testABioregionAndAPlaceOfOneNameAreBothShownEachLabelled() {
        SmartSuggest s = withBioregions("oceania", Arrays.asList("Oceania", "Madagascar"));
        assertEquals(Arrays.asList("Oceania (place)", "Oceania (bioregion)"), labels(s.places));
        assertEquals("place.do?placeName=Oceania", s.places.get(0).url);
        assertEquals("bioregion.do?name=Oceania", s.places.get(1).url);
        assertEquals("place.do?placeName=Oceania", s.direct().url);
    }

    /** "Mystrium Malagasy": the search of that name in that bioregion, as for a country (the search reads bioregion=). */
    public void testANameAndABioregionSuggestTheNameInTheBioregion() {
        for (String typed : new String[] {"Mystrium Malagasy", "mystrium in malagasy"}) {
            SmartSuggest s = withBioregions(typed, PLACES);
            assertEquals(typed, Arrays.asList("Mystrium in Malagasy (bioregion)"), labels(s.combos));
            assertTrue(s.combos.get(0).url, s.combos.get(0).url.contains("&genus=Mystrium") && s.combos.get(0).url.endsWith("&bioregion=Malagasy"));
            assertFalse(s.combos.get(0).url, s.combos.get(0).url.contains("places="));
        }
        assertEquals("Mystrium in Malagasy (bioregion)", withBioregions("mystrium in malagasy", PLACES).direct().label);
        // a place and a bioregion of one name: both searches
        assertEquals(Arrays.asList("Mystrium in Oceania", "Mystrium in Oceania (bioregion)"),
            labels(withBioregions("Mystrium Oceania", Arrays.asList("Oceania")).combos));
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

    // ---------- a place and then a name (Brian Fisher, 2026-12-23): "Tapinoma Malagasy" worked, "Malagasy Tapinoma" did not ----------

    private static final List<String> NAMES2 = Arrays.asList("Mystrium", "Mystrium rogeri", "Mystrium mysticum", "Tapinoma", "Camponotus",
        "Camponotus hova", "Pheidole");
    private static final List<String> PLACES2 = Arrays.asList("Madagascar", "South Africa", "Costa Rica", "Toliara, Madagascar", "Africa");

    private static SmartSuggest both(String q) {
        return both(q, NAMES2, PLACES2);
    }

    private static SmartSuggest both(String q, List<String> names, List<String> places) {
        return SmartSuggest.build(q, lookup(names), null, lookup(places), lookup(BIOREGIONS), List.of(), SmartSuggest.PER_GROUP, SmartSuggest.PER_GROUP);
    }

    /** The label and the address of the one search suggested for a text; "" when none or more than one. */
    private static String combo(String q) {
        SmartSuggest s = both(q);
        return s.combos.size() == 1 ? s.combos.get(0).label + " | " + s.combos.get(0).url : "" + labels(s.combos);
    }

    /** Either order gives the same suggestion, worded name first, with the same address: a country, a place of two
     *  words, an adm1, a bioregion; a genus or a species. */
    public void testAPlaceAndThenANameSuggestTheSameSearchAsTheNameAndThenThePlace() {
        String[][] pairs = {
            {"Mystrium Madagascar", "Madagascar Mystrium", "Mystrium in Madagascar"},
            {"Mystrium rogeri Madagascar", "Madagascar Mystrium rogeri", "Mystrium rogeri in Madagascar"},
            {"Camponotus South Africa", "South Africa Camponotus", "Camponotus in South Africa"},
            {"Camponotus hova South Africa", "South Africa Camponotus hova", "Camponotus hova in South Africa"},
            {"Pheidole Costa Rica", "Costa Rica Pheidole", "Pheidole in Costa Rica"},
            {"Mystrium Toliara", "Toliara Mystrium", "Mystrium in Toliara, Madagascar"},
            {"Tapinoma Malagasy", "Malagasy Tapinoma", "Tapinoma in Malagasy (bioregion)"},
            {"Mystrium rogeri Malagasy", "malagasy  mystrium ROGERI", "Mystrium rogeri in Malagasy (bioregion)"},
        };
        for (String[] p : pairs) {
            assertTrue(p[0] + ": " + combo(p[0]), combo(p[0]).startsWith(p[2] + " | advancedSearch.do?"));
            assertEquals(p[1], combo(p[0]), combo(p[1]));
        }
        assertTrue(combo("Madagascar Mystrium"), combo("Madagascar Mystrium").endsWith("&genus=Mystrium&places=Madagascar"));
        assertTrue(combo("Malagasy Tapinoma"), combo("Malagasy Tapinoma").endsWith("&genus=Tapinoma&bioregion=Malagasy"));
        // the text is not empty for Enter: the page of matches lists the search (SmartSearch), not the not-found page
        assertFalse(both("Malagasy Tapinoma").isEmpty());
        // Enter opens at once only what was typed exactly: not a split, in either order
        assertNull(both("Malagasy Tapinoma").direct());
        assertNull(both("Tapinoma Madagascar").direct());
    }

    /** Never more than one name and one place: the name is whole (not "Mystr"), nothing is left over, no match no search. */
    public void testAPlaceAndThenANameIsNeverGuessed() {
        assertTrue(both("Madagascar Mystr").combos.isEmpty());                 // the name is still being typed
        assertTrue(both("Madagascar zzzzqq").combos.isEmpty());
        assertTrue(both("zzzzqq Mystrium").combos.isEmpty());
        assertTrue(both("zzzzqq Mystrium").isEmpty());                         // not found: "Did you mean" has its turn
        assertTrue(both("Madagascar Africa Mystrium").combos.isEmpty());       // two places
        assertTrue(both("Madagascar Mystrium Tapinoma").combos.isEmpty());     // two names
        assertTrue(both("Madagascar in Mystrium").combos.isEmpty());           // "in" is read only as name in place
        // a specimen code is a code, whatever else is typed
        SmartSuggest code = SmartSuggest.build("CASENT 0005966", lookup(NAMES2), null, lookup(PLACES2), lookup(BIOREGIONS),
            List.of("casent0005966"), SmartSuggest.PER_GROUP, SmartSuggest.PER_GROUP);
        assertTrue(code.combos.isEmpty());
        assertEquals("specimen.do?code=casent0005966", code.direct().url);
    }

    /** The whole text is a name or a place: that, and no split. A word that is both a name and a place: the order
     *  that worked before (name, then place) decides, alone. */
    public void testAnExactNameOrPlaceAndTheOldOrderComeBeforeAPlaceAndThenAName() {
        List<String> names = Arrays.asList("Mystrium", "Mali", "Madagascar mystrium");
        List<String> places = Arrays.asList("Madagascar", "Mali", "Mystrium", "Mali Mystrium");
        SmartSuggest name = both("Madagascar Mystrium", names, places);
        assertTrue(labels(name.combos).toString(), name.combos.isEmpty());
        assertEquals("description.do?taxonName=Madagascar+mystrium", name.direct().url);
        SmartSuggest place = both("Mali Mystrium", names, places);
        assertEquals("place.do?placeName=Mali+Mystrium", place.direct().url);
        assertEquals(Arrays.asList("Mali in Mystrium"), labels(place.combos));         // as before this change
        assertEquals(Arrays.asList("Mystrium in Mali"), labels(both("Mystrium Mali", names, places).combos));
    }

    // ---------- the order of the names (Brian Fisher, 2026-12-24, D-607): the full name typed exactly, then the genus
    // typed exactly, then a species whose epithet is the typed word, then the names that only contain it; the genus
    // comes first when a word is both a genus and an epithet. One test for each case. ----------

    private static final List<String> ORDER = Arrays.asList("Formica rufa", "Camponotus formica", "Formica", "Formicoxenus", "Polyrhachis formicaria",
        "Mystrium rogeri", "Mystrium rogeri fusca", "Rogeria", "Rogeria belti", "Camponotus rogeri");

    private static List<SmartSuggest.Item> ordered(String q) {
        return SmartSuggest.build(q, lookup(ORDER), lookup(PLACES), List.of(), 50).names;
    }

    public void testOrderTheFullNameTypedExactlyIsFirst() {
        List<SmartSuggest.Item> names = ordered("Mystrium rogeri");
        assertEquals("Mystrium rogeri", names.get(0).label);
        assertEquals("Mystrium rogeri fusca", names.get(1).label);
    }

    public void testOrderTheGenusTypedExactlyIsFirst() {
        List<SmartSuggest.Item> names = ordered("rogeria");
        assertEquals("Rogeria", names.get(0).label);
        assertEquals("Rogeria belti", names.get(1).label);
    }

    public void testOrderAnExactEpithetComesBeforeNamesThatOnlyContainTheWord() {
        List<SmartSuggest.Item> names = ordered("rogeri");
        assertEquals("Mystrium rogeri", names.get(0).label);
        assertEquals("Camponotus rogeri", names.get(1).label);
        assertEquals("Rogeria", names.get(2).label);       // then what starts with the word, the genus before its species
        assertEquals("Rogeria belti", names.get(3).label);
        assertEquals("Mystrium rogeri fusca", names.get(4).label);
    }

    public void testOrderTheGenusComesFirstWhenAWordIsBothAGenusAndAnEpithet() {
        List<SmartSuggest.Item> names = ordered("formica");
        assertEquals("Formica", names.get(0).label);                 // the genus typed exactly
        assertEquals("Camponotus formica", names.get(1).label);      // then the species whose epithet is the word
        assertEquals("Formica rufa", names.get(2).label);            // then the names that start with it
        assertEquals("Polyrhachis formicaria", names.get(3).label);  // then the rest ("Formicoxenus" does not contain the word)
        assertEquals(4, names.size());
        // and an old name never comes before a current one of the same kind: the direct match is the genus
        assertEquals("Formica", SmartSuggest.build("formica", lookup(ORDER), lookup(PLACES), List.of(), 50).direct().label);
    }

    // ---------- Enter with exactly one match opens it (Brian Fisher, 2026-12-24, D-608): "Mystrium Madagascar" and
    // Enter opened a page that listed one single choice ----------

    public void testTheOnlyMatchIsOpenedByEnter() {
        SmartSuggest s = build("Mystrium Madagascar", List.of());
        assertNull("not what was typed, letter for letter", s.direct());
        assertNotNull(s.only());
        assertEquals("Mystrium in Madagascar", s.only().label);
        assertTrue(s.only().url, s.only().url.contains("places=Madagascar"));
    }

    public void testSeveralMatchesAreListedNotOpened() {
        assertNull(build("Myst", List.of()).only());            // three names
        assertNull(build("Ma", List.of()).only());              // a name and places
        assertNull(build("zzzz", List.of()).only());            // nothing
        // more names than the box shows: the line "N more names: show all" is a second choice
        List<String> many = new java.util.ArrayList<>();
        for (int i = 0; i < 30; i++) many.add("Pheidole sp" + (char) ('a' + i % 26) + i);
        assertNull(SmartSuggest.build("Pheidole", lookup(many), lookup(PLACES), List.of(), 1).only());
    }
}
