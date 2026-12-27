package org.calacademy.antweb;

import java.util.*;
import java.util.function.Function;

import org.calacademy.antweb.util.Html;

/**
 * Images help identification wherever the specimen came from (Brian Fisher, 2026-10-27).
 *
 * A user picks a place (a country, adm1, bioregion, museum) to find out what they collected. Specimen counts stay per
 * place (what has been recorded there), but the images of a name are shown from every specimen in AntWeb:
 *
 *  - images.do of a species or subspecies reached with a place shows all of the name's imaged specimens; those of the
 *    place come first and are marked ("from Indonesia"), then the representative specimens (the picked defaults and
 *    the specimen shown for the name), then the others. images.do?...&placeOnly=true shows the place's specimens only.
 *  - the Images column of a place's list shows the images of the ant of the name in AntWeb, from any specimen:
 *    "153 Images" (Brian Fisher, 2026-10-28; from 10-27 to 10-28 it also said "(0 from Comoros)", which wrapped to two
 *    lines and showed "( from Comoros)" where the number script blanks a 0). The link goes to the name's images page,
 *    which says how many imaged specimens are from the place and shows them first. Genus rows in a place show "N species
 *    imaged" instead (speciesImagedCell, 2026-11-02).
 *
 * Pure helpers, no database: tested by test.org.calacademy.antweb.ImagesAnywhereTest.
 */
public final class ImagesAnywhere {

    private ImagesAnywhere() {
    }

    /** Request parameter that narrows a species images page to the specimens of the chosen place. */
    public static final String PLACE_ONLY = "placeOnly";

    /**
     * The children in the order the species images page shows them: the place's specimens first, then the
     * representative specimens, then the rest; each group keeps the order it had (by caste, Caste.sortSpecimenByCasteSubcaste).
     * Codes are compared without regard to case. placeCodes null: the list is returned unchanged.
     */
    public static <T> ArrayList<T> placeFirst(List<T> children, Function<T, String> codeOf, Set<String> placeCodes, java.util.Collection<String> representatives) {
        ArrayList<T> out = new ArrayList<>();
        if (children == null) return out;
        if (placeCodes == null) {
            out.addAll(children);
            return out;
        }
        Set<String> place = lower(placeCodes);
        Set<String> reps = lower(representatives);
        ArrayList<T> repList = new ArrayList<>();
        ArrayList<T> rest = new ArrayList<>();
        for (T child : children) {
            String code = codeOf.apply(child);
            String key = code == null ? null : code.toLowerCase();
            if (key != null && place.contains(key)) out.add(child);
            else if (key != null && reps.contains(key)) repList.add(child);
            else rest.add(child);
        }
        out.addAll(repList);
        out.addAll(rest);
        return out;
    }

    /** True when the species images page can be narrowed to the place: the overview selects specimens (country,
     *  adm1, bioregion, museum; Overview.getOverviewCriteria). Regions, subregions and projects select none, so their
     *  species images pages always showed every specimen. */
    public static boolean hasPlaceSpecimens(Overview overview) {
        return overview != null && !"".equals(overview.getOverviewCriteria());
    }

    /** placeFirst for the children of a species page (specimens; another kind of child keeps its place in the rest). */
    public static ArrayList<Taxon> placeFirstSpecimens(List<Taxon> children, Set<String> placeCodes, java.util.Collection<String> representatives) {
        return placeFirst(children, t -> (t instanceof Specimen) ? ((Specimen) t).getCode() : null, placeCodes, representatives);
    }

    /**
     * The children with label images only after those with an image of the ant, within the place's specimens and
     * within the others (placeCodes null: one group); each part keeps its order. Brian Fisher, 2026-11-14: a specimen
     * whose only images are labels is shown on a species images page, in both views (all of AntWeb and the place only),
     * marked "Label only" (ImageCounts) and never counted as imaged; a label image may show the pinned ant with its
     * labels, and it is easy to skip when not needed. Until then the place-only view showed nothing for such a specimen
     * while the other view showed it among the imaged ones (production: CASENT0810329, NHMB).
     */
    public static <T> ArrayList<T> labelOnlyLast(List<T> children, Function<T, String> codeOf,
                                                java.util.function.Predicate<T> labelOnly, Set<String> placeCodes) {
        ArrayList<T> out = new ArrayList<>();
        if (children == null) return out;
        Set<String> place = placeCodes == null ? null : lower(placeCodes);
        ArrayList<T> placeLabels = new ArrayList<>();
        ArrayList<T> others = new ArrayList<>();
        ArrayList<T> otherLabels = new ArrayList<>();
        for (T child : children) {
            String code = codeOf.apply(child);
            boolean inPlace = place == null || (code != null && place.contains(code.toLowerCase()));
            boolean label = labelOnly.test(child);
            if (inPlace) {
                if (label) placeLabels.add(child); else out.add(child);
            } else {
                if (label) otherLabels.add(child); else others.add(child);
            }
        }
        out.addAll(placeLabels);
        out.addAll(others);
        out.addAll(otherLabels);
        return out;
    }

    /** True when the taxon's images are labels only: no image of the ant, at least one label (ImageCounts). */
    public static boolean isLabelOnly(Taxon t) {
        if (t == null || t.getImages() == null) return false;
        int[] n = ImageCounts.of(t.getImages());
        return n[0] == 0 && n[1] > 0;
    }

    /**
     * "Imaged" on a list's images view (reviews of 21 Dec 2026; the rule of Brian Fisher, 2026-10-27): with the rule's
     * names (the species images view without a caste choice: the names with an image of the ant from any specimen in
     * AntWeb, StatisticsDb.antImagedNames) a child is imaged when its name is one of them, as the place page's
     * "Species imaged" counts; without them (a caste chosen, genus and subfamily rows) when the page shows images for it.
     */
    public static boolean isImaged(Taxon child, Set<String> antImagedNames) {
        if (child == null) return false;
        if (antImagedNames == null) return child.getHasImages();
        return antImagedNames.contains(child.getTaxonName());
    }

    /**
     * A specimen to show for a name that is imaged by the rule when the page's own choice found none (it takes names of
     * three statuses and a first head, profile, dorsal or ventral shot): any specimen filed under the name with an
     * image of the ant, not red-flagged; a head shot first, then the lowest shot number and code. One parameter, the name.
     */
    public static final String ANY_IMAGED_SPECIMEN_SQL = "select s.code from specimen s join image i on i.image_of_id = s.code"
        + " where s.taxon_name = ? and " + org.calacademy.antweb.home.StatisticsDb.ANT_IMAGE
        + " and " + org.calacademy.antweb.home.SpecimenDb.notRedFlagged("s")
        + " order by (lower(i.shot_type) = 'h') desc, i.shot_number, s.code limit 1";

    /** True when the taxon has an image of the ant (labels left out). */
    public static boolean hasAntImage(Taxon t) {
        return t != null && t.getImages() != null && ImageCounts.of(t.getImages())[0] > 0;
    }

    /** labelOnlyLast for the children of a species page (specimens; another kind of child counts as not label only). */
    public static ArrayList<Taxon> labelOnlyLastSpecimens(List<Taxon> children, Set<String> placeCodes) {
        return labelOnlyLast(children, t -> (t instanceof Specimen) ? ((Specimen) t).getCode() : null,
            t -> (t instanceof Specimen) && isLabelOnly(t), placeCodes);
    }

    /** True when the code is one of the place's specimens (case ignored). */
    public static boolean isFromPlace(String code, Set<String> placeCodes) {
        if (code == null || placeCodes == null) return false;
        // placeCodes is stored in lower case (Taxon.setPlaceCodes), so no copy per call: this runs once per specimen.
        return placeCodes.contains(code) || placeCodes.contains(code.toLowerCase());
    }

    public static Set<String> lowerCodes(java.util.Collection<String> codes) {
        return lower(codes);
    }

    private static Set<String> lower(java.util.Collection<String> codes) {
        Set<String> out = new HashSet<>();
        if (codes == null) return out;
        for (String c : codes) if (c != null) out.add(c.toLowerCase());
        return out;
    }

    /**
     * The Images cell of a place's list (taxonReportBody.jsp), as text with HTML: the images of the ant of the name in
     * AntWeb, from any specimen (labels never count; Brian Fisher 2026-10-27, nightly set 4, CountDb.imageCountCrawl).
     *   total      images of the name in AntWeb (the allantwebants list row's Images; -1 when not known),
     *   place      the place's own list row Images, used only when the AntWeb-wide number is not known or lower
     *              (the two rows counted on different nights),
     *   fromPhrase "from Comoros", "in CASC": no longer shown (Brian Fisher 2026-10-28: one number, the cell never
     *              wraps; the name's images page says which images come from the place). Kept for the callers.
     * "N Images" ("1 Image") with N in class "numbers", or "No Images" when N is 0: ImageCounts.text, the one rule.
     */
    public static String imagesColumn(int total, int place, String fromPhrase) {
        int n = Math.max(total, place);
        return ImageCounts.text(n, 0);   // "No Images", "1 Image", "N Images": the one rule of the words
    }

    /**
     * The Images cell of a genus row in a place (Brian Fisher, 2026-11-02, 18:40): of the species and subspecies of the
     * genus in the view, how many have at least one image of the ant anywhere in AntWeb (labels never count;
     * ListView.GenusRows.imaged): "<span class='numbers'>12</span>", a dash when none; the column is headed "Sp. imaged"
     * (Brian Fisher, 2026-11-02, 21:12: the number alone, the words in the heading). Replaces "N Images"
     * on genus rows (every image of the genus in AntWeb). The link (taxonReportBody.jsp) opens the genus's images page in
     * the same view; a genus images page has no place-first order (placeFirst is for species pages).
     */
    public static String speciesImagedCell(int n) {
        if (n <= 0) return "<span class='none-imaged' title='No species of this genus in this view has an image'>&ndash;</span>";
        return "<span class='numbers'>" + n + "</span>";
    }

    /** The number the Images cell shows (imagesColumn): the AntWeb-wide images of the name, or the place's when that
     *  is not known or lower. Used to sort the list by Images (SortTaxaByImages) in the order the cells show. */
    public static int shownImages(TaxonSet ts) {
        if (ts == null) return 0;
        return Math.max(ts.getGlobalImageCount(), ts.getImageCount());
    }

    /**
     * The Images cell of a list row from its TaxonSet: imagesColumn(the allantwebants row's images, the place's row's
     * images, fromPhrase). Never throws (a list row is never lost over its Images cell): on any error "No Images".
     */
    public static String imagesColumn(TaxonSet ts, String fromPhrase) {
        if (ts == null) return "No Images";
        try {
            return imagesColumn(ts.getGlobalImageCount(), ts.getImageCount(), fromPhrase);
        } catch (RuntimeException e) {
            return "No Images";
        }
    }

    /**
     * "N Images" of a name on images.do and the taxonomicPage images view (docs/numbers.md row 56): the same as the
     * Images column of the place's list (imagesColumn: ant images of the name in AntWeb). When the list says No
     * Images but the page shows images of the name (the allantwebants row not read, or counted before the latest
     * images), the images of the ant of the specimen shown.
     */
    public static String childImages(Taxon child, Overview overview) {
        TaxonSet ts = child.getTaxonSet();
        String s = imagesColumn(ts, fromPhrase(overview));
        if (s.startsWith("No ")) {
            int shown = antImagesShown(child.getImages());
            if (shown > 0) return ImageCounts.text(shown, 0);
        }
        return s;
    }

    /** The number childImages shows: the Images column's, or the images of the ant of the specimen shown. */
    public static int childImageCount(Taxon child) {
        int n = shownImages(child.getTaxonSet());
        return n > 0 ? n : antImagesShown(child.getImages());
    }

    /**
     * What the first number of a tile counts on a page of this overview (2026-12-22): "here" for a place of collection
     * (country, adm1, island, region, bioregion), "in CASC" for a museum, "in this list" for a project's list; null
     * for all of AntWeb (allantwebants, or no overview), where both numbers of the tile are AntWeb-wide.
     */
    public static String tileScope(Overview overview) {
        if (overview == null) return null;
        if (overview instanceof Project) return Project.ALLANTWEBANTS.equals(overview.getName()) ? null : "in this list";
        if (overview instanceof Museum) return "in " + ((Museum) overview).getCode();
        return "here";
    }

    private static String tilePart(String number, String words, boolean html) {
        return (html && number != null ? "<span class='numbers'>" + number + "</span>" : number == null ? "" : number)
            + (number == null ? "" : " ") + words;
    }

    private static String[] tileParts(String things, int count, int images, String scope, boolean html) {
        String thing = things == null ? "" : things.trim().toLowerCase(Locale.ROOT);
        String left = "";
        if (!thing.isEmpty() && count >= 0) {
            left = (count == 0 ? "no " + thing : tilePart(String.format(Locale.US, "%,d", count), thing, html))
                + (scope == null ? "" : " " + scope);
        }
        String inAntWeb = scope == null ? "" : " in AntWeb";
        String right = images <= 0 ? "no images" + inAntWeb
            : tilePart(String.format(Locale.US, "%,d", images), images == 1 ? "image" : "images", html) + inAntWeb;
        return new String[] {left, right};
    }

    /**
     * The line of a tile of the Images tab with Shot: Head (taxonChildImageSet.jsp), as HTML: the name's row of the
     * page's list beside its images in all AntWeb, each saying what it counts (2026-12-22; was "1 Specimen" and
     * "70 Images", the place's specimens beside AntWeb's images, unlabelled):
     * "1 specimen here &middot; 70 images in AntWeb". things: "Specimen", "Specimens", "Species", "Genera"
     * (Rank.getNextRankLabel), written in lower case; count: of the page's place or list (below 0: not known, left
     * out); images: images of the ant of the name in AntWeb; scope: tileScope. No query.
     */
    public static String tileCounts(String things, int count, int images, String scope) {
        String[] p = tileParts(things, count, images, scope, true);
        return "<span id=\"next_in_taxon\">" + p[0] + "</span>" + (p[0].isEmpty() ? "" : " &middot; ")
            + "<span class=\"tile_images\">" + p[1] + "</span>";
    }

    /** The same line as plain text, for the tile's tooltip: "1 specimen here · 70 images in AntWeb". */
    public static String tileCountsText(String things, int count, int images, String scope) {
        String[] p = tileParts(things, count, images, scope, false);
        return p[0].isEmpty() ? p[1] : p[0] + " \u00b7 " + p[1];
    }

    private static int tileCount(TaxonSet ts) {
        return ts == null || ts.getRank() == null ? -1 : ts.getSubtaxonCount(1);
    }

    private static String tileThings(TaxonSet ts) {
        int count = tileCount(ts);
        return count < 0 ? null : Rank.getNextRankLabel(ts.getRank(), 1, count);
    }

    /** The specimens of a name that is on the page without being on the place's list (added from the specimens collected
     *  there: ListView.PlaceSpecimens); below 0: not known. */
    private static int addedCount(TaxonSet ts, Taxon child, ListView.PlaceSpecimens here) {
        return here != null && here.has(child.getTaxonName()) ? here.count(child.getTaxonName()) : -1;
    }

    /** False for a name added from specimens: it has no row of the list, so the row's numbers (0) are not its own. */
    private static boolean onList(TaxonSet ts, Overview overview) {
        return tileScope(overview) == null || (ts != null && ts.exists());
    }

    private static int addedImages(Taxon child) {
        ProjTaxon all = org.calacademy.antweb.util.AllAntwebMgr.get(child.getTaxonName());
        return all != null && all.getImageCount() > 0 ? all.getImageCount() : childImageCount(child);
    }

    /**
     * tileCounts of a name on a page: its row of the page's list (TaxonSet) and its images in AntWeb. A name without a row
     * (added from the specimens collected in the place, here) counts those specimens, as the species list does: Tapinoma
     * mg04 had 14 specimens on the list of Comoros and "no specimens here" on its images page (reviewers, 27 Dec 2026).
     */
    public static String tileCounts(Taxon child, Overview overview, ListView.PlaceSpecimens here) {
        TaxonSet ts = child.getTaxonSet();
        if (!onList(ts, overview)) return addedTile(addedCount(ts, child, here), addedImages(child), tileScope(overview), true);
        return tileCounts(tileThings(ts), tileCount(ts), childImageCount(child), tileScope(overview));
    }

    public static String tileCountsText(Taxon child, Overview overview, ListView.PlaceSpecimens here) {
        TaxonSet ts = child.getTaxonSet();
        if (!onList(ts, overview)) return addedTile(addedCount(ts, child, here), addedImages(child), tileScope(overview), false);
        return tileCountsText(tileThings(ts), tileCount(ts), childImageCount(child), tileScope(overview));
    }

    /** The tile of a name that is not on the list: a number of specimens that is not known (below 1) is left out. */
    public static String addedTile(int specimens, int images, String scope, boolean html) {
        int count = specimens > 0 ? specimens : -1;
        String things = count == 1 ? "Specimen" : "Specimens";
        return html ? tileCounts(things, count, images, scope) : tileCountsText(things, count, images, scope);
    }

    /** The images of the ant among the images of a specimen shown (shot type not l, the label). */
    public static int antImagesShown(java.util.Map<String, SpecimenImage> images) {
        return ImageCounts.of(images)[0];
    }

    /** "from Indonesia" for a place (geolocale or bioregion), "in CASC" for a museum; null for a project (a project's
     *  list counts the images of its names' specimens from anywhere). */
    public static String fromPhrase(Overview overview) {
        if (overview == null || overview instanceof Project) return null;
        if (overview instanceof Museum) return "in " + ((Museum) overview).getCode();
        String name = overview.getDisplayName();
        if (name == null) name = overview.getName();
        return "from " + name;
    }
}
