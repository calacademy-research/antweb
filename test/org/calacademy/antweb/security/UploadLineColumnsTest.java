package test.org.calacademy.antweb.security;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Set;
import java.util.TreeSet;

import junit.framework.TestCase;

import org.calacademy.antweb.Login;
import org.calacademy.antweb.upload.SpecimenUploadParse;
import org.calacademy.antweb.upload.UploadLineColumns;

/**
 * The upload line behind a specimen (Brian Fisher, 2026-12-24): any curator may open it, but a curator of another
 * group sees only the columns AntWeb reads and shows on the public specimen page. Columns AntWeb ignores or does
 * not show (UnpublishedType, OnLoan, "DNA prepared by", dataGeneralizations, ...) and the raw text of the line
 * are for the owning group and administrators.
 */
public class UploadLineColumnsTest extends TestCase {

    private static Login login(int groupId, boolean admin) {
        Login l = new Login();
        l.setId(100);
        l.setGroupId(groupId);
        l.setIsAdmin(admin);
        return l;
    }

    private static final String HEADER = "SpecimenCode\tSubfamily\tGenus\tSpeciesName\tTypeStatus\tCountry\tLocalityName"
        + "\tLocLatitude\tLocLongitude\tElevation\tCollectedBy\tSpecimenNotes\tUnpublishedType\tOnLoan\tDNA prepared by"
        + "\tdataGeneralizations\tTOC\tTaxonWorks_CO_ID";
    private static final String LINE = "casent0000001\tmyrmicinae\tpheidole\tmegacephala\tholotype\tMadagascar\tAndasibe"
        + "\t-18.9\t48.4\t950\tB.L.Fisher\ta note\tholotype of Pheidole secretnamei\tloaned to X\tA. Person"
        + "\tcoordinates rounded\tzz\t123456";

    public void testColumnsAntWebReadsAndShows() {
        for (String shown : new String[] {"SpecimenCode", "subfamily", "Genus", "SpeciesName", "TypeStatus", "Country",
                 "Adm1", "LocalityName", "LocLatitude", "LocLongitude", "Elevation", "CollectedBy", "SpecimenNotes",
                 "DateCollectedStart", "datecollected(start)", "LifeStageSex", "OwnedBy", "LocatedAt", "DeterminedBy",
                 "Habitat", "Method", "Medium", " collectioncode ", "Order", "Family", "Subspecies", "\"SpecimenCode\""})
            assertTrue(shown, UploadLineColumns.shownToOtherGroups(shown));
    }

    public void testColumnsOnlyForTheOwningGroup() {
        for (String hidden : new String[] {"UnpublishedType", "OnLoan", "DNA prepared by", "dataGeneralizations",
                 "TOC", "TaxonWorks_CO_ID", "AnythingElse", "", null,
                 // stored, but not on the specimen page's Classification line (code review of #556)
                 "Kingdom", "Phylum", "Class", "Tribe", "Subgenus", "SpeciesGroup"})
            assertFalse(String.valueOf(hidden), UploadLineColumns.shownToOtherGroups(hidden));
    }

    /** One list: every header the upload parser stores is either shown to other groups or named as stored but not on the page. */
    public void testEveryParserHeaderIsDecided() {
        for (String head : SpecimenUploadParse.knownHeaders()) {
            boolean shown = UploadLineColumns.shownToOtherGroups(head);
            boolean named = UploadLineColumns.STORED_NOT_ON_THE_SPECIMEN_PAGE.contains(SpecimenUploadParse.specimenColumnForHeader(head));
            assertTrue(head + (shown ? ": shown and named as not shown" : ": neither shown nor named as not shown"), shown != named);
        }
    }

    /** A stored column counts as shown only while the public part of the specimen page prints it. */
    public void testShownColumnsAreOnThePublicSpecimenPage() throws Exception {
        Path jsp = Paths.get(System.getProperty("antweb.web", "/usr/local/antweb"), "specimen-body.jsp");
        if (!Files.exists(jsp)) jsp = Paths.get("web/specimen-body.jsp");
        if (!Files.exists(jsp)) return;   // the page is not in this build: the e2e test covers it
        String page = new String(Files.readAllBytes(jsp), StandardCharsets.UTF_8);
        int curatorPart = page.indexOf("<h3>Curator Information: </h3>");
        assertTrue("Curator Information heading", curatorPart > 0);
        String publicPart = page.substring(0, curatorPart);
        Set<String> missing = new TreeSet<>();
        for (java.util.Map.Entry<String, String> e : UploadLineColumns.PAGE_FIELD.entrySet())
            if (!publicPart.contains(e.getValue())) missing.add(e.getKey() + " (" + e.getValue() + ")");
        assertTrue("no longer printed in the public part of specimen-body.jsp: " + missing, missing.isEmpty());
        // the ranks counted as shown are the ones the page's Classification line prints
        Path line = jsp.resolveSibling("common").resolve("taxonomicHierarchy.jsp");
        assertTrue("common/taxonomicHierarchy.jsp is not beside specimen-body.jsp: the ranks shown to other groups are not checked", Files.exists(line));
        String classification = new String(Files.readAllBytes(line), StandardCharsets.UTF_8);
        for (java.util.Map.Entry<String, String> e : UploadLineColumns.TAXONOMY.entrySet())
            assertTrue(e.getKey() + " is not printed by taxonomicHierarchy.jsp (" + e.getValue() + ")", classification.contains(e.getValue()));
        // every stored column is either tied to something the page prints, taxonomy of the title, or named as not shown
        for (String head : SpecimenUploadParse.knownHeaders()) {
            String col = SpecimenUploadParse.specimenColumnForHeader(head);
            assertTrue(col, UploadLineColumns.PAGE_FIELD.containsKey(col) || UploadLineColumns.TAXONOMY.containsKey(col)
                || UploadLineColumns.STORED_NOT_ON_THE_SPECIMEN_PAGE.contains(col));
        }
    }

    public void testWhoSeesTheWholeLine() {
        assertTrue(UploadLineColumns.seesWholeLine(login(2, false), "20261224-05:05:20-specimen2.txt"));
        assertTrue(UploadLineColumns.seesWholeLine(login(1, true), "20261224-05:05:20-specimen2.txt"));
        assertFalse(UploadLineColumns.seesWholeLine(login(3, false), "20261224-05:05:20-specimen2.txt"));
        assertFalse(UploadLineColumns.seesWholeLine(login(3, false), "20261224-05:05:20-specimenTW1.txt"));
        assertFalse(UploadLineColumns.seesWholeLine(null, "20261224-05:05:20-specimen2.txt"));
    }

    public void testOwningGroupAndAdminSeeEveryColumnAndTheRawText() {
        String html = UploadLineColumns.table(HEADER, LINE, true, "https://x");
        for (String s : new String[] {"UnpublishedType", "Pheidole secretnamei", "OnLoan", "DNA prepared by", "dataGeneralizations",
                 "coordinates rounded", "<b>raw text:</b>", "<pre>"})
            assertTrue(s, html.contains(s));
        assertFalse(html.contains(UploadLineColumns.OTHER_GROUP_NOTE));
        assertTrue(html.contains("specimen.do?code=casent0000001"));
    }

    public void testAnotherGroupSeesOnlyAntWebsColumns() {
        String html = UploadLineColumns.table(HEADER, LINE, false, "https://x");
        for (String s : new String[] {"SpecimenCode", "casent0000001", "megacephala", "holotype", "Madagascar", "Andasibe",
                 "-18.9", "48.4", "950", "B.L.Fisher", "a note"})
            assertTrue(s, html.contains(s));
        for (String s : new String[] {"UnpublishedType", "secretnamei", "OnLoan", "loaned to X", "DNA prepared by", "A. Person",
                 "dataGeneralizations", "coordinates rounded", "<b>raw text:</b>", "<pre>", "123456", ">zz<"})
            assertFalse(s, html.contains(s));
        assertTrue(html.contains(UploadLineColumns.OTHER_GROUP_NOTE));
        assertTrue("says how many columns are left out", html.contains("6 columns"));
    }

    public void testValuesAreEscapedAndShortLinesDoNotBreak() {
        String html = UploadLineColumns.table("SpecimenCode\tCountry\tOnLoan", "a<b>1\t<script>", false, "");
        assertFalse(html.contains("<script>"));
        assertTrue(html.contains("&lt;script&gt;"));
        assertEquals("", UploadLineColumns.table(null, null, false, ""));
    }

    /** The stored details of a specimen (logMgr.do?action=specimenDetails): the same rule on its keys. */
    public void testDetailKeys() {
        assertTrue(UploadLineColumns.detailShownToOtherGroups("elevation"));
        assertTrue(UploadLineColumns.detailShownToOtherGroups("loclatitude"));
        assertFalse(UploadLineColumns.detailShownToOtherGroups("unpublishedtype"));
        assertFalse(UploadLineColumns.detailShownToOtherGroups("DNApreparedby"));
    }

    /** The stored details of a specimen have no file name: the same people by the specimen's group (code review of #556). */
    public void testWhoSeesTheWholeDetails() {
        assertTrue(UploadLineColumns.seesWholeDetails(login(2, false), 2));
        assertTrue(UploadLineColumns.seesWholeDetails(login(1, true), 2));
        assertFalse(UploadLineColumns.seesWholeDetails(login(3, false), 2));
        assertFalse(UploadLineColumns.seesWholeDetails(login(0, false), 0));
        assertFalse(UploadLineColumns.seesWholeDetails(null, 2));
    }
}
