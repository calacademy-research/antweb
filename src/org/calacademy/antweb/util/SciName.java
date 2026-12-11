package org.calacademy.antweb.util;

/**
 * How a scientific name is written on a page (design rule 8, 2026-12-09): names of genus rank and below are in
 * italics, names above genus (tribe, subfamily, family) are not. The name passed in is already HTML.
 * Used by web/common/taxonTitle.jsp; tested by SciNameTest.
 */
public class SciName {

    private SciName() {}

    /** Genus, subgenus, species and subspecies names are italic. */
    public static boolean isItalicRank(String rank) {
        return "genus".equals(rank) || "subgenus".equals(rank) || "species".equals(rank) || "subspecies".equals(rank);
    }

    /** The name, in italics when its rank is genus or below. A missing name gives an empty string. */
    public static String html(String rank, String name) {
        if (name == null) return "";
        if (name.trim().isEmpty() || !isItalicRank(rank)) return name;
        return "<i>" + name + "</i>";
    }

    /**
     * The taxon name of a specimen: in italics when the specimen is identified to genus. A specimen identified
     * only to subfamily has no genus, a placeholder in brackets, "(formicinae)", or "indet".
     */
    public static String specimenHtml(String genus, String name) {
        // the place pages' rule (PlaceTotals.isIdentifiedToGenus): "(formicinae)", "indet" and "undet" are not a genus
        boolean toGenus = genus != null && !genus.trim().isEmpty() && org.calacademy.antweb.home.PlaceTotals.isIdentifiedToGenus(genus);
        return html(toGenus ? "genus" : null, name);
    }

    /**
     * Author and year after a name in a list (endemic.do, introduced.do; Brian 2026-12-10): upright, outside the
     * name's link, with a space before it. Nothing when the name has no author. The text is escaped, but for the italics the database holds around "et al.".
     */
    public static String authorHtml(String authorDate) {
        if (authorDate == null || authorDate.trim().isEmpty()) return "";
        String text = authorDate.trim().replace("&amp;", "&")
            .replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
            .replace("&lt;i&gt;", "<i>").replace("&lt;/i&gt;", "</i>");   // "<i>et al.</i>" as stored
        return " <span class=\"sci_author\">" + text + "</span>";
    }
}
