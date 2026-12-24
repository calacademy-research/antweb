package org.calacademy.antweb.home;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Locale;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.calacademy.antweb.Overview;
import org.calacademy.antweb.Rank;
import org.calacademy.antweb.Status;
import org.calacademy.antweb.StatusSet;
import org.calacademy.antweb.Taxon;

/**
 * What a species-level row of a place's list is, and how place pages say the rows that are not species (Brian Fisher,
 * 23 Dec 2026, 15:10, part B of the audit rows of the general rule of taxonomic counts; docs/definitions.md D-NUM-5,
 * D-LST-1, D-LST-9):
 *
 *   "Genus rows and Not curated: unidentifiable and unrecognized names get their own line, apart from "identified to
 *   genus only"."
 *   "All specimen names: the header counts species only, then says what else is listed, for example "120 species · 14
 *   names identified only to genus · 2 unidentifiable or unrecognized names". The parts must add up to the rows shown."
 *
 * A row is one of (group):
 *   SPECIES      a species or subspecies name that counts as a species (PlaceTotals.isSpeciesStatus: valid names and
 *                morphospecies), identified to genus
 *   GENUS_ONLY   "<Genus> (indet)": status indetermined, or the species part "(indet)" (D-NAM-4)
 *   HIGHER_ONLY  not identified to genus: the genus part is a placeholder ("(myrmicinae)", "(formicidae)", indet;
 *                PlaceTotals.isIdentifiedToGenus)
 *   UNRESOLVED   a name AntCat calls unidentifiable, or does not know (unrecognized): "not "(indet)" and not species"
 *                (28 October)
 *   OTHER        any other row, so that the parts always add up to the rows
 *
 * Only how the page groups and words what it already lists; nothing here is computed or stored by the daily update.
 * The Not curated header reads the stored parts of place_genus_curation (PlaceGenusCurationDb), whose
 * indet_specimens still holds the specimens of unidentifiable names (PlaceTotals.GENUS_ONLY_STATUSES): those are
 * counted from the stored names of the place (place_specimen_name) and said with the unrecognized ones.
 *
 * Non-ants are on no place list (21 October: PlaceTotals.ANTS and the lists' own criteria), so a cricket stored with
 * status unrecognized is never one of these rows.
 *
 * LATER: a search's result views have the same rule in the class IdentificationLevel of the search package (pull
 * request 522). Once that class is on master, group() should ask it (one shared rule for "what is this name
 * identified to"), keeping the wording here.
 *
 * Genus lists in All specimen names (23 Dec 2026, 15:45): genusGroup, GenusTally, genusTally, headsAllGenera.
 *
 * Tests: home.PlaceNameGroupsTest, home.PlaceUnresolvedNamesDbTest, tests/e2e/test_browser.py
 * (test_all_specimen_names_header_..., test_genus_list_headers_...).
 */
public final class PlaceNameGroups {

    private PlaceNameGroups() {}

    private static final Log s_log = LogFactory.getLog(PlaceNameGroups.class);

    public static final String SPECIES = "species";
    public static final String GENUS_ONLY = "genusOnly";
    public static final String HIGHER_ONLY = "higherOnly";
    public static final String UNRESOLVED = "unresolved";
    public static final String OTHER = "other";

    /** The statuses of a name AntCat calls unidentifiable or does not know. */
    public static final List<String> UNRESOLVED_STATUS_LIST = Arrays.asList(Status.UNIDENTIFIABLE, Status.UNRECOGNIZED);

    /** The same in SQL. */
    public static final String UNRESOLVED_STATUSES = "('unidentifiable', 'unrecognized')";

    public static boolean isUnresolvedStatus(String status) {
        return status != null && UNRESOLVED_STATUS_LIST.contains(status);
    }

    private static boolean isIndetEpithet(String species) {
        return species != null && "(indet)".equals(species.trim().toLowerCase(Locale.ROOT));
    }

    /** What a list row is: rank, status, genus part and species part of its name (see the class comment). */
    public static String group(String rank, String status, String genus, String species) {
        if (!(Rank.SPECIES.equals(rank) || Rank.SUBSPECIES.equals(rank))) return OTHER;
        if (!PlaceTotals.isIdentifiedToGenus(genus) || PlaceTotals.hasParenthesis(genus)) return HIGHER_ONLY;
        if (isIndetEpithet(species) || Status.INDETERMINED.equals(status)) return GENUS_ONLY;
        if (isUnresolvedStatus(status)) return UNRESOLVED;
        if (PlaceTotals.isSpeciesStatus(status)) return SPECIES;
        return OTHER;
    }

    static String n(int i) {
        return String.format(Locale.US, "%,d", i);
    }

    /** The rows of a species list, by what they are. */
    public static final class Tally {
        public int species;
        public int genusOnly;
        public int higherOnly;
        public int unresolved;
        public int other;

        public void add(String rank, String status, String genus, String species) {
            String g = group(rank, status, genus, species);
            if (SPECIES.equals(g)) this.species++;
            else if (GENUS_ONLY.equals(g)) genusOnly++;
            else if (HIGHER_ONLY.equals(g)) higherOnly++;
            else if (UNRESOLVED.equals(g)) unresolved++;
            else other++;
        }

        /** The rows: the parts always add up to it. */
        public int total() {
            return species + genusOnly + higherOnly + unresolved + other;
        }

        /** {id, number, words} of each part said; species always, the others when there are any. */
        private List<String[]> parts() {
            List<String[]> parts = new ArrayList<>();
            parts.add(new String[] {"all-names-species", "" + species, n(species) + " species"});
            int notToSpecies = genusOnly + higherOnly;
            if (notToSpecies > 0) {
                // "Say "identified to genus or higher" when the ranks are mixed." (Brian Fisher, 23 Dec 2026, 12:38)
                String to = higherOnly == 0 ? "identified only to genus" : genusOnly == 0 ? "identified only to subfamily or family"
                    : "identified to genus or higher";
                parts.add(new String[] {"all-names-genus-only", "" + notToSpecies, n(notToSpecies) + (notToSpecies == 1 ? " name " : " names ") + to});
            }
            if (unresolved > 0) parts.add(new String[] {"all-names-unresolved", "" + unresolved,
                n(unresolved) + " unidentifiable or unrecognized " + (unresolved == 1 ? "name" : "names")});
            if (other > 0) parts.add(new String[] {"all-names-other", "" + other, n(other) + (other == 1 ? " other name" : " other names")});
            return parts;
        }

        /** "120 species · 14 names identified only to genus · 2 unidentifiable or unrecognized names" */
        public String text() {
            StringBuilder b = new StringBuilder();
            for (String[] p : parts()) b.append(b.length() == 0 ? "" : " \u00b7 ").append(p[2]);
            return b.toString();
        }

        /** The same for the header, each part in a span with its id and number (data-n); nothing to escape. */
        public String html() {
            StringBuilder b = new StringBuilder();
            for (String[] p : parts()) {
                b.append(b.length() == 0 ? "" : " &middot; ").append("<span id=\"").append(p[0]).append("\" data-n=\"").append(p[1]).append("\">")
                 .append(p[2]).append("</span>");
            }
            return b.toString();
        }
    }

    /** The rows of a list (its Taxon rows), by what they are. */
    public static Tally tally(Collection<? extends Taxon> rows) {
        Tally t = new Tally();
        if (rows != null) for (Taxon row : rows) {
            if (row != null) t.add(row.getRank(), row.getStatus(), row.getGenus(), row.getSpecies());
        }
        return t;
    }

    /**
     * Whether a list's header is written from its tally: the view All specimen names (also the old address value
     * validmorpho) of a list of species; not the AntCat list or Fossil Ants, which have their own views. rowRank: the
     * rows' rank as the page has it ("species", "Species").
     */
    public static boolean headsAllNames(String choice, String rowRank, String overviewName) {
        if (!(StatusSet.LIST_ALL.equals(choice) || StatusSet.LIST_VALID_MORPHO.equals(choice))) return false;
        if (rowRank == null || !"species".equals(rowRank.toLowerCase(Locale.ROOT))) return false;
        return !StatusSet.hasOwnStatusSets(overviewName);
    }

    // ---------------------------------------------------------------------------------------------- genus lists

    /**
     * The rows of a genus list in the view All specimen names (Brian Fisher, 23 Dec 2026, 15:45: "the genus list's All
     * specimen names header counts genera only, then says what else is listed. A placeholder such as "(myrmicinae)"
     * never counts as a genus."). A row is one of:
     *   GENUS        a genus of the place's Curated genus list: the list the place's Genera number opens, so this
     *                number is the place's Genera
     *   KNOWN_ONLY   a valid genus that is not on that list and has no valid name or morphospecies here: known in the
     *                place only from "(indet)", unidentifiable or unrecognized names (docs/definitions.md D-NUM-5, the
     *                exception of place pages)
     *   HIGHER_ONLY  a placeholder for specimens identified only to subfamily or family ("(myrmicinae)", "(formicidae)")
     *   UNRESOLVED   a genus name AntCat calls unidentifiable or does not know
     *   NOT_CURATED  a morphogenus without a curated morphospecies
     *   OTHER        any other row, so that the parts always add up to the rows
     */
    public static final String GENUS = "genus";
    public static final String KNOWN_ONLY = "knownOnly";
    public static final String NOT_CURATED = "notCurated";

    /** What a genus row of All specimen names is. onCuratedList: it is on the place's Curated genus list; namesBeyondGenus:
     *  it has a valid name or a morphospecies in the view. */
    public static String genusGroup(String status, String taxonName, String genus, boolean onCuratedList, boolean namesBeyondGenus) {
        if (!PlaceTotals.isIdentifiedToGenus(genus) || PlaceTotals.hasParenthesis(genus) || PlaceTotals.isPlaceholder(taxonName)) return HIGHER_ONLY;
        if (onCuratedList) return GENUS;
        if (isUnresolvedStatus(status)) return UNRESOLVED;
        if (Status.VALID.equals(status) && !namesBeyondGenus) return KNOWN_ONLY;
        if (Status.MORPHOTAXON.equals(status)) return NOT_CURATED;
        return OTHER;
    }

    /** The rows of a genus list in All specimen names, by what they are. */
    public static final class GenusTally {
        public int genera;
        public int knownOnly;
        public int higherOnly;
        public int unresolved;
        public int notCurated;
        public int other;

        public void add(String group) {
            if (GENUS.equals(group)) genera++;
            else if (KNOWN_ONLY.equals(group)) knownOnly++;
            else if (HIGHER_ONLY.equals(group)) higherOnly++;
            else if (UNRESOLVED.equals(group)) unresolved++;
            else if (NOT_CURATED.equals(group)) notCurated++;
            else other++;
        }

        /** The rows: the parts always add up to it. */
        public int total() {
            return genera + knownOnly + higherOnly + unresolved + notCurated + other;
        }

        /** {id, number, words} of each part said; genera always, the others when there are any. */
        private List<String[]> parts() {
            List<String[]> parts = new ArrayList<>();
            parts.add(new String[] {"all-genera-genera", "" + genera, n(genera) + (genera == 1 ? " genus" : " genera")});
            if (knownOnly > 0) parts.add(new String[] {"all-genera-known-only", "" + knownOnly, n(knownOnly) + (knownOnly == 1 ? " genus" : " genera")
                + " known only from names not identified to species or not recognized"});
            if (higherOnly > 0) parts.add(new String[] {"all-genera-higher", "" + higherOnly, n(higherOnly) + (higherOnly == 1 ? " name" : " names")
                + " identified only to subfamily or family"});
            if (unresolved > 0) parts.add(new String[] {"all-genera-unresolved", "" + unresolved,
                n(unresolved) + " unidentifiable or unrecognized " + (unresolved == 1 ? "name" : "names")});
            if (notCurated > 0) parts.add(new String[] {"all-genera-not-curated", "" + notCurated,
                n(notCurated) + (notCurated == 1 ? " morphogenus" : " morphogenera") + " not curated"});
            if (other > 0) parts.add(new String[] {"all-genera-other", "" + other, n(other) + (other == 1 ? " other name" : " other names")});
            return parts;
        }

        /** "89 genera · 2 genera known only from names not identified to species or not recognized · 3 names identified only to subfamily or family" */
        public String text() {
            StringBuilder b = new StringBuilder();
            for (String[] p : parts()) b.append(b.length() == 0 ? "" : " \u00b7 ").append(p[2]);
            return b.toString();
        }

        /** The same for the header, each part in a span with its id and number (data-n); nothing to escape. */
        public String html() {
            StringBuilder b = new StringBuilder();
            for (String[] p : parts()) {
                b.append(b.length() == 0 ? "" : " &middot; ").append("<span id=\"").append(p[0]).append("\" data-n=\"").append(p[1]).append("\">")
                 .append(p[2]).append("</span>");
            }
            return b.toString();
        }
    }

    /**
     * The genus rows of a list in All specimen names, by what they are; null when the place's Curated list was not
     * read (genusRows null or without it: the page keeps its plain header).
     */
    public static GenusTally genusTally(Collection<? extends Taxon> rows, org.calacademy.antweb.ListView.GenusRows genusRows) {
        if (genusRows == null || !genusRows.knowsCuratedGenera()) return null;
        GenusTally t = new GenusTally();
        if (rows != null) for (Taxon row : rows) {
            if (row == null) continue;
            t.add(genusGroup(row.getStatus(), row.getTaxonName(), row.getGenus(), genusRows.isCuratedGenus(row.getTaxonName()),
                genusRows.hasNamesBeyondGenus(row.getSubfamily(), row.getGenus())));
        }
        return t;
    }

    /**
     * Whether a list's header is written from its genus tally: the view All specimen names (also the old address value
     * validmorpho) of a list of genera; not the AntCat list or Fossil Ants. rowRank: "genus", "Genus", "Genera".
     */
    public static boolean headsAllGenera(String choice, String rowRank, String overviewName) {
        if (!org.calacademy.antweb.ListView.isAllNames(choice)) return false;
        String r = rowRank == null ? "" : rowRank.toLowerCase(Locale.ROOT);
        if (!("genus".equals(r) || "genera".equals(r))) return false;
        return !StatusSet.hasOwnStatusSets(overviewName);
    }

    // ---------------------------------------------------------------------------------------------- Not curated

    /**
     * The header of the view Not curated of a genus in a place: "3,392 specimens not curated: 298 morphospecies (2,820
     * specimens), 560 identified only to genus, 12 under unidentifiable or unrecognized names". genusOnly: the
     * specimens of "(indet)" names; unresolved: those of unidentifiable and unrecognized names.
     */
    public static String notCuratedText(int notCurated, int morphoNames, int morphoSpecimens, int genusOnly, int unresolved) {
        StringBuilder b = new StringBuilder(n(notCurated)).append(notCurated == 1 ? " specimen" : " specimens").append(" not curated");
        List<String> parts = new ArrayList<>();
        if (morphoNames > 0) parts.add(n(morphoNames) + " morphospecies (" + n(morphoSpecimens) + (morphoSpecimens == 1 ? " specimen)" : " specimens)"));
        if (genusOnly > 0) parts.add(n(genusOnly) + " identified only to genus");
        if (unresolved > 0) parts.add(n(unresolved) + (unresolved == 1 ? " under an unidentifiable or unrecognized name"
            : " under unidentifiable or unrecognized names"));
        if (!parts.isEmpty()) b.append(": ").append(String.join(", ", parts));
        return b.toString();
    }

    /**
     * The specimens of one genus collected in a place under a name AntCat calls unidentifiable, which the stored
     * indet_specimens of place_genus_curation holds with the "(indet)" ones: from the stored names of the place
     * (place_specimen_name, written by the same fill), the same rows as PlaceGenusCurationDb.fillGenusSql takes. An
     * "(indet)" name of that status stays identified only to genus.
     */
    public static final String UNIDENTIFIABLE_SQL = "select coalesce(sum(p.specimens), 0) from place_specimen_name p"
        + " join taxon t on t.taxon_name = p.taxon_name"
        + " where p.list_type = ? and p.list_key = ? and t.subfamily = ? and t.genus = ? and t.family = 'formicidae'"
        + " and t.taxarank in ('genus', 'species', 'subspecies') and t.status = '" + Status.UNIDENTIFIABLE + "'"
        + " and coalesce(t.species, '') <> '(indet)'";

    /** 0 when the place has no stored names (not counted yet) or the table cannot be read: never an error of the page. */
    public static int unidentifiableSpecimens(Connection connection, Overview overview, String subfamily, String genus) {
        String[] tk = PlaceGenusCurationDb.typeAndKey(overview);
        if (tk == null || connection == null || subfamily == null || genus == null) return 0;
        try (PreparedStatement stmt = connection.prepareStatement(UNIDENTIFIABLE_SQL)) {
            stmt.setString(1, tk[0]);
            stmt.setString(2, tk[1]);
            stmt.setString(3, subfamily);
            stmt.setString(4, genus);
            try (ResultSet r = stmt.executeQuery()) {
                return r.next() ? r.getInt(1) : 0;
            }
        } catch (SQLException e) {
            s_log.warn("unidentifiableSpecimens() overview:" + overview + " genus:" + genus + " e:" + e);
            return 0;
        }
    }

    /**
     * The header of the view Not curated from the genus row's stored numbers: the specimens of unidentifiable names
     * leave "identified only to genus" (never more than it holds) and are said with the unrecognized ones, so the
     * parts still add up to the stored Not curated number.
     */
    public static String notCuratedHeader(Connection connection, Overview overview, PlaceGenusCurationDb.Row row) {
        if (row == null) return null;
        int unidentifiable = Math.max(0, Math.min(row.indetSpecimens, unidentifiableSpecimens(connection, overview, row.subfamily, row.genus)));
        return notCuratedText(row.notCurated, row.morphoNames, row.morphoSpecimens, row.indetSpecimens - unidentifiable,
            row.otherSpecimens + unidentifiable);
    }
}
