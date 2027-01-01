package test.org.calacademy.antweb.search;

import java.sql.Connection;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import com.google.gson.Gson;

import junit.framework.TestCase;

import org.calacademy.antweb.Overview;
import org.calacademy.antweb.geolocale.Country;
import org.calacademy.antweb.search.AdvancedSearch;
import org.calacademy.antweb.search.CompareImages;
import org.calacademy.antweb.search.Inventory;
import org.calacademy.antweb.search.ResultCounts;

import test.org.calacademy.antweb.util.NumbersTestDb;

import static test.org.calacademy.antweb.util.NumbersTestDb.exec;

/**
 * View images and Compare images opened from a list of names keep the taxa of the list (Brian Fisher, 30 Dec 2026,
 * D-747: "When I open View images, Compare images or Field guide from the curated species list of Réunion, I expect to
 * retain all 59 taxa, including Plagiolepis mu01").
 *
 * The fixture: Réunion's list has alpha (valid, imaged there), beta (valid, a specimen there, imaged in Madagascar only),
 * gamma (valid, no image anywhere) and the curated morphospecies mu01 (no specimen there, imaged in Madagascar). Its
 * specimens also carry loc01 (a morphospecies no curator listed, imaged there) and "(indet)". delta is imaged in
 * Madagascar and has nothing to do with Réunion.
 */
public class InventoryImagesDbTest extends TestCase {

    private static final String SUB = "formicinae";
    private static final int REUNION = 9001;
    private Connection connection;
    private int imageId = 5000;

    private static String name(String species) { return SUB + "plagiolepis " + species; }

    private void taxon(String species, String status) throws Exception {
        exec(connection, "insert into taxon (taxon_name, taxarank, status, parent_taxon_name, family, subfamily, genus, species, fossil) values ('"
            + name(species) + "', 'species', '" + status + "', '" + SUB + "plagiolepis', 'formicidae', '" + SUB + "', 'plagiolepis', '" + species + "', 0)");
    }

    private void specimen(String code, String species, String status, String country, String... shots) throws Exception {
        exec(connection, "insert into specimen (code, taxon_name, status, country, family, subfamily, genus, species, caste, access_group) values ('"
            + code + "', '" + name(species) + "', '" + status + "', '" + country + "', 'formicidae', '" + SUB + "', 'plagiolepis', '" + species + "', 'worker', 1)");
        for (String shot : shots)
            exec(connection, "insert into image (id, image_of_id, shot_type, shot_number, artist) values (" + (++imageId) + ", '" + code + "', '" + shot + "', 1, 1)");
    }

    private void listed(String species, String source) throws Exception {
        exec(connection, "insert into geolocale_taxon (geolocale_id, taxon_name, source) values (" + REUNION + ", '" + name(species) + "', '" + source + "')");
    }

    // the list reads them (ListView.loadPlaceSpecimens)
    private void addTaxonColumns() throws Exception {
        exec(connection, "alter table taxon add column subspecies varchar(64), add column antcat_id int, add column type tinyint default 0,"
            + " add column author_date varchar(128)");
    }

    protected void setUp() throws Exception {
        connection = NumbersTestDb.connect();
        NumbersTestDb.create(connection);
        exec(connection, "alter table specimen add column type_status varchar(64), add column toc varchar(64), add column adm2 varchar(64),"
            + " add column localityname varchar(64), add column life_stage varchar(64), add column subcaste varchar(64), add column medium varchar(64),"
            + " add column specimennotes varchar(64), add column created datetime, add column habitat varchar(64), add column microhabitat varchar(64),"
            + " add column collectedby varchar(64), add column datecollectedstart date, add column determinedby varchar(64), add column method varchar(64),"
            + " add column dnaextractionnotes varchar(64), add column locatedat varchar(64), add column elevation varchar(20), add column decimal_longitude decimal(10, 6)");
        addTaxonColumns();
        exec(connection, "alter table image add column shot_number int default 1");
        exec(connection, "drop table if exists taxon_prop");
        exec(connection, "create table taxon_prop (taxon_name varchar(128), prop varchar(64), value varchar(128))");
        exec(connection, "insert into ant_group (id, name) values (1, 'CAS')");
        exec(connection, "insert into artist (id, name) values (1, 'A. Photographer')");
        exec(connection, "insert ignore into taxon (taxon_name, taxarank, status, family, subfamily) values ('" + SUB + "', 'subfamily', 'valid', 'formicidae', '" + SUB + "')");
        for (String valid : new String[] {"alpha", "beta", "gamma", "delta"}) taxon(valid, "valid");
        taxon("mu01", "morphotaxon");
        taxon("loc01", "morphotaxon");
        taxon("(indet)", "indetermined");
        listed("alpha", "specimen");
        listed("beta", "specimen");
        listed("gamma", "antcat");
        listed("mu01", "curator");
        specimen("re1", "alpha", "valid", "Reunion", "h", "p");
        specimen("re2", "beta", "valid", "Reunion");
        specimen("re3", "loc01", "morphotaxon", "Reunion", "h");
        specimen("re4", "(indet)", "indetermined", "Reunion");
        specimen("mg1", "beta", "valid", "Madagascar", "h");
        specimen("mg2", "mu01", "morphotaxon", "Madagascar", "h", "p", "d");
        specimen("mg3", "delta", "valid", "Madagascar", "h");
    }

    protected void tearDown() throws Exception {
        if (connection != null) {
            exec(connection, "drop table if exists taxon_prop");
            connection.close();
        }
    }

    private static Country reunion() {
        Country c = new Country();
        c.setId(REUNION);
        c.setName("Reunion");
        c.setGeorank("country");
        return c;
    }

    private AdvancedSearch search(boolean fromTheList, String names) {
        AdvancedSearch search = new AdvancedSearch();
        search.setFamily("formicidae");
        search.setCountry("Reunion");
        search.setConnection(connection);
        search.setRedFlagOption("exclude");
        search.setNamesView(names);
        if (fromTheList) search.setInventory(new Inventory(reunion()));
        return search;
    }

    @SuppressWarnings("unchecked")
    private static Set<String> species(CompareImages compare) {
        Map<String, Object> data = new Gson().fromJson(compare.toJson(), Map.class);
        Set<String> names = new TreeSet<>();
        for (Map<String, Object> row : (List<Map<String, Object>>) data.get(data.containsKey("rows") ? "rows" : "columns"))
            names.add(String.valueOf(row.get("name")).toLowerCase(java.util.Locale.ROOT).replace("plagiolepis ", ""));
        return names;
    }

    private static Set<String> set(String... names) { return new TreeSet<>(Arrays.asList(names)); }

    /** The names of the inventory are the rows of the list in each view. */
    public void testTheNamesAreTheListsOwn() throws Exception {
        Inventory.Names names = new Inventory(reunion()).names(connection);
        assertEquals(set(name("alpha"), name("beta"), name("gamma")), new TreeSet<>(names.of("valid")));
        assertEquals(set(name("alpha"), name("beta"), name("gamma"), name("mu01")), new TreeSet<>(names.of("curated")));
        assertEquals("the names on specimens too", set(name("alpha"), name("beta"), name("gamma"), name("mu01"), name("loc01"), name("(indet)")), new TreeSet<>(names.of("all")));
        assertEquals("\"(indet)\" is no taxon", set(name("alpha"), name("beta"), name("gamma"), name("mu01"), name("loc01")), new TreeSet<>(names.taxaOf("all")));
    }

    /** The case of the decision: a listed taxon without a specimen from the place is shown; the search alone loses it. */
    public void testViewImagesKeepsAListedTaxonWithoutALocalSpecimen() throws Exception {
        assertEquals("the search of the place, before", set("alpha", "beta"), species(search(false, "curated").viewImages(1, "1", null)));
        CompareImages compare = search(true, "curated").viewImages(1, "1", null);
        assertEquals(set("alpha", "beta", "mu01"), species(compare));
        assertEquals("with images or not", 4, compare.getListedTaxa());
        assertEquals(Arrays.asList(name("gamma")), compare.getListedWithoutImages());
        assertEquals("Species list of Reunion \u00b7 Curated \u00b7 4 taxa (3 species, 1 morphospecies). 1 has no images in AntWeb (red-flagged specimens left out): Plagiolepis gamma.", ResultCounts.listed(compare));
        assertEquals("{valid=2, curated=3, all=4}", String.valueOf(compare.getNamesCounts()));
    }

    /** Valid and All names, by the same list; delta, a species of Madagascar alone, is in none. */
    public void testEveryChoiceOfNames() throws Exception {
        assertEquals(set("alpha", "beta"), species(search(true, "valid").viewImages(1, "1", null)));
        assertEquals(set("alpha", "beta", "mu01", "loc01"), species(search(true, null).viewImages(1, "1", null)));
    }

    /** Images from the place only: the taxa stay the list's, and those without a local image are named. */
    public void testImagesFromThePlaceOnly() throws Exception {
        CompareImages compare = search(true, "curated").viewImages(1, "1", "search");
        assertEquals(set("alpha"), species(compare));
        assertEquals(4, compare.getListedTaxa());
        assertEquals("Species list of Reunion \u00b7 Curated \u00b7 4 taxa (3 species, 1 morphospecies). 3 have no images from Reunion (red-flagged specimens left out): Plagiolepis beta, Plagiolepis gamma, Plagiolepis mu01.",
            ResultCounts.listed(compare));
    }

    /** All specimens, from all of AntWeb: mu01's too. */
    public void testAllSpecimens() throws Exception {
        assertEquals(set("alpha", "beta", "mu01"), species(search(true, "curated").viewImages(1, "0", "all")));
    }

    /** Compare images shows the same taxa as View images. */
    public void testCompareImagesKeepsThemToo() throws Exception {
        CompareImages compare = search(true, "curated").compareImages(1, "0", null);
        assertEquals(set("alpha", "beta", "mu01"), species(compare));
        assertEquals(Arrays.asList(name("gamma")), compare.getListedWithoutImages());
    }

    /** Species ticked in the chooser of Compare images (over 10 species): a listed one without a local specimen is found. */
    public void testTickedNamesOfTheList() throws Exception {
        for (String ticked : new String[] {"Plagiolepis mu01", "Plagiolepis alpha\nPlagiolepis mu01"}) {
            AdvancedSearch search = search(true, "curated");
            search.setName(ticked);
            search.setSearchType("equals");
            search.setTickedView(null, null);
            CompareImages compare = search.compareImages(1, "0", null);
            assertEquals(ticked, ticked.contains("alpha") ? set("alpha", "mu01") : set("mu01"), species(compare));
            assertNull("no line on the list for a few ticked names", compare.getListedName());
        }
    }

    /** View images of one ticked taxon of the list without a local specimen: shown, and the line says why, not "No specimens match". */
    public void testViewImagesOfOneTickedNameSaysWhereItsImagesAreFrom() throws Exception {
        AdvancedSearch search = search(true, "curated");
        search.setName("Plagiolepis mu01");
        search.setSearchType("equals");
        search.setTickedView(null, null);
        CompareImages compare = search.viewImages(1, null, null);
        assertEquals(set("mu01"), species(compare));
        String json = compare.toJson();
        assertTrue(json, json.contains("No specimens of this taxon from Reunion (red-flagged specimens left out); showing images of the same taxa from all of AntWeb."));
        assertFalse(json, json.contains("No specimens match this search"));
    }

    /** A ticked name the search shows and the list does not have is kept beside the list's. */
    public void testATickedNameThatIsNotOnTheListIsKept() throws Exception {
        taxon("old", "synonym");
        specimen("re9", "old", "synonym", "Reunion", "h");
        assertFalse("not on the list", new Inventory(reunion()).names(connection).of("all").contains(name("old")));
        AdvancedSearch search = search(true, "curated");
        search.setName("Plagiolepis old\nPlagiolepis mu01");
        search.setSearchType("equals");
        search.setTickedView(null, null);
        assertEquals(set("old", "mu01"), species(search.viewImages(1, "1", null)));
    }

    /** Taxa of the list with no specimen from the place and images from the place only: the sentence names the place. */
    public void testAnEmptyViewNamesThePlace() throws Exception {
        for (String code : new String[] {"re1", "re2"}) exec(connection, "update specimen set flag = 'red' where code = '" + code + "'");
        CompareImages compare = search(true, "valid").viewImages(1, "1", "search");
        assertEquals(0, compare.imageCount());
        assertEquals("No specimens of these taxa from Reunion (red-flagged specimens left out).", compare.noImagesLine());
    }

    /** "(indet)" with an image: shown with All specimens, and never said to be a taxon without images. */
    public void testAnUnidentifiedSpecimenIsNoTaxonWithoutImages() throws Exception {
        exec(connection, "insert into image (id, image_of_id, shot_type, shot_number, artist) values (7001, 're4', 'h', 1, 1)");
        for (String one : new String[] {"0", "1"}) {
            CompareImages compare = search(true, null).viewImages(1, one, "all");
            assertEquals(5, compare.getListedTaxa());
            assertEquals(Arrays.asList(name("gamma")), compare.getListedWithoutImages());
        }
        assertTrue(species(search(true, null).viewImages(1, "0", "all")).contains("(indet)"));
    }

    /** A taxon imaged by a red-flagged specimen alone: the line says such specimens were left out. */
    public void testRedFlaggedImagesAreSaidToBeLeftOut() throws Exception {
        exec(connection, "update specimen set flag = 'red' where code = 'mg2'");
        CompareImages compare = search(true, "curated").viewImages(1, "1", null);
        assertEquals(Arrays.asList(name("gamma"), name("mu01")), compare.getListedWithoutImages());
        assertTrue(ResultCounts.listed(compare).contains("2 have no images in AntWeb (red-flagged specimens left out): "));
        AdvancedSearch include = search(true, "curated");
        include.setRedFlagOption("include");
        compare = include.viewImages(1, "1", null);
        assertEquals(Arrays.asList(name("gamma")), compare.getListedWithoutImages());
        assertFalse(ResultCounts.listed(compare).contains("left out"));
    }

    private static String left(String... keysAndValues) {
        Map<String, String[]> params = new java.util.HashMap<>();
        for (int i = 0; i < keysAndValues.length; i += 2) params.put(keysAndValues[i], new String[] {keysAndValues[i + 1]});
        return Inventory.leftLine(params);
    }

    private static Inventory of(String... keysAndValues) {
        Map<String, String[]> params = new java.util.HashMap<>();
        for (int i = 0; i < keysAndValues.length; i += 2) params.put(keysAndValues[i], new String[] {keysAndValues[i + 1]});
        return Inventory.of(params);
    }

    /** The address: the list is found by its id; with a criterion of its own, or a value that is no list, it is a search. */
    public void testTheAddress() throws Exception {
        assertEquals("&inventory=geolocale%3A9001", Inventory.param(reunion()));
        assertEquals("", Inventory.param((Overview) null));
        java.lang.reflect.Field places = org.calacademy.antweb.util.GeolocaleMgr.class.getDeclaredField("s_geolocales");
        places.setAccessible(true);
        Object before = places.get(null);
        String list = "geolocale:" + REUNION;
        try {
            places.set(null, null);
            assertNull("just after a restart", of("inventory", list));
            places.set(null, new java.util.ArrayList<>(Arrays.asList(reunion())));
            assertEquals("Reunion", of("inventory", list, "country", "reunion").getName());
            assertNull("no place in the address", of("inventory", list));
            assertNull("another place", of("inventory", list, "country", "Madagascar"));
            assertNull("a museum too", of("inventory", list, "country", "Reunion", "museumCode", "CASC"));
            assertNull("every family", of("inventory", list, "country", "Reunion", "family", ""));
            assertNull("another family", of("inventory", list, "country", "Reunion", "family", "apidae"));
            assertNotNull(of("inventory", list, "country", "Reunion", "family", "formicidae", "output", "viewImages", "genus", "", "genusSearchType", "equals", "redFlagOption", "exclude"));
            assertNotNull(of("inventory", list, "country", "Reunion", "ticked", "1", "name", "Plagiolepis mu01", "searchType", "equals"));
            assertNull("a name typed in, not ticked", of("inventory", list, "country", "Reunion", "name", "Plagiolepis mu01"));
            assertNull("one species of the place", of("inventory", list, "country", "Reunion", "species", "alpha"));
            assertNull("only the red-flagged specimens", of("inventory", list, "country", "Reunion", "redFlagOption", "only"));
            for (String none : new String[] {"", "geolocale", "geolocale:", "geolocale:x", "geolocale:5", ":5", "elsewhere:5"}) assertNull(none, of("inventory", none, "country", "Reunion"));
            assertNull(of("country", "Reunion"));
            // the empty values of the classic form's fields are no criteria; "none" of coordinates and subspecies is one
            assertNotNull(of("inventory", list, "country", "Reunion", "types", "off", "isIgnoreInsufficientCriteria", "false", "statusSet", "all"));
            assertNull(of("inventory", list, "country", "Reunion", "coordinates", "none"));
            // an address that names a list and shows a search says so (D-SYS-1): a criterion more, a view that has no list
            // yet, a list that is not known or not loaded
            assertNull(left("country", "Reunion", "output", "viewImages"));
            for (String view : new String[] {"viewImages", "compareImages"}) assertNull(view, left("inventory", list, "country", "Reunion", "output", view));
            String said = "This is a specimen search, not the list of names of Reunion: it has the taxa of the specimens found.";
            assertEquals(said, left("inventory", list, "country", "Reunion", "output", "viewImages", "genus", "plagiolepis"));
            for (String view : new String[] {"list", "mapSpecimen", "fieldGuide", ""}) assertEquals(view, said, left("inventory", list, "country", "Reunion", "output", view));
            assertEquals("This is a specimen search: the list of names in this address was not found. It has the taxa of the specimens found.",
                left("inventory", "geolocale:5", "country", "Reunion", "output", "viewImages"));
            // Edit search: the form names the list that is left (D-SYS-1); a value that is no list has no name
            assertEquals("Reunion", Inventory.listName(list));
            for (String none : new String[] {null, "", "geolocale:5", "<b>"}) assertNull(Inventory.listName(none));
            String q = "searchMethod=advancedSearch&country=Reunion";
            assertEquals(q + "&inventory=" + list, org.calacademy.antweb.search.SearchLinks.formQuery(q + "&inventory=" + list + "&namesView=curated&one=1"));
        } finally {
            places.set(null, before);
        }
    }

    private Set<String> fieldGuide(String rank, String choice) throws Exception {
        org.calacademy.antweb.TaxaPage page = new org.calacademy.antweb.TaxaPage();
        assertNull(org.calacademy.antweb.search.FieldGuideAction.fetchListed(page, connection, reunion(), rank, "default", choice));
        Set<String> names = new TreeSet<>();
        for (Object child : page.getChildren()) names.add(((org.calacademy.antweb.Taxon) child).getTaxonName());
        return names;
    }

    /** The Field guide of a place has the names of its list in each choice: mu01 in Curated, loc01 (which nobody curated) only in All.
     *  "(indet)" is no entry: the list of All specimen names has those specimens behind a link of their own (D-728). */
    public void testTheFieldGuideHasTheNamesOfTheList() throws Exception {
        Inventory.Names names = new Inventory(reunion()).names(connection);
        for (String choice : new String[] {"valid", "curated", "all"}) assertEquals(choice, new TreeSet<>(names.taxaOf(choice)), fieldGuide("species", choice));
        assertTrue(fieldGuide("species", "curated").contains(name("mu01")));
        assertFalse(fieldGuide("species", "curated").contains(name("loc01")));
        assertTrue(fieldGuide("species", "all").contains(name("loc01")));
    }

    private void listedGenus(String genus, String status) throws Exception {
        exec(connection, "insert into taxon (taxon_name, taxarank, status, parent_taxon_name, family, subfamily, genus, fossil) values ('"
            + SUB + genus + "', 'genus', '" + status + "', '" + SUB + "', 'formicidae', '" + SUB + "', '" + genus + "', 0)");
        exec(connection, "insert into geolocale_taxon (geolocale_id, taxon_name, source) values (" + REUNION + ", '" + SUB + genus + "', 'specimen')");
    }

    /** The guide of genera has the rows of the list of genera: a genus known there only from "(indet)" specimens is in All
     *  specimen names alone, and "(formicinae)", which stands for specimens identified only to subfamily, is no entry. */
    public void testTheFieldGuideOfGeneraHasTheRowsOfTheList() throws Exception {
        listedGenus("plagiolepis", "valid");
        listedGenus("lepisiota", "valid");
        listedGenus("(formicinae)", "indetermined");
        String only = SUB + "lepisiota (indet)";
        exec(connection, "insert into taxon (taxon_name, taxarank, status, parent_taxon_name, family, subfamily, genus, species, fossil) values ('"
            + only + "', 'species', 'indetermined', '" + SUB + "lepisiota', 'formicidae', '" + SUB + "', 'lepisiota', '(indet)', 0)");
        exec(connection, "insert into specimen (code, taxon_name, status, country, family, subfamily, genus, species, caste, access_group) values ('re5', '"
            + only + "', 'indetermined', 'Reunion', 'formicidae', '" + SUB + "', 'lepisiota', '(indet)', 'worker', 1)");
        for (String choice : new String[] {"valid", "curated"}) assertEquals(choice, set(SUB + "plagiolepis"), fieldGuide("genus", choice));
        assertEquals(set(SUB + "plagiolepis", SUB + "lepisiota"), fieldGuide("genus", "all"));
    }

    /** Every kind of list of the shared fixture, every rank and view: the guide has the rows the list is counted by (PlaceViewTotalDb),
     *  without those that stand for specimens identified only to genus or higher. */
    public void testTheFieldGuideOfEveryKindOfList() throws Exception {
        org.calacademy.antweb.Museum museum = new org.calacademy.antweb.Museum();
        museum.setCode("CASC");
        museum.setName("CASC");
        org.calacademy.antweb.geolocale.Bioregion bioregion = new org.calacademy.antweb.geolocale.Bioregion();
        bioregion.setName("Malagasy");
        org.calacademy.antweb.Project project = new org.calacademy.antweb.Project();
        project.setName("madants");
        NumbersTestDb.fill(connection);   // new tables with the shared rows
        addTaxonColumns();
        exec(connection, "alter table proj_taxon add column rev int default 0");   // read by the project list's query
        Country madagascar = new Country();
        madagascar.setId(NumbersTestDb.MADAGASCAR);
        madagascar.setName("Madagascar");
        madagascar.setGeorank("country");
        for (Overview list : new Overview[] {museum, bioregion, project, madagascar}) for (String rank : new String[] {"subfamily", "genus", "species"}) {
            int rows = 0;
            for (String choice : new String[] {"valid", "curated", "all", "fossil"}) {
                org.calacademy.antweb.TaxaPage guide = new org.calacademy.antweb.TaxaPage();
                assertNull(org.calacademy.antweb.search.FieldGuideAction.fetchListed(guide, connection, list, rank, "default", choice));
                Set<String> expected = new TreeSet<>(), shown = new TreeSet<>();
                for (org.calacademy.antweb.Taxon t : new org.calacademy.antweb.home.PlaceViewTotalDb(connection).listPage(list, rank, choice).getChildren())
                    if (!t.getTaxonName().contains("(")) expected.add(t.getTaxonName());
                for (org.calacademy.antweb.Taxon t : guide.getChildren()) shown.add(t.getTaxonName());
                assertEquals(list + " " + rank + " " + choice, expected, shown);
                rows += shown.size();
            }
            assertTrue(list + " " + rank + ": the list of the fixture has rows", rows > 0);
        }
    }

    private static Object swap(Class<?> manager, String field, Object value) throws Exception {
        java.lang.reflect.Field f = manager.getDeclaredField(field);
        f.setAccessible(true);
        Object before = f.get(null);
        f.set(null, value);
        return before;
    }

    // the address of a list's View images as overviewHeading.jsp writes it, read back
    private static Inventory roundTrip(Overview list) {
        String place = list instanceof org.calacademy.antweb.Museum ? "&museumCodeSearchType=equals&museumCode=" + org.calacademy.antweb.util.Html.url(((org.calacademy.antweb.Museum) list).getCode())
            : CompareImages.placeSearch(list.getSearchCriteria());
        Map<String, String[]> params = new java.util.HashMap<>();
        for (String part : ("searchMethod=advancedSearch&advanced=true&family=formicidae&resultRank=specimen" + place
                + "&redFlagOption=exclude&output=viewImages&namesView=curated" + Inventory.param(list)).split("&")) {
            int eq = part.indexOf('=');
            params.put(part.substring(0, eq), new String[] {java.net.URLDecoder.decode(part.substring(eq + 1), java.nio.charset.StandardCharsets.UTF_8)});
        }
        return Inventory.of(params);
    }

    /** The link of every kind of list leads back to that list: a province, a museum, a bioregion, a project (one known by another key too). */
    public void testTheLinkOfEveryKindOfList() throws Exception {
        org.calacademy.antweb.geolocale.Adm1 province = new org.calacademy.antweb.geolocale.Adm1();
        province.setId(9100);
        province.setName("Provence-Alpes-C\u00f4te d'Azur");
        province.setParent("France");
        org.calacademy.antweb.Museum museum = new org.calacademy.antweb.Museum();
        museum.setCode("CASC");
        museum.setName("California Academy of Sciences");
        org.calacademy.antweb.geolocale.Bioregion bioregion = new org.calacademy.antweb.geolocale.Bioregion();
        bioregion.setName("Malagasy");
        org.calacademy.antweb.Project project = new org.calacademy.antweb.Project();
        project.setName("madants");
        org.calacademy.antweb.Project keyed = new org.calacademy.antweb.Project();
        keyed.setName("kingants");
        keyed.setDisplayKey("kingstonants");
        java.util.HashMap<String, org.calacademy.antweb.Project> projects = new java.util.HashMap<>();
        for (org.calacademy.antweb.Project p : new org.calacademy.antweb.Project[] {project, keyed}) projects.put(p.getName(), p);   // as ProjectDb.getAllProjects
        Class<?> places = org.calacademy.antweb.util.GeolocaleMgr.class, museums = org.calacademy.antweb.util.MuseumMgr.class,
            bioregions = org.calacademy.antweb.util.BioregionMgr.class, projectMgr = org.calacademy.antweb.util.ProjectMgr.class;
        Object p = swap(places, "s_geolocales", new java.util.ArrayList<>(Arrays.asList(reunion(), province)));
        Object m = swap(museums, "s_museums", new java.util.ArrayList<>(Arrays.asList(museum)));
        Object b = swap(bioregions, "s_bioregions", new java.util.ArrayList<>(Arrays.asList(bioregion)));
        Object j = swap(projectMgr, "s_allProjectsHash", projects);
        try {
            for (Overview list : new Overview[] {reunion(), province, museum, bioregion, project, keyed}) {
                Inventory found = roundTrip(list);
                assertNotNull(list.getClass().getSimpleName() + " " + list.getName(), found);
                assertEquals(list.getDisplayName(), found.getName());
            }
        } finally {
            swap(places, "s_geolocales", p);
            swap(museums, "s_museums", m);
            swap(bioregions, "s_bioregions", b);
            swap(projectMgr, "s_allProjectsHash", j);
        }
    }
}
