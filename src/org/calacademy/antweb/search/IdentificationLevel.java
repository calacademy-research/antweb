package org.calacademy.antweb.search;

import java.util.Locale;

import org.calacademy.antweb.Status;
import org.calacademy.antweb.home.PlaceTotals;

/**
 * The finest rank a specimen is identified to: the ONE rule of AntWeb's taxonomic counts (Brian Fisher, 23 Dec 2026,
 * site-wide; docs/definitions.md D-NUM-5): "a specimen contributes to taxonomic counts up to the finest rank at which
 * it has been identified, and no further. Each distinct taxon is counted once."
 *
 *   Identification          Specimen  Subfamily  Genus  Species
 *   Pheidole megacephala    yes       yes        yes    yes      NAMED_SPECIES
 *   Pheidole mg001          yes       yes        yes    yes      MORPHOSPECIES (status morphotaxon, D-NAM-3)
 *   Pheidole (indet)        yes       yes        yes    no       GENUS
 *   Myrmicinae (indet)      yes       yes        no     no       SUBFAMILY
 *   Formicidae (indet)      yes       no         no     no       FAMILY
 *
 * "A placeholder such as "(myrmicinae)" in the genus field never counts as a genus." The placeholders are those of
 * PlaceTotals.isIdentifiedToGenus (a value in parentheses, "indet", "undet"); "(formicidae)" in the subfamily field
 * is no subfamily either.
 *
 * Names AntCat calls unidentifiable or unrecognized "are not "(indet)" and not species" (28 October, item 6 of 23
 * December): NOT_RECOGNIZED. Their specimens still count as specimens, and their genus field, when it holds a genus,
 * says the genus and subfamily they are filed under.
 *
 * A specimen of another family is not an ant (Brian Fisher, 21 October and 23 December 2026: non-ant specimens stay
 * findable by search; some non-ant genera, Teleogryllus and Pristocera for example, are stored with the status
 * "unrecognized"; "a search that finds non-ants must say they are not ants, not call them unrecognized names, and
 * must still show them"): OTHER_FAMILY, whatever the status of its name. It is a specimen, and is in no count of ant
 * subfamilies, genera or species; the views say it apart, with its family. The family is read first (isAnt).
 *
 * Every count of a search's result views reads this class (SearchTally, TaxonTable, AdvancedSearchResults,
 * CompareImages.speciesWithImages, MapResultsAction.namesMapped). Place pages count from the taxon tables with the
 * same rule in SQL (PlaceTotals.rankCondition) and keep their one exception (D-LST-1: a genus known in a place only
 * from "(indet)" specimens is not in its Genera). Test: IdentificationLevelTest.
 */
public enum IdentificationLevel {

    NAMED_SPECIES, MORPHOSPECIES, GENUS, SUBFAMILY, FAMILY, NOT_RECOGNIZED, OTHER_FAMILY;

    /** Every specimen is a specimen, whatever it is identified to. */
    public boolean countsAsSpecimen() { return true; }

    /** Counts toward a subfamily. */
    public boolean countsAsSubfamily() { return this != FAMILY && this != OTHER_FAMILY; }

    /** Counts toward a genus. */
    public boolean countsAsGenus() { return this != FAMILY && this != SUBFAMILY && this != OTHER_FAMILY; }

    /** Counts as a species (named or morphospecies). */
    public boolean countsAsSpecies() { return this == NAMED_SPECIES || this == MORPHOSPECIES; }

    /** Unidentified material: identified only to genus, subfamily or family ("(indet)"). */
    public boolean isUnidentified() { return this == GENUS || this == SUBFAMILY || this == FAMILY; }

    /** "genus", "subfamily", "family": the rank unidentified material is identified to; else null. */
    public String onlyTo() {
        return this == GENUS ? "genus" : this == SUBFAMILY ? "subfamily" : this == FAMILY ? "family" : null;
    }

    private static String low(String value) {
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
    }

    /** The genus field holds a genus: not empty and not a placeholder ("(myrmicinae)", "(formicidae)", "(indet)",
     *  "indet", "undet", any value with a parenthesis). */
    public static boolean isGenus(String genus) {
        String g = low(genus);
        return !g.isEmpty() && PlaceTotals.isIdentifiedToGenus(g) && !PlaceTotals.hasParenthesis(g);
    }

    /** The subfamily a specimen is identified to, in lower case, or "" when it is identified to family only: the
     *  subfamily field, or the genus placeholder "(myrmicinae)" when that field is empty; never "(formicidae)",
     *  "formicidae", "(indet)", "indet" or "undet". */
    public static String subfamilyOf(String subfamily, String genus) {
        String s = low(subfamily);
        if (s.isEmpty()) {
            String inner = low(genus);
            if (inner.startsWith("(")) inner = inner.replace("(", "").replace(")", "").trim(); else inner = "";
            if (inner.endsWith("inae")) s = inner;
        }
        if (s.contains("(") || s.equals("formicidae") || s.equals("indet") || s.equals("undet")) return "";
        return s;
    }

    /** The epithet says "not identified to species": "(indet)" or "indet" (an upload's "_indet_" is "(indet)"). */
    public static boolean isIndetEpithet(String species) {
        String sp = low(species);
        return sp.equals("(indet)") || sp.equals("indet");
    }

    /**
     * The level of a specimen (or of a name) from its subfamily, genus and species fields and the status of its name
     * (specimen.status is its name's status).
     */
    public static IdentificationLevel of(String subfamily, String genus, String species, String status) {
        if (!isGenus(genus)) return subfamilyOf(subfamily, genus).isEmpty() ? FAMILY : SUBFAMILY;
        String sp = low(species);
        if (sp.isEmpty() || isIndetEpithet(sp) || Status.INDETERMINED.equals(status) || org.calacademy.antweb.util.HybridName.is(sp)) return GENUS;
        if (Status.UNIDENTIFIABLE.equals(status) || Status.UNRECOGNIZED.equals(status)) return NOT_RECOGNIZED;
        return Status.MORPHOTAXON.equals(status) ? MORPHOSPECIES : NAMED_SPECIES;
    }

    /** The family field says an ant: Formicidae, or nothing (a row read without its family is not called "not an
     *  ant"). Any other family is another family. */
    public static boolean isAnt(String family) {
        String f = low(family);
        return f.isEmpty() || f.equals("formicidae");
    }

    /** The same in SQL for a specimen (alias). Starts with " and ". */
    public static String antSql(String alias) {
        return " and lower(trim(coalesce(" + alias + ".family, ''))) in ('', 'formicidae')";
    }

    /** The level of a specimen with its family: OTHER_FAMILY when the family is not Formicidae, whatever the status
     *  of its name; else as of(subfamily, genus, species, status). */
    public static IdentificationLevel of(String family, String subfamily, String genus, String species, String status) {
        return isAnt(family) ? of(subfamily, genus, species, status) : OTHER_FAMILY;
    }

    /**
     * SQL: the specimen (alias) counts as a species, the same rule for a query (the field guide of a search): its
     * genus field holds a genus, it has an epithet that is not "(indet)" or "indet", its name's status is not
     * indetermined, unidentifiable or unrecognized, and it is an ant (antSql). Starts with " and ".
     */
    public static String speciesSql(String alias) {
        String g = "trim(coalesce(" + alias + ".genus, ''))", sp = "lower(trim(coalesce(" + alias + ".species, '')))";
        return " and " + g + " != '' and " + g + " not like '(%' and " + g + " not like '%)%' and lower(" + g + ") not in ('indet', 'undet')"
            + " and " + sp + " not in ('', '(indet)', 'indet') and " + sp + " not regexp '_x_'"   // a hybrid counts for its genus (D-700)
            + " and coalesce(" + alias + ".status, '') not in ('" + Status.INDETERMINED + "', '" + Status.UNIDENTIFIABLE + "', '" + Status.UNRECOGNIZED + "')"
            + antSql(alias);
    }

    /** The level of a row of a search (a specimen, or a name of its lists). */
    public static IdentificationLevel of(ResultItem item) {
        return of(item.getFamily(), item.getSubfamily(), item.getGenus(), item.getSpecies(), item.getStatus());
    }

    private static String capital(String value) {
        return value.isEmpty() ? value : value.substring(0, 1).toUpperCase(Locale.ROOT) + value.substring(1);
    }

    /** The one name of unidentified material: "Pheidole (indet)", "Myrmicinae (indet)", "Formicidae (indet)" (the
     *  three rows of the rule's table). Other levels: null. */
    public static String unidentifiedName(String subfamily, String genus, String species, String status) {
        switch (of(subfamily, genus, species, status)) {
            case GENUS: return capital(low(genus)) + " " + (org.calacademy.antweb.util.HybridName.is(species) ? org.calacademy.antweb.util.HybridName.shown(low(species)) : "(indet)");
            case SUBFAMILY: return capital(subfamilyOf(subfamily, genus)) + " (indet)";
            case FAMILY: return "Formicidae (indet)";
            default: return null;
        }
    }
}
