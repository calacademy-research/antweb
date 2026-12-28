package org.calacademy.antweb;

import org.calacademy.antweb.geolocale.Geolocale;
import org.calacademy.antweb.geolocale.Bioregion;
import org.calacademy.antweb.search.SearchLinks;
import org.calacademy.antweb.util.AntwebProps;
import org.calacademy.antweb.util.Html;
import org.calacademy.antweb.util.HttpUtil;

import jakarta.servlet.http.HttpServletRequest;

/**
 * The links under the numbers over a map (MapCounts, D-719): View localities, View collections, View specimens, How are
 * these counted?, and the link of "17 specimens without coordinates". They open the search of the SAME specimens as the
 * map's: the search itself, or for the map of a taxon, a country, an adm1 or a museum the search that finds the
 * specimens the map was made of (BigMapAction, Map.taxonSpecimensFromWhere, ObjectMapDb). A map no search can repeat (a
 * taxon on the list of a project, a bioregion's) has only the last link. Tests: MapCountsTest, tests/unit/test_map_counts.py.
 */
public final class MapLinks {

    private MapLinks() { }

    // redFlagOption=exclude: the maps count no red-flagged specimen, and a search whose address does not say so shows them
    private static final String SEARCH = "searchMethod=advancedSearch&advanced=true&familySearchType=equals&family=Formicidae&redFlagOption=exclude";

    private static String part(String name, String value) {
        return Utility.isBlank(value) ? "" : "&" + name + "SearchType=equals&" + name + "=" + Html.url(value);
    }

    private static String place(String country, String adm1) {
        return (Utility.isBlank(country) ? "" : "&country=" + Html.url(country)) + (Utility.isBlank(adm1) ? "" : "&adm1=" + Html.url(adm1));
    }

    /** The search of a taxon's specimens, in a country or adm1 when the map is limited to it; null: no search repeats the map. */
    public static String taxonQuery(String subfamily, String genus, String species, String subspecies, String country, String adm1) {
        if (Utility.isBlank(genus) && Utility.isBlank(subfamily)) return null;
        return SEARCH + part("subfamily", subfamily) + (Utility.isBlank(genus) ? "" : part("genus", genus) + part("species", species) + part("subspecies", subspecies))
            + place(country, adm1);
    }

    /** The query of the search of this page's map; null when there is none. */
    public static String query(HttpServletRequest request, Taxon taxon, Object overview) {
        String own = HttpUtil.getQueryStringNoQuestionMark(request);
        if (request.getParameter("searchMethod") != null && own != null)
            return SearchLinks.baseQuery(own) + ("1".equals(request.getParameter("ticked")) ? "&ticked=1" : "");
        String country = request.getParameter("countryName"), adm1 = request.getParameter("adm1Name");
        // an adm1 is one of its country, also when the address does not name the country (D-SPM-1)
        if (!Utility.isBlank(adm1) && overview instanceof org.calacademy.antweb.geolocale.Adm1) country = ((Geolocale) overview).getParent();
        if (request.getParameter("taxonName") != null) {
            if (taxon == null || overview instanceof Bioregion) return null;
            if (overview instanceof Project && !Project.WORLDANTS.equals(((Project) overview).getName()) && !Project.ALLANTWEBANTS.equals(((Project) overview).getName())) return null;
            boolean focus = "true".equals(request.getParameter("geolocaleFocus")) && overview instanceof Geolocale;
            if (focus && Utility.isBlank(country) && Utility.isBlank(adm1)) return null;
            return taxonQuery(taxon.getSubfamily(), taxon.getGenus(), taxon.getSpecies(), taxon.getSubspecies(), focus ? country : null, focus ? adm1 : null);
        }
        if (request.getParameter("specimen") != null || request.getParameter("collection") != null || request.getParameter("locality") != null) return null;
        if (!Utility.isBlank(country) || !Utility.isBlank(adm1)) return SEARCH + place(country, adm1);
        if (!Utility.isBlank(request.getParameter("museumCode"))) return SEARCH + part("museumCode", request.getParameter("museumCode"));
        return null;
    }

    private static String address(String query, String rest) {
        return AntwebProps.getDomainApp() + "/advancedSearch.do?" + query + rest;
    }

    /** The address of the specimens without coordinates of the map; null without a search. */
    public static String withoutHref(String query) {
        return query == null ? null : address(query.replaceAll("(^|&)coordinates=[^&]*", ""), "&coordinates=none&resultRank=specimen&output=list");
    }

    private static String a(String id, String href, String words) {
        return "<a id=\"" + id + "\" style=\"white-space:nowrap\" rel=\"nofollow\" href=\"" + Html.escAttr(href) + "\">" + words + "</a>";
    }

    /** The row of links, HTML. */
    public static String html(String query) {
        String last = "<a id=\"map_how\" style=\"white-space:nowrap\" href=\"" + Html.escAttr(AntwebProps.getDomainApp() + org.calacademy.antweb.util.TaxonWords.METHOD_PAGE + "#map") + "\">How are these counted?</a>";
        String links = query == null ? last
            : a("map_localities_link", address(query, "&resultRank=specimen&output=localities"), "View localities") + " &nbsp; "
            + a("map_collections_link", address(query, "&resultRank=specimen&output=collections"), "View collections") + " &nbsp; "
            + a("map_specimens_link", address(query, "&resultRank=specimen&output=list"), "View specimens") + " &nbsp; " + last;
        return "<p id=\"map_links\" style=\"margin:2px 0 8px;font-size:13px\">" + links + "</p>";
    }
}
