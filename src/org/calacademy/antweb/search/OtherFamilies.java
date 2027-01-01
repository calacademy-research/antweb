package org.calacademy.antweb.search;

import java.sql.Connection;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import jakarta.servlet.ServletContext;
import jakarta.servlet.http.HttpServletRequest;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;

import org.calacademy.antweb.util.DBUtil;
import org.calacademy.antweb.util.Html;

/**
 * The family of a search (Brian Fisher, 23 Dec 2026: "The new search page (filters.do) sends family=formicidae in a
 * hidden field, so it finds ants only and never says so. On 21 October I decided that non-ant specimens stay
 * findable by search."). The page's Family box is filled in "Formicidae (ants)" and can be changed or cleared
 * (family: the box as the search reads it). A search for ants only that finds nothing says, in one sentence with a
 * link, when the same search finds specimens of other families: "No ants found. 12 specimens in other families
 * match: show them." (html, written by search/searchNoResults.jsp, so it is counted only when nothing was found: one
 * count, with the search's own conditions, its family left out). Place pages and lists stay ants only: nothing here
 * touches them. Tests: OtherFamiliesTest, SuggestCountsDbTest, tests/e2e/test_browser.py.
 */
public final class OtherFamilies {

    private static final Log s_log = LogFactory.getLog(OtherFamilies.class);

    private OtherFamilies() { }

    /** What the Family box shows for the default. */
    public static final String ANTS_SHOWN = "Formicidae (ants)";

    /** The Family box as the search reads it: "Formicidae (ants)", "formicidae" and "ants" are formicidae; any other
     *  text is the family typed; empty is every family. */
    public static String family(String box) {
        String v = box == null ? "" : box.trim();
        String low = v.toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
        if (low.equals("formicidae") || low.equals("ants") || low.equals("formicidae (ants)")) return FieldValues.FORM_FAMILY;
        return v;
    }

    /**
     * A search limited to the ants: family is Formicidae (the form's default), with any match that finds a family by
     * that whole name: equals, or none given, and also contains, begins and ends, which with the whole name find the
     * same specimens. An address without familySearchType reaches the search as "contains", the form bean's default
     * (AdvancedSearchForm), so links written by hand or by other pages had no sentence (production review, 23 Dec
     * 2026: genus Apis with family=formicidae). Not "not equals".
     */
    public static boolean antsOnly(String family, String familySearchType) {
        if (!FieldValues.FORM_FAMILY.equalsIgnoreCase(family == null ? "" : family.trim())) return false;
        String type = familySearchType == null ? "" : familySearchType.trim();
        return type.isEmpty() || java.util.Set.of("equals", "equal", "contains", "begins", "ends").contains(type);
    }

    /** "No ants found. 12 specimens in other families match:"; one: "No ants found. 1 specimen in another family
     *  matches:"; none: null. The link follows (linkWords). */
    public static String words(int specimens) {
        if (specimens <= 0) return null;
        if (specimens == 1) return "No ants found. 1 specimen in another family matches:";
        return "No ants found. " + String.format(Locale.US, "%,d", specimens) + " specimens in other families match:";
    }

    public static String linkWords(int specimens) {
        return specimens == 1 ? "show it" : "show them";
    }

    /** The query string of the same search in every family: without its family and the family's match, from the
     *  first page, and with "family=" (the Family box cleared: the result then says "Any family"). */
    public static String query(String queryString) {
        List<String> kept = new ArrayList<>();
        if (queryString != null) for (String part : queryString.split("&")) {
            String name = part.contains("=") ? part.substring(0, part.indexOf('=')) : part;
            if (part.isEmpty() || name.equals("family") || name.equals("familySearchType") || name.equals("page")
                || name.equals(Inventory.PARAM)) continue;   // a list of names is of ants
            kept.add(part);
        }
        kept.add("family=");
        return String.join("&", kept);
    }

    /** The specimens the search finds when its family is left out (every family): one count. The search is changed:
     *  give one that is not used again. */
    public static int count(AdvancedSearch search) throws Exception {
        search.setFamily("");
        search.setFamilySearchType(null);
        search.forgetWhere();
        return search.countPaged();
    }

    /**
     * For the page of a search that found nothing: the sentence with its link, as HTML, or "" (the search was not for
     * ants only, no other family matches, or the count could not be made). parameters: the search's, as SearchAction
     * left them for the page (request attribute otherFamiliesSearch).
     */
    public static String html(HttpServletRequest request, ServletContext application, String domainApp) {
        return html(request, application, domainApp, "");
    }

    /**
     * The same, as the page's count line: tail (HTML, the page's Edit search link) follows the sentence inside its
     * paragraph. The page then does not also say "No specimens match this search." above it (final review, 24 Dec
     * 2026: the two sentences disagreed; D-568 asks for one sentence).
     */
    public static String html(HttpServletRequest request, ServletContext application, String domainApp, String tail) {
        Object o = request.getAttribute("otherFamiliesSearch");
        if (!(o instanceof SearchParameters)) return "";
        SearchParameters p = (SearchParameters) o;
        if (!antsOnly(p.getFamily(), p.getFamilySearchType())) return "";
        // opened from a list of names (D-747): empty because the list's taxa have nothing here, not because no ant matches
        if (Inventory.shownBy(request.getParameterMap()) != null) return "";
        Connection connection = null;
        String dbMethodName = DBUtil.getDbMethodName("OtherFamilies.html()");
        try {
            connection = DBUtil.getConnection(org.calacademy.antweb.util.AntwebDataSources.get(application, "mediumConPool"), dbMethodName);
            AdvancedSearch search = AdvancedSearchAction.tickedView(new AdvancedSearchAction().buildSearch(connection, p), request);
            int n = count(search);
            if (n <= 0) return "";
            String href = domainApp + "/advancedSearch.do?" + query(request.getQueryString());
            return "<p id=\"other_families\" class=\"result_count\" style=\"margin:0; font-size:15px; font-weight:bold;\">" + Html.esc(words(n))
                + " <a id=\"other_families_link\" rel=\"nofollow\" href=\"" + Html.escAttr(href) + "\">" + Html.esc(linkWords(n)) + "</a>."
                + (tail == null ? "" : tail) + "</p>";
        } catch (Exception e) {
            s_log.warn("html() e:" + e);
            return "";
        } finally {
            DBUtil.close(connection, dbMethodName);
        }
    }
}
