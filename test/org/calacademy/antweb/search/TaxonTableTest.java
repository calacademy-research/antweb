package test.org.calacademy.antweb.search;

import junit.framework.TestCase;
import org.calacademy.antweb.search.ResultItem;
import org.calacademy.antweb.search.TaxonTable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * The compact species (genus, subfamily) table of the search results by taxon (2026-12-19, Brian Fisher: the
 * Comoros and Mayotte species list was tall rows of names only): per row the specimens, imaged specimens, type
 * specimens and the specimens of each country, and the country columns shown only for a search of 2 to 8 countries.
 */
public class TaxonTableTest extends TestCase {

    private static ResultItem specimen(String genus, String species, String country, int images, String type) {
        ResultItem r = new ResultItem();
        r.setGenus(genus);
        r.setSpecies(species);
        r.setFullName(genus + " " + species);
        r.setSubfamily("myrmicinae");
        r.setCountry(country);
        r.setImageCount(images);
        r.setType(type);
        return r;
    }

    private static ResultItem taxon(String genus, String species) {
        ResultItem r = new ResultItem();
        r.setGenus(genus);
        r.setSpecies(species);
        r.setFullName(genus + " " + species);
        r.setSubfamily("myrmicinae");
        return r;
    }

    private final List<ResultItem> specimens = Arrays.asList(
        specimen("tetramorium", "simillimum", "Comoros", 3, null),
        specimen("tetramorium", "simillimum", "Mayotte", 0, ""),
        specimen("tetramorium", "simillimum", "Mayotte", 0, "holotype"),
        specimen("pheidole", "megacephala", "Comoros", 0, null));

    public void testRowsCountSpecimensImagedTypesAndCountries() {
        List<ResultItem> taxa = Arrays.asList(taxon("pheidole", "megacephala"), taxon("tetramorium", "simillimum"));
        List<TaxonTable.Row> rows = TaxonTable.rows(specimens, taxa, "species");
        assertEquals(2, rows.size());
        TaxonTable.Row tetra = rows.get(1);
        assertEquals(3, tetra.specimens);
        assertEquals(1, tetra.imaged);
        assertEquals(1, tetra.types);
        assertEquals(1, tetra.in("Comoros"));
        assertEquals(2, tetra.in("Mayotte"));
        assertEquals(0, rows.get(0).in("Mayotte"));
    }

    public void testGenusRowsAddUpTheirSpecies() {
        List<ResultItem> taxa = Arrays.asList(taxon("tetramorium", null));
        TaxonTable.Row row = TaxonTable.rows(specimens, taxa, "genus").get(0);
        assertEquals(3, row.specimens);
    }

    public void testCountryColumnsOnlyForTwoToEightCountries() {
        assertEquals(Arrays.asList("Comoros", "Mayotte"), TaxonTable.countries(specimens));
        List<ResultItem> one = Arrays.asList(specimen("a", "b", "Comoros", 0, null));
        assertTrue(TaxonTable.countries(one).isEmpty());
        List<ResultItem> many = new ArrayList<>();
        for (int i = 0; i < TaxonTable.MAX_COUNTRY_COLUMNS + 1; i++) many.add(specimen("a", "b", "Country" + i, 0, null));
        assertTrue(TaxonTable.countries(many).isEmpty());
    }

    private static ResultItem taxon(String genus, String species, String status) {
        ResultItem r = taxon(genus, species);
        r.setStatus(status);
        return r;
    }

    /** The definitions audit, 23 Dec 2026 (D-NAM-3): a morphospecies is a name of status morphotaxon, as on the
     *  lists; the Species list of a search guessed from a digit or underscore in the epithet. A morphospecies code
     *  without a digit is one; a valid name is never one, whatever its spelling; "(indet)" is counted apart. */
    public void testMorphospeciesAreDecidedByTheStatusOfTheName() {
        List<ResultItem> taxa = Arrays.asList(taxon("pheidole", "megacephala", "valid"), taxon("pheidole", "psw-a", "morphotaxon"),
                                              taxon("pheidole", "mg01", "morphotaxon"), taxon("camponotus", "hova_2", "valid"),
                                              taxon("pheidole", "psw-b", "morphotaxon"), taxon("camponotus", "(indet)", "indetermined"));
        List<TaxonTable.Row> rows = TaxonTable.rows(specimens, taxa, "species");
        assertEquals("2 named, 3 morphospecies, 1 not identified to species.", TaxonTable.summary(taxa, rows, "species"));
        assertTrue(org.calacademy.antweb.search.ResultCounts.speciesList("species", taxa, rows, 9, false).startsWith("5 taxa (2 species, 3 morphospecies) \u00b7 1 name not identified to species"));
    }

    public void testSummaryLine() {
        List<ResultItem> taxa = Arrays.asList(taxon("pheidole", "megacephala"), taxon("tetramorium", "simillimum"),
                                              taxon("pheidole", "mg01", "morphotaxon"));
        List<TaxonTable.Row> rows = TaxonTable.rows(specimens, taxa, "species");
        assertEquals("2 named, 1 morphospecies. 1 with images, 1 with type specimens.",
                     TaxonTable.summary(taxa, rows, "species"));
    }

    /** Eye check 19 Dec: "Camponotus (indet)" counted as a named species. A genus not identified to species is its own count. */
    public void testSummaryCountsIndetApart() {
        List<ResultItem> taxa = Arrays.asList(taxon("camponotus", "grandidieri"), taxon("camponotus", "(indet)"),
                                              taxon("hypoponera", "amd_indet", "morphotaxon"));
        List<TaxonTable.Row> rows = TaxonTable.rows(specimens, taxa, "species");
        // the count is in the heading above; a part with zero is left out (wording review, 22 Dec 2026)
        assertEquals("1 named, 1 morphospecies, 1 not identified to species.", TaxonTable.summary(taxa, rows, "species"));
        List<ResultItem> named = Arrays.asList(taxon("camponotus", "grandidieri"));
        assertEquals("1 named.", TaxonTable.summary(named, TaxonTable.rows(specimens, named, "species"), "species"));
        assertEquals("", TaxonTable.summary(named, TaxonTable.rows(specimens, named, "genus"), "genus"));
    }

    /** A red-flagged type record is shown when a search shows red-flagged specimens, and never counted as a type: not in
     *  the Types column (page and download) and not in the summary's "with type specimens" (D-TYP-2). */
    public void testARedFlaggedTypeRecordIsNeverCountedAsAType() {
        ResultItem red = specimen("tetramorium", "simillimum", "Mayotte", 0, "paratype");
        red.setRedFlagged(true);
        ResultItem onlyRed = specimen("pheidole", "megacephala", "Comoros", 0, "holotype");
        onlyRed.setRedFlagged(true);
        List<ResultItem> shown = new ArrayList<>(specimens);
        shown.add(red);
        shown.add(onlyRed);
        List<ResultItem> taxa = Arrays.asList(taxon("pheidole", "megacephala"), taxon("tetramorium", "simillimum"));
        List<TaxonTable.Row> rows = TaxonTable.rows(shown, taxa, "species");
        assertEquals("the red-flagged holotype is a record of the row", 2, rows.get(0).specimens);
        assertEquals("and no type", 0, rows.get(0).types);
        assertEquals("only the holotype without a flag", 1, rows.get(1).types);
        assertEquals("species with type specimens: tetramorium simillimum only", 1, org.calacademy.antweb.search.SearchTally.of(shown).speciesTyped);
    }
}
