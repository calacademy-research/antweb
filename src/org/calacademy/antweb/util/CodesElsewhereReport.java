package org.calacademy.antweb.util;

import java.util.*;

/**
 * "Specimen codes held by other groups" (list.do?action=codesHeldElsewhere, admins). Brian Fisher, 2026-10-20: the
 * CAS uploads skip about 280 codes each night because another upload group uploaded them first (185 CASENT codes:
 * AFRC, Univ. Utah, UC Davis and others). This page lists the specimens whose code starts with an institution's
 * prefix (default casent) but that another group holds, grouped by the holding group, with its curators, the taxon
 * and the date uploaded, and a CSV per group, so each institution can be asked to delete records now held at CAS.
 * Reads SpecimenDb.getCodesHeldElsewhere; writes nothing. Tests: CodesElsewhereReportTest,
 * tests/e2e/test_codes_held_elsewhere.py.
 */
public final class CodesElsewhereReport {

    private CodesElsewhereReport() {}

    public static final String DEFAULT_PREFIX = "casent";
    public static final int DEFAULT_OWNER_GROUP = 1;   // California Academy of Sciences
    public static final int MAX_SHOWN = 2000;
    public static final String CSV_HEADER = "holding group,specimen code,taxon name,uploaded,group curators,specimen page";

    /** One specimen held by another group. */
    public static final class Row {
        public String code;
        public int groupId;
        public String groupName;
        public String taxonName;
        public String created;
        public String curators;
    }

    /** One holding group's rows. */
    public static final class HolderList {
        public final int id;
        public final String name;
        public final List<Row> rows = new ArrayList<>();
        HolderList(int id, String name) { this.id = id; this.name = name; }
    }

    /** The code prefix: 2 to 20 letters, lower case; anything else gives the default. */
    public static String parsePrefix(String value) {
        if (value == null) return DEFAULT_PREFIX;
        String s = value.trim().toLowerCase(Locale.ROOT);
        return s.matches("[a-z]{2,20}") ? s : DEFAULT_PREFIX;
    }

    static String name(Row r) {
        if (r.groupName != null && !r.groupName.isBlank()) return r.groupName;
        return r.groupId > 0 ? "Group " + r.groupId : PartsReport.NO_GROUP;
    }

    /** The rows by holding group, groups by name, rows by code. */
    public static List<HolderList> byHolder(List<Row> rows) {
        Map<Integer, HolderList> lists = new HashMap<>();
        for (Row r : rows) lists.computeIfAbsent(r.groupId, id -> new HolderList(id, name(r))).rows.add(r);
        List<HolderList> out = new ArrayList<>(lists.values());
        out.sort(Comparator.comparing((HolderList l) -> l.name, String.CASE_INSENSITIVE_ORDER).thenComparingInt(l -> l.id));
        for (HolderList l : out) l.rows.sort(Comparator.comparing((Row r) -> r.code, String.CASE_INSENSITIVE_ORDER));
        return out;
    }

    public static String csvFileName(String prefix, Integer holderId) {
        return "codes_" + parsePrefix(prefix) + (holderId == null ? "_held_by_other_groups.csv" : "_held_by_group_" + holderId + ".csv");
    }

    /** CSV of every holding group, or of one. */
    public static String csv(List<Row> rows, Integer holderId, String domainApp) {
        StringBuilder b = new StringBuilder(CSV_HEADER).append("\n");
        for (HolderList l : byHolder(rows)) {
            if (holderId != null && l.id != holderId) continue;
            for (Row r : l.rows) {
                String[] f = {l.name, r.code, r.taxonName, r.created, r.curators, PartsReport.specimenUrl(domainApp, r.code)};
                for (int k = 0; k < f.length; k++) {
                    if (k > 0) b.append(',');
                    b.append(PartsReport.csvField(f[k] == null ? "" : f[k]));
                }
                b.append("\n");
            }
        }
        return b.toString();
    }

    static final String HELP_WHY = "A code that another group holds is skipped when the institution that owns the specimen uploads "
        + "it (listed as \"Already in AntWeb\" in its upload reports), so AntWeb keeps the other group's older record and "
        + "name, not the owner's current data.";
    static final String HELP_TODO = "Download the list of one group and ask its curators to delete those records from their "
        + "next upload (or to confirm the specimen is theirs). Once they are gone, the owner's next upload loads them.";

    /** The page: explanation, totals, then a table per holding group with its CSV link. */
    public static String html(List<Row> rows, String prefix, String ownerName, Integer holderId, String domainApp) {
        prefix = parsePrefix(prefix);
        String owner = ownerName == null || ownerName.isBlank() ? "the owning institution" : ownerName;
        String base = domainApp + "/list.do?action=codesHeldElsewhere&prefix=" + prefix;
        StringBuilder b = new StringBuilder("</b><h1>Specimen codes held by other groups</h1>");
        b.append(ReportHelp.box("Specimens whose code starts with <b>" + Html.esc(prefix) + "</b> (codes of "
            + Html.esc(owner) + ") but that another upload group holds, grouped by that group, with its curators, "
            + "the taxon and the date the record was uploaded.", HELP_WHY, HELP_TODO));
        List<HolderList> all = byHolder(rows);
        if (rows.isEmpty()) {
            b.append("<p>None: no other group holds a specimen code starting with ").append(Html.esc(prefix)).append(".</p>");
            return b.toString();
        }
        b.append("<p><b>").append(String.format("%,d", rows.size())).append(rows.size() == 1 ? " specimen" : " specimens")
         .append("</b> held by ").append(all.size()).append(all.size() == 1 ? " other group" : " other groups").append(".</p>");
        b.append("<p style=\"font-weight:normal\"><a class=\"codes-csv\" href=\"").append(Html.escAttr(base + "&format=csv"))
         .append("\">Download this list (CSV)</a></p>");
        int shown = 0;
        for (HolderList l : all) {
            if (holderId != null && l.id != holderId) continue;
            b.append("<h2>").append(Html.esc(l.name)).append(" (").append(String.format("%,d", l.rows.size()))
             .append(l.rows.size() == 1 ? " specimen" : " specimens").append(")</h2>");
            b.append("<p style=\"font-weight:normal\">Curators: ").append(Html.esc(l.rows.get(0).curators == null || l.rows.get(0).curators.isBlank() ? "none listed" : l.rows.get(0).curators))
             .append(" &nbsp; <a href=\"").append(Html.escAttr(base + "&holder=" + l.id + "&format=csv")).append("\">Download (CSV)</a></p>");
            b.append("<table class=\"codes-elsewhere\" cellpadding=6 border=1 style=\"border-collapse:collapse;font-weight:normal\">")
             .append("<tr><th>#</th><th>Specimen code</th><th>Taxon name</th><th>Uploaded</th></tr>");
            int i = 0;
            for (Row r : l.rows) {
                if (shown++ >= MAX_SHOWN) break;
                b.append("<tr><td>").append(++i).append(".</td><td><a href=\"").append(Html.escAttr(PartsReport.specimenUrl(domainApp, r.code)))
                 .append("\">").append(Html.esc(r.code)).append("</a></td><td>").append(Html.esc(PartsReport.nz(r.taxonName)))
                 .append("</td><td>").append(Html.esc(PartsReport.nz(r.created))).append("</td></tr>");
            }
            b.append("</table>");
            if (shown > MAX_SHOWN) {
                b.append("<p><b>Showing the first ").append(String.format("%,d", MAX_SHOWN)).append(" specimens.</b> The CSV has them all.</p>");
                break;
            }
        }
        return b.toString();
    }
}
