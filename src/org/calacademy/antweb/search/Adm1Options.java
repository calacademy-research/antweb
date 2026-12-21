package org.calacademy.antweb.search;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * The Adm1 pick list of the All filters page (search/filters-body.jsp), by country (reviewers 2026-12-21): names are
 * trimmed; a name that is empty, lost its letters in an old import (the replacement character, or its mis-read form
 * "ï¿½") or ends in a dagger is left out; the rest are sorted without regard to accents or capitals, the adm1s with
 * specimens first, those without after them. Only the list is cleaned, not the database.
 * Test: test/.../search/Adm1OptionsTest.java.
 */
public final class Adm1Options {

    /** One country's adm1 names: with specimens, and with none yet. */
    public static final class Lists {
        public final List<String> have = new ArrayList<>();
        public final List<String> none = new ArrayList<>();
    }

    private static Comparator<String> order() {
        Collator collator = Collator.getInstance(Locale.ENGLISH);
        collator.setStrength(Collator.PRIMARY);
        return (a, b) -> {
            int c = collator.compare(a, b);
            return c != 0 ? c : a.compareTo(b);
        };
    }

    private final Map<String, TreeSet<String>> have = new TreeMap<>();
    private final Map<String, TreeSet<String>> none = new TreeMap<>();

    /** The name fit for the list, trimmed; null when it is to be left out. */
    public static String clean(String name) {
        if (name == null) return null;
        String n = name.trim();
        if (n.isEmpty() || n.indexOf('\uFFFD') >= 0 || n.contains("\u00EF\u00BF\u00BD") || n.endsWith("\u2020")) return null;
        return n;
    }

    /** One adm1 of a country, with its number of specimens. */
    public void add(String country, String name, int specimens) {
        String n = clean(name);
        if (country == null || country.trim().isEmpty() || n == null) return;
        (specimens > 0 ? have : none).computeIfAbsent(country, k -> new TreeSet<>(order())).add(n);
    }

    /** Each country's lists; a name with specimens is not repeated among those without. */
    public Map<String, Lists> byCountry() {
        Map<String, Lists> out = new LinkedHashMap<>();
        TreeSet<String> countries = new TreeSet<>(have.keySet());
        countries.addAll(none.keySet());
        for (String country : countries) {
            Lists lists = new Lists();
            if (have.containsKey(country)) lists.have.addAll(have.get(country));
            if (none.containsKey(country))
                for (String n : none.get(country)) if (!lists.have.contains(n)) lists.none.add(n);
            out.put(country, lists);
        }
        return out;
    }

    /** For the page's script: {"Country":{"have":[...],"none":[...]}}; Gson escapes &lt; and &gt;. */
    public String toJson() {
        return new com.google.gson.Gson().toJson(byCountry());
    }
}
