package org.calacademy.antweb;

import java.util.regex.Pattern;

import org.calacademy.antweb.home.SpecimenDb;

/**
 * What a type specimen is: the one rule of the site (Brian Fisher, 2026-12-24 04:43 and 05:05, the later message
 * counts where they differ; it replaces decision D-603 of the same morning, "a type status makes a type,
 * morphospecies included"; definition D-TYP-2). AntWeb counts specimen RECORDS ("type specimen records"), not
 * individuals: a head and the genitalia of one ant can be two records.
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
 *                    "one of type series", "holotype (?)"; neoparatype, lectoparatype, allolectotype (05:05) and any
 *                    other word that ends in type, types, typus or typi; "Topotype and homotype: kept, never counted
 *                    as types." "type" alone, typus and cotype stay in C: "never infer syntype from them" (06:38).
 *                    Also MIXED values, two or more different kinds in one value ("Holotype, Paratype of ..."):
 *                    "C until reviewed one by one" (05:05). A repeat of one kind ("Paratype, Paratype") is not mixed;
 *                    "Type/Syntype" is A for now.
 *                    Also a type label whose status is unresolved, in the agreed form "historical type label (requires
 *                    review): <the label's words> of <name>" (REVIEW_FORM, 2026-12-26), and a specimen whose labels
 *                    have no type word: "type status requires review: <name>" (REVIEW_TEXT, 2026-12-27, D-717).
 *    B also          a specimen of the original type series whose role is not known, because a lectotype is designated
 *                    and nobody knows which specimen it is: "original type series (role unresolved): <name>" (SERIES_FORM,
 *                    2026-12-27, D-717): type material, not name-bearing. "one of type series" stays in C.
 *    D LABEL_ONLY    a type label on a specimen that is confirmed not to be type material (Brian, 2026-12-26 10:25:
 *                    "Historical type label — not type material"): "Not counted as types, not under 'requires review',
 *                    searchable on its own." Only the agreed forms (LABEL_FORM): "historical type label (not type
 *                    material): <the label's words> of <name>", and the wording before it, "type of <name> (historical
 *                    type label; not type material)" (D-664; it stood in C until 2026-12-26).
 *    NOT_A_TYPE      "Not a type status at all: worker, male, queen, collector names, "CHK for...", vouchers,
 *                    "not labelled as type", "same nest series". These stop counting. A value such as "paratype,
 *                    DNA voucher" stays in B." "Clear misspellings go to their word (lecotype, holotpye, holoype)."
 *    A specimen counts as a type when its value is in A or B and it is not red-flagged ("a red-flagged specimen
 *    counts nowhere").
 *
 * The groups are approved (05:05) and the counting rule too (06:38, after the exact vocabulary of production: "A and B
 * count, without red-flagged records. C is kept, shown and searchable, not counted."), with two vocabulary fixes: a
 * doubled or swapped letter in a type word goes to its word ("paratyype"), and the bare letters "typ" are no type word. "A type whose name does not match AntCat keeps its status and its group" (05:05; it replaces
 * "shown but not counted until AntCat has the name" of 04:43): the rule reads the value and the red flag only, never
 * a name. The interface shows four categories (Group.label()); "the original text is always kept as written,
 * misspellings included". The category is computed by this one rule wherever it is needed; it is not a stored column
 * (a column on the specimen table needs Brian's yes: class 3). Not built: the "Type of" relationship (roadmap 2027).
 *
 * Three forms, one rule: groupOf (Java), groupSql (the same steps as a SQL case, for reports and the audit block),
 * and the where-clauses sql / sqlCounted (A or B) and designationSql (A, B or C: a search stays able to find C).
 * The patterns are shared by Java and MySQL (regexp_like, 'i'): no quote and no backslash in them.
 * Tests: TypeStatusTest (values and the specimen's mark), TypeStatusDbTest (the SQL form in MySQL gives every value the
 * same group), TypeNameMarkTest (the name's mark).
 */
public final class TypeStatus {

    private TypeStatus() {}

    /** The groups of a type status value. NONE: no value at all. */
    public enum Group {
        NAME_BEARING("A", "name-bearing type"), OTHER("B", "other type material"),
        HISTORICAL("C", "historical or uncertain designation"), LABEL_ONLY("D", "historical type label \u2014 not type material"),
        NOT_A_TYPE("not", ""), NONE("none", "");
        private final String letter;
        private final String label;
        Group(String letter, String label) { this.letter = letter; this.label = label; }
        /** The category as the interface names it (Brian, 2026-12-24 05:05); empty where the value is no designation. */
        public String label() { return label; }
        /** The letter the SQL form gives: A, B, C, D, not, none. */
        public String letter() { return letter; }
        /** Counted in the Types number: A or B. */
        public boolean counted() { return this == NAME_BEARING || this == OTHER; }
        /** A type designation of any kind (A, B or C): kept, shown, searchable. */
        public boolean designation() { return counted() || this == HISTORICAL; }
    }

    // The steps, in this order (the first that fits decides). All compared without case on the trimmed value.

    /** The words of a label in curly quotation marks, one or more, separated by commas; the label's own words. */
    private static final String LABEL_WORDS = "\u201C[^\u201C\u201D]+\u201D(, \u201C[^\u201C\u201D]+\u201D)*";

    /** 0. A type label on a specimen that is confirmed not to be type material: D. The whole value has the agreed form
     *  (Brian, 2026-12-26) or the wording before it (2026-12-24, kept until TaxonWorks has the new one everywhere). It
     *  stands before DENIES, which its words "not type" would meet. In TaxonWorks it is a verbatimTypeStatus
     *  (TaxonWorksTransformer). */
    public static final String LABEL_FORM = "^(type of .+ [(]historical type label; not type material[)]"
        + "|historical type label [(]not type material[)]: " + LABEL_WORDS + " of [^ ].*)$";

    /** 0b. A type label whose status is unresolved, in the agreed form: C, whatever type words the label has. The name
     *  can be missing, when no label names a taxon. */
    public static final String REVIEW_FORM = "^historical type label [(]requires review[)]: " + LABEL_WORDS + "( of [^ ].*)?$";

    /** 0c. A specimen under review whose labels have no type word (Brian, 2026-12-27, D-717): C. */
    public static final String REVIEW_TEXT = "^type status requires review: [A-Za-z].*$";

    /** 0d. In the original type series, role as lectotype or paralectotype not known (Brian, 2026-12-27, D-717): B. It
     *  stands before UNCERTAIN, which its words "type series" would meet. */
    public static final String SERIES_FORM = "^original type series [(]role unresolved[)]: [A-Za-z].*$";

    /** 1. The value says it is not a type, or is a placeholder. */
    public static final String DENIES =
        "(^|[^a-z])not (a |the )?(type|labell?ed)|(^|[^a-z])no type|(^|[^a-z])non[- ]?type|^(no|none|n/?a|-+|[?]+)$";

    /** 2. "same nest series" is not a type, unless the value starts with a type word of A or B (LEADS). */
    public static final String SAME_NEST = "same nest series";
    /** The letters "typ" of a type word as people write them: typ, with a doubled letter (tyyp), with two letters
     *  swapped (tpy, ytp), or without the t (holoype). Used only after a kind's own stem (holo, lecto, ...). */
    static final String TYP = "(t+y+p|tpy|ytp|yp)";
    public static final String LEADS = "^[0-9 ]*(holo|lect?o|neo|syn|para|paralect?o)" + TYP;

    /** 3. Uncertain or informal: C whatever word follows ("possibly syntype of ...", "holotype (?)"). */
    public static final String UNCERTAIN = "[?]|possib|probabl|unknown|uncertain|doubtful|type series";

    /** 4. Mixed: two or more DIFFERENT kinds in one value ("Holotype, Paratype of ...", "holotype, 1 paratype"): C
     *  until reviewed one by one. Each kind at the start of a word; misspellings go to their word. */
    public static final String KIND_HOLOTYPE = "(^|[^a-z])holo" + TYP;
    public static final String KIND_LECTOTYPE = "(^|[^a-z])lect?o" + TYP;
    public static final String KIND_NEOTYPE = "(^|[^a-z])neo" + TYP;
    public static final String KIND_SYNTYPE = "(^|[^a-z])syn" + TYP;
    public static final String KIND_PARATYPE = "(^|[^a-z])para" + TYP;
    public static final String KIND_PARALECTOTYPE = "(^|[^a-z])paralect?o" + TYP;
    private static final String[] KINDS = {KIND_HOLOTYPE, KIND_LECTOTYPE, KIND_NEOTYPE, KIND_SYNTYPE, KIND_PARATYPE, KIND_PARALECTOTYPE};

    /** 5. A name-bearing type word at the start of a word (so not paralectotype, allolectotype); misspellings included. */
    public static final String NAME_BEARING_WORD = "(^|[^a-z])(holo|lect?o|neo|syn)" + TYP;

    /** 6. Other type material, at the start of a word (so not neoparatype, lectoparatype, paratopotype). */
    public static final String OTHER_WORD = "(^|[^a-z])(para|paralect?o)" + TYP;

    /** 7. Any other type word: a word that ENDS in type, types, typus or typi (type, typus, cotype, allotype, topotype,
     *  homotype, ...): C. The bare letters "typ" inside another word or code ("Typhlomyrmex", "extraction #TYP07")
     *  are no type word (production value of 2026-12-24). 8. No type word: not a type. */
    public static final String ANY_TYPE_WORD = "t+y+p(e|es|us|i)([^a-z]|$)";

    private static Pattern p(String regex) { return Pattern.compile(regex, Pattern.CASE_INSENSITIVE); }
    private static final Pattern P_LABEL_FORM = p(LABEL_FORM), P_REVIEW_FORM = p(REVIEW_FORM), P_REVIEW_TEXT = p(REVIEW_TEXT), P_SERIES = p(SERIES_FORM), P_DENIES = p(DENIES), P_SAME_NEST = p(SAME_NEST), P_LEADS = p(LEADS),
        P_UNCERTAIN = p(UNCERTAIN), P_NAME_BEARING = p(NAME_BEARING_WORD), P_OTHER = p(OTHER_WORD), P_ANY = p(ANY_TYPE_WORD);
    private static final Pattern[] P_KINDS = new Pattern[KINDS.length];
    static { for (int i = 0; i < KINDS.length; i++) P_KINDS[i] = p(KINDS[i]); }

    /** How many different kinds (holotype, lectotype, neotype, syntype, paratype, paralectotype) the value names. */
    public static int kinds(String typeStatus) {
        if (typeStatus == null) return 0;
        int n = 0;
        for (Pattern k : P_KINDS) if (k.matcher(typeStatus.trim()).find()) n++;
        return n;
    }

    /** The value has exactly one of the agreed forms of a historical type label (LABEL_FORM, REVIEW_FORM). */
    public static boolean isHistoricalLabel(String typeStatus) {
        return typeStatus != null && (P_LABEL_FORM.matcher(typeStatus.trim()).find() || P_REVIEW_FORM.matcher(typeStatus.trim()).find());
    }

    /**
     * The value is an explicit statement that stands before a structured type status (Brian, 2026-12-27, D-717: "yes I
     * approve"): under review (REVIEW_FORM, REVIEW_TEXT) or original type series, role unresolved (SERIES_FORM).
     * "Not type material" (LABEL_FORM) is not one: beside a structured type status that status stays (D-664).
     */
    public static boolean overridesTypeStatus(String text) {
        if (text == null) return false;
        String v = text.trim();
        return P_REVIEW_FORM.matcher(v).find() || P_REVIEW_TEXT.matcher(v).find() || P_SERIES.matcher(v).find();
    }

    /** What the pages show for REVIEW_TEXT and SERIES_FORM: the words of the status and the name with its author. */
    public record Statement(String status, String name) {
        public String text() { return status + " \u2014 " + name; }
    }

    /** The words of SERIES_FORM on the pages. */
    public static final String SERIES_LABEL = "Original type series. Individual status as lectotype or paralectotype unresolved.";

    /** The statement of a value in the form REVIEW_TEXT or SERIES_FORM; null for every other value. */
    public static Statement statement(String typeStatus) {
        if (typeStatus == null) return null;
        String v = typeStatus.trim();
        boolean review = P_REVIEW_TEXT.matcher(v).find();
        if (!review && !P_SERIES.matcher(v).find()) return null;
        return new Statement(review ? "Requires review" : SERIES_LABEL, v.substring(v.indexOf(": ") + 2).trim());
    }

    /**
     * A historical type label as the pages show it (Brian, 2026-12-26 10:34): two rows read from the one value. status:
     * "Not type material" or "Requires review"; words: the label's words with their quotation marks; name: the name the
     * label gives, with author and year ("" when it gives none).
     */
    public record HistoricalLabel(String status, String words, String name) {
        /** The second row: the words, a dash and the name. */
        public String text() { return name.isEmpty() ? words : words + " \u2014 " + name; }
    }

    /** The row label of the second row. */
    public static final String LABEL_ROW = "Historical type label";

    /** The two rows of a value in one of the agreed forms; null for every other value. The wording of 2026-12-24 does
     *  not hold the label's words: its second row reads "type of <name>". */
    public static HistoricalLabel historicalLabel(String typeStatus) {
        if (!isHistoricalLabel(typeStatus)) return null;
        String v = typeStatus.trim();
        boolean review = P_REVIEW_FORM.matcher(v).find();
        String status = review ? "Requires review" : "Not type material";
        int end = v.lastIndexOf('\u201D');
        if (!review && v.toLowerCase(java.util.Locale.ROOT).startsWith("type of "))
            return new HistoricalLabel(status, v.substring(0, v.lastIndexOf(" (")), "");
        String words = v.substring(v.indexOf('\u201C'), end + 1);
        String rest = v.substring(end + 1).trim();
        return new HistoricalLabel(status, words, rest.length() > 3 ? rest.substring(3).trim() : "");
    }

    /** The group of a type status value. */
    public static Group groupOf(String typeStatus) {
        if (typeStatus == null) return Group.NONE;
        String v = typeStatus.trim();
        if (v.isEmpty()) return Group.NONE;
        if (P_LABEL_FORM.matcher(v).find()) return Group.LABEL_ONLY;
        if (P_REVIEW_FORM.matcher(v).find() || P_REVIEW_TEXT.matcher(v).find()) return Group.HISTORICAL;
        if (P_SERIES.matcher(v).find()) return Group.OTHER;
        if (P_DENIES.matcher(v).find()) return Group.NOT_A_TYPE;
        if (P_SAME_NEST.matcher(v).find() && !P_LEADS.matcher(v).find()) return Group.NOT_A_TYPE;
        if (P_UNCERTAIN.matcher(v).find()) return P_ANY.matcher(v).find() || kinds(v) > 0 ? Group.HISTORICAL : Group.NOT_A_TYPE;
        if (kinds(v) > 1) return Group.HISTORICAL;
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

    /** SQL of kinds(...) > n for a column. */
    private static String kindsMoreThanSql(String column, int n) {
        StringBuilder sb = new StringBuilder("(");
        for (int i = 0; i < KINDS.length; i++) sb.append(i == 0 ? "" : " + ").append(rx(column, KINDS[i]));
        return sb.append(" > ").append(n).append(")").toString();
    }

    /** SQL of kinds(...) > 1 for a column. */
    private static String mixedSql(String column) { return kindsMoreThanSql(column, 1); }

    /** SQL of groupOf(...).letter() for a column (for example "s.type_status"): 'A', 'B', 'C', 'D', 'not' or 'none'. */
    public static String groupSql(String column) {
        String c = column;
        return "(case when " + c + " is null or trim(" + c + ") = '' then 'none'"
            + " when " + rx(c, LABEL_FORM) + " then 'D'"
            + " when " + rx(c, REVIEW_FORM) + " or " + rx(c, REVIEW_TEXT) + " then 'C'"
            + " when " + rx(c, SERIES_FORM) + " then 'B'"
            + " when " + rx(c, DENIES) + " then 'not'"
            + " when " + rx(c, SAME_NEST) + " and not " + rx(c, LEADS) + " then 'not'"
            + " when " + rx(c, UNCERTAIN) + " then if(" + rx(c, ANY_TYPE_WORD) + " or " + kindsMoreThanSql(c, 0) + ", 'C', 'not')"
            + " when " + mixedSql(c) + " then 'C'"
            + " when " + rx(c, NAME_BEARING_WORD) + " then 'A'"
            + " when " + rx(c, OTHER_WORD) + " then 'B'"
            + " when " + rx(c, ANY_TYPE_WORD) + " then 'C'"
            + " else 'not' end)";
    }

    private static String a(String alias) { return alias == null ? "specimen" : alias; }

    // Group C made visible (Brian, 2026-12-24 06:38: "Do not release this until group C is visible ... on the species
    // page, a separate line, clearly different from the type mark, such as 'Type status requires review', with a
    // link to those specimens; the same status in search. Then no name with historical type material loses every
    // sign of it.")

    /** The words for group C on pages and in search. */
    public static final String REVIEW_LABEL = "Type status requires review";

    /** The words for group D in search. */
    public static final String LABEL_ONLY_LABEL = "Historical type label \u2014 not type material";

    /** The search's "Type category" (parameter typeCategory): A, B, C or D, any case; "review" is C. Null for anything else. */
    public static Group category(String param) {
        if (param == null) return null;
        String v = param.trim().toLowerCase();
        if ("a".equals(v)) return Group.NAME_BEARING;
        if ("b".equals(v)) return Group.OTHER;
        if ("c".equals(v) || "review".equals(v)) return Group.HISTORICAL;
        if ("d".equals(v)) return Group.LABEL_ONLY;
        return null;
    }

    /** SQL condition of a type category for the specimen table under this alias; null when the parameter names none. */
    public static String categorySql(String alias, String param) {
        Group g = category(param);
        return g == null ? null : "(" + groupSql(a(alias) + ".type_status") + " = '" + g.letter() + "')";
    }

    /** How a search says its type category ("Type category: name-bearing type"; for C the review words). Null for none. */
    public static String categoryLine(String param) {
        Group g = category(param);
        if (g == null) return null;
        if (g == Group.LABEL_ONLY) return LABEL_ONLY_LABEL;
        return g == Group.HISTORICAL ? REVIEW_LABEL + " (" + g.label() + ")" : "Type category: " + g.label();
    }

    /** The "types" value a type search is recognised by (TypeOf.isTypeSearch): "on" when Type specimens only is on or a
     *  type category is chosen, else the value as it came. */
    public static String typesOrCategory(String types, String typeCategory) {
        return category(typeCategory) != null ? "on" : types;
    }

    /** What a row or a specimen page says beside the type status as written: the category of A and B, the review
     *  words for C, the category of D, nothing for a value that is no designation. */
    public static String categoryWords(String typeStatus) {
        Group g = groupOf(typeStatus);
        if (g == Group.HISTORICAL) return REVIEW_LABEL;
        if (g == Group.LABEL_ONLY) return g.label();
        return g.counted() ? g.label() : "";
    }

    /** SQL: group C and not red-flagged, the records behind a name's review line. */
    public static String reviewSql(String alias) {
        return "(" + groupSql(a(alias) + ".type_status") + " = 'C' and " + SpecimenDb.notRedFlagged(a(alias)) + ")";
    }

    /** The words of a species page for its red-flagged type records (Brian Fisher, 2026-12-24 07:21: "show a separate
     *  line, 'Type records flagged for review', linked to those records. Not counted, no type mark."). */
    public static final String FLAGGED_LABEL = "Type records flagged for review";

    /** SQL: a type designation (group A, B or C) on a red-flagged specimen, the records behind FLAGGED_LABEL. */
    public static String flaggedSql(String alias) {
        return "(" + groupSql(a(alias) + ".type_status") + " in ('A', 'B', 'C') and " + SpecimenDb.redFlagged(a(alias)) + ")";
    }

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
