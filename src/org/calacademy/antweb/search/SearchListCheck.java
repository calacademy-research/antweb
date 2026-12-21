package org.calacademy.antweb.search;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import org.calacademy.antweb.util.Html;

/**
 * A list pasted into a search box (names in the taxon name box; specimen, collection or locality codes): which of
 * its entries found no specimen in this search (2026-12-09, the ant team in Madagascar: a list from a spreadsheet
 * often holds a name spelled differently from AntWeb's). The search's other criteria count: a name with specimens
 * only outside the chosen country is reported. No database here; AdvancedSearch.listsNotFound() reads the rows.
 */
public final class SearchListCheck {

    /** Entries listed in the note; the rest are counted ("and N more"). */
    public static final int MAX_LISTED = 100;

    private SearchListCheck() {
    }

    private static String key(String s) {
        return s == null ? "" : s.trim().toLowerCase(Locale.ROOT);
    }

    /** The names the search's specimens have: "genus species" for each row, and "genus species subspecies" for a subspecies. */
    public static Set<String> nameKeys(List<String[]> genusSpeciesSubspecies) {
        Set<String> keys = new HashSet<>();
        for (String[] row : genusSpeciesSubspecies) {
            String binomial = key(row[0]) + " " + key(row[1]);
            // 2026-12-16: a subspecies' specimens are found by its own name only, not by its species' name
            if (key(row[2]).isEmpty()) keys.add(binomial);
            else keys.add(binomial + " " + key(row[2]));
        }
        return keys;
    }

    /** The names of the list (entries of two or three words, GenericSearch.nameWords) that are not among the keys. */
    public static List<String> namesNotFound(List<String> entries, Set<String> nameKeys) {
        List<String> missing = new ArrayList<>();
        for (String entry : entries) {
            String[] w = GenericSearch.nameWords(entry);
            if (w.length != 2 && w.length != 3) continue;
            if (!nameKeys.contains(key(String.join(" ", w))) && !missing.contains(entry)) missing.add(entry);
        }
        return missing;
    }

    /**
     * The entries of a list of names that found no specimen (2026-12-21): names of two or three words as above; an
     * entry of one word is found when it is the genus, the species or the subspecies of a specimen found (with
     * "Contains": part of one of them). Rows: genus, species, subspecies of the search's specimens.
     */
    public static List<String> namesNotFound(List<String> entries, List<String[]> genusSpeciesSubspecies, boolean contains) {
        Set<String> nameKeys = nameKeys(genusSpeciesSubspecies);
        Set<String> words = new HashSet<>();
        for (String[] row : genusSpeciesSubspecies) for (String word : row) if (!key(word).isEmpty()) words.add(key(word));
        List<String> missing = new ArrayList<>();
        for (String entry : entries) {
            String[] w = GenericSearch.nameWords(entry);
            boolean found;
            if (w.length == 2 || w.length == 3) {
                found = nameKeys.contains(key(String.join(" ", w)));
            } else if (w.length == 1) {
                String k = key(w[0]);
                found = words.contains(k);
                if (!found && contains) for (String word : words) if (word.contains(k)) { found = true; break; }
            } else {
                continue;
            }
            if (!found && !missing.contains(entry)) missing.add(entry);
        }
        return missing;
    }

    private static String placeKey(String s) {
        return s == null ? "" : java.text.Normalizer.normalize(s.trim(), java.text.Normalizer.Form.NFD).replaceAll("\\p{M}+", "").toLowerCase(Locale.ROOT);
    }

    /**
     * The entries of the box of place names that no specimen of the search has (2026-12-21: after "Search anyway" a
     * misspelt place was left out silently). Rows: country, island country, adm1, adm2 of the specimens found. A
     * plain name is found as any of the four (a former province also by its current places, FormerPlaces); an entry
     * written with its kind ("country:Georgia", "adm1:Georgia (United States)") as that kind, in that country.
     * Accents and case do not count, as in the search.
     */
    public static List<String> placesNotFound(List<String> entries, List<String[]> countryIslandAdm1Adm2) {
        Set<String> any = new HashSet<>();
        for (String[] row : countryIslandAdm1Adm2) for (String v : row) if (!placeKey(v).isEmpty()) any.add(placeKey(v));
        List<String> missing = new ArrayList<>();
        for (String entry : entries) {
            String[] q = AdvancedSearch.qualifiedPlace(entry);
            boolean found = false;
            if (q == null) {
                for (String name : FormerPlaces.expand(List.of(entry))) if (any.contains(placeKey(name))) { found = true; break; }
            } else {
                String name = placeKey(q[1]);
                for (String[] row : countryIslandAdm1Adm2) {
                    boolean inCountry = q[2] == null || placeKey(row[0]).equals(placeKey(q[2])) || placeKey(row[1]).equals(placeKey(q[2]));
                    boolean is = "country".equals(q[0]) ? placeKey(row[0]).equals(name) || placeKey(row[1]).equals(name)
                        : "adm1".equals(q[0]) ? placeKey(row[2]).equals(name) : placeKey(row[3]).equals(name);
                    if (is && inCountry) { found = true; break; }
                }
            }
            if (!found && !missing.contains(entry)) missing.add(entry);
        }
        return missing;
    }

    /** The codes of the list that no specimen of the search has (case ignored, as the database does). */
    public static List<String> codesNotFound(List<String> entries, Set<String> foundCodes) {
        Set<String> found = new HashSet<>();
        for (String code : foundCodes) found.add(key(code));
        List<String> missing = new ArrayList<>();
        for (String entry : entries) {
            if (!found.contains(key(entry)) && !missing.contains(entry)) missing.add(entry);
        }
        return missing;
    }

    /** "2 of 40 names found no specimens in this search: A b, C d" (escaped for the page); null when none is missing. */
    public static String message(String what, int total, List<String> missing) {
        if (missing == null || missing.isEmpty()) return null;
        StringBuilder b = new StringBuilder();
        b.append(String.format("%,d of %,d ", missing.size(), total)).append(what).append(" found no specimens in this search: ");
        for (int i = 0; i < missing.size() && i < MAX_LISTED; i++) b.append(i > 0 ? ", " : "").append(Html.esc(missing.get(i)));
        if (missing.size() > MAX_LISTED) b.append(String.format(" and %,d more", missing.size() - MAX_LISTED));
        return b.toString();
    }
}
