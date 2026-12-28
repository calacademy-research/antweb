package test.org.calacademy.antweb;

import junit.framework.TestCase;

import org.calacademy.antweb.*;

/**
 * The NAME's type mark, apart from the specimen's (Brian Fisher, 2026-12-24 04:43): "Only the specimen receives the
 * type mark. A morphospecies name, or an (indet), never receives one because a specimen under it carries a type
 * designation." His five situations, the name's side. The stored mark (taxon.type) is set by the daily update
 * (TaxonDb.crawlForType) for the name a counted type specimen is FILED under, where TypeStatus.nameMarkSql allows it;
 * Taxon.getIsType shows it. No database.
 */
public class TypeNameMarkTest extends TestCase {

    private static Taxon name(String taxonName, String status, boolean storedMark) {
        Taxon t = new Taxon();
        t.setSpecies(taxonName.substring(taxonName.indexOf(' ') + 1));   // the species part: "megacephala", "(indet)"
        t.setGenus(taxonName.substring(0, taxonName.indexOf(' ')));      // what stands before it
        t.setStatus(status);
        t.setIsType(storedMark);
        return t;
    }

    /** 1. Holotype or paratype of a valid species, filed under it: the name carries the mark. */
    public void testSituation1AValidSpeciesWithATypeFiledUnderIt() {
        assertTrue(TypeStatus.nameTakesMark(Status.VALID, "myrmicinaepheidole megacephala"));
        assertTrue(name("myrmicinaepheidole megacephala", Status.VALID, true).getIsType());
        assertFalse("no type specimen filed under it: no mark", name("myrmicinaepheidole megacephala", Status.VALID, false).getIsType());
    }

    /**
     * 2. Type of a junior synonym. Brian wants: "mark for the synonym, not for the valid name (needs "Type of")".
     * What the site does TODAY, written down here so a change is noticed: the mark goes to the name the specimen is
     * filed under. The nightly name update files the specimen under the valid name, so the valid name gets the mark
     * and the synonym's own row gets none; a synonym row gets it only while a type specimen is still filed under it.
     * Nothing in the rule refuses a synonym.
     */
    public void testSituation2TodayTheMarkFollowsTheNameTheSpecimenIsFiledUnder() {
        assertTrue(TypeStatus.nameTakesMark(Status.SYNONYM, "myrmicinaeatta fervens"));
        assertTrue(name("myrmicinaeatta fervens", Status.SYNONYM, true).getIsType());
        assertFalse(name("myrmicinaeatta fervens", Status.SYNONYM, false).getIsType());
        String sql = TypeStatus.nameMarkSql("taxon");
        assertFalse("the rule does not look at synonymy: " + sql, sql.contains("synonym") || sql.contains("current_valid"));
    }

    /** 3. Type of a published name, now identified as a morphospecies: the morphospecies name gets no mark. */
    public void testSituation3AMorphospeciesNameNeverCarriesTheMark() {
        assertFalse(TypeStatus.nameTakesMark(Status.MORPHOTAXON, "formicinaecamponotus apostemata_alt"));
        assertFalse("even with a stored mark", name("formicinaecamponotus apostemata_alt", Status.MORPHOTAXON, true).getIsType());
    }

    /** 4. Morphospecies or manuscript name with a designation made before publication: no mark for the name. */
    public void testSituation4AManuscriptNameCarriesNoMark() {
        assertFalse(name("formicinaeacropyga dimorpha-01", Status.MORPHOTAXON, true).getIsType());
    }

    /** 5. Identified only to genus: an (indet) name gets no mark, by its status or by its name. */
    public void testSituation5AnIndetNameNeverCarriesTheMark() {
        assertFalse(TypeStatus.nameTakesMark(Status.INDETERMINED, "myrmicinaepheidole (indet)"));
        assertFalse(TypeStatus.nameTakesMark(Status.VALID, "myrmicinaepheidole (indet)"));
        assertFalse(TypeStatus.nameTakesMark(null, "myrmicinae(indet) (indet)"));
        assertFalse(name("myrmicinaepheidole (indet)", Status.INDETERMINED, true).getIsType());
        // anywhere in the name, as the SQL form looks: also "(indet)" in the genus part
        Taxon indetGenus = name("myrmicinae(indet) sp1", Status.VALID, true);
        assertFalse(TypeStatus.nameTakesMark(Status.VALID, "myrmicinae(indet) sp1"));
        assertFalse("the genus part says (indet)", indetGenus.getIsType());
    }

    /** A red-flagged type gives no name its mark: the daily update takes counted specimens only. */
    public void testTheDailyUpdateMarksNamesFromCountedSpecimensOnly() {
        String sql = TypeStatus.nameMarkSql("taxon");
        assertTrue(sql, sql.contains("taxon.status not in ('morphotaxon', 'indetermined')"));
        assertTrue(sql, sql.contains("taxon.taxon_name not like '%(indet%'"));
        assertEquals(TypeStatus.nameMarkSql("taxon"), TypeStatus.nameMarkSql(null));
        // the specimens that give the mark: sqlCounted = value in A or B, and not red-flagged
        String counted = TypeStatus.sqlCounted("specimen");
        assertTrue(counted, counted.contains("specimen.flag is null or specimen.flag != 'red'"));
    }
}
