package org.calacademy.antweb.util;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.calacademy.antweb.SpecimenImage;
import org.calacademy.antweb.Taxon;

/**
 * What the specimen, collection and locality pages print, as text and HTML built from plain values (review of
 * 2026-12-20): the browser titles and tabs of a specimen's three views (specimen.do, specimenImages.do,
 * bigMap.do?specimen=), the images of the Overview, the type status badge, museum links, collector links and
 * stored values made readable. No database, no request: every value is passed in and escaped here. Used by
 * specimen-body.jsp, specimenImages-body.jsp, dynamicMap-body.jsp, collection-body.jsp and locality-body.jsp.
 * Tests: test/org/calacademy/antweb/util/SpecimenShowTest.java, tests/unit/test_specimen_page_show.py.
 */
public final class SpecimenShow {

    private SpecimenShow() {}

    public static final String OVERVIEW = "overview";
    public static final String IMAGES = "images";
    public static final String MAP = "map";

    /**
     * The browser title of a specimen's view: "Cataulacus regularis CASENT0101234 - AntWeb", with ": Images" or
     * ": Map" after the code on those views. taxonName is the stored taxon name (subfamily + genus + species).
     */
    public static String title(String taxonName, String code, String view) {
        String name = Taxon.getPrettyTaxonName(taxonName).trim();
        String upper = code == null ? "" : code.trim().toUpperCase(Locale.ROOT);
        String what = (name + " " + upper).trim();
        if (what.isEmpty()) what = "Specimen";
        String suffix = IMAGES.equals(view) ? ": Images" : MAP.equals(view) ? ": Map" : "";
        return what + suffix + " - AntWeb";
    }

    /**
     * The tabs Overview | Images | Map of a specimen, the same on its three views: the current one is marked and is
     * not a link. Map is left out only when the specimen has no point to map (hasMap false) and the view is not the map.
     */
    public static String tabs(String domainApp, String code, String current, boolean hasMap) {
        String c = code == null ? "" : code.trim().toLowerCase(Locale.ROOT);
        String q = Html.escAttr(Html.url(c));
        StringBuilder b = new StringBuilder("<div class=\"links\" id=\"specimen_tabs\"><ul>");
        b.append(tab("Overview", OVERVIEW.equals(current), domainApp + "/specimen.do?name=" + q));
        b.append(tab("Images", IMAGES.equals(current), domainApp + "/specimenImages.do?name=" + q));
        if (hasMap || MAP.equals(current)) b.append(tab("Map", MAP.equals(current), domainApp + "/bigMap.do?specimen=" + q));
        return b.append("</ul></div>").toString();
    }

    /** Has the specimen coordinates to map? (0, 0 is "none": Specimen keeps a missing coordinate as 0.) */
    public static boolean hasPoint(float latitude, float longitude) {
        return latitude != 0f || longitude != 0f;
    }

    /** "&from=images" for the large image page opened from the Images tab (its links keep it); "" otherwise. */
    public static String fromParam(String from) {
        return IMAGES.equals(from) ? "&from=" + IMAGES : "";
    }

    /** Where "Back to specimen" of the large image page goes: the Images tab it was opened from (from=images), else the Overview. */
    public static String backUrl(String domainApp, String code, String from) {
        String c = code == null ? "" : code.trim().toLowerCase(Locale.ROOT);
        return domainApp + (IMAGES.equals(from) ? "/specimenImages.do?name=" : "/specimen.do?name=") + Html.url(c);
    }

    private static String tab(String label, boolean current, String href) {
        if (current) return "<li class=\"current\" aria-current=\"page\">" + label + "</li>";
        return "<li><a href=\"" + href + "\">" + label + "</a></li>";
    }

    /** The views shown on the Overview, in this order: head, profile, dorsal, label. */
    static final String[] OVERVIEW_SHOTS = {"h", "p", "d", "l"};

    /**
     * The keys (shot + number) of the images of the Overview: the head, profile, dorsal and label image with the
     * lowest number of each, in that order; a view the specimen has no image of is left out. A specimen with none
     * of the four but other views (ventral ...) shows up to four of those.
     */
    public static List<String> overviewShots(Map<String, SpecimenImage> images) {
        List<String> keys = new ArrayList<>();
        if (images == null) return keys;
        for (String shot : OVERVIEW_SHOTS) {
            String best = null;
            int bestNumber = Integer.MAX_VALUE;
            for (Map.Entry<String, SpecimenImage> e : images.entrySet()) {
                SpecimenImage image = e.getValue();
                if (image == null || image.getShot() == null || !shot.equalsIgnoreCase(image.getShot().trim())) continue;
                if (best == null || image.getNumber() < bestNumber) {
                    best = e.getKey();
                    bestNumber = image.getNumber();
                }
            }
            if (best != null) keys.add(best);
        }
        if (keys.isEmpty() && !images.isEmpty()) {
            // none of the four views, but other images (ventral, another view): up to four of them, shot then number,
            // so the page never says "No images" of a specimen that has some
            List<String> others = new ArrayList<>(images.keySet());
            others.sort(java.util.Comparator.comparing((String k) -> k.replaceAll("\\d+$", ""))
                .thenComparingLong(k -> { String n = k.replaceAll("^\\D+", "").replaceAll("\\D.*$", ""); return n.isEmpty() ? 0L : n.length() > 15 ? Long.MAX_VALUE : Long.parseLong(n); }));
            for (String key : others) {
                if (images.get(key) != null && keys.size() < OVERVIEW_SHOTS.length) keys.add(key);
            }
        }
        return keys;
    }

    private static final Pattern PART = Pattern.compile("^(.+)-[dD]\\d+$");

    /** The code of the whole specimen for the code of a part ("casent0136793-d01": "casent0136793"); null for any other code. */
    public static String baseCode(String code) {
        if (code == null) return null;
        Matcher m = PART.matcher(code.trim());
        return m.matches() ? m.group(1) : null;
    }

    /**
     * True when the other codes and this one are parts of one specimen: they differ only by a -Dnn suffix
     * ("casent0136793" and "casent0136793-d01").
     */
    public static boolean partsOfOneSpecimen(String code, List<String> others) {
        if (code == null || others == null || others.isEmpty()) return false;
        String base = stem(code);
        boolean aPart = baseCode(code) != null;
        for (String other : others) {
            if (other == null || !stem(other).equals(base)) return false;
            if (baseCode(other) != null) aPart = true;
            else if (!other.trim().equalsIgnoreCase(base)) return false;
        }
        return aPart;
    }

    private static String stem(String code) {
        String base = baseCode(code);
        return (base == null ? code.trim() : base).toLowerCase(Locale.ROOT);
    }

    /**
     * The name a type status names, as the type search reads it (search.TypeOf.stated, 2026-12-22): the cleaned
     * protonym (search.CleanName, AntCat's rule: no subgenus, no "var." or "subsp.", no author or year), so the
     * specimen page and the type search agree. "Syntype of Cataulacus regularis var. x Forel, 1892": "Cataulacus
     * regularis x" (the older rule here read "Cataulacus regularis var"). null when it names none.
     */
    public static String typeName(String typeStatus) {
        if (typeStatus == null || typeStatus.isEmpty()) return null;
        return org.calacademy.antweb.search.TypeOf.stated(typeStatus);
    }

    /** The AntCat search for a name, as the page linked "(search on AntCat)" before. */
    public static String antcatSearchUrl(String name) {
        if (name == null || name.isEmpty()) return null;
        return "https://www.antcat.org/catalog/search?qq=" + name.replace(" ", "+") + "&searching_from_header=true";
    }

    /**
     * The type status of a specimen as a labelled badge for the top of its pages: the red T (which had no legend),
     * "Type status:", the status as stored, and a link to AntCat: the record of the name when its AntCat id is known
     * (antcatId above 0), else the search for the name; no link when the status names no name. "" without a status.
     */
    public static String typeBadge(String domainApp, String typeStatus, int antcatId) {
        if (typeStatus == null || typeStatus.trim().isEmpty()) return "";
        String name = typeName(typeStatus);
        StringBuilder b = new StringBuilder("<p id=\"type_badge\" class=\"type_badge\">");
        b.append("<img src=\"").append(domainApp).append("/image/has_type_status_icon.png\" alt=\"\"> ");
        b.append("<b>Type status:</b> ").append(Html.esc(statementOr(typeStatus)));
        String category = org.calacademy.antweb.TypeStatus.groupOf(typeStatus).label();
        if (org.calacademy.antweb.TypeStatus.isType(typeStatus) && !category.isEmpty())
            b.append(" <span id=\"type_category\" style=\"color:#555;\">(").append(Html.esc(category)).append(")</span>");
        return b.append(antcatLink(name, antcatId)).append("</p>").toString();
    }

    /** The words shown for a type status: those of a statement (TypeStatus.statement), else the status as written. */
    private static String statementOr(String typeStatus) {
        org.calacademy.antweb.TypeStatus.Statement s = org.calacademy.antweb.TypeStatus.statement(typeStatus);
        return s == null ? typeStatus.trim() : s.text();
    }

    /** The link beside a type status: AntCat's record of the name, else the search for it; "" without a name. */
    private static String antcatLink(String name, int antcatId) {
        if (name == null) return "";
        if (antcatId > 0) return " <a id=\"type_antcat\" href=\"https://www.antcat.org/catalog/" + antcatId + "\">(AntCat record)</a>";
        return " <a id=\"type_antcat\" href=\"" + Html.escAttr(antcatSearchUrl(name)) + "\">(search on AntCat)</a>";
    }

    /**
     * The type status in a row of a specimen list, as HTML: the status as written and its category in brackets; a
     * historical type label as its two rows ("Not type material" or "Requires review", then "Historical type label:").
     */
    public static String typeStatusCell(String typeStatus) {
        if (typeStatus == null || typeStatus.trim().isEmpty()) return "";
        org.calacademy.antweb.TypeStatus.HistoricalLabel label = org.calacademy.antweb.TypeStatus.historicalLabel(typeStatus);
        if (label != null) return Html.esc(label.status()) + "<br>" + org.calacademy.antweb.TypeStatus.LABEL_ROW + ": " + Html.esc(label.text());
        if (org.calacademy.antweb.TypeStatus.statement(typeStatus) != null && !org.calacademy.antweb.TypeStatus.isType(typeStatus))
            return Html.esc(statementOr(typeStatus));   // "Requires review" says its category itself
        String category = org.calacademy.antweb.TypeStatus.categoryWords(typeStatus);
        return Html.esc(statementOr(typeStatus)) + (category.isEmpty() ? "" : " <span class=\"type_category\" style=\"color:#555;\">(" + Html.esc(category) + ")</span>");
    }

    /**
     * The badge under a specimen's title (Brian Fisher, 2026-12-24): a counted type (isType: TypeStatus group A or B,
     * not red-flagged) gets the type badge with its category; a historical or uncertain designation (group C) gets a
     * badge of its own, without the red T, "Type status requires review:" and the status as written; a value that is
     * no type status at all gets none (it stays in the specimen's data as uploaded). A historical type label in one of
     * the agreed forms (Brian Fisher, 2026-12-26: "Show two rows instead of one line") gets a badge of two rows, without
     * the red T: "Type status: Not type material" or "Requires review", with the link to AntCat beside it, and
     * "Historical type label:" with the label's words and the name.
     */
    public static String typeBadgeFor(String domainApp, boolean isType, String typeStatus, int antcatId) {
        if (isType) return typeBadge(domainApp, typeStatus, antcatId);
        org.calacademy.antweb.TypeStatus.HistoricalLabel label = org.calacademy.antweb.TypeStatus.historicalLabel(typeStatus);
        if (label != null) {
            boolean review = org.calacademy.antweb.TypeStatus.groupOf(typeStatus) == org.calacademy.antweb.TypeStatus.Group.HISTORICAL;
            return "<p id=\"" + (review ? "type_review_badge\" class=\"type_review" : "type_label_badge\" class=\"type_label")
                + "\" style=\"margin:6px 0; padding:4px 8px; border-left:4px solid " + (review ? "#b26a00; background:#fff8e6" : "#777; background:#f3f3f3")
                + "; display:inline-block;\"><b>Type status:</b> " + Html.esc(label.status())
                + (review ? " <span style=\"color:#555;\">(not counted as a type)</span>" : "") + antcatLink(typeName(typeStatus), antcatId)
                + "<br><b>" + org.calacademy.antweb.TypeStatus.LABEL_ROW + ":</b> " + Html.esc(label.text()) + "</p>";
        }
        if (typeStatus == null || org.calacademy.antweb.TypeStatus.groupOf(typeStatus) != org.calacademy.antweb.TypeStatus.Group.HISTORICAL) return "";
        org.calacademy.antweb.TypeStatus.Statement statement = org.calacademy.antweb.TypeStatus.statement(typeStatus);
        if (statement != null)   // a label without a type word (2026-12-27)
            return "<p id=\"type_review_badge\" class=\"type_review\" style=\"margin:6px 0; padding:4px 8px; border-left:4px solid #b26a00; background:#fff8e6; display:inline-block;\">"
                + "<b>Type status:</b> " + Html.esc(statement.text()) + " <span style=\"color:#555;\">(not counted as a type)</span>" + antcatLink(typeName(typeStatus), antcatId) + "</p>";
        return "<p id=\"type_review_badge\" class=\"type_review\" style=\"margin:6px 0; padding:4px 8px; border-left:4px solid #b26a00; background:#fff8e6; display:inline-block;\">"
            + "<b>" + org.calacademy.antweb.TypeStatus.REVIEW_LABEL + ":</b> " + Html.esc(typeStatus.trim())
            + " <span style=\"color:#555;\">(a historical or uncertain designation; not counted as a type)</span></p>";
    }

    /** The address of a museum's page, always by its code (museum.do?code=CASC). */
    public static String museumHref(String domainApp, String code) {
        return domainApp + "/museum.do?code=" + Html.url(code == null ? "" : code);
    }

    /** True when the Museum row would repeat Owned by: the same code, whatever the capitals and blanks. */
    public static boolean museumRepeatsOwnedBy(String museumCode, String ownedBy) {
        if (museumCode == null || ownedBy == null) return false;
        String a = museumCode.trim();
        return !a.isEmpty() && a.equalsIgnoreCase(ownedBy.trim());
    }

    /** The entries of a stored value that lists several with pipes ("A | B|"): trimmed, the empty ones dropped. */
    static List<String> pipeEntries(String text) {
        List<String> entries = new ArrayList<>();
        if (text == null) return entries;
        for (String part : text.split("\\|")) {
            String entry = part.trim();
            if (!entry.isEmpty()) entries.add(entry);
        }
        return entries;
    }

    /** "Malaise|Malaise Trap|" as "Malaise; Malaise Trap" (plain text, not escaped). */
    public static String pipeList(String text) {
        return String.join("; ", pipeEntries(text));
    }

    /**
     * The collectors of a specimen or collection, each linked to the advanced search for that collector; "A | B"
     * is printed "A, B". One name: the records collected by exactly that name. Several: the field holds all of
     * them, so each link finds the records whose collector field contains the name. Escaped.
     */
    public static String collectorLinks(String domainApp, String collectedBy) {
        List<String> names = pipeEntries(collectedBy);
        String type = names.size() == 1 ? "equals" : "contains";
        StringBuilder b = new StringBuilder();
        for (String name : names) {
            if (b.length() > 0) b.append(", ");
            String quoted = "\"" + name.replace("\"", "") + "\"";   // one entry, also with a comma in it (GenericSearch.searchEntries)
            String href = domainApp + "/advancedSearch.do?searchMethod=advancedSearch&advanced=true&collectedBySearchType=" + type
                + "&collectedBy=" + URLEncoder.encode(quoted, StandardCharsets.UTF_8);
            b.append("<a rel=\"nofollow\" href=\"").append(Html.escAttr(href)).append("\" title=\"Specimens collected by ")
                .append(Html.escAttr(name)).append("\">").append(Html.esc(name)).append("</a>");
        }
        return b.toString();
    }

    /**
     * True when a date as it was typed says something the date shown does not: "2008-9-16" for 2008-09-16 differs
     * only in zero padding (false); "16 Sep 2008" or "2008-09" differs (true). False without an input.
     */
    public static boolean inputDiffers(String shown, String input) {
        if (input == null || input.trim().isEmpty()) return false;
        if (shown == null) return true;
        return !unpadded(shown).equals(unpadded(input));
    }

    private static String unpadded(String date) {
        return date.trim().replaceAll("(?<![0-9])0+(?=[0-9])", "");
    }

    /** "1 time", "2 times": how often a habitat, microhabitat or method was recorded, in the field guide's
     *  summaries (Taxon; 23 Dec 2026: "1 times found in ..."). count: the number as stored, a string. */
    public static String times(String count) {
        String n = count == null ? "" : count.trim();
        return n + ("1".equals(n) ? " time" : " times");
    }

    /** Adm2 for a line that already says Adm1: null when it only repeats it (adm2Repeats), so that a specimen row
     *  reads "Madagascar: Diana:" and not "Madagascar: Diana: Diana:" (23 Dec 2026). */
    public static String adm2Once(String adm1, String adm2) {
        return adm2Repeats(adm1, adm2) ? null : adm2;
    }

    /** True when Adm2 only repeats Adm1 (capitals, spaces and hyphens aside): the row is then left out. */
    public static boolean adm2Repeats(String adm1, String adm2) {
        if (adm1 == null || adm2 == null) return false;
        String a = adm1.replaceAll("[\\s-]", "").toLowerCase(Locale.ROOT);
        return !a.isEmpty() && a.equals(adm2.replaceAll("[\\s-]", "").toLowerCase(Locale.ROOT));
    }

    /** The browser title of a collection or locality page: "Collection BLF01862 - AntWeb". */
    public static String placeTitle(String kind, String name) {
        String n = name == null ? "" : name.trim();
        return (kind + " " + n).trim() + " - AntWeb";
    }

    /** The advanced search for the specimens of a collection code (exact match): map, images and download are there. */
    public static String collectionSearchHref(String domainApp, String collectionCode, String redFlagOption) {
        String quoted = "\"" + (collectionCode == null ? "" : collectionCode.replace("\"", "")) + "\"";
        return domainApp + "/advancedSearch.do?searchMethod=advancedSearch&advanced=true&resultRank=specimen"
            + "&collectionCodeSearchType=equals&collectionCode=" + URLEncoder.encode(quoted, StandardCharsets.UTF_8) + "&redFlagOption=" + redFlagOption;
    }

    /**
     * The advanced search for a locality's specimens (resultRank specimen or species): by its code, without one by its
     * name; null with neither. redFlagOption: SpecimenDb.FLAG_EXCLUDE leaves red-flagged specimens out as every view
     * does (D-571; without the option an address runs as it did and lists them), FLAG_INCLUDE shows them.
     */
    public static String localitySearchHref(String domainApp, String localityCode, String localityName, String resultRank, String redFlagOption) {
        if (localityCode == null && localityName == null) return null;
        String quoted = URLEncoder.encode("\"" + (localityCode != null ? localityCode : localityName) + "\"", StandardCharsets.UTF_8);
        return domainApp + "/advancedSearch.do?searchMethod=advancedSearch&advanced=true"
            + (localityCode != null ? "&localityCodeSearchType=equals&localityCode=" : "&localityNameSearchType=equals&localityName=") + quoted
            + "&resultRank=" + resultRank + "&redFlagOption=" + redFlagOption;
    }

    /** The dates of a collection as stored (ISO): the start, "start to end" when the end is another day, "" for none. */
    public static String dateRange(String start, String end) {
        String s = start == null ? "" : start.trim();
        String e = end == null ? "" : end.trim();
        if (s.isEmpty()) return e;
        return e.isEmpty() || e.equals(s) ? s : s + " to " + e;
    }

    /** The taxon of a row of the specimen table: genus and species, the genus capitalised ("Mystrium mysticum"). */
    public static String rowTaxon(String genus, String species) {
        String g = genus == null ? "" : genus.trim();
        if (!g.isEmpty()) g = g.substring(0, 1).toUpperCase(Locale.ROOT) + g.substring(1);
        String s = species == null ? "" : species.trim();
        return (g + " " + s).trim();
    }
}
