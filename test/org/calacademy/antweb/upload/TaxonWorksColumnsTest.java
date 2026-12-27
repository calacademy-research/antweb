package test.org.calacademy.antweb.upload;

import junit.framework.TestCase;
import org.calacademy.antweb.upload.SpecimenUploadParse;
import org.calacademy.antweb.upload.TaxonWorksColumns;
import org.calacademy.antweb.upload.TaxonWorksNightly;
import org.calacademy.antweb.upload.TaxonWorksTransformer;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;

/**
 * The columns of the TaxonWorks export against what AntWeb reads (docs/decisions.md D-678), with a representative
 * export: fixtures/taxonworks-export-2026-12.tsv has the 93 columns of the export of 2026-12-24, in their order and
 * with their exact names, every one filled (invented records). Run with -Dantweb.test=<the test/ folder>.
 */
public class TaxonWorksColumnsTest extends TestCase {

    private static final String CO = "TW:DataAttribute:CollectionObject:", CE = "TW:DataAttribute:CollectingEvent:";
    private static final String LABEL = "type of Formica nitida Razoumowsky, 1789 (historical type label; not type material)";

    private List<List<String>> rows;
    private List<String> header;

    @Override
    protected void setUp() throws Exception {
        Path fixture = Paths.get(System.getProperty("antweb.test", "test"),
            "org/calacademy/antweb/upload/fixtures/taxonworks-export-2026-12.tsv");
        rows = new ArrayList<>();
        for (String line : Files.readAllLines(fixture, StandardCharsets.UTF_8)) {
            rows.add(new ArrayList<>(Arrays.asList(line.split("\t", -1))));
        }
        header = rows.get(0);
    }

    private TaxonWorksTransformer t;
    private String error;
    private List<String> out;

    private void convert() throws Exception {
        Path dir = Files.createTempDirectory("twcolumns");
        Path in = dir.resolve("data.tsv"), to = dir.resolve("out.txt");
        List<String> lines = new ArrayList<>();
        for (List<String> row : rows) lines.add(String.join("\t", row));
        Files.write(in, lines, StandardCharsets.UTF_8);
        t = new TaxonWorksTransformer();
        error = t.transformFile(in, to);
        out = Files.readAllLines(to, StandardCharsets.UTF_8);
    }

    private String value(int row, String column) {
        int i = Arrays.asList(out.get(0).split("\t", -1)).indexOf(column);
        assertTrue("no column " + column, i >= 0);
        return out.get(row).split("\t", -1)[i];
    }

    private void drop(String column) {
        int i = header.indexOf(column);
        assertTrue(column, i >= 0);
        for (List<String> row : rows) row.remove(i);
    }

    private void rename(String column, String name) {
        header.set(header.indexOf(column), name);
    }

    public void testTheExportOfDecember2026IsCompleteAndGivesNoWarning() throws Exception {
        assertEquals(93, header.size());
        convert();
        assertNull(error, error);
        assertEquals(Collections.emptyList(), t.getColumnWarnings());
        assertNull(TaxonWorksNightly.columnAlert(t.getColumnWarnings()));
    }

    /** Every column stands in exactly one list, and the lists name no column the export does not have. */
    public void testEveryColumnIsInOneList() {
        List<String> all = new ArrayList<>(TaxonWorksColumns.READ);
        all.addAll(TaxonWorksColumns.READ_OPTIONAL);
        all.addAll(TaxonWorksColumns.NOT_READ.keySet());
        assertEquals(new TreeSet<>(header), new TreeSet<>(all));
        assertEquals("a column in two lists", new HashSet<>(all).size(), all.size());
    }

    /** What is read arrives, each value in its column. */
    public void testThePopulatedValuesArrive() throws Exception {
        convert();
        String[][] expected = {{"SpecimenCode", "TEST0000001"}, {"DeterminedBy", "A. Tester"}, {"DateDetermined", "2024-06-01"},
            {"LifeStageSex", "1 worker"}, {"Medium", "pin"}, {"PreparedBy", "C. Preparator"}, {"DatePrepared", "2024-03-01"},
            {"LocatedAt", "CASC"}, {"TypeStatus", LABEL}, {"SpecimenNotes", "left antenna missing"}, {"DNANotes", "extraction T1"},
            {"CollectedBy", "B. Collector"}, {"Habitat", "rainforest"}, {"Microhabitat", "rotten log"}, {"Method", "hand collecting"},
            {"CollectionNotes", "rain in the night"}, {"LocalityName", "Test Forest, 5 km N"}, {"LocalityCode", "TST"},
            {"Adm1", "Alaotra-Mangoro"}, {"Adm2", "Moramanga"}, {"Country", "Madagascar"}, {"LocLatitude", "-18.9"},
            {"LocLongitude", "48.4"}, {"BiogeographicRegion", "Malagasy"}, {"LocalityNotes", "near the river"},
            {"ElevationMaxError", "10"}, {"[Species]Genus", "Camponotus"}, {"SpeciesName", "maculatus"}, {"Subspecies", "testensis"},
            {"SpeciesGroup", "maculatus group"}, {"Subfamily", "Formicinae"}, {"Family", "Formicidae"}, {"Order", "Hymenoptera"},
            {"Class", "Insecta"}, {"Phylum", "Arthropoda"}, {"Kingdom", "Animalia"}, {"LocXYAccuracy", "50 m"},
            {"taxonworks_co_id", "9101"}, {"datecollectedstart", "2024-01-02"}, {"datecollectedend", "2024-01-05"},
            {"elevation", "100 - 250"}, {"ownedby", "CASC"}, {"collectioncode", "TST001"},
            {"previousDeterminations", "Camponotus sp. A. Tester 2023"}, {"NameAuthorYear", "Forel, 1912"}};
        Set<String> checked = new TreeSet<>();
        for (String[] e : expected) {
            assertEquals(e[0], e[1], value(1, e[0]));
            checked.add(e[0]);
        }
        assertEquals("every output column is checked", new TreeSet<>(Arrays.asList(out.get(0).split("\t", -1))), checked);
        assertEquals("TaxonWorks' own type material wins", "paratype of Camponotus maculatus testensis", value(2, "TypeStatus"));
        assertFalse("a column in NOT_READ is written", String.join("\n", out).contains("unread "));
    }

    /** The columns written are specimen columns; only the preparator and the date of preparation have no column of
     *  their own (they are kept in the specimen's other fields). */
    public void testTheWrittenColumnsAreSpecimenColumns() throws Exception {
        convert();
        Set<String> without = new TreeSet<>();
        for (String c : out.get(0).split("\t", -1)) if (SpecimenUploadParse.specimenColumnForHeader(c) == null) without.add(c);
        without.removeAll(Arrays.asList("LocLatitude", "LocLongitude", "elevation", "NameAuthorYear"));   // read by the parse itself
        assertEquals(new TreeSet<>(Arrays.asList("DatePrepared", "PreparedBy")), without);
    }

    /** The list of required columns is what the conversion needs: without any one of them it stops, and says which. */
    public void testWithoutARequiredColumnTheFileIsRefusedAndNamed() throws Exception {
        for (String c : TaxonWorksColumns.READ) {
            setUp();
            drop(c);
            convert();
            assertNotNull("loaded without " + c, error);
            assertTrue(c, t.isRequiredColumnMissing());
            assertEquals(List.of("Column " + c + " is missing. The file cannot be loaded without it."), t.getColumnWarnings());
        }
    }

    public void testAnOptionalColumnThatDisappearsIsAWarning() throws Exception {
        for (String c : TaxonWorksColumns.READ_OPTIONAL) {
            setUp();
            drop(c);
            convert();
            assertNull(error, error);
            assertEquals(List.of("Column " + c + " is missing. Its values are not loaded."), t.getColumnWarnings());
        }
    }

    public void testAColumnThatIsNotReadMayDisappear() throws Exception {
        for (String c : TaxonWorksColumns.NOT_READ.keySet()) {
            setUp();
            drop(c);
            convert();
            assertNull(error, error);
            assertEquals(c, Collections.emptyList(), t.getColumnWarnings());
        }
    }

    /** The fault of 24 December: another spelling of VerbatimTypeStatus. It is read, and it is said. */
    public void testOtherCapitalsOfVerbatimTypeStatus() throws Exception {
        rename(CO + "VerbatimTypeStatus", CO + "verbatimTypeStatus");
        convert();
        assertEquals(LABEL, value(1, "TypeStatus"));
        assertEquals(List.of("Column " + CO + "VerbatimTypeStatus is now written " + CO + "verbatimTypeStatus. It is still read."),
            t.getColumnWarnings());
    }

    public void testARenamedColumnIsNamed() throws Exception {
        rename(CE + "Microhabitat", CE + "micro_habitat");
        convert();
        assertNotNull(error);
        assertEquals(List.of("Column " + CE + "Microhabitat is missing (its new name may be " + CE
            + "micro_habitat). The file cannot be loaded without it."), t.getColumnWarnings());
        setUp();
        rename("previousIdentifications", "TW:Internal:previous_identifications");
        convert();
        assertNull(error, error);
        assertEquals(1, t.getColumnWarnings().size());
        assertTrue(t.getColumnWarnings().get(0), t.getColumnWarnings().get(0).contains("(its new name may be TW:Internal:previous_identifications)"));
    }

    public void testANewColumnIsAWarning() throws Exception {
        rows.get(0).add(CO + "Colour");
        rows.get(1).add("red");
        rows.get(2).add("");
        convert();
        assertNull(error, error);
        assertEquals(List.of("Column " + CO + "Colour is new and is not read."), t.getColumnWarnings());
        assertEquals("TaxonWorks export columns: Column " + CO + "Colour is new and is not read.",
            TaxonWorksNightly.columnAlert(t.getColumnWarnings()));
    }

    /** D-684: a column that had values and has none is said once, with both numbers; an empty one never again. */
    public void testAColumnThatLostItsValuesIsSaidOnce() throws Exception {
        Path dir = Files.createTempDirectory("twcolumns");
        String notes = CE + "LocalityNotes";
        convert();
        int before = t.getFilledByColumn().get(notes);
        assertTrue("" + before, before > 0);
        assertEquals("the first file: nothing to compare with", Collections.emptyList(), news(dir));
        int i = header.indexOf(notes);
        rows.get(1).set(i, "");
        rows.get(2).set(i, " ");
        convert();
        assertNull(error, error);
        assertEquals(List.of("Column " + notes + " is empty: 0 records have a value; in the last file " + before + " had one."), news(dir));
        assertEquals("the next night: not repeated", Collections.emptyList(), news(dir));
    }

    /** A missing optional column and a new one are said once, and again when they come back after having gone. */
    public void testAStandingWarningIsNotRepeated() throws Exception {
        Path dir = Files.createTempDirectory("twcolumns");
        drop("previousIdentifications");
        convert();
        List<String> missing = List.of("Column previousIdentifications is missing. Its values are not loaded.");
        assertEquals(missing, news(dir));
        assertEquals(Collections.emptyList(), news(dir));
        setUp();
        convert();
        assertEquals(Collections.emptyList(), news(dir));
        drop("previousIdentifications");
        convert();
        assertEquals("it had come back", missing, news(dir));
    }

    /** A refused file says its reason every time and does not replace the numbers of the last good one. */
    public void testARefusedFileIsSaidEveryTimeAndNotKept() throws Exception {
        Path dir = Files.createTempDirectory("twcolumns");
        convert();
        news(dir);
        byte[] kept = Files.readAllBytes(dir.resolve("taxonworksColumns.properties"));
        drop("catalogNumber");
        convert();
        for (int n = 0; n < 2; n++) assertEquals(1, TaxonWorksNightly.columnNews(t.getColumnWarnings(), null, dir).size());
        assertTrue(Arrays.equals(kept, Files.readAllBytes(dir.resolve("taxonworksColumns.properties"))));
    }

    /** A record without its code is not loaded, and is named by its TaxonWorks number. */
    public void testARecordWithoutACodeIsNotLoadedAndIsNamed() throws Exception {
        rows.get(1).set(header.indexOf("catalogNumber"), " ");
        convert();
        assertNull(error, error);
        assertEquals("the header and the other record", 2, out.size());
        assertEquals(List.of("1 record has no catalogNumber and cannot be loaded (TaxonWorks collection object 9101)."), t.getColumnWarnings());
    }

    private List<String> news(Path dir) {
        return TaxonWorksNightly.columnNews(t.getColumnWarnings(), t.getFilledByColumn(), dir);
    }
}
