package org.calacademy.antweb.search;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;

import org.calacademy.antweb.Genus;
import org.calacademy.antweb.geolocale.Geolocale;
import org.calacademy.antweb.util.GeolocaleMgr;
import org.calacademy.antweb.util.Html;
import org.calacademy.antweb.util.TaxonMgr;

/**
 * "Did you mean ...?" for text typed in the header search box that matches nothing (review of #508, 2026-12-21:
 * "Madagscar" and Enter said only "Nothing in AntWeb matches Madagscar."). The closest place (a country or an adm1,
 * found as the Places box of the search page finds it: PlaceCheck.nearest) and the closest taxon name (a genus; for
 * two words the species of that genus, the genus itself corrected first; when the first word is no genus, the genus
 * of the last word, for a place and then a name), each a few letters apart at most
 * (PlaceCheck.distance). From memory (GeolocaleMgr, TaxonMgr), no database. Used by SmartSearch for the not-found
 * page. Test: test/.../search/DidYouMeanTest.java.
 */
public final class DidYouMean {

    /** A close name and the page it opens (the address without the site, not escaped). */
    public static final class Suggestion {
        public final String label;
        public final String url;

        public Suggestion(String label, String url) {
            this.label = label;
            this.url = url;
        }
    }

    private DidYouMean() {}

    /** The close names for the text, from the places and names in memory; none while they are loading. */
    public static List<Suggestion> of(String typed) {
        List<PlaceCheck.Place> places = new ArrayList<>();
        List<Geolocale> live = GeolocaleMgr.getGeolocales();
        if (live != null)
            for (Geolocale g : live)
                if ("country".equals(g.getGeorank()) || "adm1".equals(g.getGeorank()))
                    places.add(new PlaceCheck.Place(g.getName(), g.getGeorank(), g.getParent(), g.getIsLive()));
        List<String> genera = new ArrayList<>();
        try {
            for (Genus genus : TaxonMgr.getGenera()) if (genus.getGenus() != null) genera.add(genus.getGenus());
        } catch (RuntimeException e) {
            // the names are loading: no genus is offered
        }
        return of(typed, places, genera, t -> { List<String> n = TaxonMgr.getPrettyTaxaNames(t); return n == null ? List.of() : n; });
    }

    /** As of(typed), with the places, the genus names and the lookup of names that hold a text given. */
    public static List<Suggestion> of(String typed, Collection<PlaceCheck.Place> places, Collection<String> genera,
                                      Function<String, List<String>> nameLookup) {
        List<Suggestion> out = new ArrayList<>();
        String text = typed == null ? "" : typed.trim().replaceAll("\\s+", " ");
        if (text.length() < 3) return out;
        String lower = text.toLowerCase(Locale.ROOT);

        String place = PlaceCheck.nearest(lower, places);
        if (place != null) {
            String label = place;
            PlaceCheck.Place adm1 = null;
            boolean country = false;
            for (PlaceCheck.Place p : places) {
                if (!place.equals(p.name) || !p.current) continue;
                if ("country".equals(p.kind)) country = true;
                else if (adm1 == null) adm1 = p;
            }
            // an adm1 is named with its country, as the search box suggests it and place.do reads it
            if (!country && adm1 != null && adm1.parent != null && !adm1.parent.trim().isEmpty()) label = place + ", " + adm1.parent.trim();
            out.add(new Suggestion(label, "place.do?placeName=" + Html.url(label)));
        }

        String[] w = lower.split(" ");
        String genus = closest(w[0], genera);
        // a place and then a name ("Madagascar Mystrum", 2026-12-23): the genus of the last word, alone, as the other
        // order offers it ("Mystrum Madagascar": Mystrium); not when the whole text is close to a place ("Costa Rcia")
        if (genus == null && w.length > 1 && out.isEmpty()) {
            String last = closest(w[w.length - 1], genera);
            if (last != null) out.add(new Suggestion(capitalize(last), "description.do?taxonName=" + Html.url(capitalize(last))));
        }
        if (genus != null) {
            String name = null;
            if (w.length > 1) {
                String wanted = genus.toLowerCase(Locale.ROOT) + lower.substring(w[0].length());
                List<String> species = new ArrayList<>();
                List<String> found = nameLookup.apply(genus.toLowerCase(Locale.ROOT) + " ");
                if (found != null)
                    for (String n : found) if (n != null && n.toLowerCase(Locale.ROOT).startsWith(genus.toLowerCase(Locale.ROOT) + " ")) species.add(n);
                name = closest(wanted, species);
            }
            // the genus alone when it was the misspelt word, or no species of it is close
            if (name == null && (w.length > 1 || !genus.equalsIgnoreCase(w[0]))) name = capitalize(genus);
            if (name != null && !name.equalsIgnoreCase(text)) out.add(new Suggestion(name, "description.do?taxonName=" + Html.url(name)));
        }
        return out;
    }

    /** The name itself when it is among the names (case ignored), else the closest a few letters apart; null when none. */
    static String closest(String lower, Collection<String> names) {
        int allowed = lower.length() <= 4 ? 1 : lower.length() <= 8 ? 2 : 3;
        String best = null;
        int bestDistance = allowed + 1;
        for (String n : names) {
            if (n == null) continue;
            String name = n.toLowerCase(Locale.ROOT);
            if (name.equals(lower)) return n;
            if (Math.abs(name.length() - lower.length()) > allowed) continue;
            int d = PlaceCheck.distance(lower, name, allowed);
            if (d < bestDistance) {
                best = n;
                bestDistance = d;
            }
        }
        return best;
    }

    private static String capitalize(String s) {
        return s.isEmpty() ? s : s.substring(0, 1).toUpperCase(Locale.ROOT) + s.substring(1);
    }

    /** " Did you mean <a>Madagascar</a> or <a>...</a>?" for the not-found sentence (HTML, escaped); "" when there is none. */
    public static String html(List<Suggestion> suggestions, String domainApp) {
        if (suggestions == null || suggestions.isEmpty()) return "";
        StringBuilder b = new StringBuilder(" Did you mean ");
        for (int i = 0; i < suggestions.size(); i++) {
            Suggestion s = suggestions.get(i);
            if (i > 0) b.append(" or ");
            b.append("<a id=\"did_you_mean_").append(i + 1).append("\" href=\"").append(Html.escAttr(domainApp + "/" + s.url)).append("\">")
             .append(Html.esc(s.label)).append("</a>");
        }
        return b.append("?").toString();
    }
}
