package test.org.calacademy.antweb.util;

import junit.framework.TestCase;

import org.calacademy.antweb.util.Feedback;
import org.calacademy.antweb.util.FeedbackReports;
import org.calacademy.antweb.util.PageTools;

/**
 * The Feedback button in the page controls, the line "See something amiss? Let us know." under the page and Cite this
 * page, on every public data page (Brian Fisher, 2026-12-29): which page gets which.
 */
public class PageToolsTest extends TestCase {

    public void testDataPagesWithoutTheFormGetButtonAndLine() {
        for (String page : new String[] {"/country.jsp", "/museum.jsp", "/bioregion.jsp", "/project.jsp", "/adm1.jsp", "/countries.jsp",
                "/bioregions.jsp", "/taxonomicPage.jsp", "/util/statsPage.jsp", "/util/imagingProgress.jsp", "/artist.jsp", "/groups.jsp",
                "/mapComparison.jsp", "/endemic.jsp", "/search/recentSearchResults.jsp", "/curators.jsp"}) {
            assertTrue(page, PageTools.button(page));
            assertFalse(page, PageTools.buttonWaits(page));
            assertTrue(page, PageTools.line(page));
        }
    }

    public void testPagesThatHoldTheFormGetNoSecondOne() {
        for (String page : new String[] {"/collection.jsp", "/locality.jsp", "/homonymPage.jsp"}) {
            assertTrue(page + ": its form is there, its button was hidden", PageTools.button(page));
            assertFalse(page + " has the line", PageTools.line(page));
        }
        for (String page : new String[] {"/bigPicture.jsp", "/search/compareImages.jsp", "/search/fieldGuide.jsp",
                "/search/advancedSearchResults.jsp", "/search/advancedSearchResultsByTaxon.jsp", "/search/placeRows.jsp", "/dynamicMap.jsp"}) {
            assertFalse(page + " as a rule has its own button", PageTools.button(page));
            assertTrue(page + ": shown only when the page drew no form (a field guide of a place)", PageTools.buttonWaits(page));
            assertTrue(page + " had no line", PageTools.line(page));
        }
        for (String page : new String[] {"/taxonPage.jsp", "/showBrowse.jsp", "/imagePage.jsp", "/specimen.jsp", "/specimenImages.jsp"}) {
            assertFalse(page, PageTools.button(page));
            assertFalse(page, PageTools.line(page));
        }
    }

    public void testOtherPagesStayAsTheyAre() {
        for (String page : new String[] {"/", "/index.jsp", "/about.jsp", "/login.jsp", "/search/advancedSearch.jsp", "/curate/curate.jsp", "/error.jsp", null}) {
            assertFalse("" + page, PageTools.button(page));
            assertFalse("" + page, PageTools.line(page));
            assertFalse("" + page, PageTools.cite(page, false));
        }
    }

    public void testCiteOnResultsAndNumbers() {
        for (String page : new String[] {"/collection.jsp", "/locality.jsp", "/util/statsPage.jsp", "/documentation/howAntWebCounts.jsp", "/countries.jsp", "/curators.jsp", "/imageLikes.jsp",
                "/search/fieldGuide.jsp", "/search/compareImages.jsp", "/search/advancedSearchResults.jsp", "/search/advancedSearchResultsByTaxon.jsp",
                "/search/placeRows.jsp"})
            assertTrue(page, PageTools.cite(page, false));
        assertTrue("the map of a search", PageTools.cite("/dynamicMap.jsp", true));
        assertFalse("another map has the page tools of every page", PageTools.cite("/dynamicMap.jsp", false));
        assertFalse("the search form is no result", PageTools.cite("/search/filters.jsp", false));
    }

    public void testAReportOfAPlaceSaysWhichPlace() {
        assertEquals("/country.do (Comoros)", Feedback.pageText("/country.do", null, null, null, null, "Comoros"));
        assertEquals("/taxonomicPage.do (C\u00f4te d'Ivoire, species list (Curated))",
            Feedback.pageText("/taxonomicPage.do", null, null, null, null, "C\u00f4te d'Ivoire, species list (Curated)"));
        assertEquals("/artist.do (id 23)", Feedback.pageText("/artist.do", null, null, null, null, "id 23"));
        assertEquals("a place cannot bring markup", "/country.do", Feedback.pageText("/country.do", null, null, null, null, "<b>x</b>"));
        assertEquals("nor a line of its own", "/country.do", Feedback.pageText("/country.do", null, null, null, null, "a\nb"));
        assertEquals("another page keeps its path", "/statsPage.do", Feedback.pageText("/statsPage.do", null, null, null, null, "Comoros"));
        assertEquals(" data-fb-code=\"C&#39;ote\"", Feedback.placeData("C'ote").replace("&#039;", "&#39;"));
        assertEquals("", Feedback.placeData("<b>"));
        assertEquals("", Feedback.placeData(null));
        // a place is no record of an upload group: its reports go to the AntWeb address
        assertEquals("", FeedbackReports.record("/country.do (Comoros)"));
        assertEquals("", FeedbackReports.record("/taxonomicPage.do (Comoros, species list (Curated))"));
    }

    public void testAboutThePage() {
        assertEquals("id 23", PageTools.about("/artist.jsp", null, "23"));
        assertEquals("only a number", "", PageTools.about("/group.jsp", null, "23 or 1=1"));
        assertEquals("Comoros, species list (Curated)", PageTools.about("/taxonomicPage.jsp", "Comoros, species list (Curated)", null));
        assertEquals("a place left in the session is not the page's", "", PageTools.about("/util/statsPage.jsp", "Comoros", null));
        assertEquals("nor on a list of places", "", PageTools.about("/countries.jsp", "Comoros", null));
    }
}
