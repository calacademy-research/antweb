package org.calacademy.antweb;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.calacademy.antweb.geolocale.Adm1;
import org.calacademy.antweb.geolocale.Country;
import org.calacademy.antweb.geolocale.Geolocale;
import org.calacademy.antweb.geolocale.Region;
import org.calacademy.antweb.geolocale.Subregion;
import org.calacademy.antweb.home.CuratorTaxonSetDb;
import org.calacademy.antweb.home.PlaceTotals;
import org.calacademy.antweb.home.SpecimenDb;
import org.calacademy.antweb.util.DBUtil;

/**
 * The four views of a list (Brian Fisher, 2026-11-02; docs/numbers.md "Views of lists"): Valid, Curated (the default
 * everywhere), All specimen names and Fossil, the same on every kind of list (countries, adm1s, regions, subregions,
 * bioregions, museums, projects, All AntWeb). StatusSet holds the address values and each view's criteria; this class
 * holds what the views add to them:
 *
 *  - Curated morphospecies (vettedCondition). A morphospecies (status morphotaxon) is curated when it is on any curated
 *    list entry: a geolocale_taxon or proj_taxon row whose source is one a curator writes with the Species List Tool or a
 *    list upload (CuratorTaxonSetDb.CURATOR_SOURCES: curator, speciesList, speciesListTool, speciesListUpload; not the
 *    proxy rows of parent regions, not the system lists worldants and allantwebants). Vetting belongs to the
 *    morphospecies: once curated it is in the Curated view of every place where it is on the list or, on country, adm1,
 *    region and subregion lists, where its not red-flagged specimens were collected (bioregion, museum and All AntWeb
 *    lists already take every specimen name). A curator who removes it from one place's list (a dispute,
 *    geolocale_taxon_dispute or proj_taxon_dispute) takes it off that place only (notDisputed). Computed at query time:
 *    one indexed lookup of geolocale_taxon by taxon_name per morphospecies row, then one primary-key lookup of
 *    proj_taxon per curated project; no stored flag, so a curator's change shows at once.
 *  - The specimen names of geolocale lists (addsSpecimenNames, specimenNamesSet, collectedHere): country and adm1 lists
 *    take valid names from specimens but not morphospecies or indet names, so Curated adds the curated morphospecies and
 *    All specimen names every counted name collected there (TaxaPage.specimenNamesWhere).
 *  - The genus rows (GenusRows): each row's Species in the view, its Not curated number (counted nightly,
 *    home.PlaceGenusCurationDb; the specimens of the genus collected here whose name is not curated:
 *    notCuratedCondition), its species imaged (Images: "N species imaged", StatisticsDb.antImagedNames), and which genus
 *    rows the views Valid and Curated show: a genus known in the place only from specimens identified to genus
 *    ("Acropyga (indet)": indetermined, unidentifiable) appears only in All specimen names (keepGenus).
 *  - The place's specimens by name (PlaceSpecimens), red-flagged ones never counted: the specimen numbers of rows added
 *    from specimens, the source icon (specimens trump literature: sourceKind) and the names the views add. Genus lists
 *    read them from place_specimen_name (stored nightly with the Not curated numbers: loadStoredPlaceSpecimens; 2026-11-02,
 *    speed: reading the place's specimens took 1.4 to 2.2 s per genus list), species lists from the specimen table.
 *  - The view Not curated (StatusSet.LIST_NOT_CURATED, reached from a genus row's Not curated number, not one of the four
 *    buttons): the names whose specimens that number counts.
 *
 * Tests without a database: test.org.calacademy.antweb.ListViewTest; SQL against MySQL: home.PlaceTaxonNotesDbTest.
 */
public final class ListView {

    private ListView() {
    }

    // ------------------------------------------------------------------------------------------------- labels

    /**
     * The hover text of a view's button (title attribute). pluralRank: the rows' rank ("species", "genera",
     * "subfamilies").
     */
    public static String choiceTitle(String choice, String pluralRank) {
        String r = pluralRank == null ? "names" : pluralRank.toLowerCase(Locale.ROOT);
        if (StatusSet.LIST_VALID.equals(choice)) return "Valid " + r + ": names AntCat calls valid, from specimens, curated entries or literature";
        if (StatusSet.LIST_VETTED.equals(choice)) return "Valid " + r + " and curated morphospecies (morphospecies a curator has put on a species list)";
        if (StatusSet.LIST_ALL.equals(choice)) return "Every name with specimens here: also the other morphospecies and the specimens identified only to genus";
        if (StatusSet.LIST_FOSSIL.equals(choice)) return r.startsWith("genera") || r.startsWith("subfamil")
            ? "The " + r + " with fossil species on this list, extinct and living" : "Fossil " + r;
        if (StatusSet.LIST_NOT_CURATED.equals(choice)) return "Names with specimens here that are not curated: morphospecies no curator has put on a list, specimens identified only to genus, names not in AntCat";
        return null;
    }

    /** The plain-words description of the four views, for "About this list" (web/common/taxonSetHeaderNotes.jsp). */
    public static String[][] viewDescriptions() {
        return new String[][] {
            {"Valid", "names AntCat calls valid, from specimens collected here (red-flagged specimens never count), from"
                + " curators' entries or from the literature."},
            {"Curated", "Valid plus the curated morphospecies. A morphospecies is curated once a curator has put it on any"
                + " species list; it then shows wherever its specimens were collected, unless a curator removed it from"
                + " that place's list. A list opens with this view; a museum's list opens with All specimen names."},
            {"All specimen names", "Curated plus every other morphospecies and the specimens identified only to genus"
                + " (\"Acropyga (indet)\"). A genus known here only from such specimens is listed only in this view."},
            {"Fossil", "fossil species and subspecies; the Fossil genus and subfamily lists show the genera and subfamilies"
                + " with fossil species here, living ones too (marked † when extinct)."},
        };
    }

    // ------------------------------------------------------------------------------------------------- SQL

    /**
     * SQL: the name (alias a: taxon, specimen, or another table with taxon_name) is on a curated entry of some list: a
     * geolocale_taxon or proj_taxon row with a curator's source (CuratorTaxonSetDb.CURATOR_SOURCES), outside the system
     * lists (CuratorTaxonSetDb.SYSTEM_PROJECTS). With status morphotaxon: a curated morphospecies; for a genus row (a
     * morphogenus), also a curated entry of one of its species.
     */
    public static String vettedCondition(String alias) {
        String sources = CuratorTaxonSetDb.curatorSourceList();
        StringBuilder sys = new StringBuilder("(");
        for (int i = 0; i < CuratorTaxonSetDb.SYSTEM_PROJECTS.size(); i++) {
            if (i > 0) sys.append(", ");
            sys.append("'").append(CuratorTaxonSetDb.SYSTEM_PROJECTS.get(i)).append("'");
        }
        sys.append(")");
        String own = "(exists (select 1 from geolocale_taxon vgt where vgt.taxon_name = " + alias + ".taxon_name and vgt.source in " + sources + ")"
            + " or exists (select 1 from project vp join proj_taxon vpt on vpt.project_name = vp.project_name"
            + " where vpt.taxon_name = " + alias + ".taxon_name and vpt.source in " + sources + " and vp.project_name not in " + sys + "))";
        // A morphogenus (a genus row: no space in its taxon name) is curated when a curated morphospecies of it is
        // (rule of 2026-11-02; review of #316: its own genus row is rarely a curator's entry). Matched by subfamily and
        // genus (taxon's genus_species_subspecies index, then geolocale_taxon and proj_taxon by taxon_name), not by a
        // name prefix: no LIKE wildcards ("_" in morphogenus names), no scan. Only genus rows pay for it.
        String sameGenus = "vts.genus = " + alias + ".genus and vts.subfamily = " + alias + ".subfamily and vts.status = 'morphotaxon'"
            + " and vts.taxarank in ('species', 'subspecies')";
        String under = "(instr(" + alias + ".taxon_name, ' ') = 0 and coalesce(" + alias + ".genus, '') <> '' and ("
            + "exists (select 1 from taxon vts join geolocale_taxon vgs on vgs.taxon_name = vts.taxon_name where " + sameGenus
            + " and vgs.source in " + sources + ")"
            + " or exists (select 1 from taxon vts join proj_taxon vpts on vpts.taxon_name = vts.taxon_name where " + sameGenus
            + " and vpts.source in " + sources + " and vpts.project_name not in " + sys + ")"
            + " or " + org.calacademy.antweb.home.MorphoLocalSpecimen.recognizedSpeciesOfGenusCondition(alias) + "))";
        // Recognition outlives the entry: a morphospecies whose curator's entry left a list because no specimen from that
        // place has the name any more stays curated (D-767; home.MorphoLocalSpecimen writes the name down first).
        return "(" + own + " or " + org.calacademy.antweb.home.MorphoLocalSpecimen.recognizedCondition(alias) + " or " + under + ")";
    }

    /**
     * SQL: the name (alias a: taxon, specimen) is counted and not curated (Brian Fisher, 2026-11-02, the Not curated column
     * and view): of a counted status (StatusSet.getCountables) and neither a valid name nor a curated morphospecies
     * (vettedCondition). So uncurated morphospecies, names identified only to genus ("(indet)", indetermined,
     * unidentifiable) and names AntCat does not know (unrecognized). The nightly count (home.PlaceGenusCurationDb) and the
     * view use this one condition.
     */
    public static String notCuratedCondition(String alias) {
        return "(" + alias + ".status in " + StatusSet.getCountables().trim() + " and not (" + alias + ".status = '" + Status.VALID + "' or ("
            + alias + ".status = '" + Status.MORPHOTAXON + "' and " + vettedCondition(alias) + ")))";
    }

    /** Whether the view adds the names of specimens collected in the place: country, adm1, region and subregion lists. */
    public static boolean addsSpecimenNames(Overview overview) {
        // Countries and adm1s. A region's or subregion's list already holds its countries' specimen names (proxy rows of
        // the nightly), and reading every specimen of Africa per page took 3 to 6 s on staging (2026-11-02, review of #316).
        if (!(overview instanceof Country || overview instanceof Adm1)) return false;
        String c = PlaceTaxonNotes.placeSpecimenCriteria(overview);
        return c != null && !c.isEmpty();
    }

    /**
     * The set of the specimen names a view adds (TaxaPage.specimenNamesWhere), or null when it adds none: Curated the
     * curated morphospecies (StatusSet.VETTED_MORPHO), All specimen names every counted status (StatusSet.ALL_NAMES).
     */
    public static StatusSet specimenNamesSet(StatusSet viewSet) {
        if (viewSet == null) return null;
        if (StatusSet.VETTED.equals(viewSet.getValue())) return new StatusSet(StatusSet.VETTED_MORPHO);
        if (StatusSet.ALL_NAMES.equals(viewSet.getValue())) return new StatusSet(StatusSet.ALL_NAMES);
        if (StatusSet.NOT_CURATED.equals(viewSet.getValue())) return new StatusSet(StatusSet.NOT_CURATED);
        return null;
    }

    /** SQL: the name (alias) is the name of an ant specimen collected in the place (placeCriteria), not red-flagged. */
    public static String collectedHere(String alias, String placeCriteria) {
        return alias + ".taxon_name in (select specimen.taxon_name from specimen where" + SpecimenDb.getAntSpecimenCriteria("specimen")
            + " and " + SpecimenDb.notRedFlagged("specimen") + (placeCriteria == null ? "" : placeCriteria) + ")";
    }

    /**
     * SQL: the name (alias) is one of these (the names of the specimens collected in a place, read once by
     * loadPlaceSpecimens; the same rows as collectedHere without another scan of the specimen table). "1 = 0" when none.
     */
    public static String namedIn(String alias, java.util.Collection<String> names) {
        if (names == null || names.isEmpty()) return "1 = 0";
        StringBuilder b = new StringBuilder(alias).append(".taxon_name in (");
        boolean first = true;
        for (String n : names) {
            if (!first) b.append(", ");
            b.append(DBUtil.sqlLiteral(n));
            first = false;
        }
        return b.append(")").toString();
    }

    /** SQL (" and ...", or ""): the name (alias) is not disputed in the place (removed from its list by a curator). */
    public static String notDisputed(Overview overview, String alias) {
        if (overview instanceof Geolocale) {
            return " and not exists (select 1 from geolocale_taxon_dispute gtd where gtd.geolocale_id = " + ((Geolocale) overview).getId()
                + " and gtd.taxon_name = " + alias + ".taxon_name)";
        }
        if (overview instanceof Project) {
            return " and not exists (select 1 from proj_taxon_dispute ptd where ptd.project_name = " + DBUtil.sqlQuote(overview.getName())
                + " and ptd.taxon_name = " + alias + ".taxon_name)";
        }
        return "";
    }

    /**
     * A name removed from a place's list (Brian Fisher, 2026-11-03: transparency): when, by whom (a curator's name, or the
     * job that removed it), and why (the curator's reason, or the job's; may be null).
     */
    public static final class Removal {
        public final java.util.Date date;
        public final String by;
        public final String reason;

        public Removal(java.util.Date date, String by, String reason) {
            this.date = date;
            this.by = by;
            this.reason = reason;
        }

        /** The full text: "removed from the list by Jack Longino (2018-11-16): not in Mozambique". */
        public String text() {
            StringBuilder b = new StringBuilder("removed from the list");
            if (by != null && !by.isEmpty()) b.append(" by ").append(by);
            if (date != null) b.append(" (").append(new java.text.SimpleDateFormat("yyyy-MM-dd").format(date)).append(")");
            if (reason != null && !reason.isEmpty()) b.append(": ").append(reason);
            return b.toString();
        }
    }

    /** The name shown for a curator (LoginMgr's logins in memory): first and last name, else "a curator". */
    static String curatorName(int loginId) {
        org.calacademy.antweb.Login login = org.calacademy.antweb.util.LoginMgr.getLogin(loginId);
        if (login == null) return "a curator";
        String n = ((login.getFirstName() == null ? "" : login.getFirstName()) + " " + (login.getLastName() == null ? "" : login.getLastName())).trim();
        if (n.isEmpty() && login.getName() != null) n = login.getName();
        return n.isEmpty() ? "a curator" : n;
    }

    /**
     * The names removed from the place's list, by name (2026-11-03, the view All specimen names shows them marked): the
     * disputes (a curator removed the name with the Species List Tool; geolocale_taxon_dispute, proj_taxon_dispute: date,
     * curator, reason) and the newest list_removal_log row of each name that is not on the list now (removed by a
     * curator or a job); of the two the newer, the dispute when they are of the same save. Two queries per page, none per
     * row. Null for places without curated lists (museums, bioregions) or when there are none.
     */
    public static Map<String, Removal> loadRemovals(Connection connection, Overview overview) throws SQLException {
        String type, key, disputeTable, keyColumn, listTable;
        if (overview instanceof Geolocale) {
            type = "geolocale"; key = String.valueOf(((Geolocale) overview).getId());
            disputeTable = "geolocale_taxon_dispute"; keyColumn = "geolocale_id"; listTable = "geolocale_taxon";
        } else if (overview instanceof Project) {
            type = "project"; key = overview.getName();
            disputeTable = "proj_taxon_dispute"; keyColumn = "project_name"; listTable = "proj_taxon";
        } else {
            return null;
        }
        Map<String, Removal> out = new HashMap<>();
        boolean reasonColumn = columnExists(connection, disputeTable, "reason");
        try (PreparedStatement stmt = connection.prepareStatement("select taxon_name, created, curator_id, "
                + (reasonColumn ? "reason" : "null") + " from " + disputeTable + " where " + keyColumn + " = ? order by created")) {
            stmt.setString(1, key);
            try (ResultSet r = stmt.executeQuery()) {
                while (r.next()) {
                    int curator = r.getInt(3);
                    out.put(r.getString(1), new Removal(r.getTimestamp(2), r.wasNull() || curator <= 0 ? null : curatorName(curator), r.getString(4)));
                }
            }
        }
        if (tableExists(connection, "list_removal_log")) {
            try (PreparedStatement stmt = connection.prepareStatement("select g.taxon_name, g.removed_at, g.removed_by_login, g.removed_by_job, g.reason"
                    + " from list_removal_log g where g.list_type = ? and g.list_key = ?"
                    + " and not exists (select 1 from " + listTable + " x where x." + keyColumn + " = ? and x.taxon_name = g.taxon_name)"
                    + " order by g.removed_at, g.id")) {
                stmt.setString(1, type);
                stmt.setString(2, key);
                stmt.setString(3, key);
                try (ResultSet r = stmt.executeQuery()) {
                    while (r.next()) {
                        String name = r.getString(1);
                        java.util.Date at = r.getTimestamp(2);
                        int login = r.getInt(3);
                        String by = !r.wasNull() && login > 0 ? curatorName(login) : r.getString(4);
                        Removal had = out.get(name);
                        // the same save writes the dispute and the log row: keep the dispute (with the log's reason if it has none)
                        if (had != null && had.date != null && at != null && Math.abs(at.getTime() - had.date.getTime()) < 120000L) {
                            if (had.reason == null && r.getString(5) != null) out.put(name, new Removal(had.date, had.by, r.getString(5)));
                            continue;
                        }
                        if (had == null || had.date == null || (at != null && at.after(had.date))) out.put(name, new Removal(at, by, r.getString(5)));
                    }
                }
            }
        }
        return out.isEmpty() ? null : out;
    }

    private static boolean tableExists(Connection connection, String table) throws SQLException {
        try (PreparedStatement stmt = connection.prepareStatement(
                "select 1 from information_schema.tables where table_schema = database() and table_name = ?")) {
            stmt.setString(1, table);
            try (ResultSet r = stmt.executeQuery()) { return r.next(); }
        }
    }

    private static boolean columnExists(Connection connection, String table, String column) throws SQLException {
        try (PreparedStatement stmt = connection.prepareStatement(
                "select 1 from information_schema.columns where table_schema = database() and table_name = ? and column_name = ?")) {
            stmt.setString(1, table);
            stmt.setString(2, column);
            try (ResultSet r = stmt.executeQuery()) { return r.next(); }
        }
    }

    /** Characters of the reason shown on the line (the whole text is in the title). */
    static final int MARK_REASON_CHARS = 80;

    /**
     * The mark of a name removed from the list, after its name in All specimen names ("" when not removed): one line,
     * "removed from the list by <curator or job> (<date>): <reason>", the reason cut to MARK_REASON_CHARS, the whole text
     * in the title; everything escaped (Brian Fisher, 2026-11-03: transparency).
     */
    public static String removedMarkHtml(Map<String, Removal> removals, String taxonName) {
        if (removals == null || taxonName == null) return "";
        Removal r = removals.get(taxonName);
        if (r == null) return "";
        String shown = r.reason != null && r.reason.length() > MARK_REASON_CHARS
            ? new Removal(r.date, r.by, r.reason.substring(0, MARK_REASON_CHARS) + "...").text() : r.text();
        String title = r.text() + ". Shown here because specimens of this name were collected here.";
        return " <span class=\"removed-from-list\" title=\"" + org.calacademy.antweb.util.Html.escAttr(title) + "\">"
            + org.calacademy.antweb.util.Html.esc(shown) + "</span>";
    }

    /** Whether a list reads the place's specimens as a whole (source icons, rows from specimens): not regions or subregions. */
    public static boolean readsPlaceSpecimens(Overview overview) {
        return !(overview instanceof Region || overview instanceof Subregion);
    }

    /**
     * SQL: the name (alias) was collected in the place, from the names already read (collected), or null to select them
     * with a subquery of the specimen table (collectedHere): stored names (place_specimen_name) by a subquery of that
     * table (indexed, no IN list limit); names read from the specimen table as an IN list up to TaxaPage.MAX_NAMED_IN.
     */
    public static String hereCondition(String alias, PlaceSpecimens collected) {
        if (collected == null) return null;
        if (collected.storedType != null) {
            return alias + ".taxon_name in (select psn.taxon_name from place_specimen_name psn where psn.list_type = "
                + DBUtil.sqlLiteral(collected.storedType) + " and psn.list_key = " + DBUtil.sqlLiteral(collected.storedKey) + ")";
        }
        if (collected.taxonNames().size() > TaxaPage.MAX_NAMED_IN) return null;
        return namedIn(alias, collected.taxonNames());
    }

    /** Whether the overview has the four views (not the AntCat list and Fossil Ants, which keep their own sets). */
    public static boolean hasViews(Overview overview) {
        return overview != null && !StatusSet.hasOwnStatusSets(overview.getName());
    }

    // ------------------------------------------------------------------------------------------------- fossil button

    /**
     * Request attribute (Boolean) read by web/common/statusesDisplay.jsp: whether the list has fossil names in the place,
     * so the Fossil button is shown (Brian Fisher, 2026-11-02: hide it otherwise, not greyed). Not set: shown.
     */
    public static final String HAS_FOSSIL_ATTR = "listHasFossil";

    /**
     * One EXISTS query: the rows of the view Fossil (the list's valid fossil names of rank rowRank: subfamily, genus or
     * species), of one subfamily or genus when given (a browse page's children).
     */
    public static String hasFossilSql(Overview overview, String rowRank, String subfamily, String genus) {
        String q = "select 1" + TaxaPage.listWhere(overview, rowRank, true, StatusSet.listStatusSet(StatusSet.LIST_FOSSIL));
        if (subfamily != null && !subfamily.isEmpty()) q += " and taxon.subfamily = " + DBUtil.sqlLiteral(subfamily);
        if (genus != null && !genus.isEmpty()) q += " and taxon.genus = " + DBUtil.sqlLiteral(genus);
        return q + " limit 1";
    }

    public static boolean hasFossil(Connection connection, Overview overview, String rowRank, String subfamily, String genus) throws SQLException {
        try (PreparedStatement stmt = connection.prepareStatement(hasFossilSql(overview, rowRank, subfamily, genus));
             ResultSet r = stmt.executeQuery()) {
            return r.next();
        }
    }

    /**
     * Sets HAS_FOSSIL_ATTR for a list with the four views (not the AntCat list and Fossil Ants: their own choices). On a
     * database error the attribute is not set and the button is shown.
     */
    public static void setHasFossil(jakarta.servlet.http.HttpServletRequest request, Connection connection, Overview overview,
            String rowRank, String subfamily, String genus) {
        if (!hasViews(overview) || rowRank == null) return;
        if (!(Rank.SUBFAMILY.equals(rowRank) || Rank.GENUS.equals(rowRank) || Rank.SPECIES.equals(rowRank))) return;
        try {
            request.setAttribute(HAS_FOSSIL_ATTR, hasFossil(connection, overview, rowRank, subfamily, genus));
        } catch (SQLException | RuntimeException e) {
            org.apache.commons.logging.LogFactory.getLog(ListView.class).warn("setHasFossil() overview:" + overview + " e:" + e);
        }
    }

    /** Whether the Fossil button is shown: the list has fossil names, or not known, or Fossil is the current view. */
    public static boolean showsFossilButton(Object hasFossilAttr, String current) {
        return StatusSet.LIST_FOSSIL.equals(current) || !Boolean.FALSE.equals(hasFossilAttr);
    }

    // ------------------------------------------------------------------------------------------------- place specimens

    /**
     * The not red-flagged ant specimens collected in a place, by name (one grouped query): {subfamily, genus, species,
     * subspecies, taxarank, status} and the number of specimens of each name.
     */
    public static final class PlaceSpecimens {
        final Map<String, String[]> names = new LinkedHashMap<>();
        final Map<String, Integer> counts = new HashMap<>();
        /** Read from place_specimen_name (the nightly count): its list_type and list_key; null when read from the specimens. */
        String storedType;
        String storedKey;

        /** Marks the names as those stored for the place (hereCondition then selects them from place_specimen_name). */
        public PlaceSpecimens stored(String type, String key) {
            this.storedType = type;
            this.storedKey = key;
            return this;
        }

        public boolean isStored() {
            return storedType != null;
        }

        /** Adds one name (also for tests). */
        public void add(String taxonName, String subfamily, String genus, String species, String subspecies, String taxarank,
                String status, int count) {
            if (taxonName == null || count <= 0) return;
            names.put(taxonName, new String[] {subfamily, genus, species, subspecies, taxarank, status});
            counts.merge(taxonName, count, Integer::sum);
        }

        /** The names asked for (loadPlaceSpecimens with names); null when every name of the place was read. */
        private Set<String> asked;

        /** Marks what was read as the specimens of these names only (null: of every name). */
        public PlaceSpecimens of(java.util.Collection<String> names) {
            this.asked = names == null ? null : new HashSet<>(names);
            return this;
        }

        /** Whether the specimens of the name were read, so that count 0 means none here. */
        public boolean covers(String taxonName) {
            return asked == null || asked.contains(taxonName);
        }

        /** The specimens of the name collected here (0 when none). */
        public int count(String taxonName) {
            Integer n = taxonName == null ? null : counts.get(taxonName);
            return n == null ? 0 : n;
        }

        public boolean has(String taxonName) {
            return count(taxonName) > 0;
        }

        public Set<String> taxonNames() {
            return names.keySet();
        }
    }

    /**
     * The query of PlaceSpecimens: the place's specimens grouped by name first, then the names' rows. Parameters, in this
     * order: the subfamily (bySubfamily), the genus (byGenus).
     */
    public static String placeSpecimensSql(String placeCriteria, boolean bySubfamily, boolean byGenus) {
        return placeSpecimensSql(placeCriteria, bySubfamily, byGenus, 0);
    }

    /** The same, of names only (nNames parameters after the others: the taxon names), when nNames > 0. */
    public static String placeSpecimensSql(String placeCriteria, boolean bySubfamily, boolean byGenus, int nNames) {
        return placeSpecimensSql(java.util.Collections.singletonList(placeCriteria), bySubfamily, byGenus, nNames);
    }

    /**
     * The same, the place's specimens as disjoint parts (PlaceTaxonNotes.placeSpecimenParts: a country's specimens of
     * specimen.country, then those of island_country only), one select each, added up by name (union all), so each part
     * can use its own index (2026-11-09: "country = X or island_country = X" used none, a scan per country). The
     * parameters (subfamily, genus, names) come once per part, in that order.
     */
    public static String placeSpecimensSql(List<String> parts, boolean bySubfamily, boolean byGenus, int nNames) {
        StringBuilder in = new StringBuilder();
        if (nNames > 0) {
            in.append(" and specimen.taxon_name in (");
            for (int i = 0; i < nNames; i++) in.append(i == 0 ? "?" : ", ?");
            in.append(")");
        }
        String filter = (bySubfamily ? " and specimen.subfamily = ?" : "") + (byGenus ? " and specimen.genus = ?" : "") + in;
        String base = "select specimen.taxon_name from specimen where" + SpecimenDb.getAntSpecimenCriteria("specimen")
            + " and " + SpecimenDb.notRedFlagged("specimen") + filter;
        String grouped;
        if (parts.size() == 1) {
            String placeCriteria = parts.get(0);
            grouped = "select specimen.taxon_name, count(*) n from specimen where" + SpecimenDb.getAntSpecimenCriteria("specimen")
                + " and " + SpecimenDb.notRedFlagged("specimen") + filter
                + (placeCriteria == null ? "" : placeCriteria)
                + " group by specimen.taxon_name";
        } else {
            StringBuilder u = new StringBuilder();
            for (String part : parts) {
                if (u.length() > 0) u.append(" union all ");
                u.append(base).append(part == null ? "" : part);
            }
            grouped = "select y.taxon_name, count(*) n from (" + u + ") y group by y.taxon_name";
        }
        return "select t.taxon_name, t.subfamily, t.genus, t.species, t.subspecies, t.taxarank, t.status, x.n"
            + " from (" + grouped + ") x"
            + " join taxon t on t.taxon_name = x.taxon_name where t.family = 'formicidae'";
    }

    /**
     * The place's specimens by name, only a subfamily's or one genus's when given. Null for all of AntWeb and for places
     * that select no specimens (curated projects).
     */
    public static PlaceSpecimens loadPlaceSpecimens(Connection connection, Overview overview, String subfamily, String genus) throws SQLException {
        return loadPlaceSpecimens(connection, overview, subfamily, genus, null);
    }

    /** Names in one query of loadPlaceSpecimens with a list of names. */
    static final int NAMES_PER_QUERY = 500;

    /**
     * The same, of these names only when names is not null (species lists: the rows whose source icon or specimen number
     * needs it, not every name collected there), in queries of NAMES_PER_QUERY names.
     */
    public static PlaceSpecimens loadPlaceSpecimens(Connection connection, Overview overview, String subfamily, String genus,
            java.util.Collection<String> names) throws SQLException {
        String criteria = PlaceTaxonNotes.placeSpecimenCriteria(overview);
        if (connection == null || criteria == null || criteria.isEmpty()) return null;
        List<String> parts = PlaceTaxonNotes.placeSpecimenParts(overview);
        boolean bySubfamily = subfamily != null && !subfamily.isEmpty();
        boolean byGenus = genus != null && !genus.isEmpty();
        PlaceSpecimens out = new PlaceSpecimens().of(names);
        List<List<String>> chunks = new ArrayList<>();
        if (names == null) {
            chunks.add(null);
        } else {
            List<String> all = new ArrayList<>(new java.util.LinkedHashSet<>(names));
            for (int k = 0; k < all.size(); k += NAMES_PER_QUERY) chunks.add(all.subList(k, Math.min(all.size(), k + NAMES_PER_QUERY)));
        }
        for (List<String> chunk : chunks) {
            int nNames = chunk == null ? 0 : chunk.size();
            try (PreparedStatement stmt = connection.prepareStatement(placeSpecimensSql(parts, bySubfamily, byGenus, nNames))) {
                int i = 0;
                for (int p = 0; p < parts.size(); p++) {
                    if (bySubfamily) stmt.setString(++i, subfamily);
                    if (byGenus) stmt.setString(++i, genus);
                    if (chunk != null) for (String n : chunk) stmt.setString(++i, n);
                }
                try (ResultSet r = stmt.executeQuery()) {
                    while (r.next()) {
                        out.add(r.getString("taxon_name"), r.getString("subfamily"), r.getString("genus"), r.getString("species"),
                            r.getString("subspecies"), r.getString("taxarank"), r.getString("status"), r.getInt("n"));
                    }
                }
            }
        }
        return out;
    }

    /**
     * The query of the stored names of a place (place_specimen_name, written by the nightly count with the Not curated
     * numbers): the same columns as placeSpecimensSql. Parameters: list_type, list_key, the subfamily (bySubfamily).
     */
    public static String storedPlaceSpecimensSql(boolean bySubfamily) {
        return "select t.taxon_name, t.subfamily, t.genus, t.species, t.subspecies, t.taxarank, t.status, p.specimens n"
            + " from place_specimen_name p join taxon t on t.taxon_name = p.taxon_name"
            + " where p.list_type = ? and p.list_key = ? and t.family = 'formicidae'" + (bySubfamily ? " and t.subfamily = ?" : "");
    }

    /**
     * The place's names as stored by the nightly count (one indexed read; 2026-11-02, speed: genus lists no longer read
     * the specimen table), only a subfamily's when given; null when the place has no stored names (regions,
     * subregions, projects) or its kind was never counted (table missing or empty: the caller reads the specimens).
     * After an upload the names catch up the next morning.
     */
    public static PlaceSpecimens loadStoredPlaceSpecimens(Connection connection, Overview overview, String subfamily) {
        String[] tk = org.calacademy.antweb.home.PlaceGenusCurationDb.typeAndKey(overview);
        if (connection == null || tk == null) return null;
        if (!org.calacademy.antweb.home.PlaceGenusCurationDb.namesFilled(connection, tk[0])) return null;
        boolean bySubfamily = subfamily != null && !subfamily.isEmpty();
        PlaceSpecimens out = new PlaceSpecimens().stored(tk[0], tk[1]);
        try (PreparedStatement stmt = connection.prepareStatement(storedPlaceSpecimensSql(bySubfamily))) {
            stmt.setString(1, tk[0]);
            stmt.setString(2, tk[1]);
            if (bySubfamily) stmt.setString(3, subfamily);
            try (ResultSet r = stmt.executeQuery()) {
                while (r.next()) {
                    out.add(r.getString("taxon_name"), r.getString("subfamily"), r.getString("genus"), r.getString("species"),
                        r.getString("subspecies"), r.getString("taxarank"), r.getString("status"), r.getInt("n"));
                }
            }
        } catch (SQLException e) {
            org.apache.commons.logging.LogFactory.getLog(ListView.class).warn("loadStoredPlaceSpecimens() overview:" + overview + " e:" + e);
            return null;
        }
        return out;
    }

    /**
     * The place's specimens by name for a genus list (one subfamily when given): the stored names; when there are none
     * yet, on country and adm1 lists (whose views add the names collected there) the specimen table, elsewhere none
     * (museum and bioregion lists hold their specimen names; the source icon then comes from the list row).
     */
    public static PlaceSpecimens genusListSpecimens(Connection connection, Overview overview, String subfamily) throws SQLException {
        PlaceSpecimens stored = loadStoredPlaceSpecimens(connection, overview, subfamily);
        if (stored != null) return stored;
        if (addsSpecimenNames(overview)) return loadPlaceSpecimens(connection, overview, subfamily, null);
        return null;
    }

    // ------------------------------------------------------------------------------------------------- view names

    /** The species and subspecies names of a view in a place: taxon name -> {subfamily, genus, status}. */
    public static final class ViewNames {
        final Map<String, String[]> names = new HashMap<>();

        public void add(String taxonName, String subfamily, String genus, String status) {
            if (taxonName != null) names.put(taxonName, new String[] {subfamily, genus, status});
        }

        public boolean contains(String taxonName) {
            return names.containsKey(taxonName);
        }

        public Set<String> taxonNames() {
            return names.keySet();
        }

        /** The names of these statuses. */
        public List<String> namesOf(List<String> statuses) {
            List<String> out = new ArrayList<>();
            for (Map.Entry<String, String[]> e : names.entrySet()) if (statuses.contains(e.getValue()[2])) out.add(e.getKey());
            return out;
        }

        /** Of the names given (imaged ones), how many by genus (key OtherNames.key(subfamily, genus)). */
        public Map<String, Integer> countByGenusOf(java.util.Collection<String> which) {
            Map<String, Integer> out = new HashMap<>();
            if (which == null) return out;
            for (String n : which) {
                String[] v = names.get(n);
                if (v != null) out.merge(PlaceTaxonNotes.OtherNames.key(v[0], v[1]), 1, Integer::sum);
            }
            return out;
        }

        /** Names by genus (key OtherNames.key(subfamily, genus)); statuses: null for any, else only those. */
        public Map<String, Integer> countByGenus(List<String> statuses) {
            Map<String, Integer> out = new HashMap<>();
            for (String[] v : names.values()) {
                if (statuses != null && !statuses.contains(v[2])) continue;
                out.merge(PlaceTaxonNotes.OtherNames.key(v[0], v[1]), 1, Integer::sum);
            }
            return out;
        }
    }

    /** The query of a view's species and subspecies names (TaxaPage.viewQuery), of one subfamily or genus when given. */
    public static String viewNamesSql(Overview overview, StatusSet viewSet, String subfamily, String genus) {
        return viewNamesSql(overview, viewSet, subfamily, genus, null);
    }

    /** The same, the specimen half on the names collected here given (null: a subquery). */
    public static String viewNamesSql(Overview overview, StatusSet viewSet, String subfamily, String genus, java.util.Collection<String> collected) {
        String extra = "";
        if (subfamily != null && !subfamily.isEmpty()) extra += " and taxon.subfamily = " + DBUtil.sqlQuote(subfamily);
        if (genus != null && !genus.isEmpty()) extra += " and taxon.genus = " + DBUtil.sqlQuote(genus);
        return TaxaPage.viewQuery(overview, Rank.SPECIES, true, viewSet,
            "taxon.taxon_name as taxon_name, taxon.subfamily as subfamily, taxon.genus as genus, taxon.status as status", extra, collected);
    }

    public static ViewNames loadViewNames(Connection connection, Overview overview, StatusSet viewSet, String subfamily, String genus) throws SQLException {
        return loadViewNames(connection, overview, viewSet, subfamily, genus, null);
    }

    /** The same, the specimen half on the names collected here as hereCondition gives them (null: a subquery). */
    public static String viewNamesSqlHere(Overview overview, StatusSet viewSet, String subfamily, String genus, String here) {
        return viewNamesSqlHere(overview, viewSet, subfamily, genus, here, null);
    }

    /** The same, of the living (fossil 0) or fossil (fossil 1) names only; null: both. */
    public static String viewNamesSqlHere(Overview overview, StatusSet viewSet, String subfamily, String genus, String here, Integer fossil) {
        String extra = fossil == null ? "" : " and taxon.fossil = " + (fossil == 1 ? 1 : 0);
        if (subfamily != null && !subfamily.isEmpty()) extra += " and taxon.subfamily = " + DBUtil.sqlQuote(subfamily);
        if (genus != null && !genus.isEmpty()) extra += " and taxon.genus = " + DBUtil.sqlQuote(genus);
        return TaxaPage.viewQueryHere(overview, Rank.SPECIES, true, viewSet,
            "taxon.taxon_name as taxon_name, taxon.subfamily as subfamily, taxon.genus as genus, taxon.status as status", extra, here);
    }

    public static ViewNames loadViewNames(Connection connection, Overview overview, StatusSet viewSet, String subfamily, String genus,
            PlaceSpecimens collected) throws SQLException {
        return loadViewNames(connection, overview, viewSet, subfamily, genus, collected, null);
    }

    /** The same, of the living (fossil 0) or fossil (fossil 1) names only; null: both. */
    public static ViewNames loadViewNames(Connection connection, Overview overview, StatusSet viewSet, String subfamily, String genus,
            PlaceSpecimens collected, Integer fossil) throws SQLException {
        ViewNames out = new ViewNames();
        // stored names: a subquery of place_specimen_name; names read here: an IN list, above MAX_NAMED_IN names the
        // specimen half keeps its subquery (no very long IN list; review of #316)
        try (PreparedStatement stmt = connection.prepareStatement(viewNamesSqlHere(overview, viewSet, subfamily, genus,
                hereCondition("taxon", collected), fossil));
             ResultSet r = stmt.executeQuery()) {
            while (r.next()) out.add(r.getString("taxon_name"), r.getString("subfamily"), r.getString("genus"), r.getString("status"));
        }
        return out;
    }

    // ------------------------------------------------------------------------------------------------- rules

    /** The statuses of a species-level name that show a genus is known from more than specimens identified to genus. */
    public static final List<String> BEYOND_GENUS_STATUSES = java.util.Arrays.asList(Status.VALID, Status.MORPHOTAXON, Status.UNRECOGNIZED);

    /**
     * The specimens collected here under names not in the view, by genus (the line under a genus page's species; the
     * Other specimens column of genus lists until 2026-11-02, replaced by Not curated): the place's names of species or
     * subspecies rank, of a counted status, identified to genus, that are not names of the view.
     */
    public static PlaceTaxonNotes.OtherNames otherNames(PlaceSpecimens specimens, ViewNames view) {
        if (specimens == null) return null;
        PlaceTaxonNotes.OtherNames out = new PlaceTaxonNotes.OtherNames();
        for (Map.Entry<String, String[]> e : specimens.names.entrySet()) {
            String[] v = e.getValue();
            if (!(Rank.SPECIES.equals(v[4]) || Rank.SUBSPECIES.equals(v[4]))) continue;
            if (!StatusSet.isAllAntwebAnts(v[5]) || !PlaceTotals.isIdentifiedToGenus(v[1])) continue;
            if (view != null && view.contains(e.getKey())) continue;
            out.add(v[0], v[1], e.getKey(), v[2], v[3], v[4], specimens.count(e.getKey()));
        }
        return out;
    }

    /**
     * Whether a genus row is shown in a view (Brian Fisher, 2026-11-02). All specimen names and Fossil: every row of the
     * view's SQL. Valid and Curated: a row with species in the view; else a valid genus known here from more than
     * specimens identified to genus: a list entry that is not from specimens (curator, literature, AntCat), or a name of
     * the genus on the list or collected here that is valid, a morphospecies or unrecognized (evidence). So Acropyga in
     * Mozambique, known from morphospecies, is in Valid with no species and its Not curated number; a genus known only from
     * "(indet)" specimens is only in All specimen names; a morphogenus is in Curated only with a curated morphospecies.
     */
    public static boolean keepGenus(String choice, String status, String sourceKind, int speciesInView, int evidence) {
        return keepGenus(choice, status, sourceKind, speciesInView, evidence, 0);
    }

    /**
     * The same, with the genus's fossil names on the place's list (the view Fossil). A genus known in the place only from
     * fossils (no names in the view, no other evidence, fossil names there) is shown in the view Fossil only (Brian
     * Fisher, 2026-11-05: Ukraine's Oecophylla, Pristomyrmex, Stigmatomma and Vollenhovia, Rovno amber, showed in Curated
     * with no species).
     */
    public static boolean keepGenus(String choice, String status, String sourceKind, int speciesInView, int evidence, int fossilNames) {
        // evidence: living names only; fossilNames: the fossil names of All specimen names, on the list or collected here
        // (2026-11-06: Palearctic Acropyga, known there only from Baltic amber specimens, stayed in Curated: the Fossil
        // view adds no specimen names, and the evidence counted the fossil names)
        if (!StatusSet.LIST_FOSSIL.equals(choice) && speciesInView <= 0 && evidence <= 0 && fossilNames > 0) return false;
        if (!(StatusSet.LIST_VALID.equals(choice) || StatusSet.LIST_VETTED.equals(choice))) return true;
        if (speciesInView > 0) return true;
        if (!Status.VALID.equals(status)) return false;
        return !SOURCE_SPECIMEN.equals(sourceKind) || evidence > 0;
    }

    /**
     * The source icons of a row (rule of 2026-11-02): specimen, curated, literature and AntCat. Literature is the
     * literature entries of the list (source literature); a row from the AntCat import (source worldants, the AntCat type
     * localities) has its own label, "AntCat" (Brian Fisher, 2026-11-02: literature means Bolton's catalogue only).
     */
    public static final String SOURCE_SPECIMEN = "specimen";
    public static final String SOURCE_CURATED = "curated";
    public static final String SOURCE_LITERATURE = "literature";
    public static final String SOURCE_ANTCAT = "antcat";

    /**
     * The source of a row as one of the three icons: specimen when the name has a specimen collected here (not
     * red-flagged; "specimens trump literature", even when its list entry is from the literature), else by the list
     * entry's source (Source.getSourceCanonical): specimen; curator -> curated; literature -> literature; the AntCat
     * import (worldants, antcat) -> antcat. A row with no source (museum lists, rows added from specimens): specimen.
     */
    public static String sourceKind(String rowSource, boolean hasPlaceSpecimen) {
        if (hasPlaceSpecimen) return SOURCE_SPECIMEN;
        String c = Source.getSourceCanonical(rowSource);
        if (Source.CURATOR.equals(c)) return SOURCE_CURATED;
        if (Source.LITERATURE.equals(c)) return SOURCE_LITERATURE;
        if (Source.ANTCAT.equals(c)) return SOURCE_ANTCAT;
        return SOURCE_SPECIMEN;
    }

    /** The word of a source icon (legend, screen readers): "Specimen", "Curated", "Literature", "AntCat". */
    public static String sourceWord(String kind) {
        if (SOURCE_CURATED.equals(kind)) return "Curated";
        if (SOURCE_LITERATURE.equals(kind)) return "Literature";
        if (SOURCE_ANTCAT.equals(kind)) return "AntCat";
        return "Specimen";
    }

    /** The hover text of a source icon: the word, or "From the AntCat import" for AntCat. */
    public static String sourceTitle(String kind) {
        return SOURCE_ANTCAT.equals(kind) ? "From the AntCat import" : sourceWord(kind);
    }

    /**
     * The icon of a source (an inline mark, styled by .src-icon in antweb.css), its hover text as title and its word
     * for screen readers. AntCat is shown as the word itself (a small label), not a symbol.
     */
    public static String sourceIconHtml(String kind) {
        String word = sourceWord(kind);
        String glyph = SOURCE_CURATED.equals(kind) ? "&#10003;" : SOURCE_LITERATURE.equals(kind) ? "&#128214;"
            : SOURCE_ANTCAT.equals(kind) ? "AntCat" : "&#9673;";
        return "<span class=\"src-icon src-" + kind + "\" data-source=\"" + kind + "\" title=\"" + sourceTitle(kind) + "\" role=\"img\" aria-label=\""
            + word + "\">" + glyph + "</span>";
    }

    // ------------------------------------------------------------------------------------------------- genus rows

    /** The numbers of a view's genus rows in a place (genus lists, the genus rows of a subfamily's browse page). */
    public static final class GenusRows {
        public final String choice;
        final Map<String, Integer> speciesInView;
        final Map<String, Integer> evidence;
        /** The genera (OtherNames.key) with a specimen collected here, not red-flagged (the specimen source icon). */
        final Set<String> generaWithSpecimens = new HashSet<>();
        /** The stored Not curated numbers by genus (home.PlaceGenusCurationDb), or null (not counted, or no column). */
        Map<String, org.calacademy.antweb.home.PlaceGenusCurationDb.Row> curation;
        /** Whether the place has the Not curated column (countries, adm1s, museums, bioregions). */
        boolean placeHasCuration;
        /** The genus's fossil names on the place's list (the view Fossil), by genus; null when not read (keepGenus). */
        Map<String, Integer> fossilByGenus;

        /** The fossil names by genus (loadGenusRows, loadGenusRowsToKeep; also for tests). */
        public GenusRows withFossil(Map<String, Integer> fossilNames) {
            this.fossilByGenus = fossilNames;
            return this;
        }

        /** All specimen names (D-725): the valid species and morphospecies by genus; null in other lists. */
        Map<String, Integer> identified;

        /** The species of a museum's genera, whatever a curator did (loadGenusRows; also for tests). */
        public GenusRows withIdentified(Map<String, Integer> speciesByGenus) {
            this.identified = speciesByGenus;
            return this;
        }

        /**
         * A genus recorded here without one species-level identification: the line "Genera without species-level
         * identifications" of a museum's page and the list it opens, and the same part of the genus list's header in All
         * specimen names of every place and project (Brian Fisher, 27 Dec 2026, D-725, D-728). False in the other views.
         */
        public boolean noSpeciesIdentified(Taxon genusRow) {
            if (identified == null || genusRow == null) return false;
            return org.calacademy.antweb.home.PlaceTotals.isCountedGenus(genusRow.getStatus(), genusRow.getTaxonName(), genusRow.getGenus())
                && !identified.containsKey(PlaceTaxonNotes.OtherNames.key(genusRow.getSubfamily(), genusRow.getGenus()));
        }

        /** The species in the view with an image of the ant, by genus (the Images cell); null when not read. */
        Map<String, Integer> imaged;

        public GenusRows(String choice, Map<String, Integer> speciesInView, Map<String, Integer> evidence) {
            this.choice = choice;
            this.speciesInView = speciesInView == null ? new HashMap<>() : speciesInView;
            this.evidence = evidence == null ? new HashMap<>() : evidence;
        }

        /** Specimens collected here identified only to subfamily, by placeholder genus ("(dorylinae)"): the "(indet)" name's. */
        final Map<String, Integer> subfamilyOnlySpecimens = new HashMap<>();

        /** The specimens collected or held here by genus, and the genera with one under another name than "(indet)". */
        final Map<String, Integer> specimensByGenus = new HashMap<>();
        final Set<String> generaBeyondIndet = new HashSet<>();

        /**
         * The Species cell of a museum's genus without a species-level identification: "5 Specimens", linked to them (all
         * "(indet)": their list; else the genus page), so a specialist gets to the specimens in one click (Brian Fisher,
         * 27 Dec 2026, D-727). Null for any other row.
         */
        public String noSpeciesCellHtml(Taxon child, Overview overview) {
            if (overview == null || !noSpeciesIdentified(child)) return null;
            String key = PlaceTaxonNotes.OtherNames.key(child.getSubfamily(), child.getGenus());
            Integer n = specimensByGenus.get(key);
            String url = n == null || generaBeyondIndet.contains(key) ? "/browse.do?" + child.getBrowserParams() + "&statusSet=" + StatusSet.LIST_ALL
                : subfamilyOnlyUrl(child.getSubfamily(), child.getGenus(), overview.getParams());
            return "<a class='no-species-identified' title='No specimen here has a species-level identification: see the specimens' href='"
                + org.calacademy.antweb.util.Html.escAttr(org.calacademy.antweb.util.AntwebProps.getDomainApp() + url) + "'>"
                + (n == null || n <= 0 ? "Specimens" : "<span class='numbers'>" + Formatter.commaFormat(n) + "</span> " + (n == 1 ? "Specimen" : "Specimens")) + "</a>";
        }

        /** Whether the specimens here were read (a museum's are stored by the daily update). */
        public boolean knowsSpecimens() {
            return !specimensByGenus.isEmpty();
        }

        /** The specimen records here of these genera. */
        public int specimensOf(java.util.Collection<Taxon> genera) {
            int n = 0;
            for (Taxon t : genera) n += specimensByGenus.getOrDefault(PlaceTaxonNotes.OtherNames.key(t.getSubfamily(), t.getGenus()), 0);
            return n;
        }

        /** Marks the genera of the place's specimens (loadGenusRows; also for tests). */
        public GenusRows withSpecimens(PlaceSpecimens specimens) {
            if (specimens != null) for (Map.Entry<String, String[]> e : specimens.names.entrySet()) {
                String[] v = e.getValue();
                String genusKey = PlaceTaxonNotes.OtherNames.key(v[0], v[1]);
                generaWithSpecimens.add(genusKey);
                specimensByGenus.merge(genusKey, specimens.count(e.getKey()), Integer::sum);
                if (!e.getKey().toLowerCase(Locale.ROOT).endsWith(" " + org.calacademy.antweb.upload.UploadUtil.INDET_EPITHET)) generaBeyondIndet.add(genusKey);
                // by the name, "dorylinae(dorylinae) (indet)": its genus row is "dorylinae(dorylinae)" (not by the taxon
                // table's genus and species columns, which the staging check of 2026-11-04 showed do not match)
                String genusRow = placeholderIndetGenusRow(e.getKey());
                if (genusRow != null) subfamilyOnlySpecimens.merge(genusRow, specimens.count(e.getKey()), Integer::sum);
            }
            return this;
        }

        /** A genus row standing for a subfamily ("(dorylinae)", "(formicidae)"): specimens identified only to subfamily. */
        public static boolean isPlaceholderGenus(String genus) {
            return genus != null && genus.startsWith("(");
        }

        /**
         * The specimens collected here filed under a placeholder genus's "(indet)" name (Brian Fisher, 2026-11-04: the genus
         * list's "(dorylinae)" row shows "N Specimens" in its Species column, linked to them, as "Adetomyrma (indet)" on the
         * species list). 0 for any other genus, or when the place's specimens were not read (regions, subregions).
         */
        public int subfamilyOnlySpecimens(String genusTaxonName) {
            Integer n = genusTaxonName == null ? null : subfamilyOnlySpecimens.get(genusTaxonName.toLowerCase(Locale.ROOT));
            return n == null ? 0 : n;
        }

        /**
         * The Species cell of a placeholder genus row: "N Specimens" linked to them (hover "Specimens identified only to
         * subfamily in <place>"); null when the row is not a placeholder or has none counted here.
         */
        public String subfamilyOnlyCellHtml(Taxon child, Overview overview) {
            if (child == null || overview == null || !isPlaceholderGenus(child.getGenus())) return null;
            int n = subfamilyOnlySpecimens(child.getTaxonName());
            if (n <= 0) return null;
            return "<a class='subfamily-only' title='" + org.calacademy.antweb.util.Html.escAttr("Specimens identified only to subfamily in " + overview.getName())
                + "' href='" + org.calacademy.antweb.util.Html.escAttr(org.calacademy.antweb.util.AntwebProps.getDomainApp()
                    + subfamilyOnlyUrl(child.getSubfamily(), child.getGenus(), overview.getParams()))
                + "'><span class='numbers'>" + Formatter.commaFormat(n) + "</span> " + (n == 1 ? "Specimen" : "Specimens") + "</a>";
        }

        /** "dorylinae(dorylinae) (indet)" -> "dorylinae(dorylinae)" (lower case); null for any other name. */
        public static String placeholderIndetGenusRow(String taxonName) {
            String suffix = " " + org.calacademy.antweb.upload.UploadUtil.INDET_EPITHET;
            if (taxonName == null || !taxonName.toLowerCase(Locale.ROOT).endsWith(suffix)) return null;
            String genusRow = taxonName.substring(0, taxonName.length() - suffix.length());
            if (genusRow.contains(" ") || !genusRow.endsWith(")") || !genusRow.contains("(")) return null;
            return genusRow.toLowerCase(Locale.ROOT);
        }

        /** The browse page of a placeholder genus's "(indet)" specimens in the place, in All specimen names. */
        public static String subfamilyOnlyUrl(String subfamily, String genus, String placeParams) {
            return "/browse.do?subfamily=" + org.calacademy.antweb.util.Html.url(subfamily) + "&genus=" + org.calacademy.antweb.util.Html.url(genus)
                + "&species=" + org.calacademy.antweb.util.Html.url(org.calacademy.antweb.upload.UploadUtil.INDET_EPITHET) + "&rank=species&" + placeParams
                + "&statusSet=" + StatusSet.LIST_ALL;
        }

        /** The stored Not curated numbers (null: cells empty); placeHasColumn: the place shows the column. */
        public GenusRows withCuration(boolean placeHasColumn, Map<String, org.calacademy.antweb.home.PlaceGenusCurationDb.Row> rows) {
            this.placeHasCuration = placeHasColumn;
            this.curation = rows;
            if (rows != null) for (org.calacademy.antweb.home.PlaceGenusCurationDb.Row r : rows.values()) {
                if (r.specimens > 0) generaWithSpecimens.add(PlaceTaxonNotes.OtherNames.key(r.subfamily, r.genus));
            }
            return this;
        }

        /** The species of the view with an image of the ant, by genus (also for tests). */
        public GenusRows withImaged(Map<String, Integer> imagedByGenus) {
            this.imaged = imagedByGenus;
            return this;
        }

        /** Whether a specimen of the genus was collected here (not red-flagged). */
        public boolean hasSpecimens(String subfamily, String genus) {
            return generaWithSpecimens.contains(PlaceTaxonNotes.OtherNames.key(subfamily, genus));
        }

        /** The genus row's species and subspecies in the view. */
        public int species(String subfamily, String genus) {
            // All specimen names: species only, as its species list's header; "(indet)" is no species (D-725)
            Integer n = (identified != null ? identified : speciesInView).get(PlaceTaxonNotes.OtherNames.key(subfamily, genus));
            return n == null ? 0 : n;
        }

        /**
         * The Not curated column (Brian Fisher, 2026-11-02): in the views Valid and Curated (the same number in both), on
         * countries, adm1s, museums and bioregions; not in All specimen names (those names are all on the list there) or
         * Fossil, not on regions, subregions or projects.
         */
        public boolean showsNotCurated() {
            return placeHasCuration && (StatusSet.LIST_VALID.equals(choice) || StatusSet.LIST_VETTED.equals(choice));
        }

        /** The genus row's stored Not curated numbers, or null (column not shown, not counted, or none). */
        public org.calacademy.antweb.home.PlaceGenusCurationDb.Row notCurated(String subfamily, String genus) {
            if (!showsNotCurated() || curation == null) return null;
            return curation.get(org.calacademy.antweb.home.PlaceGenusCurationDb.key(subfamily, genus));
        }

        /** The genus row's species in the view with an image of the ant, or -1 when not read. */
        public int imaged(String subfamily, String genus) {
            if (imaged == null) return -1;
            Integer n = imaged.get(PlaceTaxonNotes.OtherNames.key(subfamily, genus));
            return n == null ? 0 : n;
        }

        public boolean keep(Taxon genusRow) {
            TaxonSet ts = genusRow.getTaxonSet();
            return keep(genusRow.getSubfamily(), genusRow.getGenus(), genusRow.getStatus(), ts == null ? null : ts.getSource());
        }

        /** The same, from the genus row's subfamily, genus, status and list source (subfamilyRows: no Taxon per row). */
        public boolean keep(String subfamily, String genus, String status, String listSource) {
            String key = PlaceTaxonNotes.OtherNames.key(subfamily, genus);
            Integer ev = evidence.get(key);
            Integer fossil = fossilByGenus == null ? null : fossilByGenus.get(key);
            return keepGenus(choice, status, sourceKind(listSource, false), species(subfamily, genus), ev == null ? 0 : ev,
                fossil == null ? 0 : fossil);
        }

        /** The genus rows the view shows (keep), in their order. */
        public ArrayList<Taxon> filter(List<Taxon> rows) {
            ArrayList<Taxon> out = new ArrayList<>();
            if (rows == null) return out;
            for (Taxon t : rows) if (t != null && keep(t)) out.add(t);
            return out;
        }
    }

    /**
     * The genus rows' numbers of a view in a place (one subfamily when given): the view's names (Species, and their images:
     * the Images cell), for Valid and Curated the names of All specimen names (the evidence of keepGenus), and the stored
     * Not curated numbers. No query per row; the place's specimens come from place_specimen_name (genusListSpecimens).
     */
    public static GenusRows loadGenusRows(Connection connection, Overview overview, String choice, String subfamily) throws SQLException {
        return loadGenusRows(connection, overview, choice, subfamily, genusListSpecimens(connection, overview, subfamily));
    }

    /**
     * The same; specimens: the place's names collected there (genusListSpecimens: stored, or read from the specimen table
     * when not counted yet), or null (regions, subregions, projects, or not counted on museums and bioregions).
     */
    public static GenusRows loadGenusRows(Connection connection, Overview overview, String choice, String subfamily,
            PlaceSpecimens specimens) throws SQLException {
        StatusSet viewSet = StatusSet.listStatusSet(choice);
        ViewNames view = loadViewNames(connection, overview, viewSet, subfamily, null, specimens);
        Map<String, Integer> evidence = null;
        if (StatusSet.LIST_VALID.equals(choice) || StatusSet.LIST_VETTED.equals(choice)) {
            evidence = loadViewNames(connection, overview, StatusSet.listStatusSet(StatusSet.LIST_ALL), subfamily, null, specimens, 0)
                .countByGenus(BEYOND_GENUS_STATUSES);
        }
        GenusRows rows = new GenusRows(choice, view.countByGenus(null), evidence).withSpecimens(specimens)
            .withFossil(fossilNames(connection, overview, choice, subfamily, specimens));
        if (countsWhatIsHeld(overview, choice)) rows.withIdentified(view.countByGenus(java.util.Arrays.asList(Status.VALID, Status.MORPHOTAXON)));
        boolean hasColumn = org.calacademy.antweb.home.PlaceGenusCurationDb.typeAndKey(overview) != null;
        rows.withCuration(hasColumn, hasColumn ? org.calacademy.antweb.home.PlaceGenusCurationDb.read(connection, overview) : null);
        // Images: of the species of the genus in the view, those with an image of the ant anywhere in AntWeb (labels never
        // count; Brian Fisher, 2026-11-02, 18:40). From the imaged names kept in memory (StatisticsDb.antImagedNamesKept,
        // 2026-11-17: asked once per 500 names, it was about 5 of the 7.6 s of the Myrmicinae page).
        java.util.Collection<String> counted = view.taxonNames();
        // All specimen names: the species imaged, of the species, without "(indet)" (D-725, D-728)
        if (countsWhatIsHeld(overview, choice)) counted = view.namesOf(java.util.Arrays.asList(Status.VALID, Status.MORPHOTAXON));
        rows.withImaged(view.countByGenusOf(org.calacademy.antweb.home.StatisticsDb.antImagedNamesKept(connection, counted)));
        return rows;
    }

    /**
     * Whether a list says what is recorded: a place, museum or project in All specimen names, the view a museum's lists
     * open with (Brian Fisher, 27 Dec 2026, D-725; the same words on every kind of page, D-727, D-728). Its headers count genera and subfamilies by the rule (PlaceTotals.countsAsGenus,
     * countsAsSubfamily) and say the other rows apart (home.PlaceNameGroups.HeldTally).
     */
    public static boolean countsWhatIsHeld(Overview overview, String choice) {
        return StatusSet.LIST_ALL.equals(choice) && hasViews(overview) && StatusSet.placeType(overview) != null
            && !StatusSet.hasOwnStatusSets(overview.getName());
    }

    /**
     * The numbers of a view's genus rows that decide which rows the view shows (Species in the view and the evidence of
     * keepGenus), without the Not curated and Images numbers (subfamilyRows: the rows are counted, not shown).
     */
    static GenusRows loadGenusRowsToKeep(Connection connection, Overview overview, String choice, PlaceSpecimens specimens) throws SQLException {
        StatusSet viewSet = StatusSet.listStatusSet(choice);
        ViewNames view = loadViewNames(connection, overview, viewSet, null, null, specimens);
        Map<String, Integer> evidence = null;
        if (StatusSet.LIST_VALID.equals(choice) || StatusSet.LIST_VETTED.equals(choice)) {
            evidence = loadViewNames(connection, overview, StatusSet.listStatusSet(StatusSet.LIST_ALL), null, null, specimens, 0)
                .countByGenus(BEYOND_GENUS_STATUSES);
        }
        return new GenusRows(choice, view.countByGenus(null), evidence).withFossil(fossilNames(connection, overview, choice, null, specimens));
    }

    /**
     * The place's fossil names by genus, for the other views' keepGenus; null in the view Fossil: the fossil names of All
     * specimen names, on the list or collected here (2026-11-06: the view Fossil adds no names from specimens, so a genus
     * known only from fossil specimens, Palearctic Acropyga, counted none).
     */
    static Map<String, Integer> fossilNames(Connection connection, Overview overview, String choice, String subfamily,
            PlaceSpecimens specimens) throws SQLException {
        if (StatusSet.LIST_FOSSIL.equals(choice)) return null;
        return loadViewNames(connection, overview, StatusSet.listStatusSet(StatusSet.LIST_ALL), subfamily, null, specimens, 1)
            .countByGenus(null);
    }

    // ------------------------------------------------------------------------------------------------- subfamily rows

    /**
     * The Genera of a view's subfamily rows in a place (B77; Brian Fisher, 2026-11-03: "browse header counts the view's
     * rows"). Since 2026-11-02 the browse page of a subfamily in a place lists and counts the genus rows of the chosen view
     * (Subfamily.setChildren with the view's criteria, then GenusRows.filter); the subfamily's row on the place's list
     * showed the stored genus_count of the nightly count instead (production: Palearctic Ponerinae 14, its browse page in
     * the default view Curated 15, with the curated morphogenus Ponerine_genus2). Now the row shows the genus rows its
     * browse page shows in the same view, linked to that page in that view, as a genus row's Species (GenusRows).
     */
    public static final class SubfamilyRows {
        public final String choice;
        /** subfamily (lower case) -> the genus rows of the view under it. */
        final Map<String, Integer> genera;

        public SubfamilyRows(String choice, Map<String, Integer> genera) {
            this.choice = choice;
            this.genera = genera == null ? new HashMap<>() : genera;
        }

        /** The subfamily row's genera in the view (0 when none). */
        public int genera(String subfamily) {
            Integer n = subfamily == null ? null : genera.get(subfamily.toLowerCase(Locale.ROOT));
            return n == null ? 0 : n;
        }
    }

    /**
     * The query of the genus rows of a view in a place, as the subfamily's browse page selects them (Subfamily.setChildren:
     * the list's genus rows, the view's criteria, a genus value), every subfamily at once: subfamily, genus, status and the
     * list row's source (null on museum lists, which have none).
     */
    public static String subfamilyGenusRowsSql(Overview overview, String listTable, StatusSet viewSet) {
        String source = "museum_taxon".equals(listTable) ? "null" : listTable + ".source";
        return "select taxon.subfamily, taxon.genus, taxon.status, " + source + " source"
            + TaxaPage.listWhere(overview, Rank.GENUS, true, viewSet) + " and taxon.genus != ''";
    }

    /**
     * The Genera of the subfamily rows of a place's list in a view: two or three queries per page (the view's names, the
     * evidence for Valid and Curated, the genus rows), none per row. Null for an overview without the views or that is not
     * a place (the rows keep their stored numbers).
     */
    public static SubfamilyRows loadSubfamilyRows(Connection connection, Overview overview, String choice) throws SQLException {
        if (!hasViews(overview) || choice == null) return null;
        String[] tk = org.calacademy.antweb.home.GenusOnly.typeAndKey(overview);
        if (tk == null) return null;
        StatusSet viewSet = StatusSet.listStatusSet(choice);
        // which genus rows the browse page keeps (BrowseAction: GenusRows.filter, in Valid and Curated only)
        GenusRows keep = loadGenusRowsToKeep(connection, overview, choice, genusListSpecimens(connection, overview, null));
        Map<String, Integer> genera = new HashMap<>();
        try (PreparedStatement stmt = connection.prepareStatement(subfamilyGenusRowsSql(overview, PlaceTotals.listTable(tk[0]), viewSet));
             ResultSet r = stmt.executeQuery()) {
            java.util.Set<String> seen = new HashSet<>();   // a genus once (the browse page selects distinct genera)
            while (r.next()) {
                String sf = r.getString(1);
                String g = r.getString(2);
                if (sf == null || g == null || !seen.add(PlaceTaxonNotes.OtherNames.key(sf, g))) continue;
                // All specimen names of every place, museum and project: genera only, as the genus list's header (D-725, D-728)
                if (countsWhatIsHeld(overview, choice) && !PlaceTotals.isCountedGenus(r.getString(3), g, g)) continue;
                if (keep.keep(sf, g, r.getString(3), r.getString(4))) genera.merge(sf.toLowerCase(Locale.ROOT), 1, Integer::sum);
            }
        }
        return new SubfamilyRows(choice, genera);
    }

    /**
     * The specimens of one genus collected here under names not in the view (the genus page's line, rule of
     * 2026-10-30, kept 2026-11-02), or null: in Valid and Curated only (in All specimen names those names are on the list).
     */
    public static PlaceTaxonNotes.OtherNames.Genus genusOtherNames(Connection connection, Overview overview, String choice,
            String subfamily, String genus) throws SQLException {
        if (!(StatusSet.LIST_VALID.equals(choice) || StatusSet.LIST_VETTED.equals(choice))) return null;
        PlaceSpecimens specimens = loadPlaceSpecimens(connection, overview, subfamily, genus);
        if (specimens == null) return null;
        ViewNames view = loadViewNames(connection, overview, StatusSet.listStatusSet(choice), subfamily, genus, specimens);
        return otherNames(specimens, view).genus(subfamily, genus);
    }

    /** The names (subset of names) with a specimen collected here; empty when the place selects none. */
    public static Set<String> withPlaceSpecimens(PlaceSpecimens specimens, java.util.Collection<String> names) {
        Set<String> out = new HashSet<>();
        if (specimens == null || names == null) return out;
        for (String n : names) if (specimens.has(n)) out.add(n);
        return out;
    }
}
