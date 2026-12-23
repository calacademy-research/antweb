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
 * with registered tokens. Used by getSpecimenList.do (SpecimenListAction) and getSearchList.do
 * (SearchListAction). See docs/guides/downloads.md.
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

    /** Most records a file may hold for this user (0: no cap, administrators). */
    public static int capFor(boolean isAdmin) {
        return isAdmin ? 0 : MAX_RECORDS;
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
     * login id, or "visitor" for a visitor without a login (2026-12-22); the place and the taxon with nothing but
     * letters, digits, dot, dash and underscore; the token makes the name impossible to guess.
     */
    public static String taxonFileName(String stamp, Integer loginId, String overviewName, String taxonName, String token) {
        return "/" + stamp + "-" + (loginId == null ? "visitor" : loginId.toString()) + "-" + fileNamePart(overviewName)
            + "-" + fileNamePart(taxonName) + "-" + token + ".txt";
    }

    // --- a visitor's file is reused for the day, and the folder is bounded (2026-12-22) -------------------------
    // Each request of a visitor wrote a new file of up to MAX_RECORDS rows, so a crawler could fill the disk. A
    // visitor's file is named by what it holds and served again all day; a logged-in user's file is as before.

    /** Visitor files written on one day that the folder holds at most. */
    public static final int MAX_VISITOR_FILES_A_DAY = 2000;

    public static final String VISITOR_FILES_FULL = "Too many downloads were made today; please try again tomorrow, or contact antweb@antweb.org about API access.";

    /**
     * "/20261222-visitor-countryName_Madagascar-formicinaecamponotus.txt": the file of a taxon page's Download for
     * a visitor without a login. The day (yyyyMMdd, the server's date), the scope of the page (Overview.getParams():
     * "countryName=Madagascar", "adm1Name=Central&countryName=Kenya", "project=allantwebants") and the taxon; no
     * time, no random part, nothing of the session: every visitor who asks for the same file on a day gets this one.
     */
    public static String visitorFileName(String day, String scope, String taxonName) {
        return "/" + day + "-visitor-" + fileNamePart(scope) + "-" + fileNamePart(taxonName) + ".txt";
    }

    /** Is this file name (without a folder) a visitor's file of that day? Not a file still being written (tempFileName). */
    public static boolean isVisitorFileOf(String fileName, String day) {
        return fileName != null && day != null && fileName.startsWith(day + "-visitor-") && fileName.endsWith(".txt");
    }

    /** The file exists and was written today (startOfToday: the first millisecond of the server's day): serve it again. */
    public static boolean visitorFileReusable(boolean isFile, long lastModified, long startOfToday) {
        return isFile && lastModified >= startOfToday;
    }

    /**
     * The name a file is written under until it is complete ("/tmp-<token>-<name>"), then moved to its own name, so
     * that no request serves half a file. Ends in .txt: the cleanup of the folder removes one left behind.
     */
    public static String tempFileName(String fileName, String token) {
        return "/tmp-" + token + "-" + (fileName.startsWith("/") ? fileName.substring(1) : fileName);
    }

    /** Visitor files of that day in the folder (0 for a folder that does not exist). */
    public static int countVisitorFiles(File dir, String day) {
        String[] names = dir.list();
        if (names == null) return 0;
        int n = 0;
        for (String name : names) if (isVisitorFileOf(name, day)) n++;
        return n;
    }

    /** True when no further visitor file is written today. */
    public static boolean visitorFilesFull(int visitorFilesToday) {
        return visitorFilesToday >= MAX_VISITOR_FILES_A_DAY;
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
