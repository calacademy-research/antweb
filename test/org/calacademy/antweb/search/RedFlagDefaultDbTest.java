package test.org.calacademy.antweb.search;

import java.sql.Connection;
import java.util.ArrayList;
import java.util.List;

import junit.framework.TestCase;

import org.calacademy.antweb.home.SpecimenDb;
import org.calacademy.antweb.search.AdvancedSearch;
import org.calacademy.antweb.search.FieldValues;
import org.calacademy.antweb.search.ResultItem;

import test.org.calacademy.antweb.util.NumbersTestDb;

import static test.org.calacademy.antweb.util.NumbersTestDb.exec;

/**
 * Brian Fisher, 23 Dec 2026: "the new search page leaves out red-flagged specimens by default, in every view, count,
 * suggestion number, map and download. This is my 30 October rule: a red-flagged specimen never counts, in any view,
 * on any list. When some are left out, say so in one line with a link, for example '12 red-flagged specimens not
 * shown: show them.' When shown, each row is marked as red-flagged. A pasted list of specimen codes always shows
 * every code, with red-flagged ones marked."
 *
 * With a database (the numbers fixture's tables, MySQL): six ants of genus Pheidole collected by "R. Flagg", two of
 * them red-flagged, and one ant by another collector that no search here finds. The search of the search page
 * (FieldValues.formSearch, the red flag option the classic form sends: "exclude") finds four; the number left out
 * is the difference to the same search with red-flagged specimens included; the rows of the search with them shown
 * say which are red-flagged; a list of codes finds every code.
 */
public class RedFlagDefaultDbTest extends TestCase {

    private Connection connection;

    private void specimen(String code, String flag, String collector) throws Exception {
        exec(connection, "insert into specimen (code, taxon_name, status, country, family, subfamily, genus, species, flag, collectedby)"
            + " values ('" + code + "', 'myrmicinaepheidole a', 'valid', 'Madagascar', 'formicidae', 'myrmicinae', 'pheidole', 'a', "
            + (flag == null ? "null" : "'" + flag + "'") + ", '" + collector + "')");
    }

    protected void setUp() throws Exception {
        connection = NumbersTestDb.connect();
        NumbersTestDb.create(connection);
        // the columns the rows of the specimen list read (AdvancedSearch.FIELD_LIST), as ImagedSpeciesAgreeDbTest adds them
        exec(connection, "alter table specimen add column type_status varchar(64), add column toc varchar(64), add column adm2 varchar(64),"
            + " add column localityname varchar(64), add column life_stage varchar(64), add column subcaste varchar(64), add column medium varchar(64),"
            + " add column specimennotes varchar(64), add column created datetime, add column habitat varchar(64), add column microhabitat varchar(64),"
            + " add column collectedby varchar(64), add column datecollectedstart date, add column determinedby varchar(64), add column method varchar(64),"
            + " add column dnaextractionnotes varchar(64), add column locatedat varchar(64), add column elevation varchar(20), add column decimal_longitude decimal(10, 6)");
        for (int i = 1; i <= 4; i++) specimen("rf" + i, null, "R. Flagg");
        specimen("rf5", "red", "R. Flagg");
        specimen("rf6", "RED", "R. Flagg");     // MySQL compares without case, as SpecimenDb.notRedFlagged does
        specimen("rf7", null, "S. Else");
        FieldValues.populate(connection);
    }

    protected void tearDown() throws Exception {
        if (connection != null) connection.close();
    }

    /** The search the search page starts for collector "R. Flagg", with the red flag option given (null: the page's own). */
    private AdvancedSearch flagg(String redFlagOption) {
        AdvancedSearch search = FieldValues.formSearch(FieldValues.FORM_FAMILY);
        search.setIsIgnoreInsufficientCriteria(false);
        search.setCollectedBy("R. Flagg");
        search.setCollectedBySearchType(FieldValues.FORM_MATCH);
        if (redFlagOption != null) search.setRedFlagOption(redFlagOption);
        search.setConnection(connection);
        return search;
    }

    public void testTheSearchPageLeavesRedFlaggedSpecimensOutByTheClassicFormsOption() throws Exception {
        assertEquals("the search page sends what the classic form sends", SpecimenDb.FLAG_EXCLUDE, FieldValues.FORM_RED_FLAG);
        assertEquals(SpecimenDb.FLAG_EXCLUDE, FieldValues.formSearch(FieldValues.FORM_FAMILY).getRedFlagOption());
        assertEquals(4, flagg(null).countPaged());
        assertEquals(6, flagg(SpecimenDb.FLAG_INCLUDE).countPaged());
        // the species of the search and its rows follow the same search
        assertEquals(4, flagg(null).getPage(" sp.code", 50, 0).size());
    }

    public void testTheNumberLeftOutIsTheDifferenceToTheSearchWithThemShown() throws Exception {
        assertEquals(flagg(SpecimenDb.FLAG_INCLUDE).countPaged() - flagg(null).countPaged(), flagg(null).countRedFlaggedNotShown());
        assertEquals(2, flagg(null).countRedFlaggedNotShown());
        assertEquals("shown: none is left out", 0, flagg(SpecimenDb.FLAG_INCLUDE).countRedFlaggedNotShown());
        assertEquals("only red-flagged: none is left out", 0, flagg(SpecimenDb.FLAG_ONLY).countRedFlaggedNotShown());
        // a search without a red-flagged specimen
        AdvancedSearch other = flagg(null);
        other.setCollectedBy("S. Else");
        assertEquals(1, other.countPaged());
        assertEquals(0, other.countRedFlaggedNotShown());
        // with another criterion: Images only (no specimen of the collector has an image)
        AdvancedSearch imaged = flagg(null);
        imaged.setImagesOnly("on");
        assertEquals(0, imaged.countRedFlaggedNotShown());
    }

    public void testShownRowsSayWhichAreRedFlagged() throws Exception {
        List<String> red = new ArrayList<>(), all = new ArrayList<>();
        for (ResultItem row : flagg(SpecimenDb.FLAG_INCLUDE).getPage(" sp.code", 50, 0)) {
            all.add(row.getCode());
            if (row.isRedFlagged()) red.add(row.getCode());
        }
        assertEquals(List.of("rf1", "rf2", "rf3", "rf4", "rf5", "rf6"), all);
        assertEquals(List.of("rf5", "rf6"), red);
        assertEquals(java.util.Set.of("rf5", "rf6"), flagg(null).redFlaggedAmong(all));
        assertTrue(flagg(null).redFlaggedAmong(new ArrayList<>()).isEmpty());
    }

    /** A pasted list of specimen codes always shows every code; none is "not shown". One code alone is a search like
     *  any other. "Is none of" a list is not a list of codes to show. */
    public void testAListOfSpecimenCodesFindsEveryCode() throws Exception {
        AdvancedSearch list = FieldValues.formSearch(FieldValues.FORM_FAMILY);
        list.setSpecimenCode("rf1\nrf5 rf6, nosuchcode");
        list.setSpecimenCodeSearchType("equals");
        list.setConnection(connection);
        assertTrue(list.isSpecimenCodeList());
        assertEquals(3, list.countPaged());
        assertEquals(0, list.countRedFlaggedNotShown());
        int marked = 0;
        for (ResultItem row : list.getPage(" sp.code", 50, 0)) if (row.isRedFlagged()) ++marked;
        assertEquals(2, marked);

        AdvancedSearch one = FieldValues.formSearch(FieldValues.FORM_FAMILY);
        one.setSpecimenCode("rf5");
        one.setSpecimenCodeSearchType("equals");
        one.setConnection(connection);
        assertFalse(one.isSpecimenCodeList());
        assertEquals(0, one.countPaged());
        assertEquals(1, one.countRedFlaggedNotShown());

        AdvancedSearch none = flagg(null);
        none.setSpecimenCode("rf1 rf2");
        none.setSpecimenCodeSearchType("notEquals");
        assertFalse(none.isSpecimenCodeList());
        assertEquals("rf3 and rf4", 2, none.countPaged());
        assertEquals(2, none.countRedFlaggedNotShown());
    }

    private AdvancedSearch pasted(String codes) {
        AdvancedSearch list = FieldValues.formSearch(FieldValues.FORM_FAMILY);
        list.setSpecimenCode(codes);
        list.setSpecimenCodeSearchType("equals");
        list.setConnection(connection);
        return list;
    }

    private static List<String> codes(List<ResultItem> rows) {
        List<String> codes = new ArrayList<>();
        for (ResultItem row : rows) codes.add(row.getCode());
        return codes;
    }

    /** 29 Dec 2026: pasted codes keep their order until a Sort is chosen, over the pages too. Case and a code pasted
     *  twice do not matter; a code that finds nothing moves no other; a quote in a code is only a character. */
    public void testPastedCodesKeepTheirOrderUntilASortIsChosen() throws Exception {
        AdvancedSearch list = pasted("rf5\nnosuchcode RF1\trf3, rf5\no'code rf2");
        String order = list.pageOrder("pasted", null);
        assertEquals(List.of("rf5", "rf1", "rf3", "rf2"), codes(list.getPage(order, 50, 0)));
        assertEquals("the second page goes on where the first ended", List.of("rf3", "rf2"), codes(list.getPage(order, 2, 2)));
        assertEquals("the arrow turns it round", List.of("rf2", "rf3", "rf1", "rf5"), codes(list.getPage(list.pageOrder("pasted", "down"), 50, 0)));
        assertEquals("a chosen sort", List.of("rf1", "rf2", "rf3", "rf5"), codes(list.getPage(list.pageOrder("code", null), 50, 0)));
        // not a list of codes: no pasted order
        assertEquals(org.calacademy.antweb.search.SearchPaging.orderBy("taxonname", null), pasted("rf5").pageOrder("pasted", null));
    }

    /** The rule of 23 Dec 2026, 09:06: the number beside a suggestion is the number of results of the search it opens. */
    public void testTheNumberBesideASuggestionLeavesThemOutAsItsSearchDoes() throws Exception {
        List<FieldValues.Value> found = FieldValues.find("collectedBy", "flagg");
        assertEquals(1, found.size());
        assertEquals(flagg(null).countPaged(), found.get(0).count);
        assertEquals(4, found.get(0).count);
    }

    /** The full search (Species list, its download, the summary) reads the red flag too: before, only the paged list did,
     *  so a red-flagged holotype counted as a type there (review of #532, 24 Dec 2026). */
    public void testTheFullSearchKnowsWhichSpecimensAreRedFlaggedAndCountsNoneOfThemAsAType() throws Exception {
        exec(connection, "update specimen set type_status = 'paratype' where code = 'rf1'");
        exec(connection, "update specimen set type_status = 'holotype' where code in ('rf5', 'rf6')");
        List<String> red = new ArrayList<>();
        ArrayList<ResultItem> rows = flagg(SpecimenDb.FLAG_INCLUDE).getResults();
        for (ResultItem row : rows) if (row.isRedFlagged()) red.add(row.getCode());
        java.util.Collections.sort(red);
        assertEquals(6, rows.size());
        assertEquals(List.of("rf5", "rf6"), red);
        ResultItem name = new ResultItem();
        name.setFullName(rows.get(0).getFullName());
        org.calacademy.antweb.search.TaxonTable.Row row = org.calacademy.antweb.search.TaxonTable.rows(rows, List.of(name), "species").get(0);
        assertEquals(6, row.specimens);
        assertEquals("the paratype only", 1, row.types);
    }

    private void type(String code, String subfamily, String species, String subspecies, String typeStatus, String flag) throws Exception {
        exec(connection, "insert into specimen (code, taxon_name, status, country, family, subfamily, genus, species, subspecies, flag, type_status) values ('"
            + code + "', '" + subfamily + "pheidole " + species + (subspecies == null ? "" : " " + subspecies) + "', 'valid', 'Madagascar', 'formicidae', '"
            + subfamily + "', 'pheidole', '" + species + "', " + (subspecies == null ? "null" : "'" + subspecies + "'") + ", "
            + (flag == null ? "null" : "'" + flag + "'") + ", '" + typeStatus + "')");
    }

    /** The codes a link of a species page finds: its address is read back as the search reads it. */
    private List<String> found(String html) throws Exception {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("advancedSearch\\.do\\?([^\"]*)\"").matcher(html);
        assertTrue(html, m.find());
        AdvancedSearch search = new AdvancedSearch();
        for (String pair : m.group(1).replace("&amp;", "&").split("&")) {
            String[] kv = pair.split("=", 2);
            String v = java.net.URLDecoder.decode(kv[1], java.nio.charset.StandardCharsets.UTF_8);
            switch (kv[0]) {
                case "genus": search.setGenus(v); break;
                case "genusSearchType": search.setGenusSearchType(v); break;
                case "subfamily": search.setSubfamily(v); break;
                case "subfamilySearchType": search.setSubfamilySearchType(v); break;
                case "species": search.setSpecies(v); break;
                case "speciesSearchType": search.setSpeciesSearchType(v); break;
                case "subspecies": search.setSubspecies(v); break;
                case "subspeciesSearchType": search.setSubspeciesSearchType(v); break;
                case "types": search.setTypes(v); break;
                case "typeCategory": search.setTypeCategory(v); break;
                case "redFlagOption": search.setRedFlagOption(v); break;
                case "searchMethod": case "advanced": case "resultRank": case "output": break;
                default: fail("a parameter this test does not know: " + kv[0]);
            }
        }
        search.setConnection(connection);
        List<String> codes = new ArrayList<>();
        for (ResultItem row : search.getPage(" sp.code", 200, 0)) codes.add(row.getCode());
        assertEquals(codes.size(), search.countPaged());
        return codes;
    }

    private List<String> counted(String taxonName, String condition) throws Exception {
        List<String> codes = new ArrayList<>();
        try (java.sql.Statement st = connection.createStatement();
             java.sql.ResultSet rs = st.executeQuery("select code from specimen where taxon_name = '" + taxonName + "' and " + condition + " order by code")) {
            while (rs.next()) codes.add(rs.getString(1));
        }
        return codes;
    }

    /**
     * "Type status requires review" and "Type records flagged for review" of a species or subspecies page: the link
     * lists exactly the records the line counts (those filed under the name itself: Species.setTypes). A species' link
     * leaves out its subspecies, a genus of the same name in another subfamily, and in the first line the red-flagged.
     */
    public void testTheTypeLinesOfASpeciesPageListExactlyTheRecordsTheyCount() throws Exception {
        type("tc1", "myrmicinae", "t", null, "cotype", null);
        type("tc2", "myrmicinae", "t", null, "possibly syntype", null);
        type("tc3", "myrmicinae", "t", null, "cotype", "red");
        type("tc4", "myrmicinae", "t", "s", "cotype", null);
        type("tc5", "ponerinae", "t", null, "cotype", null);
        type("ta1", "myrmicinae", "t", null, "holotype", null);
        type("ta2", "myrmicinae", "t", null, "holotype", "red");
        type("ta3", "myrmicinae", "t", "s", "holotype", "red");
        type("ta4", "ponerinae", "t", null, "holotype", "red");
        type("te1", "myrmicinae", "t", "", "cotype", null);      // an empty subspecies is no subspecies
        String t = "myrmicinaepheidole t";
        String review = org.calacademy.antweb.TypeStatus.reviewSql("specimen"), flagged = org.calacademy.antweb.TypeStatus.flaggedSql("specimen");
        exec(connection, "update specimen set taxon_name = '" + t + "' where code = 'te1'");
        assertEquals(List.of("tc1", "tc2", "te1"), counted(t, review));
        assertEquals(counted(t, review), found(org.calacademy.antweb.TaxonPages.typeReviewHtml("", "species", "myrmicinae", "pheidole", "t", null, 3)));
        assertEquals(List.of("ta2", "tc3"), counted(t, flagged));
        assertEquals(counted(t, flagged), found(org.calacademy.antweb.TaxonPages.typeFlaggedHtml("", "species", "myrmicinae", "pheidole", "t", null, 2)));
        assertEquals(List.of("tc4"), counted(t + " s", review));
        assertEquals(counted(t + " s", review), found(org.calacademy.antweb.TaxonPages.typeReviewHtml("", "subspecies", "myrmicinae", "pheidole", "t", "s", 1)));
        assertEquals(List.of("ta3"), counted(t + " s", flagged));
        assertEquals(counted(t + " s", flagged), found(org.calacademy.antweb.TaxonPages.typeFlaggedHtml("", "subspecies", "myrmicinae", "pheidole", "t", "s", 1)));
    }

    /** D-710: a type search whose filters leave the types out says how many AntWeb has, red-flagged ones included. */
    public void testTheTypesOfANameAreCountedWhateverTheOtherFieldsSay() throws Exception {
        exec(connection, "alter table specimen add column original_taxon_name varchar(128)");
        exec(connection, "alter table taxon add column subspecies varchar(64)");
        exec(connection, "update specimen set type_status = 'holotype of Pheidole a Forel, 1900' where code = 'rf1'");
        exec(connection, "update specimen set type_status = 'paratype of Pheidole a Forel, 1900' where code = 'rf5'");
        exec(connection, "update specimen set type_status = 'holotype of Pheidole b Forel, 1900' where code = 'rf7'");
        exec(connection, "update specimen set type_status = 'possibly holotype of Pheidole a Forel, 1900' where code = 'rf2'");
        assertEquals("counted, requires review, red-flagged", "[1, 1, 1]", java.util.Arrays.toString(org.calacademy.antweb.search.TypesNote.recorded(connection, "Pheidole a")));
        assertEquals("[0, 0, 0]", java.util.Arrays.toString(org.calacademy.antweb.search.TypesNote.recorded(connection, "Pheidole c")));
    }
}
