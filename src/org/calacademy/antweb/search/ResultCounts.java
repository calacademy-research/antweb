package org.calacademy.antweb.search;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.calacademy.antweb.util.TaxonWords;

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
 *   Field guide     10 valid species of 27 species   Choose All names to see the others.   (All names: 27 species)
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
        return specimens(total, first, last, imagedShown, -1);
    }

    /**
     * imagedOfSearch: the specimens of the whole search with an image of the ant (below 0: not known). Known, it is
     * the number the line gives, before the rows shown: "4,565 specimens · 183 with images · 1–200 shown" (Brian
     * Fisher, 24 Dec 2026: the line said "5 of these with images", the first 200 rows, where the search has 183).
     * Not known, the number of the rows shown says that it is: "463 specimens · 1–200 shown · 5 of the 200 shown with
     * images".
     */
    public static String specimens(int total, int first, int last, int imagedShown, int imagedOfSearch) {
        if (total <= 0) return NO_SPECIMENS;
        List<String> parts = new ArrayList<>();
        parts.add(count(total, "specimen", "specimens"));
        String shown = shown(total, first, last);
        if (shown == null) {   // one page holds the search: its rows are the search
            int imaged = imagedOfSearch >= 0 ? imagedOfSearch : imagedShown;
            if (imaged > 0) parts.add(n(imaged) + " with images");
            return join(parts);
        }
        if (imagedOfSearch > 0) parts.add(n(imagedOfSearch) + " with images");
        parts.add(shown);
        if (imagedOfSearch < 0 && imagedShown > 0) parts.add(n(imagedShown) + " of the " + n(last - first + 1) + " shown with images");
        return join(parts);
    }

    /** The line over the list's ticks: "Tick species, ..."; a list by genus "Tick genera", by subfamily "Tick
     *  subfamilies" (24 Dec 2026: it said "Tick species" on every list). */
    public static String tickHint(String rank) {
        return "Tick " + rankNoun(rank, 2) + ", then use the buttons above to see only those.";
    }

    /** The same line on the list of ticked names when every box is emptied by hand. */
    public static String untickedHint(String rank) {
        String taxa = rankNoun(rank, 2);
        return "Nothing ticked here: the buttons above show the " + taxa + " of this list. Clear ticks goes back to all " + taxa + " of the search.";
    }

    private static String rankNoun(String rank, int taxa) {
        if ("genus".equals(rank)) return taxa == 1 ? "genus" : "genera";
        if ("subfamily".equals(rank)) return taxa == 1 ? "subfamily" : "subfamilies";
        return TaxonWords.noun(taxa);   // species, subspecies and morphospecies (D-732)
    }

    /**
     * Species list: "26 taxa (10 species, 16 morphospecies) · 1 name not identified to species · 4,565 specimens ·
     * 13 with images · 10 with type specimens". a list by genus or subfamily
     * has none ("5 genera · 1,204 specimens"). A view of ticked names (ticked) has the same form: "3 species · 463
     * specimens · 3 with images · 3 with type specimens". imaged, typed: rows (species)
     * with an imaged specimen, with a type specimen.
     */
    public static String speciesList(String rank, int taxa, int subspecies, int morpho, int indet, int specimens, int imaged, int typed, boolean ticked) {
        if (specimens <= 0 && taxa <= 0) return NO_SPECIMENS;
        List<String> parts = new ArrayList<>();
        // (ticked: until 22 Dec 2026 a view of ticked names left the species out; a visitor missed them: one form)
        if (taxa > 0) {
            boolean species = !"genus".equals(rank) && !"subfamily".equals(rank);
            // "(indet)" names are rows of a list, never among its taxa (D-TAX-1, D-LST-8)
            int counted = species ? taxa - indet : taxa;
            if (counted > 0) parts.add(species ? TaxonWords.taxa(counted - subspecies - morpho, subspecies, morpho) : n(counted) + " " + rankNoun(rank, counted));
            if (species && indet > 0) parts.add(count(indet, "name", "names") + " not identified to species");
        }
        if (specimens > 0) parts.add(count(specimens, "specimen", "specimens"));
        // a list by genus or subfamily names its rows: "34 genera with images" ("34 with images" had no noun, 24 Dec 2026)
        boolean higher = "genus".equals(rank) || "subfamily".equals(rank);
        if (imaged > 0) parts.add(n(imaged) + (higher ? " " + rankNoun(rank, imaged) : "") + " with images");
        if (typed > 0) parts.add(n(typed) + (higher ? " " + rankNoun(rank, typed) : "") + " with type specimens");
        return join(parts);
    }

    /**
     * The count lines of a search by the general rule of taxonomic counts (Brian Fisher, 23 Dec 2026; replaces the
     * count line of 20 October with "1 not identified" among the species): "a specimen contributes to taxonomic
     * counts up to the finest rank at which it has been identified, and no further." Two lines:
     *   first   "4 species (2 named, 2 morphospecies) · 220 specimens · 14 imaged specimens"
     *   second  "3 species with images · 50 specimens identified only to genus (4 imaged): show them"
     * "(indet)" names are never among the species; their specimens are specimens and imaged specimens, and are said
     * apart on the second line ("identified to genus or higher" when the ranks are mixed; the part left out when
     * there are none), as are the names AntCat calls unidentifiable or unrecognized, which are neither. A result
     * with only unidentified specimens: "0 species · 37 specimens · 12 imaged specimens. All 37 are identified only
     * to genus." Built by speciesLines from a SearchTally.
     */
    public static final class SpeciesLines {
        /** The first line. */
        public final String first;
        /** The parts of the second line; each null when it counts nothing. withImages: "3 species with images" and
         *  "2 with type specimens"; unidentified: "50 specimens identified only to genus (4 imaged)", followed on
         *  the page by ": show them" (a link); notRecognized: "2 unrecognized names (5 specimens, 1 imaged)". */
        public final String withImages, unidentified, notRecognized;
        /** "6 specimens in other families (not ants; 1 imaged)": the specimens that are not ants, followed on the
         *  page by ": listed below"; null when the search finds none, or nothing else. */
        public final String otherFamilies;

        /** The specimens of the unidentified part (for "show them", one: "show it"). */
        public final int unidentifiedSpecimens;

        SpeciesLines(String first, String withImages, String unidentified, String notRecognized) {
            this(first, withImages, unidentified, notRecognized, 0);
        }

        SpeciesLines(String first, String withImages, String unidentified, String notRecognized, int unidentifiedSpecimens) {
            this(first, withImages, unidentified, notRecognized, unidentifiedSpecimens, null);
        }

        SpeciesLines(String first, String withImages, String unidentified, String notRecognized, int unidentifiedSpecimens, String otherFamilies) {
            this.otherFamilies = otherFamilies;
            this.unidentifiedSpecimens = unidentifiedSpecimens;
            this.first = first;
            this.withImages = withImages;
            this.unidentified = unidentified;
            this.notRecognized = notRecognized;
        }

        /** The second line as the page reads; "" when it has no part. */
        public String second() {
            List<String> parts = new ArrayList<>();
            parts.add(withImages);
            if (unidentified != null) parts.add(unidentified + ": " + showThem(unidentifiedSpecimens));
            if (notRecognized != null) parts.add(notRecognized + ": " + LISTED_BELOW);
            if (otherFamilies != null) parts.add(otherFamilies + ": " + LISTED_BELOW);
            return join(parts);
        }
    }

    /** The link after the unidentified part: the same search, its unidentified material only, by specimen: "show
     *  them"; one specimen: "show it" (as the line of red-flagged specimens, redFlaggedShowLink). */
    public static String showThem(int specimens) {
        return specimens == 1 ? "show it" : "show them";
    }
    /**
     * View images: the unidentified material of the search is offered only when some of it has an image (Brian
     * Fisher, 24 Dec 2026: it offered "41 specimens identified only to genus: show them" and none of the 41 had an
     * image): "50 specimens identified only to genus, 4 of them with images"; none imaged, or no specimen: null.
     */
    public static String unidentifiedWithImages(int specimens, int imaged, String rank) {
        if (specimens <= 0 || imaged <= 0) return null;
        return count(specimens, "specimen", "specimens") + " " + identifiedTo(rank)
            + (specimens == 1 ? ", with images" : ", " + n(imaged) + " of them with images");
    }

    /** The link after it, on View images: "show the 4 with images"; one: "show it". */
    public static String showImaged(int imaged) {
        return imaged == 1 ? "show it" : "show the " + n(imaged) + " with images";
    }

    /** The link after the part of names not recognized: their section under the species. */
    public static final String LISTED_BELOW = "listed below";

    /** "identified only to genus" (subfamily, family); the ranks mixed: "identified to genus or higher". */
    static String identifiedTo(String rank) {
        return "mixed".equals(rank) || rank == null ? "identified to genus or higher" : "identified only to " + rank;
    }

    /** "50 specimens identified only to genus (4 imaged)"; none imaged: no parenthesis; no specimen: null. */
    public static String unidentified(int specimens, int imaged, String rank) {
        if (specimens <= 0) return null;
        return count(specimens, "specimen", "specimens") + " " + identifiedTo(rank) + (imaged > 0 ? " (" + n(imaged) + " imaged)" : "");
    }

    /** "All 37 are identified only to genus."; one: "It is identified only to genus." */
    static String allUnidentified(int specimens, String rank) {
        return specimens == 1 ? "It is " + identifiedTo(rank) + "." : "All " + n(specimens) + " are " + identifiedTo(rank) + ".";
    }

    /**
     * A result with only unidentified specimens, on every view that counts species: "0 species · 37 specimens · 12
     * imaged specimens. All 37 are identified only to genus." (item 5: the specimens and images are shown, never
     * "no results").
     */
    public static String onlyUnidentified(int specimens, int imaged, String rank) {
        return onlyUnidentified(specimens, imaged, rank, null);
    }

    /** shown: "1–300 shown" on a view of more than one page (View images), else null. */
    public static String onlyUnidentified(int specimens, int imaged, String rank, String shown) {
        List<String> parts = new ArrayList<>();
        parts.add(TaxonWords.taxa(0));
        parts.add(count(specimens, "specimen", "specimens"));
        if (imaged > 0) parts.add(count(imaged, "imaged specimen", "imaged specimens"));
        parts.add(shown);
        return join(parts) + ". " + allUnidentified(specimens, rank);
    }

    /**
     * View images, One per species, of a search whose species have no image while specimens not identified to
     * species have (item 5: never "None of these specimens has images" then): "None of the 2 species of this search
     * has images. 4 imaged specimens are not identified to species." The page adds the link to All specimens.
     */
    public static String noSpeciesImaged(int species, int imagedOthers) {
        String lead = species == 1 ? "The 1 taxon of this search has no images." : "None of the " + n(species) + " taxa of this search has images.";
        return lead + " " + (imagedOthers == 1 ? "1 imaged specimen is" : n(imagedOthers) + " imaged specimens are") + " not identified to species.";
    }

    /** The link of a One per species page with nothing to show while All specimens has rows. */
    public static final String SHOW_ALL_SPECIMENS = "Show all specimens";

    /** "2 unrecognized names (5 specimens, 1 imaged)", "1 unidentifiable name (3 specimens)", both statuses: "3
     *  unidentifiable or unrecognized names (...)": the words of the two AntCat statuses as the site shows them. */
    public static String notRecognized(int names, int specimens, int imaged, boolean unidentifiable, boolean unrecognized) {
        if (names <= 0) return null;
        String kind = unidentifiable && unrecognized ? "unidentifiable or unrecognized" : unidentifiable ? "unidentifiable" : "unrecognized";
        return n(names) + " " + kind + (names == 1 ? " name" : " names") + " (" + count(specimens, "specimen", "specimens")
            + (imaged > 0 ? ", " + n(imaged) + " imaged" : "") + ")";
    }

    /**
     * The specimens of a search that are not ants (Brian Fisher, 23 Dec 2026, the audit rows, item 4: "A search that
     * finds non-ants must say they are not ants, not call them unrecognized names, and must still show them"): "6
     * specimens in other families (not ants; 1 imaged)"; all of one family: "3 specimens in another family (not
     * ants)"; one: "1 specimen in another family (not an ant)". The words of the search's own sentence for them
     * (OtherFamilies.words: "12 specimens in other families match"). None: null.
     */
    public static String otherFamilies(int specimens, int imaged, int families) {
        if (specimens <= 0) return null;
        return count(specimens, "specimen", "specimens") + " " + inOtherFamilies(families) + " (" + notAnts(specimens) + (imaged > 0 ? "; " + n(imaged) + " imaged" : "") + ")";
    }

    static String inOtherFamilies(int families) {
        return families > 1 ? "in other families" : "in another family";
    }

    static String notAnts(int specimens) {
        return specimens == 1 ? "not an ant" : "not ants";
    }

    /** "All 3 are in another family (not ants)."; one: "It is in another family (not an ant)." */
    static String allOtherFamilies(int specimens, int families) {
        return (specimens == 1 ? "It is " : "All " + n(specimens) + " are ") + inOtherFamilies(families) + " (" + notAnts(specimens) + ").";
    }

    /**
     * A result with only specimens of other families, on every view that counts species: "0 species · 3 specimens ·
     * 1 imaged specimen. All 3 are in another family (not ants)." The specimens and images are shown. shown: "1–300
     * shown" on a view of more than one page, else null.
     */
    public static String onlyOtherFamilies(int specimens, int imaged, int families, String shown) {
        return onlyOtherFamilies(specimens, imaged, families, shown, "taxa");
    }

    /** taxa: what the view counts, "species", or "genera" on a list by genus ("0 genera · 3 specimens ..."). */
    public static String onlyOtherFamilies(int specimens, int imaged, int families, String shown, String taxa) {
        List<String> parts = new ArrayList<>();
        parts.add("0 " + taxa);
        parts.add(count(specimens, "specimen", "specimens"));
        if (imaged > 0) parts.add(count(imaged, "imaged specimen", "imaged specimens"));
        parts.add(shown);
        return join(parts) + ". " + allOtherFamilies(specimens, families);
    }

    /**
     * A list by genus: the genus names that are not genera, said apart (Brian Fisher, 23 Dec 2026, the audit rows,
     * item 3: "count valid genera and morphogenera only. Unrecognized genera are shown apart, never hidden."): "1
     * unrecognized genus name (2 specimens, 1 imaged)"; when one of them has another status (a synonym): "2 genus
     * names that are not valid genera (5 specimens)". None: null. The page adds ": listed below".
     */
    public static String generaApart(int names, int specimens, int imaged, boolean allUnrecognized) {
        if (names <= 0) return null;
        String what = allUnrecognized ? (names == 1 ? "unrecognized genus name" : "unrecognized genus names")
            : names == 1 ? "genus name that is not a valid genus" : "genus names that are not valid genera";
        return n(names) + " " + what + " (" + count(specimens, "specimen", "specimens") + (imaged > 0 ? ", " + n(imaged) + " imaged" : "") + ")";
    }

    /** The heading of their section under the genera. */
    public static String generaApartHeading(boolean allUnrecognized) {
        return allUnrecognized ? "Unrecognized genus names" : "Genus names that are not valid genera";
    }

    /** The two count lines of a search from its tally; truncatedAt: where the search stopped (0 or less: not cut). */
    public static SpeciesLines speciesLines(SearchTally t, int truncatedAt) {
        if (t == null || t.specimens <= 0) return new SpeciesLines(NO_SPECIMENS, null, null, null);
        String rank = t.unidentifiedRank();
        boolean only = t.unidentifiedSpecimens() == t.specimens;
        boolean onlyOthers = t.otherFamilySpecimens() == t.specimens;   // every specimen is of another family
        List<String> parts = new ArrayList<>();
        parts.add(TaxonWords.taxa(t.named - t.subspecies, t.subspecies, t.morpho));   // D-732
        parts.add(count(t.specimens, "specimen", "specimens"));
        if (t.imaged > 0) parts.add(count(t.imaged, "imaged specimen", "imaged specimens"));
        String first = truncated(join(parts), truncatedAt);
        if (only) first += ". " + allUnidentified(t.specimens, rank);
        if (onlyOthers) first += ". " + allOtherFamilies(t.specimens, t.otherFamilyCount());
        List<String> have = new ArrayList<>();
        if (t.speciesImaged > 0) have.add(TaxonWords.taxa(t.speciesImaged) + " with images");
        if (t.speciesTyped > 0) have.add(n(t.speciesTyped) + (have.isEmpty() ? " " + TaxonWords.noun(t.speciesTyped) : "") + " with type specimens");
        boolean unidentifiable = false, unrecognized = false;
        for (SearchTally.Group g : t.notRecognized) {
            if (org.calacademy.antweb.Status.UNIDENTIFIABLE.equals(g.status)) unidentifiable = true; else unrecognized = true;
        }
        return new SpeciesLines(first, have.isEmpty() ? null : join(have),
            only ? null : unidentified(t.unidentifiedSpecimens(), t.unidentifiedImaged(), rank),
            notRecognized(t.notRecognized.size(), t.notRecognizedSpecimens(), t.notRecognizedImaged(), unidentifiable, unrecognized),
            t.unidentifiedSpecimens(),
            onlyOthers ? null : otherFamilies(t.otherFamilySpecimens(), t.otherFamilyImaged(), t.otherFamilyCount()));
    }

    /** The species list from its rows (TaxonTable): the kinds, and the rows with images and with types. */
    public static String speciesList(String rank, List<ResultItem> taxa, List<TaxonTable.Row> rows, int specimens, boolean ticked) {
        int size = taxa == null ? 0 : taxa.size();
        int subspecies = 0, morpho = 0, indet = 0, imaged = 0, typed = 0;
        boolean species = !"genus".equals(rank) && !"subfamily".equals(rank);
        for (int i = 0; i < size; i++) {
            if (species && TaxonTable.isIndet(taxa.get(i))) indet++;
            else if (species && TaxonTable.isMorpho(taxa.get(i))) morpho++;
            else if (species && SearchTally.isSubspecies(taxa.get(i).getSubspecies())) subspecies++;
            if (rows != null && i < rows.size() && TaxonTable.imagedSpecies(rank, taxa.get(i), rows.get(i))) imaged++;
            if (rows != null && i < rows.size() && rows.get(i).types > 0) typed++;
        }
        return speciesList(rank, size, subspecies, morpho, indet, specimens, imaged, typed, ticked);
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

    /** Names of taxa without images said on the page, at most; more are counted. */
    static final int MAX_LISTED_NAMES = 20;

    /**
     * The list of names a view of images was opened from, and what became of its taxa without images (D-746, D-747;
     * the words of D-751): "Species list of Réunion · Curated · 59 taxa (43 species, 16 morphospecies). 2 have no images in AntWeb (red-flagged
     * specimens left out): Ponera petila, Carebara fas01."; with images of the place only: "20 have no images from Réunion: ...". Plain text.
     */
    public static String listed(CompareImages compare) {
        String choice = org.calacademy.antweb.StatusSet.choiceLabel(compare.getNamesChoice(), "species");   // the word on the switch Names
        return listed(compare.getListedName(), choice, compare.getListedTaxaWords(), compare.getListedWithoutImages(), compare.isListedAnywhere(), compare.isListedFlaggedLeftOut());
    }

    static String listed(String place, String choice, String taxa, java.util.List<String> without, boolean anywhere, boolean flaggedLeftOut) {
        StringBuilder b = new StringBuilder("Species list of ").append(place).append(DOT).append(choice).append(DOT)
            .append(taxa).append(".");
        if (without.isEmpty()) return b.toString();
        b.append(" ").append(n(without.size())).append(without.size() == 1 ? " has" : " have").append(" no images ")
            .append(anywhere ? "in AntWeb" : "from " + place).append(flaggedLeftOut ? " (red-flagged specimens left out)" : "");
        for (int i = 0; i < without.size() && i < MAX_LISTED_NAMES; i++)
            b.append(i == 0 ? ": " : ", ").append(org.calacademy.antweb.Taxon.getPrettyTaxonName(without.get(i)));
        if (without.size() > MAX_LISTED_NAMES) b.append(" and ").append(n(without.size() - MAX_LISTED_NAMES)).append(" more");
        return b.append(".").toString();
    }

    /** A view opened from a list of names (D-747) whose taxa have no specimen from the place: "No specimens of this taxon
     *  from Reunion (red-flagged specimens left out)." It read "No specimens match this search." */
    public static String noneFromPlace(String place, int taxa, boolean flaggedLeftOut) {
        return "No specimens of " + (taxa == 1 ? "this taxon" : "these taxa") + " from " + place + (flaggedLeftOut ? " (red-flagged specimens left out)" : "") + ".";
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
        return viewImages(species, specimens, onePerSpecies, first, last, searchSpecimens, fromAll, null);
    }

    /** caste: the one caste shown (Brian Fisher, 25 Dec 2026, D-699), or null: "1 species with images · 12 workers with
     *  images"; "5 species with images, one queen each". */
    public static String viewImages(int species, int specimens, boolean onePerSpecies, int first, int last, int searchSpecimens, boolean fromAll, String caste) {
        int rows = onePerSpecies ? species : specimens;
        if (rows <= 0 && caste != null) return "No " + casteNoun(caste, 1) + " with images.";
        if (rows <= 0) return searchSpecimens < 0 ? "No specimen of this search has images." : noImages(searchSpecimens);
        List<String> parts = new ArrayList<>();
        if (onePerSpecies) {
            // counted in all of AntWeb: said here too (production review of 9.5.0, 23 Dec 2026: "140 species with
            // images" under One per species, "122" under All specimens, which had moved to This search)
            parts.add(TaxonWords.taxa(species) + " with images" + (fromAll ? FROM_ALL : ""));
            parts.add(onePerTaxon(caste));
        } else {
            if (species > 0) parts.add(TaxonWords.taxa(species) + " with images");
            parts.add(count(specimens, casteNoun(caste, 1) + " with images", casteNoun(caste, 2) + " with images") + (fromAll ? FROM_ALL : ""));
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
        parts.add(TaxonWords.taxa(species) + " with images");
        parts.add(onePerTaxon(null));
        if (unnamed > 0) parts.add(count(unnamed, "specimen not identified to species", "specimens not identified to species"));
        return join(parts);
    }

    /**
     * View images of all specimens of a search with a place that has no imaged specimen (a tester, 22 Dec 2026: the
     * page was a dead end): the images of its species from all of AntWeb are shown instead, and the line says why:
     * "None of these 2 specimens has images; showing images of the same taxa from all of AntWeb. 1 species with
     * images · 9 specimens with images". line: the count line of what is shown.
     */
    public static String viewImagesInstead(int searchSpecimens, String line) {
        return viewImagesInstead(noImages(searchSpecimens), line);
    }

    /** none: the sentence that says why (noImages, noneFromPlace). */
    static String viewImagesInstead(String none, String line) {
        return none.substring(0, none.length() - 1) + "; showing images of the same taxa from all of AntWeb." + (line == null || line.isEmpty() ? "" : " " + line);
    }

    /** All of AntWeb chosen on View images of all specimens for a search of more species than it is offered for
     *  (cap): the search's own specimens are shown, and the line says so. */
    public static String fromCapped(String line, int cap) {
        List<String> parts = new ArrayList<>();
        parts.add(line);
        parts.add("All of AntWeb is not offered for more than " + n(cap) + " taxa: these are this search's own specimens");
        return join(parts);
    }

    /** "One specimen per taxon", "One queen per taxon": the pages that show one specimen of each (D-732). */
    static String onePerTaxon(String caste) {
        return "One " + casteNoun(caste, 1) + " per taxon";
    }

    /** "workers", "queens", "males", "majors / soldiers"; one: "worker". Any other key: specimens. */
    static String casteNoun(String caste, int n) {
        if ("worker".equals(caste)) return n == 1 ? "worker" : "workers";
        if ("queen".equals(caste)) return n == 1 ? "queen" : "queens";
        if ("male".equals(caste)) return n == 1 ? "male" : "males";
        if ("major".equals(caste)) return n == 1 ? "major / soldier" : "majors / soldiers";
        return n == 1 ? "specimen" : "specimens";
    }

    /** What the images of a number are, by the View chosen: "with a head image", "with a profile image", "with a
     *  dorsal image"; every view (or none given): "with images". */
    static String withImages(String view) {
        if ("h".equals(view)) return "with a head image";
        if ("p".equals(view)) return "with a profile image";
        if ("d".equals(view)) return "with a dorsal image";
        return "with images";
    }

    /** The first number of Compare images' line, the specimens of the search. With images from all of AntWeb the
     *  second number is not a part of it, so it says its scope: "84 specimens in this search" (final review, 24 Dec
     *  2026: "84 specimens · 99 workers with images, from all of AntWeb" gave two scopes in one line; D-NUM-2). */
    private static String ofSearch(int searchSpecimens, boolean fromAll) {
        return count(searchSpecimens, "specimen", "specimens") + (fromAll ? " in this search" : "");
    }

    /** The line with every view: compareImages(searchSpecimens, "all", caste, imaged, fromAll). */
    public static String compareImages(int searchSpecimens, String caste, int imaged, boolean fromAll) {
        return compareImages(searchSpecimens, "all", caste, imaged, fromAll);
    }

    /**
     * Compare images: "463 specimens · 21 workers with a head image"; it follows the View and Caste chosen (queens,
     * males, majors / soldiers; All: "40 specimens with a head image"; every view: "with images"). The number is of
     * the specimens with an image of the view shown, as the Caste buttons, and the line says so (final review, 24 Dec
     * 2026: Head gave Worker 55, All 98 of 103 imaged specimens under the words "with images"; D-IMG-4).
     * searchSpecimens: the specimens of the search (below 0: not known, the part is left out). fromAll: the images
     * come from all of AntWeb's specimens of the search's species, so the second number is not a part of the first:
     * "84 specimens in this search · 99 workers with a head image, from all of AntWeb".
     */
    public static String compareImages(int searchSpecimens, String view, String caste, int imaged, boolean fromAll) {
        List<String> parts = new ArrayList<>();
        if (searchSpecimens > 0) parts.add(ofSearch(searchSpecimens, fromAll));
        if (imaged > 0) parts.add(n(imaged) + " " + casteNoun(caste, imaged) + " " + withImages(view) + (fromAll ? FROM_ALL : ""));
        else if (("all".equals(caste) || caste == null) && withImages(view).equals("with images"))
            return searchSpecimens < 0 ? "No specimen of this search has images." : noImages(searchSpecimens);
        else parts.add("no " + casteNoun(caste, 1) + " " + withImages(view));
        return join(parts);
    }

    /** One per species with every view. */
    public static String compareImagesOne(int searchSpecimens, String caste, int species, boolean fromAll) {
        return compareImagesOne(searchSpecimens, "all", caste, species, 0, fromAll);
    }

    /** One per species with every view, and columns that are not species. */
    public static String compareImagesOne(int searchSpecimens, String caste, int species, int unnamed, boolean fromAll) {
        return compareImagesOne(searchSpecimens, "all", caste, species, unnamed, fromAll);
    }

    /**
     * Compare images with Show = One per species (a visitor, 22 Dec 2026: the line stayed "8 queens with images" with
     * 3 shown): "463 specimens · 3 species with a head image, one queen each", the form of View images' "13 species
     * with images, one specimen each"; under caste All one specimen of each caste is shown: "... one specimen of each
     * caste". species: the species with an image of the view and caste chosen.
     * The columns that are not species ("Lioponera (indet)"; Brian Fisher, 23 Dec 2026: "(indet)" is never in a
     * species count; its specimens stay in Compare images) are counted apart, "220 specimens · 3 species with a head
     * image, one worker each · 1 name not identified to species"; with no species at all: "37 specimens · 0 species
     * with images · 1 name not identified to species". unnamed: those columns with an image of the view and caste.
     */
    public static String compareImagesOne(int searchSpecimens, String view, String caste, int species, int unnamed, boolean fromAll) {
        boolean all = "all".equals(caste) || caste == null;
        if (species <= 0 && unnamed <= 0) return compareImages(searchSpecimens, view, caste, 0, fromAll);
        List<String> parts = new ArrayList<>();
        if (searchSpecimens > 0) parts.add(ofSearch(searchSpecimens, fromAll));
        parts.add(TaxonWords.taxa(species) + " " + withImages(view) + (species > 0 && fromAll ? FROM_ALL : ""));
        if (species > 0) parts.add(all ? "One specimen of each caste per taxon" : onePerTaxon(caste));
        if (unnamed > 0) parts.add(count(unnamed, "name not identified to species", "names not identified to species"));
        return join(parts);
    }

    /** The lines of One per species for each choice of View and Caste, keyed as compareImagesLines. */
    public static Map<String, String> compareImagesLinesOne(int searchSpecimens, boolean fromAll, java.util.function.ToIntBiFunction<String, String> species) {
        return compareImagesLinesOne(searchSpecimens, fromAll, species, (view, caste) -> 0);
    }

    /** unnamed: the columns that are not species, with an image of a view and a caste. */
    public static Map<String, String> compareImagesLinesOne(int searchSpecimens, boolean fromAll, java.util.function.ToIntBiFunction<String, String> species,
                                                            java.util.function.ToIntBiFunction<String, String> unnamed) {
        Map<String, String> lines = new LinkedHashMap<>();
        for (String view : COMPARE_VIEWS)
            for (String caste : COMPARE_CASTES)
                lines.put(view + "|" + caste, compareImagesOne(searchSpecimens, view, caste, species.applyAsInt(view, caste), unnamed.applyAsInt(view, caste), fromAll));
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
                lines.put(view + "|" + caste, compareImages(searchSpecimens, view, caste, imaged.applyAsInt(view, caste), fromAll));
        return lines;
    }

    /**
     * The map's line as HTML with the words "species list" of "tick up to 10 on the species list" made a link to that
     * list of the same search (final review, 24 Dec 2026: the sentence named the list without a way to it). line: the
     * line as text or HTML already made (Map.subtitleHtml); href: the address of the list, not escaped (null: no link).
     */
    public static String linkSpeciesList(String line, String href) {
        if (line == null) return "";
        String words = " on the species list to see each";
        if (href == null || !line.contains(words)) return line;
        return line.replace(words, " on the <a id=\"map_to_species_list\" href=\"" + org.calacademy.antweb.util.Html.escAttr(href) + "\">species list</a> to see each");
    }

    /** The tooltip of the chooser's button to View images. */
    public static final String VIEW_ALL_TITLE = "Opens View images with every specimen that has an image";

    /**
     * The chooser's button to View images with all specimens (a tester, 22 Dec 2026: "View all images (29
     * specimens)" opened one specimen per species). It said "in rows" until 27 Dec 2026 (Brian Fisher: not needed). specimens:
     * what View images then counts as specimens with images; below 0: not known, no number.
     */
    public static String viewAll(int specimens) {
        return viewAll(specimens, false);
    }

    /** fromAll: the number is counted in all of AntWeb (the chooser's From): "(194 specimens, from all of AntWeb)",
     *  so it is not read as the search's own imaged specimens (the Species list's Imaged column adds up to those). */
    public static String viewAll(int specimens, boolean fromAll) {
        return "View all images" + (specimens < 0 ? "" : " (" + count(specimens, "specimen", "specimens") + (fromAll ? FROM_ALL : "") + ")");
    }

    /** Compare images over its limit of species, where the species are chosen first: "4,565 specimens · 27 species with images". */
    public static String compareChooser(int searchSpecimens, int species) {
        return compareChooser(searchSpecimens, species, false);
    }

    /** fromAll: the species are those with an image anywhere in AntWeb: "13 species with images, from all of AntWeb". */
    public static String compareChooser(int searchSpecimens, int species, boolean fromAll) {
        List<String> parts = new ArrayList<>();
        if (searchSpecimens > 0) parts.add(ofSearch(searchSpecimens, fromAll));
        parts.add(TaxonWords.taxa(species) + " with images" + (fromAll ? FROM_ALL : ""));
        return join(parts);
    }

    /** What follows a number of images counted in all of AntWeb; the search's own number before it says "in this
     *  search" (ofSearch), so 4,565 is not read as all of AntWeb (Brian Fisher, 24 Dec 2026). */
    static final String FROM_ALL = ", from all of AntWeb";

    /**
     * The map's line with the specimens that are not species (Brian Fisher, 24 Dec 2026: the map said "26 species:
     * 4,565 specimens" and nothing of the 41 identified only to genus, which every other view says apart): "... One
     * dot per map point. 41 of the specimens are identified only to genus." They are on the map: they are specimens
     * of the search. A line that counts no specimen is left as it is.
     */
    public static String mapUnidentified(String line, int unidentified, String rank) {
        if (line == null || unidentified <= 0 || NO_SPECIMENS.equals(line) || line.startsWith("None of these") || line.startsWith("The 1 specimen of this search has no")) return line;
        return line + " " + n(unidentified) + " of the specimens " + (unidentified == 1 ? "is " : "are ") + identifiedTo(rank) + ".";
    }

    /**
     * View images, One per species, images from all of AntWeb: the line also gives the search's own number (Brian
     * Fisher, 23 Dec 2026, 17:50, D-594: "140 species with images, from all of AntWeb · 122 with images from this
     * search"; the second number is the one All specimens shows). fromSearch below 0: not known, nothing is added.
     */
    public static String viewImagesBoth(String line, int fromSearch) {
        if (line == null || fromSearch < 0) return line;
        String also = DOT + (fromSearch == 0 ? "none" : n(fromSearch)) + " with images from this search";
        // before the rows shown, the last part of every count line: "... · 1,509 with images from this search · 1–300 shown"
        int shown = line.endsWith(" shown") ? line.lastIndexOf(DOT) : -1;
        return shown < 0 ? line + also : line.substring(0, shown) + also + line.substring(shown);
    }

    /**
     * Field guide: what the guide SHOWS (22 Dec 2026: the line said "27 species" and a yellow bar under the options
     * "10 valid species of 27 names", which read as a contradiction). Names: Valid: "10 valid species of
     * 27 species" ("27 valid species" when every name is one); All specimen names, the default: "27 species"; with Only species with images
     * the number left: "· 6 with images". all: the names of the search; named: those of the
     * choice of names; kept: the names left after the guide's choices. No name: null.
     */
    public static String fieldGuide(int all, int named, int kept, String names, boolean imagedOnly) {
        return fieldGuide(all, named, kept, names, imagedOnly, all);
    }

    /**
     * "10 valid species of 27 species" (Brian Fisher, 23 Dec 2026, the audit rows, item 5: "Field guide: "of N
     * species", with the same number as the other views."; it said "of 27 names", though the names of a guide are
     * the species of its search since "(indet)" left them). speciesOfSearch: the species of the search as the
     * Species list and the Map count them (each name once, a subspecies under its own name:
     * AdvancedSearch.countTaxaOfSearch); the guide gives a species and its subspecies one page, so its own
     * number (all) can be smaller. 0 or less: not read, the guide's own number.
     */
    public static String fieldGuide(int all, int named, int kept, String names, boolean imagedOnly, int speciesOfSearch) {
        return fieldGuide(all, named, kept, names, imagedOnly, speciesOfSearch, null);
    }

    /** kinds: {species, subspecies, morphospecies} of the search (AdvancedSearch.countTaxaOfSearch), said after its number
     *  ("Field guide: 26 taxa, with the breakdown in the introductory summary", D-732); null, or not adding up to it: not said. */
    public static String fieldGuide(int all, int named, int kept, String names, boolean imagedOnly, int speciesOfSearch, int[] kinds) {
        if (all <= 0) return null;
        int species = speciesOfSearch > 0 ? speciesOfSearch : all;
        List<String> parts = new ArrayList<>();
        String taxa = kinds == null || kinds[0] + kinds[1] + kinds[2] != species ? TaxonWords.taxa(species) : TaxonWords.taxa(kinds[0], kinds[1], kinds[2]);
        if (names == null) parts.add(taxa);
        else parts.add(n(named) + " " + FieldGuideOptions.what(names, false) + (named < all ? " of " + taxa : ""));
        if (imagedOnly) parts.add(n(kept) + " with images");
        return join(parts);
    }

    /**
     * What follows the field guide's count line, as plain text on the same line, when Only species with images leaves
     * names out. The names a choice of the switch Names leaves out need no words (27 Dec 2026, D-715): the switch on
     * the same line shows the number of each choice. Nothing left out, or nothing left at all (a yellow bar then says
     * how to see them, FieldGuideOptions.note): null. named: the names of the choice; kept: those left after both.
     */
    public static String fieldGuideHint(int named, int kept, boolean imagedOnly) {
        return imagedOnly && kept > 0 && kept < named ? "Switch off " + FieldGuideOptions.IMAGED_LABEL + " to see the others." : null;
    }

    /**
     * Under the switch Names of a field guide whose search has subspecies: why Valid can be smaller than the species and
     * subspecies of the count line ("105 species, 2 subspecies", Valid 106; review of 28 Dec 2026). kinds: {species,
     * subspecies, morphospecies} of the search; no subspecies: null.
     */
    public static String fieldGuideEntries(int[] kinds) {
        return kinds == null || kinds[1] <= 0 ? null : "Valid and Curated count entries of the guide: a species and its subspecies share one entry.";
    }

    /** "26 taxa · ", before the numbers of the map, ticked names or not; nothing counted: "". */
    static String mapLead(int names, boolean ticked) {
        if (names <= 0) return "";
        return TaxonWords.taxa(names) + DOT;   // "26 taxa · 4,565 specimens · 362 unique map points" (D-732)
    }

    /** What the dots of a map of specimens are (the one place of the words: Map.DOT_PER_POINT). */
    static final String DOT_PER_SPECIES = org.calacademy.antweb.Map.DOT_PER_POINT;

    /**
     * The lines over the map of a search (the numbers and their words: MapCounts, D-719; the line leads with the number
     * of species, D-530): "4 names: 2,078 specimens · 292 unique map points · 40 specimens without coordinates", then
     * "333 recorded localities. One dot per map point, split where species share it." drawn: the map points the map
     * draws. coloured: a map with a colour per species; else why it is not (mapWhy; null: no reason to give): "... One
     * dot per map point: 27 species are too many to colour; tick up to 10 on the species list to see each in its own
     * colour." No point: "None of these 12 specimens has coordinates."
     */
    public static String map(int names, boolean ticked, org.calacademy.antweb.MapCounts counts, int drawn, boolean coloured, String why) {
        if (counts.specimens() <= 0) return NO_SPECIMENS;
        if (counts.points() <= 0) return noCoordinates(counts.specimens());
        String cut = org.calacademy.antweb.MapCounts.cutNote(drawn, counts.points(), false);
        String dots = coloured ? DOT_PER_SPECIES
            : "One dot per map point" + (why == null || why.isBlank() ? "." : ": " + why.strip());
        return counts.text(mapLead(names, ticked), (cut.isEmpty() ? "" : cut + " ") + dots);
    }

    /**
     * Why a map of more than 1,000 specimens is one red dot per locality and not its species in their colours, and
     * what to do: "27 species are too many to colour; tick up to 10 on the species list to see each in its own
     * colour." (more names than the legend has colours, MapMode.MAX_COLOURED_SPECIES; "27 names" of ticked names);
     * "8 species at their map points would be 6,214 dots, more than the 5,000 the map colours; narrow the search, or
     * tick fewer on the species list, to see each in its own colour." (MapMode.MAX_COLOURED_DOTS). No reason to give
     * (one species, nothing with coordinates, a coloured map): null.
     */
    public static String mapWhy(MapMode.Mode mode, int names, boolean ticked, int dots) {
        return mapWhy(mode, names, names, ticked, dots);
    }

    /**
     * species: the species of the map by the one rule of taxonomic counts, the number the line starts with ("26
     * species: ..."); legendNames: the names a coloured map would give a colour, which are those and the names of
     * unidentified material ("Mystrium (indet)" has a colour and is no species). The sentence says the line's own
     * number of species (the full run of #522: "26 species: ... 27 species are too many to colour"). Where the species
     * alone would not be the reason, the unidentified names are said too: "10 species and 1 name of unidentified
     * material are too many to colour; ...".
     */
    public static String mapWhy(MapMode.Mode mode, int species, int legendNames, boolean ticked, int dots) {
        int other = Math.max(0, legendNames - Math.max(0, species));
        String counted = TaxonWords.taxa(species);
        String unidentified = count(other, "name of unidentified material", "names of unidentified material");
        if (mode == MapMode.Mode.TOO_MANY_SPECIES) {
            String who = species > MapMode.MAX_COLOURED_SPECIES || other == 0 ? counted : species <= 0 ? unidentified : counted + " and " + unidentified;
            return who + " are too many to colour; tick up to " + n(MapMode.MAX_COLOURED_SPECIES) + " on the species list to see each in its own colour.";
        }
        if (mode == MapMode.Mode.TOO_MANY_DOTS) {
            String who = other == 0 ? counted : species <= 0 ? unidentified : counted + " and " + unidentified;
            return who + " at their map points would be " + n(dots) + " dots, more than the " + n(MapMode.MAX_COLOURED_DOTS)
                + " the map colours; narrow the search, or tick fewer on the species list, to see each in its own colour.";
        }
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

    /** The line on the view Map, which marks them (27 Dec 2026, D-718): no link, there is nothing more to show. */
    public static String redFlaggedOnMap(int n) {
        if (n <= 0) return null;
        return org.calacademy.antweb.Formatter.commaFormat(n) + (n == 1 ? " red-flagged specimen not counted; marked on the map where it has coordinates."
            : " red-flagged specimens not counted; marked on the map where they have coordinates.");
    }

    /** The words of the line's link: "show them", or "show it" for one specimen. */
    public static String redFlaggedShowLink(int n) {
        return n == 1 ? "show it" : "show them";
    }

    /** The words of the line's second link, to the red-flagged specimens alone: "show only them", "show only it". */
    public static String redFlaggedOnlyLink(int n) {
        return n == 1 ? "show only it" : "show only them";
    }
}
