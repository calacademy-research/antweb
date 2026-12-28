package test.org.calacademy.antweb.util;

import java.util.HashMap;
import java.util.Map;

import junit.framework.TestCase;

import org.calacademy.antweb.util.PageScope;

/**
 * What a page is about comes from its own address, never from the HTTP session (2026-12-21): the kind of place the
 * parameters name (PageScope.placeKind, the order OverviewMgr.findOverview resolves them in), the shot view
 * (imgView=) and the caste (caste=) of the images pages with their defaults, the heading of the names with no image
 * and the hidden fields that carry the place through the compare form. Pure logic, no servlet and no database.
 * Live pages: tests/e2e/test_scope_from_address.py; sources: tests/unit/test_scope_from_address.py.
 */
public class PageScopeTest extends TestCase {

    private static Map<String, String> params(String... keyValues) {
        Map<String, String> m = new HashMap<>();
        for (int i = 0; i < keyValues.length; i += 2) m.put(keyValues[i], keyValues[i + 1]);
        return m;
    }

    public void testNoPlaceParameterMeansNoPlace() {
        assertNull(PageScope.placeKind(params()));
        // a taxon, a specimen, a sort: none of these is a place
        assertNull(PageScope.placeKind(params("genus", "camponotus", "rank", "genus", "orderBy", "images")));
        assertNull(PageScope.placeKind(params("name", "casent0100367")));
        assertNull(PageScope.placeKind(params("code", "casent0100367", "caste", "male", "statusSet", "valid")));
    }

    public void testEachKindOfPlace() {
        assertEquals("project", PageScope.placeKind(params("project", "allantwebants")));
        assertEquals("project", PageScope.placeKind(params("projectName", "madagascarants")));
        assertEquals("museum", PageScope.placeKind(params("museumCode", "CASC")));
        assertEquals("geolocale", PageScope.placeKind(params("geolocaleId", "12")));
        assertEquals("region", PageScope.placeKind(params("regionName", "Africa")));
        assertEquals("subregion", PageScope.placeKind(params("subregionName", "Eastern Africa")));
        assertEquals("country", PageScope.placeKind(params("countryName", "Madagascar")));
        assertEquals("adm1", PageScope.placeKind(params("countryName", "Madagascar", "adm1Name", "Diana")));
        assertEquals("adm1", PageScope.placeKind(params("adm1Name", "Diana")));
        assertEquals("bioregion", PageScope.placeKind(params("bioregionName", "Malagasy")));
    }

    public void testOrderWhenSeveralAreNamed() {
        // the order of OverviewMgr.findOverview: project, museum, geolocale id, region, subregion, country, adm1, bioregion
        assertEquals("project", PageScope.placeKind(params("project", "allantwebants", "countryName", "Comoros")));
        assertEquals("museum", PageScope.placeKind(params("museumCode", "CASC", "countryName", "Comoros")));
        assertEquals("region", PageScope.placeKind(params("regionName", "Africa", "countryName", "Comoros")));
        assertEquals("country", PageScope.placeKind(params("countryName", "Comoros", "bioregionName", "Malagasy")));
    }

    public void testAdm1PageNamesItsStateWithName() {
        // adm1.do?name=Diana&country=Madagascar: only on the adm1 page is name= a place
        assertEquals("adm1", PageScope.placeKind(params("name", "Diana", "country", "Madagascar")::get, true));
        assertNull(PageScope.placeKind(params("name", "Diana", "country", "Madagascar")::get, false));
        assertNull(PageScope.placeKind(params()::get, true));
    }

    public void testPlaceQueryKeepsThePlaceThroughARedirect() {
        assertEquals("", PageScope.placeQuery(params("taxonName", "myrmicinaepheidole megacephala")::get));
        assertEquals("&countryName=Madagascar", PageScope.placeQuery(params("taxonName", "x", "countryName", "Madagascar")::get));
        assertEquals("&countryName=Madagascar&adm1Name=Diana", PageScope.placeQuery(params("adm1Name", "Diana", "countryName", "Madagascar")::get));
        assertEquals("&subregionName=Eastern+Africa", PageScope.placeQuery(params("subregionName", "Eastern Africa")::get));
        assertEquals("&countryName=C%C3%B4te+d%27Ivoire", PageScope.placeQuery(params("countryName", "C\u00f4te d'Ivoire")::get));
        assertEquals("&project=allantwebants", PageScope.placeQuery(params("project", "allantwebants", "countryName", "")::get));
    }

    public void testShotViewIsTheAddressThenTheLastChoiceThenHead() {
        assertEquals("a", PageScope.shot(null, "a"));
        assertEquals("a", PageScope.shot("zz", "a"));
        assertEquals("h", PageScope.shot("h", "a"));
        assertEquals("p", PageScope.shot("p", "a"));
        assertEquals("h", PageScope.shot(null, null));
        assertEquals("h", PageScope.shot(null, "<script>"));
    }

    public void testShotViewDefaultsToHead() {
        assertEquals("h", PageScope.shot(null));
        assertEquals("h", PageScope.shot(""));
        assertEquals("h", PageScope.shot("x"));
        assertEquals("h", PageScope.shot("<script>"));
        assertEquals("h", PageScope.shot("h"));
        assertEquals("p", PageScope.shot("p"));
        assertEquals("d", PageScope.shot("d"));
        assertEquals("a", PageScope.shot("a"));
        assertEquals("p", PageScope.shot(" P "));
    }

    public void testShotNames() {
        assertEquals("Head", PageScope.shotName("h"));
        assertEquals("Profile", PageScope.shotName("p"));
        assertEquals("Dorsal", PageScope.shotName("d"));
        assertEquals("All", PageScope.shotName("a"));
        assertEquals("Head", PageScope.shotName(null));
    }

    public void testCasteDefaultsToAllCastes() {
        assertEquals("default", PageScope.caste(null));
        assertEquals("default", PageScope.caste(""));
        assertEquals("default", PageScope.caste("  "));
        assertEquals("male", PageScope.caste("male"));
        assertEquals("alateDealateQueen", PageScope.caste("alateDealateQueen"));
    }

    public void testNoImageHeadingNamesTheCaste() {
        assertEquals("Taxa with no image in AntWeb (1,482)", PageScope.noImageHeading("Species", "default", 1482, "vetted", false));
        assertEquals("Taxa with no image in AntWeb (3)", PageScope.noImageHeading("Species", null, 3, "vetted", false));
        assertEquals("Taxa with no male image in AntWeb (1,482)", PageScope.noImageHeading("Species", "male", 1482, "vetted", false));
        assertEquals("Genera with no queen image in AntWeb (12)", PageScope.noImageHeading("Genera", "Queen", 12, "vetted", false));
        assertEquals("Taxa with no alate male image in AntWeb (7)", PageScope.noImageHeading("Species", "Alate Male", 7, "vetted", false));
        // the word follows the view (D-TAX-1)
        assertEquals("Valid species and subspecies with no image in AntWeb (7)", PageScope.noImageHeading("Species", null, 7, "valid", false));
        assertEquals("Fossil species and subspecies with no image in AntWeb (7)", PageScope.noImageHeading("Species", null, 7, "fossil", false));
        assertEquals("Names with no image in AntWeb (7)", PageScope.noImageHeading("Species", null, 7, "notcurated", false));
        assertEquals("Names with no image in AntWeb (7)", PageScope.noImageHeading("Species", null, 7, "all", false));
        assertEquals("the other names are said apart", "Taxa with no image in AntWeb (7)", PageScope.noImageHeading("Species", null, 7, "all", true));
        assertEquals("Taxa with no image in AntWeb (7)", PageScope.noImageHeading("Species", null, 7, null, false));
    }

    public void testHiddenFieldsCarryThePlace() {
        assertEquals("<input form=\"getComparison\" type=\"hidden\" name=\"countryName\" value=\"Madagascar\">",
            PageScope.hiddenFields("countryName=Madagascar", "getComparison"));
        assertEquals("<input type=\"hidden\" name=\"adm1Name\" value=\"Diana\"><input type=\"hidden\" name=\"countryName\" value=\"Madagascar\">",
            PageScope.hiddenFields("adm1Name=Diana&countryName=Madagascar", null));
        assertEquals("<input type=\"hidden\" name=\"countryName\" value=\"Cote d&#39;Ivoire &lt;&quot;&gt;\">",
            PageScope.hiddenFields("countryName=Cote d'Ivoire <\">", null));
        assertEquals("", PageScope.hiddenFields(null, null));
        assertEquals("", PageScope.hiddenFields("", "f"));
        assertEquals("", PageScope.hiddenFields("novalue", "f"));
    }
}
