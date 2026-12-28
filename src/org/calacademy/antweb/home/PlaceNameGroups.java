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
 * Tests: home.PlaceNameGroupsTest, home.PlaceUnresolvedNamesDbTest, tests/e2e/test_browser.py
 * (test_all_specimen_names_header_...).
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
        /** The taxa: valid species and subspecies, and morphospecies; subspecies and morphospecies: of them (D-732). */
        public int species;
        public int subspecies;
        public int morphospecies;
        public int genusOnly;
        public int higherOnly;
        public int unresolved;
        public int other;

        public void add(String rank, String status, String genus, String species) {
            String g = group(rank, status, genus, species);
            if (SPECIES.equals(g)) {
                this.species++;
                if (Status.MORPHOTAXON.equals(status)) morphospecies++;
                else if (Rank.SUBSPECIES.equals(rank)) subspecies++;
            }
            else if (GENUS_ONLY.equals(g)) genusOnly++;
            else if (HIGHER_ONLY.equals(g)) higherOnly++;
            else if (UNRESOLVED.equals(g)) unresolved++;
            else other++;
        }

        /** The rows: the parts always add up to it. */
        public int total() {
            return species + genusOnly + higherOnly + unresolved + other;
        }

        /** "identified only to genus"; "Say "identified to genus or higher" when the ranks are mixed." (23 Dec 2026, 12:38) */
        public String unidentifiedWords() {
            return higherOnly == 0 ? "identified only to genus" : genusOnly == 0 ? "identified only to subfamily or family" : "identified to genus or higher";
        }

        /** {id, number, words} of each part said; species always, the others when there are any. */
        private List<String[]> parts() {
            List<String[]> parts = new ArrayList<>();
            parts.add(new String[] {"all-names-species", "" + species, org.calacademy.antweb.util.TaxonWords.taxa(species - subspecies - morphospecies, subspecies, morphospecies)});
            // "Names are not identified to subfamily or family. Specimens are." (Brian Fisher, 27 Dec 2026, D-728): no number
            // of such names; a place's list has these rows in a list of their own (withoutUnidentified)
            int notToSpecies = genusOnly + higherOnly;
            if (notToSpecies > 0) parts.add(new String[] {"all-names-genus-only", "" + notToSpecies, "specimens " + unidentifiedWords()});
            if (unresolved > 0) parts.add(new String[] {"all-names-unresolved", "" + unresolved,
                n(unresolved) + " unidentifiable or unrecognized " + (unresolved == 1 ? "name" : "names")});
            if (other > 0) parts.add(new String[] {"all-names-other", "" + other, n(other) + (other == 1 ? " other name" : " other names")});
            return parts;
        }

        /** "120 species \u00b7 specimens identified only to genus \u00b7 2 unidentifiable or unrecognized names" */
        public String text() {
            StringBuilder b = new StringBuilder();
            for (String[] p : parts()) b.append(b.length() == 0 ? "" : " \u00b7 ").append(p[2]);
            return b.toString();
        }

        /** The parts that are not species, or "": "specimens identified only to genus \u00b7 2 unidentifiable or unrecognized names" */
        public String notSpeciesText() {
            StringBuilder b = new StringBuilder();
            for (String[] p : parts().subList(1, parts().size())) b.append(b.length() == 0 ? "" : " \u00b7 ").append(p[2]);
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

    /** Whether a species row stands for specimens identified only to genus or higher ("Pheidole (indet)"). */
    public static boolean isUnidentified(Taxon row) {
        if (row == null) return false;
        String g = group(row.getRank(), row.getStatus(), row.getGenus(), row.getSpecies());
        return GENUS_ONLY.equals(g) || HIGHER_ONLY.equals(g);
    }

    /** "1,234 specimen records" */
    public static String records(int specimens) {
        return n(specimens) + (specimens == 1 ? " specimen record" : " specimen records");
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

    // ---------------------------------------------------------------------------------------- what a museum holds

    /**
     * The genus or subfamily rows of a museum's list in All specimen names (Brian Fisher, 27 Dec 2026, D-725; D-LST-14: "the
     * genus list's All specimen names header counts genera only, then says what else is listed. A placeholder such as
     * "(myrmicinae)" never counts as a genus"): every genus held counts; those without a species-level identification
     * are said after it ("308 genera \u00b7 5 without species-level identifications", Brian Fisher, 27 Dec 2026, 16:00).
     * Placeholder rows are no names of the collection ("Names are not identified to subfamily or family. Specimens
     * are."): they are taken off the list (withoutPlaceholders) and have a list of their own, linked under the header.
     */
    public static final class HeldTally {
        final boolean genusRows;
        public int counted;       // genera (PlaceTotals.isCountedGenus) or valid subfamilies
        public int fossil;        // of them, extinct
        public int noSpecies;     // of them, no specimen identified to species (genus rows)
        public int placeholders;  // "(myrmicinae)", "(formicidae)"
        public int other;         // names AntCat does not know

        public HeldTally(boolean genusRows) {
            this.genusRows = genusRows;
        }

        public void add(String status, String taxonName, String genus, boolean isFossil, boolean hasNoSpecies) {
            boolean counts = genusRows ? PlaceTotals.isCountedGenus(status, taxonName, genus) : PlaceTotals.isCountedSubfamily(status, taxonName);
            if (counts) {
                counted++;
                if (isFossil) fossil++;
                if (hasNoSpecies) noSpecies++;
            } else if (PlaceTotals.isPlaceholder(taxonName) || (genusRows && PlaceTotals.hasParenthesis(genus))) placeholders++;
            else other++;
        }

        public int total() {
            return counted + other;   // the rows shown: the placeholders are not among them
        }

        private List<String[]> parts() {
            List<String[]> parts = new ArrayList<>();
            String noun = genusRows ? (counted == 1 ? " genus" : " genera") : (counted == 1 ? " subfamily" : " subfamilies");
            parts.add(new String[] {"held-counted", "" + counted, n(counted) + noun});
            if (noSpecies > 0) parts.add(new String[] {"held-no-species", "" + noSpecies, n(noSpecies) + " without species-level identifications"});
            if (other > 0) parts.add(new String[] {"held-other", "" + other, n(other) + (other == 1 ? " name" : " names") + " not in AntCat"});
            return parts;
        }

        /** "308 genera \u00b7 5 without species-level identifications" */
        public String text() {
            StringBuilder b = new StringBuilder();
            for (String[] p : parts()) b.append(b.length() == 0 ? "" : " \u00b7 ").append(p[2]);
            return b.toString();
        }

        /** The same for the header, each part in a span with its id and number; nothing to escape. */
        public String html(String noSpeciesUrl) {
            StringBuilder b = new StringBuilder();
            for (String[] p : parts()) {
                boolean link = noSpeciesUrl != null && "held-no-species".equals(p[0]);
                b.append(b.length() == 0 ? "" : " &middot; ").append("<span id=\"").append(p[0]).append("\" data-n=\"").append(p[1]).append("\">")
                 .append(link ? "<a href=\"" + org.calacademy.antweb.util.Html.escAttr(noSpeciesUrl) + "\">" : "").append(p[2]).append(link ? "</a>" : "").append("</span>");
            }
            return b.toString();
        }
    }

    /** Whether a genus or subfamily row stands for specimens identified only to subfamily or family ("(myrmicinae)"). */
    public static boolean isPlaceholderRow(Taxon row) {
        return row != null && (PlaceTotals.isPlaceholder(row.getTaxonName()) || PlaceTotals.hasParenthesis(row.getGenus()));
    }

    /** The rows of a museum's genus or subfamily list: no placeholders (27 Dec 2026). */
    public static ArrayList<Taxon> withoutPlaceholders(Collection<? extends Taxon> rows) {
        ArrayList<Taxon> out = new ArrayList<>();
        if (rows != null) for (Taxon t : rows) if (!isPlaceholderRow(t)) out.add(t);
        return out;
    }

    /**
     * The tally of a museum's genus or subfamily rows, or null when the list is another place's, another view or
     * another rank (its header stays as it is). rowRank: "genus", "Genera", "subfamily" ...; genusRows: null for
     * subfamily rows, or when not read (then nothing is said of species).
     */
    public static HeldTally heldTally(org.calacademy.antweb.Overview overview, String choice, String rowRank,
            Collection<? extends Taxon> rows, org.calacademy.antweb.ListView.GenusRows genusRows) {
        if (!org.calacademy.antweb.ListView.countsWhatIsHeld(overview, choice) || rowRank == null) return null;
        String r = rowRank.toLowerCase(Locale.ROOT);
        boolean genus = r.startsWith("gen");
        if (!genus && !r.startsWith("subfamil")) return null;
        HeldTally t = new HeldTally(genus);
        if (rows != null) for (Taxon row : rows) {
            if (row != null) t.add(row.getStatus(), row.getTaxonName(), row.getGenus(), row.getIsFossil(),
                genus && genusRows != null && genusRows.noSpeciesIdentified(row));
        }
        return t;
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
