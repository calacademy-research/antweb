package test.org.calacademy.antweb.home;

import java.sql.Connection;
import java.util.List;
import java.util.stream.Collectors;

import junit.framework.TestCase;

import org.calacademy.antweb.Collection;
import org.calacademy.antweb.Locality;
import org.calacademy.antweb.home.CollectionDb;
import org.calacademy.antweb.home.LocalityDb;
import org.calacademy.antweb.search.ResultItem;

import test.org.calacademy.antweb.util.NumbersTestDb;

import static test.org.calacademy.antweb.util.NumbersTestDb.exec;

/**
 * The locality page and the collection page count no red-flagged specimen and say how many there are (D-NUM-6; found on
 * 28 Dec 2026: a locality page said 464 and the list of localities 461). With a database (MySQL), one locality LOC1:
 * collection COL1 with three specimens, one of them red-flagged; COL2 with one, red-flagged; one specimen without a
 * collection code. A specimen with two images is one specimen. LOC2 has nothing red-flagged.
 */
public class CollectingSiteRedFlagDbTest extends TestCase {

    private Connection connection;

    private void specimen(String code, String flag, String collection, String locality) throws Exception {
        exec(connection, "insert into specimen (code, taxon_name, status, country, family, subfamily, genus, species, flag, collectioncode, localitycode, localityname)"
            + " values ('" + code + "', 'myrmicinaepheidole a', 'valid', 'Madagascar', 'formicidae', 'myrmicinae', 'pheidole', 'a', "
            + (flag == null ? "null" : "'" + flag + "'") + ", " + (collection == null ? "null" : "'" + collection + "'") + ", '" + locality + "', 'Site of " + locality + "')");
    }

    protected void setUp() throws Exception {
        connection = NumbersTestDb.connect();
        NumbersTestDb.create(connection);
        // the columns the two pages read and the fixture does not have
        exec(connection, "alter table specimen add column type_status varchar(64), add column adm2 varchar(64), add column localityname varchar(64),"
            + " add column other varchar(64), add column habitat varchar(64), add column microhabitat varchar(64), add column method varchar(64),"
            + " add column collectedby varchar(64), add column collectionnotes varchar(64), add column localitynotes varchar(64),"
            + " add column determinedby varchar(64), add column dnaextractionnotes varchar(64), add column datecollectedstart date,"
            + " add column datecollectedend date, add column elevation varchar(20), add column elevationmaxerror varchar(20),"
            + " add column latlonmaxerror varchar(20), add column decimal_longitude decimal(10, 6)");
        specimen("rf1", null, "COL1", "LOC1");
        specimen("rf2", "", "COL1", "LOC1");
        specimen("rf3", "red", "COL1", "LOC1");
        specimen("rf4", "RED", "COL2", "LOC1");   // MySQL compares without case, as SpecimenDb.redFlagged does
        specimen("rf5", null, null, "LOC1");
        specimen("rf6", null, "COL3", "LOC2");
        exec(connection, "insert into image (id, image_of_id, shot_type) values (901, 'rf1', 'h'), (902, 'rf1', 'l'), (903, 'rf3', 'h'), (904, 'rf3', 'p')");
    }

    protected void tearDown() throws Exception {
        if (connection != null) connection.close();
    }

    public void testALocalityCountsNoRedFlaggedSpecimenAndSaysHowManyThereAre() throws Exception {
        Locality locality = new LocalityDb(connection).getLocalityByCode("LOC1");
        assertEquals(3, locality.getSpecimenCount());
        assertEquals(2, locality.getRedFlagged());
        // its table: COL2 has only a red-flagged specimen, so no row; the numbers of the rows leave them out too
        List<Collection> rows = locality.getCollections();
        assertEquals(List.of("COL1"), rows.stream().map(Collection::getCode).collect(Collectors.toList()));
        assertEquals(2, rows.get(0).getSpecimenCount());

        Locality none = new LocalityDb(connection).getLocalityByName("Site of LOC2");
        assertEquals(1, none.getSpecimenCount());
        assertEquals(0, none.getRedFlagged());
    }

    public void testACollectionSaysHowManyAreRedFlaggedAndLeavesThemOut() throws Exception {
        Collection collection = new CollectionDb(connection).getCollection("COL1");
        assertEquals("two images are not two specimens", 1, collection.getRedFlagged());
        assertEquals(3, collection.getResults().size());
        collection.leaveOutRedFlagged();
        assertEquals(List.of("rf1", "rf2"), collection.getResults().stream().map(ResultItem::getCode).sorted().collect(Collectors.toList()));
        assertEquals("the page still says how many", 1, collection.getRedFlagged());

        Collection onlyRed = new CollectionDb(connection).getCollection("COL2");
        onlyRed.leaveOutRedFlagged();
        assertEquals(0, onlyRed.getResults().size());
        assertEquals(1, onlyRed.getRedFlagged());
        assertEquals(0, new CollectionDb(connection).getCollection("COL3").getRedFlagged());
    }

    /** The locality page and the pages of its collections agree: the same specimens, however they are reached. */
    public void testTheLocalitysRowAndTheCollectionPageCountTheSame() throws Exception {
        for (Collection row : new LocalityDb(connection).getLocalityByCode("LOC1").getCollections()) {
            Collection page = new CollectionDb(connection).getCollection(row.getCode());
            page.leaveOutRedFlagged();
            assertEquals(row.getCode(), row.getSpecimenCount(), page.getResults().size());
        }
    }
}
