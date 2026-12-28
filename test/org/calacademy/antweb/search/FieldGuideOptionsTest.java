package test.org.calacademy.antweb.search;

import junit.framework.TestCase;

import org.calacademy.antweb.search.FieldGuideOptions;
import org.calacademy.antweb.search.SearchLinks;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The options of the field guide of a search (2026-12-22, Brian Fisher): Names (Valid, All names), Only species with
 * images, Caste (Worker, Queen, Male). Pure logic only (no database). Run by .github/workflows/tests.yaml.
 */
public class FieldGuideOptionsTest extends TestCase {

    private static final String Q = "searchMethod=advancedSearch&genus=Mystrium&country=Madagascar&output=fieldGuide";

    private static List<String[]> species() {
        List<String[]> rows = new ArrayList<>();
        rows.add(new String[] {"amblyoponinae", "mystrium", "barrybressleri"});
        rows.add(new String[] {"amblyoponinae", "mystrium", "mysticum"});
        rows.add(new String[] {"amblyoponinae", "mystrium", "rogeri"});
        rows.add(new String[] {"amblyoponinae", "mystrium", "mg01"});
        rows.add(new String[] {"amblyoponinae", "mystrium", "(indet)"});
        return rows;
    }

    private static List<String> names(List<String[]> rows) {
        List<String> names = new ArrayList<>();
        for (String[] row : rows) names.add(row[2]);
        return names;
    }

    /** Nothing in the address: every name of the search (27 Dec 2026, D-715; valid names only from 22 Dec), with or without images, workers. */
    public void testDefaults() {
        FieldGuideOptions o = FieldGuideOptions.of(null, null, null, null, null);
        assertNull(o.names);
        assertFalse(o.imagedOnly);
        assertEquals("worker", o.caste);
        assertFalse(o.filtered());
        assertEquals("", o.params());
        assertEquals("&namesView=curated", o.names("curated").params());
        assertEquals("", o.names("curated").names("all").params());
        // an old link: fgNames=valid shows the valid names, fgNames=all every name; the new parameter goes first
        assertEquals("valid", FieldGuideOptions.of(null, "valid", null, null, null).names);
        assertNull(FieldGuideOptions.of(null, "all", null, null, null).names);
        assertEquals("curated", FieldGuideOptions.of("curated", "valid", null, null, null).names);
        // the count line under the tool bar: a part that is not known (below 0) is left out
        assertEquals("27 taxa \u00b7 4,565 specimens \u00b7 13 with images", FieldGuideOptions.countLine(27, 4565, 13));
        assertEquals("27 taxa", FieldGuideOptions.countLine(27, -1, -1));
        assertEquals("1 taxon \u00b7 1 specimen \u00b7 0 with images", FieldGuideOptions.countLine(1, 1, 0));
        assertNull(FieldGuideOptions.countLine(0, -1, -1));
        // values the page does not offer are the defaults
        o = FieldGuideOptions.of("morpho", null, "yes", "soldier", "");
        assertNull(o.names);
        assertFalse(o.imagedOnly);
        assertEquals("worker", o.caste);
    }

    public void testTheAddressSaysTheChoices() {
        FieldGuideOptions o = FieldGuideOptions.of("valid", null, "1", "queen", null);
        assertEquals("valid", o.names);
        assertTrue(o.imagedOnly);
        assertEquals("queen", o.caste);
        assertTrue(o.filtered());
        assertEquals("&namesView=valid&fgImaged=1&fgCaste=queen", o.params());
        assertEquals("&fgCaste=male", FieldGuideOptions.of(null, null, null, "male", null).params());
        assertEquals("", FieldGuideOptions.of(null, null, "0", "worker", null).params());
    }

    /** A search for queens showed queens (2026-10-27) and still does; Worker is then written in the address. */
    public void testTheCasteSearchedForIsTheDefault() {
        FieldGuideOptions o = FieldGuideOptions.of(null, null, null, null, "queen");
        assertEquals("queen", o.caste);
        assertEquals("", o.params());
        assertEquals("&fgCaste=worker", o.caste("worker").params());
        assertEquals("", o.caste("worker").caste("queen").params());
    }

    /** A switch's link is the page's own address with that one choice changed; the other choices stay. */
    public void testLinksKeepTheOtherChoices() {
        FieldGuideOptions o = FieldGuideOptions.of("valid", null, null, "queen", null);
        // an old link's fgNames is written as namesView
        assertEquals(Q + "&namesView=valid&fgCaste=queen", o.query(Q + "&fgNames=valid&fgCaste=queen"));
        assertEquals(Q + "&fgCaste=queen", o.names("all").query(Q + "&namesView=valid&fgCaste=queen"));
        assertEquals(Q + "&namesView=valid&fgImaged=1&fgCaste=queen", o.imaged(true).query(Q + "&namesView=valid&fgCaste=queen"));
        assertEquals(Q + "&namesView=valid", o.caste("worker").query(Q + "&namesView=valid&fgCaste=queen"));
        assertEquals("ticked=1&" + Q, FieldGuideOptions.of(null, null, null, null, null).query("fgImaged=1&ticked=1&" + Q));
    }

    /** The tool bar's other views, the way back to all species and Edit search do not carry the field guide's choices. */
    public void testOtherViewsDoNotGetTheChoices() {
        String q = "searchMethod=advancedSearch&genus=Mystrium";
        assertEquals(q, SearchLinks.baseQuery(q + "&output=fieldGuide&fgNames=valid&fgImaged=1&fgCaste=queen"));
        assertEquals(q, SearchLinks.allQuery(q + "&fgCaste=male&ticked=1"));
        assertEquals(q + "&output=fieldGuide", SearchLinks.formQuery(q + "&output=fieldGuide&fgNames=valid"));
        assertTrue(FieldGuideOptions.PARAMS.containsAll(Arrays.asList("fgNames", "fgImaged", "fgCaste")));
        assertEquals(3, FieldGuideOptions.PARAMS.size());
        // the choice of names is one choice of all views: it goes along
        assertEquals(q + "&namesView=curated", SearchLinks.baseQuery(q + "&namesView=curated&output=fieldGuide"));
    }

    public void testValidLeavesOutMorphospeciesAndIndet() {
        Set<String> valid = new HashSet<>(Arrays.asList(FieldGuideOptions.key("Mystrium", "barrybressleri"),
            FieldGuideOptions.key("mystrium", "mysticum"), FieldGuideOptions.key("mystrium", "rogeri")));
        Set<String> imaged = new HashSet<>(), curated = new HashSet<>(Arrays.asList(FieldGuideOptions.key("mystrium", "mg01")));
        assertEquals(Arrays.asList("barrybressleri", "mysticum", "rogeri"),
            names(FieldGuideOptions.of("valid", null, null, null, null).filter(species(), valid, curated, imaged)));
        assertEquals(Arrays.asList("barrybressleri", "mysticum", "rogeri", "mg01"),
            names(FieldGuideOptions.of("curated", null, null, null, null).filter(species(), valid, curated, imaged)));
        // the curated names of the search as taxon names, a subspecies too
        assertEquals(new HashSet<>(Arrays.asList("mystrium mg01")), FieldGuideOptions.keysOf(species(), Arrays.asList("amblyoponinaemystrium mg01", "amblyoponinaemystrium zz9 x")));
        // All specimen names: nothing is left out, in the order given
        assertEquals(5, FieldGuideOptions.of(null, null, null, null, null).filter(species(), valid, curated, imaged).size());
    }

    public void testOnlySpeciesWithImages() {
        Set<String> valid = new HashSet<>(Arrays.asList(FieldGuideOptions.key("mystrium", "mysticum"), FieldGuideOptions.key("mystrium", "rogeri"))), curated = new HashSet<>();
        Set<String> imaged = new HashSet<>(Arrays.asList(FieldGuideOptions.key("mystrium", "rogeri"), FieldGuideOptions.key("mystrium", "mg01")));
        assertEquals(Arrays.asList("rogeri", "mg01"), names(FieldGuideOptions.of(null, null, "1", null, null).filter(species(), valid, curated, imaged)));
        assertEquals(Arrays.asList("rogeri"), names(FieldGuideOptions.of("valid", null, "1", null, null).filter(species(), valid, curated, imaged)));
        // a row without a genus or species never matches
        List<String[]> odd = new ArrayList<>();
        odd.add(new String[] {null, null, null});
        assertEquals(0, FieldGuideOptions.of("valid", null, null, null, null).filter(odd, valid, curated, imaged).size());
    }

    /** The sentence counts what is left after the filters and says what was left out. */
    public void testTheNoteCountsAfterTheFilters() {
        assertNull(FieldGuideOptions.note(200, 200, null, false, 200));
        assertEquals("The field guide shows the first 200 species and morphospecies by name. Add criteria to the search, or tick taxa on the Species list, to choose which.",
            FieldGuideOptions.note(1412, 1412, null, false, 200));
        assertEquals("The field guide shows the first 200 valid species by name. Add criteria to the search, or tick taxa on the Species list, to choose which.",
            FieldGuideOptions.note(1104, 2087, "valid", false, 200));
        assertEquals("The field guide shows the first 200 species and morphospecies with images by name. Add criteria to the search, or tick taxa on the Species list, to choose which.",
            FieldGuideOptions.note(310, 2087, null, true, 200));
        // some names left out and the others shown: the count line says it
        // (ResultCounts.fieldGuide and the switch Names; 22 Dec 2026: it was a yellow bar under a line that said "27 taxa")
        assertNull(FieldGuideOptions.note(12, 15, "valid", true, 200));
        assertNull(FieldGuideOptions.note(1, 2, "valid", false, 200));
        assertNull(FieldGuideOptions.note(14, 27, "valid", false, 200));
        assertNull(FieldGuideOptions.note(15, 15, "valid", false, 200));
        assertEquals("None of the 15 species and morphospecies of this search is among the valid species with images. Choose All specimen names, or switch off Only taxa with images, to see them.",
            FieldGuideOptions.note(0, 15, "valid", true, 200));
        assertEquals("The 1 species or morphospecies of this search is not among the valid species. Choose All specimen names to see it.", FieldGuideOptions.note(0, 1, "valid", false, 200));
        assertEquals("None of the 3 species and morphospecies of this search is among the species and morphospecies with images. Switch off Only taxa with images to see them.",
            FieldGuideOptions.note(0, 3, null, true, 200));
        assertEquals("None of the 3 species and morphospecies of this search is among the valid species and curated morphospecies. Choose All specimen names to see them.",
            FieldGuideOptions.note(0, 3, "curated", false, 200));
        assertNull(FieldGuideOptions.note(0, 0, "valid", true, 200));
    }

    /** A species without an image of the caste chosen shows another, named in the words of Compare images. */
    public void testTheNoteOfAnotherCaste() {
        assertEquals("No image of a queen: a worker is shown.", FieldGuideOptions.casteNote("queen", "worker", null));
        assertEquals("No image of a male: a queen is shown.", FieldGuideOptions.casteNote("male", "Queen", "ergatoid"));
        assertEquals("No image of a worker: a major / soldier is shown.", FieldGuideOptions.casteNote("worker", "worker", "major/soldier"));
        assertEquals("No image of a queen: a specimen without a caste is shown.", FieldGuideOptions.casteNote("queen", null, null));
        assertNull(FieldGuideOptions.casteNote("queen", "queen", "alate/dealate"));
        assertNull(FieldGuideOptions.casteNote("worker", "worker", "normal"));
    }

    public void testTheWordsOfTheSwitches() {
        assertEquals("All specimen names", FieldGuideOptions.ALL_NAMES_LABEL);
        assertEquals("Only taxa with images", FieldGuideOptions.IMAGED_LABEL);
        assertEquals("Caste", FieldGuideOptions.CASTE_LABEL);
        assertEquals("Worker", FieldGuideOptions.casteLabel("worker"));
        assertEquals("Queen", FieldGuideOptions.casteLabel("queen"));
        assertEquals("Male", FieldGuideOptions.casteLabel("male"));
        assertEquals(Arrays.asList("worker", "queen", "male"), FieldGuideOptions.CASTES);
    }

    /** A visitor, 22 Dec 2026, "Mystrium (indet)" under All names: Worker said "No image of a worker: a male is
     *  shown.", Queen "No image of a queen: a worker is shown.", Male "No image of a male: a worker is shown." A
     *  worker and a male are imaged, so the first and the third are wrong. The entry shows a specimen of the caste
     *  asked for when the name has one with an image, and the note names the caste of the specimen pictured. */
    public void testThePictureIsOfTheCasteAskedForWhenTheNameHasOne() {
        // the imaged specimens of the name: {code, caste, subcaste}
        java.util.List<String[]> imaged = Arrays.asList(new String[] {"casent0000002", "male", null}, new String[] {"casent0000001", "worker", null});
        // Worker: the page's own choice came with the male; the worker is pictured, without a note
        assertEquals("casent0000001", FieldGuideOptions.pictured("worker", "casent0000002", imaged)[0]);
        assertNull(FieldGuideOptions.pictured("worker", "casent0000002", imaged)[1]);
        // Queen: none is imaged; the specimen shown stays, and the note names its caste
        assertEquals("casent0000001", FieldGuideOptions.pictured("queen", "casent0000001", imaged)[0]);
        assertEquals("No image of a queen: a worker is shown.", FieldGuideOptions.pictured("queen", "casent0000001", imaged)[1]);
        // Male: the worker came; the male is pictured, without a note
        assertEquals("casent0000002", FieldGuideOptions.pictured("male", "casent0000001", imaged)[0]);
        assertNull(FieldGuideOptions.pictured("male", "casent0000001", imaged)[1]);
        // the specimen shown is of the caste asked for: it stays (a curator's pick is not replaced)
        assertEquals("casent0000001", FieldGuideOptions.pictured("worker", "CASENT0000001", imaged)[0]);
        assertNull(FieldGuideOptions.pictured("worker", "CASENT0000001", imaged)[1]);
        // nothing came, a queen is asked for: the first imaged specimen by caste (worker, major, queen, male, other), named
        assertEquals("casent0000001", FieldGuideOptions.pictured("queen", null, imaged)[0]);
        assertEquals("No image of a queen: a worker is shown.", FieldGuideOptions.pictured("queen", null, imaged)[1]);
        // a major or soldier is not a (minor) worker, a specimen without a caste is named so
        java.util.List<String[]> odd = Arrays.asList(new String[] {"a1", "worker", "major/soldier"}, new String[] {"a2", "", ""});
        assertEquals("No image of a worker: a major / soldier is shown.", FieldGuideOptions.pictured("worker", "a1", odd)[1]);
        assertEquals("No image of a male: a specimen without a caste is shown.", FieldGuideOptions.pictured("male", "a2", odd)[1]);
        // no imaged specimen at all: nothing pictured, no note
        assertNull(FieldGuideOptions.pictured("worker", null, new java.util.ArrayList<>())[0]);
        assertNull(FieldGuideOptions.pictured("worker", null, null)[1]);
        // the shown specimen is not among the rows read (another name's specimen): it stays, without a claim about its caste
        assertEquals("zz9", FieldGuideOptions.pictured("queen", "zz9", imaged)[0]);
        assertNull(FieldGuideOptions.pictured("queen", "zz9", imaged)[1]);
    }
}
