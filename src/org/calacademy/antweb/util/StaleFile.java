package org.calacademy.antweb.util;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.TimeZone;

/**
 * Is a downloaded file last night's, or an older one? AntCat's names file (antcat.antweb.txt) is written once a night
 * on antcat-prod, ready about 01:30 Pacific, and fetched by the daily update at 05:00. When a night is skipped the
 * server still gives yesterday's file; until 2026-12-18 AntWeb imported it and reported success (coordination board,
 * AntCat Operations, 2026-12-17). The limit is 24 hours: at 05:00 tonight's file is about 3.5 hours old and a missed
 * night's about 27.5; an import an administrator starts by hand during the day sees a good file up to 23 hours old.
 * No AntwebProps here, so the unit test needs no settings files. Tests: StaleFileTest.
 */
public final class StaleFile {

    private StaleFile() {}

    public static final long MAX_AGE_MS = 24 * 3600 * 1000L;

    /**
     * Null when the file is fresh or its date is not known (lastModified 0 or less: the server sent no Last-Modified;
     * or ahead of now); otherwise what is wrong, for the log, the daily update page and the email.
     */
    public static String problem(long lastModified, long now) {
        if (lastModified <= 0 || lastModified >= now) return null;
        long age = now - lastModified;
        if (age <= MAX_AGE_MS) return null;
        SimpleDateFormat utc = new SimpleDateFormat("yyyy-MM-dd HH:mm");
        utc.setTimeZone(TimeZone.getTimeZone("UTC"));
        return "the file on the server is of " + utc.format(new Date(lastModified)) + " UTC, " + age / (3600 * 1000L)
            + " hours old: last night's export did not run (the limit is " + MAX_AGE_MS / (3600 * 1000L) + " hours)";
    }
}
