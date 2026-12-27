package test.org.calacademy.antweb.search;

import java.util.Arrays;

import junit.framework.TestCase;

import org.calacademy.antweb.search.FieldGuideResultsAction;
import org.calacademy.antweb.search.GenericSearch;

/**
 * Search rules decided by Brian Fisher on 2026-10-27 (docs/flows/search.md): a value of several words is one phrase,
 * entries are separated by commas (code boxes: also spaces and line breaks), "not equals" excludes every entry,
 * taxon name "equals" is not a suffix match; field guides from a search use the caste chosen in the search (worker
 * when none). No database. Runs in CI (.github/workflows/tests.yaml).
 */
public class SearchRulesTest extends TestCase {

    /** getSearchString is protected: reach it through a subclass. */
    private static class Search extends GenericSearch {
        String clause(String property, String searchType, String value) {
            return getSearchString(property, searchType, value);
        }
    }

    private static String clause(String property, String searchType, String value) {
        return new Search().clause(property, searchType, value);
    }

    public void testSeveralWordsAreOnePhrase() {
        assertEquals(Arrays.asList("Santa Cruz"), GenericSearch.searchEntries("sp.localityname", "Santa   Cruz"));
        assertEquals("sp.localityname like '%Santa Cruz%'", clause("sp.localityname", "contains", "Santa Cruz"));
        assertEquals("sp.collectedby = 'B. L. Fisher'", clause("sp.collectedby", "equals", "B. L. Fisher"));
    }

    public void testCommasSeparateEntries() {
        assertEquals(Arrays.asList("Santa Cruz", "Bolivia"), GenericSearch.searchEntries("sp.localityname", "Santa Cruz, Bolivia,"));
        assertEquals("sp.museum = 'CASC' or sp.museum = 'MHNG'", clause("sp.museum", "equals", "CASC, MHNG"));
        // Double quotes still make one entry, also with a comma inside.
        assertEquals(Arrays.asList("Ranomafana, Madagascar", "Ifanadiana"),
            GenericSearch.searchEntries("sp.localityname", "\"Ranomafana, Madagascar\", Ifanadiana"));
    }

    public void testCodeBoxesTakeListsSeparatedBySpacesAndLineBreaks() {
        assertEquals(Arrays.asList("casent0001", "casent0002", "casent0003", "casent0004"),
            GenericSearch.searchEntries("sp.code", "casent0001 casent0002\r\ncasent0003,\tcasent0004"));
        assertEquals(2, GenericSearch.searchEntries("sp.localitycode", "BLF001 BLF002").size());
        assertEquals(2, GenericSearch.searchEntries("sp.collectioncode", "BLF001\nBLF002").size());
    }

    /** 2026-11-17: 275 pasted codes with the default "contains" took over a minute (a like '%..%' each); a list is exact. */
    public void testAListOfCodesIsMatchedExactly() {
        assertEquals("sp.code in ('CASENT4042552', 'CASENT4042553', 'casent''x')",
            clause("sp.code", "contains", "CASENT4042552\nCASENT4042553 casent'x"));
        assertEquals("sp.code in ('a1', 'b2')", clause("sp.code", "equals", "a1, b2"));
        assertEquals("one code keeps contains", "sp.code like '%casent0001%'", clause("sp.code", "contains", "casent0001"));
        assertTrue("not equals keeps excluding each", clause("sp.code", "notEquals", "a1 b2").contains(" and "));
        assertEquals("sp.collectioncode in ('BLF001', 'BLF002')", clause("sp.collectioncode", "contains", "BLF001\nBLF002"));
        assertTrue("other boxes are not changed", clause("sp.localityname", "contains", "Santa Cruz, Bolivia").contains(" or "));
        // the rule chosen: a list of parts of codes is matched exactly too (it finds only whole codes that equal them)
        assertEquals("sp.code in ('0123456', '0123457')", clause("sp.code", "contains", "0123456 0123457"));
        assertEquals("the alias equal", "sp.code in ('a1', 'b2')", clause("sp.code", "equal", "a1 b2"));
        assertEquals("equals", GenericSearch.codeSearchType("sp.code", "contains", 2));
        assertEquals("contains", GenericSearch.codeSearchType("sp.code", "contains", 1));
        assertEquals("notEquals", GenericSearch.codeSearchType("sp.code", "notEquals", 3));
    }

    public void testNotEqualsExcludesEveryEntry() {
        assertEquals("sp.family != 'Formicidae' and sp.family != 'Apidae'", clause("sp.family", "notEquals", "Formicidae, Apidae"));
        assertEquals("sp.family != 'Formicidae'", clause("sp.family", "notEquals", "Formicidae"));
    }

    public void testTaxonNameEqualsIsNotASuffix() {
        String c = GenericSearch.getTaxonNameEqualsString("equals", "rufa");
        assertEquals("(sp.taxon_name = 'rufa' or sp.taxon_name = concat(sp.subfamily, 'rufa') or sp.taxon_name like '% rufa' or sp.genus = 'rufa')", c);   // one word may be a genus (2026-12-21)
        assertFalse("not a suffix match", c.contains("'%rufa'"));
        assertEquals("(sp.taxon_name = 'formica rufa' or sp.taxon_name = concat(sp.subfamily, 'formica rufa')"
            + " or sp.taxon_name like '% formica rufa')", GenericSearch.getTaxonNameEqualsString("equals", "formica  rufa"));
        // Two names: either; not equals: neither.
        assertTrue(GenericSearch.getTaxonNameEqualsString("equals", "rufa, fusca").contains(") or ("));
        assertTrue(GenericSearch.getTaxonNameEqualsString("notEquals", "rufa, fusca").startsWith("not ("));
        assertTrue(GenericSearch.getTaxonNameEqualsString("notEquals", "rufa, fusca").contains(") and not ("));
    }

    public void testTaxonNameValueIsQuotedAndLikeEscaped() {
        String c = GenericSearch.getTaxonNameEqualsString("equals", "o'x_1%");
        assertTrue(c, c.contains("sp.taxon_name = 'o''x_1%'"));
        assertTrue(c, c.contains("like '% o''x\\\\_1\\\\%'"));
        assertEquals(" 1 = 1 ", GenericSearch.getTaxonNameEqualsString("equals", " , "));
    }

    public void testFieldGuideUsesTheSearchCaste() {
        assertEquals("male", FieldGuideResultsAction.fieldGuideCaste(null, "male"));
        assertEquals("other", FieldGuideResultsAction.fieldGuideCaste(null, "other"));
        assertEquals("worker", FieldGuideResultsAction.fieldGuideCaste(null, null));
        assertEquals("worker", FieldGuideResultsAction.fieldGuideCaste("default", ""));
        assertEquals("queen", FieldGuideResultsAction.fieldGuideCaste("queen", "male"));
    }

    public void testCollectionResultsDoNotUseAnEarlierSearchCaste() {
        assertEquals("male", FieldGuideResultsAction.searchCaste("male", new Object()));
        assertNull(FieldGuideResultsAction.searchCaste("male", new org.calacademy.antweb.Collection()));
        assertNull(FieldGuideResultsAction.searchCaste(null, new Object()));
    }

    private static String title(String genus, String genusType, String codes, String codeType) {
        org.calacademy.antweb.search.SearchParameters p = new org.calacademy.antweb.search.SearchParameters();
        p.setGenus(genus);
        p.setGenusSearchType(genusType);
        p.setSpecimenCode(codes);
        p.setSpecimenCodeSearchType(codeType);
        return new org.calacademy.antweb.search.AdvancedSearchAction().getSearchTitle(p);
    }

    /** Review of #376: the results title says how each box was searched, and a pasted list of codes is shown as
     *  "is one of N codes" (it is matched exactly), not the whole list. */
    public void testTitleSaysHowEachBoxWasSearched() {
        String t = title("myr", "contains", null, null);
        assertTrue(t, t.contains(" contains "));
        assertTrue(title("pheidole", "equals", null, null), title("pheidole", "equals", null, null).contains(" is "));
        assertTrue(title("phei", "begins", null, null).contains(" begins with "));
        assertTrue(title("phei", "notEquals", null, null).contains(" is not "));
        String one = title(null, null, "casent0001", "contains");
        assertTrue(one, one.contains("Specimen Code contains "));
        String list = title(null, null, "CASENT4042552 CASENT4042553\nCASENT4042554\tCASENT4042555", "contains");
        assertEquals("Specimen Code is one of 4 codes (CASENT4042552, CASENT4042553, CASENT4042554, ...)", list);
        String none = title(null, null, "casent1,casent2", "notEquals");
        assertEquals("Specimen Code is none of 2 codes (CASENT1, CASENT2)", none);
    }

    /** 2026-12-09 (the ant team in Madagascar): a list of names pasted from a spreadsheet into the taxon name box,
     *  one name per line, genus and species in one cell or in two (a tab between them). Each name of two or three
     *  words is matched through the taxon table (one indexed "in" list): two words are that species only, three
     *  words that subspecies only. A subspecies is found when its own name is in the list (Brian Fisher 2026-12-16:
     *  "if a subspecies was asked for it needs to be in the list"; before, 12-09, a species brought its subspecies). */
    public void testANameListPastedFromASpreadsheet() {
        assertEquals(Arrays.asList("Camponotus hova", "Mystrium rogeri", "Pheidole (Pheidole) longispinosa scabrata"),
            GenericSearch.searchEntries("sp.taxon_name", "Camponotus\thova\r\nMystrium  rogeri\n\nPheidole (Pheidole) longispinosa scabrata\n"));
        String c = GenericSearch.getTaxonNameEqualsString("equals", "Camponotus\thova\nPheidole (Pheidole) longispinosa scabrata\no'x y");
        assertEquals("sp.taxon_name in (select t.taxon_name from taxon t where"
            + " (t.genus = 'Camponotus' and t.species = 'hova' and t.taxarank = 'species')"
            + " or (t.genus = 'Pheidole' and t.species = 'longispinosa' and t.subspecies = 'scabrata' and t.taxarank = 'subspecies')"
            + " or (t.genus = 'o''x' and t.species = 'y' and t.taxarank = 'species'))", c);
        // a one-word entry in the list keeps its meaning (the genus-less epithet), next to the exact names
        String mixed = GenericSearch.getTaxonNameEqualsString("equals", "Camponotus hova\nrufa");
        assertTrue(mixed, mixed.startsWith("(sp.taxon_name in (select t.taxon_name from taxon t where (t.genus = 'Camponotus' and t.species = 'hova' and t.taxarank = 'species'))"
            + " or (sp.taxon_name = 'rufa' or "));
        // one name alone, and "not equals", are searched as before
        assertTrue(GenericSearch.getTaxonNameEqualsString("equals", "formica rufa").startsWith("(sp.taxon_name = 'formica rufa' or "));
        assertTrue(GenericSearch.getTaxonNameEqualsString("notEquals", "formica rufa\nformica fusca").startsWith("not (sp.taxon_name = 'formica rufa' or "));
    }

    public void testTitleOfANameList() {
        org.calacademy.antweb.search.SearchParameters p = new org.calacademy.antweb.search.SearchParameters();
        p.setName("Camponotus\thova\nMystrium rogeri\nMystrium mysticum\nMystrium voeltzkowi");
        p.setSearchType("equals");
        assertEquals("4 names: Camponotus hova, Mystrium rogeri, Mystrium mysticum, ...",
            new org.calacademy.antweb.search.AdvancedSearchAction().getSearchTitle(p));
        p.setCollectionCode("BLF001\nBLF002");
        p.setCollectionCodeSearchType("contains");
        assertTrue(new org.calacademy.antweb.search.AdvancedSearchAction().getSearchTitle(p).endsWith("Collection Code is one of 2 codes (BLF001, BLF002)"));
    }

    /** 2026-12-09: the results say which names or codes of a pasted list found nothing in this search. */
    public void testEntriesOfAListThatFoundNothing() {
        java.util.Set<String> found = org.calacademy.antweb.search.SearchListCheck.nameKeys(Arrays.asList(
            new String[] {"camponotus", "hova", null}, new String[] {"Pheidole", "longispinosa", "scabrata"}));
        // 2026-12-16: a subspecies' specimens do not make its species "found" (a species name is that species only)
        assertEquals(Arrays.asList("Mystrium rogeri", "Pheidole (Pheidole) longispinosa", "Pheidole longispinosa zz"),
            org.calacademy.antweb.search.SearchListCheck.namesNotFound(
                Arrays.asList("Camponotus Hova", "Mystrium rogeri", "Pheidole (Pheidole) longispinosa", "pheidole longispinosa scabrata",
                    "Pheidole longispinosa zz", "rufa"), found));
        assertEquals(Arrays.asList("BLF002"), org.calacademy.antweb.search.SearchListCheck.codesNotFound(
            Arrays.asList("blf001", "BLF002", "Blf003"), new java.util.HashSet<>(Arrays.asList("BLF001", "blf003"))));
        assertEquals("2 of 40 names found no specimens in this search: Mystrium rogeri, A &lt;b",
            org.calacademy.antweb.search.SearchListCheck.message("names", 40, Arrays.asList("Mystrium rogeri", "A <b")));
        assertEquals("1 of 3 collection codes found no specimens in this search: BLF002",
            org.calacademy.antweb.search.SearchListCheck.message("collection codes", 3, Arrays.asList("BLF002")));
        assertNull(org.calacademy.antweb.search.SearchListCheck.message("names", 3, Arrays.asList()));
        java.util.List<String> many = new java.util.ArrayList<>();
        for (int i = 0; i < 150; i++) many.add("c" + i);
        assertTrue(org.calacademy.antweb.search.SearchListCheck.message("specimen codes", 200, many).endsWith(", c99 and 50 more"));
    }

    /** 2026-12-10 (review of #456): names pasted from a spreadsheet often carry their author and year
     *  ("Mystrium rogeri Forel, 1899"). The author is not a subspecies and the year is not a name. */
    public void testNamesPastedWithTheirAuthors() {
        assertEquals(Arrays.asList("Mystrium", "rogeri"), Arrays.asList(GenericSearch.nameWords("Mystrium rogeri Forel")));
        assertEquals(Arrays.asList("Camponotus", "hova", "radamae"), Arrays.asList(GenericSearch.nameWords("Camponotus hova radamae Forel")));
        assertEquals(Arrays.asList("Camponotus", "hova"), Arrays.asList(GenericSearch.nameWords("Camponotus (Myrmosericus) hova Forel & Emery 1891")));
        assertEquals(Arrays.asList("Pheidole", "JTL202"), Arrays.asList(GenericSearch.nameWords("Pheidole JTL202")));   // a morphospecies code is the species
        assertEquals(Arrays.asList("Pheidole", "mg001"), Arrays.asList(GenericSearch.nameWords("  Pheidole   mg001 ")));
        assertEquals(Arrays.asList("rufa"), Arrays.asList(GenericSearch.nameWords("rufa")));
        assertEquals(Arrays.asList("Mystrium rogeri Forel", "Mystrium mysticum Roger"),
            GenericSearch.searchEntries("sp.taxon_name", "Mystrium rogeri Forel, 1899\nMystrium mysticum Roger, 1862"));
        assertEquals("sp.taxon_name in (select t.taxon_name from taxon t where"
            + " (t.genus = 'Mystrium' and t.species = 'rogeri' and t.taxarank = 'species')"
            + " or (t.genus = 'Mystrium' and t.species = 'mysticum' and t.taxarank = 'species'))",
            GenericSearch.getTaxonNameEqualsString("equals", "Mystrium rogeri Forel, 1899\nMystrium mysticum Roger, 1862"));
        // one name alone keeps its year if someone types one (searched as before)
        assertEquals(Arrays.asList("1899"), GenericSearch.searchEntries("sp.taxon_name", "1899"));
    }

    /** 2026-12-10 (review of #457, and the form's default "Contains"): one name with its author is that species too;
     *  author particles and rank words are not subspecies; a pasted list is a list of names whatever the search type. */
    public void testOneNameWithItsAuthorAndPastedListsWithContains() {
        assertEquals(Arrays.asList("Camponotus", "hova"), Arrays.asList(GenericSearch.nameWords("Camponotus hova de Andrade")));
        assertEquals(Arrays.asList("Camponotus", "hova"), Arrays.asList(GenericSearch.nameWords("Camponotus hova van der Meer")));
        assertEquals(Arrays.asList("Camponotus", "hova", "radamae"), Arrays.asList(GenericSearch.nameWords("Camponotus hova var. radamae Forel")));
        assertEquals(Arrays.asList("Camponotus", "hova", "radamae"), Arrays.asList(GenericSearch.nameWords("Camponotus hova subsp. radamae")));
        assertEquals(Arrays.asList("Tetramorium", "caespitum"), Arrays.asList(GenericSearch.nameWords("Tetramorium caespitum (Linnaeus")));
        // one name with its author, Equals: the species, through the same path as a list
        assertEquals("sp.taxon_name in (select t.taxon_name from taxon t where"
            + " (t.genus = 'Mystrium' and t.species = 'rogeri' and t.taxarank = 'species'))",
            GenericSearch.getTaxonNameEqualsString("equals", "Mystrium rogeri Forel, 1899"));
        assertEquals("sp.taxon_name in (select t.taxon_name from taxon t where"
            + " (t.genus = 'Tetramorium' and t.species = 'caespitum' and t.taxarank = 'species'))",
            GenericSearch.getTaxonNameEqualsString("equals", "Tetramorium caespitum (Linnaeus, 1758)"));
        // one plain name is searched as before
        assertTrue(GenericSearch.getTaxonNameEqualsString("equals", "formica rufa").startsWith("(sp.taxon_name = 'formica rufa' or "));
        // which values are a list of names (searched as names also with "Contains", the form's default)
        assertTrue(GenericSearch.isNameList("Mystrium rogeri\nMystrium mysticum"));
        assertTrue(GenericSearch.isNameList("Mystrium\trogeri\r\nMystrium\tmysticum"));
        assertTrue(GenericSearch.isNameList("Mystrium rogeri Forel, 1899"));
        assertFalse(GenericSearch.isNameList("formica ruf, formica fus"));   // typed with commas: "Contains" stays a part-of-name search
        assertFalse(GenericSearch.isNameList("Mystrium rogeri"));
        assertFalse(GenericSearch.isNameList("rufa\nfusca"));
        assertFalse(GenericSearch.isNameList("(\"a\", \"b\")"));
        assertFalse(GenericSearch.isNameList(null));
    }

    /** 2026-12-10 (review of #458): in a pasted list searched with "Contains", a one-word entry (a genus) keeps
     *  its meaning, part of a name; a rank word at the end is not a subspecies; the title of one name with its
     *  author does not say "contains". */
    public void testAMixedPastedListWithContains() {
        assertEquals("(sp.taxon_name in (select t.taxon_name from taxon t where"
            + " (t.genus = 'Camponotus' and t.species = 'hova' and t.taxarank = 'species'))"
            + " or sp.taxon_name like '%Pheidole%' or sp.taxon_name like '%50\\\\%\\\\_x%')",
            GenericSearch.getTaxonNameEqualsString("contains", "Camponotus hova\nPheidole\n50%_x"));
        // with Equals the one-word entry is the whole name or its last word, as before
        assertTrue(GenericSearch.getTaxonNameEqualsString("equals", "Camponotus hova\nrufa").contains(" or (sp.taxon_name = 'rufa' or "));
        assertEquals(Arrays.asList("Camponotus", "hova"), Arrays.asList(GenericSearch.nameWords("Camponotus hova var.")));
        assertEquals(Arrays.asList("Camponotus", "hova"), Arrays.asList(GenericSearch.nameWords("Camponotus hova subsp")));
        org.calacademy.antweb.search.SearchParameters p = new org.calacademy.antweb.search.SearchParameters();
        p.setName("Mystrium rogeri Forel, 1899");
        p.setSearchType("contains");
        String title = new org.calacademy.antweb.search.AdvancedSearchAction().getSearchTitle(p);
        assertFalse(title, title.toLowerCase().contains("contains"));
        assertFalse(title, title.contains("1899"));
        assertTrue(title, title.toLowerCase().contains("mystrium rogeri"));
        // "not equals" is searched as typed: its title must not say "is" (review of #459)
        p.setSearchType("notEquals");
        String not = new org.calacademy.antweb.search.AdvancedSearchAction().getSearchTitle(p);
        assertTrue(not, not.toLowerCase().contains("not"));
    }

    /** 2026-12-14 (review of #459): a pasted list searched with "Contains" that has one-word entries (a genus
     *  alone) is not titled "is one of": those entries are searched as part of a name. */
    public void testTitleOfAMixedListWithContains() {
        org.calacademy.antweb.search.SearchParameters p = new org.calacademy.antweb.search.SearchParameters();
        p.setName("Mystrium rogeri\nStigmatomma");
        p.setSearchType("contains");
        assertEquals("2 names (is or contains): Mystrium rogeri, Stigmatomma",
            new org.calacademy.antweb.search.AdvancedSearchAction().getSearchTitle(p));
        // every entry a name of two or three words: each is that name
        p.setName("Mystrium rogeri\nMystrium mysticum");
        // and the line says so, since the form said "Contains" (final review, 24 Dec 2026: the classic form with
        // Contains and two pasted names found those two species only, and "2 names: ..." did not say why)
        assertEquals("2 names (whole names): Mystrium rogeri, Mystrium mysticum",
            new org.calacademy.antweb.search.AdvancedSearchAction().getSearchTitle(p));
        // with Equals a one-word entry is a whole name or its last word: "is one of" stays
        p.setName("Mystrium rogeri\nStigmatomma");
        p.setSearchType("equals");
        assertEquals("2 names: Mystrium rogeri, Stigmatomma",
            new org.calacademy.antweb.search.AdvancedSearchAction().getSearchTitle(p));
    }
    /** 2026-12-21 (review of #508, B2): in a pasted list a line of one word is a genus (all its specimens); it was
     *  dropped silently. The banner and the summary count the names the same way: blank lines and a name given
     *  twice are not counted, the author and year after a name are ignored, and every name that found nothing is
     *  listed, a genus too. */
    public void testAGenusLineInAPastedListAndOneCountOfNames() {
        String pasted = "Mystrium rogeri Forel, 1899\nmystrium mysticm\nCamponotus\nMystrium stadelmanni\n\nMystrium rogeri";
        assertEquals(Arrays.asList("Mystrium rogeri Forel", "mystrium mysticm", "Camponotus", "Mystrium stadelmanni"),
            GenericSearch.searchEntries("sp.taxon_name", pasted));
        String where = GenericSearch.getTaxonNameEqualsString("equals", pasted);
        assertTrue(where, where.contains("or sp.genus = 'Camponotus')"));
        assertEquals(1, where.split("t.species = 'rogeri'", -1).length - 1);
        org.calacademy.antweb.search.SearchParameters p = new org.calacademy.antweb.search.SearchParameters();
        p.setName(pasted);
        p.setSearchType("equals");
        assertEquals("4 names: Mystrium rogeri Forel, mystrium mysticm, Camponotus, ...",
            new org.calacademy.antweb.search.AdvancedSearchAction().getSearchTitle(p));
        // the specimens found: Mystrium rogeri and two Camponotus
        java.util.List<String[]> rows = Arrays.asList(new String[] {"mystrium", "rogeri", null},
            new String[] {"camponotus", "hova", null}, new String[] {"camponotus", "hova", "radamae"});
        java.util.List<String> entries = GenericSearch.searchEntries("sp.taxon_name", pasted);
        java.util.List<String> missing = org.calacademy.antweb.search.SearchListCheck.namesNotFound(entries, rows, false);
        assertEquals(Arrays.asList("mystrium mysticm", "Mystrium stadelmanni"), missing);
        assertEquals("2 of 4 names found no specimens in this search: mystrium mysticm, Mystrium stadelmanni",
            org.calacademy.antweb.search.SearchListCheck.message("names", entries.size(), missing));
        // a genus without specimens in the search is listed too; an epithet alone is found by its species
        assertEquals(Arrays.asList("Stigmatomma"), org.calacademy.antweb.search.SearchListCheck.namesNotFound(
            Arrays.asList("Stigmatomma", "hova", "Mystrium rogeri"), rows, false));
        // with Contains a one-word entry is part of a name
        assertEquals(Arrays.asList("zzz"), org.calacademy.antweb.search.SearchListCheck.namesNotFound(
            Arrays.asList("ampono", "zzz", "Mystrium rogeri"), rows, true));
    }

    /** 2026-12-21 (review of #508, C4): after "Search anyway" the results say which entered places matched nothing
     *  (the search silently used the rest). Rows: country, island country, adm1, adm2 of the specimens found. */
    public void testPlacesOfTheBoxThatFoundNothing() {
        java.util.List<String[]> rows = Arrays.asList(new String[] {"Comoros", null, "Anjouan", null},
            new String[] {"France", "R\u00E9union", "Saint-Paul", null}, new String[] {"United States", null, "Georgia", "Clarke"});
        assertEquals(Arrays.asList("Madagasgar", "country:Georgia", "adm1:Georgia (Mexico)"),
            org.calacademy.antweb.search.SearchListCheck.placesNotFound(
                Arrays.asList("comoros", "Madagasgar", "Reunion", "clarke", "country:Georgia", "adm1:Georgia (United States)", "adm1:Georgia (Mexico)", "adm2:Clarke"), rows));
        // a former province is found by one of its regions
        assertTrue(org.calacademy.antweb.search.SearchListCheck.placesNotFound(Arrays.asList("Antsiranana"),
            Arrays.asList(new String[][] {{"Madagascar", null, "Diana", null}})).isEmpty());
        assertEquals("1 of 2 places found no specimens in this search: Madagasgar",
            org.calacademy.antweb.search.SearchListCheck.message("places", 2, Arrays.asList("Madagasgar")));
    }
}
