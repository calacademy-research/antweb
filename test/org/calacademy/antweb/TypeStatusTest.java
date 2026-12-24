package test.org.calacademy.antweb;

import junit.framework.TestCase;

import org.calacademy.antweb.*;
import org.calacademy.antweb.TypeStatus.Group;
import org.calacademy.antweb.home.SpecimenDb;

/**
 * Type specimens: the values of the type status field and the SPECIMEN's type mark (Brian Fisher, 2026-12-24 04:43;
 * it replaces D-603 of the same morning). "Only the specimen receives the type mark ... The specimen's recorded type
 * status is kept as written, whatever its current identification." Groups: A name-bearing (holotype, lectotype,
 * neotype, syntype), B other type material (paratype, paralectotype), C historical, informal or uncertain (kept,
 * searchable, not counted), and "not a type status at all". Counted = A or B, not red-flagged. The name's mark has
 * its own test (TypeNameMarkTest). The example values are the ones the production audit of 2026-12-24 printed.
 * No database.
 */
public class TypeStatusTest extends TestCase {

    /** value, group: the table the Java form and the SQL form must both give (TypeStatusSqlCheck prints the SQL check for a real MySQL). */
    public static final String[][] EXAMPLES = {
        // A: name-bearing
        {"holotype", "A"}, {"Holotype of Pheidole megacephala", "A"}, {"syntype of Atta sexdens", "A"}, {"Lectotype", "A"},
        {"neotype of Formica rufa", "A"}, {"Syntypes of Camponotus maculatus", "A"},
        {"Lecotype of Crematogaster brevispinosa ampla", "A"}, {"holotpye of Pheidole x", "A"}, {"holoype", "A"},
        {"Holotype/w, of Pheidole x", "A"}, {"lectotype/s, of Azteca y", "A"}, {"Type/Syntype of Poneracantha menozzii (Borgmeier, 1928)", "A"},
        {"coronatus syntypes", "A"}, {"Holotype, Paratype of Neivamyrmex foveolatus Borgmeier, 1953", "A"}, {"holotype, 1 paratype", "A"},
        // B: other type material
        {"paratype", "B"}, {"Paratype of Acropyga dimorpha", "B"}, {"paralectotype of Formica x", "B"}, {"Paratypes Monomorium globulosum", "B"},
        {"Paratype, Paratype", "B"}, {"Paratype, Paratype, Paratype(s)", "B"}, {"2 paratypes", "B"}, {"obtusus paratypes", "B"},
        {"feralis paratype", "B"}, {"paratype, DNA voucher", "B"}, {"Paratypus", "B"}, {"paralectotypes of Atta z", "B"},
        // C: historical, informal or uncertain
        {"type", "C"}, {"Type", "C"}, {"typus", "C"}, {"cotype", "C"}, {"Cotypus A. mariae var. natalensis", "C"}, {"cotypes", "C"},
        {"topotype", "C"}, {"hypotype", "C"}, {"plesiotype", "C"}, {"homotype", "C"}, {"allotype", "C"},
        {"neoparatype", "C"}, {"lectoparatype", "C"}, {"allolectotype", "C"}, {"paratopotype", "C"},
        {"Possibly Syntype of Camponotus atriceps (Smith, 1858)", "C"}, {"Possibily Paratype of Pheidole x", "C"},
        {"unknown type of <a href=\"\"http://arctos.database.museum/name/Hypoclinea epetreia\"\">Hypoclinea", "C"},
        {"one of type series", "C"}, {"holotype (?)", "C"}, {"paratype?", "C"},
        // not a type status at all
        {"worker", "not"}, {"male", "not"}, {"queen", "not"}, {"workers", "not"}, {"J.A.MacGown", "not"}, {"W.MacKay", "not"},
        {"CHK for KAgeyo 02", "not"}, {"Aerial Malaise (0.9-1.4 m)", "not"}, {"w151", "not"}, {"dna", "not"}, {"manual", "not"},
        {"voucher of <a href=\"\"http://arctos.database.museum/name/Solenopsis geminata\"\">Solenopsis g", "not"},
        {"ID as A. brazzai by Santschi. Not labelled as type", "not"}, {"Not labelled as Type of henrii, same series", "not"},
        {"From the same nest series as the holotype (see Pacheco & Mackay 2013: 195).", "not"},
        {"Not a type specimen but from the same nest series as the holotype and two paratype workers of Monomorium lorenzoi.", "not"},
        {"not a type", "not"}, {"not type", "not"}, {"non-type", "not"}, {"nontype", "not"}, {"no type", "not"},
        {"no", "not"}, {"none", "not"}, {"n/a", "not"}, {"NA", "not"}, {"-", "not"}, {"?", "not"}, {"unknown", "not"},
        // no value
        {"", "none"}, {"   ", "none"},
    };

    private static Specimen specimen(String typeStatus, String status, String flag) {
        Specimen s = new Specimen();
        s.setCode("zztest0001");
        s.setTypeStatus(typeStatus);
        s.setStatus(status);
        s.setFlag(flag);
        return s;
    }

    public void testEveryExampleValueFallsInItsGroup() {
        for (String[] e : EXAMPLES) assertEquals(e[0], e[1], TypeStatus.groupOf(e[0]).letter());
        assertEquals(Group.NONE, TypeStatus.groupOf(null));
    }

    public void testCountedIsAOrBAndADesignationIsAOrBOrC() {
        for (String[] e : EXAMPLES) {
            boolean counted = "A".equals(e[1]) || "B".equals(e[1]);
            assertEquals(e[0], counted, TypeStatus.isType(e[0]));
            assertEquals(e[0], counted || "C".equals(e[1]), TypeStatus.isDesignation(e[0]));
        }
        assertFalse(TypeStatus.isType(null));
    }

    public void testAClearMisspellingGoesToItsWord() {
        assertEquals(Group.NAME_BEARING, TypeStatus.groupOf("Lecotype of Formica vorax"));
        assertEquals(Group.NAME_BEARING, TypeStatus.groupOf("holotpye"));
        assertEquals(Group.NAME_BEARING, TypeStatus.groupOf("holoype"));
    }

    public void testAValueWithAVoucherNoteStaysInItsGroupAndAVoucherAloneIsNoType() {
        assertEquals(Group.OTHER, TypeStatus.groupOf("paratype, DNA voucher"));
        assertEquals(Group.NOT_A_TYPE, TypeStatus.groupOf("voucher of Solenopsis geminata"));
    }

    // Brian's five situations, the specimen's side, plus the red-flagged type.

    /** 1. Holotype or paratype of a valid species, filed under it: mark. */
    public void testSituation1TypeOfAValidSpeciesFiledUnderIt() {
        assertTrue(specimen("Holotype of Pheidole megacephala", Status.VALID, null).getIsType());
        assertTrue(specimen("paratype", Status.VALID, "").getIsType());
    }

    /** 2. Type of a junior synonym: mark, whatever name the specimen is filed under (the synonym or, after the
     *  nightly name update, the valid name). */
    public void testSituation2TypeOfAJuniorSynonym() {
        assertTrue(specimen("syntype of Atta fervens", Status.SYNONYM, null).getIsType());
        assertTrue(specimen("syntype of Atta fervens", Status.VALID, null).getIsType());
    }

    /** 3. Type of a published name, now identified as a morphospecies: mark (it was: no mark under a morphospecies). */
    public void testSituation3TypeOfAPublishedNameNowAMorphospecies() {
        assertTrue(specimen("paratype of Colobopsis apostemata Mackay, 2018", Status.MORPHOTAXON, null).getIsType());
    }

    /** 4. Morphospecies or manuscript name with a designation made before publication: the designation is kept and
     *  shown as written. TODAY the specimen also carries the mark and counts, like situation 3: telling 3 from 4 needs
     *  the name in the type status matched to AntCat ("shown but not counted until AntCat has the name": not built). */
    public void testSituation4DesignationBeforePublicationIsKeptAsWritten() {
        Specimen s = specimen("Holotype of Acropyga dimorpha", Status.MORPHOTAXON, null);
        assertEquals("Holotype of Acropyga dimorpha", s.getTypeStatus());
        assertTrue("today: counted like a type of a published name (the AntCat name match is not built)", s.getIsType());
    }

    /** 5. Specimen identified only to genus, with a type status: designation kept and shown; today it counts by its
     *  value like situations 3 and 4. */
    public void testSituation5IdentifiedOnlyToGenus() {
        Specimen s = specimen("Paratype of Pheidole x", Status.INDETERMINED, null);
        assertEquals("Paratype of Pheidole x", s.getTypeStatus());
        assertTrue(s.getIsType());
    }

    /** A red-flagged specimen counts nowhere. */
    public void testARedFlaggedTypeNeverCounts() {
        assertFalse(specimen("holotype", Status.VALID, "red").getIsType());
        assertFalse(specimen("holotype", Status.MORPHOTAXON, "Red").getIsType());
        assertEquals("the type status of a red-flagged specimen is kept as written", "holotype", specimen("holotype", Status.VALID, "red").getTypeStatus());
        assertTrue(TypeStatus.isTypeSpecimen("holotype", null));
        assertFalse(TypeStatus.isTypeSpecimen("holotype", "red"));
    }

    /** Group C and "not a type" give no mark; the value stays as written. */
    public void testGroupCAndNotATypeGiveNoMark() {
        assertFalse(specimen("cotype", Status.VALID, null).getIsType());
        assertFalse(specimen("Possibly Syntype of Camponotus atriceps (Smith, 1858)", Status.VALID, null).getIsType());
        assertFalse(specimen("worker", Status.VALID, null).getIsType());
        assertFalse(specimen("", Status.VALID, null).getIsType());
        assertEquals("cotype", specimen("cotype", Status.VALID, null).getTypeStatus());
    }

    public void testTheSqlFormsAreBuiltFromTheSamePatterns() {
        String g = TypeStatus.groupSql("sp.type_status");
        for (String p : new String[] {TypeStatus.DENIES, TypeStatus.SAME_NEST, TypeStatus.LEADS, TypeStatus.UNCERTAIN,
                TypeStatus.NAME_BEARING_WORD, TypeStatus.OTHER_WORD, TypeStatus.ANY_TYPE_WORD}) {
            assertTrue(p, g.contains("'" + p + "'"));
            assertFalse("no quote or backslash in a shared pattern: " + p, p.contains("'") || p.contains("\\"));
        }
        // the order of the steps is the order of groupOf
        int d = g.indexOf(TypeStatus.DENIES), u = g.indexOf("'" + TypeStatus.UNCERTAIN + "'"), a = g.indexOf(TypeStatus.NAME_BEARING_WORD), b = g.indexOf(TypeStatus.OTHER_WORD);
        assertTrue(g, d < u && u < a && a < b);
        assertEquals("(" + g + " in ('A', 'B'))", TypeStatus.sql("sp"));
        assertEquals("(" + g + " in ('A', 'B', 'C'))", TypeStatus.designationSql("sp"));
        assertFalse("the name's status is no part of the specimen's rule", TypeStatus.sql("sp").toLowerCase().contains("morphotaxon"));
        String counted = TypeStatus.sqlCounted("sp");
        assertTrue(counted, counted.contains(TypeStatus.sql("sp")) && counted.contains(SpecimenDb.notRedFlagged("sp")));
        assertEquals(TypeStatus.sql("specimen"), TypeStatus.sql(null));
    }
}
