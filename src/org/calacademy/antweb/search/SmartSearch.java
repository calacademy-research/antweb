package org.calacademy.antweb.search;

import java.io.IOException;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.List;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionMapping;

import org.calacademy.antweb.util.AntwebProps;
import org.calacademy.antweb.util.HttpUtil;
import org.calacademy.antweb.util.NotFound;

/**
 * The answer to text typed in the search box that is not a taxon name (reviewers, 2026-12-21). The box sends its text
 * to description.do?taxonName= (BrowseAction.taxonNameRedirect, which opens a taxon of that name); for anything else:
 * what was typed exactly (a place, a specimen code, a name in a place) is opened at once, and so is the one match
 * when there is exactly one (D-608); otherwise the page that
 * lists the matching names, places and specimen codes with their links and the typed text (forward smartResults,
 * search/smartResults.jsp); when nothing matches, the not-found page (util.NotFound). Before, Enter in the box opened
 * the first suggestion silently. Tests: SmartSuggestTest, tests/unit/test_smart_box_enter.py, tests/e2e/test_smart_box.py.
 */
public final class SmartSearch {

    private static final Log s_log = LogFactory.getLog(SmartSearch.class);

    private SmartSearch() {}

    public static ActionForward answer(String typed, Connection connection, ActionMapping mapping,
                                       HttpServletRequest request, HttpServletResponse response) throws IOException {
        return answer(typed, connection, mapping, request, response, false);
    }

    /**
     * allNames (description.do?taxonName=<text>&matches=names, the box's line "1,234 more names: show all"; a user,
     * 2026-12-21): the page that lists every name of the text (up to SmartSuggest.ALL_NAMES), subspecies included,
     * also when the text is exactly a name (Camponotus).
     */
    public static ActionForward answer(String typed, Connection connection, ActionMapping mapping,
                                       HttpServletRequest request, HttpServletResponse response, boolean allNames) throws IOException {
        String q = typed == null ? "" : typed.trim();
        if (q.length() > 100) q = q.substring(0, 100);
        List<String> codes = new ArrayList<>();
        try {
            codes = SuggestAction.codes(connection, q, SmartSuggest.PER_GROUP_LIST);
        } catch (Exception e) {
            s_log.warn("answer() codes e:" + e);
        }
        SmartSuggest s = SuggestAction.suggest(q, codes, SmartSuggest.PER_GROUP_LIST, allNames ? SmartSuggest.ALL_NAMES : SmartSuggest.PER_GROUP_LIST);
        SmartSuggest.Item direct = allNames ? null : s.direct();
        // An old spelling opens today's page (D-675), before a name that only holds the same word is opened for it:
        // "Monomorium mictilis" is Monomorium mictile, not the misspelling Monomorium atomus mictilis (26 Dec 2026).
        if (direct == null && !allNames && NotFound.openTodaysName(q, connection, request, response)) return null;
        // Never back to the address that brought the text here (description.do?taxonName=<typed> found no taxon of
        // that name, so the same address again would come back forever): the matches are listed instead.
        if (direct == null && !allNames) direct = s.only();   // D-608: exactly one match is opened, not listed alone
        if (direct != null && direct.url.equals("description.do?taxonName=" + java.net.URLEncoder.encode(q, java.nio.charset.StandardCharsets.UTF_8))) direct = null;
        if (direct != null) {
            HttpUtil.sendRedirect(AntwebProps.getDomainApp() + "/" + direct.url, request, response);
            return null;
        }
        if (s.isEmpty()) {
            String sentence = SmartSuggest.looksLikeCode(q) ? NotFound.specimen(q) : NotFound.name(q);
            // close names, if any: "Did you mean Madagascar?" (2026-12-21; NotFound.withSuggestions, one place for every path)
            return NotFound.forward(request, mapping, NotFound.withSuggestions(sentence, q), q);
        }
        request.setAttribute("awSearchText", q);
        request.setAttribute("smartSuggest", s);
        return mapping.findForward("smartResults");
    }
}
