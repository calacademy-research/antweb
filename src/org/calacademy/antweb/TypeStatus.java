package org.calacademy.antweb;

import java.util.regex.Pattern;

import org.calacademy.antweb.home.SpecimenDb;

/**
 * What a type specimen is: the one rule of the site (Brian Fisher, 2026-12-24 04:43; it replaces decision D-603 of
 * the same morning, "a type status makes a type, morphospecies included"; definition D-TYP-2).
 *
 * 1. Specimen and name are separate. "Only the specimen receives the type mark. A morphospecies name, or an (indet),
 *    never receives one because a specimen under it carries a type designation. The specimen's recorded type status
 *    is kept as written, whatever its current identification." The specimen's side is here (isTypeSpecimen); the
 *    name's side is nameTakesMark / nameMarkSql (TaxonDb.crawlForType, Taxon.getIsType).
 * 2. The values of the type status field fall in groups (Group, groupOf):
 *    A NAME_BEARING  holotype, lectotype, neotype, syntype
 *    B OTHER         paratype, paralectotype
 *    C HISTORICAL    "kept, searchable, shown as written, not counted as A or B until I decide": topotype, hypotype,
 *                    plesiotype, homotype, allotype, cotype, "type" alone, "possibly...", "unknown type of...",
 *                    "one of type series", "holotype (?)"; also (waiting for Brian) neoparatype, lectoparatype,
 *                    allolectotype and any other word with "typ" in it
 *    NOT_A_TYPE      "Not a type status at all: worker, male, queen, collector names, "CHK for...", vouchers,
 *                    "not labelled as type", "same nest series". These stop counting. A value such as "paratype,
 *                    DNA voucher" stays in B." "Clear misspellings go to their word (lecotype, holotpye, holoype)."
 *    A specimen counts as a type when its value is in A or B and it is not red-flagged ("a red-flagged specimen
 *    counts nowhere").
 *
 * The counting rule is NOT yet approved: Brian approves it after he has seen the vocabulary (scratch block
 * types-audit-2). Not built here, on purpose: "a designation for a name AntCat does not have is shown but not counted
 * until AntCat has the name", and the "Type of" relationship (roadmap 2027): both need the name in the type status
 * matched to an AntCat name.
 *
 * Three forms, one rule: groupOf (Java), groupSql (the same steps as a SQL case, for reports and the audit block),
 * and the where-clauses sql / sqlCounted (A or B) and designationSql (A, B or C: a search stays able to find C).
 * The patterns are shared by Java and MySQL (regexp_like, 'i'): no quote and no backslash in them.
 * Tests: TypeStatusTest (values and the specimen's mark), TypeNameMarkTest (the name's mark).
 */
public final class TypeStatus {

    private TypeStatus() {}

    /** The groups of a type status value. NONE: no value at all. */
    public enum Group {
        NAME_BEARING("A"), OTHER("B"), HISTORICAL("C"), NOT_A_TYPE("not"), NONE("none");
        private final String letter;
        Group(String letter) { this.letter = letter; }
        /** The letter the SQL form gives: A, B, C, not, none. */
        public String letter() { return letter; }
        /** Counted in the Types number: A or B. */
        public boolean counted() { return this == NAME_BEARING || this == OTHER; }
        /** A type designation of any kind (A, B or C): kept, shown, searchable. */
        public boolean designation() { return counted() || this == HISTORICAL; }
    }

    // The steps, in this order (the first that fits decides). All compared without case on the trimmed value.

    /** 1. The value says it is not a type, or is a placeholder. */
    public static final String DENIES =
        "(^|[^a-z])not (a |the )?(type|labell?ed)|(^|[^a-z])no type|(^|[^a-z])non[- ]?type|^(no|none|n/?a|-+|[?]+)$";

    /** 2. "same nest series" is not a type, unless the value starts with a type word of A or B (LEADS). */
    public static final String SAME_NEST = "same nest series";
    public static final String LEADS =
        "^[0-9 ]*(holotyp|holoyp|holotpy|lectotyp|lecotyp|neotyp|syntyp|paratyp|paralectotyp|paralecotyp)";

    /** 3. Uncertain or informal: C whatever word follows ("possibly syntype of ...", "holotype (?)"). */
    public static final String UNCERTAIN = "[?]|possib|probabl|unknown|uncertain|doubtful|type series";

    /** 4. A name-bearing type word at the start of a word (so not paralectotype, allolectotype); misspellings included.
     *  A value with both kinds ("Holotype, Paratype of ...") takes the name-bearing kind. */
    public static final String NAME_BEARING_WORD = "(^|[^a-z])(holotyp|holoyp|holotpy|lectotyp|lecotyp|neotyp|syntyp)";

    /** 5. Other type material, at the start of a word (so not neoparatype, lectoparatype, paratopotype). */
    public static final String OTHER_WORD = "(^|[^a-z])(paratyp|paralectotyp|paralecotyp)";

    /** 6. Any other type word (type, typus, cotype, allotype, topotype, homotype, ...): C. 7. No type word: not a type. */
    public static final String ANY_TYPE_WORD = "typ";

    private static Pattern p(String regex) { return Pattern.compile(regex, Pattern.CASE_INSENSITIVE); }
    private static final Pattern P_DENIES = p(DENIES), P_SAME_NEST = p(SAME_NEST), P_LEADS = p(LEADS),
        P_UNCERTAIN = p(UNCERTAIN), P_NAME_BEARING = p(NAME_BEARING_WORD), P_OTHER = p(OTHER_WORD), P_ANY = p(ANY_TYPE_WORD);

    /** The group of a type status value. */
    public static Group groupOf(String typeStatus) {
        if (typeStatus == null) return Group.NONE;
        String v = typeStatus.trim();
        if (v.isEmpty()) return Group.NONE;
        if (P_DENIES.matcher(v).find()) return Group.NOT_A_TYPE;
        if (P_SAME_NEST.matcher(v).find() && !P_LEADS.matcher(v).find()) return Group.NOT_A_TYPE;
        if (P_UNCERTAIN.matcher(v).find()) return P_ANY.matcher(v).find() ? Group.HISTORICAL : Group.NOT_A_TYPE;
        if (P_NAME_BEARING.matcher(v).find()) return Group.NAME_BEARING;
        if (P_OTHER.matcher(v).find()) return Group.OTHER;
        if (P_ANY.matcher(v).find()) return Group.HISTORICAL;
        return Group.NOT_A_TYPE;
    }

    /** The value counts as a type: group A or B. */
    public static boolean isType(String typeStatus) {
        return groupOf(typeStatus).counted();
    }

    /** The value is a type designation of any kind (A, B or C): a search may find it; it is shown as written. */
    public static boolean isDesignation(String typeStatus) {
        return groupOf(typeStatus).designation();
    }

    /** The specimen counts as a type and carries the type mark: value in A or B, not red-flagged. Its current name
     *  (valid, synonym, morphospecies, identified to genus only) is no part of it. */
    public static boolean isTypeSpecimen(String typeStatus, String flag) {
        return isType(typeStatus) && !(flag != null && "red".equalsIgnoreCase(flag.trim()));
    }

    private static String rx(String column, String pattern) {
        return "regexp_like(trim(" + column + "), '" + pattern + "', 'i')";
    }

    /** SQL of groupOf(...).letter() for a column (for example "s.type_status"): 'A', 'B', 'C', 'not' or 'none'. */
    public static String groupSql(String column) {
        String c = column;
        return "(case when " + c + " is null or trim(" + c + ") = '' then 'none'"
            + " when " + rx(c, DENIES) + " then 'not'"
            + " when " + rx(c, SAME_NEST) + " and not " + rx(c, LEADS) + " then 'not'"
            + " when " + rx(c, UNCERTAIN) + " then if(" + rx(c, ANY_TYPE_WORD) + ", 'C', 'not')"
            + " when " + rx(c, NAME_BEARING_WORD) + " then 'A'"
            + " when " + rx(c, OTHER_WORD) + " then 'B'"
            + " when " + rx(c, ANY_TYPE_WORD) + " then 'C'"
            + " else 'not' end)";
    }

    private static String a(String alias) { return alias == null ? "specimen" : alias; }

    /** SQL of isType for the specimen table under this alias (null: the table's own name): group A or B. */
    public static String sql(String alias) {
        return "(" + groupSql(a(alias) + ".type_status") + " in ('A', 'B'))";
    }

    /** SQL of isDesignation: group A, B or C. For the searches (Type specimens only, the type search): C stays
     *  searchable; the Types number beside the results counts A and B only. */
    public static String designationSql(String alias) {
        return "(" + groupSql(a(alias) + ".type_status") + " in ('A', 'B', 'C'))";
    }

    /** SQL of isTypeSpecimen: sql(alias) and not red-flagged (SpecimenDb.notRedFlagged). */
    public static String sqlCounted(String alias) {
        return "(" + sql(a(alias)) + " and " + SpecimenDb.notRedFlagged(a(alias)) + ")";
    }

    // The name's side.

    /**
     * May a species name carry the type mark because a counted type specimen is filed under it? Never a morphospecies
     * and never an "(indet)" name. Today the mark goes to the name the specimen is FILED under: the type of a junior
     * synonym is filed under the valid name by the nightly name update, so today the valid name gets the mark and the
     * synonym gets none (Brian wants the reverse; that needs the "Type of" relationship).
     */
    public static boolean nameTakesMark(String status, String taxonName) {
        if (Status.MORPHOTAXON.equals(status) || Status.INDETERMINED.equals(status)) return false;
        if (taxonName != null) {
            String n = taxonName.toLowerCase();
            if (n.contains("(indet") || n.contains("indet)") || n.contains("(undet")) return false;
        }
        return true;
    }

    /** SQL of nameTakesMark for the taxon table under this alias (null: the table's own name). */
    public static String nameMarkSql(String alias) {
        String t = alias == null ? "taxon" : alias;
        return "((" + t + ".status is null or " + t + ".status not in ('" + Status.MORPHOTAXON + "', '" + Status.INDETERMINED + "'))"
            + " and " + t + ".taxon_name not like '%(indet%' and " + t + ".taxon_name not like '%indet)%'"
            + " and " + t + ".taxon_name not like '%(undet%')";
    }
}
