package org.calacademy.antweb.search;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.ToIntFunction;

import jakarta.servlet.http.HttpServletRequest;

import org.calacademy.antweb.Taxon;
import org.calacademy.antweb.TaxonPages;
import org.calacademy.antweb.util.AntwebProps;
import org.calacademy.antweb.util.Html;
import org.calacademy.antweb.util.HttpUtil;
import org.calacademy.antweb.util.TaxonMgr;

/**
 * A search for an old name that finds nothing (a user, 21 Dec 2026, "would be good to be presented with that info
 * instead of 'not in database'"; Brian Fisher, 26 Dec 2026, D-706): the specimens of a synonym, an obsolete combination
 * or a misspelling are filed under the current valid name. The page says what the name is in AntCat's words, with a link
 * to the same search for the current valid name and one to the old name in AntCat: "Ochetellus itoi abbotti is a synonym
 * of Ochetellus glaber. Search Ochetellus glaber · See Ochetellus itoi abbotti in AntCat". The name can stand in the
 * Taxon name box (several, one a line) or in the boxes Genus, Species and Subspecies: until 26 December the second gave
 * no hint, and the first a sentence without links. Written by search/searchNoResults.jsp for every view of a search.
 * A type search (Type of) that finds nothing says that AntWeb has no type specimen of the name, with the name as first
 * described, and leads to AntCat, which says where the types are (D-707).
 * Tests: ResultViewsTest, tests/e2e/test_search_old_name.py.
 */
public final class OldNameNote {

    private OldNameNote() { }

    /** The most names a page explains. */
    private static final int MAX = 5;

    /** The old names a search asks for, each {name, current valid name, status, taxon_name} (TaxonMgr.getOldName), none twice. */
    public static List<String[]> oldNames(String nameValue, String genus, String species, String subspecies, Function<String, String[]> lookup) {
        Map<String, String[]> found = new LinkedHashMap<>();
        List<String> asked = new ArrayList<>();
        if (nameValue != null) {
            for (String entry : nameValue.replace('\t', ' ').split("[,\\r\\n]+"))
                if (!entry.isBlank()) asked.add(String.join(" ", GenericSearch.nameWords(entry)));
        }
        String g = word(genus), s = word(species), sub = word(subspecies);
        if (!g.isEmpty() && !s.isEmpty()) asked.add(g + " " + s + (sub.isEmpty() ? "" : " " + sub));
        for (String name : asked) {
            String[] old = found.size() >= MAX ? null : lookup.apply(name);
            if (old != null && old.length >= 3) found.putIfAbsent(old[0], old);
        }
        return new ArrayList<>(found.values());
    }

    /** What one of the boxes holds, when it is one word; "" for nothing, several entries and "none" (no subspecies). */
    private static String word(String value) {
        String v = value == null ? "" : value.trim();
        return v.matches("\\p{L}[\\p{L}-]*") && !"none".equalsIgnoreCase(v) ? v : "";
    }

    /** The note of one old name, as HTML. query: the search as asked; antcatUrl: AntCat's page of the old name, or null. */
    static String line(String[] old, String query, String domainApp, String antcatUrl) {
        String name = "<i>" + Html.esc(old[0]) + "</i>", current = "<i>" + Html.esc(old[1]) + "</i>";
        // the sentence with places for the two names, so that they are set in italics and nothing else is
        String sentence = Html.esc(TaxonPages.oldNameSentence("\u0001", old[2], "\u0002")).replace("\u0001", name).replace("\u0002", current);
        String href = domainApp + "/advancedSearch.do?" + SearchLinks.withName(query, old[1]);
        return "<li><b>" + sentence + "</b> Specimens are filed under the current valid name: <a class=\"old_name_search\" rel=\"nofollow\" href=\""
            + Html.escAttr(href) + "\">search " + current + "</a>."
            + (antcatUrl == null ? "" : " <a class=\"old_name_antcat\" href=\"" + Html.escAttr(antcatUrl) + "\">See " + name + " in AntCat</a>.") + "</li>";
    }

    /** The notes of all old names of a search, as HTML; "" when it has none. */
    public static String html(List<String[]> oldNames, String query, String domainApp, ToIntFunction<String[]> antcatId) {
        if (oldNames.isEmpty()) return "";
        StringBuilder b = new StringBuilder("<ul id=\"old_name_note\" style=\"margin:10px 0; padding:8px 12px 8px 28px; border-left:4px solid #c8a200; background:#fff8dc; list-style:disc;\">");
        for (String[] old : oldNames) b.append(line(old, query, domainApp, TaxonPages.antcatUrl(antcatId.applyAsInt(old))));
        return b.append("</ul>").toString();
    }

    /** A type search that finds nothing, as HTML: one line for each name AntWeb has in its list of names (antcatUrl: the
     *  name in AntCat, or null when AntWeb does not have the name); "" when there is none. */
    public static String typesHtml(String typeOf, Function<String, String> antcatUrl) {
        StringBuilder b = new StringBuilder();
        int n = 0;
        for (String name : TypeOf.names(typeOf)) {
            String url = n >= MAX ? null : antcatUrl.apply(name);
            if (url == null) continue;
            ++n;
            String shown = "<i>" + Html.esc(name) + "</i>", first = TypeOf.describedAs(name);
            b.append("<li><b>AntWeb has no type specimen of ").append(shown).append(first == null ? "" : " (described as <i>" + Html.esc(first) + "</i>)")
             .append(" that matches this search.</b> <a class=\"type_of_antcat\" href=\"").append(Html.escAttr(url)).append("\">See ").append(shown)
             .append(" in AntCat</a> for where its types are kept.</li>");
        }
        return n == 0 ? "" : "<ul id=\"type_of_note\" style=\"margin:10px 0; padding:8px 12px 8px 28px; border-left:4px solid #c8a200; background:#fff8dc; list-style:disc;\">" + b + "</ul>";
    }

    private static String antcatUrlOfName(String name) {
        Taxon taxon = TaxonMgr.getTaxonOfName(name);
        return taxon == null ? null : TaxonPages.antcatUrl(taxon.getAntcatId());
    }

    /** For the page of a search that found nothing (the search's parameters as SearchAction left them: otherFamiliesSearch). */
    public static String html(HttpServletRequest request) {
        Object o = request.getAttribute("otherFamiliesSearch");
        if (!(o instanceof SearchParameters)) return "";
        SearchParameters p = (SearchParameters) o;
        return html(oldNames(p.getName(), p.getGenus(), p.getSpecies(), p.getSubspecies(), TaxonMgr::getOldName),
            HttpUtil.getQueryStringNoQuestionMark(request), AntwebProps.getDomainApp(), OldNameNote::antcatId)
            + typesHtml(p.getTypeOf(), OldNameNote::antcatUrlOfName);
    }

    private static int antcatId(String[] old) {
        Taxon taxon = old.length < 4 ? null : TaxonMgr.getTaxon(old[3]);
        return taxon == null ? 0 : taxon.getAntcatId();
    }
}
