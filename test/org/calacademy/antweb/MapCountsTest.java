package test.org.calacademy.antweb;

import java.util.ArrayList;
import java.util.List;

import junit.framework.TestCase;

import org.calacademy.antweb.MapCounts;
import org.calacademy.antweb.MapLinks;
import org.calacademy.antweb.TaxonPages;
import org.calacademy.antweb.search.PlaceRows;
import org.calacademy.antweb.search.ResultItem;

/**
 * The numbers over every map (Brian Fisher, 27 Dec 2026, D-719): specimens, unique map points, specimens without
 * coordinates, recorded localities, counted by one rule; and the lists of localities and collections, whose rows are
 * those numbers. No database, no server settings.
 */
public class MapCountsTest extends TestCase {

    private static final String DOT = " \u00b7 ";

    /** specimens at points at localities, the last `without` specimens without coordinates. */
    public static MapCounts counts(int specimens, int points, int without, int localities) {
        MapCounts c = new MapCounts();
        for (int i = 0; i < specimens; i++) {
            boolean located = i < specimens - without;
            float at = located ? 1 + (i % points) * 0.001f : 0;
            c.add("L" + (i % Math.max(1, localities)), null, null, null, at, located ? 5f : 0f);
        }
        return c;
    }

    public void testTheTwoLines() {
        MapCounts c = counts(1404, 302, 17, 333);
        assertEquals("1,404 specimens" + DOT + "302 unique map points" + DOT + "17 specimens without coordinates", c.pointsLine());
        assertEquals("333 recorded localities", c.localitiesLine());
        assertEquals(c.pointsLine() + "\n333 recorded localities", c.text("", null));
        assertEquals("26 species: " + c.pointsLine() + "\n333 recorded localities. One dot per map point.", c.text("26 species: ", "One dot per map point."));
        assertEquals("1 specimen" + DOT + "1 unique map point\n1 recorded locality", counts(1, 1, 0, 1).text("", ""));
        assertEquals("2 specimens" + DOT + "1 unique map point" + DOT + "1 specimen without coordinates", counts(2, 1, 1, 1).pointsLine());
    }

    /** Brian's rules: one code one locality; codes are never merged; without a code the name within its place. */
    public void testWhatIsOneLocalityAndOnePoint() {
        MapCounts c = new MapCounts();
        // three codes with one name and, two of them, one pair of coordinates: three localities, two points
        c.add("BLF1", "Ankerana", "Madagascar", "Toamasina", 48.8f, -18.4f);
        c.add("BLF2", "Ankerana", "Madagascar", "Toamasina", 48.8f, -18.4f);
        c.add("BLF3", "Ankerana", "Madagascar", "Toamasina", 48.81f, -18.41f);
        assertEquals(3, c.localities()); assertEquals(2, c.points());
        // the same code in another case, and with other coordinates: no new locality, a new point
        c.add("blf1", "Ankerana forest", "Madagascar", "Toamasina", 48.9f, -18.5f);
        assertEquals(3, c.localities()); assertEquals(3, c.points());
        // no code: the name within its country and adm1
        c.add(null, "Camp 1", "Madagascar", "Toamasina", 0f, 0f);
        c.add("", "camp 1 ", "Madagascar", "Toamasina", 0f, 0f);
        c.add(null, "Camp 1", "Kenya", "Coast", 0f, 0f);
        assertEquals(5, c.localities());
        // neither: no recorded locality; half a pair of coordinates is none
        c.add(null, null, "Kenya", null, 39f, 0f);
        c.add("null", " ", "Kenya", null, 0f, 0f);
        assertEquals(5, c.localities()); assertEquals(3, c.points());
        assertEquals(9, c.specimens()); assertEquals(5, c.without());
    }

    /** No specimen has a locality: no second line. */
    /** D-NUM-11, used by the map page of one specimen (D-753): an exact 0 in either of the two is no coordinates. */
    public void testLocated() {
        assertTrue(MapCounts.located(47.5f, -18.9f));
        assertFalse(MapCounts.located(0f, 0f));
        assertFalse(MapCounts.located(47.5f, 0f));
        assertFalse(MapCounts.located(0f, -18.9f));
    }

    public void testNoLocality() {
        MapCounts c = new MapCounts();
        c.add(null, null, null, null, 1f, 1f);
        assertNull(c.localitiesLine());
        assertEquals("1 specimen" + DOT + "1 unique map point", c.text("", null));
        assertEquals("1 specimen" + DOT + "1 unique map point\nOne dot per map point.", c.text("", "One dot per map point."));
    }

    public void testAMapThatCannotDrawEveryPointSaysSo() {
        assertEquals("", MapCounts.cutNote(302, 302, true));
        assertEquals("The map shows 5,000 of the 5,167 map points, an even sample (the most it can draw), so empty areas may still have records.", MapCounts.cutNote(5000, 5167, true));
        assertEquals("The map shows 8,000 of the 9,000 map points, the first by species name (the most it can draw); narrow the search to see the others.", MapCounts.cutNote(8000, 9000, false));
        assertEquals(counts(1404, 302, 17, 333).text("", null), TaxonPages.mapSummary(counts(1404, 302, 17, 333), 302));
        assertTrue(TaxonPages.mapSummary(counts(9000, 5167, 0, 6000), 5000).endsWith("\n6,000 recorded localities. " + MapCounts.cutNote(5000, 5167, true)));
        assertTrue(TaxonPages.mapSummary(counts(3, 1, 3, 2), 0).endsWith("2 recorded localities. None has coordinates, so there is no map."));
    }

    public void testHtml() {
        String html = MapCounts.html(counts(1404, 302, 17, 333).text("", null), "/advancedSearch.do?genus=Eburopone&coordinates=none");
        assertTrue(html, html.startsWith("1,404 specimens" + DOT + "302 unique map points" + DOT + "<a id=\"map_without\""));
        assertTrue(html, html.contains("genus=Eburopone&amp;coordinates=none\">17 specimens without coordinates</a><span class=\"map_localities\""));
        assertTrue(html, html.endsWith(">333 recorded localities</span>"));
        // a map stored before (one line), or none, is as it was
        assertEquals("239 specimens at 5 localities", MapCounts.html("239 specimens at 5 localities", null));
        assertEquals("", MapCounts.html(null, "x"));
    }

    /** The search with the same specimens as a taxon's map. */
    public void testSearchOfATaxonsMap() {
        String genus = MapLinks.taxonQuery("dorylinae", "eburopone", null, null, null, null);
        assertTrue(genus, genus.endsWith("&subfamilySearchType=equals&subfamily=dorylinae&genusSearchType=equals&genus=eburopone"));
        assertTrue("red-flagged specimens are not in the numbers", genus.contains("&redFlagOption=exclude&"));
        String species = MapLinks.taxonQuery("dorylinae", "eburopone", "easoana", "", "Madagascar", "Toamasina");
        assertTrue(species, species.endsWith("&genusSearchType=equals&genus=eburopone&speciesSearchType=equals&species=easoana&country=Madagascar&adm1=Toamasina"));
        assertTrue(MapLinks.taxonQuery("dorylinae", null, null, null, "Kenya", null).endsWith("&subfamilySearchType=equals&subfamily=dorylinae&country=Kenya"));
        assertNull(MapLinks.taxonQuery(null, "", null, null, null, null));
        String without = MapLinks.withoutHref("genus=x&coordinates=none");
        assertEquals(1, without.split("coordinates=none", -1).length - 1);
        assertTrue(MapLinks.withoutHref("coordinates=none&genus=x").endsWith("?&genus=x&coordinates=none&resultRank=specimen&output=list"));
        assertNull(MapLinks.withoutHref(null));
        assertTrue(MapLinks.html(null).contains("howAntWebCounts.do#map"));
        assertFalse(MapLinks.html(null).contains("output=localities"));
        assertTrue(MapLinks.html(genus).contains("output=localities"));
    }

    private static ResultItem row(String code, String locality, String name, String collection, float lat, float lon) {
        ResultItem item = new ResultItem();
        item.setCode(code); item.setLocalityCode(locality); item.setLocalityName(name); item.setCollectionCode(collection);
        item.setCountry("Madagascar"); item.setDecimalLatitude(lat); item.setDecimalLongitude(lon);
        return item;
    }

    /** The dots of a map by locality: a locality whose first specimen has no coordinates is on the map (until 27 Dec 2026
     *  it was left out), and one with two pairs of coordinates has two dots. */
    public void testDotsOfAMapByLocality() {
        List<ResultItem> rows = new ArrayList<>();
        rows.add(row("a1", "L1", "Ankerana", "C1", 0f, 0f));
        rows.add(row("a2", "L1", "Ankerana", "C1", -18.5f, 48.5f));
        rows.add(row("a3", "l1", "Ankerana", "C1", -18.5f, 48.5f));
        rows.add(row("a4", "L1", "Ankerana", "C1", -18.6f, 48.5f));
        rows.add(row("a5", "L2", "Ankerana", "C1", -18.6f, 48.5f));
        assertEquals(List.of("a2", "a4", "a5"), org.calacademy.antweb.search.MapResultsAction.getLocalitiesFromSpecimens(null, rows));
        assertEquals(List.of("a4"), org.calacademy.antweb.search.MapResultsAction.getLocalitiesFromSpecimens(new ArrayList<>(List.of("a1", "a4")), rows));
        // no coordinates at all: one specimen, so the map can say so
        assertEquals(List.of("a1"), org.calacademy.antweb.search.MapResultsAction.getLocalitiesFromSpecimens(new ArrayList<>(List.of("a1")), rows));
    }

    /** The line of a taxon's map: a map that draws every point says no more, one that cannot says so, one without a point has none. */
    public void testTheLineOfATaxonsMap() {
        MapCounts none = new MapCounts();
        none.add("L1", "Ankerana", "Madagascar", "Toamasina", 0f, 0f);
        assertTrue(TaxonPages.mapSummary(none, 0), TaxonPages.mapSummary(none, 0).contains("None has coordinates, so there is no map."));
        MapCounts two = new MapCounts();
        two.add("L1", "Ankerana", "Madagascar", "Toamasina", 48.5f, -18.5f);
        two.add("L2", "Ankerana", "Madagascar", "Toamasina", 48.6f, -18.5f);
        assertFalse(TaxonPages.mapSummary(two, 2).contains("None has coordinates"));
        assertFalse(TaxonPages.mapSummary(two, 1).equals(TaxonPages.mapSummary(two, 2)));
    }

    /** The lists have one row for each locality and collection the line counts. */
    public void testLocalitiesAndCollections() {
        List<ResultItem> rows = new ArrayList<>();
        rows.add(row("a1", "L1", "Ankerana", "C1", -18.5f, 48.5f));
        rows.add(row("a2", "L1", "Ankerana", "C2", -18.5f, 48.5f));
        rows.add(row("a3", "L2", "Ankerana", "C3", -18.5f, 48.5f));
        rows.add(row("a4", null, "Zombitse", null, 0f, 0f));
        rows.add(row("a5", null, null, "C3", 0f, 0f));
        PlaceRows localities = PlaceRows.of(rows, false);
        assertEquals(MapCounts.of(null, rows).localities(), localities.size());
        assertEquals("3 recorded localities" + DOT + "5 specimens" + DOT + "1 specimen without a locality code or name", localities.line());
        PlaceRows.Row first = localities.page(1).get(0);
        assertEquals("L1", first.code); assertEquals(2, first.specimens); assertEquals(2, first.collections.size());
        assertEquals("-18.5, 48.5", first.coordinates());
        assertEquals("none", localities.page(1).get(2).coordinates());
        PlaceRows collections = PlaceRows.of(rows, true);
        assertEquals("3 collections" + DOT + "5 specimens" + DOT + "1 specimen without a collection code", collections.line());
        assertEquals(1, collections.lastPage());
        assertEquals(3, collections.page(99).size());
        assertEquals(java.util.List.of("a1", "a3"), org.calacademy.antweb.search.MapResultsAction.getLocalitiesFromSpecimens(null, rows));
    }

    /** The specimen number of a row opens exactly its specimens, or has no link (reviewers, 27 Dec 2026: rows without a
     *  code and codes with a comma had none). */
    public void testTheSearchOfARow() {
        List<ResultItem> rows = new ArrayList<>();
        rows.add(row("a1", "L1", "Ankerana", "C1", 0f, 0f));
        rows.add(row("a2", "loc-18.9,47.5", "Mandraka", "C 2", 0f, 0f));
        rows.add(row("a3", null, "Zombitse, 5 km N", "C,3", 0f, 0f));
        rows.add(row("a4", null, "zombitse, 5 km N", "C,3", 0f, 0f));
        assertEquals(java.util.Map.of("localityCodeSearchType", "equals", "localityCode", "L1"), criteria(rows, false, "Ankerana"));
        // a comma separates codes and names in a search box: such a value goes in double quotes
        assertEquals("\"loc-18.9,47.5\"", criteria(rows, false, "Mandraka").get("localityCode"));
        assertEquals(java.util.Map.of("localityNameSearchType", "equals", "localityName", "\"Zombitse, 5 km N\""), criteria(rows, false, "Zombitse, 5 km N"));
        assertEquals("\"C,3\"", criteria(rows, true, "Zombitse, 5 km N").get("collectionCode"));
        assertNull("a code with a blank is read as two codes", criteria(rows, true, "Mandraka"));
    }

    /** A name that other specimens of the search have too: with its adm1 when that tells them apart, else no link. */
    public void testTheSearchOfARowWithoutACodeCountsOnlyItsOwn() {
        List<ResultItem> rows = new ArrayList<>();
        ResultItem here = row("a1", null, "La Reserve", null, 0f, 0f), there = row("a2", null, "La R\u00e9serve", null, 0f, 0f);
        here.setAdm1("Diana"); there.setAdm1("Sofia");
        rows.add(here); rows.add(there);
        assertEquals(java.util.Map.of("localityNameSearchType", "equals", "localityName", "La Reserve", "adm1", "Diana"), criteria(rows, false, "La Reserve"));
        ResultItem coded = row("a3", "L3", "la reserve", null, 0f, 0f);
        coded.setAdm1("Diana");
        rows.add(coded);
        assertNull("the search by name finds the locality with a code too", PlaceRows.of(rows, false).page(1).stream()
            .filter(r -> r.code.isEmpty() && "Diana".equals(r.adm1)).findFirst().get().criteria());
        List<ResultItem> odd = List.of(row("b1", null, "Camp \"A\", north", null, 0f, 0f));
        assertNull("a name with a double quote cannot be searched as it is", PlaceRows.of(odd, false).page(1).get(0).criteria());
    }

    /** A search cut at its limit holds only a part of the specimens: a name that is one row's here can be other
     *  localities' too beyond the cut, so a row without a code has no link; one with a code keeps it. */
    public void testTheSearchOfARowWhenTheSearchIsCut() {
        List<ResultItem> rows = List.of(row("a1", "L1", "Ankerana", null, 0f, 0f), row("a2", null, "Camp 1", null, 0f, 0f));
        for (PlaceRows.Row row : PlaceRows.of(rows, false, true).page(1)) {
            if (row.code.isEmpty()) assertNull("the name can be another locality's beyond the cut", row.criteria());
            else assertEquals("L1", row.criteria().get("localityCode"));
        }
        assertEquals("Camp 1", criteria(rows, false, "Camp 1").get("localityName"));
    }

    private static java.util.Map<String, String> criteria(List<ResultItem> rows, boolean byCollection, String name) {
        return PlaceRows.of(rows, byCollection).page(1).stream().filter(r -> name.equals(r.name)).findFirst().get().criteria();
    }
}
