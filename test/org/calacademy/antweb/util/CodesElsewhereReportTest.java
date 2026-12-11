package test.org.calacademy.antweb.util;

import java.util.*;

import junit.framework.TestCase;

import org.calacademy.antweb.util.CodesElsewhereReport;
import org.calacademy.antweb.util.CodesElsewhereReport.Row;

/**
 * Specimen codes held by other groups (Brian Fisher, 2026-10-20: "list the duplicate entries grouped by the group
 * that holds each code, with CSV per group, so Brian can write each institution to delete records that are now at
 * CAS, especially CASENT codes held by other groups"). No database.
 */
public class CodesElsewhereReportTest extends TestCase {

    private static Row row(String code, int group, String groupName, String taxon) {
        Row r = new Row();
        r.code = code; r.groupId = group; r.groupName = groupName; r.taxonName = taxon;
        r.curators = "Curator " + group; r.created = "2019-05-01";
        return r;
    }

    private static List<Row> rows() {
        return Arrays.asList(row("casent0002", 7, "Univ. Utah", "myrmicinaepheidole x"),
            row("casent0001", 9, "AFRC", "formicinaecamponotus y"),
            row("casent0003", 9, "AFRC", "ponerinaeponera z"));
    }

    public void testPrefixIsLettersOnlyAndDefaultsToCasent() {
        assertEquals("casent", CodesElsewhereReport.parsePrefix(null));
        assertEquals("casent", CodesElsewhereReport.parsePrefix(""));
        assertEquals("fmnhins", CodesElsewhereReport.parsePrefix(" FMNHINS "));
        assertEquals("casent", CodesElsewhereReport.parsePrefix("casent%' or 1=1"));
        assertEquals("casent", CodesElsewhereReport.parsePrefix("c"));
    }

    public void testRowsAreGroupedByHolderSortedByNameThenCode() {
        List<CodesElsewhereReport.HolderList> lists = CodesElsewhereReport.byHolder(rows());
        assertEquals(2, lists.size());
        assertEquals("AFRC", lists.get(0).name);
        assertEquals(Arrays.asList("casent0001", "casent0003"), Arrays.asList(lists.get(0).rows.get(0).code, lists.get(0).rows.get(1).code));
        assertEquals("Univ. Utah", lists.get(1).name);
    }

    public void testCsvOfOneHolderHasHeaderAndItsRowsOnly() {
        String csv = CodesElsewhereReport.csv(rows(), 9, "https://www.antweb.org");
        String[] lines = csv.split("\n");
        assertEquals(CodesElsewhereReport.CSV_HEADER, lines[0]);
        assertEquals(3, lines.length);
        assertTrue(lines[1].startsWith("AFRC,casent0001,"));
        assertTrue(lines[1].contains("https://www.antweb.org/specimen.do?code=casent0001"));
        assertFalse(csv.contains("casent0002"));
        assertEquals("codes_casent_held_by_group_9.csv", CodesElsewhereReport.csvFileName("casent", 9));
        assertEquals("codes_casent_held_by_other_groups.csv", CodesElsewhereReport.csvFileName("casent", null));
    }

    public void testCsvQuotesCommasAndQuotes() {
        Row r = row("casent0009", 3, "Smith, \"J\" collection", "x");
        String line = CodesElsewhereReport.csv(Arrays.asList(r), null, "").split("\n")[1];
        assertTrue(line, line.startsWith("\"Smith, \"\"J\"\" collection\",casent0009,"));
    }

    public void testHtmlNamesTheOwnerCountsAndEscapes() {
        Row bad = row("casent0010", 4, "<b>Group</b>", "x");
        List<Row> all = new ArrayList<>(rows());
        all.add(bad);
        String html = CodesElsewhereReport.html(all, "casent", "California Academy of Sciences", null, "https://www.antweb.org");
        assertTrue(html.contains("4 specimens"));
        assertTrue(html.contains("casent"));
        assertTrue(html.contains("California Academy of Sciences"));
        assertTrue(html.contains("&lt;b&gt;Group&lt;/b&gt;"));
        assertFalse(html.contains("<b>Group</b>"));
        assertTrue(html.contains("Download this list (CSV)"));
        assertTrue(html.contains("Download (CSV)"));   // one per holder
    }

    public void testNoRowsSaysNone() {
        String html = CodesElsewhereReport.html(new ArrayList<>(), "casent", "California Academy of Sciences", null, "");
        assertTrue(html.contains("None: no other group holds a specimen code starting with casent."));
    }
}
