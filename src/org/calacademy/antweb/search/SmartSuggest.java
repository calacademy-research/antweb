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
 * suggest the search of that name in that place, and so does the place typed first ("Madagascar Mystrium",
 * 2026-12-23). This class only orders and groups what the lookups found
 * (SuggestAction does the lookups). direct() is the one entry that is exactly what was typed: only that is opened
 * at once on Enter (reviewers 2026-12-21); anything else gets the page that lists the matches (SmartSearch).
 * Names: the genus first, then its species and subspecies together by the alphabet; when more match than are shown,
 * moreNames is the line that says how many more and leads to the list of all of them (a user, 2026-12-21). Old
 * names with a current valid name are names too, marked "<old>: now <current>".
 * Test: test/.../search/SmartSuggestTest.java.
 */
public final class SmartSuggest {

    /** Suggestions shown in each group of the box. */
    public static final int PER_GROUP = 6;

    /** Entries shown in each group of the page that lists the matches (search/smartResults.jsp). */
    public static final int PER_GROUP_LIST = 50;

    /** Names shown by the page that lists all names of a text (description.do?taxonName=<text>&matches=names). */
    public static final int ALL_NAMES = 5000;

    private static final Pattern CODE = Pattern.compile("^[A-Za-z][A-Za-z_\\-.]*\\d[A-Za-z0-9_\\-.]*$");

    /** One suggestion: what it says and the page it leads to (relative to the site's root). */
    public static final class Item {
        public final String kind;
        public final String label;
        public final String url;
        /** For a label that says more than the name ("Ochetellus itoi: now Ochetellus glaber", "Malagasy (bioregion)"):
         *  the name itself, which is what may be typed; else null. */
        public final String match;

        Item(String kind, String label, String url) {
            this(kind, label, url, null);
        }

        Item(String kind, String label, String url, String match) {
            this.kind = kind;
            this.label = label;
            this.url = url;
            this.match = match;
        }
    }

    public final List<Item> combos = new ArrayList<>();
    public final List<Item> names = new ArrayList<>();
    public final List<Item> places = new ArrayList<>();
    public final List<Item> codes = new ArrayList<>();

    /** How many names match the text (names holds the first of them). */
    public int namesTotal;

    /**
     * The last line of the names when more match than are shown (a user, 2026-12-21): "1,234 more names: show all",
     * leading to the page that lists them all; else null. Not one of names: it is never what was typed (direct).
     */
    public Item moreNames;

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
            for (Item i : group) if ((i.match != null ? i.match : i.label).equalsIgnoreCase(typed)) return i;
        }
        return null;
    }

    /**
     * The one match, when the text has exactly one in all (D-608, Brian Fisher, 2026-12-24: "Mystrium Madagascar" and
     * Enter opened a page with one single choice): Enter opens it. Null when there are none, several, or more names
     * than are listed here.
     */
    public Item only() {
        if (moreNames != null || combos.size() + names.size() + places.size() + codes.size() != 1) return null;
        return !combos.isEmpty() ? combos.get(0) : !names.isEmpty() ? names.get(0) : !places.isEmpty() ? places.get(0) : codes.get(0);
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
     * the text, its spaces left out (codeText). A name and a place are also tried on the words split in two: the name
     * first, and when that finds nothing the place first.
     */
    public static SmartSuggest build(String q, java.util.function.Function<String, List<String>> nameLookup,
                                     java.util.function.Function<String, List<String>> placeLookup, List<String> codes) {
        return build(q, nameLookup, placeLookup, codes, PER_GROUP);
    }

    /** As build, with at most perGroup entries in each group (the page that lists the matches shows more than the box). */
    public static SmartSuggest build(String q, java.util.function.Function<String, List<String>> nameLookup,
                                     java.util.function.Function<String, List<String>> placeLookup, List<String> codes, int perGroup) {
        return build(q, nameLookup, placeLookup, codes, perGroup, perGroup);
    }

    /** As build, with at most perGroup places and codes and at most nameLimit names (ALL_NAMES: the list of all names); no old names. */
    public static SmartSuggest build(String q, java.util.function.Function<String, List<String>> nameLookup,
                                     java.util.function.Function<String, List<String>> placeLookup, List<String> codes, int perGroup, int nameLimit) {
        return build(q, nameLookup, null, placeLookup, codes, perGroup, nameLimit);
    }

    /** As build with old names; no bioregions. */
    public static SmartSuggest build(String q, java.util.function.Function<String, List<String>> nameLookup,
                                     java.util.function.Function<String, List<String[]>> oldLookup,
                                     java.util.function.Function<String, List<String>> placeLookup, List<String> codes, int perGroup, int nameLimit) {
        return build(q, nameLookup, oldLookup, placeLookup, null, codes, perGroup, nameLimit);
    }

    /**
     * As build, with old names (a user, 2026-12-21): oldLookup gives the old names that contain every word of a text,
     * each {name, current valid name, status, taxon_name} (TaxonMgr.getOldNames; null: none). An old name is listed as "<name>: now
     * <current valid name>" and leads to its own page, which says what it is (common/nameNote.jsp). Order: the names
     * whose epithet is the text, then the names that start with the text, then the rest; in each, current before old.
     * Bioregions (Brian Fisher, 2026-12-21: "Malagasy" did nothing in the box): bioregionLookup gives the bioregion
     * names that contain every word of a text (null: none). A bioregion is one of the places, in their order,
     * labelled "Malagasy (bioregion)", and leads to bioregion.do?name=; where a place has the same name both are
     * shown, the place first as "Oceania (place)". A name and a bioregion suggest the search of the name there.
     */
    public static SmartSuggest build(String q, java.util.function.Function<String, List<String>> nameLookup,
                                     java.util.function.Function<String, List<String[]>> oldLookup,
                                     java.util.function.Function<String, List<String>> placeLookup,
                                     java.util.function.Function<String, List<String>> bioregionLookup, List<String> codes, int perGroup, int nameLimit) {
        SmartSuggest s = new SmartSuggest();
        String text = q == null ? "" : q.trim().replaceAll("\\s+", " ");
        if (text.isEmpty()) return s;
        s.text = text;
        List<String> names = nameLookup.apply(text), places = placeLookup.apply(text);
        List<String> ordered = best(text, names, Integer.MAX_VALUE, true);
        java.util.Set<String> current = new java.util.HashSet<>(ordered);
        java.util.Map<String, String> oldToCurrent = new java.util.LinkedHashMap<>(), oldToKey = new java.util.HashMap<>();
        List<String[]> oldFound = oldLookup == null ? null : oldLookup.apply(text);
        if (oldFound != null)
            for (String[] e : oldFound)
                if (e != null && e.length >= 2 && e[0] != null && e[1] != null && !current.contains(e[0]) && oldToCurrent.putIfAbsent(e[0], e[1]) == null)
                    oldToKey.put(e[0], e.length >= 4 && e[3] != null ? e[3] : e[0]);    // the taxon_name opens the page without a lookup of the genus
        List<String> oldOrdered = best(text, new ArrayList<>(oldToCurrent.keySet()), Integer.MAX_VALUE, true);
        s.namesTotal = ordered.size() + oldOrdered.size();
        String lower = text.toLowerCase(Locale.ROOT);
        // the epithet is the text (review C7, 2026-12-21): current, old; starts with the text: current, old; the rest: current, old
        // D-607 (Brian Fisher, 2026-12-24): the name typed exactly (a full name, or a genus) before a species whose
        // epithet is the text: "formica" is the genus Formica first, then Camponotus formica
        for (int pass = 0; pass < 8 && s.names.size() < nameLimit; pass++) {
            boolean old = pass % 2 == 1;
            for (String n : old ? oldOrdered : ordered) {
                if (s.names.size() >= nameLimit) break;
                if (nameRank(n, lower) != pass / 2) continue;
                s.names.add(old ? new Item("name", n + ": now " + oldToCurrent.get(n), "description.do?taxonName=" + enc(oldToKey.get(n)), n)
                                : new Item("name", n, "description.do?taxonName=" + enc(n)));
            }
        }
        if (s.namesTotal > s.names.size() && nameLimit < ALL_NAMES)
            s.moreNames = new Item("more", String.format(Locale.US, "%,d", s.namesTotal - s.names.size()) + " more names: show all",
                "description.do?taxonName=" + enc(text) + "&matches=names");
        List<String> bioregions = bioregionLookup == null ? null : bioregionLookup.apply(text);
        if (bioregions == null) bioregions = List.of();
        if (places == null) places = List.of();
        List<String> both = new ArrayList<>(places);
        both.addAll(bioregions);
        for (String p : best(text, both, perGroup, false)) {
            boolean place = places.contains(p), bioregion = bioregions.contains(p);
            if (place && s.places.size() < perGroup)
                s.places.add(new Item("place", bioregion ? p + " (place)" : p, "place.do?placeName=" + org.calacademy.antweb.util.Html.url(p), bioregion ? p : null));
            if (bioregion && s.places.size() < perGroup)
                s.places.add(new Item("place", p + " (bioregion)", "bioregion.do?name=" + enc(p), p));
        }
        if (codes != null)
            for (String c : codes) if (s.codes.size() < perGroup) s.codes.add(new Item("code", c.toUpperCase(Locale.ROOT), "specimen.do?code=" + enc(c)));
        // a name and a place: the words split in two, with or without "in" between
        String[] w = text.split(" ");
        for (int k = 1; k < w.length && s.combos.size() < 4; k++) {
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
            String bioregion = name == null || bioregionLookup == null ? null : first(right, bioregionLookup.apply(right));
            if (bioregion != null) {
                String label = name + " in " + bioregion + " (bioregion)";
                boolean seen = false;
                for (Item i : s.combos) seen |= i.label.equals(label);
                if (!seen) s.combos.add(new Item("combo", label, comboUrl(name, null) + "&bioregion=" + enc(bioregion), name + " in " + bioregion));
            }
        }
        // a place and then a name ("Malagasy Tapinoma", "South Africa Camponotus hova"; Brian Fisher, 2026-12-23): the
        // same search, worded the same, name first. Only when the text is not itself a name or a place and the
        // order above (name, then place) found nothing, so what was suggested before is suggested still. The name
        // is whole, as above; the place is found as above (whole, else the shortest that starts with the words).
        if (s.combos.isEmpty() && exact(text, names) == null && exact(text, places) == null && exact(text, bioregions) == null) {
            for (int k = 1; k < w.length && s.combos.size() < 4; k++) {
                String left = String.join(" ", java.util.Arrays.copyOfRange(w, 0, k));
                String right = String.join(" ", java.util.Arrays.copyOfRange(w, k, w.length));
                String name = exact(right, nameLookup.apply(right));
                if (name == null) continue;
                String place = first(left, placeLookup.apply(left));
                if (place != null) s.combos.add(new Item("combo", name + " in " + place, comboUrl(name, place)));
                String bioregion = bioregionLookup == null ? null : first(left, bioregionLookup.apply(left));
                if (bioregion != null)
                    s.combos.add(new Item("combo", name + " in " + bioregion + " (bioregion)", comboUrl(name, null) + "&bioregion=" + enc(bioregion), name + " in " + bioregion));
            }
        }
        return s;
    }

    private static String comboUrl(String name, String place) {
        // red-flagged specimens are left out, as by the search page's own search (FieldValues.FORM_RED_FLAG; 23 Dec 2026)
        String base = "advancedSearch.do?searchMethod=advancedSearch&advanced=true&family=formicidae&resultRank=specimen"
            + "&redFlagOption=" + FieldValues.FORM_RED_FLAG;
        String[] parts = name.trim().split(" ");
        String taxon = parts.length == 1 ? "&genusSearchType=equals&genus=" + enc(name) : "&searchType=equals&name=" + enc(name);
        return base + taxon + (place == null ? "" : "&places=" + enc(place));
    }

    /**
     * For names, a species whose epithet is the typed text first of all, the shorter first (review C7, 2026-12-21).
     * Then the matches that start with the text, then the rest; within each, for names, genera and higher taxa (one
     * word) before species (reviewers 2026-12-21: by length alone "Lasius ab" came before Lasiophanes), the shorter
     * first; then species and subspecies together by the alphabet, word by word, so a subspecies comes directly after
     * its species (a user, 2026-12-21: ordered by length, a subspecies was never among the first six of its genus).
     * Places: shorter first, then by the alphabet. No entry twice; at most perGroup. Species are not ordered by their
     * number of specimens: the names in memory (TaxonMgr) carry no counts.
     */
    private static List<String> best(String text, List<String> found, int perGroup, boolean names) {
        List<String> out = new ArrayList<>();
        if (found == null) return out;
        String t = text.toLowerCase(Locale.ROOT);
        List<String> sorted = new ArrayList<>(new java.util.LinkedHashSet<>(found));
        // a species whose epithet is the typed word comes first of all (2026-12-21: "rogeri" listed 42 Rogeria names
        // first), among them the shorter name first
        Comparator<String> order = Comparator.comparing((String n) -> names ? nameRank(n, t) : n.toLowerCase(Locale.ROOT).startsWith(t) ? 2 : 3);
        if (names) {
            order = order.thenComparing((String n) -> n.trim().indexOf(' ') >= 0 ? 1 : 0)
                .thenComparing((String a, String b) -> a.trim().indexOf(' ') >= 0 && !epithetIs(a, t) ? byWords(a, b) : Integer.compare(a.length(), b.length()));
        } else {
            order = order.thenComparing(String::length);
        }
        sorted.sort(order.thenComparing(String::toString));
        for (String n : sorted) {
            if (out.size() >= perGroup) break;
            out.add(n);
        }
        return out;
    }

    /**
     * The order of a name for a typed text (lower case), D-607: 0 the name is the text (a full name typed exactly, or
     * a genus typed exactly); 1 a species whose epithet is the text; 2 a name that starts with the text; 3 the rest.
     * So the genus comes first when a word is both a genus and an epithet.
     */
    static int nameRank(String name, String lowerText) {
        String n = name.toLowerCase(Locale.ROOT).trim();
        return n.equals(lowerText) ? 0 : epithetIs(name, lowerText) ? 1 : n.startsWith(lowerText) ? 2 : 3;
    }

    /** Whether the last word or words of a name are the typed text (lower case): "Mystrium rogeri" for "rogeri". */
    private static boolean epithetIs(String name, String lowerText) {
        return name.toLowerCase(Locale.ROOT).trim().endsWith(" " + lowerText);
    }

    /** Two names by the alphabet, word by word, any case: "Formica rufa obscura" before "Formica rufibarbis". */
    static int byWords(String a, String b) {
        String[] x = a.trim().toLowerCase(Locale.ROOT).split("\\s+"), y = b.trim().toLowerCase(Locale.ROOT).split("\\s+");
        for (int i = 0; i < x.length && i < y.length; i++) {
            int c = x[i].compareTo(y[i]);
            if (c != 0) return c;
        }
        return Integer.compare(x.length, y.length);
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
