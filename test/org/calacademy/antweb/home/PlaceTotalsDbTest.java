package test.org.calacademy.antweb.home;

import java.lang.reflect.Method;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;

import junit.framework.TestCase;

import org.calacademy.antweb.Project;
import org.calacademy.antweb.Taxon;
import org.calacademy.antweb.geolocale.Bioregion;
import org.calacademy.antweb.home.BioregionDb;
import org.calacademy.antweb.home.GeolocaleDb;
import org.calacademy.antweb.home.ImageCountDb;
import org.calacademy.antweb.home.MuseumDb;
import org.calacademy.antweb.home.PlaceTotals;
import org.calacademy.antweb.home.ProjectDb;
import org.calacademy.antweb.home.StatisticsDb;
import org.calacademy.antweb.upload.SpecimenNameUpdate;
import org.calacademy.antweb.util.CountCheck;
import org.calacademy.antweb.util.TaxonMgr;
import org.calacademy.antweb.util.UtilDataAction;

import test.org.calacademy.antweb.util.NumbersTestDb;

import static test.org.calacademy.antweb.util.NumbersTestDb.*;

/**
 * The fixes of 2026-10-21 to the numbers the nightly run writes (docs/numbers.md), each against a database
 * (NumbersTestDb): the writers produce the numbers the count check's invariants (CountInvariants) expect.
 *
 *   place totals   Genera, Species (all places) and Subfamilies (museums, bioregions) counted from the list, not
 *                  summed from row counts; geolocale Valid species written by the nightly run (it never was)
 *   pies           Species per Subfamily adds up to Species; Specimens per Subfamily to Specimens (museums and
 *                  bioregions: their own specimens, not every specimen of the names on their list)
 *   endemic        the number = the flagged rows (the loop gave the first place one too many, the last one too few)
 *   museums        specimens belong to a museum when its code is a whole word of ownedBy (not a substring)
 *   taxon images   species added to their genus (a genus counted only specimens filed under the genus name)
 *   home page      specimens and species imaged: images of the ant, labels not counted; species by name
 *   Global         recounted after the nightly name update moved specimens
 *   AntCat list    worldants recounted in set 2, after the TaxonWorks upload and the name update of set 1 (2026-10-29)
 *   statsPage      "valid species + ssp." counts species and subspecies, not every rank
 *
 * Runs in CI against MySQL 8.4 (host "mysql"); ANTWEB_TEST_DB_URL overrides.
 */
public class PlaceTotalsDbTest extends TestCase {

    private Connection connection;

    @Override
    protected void setUp() throws Exception {
        connection = connect();
        fill(connection);
    }

    @Override
    protected void tearDown() throws Exception {
        if (connection != null) connection.close();
    }

    private void exec(String sql) throws Exception {
        NumbersTestDb.exec(connection, sql);
    }

    private long one(String sql) throws Exception {
        try (Statement s = connection.createStatement(); ResultSet r = s.executeQuery(sql)) {
            r.next();
            return r.getLong(1);
        }
    }

    private String text(String sql) throws Exception {
        try (Statement s = connection.createStatement(); ResultSet r = s.executeQuery(sql)) {
            r.next();
            return r.getString(1);
        }
    }

    /** The count check's invariants, every place, rules of 2026-10-21 counted. */
    private CountCheck.Result invariants() throws Exception {
        return new CountCheck(connection).run(new ArrayList<>(), new ArrayList<>(), 0, Timestamp.valueOf("2021-01-01 08:15:00"),
            true, true, true, null);
    }

    private static String list(CountCheck.Result r) {
        StringBuilder b = new StringBuilder();
        for (CountCheck.Mismatch m : r.mismatches) b.append("\n  ").append(m);
        return b.toString();
    }

    private static void callPrivate(Object target, String method, Class<?> type, Object arg) throws Exception {
        Method m = target.getClass().getDeclaredMethod(method, type);
        m.setAccessible(true);
        m.invoke(target, arg);
    }

    /** Clears the numbers the place's finish() writes; a stale genus row count that the old roll-up summed. */
    private void clearTotals() throws Exception {
        for (String t : new String[] {"geolocale", "project", "museum", "bioregion"}) {
            exec("update " + t + " set subfamily_count = 0, genus_count = 0, species_count = 0, valid_species_count = 0,"
                + " taxon_subfamily_dist_json = null, specimen_subfamily_dist_json = null");
        }
        exec("update geolocale_taxon set species_count = 9 where taxon_name = '" + PHEIDOLE + "'");
        exec("update museum_taxon set subfamily_count = 1 where taxon_name = '" + MYRM + "'");
    }

    public void testFinishWritesEveryTotalFromTheList() throws Exception {
        clearTotals();
        callPrivate(new GeolocaleDb(connection), "finish", int.class, MADAGASCAR);
        callPrivate(new GeolocaleDb(connection), "finish", int.class, INDIAN_OCEAN);
        Project p = new Project();
        p.setName("madants");
        callPrivate(new ProjectDb(connection), "finish", Project.class, p);
        p = new Project();
        p.setName("allantwebants");
        callPrivate(new ProjectDb(connection), "finish", Project.class, p);
        callPrivate(new MuseumDb(connection), "finish", String.class, "CASC");
        callPrivate(new MuseumDb(connection), "finish", String.class, "MCZC");
        Bioregion b = new Bioregion();
        b.setName("Malagasy");
        callPrivate(new BioregionDb(connection), "finish", Bioregion.class, b);
        // the stale row counts the old roll-up summed are still there; the place numbers are right anyway
        exec("update geolocale_taxon set species_count = 3 where taxon_name = '" + PHEIDOLE + "'");
        exec("update museum_taxon set subfamily_count = 0 where taxon_name = '" + MYRM + "'");

        assertEquals("Genera of Madagascar", 2, one("select genus_count from geolocale where id = " + MADAGASCAR));
        assertEquals("Species and subspecies of Madagascar", 4, one("select species_count from geolocale where id = " + MADAGASCAR));
        assertEquals("Valid species of Madagascar (was never written)", 3, one("select valid_species_count from geolocale where id = " + MADAGASCAR));
        assertEquals("Subfamilies of CASC (was a roll-up)", 1, one("select subfamily_count from museum where code = 'CASC'"));
        assertEquals(4, PlaceTotals.pieSum(text("select taxon_subfamily_dist_json from geolocale where id = " + MADAGASCAR)));
        assertEquals(5, PlaceTotals.pieSum(text("select specimen_subfamily_dist_json from geolocale where id = " + MADAGASCAR)));
        CountCheck.Result r = invariants();
        assertEquals(list(r), 0, r.mismatches.size());
    }

    public void testPiesOfMuseumsAndBioregionsCountTheirOwnSpecimens() throws Exception {
        // Another museum's specimen of pheidole a, outside the Malagasy bioregion: not in CASC's or Malagasy's pie.
        exec("insert into specimen (code, taxon_name, status, country, museum, bioregion, upload_id, family, subfamily) values"
            + " ('other1', '" + PA + "', 'valid', 'Kenya', 'NHMUK', 'Afrotropical', 1, 'formicidae', '" + MYRM + "')");
        PlaceTotals.writePies(connection, PlaceTotals.MUSEUM, "CASC");
        PlaceTotals.writePies(connection, PlaceTotals.BIOREGION, "Malagasy");
        assertEquals("CASC: its 4 specimens", 4, PlaceTotals.pieSum(text("select specimen_subfamily_dist_json from museum where code = 'CASC'")));
        assertEquals("Malagasy: its 3 specimens", 3, PlaceTotals.pieSum(text("select specimen_subfamily_dist_json from bioregion where name = 'Malagasy'")));
        // Species per Subfamily: species and subspecies rows only (the project and bioregion pies counted every rank)
        PlaceTotals.writePies(connection, PlaceTotals.PROJECT, "madants");
        assertEquals(4, PlaceTotals.pieSum(text("select taxon_subfamily_dist_json from project where project_name = 'madants'")));
        assertTrue(text("select taxon_subfamily_dist_json from project where project_name = 'madants'").contains("\"Myrmicinae\""));
    }

    /** 2026-10-21: specimen uploads rolled back with "Data too long for column 'specimen_subfamily_dist_json'". */
    public void testALongDistributionFitsItsColumnAndNeverStopsTheWork() throws Exception {
        PlaceTotals.clearColumnLengths();
        // CASC's list holds species of 60 subfamilies (and of names that are no subfamily): far more than 1000 characters of
        // JSON. Since 2026-10-28 the pie counts the specimens of the list's species rows (as the museum's Specimens).
        StringBuilder taxa = new StringBuilder();
        StringBuilder rows = new StringBuilder();
        for (int i = 1; i <= 60; i++) {
            String sf = "longsubfamilynumber" + i + "inae";
            taxa.append(i == 1 ? "" : ", ").append("('").append(sf).append("', 'subfamily', 'valid', 'formicidae', 'formicidae', '").append(sf).append("')");
            taxa.append(", ('").append(sf).append("genus sp").append(i).append("', 'species', 'valid', '").append(sf).append("genus', 'formicidae', '").append(sf).append("')");
            taxa.append(", ('notasubfamily").append(i).append("genus sp', 'species', 'valid', 'x', 'formicidae', 'notasubfamily").append(i).append("')");
            rows.append(i == 1 ? "" : ", ").append("('CASC', '").append(sf).append("genus sp").append(i).append("', ").append(i % 3 + 1).append(")");
            rows.append(", ('CASC', 'notasubfamily").append(i).append("genus sp', 1)");
        }
        exec("insert into taxon (taxon_name, taxarank, status, parent_taxon_name, family, subfamily) values " + taxa);
        exec("insert into museum_taxon (code, taxon_name, specimen_count) values " + rows);
        // Since 2026-12-24 (PlaceSpecimens: the place page equals the search) the chart counts the museum's own specimens
        // by their subfamily: the specimens of those rows.
        StringBuilder specimens = new StringBuilder();
        for (int i = 1; i <= 60; i++) {
            String sf = "longsubfamilynumber" + i + "inae";
            for (int n = 1; n <= i % 3 + 1; n++) specimens.append(specimens.length() == 0 ? "" : ", ").append("('long").append(i).append("_").append(n)
                .append("', '").append(sf).append("genus sp").append(i).append("', 'valid', 'CASC', 'formicidae', '").append(sf).append("')");
            specimens.append(", ('nosf").append(i).append("', 'notasubfamily").append(i).append("genus sp', 'valid', 'CASC', 'formicidae', 'notasubfamily").append(i).append("')");
        }
        exec("insert into specimen (code, taxon_name, status, museum, family, subfamily) values " + specimens);
        long total = one("select count(*) from specimen where museum = 'CASC' and family = 'formicidae' and (flag is null or flag != 'red')");
        PlaceTotals.writePies(connection, PlaceTotals.MUSEUM, "CASC");
        String json = text("select specimen_subfamily_dist_json from museum where code = 'CASC'");
        assertNotNull(json);
        assertTrue(json.length() + " characters", json.length() <= 1000);
        assertEquals("the slices still add up to Specimens", total, PlaceTotals.pieSum(json));
        assertTrue(json.contains("\"label\": \"Other\""));
        // geolocales: varchar(5000), the whole distribution fits (one Other slice for the names that are no subfamily)
        String all = org.calacademy.antweb.home.PlaceSpecimens.pieJson(connection, PlaceTotals.MUSEUM, "CASC");
        assertEquals(total, PlaceTotals.pieSum(all));
        assertEquals("60 subfamilies, myrmicinae, Other", 62, all.split("\"label\"").length - 1);

        // A chart that cannot be written (here: no such column) is logged; the work around it goes on.
        exec("alter table bioregion drop column specimen_subfamily_dist_json");
        PlaceTotals.clearColumnLengths();
        PlaceTotals.writePies(connection, PlaceTotals.BIOREGION, "Malagasy");
        Bioregion b = new Bioregion();
        b.setName("Malagasy");
        exec("update bioregion set valid_species_count = 0");
        callPrivate(new BioregionDb(connection), "finish", Bioregion.class, b);
        assertEquals(2, one("select valid_species_count from bioregion where name = 'Malagasy'"));
        PlaceTotals.clearColumnLengths();
    }

    /** Brian Fisher, 2026-10-21: specimens of other families stay in AntWeb but are not counted on place pages. */
    public void testOtherFamiliesAreNotCounted() throws Exception {
        exec("insert into taxon (taxon_name, taxarank, status, parent_taxon_name, family, subfamily) values"
            + " ('apidaeapis mellifera', 'species', 'valid', 'apidaeapis', 'apidae', 'apinae')");
        exec("insert into specimen (code, taxon_name, status, country, museum, bioregion, upload_id, family, subfamily) values"
            + " ('bee1', 'apidaeapis mellifera', 'valid', 'Madagascar', 'CASC', 'Malagasy', 1, 'apidae', 'apinae')");
        exec("insert into geolocale_taxon (geolocale_id, taxon_name, specimen_count, created) values (" + MADAGASCAR + ", 'apidaeapis mellifera', 1, '2020-01-01')");
        exec("insert into image (id, image_of_id, shot_type, upload_date) values (40, 'bee1', 'h', '2020-01-01')");
        exec("update specimen set image_count = 1 where code = 'bee1'");
        exec("update taxon set image_count = 1 where taxon_name = 'apidaeapis mellifera'");
        clearTotals();
        exec("update geolocale_taxon set species_count = 3 where taxon_name = '" + PHEIDOLE + "'");
        exec("update museum_taxon set subfamily_count = 0 where taxon_name = '" + MYRM + "'");
        exec("update geolocale set specimen_count = 0 where id = " + MADAGASCAR);
        GeolocaleDb g = new GeolocaleDb(connection);
        callPrivate(g, "finish", int.class, MADAGASCAR);
        callPrivate(g, "updateCountsFromSpecimenData", int.class, MADAGASCAR);
        callPrivate(new GeolocaleDb(connection), "finish", int.class, INDIAN_OCEAN);
        callPrivate(new MuseumDb(connection), "finish", String.class, "CASC");
        callPrivate(new MuseumDb(connection), "finish", String.class, "MCZC");
        for (String p : new String[] {"madants", "allantwebants"}) {
            Project pr = new Project();
            pr.setName(p);
            callPrivate(new ProjectDb(connection), "finish", Project.class, pr);
        }
        Bioregion b = new Bioregion();
        b.setName("Malagasy");
        callPrivate(new BioregionDb(connection), "finish", Bioregion.class, b);
        assertEquals("Madagascar: 5 ant specimens, the bee not counted", 5, one("select specimen_count from geolocale where id = " + MADAGASCAR));
        assertEquals(4, one("select species_count from geolocale where id = " + MADAGASCAR));
        assertEquals(2, one("select imaged_specimen_count from museum where code = 'CASC'"));
        assertEquals(4, PlaceTotals.pieSum(text("select specimen_subfamily_dist_json from museum where code = 'CASC'")));
        CountCheck.Result r = invariants();
        int places = 0;
        for (CountCheck.Mismatch m : r.mismatches) if (m.check.startsWith("place.")) ++places;
        assertEquals(list(r), 0, places);
    }

    public void testEndemicNumbersAreTheFlaggedRows() throws Exception {
        // Three bioregions, each with species found only there: Afrotropical 2, Malagasy 1, Neotropical 1.
        for (String n : new String[] {"t1", "t2", "t3"}) {
            exec("insert into taxon (taxon_name, taxarank, status, parent_taxon_name, family, subfamily) values ('myrmicinaepheidole " + n
                + "', 'species', 'valid', '" + PHEIDOLE + "', 'formicidae', '" + MYRM + "')");
        }
        exec("insert into bioregion (name) values ('Afrotropical'), ('Neotropical')");
        exec("insert into bioregion_taxon (bioregion_name, taxon_name) values ('Afrotropical', 'myrmicinaepheidole t1'),"
            + " ('Afrotropical', 'myrmicinaepheidole t2'), ('Neotropical', 'myrmicinaepheidole t3'), ('Afrotropical', '" + HB + "')");
        exec("update bioregion set endemic_species_count = 7");
        new BioregionDb(connection).calcEndemic();
        assertEquals(2, one("select endemic_species_count from bioregion where name = 'Afrotropical'"));
        assertEquals("pheidole a only (hypoponera b is also Afrotropical)", 1, one("select endemic_species_count from bioregion where name = 'Malagasy'"));
        assertEquals(1, one("select endemic_species_count from bioregion where name = 'Neotropical'"));
        for (String b : new String[] {"Afrotropical", "Malagasy", "Neotropical"}) {
            assertEquals(b, one("select count(*) from bioregion_taxon where is_endemic = 1 and bioregion_name = '" + b + "'"),
                one("select endemic_species_count from bioregion where name = '" + b + "'"));
        }
        // Geolocales: the number from the flags, also for a subregion (its flags were set, its number stayed 0).
        exec("update geolocale_taxon set is_endemic = 0 where geolocale_id = " + INDIAN_OCEAN + " and taxon_name <> '" + PA + "'");
        exec("update geolocale set endemic_species_count = 0 where id = " + INDIAN_OCEAN);
        PlaceTotals.writeCountsFromFlags(connection, PlaceTotals.GEOLOCALE, "endemic");
        assertEquals("pheidole a, pheidole a x, hypoponera b", 3, one("select endemic_species_count from geolocale where id = " + MADAGASCAR));
        assertEquals(1, one("select endemic_species_count from geolocale where id = " + INDIAN_OCEAN));
    }

    private static final String UNRECOGNIZED = "myrmicinaepheidole u";
    private static final String REUNION = "800";
    private static final String AFRICA = "801";

    /**
     * Brian Fisher, 2026-10-22 and 2026-10-28 (docs/numbers.md Q3, Q4), every kind of geolocale at once
     * (GeolocaleDb.calcEndemic): only valid names count toward endemism (pheidole b, a morphospecies, and an unrecognized
     * name found in Madagascar only are not endemic); rows flagged introduced do not make a name non-endemic (pheidole a,
     * introduced in Reunion, stays endemic to Madagascar) and are never flagged endemic; a subregion or region has the
     * names whose native country rows are all in its countries (hypoponera b, native in Madagascar and Reunion, is endemic
     * to the Indian Ocean and to Africa, not to either country).
     */
    public void testEndemismCountsValidNativeNamesOnly() throws Exception {
        exec("insert into taxon (taxon_name, taxarank, status, parent_taxon_name, family, subfamily) values ('" + UNRECOGNIZED
            + "', 'species', 'unrecognized', '" + PHEIDOLE + "', 'formicidae', '" + MYRM + "')");
        exec("insert into geolocale (id, name, georank, parent, is_valid, is_live) values (" + REUNION + ", 'Reunion', 'country', 'Indian Ocean', 1, 1),"
            + " (" + AFRICA + ", 'Africa', 'region', null, 1, 1)");
        exec("insert into geolocale_taxon (geolocale_id, taxon_name, is_introduced, created) values (" + REUNION + ", '" + PA + "', 1, '2020-01-01'),"
            + " (" + REUNION + ", '" + HB + "', 0, '2020-01-01'), (" + MADAGASCAR + ", '" + UNRECOGNIZED + "', 0, '2020-01-01'),"
            + " (" + ATSINANANA + ", '" + PA + "', 0, '2020-01-01'), (" + ATSINANANA + ", '" + HB + "', 0, '2020-01-01'),"
            + " (" + AFRICA + ", '" + PA + "', 0, '2020-01-01'), (" + AFRICA + ", '" + PAX + "', 0, '2020-01-01'),"
            + " (" + AFRICA + ", '" + PB + "', 0, '2020-01-01'), (" + AFRICA + ", '" + HB + "', 0, '2020-01-01')");
        exec("update geolocale_taxon set is_endemic = 1");   // every flag is reset first
        // Valid species of the new places (the count check: Endemic <= Valid species)
        exec("update geolocale set valid_species_count = 3 where id = " + AFRICA);
        exec("update geolocale set valid_species_count = 2 where id in (" + REUNION + ", " + ATSINANANA + ")");
        new GeolocaleDb(connection).calcEndemic();
        assertEquals("pheidole a, pheidole a x", names(PA, PAX), flagged(MADAGASCAR));
        assertEquals("pheidole a introduced in Reunion: never endemic; hypoponera b also in Madagascar", "", flagged(REUNION));
        assertEquals("pheidole a (endemic to Madagascar, one adm1); not hypoponera b", names(PA), flagged(ATSINANANA));
        assertEquals(names(PA, PAX, HB), flagged("" + INDIAN_OCEAN));
        assertEquals(names(PA, PAX, HB), flagged(AFRICA));
        for (String g : new String[] {"" + MADAGASCAR, REUNION, "" + ATSINANANA, "" + INDIAN_OCEAN, AFRICA}) {
            assertEquals(g, one("select count(*) from geolocale_taxon where is_endemic = 1 and geolocale_id = " + g),
                one("select endemic_species_count from geolocale where id = " + g));
        }
        // The count check's recount of the flags (NumberChecks.endemicFlags) follows the same rule.
        CountCheck.Result r = invariants();
        for (CountCheck.Mismatch m : r.mismatches) {
            assertFalse(list(r), m.check.equals("place.endemic.flags") || m.check.equals("place.totals.endemic"));
        }
        // An introduced row in Reunion of a name endemic to Madagascar no longer counts against it; a native one does.
        exec("update geolocale_taxon set is_introduced = 0 where geolocale_id = " + REUNION);
        new GeolocaleDb(connection).calcEndemic();
        assertEquals(names(PAX), flagged(MADAGASCAR));
        assertEquals(names(PA, PAX, HB), flagged("" + INDIAN_OCEAN));
    }

    /** Bioregions (BioregionDb.calcEndemic): valid names only, native rows only (2026-10-28). */
    public void testBioregionEndemismCountsValidNativeNamesOnly() throws Exception {
        exec("insert into taxon (taxon_name, taxarank, status, parent_taxon_name, family, subfamily) values ('" + UNRECOGNIZED
            + "', 'species', 'unrecognized', '" + PHEIDOLE + "', 'formicidae', '" + MYRM + "')");
        exec("insert into bioregion (name) values ('Afrotropical')");
        exec("insert into bioregion_taxon (bioregion_name, taxon_name, is_introduced) values ('Malagasy', '" + PB + "', 0),"
            + " ('Malagasy', '" + UNRECOGNIZED + "', 0), ('Afrotropical', '" + HB + "', 1)");
        new BioregionDb(connection).calcEndemic();
        assertEquals("hypoponera b is introduced in the Afrotropics: endemic to Malagasy; not the morphospecies, not the unrecognized name",
            names(PA, HB), text("select group_concat(taxon_name order by taxon_name separator ', ') from bioregion_taxon where is_endemic = 1 and bioregion_name = 'Malagasy'"));
        assertEquals(0, one("select count(*) from bioregion_taxon where is_endemic = 1 and bioregion_name = 'Afrotropical'"));
        assertEquals(2, one("select endemic_species_count from bioregion where name = 'Malagasy'"));
    }

    private static String names(String... n) {
        String[] s = n.clone();
        java.util.Arrays.sort(s);
        return String.join(", ", s);
    }

    private String flagged(Object geolocaleId) throws Exception {
        String t = text("select group_concat(taxon_name order by taxon_name separator ', ') from geolocale_taxon where is_endemic = 1 and geolocale_id = " + geolocaleId);
        return t == null ? "" : t;
    }

    public void testMuseumCodeIsAWholeWordOfOwnedBy() throws Exception {
        exec("insert into specimen (code, taxon_name, status, ownedBy) values ('o1', '" + PA + "', 'valid', 'CASC'),"
            + " ('o2', '" + PA + "', 'valid', 'CAS'), ('o3', '" + PA + "', 'valid', 'MCZC; CAS'), ('o4', '" + PA + "', 'valid', 'cas, San Francisco'),"
            + " ('o5', '" + PA + "', 'valid', 'CASENT collection'), ('o6', '" + PA + "', 'valid', 'MCZC')");
        try (PreparedStatement s = connection.prepareStatement(MuseumDb.specimenMuseumDml())) {
            s.setString(1, "CAS");
            s.setString(2, MuseumDb.ownedByPattern("CAS"));
            s.executeUpdate();
        }
        List<String> cas = new ArrayList<>();
        try (Statement s = connection.createStatement(); ResultSet r = s.executeQuery("select code from specimen where museum = 'CAS' order by code")) {
            while (r.next()) cas.add(r.getString(1));
        }
        assertEquals("[o2, o3, o4]", cas.toString());
        assertEquals("(^|[^[:alnum:]])ZMH[-]B($|[^[:alnum:]])", MuseumDb.ownedByPattern("ZMH-B"));
    }

    public void testTaxonImageCountsAddTheTaxaUnderThem() throws Exception {
        // As nightly set 4: every taxon from its own specimens, then the roll-up.
        exec("update taxon t set image_count = (select coalesce(sum(s.image_count), 0) from specimen s where s.taxon_name = t.taxon_name)");
        new ImageCountDb(connection).rollUpTaxonImageCounts();
        assertEquals("pheidole: a (2) + b (1)", 3, one("select image_count from taxon where taxon_name = '" + PHEIDOLE + "'"));
        assertEquals(4, one("select image_count from taxon where taxon_name = '" + FAMILY + "'"));
        CountCheck.Result r = invariants();
        assertEquals(list(r), 0, r.mismatches.size());
    }

    public void testHomeNumbersCountImagesOfTheAnt() throws Exception {
        // a specimen filed under the genus name, with an image: a specimen imaged, not a species imaged
        exec("insert into specimen (code, taxon_name, status, upload_id, image_count) values ('g1', '" + PHEIDOLE + "', 'valid', 1, 1)");
        exec("insert into image (id, image_of_id, shot_type, upload_date) values (20, 'g1', 'h', '2020-01-01 10:00:00')");
        assertEquals("casent1, casent3, g1 (casent5 has a label only)", 3, one(StatisticsDb.IMAGED_SPECIMENS_SQL));
        assertEquals("pheidole a, pheidole b", 2, one(StatisticsDb.IMAGED_SPECIES_SQL));
        assertEquals("pheidole a", 1, one(StatisticsDb.VALID_SPECIES_IMAGED_SQL));
        exec("update specimen set image_count = 1 where code = 'g1'");
        exec("update taxon set image_count = 4 where taxon_name in ('" + PHEIDOLE + "', '" + MYRM + "')");
        exec("update taxon set image_count = 5 where taxon_name = '" + FAMILY + "'");
        new StatisticsDb(connection).populateStatistics("nightly", 0, "set4", null);
        assertEquals(6, one("select specimens from statistics order by id desc limit 1"));
        assertEquals(3, one("select specimens_imaged from statistics order by id desc limit 1"));
        CountCheck.Result r = invariants();
        int home = 0;
        for (CountCheck.Mismatch m : r.mismatches) if ("home".equals(m.check)) ++home;
        assertEquals(list(r), 0, home);
    }

    /**
     * The home page numbers of 2026-11-06 (Brian Fisher, release 9.3.0; StatisticsDb.HOME_COLUMNS): valid living species
     * only (no subspecies, no morphospecies), those with a specimen, those with a photo of the ant (labels never count),
     * fossils apart; subspecies and morphospecies for statsPage. Written to the statistics row (columns added to an older
     * table) and to the box; the count check recounts them.
     */
    public void testHomeNumbersOf20261106() throws Exception {
        // fixture: pheidole a (valid, casent1 has a head photo), hypoponera b (valid, casent5 has a label photo only),
        // pheidole b (morphospecies, casent3 has a profile photo), pheidole a x (valid subspecies, no photo)
        assertEquals("pheidole a, hypoponera b", 2, one(StatisticsDb.LIVING_SPECIES_SQL));
        assertEquals(0, one(StatisticsDb.FOSSIL_SPECIES_SQL));
        assertEquals(2, one(StatisticsDb.LIVING_SPECIES_WITH_SPECIMENS_SQL));
        assertEquals("pheidole a (hypoponera b has a label photo only)", 1, one(StatisticsDb.LIVING_SPECIES_IMAGED_SQL));
        assertEquals(1, one(StatisticsDb.LIVING_SUBSPECIES_SQL));
        assertEquals(1, one(StatisticsDb.MORPHOSPECIES_SQL));
        assertEquals(1, one(StatisticsDb.MORPHOSPECIES_IMAGED_SQL));
        // a fossil species with an image, a valid living species without specimens
        exec("insert into taxon (taxon_name, taxarank, status, parent_taxon_name, family, subfamily, fossil) values"
            + " ('myrmicinaepheidole fossilis', 'species', 'valid', '" + PHEIDOLE + "', 'formicidae', 'myrmicinae', 1),"
            + " ('myrmicinaepheidole nova', 'species', 'valid', '" + PHEIDOLE + "', 'formicidae', 'myrmicinae', 0)");
        exec("insert into specimen (code, taxon_name, status, upload_id, image_count) values ('f1', 'myrmicinaepheidole fossilis', 'valid', 1, 1)");
        exec("insert into image (id, image_of_id, shot_type, upload_date) values (21, 'f1', 'd', '2020-01-01 10:00:00')");
        assertEquals(3, one(StatisticsDb.LIVING_SPECIES_SQL));
        assertEquals(1, one(StatisticsDb.FOSSIL_SPECIES_SQL));
        assertEquals("pheidole nova has no specimen", 2, one(StatisticsDb.LIVING_SPECIES_WITH_SPECIMENS_SQL));
        assertEquals(1, one(StatisticsDb.FOSSIL_SPECIES_IMAGED_SQL));
        // review of #327: the columns are added at startup (LoginMgr), never by the nightly; without them the row is
        // still written, with the older columns
        long before = one("select count(*) from statistics");
        new StatisticsDb(connection).populateStatistics("nightly", 0, "set4", null);
        assertEquals(before + 1, one("select count(*) from statistics"));
        StatisticsDb.ensureHomeColumns(connection);
        new StatisticsDb(connection).populateStatistics("nightly", 0, "set4", null);
        assertEquals(3, one("select living_species from statistics order by id desc limit 1"));
        assertEquals(2, one("select living_species_specimens from statistics order by id desc limit 1"));
        assertEquals(1, one("select living_species_imaged from statistics order by id desc limit 1"));
        assertEquals(1, one("select morphospecies_imaged from statistics order by id desc limit 1"));
        CountCheck.Result r = invariants();
        int home = 0;
        for (CountCheck.Mismatch m : r.mismatches) if ("home".equals(m.check)) ++home;
        assertEquals(list(r), 0, home);

        java.util.Map<String, Long> n = new java.util.LinkedHashMap<>();
        n.put("living_species", 14528L); n.put("fossil_species", 851L); n.put("living_species_specimens", 12599L); n.put("living_species_imaged", 12064L);
        String box = StatisticsDb.homeBoxHtml(917345, n, 216735, 64265, 62716);
        assertTrue(box, box.contains("<span class=\"numbers\" title=\"Specimen records in AntWeb\">917345</span><span class=\"stat-l\">specimen records</span>"));
        assertTrue(box, box.contains(">14528</span><span class=\"stat-l\">valid living ant species</span><span class=\"stat-s\">+ 851 fossil species</span>"));
        assertTrue(box, box.contains(">12599</span><span class=\"stat-l\">species with specimens in AntWeb</span><span class=\"stat-s\">87% of valid living species</span>"));
        assertTrue(box, box.contains(">12064</span><span class=\"stat-l\">species imaged</span><span class=\"stat-s\">83% of valid living species</span>"));
        assertTrue(box, box.contains(">216735</span><span class=\"stat-l\">images of ants of 64,265 specimens</span><span class=\"stat-s\">+ 62,716 label images</span>"));
        assertEquals("", StatisticsDb.percent(1, 0));
    }

    public void testGlobalIsRecountedAfterTheNameUpdateMovedSpecimens() {
        SpecimenNameUpdate.Summary s = new SpecimenNameUpdate.Summary();
        assertFalse(UtilDataAction.globalRecountNeeded(s));
        s.rowMode = SpecimenNameUpdate.WOULD_CHANGE;
        s.specimens = 5;
        assertFalse("report only", UtilDataAction.globalRecountNeeded(s));
        s.rowMode = SpecimenNameUpdate.CHANGED;
        assertTrue(UtilDataAction.globalRecountNeeded(s));
        s.capped = true;
        assertFalse("refused above maxChanges", UtilDataAction.globalRecountNeeded(s));
        s.capped = false;
        s.specimens = 0;
        assertFalse(UtilDataAction.globalRecountNeeded(s));
        assertFalse(UtilDataAction.globalRecountNeeded(null));
    }

    public void testStatsPageImageTableAddsUp() throws Exception {
        // casent1..5 have no caste (NULL): they were in no column; now Other.
        exec("update specimen set caste = 'worker' where code = 'casent1'");
        java.util.Map<String, int[]> stats = new org.calacademy.antweb.home.ImageDb(connection).getImageStats();
        int total = 0;
        int labels = 0;
        for (int[] row : stats.values()) {
            assertEquals("Worker + Male + Queen + Other = Total", row[0], row[1] + row[2] + row[3] + row[4]);
            total += row[0];
            labels += row[5];
        }
        // 2026-10-27 (Brian Fisher): Total counts images of the ant; label images have their own column
        assertEquals("images of the ant (casent1 head, casent3 profile)", 2, total);
        assertEquals("label images (casent1, casent5)", 2, labels);
        assertEquals("every image of a specimen", 4, total + labels);
    }

    public void testHabitatsAreOrderedByTheNumberShown() throws Exception {
        exec("alter table specimen add column habitat varchar(64), add column microhabitat varchar(64), add column method varchar(64)");
        // forest / leaf litter / Winkler: 3 specimens of one collection event (shown "1 times");
        // savanna / soil / pitfall: 2 events.
        exec("update specimen set habitat = 'forest', microhabitat = 'leaf litter', method = 'Winkler', collectioncode = 'c1'"
            + " where code in ('casent1', 'casent2')");
        exec("insert into specimen (code, taxon_name, status, habitat, microhabitat, method, collectioncode) values"
            + " ('h1', '" + PA + "', 'valid', 'forest', 'leaf litter', 'Winkler', 'c1'),"
            + " ('h2', '" + PA + "', 'valid', 'savanna', 'soil', 'pitfall', 'c2'), ('h3', '" + PA + "', 'valid', 'savanna', 'soil', 'pitfall', 'c3')");
        org.calacademy.antweb.Species s = new org.calacademy.antweb.Species();
        java.lang.reflect.Field f = Taxon.class.getDeclaredField("taxonName");
        f.setAccessible(true);
        f.set(s, PA);
        s.setHabitats(connection);
        assertEquals("[savanna:2, forest:1]", s.getHabitats().toString());
        s.setMicrohabitats(connection);
        assertEquals("[soil:2, leaf litter:1]", s.getMicrohabitats().toString());
        s.setMethods(connection);
        assertEquals("[pitfall:2, Winkler:1]", s.getMethods().toString());
    }

    public void testStatsPageCountsValidSpeciesAndSubspecies() {
        List<Taxon> taxa = new ArrayList<>();
        String[][] t = {{"genus", "valid"}, {"subfamily", "valid"}, {"species", "valid"}, {"subspecies", "valid"}, {"species", "morphotaxon"}};
        for (String[] a : t) {
            Taxon x = new Taxon();
            x.setRank(a[0]);
            x.setStatus(a[1]);
            x.setFamily("formicidae");   // Q7 (2026-10-22): ants only
            taxa.add(x);
        }
        assertEquals(2, TaxonMgr.countValidSpecies(taxa));
    }

    /**
     * Brian Fisher, 2026-10-28: a specimen counts at each rank it is identified to, and no further. A "Lioponera indet"
     * specimen makes Lioponera count in Genera but is not a species; unidentifiable and unrecognized names are not species
     * either. The genus rows' Species follow the same rule; the specimens identified to genus only are named by genus
     * (GenusOnly); a museum's Specimens are the sum of its list rows.
     */
    public void testSpecimensCountAtEachRankTheyAreIdentifiedTo() throws Exception {
        int[] before = PlaceTotals.listedCounts(connection, PlaceTotals.GEOLOCALE, "" + MADAGASCAR);
        String lio = "ponerinaelioponera";
        exec("alter table taxon add column subspecies varchar(64)");   // as the live table (GenusOnly reads it)
        exec("insert into taxon (taxon_name, taxarank, status, parent_taxon_name, family, subfamily, genus, species) values"
            + " ('" + lio + "', 'genus', 'valid', '" + PON + "', 'formicidae', '" + PON + "', 'lioponera', null),"
            + " ('" + lio + " indet', 'species', 'indetermined', '" + lio + "', 'formicidae', '" + PON + "', 'lioponera', 'indet'),"
            + " ('" + PHEIDOLE + " zz', 'species', 'unrecognized', '" + PHEIDOLE + "', 'formicidae', '" + MYRM + "', 'pheidole', 'zz'),"
            + " ('" + PHEIDOLE + " yy', 'species', 'unidentifiable', '" + PHEIDOLE + "', 'formicidae', '" + MYRM + "', 'pheidole', 'yy')");
        exec("insert into geolocale_taxon (geolocale_id, taxon_name, specimen_count, created) values"
            + " (" + MADAGASCAR + ", '" + lio + "', 1, '2020-01-01'), (" + MADAGASCAR + ", '" + lio + " indet', 1, '2020-01-01'),"
            + " (" + MADAGASCAR + ", '" + PHEIDOLE + " zz', 1, '2020-01-01'), (" + MADAGASCAR + ", '" + PHEIDOLE + " yy', 2, '2020-01-01')");
        int[] after = PlaceTotals.listedCounts(connection, PlaceTotals.GEOLOCALE, "" + MADAGASCAR);
        assertEquals("Subfamilies: ponerinae was there already", before[0], after[0]);
        assertEquals("Genera: Lioponera counts (a specimen identified to genus)", before[1] + 1, after[1]);
        assertEquals("Species: none of the three is a species", before[2], after[2]);

        // the genus rows' Species (the nightly crawl's query): pheidole a, b and a x; not zz (unrecognized) nor yy
        org.calacademy.antweb.geolocale.Country madagascar = new org.calacademy.antweb.geolocale.Country();
        madagascar.setId(MADAGASCAR);
        madagascar.setName("Madagascar");
        java.util.Map<String, Integer> children = new java.util.HashMap<>();
        try (Statement st = connection.createStatement(); ResultSet r = st.executeQuery(madagascar.getCountChildrenQuery("species"))) {
            while (r.next()) children.put(r.getString("parentTaxonName"), r.getInt("count"));
        }
        assertEquals(3, (int) children.get(PHEIDOLE));
        assertNull("Lioponera has no species: " + children, children.get(lio));

        // the names identified to genus only, by genus: the genus row and the line under the species list
        org.calacademy.antweb.home.GenusOnly g = org.calacademy.antweb.home.GenusOnly.load(connection, madagascar);
        assertEquals(1, g.specimens(lio));
        // 2026-12-23 (Brian Fisher, 15:10): unidentifiable and unrecognized names in a line of their own (until then
        // pheidole yy, unidentifiable, was in the first line and zz, unrecognized, in none)
        assertEquals("pheidole has no \"(indet)\" name here", 0, g.specimens(PHEIDOLE));
        assertEquals("1 specimen identified only to genus is not listed here: Lioponera (1).", g.speciesListText());
        assertEquals("pheidole yy (unidentifiable, 2) and zz (unrecognized, 1)", 3, g.unresolved().specimens(PHEIDOLE));
        assertEquals("3 specimens under unidentifiable or unrecognized names are not listed here: Pheidole (3).", g.unresolved().speciesListText());

        // a museum's Specimens: its own ant specimens that are not red-flagged (PlaceSpecimens, 2026-12-24; until then the
        // sum of its species and subspecies rows, 4 in this fixture)
        int casc = (int) one("select count(*) from specimen where museum = 'CASC' and family = 'formicidae' and (flag is null or flag != 'red')");
        assertEquals(casc, org.calacademy.antweb.home.PlaceSpecimens.count(connection, PlaceTotals.MUSEUM, "CASC"));
        assertEquals(casc, PlaceTotals.writeListedSpecimens(connection, PlaceTotals.MUSEUM, "CASC"));
        assertEquals(casc, one("select specimen_count from museum where code = 'CASC'"));
    }
    /**
     * Production count check 2026-10-29 (list.global, 7 species, e.g. worldants Camponotus buchneri 40 specimens, the
     * name and its synonyms 33): the AntCat import counts worldants first in set 1; the TaxonWorks upload and the name
     * update then file specimens under other names, and nothing recounted worldants (sets 2 to 5 skip it). Set 2 now
     * recounts it (UtilDataAction.recountAntCatList), each row by the very name, as the import does.
     */
    public void testAntCatListIsRecountedAfterSpecimensMoved() throws Exception {
        exec("insert into project (project_name, is_live, subfamily_count, genus_count, species_count, valid_species_count, specimen_count,"
            + " image_count, imaged_specimen_count) select 'worldants', 1, subfamily_count, genus_count, species_count, valid_species_count,"
            + " specimen_count, image_count, imaged_specimen_count from project where project_name = 'allantwebants'");
        exec("insert into proj_taxon (project_name, taxon_name, subfamily_count, genus_count, species_count, specimen_count, image_count, created)"
            + " select 'worldants', taxon_name, subfamily_count, genus_count, species_count, specimen_count, image_count, created"
            + " from proj_taxon where project_name = 'allantwebants'");
        long pa = one("select count(*) from specimen where taxon_name = '" + PA + "'");
        // counted by the import before an upload re-identified specimens: 3 more than the name has now
        exec("update proj_taxon set specimen_count = " + (pa + 3) + " where project_name = 'worldants' and taxon_name = '" + PA + "'");
        assertEquals("the check finds the stale row", 1, globalMismatches(invariants(), "worldants"));

        connection.setAutoCommit(false);   // as the nightly run's connection
        try {
            String line = UtilDataAction.recountAntCatList(connection);
            assertTrue(line, line.startsWith(UtilDataAction.ANTCAT_LIST_RECOUNTED));
        } finally {
            connection.setAutoCommit(true);
        }
        assertEquals("worldants counts the very name", pa,
            one("select specimen_count from proj_taxon where project_name = 'worldants' and taxon_name = '" + PA + "'"));
        assertEquals(one("select specimen_count from proj_taxon where project_name = 'allantwebants' and taxon_name = '" + HB + "'"),
            one("select specimen_count from proj_taxon where project_name = 'worldants' and taxon_name = '" + HB + "'"));
        CountCheck.Result r = invariants();
        assertEquals(list(r), 0, globalMismatches(r, "worldants"));
    }

    private static int globalMismatches(CountCheck.Result r, String project) {
        int n = 0;
        for (CountCheck.Mismatch m : r.mismatches) if ("list.global".equals(m.check) && m.toString().contains(project)) ++n;
        return n;
    }
}
