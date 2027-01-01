package org.calacademy.antweb;

import java.io.IOException;
import java.sql.*	;
import java.util.*;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.servlet.http.HttpServletResponse;
import javax.sql.DataSource;

import org.apache.struts.action.*;

import org.calacademy.antweb.geolocale.*;

import org.calacademy.antweb.util.*;
import org.calacademy.antweb.home.*;

import org.apache.commons.logging.Log; 
import org.apache.commons.logging.LogFactory;
    
/**
 * /bigMap.do (alias /bigmap.do; dynamicMap.jsp): the large map, opened by "Enlarge Map" under the small maps. One
 * target, tried in this order: taxonName (in the country or adm1 given, else the project; Map.enlarged:
 * a genus with split dots where species share a locality), locality (code or name, LocalityDb),
 * collection (CollectionDb), specimen (that specimen alone, finding F9), a country or adm1 (countryName, adm1Name
 * with countryName) or museumCode, the last two read pre-computed from object_map (ObjectMapDb, nightly set 5). No
 * parameter: "Enter parameters for a map"; nothing found: "No map found for target:...". Visitors who are not
 * logged in share 3 map slots ("Simultaneous map limit exceeded...", finding F2). Sets the session attributes map
 * and title (and taxon for a taxon map, specimen for a specimen map) for dynamicMap-body.jsp. Docs:
 * docs/flows/places.md (Maps). Tests: tests/e2e/test_specimen_pages.py (test_specimen_map,
 * test_taxon_and_place_maps, test_map_needs_parameters, test_lower_case_map_alias).
 */
public final class BigMapAction extends AntwebAction {

    private static final Log s_log = LogFactory.getLog(BigMapAction.class);
    
    // Up to 3 maps built at the same time for visitors who are not logged in (finding F2).
    private static final ConcurrencyLimiter s_mapLimiter = new ConcurrencyLimiter(3);
    
    public ActionForward execute(ActionMapping mapping, ActionForm form,
        HttpServletRequest request, HttpServletResponse response)
        throws IOException, ServletException {

        ActionForward a = Check.init(Check.GEOLOCALE, request, mapping); if (a != null) return a;
        ActionForward d = Check.valid(request, mapping); if (d != null) return d;
        
        if (ProjectMgr.hasMoved(request, response)) return null;

        Login accessLogin = LoginMgr.getAccessLogin(request);
        
        Locale locale = getLocale(request);
        HttpSession session = request.getSession();

        Overview overview = null;
        try {
            overview = OverviewMgr.getAndSetOverview(request);
        } catch (AntwebException e) {
            return OverviewMgr.returnMessage(request, mapping, e);
        }

        DynaActionForm df = (DynaActionForm) form;
        String taxonName = (String) df.get("taxonName");
        String specimenCode = (String) df.get("specimen");
        String localityKey = (String) df.get("locality");
        String collectionCode = (String) df.get("collection");
        String projectName = (String) df.get("project");
        String countryName = (String) df.get("countryName");
        String adm1Name = (String) df.get("adm1Name");
        String museumCode = (String) df.get("museumCode");

        if (AntwebUtil.isEmpty(taxonName) && AntwebUtil.isEmpty(specimenCode) && AntwebUtil.isEmpty(localityKey) && AntwebUtil.isEmpty(collectionCode)
          && AntwebUtil.isEmpty(projectName) && AntwebUtil.isEmpty(countryName) && AntwebUtil.isEmpty(adm1Name) && AntwebUtil.isEmpty(museumCode)) {
            request.setAttribute("message", "Enter parameters for a map");
            s_log.warn("Enter parameters for a map");
            return mapping.findForward("message");
        }

        // GeolocaleFocus feature is for taxon page maps with adm1 or country specified.
        // Example: https://www.antweb.org/bigMap.do?taxonName=myrmicinaewasmannia%20rochai&countryName=Brazil
        //   Will have a link to view just the specified geolocale, if logged in..
        String geolocaleFocusVal = (String) df.get("geolocaleFocus");
        boolean geolocaleFocus = "true".equals(geolocaleFocusVal);
        Boolean refresh = (Boolean) df.get("refresh");
        boolean isRefresh = refresh != null && refresh && LoginMgr.isCurator(request);  // only curators see the Refresh link
        if (taxonName != null && isRefresh) {
          MapMgr.removeMap(taxonName);
          //request.setAttribute("message", "Map cache has been refreshed");
          //return (mapping.findForward("message"));
        }

        int geolocaleId = 0;
        Geolocale geolocale = null;
        if (!Utility.isBlank(adm1Name)) {
          geolocale = GeolocaleMgr.getAdm1(adm1Name, countryName);
          if (geolocale != null) geolocaleId = geolocale.getId();
        } else if (!Utility.isBlank(countryName)) {
          geolocale = GeolocaleMgr.getCountry(countryName);
          if (geolocale != null) geolocaleId = geolocale.getId();
        }
        //A.log("BigMapAction.execute() geolocaleId:" + geolocaleId + " countryName:" + countryName + " adm1Name:" + adm1Name + " geolocale:" + geolocale);

        Project project = ProjectMgr.getProject(projectName);

        if (HttpUtil.tooBusyForBots(request)) { return HttpUtil.sendMessage(request, mapping, "Too busy for bots."); }

        Connection connection = null;
        String dbMethodName = DBUtil.getDbMethodName("BigMapAction.execute()");
        boolean mapSlot = false;
        try {
          DataSource dataSource = getDataSource(request, "conPool");
          connection = DBUtil.getConnection(dataSource, dbMethodName, HttpUtil.getTarget(request));

          // A map of a specimen, a collection or a locality is headed with that alone (2026-12-21): no place, also
          // when an old link carries one (Enlarge Map of a specimen added the place of the session).
          boolean ownObjectMap = AntwebUtil.isEmpty(taxonName)
              && (!AntwebUtil.isEmpty(specimenCode) || !AntwebUtil.isEmpty(collectionCode) || !AntwebUtil.isEmpty(localityKey));
          if (ownObjectMap) OverviewMgr.setNoPlace(request);

          if (!Utility.isBlank(specimenCode)) {
              Specimen specimen = (Specimen) session.getAttribute("specimen");
              if (specimen == null || !specimenCode.equals(specimen.getCode())) {
                specimen = new Specimen(specimenCode, connection); //(new SpecimenDb(connection)).getSpecimen(specimenCode);
                session.setAttribute("specimen", specimen);
                // Not taxonName = specimen.getTaxonName(): that mapped the whole species on the first request of a
                // session and the specimen alone on the next (2026-10-26, finding F9). The map is the specimen's.
              }          
              // The specimen of this request, not the session's (another tab may have changed it): for the page's
              // title, tabs and type status (dynamicMap.jsp).
              if (specimen.getIsType()) specimen.setStatusActHtml(org.calacademy.antweb.upload.StatusAct.of(connection, specimen.getOldTypeNameAntcatId()));
              request.setAttribute("mapSpecimen", specimen);
          }
              
          boolean loggedIn = LoginMgr.getAccessLogin(request) != null;
          if (!loggedIn) mapSlot = s_mapLimiter.tryAcquire();
          if (!loggedIn && !mapSlot) {
            String message = "Simultaneous map limit exceeded.  Please try again later, or log in for unrestricted access.";  // message to bots
            request.setAttribute("message", message);
            //s_log.warn("execute() message:" + message);
            return mapping.findForward("message");
          }           
                
          Map map = getMap(project, taxonName, specimenCode, localityKey, collectionCode, geolocaleId, museumCode, geolocaleFocus, connection, request);
          A.log("Map fetched:" + map);

          // A taxon's map page (2026-12-21): the family is not drawn on one map (the page offers the subfamily maps), and
          // the tab row shows Map as on the taxon's other pages.
          // The taxon of this request (getMap sets mapTaxon), not the session's copy, which another tab may replace.
          Taxon mapTaxon = Utility.notBlank(taxonName) && request.getAttribute("mapTaxon") instanceof Taxon ? (Taxon) request.getAttribute("mapTaxon") : null;
          if (mapTaxon != null) {
            boolean tooLarge = TaxonPages.isMapTooLarge(mapTaxon.getRank());
            if (tooLarge) request.setAttribute(TaxonPages.MAP_TOO_LARGE, Boolean.TRUE);
            request.setAttribute(TaxonPages.HAS_MAP, tooLarge || (map != null && map.hasPoints()));
          }

          if (map != null) {
            String title = map.getTitle();
            s_log.debug("BigMapAction.execute() title:" + title);
			session.setAttribute("title", title);          
            session.setAttribute("map", map);
            // dynamicMap.jsp reads these (2026-12-21): the map, its title and its taxon (set in getMap) are this
            // request's own. The session copies stay for the pages that still read them.
            request.setAttribute("map", map);
            request.setAttribute("mapTitle", title);
            return mapping.findForward("success");
          }

        }  catch (SQLException sqle) {
            s_log.error("execute() e:" + sqle + " requestInfo:" + AntwebUtil.getRequestInfo(request));
        } catch (Exception e) {
            AntwebUtil.logStackTrace(e);        
        } finally {
            if (mapSlot) s_mapLimiter.release();
            DBUtil.close(connection, this, dbMethodName);
        }

        String message = "No map found for target:" + Html.esc(HttpUtil.getTarget(request));
        s_log.info("execute() message:" + message + " taxonName:" + taxonName + " specimenCode:" + specimenCode + " locality:" + localityKey + " collectionCode:" + collectionCode);
        //http://www.antweb.org/bigMapReq.do?name=microps&genus=nylanderia&rank=species&project=worldants
        request.setAttribute("message", message);
        return mapping.findForward("message");
    }
    
    private Map getMap(Project project, String taxonName, String specimenCode, String localityKey, String collectionCode
        , int geolocaleId, String museumCode, boolean geolocaleFocus, Connection connection, HttpServletRequest request) throws SQLException {
        
        HttpSession session = request.getSession();
        Map thisMap = null;
        //s_log.info("BigMapAction.getMap() project:" + project + " geolocaleId:" + geolocaleId + " taxonName:" + taxonName + " specimenCode:" + specimenCode);
                     
        // Taxon map.  
        if (taxonName != null && !"".equals(taxonName)) {
          //A.log("getMap() taxonName:" + taxonName);
          Taxon taxon = new TaxonDb(connection).getTaxon(taxonName);
          if (taxon != null) {
          
            LocalityOverview localityOverview = project;
            if (geolocaleId > 0) {
              localityOverview = GeolocaleMgr.getGeolocale(geolocaleId);
            }

            // a genus: split dots where species share a locality, as on the map of a search (24 Dec 2026)
            thisMap = Map.enlarged(taxon, localityOverview, connection, geolocaleFocus);

            A.log("getMap() localityOverview:" + localityOverview + " geolocaleFocus:" + geolocaleFocus + " taxon:" + taxon);

            if (taxon.getName() == null || "".equals(taxon.getName())) AntwebUtil.log("getMap() getName:" + taxon.getName() + " title:" + thisMap.getTitle() + " taxon:" + taxon + " localityOverview:" + localityOverview + " geolocaleFocus:" + geolocaleFocus);
            //A.log("getMap() taxon:" + taxon + " taxonName:" + taxon.getTaxonName() + " name:" + taxon.getName());
            session.setAttribute("taxon", taxon);
            request.setAttribute("mapTaxon", taxon);
          } else {
            String message = "BigMapAction.getMap(" + project + ", " + taxonName + ", " 
              + specimenCode + ", " + localityKey + ", " + collectionCode + ", ...) taxon not found.";
            LogMgr.appendLog("notFound.txt", message);
            session.setAttribute("taxon", null);
          }
        } else

        if (localityKey != null && !"".equals(localityKey)) {
          //s_log.warn("getMap() locality:" + localityKey);
          Locality locality = null;
          try {
            locality = new LocalityDb(connection).getLocalityByCodeOrName(localityKey);
          } catch (SQLException e) {
            s_log.warn("getMap() 1 e:" + e);
          }
          if (locality != null) {
            thisMap = new Map(locality);
            //if (thisMap != null) s_log.warn("getMap() fetched: locality:" + localityKey);
          }
        } else 
         
        if (collectionCode != null && !"".equals(collectionCode)) {
          //s_log.warn("getMap() collectionCode:" + collectionCode);
          Collection collection = null;
          try {
            collection = new CollectionDb(connection).getCollection(collectionCode);
          } catch (SQLException e) {
            s_log.warn("getMap() 2 e:" + e);
          }
          if (collection != null) {
            thisMap = new Map(collection);
            //if (thisMap != null) s_log.warn("getMap() fetched: " + collectionCode);
          }
        } else 
           
        if (specimenCode != null && !"".equals(specimenCode)) {
          Locality locality = null;
            boolean exists = new SpecimenDb(connection).exists(specimenCode);
            A.log("getMap() SpecimenCode:" + specimenCode + " exists:" + exists);
            if (!exists) return null;
            ArrayList<String> arrayList = new ArrayList<>();
            arrayList.add(specimenCode);
            thisMap = new Map(arrayList, connection);
        } else
        
        if (geolocaleId > 0) {
          ObjectMapDb objectMapDb = new ObjectMapDb(connection);
          thisMap = objectMapDb.getGeolocaleMap(geolocaleId);
        } else
        
        if (museumCode != null) {
          ObjectMapDb objectMapDb = new ObjectMapDb(connection);
          thisMap = objectMapDb.getMuseumMap(museumCode);        
        }

        //A.log("getMap() end map:" + thisMap.getMapName() + " " + thisMap.getDisplayMapHashCounts());
        return thisMap;
    }

    private Map getMapFromSession(HttpSession session) {
        Map thisMap = null;

        // get the map from the request parameters, or from the session
        //A.log("getMapFromSession()");
        Taxon thisTaxon = (Taxon) session.getAttribute("taxon");
        if (thisTaxon != null && thisTaxon.getMap() != null) {
            thisMap = thisTaxon.getMap();
        } else {
            thisMap = (Map) session.getAttribute("map");
        }
        
        return thisMap;
    }
    
    private void logMap(Map thisMap, String taxonName, String specimen, String locality, String collectionCode) {
        if (!thisMap.isLocality() && !thisMap.isCollection()) {
          // must be specimen or taxon
          if (taxonName != null && !taxonName.equals("")) {
            s_log.warn("request for taxon:" + taxonName + " map.taxonName:" + thisMap.getTaxonName());
          } 
          if (specimen != null && !specimen.equals("")) {
            s_log.warn("request for specimen:" + specimen + " map.taxonName:" + thisMap.getTaxonName());
          }
        }   
        if (thisMap.isLocality()) {
          if (locality == null) {
            s_log.warn("map.isLocality but locality is null");
          } else if (locality.equals(thisMap.getLocalityCode())) {
            s_log.warn("locality/map name equality");
          } else {
            s_log.warn("NOT locality/map name equality.  locality:" + locality + " map.localityName:" + thisMap.getLocalityCode());           
          }
        }
        if (thisMap.isCollection()) {
          if (collectionCode == null) {
            s_log.warn("map.isCollection but collectionCode is null");
          } else if (collectionCode.equals(thisMap.getCollectionCode())) {
            s_log.warn("collection/map name equality.");
          } else {
            s_log.warn("NOT collection/map name equality.  collectionCode:" + collectionCode + " map.collectionCode:" + thisMap.getCollectionCode());          
          }
        }
    }      

}
