package test.org.calacademy.antweb;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import junit.framework.TestCase;

import org.calacademy.antweb.MapSample;
import org.calacademy.antweb.Specimen;
import org.calacademy.antweb.TaxonPages;

/**
 * Pure logic of the taxon pages review of 2026-12-21 (no database, no server settings): the even sample of a large
 * taxon map and its sentence, the notes for names that are not current, the tool names, the paging of the Images tab.
 */
public class TaxonPagesTest extends TestCase {

    /** 10 regions of 1,000 localities each, read region by region as the table gives them. */
    private static MapSample<String> tenRegions(int max) {
        MapSample<String> sample = new MapSample<>(max);
        for (int region = 0; region < 10; region++) {
            for (int i = 0; i < 1000; i++) {
                float lon = region * 30 - 150 + (i % 40) * 0.1f;
                float lat = (i / 40) * 0.1f;
                assertTrue(sample.offer(lon, lat, "r" + region));
            }
        }
        return sample;
    }

    public void testSampleIsSpreadOverAllLocalitiesNotTheFirstOnes() {
        MapSample<String> sample = tenRegions(500);
        assertEquals(10000, sample.distinct());
        List<String> items = sample.items();
        assertEquals(500, items.size());
        int[] perRegion = new int[10];
        for (String item : items) perRegion[Integer.parseInt(item.substring(1))]++;
        for (int region = 0; region < 10; region++) {
            // 50 expected in each; the first 500 in table order gave 500 in region 0 and none elsewhere
            assertTrue("region " + region + " has " + perRegion[region], perRegion[region] >= 25 && perRegion[region] <= 80);
        }
        // the same data gives the same sample (no random numbers: a reload shows the same map)
        assertEquals(items, tenRegions(500).items());
    }

    public void testSampleKeepsEverythingUnderTheCapAndCountsALocalityOnce() {
        MapSample<String> sample = new MapSample<>(5);
        assertTrue(sample.offer(1.5f, 2.5f, "a"));
        assertTrue(sample.contains(1.5f, 2.5f));
        assertFalse(sample.contains(2.5f, 1.5f));
        assertFalse("the same coordinates again", sample.offer(1.5f, 2.5f, "b"));
        assertTrue(sample.offer(2.5f, 1.5f, "c"));
        assertEquals(2, sample.distinct());
        assertEquals(java.util.Arrays.asList("a", "c"), sample.items());
        Set<String> seen = new HashSet<>(new ArrayList<>(sample.items()));
        assertEquals(2, seen.size());
    }

    /** The enlarged map of a genus keeps every species at a locality it draws (Brian Fisher, 24 Dec 2026): the caller
     *  adds to the item kept for the locality. A locality the sample dropped, or never had, gives null. */
    public void testTheKeptItemOfALocalityCanBeReadBack() {
        MapSample<List<String>> sample = new MapSample<>(2);
        assertNull(sample.item(1f, 1f));
        for (int i = 1; i <= 6; i++) sample.offer(i, i, new ArrayList<>(java.util.Arrays.asList("first " + i)));
        int kept = 0;
        for (int i = 1; i <= 6; i++) {
            List<String> item = sample.item(i, i);
            if (item == null) continue;
            ++kept;
            assertEquals("first " + i, item.get(0));
            item.add("second " + i);
        }
        assertEquals("two localities are kept, whatever left the sample is gone", 2, kept);
        for (List<String> item : sample.items()) assertEquals(2, item.size());
        assertEquals(6, sample.distinct());
    }

    public void testMapPointDetailAndLegend() {
        assertEquals("Ranomafana, Madagascar. Collected 2019-03-04", TaxonPages.pointDetail("Ranomafana", "Madagascar", "2019-03-04 00:00:00"));
        assertEquals("Madagascar", TaxonPages.pointDetail(" ", "Madagascar", null));
        assertEquals("Ranomafana. Collected 2019-03-04", TaxonPages.pointDetail("Ranomafana", null, "2019-03-04"));
        assertEquals("", TaxonPages.pointDetail(null, null, "null"));
        // a subfamily's map lists genera in its legend, a genus's or a species' map species
        assertEquals("genus", TaxonPages.mapLegendBy("subfamily"));
        assertEquals("species", TaxonPages.mapLegendBy("genus"));
        assertEquals("species", TaxonPages.mapLegendBy("species"));
        assertEquals("species", TaxonPages.mapLegendBy(null));
    }

    public void testThreeKindsOfNameNote() {
        // a current name, and the statuses that never had a note: nothing
        assertEquals(TaxonPages.NAME_CURRENT, TaxonPages.nameKind("valid", "myrmicinaepheidole megacephala", false));
        assertEquals(TaxonPages.NAME_CURRENT, TaxonPages.nameKind("homonym", "formicinaecamponotus x", false));
        assertNull(TaxonPages.nameNoteHtml(TaxonPages.NAME_CURRENT, "species", "Pheidole megacephala", "valid", null));
        // a synonym or other name that is not current
        assertEquals(TaxonPages.NAME_OLD, TaxonPages.nameKind("synonym", "dolichoderinaeiridomyrmex humilis", true));
        assertEquals(TaxonPages.NAME_OLD, TaxonPages.nameKind("obsolete combination", "dolichoderinaeiridomyrmex humilis", false));
        String old = TaxonPages.nameNoteHtml(TaxonPages.NAME_OLD, "species", "Iridomyrmex humilis", "synonym",
            "<a href=\"x\"><i>Linepithema humile</i></a>");
        assertTrue(old, old.contains("<b><i>Iridomyrmex humilis</i> is a synonym of <a href=\"x\"><i>Linepithema humile</i></a>.</b>"));
        assertTrue(old, old.contains("id=\"name_note\"") && !old.contains("color=red") && !old.contains("Not a Valid"));
        String oldNoCurrent = TaxonPages.nameNoteHtml(TaxonPages.NAME_OLD, "species", "Formica <x>", "unavailable", null);
        assertTrue(oldNoCurrent, oldNoCurrent.contains("<b><i>Formica</i> &lt;x&gt; is an old name</b> (unavailable)."));
        // a morphospecies is not an error
        assertEquals(TaxonPages.NAME_MORPHO, TaxonPages.nameKind("morphotaxon", "myrmicinaepheidole mg01", false));
        String morpho = TaxonPages.nameNoteHtml(TaxonPages.NAME_MORPHO, "species", "Pheidole mg01", "morphotaxon", null);
        assertTrue(morpho, morpho.contains(">Morphospecies: an undescribed species under a working code name.<") && !morpho.contains("red"));
        // identified to genus only
        assertEquals(TaxonPages.NAME_INDET, TaxonPages.nameKind("indetermined", "myrmicinaepheidole (indet)", false));
        assertEquals(TaxonPages.NAME_INDET, TaxonPages.nameKind("morphotaxon", "myrmicinaepheidole (indet)", false));
        assertTrue(TaxonPages.nameNoteHtml(TaxonPages.NAME_INDET, "species", "Pheidole (indet)", "indetermined", null)
            .contains(">Specimens identified to genus only.<"));
        // a name AntWeb does not know from AntCat
        assertEquals(TaxonPages.NAME_NOT_VALID, TaxonPages.nameKind("unrecognized", "myrmicinaepheidole nova", false));
        assertEquals(TaxonPages.NAME_MORPHO, TaxonPages.nameKind("unrecognized", "myrmicinaepheidole jtl-012", false));
        assertTrue(TaxonPages.nameNoteHtml(TaxonPages.NAME_NOT_VALID, "species", "Pheidole nova", "unrecognized", null)
            .contains("<b><i>Pheidole nova</i> is not a current valid name</b> (unrecognized)."));

        // an old name with no specimens of its own offers no image or comparison tools; with specimens it does
        assertTrue(TaxonPages.hidesImageTools(TaxonPages.NAME_OLD, 0));
        assertFalse(TaxonPages.hidesImageTools(TaxonPages.NAME_OLD, 3));
        assertFalse(TaxonPages.hidesImageTools(TaxonPages.NAME_MORPHO, 0));
        assertFalse(TaxonPages.hidesImageTools(TaxonPages.NAME_CURRENT, 0));
        // AntCat and Plazi do not know code names and indet names
        assertFalse(TaxonPages.inCatalogues(TaxonPages.NAME_MORPHO));
        assertFalse(TaxonPages.inCatalogues(TaxonPages.NAME_INDET));
        assertTrue(TaxonPages.inCatalogues(TaxonPages.NAME_OLD));
        assertTrue(TaxonPages.inCatalogues(TaxonPages.NAME_CURRENT));
    }

    public void testOverviewWords() {
        assertEquals("Antarctica", TaxonPages.regionLabel("Antarctica_region"));
        assertEquals("Africa", TaxonPages.regionLabel("Africa"));
        assertEquals("", TaxonPages.regionLabel(null));
        // empty page text gets no heading for visitors
        assertFalse(TaxonPages.hasText(null));
        assertFalse(TaxonPages.hasText("  <p>&nbsp;</p>\n<br> "));
        assertTrue(TaxonPages.hasText("<p>Nests in rotten wood.</p>"));
        assertTrue(TaxonPages.hasText("<p><img src=\"x.jpg\"></p>"));
    }

    private static final String HISTORY = "<div class=\"antcat_taxon\"><p>Extant: 12 valid species</p><p>Fossil: 1 valid species</p>"
        + "<div><b><i>Adetomyrma</i></b> <a href=\"r\">Ward, 1994</a>: 160. Type-species: <a href=\"t\"><i>Adetomyrma venatrix</i></a>, by original designation."
        + " Primary type information: Holotype, MADAGASCAR. Secondary type information: 2 paratypes. Type notes: none. <a href=\"c\">AntCat</a></div>"
        + "<p><b>Taxonomic history</b></p><div><div>Combination in <i>Amblyopone</i>: X.</div></div>"
        + "<div><div><div>References</div><div>Y</div></div></div></div>";

    public void testTaxonomicHistoryIsCutAfterItsFirstLines() {
        String[] parts = TaxonPages.splitHistory(HISTORY);
        assertTrue(parts[0], parts[0].startsWith("<div class=\"antcat_taxon\"><p>Extant: 12 valid species</p><p>Fossil: 1 valid species</p><div><b><i>Adetomyrma</i></b>"));
        assertTrue(parts[0], parts[0].endsWith("<a href=\"c\">AntCat</a></div></div>"));
        assertEquals("<div class=\"antcat_taxon\"><p><b>Taxonomic history</b></p><div><div>Combination in <i>Amblyopone</i>: X.</div></div>"
            + "<div><div><div>References</div><div>Y</div></div></div></div>", parts[1]);
        // nothing after the first lines: one part, no control
        String shortHistory = "<div class=\"antcat_taxon\"><p>Extant: 1 valid species</p><div><b>A</b></div></div>";
        assertEquals(shortHistory, TaxonPages.splitHistory(shortHistory)[0]);
        assertEquals("", TaxonPages.splitHistory(shortHistory)[1]);
        // not AntCat's layout: left whole
        assertEquals("<p>Old text</p>", TaxonPages.splitHistory("<p>Old text</p>")[0]);
        assertEquals("", TaxonPages.splitHistory("<p>Old text</p>")[1]);
        assertEquals("", TaxonPages.splitHistory(null)[0]);
        // the type fields AntCat's export labels, each on a line of its own
        String lines = TaxonPages.typeFieldLines(parts[0]);
        assertTrue(lines, lines.contains("by original designation.<br><b>Primary type information:</b> Holotype, MADAGASCAR."
            + "<br><b>Secondary type information:</b> 2 paratypes.<br><b>Type notes:</b> none. <a"));
        assertEquals("no labels, no change", "<div>x</div>", TaxonPages.typeFieldLines("<div>x</div>"));
    }

    public void testToolNamesReadAsOneSet() {
        // the old Compare Images, named for what it shows: every child of the taxon on one page
        assertEquals("Overview of all species", TaxonPages.overviewOfAllLabel("Species"));
        assertEquals("Overview of all genera", TaxonPages.overviewOfAllLabel("Genera"));
        assertEquals("Overview of all specimens", TaxonPages.overviewOfAllLabel("Specimens"));
        // the old Map Species / Map Genera
        assertEquals("Maps by species", TaxonPages.mapsByLabel("Species"));
        assertEquals("Maps by genus", TaxonPages.mapsByLabel("Genera"));
        assertEquals("Maps by subfamily", TaxonPages.mapsByLabel("Subfamilies"));
        // the new comparison lists every species of the taxon to choose from: offered from genus rank down
        // (Myrmicinae had 9,635 checkboxes)
        assertTrue(TaxonPages.offersCompareSideBySide("genus"));
        assertTrue(TaxonPages.offersCompareSideBySide("species"));
        assertTrue(TaxonPages.offersCompareSideBySide("subspecies"));
        assertFalse(TaxonPages.offersCompareSideBySide("subfamily"));
        assertFalse(TaxonPages.offersCompareSideBySide("family"));
    }

    public void testListSortLinksReverseOnASecondClick() {
        // One implementation for the lists of browse.do and of the place pages (ListSort, orderDir=rev; the combined
        // branch of 2026-12-21 dropped this class's own orderRev=true).
        // a column that is not the current sort: its usual order
        assertEquals("&orderBy=specimens", org.calacademy.antweb.ListSort.params("specimens", null, null));
        assertEquals("&orderBy=taxonName", org.calacademy.antweb.ListSort.params("taxonName", "specimens", "rev"));
        // the current column: the link reverses it; reversed: back to the usual order
        assertEquals("&orderBy=taxonName&orderDir=rev", org.calacademy.antweb.ListSort.params("taxonName", "taxonName", null));
        assertEquals("&orderBy=taxonName", org.calacademy.antweb.ListSort.params("taxonName", "taxonName", "rev"));
        // the arrow: names and dates start A to Z (up), counts start with the most (down)
        assertTrue(org.calacademy.antweb.ListSort.arrow("taxonName", "taxonName", null).contains("data-dir=\"asc\""));
        assertTrue(org.calacademy.antweb.ListSort.arrow("taxonName", "taxonName", "rev").contains("data-dir=\"desc\""));
        assertTrue(org.calacademy.antweb.ListSort.arrow("specimens", "specimens", null).contains("data-dir=\"desc\""));
        assertTrue(org.calacademy.antweb.ListSort.arrow("specimens", "specimens", "rev").contains("data-dir=\"asc\""));
        assertTrue(org.calacademy.antweb.ListSort.arrow("images", "images", null).contains("data-dir=\"desc\""));
        assertEquals("", org.calacademy.antweb.ListSort.arrow("images", "taxonName", null));
    }

    public void testSpeciesOverviewShowsHeadProfileAndDorsal() {
        java.util.Hashtable<String, Object> images = new java.util.Hashtable<>();
        assertTrue(TaxonPages.overviewShots(null).isEmpty());
        assertTrue(TaxonPages.overviewShots(images).isEmpty());
        images.put("l", "label");
        assertTrue("a label is not a picture of the ant", TaxonPages.overviewShots(images).isEmpty());
        images.put("d", "dorsal");
        images.put("h", "head");
        images.put("p", "profile");
        assertEquals(java.util.Arrays.asList("h", "p", "d"), TaxonPages.overviewShots(images));
        assertEquals("Head", TaxonPages.shotName("h"));
        assertEquals("Profile", TaxonPages.shotName("p"));
        assertEquals("Dorsal", TaxonPages.shotName("d"));
    }

    /** A genus or subfamily page says whose pictures it shows (2026-12-25). */
    public void testAGenusPageNamesTheSpeciesAndSpecimenShown() {
        String html = TaxonPages.shownSpecimenHtml("amblyoponinaemystrium camillae", "casent0123456");
        assertTrue(html, html.contains("/description.do?taxonName=amblyoponinaemystrium") && html.contains("<i>Mystrium camillae</i></a>, "));
        assertTrue(html, html.contains("/specimen.do?code=casent0123456\">CASENT0123456</a>"));
        String without = TaxonPages.shownSpecimenHtml((String) null, "casent0123456");
        assertTrue(without, without.startsWith("<a href=") && !without.contains("description.do"));
    }

    public void testImagesTabIsPaged() {
        assertEquals(100, TaxonPages.IMAGES_PAGE_SIZE);
        assertEquals(1, TaxonPages.pageCount(0, 100));
        assertEquals(1, TaxonPages.pageCount(100, 100));
        assertEquals(2, TaxonPages.pageCount(101, 100));
        assertEquals(14, TaxonPages.pageCount(1303, 100));
        // the page asked for, kept within the pages there are; "all" is every page at once (0)
        assertEquals(1, TaxonPages.pageNumber(null, 14));
        assertEquals(3, TaxonPages.pageNumber("3", 14));
        assertEquals(14, TaxonPages.pageNumber("99", 14));
        assertEquals(1, TaxonPages.pageNumber("-2", 14));
        assertEquals(1, TaxonPages.pageNumber("x", 14));
        assertEquals(0, TaxonPages.pageNumber("all", 14));
        assertEquals(java.util.Arrays.asList(0, 100), java.util.Arrays.asList(TaxonPages.pageFrom(1, 100), TaxonPages.pageTo(1, 100, 1303)));
        assertEquals(java.util.Arrays.asList(1300, 1303), java.util.Arrays.asList(TaxonPages.pageFrom(14, 100), TaxonPages.pageTo(14, 100, 1303)));
        assertEquals(java.util.Arrays.asList(0, 1303), java.util.Arrays.asList(TaxonPages.pageFrom(0, 100), TaxonPages.pageTo(0, 100, 1303)));

        // the letter index: the page on which the names of each letter begin
        java.util.List<String> names = new ArrayList<>();
        for (int i = 0; i < 150; i++) names.add("aba" + i);
        for (int i = 0; i < 60; i++) names.add("Bella" + i);
        names.add("zeta");
        java.util.Map<String, Integer> letters = TaxonPages.letterPages(names, 100);
        assertEquals("{A=1, B=2, Z=3}", letters.toString());

        String pager = TaxonPages.pagerHtml("images.do?genus=camponotus&rank=genus", 2, 14, letters, "top");
        assertTrue(pager, pager.contains("id=\"images_pager_top\""));
        assertTrue(pager, pager.contains("<a class=\"pager_prev\" rel=\"prev\" href=\"images.do?genus=camponotus&amp;rank=genus&amp;imgPage=1\">Previous</a>"));
        assertTrue(pager, pager.contains("Page 2 of 14"));
        assertTrue(pager, pager.contains("<a class=\"pager_next\" rel=\"next\" href=\"images.do?genus=camponotus&amp;rank=genus&amp;imgPage=3\">Next</a>"));
        assertTrue(pager, pager.contains("imgPage=3\">Z</a>") && pager.contains("<b>B</b>"));
        // first and last page: no dead link
        assertFalse(TaxonPages.pagerHtml("x?a=1", 1, 14, null, "top").contains("rel=\"prev\""));
        assertFalse(TaxonPages.pagerHtml("x?a=1", 14, 14, null, "top").contains("rel=\"next\""));
        assertEquals("one page: no pager", "", TaxonPages.pagerHtml("x?a=1", 1, 1, null, "top"));
    }

    public void testHeaderCountsSayWhatTheyCount() {
        // the Genera, Species and Specimens under a family's or subfamily's list header are stored for all names:
        // they do not change with the view, and "Species" is more than AntCat's valid species
        String family = TaxonPages.subCountsNote("family");
        assertEquals("(all names, whatever the view; Species counts species, subspecies and morphospecies)", family);
        assertEquals(family, TaxonPages.subCountsNote("subfamily"));
        assertEquals("(all names, whatever the view)", TaxonPages.subCountsNote("genus"));
        assertEquals("a species lists its specimens: no note", "", TaxonPages.subCountsNote("species"));
        assertEquals("", TaxonPages.subCountsNote("subspecies"));
    }

    /** A user, 2026-12-21: an old name should say what it is, as AntCat does, with the current valid name and a link
     *  to the name in AntCat ("Ochetellus itoi abbotti is a synonym of Ochetellus glaber"). The status word is the
     *  one stored from AntCat. */
    public void testAnOldNameSaysWhatItIsInAntCatsWords() {
        String link = "<a href=\"x\"><i>Ochetellus glaber</i></a>";
        String antcat = TaxonPages.antcatUrl(430123);
        assertEquals("https://www.antcat.org/catalog/430123", antcat);
        assertNull(TaxonPages.antcatUrl(0));
        String syn = TaxonPages.nameNoteHtml(TaxonPages.NAME_OLD, "subspecies", "Ochetellus itoi abbotti", "synonym", link, antcat);
        assertTrue(syn, syn.contains("<b><i>Ochetellus itoi abbotti</i> is a synonym of " + link + ".</b>"));
        assertTrue(syn, syn.contains("<a id=\"name_note_antcat\" href=\"https://www.antcat.org/catalog/430123\">"));
        assertFalse(syn, syn.contains("old name"));
        String[][] words = {
            {"obsolete combination", " is an obsolete combination of " + link + ".</b>"},
            {"original combination", " is the original combination of " + link + ".</b>"},
            {"obsolete classification", " is an obsolete classification of " + link + ".</b>"},
            {"unjustified emendation", " is an unjustified emendation of " + link + ".</b>"},
            {"unavailable misspelling", " is a misspelling of " + link + ".</b>"},
            {"unavailable uncategorized", " is an unavailable name.</b> The current valid name is " + link + "."},
            {"unavailable", " is an unavailable name.</b> The current valid name is " + link + "."},
            {"some new status <b>", " is not a current valid name</b> (some new status &lt;b&gt;). The current valid name is " + link + "."}};
        for (String[] w : words) {
            String note = TaxonPages.nameNoteHtml(TaxonPages.NAME_OLD, "species", "Aus bus", w[0], link, null);
            assertTrue(w[0] + ": " + note, note.contains("<b><i>Aus bus</i>" + w[1]));
            assertFalse(note, note.contains("name_note_antcat"));
        }
        // no current valid name: the AntCat link all the same
        String none = TaxonPages.nameNoteHtml(TaxonPages.NAME_OLD, "species", "Aus bus", "synonym", null, antcat);
        assertTrue(none, none.contains("is an old name</b> (synonym).") && none.contains("name_note_antcat"));
        assertNull(TaxonPages.nameNoteHtml(TaxonPages.NAME_CURRENT, "species", "Aus bus", "valid", null, antcat));
        // the same in plain text (the search box and the hints of a search that finds nothing)
        assertEquals("Ochetellus itoi abbotti is a synonym of Ochetellus glaber.", TaxonPages.oldNameSentence("Ochetellus itoi abbotti", "synonym", "Ochetellus glaber"));
        assertEquals("Aus bus is an unavailable name. The current valid name is Aus cus.", TaxonPages.oldNameSentence("Aus bus", "unavailable uncategorized", "Aus cus"));
        // which taxon rows are old names with a current valid name: {name, current valid name, status}
        assertEquals(Arrays.asList("Ochetellus itoi abbotti", "Ochetellus glaber", "synonym", "dolichoderinaeochetellus itoi abbotti"),
            Arrays.asList(TaxonPages.oldNameEntry("synonym", "dolichoderinaeochetellus itoi abbotti", "Dolichoderinaeochetellus glaber")));
        assertNull(TaxonPages.oldNameEntry("valid", "dolichoderinaeochetellus glaber", "dolichoderinaeochetellus glaber"));
        assertNull(TaxonPages.oldNameEntry("synonym", "dolichoderinaeochetellus itoi", null));
        assertNull(TaxonPages.oldNameEntry("synonym", "dolichoderinaeochetellus itoi", " "));
        assertNull(TaxonPages.oldNameEntry("morphotaxon", "myrmicinaepheidole mg01", "myrmicinaepheidole mg02"));
        assertNull(TaxonPages.oldNameEntry("homonym", "formicinaecamponotus x", "formicinaecamponotus y"));
        assertNull("the same name in another subfamily is not shown as now itself",
            TaxonPages.oldNameEntry("obsolete classification", "formicinaeaus bus", "myrmicinaeaus bus"));
    }

    /** 2026-12-21 (review of #508, C6): the letters of the Images tab were out of order (A F K C E M N: the order
     *  in which they first came in a list not sorted by name) and the bold ones were the letters that begin on the
     *  page, not those of the names shown. The index is A to Z; bold are the letters with a name on the page. */
    public void testTheLetterIndexIsInOrderAndMarksTheLettersOfThePage() {
        java.util.List<String> names = new ArrayList<>();
        for (int i = 0; i < 150; i++) names.add("aba" + i);
        for (int i = 0; i < 60; i++) names.add("Bella" + i);
        names.add("zeta");
        assertEquals("[A, B]", TaxonPages.lettersOnPage(names, 100, 2).toString());
        assertEquals("[A]", TaxonPages.lettersOnPage(names, 100, 1).toString());
        assertEquals("[B, Z]", TaxonPages.lettersOnPage(names, 100, 3).toString());
        java.util.Map<String, Integer> letters = TaxonPages.letterPages(names, 100);
        String pager = TaxonPages.pagerHtml("x?a=1", 2, 3, letters, TaxonPages.lettersOnPage(names, 100, 2), "top");
        assertTrue(pager, pager.contains("<b>A</b>") && pager.contains("<b>B</b>") && pager.contains("imgPage=3\">Z</a>"));
        // a list that is not in the order of the alphabet still gives its letters A to Z
        assertEquals("[A, C, F]", new ArrayList<>(TaxonPages.letterPages(java.util.Arrays.asList("alpha", "fusca", "cata"), 100).keySet()).toString());
        // the names of the children in the order of the alphabet, whatever their case
        ArrayList<org.calacademy.antweb.Taxon> children = new ArrayList<>();
        for (String n : new String[] {"fusca", "Alpha", "cata"}) { org.calacademy.antweb.Taxon t = new org.calacademy.antweb.Taxon(); t.setRank("species"); t.setSpecies(n); children.add(t); }
        TaxonPages.sortByName(children);
        assertEquals("Alpha", children.get(0).getName());
        assertEquals("fusca", children.get(2).getName());
    }

    /** 2026-12-22 (visitor on staging): the Specimens tab of a name no longer in use said only "No Specimens". */
    public void testOldNameWithoutSpecimensLeadsToTheCurrentNameAndToItsTypes() {
        String html = TaxonPages.oldNameSpecimenLinks("https://x.org", "subspecies", 0, "synonym",
            "dolichoderinaeochetellus itoi abbotti", "Ochetellus itoi abbotti", "dolichoderinaeochetellus glaber", "Ochetellus glaber");
        assertTrue(html, html.contains("id=\"current_name_specimens\" href=\"https://x.org/browse.do?taxonName=dolichoderinaeochetellus+glaber\""));
        assertTrue(html, html.contains(">Specimens are filed under the current name: Ochetellus glaber</a>"));
        assertTrue(html, html.contains("id=\"old_name_types\""));
        assertTrue(html, html.contains("/advancedSearch.do?searchMethod=advancedSearch&amp;advanced=true&amp;typeOf=Ochetellus+itoi+abbotti&amp;resultRank=specimen&amp;output=list"));
        assertTrue(html, html.contains(">Type specimens of Ochetellus itoi abbotti</a>"));
        // the type search takes the cleaned name: no subgenus, no dagger
        assertTrue(TaxonPages.oldNameSpecimenLinks("", "species", 0, "synonym", "formicinaecamponotus foo", "\u2020Camponotus (Myrmoturba) foo",
            "formicinaecamponotus bar", "Camponotus bar").contains("typeOf=Camponotus+foo&amp;"));
        // nothing for a valid name, a name with specimens, a genus, a name without a current name or that is its own
        assertEquals("", TaxonPages.oldNameSpecimenLinks("", "species", 0, "valid", "a b", "A b", "a c", "A c"));
        assertEquals("", TaxonPages.oldNameSpecimenLinks("", "species", 3, "synonym", "a b", "A b", "a c", "A c"));
        assertEquals("", TaxonPages.oldNameSpecimenLinks("", "genus", 0, "synonym", "a", "A", "b", "B"));
        assertEquals("", TaxonPages.oldNameSpecimenLinks("", "species", 0, "synonym", "a b", "A b", " ", ""));
        assertEquals("", TaxonPages.oldNameSpecimenLinks("", "species", 0, "synonym", "a b", "A b", "A B", "A b"));
        assertTrue(TaxonPages.oldNameSpecimenLinks("", "species", 0, "synonym", "a b", "A <b>", "a c", "A <c>").contains("A &lt;c&gt;"));
    }
    /** "Type status requires review" (Brian Fisher, 2026-12-24 06:38): a line of its own on a species or subspecies page,
     *  apart from the type mark, with the number of group C records and a link to a search of exactly them. */
    public void testTypeStatusRequiresReviewLine() {
        String html = TaxonPages.typeReviewHtml("https://x.org", "species", "myrmicinae", "mystrium", "rogeri", null, 3);
        assertTrue(html, html.startsWith("<p id=\"type_review\""));
        assertTrue(html, html.contains("<b>Type status requires review:</b>"));
        assertTrue(html, html.contains(">3 type specimen records</a>"));
        assertTrue(html, html.contains("id=\"type_review_link\" rel=\"nofollow\" href=\"https://x.org/advancedSearch.do?searchMethod=advancedSearch&amp;advanced=true"
            + "&amp;typeCategory=C&amp;redFlagOption=exclude&amp;subfamily=myrmicinae&amp;subfamilySearchType=equals&amp;genus=mystrium&amp;genusSearchType=equals&amp;species=rogeri&amp;speciesSearchType=equals&amp;subspecies=none&amp;subspeciesSearchType=equals&amp;resultRank=specimen&amp;output=list\""));
        assertTrue(html, html.contains("not counted as a type"));
        assertFalse("the review line is not the type mark", html.contains("has_type_status_icon"));
        // one record: singular; a subspecies names its subspecies
        assertTrue(TaxonPages.typeReviewHtml("", "species", null, "a", "b", null, 1).contains(">1 type specimen record</a>"));
        String sub = TaxonPages.typeReviewHtml("", "subspecies", null, "camponotus", "hova", "radamae", 2);
        assertTrue(sub, sub.contains("&amp;subspecies=radamae&amp;subspeciesSearchType=equals&amp;resultRank=specimen"));
        assertFalse(TaxonPages.typeReviewHtml("", "species", null, "camponotus", "hova", "radamae", 2).contains("subspecies=radamae"));
        // nothing without such records, above species rank, or without a name
        assertEquals("", TaxonPages.typeReviewHtml("", "species", null, "a", "b", null, 0));
        assertEquals("", TaxonPages.typeReviewHtml("", "genus", null, "a", null, null, 5));
        assertEquals("", TaxonPages.typeReviewHtml("", "species", null, "a", " ", null, 5));
        // a code name with odd characters is escaped in the address
        assertTrue(TaxonPages.typeReviewHtml("", "species", null, "acropyga", "dimorpha-01 <x>", null, 1).contains("species=dimorpha-01+%3Cx%3E"));
    }
    /** "Type records flagged for review" (Brian Fisher, 2026-12-24 07:21): "show a separate line, 'Type records flagged
     *  for review', linked to those records. Not counted, no type mark." The red-flagged type specimen records of a
     *  species or subspecies; the link is a type search of the name that shows only red-flagged specimens. */
    public void testTypeRecordsFlaggedForReviewLine() {
        String html = TaxonPages.typeFlaggedHtml("https://x.org", "species", "myrmicinae", "bothriomyrmex", "flavus", null, 6);
        assertTrue(html, html.startsWith("<p id=\"type_flagged\""));
        assertTrue(html, html.contains("<b>Type records flagged for review:</b>"));
        assertTrue(html, html.contains(">6 type specimen records</a>"));
        assertTrue(html, html.contains("id=\"type_flagged_link\" rel=\"nofollow\" href=\"https://x.org/advancedSearch.do?searchMethod=advancedSearch&amp;advanced=true"
            + "&amp;types=on&amp;redFlagOption=only&amp;subfamily=myrmicinae&amp;subfamilySearchType=equals&amp;genus=bothriomyrmex&amp;genusSearchType=equals&amp;species=flavus&amp;speciesSearchType=equals&amp;subspecies=none&amp;subspeciesSearchType=equals&amp;resultRank=specimen&amp;output=list\""));
        assertTrue(html, html.contains("(red-flagged; not counted as a type)"));
        assertFalse("the flagged line is not the type mark", html.contains("has_type_status_icon"));
        assertFalse("it is not the review line of group C", html.contains("Type status requires review") || html.contains("typeCategory"));
        assertTrue(TaxonPages.typeFlaggedHtml("", "species", null, "a", "b", null, 1).contains(">1 type specimen record</a>"));
        String sub = TaxonPages.typeFlaggedHtml("", "subspecies", null, "camponotus", "hova", "radamae", 2);
        assertTrue(sub, sub.contains("&amp;subspecies=radamae&amp;subspeciesSearchType=equals&amp;resultRank=specimen"));
        assertEquals("", TaxonPages.typeFlaggedHtml("", "species", null, "a", "b", null, 0));
        assertEquals("", TaxonPages.typeFlaggedHtml("", "genus", null, "a", null, null, 5));
        assertEquals("", TaxonPages.typeFlaggedHtml("", "species", null, "a", " ", null, 5));
        assertTrue(TaxonPages.typeFlaggedHtml("", "species", null, "acropyga", "dimorpha-01 <x>", null, 1).contains("species=dimorpha-01+%3Cx%3E"));
        // the records behind it: any type designation (A, B or C) that is red-flagged
        String sql = org.calacademy.antweb.TypeStatus.flaggedSql("specimen");
        assertTrue(sql, sql.contains("specimen.flag = 'red'") && sql.contains("in ('A', 'B', 'C')"));
    }

    /** Joe MacGown's 952 hybrids, 26 Dec 2026: his specimen pages said "Note: Not a Valid Taxon Name" in red. */
    public void testSpecimenPageSaysWhatKindOfNameItHas() {
        String hybrid = TaxonPages.specimenNameNoteHtml(TaxonPages.nameNoteHtml(
            TaxonPages.nameKind("indetermined", "myrmicinaesolenopsis invicta_x_richteri", false), "species", "Solenopsis invicta x richteri", "indetermined", null));
        assertTrue(hybrid, hybrid.contains("Identified as a hybrid of two species. The specimen counts for the genus, not as a species."));
        // from a specimen itself, as the page has it: its own pretty name is in capitals, and the note missed the hybrid (26 Dec 2026)
        Specimen specimen = new Specimen();
        specimen.setRank("specimen");
        specimen.setSubfamily("myrmicinae");
        specimen.setGenus("solenopsis");
        specimen.setSpecies("invicta_x_richteri");
        specimen.setStatus("indetermined");
        assertEquals("Solenopsis invicta x richteri", TaxonPages.noteName(specimen));
        String page = TaxonPages.specimenNameNoteHtml(TaxonPages.nameNoteHtml(
            TaxonPages.nameKind(specimen), TaxonPages.noteRank(specimen), TaxonPages.noteName(specimen), specimen.getStatus(), null));
        assertTrue(page, page.contains("Identified as a hybrid of two species."));
        String indet = TaxonPages.specimenNameNoteHtml(TaxonPages.nameNoteHtml(TaxonPages.NAME_INDET, "species", "Solenopsis (indet)", "indetermined", null));
        assertTrue(indet, indet.contains(">Identified to genus only.<"));
        String morpho = TaxonPages.specimenNameNoteHtml(TaxonPages.nameNoteHtml(TaxonPages.NAME_MORPHO, "species", "Forelius mem_sp1", "morphotaxon", null));
        assertTrue(morpho, morpho.contains("an undescribed species under a working code name"));
        assertNull(TaxonPages.specimenNameNoteHtml(null));
    }

    /** A page is named as the button that opens it (the Navigator, 27 Dec 2026): "Maps by species" opened "Map
     *  Comparison", "Species" opened "Browsing genus ...", "Field guide" a page that did not name its taxon. */
    public void testPagesAreNamedAsTheirButtons() {
        assertEquals("Maps by species of genus Mystrium", TaxonPages.mapsByHeading("Species", "genus", "Mystrium"));
        assertEquals("Maps by genus of subfamily Dorylinae", TaxonPages.mapsByHeading("Genera", "subfamily", "Dorylinae"));
        assertEquals("Species of genus Mystrium in All AntWeb", TaxonPages.listTitle("genus", "Mystrium", "All AntWeb"));
        assertEquals("Genera of subfamily Dorylinae in Comoros", TaxonPages.listTitle("subfamily", "Dorylinae", "Comoros"));
        assertEquals("Specimens of species Mystrium rogeri in All AntWeb", TaxonPages.listTitle("species", "Mystrium rogeri", "All AntWeb"));
        assertEquals("Specimens of subspecies Ochetellus itoi abbotti", TaxonPages.listTitle("subspecies", "Ochetellus itoi abbotti", null));
        assertEquals("Field Guide for Species of Genus Mystrium in Comoros - AntWeb", TaxonPages.fieldGuideTitle("for Species of Genus Mystrium  in Comoros"));
        assertEquals("Field Guide - AntWeb", TaxonPages.fieldGuideTitle(null));
    }
    public void testTheOldOverviewGoesToTheImagesTab() {
        // D-739 (Brian Fisher, 29 Dec 2026): the old address opens the Images tab of the same taxon
        assertEquals("images.do?subfamily=dorylinae&genus=eburopone&rank=genus",
                TaxonPages.imagesTabOfOldOverview("subfamily=dorylinae&genus=eburopone&rank=genus&pr=d"));
        assertEquals("images.do?genus=mystrium&rank=genus&countryName=Madagascar",
                TaxonPages.imagesTabOfOldOverview("pr=i&genus=mystrium&rank=genus&countryName=Madagascar"));
        assertEquals("images.do", TaxonPages.imagesTabOfOldOverview(null));
        assertTrue(TaxonPages.oldOverviewGoesToImagesTab(null, null));
        assertTrue(TaxonPages.oldOverviewGoesToImagesTab(null, new String[0]));
        assertFalse(TaxonPages.oldOverviewGoesToImagesTab("h", null));           // the old one-view page
        assertFalse(TaxonPages.oldOverviewGoesToImagesTab(null, new String[] {"a"}));
    }
}
