package org.calacademy.antweb.util;

import jakarta.servlet.http.HttpServletRequest;

import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionMapping;

/**
 * The not-found page (reviewers, 2026-12-21): a missing specimen code or name is answered on the normal message page
 * (common/message.jsp, common/message-body.jsp) with the title "Not found - AntWeb", a plain sentence, and links to
 * the search page and Browse taxa; the search box keeps what was typed (request attribute awSearchText, read by
 * search/smartBox.jsp). Before: title "message...", "Specimen:<code> is not in the AntWeb database for
 * overview:<place>" and "<name> does not exist in the database". Used by SpecimenAction and BrowseAction.
 * Tests: test/.../util/NotFoundTest.java, tests/unit/test_not_found_page.py, tests/e2e/test_specimen_pages.py.
 */
public final class NotFound {

    public static final String TITLE = "Not found - AntWeb";

    private NotFound() {}

    /** The sentence for a specimen code that no specimen has (HTML, the code escaped). */
    public static String specimen(String code) {
        return "No specimen with the code " + Html.esc(code == null ? "" : code.trim()) + ".";
    }

    /** The sentence for a typed name that matches nothing (HTML, the text escaped). */
    public static String nothing(String typed) {
        return "Nothing in AntWeb matches " + Html.esc(typed == null ? "" : typed.trim()) + ".";
    }

    /**
     * The sentence for a taxon that does not exist (HTML, the name escaped; 2026-12-21: the page showed "Taxon not
     * found for family:null subfamily:null genus:zzqxnonsense ..."). It keeps the words "Taxon not found", which the
     * link check and old bookmarks' readers know.
     */
    public static String taxon(String name) {
        String n = name == null ? "" : name.trim();
        if (n.isEmpty()) return "Taxon not found.";
        return "Taxon not found: AntWeb has no taxon named " + Html.esc(n.substring(0, 1).toUpperCase(java.util.Locale.ROOT) + n.substring(1)) + ".";
    }

    /** The name a taxon page was asked for, from its parameters: genus, species and subspecies, else the subfamily, else name=. */
    public static String taxonTyped(String subfamily, String genus, String species, String subspecies, String name) {
        StringBuilder b = new StringBuilder();
        for (String part : new String[] {genus, species, subspecies}) {
            if (part == null || part.trim().isEmpty() || "null".equals(part.trim())) continue;
            b.append(b.length() == 0 ? "" : " ").append(part.trim());
        }
        String typed = b.length() > 0 ? b.toString() : subfamily != null && !subfamily.trim().isEmpty() && !"null".equals(subfamily.trim()) ? subfamily.trim()
            : name == null ? "" : name.trim();
        return typed.isEmpty() ? "" : typed.substring(0, 1).toUpperCase(java.util.Locale.ROOT) + typed.substring(1);
    }

    /** The page text (HTML): the sentence, then where to go on. */
    public static String body(String sentenceHtml, String domainApp) {
        return "<p>" + sentenceHtml + "</p>"
            + "<p>Try the <a href=\"" + domainApp + "/filters.do\">search page</a> or <a href=\"" + domainApp
            + "/browse.do?name=formicidae&amp;rank=family&amp;project=allantwebants\">Browse taxa</a>.</p>";
    }

    /** Shows the not-found page with this sentence (HTML); typed is what the visitor asked for, kept in the search box. */
    public static ActionForward forward(HttpServletRequest request, ActionMapping mapping, String sentenceHtml, String typed) {
        request.setAttribute("header", TITLE);
        request.setAttribute("awNotFound", Boolean.TRUE);
        if (typed != null) request.setAttribute("awSearchText", typed.trim());
        request.setAttribute("message", body(sentenceHtml, AntwebProps.getDomainApp()));
        return mapping.findForward("message");
    }
}
