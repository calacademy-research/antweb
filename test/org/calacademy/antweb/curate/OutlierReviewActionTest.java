package test.org.calacademy.antweb.curate;

import java.sql.Timestamp;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntFunction;

import junit.framework.TestCase;

import org.calacademy.antweb.curate.OutlierReviewAction;
import org.calacademy.antweb.home.OutlierAnswerDb;
import org.calacademy.antweb.home.OutlierReviewDb;
import org.calacademy.antweb.home.OutlierReviewDb.Filter;
import org.calacademy.antweb.home.OutlierReviewDb.Options;
import org.calacademy.antweb.home.OutlierReviewDb.Row;

/**
 * The page "Possible distribution outliers" (possibleOutliers.do, OutlierReviewAction; Brian Fisher, proposal of
 * 2026-12-11): the HTML of its rows (every value escaped, the links, the answer form on open rows only, no group
 * column for curators), the download, the filter form and what a request may ask for. No database: the data is
 * OutlierReviewDbTest's.
 */
public class OutlierReviewActionTest extends TestCase {

    private static final String CSRF = "<input type=\"hidden\" name=\"_csrf\" value=\"TOKEN\">";
    private static final IntFunction<String> WHO = id -> id == 7 ? "ana <b>" : "login " + id;

    private static Row row(String taxonName, String place, Integer km, String... codes) {
        Row r = new Row();
        r.taxonName = taxonName;
        r.place = place;
        r.reason = km == null ? "only in bioregion" : "far";
        r.km = km;
        r.nearestCode = km == null ? null : "casent0000001";
        r.country = "United States";
        r.bioregion = "Nearctic";
        if (km != null) { r.lat = 25.76; r.lon = -80.68; }
        r.codes.addAll(Arrays.asList(codes));
        r.groups.add(1);
        return r;
    }

    private static int count(String text, String part) {
        int n = 0;
        for (int at = text.indexOf(part); at >= 0; at = text.indexOf(part, at + 1)) n++;
        return n;
    }

    public void testAnOpenRowHasItsLinksAndTheAnswerForm() {
        Row r = row("myrmicinaeaphaenogaster occidentalis", "25.76000,-80.68000", 3912, "casent8364515", "a&b #1");
        String html = OutlierReviewAction.rowsHtml(List.of(r), 1, false, new Filter(), CSRF, WHO);
        assertTrue(html, html.contains("<table class=\"aw-table\" id=\"possible-outliers-list\">"));
        assertTrue("the answer stands beside the species, in view without scrolling sideways (28 Dec 2026)", html.contains("<tr><th>Species</th><th>Answer</th><th>Country</th>"));
        assertTrue(html.indexOf("outlier-answer") < html.indexOf("<td>25.76, -80.68</td>"));
        assertTrue("the species as it reads, in italics", html.contains("<td><i>Aphaenogaster occidentalis</i> <a href=\""));
        assertTrue("the species map", html.contains("/bigMap.do?taxonName=myrmicinaeaphaenogaster+occidentalis\">Map</a>"));
        assertTrue(html, html.contains("/specimen.do?code=casent8364515\">casent8364515</a>"));
        assertTrue("a code is URL-encoded in the link and escaped in the text", html.contains("/specimen.do?code=a%26b+%231\">a&amp;b #1</a>"));
        assertTrue(html, html.contains("<td>3,912 km</td>"));
        assertTrue("the nearest record", html.contains("/specimen.do?code=casent0000001\">casent0000001</a>"));
        assertTrue(html, html.contains("<td>25.76, -80.68</td>"));
        assertTrue(html, html.contains("<td class=\"aw-num\">2</td>"));
        assertFalse("a curator sees no group column", html.contains("<th>Group</th>"));
        // the form: POST, the token, the species and place, the three answers, the note
        assertEquals(1, count(html, "<form method=\"post\""));
        assertTrue(html, html.contains("/possibleOutliers.do\" class=\"aw-form outlier-answer\">" + CSRF));
        assertTrue(html, html.contains("<input type=\"hidden\" name=\"taxonName\" value=\"myrmicinaeaphaenogaster occidentalis\">"));
        assertTrue(html, html.contains("<input type=\"hidden\" name=\"place\" value=\"25.76000,-80.68000\">"));
        assertTrue(html, html.contains("<button type=\"submit\" name=\"answer\" value=\"correct\">Correct record</button>"));
        assertTrue(html, html.contains("<button type=\"submit\" name=\"answer\" value=\"wrong\">Wrong identification or place</button>"));
        assertTrue(html, html.contains("<button type=\"submit\" name=\"answer\" value=\"unsure\">Not sure</button>"));
        assertTrue(html, html.contains("name=\"note\" maxlength=\"500\""));
        assertTrue(html, html.contains("id=\"possible-outliers-download\""));
        assertTrue(html, html.contains("/possibleOutliers.do?format=tsv\""));
        assertFalse("no em-dash in the page", html.contains("\u2014"));
    }

    public void testEveryValueIsEscaped() {
        Row r = row("myrmicinaex<script> \"y\"", "none:c\u00f4te d'ivoire<", null, "c<1>");
        r.country = "C\u00f4te d'Ivoire <b>";
        r.bioregion = "A&B";
        r.answer = OutlierAnswerDb.UNSURE;
        r.note = "<i>label</i> \"?\"";
        r.answerLoginId = 7;
        r.answered = Timestamp.valueOf("2026-12-17 10:00:00");
        Filter f = new Filter();
        f.country = "C\u00f4te d'Ivoire <b>";
        String html = OutlierReviewAction.rowsHtml(List.of(r), 1, false, f, CSRF, WHO);
        assertFalse(html, html.contains("<script>"));
        assertFalse(html, html.contains("<b>"  + "\""));
        assertFalse(html, html.contains("<i>label"));
        assertTrue(html, html.contains("X&lt;script&gt; &quot;y&quot;"));
        assertTrue(html, html.contains("<td>C\u00f4te d&#39;Ivoire &lt;b&gt;</td>"));
        assertTrue(html, html.contains("<td>A&amp;B</td>"));
        assertTrue(html, html.contains("name=\"place\" value=\"none:c\u00f4te d&#39;ivoire&lt;\""));
        assertTrue("who answered is escaped too", html.contains("<b>Not sure</b> (ana &lt;b&gt;, 2026-12-17): &lt;i&gt;label&lt;/i&gt; &quot;?&quot;"));
        assertTrue("the reason in place of a distance", html.contains("<td>The species&#39; only specimen of its bioregion</td>"));
        assertTrue("no nearest record", html.contains("<td></td>"));
        assertTrue("not sure is open: the form, with the note to go on from",
            html.contains("value=\"&lt;i&gt;label&lt;/i&gt; &quot;?&quot;\"") && count(html, "<form method=\"post\"") == 1);
        assertTrue("the filter travels with the answer", html.contains("<input type=\"hidden\" name=\"country\" value=\"C\u00f4te d&#39;Ivoire &lt;b&gt;\">"));
        assertTrue("and with the download, URL-encoded", html.contains("?format=tsv&amp;country=C%C3%B4te+d%27Ivoire+%3Cb%3E\""));
        assertFalse("escaped once", html.contains("&amp;amp;") || html.contains("&amp;lt;"));
    }

    public void testAnAnsweredRowHasNoFormAndWrongSaysTheFlagStays() {
        Row correct = row("myrmicinaepheidole a", "1.00000,2.00000", 2000, "c1");
        correct.answer = OutlierAnswerDb.CORRECT;
        correct.answerLoginId = 9;
        correct.answered = Timestamp.valueOf("2026-12-16 09:00:00");
        Row wrong = row("myrmicinaepheidole b", "3.00000,4.00000", 1500, "c2");
        wrong.answer = OutlierAnswerDb.WRONG;
        wrong.note = "label of another vial";
        wrong.answerLoginId = 9;
        wrong.answered = Timestamp.valueOf("2026-12-17 09:00:00");
        Filter f = new Filter();
        f.show = OutlierReviewDb.ANSWERED;
        String html = OutlierReviewAction.rowsHtml(List.of(correct, wrong), 2, false, f, CSRF, WHO);
        assertEquals("forms only on open rows", 0, count(html, "<form"));
        assertFalse(html, html.contains("_csrf"));
        assertTrue(html, html.contains("<b>Correct record</b> (login 9, 2026-12-16)"));
        assertTrue(html, html.contains("<b>Wrong identification or place</b> (login 9, 2026-12-17): label of another vial"
            + "<br>The specimens are red-flagged, also after later uploads, until their name or place is corrected or the answer is reopened."));
        assertEquals("said for wrong only", 1, count(html, "are red-flagged"));
        assertTrue("a morphospecies code is not in italics", html.contains("<i>Pheidole</i> a "));
        assertTrue(html, html.contains("?format=tsv&amp;show=answered\""));
        assertFalse("a curator cannot reopen", html.contains("Reopen"));
        // an administrator reopens an answered row; an open row has no Reopen
        html = OutlierReviewAction.rowsHtml(List.of(correct, wrong), 2, true, f, CSRF, WHO);
        assertEquals("one Reopen form for each answered row", 2, count(html, "value=\"reopen\""));
        assertEquals(2, count(html, CSRF));
        Row open = row("myrmicinaepheidole c", "5.00000,6.00000", 1200, "c3");
        html = OutlierReviewAction.rowsHtml(List.of(open), 1, true, new Filter(), CSRF, WHO);
        assertFalse(html, html.contains("value=\"reopen\""));
    }

    public void testAnAdministratorSeesTheGroupAndManyCodesAreCounted() {
        Row r = row("myrmicinaepheidole megacephala", "1.00000,2.00000", 5000, "c1", "c2", "c3", "c4", "c5", "c6", "c7", "c8");
        r.groups.add(57);
        Filter f = new Filter();
        f.groupId = 57;
        f.taxonName = "myrmicinaepheidole megacephala";
        String html = OutlierReviewAction.rowsHtml(List.of(r), 1, true, f, CSRF, WHO);
        assertTrue(html, html.contains("<th>Group</th>"));
        assertTrue(html, html.contains("<td>Group 1, Group 57</td>"));
        assertEquals("five codes are linked", 5 + 1, count(html, "/specimen.do?code="));
        assertTrue(html, html.contains(">c5</a> and 3 more</td>"));
        assertFalse(html, html.contains(">c6</a>"));
        assertTrue(html, html.contains("<td class=\"aw-num\">8</td>"));
        assertTrue("the group filter goes back with the answer", html.contains("<input type=\"hidden\" name=\"groupId\" value=\"57\">"));
        assertTrue("the species filter under its own name, beside the answer's species",
            html.contains("<input type=\"hidden\" name=\"filterTaxonName\" value=\"myrmicinaepheidole megacephala\">"));
        assertEquals(1, count(html, "name=\"taxonName\""));
    }

    public void testMoreRowsThanThePageShows() {
        java.util.List<Row> rows = new java.util.ArrayList<>();
        for (int i = 0; i < OutlierReviewAction.MAX_ROWS; i++) rows.add(row("myrmicinaepheidole a", i + ".00000,2.00000", 3000 - i, "c" + i));
        assertEquals(500, OutlierReviewAction.MAX_ROWS);
        String html = OutlierReviewAction.rowsHtml(rows, 1234, false, new Filter(), CSRF, WHO);
        assertTrue(html, html.contains("The first 500 of 1,234 places are shown below"));
        assertEquals(500, count(html, "<form method=\"post\""));
        html = OutlierReviewAction.rowsHtml(rows.subList(0, 3), 3, false, new Filter(), CSRF, WHO);
        assertFalse(html, html.contains("are shown below"));
        html = OutlierReviewAction.rowsHtml(List.of(), 0, false, new Filter(), CSRF, WHO);
        assertTrue(html, html.contains("id=\"possible-outliers-none\""));
        assertFalse(html, html.contains("<table"));
    }

    public void testTheDownloadHasEveryColumnOfEveryRow() {
        Row far = row("myrmicinaeaphaenogaster occidentalis", "25.76000,-80.68000", 3912, "c1", "c2", "c3", "c4", "c5", "c6");
        far.groups.add(21);
        far.answer = OutlierAnswerDb.UNSURE;
        far.note = "=cmd\tx\nnext";
        far.answerLoginId = 9;
        far.answered = Timestamp.valueOf("2026-12-17 09:00:00");
        Row only = row("ponerinaeponera x", "none:kenya", null, "k1");
        only.country = "Kenya";
        String tsv = OutlierReviewAction.tsv(List.of(far, only), WHO);
        String[] lines = tsv.split("\n");
        assertEquals(3, lines.length);
        assertEquals("taxon_name\tspecies\tcountry\tbioregion\tlatitude\tlongitude\tspecimens\tcodes\treason\tkm\tnearest_code\tgroup_id"
            + "\tanswer\tanswered_by\tanswered\tnote", lines[0]);
        assertEquals(OutlierReviewAction.TSV_HEADER.trim(), lines[0]);
        int width = lines[0].split("\t", -1).length;
        for (String line : lines) assertEquals(line, width, line.split("\t", -1).length);
        assertEquals("myrmicinaeaphaenogaster occidentalis\tAphaenogaster occidentalis\tUnited States\tNearctic\t25.76\t-80.68\t6"
            + "\tc1 c2 c3 c4 c5 c6\tfar\t3912\tcasent0000001\t1 21\tunsure\tlogin 9\t2026-12-17\t'=cmd x next", lines[1]);
        assertEquals("every code, joined by a space; a place without a distance or an answer has empty cells",
            "ponerinaeponera x\tPonera x\tKenya\tNearctic\t\t\t1\tk1\tonly in bioregion\t\t\t1\t\t\t\t", lines[2]);
    }

    /**
     * The administrators' download of specimen records (2026-12-23): one line for each specimen, the first line the
     * column names in plain words, no comment lines; every value as a cell (tabs and formula starts made harmless).
     */
    public void testTheSpecimenRecordsDownload() {
        OutlierReviewDb.Record r = new OutlierReviewDb.Record();
        r.code = "casent8364515";
        r.taxonName = "myrmicinaeaphaenogaster occidentalis";
        r.reason = "far";
        r.km = 3912;
        r.nearestCode = "casent0000001";
        r.answer = OutlierAnswerDb.UNSURE;
        r.specimen = new OutlierReviewDb.Detail();
        r.specimen.country = "United States";
        r.specimen.adm1 = "Florida";
        r.specimen.locality = "=Pinecrest,\tEverglades";
        r.specimen.lat = 25.76;
        r.specimen.lon = -80.68;
        r.specimen.bioregion = "Nearctic";
        r.specimen.collectedBy = "B. Fisher";
        r.specimen.dateCollected = "1990-05-12";
        r.specimen.ownedBy = "CAS, San Francisco";
        r.specimen.museum = "CASC";
        r.specimen.groupId = 1;
        r.nearest = new OutlierReviewDb.Detail();
        r.nearest.country = "United States";
        r.nearest.adm1 = "California";
        r.nearest.locality = "Davis";
        r.nearest.lat = 38.5;
        r.nearest.lon = -121.7;
        OutlierReviewDb.Record only = new OutlierReviewDb.Record();
        only.code = "k1";
        only.taxonName = "ponerinaeponera x";
        only.reason = "only in bioregion";
        only.specimen = new OutlierReviewDb.Detail();
        only.specimen.country = "Kenya";
        String tsv = OutlierReviewAction.specimensTsv(List.of(r, only), id -> "Group " + id, "https://www.antweb.org");
        String[] lines = tsv.split("\n");
        assertEquals(3, lines.length);
        assertEquals("Specimen code\tSpecies\tCountry\tAdm1 (state or province)\tLocality\tLatitude\tLongitude\tBioregion\tCollected by"
            + "\tDate collected\tUpload group\tOwned by\tMuseum\tWhy listed\tDistance to the nearest other record of the species (km)"
            + "\tNearest other record (specimen code)\tNearest other record: country\tNearest other record: adm1"
            + "\tNearest other record: locality\tNearest other record: latitude\tNearest other record: longitude\tCurator's answer\tSpecimen page",
            lines[0]);
        assertEquals(OutlierReviewAction.SPECIMENS_HEADER.trim(), lines[0]);
        assertFalse("no comment line", tsv.startsWith("#"));
        int width = lines[0].split("\t", -1).length;
        for (String line : lines) assertEquals(line, width, line.split("\t", -1).length);
        assertEquals("casent8364515\tAphaenogaster occidentalis\tUnited States\tFlorida\t'=Pinecrest, Everglades\t25.76\t-80.68\tNearctic\tB. Fisher"
            + "\t1990-05-12\tGroup 1\tCAS, San Francisco\tCASC\tFar from the species' other records\t3912\tcasent0000001\tUnited States\tCalifornia"
            + "\tDavis\t38.5\t-121.7\tNot sure\thttps://www.antweb.org/specimen.do?code=casent8364515", lines[1]);
        assertEquals("k1\tPonera x\tKenya\t\t\t\t\t\t\t\t\t\t\tThe species' only specimen of its bioregion\t\t\t\t\t\t\t\t"
            + "\thttps://www.antweb.org/specimen.do?code=k1", lines[2]);

        assertTrue("administrators only", OutlierReviewAction.specimensAsked(true, "specimens"));
        assertFalse("a curator gets the page", OutlierReviewAction.specimensAsked(false, "specimens"));
        assertFalse(OutlierReviewAction.specimensAsked(true, "tsv"));
        assertFalse(OutlierReviewAction.specimensAsked(true, null));
    }

    /** Administrators have the link to the specimen records under the list; a curator has not. */
    public void testTheSpecimenRecordsLinkIsForAdministrators() {
        Row open = row("myrmicinaepheidole c", "5.00000,6.00000", 1200, "c3");
        Filter f = new Filter();
        f.bioregion = "Nearctic";
        String html = OutlierReviewAction.rowsHtml(List.of(open), 1, true, f, CSRF, WHO);
        assertTrue(html, html.contains("/possibleOutliers.do?format=specimens&amp;bioregion=Nearctic\" id=\"possible-outliers-download-specimens\">"
            + "Download the specimen records</a>"));
        html = OutlierReviewAction.rowsHtml(List.of(open), 1, false, f, CSRF, WHO);
        assertFalse(html, html.contains("format=specimens"));
    }

    public void testWhatARequestMayAskFor() {
        assertEquals("open", OutlierReviewAction.cleanShow(null));
        assertEquals("open", OutlierReviewAction.cleanShow("x' or '1'='1"));
        assertEquals("answered", OutlierReviewAction.cleanShow("answered"));
        assertEquals("all", OutlierReviewAction.cleanShow("all"));
        assertEquals(1000, OutlierReviewAction.cleanMinKm(null));
        assertEquals(1000, OutlierReviewAction.cleanMinKm(""));
        assertEquals("never below the shown limit", 1000, OutlierReviewAction.cleanMinKm("200"));
        assertEquals(1000, OutlierReviewAction.cleanMinKm("-5"));
        assertEquals(1000, OutlierReviewAction.cleanMinKm("3000; drop table x"));
        assertEquals(1000, OutlierReviewAction.cleanMinKm("99999999999"));
        assertEquals(3000, OutlierReviewAction.cleanMinKm(" 3000 "));
        assertEquals(2500, OutlierReviewAction.cleanMinKm("2,500"));
        assertEquals("Kenya", OutlierReviewAction.cleanText(" Kenya "));
        assertNull(OutlierReviewAction.cleanText(" "));
        assertNull("longer than the column", OutlierReviewAction.cleanText("x".repeat(129)));
        List<String> stored = Arrays.asList("Kenya", "Mexico");
        assertEquals("Kenya", OutlierReviewAction.pick(" Kenya ", stored));
        assertNull("a value that is not stored is no filter", OutlierReviewAction.pick("Atlantis", stored));
        assertNull(OutlierReviewAction.pick("x' or '1'='1", stored));
        assertNull(OutlierReviewAction.pick(null, stored));

        Options o = new Options();
        o.bioregions.add("Nearctic");
        o.mainBioregions.add("Malagasy");
        o.countries.addAll(stored);
        o.subfamilies.add("myrmicinae");
        o.genera.add("pheidole");
        o.projects.add("madants");
        Filter f = new Filter();
        f.groupId = 57;
        OutlierReviewAction.clean(f, o, "all", "Nearctic", "Malagasy", "Kenya", "myrmicinae", "pheidole", "madants", "myrmicinaepheidole a", "2000");
        assertEquals("?show=all&groupId=57&bioregion=Nearctic&mainBioregion=Malagasy&country=Kenya&subfamily=myrmicinae&genus=pheidole"
            + "&project=madants&taxonName=myrmicinaepheidole+a&minKm=2000", OutlierReviewAction.query(f, true, null));
        assertFalse("a curator's link carries no group", OutlierReviewAction.query(f, false, null).contains("groupId"));
        OutlierReviewAction.clean(f, o, "nonsense", "Atlantis", "Nearctic", "Peru", "formicinae", "atta", "nosuch", null, "1");
        assertEquals("nothing stored: no filter at all", "", OutlierReviewAction.query(f, false, null));
        assertEquals("?format=tsv", OutlierReviewAction.query(f, false, "format=tsv"));
        assertEquals("open", f.show);
        assertEquals(1000, f.minKm);
    }

    public void testTheFilterFormOffersTheStoredValues() {
        Options o = new Options();
        o.bioregions.addAll(Arrays.asList("Nearctic", "Neo<tropical"));
        o.mainBioregions.add("Malagasy");
        o.countries.add("Kenya");
        o.subfamilies.add("myrmicinae");
        o.genera.add("pheidole");
        Filter f = new Filter();
        f.bioregion = "Nearctic";
        f.show = "answered";
        Map<Integer, Integer> open = new LinkedHashMap<>();
        open.put(1, 1200);
        String html = OutlierReviewAction.filterForm(false, f, o, open);
        assertTrue(html, html.contains("<form method=\"get\""));
        assertTrue(html, html.contains("id=\"possible-outliers-filter\""));
        assertFalse("curators get no group filter", html.contains("name=\"groupId\""));
        assertTrue(html, html.contains("<option value=\"answered\" selected>Answered</option>"));
        assertTrue(html, html.contains("<option value=\"open\">Open</option>"));
        assertTrue(html, html.contains("Bioregion of the record: <select name=\"bioregion\""));
        assertTrue(html, html.contains("<option value=\"Nearctic\" selected>Nearctic</option>"));
        assertTrue(html, html.contains("<option value=\"Neo&lt;tropical\">Neo&lt;tropical</option>"));
        assertTrue(html, html.contains("Species mainly in: <select name=\"mainBioregion\""));
        assertTrue(html, html.contains("<select name=\"country\""));
        assertTrue("a subfamily and a genus start with a capital", html.contains("<option value=\"myrmicinae\">Myrmicinae</option>")
            && html.contains("<option value=\"pheidole\">Pheidole</option>"));
        assertFalse("no project to offer: no project filter", html.contains("name=\"project\""));
        assertTrue(html, html.contains("name=\"minKm\"") && html.contains("min=\"1000\"") && html.contains("value=\"1000\""));
        assertFalse(html, html.contains("possible-outliers-species"));

        f.groupId = 57;
        f.taxonName = "myrmicinaepheidole megacephala";
        html = OutlierReviewAction.filterForm(true, f, o, open);
        assertTrue(html, html.contains("<select name=\"groupId\" aria-label=\"Group\"><option value=\"0\">All groups</option>"));
        assertTrue(html, html.contains("<option value=\"1\">Group 1 (1,200)</option>"));
        assertTrue("the chosen group stays chosen with nothing open", html.contains("<option value=\"57\" selected>Group 57 (0)</option>"));
        assertTrue(html, html.contains("<input type=\"hidden\" name=\"taxonName\" value=\"myrmicinaepheidole megacephala\">"));
        assertTrue(html, html.contains("Only <i>Pheidole megacephala</i>. <a href=\""));
        assertTrue("the link back keeps the other filters", html.contains("?show=answered&amp;groupId=57&amp;bioregion=Nearctic\">Show every species</a>"));
    }

    public void testTheSentencesOfThePage() {
        String limit = OutlierReviewAction.limitHtml(OutlierReviewDb.SHOWN_KM, 321);
        assertTrue(limit, limit.contains("Records farther than 1,000 km from the species&#39; other records are listed; the limit is lowered as the "
            + "list is worked down."));
        assertTrue(limit, limit.contains("<span id=\"possible-outliers-held-back\">321</span> open places are held back below the limit."));
        assertTrue(OutlierReviewAction.limitHtml(1000, 1).contains("</span> open place is held back"));
        String counts = OutlierReviewAction.countsHtml(1234, 5678);
        assertTrue(counts, counts.contains("<span id=\"possible-outliers-open-places\">1,234</span></b> places"));
        assertTrue(counts, counts.contains("<span id=\"possible-outliers-open-specimens\">5,678</span> specimens"));
        assertTrue(OutlierReviewAction.countsHtml(1, 1).contains("</span></b> place, ") && OutlierReviewAction.countsHtml(1, 1).contains("</span> specimen."));

        Map<Integer, Integer> open = new LinkedHashMap<>();
        open.put(1, 1200);
        open.put(57, 3);
        String groups = OutlierReviewAction.groupsHtml(open);
        assertTrue(groups, groups.contains("<table class=\"aw-table\" id=\"possible-outliers-by-group\">"));
        assertTrue(groups, groups.contains("/possibleOutliers.do?groupId=57\">Group 57</a></td><td class=\"aw-num\">3</td>"));
        assertTrue(groups, groups.contains(">Group 1</a></td><td class=\"aw-num\">1,200</td>"));
        assertTrue("why the groups add up to more than the open places", groups.contains("A place with specimens of two groups counts in both, so the groups can add up to more than there are open places."));
        assertEquals("", OutlierReviewAction.groupsHtml(new LinkedHashMap<>()));

        for (String text : new String[] {OutlierReviewAction.HELP, limit, counts}) {
            assertFalse("no em-dash", text.contains("\u2014"));
            assertFalse("daily update, never nightly", text.toLowerCase().contains("nightly"));
            assertFalse(text, text.contains("Antweb") || text.contains("antweb "));
        }
        assertTrue(OutlierReviewAction.HELP.contains("What this shows:"));
        assertTrue(OutlierReviewAction.HELP.contains("Wrong identification or place"));

        OutlierReviewDb.Result r = new OutlierReviewDb.Result();
        assertEquals("Nothing changed: that record is not on your list any more.",
            OutlierReviewAction.resultSentence(r, "myrmicinaepheidole a", "correct"));
        r.saved = true;
        assertEquals("Saved for Pheidole a: correct record.", OutlierReviewAction.resultSentence(r, "myrmicinaepheidole a", "correct"));
        assertEquals("Saved for Pheidole a: not sure. The record stays on the list.", OutlierReviewAction.resultSentence(r, "myrmicinaepheidole a", "unsure"));
        assertEquals("Reopened for Pheidole a: the record is on the list again.", OutlierReviewAction.resultSentence(r, "myrmicinaepheidole a", "reopen"));
        r.flagged = 3;
        assertEquals("Saved for Pheidole a: wrong identification or place. 3 specimens were red-flagged.",
            OutlierReviewAction.resultSentence(r, "myrmicinaepheidole a", "wrong"));
        r.flagged = 1;
        assertTrue(OutlierReviewAction.resultSentence(r, "myrmicinaepheidole a", "wrong").endsWith("1 specimen was red-flagged."));
    }

    /**
     * Brian Fisher, 2026-12-23: one link on the Curate page, so the administrators' "Count again" and the link to the
     * counts page are on this page (adminHtml; the action adds it for an administrator only, e2e:
     * test_possible_outliers.py). Everyone reads when the list was last counted.
     */
    public void testTheAdministratorsCountAgainAndCountsLink() {
        String admin = OutlierReviewAction.adminHtml();
        assertTrue(admin, admin.startsWith("<div class=\"aw-actions\" id=\"possible-outliers-admin\">"));
        assertTrue("the same button and target as on the counts page", admin.contains("<a class=\"aw-btn\" id=\"outliers-count-again\" href=\""));
        assertTrue(admin, admin.contains("/utilData.do?action=distributionOutliers\">Count again</a>"));
        assertTrue(admin, admin.contains("/distributionOutliers.do\">Counts by reason, subfamily and upload group</a>"));
        assertTrue(admin, admin.contains("id=\"possible-outliers-counts-link\""));
        assertTrue(admin, admin.contains("Administrators only."));
        assertTrue("it says the count is confirmed first", admin.contains("asks you to confirm"));
        assertEquals("a link, never a form that would start the count at once", 0, count(admin, "<form"));
        assertEquals("/utilData.do?action=distributionOutliers", OutlierReviewAction.COUNT_AGAIN);
        assertEquals("/distributionOutliers.do", OutlierReviewAction.COUNTS_PATH);
        // what a curator reads has neither
        for (String text : new String[] {OutlierReviewAction.HELP, OutlierReviewAction.limitHtml(1000, 3), OutlierReviewAction.countsHtml(1, 1),
                OutlierReviewAction.countedHtml(java.sql.Timestamp.valueOf("2026-12-16 18:30:00"))}) {
            assertFalse(text, text.contains("Count again") || text.contains("distributionOutliers"));
        }
        String counted = OutlierReviewAction.countedHtml(java.sql.Timestamp.valueOf("2026-12-16 18:30:00"));
        assertEquals("<p id=\"possible-outliers-counted\">The list was last counted on 2026-12-16 18:30 (server time).</p>", counted);
        assertEquals("before a count, or when the count found nothing", "", OutlierReviewAction.countedHtml(null));
        for (String text : new String[] {admin, counted}) {
            assertFalse("no em-dash", text.contains("\u2014"));
            assertFalse("daily update, never nightly", text.toLowerCase().contains("nightly"));
        }
    }

    private static OutlierReviewDb.Answered answered(String taxonName, String place, String answer, int flaggedNow, boolean listed) {
        OutlierReviewDb.Answered a = new OutlierReviewDb.Answered();
        a.taxonName = taxonName; a.place = place; a.answer = answer; a.flaggedNow = flaggedNow; a.listed = listed;
        a.loginId = 7;
        a.answered = Timestamp.valueOf("2026-12-17 09:00:00");
        return a;
    }

    /**
     * The list "Answered places" (2026-12-23): every answered place, also one that left the list above after "Count
     * again", with the answer, who, when and how many specimens it flags now; Reopen for administrators only.
     */
    public void testTheAnsweredPlacesAndTheirReopen() {
        OutlierReviewDb.Answered wrong = answered("myrmicinaepheidole megacephala", "25.76000,-80.68000", OutlierAnswerDb.WRONG, 1234, false);
        wrong.note = "a <b>note";
        OutlierReviewDb.Answered correct = answered("myrmicinaepheidole a", "none:kenya", OutlierAnswerDb.CORRECT, 0, true);
        Filter f = new Filter();
        f.bioregion = "Nearctic";
        String html = OutlierReviewAction.answeredHtml(List.of(wrong, correct), true, f, CSRF, WHO);
        assertTrue(html, html.contains("<h2 id=\"possible-outliers-answered-title\">Answered places</h2>"));
        assertTrue(html, html.contains("<table class=\"aw-table\" id=\"possible-outliers-answered\">"));
        assertTrue(html, html.contains("<tr class=\"outlier-answered-row\" data-taxon=\"myrmicinaepheidole megacephala\" data-place=\"25.76000,-80.68000\">"));
        assertTrue(html, html.contains("<i>Pheidole megacephala</i>"));
        assertTrue(html, html.contains("<td>25.76000, -80.68000</td>"));
        assertTrue(html, html.contains("<td>No coordinates: kenya</td>"));
        assertTrue(html, html.contains("<b>Wrong identification or place</b>: a &lt;b&gt;note"));
        assertTrue(html, html.contains("<b>Correct record</b>"));
        assertTrue("who is escaped", html.contains("<td>ana &lt;b&gt;</td><td>2026-12-17</td>"));
        assertTrue(html, html.contains("<td class=\"aw-num\">1,234</td><td>No</td>"));
        assertTrue(html, html.contains("<td class=\"aw-num\">0</td><td>Yes</td>"));
        assertEquals("a Reopen form on every row", 2, count(html, "<button type=\"submit\" name=\"answer\" value=\"reopen\">Reopen</button>"));
        assertEquals(2, count(html, CSRF));
        assertTrue(html, html.contains("<input type=\"hidden\" name=\"place\" value=\"25.76000,-80.68000\">"));
        assertTrue("the filter to come back to", html.contains("<input type=\"hidden\" name=\"bioregion\" value=\"Nearctic\">"));
        assertFalse(html, html.contains("\u2014"));

        html = OutlierReviewAction.answeredHtml(List.of(wrong, correct), false, f, CSRF, WHO);
        assertEquals("a curator cannot reopen", 0, count(html, "<form"));
        assertFalse(html, html.contains("_csrf"));
        assertTrue(html, html.contains("Only an administrator can reopen an answer."));
        assertEquals(2, count(html, "<tr class=\"outlier-answered-row\""));

        assertEquals("nothing answered: no section", "", OutlierReviewAction.answeredHtml(List.of(), true, f, CSRF, WHO));
        List<OutlierReviewDb.Answered> many = new java.util.ArrayList<>();
        for (int i = 0; i < OutlierReviewAction.MAX_ROWS + 3; i++) many.add(answered("myrmicinaepheidole a", i + ".00000,1.00000", OutlierAnswerDb.CORRECT, 0, true));
        html = OutlierReviewAction.answeredHtml(many, true, f, CSRF, WHO);
        assertEquals(OutlierReviewAction.MAX_ROWS, count(html, "<tr class=\"outlier-answered-row\""));
        assertTrue(html, html.contains("The last 500 of 503 answered places are shown."));
    }

    /** "Wrong" says how many specimens it flagged and how many it left because they had a flag or an issue already. */
    public void testWrongSaysWhatItLeftAsItIs() {
        OutlierReviewDb.Result r = new OutlierReviewDb.Result();
        r.saved = true;
        r.flagged = 1234;
        r.leftAsIs = 2;
        assertEquals("Saved for Pheidole a: wrong identification or place. 1,234 specimens were red-flagged."
            + " 2 specimens already had a flag or an issue and were left as they are.",
            OutlierReviewAction.resultSentence(r, "myrmicinaepheidole a", "wrong"));
        r.flagged = 0;
        r.leftAsIs = 1;
        assertEquals("Saved for Pheidole a: wrong identification or place. 0 specimens were red-flagged."
            + " 1 specimen already had a flag or an issue and was left as it is.",
            OutlierReviewAction.resultSentence(r, "myrmicinaepheidole a", "wrong"));
    }

    /** A refused answer says why in plain words (the same line goes to admin.log). */
    public void testARefusedAnswerSaysWhy() {
        OutlierReviewDb.Result r = new OutlierReviewDb.Result();
        r.refused = OutlierReviewDb.ANSWERED_ALREADY;
        assertEquals("Nothing changed: that place has an answer already. An administrator can reopen it.",
            OutlierReviewAction.resultSentence(r, "myrmicinaepheidole a", "correct"));
        r.refused = OutlierReviewDb.NOT_LISTED;
        assertEquals("Nothing changed: that record is not on your list any more.",
            OutlierReviewAction.resultSentence(r, "myrmicinaepheidole a", "correct"));
    }

    /** The answers table in an old shape: plain words for the page and for a refused answer, no stack trace. */
    public void testAnOldAnswersTableIsSaidInPlainWords() {
        OutlierReviewDb.Result refused = new OutlierReviewDb.Result();
        refused.refused = OutlierReviewDb.OLD_SHAPE;
        String sentence = OutlierReviewAction.resultSentence(refused, "myrmicinaepheidole megacephala", OutlierAnswerDb.WRONG);
        assertEquals("Nothing changed: the answers table on this server has an old shape. An administrator must look at it.", sentence);
        String html = OutlierReviewAction.oldShapeHtml();
        assertTrue(html, html.contains("id=\"possible-outliers-old-answers\""));
        assertTrue(html, html.contains("has an old shape"));
        assertTrue(html, html.contains("An administrator must look"));
    }

    /**
     * The row's Map link opens the species' map of all AntWeb: bigMap.do with taxonName alone, the form of the Map tab
     * of a taxon page (common/taxonTabs.jsp; the map page was reworked on 2026-12-21 and takes its place from its own
     * address: an address without a place is about All AntWeb). tests/unit/test_outlier_map_link.py holds the link
     * against BigMapAction and taxonTabs.jsp.
     */
    public void testTheMapLinkIsTheSpeciesMapOfAllAntweb() {
        assertTrue(OutlierReviewAction.mapHref("", "myrmicinaeaphaenogaster occidentalis"),
            OutlierReviewAction.mapHref("", "myrmicinaeaphaenogaster occidentalis").equals("/bigMap.do?taxonName=myrmicinaeaphaenogaster+occidentalis"));
        assertEquals("a subspecies, and the server's address in front",
            "https://www.antweb.org/bigMap.do?taxonName=formicinaecamponotus+maculatus+radamae",
            OutlierReviewAction.mapHref("https://www.antweb.org", "formicinaecamponotus maculatus radamae"));
        String odd = OutlierReviewAction.mapHref("", "x&countryName=Kenya#\"y");
        assertEquals("the name is one URL-encoded value: it cannot add a parameter", "/bigMap.do?taxonName=x%26countryName%3DKenya%23%22y", odd);
        Row r = row("myrmicinaeaphaenogaster occidentalis", "25.76000,-80.68000", 3912, "casent8364515");
        String html = OutlierReviewAction.rowsHtml(List.of(r), 1, true, new Filter(), CSRF, WHO);
        assertTrue(html, html.contains("href=\"" + OutlierReviewAction.mapHref(org.calacademy.antweb.util.AntwebProps.getDomainApp(), r.taxonName) + "\">Map</a>"));
        assertEquals("one map link for a row, with no place, project or other parameter", 1, count(html, "/bigMap.do?"));
        assertFalse(html, html.contains("/bigMap.do?taxonName=myrmicinaeaphaenogaster+occidentalis&"));
    }

    /** A row says its species, its place and whether it is open, for the browser tests (tests/e2e/test_possible_outliers_answers.py). */
    public void testARowNamesItsSpeciesPlaceAndState() {
        Row open = row("myrmicinaepheidole a", "1.00000,2.00000", 2000, "c1");
        Row unsure = row("myrmicinaepheidole b", "none:c\u00f4te d'ivoire \"x\"", null, "c2");
        unsure.answer = OutlierAnswerDb.UNSURE;
        unsure.answered = Timestamp.valueOf("2026-12-17 09:00:00");
        Row wrong = row("myrmicinaepheidole c", "3.00000,4.00000", 1500, "c3");
        wrong.answer = OutlierAnswerDb.WRONG;
        wrong.answered = Timestamp.valueOf("2026-12-17 09:00:00");
        Filter f = new Filter();
        f.show = OutlierReviewDb.ALL;
        String html = OutlierReviewAction.rowsHtml(List.of(open, unsure, wrong), 3, false, f, CSRF, WHO);
        assertTrue(html, html.contains("<tr class=\"outlier-row\" data-taxon=\"myrmicinaepheidole a\" data-place=\"1.00000,2.00000\" data-state=\"open\"><td>"));
        assertTrue("not sure is open; the place is escaped", html.contains("<tr class=\"outlier-row\" data-taxon=\"myrmicinaepheidole b\""
            + " data-place=\"none:c\u00f4te d&#39;ivoire &quot;x&quot;\" data-state=\"open\"><td>"));
        assertTrue(html, html.contains("<tr class=\"outlier-row\" data-taxon=\"myrmicinaepheidole c\" data-place=\"3.00000,4.00000\" data-state=\"answered\"><td>"));
        assertEquals(3, count(html, "class=\"outlier-row\""));
    }
    /** The form of one answer for a species in a whole country: only with the species filter and two or more open places there. */
    public void testOneAnswerFormForASpeciesInACountry() {
        Row a = row("formicinaelepisiota capensis", "1.00000,2.00000", 6000, "c1");
        Row b = row("formicinaelepisiota capensis", "3.00000,4.00000", 5500, "c2");
        Row done = row("formicinaelepisiota capensis", "5.00000,6.00000", 5200, "c3");
        done.answer = OutlierAnswerDb.CORRECT;
        Row kenya = row("formicinaelepisiota capensis", "7.00000,8.00000", 5100, "c4");
        kenya.country = "C\u00f4te d'Ivoire";
        Filter f = new Filter();
        assertEquals("no species filter: no form", "", OutlierReviewAction.countryForms(List.of(a, b, done, kenya), f, false, CSRF));
        f.taxonName = "formicinaelepisiota capensis";
        String html = OutlierReviewAction.countryForms(List.of(a, b, done, kenya), f, false, CSRF);
        assertEquals("one country with two open places", 1, count(html, "class=\"aw-form outlier-answer-country\""));
        assertTrue(html, html.contains(">Correct record for all 2 open places in United States</button>"));
        assertTrue(html, html.contains("<input type=\"hidden\" name=\"allInCountry\" value=\"United States\">"));
        assertTrue(html, html.contains("<input type=\"hidden\" name=\"taxonName\" value=\"formicinaelepisiota capensis\">"));
        assertTrue("the form token", html.contains(CSRF));
        assertTrue("the species filter to come back to", html.contains("name=\"filterTaxonName\" value=\"formicinaelepisiota capensis\""));
        assertFalse("only the answer correct", html.contains("value=\"" + OutlierAnswerDb.WRONG + "\""));
        assertEquals("one open place: its own row has the button", "", OutlierReviewAction.countryForms(List.of(a, done, kenya), f, false, CSRF));
        assertEquals("Saved for Lepisiota capensis: correct record at 17 places in Madagascar.",
            OutlierReviewAction.countrySentence(17, "formicinaelepisiota capensis", "Madagascar"));
        assertEquals("Nothing changed: no open place of that species in Madagascar is on your list.",
            OutlierReviewAction.countrySentence(0, "formicinaelepisiota capensis", "Madagascar"));
    }
}
