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
 * A taxon AntWeb does not have is said in one sentence on every path, with a link to AntCat's search (taxon(),
 * 2026-12-22) and the close names (withSuggestions()).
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

    /** AntCat's search for a name, as its own search box asks it. */
    static String antcatSearchUrl(String name) {
        return "https://www.antcat.org/catalog/search?qq=" + java.net.URLEncoder.encode(name, java.nio.charset.StandardCharsets.UTF_8);
    }

    /** Whether the text reads as a scientific name: one to four words of letters, no digits. */
    static boolean readsAsName(String t) {
        return t.matches("\\p{L}[\\p{L}.()\\-]*( [\\p{L}(][\\p{L}.()\\-]*){0,3}");
    }

    /**
     * The sentence for text typed in the search box that matches nothing (HTML, the text escaped): when the text
     * reads as a scientific name it is the sentence of a taxon AntWeb does not have (taxon()), the same as on the
     * taxon pages; other text (digits, signs) gets nothing().
     */
    public static String name(String typed) {
        String t = typed == null ? "" : typed.trim().replaceAll("\\s+", " ");
        return readsAsName(t) ? taxon(t) : nothing(t);
    }

    /**
     * THE sentence for a taxon that AntWeb does not have (HTML, the name escaped), one wording for every path: the
     * taxon pages (BrowseAction), the field guide (FieldGuideAction) and the search box (SmartSearch, through
     * name()). "AntWeb has no taxon named X." and, when the name reads as a scientific name, a link to AntCat's
     * search for it, because it may be an old name that AntCat lists only in the history of another name and AntWeb
     * therefore has no row for (a user, 2026-12-21). Old names AntWeb does have open their own page
     * (common/nameNote.jsp). 2026-12-22: until then the taxon pages said it twice ("Taxon not found: AntWeb has no
     * taxon named X. Nothing in AntWeb matches X. If it is ..."). No name at all: "Taxon not found."
     */
    public static String taxon(String name) {
        String n = name == null ? "" : name.trim().replaceAll("\\s+", " ");
        if (n.isEmpty()) return "Taxon not found.";
        n = n.substring(0, 1).toUpperCase(java.util.Locale.ROOT) + n.substring(1);
        String sentence = "AntWeb has no taxon named " + Html.esc(n) + ".";
        if (!readsAsName(n)) return sentence;
        return sentence + " If it is a name no longer in use, AntCat may list it: <a id=\"not_found_antcat\" href=\""
            + Html.escAttr(antcatSearchUrl(n)) + "\">search AntCat for " + Html.esc(n) + "</a>.";
    }

    /**
     * taxon(name), unless the name is a homonym that another name replaced (upload.ReplacedHomonyms, 30 Dec 2026): AntWeb
     * has no page for such a name, and "AntWeb has no taxon named Anoplolepis longipes" sent the reader away from a
     * species AntWeb has under the name that replaced it. One sentence for each homonym of the spelling.
     */
    public static String taxon(String name, java.sql.Connection connection) {
        try {
            String n = name == null ? "" : name.trim().replaceAll("\\s+", " ");
            StringBuilder html = new StringBuilder();
            for (org.calacademy.antweb.upload.ReplacedHomonyms.Row row : org.calacademy.antweb.upload.ReplacedHomonyms.named(connection, n)) {
                // The link only when AntWeb has the page of the current name (a name the import left out has none).
                boolean hasPage = org.calacademy.antweb.upload.ReplacedHomonyms.hasPage(connection, row.currentTaxonName);
                html.append(org.calacademy.antweb.upload.ReplacedHomonyms.notFoundHtml(row, !hasPage ? null
                    : org.calacademy.antweb.upload.ReplacedHomonyms.currentLink(AntwebProps.getDomainApp(), row.currentName)));
            }
            if (html.length() > 0) return "<span id=\"not_found_homonym\">" + html + "</span>";
        } catch (RuntimeException e) {
            // the plain sentence answers
        }
        return taxon(name);
    }

    /**
     * The sentence with the close names after it, where there are any: " Did you mean <a>Madagascar</a>?"
     * (search.DidYouMean, from the names in memory). Every not-found path of a name ends with this.
     */
    public static String withSuggestions(String sentenceHtml, String typed) {
        try {
            return sentenceHtml + org.calacademy.antweb.search.DidYouMean.html(org.calacademy.antweb.search.DidYouMean.of(typed), AntwebProps.getDomainApp());
        } catch (RuntimeException e) {
            return sentenceHtml;   // the names are loading: the sentence alone
        }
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

    /**
     * The address of today's page for an old spelling (D-675; upload.SpellingHistoryDb.todaysName): the same kind of
     * page (description.do, browse.do or images.do) in the same place. placeQuery: PageScope.placeQuery of the request.
     */
    public static String todaysAddress(String target, String genus, String species, String subspecies, String placeQuery) {
        String page = target != null && target.contains("browse.do") ? "browse.do" : target != null && target.contains("images.do") ? "images.do" : "description.do";
        boolean sub = subspecies != null && !subspecies.isEmpty();
        return AntwebProps.getDomainApp() + "/" + page + "?genus=" + Html.url(genus) + "&species=" + Html.url(species)
            + (sub ? "&subspecies=" + Html.url(subspecies) : "") + "&rank=" + (sub ? "subspecies" : "species") + placeQuery;
    }

    /** Sends the visitor to today's page when the name is an old spelling of a valid name; false when it is not. */
    public static boolean openTodaysName(String typed, java.sql.Connection connection, HttpServletRequest request, jakarta.servlet.http.HttpServletResponse response) {
        if (connection == null) return false;
        try {
            org.calacademy.antweb.upload.SpellingHistory.Name now = new org.calacademy.antweb.upload.SpellingHistoryDb(connection).todaysName(typed);
            if (now == null) return false;
            HttpUtil.sendRedirect(todaysAddress(HttpUtil.getTarget(request), now.genus, now.species, now.subspecies, PageScope.placeQuery(request::getParameter)), request, response);
            return true;
        } catch (java.sql.SQLException | java.io.IOException | RuntimeException e) {
            return false;   // the not-found page answers
        }
    }

    /**
     * What a text that is no taxon may be (HTML; 28 Dec 2026: "Mont Galoko", the name of 5 localities, and "MCZC" answered
     * only "AntWeb has no taxon named ..."): the museum of a code (museums stay out of the box itself, D-498), and a search of
     * the localities with the text in their name. "" for a code or a text with other signs (mayBeALocality).
     */
    public static String elsewhere(String typed, String museumCode, String museumName, String domainApp) {
        String t = typed == null ? "" : typed.trim().replaceAll("\\s+", " ");
        if (!mayBeALocality(t)) return "";
        String museum = museumCode == null ? "" : "<p id=\"not_found_museum\">" + Html.esc(museumCode) + " is the code of a museum: <a href=\""
            + Html.escAttr(SpecimenShow.museumHref(domainApp, museumCode)) + "\">" + Html.esc(museumName == null || museumName.isBlank() ? museumCode : museumName) + "</a>.</p>";
        String localities = domainApp + "/advancedSearch.do?searchMethod=advancedSearch&advanced=true&localityNameSearchType=contains&localityName="
            + java.net.URLEncoder.encode(t.contains(",") ? "\"" + t + "\"" : t, java.nio.charset.StandardCharsets.UTF_8)   // unquoted, a comma separates two names
            + "&resultRank=specimen&redFlagOption=exclude&output=localities";
        return museum + "<p id=\"not_found_locality\">The search box finds names of ants, countries, regions and their provinces, and specimen codes. For a locality: <a rel=\"nofollow\" href=\""
            + Html.escAttr(localities) + "\">search the localities with " + Html.esc(t) + " in their name</a>.</p>";
    }

    /** Letters, digits and the signs of locality names ("Galoko chain, Mont Galoko", "Montagne d'Ambre"); one or two words with a digit are a code. */
    static boolean mayBeALocality(String t) {
        return t.matches("[\\p{L}\\p{M}\\p{N}.,'\u2019()/:\\- ]*\\p{L}{2}[\\p{L}\\p{M}\\p{N}.,'\u2019()/:\\- ]*") && (!t.matches(".*\\p{N}.*") || t.split(" ").length > 2);
    }

    /** elsewhere() with the museum whose code the text is, from the list in memory. A page asked for by the parts of a name is no typed text: "". */
    private static String elsewhere(HttpServletRequest request, String typed) {
        if (typed == null || request.getParameter("genus") != null || request.getParameter("species") != null || request.getParameter("subfamily") != null) return "";
        org.calacademy.antweb.Museum museum = MuseumMgr.getMuseum(typed.trim().toUpperCase(java.util.Locale.ROOT));
        return elsewhere(typed, museum == null ? null : museum.getCode(), museum == null ? null : museum.getName(), AntwebProps.getDomainApp());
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
        request.setAttribute("message", body(sentenceHtml, AntwebProps.getDomainApp()) + elsewhere(request, typed));
        return mapping.findForward("message");
    }
}
