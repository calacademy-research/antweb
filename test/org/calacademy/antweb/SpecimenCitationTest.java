package test.org.calacademy.antweb;

import junit.framework.TestCase;

import org.calacademy.antweb.Specimen;

/**
 * "Cite this page" of a specimen page (specimen-body.jsp). Until 2026-12-21 it was the site's generic citation
 * ("AntWeb. Available from: .../specimen.do?name=casent0106322"): no specimen code, and an address other than the
 * "Persistent Identifier" the page itself shows. The citation names the specimen code and its taxon, and its
 * address is the persistent identifier (/specimen/CODE, the code in upper case). No database.
 */
public class SpecimenCitationTest extends TestCase {

    private static Specimen specimen(String code, String genus, String species, String subspecies) {
        Specimen s = new Specimen();
        s.setCode(code);
        s.setGenus(genus);
        s.setSpecies(species);
        s.setSubspecies(subspecies);
        return s;
    }

    public void testPersistentUrlIsTheShortLinkWithTheCodeInUpperCase() {
        String url = specimen("casent0106322", "camponotus", "hagensii", null).getPersistentUrl();
        assertTrue(url, url.endsWith("/specimen/CASENT0106322"));
        assertFalse(url, url.contains("specimen.do"));
    }

    public void testCitationNamesTheCodeAndTheTaxon() {
        Specimen s = specimen("casent0106322", "camponotus", "hagensii", null);
        assertEquals("Camponotus hagensii", s.getCitationTaxonName());
        assertEquals("AntWeb. Specimen CASENT0106322, Camponotus hagensii. Available from: " + s.getPersistentUrl(), s.getCitation());
    }

    public void testSubspeciesAndNamesNotIdentifiedToSpecies() {
        assertEquals("Camponotus maculatus radamae", specimen("x1", "camponotus", "maculatus", "radamae").getCitationTaxonName());
        assertEquals("Camponotus (indet)", specimen("x1", "camponotus", "(indet)", null).getCitationTaxonName());
        Specimen noName = specimen("x1", null, null, null);
        assertEquals("", noName.getCitationTaxonName());
        assertEquals("AntWeb. Specimen X1. Available from: " + noName.getPersistentUrl(), noName.getCitation());
    }
}
