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

    protected void setUp() throws Exception {
        connection = NumbersTestDb.connect();
        NumbersTestDb.create(connection);
        exec(connection, "alter table specimen add column type_status varchar(64), add column toc varchar(64), add column adm2 varchar(64),"
            + " add column localityname varchar(64), add column life_stage varchar(64), add column subcaste varchar(64), add column medium varchar(64),"
            + " add column specimennotes varchar(64), add column created datetime, add column habitat varchar(64), add column microhabitat varchar(64),"
            + " add column collectedby varchar(64), add column datecollectedstart date, add column determinedby varchar(64), add column method varchar(64),"
            + " add column dnaextractionnotes varchar(64), add column locatedat varchar(64), add column elevation varchar(20), add column decimal_longitude decimal(10, 6)");
        exec(connection, "alter table taxon add column subspecies varchar(64)");   // the list reads it (ListView.loadPlaceSpecimens)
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
        Map<String, Set<String>> names = new Inventory(reunion()).namesByChoice(connection);
        assertEquals(set(name("alpha"), name("beta"), name("gamma")), new TreeSet<>(names.get("valid")));
        assertEquals(set(name("alpha"), name("beta"), name("gamma"), name("mu01")), new TreeSet<>(names.get("curated")));
        assertTrue("All names adds the names on specimens: " + names.get("all"), names.get("all").contains(name("loc01")) && names.get("all").contains(name("mu01")));
    }

    /** The case of the decision: a listed taxon without a specimen from the place is shown; the search alone loses it. */
    public void testViewImagesKeepsAListedTaxonWithoutALocalSpecimen() throws Exception {
        assertEquals("the search of the place, before", set("alpha", "beta"), species(search(false, "curated").viewImages(1, "1", null)));
        CompareImages compare = search(true, "curated").viewImages(1, "1", null);
        assertEquals(set("alpha", "beta", "mu01"), species(compare));
        assertEquals("with images or not", 4, compare.getListedTaxa());
        assertEquals(Arrays.asList(name("gamma")), compare.getListedWithoutImages());
        assertEquals("Species list of Reunion \u00b7 Curated \u00b7 4 taxa. 1 has no images in AntWeb: Plagiolepis gamma.", ResultCounts.listed(compare));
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
        assertEquals("Species list of Reunion \u00b7 Curated \u00b7 4 taxa. 3 have no images from Reunion: Plagiolepis beta, Plagiolepis gamma, Plagiolepis mu01.",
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

    /** The parameter of the address; a value that names no list restricts nothing. */
    public void testTheAddress() {
        assertEquals("&inventory=geolocale%3A9001", Inventory.param(reunion()));
        assertEquals("", Inventory.param((Overview) null));
        for (String none : new String[] {null, "", "geolocale", "geolocale:", "geolocale:x", ":5", "elsewhere:5"}) assertNull(none, Inventory.of(none));
    }
}
