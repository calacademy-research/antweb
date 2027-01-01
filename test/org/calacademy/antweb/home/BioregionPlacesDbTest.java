package test.org.calacademy.antweb.home;

import java.sql.Connection;
import java.util.Arrays;

import junit.framework.TestCase;

import org.calacademy.antweb.geolocale.Bioregion;
import org.calacademy.antweb.home.BioregionDb;

import static test.org.calacademy.antweb.util.NumbersTestDb.*;

/**
 * The places of a bioregion come from the database as Brian Fisher decided on 31 Dec 2026 (D-761): every valid country
 * and territory, whether or not the place's own page is live; the same query says which of them has no published page.
 * Run against the NumbersTestDb database. The line on the page: BioregionPlacesTest.
 */
public class BioregionPlacesDbTest extends TestCase {

    private static final String REGION = "Testregion D761";
    private Connection connection;

    @Override
    protected void setUp() throws Exception {
        connection = connect();
        fill(connection);
        exec(connection, "alter table geolocale add column bioregion varchar(64)");     // as on the servers
        exec(connection, "insert into geolocale (id, name, georank, parent, is_valid, is_live, bioregion) values"
            + " (990001, 'Zed Live', 'country', 'Nowhere', 1, 1, '" + REGION + "'),"
            + " (990002, 'Alpha No Page', 'country', 'Nowhere', 1, 0, '" + REGION + "'),"
            + " (990003, 'Mid Null Page', 'country', 'Nowhere', 1, null, '" + REGION + "'),"
            + " (990004, 'Not Valid', 'country', 'Nowhere', 0, 1, '" + REGION + "'),"
            + " (990005, 'A State', 'adm1', 'Zed Live', 1, 1, '" + REGION + "'),"
            + " (990006, 'Elsewhere', 'country', 'Nowhere', 1, 1, 'Other region'),"
            + " (990007, 'Quoted', 'country', 'Nowhere', 1, 0, 'It''s')");
    }

    @Override
    protected void tearDown() throws Exception {
        if (connection != null) {
            exec(connection, "delete from geolocale where id between 990001 and 990007");
            connection.close();
        }
    }

    private Bioregion filled(String name) throws Exception {
        Bioregion b = new Bioregion();
        b.setName(name);
        new BioregionDb(connection).fillCountries(b);
        return b;
    }

    public void testEveryValidCountryIsAPlaceOfTheBioregionLivePageOrNot() throws Exception {
        Bioregion b = filled(REGION);
        assertEquals(Arrays.asList("Alpha No Page", "Mid Null Page", "Zed Live"), b.getCountries());   // by name
    }

    public void testThePlacesWithoutAPublishedPageAreMarkedAndShownWithoutALink() throws Exception {
        Bioregion b = filled(REGION);
        assertEquals(2, b.getCountriesWithoutPage().size());
        assertTrue(b.getCountriesWithoutPage().contains("Alpha No Page"));
        assertTrue(b.getCountriesWithoutPage().contains("Mid Null Page"));    // no value stored: not published
        String line = b.getChildrenListDisplay("live", "overview", "country");
        assertTrue(line, line.contains("<span class=\"place-without-page\">Alpha No Page</span>"));
        assertTrue(line, line.contains("country.do?name=Zed"));
        assertFalse(line, line.contains("country.do?name=Alpha"));
        assertFalse(line, line.contains("Not Valid") || line.contains("A State") || line.contains("Elsewhere"));
    }

    public void testABioregionNameWithAQuoteIsAValueNotQueryText() throws Exception {
        Bioregion b = filled("It's");
        assertEquals(Arrays.asList("Quoted"), b.getCountries());
        assertTrue(filled("nothing' or '1'='1").getCountries().isEmpty());
    }
}
