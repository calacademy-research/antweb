package org.calacademy.antweb.search;

import java.util.ArrayList;
import java.util.List;

import org.calacademy.antweb.Status;
import org.calacademy.antweb.Taxon;
import org.calacademy.antweb.util.TaxonMgr;

/**
 * The type search (Brian Fisher, 2026-12-21): "every protonym has a type; a type search must let the user give the
 * protonym and the type status; not every protonym is a current valid name."
 *
 * A type search is a search with "Type of (protonym)" (typeOf=), a Type status (type=) or "Type specimens only"
 * (types=on). It never filters by the status of the name the specimen carries (AdvancedSearch.buildWhere leaves the
 * statusSet condition out): a type under a homonym or an unavailable name is a type all the same.
 *
 * typeOf=<name> finds the specimens with a type status that are types of that name as first described:
 *   1. the type status names it: "Syntype of Cataulacus regularis Forel, 1892" (the author and year may follow).
 *      Cleaned is compared with cleaned (CleanName, AntCat's rule: no subgenus, no "var." or "subsp."), so
 *      "Camponotus maculatus foo" finds "Syntype of Camponotus (Myrmoturba) maculatus var. foo Forel, 1892" and the
 *      reverse; the comparison is one MySQL pattern on type rows (statedPattern), and it agrees with stated(), the
 *      cleaned Protonym the row shows;
 *   2. only when the type status names no name at all ("holotype"): the specimen carries the name, was uploaded under
 *      it (specimen.original_taxon_name), or carries the current valid name of a taxon row of that name. Such a row
 *      may be a type of another protonym now under the same valid name, so the row says "(not stated in type status)".
 *   3. the name as first described, when AntCat says the name typed is a later combination of it (26 Dec 2026, D-707:
 *      "Ochetellus itoi" also finds "Syntype of Iridomyrmex itoi Forel, 1900"; describedAs): rules 1 and 2 for that name.
 * A specimen whose type status names another name is never found by 2. Several names (one per line or separated by
 * commas) are each searched. An entry that is not a name (a genus alone) is looked for in the
 * type status after " of " and nowhere else.
 *
 * No database here: SQL text and the words shown. Docs: docs/flows/search.md. Tests: TypeOfSearchTest,
 * tests/unit/test_type_of_search.py, tests/e2e/test_browser.py.
 */
public final class TypeOf {

    private TypeOf() { }

    /** The names searched at most; more are left out. */
    public static final int MAX_NAMES = 200;

    // The patterns below go into MySQL string literals and are also run by the tests in Java: no quote and no
    // backslash in them ("[.]" for a dot, "[(]" for a bracket). They are matched with 'c' (case sensitive, whatever the
    // column's collation, utf8mb3_general_ci on the servers): the capitals of a name tell an author from an epithet.
    // The words before the name ("Type of", "HOLOTYPE OF") and the connecting terms are read in any case.
    // A historical type label names its taxon after the label's words: historical type label (...): “Cotypus” of <name>
    // The two statements of 2026-12-27 (TypeStatus.REVIEW_TEXT, SERIES_FORM) name it after a colon
    private static final String STATEMENT = "(?i:type status requires review: |original type series [(]role unresolved[)]: )";
    private static final String PREFIX = "(?:(?i:type of )|\u201D of |" + STATEMENT + ")";
    private static final String SUBGENUS = "(?: [(][A-Za-z][a-z]+[)])?";
    private static final String TERM;       // a connecting term, AntCat's list (CleanName.CONNECTING_TERMS)
    private static final String PARTICLE;   // a particle of an author's name ("de Andrade"): not an epithet
    static {
        StringBuilder t = new StringBuilder("(?i:");
        for (String term : CleanName.CONNECTING_TERMS) t.append(t.length() > 4 ? "|" : "").append(term.replace(".", "[.]"));
        TERM = t.append(")").toString();
        PARTICLE = "(?:" + String.join("|", new java.util.TreeSet<>(GenericSearch.AUTHOR_PARTICLES)) + ")(?![a-z-])";
    }
    /** After a word of a name: one more epithet follows (connecting terms may stand before it). */
    private static final String NEXT_EPITHET = "(?: " + TERM + ")* (?!" + TERM + " )(?!" + PARTICLE + ")[a-z]";

    /** MySQL pattern of a type status that names a name: a genus, perhaps a subgenus, and at least one epithet. */
    public static final String NAMES_A_PROTONYM = PREFIX + "[A-Za-z][a-z]+" + SUBGENUS + NEXT_EPITHET;

    /** MySQL pattern of a type status that names this cleaned name (its words in lower case): a subgenus and
     *  connecting terms may stand between the words, and no further epithet may follow. Agrees with stated(). */
    public static String statedPattern(String[] name) {
        StringBuilder p = new StringBuilder(PREFIX);
        p.append("[").append(Character.toUpperCase(name[0].charAt(0))).append(name[0].charAt(0)).append("]").append(name[0].substring(1)).append(SUBGENUS);
        for (int i = 1; i < name.length; i++) p.append("(?: ").append(TERM).append(")* ").append(name[i]);
        return p.append("(?![a-z-])(?!").append(NEXT_EPITHET).append(")").toString();
    }

    private static final java.util.regex.Pattern EPITHET = java.util.regex.Pattern.compile("^([a-z][a-z-]*)(.*)$");
    private static final java.util.regex.Pattern TYPE_OF = java.util.regex.Pattern.compile("(?i)type of |\u201D of ");

    /**
     * The name a text starts with, as written: a genus, perhaps a subgenus in brackets, then epithets, with connecting
     * terms between them; it ends before the author (a word with a capital, a particle such as "de", a bracket) or
     * after an epithet with a mark behind it ("regularis:"). null when the text starts with no such name.
     */
    static String nameAtStart(String text) {
        String[] t = text.split(" ", -1);
        if (t.length < 2 || !t[0].matches("[A-Za-z][a-z]+")) return null;
        StringBuilder raw = new StringBuilder(t[0]);
        int i = 1, epithets = 0;
        if (t[1].matches("\\([A-Za-z][a-z]+\\)")) raw.append(' ').append(t[i++]);
        StringBuilder terms = new StringBuilder();
        for (; i < t.length; i++) {
            if (CleanName.isConnectingTerm(t[i])) { terms.append(' ').append(t[i]); continue; }
            java.util.regex.Matcher m = EPITHET.matcher(t[i]);
            if (!m.matches() || GenericSearch.AUTHOR_PARTICLES.contains(m.group(1))) break;
            raw.append(terms).append(' ').append(m.group(1));
            terms.setLength(0);
            ++epithets;
            if (!m.group(2).isEmpty()) break;
        }
        return epithets == 0 ? null : raw.toString();
    }

    /** The cleaned protonym a type status names ("Syntype of Camponotus (Myrmoturba) maculatus var. foo Forel, 1892":
     *  "Camponotus maculatus foo"; CleanName, AntCat's rule), without author and year; null when it names none. */
    public static String stated(String typeStatus) {
        if (typeStatus == null) return null;
        org.calacademy.antweb.TypeStatus.HistoricalLabel label = org.calacademy.antweb.TypeStatus.historicalLabel(typeStatus);
        if (label != null && !label.name().isEmpty()) {   // the label's own words may hold "type of" too
            String raw = nameAtStart(label.name());
            return raw == null ? null : CleanName.clean(raw);
        }
        org.calacademy.antweb.TypeStatus.Statement statement = org.calacademy.antweb.TypeStatus.statement(typeStatus);
        if (statement != null) {
            String raw = nameAtStart(statement.name());
            return raw == null ? null : CleanName.clean(raw);
        }
        java.util.regex.Matcher m = TYPE_OF.matcher(typeStatus);
        while (m.find()) {
            String raw = nameAtStart(typeStatus.substring(m.end()));
            if (raw != null) return CleanName.clean(raw);
        }
        return null;
    }

    /** The mark of a row found by rule 2. */
    public static final String NOT_STATED = "(not stated in type status)";

    private static boolean blank(String s) {
        return s == null || s.trim().isEmpty();
    }

    /** Is this a type search: a protonym, a type status, or "Type specimens only". */
    public static boolean isTypeSearch(String types, String typeStatus, String typeOf) {
        return "on".equals(types) || !blank(typeStatus) || !blank(typeOf);
    }

    /** The words of an entry's cleaned name in lower case (genus, then one or more epithets) when it is a name, else
     *  null. A name typed without capitals is read too (then every word after the genus is an epithet). */
    private static String[] nameOf(String entry) {
        String text = entry.trim().replaceAll("\\s+", " ");
        String raw = nameAtStart(text);
        if (raw == null) raw = nameAtStart(text.toLowerCase(java.util.Locale.ROOT));
        if (raw == null) return null;
        return CleanName.clean(raw).toLowerCase(java.util.Locale.ROOT).split(" ");
    }

    /** The original combination AntCat gives for a name ("iridomyrmex itoi" for "ochetellus itoi"), or null (TaxonMgr; the test puts its own). */
    public static java.util.function.Function<String, String> original = name -> {
        org.calacademy.antweb.Taxon taxon = TaxonMgr.getTaxonOfName(name);
        return taxon == null ? null : taxon.getWasOriginalCombination();
    };

    /** The words of the name as first described when the name is a later combination of it, else null (also for a name
     *  AntWeb does not have). */
    static String[] describedAs(String[] name) {
        String combination = name == null ? null : original.apply(String.join(" ", name));
        String[] first = combination == null || combination.isBlank() || "null".equals(combination) ? null : nameOf(combination);
        return first == null || java.util.Arrays.equals(first, name) ? null : first;
    }

    /** The name as first described ("Iridomyrmex itoi") for a name typed as a later combination ("Ochetellus itoi"), else null. */
    public static String describedAs(String entry) {
        String[] first = describedAs(nameOf(entry));
        return first == null ? null : shown(first);
    }

    private static String shown(String[] name) {
        String s = String.join(" ", name);
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    /** The field's entries as they are searched and shown: a name is cleaned as AntCat cleans a protonym (CleanName:
     *  "Camponotus maculatus foo" for "Camponotus (Myrmoturba) maculatus var. foo Forel"; no subgenus, connecting term,
     *  author or year); anything else stays as typed. At most MAX_NAMES. */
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
        return condition(typeOf, null);
    }

    /** The same with a type category (TypeStatus.category): with D the historical type labels that name it, which are no
     *  types and are found by no other type search. */
    public static String condition(String typeOf, String typeCategory) {
        StringBuilder any = new StringBuilder();
        for (String entry : names(typeOf)) {
            String[] n = nameOf(entry);
            if (any.length() > 0) any.append(" or ");
            if (n == null) {
                String like = GenericSearch.singleQuoted(GenericSearch.likeLiteral(entry)) + "%'";
                any.append("(sp.type_status like '% of ").append(like).append(" or sp.type_status like 'type status requires review: ").append(like)
                   .append(" or sp.type_status like 'original type series (role unresolved): ").append(like).append(")");
                continue;
            }
            any.append(ofName(n));
            String[] first = describedAs(n);   // rule 3
            if (first != null) any.append(" or ").append(ofName(first));
        }
        if (any.length() == 0) return null;
        boolean labels = org.calacademy.antweb.TypeStatus.category(typeCategory) == org.calacademy.antweb.TypeStatus.Group.LABEL_ONLY;
        String which = labels ? org.calacademy.antweb.TypeStatus.categorySql("sp", typeCategory) : org.calacademy.antweb.TypeStatus.designationSql("sp");
        return "(" + which + " and (" + any + "))";   // any type designation (TypeStatus A, B, C)
    }

    /** Rules 1 and 2 for one name, as SQL. */
    private static String ofName(String[] n) {
        StringBuilder any = new StringBuilder();
            // letters and hyphens only (nameOf): nothing to escape, in the pattern or in the literals
            String genus = n[0];
            String sub = String.join(" ", java.util.Arrays.copyOfRange(n, 2, n.length));   // what follows the species
            String stated = "regexp_like(sp.type_status, '" + statedPattern(n) + "', 'c')";
            String key = String.join(" ", n);
            String spSub = sub.isEmpty() ? "(sp.subspecies is null or sp.subspecies = '')" : "sp.subspecies = '" + sub + "'";
            String tSub = sub.isEmpty() ? "(t.subspecies is null or t.subspecies = '')" : "t.subspecies = '" + sub + "'";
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
        return any.toString();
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
        String stated = stated(typeStatus);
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

    /** What the search line says: "Type of Cataulacus regularis", "Type of 4 names: A, B, C, ..."; null when empty. */
    public static String line(String typeOf) {
        List<String> names = names(typeOf);
        if (names.isEmpty()) return null;
        if (names.size() == 1) {
            String first = describedAs(names.get(0));
            return "Type of " + names.get(0) + (first == null ? "" : " (described as " + first + ")");
        }
        StringBuilder shown = new StringBuilder();
        for (int i = 0; i < names.size() && i < 3; i++) shown.append(i > 0 ? ", " : "").append(names.get(i));
        if (names.size() > 3) shown.append(", ...");
        return "Type of " + names.size() + " names: " + shown;
    }

    /** line as HTML, the names in italics. */
    public static String lineHtml(String typeOf) {
        List<String> names = names(typeOf);
        if (names.isEmpty()) return null;
        if (names.size() == 1) {
            String first = describedAs(names.get(0));
            return "Type of " + italic(names.get(0)) + (first == null ? "" : " (described as " + italic(first) + ")");
        }
        StringBuilder shown = new StringBuilder();
        for (int i = 0; i < names.size() && i < 3; i++) shown.append(i > 0 ? ", " : "").append(italic(names.get(i)));
        if (names.size() > 3) shown.append(", ...");
        return "Type of " + names.size() + " names: " + shown;
    }

    private static String italic(String name) {
        return "<i>" + org.calacademy.antweb.util.Html.esc(name) + "</i>";
    }
}
