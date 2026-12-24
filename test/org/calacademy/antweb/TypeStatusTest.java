package test.org.calacademy.antweb;

import junit.framework.TestCase;

import org.calacademy.antweb.*;
import org.calacademy.antweb.home.SpecimenDb;

/**
 * Type specimens, one rule everywhere (Brian Fisher, 2026-12-24, decision D-603, definition D-TYP-2): "A specimen
 * counts as a type when it has a type status, whatever its current name, morphospecies included. Red-flagged
 * specimens never count." A type status value that plainly says it is not a type does not count; "holotype (?)"
 * stays a type status (D-505). Until then Specimen.getIsType (the type mark of lists and specimen pages) also
 * required a name that is not a morphospecies, while the search and the Types column counted any type status.
 * No database.
 */
public class TypeStatusTest extends TestCase {

    private static Specimen specimen(String typeStatus, String status, String flag) {
        Specimen s = new Specimen();
        s.setCode("zztest0001");
        s.setTypeStatus(typeStatus);
        s.setStatus(status);
        s.setFlag(flag);
        return s;
    }

    public void testATypeStatusMakesAType() {
        for (String v : new String[] {"holotype", "Holotype of Pheidole megacephala", "paratype", "syntype of Atta sexdens",
                "lectotype", "paralectotype", "neotype", "cotype", "type", "holotype (?)", "paratype?"}) {
            assertTrue(v, TypeStatus.isType(v));
        }
    }

    public void testNoTypeStatusOrOneThatSaysNotATypeIsNoType() {
        for (String v : new String[] {null, "", "   ", "not a type", "Not a type", "not type", "non-type", "nontype",
                "Non type", "no", "none", "n/a", "NA", "-", "?"}) {
            assertFalse(String.valueOf(v), TypeStatus.isType(v));
        }
    }

    public void testAMorphospeciesNameDoesNotTakeTheTypeMarkAway() {
        assertTrue(specimen("holotype", Status.VALID, null).getIsType());
        assertTrue("a specimen with a type status under a morphospecies name is a type",
                specimen("holotype", Status.MORPHOTAXON, null).getIsType());
        assertTrue(specimen("paratype", Status.UNRECOGNIZED, null).getIsType());
        assertFalse(specimen("", Status.VALID, null).getIsType());
        assertFalse(specimen("not a type", Status.VALID, null).getIsType());
    }

    public void testARedFlaggedSpecimenNeverCounts() {
        assertFalse(specimen("holotype", Status.VALID, "red").getIsType());
        assertFalse(specimen("holotype", Status.MORPHOTAXON, "Red").getIsType());
        assertTrue(specimen("holotype", Status.VALID, "").getIsType());
        assertTrue(TypeStatus.isTypeSpecimen("holotype", null));
        assertFalse(TypeStatus.isTypeSpecimen("holotype", "red"));
    }

    public void testTheSqlFormSaysTheSameRule() {
        String sql = TypeStatus.sql("sp");
        assertTrue(sql, sql.contains("sp.type_status is not null") && sql.contains("sp.type_status != ''"));
        assertTrue(sql, sql.contains("regexp_like") && sql.contains(TypeStatus.NOT_A_TYPE));
        assertFalse("the name's status is no part of the rule", sql.toLowerCase().contains("morphotaxon"));
        String counted = TypeStatus.sqlCounted("sp");
        assertTrue(counted, counted.contains(sql) && counted.contains(SpecimenDb.notRedFlagged("sp")));
        assertEquals(TypeStatus.sql("specimen"), TypeStatus.sql(null));
    }
}
