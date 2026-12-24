package org.calacademy.antweb.search;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The compact table of the search results by species, genus or subfamily (search/advancedSearchResultsByTaxon-body.jsp,
 * 2026-12-19). Brian Fisher: the species list of Comoros and Mayotte was tall rows holding a name only. Each row now
 * has its specimens, imaged specimens and type specimens, and, for a search of 2 to 8 countries, the specimens of each
 * country, so a regional list shows which species occur where. Counts come from the search's own specimens; the rows
 * keep the order (and the index the Compare, Map and field guide tools use) of the session's taxonList.
 */
public final class TaxonTable {

    public static final int MAX_COUNTRY_COLUMNS = 8;

    private TaxonTable() { }

    /** One row of the table. */
    public static final class Row {
        public int specimens;
        public int imaged;
        public int types;
        final Map<String, Integer> byCountry = new HashMap<>();

        /** Specimens of this row collected in the country (0 when none). */
        public int in(String country) {
            Integer n = byCountry.get(country);
            return n == null ? 0 : n;
        }
    }

    /**
     * The rows of a list by genus or subfamily counted over the WHOLE search by the database (AdvancedSearch
     * .taxonCounts), for a search with more specimens than a result holds (SearchAction.getSpecimenSearchLimit):
     * until 24 Dec 2026 such a list was counted from the first 50,000 specimens and said that its counts were
     * incomplete. One call of add for each group of specimens of one family, subfamily, genus and country.
     */
    public static final class Whole {
        /** The specimens of the whole search. */
        public int specimens;
        /** A list by genus: the tally of the whole search by the one rule of taxonomic counts, for its second line
         *  (other families, names that are not genera). Always there for that list (AdvancedSearch.wholeSearch): a
         *  page never has some numbers of the whole search and others of the specimens held. */
        public SearchTally tally;
        private final String rank;
        private final Map<String, Row> byKey = new LinkedHashMap<>();
        private final Map<String, String[]> names = new LinkedHashMap<>();   // {family, subfamily, genus}, each once
        private final Map<String, Integer> byCountry = new LinkedHashMap<>();

        public Whole(String rank) {
            this.rank = "subfamily".equals(rank) ? "subfamily" : "genus";
        }

        public void add(String family, String subfamily, String genus, String country, int specimens, int imaged, int types) {
            this.specimens += specimens;
            String name = "genus".equals(rank) ? genus : subfamily;
            String k = name == null ? "" : name.trim().toLowerCase(Locale.ROOT);
            Row row = byKey.computeIfAbsent(k, x -> new Row());
            // each family, subfamily and name once: a genus of ants that a beetle genus is named like is listed too
            names.putIfAbsent(family + "|" + subfamily + "|" + k, new String[] {family, subfamily, "genus".equals(rank) ? genus : null});
            row.specimens += specimens;
            row.imaged += imaged;
            row.types += types;
            if (country != null && !country.trim().isEmpty()) {
                row.byCountry.merge(country.trim(), specimens, Integer::sum);
                byCountry.merge(country.trim(), specimens, Integer::sum);
            }
        }

        /** The rows in the order of taxa, as rows(specimens, taxa, rank) gives them for a search that is held whole. */
        public List<Row> rows(List<ResultItem> taxa, String rank) {
            List<Row> rows = new ArrayList<>();
            if (taxa != null) for (ResultItem t : taxa) {
                Row row = t == null ? null : byKey.get(key(t, rank));
                rows.add(row == null ? new Row() : row);
            }
            return rows;
        }

        /** The countries of the whole search, as countries(specimens). */
        public List<String> countries() {
            return ranked(byCountry);
        }

        /** A row for every genus (or subfamily) of the whole search: the list is made of these and of the specimens
         *  the result holds (AdvancedSearchResults.setTaxaOfSearch), so a genus whose specimens all lie beyond the
         *  limit is listed too. The status is left for the list to fill in (its genus row's). */
        public List<ResultItem> taxa(String rank) {
            List<ResultItem> taxa = new ArrayList<>();
            for (String[] n : names.values()) {
                String name = "genus".equals(rank) ? n[2] : n[1];
                if (name == null || name.trim().isEmpty()) continue;
                taxa.add(ResultItem.ofTaxon(n[0], n[1], n[2], null));
            }
            return taxa;
        }
    }

    /** The key a specimen and a row share: the full name for species, else the genus or subfamily, in lower case. */
    static String key(ResultItem item, String rank) {
        String k;
        if ("genus".equals(rank)) k = item.getGenus();
        else if ("subfamily".equals(rank)) k = item.getSubfamily();
        else k = item.getFullName();
        return k == null ? "" : k.trim().toLowerCase(Locale.ROOT);
    }

    /** Rows in the order of taxa (the session's taxonList), counted from specimens (the search's results). */
    public static List<Row> rows(List<ResultItem> specimens, List<ResultItem> taxa, String rank) {
        Map<String, Row> byKey = new HashMap<>();
        List<Row> rows = new ArrayList<>();
        if (taxa != null) {
            for (ResultItem t : taxa) {
                Row row = new Row();
                rows.add(row);
                if (t != null) byKey.putIfAbsent(key(t, rank), row);
            }
        }
        if (specimens != null) {
            for (ResultItem s : specimens) {
                if (s == null) continue;
                Row row = byKey.get(key(s, rank));
                if (row == null) continue;
                row.specimens++;
                if (antImaged(s)) row.imaged++;
                if (countedType(s)) row.types++;
                String c = s.getCountry();
                if (c != null && !c.trim().isEmpty()) row.byCountry.merge(c.trim(), 1, Integer::sum);
            }
        }
        return rows;
    }

    /** A specimen with an image of the ant itself (any image that is not a label; CompareImages.ANT_IMAGE): what Compare
     *  images and View images count (23 Dec 2026: a specimen with a label image only made "Imaged 20" here beside
     *  "19 specimens" there). A row read without that count (below 0) is imaged when it has any image. */
    static boolean antImaged(ResultItem s) {
        return s.getAntImageCount() >= 0 ? s.getAntImageCount() > 0 : s.getImageCount() > 0 || s.getHasImages();
    }

    /** A row that counts as a type specimen record: TypeStatus group A or B, and never a red-flagged one, also when the
     *  search shows red-flagged specimens (D-TYP-2). The Types column, its download and the summary (SearchTally). */
    static boolean countedType(ResultItem s) {
        return org.calacademy.antweb.TypeStatus.isTypeSpecimen(s.getType(), s.isRedFlagged() ? "red" : null);
    }

    /** The countries of the search, most specimens first, when there are 2 to MAX_COUNTRY_COLUMNS; else none. */
    public static List<String> countries(List<ResultItem> specimens) {
        Map<String, Integer> counts = new LinkedHashMap<>();
        if (specimens != null) {
            for (ResultItem s : specimens) {
                if (s == null || s.getCountry() == null || s.getCountry().trim().isEmpty()) continue;
                counts.merge(s.getCountry().trim(), 1, Integer::sum);
            }
        }
        return ranked(counts);
    }

    private static List<String> ranked(Map<String, Integer> counts) {
        List<String> list = new ArrayList<>(counts.keySet());
        if (list.size() < 2 || list.size() > MAX_COUNTRY_COLUMNS) return new ArrayList<>();
        list.sort((a, b) -> counts.get(b).equals(counts.get(a)) ? a.compareToIgnoreCase(b) : counts.get(b) - counts.get(a));
        return list;
    }

    private static String cell(String value) {
        return value == null ? "" : value.replaceAll("[\\t\\r\\n]+", " ").trim();
    }

    private static String capital(String value) {
        String v = cell(value);
        return v.isEmpty() ? v : v.substring(0, 1).toUpperCase(Locale.ROOT) + v.substring(1);
    }

    /**
     * The table as a tab-delimited file (the Download of the species list, 2026-12-21): the name, Specimens, Imaged,
     * Types and a column per country (the same 2 to 8 countries as on the page), one line a row, in the order of taxa.
     */
    public static String tsv(List<ResultItem> specimens, List<ResultItem> taxa, String rank) {
        return tsv(rows(specimens, taxa, rank), countries(specimens), taxa, rank);
    }

    /** The same for a list counted over the whole search (a search above the limit of rows a result holds). */
    public static String tsv(Whole whole, List<ResultItem> taxa, String rank) {
        return tsv(whole.rows(taxa, rank), whole.countries(), taxa, rank);
    }

    private static String tsv(List<Row> rows, List<String> countries, List<ResultItem> taxa, String rank) {
        StringBuilder b = new StringBuilder();
        b.append("genus".equals(rank) ? "Genus" : "subfamily".equals(rank) ? "Subfamily" : "Species").append("\tSpecimens\tImaged\tType specimen records");
        for (String c : countries) b.append('\t').append(cell(c));
        b.append('\n');
        for (int i = 0; taxa != null && i < taxa.size(); i++) {
            ResultItem t = taxa.get(i);
            if (t == null) continue;
            Row row = rows.get(i);
            b.append(capital("genus".equals(rank) ? t.getGenus() : "subfamily".equals(rank) ? t.getSubfamily() : t.getFullName()));
            b.append('\t').append(row.specimens).append('\t').append(row.imaged).append('\t').append(row.types);
            for (String c : countries) b.append('\t').append(row.in(c));
            b.append('\n');
        }
        return b.toString();
    }

    /** A morphospecies: a name of status morphotaxon, as on every list (definitions D-NAM-3; the audit of 23 Dec
     *  2026: this guessed from a digit or an underscore in the epithet, so a code without one was "named" and a valid
     *  name with one a morphospecies). The status is the one of the row's specimens. */
    static boolean isMorpho(ResultItem t) {
        return t != null && IdentificationLevel.of(t) == IdentificationLevel.MORPHOSPECIES;
    }

    /** A genus not identified to species: species "(indet)" or "indet" (eye check 19 Dec: was counted as named). */
    static boolean isIndet(ResultItem t) {
        return t != null && IdentificationLevel.of(t).isUnidentified();
    }

    /** A row that counts as a species: named or morphospecies (the one rule, IdentificationLevel; 23 Dec 2026).
     *  Unidentified material and names AntCat calls unidentifiable or unrecognized are not species. */
    static boolean isSpecies(ResultItem t) {
        return t != null && IdentificationLevel.of(t).countsAsSpecies();
    }

    /** The same rule for an epithet and a status read from the database (CompareImages.speciesWithImages): a name
     *  not identified to species is never listed or counted as a species with images (settled; the Mayotte test of
     *  View images). */
    public static boolean isIndet(String species, String status) {
        if (species == null) return false;
        return IdentificationLevel.isIndetEpithet(species) || org.calacademy.antweb.Status.INDETERMINED.equals(status);
    }

    /** A row of the Species list that counts in "N with images": a species (named or morphospecies; "(indet)" is
     *  not a species) with an imaged specimen. The N of View images and Compare images ("N species with images",
     *  CompareImages.speciesWithImages) by the same rule. Genus and subfamily lists: every row with images. */
    static boolean imagedSpecies(String rank, ResultItem t, Row row) {
        if (row == null || row.imaged <= 0) return false;
        boolean species = !"genus".equals(rank) && !"subfamily".equals(rank);
        return !species || isSpecies(t);
    }

    /** "X named, Y morphospecies, Z not identified to species. I with images, T with type specimens." (genus,
     *  subfamily: no split). The count itself is in the heading above ("27 species (from 4,565 specimens)") and is
     *  not said again; a part with zero is left out (wording review, 22 Dec 2026). Nothing to say: "". */
    public static String summary(List<ResultItem> taxa, List<Row> rows, String rank) {
        int n = taxa == null ? 0 : taxa.size();
        int morpho = 0, indet = 0, imaged = 0, typed = 0;
        for (int i = 0; i < n; i++) {
            if ("species".equals(rank) && isIndet(taxa.get(i))) indet++;
            else if ("species".equals(rank) && isMorpho(taxa.get(i))) morpho++;
            if (i < rows.size() && imagedSpecies(rank, taxa.get(i), rows.get(i))) imaged++;
            if (i < rows.size() && rows.get(i).types > 0) typed++;
        }
        List<String> kinds = new ArrayList<>(), have = new ArrayList<>();
        if ("species".equals(rank)) {
            if (n - morpho - indet > 0) kinds.add(String.format(Locale.US, "%,d named", n - morpho - indet));
            if (morpho > 0) kinds.add(String.format(Locale.US, "%,d morphospecies", morpho));
            if (indet > 0) kinds.add(String.format(Locale.US, "%,d not identified to species", indet));
        }
        if (imaged > 0) have.add(String.format(Locale.US, "%,d with images", imaged));
        if (typed > 0) have.add(String.format(Locale.US, "%,d with type specimens", typed));
        StringBuilder b = new StringBuilder();
        if (!kinds.isEmpty()) b.append(String.join(", ", kinds)).append('.');
        if (!have.isEmpty()) b.append(b.length() > 0 ? " " : "").append(String.join(", ", have)).append('.');
        return b.toString();
    }
}
