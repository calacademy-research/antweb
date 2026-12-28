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
    private List<Taxon> list(String rank, String choice) throws Exception {
        Overview place = madagascar();
        TaxaPage page = new TaxaPage();
        if ((Rank.GENUS.equals(rank) && ListView.readsPlaceSpecimens(place)) || (Rank.SPECIES.equals(rank) && ListView.addsSpecimenNames(place))) {
            page.loadCollected(connection, place, rank);
        }
        page.fetchChildren(connection, place, rank, false, true, false, true, null, StatusSet.listStatusSet(choice, place.getName()));
        if (Rank.GENUS.equals(rank)) page.findGenusRows(connection, place, choice);
        return page.getChildren() == null ? new ArrayList<Taxon>() : page.getChildren();
    }

    private List<String> names(String rank, String choice) throws Exception {
        List<String> out = new ArrayList<>();
        for (Taxon t : list(rank, choice)) out.add(t.getTaxonName());
        return out;
    }

    private int storedGenera() throws Exception {
        new PlaceGenusCurationDb(connection).fillAll();
        new PlaceViewTotalDb(connection).fill(Arrays.<Overview>asList(madagascar()), true);
        try (PreparedStatement s = connection.prepareStatement("select n from place_view_total where list_type = 'geolocale' and list_key = ? and taxarank = 'genus'")) {
            s.setString(1, "" + MADAGASCAR);
            try (ResultSet r = s.executeQuery()) {
                return r.next() ? r.getInt(1) : -1;
            }
        }
    }

    // ------------------------------------------------------------------------------------------------ B2

    private static String taxaOf(PlaceNameGroups.Tally t) {
        return org.calacademy.antweb.util.TaxonWords.taxa(t.species - t.subspecies - t.morphospecies, t.subspecies, t.morphospecies);
    }

    public void testAllSpecimenNamesHeaderCountsSpeciesAndItsPartsAddUpToTheRows() throws Exception {
        List<Taxon> before = list(Rank.SPECIES, StatusSet.LIST_ALL);
        PlaceNameGroups.Tally plain = PlaceNameGroups.tally(before);
        assertEquals("the fixture's Madagascar lists species only: " + plain.text(), before.size(), plain.species);
        assertEquals(taxaOf(plain), plain.text());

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
        assertEquals(taxaOf(t) + " \u00b7 specimens identified only to genus \u00b7 3 unidentifiable or unrecognized names", t.text());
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
}
