package test.org.calacademy.antweb.search;

import junit.framework.TestCase;

import org.calacademy.antweb.search.SearchLinks;

/**
 * The result views of an advanced search (2026-12-21, Brian Fisher and the reviewers): one tool bar on every view,
 * each button the same search in another view; what was searched in one line; field guide and download from the
 * address. Pure logic only (no database). Run by .github/workflows/tests.yaml.
 */
public class ResultViewsTest extends TestCase {

    private static final String Q = "searchMethod=advancedSearch&genus=Tapinoma&country=Madagascar";

    /** A button of the tool bar carries the whole search and its sort, and drops what belongs to one view. */
    public void testBaseQueryKeepsTheSearchAndItsSort() {
        assertEquals(Q + "&sortBy=country&sortOrder=down",
            SearchLinks.baseQuery("output=list&" + Q + "&resultRank=species&sortBy=country&sortOrder=down&page=3&sorted=1&t=&x=4&y=5&ticked=1"));
        assertEquals(Q, SearchLinks.baseQuery(Q));
        assertEquals("", SearchLinks.baseQuery(null));
        // a pasted list keeps its encoded line breaks
        assertEquals("searchMethod=advancedSearch&name=Mystrium+rogeri%0AMystrium+mysticum",
            SearchLinks.baseQuery("searchMethod=advancedSearch&name=Mystrium+rogeri%0AMystrium+mysticum&output=compareImages"));
    }

    /** The view shown, so its button is marked. */
    public void testCurrentView() {
        assertEquals("list", SearchLinks.current(null, null));
        assertEquals("list", SearchLinks.current("list", "specimen"));
        assertEquals("species", SearchLinks.current("list", "species"));
        assertEquals("species", SearchLinks.current("", "genus"));
        assertEquals("viewImages", SearchLinks.current("viewImages", "species"));
        assertEquals("map", SearchLinks.current("mapSpecimen", null));
        assertEquals("map", SearchLinks.current("mapLocality", null));
        assertEquals("compareImages", SearchLinks.current("compareImages", null));
        assertEquals("fieldGuide", SearchLinks.current("fieldGuide", "species"));
    }
}
