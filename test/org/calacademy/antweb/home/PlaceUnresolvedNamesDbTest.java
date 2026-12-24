package test.org.calacademy.antweb.home;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import junit.framework.TestCase;

import org.calacademy.antweb.ListView;
import org.calacademy.antweb.Overview;
import org.calacademy.antweb.Rank;
import org.calacademy.antweb.StatusSet;
import org.calacademy.antweb.TaxaPage;
import org.calacademy.antweb.Taxon;
import org.calacademy.antweb.Museum;
import org.calacademy.antweb.Project;
import org.calacademy.antweb.geolocale.Bioregion;
import org.calacademy.antweb.geolocale.Country;
import org.calacademy.antweb.home.GenusOnly;
import org.calacademy.antweb.home.PlaceGenusCurationDb;
import org.calacademy.antweb.home.PlaceNameGroups;
import org.calacademy.antweb.home.PlaceViewTotalDb;

import test.org.calacademy.antweb.util.NumbersTestDb;

import static test.org.calacademy.antweb.util.NumbersTestDb.*;

/**
 * Place pages and the names AntCat calls unidentifiable or does not know (unrecognized). Brian Fisher, 23 Dec 2026
 * (15:10), part B of the audit rows of the general rule of taxonomic counts:
 *
 *   B1 "Genus rows and Not curated: unidentifiable and unrecognized names get their own line, apart from "identified
 *      to genus only"."
 *   B2 "All specimen names: the header counts species only, then says what else is listed, for example "120 species ·
 *      14 names identified only to genus · 2 unidentifiable or unrecognized names". The parts must add up to the rows
 *      shown."
 *   B3 "NO CHANGE to the Valid and Curated genus lists. A genus known in a place only from an unidentifiable or
 *      unrecognized name stays out of Genera and out of both lists, for the same reason as my 4 November rule. Check
 *      that it appears under All specimen names."
 *
 * The fixture: the numbers fixture's Madagascar (Pheidole a, b, a x; Hypoponera b), and here: "Pheidole (indet)" (3
 * specimens), Pheidole yy (unidentifiable, 2) and Pheidole zz (unrecognized, 1); Carebara, known there only from
 * Carebara uu (unidentifiable, 2 specimens); a cricket (Teleogryllus xx, stored unrecognized as the May clean-up left
 * such names), which is not an ant and stays off the place's lists (21 October). The lists are built by the list
 * page's own code (TaxaPage, as PlaceViewTotalDb builds them) and the Genera number is the one the place page shows.
 * The "(indet)" case of B3 is pinned by PlaceIndetGenusDbTest.
 *
 * Brian Fisher, 23 Dec 2026 (15:45): "A genus known in a place only from an unrecognized name comes out of Genera and
 * of the Valid and Curated genus lists". "Curated is valid names plus curated morphospecies, and an unrecognized name
 * is neither."
 *   1 "The genus stays on the lists if the place also has a valid species or a curated morphospecies of it from any
 *     source (specimen, curated entry, literature or AntCat)."
 *   2 "A genus that comes out appears under All specimen names, with its specimens."
 *   3 "It comes back by itself at the next daily update when the name is corrected or AntCat adds it."
 *   4 "The same rule on every kind of list: places, bioregions, museums and projects. The Genera number always equals
 *     the list it opens."
 *   6 "the genus list's All specimen names header counts genera only, then says what else is listed. A placeholder
 *     such as "(myrmicinae)" never counts as a genus."
 *   7 (reported, not changed) a genus known in a place only from morphospecies that are not curated.
 */
public class PlaceUnresolvedNamesDbTest extends TestCase {

    static final String CAREBARA = "myrmicinaecarebara";
    static final String CAREBARA_UU = "myrmicinaecarebara uu";
    static final String P_INDET = PHEIDOLE + " (indet)";
    static final String P_YY = PHEIDOLE + " yy";
    static final String P_ZZ = PHEIDOLE + " zz";
    static final String CRICKET = "gryllinaeteleogryllus";
    static final String CRICKET_XX = "gryllinaeteleogryllus xx";

    private Connection connection;

    @Override
    protected void setUp() throws Exception {
        org.calacademy.antweb.home.StatisticsDb.forgetImagedNames();
        connection = connect();
        fill(connection);
        exec("alter table taxon add column subspecies varchar(64), add column antcat_id int, add column type tinyint default 0,"
            + " add column author_date varchar(128)");
        exec("update taxon set genus = 'pheidole' where taxon_name like 'myrmicinaepheidole%'");
        exec("update taxon set genus = 'hypoponera' where taxon_name like 'ponerinaehypoponera%'");
        exec("update taxon set species = substring_index(taxon_name, ' ', -1) where taxarank in ('species', 'subspecies')");
        exec("update taxon set species = 'a', subspecies = 'x' where taxon_name = '" + PAX + "'");   // as the live table has a subspecies
        exec("update specimen set genus = 'pheidole' where taxon_name like 'myrmicinaepheidole%'");
        exec("update specimen set genus = 'hypoponera' where taxon_name like 'ponerinaehypoponera%'");
        exec("alter table proj_taxon add column rev int default 0");   // read by the project list's query
        exec("drop table if exists place_view_total");
        exec("drop table if exists place_view_total_state");
        exec("drop table if exists place_view_name");
        exec(PlaceViewTotalDb.createTable(null, null));
        exec(PlaceViewTotalDb.createStateTable(null, null));
        exec(PlaceViewTotalDb.createNameTable(null, null));
        PlaceViewTotalDb.setAfterPlaceForTests(null);
    }

    @Override
    protected void tearDown() throws Exception {
        PlaceViewTotalDb.setAfterPlaceForTests(null);
        if (connection != null) connection.close();
    }

    private void exec(String sql) throws Exception {
        NumbersTestDb.exec(connection, sql);
    }

    private static Country madagascar() {
        Country c = new Country();
        c.setId(MADAGASCAR);
        c.setName("Madagascar");
        c.setGeorank("country");
        return c;
    }

    private void name(String taxonName, String status, String genusRow, String family, String subfamily, String genus, String species) throws Exception {
        exec("insert into taxon (taxon_name, taxarank, status, parent_taxon_name, family, subfamily, genus, species) values ('" + taxonName
            + "', 'species', '" + status + "', '" + genusRow + "', '" + family + "', '" + subfamily + "', '" + genus + "', '" + species + "')");
    }

    private void specimens(String prefix, int n, String taxonName, String status, String family, String subfamily, String genus, String species) throws Exception {
        for (int i = 1; i <= n; i++) {
            exec("insert into specimen (code, taxon_name, status, country, museum, bioregion, family, subfamily, genus, species) values ('" + prefix + i
                + "', '" + taxonName + "', '" + status + "', 'Madagascar', 'CASC', 'Malagasy', '" + family + "', '" + subfamily + "', '" + genus + "', '"
                + species + "')");
        }
        exec("insert into geolocale_taxon (geolocale_id, taxon_name, source, specimen_count) values (" + MADAGASCAR + ", '" + taxonName + "', 'specimen', " + n + ")");
    }

    /** "Pheidole (indet)", Pheidole yy (unidentifiable), Pheidole zz (unrecognized) and a cricket, collected in Madagascar. */
    private void addPheidoleNames() throws Exception {
        name(P_INDET, "indetermined", PHEIDOLE, "formicidae", MYRM, "pheidole", "(indet)");
        name(P_YY, "unidentifiable", PHEIDOLE, "formicidae", MYRM, "pheidole", "yy");
        name(P_ZZ, "unrecognized", PHEIDOLE, "formicidae", MYRM, "pheidole", "zz");
        specimens("pin", 3, P_INDET, "indetermined", "formicidae", MYRM, "pheidole", "(indet)");
        specimens("pyy", 2, P_YY, "unidentifiable", "formicidae", MYRM, "pheidole", "yy");
        specimens("pzz", 1, P_ZZ, "unrecognized", "formicidae", MYRM, "pheidole", "zz");
        // not an ant, stored with status unrecognized
        exec("insert into taxon (taxon_name, taxarank, status, parent_taxon_name, family, subfamily, genus, species) values"
            + " ('" + CRICKET + "', 'genus', 'unrecognized', 'gryllinae', 'gryllidae', 'gryllinae', 'teleogryllus', null)");
        name(CRICKET_XX, "unrecognized", CRICKET, "gryllidae", "gryllinae", "teleogryllus", "xx");
        specimens("cri", 1, CRICKET_XX, "unrecognized", "gryllidae", "gryllinae", "teleogryllus", "xx");
    }

    /** Carebara in Madagascar, from one name only: its genus row and the name's row on the list as from specimens. */
    private void addCarebara(String status) throws Exception {
        exec("insert into taxon (taxon_name, taxarank, status, parent_taxon_name, family, subfamily, genus, species) values"
            + " ('" + CAREBARA + "', 'genus', 'valid', '" + MYRM + "', 'formicidae', '" + MYRM + "', 'carebara', null)");
        exec("insert into geolocale_taxon (geolocale_id, taxon_name, source) values (" + MADAGASCAR + ", '" + CAREBARA + "', 'specimen')");
        name(CAREBARA_UU, status, CAREBARA, "formicidae", MYRM, "carebara", "uu");
        specimens("car", 2, CAREBARA_UU, status, "formicidae", MYRM, "carebara", "uu");
    }

    /** The place's list of a rank in a view, built as the list page builds it (PlaceViewTotalDb.listPage). */
    private TaxaPage page(Overview place, String rank, String choice) throws Exception {
        TaxaPage page = new TaxaPage();
        if ((Rank.GENUS.equals(rank) && ListView.readsPlaceSpecimens(place)) || (Rank.SPECIES.equals(rank) && ListView.addsSpecimenNames(place))) {
            page.loadCollected(connection, place, rank);
        }
        page.fetchChildren(connection, place, rank, false, true, false, true, null, StatusSet.listStatusSet(choice, place.getName()));
        if (Rank.GENUS.equals(rank)) page.findGenusRows(connection, place, choice);
        return page;
    }

    private List<Taxon> list(Overview place, String rank, String choice) throws Exception {
        TaxaPage page = page(place, rank, choice);
        return page.getChildren() == null ? new ArrayList<Taxon>() : page.getChildren();
    }

    private List<Taxon> list(String rank, String choice) throws Exception {
        return list(madagascar(), rank, choice);
    }

    private List<String> names(Overview place, String rank, String choice) throws Exception {
        List<String> out = new ArrayList<>();
        for (Taxon t : list(place, rank, choice)) out.add(t.getTaxonName());
        return out;
    }

    private List<String> names(String rank, String choice) throws Exception {
        return names(madagascar(), rank, choice);
    }

    /** The Genera number the place's page shows, as the daily update stores it (place_view_total). */
    private int storedGenera(Overview place) throws Exception {
        new PlaceGenusCurationDb(connection).fillAll();
        new PlaceViewTotalDb(connection).fill(Arrays.<Overview>asList(place), true);
        String[] tk = PlaceViewTotalDb.typeAndKey(place);
        try (PreparedStatement s = connection.prepareStatement("select n from place_view_total where list_type = ? and list_key = ? and taxarank = 'genus'")) {
            s.setString(1, tk[0]);
            s.setString(2, tk[1]);
            try (ResultSet r = s.executeQuery()) {
                return r.next() ? r.getInt(1) : -1;
            }
        }
    }

    private int storedGenera() throws Exception {
        return storedGenera(madagascar());
    }

    /** The next daily update: every stored total is older than its data. */
    private void nextDay() throws Exception {
        exec("update place_view_total_state set counted = counted - interval 1 hour, checked = checked - interval 1 hour");
    }

    private static Museum casc() {
        Museum m = new Museum();
        m.setCode("CASC");
        m.setName("CASC");
        return m;
    }

    private static Bioregion malagasy() {
        Bioregion b = new Bioregion();
        b.setName("Malagasy");
        return b;
    }

    private static Project madants() {
        Project p = new Project();
        p.setName("madants");
        return p;
    }

    /** Madagascar (a country), the museum CASC, the bioregion Malagasy and the project madants. */
    private static Overview[] everyKind() {
        return new Overview[] {madagascar(), casc(), malagasy(), madants()};
    }

    /** The rows of a name on the lists of CASC, Malagasy and madants (Madagascar's: specimens()). */
    private void onTheOtherLists(String taxonName) throws Exception {
        exec("insert into museum_taxon (code, taxon_name) values ('CASC', '" + taxonName + "')");
        exec("insert into bioregion_taxon (bioregion_name, taxon_name, source) values ('Malagasy', '" + taxonName + "', 'specimen')");
        exec("insert into proj_taxon (project_name, taxon_name, source) values ('madants', '" + taxonName + "', 'specimen')");
    }

    /** Carebara from one name only, on every kind of list: Madagascar, CASC, Malagasy and madants. */
    private void addCarebaraEverywhere(String status) throws Exception {
        addCarebara(status);
        onTheOtherLists(CAREBARA);
        onTheOtherLists(CAREBARA_UU);
    }

    /** A second name of Carebara in Madagascar with n specimens (0: a list entry only, of the source given). */
    private void carebaraName(String epithet, String status, int n, String source) throws Exception {
        String taxonName = CAREBARA + " " + epithet;
        name(taxonName, status, CAREBARA, "formicidae", MYRM, "carebara", epithet);
        if (n > 0) specimens("c" + epithet, n, taxonName, status, "formicidae", MYRM, "carebara", epithet);
        else exec("insert into geolocale_taxon (geolocale_id, taxon_name, source) values (" + MADAGASCAR + ", '" + taxonName + "', '" + source + "')");
    }

    /** The header of the genus list in All specimen names, as the page writes it. */
    private PlaceNameGroups.GenusTally genusHeader(Overview place) throws Exception {
        TaxaPage page = page(place, Rank.GENUS, StatusSet.LIST_ALL);
        return PlaceNameGroups.genusTally(page.getChildren(), page.getGenusRows());
    }

    // ------------------------------------------------------------------------------------------------ B2

    public void testAllSpecimenNamesHeaderCountsSpeciesAndItsPartsAddUpToTheRows() throws Exception {
        List<Taxon> before = list(Rank.SPECIES, StatusSet.LIST_ALL);
        PlaceNameGroups.Tally plain = PlaceNameGroups.tally(before);
        assertEquals("the fixture's Madagascar lists species only: " + plain.text(), before.size(), plain.species);
        assertEquals(before.size() + " species", plain.text());

        addPheidoleNames();
        addCarebara("unidentifiable");
        List<Taxon> rows = list(Rank.SPECIES, StatusSet.LIST_ALL);
        List<String> listed = names(Rank.SPECIES, StatusSet.LIST_ALL);
        for (String name : new String[] {P_INDET, P_YY, P_ZZ, CAREBARA_UU}) assertTrue(name + " is listed under All specimen names: " + listed, listed.contains(name));
        assertFalse("a cricket is not on a place's list (21 October): " + listed, listed.contains(CRICKET_XX));

        PlaceNameGroups.Tally t = PlaceNameGroups.tally(rows);
        assertEquals("species only: the four names added are not species", before.size(), t.species);
        assertEquals("\"Pheidole (indet)\"", 1, t.genusOnly);
        assertEquals("Pheidole yy and Carebara uu (unidentifiable), Pheidole zz (unrecognized)", 3, t.unresolved);
        assertEquals("the parts add up to the rows shown", rows.size(), t.species + t.genusOnly + t.higherOnly + t.unresolved + t.other);
        assertEquals(rows.size(), t.total());
        assertEquals(before.size() + " species \u00b7 1 name identified only to genus \u00b7 3 unidentifiable or unrecognized names", t.text());
        // the numbers the page writes into the header are the same parts
        String html = t.html();
        assertTrue(html, html.contains("id=\"all-names-species\" data-n=\"" + before.size() + "\""));
        assertTrue(html, html.contains("id=\"all-names-genus-only\" data-n=\"1\""));
        assertTrue(html, html.contains("id=\"all-names-unresolved\" data-n=\"3\""));
    }

    // ------------------------------------------------------------------------------------------------ B1

    public void testNotCuratedHeaderSaysUnidentifiableAndUnrecognizedNamesApartFromGenusOnly() throws Exception {
        addPheidoleNames();
        new PlaceGenusCurationDb(connection).fillAll();
        PlaceGenusCurationDb.Row row = PlaceGenusCurationDb.read(connection, madagascar(), MYRM, "pheidole");
        assertNotNull(row);
        // Pheidole in Madagascar: b (a morphospecies on no curated list, 1), "(indet)" 3, yy 2, zz 1
        assertEquals(7, row.notCurated);
        assertEquals("7 specimens not curated: 1 morphospecies (1 specimen), 3 identified only to genus,"
            + " 3 under unidentifiable or unrecognized names", PlaceNameGroups.notCuratedHeader(connection, madagascar(), row));
    }

    public void testTheLineUnderASpeciesListNamesThemApart() throws Exception {
        addPheidoleNames();
        addCarebara("unidentifiable");
        GenusOnly g = GenusOnly.load(connection, madagascar());
        assertEquals("3 specimens identified only to genus are not listed here: Pheidole (3).", g.speciesListText());
        assertEquals("5 specimens under unidentifiable or unrecognized names are not listed here: Carebara (2), Pheidole (3).",
            g.unresolved().speciesListText());
        assertEquals("a cricket is in neither line", 8, g.totalSpecimens() + g.unresolved().totalSpecimens());
    }

    // ------------------------------------------------------------------------------------------------ B3

    public void testAGenusKnownOnlyFromAnUnidentifiableNameIsOutOfGeneraAndOfValidAndCuratedAndUnderAllSpecimenNames() throws Exception {
        int genera = storedGenera();
        int valid = list(Rank.GENUS, StatusSet.LIST_VALID).size(), curated = list(Rank.GENUS, StatusSet.LIST_VETTED).size(),
            all = list(Rank.GENUS, StatusSet.LIST_ALL).size();
        assertTrue("the fixture's Madagascar has genera: " + genera, genera >= 2);
        assertEquals("the Genera number is the default (Curated) list", curated, genera);

        addCarebara("unidentifiable");
        exec("update place_view_total_state set counted = counted - interval 1 hour, checked = checked - interval 1 hour");
        assertFalse("Valid genus list: Carebara is left out", names(Rank.GENUS, StatusSet.LIST_VALID).contains(CAREBARA));
        assertEquals(valid, list(Rank.GENUS, StatusSet.LIST_VALID).size());
        assertFalse("Curated genus list: left out", names(Rank.GENUS, StatusSet.LIST_VETTED).contains(CAREBARA));
        assertEquals(curated, list(Rank.GENUS, StatusSet.LIST_VETTED).size());
        assertTrue("All specimen names, genus list: Carebara is there", names(Rank.GENUS, StatusSet.LIST_ALL).contains(CAREBARA));
        assertEquals(all + 1, list(Rank.GENUS, StatusSet.LIST_ALL).size());
        assertTrue("All specimen names, species list: its name is there", names(Rank.SPECIES, StatusSet.LIST_ALL).contains(CAREBARA_UU));
        assertEquals("the place page's Genera number: Carebara is not counted", genera, storedGenera());
    }

    // ------------------------------------------------------------------------------------ 23 Dec 2026, 15:45

    public void testAGenusKnownOnlyFromAnUnrecognizedNameIsOutOfGeneraAndOfValidAndCuratedAndUnderAllSpecimenNames() throws Exception {
        int genera = storedGenera();
        int valid = list(Rank.GENUS, StatusSet.LIST_VALID).size(), curated = list(Rank.GENUS, StatusSet.LIST_VETTED).size(),
            all = list(Rank.GENUS, StatusSet.LIST_ALL).size();
        addCarebara("unrecognized");
        exec("update place_view_total_state set counted = counted - interval 1 hour, checked = checked - interval 1 hour");
        assertFalse("Valid genus list: Carebara is left out", names(Rank.GENUS, StatusSet.LIST_VALID).contains(CAREBARA));
        assertEquals(valid, list(Rank.GENUS, StatusSet.LIST_VALID).size());
        assertFalse("Curated genus list: left out", names(Rank.GENUS, StatusSet.LIST_VETTED).contains(CAREBARA));
        assertEquals(curated, list(Rank.GENUS, StatusSet.LIST_VETTED).size());
        assertTrue("All specimen names, genus list: Carebara is there", names(Rank.GENUS, StatusSet.LIST_ALL).contains(CAREBARA));
        assertEquals(all + 1, list(Rank.GENUS, StatusSet.LIST_ALL).size());
        assertTrue("All specimen names, species list: its name is there", names(Rank.SPECIES, StatusSet.LIST_ALL).contains(CAREBARA_UU));
        assertEquals("the place page's Genera number: Carebara is not counted", genera, storedGenera());
    }

    /** 1: "stays on the lists if the place also has a valid species ... of it from any source": here from the literature. */
    public void testTheGenusStaysWithAValidSpeciesFromAnySource() throws Exception {
        int genera = storedGenera();
        addCarebara("unrecognized");
        carebaraName("vv", "valid", 0, "literature");
        nextDay();
        assertTrue("Valid genus list", names(Rank.GENUS, StatusSet.LIST_VALID).contains(CAREBARA));
        assertTrue("Curated genus list", names(Rank.GENUS, StatusSet.LIST_VETTED).contains(CAREBARA));
        assertEquals("Genera: Carebara is counted", genera + 1, storedGenera());
        assertEquals("the Genera number is the list it opens", list(Rank.GENUS, StatusSet.LIST_VETTED).size(), storedGenera());
    }

    /** 1: "... or a curated morphospecies of it": a morphospecies collected here that a curator has on a list. */
    public void testTheGenusStaysWithACuratedMorphospecies() throws Exception {
        int genera = storedGenera();
        addCarebara("unrecognized");
        carebaraName("mg01", "morphotaxon", 1, null);
        exec("insert into geolocale_taxon (geolocale_id, taxon_name, source) values (40, '" + CAREBARA + " mg01', 'speciesListTool')");
        nextDay();
        assertTrue("Curated species list: the curated morphospecies", names(Rank.SPECIES, StatusSet.LIST_VETTED).contains(CAREBARA + " mg01"));
        assertTrue("Curated genus list", names(Rank.GENUS, StatusSet.LIST_VETTED).contains(CAREBARA));
        assertTrue("Valid genus list (as any genus known from morphospecies)", names(Rank.GENUS, StatusSet.LIST_VALID).contains(CAREBARA));
        assertEquals("Genera: Carebara is counted", genera + 1, storedGenera());
    }

    /** 3: "It comes back by itself at the next daily update when the name is corrected or AntCat adds it." Nothing is stored against it. */
    public void testTheGenusComesBackAtTheNextDailyUpdateWhenTheNameIsValid() throws Exception {
        int genera = storedGenera();
        addCarebara("unrecognized");
        nextDay();
        assertEquals("out of Genera", genera, storedGenera());
        // AntCat adds the name: the taxon row and its specimens are valid after the daily update's AntCat import
        exec("update taxon set status = 'valid' where taxon_name = '" + CAREBARA_UU + "'");
        exec("update specimen set status = 'valid' where taxon_name = '" + CAREBARA_UU + "'");
        nextDay();
        assertEquals("back in Genera", genera + 1, storedGenera());
        assertTrue(names(Rank.GENUS, StatusSet.LIST_VALID).contains(CAREBARA));
        assertTrue(names(Rank.GENUS, StatusSet.LIST_VETTED).contains(CAREBARA));
        assertTrue(names(Rank.SPECIES, StatusSet.LIST_VALID).contains(CAREBARA_UU));
    }

    /** 4: "The same rule on every kind of list: places, bioregions, museums and projects. The Genera number always equals the list it opens." */
    public void testTheSameRuleOnEveryKindOfListAndGeneraEqualsTheListItOpens() throws Exception {
        java.util.Map<String, Integer> before = new java.util.HashMap<>();
        for (Overview place : everyKind()) before.put(place.getName(), storedGenera(place));
        for (String status : new String[] {"unrecognized", "unidentifiable"}) {
            exec("delete from specimen where taxon_name = '" + CAREBARA_UU + "'");
            for (String t : new String[] {"geolocale_taxon", "museum_taxon", "bioregion_taxon", "proj_taxon", "taxon"}) {
                exec("delete from " + t + " where taxon_name in ('" + CAREBARA + "', '" + CAREBARA_UU + "')");
            }
            addCarebaraEverywhere(status);
            nextDay();
            for (Overview place : everyKind()) {
                String what = place.getClass().getSimpleName() + " " + place.getName() + ", Carebara known only from an " + status + " name: ";
                assertFalse(what + "Valid genus list", names(place, Rank.GENUS, StatusSet.LIST_VALID).contains(CAREBARA));
                assertFalse(what + "Curated genus list", names(place, Rank.GENUS, StatusSet.LIST_VETTED).contains(CAREBARA));
                assertTrue(what + "All specimen names, genus list", names(place, Rank.GENUS, StatusSet.LIST_ALL).contains(CAREBARA));
                assertTrue(what + "All specimen names, species list", names(place, Rank.SPECIES, StatusSet.LIST_ALL).contains(CAREBARA_UU));
                int stored = storedGenera(place);
                assertEquals(what + "Genera", before.get(place.getName()).intValue(), stored);
                assertEquals(what + "the Genera number equals the list it opens", list(place, Rank.GENUS, StatusSet.LIST_VETTED).size(), stored);
            }
        }
    }

    /**
     * The same when the genus row of the list is not from specimens but made for an entry of such a name (source
     * "proxy..."): a curator's list entry of a name AntCat does not know, an AntCat entry of an unidentifiable name. A
     * genus entry of its own (the literature records the genus here) stays, as since 2 November.
     */
    public void testAGenusRowMadeForAnEntryOfSuchANameIsOutAndAGenusEntryOfItsOwnStays() throws Exception {
        int genera = storedGenera();
        exec("insert into taxon (taxon_name, taxarank, status, parent_taxon_name, family, subfamily, genus, species) values"
            + " ('" + CAREBARA + "', 'genus', 'valid', '" + MYRM + "', 'formicidae', '" + MYRM + "', 'carebara', null)");
        exec("insert into geolocale_taxon (geolocale_id, taxon_name, source) values (" + MADAGASCAR + ", '" + CAREBARA + "', 'proxyspeciesListTool')");
        carebaraName("uu", "unrecognized", 0, "speciesListTool");
        nextDay();
        assertFalse("Valid: out", names(Rank.GENUS, StatusSet.LIST_VALID).contains(CAREBARA));
        assertFalse("Curated: out", names(Rank.GENUS, StatusSet.LIST_VETTED).contains(CAREBARA));
        assertTrue("All specimen names", names(Rank.GENUS, StatusSet.LIST_ALL).contains(CAREBARA));
        assertEquals(genera, storedGenera());

        exec("update geolocale_taxon set source = 'proxyantcat' where geolocale_id = " + MADAGASCAR + " and taxon_name = '" + CAREBARA + "'");
        exec("update geolocale_taxon set source = 'antcat' where geolocale_id = " + MADAGASCAR + " and taxon_name = '" + CAREBARA_UU + "'");
        exec("update taxon set status = 'unidentifiable' where taxon_name = '" + CAREBARA_UU + "'");
        nextDay();
        assertFalse("an AntCat entry of an unidentifiable name: out of Curated", names(Rank.GENUS, StatusSet.LIST_VETTED).contains(CAREBARA));
        assertEquals(genera, storedGenera());

        // unchanged (2 November): the genus is on the list by an entry of its own
        exec("update geolocale_taxon set source = 'literature' where geolocale_id = " + MADAGASCAR + " and taxon_name = '" + CAREBARA + "'");
        nextDay();
        assertTrue("a genus entry from the literature stays", names(Rank.GENUS, StatusSet.LIST_VETTED).contains(CAREBARA));
        assertEquals(genera + 1, storedGenera());
    }

    /**
     * 7, reported and not changed: a genus known in a place only from morphospecies that are not curated is in Genera
     * and on the Valid and Curated genus lists, with no species there and its specimens under Not curated (the rule of
     * 2 November: Acropyga in Mozambique).
     */
    public void testAGenusKnownOnlyFromMorphospeciesThatAreNotCuratedIsInGeneraValidAndCuratedToday() throws Exception {
        int genera = storedGenera();
        exec("insert into taxon (taxon_name, taxarank, status, parent_taxon_name, family, subfamily, genus, species) values"
            + " ('" + CAREBARA + "', 'genus', 'valid', '" + MYRM + "', 'formicidae', '" + MYRM + "', 'carebara', null)");
        exec("insert into geolocale_taxon (geolocale_id, taxon_name, source) values (" + MADAGASCAR + ", '" + CAREBARA + "', 'specimen')");
        carebaraName("mg02", "morphotaxon", 2, null);
        nextDay();
        assertTrue("Valid genus list", names(Rank.GENUS, StatusSet.LIST_VALID).contains(CAREBARA));
        assertTrue("Curated genus list", names(Rank.GENUS, StatusSet.LIST_VETTED).contains(CAREBARA));
        assertFalse("its morphospecies is not on the Curated species list", names(Rank.SPECIES, StatusSet.LIST_VETTED).contains(CAREBARA + " mg02"));
        assertEquals("Genera counts it", genera + 1, storedGenera());
    }

    /**
     * 6: "the genus list's All specimen names header counts genera only, then says what else is listed. A placeholder
     * such as "(myrmicinae)" never counts as a genus." Its genera are the Curated list, which is the Genera number; the
     * parts add up to the rows shown, on every kind of list.
     */
    public void testAllSpecimenNamesGenusHeaderCountsGeneraOnlyAndItsPartsAddUpToTheRows() throws Exception {
        PlaceNameGroups.GenusTally plain = genusHeader(madagascar());
        assertEquals("the fixture's Madagascar lists genera only: " + plain.text(), list(Rank.GENUS, StatusSet.LIST_ALL).size(), plain.genera);
        assertEquals("2 genera", plain.text());

        addCarebaraEverywhere("unrecognized");
        // specimens identified only to subfamily: the placeholder genus row "(myrmicinae)" and its "(indet)" name
        exec("insert into taxon (taxon_name, taxarank, status, parent_taxon_name, family, subfamily, genus, species) values"
            + " ('myrmicinae(myrmicinae)', 'genus', 'indetermined', '" + MYRM + "', 'formicidae', '" + MYRM + "', '(myrmicinae)', null)");
        exec("insert into geolocale_taxon (geolocale_id, taxon_name, source) values (" + MADAGASCAR + ", 'myrmicinae(myrmicinae)', 'specimen')");
        onTheOtherLists("myrmicinae(myrmicinae)");
        name("myrmicinae(myrmicinae) (indet)", "indetermined", "myrmicinae(myrmicinae)", "formicidae", MYRM, "(myrmicinae)", "(indet)");
        specimens("sub", 2, "myrmicinae(myrmicinae) (indet)", "indetermined", "formicidae", MYRM, "(myrmicinae)", "(indet)");
        onTheOtherLists("myrmicinae(myrmicinae) (indet)");
        nextDay();

        for (Overview place : everyKind()) {
            String what = place.getClass().getSimpleName() + " " + place.getName() + ": ";
            List<Taxon> rows = list(place, Rank.GENUS, StatusSet.LIST_ALL);
            List<String> listed = names(place, Rank.GENUS, StatusSet.LIST_ALL);
            PlaceNameGroups.GenusTally t = genusHeader(place);
            assertTrue(what + "Carebara is listed: " + listed, listed.contains(CAREBARA));
            assertEquals(what + "the parts add up to the rows shown: " + t.text() + " of " + listed, rows.size(), t.total());
            assertEquals(what + t.text(), rows.size(), t.genera + t.knownOnly + t.higherOnly + t.unresolved + t.notCurated + t.other);
            int stored = storedGenera(place);
            assertEquals(what + "its genera are the Curated list", list(place, Rank.GENUS, StatusSet.LIST_VETTED).size(), t.genera);
            assertEquals(what + "and the place page's Genera number", stored, t.genera);
            assertEquals(what + "Carebara, known only from an unrecognized name", 1, t.knownOnly);
            assertEquals(what + t.text(), listed.contains("myrmicinae(myrmicinae)") ? 1 : 0, t.higherOnly);
        }
        PlaceNameGroups.GenusTally t = genusHeader(madagascar());
        assertEquals("the placeholder \"(myrmicinae)\" is listed and never a genus", 1, t.higherOnly);
        assertEquals("2 genera \u00b7 1 genus known only from names not identified to species or not recognized"
            + " \u00b7 1 name identified only to subfamily or family", t.text());
        String html = t.html();
        assertTrue(html, html.contains("id=\"all-genera-genera\" data-n=\"2\""));
        assertTrue(html, html.contains("id=\"all-genera-known-only\" data-n=\"1\""));
        assertTrue(html, html.contains("id=\"all-genera-higher\" data-n=\"1\""));
    }
}
