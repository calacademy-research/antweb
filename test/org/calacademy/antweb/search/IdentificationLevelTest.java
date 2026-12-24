package test.org.calacademy.antweb.search;

import junit.framework.TestCase;

import org.calacademy.antweb.search.IdentificationLevel;

import static org.calacademy.antweb.search.IdentificationLevel.*;

/**
 * The general rule of taxonomic counts, site-wide (Brian Fisher, 23 Dec 2026): "a specimen contributes to taxonomic
 * counts up to the finest rank at which it has been identified, and no further. Each distinct taxon is counted once."
 * His table, row by row; "A placeholder such as "(myrmicinae)" in the genus field never counts as a genus."; and
 * names AntCat calls unidentifiable or unrecognized "are not "(indet)" and not species" (item 6).
 */
public class IdentificationLevelTest extends TestCase {

    /** Specimen, Subfamily, Genus, Species: yes or no. */
    private static void row(String what, IdentificationLevel level, boolean subfamily, boolean genus, boolean species) {
        assertTrue(what + ": a specimen", level.countsAsSpecimen());
        assertEquals(what + ": subfamily", subfamily, level.countsAsSubfamily());
        assertEquals(what + ": genus", genus, level.countsAsGenus());
        assertEquals(what + ": species", species, level.countsAsSpecies());
    }

    public void testTheFiveRowsOfTheTable() {
        // Identification        | Specimen | Subfamily | Genus | Species
        // Pheidole megacephala  | yes      | yes       | yes   | yes
        IdentificationLevel named = of("myrmicinae", "pheidole", "megacephala", "valid");
        assertEquals(NAMED_SPECIES, named);
        row("Pheidole megacephala", named, true, true, true);
        // Pheidole mg001        | yes      | yes       | yes   | yes
        IdentificationLevel morpho = of("myrmicinae", "pheidole", "mg001", "morphotaxon");
        assertEquals(MORPHOSPECIES, morpho);
        row("Pheidole mg001", morpho, true, true, true);
        // Pheidole (indet)      | yes      | yes       | yes   | no
        IdentificationLevel genus = of("myrmicinae", "pheidole", "(indet)", "indetermined");
        assertEquals(GENUS, genus);
        row("Pheidole (indet)", genus, true, true, false);
        // Myrmicinae (indet)    | yes      | yes       | no    | no
        IdentificationLevel subfamily = of("myrmicinae", "(myrmicinae)", "(indet)", "indetermined");
        assertEquals(SUBFAMILY, subfamily);
        row("Myrmicinae (indet)", subfamily, true, false, false);
        // Formicidae (indet)    | yes      | no        | no    | no
        IdentificationLevel family = of("(formicidae)", "(formicidae)", "(indet)", "indetermined");
        assertEquals(FAMILY, family);
        row("Formicidae (indet)", family, false, false, false);
    }

    public void testTheOneNameOfUnidentifiedMaterial() {
        assertEquals("Pheidole (indet)", unidentifiedName("myrmicinae", "Pheidole", "(indet)", "indetermined"));
        assertEquals("Myrmicinae (indet)", unidentifiedName("myrmicinae", "(myrmicinae)", "(indet)", "indetermined"));
        assertEquals("Formicidae (indet)", unidentifiedName("(formicidae)", "(formicidae)", "(indet)", "indetermined"));
        assertNull(unidentifiedName("myrmicinae", "pheidole", "megacephala", "valid"));
        assertEquals("genus", GENUS.onlyTo());
        assertEquals("subfamily", SUBFAMILY.onlyTo());
        assertEquals("family", FAMILY.onlyTo());
        assertNull(NAMED_SPECIES.onlyTo());
    }

    public void testAPlaceholderInTheGenusFieldNeverCountsAsAGenus() {
        for (String placeholder : new String[] {"(myrmicinae)", "(formicidae)", "(indet)", "((indet))", "indet", "undet", "Indet", " (Myrmicinae) ", "", null}) {
            assertFalse("genus field " + placeholder, isGenus(placeholder));
            IdentificationLevel level = of("myrmicinae", placeholder, "sp1", "valid");
            assertFalse(placeholder + " is no genus, whatever the epithet and the status", level.countsAsGenus());
            assertFalse(placeholder + ": no species either", level.countsAsSpecies());
            assertTrue(level.isUnidentified());
        }
        assertTrue(isGenus("Pheidole"));
        // the subfamily: its own field, or the genus placeholder when that field is empty; "(formicidae)" is none
        assertEquals(SUBFAMILY, of("myrmicinae", "(myrmicinae)", "(indet)", "indetermined"));
        assertEquals(SUBFAMILY, of(null, "(myrmicinae)", "(indet)", "indetermined"));
        assertEquals(SUBFAMILY, of("Ponerinae", "indet", "indet", "indetermined"));
        assertEquals(FAMILY, of("(formicidae)", "(formicidae)", "(indet)", "indetermined"));
        assertEquals(FAMILY, of("formicidae", "(indet)", "(indet)", "indetermined"));
        assertEquals(FAMILY, of(null, "(formicidae)", null, null));
        assertEquals(FAMILY, of("(indet)", "((indet))", "(indet)", "indetermined"));
        assertEquals(FAMILY, of(null, null, null, null));
    }

    public void testNotIdentifiedToSpecies() {
        assertEquals("the epithet says it", GENUS, of("myrmicinae", "pheidole", "(indet)", "valid"));
        assertEquals("an upload's indet", GENUS, of("myrmicinae", "pheidole", "indet", "valid"));
        assertEquals("the status says it", GENUS, of("myrmicinae", "pheidole", "sp", "indetermined"));
        assertEquals("a genus alone", GENUS, of("myrmicinae", "pheidole", null, "valid"));
        assertEquals("a genus alone", GENUS, of("myrmicinae", "pheidole", " ", "valid"));
        assertEquals("\"(indet)\" is unidentified material, whatever AntCat calls the name", GENUS, of("myrmicinae", "pheidole", "(indet)", "unrecognized"));
        assertTrue(isIndetEpithet("(indet)"));
        assertTrue(isIndetEpithet(" Indet "));
        assertFalse(isIndetEpithet("indeterminata"));
        assertFalse(isIndetEpithet(null));
    }

    /** The same rule for a query over specimens (the field guide of a search reads its species with one). */
    public void testTheSqlTwinSaysTheSame() {
        String sql = IdentificationLevel.speciesSql("sp");
        for (String part : new String[] {"sp.genus", "not like '(%'", "'indet'", "'undet'", "sp.species", "'(indet)'", "'indetermined'", "'unidentifiable'", "'unrecognized'"})
            assertTrue(part + " in " + sql, sql.contains(part));
    }

    /** Item 6: names AntCat calls unidentifiable or unrecognized are not "(indet)" and not species; specimens count. */
    public void testUnidentifiableAndUnrecognizedNamesAreNeitherIndetNorSpecies() {
        for (String status : new String[] {"unidentifiable", "unrecognized"}) {
            IdentificationLevel level = of("myrmicinae", "pheidole", "dubia", status);
            assertEquals(status, NOT_RECOGNIZED, level);
            assertFalse(status + ": not a species", level.countsAsSpecies());
            assertFalse(status + ": not \"(indet)\"", level.isUnidentified());
            assertNull(level.onlyTo());
            assertTrue(status + ": its specimens are specimens", level.countsAsSpecimen());
            assertTrue(status + ": filed under a genus", level.countsAsGenus());
            assertTrue(level.countsAsSubfamily());
            assertNull(unidentifiedName("myrmicinae", "pheidole", "dubia", status));
        }
        assertEquals("a name with any other status is a species of the search", NAMED_SPECIES, of("myrmicinae", "pheidole", "megacephala", "synonym"));
        assertEquals(NAMED_SPECIES, of("myrmicinae", "pheidole", "megacephala", null));
        assertEquals("a morphospecies by its status, not by its epithet", NAMED_SPECIES, of("myrmicinae", "pheidole", "mg001", "valid"));
    }
}
