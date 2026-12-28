package org.calacademy.antweb;

import java.util.*;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.*;
import javax.sql.DataSource;

import org.apache.struts.action.*;

import java.sql.*;
import java.io.*;
import java.util.Date;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;

import org.calacademy.antweb.util.*;

/**
 * /taxonomicPage.do: a place's list of subfamilies, genera or species (taxonomicPage.jsp). images=true gives the
 * images view, isImaged=false the unimaged names, statusSet the view (Valid, Curated, All specimen names, Fossil;
 * StatusSet, ListView; Brian Fisher 2026-11-02). The old specimen=true ("Show Specimen Taxa", later "Names from:
 * Specimens collected here") opens All specimen names when no statusSet is given; nothing is kept in the session.
 * Checks the rank (subspecies refused) and the place (OverviewMgr); a species list of all of AntWeb or the AntCat list
 * with images (not isImaged=false) needs a login. TaxaPage.fetchChildren reads the view's rows; findUnimaged,
 * findGenusOnly, findPlaceSpecimens (species lists) and findGenusRows (genus lists: Species in the view, Not curated
 * (stored nightly, home.PlaceGenusCurationDb), species imaged, the genus rows the view shows) add the rest. Request attribute taxaPage. Docs: docs/flows/places.md,
 * docs/numbers.md rows 38 to 42. Tests: tests/e2e/test_numbers_lists.py, test_status_choice.py, test_list_sources.py.
 */
public final class TaxaPageAction extends AntwebAction {

    private static final Log s_log = LogFactory.getLog(TaxaPageAction.class);

    /** genera=nospecies on a museum's genus list: only the genera held with no species identified (D-725, 27 Dec 2026). */
    public static final String GENERA_PARAM = "genera";
    public static final String NO_SPECIES = "nospecies";
    /** genera=higher: its specimens identified only to subfamily or family. */
    public static final String HIGHER_ONLY = "higher";
    /** identified=genus on a species list in All specimen names: only the specimens identified only to genus (D-728). */
    public static final String IDENTIFIED_PARAM = "identified";

    public ActionForward execute(ActionMapping mapping, ActionForm form,
        HttpServletRequest request, HttpServletResponse response)
        throws IOException, ServletException {

        HttpUtil.setUtf8(request, response);       

        Login accessLogin = LoginMgr.getAccessLogin(request);

        Date startTime = new Date(); // for AntwebUtil.finish(request, startTime);

        ActionForward a = Check.init(Check.TAXON, request, mapping); if (a != null) return a;
        ActionForward d = Check.valid(request, mapping); if (d != null) return d;

        Locale locale = getLocale(request);
        HttpSession session = request.getSession();

        String rank = request.getParameter("rank");

        if (ProjectMgr.hasMoved(request, response)) return null;

        boolean withImages = "true".equals(request.getParameter("images"));     // Mark.  Temp.  True creates performance problems;

        if (AntwebProps.isDevMode() && withImages) {  // If the server is struggling, this would be good functionality to restrict.
            ActionForward c = Check.loginValid(request, mapping); if (c != null) return c;
        }

        boolean withTaxa = true;

        // specimen=true (old links): the view All specimen names, unless the address names a view (2026-11-02). The
        // session no longer keeps it (a choice made on one page never carries to the next, 2026-10-29).
        boolean withSpecimen = "true".equals(request.getParameter("specimen"));
        session.removeAttribute("specimenTaxa");

        String simpleStr = request.getParameter("simple");
        boolean simple = "true".equals(simpleStr);

        String isImaged = request.getParameter("isImaged");
        //A.log("execute() isImaged:" + isImaged);
        
        TaxaPageForm taxaPageForm = (TaxaPageForm) form;
		String caste = Caste.getCaste(taxaPageForm.getCaste(), request);
  	    //A.log("execute() rank:" + rank + " caste:" + caste + " formCaste:" + taxaPageForm.getCaste());

        String[] testStrings = {rank, simpleStr, isImaged, caste};
        if (HttpUtil.hasIllegalChars(testStrings, request)) {
          request.setAttribute("message", "Illegal characters.");
          return mapping.findForward("message");
        }

        Overview overview = null;
        try {
            overview = OverviewMgr.getAndSetOverview(request);
        } catch (AntwebException e) {
            return OverviewMgr.returnMessage(request, mapping, e);
        }

        if (AntwebMgr.isServerInitializing(overview)) {
          request.setAttribute("message", "One moment please, MuseumMgr is initializing.");
          return mapping.findForward("message");
        }

        TaxaPage taxaPage = new TaxaPage();
        taxaPage.setRequest(request);
        taxaPage.setBrowserParams(rank, overview);

        if (rank != null) {
          Connection connection = null;
          String dbMethodName = DBUtil.getDbMethodName("TaxaPageAction.execute()");

          if (HttpUtil.tooBusyForBots(request)) { return HttpUtil.sendMessage(request, mapping, "Too busy for bots."); }

          //int uniqueNumber = AntwebUtil.getRandomNumber();
          try {
            DataSource dataSource = getDataSource(request, "conPool");
            connection = DBUtil.getConnection(dataSource, dbMethodName, HttpUtil.getTarget(request));

            SessionRequestFilter.processRequest(request, connection);

            //s_log.info("execute() uniqueNumber:" + uniqueNumber + " request:" + HttpUtil.getTarget(request));
            /*
              Some TaxaPageAction requests are not getting closed. Here we are logging a number
              when opened. Next we can see which request is not being closed by looking for the 
              same number below.
            */

            //if (overview instanceof Adm1) A.log("execute() overview:" + overview + " parent:" + overview.getParentName());
			if (overview == null) {
			  request.setAttribute("message", "overview not found");
			  return mapping.findForward("message");
			}        

            if (!Rank.isValid(rank)) {
                String message = "invalid rank:" + Html.esc(rank);
				s_log.info("execute() " + message); 
				request.setAttribute("message", message);
				return mapping.findForward("message");
            }

 			if ("species".equals(rank)
			  && (
			     Project.ALLANTWEBANTS.equals(overview.getName())
			  || Project.WORLDANTS.equals(overview.getName())
			  )
			  && !"false".equals(isImaged)
			  && withImages
			  && !LoginMgr.isLoggedIn(request)
			  ) {
			    // Compared by name and without "overview == null" (2026-10-29): before, the check could never be true.
				String message = "Sorry, due to resultset size, this is an unreasonable request.  Rank:" + Html.esc(rank) + " overview:" + Html.esc(overview);
				s_log.info("Execute() " + message); 
				request.setAttribute("message", message);
				return mapping.findForward("message");
			}

              String data = null;

              // Caching Logic Part I
              boolean isGetCache = "true".equals(request.getParameter("getCache"));  //fieldGuideForm.getGetCache()));  // this forces the fetching from cache if available.
              boolean isGenCache = "true".equals(request.getParameter("genCache"));   //fieldGuideForm.getGenCache());
              if (withImages && !isGenCache) {

                  boolean fetchFromCache = false && AntwebCacheMgr.isFetchFromCache(accessLogin, isGetCache);


                  // Return a cache paged if not logged in, and cached.
                  //A.log("execute() getCache:" + isGetCache);

                  if (fetchFromCache) {
                      // was: data = AntwebCacheMgr.fetchFromCache("taxaPage", project, rank);
                      data = AntwebCacheMgr.fetchFromCache("taxaPage", overview.getName(), rank);
                      if (data != null) {
                          //if (AntwebProps.isDevOrStageMode())
                          s_log.info("execute() Fetched cached page.  Rank:" + rank + " overview:" + overview + " cacheType:taxaPage");
                          PrintWriter out = response.getWriter();
                          out.println(data);
                          return null;
                      } else {

                          if (isGetCache) {
                              String message = "not fetched from cache.  Rank:" + Html.esc(rank) + " overview:" + Html.esc(overview) + " cacheType:taxaPage";
                              //if (AntwebProps.isDevOrStageMode())
                              s_log.info("Execute() " + message);
                              request.setAttribute("message", message);
                              return mapping.findForward("message");
                          }
                      }
                  }
              }

            String requestStatusSet = request.getParameter("statusSet");
            if (withSpecimen && (requestStatusSet == null || requestStatusSet.isEmpty())) requestStatusSet = StatusSet.LIST_ALL;
            String statusSetStr = StatusSet.getStatusSet(requestStatusSet, request, overview);
			String statusSetSize = StatusSet.getStatusSetSize(request);
            taxaPage.setStatusSetStr(statusSetStr);
            taxaPage.setStatusSetSize(statusSetSize);
            
            if (Rank.SUBSPECIES.equals(rank)) {
                String message = "Subspecies not supported for taxonomic page. Use species.";
                s_log.error("execute() " + message + " " + HttpUtil.getRequestInfo(request));
                request.setAttribute("message", message);
                return mapping.findForward("message");
            }


// no double
            //taxaPage.setOverview(overview);
            //A.log("execute() overview:" + overview);
            // 2026-11-02: the Fossil button only when the list has fossil names here (one EXISTS query)
            ListView.setHasFossil(request, connection, overview, rank, null, null);
            // the place page's Species as counted nightly (the Valid header's "of N", 2026-11-04)
            try { request.setAttribute("placeViewTotals", new org.calacademy.antweb.home.PlaceViewTotalDb(connection).read(overview)); }
            catch (SQLException e) { s_log.warn("execute() placeViewTotals e:" + e); }
            // 2026-11-02 (speed): a genus or species list reads the place's specimens once, for its specimen half, its genus
            // rows and its source icons (review of #316: the species lists' Curated default had a specimen scan per query)
            // (species lists only where the view adds the names of specimens collected there: not museums or bioregions).
            // Genus lists read the names stored by the nightly count (place_specimen_name), not the specimen table.
            if ((Rank.GENUS.equals(rank) && ListView.readsPlaceSpecimens(overview)) || (Rank.SPECIES.equals(rank) && ListView.addsSpecimenNames(overview))) taxaPage.loadCollected(connection, overview, rank);
            String successMsg = taxaPage.fetchChildren(connection, overview, rank, withImages, withTaxa, withSpecimen, true, caste, StatusSet.listStatusSet(statusSetStr, overview.getName())); //, orderBy); list choice -> its criteria (2026-10-30)
            // String successMsg = "SUCCESS!";
            if (successMsg != null) {
                request.setAttribute("message", successMsg);
                return mapping.findForward("message");
            }
            // Q12 (2026-10-22): "Unimaged" = no photo of the ant anywhere in AntWeb (label photos do not count).
            if ("false".equals(isImaged)) taxaPage.findUnimaged(connection);
            // 2026-12-21: the species images view without a caste choice counts "imaged" by the same rule as the place page.
            if (withImages && Rank.SPECIES.equals(rank) && Caste.DEFAULT.equals(caste)) taxaPage.findAntImaged(connection);
            // 2026-12-22 (Brian Fisher, from the page of Mayotte): Shot "All" with fourth=map shows a small map of each
            // row's species or genus within the place instead of the label; the maps of the page from one query.
            // fourth=specimen (the same day): where the specimen of each row's photographs was collected; one query too.
            String rowMapsShot = HttpUtil.shotView(request);
            String rowMapsKind = ImageRowMaps.shown(rowMapsShot, request.getParameter(ImageRowMaps.FOURTH));
            if (withImages && !ImageRowMaps.LABEL.equals(rowMapsKind)) {
              String rowMapsPlace = ImageRowMaps.placeCondition(overview.getSearchCriteria());
              if (ImageRowMaps.offered(rowMapsShot, rank, rowMapsPlace)) {
                ImageRowMaps.Points rowMaps = ImageRowMaps.SPECIMEN.equals(rowMapsKind)
                    ? ImageRowMaps.loadSpecimens(connection, ImageRowMaps.rowCodes(taxaPage.getChildren()))
                    : ImageRowMaps.load(connection, rank, rowMapsPlace);
                if (rowMaps != null) {
                  request.setAttribute("rowMapsJson", rowMaps.toJson());
                  request.setAttribute("rowMapsKind", rowMapsKind);
                  // a small place (Mayotte): its stored box is the view of every map of the page; no query
                  String rowMapsView = ImageRowMaps.placeViewJson(ImageRowMaps.placeBox(overview));
                  if (ImageRowMaps.MAP.equals(rowMapsKind) && rowMapsView != null) request.setAttribute("rowMapsView", rowMapsView);
                }
              }
            }
            // 2026-10-28: the specimens identified to genus only, for the line under the species list (not in All
            // specimen names, which lists those names itself); 2026-11-02: the place's specimens by name (source icons).
            if (Rank.SPECIES.equals(rank)) {
              if (!StatusSet.LIST_ALL.equals(statusSetStr) && !StatusSet.LIST_NOT_CURATED.equals(statusSetStr)) taxaPage.findGenusOnly(connection, overview);
              taxaPage.findPlaceSpecimens(connection, overview);
              // 2026-11-03: names removed from the list are shown in All specimen names, marked
              if (StatusSet.LIST_ALL.equals(statusSetStr)) taxaPage.findDisputes(connection, overview);
            }
            // 27 Dec 2026 (D-728): "Move specimens identified only to genus to a separate link below the header. Include the
            // number of specimen records in that link": the "(indet)" rows have a list of their own (not on the Images tab)
            if (Rank.SPECIES.equals(rank) && !withImages && !"false".equals(isImaged) && ListView.countsWhatIsHeld(overview, statusSetStr) && taxaPage.getChildren() != null) {
              java.util.ArrayList<Taxon> unidentified = new java.util.ArrayList<>();
              for (Taxon t : taxaPage.getChildren()) if (org.calacademy.antweb.home.PlaceNameGroups.isUnidentified(t)) unidentified.add(t);
              request.setAttribute("unidentifiedRecords", taxaPage.unidentifiedSpecimens(unidentified));
              request.setAttribute("unidentifiedWords", org.calacademy.antweb.home.PlaceNameGroups.tally(unidentified).unidentifiedWords());
              boolean onlyThem = Rank.GENUS.equals(request.getParameter(IDENTIFIED_PARAM));
              if (onlyThem) request.setAttribute("onlyUnidentified", Boolean.TRUE);
              taxaPage.getChildren().removeIf(t -> org.calacademy.antweb.home.PlaceNameGroups.isUnidentified(t) != onlyThem);
            }
            // 2026-11-02: the genus rows in the view: Species, Not curated, species imaged, and the rows the view shows.
            if (Rank.GENUS.equals(rank)) taxaPage.findGenusRows(connection, overview, statusSetStr);
            // 27 Dec 2026 (D-725): of a museum's genera those without a species-level identification (genera=nospecies),
            // or the specimens identified only to subfamily or family, a row a subfamily (genera=higher); each has its
            // link, and the genus and subfamily lists themselves show no such placeholder rows
            if (!Rank.SPECIES.equals(rank) && ListView.countsWhatIsHeld(overview, statusSetStr) && taxaPage.getChildren() != null) {
              ListView.GenusRows heldRows = taxaPage.getGenusRows();
              String which = heldRows == null ? null : request.getParameter(GENERA_PARAM);
              int higher = 0;
              if (heldRows != null) for (Taxon t : taxaPage.getChildren()) if (org.calacademy.antweb.home.PlaceNameGroups.isPlaceholderRow(t)) higher += heldRows.subfamilyOnlySpecimens(t.getTaxonName());
              boolean known = heldRows != null && heldRows.knowsSpecimens();
              boolean any = false;
              for (Taxon t : taxaPage.getChildren()) any = any || org.calacademy.antweb.home.PlaceNameGroups.isPlaceholderRow(t);
              request.setAttribute("higherRecords", known ? higher : any ? -1 : 0);   // -1: there are some, not counted
              if (HIGHER_ONLY.equals(which)) {
                taxaPage.getChildren().removeIf(t -> !org.calacademy.antweb.home.PlaceNameGroups.isPlaceholderRow(t) || (known && heldRows.subfamilyOnlySpecimens(t.getTaxonName()) <= 0));
                request.setAttribute("heldOnly", HIGHER_ONLY);
              } else {
                taxaPage.getChildren().removeIf(t -> org.calacademy.antweb.home.PlaceNameGroups.isPlaceholderRow(t) || (NO_SPECIES.equals(which) && !heldRows.noSpeciesIdentified(t)));
                if (NO_SPECIES.equals(which)) request.setAttribute("heldOnly", NO_SPECIES);
              }
            }
            // 2026-11-03 (B77): the subfamily rows' Genera in the view (the genus rows of their browse pages in that view).
            if (Rank.SUBFAMILY.equals(rank)) taxaPage.findSubfamilyRows(connection, overview, statusSetStr);

//         if (HttpUtil.getTarget(request).contains("ionName=Oceania") && (AntwebProps.isDevMode() || LoginMgr.isMark(request))) { s_log.warn("MarkNote() break:" + HttpUtil.getTarget(request)); return (mapping.findForward("error"));}
// Doubled

            /* 
              With withImages set, a request like this will take 2/5 minutes...  Really?
              http://localhost/antweb/taxonomicPage.do?rank=genus&project=allantwebants                
            */

/*
            // Caching Logic Part II
            if (false && withImages && !isGenCache && !isGetCache) {
              //int busy = DBStatus.getNumBusyConnections(dataSource);
                int busy = DBStatus.getNumBusyConnections(connection);
                AntwebCacheMgr.finish(request, connection, busy, startTime, "taxaPage", overview, rank);
            }
*/

            //if (overview instanceof Adm1) A.log("execute() overview:" + overview + " parent:" + overview.getParentName());
          } catch (SQLException e) {
            if (!HttpUtil.isBot(request) || AntwebProps.isDevMode()) {
                s_log.error("execute() e:" + e + " requestInfo:" + HttpUtil.getShortRequestInfo(request));
            }
          } finally {
            DBUtil.close(connection, this, dbMethodName);
            //s_log.info("execute() closing uniqueNumber:" + uniqueNumber);
          }

          request.setAttribute("taxaPage", taxaPage);
        }

        // Set a transactional control token to prevent double posting
        saveToken(request);
        
        // A.log("execute() children:" + taxaPage.getChildren() + " simple:" + simple);                      

        if (taxaPage.getChildren() == null) {
            return mapping.findForward("failure");
        }

        return mapping.findForward("success");
    }
}
