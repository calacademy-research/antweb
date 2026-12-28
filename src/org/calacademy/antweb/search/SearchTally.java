package org.calacademy.antweb.search;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * What the specimens of a search add up to, by the one rule of taxonomic counts (IdentificationLevel; Brian Fisher,
 * 23 Dec 2026): the species (named and morphospecies, each distinct name once), the specimens and the imaged
 * specimens of the whole search, and, said apart so the numbers add up, the unidentified material (specimens
 * identified only to genus, subfamily or family, one group a name such as "Pheidole (indet)") and the names AntCat
 * calls unidentifiable or unrecognized, and the specimens of other families, which are not ants (otherFamilies; 21
 * October and 23 December 2026: a search that finds non-ants says so, never calls them unrecognized names, and
 * shows them). Red-flagged specimens the search left out are not among its rows, so they
 * are in none of this. Read by the count lines (ResultCounts.speciesLines) and the Species list's sections
 * (web/search/advancedSearchResultsByTaxon-body.jsp). No database. Tests: IndetCountsTest, IndetSearchDbTest.
 */
public final class SearchTally {

    /** One name of the sections under the Species list, with its specimens of the search. */
    public static final class Group {
        public final String name;                 // "Pheidole (indet)"; a name not recognized: "Pheidole xyz"
        public final IdentificationLevel level;
        public String status;                     // of a name not recognized: unidentifiable or unrecognized
        public String pageParams;                 // of a name not recognized: the parameters of its page
        public String family;                     // of a name of another family: the family, "Gryllidae"
        public int specimens;
        public int imaged;
        final Set<String> genusValues = new LinkedHashSet<>();
        final Set<String> speciesValues = new LinkedHashSet<>();
        final Set<String> subfamilyValues = new LinkedHashSet<>();
        final Set<String> familyValues = new LinkedHashSet<>();

        Group(String name, IdentificationLevel level) {
            this.name = name;
            this.level = level;
        }

        /**
         * The criteria that find exactly this group's specimens within the search (parameter, value), or null when
         * the search form has no criterion that can say it (the group's specimens differ in the field searched).
         * Genus: genus equals and species equals "(indet)"; subfamily or family: the genus field's placeholder; a name
         * not recognized: the taxon name equals it; a name of another family: its family, genus and epithet.
         */
        public Map<String, String> criteria() {
            Map<String, String> c = new LinkedHashMap<>();
            if (level == IdentificationLevel.OTHER_FAMILY) {   // its family, genus and epithet, each as it is stored
                if (familyValues.size() != 1 || genusValues.size() != 1 || speciesValues.size() != 1) return null;
                String f = familyValues.iterator().next(), g = genusValues.iterator().next(), sp = speciesValues.iterator().next();
                if (f.isEmpty() || g.isEmpty() || sp.isEmpty()) return null;
                c.put("family", f);
                c.put("familySearchType", "equals");
                c.put("genus", g);
                c.put("genusSearchType", "equals");
                c.put("species", sp);
                c.put("speciesSearchType", "equals");
                return c;
            }
            if (level == IdentificationLevel.NOT_RECOGNIZED) {   // the name itself, whole (a subspecies under its own name)
                c.put("name", name.toLowerCase(Locale.ROOT));
                c.put("searchType", "equals");
                return c;
            }
            if (genusValues.size() != 1) return null;
            c.put("genus", genusValues.iterator().next());
            c.put("genusSearchType", "equals");
            if (level == IdentificationLevel.GENUS) {
                if (speciesValues.size() != 1) return null;
                c.put("species", speciesValues.iterator().next());
                c.put("speciesSearchType", "equals");
            }
            if (level == IdentificationLevel.SUBFAMILY) {
                if (subfamilyValues.size() != 1) return null;
                c.put("subfamily", subfamilyValues.iterator().next());
                c.put("subfamilySearchType", "equals");
            }
            return c;
        }
    }

    public int specimens;
    public int imaged;
    /** Valid names: species and subspecies; subspecies: those of them that are subspecies (said apart, D-732). */
    public int named;
    public int subspecies;
    public int morpho;
    /** Species (named or morphospecies) with an imaged specimen, with a type specimen. */
    public int speciesImaged;
    public int speciesTyped;
    public final List<Group> unidentified = new ArrayList<>();
    public final List<Group> notRecognized = new ArrayList<>();
    /** The names of the specimens of other families (not ants), by name; each with its family. */
    public final List<Group> otherFamilies = new ArrayList<>();
    private final Set<String> unidentifiedEpithets = new LinkedHashSet<>();

    private SearchTally() { }

    public int species() { return named + morpho; }

    private static int sum(List<Group> groups, boolean imaged) {
        int n = 0;
        for (Group g : groups) n += imaged ? g.imaged : g.specimens;
        return n;
    }

    public int unidentifiedSpecimens() { return sum(unidentified, false); }
    public int unidentifiedImaged() { return sum(unidentified, true); }
    public int notRecognizedSpecimens() { return sum(notRecognized, false); }
    public int notRecognizedImaged() { return sum(notRecognized, true); }
    public int otherFamilySpecimens() { return sum(otherFamilies, false); }
    public int otherFamilyImaged() { return sum(otherFamilies, true); }

    /** How many other families the search's non-ant specimens are in. */
    public int otherFamilyCount() {
        Set<String> families = new LinkedHashSet<>();
        for (Group g : otherFamilies) families.add(low(g.family));
        return families.size();
    }

    /** "genus", "subfamily" or "family" when all unidentified material is identified to that rank; "mixed" when the
     *  ranks differ; null when there is none. */
    public String unidentifiedRank() {
        String rank = null;
        for (Group g : unidentified) {
            if (rank == null) rank = g.level.onlyTo();
            else if (!rank.equals(g.level.onlyTo())) return "mixed";
        }
        return rank;
    }

    /**
     * The criteria that find all the unidentified material of the search, or null when no criterion of the search
     * form can say it: species equals "(indet)", when every unidentified specimen has that one epithet (a specimen
     * with it is never a species, so the criterion finds no other).
     */
    public Map<String, String> unidentifiedCriteria() {
        if (unidentified.isEmpty() || unidentifiedEpithets.size() != 1) return null;
        String epithet = unidentifiedEpithets.iterator().next();
        if (!IdentificationLevel.isIndetEpithet(epithet)) return null;
        Map<String, String> c = new LinkedHashMap<>();
        c.put("species", epithet);
        c.put("speciesSearchType", "equals");
        return c;
    }

    private static String low(String value) {
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
    }

    private static String capital(String value) {
        String v = value == null ? "" : value.trim();
        return v.isEmpty() ? v : v.substring(0, 1).toUpperCase(Locale.ROOT) + v.substring(1);
    }

    /** Whether the name has a subspecies epithet (a blank or "null" is none). */
    static boolean isSubspecies(String subspecies) {
        String s = low(subspecies);
        return !s.isEmpty() && !"null".equals(s);
    }

    private final Map<String, int[]> speciesRows = new TreeMap<>();          // name -> {morpho, imaged specimens, type specimens, subspecies}
    private final Map<String, Group> unidentifiedRows = new TreeMap<>(), notRecognizedRows = new TreeMap<>(), otherFamilyRows = new TreeMap<>();

    /** Adds n specimens of one name (imaged, typed: how many of them are imaged, are types). */
    private void add(String family, String subfamily, String genus, String species, String subspecies, String status, String fullName, String pageParams, int n, int imagedN, int typedN) {
        specimens += n;
        imaged += imagedN;
        IdentificationLevel level = IdentificationLevel.of(family, subfamily, genus, species, status);
        if (level.countsAsSpecies()) {
            int[] row = speciesRows.computeIfAbsent(low(fullName), k -> new int[4]);
            if (isSubspecies(subspecies)) row[3] = 1;
            if (level == IdentificationLevel.MORPHOSPECIES) row[0] = 1;
            row[1] += imagedN;
            row[2] += typedN;
            return;
        }
        Group g;
        if (level == IdentificationLevel.OTHER_FAMILY) {   // not an ant: under its name, with its family
            g = otherFamilyRows.computeIfAbsent(low(fullName) + " " + low(family), k -> new Group(capital(fullName), level));
            g.family = capital(low(family));
            if (g.pageParams == null) g.pageParams = pageParams;
        } else if (level.isUnidentified()) {
            String name = IdentificationLevel.unidentifiedName(subfamily, genus, species, status);
            // genus first, then subfamily, then family, each by name
            g = unidentifiedRows.computeIfAbsent(level.ordinal() + " " + name.toLowerCase(Locale.ROOT), k -> new Group(name, level));
            unidentifiedEpithets.add(low(species));
        } else {
            g = notRecognizedRows.computeIfAbsent(low(fullName), k -> new Group(capital(fullName), level));
            g.status = status;
            if (g.pageParams == null) g.pageParams = pageParams;
        }
        g.specimens += n;
        g.imaged += imagedN;
        g.genusValues.add(low(genus));
        g.speciesValues.add(low(species));
        g.subfamilyValues.add(low(subfamily));
        g.familyValues.add(low(family));
    }

    private SearchTally done() {
        for (int[] row : speciesRows.values()) {
            if (row[0] == 1) morpho++; else named++;
            if (row[0] != 1 && row[3] == 1) subspecies++;
            if (row[1] > 0) speciesImaged++;
            if (row[2] > 0) speciesTyped++;
        }
        unidentified.addAll(unidentifiedRows.values());
        notRecognized.addAll(notRecognizedRows.values());
        otherFamilies.addAll(otherFamilyRows.values());
        return this;
    }

    /** The tally of a search's specimens (its rows, after its filters). */
    public static SearchTally of(List<ResultItem> specimens) {
        SearchTally t = new SearchTally();
        if (specimens != null) for (ResultItem s : specimens) {
            if (s == null) continue;
            boolean type = TaxonTable.countedType(s);
            t.add(s.getFamily(), s.getSubfamily(), s.getGenus(), s.getSpecies(), s.getSubspecies(), s.getStatus(), s.getFullName(), s.getPageParams(), 1, TaxonTable.antImaged(s) ? 1 : 0, type ? 1 : 0);
        }
        return t.done();
    }

    /** The columns of countsSql, in their order. */
    public static final String COUNT_COLUMNS = "sp.subfamily, sp.genus, sp.species, sp.subspecies, sp.status";

    /** The family, read after the two counts (the eighth column) and grouped by with COUNT_COLUMNS. */
    public static final String COUNT_SQL_FAMILY = "sp.family";

    /**
     * The same tally counted by the database, for a view that does not hold the search's rows (View images): one row
     * a name, {subfamily, genus, species, subspecies, status, specimens, specimens with an image of the ant, family};
     * the query: "select " + COUNT_COLUMNS + ", count(distinct sp.code), count(distinct image.image_of_id), " +
     * COUNT_SQL_FAMILY over the search's specimens left joined to their images of the ant, grouped by COUNT_COLUMNS
     * and COUNT_SQL_FAMILY (AdvancedSearch.tally). A row without the family is an ant's.
     */
    public static SearchTally ofCounts(List<String[]> rows) {
        SearchTally t = new SearchTally();
        if (rows != null) for (String[] r : rows) {
            String name = (low(r[1]) + " " + low(r[2]) + " " + low(r[3])).trim();
            t.add(r.length > 7 ? r[7] : null, r[0], r[1], r[2], r[3], r[4], name, null, Integer.parseInt(r[5]), Integer.parseInt(r[6]), 0);
        }
        return t.done();
    }
}
