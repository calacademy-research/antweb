package org.calacademy.antweb.util;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;

/**
 * Daily check, after the nightly run (Scheduler, step "coordinatesCheck" of the daily update): specimens of the
 * California Academy of Sciences (upload group 1, loaded each night from TaxonWorks) that were collected in the last
 * YEARS calendar years and have no latitude or longitude. Brian Fisher, 1 Jan 2027: "all my specimens have to have lat
 * long" and "it would be good to get a warning for any record that doesn't" (16 specimens of four 2022 to 2024
 * collections had arrived without coordinates and nobody was told; D-773). Older specimens are left out: museum
 * material from before GPS often has no coordinates, and a list of thousands would hide the new ones.
 *
 * The step ends yellow while there is such a specimen; the line names each collection with its number of specimens
 * and its locality code. One email when the list names a collection the last email did not (as the box check). The
 * correction is made in TaxonWorks; the next nightly upload brings it. Read-only. Tests: CoordinatesCheckDbTest.
 * The collections of the last email are kept in memory only: after a restart of the site (a deploy, the weekly reboot)
 * a list that still stands is emailed once more.
 */
public final class CoordinatesCheck {

    private static final Log s_log = LogFactory.getLog(CoordinatesCheck.class);

    public static final String KEY = "coordinatesCheck";
    static final String TITLE = "Coordinates check";
    /** The upload group whose specimens are checked: California Academy of Sciences. */
    public static final int GROUP = 1;
    /** Collected in this calendar year or the YEARS before it. */
    public static final int YEARS = 5;
    static final int LISTED = 15;

    private CoordinatesCheck() {}

    /** One collecting event: its code, its locality code, how many of its specimens have no coordinates, one of them. */
    public static final class Tally {
        public final String collection, locality, code;
        public final int specimens;
        public Tally(String collection, String locality, int specimens, String code) {
            this.collection = collection == null || collection.isEmpty() ? "(no collection code)" : collection;
            this.locality = locality == null ? "" : locality;
            this.specimens = specimens;
            this.code = code;
        }
    }

    /** The first day of the years checked. */
    public static LocalDate since(LocalDate today) {
        return LocalDate.of(today.getYear() - YEARS, 1, 1);
    }

    // "no coordinates" as on every map (D-NUM-11, MapCounts.located): a missing value or an exact 0 in either of the two.
    // A specimen without a collecting date is not listed: it is not known to be recent.
    static final String SQL = "select collectioncode, max(localitycode), count(*), min(code) from specimen"
        + " where access_group = " + GROUP + " and (decimal_latitude is null or decimal_longitude is null or decimal_latitude = 0 or decimal_longitude = 0)"
        + " and datecollectedstart >= ? group by collectioncode order by count(*) desc, collectioncode";

    public static List<Tally> read(Connection connection, LocalDate today) throws java.sql.SQLException {
        List<Tally> list = new ArrayList<>();
        try (PreparedStatement stmt = connection.prepareStatement(SQL)) {
            stmt.setString(1, since(today).toString());
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) list.add(new Tally(rs.getString(1), rs.getString(2), rs.getInt(3), rs.getString(4)));
            }
        }
        return list;
    }

    static int total(List<Tally> list) {
        int n = 0;
        for (Tally t : list) n += t.specimens;
        return n;
    }

    private static String n(int number) {
        return String.format(java.util.Locale.US, "%,d", number);
    }

    /** The line of the Daily update page and compute.log. Unit-tested. */
    public static String line(List<Tally> list, LocalDate today) {
        int from = since(today).getYear();
        if (list.isEmpty()) return TITLE + ": ok (every CAS specimen collected since " + from + " has coordinates)";
        int total = total(list);
        StringBuilder sb = new StringBuilder(TITLE + ": " + n(total) + (total == 1 ? " CAS specimen" : " CAS specimens") + " collected since "
            + from + (total == 1 ? " has" : " have") + " no latitude or longitude, in " + n(list.size())
            + (list.size() == 1 ? " collection: " : " collections: "));
        for (int i = 0; i < Math.min(LISTED, list.size()); i++) {
            Tally t = list.get(i);
            if (i > 0) sb.append("; ");
            sb.append(t.collection).append(" (").append(t.locality.isEmpty() ? "" : t.locality + ", ").append(n(t.specimens))
              .append(t.specimens == 1 ? " specimen" : " specimens").append(", for example ").append(t.code).append(")");
        }
        if (list.size() > LISTED) sb.append("; and ").append(n(list.size() - LISTED)).append(" more");
        sb.append(". Add the coordinates to the collecting event in TaxonWorks; the next nightly upload brings them");
        return sb.toString();
    }

    /** The email's subject, without the site's name. Unit-tested. */
    public static String emailSubject(List<Tally> list) {
        int total = total(list);
        return n(total) + (total == 1 ? " CAS specimen has" : " CAS specimens have") + " no coordinates";
    }

    /** The email in plain words. Unit-tested. */
    public static String emailBody(List<Tally> list, LocalDate today) {
        int total = total(list);
        StringBuilder sb = new StringBuilder();
        sb.append(n(total)).append(total == 1 ? " specimen" : " specimens").append(" of the California Academy of Sciences collected since ")
          .append(since(today).getYear()).append(total == 1 ? " has" : " have").append(" no latitude or longitude on AntWeb.")
          .append(" They are on no map, and the checks of place and distribution cannot read them.\n\n");
        for (Tally t : list) {
            sb.append("  ").append(t.collection).append(t.locality.isEmpty() ? "" : "  locality " + t.locality).append("  ")
              .append(n(t.specimens)).append(t.specimens == 1 ? " specimen" : " specimens").append("  for example ").append(t.code).append("\n");
        }
        sb.append("\nWhat to do: add the coordinates to each collecting event in TaxonWorks. The next nightly upload brings them to AntWeb.")
          .append(" The Daily update page shows this check in yellow until the list is empty; this email comes again only when a new")
          .append(" collection is on the list.\n");
        return sb.toString();
    }

    /**
     * As BoxCheck.Noter: the daily update takes the warning and turns the step yellow. subject null: no email (the list
     * was emailed before, DailyUpdate.noteWarning); subject not null: one email with that subject and body.
     */
    public interface Noter {
        boolean note(String subject, String body);
    }

    /** The collections of the last email (kept in memory: after a restart the list is emailed once more). */
    private static java.util.Set<String> s_emailed = new java.util.HashSet<>();

    public static synchronized void forgetEmailed() {
        s_emailed = new java.util.HashSet<>();
    }

    /**
     * Tells the daily update about the list, with an email only when it names a collection the last email did not
     * (the rule of BoxCheck.tell). Nothing listed: nothing is told and the last email is forgotten. Unit-tested.
     */
    public static synchronized boolean tell(List<Tally> list, LocalDate today, Noter noter) {
        if (list.isEmpty()) {
            forgetEmailed();
            return false;
        }
        java.util.Set<String> now = new java.util.HashSet<>();
        for (Tally t : list) now.add(t.collection);
        boolean fresh = !s_emailed.containsAll(now);
        boolean taken = noter.note(fresh ? emailSubject(list) : null, fresh ? emailBody(list, today) : null);
        if (taken || !fresh) s_emailed = now;
        return fresh && taken;
    }

    /** Run the check. Never throws. */
    public static String run(Connection connection) {
        long started = System.currentTimeMillis();
        try {
            LocalDate today = LocalDate.now(DailyUpdate.PACIFIC);
            List<Tally> list = read(connection, today);
            final String said = line(list, today) + " (" + (System.currentTimeMillis() - started) / 1000 + " s)";
            if (!list.isEmpty()) s_log.warn("run() " + said);
            tell(list, today, (subject, body) -> DailyUpdate.noteWarning(KEY, said, subject, body));
            return said;
        } catch (Exception e) {
            s_log.error("run() e:" + e);
            DailyUpdate.noteFailed(KEY, String.valueOf(e));
            return TITLE + " FAILED e:" + e;
        }
    }
}
