package org.calacademy.antweb.upload;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

import org.calacademy.antweb.Login;
import org.calacademy.antweb.util.Html;
import org.calacademy.antweb.util.LoginMgr;

/**
 * Which columns of a specimen's upload line a curator of ANOTHER group sees (Brian Fisher, 2026-12-24):
 * "a curator of another group sees only the columns AntWeb uses. Columns that AntWeb ignores or does not show on the
 * specimen page (for example UnpublishedType, OnLoan, DNANotes, "DNA prepared by", dataGeneralizations), and the raw
 * text of the line, are shown only to the owning group and administrators."
 *
 * One rule, read from the code and held by UploadLineColumnsTest:
 *   a column is shown to other groups when the upload reads it into a specimen field (SpecimenUploadParse's header
 *   list, or one of the three it reads beside that list) AND the public part of the specimen page prints that field.
 * Everything else in the file (the columns the upload report lists under "Columns ignored") is the owning group's.
 * Who may open a line at all is UploadFileAction.mayReadLine (any curator); the whole file is UploadFileAction.mayRead.
 */
public final class UploadLineColumns {

    private UploadLineColumns() { }

    /** Read by SpecimenUploadParse.parseLine beside its header list (coordinates and elevation), shown on the specimen page. */
    static final Set<String> READ_BESIDE_THE_LIST = Set.of("loclatitude", "loclongitude", "elevation");

    /** Specimen fields the upload stores that the public specimen page does not print. */
    public static final Set<String> STORED_NOT_ON_THE_SPECIMEN_PAGE = Set.of("toc", "taxonworks_co_id",
        "kingdom_name", "phylum_name", "class_name", "tribe", "subgenus", "speciesgroup");

    /** The ranks the Classification line of the specimen page prints (web/common/taxonomicHierarchy.jsp; checked by
     *  the test). Kingdom, phylum, class, tribe, subgenus and species group are stored but not printed there: not
     *  shown to other groups (code review of #556, D-OTH-5). */
    public static final Map<String, String> TAXONOMY = new LinkedHashMap<>();
    static {
        TAXONOMY.put("order_name", "taxon.getOrderName()");
        TAXONOMY.put("family", "taxon.getFamily()");
        TAXONOMY.put("subfamily", "taxon.getSubfamily()");
        TAXONOMY.put("genus", "taxon.getGenus()");
        TAXONOMY.put("species", "taxon.getSpecies()");
        TAXONOMY.put("subspecies", "taxon.getSubspecies()");
    }

    /** Stored specimen field -> what the public part of web/specimen-body.jsp prints it with (checked by the test). */
    public static final Map<String, String> PAGE_FIELD = new LinkedHashMap<>();
    static {
        PAGE_FIELD.put("code", "specimen.getCode()");
        PAGE_FIELD.put("type_status", "specimen.getTypeStatus()");
        PAGE_FIELD.put("country", "specimen.getCountry()");
        PAGE_FIELD.put("biogeographic region", "specimen.getBioregion()");
        PAGE_FIELD.put("biogeographicregion", "specimen.getBioregion()");
        PAGE_FIELD.put("bioregion", "specimen.getBioregion()");
        PAGE_FIELD.put("adm1", "specimen.getAdm1()");
        PAGE_FIELD.put("adm2", "specimen.getAdm2()");
        PAGE_FIELD.put("localityname", "specimen.getLocalityLink()");
        PAGE_FIELD.put("localitycode", "specimen.getLocalityLink()");
        PAGE_FIELD.put("collectioncode", "specimen.getCollectionCode()");
        PAGE_FIELD.put("habitat", "specimen.getHabitat()");
        PAGE_FIELD.put("method", "specimen.getMethod()");
        PAGE_FIELD.put("ownedby", "specimen.getOwnedByLink()");
        PAGE_FIELD.put("locatedat", "specimen.getLocatedAtLink()");
        PAGE_FIELD.put("collectedby", "specimen.getCollectedBy()");
        PAGE_FIELD.put("caste", "specimen.getCaste()");
        PAGE_FIELD.put("medium", "specimen.getMedium()");
        PAGE_FIELD.put("latlonmaxerror", "specimen.getLatLonMaxError()");
        PAGE_FIELD.put("microhabitat", "specimen.getMicrohabitat()");
        PAGE_FIELD.put("determinedby", "specimen.getDeterminedBy()");
        PAGE_FIELD.put("specimennotes", "specimen.getSpecimenNotes()");
        PAGE_FIELD.put("dnaextractionnotes", "specimen.getDnaExtractionNotes()");
        PAGE_FIELD.put("localitynotes", "specimen.getLocalityNotes()");
        PAGE_FIELD.put("elevationmaxerror", "specimen.getElevationMaxError()");
        PAGE_FIELD.put("collectionnotes", "specimen.getCollectionNotes()");
        PAGE_FIELD.put("datecollectedstart", "specimen.getDateCollectedStart()");
        PAGE_FIELD.put("datecollectedend", "specimen.getDateCollectedEnd()");
        PAGE_FIELD.put("datedetermined", "specimen.getDateDetermined()");
        PAGE_FIELD.put(SpecimenUploadParse.PREVIOUS_DETERMINATIONS_COLUMN, "specimen.getPreviousDeterminationList()");
        PAGE_FIELD.put("loclatitude", "specimen.getLocLatitude()");
        PAGE_FIELD.put("loclongitude", "specimen.getLocLongitude()");
        PAGE_FIELD.put("elevation", "specimen.getElevation()");
    }

    public static final String OTHER_GROUP_NOTE = "Columns that AntWeb does not read or does not show on the specimen page,"
        + " and the raw text of the line, are shown only to the owning group and administrators.";

    /** True when a curator of another group sees this column of an upload file (its header, any case). */
    public static boolean shownToOtherGroups(String header) {
        if (header == null) return false;
        String head = header.replace("\uFEFF", "").toLowerCase().trim();
        // quotes around a header are not part of its name (as SpecimenUploadParse.fileHeader)
        if (head.length() >= 2 && (head.charAt(0) == '"' || head.charAt(0) == '\'') && head.charAt(head.length() - 1) == head.charAt(0))
            head = head.substring(1, head.length() - 1).trim();
        if (head.isEmpty()) return false;
        if (READ_BESIDE_THE_LIST.contains(head)) return true;
        String column = SpecimenUploadParse.specimenColumnForHeader(head);
        if (column == null) return false;                                  // not read into a specimen field: "Columns ignored"
        if (STORED_NOT_ON_THE_SPECIMEN_PAGE.contains(column)) return false;
        return TAXONOMY.containsKey(column) || PAGE_FIELD.containsKey(column);
    }

    /** The same rule for a key of a specimen's stored details (logMgr.do?action=specimenDetails): the columns kept beside the specimen fields. */
    public static boolean detailShownToOtherGroups(String key) {
        return shownToOtherGroups(key);
    }

    /** The same rule for a specimen's stored details, which have no file name: administrators and the curators of
     *  the group that holds the specimen. */
    public static boolean seesWholeDetails(Login login, int specimenGroupId) {
        if (login == null) return false;
        return LoginMgr.isAdmin(login) || (login.getGroupId() > 0 && login.getGroupId() == specimenGroupId);
    }

    /** The owning group's curators and administrators see every column and the raw text: the rule of the whole file. */
    public static boolean seesWholeLine(Login login, String uploadFileName) {
        return UploadFileAction.mayRead(login, uploadFileName);
    }

    /**
     * The line as a table, one row per column. wholeLine false (a curator of another group): only the columns of
     * shownToOtherGroups, no raw text, and one sentence saying so. Every value is escaped.
     */
    public static String table(String header, String line, boolean wholeLine, String app) {
        if (header == null || line == null) return "";
        String[] headerCols = header.split("\t");
        String[] lineCols = line.split("\t", -1);
        StringBuilder b = new StringBuilder("<table border=1>");
        int leftOut = 0;
        for (int i = 0; i < headerCols.length; i++) {
            String col = headerCols[i];
            if (!wholeLine && !shownToOtherGroups(col)) { leftOut++; continue; }
            if (i >= lineCols.length) continue;                            // a short line: no value for this column
            String value = lineCols[i];
            String shown = "SpecimenCode".equalsIgnoreCase(col.replace("\uFEFF", "").trim())
                ? "<a href='" + app + "/specimen.do?code=" + Html.escAttr(Html.url(value)) + "'>" + Html.esc(value) + "</a>"
                : Html.esc(value);
            b.append("<tr><td>").append(Html.esc(col)).append("</td><td>").append(shown).append("</td></tr>");
        }
        b.append("</table>");
        if (wholeLine) {
            b.append("<br><br><b>raw text:</b>");
            b.append("<br><pre>").append(Html.esc(header)).append("</pre>");
            b.append("<br><pre>").append(Html.esc(line)).append("</pre>");
        } else {
            b.append("<p id=\"upload-line-other-group\">").append(OTHER_GROUP_NOTE);
            if (leftOut > 0) b.append(" (").append(leftOut).append(leftOut == 1 ? " column" : " columns").append(" of this line ")
                .append(leftOut == 1 ? "is" : "are").append(" left out.)");
            b.append("</p>");
        }
        return b.toString();
    }
}
