package test.org.calacademy.antweb.home;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;

import junit.framework.TestCase;

import org.calacademy.antweb.Countable;
import org.calacademy.antweb.Project;
import org.calacademy.antweb.geolocale.Geolocale;
import org.calacademy.antweb.home.GeolocaleTaxonCountDb;
import org.calacademy.antweb.home.PlaceTotals;
import org.calacademy.antweb.home.ProjTaxonCountDb;
import org.calacademy.antweb.home.TaxonParentDb;
import org.calacademy.antweb.util.CountCheck;

import test.org.calacademy.antweb.util.NumbersTestDb;

import static test.org.calacademy.antweb.util.NumbersTestDb.*;

/**
 * The taxon tree the lists count by (2026-10-22, docs/numbers.md B36 and B40), against the NumbersTestDb database:
 *
 *   B36  every ant species and subspecies of a counted status that is its own current valid name and is identified to
 *        genus has its genus row as parent: nightly set 1 sets the parents where the genus row exists, never makes a genus
 *        row, and reports the names whose genus row is missing (TaxonParentDb.repair; staging: the Rennes morphotaxa
 *        repaired; '(indet)decamorium decem' and the valid 'formicinaewilsonia liaoningensis' reported)
 *   names not identified to genus (Brian Fisher, 2026-10-22) are not species: not in species totals, genus rows'
 *        Species, pies or endemism; their specimens still count in the Specimens; no genus rows are made for them
 *   B40  a list's genus, subfamily and family rows hold the images of every row under them by the taxon tree; a synonym
 *        filed under its old genus counts in the genus of its valid name (staging worldants: ectatomminaeholcoponera 596,
 *        its rows 604)
 *
 * Runs in CI against MySQL 8.4 (host "mysql"); ANTWEB_TEST_DB_URL overrides.
 */
public class TaxonTreeCountDbTest extends TestCase {

    private Connection connection;

    static final String INDET = "(indet)decamorium decem";      // indetermined, no parent, its genus has no row (the file lacked the subfamily)
    static final String INDET_GENUS = "(indet)decamorium";
    static final String DECAMORIUM = "myrmicinaedecamorium";     // the AntCat genus row of Decamorium
    static final String MORPHO = "amblyoponinaeamblyoponine_genus8 nz01";   // morphotaxon, no parent, its genus row exists (Rennes)
    static final String MORPHO_GENUS = "amblyoponinaeamblyoponine_genus8";
    static final String WILSONIA = "formicinaewilsonia liaoningensis";       // valid, its genus has no row (AntCat import problem)
    /** Not identified to genus (staging 2026-10-22), each with its genus column. */
    static final String[][] UNIDENTIFIED = {
        {"(indet)((indet)) (indet)", "((indet))"}, {"(indet)(formicinae) (indet)", "(formicinae)"},
        {"formicinaeindet (indet)", "indet"}, {"indetindet (indet)", "indet"}};
    static final String PE = "myrmicinaepheidole e";            // valid, no parent
    static final String PF = "myrmicinaepheidole f";            // valid, under another genus
    static final String SYN = "myrmicinaewasmannia aurea";      // synonym of pheidole a: the parent of its valid name
    static final String WASMANNIA = "myrmicinaewasmannia";

    @Override
    protected void setUp() throws Exception {
        connection = connect();
        fill(connection);
        exec("alter table taxon add column source varchar(64), add column insert_method varchar(64)");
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
            return r.next() ? r.getLong(1) : -1;
        }
    }

    private String text(String sql) throws Exception {
        try (Statement s = connection.createStatement(); ResultSet r = s.executeQuery(sql)) {
            return r.next() ? r.getString(1) : "(no row)";
        }
    }

    private CountCheck.Result invariants() throws Exception {
        CountCheck cc = new CountCheck(connection);
        cc.curatorNumbers = curatorNumbers();
        return cc.run(new ArrayList<>(), new ArrayList<>(), 0, Timestamp.valueOf("2021-01-01 08:15:00"), true, true, true, null);
    }

    private static int real(CountCheck.Result r, String check) {
        int n = 0;
        for (CountCheck.Mismatch m : r.mismatches) if (m.isReal() && m.check.equals(check)) ++n;
        return n;
    }

    private static String list(CountCheck.Result r) {
        StringBuilder b = new StringBuilder();
        for (CountCheck.Mismatch m : r.mismatches) b.append("\n  ").append(m);
        return b.toString();
    }

    private void species(String name, String status, String parent, String subfamily, String genus, String validName) throws Exception {
        exec("insert into taxon (taxon_name, taxarank, status, parent_taxon_name, family, subfamily, genus, current_valid_name) values ('"
            + name + "', 'species', '" + status + "', " + (parent == null ? "null" : "'" + parent + "'") + ", 'formicidae', '" + subfamily + "', '"
            + genus + "', " + (validName == null ? "null" : "'" + validName + "'") + ")");
    }

    private int previewRows() throws Exception {
        int n = 0;
        try (Statement s = connection.createStatement(); ResultSet r = s.executeQuery(TaxonParentDb.PREVIEW_SQL)) {
            while (r.next()) ++n;
        }
        return n;
    }

    private void genus(String name, String subfamily, String genus, String status) throws Exception {
        exec("insert into taxon (taxon_name, taxarank, status, parent_taxon_name, family, subfamily, genus) values ('" + name + "', 'genus', '"
            + status + "', '" + subfamily + "', 'formicidae', '" + subfamily + "', '" + genus + "')");
    }

    /**
     * Staging 2026-10-22 (preview 14 names): the repair sets parents only where the genus row exists (the Rennes
     * morphotaxa), never makes a genus row, leaves names not identified to genus alone, and reports the rest.
     */
    public void testRepairSetsParentsOnlyToExistingGenusRows() throws Exception {
        species(INDET, "indetermined", null, "(indet)", "decamorium", null);
        genus(DECAMORIUM, MYRM, "decamorium", "valid");
        species(PE, "valid", null, MYRM, "pheidole", null);
        species(PF, "valid", HYPO, MYRM, "pheidole", null);
        species(SYN, "synonym", PHEIDOLE, MYRM, "wasmannia", PA);
        genus(MORPHO_GENUS, "amblyoponinae", "amblyoponine_genus8", "morphotaxon");
        species(MORPHO, "morphotaxon", null, "amblyoponinae", "amblyoponine_genus8", null);
        species(WILSONIA, "valid", null, "formicinae", "wilsonia", null);
        for (String[] u : UNIDENTIFIED) species(u[0], "indetermined", u[0].startsWith("formicinaeindet") ? u[0] : null, u[0].substring(0, u[0].indexOf(u[1])), u[1], null);
        long taxa = one("select count(*) from taxon");

        CountCheck.Result before = invariants();
        assertEquals("INDET, PE, PF, MORPHO, WILSONIA (the unidentified names are not species)" + list(before), 5, real(before, "taxon.parents"));
        assertEquals(5, previewRows());

        TaxonParentDb.Result result = new TaxonParentDb(connection).repair();
        assertEquals("PE, PF and the morphotaxon", 3, result.parents);
        assertEquals("no genus row is ever made", taxa, one("select count(*) from taxon"));
        assertEquals(PHEIDOLE, text("select parent_taxon_name from taxon where taxon_name = '" + PE + "'"));
        assertEquals(PHEIDOLE, text("select parent_taxon_name from taxon where taxon_name = '" + PF + "'"));
        assertEquals(MORPHO_GENUS, text("select parent_taxon_name from taxon where taxon_name = '" + MORPHO + "'"));
        assertEquals("a synonym keeps the parent of its valid name", PHEIDOLE, text("select parent_taxon_name from taxon where taxon_name = '" + SYN + "'"));
        assertNull("not repaired: its genus has no row", text("select parent_taxon_name from taxon where taxon_name = '" + INDET + "'"));
        for (String[] u : UNIDENTIFIED) {
            assertEquals(u[0] + " left as it was", u[0].startsWith("formicinaeindet") ? u[0] : null,
                text("select parent_taxon_name from taxon where taxon_name = '" + u[0] + "'"));
        }
        assertEquals(0, one("select count(*) from taxon where taxarank = 'genus' and (genus like '(%' or genus in ('indet', 'undet'))"));

        assertEquals("reported: INDET and WILSONIA", 2, result.missing);
        assertEquals(1, result.missingValid);
        assertTrue(result.line(), result.line().contains(INDET + " (indetermined; genus row " + DECAMORIUM + ")"));
        assertTrue(result.alert(), result.alert().startsWith(TaxonParentDb.MISSING_VALID_ALERT) && result.alert().contains(WILSONIA));

        assertEquals("left: the two whose genus row is missing", 2, previewRows());
        CountCheck.Result r = invariants();
        assertEquals(list(r), 2, real(r, "taxon.parents"));
        TaxonParentDb.Result again = new TaxonParentDb(connection).repair();
        assertFalse("a second run changes nothing", again.changed());
        assertEquals(2, again.missing);
    }

    /**
     * B78 (Fossil ants, 2026-11-03): a genus without parent gets its subfamily row (the incertae sedis fossil genera,
     * the morphogenus Ponerine genus2); a genus with a parent keeps it; a genus whose subfamily has no row is left.
     */
    public void testGenusWithoutParentGetsItsSubfamily() throws Exception {
        exec("insert into taxon (taxon_name, taxarank, status, family, subfamily) values ('incertae_sedis', 'subfamily', 'valid', 'formicidae', 'incertae_sedis')");
        exec("insert into taxon (taxon_name, taxarank, status, family, subfamily, genus, fossil) values"
            + " ('incertae_sedisbaikuris', 'genus', 'valid', 'formicidae', 'incertae_sedis', 'baikuris', 1),"
            + " ('ponerinaeponerine_genus2', 'genus', 'morphotaxon', 'formicidae', 'ponerinae', 'ponerine_genus2', 0),"
            + " ('nosuchsubfamilyzzgenus', 'genus', 'valid', 'formicidae', 'nosuchsubfamily', 'zzgenus', 0)");
        if (one("select count(*) from taxon where taxon_name = 'ponerinae' and taxarank = 'subfamily'") == 0) {
            exec("insert into taxon (taxon_name, taxarank, status, family, subfamily) values ('ponerinae', 'subfamily', 'valid', 'formicidae', 'ponerinae')");
        }
        genus(WASMANNIA, MYRM, "wasmannia", "valid");   // has its parent
        TaxonParentDb.Result result = new TaxonParentDb(connection).repair();
        assertEquals(result.line(), 2, result.genusParents);
        assertEquals("incertae_sedis", text("select parent_taxon_name from taxon where taxon_name = 'incertae_sedisbaikuris'"));
        assertEquals("ponerinae", text("select parent_taxon_name from taxon where taxon_name = 'ponerinaeponerine_genus2'"));
        assertNull("no subfamily row: left", text("select parent_taxon_name from taxon where taxon_name = 'nosuchsubfamilyzzgenus'"));
        assertEquals(MYRM, text("select parent_taxon_name from taxon where taxon_name = '" + WASMANNIA + "'"));
        assertEquals("a second run changes nothing", 0, new TaxonParentDb(connection).repair().genusParents);
    }

    /** No valid name without a genus row: no alert. */
    public void testNoAlertWithoutAValidNameMissingItsGenus() throws Exception {
        species(INDET, "indetermined", null, "(indet)", "decamorium", null);
        TaxonParentDb.Result result = new TaxonParentDb(connection).repair();
        assertEquals(1, result.missing);
        assertEquals(0, result.missingValid);
        assertNull(result.alert());
    }

    /** The SQL rule and the Java rule of "identified to genus" agree. */
    public void testIdentifiedToGenusSqlAndJavaAgree() throws Exception {
        String[] genera = {"pheidole", "amblyoponine_genus8", "indet", "INDET", "undet", "(indet)", "((indet))", "(formicinae)", "(formicidae)", "", "decamorium"};
        exec("create temporary table g (genus varchar(64))");
        for (String g : genera) {
            exec("delete from g");
            exec("insert into g values ('" + g + "')");
            assertEquals(g, PlaceTotals.isIdentifiedToGenus(g) ? 1 : 0, one("select count(*) from g a where " + PlaceTotals.identifiedToGenus("a")));
        }
        exec("delete from g");
        exec("insert into g values (null)");
        assertEquals("no genus value: counted as before", 1, one("select count(*) from g a where " + PlaceTotals.identifiedToGenus("a")));
        assertTrue(PlaceTotals.isIdentifiedToGenus(null));
        assertFalse(PlaceTotals.isIdentifiedToGenus("(myrmicinae)"));
    }

    static final String U = "myrmicinae(myrmicinae) (indet)";   // not identified to genus

    /**
     * A name not identified to genus on a project list, under a genus row (a parent from an old upload): the nightly
     * count leaves it out of the genus row's, the subfamily's and the family's Species, and of the project's Species
     * and its pie; its specimen counts in the Specimens. The count check agrees.
     */
    public void testANameNotIdentifiedToGenusIsNotASpecies() throws Exception {
        species(U, "indetermined", PHEIDOLE, MYRM, "(myrmicinae)", null);
        exec("insert into specimen (code, taxon_name, status, country, museum, upload_id, image_count, family, subfamily, genus, species, access_group)"
            + " values ('casent6', '" + U + "', 'indetermined', 'Madagascar', null, 1, 0, 'formicidae', '" + MYRM + "', '(myrmicinae)', '(indet)', 1)");
        exec("insert into proj_taxon (project_name, taxon_name, created) values ('madants', '" + U + "', '2020-01-01')");

        new ProjTaxonCountDb(connection).recount(new Project("madants"));
        String m = "'madants'";
        assertEquals("pheidole a, b, a x", 3, one("select species_count from proj_taxon where project_name = " + m + " and taxon_name = '" + PHEIDOLE + "'"));
        assertEquals("its specimen counts", 5, one("select specimen_count from proj_taxon where project_name = " + m + " and taxon_name = '" + PHEIDOLE + "'"));
        assertEquals(3, one("select species_count from proj_taxon where project_name = " + m + " and taxon_name = '" + MYRM + "'"));
        assertEquals(5, one("select specimen_count from proj_taxon where project_name = " + m + " and taxon_name = '" + MYRM + "'"));
        assertEquals(4, one("select species_count from proj_taxon where project_name = " + m + " and taxon_name = '" + FAMILY + "'"));
        assertEquals(6, one("select specimen_count from proj_taxon where project_name = " + m + " and taxon_name = '" + FAMILY + "'"));

        int[] totals = PlaceTotals.writeListedCounts(connection, PlaceTotals.PROJECT, "madants");
        assertEquals("Species", 4, totals[2]);
        PlaceTotals.writePies(connection, PlaceTotals.PROJECT, "madants");
        assertEquals("Species per Subfamily", 4, PlaceTotals.pieSum(text("select taxon_subfamily_dist_json from project where project_name = " + m)));
        assertEquals("Specimens per Subfamily", 6, PlaceTotals.pieSum(text("select specimen_subfamily_dist_json from project where project_name = " + m)));
        exec("update project set specimen_count = 6 where project_name = " + m);
        // the places of casent6 (Madagascar and its subregion), as sets 2 and 3 write them: since 2026-12-24 a place's
        // Specimens are its own ant specimens, whatever their name (PlaceSpecimens: the place page equals the search)
        for (String id : new String[] {"" + MADAGASCAR, "" + test.org.calacademy.antweb.util.NumbersTestDb.INDIAN_OCEAN}) {
            org.calacademy.antweb.home.PlaceSpecimens.writeSpecimens(connection, PlaceTotals.GEOLOCALE, id);
            PlaceTotals.writePies(connection, PlaceTotals.GEOLOCALE, id);
        }

        CountCheck.Result r = invariants();
        for (String check : new String[] {"list.genus", "list.subfamily", "list.family", "place.totals.species", "place.totals.specimens", "place.pies", "species", "taxon.parents"}) {
            assertEquals(check + list(r), 0, real(r, check));
        }
    }

    /**
     * A name not identified to genus found in one country only is not endemic there (the check's recount of the flags),
     * and is not in the country's Species; its specimen is in the country's Specimens.
     */
    public void testANameNotIdentifiedToGenusIsNotEndemic() throws Exception {
        species(U, "indetermined", null, MYRM, "(myrmicinae)", null);
        exec("insert into specimen (code, taxon_name, status, country, museum, upload_id, image_count, family, subfamily, genus, species, access_group)"
            + " values ('casent6', '" + U + "', 'indetermined', 'Madagascar', null, 1, 0, 'formicidae', '" + MYRM + "', '(myrmicinae)', '(indet)', 1)");
        exec("insert into geolocale_taxon (geolocale_id, taxon_name, specimen_count, created) values (" + MADAGASCAR + ", '" + U + "', 1, '2020-01-01')");
        assertEquals(4, PlaceTotals.listedCounts(connection, PlaceTotals.GEOLOCALE, "" + MADAGASCAR)[2]);

        CountCheck.Result r = invariants();
        assertEquals(list(r), 0, real(r, "place.endemic.flags"));
        assertEquals(list(r), 0, real(r, "place.totals.species"));
        // since 2026-12-24 (PlaceSpecimens) the subregion counts every ant specimen of its countries too
        assertEquals("the stored Specimens (5) of Madagascar and of its subregion lack its specimen" + list(r), 2, real(r, "place.totals.specimens"));
        exec("update geolocale set specimen_count = 6 where id in (" + MADAGASCAR + ", " + test.org.calacademy.antweb.util.NumbersTestDb.INDIAN_OCEAN + ")");
        assertEquals(0, real(invariants(), "place.totals.specimens"));
    }

    /** The protected image crawl of one list (CountDb.imageCountCrawl), as nightly set 4 calls it. */
    static final class ProjectImages extends ProjTaxonCountDb {
        ProjectImages(Connection c) { super(c); }
        void crawl(Countable countable) throws SQLException { imageCountCrawl(countable); }
    }

    static final class GeoImages extends GeolocaleTaxonCountDb {
        GeoImages(Connection c) { super(c); }
        void crawl(Countable countable) throws SQLException { imageCountCrawl(countable); }
    }

    private long images(String table, String keyColumn, String key, String name) throws Exception {
        return one("select image_count from " + table + " where " + keyColumn + " = " + key + " and taxon_name = '" + name + "'");
    }

    /**
     * Staging 2026-10-22 (list.images 9): worldants ectatomminaeholcoponera 596, its rows 604; myrmicinaeallomerus 394, its
     * rows 401. A synonym takes the parent of its valid name; the images of its specimens (filed under the old genus, as
     * specimen.genus says) went to the old genus row and not to the genus that holds the synonym's row.
     */
    public void testGenusRowHoldsTheImagesOfASynonymUnderIt() throws Exception {
        species(SYN, "synonym", PHEIDOLE, MYRM, "wasmannia", PA);
        exec("insert into taxon (taxon_name, taxarank, status, parent_taxon_name, family, subfamily, genus) values ('" + WASMANNIA
            + "', 'genus', 'synonym', '" + MYRM + "', 'formicidae', '" + MYRM + "', 'wasmannia')");
        exec("insert into specimen (code, taxon_name, status, country, museum, upload_id, image_count, family, subfamily, genus, species, access_group)"
            + " values ('casent6', '" + SYN + "', 'synonym', 'Madagascar', 'CASC', 1, 4, 'formicidae', '" + MYRM + "', 'wasmannia', 'aurea', 1)");
        // three images of the ant and a label (the label is not counted, 2026-10-27)
        exec("insert into image (id, image_of_id, shot_type) values (10, 'casent6', 'h'), (11, 'casent6', 'p'), (12, 'casent6', 'd'), (13, 'casent6', 'l')");
        exec("insert into proj_taxon (project_name, taxon_name, created) values ('madants', '" + SYN + "', '2020-01-01'), ('madants', '" + WASMANNIA + "', '2020-01-01')");
        exec("update proj_taxon set image_count = 99 where project_name = 'madants'");   // the crawl writes every row it counts

        new ProjectImages(connection).crawl(new Project("madants"));
        String m = "'madants'";
        // images of the ant only (Brian Fisher 2026-10-27): casent1 head (its label left out), casent3 profile,
        // casent5 has a label only
        // Brian Fisher, 2026-10-28: images follow the Specimens rule: on a curated project's list the synonym's images count
        // under its valid name (pheidole a: its own head image and the synonym's 3), never under the old name (its row is
        // not counted; the nightly reset leaves it at 0, and the nightly rename removes it)
        assertEquals(4, images("proj_taxon", "project_name", m, PA));
        assertEquals(99, images("proj_taxon", "project_name", m, SYN));
        assertEquals("pheidole a 1, b 1, a x 0 and the synonym 3", 5, images("proj_taxon", "project_name", m, PHEIDOLE));
        assertEquals("the old genus row holds none of it", 99, images("proj_taxon", "project_name", m, WASMANNIA));
        assertEquals(5, images("proj_taxon", "project_name", m, MYRM));
        assertEquals("hypoponera b has a label only", 0, images("proj_taxon", "project_name", m, PON));
        assertEquals(5, images("proj_taxon", "project_name", m, FAMILY));

        exec("update proj_taxon set image_count = 0 where project_name = 'madants' and taxon_name in ('" + WASMANNIA + "', '" + SYN + "')");   // as the nightly reset leaves them
        CountCheck.Result r = invariants();
        assertEquals(list(r), 0, real(r, "list.images"));
    }

    /** The same crawl on the fixture's country writes the numbers the fixture has (nothing else changes). */
    public void testCountryImagesAreUnchanged() throws Exception {
        exec("update geolocale_taxon set image_count = 0 where geolocale_id = " + MADAGASCAR);
        new GeoImages(connection).crawl(madagascar());
        String g = "" + MADAGASCAR;
        // images of the ant only (2026-10-27): casent1 head (label left out), casent3 profile; casent5 a label only
        assertEquals(2, images("geolocale_taxon", "geolocale_id", g, FAMILY));
        assertEquals(2, images("geolocale_taxon", "geolocale_id", g, MYRM));
        assertEquals(0, images("geolocale_taxon", "geolocale_id", g, PON));
        assertEquals(2, images("geolocale_taxon", "geolocale_id", g, PHEIDOLE));
        assertEquals(0, images("geolocale_taxon", "geolocale_id", g, HYPO));
        assertEquals(1, images("geolocale_taxon", "geolocale_id", g, PA));
        assertEquals(1, images("geolocale_taxon", "geolocale_id", g, PB));
        assertEquals(0, images("geolocale_taxon", "geolocale_id", g, PAX));
        assertEquals(0, images("geolocale_taxon", "geolocale_id", g, HB));
        CountCheck.Result r = invariants();
        assertEquals(list(r), 0, real(r, "list.images"));
    }

    private Geolocale madagascar() {
        Geolocale madagascar = new Geolocale();
        madagascar.setId(MADAGASCAR);
        madagascar.setName("Madagascar");
        madagascar.setGeorank("country");
        return madagascar;
    }

    /**
     * Daily update stage two (2026-11-29): set 4's log line times each list kind in parts (taxon tree, queries, roll-up,
     * writes) and counts the UPDATEs sent, in the form the morning check reads (ImageCountDb.lap).
     */
    public void testTheImageCrawlLogLineHasItsParts() throws Exception {
        GeoImages crawl = new GeoImages(connection);
        crawl.crawl(madagascar());
        String parts = "taxon tree \\d+ s, queries \\d+ s, roll-up \\d+ s, writes \\d+ s, [1-9]\\d* updates";
        assertTrue(crawl.imageCrawlTimes(), crawl.imageCrawlTimes().matches(parts));
        StringBuilder times = new StringBuilder();
        long t = org.calacademy.antweb.home.ImageCountDb.lap(times, "roll-up", System.currentTimeMillis());
        org.calacademy.antweb.home.ImageCountDb.lap(times, "geolocale lists", t, crawl);
        assertTrue(times.toString(), times.toString().matches("roll-up \\d+ s, geolocale lists \\d+ s \\(" + parts + "\\)"));
    }

    /** The rows of a query with an image: "placeId|taxonName|family|subfamily|genus|imageSum" (placeId given, or read). */
    private java.util.SortedSet<String> imageRows(String sql, Integer placeId) throws Exception {
        java.util.SortedSet<String> out = new java.util.TreeSet<>();
        try (Statement st = connection.createStatement(); ResultSet r = st.executeQuery(sql)) {
            while (r.next()) {
                if (r.getInt("imageSum") == 0) continue;
                int id = placeId != null ? placeId : r.getInt("placeId");
                out.add(id + "|" + r.getString("taxonName") + "|" + r.getString("family") + "|" + r.getString("subfamily")
                    + "|" + r.getString("genus") + "|" + r.getInt("imageSum"));
            }
        }
        return out;
    }

    /**
     * Daily update stage two (2026-11-30): the query for every place of a kind gives each place exactly the rows of its own
     * query that have an image (the others are 0 after the reset): a country, an adm1 and a subregion (its countries).
     */
    public void testTheGroupedImageQueryGivesEachPlaceItsOwnRows() throws Exception {
        // As on staging and production (11-30): geolocale.name is utf8mb3_bin, specimen.adm1 utf8mb3_general_ci; the specimens
        // spell the adm1 without its accent and in other capitals than the place, which the place's own query still matches.
        exec("alter table geolocale modify name varchar(128) character set utf8mb3 collate utf8mb3_bin");
        exec("alter table specimen modify adm1 varchar(64) character set utf8mb3 collate utf8mb3_general_ci,"
            + " modify country varchar(64) character set utf8mb3 collate utf8mb3_general_ci");
        exec("update geolocale set name = 'Atsinánana' where id = " + ATSINANANA);
        exec("update specimen set adm1 = 'ATSINANANA' where country = 'Madagascar'");
        exec("insert into geolocale_taxon (geolocale_id, taxon_name) select " + ATSINANANA + ", taxon_name from geolocale_taxon where geolocale_id = " + MADAGASCAR);
        Geolocale adm1 = new Geolocale();
        adm1.setId(ATSINANANA);
        adm1.setName("Atsinánana");
        adm1.setGeorank("adm1");
        adm1.setParent("Madagascar");
        Geolocale subregion = new Geolocale();
        subregion.setId(INDIAN_OCEAN);
        subregion.setName("Indian Ocean");
        subregion.setGeorank("subregion");
        Object[][] cases = {{madagascar(), "country"}, {adm1, "adm1"}, {subregion, "region"}};
        for (Object[] c : cases) {
            Geolocale g = (Geolocale) c[0];
            assertEquals(g.getName(), c[1], GeolocaleTaxonCountDb.imageKind(g));
            java.util.SortedSet<String> own = imageRows(g.getTaxonImageCountQuery(), g.getId());
            java.util.SortedSet<String> grouped = imageRows(GeolocaleTaxonCountDb.groupedImageQuery((String) c[1], java.util.List.of(g.getId())), null);
            assertFalse(g.getName() + " has images", own.isEmpty());
            assertEquals(g.getName(), own, grouped);
        }
        // An island: its specimens are those with specimen.island_country = its name (as its own page counts them).
        exec("update specimen set island_country = 'MADAGASCAR' where country = 'Madagascar'");
        Geolocale island = madagascar();
        island.setIsIsland(true);
        assertEquals("island", GeolocaleTaxonCountDb.imageKind(island));
        java.util.SortedSet<String> own = imageRows(island.getTaxonImageCountQuery(), island.getId());
        assertFalse("the island has images", own.isEmpty());
        assertEquals("island", own, imageRows(GeolocaleTaxonCountDb.groupedImageQuery("island", java.util.List.of(island.getId())), null));
    }

    /** The grouped queries read only the imaged specimens; a changed image join stops the class at once (review of #424). */
    public void testTheImagesOnlyJoinIsChecked() {
        assertTrue(GeolocaleTaxonCountDb.groupedImageQuery("adm1", java.util.List.of(1)).contains(" join image i on "));
        assertFalse(GeolocaleTaxonCountDb.groupedImageQuery("adm1", java.util.List.of(1)).contains("left join image"));
        try {
            GeolocaleTaxonCountDb.imagesOnly(" join image i on i.image_of_id = s.code");
            fail("a join that is not the left join is refused");
        } catch (IllegalStateException expected) {
            // as wanted
        }
    }
}
