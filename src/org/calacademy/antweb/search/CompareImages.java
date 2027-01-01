package org.calacademy.antweb.search;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;

import com.google.gson.Gson;

/**
 * Compare images (2026-12-10, the ant team in Madagascar): the data of the page that shows the images of a few
 * species side by side (an Advanced Search with Output "Compare images"; AdvancedSearch.compareImages reads the
 * rows, web/search/compareImages-body.jsp draws them). One column a species or subspecies, in the order the names
 * were pasted into the taxon name box (a subspecies after its species; a pasted name without images keeps an empty
 * column; other names follow by name). In a column the specimens with a head, profile or dorsal image: first the
 * specimens a curator picked to stand for a species (its default specimen, taxon_prop; Brian 2026-12-12: type images
 * are often poor), then, for a caste no curator picked, the specimen AntWeb suggests (setSuggested, 2026-12-13), then
 * type specimens (holotype, lectotype, neotype; syntype; paratype, paralectotype; other types),
 * then by country and code. A specimen's caste is worker, major (a worker whose subcaste names a major or soldier), queen, male or
 * other. Label and other shots are left out. No database here. Tests: CompareImagesTest, tests/e2e/test_compare_images.py.
 */
public final class CompareImages {

    /** Species shown at a time. */
    public static final int MAX_SPECIES = 10;
    /** Image rows read; a search of a few species stays far below. */
    public static final int MAX_IMAGES = 6000;
    /** Specimens of a pasted list of codes shown at a time (Michele Esposito 2026-12-18: a list of about 270). */
    public static final int MAX_SPECIMENS = 300;

    /** The refusal of a search by names or other criteria with more imaged species than a page compares. */
    public static String tooManySpecies(int species) {
        return "Compare images shows up to " + MAX_SPECIES + " species at a time; this search finds " + String.format("%,d", species)
            + " with images. Add names or other criteria to the search (a list of names in the Taxonomic name box, one per line)."
            + " To see the images of particular specimens, paste their specimen codes in the Specimen code box instead: a list of codes is shown by specimen, up to "
            + MAX_SPECIMENS + " at a time.";
    }

    /** The codes of a list once each (any case; the first spelling kept), in order. */
    public static List<String> distinctCodes(List<String> codes) {
        List<String> out = new ArrayList<>();
        java.util.Set<String> seen = new java.util.HashSet<>();
        if (codes != null) for (String c : codes) {
            String t = c == null ? "" : c.trim();
            if (!t.isEmpty() && seen.add(t.toLowerCase(Locale.ROOT))) out.add(t);
        }
        return out;
    }

    /**
     * The codes of a pasted list that a view narrowed by ticks lists (22 Dec 2026), in the pasted order: those the
     * view finds, and those the whole search does not find either (they keep their "No match in this search" row).
     * A code the whole search finds but the view does not belongs to a species that is not ticked: left out.
     * Case does not count. inWhole null: nothing is known of the whole search, the list as it is.
     */
    public static List<String> codesOfTickedView(List<String> codes, java.util.Set<String> inView, java.util.Set<String> inWhole) {
        if (inWhole == null) return codes;
        java.util.Set<String> view = new java.util.HashSet<>(), whole = new java.util.HashSet<>();
        if (inView != null) for (String c : inView) view.add(low(c));
        for (String c : inWhole) whole.add(low(c));
        List<String> out = new ArrayList<>();
        for (String c : codes) if (view.contains(low(c)) || !whole.contains(low(c))) out.add(c);
        return out;
    }

    /** The fields of a page's place that Advanced Search has (Brian Fisher, 2026-12-18: place and taxon pages link
     *  View images and Compare species within their place). From Overviewable.getSearchCriteria(): null (no place)
     *  gives "", each kept field as "&key=value" URL-encoded; a place with none of these fields (a museum's
     *  name) gives null, so the page shows no link rather than a world-wide search under its name. A region and a
     *  subregion are search fields since 2026-12-21 (their countries); beside a country they are left out. */
    public static String placeSearch(String searchCriteria) {
        if (searchCriteria == null) return "";
        StringBuilder sb = new StringBuilder();
        for (String part : searchCriteria.split("&")) {
            int eq = part.indexOf('=');
            if (eq <= 0) continue;
            String key = part.substring(0, eq);
            if (!java.util.Set.of("country", "adm1", "bioregion", "project", "region", "subregion").contains(key)) continue;
            if (("region".equals(key) || "subregion".equals(key)) && ("&" + searchCriteria).contains("&country=")) continue;
            sb.append('&').append(key).append('=')
              .append(java.net.URLEncoder.encode(part.substring(eq + 1), java.nio.charset.StandardCharsets.UTF_8));
        }
        return sb.length() == 0 ? null : sb.toString();
    }

    /** Pages of MAX_SPECIMENS for n specimens (at least one). */
    public static int pages(int n) {
        return Math.max(1, (n + MAX_SPECIMENS - 1) / MAX_SPECIMENS);
    }

    /** A page number within 1 and the last page for n specimens. */
    public static int clampPage(int page, int n) {
        return Math.min(Math.max(1, page), pages(n));
    }

    /** The codes of one page (the page number kept in range). */
    public static List<String> page(List<String> codes, int page) {
        int p = clampPage(page, codes.size());
        int from = (p - 1) * MAX_SPECIMENS;
        return new ArrayList<>(codes.subList(Math.min(from, codes.size()), Math.min(from + MAX_SPECIMENS, codes.size())));
    }

    // ------------------------------------------------- images from all of AntWeb, or from the search only (2026-12-22)

    /** The address parameter of "Images from": all (the default, not written) or search. */
    public static final String IMAGES_FROM = "imagesFrom";

    /**
     * Brian Fisher, 2026-12-22 (from the place page of Mayotte: "if you are trying to ID a species known from Mayotte
     * you would want to see all images for those species ... that should be the default"): a search with a place among
     * its criteria names the SPECIES; their images come from all of AntWeb's specimens of those species, unless the
     * address says imagesFrom=search. A search without a place is never widened.
     */
    public static boolean imagesFromAll(String param, boolean placeCriteria) {
        return placeCriteria && !"search".equals(param == null ? "" : param.trim().toLowerCase(Locale.ROOT));
    }

    private static int count(String[] row) {
        try { return Integer.parseInt(row[3].trim()); } catch (Exception e) { return 0; }
    }

    /**
     * Of the names of a search ({genus, species, subspecies, imaged specimens, taxon name, status, family}:
     * imagedByNameSql), how many SPECIES have an image: a species and its subspecies count once ("up to 10
     * species"). Only species count toward the 10 (Brian Fisher, 23 Dec 2026, the audit rows, item 1: "Compare
     * images: "(indet)" does not count toward the 10 species."): a name not identified to species, a name AntCat
     * calls unidentifiable or unrecognized and a name of another family are not species (speciesWithImages, the one
     * rule: IdentificationLevel); their specimens stay in the comparison, in columns of their own.
     */
    public static int imagedSpecies(List<String[]> rows) {
        java.util.Set<String> species = new java.util.HashSet<>();
        for (String[] r : speciesWithImages(rows)) species.add(low(r[0]) + " " + low(r[1]));
        return species.size();
    }

    /**
     * The same number counted by the database, for a search whose images are its own (from: " from specimen as sp
     * ... join image ...", the images of the ant; where: the search's): the distinct genus and species of the
     * specimens that count as a species (IdentificationLevel.speciesSql).
     */
    public static String imagedSpeciesCountSql(String from, String where) {
        return "select count(distinct sp.genus, sp.species)" + from + where + IdentificationLevel.speciesSql("sp");
    }

    /**
     * The species with images of a search: the ONE count of "N species with images" for the chooser of Compare
     * images and for View images of all specimens (a reviewer on staging, 23 Dec 2026: Mystrium in Madagascar, the
     * chooser said 14 and the view opened from it 13; the chooser counted taxon names, the view distinct genus and
     * species, so a species and its subspecies were one there). A species here is a taxon name of the search, named
     * to genus and species (named or morphospecies, a subspecies under its own name; never a name not identified to
     * species, "(indet)": TaxonTable.isIndet), with at least one imaged specimen: the N of the Species list's "N with
     * images" and of One per species too ("the same number shown on two pages or two views must match", Brian
     * Fisher, 23 Dec 2026). rows: {genus, species, subspecies, imaged specimens, taxon name (may be left out), status
     * (may be left out), family (may be left out)}; returned: the rows that count, each name once, in their order.
     */
    public static List<String[]> speciesWithImages(List<String[]> rows) {
        Map<String, String[]> byName = new LinkedHashMap<>();
        if (rows != null) for (String[] r : rows) {
            if (r == null || r.length < 4) continue;
            String g = low(r[0]), sp = low(r[1]), ss = low(r[2]);
            if (g.isEmpty() || sp.isEmpty() || count(r) == 0) continue;
            // a name not identified to species is never listed or counted as a species (the Species list's rule)
            // (the one rule, IdentificationLevel: nor is a name AntCat calls unidentifiable or unrecognized)
            // (nor a name of another family: its specimens are not ants)
            if (!IdentificationLevel.of(r.length > 6 ? r[6] : null, null, r[0], r[1], r.length > 5 ? r[5] : null).countsAsSpecies()) continue;
            String name = r.length > 4 ? low(r[4]) : "";
            byName.putIfAbsent(name.isEmpty() ? g + " " + sp + (ss.isEmpty() ? "" : " " + ss) : name, r);
        }
        return new ArrayList<>(byName.values());
    }

    /** An image of the ant: any image that is not a label (head, profile, dorsal, ventral, field, any other view):
     *  AntWeb's one rule, ImageCounts.antImageSql, the condition of the home page and the place pages. An imaged
     *  specimen has at least one; a label image alone does not make a specimen "imaged". */
    public static final String ANT_IMAGE = org.calacademy.antweb.ImageCounts.antImageSql("image");
    /** Joins the images of the ant of a specimen sp. */
    public static final String ANT_IMAGE_JOIN = " join image on image.image_of_id = sp.code and " + ANT_IMAGE + " ";
    /** A specimen row's own count of images of the ant, over a left join of image (the Species list's Imaged
     *  column): a row without any image counts none. */
    public static final String ANT_IMAGES_OF_ROW = "sum(image.id is not null and " + ANT_IMAGE + ")";

    /**
     * The specimens a view of a search shows (the ONE definition, 23 Dec 2026). This search (names null): the
     * search's own specimens. All of AntWeb (names: the search's names that are named to species and have an image
     * of the ant somewhere in AntWeb): every specimen of those names, and the search's own specimens of its other
     * names ("(indet)" is every unidentified specimen of a genus in AntWeb: only those of the search are shown).
     * where: the search's " where ..."; flagOk: the red flag condition. Returned: " where ...".
     */
    public static String shownWhere(String where, String flagOk, java.util.Collection<String> names) {
        if (names == null) return where;
        return " where " + flagOk + " and (sp.taxon_name in (" + quotedNames(names) + ") or ("
            + where.trim().replaceFirst("^where\\s+", "") + "))";
    }

    /**
     * The ONE query of "species with images" and of each name's imaged specimens, for the chooser of Compare images
     * and for View images of all specimens (a reviewer on staging, 23 Dec 2026, Mystrium in Madagascar: the chooser
     * said 14 species, with "Mystrium (indet) · 1 specimen" and "Mystrium eques · 19 specimens"; the rows page 13
     * species and 20 rows of eques. The chooser had counted the imaged specimens of every name of the search in all
     * of AntWeb, "(indet)" too, which the rows page reads from the search only; and the rows page had counted a
     * specimen with a label image only, the chooser head, profile and dorsal images only). One row a taxon name with at
     * least one specimen that the view shows (shownWhere) and that has an image of the ant: {genus, species,
     * subspecies, those specimens, taxon name, status, family}; read with speciesWithImages. from: the search's " from specimen as
     * sp ...". The Species list counts the same in the rows of the search it holds (ANT_IMAGES_OF_ROW, TaxonTable).
     * Test: ImagedSpeciesAgreeDbTest.
     */
    public static String imagedByNameSql(String from, String where, String flagOk, java.util.Collection<String> names) {
        return "select min(sp.genus), min(sp.species), min(sp.subspecies), count(distinct sp.code), sp.taxon_name, min(sp.status), min(sp.family)" + from + ANT_IMAGE_JOIN
            + shownWhere(where, flagOk, names) + " group by sp.taxon_name";
    }

    /** The specimens with an image of the ant that the rows of imagedByNameSql count: their sum. */
    public static int imagedSpecimens(List<String[]> rows) {
        int n = 0;
        if (rows != null) for (String[] r : rows) n += count(r);
        return n;
    }

    /** The taxon names whose images are read from all of AntWeb: those with an image, named to species. "(indet)" is
     *  every unidentified specimen of a genus in AntWeb: its images stay those of the search. */
    public static List<String> widenNames(List<String[]> rows) {
        List<String> names = new ArrayList<>();
        if (rows != null) for (String[] r : rows) {
            if (count(r) > 0 && r[4] != null && !low(r[1]).isEmpty() && !low(r[1]).startsWith("(")) names.add(r[4]);
        }
        return names;
    }

    /** View images of all specimens reads them from all of AntWeb for a search of at most this many names (one query
     *  lists them); a search with more shows its own specimens. */
    public static final int MAX_WIDEN_NAMES = 300;

    /** A list of names for SQL "in (...)": each quoted; "''" for none. */
    public static String quotedNames(java.util.Collection<String> names) {
        StringBuilder b = new StringBuilder();
        for (String n : names) b.append(b.length() == 0 ? "" : ", ").append("'").append(n.replace("\\", "\\\\").replace("'", "''")).append("'");
        return b.length() == 0 ? "''" : b.toString();
    }

    // ------------------------------------------------------------------ View images, One per species (2026-12-22)

    /** The address parameter of View images' switch "Show: One per species | All specimens": 0 is all specimens, 1
     *  one per species (old links); none is the default, one per species where that makes sense (showsOne). */
    public static final String ONE = "one";

    /** one=0: all specimens. */
    public static boolean isAll(String param) {
        return "0".equals(param == null ? "" : param.trim());
    }

    /**
     * Whether View images shows one specimen per species (2026-12-22, Brian Fisher: "should View images be one per
     * species, which I think is what most people want to see first, and then give the option for all specimens?").
     * Never the default for a pasted list of codes (there one=1 chooses it among the list's own specimens, where the
     * list has more imaged specimens than species: setListOne, 23 Dec 2026); one=0 all specimens; one=1 one per species; without the parameter one per
     * species when the search has more than one name with images (imagedNames: the rows there would be), else all
     * the specimens (one row would be useless).
     */
    public static boolean showsOne(String param, boolean codeList, int imagedNames) {
        if (codeList || isAll(param)) return false;
        return isOne(param) || imagedNames > 1;
    }

    /** Whether the page offers the switch: not for a pasted list of codes, nor for a search that opened with all
     *  specimens because it has one species; after a choice in the address the way back is always there. */
    public static boolean oneOffered(String param, boolean codeList, int imagedNames) {
        if (codeList) return false;
        return isAll(param) || isOne(param) || imagedNames > 1;
    }

    public static boolean isOne(String param) {
        return "1".equals(param == null ? "" : param.trim());
    }

    /** Imaged specimens read for one page of One per species, at most (300 species; AntWeb has about 3 a species). */
    public static final int MAX_CANDIDATES = 20000;

    /** An imaged specimen that could stand for its species: what the choice looks at. */
    public static final class Candidate {
        final String taxonName, code, caste;
        final boolean type, fullSet, picked;
        final double rate;

        /** fullSet: it has a head, a profile and a dorsal image; picked: a curator picked it to stand for a taxon;
         *  rate: the pick rate of its photographer (Suggestion.artistPickRates). */
        public Candidate(String taxonName, String code, String caste, String subcaste, String typeStatus,
                         boolean fullSet, boolean picked, double rate) {
            this.taxonName = low(taxonName);
            this.code = code;
            this.caste = casteKey(caste, subcaste);
            this.type = typeRank(typeStatus) != 9;
            this.fullSet = fullSet;
            this.picked = picked;
            this.rate = rate;
        }

        // a specimen of a pasted list of codes, of the species key (listStands)
        private Candidate(String key, Specimen s, boolean fullSet, double rate) {
            this.taxonName = key;
            this.code = s.code;
            this.caste = s.caste;
            this.type = s.typeRank != 9;
            this.fullSet = fullSet;
            this.picked = s.picked;
            this.rate = rate;
        }
    }

    private static int casteOrder(String caste) {
        switch (caste) {
            case "worker": return 0;
            case "major": return 1;
            case "queen": return 2;
            case "male": return 3;
            default: return 4;
        }
    }

    /**
     * One specimen for each taxon name (lower case) of the candidates (Brian Fisher, 2026-12-22: "what if I just want
     * one of each species?"), the one Compare images' One per species shows on its opening caste: of the first caste
     * the species has (minor worker, major or soldier, queen, male, then specimens without a caste), the specimen a
     * curator picked, else the one AntWeb suggests (setSuggested: a full head, profile and dorsal set, a non-type
     * before a type, the photographer's pick rate, the code). A picked major does not stand in for a minor worker.
     */
    public static Map<String, String> onePerSpecies(List<Candidate> candidates) {
        // the caste, the curator's pick, then the one rule of the suggested specimen (Suggestion.BETTER), then the code
        Comparator<Candidate> better = Comparator.comparingInt((Candidate c) -> casteOrder(c.caste))
            .thenComparingInt(c -> c.picked ? 0 : 1)
            .thenComparing(c -> new Suggestion.Key(c.fullSet, c.type, c.rate), Suggestion.BETTER)
            .thenComparing(c -> c.code);
        Map<String, Candidate> best = new LinkedHashMap<>();
        if (candidates != null) for (Candidate c : candidates) {
            if (c.code == null || c.taxonName.isEmpty()) continue;
            Candidate b = best.get(c.taxonName);
            if (b == null || better.compare(c, b) < 0) best.put(c.taxonName, c);
        }
        Map<String, String> out = new LinkedHashMap<>();
        for (Map.Entry<String, Candidate> e : best.entrySet()) out.put(e.getKey(), e.getValue().code);
        return out;
    }

    private boolean onePerSpecies = false;

    /** View images shows one specimen per species: the page says so, and its total counts species. */
    public void setOnePerSpecies(boolean one) {
        onePerSpecies = one;
    }

    private boolean oneOffered = false;

    /** View images offers the switch "Show: One per species | All specimens". */
    public void setOneOffered(boolean offered) {
        oneOffered = offered;
    }

    // ---------------------------------- a pasted list of codes: One per species among its specimens (23 Dec 2026)

    private boolean listOne = false;
    private Map<String, Double> rates = null;   // specimen code to the pick rate of its photographer (setSuggested)

    /**
     * A pasted list of specimen codes with one=1 in the address (Brian Fisher, 23 Dec 2026: six codes of five species,
     * "how can you switch from viewing all specimens to just viewing species ... I don't see the option"). The list
     * still opens with all its specimens in the pasted order; the switch "Show: One per species | All specimens" is
     * offered when One per species would show fewer rows (listOneOffered), and one=1 then shows, for each species,
     * the specimen of the LIST that stands for it (listStands). The page's data keeps every row and names for each
     * the specimen that stands for it (stand); the page's script leaves the others out, so the report of the codes
     * (no match, no images) is the same in both states.
     */
    public void setListOne(boolean one) {
        listOne = one;
    }

    private static boolean antViews(Specimen s) {   // any view of the ant itself; a label alone is not one
        for (String k : s.shots.keySet()) if (!"l".equals(k)) return true;
        return false;
    }

    // A species (named or morphospecies) by the one rule of taxonomic counts: "(indet)", a name AntCat calls
    // unidentifiable or unrecognized and a name of another family are not (the audit rows, 23 Dec 2026: this read
    // the name for a parenthesis, so "Lioponera notinantcat" and a cricket were species).
    private static boolean toSpecies(Column col) {
        return col.level != null ? col.level.countsAsSpecies() : !col.name.contains("(");
    }

    /**
     * For each specimen of a pasted list (its code), the code of the specimen shown for it with One per species. Of
     * the list's specimens of a species (a taxon name: a subspecies is its own) with an image of the ant, the one
     * View images chooses everywhere (onePerSpecies: of the first caste the species has in the list, minor worker,
     * major, queen, male, then no caste, the curator's pick, else a full head, profile and dorsal set, a non-type
     * before a type, the photographer's pick rate, the code). A specimen not identified to species, or with a label
     * image only, stands for itself: it stays.
     */
    Map<String, String> listStands() {
        Map<String, String> stands = new java.util.HashMap<>();
        List<Candidate> candidates = new ArrayList<>();
        Map<String, String> keyOf = new java.util.HashMap<>();
        for (Map.Entry<String, Column> e : columns.entrySet()) {
            for (Specimen s : e.getValue().specimens.values()) {
                stands.put(s.code, s.code);
                if (!toSpecies(e.getValue()) || !antViews(s)) continue;
                keyOf.put(s.code, e.getKey());
                candidates.add(new Candidate(e.getKey(), s, fullSet(s), rates == null ? 0.0 : rates.getOrDefault(s.code, 0.0)));
            }
        }
        Map<String, String> chosen = onePerSpecies(candidates);
        for (Map.Entry<String, String> e : keyOf.entrySet()) stands.put(e.getKey(), chosen.get(e.getValue()));
        return stands;
    }

    // {rows with One per species that show a species, rows that stay as they are and show an ant (not identified to
    // species), specimens with an image of the ant}
    private int[] listOneCounts(Map<String, String> stands) {
        int species = 0, unnamed = 0, imaged = 0;
        for (Column col : columns.values())
            for (Specimen s : col.specimens.values()) {
                if (!antViews(s)) continue;
                ++imaged;
                if (!toSpecies(col)) ++unnamed;
                else if (s.code.equals(stands.get(s.code))) ++species;
            }
        return new int[] {species, unnamed, imaged};
    }

    private String imagesFrom = null;
    private java.util.Set<String> inSearch = null;

    /** "all" or "search" for a search with a place (the page shows the switch and says which); null: no switch. */
    public void setImagesFrom(String from) {
        imagesFrom = from;
    }

    public String getImagesFrom() {
        return imagesFrom;
    }

    private boolean imagesFromExplicit = false, shownInstead = false, fromCapped = false;

    /** View images of all specimens: This search is the default there, so the page's From switch writes either
     *  choice in the address (imagesFrom=all, imagesFrom=search). */
    public void setImagesFromExplicit(boolean explicit) {
        imagesFromExplicit = explicit;
    }

    /** The search has no imaged specimen, so the images of its species from all of AntWeb are shown instead: the
     *  count line says so (ResultCounts.viewImagesInstead). */
    public void setShownInstead(boolean instead) {
        shownInstead = instead;
    }

    public boolean isShownInstead() {
        return shownInstead;
    }

    /** All of AntWeb was chosen for a search of more names than MAX_WIDEN_NAMES: its own specimens are shown and the
     *  count line says so (ResultCounts.fromCapped). */
    public void setFromCapped(boolean capped) {
        fromCapped = capped;
    }

    public boolean isFromCapped() {
        return fromCapped;
    }

    /** With images from all of AntWeb: the codes the search itself found, marked on the page. */
    public void setInSearch(java.util.Collection<String> codes) {
        inSearch = new java.util.HashSet<>();
        if (codes != null) for (String c : codes) inSearch.add(low(c));
    }

    private int searchSpecimens = -1;   // the specimens of the search, imaged or not; -1: not counted
    private int speciesTotal = 0;       // View images of all specimens: the species its imaged specimens belong to

    /** The specimens the search finds, imaged or not: the first part of the count line (ResultCounts). */
    public void setSearchSpecimens(int specimens) {
        searchSpecimens = specimens;
    }

    /** The specimens the search finds, imaged or not; -1 when they were not counted (a pasted list of codes). */
    public int getSearchSpecimens() {
        return searchSpecimens;
    }

    /** View images of all specimens: the species with images of what it shows, counted as the chooser of Compare
     *  images counts its own (speciesWithImages). rows: {genus, species, subspecies, imaged specimens, taxon name}. */
    public void setSpeciesWithImages(List<String[]> rows) {
        speciesTotal = speciesWithImages(rows).size();
    }

    /** Imaged specimens of the columns for a choice of Compare images' switches: a view (h, p, d; all: any) and a
     *  caste (worker, major, queen, male; all: any), as the page's script counts them for its buttons. */
    int imagedSpecimens(String view, String caste) {
        int n = 0;
        for (Column col : columns.values())
            for (Specimen s : col.specimens.values())
                if (("all".equals(view) || s.shots.containsKey(view)) && ("all".equals(caste) || caste.equals(s.caste))) ++n;
        return n;
    }

    /**
     * The count line of the page (one form for every result view, 22 Dec 2026; ResultCounts): View images
     * "13 species with images · 184 specimens with images · 1–300 shown"; the chooser of Compare images "4,565
     * specimens · 27 species with images"; null for a pasted list of codes (its line reports the codes) and for a
     * comparison, whose line follows the Caste switch (countLines).
     */
    private SearchTally tally = null;

    /** View images of a search: what its specimens add up to by the one rule of taxonomic counts (SearchTally,
     *  counted by the database: AdvancedSearch.tally), for the count line of a result with only unidentified
     *  specimens and for the line that says the unidentified material apart. */
    public void setTally(SearchTally tally) {
        this.tally = tally;
    }

    public SearchTally getTally() {
        return tally;
    }

    String countLine() {
        if (chooser != null) return ResultCounts.compareChooser(searchSpecimens, chooser.size(), "all".equals(imagesFrom));
        if (specimenOrder == null || fromList) return null;
        int first = (page - 1) * MAX_SPECIMENS + 1, last = Math.min(page * MAX_SPECIMENS, total);
        // a result with only unidentified specimens (Brian Fisher, 23 Dec 2026, item 5): "0 species · 37 specimens ·
        // 12 imaged specimens. All 37 are identified only to genus."; the specimens and their images are shown
        if (viewCaste == null && tally != null && tally.specimens > 0 && tally.unidentifiedSpecimens() == tally.specimens && !shownInstead)
            return ResultCounts.onlyUnidentified(tally.specimens, tally.imaged, tally.unidentifiedRank(), onePerSpecies ? null : ResultCounts.shown(total, first, last));
        // a result with only specimens of other families (the audit rows, item 4): "0 species · 3 specimens · 1 imaged
        // specimen. All 3 are in another family (not ants)."; they are shown
        if (viewCaste == null && tally != null && tally.specimens > 0 && tally.otherFamilySpecimens() == tally.specimens && !shownInstead)
            return ResultCounts.onlyOtherFamilies(tally.specimens, tally.imaged, tally.otherFamilyCount(), onePerSpecies ? null : ResultCounts.shown(total, first, last));
        boolean fromAll = "all".equals(imagesFrom);   // One per species too (23 Dec 2026: its line did not say so)
        String line = ResultCounts.viewImages(onePerSpecies ? total : speciesTotal, total, onePerSpecies, first, last, searchSpecimens, fromAll && !shownInstead, viewCaste);
        // One per species from all of AntWeb also gives the search's own number (Brian Fisher, 23 Dec 2026, 17:50,
        // D-594: "140 species with images, from all of AntWeb · 122 with images from this search"); the tally is
        // already counted for this page: no further query
        if (viewCaste == null && onePerSpecies && fromAll && !shownInstead && total > 0 && tally != null) line = ResultCounts.viewImagesBoth(line, tally.speciesImaged);
        if (shownInstead && total > 0) return ResultCounts.viewImagesInstead(noImagesLine(), line);
        return fromCapped && total > 0 ? ResultCounts.fromCapped(line, MAX_WIDEN_NAMES) : line;
    }

    /** Compare images: the count line for each choice of View and Caste ("h|worker": "463 specimens · 21 workers
     *  with images"); null on the other pages. */
    Map<String, String> countLines() {
        if (chooser != null || specimenOrder != null) return null;
        return ResultCounts.compareImagesLines(searchSpecimens, "all".equals(imagesFrom), this::imagedSpecimens);
    }

    /** The columns (species) with an imaged specimen of a view and a caste: what One per species shows. */
    int imagedSpecies(String view, String caste) {
        return imagedColumns(view, caste, true);
    }

    /** The columns that are not species ("Lioponera (indet)") with an imaged specimen of a view and a caste: counted
     *  apart from the species (the one rule of taxonomic counts, 23 Dec 2026). */
    int imagedUnnamed(String view, String caste) {
        return imagedColumns(view, caste, false);
    }

    private int imagedColumns(String view, String caste, boolean species) {
        int n = 0;
        for (Column col : columns.values()) {
            if (toSpecies(col) != species) continue;
            boolean any = false;
            for (Specimen s : col.specimens.values())
                if (("all".equals(view) || s.shots.containsKey(view)) && ("all".equals(caste) || caste.equals(s.caste))) { any = true; break; }
            // every view: a species with only another view of the ant (ventral, field) is shown by that image, and
            // has images by the one rule (23 Dec 2026: the line said 6 species where the Species list said 8)
            if (!any && "all".equals(view))
                for (String[] of : col.otherOf.values()) if ("all".equals(caste) || caste.equals(of[0])) { any = true; break; }
            if (any) ++n;
        }
        return n;
    }

    /** Compare images with Show = One per species: the count line for each choice of View and Caste. */
    Map<String, String> countLinesOne() {
        if (chooser != null || specimenOrder != null) return null;
        return ResultCounts.compareImagesLinesOne(searchSpecimens, "all".equals(imagesFrom), this::imagedSpecies, this::imagedUnnamed);
    }

    private int page = 1, pageCount = 1, total = 0;
    private List<String> rawPasted = null;
    private List<Map<String, Object>> chooser = null;   // over MAX_SPECIES: the species to choose from

    /** Over MAX_SPECIES (reviews of 18 Dec: a limit leads on): the search's species with their imaged specimens, as
        {genus, species, subspecies, count}; the page lets the visitor choose up to MAX_SPECIES, most specimens first. */
    public void setChooser(List<String[]> species) {
        chooser = new ArrayList<>();
        // what it lists is what its line counts (speciesWithImages, shared with View images): a name without an
        // image is not offered (the species of a search with images counted in all of AntWeb)
        for (String[] r : speciesWithImages(species)) {
            String g = low(r[0]), sp = low(r[1]), ss = low(r[2]);
            int n = count(r);
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("name", g.substring(0, 1).toUpperCase(Locale.ROOT) + g.substring(1) + " " + sp + (ss.isEmpty() ? "" : " " + ss));
            m.put("specimens", n);
            chooser.add(m);
        }
        chooser.sort((a, b) -> Integer.compare((Integer) b.get("specimens"), (Integer) a.get("specimens")));
    }

    private int viewAllSpecimens = -1;

    /** The chooser: the specimens View images (all specimens) would show for this search, named on the button that
     *  leads there (ResultCounts.viewAll); below 0: not counted. */
    public void setViewAllSpecimens(int specimens) {
        viewAllSpecimens = specimens;
    }

    /** A search by a pasted list of specimen codes: the page lists every code, also those without images. */
    public boolean isPastedList() {
        return rawPasted != null;
    }

    public boolean isChooser() {
        return chooser != null;
    }
    private String readUpTo = null;
    private final java.util.Set<String> readCodes = new java.util.HashSet<>();   // codes whose rows were read (lower case)   // the image rows were cut at this code (MAX_IMAGES): it and later codes not all read

    /** The code at which the image rows were cut (review of #489: those codes are "not shown", not "without images"). */
    public void setReadUpTo(String code) {
        readUpTo = code == null ? null : low(code);
    }   // the pasted entries as pasted, repeats included (for the input report)

    /** The pasted codes as pasted, repeats included: the input report counts them (the page shows each code once). */
    public void setRawPasted(List<String> codes) {
        rawPasted = codes == null ? null : new ArrayList<>(codes);
    }
    private boolean fromList = true;

    /** View images in pages: this page, the number of pages, all specimens (or codes) and whether they were pasted. */
    public void setPaging(int page, int pageCount, int total, boolean fromList) {
        this.page = page;
        this.pageCount = pageCount;
        this.total = total;
        this.fromList = fromList;
    }

    /** The refusal of a pasted list of specimen codes with more imaged specimens than a page shows. */
    public static String tooManySpecimens(int specimens) {
        return "Compare images shows up to " + MAX_SPECIMENS + " specimens of a list at a time; this list finds " + String.format("%,d", specimens)
            + " with images. Split the list into parts of up to " + MAX_SPECIMENS + " codes.";
    }

    private static final class Specimen {
        String code;
        String caste;
        String type;
        int typeRank;
        boolean picked;
        boolean redFlagged;   // marked "Red-flagged" where a search shows it (23 Dec 2026)
        boolean suggested;
        String country;
        final Map<String, TreeSet<Integer>> shots = new TreeMap<>();
    }

    private static final class Column {
        String name;
        String url;
        // what the column's name is identified to, by the one rule (IdentificationLevel), from the genus, epithet,
        // status and family of its first specimen read: a species, or not (toSpecies)
        IdentificationLevel level;
        String status, family;   // of that specimen: the status of its name, its family
        final Map<String, Specimen> specimens = new LinkedHashMap<>();
        // Compare images: the other views of the ant (ventral, field, ...) of the species' specimens, by code then
        // shot type; shown only when the column has no head, profile or dorsal image at all (otherView)
        final Map<String, Map<String, TreeSet<Integer>>> others = new TreeMap<>();
        final Map<String, String[]> otherOf = new java.util.HashMap<>();   // code -> {caste, country}
    }

    /**
     * Brian Fisher, 23 Dec 2026: "when a species has only a ventral, field or other image of the ant, show that
     * image in its column with the view named, in place of an empty column." For a column without any specimen with
     * a head, profile or dorsal image: one image of another view of the ant, {code, shot, number, view, caste,
     * country}: ventral before field before any other view (by its letter), the first specimen by code, its first
     * shot. view is the name of the shot ("ventral", "field"; "other view" for a letter AntWeb has no name for).
     * Never a label. null: the column has specimens to show, or no such image.
     */
    private static Map<String, Object> otherView(Column col) {
        if (!col.specimens.isEmpty() || col.others.isEmpty()) return null;
        String bestCode = null, bestShot = null;
        for (Map.Entry<String, Map<String, TreeSet<Integer>>> e : col.others.entrySet())
            for (String shot : e.getValue().keySet())
                if (bestShot == null || otherRank(shot).compareTo(otherRank(bestShot)) < 0) { bestCode = e.getKey(); bestShot = shot; }
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("code", bestCode);
        m.put("shot", bestShot);
        m.put("number", col.others.get(bestCode).get(bestShot).first());
        String view = org.calacademy.antweb.ImageShots.name(bestShot).toLowerCase(Locale.ROOT);
        m.put("view", view.isEmpty() ? "other view" : view);
        m.put("caste", col.otherOf.get(bestCode)[0]);
        m.put("country", col.otherOf.get(bestCode)[1]);
        return m;
    }

    private static String otherRank(String shot) {   // ventral, field, then the other letters
        return ("v".equals(shot) ? "0" : "f".equals(shot) ? "1" : "2") + shot;
    }

    private final List<String[]> pasted = new ArrayList<>();   // lower-case words of each pasted name
    private final Map<String, Column> columns = new LinkedHashMap<>();   // key: "genus species[ subspecies]"
    private int images = 0;
    private boolean truncated = false;
    private List<String> specimenOrder = null;
    private final Map<String, String> taxonNames = new java.util.HashMap<>();
    private final Map<String, Map<String, String>> credits = new java.util.HashMap<>();   // code -> "h_1" -> "name · date"
    private final Map<String, double[]> points = new java.util.HashMap<>();   // code -> {lat, lon}
    private final Map<String, java.util.LinkedHashSet<List<Double>>> speciesPoints = new java.util.LinkedHashMap<>();
    /** Species points kept for the page, at most (a species map shows where the species is known, not every record). */
    public static final int MAX_SPECIES_POINTS = 20000;
    private int speciesPointCount = 0;

    /** The specimen's place (View images, the fourth column: a map of the specimen; Brian Fisher 19 Dec). */
    public void setPoint(String code, double lat, double lon) {
        if (code != null) points.put(low(code), new double[] {lat, lon});
    }

    /** One place a species is known from, rounded to 0.01 degree, each place once (a map of the species). */
    public void addSpeciesPoint(String taxonName, double lat, double lon) {
        if (taxonName == null || speciesPointCount >= MAX_SPECIES_POINTS) return;
        List<Double> p = java.util.Arrays.asList(Math.round(lat * 100) / 100.0, Math.round(lon * 100) / 100.0);
        if (speciesPoints.computeIfAbsent(taxonName, k -> new java.util.LinkedHashSet<>()).add(p)) ++speciesPointCount;
    }

    /** The taxon names of the specimens on the page (for their species maps). */
    public java.util.Set<String> taxonNamesShown() {
        return new java.util.TreeSet<>(taxonNames.values());
    }

    /** The photographer and upload date of one shot (Michele Esposito 18 Dec: checking an imaging upload). Kept only
        for a shot that was read. */
    public void credit(String code, String shotType, int shotNumber, String artist, String uploadDate) {
        if (code == null) return;
        String who = artist == null || artist.trim().isEmpty() ? "photographer not given" : artist.trim();
        String day = uploadDate == null ? "" : uploadDate.trim();
        if (day.length() > 10 && day.charAt(10) == ' ') day = day.substring(0, 10);   // the date, not the time (eye check 18 Dec)
        String when = day.isEmpty() ? "" : " \u00b7 " + day;
        credits.computeIfAbsent(code, k -> new java.util.HashMap<>()).put(low(shotType) + "_" + shotNumber, who + when);
    }   // a pasted list of specimen codes: one row a specimen, in this order

    /** A search by a pasted list of specimen codes (2026-12-18): the page shows one row a specimen, in this order. */
    public void setSpecimenOrder(List<String> codes) {
        specimenOrder = codes == null ? null : new ArrayList<>(codes);
    }

    private java.util.Set<String> foundCodes = null;   // codes of the pasted list that the search matched, imaged or not

    /** The codes the search matched, with or without images: tells "no image" from "no match". */
    public void setFoundCodes(java.util.Set<String> codes) {
        foundCodes = new java.util.HashSet<>();
        if (codes != null) for (String c : codes) foundCodes.add(low(c));
    }

    public boolean isBySpecimen() {
        return specimenOrder != null;
    }

    public CompareImages(List<String> pastedNames) {
        if (pastedNames == null) return;
        for (String name : pastedNames) {
            String[] w = GenericSearch.nameWords(name);   // before lower-casing: an author's capital tells it from a subspecies
            if (w.length != 2 && w.length != 3) continue;
            for (int i = 0; i < w.length; i++) w[i] = w[i].toLowerCase(Locale.ROOT);
            pasted.add(w);
            column(w[0], w[1], w.length == 3 ? w[2] : null, null, null);   // its level: from its first specimen read
        }
    }

    private static String low(String s) {
        return s == null ? "" : s.trim().toLowerCase(Locale.ROOT);
    }

    public static String casteKey(String caste, String subcaste) {
        String c = low(caste);
        if ("male".equals(c) || "queen".equals(c)) return c;
        if (!"worker".equals(c)) return "other";
        String s = low(subcaste);
        return s.contains("major") || s.contains("soldier") ? "major" : "worker";
    }

    /** View images' Caste choice in the address (Brian Fisher, 25 Dec 2026, D-699): worker, major, queen or male, the
     *  keys of the buttons of Compare images; none or anything else is every caste. A name of its own, since "caste"
     *  is a criterion of the search. */
    public static final String VIEW_CASTE = "viewCaste";
    public static final List<String> CASTE_CHOICES = List.of("worker", "major", "queen", "male");

    /** The caste chosen on View images, or null for all. "normal" and "majorSoldier" are the names of the species image pages. */
    public static String casteChoice(String param) {
        String c = low(param);
        if ("normal".equals(c)) return "worker";
        if ("majorsoldier".equals(c)) return "major";
        return CASTE_CHOICES.contains(c) ? c : null;
    }

    /** The caste choice for a link from a species image page showing this caste (ergatoid and winged ones are their
     *  caste); null when it shows every caste, or one View images has no button for. */
    public static String casteChoiceOfPage(String pageCaste) {
        String c = pageCaste == null ? "" : pageCaste.trim();
        if ("ergatoidQueen".equals(c) || "alateDealateQueen".equals(c) || "brachypterous".equals(c)) return "queen";
        if ("ergatoidMale".equals(c) || "alateMale".equals(c)) return "male";
        return casteChoice(c);
    }

    private static final String IS_MAJOR = "(lower(coalesce(sp.subcaste, '')) like '%major%' or lower(coalesce(sp.subcaste, '')) like '%soldier%')";

    /** casteKey in SQL (test: ViewImagesCasteDbTest reads both). */
    public static final String CASTE_KEY_SQL = "case when lower(trim(sp.caste)) = 'male' then 'male' when lower(trim(sp.caste)) = 'queen' then 'queen'"
        + " when lower(trim(sp.caste)) = 'worker' then if(" + IS_MAJOR + ", 'major', 'worker') else 'other' end";

    /** The condition of a caste choice, to put after a where; "" for every caste. */
    public static String casteSql(String choice) {
        return choice == null || !CASTE_CHOICES.contains(choice) ? "" : " and " + CASTE_KEY_SQL + " = '" + choice + "'";
    }

    /** imagedByNameSql with one row a name and caste (the caste last): what the numbers on the caste buttons are read from. */
    public static String imagedByNameAndCasteSql(String from, String where, String flagOk, java.util.Collection<String> names) {
        return "select min(sp.genus), min(sp.species), min(sp.subspecies), count(distinct sp.code), sp.taxon_name, min(sp.status), min(sp.family), " + CASTE_KEY_SQL + " as caste_key" + from + ANT_IMAGE_JOIN
            + shownWhere(where, flagOk, names) + " group by sp.taxon_name, caste_key";
    }

    /** The rows of imagedByNameSql (one a name) read from those of imagedByNameAndCasteSql: of one caste, or of every
     *  caste (null); a specimen has one caste, so the numbers of a name add up. */
    public static List<String[]> ofCaste(List<String[]> rows, String caste) {
        Map<String, String[]> names = new LinkedHashMap<>();
        for (String[] r : rows) {
            if (caste != null && !caste.equals(r[7])) continue;
            String[] sum = names.get(r[4]);
            if (sum == null) names.put(r[4], java.util.Arrays.copyOf(r, 7));
            else sum[3] = String.valueOf(count(sum) + count(r));
        }
        return new ArrayList<>(names.values());
    }

    /** The numbers on the caste buttons, in their order, "all" last: with one per species the species with an imaged
     *  specimen of the caste, else its imaged specimens. Rows: imagedByNameAndCasteSql. */
    public static Map<String, Integer> casteCounts(List<String[]> rows, boolean onePerSpecies) {
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (String caste : CASTE_CHOICES) counts.put(caste, rowsShown(ofCaste(rows, caste), onePerSpecies));
        counts.put("all", rowsShown(ofCaste(rows, null), onePerSpecies));
        return counts;
    }

    private static int rowsShown(List<String[]> names, boolean onePerSpecies) {
        return onePerSpecies ? speciesWithImages(names).size() : imagedSpecimens(names);
    }

    /** The switch Names of View images and Compare images in the address (Brian Fisher, 27 Dec 2026, D-715): the views
     *  of a list, StatusSet.LIST_VALID or LIST_VETTED ("curated"); none, or anything else, is every specimen name.
     *  A name of its own: "name" and "statusSet" are criteria of the search. */
    public static final String NAMES_VIEW = "namesView";

    /** The choice of an address or of a page (StatusSet): "valid", "curated", or null for all specimen names. */
    public static String namesChoice(String param) {
        String c = org.calacademy.antweb.StatusSet.listChoice(low(param));
        return org.calacademy.antweb.StatusSet.LIST_VALID.equals(c) || org.calacademy.antweb.StatusSet.LIST_VETTED.equals(c) ? c : null;
    }

    /** "&namesView=curated" for a link from a page showing this choice of names; "" for all specimen names. */
    public static String namesParam(String pageChoice) {
        String c = namesChoice(pageChoice);
        return c == null ? "" : "&" + NAMES_VIEW + "=" + c;
    }

    /** SQL: the specimen's name (alias sp) is a fossil's. Valid and Curated are living species only, as on every list
     *  (D-LST-1); fossils are among All specimen names. */
    public static final String FOSSIL_NAME = "exists (select 1 from taxon nf where nf.taxon_name = sp.taxon_name and nf.fossil = 1)";

    /** The condition of a choice, to put after a where; curated: the taxon names of the curated morphospecies. */
    public static String namesSql(String choice, java.util.Collection<String> curated) {
        if (choice == null) return "";
        String valid = "(sp.status = '" + org.calacademy.antweb.Status.VALID + "' and not " + FOSSIL_NAME + ")";
        if (org.calacademy.antweb.StatusSet.LIST_VALID.equals(choice) || curated.isEmpty()) return " and " + valid;
        return " and (" + valid + " or sp.taxon_name in (" + quotedNames(curated) + "))";
    }

    /** The numbers on the switch: of these names (imagedByNameSql, in every view) the species each choice shows.
     *  fossils: the valid names of the search that are fossils'. */
    public static Map<String, Integer> namesCounts(List<String[]> rows, java.util.Collection<String> curated, java.util.Collection<String> fossils) {
        java.util.Set<String> kept = new java.util.HashSet<>(), extinct = new java.util.HashSet<>();
        for (String name : curated) kept.add(low(name));
        for (String name : fossils) extinct.add(low(name));
        int valid = 0, vetted = 0, all = 0;
        for (String[] r : speciesWithImages(rows)) {
            ++all;
            if (org.calacademy.antweb.Status.VALID.equals(low(r[5]))) valid += extinct.contains(low(r[4])) ? 0 : 1;
            else if (kept.contains(low(r[4]))) ++vetted;
        }
        Map<String, Integer> counts = new LinkedHashMap<>();
        counts.put(org.calacademy.antweb.StatusSet.LIST_VALID, valid);
        counts.put(org.calacademy.antweb.StatusSet.LIST_VETTED, valid + vetted);
        counts.put(org.calacademy.antweb.StatusSet.LIST_ALL, all);
        return counts;
    }

    /** The numbers on the switch of a view opened from a list of names (D-747): of these imaged names (imagedByNameSql,
     *  in every choice) those the list has in each choice. */
    public static Map<String, Integer> listedCounts(List<String[]> rows, Map<String, java.util.Set<String>> listed) {
        java.util.Set<String> imaged = new java.util.HashSet<>();
        for (String[] r : speciesWithImages(rows)) imaged.add(low(r[4]));
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (Map.Entry<String, java.util.Set<String>> choice : listed.entrySet()) {
            int n = 0;
            for (String name : choice.getValue()) if (imaged.contains(low(name))) ++n;
            counts.put(choice.getKey(), n);
        }
        return counts;
    }

    private String inventoryPlace = null;
    private int inventoryTaxa = 0;
    private boolean inventoryFlaggedLeftOut = true;

    /** The view was opened from the list of this place, ticked names too: its taxa in the choice shown. */
    public void setInventory(String place, int taxa, boolean flaggedLeftOut) {
        inventoryPlace = place;
        inventoryTaxa = taxa;
        inventoryFlaggedLeftOut = flaggedLeftOut;
    }

    /** What the search's own specimens lack: "None of these 12 specimens has images."; of a list's taxa without one
     *  from the place: "No specimens of this taxon from Reunion." */
    public String noImagesLine() {
        return inventoryPlace != null && searchSpecimens == 0 ? ResultCounts.noneFromPlace(inventoryPlace, inventoryTaxa, inventoryFlaggedLeftOut)
            : ResultCounts.noImages(searchSpecimens);
    }

    private String listedName = null;
    private int listedTaxa = 0;
    private String listedTaxaWords = "";
    private boolean listedAnywhere = true, listedFlaggedLeftOut = true;
    private List<String> listedWithoutImages = new ArrayList<>();

    /** The list the view was opened from: its place, its taxa in the choice shown, the imaged names, and whether the
     *  images are looked for in all of AntWeb. The names without an image are kept for the page. */
    public void setListed(String name, java.util.Collection<String> names, String taxaWords, List<String[]> imagedRows, boolean anywhere, boolean flaggedLeftOut) {
        java.util.Set<String> imaged = new java.util.HashSet<>();
        for (String[] r : speciesWithImages(imagedRows)) imaged.add(low(r[4]));
        listedName = name;
        listedTaxa = names.size();
        listedTaxaWords = taxaWords;
        listedAnywhere = anywhere;
        listedFlaggedLeftOut = flaggedLeftOut;
        listedWithoutImages = new ArrayList<>();
        for (String n : names) if (!imaged.contains(low(n))) listedWithoutImages.add(n);
        java.util.Collections.sort(listedWithoutImages);
    }

    /** The place, museum, bioregion or project whose list the view was opened from; null for a search. */
    public String getListedName() { return listedName; }

    /** The taxa of that list in the choice shown, with an image or not. */
    public int getListedTaxa() { return listedTaxa; }

    /** The same in words, the kinds said separately: "59 taxa (43 species, 16 morphospecies)". */
    public String getListedTaxaWords() { return listedTaxaWords; }

    /** The taxon names of that list without an image, sorted: in all of AntWeb (isListedAnywhere), or from the place. */
    public List<String> getListedWithoutImages() { return listedWithoutImages; }

    public boolean isListedAnywhere() { return listedAnywhere; }

    /** Images of red-flagged specimens were not looked at. */
    public boolean isListedFlaggedLeftOut() { return listedFlaggedLeftOut; }

    private String namesChoice = null;
    private Map<String, Integer> namesCounts = null;

    /** Set where the switch is shown: when a choice is made, or when the choices differ. */
    public void setNames(String choice, Map<String, Integer> counts) {
        namesChoice = choice;
        int all = counts.get(org.calacademy.antweb.StatusSet.LIST_ALL);
        boolean differ = counts.get(org.calacademy.antweb.StatusSet.LIST_VALID) != all;
        namesCounts = all > 0 && (choice != null || differ) ? counts : null;   // nothing in any choice: no switch
    }

    /** The choice shown: "valid", "curated" or "all". */
    public String getNamesChoice() {
        return namesChoice == null ? org.calacademy.antweb.StatusSet.LIST_ALL : namesChoice;
    }

    /** The numbers of the switch by choice; null: no switch. */
    public Map<String, Integer> getNamesCounts() {
        return namesCounts;
    }

    private String viewCaste = null;
    private Map<String, Integer> casteCounts = null;

    public void setViewCaste(String choice, Map<String, Integer> counts) {
        this.viewCaste = choice;
        this.casteCounts = counts;
    }

    public String getViewCaste() {
        return viewCaste;
    }

    /** True when the search has images of some caste: then "No queen with images." is the whole story. */
    public boolean anyCasteImaged() { return anyCasteImaged; }

    private boolean anyCasteImaged = false;

    /** The imaged specimens of the search by name and caste: every name counts here, "(indet)" too, also when the
     *  buttons count species. */
    public void setImagedByCaste(List<String[]> rows) { anyCasteImaged = imagedSpecimens(ofCaste(rows, null)) > 0; }

    private static final String[][] TYPE_KINDS = {
        {"paralectotype", "2"}, {"paratype", "2"}, {"holotype", "0"}, {"lectotype", "0"}, {"neotype", "0"}, {"syntype", "1"}, {"type", "3"}};

    private static String[] typeKind(String typeStatus) {
        String t = low(typeStatus);
        if (t.isEmpty()) return null;
        for (String[] kind : TYPE_KINDS) if (t.contains(kind[0])) return kind;
        return null;
    }

    /** 0 holotype, lectotype, neotype; 1 syntype; 2 paratype, paralectotype; 3 another type; 9 not a type. */
    public static int typeRank(String typeStatus) {
        String[] kind = typeKind(typeStatus);
        return kind == null ? 9 : Integer.parseInt(kind[1]);
    }

    /** The kind of type named in the type status ("holotype"), "" when none. */
    public static String typeLabel(String typeStatus) {
        String[] kind = typeKind(typeStatus);
        return kind == null ? "" : kind[0];
    }

    private Column column(String genus, String species, String subspecies, String status, String family) {
        String g = low(genus), s = low(species), ss = low(subspecies);
        String key = g + " " + s + (ss.isEmpty() ? "" : " " + ss);
        Column col = columns.get(key);
        boolean known = status != null || family != null;
        if (col != null && col.level == null && known) {
            col.level = IdentificationLevel.of(family, null, genus, species, status);
            col.status = status;
            col.family = family;
        }
        if (col == null) {
            col = new Column();
            col.level = known ? IdentificationLevel.of(family, null, genus, species, status) : null;
            col.status = status;
            col.family = family;
            col.name = (g.isEmpty() ? "" : g.substring(0, 1).toUpperCase(Locale.ROOT) + g.substring(1)) + " " + s + (ss.isEmpty() ? "" : " " + ss);
            col.url = "description.do?genus=" + enc(g) + "&species=" + enc(s) + (ss.isEmpty() ? "&rank=species" : "&subspecies=" + enc(ss) + "&rank=subspecies");
            columns.put(key, col);
        }
        return col;
    }

    private static String enc(String s) {
        return java.net.URLEncoder.encode(s, java.nio.charset.StandardCharsets.UTF_8);
    }

    /** One image row of the search: the specimen and one of its shots. Only head, profile and dorsal shots are kept. */
    public void add(String code, String genus, String species, String subspecies, String caste, String subcaste,
                    String typeStatus, String country, String shotType, int shotNumber) {
        add(code, genus, species, subspecies, caste, subcaste, typeStatus, country, shotType, shotNumber, null);
    }

    /** With the specimen's taxon name (for the species map of a code list). Label shots are kept only for a pasted
        list of codes (Brian Fisher 18 Dec: the label at hand beside the images). */
    public void add(String code, String genus, String species, String subspecies, String caste, String subcaste,
                    String typeStatus, String country, String shotType, int shotNumber, String taxonName) {
        add(code, genus, species, subspecies, caste, subcaste, typeStatus, country, shotType, shotNumber, taxonName, null, null);
    }

    /** With the status of the specimen's name and its family, which say whether its column is a species
     *  (IdentificationLevel; without them: by its genus and epithet alone). */
    public void add(String code, String genus, String species, String subspecies, String caste, String subcaste,
                    String typeStatus, String country, String shotType, int shotNumber, String taxonName, String status, String family) {
        String shot = low(shotType);
        // a pasted code list keeps every shot (label, ventral, second shots), like the old comparison it replaces
        boolean anyShot = specimenOrder != null && !shot.isEmpty();
        boolean hpd = "h".equals(shot) || "p".equals(shot) || "d".equals(shot);
        // a comparison of species: another view of the ant (not a label) is kept apart, for a column without any
        // head, profile or dorsal image (otherView)
        boolean other = !hpd && !anyShot && !shot.isEmpty() && !org.calacademy.antweb.ImageCounts.isLabel(shot);
        if (!hpd && !anyShot && !other) return;
        if (taxonName != null && code != null) taxonNames.put(code, taxonName);
        if (code == null) return;
        readCodes.add(low(code));
        if (specimenOrder != null && (low(genus).isEmpty() || low(species).isEmpty())) {   // review of #489: a specimen with
            // images but no species name (a genus-level identification) is shown under its genus, not as "No images"
            genus = low(genus).isEmpty() ? "(no name)" : genus;
            species = "(indet)";
            subspecies = null;
        }
        if (low(genus).isEmpty() || low(species).isEmpty()) return;
        Column col = column(genus, species, subspecies, status, family);
        if (other) {
            col.others.computeIfAbsent(code, k -> new TreeMap<>()).computeIfAbsent(shot, k -> new TreeSet<>()).add(shotNumber);
            col.otherOf.put(code, new String[] {casteKey(caste, subcaste), country == null ? "" : country.trim()});
            return;
        }
        Specimen sp = col.specimens.get(code);
        if (sp == null) {
            sp = new Specimen();
            sp.code = code;
            sp.caste = casteKey(caste, subcaste);
            sp.type = typeLabel(typeStatus);
            sp.typeRank = typeRank(typeStatus);
            sp.country = country == null ? "" : country.trim();
            col.specimens.put(code, sp);
        }
        if (sp.shots.computeIfAbsent(shot, k -> new TreeSet<>()).add(shotNumber)) ++images;
    }

    /** The codes of every specimen read, for the query of the picked ones. */
    public java.util.SortedSet<String> codes() {
        java.util.SortedSet<String> codes = new TreeSet<>();
        for (Column col : columns.values()) codes.addAll(col.specimens.keySet());
        return codes;
    }

    /** The red-flagged specimens among those read (AdvancedSearch.redFlaggedAmong): the page marks them "Red-flagged"
     *  (Brian Fisher, 23 Dec 2026: "When shown, each row is marked as red-flagged"). */
    public void setRedFlagged(java.util.Set<String> redFlaggedCodes) {
        if (redFlaggedCodes == null || redFlaggedCodes.isEmpty()) return;
        for (Column col : columns.values())
            for (Specimen s : col.specimens.values()) s.redFlagged = redFlaggedCodes.contains(s.code);
        redFlaggedOthers = redFlaggedCodes;
    }

    private java.util.Set<String> redFlaggedOthers = java.util.Collections.emptySet();

    /** The specimens whose only image of the ant is another view (ventral, field): one of them may stand in a column
     *  (otherView), so the search asks whether they are red-flagged too. */
    public java.util.SortedSet<String> otherCodes() {
        java.util.SortedSet<String> codes = new TreeSet<>();
        for (Column col : columns.values()) codes.addAll(col.others.keySet());
        return codes;
    }

    /** The specimens a curator picked to stand for a species (any caste); they come first in their column. */
    public void setPicked(java.util.Set<String> pickedCodes) {
        if (pickedCodes == null) return;
        for (Column col : columns.values())
            for (Specimen s : col.specimens.values()) s.picked = pickedCodes.contains(s.code);
    }

    /** A minor worker and a major are each suggested (Brian Fisher, 2026-12-15: in Pheidole the one suggestion for
        both landed on a major, and no minor worker was marked); a pick covers the caste of the picked specimen itself.
        other has no pick and gets no suggestion. */
    private static String pickCaste(String caste) {
        return caste;
    }

    private static boolean fullSet(Specimen s) {
        return s.shots.containsKey("h") && s.shots.containsKey("p") && s.shots.containsKey("d");
    }

    /**
     * Where no curator picked a specimen for a species and caste, the one AntWeb suggests (Brian Fisher, 2026-12-13;
     * tools/imagepick: his 1,340 picks): a full head, profile and dorsal set first (99% of picks), a non-type before a
     * type (73%), then the photographer's pick rate (rate: specimen code to the pick rate of its photographer; curators
     * favour the AntWeb imaging lab), then the code. One suggestion per species and caste (minor worker, major, queen,
     * male); a pick of that caste wins.
     */
    public void setSuggested(Map<String, Double> rate) {
        Map<String, Double> r = rate == null ? new java.util.HashMap<>() : rate;
        rates = r;
        for (Column col : columns.values()) {
            java.util.Set<String> pickedCastes = new java.util.HashSet<>();
            for (Specimen s : col.specimens.values()) if (s.picked) pickedCastes.add(pickCaste(s.caste));
            Map<String, Specimen> best = new LinkedHashMap<>();
            // the one rule of the suggested specimen (Suggestion.BETTER; 23 Dec 2026: it was written out here again)
            Comparator<Specimen> better = Comparator.comparing(
                    (Specimen s) -> new Suggestion.Key(fullSet(s), s.typeRank != 9, r.getOrDefault(s.code, 0.0)), Suggestion.BETTER)
                .thenComparing(s -> s.code);
            for (Specimen s : col.specimens.values()) {
                s.suggested = false;
                String caste = pickCaste(s.caste);
                if ("other".equals(caste) || pickedCastes.contains(caste)) continue;
                Specimen b = best.get(caste);
                if (b == null || better.compare(s, b) < 0) best.put(caste, s);
            }
            for (Specimen s : best.values()) s.suggested = true;
        }
    }

    public void setTruncated(boolean truncated) {
        this.truncated = truncated;
    }

    public int speciesWithImages() {
        int n = 0;
        for (Column col : columns.values()) if (!col.specimens.isEmpty()) ++n;
        return n;
    }

    public int imageCount() {
        return images;
    }

    // Where a column stands: the pasted name it belongs to (its own, or its species'), then species before subspecies.
    private int pastedIndex(String key) {
        String[] w = key.split(" ");
        int species = -1;
        for (int i = 0; i < pasted.size(); i++) {
            String[] p = pasted.get(i);
            if (!p[0].equals(w[0]) || !p[1].equals(w[1])) continue;
            if (p.length == w.length && (p.length == 2 || p[2].equals(w[2]))) return i;
            if (p.length == 2 && species < 0) species = i;
        }
        return species;
    }

    // Every pasted code once, in the pasted order, with what became of it (review of 18 Dec: a visitor checking which
    // specimens still need imaging wants exactly the ones without images); and the counts of the input report.
    // "species": species only, by the one rule of taxonomic counts (Brian Fisher, 23 Dec 2026, the audit rows, item 2:
    // "Pasted code list: "(5 species)" counts species only. The "(indet)" specimens stay in the list and get their
    // own part of the line."); "others": those parts, in the words of the Species list's count line (ResultCounts):
    // "1 specimen identified only to genus", "1 unrecognized name (2 specimens)", "1 specimen in another family (not
    // an ant)". It counted every name of the rows, "Lioponera (indet)" too.
    private void addReport(Map<String, Object> data, List<Map<String, Object>> rows) {
        java.util.Set<String> imaged = new java.util.HashSet<>();
        java.util.Set<String> species = new java.util.HashSet<>();
        java.util.Set<String> labelOnly = new java.util.HashSet<>();
        Map<String, Column> columnOf = new java.util.HashMap<>();
        for (Column col : columns.values()) for (String code : col.specimens.keySet()) columnOf.put(low(code), col);
        int unidentified = 0, notRecognized = 0, otherFamily = 0;
        java.util.Set<String> ranks = new java.util.HashSet<>(), namesNotRecognized = new java.util.HashSet<>(), families = new java.util.HashSet<>();
        boolean unidentifiable = false, unrecognized = false;
        for (Map<String, Object> r : rows) {
            Map<?, ?> shots = (Map<?, ?>) r.get("shots");
            boolean views = false;   // any view of the ant itself; a label alone is "labelOnly"
            for (Object k : shots.keySet()) if (!"l".equals(k)) views = true;
            (views ? imaged : labelOnly).add(low((String) r.get("code")));
            if (!views) continue;
            Column col = columnOf.get(low((String) r.get("code")));
            if (col == null || toSpecies(col)) { species.add((String) r.get("name")); continue; }
            IdentificationLevel level = col.level != null ? col.level : IdentificationLevel.GENUS;   // by its name alone: "(indet)"
            if (level == IdentificationLevel.OTHER_FAMILY) {
                ++otherFamily;
                families.add(low(col.family));
            } else if (level == IdentificationLevel.NOT_RECOGNIZED) {
                ++notRecognized;
                namesNotRecognized.add(col.name);
                if (org.calacademy.antweb.Status.UNIDENTIFIABLE.equals(col.status)) unidentifiable = true; else unrecognized = true;
            } else {
                ++unidentified;
                ranks.add(String.valueOf(level.onlyTo()));
            }
        }
        List<String> others = new ArrayList<>();
        if (unidentified > 0) others.add(ResultCounts.unidentified(unidentified, 0, ranks.size() == 1 ? ranks.iterator().next() : "mixed"));
        if (notRecognized > 0) others.add(ResultCounts.notRecognized(namesNotRecognized.size(), notRecognized, 0, unidentifiable, unrecognized));
        if (otherFamily > 0) others.add(ResultCounts.otherFamilies(otherFamily, 0, families.size()));
        List<Map<String, Object>> entries = new ArrayList<>();
        java.util.Set<String> seen = new java.util.HashSet<>();
        int pasted = 0, repeated = 0, unmatched = 0, noImages = 0, labels = 0;
        for (String code : specimenOrder) {
            String c = low(code);
            if (c.isEmpty()) continue;
            ++pasted;
            if (!seen.add(c)) { ++repeated; continue; }
            String status = imaged.contains(c) ? "imaged" : labelOnly.contains(c) ? "labelOnly"
                : foundCodes != null && foundCodes.contains(c) ? "noImages" : "noMatch";
            // cut at readUpTo (review of #489): that code, and every found code whose rows were never read, is "not shown";
            // the codes read are known, so no string order is assumed (MySQL's collation sorts - _ . differently)
            if (readUpTo != null && !"noMatch".equals(status) && (c.equals(readUpTo) || !readCodes.contains(c))) status = "notShown";
            if ("noImages".equals(status)) ++noImages;
            if ("labelOnly".equals(status)) ++labels;
            if ("noMatch".equals(status)) ++unmatched;
            Map<String, Object> e = new LinkedHashMap<>();
            e.put("code", "noMatch".equals(status) ? code.trim() : c);
            e.put("status", status);
            entries.add(e);
        }
        if (rawPasted != null) {   // the whole list as pasted, across pages
            int raw = 0;
            for (String c : rawPasted) if (!low(c).isEmpty()) ++raw;
            repeated = raw - distinctCodes(rawPasted).size();
            pasted = raw;
        }
        Map<String, Object> report = new LinkedHashMap<>();
        report.put("pasted", pasted);
        report.put("repeated", repeated);
        report.put("unmatched", unmatched);
        report.put("noImages", noImages);
        report.put("labelOnly", labels);
        report.put("imaged", imaged.size());
        report.put("species", species.size());
        report.put("others", others);
        data.put("report", report);
        data.put("entries", entries);
    }

    // The specimens of a pasted list of codes, in the pasted order (codes matched without regard to case; a code pasted
    // twice is shown once), each with its name.
    private List<Map<String, Object>> specimenRows(Map<String, String> stands, boolean one) {
        Map<String, Object[]> byCode = new java.util.HashMap<>();
        for (Column col : columns.values())
            for (Specimen sp : col.specimens.values()) byCode.put(sp.code.toLowerCase(Locale.ROOT), new Object[] {col, sp});
        List<String> order = new ArrayList<>();
        for (String code : specimenOrder) {
            String c = low(code);
            if (!c.isEmpty() && !order.contains(c)) order.add(c);
        }
        List<String> rest = new ArrayList<>(byCode.keySet());   // a code the search found that the list did not name
        rest.removeAll(order);
        java.util.Collections.sort(rest);
        order.addAll(rest);
        List<Map<String, Object>> rows = new ArrayList<>();
        for (String code : order) {
            Object[] found = byCode.get(code);
            if (found == null) continue;
            Column col = (Column) found[0];
            Specimen s = (Specimen) found[1];
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("code", s.code);
            m.put("name", col.name);
            if (!toSpecies(col)) m.put("notSpecies", true);   // "(indet)", a name not recognized, another family
            m.put("url", col.url);
            m.put("caste", s.caste);
            m.put("type", s.type);
            // A pasted list with One per species (a reviewer on staging, 23 Dec 2026: every row said "suggested"):
            // the specimen shown is one of the visitor's own list, AntWeb suggests nothing there. "picked" only on
            // the curator's pick that stands for its species (listStands puts a pick first within the caste shown).
            boolean ofList = one && stands != null;
            boolean standsForSpecies = ofList && toSpecies(col) && antViews(s) && s.code.equals(stands.get(s.code));
            m.put("picked", ofList ? s.picked && standsForSpecies : s.picked);
            if (s.redFlagged) m.put("redFlagged", true);
            if (onePerSpecies || one) m.put("suggested", !ofList && s.suggested);
            if (stands != null) m.put("stand", stands.get(s.code));
            if (inSearch != null) m.put("inSearch", inSearch.contains(low(s.code)));
            m.put("country", s.country);
            m.put("shots", s.shots);
            m.put("taxonName", taxonNames.get(s.code));
            double[] pt = points.get(low(s.code));
            if (pt != null) m.put("point", java.util.Arrays.asList(pt[0], pt[1]));
            Map<String, String> cr = new LinkedHashMap<>();
            Map<String, String> all = credits.getOrDefault(s.code, java.util.Collections.emptyMap());
            for (Map.Entry<String, TreeSet<Integer>> shot : s.shots.entrySet())
                for (Integer n : shot.getValue()) { String v = all.get(shot.getKey() + "_" + n); if (v != null) cr.put(shot.getKey() + "_" + n, v); }
            m.put("credits", cr);
            rows.add(m);
        }
        return rows;
    }

    /** The page's data as JSON, safe inside a script element (Gson writes &lt; as <). */
    public String toJson() {
        return toJson(null, null);
    }

    /** With the address of the image store (its /images folder holds the files) and of the site, for the page's links. */
    public String toJson(String imgRoot, String app) {
        List<String> keys = new ArrayList<>(columns.keySet());
        keys.sort(Comparator.comparingInt((String k) -> { int i = pastedIndex(k); return i < 0 ? Integer.MAX_VALUE : i; })
            .thenComparing(Comparator.naturalOrder()));
        List<Map<String, Object>> cols = new ArrayList<>();
        for (String key : keys) {
            Column col = columns.get(key);
            List<Specimen> specimens = new ArrayList<>(col.specimens.values());
            specimens.sort(Comparator.comparingInt((Specimen s) -> s.picked ? 0 : s.suggested ? 1 : 2).thenComparingInt(s -> s.typeRank)
                .thenComparing(s -> s.country.toLowerCase(Locale.ROOT)).thenComparing(s -> s.code));
            List<Map<String, Object>> list = new ArrayList<>();
            for (Specimen s : specimens) {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("code", s.code);
                m.put("caste", s.caste);
                m.put("type", s.type);
                m.put("picked", s.picked);
                if (s.redFlagged) m.put("redFlagged", true);
                m.put("suggested", s.suggested);
                if (inSearch != null) m.put("inSearch", inSearch.contains(low(s.code)));
                m.put("country", s.country);
                m.put("shots", s.shots);
                list.add(m);
            }
            Map<String, Object> c = new LinkedHashMap<>();
            c.put("name", col.name);
            c.put("url", col.url);
            c.put("specimens", list);
            // the column's imaged specimens by the one rule (an image of the ant, any view): those above and those
            // with only another view; the number of the column's head, and the Species list's Imaged (23 Dec 2026:
            // the head counted the specimens with a head, profile or dorsal image)
            java.util.Set<String> imagedCodes = new java.util.HashSet<>(col.specimens.keySet());
            imagedCodes.addAll(col.others.keySet());
            c.put("imaged", imagedCodes.size());
            Map<String, Object> other = otherView(col);
            if (other != null && redFlaggedOthers.contains(String.valueOf(other.get("code")))) other.put("redFlagged", true);
            if (other != null) c.put("other", other);
            cols.add(c);
        }
        Map<String, Object> data = new LinkedHashMap<>();
        if (chooser != null) {
            data.put("chooser", chooser);
            data.put("chooserMax", MAX_SPECIES);
            data.put("viewAllLabel", ResultCounts.viewAll(viewAllSpecimens, "all".equals(imagesFrom)));
            data.put("viewAllTitle", ResultCounts.VIEW_ALL_TITLE);
        }
        data.put("columns", specimenOrder != null ? new ArrayList<>() : cols);   // by specimen: rows carry it all
        if (specimenOrder != null) {
            data.put("bySpecimen", true);
            data.put("fromList", fromList);
            data.put("page", page);
            data.put("pages", pageCount);
            data.put("total", total);
            data.put("pageSize", MAX_SPECIMENS);
            data.put("listed", specimenOrder.size());
            // a pasted list of codes: the switch when One per species would show fewer rows; all specimens unless asked
            Map<String, String> stands = fromList ? listStands() : null;
            int[] counts = fromList ? listOneCounts(stands) : null;
            boolean listOffered = fromList && counts[0] + counts[1] < counts[2];
            if (onePerSpecies || (listOffered && listOne)) data.put("onePerSpecies", true);
            if (oneOffered || listOffered) data.put("oneOffered", true);
            if (listOffered) data.put("oneLine", ResultCounts.listOne(counts[0], counts[1]));
            List<Map<String, Object>> rows = specimenRows(stands, listOffered && listOne);
            data.put("rows", rows);
            data.put("speciesPoints", speciesPoints);
            addReport(data, rows);
        }
        // the names of the views, from the one place that has them (ImageShots): the page writes "field", not "view f"
        Map<String, String> viewNames = new LinkedHashMap<>();
        for (char shot : org.calacademy.antweb.ImageShots.ORDER.toCharArray())
            viewNames.put(String.valueOf(shot), org.calacademy.antweb.ImageShots.name(String.valueOf(shot)).toLowerCase(Locale.ROOT));
        data.put("viewNames", viewNames);
        if (searchSpecimens >= 0) data.put("searchSpecimens", searchSpecimens);
        if (countLine() != null) data.put("countLine", countLine());
        if (countLines() != null) data.put("countLines", countLines());
        if (countLinesOne() != null) data.put("countLinesOne", countLinesOne());
        if (casteCounts != null) {
            data.put("viewCaste", viewCaste == null ? "all" : viewCaste);
            data.put("casteCounts", casteCounts);
        }
        data.put("truncated", truncated);
        if (imagesFrom != null) data.put("imagesFrom", imagesFrom);
        if (imagesFrom != null && imagesFromExplicit) data.put("imagesFromExplicit", true);
        if (imgRoot != null) data.put("imgRoot", imgRoot);
        if (app != null) data.put("app", app);
        return new Gson().toJson(data);
    }
}
