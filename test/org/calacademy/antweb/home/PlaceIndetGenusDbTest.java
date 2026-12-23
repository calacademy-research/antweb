package test.org.calacademy.antweb.home;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.Arrays;

import junit.framework.TestCase;

import org.calacademy.antweb.Overview;
import org.calacademy.antweb.Rank;
import org.calacademy.antweb.StatusSet;
import org.calacademy.antweb.geolocale.Country;
import org.calacademy.antweb.home.PlaceGenusCurationDb;
import org.calacademy.antweb.home.PlaceViewTotalDb;

import test.org.calacademy.antweb.util.NumbersTestDb;

import static test.org.calacademy.antweb.util.NumbersTestDb.*;

/**
 * The ONE exception to the general rule of taxonomic counts (Brian Fisher, 23 Dec 2026; his rule of 4 November
 * stays): "a genus known in a place only from "(indet)" specimens is left out of the place page's Genera number and
 * out of the Valid and Curated genus lists. It appears under All specimen names. Reason: the default place list is
 * the trusted one, and the number must equal the list it opens. Search results follow the general rule."
 *
 * The fixture: the numbers fixture's Madagascar (genera Pheidole and Hypoponera, with species), and Carebara, known
 * there from one specimen "Carebara (indet)" only; its genus row and its "(indet)" row are on Madagascar's list from
 * specimens, as the daily update writes them. The lists are built by the list page's own code and the Genera number
 * is the one the place page shows (place_view_total, PlaceViewTotalDb). No code is changed by this test: it says
 * what the place pages do today.
 */
public class PlaceIndetGenusDbTest extends TestCase {

    static final String CAREBARA = "myrmicinaecarebara";
    static final String INDET = "myrmicinaecarebara (indet)";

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

    private int genera(String view) throws Exception {
        return new PlaceViewTotalDb(connection).listRows(madagascar(), Rank.GENUS, view);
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

    /** Carebara in Madagascar, from one "(indet)" specimen only: its rows on the list as from specimens. */
    private void addCarebaraIndet() throws Exception {
        exec("insert into taxon (taxon_name, taxarank, status, parent_taxon_name, family, subfamily, genus, species) values"
            + " ('" + CAREBARA + "', 'genus', 'valid', '" + MYRM + "', 'formicidae', '" + MYRM + "', 'carebara', null),"
            + " ('" + INDET + "', 'species', 'indetermined', '" + CAREBARA + "', 'formicidae', '" + MYRM + "', 'carebara', '(indet)')");
        exec("insert into specimen (code, taxon_name, status, country, museum, bioregion, family, subfamily, genus, species) values"
            + " ('carebara1', '" + INDET + "', 'indetermined', 'Madagascar', 'CASC', 'Malagasy', 'formicidae', '" + MYRM + "', 'carebara', '(indet)')");
        exec("insert into geolocale_taxon (geolocale_id, taxon_name, source) values (" + MADAGASCAR + ", '" + CAREBARA + "', 'specimen'),"
            + " (" + MADAGASCAR + ", '" + INDET + "', 'specimen')");
    }

    public void testAGenusKnownOnlyFromIndetIsOutOfGeneraAndOfValidAndCuratedAndUnderAllSpecimenNames() throws Exception {
        int genera = storedGenera();
        int valid = genera(StatusSet.LIST_VALID), curated = genera(StatusSet.LIST_VETTED), all = genera(StatusSet.LIST_ALL);
        assertTrue("the fixture's Madagascar has genera: " + genera, genera >= 2);
        assertEquals("the Genera number is the default (Curated) list", curated, genera);

        addCarebaraIndet();
        exec("update place_view_total_state set counted = counted - interval 1 hour, checked = checked - interval 1 hour");
        assertEquals("Valid genus list: Carebara, known only from \"(indet)\", is left out", valid, genera(StatusSet.LIST_VALID));
        assertEquals("Curated genus list: left out", curated, genera(StatusSet.LIST_VETTED));
        assertEquals("All specimen names: Carebara is there", all + 1, genera(StatusSet.LIST_ALL));
        assertEquals("the place page's Genera number: Carebara is not counted", genera, storedGenera());
    }

    /** The same genus with a morphospecies collected there is a genus of the place (the rule, not the exception). */
    public void testTheSameGenusWithAMorphospeciesIsCounted() throws Exception {
        int genera = storedGenera();
        addCarebaraIndet();
        exec("insert into taxon (taxon_name, taxarank, status, parent_taxon_name, family, subfamily, genus, species) values"
            + " ('myrmicinaecarebara mg01', 'species', 'morphotaxon', '" + CAREBARA + "', 'formicidae', '" + MYRM + "', 'carebara', 'mg01')");
        exec("insert into specimen (code, taxon_name, status, country, museum, bioregion, family, subfamily, genus, species) values"
            + " ('carebara2', 'myrmicinaecarebara mg01', 'morphotaxon', 'Madagascar', 'CASC', 'Malagasy', 'formicidae', '" + MYRM + "', 'carebara', 'mg01')");
        exec("insert into geolocale_taxon (geolocale_id, taxon_name, source) values (" + MADAGASCAR + ", 'myrmicinaecarebara mg01', 'specimen')");
        exec("update place_view_total_state set counted = counted - interval 1 hour, checked = checked - interval 1 hour");
        assertEquals("Carebara, known from a morphospecies too, is a genus of the place", genera + 1, storedGenera());
    }
}
