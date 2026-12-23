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

    /** The rule of 23 Dec 2026, 09:06: the number beside a suggestion is the number of results of the search it opens. */
    public void testTheNumberBesideASuggestionLeavesThemOutAsItsSearchDoes() throws Exception {
        List<FieldValues.Value> found = FieldValues.find("collectedBy", "flagg");
        assertEquals(1, found.size());
        assertEquals(flagg(null).countPaged(), found.get(0).count);
        assertEquals(4, found.get(0).count);
    }
}
