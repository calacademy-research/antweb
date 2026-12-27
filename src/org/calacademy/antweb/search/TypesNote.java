package org.calacademy.antweb.search;

import java.sql.Connection;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Function;

import jakarta.servlet.ServletContext;
import jakarta.servlet.http.HttpServletRequest;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;

import org.calacademy.antweb.Taxon;
import org.calacademy.antweb.TaxonPages;
import org.calacademy.antweb.util.DBUtil;
import org.calacademy.antweb.util.Html;
import org.calacademy.antweb.util.TaxonMgr;

/**
 * What a type search ("Type of") that finds nothing says, in place of "No specimens match this search." (Brian Fisher,
 * 26 Dec 2026, D-710). Two situations are told apart:
 *   AntWeb has types of the name, but the search's other fields leave them out: "No type specimens match your current
 *     filters. Show all 3 type specimens." (the same search with the name alone);
 *   AntWeb has none: "No type specimens of this name are currently recorded in AntWeb.", the name as first described
 *     (TypeOf.describedAs) and a link to AntCat for the type material and where it is deposited.
 * The searched name stands in the Searched line above, so it is repeated only when several were asked for.
 * Tests: TypeOfSearchTest, RedFlagDefaultDbTest, tests/e2e/test_search_old_name.py.
 */
public final class TypesNote {

    private static final Log s_log = LogFactory.getLog(TypesNote.class);

    private TypesNote() { }

    /** The most names a page explains. */
    private static final int MAX = 5;

    /** The fields of an address that are no filters: they stay in the link that shows all types of the name. */
    private static final Set<String> KEPT = Set.of("searchMethod", "advanced", "typeOf", "output", "resultRank");

    /** The query string of the same search with the name alone. */
    public static String allTypesQuery(String queryString) {
        List<String> kept = new ArrayList<>();
        if (queryString != null) for (String part : queryString.split("&"))
            if (KEPT.contains(part.contains("=") ? part.substring(0, part.indexOf('=')) : part)) kept.add(part);
        return String.join("&", kept);
    }

    /**
     * The sentences, as HTML. recorded: the type specimens AntWeb has of the names, whatever the other fields say (0:
     * none; below 0: not known); href: the search for them; antcatUrl: a name's page in AntCat, or null when AntWeb does
     * not have the name.
     */
    public static String html(String typeOf, int recorded, String href, Function<String, String> antcatUrl) {
        List<String> names = TypeOf.names(typeOf);
        if (names.isEmpty()) return "";
        StringBuilder b = new StringBuilder("<p id=\"types_none\" class=\"result_count\" style=\"margin:0; font-size:15px; font-weight:bold;\">");
        if (recorded > 0) {
            return b.append("No type specimens match your current filters. <a id=\"show_all_types\" rel=\"nofollow\" href=\"").append(Html.escAttr(href)).append("\">")
                .append(recorded == 1 ? "Show the 1 type specimen" : "Show all " + String.format(Locale.US, "%,d", recorded) + " type specimens").append("</a>.</p>").toString();
        }
        StringBuilder notes = new StringBuilder();
        int n = 0;
        for (String name : names) {
            String url = n >= MAX ? null : antcatUrl.apply(name);
            if (url == null) continue;
            ++n;
            String first = TypeOf.describedAs(name);
            notes.append("<p class=\"types_of_name\" style=\"margin:6px 0;\">");
            if (names.size() > 1) notes.append("<i>").append(Html.esc(name)).append("</i>: ");
            if (first != null) notes.append(names.size() > 1 ? "originally" : "Originally").append(" described as <i>").append(Html.esc(first)).append("</i>.").append(names.size() > 1 ? " " : "<br>");
            notes.append("<a class=\"type_of_antcat\" href=\"").append(Html.escAttr(url)).append("\">View type material and depository information in AntCat</a>.</p>");
        }
        String line = recorded < 0 || n == 0 ? "No matching type specimens found."
            : names.size() > 1 ? "No type specimens of these names are currently recorded in AntWeb."
            : "No type specimens of this name are currently recorded in AntWeb.";
        b.append(line).append("</p>").append(notes);
        if (n == 0) b.append("<p class=\"types_of_name\" style=\"margin:6px 0;\">").append(names.size() > 1 ? "These names are" : "This name is")
            .append(" not in AntWeb's list of names: please check the spelling.</p>");
        return b.toString();
    }

    /** The type specimens AntWeb has of the names of a type search, red-flagged ones included. */
    public static int recorded(Connection connection, String typeOf) throws Exception {
        SearchParameters p = new SearchParameters(new AdvancedSearchForm());
        p.setTypeOf(typeOf);
        p.setIsIgnoreInsufficientCriteria(true);
        return new AdvancedSearchAction().buildSearch(connection, p).countPaged();
    }

    /** For the page of a search that found nothing (its parameters: request attribute otherFamiliesSearch); "" when it is no type search by name. */
    public static String html(HttpServletRequest request, ServletContext application, String domainApp) {
        Object o = request.getAttribute("otherFamiliesSearch");
        if (!(o instanceof SearchParameters)) return "";
        String typeOf = ((SearchParameters) o).getTypeOf();
        if (TypeOf.names(typeOf).isEmpty()) return "";
        int recorded = -1;
        Connection connection = null;
        String dbMethodName = DBUtil.getDbMethodName("TypesNote.html()");
        try {
            connection = DBUtil.getConnection(org.calacademy.antweb.util.AntwebDataSources.get(application, "mediumConPool"), dbMethodName);
            recorded = recorded(connection, typeOf);
        } catch (Exception e) {
            s_log.warn("html() e:" + e);
        } finally {
            DBUtil.close(connection, dbMethodName);
        }
        return html(typeOf, recorded, domainApp + "/advancedSearch.do?" + allTypesQuery(request.getQueryString()), TypesNote::antcatUrlOfName);
    }

    private static String antcatUrlOfName(String name) {
        Taxon taxon = TaxonMgr.getTaxonOfName(name);
        return taxon == null ? null : TaxonPages.antcatUrl(taxon.getAntcatId());
    }
}
