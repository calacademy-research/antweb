package org.calacademy.antweb.search;

import java.util.ArrayList;
import java.util.List;

import org.calacademy.antweb.Status;
import org.calacademy.antweb.Taxon;
import org.calacademy.antweb.util.TaxonMgr;
import org.calacademy.antweb.util.SpecimenShow;

/**
 * The type search (Brian Fisher, 2026-12-21): "every protonym has a type; a type search must let the user give the
 * protonym and the type status; not every protonym is a current valid name."
 *
 * A type search is a search with "Type of (protonym)" (typeOf=), a Type status (type=) or "Type specimens only"
 * (types=on). It never filters by the status of the name the specimen carries (AdvancedSearch.buildWhere leaves the
 * statusSet condition out): a type under a homonym or an unavailable name is a type all the same.
 *
 * typeOf=<name> finds the specimens with a type status that are types of that name as first described:
 *   1. the type status names it: "Syntype of Cataulacus regularis Forel, 1892" (the author and year may follow). The
 *      name is read as SpecimenShow.typeName reads it, so what is matched is what the row shows as Protonym;
 *   2. only when the type status names no name at all ("holotype"): the specimen carries the name, was uploaded under
 *      it (specimen.original_taxon_name), or carries the current valid name of a taxon row of that name. Such a row
 *      may be a type of another protonym now under the same valid name, so the row says "(not stated in type status)".
 * A specimen whose type status names another name is never found by 2. Several names (one per line or separated by
 * commas) are each searched. An entry that is not a name of two or three words (a genus alone) is looked for in the
 * type status after " of " and nowhere else.
 *
 * No database here: SQL text and the words shown. Docs: docs/flows/search.md. Tests: TypeOfSearchTest,
 * tests/unit/test_type_of_search.py, tests/e2e/test_browser.py.
 */
public final class TypeOf {

    private TypeOf() { }

    /** The names searched at most; more are left out. */
    public static final int MAX_NAMES = 200;

    /** MySQL pattern of a type status that names a name: SpecimenShow.TYPE_NAME without its group. The words before the
     *  name are read in any case ("Type of", "HOLOTYPE OF"); the name is matched with 'c' (case sensitive, whatever the
     *  column's collation, utf8mb3_general_ci on the servers), because its capitals tell an author from a subspecies. */
    public static final String NAMES_A_PROTONYM = "(?i:type of )([A-Za-z]+ ){1,2}[a-z]+";

    /** The mark of a row found by rule 2. */
    public static final String NOT_STATED = "(not stated in type status)";

    private static boolean blank(String s) {
        return s == null || s.trim().isEmpty();
    }

    /** Is this a type search: a protonym, a type status, or "Type specimens only". */
    public static boolean isTypeSearch(String types, String typeStatus, String typeOf) {
        return "on".equals(types) || !blank(typeStatus) || !blank(typeOf);
    }

    /** The words of an entry when it is a name (genus, species and, if given, subspecies: letters only), else null. */
    private static String[] nameOf(String entry) {
        String[] w = GenericSearch.nameWords(entry);
        if (w.length != 2 && w.length != 3) return null;
        String[] name = new String[w.length];
        for (int i = 0; i < w.length; i++) {
            if (!w[i].matches("[A-Za-z][A-Za-z-]*")) return null;
            name[i] = w[i].toLowerCase(java.util.Locale.ROOT);
        }
        return name;
    }

    private static String shown(String[] name) {
        String s = String.join(" ", name);
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    /** The field's entries as they are searched and shown: a name reads "Cataulacus regularis" (a subgenus, an author
     *  and a year are left out); anything else stays as typed. At most MAX_NAMES. */
    public static List<String> names(String typeOf) {
        List<String> names = new ArrayList<>();
        for (String entry : GenericSearch.searchEntries("sp.taxon_name", typeOf)) {
            if (names.size() >= MAX_NAMES) break;
            String[] name = nameOf(entry);
            String one = name == null ? entry : shown(name);
            if (!names.contains(one)) names.add(one);
        }
        return names;
    }

    /** The SQL condition of typeOf on the specimen table (alias sp), or null when the field is empty. */
    public static String condition(String typeOf) {
        StringBuilder any = new StringBuilder();
        for (String entry : names(typeOf)) {
            String[] n = nameOf(entry);
            if (any.length() > 0) any.append(" or ");
            if (n == null) {
                any.append("sp.type_status like '% of ").append(GenericSearch.singleQuoted(GenericSearch.likeLiteral(entry))).append("%'");
                continue;
            }
            // letters and hyphens only (nameOf): nothing to escape, in the pattern or in the literals
            String genus = n[0], rest = n[1] + (n.length == 3 ? " " + n[2] : "");
            String first = "[" + Character.toUpperCase(genus.charAt(0)) + genus.charAt(0) + "]" + genus.substring(1);
            // as SpecimenShow.typeName reads it: a small letter may not follow, nor (after two words) a third small word
            String stated = "regexp_like(sp.type_status, '(?i:type of )" + first + " " + rest + "(?![a-z])" + (n.length == 2 ? "(?! [a-z])" : "") + "', 'c')";
            String key = genus + " " + rest;
            String spSub = n.length == 3 ? "sp.subspecies = '" + n[2] + "'" : "(sp.subspecies is null or sp.subspecies = '')";
            String tSub = n.length == 3 ? "t.subspecies = '" + n[2] + "'" : "(t.subspecies is null or t.subspecies = '')";
            any.append("(").append(stated)
               .append(" or (not regexp_like(sp.type_status, '").append(NAMES_A_PROTONYM).append("', 'c') and (")
               .append("(sp.genus = '").append(genus).append("' and sp.species = '").append(n[1]).append("' and ").append(spSub).append(")")
               // uploaded under it: the stored name starts with a subfamily ("myrmicinae", "(formicidae)")
               .append(" or sp.original_taxon_name like '%inae").append(key).append("'")
               .append(" or sp.original_taxon_name like '%)").append(key).append("'")
               .append(" or sp.taxon_name in (select t.current_valid_name from taxon t where t.genus = '").append(genus)
               .append("' and t.species = '").append(n[1]).append("' and ").append(tSub)
               .append(" and t.current_valid_name is not null and t.current_valid_name != '')")
               .append(")))");
        }
        if (any.length() == 0) return null;
        return "(sp.type_status is not null and sp.type_status != '' and (" + any + "))";
    }

    /**
     * The Protonym of a row of a type search: the name its type status names; when it names none and the search asked
     * for one protonym, that name with the mark NOT_STATED; "" for a specimen that is not a type, or a type status
     * without a name in a search that asked for none. Several names were asked: the one the specimen carries
     * (carriedName, its taxon_name) with the mark; when it carries none of them (it was found by the name it was
     * uploaded under or by a current valid name, which the row does not hold), the mark alone.
     */
    public static String protonym(String typeStatus, String typeOf, String carriedName) {
        if (blank(typeStatus)) return "";
        String stated = SpecimenShow.typeName(typeStatus);
        if (stated != null) return stated;
        List<String> asked = names(typeOf);
        if (asked.isEmpty()) return "";
        if (asked.size() == 1) return asked.get(0) + " " + NOT_STATED;
        String carried = blank(carriedName) ? "" : Taxon.getPrettyTaxonName(carriedName);
        for (String name : asked) if (name.equalsIgnoreCase(carried)) return name + " " + NOT_STATED;
        return NOT_STATED;
    }

    public static String protonym(String typeStatus, String typeOf) {
        return protonym(typeStatus, typeOf, null);
    }

    /** A taxon row by its taxon_name: {status, current valid name}, or null when AntWeb has no such name. */
    public interface Names {
        String[] row(String taxonName);
    }

    /**
     * The current valid name (a taxon_name) of the name a specimen carries: the name itself when it is valid; else
     * the current valid name of its taxon row, when AntWeb has that name and it is valid. null in every other case
     * (a morphospecies, a homonym, a name whose current valid name is missing): nothing is shown rather than a wrong name.
     */
    public static String currentValidName(String taxonName, String status, Names names) {
        if (blank(taxonName)) return null;
        if (Status.VALID.equals(status)) return taxonName;
        String[] own = names.row(taxonName);
        if (own == null || blank(own[1]) || own[1].equals(taxonName)) return null;
        String[] valid = names.row(own[1]);
        return valid != null && Status.VALID.equals(valid[0]) ? own[1] : null;
    }

    /** AntWeb's names in memory (TaxonMgr). */
    public static final Names ANTWEB = taxonName -> {
        Taxon taxon = TaxonMgr.getTaxon(taxonName);
        return taxon == null ? null : new String[] {taxon.getStatus(), taxon.getCurrentValidTaxonName()};
    };

    /** The Current valid name of a row, linked to its page; "" when there is none to show. */
    public static String currentValidLink(String taxonName, String status) {
        String valid = currentValidName(taxonName, status, ANTWEB);
        return valid == null ? "" : Taxon.makeDescriptionLink(valid, Taxon.getPrettyTaxonName(valid));
    }

    /** The two columns a type search adds to the specimen download, after the columns every download has. */
    public static final String DOWNLOAD_HEADER = "\tProtonym\tCurrentValidName";

    /** Their values for one specimen; the line they follow already ends with a tab (Specimen.getData). */
    public static String downloadColumns(String typeStatus, String typeOf, String taxonName, String status) {
        String valid = currentValidName(taxonName, status, ANTWEB);
        return protonym(typeStatus, typeOf, taxonName) + "\t" + (valid == null ? "" : Taxon.getPrettyTaxonName(valid));
    }

    /** What the search line says: "Type of Cataulacus regularis", "Type of one of 4 names (A, B, C, ...)"; null when empty. */
    public static String line(String typeOf) {
        List<String> names = names(typeOf);
        if (names.isEmpty()) return null;
        if (names.size() == 1) return "Type of " + names.get(0);
        StringBuilder shown = new StringBuilder();
        for (int i = 0; i < names.size() && i < 3; i++) shown.append(i > 0 ? ", " : "").append(names.get(i));
        if (names.size() > 3) shown.append(", ...");
        return "Type of one of " + names.size() + " names (" + shown + ")";
    }
}
