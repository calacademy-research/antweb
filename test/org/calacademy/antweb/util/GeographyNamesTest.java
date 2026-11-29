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
