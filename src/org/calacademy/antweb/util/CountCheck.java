package org.calacademy.antweb.util;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Count check (2026-10, Brian Fisher: "a test that would validate the counts based on real specimen
 * data to make sure these counts are true"). Read-only.
 *
 * The numbers on taxon lists are stored, not counted when a page is shown: the nightly run (sets 2
 * and 3, from about 05:00 to 08:00 Pacific) writes them into geolocale_taxon, proj_taxon,
 * museum_taxon and bioregion_taxon, and the "Global" column comes from the allantwebants project
 * (proj_taxon). This check counts again, straight from the specimen and taxon tables, for a few
 * places, and lists every number that differs, with both values:
 *
 *   specimens  species and subspecies rows: specimen_count = specimens filed under that name in the
 *              place (geolocale: specimen.country, island_country, or for an adm1 its country and adm1
 *              (B26, fixed 2026-11-09); museum: specimen.museum;
 *              bioregion: specimen.bioregion; project: all specimens), of a countable status
 *              (valid, unrecognized, morphotaxon, indetermined, unidentifiable; projects: any status).
 *   species    genus rows: species_count = species and subspecies rows of that genus in the same list
 *              that count as species: status valid or morphotaxon (2026-10-28, PlaceTotals.SPECIES_STATUSES;
 *              before: the five counted statuses, projects any), identified to genus.
 *   genera     subfamily rows: genus_count = genus rows of that subfamily in the same list (same statuses) that count
 *              as a genus: valid genera and morphogenera, no placeholders (2026-10-30, PlaceTotals.countsAsGenus).
 *   global     species rows of the places checked: the allantwebants specimen_count ("Global" column) =
 *              all specimens filed under that name.
 *   place images  (2026-10-20) the place's own numbers: Images (all files, labels too), images of each
 *              view (shot type) and Imaged specimens (specimens with an image that is not a label), as
 *              stored by PlaceImageCountDb (place_image_count and the image_count / imaged_specimen_count of
 *              the place table), against a recount from the image table of the place's specimens (the
 *              specimens of the "specimens" check above: geolocale and project by their list, geolocale
 *              of a countable status; museum and bioregion since 2026-10-28 the specimens of their list rows, of a
 *              countable status, a synonym's under the valid name, PlaceImageCountDb.listSource). Also: Images is never
 *              smaller than Imaged specimens (a difference there is always "real").
 *   place specimens  (2026-10-20) geolocales: the place's own Specimens number (geolocale.specimen_count)
 *              against a recount of the specimens of its species and subspecies rows.
 *
 *   images     (2026-10-21) species and subspecies rows: the list's Images column = the images (labels included) of
 *              the specimens of that name in the place, as nightly set 4 counts them.
 *   place specimens of projects (2026-10-21): project.specimen_count = all specimens of its species and subspecies.
 *
 * Since 2026-10-21 run() also checks every place with CountInvariants (numbers that must agree, all places at once)
 * and recounts a rotating sample of places (CountCheckAction.rotatingSample) until a time limit, so every place is
 * recounted within a cycle. docs/numbers.md lists every number on the site and its check.
 *
 * Regions and subregions (Place.region, 2026-10-20): their specimens are those counted on the pages of
 * their countries (Geolocale.regionSpecimensSql: collected in one of its countries, of a countable status,
 * identified to a name on that country's list), with the name also on the region's list. Until a nightly
 * run has counted them by this rule (compute.log line with GeolocaleDb.REGION_RULE_LOG), their
 * differences are pending.
 *
 * These are the rules of the nightly count crawls (CountDb and the Countable queries of Geolocale,
 * Project, Museum and Bioregion), written again here, so a stored number that is stale or was never
 * updated shows up.
 *
 * Expected differences: counts are only recomputed by the nightly run, which starts at 05:00
 * Pacific and has written them by 08:15 (the end of the last completed run is read from compute.log;
 * without one, the last 08:15 is assumed and the page and the e2e test say so) (the AntCat import, the TaxonWorks upload and the name
 * update come before the counts, so their changes are counted). A difference is "pending" (expected
 * to disappear after the next nightly run) when, after the end of the last nightly run (08:15): a
 * specimen of that name was uploaded, or specimens were moved to or from that name (name update by
 * hand), or the list row was added, or (for a stored number higher than the recount, or a species or
 * genus count, or a number of the place itself) an upload, rename or image touched that place
 * (ChangedPlaces: its specimens, or the names of its list for projects; Brian Fisher, 2026-11-03, audit of
 * 2026-11-02: until then any specimen upload anywhere made every difference of every place pending). The
 * Global column (allantwebants, every specimen in AntWeb) is touched by any upload. Every
 * other difference is "real". Between 05:00 and 08:15 the nightly run is still writing the numbers:
 * the check says so and the e2e test skips.
 */
public class CountCheck {

    public static final String GEOLOCALE = "geolocale";
    public static final String PROJECT = "project";
    public static final String MUSEUM = "museum";
    public static final String BIOREGION = "bioregion";

    /** Countable specimen statuses (StatusSet.getCountables) and list statuses (StatusSet ALL). */
    public static final String COUNTABLE = "('valid', 'unrecognized', 'morphotaxon', 'indetermined', 'unidentifiable')";

    /** specimenColumn of a region or subregion: the specimens of its countries. */
    public static final String COUNTRIES = "*countries";

    public static final class Place {
        public final String type;
        public final String key;          // geolocale id, project name, museum code, bioregion name
        public final String label;
        public final String specimenColumn;   // specimen column that places a specimen here; null = all specimens
        public final String specimenValue;
        /** An adm1's country (its parent): an adm1 takes the specimens of its country and name (B26, fixed 2026-11-09). */
        public final String specimenCountry;

        public Place(String type, String key, String label, String specimenColumn, String specimenValue) {
            this(type, key, label, specimenColumn, specimenValue, null);
        }

        public Place(String type, String key, String label, String specimenColumn, String specimenValue, String specimenCountry) {
            this.type = type;
            this.key = key;
            this.label = label;
            this.specimenColumn = specimenColumn;
            this.specimenValue = specimenValue;
            this.specimenCountry = specimenCountry;
        }

        /** An adm1 (geolocale id key): the specimens with its country and name (index country_adm1_idx). */
        public static Place adm1(String geolocaleId, String label, String country, String name) {
            return new Place(GEOLOCALE, geolocaleId, label, "adm1", name, country);
        }

        boolean isAdm1() { return "adm1".equals(specimenColumn); }

        /**
         * The condition (specimen alias s, bound parameters, bindPlace) that places a specimen here, or "" (all specimens;
         * regions: their own join): " and s.museum = ?", an adm1 " and s.country = ? and s.adm1 = ?".
         */
        String placeCondition() {
            if (column() == null) return "";
            return isAdm1() ? org.calacademy.antweb.geolocale.Geolocale.ADM1_CONDITION : " and s." + column() + " = ?";
        }

        /** Binds placeCondition's parameters from index i; returns the next index. */
        int bindPlace(PreparedStatement stmt, int i) throws SQLException {
            if (column() == null) return i;
            if (isAdm1()) stmt.setString(i++, specimenCountry);
            stmt.setString(i++, specimenValue);
            return i;
        }

        /** A region or subregion (geolocale id key): its specimens are those of its countries. */
        public static Place region(String geolocaleId, String label) {
            return new Place(GEOLOCALE, geolocaleId, label, COUNTRIES, null);
        }

        boolean isFromCountries() { return COUNTRIES.equals(specimenColumn); }

        /** The specimen column that places a specimen here, or null (all specimens; regions: their own rule). */
        String column() { return isFromCountries() ? null : specimenColumn; }

        String table() {
            switch (type) {
                case GEOLOCALE: return "geolocale_taxon";
                case PROJECT: return "proj_taxon";
                case MUSEUM: return "museum_taxon";
                default: return "bioregion_taxon";
            }
        }

        String keyColumn() {
            switch (type) {
                case GEOLOCALE: return "geolocale_id";
                case PROJECT: return "project_name";
                case MUSEUM: return "code";
                default: return "bioregion_name";
            }
        }

        /**
         * Whether the specimens of a row count by status (COUNTABLE): geolocales, museums and bioregions. Projects count
         * every specimen of the name, the Global column (allantwebants) included (docs/numbers.md #43, inv:global.specimens).
         */
        boolean statusFiltered() {
            return !PROJECT.equals(type);
        }

        /** The status condition (alias taxon) of the child rows of a list row, as CountInvariants.childStatus. */
        String childStatusCondition() {
            return CountInvariants.childStatus(type, key).replace(" t.status", " taxon.status");
        }

        void setKey(PreparedStatement stmt, int i) throws SQLException {
            if (GEOLOCALE.equals(type)) stmt.setInt(i, Integer.parseInt(key));
            else stmt.setString(i, key);
        }

        public String toString() { return type + " " + label; }

        @Override
        public boolean equals(Object o) {
            return o instanceof Place && type.equals(((Place) o).type) && key.equals(((Place) o).key);
        }

        @Override
        public int hashCode() { return type.hashCode() * 31 + key.hashCode(); }
    }

    public static final class Mismatch {
        public final Place place;
        public final String check;      // specimens, species, genera, global
        public final String taxonName;
        public final int stored;
        public final int recount;
        public final String pendingReason;   // null = real

        Mismatch(Place place, String check, String taxonName, int stored, int recount, String pendingReason) {
            this.place = place;
            this.check = check;
            this.taxonName = taxonName;
            this.stored = stored;
            this.recount = recount;
            this.pendingReason = pendingReason;
        }

        public boolean isReal() { return pendingReason == null; }

        public String toString() {
            return place.label + " " + check + " " + taxonName + " stored:" + stored + " recount:" + recount
                + (pendingReason == null ? "" : " (pending: " + pendingReason + ")");
        }
    }

    public static final class Result {
        /** End of the last nightly count run: changes after it are not counted yet. */
        public Timestamp countedUntil;
        /** End of the last completed nightly run found in compute.log, or null when none was found. */
        public Timestamp lastRunEnd;
        public boolean inNightlyWindow;
        public boolean uploadSinceNightly;
        public final List<Place> places = new ArrayList<>();
        public final Map<Place, Integer> rowsChecked = new HashMap<>();
        public final List<Mismatch> mismatches = new ArrayList<>();
        public final List<String> notes = new ArrayList<>();
        /** Images were added after the last nightly run (image.upload_date). */
        public boolean imagesSinceNightly;
        /** place_image_count exists and has rows. */
        public boolean placeImagesComputed;
        /** A nightly run has counted regions and subregions by the 2026-10-20 rule (their countries). */
        public boolean regionRuleCounted = true;
        /** A nightly run has counted by the rules of 2026-10-21 (CountInvariants.RULES_LOG). */
        public boolean rulesCounted = true;
        /**
         * The places touched by uploads, renames and images after the last nightly count (Brian Fisher, 2026-11-03): only
         * their numbers are pending for those reasons; null when they could not be read (then any upload makes every
         * difference pending, as before).
         */
        public ChangedPlaces changed;
        /** The invariants over every place (null when not run). */
        public CountInvariants invariants;
        /** The live database's tables and columns against the committed snapshot (SchemaCheck, 2026-10-22; null when not run). */
        public SchemaCheck.Report schema;
        /** The places of today's rotating sample, and how many of them were recounted before the time ran out. */
        public int rotatingPlanned;
        public int rotatingChecked;
        public final List<Place> rotatingSkipped = new ArrayList<>();
        /** Run time of the whole check, and of the recounts of the sample. */
        public long millis;
        public long recountMillis;
        /** Recount of the core places, of the rotating places (part of recountMillis). */
        public long coreMillis;
        public long rotatingMillis;

        /**
         * Differences not listed (more than CountInvariants.LIST_CAP of one check), by check id ("id (pending)" for
         * pending ones), 2026-10-22.
         */
        public final Map<String, Integer> unlisted = new java.util.TreeMap<>();

        public int real() {
            int n = 0;
            for (Mismatch m : mismatches) if (m.isReal()) ++n;
            for (Map.Entry<String, Integer> e : unlisted.entrySet()) if (!e.getKey().endsWith(" (pending)")) n += e.getValue();
            return n;
        }

        /**
         * The real differences of the checks that are not known findings (CountInvariants.KNOWN_FINDINGS): the ones
         * the daily update's alert counts (CountCheckJob.warning). Listed ones by their check, unlisted ones by the
         * check id of their key.
         */
        public int realOutside(java.util.Collection<String> knownChecks) {
            int n = 0;
            for (Mismatch m : mismatches) if (m.isReal() && !knownChecks.contains(m.check)) ++n;
            for (Map.Entry<String, Integer> e : unlisted.entrySet()) {
                if (!e.getKey().endsWith(" (pending)") && !knownChecks.contains(e.getKey())) n += e.getValue();
            }
            return n;
        }

        public int pending() {
            int n = mismatches.size();
            for (Mismatch m : mismatches) if (m.isReal()) --n;
            for (Map.Entry<String, Integer> e : unlisted.entrySet()) if (e.getKey().endsWith(" (pending)")) n += e.getValue();
            return n;
        }
    }

    private final Connection connection;

    /**
     * The curator and artist numbers as curators.do, curator.do and artists.do show them (LoginMgr, ArtistMgr), for
     * the invariants (NumberChecks); null: not checked.
     */
    public java.util.Map<Integer, int[]> curatorNumbers;
    public java.util.Map<Integer, int[]> artistNumbers;
    public java.sql.Timestamp curatorsRead;

    public CountCheck(Connection connection) {
        this.connection = connection;
    }

    /**
     * End of the last nightly count run: today 08:15 (database time, Pacific) or, before 08:15,
     * yesterday 08:15; and whether the nightly run is going on now (05:00 to 08:15).
     */
    static final String LAST_NIGHTLY_SQL = "select if(time(now()) >= '08:15:00', timestamp(curdate(), '08:15:00'),"
        + " timestamp(curdate() - interval 1 day, '08:15:00')), time(now()) >= '05:00:00' and time(now()) < '08:15:00'";

    /** Did the nightly run that started today at 05:00 end (compute.log's last "End run" is at or after it)? */
    public static boolean nightlyEndedToday(Timestamp lastRunEnd, java.time.LocalDateTime now) {
        return lastRunEnd != null && !lastRunEnd.toLocalDateTime().isBefore(now.toLocalDate().atTime(5, 0));
    }

    public Result run(List<Place> places) throws SQLException {
        return run(places, null);
    }

    /**
     * lastRunEnd: end of the last completed nightly run (compute.log, lastCompletedRun()); the counts
     * are from that run. Without it, the last 08:15 is assumed, and the result says so (lastRunEnd null).
     */
    public Result run(List<Place> places, Timestamp lastRunEnd) throws SQLException {
        return run(places, lastRunEnd, true);
    }

    /** regionRuleCounted: regionRuleCounted(compute.log lines); false makes region and subregion differences pending. */
    public Result run(List<Place> places, Timestamp lastRunEnd, boolean regionRuleCounted) throws SQLException {
        return run(places, new ArrayList<>(), 0, lastRunEnd, regionRuleCounted, true, false, null);
    }

    /**
     * The whole check (2026-10-21): the invariants over every place (CountInvariants, when invariants is true),
     * the recount of the core places (always) and of the rotating places (until the whole check has run for
     * secondsForRotating seconds; the rest are listed as not checked this time, so the request stays short).
     * statsPageValidSpecies: statsPage's first number (TaxonMgr) or null.
     */
    public Result run(List<Place> places, List<Place> rotating, int secondsForRotating, Timestamp lastRunEnd, boolean regionRuleCounted,
                      boolean rulesCounted, boolean invariants, Integer statsPageValidSpecies) throws SQLException {
        long start = System.currentTimeMillis();
        Result result = new Result();
        result.regionRuleCounted = regionRuleCounted;
        result.rulesCounted = rulesCounted;
        try (Statement stmt = connection.createStatement(); ResultSet r = stmt.executeQuery(LAST_NIGHTLY_SQL)) {
            r.next();
            result.countedUntil = r.getTimestamp(1);
            result.inNightlyWindow = r.getBoolean(2);
        }
        result.lastRunEnd = lastRunEnd;
        // Between 05:00 and 08:15 the nightly may still be running; once compute.log shows today's run ended, it is not
        // (2026-10-26: the nightly's own check at 06:10 said "rebuilding the counts now").
        if (result.inNightlyWindow && nightlyEndedToday(lastRunEnd, java.time.LocalDateTime.now())) result.inNightlyWindow = false;
        // A run still writing after 08:15 (compute.log: begun, not ended): its numbers are half written, as in the window.
        if (nightlyInProgress) result.inNightlyWindow = true;
        if (lastRunEnd != null && !result.inNightlyWindow) result.countedUntil = lastRunEnd;
        Set<String> changedNames = changedNamesSince(result);
        imagesSince(result);
        // 2026-11-03 (audit of 2026-11-02): an upload, rename or image makes the numbers of the places it touched pending,
        // not those of every place (ChangedPlaces)
        try {
            result.changed = ChangedPlaces.load(connection, result.countedUntil, result.uploadSinceNightly, result.imagesSinceNightly);
        } catch (SQLException | RuntimeException e) {
            result.changed = null;
            result.notes.add("The places touched by today's uploads could not be read (" + Html.esc(String.valueOf(e)) + "): any upload makes every difference pending.");
        }

        if (invariants) {
            result.invariants = new CountInvariants(connection, result, changedNames, rulesCounted);
            result.invariants.statsPageValidSpecies = statsPageValidSpecies;
            result.invariants.curatorNumbers = curatorNumbers;
            result.invariants.curatorsRead = curatorsRead;
            result.invariants.artistNumbers = artistNumbers;
            result.invariants.run();
            // The database structure against the snapshot (read-only, about 1,400 rows of information_schema).
            result.schema = SchemaCheck.run(connection);
        }

        long recountStart = System.currentTimeMillis();
        // With the invariants run, every place's genus and subfamily rows and Global numbers are already checked
        // (list.genus, list.subfamily, global.specimens): the recounts skip them (2026-10-21: core places took 76 s on staging).
        for (Place place : places) recount(place, result, changedNames, !invariants);
        result.coreMillis = System.currentTimeMillis() - recountStart;
        result.rotatingPlanned = rotating.size();
        long rotatingStart = System.currentTimeMillis();
        for (Place place : rotating) {
            if (result.places.contains(place)) continue;
            // the time limit counts the whole check (the invariants and the core places too)
            if (System.currentTimeMillis() - start > secondsForRotating * 1000L) {
                result.rotatingSkipped.add(place);
                continue;
            }
            // With the invariants run, the rotating places skip what they already checked for every place
            // (genus and subfamily rows against their children: list.genus, list.subfamily; Global: global.specimens).
            recount(place, result, changedNames, !invariants);
            ++result.rotatingChecked;
        }
        result.rotatingMillis = System.currentTimeMillis() - rotatingStart;
        result.recountMillis = System.currentTimeMillis() - recountStart;
        result.millis = System.currentTimeMillis() - start;
        return result;
    }

    /** The recounts from the specimen records of one place. */
    void recount(Place place, Result result, Set<String> changedNames, boolean all) throws SQLException {
        result.places.add(place);
        int rows = 0;
        rows += checkSpecimens(place, result, changedNames);
        if (all) {
            rows += checkChildren(place, "genus", "species_count", "('species', 'subspecies')", "species", result, changedNames);
            rows += checkChildren(place, "subfamily", "genus_count", "('genus')", "genera", result, changedNames);
            if (!PROJECT.equals(place.type)) rows += checkGlobal(place, result, changedNames);
        }
        rows += checkPlaceImages(place, result, changedNames);
        // The Subfamilies number also when the place image numbers are not computed yet (checkPlaceImages returns early then).
        if (GEOLOCALE.equals(place.type) || PROJECT.equals(place.type)) rows += checkSubfamilyTotal(place, result, listChangedSince(place, result));
        rows += checkPlaceSpecimens(place, result, changedNames);
        rows += checkRowImages(place, result, changedNames);
        result.rowsChecked.put(place, rows);
    }

    private static final java.util.regex.Pattern LOG_LINE = java.util.regex.Pattern.compile("^(\\d{4}-\\d\\d-\\d\\d \\d\\d:\\d\\d:\\d\\d) (Begin|End) run\\b");

    private static final java.util.regex.Pattern SET3_DONE = java.util.regex.Pattern.compile("^(\\d{4}-\\d\\d-\\d\\d \\d\\d:\\d\\d:\\d\\d)\\s+Set 3 done\\b");

    /**
     * When the counts of the last nightly run in compute.log ("<date time> Begin run" ... "<date time> End run") with no
     * "FAILED" line between its Begin and End were taken; null if there is none. That is its "Set 3 done" line when it has
     * one, else its End: set 4 counts the images and the place list totals after set 3, and since 2026-11-06 the place
     * list totals run about 40 minutes after set 4 (Scheduler.runPlaceListTotals), so an image added in that time was
     * taken as counted and showed as a real difference (staging 2026-11-06, México: place images 9 -> 10). Changes after
     * this time are pending; the lists of sets 2 and 3 and set 1's uploads were counted before it.
     */
    public static Timestamp lastCompletedRun(List<String> lines) {
        Timestamp last = null;
        Timestamp set3 = null;
        boolean inRun = false;
        boolean failed = false;
        for (String line : lines) {
            java.util.regex.Matcher m = LOG_LINE.matcher(line);
            if (m.find()) {
                if ("Begin".equals(m.group(2))) {
                    inRun = true;
                    failed = false;
                    set3 = null;
                } else if (inRun) {
                    if (!failed) last = set3 != null ? set3 : Timestamp.valueOf(m.group(1));
                    inRun = false;
                }
                continue;
            }
            if (!inRun) continue;
            java.util.regex.Matcher s3 = SET3_DONE.matcher(line);
            if (s3.find()) set3 = Timestamp.valueOf(s3.group(1));
            if (line.contains("FAILED") && !line.contains("name update")) failed = true;
        }
        return last;
    }

    /** Set by the callers from compute.log (nightlyInProgress(lines, now)). */
    public boolean nightlyInProgress = false;

    /**
     * Whether a nightly run is still working: compute.log's last "Begin run" has no "End run" and no "Scheduler FAILED"
     * after it, and began less than 12 hours before now (a run stopped by a restart leaves a Begin without an End).
     */
    public static boolean nightlyInProgress(List<String> lines, java.time.LocalDateTime now) {
        java.time.LocalDateTime begun = null;
        for (String line : lines) {
            java.util.regex.Matcher m = LOG_LINE.matcher(line);
            if (m.find()) {
                begun = "Begin".equals(m.group(2)) ? Timestamp.valueOf(m.group(1)).toLocalDateTime() : null;
            } else if (begun != null && line.contains("Scheduler FAILED")) {
                begun = null;
            }
        }
        return begun != null && !begun.isAfter(now) && begun.isAfter(now.minusHours(12));
    }

    /** Whether compute.log has a line written by the region and subregion counts of the 2026-10-20 rule. */
    public static boolean regionRuleCounted(List<String> lines) {
        if (lines.isEmpty()) return true;   // no compute.log (unreadable, emptied, rotated): not a reason to call differences pending
        for (String line : lines) {
            if (line.contains(org.calacademy.antweb.home.GeolocaleDb.REGION_RULE_LOG)) return true;
        }
        return false;
    }

    static final String REGION_RULE_PENDING = "regions and subregions are counted from their countries since 2026-10-20;"
        + " no daily update has done it yet";

    /** Names whose specimens changed since the last nightly start: uploads, and the name update outside the nightly. */
    Set<String> changedNamesSince(Result result) throws SQLException {
        Set<String> names = CountInvariants.keySet();   // names as MySQL compares them (case, trailing spaces)
        if (tableExists("upload")) {
            try (PreparedStatement stmt = connection.prepareStatement("select count(*) from upload where created >= ?")) {
                stmt.setTimestamp(1, result.countedUntil);
                try (ResultSet r = stmt.executeQuery()) {
                    r.next();
                    result.uploadSinceNightly = r.getInt(1) > 0;
                }
            }
            if (result.uploadSinceNightly) {
                try (PreparedStatement stmt = connection.prepareStatement("select distinct taxon_name from specimen"
                        + " where upload_id in (select upload_id from upload where created >= ?)")) {
                    stmt.setTimestamp(1, result.countedUntil);
                    try (ResultSet r = stmt.executeQuery()) {
                        while (r.next()) names.add(r.getString(1));
                    }
                }
            }
        }
        if (tableExists("specimen_name_update")) {
            try (PreparedStatement stmt = connection.prepareStatement("select distinct old_name, new_name from specimen_name_update"
                    + " where mode = 'changed' and run_date >= ?")) {
                stmt.setTimestamp(1, result.countedUntil);
                try (ResultSet r = stmt.executeQuery()) {
                    while (r.next()) {
                        names.add(r.getString(1));
                        names.add(r.getString(2));
                    }
                }
            }
        }
        return names;
    }

    void imagesSince(Result result) throws SQLException {
        result.placeImagesComputed = new org.calacademy.antweb.home.PlaceImageCountDb(connection).isComputed();
        if (!result.placeImagesComputed) {
            result.notes.add("The place image numbers (Images, Imaged specimens) have not been computed yet: they are"
                + " written by set 4 of the daily update (place_image_count). Their check starts after the next daily update.");
        }
        if (tableExists("image")) {
            try (PreparedStatement stmt = connection.prepareStatement("select count(*) from image where upload_date >= ?")) {
                stmt.setTimestamp(1, result.countedUntil);
                try (ResultSet r = stmt.executeQuery()) {
                    r.next();
                    result.imagesSinceNightly = r.getInt(1) > 0;
                }
            }
        }
    }

    /** Regions and subregions: the specimens of their countries, each once (alias rsc, column code); 4 parameters (the id). */
    static String regionSpecimens() {
        return "(select distinct rs.code from (" + org.calacademy.antweb.geolocale.Geolocale.regionSpecimensSql(" and r.id = ?") + ") rs) rsc";
    }

    /**
     * Regions and subregions, the numbers of the PAGE since 2026-12-24 (PlaceSpecimens: the place page equals the
     * search): every specimen of their countries, each once (alias rsc, column code); 4 parameters (the id).
     */
    static String regionPlaceSpecimens() {
        return "(select distinct rs.code from (" + org.calacademy.antweb.geolocale.Geolocale.regionPlaceSpecimensSql(" and r.id = ?", "specimen", "specimen") + ") rs) rsc";
    }

    /** A specimen (alias s) a place page counts: an ant (the family is Formicidae or empty), not red-flagged. Written out here, not taken from PlaceSpecimens: the check recounts by its own statement. */
    static final String PAGE_SPECIMEN = "lower(trim(coalesce(s.family, ''))) in ('', 'formicidae') and (s.flag is null or s.flag != 'red')";

    /**
     * The specimens of a place joined to their images (alias s, i), with the place's own rules;
     * parameters: (regions: 4 times the id), key, column value.
     */
    static String placeImageFrom(Place place) {
        // Geolocales only (checkPlaceImages; the others recount with PlaceImageCountDb.listSource). Since 2026-12-24
        // (Brian Fisher: the place page equals the search): the place's ant specimens that are not red-flagged,
        // whatever their name; until then only those of a name on the place's list, of a counted status.
        return " from specimen s"
            + (place.isFromCountries() ? " join " + regionPlaceSpecimens() + " on rsc.code = s.code" : "")
            + " join image i on i.image_of_id = s.code"
            + " where " + PAGE_SPECIMEN
            + place.placeCondition();
    }

    /** Sets every parameter of the statement to the place key. */
    private static void setEveryParam(Place place, PreparedStatement stmt) throws SQLException {
        int n = stmt.getParameterMetaData().getParameterCount();
        for (int i = 1; i <= n; i++) place.setKey(stmt, i);
    }

    private static int setPlaceImageParams(Place place, PreparedStatement stmt) throws SQLException {
        int i = 1;
        if (place.isFromCountries()) for (int n = 0; n < 4; n++) place.setKey(stmt, i++);
        i = place.bindPlace(stmt, i);
        return i;
    }

    static String placeTable(String type) {
        switch (type) {
            case GEOLOCALE: return "geolocale";
            case PROJECT: return "project";
            case MUSEUM: return "museum";
            default: return "bioregion";
        }
    }

    static String placeKeyColumn(String type) {
        switch (type) {
            case GEOLOCALE: return "id";
            case PROJECT: return "project_name";
            case MUSEUM: return "code";
            default: return "name";
        }
    }

    /** The place's Images, images per view and Imaged specimens against a recount from the image table. */
    int checkPlaceImages(Place place, Result result, Set<String> changedNames) throws SQLException {
        if (!result.placeImagesComputed) return 0;
        // The list decides which specimens count (geolocales, projects): a row added after the nightly run.
        boolean listChanged = false;
        if (GEOLOCALE.equals(place.type) || PROJECT.equals(place.type)) {
            try (PreparedStatement stmt = connection.prepareStatement("select count(*) from " + place.table()
                    + " where " + place.keyColumn() + " = ? and created >= ?")) {
                place.setKey(stmt, 1);
                stmt.setTimestamp(2, result.countedUntil);
                try (ResultSet r = stmt.executeQuery()) {
                    r.next();
                    listChanged = r.getInt(1) > 0;
                }
            }
        }
        String shot = "lower(trim(coalesce(i.shot_type, '')))";
        Map<String, Integer> recount = new java.util.TreeMap<>();
        // Museums, bioregions and projects (2026-10-28): the specimens of their list rows, synonyms under the valid name,
        // the source nightly set 4 counts (PlaceImageCountDb.listSource); geolocales by their own rules below.
        boolean listSource = !GEOLOCALE.equals(place.type);
        String source = listSource ? " from (" + org.calacademy.antweb.home.PlaceImageCountDb.listSource(place.type, true) + ") x" : null;
        try (PreparedStatement stmt = connection.prepareStatement(listSource
                ? "select x.shot, count(distinct x.id)" + source + " group by 1"
                : "select " + shot + ", count(distinct i.id)" + placeImageFrom(place) + " group by 1")) {
            if (listSource) setEveryParam(place, stmt); else setPlaceImageParams(place, stmt);
            try (ResultSet r = stmt.executeQuery()) {
                while (r.next()) recount.merge(r.getString(1) == null ? "" : r.getString(1), r.getInt(2), Integer::sum);
            }
        }
        int imagedRecount;
        try (PreparedStatement stmt = connection.prepareStatement(listSource
                ? "select count(distinct x.code)" + source + " where x.shot <> 'l'"
                : "select count(distinct s.code)" + placeImageFrom(place) + " and " + shot + " <> 'l'")) {
            if (listSource) setEveryParam(place, stmt); else setPlaceImageParams(place, stmt);
            try (ResultSet r = stmt.executeQuery()) {
                r.next();
                imagedRecount = r.getInt(1);
            }
        }
        int allRecount = 0;
        for (int n : recount.values()) allRecount += n;

        org.calacademy.antweb.home.PlaceImageCountDb.PlaceImages stored = new org.calacademy.antweb.home.PlaceImageCountDb(connection).read(place.type, place.key);
        Map<String, Integer> storedShots = stored == null ? new HashMap<>() : stored.shotImages;
        int storedAll = -1;
        int storedImaged = -1;
        try (PreparedStatement stmt = connection.prepareStatement("select image_count, imaged_specimen_count from "
                + placeTable(place.type) + " where " + placeKeyColumn(place.type) + " = ?")) {
            place.setKey(stmt, 1);
            try (ResultSet r = stmt.executeQuery()) {
                if (r.next()) {
                    storedAll = r.getInt(1);
                    storedImaged = r.getInt(2);
                }
            }
        }
        String pending = !result.rulesCounted ? CountInvariants.RULES_PENDING
            : place.isFromCountries() && !result.regionRuleCounted ? REGION_RULE_PENDING
            : imagesChanged(result, place) != null ? imagesChanged(result, place)
            : specimensChanged(result, place, changedNames) != null ? specimensChanged(result, place, changedNames)
            : listChanged ? "the list got a new row after the last daily update" : null;
        int rows = 0;
        Set<String> shots = new java.util.TreeSet<>(recount.keySet());
        shots.addAll(storedShots.keySet());
        for (String s : shots) {
            ++rows;
            int st = storedShots.getOrDefault(s, 0);
            int c = recount.getOrDefault(s, 0);
            if (st != c) result.mismatches.add(new Mismatch(place, "place images", "view '" + s + "'", st, c, pending));
        }
        if (storedAll >= 0) {
            rows += 3;
            if (storedAll != allRecount) result.mismatches.add(new Mismatch(place, "place images", "Images (all files)", storedAll, allRecount, pending));
            if (storedImaged != imagedRecount) result.mismatches.add(new Mismatch(place, "place images", "Imaged specimens", storedImaged, imagedRecount, pending));
            if (storedAll < storedImaged) {
                result.mismatches.add(new Mismatch(place, "place images", "Images smaller than Imaged specimens", storedAll, storedImaged, null));
            }
        }
        return rows;   // the Subfamilies number: recount() (checkSubfamilyTotal)
    }

    /**
     * Geolocales: the Specimens number of the page (geolocale.specimen_count) against a recount of the
     * specimens of the species and subspecies rows of its list (the specimens of the "specimens" check).
     */
    int checkPlaceSpecimens(Place place, Result result, Set<String> changedNames) throws SQLException {
        if (PROJECT.equals(place.type)) return checkProjectSpecimens(place, result, changedNames);
        if (MUSEUM.equals(place.type) || BIOREGION.equals(place.type)) return checkListPlaceSpecimens(place, result, changedNames);
        if (!GEOLOCALE.equals(place.type) || !columnExists("geolocale", "specimen_count")) return 0;
        int stored;
        try (PreparedStatement stmt = connection.prepareStatement("select specimen_count from geolocale where id = ?")) {
            place.setKey(stmt, 1);
            try (ResultSet r = stmt.executeQuery()) {
                if (!r.next()) return 0;
                stored = r.getInt(1);
            }
        }
        // Since 2026-12-24 (Brian Fisher: the place page equals the search): the place's ant specimens that are not
        // red-flagged, whatever their name. Until then the specimens of the species and subspecies rows of its list.
        String query = "select count(*) from specimen s"
            + (place.isFromCountries() ? " join " + regionPlaceSpecimens() + " on rsc.code = s.code" : "")
            + " where " + PAGE_SPECIMEN
            + place.placeCondition();
        int recount;
        try (PreparedStatement stmt = connection.prepareStatement(query)) {
            int i = 1;
            if (place.isFromCountries()) for (int n = 0; n < 4; n++) place.setKey(stmt, i++);
            place.bindPlace(stmt, i);
            try (ResultSet r = stmt.executeQuery()) {
                r.next();
                recount = r.getInt(1);
            }
        }
        if (stored != recount) {
            boolean listChanged;
            try (PreparedStatement stmt = connection.prepareStatement("select count(*) from geolocale_taxon where geolocale_id = ? and created >= ?")) {
                place.setKey(stmt, 1);
                stmt.setTimestamp(2, result.countedUntil);
                try (ResultSet r = stmt.executeQuery()) {
                    r.next();
                    listChanged = r.getInt(1) > 0;
                }
            }
            String pending = !result.rulesCounted ? CountInvariants.RULES_PENDING
                : place.isFromCountries() && !result.regionRuleCounted ? REGION_RULE_PENDING
                : specimensChanged(result, place, changedNames) != null ? specimensChanged(result, place, changedNames)
                : listChanged ? "the list got a new row after the last daily update" : null;
            result.mismatches.add(new Mismatch(place, "place specimens", "Specimens", stored, recount, pending));
        }
        return 1;
    }

    /**
     * Projects (2026-10-21): the Specimens number of the page (project.specimen_count) against a recount of all
     * specimens (any status, collected anywhere) of the species and subspecies on the project's list.
     */
    int checkProjectSpecimens(Place place, Result result, Set<String> changedNames) throws SQLException {
        if (!columnExists("project", "specimen_count")) return 0;
        int stored;
        try (PreparedStatement stmt = connection.prepareStatement("select specimen_count from project where project_name = ?")) {
            stmt.setString(1, place.key);
            try (ResultSet r = stmt.executeQuery()) {
                if (!r.next()) return 0;
                stored = r.getInt(1);
            }
        }
        int recount;
        // Curated projects (2026-10-22): a synonym's specimens count under the valid name on the list (as the rows).
        boolean synonyms = org.calacademy.antweb.home.PlaceTotals.synonymsToValid(place.type, place.key);
        String query = synonyms
            // not red-flagged since 2026-12-24 (Brian Fisher: "Projects: take out red-flagged specimens, nothing else")
            ? "select coalesce(sum(x.count), 0) from (" + org.calacademy.antweb.home.PlaceTotals.specimensByListNameSql(place.type, "?",
                " and (s.flag is null or s.flag != 'red')") + ") x"
                + " join taxon t on t.taxon_name = x.taxonName and t.taxarank in ('species', 'subspecies') and t.family = 'formicidae'"
            : "select count(*) from specimen s"
                + " join proj_taxon l on l.taxon_name = s.taxon_name and l.project_name = ?"
                + " join taxon t on t.taxon_name = s.taxon_name and t.taxarank in ('species', 'subspecies') and t.family = 'formicidae'"
                + " where (s.flag is null or s.flag != 'red')";
        try (PreparedStatement stmt = connection.prepareStatement(query)) {
            stmt.setString(1, place.key);
            if (synonyms) stmt.setString(2, place.key);
            try (ResultSet r = stmt.executeQuery()) {
                r.next();
                recount = r.getInt(1);
            }
        }
        if (stored != recount) {
            String pending = !result.rulesCounted ? CountInvariants.RULES_PENDING
                : specimensChanged(result, place, changedNames) != null ? specimensChanged(result, place, changedNames)
                : listChangedSince(place, result) ? "the list got a new row after the last daily update" : null;
            result.mismatches.add(new Mismatch(place, "place specimens", "Specimens", stored, recount, pending));
        }
        return 1;
    }

    /**
     * Museums and bioregions (Brian Fisher, 2026-10-28: Specimens = the sum of their list rows, like countries): the
     * Specimens number of the page against a recount of the museum's or bioregion's specimens of a counted status filed
     * under a species or subspecies name of its list, or under a synonym of one (counted under the valid name).
     */
    int checkListPlaceSpecimens(Place place, Result result, Set<String> changedNames) throws SQLException {
        String table = placeTable(place.type);
        if (place.specimenColumn == null || place.specimenValue == null || !columnExists(table, "specimen_count")) return 0;
        int stored;
        try (PreparedStatement stmt = connection.prepareStatement("select specimen_count from " + table + " where " + placeKeyColumn(place.type) + " = ?")) {
            place.setKey(stmt, 1);
            try (ResultSet r = stmt.executeQuery()) {
                if (!r.next()) return 0;
                stored = r.getInt(1);
            }
        }
        // Since 2026-12-24 (Brian Fisher: the place page equals the search): the museum's or bioregion's ant specimens
        // that are not red-flagged, whatever their name; until then those of a counted status under a name of its list.
        String query = "select count(*) from specimen s where " + PAGE_SPECIMEN + " and s." + place.specimenColumn + " = ?";
        int recount;
        try (PreparedStatement stmt = connection.prepareStatement(query)) {
            stmt.setString(1, place.specimenValue);
            try (ResultSet r = stmt.executeQuery()) {
                r.next();
                recount = r.getInt(1);
            }
        }
        if (stored != recount) {
            String pending = !result.rulesCounted ? CountInvariants.RULES_PENDING
                : specimensChanged(result, place, changedNames) != null ? specimensChanged(result, place, changedNames)
                : listChangedSince(place, result) ? "the list got a new row after the last daily update" : null;
            result.mismatches.add(new Mismatch(place, "place specimens", "Specimens", stored, recount, pending));
        }
        return 1;
    }

    private boolean listChangedSince(Place place, Result result) throws SQLException {
        if (!columnExists(place.table(), "created")) return false;
        try (PreparedStatement stmt = connection.prepareStatement("select count(*) from " + place.table()
                + " where " + place.keyColumn() + " = ? and created >= ?")) {
            place.setKey(stmt, 1);
            stmt.setTimestamp(2, result.countedUntil);
            try (ResultSet r = stmt.executeQuery()) {
                r.next();
                return r.getInt(1) > 0;
            }
        }
    }

    /** False until a nightly run has counted the lists' Images as ant images (compute.log line with
     *  StatisticsDb.ANT_IMAGES_RULE_LOG); their differences are then pending. Set by the callers from the log. */
    public boolean antImagesRuleCounted = true;

    public static boolean antImagesRuleCounted(List<String> lines) {
        if (lines.isEmpty()) return true;   // as regionRuleCounted
        for (String line : lines) if (line.contains(org.calacademy.antweb.home.StatisticsDb.ANT_IMAGES_RULE_LOG)) return true;
        return false;
    }

    static final String ANT_IMAGES_PENDING = "the Images column counts ant images only since 2026-10-27 (labels left out);"
        + " no daily update has counted it that way yet";

    /**
     * The Images column of the place's list (2026-10-21), species and subspecies rows: image_count = the images of the
     * ant (labels left out since 2026-10-27, Brian Fisher) of the specimens of that name in the place, as nightly set 4
     * counts them (getTaxonImageCountQuery of Geolocale, Project, Museum, Bioregion): geolocales, museums and bioregions
     * (since 2026-10-28) of a countable status, museums and bioregions their own specimens, projects all specimens of the
     * name; museums, bioregions and curated projects a synonym's under the valid name (2026-10-28).
     */
    int checkRowImages(Place place, Result result, Set<String> changedNames) throws SQLException {
        if (!columnExists(place.table(), "image_count")) return 0;
        Map<String, Integer> recount = CountInvariants.keyMap();   // names as MySQL compares them
        // Museums, bioregions and curated projects (Brian Fisher, 2026-10-28): images follow the Specimens rule, so the
        // images of a specimen filed under a synonym count under the valid name (PlaceTotals.imagesByListNameSql), and
        // museums and bioregions count specimens of a counted status, as countries.
        boolean synonyms = !place.isFromCountries() && org.calacademy.antweb.home.PlaceTotals.synonymsToValid(place.type, place.key);
        boolean statusFiltered = !PROJECT.equals(place.type);
        // The AntWeb-wide list (decision 3, 2026-10-28): a synonym's specimens under the valid name, each specimen once
        // (PlaceTotals.allAntwebImagesSql, the query set 4 runs; it takes the key three times).
        boolean allAntweb = PROJECT.equals(place.type) && org.calacademy.antweb.Project.ALLANTWEBANTS.equals(place.key);
        String query = allAntweb
            ? "select x.taxonName, sum(x.imageSum) from (" + org.calacademy.antweb.home.PlaceTotals.allAntwebImagesSql("?") + ") x group by x.taxonName"
            : synonyms
            ? "select x.taxonName, sum(x.imageSum) from (" + org.calacademy.antweb.home.PlaceTotals.imagesByListNameSql(place.type, "?",
                place.placeCondition() + (statusFiltered ? " and s.status in " + COUNTABLE : ""))
                + ") x group by x.taxonName"
            : "select s.taxon_name, count(i.id) from specimen s"
            + org.calacademy.antweb.home.StatisticsDb.ANT_IMAGES_OF_SPECIMEN
            + (place.isFromCountries() ? " join " + regionSpecimens() + " on rsc.code = s.code" : "")
            + " join " + place.table() + " l on l.taxon_name = s.taxon_name and l." + place.keyColumn() + " = ?"
            + " where 1 = 1"
            + place.placeCondition()
            + (statusFiltered ? " and s.status in " + COUNTABLE : "")
            + " group by s.taxon_name";
        try (PreparedStatement stmt = connection.prepareStatement(query)) {
            int i = 1;
            if (place.isFromCountries()) for (int n = 0; n < 4; n++) place.setKey(stmt, i++);
            place.setKey(stmt, i++);
            if (allAntweb) { place.setKey(stmt, i++); place.setKey(stmt, i++); }
            else if (synonyms) place.setKey(stmt, i++);
            place.bindPlace(stmt, i);
            try (ResultSet r = stmt.executeQuery()) {
                while (r.next()) recount.put(r.getString(1), r.getInt(2));
            }
        }
        int rows = 0;
        try (PreparedStatement stmt = connection.prepareStatement("select l.taxon_name, l.image_count, " + CountInvariants.safeDate("l.created") + " from " + place.table() + " l"
                + " join taxon t on t.taxon_name = l.taxon_name where l." + place.keyColumn() + " = ? and t.taxarank in ('species', 'subspecies')")) {
            place.setKey(stmt, 1);
            try (ResultSet r = stmt.executeQuery()) {
                while (r.next()) {
                    ++rows;
                    String name = r.getString(1);
                    int s = r.getInt(2);
                    int c = recount.getOrDefault(name, 0);
                    if (s == c) continue;
                    String pending = rowPending(r.getTimestamp(3), result);
                    if (pending == null && place.isFromCountries() && !result.regionRuleCounted) pending = REGION_RULE_PENDING;
                    if (pending == null && !antImagesRuleCounted) pending = ANT_IMAGES_PENDING;
                    // red-flagged specimens' images left out since 2026-11-09 (CountInvariants.rulesCounted)
                    if (pending == null && !result.rulesCounted) pending = CountInvariants.RULES_PENDING;
                    if (pending == null) pending = imagesChanged(result, place);
                    if (pending == null && changedNames.contains(name)) pending = "specimens of this name uploaded or renamed after the last daily update";
                    if (pending == null) pending = specimensChanged(result, place, null);
                    result.mismatches.add(new Mismatch(place, "images", name, s, c, pending));
                }
            }
        }
        return rows;
    }

    /** The place's Subfamilies number (2026-10-20: staging's Madagascar page showed 0 with 8 subfamilies on
     *  its list): stored subfamily_count against the subfamily rows on the place's list that are valid subfamilies
     *  (PlaceTotals.countsAsSubfamily, every kind of place, 2026-10-30; B67's every status of curated projects is gone). */
    int checkSubfamilyTotal(Place place, Result result, boolean listChanged) throws SQLException {
        if (!GEOLOCALE.equals(place.type) && !PROJECT.equals(place.type)) return 0;
        if (!columnExists(placeTable(place.type), "subfamily_count")) return 0;
        int stored = -1;
        try (PreparedStatement stmt = connection.prepareStatement("select subfamily_count from "
                + placeTable(place.type) + " where " + placeKeyColumn(place.type) + " = ?")) {
            place.setKey(stmt, 1);
            try (ResultSet r = stmt.executeQuery()) { if (r.next()) stored = r.getInt(1); }
        }
        if (stored < 0) return 0;
        int recount;
        // the rule of the nightly run that writes the number (PlaceTotals.listedCountSql), so the two cannot differ
        try (PreparedStatement stmt = connection.prepareStatement(org.calacademy.antweb.home.PlaceTotals.listedCountSql(place.type,
                org.calacademy.antweb.home.PlaceTotals.SUBFAMILY))) {
            place.setKey(stmt, 1);
            try (ResultSet r = stmt.executeQuery()) { r.next(); recount = r.getInt(1); }
        }
        if (stored != recount) {
            result.mismatches.add(new Mismatch(place, "place totals", "Subfamilies", stored, recount,
                !result.rulesCounted ? CountInvariants.RULES_PENDING : listChanged ? "the list got a new row after the last daily update" : null));
        }
        return 1;
    }

    private boolean columnExists(String table, String column) throws SQLException {
        try (PreparedStatement stmt = connection.prepareStatement(
                "select 1 from information_schema.columns where table_schema = database() and table_name = ? and column_name = ?")) {
            stmt.setString(1, table);
            stmt.setString(2, column);
            try (ResultSet r = stmt.executeQuery()) { return r.next(); }
        }
    }

    private boolean tableExists(String table) throws SQLException {
        try (PreparedStatement stmt = connection.prepareStatement(
                "select 1 from information_schema.tables where table_schema = database() and table_name = ?")) {
            stmt.setString(1, table);
            try (ResultSet r = stmt.executeQuery()) { return r.next(); }
        }
    }

    private String rowPending(Timestamp created, Result result) {
        if (created != null && !created.before(result.countedUntil)) return "list row added after the last daily update";
        return null;
    }

    /**
     * Why the place's numbers may differ because of specimens (Brian Fisher, 2026-11-03): specimens of the place were
     * uploaded or renamed after the last nightly count (ChangedPlaces), or null. Until 2026-11-03 any upload anywhere (or
     * any rename) made it pending. Without ChangedPlaces (not read): as before.
     */
    static String specimensChanged(Result result, Place place, Set<String> changedNames) {
        if (result.changed == null) {
            return result.uploadSinceNightly ? "specimens were uploaded after the last daily update"
                : changedNames != null && !changedNames.isEmpty() ? "specimens were renamed after the last daily update" : null;
        }
        return result.changed.specimens(place.type, place.key) ? ChangedPlaces.SPECIMENS_REASON : null;
    }

    /** The same for images: images of the place's specimens were added after the last nightly count, or null. */
    static String imagesChanged(Result result, Place place) {
        if (result.changed == null) return result.imagesSinceNightly ? "images were added after the last daily update" : null;
        return result.changed.images(place.type, place.key) ? ChangedPlaces.IMAGES_REASON : null;
    }

    /** Species and subspecies rows: specimen_count against the specimens in the place. */
    int checkSpecimens(Place place, Result result, Set<String> changedNames) throws SQLException {
        String t = place.table();
        String k = place.keyColumn();
        Map<String, Integer> recount = CountInvariants.keyMap();   // names as MySQL compares them
        // Museums, bioregions and curated projects (2026-10-22): a specimen filed under a synonym counts under the valid
        // name on the list (PlaceTotals.specimensByListNameSql; Brian Fisher: it belongs to the valid species).
        boolean synonyms = !place.isFromCountries() && org.calacademy.antweb.home.PlaceTotals.synonymsToValid(place.type, place.key);
        String query = synonyms
            ? org.calacademy.antweb.home.PlaceTotals.specimensByListNameSql(place.type, "?",
                place.placeCondition()
                + (place.statusFiltered() ? " and s.status in " + COUNTABLE : ""))
            : "select s.taxon_name, count(*) from specimen s"
            + (place.isFromCountries() ? " join " + regionSpecimens() + " on rsc.code = s.code" : "")
            + " join " + t + " l on l.taxon_name = s.taxon_name and l." + k + " = ?"
            + " where 1 = 1"
            + place.placeCondition()
            + (place.statusFiltered() ? " and s.status in " + COUNTABLE : "")
            + " group by s.taxon_name";
        try (PreparedStatement stmt = connection.prepareStatement(query)) {
            int i = 1;
            if (place.isFromCountries()) for (int n = 0; n < 4; n++) place.setKey(stmt, i++);
            if (synonyms) place.setKey(stmt, i++);
            place.setKey(stmt, i++);
            place.bindPlace(stmt, i);
            try (ResultSet r = stmt.executeQuery()) {
                while (r.next()) recount.put(r.getString(1), r.getInt(2));
            }
        }
        int rows = 0;
        String stored = "select l.taxon_name, l.specimen_count, " + CountInvariants.safeDate("l.created") + " from " + t + " l"
            + " join taxon on taxon.taxon_name = l.taxon_name"
            + " where l." + k + " = ? and taxon.taxarank in ('species', 'subspecies')";
        try (PreparedStatement stmt = connection.prepareStatement(stored)) {
            place.setKey(stmt, 1);
            try (ResultSet r = stmt.executeQuery()) {
                while (r.next()) {
                    ++rows;
                    String name = r.getString(1);
                    int s = r.getInt(2);
                    int c = recount.getOrDefault(name, 0);
                    if (s == c) continue;
                    String pending = rowPending(r.getTimestamp(3), result);
                    if (pending == null && place.isFromCountries() && !result.regionRuleCounted) pending = REGION_RULE_PENDING;
                    if (pending == null && changedNames.contains(name)) pending = "specimens of this name uploaded or renamed after the last daily update";
                    // an upload of this place's specimens may have removed some of this name (2026-11-03: of this place only)
                    if (pending == null && s > c && specimensChanged(result, place, null) != null) pending = "an upload after the last daily update may have removed specimens";
                    result.mismatches.add(new Mismatch(place, "specimens", name, s, c, pending));
                }
            }
        }
        return rows;
    }

    /** Genus rows (species_count) or subfamily rows (genus_count) against their child rows in the same list. */
    int checkChildren(Place place, String parentRank, String column, String childRanks, String check, Result result, Set<String> changedNames) throws SQLException {
        String t = place.table();
        String k = place.keyColumn();
        Map<String, Integer> recount = CountInvariants.keyMap();   // names as MySQL compares them
        Map<String, Boolean> childPending = CountInvariants.keyMap();
        String query = "select taxon.parent_taxon_name, l.taxon_name, " + CountInvariants.safeDate("l.created") + " from taxon"
            + " join " + t + " l on l.taxon_name = taxon.taxon_name and l." + k + " = ?"
            + " where taxon.taxarank in " + childRanks
            + place.childStatusCondition()
            // a genus row's Species: names identified to genus only (2026-10-22, PlaceTotals.identifiedToGenus), valid
            // names and morphospecies (2026-10-28, PlaceTotals.SPECIES_STATUSES)
            + (childRanks.contains("species") ? " and " + org.calacademy.antweb.home.PlaceTotals.identifiedToGenus("taxon")
                + " and " + org.calacademy.antweb.home.PlaceTotals.speciesStatusCondition("taxon") : "")
            // a subfamily row's Genera: valid genera and morphogenera, no placeholders (2026-10-30, as the nightly crawl)
            + ("('genus')".equals(childRanks) ? org.calacademy.antweb.home.PlaceTotals.childCountCondition("genus", "taxon") : "");
        try (PreparedStatement stmt = connection.prepareStatement(query)) {
            place.setKey(stmt, 1);
            try (ResultSet r = stmt.executeQuery()) {
                while (r.next()) {
                    String parent = r.getString(1);
                    if (parent == null) continue;
                    recount.merge(parent, 1, Integer::sum);
                    Timestamp created = r.getTimestamp(3);
                    boolean p = (created != null && !created.before(result.countedUntil)) || changedNames.contains(r.getString(2));
                    if (p) childPending.put(parent, true);
                }
            }
        }
        int rows = 0;
        String stored = "select l.taxon_name, l." + column + ", " + CountInvariants.safeDate("l.created") + " from " + t + " l"
            + " join taxon on taxon.taxon_name = l.taxon_name"
            + " where l." + k + " = ? and taxon.taxarank = ?";
        try (PreparedStatement stmt = connection.prepareStatement(stored)) {
            place.setKey(stmt, 1);
            stmt.setString(2, parentRank);
            try (ResultSet r = stmt.executeQuery()) {
                while (r.next()) {
                    ++rows;
                    String name = r.getString(1);
                    int s = r.getInt(2);
                    int c = recount.getOrDefault(name, 0);
                    if (s == c) continue;
                    String pending = rowPending(r.getTimestamp(3), result);
                    if (pending == null && !result.rulesCounted) pending = CountInvariants.RULES_PENDING;
                    if (pending == null && childPending.containsKey(name)) pending = "a row under it was added, or its specimens changed, after the last daily update";
                    if (pending == null && specimensChanged(result, place, null) != null) pending = "an upload after the last daily update may have removed list rows";
                    result.mismatches.add(new Mismatch(place, check, name, s, c, pending));
                }
            }
        }
        return rows;
    }

    /** The "Global" column: allantwebants specimen_count of the place's species rows against all their specimens. */
    int checkGlobal(Place place, Result result, Set<String> changedNames) throws SQLException {
        String t = place.table();
        String k = place.keyColumn();
        Map<String, Integer> recount = CountInvariants.keyMap();   // names as MySQL compares them
        String query = "select s.taxon_name, count(*) from specimen s"
            + " where s.taxon_name in (select l.taxon_name from " + t + " l join taxon on taxon.taxon_name = l.taxon_name"
            + "   where l." + k + " = ? and taxon.taxarank in ('species', 'subspecies'))"
            + " group by s.taxon_name";
        try (PreparedStatement stmt = connection.prepareStatement(query)) {
            place.setKey(stmt, 1);
            try (ResultSet r = stmt.executeQuery()) {
                while (r.next()) recount.put(r.getString(1), r.getInt(2));
            }
        }
        int rows = 0;
        String stored = "select a.taxon_name, a.specimen_count, " + CountInvariants.safeDate("a.created") + " from proj_taxon a"
            + " where a.project_name = 'allantwebants' and a.taxon_name in (select l.taxon_name from " + t + " l"
            + "   join taxon on taxon.taxon_name = l.taxon_name where l." + k + " = ? and taxon.taxarank in ('species', 'subspecies'))";
        try (PreparedStatement stmt = connection.prepareStatement(stored)) {
            place.setKey(stmt, 1);
            try (ResultSet r = stmt.executeQuery()) {
                while (r.next()) {
                    ++rows;
                    String name = r.getString(1);
                    int s = r.getInt(2);
                    int c = recount.getOrDefault(name, 0);
                    if (s == c) continue;
                    String pending = rowPending(r.getTimestamp(3), result);
                    if (pending == null && changedNames.contains(name)) pending = "specimens of this name uploaded or renamed after the last daily update";
                    // the Global column counts every specimen in AntWeb: any upload touches it
                    if (pending == null && s > c && result.uploadSinceNightly) pending = "an upload after the last daily update may have removed specimens";
                    result.mismatches.add(new Mismatch(place, "global", name, s, c, pending));
                }
            }
        }
        return rows;
    }
}
