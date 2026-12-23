package org.calacademy.antweb.util;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The generated download files: who may fetch one, and which the cleanup deletes (Brian Fisher, 23 Dec 2026: "a
 * generated download file can only be fetched by the logged-in user who made it, or by an administrator. When it
 * goes live, also delete the leftover generated files that visitors made on 22 and 23 December.").
 *
 * Two folders hold them, both served by address: web/data/specimenData (the Download of a taxon page,
 * SpecimenListAction: "<yyyyMMdd-HHmmss>-<login id>-<place>-<taxon>-<32 hex>.txt", written as "tmp-<32 hex>-<name>"
 * until complete; for two days also "<yyyyMMdd>-visitor-<place>-<taxon>.txt" for visitors) and web/data/search (the
 * old Download Data box, SearchListAction: "<yyyy-MM-dd HH:mm:ss>-<login id>-<32 hex>search.txt", before 2026-10-28
 * without the random part). The maker is the login id in the name; the 32 random hex characters keep a name from
 * being guessed, and DownloadFileFilter (web.xml) lets only the maker and administrators fetch it.
 *
 * Cleanup (cleanUp: at start-up, AppContextListener; at each download that writes a file; and by the same patterns
 * every night at 21:00, bin/clearDisk.py): generated files older than a day, and every visitor's file whatever its
 * age. Only names of these forms in these two folders; cached pages (AntwebCacheMgr, "<place>-<taxon>.txt") and
 * anything else stay. No database, no servlet. Tests: test/.../util/DownloadFilesTest.java,
 * tests/unit/test_downloads_need_login.py (the patterns here and in bin/clearDisk.py are the same).
 */
public final class DownloadFiles {

    private DownloadFiles() {}

    public static final String TAXON_DIR = "/web/data/specimenData";
    public static final String SEARCH_DIR = "/web/data/search";

    // The same four patterns are in bin/clearDisk.py (checked by tests/unit/test_downloads_need_login.py).
    public static final String USER_FILE = "^\\d{8}-\\d{6}-(\\d{1,9})-.*-[0-9a-f]{32}\\.txt$";
    public static final String SEARCH_FILE = "^\\d{4}-\\d\\d-\\d\\d \\d\\d:\\d\\d:\\d\\d-(\\d{1,9})-?(?:[0-9a-f]{32})?search\\.txt$";
    public static final String VISITOR_FILE = "^(?:tmp-[0-9a-f]{32}-)?\\d{8}-visitor-.*\\.txt$";
    public static final String TEMP_FILE = "^tmp-[0-9a-f]{32}-.*\\.txt$";

    private static final Pattern USER = Pattern.compile(USER_FILE);
    private static final Pattern SEARCH = Pattern.compile(SEARCH_FILE);
    private static final Pattern VISITOR = Pattern.compile(VISITOR_FILE);
    private static final Pattern TEMP = Pattern.compile(TEMP_FILE);

    /** Files are kept a day: long enough to fetch, and the folders do not grow. */
    public static final long KEEP_MILLIS = 24L * 60 * 60 * 1000;

    public static final String REFUSED = "This download file was made by another login. Please make the download again from the page.";

    private static boolean plain(String name) {
        return name != null && !name.isEmpty() && name.indexOf('/') < 0 && name.indexOf('\\') < 0 && !name.contains("..");
    }

    /** The login id in the name of a complete generated file of this folder; 0 when the name gives none. */
    public static int makerOf(String dir, String name) {
        if (!plain(name)) return 0;
        Matcher m = TAXON_DIR.equals(dir) ? USER.matcher(name) : SEARCH_DIR.equals(dir) ? SEARCH.matcher(name) : null;
        if (m == null || !m.matches()) return 0;
        return Integer.parseInt(m.group(1));
    }

    /** Who fetches a file: the login that made it, and administrators (also a file of no login). */
    public static boolean mayFetch(int makerId, int loginId, boolean isAdmin) {
        if (isAdmin) return true;
        return makerId > 0 && makerId == loginId;
    }

    /** A file a visitor's download wrote (22 and 23 Dec 2026), complete or left half written. */
    public static boolean isVisitorFile(String dir, String name) {
        return TAXON_DIR.equals(dir) && plain(name) && VISITOR.matcher(name).matches();
    }

    /** A generated download file of this folder, by its name. */
    public static boolean isGenerated(String dir, String name) {
        if (!plain(name)) return false;
        if (TAXON_DIR.equals(dir)) return USER.matcher(name).matches() || VISITOR.matcher(name).matches() || TEMP.matcher(name).matches();
        if (SEARCH_DIR.equals(dir)) return SEARCH.matcher(name).matches();
        return false;
    }

    /** What the cleanup deletes: a generated file older than the cutoff, and a visitor's file whatever its age. */
    public static boolean deletes(String dir, String name, long lastModified, long cutoffMillis) {
        if (!isGenerated(dir, name)) return false;
        return isVisitorFile(dir, name) || lastModified < cutoffMillis;
    }

    /** Cleans both folders under the document root; the number of files deleted. Never a link, never a folder. */
    public static int cleanUp(File docRoot, long nowMillis) {
        int removed = 0;
        for (String dir : new String[] {TAXON_DIR, SEARCH_DIR}) {
            File[] files = new File(docRoot, dir.substring(1)).listFiles();
            if (files == null) continue;
            for (File f : files) {
                if (!Files.isRegularFile(f.toPath(), LinkOption.NOFOLLOW_LINKS)) continue;
                if (!deletes(dir, f.getName(), f.lastModified(), nowMillis - KEEP_MILLIS)) continue;
                try {
                    Files.delete(f.toPath());
                    removed++;
                } catch (IOException e) {
                    // left for the next run
                }
            }
        }
        return removed;
    }
}
