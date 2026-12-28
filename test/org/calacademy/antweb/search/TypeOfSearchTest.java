package test.org.calacademy.antweb.search;

import java.util.Arrays;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import junit.framework.TestCase;

import org.calacademy.antweb.search.AdvancedSearch;
import org.calacademy.antweb.search.TypeOf;

/**
 * The type search (Brian Fisher, 2026-12-21: "every protonym has a type; a type search must let the user give the
 * protonym and the type status; not every protonym is a current valid name"). The field "Type of (protonym)"
 * (typeOf=) finds the type specimens of a name as first described, whatever name they carry today; a type search
 * (typeOf, a Type status, or Type specimens only) never filters by the status of the name. No database.
 */
public class TypeOfSearchTest extends TestCase {

    private static AdvancedSearch search(String statusSet) {
        AdvancedSearch s = new AdvancedSearch();
        s.setFamily("Formicidae");
        s.setFamilySearchType("equals");
        s.setGenus("Cataulacus");
        s.setGenusSearchType("equals");
        s.setStatusSet(statusSet);
        return s;
    }

    public void testAnOrdinarySearchKeepsItsStatusFilter() throws Exception {
        String w = search("all").getPagedWhere();
        assertTrue(w, w.contains("sp.status in ('valid'"));
        assertFalse(TypeOf.isTypeSearch(null, null, null));
        assertFalse(TypeOf.isTypeSearch("off", " ", ""));
    }

    public void testATypeSearchHasNoStatusFilter() throws Exception {
        AdvancedSearch only = search("all");
        only.setTypes("on");
        String w = only.getPagedWhere();
        assertFalse(w, w.contains("sp.status"));
        assertTrue(w, w.contains(org.calacademy.antweb.TypeStatus.designationSql("sp")));   // any type designation (TypeStatus A, B, C)

        AdvancedSearch status = search("valid");
        status.setTypeDesignation("holotype");
        w = status.getPagedWhere();
        assertFalse(w, w.contains("sp.status"));
        assertTrue(w, w.contains("sp.type_status like '%holotype%'"));

        AdvancedSearch typeOf = search("all");
        typeOf.setTypeOf("Cataulacus regularis");
        w = typeOf.getPagedWhere();
        assertFalse(w, w.contains("sp.status"));
        assertTrue(w, w.contains(TypeOf.condition("Cataulacus regularis")));

        assertTrue(TypeOf.isTypeSearch("on", null, null));
        assertTrue(TypeOf.isTypeSearch(null, "holotype", null));
        assertTrue(TypeOf.isTypeSearch(null, null, "Cataulacus regularis"));
    }

    /** The search must not ask for more criteria because the status filter is left out, nor for fewer. */
    public void testATypeSearchNeedsAsManyCriteriaAsBefore() throws Exception {
        AdvancedSearch s = new AdvancedSearch();
        s.setFamily("Formicidae");
        s.setFamilySearchType("equals");
        s.setStatusSet("all");
        s.setTypeDesignation("holotype");
        s.getPagedWhere();   // family, status and a type status were enough before; still are
        AdvancedSearch onlyTypes = new AdvancedSearch();
        onlyTypes.setFamily("Formicidae");
        onlyTypes.setFamilySearchType("equals");
        onlyTypes.setStatusSet("all");
        onlyTypes.setTypes("on");
        try {
            onlyTypes.getPagedWhere();
            fail("Type specimens only, with nothing else, was refused before and still is");
        } catch (org.calacademy.antweb.search.SearchException expected) { }
    }

    /** The field's entries are cleaned as AntCat cleans a protonym (CleanName): no subgenus, no var. or subsp., no author. */
    public void testTheNamesOfTheFieldAreCleaned() {
        assertEquals(Arrays.asList("Cataulacus regularis"), TypeOf.names(" cataulacus  REGULARIS "));
        assertEquals(Arrays.asList("Cataulacus regularis"), TypeOf.names("Cataulacus regularis Forel, 1892"));
        assertEquals(Arrays.asList("Camponotus hova"), TypeOf.names("Camponotus (Myrmosericus) hova"));
        assertEquals(Arrays.asList("Camponotus maculatus foo"), TypeOf.names("Camponotus (Myrmoturba) maculatus var. foo Forel, 1892"));
        assertEquals(Arrays.asList("Formica fusca flavus alba"), TypeOf.names("Formica fusca Var. flavus st. alba de Andrade"));
        assertEquals(Arrays.asList("Camponotus maculatus hova", "Mystrium rogeri"), TypeOf.names("Camponotus maculatus hova\nMystrium rogeri\ncamponotus maculatus subsp. hova"));
        assertEquals(Arrays.asList("cataulacus"), TypeOf.names(" cataulacus "));
        assertTrue(TypeOf.names(null).isEmpty());
        assertTrue(TypeOf.names(" , ").isEmpty());
    }

    /** The cleaned protonym a type status names: the author and year are not part of it. */
    public void testTheCleanedProtonymOfATypeStatus() {
        assertEquals("Cataulacus regularis", TypeOf.stated("Syntype of Cataulacus regularis Forel, 1892"));
        assertEquals("Camponotus maculatus foo", TypeOf.stated("Syntype of Camponotus (Myrmoturba) maculatus var. foo Forel, 1892"));
        assertEquals("Camponotus maculatus foo", TypeOf.stated("HOLOTYPE OF Camponotus maculatus subsp. foo: worker"));
        assertEquals("Formica fusca flavus alba", TypeOf.stated("paratype of Formica fusca Var. flavus st. alba (Forel, 1900)"));
        assertEquals("Camponotus hova", TypeOf.stated("Lectotype of Camponotus hova de Andrade, 2003"));
        assertEquals("Cataulacus regularis", TypeOf.stated("Holotype of Cataulacus regularis var. Forel"));
        assertNull(TypeOf.stated("holotype"));
        assertNull(TypeOf.stated("Holotype of Cataulacus"));
        assertNull(TypeOf.stated("SYNTYPE OF CATAULACUS REGULARIS"));
        assertNull(TypeOf.stated(null));
    }

    public void testTheConditionOfOneName() {
        String c = TypeOf.condition("Cataulacus regularis");
        // only specimens with a type status
        assertTrue(c, c.startsWith("(" + org.calacademy.antweb.TypeStatus.designationSql("sp") + " and ("));
        // (1) the type status names the protonym
        assertTrue(c, c.contains("(regexp_like(sp.type_status, '" + TypeOf.statedPattern(new String[] {"cataulacus", "regularis"}) + "', 'c')"));
        // (2) only when the type status names no protonym at all: carried, uploaded under, or its current valid name
        assertTrue(c, c.contains("not regexp_like(sp.type_status, '" + TypeOf.NAMES_A_PROTONYM + "', 'c') and ("));
        assertTrue(c, c.contains("(sp.genus = 'cataulacus' and sp.species = 'regularis' and (sp.subspecies is null or sp.subspecies = ''))"));
        assertTrue(c, c.contains("sp.original_taxon_name like '%inaecataulacus regularis'"));
        assertTrue(c, c.contains("sp.original_taxon_name like '%)cataulacus regularis'"));
        assertTrue(c, c.contains("sp.taxon_name in (select t.current_valid_name from taxon t where t.genus = 'cataulacus' and t.species = 'regularis'"
            + " and (t.subspecies is null or t.subspecies = '') and t.current_valid_name is not null and t.current_valid_name != '')"));
        // nothing in the condition needs escaping in a MySQL string: no quote, no backslash
        String patterns = TypeOf.statedPattern(new String[] {"cataulacus", "regularis"}) + TypeOf.NAMES_A_PROTONYM;
        assertFalse(patterns.contains("'") || patterns.contains("\\"));
        assertNull(TypeOf.condition(null));
        assertNull(TypeOf.condition("  "));
    }

    public void testASubspeciesAndAList() {
        String c = TypeOf.condition("Camponotus maculatus var. hova\nMystrium rogeri");
        assertTrue(c, c.contains(TypeOf.statedPattern(new String[] {"camponotus", "maculatus", "hova"})));
        assertTrue(c, c.contains("sp.genus = 'camponotus' and sp.species = 'maculatus' and sp.subspecies = 'hova'"));
        assertTrue(c, c.contains("sp.original_taxon_name like '%inaecamponotus maculatus hova'"));
        assertTrue(c, c.contains("t.subspecies = 'hova'"));
        assertTrue(c, c.contains(TypeOf.statedPattern(new String[] {"mystrium", "rogeri"})));
    }

    /** One word (a genus) or anything that is not a name: the type status is searched for " of <text>", nothing else. */
    public void testWhatIsNotANameIsSearchedInTheTypeStatusOnly() {
        String c = TypeOf.condition("Cataulacus");
        assertEquals("(" + org.calacademy.antweb.TypeStatus.designationSql("sp") + " and ((sp.type_status like '% of Cataulacus%' or sp.type_status like 'type status requires review: Cataulacus%'"
            + " or sp.type_status like 'original type series (role unresolved): Cataulacus%')))", c);   // any type designation (TypeStatus A, B, C)
        c = TypeOf.condition("x' or 1=1 -- \\ 100%_");
        assertTrue(c, c.contains("like '% of x'' or 1=1 -- \\\\\\\\ 100\\\\%\\\\_%'"));
        // no pattern search of what was typed; the one regexp_like is the rule of a type status itself (TypeStatus)
        assertFalse(c, c.replace(org.calacademy.antweb.TypeStatus.designationSql("sp"), "").contains("regexp_like"));
    }

    /** Cleaned is compared with cleaned: the condition's pattern accepts a type status exactly when the cleaned
     *  protonym it names (TypeOf.stated, what the row shows) is the cleaned name searched. */
    public void testTheConditionComparesCleanedToCleaned() {
        String[] statuses = {
            "Syntype of Cataulacus regularis Forel, 1892", "syntype of Cataulacus regularis", "Holotype of Cataulacus regularis: worker",
            "Paratype of Cataulacus regularis var. minor Forel", "Syntype of Cataulacus regularisi Forel", "Syntype of Cataulacus regularis minor Forel",
            "Holotype of Hypocataulacus regularis Forel", "holotype", "Type of cataulacus regularis Forel", "HOLOTYPE OF Cataulacus regularis Forel",
            "Type Of Cataulacus regularis minor", "SYNTYPE OF CATAULACUS REGULARIS", "HOLOTYPE", "Lectotype of Cataulacus (Otomyrmex) regularis",
            "Syntype of Cataulacus (Otomyrmex) regularis Var. minor Forel, 1892", "Syntype of Cataulacus regularis subsp. minor st. alba Forel",
            "Holotype of Cataulacus regularis de Andrade", "Holotype of Cataulacus regularis var. Forel", "Holotype of Cataulacus regularis-minor Forel",
            "Syntype of Cataulacus regularis minor, Forel", "Holotype of Cataulacus  regularis", "Holotype of Cataulacus regularis var.minor",
            "Paratype of Cataulacus regularis (Forel, 1892)", "Holotype of Cataulacus regularis r. minor v. alba m. b Forel"};
        String[] expected = {
            "Cataulacus regularis", "Cataulacus regularis", "Cataulacus regularis",
            "Cataulacus regularis minor", "Cataulacus regularisi", "Cataulacus regularis minor",
            "Hypocataulacus regularis", null, "Cataulacus regularis", "Cataulacus regularis",
            "Cataulacus regularis minor", null, null, "Cataulacus regularis",
            "Cataulacus regularis minor", "Cataulacus regularis minor alba",
            "Cataulacus regularis", "Cataulacus regularis", "Cataulacus regularis-minor",
            "Cataulacus regularis minor", null, "Cataulacus regularis var",
            "Cataulacus regularis", "Cataulacus regularis minor alba b"};
        Pattern some = Pattern.compile(TypeOf.NAMES_A_PROTONYM);
        for (int i = 0; i < statuses.length; i++) {
            assertEquals(statuses[i], expected[i], TypeOf.stated(statuses[i]));
            assertEquals(statuses[i], expected[i] != null, some.matcher(statuses[i]).find());
        }
        for (String name : new String[] {"Cataulacus regularis", "Cataulacus regularis minor", "Cataulacus regularis minor alba", "Cataulacus regularis-minor"}) {
            Pattern stated = Pattern.compile(TypeOf.statedPattern(name.toLowerCase().split(" ")));
            for (int i = 0; i < statuses.length; i++) {
                assertEquals(name + " / " + statuses[i], name.equals(expected[i]), stated.matcher(statuses[i]).find());
            }
        }
        // typed with var. finds the plain one, and the reverse
        String typedWithVar = TypeOf.condition("Camponotus (Myrmoturba) maculatus var. foo");
        assertEquals(typedWithVar, TypeOf.condition("camponotus maculatus foo"));
        Matcher m = Pattern.compile("regexp_like\\(sp.type_status, '([^']+)', 'c'\\)").matcher(typedWithVar);
        assertTrue(m.find());
        Pattern foo = Pattern.compile(m.group(1));
        assertTrue(foo.matcher("Syntype of Camponotus maculatus foo Forel").find());
        assertTrue(foo.matcher("Syntype of Camponotus (Myrmoturba) maculatus var. foo Forel, 1892").find());
        assertFalse(foo.matcher("Syntype of Camponotus maculatus Forel").find());
    }

    public void testTheProtonymShown() {
        assertEquals("Cataulacus regularis", TypeOf.protonym("Syntype of Cataulacus regularis Forel, 1892", "Ponera coarctata"));
        assertEquals("Cataulacus regularis", TypeOf.protonym("Syntype of Cataulacus regularis Forel, 1892", null));
        // the type status names none and the search asked for one name: the row came by the fallback, and says so
        assertEquals("Ponera coarctata (not stated in type status)", TypeOf.protonym("holotype", "ponera coarctata"));
        assertEquals("(not stated in type status)", TypeOf.protonym("holotype", "Ponera coarctata\nPonera testacea"));
        assertEquals("Camponotus maculatus foo", TypeOf.protonym("Syntype of Camponotus (Myrmoturba) maculatus var. foo Forel, 1892", null));
        assertEquals("", TypeOf.protonym("holotype", null));
        assertEquals("", TypeOf.protonym("", "Ponera coarctata"));
        assertEquals("", TypeOf.protonym(null, null));
    }

    /** Several names were asked: a row found by the name it carries says which one; a row found by the name it was
     *  uploaded under or by a current valid name (not in the row) has the mark alone. */
    public void testAFallbackRowOfSeveralNamesSaysWhichNameItCarries() {
        String asked = "Ponera coarctata\nPonera testacea\nCamponotus maculatus hova";
        assertEquals("Ponera testacea (not stated in type status)", TypeOf.protonym("holotype", asked, "ponerinaeponera testacea"));
        assertEquals("Camponotus maculatus hova (not stated in type status)", TypeOf.protonym("PARATYPE", asked, "formicinaecamponotus maculatus hova"));
        assertEquals("(not stated in type status)", TypeOf.protonym("holotype", asked, "ponerinaehypoponera punctatissima"));
        assertEquals("(not stated in type status)", TypeOf.protonym("holotype", asked, null));
        assertEquals("Ponera coarctata (not stated in type status)", TypeOf.protonym("holotype", "Ponera coarctata", "ponerinaehypoponera x"));
        assertEquals("Formica coarctata", TypeOf.protonym("SYNTYPE OF Formica coarctata Latreille", asked, "ponerinaeponera coarctata"));
    }

    public void testTheCurrentValidNameShown() {
        java.util.Map<String, String[]> taxa = new java.util.HashMap<>();   // name -> {status, current valid name}
        taxa.put("ponerinaeponera coarctata", new String[] {"valid", null});
        taxa.put("ponerinaeponera contracta", new String[] {"synonym", "ponerinaeponera coarctata"});
        taxa.put("ponerinaeponera lost", new String[] {"synonym", "ponerinaeponera gone"});
        taxa.put("ponerinaeponera junior", new String[] {"homonym", null});
        taxa.put("ponerinaeponera chain", new String[] {"synonym", "ponerinaeponera contracta"});
        TypeOf.Names names = name -> taxa.get(name);
        assertEquals("ponerinaeponera coarctata", TypeOf.currentValidName("ponerinaeponera coarctata", "valid", names));
        assertEquals("ponerinaeponera coarctata", TypeOf.currentValidName("ponerinaeponera contracta", "synonym", names));
        assertNull("a current valid name AntWeb does not have is not shown", TypeOf.currentValidName("ponerinaeponera lost", "synonym", names));
        assertNull(TypeOf.currentValidName("ponerinaeponera junior", "homonym", names));
        assertNull("a name that is not valid itself is not shown as valid", TypeOf.currentValidName("ponerinaeponera chain", "synonym", names));
        assertNull(TypeOf.currentValidName("ponerinaeponera jtl001", "morphotaxon", names));
        assertNull(TypeOf.currentValidName(null, null, names));
    }

    /** A name typed as a later combination also finds the types of the name as first described (D-707): the type status
     *  says "Syntype of Iridomyrmex itoi Forel, 1900", the visitor knows Ochetellus itoi. */
    public void testALaterCombinationFindsTheTypesOfTheNameAsFirstDescribed() {
        java.util.function.Function<String, String> before = TypeOf.original;
        TypeOf.original = name -> "ochetellus itoi".equals(name) ? "iridomyrmex itoi" : "iridomyrmex itoi".equals(name) ? "iridomyrmex itoi" : null;
        try {
            assertEquals("Iridomyrmex itoi", TypeOf.describedAs("Ochetellus itoi"));
            assertNull(TypeOf.describedAs("Iridomyrmex itoi"));
            assertNull(TypeOf.describedAs("Mystrium rogeri"));
            assertNull(TypeOf.describedAs("Ochetellus"));
            String sql = TypeOf.condition("Ochetellus itoi");
            assertTrue(sql, sql.contains(TypeOf.statedPattern(new String[] {"ochetellus", "itoi"})) && sql.contains(TypeOf.statedPattern(new String[] {"iridomyrmex", "itoi"})));
            int depth = 0;
            for (char c : sql.replaceAll("'[^']*'", "").toCharArray()) { if (c == '(') depth++; if (c == ')') depth--; assertTrue(depth >= 0); }
            assertEquals("the brackets are balanced", 0, depth);
            assertEquals("Type of Ochetellus itoi (described as Iridomyrmex itoi)", TypeOf.line("Ochetellus itoi"));
            assertEquals("Type of Mystrium rogeri", TypeOf.line("Mystrium rogeri"));
            // the page of a type search that finds nothing (D-710)
            java.util.function.Function<String, String> antcat = n -> n.startsWith("Ochetellus") ? "https://www.antcat.org/catalog/442368" : null;
            int[] nothing = {0, 0, 0};
            String none = org.calacademy.antweb.search.TypesNote.html("Ochetellus itoi", nothing, "s?a", "e?a", antcat);
            assertTrue(none, none.contains(">AntWeb has no type specimens recorded for this name.</p>"));
            assertTrue(none, none.contains(">Originally described as <i>Iridomyrmex itoi</i>.</p>") && !none.contains("Ochetellus itoi"));
            assertTrue(none, none.contains("href=\"https://www.antcat.org/catalog/442368\">View type material and depository information in AntCat</a></p>"));
            String filtered = org.calacademy.antweb.search.TypesNote.html("Ochetellus itoi", new int[] {3, 0, 2}, "/advancedSearch.do?typeOf=a&output=list", "e?a", antcat);
            assertTrue(filtered, filtered.contains(">No type specimens match your current filters.</p>") && !filtered.contains("AntCat")
                && filtered.contains("href=\"/advancedSearch.do?typeOf=a&amp;output=list&amp;redFlagOption=exclude\">Show all 3 type specimens</a></p>"));
            assertTrue(org.calacademy.antweb.search.TypesNote.html("Ochetellus itoi", new int[] {1, 0, 0}, "s?a", "e?a", antcat).contains(">Show the type specimen</a>"));
            assertTrue(org.calacademy.antweb.search.TypesNote.html("Ochetellus itoi", new int[] {3, 1, 0}, "s?a", "e?a", antcat).contains(">Show all 3 type specimens and 1 record whose type status requires review</a>"));
            // records requiring review and red-flagged ones are not counted as type specimens, and stay within reach
            String review = org.calacademy.antweb.search.TypesNote.html("Ochetellus itoi", new int[] {0, 2, 1}, "s?a", "e?a", antcat);
            assertTrue(review, review.contains("No confirmed type specimens are recorded for this name.") && review.contains(">Show 2 records whose type status requires review</a>"));
            String flagged = org.calacademy.antweb.search.TypesNote.html("Ochetellus itoi", new int[] {0, 0, 2}, "s?a", "e?a", antcat);
            assertTrue(flagged, flagged.contains("No unflagged type specimens are recorded for this name.") && flagged.contains("href=\"s?a&amp;redFlagOption=only\">Show 2 red-flagged type records</a>"));
            String two = org.calacademy.antweb.search.TypesNote.html("Ochetellus itoi, Xx yy", nothing, "s?a", "e?a", antcat);
            assertTrue(two, two.contains("for these names.") && two.contains("<i>Ochetellus itoi</i>, originally described as <i>Iridomyrmex itoi</i>:<br>") && !two.contains("yy"));
            String unknown = org.calacademy.antweb.search.TypesNote.html("Xx yy", nothing, "s?a", "/filters.do?typeOf=Xx+yy", antcat);
            assertTrue(unknown, unknown.contains(">AntWeb does not recognize this name.</p>") && unknown.contains("Check the spelling or <a id=\"types_edit\"")
                && unknown.contains("href=\"/filters.do?typeOf=Xx+yy\">edit your search</a>."));
            assertTrue(org.calacademy.antweb.search.TypesNote.html("Ochetellus itoi", null, "s?a", "e?a", antcat).contains("No matching type specimens found."));
            assertEquals("", org.calacademy.antweb.search.TypesNote.html(null, nothing, "s?a", "e?a", antcat));
            assertEquals("Type of <i>Ochetellus itoi</i> (described as <i>Iridomyrmex itoi</i>)", TypeOf.lineHtml("Ochetellus itoi"));
            assertEquals("Type of 2 names: <i>Aa bb</i>, <i>Cc dd</i>", TypeOf.lineHtml("Aa bb, Cc dd"));
            assertEquals("searchMethod=advancedSearch&advanced=true&typeOf=Ochetellus+itoi&output=viewImages", org.calacademy.antweb.search.TypesNote.allTypesQuery(
                "searchMethod=advancedSearch&advanced=true&typeOf=Ochetellus+itoi&country=Peru&museumCode=CASC&imagesOnly=on&redFlagOption=exclude&output=viewImages&page=2"));
        } finally {
            TypeOf.original = before;
        }
    }

    /** A historical type label names its taxon after the label's words (2026-12-26): the cleaned protonym, in Java and in
     *  the MySQL pattern; with category D the condition looks among those labels, else among the designations. */
    public void testTheNameOfAHistoricalTypeLabel() {
        String review = "historical type label (requires review): \u201CTypus\u201D, \u201Ctype of Aa bb\u201D of Crematogaster (Decacrema) captiosa Forel, 1911";
        assertEquals("Crematogaster captiosa", TypeOf.stated(review));
        assertEquals("Strumigenys horvathi", TypeOf.stated("historical type label (not type material): \u201CCotypus\u201D of Strumigenys horvathi Emery, 1897"));
        assertNull(TypeOf.stated("historical type label (requires review): \u201CTypus\u201D"));
        assertTrue(java.util.regex.Pattern.compile(TypeOf.statedPattern(new String[] {"crematogaster", "captiosa"})).matcher(review).find());
        assertTrue(java.util.regex.Pattern.compile(TypeOf.NAMES_A_PROTONYM).matcher(review).find());
        assertTrue(TypeOf.condition("Aa bb", "D").startsWith("(" + org.calacademy.antweb.TypeStatus.categorySql("sp", "D")));
        assertEquals(TypeOf.condition("Aa bb"), TypeOf.condition("Aa bb", "C"));
        assertTrue(TypeOf.condition("Aa bb").startsWith("(" + org.calacademy.antweb.TypeStatus.designationSql("sp")));
    }

    /** The two statements of 2026-12-27 (D-717) name the taxon after a colon: read in Java and by the MySQL pattern. */
    public void testTheNameOfTheTwoStatements() {
        for (String v : new String[] {"type status requires review: Aphaenogaster belti", "original type series (role unresolved): Aphaenogaster belti Forel, 1895"}) {
            assertEquals(v, "Aphaenogaster belti", TypeOf.stated(v));
            assertTrue(v, java.util.regex.Pattern.compile(TypeOf.statedPattern(new String[] {"aphaenogaster", "belti"})).matcher(v).find());
            assertTrue(v, java.util.regex.Pattern.compile(TypeOf.NAMES_A_PROTONYM).matcher(v).find());
            assertFalse(v, java.util.regex.Pattern.compile(TypeOf.statedPattern(new String[] {"aphaenogaster", "bel"})).matcher(v).find());
        }
        String genus = TypeOf.condition("Aphaenogaster");
        assertTrue(genus, genus.contains("like 'type status requires review: Aphaenogaster%'") && genus.contains("like 'original type series (role unresolved): Aphaenogaster%'"));
    }

    public void testTheSearchLine() {
        assertEquals("Type of Cataulacus regularis", TypeOf.line("cataulacus regularis"));
        assertEquals("Type of 2 names: Cataulacus regularis, Mystrium rogeri", TypeOf.line("Cataulacus regularis\nMystrium rogeri"));
        assertEquals("Type of 4 names: Aa bb, Cc dd, Ee ff, ...", TypeOf.line("Aa bb, Cc dd, Ee ff, Gg hh"));
        assertNull(TypeOf.line(""));
    }
}
