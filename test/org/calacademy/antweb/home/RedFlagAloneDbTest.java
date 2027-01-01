package test.org.calacademy.antweb.home;

import java.lang.reflect.Field;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;

import junit.framework.TestCase;

import org.calacademy.antweb.geolocale.Country;
import org.calacademy.antweb.home.BioregionTaxonDb;
import org.calacademy.antweb.home.GeolocaleTaxonDb;
import org.calacademy.antweb.home.MuseumDb;
import org.calacademy.antweb.util.GeolocaleMgr;

import test.org.calacademy.antweb.util.NumbersTestDb;

import static test.org.calacademy.antweb.util.NumbersTestDb.*;

/**
 * A red-flagged specimen neither puts a taxon on the list of a place nor takes it off (Brian Fisher, 30 Dec 2026, D-754):
 * "A red-flagged specimen should not establish an occurrence. Equally, it should not invalidate independent evidence of
 * occurrence." Run on the daily update's own rebuild of the country lists (GeolocaleTaxonDb.
 * generateGeolocaleTaxaFromSpecimens), and on the statements that fill the bioregion and museum lists, against the
 * NumbersTestDb database. The names a page adds from specimens: PlaceTaxonNotesDbTest.
 */
public class RedFlagAloneDbTest extends TestCase {

    private static final String RED_ONLY = "myrmicinaepheidole redonly";
    private static final String RED_AND_GOOD = "myrmicinaepheidole redgood";
    private static final String RED_AND_CURATOR = "myrmicinaepheidole redcurator";
    private static final String RED_AND_ANTCAT = "myrmicinaepheidole redantcat";

    private Connection connection;
    private Object placesBefore;

    @Override
    protected void setUp() throws Exception {
        connection = connect();
        fill(connection);
        exec("alter table geolocale_taxon add column insert_method varchar(40), add column rev int default 0");   // as on the servers
        for (String name : new String[] {RED_ONLY, RED_AND_GOOD, RED_AND_CURATOR, RED_AND_ANTCAT}) {
            String species = name.substring(name.indexOf(' ') + 1);
            exec("insert into taxon (taxon_name, taxarank, status, parent_taxon_name, family, subfamily, genus, species) values ('" + name
                + "', 'species', 'valid', '" + PHEIDOLE + "', 'formicidae', '" + MYRM + "', 'pheidole', '" + species + "')");
            specimen(species + "r", name, "red");
        }
        specimen("redgoodg", RED_AND_GOOD, null);
        exec("insert into geolocale_taxon (geolocale_id, taxon_name, source) values (" + MADAGASCAR + ", '" + RED_AND_CURATOR + "', 'curator'),"
            + " (" + MADAGASCAR + ", '" + RED_AND_ANTCAT + "', 'antcat')");
        placesBefore = countryNames().get(null);
        Country madagascar = new Country();
        madagascar.setId(MADAGASCAR);
        madagascar.setName("Madagascar");
        madagascar.setGeorank("country");
        madagascar.setIsValid(true);
        Map<String, Country> places = new HashMap<>();
        places.put("Madagascar", madagascar);
        countryNames().set(null, places);
    }

    @Override
    protected void tearDown() throws Exception {
        countryNames().set(null, placesBefore);
        if (connection != null) connection.close();
    }

    /** The countries GeolocaleMgr keeps in memory, by name: here Madagascar alone. */
    private static Field countryNames() throws Exception {
        Field f = GeolocaleMgr.class.getDeclaredField("countryNameMap");
        f.setAccessible(true);
        return f;
    }

    private void exec(String sql) throws Exception { NumbersTestDb.exec(connection, sql); }

    private void specimen(String code, String name, String flag) throws Exception {
        exec("insert into specimen (code, taxon_name, status, country, bioregion, museum, family, subfamily, genus, species, flag) values ('"
            + code + "', '" + name + "', 'valid', 'Madagascar', 'Malagasy', 'CASC', 'formicidae', '" + MYRM + "', 'pheidole', '"
            + name.substring(name.indexOf(' ') + 1) + "', " + (flag == null ? "null" : "'" + flag + "'") + ")");
    }

    /** name -> source, the test's own names on Madagascar's list. */
    private Map<String, String> list() throws Exception {
        return names("select taxon_name, source from geolocale_taxon where geolocale_id = " + MADAGASCAR + " and taxon_name like 'myrmicinaepheidole red%'");
    }

    private Map<String, String> names(String sql) throws Exception {
        Map<String, String> m = new TreeMap<>();
        try (Statement s = connection.createStatement(); ResultSet r = s.executeQuery(sql)) {
            while (r.next()) if (r.getString(1).startsWith("myrmicinaepheidole red")) m.put(r.getString(1), r.getString(2));
        }
        return m;
    }

    public void testTheCountryListAfterTheDailyRebuild() throws Exception {
        new GeolocaleTaxonDb(connection).generateGeolocaleTaxaFromSpecimens();
        Map<String, String> list = list();
        assertFalse("only a red-flagged specimen: not on the list " + list, list.containsKey(RED_ONLY));
        assertEquals("a red-flagged and an eligible specimen: on the list", "specimen", list.get(RED_AND_GOOD));
        assertEquals("a curator's entry stands beside a red-flagged specimen", "curator", list.get(RED_AND_CURATOR));
        assertEquals("a record from AntCat stands beside a red-flagged specimen", "antcat", list.get(RED_AND_ANTCAT));
        assertEquals(list.toString(), 3, list.size());
    }

    public void testAFlagSetLaterTakesTheNameOffAndRemovedPutsItBack() throws Exception {
        GeolocaleTaxonDb db = new GeolocaleTaxonDb(connection);
        db.generateGeolocaleTaxaFromSpecimens();
        exec("update specimen set flag = 'red' where code = 'redgoodg'");
        db.generateGeolocaleTaxaFromSpecimens();
        assertFalse("its last eligible specimen was flagged", list().containsKey(RED_AND_GOOD));
        assertEquals("the curator's entry stays", "curator", list().get(RED_AND_CURATOR));
        exec("update specimen set flag = null where code = 'redonlyr'");
        db.generateGeolocaleTaxaFromSpecimens();
        assertEquals("the flag was taken off", "specimen", list().get(RED_ONLY));
    }

    public void testBioregionAndMuseumLists() throws Exception {
        for (String sql : new String[] {BioregionTaxonDb.speciesFromSpecimenSql("Malagasy"), MuseumDb.speciesFromSpecimenSql("CASC")}) {
            Map<String, String> names = names(sql);
            assertEquals(sql, "[" + RED_AND_GOOD + "]", names.keySet().toString());
            assertEquals("its eligible specimen alone is counted", "1", names.get(RED_AND_GOOD));
        }
    }
}
