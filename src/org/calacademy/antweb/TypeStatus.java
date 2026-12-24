package org.calacademy.antweb;

import java.util.regex.Pattern;

import org.calacademy.antweb.home.SpecimenDb;

/**
 * What a type specimen is: the one rule of the site (decision D-603, definition D-TYP-2; Brian Fisher, 2026-12-24):
 * "A specimen counts as a type when it has a type status, whatever its current name, morphospecies included.
 * Red-flagged specimens never count." A type status value that plainly says it is not a type does not count;
 * "holotype (?)" stays a type status (D-505).
 *
 * Before, each place had its own copy: Specimen.getIsType also wanted a name that is not a morphospecies, the search
 * and the Types column took any type status, the stored flag of a name (TaxonDb.crawlForType) left morphospecies
 * out. They all ask here now: isType / isTypeSpecimen in Java, sql / sqlCounted in a query. A search has its own red
 * flag option (AdvancedSearch.redFlagCriteria), so it uses sql(); a count outside a search uses sqlCounted().
 * Test: TypeStatusTest.
 */
public final class TypeStatus {

    private TypeStatus() {}

    /**
     * A type status value that says "not a type" (compared without case, on the trimmed value). The same pattern in
     * Java and in MySQL (regexp_like): no quote, no backslash.
     */
    public static final String NOT_A_TYPE = "^(not( a| the)? ?type.*|no type.*|non[- ]?type.*|no|none|n/?a|-+|[?]+)$";

    private static final Pattern NOT_A_TYPE_PATTERN = Pattern.compile(NOT_A_TYPE, Pattern.CASE_INSENSITIVE);

    /** The type status makes a type: it is there and does not say "not a type". */
    public static boolean isType(String typeStatus) {
        if (typeStatus == null) return false;
        String v = typeStatus.trim();
        return !v.isEmpty() && !NOT_A_TYPE_PATTERN.matcher(v).matches();
    }

    /** The specimen counts as a type: its type status makes a type and it is not red-flagged. */
    public static boolean isTypeSpecimen(String typeStatus, String flag) {
        return isType(typeStatus) && !(flag != null && "red".equalsIgnoreCase(flag.trim()));
    }

    /** SQL of isType for the specimen table under this alias (null: the table's own name). */
    public static String sql(String alias) {
        String a = alias == null ? "specimen" : alias;
        return "(" + a + ".type_status is not null and " + a + ".type_status != ''"
            + " and not regexp_like(trim(" + a + ".type_status), '" + NOT_A_TYPE + "', 'i'))";
    }

    /** SQL of isTypeSpecimen: sql(alias) and not red-flagged (SpecimenDb.notRedFlagged). */
    public static String sqlCounted(String alias) {
        String a = alias == null ? "specimen" : alias;
        return "(" + sql(a) + " and " + SpecimenDb.notRedFlagged(a) + ")";
    }
}
