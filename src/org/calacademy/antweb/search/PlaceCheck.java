package org.calacademy.antweb.search;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * The check of the Places box before a search is sent (reviewers 2026-12-21): "Comoros, Madagasgar" searched Comoros
 * only and said nothing; "Georgia" searched the country and the state of the United States together. Each entry is
 * compared with the countries and adm1s AntWeb knows: status "ok" (it is one kind of place, a former place, or
 * already written with its kind, "country:Georgia"), "none" (no such place; nearest is the closest name, if any) or
 * "choice" (a country and an adm1 share the name: choices give each as an entry the search reads,
 * AdvancedSearch.qualifiedPlace). Adm2 names (counties) are not in the list, so "none" is advice, not proof.
 * Served by suggest.do?type=place (SuggestAction). Test: test/.../search/PlaceCheckTest.java.
 */
public final class PlaceCheck {

    /** A place AntWeb knows: kind is "country" or "adm1"; parent is an adm1's country. */
    public static final class Place {
        public final String name;
        public final String kind;
        public final String parent;
        /** False for a name AntWeb no longer uses: it is known (specimens may carry it) but not offered. */
        public final boolean current;

        public Place(String name, String kind, String parent) {
            this(name, kind, parent, true);
        }

        public Place(String name, String kind, String parent, boolean current) {
            this.name = name;
            this.kind = kind;
            this.parent = parent;
            this.current = current;
        }
    }

    /** One way to read an entry: what the page says, and the entry to search for. */
    public static final class Choice {
        public final String label;
        public final String entry;

        Choice(String label, String entry) {
            this.label = label;
            this.entry = entry;
        }
    }

    public static final class Result {
        public final String entry;
        public final String status;
        public final String nearest;
        /** For status "region": "region", "subregion" or "bioregion", and the name as AntWeb writes it. */
        public String kind;
        public String name;
        public final List<Choice> choices = new ArrayList<>();

        Result(String entry, String status, String nearest) {
            this.entry = entry;
            this.status = status;
            this.nearest = nearest;
        }
    }

    private PlaceCheck() {}

    /** Every entry of the box, checked. */
    public static List<Result> checkAll(String text, Collection<Place> places) {
        List<Result> out = new ArrayList<>();
        for (String entry : AdvancedSearch.placeNames(text)) out.add(check(entry, places));
        return out;
    }

    public static Result check(String entry, Collection<Place> places) {
        String e = entry == null ? "" : entry.trim();
        if (e.isEmpty() || AdvancedSearch.qualifiedPlace(e) != null || !FormerPlaces.notes(List.of(e)).isEmpty())
            return new Result(e, "ok", null);
        String plain = plain(e);
        List<Place> found = new ArrayList<>();
        Set<String> kinds = new LinkedHashSet<>();
        Place wider = null;   // a region, subregion or bioregion of this name (2026-12-21)
        for (Place p : places) {
            if (p.name == null || !plain(p.name).equals(plain)) continue;
            if (isWider(p.kind)) {
                if (wider == null) wider = p;
                continue;
            }
            found.add(p);
            kinds.add(p.kind);
        }
        if (found.isEmpty() && wider != null) {
            // not a place of the box (countries, adm1s, adm2s), but the search has a criterion for it: the page offers it
            // (status "region", with its kind and its name as AntWeb writes it)
            Result r = new Result(e, "region", null);
            r.kind = wider.kind;
            r.name = wider.name;
            return r;
        }
        if (found.isEmpty()) return new Result(e, "none", nearest(plain, places));
        if (kinds.size() < 2) return new Result(e, "ok", null);
        Result r = new Result(e, "choice", null);
        Set<String> seen = new LinkedHashSet<>();
        for (Place p : found) {
            if (!"country".equals(p.kind)) continue;
            if (seen.add("country:" + p.name)) r.choices.add(new Choice("the country", "country:" + p.name));
        }
        for (Place p : found) {
            if ("country".equals(p.kind)) continue;
            boolean parent = p.parent != null && !p.parent.trim().isEmpty() && !p.parent.contains("(") && !p.parent.contains(")");
            String as = p.kind + ":" + p.name + (parent ? " (" + p.parent.trim() + ")" : "");
            if (seen.add(as)) r.choices.add(new Choice(p.name + (parent ? ", " + p.parent.trim() : " (" + p.kind + ")"), as));
        }
        return r;
    }

    /** A kind of place the Places box does not search: the search has region=, subregion= and bioregion= for them. */
    static boolean isWider(String kind) {
        return "region".equals(kind) || "subregion".equals(kind) || "bioregion".equals(kind);
    }

    /** The closest name to a misspelt one (a few letters apart), a country before an adm1; null when none is close. */
    static String nearest(String plain, Collection<Place> places) {
        int allowed = plain.length() <= 4 ? 1 : plain.length() <= 8 ? 2 : 3;
        String best = null;
        int bestDistance = allowed + 1;
        boolean bestIsCountry = false;
        for (Place p : places) {
            if (p.name == null || !p.current || isWider(p.kind)) continue;
            String name = plain(p.name);
            if (Math.abs(name.length() - plain.length()) > allowed) continue;
            int d = distance(plain, name, allowed);
            boolean country = "country".equals(p.kind);
            if (d > allowed) continue;
            if (d < bestDistance || (d == bestDistance && country && !bestIsCountry)) {
                best = p.name;
                bestDistance = d;
                bestIsCountry = country;
            }
        }
        return best;
    }

    /** Letters to change, add or drop to turn one word into the other; more than max counts as max + 1. */
    static int distance(String a, String b, int max) {
        int[] prev = new int[b.length() + 1], cur = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) prev[j] = j;
        for (int i = 1; i <= a.length(); i++) {
            cur[0] = i;
            int rowMin = cur[0];
            for (int j = 1; j <= b.length(); j++) {
                int change = prev[j - 1] + (a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1);
                cur[j] = Math.min(change, Math.min(prev[j] + 1, cur[j - 1] + 1));
                rowMin = Math.min(rowMin, cur[j]);
            }
            if (rowMin > max) return max + 1;
            int[] t = prev; prev = cur; cur = t;
        }
        return Math.min(prev[b.length()], max + 1);
    }

    private static String plain(String s) {
        return Normalizer.normalize(s.trim(), Normalizer.Form.NFD).replaceAll("\\p{M}+", "").toLowerCase(Locale.ROOT);
    }
}
