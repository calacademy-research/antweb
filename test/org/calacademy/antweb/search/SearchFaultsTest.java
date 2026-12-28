package test.org.calacademy.antweb.search;

import java.util.ArrayList;
import java.util.List;

import junit.framework.TestCase;

import org.calacademy.antweb.search.AdvancedSearchResults;
import org.calacademy.antweb.search.ResultCounts;
import org.calacademy.antweb.search.SearchAction;
import org.calacademy.antweb.search.ResultItem;

/**
 * The open faults of the search tools after the releases of 23 and 24 Dec 2026 (Brian Fisher, 24 Dec 2026, 06:52:
 * "I think you should address these too"), without a database: the status icon of a genus or subfamily row is the
 * genus's or subfamily's own, the lines that offer or count something say only what is there, and every number says
 * its scope (definitions: counts say their scope; D-578, D-594).
 */
public class SearchFaultsTest extends TestCase {

    private static final String DOT = " \u00b7 ";

    private static ResultItem item(String subfamily, String genus, String species, String status) {
        ResultItem r = new ResultItem();
        r.setFamily("formicidae");
        r.setSubfamily(subfamily);
        r.setGenus(genus);
        r.setSpecies(species);
        r.setStatus(status);
        return r;
    }

    // 1. The status icon of a genus or subfamily row has its own test (RowStatusIconTest); here the words of the list.

    public void testTheHintOfAGenusOrSubfamilyListNamesItsRows() {
        assertEquals("Tick taxa, then use the buttons above to see only those.", ResultCounts.tickHint("species"));
        assertEquals("Tick genera, then use the buttons above to see only those.", ResultCounts.tickHint("genus"));
        assertEquals("Tick subfamilies, then use the buttons above to see only those.", ResultCounts.tickHint("subfamily"));
        assertEquals("Nothing ticked here: the buttons above show the taxa of this list. Clear ticks goes back to all taxa of the search.", ResultCounts.untickedHint("species"));
        assertEquals("Nothing ticked here: the buttons above show the genera of this list. Clear ticks goes back to all genera of the search.", ResultCounts.untickedHint("genus"));
        // these two lists are counted over the whole search above the limit, for an administrator too
        for (String output : new String[] {null, "", "list", "download"}) {
            assertTrue(output, SearchAction.isGroupedList("genus", output) && SearchAction.isGroupedList("subfamily", output));
            assertFalse(output, SearchAction.isGroupedList("species", output) || SearchAction.isGroupedList(null, output));
        }
        // a map of a cut search is drawn from the specimens held: never counted as if whole
        assertFalse(SearchAction.isGroupedList("genus", "mapLocality") || SearchAction.isGroupedList("subfamily", "mapSpecimen"));
        // "34 with images" had no noun on a list by genus or subfamily
        String genera = ResultCounts.speciesList("genus", 40, 0, 0, 0, 500, 34, 3, false);
        assertTrue(genera, genera.contains("34 genera with images"));
        assertFalse(genera, genera.contains(DOT + "34 with images"));
        String subfamilies = ResultCounts.speciesList("subfamily", 5, 0, 0, 0, 500, 1, 0, false);
        assertTrue(subfamilies, subfamilies.contains("1 subfamily with images"));
    }

    // 2. View images offered "41 specimens identified only to genus: show them" though none of the 41 has an image.
    public void testViewImagesOffersUnidentifiedMaterialOnlyWhenSomeOfItHasAnImage() {
        assertNull(ResultCounts.unidentifiedWithImages(41, 0, "genus"));
        assertNull(ResultCounts.unidentifiedWithImages(0, 0, "genus"));
        assertEquals("50 specimens identified only to genus, 4 of them with images", ResultCounts.unidentifiedWithImages(50, 4, "genus"));
        assertEquals("1 specimen identified only to genus, with images", ResultCounts.unidentifiedWithImages(1, 1, "genus"));
        assertEquals("show the 4 with images", ResultCounts.showImaged(4));
        assertEquals("show it", ResultCounts.showImaged(1));
    }

    // 3. "4,565 specimens · 13 species with images, from all of AntWeb" read as if 4,565 were all of AntWeb.
    public void testANumberOfTheSearchSaysSoBesideANumberFromAllOfAntWeb() {
        assertEquals("4,565 specimens in this search" + DOT + "13 taxa with images, from all of AntWeb",
            ResultCounts.compareChooser(4565, 13, true));
        assertEquals("the search's own numbers need no scope", "4,565 specimens" + DOT + "13 taxa with images", ResultCounts.compareChooser(4565, 13, false));
        assertEquals("463 specimens in this search" + DOT + "21 workers with images, from all of AntWeb",
            ResultCounts.compareImages(463, "worker", 21, true));
        assertEquals("463 specimens" + DOT + "21 workers with images", ResultCounts.compareImages(463, "worker", 21, false));
        String one = ResultCounts.compareImagesOne(463, "queen", 3, true);
        assertTrue(one, one.startsWith("463 specimens in this search" + DOT));
        assertTrue(one, one.endsWith(", from all of AntWeb" + DOT + "One queen per taxon"));
    }

    // 4. The map said "26 species: 4,565 specimens" and nothing of the 41 identified only to genus that the other
    //    views say apart; 4,524 + 41 = 4,565.
    public void testTheMapLineSaysTheSpecimensThatAreNotSpecies() {
        String line = "26 taxa \u00b7 4,565 specimens \u00b7 375 unique map points \u00b7 28 specimens without coordinates\n403 recorded localities. One dot per map point.";
        assertEquals(line + " 41 of the specimens are identified only to genus.", ResultCounts.mapUnidentified(line, 41, "genus"));
        assertEquals(line + " 1 of the specimens is identified only to subfamily.", ResultCounts.mapUnidentified(line, 1, "subfamily"));
        assertEquals(line, ResultCounts.mapUnidentified(line, 0, "genus"));
        assertNull(ResultCounts.mapUnidentified(null, 3, "genus"));
        assertEquals("a line that counts no specimen is left alone", ResultCounts.NO_SPECIMENS, ResultCounts.mapUnidentified(ResultCounts.NO_SPECIMENS, 3, "genus"));
    }

    // 5. Specimens: "463 specimens · 1–200 shown · 5 of these with images" while the search has 183 with images.
    public void testTheSpecimensLineGivesTheSearchsImagedNumber() {
        assertEquals("4,565 specimens" + DOT + "183 with images" + DOT + "1\u2013200 shown", ResultCounts.specimens(4565, 1, 200, 5, 183));
        assertEquals("4,565 specimens" + DOT + "1\u2013200 shown", ResultCounts.specimens(4565, 1, 200, 0, 0));
        // the search's number not known: the number of the rows shown says that it is
        assertEquals("463 specimens" + DOT + "1\u2013200 shown" + DOT + "5 of the 200 shown with images", ResultCounts.specimens(463, 1, 200, 5, -1));
        assertEquals("463 specimens" + DOT + "201\u2013400 shown" + DOT + "1 of the 200 shown with images", ResultCounts.specimens(463, 201, 400, 1, -1));
        // a list on one page: its rows are the search
        assertEquals("63 specimens" + DOT + "5 with images", ResultCounts.specimens(63, 1, 63, 5, -1));
        assertEquals("63 specimens" + DOT + "5 with images", ResultCounts.specimens(63, 1, 63, 5, 5));
    }

    // the item agreed 23 Dec 2026 17:50 (D-594): One per species from all of AntWeb gives both numbers
    public void testOnePerSpeciesFromAllOfAntWebAlsoGivesTheSearchsNumber() {
        assertEquals("140 taxa with images, from all of AntWeb \u00b7 One specimen per taxon" + DOT + "122 with images from this search",
            ResultCounts.viewImagesBoth("140 taxa with images, from all of AntWeb \u00b7 One specimen per taxon", 122));
        assertEquals("the rows shown stay the last part", "1,536 taxa with images" + DOT + "1,509 with images from this search" + DOT + "1\u2013300 shown",
            ResultCounts.viewImagesBoth("1,536 taxa with images" + DOT + "1\u2013300 shown", 1509));
        assertEquals("no second number when it is not known", "140 taxa with images, from all of AntWeb \u00b7 One specimen per taxon",
            ResultCounts.viewImagesBoth("140 taxa with images, from all of AntWeb \u00b7 One specimen per taxon", -1));
        assertEquals("140 taxa with images, from all of AntWeb \u00b7 One specimen per taxon" + DOT + "none with images from this search",
            ResultCounts.viewImagesBoth("140 taxa with images, from all of AntWeb \u00b7 One specimen per taxon", 0));
    }
}
