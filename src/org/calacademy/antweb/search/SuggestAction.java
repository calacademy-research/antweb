package org.calacademy.antweb.search;

import java.io.IOException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import javax.sql.DataSource;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.apache.struts.action.ActionForm;
import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionMapping;

import com.google.gson.Gson;

import org.calacademy.antweb.AntwebAction;
import org.calacademy.antweb.util.DBUtil;
import org.calacademy.antweb.util.GeolocaleMgr;
import org.calacademy.antweb.util.TaxonMgr;

/**
 * /suggest.do?q=... (Brian Fisher, 2026-12-19; the smart search box): the suggestions for what was typed, as JSON
 * {"q":..., "groups":[{"kind":"combo"|"name"|"place"|"code","items":[{"label","url"}]}]}, groups without items left
 * out. When more names match than are shown, the last item of the names is {"label":"1,234 more names: show all",
 * "url", "more":true} (SmartSuggest.moreNames). An old name AntWeb has with a current valid name (a synonym, an
 * obsolete combination ...; TaxonMgr.getOldNames) is a name item {"label":"Ochetellus itoi abbotti: now Ochetellus
 * glaber", "name":"Ochetellus itoi abbotti", "url"}: its url is the old name's own page. A bioregion is a place item
 * {"label":"Malagasy (bioregion)", "name":"Malagasy", "url":"bioregion.do?name=Malagasy"} (BioregionMgr). Names and places from memory (TaxonMgr, GeolocaleMgr), specimen codes from the database (prefix, indexed) when
 * the text, its spaces left out, looks like a code. Public, read-only. Tests: SmartSuggestTest, tests/e2e/test_smart_box.py.
 */
public final class SuggestAction extends AntwebAction {

    private static final Log s_log = LogFactory.getLog(SuggestAction.class);

    public ActionForward execute(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response)
        throws IOException, ServletException {
        String q = request.getParameter("q");
        String type = request.getParameter("type");
        if (FieldValues.isField(type)) return fieldValues(type, q, request.getParameter("family"), response);
        if ("place".equals(type)) return placeCheck(q, response);
        if (q != null && q.length() > 100) q = q.substring(0, 100);
        List<String> codes = new ArrayList<>();
        if (SmartSuggest.codeText(q) != null) {
            Connection connection = null;
            String name = DBUtil.getDbMethodName("SuggestAction.codes()");
            try {
                DataSource dataSource = getDataSource(request, "conPool");
                connection = DBUtil.getConnection(dataSource, name);
                codes = codes(connection, q, SmartSuggest.PER_GROUP);
            } catch (Exception e) {
                s_log.warn("codes e:" + e);
            } finally {
                DBUtil.close(connection, this, name);
            }
        }
        SmartSuggest s = suggest(q, codes, SmartSuggest.PER_GROUP);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("q", q == null ? "" : q);
        List<Map<String, Object>> groups = new ArrayList<>();
        List<String> nameLabels = new ArrayList<>(), placeLabels = new ArrayList<>();
        for (SmartSuggest.Item i : s.names) nameLabels.add(i.label);
        for (SmartSuggest.Item i : s.places) placeLabels.add(i.label);
        for (String kind : SmartSuggest.groupOrder(q, nameLabels, placeLabels)) {
            if ("combo".equals(kind)) group(groups, kind, s.combos);
            else if ("name".equals(kind)) group(groups, kind, s.names, s.moreNames);
            else if ("place".equals(kind)) group(groups, kind, s.places);
            else group(groups, kind, s.codes);
        }
        out.put("groups", groups);
        response.setContentType("application/json;charset=UTF-8");
        response.setHeader("Cache-Control", "public, max-age=300");
        response.getWriter().write(new Gson().toJson(out));
        return null;
    }

    /** type=collectedBy, method, habitat or ownedBy: {"q", "type", "loaded", "values":[{"value","count"}]}, from memory. */
    private static ActionForward fieldValues(String type, String q, String family, HttpServletResponse response) throws IOException {
        if (q != null && q.length() > 100) q = q.substring(0, 100);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("q", q == null ? "" : q);
        out.put("type", type);
        out.put("loaded", FieldValues.isLoaded(type));
        // the family in the form's Family box: none sent is the form's default (ants), sent empty is every family
        out.put("values", FieldValues.find(type, q, family == null ? FieldValues.FORM_FAMILY : family.length() > 60 ? family.substring(0, 60) : family));
        if (!FieldValues.isLoaded(type)) response.setHeader("Cache-Control", "no-store");   // an answer before the lists are read is not kept
        return json(out, response);
    }

    /** type=place: q holds the entries of the Places box (one per line); {"results":[{"entry","status","nearest","choices"}]}. */
    private static ActionForward placeCheck(String q, HttpServletResponse response) throws IOException {
        if (q != null && q.length() > 4000) q = q.substring(0, 4000);
        List<PlaceCheck.Place> places = new ArrayList<>();
        // every country and adm1 AntWeb has a row for, old names too: specimens may carry them
        List<org.calacademy.antweb.geolocale.Geolocale> live = GeolocaleMgr.getGeolocales();
        if (live != null)
            for (org.calacademy.antweb.geolocale.Geolocale g : live)
                if ("country".equals(g.getGeorank()) || "adm1".equals(g.getGeorank()))
                    places.add(new PlaceCheck.Place(g.getName(), g.getGeorank(), g.getParent(), g.getIsLive()));
        // regions, subregions and bioregions: not places of the box, named as what they are (PlaceCheck status "region")
        if (live != null)
            for (org.calacademy.antweb.geolocale.Geolocale g : live)
                if ("region".equals(g.getGeorank()) || "subregion".equals(g.getGeorank()))
                    places.add(new PlaceCheck.Place(g.getName(), g.getGeorank(), g.getParent(), g.getIsLive()));
        List<org.calacademy.antweb.geolocale.Bioregion> bioregions = org.calacademy.antweb.util.BioregionMgr.getBioregions();
        if (bioregions != null)
            for (org.calacademy.antweb.geolocale.Bioregion b : bioregions) places.add(new PlaceCheck.Place(b.getName(), "bioregion", null));
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("loaded", live != null);
        if (live == null) response.setHeader("Cache-Control", "no-store");
        // while the places are loading nothing is known: every entry passes
        out.put("results", live == null ? new ArrayList<>() : PlaceCheck.checkAll(q, places));
        return json(out, response);
    }

    private static ActionForward json(Map<String, Object> out, HttpServletResponse response) throws IOException {
        response.setContentType("application/json;charset=UTF-8");
        if (!response.containsHeader("Cache-Control")) response.setHeader("Cache-Control", "public, max-age=300");
        response.getWriter().write(new Gson().toJson(out));
        return null;
    }

    /**
     * The specimen codes that start with the text (indexed prefix search), in order, at most limit; none when the text
     * is no code. Spaces in the text are left out: "CASENT 0005966", as printed on labels, is casent0005966.
     */
    public static List<String> codes(Connection connection, String q, int limit) throws java.sql.SQLException {
        List<String> codes = new ArrayList<>();
        String code = SmartSuggest.codeText(q);
        if (code == null) return codes;
        try (PreparedStatement p = connection.prepareStatement("select code from specimen where code like ? order by code limit " + limit)) {
            p.setString(1, code.replace("%", "").replace("_", "\\_") + "%");
            try (ResultSet r = p.executeQuery()) { while (r.next()) codes.add(r.getString(1)); }
        }
        return codes;
    }

    /** The suggestions for the text from the names and places in memory and these codes, at most perGroup in each group. */
    public static SmartSuggest suggest(String q, List<String> codes, int perGroup) {
        return suggest(q, codes, perGroup, perGroup);
    }

    /** The bioregion names that hold every word of the text, any case (Brian Fisher, 2026-12-21); none before they are loaded. */
    static List<String> bioregions(String text) {
        List<String> found = new ArrayList<>();
        if (text == null || text.isBlank() || org.calacademy.antweb.util.BioregionMgr.getBioregions() == null) return found;
        String[] words = text.toLowerCase().trim().split("\\s+");
        for (String name : org.calacademy.antweb.util.BioregionMgr.getBioregionNames()) {
            if (name == null) continue;
            boolean every = true;
            for (String word : words) every &= name.toLowerCase().contains(word);
            if (every) found.add(name);
        }
        return found;
    }

    /** As suggest, with at most nameLimit names (SmartSuggest.ALL_NAMES: the list of all names of a text). */
    public static SmartSuggest suggest(String q, List<String> codes, int perGroup, int nameLimit) {
        return SmartSuggest.build(q,
            t -> { List<String> n = TaxonMgr.getPrettyTaxaNames(t); return n == null ? List.of() : n; },
            TaxonMgr::getOldNames,
            t -> { List<String> p = GeolocaleMgr.getPlaceNames(t); return p == null ? List.of() : p; },
            SuggestAction::bioregions,
            codes, perGroup, nameLimit);
    }

    private static void group(List<Map<String, Object>> groups, String kind, List<SmartSuggest.Item> items) {
        group(groups, kind, items, null);
    }

    /** more: the last line of the group ("1,234 more names: show all", marked "more": true), or null. */
    private static void group(List<Map<String, Object>> groups, String kind, List<SmartSuggest.Item> items, SmartSuggest.Item more) {
        if (items.isEmpty()) return;
        List<Map<String, Object>> list = new ArrayList<>();
        for (SmartSuggest.Item i : items) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("label", i.label);
            if (i.match != null) m.put("name", i.match);     // an old name: the label is "<name>: now <current valid name>"
            m.put("url", i.url);
            list.add(m);
        }
        if (more != null) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("label", more.label);
            m.put("url", more.url);
            m.put("more", Boolean.TRUE);
            list.add(m);
        }
        Map<String, Object> g = new LinkedHashMap<>();
        g.put("kind", kind);
        g.put("items", list);
        groups.add(g);
    }
}
