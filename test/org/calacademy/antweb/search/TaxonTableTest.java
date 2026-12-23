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

    public void testSummaryLine() {
        List<ResultItem> taxa = Arrays.asList(taxon("pheidole", "megacephala"), taxon("tetramorium", "simillimum"),
                                              taxon("pheidole", "mg01"));
        List<TaxonTable.Row> rows = TaxonTable.rows(specimens, taxa, "species");
        assertEquals("2 named, 1 morphospecies. 1 with images, 1 with type specimens.",
                     TaxonTable.summary(taxa, rows, "species"));
    }

    /** Eye check 19 Dec: "Camponotus (indet)" counted as a named species. A genus not identified to species is its own count. */
    public void testSummaryCountsIndetApart() {
        List<ResultItem> taxa = Arrays.asList(taxon("camponotus", "grandidieri"), taxon("camponotus", "(indet)"),
                                              taxon("hypoponera", "amd_indet"));
        List<TaxonTable.Row> rows = TaxonTable.rows(specimens, taxa, "species");
        // the count is in the heading above; a part with zero is left out (wording review, 22 Dec 2026)
        assertEquals("1 named, 1 morphospecies, 1 not identified to species.", TaxonTable.summary(taxa, rows, "species"));
        List<ResultItem> named = Arrays.asList(taxon("camponotus", "grandidieri"));
        assertEquals("1 named.", TaxonTable.summary(named, TaxonTable.rows(specimens, named, "species"), "species"));
        assertEquals("", TaxonTable.summary(named, TaxonTable.rows(specimens, named, "genus"), "genus"));
    }
}
