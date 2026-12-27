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

    // Words in a name that are not a name: no italics (indet, a qualifier, a group).
    private static final java.util.Set<String> NOT_A_NAME = new java.util.HashSet<>(java.util.Arrays.asList(
        "indet", "undet", "sp", "spp", "cf", "nr", "aff", "group", "complex"));

    /**
     * Is this word of a name a scientific name? Letters only, two or more ("megacephala"), also in brackets (a
     * subgenus, "(Myrmosericus)"). Not a name: "(indet)", a morphospecies code (anything with a digit, a hyphen,
     * an underscore, a full stop or a question mark: "mg048", "jtl-022", "sikorae_group", "sp."), one letter
     * alone, and qualifiers ("cf", "nr", "aff"). Brian Fisher 2026-12-16: they "are not valid names and should not
     * be italiced anywhere you list genus and species names". web/maps/sdk/drawMap.js (sciNameHtml) and
     * web/search/compareImages-body.jsp (sciNameInto) hold the same rule for the pages drawn by script.
     */
    public static boolean isNameWord(String word) {
        if (word == null) return false;
        String w = word;
        if (w.length() > 2 && w.startsWith("(") && w.endsWith(")")) w = w.substring(1, w.length() - 1);
        return w.matches("[A-Za-z]{2,}") && !NOT_A_NAME.contains(w.toLowerCase(java.util.Locale.ROOT));
    }

    /**
     * The name, in italics when its rank is genus or below; the words of it that are not a name ("(indet)", a
     * morphospecies code) stay upright: "<i>Pheidole</i> mg048". A missing name gives an empty string.
     */
    public static String html(String rank, String name) {
        if (name == null) return "";
        name = HybridName.shown(name);   // "Solenopsis invicta x richteri" (D-700)
        if (name.trim().isEmpty() || !isItalicRank(rank)) return name;
        StringBuilder sb = new StringBuilder();
        boolean open = false;
        String[] words = name.split(" ", -1);
        for (int i = 0; i < words.length; i++) {
            boolean italic = isNameWord(words[i]);
            if (open && !italic) { sb.append("</i>"); open = false; }
            if (i > 0) sb.append(' ');
            if (italic && !open) { sb.append("<i>"); open = true; }
            sb.append(words[i]);
        }
        if (open) sb.append("</i>");
        return sb.toString();
    }

    /** A genus, species or subspecies name in a list (already HTML): html("species", name). */
    public static String name(String name) {
        return html("species", name);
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
