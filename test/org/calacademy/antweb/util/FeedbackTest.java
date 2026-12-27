package test.org.calacademy.antweb.util;

import java.util.Arrays;

import junit.framework.TestCase;

import org.calacademy.antweb.util.Feedback;

/**
 * Feedback on the new search and tools (Brian Fisher, 2026-12-19: "there must be some way to get feedback"): a short
 * form on the tool pages (useful or not, an optional comment, an optional email), human-checked, rate-limited per
 * network, stored in the database and listed on feedback.do for admins; nothing is emailed per answer.
 */
public class FeedbackTest extends TestCase {

    public void testAnAnswerNeedsAVerdictAndKeepsWithinLimits() {
        assertNull(new Feedback.Entry("yes", "", "", "/advancedSearch.do").problem());
        assertNull(new Feedback.Entry("no", "The label is too small", "me@example.org", "/advancedSearch.do").problem());
        assertNotNull(new Feedback.Entry("maybe", "", "", "/x.do").problem());
        assertNotNull(new Feedback.Entry(null, "", "", "/x.do").problem());
        assertNotNull(new Feedback.Entry("yes", "", "not an email", "/x.do").problem());
        char[] longText = new char[Feedback.COMMENT_MAX + 1];
        Arrays.fill(longText, 'a');
        assertNotNull(new Feedback.Entry("yes", new String(longText), "", "/x.do").problem());
    }

    public void testThePageIsAPathOnThisSiteOnly() {
        assertEquals("/advancedSearch.do", Feedback.pagePath("/advancedSearch.do?output=viewImages&name=x"));
        assertEquals("/advancedSearch.do", Feedback.pagePath("https://www.antweb.org/advancedSearch.do?x=1"));
        assertEquals("", Feedback.pagePath("javascript:alert(1)"));
        assertEquals("", Feedback.pagePath(null));
    }

    public void testAtMostTenAnswersAnHourFromOneNetwork() {
        Feedback.resetLimits();
        long now = 1_000_000L;
        for (int i = 0; i < Feedback.MAX_PER_HOUR; i++) assertTrue(Feedback.allow("203.0.113.5", now + i));
        assertFalse(Feedback.allow("203.0.113.5", now + 100));
        assertTrue(Feedback.allow("198.51.100.7", now + 100));
        assertTrue(Feedback.allow("203.0.113.5", now + 3_600_001L));
    }

    // The weekly digest (Brian Fisher, 2026-12-19): on Mondays the daily update emails the past week's answers.
    public void testTheDigestIsSentOnMondaysOnly() {
        assertTrue(Feedback.isDigestDay(java.time.LocalDate.of(2026, 12, 21)));    // a Monday
        assertFalse(Feedback.isDigestDay(java.time.LocalDate.of(2026, 12, 19)));   // a Saturday
    }

    public void testTheDigestCountsAndListsEachAnswer() {
        java.util.List<java.util.Map<String, String>> rows = new java.util.ArrayList<>();
        rows.add(java.util.Map.of("created", "2026-12-20 09:12:00", "verdict", "yes", "comment", "", "email", "", "page", "/advancedSearch.do", "login_id", "0"));
        rows.add(java.util.Map.of("created", "2026-12-18 17:40:00", "verdict", "no", "comment", "The label is too small", "email", "a@b.org", "page", "/advancedSearch.do", "login_id", "12"));
        // since 2026-12-23 the digest lists what is still open (New, In progress), not the past week: FeedbackStatusTest
        String text = Feedback.digest(rows, 2, 0, "https://www.antweb.org");
        assertTrue(text, text.startsWith("2 new, 0 in progress. Open list: https://www.antweb.org/feedback.do\n"));
        assertTrue(text, text.contains("The label is too small"));
        assertTrue(text, text.contains("a@b.org"));
        assertNull(Feedback.digest(new java.util.ArrayList<>(), 0, 0, "https://www.antweb.org"));
    }

    // Who sent it (Brian Fisher, 2026-12-22: "why give me 23 instead of looking up the real name"): the list and
    // the digest name the person (rows of Feedback.list and open carry the login's columns of one left join).
    private static java.util.Map<String, String> row(String email, String loginId, String found, String first, String last,
                                                      String name, String loginEmail) {
        java.util.Map<String, String> m = new java.util.HashMap<>();
        m.put("created", "2026-12-22 10:00:00"); m.put("verdict", "no"); m.put("comment", "x"); m.put("page", "/advancedSearch.do");
        m.put("email", email); m.put("login_id", loginId); m.put("login_found", found);
        m.put("login_first_name", first); m.put("login_last_name", last); m.put("login_name", name); m.put("login_email", loginEmail);
        return m;
    }

    public void testFromIsThePersonsNameAndTheirLoginsEmail() {
        java.util.Map<String, String> r = row("", "23", "1", "Jane", "Doe", "jdoe", "jane@example.org");
        assertEquals("Jane Doe", Feedback.fromName(r));
        assertEquals("jane@example.org", Feedback.fromEmail(r));
        assertEquals("Jane Doe <jane@example.org>", Feedback.fromText(r));
        String html = Feedback.fromHtml(r, "https://www.antweb.org");
        assertTrue(html, html.contains("<a href=\"https://www.antweb.org/viewLogin.do?id=23\">Jane Doe</a>"));
        assertTrue(html, html.contains("jane@example.org"));
        // the email typed with the answer comes first
        r = row("other@example.org", "23", "1", "Jane", "Doe", "jdoe", "jane@example.org");
        assertEquals("other@example.org", Feedback.fromEmail(r));
    }

    public void testFromIsTheUserNameWhenTheLoginHasNoNames() {
        java.util.Map<String, String> r = row("", "23", "1", "", null, "jdoe", "");
        assertEquals("jdoe", Feedback.fromName(r));
        assertEquals("", Feedback.fromEmail(r));
        assertEquals("jdoe", Feedback.fromText(r));
        assertEquals("login 23", Feedback.fromName(row("", "23", "1", " ", "", "", "")));
    }

    public void testFromAVisitorAndFromADeletedLogin() {
        java.util.Map<String, String> r = row("", "0", "0", null, null, null, null);
        assertEquals("visitor", Feedback.fromName(r));
        assertEquals("visitor", Feedback.fromText(r));
        assertEquals("visitor", Feedback.fromHtml(r, ""));
        r = row("v@example.org", "0", "0", null, null, null, null);
        assertEquals("visitor <v@example.org>", Feedback.fromText(r));
        assertTrue(Feedback.fromHtml(r, "").contains("v@example.org"));
        assertFalse(Feedback.fromHtml(r, "").contains("<a "));
        r = row("", "23", "0", null, null, null, null);
        assertEquals("login 23 (deleted)", Feedback.fromName(r));
        assertEquals("login 23 (deleted)", Feedback.fromHtml(r, ""));
        // rows without the login's columns (an old caller): never a bare number without a word
        assertEquals("login 12 (deleted)", Feedback.fromName(java.util.Map.of("login_id", "12", "email", "")));
    }

    public void testFromEscapesWhatPeopleTyped() {
        java.util.Map<String, String> r = row("", "23", "1", "<script>alert(1)</script>", "O\"Neil & co", "x", "a\"b<c@example.org");
        String html = Feedback.fromHtml(r, "");
        assertFalse(html, html.contains("<script>"));
        assertTrue(html, html.contains("&lt;script&gt;"));
        assertFalse(html, html.contains("a\"b<c"));
        assertFalse(html, html.contains("& co"));
        // the id in the link is a number whatever the row holds
        r = row("", "23\"><b>", "1", "Jane", "Doe", "jdoe", "");
        assertFalse(Feedback.fromHtml(r, ""), Feedback.fromHtml(r, "").contains("<b>"));
    }

    public void testTheDigestSaysWhoSentEachAnswer() {
        java.util.List<java.util.Map<String, String>> rows = new java.util.ArrayList<>();
        rows.add(row("", "23", "1", "Jane", "Doe", "jdoe", "jane@example.org"));
        rows.add(row("v@example.org", "0", "0", null, null, null, null));
        rows.add(row("", "0", "0", null, null, null, null));
        rows.add(row("", "41", "0", null, null, null, null));
        String text = Feedback.digest(rows, 4, 0, "https://www.antweb.org");
        assertTrue(text, text.contains("from Jane Doe <jane@example.org>"));
        assertTrue(text, text.contains("from visitor <v@example.org>"));
        assertTrue(text, text.contains("from visitor\n"));
        assertTrue(text, text.contains("from login 41 (deleted)"));
    }

    // The view of a search the person was on (2026-12-22): part of the page text, from the fixed names of the
    // views only; the query itself (it can hold names a person typed) is still not kept.
    public void testThePageTextSaysWhichViewOfASearch() {
        assertEquals("/advancedSearch.do (Compare images)", Feedback.pageText("/advancedSearch.do?name=secret", "compareImages", "specimen"));
        assertEquals("/advancedSearch.do (View images)", Feedback.pageText("/advancedSearch.do", "viewImages", ""));
        assertEquals("/advancedSearch.do (Map)", Feedback.pageText("/advancedSearch.do", "mapSpecimen", null));
        assertEquals("/advancedSearch.do (Field guide)", Feedback.pageText("/advancedSearch.do", "fieldGuide", null));
        assertEquals("/advancedSearch.do (Species list)", Feedback.pageText("/advancedSearch.do", "list", "species"));
        assertEquals("/advancedSearch.do (Specimens)", Feedback.pageText("/advancedSearch.do", "list", "specimen"));
        assertEquals("/advancedSearch.do (Specimens)", Feedback.pageText("/advancedSearch.do", "", "specimen"));
        // nothing known about the view, an unknown value or another page: the path alone
        assertEquals("/advancedSearch.do", Feedback.pageText("/advancedSearch.do", null, null));
        assertEquals("/advancedSearch.do", Feedback.pageText("/advancedSearch.do", "<script>", "species"));
        assertEquals("/advancedSearch.do", Feedback.pageText("/advancedSearch.do", "list", "Mystrium rogeri"));
        assertEquals("/description.do", Feedback.pageText("/description.do", "viewImages", null));
        assertEquals("", Feedback.pageText("javascript:alert(1)", "viewImages", null));
        assertEquals("/advancedSearch.do (View images)",
            new Feedback.Entry("yes", "", "", "/advancedSearch.do?x=1", "viewImages", "specimen").page);
        assertEquals("/advancedSearch.do", new Feedback.Entry("yes", "", "", "/advancedSearch.do?output=viewImages").page);
        // a very long path keeps within the column
        char[] longPath = new char[Feedback.PAGE_MAX + 50];
        java.util.Arrays.fill(longPath, 'a');
        assertTrue(Feedback.pageText("/" + new String(longPath), "viewImages", null).length() <= Feedback.PAGE_MAX);
    }

    // Taxon and specimen pages (Brian Fisher, 2026-12-23: the Feedback pill on description.do and specimen.do): the
    // page of an answer says what the person was looking at, from fixed patterns only: the rank and catalogue name
    // of the taxon the page showed, the tab (from the path), the specimen code. The query of the address is never kept.
    public void testATaxonPageSaysItsRankNameAndTab() {
        assertEquals("/description.do (species: Mystrium rogeri, tab Overview)",
            Feedback.pageText("/description.do?genus=mystrium&species=rogeri&rank=species", null, null, "species", "Mystrium rogeri", null));
        assertEquals("/images.do (species: Mystrium rogeri, tab Images)",
            Feedback.pageText("/images.do", null, null, "species", "Mystrium rogeri", null));
        assertEquals("/browse.do (genus: Mystrium, tab Species)",
            Feedback.pageText("/browse.do", "", "", "genus", "Mystrium", ""));
        assertEquals("/browse.do (species: Mystrium rogeri, tab Specimens)",
            Feedback.pageText("/browse.do", "", "", "species", "Mystrium rogeri", ""));
        assertEquals("/browse.do (subfamily: Amblyoponinae, tab Genera)",
            Feedback.pageText("/browse.do", "", "", "Subfamily", " Amblyoponinae ", ""));
        assertEquals("/browse.do (family: Formicidae, tab Subfamilies)",
            Feedback.pageText("/browse.do", "", "", "family", "Formicidae", ""));
        assertEquals("/bigMap.do (genus: Mystrium, tab Map)",
            Feedback.pageText("https://www.antweb.org/bigMap.do?taxonName=amblyoponinaemystrium", null, null, "genus", "Mystrium", null));
        // a morphospecies code name is a catalogue name too
        assertEquals("/description.do (species: Camponotus (Myrmentoma) jtl-012, tab Overview)",
            Feedback.pageText("/description.do", null, null, "species", "Camponotus (Myrmentoma) jtl-012", null));
        // a rank the site does not have, or no name, gives the path alone
        assertEquals("/description.do", Feedback.pageText("/description.do", null, null, "kingdom", "Mystrium rogeri", null));
        assertEquals("/description.do", Feedback.pageText("/description.do", null, null, "species", "  ", null));
        assertEquals("/description.do", Feedback.pageText("/description.do", null, null, null, null, null));
        // only on the pages of a taxon: elsewhere the fields are ignored, and a search keeps its view
        assertEquals("/curate.do", Feedback.pageText("/curate.do", null, null, "species", "Mystrium rogeri", null));
        assertEquals("/advancedSearch.do (Compare images)",
            Feedback.pageText("/advancedSearch.do", "compareImages", "", "species", "Mystrium rogeri", "casent0172015"));
        assertEquals("/advancedSearch.do (Compare images)", Feedback.pageText("/advancedSearch.do", "compareImages", ""));
        // the form's answer carries it
        assertEquals("/description.do (species: Mystrium rogeri, tab Overview)",
            new Feedback.Entry("yes", "", "", "/description.do?x=1", null, null, "species", "Mystrium rogeri", null).page);
    }

    public void testASpecimenPageSaysItsCode() {
        assertEquals("/specimen.do (CASENT0172015)",
            Feedback.pageText("/specimen.do?name=casent0172015", null, null, null, null, "casent0172015"));
        assertEquals("/specimenImages.do (CASENT0172015)",
            Feedback.pageText("/specimenImages.do", null, null, "", "", " casent0172015 "));
        assertEquals("/bigPicture.do (CASENT0172015-D01)",
            Feedback.pageText("/bigPicture.do?name=casent0172015-d01&shot=h&number=1", null, null, null, null, "casent0172015-d01"));
        assertEquals("/bigMap.do (CASENT0172015)",
            Feedback.pageText("/bigMap.do?specimen=casent0172015", null, null, "specimen", "Mystrium rogeri", "casent0172015"));
        // a code with anything but letters, digits, hyphen, underscore, dot and colon is not kept at all
        assertEquals("/specimen.do", Feedback.pageText("/specimen.do", null, null, null, null, "\"><img src=x onerror=alert(1)>"));
        assertEquals("/specimen.do", Feedback.pageText("/specimen.do", null, null, null, null, "casent0172015' or '1'='1"));
        char[] longCode = new char[Feedback.CODE_MAX + 1];
        Arrays.fill(longCode, 'a');
        assertEquals("/specimen.do", Feedback.pageText("/specimen.do", null, null, null, null, new String(longCode)));
        assertEquals("/specimen.do", Feedback.pageText("/specimen.do", null, null, null, null, ""));
        // a code is kept on the pages of a specimen only
        assertEquals("/description.do", Feedback.pageText("/description.do", null, null, null, null, "casent0172015"));
    }

    public void testAnOverLongNameIsCutAndThePageStaysWithinItsColumn() {
        char[] longName = new char[1000];
        Arrays.fill(longName, 'a');
        String text = Feedback.pageText("/images.do", null, null, "species", "Mystrium " + new String(longName), null);
        assertTrue(text, text.length() <= Feedback.PAGE_MAX);
        assertTrue(text, text.startsWith("/images.do (species: Mystrium aaaa"));
        assertTrue(text, text.endsWith("..., tab Images)"));
        assertEquals(Feedback.TAXON_MAX, Feedback.taxonNameText("Mystrium " + new String(longName)).length());
        // a very long path with a name: still within the column (the path alone, itself cut)
        char[] longPath = new char[Feedback.PAGE_MAX];
        Arrays.fill(longPath, 'p');
        String cut = Feedback.pageText("/" + new String(longPath) + "/description.do", null, null, "species", "Mystrium rogeri", null);
        assertTrue(cut, cut.length() <= Feedback.PAGE_MAX);
    }

    public void testHostileCharactersInANameAreTakenOut() {
        String text = Feedback.pageText("/description.do", null, null, "species",
            "Mystrium <script>alert('x')</script> \"rogeri\" & ; -- \n\r\t %3C \u0000 \\ / = ` $ {} []", null);
        for (char c : "<>\"'&;\n\r\t%\u0000\\/=`${}[]".toCharArray())
            assertTrue("kept " + (int) c + " in " + text, text.substring("/description.do".length()).indexOf(c) < 0);
        assertEquals("/description.do (species: Mystrium scriptalert(x)script rogeri -- 3C, tab Overview)", text);
        assertEquals("Mystrium rogeri", Feedback.taxonNameText("  Mystrium \n  rogeri\u2028 "));
        assertEquals("", Feedback.taxonNameText("<>\"'&"));
        assertEquals("", Feedback.taxonNameText(null));
        // the rank is never what was sent, only the site's own word
        assertEquals("/description.do", Feedback.pageText("/description.do", null, null, "<b>species</b>", "Mystrium", null));
    }

    // What the page gives the form (common/pageFeedback.jsp): attributes, every value checked and escaped.
    public void testThePageHandsTheFormItsTaxonOrItsSpecimenCode() {
        assertEquals(" data-fb-rank=\"species\" data-fb-taxon=\"Mystrium rogeri\"", Feedback.pageData("species", "Mystrium rogeri", null));
        assertEquals(" data-fb-code=\"casent0172015\"", Feedback.pageData("specimen", "CASENT0172015", "casent0172015"));
        assertEquals("", Feedback.pageData(null, null, null));
        assertEquals("", Feedback.pageData("species", "Mystrium rogeri", "\"><script>"));
        String hostile = Feedback.pageData("genus", "\"><script>alert(1)</script>", null);
        assertEquals(" data-fb-rank=\"genus\" data-fb-taxon=\"scriptalert(1)script\"", hostile);
    }
}
