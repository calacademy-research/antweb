package test.org.calacademy.antweb.util;

import junit.framework.TestCase;

import org.calacademy.antweb.util.NotFound;

/**
 * The not-found page (reviewers, 2026-12-21): a missing specimen code or name is answered in plain words on a normal
 * page with a real title, never with "overview:<place>", and with links to the search page and Browse taxa. NotFound
 * writes the sentences and the page text; SpecimenAction and BrowseAction use it. No database.
 */
public class NotFoundTest extends TestCase {

    public void testAMissingSpecimenCodeIsNamedInPlainWords() {
        assertEquals("No specimen with the code casent9995966.", NotFound.specimen("casent9995966"));
    }

    public void testAMissingNameIsNamedInPlainWords() {
        assertEquals("Nothing in AntWeb matches zzzzqq.", NotFound.nothing("zzzzqq"));
    }

    public void testWhatWasTypedIsEscaped() {
        assertEquals("No specimen with the code &lt;b&gt;x.", NotFound.specimen("<b>x"));
        assertEquals("Nothing in AntWeb matches a&amp;b &quot;c&quot;.", NotFound.nothing("a&b \"c\""));
    }

    public void testThePageHasARealTitleAndLinksToSearchAndBrowse() {
        assertEquals("Not found - AntWeb", NotFound.TITLE);
        String body = NotFound.body(NotFound.specimen("casent9995966"), "https://www.antweb.org");
        assertTrue(body, body.contains("No specimen with the code casent9995966."));
        assertTrue(body, body.contains("href=\"https://www.antweb.org/filters.do\""));
        assertTrue(body, body.contains("href=\"https://www.antweb.org/browse.do?name=formicidae&amp;rank=family&amp;project=allantwebants\""));
        assertTrue(body, body.contains(">Browse taxa</a>"));
        assertFalse(body, body.toLowerCase().contains("overview"));
    }

    static final String ANTCAT = " If it is a name no longer in use, AntCat may list it: <a id=\"not_found_antcat\" href=\"https://www.antcat.org/catalog/search?qq=";

    /** A user, 2026-12-21: an old name that AntWeb has no row for answered only "no name in database". A text that
     *  reads as a name gets a link to AntCat's search for it; a code or other text does not. */
    public void testANameAntWebDoesNotHaveLinksToAntCatsSearch() {
        String s = NotFound.name("Ochetellus itoi abbotti");
        assertEquals("AntWeb has no taxon named Ochetellus itoi abbotti." + ANTCAT + "Ochetellus+itoi+abbotti\">search AntCat for Ochetellus itoi abbotti</a>.", s);
        assertEquals("Nothing in AntWeb matches casent 99x.", NotFound.name("casent 99x"));
        assertEquals("Nothing in AntWeb matches a&lt;b&gt; c.", NotFound.name("a<b> c"));
        assertEquals(NotFound.nothing(""), NotFound.name(null));
    }

    /** 2026-12-21 (visitor view, C17): description.do?genus=zzqxnonsense&rank=genus showed the raw line "Taxon not
     *  found for family:null subfamily:null genus:zzqxnonsense ..." on a page without heading or links. */
    public void testAMissingTaxonIsNamedInPlainWords() {
        assertEquals("AntWeb has no taxon named Zzqxnonsense." + ANTCAT + "Zzqxnonsense\">search AntCat for Zzqxnonsense</a>.", NotFound.taxon("zzqxnonsense"));
        assertEquals("AntWeb has no taxon named Mystrium &lt;x&gt;.", NotFound.taxon(" mystrium <x> "));
        assertEquals("Taxon not found.", NotFound.taxon(null));
        assertEquals("Taxon not found.", NotFound.taxon("  "));
        assertEquals("Mystrium zzz", NotFound.taxonTyped(null, "mystrium", "zzz", null, "ignored"));
        assertEquals("Myrmicinae", NotFound.taxonTyped("myrmicinae", null, null, null, null));
        assertEquals("Camponotus hova radamae", NotFound.taxonTyped("formicinae", "camponotus", "hova", "radamae", null));
        assertEquals("Some name", NotFound.taxonTyped(null, null, null, null, "some name"));
        assertEquals("", NotFound.taxonTyped(null, "null", "", null, null));
    }

    /** 2026-12-22: the page of a taxon AntWeb does not have said it twice ("Taxon not found: AntWeb has no taxon
     *  named Zzzus qqqus. Nothing in AntWeb matches Zzzus qqqus. If it is ..."). One sentence, the same from the
     *  taxon pages, the field guide and the search box: the name once, then AntCat's search. */
    public void testATaxonNotFoundIsSaidOnceAndTheSameEverywhere() {
        String taxon = NotFound.taxon("Zzzus qqqus");
        assertEquals("AntWeb has no taxon named Zzzus qqqus." + ANTCAT + "Zzzus+qqqus\">search AntCat for Zzzus qqqus</a>.", taxon);
        assertEquals(taxon, NotFound.name("zzzus  qqqus"));
        assertEquals(taxon, NotFound.taxon(NotFound.taxonTyped(null, "zzzus", "qqqus", null, null)));
        assertFalse(taxon, taxon.contains("Taxon not found") || taxon.contains("Nothing in AntWeb matches"));
        assertEquals(2, taxon.split("Zzzus qqqus", -1).length - 1);   // the sentence and the text of AntCat's link (its address has Zzzus+qqqus)
    }

    /** D-675: the address of today's page keeps the kind of page and the place. */
    public void testTodaysAddressKeepsThePageAndThePlace() {
        assertTrue(NotFound.todaysAddress("https://x/images.do?genus=monomorium&species=mictilis", "monomorium", "mictile", "", "&countryName=Kenya")
            .endsWith("/images.do?genus=monomorium&species=mictile&rank=species&countryName=Kenya"));
        assertTrue(NotFound.todaysAddress("https://x/description.do?a", "pheidole", "caffra", "senilifrons", "")
            .endsWith("/description.do?genus=pheidole&species=caffra&subspecies=senilifrons&rank=subspecies"));
    }

    /** 28 Dec 2026 (whole tasks, F3): "Mont Galoko", the name of 5 localities, and MCZC, a museum, answered only "AntWeb has
     *  no taxon named ...". The box searches names, places and codes; the page leads to the localities and to the museum. */
    public void testATextThatIsNoTaxonLeadsToTheLocalitiesAndTheMuseum() {
        String app = "https://www.antweb.org";
        assertEquals("<p id=\"not_found_locality\">The search box finds names of ants, countries, regions and their provinces, and specimen codes. For a locality: <a rel=\"nofollow\" href=\"" + app
            + "/advancedSearch.do?searchMethod=advancedSearch&amp;advanced=true&amp;localityNameSearchType=contains&amp;localityName=Mont+Galoko&amp;resultRank=specimen&amp;redFlagOption=exclude&amp;output=localities\">search the localities with Mont Galoko in their name</a>.</p>",
            NotFound.elsewhere("Mont Galoko", null, null, app));
        String museum = NotFound.elsewhere("mczc", "MCZC", "Museum of Comparative Zoology <x>", app);
        assertTrue(museum, museum.startsWith("<p id=\"not_found_museum\">MCZC is the code of a museum: <a href=\"" + app + "/museum.do?code=MCZC\">Museum of Comparative Zoology &lt;x&gt;</a>.</p>"));
        for (String name : new String[] {"Galoko chain, Mont Galoko", "Montagne d'Ambre", "Res. Ambohijanahary 35 km NW of Ambaravaranala"})
            assertTrue(name, NotFound.elsewhere(name, null, null, app).contains("not_found_locality"));
        assertTrue("a comma separates two names in the search: quoted, the text is one", NotFound.elsewhere("Galoko chain, Mont Galoko", null, null, app).contains("localityName=%22Galoko+chain%2C+Mont+Galoko%22&amp;"));
        assertEquals("a specimen code or signs: nothing to add", "", NotFound.elsewhere("casent 99x", null, null, app));
        assertEquals("", NotFound.elsewhere("a<b> c", null, null, app));
        assertEquals("", NotFound.elsewhere(null, null, null, app));
    }

}
