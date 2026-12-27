package org.calacademy.antweb.util;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.apache.struts.action.Action;
import org.apache.struts.action.ActionForm;
import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionMapping;
import org.calacademy.antweb.*;
import org.calacademy.antweb.curate.OperationDetails;
import org.calacademy.antweb.curate.speciesList.SpeciesListUploader;
import org.calacademy.antweb.geolocale.Geolocale;
import org.calacademy.antweb.home.*;
import org.calacademy.antweb.search.AdvancedSearchAction;
import org.calacademy.antweb.search.Output;
import org.calacademy.antweb.search.ResultRank;
import org.calacademy.antweb.search.SearchAction;
import org.calacademy.antweb.upload.UploadDetails;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import javax.sql.DataSource;
import java.io.IOException;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.List;

/*
// Requests look something like:  
   https://www.antweb.org/utilData.do?action=deleteConflictedDefaultImages
*/

public class UtilDataAction extends AntwebAction {

    private static final Log s_log = LogFactory.getLog(UtilDataAction.class);

    private static volatile String m_inComputeProcess;   // volatile: read without the lock (isInComputeProcess)
    private static volatile long m_inComputeProcessSince = 0; // when m_inComputeProcess was set (ms), 0 if none

    // Every sub-action utilData.do handles. Anything else is answered with 404 before any other check
    // (cleanup batch 3 removed 30 unused, duplicate, test and retired jobs). 2026-10-19: the three
    // taxon count crawls are part of each page's Recalculate, testGeolocaleTaxonParentage is the
    // preview step of fixGeolocaleTaxonParentage, taxaOutsideOfNativeBioregion is a report
    // (query.do?action=taxaOutsideOfNativeBioregion).
    static final java.util.Set<String> ACTIONS = java.util.Set.of(
        "set1", "set2", "set3", "set4", "set5", "taxonWorksNightly",
        "worldantsFetchAndReload", "worldantsReload", "taxonFinish", "dataCleanup", "restoreParkedTaxonSets",
        "specimenNameUpdate", "specimenNameUpdatePreview",
        "generateGeolocaleTaxaFromSpecimens", "geolocaleCountCrawl", "geolocaleTaxonFix",
        "fixGeolocaleTaxonParentage", "updateGeolocaleParentHierarchy",
        "projectCountCrawl", "populateMuseum", "populateBioregion", "updateTaxonSets", "crawlForType",
        "imageCountCrawl", "placeImageCounts", "placeImageCountCompare", "placeGenusCuration", "placeViewTotals", "imagingProgress", "distributionOutliers", "deleteConflictedDefaultImages", "genObjectMaps", "cleanupSpeciesListProxyRecords",
        "verifyProjTaxon", "regenerateAllAntweb", "runCountCrawls", "countReport",
        "genGoogleMapFunction", "delGoogleMapFunction", "genGroupObjectMaps",
        "calcCaste", "setIsRestart", "siteWarning", "genRecentContent");

    // Started by an admin from a page, a data job runs in the background (BackgroundJobs) and the
    // page answers at once with its status page (jobStatus.do), since 2026-10-20. These few stay
    // in the request: they are quick, or (fixGeolocaleTaxonParentage) their answer is a page with
    // a second button. The Scheduler's own calls (nightly run) always stay in the request.
    static final java.util.Set<String> IN_REQUEST = java.util.Set.of(
        "siteWarning", "setIsRestart", "fixGeolocaleTaxonParentage");

    public static boolean runsInBackground(String action, boolean isScheduler) {
        return !isScheduler && action != null && ACTIONS.contains(action) && !IN_REQUEST.contains(action);
    }


    /** The question of the confirmation page in plain words where a place page links to the job; else its name. */
    static String question(String action, int num, String country) {
        Geolocale place = num > 0 && country == null ?   // the job goes by the country when the address has one
             GeolocaleMgr.getGeolocale(num) : null;
        if (place != null && "genGoogleMapFunction".equals(action)) return "Draw the map of " + place.getName() + " again from today's specimens.";
        if (place != null && "delGoogleMapFunction".equals(action)) return "Clear the stored map of " + place.getName() + ".";
        return "Run data job: " + action;
    }

    public ActionForward execute(ActionMapping mapping, ActionForm form,
        HttpServletRequest request, HttpServletResponse response) {
                         
        HttpSession session = request.getSession();                
        HttpUtil.setUtf8(request, response); 
        
        Connection connection = null;
        
		UtilForm theForm = (UtilForm) form;
		String action = theForm.getAction();

        Login accessLogin = LoginMgr.getAccessLogin(request);
        Group accessGroup = GroupMgr.getAccessGroup(request);

        /*
          Indication of reloading of Manager objects can happen in the request with:
             example: &reload=geolocale
          Or it can just happen in 
        */        
        String reload = theForm.getReload();

        //ActionForward a = Check.init(Check.TAXON, request, mapping); if (a != null) return a;

        boolean isAllow = "allow".equals(theForm.getParam()); // Used by scheduler.

        String loginName = "Undefined";
        if (isAllow) loginName = "Scheduler";
        if (accessLogin != null) loginName = accessLogin.getName();

        String message = null;

        if (action == null || !ACTIONS.contains(action)) {
            response.setStatus(HttpServletResponse.SC_NOT_FOUND);
            request.setAttribute("message", "action not found:" + Html.esc(action));
            return mapping.findForward("message");
        }

        // Data jobs change or recompute data: administrators only, or the scheduler
        // (which passes the one-time secureCode). "param=allow" alone is not enough.
        boolean isAdmin = accessLogin != null && accessLogin.isAdmin();
        // The code comes in a request header from the container itself (SchedulerCall); a code in the URL is refused.
        boolean isScheduler = SchedulerCall.isScheduler(request);
        if (!isAdmin && !isScheduler) {
            s_log.warn("execute() refused action:" + action + " for " + loginName + " target:" + HttpUtil.getTarget(request));
            ActionForward denied = LoginMgr.mustBeAdmin(request, mapping);
            return denied != null ? denied : mapping.findForward("notLoggedIn");
        }
        // From a browser, a job runs only by POST (CSRF-checked); a GET link shows a Run button.
        // The Scheduler's own GET calls carry the secureCode and go straight through.
        if (!isScheduler) {
            ActionForward confirm = PostOnly.confirm(request, mapping, question(action, theForm.getNum(), theForm.getParam()));
            if (confirm != null) return confirm;
        }

        // Being called from a getUrl() by Schedule.do, Scheduler.java.
        if (!isAllow) { 

          List<String> needNothingInit = new ArrayList<>(Arrays.asList("delGoogleMapFunction", "genGoogleMapFunction", "genObjectMaps"
                  , "genGroupObjectMaps"
                  , "populateBioregion", "siteWarning"));
          List<String> needTaxonInit = new ArrayList<>(List.of("worldantsReload"));

          if (needNothingInit.contains(action)) { 
            // do nothing.
          } else
          if (needTaxonInit.contains(action)) { 
            ActionForward a = Check.init(Check.TAXON, request, mapping); if (a != null) return a;
          }    

          if (accessGroup == null) {
              message = "Not Logged in";
          }
        }

        // A data job started by hand while another one runs (for example during the nightly
        // run) would overwrite the shared compute flag and clear it when it ends: refused.
        // The Scheduler's own calls are part of the running job and go through.
        if (message == null && !isScheduler && isInComputeProcess()) {
            message = "Another data job is running (" + Html.esc(getIsInComputeProcess()) + "). Please try again when it has finished.";
        }
        // Between two sets of the nightly run the flag is clear for a moment (each set clears it when it ends):
        // a job started then would run beside the next set.
        if (message == null && !isScheduler && Scheduler.isRunning()) {
            message = "The nightly run is working. Please try again when it has finished.";
        }

        if (message == null && runsInBackground(action, isScheduler)) {
            return submitDataJob(action, theForm, accessLogin, accessGroup, loginName, request, mapping);
        }

        // A job run in the request by an admin claims the compute flag (a background job may have claimed it since the
        // check above) and later clears only its own claim. The Scheduler's sets take it over from the run.
        if (message == null && !isScheduler && !claimComputeProcess(action)) {
            message = "Another data job is running (" + Html.esc(getIsInComputeProcess()) + "). Please try again when it has finished.";
        }

        if (message == null) {
            String dbMethodName = DBUtil.getDbMethodName("UtilDataAction.execute()");
            try {
                if (isScheduler) UtilDataAction.setInComputeProcess(action);

                // The nightly downloads the AntCat file before set 1 takes its connection: it may try for up to an
                // hour (FetchRetry), and the long pool closes a connection held over 60 minutes (2026-10-25).
                if (isScheduler && "set1".equals(action)) SpeciesListUploader.prefetchWorldantsList();

                DataSource dataSource = getDataSource(request, "longConPool");
                connection = DBUtil.getConnection(dataSource, dbMethodName, HttpUtil.getTarget(request));
                connection.setAutoCommit(false);

                if (action != null) {

                    s_log.info("execute() " + form);

                    //if (AntwebProps.isDevMode()) throw new AntwebException("Test! XXX");

                    OperationDetails operationDetails = doAction(action, theForm, accessLogin, accessGroup, connection, request, mapping);

                    if (operationDetails instanceof UploadDetails) {
                        ((UploadDetails) operationDetails).finish(accessLogin, request, connection);
                    }

                    connection.commit();

                    ActionForward forward = operationDetails.findForward(mapping, request);
                    A.log("execute() action:" + action + " operationDetails:" + operationDetails + " forward:" + forward);
                    if (forward != null) return forward;
                }

                if (!isAllow) { // Scheduler will manage it's own reloading.
                    s_log.info("execute() AntwebMgr.reload: " + reload);
                    String t = AntwebMgr.reload(reload, true, connection);
                } else {
                    s_log.info("execute() AntwebMgr.reload NOT reloaded because allow.");
                }

                request.setAttribute("message", "action not found:" + Html.esc(action));
                return mapping.findForward("message");

            } catch (Exception e) {
                message = handleException(e, connection, action, loginName);
            } finally {
                if (isScheduler) UtilDataAction.setInComputeProcess(null); else releaseComputeProcess(action);
                DBUtil.close(connection, this, dbMethodName);
            }
        }
        request.setAttribute("message", message);
        return mapping.findForward("message");
    }

    /** Whether the nightly name update moved specimens to other names, so the Global counts must be rebuilt. */
    public static boolean globalRecountNeeded(org.calacademy.antweb.upload.SpecimenNameUpdate.Summary summary) {
        return summary != null && org.calacademy.antweb.upload.SpecimenNameUpdate.CHANGED.equals(summary.rowMode)
            && !summary.capped && summary.specimens > 0;
    }

    /**
     * Nightly set 1: the name update (SpecimenNameUpdate) with the setting in etc/name-update.properties.
     * Runs only if tonight's AntCat import succeeded. Its own commit and rollback: a failure here
     * does not undo the AntCat import or the TaxonWorks upload. Writes one line to compute.log.
     */
    static String nightlyNameUpdate(Connection connection, String worldantsMessage) {
        org.calacademy.antweb.upload.SpecimenNameUpdate.Settings settings = org.calacademy.antweb.upload.SpecimenNameUpdate.readSettings();
        String line;
        if (org.calacademy.antweb.upload.SpecimenNameUpdate.OFF.equals(settings.mode)) {
            line = "name update: off" + (settings.note != null ? " (" + settings.note + ")" : "");
        } else if (!"success".equals(worldantsMessage)) {
            line = "name update: skipped, tonight's AntCat import did not succeed (" + worldantsMessage + ")";
        } else {
            try {
                connection.commit();   // what set 1 did so far stays, whatever happens below
                org.calacademy.antweb.upload.SpecimenNameUpdate.Summary summary =
                    org.calacademy.antweb.upload.SpecimenNameUpdate.runLocked(connection, settings.mode, settings.maxChanges);
                connection.commit();
                line = summary.line();
                if (globalRecountNeeded(summary)) {
                    // The "Global" column (allantwebants) is rebuilt only by uploads; sets 2 to 5 skip it, so
                    // after the name update moved specimens it showed the old counts until the next upload
                    // (2026-10-21). Same rebuild as after an upload.
                    try {
                        new ProjTaxonDb(connection).regenerateAllAntweb();
                        connection.commit();
                        line += "; Global column recounted";
                    } catch (Exception e) {
                        try { connection.rollback(); } catch (SQLException e2) { s_log.error("nightlyNameUpdate() rollback e:" + e2); }
                        s_log.error("nightlyNameUpdate() Global recount e:" + e);
                        line += "; Global column NOT recounted (" + e + ")";
                    }
                }
            } catch (Exception e) {
                try { connection.rollback(); } catch (SQLException e2) { s_log.error("nightlyNameUpdate() rollback e:" + e2); }
                s_log.error("nightlyNameUpdate() e:" + e);
                line = "name update: FAILED, nothing changed (" + e + ")";
            }
        }
        LogMgr.appendLog("compute.log", "  " + line, true);
        return line;
    }

    /**
     * The Global column (allantwebants): rows counted, then the project's totals (B65). One line for compute.log.
     * What set 2 did before (the clean-up) is committed first: a failure here rolls back only this recount
     * (it rolled back the whole clean-up). The rows' counts start at 0, as for the curated projects
     * (ProjTaxonCountDb.RESET_SQL): the crawl writes only rows it finds, so a genus row whose species rows the
     * clean-up deleted kept its old Species number.
     */
    static String recountGlobal(Connection connection) {
        long start = System.currentTimeMillis();
        String line;
        try {
            connection.commit();
            try (java.sql.PreparedStatement stmt = connection.prepareStatement(ProjTaxonCountDb.RESET_SQL)) {
                stmt.setString(1, Project.ALLANTWEBANTS);
                stmt.executeUpdate();
            }
            new ProjTaxonCountDb(connection).childrenCountCrawl(Project.ALLANTWEBANTS);
            new ProjectDb(connection).updateCounts(Project.ALLANTWEBANTS);
            connection.commit();
            line = "Global column recounted after the clean-up in " + (System.currentTimeMillis() - start) / 1000 + " s";
        } catch (Exception e) {
            try { connection.rollback(); } catch (SQLException e2) { s_log.error("recountGlobal() rollback e:" + e2); }
            s_log.error("recountGlobal() e:" + e);
            line = "Global column NOT recounted after the clean-up (" + e + ")";
        }
        LogMgr.appendLog("compute.log", "  " + line, true);
        return line;
    }

    /**
     * Set 2's clean-up of the project lists (ProjTaxonDb.cleanupLists), with its own commit and rollback, as the two
     * recounts after it. What set 2 did before (the data clean-up) is committed first: a deadlock in here makes the
     * database roll back the whole open transaction, which was the data clean-up's work too. When one of the two
     * clean-ups met an error, what this step removed is rolled back (after a deadlock the database has undone part of
     * it already, so the line could not say truly which rows are gone) and the line says so; the lists are then as
     * before, the counts that follow count them as they are, and the next daily update cleans them. One line for
     * compute.log: ProjTaxonDb.cleanupLists' own, or "Project lists cleaned: NOT done, no row removed (...)".
     */
    public static String cleanProjectLists(Connection connection) {
        String line;
        try {
            connection.commit();
            ProjTaxonDb lists = new ProjTaxonDb(connection);
            line = lists.cleanupLists();
            if (lists.cleanupFailed()) {
                connection.rollback();
                line = ProjTaxonDb.CLEANUP_LOG + ": NOT done, no row removed (rolled back; the next daily update cleans the lists): "
                    + lists.cleanupErrorsText();
            } else {
                connection.commit();
            }
        } catch (Exception e) {
            try { connection.rollback(); } catch (SQLException e2) { s_log.error("cleanProjectLists() rollback e:" + e2); }
            s_log.error("cleanProjectLists() e:" + e);
            line = ProjTaxonDb.CLEANUP_LOG + ": NOT done, no row removed (" + e + ")";
        }
        LogMgr.appendLog("compute.log", "  " + line, true);
        return line;
    }

    /** Written to compute.log by set 2 when the AntCat list (worldants) was recounted; the count check's tests read it. */
    public static final String ANTCAT_LIST_RECOUNTED = "AntCat list (worldants) recounted after set 1";

    /**
     * The AntCat list (worldants): its rows' counts set to 0 and counted again from the specimens, each by the very name it
     * is filed under (worldants lists every AntCat name, synonyms too, so a synonym's specimens stay on the synonym's row;
     * PlaceTotals.synonymsToValid). Set 2, after the clean-up: the AntCat import counted it before the TaxonWorks upload
     * and the name update of set 1 changed specimens' names (count check 2026-10-29, list.global, 7 species). One line
     * for compute.log; what set 2 did before is committed first, a failure rolls back only this recount.
     */
    public static String recountAntCatList(Connection connection) {
        long start = System.currentTimeMillis();
        String line;
        try {
            connection.commit();
            new ProjTaxonCountDb(connection).recount(new Project(Project.WORLDANTS));
            connection.commit();
            line = ANTCAT_LIST_RECOUNTED + " in " + (System.currentTimeMillis() - start) / 1000 + " s";
        } catch (Exception e) {
            try { connection.rollback(); } catch (SQLException e2) { s_log.error("recountAntCatList() rollback e:" + e2); }
            s_log.error("recountAntCatList() e:" + e);
            line = "AntCat list (worldants) NOT recounted after set 1 (" + e + ")";
        }
        LogMgr.appendLog("compute.log", "  " + line, true);
        return line;
    }

    /**
     * Nightly set 1 (B36, docs/numbers.md): every ant species and subspecies of a counted status that is its own current
     * valid name and is identified to genus gets its genus row as parent, where that genus row exists
     * (TaxonParentDb.repair). No genus row is ever made (Brian Fisher, 2026-10-22): names whose genus has no row are
     * reported in the line, and valid ones (an AntCat import problem) in an admin alert, at most once a week.
     * Its own commit and rollback, like the name update. When it changed a row, the AntCat list (worldants, counted by
     * the import before this step) is recounted and the Global column (allantwebants) rebuilt, as after the name update
     * (sets 2 to 5 do neither). Writes one line to compute.log.
     */
    static String nightlyTaxonParents(Connection connection) {
        String line;
        try {
            connection.commit();   // what set 1 did so far stays, whatever happens below
            org.calacademy.antweb.home.TaxonParentDb.Result result = new org.calacademy.antweb.home.TaxonParentDb(connection).repair();
            connection.commit();
            line = result.line();
            if (result.alert() != null) {
                // Its own try: the repair is committed, and the recount below must run even if the alert fails.
                try {
                    AdminAlertMgr.addIfFresh(result.alert(), org.calacademy.antweb.home.TaxonParentDb.MISSING_VALID_ALERT, AdminAlertMgr.WEEK, connection);
                } catch (Exception e) {
                    s_log.error("nightlyTaxonParents() alert e:" + e);
                }
            }
            if (result.changed()) {
                try {
                    // the AntCat list (worldants) was counted by the import, before this step; sets 2 to 5 skip it
                    new ProjTaxonCountDb(connection).childrenCountCrawl(Project.WORLDANTS);
                    new ProjTaxonDb(connection).regenerateAllAntweb();
                    connection.commit();
                    line += "; AntCat list and Global column recounted";
                } catch (Exception e) {
                    try { connection.rollback(); } catch (SQLException e2) { s_log.error("nightlyTaxonParents() rollback e:" + e2); }
                    s_log.error("nightlyTaxonParents() recount e:" + e);
                    line += "; AntCat list and Global column NOT recounted (" + e + ")";
                }
            }
        } catch (Exception e) {
            try { connection.rollback(); } catch (SQLException e2) { s_log.error("nightlyTaxonParents() rollback e:" + e2); }
            s_log.error("nightlyTaxonParents() e:" + e);
            line = "taxon parents (B36): FAILED, nothing changed (" + e + ")";
        }
        LogMgr.appendLog("compute.log", "  " + line, true);
        return line;
    }

    /** A data job started from a page: runs in the background; the answer is a redirect to its status page. */
    private ActionForward submitDataJob(String action, UtilForm form, Login accessLogin, Group accessGroup, String loginName,
                                        HttpServletRequest request, ActionMapping mapping) {
        BackgroundJobDb.setDataSource(getDataSource(request, "conPool"));
        final DataSource dataSource = getDataSource(request, "longConPool");
        StringBuilder title = new StringBuilder("Data job: " + action);
        if (form.getNum() != 0) title.append(" num=").append(form.getNum());
        if (form.getName() != null && !form.getName().isEmpty()) title.append(" name=").append(form.getName());
        if (form.getCode() != null && !form.getCode().isEmpty()) title.append(" code=").append(form.getCode());
        if (form.getGroupId() != 0) title.append(" groupId=").append(form.getGroupId());
        BackgroundJobs.Job job = new BackgroundJobs.Job(BackgroundJobs.DATA, action, title.toString(),
            accessLogin == null ? 0 : accessLogin.getId(), loginName, 0);
        BackgroundJobs.Submitted submitted = BackgroundJobs.get().submit(job,
            j -> runDataJob(action, form, accessLogin, accessGroup, loginName, dataSource));
        if (submitted.job == null) {
            request.setAttribute("message", Html.esc(submitted.refused));
            return mapping.findForward("message");
        }
        s_log.warn("submitDataJob() job " + submitted.job.getId() + " " + title + " by " + loginName + (submitted.isNew ? "" : " (already queued)"));
        return new ActionForward("/jobStatus.do?id=" + submitted.job.getId() + (submitted.isNew ? "" : "&already=1"), true);
    }

    /** The work of a data job started from a page (what execute() does in the request). */
    private BackgroundJobs.Outcome runDataJob(String action, UtilForm form, Login accessLogin, Group accessGroup, String loginName,
                                              DataSource dataSource) throws Exception {
        // Not while the nightly run is working: between two of its sets the flag is clear for a moment.
        while (!claimNotDuringNightly(action)) {
            BackgroundJobs.step("Waiting for the nightly data update (or another data job) to finish. This job starts right after it.");
            Thread.sleep(5000);
        }
        BackgroundJobs.step("Running " + action + ".");
        Connection connection = null;
        String dbMethodName = DBUtil.getDbMethodName("UtilDataAction.runDataJob()");
        try {
            connection = DBUtil.getConnection(dataSource, dbMethodName);
            connection.setAutoCommit(false);
            OperationDetails operationDetails = doAction(action, form, accessLogin, accessGroup, connection, null, null);
            String link = null;
            if (operationDetails instanceof UploadDetails) {
                ((UploadDetails) operationDetails).finish(accessLogin, null, connection);
                link = org.calacademy.antweb.upload.SpecimenUploadJob.reportUrl((UploadDetails) operationDetails);
            }
            connection.commit();
            LogMgr.appendLog("admin.log", DateUtil.getFormatDateTimeStr() + " " + action + " (background) by " + loginName + " done");
            return BackgroundJobs.Outcome.ok(JobSummary.dataJob(operationDetails.getMessage()), link, "Report");
        } catch (Exception e) {
            return BackgroundJobs.Outcome.failed(handleException(e, connection, action, loginName));
        } finally {
            releaseComputeProcess(action);
            DBUtil.close(connection, this, dbMethodName);
        }
    }

    /**
     * The answer for a data job that failed (Scheduler.SET_ROLLED_BACK starts it). Until 2026-11-02 it said "No changes
     * made", but some steps commit part way (set 1 name update and taxon parents, set 2 Global and AntCat list
     * recounts, set 4 statistics): only the work after the last such step is undone.
     */
    public static String failureMessage(String action, String loginName, Exception e) {
        return Scheduler.SET_ROLLED_BACK + Html.esc(action) + " user:" + Html.esc(loginName) + " e:" + Html.esc(e)
            + " (steps of the job that save part way may have saved their part; see compute.log)";
    }

    private static String handleException(Exception e, Connection connection, String action, String loginName) {
        String message = failureMessage(action, loginName, e);
        s_log.error("handleException() " + message);
        if (e instanceof NullPointerException) s_log.error(AntwebUtil.getShortStackTrace(e));
        try {
            if (connection != null) connection.rollback();
        } catch (SQLException e2) {
            s_log.error("handleException() e2:" + e2 + " for action:" + action + " user:" + loginName);
            AntwebUtil.logStackTrace(e2);
        }
        return message;
    }

    private OperationDetails doAction(String action, UtilForm form, Login accessLogin, Group accessGroup, Connection connection, HttpServletRequest request, ActionMapping mapping) 
      throws AntwebException, IOException, SQLException {
      
        OperationDetails operationDetails = new OperationDetails(action);
        
		String message = null;
		// what a job for ONE place adds to its answer when the place's list totals could not be counted (finishOnePlace)
		String onePlaceNote = "";
		Date startTime = new Date();

        String param = form.getParam();
        String param2 = form.getParam2();
		int num = form.getNum();
		String name = form.getName();
		int groupId = form.getGroupId();
        String code = form.getCode();	
        String text = form.getText();	
        String taxonName = form.getTaxonName();
        String prop = form.getProp();

        boolean isAdmin = accessLogin != null && accessLogin.isAdmin();
        // request is null for a job run in the background (started by an admin).
        boolean isSecure = (request != null && SchedulerCall.isScheduler(request)) || isAdmin;
        
        s_log.info("doAction() " + action + " request:" + request + " isSecure:" + isSecure + " isAdmin:" + isAdmin);

        if (isSecure) {
            //Must be followed with the Count Crawls
            // dev: 11.68 mins  Or 24.98 mins? Prod: 11.23 mins. Dev2: 0.90 mins (presumably failure to access worldants file)
            if ("set1".equals(action)) {
                message = "set1 - ";
                OperationDetails worldants = doAction("worldantsFetchAndReload", form, accessLogin, accessGroup, connection, request, mapping);
                message += worldants;
                // The Daily update page (DailyUpdate): no-ops unless a full run is recorded.
                if (worldants == null || !"success".equals(worldants.getMessage())) {
                    DailyUpdate.noteFailed("antcatImport", "the AntCat import did not succeed: " + (worldants == null ? "no answer" : worldants.getMessage()));
                }
                if (worldants != null && "success".equals(worldants.getMessage())) {
                    // The e2e tests read this line: the bioregion lists were rebuilt with valid names only (2026-10-29),
                    // and the names described from an island that is its own country are on the island's list only (2026-11-12).
                    LogMgr.appendLog("compute.log", "  AntCat import done (" + org.calacademy.antweb.upload.SpeciesListUpload.BIOREGION_VALID_LOG + ")"
                        + " (" + org.calacademy.antweb.upload.AntcatLocality.ISLAND_LOG + "; "
                        + org.calacademy.antweb.upload.AntcatLocality.placesNotKnownLog(org.calacademy.antweb.upload.SpeciesListUpload.lastPlacesNotKnown()) + ")", true);
                }
                message += " " + doAction("taxonFinish", form, accessLogin, accessGroup, connection, request, mapping);
                // CAS specimens from TaxonWorks (GitHub #27). Does nothing without etc/taxonworks.properties.
                // Waits up to 30 minutes (Brian Fisher, 2026-10-24; was 90) for the archive TaxonWorks builds after this run's
                // request (see TaxonWorksNightly.run); usually a few minutes.
                DailyUpdate.start("taxonWorks");
                String taxonWorks = org.calacademy.antweb.upload.TaxonWorksNightly.run(connection, 30);
                DailyUpdate.noteResult("taxonWorks", taxonWorks);
                message += " taxonWorksNightly: " + taxonWorks;
                // Existing specimens follow AntCat name changes (etc/name-update.properties; off without it).
                // After the AntCat import and the TaxonWorks upload, before sets 2 to 5 rebuild lists and counts.
                DailyUpdate.start("nameUpdate");
                String nameUpdate = nightlyNameUpdate(connection, worldants == null ? null : worldants.getMessage());
                DailyUpdate.noteResult("nameUpdate", nameUpdate);
                message += " " + nameUpdate;
                // Every counted ant name has its genus as parent, so the genus rows of the lists count it (B36,
                // 2026-10-22). After the import, the upload and the name update; before sets 2 to 5 build the lists.
                DailyUpdate.start("set1Finish");
                String taxonParents = nightlyTaxonParents(connection);
                DailyUpdate.noteResult("set1Finish", taxonParents);
                message += " " + taxonParents;
                TaxonMgr.populate(connection, true, false);
            }

            // Dev: 31.50 mins and 25.75 mins. Prod: 43.93. Dev2: 26.87 mins
            if ("set2".equals(action)) {
                message = "set2 - ";
                message += doAction("dataCleanup", form, accessLogin, accessGroup, connection, request, mapping);
                // Project list rows that go once their children are gone (a genus row with neither a species row on the list
                // nor, on the AntWeb-wide list, a specimen: the rule of 2026-11-02; a proxy row of the Species List Tool
                // without children): removed here, after the data clean-up took its rows and
                // before anything counts a project list (the Global recount right below is the first). Until 2026-11-12
                // set 5 removed them, after sets 3 and 4 had stored the project totals and the statistics row, so the
                // count check found those numbers one or a few rows too high every day on production (staging skips
                // set 5 and never showed it). ProjTaxonDb.cleanupLists.
                // The line names taxa and, after an error, has the database's text: escaped for the job page (cleanProjectLists
                // writes it to compute.log as it is).
                message += " " + Html.esc(cleanProjectLists(connection));
                // The clean-up deletes list rows (morphospecies without specimens, names no longer in the taxon table) from every
                // project, the Global column (allantwebants) too, which the specimen upload had counted before it and nothing
                // recounts after it: its genus and subfamily rows then counted more rows than they have (count check 2026-10-27,
                // e.g. Leptogenys 631 species with 623 rows; finding B65). Recount it here, as the upload does.
                message += " " + recountGlobal(connection);
                // The AntCat list (worldants) is counted by the AntCat import, the first step of set 1, before the TaxonWorks
                // upload and the name update move specimens to other names; sets 2 to 5 skip it. Its species rows then held
                // more specimens than the name has (count check 2026-10-29, list.global: Camponotus buchneri 40, its
                // specimens and its synonyms' 33). Recount it here, after every step that moves specimens.
                message += " " + recountAntCatList(connection);
                message += " " + doAction("generateGeolocaleTaxaFromSpecimens", form, accessLogin, accessGroup, connection, request, mapping); // Prod: 12.30 mins
                // Synonym rows of the lists renamed to (or merged into) their current valid name BEFORE the counts
                // (2026-10-21). It ran only in set 3, after the geolocale and project totals: a merged synonym row
                // left its specimens in the total but not in any row, so Specimens was larger than the sum of the
                // species rows on every country, adm1, region and project (count check, place.totals.specimens).
                // Museum, bioregion and project lists are renamed in set 3, each just before it is counted (2026-10-22).
                message += " " + doAction("updateTaxonSets", form, accessLogin, accessGroup, connection, request, mapping);
                message += " " + doAction("geolocaleCountCrawl", form, accessLogin, accessGroup, connection, request, mapping); // Prod: 30.48 mins
                // geolocaleTaxonFix no longer runs here (2026-10-22). It rewrote the Species number of every genus row of the
                // countries and live adm1s AFTER the count, from every list row whose parent is the genus, of any status and
                // rank: US formicinaeformica showed 104 with an unavailable name, 103 is right (count check inv:list.genus).
                // The count (GeolocaleTaxonCountDb.childrenCountCrawl, same places) already writes every genus row by the
                // rule of the lists (species and subspecies of a counted status), after resetting the row. It stays
                // available as an admin job (utilData.do?action=geolocaleTaxonFix), now by the same rule.
                //GeolocaleMgr.populate(connection, true, false); // Unnecessary. We reload all in set5.
                // The e2e tests read this line: tonight's geolocale endemic flags follow the endemic rule of 2026-10-28,
                // and the country and adm1 lists have the genus rows of every specimen identified to genus (2026-10-29).
                LogMgr.appendLog("compute.log", "  Set 2 done (" + CountInvariants.ENDEMIC_RULE_LOG + "; "
                    + org.calacademy.antweb.home.GeolocaleTaxonDb.GENUS_ROWS_LOG + ")", true);
            }

            // dev: 7.05 mins. Prod: 14.52 mins. Dev2: 12.85
            if ("set3".equals(action)) {
                message = "set3 - ";
                message += " " + doAction("projectCountCrawl", form, accessLogin, accessGroup, connection, request, mapping);   // Prod: 0.67 mins
                message += " " + doAction("populateMuseum", form, accessLogin, accessGroup, connection, request, mapping);  // was 12.05 mins now 22.68 mins. Prod: 8.17
                message += " " + doAction("populateBioregion", form, accessLogin, accessGroup, connection, request, mapping); // was 6.80 mins. Now 15.63 mins. // Prod: 5.52 mins
                // The rename of synonym rows (updateTaxonSets) ran here, after the project, museum and bioregion counts and
                // totals, so their pages counted lists that changed afterwards (2026-10-22, museum AFRC: 14 valid species rows
                // not in its Species number). Each list is now renamed right before it is counted (ProjTaxonCountDb.recount,
                // MuseumDb.populate, BioregionDb.populate; geolocales in set 2); only the source column is updated here.
                message += " " + TaxonSetDb.updateTaxonSetSources(connection);
                // Upload groups: today's numbers of each group's specimens (Brian Fisher, 2026-10-22, Q13). The groups it
                // lists are those whose stored specimen count is above 0, as the end of yesterday's set 3 left it (below).
                message += " " + new GroupCountDb(connection).recountAll();
                message += " " + doAction("crawlForType", form, accessLogin, accessGroup, connection, request, mapping);
                // Every group's stored specimen count (ant_group.upload_specimens). Until 2026-11-11 only a group's own
                // upload wrote it, so any other change of a group's specimens left it stale and the count check reported
                // it every day (GroupDb.recountUploadSpecimens). The LAST statement of the set, right before its commit
                // (execute() and runDataJob() commit when doAction returns): the rows it changes are locked until the
                // commit, and an upload of such a group that ends meanwhile waits for them. Keep it last.
                String groupSpecimens = new GroupDb(connection).recountUploadSpecimens();
                LogMgr.appendLog("compute.log", "  " + groupSpecimens, true);
                message += " " + groupSpecimens;
                // The e2e tests read this line: tonight's bioregion endemic flags follow the endemic rule of 2026-10-28, and
                // every list (geolocales in set 2, projects, museums and bioregions here) got its missing parent rows before
                // it was counted (B76, 2026-11-03: org.calacademy.antweb.home.ParentRows).
                LogMgr.appendLog("compute.log", "  Set 3 done (" + CountInvariants.ENDEMIC_RULE_LOG + "; "
                    + org.calacademy.antweb.home.ParentRows.LOG + ")", true);
            }

            // dev: 6.58 mins. Prod: 15.17 mins. Dev2: 12.97
            if ("set4".equals(action)) {
                message = "set4 - ";
                // message += doAction("allCountCrawls", form, accessLogin, accessGroup, connection, request, mapping);
                message += doAction("imageCountCrawl", form, accessLogin, accessGroup, connection, request, mapping);
                // Images and imaged specimens of each place, from the image table (2026-10-20). After the
                // per-taxon image counts, so set 4 leaves every image number of the day in place.
                message += " " + doAction("placeImageCounts", form, accessLogin, accessGroup, connection, request, mapping);
                // The Not curated column of genus lists and the names collected in each place (2026-11-02,
                // PlaceGenusCurationDb): after sets 1 to 3 have uploaded, renamed and red-flagged the specimens. Its own try:
                // a failure costs the column (empty cells), never the rest of set 4.
                try {
                    connection.commit();
                    message += " " + doAction("placeGenusCuration", form, accessLogin, accessGroup, connection, request, mapping);
                } catch (Exception e) {
                    s_log.error("set4 placeGenusCuration e:" + e);
                    LogMgr.appendLog("compute.log", "  " + PlaceGenusCurationDb.LOG + ": failed (" + e + ")", true);
                    message += " not curated not counted (" + e + ")";
                }
                // The place pages' Genera and Species (PlaceViewTotalDb) are no longer counted here: since 2026-11-06 the
                // Scheduler counts them right after set 4, on a connection of its own (Scheduler.runPlaceListTotals). They
                // take about 40 minutes, and inside set 4 they kept its connection past the long pool's 60 minutes
                // (unreturnedConnectionTimeout): on 2026-11-06 set 4 failed on staging and production and set 5 was skipped.
                // Home page and statsPage numbers (2026-10-21): written only after specimen uploads, so images added
                // since were missing. Now also every night, after the image counts. Its own try: a failure here
                // must not stop set 4.
                try {
                    connection.commit();   // the image counts above stay, whatever happens below
                    new StatisticsDb(connection).populateStatistics("nightly", 0, "set4", AntwebProps.getDocRoot());
                    message += " statistics";
                } catch (Exception e) {
                    try { connection.rollback(); } catch (SQLException e2) { s_log.error("set4 statistics rollback e:" + e2); }
                    s_log.error("set4 populateStatistics() e:" + e);
                    message += " statistics not written (" + e + ")";
                }
                // The imaging progress page (Brian Fisher, 2026-11-08; ImagingProgressDb, imagingProgress.do): after the
                // statistics row, so its headline and the home page's species imaged are counted from the same data. Its
                // own step of the daily update and its own try: a failure costs that page's numbers, never the rest of set 4.
                DailyUpdate.start("imagingProgress");
                try {
                    connection.commit();
                    message += " " + doAction("imagingProgress", form, accessLogin, accessGroup, connection, request, mapping);
                } catch (Exception e) {
                    try { connection.rollback(); } catch (SQLException e2) { s_log.error("set4 imagingProgress rollback e:" + e2); }
                    s_log.error("set4 imagingProgress e:" + e);
                    DailyUpdate.noteFailed("imagingProgress", String.valueOf(e));
                    LogMgr.appendLog("compute.log", "  " + org.calacademy.antweb.home.ImagingProgressDb.LOG + ": FAILED (" + e + ")", true);
                    message += " imaging progress not counted (" + e + ")";
                }
                // countCheck.do reads this line: tonight's numbers follow the rules of 2026-10-21 (PlaceTotals).
                // Since 2026-10-27 also: the lists' Images are ant images (StatisticsDb.ANT_IMAGES_RULE_LOG; CountCheck).
                // Since 2026-10-28 also: the counting rules of 2026-10-28 (CountInvariants.COUNTING_RULES_LOG; docs/numbers.md section 5).
                // Since 2026-10-30 also: the genera and subfamilies rule of 2026-10-30 (CountInvariants.GENERA_RULE_LOG; sets 2 and 3 counted by it).
                // Since 2026-11-09 also: the adm1 rule of 2026-11-09 (B26 fixed: an adm1 by its country and name; CountInvariants.ADM1_RULE_LOG), and the image numbers above leave out red-flagged specimens (StatisticsDb.RED_FLAG_IMAGES_RULE_LOG).
                LogMgr.appendLog("compute.log", "  Set 4 done (" + CountInvariants.RULES_LOG + "; " + StatisticsDb.ANT_IMAGES_RULE_LOG
                    + "; " + CountInvariants.COUNTING_RULES_LOG + "; " + CountInvariants.GENERA_RULE_LOG + "; " + CountInvariants.ADM1_RULE_LOG + "; " + CountInvariants.PLACE_SPECIMENS_RULE_LOG
                    + "; " + StatisticsDb.RED_FLAG_IMAGES_RULE_LOG + ")", true);
                // place pages say that their stored numbers were counted since this server started (PlaceSpecimens, 2026-12-24)
                org.calacademy.antweb.home.PlaceSpecimens.dailyUpdateCounted();
                // message += " " + doAction("calcEndemic", form, accessLogin, accessGroup, connection, request, mapping);
                // message += " " + doAction("calcIntroduced", form, accessLogin, accessGroup, connection, request, mapping);
            }

            // dev: 15.22 mins. Prod: 50.98 mins. Dev2: 3.98 mins
            if ("set5".equals(action)) {
                message = "set5 - ";
                message += " " + doAction("deleteConflictedDefaultImages", form, accessLogin, accessGroup, connection, request, mapping);
                s_log.info("Done deleteConflictedDefaultImages. Starting genObjectMaps...");

                message += " " + doAction("genObjectMaps", form, accessLogin, accessGroup, connection, request, mapping); // Prod: 48.93 mins
                s_log.info("Done genObjectMaps.");

                // The two clean-ups of project lists (cleanupSpeciesListProxyRecords, verifyProjTaxon) ran here until
                // 2026-11-12, after the counts of sets 3 and 4; they are in set 2 now (ProjTaxonDb.cleanupLists). No step
                // of this set changes a table an earlier set counted: taxon_prop (default images), object_map, the caches.
                AntwebMgr.populate(connection, true);
            }

        }
		// ---------- Data Loading --------------------

		// Fetch the CAS TaxonWorks Darwin Core archive and upload it (GitHub #27).
		if (action.equals("taxonWorksNightly")) {
		  message = "taxonWorksNightly: " + org.calacademy.antweb.upload.TaxonWorksNightly.run(connection);
		}

		// 17.67 mins. success in 13.45 mins. success in 12.28 mins (after 1 constraint check removed).
		// success in 12.97 mins.		
		if (action.equals("worldantsFetchAndReload")) { 
		  // The nightly (set 1) uses the file downloaded before it took its connection (prefetchWorldantsList, up to an
		  // hour of tries) and alerts when there is none; an admin's run downloads once (FetchRetry).
		  boolean nightly = request != null && SchedulerCall.isScheduler(request);
		  operationDetails = new SpeciesListUploader(connection).worldantsFetchAndReload(nightly);

		  // UtilData.do?action=worldantsCount Feb2022
          new ProjTaxonCountDb(connection).childrenCountCrawl("worldants");

          LogMgr.appendLog("admin.log", DateUtil.getFormatDateTimeStr() + " worldantsFetchAndReload: " + operationDetails.getMessage());
		  
          ((UploadDetails) operationDetails).finish(accessLogin, request, connection);
    		  
          return operationDetails;		  
		}
		if (action.equals("worldantsReload")) {
		  operationDetails = new SpeciesListUploader(connection).worldantsReload();
		  if ("success".equals(operationDetails.getMessage())) message = "worldantsReload";		
		  LogMgr.appendLog("admin.log", DateUtil.getFormatDateTimeStr() + " worldantsReload: " + operationDetails.getMessage());
          s_log.debug("doAction() operationDetails:" + operationDetails + " message:" + operationDetails.getMessage());
          return operationDetails;
		}

        // 35 sec
		if (action.equals("taxonFinish")) { 
		  new TaxonDb(connection).setSubfamilyChartColor();
		  message = "taxonFinished";
		}

/*
        // The country and bioregion are included in worldants file. Set source (and links)
        // for these records (as they are most authoritative).
		if (action.equals("worldantsSource")) { 
		  (new GeolocaleTaxonDb(connection)).worldantsSource();
		  (new BioregionTaxonDb(connection)).worldantsSource();
		  message = "worldantsSource";
		}


		if (action.equals("plaziData")) {
		  PlaziDataAction plaziDataAction = new PlaziDataAction();                    
		  plaziDataAction.fetchPlaziData(connection);
          message = "Plazi Data fetched";
		}
*/
		if (action.equals("geolocaleTaxonFix")) {
		  GeolocaleTaxonDb geolocaleTaxonDb = new GeolocaleTaxonDb(connection);
		  String result = geolocaleTaxonDb.geolocaleTaxonFix();
		  message = result;
		}		

        // ---------------Overviews -------------------
			  	
		// Update to Current Valid Name.  3.77 mins.
		// Test if needed: http://localhost/antweb/util.do?action=curiousQuery&name=geolocaleTaxaNotUsingCurrentValidName	  	
 		if (action.equals("updateTaxonSets")) {
            message = TaxonSetDb.updateTaxonSetTaxonNames(connection); // works on all taxon sets.
            message += TaxonSetDb.updateTaxonSetSources(connection); // works on all taxon sets.
            jobLine("Taxon sets updated", message);
        }
		   
        // This should only need to be run once. No! Species list tool will not allow addition.
        // But could have a specimen removed from a specimen upload. Keep it in the scheduler.
		if (action.equals("dataCleanup")) {
		  // First put back curator list rows parked on an earlier night whose name exists again
		  // (set 1 has just reloaded the specimens), then clean up (which parks before deleting).
		  message = new CuratorTaxonSetDb(connection).restore();
		  // Blank names (Brian Fisher, 2026-10-29; BlankNameCleanup): the cleanups below deleted nothing while any
		  // specimen had no taxon name. Their blank-safe rules start after one run that only previews them in
		  // compute.log; the mode is decided once here for the whole clean-up.
		  boolean blankSafe = BlankNameCleanup.isOn();
		  message += BlankNameCleanup.preview(connection, CuratorTaxonSetDb.curatorSourceList(), blankSafe);
		  message += TaxonDb.deleteSpeciesWithoutSpecimenOrAntcatSource(connection, blankSafe);
		  message += TaxonDb.deleteGeneraWithoutSpecimenOrAntcatSource(connection, blankSafe);
          message += TaxonSetDb.dataCleanup(connection, blankSafe);
		  jobLine("Data cleanup done", message);
		}

		// The nightly name update by hand (admin, POST): specimenNameUpdate uses the setting in
		// etc/name-update.properties; specimenNameUpdatePreview always runs in report mode (the
		// "Preview now" button of the Name updates page). See org.calacademy.antweb.upload.SpecimenNameUpdate.
		if (action.equals("specimenNameUpdate") || action.equals("specimenNameUpdatePreview")) {
		  org.calacademy.antweb.upload.SpecimenNameUpdate.Settings settings = org.calacademy.antweb.upload.SpecimenNameUpdate.readSettings();
		  String mode = action.equals("specimenNameUpdatePreview") ? org.calacademy.antweb.upload.SpecimenNameUpdate.REPORT : settings.mode;
		  org.calacademy.antweb.upload.SpecimenNameUpdate.Summary summary =
		      org.calacademy.antweb.upload.SpecimenNameUpdate.runLocked(connection, mode, settings.maxChanges);
		  org.calacademy.antweb.upload.SpecimenNameUpdate.log(summary);
		  LogMgr.appendLog("admin.log", DateUtil.getFormatDateTimeStr() + " " + action + " by " + (accessLogin == null ? "scheduler" : accessLogin.getName()) + ": " + summary.line());
		  message = Html.esc(summary.line()) + "<br><br><a href='" + AntwebProps.getDomainApp() + "/nameUpdates.do'>Name update report</a>";
		}

		// Curator rows of region and project lists kept in taxon_set_parked (CuratorTaxonSetDb):
		// put back those whose name exists again. Also runs at the start of dataCleanup (nightly set 2).
		if (action.equals("restoreParkedTaxonSets")) {
		  message = new CuratorTaxonSetDb(connection).restore();
		}	

		/*
        if (action.equals("processLocalityNames")) {
            // DateUtil.runTests();
            SpecimenDb specimenDb = new SpecimenDb(connection);
            message = specimenDb.processLocalityNames();
        }
       */
		    		
		// ---- Geolocale ----------
		
		// 1.85 min
		//   Must come before the geolocale crawls
		if (action.equals("generateGeolocaleTaxaFromSpecimens")) {
		  message = new GeolocaleTaxonDb(connection).generateGeolocaleTaxaFromSpecimens();
		  message = "Finished Generate Geolocale Taxa From Specimens message:" + message;
		  jobLine("Geolocale taxa from specimens generated", message);
		}

		// Very fast. Run occasionally to get adm1s in line with hierarchy. Should be rare. Unnecessary.
		//if (action.equals("geolocaleTaxonCheckIntegrity")) {
		// Two steps: first a preview that only counts the missing parent records, then (apply=true,
		// a second button) the fix that deletes the proxy records and inserts the missing ones.
		if (action.equals("fixGeolocaleTaxonParentage")) {
		  if ("true".equals(request.getParameter("apply"))) {
		    message = new GeolocaleTaxonDb(connection).fixGeolocaleTaxonParentage();
		  } else {
		    message = parentagePreviewHtml(new GeolocaleTaxonDb(connection).testGeolocaleTaxonParentage(), request);
		  }
		}
		
		// Geolocale counts updated 6.30 mins	  
		if (action.equals("geolocaleCountCrawl")) {
		  int geolocaleId = form.getNum();
		  if (geolocaleId > 0) {
			new GeolocaleDb(connection).updateCounts(geolocaleId);
			onePlaceNote = finishOnePlace(connection, PlaceImageCountDb.GEOLOCALE, "" + geolocaleId, GeolocaleMgr.getGeolocale(geolocaleId));
		  } else {			    
            CountDb.s_isBulk = true;
            try {
			  new GeolocaleDb(connection).updateCounts();   // ~13.38 mins.
            } finally {
              CountDb.s_isBulk = false;
            }
		  }                 
		  message = "Updated Geolocale Counts. " + onePlaceNote;
		}

		if (action.equals("updateGeolocaleParentHierarchy")) {
		  // Geolocales form a hierarchy but we would also like to know region, subregion, country
		  // up the parent chain for any geolocale (not just parent). Easy enought in SQL to touch up
		  // region, subregion and country, but hard to get the subregion for adm1. Here we do that.
		  new GeolocaleDb(connection).updateGeolocaleParentHierarchy();
		  message = "Finished update Geolocale Parent Hierarchy";
		}		
		
			
		// ---- Bioregion ----------
		// Bioregion populated 1.93 mins
		// for instance: /utilData.do?action=populateBioregion&name=indomalaya  
		// 7 sec for afrotropical
		if (action.equals("populateBioregion")) {
		  String bioregion = form.getName();   // ex: Afrotropical		  
		  String appendStr = "";
		  if (bioregion != null) {
		    bioregion = Formatter.initCap(bioregion);
			appendStr += ":" + Html.esc(bioregion);
			new BioregionDb(connection).populate(bioregion);
			// populate(name) writes the bioregion's Images and Imaged specimens with queries that count red-flagged
			// specimens' images; the place's image recount writes them by the rule, as "Update statistics" does (2026-11-11)
			onePlaceNote = finishOnePlace(connection, PlaceImageCountDb.BIOREGION, bioregion, BioregionMgr.getBioregion(bioregion));
		  } else {
			new BioregionDb(connection).populate();
		  }
		  message = "Bioregion populated" + appendStr + onePlaceNote;
		}		  

        // ------ Museums ---------
		//Museum populated 7.22 mins
		if (action.equals("populateMuseum")) {
		  String museumCode = form.getCode();   
		  // ex: /utilData.do?action=populateMuseum&code=ZMHB finished in 4.07 mins
		  // JTLC, CASC

		  MuseumDb museumDb = new MuseumDb(connection);
		  String appendStr = "";
		  if (museumCode != null && !"".equals(museumCode) && MuseumMgr.getMuseum(museumCode) == null) {
			operationDetails.setMessage("Museum not found:" + Html.esc(museumCode));
			return operationDetails;
		  }
		  if (museumCode != null && !"".equals(museumCode)) {
			appendStr += ":" + Html.esc(museumCode);
			museumDb.populate(museumCode);
			// as the bioregion job: populate(code) counts red-flagged specimens' images; the image recount corrects it (2026-11-11)
			onePlaceNote = finishOnePlace(connection, PlaceImageCountDb.MUSEUM, museumCode, MuseumMgr.getMuseum(museumCode));
		  } else {
			museumDb.populate();
		  }
		  museumDb.updateMuseum();

		  message = "Museum populated" + appendStr + onePlaceNote;
		}

        // ------ Project ----------

		// Fast.  0.40 min.
		// http://localhost/antweb/utilData.do?action=updateProjectCounts&name=allantwebants
		if (action.equals("projectCountCrawl")) {
		  String projectName = form.getName();
		  String appendStr = "";
		  ProjectDb projectDb = new ProjectDb(connection);
		  // The list (proj_taxon counts) first, then the project totals, which sum the list's species rows
		  // (2026-10-21: the totals ran first and showed the day before's list counts every night).
		  if (projectName != null && ProjectMgr.getProject(projectName) == null) {
			operationDetails.setMessage("Project not found:" + Html.esc(projectName));
			return operationDetails;
		  }
		  if (projectName != null) {
			Project project = ProjectMgr.getProject(projectName);
			if (project != null && !Project.WORLDANTS.equals(projectName) && !Project.ALLANTWEBANTS.equals(projectName)) {
			  new ProjTaxonCountDb(connection).recount(project);
			}
			projectDb.updateCounts(projectName);
			onePlaceNote = finishOnePlace(connection, PlaceImageCountDb.PROJECT, projectName, project);
			appendStr += ":" + Html.esc(projectName);
		  } else {
			// The counts on the project species lists (proj_taxon), not only the project totals (2026-10).
			appendStr += " " + new ProjTaxonCountDb(connection).curatedProjectsCountCrawl();
			projectDb.updateCounts();
		  }
		  message = "Project" + appendStr + " counts updated" + onePlaceNote;
		}

		if (action.equals("regenerateAllAntweb")) {
            ProjTaxonDb projTaxonDb = new ProjTaxonDb(connection);
            projTaxonDb.regenerateAllAntweb();            // Proj_taxon records
            message = "All Antweb regenerated";
        }


        if (action.equals("runCountCrawls")) {
            ProjTaxonCountDb projTaxonCountDb = (new ProjTaxonCountDb(connection));
            projTaxonCountDb.childrenCountCrawl(); // Proj_taxon counts
		    //projTaxonDb.finishRegenerateAllAntweb();
		    //projTaxonDb.updateCounts("allantwebants");      // Project counts

		    BioregionTaxonCountDb bioregionTaxonCountDb = (new BioregionTaxonCountDb(connection));
		    bioregionTaxonCountDb.childrenCountCrawl();

   		    GeolocaleTaxonCountDb geolocaleTaxonCountDb = (new GeolocaleTaxonCountDb(connection));
		    geolocaleTaxonCountDb.childrenCountCrawl(num);

  		    MuseumTaxonCountDb museumTaxonCountDb = (new MuseumTaxonCountDb(connection));
		    museumTaxonCountDb.childrenCountCrawl();

            TaxonSetDb.updateTaxonSetSources(connection);

            message = "Count Crawls Ran";
		}


    // ---------- Count Crawls -------------------------

        // Don't just do worldants. Do all projects...
        // Added Mar2022 to fix missing worldant counts...
        // https://antweb-stg/utilData.do?action=geolocaleTaxonCountCrawl&num=392
        // Useful for debugging? Code to execute and get results or a particular count.
		if (action.equals("countReport")) {
		  GeolocaleTaxonCountDb geolocaleTaxonCountDb = new GeolocaleTaxonCountDb(connection);
          if (num == 0) {
            message = "countReport needs num (a geolocale id). Nothing was run.";
            s_log.info(message);
		  } else {
		    message = "Finished Geolocale Count Report (" + form.getNum() + ") " + geolocaleTaxonCountDb.countReport(num);
		  }
		}

		if (action.equals("imageCountCrawl")) {
		  ImageCountDb imageCountDb = new ImageCountDb(connection);
		  imageCountDb.imageCountCrawls();
		  message = "Finished Image Count Crawls";
		}

		// Images (all files, labels too), images per view and imaged specimens (an image of the ant,
		// not only of the label) of every place: PlaceImageCountDb. Nightly set 4. name=<type> does one
		// kind of place only (geolocale, bioregion, museum, project).
		if (action.equals("placeImageCounts")) {
		  PlaceImageCountDb placeImageCountDb = new PlaceImageCountDb(connection);
		  String type = form.getName();
		  if (type != null && java.util.Arrays.asList(PlaceImageCountDb.TYPES).contains(type)) {
		    message = "Place image counts: " + type + " " + placeImageCountDb.updateType(type) + " places with images";
		  } else {
		    message = placeImageCountDb.updateAll();
		  }
		  LogMgr.appendLog("compute.log", "  " + message, true);
		}

		// Proof that the place image counts from the imaged specimens (2026-11-11) are those of the old statements:
		// counts every place both ways and lists every place whose numbers differ (PlaceImageCountDb.compare). Writes
		// nothing to the site's tables; takes as long as the old step did (10 to 14 minutes). Admins:
		// utilData.do?action=placeImageCountCompare. One line in compute.log, the whole report on the job's page.
		if (action.equals("placeImageCountCompare")) {
		  PlaceImageCountDb.Comparison comparison = new PlaceImageCountDb(connection).compare();
		  LogMgr.appendLog("compute.log", "  " + comparison.summary(), true);
		  StringBuilder report = new StringBuilder();
		  for (String line : comparison.lines) report.append(report.length() > 0 ? "<br>" : "").append(Html.esc(line));
		  message = report.toString();
		}

		// The place pages' Genera and Species: the rows of their lists in the default view (Brian Fisher, 2026-11-04;
		// PlaceViewTotalDb). Nightly: after set 4 (Scheduler.runPlaceListTotals); admins: utilData.do?action=placeViewTotals
		// (the places whose data changed; &param=all: every place, 2026-11-09). Writes "Place list totals counted".
		if (action.equals("placeViewTotals")) {
		  org.calacademy.antweb.home.PlaceViewTotalDb placeViewTotalDb = new org.calacademy.antweb.home.PlaceViewTotalDb(connection);
		  message = "all".equals(param) ? placeViewTotalDb.fillAll(true) : placeViewTotalDb.fillAll();
		  LogMgr.appendLog("compute.log", "  " + message, true);
		}

		// The imaging progress page (Brian Fisher, 2026-11-08): valid living species and subspecies imaged by bioregion,
		// country, genus and museum (ImagingProgressDb, table imaging_progress). Daily update: set 4, after the statistics
		// row (step imagingProgress); admins: utilData.do?action=imagingProgress. Writes "Imaging progress counted: ...".
		if (action.equals("imagingProgress")) {
		  message = new org.calacademy.antweb.home.ImagingProgressDb(connection).fill();
		  LogMgr.appendLog("compute.log", "  " + message, true);
		  if (message.contains("FAILED")) DailyUpdate.noteFailed("imagingProgress", message);
		}

		// Species distribution outliers (Brian Fisher, proposal of 2026-12-11): the specimens of a valid ant species far
		// outside the species' other records (OutlierDb, table distribution_outlier). Not part of the daily update:
		// admins start it from distributionOutliers.do (utilData.do?action=distributionOutliers). Writes
		// "Distribution outliers counted: N specimens" to compute.log.
		if (action.equals("distributionOutliers")) {
		  long start = System.currentTimeMillis();
		  int n = new org.calacademy.antweb.home.OutlierDb(connection).fill();
		  message = org.calacademy.antweb.home.OutlierDb.LOG + ": " + n + " specimens in " + (System.currentTimeMillis() - start) / 1000 + " s";
		  LogMgr.appendLog("compute.log", "  " + message, true);
		}

		// The Not curated column of genus lists (Brian Fisher, 2026-11-02): per place and genus, the specimens collected
		// there whose name is not curated, and the names collected in each place (place_genus_curation,
		// place_specimen_name; PlaceGenusCurationDb). Nightly set 4; admins: utilData.do?action=placeGenusCuration
		// (name=country, adm1, museum or bioregion does one kind). Writes "Not curated counted: ..." to compute.log.
		if (action.equals("placeGenusCuration")) {
		  PlaceGenusCurationDb placeGenusCurationDb = new PlaceGenusCurationDb(connection);
		  String type = form.getName();
		  if (type != null && java.util.Arrays.asList(PlaceGenusCurationDb.TYPES).contains(type)) {
		    int[] n = placeGenusCurationDb.fill(type);
		    message = PlaceGenusCurationDb.LOG + ": " + type + " " + n[0] + " places, " + n[1] + " genus rows";
		  } else {
		    message = placeGenusCurationDb.fillAll();
		  }
		  LogMgr.appendLog("compute.log", "  " + message, true);
		}

        // 37 sec.  Called following specimen upload.
		if (action.equals("crawlForType")) {
		  s_log.info("execute() crawlForType");
		  new TaxonDb(connection).crawlForType();
		  message = "Finished crawl for type";
		}


// ----------------- Assorted --------------------

        if ("setIsRestart".equals(action)) {
            boolean is = false;
            if ("true".equals(param)) is = true;
            message = "isRestart set:" + is;
            AntwebSystem.setIsRestart(is);
        }

        // Full set is 8.27 mins.  After transactions - 9.17 mins!
        // caste:1 in 3.45 mins
        // This is not run after specimen upload, but process does it.
        // Not sure if this is needed in the scheduler.
        if (action.equals("calcCaste")) {
          SpecimenDb specimenDb = new SpecimenDb(connection);
          //groupId = num;		
          // One of: a group, a specimen, or (neither given) every specimen.
          if (groupId > 0) {
            specimenDb.calcCaste(groupId);
            message = "calcCaste groupId:" + groupId;
          } else if (code != null && !code.trim().isEmpty()) {
            specimenDb.calcCaste(code.trim());
            message = "calcCaste code:" + Html.esc(code);
          } else {
            specimenDb.calcCaste();
            message = "calcCaste";
          }
        }
        
        if (action.equals("siteWarning")) {
          s_log.debug("text:" + text);
          // Shown on every page: only the page-text HTML allowlist is kept (HtmlSanitizer).
          text = HtmlSanitizer.sanitize(text == null ? "" : text);
          AntwebMgr.createSiteWarning(text);
          message = "SiteWarning set:" + Html.esc(text);
        }


        // If a species list proxy record is created for a species list species that is then removed... cleanup.
        // The two clean-ups of the project lists, by hand (the daily update runs both in set 2, cleanProjectLists).
        if (action.equals("cleanupSpeciesListProxyRecords") || action.equals("verifyProjTaxon")) {
            message = cleanListsByHand(connection, action);
        }

     // --- Map functions

        if (action.contains("delGoogleMapFunction")) {
          int id = num;
          if (id > 0) {
              ObjectMapDb objectMapDb = new ObjectMapDb(connection);
              objectMapDb.deleteMap("geolocale_id = " + id);                 
          }
          Geolocale place = id > 0 ? GeolocaleMgr.getGeolocale(id) : null;
          message = place == null ? "Map deleted for geolocale id:" + id
              : "The stored map of " + Html.esc(place.getName()) + " is cleared. Back to " + place.getTag() + ".";
        }

        if (action.contains("genGoogleMapFunction")) {
            // param is country. param2 is adm1
            String country = param;
            String adm1 = param2;
            int id = num;

            //HttpUtil.getUrl(AntwebProps.getDomainApp() + "/utilData.do?action=genGoogleMapFunction&num=" + id + "&param=allow");
  
            s_log.info("action=genGoogleMapFunction id:" + id + " country:" + country + " adm1:" + adm1);
            Geolocale geolocale = null;
            if (adm1 != null) {
              geolocale = GeolocaleMgr.getAdm1(adm1, country);
            } else if (country != null) {
              geolocale = GeolocaleMgr.getCountry(country);
            } else if (id != 0) {
              geolocale = GeolocaleMgr.getGeolocale(num);
              if (geolocale == null) {
                // unknown id: answered below ("Geolocale not found")
              } else if ("country".equals(geolocale.getGeorank())) {
                country = geolocale.getName();
              } else if ("adm1".equals(geolocale.getGeorank())) {
                country = geolocale.getParent();
                adm1 = geolocale.getName();                  
              }
              if (geolocale != null) s_log.debug("UtilDataAction.genGoogleMapFunction georank:" + geolocale.getGeorank() + " geolocale:" + geolocale + " country:" + country + " adm1:" + adm1);
            }
            if (geolocale == null || !("country".equals(geolocale.getGeorank()) || "adm1".equals(geolocale.getGeorank()))) {
              message = "Geolocale not found for num(id):" + num + " param(country):" + Html.esc(param) + " param2(adm1):" + Html.esc(param2);
            } else {
              s_log.debug("UtilData.genGoogleMapFunction() id:" + id + " country:" + country + " adm1:" + adm1 + " geolocale:" + geolocale);
              Map map;
              SearchAction.setTempSpecimenSearchLimit(SearchAction.noSpecimenSearchLimit);
              try {
                map = new AdvancedSearchAction().getGoogleMap(country, adm1, ResultRank.SPECIMEN, Output.MAP_LOCALITY, connection);
              } finally {
                // every user's specimen search keeps its limit, whatever happens above
                SearchAction.undoSetTempSpecimenSearchLimit();
              }
            
              //String googleMapFunction = map.getGoogleMapFunction();
              //A.log("title:" + map.getTitle() + " subtitle:" + map.getSubtitle());
              //A.log("UtilData.genGoogleMapFunction googleMapFunction:" + googleMapFunction);

              if (map != null) {
                ObjectMapDb objectMapDb = new ObjectMapDb(connection);     
                objectMapDb.setGeolocaleMap(geolocale.getId(), map);                     
                message = "The map of " + Html.esc(geolocale.getName()) + " is drawn again. Back to " + geolocale.getTag() + ".";
              } else {
                message = "No map made for " + Html.esc(geolocale.getName()) + ".";
              }
            }
            if (message == null) message = "Map rebuilt.";
        }		
        
        if (action.contains("genObjectMaps")) {
            ObjectMapDb objectMapDb = new ObjectMapDb(connection);
            objectMapDb.genObjectMaps(); 
            message = "message: genObject Maps executed.";
        }

        if ("genGroupObjectMaps".equals(action)) {
            ObjectMapDb objectMapDb = new ObjectMapDb(connection);
            if (num > 0) {
              objectMapDb.genGroupObjectMap(num); 
            } else {
              objectMapDb.genGroupObjectMaps(); 				  
            }
            message = "genObject Maps executed.";
        }			  

        if (action.equals("deleteConflictedDefaultImages")) {
          message = new TaxonPropDb(connection).deleteConflictedDefaultImages();
        }

// ----------- Debug -------------
        
        if (action.equals("genRecentContent")) {
            AntwebMgr.genRecentContent(connection);
            message = "Recent content generated.";
        }
                    
/*
        // This to get geolocale_taxon in alignment with specimen.
        if (action.equals("processSpecimen")) {
            (new GeolocaleTaxonDb(connection)).processSpecimen();
            message = "Geolocale Taxon Process Specimen";
        }
        
        // To be called after data change. endemic data into geolocale_taxon and geolocale.
        if (action.equals("finishCountryUpload")) {
          message = (new GeolocaleTaxonDb(connection)).finishCountryUpload();
        }
*/
	   
        if ("".equals(message) || message == null) {
          s_log.info("doAction() message:" + message + " for action:" + action);
          operationDetails.setMessage("action:" + action + " not found");
          return operationDetails;
        }

		message += "<br><br> in " + AntwebUtil.getMinsPassed(startTime) + ". ";	   
	    s_log.info("doAction() Completed action:" + action + " message:" + message);
        operationDetails.setMessage(message);
        operationDetails.setForwardPage(null);
        return operationDetails;
    }    
    
    public static boolean isInComputeProcess() {
      return m_inComputeProcess != null;
    }
    public static String getIsInComputeProcess() {
      return m_inComputeProcess;
    }
    public static synchronized void setInComputeProcess(String inComputeProcess) {
      m_inComputeProcessSince = inComputeProcess == null ? 0 : System.currentTimeMillis();
      m_inComputeProcess = inComputeProcess;
    }
    /** Sets the compute flag if no data job holds it. True if this caller now holds it (background jobs). */
    public static synchronized boolean claimComputeProcess(String inComputeProcess) {
      if (m_inComputeProcess != null) return false;
      setInComputeProcess(inComputeProcess);
      return true;
    }
    /**
     * A background data job's claim of the compute flag: refused while the nightly run is working (Scheduler.isRunning),
     * whose flag is clear for a moment between two of its sets. A claim made just as the run starts is given back.
     */
    public static boolean claimNotDuringNightly(String inComputeProcess) {
      if (Scheduler.isRunning() || !claimComputeProcess(inComputeProcess)) return false;
      if (!Scheduler.isRunning()) return true;
      releaseComputeProcess(inComputeProcess);
      return false;
    }
    /** Clears the compute flag if the caller still holds it. */
    public static synchronized void releaseComputeProcess(String inComputeProcess) {
      if (inComputeProcess != null && inComputeProcess.equals(m_inComputeProcess)) setInComputeProcess(null);
    }
    /** When the current compute process (set1, set2, ...) started, in ms; 0 if none. */
    public static long getInComputeProcessSince() {
      return m_inComputeProcessSince;
    }
  

    /**
     * The admin jobs cleanupSpeciesListProxyRecords and verifyProjTaxon: one of the two clean-ups of the project lists,
     * by hand. Returns the job's answer. When the clean-up met a database error (it logs it and goes on), the answer
     * says "FAILED: ..." with the error, escaped, and what the job removed and recorded is rolled back, as set 2's step
     * does (cleanProjectLists): the answer could not say truly which rows are gone (after a deadlock the database has
     * undone them already), and until 2026-11-12 the job answered as if nothing had happened. The list totals are
     * counted again only after a clean-up without error.
     */
    public static String cleanListsByHand(Connection connection, String action) {
        boolean proxy = "cleanupSpeciesListProxyRecords".equals(action);
        String head = proxy ? "Cleanup Species List Proxy Records:" : "verifyProjTaxon Records:";
        ProjTaxonDb projTaxonDb = new ProjTaxonDb(connection);
        String result;
        try {
            result = proxy ? projTaxonDb.cleanupSpeciesListProxyRecords() : projTaxonDb.verifyProjTaxon();
        } catch (SQLException e) {      // the two catch their own; kept for their signature
            s_log.error("cleanListsByHand() " + action + " e:" + e);
            return head + rolledBack(connection, String.valueOf(e));
        }
        if (projTaxonDb.cleanupFailed()) return head + rolledBack(connection, projTaxonDb.cleanupErrorsText());
        return head + result + listTotalsAfterRowsRemoved(connection, projTaxonDb);
    }

    /** "; FAILED: <error>; no row removed (rolled back)", after rolling the job's transaction back. */
    private static String rolledBack(Connection connection, String errors) {
        String undone = "; no row removed (rolled back)";
        try {
            connection.rollback();
        } catch (SQLException e) {
            s_log.error("cleanListsByHand() rollback e:" + e);
            undone = "; the rows removed before the error stay removed (not rolled back: " + Html.esc(String.valueOf(e)) + ")";
        }
        return "; FAILED: " + Html.esc(errors) + undone;
    }

    /**
     * After a clean-up run by hand took rows off project lists (the admin jobs cleanupSpeciesListProxyRecords and
     * verifyProjTaxon; until 2026-11-12 also set 5 of the daily update): the list totals of those projects, counted by
     * the last daily update, are counted again, so the project page's Genera equal its list (Brian Fisher, 2026-11-11:
     * Fossil Ants Genera 259, its list 258). The projects' own stored totals and the statistics row follow at the next
     * daily update, which since 2026-11-12 runs the two clean-ups before it counts (set 2, ProjTaxonDb.cleanupLists).
     * The text for the job's message: "" when no list lost a row.
     */
    static String listTotalsAfterRowsRemoved(Connection connection, ProjTaxonDb projTaxonDb) {
        java.util.Set<String> projects = projTaxonDb.getProjectsWithRowsRemoved();
        if (projects.isEmpty()) return "";
        java.util.List<String> counted = new org.calacademy.antweb.home.PlaceViewTotalDb(connection).recountProjects(projects);
        // the rows by project and name (Brian Fisher, 2026-11-03: no job deletes list entries without a record)
        return "; rows removed from the lists of " + projects.size() + " project" + (projects.size() == 1 ? "" : "s")
            + ": " + Html.esc(projTaxonDb.removedRowsText())
            + "; list totals counted again for " + counted.size() + (counted.isEmpty() ? "" : " (" + String.join(", ", counted) + ")");
    }

    /** Preview page of fixGeolocaleTaxonParentage: what the check found, and a button that applies the fix. */
    static String parentagePreviewHtml(String preview, HttpServletRequest request) {
        String url = AntwebProps.getDomainApp() + "/utilData.do?action=fixGeolocaleTaxonParentage&apply=true";
        return "<h2>Geolocale taxon parentage: preview</h2>"
            + "<p>Nothing has been changed yet. The check found:</p><p>" + Html.esc(preview) + "</p>"
            + "<p>Apply the fix: remove the proxy records and insert the missing parent records "
            + "(country for each adm1 record, parent taxon for each record).</p>"
            + Csrf.postButton(request, url, "Apply the fix", "Change geolocale_taxon records now?");
    }

    /**
     * The last steps of a job that rebuilt ONE place's list (geolocaleCountCrawl with num, populateBioregion with name,
     * populateMuseum with code, projectCountCrawl with name), the same two that "Update statistics" on the place's page
     * runs after its rebuild (OverviewAction), in one method for the four jobs:
     *
     *  1. the place's image numbers (PlaceImageCountDb.updatePlace: place_image_count and the place's Images and Imaged
     *     specimens, by the rule: labels apart, red-flagged specimens' images not counted). The museum and bioregion
     *     rebuilds write these two numbers themselves with queries that count red-flagged specimens' images
     *     (MuseumDb.populate, BioregionDb.populate); until 2026-11-11 the jobs for one museum or bioregion stopped
     *     there, so the place showed them until the next daily update;
     *  2. the stored totals of the place's lists (recountListTotals).
     *
     * Returns what the job adds to its answer: "" when all is counted, else why the list totals are not.
     */
    public static String finishOnePlace(Connection connection, String imageType, String imageKey, Overview place) throws SQLException {
        new PlaceImageCountDb(connection).updatePlace(imageType, imageKey);
        return recountListTotals(connection, place);
    }

    /**
     * After a job rebuilt ONE place's list: the stored totals of that place's lists, which its page shows as
     * Subfamilies, Genera and Species, are counted again (PlaceViewTotalDb.recountPlace; 2026-11-10: they stayed as the
     * last daily update counted them, so the page and the rebuilt list disagreed until the next one). Only that place's
     * rows are written. The forms of these jobs for every place do not call this: the daily update counts the totals in
     * its own step afterwards (placeViewTotals), which an admin can also run by hand.
     *
     * Returns the note for the job's answer (2026-11-11: a count that failed was only a warning in the server log and
     * the job answered "populated"): "" when the totals are counted, or the place is one that has none (the AntWeb-wide
     * list); else "; list totals not recounted: <reason>" (escaped, at most 300 characters of the reason).
     */
    public static String recountListTotals(Connection connection, Overview place) {
        if (place == null) return LIST_TOTALS_NOT_RECOUNTED + "the place is not among the places in memory";
        PlaceViewTotalDb db = new PlaceViewTotalDb(connection);
        if (db.recountPlace(place) || db.getLastFailure() == null) return "";
        String reason = db.getLastFailure().replaceAll("\\s+", " ").trim();
        if (reason.length() > 300) reason = reason.substring(0, 300) + "...";
        return LIST_TOTALS_NOT_RECOUNTED + Html.esc(reason)
            + " (the place's page shows its own counts for Subfamilies, Genera and Species until the next daily update)";
    }

    /** Starts the note a single-place job adds to its answer when the place's list totals could not be counted. */
    public static final String LIST_TOTALS_NOT_RECOUNTED = "; list totals not recounted: ";

    /**
     * A job's own result line in compute.log (2026-11-04: three nightly jobs wrote none, so the morning test
     * tests/e2e/test_nightly_jobs_ran.py could only infer they had run from the next step's line). Plain text, one line.
     */
    static void jobLine(String what, String result) {
        String plain = result == null ? "" : result.replaceAll("<[^>]+>", " ").replaceAll("\\s+", " ").trim();
        if (plain.length() > 300) plain = plain.substring(0, 300) + "...";
        LogMgr.appendLog("compute.log", "  " + what + (plain.isEmpty() ? "" : ": " + plain), true);
    }
}
