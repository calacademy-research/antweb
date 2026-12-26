package test.org.calacademy.antweb.util;

import junit.framework.TestCase;

import org.calacademy.antweb.Status;
import org.calacademy.antweb.Taxon;
import org.calacademy.antweb.TaxonPages;
import org.calacademy.antweb.search.IdentificationLevel;
import org.calacademy.antweb.util.HybridName;
import org.calacademy.antweb.util.SciName;

/** Hybrids (D-700, Brian Fisher, 26 Dec 2026): the name as written, counted for the genus, never as a species. */
public class HybridNameTest extends TestCase {

    private static final String NAME = "myrmicinaesolenopsis invicta_x_richteri";

    public void testTheSpeciesColumn() {
        for (String written : new String[] {"invicta x richteri", "Invicta X Richteri", "invicta \u00d7 richteri", "invicta \u00d7richteri", "invicta\u00d7richteri",
                "invicta x S. richteri", "invicta x Solenopsis richteri", " invicta  x  richteri ", "invicta_x_richteri"})
            assertEquals(written, "invicta_x_richteri", HybridName.epithet(written));
        for (String other : new String[] {null, "", "invicta", "x", "maxima", "invicta richteri", "sp. x", "x richteri", "invicta x", "nr_x_1", "invicta x invicta",
                "xerox rexi", "alw02", "(indet)", "barbatus_hybrid"})
            assertNull(other, HybridName.epithet(other));
    }

    public void testHowItIsShown() {
        assertEquals("Solenopsis invicta x richteri", Taxon.getPrettyTaxonName(NAME));
        assertEquals("<i>Solenopsis invicta</i> x <i>richteri</i>", SciName.name("Solenopsis invicta_x_richteri"));
        assertEquals("Lasius ponderosae_nr", HybridName.shown("Lasius ponderosae_nr"));
        assertNull(HybridName.shown(null));
        String kind = TaxonPages.nameKind(Status.INDETERMINED, NAME, false);
        assertTrue(TaxonPages.nameNoteHtml(kind, "species", "Solenopsis invicta x richteri", Status.INDETERMINED, null).contains("identified as hybrids"));
        assertTrue(TaxonPages.nameNoteHtml(kind, "species", "Solenopsis (indet)", Status.INDETERMINED, null).contains("identified to genus only"));
    }

    /** Status indetermined: a specimen and a genus record, no species and no morphospecies. */
    public void testItCountsForTheGenus() {
        assertTrue(Taxon.isIndet(NAME));
        assertFalse(Taxon.isMorpho(NAME));
        assertEquals(IdentificationLevel.GENUS, IdentificationLevel.of("myrmicinae", "solenopsis", "invicta_x_richteri", Status.INDETERMINED));
        assertEquals("whatever its status says", IdentificationLevel.GENUS, IdentificationLevel.of("myrmicinae", "solenopsis", "invicta_x_richteri", Status.VALID));
        assertTrue(IdentificationLevel.speciesSql("sp").contains("not regexp '_x_'"));
        assertEquals("its own name, apart from the other unidentified ones", "Solenopsis invicta x richteri",
            IdentificationLevel.unidentifiedName("myrmicinae", "solenopsis", "invicta_x_richteri", Status.INDETERMINED));
        assertEquals("Solenopsis (indet)", IdentificationLevel.unidentifiedName("myrmicinae", "solenopsis", "(indet)", Status.INDETERMINED));
    }

    /** The name as the page writes it, picked in the search box, finds the stored one. */
    public void testTheWrittenNameIsFoundAgain() {
        assertEquals("solenopsis invicta_x_richteri", Taxon.stored("solenopsis invicta x richteri"));
        assertEquals("solenopsis invicta", Taxon.stored("solenopsis invicta"));
        assertEquals("solenopsis", Taxon.stored("solenopsis"));
        assertEquals("pheidole caffra senilifrons", Taxon.stored("pheidole caffra senilifrons"));
    }
}
