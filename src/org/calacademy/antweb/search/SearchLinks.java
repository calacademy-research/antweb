package org.calacademy.antweb.search;

import java.util.Set;

/**
 * The links between the views of one advanced search (2026-12-21, Brian Fisher: one tool bar on every result view,
 * each button the same search in another view, so nobody needs the browser's Back). A view is the specimen list, the
 * species list, View images, the map, Compare images, the field guide or a download; all are advancedSearch.do with
 * the same search parameters and another output (and resultRank). Works on the request's own query string, still
 * encoded: nothing is read from the session. Used by web/search/compareImagesLink.jsp (the tool bar) and
 * web/search/searchSummary.jsp (Edit search). No database. Tests: ResultViewsTest, tests/unit/test_result_views.py.
 */
public final class SearchLinks {

    private SearchLinks() { }

    /** The Images page of a taxon the search was opened from (pageToolLinks.jsp); kept from view to view, so every
     *  view links back to it (searchSummary.jsp; the Navigator, 27 Dec 2026: there was no way back). */
    public static final String IMAGES_PAGE = "imagesPage";

    /** The address of an images page of this site without its domain ("images.do?genus=..."), from a page's full
     *  address or from the parameter; null for anything else, so the link never leaves the site. */
    public static String imagesPage(String target) {
        if (target == null || target.length() > 600) return null;
        java.util.regex.Matcher m = java.util.regex.Pattern.compile(
            "(?:https?://[A-Za-z0-9.:-]+)?/?(images\\.do\\?[A-Za-z0-9=&%+._~()*,-]+)").matcher(target);
        return m.matches() ? m.group(1) : null;
    }

    /** "&imagesPage=..." for a link from an images page, "" from any other page. */
    public static String imagesPageParam(String target) {
        String page = imagesPage(target);
        return page == null ? "" : "&" + IMAGES_PAGE + "=" + java.net.URLEncoder.encode(page, java.nio.charset.StandardCharsets.UTF_8);
    }

    /** Parameters that belong to one view of a search, not to the search: a link to another view leaves them out.
     *  The sort (sortBy, sortOrder) is kept, and so is imagesFrom (Compare images and View images share it); one (View
     *  images, "Show: One per species | All specimens", 2026-12-22) is View images' own: the tool bar writes a choice
     *  made there back into its links (keptOne), and the ticks of a species list do not depend on it. */
    static final Set<String> VIEW_PARAMS = Set.of("output", "resultRank", "page", "sorted", "t", "x", "y", "ticked", "ciBack", "mode", "chosen", "one");

    /** What the search form does not need back: the page, the marks of a click and of a ticked choice, and how a
     *  view shows things, which is never a criterion (a visitor, 22 Dec 2026: after "Show: One per species" Edit
     *  search said "This search also has: one = 1" and forced the next search to one per species): one, imagesFrom,
     *  fourth, imgView; the field guide's options are left out of every link (without()). */
    static final Set<String> NOT_FOR_THE_FORM = Set.of("page", "sorted", "t", "x", "y", "ticked", "ciBack", "mode", "chosen", "allName", "allSearchType",
        "one", "imagesFrom", "fourth", "imgView", IMAGES_PAGE, CompareImages.NAMES_VIEW, CompareImages.VIEW_CASTE);
    // (Inventory.PARAM goes along: the form names the list and says that its own result is a specimen search, D-SYS-1)

    /** The name criteria of a view of ticked names, and those of the search it came from (allName, allSearchType). */
    private static final Set<String> TICKED_PARAMS = Set.of("name", "searchType", "allName", "allSearchType");

    /**
     * The search a view of ticked names came from (2026-12-21: after Map of 3 ticked species nothing led back to the
     * 158): the query without the view's own parameters and the ticked names, with the name criterion the search
     * had before the ticks (allName, allSearchType, as the tool bar's script put them in the address), if any.
     */
    public static String allQuery(String query) {
        String rest = without(without(query, VIEW_PARAMS), TICKED_PARAMS);
        String name = null, type = null;
        if (query != null) {
            for (String part : query.split("&")) {
                if (part.startsWith("allName=")) name = part.substring("allName=".length());
                else if (part.startsWith("allSearchType=")) type = part.substring("allSearchType=".length());
            }
        }
        if (name == null || name.isEmpty()) return rest;
        return rest + (rest.isEmpty() ? "" : "&") + "name=" + name + (type == null || type.isEmpty() ? "" : "&searchType=" + type);
    }

    /** "&one=0" or "&one=1" when the address carries that choice of View images' Show switch, else "": added to the
     *  tool bar's links, so the choice is kept from view to view. */
    public static String keptOne(String param) {
        String p = param == null ? "" : param.trim();
        return "0".equals(p) || "1".equals(p) ? "&one=" + p : "";
    }

    private static String without(String query, Set<String> names) {
        return without(query, names, true);
    }

    /** fieldGuideToo: also without the field guide's own choices (false for a link that stays on the same view). */
    private static String without(String query, Set<String> names, boolean fieldGuideToo) {
        StringBuilder q = new StringBuilder();
        if (query == null) return "";
        for (String part : query.split("&")) {
            if (part.isEmpty()) continue;
            int eq = part.indexOf('=');
            String name = eq < 0 ? part : part.substring(0, eq);
            if (names.contains(name)) continue;
            // the field guide's own choices (fgNames, fgImaged, fgCaste, 2026-12-22) go to no other view and not to the form
            if (fieldGuideToo && FieldGuideOptions.PARAMS.contains(name)) continue;
            if (q.length() > 0) q.append('&');
            q.append(part);
        }
        return q.toString();
    }

    /** The search of a query string, for a link to any of its views: every parameter but those of one view. */
    public static String baseQuery(String query) {
        return without(query, VIEW_PARAMS);
    }

    /**
     * The same search and view with red-flagged specimens shown (the link of "12 red-flagged specimens not shown:
     * show them.", search/resultTop.jsp; Brian Fisher, 23 Dec 2026): the request's own query string with the red
     * flag option "include", from the first page; every other parameter stays (the view, the sort, ticked names).
     */
    public static String withRedFlagged(String query) {
        String rest = without(query, Set.of("redFlagOption", "page"), false);
        return rest + (rest.isEmpty() ? "" : "&") + "redFlagOption=" + org.calacademy.antweb.home.SpecimenDb.FLAG_INCLUDE;
    }

    /** The way back from withRedFlagged ("Red-flagged specimens shown: hide them."; review of #557, 29 Dec 2026). */
    public static String withoutRedFlagged(String query) {
        String rest = without(query, Set.of("redFlagOption", "page"), false);
        return rest + (rest.isEmpty() ? "" : "&") + "redFlagOption=" + org.calacademy.antweb.home.SpecimenDb.FLAG_EXCLUDE;
    }

    /**
     * The same search and view with the red-flagged specimens alone (the line's second link, 27 Dec 2026: "show them"
     * leads to thousands of specimens without a way to the three): the option "Only red-flagged" of the search form.
     */
    public static String onlyRedFlagged(String query) {
        String rest = without(query, Set.of("redFlagOption", "page"), false);
        return rest + (rest.isEmpty() ? "" : "&") + "redFlagOption=" + org.calacademy.antweb.home.SpecimenDb.FLAG_ONLY;
    }

    /**
     * The same search and view for another name (OldNameNote: the current valid name of an old one): the query without
     * its names and its page, with the genus, species and subspecies of this name.
     */
    public static String withName(String query, String prettyName) {
        String[] w = prettyName.trim().toLowerCase(java.util.Locale.ROOT).split("\\s+");
        StringBuilder q = new StringBuilder(without(query, NAME_PARAMS, false));
        String[] boxes = {"genus", "species", "subspecies"};
        for (int i = 0; i < w.length && i < boxes.length; i++) {
            if (q.length() > 0) q.append('&');
            q.append(boxes[i]).append('=').append(java.net.URLEncoder.encode(w[i], java.nio.charset.StandardCharsets.UTF_8))
             .append('&').append(boxes[i]).append("SearchType=equals");
        }
        return q.toString();
    }

    /** Every parameter that names a taxon, and the page and ticks that go with the names. */
    private static final Set<String> NAME_PARAMS = Set.of("name", "searchType", "allName", "allSearchType", "ticked", "chosen", "page",
        "subfamily", "subfamilySearchType", "genus", "genusSearchType", "species", "speciesSearchType", "subspecies", "subspeciesSearchType");

    /**
     * The same search narrowed to some of its specimens, listed by specimen (the links of the Species list's
     * "Unidentified material" and of "show them", 23 Dec 2026): the query without its view, with the criteria given
     * in place of those it had for the same fields (SearchTally: species equals "(indet)", a genus, a name), and
     * with Images only when imagedOnly. A name criterion replaces the names of a view of ticked names too.
     */
    public static String narrowed(String query, java.util.Map<String, String> criteria, boolean imagedOnly) {
        java.util.Set<String> drop = new java.util.HashSet<>(criteria.keySet());
        drop.add("imagesOnly");
        if (criteria.containsKey("name")) { drop.add("allName"); drop.add("allSearchType"); }
        StringBuilder q = new StringBuilder(without(baseQuery(query), drop));
        for (java.util.Map.Entry<String, String> e : criteria.entrySet()) {
            if (q.length() > 0) q.append('&');
            q.append(e.getKey()).append('=').append(java.net.URLEncoder.encode(e.getValue(), java.nio.charset.StandardCharsets.UTF_8));
        }
        if (imagedOnly) q.append("&imagesOnly=on");
        return q.append("&resultRank=specimen&output=list").toString();
    }

    /** The search of a query string for the search form (filters.do): the view chosen (output, resultRank) is kept. */
    public static String formQuery(String query) {
        return without(query, NOT_FOR_THE_FORM);
    }

    /** The view a request shows: list (specimens), species (a list by species, genus or subfamily), viewImages, map,
     *  compareImages or fieldGuide. */
    public static String current(String output, String resultRank) {
        if (Output.VIEW_IMAGES.equals(output)) return "viewImages";
        if (Output.COMPARE_IMAGES.equals(output)) return "compareImages";
        if (Output.MAP_SPECIMEN.equals(output) || Output.MAP_LOCALITY.equals(output)) return "map";
        if (Output.FIELD_GUIDE.equals(output)) return "fieldGuide";
        if (Output.isPlaceRows(output)) return output;
        boolean byTaxon = resultRank != null && !resultRank.isEmpty() && !ResultRank.SPECIMEN.equals(resultRank);
        return byTaxon ? "species" : "list";
    }
    // ---------------------------------------------------------------------------------- the browser tab's title

    /** About how many characters of the search line a title holds; a longer line is cut and ends in "...". */
    public static final int TITLE_LINE_MAX = 80;

    /** The name of a view (current()) in a title: "Specimen list", "Species list" (or Genus, Subfamily), "View images",
     *  "Map", "Compare images", "Field guide". */
    public static String viewName(String view, String resultRank) {
        if ("viewImages".equals(view)) return "View images";
        if ("compareImages".equals(view)) return "Compare images";
        if ("map".equals(view)) return "Map";
        if ("fieldGuide".equals(view)) return "Field guide";
        if (Output.LOCALITIES.equals(view)) return "Localities";
        if (Output.COLLECTIONS.equals(view)) return "Collections";
        if ("species".equals(view)) {
            if ("genus".equals(resultRank)) return "Genus list";
            if ("subfamily".equals(resultRank)) return "Subfamily list";
            return "Species list";
        }
        return "Specimen list";
    }

    /**
     * The heading of a result view: the name its tool bar button has ("Specimens", "Species list", "Map"; 2026-12-21:
     * the pages were headed "Advanced Search Results", "Advanced Search Species Results", "Mapping Search Results").
     */
    public static String viewHeading(String view, String resultRank) {
        if (view == null || "list".equals(view)) return "Specimens";
        return viewName(view, resultRank);
    }

    /**
     * The count heading of a list by species, genus or subfamily: "27 species (from 4,565 specimens)", "1 genus (from
     * 1 specimen)"; nouns in lower case (wording review, 22 Dec 2026). taxa null (no list): "(from N specimens)".
     */
    public static String listHeading(String resultRank, Integer taxa, int specimens) {
        String heading = "";
        if (taxa != null) {
            String label = org.calacademy.antweb.Rank.getRankLabel(resultRank, taxa);
            heading = org.calacademy.antweb.Formatter.commaFormat(taxa) + " " + (label == null ? "" : label.toLowerCase(java.util.Locale.ROOT));
        }
        return heading + " (from " + org.calacademy.antweb.Formatter.commaFormat(specimens) + (specimens == 1 ? " specimen)" : " specimens)");
    }

    /** The search line as it stands in a title: one line of plain text (the layout escapes it), cut at a word at
     *  about TITLE_LINE_MAX characters, then "...". */
    public static String titleLine(String searchLine) {
        String line = searchLine == null ? "" : searchLine.replaceAll("\\s+", " ").trim();
        if (line.length() <= TITLE_LINE_MAX) return line;
        String cut = line.substring(0, TITLE_LINE_MAX);
        int space = cut.lastIndexOf(' ');
        if (space >= TITLE_LINE_MAX / 2) cut = cut.substring(0, space);
        // not ending in the dot between two criteria or other punctuation
        cut = cut.replaceAll("[\\s\u00b7,;:(]+$", "");
        return cut + "...";
    }

    /**
     * The title of a result view (2026-12-21, Brian Fisher: two tabs with two searches read the same): "<View name>:
     * <search line> - AntWeb", "Species list: 2 places: Comoros, Mayotte - AntWeb". searchLine: the
     * line the page shows (request attribute searchSummaryLine, AdvancedSearchAction.getSearchLine); null when the
     * page is not a result view of a search: then notASearch, the page's own title. A search with no criterion in
     * its line: "<View name> - AntWeb".
     */
    public static String viewTitle(String viewName, String searchLine, String notASearch) {
        if (searchLine == null) return notASearch;
        String line = titleLine(searchLine);
        return viewName + (line.isEmpty() ? "" : ": " + line) + " - AntWeb";
    }
}
