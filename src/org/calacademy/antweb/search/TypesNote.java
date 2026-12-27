package org.calacademy.antweb.search;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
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
import org.calacademy.antweb.TypeStatus;
import org.calacademy.antweb.util.DBUtil;
import org.calacademy.antweb.util.Html;
import org.calacademy.antweb.util.TaxonMgr;

/**
 * What a type search ("Type of") that finds nothing says, in place of "No specimens match this search.": why, and the
 * most useful next step on a line of its own (Brian Fisher, 26 Dec 2026, D-710):
 *   AntWeb has types of the name, but the search's other fields leave them out: "No type specimens match your current
 *     filters." Show all 3 type specimens. The number is the standard type count (name-bearing and other type
 *     material, not red-flagged); records whose type status requires review are offered under their own words;
 *   only red-flagged type records: "No unflagged type specimens are recorded for this name." Show 2 red-flagged type records;
 *   none: "AntWeb has no type specimens recorded for this name.", the name as first described when it differs
 *     (TypeOf.describedAs), and the name's page in AntCat for the type material and its depository;
 *   a name AntWeb does not have: "AntWeb does not recognize this name." Check the spelling or edit your search.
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

    private static String first(String words) {
        return "<p id=\"types_none\" class=\"result_count\" style=\"margin:0; font-size:15px; font-weight:bold;\">" + words + "</p>";
    }

    /** A next step, on its own line. */
    private static String step(String html) {
        return "<p class=\"types_step\" style=\"margin:6px 0;\">" + html + "</p>";
    }

    private static String link(String attributes, String href, String words) {
        return "<a " + attributes + " style=\"text-decoration:underline;\" href=\"" + Html.escAttr(href) + "\">" + words + "</a>";
    }

    private static String number(int n) {
        return String.format(Locale.US, "%,d", n);
    }

    /**
     * The sentences, as HTML. recorded: the type records AntWeb has of the names whatever the other fields say
     * (recorded(): counted, requiring review, red-flagged), or null when not known; search: the address of the search
     * for the names alone; edit: the search form with the values entered; antcatUrl: a name's page in AntCat, or null
     * when AntWeb does not have the name.
     */
    public static String html(String typeOf, int[] recorded, String search, String edit, Function<String, String> antcatUrl) {
        List<String> names = TypeOf.names(typeOf);
        if (names.isEmpty()) return "";
        boolean one = names.size() == 1;
        String ofName = one ? "this name" : "these names";
        if (recorded != null && recorded[0] > 0) {
            return first("No type specimens match your current filters.") + step(link("id=\"show_all_types\" rel=\"nofollow\"", search + "&redFlagOption=exclude",
                (recorded[0] == 1 ? "Show the type specimen" : "Show all " + number(recorded[0]) + " type specimens")
                // the search lists these too: said apart, so that the numbers add up to the specimens it shows
                + (recorded[1] == 0 ? "" : " and " + number(recorded[1]) + (recorded[1] == 1 ? " record" : " records") + " whose type status requires review")));
        }
        if (recorded != null && recorded[1] > 0) {
            return first("No confirmed type specimens are recorded for " + ofName + ".") + step(link("id=\"show_review_types\" rel=\"nofollow\"", search + "&redFlagOption=exclude",
                recorded[1] == 1 ? "Show the record whose type status requires review" : "Show " + number(recorded[1]) + " records whose type status requires review"));
        }
        if (recorded != null && recorded[2] > 0) {
            return first("No unflagged type specimens are recorded for " + ofName + ".") + step(link("id=\"show_flagged_types\" rel=\"nofollow\"", search + "&redFlagOption=only",
                recorded[2] == 1 ? "Show the red-flagged type record" : "Show " + number(recorded[2]) + " red-flagged type records"));
        }
        StringBuilder notes = new StringBuilder();
        int n = 0;
        for (String name : names) {
            String url = n >= MAX ? null : antcatUrl.apply(name);
            if (url == null) continue;
            ++n;
            String described = TypeOf.describedAs(name);
            String antcat = link("class=\"type_of_antcat\"", url, "View type material and depository information in AntCat");
            if (one) notes.append(described == null ? "" : step("Originally described as <i>" + Html.esc(described) + "</i>.")).append(step(antcat));
            else notes.append(step("<i>" + Html.esc(name) + "</i>" + (described == null ? "" : ", originally described as <i>" + Html.esc(described) + "</i>") + ":<br>" + antcat));
        }
        if (n == 0) return first("AntWeb does not recognize " + ofName + ".") + step("Check the spelling or " + link("id=\"types_edit\"", edit, "edit your search") + ".");
        return first(recorded == null ? "No matching type specimens found." : "AntWeb has no type specimens recorded for " + ofName + ".") + notes;
    }

    /** The type records AntWeb has of the names of a type search, in one query: {counted (TypeStatus.sqlCounted),
     *  requiring review and not red-flagged, red-flagged}. */
    public static int[] recorded(Connection connection, String typeOf) throws Exception {
        SearchParameters p = new SearchParameters(new AdvancedSearchForm());
        p.setTypeOf(typeOf);
        p.setIsIgnoreInsufficientCriteria(true);
        String where = new AdvancedSearchAction().buildSearch(connection, p).getPagedWhere();
        String query = "select coalesce(sum(" + TypeStatus.sqlCounted("sp") + "), 0), coalesce(sum(" + TypeStatus.reviewSql("sp") + "), 0), coalesce(sum("
            + TypeStatus.flaggedSql("sp") + "), 0) from specimen as sp " + where;
        try (Statement stmt = connection.createStatement(); ResultSet rset = stmt.executeQuery(query)) {
            rset.next();
            return new int[] { rset.getInt(1), rset.getInt(2), rset.getInt(3) };
        }
    }

    /** For the page of a search that found nothing (its parameters: request attribute otherFamiliesSearch); "" when it is no type search by name. */
    public static String html(HttpServletRequest request, ServletContext application, String domainApp) {
        Object o = request.getAttribute("otherFamiliesSearch");
        if (!(o instanceof SearchParameters)) return "";
        String typeOf = ((SearchParameters) o).getTypeOf();
        if (TypeOf.names(typeOf).isEmpty()) return "";
        int[] recorded = null;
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
        String query = request.getQueryString();
        return html(typeOf, recorded, domainApp + "/advancedSearch.do?" + allTypesQuery(query),
            domainApp + "/filters.do?" + (query == null ? "" : SearchLinks.formQuery(query)), TypesNote::antcatUrlOfName);
    }

    private static String antcatUrlOfName(String name) {
        Taxon taxon = TaxonMgr.getTaxonOfName(name);
        return taxon == null ? null : TaxonPages.antcatUrl(taxon.getAntcatId());
    }
}
