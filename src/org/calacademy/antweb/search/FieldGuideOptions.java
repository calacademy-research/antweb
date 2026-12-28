package org.calacademy.antweb.search;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * The options at the top of the field guide of a search (2026-12-22, Brian Fisher): "Only species with
 * images" and "Caste: Worker | Queen | Male" (which specimen pictures each species), and the switch Names of the
 * other views (27 Dec 2026, D-715: Valid | Curated | All specimen names, the parameter namesView,
 * CompareImages.NAMES_VIEW, which the tool bar's views keep; search/namesSwitch.jsp). The choices are parameters of
 * the address (namesView=valid|curated, fgImaged=1, fgCaste=queen|male); a default writes nothing: every name of the
 * search ("(indet)" is none; until 27 Dec 2026 valid names only, and the guide of 95 species of Eburopone had one;
 * an old link's fgNames=valid still works), with or without images, the caste searched for, else workers. The switches' links keep the
 * other choices (query); the tool bar's other views drop all three (SearchLinks). The 200-species limit and its
 * sentence apply after the filters (filter, note). Pure: no database, nothing from the session. The rows read for it:
 * FieldGuideResultsAction.speciesInfo and castesOf. Used by SearchAction.doFieldGuide and search/fieldGuide-body.jsp.
 * Docs: docs/flows/search.md. Tests: FieldGuideOptionsTest, tests/unit/test_field_guide_options.py,
 * tests/e2e/test_field_guide_compare.py.
 */
public final class FieldGuideOptions {

    public static final String NAMES = "fgNames";
    public static final String IMAGED = "fgImaged";
    public static final String CASTE = "fgCaste";
    /** The parameters of the field guide's own choices: no other view of the search gets them. */
    public static final Set<String> PARAMS = Set.of(NAMES, IMAGED, CASTE);

    public static final String ALL_NAMES_LABEL = "All specimen names";
    public static final String IMAGED_LABEL = "Only taxa with images";
    public static final String CASTE_LABEL = "Caste";
    /** The castes offered, in the order of the switch. */
    public static final List<String> CASTES = List.of("worker", "queen", "male");

    public static final String IMAGED_TITLE = "Leave out the names that have no photograph";

    /** The names shown: StatusSet.LIST_VALID, LIST_VETTED ("curated"), or null for every name of the search. */
    public final String names;
    public final boolean imagedOnly;
    /** The caste of the pictures: worker, queen or male (or the caste searched for, which may be other). */
    public final String caste;
    private final String defaultCaste;

    private FieldGuideOptions(String names, boolean imagedOnly, String caste, String defaultCaste) {
        this.names = names;
        this.imagedOnly = imagedOnly;
        this.caste = caste;
        this.defaultCaste = defaultCaste;
    }

    /**
     * The choices of a request: its parameters namesView (an old link: fgNames), fgImaged and fgCaste, and the caste the search is for
     * (Caste/Subcaste of the form; null when none). A value the page does not offer is the default.
     */
    public static FieldGuideOptions of(String namesView, String fgNames, String fgImaged, String fgCaste, String searchCaste) {
        String byDefault = FieldGuideResultsAction.fieldGuideCaste(null, searchCaste);
        String caste = fgCaste != null && CASTES.contains(fgCaste) ? fgCaste : byDefault;
        return new FieldGuideOptions(CompareImages.namesChoice(namesView != null ? namesView : fgNames), "1".equals(fgImaged), caste, byDefault);
    }

    /** A filter is on: fewer names than the search has may be shown. */
    public boolean filtered() {
        return names != null || imagedOnly;
    }

    public FieldGuideOptions names(String choice) {
        return new FieldGuideOptions(CompareImages.namesChoice(choice), imagedOnly, caste, defaultCaste);
    }

    public FieldGuideOptions imaged(boolean imaged) {
        return new FieldGuideOptions(names, imaged, caste, defaultCaste);
    }

    public FieldGuideOptions caste(String other) {
        return new FieldGuideOptions(names, imagedOnly, CASTES.contains(other) ? other : defaultCaste, defaultCaste);
    }

    /** These choices as parameters, each with its "&"; a default writes nothing. */
    public String params() {
        return CompareImages.namesParam(names) + (imagedOnly ? "&" + IMAGED + "=1" : "")
            + (caste.equals(defaultCaste) ? "" : "&" + CASTE + "=" + caste);
    }

    /** The query string of a request (still encoded) with these choices in the place of the ones it has. */
    public String query(String requestQuery) {
        StringBuilder q = new StringBuilder();
        if (requestQuery != null) {
            for (String part : requestQuery.split("&")) {
                if (part.isEmpty()) continue;
                int eq = part.indexOf('=');
                String name = eq < 0 ? part : part.substring(0, eq);
                if (PARAMS.contains(name) || CompareImages.NAMES_VIEW.equals(name)) continue;
                if (q.length() > 0) q.append('&');
                q.append(part);
            }
        }
        String params = params();
        return q.length() == 0 && !params.isEmpty() ? params.substring(1) : q + params;
    }

    /** What a species is known by in the sets of filter: its genus and species, lower case. */
    public static String key(String genus, String species) {
        return (genus == null ? "" : genus.trim().toLowerCase(Locale.ROOT)) + " " + (species == null ? "" : species.trim().toLowerCase(Locale.ROOT));
    }

    /** The keys of those species whose taxon name (subfamily and genus, species, perhaps a subspecies) is in names. */
    public static Set<String> keysOf(List<String[]> species, java.util.Collection<String> names) {
        Set<String> speciesNames = new java.util.HashSet<>();
        for (String name : names) {
            String[] words = name.trim().toLowerCase(Locale.ROOT).split(" ");
            if (words.length > 1) speciesNames.add(words[0] + " " + words[1]);
        }
        Set<String> keys = new java.util.HashSet<>();
        for (String[] row : species)
            if (row != null && row.length > 2 && row[1] != null && row[2] != null
                && speciesNames.contains(((row[0] == null ? "" : row[0].trim()) + key(row[1], row[2])).toLowerCase(Locale.ROOT))) keys.add(key(row[1], row[2]));
        return keys;
    }

    /**
     * The species of a search, {subfamily, genus, species} each, that these choices keep, in the order given: with
     * Valid those in valid (the keys of the valid species), with Curated these and those in curated, with Only species with images those in imaged.
     */
    public List<String[]> filter(List<String[]> species, Set<String> valid, Set<String> curated, Set<String> imaged) {
        List<String[]> kept = new ArrayList<>();
        for (String[] row : species) {
            if (filtered()) {
                if (row == null || row.length < 3 || row[1] == null || row[2] == null) continue;
                String key = key(row[1], row[2]);
                if (names != null && !valid.contains(key) && !(org.calacademy.antweb.StatusSet.LIST_VETTED.equals(names) && curated.contains(key))) continue;
                if (imagedOnly && !imaged.contains(key)) continue;
            }
            kept.add(row);
        }
        return kept;
    }

    /** What a choice of names shows (D-732): the guide gives a species and its subspecies one page, so its own numbers are of species
     *  and morphospecies, never of taxa, which are counted one by one (D-TAX-1). */
    static String what(String names, boolean imagedOnly) {
        return (names == null ? "species and morphospecies" : org.calacademy.antweb.StatusSet.LIST_VETTED.equals(names) ? "valid species and curated morphospecies" : "valid species")
            + (imagedOnly ? " with images" : "");
    }

    /**
     * The line of a field guide that does not hold every name of its search; null when it does. kept: the names left
     * after the filters; all: the names of the search; max: how many the guide shows (its first, by name).
     */
    public static String note(int kept, int all, String names, boolean imagedOnly, int max) {
        boolean filtered = names != null || imagedOnly;
        String choose = " Add criteria to the search, or tick taxa on the Species list, to choose which.";
        if (!filtered) {
            if (kept <= max) return null;
            // no number of its own: a species and its subspecies are one page here and two names on the count line above
            // ("222 species" over "This search has 204 species", reviewers, 27 Dec 2026)
            return String.format("The field guide shows the first %,d species and morphospecies by name.", max) + choose;
        }
        String what = what(names, imagedOnly);
        if (kept > max)
            return String.format("The field guide shows the first %,d %s by name.", max, what) + choose;
        if (kept >= all) return null;
        if (kept == 0) {
            String undo = names != null && imagedOnly ? "Choose " + ALL_NAMES_LABEL + ", or switch off " + IMAGED_LABEL + ","
                : names != null ? "Choose " + ALL_NAMES_LABEL : "Switch off " + IMAGED_LABEL;
            if (all == 1) return "The 1 species or morphospecies of this search is not among the " + what + ". " + undo + " to see it.";
            return String.format("None of the %,d species and morphospecies of this search is among the %s. %s to see them.", all, what, undo);
        }
        // Some names left out, the others shown: the count line says so ("10 valid species of 27 species", ResultCounts.fieldGuide, and the switch Names shows the numbers). It was said here, in a
        // yellow bar under a count line that read "27 species"; yellow is for the limit and for a guide left empty.
        return null;
    }

    /**
     * The count line under the tool bar of the guide: "27 species \u00b7 4,565 specimens \u00b7 13 with images". species: the
     * species of the search before the guide's own filters. A part that is not known (below 0) is left out; no
     * species: null.
     */
    public static String countLine(int species, int specimens, int imaged) {
        if (species <= 0) return null;
        StringBuilder b = new StringBuilder(org.calacademy.antweb.util.TaxonWords.taxa(species));
        if (specimens >= 0) b.append(String.format(Locale.US, " \u00b7 %,d %s", specimens, specimens == 1 ? "specimen" : "specimens"));
        if (imaged >= 0) b.append(String.format(Locale.US, " \u00b7 %,d with images", imaged));
        return b.toString();
    }

    /** The word of a switch for a caste: "Worker", "Queen", "Male". */
    public static String casteLabel(String caste) {
        return caste == null || caste.isEmpty() ? "" : caste.substring(0, 1).toUpperCase(Locale.ROOT) + caste.substring(1);
    }

    private static String casteName(String key) {
        if ("major".equals(key)) return "major / soldier";
        return "other".equals(key) ? "specimen without a caste" : key;
    }

    /**
     * What an entry says when its species has no image of the caste chosen and another is shown, in the words of
     * Compare images ("No image of a queen: a worker is shown."); null when the caste shown is the one chosen.
     * shownCaste, shownSubcaste: the specimen's own (specimen.caste, subcaste).
     */
    public static String casteNote(String wanted, String shownCaste, String shownSubcaste) {
        String shown = CompareImages.casteKey(shownCaste, shownSubcaste);
        String want = CompareImages.casteKey(wanted, null);
        if (shown.equals(want)) return null;
        return "No image of a " + casteName(want) + ": a " + casteName(shown) + " is shown.";
    }

    private static int casteOrder(String key) {
        return "worker".equals(key) ? 0 : "major".equals(key) ? 1 : "queen".equals(key) ? 2 : "male".equals(key) ? 3 : 4;
    }

    /**
     * The specimen an entry pictures and its note (a visitor, 22 Dec 2026: for a name with a worker and a male
     * imaged, Worker said "No image of a worker: a male is shown." and Male "No image of a male: a worker is
     * shown."). wanted: the caste of the switch; shownCode: the specimen the page's own choice came with (the
     * curator's pick or AntWeb's suggestion; null: none); imaged: the imaged specimens of the name, {code, caste,
     * subcaste}, the best first. Returns {code, note}: the specimen shown when it is of the caste asked for; else a
     * specimen of that caste when the name has one with an image (no note); else the specimen shown, or the first
     * imaged one by caste, with the note that names ITS caste. A shown specimen that is not among the rows stays,
     * without a note. Nothing imaged and nothing shown: {null, null}.
     */
    public static String[] pictured(String wanted, String shownCode, List<String[]> imaged) {
        String want = CompareImages.casteKey(wanted, null);
        String[] shown = null, asked = null, first = null;
        if (imaged != null) {
            for (String[] row : imaged) {
                if (row == null || row.length < 2 || row[0] == null) continue;
                String key = CompareImages.casteKey(row[1], row.length > 2 ? row[2] : null);
                if (shown == null && shownCode != null && shownCode.equalsIgnoreCase(row[0])) shown = row;
                if (asked == null && key.equals(want)) asked = row;
                if (first == null || casteOrder(key) < casteOrder(CompareImages.casteKey(first[1], first.length > 2 ? first[2] : null))) first = row;
            }
        }
        if (shown != null && CompareImages.casteKey(shown[1], shown.length > 2 ? shown[2] : null).equals(want)) return new String[] {shown[0], null};
        if (asked != null) return new String[] {asked[0], null};
        String[] other = shown != null ? shown : shownCode == null ? first : null;
        if (other != null) return new String[] {other[0], casteNote(wanted, other[1], other.length > 2 ? other[2] : null)};
        return new String[] {shownCode, null};
    }
}
