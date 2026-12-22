package test.org.calacademy.antweb.curate;

import java.util.LinkedHashMap;

import junit.framework.TestCase;

import org.calacademy.antweb.curate.OutlierReviewAction;
import org.calacademy.antweb.curate.OutlierRules;
import org.calacademy.antweb.home.OutlierReviewDb;
import org.calacademy.antweb.home.OutlierReviewDb.Filter;
import org.calacademy.antweb.home.OutlierReviewDb.Options;
import org.calacademy.antweb.home.OutlierSettingDb;

/**
 * The shown limit of the page "Possible distribution outliers" is a setting an administrator changes on the page
 * (Brian Fisher, 2026-12-17: "lower the limit as we work down the list"; a setting since 2026-12-22, no deploy
 * needed): what a stored or typed value may be, the sentence and the form of the page, and that the filter follows
 * the limit. No database: the table is OutlierSettingDbTest's.
 */
public class OutlierLimitTest extends TestCase {

    private static final String CSRF = "<input type=\"hidden\" name=\"_csrf\" value=\"TOKEN\">";

    public void testTheBoundsOfTheLimit() {
        assertEquals("not below the rule's own floor", (int) OutlierRules.MIN_SCALED_KM, OutlierSettingDb.MIN_KM);
        assertEquals(500, OutlierSettingDb.MIN_KM);
        assertEquals(20000, OutlierSettingDb.MAX_KM);
        assertEquals(Integer.valueOf(500), OutlierSettingDb.cleanLimit("500"));
        assertEquals(Integer.valueOf(20000), OutlierSettingDb.cleanLimit("20000"));
        assertEquals(Integer.valueOf(750), OutlierSettingDb.cleanLimit(" 750 "));
        assertEquals(Integer.valueOf(1500), OutlierSettingDb.cleanLimit("1,500"));
        assertNull("below the floor", OutlierSettingDb.cleanLimit("499"));
        assertNull("above the ceiling", OutlierSettingDb.cleanLimit("20001"));
        assertNull(OutlierSettingDb.cleanLimit(null));
        assertNull(OutlierSettingDb.cleanLimit(""));
        assertNull(OutlierSettingDb.cleanLimit("-700"));
        assertNull(OutlierSettingDb.cleanLimit("700.5"));
        assertNull(OutlierSettingDb.cleanLimit("700 or 1=1"));
        assertNull(OutlierSettingDb.cleanLimit("99999999999999999999"));
    }

    public void testAStoredValueThatIsNoLimitIsTheConstant() {
        assertEquals(1000, OutlierReviewDb.SHOWN_KM);
        assertEquals("nothing stored, or no table", 1000, OutlierSettingDb.limit(null));
        assertEquals(700, OutlierSettingDb.limit("700"));
        assertEquals(1000, OutlierSettingDb.limit("abc"));
        assertEquals("a stored value out of bounds is not used", 1000, OutlierSettingDb.limit("100"));
        assertEquals(1000, OutlierSettingDb.limit("50000"));
    }

    public void testThePageSaysTheLimit() {
        String html = OutlierReviewAction.limitHtml(1000, 321);
        assertTrue(html, html.contains("Records farther than 1,000 km from the species&#39; other records are listed"));
        assertTrue(html, html.contains("<span id=\"possible-outliers-shown-km\">1,000</span>"));
        assertTrue(html, html.contains("<span id=\"possible-outliers-held-back\">321</span> open places are held back below the limit."));
        html = OutlierReviewAction.limitHtml(650, 1);
        assertTrue(html, html.contains("Records farther than 650 km from"));
        assertTrue(html, html.contains("</span> open place is held back"));
        assertFalse("the sentence has no form: curators see the limit and cannot change it", html.contains("<form") || html.contains("<input"));
        assertFalse(html.contains("\u2014"));
    }

    public void testTheAdministratorsFormHasTheTokenAndTheBounds() {
        Filter f = new Filter();
        f.shownKm = 800;
        f.country = "Kenya";
        String html = OutlierReviewAction.limitForm(f, CSRF);
        assertTrue(html, html.contains("<form method=\"post\"") && html.contains("/possibleOutliers.do\"") && html.contains("id=\"possible-outliers-limit-form\""));
        assertTrue("the same form token as the answer forms", html.contains(CSRF));
        assertTrue(html, html.contains("Show records farther than"));
        assertTrue(html, html.contains("name=\"shownKm\"") && html.contains("min=\"500\"") && html.contains("max=\"20000\"") && html.contains("value=\"800\""));
        assertTrue(html, html.contains("id=\"possible-outliers-limit-save\"") && html.contains(">Save</button>"));
        assertTrue("the filter to come back to", html.contains("<input type=\"hidden\" name=\"country\" value=\"Kenya\">"));
        assertFalse("the form gives no answer", html.contains("name=\"answer\""));
    }

    public void testTheSentenceAfterAChange() {
        assertEquals("Saved: records farther than 750 km from the species' other records are listed now (the limit was 1,000 km).",
            OutlierReviewAction.limitSentence(true, 1000, 750));
        assertEquals("Nothing changed: the limit must be a whole number from 500 to 20,000 km.", OutlierReviewAction.limitSentence(true, 1000, null));
        assertEquals("a curator cannot change it", "Nothing changed: only an administrator sets the limit.", OutlierReviewAction.limitSentence(false, 1000, 750));
    }

    public void testTheFilterFollowsTheLimit() {
        assertEquals(700, OutlierReviewAction.cleanMinKm(null, 700));
        assertEquals("never below the shown limit", 700, OutlierReviewAction.cleanMinKm("600", 700));
        assertEquals(900, OutlierReviewAction.cleanMinKm("900", 700));
        Filter f = new Filter();
        f.shownKm = 700;
        OutlierReviewAction.clean(f, new Options(), null, null, null, null, null, null, null, null, "900");
        assertEquals(900, f.minKm);
        assertEquals("a distance above the limit is a filter", "?minKm=900", OutlierReviewAction.query(f, false, null));
        OutlierReviewAction.clean(f, new Options(), null, null, null, null, null, null, null, null, "300");
        assertEquals("", OutlierReviewAction.query(f, false, null));
        String form = OutlierReviewAction.filterForm(false, f, new Options(), new LinkedHashMap<>());
        assertTrue(form, form.contains("name=\"minKm\"") && form.contains("min=\"700\"") && form.contains("value=\"700\""));
        assertEquals("the limit travels with a copy", 700, f.copy().shownKm);
    }

    public void testTheListIsCutAtTheLimitOfTheServer() {
        assertEquals("(o.reason <> 'far' or o.km >= 700)", OutlierReviewDb.shown(700));
        assertEquals(700, new OutlierReviewDb(null, 700).shownKm());
        assertEquals("without a setting: the constant", 1000, new OutlierReviewDb(null).shownKm());
        assertEquals("a limit out of bounds is not used", 1000, new OutlierReviewDb(null, 5).shownKm());
    }
}
