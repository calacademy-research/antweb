package org.calacademy.antweb.util;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The words of AntWeb's taxon counts, in one place (Brian Fisher, 28 December 2026, D-732: "Adopt the ICZN definition";
 * "Show species, subspecies and morphospecies separately in inventory summaries"). "Taxa" is the collective word for
 * the valid species, valid subspecies and morphospecies a list, a search or a chart counts one by one; "species" is said
 * only of a count at species rank; "names" only of names (synonyms, unrecognized names). Definition D-TAX-1; explained to
 * readers on howAntWebCounts.do. Only words: every number is counted where it was before (PlaceTotals.countsAsSpecies,
 * search.IdentificationLevel). No database. Test: TaxonWordsTest.
 */
public final class TaxonWords {

    private TaxonWords() { }

    /** The page that explains the counts, its version and the day it took effect (docs/definitions.md, D-TAX-1). */
    public static final String METHOD_PAGE = "/howAntWebCounts.do";
    public static final String METHOD_NAME = "How AntWeb counts";
    public static final String METHOD_VERSION = "1.0";
    public static final String METHOD_DATE = "28 December 2026";

    /** The sentence beside taxon counts (D-732; it replaces the sentence on names of D-728). */
    public static final String NOTE = "Taxon counts include species, subspecies and eligible morphospecies."
        + " These counts describe the inventory and may differ from species richness.";

    /** The same for an inventory without morphospecies (the view Valid, the AntCat list's valid names). */
    public static final String NOTE_VALID = "Taxon counts include species and subspecies."
        + " These counts describe the inventory and may differ from species richness.";

    static String n(long number) {
        return String.format(Locale.US, "%,d", number);
    }

    /** "taxon" or "taxa". */
    public static String noun(long number) {
        return number == 1 ? "taxon" : "taxa";
    }

    /** "1 taxon", "26 taxa". */
    public static String taxa(long number) {
        return n(number) + " " + noun(number);
    }

    /** "9 species, 1 subspecies, 16 morphospecies": the kinds a count has, those it has none of left out; "" for none. */
    public static String kinds(int species, int subspecies, int morphospecies) {
        List<String> kinds = new ArrayList<>();
        if (species > 0) kinds.add(n(species) + " species");
        if (subspecies > 0) kinds.add(n(subspecies) + " subspecies");
        if (morphospecies > 0) kinds.add(n(morphospecies) + " morphospecies");
        return String.join(", ", kinds);
    }

    /** "26 taxa (9 species, 1 subspecies, 16 morphospecies)"; "26 taxa (26 species)"; "0 taxa". */
    public static String taxa(int species, int subspecies, int morphospecies) {
        String kinds = kinds(species, subspecies, morphospecies);
        return taxa((long) species + subspecies + morphospecies) + (kinds.isEmpty() ? "" : " (" + kinds + ")");
    }

    /** "61%", "less than 1%", "more than 99%": a share is never said as 0% or 100% when it is not. */
    public static String percent(long part, long whole) {
        if (whole <= 0) return "0%";
        double p = 100.0 * part / whole;
        if (p > 0 && p < 1) return "less than 1%";
        if (p > 99 && part < whole) return "more than 99%";
        return Math.round(p) + "%";
    }

    /** The link to the page, as HTML. domainApp: AntwebProps.getDomainApp(). */
    public static String methodLink(String domainApp) {
        return "<a class=\"how_counted\" href=\"" + Html.escAttr((domainApp == null ? "" : domainApp) + METHOD_PAGE) + "\">" + METHOD_NAME + "</a>";
    }

    /** The sentence on a museum's page: every morphospecies held counts there, so none is "eligible" (reviewers, 28 Dec 2026). */
    public static String museumNoteHtml(String domainApp) {
        return Html.esc(NOTE.replace("eligible morphospecies", "morphospecies")) + " " + methodLink(domainApp) + ".";
    }

    /** The sentence and the link, as HTML. */
    public static String noteHtml(String domainApp, boolean withMorphospecies) {
        return Html.esc(withMorphospecies ? NOTE : NOTE_VALID) + " " + methodLink(domainApp) + ".";
    }
}
