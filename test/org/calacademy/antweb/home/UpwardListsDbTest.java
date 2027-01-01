package test.org.calacademy.antweb.home;

import java.lang.reflect.Field;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

import junit.framework.TestCase;

import org.apache.commons.collections4.map.MultiKeyMap;
import org.calacademy.antweb.Subfamily;
import org.calacademy.antweb.Taxon;
import org.calacademy.antweb.geolocale.Adm1;
import org.calacademy.antweb.geolocale.Country;
import org.calacademy.antweb.geolocale.Geolocale;
import org.calacademy.antweb.geolocale.Region;
import org.calacademy.antweb.geolocale.Subregion;
import org.calacademy.antweb.home.GeolocaleTaxonDb;
import org.calacademy.antweb.home.ProjTaxonDb;
import org.calacademy.antweb.util.AntwebMgr;
import org.calacademy.antweb.util.GeolocaleMgr;
import org.calacademy.antweb.util.TaxonMgr;

import test.org.calacademy.antweb.util.NumbersTestDb;

import static test.org.calacademy.antweb.util.NumbersTestDb.*;

/**
 * Inventories add up upward (Brian Fisher, 30 Dec 2026, D-749: "Geographic inventories continue to aggregate upwards";
 * "if curated for Madagascar is shuold show up as curated for Malagasy"): a specimen of a state puts its name on the
 * lists of the state, the country, the subregion and the region; a curator's entry for a country goes up to its
 * subregion and region; every name of a bioregion's list is on the AntWeb-wide (global) list. Run on the code of the
 * daily update and of the Species List Tool, against the NumbersTestDb database.
 * Since 31 Dec 2026 a curator's entry for a state goes up too, and a curator's entry is kept beside a specimen
 * (CuratorEntryKept, D-754).
 */
public class UpwardListsDbTest extends TestCase {

    private static final int AFRICA = 2;
    private static final int ANALAMANGA = 9902;   // a second state of Madagascar
    private static final String STATE = "myrmicinaepheidole upstate";        // valid, a specimen from Atsinanana
    private static final String MORPHO = "myrmicinaepheidole upmorpho";      // morphospecies, a curator's entry for Madagascar

    private Connection connection;
    private final Map<Field, Object> before = new LinkedHashMap<>();

    @Override
    protected void setUp() throws Exception {
        connection = connect();
        fill(connection);
        org.calacademy.antweb.home.CuratorEntryKept.ensureSchema(connection);
        exec("delete from geolocale_taxon_kept");   // the table outlives a test run
        exec("alter table geolocale_taxon add column insert_method varchar(40), add column rev int default 0");   // as on the servers
        exec("alter table taxon add column source varchar(64)");
        exec("insert into geolocale (id, name, georank, parent, is_valid, is_live) values (" + AFRICA + ", 'Africa', 'region', null, 1, 1)");
        taxon(STATE, "valid");
        taxon(MORPHO, "morphotaxon");
        exec("insert into specimen (code, taxon_name, status, country, adm1, bioregion, museum, family, subfamily, genus, species) values"
            + " ('upstate1', '" + STATE + "', 'valid', 'Madagascar', 'Atsinanana', 'Malagasy', 'CASC', 'formicidae', '" + MYRM + "', 'pheidole', 'upstate')");

        Region africa = place(new Region(), AFRICA, "Africa", "region", null);
        Subregion ocean = place(new Subregion(), INDIAN_OCEAN, "Indian Ocean", "subregion", "Africa");
        Country madagascar = place(new Country(), MADAGASCAR, "Madagascar", "country", "Indian Ocean");
        Adm1 state = place(new Adm1(), ATSINANANA, "Atsinanana", "adm1", "Madagascar");
        exec("insert into geolocale (id, name, georank, parent, is_valid, is_live) values (" + ANALAMANGA + ", 'Analamanga', 'adm1', 'Madagascar', 1, 1)");
        Adm1 state2 = place(new Adm1(), ANALAMANGA, "Analamanga", "adm1", "Madagascar");
        africa.setChildren(new ArrayList<>(List.of(ocean)));
        ArrayList<Region> regions = new ArrayList<>(List.of(africa));
        ArrayList<Geolocale> all = new ArrayList<>(List.of(africa, ocean, madagascar, state, state2));
        Map<String, Country> countries = new HashMap<>();
        countries.put("Madagascar", madagascar);
        MultiKeyMap<String, Adm1> adm1s = new MultiKeyMap<>();
        adm1s.put("Atsinanana", "Madagascar", state);
        adm1s.put("Analamanga", "Madagascar", state2);
        inMemory(GeolocaleMgr.class, "s_regions", regions);
        inMemory(GeolocaleMgr.class, "s_geolocales", all);
        inMemory(GeolocaleMgr.class, "countryNameMap", countries);
        inMemory(GeolocaleMgr.class, "adm1CountryMap", adm1s);
        inMemory(AntwebMgr.class, "s_isPopulated", true);
        ArrayList<Taxon> subfamilies = new ArrayList<>();
        for (String name : new String[] {MYRM, PON}) {
            Subfamily subfamily = new Subfamily();
            subfamily.setFamily(FAMILY);
            subfamily.setSubfamily(name);
            subfamily.setRank("subfamily");
            subfamilies.add(subfamily);
        }
        inMemory(TaxonMgr.class, "s_subfamilies", subfamilies);
    }

    @Override
    protected void tearDown() throws Exception {
        for (Map.Entry<Field, Object> e : before.entrySet()) e.getKey().set(null, e.getValue());
        if (connection != null) {
            // nothing of this class is left for the test classes that run after it
            for (String table : new String[] {"geolocale_taxon_kept", "list_removal_log"}) {
                try { exec("delete from " + table); } catch (Exception e) { /* not created in this run */ }
            }
            connection.close();
        }
    }

    private void inMemory(Class<?> owner, String field, Object value) throws Exception {
        Field f = owner.getDeclaredField(field);
        f.setAccessible(true);
        before.put(f, f.get(null));
        f.set(null, value);
    }

    private static <T extends Geolocale> T place(T g, int id, String name, String georank, String parent) {
        g.setId(id);
        g.setName(name);
        g.setGeorank(georank);
        g.setParent(parent);
        g.setIsValid(true);
        return g;
    }

    private void exec(String sql) throws Exception { NumbersTestDb.exec(connection, sql); }

    private void taxon(String name, String status) throws Exception {
        exec("insert into taxon (taxon_name, taxarank, status, parent_taxon_name, family, subfamily, genus, species) values ('" + name
            + "', 'species', '" + status + "', '" + PHEIDOLE + "', 'formicidae', '" + MYRM + "', 'pheidole', '" + name.substring(name.indexOf(' ') + 1) + "')");
    }

    private String source(int place, String name) throws Exception {
        try (Statement s = connection.createStatement(); ResultSet r = s.executeQuery("select source from geolocale_taxon where geolocale_id = "
                + place + " and taxon_name = '" + name + "'")) {
            return r.next() ? r.getString(1) : null;
        }
    }

    public void testASpecimenOfAStateIsOnEveryListAboveIt() throws Exception {
        new GeolocaleTaxonDb(connection).generateGeolocaleTaxaFromSpecimens();
        assertEquals("state", "specimen", source(ATSINANANA, STATE));
        assertEquals("country", "specimen", source(MADAGASCAR, STATE));
        assertEquals("subregion", "proxyspecimen", source(INDIAN_OCEAN, STATE));
        assertEquals("region", "proxyspecimen", source(AFRICA, STATE));
        assertNotNull("the genus goes up with it", source(AFRICA, PHEIDOLE));
    }

    public void testACuratorsEntryForACountryGoesUpAndStaysAfterTheDailyRebuild() throws Exception {
        GeolocaleTaxonDb db = new GeolocaleTaxonDb(connection);
        db.insert(GeolocaleMgr.getGeolocale(MADAGASCAR), MORPHO, "speciesListTool");   // as the Species List Tool saves it
        for (int day = 0; day < 2; day++) {
            assertEquals("country, day " + day, "speciesListTool", source(MADAGASCAR, MORPHO));
            assertEquals("subregion, day " + day, "proxyspeciesListTool", source(INDIAN_OCEAN, MORPHO));
            assertEquals("region, day " + day, "proxyspeciesListTool", source(AFRICA, MORPHO));
            assertNull("never down to a state, day " + day, source(ATSINANANA, MORPHO));
            db.generateGeolocaleTaxaFromSpecimens();
        }
    }

    /** D-749, Brian Fisher 31 Dec 2026: a curator's entry for a state reaches the country and the lists above it. */
    public void testACuratorsEntryForAStateGoesUp() throws Exception {
        GeolocaleTaxonDb db = new GeolocaleTaxonDb(connection);
        db.insert(GeolocaleMgr.getGeolocale(ATSINANANA), MORPHO, "speciesListTool");
        for (int day = 0; day < 2; day++) {
            assertEquals("state, day " + day, "speciesListTool", source(ATSINANANA, MORPHO));
            assertEquals("country, day " + day, "proxyspeciesListTool", source(MADAGASCAR, MORPHO));
            assertEquals("subregion, day " + day, "proxyspeciesListTool", source(INDIAN_OCEAN, MORPHO));
            assertEquals("region, day " + day, "proxyspeciesListTool", source(AFRICA, MORPHO));
            db.generateGeolocaleTaxaFromSpecimens();
        }
    }

    /** The entries made before 31 Dec 2026 stand on the state's list alone: the daily update passes them up. */
    public void testAnOlderEntryForAStateIsPassedUpByTheDailyUpdate() throws Exception {
        exec("insert into geolocale_taxon (geolocale_id, taxon_name, source) values (" + ATSINANANA + ", '" + MORPHO + "', 'curator')");
        assertNull("before", source(MADAGASCAR, MORPHO));
        new GeolocaleTaxonDb(connection).generateGeolocaleTaxaFromSpecimens();
        assertEquals("state", "curator", source(ATSINANANA, MORPHO));
        assertEquals("country", "proxycurator", source(MADAGASCAR, MORPHO));
        assertEquals("region", "proxycurator", source(AFRICA, MORPHO));
        // The rows it added are marked, so the undo of the change can take exactly them out; the curator's own row is not
        try (Statement s = connection.createStatement(); ResultSet r = s.executeQuery("select geolocale_id from geolocale_taxon where taxon_name = '"
                + MORPHO + "' and insert_method = '" + GeolocaleTaxonDb.STATE_ENTRY_UP + "' order by geolocale_id")) {
            TreeSet<Integer> marked = new TreeSet<>();
            while (r.next()) marked.add(r.getInt(1));
            assertEquals("marked rows", new TreeSet<>(List.of(AFRICA, INDIAN_OCEAN, MADAGASCAR)).toString(), marked.toString());
        }
    }

    /**
     * Brian Fisher, 31 Dec 2026: "removing a provincial entry removes the taxon from the country inventory only when no
     * other qualifying source remains". The sole source: gone from the country and above at the next daily update.
     */
    public void testRemovingTheOnlyStateEntryTakesTheNameOffTheCountry() throws Exception {
        GeolocaleTaxonDb db = new GeolocaleTaxonDb(connection);
        db.insert(GeolocaleMgr.getGeolocale(ATSINANANA), MORPHO, "speciesListTool");
        db.generateGeolocaleTaxaFromSpecimens();
        assertEquals("country, before", "proxyspeciesListTool", source(MADAGASCAR, MORPHO));
        db.delete(GeolocaleMgr.getGeolocale(ATSINANANA), MORPHO);   // the curator removes it from the state
        db.generateGeolocaleTaxaFromSpecimens();
        assertNull("state", source(ATSINANANA, MORPHO));
        assertNull("country", source(MADAGASCAR, MORPHO));
        assertNull("subregion", source(INDIAN_OCEAN, MORPHO));
        assertNull("region", source(AFRICA, MORPHO));
    }

    /** One of two states' entries removed: the name stays on the country, for the other state. */
    public void testRemovingOneOfTwoStateEntriesKeepsTheNameOnTheCountry() throws Exception {
        GeolocaleTaxonDb db = new GeolocaleTaxonDb(connection);
        db.insert(GeolocaleMgr.getGeolocale(ATSINANANA), MORPHO, "speciesListTool");
        db.insert(GeolocaleMgr.getGeolocale(ANALAMANGA), MORPHO, "curator");
        db.generateGeolocaleTaxaFromSpecimens();
        db.delete(GeolocaleMgr.getGeolocale(ATSINANANA), MORPHO);
        db.generateGeolocaleTaxaFromSpecimens();
        assertNull("the state it was removed from", source(ATSINANANA, MORPHO));
        assertEquals("the other state", "curator", source(ANALAMANGA, MORPHO));
        assertEquals("country", "proxycurator", source(MADAGASCAR, MORPHO));
        assertEquals("region", "proxycurator", source(AFRICA, MORPHO));
    }

    /** The country has an entry of its own beside the state's: removing the state's leaves the country's, and the rows above it. */
    public void testRemovingAStateEntryKeepsTheCountrysOwnEntry() throws Exception {
        GeolocaleTaxonDb db = new GeolocaleTaxonDb(connection);
        db.insert(GeolocaleMgr.getGeolocale(ATSINANANA), MORPHO, "speciesListTool");
        db.insert(GeolocaleMgr.getGeolocale(MADAGASCAR), MORPHO, "curator");   // entered for the country afterwards
        assertEquals("the country's own entry replaces the row passed up", "curator", source(MADAGASCAR, MORPHO));
        db.delete(GeolocaleMgr.getGeolocale(ATSINANANA), MORPHO);
        db.generateGeolocaleTaxaFromSpecimens();
        assertEquals("country", "curator", source(MADAGASCAR, MORPHO));
        // the rows above stay, for the country's entry (they keep the source they were made with)
        assertEquals("subregion", "proxyspeciesListTool", source(INDIAN_OCEAN, MORPHO));
        assertEquals("region", "proxyspeciesListTool", source(AFRICA, MORPHO));
    }

    /**
     * The genus row that came with a state's entry goes with it when nothing else of the genus is on the country's
     * list (the Genera number equals the list it opens), and the removal is recorded; a genus with another species
     * on the list stays.
     */
    public void testTheGenusRowGoesWithTheOnlyStateEntryAndTheRemovalIsRecorded() throws Exception {
        String genus = "myrmicinaeupgenus", species = "myrmicinaeupgenus up01";
        org.calacademy.antweb.home.ListRemovalLog.ensureSchema(connection);
        exec("delete from list_removal_log");   // the table outlives a test run
        exec("insert into taxon (taxon_name, taxarank, status, parent_taxon_name, family, subfamily, genus) values ('" + genus
            + "', 'genus', 'valid', '" + MYRM + "', 'formicidae', '" + MYRM + "', 'upgenus')");
        exec("insert into taxon (taxon_name, taxarank, status, parent_taxon_name, family, subfamily, genus, species) values ('" + species
            + "', 'species', 'morphotaxon', '" + genus + "', 'formicidae', '" + MYRM + "', 'upgenus', 'up01')");
        GeolocaleTaxonDb db = new GeolocaleTaxonDb(connection);
        db.insert(GeolocaleMgr.getGeolocale(ATSINANANA), species, "speciesListTool");
        db.insert(GeolocaleMgr.getGeolocale(ATSINANANA), MORPHO, "speciesListTool");
        db.generateGeolocaleTaxaFromSpecimens();
        assertNotNull("the genus came up with it", source(MADAGASCAR, genus));
        db.delete(GeolocaleMgr.getGeolocale(ATSINANANA), species);
        db.delete(GeolocaleMgr.getGeolocale(ATSINANANA), MORPHO);
        db.generateGeolocaleTaxaFromSpecimens();
        assertNull("species, country", source(MADAGASCAR, species));
        assertNull("genus, country", source(MADAGASCAR, genus));
        assertNull("genus, region", source(AFRICA, genus));
        assertNotNull("a genus with another species on the list stays", source(MADAGASCAR, PHEIDOLE));
        try (Statement st = connection.createStatement(); ResultSet r = st.executeQuery("select count(*) from list_removal_log where list_type = 'geolocale'"
                + " and list_key = '" + MADAGASCAR + "' and taxon_name in ('" + species + "', '" + genus + "', '" + MORPHO + "') and removed_by_job = '"
                + GeolocaleTaxonDb.JOB_STATE_ENTRY_GONE + "'")) {
            r.next();
            assertEquals("recorded removals on the country", 3, r.getInt(1));
        }
    }

    /**
     * A name that a specimen put on the list first is not a curator's entry, though the Species List Tool writes every
     * ticked name again at each save: the specimen gone (red-flagged), the name is gone (D-754).
     */
    public void testSavingAListDoesNotMakeASpecimensNameACuratorsEntry() throws Exception {
        GeolocaleTaxonDb db = new GeolocaleTaxonDb(connection);
        db.generateGeolocaleTaxaFromSpecimens();
        assertEquals("from the specimen", "specimen", source(MADAGASCAR, STATE));
        db.insert(GeolocaleMgr.getGeolocale(MADAGASCAR), STATE, "speciesListTool");   // as a save of the unchanged list does
        assertEquals("the row still says specimen", "specimen", source(MADAGASCAR, STATE));
        exec("delete from specimen where code = 'upstate1'");
        db.generateGeolocaleTaxaFromSpecimens();
        assertNull("the specimen is gone, and so is the name", source(MADAGASCAR, STATE));
    }

    /** The admin repair of the lists passes a state's entry up with the same mark as the daily update. */
    public void testTheParentageRepairMarksWhatItPassesUpFromAState() throws Exception {
        exec("insert into geolocale_taxon (geolocale_id, taxon_name, source) values (" + ATSINANANA + ", '" + MORPHO + "', 'curator')");
        GeolocaleTaxonDb db = new GeolocaleTaxonDb(connection);
        db.checkGeolocaleParentage(true);
        try (Statement st = connection.createStatement(); ResultSet r = st.executeQuery("select insert_method from geolocale_taxon where geolocale_id = "
                + MADAGASCAR + " and taxon_name = '" + MORPHO + "'")) {
            assertTrue("on the country", r.next());
            assertEquals(GeolocaleTaxonDb.STATE_ENTRY_UP, r.getString(1));
        }
    }

    /** A curator's genus row on a state's list is not passed up as an entry: only names are (the genus comes with its species). */
    public void testAGenusRowOfAStateIsNotPassedUpByItself() throws Exception {
        String genus = "myrmicinaeonlygenus";
        exec("insert into taxon (taxon_name, taxarank, status, parent_taxon_name, family, subfamily, genus) values ('" + genus
            + "', 'genus', 'valid', '" + MYRM + "', 'formicidae', '" + MYRM + "', 'onlygenus')");
        exec("insert into geolocale_taxon (geolocale_id, taxon_name, source) values (" + ATSINANANA + ", '" + genus + "', 'curator')");
        new GeolocaleTaxonDb(connection).generateGeolocaleTaxaFromSpecimens();
        assertNull("country", source(MADAGASCAR, genus));
    }

    /** A valid species with a specimen in the country: the state's entry removed, the specimen still lists it. */
    public void testRemovingAStateEntryKeepsANameWithASpecimenInTheCountry() throws Exception {
        GeolocaleTaxonDb db = new GeolocaleTaxonDb(connection);
        db.insert(GeolocaleMgr.getGeolocale(ANALAMANGA), STATE, "speciesListTool");   // its specimen is from Atsinanana
        db.generateGeolocaleTaxaFromSpecimens();
        db.delete(GeolocaleMgr.getGeolocale(ANALAMANGA), STATE);
        db.generateGeolocaleTaxaFromSpecimens();
        assertNull("the state it was removed from", source(ANALAMANGA, STATE));
        assertEquals("country", "specimen", source(MADAGASCAR, STATE));
    }

    /** A name in dispute on the country's list (a curator removed it there) is not passed up from a state. */
    public void testAStateEntryIsNotPassedUpOverARemovalOnTheCountry() throws Exception {
        exec("insert into geolocale_taxon (geolocale_id, taxon_name, source) values (" + ATSINANANA + ", '" + MORPHO + "', 'curator')");
        exec("insert into geolocale_taxon_dispute (geolocale_id, taxon_name, source) values (" + MADAGASCAR + ", '" + MORPHO + "', 'curator')");
        new GeolocaleTaxonDb(connection).generateGeolocaleTaxaFromSpecimens();
        assertNull("country", source(MADAGASCAR, MORPHO));
    }

    /**
     * D-754, Brian Fisher 31 Dec 2026: a curator's entry of a valid species is kept beside a specimen. While the
     * specimen is there the list says "specimen"; when the specimen goes, the curator's entry is still there; when
     * the curator removes the name, it is gone.
     */
    public void testACuratorsEntryOfAValidSpeciesOutlivesItsSpecimen() throws Exception {
        GeolocaleTaxonDb db = new GeolocaleTaxonDb(connection);
        db.insert(GeolocaleMgr.getGeolocale(MADAGASCAR), STATE, "speciesListTool");
        assertEquals("entered", "speciesListTool", source(MADAGASCAR, STATE));
        db.generateGeolocaleTaxaFromSpecimens();
        assertEquals("with a specimen, day 1", "specimen", source(MADAGASCAR, STATE));
        db.generateGeolocaleTaxaFromSpecimens();
        assertEquals("with a specimen, day 2", "specimen", source(MADAGASCAR, STATE));
        exec("delete from specimen where code = 'upstate1'");   // red-flagged, renamed or removed: no row from it
        db.generateGeolocaleTaxaFromSpecimens();
        assertEquals("the specimen is gone", "speciesListTool", source(MADAGASCAR, STATE));
        assertNull("the state had no curator's entry", source(ATSINANANA, STATE));
        db.generateGeolocaleTaxaFromSpecimens();
        assertEquals("the day after", "speciesListTool", source(MADAGASCAR, STATE));
        // A name that became a synonym is not put back under its old name (the list row follows the valid name)
        exec("delete from geolocale_taxon where geolocale_id = " + MADAGASCAR + " and taxon_name = '" + STATE + "'");
        exec("update taxon set current_valid_name = '" + MORPHO + "' where taxon_name = '" + STATE + "'");
        assertEquals("a synonym is not put back", 0, db.restoreKeptCuratorEntries());
        exec("update taxon set current_valid_name = null where taxon_name = '" + STATE + "'");
        db.generateGeolocaleTaxaFromSpecimens();
        assertEquals("a name of its own again", "speciesListTool", source(MADAGASCAR, STATE));
        db.delete(GeolocaleMgr.getGeolocale(MADAGASCAR), STATE);   // the curator removes the name
        db.generateGeolocaleTaxaFromSpecimens();
        assertNull("removed by the curator", source(MADAGASCAR, STATE));
    }

    /**
     * D-759: the kept entry of a name that becomes a synonym goes on under the valid name, as the row of the list does
     * (updateTaxonNames). The old name's specimen is gone, so without this the curator's entry would be lost.
     */
    public void testAKeptEntryFollowsANameThatBecomesASynonym() throws Exception {
        GeolocaleTaxonDb db = new GeolocaleTaxonDb(connection);
        db.insert(GeolocaleMgr.getGeolocale(MADAGASCAR), STATE, "speciesListTool");
        db.generateGeolocaleTaxaFromSpecimens();
        assertEquals("kept beside the specimen", "specimen", source(MADAGASCAR, STATE));
        assertEquals(STATE, kept(MADAGASCAR));
        exec("delete from specimen where code = 'upstate1'");
        exec("update taxon set status = 'synonym', current_valid_name = '" + MORPHO + "' where taxon_name = '" + STATE + "'");
        org.calacademy.antweb.home.TaxonSetDb.updateTaxonSetTaxonNames(connection);
        assertEquals("one kept entry, under the valid name", MORPHO, kept(MADAGASCAR));
        db.generateGeolocaleTaxaFromSpecimens();
        db.generateGeolocaleTaxaFromSpecimens();
        assertEquals("the curator's entry stands under the valid name", "speciesListTool", source(MADAGASCAR, MORPHO));
        assertNull("not under the old name", source(MADAGASCAR, STATE));
    }

    /** A valid name with a kept entry of its own keeps that one; a valid name AntWeb does not have moves nothing. */
    public void testAKeptEntryMovesOnlyToANameThatExistsAndOverwritesNone() throws Exception {
        exec("insert into geolocale_taxon_kept (geolocale_id, taxon_name, source) values (" + MADAGASCAR + ", '" + STATE + "', 'curator'), ("
            + MADAGASCAR + ", '" + MORPHO + "', 'speciesListTool'), (" + ATSINANANA + ", '" + STATE + "', 'curator')");
        exec("update taxon set status = 'synonym', current_valid_name = 'myrmicinaepheidole nowhere' where taxon_name = '" + STATE + "'");
        assertEquals("the valid name is not in AntWeb", 0, org.calacademy.antweb.home.CuratorEntryKept.followNames(connection));
        assertEquals(STATE, kept(ATSINANANA));
        exec("update taxon set current_valid_name = '" + MORPHO + "' where taxon_name = '" + STATE + "'");
        assertEquals(2, org.calacademy.antweb.home.CuratorEntryKept.followNames(connection));
        assertEquals(MORPHO, kept(MADAGASCAR));
        assertEquals(MORPHO, kept(ATSINANANA));
        try (Statement s = connection.createStatement(); ResultSet r = s.executeQuery("select source from geolocale_taxon_kept where geolocale_id = " + MADAGASCAR)) {
            assertTrue(r.next());
            assertEquals("its own entry stays as it was", "speciesListTool", r.getString(1));
        }
        assertEquals("nothing more to move", 0, org.calacademy.antweb.home.CuratorEntryKept.followNames(connection));
    }

    /** The names kept for a place, comma separated. */
    private String kept(int place) throws Exception {
        try (Statement s = connection.createStatement(); ResultSet r = s.executeQuery("select group_concat(taxon_name order by taxon_name) from geolocale_taxon_kept"
                + " where geolocale_id = " + place)) {
            return r.next() ? r.getString(1) : null;
        }
    }

    /**
     * D-758: a row above a province that comes back because of something else says what that is. The province's entry
     * is removed, AntCat gives the country: the lists above the country have the name from AntCat, not from a curator.
     */
    public void testARowKeptForAnotherSourceTakesThatSource() throws Exception {
        GeolocaleTaxonDb db = new GeolocaleTaxonDb(connection);
        db.insert(GeolocaleMgr.getGeolocale(ATSINANANA), MORPHO, "speciesListTool");
        assertEquals("proxyspeciesListTool", source(INDIAN_OCEAN, MORPHO));
        exec("update geolocale_taxon set source = 'antcat', insert_method = 'insertItem' where geolocale_id = " + MADAGASCAR + " and taxon_name = '" + MORPHO + "'");
        db.delete(GeolocaleMgr.getGeolocale(ATSINANANA), MORPHO);
        db.generateGeolocaleTaxaFromSpecimens();
        assertEquals("country", "antcat", source(MADAGASCAR, MORPHO));
        assertEquals("subregion", "proxyantcat", source(INDIAN_OCEAN, MORPHO));
        assertEquals("region", "proxyantcat", source(AFRICA, MORPHO));
        try (Statement s = connection.createStatement(); ResultSet r = s.executeQuery("select count(*) from geolocale_taxon where insert_method = 'stateEntryUp' and taxon_name = '" + MORPHO + "'")) {
            assertTrue(r.next());
            assertEquals("no row still says a province's entry put it there", 0, r.getInt(1));
        }
    }

    public void testEveryNameOfABioregionIsOnTheGlobalList() throws Exception {
        exec("insert into bioregion_taxon (bioregion_name, taxon_name) values ('Malagasy', '" + STATE + "'), ('Malagasy', '" + MORPHO + "')");
        new ProjTaxonDb(connection).rebuildAllAntwebList();
        TreeSet<String> missing = new TreeSet<>();
        int names = 0;
        try (Statement s = connection.createStatement(); ResultSet r = s.executeQuery("select b.taxon_name, p.taxon_name from bioregion_taxon b"
                + " left join proj_taxon p on p.project_name = 'allantwebants' and p.taxon_name = b.taxon_name")) {
            while (r.next()) {
                ++names;
                if (r.getString(2) == null) missing.add(r.getString(1));
            }
        }
        assertEquals("names of the bioregion looked at", 9, names);
        assertEquals("on the bioregion's list and not on the global one", "[]", missing.toString());
    }
}
