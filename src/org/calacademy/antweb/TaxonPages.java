package org.calacademy.antweb;

import java.util.Locale;

/**
 * Words and small rules of the taxon pages (description.do, browse.do, images.do, the taxon map and the old
 * comparison tools), kept apart from the pages so they can be tested without a server (review of 2026-12-21).
 * Tests: test/org/calacademy/antweb/TaxonPagesTest.java. Docs: docs/flows/taxon-pages.md.
 */
public final class TaxonPages {

    private TaxonPages() {}

    /** Request attribute (Boolean): the taxon has a specimen with coordinates in the place, so its pages show the Map tab. */
    public static final String HAS_MAP = "taxonHasMap";
    /** Request attribute (Boolean.TRUE): the taxon is not drawn on one map (the family); the page offers the subfamily maps. */
    public static final String MAP_TOO_LARGE = "mapTooLarge";

    /** The family is not drawn on one map: its Map tab leads to the maps of its subfamilies. */
    public static boolean isMapTooLarge(String rank) {
        return Rank.FAMILY.equals(rank);
    }

    /** 466130 -> "466,130". */
    public static String number(long n) {
        return String.format(Locale.US, "%,d", n);
    }

    private static String count(long n, String one, String many) {
        return number(n) + " " + (n == 1 ? one : many);
    }

    /**
     * The line above a taxon's large map. capped: the taxon has more localities with coordinates than the map draws.
     * "466,130 specimens at 5,167 localities. The map shows 5,000 of them (the most it can draw), so empty areas may
     * still have records."
     */
    public static String mapSummary(int specimens, int localities, int mapped, boolean capped) {
        String start = count(specimens, "specimen", "specimens") + " at " + count(localities, "locality", "localities");
        if (capped) {
            return start + ". The map shows " + number(mapped) + " of them (the most it can draw), so empty areas may still have records.";
        }
        if (mapped == 0) return start + ". None has coordinates, so there is no map.";
        if (mapped >= localities) return start + (localities == 1 ? ", on the map." : ", all on the map.");
        return start + ". " + number(mapped) + " of them have coordinates and are on the map.";
    }

    private static String clean(String value) {
        if (value == null) return "";
        String v = value.strip();
        return "null".equals(v) ? "" : v;
    }

    /**
     * The line of detail in the popup of a point on a taxon map: "Ranomafana, Madagascar. Collected 2019-03-04"
     * (the locality name, the country and the day collected, each only when known; "" when none is).
     */
    public static String pointDetail(String localityName, String country, String dateCollected) {
        String place = clean(localityName);
        String c = clean(country);
        if (!c.isEmpty()) place = place.isEmpty() ? c : place + ", " + c;
        String date = clean(dateCollected);
        if (date.length() > 10) date = date.substring(0, 10);
        if (date.isEmpty()) return place;
        return place.isEmpty() ? "Collected " + date : place + ". Collected " + date;
    }

    /** What the legend of a taxon's map lists: the genera of a subfamily, else species. */
    public static String mapLegendBy(String rank) {
        return Rank.SUBFAMILY.equals(rank) ? "genus" : "species";
    }

    // ------------------------------------------------------------------ notes for names that are not current

    /** A current name (and the statuses that never had a note: homonym, excluded from Formicidae). */
    public static final String NAME_CURRENT = "current";
    /** A synonym or other name AntCat no longer uses. */
    public static final String NAME_OLD = "old";
    /** An undescribed species under a working code name. */
    public static final String NAME_MORPHO = "morphospecies";
    /** Specimens identified to genus only: "Pheidole (indet)". */
    public static final String NAME_INDET = "indet";
    /** Not valid for another reason (a name AntWeb does not know from AntCat). */
    public static final String NAME_NOT_VALID = "notvalid";

    /**
     * Which note a taxon page shows at its top. Until 2026-12-21 a synonym, a morphospecies and an "(indet)" name all
     * showed the same small red "Note: Not a Valid Taxon Name".
     */
    public static String nameKind(String status, String taxonName, boolean hasCurrentName) {
        if (status == null || Status.VALID.equals(status) || Status.EXCLUDED_FROM_FORMICIDAE.equals(status)
            || Status.HOMONYM.equals(status)) return NAME_CURRENT;
        String name = taxonName == null ? "" : taxonName.toLowerCase(Locale.ROOT);
        if (Status.INDETERMINED.equals(status) || name.contains("(indet)") || name.contains("(undet)")) return NAME_INDET;
        if (Status.MORPHOTAXON.equals(status)) return NAME_MORPHO;
        if (hasCurrentName || Status.SYNONYM.equals(status) || Status.OBSOLETE_COMBINATION.equals(status)
            || Status.OBSOLETE_CLASSIFICATION.equals(status) || Status.ORIGINAL_COMBINATION.equals(status)
            || Status.UNJUSTIFIED_EMENDATION.equals(status) || status.startsWith(Status.UNAVAILABLE)) return NAME_OLD;
        if (Taxon.isMorpho(name)) return NAME_MORPHO;
        return NAME_NOT_VALID;
    }

    private static final String NOTE_OLD_STYLE = "margin:10px 0; padding:10px 14px; border-left:4px solid #c8a200; background:#fff8dc; font-size:1.15em;";
    private static final String NOTE_PLAIN_STYLE = "margin:10px 0; padding:8px 14px; border-left:4px solid #7a9cc6; background:#f2f6fb;";

    /**
     * The note at the top of a taxon page, or null for a current name. prettyName is plain text; currentNameLink is
     * the finished link to the current name (HTML) or null when AntWeb does not know one.
     */
    public static String nameNoteHtml(String kind, String rank, String prettyName, String status, String currentNameLink) {
        if (kind == null || NAME_CURRENT.equals(kind)) return null;
        if (NAME_MORPHO.equals(kind)) {
            return "<div id=\"name_note\" class=\"name_note name_note_morpho\" style=\"" + NOTE_PLAIN_STYLE
                + "\">Morphospecies: an undescribed species under a working code name.</div>";
        }
        if (NAME_INDET.equals(kind)) {
            return "<div id=\"name_note\" class=\"name_note name_note_indet\" style=\"" + NOTE_PLAIN_STYLE
                + "\">Specimens identified to genus only.</div>";
        }
        String name = org.calacademy.antweb.util.SciName.html(rank, org.calacademy.antweb.util.Html.esc(prettyName));
        String statusWords = status == null || status.isBlank() ? "" : " (" + org.calacademy.antweb.util.Html.esc(status) + ")";
        String text;
        if (NAME_OLD.equals(kind) && currentNameLink != null) {
            text = "<b>" + name + " is an old name.</b> The current name is " + currentNameLink + ".";
        } else if (NAME_OLD.equals(kind)) {
            text = "<b>" + name + " is an old name</b>" + statusWords + ".";
        } else {
            text = "<b>" + name + " is not a current valid name</b>" + statusWords + ".";
        }
        return "<div id=\"name_note\" class=\"name_note name_note_old\" style=\"" + NOTE_OLD_STYLE + "\">" + text + "</div>";
    }

    /** An old name with no specimens of its own has nothing to view or compare: its page offers no image tools. */
    public static boolean hidesImageTools(String kind, int specimens) {
        return (NAME_OLD.equals(kind) || NAME_NOT_VALID.equals(kind)) && specimens <= 0;
    }

    /** False for code names and indet names: AntCat and Plazi do not have them, so the page does not link there. */
    public static boolean inCatalogues(String kind) {
        return !NAME_MORPHO.equals(kind) && !NAME_INDET.equals(kind);
    }

    /** The kind of a taxon's name (nameKind) from the taxon itself. */
    public static String nameKind(Taxon taxon) {
        if (taxon == null) return NAME_CURRENT;
        String current = taxon.getCurrentValidName();
        boolean hasCurrent = current != null && !current.isBlank() && !current.equalsIgnoreCase(taxon.getTaxonName());
        return nameKind(taxon.getStatus(), taxon.getTaxonName(), hasCurrent);
    }

    // ------------------------------------------------------------------------------------------ Overview tab

    /** A region as shown: the stored "Antarctica_region" is "Antarctica". */
    public static String regionLabel(String region) {
        if (region == null) return "";
        String label = region.endsWith("_region") ? region.substring(0, region.length() - "_region".length()) : region;
        return label.replace('_', ' ');
    }

    /** True when page text has something to show: words, an image or a video (not only empty tags and spaces). */
    public static boolean hasText(Object html) {
        if (html == null) return false;
        String s = html.toString();
        String lower = s.toLowerCase(Locale.ROOT);
        if (lower.contains("<img") || lower.contains("<iframe") || lower.contains("<video")) return true;
        return !s.replaceAll("<[^>]*>", "").replace("&nbsp;", " ").replace("\u00a0", " ").isBlank();
    }

    private static final String HISTORY_OPEN = "<div class=\"antcat_taxon\">";

    /**
     * AntCat's taxonomic history in two parts: its first lines (the counts, "Extant: 12 valid species", and the
     * line of the name, author and type) and the rest (history items, lists of children, references), each a
     * complete antcat_taxon block. The rest is "" when there is none or when the text is not in AntCat's layout
     * (Exporters::Antweb::TaxonAttributes#taxonomic_history_html): then the first part is the whole text.
     */
    public static String[] splitHistory(String html) {
        if (html == null) return new String[] { "", "" };
        String s = html.strip();
        if (!s.startsWith(HISTORY_OPEN) || !s.endsWith("</div>")) return new String[] { html, "" };
        int at = HISTORY_OPEN.length();
        while (s.startsWith("<p>", at)) {                      // the counts
            int end = s.indexOf("</p>", at);
            if (end < 0) return new String[] { html, "" };
            at = end + "</p>".length();
        }
        if (!s.startsWith("<div>", at)) return new String[] { html, "" };
        int depth = 0;                                          // the name line: to its closing div
        int i = at;
        while (i < s.length()) {
            int open = s.indexOf("<div", i);
            int close = s.indexOf("</div>", i);
            if (close < 0) return new String[] { html, "" };
            if (open >= 0 && open < close) { depth++; i = open + 4; }
            else { depth--; i = close + "</div>".length(); if (depth == 0) break; }
        }
        if (depth != 0) return new String[] { html, "" };
        String rest = s.substring(i, s.length() - "</div>".length());
        if (!hasText(rest)) return new String[] { html, "" };
        return new String[] { s.substring(0, i) + "</div>", HISTORY_OPEN + rest + "</div>" };
    }

    private static final String[] TYPE_FIELD_LABELS = { "Primary type information:", "Secondary type information:", "Type notes:" };

    /**
     * The type fields of the name line each on a line of its own, its label in bold. The three labels are the ones
     * AntCat's export writes (ProtonymSynopsis::TypeFields); the text after them is not read. First occurrence only.
     */
    public static String typeFieldLines(String html) {
        if (html == null) return "";
        String s = html;
        for (String label : TYPE_FIELD_LABELS) {
            int at = s.indexOf(" " + label);
            if (at < 0) continue;
            s = s.substring(0, at) + "<br><b>" + label + "</b>" + s.substring(at + 1 + label.length());
        }
        return s;
    }

    // ------------------------------------------------------------------------------------------- tool names

    /**
     * The old Compare Images (getComparison.do), named for what it shows: "Overview of all species" on a genus,
     * "Overview of all genera" on a subfamily. nextRank is the plural rank of the taxon's children ("Species").
     */
    public static String overviewOfAllLabel(String nextRank) {
        return "Overview of all " + (nextRank == null ? "names" : nextRank.toLowerCase(Locale.ROOT));
    }

    /** The old Map Species / Map Genera (mapComparison.do): "Maps by species", "Maps by genus". */
    public static String mapsByLabel(String nextRank) {
        String one = Rank.getSingularRank(nextRank);
        return "Maps by " + (one == null ? "name" : one.toLowerCase(Locale.ROOT));
    }

    /**
     * The new comparison (Compare images side by side) offers every species of the taxon to choose from: from genus
     * rank down. A subfamily's page listed thousands (9,635 checkboxes on Myrmicinae); there the genus pages offer it.
     */
    public static boolean offersCompareSideBySide(String rank) {
        return Rank.GENUS.equals(rank) || Rank.SPECIES.equals(rank) || Rank.SUBSPECIES.equals(rank);
    }

    /** A child's name as text for a list of images: a fossil name keeps its dagger. Escaped. */
    public static String daggerName(Taxon taxon) {
        if (taxon == null) return "";
        return (taxon.getIsFossil() ? "&dagger;" : "") + org.calacademy.antweb.util.Html.esc(taxon.getPrettyName());
    }

    // ------------------------------------------------------------------------------------------ list sorting

    /**
     * The parameters of a list heading's sort link (taxonReportBody.jsp): the column in its usual order, or, on the
     * column the list is sorted by now, the reverse (orderRev=true); reversed already: back to the usual order.
     */
    public static String sortParams(String column, String orderBy, boolean reversed) {
        String params = "&orderBy=" + column;
        if (column != null && column.equals(orderBy) && !reversed) params += "&orderRev=true";
        return params;
    }

    /**
     * The classes of the heading the list is sorted by, for its arrow (antweb.css): names and dates start A to Z
     * (sorted_up), the other columns with the most first (sorted_down); reversed turns the arrow. "" without a sort.
     */
    public static String sortClass(String orderBy, boolean reversed) {
        if (orderBy == null || orderBy.isEmpty()) return "";
        boolean up = "taxonName".equals(orderBy) || "authorDate".equals(orderBy) || "subgenera".equals(orderBy);
        if (reversed) up = !up;
        return up ? "sorted sorted_up" : "sorted sorted_down";
    }

    // ------------------------------------------------------------------------------------- species Overview

    private static final String[] OVERVIEW_SHOTS = { "h", "p", "d" };

    /** The shots of the ant shown beside a species' Overview, in order: head, profile, dorsal, those the specimen has. */
    public static java.util.List<String> overviewShots(java.util.Map<String, ?> images) {
        java.util.List<String> shots = new java.util.ArrayList<>();
        if (images == null) return shots;
        for (String shot : OVERVIEW_SHOTS) if (images.containsKey(shot)) shots.add(shot);
        return shots;
    }

    /** "h" -> "Head". */
    public static String shotName(String shot) {
        if ("h".equals(shot)) return "Head";
        if ("p".equals(shot)) return "Profile";
        if ("d".equals(shot)) return "Dorsal";
        if ("v".equals(shot)) return "Ventral";
        if ("l".equals(shot)) return "Label";
        return shot == null ? "" : shot;
    }
}
