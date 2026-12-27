package test.org.calacademy.antweb.upload;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Map;
import java.util.Properties;

import junit.framework.TestCase;

import org.calacademy.antweb.upload.CurrentValidNameRule;
import org.calacademy.antweb.upload.SpecimenNameUpdate;
import org.calacademy.antweb.upload.SpecimenNameUpdateDb;
import org.calacademy.antweb.upload.SpellingHistory;
import org.calacademy.antweb.upload.SpellingHistoryDb;
import org.calacademy.antweb.home.CuratorTaxonSetDb;

/**
 * The spelling history against a database (Brian Fisher, 2026-12-24, D-613): two AntCat files, the rows they give, and
 * the nightly name update that files the specimens under today's spelling. Same MySQL as SpecimenNameUpdateDbTest.
 */
public class SpellingHistoryDbTest extends TestCase {

    static final String OLD = "myrmicinaemonomorium mictilis";
    static final String NEW = "myrmicinaemonomorium mictile";

    private Connection connection;

    @Override
    protected void setUp() throws Exception {
        connection = SpecimenNameUpdateDbTest.connect();
        connection.setAutoCommit(true);
        for (String t : new String[] {"specimen", "taxon", "homonym", "description_edit", "genus_concept_rule", SpellingHistoryDb.HISTORY, SpellingHistoryDb.LAST_NAMES, SpellingHistoryDb.BY_SPECIMEN}) exec("drop table if exists " + t);
        org.calacademy.antweb.upload.GenusConceptRuleDb.resetSchemaCheck();
        exec("create table taxon (taxon_name varchar(128) not null primary key, taxarank varchar(20), status varchar(40),"
            + " current_valid_name varchar(128), insert_method varchar(30), family varchar(64), subfamily varchar(64), tribe varchar(64),"
            + " genus varchar(64), subgenus varchar(64), species varchar(64), subspecies varchar(64), parent_taxon_name varchar(128),"
            + " antcat_id int, antcat tinyint, author_date varchar(128), source varchar(64), access_group int)");
        exec("create table description_edit (taxon_name varchar(128) not null, title varchar(128), content mediumtext, code varchar(128), is_manual_entry tinyint, author_date varchar(128))");
        exec("create table homonym (taxon_name varchar(128) not null, author_date varchar(128))");
        exec("create table specimen (code varchar(128) not null primary key, taxon_name varchar(128), original_taxon_name varchar(128),"
            + " access_group int, status varchar(40), family varchar(64), subfamily varchar(64), tribe varchar(64), genus varchar(64),"
            + " subgenus varchar(64), species varchar(64), subspecies varchar(64), bioregion varchar(64), is_introduced tinyint default 0,"
            + " country varchar(64), adm1 varchar(64), island_country varchar(64), museum varchar(64), upload_id int, flag varchar(20))");
        exec(SpecimenNameUpdateDb.createTable(null, null));
        exec("delete from specimen_name_update");
        exec(CuratorTaxonSetDb.createTable(null, null));
        exec("delete from taxon_set_parked");
        listTables();
        // last night's AntCat names
        taxon(440651, "monomorium", "mictilis", null, "valid");
        taxon(2, "pheidole", "same", null, "valid");
        taxon(3, "strumigenys", "traegaordhi", null, "valid");
        taxon(4, "philidris", "cordata", "fusca", "valid");
    }

    @Override
    protected void tearDown() throws Exception {
        if (connection != null) connection.close();
    }

    private void exec(String sql) throws SQLException {
        try (Statement s = connection.createStatement()) { s.executeUpdate(sql); }
    }

    private void listTables() throws SQLException {
        for (String t : new String[] {"geolocale_taxon", "geolocale_taxon_dispute", "bioregion_taxon", "museum_taxon", "proj_taxon", "proj_taxon_dispute"}) exec("drop table if exists " + t);
        exec("create table geolocale_taxon (geolocale_id int, taxon_name varchar(128), source varchar(30), primary key (geolocale_id, taxon_name))");
        exec("create table geolocale_taxon_dispute (geolocale_id int, taxon_name varchar(128), source varchar(30))");
        exec("create table bioregion_taxon (bioregion_name varchar(64), taxon_name varchar(128), source varchar(30), primary key (bioregion_name, taxon_name))");
        exec("create table museum_taxon (code varchar(64), taxon_name varchar(128), primary key (code, taxon_name))");
        exec("create table proj_taxon (project_name varchar(64), taxon_name varchar(128), source varchar(30), primary key (project_name, taxon_name))");
        exec("create table proj_taxon_dispute (project_name varchar(64), taxon_name varchar(128), source varchar(30))");
    }

    private String one(String sql) throws SQLException {
        try (Statement s = connection.createStatement(); ResultSet r = s.executeQuery(sql)) { return r.next() ? r.getString(1) : null; }
    }

    private static String q(String v) { return v == null ? "null" : "'" + v + "'"; }

    private void taxon(int id, String genus, String species, String subspecies, String status) throws SQLException {
        String name = "myrmicinae" + genus + " " + species + (subspecies == null ? "" : " " + subspecies);
        exec("insert into taxon (taxon_name, taxarank, status, family, subfamily, genus, species, subspecies, antcat_id, antcat) values ("
            + q(name) + ", " + q(subspecies == null ? "species" : "subspecies") + ", " + q(status) + ", 'formicidae', 'myrmicinae', " + q(genus)
            + ", " + q(species) + ", " + q(subspecies) + ", " + id + ", 1)");
    }

    private void specimen(String code, String name, String original, int group, String status) throws SQLException {
        exec("insert into specimen (code, taxon_name, original_taxon_name, access_group, status, subfamily, genus, species, bioregion) values ("
            + q(code) + ", " + q(name) + ", " + q(original) + ", " + group + ", " + q(status) + ", 'x', 'x', 'x', 'Afrotropical')");
    }

    private Map<Integer, SpellingHistory.Name> file(String... lines) throws Exception {
        File f = File.createTempFile("worldants", ".txt");
        try (Writer w = new OutputStreamWriter(new FileOutputStream(f), StandardCharsets.UTF_8); PrintWriter p = new PrintWriter(w)) {
            p.print("antcat id\tsubfamily\ttribe\tgenus\tsubgenus\tspecies\tsubspecies\tauthor date\tstatus\ttaxonomic history html\n");
            p.print("1\tMyrmicinae\t\tMonomorium\t\t\t\tMayr, 1855\tvalid\t\n");   // a genus: no species name
            for (String l : lines) {
                String[] a = l.split("[|]", -1);   // id|genus|species|subspecies|status
                p.print(a[0] + "\tMyrmicinae\t\t" + a[1] + "\t\t" + a[2] + "\t" + a[3] + "\tX, 1900\t" + a[4] + "\t<p>text</p>\tmore\n");
            }
        }
        try { return SpellingHistoryDb.readFile(f.getPath(), "UTF-8"); } finally { f.delete(); }
    }

    private Map<Integer, SpellingHistory.Name> tonight() throws Exception {
        return file("440651|Monomorium|mictile||valid", "2|Pheidole|same||valid", "3|Strumigenys|tragaordhi||valid", "4|Philidris|cordatus|fuscus|valid");
    }

    /** The import: record, then the new names in place of the old. */
    private void importTonight() throws Exception {
        new SpellingHistoryDb(connection).record(tonight(), "2026-11-23");
        exec("delete from taxon where antcat = 1");
        taxon(440651, "monomorium", "mictile", null, "valid");
        taxon(2, "pheidole", "same", null, "valid");
        taxon(3, "strumigenys", "tragaordhi", null, "valid");
        taxon(4, "philidris", "cordatus", "fuscus", "valid");
    }

    private SpecimenNameUpdate.Summary run(String mode, String spelling) throws SQLException {
        return SpecimenNameUpdate.run(connection, mode, 1000, null, spelling);
    }

    /** D-675: an address with the old spelling opens today's page; a change that is no plain respelling does not. */
    public void testAnOldSpellingInAnAddressIsTodaysName() throws Exception {
        assertNull("no history yet", new SpellingHistoryDb(connection).todaysName("Monomorium mictilis"));
        importTonight();
        SpellingHistoryDb db = new SpellingHistoryDb(connection);
        assertEquals("monomorium mictile", db.todaysName("  Monomorium  mictilis ").key());
        assertNull("today's own spelling", db.todaysName("Monomorium mictile"));
        assertNull("a typing error", db.todaysName("Monomorium mictilus"));
        assertNull("a genus", db.todaysName("Monomorium"));
        assertNull(db.todaysName(null));
        exec("update antcat_spelling_history set decision = 'no' where antcat_id = 440651");
        assertNull("a person said no", db.todaysName("Monomorium mictilis"));
    }

    public void testTheFirstFileIsComparedWithTheNamesAntWebHeld() throws Exception {
        String line = new SpellingHistoryDb(connection).record(tonight(), "2026-11-23");
        assertEquals("spelling history: 3 changes of name recorded, 2 respelling, 1 other (first file: compared with the names AntWeb held)", line);
        assertEquals("monomorium mictilis>monomorium mictile>respelling>2026-11-23",
            one("select concat_ws('>', old_name, new_name, kind, first_seen) from antcat_spelling_history where antcat_id = 440651"));
        assertEquals("4", one("select count(*) from antcat_last_names"));
        // The same file again adds nothing.
        assertTrue(new SpellingHistoryDb(connection).record(tonight(), "2026-11-24").startsWith("spelling history: 0 changes"));
        assertEquals("3", one("select count(*) from antcat_spelling_history"));
    }

    public void testAnIncompleteFileRecordsNothingAndTheNextOneFindsTheChange() throws Exception {
        SpellingHistoryDb db = new SpellingHistoryDb(connection);
        db.record(file("440651|Monomorium|mictilis||valid", "2|Pheidole|same||valid", "3|Strumigenys|tragaordhi||valid", "4|Philidris|cordata|fusca|valid"), "2026-11-20");
        assertTrue(db.record(file("440651|Monomorium|mictile||valid"), "2026-11-21").startsWith("spelling history: STOPPED, nothing recorded"));
        assertEquals("0", one("select count(*) from antcat_spelling_history where antcat_id = 440651"));
        assertEquals("4", one("select count(*) from antcat_last_names where antcat_id > 0"));
        db.record(tonight(), "2026-11-22");
        assertEquals("2026-11-22", one("select first_seen from antcat_spelling_history where antcat_id = 440651"));
    }

    public void testSpecimensFollowTheSpellingAndKeepTheUploadedName() throws Exception {
        specimen("sam0001", OLD, null, 12, "valid");
        specimen("sam0002", OLD, "myrmicinaemonomorium older", 12, "valid");
        specimen("sam0003", "myrmicinaestrumigenys traegaordhi", null, 12, "valid");   // held: not an ending
        specimen("sam0004", "myrmicinaepheidole same", null, 12, "valid");
        specimen("sam0005", "myrmicinaepheidole nevernamed", null, 12, "unrecognized");
        specimen("jtl0001", "myrmicinaephilidris cordata fusca", null, 7, "valid");
        importTonight();
        SpecimenNameUpdate.Summary s = run(SpecimenNameUpdate.APPLY, SpecimenNameUpdate.APPLY);
        assertEquals(s.line(), 2, s.spellingSpecimens);
        assertEquals(1, s.spellingHeldSpecimens);
        assertEquals(NEW + ">" + OLD + ">valid>monomorium>mictile", one("select concat_ws('>', taxon_name, original_taxon_name, status, genus, species) from specimen where code = 'sam0001'"));
        assertEquals("myrmicinaephilidris cordatus fuscus>myrmicinaephilidris cordata fusca", one("select concat_ws('>', taxon_name, original_taxon_name) from specimen where code = 'jtl0001'"));
        assertEquals("myrmicinaestrumigenys traegaordhi", one("select taxon_name from specimen where code = 'sam0003'"));
        assertEquals("myrmicinaepheidole nevernamed", one("select taxon_name from specimen where code = 'sam0005'"));
        assertEquals("changed>440651>spelling as in AntCat: Monomorium mictilis is now Monomorium mictile, in the AntCat file of 2026-11-23",
            one("select concat_ws('>', mode, antcat_id, reason) from specimen_name_update where code = 'sam0001'"));
        // Another night: nothing moves again or back.
        assertEquals(0, run(SpecimenNameUpdate.APPLY, SpecimenNameUpdate.APPLY).specimens);
        // A person says yes to the held one: it follows the next night.
        exec("update antcat_spelling_history set decision = 'yes' where antcat_id = 3");
        run(SpecimenNameUpdate.APPLY, SpecimenNameUpdate.APPLY);
        assertEquals("myrmicinaestrumigenys tragaordhi", one("select taxon_name from specimen where code = 'sam0003'"));
    }

    public void testASecondRespellingIsFollowedFromTheUploadedName() throws Exception {
        specimen("sam0001", OLD, null, 12, "valid");
        importTonight();
        run(SpecimenNameUpdate.APPLY, SpecimenNameUpdate.APPLY);
        new SpellingHistoryDb(connection).record(file("440651|Monomorium|mictila||valid", "2|Pheidole|same||valid", "3|Strumigenys|tragaordhi||valid", "4|Philidris|cordatus|fuscus|valid"), "2026-12-01");
        exec("delete from taxon where antcat_id = 440651");
        taxon(440651, "monomorium", "mictila", null, "valid");
        run(SpecimenNameUpdate.APPLY, SpecimenNameUpdate.APPLY);
        assertEquals("myrmicinaemonomorium mictila>" + OLD, one("select concat_ws('>', taxon_name, original_taxon_name) from specimen where code = 'sam0001'"));
    }

    public void testReportListsAndMovesNothingWhileOtherChangesAreApplied() throws Exception {
        specimen("sam0001", OLD, null, 12, "valid");
        importTonight();
        SpecimenNameUpdate.Summary s = run(SpecimenNameUpdate.APPLY, SpecimenNameUpdate.REPORT);
        assertEquals(0, s.specimens);
        assertTrue(s.line(), s.line().contains("listed only, AntCat respelled the name: 1"));
        assertEquals(OLD, one("select taxon_name from specimen where code = 'sam0001'"));
        assertEquals("would_change>" + NEW, one("select concat_ws('>', mode, new_name) from specimen_name_update where code = 'sam0001'"));
    }

    public void testOffReadsNothingAndCreatesNoTable() throws Exception {
        specimen("sam0001", OLD, null, 12, "valid");
        exec("delete from taxon where antcat_id = 440651");
        SpecimenNameUpdate.Summary s = run(SpecimenNameUpdate.APPLY, SpecimenNameUpdate.OFF);
        assertEquals(0, s.specimens);
        assertFalse(new SpellingHistoryDb(connection).tablesExist());
        assertEquals(OLD, one("select taxon_name from specimen where code = 'sam0001'"));
        Properties p = new Properties();
        assertEquals(SpecimenNameUpdate.OFF, SpellingHistoryDb.mode(p));
        p.setProperty("spelling", "report  # listed only");
        assertEquals(SpecimenNameUpdate.REPORT, SpellingHistoryDb.mode(p));
        p.setProperty("spelling", "on");
        assertEquals(SpecimenNameUpdate.OFF, SpellingHistoryDb.mode(p));
    }

    public void testTheUploadRuleFilesAnOldSpellingUnderTodaysName() throws Exception {
        importTonight();
        CurrentValidNameRule.Lookup with = CurrentValidNameRule.plainLookup(connection, new SpellingHistoryDb(connection).index());
        CurrentValidNameRule.Result r = CurrentValidNameRule.decide(OLD, with);
        assertEquals("REPLACE " + NEW + " (valid) uploaded:" + OLD, r.toString());
        assertNotNull(r.respelling);
        assertEquals(CurrentValidNameRule.Kind.NOT_IN_ANTCAT, CurrentValidNameRule.decide(OLD, CurrentValidNameRule.plainLookup(connection)).kind);
        assertEquals(CurrentValidNameRule.Kind.NOT_IN_ANTCAT, CurrentValidNameRule.decide("myrmicinaestrumigenys traegaordhi", with).kind);
    }

    // ------------------------------------------------ Brian Fisher's six conditions of 24 Dec 2026, 15:38

    private String filed(String code) throws SQLException {
        return one("select concat_ws('>', taxon_name, coalesce(original_taxon_name, '')) from specimen where code = '" + code + "'");
    }

    private void apply() throws SQLException { run(SpecimenNameUpdate.APPLY, SpecimenNameUpdate.APPLY); }

    /** 1. A reversal is followed: mictilis, then mictile, then mictilis again. */
    public void testCondition1AReversalIsFollowed() throws Exception {
        specimen("sam0001", OLD, null, 12, "valid");           // uploaded under the first spelling
        importTonight();
        specimen("sam0002", NEW, null, 12, "valid");           // uploaded under the second
        apply();
        assertEquals(NEW + ">" + OLD, filed("sam0001"));
        new SpellingHistoryDb(connection).record(file("440651|Monomorium|mictilis||valid", "2|Pheidole|same||valid", "3|Strumigenys|tragaordhi||valid", "4|Philidris|cordatus|fuscus|valid"), "2027-01-10");
        exec("delete from taxon where antcat_id = 440651");
        taxon(440651, "monomorium", "mictilis", null, "valid");
        apply();
        assertEquals(OLD + ">", filed("sam0001"));             // back to its own uploaded name
        assertEquals(OLD + ">" + NEW, filed("sam0002"));
        assertEquals(0, run(SpecimenNameUpdate.APPLY, SpecimenNameUpdate.APPLY).specimens);
    }

    /** 2 and 3. A new upload under the old spelling does not undo it; another identification takes precedence. */
    public void testConditions2And3AnUploadAfterTheReconciliation() throws Exception {
        specimen("sam0001", OLD, null, 12, "valid");
        importTonight();
        apply();
        // the curator uploads again, the same old spelling (the upload replaces the record): the upload's own rule
        CurrentValidNameRule.Result again = CurrentValidNameRule.decide(OLD, CurrentValidNameRule.plainLookup(connection, new SpellingHistoryDb(connection).index()));
        assertEquals("REPLACE " + NEW + " (valid) uploaded:" + OLD, again.toString());
        exec("delete from specimen");
        specimen("sam0001", OLD, null, 12, "unrecognized");    // and if the file was loaded without it, the night does it
        apply();
        assertEquals(NEW + ">" + OLD, filed("sam0001"));
        // another identification
        exec("delete from specimen");
        specimen("sam0001", "myrmicinaepheidole same", null, 12, "valid");
        assertEquals(0, run(SpecimenNameUpdate.APPLY, SpecimenNameUpdate.APPLY).specimens);
        assertEquals("myrmicinaepheidole same>", filed("sam0001"));
    }

    /** 4. A homonym decided for one specimen is no rule for the name, and ends with another identification. */
    public void testCondition4ADecisionForOneSpecimenIsNoRule() throws Exception {
        importTonight();
        String mutica = "myrmicinaepheidole mutica";
        specimen("fmnh1", mutica, null, 9, "unrecognized");
        specimen("fmnh2", mutica, null, 9, "unrecognized");    // the same name, not decided
        exec("insert into specimen_name_decision (code, old_name, antcat_id, decided_by, decided_on) values ('fmnh1', 'pheidole mutica', 2, 'Brian Fisher', '2026-12-24')");
        SpecimenNameUpdate.Summary report = run(SpecimenNameUpdate.APPLY, SpecimenNameUpdate.REPORT);
        assertEquals(1, report.spellingSpecimens);
        assertEquals(mutica + ">", filed("fmnh1"));
        apply();
        assertEquals("myrmicinaepheidole same>" + mutica, filed("fmnh1"));
        assertEquals(mutica + ">", filed("fmnh2"));
        assertEquals("changed>2>name used for more than one species: here Pheidole mutica is Pheidole same, by a decision for this specimen", one("select concat_ws('>', mode, antcat_id, reason) from specimen_name_update where code = 'fmnh1'"));
        assertEquals(0, run(SpecimenNameUpdate.APPLY, SpecimenNameUpdate.APPLY).specimens);
        CurrentValidNameRule.Lookup lookup = CurrentValidNameRule.plainLookup(connection, new SpellingHistoryDb(connection).index());
        assertEquals("no rule for an upload", CurrentValidNameRule.Kind.NOT_IN_ANTCAT, CurrentValidNameRule.decide(mutica, lookup).kind);
        exec("update specimen set taxon_name = '" + NEW + "', original_taxon_name = null where code = 'fmnh1'");
        assertEquals(0, run(SpecimenNameUpdate.APPLY, SpecimenNameUpdate.APPLY).specimens);
        assertEquals(NEW + ">", filed("fmnh1"));
    }

    /** A historical concept (a species since divided) is a category of its own; nobody looked at the specimen again. */
    public void testAHistoricalConceptSaysThatTheSpecimenWasNotReexamined() throws Exception {
        importTonight();
        specimen("fmnh4", "myrmicinaepheidole abdominalis", null, 21, "unrecognized");
        exec("insert into specimen_name_decision (code, old_name, antcat_id, decided_by, decided_on, note) values ('fmnh4', 'pheidole abdominalis', 2, 'Brian Fisher', '2026-12-24', 'historical taxonomic concept; ...')");
        apply();
        assertEquals("myrmicinaepheidole same>myrmicinaepheidole abdominalis", filed("fmnh4"));
        assertEquals("historical species concept, since divided: here Pheidole abdominalis is Pheidole same, by a decision for this specimen (not reexamined)",
            one("select reason from specimen_name_update where code = 'fmnh4'"));
    }

    /** Lists keep names that no specimen has: they follow the same rules, with their source and the curators' removals. */
    public void testListsWithoutSpecimensFollowTheSpelling() throws Exception {
        importTonight();
        exec("insert into proj_taxon values ('atolants', '" + OLD + "', 'curator'), ('worldants', '" + OLD + "', 'worldants')");
        exec("insert into geolocale_taxon values (1, '" + OLD + "', 'literature'), (1, '" + NEW + "', 'specimen'), (2, '" + OLD + "', 'antwiki'), (3, 'myrmicinaepheidole mutica', 'curator')");
        exec("insert into geolocale_taxon_dispute values (2, '" + OLD + "', 'curator')");
        exec("insert into museum_taxon values ('SAMC', '" + OLD + "')");
        exec("insert into specimen_name_decision (code, old_name, antcat_id, decided_by, decided_on) values ('fmnh1', 'pheidole mutica', 2, 'Brian Fisher', '2026-12-24')");
        SpecimenNameUpdate.Summary report = run(SpecimenNameUpdate.APPLY, SpecimenNameUpdate.REPORT);
        assertEquals("report counts and moves nothing", OLD, one("select taxon_name from proj_taxon where project_name = 'atolants'"));
        assertTrue(report.line(), report.line().contains("list entries under an old spelling: "));
        SpecimenNameUpdate.Summary s = run(SpecimenNameUpdate.APPLY, SpecimenNameUpdate.APPLY);
        assertTrue(s.line(), s.line().contains("; list entries moved to AntCat's spelling: 3; list entries left, a curator removed the name there: 1"));
        assertEquals(NEW + ">curator", one("select concat_ws('>', taxon_name, source) from proj_taxon where project_name = 'atolants'"));
        assertEquals("the list of all AntCat names is not edited", OLD, one("select taxon_name from proj_taxon where project_name = 'worldants'"));
        assertEquals("one entry, and the publication stays its source", NEW + ">literature", one("select group_concat(concat_ws('>', taxon_name, source)) from geolocale_taxon where geolocale_id = 1"));
        assertEquals("a curator's removal is respected", OLD, one("select taxon_name from geolocale_taxon where geolocale_id = 2"));
        assertEquals(NEW, one("select taxon_name from geolocale_taxon_dispute where geolocale_id = 2"));
        assertEquals("a homonym moves no list", "myrmicinaepheidole mutica", one("select taxon_name from geolocale_taxon where geolocale_id = 3"));
        assertEquals(NEW, one("select taxon_name from museum_taxon"));
        assertFalse(run(SpecimenNameUpdate.APPLY, SpecimenNameUpdate.APPLY).line().contains("list entries moved"));
    }

    /** 5. A second run without new data changes nothing, and writes no line. */
    public void testCondition5ASecondRunChangesNothing() throws Exception {
        specimen("sam0001", OLD, null, 12, "valid");
        specimen("jtl0001", "myrmicinaephilidris cordata fusca", null, 7, "valid");
        importTonight();
        apply();
        assertEquals("2", one("select count(*) from specimen_name_update where mode = 'changed'"));
        SpecimenNameUpdate.Summary s = run(SpecimenNameUpdate.APPLY, SpecimenNameUpdate.APPLY);
        assertEquals(0, s.specimens);
        assertEquals(0, s.spellingSpecimens);
        assertEquals("2", one("select count(*) from specimen_name_update where mode = 'changed'"));
    }

    /** 6. An incomplete or unexpectedly changed file: nothing moves, the run says why, the next good file goes on. */
    public void testCondition6ABadFileStopsAndReports() throws Exception {
        specimen("sam0001", OLD, null, 12, "valid");
        importTonight();
        SpellingHistoryDb db = new SpellingHistoryDb(connection);
        assertTrue(db.record(file("440651|Monomorium|mictile||valid"), "2026-11-24").contains("STOPPED"));
        SpellingHistoryDb.stop(null);   // as after a restart of AntWeb: the stop is kept in the database
        SpecimenNameUpdate.Summary s = run(SpecimenNameUpdate.APPLY, SpecimenNameUpdate.APPLY);
        assertEquals(0, s.specimens);
        assertTrue(s.line(), s.line().contains("OLD SPELLINGS NOT FOLLOWED in this run: the AntCat file looks incomplete"));
        assertEquals(OLD + ">", filed("sam0001"));
        db.record(tonight(), "2026-11-25");
        assertNull(SpellingHistoryDb.stopped());
        apply();
        assertEquals(NEW + ">" + OLD, filed("sam0001"));
        // more changes of name in one file than ever before
        String[] a = new String[1200], b = new String[1200];
        for (int i = 0; i < a.length; i++) { a[i] = (1000 + i) + "|Pheidole|alb" + i + "a||valid"; b[i] = (1000 + i) + "|Pheidole|alb" + i + "us||valid"; }
        exec("delete from antcat_last_names");
        exec("delete from taxon");
        db.record(file(a), "2026-12-01");
        assertTrue(db.record(file(b), "2026-12-02").contains("changed unexpectedly (1200 names changed in one file"));
        assertEquals("0", one("select count(*) from antcat_spelling_history where first_seen = '2026-12-02'"));
        db.record(file(a), "2026-12-03");
    }

    // ------------------------------------------------ the curator chooses the species of a shared name (D-693)

    private static final String DUPLA = "myrmicinaepheidole dupla";

    private static org.calacademy.antweb.upload.SharedNames dupla() {
        String[] same = {"Pheidole same", "Mayr, 1870"}, other = {"Strumigenys tragaordhi", "Forel, 1912"};
        StringBuilder f = new StringBuilder("antcat id\tsubfamily\ttribe\tgenus\tsubgenus\tspecies\tsubspecies\tauthor date\tauthor date html\tauthors\tyear\tstatus\tavailable\tcurrent valid name\n");
        int id = 90;
        for (String[] v : new String[][] {same, other})
            f.append(id++).append("\tMyrmicinae\t\tPheidole\t\tdupla\t\t").append(v[1]).append("\t").append(v[1]).append("\t\t\tobsolete combination\tTRUE\t").append(v[0]).append("\n");
        try { return org.calacademy.antweb.upload.SharedNames.fromExport(new java.io.StringReader(f.toString())); } catch (java.io.IOException e) { throw new RuntimeException(e); }
    }

    private String nowUnder(String code) throws SQLException {
        return one("select concat_ws('|', taxon_name, coalesce(original_taxon_name, '')) from specimen where code = '" + code + "'");
    }

    public void testTheCuratorsChoiceMovesOnlyTheChosenSpecimensAndCanBeTakenBack() throws Exception {
        importTonight();
        exec("alter table specimen add column determinedby varchar(64)");
        exec("insert into taxon (taxon_name, taxarank, status, current_valid_name, family, subfamily, genus, species, antcat_id, antcat) values ('" + DUPLA
            + "', 'species', 'obsolete combination', 'myrmicinaepheidole same', 'formicidae', 'myrmicinae', 'pheidole', 'dupla', 90, 1)");
        for (String code : new String[] {"d1", "d2", "d3"}) specimen(code, DUPLA, null, 8, "obsolete combination");
        specimen("e1", DUPLA, null, 9, "obsolete combination");   // another group's
        org.calacademy.antweb.upload.SharedNames shared = dupla();
        org.calacademy.antweb.upload.SharedNameChoices choices = new org.calacademy.antweb.upload.SharedNameChoices(connection);
        assertEquals("two species", 2, choices.choices(shared, DUPLA).size());
        assertEquals(3, choices.choices(shared, DUPLA).get(1).antcatId);

        assertEquals("not one of the name's species", 0, choices.save(8, shared, DUPLA, null, 440651, "Curator"));
        assertEquals("only this group's ticked specimen", 1, choices.save(8, shared, DUPLA, java.util.List.of("D1", "e1", "nothere"), 3, "Curator"));
        SpecimenNameUpdate.run(connection, "apply", 1000, shared, "apply");
        assertEquals("myrmicinaestrumigenys tragaordhi|" + DUPLA, nowUnder("d1"));
        for (String code : new String[] {"d2", "d3", "e1"}) assertEquals("held as before", DUPLA + "|", nowUnder(code));
        assertEquals("the chosen one is no longer listed as waiting", "d2,d3,e1",
            one("select group_concat(code order by code) from specimen_name_update where mode = '" + SpecimenNameUpdate.SHARED + "'"));
        SpecimenNameUpdate.run(connection, "apply", 1000, shared, "apply");
        assertEquals("it stays", "myrmicinaestrumigenys tragaordhi|" + DUPLA, nowUnder("d1"));

        assertEquals("all, then not sure", 3, choices.save(8, shared, DUPLA, null, 2, "Curator"));
        SpecimenNameUpdate.run(connection, "apply", 1000, shared, "apply");
        for (String code : new String[] {"d1", "d2", "d3"}) assertEquals("myrmicinaepheidole same|" + DUPLA, nowUnder(code));
        assertEquals(DUPLA + "|", nowUnder("e1"));
        assertEquals(3, choices.save(8, shared, DUPLA, null, org.calacademy.antweb.upload.SharedNameChoices.TAKEN_BACK, "Curator"));
        SpecimenNameUpdate.run(connection, "apply", 1000, shared, "apply");
        for (String code : new String[] {"d1", "d2", "d3"}) assertEquals(DUPLA + "|", nowUnder(code));
        assertEquals("nothing left to take back", 0, choices.save(8, shared, DUPLA, null, 0, "Curator"));

        // the next update forgets the choices taken back: a later move of the name is not undone (review of #542)
        SpecimenNameUpdate.run(connection, "report", 1000, shared, "apply");
        assertEquals("a report changes nothing", "3", one("select count(*) from specimen_name_decision where antcat_id = 0"));
        SpecimenNameUpdate.run(connection, "apply", 1000, shared, "apply");
        assertEquals("0", one("select count(*) from specimen_name_decision where antcat_id = 0"));
        for (String code : new String[] {"d1", "d2", "d3"}) assertEquals(DUPLA + "|", nowUnder(code));
    }

    /**
     * A decided specimen whose old name AntCat calls valid for another species (a homonym, a species since divided) stays
     * where the person placed it: the pass over names leaves it alone (code review of 25 Dec 2026: it went back and forth
     * every night). Also with the spelling history switched off; the other specimens of the name are not touched.
     */
    public void testADecidedSpecimenStaysWhenItsOldNameIsValid() throws Exception {
        importTonight();
        taxon(5, "pheidole", "abdominalis", null, "valid");
        String old = "myrmicinaepheidole abdominalis";
        for (String code : new String[] {"h1", "h2"}) specimen(code, old, null, 21, "valid");
        exec("insert into specimen_name_decision (code, old_name, antcat_id, decided_by, decided_on, note) values ('h1', 'pheidole abdominalis', 2, 'Brian Fisher', '2026-12-24', 'historical taxonomic concept')");
        for (int night = 1; night <= 3; night++) {
            SpecimenNameUpdate.Summary s = run(SpecimenNameUpdate.APPLY, SpecimenNameUpdate.APPLY);
            assertEquals("night " + night, "myrmicinaepheidole same>" + old, filed("h1"));
            assertEquals("night " + night, night == 1 ? 1 : 0, s.specimens);
            assertEquals(old, one("select taxon_name from specimen where code = 'h2'"));
        }
        run(SpecimenNameUpdate.APPLY, SpecimenNameUpdate.OFF);
        assertEquals("spelling=off moves nothing back", "myrmicinaepheidole same>" + old, filed("h1"));
        exec("update specimen set taxon_name = '" + NEW + "', original_taxon_name = '" + OLD + "' where code = 'h1'");
        run(SpecimenNameUpdate.APPLY, SpecimenNameUpdate.APPLY);
        assertEquals("another identification since: the decision is for the old one only", NEW + ">" + OLD, filed("h1"));
    }

    /** The upload asks for the decision of the specimen before any rule for the name, also when that name is valid. */
    public void testTheUploadAsksForTheDecisionFirst() throws Exception {
        SpellingHistory.Name now = new SpellingHistory.Name(2, "myrmicinae", "pheidole", "same", "", "valid");
        String old = "myrmicinaepheidole abdominalis";
        org.calacademy.antweb.upload.CurrentValidNameRule.Result r = org.calacademy.antweb.upload.CurrentValidNameRule.decide(old,
            new org.calacademy.antweb.upload.CurrentValidNameRule.Lookup() {
                public org.calacademy.antweb.upload.CurrentValidNameRule.TaxonRow getTaxon(String n) { return new org.calacademy.antweb.upload.CurrentValidNameRule.TaxonRow("valid", null); }
                public String getCurrentValidTaxonName(String n) { return n; }
                public boolean isHomonym(String n) { return false; }
                public SpellingHistory.Answer chosen(String n) {
                    return new SpellingHistory.Answer(now, new SpellingHistory.Row(2, "pheidole abdominalis", now.key(), null, "valid", SpellingHistory.Kind.OTHER, null, "yes"), null);
                }
            });
        assertEquals("myrmicinaepheidole same", r.taxonName);
        assertEquals(old, r.originalTaxonName);
    }
}
