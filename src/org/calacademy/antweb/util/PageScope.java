package org.calacademy.antweb.util;

import java.util.Map;
import java.util.function.Function;

/**
 * What a page is about, read from its own address and never from the HTTP session (2026-12-21; the shot view also from the cookie thumbs, 2026-12-26): the kind of place
 * its parameters name (placeKind: the order OverviewMgr.findOverview resolves them in; null when the address names
 * no place, and the page is then about All AntWeb or about no place at all), the shot view of the images pages
 * (imgView=h, p, d or a; when absent the visitor's last choice from the View menu, else Head) and their caste (caste=; all castes when absent), the heading of the
 * names with no image, which names the caste chosen, and the place parameters to carry through a redirect
 * (placeQuery) or a form (hiddenFields).
 * Until then the place and the caste were kept in the session and the shot view in a cookie, so a second browser
 * tab, or the last place visited, changed what another page showed. Pure logic: no servlet, no database.
 * Used by OverviewMgr, Caste and the images JSPs (imagePage-body, taxonChildImages, taxonomicPageImages-body,
 * common/imageViewsDisplay, unImagedTaxa). Tests: PageScopeTest, tests/unit/test_scope_from_address.py,
 * tests/e2e/test_scope_from_address.py.
 */
public final class PageScope {

    private PageScope() {
    }

    public static final String PROJECT = "project";
    public static final String MUSEUM = "museum";
    public static final String GEOLOCALE = "geolocale";
    public static final String REGION = "region";
    public static final String SUBREGION = "subregion";
    public static final String COUNTRY = "country";
    public static final String ADM1 = "adm1";
    public static final String BIOREGION = "bioregion";

    /** The name of the shot view parameter of the images pages. */
    public static final String IMG_VIEW = "imgView";

    /**
     * The kind of place the parameters name, or null when they name none. The order when several are given:
     * project (or projectName), museumCode, geolocaleId, regionName, subregionName, countryName (without adm1Name),
     * adm1Name (on adm1.do also name), bioregionName.
     */
    public static String placeKind(Function<String, String> param, boolean adm1Page) {
        if (param.apply("project") != null || param.apply("projectName") != null) return PROJECT;
        if (param.apply("museumCode") != null) return MUSEUM;
        if (param.apply("geolocaleId") != null) return GEOLOCALE;
        if (param.apply("regionName") != null) return REGION;
        if (param.apply("subregionName") != null) return SUBREGION;
        String adm1Name = param.apply("adm1Name");
        if (param.apply("countryName") != null && adm1Name == null) return COUNTRY;
        if (adm1Name != null) return ADM1;
        if (adm1Page && param.apply("name") != null) return ADM1;
        if (param.apply("bioregionName") != null) return BIOREGION;
        return null;
    }

    public static String placeKind(Map<String, String> params) {
        return placeKind(params::get, false);
    }

    /** The parameters that name a place, in the order placeKind reads them. */
    private static final String[] PLACE_PARAMS = {"project", "projectName", "museumCode", "geolocaleId", "regionName",
        "subregionName", "countryName", "adm1Name", "bioregionName"};

    /**
     * The place parameters of an address, to add to a link or redirect that must stay in the same place:
     * "&amp;countryName=Madagascar" (values URL-encoded), or "" when the address names no place.
     */
    public static String placeQuery(Function<String, String> param) {
        StringBuilder b = new StringBuilder();
        for (String name : PLACE_PARAMS) {
            String value = param.apply(name);
            if (value == null || value.isEmpty()) continue;
            b.append('&').append(name).append('=').append(java.net.URLEncoder.encode(value, java.nio.charset.StandardCharsets.UTF_8));
        }
        return b.toString();
    }

    /** The shot view of an images page: h (head, the default), p (profile), d (dorsal) or a (all). */
    public static String shot(String imgView) {
        if (imgView == null) return "h";
        String v = imgView.trim().toLowerCase();
        if ("p".equals(v) || "d".equals(v) || "a".equals(v)) return v;
        return "h";
    }

    /**
     * The shot view to show: the one the address names (imgView=), else the visitor's own last choice from the View
     * menu (remembered: the cookie thumbs), else Head. From 2026-12-21 to 2026-12-26 the images pages ignored the
     * remembered choice, and a visitor who always wants "All" had to choose it on every page (Brian Fisher and a
     * curator, 26 Dec 2026). A link that names a shot shows that shot to everybody.
     */
    public static String shot(String imgView, String remembered) {
        return namesShot(imgView) ? shot(imgView) : shot(remembered);
    }

    /** Whether the parameter names one of the four shot views. */
    public static boolean namesShot(String imgView) {
        if (imgView == null) return false;
        String v = imgView.trim().toLowerCase();
        return "h".equals(v) || "p".equals(v) || "d".equals(v) || "a".equals(v);
    }

    public static String shotName(String shot) {
        String v = shot(shot);
        if ("p".equals(v)) return "Profile";
        if ("d".equals(v)) return "Dorsal";
        if ("a".equals(v)) return "All";
        return "Head";
    }

    /** The caste of the address, or "default" (all castes) when it names none. */
    public static String caste(String casteParam) {
        if (casteParam == null || casteParam.trim().isEmpty()) return "default";
        return casteParam;
    }

    /**
     * "Taxa with no image in AntWeb (1,482)" (species, subspecies and morphospecies, D-732); with a caste chosen "Taxa with no male image in AntWeb (1,482)".
     * casteDisplay: the caste's display name, or null or "default" for all castes. choice: the view of the list
     * (noImageWord); taxaCounted: the number counts the taxa alone and the other names are said apart.
     */
    public static String noImageHeading(String pluralRank, String casteDisplay, int count, String choice, boolean taxaCounted) {
        String which = "";
        if (casteDisplay != null && !casteDisplay.trim().isEmpty() && !"default".equalsIgnoreCase(casteDisplay.trim())) {
            which = casteDisplay.trim().toLowerCase() + " ";
        }
        return ("Species".equalsIgnoreCase(pluralRank) ? noImageWord(choice, taxaCounted) : pluralRank) + " with no " + which + "image in AntWeb (" + String.format("%,d", count) + ")";
    }

    /**
     * The word for the species rows of a view (D-TAX-1): Valid and Fossil hold no morphospecies; Curated, or a page
     * without views, taxa; All specimen names, Not curated and the lists with views of their own hold names that are no
     * taxa ("(indet)", unrecognized), so names, unless only the taxa are counted.
     */
    static String noImageWord(String choice, boolean taxaCounted) {
        if (taxaCounted || choice == null) return "Taxa";
        String view = org.calacademy.antweb.StatusSet.listChoice(choice);
        if (org.calacademy.antweb.StatusSet.LIST_VALID.equals(view)) return "Valid species and subspecies";
        if (org.calacademy.antweb.StatusSet.LIST_FOSSIL.equals(view)) return "Fossil species and subspecies";
        return org.calacademy.antweb.StatusSet.LIST_VETTED.equals(view) ? "Taxa" : "Names";
    }

    /**
     * Hidden form fields for parameters written as name=value&amp;name=value (Overview.getParams: the values as they
     * are, not URL-encoded), escaped for HTML. formId: the form the fields belong to when they stand outside it.
     */
    public static String hiddenFields(String params, String formId) {
        if (params == null || params.isEmpty()) return "";
        StringBuilder b = new StringBuilder();
        for (String pair : params.split("&")) {
            int i = pair.indexOf('=');
            if (i <= 0) continue;
            b.append("<input ");
            if (formId != null && !formId.isEmpty()) b.append("form=\"").append(esc(formId)).append("\" ");
            b.append("type=\"hidden\" name=\"").append(esc(pair.substring(0, i))).append("\" value=\"")
                .append(esc(pair.substring(i + 1))).append("\">");
        }
        return b.toString();
    }

    private static String esc(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&#39;");
    }
}
