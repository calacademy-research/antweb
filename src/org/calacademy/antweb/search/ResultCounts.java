package org.calacademy.antweb.search;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The count line of each result view of a search, and the notice of a view narrowed by ticks (one top part for all
 * seven views, Brian Fisher, 22 Dec 2026). Every view has ONE count line directly under its tools, in one form: its
 * parts separated by " · ", a part that counts nothing left out, nouns in lower case, singular and plural right,
 * numbers with thousands separators (Locale.US):
 *   Specimens       463 specimens · 1–200 shown · 5 of these with images
 *   Species list    27 species (10 named, 16 morphospecies, 1 not identified) · 4,565 specimens · 13 with images · 10 with type specimens
 *   View images     13 species with images · 184 specimens with images      (one per species: ", one specimen each")
 *   Map             4 species: 2,078 specimens at 333 localities; 297 on the map, 36 without coordinates. One dot per locality, split where species share it.
 *                   27 species: 4,565 specimens at 403 localities; 375 on the map, 28 without coordinates. One dot per locality: 27 species are too many to colour; ...
 *   Compare images  463 specimens · 21 workers with images
 *   Field guide     10 valid species of 27 names   Choose All names to see the others.   (All names: 27 species)
 * Pure functions: no database, no request. Written by web/search/*.jsp, dynamicMap-body.jsp and, for View images and
 * Compare images, into the page's data (CompareImages.toJson: countLine, countLines). Tests: ResultCountsTest,
 * tests/unit/test_result_top.py.
 */
public final class ResultCounts {

    private ResultCounts() { }

    /** Between two parts of a count line. */
    public static final String DOT = " \u00b7 ";

    /** The count line of a search that finds no specimen; "Edit search" follows it on the page. */
    public static final String NO_SPECIMENS = "No specimens match this search.";

    static String n(long number) {
        return String.format(Locale.US, "%,d", number);
    }

    static String count(long number, String one, String many) {
        return n(number) + " " + (number == 1 ? one : many);
    }

    /** The parts that say something, joined with " · ". */
    public static String join(List<String> parts) {
        StringBuilder b = new StringBuilder();
        for (String part : parts) {
            if (part == null || part.trim().isEmpty()) continue;
            if (b.length() > 0) b.append(DOT);
            b.append(part.trim());
        }
        return b.toString();
    }

    /** "1–200 shown" when the page holds fewer than there are; else null. */
    static String shown(int total, int first, int last) {
        if (first < 1 || last < first || (first == 1 && last >= total)) return null;
        return n(first) + "\u2013" + n(last) + " shown";
    }

    /**
     * Specimens: "463 specimens · 1–200 shown · 5 of these with images"; a list on one page: "63 specimens · 5 with
     * images". first, last: the rows of this page (1-based); imagedShown: the rows of this page with an image.
     */
    public static String specimens(int total, int first, int last, int imagedShown) {
        if (total <= 0) return NO_SPECIMENS;
        List<String> parts = new ArrayList<>();
        parts.add(count(total, "specimen", "specimens"));
        String shown = shown(total, first, last);
        parts.add(shown);
        if (imagedShown > 0) parts.add(n(imagedShown) + (shown == null ? " with images" : " of these with images"));
        return join(parts);
    }

    private static String rankNoun(String rank, int taxa) {
        if ("genus".equals(rank)) return taxa == 1 ? "genus" : "genera";
        if ("subfamily".equals(rank)) return taxa == 1 ? "subfamily" : "subfamilies";
        return "species";
    }

    /**
     * Species list: "27 species (10 named, 16 morphospecies, 1 not identified) · 4,565 specimens · 13 with images ·
     * 10 with type specimens". The kinds are said when the species are not all named; a list by genus or subfamily
     * has none ("5 genera · 1,204 specimens"). A view of ticked names (ticked) has the same form: "3 species · 463
     * specimens · 3 with images · 3 with type specimens". imaged, typed: rows (species)
     * with an imaged specimen, with a type specimen.
     */
    public static String speciesList(String rank, int taxa, int morpho, int indet, int specimens, int imaged, int typed, boolean ticked) {
        if (specimens <= 0 && taxa <= 0) return NO_SPECIMENS;
        List<String> parts = new ArrayList<>();
        // (ticked: until 22 Dec 2026 a view of ticked names left the species out; a visitor missed them: one form)
        if (taxa > 0) {
            String head = n(taxa) + " " + rankNoun(rank, taxa);
            boolean species = !"genus".equals(rank) && !"subfamily".equals(rank);
            if (species && (morpho > 0 || indet > 0)) {
                List<String> kinds = new ArrayList<>();
                int named = taxa - morpho - indet;
                if (named > 0) kinds.add(n(named) + " named");
                if (morpho > 0) kinds.add(n(morpho) + " morphospecies");
                if (indet > 0) kinds.add(n(indet) + " not identified");
                head += " (" + String.join(", ", kinds) + ")";
            }
            parts.add(head);
        }
        if (specimens > 0) parts.add(count(specimens, "specimen", "specimens"));
        if (imaged > 0) parts.add(n(imaged) + " with images");
        if (typed > 0) parts.add(n(typed) + " with type specimens");
        return join(parts);
    }

    /** The species list from its rows (TaxonTable): the kinds, and the rows with images and with types. */
    public static String speciesList(String rank, List<ResultItem> taxa, List<TaxonTable.Row> rows, int specimens, boolean ticked) {
        int size = taxa == null ? 0 : taxa.size();
        int morpho = 0, indet = 0, imaged = 0, typed = 0;
        boolean species = !"genus".equals(rank) && !"subfamily".equals(rank);
        for (int i = 0; i < size; i++) {
            if (species && TaxonTable.isIndet(taxa.get(i))) indet++;
            else if (species && TaxonTable.isMorpho(taxa.get(i))) morpho++;
            if (rows != null && i < rows.size() && TaxonTable.imagedSpecies(rank, taxa.get(i), rows.get(i))) imaged++;
            if (rows != null && i < rows.size() && rows.get(i).types > 0) typed++;
        }
        return speciesList(rank, size, morpho, indet, specimens, imaged, typed, ticked);
    }

    /**
     * A search cut at its limit (SearchAction.getSpecimenSearchLimit) says so plainly at the end of its one count
     * line: "... · the search stopped at 50,000 specimens, so these counts are incomplete" (it read "2,128 species
     * (from 50,000 specimens) (Search Results truncated due to result set size)."). limit: where the search stopped;
     * 0 or less: not cut, the line as it is.
     */
    public static String truncated(String line, int limit) {
        if (limit <= 0) return line;
        List<String> parts = new ArrayList<>();
        parts.add(line);
        parts.add("the search stopped at " + count(limit, "specimen", "specimens") + ", so these counts are incomplete");
        return join(parts);
    }

    /** "the first 5,000 of 5,007 specimen records": what a download holds when the cap of the visitor (cap; 0: none)
     *  is below the specimens of the search (total; below 0: not known). Else null. */
    public static String firstOf(int total, int cap) {
        if (cap <= 0 || total <= cap) return null;
        return "the first " + n(cap) + " of " + n(total) + " specimen records";
    }

    /**
     * The tooltip of Download, the one wording wherever the file is offered (a visitor, 22 Dec 2026: "Download the
     * 5,007 specimen records" promised more than the capped file gives): "The specimen records of this search as a
     * tab-delimited file."; capped "The first 5,000 of 5,007 specimen records of this search as a tab-delimited
     * file."; capped on a view that does not know the number of specimens "... (up to 5,000)."
     */
    public static String downloadTitle(int total, int cap) {
        String first = firstOf(total, cap);
        if (first != null) return "T" + first.substring(1) + " of this search as a tab-delimited file.";
        return "The specimen records of this search as a tab-delimited file" + (cap > 0 && total < 0 ? " (up to " + n(cap) + ")" : "") + ".";
    }

    /** "None of these 4,565 specimens has images."; one: "The 1 specimen of this search has no images." */
    public static String noImages(int specimens) {
        if (specimens <= 0) return NO_SPECIMENS;
        if (specimens == 1) return "The 1 specimen of this search has no images.";
        return "None of these " + n(specimens) + " specimens has images.";
    }

    /** "None of these 12 specimens has coordinates."; one: "The 1 specimen of this search has no coordinates." */
    public static String noCoordinates(int specimens) {
        if (specimens <= 0) return NO_SPECIMENS;
        if (specimens == 1) return "The 1 specimen of this search has no coordinates.";
        return "None of these " + n(specimens) + " specimens has coordinates.";
    }

    /**
     * View images: "13 species with images · 184 specimens with images"; one specimen per species: "13 species with
     * images, one specimen each"; more than one page: "· 1–300 shown" (rows: specimens, or species when one each).
     * searchSpecimens: the specimens of the search (for "None of these N specimens has images."; below 0: not known).
     */
    public static String viewImages(int species, int specimens, boolean onePerSpecies, int first, int last, int searchSpecimens) {
        return viewImages(species, specimens, onePerSpecies, first, last, searchSpecimens, false);
    }

    /** fromAll: all specimens read from all of AntWeb's specimens of the search's species (22 Dec 2026), so their
     *  number is not a part of the search's: "1 species with images · 9 specimens with images, from all of AntWeb". */
    public static String viewImages(int species, int specimens, boolean onePerSpecies, int first, int last, int searchSpecimens, boolean fromAll) {
        int rows = onePerSpecies ? species : specimens;
        if (rows <= 0) return searchSpecimens < 0 ? "No specimen of this search has images." : noImages(searchSpecimens);
        List<String> parts = new ArrayList<>();
        if (onePerSpecies) {
            parts.add(n(species) + " species with images, one specimen each");
        } else {
            if (species > 0) parts.add(n(species) + " species with images");
            parts.add(count(specimens, "specimen with images", "specimens with images") + (fromAll ? ", from all of AntWeb" : ""));
        }
        parts.add(shown(rows, first, last));
        return join(parts);
    }

    /**
     * A pasted list of specimen codes with Show = One per species (Brian Fisher, 23 Dec 2026): the part of its count
     * line that counts the rows, in the form of View images, "5 species with images, one specimen each"; specimens
     * not identified to species each keep their row and are counted apart: "· 2 specimens not identified to species".
     * The page's script puts the codes before it and the order after it: "6 codes pasted. 5 species with images, one
     * specimen each. In the order of your list."
     */
    public static String listOne(int species, int unnamed) {
        List<String> parts = new ArrayList<>();
        parts.add(n(species) + " species with images, one specimen each");
        if (unnamed > 0) parts.add(count(unnamed, "specimen not identified to species", "specimens not identified to species"));
        return join(parts);
    }

    /**
     * View images of all specimens of a search with a place that has no imaged specimen (a tester, 22 Dec 2026: the
     * page was a dead end): the images of its species from all of AntWeb are shown instead, and the line says why:
     * "None of these 2 specimens has images; showing images of the same species from all of AntWeb. 1 species with
     * images · 9 specimens with images". line: the count line of what is shown.
     */
    public static String viewImagesInstead(int searchSpecimens, String line) {
        String none = noImages(searchSpecimens);
        return none.substring(0, none.length() - 1) + "; showing images of the same species from all of AntWeb." + (line == null || line.isEmpty() ? "" : " " + line);
    }

    /** All of AntWeb chosen on View images of all specimens for a search of more species than it is offered for
     *  (cap): the search's own specimens are shown, and the line says so. */
    public static String fromCapped(String line, int cap) {
        List<String> parts = new ArrayList<>();
        parts.add(line);
        parts.add("All of AntWeb is not offered for more than " + n(cap) + " species: these are this search's own specimens");
        return join(parts);
    }

    /** "workers", "queens", "males", "majors / soldiers"; one: "worker". Any other key: specimens. */
    static String casteNoun(String caste, int n) {
        if ("worker".equals(caste)) return n == 1 ? "worker" : "workers";
        if ("queen".equals(caste)) return n == 1 ? "queen" : "queens";
        if ("male".equals(caste)) return n == 1 ? "male" : "males";
        if ("major".equals(caste)) return n == 1 ? "major / soldier" : "majors / soldiers";
        return n == 1 ? "specimen" : "specimens";
    }

    /**
     * Compare images: "463 specimens · 21 workers with images"; it follows the Caste choice (queens, males, majors /
     * soldiers; All: "40 specimens with images"). searchSpecimens: the specimens of the search (below 0: not known,
     * the part is left out). fromAll: the images come from all of AntWeb's specimens of the search's species, so the
     * second number is not a part of the first: "21 workers with images, from all of AntWeb".
     */
    public static String compareImages(int searchSpecimens, String caste, int imaged, boolean fromAll) {
        List<String> parts = new ArrayList<>();
        if (searchSpecimens > 0) parts.add(count(searchSpecimens, "specimen", "specimens"));
        if (imaged > 0) parts.add(n(imaged) + " " + casteNoun(caste, imaged) + " with images" + (fromAll ? ", from all of AntWeb" : ""));
        else if ("all".equals(caste) || caste == null) return searchSpecimens < 0 ? "No specimen of this search has images." : noImages(searchSpecimens);
        else parts.add("no " + casteNoun(caste, 1) + " with images");
        return join(parts);
    }

    /**
     * Compare images with Show = One per species (a visitor, 22 Dec 2026: the line stayed "8 queens with images" with
     * 3 shown): "463 specimens · 3 species with images, one queen each", the form of View images' "13 species with
     * images, one specimen each"; under caste All one specimen of each caste is shown: "... one specimen of each
     * caste". species: the species with an image of the view and caste chosen.
     */
    public static String compareImagesOne(int searchSpecimens, String caste, int species, boolean fromAll) {
        boolean all = "all".equals(caste) || caste == null;
        if (species <= 0) return compareImages(searchSpecimens, caste, 0, fromAll);
        List<String> parts = new ArrayList<>();
        if (searchSpecimens > 0) parts.add(count(searchSpecimens, "specimen", "specimens"));
        parts.add(n(species) + " species with images, one " + (all ? "specimen of each caste" : casteNoun(caste, 1) + " each") + (fromAll ? ", from all of AntWeb" : ""));
        return join(parts);
    }

    /** The lines of One per species for each choice of View and Caste, keyed as compareImagesLines. */
    public static Map<String, String> compareImagesLinesOne(int searchSpecimens, boolean fromAll, java.util.function.ToIntBiFunction<String, String> species) {
        Map<String, String> lines = new LinkedHashMap<>();
        for (String view : COMPARE_VIEWS)
            for (String caste : COMPARE_CASTES)
                lines.put(view + "|" + caste, compareImagesOne(searchSpecimens, caste, species.applyAsInt(view, caste), fromAll));
        return lines;
    }

    /** The views and castes of Compare images' switches, in their order. */
    static final String[] COMPARE_VIEWS = {"h", "p", "d", "all"};
    static final String[] COMPARE_CASTES = {"worker", "major", "queen", "male", "all"};

    /**
     * The count line of Compare images for each choice of its View and Caste switches, keyed "h|worker", "all|all":
     * the page's script shows the one of the choice made. imaged: the number of imaged specimens for a view and caste.
     */
    public static Map<String, String> compareImagesLines(int searchSpecimens, boolean fromAll, java.util.function.ToIntBiFunction<String, String> imaged) {
        Map<String, String> lines = new LinkedHashMap<>();
        for (String view : COMPARE_VIEWS)
            for (String caste : COMPARE_CASTES)
                lines.put(view + "|" + caste, compareImages(searchSpecimens, caste, imaged.applyAsInt(view, caste), fromAll));
        return lines;
    }

    /** The hint of the chooser's button to View images: what that view is, and what the chooser is for. */
    public static final String VIEW_ALL_IN_ROWS_TITLE = "One row per specimen, with Zoom; to compare species side by side in columns tick up to "
        + CompareImages.MAX_SPECIES + ".";

    /** The same as a line under the chooser's buttons (23 Dec 2026: a touch screen shows no tooltip). */
    public static final String VIEW_ALL_IN_ROWS_HINT = "One row per specimen, with Zoom. To compare species side by side in columns, tick up to "
        + CompareImages.MAX_SPECIES + ".";

    /**
     * The chooser's button to View images with all specimens (a tester, 22 Dec 2026: "View all images (29
     * specimens)" did not say that it leaves Compare images): "View all images in rows (29 specimens)". specimens:
     * what View images then counts as specimens with images; below 0: not known, no number.
     */
    public static String viewAllInRows(int specimens) {
        return "View all images in rows" + (specimens < 0 ? "" : " (" + count(specimens, "specimen", "specimens") + ")");
    }

    /** Compare images over its limit of species, where the species are chosen first: "4,565 specimens · 27 species with images". */
    public static String compareChooser(int searchSpecimens, int species) {
        List<String> parts = new ArrayList<>();
        if (searchSpecimens > 0) parts.add(count(searchSpecimens, "specimen", "specimens"));
        parts.add(n(species) + " species with images");
        return join(parts);
    }

    /**
     * Field guide: what the guide SHOWS (22 Dec 2026: the line said "27 species" and a yellow bar under the options
     * "10 valid species of 27 names", which read as a contradiction). Names: Valid, the default: "10 valid species of
     * 27 names" ("27 valid species" when every name is one); All names: "27 species"; with Only species with images
     * the number left: "· 6 with images". all: the names of the search; valid: those that are valid species (not
     * read when validOnly is off); kept: the names left after the guide's choices. No name: null.
     */
    public static String fieldGuide(int all, int valid, int kept, boolean validOnly, boolean imagedOnly) {
        if (all <= 0) return null;
        List<String> parts = new ArrayList<>();
        if (!validOnly) parts.add(n(all) + " species");
        else if (valid < all) parts.add(n(valid) + " valid species of " + count(all, "name", "names"));
        else parts.add(n(valid) + " valid species");
        if (imagedOnly) parts.add(n(kept) + " with images");
        return join(parts);
    }

    /**
     * What follows the field guide's count line, as plain text on the same line, when a choice leaves names out:
     * "Choose All names to see the others." (it was a yellow bar). Nothing left out, or nothing left at all (a yellow
     * bar then says how to see them, FieldGuideOptions.note): null.
     */
    public static String fieldGuideHint(int all, int valid, int kept, boolean validOnly, boolean imagedOnly) {
        if (all <= 0 || kept <= 0 || kept >= all) return null;
        boolean byNames = validOnly && valid < all;
        boolean byImages = imagedOnly && kept < (validOnly ? valid : all);
        if (byNames && byImages) return "Choose " + FieldGuideOptions.ALL_NAMES_LABEL + ", or switch off " + FieldGuideOptions.IMAGED_LABEL + ", to see the others.";
        if (byNames) return "Choose " + FieldGuideOptions.ALL_NAMES_LABEL + " to see the others.";
        if (byImages) return "Switch off " + FieldGuideOptions.IMAGED_LABEL + " to see the others.";
        return null;
    }

    /** "27 species: " or, of ticked names, "3 names: " / "1 name: "; nothing counted: "". */
    static String mapLead(int names, boolean ticked) {
        if (names <= 0) return "";
        return n(names) + " " + (!ticked ? "species" : names == 1 ? "name" : "names") + ": ";
    }

    /**
     * Map: "3 names: 463 specimens at 106 localities. One dot per locality, split where species share it." for a map of specimens;
     * for a map of localities (over 1,000 specimens, byLocality) the specimens and the localities are said once and
     * the line says why: "27 species: 4,565 specimens at 403 localities; 375 on the map, 28 without coordinates. One
     * dot per locality." (it was a second, yellow line: "4,565 specimens are more than 1,000, so the map shows one
     * point per locality (403 localities)."). No point: "None of these 12 specimens has coordinates."
     * localities: the localities of the specimens (a map of localities); points: the dots drawn; totalPoints: the
     * dots there would be without the map's cap.
     */
    public static String map(int names, boolean ticked, int specimens, int localities, int points, int totalPoints, boolean byLocality) {
        return map(names, ticked, specimens, localities, points, totalPoints, byLocality, null);
    }

    /**
     * why: on a map of localities, why it is not one of species in their colours (mapWhy; null: no reason to give,
     * the line ends "One dot per locality."): "... One dot per locality: 27 species are too many to colour; tick up
     * to 10 on the species list to see each in its own colour."
     */
    public static String map(int names, boolean ticked, int specimens, int localities, int points, int totalPoints, boolean byLocality, String why) {
        if (specimens <= 0) return NO_SPECIMENS;
        if (points <= 0) return noCoordinates(specimens);
        String lead = mapLead(names, ticked);
        if (!byLocality || localities <= 0)
            return lead + org.calacademy.antweb.Map.statsLine(specimens, 0, points, totalPoints, 0);
        String line = lead + count(specimens, "specimen", "specimens") + " at " + count(localities, "locality", "localities") + "; ";
        if (totalPoints > points) {
            line += "the map shows " + n(points) + " of the " + n(totalPoints) + " localities with coordinates (the first " + n(points)
                + " by species name; narrow the search to see the others).";
        } else {
            int without = Math.max(0, localities - points);
            line += n(points) + " on the map" + (without > 0 ? ", " + n(without) + " without coordinates" : "") + ".";
        }
        return line + " One dot per locality" + (why == null || why.trim().isEmpty() ? "." : ": " + why.trim());
    }

    /** What the dots of a map of specimens are (the one place of the words: Map.DOT_PER_LOCALITY). */
    static final String DOT_PER_SPECIES = org.calacademy.antweb.Map.DOT_PER_LOCALITY;

    /**
     * A map of more than 1,000 specimens that colours its species (MapMode.Mode.COLOURED; Brian Fisher, 22 Dec 2026):
     * it reads like the small map's line with the localities of a big one: "4 names: 2,078 specimens at 333
     * localities; 297 on the map, 36 without coordinates. One dot per locality, split where species share it." localities: the
     * localities of the specimens; onMap: those with coordinates (none: "None of these N specimens has coordinates.").
     */
    public static String mapColoured(int names, boolean ticked, int specimens, int localities, int onMap) {
        if (specimens <= 0) return NO_SPECIMENS;
        if (onMap <= 0) return noCoordinates(specimens);
        int without = Math.max(0, localities - onMap);
        return mapLead(names, ticked) + count(specimens, "specimen", "specimens") + " at " + count(Math.max(localities, onMap), "locality", "localities")
            + "; " + n(onMap) + " on the map" + (without > 0 ? ", " + n(without) + " without coordinates" : "") + ". " + DOT_PER_SPECIES;
    }

    /**
     * Why a map of more than 1,000 specimens is one red dot per locality and not its species in their colours, and
     * what to do: "27 species are too many to colour; tick up to 10 on the species list to see each in its own
     * colour." (more names than the legend has colours, MapMode.MAX_COLOURED_SPECIES; "27 names" of ticked names);
     * "8 species at their localities would be 6,214 dots, more than the 5,000 the map colours; narrow the search, or
     * tick fewer on the species list, to see each in its own colour." (MapMode.MAX_COLOURED_DOTS). No reason to give
     * (one species, nothing with coordinates, a coloured map): null.
     */
    public static String mapWhy(MapMode.Mode mode, int names, boolean ticked, int dots) {
        String noun = !ticked ? "species" : names == 1 ? "name" : "names";
        if (mode == MapMode.Mode.TOO_MANY_SPECIES)
            return n(names) + " " + noun + " are too many to colour; tick up to " + n(MapMode.MAX_COLOURED_SPECIES) + " on the species list to see each in its own colour.";
        if (mode == MapMode.Mode.TOO_MANY_DOTS)
            return n(names) + " " + noun + " at their localities would be " + n(dots) + " dots, more than the " + n(MapMode.MAX_COLOURED_DOTS)
                + " the map colours; narrow the search, or tick fewer on the species list, to see each in its own colour.";
        return null;
    }

    // --------------------------------------------------------------------------- the notice of a view of ticked names

    /** Over this many ticked names the notice names the first NOTICE_FIRST and counts the others. */
    public static final int NOTICE_MAX_NAMES = 6;
    public static final int NOTICE_FIRST = 3;

    /** "Mystrium eques" for "mystrium eques": the first letter of a name in upper case. */
    static String capital(String name) {
        String v = name == null ? "" : name.trim().replaceAll("\\s+", " ");
        return v.isEmpty() ? v : v.substring(0, 1).toUpperCase(Locale.ROOT) + v.substring(1);
    }

    /** "Only the 3 ticked names: " / "Only the 1 ticked name: ". */
    public static String noticeLead(int names) {
        return "Only the " + n(names) + (names == 1 ? " ticked name" : " ticked names") + (names > 0 ? ": " : ".");
    }

    /** The names the notice writes out: all of up to NOTICE_MAX_NAMES, else the first NOTICE_FIRST. */
    public static List<String> noticeNames(List<String> names) {
        List<String> shown = new ArrayList<>();
        if (names == null) return shown;
        int limit = names.size() > NOTICE_MAX_NAMES ? NOTICE_FIRST : names.size();
        for (int i = 0; i < limit; i++) shown.add(capital(names.get(i)));
        return shown;
    }

    /** " and 23 more" after the first names of a long list; else "". */
    public static String noticeMore(int names) {
        return names > NOTICE_MAX_NAMES ? " and " + n(names - NOTICE_FIRST) + " more" : "";
    }

    /** Every ticked name, for the tooltip of a notice that does not write them all out. */
    public static String noticeAll(List<String> names) {
        List<String> all = new ArrayList<>();
        if (names != null) for (String name : names) all.add(capital(name));
        return String.join(", ", all);
    }

    /**
     * The notice of a view narrowed by ticks, as plain text: "Only the 3 ticked names: Mystrium barrybressleri,
     * Mystrium eques, Mystrium janovitzi." (one: "Only the 1 ticked name: A."; over 6: "Only the 26 ticked names: A,
     * B, C and 23 more."). The page writes the names in italics by the site's rule (noticeHtml).
     */
    public static String notice(List<String> names) {
        int size = names == null ? 0 : names.size();
        if (size == 0) return noticeLead(0);
        return noticeLead(size) + String.join(", ", noticeNames(names)) + noticeMore(size) + ".";
    }

    /** The notice as HTML: each name escaped and in italics by the rule for scientific names (SciName.html: the
     *  words that are names in italics, morphospecies codes and "(indet)" upright). */
    public static String noticeHtml(List<String> names) {
        int size = names == null ? 0 : names.size();
        if (size == 0) return noticeLead(0);
        List<String> html = new ArrayList<>();
        for (String name : noticeNames(names))
            html.add(org.calacademy.antweb.util.SciName.html("species", org.calacademy.antweb.util.Html.esc(name)));
        return noticeLead(size) + String.join(", ", html) + noticeMore(size) + ".";
    }

    // ------------------------------------------------------------------------------------ red-flagged specimens

    /** The word that marks a red-flagged specimen where a search shows it: the rows of the Specimens view, View
     *  images, Compare images, the map's popups and the RedFlagged column of the download. */
    public static final String RED_FLAGGED = "Red-flagged";

    /**
     * The line of a search that left red-flagged specimens out (Brian Fisher, 23 Dec 2026: "When some are left out,
     * say so in one line with a link, for example '12 red-flagged specimens not shown: show them.'"): the words
     * before the link, "12 red-flagged specimens not shown:"; null when none was left out (no line). The link's
     * words: redFlaggedShowLink. Written once for every view by search/resultTop.jsp.
     */
    public static String redFlaggedNotShown(int n) {
        if (n <= 0) return null;
        return org.calacademy.antweb.Formatter.commaFormat(n) + (n == 1 ? " red-flagged specimen" : " red-flagged specimens") + " not shown:";
    }

    /** The words of the line's link: "show them", or "show it" for one specimen. */
    public static String redFlaggedShowLink(int n) {
        return n == 1 ? "show it" : "show them";
    }
}
