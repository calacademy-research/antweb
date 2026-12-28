package test.org.calacademy.antweb.search;

import java.sql.Connection;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

import com.google.gson.Gson;

import junit.framework.TestCase;

import org.calacademy.antweb.search.AdvancedSearch;
import org.calacademy.antweb.search.AdvancedSearchResults;
import org.calacademy.antweb.search.CompareImages;
import org.calacademy.antweb.search.ResultCounts;
import org.calacademy.antweb.search.ResultItem;
import org.calacademy.antweb.search.TaxonTable;

import test.org.calacademy.antweb.util.NumbersTestDb;

import static test.org.calacademy.antweb.util.NumbersTestDb.exec;

/**
 * "Species with images" and each name's imaged specimens are ONE number on the three views of a search: the chooser
 * of Compare images, View images of all specimens (rows) and the Species list (a reviewer on staging with real
 * data, 23 Dec 2026: genus Mystrium in Madagascar. The chooser said "14 species with images" and listed "Mystrium
 * (indet) · 1 specimen" and "Mystrium eques · 19 specimens"; the rows page opened from it said "13 species with
 * images", had no "(indet)" and 20 rows of eques; the Species list "13 with images", eques Imaged 20.)
 *
 * The cause, in this fixture as on staging: with images from all of AntWeb the chooser counted the imaged specimens
 * of EVERY name of the search in all of AntWeb, "(indet)" too (an unidentified Mystrium imaged in Mayotte), while
 * the rows page reads "(indet)" from the search's own specimens only; and the chooser counted specimens with a head,
 * profile or dorsal image, the rows page and the Species list specimens with any image (a label alone too).
 *
 * The one definition (CompareImages.imagedByNameSql): a name of the search counts when a specimen the view shows
 * for it has an image of the ant (any image that is not a label). This search: the search's specimens. All of AntWeb: every specimen of
 * the search's names that are named to species, and the search's own specimens of its other names ("(indet)").
 *
 * The fixture (on the numbers fixture's tables, MySQL): genus Mystrium, 13 names with an imaged specimen in
 * Madagascar (ten species sp01 to sp10, eques, mysticum and its subspecies mysticum minor); eques has two imaged
 * specimens, one with a label image only and one without images in Madagascar, and one imaged specimen in Comoros;
 * "(indet)" has two specimens without images in Madagascar and one imaged in Mayotte.
 */
public class ImagedSpeciesAgreeDbTest extends TestCase {

    private static final String SUB = "amblyoponinae";
    private Connection connection;
    private int imageId = 1000;

    private void specimen(String code, String species, String subspecies, String country, String... shots) throws Exception {
        String name = SUB + "mystrium " + species + (subspecies == null ? "" : " " + subspecies);
        exec(connection, "insert into specimen (code, taxon_name, status, country, family, subfamily, genus, species, subspecies, caste, access_group)"
            + " values ('" + code + "', '" + name + "', 'valid', '" + country + "', 'formicidae', '" + SUB + "', 'mystrium', '" + species + "', "
            + (subspecies == null ? "null" : "'" + subspecies + "'") + ", 'worker', 1)");
        for (String shot : shots)
            exec(connection, "insert into image (id, image_of_id, shot_type, shot_number, artist) values (" + (++imageId) + ", '" + code + "', '" + shot + "', 1, 1)");
    }

    protected void setUp() throws Exception {
        connection = NumbersTestDb.connect();
        NumbersTestDb.create(connection);
        exec(connection, "alter table specimen add column type_status varchar(64), add column toc varchar(64), add column adm2 varchar(64),"
            + " add column localityname varchar(64), add column life_stage varchar(64), add column subcaste varchar(64), add column medium varchar(64),"
            + " add column specimennotes varchar(64), add column created datetime, add column habitat varchar(64), add column microhabitat varchar(64),"
            + " add column collectedby varchar(64), add column datecollectedstart date, add column determinedby varchar(64), add column method varchar(64),"
            + " add column dnaextractionnotes varchar(64), add column locatedat varchar(64), add column elevation varchar(20), add column decimal_longitude decimal(10, 6)");
        exec(connection, "alter table image add column shot_number int default 1");
        exec(connection, "drop table if exists taxon_prop");
        exec(connection, "create table taxon_prop (taxon_name varchar(128), prop varchar(64), value varchar(128))");
        exec(connection, "insert into ant_group (id, name) values (1, 'CAS')");
        exec(connection, "insert into artist (id, name) values (1, 'A. Photographer')");
        for (int i = 1; i <= 10; i++) {
            String sp = String.format("sp%02d", i);
            specimen(sp + "a", sp, null, "Madagascar", "h", "p", "d", "l");
            specimen(sp + "b", sp, null, "Madagascar");
        }
        specimen("eq1", "eques", null, "Madagascar", "h", "p", "d");
        specimen("eq2", "eques", null, "Madagascar", "p");
        specimen("eq3", "eques", null, "Madagascar", "l");          // a label image only
        specimen("eq4", "eques", null, "Madagascar");
        specimen("eq5", "eques", null, "Comoros", "h");             // elsewhere in AntWeb
        specimen("my1", "mysticum", null, "Madagascar", "h");
        specimen("my2", "mysticum", "minor", "Madagascar", "d");
        specimen("in1", "(indet)", null, "Madagascar");
        specimen("in2", "(indet)", null, "Madagascar");
        specimen("in3", "(indet)", null, "Mayotte", "h");            // elsewhere in AntWeb
    }

    protected void tearDown() throws Exception {
        if (connection != null) {
            exec(connection, "drop table if exists taxon_prop");
            connection.close();
        }
    }

    private AdvancedSearch search() {
        AdvancedSearch search = new AdvancedSearch();
        search.setFamily("formicidae");
        search.setGenus("Mystrium");
        search.setGenusSearchType("equals");
        search.setCountry("Madagascar");
        search.setConnection(connection);
        return search;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> data(CompareImages compare) {
        return new Gson().fromJson(compare.toJson(), Map.class);
    }

    /** The chooser of Compare images: name ("mystrium eques") to the number beside it. */
    @SuppressWarnings("unchecked")
    private Map<String, Integer> chooser(String imagesFrom) throws Exception {
        CompareImages compare = search().compareImages(1, imagesFrom);
        assertTrue("13 imaged species are over the limit of a comparison: the chooser", compare.isChooser());
        Map<String, Integer> byName = new TreeMap<>();
        for (Map<String, Object> row : (List<Map<String, Object>>) data(compare).get("chooser"))
            byName.put(String.valueOf(row.get("name")).toLowerCase(Locale.ROOT), ((Number) row.get("specimens")).intValue());
        return byName;
    }

    private String chooserLine(String imagesFrom) throws Exception {
        return String.valueOf(data(search().compareImages(1, imagesFrom)).get("countLine"));
    }

    /** View images of all specimens: name to its rows on the page. */
    @SuppressWarnings("unchecked")
    private Map<String, Integer> rows(String imagesFrom) throws Exception {
        Map<String, Integer> byName = new TreeMap<>();
        for (Map<String, Object> row : (List<Map<String, Object>>) data(search().viewImages(1, "0", imagesFrom)).get("rows"))
            byName.merge(String.valueOf(row.get("name")).toLowerCase(Locale.ROOT), 1, Integer::sum);
        return byName;
    }

    /** View images, One per species: the names of its rows, and its count line in line[0]. */
    @SuppressWarnings("unchecked")
    private java.util.Set<String> onePerSpecies(String imagesFrom, String[] line) throws Exception {
        Map<String, Object> data = data(search().viewImages(1, "1", imagesFrom));
        assertEquals(Boolean.TRUE, data.get("onePerSpecies"));
        java.util.Set<String> names = new java.util.TreeSet<>();
        for (Map<String, Object> row : (List<Map<String, Object>>) data.get("rows")) names.add(String.valueOf(row.get("name")).toLowerCase(Locale.ROOT));
        assertEquals("one row a name", names.size(), ((List<Object>) data.get("rows")).size());
        line[0] = String.valueOf(data.get("countLine"));
        return names;
    }

    private String rowsLine(String imagesFrom) throws Exception {
        return String.valueOf(data(search().viewImages(1, "0", imagesFrom)).get("countLine"));
    }

    private static int sum(Map<String, Integer> byName) {
        int n = 0;
        for (int v : byName.values()) n += v;
        return n;
    }

    /** The Species list: name to its Imaged cell, the names with Imaged over 0 only; "line" holds its count line. */
    private Map<String, Integer> speciesList(String[] line) throws Exception {
        AdvancedSearchResults results = new AdvancedSearchResults();
        results.setResults(search().getResults(), null, null);
        List<ResultItem> taxa = results.getSpeciesList();
        List<TaxonTable.Row> rows = TaxonTable.rows(results.getResults(), taxa, "species");
        Map<String, Integer> byName = new TreeMap<>();
        for (int i = 0; i < taxa.size(); i++)
            if (rows.get(i).imaged > 0) byName.put(taxa.get(i).getFullName().toLowerCase(Locale.ROOT), rows.get(i).imaged);
        line[0] = ResultCounts.speciesList("species", taxa, rows, results.getResults().size(), false);
        return byName;
    }

    private static Map<String, Integer> expected(int eques) {
        Map<String, Integer> byName = new TreeMap<>();
        for (int i = 1; i <= 10; i++) byName.put(String.format("mystrium sp%02d", i), 1);
        byName.put("mystrium eques", eques);
        byName.put("mystrium mysticum", 1);
        byName.put("mystrium mysticum minor", 1);
        return byName;
    }

    /** Images from all of AntWeb, the default of a search with a place (the case of staging). */
    public void testAllOfAntWebTheChooserAndTheRowsAgree() throws Exception {
        Map<String, Integer> chooser = chooser(null), rows = rows("all");
        // staging: the chooser said 14 (with "(indet)", imaged only outside the search), the rows page 13
        assertEquals("species with images, chooser and rows page: " + chooser.keySet() + " / " + rows.keySet(), chooser.size(), rows.size());
        assertFalse("\"(indet)\" has no imaged specimen in the search: the chooser must not offer it", chooser.containsKey("mystrium (indet)"));
        // staging: eques 19 beside its name in the chooser, 20 rows (one a specimen with a label image only)
        assertEquals("the number beside each name is its rows on the rows page", chooser, rows);
        assertEquals(expected(3), chooser);
        // the chooser's line and One per species say where their numbers are counted (production review, 23 Dec 2026)
        assertEquals("28 specimens in this search \u00b7 13 taxa with images, from all of AntWeb", chooserLine(null));
        String[] oneAll = new String[1];
        assertEquals("One per species and All specimens, both from all of AntWeb: the same species", rows.keySet(), onePerSpecies("all", oneAll));
        assertEquals("13 taxa with images, from all of AntWeb \u00b7 One specimen per taxon \u00b7 13 with images from this search", oneAll[0]);
        assertEquals("13 taxa with images \u00b7 15 specimens with images, from all of AntWeb", rowsLine("all"));
        assertEquals(15, sum(chooser));
    }

    /** Images from this search: the same names, their specimens of the search only; the Species list is this mode. */
    public void testThisSearchTheChooserTheRowsAndTheSpeciesListAgree() throws Exception {
        Map<String, Integer> chooser = chooser("search"), rows = rows("search");
        String[] line = new String[1];
        Map<String, Integer> list = speciesList(line);
        assertEquals("the chooser and the rows page", chooser, rows);
        assertEquals("the chooser and the Imaged column of the Species list (a label image alone is not an image of the ant)", chooser, list);
        String[] one = new String[1];
        assertEquals("One per species shows the names the other views count", chooser.keySet(), onePerSpecies("search", one));
        assertEquals("13 taxa with images \u00b7 One specimen per taxon", one[0]);
        assertEquals(chooser(null).keySet(), onePerSpecies("all", one));
        assertEquals(expected(2), chooser);
        assertEquals("28 specimens \u00b7 13 taxa with images", chooserLine("search"));
        assertEquals("13 taxa with images \u00b7 14 specimens with images", rowsLine("search"));
        assertTrue(line[0], line[0].contains(" \u00b7 13 with images"));
    }

    /**
     * Brian Fisher, 23 Dec 2026 ("Imaged" was settled on 20 October, the definitions of the place pages hold
     * everywhere): an imaged specimen has at least one image of the ant, and an image of the ant is any image that
     * is not a label: head, profile, dorsal, ventral (v), field (f) and any other view. A specimen with only a
     * ventral image and one with only a field image are imaged on all three views, in both modes; a specimen with
     * only a label image (l) on none.
     */
    public void testVentralOnlyAndFieldOnlyAreImagedLabelOnlyIsNot() throws Exception {
        specimen("vt1", "ventralonly", null, "Madagascar", "v");
        specimen("fd1", "fieldonly", null, "Madagascar", "f", "l");
        specimen("lb1", "labelonly", null, "Madagascar", "l");
        specimen("eq6", "eques", null, "Madagascar", "v");           // a third imaged eques of the search
        Map<String, Integer> here = expected(3), all = expected(4);
        for (Map<String, Integer> m : new Map[] {here, all}) { m.put("mystrium ventralonly", 1); m.put("mystrium fieldonly", 1); }
        assertEquals("the chooser, this search", here, chooser("search"));
        assertEquals("the rows page, this search", here, rows("search"));
        assertEquals("the Species list", here, speciesList(new String[1]));
        assertEquals("the chooser, all of AntWeb", all, chooser(null));
        assertEquals("the rows page, all of AntWeb", all, rows("all"));
        assertEquals("15 taxa with images \u00b7 17 specimens with images", rowsLine("search"));
    }

    /**
     * The check of the other pages (23 Dec 2026): "Images only" of the search and the Specimens list's "N with
     * images" counted a specimen with a label image only. Images only keeps the specimens with an image of the ant
     * (in the paged list's SQL and in the filter of the full results); a row of the list is imaged by the same rule.
     */
    public void testImagesOnlyAndTheSpecimenListLeaveOutLabelOnlySpecimens() throws Exception {
        specimen("vt1", "ventralonly", null, "Madagascar", "v");
        specimen("lb1", "labelonly", null, "Madagascar", "l");
        java.util.Set<String> expected = new java.util.TreeSet<>(java.util.Arrays.asList("eq1", "eq2", "my1", "my2", "vt1"));
        for (int i = 1; i <= 10; i++) expected.add(String.format("sp%02da", i));
        // the paged list
        AdvancedSearch paged = search();
        paged.setImagesOnly("on");
        assertEquals(expected.size(), paged.countPaged());
        java.util.Set<String> codes = new java.util.TreeSet<>();
        for (ResultItem item : paged.getPage(" sp.code", 200, 0)) codes.add(item.getCode());
        assertEquals(expected, codes);
        // the filter of the full results
        AdvancedSearchResults results = new AdvancedSearchResults();
        results.setRset(search().getResults());
        results.setResultsWithFilters(new java.util.ArrayList<>(java.util.Arrays.asList("images")));
        codes.clear();
        for (ResultItem item : results.getRset()) codes.add(item.getCode());
        assertEquals(expected, codes);
        // the rows of the Specimens list: "N with images" counts by ImageCounts.isImaged
        java.lang.reflect.Field groups = org.calacademy.antweb.util.GroupMgr.class.getDeclaredField("s_groups");   // no upload groups here
        groups.setAccessible(true);
        if (groups.get(null) == null) groups.set(null, new java.util.ArrayList<org.calacademy.antweb.Group>());
        AdvancedSearchResults all = new AdvancedSearchResults();
        all.setRset(search().getPage(" sp.code", 200, 0));   // as SearchAction sets a page of the list
        all.setResultsWithFilters(new java.util.ArrayList<>());
        codes.clear();
        for (org.calacademy.antweb.Taxon t : all.getResultsAsTaxon().getChildren())
            if (org.calacademy.antweb.ImageCounts.isImaged(t)) codes.add(((org.calacademy.antweb.Specimen) t).getCode());
        assertEquals(expected, codes);
        all = new AdvancedSearchResults();
        all.setRset(search().getResults());                  // the full results (an older session list)
        all.setResultsWithFilters(new java.util.ArrayList<>());
        codes.clear();
        for (org.calacademy.antweb.Taxon t : all.getResultsAsTaxon().getChildren())
            if (org.calacademy.antweb.ImageCounts.isImaged(t)) codes.add(((org.calacademy.antweb.Specimen) t).getCode());
        assertEquals(expected, codes);
    }

    /** The field guide's "Only species with images": a species with an imaged specimen by the one rule. A species
     *  with only a field image (or a second shot, or a ventral one) stays; one with only a label image goes. Which
     *  picture the guide then shows is another matter (FieldGuideResultsAction.imagedSpecimens). */
    public void testFieldGuideOnlySpeciesWithImagesKeepsAFieldOnlySpecies() throws Exception {
        specimen("vt1", "ventralonly", null, "Madagascar", "v");
        specimen("fd1", "fieldonly", null, "Madagascar", "f");
        specimen("lb1", "labelonly", null, "Madagascar", "l");
        for (String sp : new String[] {"ventralonly", "fieldonly", "labelonly", "sp01"})
            exec(connection, "insert into taxon (taxon_name, taxarank, status, family, subfamily, genus, species) values ('" + SUB + "mystrium " + sp
                + "', 'species', 'valid', 'formicidae', '" + SUB + "', 'mystrium', '" + sp + "')");
        java.util.Set<String> valid = new java.util.HashSet<>(), imaged = new java.util.TreeSet<>();
        org.calacademy.antweb.search.FieldGuideResultsAction.speciesInfo(connection, java.util.Arrays.asList("mystrium"), true, valid, imaged);
        java.util.Set<String> expected = new java.util.TreeSet<>();
        for (String sp : new String[] {"ventralonly", "fieldonly", "sp01"}) expected.add(org.calacademy.antweb.search.FieldGuideOptions.key("mystrium", sp));
        assertEquals(expected, imaged);
    }

    /** Compare images of a few species, read from the database: a species with only a ventral image has that
     *  image named in its column (other), in both modes; its label is never one. */
    @SuppressWarnings("unchecked")
    public void testCompareImagesReadsAnotherViewForASpeciesWithoutHeadProfileOrDorsal() throws Exception {
        specimen("vt1", "ventralonly", null, "Madagascar", "v", "l");
        specimen("lb1", "labelonly", null, "Madagascar", "l");
        for (String from : new String[] {null, "search"}) {
            AdvancedSearch search = search();
            search.setSpecies("ventralonly, sp01, labelonly");
            search.setSpeciesSearchType("equals");
            CompareImages compare = search.compareImages(1, from);
            assertFalse(compare.isChooser());
            Map<String, Map<String, Object>> byName = new java.util.HashMap<>();
            for (Map<String, Object> col : (List<Map<String, Object>>) data(compare).get("columns")) byName.put((String) col.get("name"), col);
            Map<String, Object> other = (Map<String, Object>) byName.get("Mystrium ventralonly").get("other");
            assertNotNull("mode " + from + ": " + byName.keySet(), other);
            assertEquals("vt1", other.get("code"));
            assertEquals("ventral", other.get("view"));
            assertNull(byName.get("Mystrium sp01").get("other"));
            assertEquals(1, ((List<Object>) byName.get("Mystrium sp01").get("specimens")).size());
            assertNull("a species with only a label image has no column", byName.get("Mystrium labelonly"));
        }
    }

    /** A species whose only image is a label is "with images" on none of the views. */
    public void testALabelAloneIsNotAnImageOfTheAnt() throws Exception {
        specimen("lb1", "labelonly", null, "Madagascar", "l");
        for (String from : new String[] {null, "search"}) assertFalse(chooser(from).containsKey("mystrium labelonly"));
        for (String from : new String[] {"all", "search"}) assertFalse(rows(from).containsKey("mystrium labelonly"));
        assertFalse(speciesList(new String[1]).containsKey("mystrium labelonly"));
        assertTrue(rowsLine("search"), rowsLine("search").startsWith("13 taxa with images"));
    }

    /** A species of the search imaged only elsewhere counts with All of AntWeb on both pages, and with This search on none. */
    public void testASpeciesImagedOnlyElsewhere() throws Exception {
        specimen("el1", "elsewhere", null, "Madagascar");
        specimen("el2", "elsewhere", null, "Comoros", "h", "p");
        specimen("el3", "elsewhere", null, "Comoros", "l");
        Map<String, Integer> chooser = chooser(null), rows = rows("all");
        assertEquals(Integer.valueOf(1), chooser.get("mystrium elsewhere"));
        assertEquals(chooser, rows);
        assertEquals(14, chooser.size());
        assertEquals("14 taxa with images \u00b7 16 specimens with images, from all of AntWeb", rowsLine("all"));
        assertEquals(expected(2), chooser("search"));
        assertEquals(expected(2), rows("search"));
    }

    /** A specimen not identified to species is never listed or counted as a species (settled; the staging run of 23
     *  Dec 2026: One per species listed "(indet)" names). An imaged "(indet)" specimen of the search raises none of
     *  the three numbers: the Species list's "N with images", One per species, All specimens and the chooser. Its
     *  row is still on the rows page of all specimens and its Imaged number in the Unidentified material. */
    public void testIndetImagedInTheSearchIsNotASpeciesWithImages() throws Exception {
        specimen("in4", "(indet)", null, "Madagascar", "p");
        for (String from : new String[] {null, "search"}) {
            String f = from == null ? "all" : from;
            Map<String, Integer> chooser = chooser(from), rows = rows(f);
            assertFalse("the chooser offers a name not identified to species", chooser.containsKey("mystrium (indet)"));
            assertEquals(13, chooser.size());
            assertEquals("the rows page still shows the imaged specimen", Integer.valueOf(1), rows.get("mystrium (indet)"));
            String[] line = new String[1];
            assertEquals("One per species, images from " + from, chooser.keySet(), onePerSpecies(f, line));
            assertEquals("13 taxa with images" + (from == null ? ", from all of AntWeb" : "") + " \u00b7 One specimen per taxon" + (from == null ? " \u00b7 13 with images from this search" : ""), line[0]);
            assertTrue(rowsLine(f), rowsLine(f).startsWith("13 taxa with images \u00b7 "));
            assertTrue(chooserLine(from), chooserLine(from).endsWith(" \u00b7 13 taxa with images" + (from == null ? ", from all of AntWeb" : "")));
        }
        // the Species list (Brian Fisher, 23 Dec 2026, the general rule of taxonomic counts): "(indet)" is not a row of
        // its species; its imaged specimen is in the Unidentified material under them (SearchTally)
        String[] list = new String[1];
        assertNull(speciesList(list).get("mystrium (indet)"));
        assertTrue(list[0], list[0].contains(" \u00b7 13 with images"));
        AdvancedSearchResults results = new AdvancedSearchResults();
        results.setResults(search().getResults(), null, null);
        org.calacademy.antweb.search.SearchTally tally = org.calacademy.antweb.search.SearchTally.of(results.getResults());
        assertEquals(13, tally.speciesImaged);
        assertEquals("Mystrium (indet)", tally.unidentified.get(0).name);
        assertEquals(1, tally.unidentified.get(0).imaged);
        assertEquals(3, tally.unidentified.get(0).specimens);
    }

    /** One caste of View images (Brian Fisher, 25 Dec 2026, D-699): the caste read in SQL is the one read in Java for
     *  every form of the field, each button's number is what its page shows, and the castes add up to All. */
    @SuppressWarnings("unchecked")
    public void testOneCasteOfViewImages() throws Exception {
        String[][] castes = {{"sp01a", "Queen", null}, {"sp02a", "queen", "ergatoid"}, {"sp03a", "worker", "Major/Soldier"}, {"sp04a", " male ", ""},
            {"sp05a", null, null}, {"sp06a", "larva", "major"}, {"eq2", "queen", null}, {"eq5", "queen", null}};
        for (String[] c : castes) {
            exec(connection, "update specimen set caste = " + (c[1] == null ? "null" : "'" + c[1] + "'") + ", subcaste = " + (c[2] == null ? "null" : "'" + c[2] + "'") + " where code = '" + c[0] + "'");
            try (java.sql.Statement st = connection.createStatement();
                 java.sql.ResultSet rs = st.executeQuery("select " + CompareImages.CASTE_KEY_SQL + " from specimen sp where sp.code = '" + c[0] + "'")) {
                rs.next();
                assertEquals(c[0], CompareImages.casteKey(c[1], c[2]), rs.getString(1));
            }
        }
        for (String from : new String[] {null, "all"})
            for (String one : new String[] {"0", "1"}) {
                AdvancedSearch every = search();
                Map<String, Object> all = data(every.viewImages(1, one, from));
                Map<String, Object> counts = (Map<String, Object>) all.get("casteCounts");
                String at = "from " + from + ", one " + one + ": " + counts;
                assertEquals("all", all.get("viewCaste"));
                assertEquals(at, ((List<Object>) all.get("rows")).size(), ((Number) counts.get("all")).intValue());
                int sum = 0;
                for (String caste : CompareImages.CASTE_CHOICES) {
                    AdvancedSearch search = search();
                    search.setViewCaste(caste);
                    Map<String, Object> data = data(search.viewImages(1, one, from));
                    List<Map<String, Object>> rows = (List<Map<String, Object>>) data.get("rows");
                    assertEquals(at + " " + caste, ((Number) counts.get(caste)).intValue(), rows.size());
                    assertEquals("the buttons keep their numbers", counts, data.get("casteCounts"));
                    for (Map<String, Object> row : rows) assertEquals(at, caste, row.get("caste"));
                    sum += rows.size();
                }
                if ("0".equals(one)) assertEquals(at, ((Number) counts.get("all")).intValue() - 2, sum);   // sp05a, sp06a: no caste, a larva
            }
        // eques has a worker and a queen: One per species shows its queen when queens are chosen
        AdvancedSearch queens = search();
        queens.setViewCaste("queen");
        assertEquals("3 taxa with images, from all of AntWeb \u00b7 One queen per taxon", data(queens.viewImages(1, "1", null)).get("countLine"));
    }

    /** A caste with no images in the search: the page says so; it is not looked for in all of AntWeb (code review, 25 Dec 2026). */
    public void testACasteWithoutImagesInTheSearch() throws Exception {
        exec(connection, "update specimen set caste = if(code = 'eq5', 'queen', 'worker')");   // the one queen is of the Comoros
        for (String from : new String[] {null, "search"}) for (String one : new String[] {"0", "1"}) {
            if (from == null && "1".equals(one)) continue;   // One per species opens with all of AntWeb
            AdvancedSearch search = search();
            search.setViewCaste("queen");
            Map<String, Object> data = data(search.viewImages(1, one, from));
            assertEquals("No queen with images.", data.get("countLine"));
            assertEquals(0, ((List<?>) data.get("rows")).size());
            assertEquals("the buttons are of this search", 0, ((Number) ((Map<?, ?>) data.get("casteCounts")).get("queen")).intValue());
        }
    }

    /** The switch Names: Valid | Curated | All specimen names (Brian Fisher, 27 Dec 2026, D-715: the Images page of
     *  Eburopone said 17 species, View images and Compare images 32): the number on each button is what its choice
     *  shows, on both views, from this search and from all of AntWeb; another choice does not change the numbers. */
    @SuppressWarnings("unchecked")
    public void testTheNamesSwitch() throws Exception {
        for (String mg : new String[] {"mg01", "mg02", "mg03"}) {   // morphospecies, imaged; mg01 and mg02 on a curator's list
            specimen(mg + "a", mg, null, "Madagascar", "h");
            exec(connection, "update specimen set status = 'morphotaxon' where species = '" + mg + "'");
        }
        exec(connection, "insert into geolocale_taxon (geolocale_id, taxon_name, source) values (1, '" + SUB + "mystrium mg01', 'curator')");
        exec(connection, "insert into project (project_name) values ('someants')");
        exec(connection, "insert into proj_taxon (project_name, taxon_name, source) values ('someants', '" + SUB + "mystrium mg02', 'speciesList')");
        exec(connection, "insert into proj_taxon (project_name, taxon_name, source) values ('allantwebants', '" + SUB + "mystrium mg03', 'speciesList')");
        exec(connection, "update specimen set status = 'indetermined' where species = '(indet)'");
        // a valid fossil: Valid and Curated are living species, as on every list (D-LST-1); mg03 is on a system list only,
        // which is no curator's entry (ListView.vettedCondition)
        specimen("amber1", "succineum", null, "Madagascar", "h");
        exec(connection, "replace into taxon (taxon_name, taxarank, status, subfamily, genus, species, fossil) values ('" + SUB + "mystrium succineum', 'species', 'valid', '" + SUB + "', 'mystrium', 'succineum', 1)");
        Map<String, Integer> numbers = new TreeMap<>(Map.of("valid", 13, "curated", 15, "all", 17));
        for (String from : new String[] {"search", "all"}) for (String choice : new String[] {null, "valid", "curated", "all", "nonsense"}) {
            String shown = "valid".equals(choice) || "curated".equals(choice) ? choice : "all";
            for (String one : new String[] {"1", "0", "compare"}) {
                String at = from + " " + choice + " " + one;
                AdvancedSearch search = search();
                search.setNamesView(choice);
                CompareImages compare = "compare".equals(one) ? search.compareImages(1, from) : search.viewImages(1, one, from);
                assertEquals(at, numbers, new TreeMap<>(compare.getNamesCounts()));
                assertEquals(at, shown, compare.getNamesChoice());
                Map<String, Object> data = data(compare);
                java.util.Set<String> names = new java.util.TreeSet<>();
                for (Map<String, Object> row : (List<Map<String, Object>>) data.get("compare".equals(one) ? "chooser" : "rows")) names.add(String.valueOf(row.get("name")));
                assertEquals(at + " " + names, numbers.get(shown).intValue(), names.size());
            }
        }
        // one caste: the numbers of the names with an image of that caste
        exec(connection, "update specimen set caste = 'queen' where code in ('mg01a', 'mg03a', 'sp01a')");
        AdvancedSearch queens = search();
        queens.setViewCaste("queen");
        assertEquals(new TreeMap<>(Map.of("valid", 1, "curated", 2, "all", 3)), new TreeMap<>(queens.viewImages(1, "1", "search").getNamesCounts()));
    }

    /** No switch where it changes nothing (every name is valid), and none on a pasted list of codes. */
    public void testNoNamesSwitchWhereItChangesNothing() throws Exception {
        assertNull(search().viewImages(1, "1", "search").getNamesCounts());
        AdvancedSearch codes = search();
        codes.setSpecimenCode("sp01a, sp02a");
        codes.setSpecimenCodeSearchType("equals");
        codes.setNamesView("valid");
        assertNull(codes.viewImages(1, null, null).getNamesCounts());
        // a choice without images: the switch stays, so there is a way back
        exec(connection, "update specimen set status = 'morphotaxon'");
        AdvancedSearch none = search();
        none.setNamesView("valid");
        CompareImages empty = none.viewImages(1, "1", "search");
        assertEquals(0, empty.imageCount());
        assertEquals(Integer.valueOf(0), empty.getNamesCounts().get("valid"));
        assertEquals(Integer.valueOf(13), empty.getNamesCounts().get("all"));
    }
}
