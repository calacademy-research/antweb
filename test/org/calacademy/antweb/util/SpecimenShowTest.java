package test.org.calacademy.antweb.util;

import java.util.Arrays;
import java.util.Hashtable;
import java.util.List;

import junit.framework.TestCase;

import org.calacademy.antweb.SpecimenImage;
import org.calacademy.antweb.util.SpecimenShow;

/**
 * What the specimen, collection and locality pages print (review of 2026-12-20): browser titles of one pattern, the
 * same three tabs on the three views of a specimen, the four images of the Overview, the type status badge, museum
 * links by code, collectors linked to a search, and raw values made readable (notes split on pipes, "Input as" only
 * when the input really differs, parts of one specimen, an Adm2 that repeats Adm1). No database.
 */
public class SpecimenShowTest extends TestCase {

    private static final String APP = "https://www.antweb.org";

    public void testTitlesOfOnePattern() {
        assertEquals("Cataulacus regularis CASENT0101234 - AntWeb", SpecimenShow.title("myrmicinaecataulacus regularis", "casent0101234", "overview"));
        assertEquals("Cataulacus regularis CASENT0101234: Images - AntWeb", SpecimenShow.title("myrmicinaecataulacus regularis", "casent0101234", "images"));
        assertEquals("Cataulacus regularis CASENT0101234: Map - AntWeb", SpecimenShow.title("myrmicinaecataulacus regularis", "casent0101234", "map"));
        // no name: the code alone, never "null"
        assertEquals("CASENT0101234 - AntWeb", SpecimenShow.title(null, "casent0101234", "overview"));
        assertEquals("Specimen - AntWeb", SpecimenShow.title(null, null, null));
    }

    public void testTheSameThreeTabsOnEveryViewWithTheCurrentOneMarked() {
        for (String view : new String[] {"overview", "images", "map"}) {
            String tabs = SpecimenShow.tabs(APP, "casent0101234", view, true);
            assertTrue(tabs, tabs.contains("id=\"specimen_tabs\""));
            for (String name : new String[] {"Overview", "Images", "Map"}) assertTrue(view + ": no " + name + " in " + tabs, tabs.contains(">" + name + "<"));
            assertEquals(view + ": one current tab in " + tabs, 2, tabs.split("aria-current=\"page\"", -1).length);
            assertTrue(view + ": other views linked in " + tabs, tabs.split("<a ", -1).length == 3);
        }
        String images = SpecimenShow.tabs(APP, "casent0101234", "images", true);
        assertTrue(images, images.contains("<li class=\"current\" aria-current=\"page\">Images</li>"));
        assertTrue(images, images.contains("href=\"" + APP + "/specimen.do?name=casent0101234\""));
        assertTrue(images, images.contains("href=\"" + APP + "/bigMap.do?specimen=casent0101234\""));
        // the map page always names its own tab, also when the specimen passed in has no map loaded
        assertTrue(SpecimenShow.tabs(APP, "casent0101234", "map", false).contains(">Map<"));
        // a specimen without coordinates: no link to an empty map
        assertFalse(SpecimenShow.tabs(APP, "casent0101234", "overview", false).contains("bigMap.do"));
        // a code is data from an upload
        assertFalse(SpecimenShow.tabs(APP, "x\"><script>", "overview", true).contains("<script>"));
    }

    private static Hashtable<String, SpecimenImage> images(String... keys) {
        Hashtable<String, SpecimenImage> h = new Hashtable<>();
        for (String key : keys) {
            SpecimenImage image = new SpecimenImage();
            image.setCode("casent0101234");
            image.setShot(key.substring(0, 1));
            image.setNumber(Integer.parseInt(key.substring(1)));
            h.put(key, image);
        }
        return h;
    }

    public void testOverviewShowsHeadProfileDorsalAndLabel() {
        assertEquals(Arrays.asList("h1", "p1", "d1", "l1"), SpecimenShow.overviewShots(images("l1", "d1", "p1", "h1", "h2", "v1")));
        // the lowest number of each view (profile 2 when there is no profile 1; 2 before 10)
        assertEquals(Arrays.asList("h1", "p2", "d1"), SpecimenShow.overviewShots(images("h1", "p10", "p2", "d1")));
        assertEquals(Arrays.asList("l1"), SpecimenShow.overviewShots(images("l1")));
        // only other views (ventral, another): shown rather than "No images of this specimen"
        assertEquals(Arrays.asList("v1", "v2"), SpecimenShow.overviewShots(images("v2", "v1")));
        assertTrue(SpecimenShow.overviewShots(images()).isEmpty());
        assertTrue(SpecimenShow.overviewShots(null).isEmpty());
    }

    public void testOtherViewsWithOddNumbersAreStillShown() {
        // a key whose number is followed by a letter, or is too long for an int: sorted (by its letters, then its
        // number), not an error
        Hashtable<String, SpecimenImage> h = new Hashtable<>();
        for (String key : new String[] {"v99999999999", "v2b", "v1"}) {
            SpecimenImage image = new SpecimenImage();
            image.setCode("casent0101234");
            image.setShot("v");
            h.put(key, image);
        }
        assertEquals(Arrays.asList("v1", "v99999999999", "v2b"), SpecimenShow.overviewShots(h));
    }

    public void testBaseCodeOfAPart() {
        assertEquals("casent0136793", SpecimenShow.baseCode("casent0136793-d01"));
        assertEquals("CASENT0136793", SpecimenShow.baseCode("CASENT0136793-D12"));
        assertNull(SpecimenShow.baseCode("casent0136793"));
        assertNull(SpecimenShow.baseCode("blf1862(01)-11"));
        assertNull(SpecimenShow.baseCode(null));
    }

    /** 2026-12-21: the words before the name are read in any case; the name keeps its capitals rule (an author is not a subspecies). */
    public void testTheWordsBeforeATypeNameAreReadInAnyCase() {
        assertEquals("Cataulacus regularis", SpecimenShow.typeName("Type of Cataulacus regularis Forel, 1892"));
        assertEquals("Cataulacus regularis", SpecimenShow.typeName("HOLOTYPE OF Cataulacus regularis Forel"));
        assertEquals("Cataulacus regularis", SpecimenShow.typeName("syntype of Cataulacus regularis"));
        assertEquals("Cataulacus regularis", SpecimenShow.typeName("Paralectotype Of Cataulacus regularis FOREL"));
        assertEquals("Camponotus maculatus hova", SpecimenShow.typeName("LECTOTYPE OF Camponotus maculatus hova Forel"));
        assertNull(SpecimenShow.typeName("HOLOTYPE"));
    }

    /** 2026-12-22: the badge read the name with its own older rule ("Syntype of Cataulacus regularis var. x Forel,
     *  1892" gave "Cataulacus regularis var"). It is the cleaned protonym of the type search (search.TypeOf.stated,
     *  CleanName: no subgenus, no connecting term, no author), so the page and the search agree on the name. */
    public void testTheTypeNameIsTheCleanedProtonymOfTheTypeSearch() {
        String[][] cases = {
            {"Syntype of Cataulacus regularis var. x Forel, 1892", "Cataulacus regularis x"},
            {"Holotype of Camponotus maculatus subsp. hova Forel, 1891", "Camponotus maculatus hova"},
            {"Syntype of Camponotus maculatus st. radamae Forel", "Camponotus maculatus radamae"},
            {"Lectotype of Formica rufa r. pratensis Retzius, 1783", "Formica rufa pratensis"},
            {"Paratype of Pheidole megacephala f. punctulata Mayr", "Pheidole megacephala punctulata"},
            {"Syntype of Camponotus (Myrmoturba) maculatus var. foo Forel, 1892", "Camponotus maculatus foo"},
            {"Holotype of Camponotus (Myrmoturba) maculatus Fabricius", "Camponotus maculatus"},
            {"SYNTYPE OF Camponotus maculatus r. hova var. boivini Forel", "Camponotus maculatus hova boivini"},
            {"Syntype of Tetramorium simillimum de Andrade", "Tetramorium simillimum"},
            {"Syntype of Cataulacus regularis Forel, 1892", "Cataulacus regularis"},
        };
        for (String[] c : cases) {
            assertEquals(c[0], c[1], SpecimenShow.typeName(c[0]));
            assertEquals(c[0], org.calacademy.antweb.search.TypeOf.stated(c[0]), SpecimenShow.typeName(c[0]));
        }
        assertNull(SpecimenShow.typeName("holotype"));
        assertNull(SpecimenShow.typeName(""));
        assertNull(SpecimenShow.typeName(null));
        // the link of the badge searches AntCat for the cleaned name
        String badge = SpecimenShow.typeBadge(APP, "Syntype of Cataulacus (Otomyrmex) regularis var. x Forel, 1892", 0);
        assertTrue(badge, badge.contains("https://www.antcat.org/catalog/search?qq=Cataulacus+regularis+x&amp;"));
        assertTrue(badge, badge.contains("Syntype of Cataulacus (Otomyrmex) regularis var. x Forel, 1892"));   // the status as stored
    }

    /** Brian Fisher, 2026-12-24: the badge names the category of a counted type; a historical or uncertain designation
     *  (group C) has a badge of its own without the red T; a value that is no type status has none. */
    public void testTheBadgeSaysTheCategoryAndGroupCHasItsOwnBadge() {
        String counted = SpecimenShow.typeBadgeFor(APP, true, "Holotype of Pheidole megacephala", 0);
        assertTrue(counted, counted.contains("id=\"type_badge\"") && counted.contains("has_type_status_icon.png"));
        assertTrue(counted, counted.contains("id=\"type_category\"") && counted.contains("(name-bearing type)"));
        assertTrue(SpecimenShow.typeBadgeFor(APP, true, "paratype", 0).contains("(other type material)"));
        String review = SpecimenShow.typeBadgeFor(APP, false, "Cotypus A. mariae var. natalensis", 0);
        assertTrue(review, review.contains("id=\"type_review_badge\""));
        assertTrue(review, review.contains("<b>Type status requires review:</b> Cotypus A. mariae var. natalensis"));
        assertFalse("no red T on a designation that is not counted", review.contains("has_type_status_icon"));
        // a red-flagged holotype is not a type (isType false) and is not group C: no badge
        assertEquals("", SpecimenShow.typeBadgeFor(APP, false, "holotype", 0));
        assertEquals("", SpecimenShow.typeBadgeFor(APP, false, "worker", 0));
        assertEquals("", SpecimenShow.typeBadgeFor(APP, false, null, 0));
        assertFalse(SpecimenShow.typeBadgeFor(APP, false, "type of <b>x", 0).contains("<b>x"));
    }

    /** A historical type label shows two rows, the AntCat link beside the status, never the red T (2026-12-26). */
    public void testAHistoricalTypeLabelShowsTwoRows() {
        String no = "historical type label (not type material): \u201CCotypus\u201D of Strumigenys horvathi Emery, 1897";
        String b = SpecimenShow.typeBadgeFor(APP, false, no, 430001);
        assertTrue(b, b.contains("id=\"type_label_badge\"") && b.contains("<b>Type status:</b> Not type material <a id=\"type_antcat\" href=\"https://www.antcat.org/catalog/430001\">(AntCat record)</a><br>"));
        assertTrue(b, b.contains("<b>Historical type label:</b> \u201CCotypus\u201D \u2014 Strumigenys horvathi Emery, 1897"));
        assertFalse(b, b.contains("has_type_status_icon") || b.contains("requires review"));
        String review = "historical type label (requires review): \u201CTypus\u201D, \u201Ccaptiosa \u2640 type\u201D of Crematogaster (Decacrema) captiosa Forel, 1911";
        b = SpecimenShow.typeBadgeFor(APP, false, review, 0);
        assertTrue(b, b.contains("id=\"type_review_badge\"") && b.contains("<b>Type status:</b> Requires review"));
        assertTrue(b, b.contains("qq=Crematogaster+captiosa&amp;"));
        assertEquals("Requires review<br>Historical type label: \u201CTypus\u201D, \u201Ccaptiosa \u2640 type\u201D \u2014 Crematogaster (Decacrema) captiosa Forel, 1911", SpecimenShow.typeStatusCell(review));
        assertTrue(SpecimenShow.typeStatusCell("paratype").startsWith("paratype <span class=\"type_category\""));
        assertEquals("worker", SpecimenShow.typeStatusCell("worker"));
        assertEquals("", SpecimenShow.typeStatusCell(null));
        assertFalse(SpecimenShow.typeStatusCell("type of <b>x").contains("<b>x"));
    }

    /** The two statements of 2026-12-27 (D-717): under review without the red T; the original series with it. */
    public void testReviewWithoutALabelAndTheOriginalTypeSeries() {
        String review = "type status requires review: Acropyga oceanica", series = "original type series (role unresolved): Aphaenogaster belti Forel, 1895";
        String b = SpecimenShow.typeBadgeFor(APP, false, review, 156170);
        assertTrue(b, b.contains("id=\"type_review_badge\"") && b.contains("<b>Type status:</b> Requires review \u2014 Acropyga oceanica <span"));
        assertTrue(b, b.contains("(not counted as a type)") && b.contains("https://www.antcat.org/catalog/156170"));
        assertFalse(b, b.contains("has_type_status_icon") || b.contains("Historical type label"));
        b = SpecimenShow.typeBadgeFor(APP, true, series, 0);
        assertTrue(b, b.contains("id=\"type_badge\"") && b.contains("has_type_status_icon"));
        assertTrue(b, b.contains("Original type series. Individual status as lectotype or paralectotype unresolved. \u2014 Aphaenogaster belti Forel, 1895 <span"));
        assertTrue(b, b.contains("(other type material)") && b.contains("qq=Aphaenogaster+belti&amp;"));
        assertEquals("Requires review \u2014 Acropyga oceanica", SpecimenShow.typeStatusCell(review));
        assertTrue(SpecimenShow.typeStatusCell(series).startsWith("Original type series. Individual status"));
        assertTrue(SpecimenShow.typeStatusCell(series).endsWith("(other type material)</span>"));
        assertFalse(SpecimenShow.typeStatusCell("type status requires review: A<b>x").contains("<b>x"));
    }

    public void testTypeBadgeIsLabelledAndLinksTheAntCatRecordWhenKnown() {
        String badge = SpecimenShow.typeBadge(APP, "Syntype of Cataulacus regularis Forel, 1892", 429011);
        assertTrue(badge, badge.contains("id=\"type_badge\""));
        assertTrue(badge, badge.contains("Type status:"));
        assertTrue(badge, badge.contains("Syntype of Cataulacus regularis Forel, 1892"));
        assertTrue(badge, badge.contains("href=\"https://www.antcat.org/catalog/429011\""));
        assertFalse(badge, badge.contains("catalog/search"));
        // the AntCat id is not known: the name search, as before
        String search = SpecimenShow.typeBadge(APP, "Syntype of Cataulacus regularis Forel, 1892", 0);
        assertTrue(search, search.contains("https://www.antcat.org/catalog/search?qq=Cataulacus+regularis"));
        assertTrue(search, search.contains("search on AntCat"));
        // no name can be read from the text: the badge without a link
        String plain = SpecimenShow.typeBadge(APP, "holotype", 0);
        assertTrue(plain, plain.contains("holotype") && !plain.contains("antcat.org"));
        assertEquals("", SpecimenShow.typeBadge(APP, " ", 0));
        assertEquals("", SpecimenShow.typeBadge(APP, null, 5));
        assertFalse(SpecimenShow.typeBadge(APP, "holotype of <b>x", 0).contains("<b>x"));
        assertEquals("Cataulacus regularis", SpecimenShow.typeName("Syntype of Cataulacus regularis Forel, 1892"));
        assertNull(SpecimenShow.typeName("holotype"));
    }

    public void testMuseumLinksUseTheCode() {
        assertEquals(APP + "/museum.do?code=CASC", SpecimenShow.museumHref(APP, "CASC"));
        assertTrue(SpecimenShow.museumRepeatsOwnedBy("CASC", "CASC"));
        assertTrue(SpecimenShow.museumRepeatsOwnedBy("casc", " CASC "));
        assertFalse(SpecimenShow.museumRepeatsOwnedBy("CASC", "MCZC"));
        assertFalse(SpecimenShow.museumRepeatsOwnedBy(null, "MCZC"));
    }

    public void testCollectorsAreLinkedToASearch() {
        String one = SpecimenShow.collectorLinks(APP, "B.L.Fisher et al.");
        assertTrue(one, one.contains("collectedBySearchType=equals&amp;collectedBy=%22B.L.Fisher+et+al.%22"));
        assertTrue(one, one.contains(">B.L.Fisher et al.</a>"));
        assertTrue(one, one.contains("/advancedSearch.do?searchMethod=advancedSearch&amp;advanced=true"));
        // co-collectors: "A | B" is printed "A, B", each linked; the field holds both names, so each link searches
        // for records that contain the name
        String two = SpecimenShow.collectorLinks(APP, "B.L.Fisher | F.A.Esteves|");
        assertFalse(two, two.contains("|"));
        assertEquals(two, 3, two.split("<a ", -1).length);
        assertTrue(two, two.contains(">B.L.Fisher</a>, <a "));
        assertTrue(two, two.contains("collectedBySearchType=contains&amp;collectedBy=%22F.A.Esteves%22"));
        assertEquals("", SpecimenShow.collectorLinks(APP, null));
        assertEquals("", SpecimenShow.collectorLinks(APP, " | "));
        assertFalse(SpecimenShow.collectorLinks(APP, "<i>x</i>").contains("<i>"));
    }

    public void testNotesSplitOnPipes() {
        assertEquals("Malaise; Malaise Trap", SpecimenShow.pipeList("Malaise|Malaise Trap|"));
        assertEquals("sifted litter", SpecimenShow.pipeList("sifted litter"));
        assertEquals("a; b", SpecimenShow.pipeList(" a | | b "));
        assertEquals("", SpecimenShow.pipeList(null));
    }

    public void testInputAsOnlyWhenItDiffersInMoreThanZeroPadding() {
        assertFalse(SpecimenShow.inputDiffers("2008-09-16", "2008-9-16"));
        assertFalse(SpecimenShow.inputDiffers("2008-09-16", "2008-09-16"));
        assertFalse(SpecimenShow.inputDiffers("2008-09-06", " 2008-9-6 "));
        assertTrue(SpecimenShow.inputDiffers("2008-09-16", "16 Sep 2008"));
        assertTrue(SpecimenShow.inputDiffers("2008-09-01", "2008-09"));
        assertTrue(SpecimenShow.inputDiffers("2008-09-16", "2008-10-16"));
        assertFalse(SpecimenShow.inputDiffers("2008-09-16", null));
        assertFalse(SpecimenShow.inputDiffers("2008-09-16", ""));
        assertTrue(SpecimenShow.inputDiffers(null, "Sept. 2008"));
    }

    public void testPartsOfOneSpecimen() {
        assertTrue(SpecimenShow.partsOfOneSpecimen("casent0136793", Arrays.asList("casent0136793-d01")));
        assertTrue(SpecimenShow.partsOfOneSpecimen("CASENT0136793-D01", Arrays.asList("casent0136793", "casent0136793-d02")));
        assertFalse(SpecimenShow.partsOfOneSpecimen("casent0136793", Arrays.asList("casent0136793-dna")));
        assertFalse(SpecimenShow.partsOfOneSpecimen("casent0136793", Arrays.asList("casent0136794-d01")));
        assertFalse(SpecimenShow.partsOfOneSpecimen("casent0136793", null));
        assertFalse(SpecimenShow.partsOfOneSpecimen("casent0136793", Arrays.<String>asList()));
    }

    public void testAdm2ThatRepeatsAdm1() {
        assertTrue(SpecimenShow.adm2Repeats("Toliara", "toliara"));
        assertTrue(SpecimenShow.adm2Repeats("Santa Cruz", "Santa-Cruz"));
        assertTrue(SpecimenShow.adm2Repeats("Nord-Kivu", "Nord Kivu "));
        assertFalse(SpecimenShow.adm2Repeats("Toliara", "Amboasary"));
        assertFalse(SpecimenShow.adm2Repeats(null, "Amboasary"));
        assertFalse(SpecimenShow.adm2Repeats("Toliara", null));
        assertFalse(SpecimenShow.adm2Repeats("", " "));
    }

    public void testListCellsOfTheSpecimenTable() {
        List<String> empty = Arrays.<String>asList();
        assertTrue(SpecimenShow.partsOfOneSpecimen("a-d01", Arrays.asList("a")));
        assertFalse(SpecimenShow.partsOfOneSpecimen(null, empty));
        // taxon of a table row: genus and species, the genus capitalised, nothing for a missing part
        assertEquals("Mystrium mysticum", SpecimenShow.rowTaxon("mystrium", "mysticum"));
        assertEquals("Mystrium", SpecimenShow.rowTaxon("mystrium", null));
        assertEquals("", SpecimenShow.rowTaxon(null, null));
    }

    public void testCollectionAndLocalityTitles() {
        assertEquals("Collection BLF01862 - AntWeb", SpecimenShow.placeTitle("Collection", "BLF01862"));
        assertEquals("Locality Mah\u00e9 Mont Copolia 520 - AntWeb", SpecimenShow.placeTitle("Locality", " Mah\u00e9 Mont Copolia 520 "));
        assertEquals("Locality - AntWeb", SpecimenShow.placeTitle("Locality", null));
        assertEquals("Collection - AntWeb", SpecimenShow.placeTitle("Collection", " "));
    }

    public void testACollectionOpensInTheSearch() {
        String href = SpecimenShow.collectionSearchHref(APP, "BLF1862(01)-11", "exclude");
        assertEquals(APP + "/advancedSearch.do?searchMethod=advancedSearch&advanced=true&resultRank=specimen"
            + "&collectionCodeSearchType=equals&collectionCode=%22BLF1862%2801%29-11%22&redFlagOption=exclude", href);
    }

    /** The searches of the locality page: by its code, without one by its name; red-flagged specimens left out as in
     *  every other view (D-571), or shown (the link "show them"). */
    public void testALocalityOpensInTheSearchWithoutRedFlaggedSpecimens() {
        String base = APP + "/advancedSearch.do?searchMethod=advancedSearch&advanced=true";
        assertEquals(base + "&localityCodeSearchType=equals&localityCode=%22Galoko_520%22&resultRank=specimen&redFlagOption=exclude",
            SpecimenShow.localitySearchHref(APP, "Galoko_520", "Galoko chain, Mont Galoko", "specimen", "exclude"));
        assertEquals(base + "&localityNameSearchType=equals&localityName=%22Mont+Galoko%22&resultRank=species&redFlagOption=include",
            SpecimenShow.localitySearchHref(APP, null, "Mont Galoko", "species", "include"));
        assertNull(SpecimenShow.localitySearchHref(APP, null, null, "specimen", "exclude"));
    }

    public void testDatesOfACollectionStayIso() {
        assertEquals("2008-09-16", SpecimenShow.dateRange("2008-09-16", null));
        assertEquals("2008-09-16", SpecimenShow.dateRange("2008-09-16", "2008-09-16"));
        assertEquals("2008-09-16 to 2008-09-20", SpecimenShow.dateRange("2008-09-16", " 2008-09-20 "));
        assertEquals("2008-09-20", SpecimenShow.dateRange("", "2008-09-20"));
        assertEquals("", SpecimenShow.dateRange(null, null));
    }

    /** 2026-12-21 (review of #508, C9): the large image page lost the Map tab (its specimen is loaded without a
     *  map) and "Back to specimen" opened the Overview also when the image was opened from the Images tab. */
    public void testTheLargeImagePageKeepsTheMapTabAndGoesBackWhereItCameFrom() {
        assertTrue(SpecimenShow.hasPoint(-18.5f, 47.1f));
        assertTrue(SpecimenShow.hasPoint(0f, 47.1f));
        assertFalse(SpecimenShow.hasPoint(0f, 0f));
        assertEquals("https://www.antweb.org/specimen.do?name=casent0005966", SpecimenShow.backUrl("https://www.antweb.org", "CASENT0005966", null));
        assertEquals("https://www.antweb.org/specimen.do?name=casent0005966", SpecimenShow.backUrl("https://www.antweb.org", "CASENT0005966", "x"));
        assertEquals("https://www.antweb.org/specimenImages.do?name=casent0005966", SpecimenShow.backUrl("https://www.antweb.org", "casent0005966", "images"));
        assertEquals("&from=images", SpecimenShow.fromParam("images"));
        assertEquals("", SpecimenShow.fromParam("<x>"));
        assertEquals("", SpecimenShow.fromParam(null));
    }

    /** The field guide's summaries of habitat, microhabitat and method said "1 times found in ..." (23 Dec 2026). */
    public void testOneTimeIsNotOneTimes() {
        assertEquals("1 time", SpecimenShow.times("1"));
        assertEquals("1 time", SpecimenShow.times(" 1 "));
        assertEquals("2 times", SpecimenShow.times("2"));
        assertEquals("11 times", SpecimenShow.times("11"));
        assertEquals("0 times", SpecimenShow.times("0"));
        assertEquals("1,204 times", SpecimenShow.times("1,204"));
    }

    /** A specimen row read "Madagascar: Diana: Diana:" where adm2 only repeats adm1 (23 Dec 2026): a name is said once. */
    public void testAnAdm2ThatRepeatsAdm1IsSaidOnce() {
        assertNull(SpecimenShow.adm2Once("Diana", "Diana"));
        assertNull(SpecimenShow.adm2Once("Diana", " diana "));
        assertNull(SpecimenShow.adm2Once("Nosy Be", "Nosy-Be"));
        assertEquals("Ambilobe", SpecimenShow.adm2Once("Diana", "Ambilobe"));
        assertEquals("Diana", SpecimenShow.adm2Once(null, "Diana"));
        assertNull(SpecimenShow.adm2Once("Diana", null));
        org.calacademy.antweb.Specimen s = new org.calacademy.antweb.Specimen();
        s.setCountry("Madagascar");
        s.setAdm1("Diana");
        s.setAdm2("Diana");
        s.setLocalityCode("loc1");
        s.setLocalityName("Ambre");
        String row = s.getLocalityInfoString(null);
        assertTrue(row, row.contains("Madagascar:") && row.contains("Diana:"));
        assertEquals(row, row.indexOf("Diana:"), row.lastIndexOf("Diana:"));
        s.setAdm2("Ambilobe");
        row = s.getLocalityInfoString(null);
        assertTrue(row, row.contains("Diana:") && row.contains("Ambilobe:"));
    }
}
