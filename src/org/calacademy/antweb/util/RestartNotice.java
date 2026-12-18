package org.calacademy.antweb.util;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.sql.Connection;
import java.util.Timer;
import java.util.TimerTask;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;

/**
 * The email after bin/reboot_checker.sh restarted AntWeb because it gave no answer (2026-12-18). On that morning
 * production hung from 05:15 to 05:42 while the /mnt/antweb mount stalled, and nothing restarted it. The script now
 * restarts the container after three empty answers in a row (15 minutes) and leaves one line in
 * logs/web/restart-notice.txt (the container's web/log, not served). The host cannot send mail, so the application
 * reads that line a minute after it starts, emails antweb@antweb.org (forwarded to Brian), adds an admin alert and a
 * compute.log line, and removes the file. Test: RestartNoticeTest; the script: tests/unit/test_reboot_checker.py.
 */
public final class RestartNotice {

    private static final Log s_log = LogFactory.getLog(RestartNotice.class);

    public static final String FILE = "restart-notice.txt";
    public static final int MAX_CHARS = 500;
    static final long DELAY_MS = 60 * 1000;
    static final String TITLE = "Restart for no answer";

    private RestartNotice() {}

    /** The notice's text (cut to MAX_CHARS), removing the file; null when there is none. A link is never read. */
    public static String take(File f) {
        try {
            if (!Files.isRegularFile(f.toPath(), LinkOption.NOFOLLOW_LINKS)) return null;
            byte[] b = Files.readAllBytes(f.toPath());
            Files.deleteIfExists(f.toPath());
            String text = new String(b, StandardCharsets.UTF_8).trim();
            if (text.length() > MAX_CHARS) text = text.substring(0, MAX_CHARS);
            return text;
        } catch (Exception e) {
            s_log.warn("take() e:" + e);
            return null;
        }
    }

    public static String subject(String env) {
        return "AntWeb " + env + ": restarted automatically (no answer)";
    }

    public static String body(String notice, String env) {
        return "bin/reboot_checker.sh restarted AntWeb " + env + " because the application (three checks in a row) or"
            + " the storage mount /mnt/antweb (two checks in a row) gave no answer. It is up again now.\n\n"
            + "The script's note: " + notice + "\n\n"
            + "Why it hung is not known from this email: check the storage mount email (if any), rebootCheck.log and"
            + " compute.log. See docs/runbook.md, \"Restart checker and watchdog\".";
    }

    /** Reads the notice and, if there is one, records it and emails it. Never throws. */
    public static void check() {
        try {
            String notice = take(new File(LogMgr.getWebLogRoot(), FILE));
            if (notice == null) return;
            String env = AntwebProps.isStageMode() ? "staging" : "production";
            report(notice, env,
                () -> LogMgr.appendLog("compute.log", "  " + TITLE + ": " + notice, true),
                () -> {
                    try (Connection connection = DBUtilSimple.getDataSource().getConnection()) {
                        // One alert for every restart (at most two an hour), not one a week.
                        AdminAlertMgr.add(TITLE + ": " + notice, connection);
                    } catch (java.sql.SQLException e) {
                        throw new RuntimeException(e);
                    }
                },
                () -> Emailer.sendMail(AntwebUtil.getDevEmail(), subject(env), body(notice, env)));
        } catch (Exception e) {
            s_log.warn("check() e:" + e);
        }
    }

    /**
     * The three records of a restart, each on its own (review of #484): the compute.log line and the admin alert come
     * first, so a mail outage, likely after a network or storage incident, does not lose the record.
     */
    public static void report(String notice, String env, Runnable log, Runnable alert, Runnable email) {
        for (Runnable step : new Runnable[] {log, alert, email}) {
            try {
                step.run();
            } catch (RuntimeException e) {
                s_log.warn("report() " + env + " step failed e:" + e + " notice:" + notice);
            }
        }
    }

    /** Runs check() once, a minute after start-up (production and staging). */
    public static void start() {
        new Timer("RestartNotice", true).schedule(new TimerTask() {
            @Override public void run() { RestartNotice.check(); }
        }, DELAY_MS);
    }
}
