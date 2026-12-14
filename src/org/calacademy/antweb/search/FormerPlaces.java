package org.calacademy.antweb.search;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Former place names a user may still type in the box of place names, and the current places they stand for
 * (Lucas Ralambo, 2026-12-14: "Antsiranana, Mahajanga" with Pheidole found nothing, because the specimens carry the
 * regions). Madagascar's six provinces were replaced by its regions (2009; Vatovavy-Fitovinany split in 2021); the
 * province rows in AntWeb are not valid since 2026-12-13. Each former name is searched as itself and as its regions,
 * and the page says so. Older French names of the provinces are included. Unit-tested (PlaceListSearchTest).
 */
public final class FormerPlaces {

    private FormerPlaces() {}

    private static final class Former {
        final String name;
        final String country;
        final String kind;
        final List<String> regions;
        final List<String> spellings;   // further spellings of the same regions, searched but not named

        Former(String name, String country, String kind, List<String> regions, List<String> spellings) {
            this.name = name;
            this.country = country;
            this.kind = kind;
            this.regions = regions;
            this.spellings = spellings;
        }
    }

    private static final Map<String, Former> FORMER = new LinkedHashMap<>();

    private static void add(String[] names, List<String> regions, String... spellings) {
        Former f = new Former(names[0], "Madagascar", "province", regions, Arrays.asList(spellings));
        for (String n : names) FORMER.put(n.toLowerCase(Locale.ROOT), f);
    }

    static {
        add(new String[] {"Antananarivo", "Tananarive"}, Arrays.asList("Analamanga", "Bongolava", "Itasy", "Vakinankaratra"));
        add(new String[] {"Antsiranana", "Diego-Suarez", "Diego Suarez"}, Arrays.asList("Diana", "Sava"));
        add(new String[] {"Fianarantsoa"}, Arrays.asList("Amoron'i Mania", "Atsimo-Atsinanana", "Haute Matsiatra", "Ihorombe", "Vatovavy", "Fitovinany"),
            "Amoron i Mania", "Matsiatra Ambony", "Vatovavy-Fitovinany", "Vatovavy Fitovinany", "Atsimo Atsinanana");
        add(new String[] {"Mahajanga", "Majunga"}, Arrays.asList("Betsiboka", "Boeny", "Melaky", "Sofia"));
        add(new String[] {"Toamasina", "Tamatave"}, Arrays.asList("Alaotra-Mangoro", "Analanjirofo", "Atsinanana"), "Alaotra Mangoro");
        add(new String[] {"Toliara", "Toliary", "Tulear", "Tuléar"}, Arrays.asList("Androy", "Anosy", "Atsimo-Andrefana", "Menabe"), "Atsimo Andrefana");
    }

    /** The names to search for these names: each as given, and for a former place also its current places. */
    public static List<String> expand(List<String> names) {
        List<String> out = new ArrayList<>();
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (String n : names) {
            if (seen.add(n.toLowerCase(Locale.ROOT))) out.add(n);
            Former f = FORMER.get(n.toLowerCase(Locale.ROOT));
            if (f == null) continue;
            for (String r : f.regions) if (seen.add(r.toLowerCase(Locale.ROOT))) out.add(r);
            for (String r : f.spellings) if (seen.add(r.toLowerCase(Locale.ROOT))) out.add(r);
        }
        return out;
    }

    /** One plain sentence for each former place among these names, e.g. "Antsiranana is a former province of
        Madagascar; AntWeb searched its regions too: Diana, Sava." Not escaped. */
    public static List<String> notes(List<String> names) {
        List<String> out = new ArrayList<>();
        for (String n : names) {
            Former f = FORMER.get(n.toLowerCase(Locale.ROOT));
            if (f == null) continue;
            String called = n.equalsIgnoreCase(f.name) ? f.name : n + " (" + f.name + ")";
            out.add(called + " is a former " + f.kind + " of " + f.country + "; AntWeb searched its regions too: " + String.join(", ", f.regions) + ".");
        }
        return out;
    }
}
