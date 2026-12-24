package org.calacademy.antweb.search;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * The options at the top of the field guide of a search (2026-12-22, Brian Fisher): "Names: Valid | All names"
 * (Valid: only names whose taxon is valid, so no morphospecies codes and no "(indet)" names), "Only species with
 * images" and "Caste: Worker | Queen | Male" (which specimen pictures each species). The choices are parameters of
 * the address (fgNames=all, fgImaged=1, fgCaste=queen|male); a default writes nothing: valid names (since the
 * wording review of 22 Dec 2026: the guide started with "(indet)"; before, all names), with or without images, the
 * caste searched for, else workers. The switches' links keep the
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

    public static final String NAMES_LABEL = "Names";
    public static final String VALID_LABEL = "Valid";
    public static final String ALL_NAMES_LABEL = "All names";
    public static final String IMAGED_LABEL = "Only species with images";
    public static final String CASTE_LABEL = "Caste";
    /** The castes offered, in the order of the switch. */
    public static final List<String> CASTES = List.of("worker", "queen", "male");

    public static final String VALID_TITLE = "Only names that are valid species: no morphospecies codes, no names identified only to genus (indet)";
    public static final String ALL_NAMES_TITLE = "Every name the specimens of this search are filed under";
    public static final String IMAGED_TITLE = "Leave out the names that have no photograph";

    public final boolean validOnly;
    public final boolean imagedOnly;
    /** The caste of the pictures: worker, queen or male (or the caste searched for, which may be other). */
    public final String caste;
    private final String defaultCaste;

    private FieldGuideOptions(boolean validOnly, boolean imagedOnly, String caste, String defaultCaste) {
        this.validOnly = validOnly;
        this.imagedOnly = imagedOnly;
        this.caste = caste;
        this.defaultCaste = defaultCaste;
    }

    /**
     * The choices of a request: its parameters fgNames, fgImaged and fgCaste, and the caste the search is for
     * (Caste/Subcaste of the form; null when none). A value the page does not offer is the default.
     */
    public static FieldGuideOptions of(String fgNames, String fgImaged, String fgCaste, String searchCaste) {
        String byDefault = FieldGuideResultsAction.fieldGuideCaste(null, searchCaste);
        String caste = fgCaste != null && CASTES.contains(fgCaste) ? fgCaste : byDefault;
        return new FieldGuideOptions(!"all".equals(fgNames), "1".equals(fgImaged), caste, byDefault);
    }

    /** A filter is on: fewer names than the search has may be shown. */
    public boolean filtered() {
        return validOnly || imagedOnly;
    }

    public FieldGuideOptions names(boolean valid) {
        return new FieldGuideOptions(valid, imagedOnly, caste, defaultCaste);
    }

    public FieldGuideOptions imaged(boolean imaged) {
        return new FieldGuideOptions(validOnly, imaged, caste, defaultCaste);
    }

    public FieldGuideOptions caste(String other) {
        return new FieldGuideOptions(validOnly, imagedOnly, CASTES.contains(other) ? other : defaultCaste, defaultCaste);
    }

    /** These choices as parameters, each with its "&"; a default writes nothing. */
    public String params() {
        return (validOnly ? "" : "&" + NAMES + "=all") + (imagedOnly ? "&" + IMAGED + "=1" : "")
            + (caste.equals(defaultCaste) ? "" : "&" + CASTE + "=" + caste);
    }

    /** The query string of a request (still encoded) with these choices in the place of the ones it has. */
    public String query(String requestQuery) {
        StringBuilder q = new StringBuilder();
        if (requestQuery != null) {
            for (String part : requestQuery.split("&")) {
                if (part.isEmpty()) continue;
                int eq = part.indexOf('=');
                if (PARAMS.contains(eq < 0 ? part : part.substring(0, eq))) continue;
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

    /**
     * The species of a search, {subfamily, genus, species} each, that these choices keep, in the order given: with
     * Valid those in valid (the keys of the valid species), with Only species with images those in imaged.
     */
    public List<String[]> filter(List<String[]> species, Set<String> valid, Set<String> imaged) {
        List<String[]> kept = new ArrayList<>();
        for (String[] row : species) {
            if (filtered()) {
                if (row == null || row.length < 3 || row[1] == null || row[2] == null) continue;
                String key = key(row[1], row[2]);
                if (validOnly && !valid.contains(key)) continue;
                if (imagedOnly && !imaged.contains(key)) continue;
            }
            kept.add(row);
        }
        return kept;
    }

    private static String what(boolean validOnly, boolean imagedOnly) {
        return (validOnly ? "valid species" : "species") + (imagedOnly ? " with images" : "");
    }

    /**
     * The line of a field guide that does not hold every name of its search; null when it does. kept: the names left
     * after the filters; all: the names of the search; max: how many the guide shows (its first, by name).
     */
    public static String note(int kept, int all, boolean validOnly, boolean imagedOnly, int max) {
        boolean filtered = validOnly || imagedOnly;
        String choose = " Add criteria to the search, or tick species on the Species list, to choose which.";
        if (!filtered) {
            if (kept <= max) return null;
            return String.format("This search has %,d species; the field guide shows the first %,d by name.", kept, max) + choose;
        }
        String what = what(validOnly, imagedOnly);
        if (kept > max)
            return String.format("This search has %,d %s of %,d species; the field guide shows the first %,d by name.", kept, what, all, max) + choose;
        if (kept >= all) return null;
        if (kept == 0) {
            String undo = validOnly && imagedOnly ? "Choose " + ALL_NAMES_LABEL + ", or switch off " + IMAGED_LABEL + ","
                : validOnly ? "Choose " + ALL_NAMES_LABEL : "Switch off " + IMAGED_LABEL;
            if (all == 1) return "The 1 species of this search is not a " + what + ". " + undo + " to see it.";
            return String.format("None of the %,d species of this search is a %s. %s to see them.", all, what, undo);
        }
        // Some names left out, the others shown: the count line says so ("10 valid species of 27 names   Choose All
        // names to see the others.", ResultCounts.fieldGuide and fieldGuideHint, 22 Dec 2026). It was said here, in a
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
        StringBuilder b = new StringBuilder(String.format(Locale.US, "%,d species", species));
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
