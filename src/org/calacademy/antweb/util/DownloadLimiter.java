package org.calacademy.antweb.util;

/**
 * How many visitors without a login may have the Download of a taxon page made at the same time (getSpecimenList.do,
 * SpecimenListAction; open to visitors since 2026-12-22). Its own counter: the one of the search's download and of
 * the searches that are not paged is private to search.SearchAction (s_fullSearchLimiter, 3 at a time), so a search
 * and a taxon download do not wait for each other. Logged-in users are not counted, as there.
 * Test: test/.../util/TaxonDownloadTest.java.
 */
public final class DownloadLimiter {

    private DownloadLimiter() {}

    /** Visitors whose file is being written at the same time. */
    public static final int MAX_AT_ONCE = 3;

    public static final String BUSY = "Too many downloads are running. Please try again in a minute, or log in.";

    private static final ConcurrencyLimiter s_limiter = new ConcurrencyLimiter(MAX_AT_ONCE);

    /** True when this request may go on: always for a logged-in user; for a visitor when a slot is free (and taken). */
    public static boolean tryAcquire(boolean loggedIn) {
        return loggedIn || s_limiter.tryAcquire();
    }

    /** After a tryAcquire that answered true, with the same loggedIn: gives the visitor's slot back. */
    public static void release(boolean loggedIn) {
        if (!loggedIn) s_limiter.release();
    }
}
