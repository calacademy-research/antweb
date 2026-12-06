package test.org.calacademy.antweb.util;

import java.util.Arrays;
import java.util.List;

import junit.framework.TestCase;

import org.calacademy.antweb.util.GeographyNames;
import org.calacademy.antweb.util.GeographyNames.Name;
import org.calacademy.antweb.util.GeographyNames.Row;

/**
 * GeographyNames, the list of AntWeb's preferred country and adm1 spellings on bioregionCountryList.do (Phil Ward,
 * 2026-11-29) and its download: the same rows as tools/place/geography_names.py (tests/unit/test_geography_names.py
 * has the same cases). No database.
 */
public class GeographyNamesTest extends TestCase {

    private static Row r(String rank, String parent, String name, int valid, String validName, int live, String iso, String bioregion) {
        return new Row(rank, parent, name, valid == 1, validName, live == 1, iso, bioregion);
    }

    private static final List<Row> ROWS = Arrays.asList(
        r("country", "Eastern Africa", "Democratic Republic of the Congo", 1, "none", 1, "CD", "Afrotropical"),
        r("country", "", "DRC", 0, "Democratic Republic of the Congo", 0, "", null),
        r("country", "", "Belgian Congo", 0, "Zaire", 0, "", null),              // an old name of an old name (listed first)
        r("country", "", "Zaire", 0, "Democratic Republic of the Congo", 0, "null", null),
        r("country", "Indian Ocean", "Madagascar", 1, "", 1, "MG", "Malagasy"),
        r("country", "", "Old Land", 0, "", 0, "", null),                         // retired, names nothing: left out
        r("adm1", "Madagascar", "Diana", 1, null, 1, "", "Malagasy"),
        r("adm1", "Madagascar", "Antsiranana", 1, "none", 0, "", "Malagasy"),     // a former province: valid, not live
        r("adm1", "Madagascar", "Diego-Suarez", 0, "Diana", 0, "", null),
        r("adm1", "Madagascar", "DIANA", 0, "Diana", 0, "", null),
        r("adm1", "Madagascar", "Diana", 0, "Diana", 0, "", null),               // a row naming itself adds no variant
        r("adm1", "Zaire", "Kinshasa", 1, "", 1, "", "Afrotropical"),             // filed under an old country name
        r("adm1", "DRC", "Kinshasa City", 0, "Kinshasa", 0, "", null),
        r("adm1", "Madagascar", "Gone", 0, "", 0, "", null),                      // retired
        r("adm1", "Madagascar", "Nowhere", 0, "No Such Place", 0, "", null),      // names a place AntWeb has not
        r("adm2", "Madagascar", "Ambanja", 1, "", 1, "", null));

    public void testCountriesAToZWithTheirAdm1sAndVariants() {
        List<Name> c = GeographyNames.countries(ROWS);
        assertEquals(2, c.size());
        Name drc = c.get(0), mdg = c.get(1);
        assertEquals("Democratic Republic of the Congo", drc.value);
        assertEquals("CD", drc.iso);
        assertEquals("Belgian Congo | DRC | Zaire", drc.variantText());
        assertEquals(1, drc.adm1s.size());
        assertEquals("Kinshasa", drc.adm1s.get(0).value);
        assertEquals("Kinshasa City", drc.adm1s.get(0).variantText());
        assertEquals("Madagascar", mdg.value);
        assertEquals(2, mdg.adm1s.size());
        assertEquals("Antsiranana", mdg.adm1s.get(0).value);
        assertTrue("a former province is marked", mdg.adm1s.get(0).former());
        assertEquals("Diana", mdg.adm1s.get(1).value);
        assertFalse(mdg.adm1s.get(1).former());
        assertEquals("DIANA | Diego-Suarez", mdg.adm1s.get(1).variantText());
    }

    /** Michele Esposito, 2026-12-05: "214 adm1s also accepted: England | Great Britain | Scotland" read as if England
     *  and Scotland were accepted adm1s. They are what the Country column may hold. Brian Fisher, 2026-12-05: the nations are the adm1s, the
     *  counties and districts the adm2s, and the page says so. */
    public void testCountryNamesAreLabelledAndTheUnitedKingdomSaysWhatItsAdm1sAre() {
        List<Name> c = GeographyNames.countries(Arrays.asList(
            r("country", "Northern Europe", "United Kingdom", 1, "", 1, "GB", "Palearctic"),
            r("country", "", "England", 0, "United Kingdom", 0, "", null),
            r("adm1", "United Kingdom", "England", 1, "", 1, "", "Palearctic"),
            new Row("adm1", "United Kingdom", "Kent", false, "England", false, "", null, "adm2"),
            new Row("adm1", "United Kingdom", "Surrey", false, "England", false, "", null, "adm2"),
            new Row("adm1", "United Kingdom", "Eng.", false, "England", false, "", null, "geolocaleMgr"),
            r("country", "Indian Ocean", "Madagascar", 1, "", 1, "MG", "Malagasy"),
            r("adm1", "Madagascar", "Diana", 1, null, 1, "", "Malagasy"),
            r("adm1", "Madagascar", "Diego-Suarez", 0, "Diana", 0, "", null)));
        Name mdg = c.get(0), uk = c.get(1);
        assertEquals("United Kingdom", uk.value);
        assertEquals("in the Country column, also read as this country:", uk.variantLabel());
        assertEquals("also accepted:", mdg.adm1s.get(0).variantLabel());
        assertTrue(uk.note(), uk.note().contains("The adm1s of the United Kingdom are England, Scotland, Wales and Northern Ireland"));
        assertTrue(uk.note(), uk.note().contains("A county or district is the adm2"));
        assertEquals("", mdg.note());
        assertEquals("", uk.adm1s.get(0).note());
        // review of #428: the counties are not listed as other names of England, but as its adm2s
        Name england = uk.adm1s.get(0);
        assertEquals("Eng.", england.alsoText());
        assertEquals("Kent | Surrey", england.finerText());
        assertEquals("the download keeps every name an upload takes", "Eng. | Kent | Surrey", england.variantText());
        assertEquals("Diego-Suarez", mdg.adm1s.get(0).alsoText());
        assertEquals("", mdg.adm1s.get(0).finerText());
        assertTrue(GeographyNames.FINER_LABEL, GeographyNames.FINER_LABEL.contains("adm2"));
    }

    /** Review of #428: the code is live before the data change; until the nations are the valid adm1s the note would
     *  contradict the list under it, so it is not shown. */
    public void testNoNoteWhileTheCountiesAreStillTheAdm1s() {
        List<Name> c = GeographyNames.countries(Arrays.asList(
            r("country", "Northern Europe", "United Kingdom", 1, "", 1, "GB", "Palearctic"),
            r("adm1", "United Kingdom", "Kent", 1, "", 1, "", "Palearctic"),
            r("adm1", "United Kingdom", "England", 0, "", 0, "", null)));
        assertEquals("", c.get(0).note());
    }

    /** Review of #428 (second): the marker is read as the upload reads it (GeolocaleMgr.isAdm2Source: capitals and
     *  blanks aside), and the words before an adm1's adm2s fit any country, not only the United Kingdom. */
    public void testTheMarkerAndTheLabelFitAnyCountry() {
        List<Name> c = GeographyNames.countries(Arrays.asList(
            r("country", "Southern Europe", "Slovenia", 1, "", 1, "SI", "Palearctic"),
            r("adm1", "Slovenia", "Gorenjska", 1, "", 1, "", "Palearctic"),
            new Row("adm1", "Slovenia", "Kranj", false, "Gorenjska", false, "", null, " ADM2 "),
            new Row("adm1", "Slovenia", "Upper Carniola", false, "Gorenjska", false, "", null, "adm2x")));
        Name region = c.get(0).adm1s.get(0);
        assertEquals("Kranj", region.finerText());
        assertEquals("Upper Carniola", region.alsoText());
        assertEquals("only the United Kingdom has a note", "", c.get(0).note());
        assertFalse(GeographyNames.FINER_LABEL, GeographyNames.FINER_LABEL.contains("counties"));
        assertTrue(GeographyNames.FINER_LABEL, GeographyNames.FINER_LABEL.contains("adm2"));
    }

    /** 2026-12-06: another name of a finer unit (valid_name = the unit) is listed with the adm1's adm2 names, and stays
     *  a variant in the download (it is still read in the Adm1 column). */
    public void testAnotherNameOfAFinerUnitIsListedUnderTheAdm1() {
        List<Name> c = GeographyNames.countries(Arrays.asList(
            r("country", "Northern Europe", "United Kingdom", 1, "", 1, "GB", "Palearctic"),
            r("adm1", "United Kingdom", "England", 1, "", 1, "", "Palearctic"),
            new Row("adm1", "United Kingdom", "Durham, County", false, "England", false, "", null, "adm2"),
            new Row("adm1", "United Kingdom", "Durham", false, "Durham, County", false, "", null, "adm2"),
            new Row("adm1", "United Kingdom", "Co. Durham", false, "Durham", false, "", null, "antweb"),
            new Row("adm1", "United Kingdom", "Eng.", false, "England", false, "", null, "antweb")));
        Name england = c.get(0).adm1s.get(0);
        assertEquals(1, c.get(0).adm1s.size());
        assertEquals("Co. Durham | Durham | Durham, County", england.finerText());
        assertEquals("Eng.", england.alsoText());
        assertTrue(england.variants.contains("Durham") && england.variants.contains("Co. Durham"));
    }

    public void testTheDownloadIsTheFileOfGeographyNamesPy() {
        String tsv = GeographyNames.tsv(GeographyNames.countries(ROWS));
        assertEquals("level\tcountry\tvalue\tiso_code\tlive\tvariants\n"
            + "country\t\tDemocratic Republic of the Congo\tCD\t1\tBelgian Congo | DRC | Zaire\n"
            + "country\t\tMadagascar\tMG\t1\t\n"
            + "adm1\tDemocratic Republic of the Congo\tKinshasa\t\t1\tKinshasa City\n"
            + "adm1\tMadagascar\tAntsiranana\t\t0\t\n"
            + "adm1\tMadagascar\tDiana\t\t1\tDIANA | Diego-Suarez\n", tsv);
    }
}
