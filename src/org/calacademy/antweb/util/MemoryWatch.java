package org.calacademy.antweb.util;

import java.io.File;
import java.lang.management.ManagementFactory;
import java.lang.management.MemoryPoolMXBean;
import java.lang.management.MemoryType;
import java.lang.management.MemoryUsage;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.sql.Connection;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Timer;
import java.util.TimerTask;

import javax.management.ObjectName;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;

/**
 * Early warning when AntWeb's memory fills up (2026-12-25). On 24 and 25 December production stopped answering three
 * times because maps were kept with every visit (VisitMemory), and nothing had said that memory was filling for hours.
 *
 * Every 5 minutes this reads how much of the long-term memory was still in use after Java last cleaned it up: what is
 * really kept, not what is waiting to be thrown away. From WARN_PERCENT on, in TIMES checks in a row, it writes
 * what fills the memory (the 60 kinds of object that take the most, web/log/memory-histogram-*.txt, admins only),
 * then a line in compute.log and an admin alert, and emails antweb@antweb.org: once, and again every 6 hours while it
 * lasts. Once an hour one line goes to memory.log, so that a slow rise can be read back over days.
 *
 * The histogram needs a full clean-up, during which the site pauses for a few seconds: only at a warning.
 * docs/runbook.md, "Memory warning". Test: MemoryWatchTest.
 */
public final class MemoryWatch {

    private static final Log s_log = LogFactory.getLog(MemoryWatch.class);

    static final String TITLE = "Memory warning";
    public static final int WARN_PERCENT = 80;
    public static final int TIMES = 3;
    static final long PERIOD_MS = 5L * 60 * 1000;
    static final long FIRST_DELAY_MS = 10L * 60 * 1000;             // the caches load first
    static final long REPEAT_MS = 6L * 60 * 60 * 1000;
    static final long LOG_MS = 60L * 60 * 1000;
    public static final int LINES = 60;
    static final int KEEP_FILES = 10;
    static final String FILE_START = "memory-histogram-";

    /** Counts the high readings; a warning is due at the TIMES-th in a row and every REPEAT_MS while they last. */
    public static final class Judge {
        private int high = 0;
        private long lastWarning = 0;

        /** True when a warning is due now. A reading of -1 (not known) changes nothing. */
        public boolean due(int percent, long now) {
            if (percent < 0) return false;
            if (percent < WARN_PERCENT) {
                high = 0;
                return false;
            }
            high++;
            if (high < TIMES) return false;
            if (high > TIMES && now - lastWarning < REPEAT_MS) return false;
            lastWarning = now;
            return true;
        }
    }

    private static final Judge s_judge = new Judge();
    private static long s_lastLog = 0;

    private MemoryWatch() {}

    /** The pool where Java keeps what lives long ("PS Old Gen", "G1 Old Gen", "Tenured Gen"); null when not found. */
    static MemoryPoolMXBean oldPool() {
        for (MemoryPoolMXBean pool : ManagementFactory.getMemoryPoolMXBeans()) {
            String name = pool.getName();
            if (pool.getType() == MemoryType.HEAP && (name.contains("Old Gen") || name.contains("Tenured"))) return pool;
        }
        return null;
    }

    /** used as a percentage of max; -1 when either is not known. */
    public static int percent(long used, long max) {
        return used < 0 || max <= 0 ? -1 : (int) (used * 100 / max);
    }

    /** What was still in use after the last clean-up, in percent; -1 when not known. */
    public static int keptPercent() {
        MemoryPoolMXBean pool = oldPool();
        MemoryUsage kept = pool == null ? null : pool.getCollectionUsage();
        return kept == null ? -1 : percent(kept.getUsed(), kept.getMax());
    }

    static String line() {
        MemoryPoolMXBean pool = oldPool();
        if (pool == null) return "long-term memory: not known";
        long mb = 1024 * 1024;
        MemoryUsage now = pool.getUsage(), kept = pool.getCollectionUsage();
        return "long-term memory: " + (now.getUsed() / mb) + " of " + (now.getMax() / mb) + " MB in use, "
            + (kept == null ? "not known" : kept.getUsed() / mb + " MB (" + keptPercent() + "%)") + " after the last clean-up";
    }

    /** The first lines of a histogram: heading and the biggest kinds of object. */
    public static String top(String histogram, int lines) {
        StringBuilder out = new StringBuilder();
        int n = 0;
        for (String s : histogram.split("\n")) {
            if (n++ >= lines + 3) break;    // three heading lines
            out.append(s).append("\n");
        }
        return out.toString();
    }

    /** What fills the memory, as "jcmd GC.class_histogram" lists it. */
    static String histogram() throws Exception {
        return (String) ManagementFactory.getPlatformMBeanServer().invoke(
            new ObjectName("com.sun.management:type=DiagnosticCommand"), "gcClassHistogram",
            new Object[] {new String[0]}, new String[] {String[].class.getName()});
    }

    /** How many objects of a class the histogram lists ("  12:   4330   103920  org.x.Map (module)"); 0 when none. */
    public static long count(String histogram, String className) {
        for (String s : histogram.split("\n")) {
            String[] w = s.trim().split("\\s+");
            if (w.length >= 4 && w[3].equals(className)) {
                try { return Long.parseLong(w[1]); } catch (NumberFormatException e) { return 0; }
            }
        }
        return 0;
    }

    /** What stays in memory of the visits: read by tests/e2e/test_memory_after_visits.py. */
    static String counts(String histogram) {
        return "Visits: " + count(histogram, "org.apache.catalina.session.StandardSession")
            + "; maps: " + count(histogram, "org.calacademy.antweb.Map")
            + "; specimens: " + count(histogram, "org.calacademy.antweb.Specimen");
    }

    /** The Server Status page's "What fills the memory" (administrators, a button): counts, state and the list. */
    public static String report() {
        try {
            String h = histogram();
            return "<h2>What fills the memory</h2><p id=\"memory-counts\">" + Html.esc(counts(h)) + "</p><p>" + Html.esc(line())
                + "</p><pre>" + Html.esc(top(h, LINES)) + "</pre>";
        } catch (Exception e) {
            s_log.warn("report() e:" + e);
            return "The list could not be made: " + Html.esc(e.toString());
        }
    }

    /** Writes text to a new file in dir and deletes the oldest ones beyond KEEP_FILES; the file's name. */
    public static String save(File dir, String text, long now) throws Exception {
        String name = FILE_START + new SimpleDateFormat("yyyyMMdd-HHmmss").format(new Date(now)) + ".txt";
        File[] old = dir.listFiles((d, n) -> n.startsWith(FILE_START) && n.endsWith(".txt"));
        if (old != null) {
            java.util.Arrays.sort(old);
            for (int i = 0; i <= old.length - KEEP_FILES; i++) Files.deleteIfExists(old[i].toPath());
        }
        File f = new File(dir, name);
        if (Files.exists(f.toPath(), LinkOption.NOFOLLOW_LINKS)) return name;
        Files.write(f.toPath(), text.getBytes(StandardCharsets.UTF_8), java.nio.file.StandardOpenOption.CREATE_NEW);
        return name;
    }

    public static String subject(String env) {
        return "AntWeb " + env + ": memory is filling up";
    }

    public static String body(String env, String line, String file, String top) {
        return "AntWeb " + env + " keeps more in memory than it should (" + WARN_PERCENT + "% or more in " + TIMES
            + " checks in a row). If this goes on the site gets slow and then stops answering; the restart checker"
            + " restarts it after 15 minutes without an answer.\n\n"
            + line + "\n\n"
            + "What takes the most (whole list: " + (file == null ? "not saved" : "web/log/" + file) + "):\n\n" + top + "\n"
            + "What to do: docs/runbook.md, \"Memory warning\".";
    }

    /** One check. Never throws. */
    static synchronized void run() {
        try {
            long now = System.currentTimeMillis();
            if (now - s_lastLog >= LOG_MS) {
                s_lastLog = now;
                LogMgr.appendLog("memory.log", line(), true);
            }
            if (!s_judge.due(keptPercent(), now)) return;
            String env = AntwebProps.isStageMode() ? "staging" : "production";
            String line = line();
            String file = null, top = "";
            try {
                String text = top(histogram(), LINES);
                top = top(text, 15);
                file = save(new File(LogMgr.getWebLogRoot()), line + "\n" + text, now);
            } catch (Exception e) {
                s_log.warn("run() histogram e:" + e);
            }
            // Saving the list cleaned the memory up: when that alone solved it, there is nothing to warn about.
            if (keptPercent() < WARN_PERCENT) return;
            String body = body(env, line, file, top);
            RestartNotice.report(line, env,
                () -> LogMgr.appendLog("compute.log", "  " + TITLE + ": " + line, true),
                () -> {
                    try (Connection connection = DBUtilSimple.getDataSource().getConnection()) {
                        AdminAlertMgr.addIfFresh(TITLE + ": " + line, TITLE, AdminAlertMgr.WEEK, connection);
                    } catch (java.sql.SQLException e) {
                        throw new RuntimeException(e);
                    }
                },
                () -> Emailer.sendMail(AntwebUtil.getDevEmail(), subject(env), body));
        } catch (Exception e) {
            s_log.warn("run() e:" + e);
        }
    }

    /** Starts the check (once, at start-up on production and staging). */
    public static void start() {
        new Timer("MemoryWatch", true).schedule(new TimerTask() {
            @Override public void run() { MemoryWatch.run(); }
        }, FIRST_DELAY_MS, PERIOD_MS);
    }
}
