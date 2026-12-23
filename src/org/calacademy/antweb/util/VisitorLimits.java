package org.calacademy.antweb.util;

import java.util.ArrayList;
import java.util.Locale;
import java.util.function.BiConsumer;

/**
 * What a visitor without a login gets of the tools that are open to everyone (Brian Fisher, 21 Dec 2026: "only need
 * a log in if it is costly: though who log in may be given an override on limits"). One place for the rule:
 *
 *   - the field guide of a taxon or of a place (fieldGuide.do, search.FieldGuideAction), the Overview of all species
 *     and the Maps by species of a taxon (getComparison.do, mapComparison.do, BrowseAction): the first MAX_TAXA taxa
 *     for a visitor, with a line that says so and a link to log in (common/visitorLimitNote.jsp); logged-in users
 *     get them all;
 *   - the download of a search (advancedSearch.do?output=download, search.SearchAction) and of a taxon page
 *     (getSpecimenList.do, SpecimenListAction, since 2026-12-22): the cap every user has
 *     (DownloadLimits.MAX_RECORDS specimens; administrators none); the taxon page says so when the taxon has more
 *     (downloadNote).
 *
 * The field guide of a search has its own limit for everyone (search.SearchAction.FIELD_GUIDE_MAX_SPECIES). Still for
 * logged-in users only: the old pages for ticked rows of a list (Check.loginForFeature). No servlet, no database.
 * Tests: test/.../util/VisitorLimitsTest.java, tests/unit/test_login_only_where_costly.py,
 * tests/e2e/test_login_needed.py.
 */
public final class VisitorLimits {

    private VisitorLimits() {}

    /** Taxa a visitor without a login gets on one page of a field guide, an overview or the maps of a taxon. */
    public static final int MAX_TAXA = 200;

    /** Request attribute: the line of a page that was cut for a visitor (common/visitorLimitNote.jsp). */
    public static final String NOTE = "visitorLimitNote";

    // What has the taxa, and what shows them: the words of the line.
    public static final String TAXON = "This taxon";
    public static final String PLACE = "This place";
    public static final String LIST = "This list";   // a project or a museum, not a place of collection
    public static final String FIELD_GUIDE = "the field guide shows";
    public static final String OVERVIEW = "the overview shows";
    public static final String MAPS = "the maps page shows";
    public static final String DOWNLOAD = "the download gives";

    /** After the line: a link with these words, then what logging in does. */
    public static final String LOGIN_LINK = "Log in";
    public static final String LOGIN_LIFTS = "to see all of them.";

    /** Most taxa on a page for this user (0: no cap, logged-in users). */
    public static int capFor(boolean loggedIn) {
        return loggedIn ? 0 : MAX_TAXA;
    }

    /** True when a list of this size is cut at the cap. */
    public static boolean isCapped(int total, int cap) {
        return cap > 0 && total > cap;
    }

    /** The first cap entries of the list, in its order, as a new list; the list itself when it is not cut. */
    public static <T> ArrayList<T> first(ArrayList<T> all, int cap) {
        if (all == null || !isCapped(all.size(), cap)) return all;
        return new ArrayList<>(all.subList(0, cap));
    }

    /**
     * "This taxon has 1,234 species; the field guide shows the first 200." (plain text); null when nothing is cut.
     * things is the plural of what is listed ("Species", "Genera", "Specimens"), written in lower case.
     */
    public static String note(String subject, int total, String things, String shows, int cap) {
        if (!isCapped(total, cap)) return null;
        String what = things == null || things.trim().isEmpty() ? "entries" : things.trim().toLowerCase(Locale.ROOT);
        return String.format(Locale.US, "%s has %,d %s; %s the first %,d.", subject, total, what, shows, cap);
    }

    /**
     * The whole step for an action: the list this user gets, and for a visitor whose list was cut the line of the
     * page, given to attributes (request::setAttribute) under NOTE.
     */
    public static <T> ArrayList<T> limit(ArrayList<T> all, boolean loggedIn, String subject, String things, String shows,
                                         BiConsumer<String, Object> attributes) {
        int cap = capFor(loggedIn);
        if (all == null || !isCapped(all.size(), cap)) return all;
        attributes.accept(NOTE, note(subject, all.size(), things, shows, cap));
        return first(all, cap);
    }

    /**
     * Most specimens in the download of a search for this user (0: no cap): the cap of DownloadLimits for a visitor
     * and for a logged-in user alike; administrators have none.
     */
    public static int downloadCap(boolean loggedIn, boolean isAdmin) {
        return DownloadLimits.capFor(loggedIn && isAdmin);
    }

    /**
     * The line of a page that offers a download of more specimens than the file holds (the Download of a taxon page,
     * getSpecimenList.do): "This taxon has 66,393 specimens; the download gives the first 5,000. For larger data
     * sets, contact antweb@antweb.org about API access." Null when the file holds them all (cap 0: no cap). Logging
     * in does not lift this cap, so the line does not offer it.
     */
    public static String downloadNote(String subject, int total, int cap) {
        String line = note(subject, total, "specimens", DOWNLOAD, cap);
        return line == null ? null : line + " " + DownloadLimits.CONTACT;
    }
}
