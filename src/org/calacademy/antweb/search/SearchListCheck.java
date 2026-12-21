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
