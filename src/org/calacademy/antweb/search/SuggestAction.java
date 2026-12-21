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
 * out. Names and places from memory (TaxonMgr, GeolocaleMgr), specimen codes from the database (prefix, indexed) when
 * the text, its spaces left out, looks like a code. Public, read-only. Tests: SmartSuggestTest, tests/e2e/test_smart_box.py.
 */
public final class SuggestAction extends AntwebAction {

    private static final Log s_log = LogFactory.getLog(SuggestAction.class);

    public ActionForward execute(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response)
        throws IOException, ServletException {
        String q = request.getParameter("q");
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
            else if ("name".equals(kind)) group(groups, kind, s.names);
            else if ("place".equals(kind)) group(groups, kind, s.places);
            else group(groups, kind, s.codes);
        }
        out.put("groups", groups);
        response.setContentType("application/json;charset=UTF-8");
        response.setHeader("Cache-Control", "public, max-age=300");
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
        return SmartSuggest.build(q,
            t -> { List<String> n = TaxonMgr.getPrettyTaxaNames(t); return n == null ? List.of() : n; },
            t -> { List<String> p = GeolocaleMgr.getPlaceNames(t); return p == null ? List.of() : p; },
            codes, perGroup);
    }

    private static void group(List<Map<String, Object>> groups, String kind, List<SmartSuggest.Item> items) {
        if (items.isEmpty()) return;
        List<Map<String, String>> list = new ArrayList<>();
        for (SmartSuggest.Item i : items) {
            Map<String, String> m = new LinkedHashMap<>();
            m.put("label", i.label);
            m.put("url", i.url);
            list.add(m);
        }
        Map<String, Object> g = new LinkedHashMap<>();
        g.put("kind", kind);
        g.put("items", list);
        groups.add(g);
    }
}
