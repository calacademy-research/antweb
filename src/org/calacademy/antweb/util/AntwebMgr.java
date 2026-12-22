package org.calacademy.antweb.util;

import java.io.IOException;
import java.util.Date;

import jakarta.servlet.http.*;
import org.apache.struts.action.*;

import org.calacademy.antweb.*;
import org.calacademy.antweb.geolocale.*;
import org.calacademy.antweb.imageUploader.*;
import org.calacademy.antweb.home.*;
import org.calacademy.antweb.upload.*;
import org.calacademy.antweb.util.*;

import java.sql.*;

import org.apache.commons.logging.Log; 
import org.apache.commons.logging.LogFactory;

/**
 * Loads AntWeb's in-memory managers from the database (populateMgrs): Group, AllAntweb, Login, Project,
 * Bioregion, Museum, TaxonProp, Upload, Artist, AdminAlert, Geolocale and Taxon, plus the home page numbers
 * (table statistics). First load at start-up (SessionRequestFilter.init), one at a time; until it ends pages
 * answer "Server is initializing" (Check.init). Then calls util.do?action=postInstantiate on its own server
 * (code in a header) for the slower second step (postInitialize, recent content). Also reload(name) for
 * utilData.do, the site warning file and the server messages on the Curate page. Docs: docs/runbook.md (restart
 * takes 2 to 4 minutes), docs/flows/nightly.md.
 */
public class AntwebMgr {

    private static final Log s_log = LogFactory.getLog(AntwebMgr.class);
    private static final java.util.concurrent.atomic.AtomicBoolean s_oneAtATime = new java.util.concurrent.atomic.AtomicBoolean(false);
    private static volatile boolean s_isPopulated = false;
    private static volatile boolean isInitializing = false;    

    // Specimen upload is incremented at the start of the try block.
    // It is reloaded at the end of the upload to support the new log.
    // Stored in the upload table.
    private static int s_nextSpecimenUploadId = 0;
    public static int getNextSpecimenUploadId() {
      //A.log("getSpecimenUploadId() specimenUploadId:" + s_specimenUploadId);
      return s_nextSpecimenUploadId;
    }
    public static void setNextSpecimenUploadId(int specimenUploadId) {
      //A.log("setUploadId() specimenUploadId:" + specimenUploadId);
      s_nextSpecimenUploadId = specimenUploadId + 1;
    }
    public static void incrementSpecimenUploadId(Connection connection) {
      setNextSpecimenUploadId(UploadDb.getMaxSpecimenUploadId(connection));
    }

    public static void populate(Connection connection) {
      populate(connection, false);
    }
    
    public static void populate(Connection connection, boolean forceReload) {
      populate(connection, forceReload, false);
    }

    public static void populate(Connection connection, boolean forceReload, boolean inThread) {    
		if (!s_isPopulated || forceReload) {       

			if (!s_oneAtATime.compareAndSet(false, true)) {
			  return;  // another thread is populating
			}

            // One exception (a database hiccup) no longer leaves the site "initializing" until a restart, nor
            // blocks every later reload: the guard is always released, a failed first load is tried again by
            // the next request, and a failed reload keeps the caches of the last good load.
            boolean ok = false;
            try {
                setStartTime();
                incrementSpecimenUploadId(connection);

                AntwebMgr.serverInitializing();

                //s_log.info("AntwebMgr.populate() 1");
                AntwebMgr.populateMgrs(connection, forceReload);
                //s_log.info("AntwebMgr.populate() 2");
                ok = true;
            } catch (Exception e) {
                s_log.error("error running thread e:" + e.getMessage(), e);
            } finally {
                if (ok || s_isPopulated) AntwebMgr.initializationComplete();
                if (ok && !s_isPopulated) {
                  s_isPopulated = true;
                  s_log.warn("populate() server started.");
                }
                s_oneAtATime.set(false);
            }
		}
    }    


    private static volatile boolean isMuseumPopulated = false;
    private static volatile boolean isBioregionPopulated = false;
    private static volatile boolean isGeolocalePopulated = false;
    private static volatile boolean isProjectPopulated = false;
    private static volatile boolean isLoginMgrPopulated = false;
    private static volatile boolean isTaxonMgrPopulated = false;
    private static volatile boolean isTaxonPropMgrPopulated = false;
    private static volatile boolean isUploadMgrPopulated = false;
    private static volatile boolean isArtistMgrPopulated = false; 
    private static volatile boolean isAdminAlertMgrPopulated = false;

    public static boolean isLog() {
      return true; // false;
    }
    
    public static void populateMgrs(Connection connection, boolean forceReload) throws SQLException {

        populateStats(connection, forceReload);

        Date start = new Date();
        boolean log = true;

        //if (log) s_log.warn("populateMgrs() Populating Managers...");



        if (log) s_log.warn("populateMgrs() GroupMgr");
        GroupMgr.populate(connection, forceReload);

        if (log) s_log.warn("populateMgrs() AllAntwebMgr");
        AllAntwebMgr.populate(connection, forceReload);  // without forceReload a reload kept the first load

        if (log) s_log.warn("populateMgrs() LoginMgr");
        LoginMgr.populate(connection, forceReload, true);
        isLoginMgrPopulated = true;

        if (log) s_log.warn("populateMgrs() ProjectMgr");
        ProjectMgr.populate(connection, forceReload);
        isProjectPopulated = true;

        if (log) s_log.warn("populateMgrs() BioregionMgr");
        BioregionMgr.populate(connection, forceReload);
        isBioregionPopulated = true;

        if (log) s_log.warn("populateMgrs() MuseumMgr");
        MuseumMgr.populate(connection, forceReload);
        isMuseumPopulated = true;

        if (log) s_log.warn("populateMgrs() TaxonPropMgr");
        TaxonPropMgr.populate(connection, forceReload);
        isTaxonPropMgrPopulated = true;

        if (log) s_log.warn("populateMgrs() UploadMgr");
        UploadMgr.populate(connection, forceReload);
        isUploadMgrPopulated = true;

        if (log) s_log.warn("populateMgrs() ArtistMgr");
        ArtistMgr.populate(connection, forceReload, true);
        isArtistMgrPopulated = true;

        if (log) s_log.warn("populateMgrs() AdminAlertMgr");
        AdminAlertMgr.populate(connection);
        isAdminAlertMgrPopulated = true;

        if (log) s_log.warn("populateMgrs() GeolocaleMgr");
        GeolocaleMgr.populate(connection, forceReload, true);  // Slow! local:18 seconds.
        isGeolocalePopulated = true;   // after the load (2026-10-29): set before it, a failed load let place pages through

        if (log) s_log.info("populateMgrs() TaxonMgr");   // Slow! local:37 seconds.
        TaxonMgr.populate(connection, forceReload, true);
        isTaxonMgrPopulated = true;

        ServerStatusAction.populate(connection);

        //UserAgentTracker.init(connection);
        MapMgr.refresh();

        if (log) s_log.warn("populateMgrs() completed in " + AntwebUtil.reportTime(start));

        callPostInitialize();
    }

    public static String reload(String name, boolean forceReload, Connection connection) throws SQLException {
        String message = null;
        if ("group".equals(name)) {
            GroupMgr.populate(connection, forceReload);
            message = "GroupMgr Reloaded";
        } else if ("allAntweb".equals(name)) {
            AllAntwebMgr.populate(connection, forceReload);
            message = "AllAntwebMgr Reloaded.";
        } else if ("login".equals(name)) {
            LoginMgr.populate(connection, forceReload, true);
            message = "LoginMgr Reloaded.";
        } else if ("project".equals(name)) {
            ProjectMgr.populate(connection, forceReload);
            message = "ProjectMgr Reloaded.";
        } else if ("bioregion".equals(name)) {
            BioregionMgr.populate(connection, forceReload);
            message = "BioregionMgr Reloaded.";
        } else if ("museum".equals(name)) {
            MuseumMgr.populate(connection, forceReload);
            message = "MuseumMgr Reloaded.";
        } else if ("upload".equals(name)) {
            UploadMgr.populate(connection, forceReload);
            message = "UploadMgr Reloaded.";
        } else if ("artist".equals(name)) {
            // Not as the first load (2026-11-02): that skips the image and specimen counts (postInitialize), so every
            // artist showed 0 until the next restart.
            ArtistMgr.populate(connection, forceReload, false);
            message = "ArtistMgr Reloaded.";
        } else if ("adminAlert".equals(name)) {
            AdminAlertMgr.populate(connection);
            message = "AdminAlertMgr Reloaded.";
        } else if ("taxonProp".equals(name)) {
            TaxonPropMgr.populate(connection, forceReload);
            message = "TaxonPropMgr Reloaded.";
        } else if ("geolocale".equals(name)) {
          GeolocaleMgr.populate(connection, forceReload, true);  // Slow! 18 sec.
          message = "GeolocaleMgr Reloaded.";
        } else if ("taxon".equals(name)) {
            TaxonMgr.populate(connection, forceReload, true);  // Slow 37 sec.
            message = "TaxonMgr Reloaded.";
        } else {
            AntwebMgr.populate(connection, true);
            message = "AntwebMgr Reloaded.";
        }
        return message;
    }

    // Random per JVM; only AntwebMgr's own util.do?action=postInstantiate call knows it.
    private static final String s_postInitializeCode = newCode();
    private static String newCode() {
        byte[] bytes = new byte[16];
        new java.security.SecureRandom().nextBytes(bytes);
        StringBuilder sb = new StringBuilder(32);
        for (byte b : bytes) sb.append(String.format("%02x", b));
        return sb.toString();
    }
    public static boolean isPostInitializeCode(String code) {
        if (code == null) return false;
        return java.security.MessageDigest.isEqual(
            s_postInitializeCode.getBytes(java.nio.charset.StandardCharsets.US_ASCII),
            code.getBytes(java.nio.charset.StandardCharsets.US_ASCII));
    }

    public static void callPostInitialize() {

        // The code shows util.do that the call comes from this server (see isPostInitializeCode).
        // The code goes in a request header (SchedulerCall), not in the URL.
        String url = AntwebProps.getThisDomainApp() + "/util.do?action=postInstantiate";
        //if (AntwebProps.isDevMode()) url = "https://localhost:8080/util.do?action=postInstantiate";

        s_log.debug("callPostInitialize() url:" + url);
        //s_log.warn("callPostInitialize() url:" + url);
        try {
            new HitUrlThread(url, SchedulerCall.headers(s_postInitializeCode)).start();
        } catch (RuntimeException e) {
            s_log.error("callPostInitialize() e:" + e);
        }
    }

    //Invoked from UtilAction to run in a separate thread..
    public static void postInitialize(Connection connection) throws SQLException, IOException {
        Date start = new Date();
        s_log.warn("postInitialize() begin");

        GeolocaleMgr.postInitialize(connection); // Not really used.

        LoginMgr.postInitialize(connection);

        ArtistMgr.postInitialize(connection);

        TaxonMgr.postInitialize(connection);

        AntwebMgr.genRecentContent(connection); // Takes about a second. Mostly redundant but good for new installations.

        // The stored values the All filters page suggests (collector, method, habitat, owned by; 2026-12-21): read here, so
        // at startup and after each daily update (set 5 reloads the caches, which calls this again).
        try {
            org.calacademy.antweb.search.FieldValues.populate(connection);
        } catch (RuntimeException e) {
            s_log.warn("postInitialize() FieldValues e:" + e);
        }

        s_isPostInitialized = true;

        s_log.warn("postInitialize() end in " + AntwebUtil.reportTime(start));
    }



    private static boolean s_isPostInitialized = false;
    public static boolean isPostInitialized() {
        return s_isPostInitialized;
    }

     /*
      There is initialization and then postInitialization. The server is not up until the end of initialization,
      But not all services are available. UploadActions are only available after postInitialization.
     */



    public static boolean isServerInitializing(String manager) {
        if (Check.MUSEUM.equals(manager) && isMuseumPopulated) return false;
        if (Check.GEOLOCALE.equals(manager) && isGeolocalePopulated) return false;
        if (Check.PROJECT.equals(manager) && isProjectPopulated) return false;
        if (Check.BIOREGION.equals(manager) && isBioregionPopulated) return false;
        if (Check.LOGIN.equals(manager) && isLoginMgrPopulated) return false;
        if (Check.TAXON.equals(manager) && isTaxonMgrPopulated) return false;
        if (Check.TAXONPROP.equals(manager) && isTaxonPropMgrPopulated) return false;
        if (Check.UPLOAD.equals(manager) && isUploadMgrPopulated) return false;
        if (Check.ARTIST.equals(manager) && isArtistMgrPopulated) return false;
        if (Check.ADMINALERT.equals(manager) && isAdminAlertMgrPopulated) return false;

        return isServerInitializing();
    }
    
    public static boolean isServerInitializing(Overview overview) {
        //A.log("isServerInitializing() isMuseumPopulated:" + isMuseumPopulated + " overview:" + overview + " class:" + overview.getClass());
        if (overview instanceof Museum && isMuseumPopulated) return false;
        if (overview instanceof Geolocale && isGeolocalePopulated) return false;
        if (overview instanceof Project && isProjectPopulated) return false;
        if (overview instanceof Bioregion && isBioregionPopulated) return false;        
        boolean isIt = isServerInitializing();
        s_log.debug("isServerInitializing() isIt:" + isIt);
        return isIt;
    }

    // See Check.java.
    public static ActionForward isInitializing(HttpServletRequest request, ActionMapping mapping) {
        if (AntwebMgr.isServerInitializing()) {
             request.setAttribute("message", "Server is initializing...");
             return mapping.findForward("message");
        }
        return null;
    }

    /*
    // returns false positives!? isPostInitialized() probably works better.
    public static boolean isInitialized() {
      return !isServerInitializing();
    }
    */

    public static boolean isServerInitializing() {
        return isInitializing;
    }
    
    public static void serverInitializing() {
        isInitializing = true;
        AntwebMgr.createSiteWarning("<br><font color=lightgreen>&nbsp;&nbsp;&nbsp;Server is initializing....</font>");			
    }
    
    public static void initializationComplete() {
        isInitializing = false;
        AntwebMgr.removeSiteWarning();    
    }


    public static String getReport() {
      String report = " MapMgr:" + MapMgr.report();  
      report += " MapCount:" + Map.getDisplayMapCount() + " MapHashCounts:" + Map.getDisplayMapHashCounts();
      return report;
    }
    public static String getHtmlReport() {
      String report = "<br><b>MapMgr: </b>" + MapMgr.report();
      report += "<br><b>MapCount: </b>" + Map.getDisplayMapCount() + " MapHashCounts:" + Map.getDisplayMapHashCounts();
      return report;
    }

    // Dynamically generated content. Useful for home page.
    //   web/genInc/recentImages_gen_inc.html
    //   web/genInc/recentDescEdits.html
    public static void genRecentContent(Connection connection) throws SQLException, IOException {
        Date startTime = new Date();
        AntwebFunctions.genRecentDescEdits(connection);

        new ImageUploaderAction().writeRecentImages(connection);

        s_log.debug("genRecentContent() secs:" + AntwebUtil.secsSince(startTime));
        // (new StatisticsDb(connection)).populateStatistics();
    }

    /*
    The "Site Warning" will be visible to all in the header near the login.
    */
    // Something like: <br><font color=lightgreen></font> 
    public static void createSiteWarning(String siteWarning) {
      AntwebUtil.writeFile(AntwebProps.getWebDir() + "siteWarning.txt", siteWarning);
    }
    public static void removeSiteWarning() {
      AntwebUtil.remove(AntwebProps.getWebDir() + "siteWarning.txt");
    }

    /*
    The "Server Messages" will appear on the curate page.
    */
	public static boolean hasServerMessage() {
      // The message would be displayed on the curate page.
        return ServerDb.isInDownTime() || UploadAction.isInUploadProcess() || UtilDataAction.isInComputeProcess() || DBStatus.getIsServerBusy() || isInitializing
            || dailyUpdateRunning();
	}

    /** The daily update (the nightly run) is going on (DailyUpdate; its compute flag is clear for a moment between sets). */
    static boolean dailyUpdateRunning() {
        return Scheduler.isRunning() && DailyUpdate.isActive();
    }

    /**
     * The server message for visitors (the red dot's hover in the header, plain text): during the daily update
     * "AntWeb is running its daily update (about N minutes left)." (Brian Fisher, 2026-11-07: "daily update", never
     * "nightly"); otherwise getSimpleServerMessage().
     */
    public static String getPublicServerMessage() {
        if (!isInitializing && !ServerDb.isInDownTime() && !UploadAction.isInUploadProcess() && dailyUpdateRunning()) {
            String line = DailyUpdate.activePublicLine();
            if (line != null) return line;
        }
        return getSimpleServerMessage();
    }

    /** During the daily update: the step running (hover) and, for administrators, a link to the Daily update page
     * (admins only since 2026-11-19; curators see the words without the link); null otherwise. */
    public static String getDailyUpdateLink(boolean admin) {
        if (!dailyUpdateRunning()) return null;
        String hover = DailyUpdate.activeHover();
        String text = hover == null ? "AntWeb is running its daily update" : hover;
        if (!admin) return "<span title='" + Html.escAttr(text) + "'>Daily update running</span>";
        return "<a href='" + AntwebProps.getDomainApp() + "/dailyUpdate.do' title='" + Html.escAttr(text) + "'>Daily update running</a>";
    }
    public static String getSimpleServerMessage() {
       if (isInitializing) {
		 return "The server is initializing...";       
       }
	   if (ServerDb.isInDownTime()) {
		 return "The Upload Services are down for site maintenance.";
	   }
	   if (UploadAction.isInUploadProcess()) {
		 return "Upload Currently InProcess (" + UploadAction.getIsInUploadProcess() + "). Some services are down.";
	   }
	   if (dailyUpdateRunning()) {
		 String hover = DailyUpdate.activeHover();
		 return "AntWeb is running its daily update" + (hover == null ? "" : " (" + hover + ")") + ". Some services are down.";
	   }
	   if (UtilDataAction.isInComputeProcess()) {
		 return "Computation Currently In Process (" + UtilDataAction.getIsInComputeProcess() + "). Some services are down.";
	   }
	   if (DBStatus.getIsServerBusy()) {
		 return "Server is busy.  Some services currently inactivated.";
	   }
       return "";
    }    
    public static String getServerMessage() {
       return getServerMessage(false);
    }

    /** As getServerMessage(); admin: during the daily update the step links to the Daily update page (admins only). */
    public static String getServerMessage(boolean admin) {
       if (isInitializing) {
		 return "<h3><font color='red'>The server is initializing...</font></h3>";       
       }    
	   if (ServerDb.isInDownTime()) {
		 return ServerDb.getDownTimeMessage();
	   }
	   if (UploadAction.isInUploadProcess()) {
		 return "<h3><font color='red'>Upload Currently In <a title='" + Html.escAttr(UploadAction.getIsInUploadProcess()) + "'>Process</a> (some services are down).</font></h3>";
	   }
	   if (dailyUpdateRunning()) {
		 // Curate page: the step, the usual time, what comes next; for admins a link to the Daily update page.
		 String hover = DailyUpdate.activeHover();
		 String text = hover == null ? "Daily update in progress" : hover;
		 String shown = admin ? "<a href='" + AntwebProps.getDomainApp() + "/dailyUpdate.do' title='" + Html.escAttr(text) + "'>"
		     + Html.esc(text) + "</a>" : Html.esc(text);
		 return "<h3><font color='red'>AntWeb is running its daily update (some services are down): " + shown + ".</font></h3>";
	   }
	   if (UtilDataAction.isInComputeProcess()) {
		 return "<h3><font color='red'>Computation Currently In <a title='" + Html.escAttr(UtilDataAction.getIsInComputeProcess()) + "'>Process</a> (some services are down).</font></h3>";
	   }
	   if (DBStatus.getIsServerBusy()) {
		 return "<h2><font color='red'>Server is busy.  Service currently inactivated.</font></h2>";
	   }
       return "";
    }     
    
    private static boolean alreadyTriedOnce = false;

    public static boolean isPopulated() {

      if (!alreadyTriedOnce) {
        alreadyTriedOnce = true;
        webPopulate();
      }    
    
      return s_isPopulated;
    }

    public static void webPopulate() {
      //s_log.warn("webPopulated() isPopulated:" + s_isPopulated + " museums:" + MuseumMgr.getMuseums());

      try {
          if (!s_isPopulated) {
            String page = AntwebProps.getThisDomainApp() + "/uptime.do";
            s_log.warn("isPopulated() calling:" + page);
            String results = HttpUtil.getUrl(page);
            s_log.warn("isPopulated() call completed.");
          }
      } catch (IOException e) {
          s_log.warn("isPopulated() e:" + e);
      }
    }

    //static int imagedSpecimensCount = 0;
    static int specimenCount = 0;
    static int imagedSpecimensCount = 0;
    static int imagedSpeciesCount = 0;
    static int totalImagesCount = 0;
    static int validSpeciesCount = 0;

    public static void setSpecimensCount(int c) {
      specimenCount = c;
    }
    public static int getSpecimensCount() {
      return specimenCount;
    }
    
    public static void setValidSpeciesCount(int c) {
      validSpeciesCount = c;
    }      
    public static int getValidSpeciesCount() {
      return validSpeciesCount;
    }
    
    public static void setTotalImagesCount(int c) {
      totalImagesCount = c;
    }
    public static int getTotalImagesCount() {
      return totalImagesCount;
    }
    // Label images, shown apart from the images of the ant (2026-10-27); -1 until counted.
    static int labelImagesCount = -1;
    public static void setLabelImagesCount(int c) {
      labelImagesCount = c;
    }
    public static int getLabelImagesCount() {
      return labelImagesCount;
    }

    public static void setImagedSpecimensCount(int c) {
      imagedSpecimensCount = c;
    }
    public static int getImagedSpecimensCount() {
      return imagedSpecimensCount;
    }

    public static void setImagedSpeciesCount(int c) {
      imagedSpeciesCount = c;
    }
    public static int getImagedSpeciesCount() {
      return imagedSpeciesCount;
    }
  
    // The home page numbers of 2026-11-06 (StatisticsDb.HOME_COLUMNS): set by the nightly statistics and read from the
    // latest statistics row at start-up; statsPage shows them. Empty until then (statsPage says AntWeb is starting).
    static volatile java.util.Map<String, Long> homeCounts = java.util.Collections.emptyMap();
    public static void setHomeCounts(java.util.Map<String, Long> counts) {
      homeCounts = java.util.Collections.unmodifiableMap(new java.util.LinkedHashMap<>(counts));
    }
    /** A home page number (StatisticsDb.HOME_COLUMNS key), or -1 when not counted yet. */
    public static long getHomeCount(String column) {
      Long n = homeCounts.get(column);
      return n == null ? -1 : n;
    }

    public static void populateStats(Connection connection, boolean forceReload) {
        //A.log("populateStats() c:" + getSpecimensCount() + " forceReload:" + forceReload);
        if (getSpecimensCount() != 0 && !forceReload) return;      
		String query = "select specimens, extant_taxa, total_taxa, total_images, specimens_imaged, species_imaged from statistics order by created desc limit 1";

        Statement stmt = null;
        ResultSet rset = null;
        try { 
            stmt = DBUtil.getStatement(connection, "populateStats()"); 
            rset = stmt.executeQuery(query);
        
            //A.log("populateStats() query:" + query);

            while (rset.next()) {
              setSpecimensCount(rset.getInt("specimens"));
              setValidSpeciesCount(rset.getInt("extant_taxa"));
              setTotalImagesCount(rset.getInt("total_images"));
              setImagedSpecimensCount(rset.getInt("specimens_imaged"));
              setImagedSpeciesCount(rset.getInt("species_imaged"));
            }     
        } catch (SQLException e) {
            s_log.warn("populateStats() query:" + query + " e:" + e);
        } finally {
              DBUtil.close(stmt, rset, "populateStats()");
        }
        // The home page numbers of 2026-11-06, when the latest row has them (null in rows written before).
        try (Statement s = connection.createStatement();
             ResultSet r = s.executeQuery("select * from statistics order by created desc, id desc limit 1")) {
            if (r.next()) {
                java.util.Map<String, Long> counts = new java.util.LinkedHashMap<>();
                java.sql.ResultSetMetaData md = r.getMetaData();
                java.util.Set<String> cols = new java.util.HashSet<>();
                for (int i = 1; i <= md.getColumnCount(); i++) cols.add(md.getColumnLabel(i).toLowerCase(java.util.Locale.ROOT));
                for (String col : org.calacademy.antweb.home.StatisticsDb.HOME_COLUMNS.keySet()) {
                    if (!cols.contains(col)) continue;
                    long v = r.getLong(col);
                    if (!r.wasNull()) counts.put(col, v);
                }
                if (!counts.isEmpty()) setHomeCounts(counts);
            }
        } catch (SQLException e) {
            s_log.warn("populateStats() home counts e:" + e);
        }
        // Label images (not in the statistics row): counted live once.
        try (Statement s = connection.createStatement();
             ResultSet r = s.executeQuery(org.calacademy.antweb.home.StatisticsDb.LABEL_IMAGES_SQL)) {
            if (r.next()) setLabelImagesCount(r.getInt(1));
        } catch (SQLException e) {
            s_log.warn("populateStats() label images e:" + e);
        }
    }  

    public String report() { 
        return "" + getStartTime();
    }
       
    public static Date s_startTime;
    public static Date getStartTime() {
      return s_startTime;
    }
    public static void setStartTime() {
      setStartTime(new Date());
    }
    public static void setStartTime(Date time) {
      s_startTime = time;
    }    

}



