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
        {"coronatus syntypes", "A"}, {"Syntype, Syntype", "A"},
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
        // C: mixed values, two or more different kinds in one value, "C until reviewed one by one" (Brian, 2026-12-24 05:05)
        {"Holotype, Paratype of Neivamyrmex foveolatus Borgmeier, 1953", "C"}, {"holotype, 1 paratype", "C"},
        {"Holotype, Paratype", "C"}, {"lectotype and paralectotypes of Formica x", "C"}, {"syntype (lectotype designated later)", "C"},
        // C: the agreed wording for an old type label on a specimen that is no type material (2026-12-24 07:57), exactly
        {"type of Formica nitida Razoumowsky, 1789 (historical type label; not type material)", "D"},
        {"Type of Holcoponera striatula var. angustiloba Forel, 1899 (Historical type label; not type material)", "D"},
        {"  type of Atta sexdens (Linnaeus, 1758) (historical type label; not type material)  ", "D"},
        {"type of Dolichoderus syntypus Emery, 1889 (historical type label; not type material)", "D"},
        // the two statements of 2026-12-27 (D-717): under review without a type word on the labels; original series, role unresolved
        {"type status requires review: Acropyga oceanica", "C"}, {" Type status requires review: Monomorium strangulatum Santschi, 1921 ", "C"},
        {"type status requires review: Dolichoderus syntypus Emery, 1889", "C"},
        {"original type series (role unresolved): Aphaenogaster belti Forel, 1895", "B"},
        {"Original type series (role unresolved): Dolichoderus syntypus", "B"},
        // near them, but not them: C, as every uncertain text with a type word
        {"original type series", "C"}, {"original type series (role unresolved)", "C"}, {"type status requires review", "C"},
        // near it, but not it: as before
        // D: the agreed form of 2026-12-26, exactly: the label's words in curly quotation marks, then the name
        {"historical type label (not type material): \u201CCotypus\u201D of Strumigenys horvathi Emery, 1897", "D"},
        {"historical type label (not type material): \u201CTYPUS\u201D, \u201CCo-Type\u201D of Pheidole x Forel, 1911", "D"},
        // C: the second form, unresolved, whatever type words the label has; the name can be missing
        {"historical type label (requires review): \u201CTypus\u201D, \u201Ccaptiosa \u2640 type\u201D, \u201Cdesignated lectotype H. Feldhaar\u201D of Crematogaster (Decacrema) captiosa Forel, 1911", "C"},
        {"historical type label (requires review): \u201CTypus\u201D", "C"}, {"historical type label (requires review): \u201CHolotypus\u201D", "C"},
        // no agreed form: straight quotation marks, no name in the first form, words after no quotation mark
        {"historical type label (not type material): \"Cotypus\" of Strumigenys horvathi Emery, 1897", "not"},
        {"historical type label (not type material): \u201CCotypus\u201D", "not"},
        {"historical type label (not type material): Cotypus of Strumigenys horvathi", "not"},
        {"not type material", "not"}, {"historical type label; not type material", "not"},
        {"type of (historical type label; not type material)", "not"},
        {"type of Formica nitida (historical type label; not type material), see notes", "not"},
        {"syntype of Formica nitida (historical type label; not type material)", "not"},
        {"type of Formica nitida (not type material)", "not"},
        {"paratype of unpublished name", "B"},
        // not a type status at all
        {"worker", "not"}, {"male", "not"}, {"queen", "not"}, {"workers", "not"}, {"J.A.MacGown", "not"}, {"W.MacKay", "not"},
        {"CHK for KAgeyo 02", "not"}, {"Aerial Malaise (0.9-1.4 m)", "not"}, {"w151", "not"}, {"dna", "not"}, {"manual", "not"},
        {"voucher of <a href=\"\"http://arctos.database.museum/name/Solenopsis geminata\"\">Solenopsis g", "not"},
        {"ID as A. brazzai by Santschi. Not labelled as type", "not"}, {"Not labelled as Type of henrii, same series", "not"},
        {"From the same nest series as the holotype (see Pacheco & Mackay 2013: 195).", "not"},
        {"Not a type specimen but from the same nest series as the holotype and two paratype workers of Monomorium lorenzoi.", "not"},
        {"not a type", "not"}, {"not type", "not"}, {"non-type", "not"}, {"nontype", "not"}, {"no type", "not"},
        {"no", "not"}, {"none", "not"}, {"n/a", "not"}, {"NA", "not"}, {"-", "not"}, {"?", "not"}, {"unknown", "not"},
        // the vocabulary of production (types-audit-2, 2026-12-24) and the two fixes Brian approved 06:38
        {"deminutus paratyype queen", "B"}, {"holottype", "A"}, {"paratpye of Pheidole x", "B"}, {"lectotyype", "A"},
        {"DNA voucher for 1 adult worker destructively sampled from same series, Camacho extraction #TYP07.", "not"},
        {"Typhlomyrmex pusillus", "not"}, {"Velocitermes heteropterus (Silvestri, 1901)", "not"}, {"workers, male", "not"},
        {"Holotype or Paratype Camponotus chriswilsoni", "C"}, {"Type - uncertain status", "C"}, {"Type specimen", "C"},
        {"Type of A. eugenii v. henrii", "C"}, {"alliodorae Wheeler syntype series", "C"}, {"Neoparatype", "C"},
        {"Possibily Homoeotype of Hypoponera schwebeli (Forel, 1913)", "C"}, {"Typus A. mariae var. natalensis", "C"},
        {"holotype of Teemnothorax leucacanthoides (top) paratype of Temnothorax leucacanthoides (bottom)", "C"},
        {"Lectotype/S, SyntypeParalectotype/W of Pheidole schwarzmaieri Borgmeier, 1939", "C"},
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

    /** Brian, 2026-12-24 06:38: "Include your two vocabulary fixes." A doubled or swapped letter in a type word
     *  goes to its word; a value is not group C merely because some word holds the letters "typ". */
    public void testTheTwoVocabularyFixesOfProduction() {
        assertEquals(Group.OTHER, TypeStatus.groupOf("deminutus paratyype queen"));
        assertEquals(Group.NOT_A_TYPE, TypeStatus.groupOf("DNA voucher for 1 adult worker destructively sampled from same series, Camacho extraction #TYP07."));
        assertEquals(Group.NOT_A_TYPE, TypeStatus.groupOf("Typhlomyrmex pusillus"));
    }

    static final String OLD = "type of Formica nitida Razoumowsky, 1789 (historical type label; not type material)";
    static final String NEW = "historical type label (not type material): \u201CCotypus\u201D of Strumigenys horvathi Emery, 1897";
    static final String REVIEW = "historical type label (requires review): \u201CTypus\u201D, \u201Ccaptiosa \u2640 type\u201D, "
        + "\u201Cdesignated lectotype H. Feldhaar\u201D of Crematogaster (Decacrema) captiosa Forel, 1911";

    /** A label on a specimen confirmed not to be type material is a category of its own (Brian, 2026-12-26): no type, no
     *  designation of a type search, not under "requires review". The wording before it is read too. */
    public void testALabelThatIsNoTypeMaterialIsGroupD() {
        for (String v : new String[] {OLD, NEW, "  " + NEW + " "}) {
            assertTrue(v, TypeStatus.isHistoricalLabel(v));
            assertEquals(v, Group.LABEL_ONLY, TypeStatus.groupOf(v));
            assertFalse(v, TypeStatus.isType(v));
            assertFalse(v, TypeStatus.isTypeSpecimen(v, null));
            assertFalse(v, TypeStatus.isDesignation(v));
            assertEquals("historical type label \u2014 not type material", TypeStatus.categoryWords(v));
        }
        assertEquals("Historical type label \u2014 not type material", TypeStatus.categoryLine("d"));
        for (String other : new String[] {null, "", "type", "not type material", "Typus", "holotype (?)", "paratype of unpublished name",
                "type of Formica nitida (not type material)", "syntype of Formica nitida (historical type label; not type material)", NEW.replace('\u201C', '"')})
            assertFalse(String.valueOf(other), TypeStatus.isHistoricalLabel(other));
        // the patterns go into SQL string literals: no quote, no backslash
        for (String pattern : new String[] {TypeStatus.LABEL_FORM, TypeStatus.REVIEW_FORM}) assertFalse(pattern.contains("'") || pattern.contains("\\"));
    }

    static final String REVIEW_NO_LABEL = "type status requires review: Acropyga oceanica Emery, 1900";
    static final String SERIES = "original type series (role unresolved): Aphaenogaster belti Forel, 1895";

    /** The two statements of 2026-12-27 (D-717): what they count as, what the pages say, and which texts stand before a
     *  structured type status. */
    public void testReviewWithoutALabelAndTheOriginalTypeSeries() {
        assertFalse(TypeStatus.isType(REVIEW_NO_LABEL));
        assertTrue(TypeStatus.isDesignation(REVIEW_NO_LABEL));
        assertEquals("Requires review \u2014 Acropyga oceanica Emery, 1900", TypeStatus.statement(REVIEW_NO_LABEL).text());
        assertTrue("type material, counted", TypeStatus.isType(SERIES));
        assertEquals("not name-bearing", Group.OTHER, TypeStatus.groupOf(SERIES));
        assertFalse("a red flag counts nowhere", TypeStatus.isTypeSpecimen(SERIES, "red"));
        assertEquals("Original type series. Individual status as lectotype or paralectotype unresolved. \u2014 Aphaenogaster belti Forel, 1895",
            TypeStatus.statement(SERIES).text());
        for (String v : new String[] {REVIEW, REVIEW_NO_LABEL, SERIES, " " + SERIES + " "}) assertTrue(v, TypeStatus.overridesTypeStatus(v));
        for (String v : new String[] {null, "", OLD, NEW, "syntype of Atta x", "one of type series", "original type series", "type status requires review"}) {
            assertFalse(String.valueOf(v), TypeStatus.overridesTypeStatus(v));
            assertNull(String.valueOf(v), TypeStatus.statement(v));
        }
        for (String pattern : new String[] {TypeStatus.REVIEW_TEXT, TypeStatus.SERIES_FORM}) assertFalse(pattern.contains("'") || pattern.contains("\\"));
    }

    /** An unresolved label stays in C: a type search finds it, the species page's review line counts it. */
    public void testAnUnresolvedLabelIsGroupC() {
        assertTrue(TypeStatus.isHistoricalLabel(REVIEW));
        assertEquals(Group.HISTORICAL, TypeStatus.groupOf(REVIEW));
        assertFalse(TypeStatus.isType(REVIEW));
        assertTrue(TypeStatus.isDesignation(REVIEW));
    }

    /** The two rows of the pages (Brian, 2026-12-26 10:34). */
    public void testTheTwoRowsOfAHistoricalLabel() {
        TypeStatus.HistoricalLabel l = TypeStatus.historicalLabel(NEW);
        assertEquals("Not type material", l.status());
        assertEquals("\u201CCotypus\u201D \u2014 Strumigenys horvathi Emery, 1897", l.text());
        l = TypeStatus.historicalLabel(REVIEW);
        assertEquals("Requires review", l.status());
        assertEquals("\u201CTypus\u201D, \u201Ccaptiosa \u2640 type\u201D, \u201Cdesignated lectotype H. Feldhaar\u201D \u2014 Crematogaster (Decacrema) captiosa Forel, 1911", l.text());
        assertEquals("\u201CTypus\u201D", TypeStatus.historicalLabel("historical type label (requires review): \u201CTypus\u201D").text());
        l = TypeStatus.historicalLabel(OLD);
        assertEquals("Not type material", l.status());
        assertEquals("type of Formica nitida Razoumowsky, 1789", l.text());
        assertNull(TypeStatus.historicalLabel("Typus"));
        assertNull(TypeStatus.historicalLabel(null));
    }

    /** "type" alone, typus and cotype stay in C; never infer "syntype" from them (Brian, 2026-12-24 06:38). */
    public void testTypeAloneTypusAndCotypeStayInCAndNeverCount() {
        for (String v : new String[] {"type", "Type", "typus", "cotype", "Cotypus A. congolensis", "cotypes", "Type of Cataulacus kohli", "topotype", "homotype"}) {
            assertEquals(v, Group.HISTORICAL, TypeStatus.groupOf(v));
            assertFalse(v, TypeStatus.isType(v));
            assertTrue(v, TypeStatus.isDesignation(v));
        }
    }

    // Group C made visible (Brian, 2026-12-24 06:38): the search's Type category and the words beside a type status.

    public void testTheSearchsTypeCategoryIsAOrBOrCAndReviewIsC() {
        assertEquals(Group.LABEL_ONLY, TypeStatus.category("D"));
        assertEquals(Group.NAME_BEARING, TypeStatus.category("A"));
        assertEquals(Group.OTHER, TypeStatus.category(" b "));
        assertEquals(Group.HISTORICAL, TypeStatus.category("C"));
        assertEquals(Group.HISTORICAL, TypeStatus.category("review"));
        for (String none : new String[] {null, "", "on", "not", "E", "holotype"}) assertNull(String.valueOf(none), TypeStatus.category(none));
        assertNull(TypeStatus.categorySql("sp", ""));
        assertEquals("(" + TypeStatus.groupSql("sp.type_status") + " = 'C')", TypeStatus.categorySql("sp", "c"));
        assertEquals("(" + TypeStatus.groupSql("sp.type_status") + " = 'A')", TypeStatus.categorySql("sp", "A"));
        assertEquals("Type category: name-bearing type", TypeStatus.categoryLine("A"));
        assertEquals("Type category: other type material", TypeStatus.categoryLine("B"));
        assertEquals("Type status requires review (historical or uncertain designation)", TypeStatus.categoryLine("C"));
        assertNull(TypeStatus.categoryLine("x"));
    }

    public void testATypeCategoryMakesTheSearchATypeSearch() {
        assertEquals("on", TypeStatus.typesOrCategory(null, "C"));
        assertEquals("on", TypeStatus.typesOrCategory("off", "a"));
        assertEquals("on", TypeStatus.typesOrCategory("on", null));
        assertNull(TypeStatus.typesOrCategory(null, null));
        assertEquals("off", TypeStatus.typesOrCategory("off", ""));
    }

    public void testTheWordsBesideATypeStatusAsWritten() {
        assertEquals("name-bearing type", TypeStatus.categoryWords("Holotype of Pheidole megacephala"));
        assertEquals("other type material", TypeStatus.categoryWords("paratype"));
        assertEquals("Type status requires review", TypeStatus.categoryWords("cotype"));
        assertEquals("Type status requires review", TypeStatus.categoryWords("Holotype, Paratype of Neivamyrmex foveolatus Borgmeier, 1953"));
        assertEquals("", TypeStatus.categoryWords("worker"));
        assertEquals("", TypeStatus.categoryWords(null));
    }

    /** The records behind a name's review line: group C, red-flagged ones left out. */
    public void testTheReviewLineCountsGroupCWithoutRedFlagged() {
        assertEquals("(" + TypeStatus.groupSql("specimen.type_status") + " = 'C' and " + SpecimenDb.notRedFlagged("specimen") + ")", TypeStatus.reviewSql(null));
        assertEquals("(" + TypeStatus.groupSql("s.type_status") + " = 'C' and " + SpecimenDb.notRedFlagged("s") + ")", TypeStatus.reviewSql("s"));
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

    /** Brian, 2026-12-24 05:05: "Mixed values such as "Holotype, Paratype": C until reviewed one by one." A repeat of
     *  one kind stays in its group; "Type/Syntype" stays A; "paratype, DNA voucher" stays B. */
    public void testAMixedValueIsGroupCUntilReviewed() {
        assertEquals(Group.HISTORICAL, TypeStatus.groupOf("Holotype, Paratype of Neivamyrmex foveolatus Borgmeier, 1953"));
        assertEquals(Group.HISTORICAL, TypeStatus.groupOf("holotype, 1 paratype"));
        assertEquals(Group.OTHER, TypeStatus.groupOf("Paratype, Paratype, Paratype(s)"));
        assertEquals(Group.NAME_BEARING, TypeStatus.groupOf("Type/Syntype of Poneracantha menozzii (Borgmeier, 1928)"));
        assertEquals(Group.OTHER, TypeStatus.groupOf("paratype, DNA voucher"));
        assertEquals(Group.OTHER, TypeStatus.groupOf("paralectotype"));
        assertFalse(specimen("Holotype, Paratype of Neivamyrmex foveolatus Borgmeier, 1953", Status.VALID, null).getIsType());
        assertEquals(2, TypeStatus.kinds("Holotype, Paratype"));
        assertEquals(1, TypeStatus.kinds("Paratype, Paratype"));
        assertEquals(1, TypeStatus.kinds("paralectotypes"));
        assertEquals(0, TypeStatus.kinds("cotype"));
    }

    /** Brian, 2026-12-24 05:05: "The interface shows three categories: A, name-bearing types; B, other type material;
     *  C, historical or uncertain designations. The original text is always kept as written, misspellings included." */
    public void testTheThreeCategoriesHaveTheirLabelsAndTheTextStaysAsWritten() {
        assertEquals("name-bearing type", Group.NAME_BEARING.label());
        assertEquals("other type material", Group.OTHER.label());
        assertEquals("historical or uncertain designation", Group.HISTORICAL.label());
        assertEquals("", Group.NOT_A_TYPE.label());
        assertEquals("", Group.NONE.label());
        assertEquals("Lecotype of Formica vorax", specimen("Lecotype of Formica vorax", Status.VALID, null).getTypeStatus());
        assertEquals(Group.NAME_BEARING, TypeStatus.groupOf("Lecotype of Formica vorax"));
    }

    /** Brian, 2026-12-24 05:05: "A type whose name does not match AntCat keeps its status and its group." The rule
     *  reads the value and the red flag only: no name, no AntCat lookup. Topotype and homotype: kept, never counted. */
    public void testTheGroupDoesNotDependOnAnyNameAndTopotypeHomotypeNeverCount() {
        assertTrue(specimen("Holotype of Nomen nonexistens", Status.MORPHOTAXON, null).getIsType());
        assertTrue(specimen("Paratype of Nomen nonexistens", null, null).getIsType());
        String sql = TypeStatus.sqlCounted("sp").toLowerCase();
        assertFalse(sql, sql.contains("taxon") || sql.contains("antcat"));
        assertFalse(TypeStatus.isType("topotype"));
        assertFalse(TypeStatus.isType("homotype"));
        assertTrue(TypeStatus.isDesignation("topotype"));
        assertTrue(TypeStatus.isDesignation("homotype"));
    }

    public void testTheSqlFormsAreBuiltFromTheSamePatterns() {
        String g = TypeStatus.groupSql("sp.type_status");
        for (String p : new String[] {TypeStatus.DENIES, TypeStatus.SAME_NEST, TypeStatus.LEADS, TypeStatus.UNCERTAIN,
                TypeStatus.NAME_BEARING_WORD, TypeStatus.OTHER_WORD, TypeStatus.ANY_TYPE_WORD,
                TypeStatus.KIND_HOLOTYPE, TypeStatus.KIND_LECTOTYPE, TypeStatus.KIND_NEOTYPE, TypeStatus.KIND_SYNTYPE,
                TypeStatus.KIND_PARATYPE, TypeStatus.KIND_PARALECTOTYPE}) {
            assertTrue(p, g.contains("'" + p + "'"));
            assertFalse("no quote or backslash in a shared pattern: " + p, p.contains("'") || p.contains("\\"));
        }
        // the order of the steps is the order of groupOf
        int d = g.indexOf(TypeStatus.DENIES), u = g.indexOf("'" + TypeStatus.UNCERTAIN + "'"), a = g.indexOf(TypeStatus.NAME_BEARING_WORD), b = g.indexOf(TypeStatus.OTHER_WORD);
        int m = g.indexOf("'" + TypeStatus.KIND_HOLOTYPE + "'");
        assertTrue(g, d < u && u < m && m < a && a < b);
        assertEquals("(" + g + " in ('A', 'B'))", TypeStatus.sql("sp"));
        assertEquals("(" + g + " in ('A', 'B', 'C'))", TypeStatus.designationSql("sp"));
        assertFalse("the name's status is no part of the specimen's rule", TypeStatus.sql("sp").toLowerCase().contains("morphotaxon"));
        String counted = TypeStatus.sqlCounted("sp");
        assertTrue(counted, counted.contains(TypeStatus.sql("sp")) && counted.contains(SpecimenDb.notRedFlagged("sp")));
        assertEquals(TypeStatus.sql("specimen"), TypeStatus.sql(null));
    }
}
