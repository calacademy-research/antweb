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
     * The lines above a taxon's large map (MapCounts: "1,404 specimens · 302 unique map points · 17 specimens without
     * coordinates", "333 recorded localities"). drawn: the map points the map draws; fewer than there are: "... The map
     * shows 5,000 of the 5,167 map points, an even sample (the most it can draw), so empty areas may still have records."
     */
    public static String mapSummary(MapCounts counts, int drawn) {
        return counts.text("", counts.points() == 0 ? "None has coordinates, so there is no map." : MapCounts.cutNote(drawn, counts.points(), true));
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
        return nameNoteHtml(kind, rank, prettyName, status, currentNameLink, null);
    }

    /** AntCat's page of a name (https://www.antcat.org/catalog/ID), or null when AntWeb has no AntCat id for it. */
    public static String antcatUrl(int antcatId) {
        return antcatId > 0 ? "https://www.antcat.org/catalog/" + antcatId : null;
    }

    /**
     * What an old name is to its current valid name, in AntCat's words, from the status stored from AntCat: "a
     * synonym of", "an obsolete combination of" ...; null for an unavailable name and for a status without such words
     * (the note then names the current valid name in a sentence of its own).
     */
    static String oldNameWords(String status) {
        if (status == null) return null;
        switch (status) {
            case Status.SYNONYM: return "a synonym of";
            case Status.OBSOLETE_COMBINATION: return "an obsolete combination of";
            case Status.ORIGINAL_COMBINATION: return "the original combination of";
            case Status.OBSOLETE_CLASSIFICATION: return "an obsolete classification of";
            case Status.UNJUSTIFIED_EMENDATION: return "an unjustified emendation of";
            case Status.UNAVAILABLE_MISSPELLING: return "a misspelling of";
            default: return null;
        }
    }

    /**
     * An old name and its current valid name in one plain-text sentence (the caller escapes it): "Ochetellus itoi
     * abbotti is a synonym of Ochetellus glaber." Used where no link fits: the hints of a search that finds nothing.
     */
    public static String oldNameSentence(String prettyName, String status, String currentPrettyName) {
        String words = oldNameWords(status);
        if (words != null) return prettyName + " is " + words + " " + currentPrettyName + ".";
        if (status != null && status.startsWith(Status.UNAVAILABLE))
            return prettyName + " is an unavailable name. The current valid name is " + currentPrettyName + ".";
        return prettyName + " is not a current valid name. The current valid name is " + currentPrettyName + ".";
    }

    /**
     * A taxon row that is an old name with a current valid name other than itself: {its name, the current valid
     * name, its status, its taxon_name}, the names as shown ("Ochetellus itoi abbotti", "Ochetellus glaber"); null for any other row
     * (current names, morphospecies, names without a current valid name). TaxonMgr keeps these for the search box.
     */
    public static String[] oldNameEntry(String status, String taxonName, String currentValidName) {
        if (taxonName == null || currentValidName == null || currentValidName.isBlank()) return null;
        String current = currentValidName.strip().toLowerCase(Locale.ROOT);
        if (current.equals(taxonName.toLowerCase(Locale.ROOT)) || !NAME_OLD.equals(nameKind(status, taxonName, true))) return null;
        String shown = Taxon.getPrettyTaxonName(taxonName), currentShown = Taxon.getPrettyTaxonName(current);
        if (shown == null || currentShown == null || shown.isBlank() || currentShown.isBlank() || shown.equalsIgnoreCase(currentShown)) return null;
        return new String[] { shown, currentShown, status, taxonName };
    }

    /**
     * As nameNoteHtml above; an old name says what it is in AntCat's words, from its status (a user, 2026-12-21:
     * "Ochetellus itoi abbotti is a synonym of Ochetellus glaber"; before: "is an old name. The current name is"),
     * and antcatUrl, when not null, adds a link to the name in AntCat (antcatUrl(id)).
     */
    public static String nameNoteHtml(String kind, String rank, String prettyName, String status, String currentNameLink, String antcatUrl) {
        return nameNoteHtml(kind, rank, prettyName, status, currentNameLink, antcatUrl, null);
    }

    /** The link to the current name followed by its author and year, "Iridomyrmex anceps (Roger, 1863)"; authorDate as stored. */
    public static String withAuthor(String currentNameLink, String authorDate) {
        String author = org.calacademy.antweb.upload.ReplacedHomonyms.plain(authorDate);
        return currentNameLink == null || author.isEmpty() ? currentNameLink : currentNameLink + " " + org.calacademy.antweb.util.Html.esc(author);
    }

    /**
     * As above; statusActHtml: AntCat's phrase, the published treatment that supports the name's current status (upload.StatusAct, safe HTML with
     * its links), "" or null when AntCat has none. The phrase stands in place of AntWeb's own sentence, so the status is
     * not said twice; the current valid name follows with its link (Brian Fisher, 30 Dec 2026), unless the phrase names it:
     * then the name in the phrase is the link (actWithCurrentNameLinked).
     */
    public static String nameNoteHtml(String kind, String rank, String prettyName, String status, String currentNameLink, String antcatUrl,
                                      String statusActHtml) {
        if (kind == null || NAME_CURRENT.equals(kind)) return null;
        if (NAME_MORPHO.equals(kind)) {
            return "<div id=\"name_note\" class=\"name_note name_note_morpho\" style=\"" + NOTE_PLAIN_STYLE
                + "\">Morphospecies: an undescribed species under a working code name.</div>";
        }
        if (NAME_INDET.equals(kind) && prettyName != null && prettyName.matches(".* [a-z]+ x [a-z]+")) {
            return "<div id=\"name_note\" class=\"name_note name_note_hybrid\" style=\"" + NOTE_PLAIN_STYLE
                + "\">Specimens identified as hybrids. They count for the genus, not as a species.</div>";
        }
        if (NAME_INDET.equals(kind)) {
            return "<div id=\"name_note\" class=\"name_note name_note_indet\" style=\"" + NOTE_PLAIN_STYLE
                + "\">Specimens identified to genus only.</div>";
        }
        String name = org.calacademy.antweb.util.SciName.html(rank, org.calacademy.antweb.util.Html.esc(prettyName));
        String statusWords = status == null || status.isBlank() ? "" : " (" + org.calacademy.antweb.util.Html.esc(status) + ")";
        String text;
        String words = oldNameWords(status);
        if (statusActHtml != null && !statusActHtml.isBlank()) {
            // Where the phrase already names the current valid name, that name is the link and no sentence repeats it (Brian Fisher, 1 Jan 2027).
            String linked = actWithCurrentNameLinked(statusActHtml, currentNameLink);
            text = "<b>" + name + ":</b> <span id=\"name_note_act\">" + (linked != null ? linked : statusActHtml) + "</span>."
                + (currentNameLink == null || linked != null ? "" : " The current valid name is " + currentNameLink + ".");
        } else if (NAME_OLD.equals(kind) && currentNameLink != null && words != null) {
            text = "<b>" + name + " is " + words + " " + currentNameLink + ".</b>";
        } else if (NAME_OLD.equals(kind) && currentNameLink != null && status != null && status.startsWith(Status.UNAVAILABLE)) {
            text = "<b>" + name + " is an unavailable name.</b> The current valid name is " + currentNameLink + ".";
        } else if (NAME_OLD.equals(kind) && currentNameLink != null) {
            text = "<b>" + name + " is not a current valid name</b>" + statusWords + ". The current valid name is " + currentNameLink + ".";
        } else if (NAME_OLD.equals(kind)) {
            text = "<b>" + name + " is an old name</b>" + statusWords + ".";
        } else {
            text = "<b>" + name + " is not a current valid name</b>" + statusWords + ".";
        }
        if (antcatUrl != null && NAME_OLD.equals(kind))
            text += " <a id=\"name_note_antcat\" href=\"" + org.calacademy.antweb.util.Html.escAttr(antcatUrl) + "\">See this name in AntCat</a>.";
        return "<div id=\"name_note\" class=\"name_note name_note_old\" style=\"" + NOTE_OLD_STYLE + "\">" + text + "</div>";
    }

    /**
     * AntCat's phrase with the current valid name turned into the link to its AntWeb page, or null where the phrase does
     * not name it ("Treated as a species in ...": there the sentence "The current valid name is ..." still says it).
     * D-766, Brian Fisher, 1 Jan 2027: "Where the synonym statement already gives the current valid name, please remove
     * the subsequent sentence repeating that name. Link the valid name directly to its AntWeb page". The name is found
     * only as the link shows it (same markup), as a whole name and outside any link of the phrase; otherwise null, and
     * the page repeats the name rather than guess.
     */
    static String actWithCurrentNameLinked(String actHtml, String currentNameLink) {
        if (actHtml == null || currentNameLink == null) return null;
        java.util.regex.Matcher link = java.util.regex.Pattern.compile("^(<a [^>]*>)(.+?)</a>").matcher(currentNameLink);
        if (!link.find() || link.group(2).isBlank()) return null;
        String shown = link.group(2);
        for (int at = actHtml.indexOf(shown); at >= 0; at = actHtml.indexOf(shown, at + 1)) {
            int end = at + shown.length();
            boolean wholeName = (at == 0 || !Character.isLetterOrDigit(actHtml.charAt(at - 1)))
                && (end == actHtml.length() || !Character.isLetterOrDigit(actHtml.charAt(end)));
            boolean insideALink = actHtml.lastIndexOf("<a ", at) > actHtml.lastIndexOf("</a>", at);
            if (wholeName && !insideALink) return actHtml.substring(0, at) + link.group(1) + shown + "</a>" + actHtml.substring(end);
        }
        return null;
    }

    /** An old name with no specimens of its own has nothing to view or compare: its page offers no image tools. */
    public static boolean hidesImageTools(String kind, int specimens) {
        return (NAME_OLD.equals(kind) || NAME_NOT_VALID.equals(kind)) && specimens <= 0;
    }

    /** False for code names and indet names: AntCat and Plazi do not have them, so the page does not link there. */
    public static boolean inCatalogues(String kind) {
        return !NAME_MORPHO.equals(kind) && !NAME_INDET.equals(kind);
    }

    /**
     * The note of a specimen page: nameNoteHtml's text about one specimen. Until 26 Dec 2026 a specimen page showed a
     * red "Note: Not a Valid Taxon Name" for a hybrid, an "(indet)" name and a morphospecies alike.
     */
    public static String specimenNameNoteHtml(String nameNoteHtml) {
        if (nameNoteHtml == null) return null;
        return nameNoteHtml
            .replace("Specimens identified as hybrids. They count for the genus, not as a species.",
                     "Identified as a hybrid of two species. The specimen counts for the genus, not as a species.")
            .replace("Specimens identified to genus only.", "Identified to genus only.");
    }

    /** The name the note is about, as a page writes it. A specimen's own getPrettyName is in capitals ("SOLENOPSIS
     *  INVICTA X RICHTERI"), so until 26 Dec 2026 a hybrid's specimen page said "Identified to genus only." */
    public static String noteName(Taxon taxon) {
        if (!(taxon instanceof Specimen)) return taxon.getPrettyName();
        String name = taxon.getTaxonName();
        return name == null || name.isBlank() ? taxon.getPrettyName() : Taxon.getPrettyTaxonName(name);
    }

    /** The rank of that name: a specimen's name is a species' or a subspecies'. */
    public static String noteRank(Taxon taxon) {
        return taxon instanceof Specimen ? Rank.SPECIES : taxon.getRank();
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

    /**
     * The heading and browser title of that page, as its link reads: "Overview of all species of Mystrium" (2026-12-21;
     * it was "Comparison within genus Mystrium", titled "Comparison Tool"). Plain text.
     */
    public static String overviewOfAllHeading(String nextRank, String prettyName) {
        String name = prettyName == null ? "" : prettyName.trim();
        return overviewOfAllLabel(nextRank) + (name.isEmpty() ? "" : " of " + name);
    }

    /**
     * Where the old address of the overview goes (Brian Fisher, 29 Dec 2026, D-739): getComparison.do without a shot
     * and without ticked names is redirected to the Images tab of the same taxon, "images.do?" + the same query
     * without pr (the tab the link was on). A request with shot= (the old one-view page) is not redirected.
     */
    public static String imagesTabOfOldOverview(String query) {
        String q = query == null ? "" : query.replaceAll("(^|&)pr=[^&]*", "").replaceFirst("^&", "");
        return "images.do" + (q.isEmpty() ? "" : "?" + q);
    }

    /** True for a request of the old overview that the Images tab answers: no shot, no ticked names. */
    public static boolean oldOverviewGoesToImagesTab(String shot, String[] chosen) {
        return shot == null && (chosen == null || chosen.length == 0);
    }

    /** The old Map Species / Map Genera (mapComparison.do): "Maps by species", "Maps by genus". */
    public static String mapsByLabel(String nextRank) {
        String one = Rank.getSingularRank(nextRank);
        return "Maps by " + (one == null ? "name" : one.toLowerCase(Locale.ROOT));
    }

    /** The heading and browser title of that page, as its button: "Maps by species of genus Mystrium" (27 Dec 2026; it
     *  was "Map Comparison"). Plain text. */
    public static String mapsByHeading(String nextRank, String rank, String prettyName) {
        return mapsByLabel(nextRank) + " of " + rank + " " + prettyName;
    }

    /** The browser title of the tab Genera, Species or Specimens of a taxon (browse.do), as its link: "Species of genus
     *  Mystrium in All AntWeb" (27 Dec 2026; it was "Browsing genus Mystrium in All AntWeb"). Plain text. */
    public static String listTitle(String rank, String prettyName, String place) {
        String of = Rank.FAMILY.equals(rank) ? "Subfamilies" : Rank.SUBFAMILY.equals(rank) ? "Genera" : Rank.GENUS.equals(rank) ? "Species" : "Specimens";
        return of + " of " + rank + " " + prettyName + (place == null || place.isBlank() ? "" : " in " + place);
    }

    /** The browser title of a field guide of a taxon or a place: its heading (FieldGuide.getTitle). Plain text. */
    public static String fieldGuideTitle(String title) {
        String t = title == null ? "" : title.replaceAll("\\s+", " ").trim();
        return "Field Guide" + (t.isEmpty() ? "" : " " + t) + " - AntWeb";
    }

    /**
     * The new comparison (Compare images) offers every species of the taxon to choose from: from genus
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

    // ------------------------------------------------------------------------------------- species Overview

    private static final String[] OVERVIEW_SHOTS = { "h", "p", "d" };

    /** The shots of the ant shown beside a species' Overview, in order: head, profile, dorsal, those the specimen has. */
    public static java.util.List<String> overviewShots(java.util.Map<String, ?> images) {
        java.util.List<String> shots = new java.util.ArrayList<>();
        if (images == null) return shots;
        for (String shot : OVERVIEW_SHOTS) if (images.containsKey(shot)) shots.add(shot);
        return shots;
    }

    /** "Mystrium camillae, CASENT0123456": the species (linked) and specimen (linked) whose shots a page shows; null without one. */
    public static String shownSpecimenHtml(java.sql.Connection connection, java.util.Map<String, SpecimenImage> images) throws java.sql.SQLException {
        java.util.List<String> shots = overviewShots(images);
        if (shots.isEmpty()) return null;
        String code = images.get(shots.get(0)).getCode();
        if (code == null) return null;
        try (java.sql.PreparedStatement stmt = connection.prepareStatement("select taxon_name from specimen where code = ?")) {
            stmt.setString(1, code);
            try (java.sql.ResultSet r = stmt.executeQuery()) {
                return shownSpecimenHtml(r.next() ? r.getString(1) : null, code);
            }
        }
    }

    public static String shownSpecimenHtml(String taxonName, String code) {
        String app = org.calacademy.antweb.util.AntwebProps.getDomainApp();
        String specimen = "<a href=\"" + app + "/specimen.do?code=" + org.calacademy.antweb.util.Html.escAttr(org.calacademy.antweb.util.Html.url(code)) + "\">" + org.calacademy.antweb.util.Html.esc(code == null ? "" : code.toUpperCase()) + "</a>";
        if (taxonName == null || taxonName.isBlank()) return specimen;
        return "<a href=\"" + app + "/description.do?taxonName=" + org.calacademy.antweb.util.Html.escAttr(org.calacademy.antweb.util.Html.url(taxonName)) + "\">"
            + org.calacademy.antweb.util.SciName.name(org.calacademy.antweb.util.Html.esc(Taxon.getPrettyTaxonName(taxonName))) + "</a>, " + specimen;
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

    // ---------------------------------------------------------------------------------- paging of the Images tab

    /** The children (species of a genus, genera of a subfamily) shown on one page of an Images tab. */
    public static final int IMAGES_PAGE_SIZE = 100;
    /** A letter index is shown when the Images tab has more children with images than this. */
    public static final int LETTER_INDEX_MIN = 200;

    public static int pageCount(int items, int size) {
        return Math.max(1, (items + size - 1) / size);
    }

    /** The page asked for (imgPage=), within 1 and pages; 0 for "all" (every child on one page, as before paging). */
    public static int pageNumber(String param, int pages) {
        if ("all".equals(param)) return 0;
        int page = 1;
        try {
            if (param != null) page = Integer.parseInt(param.trim());
        } catch (NumberFormatException e) {
            page = 1;
        }
        return Math.max(1, Math.min(page, Math.max(1, pages)));
    }

    /** Index of the first item of a page (page 0: all). */
    public static int pageFrom(int page, int size) {
        return page <= 0 ? 0 : (page - 1) * size;
    }

    /** Index after the last item of a page (page 0: all). */
    public static int pageTo(int page, int size, int items) {
        return page <= 0 ? items : Math.min(items, page * size);
    }

    /** For a letter index: each first letter (A to Z, upper case) and the page on which its names begin, in list order. */
    public static java.util.Map<String, Integer> letterPages(java.util.List<String> names, int size) {
        // A to Z whatever the order of the list (2026-12-21: a list by subgenus gave A F K C E M N)
        java.util.Map<String, Integer> pages = new java.util.TreeMap<>();
        if (names == null) return pages;
        for (int i = 0; i < names.size(); i++) {
            String name = names.get(i);
            if (name == null || name.isEmpty()) continue;
            char c = Character.toUpperCase(name.charAt(0));
            if (c < 'A' || c > 'Z') continue;
            pages.putIfAbsent(String.valueOf(c), i / size + 1);
        }
        return pages;
    }

    /** The first letters (A to Z) of the names shown on a page: the index marks them. */
    public static java.util.Set<String> lettersOnPage(java.util.List<String> names, int size, int page) {
        java.util.Set<String> letters = new java.util.TreeSet<>();
        if (names == null) return letters;
        for (int i = pageFrom(page, size); i < pageTo(page, size, names.size()); i++) {
            String name = names.get(i);
            if (name == null || name.isEmpty()) continue;
            char c = Character.toUpperCase(name.charAt(0));
            if (c >= 'A' && c <= 'Z') letters.add(String.valueOf(c));
        }
        return letters;
    }

    /** The children in the order of the alphabet by name, whatever its case (the Images tab with a letter index). */
    public static void sortByName(java.util.List<Taxon> children) {
        if (children == null) return;
        children.sort(java.util.Comparator.comparing((Taxon t) -> t.getName() == null ? "" : t.getName().toLowerCase(Locale.ROOT)));
    }

    /** As below; the letters marked are those whose names begin on the page. */
    public static String pagerHtml(String baseUrl, int page, int pages, java.util.Map<String, Integer> letters, String where) {
        java.util.Set<String> current = new java.util.HashSet<>();
        if (letters != null) for (java.util.Map.Entry<String, Integer> letter : letters.entrySet()) if (letter.getValue() == page) current.add(letter.getKey());
        return pagerHtml(baseUrl, page, pages, letters, current, where);
    }

    /**
     * Previous, "Page 2 of 14", Next and, when given, the letter index: each letter links the page on which its names
     * begin; the letters of the names shown on this page (lettersOnPage) are bold. baseUrl is the page's address without
     * imgPage (not escaped). "" when there is one page.
     */
    public static String pagerHtml(String baseUrl, int page, int pages, java.util.Map<String, Integer> letters,
                                   java.util.Set<String> lettersOnPage, String where) {
        if (pages <= 1) return "";
        String join = baseUrl.contains("?") ? "&" : "?";
        StringBuilder sb = new StringBuilder("<div class=\"images_pager\" id=\"images_pager_").append(where)
            .append("\" style=\"clear:both; margin:8px 0; padding:4px 0;\">");
        if (page > 1) {
            sb.append("<a class=\"pager_prev\" rel=\"prev\" href=\"").append(org.calacademy.antweb.util.Html.escAttr(baseUrl + join + "imgPage=" + (page - 1)))
                .append("\">Previous</a>");
        } else {
            sb.append("<span class=\"pager_prev\" style=\"color:#999;\">Previous</span>");
        }
        sb.append(" &nbsp;|&nbsp; <b>Page ").append(page).append(" of ").append(number(pages)).append("</b> &nbsp;|&nbsp; ");
        if (page < pages) {
            sb.append("<a class=\"pager_next\" rel=\"next\" href=\"").append(org.calacademy.antweb.util.Html.escAttr(baseUrl + join + "imgPage=" + (page + 1)))
                .append("\">Next</a>");
        } else {
            sb.append("<span class=\"pager_next\" style=\"color:#999;\">Next</span>");
        }
        if (letters != null && !letters.isEmpty()) {
            sb.append(" &nbsp;&nbsp; <span class=\"pager_letters\">Names starting with:");
            for (java.util.Map.Entry<String, Integer> letter : letters.entrySet()) {
                sb.append(' ');
                if (lettersOnPage != null && lettersOnPage.contains(letter.getKey())) {
                    sb.append("<b>").append(letter.getKey()).append("</b>");
                } else {
                    sb.append("<a href=\"").append(org.calacademy.antweb.util.Html.escAttr(baseUrl + join + "imgPage=" + letter.getValue()))
                        .append("\">").append(letter.getKey()).append("</a>");
                }
            }
            sb.append("</span>");
        }
        return sb.append("</div>").toString();
    }

    // ------------------------------------------------------------------------------------ list header counts

    /**
     * What the counts under a list header count ("532 Genera 30,139 Species 901,193 Specimens"): they are stored for
     * all names of the taxon in the place and do not follow the view (in the Fossil view only the header's first
     * number changed), and Species is more than AntCat's valid species. "" at species rank (the specimens are listed).
     */
    public static String subCountsNote(String rank) {
        if (Rank.FAMILY.equals(rank) || Rank.SUBFAMILY.equals(rank)) {
            return "(all names, whatever the view; Species counts species, subspecies and morphospecies)";
        }
        if (Rank.GENUS.equals(rank)) return "(all names, whatever the view)";
        return "";
    }

    /**
     * Under "No Specimens" on the Specimens tab of a name no longer in use (2026-12-22, a visitor on the page of
     * Ochetellus itoi abbotti, a synonym of Ochetellus glaber): a link to the specimens of the current valid name
     * and a link to the type search of this name (typeOf, the cleaned name). The type link is always offered for
     * such a name: no query looks whether types exist. "" for a valid name, a name with specimens, a rank above
     * species, or a name without another current name. Returns escaped HTML.
     */
    public static String oldNameSpecimenLinks(String domainApp, String rank, int specimens, String status, String taxonName,
            String prettyName, String currentValidTaxonName, String currentValidDisplay) {
        if (specimens > 0 || !("species".equals(rank) || "subspecies".equals(rank)) || "valid".equals(status)) return "";
        if (currentValidTaxonName == null || currentValidTaxonName.trim().isEmpty()
            || currentValidDisplay == null || currentValidDisplay.trim().isEmpty()
            || taxonName == null || currentValidTaxonName.trim().equalsIgnoreCase(taxonName.trim())) return "";
        String app = domainApp == null ? "" : domainApp;
        String shown = prettyName == null ? "" : prettyName.replace("\u2020", "").replace("&dagger;", "").trim();
        String cleaned = org.calacademy.antweb.search.CleanName.clean(shown);
        StringBuilder html = new StringBuilder("<p id=\"old_name_specimens\" style=\"margin:8px 0;\">");
        html.append("<a id=\"current_name_specimens\" href=\"").append(org.calacademy.antweb.util.Html.escAttr(app + "/browse.do?taxonName="
            + org.calacademy.antweb.util.Html.url(currentValidTaxonName.trim().toLowerCase(Locale.ROOT)))).append("\">Specimens are filed under the current name: ")
            .append(org.calacademy.antweb.util.Html.esc(currentValidDisplay.trim())).append("</a>");
        if (cleaned != null && !cleaned.isEmpty()) {
            html.append("<br><a id=\"old_name_types\" rel=\"nofollow\" href=\"").append(org.calacademy.antweb.util.Html.escAttr(app
                + "/advancedSearch.do?searchMethod=advancedSearch&advanced=true&typeOf=" + org.calacademy.antweb.util.Html.url(cleaned)
                + "&resultRank=specimen&output=list")).append("\">Type specimens of ").append(org.calacademy.antweb.util.Html.esc(shown)).append("</a>");
        }
        return html.append("</p>").toString();
    }
    /**
     * The criteria of a search that finds exactly the records filed under this species or subspecies, as Species.setTypes
     * counts them (specimen.taxon_name): its subfamily too (a genus of the same name in another subfamily), and for a
     * species "subspecies=none" (AdvancedSearch: no subspecies; its subspecies have pages and counts of their own).
     * Test: RedFlagDefaultDbTest.
     */
    static String nameCriteria(String rank, String subfamily, String genus, String species, String subspecies) {
        boolean ssp = "subspecies".equals(rank) && subspecies != null && !subspecies.trim().isEmpty();
        return (subfamily == null || subfamily.trim().isEmpty() ? ""
                : "&subfamily=" + org.calacademy.antweb.util.Html.url(subfamily.trim()) + "&subfamilySearchType=equals")
            + "&genus=" + org.calacademy.antweb.util.Html.url(genus.trim()) + "&genusSearchType=equals"
            + "&species=" + org.calacademy.antweb.util.Html.url(species.trim()) + "&speciesSearchType=equals"
            + "&subspecies=" + (ssp ? org.calacademy.antweb.util.Html.url(subspecies.trim()) : "none") + "&subspeciesSearchType=equals";
    }
    /**
     * The line "Type status requires review" of a species or subspecies page (Brian Fisher, 2026-12-24 06:38): the name
     * has type specimen records whose designation is historical or uncertain (TypeStatus group C: "type" alone,
     * cotype, "possibly syntype", two kinds in one value, ...). They are kept, shown and searchable but not counted,
     * and they give the name no type mark, so this line, "clearly different from the type mark", keeps them in sight:
     * the number of records and a link to a search that lists exactly them. "" when there are none, or above species
     * rank. Returns escaped HTML. Tests: TaxonPagesTest, tests/e2e/test_type_review.py.
     */
    public static String typeReviewHtml(String domainApp, String rank, String subfamily, String genus, String species, String subspecies, int records) {
        if (records <= 0 || !("species".equals(rank) || "subspecies".equals(rank))) return "";
        if (genus == null || genus.trim().isEmpty() || species == null || species.trim().isEmpty()) return "";
        String app = domainApp == null ? "" : domainApp;
        StringBuilder href = new StringBuilder(app + "/advancedSearch.do?searchMethod=advancedSearch&advanced=true&typeCategory=C&redFlagOption="
            + org.calacademy.antweb.home.SpecimenDb.FLAG_EXCLUDE
            + nameCriteria(rank, subfamily, genus, species, subspecies) + "&resultRank=specimen&output=list");
        return "<p id=\"type_review\" class=\"type_review\" style=\"margin:6px 0; padding:4px 8px; border-left:4px solid #b26a00; background:#fff8e6; display:inline-block;\">"
            + "<b>" + TypeStatus.REVIEW_LABEL + ":</b> <a id=\"type_review_link\" rel=\"nofollow\" href=\"" + org.calacademy.antweb.util.Html.escAttr(href.toString()) + "\">"
            + records + (records == 1 ? " type specimen record" : " type specimen records") + "</a>"
            + " <span style=\"color:#555;\">(a historical or uncertain designation; not counted as a type)</span></p>";
    }
    /**
     * The line "Type records flagged for review" of a species or subspecies page (Brian Fisher, 2026-12-24 07:21: "show
     * a separate line, 'Type records flagged for review', linked to those records. Not counted, no type mark."): the
     * name has type specimen records on red-flagged specimens. Red-flagged specimens are left out of every count and
     * give the name no type mark, so a name whose type records are all red-flagged would show no sign of them. The
     * link is a type search of the name that lists only red-flagged specimens. "" when there are none, or above
     * species rank. Returns escaped HTML. Tests: TaxonPagesTest, tests/e2e/test_type_review.py.
     */
    public static String typeFlaggedHtml(String domainApp, String rank, String subfamily, String genus, String species, String subspecies, int records) {
        if (records <= 0 || !("species".equals(rank) || "subspecies".equals(rank))) return "";
        if (genus == null || genus.trim().isEmpty() || species == null || species.trim().isEmpty()) return "";
        String app = domainApp == null ? "" : domainApp;
        StringBuilder href = new StringBuilder(app + "/advancedSearch.do?searchMethod=advancedSearch&advanced=true&types=on&redFlagOption="
            + org.calacademy.antweb.home.SpecimenDb.FLAG_ONLY
            + nameCriteria(rank, subfamily, genus, species, subspecies) + "&resultRank=specimen&output=list");
        return "<p id=\"type_flagged\" class=\"type_review\" style=\"margin:6px 0; padding:4px 8px; border-left:4px solid #b00020; background:#fdecea; display:inline-block;\">"
            + "<b>" + TypeStatus.FLAGGED_LABEL + ":</b> <a id=\"type_flagged_link\" rel=\"nofollow\" href=\"" + org.calacademy.antweb.util.Html.escAttr(href.toString()) + "\">"
            + records + (records == 1 ? " type specimen record" : " type specimen records") + "</a>"
            + " <span style=\"color:#555;\">(red-flagged; not counted as a type)</span></p>";
    }
}
