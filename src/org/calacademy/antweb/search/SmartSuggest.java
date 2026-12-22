package org.calacademy.antweb.search;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * The smart search box (Brian Fisher, 2026-12-19; design brief Option A, claude/search-and-tools-design-brief.md): one
 * box that suggests, as it is typed, names (TaxonMgr), places (GeolocaleMgr) and specimen codes, in groups, each
 * leading to its page; a name and a place typed together ("Mystrium Madagascar", "Mystrium in Madagascar") also
 * suggest the search of that name in that place. This class only orders and groups what the lookups found
 * (SuggestAction does the lookups). direct() is the one entry that is exactly what was typed: only that is opened
 * at once on Enter (reviewers 2026-12-21); anything else gets the page that lists the matches (SmartSearch).
 * Test: test/.../search/SmartSuggestTest.java.
 */
public final class SmartSuggest {

    /** Suggestions shown in each group of the box. */
    public static final int PER_GROUP = 6;

    /** Entries shown in each group of the page that lists the matches (search/smartResults.jsp). */
    public static final int PER_GROUP_LIST = 50;

    private static final Pattern CODE = Pattern.compile("^[A-Za-z][A-Za-z_\\-.]*\\d[A-Za-z0-9_\\-.]*$");

    /** One suggestion: what it says and the page it leads to (relative to the site's root). */
    public static final class Item {
        public final String kind;
        public final String label;
        public final String url;

        Item(String kind, String label, String url) {
            this.kind = kind;
            this.label = label;
            this.url = url;
        }
    }

    public final List<Item> combos = new ArrayList<>();
    public final List<Item> names = new ArrayList<>();
    public final List<Item> places = new ArrayList<>();
    public final List<Item> codes = new ArrayList<>();

    private String text = "";

    private SmartSuggest() {}

    /**
     * The entry that is exactly what was typed (any case, spaces around ignored): a name in a place, else a name, a
     * place or a specimen code, in the order of the groups; null when nothing is. "campon" is not Camponotus and
     * "CASENT000596" is not CASENT0005960.
     */
    public Item direct() {
        if (text.isEmpty()) return null;
        List<String> nameLabels = new ArrayList<>(), placeLabels = new ArrayList<>();
        for (Item i : names) nameLabels.add(i.label);
        for (Item i : places) placeLabels.add(i.label);
        for (String kind : groupOrder(text, nameLabels, placeLabels)) {
            List<Item> group = "combo".equals(kind) ? combos : "name".equals(kind) ? names : "place".equals(kind) ? places : codes;
            // a code is compared without the spaces it was typed with ("CASENT 0005966")
            String typed = "code".equals(kind) ? squeeze(text) : text;
            for (Item i : group) if (i.label.equalsIgnoreCase(typed)) return i;
        }
        return null;
    }

    public boolean isEmpty() {
        return combos.isEmpty() && names.isEmpty() && places.isEmpty() && codes.isEmpty();
    }

    /** A specimen code is one word with a letter first and a digit in it (casent0001069, ANTWEB1008123). */
    public static boolean looksLikeCode(String q) {
        return q != null && CODE.matcher(q.trim()).matches();
    }

    /** The text without any of its spaces ("CASENT 0005966" as printed on labels is the code CASENT0005966). */
    public static String squeeze(String q) {
        return q == null ? "" : q.replaceAll("\\s+", "");
    }

    /** The specimen code the text may be: lower case, spaces left out, when that looks like a code; else null. */
    public static String codeText(String q) {
        String c = squeeze(q).toLowerCase(Locale.ROOT);
        return looksLikeCode(c) ? c : null;
    }

    /**
     * The suggestions for what was typed. nameLookup and placeLookup give the names and places that contain every word
     * of a text (TaxonMgr.getPrettyTaxaNames, GeolocaleMgr.getPlaceNames); codes are the specimen codes that start with
     * the text, its spaces left out (codeText). A name and a place are also tried on the words split in two.
     */
    public static SmartSuggest build(String q, java.util.function.Function<String, List<String>> nameLookup,
                                     java.util.function.Function<String, List<String>> placeLookup, List<String> codes) {
        return build(q, nameLookup, placeLookup, codes, PER_GROUP);
    }

    /** As build, with at most perGroup entries in each group (the page that lists the matches shows more than the box). */
    public static SmartSuggest build(String q, java.util.function.Function<String, List<String>> nameLookup,
                                     java.util.function.Function<String, List<String>> placeLookup, List<String> codes, int perGroup) {
        SmartSuggest s = new SmartSuggest();
        String text = q == null ? "" : q.trim().replaceAll("\\s+", " ");
        if (text.isEmpty()) return s;
        s.text = text;
        List<String> names = nameLookup.apply(text), places = placeLookup.apply(text);
        for (String n : best(text, names, perGroup, true)) s.names.add(new Item("name", n, "description.do?taxonName=" + enc(n)));
        for (String p : best(text, places, perGroup, false)) s.places.add(new Item("place", p, "place.do?placeName=" + org.calacademy.antweb.util.Html.url(p)));
        if (codes != null)
            for (String c : codes) if (s.codes.size() < perGroup) s.codes.add(new Item("code", c.toUpperCase(Locale.ROOT), "specimen.do?code=" + enc(c)));
        // a name and a place: the words split in two, with or without "in" between
        String[] w = text.split(" ");
        for (int k = 1; k < w.length && s.combos.size() < 3; k++) {
            String left = String.join(" ", java.util.Arrays.copyOfRange(w, 0, k));
            String right = String.join(" ", java.util.Arrays.copyOfRange(w, "in".equalsIgnoreCase(w[k]) && k + 1 < w.length ? k + 1 : k, w.length));
            if ("in".equalsIgnoreCase(w[k]) && k + 1 >= w.length) continue;
            String name = exact(left, nameLookup.apply(left));
            String place = name == null ? null : first(right, placeLookup.apply(right));
            if (name != null && place != null) {
                String label = name + " in " + place;
                boolean seen = false;
                for (Item i : s.combos) seen |= i.label.equals(label);
                if (!seen) s.combos.add(new Item("combo", label, comboUrl(name, place)));
            }
        }
        return s;
    }

    private static String comboUrl(String name, String place) {
        String base = "advancedSearch.do?searchMethod=advancedSearch&advanced=true&family=formicidae&resultRank=specimen";
        String[] parts = name.trim().split(" ");
        String taxon = parts.length == 1 ? "&genusSearchType=equals&genus=" + enc(name) : "&searchType=equals&name=" + enc(name);
        return base + taxon + "&places=" + enc(place);
    }

    /**
     * The matches that start with the text first, then the rest; within each, for names, genera and higher taxa (one
     * word) before species (reviewers 2026-12-21: by length alone "Lasius ab" came before Lasiophanes); then shorter
     * first, then by the alphabet; at most perGroup. Species are not ordered by their number of specimens: the names
     * in memory (TaxonMgr) carry no counts.
     */
    private static List<String> best(String text, List<String> found, int perGroup, boolean generaFirst) {
        List<String> out = new ArrayList<>();
        if (found == null) return out;
        String t = text.toLowerCase(Locale.ROOT);
        List<String> sorted = new ArrayList<>(found);
        // a species whose epithet is the typed word comes first of all (2026-12-21: "rogeri" listed 42 Rogeria names first)
        sorted.sort(Comparator.comparing((String n) -> generaFirst && n.toLowerCase(Locale.ROOT).trim().endsWith(" " + t) ? 0 : 1)
            .thenComparing((String n) -> n.toLowerCase(Locale.ROOT).startsWith(t) ? 0 : 1)
            .thenComparing((String n) -> generaFirst && n.trim().indexOf(' ') >= 0 ? 1 : 0)
            .thenComparing(String::length).thenComparing(String::toString));
        for (String n : sorted) {
            if (out.size() >= perGroup) break;
            if (!out.contains(n)) out.add(n);
        }
        return out;
    }

    /** The entry that equals the text (any case), or null. */
    private static String exact(String text, List<String> found) {
        if (found == null) return null;
        for (String n : found) if (n.equalsIgnoreCase(text)) return n;
        return null;
    }

    /** The entry that equals the text, else the shortest that starts with it, or null. */
    private static String first(String text, List<String> found) {
        String e = exact(text, found);
        if (e != null || found == null) return e;
        String t = text.toLowerCase(Locale.ROOT), best = null;
        for (String n : found)
            if (n.toLowerCase(Locale.ROOT).startsWith(t) && (best == null || n.length() < best.length())) best = n;
        return best;
    }

    private static String enc(String s) {
        return URLEncoder.encode(s, StandardCharsets.UTF_8);
    }

    /**
     * The order of the groups (eye check 2026-12-19): combos first; for a code, codes first; otherwise names and places
     * in the order of whose first entry starts with the text ("madag": Madagascar before Metapone madagascarica), names
     * first when both or neither do.
     */
    public static List<String> groupOrder(String q, List<String> nameLabels, List<String> placeLabels) {
        String t = q == null ? "" : q.trim().toLowerCase(Locale.ROOT);
        if (codeText(q) != null) return Arrays.asList("combo", "code", "name", "place");
        boolean nameFits = !nameLabels.isEmpty() && nameLabels.get(0).toLowerCase(Locale.ROOT).startsWith(t);
        boolean placeFits = !placeLabels.isEmpty() && placeLabels.get(0).toLowerCase(Locale.ROOT).startsWith(t);
        if (placeFits && !nameFits) return Arrays.asList("combo", "place", "name", "code");
        return Arrays.asList("combo", "name", "place", "code");
    }
}
