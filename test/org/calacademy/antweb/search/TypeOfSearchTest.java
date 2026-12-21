package test.org.calacademy.antweb.search;

import java.util.Arrays;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import junit.framework.TestCase;

import org.calacademy.antweb.search.AdvancedSearch;
import org.calacademy.antweb.search.TypeOf;
import org.calacademy.antweb.util.SpecimenShow;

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
        assertTrue(w, w.contains("sp.type_status != ''"));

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

    public void testTheNamesOfTheField() {
        assertEquals(Arrays.asList("Cataulacus regularis"), TypeOf.names(" cataulacus  REGULARIS "));
        assertEquals(Arrays.asList("Cataulacus regularis"), TypeOf.names("Cataulacus regularis Forel, 1892"));
        assertEquals(Arrays.asList("Camponotus hova"), TypeOf.names("Camponotus (Myrmosericus) hova"));
        assertEquals(Arrays.asList("Camponotus maculatus hova", "Mystrium rogeri"), TypeOf.names("Camponotus maculatus hova\nMystrium rogeri"));
        assertEquals(Arrays.asList("cataulacus"), TypeOf.names(" cataulacus "));
        assertTrue(TypeOf.names(null).isEmpty());
        assertTrue(TypeOf.names(" , ").isEmpty());
    }

    public void testTheConditionOfOneName() {
        String c = TypeOf.condition("Cataulacus regularis");
        // only specimens with a type status
        assertTrue(c, c.startsWith("(sp.type_status is not null and sp.type_status != '' and ("));
        // (1) the type status names the protonym
        assertTrue(c, c.contains("regexp_like(sp.type_status, '(?i:type of )[Cc]ataulacus regularis(?![a-z])(?! [a-z])', 'c')"));
        // (2) only when the type status names no protonym at all: carried, uploaded under, or its current valid name
        assertTrue(c, c.contains("not regexp_like(sp.type_status, '" + TypeOf.NAMES_A_PROTONYM + "', 'c') and ("));
        assertTrue(c, c.contains("(sp.genus = 'cataulacus' and sp.species = 'regularis' and (sp.subspecies is null or sp.subspecies = ''))"));
        assertTrue(c, c.contains("sp.original_taxon_name like '%inaecataulacus regularis'"));
        assertTrue(c, c.contains("sp.original_taxon_name like '%)cataulacus regularis'"));
        assertTrue(c, c.contains("sp.taxon_name in (select t.current_valid_name from taxon t where t.genus = 'cataulacus' and t.species = 'regularis'"
            + " and (t.subspecies is null or t.subspecies = '') and t.current_valid_name is not null and t.current_valid_name != '')"));
        assertNull(TypeOf.condition(null));
        assertNull(TypeOf.condition("  "));
    }

    public void testASubspeciesAndAList() {
        String c = TypeOf.condition("Camponotus maculatus hova\nMystrium rogeri");
        assertTrue(c, c.contains("'(?i:type of )[Cc]amponotus maculatus hova(?![a-z])'"));
        assertTrue(c, c.contains("sp.genus = 'camponotus' and sp.species = 'maculatus' and sp.subspecies = 'hova'"));
        assertTrue(c, c.contains("t.subspecies = 'hova'"));
        assertTrue(c, c.contains("'(?i:type of )[Mm]ystrium rogeri(?![a-z])(?! [a-z])'"));
    }

    /** One word (a genus) or anything that is not a name: the type status is searched for " of <text>", nothing else. */
    public void testWhatIsNotANameIsSearchedInTheTypeStatusOnly() {
        String c = TypeOf.condition("Cataulacus");
        assertEquals("(sp.type_status is not null and sp.type_status != '' and (sp.type_status like '% of Cataulacus%'))", c);
        c = TypeOf.condition("x' or 1=1 -- \\ 100%_");
        assertTrue(c, c.contains("like '% of x'' or 1=1 -- \\\\\\\\ 100\\\\%\\\\_%'"));
        assertFalse(c, c.contains("regexp_like"));
    }

    /** Matching and display agree: the condition's pattern accepts a type status exactly when SpecimenShow.typeName
     *  reads the searched name from it. */
    public void testTheConditionAgreesWithTheNameShown() {
        String[] statuses = {
            "Syntype of Cataulacus regularis Forel, 1892", "syntype of Cataulacus regularis", "Holotype of Cataulacus regularis: worker",
            "Paratype of Cataulacus regularis var. minor Forel", "Syntype of Cataulacus regularisi Forel", "Syntype of Cataulacus regularis minor Forel",
            "Holotype of Hypocataulacus regularis Forel", "holotype", "Type of cataulacus regularis Forel", "HOLOTYPE OF Cataulacus regularis Forel",
            "Type Of Cataulacus regularis minor", "SYNTYPE OF CATAULACUS REGULARIS", "HOLOTYPE", "Lectotype of Cataulacus (Otomyrmex) regularis"};
        for (String name : new String[] {"Cataulacus regularis", "Cataulacus regularis minor"}) {
            String c = TypeOf.condition(name);
            Matcher m = Pattern.compile("regexp_like\\(sp.type_status, '([^']+)', 'c'\\)").matcher(c);
            assertTrue(m.find());
            Pattern stated = Pattern.compile(m.group(1));
            for (String status : statuses) {
                String shown = SpecimenShow.typeName(status);
                assertEquals(name + " / " + status, name.equalsIgnoreCase(shown), stated.matcher(status).find());
                assertEquals(status, shown != null, Pattern.compile(TypeOf.NAMES_A_PROTONYM).matcher(status).find());
            }
        }
    }

    public void testTheProtonymShown() {
        assertEquals("Cataulacus regularis", TypeOf.protonym("Syntype of Cataulacus regularis Forel, 1892", "Ponera coarctata"));
        assertEquals("Cataulacus regularis", TypeOf.protonym("Syntype of Cataulacus regularis Forel, 1892", null));
        // the type status names none and the search asked for one name: the row came by the fallback, and says so
        assertEquals("Ponera coarctata (not stated in type status)", TypeOf.protonym("holotype", "ponera coarctata"));
        assertEquals("(not stated in type status)", TypeOf.protonym("holotype", "Ponera coarctata\nPonera testacea"));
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

    public void testTheSearchLine() {
        assertEquals("Type of Cataulacus regularis", TypeOf.line("cataulacus regularis"));
        assertEquals("Type of one of 2 names (Cataulacus regularis, Mystrium rogeri)", TypeOf.line("Cataulacus regularis\nMystrium rogeri"));
        assertEquals("Type of one of 4 names (Aa bb, Cc dd, Ee ff, ...)", TypeOf.line("Aa bb, Cc dd, Ee ff, Gg hh"));
        assertNull(TypeOf.line(""));
    }
}
