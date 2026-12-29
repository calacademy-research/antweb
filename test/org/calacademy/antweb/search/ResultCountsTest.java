package test.org.calacademy.antweb.search;

import junit.framework.TestCase;

import org.calacademy.antweb.search.AdvancedSearchAction;
import org.calacademy.antweb.search.ResultCounts;
import org.calacademy.antweb.search.SearchParameters;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * One top part for the seven result views of a search (Brian Fisher, 22 Dec 2026): the count line of each view in
 * one form (parts joined by " · ", a part that counts nothing left out, lower case nouns, singular and plural,
 * thousands separators), the notice of a view narrowed by ticks, and the Searched line, which ticking does not
 * change. Pure logic only (no database). Run by .github/workflows/tests.yaml.
 */
public class ResultCountsTest extends TestCase {

    private static final String DOT = " \u00b7 ";

    /** Specimens: "463 specimens · 1–200 shown · 5 of the 200 shown with images" (the search's own number: SearchFaultsTest). */
    public void testSpecimens() {
        assertEquals("463 specimens" + DOT + "1\u2013200 shown" + DOT + "5 of the 200 shown with images", ResultCounts.specimens(463, 1, 200, 5));
        assertEquals("141,728 specimens" + DOT + "1,201\u20131,400 shown" + DOT + "25 of the 200 shown with images", ResultCounts.specimens(141728, 1201, 1400, 25));
        // one page holds them all: nothing "shown", and the images are of the specimens
        assertEquals("63 specimens" + DOT + "5 with images", ResultCounts.specimens(63, 1, 63, 5));
        // a part that counts nothing is left out
        assertEquals("463 specimens" + DOT + "1\u2013200 shown", ResultCounts.specimens(463, 1, 200, 0));
        assertEquals("63 specimens", ResultCounts.specimens(63, 1, 63, 0));
        // singular
        assertEquals("1 specimen" + DOT + "1 with images", ResultCounts.specimens(1, 1, 1, 1));
        // none
        assertEquals("No specimens match this search.", ResultCounts.specimens(0, 1, 0, 0));
        assertEquals("No specimens match this search.", ResultCounts.NO_SPECIMENS);
    }

    /** Species list: the kinds in brackets, then specimens, species with images, species with types. */
    public void testSpeciesList() {
        assertEquals("26 taxa (10 species, 16 morphospecies)" + DOT + "1 name not identified to species" + DOT + "4,565 specimens" + DOT + "13 with images" + DOT + "10 with type specimens",
            ResultCounts.speciesList("species", 27, 0, 16, 1, 4565, 13, 10, false));
        // every species named: no brackets; zero parts left out
        assertEquals("3 taxa (3 species)" + DOT + "463 specimens", ResultCounts.speciesList("species", 3, 0, 0, 0, 463, 0, 0, false));
        assertEquals("5 taxa (5 morphospecies)" + DOT + "9 specimens" + DOT + "2 with images", ResultCounts.speciesList("species", 5, 0, 5, 0, 9, 2, 0, false));
        // a view of ticked names has the same form as the whole list (a visitor, 22 Dec 2026: the species were not counted)
        assertEquals("3 taxa (3 species)" + DOT + "463 specimens" + DOT + "3 with images" + DOT + "3 with type specimens", ResultCounts.speciesList("species", 3, 0, 0, 0, 463, 3, 3, true));
        assertEquals("3 taxa (2 species, 1 morphospecies)" + DOT + "463 specimens", ResultCounts.speciesList("species", 3, 0, 1, 0, 463, 0, 0, true));
        // by genus and by subfamily: no kinds
        assertEquals("1 genus" + DOT + "1 specimen", ResultCounts.speciesList("genus", 1, 0, 0, 0, 1, 0, 0, false));
        assertEquals("12 genera" + DOT + "1,204 specimens" + DOT + "7 genera with images", ResultCounts.speciesList("genus", 12, 0, 3, 1, 1204, 7, 0, false));
        assertEquals("2 subfamilies" + DOT + "40 specimens", ResultCounts.speciesList("subfamily", 2, 0, 0, 0, 40, 0, 0, false));
        assertEquals("1 subfamily" + DOT + "40 specimens", ResultCounts.speciesList("subfamily", 1, 0, 0, 0, 40, 0, 0, false));
        assertEquals("No specimens match this search.", ResultCounts.speciesList("species", 0, 0, 0, 0, 0, 0, 0, false));
    }

    /** View images: species and specimens with images; one per species; the rows shown when there are pages. */
    public void testViewImages() {
        assertEquals("13 taxa with images" + DOT + "184 specimens with images", ResultCounts.viewImages(13, 184, false, 1, 184, 4565));
        assertEquals("13 taxa with images \u00b7 One specimen per taxon", ResultCounts.viewImages(13, 13, true, 1, 13, 4565));
        assertEquals("120 taxa with images" + DOT + "1,184 specimens with images" + DOT + "1\u2013300 shown", ResultCounts.viewImages(120, 1184, false, 1, 300, 4565));
        assertEquals("120 taxa with images" + DOT + "1,184 specimens with images" + DOT + "901\u20131,184 shown", ResultCounts.viewImages(120, 1184, false, 901, 1184, 4565));
        assertEquals("1,250 taxa with images \u00b7 One specimen per taxon" + DOT + "301\u2013600 shown", ResultCounts.viewImages(1250, 0, true, 301, 600, 90000));
        assertEquals("1 taxon with images" + DOT + "1 specimen with images", ResultCounts.viewImages(1, 1, false, 1, 1, 7));
        // no image
        assertEquals("None of these 4,565 specimens has images.", ResultCounts.viewImages(0, 0, false, 1, 0, 4565));
        assertEquals("None of these 4,565 specimens has images.", ResultCounts.viewImages(0, 0, true, 1, 0, 4565));
        assertEquals("The 1 specimen of this search has no images.", ResultCounts.viewImages(0, 0, false, 1, 0, 1));
        assertEquals("No specimens match this search.", ResultCounts.viewImages(0, 0, false, 1, 0, 0));
    }

    /** Compare images: the specimens of the search, then the imaged specimens of the caste chosen. */
    public void testCompareImages() {
        assertEquals("463 specimens" + DOT + "21 workers with images", ResultCounts.compareImages(463, "worker", 21, false));
        assertEquals("463 specimens" + DOT + "1 queen with images", ResultCounts.compareImages(463, "queen", 1, false));
        assertEquals("463 specimens" + DOT + "4 males with images", ResultCounts.compareImages(463, "male", 4, false));
        assertEquals("463 specimens" + DOT + "2 majors / soldiers with images", ResultCounts.compareImages(463, "major", 2, false));
        assertEquals("463 specimens" + DOT + "40 specimens with images", ResultCounts.compareImages(463, "all", 40, false));
        assertEquals("1 specimen" + DOT + "1 specimen with images", ResultCounts.compareImages(1, "all", 1, false));
        // images from all of AntWeb: the second number is not a part of the first
        assertEquals("463 specimens in this search" + DOT + "58 workers with images, from all of AntWeb", ResultCounts.compareImages(463, "worker", 58, true));
        // a caste without an image; no image at all; no specimen
        assertEquals("463 specimens" + DOT + "no male with images", ResultCounts.compareImages(463, "male", 0, false));
        assertEquals("None of these 4,565 specimens has images.", ResultCounts.compareImages(4565, "all", 0, false));
        assertEquals("No specimens match this search.", ResultCounts.compareImages(0, "all", 0, false));
        // the page's data: a line for each choice of View and Caste
        Map<String, String> lines = ResultCounts.compareImagesLines(463, false, (view, caste) -> "worker".equals(caste) ? ("h".equals(view) ? 21 : 20) : "all".equals(caste) ? 40 : 0);
        assertEquals(20, lines.size());
        assertEquals("463 specimens" + DOT + "21 workers with a head image", lines.get("h|worker"));
        assertEquals("463 specimens" + DOT + "20 workers with images", lines.get("all|worker"));
        assertEquals("463 specimens" + DOT + "40 specimens with a profile image", lines.get("p|all"));
        // the chooser of more than ten species
        assertEquals("4,565 specimens" + DOT + "27 taxa with images", ResultCounts.compareChooser(4565, 27));
    }

    /** A map of more than 1,000 specimens: a colour per species when it can show them, else it says why not
     *  (Brian Fisher, 22 Dec 2026: four species, 2,078 specimens, all dots red and no legend). */
    public void testMapOfManySpecimens() {
        // coloured: it reads like the small map
        assertEquals("4 taxa \u00b7 2,078 specimens \u00b7 297 unique map points \u00b7 36 specimens without coordinates\n333 recorded localities. One dot per map point, split where species share it.",
            ResultCounts.map(4, true, counts(2078, 297, 36, 333), 297, true, null));
        assertEquals("None of these 2,078 specimens has coordinates.", ResultCounts.map(4, false, counts(2078, 0, 2078, 333), 0, true, null));
        // not coloured: the line says why, and what to do
        assertEquals("27 taxa are too many to colour; tick up to 10 on the species list to see each in its own colour.",
            ResultCounts.mapWhy(org.calacademy.antweb.search.MapMode.Mode.TOO_MANY_SPECIES, 27, false, 900));
        assertEquals("27 taxa are too many to colour; tick up to 10 on the species list to see each in its own colour.",
            ResultCounts.mapWhy(org.calacademy.antweb.search.MapMode.Mode.TOO_MANY_SPECIES, 27, true, 900));
        assertEquals("8 taxa at their map points would be 6,214 dots, more than the 5,000 the map colours; narrow the search, or tick fewer on the species list, to see each in its own colour.",
            ResultCounts.mapWhy(org.calacademy.antweb.search.MapMode.Mode.TOO_MANY_DOTS, 8, false, 6214));
        assertNull(ResultCounts.mapWhy(org.calacademy.antweb.search.MapMode.Mode.ONE_SPECIES, 1, false, 90));
        assertNull(ResultCounts.mapWhy(org.calacademy.antweb.search.MapMode.Mode.NO_DOTS, 4, false, 0));
        assertNull(ResultCounts.mapWhy(org.calacademy.antweb.search.MapMode.Mode.COLOURED, 4, false, 500));
        assertNull(ResultCounts.mapWhy(null, 4, false, 500));
        assertEquals("27 taxa \u00b7 4,565 specimens \u00b7 375 unique map points \u00b7 28 specimens without coordinates\n403 recorded localities. One dot per map point: 27 taxa are too many to colour; tick up to 10 on the species list to see each in its own colour.",
            ResultCounts.map(27, false, counts(4565, 375, 28, 403), 375, false, ResultCounts.mapWhy(org.calacademy.antweb.search.MapMode.Mode.TOO_MANY_SPECIES, 27, false, 900)));
        // one number of species in the line (the full run of #522, 23 Dec 2026: "26 species: ... 27 species are too
        // many to colour"): the species are those of the line; "(indet)" has a colour in a legend and is no species
        org.calacademy.antweb.search.MapMode.Mode many = org.calacademy.antweb.search.MapMode.Mode.TOO_MANY_SPECIES;
        assertEquals("26 taxa are too many to colour; tick up to 10 on the species list to see each in its own colour.",
            ResultCounts.mapWhy(many, 26, 27, false, 900));
        assertEquals("26 taxa \u00b7 4,565 specimens \u00b7 375 unique map points \u00b7 28 specimens without coordinates\n403 recorded localities. One dot per map point: 26 taxa are too many to colour; tick up to 10 on the species list to see each in its own colour.",
            ResultCounts.map(26, false, counts(4565, 375, 28, 403), 375, false, ResultCounts.mapWhy(many, 26, 27, false, 900)));
        // the species alone would have colours: the unidentified names are said, so the sentence stays true
        assertEquals("10 taxa and 1 name of unidentified material are too many to colour; tick up to 10 on the species list to see each in its own colour.",
            ResultCounts.mapWhy(many, 10, 11, false, 900));
        assertEquals("12 names of unidentified material are too many to colour; tick up to 10 on the species list to see each in its own colour.",
            ResultCounts.mapWhy(many, 0, 12, false, 900));
        assertEquals("8 taxa and 2 names of unidentified material at their map points would be 6,214 dots, more than the 5,000 the map colours; narrow the search, or tick fewer on the species list, to see each in its own colour.",
            ResultCounts.mapWhy(org.calacademy.antweb.search.MapMode.Mode.TOO_MANY_DOTS, 8, 10, false, 6214));
        // no reason to give (a map by locality that was asked for, one species)
        assertEquals("1 taxon \u00b7 1,200 specimens \u00b7 90 unique map points\n90 recorded localities. One dot per map point.",
            ResultCounts.map(1, true, counts(1200, 90, 0, 90), 90, false, null));
        // the reason never stands on a coloured map or on one without a point
        assertEquals("3 taxa \u00b7 463 specimens \u00b7 106 unique map points\n106 recorded localities. One dot per map point, split where species share it.",
            ResultCounts.map(3, true, counts(463, 106, 0, 106), 106, true, "x"));
        assertEquals("None of these 12 specimens has coordinates.", ResultCounts.map(2, false, counts(12, 0, 12, 3), 0, false, "x"));
    }

    private static org.calacademy.antweb.MapCounts counts(int specimens, int points, int without, int localities) {
        return test.org.calacademy.antweb.MapCountsTest.counts(specimens, points, without, localities);
    }

    /** Map: the numbers of MapCounts after the number of species (D-530, D-719). */
    public void testMap() {
        // the map's cap
        assertEquals("300 taxa \u00b7 9,500 specimens \u00b7 9,000 unique map points\n9,500 recorded localities. The map shows 8,000 of the 9,000 map points,"
            + " the first by species name (the most it can draw); narrow the search to see the others. One dot per map point.",
            ResultCounts.map(300, false, counts(9500, 9000, 0, 9500), 8000, false, null));
        // nothing counted as a species (specimens not identified to genus): no lead
        assertEquals("12 specimens \u00b7 3 unique map points\n3 recorded localities. One dot per map point, split where species share it.", ResultCounts.map(0, false, counts(12, 3, 0, 3), 3, true, null));
        // no coordinates
        assertEquals("The 1 specimen of this search has no coordinates.", ResultCounts.map(1, false, counts(1, 0, 1, 1), 0, true, null));
        assertEquals("No specimens match this search.", ResultCounts.map(0, false, new org.calacademy.antweb.MapCounts(), 0, true, null));
    }

    /** 105 species and 2 subspecies are 107 taxa, and Valid says 106: the guide gives a species and its subspecies one entry
     *  (28 Dec 2026, Comoros and Mayotte). Said only where the search has subspecies. */
    public void testFieldGuideSaysThatSubspeciesShareAnEntry() {
        assertEquals("Valid and Curated count entries of the guide: a species and its subspecies share one entry.", ResultCounts.fieldGuideEntries(new int[] {105, 2, 41}));
        assertNull(ResultCounts.fieldGuideEntries(new int[] {105, 0, 41}));
        assertNull(ResultCounts.fieldGuideEntries(null));
    }

    /** Field guide: the line says what the guide shows, and how to see the names a choice leaves out. */
    public void testFieldGuide() {
        // Names: Valid (the default)
        assertEquals("10 valid species of 27 taxa", ResultCounts.fieldGuide(27, 10, 10, "valid", false));
        assertNull(ResultCounts.fieldGuideHint(10, 10, false));
        assertEquals("1 valid species of 2 taxa", ResultCounts.fieldGuide(2, 1, 1, "valid", false));
        assertEquals("1,104 valid species of 2,087 taxa", ResultCounts.fieldGuide(2087, 1104, 1104, "valid", false));
        // every name is a valid species: nothing left out, no hint
        assertEquals("15 valid species", ResultCounts.fieldGuide(15, 15, 15, "valid", false));
        assertNull(ResultCounts.fieldGuideHint(15, 15, false));
        // All names
        assertEquals("27 taxa", ResultCounts.fieldGuide(27, 27, 27, null, false));
        assertNull(ResultCounts.fieldGuideHint(27, 27, false));
        // Only species with images: the number left, only when that option is on
        assertEquals("10 valid species of 27 taxa" + DOT + "6 with images", ResultCounts.fieldGuide(27, 10, 6, "valid", true));
        assertEquals("Switch off Only taxa with images to see the others.", ResultCounts.fieldGuideHint(10, 6, true));
        assertEquals("27 taxa" + DOT + "13 with images", ResultCounts.fieldGuide(27, 27, 13, null, true));
        assertEquals("Switch off Only taxa with images to see the others.", ResultCounts.fieldGuideHint(27, 13, true));
        assertEquals("15 valid species" + DOT + "12 with images", ResultCounts.fieldGuide(15, 15, 12, "valid", true));
        assertEquals("Switch off Only taxa with images to see the others.", ResultCounts.fieldGuideHint(15, 12, true));
        assertNull(ResultCounts.fieldGuideHint(10, 10, true));
        // nothing left: the yellow bar says how to see them (FieldGuideOptions.note), the line has no hint
        assertEquals("0 valid species of 15 taxa", ResultCounts.fieldGuide(15, 0, 0, "valid", false));
        assertNull(ResultCounts.fieldGuideHint(0, 0, false));
        assertNull(ResultCounts.fieldGuide(0, 0, 0, "valid", false));
    }

    /** The notice of a view narrowed by ticks names the ticked names once. */
    public void testNotice() {
        List<String> three = Arrays.asList("Mystrium barrybressleri", "mystrium eques", "Mystrium  janovitzi");
        assertEquals("Only the 3 ticked names: Mystrium barrybressleri, Mystrium eques, Mystrium janovitzi.", ResultCounts.notice(three));
        assertEquals("Only the 1 ticked name: Mystrium eques.", ResultCounts.notice(Arrays.asList("Mystrium eques")));
        // up to six are written out
        List<String> six = Arrays.asList("A a", "B b", "C c", "D d", "E e", "F f");
        assertEquals("Only the 6 ticked names: A a, B b, C c, D d, E e, F f.", ResultCounts.notice(six));
        // over six: the first three and the number of the others; the tooltip has them all
        List<String> many = new ArrayList<>();
        for (int i = 0; i < 26; i++) many.add("Genus species" + (char) ('a' + i));
        assertEquals("Only the 26 ticked names: Genus speciesa, Genus speciesb, Genus speciesc and 23 more.", ResultCounts.notice(many));
        assertTrue(ResultCounts.noticeAll(many).endsWith("Genus speciesy, Genus speciesz"));
        assertEquals(26, ResultCounts.noticeAll(many).split(", ").length);
    }

    /** The names of the notice in italics by the site's rule: codes and "(indet)" upright; escaped. */
    public void testNoticeHtml() {
        assertEquals("Only the 3 ticked names: <i>Mystrium eques</i>, <i>Pheidole</i> mg048, <i>Camponotus</i> (indet).",
            ResultCounts.noticeHtml(Arrays.asList("Mystrium eques", "Pheidole mg048", "Camponotus (indet)")));
        assertEquals("Only the 1 ticked name: <i>Aa</i> &lt;b&gt;.", ResultCounts.noticeHtml(Arrays.asList("Aa <b>")));
    }

    /** The Searched line shows the search as typed and is not changed by ticking: on a view of ticked names it has
     *  the name criterion of the whole search (allName, allSearchType), not the ticked names. */
    public void testSearchedLineOfATickedView() {
        SearchParameters p = new SearchParameters();
        p.setName("Mystrium barrybressleri\nMystrium eques\nMystrium janovitzi");   // the ticked names
        p.setSearchType("equals");
        p.setCountry("Madagascar");
        String whole = AdvancedSearchAction.getSearchLineOfAll(p, "Mystrium", "contains");
        assertEquals("Name contains Mystrium \u00b7 Country is Madagascar", whole);
        assertFalse(whole.contains("eques") || whole.contains("ticked"));
        // the same line as the whole search's own
        SearchParameters all = new SearchParameters();
        all.setName("Mystrium");
        all.setSearchType("contains");
        all.setCountry("Madagascar");
        assertEquals(AdvancedSearchAction.getSearchLine(all), whole);
        // the search had no name criterion: none in the line
        assertEquals("Country is Madagascar", AdvancedSearchAction.getSearchLineOfAll(p, null, null));
        assertEquals("Country is Madagascar", AdvancedSearchAction.getSearchLineOfAll(p, "", ""));
        // a typed list keeps its wording: "3 names: A, B, C"
        assertEquals("3 names: Aa bb, Cc dd, Ee ff \u00b7 Country is Madagascar", AdvancedSearchAction.getSearchLineOfAll(p, "Aa bb\nCc dd\nEe ff", "equals"));
        assertEquals("3 names: Mystrium barrybressleri, Mystrium eques, Mystrium janovitzi \u00b7 Country is Madagascar", AdvancedSearchAction.getSearchLine(p));
    }

    /** A search cut at its limit says so plainly at the end of its one count line (a visitor, 22 Dec 2026: "2,128
     *  species (from 50,000 specimens) (Search Results truncated due to result set size)." with the summary split
     *  around it). */
    public void testATruncatedSearchSaysSoAtTheEndOfItsCountLine() {
        String line = ResultCounts.speciesList("species", 2128, 0, 900, 12, 50000, 1500, 400, false);
        assertEquals(line + DOT + "the search stopped at 50,000 specimens, so these counts are incomplete", ResultCounts.truncated(line, 50000));
        assertEquals(line, ResultCounts.truncated(line, 0));
        assertEquals(line, ResultCounts.truncated(line, -1));
        String cut = ResultCounts.truncated(line, 50000);
        assertFalse(cut.contains("truncated") || cut.contains(") ("));
        assertEquals("the search stopped at 1 specimen, so these counts are incomplete", ResultCounts.truncated("", 1));
    }

    /** The download says what the file will hold, in one wording (a visitor, 22 Dec 2026: "Download the 5,007
     *  specimen records" promised more than the 5,000 the file gives). */
    public void testACappedDownloadSaysTheFirstOf() {
        assertEquals("The specimen records of this search as a tab-delimited file.", ResultCounts.downloadTitle(5007, 0));     // no cap
        assertEquals("The specimen records of this search as a tab-delimited file.", ResultCounts.downloadTitle(463, 5000));   // under the cap
        assertEquals("The specimen records of this search as a tab-delimited file.", ResultCounts.downloadTitle(5000, 5000));
        assertEquals("The first 5,000 of 5,007 specimen records of this search as a tab-delimited file.", ResultCounts.downloadTitle(5007, 5000));
        // the number of specimens is not known on this view: the cap is still said
        assertEquals("The specimen records of this search as a tab-delimited file (up to 5,000).", ResultCounts.downloadTitle(-1, 5000));
        // the same words under the tools
        assertEquals("the first 5,000 of 5,007 specimen records", ResultCounts.firstOf(5007, 5000));
        assertNull(ResultCounts.firstOf(463, 5000));
        assertNull(ResultCounts.firstOf(5007, 0));
        assertNull(ResultCounts.firstOf(-1, 5000));
    }

    /** The chooser of Compare images: its button to View images says where it goes (a tester, 22 Dec 2026). */
    public void testTheChooserButtonToViewImages() {
        assertEquals("View all images (29 specimens)", ResultCounts.viewAll(29));
        assertEquals("View all images (1,204 specimens)", ResultCounts.viewAll(1204));
        assertEquals("View all images (1 specimen)", ResultCounts.viewAll(1));
        assertEquals("View all images", ResultCounts.viewAll(-1));   // the number is not known
        // Production review of 9.5.0 (23 Dec 2026): a number counted in all of AntWeb says so wherever it stands, so it
        // is not read as the same thing as the search's own number ("140 species with images" under One per species,
        // "122" under All specimens; the chooser's "194 specimens" beside the Species list's 183)
        assertEquals("View all images (194 specimens, from all of AntWeb)", ResultCounts.viewAll(194, true));
        assertEquals("View all images (194 specimens)", ResultCounts.viewAll(194, false));
        assertEquals("4,565 specimens in this search" + DOT + "13 taxa with images, from all of AntWeb", ResultCounts.compareChooser(4565, 13, true));
        assertEquals("4,565 specimens" + DOT + "13 taxa with images", ResultCounts.compareChooser(4565, 13, false));
        assertEquals("140 taxa with images, from all of AntWeb \u00b7 One specimen per taxon", ResultCounts.viewImages(140, 140, true, 1, 140, 4565, true));
        assertEquals("140 taxa with images" + DOT + "900 specimens with images, from all of AntWeb" + DOT + "1\u2013300 shown",
            ResultCounts.viewImages(140, 900, false, 1, 300, 4565, true));
        assertEquals("122 taxa with images \u00b7 One specimen per taxon", ResultCounts.viewImages(122, 122, true, 1, 122, 4565, false));
        assertEquals("Opens View images with every specimen that has an image", ResultCounts.VIEW_ALL_TITLE);
    }

    /** Compare images with Show = One per species: the line counts the species shown (a visitor, 22 Dec 2026: it
     *  stayed "463 specimens · 8 queens with images" with 3 shown), in the form of View images' one per species. */
    public void testCompareImagesOnePerSpecies() {
        assertEquals("463 specimens" + DOT + "3 taxa with images \u00b7 One queen per taxon", ResultCounts.compareImagesOne(463, "queen", 3, false));
        assertEquals("463 specimens" + DOT + "1 taxon with images \u00b7 One worker per taxon", ResultCounts.compareImagesOne(463, "worker", 1, false));
        assertEquals("463 specimens" + DOT + "3 taxa with images \u00b7 One major / soldier per taxon", ResultCounts.compareImagesOne(463, "major", 3, false));
        assertEquals("463 specimens" + DOT + "3 taxa with images \u00b7 One specimen of each caste per taxon", ResultCounts.compareImagesOne(463, "all", 3, false));
        assertEquals("12 specimens in this search" + DOT + "3 taxa with images, from all of AntWeb \u00b7 One queen per taxon", ResultCounts.compareImagesOne(12, "queen", 3, true));
        assertEquals("463 specimens" + DOT + "no queen with images", ResultCounts.compareImagesOne(463, "queen", 0, false));
        assertEquals("None of these 463 specimens has images.", ResultCounts.compareImagesOne(463, "all", 0, false));
        assertEquals(ResultCounts.compareImagesOne(463, "h", "queen", 2, 0, false),
            ResultCounts.compareImagesLinesOne(463, false, (view, caste) -> 2).get("h|queen"));
    }

    /** A pasted list of codes with Show = One per species (23 Dec 2026): the part of its line that counts the rows. */
    public void testCodeListOnePerSpecies() {
        assertEquals("5 taxa with images \u00b7 One specimen per taxon", ResultCounts.listOne(5, 0));
        assertEquals("1,234 taxa with images \u00b7 One specimen per taxon" + DOT + "1 specimen not identified to species", ResultCounts.listOne(1234, 1));
        assertEquals("2 taxa with images \u00b7 One specimen per taxon" + DOT + "3 specimens not identified to species", ResultCounts.listOne(2, 3));
    }

    /** Brian Fisher, 23 Dec 2026: "When some are left out, say so in one line with a link, for example '12
     *  red-flagged specimens not shown: show them.'" No line when none is left out. */
    public void testTheLineOfRedFlaggedSpecimensNotShown() {
        assertEquals("12 red-flagged specimens not shown:", ResultCounts.redFlaggedNotShown(12));
        assertEquals("show them", ResultCounts.redFlaggedShowLink(12));
        assertEquals("1 red-flagged specimen not shown:", ResultCounts.redFlaggedNotShown(1));
        assertEquals("show it", ResultCounts.redFlaggedShowLink(1));
        assertEquals("show only them", ResultCounts.redFlaggedOnlyLink(12));
        assertEquals("show only it", ResultCounts.redFlaggedOnlyLink(1));
        assertEquals("1,234 red-flagged specimens not shown:", ResultCounts.redFlaggedNotShown(1234));
        assertNull(ResultCounts.redFlaggedNotShown(0));
        assertNull(ResultCounts.redFlaggedNotShown(-1));
        assertEquals("Red-flagged", ResultCounts.RED_FLAGGED);
    }

    /**
     * Final review, 24 Dec 2026 (Mystrium, 103 imaged specimens): with View = Head the Caste buttons read Worker 55,
     * Queen 24, Male 19, All 98 and the line "99 workers with images": the numbers count the specimens with an image
     * of the view shown, and the words said every imaged specimen. The line now says the view. With images from all of
     * AntWeb the line gave two numbers of two scopes ("84 specimens · 99 workers with images, from all of AntWeb"):
     * each number says its scope (D-IMG-4, D-NUM-2).
     */
    public void testCompareImagesSaysTheViewAndEachNumbersScope() {
        assertEquals("463 specimens" + DOT + "55 workers with a head image", ResultCounts.compareImages(463, "h", "worker", 55, false));
        assertEquals("463 specimens" + DOT + "1 queen with a profile image", ResultCounts.compareImages(463, "p", "queen", 1, false));
        assertEquals("463 specimens" + DOT + "97 specimens with a dorsal image", ResultCounts.compareImages(463, "d", "all", 97, false));
        assertEquals("463 specimens" + DOT + "103 specimens with images", ResultCounts.compareImages(463, "all", "all", 103, false));
        assertEquals("463 specimens" + DOT + "no male with a head image", ResultCounts.compareImages(463, "h", "male", 0, false));
        assertEquals("84 specimens in this search" + DOT + "99 workers with a head image, from all of AntWeb", ResultCounts.compareImages(84, "h", "worker", 99, true));
        assertEquals("1 specimen in this search" + DOT + "99 specimens with images, from all of AntWeb", ResultCounts.compareImages(1, "all", "all", 99, true));
        // the specimens of the search not known: the second number alone, with its scope
        assertEquals("99 workers with a head image, from all of AntWeb", ResultCounts.compareImages(-1, "h", "worker", 99, true));
        // One per species
        assertEquals("463 specimens" + DOT + "3 taxa with a head image \u00b7 One queen per taxon", ResultCounts.compareImagesOne(463, "h", "queen", 3, 0, false));
        assertEquals("463 specimens" + DOT + "3 taxa with images \u00b7 One specimen of each caste per taxon", ResultCounts.compareImagesOne(463, "all", "all", 3, 0, false));
        assertEquals("84 specimens in this search" + DOT + "3 taxa with a dorsal image, from all of AntWeb \u00b7 One worker per taxon", ResultCounts.compareImagesOne(84, "d", "worker", 3, 0, true));
        assertEquals("220 specimens" + DOT + "3 taxa with a head image \u00b7 One worker per taxon" + DOT + "1 name not identified to species",
            ResultCounts.compareImagesOne(220, "h", "worker", 3, 1, false));
        assertEquals("84 specimens in this search" + DOT + "3 taxa with a head image, from all of AntWeb \u00b7 One queen per taxon",
            ResultCounts.compareImagesLinesOne(84, true, (view, caste) -> 3).get("h|queen"));
    }

    /** Final review, 24 Dec 2026: the map said "tick up to 10 on the species list" without a way to that list: the
     *  two words are a link to the Species list of the same search. Any other line is left as it is. */
    public void testTheMapLineLinksToTheSpeciesList() {
        String line = "26 taxa \u00b7 4,524 specimens at 401 localities. One dot per locality: 26 taxa are too many to colour; tick up to 10 on the species list to see each in its own colour.";
        String html = ResultCounts.linkSpeciesList(line, "https://x/advancedSearch.do?genus=a&b=\"c&resultRank=species&output=list");
        assertEquals("26 taxa \u00b7 4,524 specimens at 401 localities. One dot per locality: 26 taxa are too many to colour; tick up to 10 on the "
            + "<a id=\"map_to_species_list\" href=\"https://x/advancedSearch.do?genus=a&amp;b=&quot;c&amp;resultRank=species&amp;output=list\">species list</a>"
            + " to see each in its own colour.", html);
        assertEquals("3 taxa \u00b7 463 specimens at 106 localities.", ResultCounts.linkSpeciesList("3 taxa \u00b7 463 specimens at 106 localities.", "https://x/"));
        assertEquals(line, ResultCounts.linkSpeciesList(line, null));
        assertEquals("", ResultCounts.linkSpeciesList(null, "https://x/"));
    }
}
