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
     * only to subfamily has no genus or a placeholder in brackets, "(formicinae)".
     */
    public static String specimenHtml(String genus, String name) {
        boolean toGenus = genus != null && !genus.trim().isEmpty() && !genus.trim().startsWith("(");
        return html(toGenus ? "genus" : null, name);
    }
}
