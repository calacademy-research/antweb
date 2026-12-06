package org.calacademy.antweb.util;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;

import org.calacademy.antweb.geolocale.Geolocale;

/**
 * Daily check, after the nightly run (Scheduler, step "boxCheck" of the daily update): the states (adm1) whose stored
 * box flags many of AntWeb's own specimens filed under them. The upload check (SpecimenUploadParse.isWithinAdm1Bounds,
 * LocalityOverview.isWithinBounds: the box plus 0.2 degree) then tells curators that correct records are out of bounds:
 * Betsiboka (Madagascar) told Phil Ward to change correct UC Davis records to Boeny, and 26 states had such a box
 * (fixed 2026-11-18, 1,321 specimens). Brian Fisher 2026-11-18: run that check every day, before people change their
 * data. A state is listed when its box flags at least MIN_FLAGGED specimens and at least PERCENT of its specimens with
 * coordinates: a wrong box flags a large share, a few badly georeferenced specimens do not. The step ends yellow
 * (warning: one email per run, as the count check) and an admin alert is added at most once a week. States with
 * specimens but no box are counted (the upload check cannot flag them). Read-only. Tests: BoxCheckTest.
 *
 * A state whose admin note (Geolocale Manager) contains "box checked" is left out of the warning (2026-11-19, Brian
 * Fisher: production's first run flagged North Dakota and Arno, whose boxes are right; the flagged specimens are
 * misfiled records of groups that will not upload again soon, and the step would email every morning). Such states are
 * still named in the line, after "box checked", with their numbers, and the step stays green for them.
 */
public final class BoxCheck {

    private static final Log s_log = LogFactory.getLog(BoxCheck.class);

    public static final int MIN_FLAGGED = 10;
    /** In a state's admin note (any case): the box was looked at and is right; its flagged specimens are data errors. */
    public static final String CHECKED_MARK = "box checked";
    public static final int PERCENT = 20;
    static final String TITLE = "Box check";
    static final int LISTED = 10;

    private BoxCheck() {}

    /** One state: its specimens with coordinates, how many its box flags, whether it has a box. */
    public static final class Tally {
        public final String country;
        public final String adm1;
        public final boolean hasBox;
        public final boolean checked;
        public int specimens;
        public int flagged;
        public Tally(String country, String adm1, boolean hasBox) {
            this(country, adm1, hasBox, false);
        }
        public Tally(String country, String adm1, boolean hasBox, boolean checked) {
            this.country = country;
            this.adm1 = adm1;
            this.hasBox = hasBox;
            this.checked = checked;
        }
    }

    /** The specimens of one place and point. */
    public interface Box {
        boolean hasBox();
        boolean isWithin(double lat, double lon);
        /** The admin note says "box checked" (CHECKED_MARK). */
        default boolean checked() { return false; }
    }

    /** True when the admin note holds CHECKED_MARK, in any case. */
    public static boolean isChecked(String adminNotes) {
        return adminNotes != null && adminNotes.toLowerCase(java.util.Locale.ROOT).contains(CHECKED_MARK);
    }

    /** Adds count specimens at (lat, lon) to the state's tally. box null: not a valid state of AntWeb (not checked). */
    public static void add(Map<String, Tally> tallies, String country, String adm1, Box box, double lat, double lon, int count) {
        if (box == null) return;
        Tally t = tallies.computeIfAbsent(country + "\t" + adm1, k -> new Tally(country, adm1, box.hasBox(), box.checked()));
        t.specimens += count;
        if (box.hasBox() && !box.isWithin(lat, lon)) t.flagged += count;
    }

    /** The states whose box flags their own specimens, worst first; states marked "box checked" are not among them. */
    public static List<Tally> wrongBoxes(Iterable<Tally> tallies, int minFlagged, int percent) {
        return flaggedStates(tallies, minFlagged, percent, false);
    }

    /** The states marked "box checked" that the rule would otherwise list, worst first. */
    public static List<Tally> checkedStates(Iterable<Tally> tallies, int minFlagged, int percent) {
        return flaggedStates(tallies, minFlagged, percent, true);
    }

    private static List<Tally> flaggedStates(Iterable<Tally> tallies, int minFlagged, int percent, boolean checked) {
        List<Tally> out = new ArrayList<>();
        for (Tally t : tallies) {
            if (t.checked == checked && t.hasBox && t.flagged >= minFlagged && t.flagged * 100L >= (long) percent * t.specimens) out.add(t);
        }
        out.sort(Comparator.comparingInt((Tally t) -> -t.flagged).thenComparing(t -> t.country).thenComparing(t -> t.adm1));
        return out;
    }

    public static int withoutBox(Iterable<Tally> tallies) {
        int n = 0;
        for (Tally t : tallies) if (!t.hasBox && t.specimens > 0) n++;
        return n;
    }

    /** The compute.log line and step message; starts with "Box check: ok" when no box is wrong. */
    public static String line(List<Tally> wrong, int withoutBox) {
        return line(wrong, new ArrayList<>(), withoutBox);
    }

    /** As line(wrong, withoutBox), and the states left out as "box checked" named with their numbers. */
    public static String line(List<Tally> wrong, List<Tally> checked, int withoutBox) {
        StringBuilder known = new StringBuilder();
        for (int i = 0; i < Math.min(LISTED, checked.size()); i++) {
            Tally t = checked.get(i);
            known.append(i == 0 ? "" : ", ").append(t.adm1).append(" (").append(t.country).append(") ").append(t.flagged)
                .append(" of ").append(t.specimens);
        }
        if (checked.size() > LISTED) known.append(" and ").append(checked.size() - LISTED).append(" more");
        String tail = (checked.isEmpty() ? "" : "; box checked (specimens to correct, no warning): " + known)
            + (withoutBox > 0 ? "; " + withoutBox + " states with specimens have no box (not checked)" : "");
        if (wrong.isEmpty()) return TITLE + ": ok" + tail;
        StringBuilder sb = new StringBuilder(TITLE + ": " + wrong.size() + (wrong.size() == 1 ? " state's" : " states'")
            + " box flags many of its own specimens as out of bounds (the upload report would tell curators to change them): ");
        for (int i = 0; i < Math.min(LISTED, wrong.size()); i++) {
            Tally t = wrong.get(i);
            if (i > 0) sb.append("; ");
            sb.append(t.adm1).append(" (").append(t.country).append(") ").append(t.flagged).append(" of ").append(t.specimens);
        }
        if (wrong.size() > LISTED) sb.append("; and ").append(wrong.size() - LISTED).append(" more");
        sb.append(". Fix the box in the Geolocale Manager (bounding box fixed)").append(tail);
        return sb.toString();
    }

    static final String SPECIMEN_POINTS = "select country, adm1, decimal_latitude, decimal_longitude, count(*) from specimen"
        + " where adm1 is not null and adm1 != '' and country is not null"
        + " and decimal_latitude is not null and decimal_longitude is not null"
        + " group by country, adm1, decimal_latitude, decimal_longitude";

    /** Run the check (the box of each state as the upload check finds it, GeolocaleMgr.getAdm1). Never throws. */
    public static String run(Connection connection) {
        long started = System.currentTimeMillis();
        try {
            Map<String, Tally> tallies = new LinkedHashMap<>();
            Map<String, Box> boxes = new java.util.HashMap<>();
            try (Statement stmt = connection.createStatement(); ResultSet rs = stmt.executeQuery(SPECIMEN_POINTS)) {
                while (rs.next()) {
                    String country = rs.getString(1);
                    String adm1 = rs.getString(2);
                    Box box = boxes.computeIfAbsent(country + "\t" + adm1, k -> boxOf(GeolocaleMgr.getAdm1(adm1, country)));
                    add(tallies, country, adm1, box, rs.getDouble(3), rs.getDouble(4), rs.getInt(5));
                }
            }
            List<Tally> wrong = wrongBoxes(tallies.values(), MIN_FLAGGED, PERCENT);
            String line = line(wrong, checkedStates(tallies.values(), MIN_FLAGGED, PERCENT), withoutBox(tallies.values()));
            // 2026-11-19: valid states of one country written alike (the duplicates of the 2021 Geonames and Geonet
            // loads, merged that day) are reported here too, so a new one is caught the next morning.
            List<String> twins = GeolocaleMgr.duplicateValidStates(GeolocaleMgr.getValidAdm1s());
            line += duplicatesLine(twins) + " (" + (System.currentTimeMillis() - started) / 1000 + " s)";
            if (!wrong.isEmpty() || !twins.isEmpty()) {
                s_log.warn("run() " + line);
                AdminAlertMgr.addIfFresh(line, TITLE, AdminAlertMgr.WEEK, connection);
            }
            // the email in plain words, once per list: the same places are not emailed again the next day
            // (Brian Fisher, 2026-12-06); the step stays yellow and the line above stays in compute.log
            final String said = line;
            tell(wrong, twins, (subject, body) -> DailyUpdate.noteWarning("boxCheck", said, subject, body));
            return line;
        } catch (Exception e) {
            s_log.error("run() e:" + e);
            DailyUpdate.noteFailed("boxCheck", String.valueOf(e));
            return TITLE + " FAILED e:" + e;
        }
    }

    private static String n(int number) {
        return String.format(java.util.Locale.US, "%,d", number);
    }

    /** The email's subject, without the site's name: "2 places have a wrong bounding box". Unit-tested. */
    public static String emailSubject(List<Tally> wrong, List<String> twins) {
        if (wrong.isEmpty()) return twins.size() + (twins.size() == 1 ? " pair" : " pairs") + " of places written alike";
        return wrong.size() + (wrong.size() == 1 ? " place has" : " places have") + " a wrong bounding box";
    }

    /**
     * The email in plain words (Brian Fisher, 2026-12-06: "no one can understand a box check"; the phrase is "bounding
     * box"): what is wrong, what it does to curators, each place with its numbers, how to fix it. Places that need no
     * action (marked "box checked", or without a bounding box) are not in it: they are on the Daily update page.
     */
    public static String emailBody(List<Tally> wrong, List<String> twins) {
        StringBuilder sb = new StringBuilder();
        if (!wrong.isEmpty()) {
            sb.append(wrong.size() == 1 ? "This place has a bounding box that does not fit its own specimens."
                    : "These places have a bounding box that does not fit their own specimens.")
                .append(" Until it is corrected, upload reports will wrongly tell curators that these specimens' coordinates")
                .append(" are outside the place.\n\n");
            for (int i = 0; i < Math.min(LISTED, wrong.size()); i++) {
                Tally t = wrong.get(i);
                sb.append("- ").append(t.adm1).append(" (").append(t.country).append("): ").append(n(t.flagged)).append(" of ");
                if (i == 0) sb.append("its ").append(n(t.specimens)).append(" specimens are outside its bounding box\n");
                else sb.append(n(t.specimens)).append("\n");
            }
            if (wrong.size() > LISTED) sb.append("- and ").append(wrong.size() - LISTED).append(" more (Daily update page)\n");
            sb.append("\nTo fix: open the place in the Geolocale Manager and correct \"bounding box fixed\" (left, bottom, right, top).")
                .append(" If the bounding box is right and the specimens are wrong, write \"").append(CHECKED_MARK)
                .append("\" in the place's admin note; it is then no longer reported.");
        }
        if (twins != null && !twins.isEmpty()) {
            sb.append(sb.length() == 0 ? "" : "\n\n")
                .append("Valid places of one country written alike (make one an old name of the other in the Geolocale Manager):");
            for (int i = 0; i < Math.min(LISTED, twins.size()); i++) sb.append("\n- ").append(twins.get(i));
            if (twins.size() > LISTED) sb.append("\n- and ").append(twins.size() - LISTED).append(" more");
        }
        return sb.toString();
    }

    /** Takes the warning with the email's subject and body (both null: no email); true when a daily update took it. */
    public interface Noter {
        boolean note(String subject, String body);
    }

    /**
     * Tells the daily update (noter) about the listed places, with an email only when the list names a place the last
     * email did not. Nothing listed: nothing is told and the last email is forgotten, so a place that is fixed and
     * wrong again later is emailed again. The list counts as emailed only when the noter took the warning (review of
     * #435: a set run by hand has no daily update to take it; the next daily update then still sends the email).
     * Returns whether an email was asked for and taken. Unit-tested.
     */
    public static synchronized boolean tell(List<Tally> wrong, List<String> twins, Noter noter) {
        if (wrong.isEmpty() && (twins == null || twins.isEmpty())) {
            forgetEmailed();
            return false;
        }
        java.util.Set<String> now = new java.util.HashSet<>();
        for (Tally t : wrong) now.add(t.country + "\t" + t.adm1);
        if (twins != null) for (String twin : twins) now.add("alike\t" + twin);
        boolean fresh = !s_emailed.containsAll(now);
        boolean taken = noter.note(fresh ? emailSubject(wrong, twins) : null, fresh ? emailBody(wrong, twins) : null);
        if (taken || !fresh) s_emailed = now;
        return fresh && taken;
    }

    /** The places of the last email (kept in memory: after a restart the list is emailed once more). */
    private static java.util.Set<String> s_emailed = new java.util.HashSet<>();

    /**
     * True when listed (keys joined by "|") names a place the last email did not: only then is an email sent. The
     * list is remembered either way, so a place that was fixed and comes back is emailed again. Unit-tested.
     */
    public static synchronized boolean newSinceLastEmail(String listed) {
        java.util.Set<String> now = new java.util.HashSet<>();
        if (listed != null) for (String k : listed.split("\\|")) if (!k.isEmpty()) now.add(k);
        boolean fresh = !s_emailed.containsAll(now);
        s_emailed = now;
        return fresh;
    }

    public static synchronized void forgetEmailed() {
        s_emailed = new java.util.HashSet<>();
    }

    /** The part of the line for valid states written alike ("" when there are none). Unit-tested. */
    public static String duplicatesLine(List<String> twins) {
        if (twins == null || twins.isEmpty()) return "";
        StringBuilder sb = new StringBuilder("; DUPLICATE STATES: " + twins.size() + (twins.size() == 1 ? " pair" : " pairs")
            + " of valid states written alike (make one an old name of the other in the Geolocale Manager): ");
        for (int i = 0; i < Math.min(LISTED, twins.size()); i++) sb.append(i == 0 ? "" : "; ").append(twins.get(i));
        if (twins.size() > LISTED) sb.append("; and ").append(twins.size() - LISTED).append(" more");
        return sb.toString();
    }

    /** null for a name that is not a valid state (the upload check does not check it either). */
    static Box boxOf(Geolocale adm1) {
        if (adm1 == null) return null;
        String bounds = adm1.useBoundingBox();
        boolean has = bounds != null && !bounds.trim().isEmpty() && !"null".equals(bounds.trim());
        return new Box() {
            public boolean hasBox() { return has; }
            public boolean isWithin(double lat, double lon) { return adm1.isWithinBounds(lat, lon); }
            public boolean checked() { return isChecked(adm1.getAdminNotes()); }
        };
    }
}
