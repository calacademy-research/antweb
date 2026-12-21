package test.org.calacademy.antweb;

import java.util.Arrays;
import java.util.Collections;

import junit.framework.TestCase;

import org.calacademy.antweb.ListView;
import org.calacademy.antweb.Museum;
import org.calacademy.antweb.PlaceTaxonNotes;
import org.calacademy.antweb.Project;
import org.calacademy.antweb.Rank;
import org.calacademy.antweb.geolocale.Adm1;
import org.calacademy.antweb.geolocale.Bioregion;
import org.calacademy.antweb.geolocale.Country;
import org.calacademy.antweb.geolocale.Subregion;
import org.calacademy.antweb.home.StatisticsDb;

/**
 * The notes of taxon pages seen in a place (Brian Fisher, 2026-10-29; PlaceTaxonNotes): the indet line of a genus page
 * ("Not identified to species: Lividopone (indet), 45 specimens (4 imaged)") and the not-recorded notice ("Lividopone is
 * not recorded from Afrotropical."). No database: the text, the links, which places select which specimens and when the
 * notice can apply. The queries run against MySQL in PlaceTaxonNotesDbTest. Runs in CI (.github/workflows/tests.yaml).
 */
public class PlaceTaxonNotesTest extends TestCase {

    private static Country mozambique() {
        Country c = new Country();
        c.setId(40);
        c.setName("Mozambique");
        return c;
    }

    private static Bioregion afrotropical() {
        Bioregion b = new Bioregion();
        b.setName("Afrotropical");
        return b;
    }

    public void testIndetNameIsTheGenusInParentheses() {
        assertEquals("dorylinaelividopone (indet)", PlaceTaxonNotes.indetName("dorylinaelividopone"));
        assertNull(PlaceTaxonNotes.indetName(null));
    }

    public void testIndetLineTextAndLink() {
        String url = PlaceTaxonNotes.indetUrl("images.do", "dorylinae", "lividopone", mozambique());
        assertTrue(url, url.endsWith("/images.do?subfamily=dorylinae&genus=lividopone&species=%28indet%29&rank=species&countryName=Mozambique"));
        String line = PlaceTaxonNotes.indetLineHtml("Lividopone", 45, 4, url);
        assertTrue(line, line.contains("Not identified to species: <a href=\""));
        assertTrue(line, line.contains(">Lividopone (indet)</a>, 45 specimens (4 imaged)</div>"));
        assertTrue(PlaceTaxonNotes.indetLineHtml("Lividopone", 1, 0, url).contains("1 specimen (0 imaged)"));
        assertNull("no line when the place has none", PlaceTaxonNotes.indetLineHtml("Lividopone", 0, 0, url));
        // the numbers are not in class "numbers": the page's number script blanks a 0
        assertFalse(line.contains("numbers"));
    }

    public void testAllOfAntWebLinksToAllantwebants() {
        String url = PlaceTaxonNotes.indetUrl("browse.do", "dorylinae", "lividopone", new Project(Project.ALLANTWEBANTS));
        assertTrue(url, url.endsWith("&rank=species&project=allantwebants"));
        assertEquals("project=allantwebants", PlaceTaxonNotes.placeParams(new Project(Project.WORLDANTS)));
    }

    public void testPlaceParamsAreEncoded() {
        Adm1 a = new Adm1();
        a.setName("Cabo Delgado");
        a.setParent("Mozambique");
        assertEquals("adm1Name=Cabo+Delgado&countryName=Mozambique", PlaceTaxonNotes.placeParams(a));
        assertEquals("Cabo Delgado, Mozambique", PlaceTaxonNotes.placeName(a));
    }

    public void testWhichSpecimensAPlaceSelects() {
        assertEquals("", PlaceTaxonNotes.placeSpecimenCriteria(new Project(Project.ALLANTWEBANTS)));
        assertNull("a curated project selects no specimens", PlaceTaxonNotes.placeSpecimenCriteria(new Project("madants")));
        assertTrue(PlaceTaxonNotes.placeSpecimenCriteria(mozambique()).contains("specimen.country = 'Mozambique'"));
        assertTrue(PlaceTaxonNotes.placeSpecimenCriteria(afrotropical()).contains("specimen.bioregion = 'Afrotropical'"));
        Museum m = new Museum();
        m.setCode("CASC");
        assertTrue(PlaceTaxonNotes.placeSpecimenCriteria(m).contains("specimen.museum = 'CASC'"));
        Subregion s = new Subregion();
        s.setId(3);
        s.setName("Indian Ocean");
        String sub = PlaceTaxonNotes.placeSpecimenCriteria(s);
        assertTrue("a subregion: the specimens of its countries: " + sub, sub.contains("r.id = 3") && sub.contains("specimen.island_country in"));
    }

    public void testIndetCountQuery() {
        String q = PlaceTaxonNotes.indetCountSql(" and specimen.country = 'Mozambique'");
        assertTrue(q, q.contains("specimen.taxon_name = ?"));
        assertTrue("imaged: an image of the ant, labels do not count", q.contains(StatisticsDb.ANT_IMAGE));
        assertTrue("imaged: not a red-flagged specimen (2026-11-09)", q.contains(org.calacademy.antweb.home.SpecimenDb.notRedFlagged("specimen")));
        assertTrue(q.endsWith(" and specimen.country = 'Mozambique'"));
    }

    public void testNoticeAppliesToGenusAndSpeciesPagesInAPlace() {
        assertTrue(PlaceTaxonNotes.placeHasList(afrotropical(), Rank.GENUS));
        assertTrue(PlaceTaxonNotes.placeHasList(mozambique(), Rank.SPECIES));
        assertTrue(PlaceTaxonNotes.placeHasList(new Project("madants"), Rank.SUBSPECIES));
        assertFalse("subfamily pages: not asked for", PlaceTaxonNotes.placeHasList(afrotropical(), Rank.SUBFAMILY));
        assertFalse("all of AntWeb is not a place", PlaceTaxonNotes.placeHasList(new Project(Project.ALLANTWEBANTS), Rank.GENUS));
        assertFalse("the AntCat list is not a place", PlaceTaxonNotes.placeHasList(new Project(Project.WORLDANTS), Rank.GENUS));
    }

    public void testNoticeText() {
        String html = PlaceTaxonNotes.notRecordedHtml("Lividopone", "Afrotropical", Arrays.asList("Malagasy"), "images.do",
            "subfamily=dorylinae&genus=lividopone&rank=genus");
        assertTrue(html, html.contains("Lividopone is not recorded from Afrotropical."));
        assertTrue(html, html.contains("Recorded from: <a href=\""));
        assertTrue(html, html.contains("/images.do?subfamily=dorylinae&amp;genus=lividopone&amp;rank=genus&amp;bioregionName=Malagasy\">Malagasy</a>."));
        assertTrue(html, html.contains("&amp;rank=genus&amp;project=allantwebants\">See Lividopone in all of AntWeb</a>"));
        String none = PlaceTaxonNotes.notRecordedHtml("Lividopone x", "Mozambique", Collections.emptyList(), "browse.do", "genus=lividopone");
        assertFalse("no bioregion lists it: no Recorded from", none.contains("Recorded from"));
        assertTrue(PlaceTaxonNotes.notRecordedHtml("<b>", "<i>", Arrays.asList("<s>"), "description.do", "x").indexOf("<b>") < 0);
    }

    public void testSpecimenOfTheTaxonInThePlace() {
        String q = PlaceTaxonNotes.placeSpecimenSql(" and specimen.country = 'Mozambique'");
        assertEquals("select 1 from specimen where (specimen.taxon_name = ? or specimen.taxon_name like ?)"
            + " and (specimen.flag is null or specimen.flag != 'red') and specimen.country = 'Mozambique' limit 1", q);
        assertEquals("dorylinaelividopone %", PlaceTaxonNotes.childrenPattern("dorylinaelividopone"));
        assertEquals("a morphogenus's _ is not a wildcard", "amblyoponinaeamblyoponine\\_genus8 %",
            PlaceTaxonNotes.childrenPattern("amblyoponinaeamblyoponine_genus8"));
    }

    // ------------------------------------------------------------ specimens collected here not on the list (2026-10-30)

    private static PlaceTaxonNotes.OtherNames.Genus acropyga() {
        PlaceTaxonNotes.OtherNames o = new PlaceTaxonNotes.OtherNames();
        o.add("formicinae", "acropyga", "formicinaeacropyga mz01", "mz01", null, "species", 2);
        o.add("formicinae", "acropyga", "formicinaeacropyga (indet)", "(indet)", null, "species", 1);
        o.add("myrmicinae", "pheidole", "myrmicinaepheidole a x", "a", "x", "subspecies", 4);
        assertNull("no other names of a genus not in the result", o.genus("formicinae", "camponotus"));
        assertEquals(4, o.genus("MYRMICINAE", "Pheidole").specimens);   // the row's subfamily and genus, any case
        return o.genus("formicinae", "acropyga");
    }

    /**
     * The Not curated cell of a genus row (Brian Fisher, 2026-11-02, 19:44; replaces Other specimens): the stored number,
     * hover "N specimens not curated", linked to the genus page in the place in the view Not curated; empty when 0.
     */
    public void testNotCuratedCell() {
        assertEquals("1 specimen not curated", PlaceTaxonNotes.notCuratedTitle(1));
        assertEquals("3,392 specimens not curated", PlaceTaxonNotes.notCuratedTitle(3392));
        assertEquals("", PlaceTaxonNotes.notCuratedCellHtml(0, "/s"));
        String url = PlaceTaxonNotes.notCuratedUrl("formicinae", "acropyga", mozambique());
        assertTrue(url, url.endsWith("/browse.do?subfamily=formicinae&genus=acropyga&rank=genus&countryName=Mozambique&statusSet=notcurated"));
        assertEquals("<a class=\"not-curated\" data-not-curated=\"1234\" title=\"1,234 specimens not curated\" href=\"/b?x=1&amp;y=2\">1,234 Specimens</a>",
            PlaceTaxonNotes.notCuratedCellHtml(1234, "/b?x=1&y=2"));
        assertEquals("<span class=\"not-curated\" data-not-curated=\"3\" title=\"3 specimens not curated\">3 Specimens</span>",
            PlaceTaxonNotes.notCuratedCellHtml(3, null));
        // the header of the view Not curated (the stored breakdown)
        assertEquals("3,392 specimens not curated: 298 morphospecies (2,820 specimens), 572 identified only to genus",
            org.calacademy.antweb.home.PlaceGenusCurationDb.breakdownText(3392, 298, 2820, 572, 0));
        assertEquals("5 specimens not curated: 1 morphospecies (1 specimen), 4 under other names (not in AntCat)",
            org.calacademy.antweb.home.PlaceGenusCurationDb.breakdownText(5, 1, 1, 0, 4));
    }

    public void testOtherNamesSearchAndLine() {
        PlaceTaxonNotes.OtherNames.Genus g = acropyga();
        assertEquals(3, g.specimens);
        assertEquals("Acropyga", g.displayName());
        assertEquals("no species on the list: every specimen of the genus", "genusSearchType=equals&genus=acropyga",
            PlaceTaxonNotes.searchParams(g, true));
        assertEquals("species on the list: only the other names", "genusSearchType=equals&genus=acropyga&speciesSearchType=equals&species=mz01%2C+%28indet%29",
            PlaceTaxonNotes.searchParams(g, false));
        String line = PlaceTaxonNotes.otherNamesLineHtml(g, "/advancedSearch.do?country=Mozambique&genus=acropyga", "browse.do", mozambique());
        assertTrue(line, line.startsWith("<div id=\"genus_other_names\" class=\"genus_indet\" data-other-specimens=\"3\""));
        assertTrue(line, line.contains("Specimens collected here not on the species list: <a rel=\"nofollow\" href=\"/advancedSearch.do?country=Mozambique&amp;genus=acropyga\">3</a> (names: "));
        assertTrue(line, line.contains("/browse.do?subfamily=formicinae&amp;genus=acropyga&amp;species=mz01&amp;rank=species&amp;countryName=Mozambique\">Acropyga mz01</a>, "));
        assertTrue(line, line.contains("species=%28indet%29&amp;rank=species&amp;countryName=Mozambique\">Acropyga (indet)</a>)</div>"));
        assertNull(PlaceTaxonNotes.otherNamesLineHtml(null, null, "browse.do", mozambique()));
        // a subspecies links to its own page
        PlaceTaxonNotes.OtherNames o = new PlaceTaxonNotes.OtherNames();
        o.add("myrmicinae", "pheidole", "myrmicinaepheidole a x", "a", "x", "subspecies", 4);
        PlaceTaxonNotes.OtherNames.Genus p = o.genus("myrmicinae", "pheidole");
        assertEquals("Pheidole a x", PlaceTaxonNotes.nameDisplay(p, p.names.get(0)));
        assertTrue(PlaceTaxonNotes.nameUrl("images.do", p, p.names.get(0), afrotropical()).endsWith(
            "/images.do?subfamily=myrmicinae&genus=pheidole&species=a&subspecies=x&rank=subspecies&bioregionName=Afrotropical"));
        // many names: the first ones and "and N more"; more than the search takes: the genus alone
        PlaceTaxonNotes.OtherNames many = new PlaceTaxonNotes.OtherNames();
        for (int i = 0; i < PlaceTaxonNotes.MAX_SEARCH_NAMES + 1; i++) many.add("formicinae", "acropyga", "n" + i, "sp" + i, null, "species", 1);
        PlaceTaxonNotes.OtherNames.Genus m = many.genus("formicinae", "acropyga");
        assertEquals("genusSearchType=equals&genus=acropyga", PlaceTaxonNotes.searchParams(m, false));
        String ml = PlaceTaxonNotes.otherNamesLineHtml(m, null, "browse.do", mozambique());
        assertTrue(ml, ml.contains("not on the species list: " + (PlaceTaxonNotes.MAX_SEARCH_NAMES + 1) + " (names: "));
        assertTrue(ml, ml.endsWith(" and " + (PlaceTaxonNotes.MAX_SEARCH_NAMES + 1 - PlaceTaxonNotes.MAX_LINE_NAMES) + " more)</div>"));
    }

    public void testOtherNamesOnlyWherePlacesSelectSpecimens() throws Exception {
        assertNull("all of AntWeb: no place specimens", ListView.loadPlaceSpecimens(null, new Project(Project.ALLANTWEBANTS), null, null));
        assertNull("a curated project selects no specimens", ListView.loadPlaceSpecimens(null, new Project("madants"), null, null));
        assertNull(PlaceTaxonNotes.placeSearchUrl(new Project(Project.ALLANTWEBANTS)));
        Country moz = mozambique();
        moz.setParent("Eastern Africa");
        String url = PlaceTaxonNotes.placeSearchUrl(moz);
        assertTrue(url, url.endsWith("/advancedSearch.do?searchMethod=advancedSearch&advanced=true&family=formicidae&country=Mozambique&resultRank=specimen"));
        String q = ListView.placeSpecimensSql(" and specimen.country = 'Mozambique'", false, true);
        assertTrue(q, q.contains("(specimen.flag is null or specimen.flag != 'red') and specimen.genus = ? and specimen.country = 'Mozambique' group by specimen.taxon_name"));
        assertFalse("no subfamily parameter", q.contains("specimen.subfamily = ?"));
    }

    // 2026-12-21: "List all specimens held by MCZC, Cambridge" passed museum=<title>, which Advanced Search does not
    // read, so the list held every specimen in AntWeb. The link passes only fields the search filters on.
    public void testAllSpecimensSearchPassesFieldsTheSearchFiltersOn() {
        Museum m = new Museum();
        m.setCode("MCZC");
        m.setName("MCZC, Cambridge");
        assertEquals("museumCode=MCZC", m.getSearchCriteria());
        assertEquals("museumCode=MCZC", PlaceTaxonNotes.specimenSearchCriteria(m));
        String url = PlaceTaxonNotes.allSpecimensUrl(m);
        assertTrue(url, url.endsWith("/advancedSearch.do?searchMethod=advancedSearch&advanced=true&family=formicidae&museumCode=MCZC&resultRank=specimen"));
        assertEquals("List all specimens held by MCZC, Cambridge", PlaceTaxonNotes.allSpecimensLabel(m));

        Country c = new Country();
        c.setName("Cote d'Ivoire");
        c.setParent("Western Africa");
        assertEquals("country=Cote+d%27Ivoire", PlaceTaxonNotes.specimenSearchCriteria(c));
        assertEquals("List all specimens collected in Cote d'Ivoire", PlaceTaxonNotes.allSpecimensLabel(c));
        Adm1 a = new Adm1();
        a.setName("Cabo Delgado");
        a.setParent("Mozambique");
        assertEquals("country=Mozambique&adm1=Cabo+Delgado", PlaceTaxonNotes.specimenSearchCriteria(a));
        assertEquals("bioregion=Afrotropical", PlaceTaxonNotes.specimenSearchCriteria(afrotropical()));
    }

    public void testRegionSubregionAndProjectLinksUseTheSearchsOwnFilters() {
        // Advanced Search filters on region=, subregion= and project= since 2026-12-21 (AdvancedSearch.regionCondition,
        // projectCondition; PlaceListSearchTest), so these pages keep their link (the first fix had removed it,
        // because the search listed every specimen in AntWeb).
        Subregion s = new Subregion();
        s.setName("Eastern Africa");
        assertEquals("subregion=Eastern+Africa", PlaceTaxonNotes.specimenSearchCriteria(s));
        String su = PlaceTaxonNotes.allSpecimensUrl(s);
        assertTrue(su, su.endsWith("/advancedSearch.do?searchMethod=advancedSearch&advanced=true&family=formicidae&subregion=Eastern+Africa&resultRank=specimen"));
        assertEquals("List all specimens collected in Eastern Africa", PlaceTaxonNotes.allSpecimensLabel(s));
        org.calacademy.antweb.geolocale.Region r = new org.calacademy.antweb.geolocale.Region();
        r.setName("Africa");
        assertEquals("region=Africa", PlaceTaxonNotes.specimenSearchCriteria(r));
        assertNotNull(org.calacademy.antweb.search.AdvancedSearch.regionCondition("Africa", null));
        Project mad = new Project("madants");
        mad.setTitle("Madagascar");
        assertEquals("project=madants", PlaceTaxonNotes.specimenSearchCriteria(mad));
        assertNotNull("the search filters on the key the link passes", org.calacademy.antweb.search.AdvancedSearch.projectCondition("madants"));
        String label = PlaceTaxonNotes.allSpecimensLabel(mad);
        assertEquals("List all specimens in Madagascar", label);
        assertFalse("the internal key is not shown", label.contains("madants"));
        assertNull(PlaceTaxonNotes.allSpecimensUrl(null));
    }

    public void testAllOfAntWebListIsNamedByItsTitle() {
        Project all = new Project(Project.ALLANTWEBANTS);
        all.setTitle("All AntWeb");
        assertEquals("", PlaceTaxonNotes.specimenSearchCriteria(all));
        String url = PlaceTaxonNotes.allSpecimensUrl(all);
        assertTrue(url, url.endsWith("/advancedSearch.do?searchMethod=advancedSearch&advanced=true&family=formicidae&resultRank=specimen"));
        String label = PlaceTaxonNotes.allSpecimensLabel(all);
        assertEquals("List all specimens in All AntWeb", label);
        assertFalse("the internal key is not shown", label.contains("allantwebants"));
    }

    // Brian Fisher, 2026-12-21: the Bolton World Catalog page (project=worldants) shows no "List all specimens ..."
    // link at all (the catalog is a list of names, not a place or a collection). All AntWeb keeps its link, the
    // other projects keep theirs with the project filter.
    public void testTheBoltonWorldCatalogHasNoAllSpecimensLink() {
        Project bolton = new Project(Project.WORLDANTS);
        bolton.setTitle("Bolton World Catalog");
        assertNull(PlaceTaxonNotes.allSpecimensUrl(bolton));
        Project all = new Project(Project.ALLANTWEBANTS);
        all.setTitle("All AntWeb");
        assertNotNull(PlaceTaxonNotes.allSpecimensUrl(all));
        String mad = PlaceTaxonNotes.allSpecimensUrl(new Project("madants"));
        assertTrue(mad, mad.contains("&project=madants&"));
    }
}
