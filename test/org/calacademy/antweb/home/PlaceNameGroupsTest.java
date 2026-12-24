package test.org.calacademy.antweb.home;

import junit.framework.TestCase;

import org.calacademy.antweb.StatusSet;
import org.calacademy.antweb.home.GenusOnly;
import org.calacademy.antweb.home.PlaceNameGroups;

/**
 * What a row of a place's species list is (Brian Fisher, 23 Dec 2026, 15:10, part B): a species, a name identified
 * only to genus ("(indet)"), a name identified only to subfamily or family, or a name AntCat calls unidentifiable or
 * does not know (unrecognized). "All specimen names: the header counts species only, then says what else is listed,
 * for example "120 species · 14 names identified only to genus · 2 unidentifiable or unrecognized names". The parts
 * must add up to the rows shown." "Genus rows and Not curated: unidentifiable and unrecognized names get their own
 * line, apart from "identified to genus only"." No database (the lists of a place: PlaceUnresolvedNamesDbTest).
 */
public class PlaceNameGroupsTest extends TestCase {

    public void testWhatARowIs() {
        assertEquals(PlaceNameGroups.SPECIES, PlaceNameGroups.group("species", "valid", "pheidole", "megacephala"));
        assertEquals(PlaceNameGroups.SPECIES, PlaceNameGroups.group("subspecies", "valid", "pheidole", "megacephala"));
        assertEquals("a morphospecies is a species", PlaceNameGroups.SPECIES, PlaceNameGroups.group("species", "morphotaxon", "pheidole", "mg001"));
        assertEquals(PlaceNameGroups.GENUS_ONLY, PlaceNameGroups.group("species", "indetermined", "pheidole", "(indet)"));
        assertEquals("\"(indet)\" is never a species, whatever its status", PlaceNameGroups.GENUS_ONLY,
            PlaceNameGroups.group("species", "valid", "pheidole", "(indet)"));
        assertEquals(PlaceNameGroups.HIGHER_ONLY, PlaceNameGroups.group("species", "indetermined", "(myrmicinae)", "(indet)"));
        assertEquals(PlaceNameGroups.HIGHER_ONLY, PlaceNameGroups.group("species", "indetermined", "(formicidae)", "(indet)"));
        assertEquals(PlaceNameGroups.HIGHER_ONLY, PlaceNameGroups.group("species", "morphotaxon", "indet", "sp1"));
        assertEquals("not \"(indet)\" and not a species (28 October)", PlaceNameGroups.UNRESOLVED,
            PlaceNameGroups.group("species", "unidentifiable", "pheidole", "yy"));
        assertEquals(PlaceNameGroups.UNRESOLVED, PlaceNameGroups.group("species", "unrecognized", "pheidole", "zz"));
        assertEquals(PlaceNameGroups.UNRESOLVED, PlaceNameGroups.group("subspecies", "unrecognized", "pheidole", "zz"));
        assertEquals("any other row is counted too, so the parts add up", PlaceNameGroups.OTHER,
            PlaceNameGroups.group("species", "synonym", "pheidole", "old"));
        assertEquals(PlaceNameGroups.OTHER, PlaceNameGroups.group("genus", "valid", "pheidole", null));
        assertTrue(PlaceNameGroups.isUnresolvedStatus("unidentifiable"));
        assertTrue(PlaceNameGroups.isUnresolvedStatus("unrecognized"));
        assertFalse(PlaceNameGroups.isUnresolvedStatus("indetermined"));
        assertFalse(PlaceNameGroups.isUnresolvedStatus(null));
    }

    private static PlaceNameGroups.Tally tally(int species, int genusOnly, int higherOnly, int unresolved, int other) {
        PlaceNameGroups.Tally t = new PlaceNameGroups.Tally();
        for (int i = 0; i < species; i++) t.add("species", "valid", "pheidole", "a" + i);
        for (int i = 0; i < genusOnly; i++) t.add("species", "indetermined", "genus" + i, "(indet)");
        for (int i = 0; i < higherOnly; i++) t.add("species", "indetermined", "(myrmicinae)", "(indet)");
        for (int i = 0; i < unresolved; i++) t.add("species", i % 2 == 0 ? "unidentifiable" : "unrecognized", "pheidole", "u" + i);
        for (int i = 0; i < other; i++) t.add("species", "synonym", "pheidole", "o" + i);
        return t;
    }

    public void testTheHeaderOfAllSpecimenNames() {
        assertEquals("his example", "120 species \u00b7 14 names identified only to genus \u00b7 2 unidentifiable or unrecognized names",
            tally(120, 14, 0, 2, 0).text());
        assertEquals(136, tally(120, 14, 0, 2, 0).total());
        assertEquals("a part is left out when there is none", "120 species", tally(120, 0, 0, 0, 0).text());
        assertEquals("120 species \u00b7 2 unidentifiable or unrecognized names", tally(120, 0, 0, 2, 0).text());
        assertEquals("one of each", "1 species \u00b7 1 name identified only to genus \u00b7 1 unidentifiable or unrecognized name",
            tally(1, 1, 0, 1, 0).text());
        assertEquals("species are always said", "0 species \u00b7 3 names identified only to genus", tally(0, 3, 0, 0, 0).text());
        assertEquals("mixed ranks, in his words of 12:38", "5 species \u00b7 4 names identified to genus or higher", tally(5, 3, 1, 0, 0).text());
        assertEquals("5 species \u00b7 1 name identified only to subfamily or family", tally(5, 0, 1, 0, 0).text());
        assertEquals("5 species \u00b7 2 other names", tally(5, 0, 0, 0, 2).text());
        assertEquals("thousands separators", "7,215 species \u00b7 1,014 names identified only to genus", tally(7215, 1014, 0, 0, 0).text());
        assertEquals(0, new PlaceNameGroups.Tally().total());
        assertEquals("0 species", new PlaceNameGroups.Tally().text());
    }

    public void testTheHeaderHtmlCarriesEachPartAndItsNumber() {
        String html = tally(1200, 14, 1, 2, 0).html();
        assertEquals("<span id=\"all-names-species\" data-n=\"1200\">1,200 species</span> &middot; "
            + "<span id=\"all-names-genus-only\" data-n=\"15\">15 names identified to genus or higher</span> &middot; "
            + "<span id=\"all-names-unresolved\" data-n=\"2\">2 unidentifiable or unrecognized names</span>", html);
        assertEquals("<span id=\"all-names-species\" data-n=\"3\">3 species</span>", tally(3, 0, 0, 0, 0).html());
    }

    public void testWhichHeadersAreWrittenSo() {
        assertTrue(PlaceNameGroups.headsAllNames(StatusSet.LIST_ALL, "species", "Madagascar"));
        assertTrue("an old address of the same view", PlaceNameGroups.headsAllNames(StatusSet.LIST_VALID_MORPHO, "Species", "Madagascar"));
        assertFalse(PlaceNameGroups.headsAllNames(StatusSet.LIST_VETTED, "species", "Madagascar"));
        assertFalse(PlaceNameGroups.headsAllNames(StatusSet.LIST_VALID, "species", "Madagascar"));
        assertFalse("genus lists have their own (headsAllGenera)", PlaceNameGroups.headsAllNames(StatusSet.LIST_ALL, "genus", "Madagascar"));
        assertFalse("genus lists have their own (headsAllGenera)", PlaceNameGroups.headsAllNames(StatusSet.LIST_ALL, "Genera", "Madagascar"));
        assertFalse("the AntCat list has its own views", PlaceNameGroups.headsAllNames(StatusSet.LIST_ALL, "species", "worldants"));
        assertFalse(PlaceNameGroups.headsAllNames(null, "species", "Madagascar"));
    }

    private static PlaceNameGroups.GenusTally genera(int genera, int knownOnly, int higherOnly, int unresolved, int notCurated, int other) {
        PlaceNameGroups.GenusTally t = new PlaceNameGroups.GenusTally();
        for (int i = 0; i < genera; i++) t.add(PlaceNameGroups.GENUS);
        for (int i = 0; i < knownOnly; i++) t.add(PlaceNameGroups.KNOWN_ONLY);
        for (int i = 0; i < higherOnly; i++) t.add(PlaceNameGroups.HIGHER_ONLY);
        for (int i = 0; i < unresolved; i++) t.add(PlaceNameGroups.UNRESOLVED);
        for (int i = 0; i < notCurated; i++) t.add(PlaceNameGroups.NOT_CURATED);
        for (int i = 0; i < other; i++) t.add(PlaceNameGroups.OTHER);
        return t;
    }

    /**
     * Brian Fisher, 23 Dec 2026 (15:45): "the genus list's All specimen names header counts genera only, then says what
     * else is listed. A placeholder such as "(myrmicinae)" never counts as a genus."
     */
    public void testWhatAGenusRowOfAllSpecimenNamesIs() {
        assertEquals("on the place's Curated list", PlaceNameGroups.GENUS, PlaceNameGroups.genusGroup("valid", "myrmicinaepheidole", "pheidole", true, true));
        assertEquals("a curated morphogenus", PlaceNameGroups.GENUS, PlaceNameGroups.genusGroup("morphotaxon", "ponerinaeponerine_genus2", "ponerine_genus2", true, true));
        assertEquals("a placeholder never counts as a genus", PlaceNameGroups.HIGHER_ONLY,
            PlaceNameGroups.genusGroup("indetermined", "myrmicinae(myrmicinae)", "(myrmicinae)", false, false));
        assertEquals("whatever else is said of it", PlaceNameGroups.HIGHER_ONLY,
            PlaceNameGroups.genusGroup("valid", "myrmicinae(myrmicinae)", "(myrmicinae)", true, true));
        assertEquals(PlaceNameGroups.HIGHER_ONLY, PlaceNameGroups.genusGroup("indetermined", "(formicidae)(formicidae)", "(formicidae)", false, false));
        assertEquals("known only from \"(indet)\", unidentifiable or unrecognized names", PlaceNameGroups.KNOWN_ONLY,
            PlaceNameGroups.genusGroup("valid", "myrmicinaecarebara", "carebara", false, false));
        assertEquals("a genus name AntCat does not know", PlaceNameGroups.UNRESOLVED,
            PlaceNameGroups.genusGroup("unrecognized", "myrmicinaepheidola", "pheidola", false, false));
        assertEquals("a morphogenus without a curated morphospecies", PlaceNameGroups.NOT_CURATED,
            PlaceNameGroups.genusGroup("morphotaxon", "ponerinaeponerine_genus2", "ponerine_genus2", false, true));
        assertEquals("a valid genus with species that is off the Curated list for another reason: counted, so the parts add up",
            PlaceNameGroups.OTHER, PlaceNameGroups.genusGroup("valid", "myrmicinaecarebara", "carebara", false, true));
        assertEquals(PlaceNameGroups.OTHER, PlaceNameGroups.genusGroup("synonym", "myrmicinaeold", "old", false, false));
    }

    public void testTheHeaderOfAGenusListInAllSpecimenNames() {
        assertEquals("89 genera \u00b7 2 genera known only from names not identified to species or not recognized"
            + " \u00b7 3 names identified only to subfamily or family", genera(89, 2, 3, 0, 0, 0).text());
        assertEquals(94, genera(89, 2, 3, 0, 0, 0).total());
        assertEquals("a part is left out when there is none", "89 genera", genera(89, 0, 0, 0, 0, 0).text());
        assertEquals("one of each", "1 genus \u00b7 1 genus known only from names not identified to species or not recognized"
            + " \u00b7 1 name identified only to subfamily or family \u00b7 1 unidentifiable or unrecognized name"
            + " \u00b7 1 morphogenus not curated \u00b7 1 other name", genera(1, 1, 1, 1, 1, 1).text());
        assertEquals(6, genera(1, 1, 1, 1, 1, 1).total());
        assertEquals("genera are always said", "0 genera \u00b7 2 names identified only to subfamily or family", genera(0, 0, 2, 0, 0, 0).text());
        assertEquals("1,200 genera \u00b7 2 unidentifiable or unrecognized names \u00b7 3 morphogenera not curated \u00b7 2 other names",
            genera(1200, 0, 0, 2, 3, 2).text());
        assertEquals("<span id=\"all-genera-genera\" data-n=\"1200\">1,200 genera</span> &middot; "
            + "<span id=\"all-genera-known-only\" data-n=\"1\">1 genus known only from names not identified to species or not recognized</span> &middot; "
            + "<span id=\"all-genera-higher\" data-n=\"2\">2 names identified only to subfamily or family</span>", genera(1200, 1, 2, 0, 0, 0).html());
        assertNull("the Curated list was not read: the page keeps its plain header", PlaceNameGroups.genusTally(null, null));
        assertNull(PlaceNameGroups.genusTally(null, new org.calacademy.antweb.ListView.GenusRows("all", null, null)));
    }

    public void testWhichGenusHeadersAreWrittenSo() {
        assertTrue(PlaceNameGroups.headsAllGenera(StatusSet.LIST_ALL, "genus", "Madagascar"));
        assertTrue(PlaceNameGroups.headsAllGenera(StatusSet.LIST_ALL, "Genera", "Madagascar"));
        assertTrue("an old address of the same view", PlaceNameGroups.headsAllGenera(StatusSet.LIST_VALID_MORPHO, "genus", "Madagascar"));
        assertFalse(PlaceNameGroups.headsAllGenera(StatusSet.LIST_VETTED, "genus", "Madagascar"));
        assertFalse(PlaceNameGroups.headsAllGenera(StatusSet.LIST_VALID, "genus", "Madagascar"));
        assertFalse(PlaceNameGroups.headsAllGenera(StatusSet.LIST_FOSSIL, "genus", "Madagascar"));
        assertFalse("species lists have their own", PlaceNameGroups.headsAllGenera(StatusSet.LIST_ALL, "species", "Madagascar"));
        assertFalse(PlaceNameGroups.headsAllGenera(StatusSet.LIST_ALL, "subfamily", "Madagascar"));
        assertFalse("the AntCat list has its own views", PlaceNameGroups.headsAllGenera(StatusSet.LIST_ALL, "genus", "worldants"));
        assertFalse(PlaceNameGroups.headsAllGenera(null, "genus", "Madagascar"));
    }

    public void testTheHeaderOfNotCurated() {
        assertEquals("3,392 specimens not curated: 298 morphospecies (2,820 specimens), 560 identified only to genus,"
            + " 12 under unidentifiable or unrecognized names", PlaceNameGroups.notCuratedText(3392, 298, 2820, 560, 12));
        assertEquals("3,392 specimens not curated: 298 morphospecies (2,820 specimens), 572 identified only to genus",
            PlaceNameGroups.notCuratedText(3392, 298, 2820, 572, 0));
        assertEquals("5 specimens not curated: 1 morphospecies (1 specimen), 4 under unidentifiable or unrecognized names",
            PlaceNameGroups.notCuratedText(5, 1, 1, 0, 4));
        assertEquals("1 specimen not curated: 1 under an unidentifiable or unrecognized name", PlaceNameGroups.notCuratedText(1, 0, 0, 0, 1));
        assertEquals("the parts are the stored ones: unidentifiable names leave \"identified only to genus\"",
            "10 specimens not curated: 6 identified only to genus, 4 under unidentifiable or unrecognized names",
            PlaceNameGroups.notCuratedText(10, 0, 0, 8 - 2, 2 + 2));
    }

    public void testTheLinesUnderASpeciesList() {
        GenusOnly g = new GenusOnly();
        assertNull(g.speciesListText());
        assertNull(g.unresolved().speciesListText());
        g.add("ponerinaelioponera", "ponerinae", "lioponera", "ponerinaelioponera (indet)", "(indet)", null, "species", 1, "indetermined");
        g.add("myrmicinaepheidole", "myrmicinae", "pheidole", "myrmicinaepheidole (indet)", "(indet)", null, "species", 2, "indetermined");
        g.add("myrmicinaepheidole", "myrmicinae", "pheidole", "myrmicinaepheidole yy", "yy", null, "species", 1, "unidentifiable");
        g.add("myrmicinaecarebara", "myrmicinae", "carebara", "myrmicinaecarebara zz", "zz", null, "species", 4, "unrecognized");
        assertEquals("3 specimens identified only to genus are not listed here: Lioponera (1), Pheidole (2).", g.speciesListText());
        assertEquals("5 specimens under unidentifiable or unrecognized names are not listed here: Pheidole (1), Carebara (4).",
            g.unresolved().speciesListText());
        assertEquals(3, g.totalSpecimens());
        assertEquals(5, g.unresolved().totalSpecimens());
        assertEquals(2, g.specimens("myrmicinaepheidole"));
        assertEquals(1, g.unresolved().specimens("myrmicinaepheidole"));
        assertEquals("the link of the line finds those names", "genusSearchType=equals&genus=carebara&speciesSearchType=equals&species=zz",
            GenusOnly.searchParams(g.unresolved().genus("myrmicinaecarebara")));
        GenusOnly one = new GenusOnly();
        one.add("myrmicinaepheidole", "myrmicinae", "pheidole", "myrmicinaepheidole yy", "yy", null, "species", 1, "unidentifiable");
        assertEquals("1 specimen under an unidentifiable or unrecognized name is not listed here: Pheidole (1).", one.unresolved().speciesListText());
        assertNull(one.speciesListText());
    }
}
