	package org.calacademy.antweb.util;

import java.io.*;
import java.util.Date;
import java.util.Calendar;

import jakarta.servlet.http.*;

import org.apache.struts.action.*;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;

import org.calacademy.antweb.*;
import org.calacademy.antweb.util.*;


/**
This get's called from the curate page as such:
  /schedule.do?action=run
  /schedule.do?action=run&num=1
  /schedule.do?action=run&num=3   // admin tasks
  
  
to kick off a long and complete computation. This method gets around the limit on 
database connection timeouts by breaking the task into chunks and having each chunk
be a executed sequentially in a separate web request.

The requested urls should perhaps be in utilData.do instead of here.
*/
public class Scheduler extends AntwebAction {

    public static final int LAUNCHTIME = 5; // 5 am. Referenced from SessionRequestFilter.

    // Read timeout for the utilData.do?action=set1..set5 self-calls below (#62). Each set
    // runs 10 to 50 minutes on production (see the timing comments in UtilDataAction),
    // far longer than HttpUtil.DEFAULT_READ_TIMEOUT_MS (5 min). With the default, set1
    // timed out every night from 2026-05-22 and set2..set5 were never requested
    // (compute.log: "Begin run 05:00:00 / End run 05:05:00").
    public static final int SET_READ_TIMEOUT_MS = 4 * 60 * 60 * 1000; // 4 hours

    // Restart after the full nightly run. Until 2026-10 the run always ended with
    // AntwebSystem.setIsRestart(true), and the host's reboot_checker.sh (every 5 minutes)
    // then restarted the container, around 8 AM. It is now off unless the server-only file
    // etc/scheduler.properties (~/antweb/etc/ on the host, gitignored; the container sees
    // /antweb/deploy/etc/) has the line  nightlyRestart=true . Read at the end of each run,
    // so a change needs no restart or deploy. The manual restart (utilData.do?action=setIsRestart),
    // the "stuck in set1" restart (SET1_STUCK_MINUTES) and the host's case#/watchdog restarts are unchanged.
    static final String CONFIG = "/antweb/deploy/etc/scheduler.properties";

    public static boolean isNightlyRestartOn() {
        return isNightlyRestartOn(new File(CONFIG));
    }

    public static boolean isNightlyRestartOn(File config) {
        if (config == null || !config.isFile()) return false;
        java.util.Properties p = new java.util.Properties();
        try (InputStream in = new FileInputStream(config)) {
            p.load(in);
        } catch (IOException e) {
            s_log.error("isNightlyRestartOn() could not read " + config + " e:" + e);
            return false;
        }
        return isOn(p.getProperty("nightlyRestart"));
    }

    public static boolean isOn(String value) {
        if (value == null) return false;
        String v = value.trim().toLowerCase();
        return "true".equals(v) || "on".equals(v) || "yes".equals(v) || "1".equals(v);
    }

    /** JVM heap use, for compute.log (the restart used to hide slow growth; watch it instead). */
    public static String memoryReport() {
        Runtime rt = Runtime.getRuntime();
        long mb = 1024L * 1024L;
        long used = (rt.totalMemory() - rt.freeMemory()) / mb;
        return "heap used:" + used + " MB committed:" + rt.totalMemory() / mb + " MB max:" + rt.maxMemory() / mb + " MB";
    }


    private static final Log s_log = LogFactory.getLog(Scheduler.class);

    static final java.util.Set<String> REMOVED_ACTIONS = java.util.Set.of("justLog");

    public ActionForward execute(ActionMapping mapping, ActionForm form,
            HttpServletRequest request, HttpServletResponse response) {

		// Removed sub-action (justLog, a test stub that ran nothing; 2026-10-19): 404 before anything else.
		if (REMOVED_ACTIONS.contains(String.valueOf(request.getParameter("action")))) {
			response.setStatus(HttpServletResponse.SC_NOT_FOUND);
			request.setAttribute("message", "action not found.");
			return mapping.findForward("message");
		}

		Login accessLogin = LoginMgr.getAccessLogin(request);
		if (accessLogin == null || !accessLogin.isAdmin()) {
   		    String message = "Scheduler can only be launched by administrative login";
			s_log.warn(message);
			request.setAttribute("message", message);
			return mapping.findForward("message");
		}
		ActionForward confirm = PostOnly.confirm(request, mapping, "Start the scheduled (nightly) tasks: " + request.getParameter("action"));
		if (confirm != null) return confirm;

        HttpSession session = request.getSession();
		UtilForm theForm = (UtilForm) form;
		String action = theForm.getAction();
		int num = theForm.getNum();
		String name = theForm.getName();
        String param = theForm.getParam();

        // if (!"allow".equals(param)) { // Being called from this class through a getUrl()...   }

        // Verify that the request is written as antweb:antweb.
        // Test: ls -al  /data/antweb/web/data/t.log
        //s_log.warn("execute() see test file here:/data/antweb/web/data/t.txt");
        //AntwebUtil.writeDataFile("t.log", "test");

		s_log.warn("execute() action:" + action + " num:" + num + " target:" + HttpUtil.getTarget(request));

        if (AntwebMgr.isServerInitializing()) {
            String message = "Scheduler failed because isInitializing:" + AntwebMgr.isServerInitializing();
            s_log.error("execute() " + message);
			request.setAttribute("message", message);
			return mapping.findForward("adminMessage");
		}

        // Started by an admin from a page: runs in the background (BackgroundJobs, 2026-10-20), the
        // answer is the job's status page. The nightly run (doAction() from SessionRequestFilter)
        // is not affected.
        BackgroundJobDb.setDataSource(getDataSource(request, "conPool"));
        final String runAction = action;
        final int runNum = num;
        String title = "Nightly " + (num > 0 ? "set " + num : "sets 1 to 5") + " (started by hand)";
        BackgroundJobs.Job job = new BackgroundJobs.Job(BackgroundJobs.DATA, "schedule:" + action + ":" + num, title,
            accessLogin.getId(), accessLogin.getName(), 0);
        BackgroundJobs.Submitted submitted = BackgroundJobs.get().submit(job, j -> {
            BackgroundJobs.step("Running " + (runNum > 0 ? "set " + runNum : "sets 1 to 5")
                + " (progress in compute.log, Server Status page).");
            String message = doAction(runAction, runNum);
            LogMgr.appendLog("admin.log", DateUtil.getFormatDateTimeStr() + " Scheduler complete. ");
            // The job keeps one plain sentence (JobSummary), not the pages utilData.do answered with: those are
            // whole AntWeb pages (header, search, footer), and the job page showed them inside itself (job 186).
            return message != null && message.startsWith("Scheduler ") && !message.startsWith("Scheduler FAILED") ? BackgroundJobs.Outcome.ok(Html.esc(JobSummary.scheduler(message)))
                : BackgroundJobs.Outcome.failed(Html.esc(JobSummary.isFullPage(message) ? JobSummary.scheduler(message) : message));
        });
        if (submitted.job == null) {
            request.setAttribute("message", Html.esc(submitted.refused));
            return mapping.findForward("adminMessage");
        }
        return new ActionForward("/jobStatus.do?id=" + submitted.job.getId() + (submitted.isNew ? "" : "&already=1"), true);
    }

    // True from the start to the end of a run of the sets (nightly or started by an admin). The
    // compute flag is briefly clear between two sets; jobs waiting in BackgroundJobs also check this.
    // Claimed with compareAndSet (2026-11-02): the check of the compute flag and the start of a run were two steps, so
    // a run started by an admin and the 05:00 run could both start and interleave their sets.
    private static final java.util.concurrent.atomic.AtomicBoolean s_running = new java.util.concurrent.atomic.AtomicBoolean(false);

    public static boolean isRunning() {
      return s_running.get();
    }

    /** True if this caller may start a run (none is running); it must then call endRun() when done. */
    public static boolean claimRun() {
      return s_running.compareAndSet(false, true);
    }

    public static void endRun() {
      s_running.set(false);
    }

    // Called from SessionRequestFilter
    public String doAction() {
      String value = doAction("run", 0); // Perform all
      return value;
    }

    public String doAction(String action, int num) {
    
        if (action == null) return "Null action";
        // Sets 1 to 5, or 0 for all: any other number ran nothing and was reported as completed.
        if ("run".equals(action) && (num < 0 || num > 5)) return "No set " + num + " (sets are 1 to 5, or 0 for all)";
    
		String message = "";

		int waitI = 0;
        while (!ServerStatusAction.isReady()) {
          ++waitI;
          int seconds = 10;
          int milliseconds = 1000;
          int waitTime = seconds * milliseconds;
		  if (!AntwebProps.isDevOrStageMode()) {
			  waitTime = 60 * waitTime;
		  }
		  s_log.warn("doAction() not ready to action:" + action + " num	:" + num + " because:" + ServerStatusAction.notReadyReason() + " waitTime:" + waitTime + ". waitI:" + waitI);
          try {            
            Thread.sleep(waitTime);
          } catch (InterruptedException e) {
            s_log.warn("doAction() e:" + e);          
          }
        }
				
		// A run already in progress keeps its flag and its code: checked before this run sets
		// or clears either (the finally block below is only for a run that started here).
		if (UtilDataAction.isInComputeProcess() || !claimRun()) {
		    String m = "Already in compute proceess:" + UtilDataAction.getIsInComputeProcess() + (isRunning() ? " (a run of the sets is going on)" : "");
			s_log.warn("doAction() " + m);
			LogMgr.appendLog("compute.log", m, true);
			return m;
		}

		// The Daily update page (DailyUpdate, 2026-11-07) records full runs only (all sets), never a set started by hand.
		boolean recorded = "run".equals(action) && num == 0;
		boolean reachedEnd = false;
		try {
		    UtilDataAction.setInComputeProcess(action);
		    if (recorded) DailyUpdate.beginRun();
			// One-time code for this run's calls to utilData.do, sent in a request header (SchedulerCall).
			java.util.Map<String, String> codeHeader = SchedulerCall.headers(AntwebUtil.getSecureCode());

            Object list = DBUtil.getOldConnectionList();
            if (list != null) s_log.warn("doAction() overdue resource:" + list);
		
		    LogMgr.appendLog("compute.log", "Begin " + action, true);

			// -------------- Full Computation ----------------

			if (action.equals("run")) {
			    String output = "";
				Date startTime = new Date();
			    String url = null;
				boolean set5Skipped = false;
				int currentSet = 0;
				String failure = null;
				try {
					int i = Math.max(num, 0);  // This will invoke one of them if num != 0, otherwise invokes all of them

					// if (AntwebProps.isDevMode()) i = 1;
					//s_log.warn("doAction() action:" + action + " i:" + i + " num:" + num);

					if (i == 0 || i == 1) {
						currentSet = 1;
						DailyUpdate.start("antcatImport");
						url = AntwebProps.getThisDomainApp() + "/utilData.do?action=set1&param=allow";
						output += runSet(currentSet, url, codeHeader);
					}
					if (i == 0 || i == 2) {
						currentSet = 2;
						DailyUpdate.start("set2");
						url = AntwebProps.getThisDomainApp() + "/utilData.do?action=set2&param=allow";
						output += runSet(currentSet, url, codeHeader);
					}
					if (i == 0 || i == 3) {
						currentSet = 3;
						DailyUpdate.start("set3");
						url = AntwebProps.getThisDomainApp() + "/utilData.do?action=set3&param=allow";
						output += runSet(currentSet, url, codeHeader);
					}
					if (i == 0 || i == 4) {
						currentSet = 4;
						DailyUpdate.start("set4");
						url = AntwebProps.getThisDomainApp() + "/utilData.do?action=set4&param=allow";
						output += runSet(currentSet, url, codeHeader);
						// After set 4 (its Not curated count fills place_specimen_name, which the lists read), on a
						// connection of its own; a failure here is logged and does not stop the run.
						runPlaceListTotals();
					}
					// set5 (object maps, reload all) needs more memory than staging's 4 GB droplet has:
					// skip it there in the nightly run (an admin can still request it by hand).
					if (i == 0 && AntwebProps.isStageMode()) {
						set5Skipped = true;
						DailyUpdate.skip("set5", "skipped on staging (memory)");
						s_log.warn("doAction() set5 skipped on staging (memory)");
						LogMgr.appendLog("compute.log", "  set5 skipped on staging (memory)", true);
					} else
					if (i == 0 || i == 5) {
						currentSet = 5;
						DailyUpdate.start("set5");
						url = AntwebProps.getThisDomainApp() + "/utilData.do?action=set5&param=allow&reload=all";
						output += runSet(currentSet, url, codeHeader);
					}
				} catch (AntwebException | IOException e) {
					failure = String.valueOf(e.getMessage() != null && e instanceof AntwebException ? e.getMessage() : e);
				}
				if (failure != null) {
					// Brian Fisher, 2026-10-27: a failed set stops the run. The remaining sets and the steps after
					// the run (statistics page, API counts, cache reload, count check) are skipped, compute.log says
					// FAILED and the administrators get an admin alert and an email.
					String line = failedLine(currentSet, failure, AntwebUtil.getMinsPassed(startTime));
					s_log.error("doAction() " + line + " url:" + HttpUtil.forLog(url));
					LogMgr.appendLog("compute.log", line, true);
					notifySetFailed(line);
					DailyUpdate.failRun(line, true);   // notifySetFailed sent the email
					return line;
				}
				message = "Scheduler " + Html.esc(action) + ":" + num + " completed in " + AntwebUtil.getMinsPassed(startTime) + ". ";
				s_log.warn("doAction() " + message);

				if (num == 0) {
				  // This was the full scheduled tasks, now completed.
				  // Daily: warn the administrators of a log over 1 GB or a disk over 85% (LogSizeCheck).
				  // Each step its own try: a failed step no longer skips the ones after it.
				  try (java.sql.Connection connection = DBUtilSimple.getDataSource().getConnection()) {
					try {
					  // Data extracts (dataExtract.do) older than 30 days are removed, and half-written ones, before the disk is measured.
					  LogMgr.appendLog("compute.log", "  " + DataExtractJob.dailyCleanup(), true);
					  DailyUpdate.start("logSizeCheck");
					  LogMgr.appendLog("compute.log", "  " + LogSizeCheck.run(connection), true);
					} catch (Exception e) {
					  s_log.warn("doAction() log size check e:" + e);
					}
					// The states whose box flags their own specimens (BoxCheck, 2026-11-18): read-only, a few seconds.
					try {
					  DailyUpdate.start("boxCheck");
					  LogMgr.appendLog("compute.log", "  " + BoxCheck.run(connection), true);
					} catch (Exception e) {
					  s_log.warn("doAction() box check e:" + e);
					}
					// CAS specimens of the last years without coordinates (CoordinatesCheck, 2027-01-02): read-only, one query.
					try {
					  DailyUpdate.start("coordinatesCheck");
					  LogMgr.appendLog("compute.log", "  " + CoordinatesCheck.run(connection), true);
					} catch (Exception e) {
					  s_log.warn("doAction() coordinates check e:" + e);
					}
					// The statistics page (statsPage.do): its tables are counted once a day, here, after the nightly numbers.
					try {
					  DailyUpdate.start("statsPage");
					  LogMgr.appendLog("compute.log", "  " + org.calacademy.antweb.StatsPageAction.recount(connection), true);
					} catch (Exception e) {
					  DailyUpdate.noteFailed("statsPage", String.valueOf(e));
					  s_log.error("doAction() statistics page recount e:" + e);
					  LogMgr.appendLog("compute.log", "  statistics page not recounted e:" + e, true);
					}
					// The API's /taxa counts (B11, 2026-10-26): copied from each name's Global row, after the nightly counts.
					try {
					  DailyUpdate.start("apiCounts");
					  LogMgr.appendLog("compute.log", "  " + org.calacademy.antweb.home.TaxonApiCountDb.copyGlobalCounts(connection), true);
					} catch (Exception e) {
					  DailyUpdate.noteFailed("apiCounts", String.valueOf(e));
					  s_log.error("doAction() API counts e:" + e);
					  LogMgr.appendLog("compute.log", "  API taxon counts not copied e:" + e, true);
					}
					// The weekly feedback digest (Feedback.runDigest, 2026-12-19): Mondays only; a few milliseconds otherwise.
					try {
					  DailyUpdate.start("feedbackDigest");
					  LogMgr.appendLog("compute.log", "  " + Feedback.runDigest(connection, java.time.LocalDate.now()), true);
					} catch (Exception e) {
					  s_log.warn("doAction() feedback digest e:" + e);
					}
				  } catch (Exception e) {
					s_log.warn("doAction() after-run steps e:" + e);
				  }
				  if (isNightlyRestartOn()) {
					s_log.warn("SET REBOOT TRUE");
					LogMgr.appendLog("compute.log", "Nightly restart requested (nightlyRestart=true in etc/scheduler.properties). " + memoryReport(), true);
				    AntwebSystem.setIsRestart(true);	// This will trigger a reboot within 5 minutes.
				    DailyUpdate.skip("cacheReload", "not needed: the nightly restart reloads the caches");
				    DailyUpdate.skip(DailyUpdate.COUNT_CHECK, "not run: the nightly restart is on");
				  } else {
					if (!set5Skipped) DailyUpdate.skip("cacheReload", "not needed: set 5 reloaded the caches");
					if (set5Skipped) {
					  DailyUpdate.start("cacheReload");
					  // set5 ends with AntwebMgr.populate(), which reloads every cache after the
					  // counts of sets 2 to 4. Where set5 is skipped (staging), the restart did that.
					  try (java.sql.Connection connection = DBUtilSimple.getDataSource().getConnection()) {
						AntwebMgr.populate(connection, true);
						LogMgr.appendLog("compute.log", "  caches reloaded (AntwebMgr.populate), as set5 was skipped", true);
					  } catch (Exception e) {
						DailyUpdate.noteFailed("cacheReload", String.valueOf(e));
						s_log.error("doAction() cache reload after the nightly run e:" + e);
						LogMgr.appendLog("compute.log", "  cache reload FAILED e:" + e, true);
					  }
					}
					s_log.warn("doAction() nightly restart skipped (off)");
					LogMgr.appendLog("compute.log", "Nightly restart skipped (off; nightlyRestart=true in etc/scheduler.properties turns it on). " + memoryReport(), true);
					// The daily count check (read-only, a background job: countCheck.do shows its report). It waits
					// until this run's flags are clear (BackgroundJobs gate), then checks the numbers just written.
					DailyUpdate.start(DailyUpdate.COUNT_CHECK);
					CountCheckJob.startAfterNightly();
				  }
				}

				reachedEnd = true;
				return message + " output:" + output;
		    }
		} finally {
		  // The run ends on the page now, or when its count check has finished (CountCheckJob.startAfterNightly).
		  if (recorded) DailyUpdate.schedulerFinished(reachedEnd);
		  endRun();
		  UtilDataAction.setInComputeProcess(null);

          AntwebUtil.resetSecureCode();

          LogMgr.appendLog("compute.log", "End " + action, true);
		}	          

        //this shouldn't happen in this example
        return "action:" + action + " not found.";
    }

    /** The answer utilData.do gives for a set it rolled back (UtilDataAction.handleException). */
    static final String SET_ROLLED_BACK = "Error. The work not yet saved was undone for action:";

    /**
     * Why a set failed, from utilData.do's answer to it, or null when it did not fail: an "Unexpected error" page,
     * or the set's own error (its work rolled back). Unit-tested in NightlySetFailureTest.
     */
    public static String setFailure(String setOutput) {
        if (setOutput == null) return "no answer";
        if (setOutput.contains("Unexpected error")) return "Unexpected error";
        int i = setOutput.indexOf(SET_ROLLED_BACK);
        if (i < 0) return null;
        String reason = setOutput.substring(i);
        int tag = reason.indexOf('<');
        if (tag > 0) reason = reason.substring(0, tag);
        reason = reason.trim();
        return reason.length() > 300 ? reason.substring(0, 300) + "..." : reason;
    }

    /** The compute.log line (also the run's answer) of a run stopped by a failed set. */
    public static String failedLine(int set, String reason, String minutes) {
        return "Scheduler FAILED in set " + set + " after " + minutes + ": " + reason
            + ". The remaining sets and the steps after the run were skipped.";
    }

    /** One set: its answer, or AntwebException when it failed (the run stops). */
    /**
     * The place pages' Subfamilies, Genera and Species: the rows of their lists in the default view (PlaceViewTotalDb,
     * "Place list totals counted"). Run by the nightly right after set 4, outside set 4's request (2026-11-06): it takes
     * about 40 minutes, and inside set 4 it kept set 4's connection past the long pool's 60 minutes
     * (unreturnedConnectionTimeout in struts-configDbAnt.xml), so c3p0 closed it ("No operations allowed after connection
     * closed"), set 4 failed and set 5 was skipped, on staging and production. A direct connection (DBUtilSimple, as the
     * steps after the run use) is not taken back by the pool. The compute flag is held, so no data job starts meanwhile.
     */
    static void runPlaceListTotals() {
        UtilDataAction.setInComputeProcess("placeViewTotals");
        DailyUpdate.start("placeListTotals");
        try (java.sql.Connection connection = DBUtilSimple.getDataSource().getConnection()) {
            String line = new org.calacademy.antweb.home.PlaceViewTotalDb(connection).fillAll();
            // its line is the step's message on the Daily update page, and tells a full count from a partial one
            // (DailyUpdateDb.usualSameDayKind; 2026-11-15); "FAILED for N places" ends the step as failed
            DailyUpdate.noteResult("placeListTotals", line);
            LogMgr.appendLog("compute.log", "  " + line, true);
        } catch (Exception e) {
            DailyUpdate.noteFailed("placeListTotals", String.valueOf(e));
            s_log.error("runPlaceListTotals() e:" + e);
            LogMgr.appendLog("compute.log", "  " + org.calacademy.antweb.home.PlaceViewTotalDb.LOG + ": FAILED (" + e + ")", true);
        } finally {
            UtilDataAction.setInComputeProcess(null);
        }
    }

    private static String runSet(int set, String url, java.util.Map<String, String> codeHeader) throws AntwebException, IOException {
        String setOutput = HttpUtil.fetchUrl(url, SET_READ_TIMEOUT_MS, codeHeader);
        String note = setOutput != null && setOutput.length() > 20 ? setOutput.substring(0, 20) : setOutput;
        s_log.warn("doAction() url:" + HttpUtil.forLog(url) + " " + note);
        String failure = setFailure(setOutput);
        if (failure != null) throw new AntwebException(failure);
        return setOutput;
    }

    /** Admin alert and email for a run stopped by a failed set. Never throws. */
    static void notifySetFailed(String line) {
        try (java.sql.Connection connection = DBUtilSimple.getDataSource().getConnection()) {
            AdminAlertMgr.add("Nightly: " + line, connection);
        } catch (Exception e) {
            s_log.warn("notifySetFailed() admin alert not added: " + e);
        }
        try {
            Emailer.sendMail(AntwebUtil.getDevEmail(), "AntWeb: tonight's nightly run stopped (a set failed)",
                line + "\n\nThe set stopped at its error: steps it had already committed (set 1: the AntCat import, the TaxonWorks upload, the name update) stay, the rest of the set was rolled back; the sets after it did not run, so tonight's counts"
                + " are not updated. Details: compute.log (Log Manager). The sets run again at the next nightly (05:00);"
                + " an admin can also start one set with /schedule.do?action=run&num=N.");
        } catch (Exception e) {
            s_log.warn("notifySetFailed() email not sent: " + e);
        }
    }

    // "Stuck in set1": set1 is still running long after it should have finished, and
    // AntwebSystem.isRestart() then asks the host (reboot_checker.sh) to restart the container.
    // Until 2026-10 this was "set1 still running at 6 AM", checked once, and the answer stayed
    // true until the restart. Since #114 set1 includes the TaxonWorks upload, which waits up to
    // 90 minutes for a fresh archive, so a normal set1 can run past 6 AM (WorldAnts about 12
    // minutes, the wait up to 90, then the upload itself). It now counts as stuck only after it
    // has been running SET1_STUCK_MINUTES (3.5 hours: 8:30 AM for the 5 AM run), is checked
    // each time the host asks (every 5 minutes), and stops counting the moment set1 ends.
    // A curator's or the TaxonWorks upload is never interrupted (AntwebSystem.isRestart), and
    // the Scheduler's own read timeout for a set (SET_READ_TIMEOUT_MS, 4 hours) is longer.
    public static final int SET1_STUCK_MINUTES = 210;

    public static boolean isStuckInSet1() {
      boolean stuck = isStuckInSet1(UtilDataAction.getIsInComputeProcess(),
          UtilDataAction.getInComputeProcessSince(), System.currentTimeMillis());
      if (stuck && !s_stuckLogged) {
        s_stuckLogged = true;
        s_log.error("isStuckInSet1() set1 running for more than " + SET1_STUCK_MINUTES + " minutes");
        LogMgr.appendLog("compute.log", "set1 still running after " + SET1_STUCK_MINUTES + " minutes: treated as stuck, container restart requested.", true);
      }
      if (!stuck) s_stuckLogged = false;
      return stuck;
	}
    private static volatile boolean s_stuckLogged = false;

    /** True if process is set1 and it started at least SET1_STUCK_MINUTES before now (times in ms). */
    public static boolean isStuckInSet1(String process, long since, long now) {
      if (process == null || !process.contains("set1") || since <= 0) return false;
      return now - since >= SET1_STUCK_MINUTES * 60L * 1000;
    }

	// Called from BrowseAction (via Check.adminTest). isStuckInSet1() is now evaluated when
	// asked; this only logs it once per stuck run.
	public static void set1Test() {
		isStuckInSet1();
	}
}

