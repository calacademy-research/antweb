package org.calacademy.antweb.util;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.text.NumberFormat;
import java.util.Locale;

import org.calacademy.antweb.Rank;

/**
 * Limits of the specimen Download Data files (Brian Fisher, 2026-10-21): no free bulk downloads of
 * specimen data. A taxon page gives a file for a genus, species or subspecies only, and a file holds
 * at most MAX_RECORDS specimens (administrators: no cap). Larger data sets will go through the API
 * with registered tokens.
 *
 * Every download of specimen records needs a login (Brian Fisher, 23 Dec 2026: "Downloads need a login again. My
 * 'only if it is costly' of 21 Dec was about server load, not about giving away data."): capFor(hasAccount, isAdmin)
 * is the one rule (a visitor: REFUSED; a logged-in user: MAX_RECORDS; an administrator: no cap). Who has an account,
 * and the log-in page a visitor is sent to: DownloadLogin. Used by the Download of a search
 * (advancedSearch.do?output=download, search.SearchAction), getSpecimenList.do (SpecimenListAction), getSearchList.do
 * (SearchListAction) and the pages that offer them. See docs/guides/downloads.md.
 * Tests: test/.../util/DownloadLoginTest.java, TaxonDownloadTest.java, DownloadGuardsTest.java.
 */
public final class DownloadLimits {

    private DownloadLimits() {}

    public static final int MAX_RECORDS = 5000;

    public static final String CONTACT = "For larger data sets, contact antweb@antweb.org about API access.";

    public static final String RANK_REFUSED = "Downloads are available for a genus or species. " + CONTACT;

    /** Download Data of a taxon page: genus, species and subspecies only. */
    public static boolean isDownloadRank(String rank) {
        return Rank.GENUS.equals(rank) || Rank.SPECIES.equals(rank) || Rank.SUBSPECIES.equals(rank);
    }

    /** The cap of someone who gets no file: a visitor without a login. */
    public static final int REFUSED = -1;

    /** Most records a file may hold for a logged-in user (0: no cap, administrators). */
    public static int capFor(boolean isAdmin) {
        return isAdmin ? 0 : MAX_RECORDS;
    }

    /**
     * The rule of every download of specimen records: REFUSED for a visitor without an account (whatever else is
     * said of them), MAX_RECORDS for a logged-in user, 0 (no cap) for an administrator.
     */
    public static int capFor(boolean hasAccount, boolean isAdmin) {
        if (!hasAccount) return REFUSED;
        return capFor(isAdmin);
    }

    /** True for the cap of a visitor: no file, the log-in page instead (DownloadLogin). */
    public static boolean needsLogin(int cap) {
        return cap < 0;
    }

    /** True when a file with this many matching records is cut at the cap. */
    public static boolean isCapped(int matching, int cap) {
        return cap > 0 && matching > cap;
    }

    /** "This download is limited to 5,000 records (35,851 match). For larger ..." */
    public static String capMessage(int matching) {
        return "This download is limited to " + count(MAX_RECORDS) + " records (" + count(matching) + " match). " + CONTACT;
    }

    /**
     * "/20261222-101500-22-Madagascar-formicinaecamponotus-<token>.txt": the file of a taxon page's Download. The
     * login id; the place and the taxon with nothing but letters, digits, dot, dash and underscore; the token makes
     * the name impossible to guess.
     */
    public static String taxonFileName(String stamp, int loginId, String overviewName, String taxonName, String token) {
        return "/" + stamp + "-" + loginId + "-" + fileNamePart(overviewName)
            + "-" + fileNamePart(taxonName) + "-" + token + ".txt";
    }

    /**
     * The name a file is written under until it is complete ("/tmp-<token>-<name>"), then moved to its own name, so
     * that no request serves half a file. Ends in .txt: the cleanup of the folder removes one left behind.
     */
    public static String tempFileName(String fileName, String token) {
        return "/tmp-" + token + "-" + (fileName.startsWith("/") ? fileName.substring(1) : fileName);
    }

    private static String fileNamePart(String name) {
        return name == null ? "" : name.replaceAll("[^A-Za-z0-9._-]", "_");
    }

    /** 141728 as "141,728". */
    public static String count(int n) {
        return NumberFormat.getIntegerInstance(Locale.US).format(n);
    }

    /** Deletes regular files (never links) in dir whose names end with suffix, older than the cutoff. */
    public static int removeOldFiles(File dir, String suffix, long cutoffMillis) {
        int removed = 0;
        File[] files = dir.listFiles();
        if (files == null) return 0;
        for (File f : files) {
            if (!f.getName().endsWith(suffix)) continue;
            if (!Files.isRegularFile(f.toPath(), LinkOption.NOFOLLOW_LINKS)) continue;
            if (f.lastModified() >= cutoffMillis) continue;
            try {
                Files.delete(f.toPath());
                removed++;
            } catch (IOException e) {
                // left for the next run
            }
        }
        return removed;
    }
}
