package org.calacademy.antweb.search;

import org.calacademy.antweb.*;

import java.io.IOException;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import javax.sql.DataSource;

import org.apache.struts.action.*;
import org.apache.struts.extras.actions.DispatchAction;

import java.sql.*;
import java.util.ArrayList;
import java.util.Date;

import org.calacademy.antweb.util.*;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;

/**
 * /advancedSearch.do and /recentSearchResults.do (a DispatchAction on searchMethod), public. advancedSearch: the
 * specimen list one page of 200 at a time (SearchPaging, mediumConPool), or all matching specimens (up to 50,000;
 * admins 1,000,000) by subfamily, genus or species or as a map, 3 such searches at a time for visitors without a
 * login; the results stay in the session for the follow-up pages. recentImageSearch: recently uploaded images;
 * descEditSearch is left over. Reads table specimen (and image, taxon, ant_group); logs to searches.txt. Docs:
 * docs/flows/search.md. Tests: tests/e2e/test_search_pages.py, test_download_guards.py, test_numbers_search.py.
 */
public final class SearchAction extends DispatchAction {

    private static final Log s_log = LogFactory.getLog(SearchAction.class);
    private static final Log s_searchLog = LogFactory.getLog("searchLog");

    // Per thread (2026-10-26, finding F13): as a plain static int, an administrator's search (or a map built by
    // the nightly run) raised the limit for every visitor's search running at the same moment.
    private static final ThreadLocal<Integer> tempSpecimenSearchLimit = ThreadLocal.withInitial(() -> -1);
    // Searches that load every matching specimen (by taxon, maps) at once for visitors who are not logged in
    // (2026-10-28): each holds a connection and up to 50,000 rows; the specimen list is paged and not limited.
    private static final ConcurrencyLimiter s_fullSearchLimiter = new ConcurrencyLimiter(3);
    /** Without a choice, the switch Names is counted only for a search below this many specimens (not the raised limit of an administrator). */
    public static final int NAMES_COUNT_MAX = 50000;
    public static int specimenSearchLimit = 50000;   // default can be overridden with setTempSpecimenSearchLimit()
    public static final int devSpecimenSearchLimit = 10000;
    public static final int noSpecimenSearchLimit = 1000000;


	public ActionForward execute(ActionMapping mapping, ActionForm form,
		HttpServletRequest request, HttpServletResponse response)
		throws IOException, ServletException {

        String requestInfo = AntwebUtil.getRequestInfo(request);

        //if (true || AntwebProps.isDevMode()) s_log.warn("execute() set activeSession.");
        request.getSession().setAttribute("activeSession", Boolean.TRUE);

        // These needs to happen, if only because MapResults will use the project from the session.
        OverviewMgr.setOverview(request, null);
        Connection connection = null;
        String dbMethodName = DBUtil.getDbMethodName("SearchAction.execute()");
        try {
          DataSource dataSource = org.calacademy.antweb.util.AntwebDataSources.get(request.getServletContext(), "conPool");
          connection = DBUtil.getConnection(dataSource, dbMethodName);

          ActionForward b = Check.busy(connection, request, mapping); if (b != null) return b;
          // Only the busy check uses this connection: the search takes its own (2026-10-28: it was held, idle,
          // for the whole search, two connections per request).
          DBUtil.close(connection, this, dbMethodName);
          connection = null;

          String target = HttpUtil.getTarget(request);

          // recentImageSearch, descEditSearch, advancedSearch
          String searchMethod = HttpUtil.getParamValue("searchMethod", request);
          //A.log("execute() searchMethod:" + searchMethod);
          String searchType = null;
          if (searchMethod != null) {
	        if (searchMethod.equals("advancedSearch")) searchType = "advancedSearch";
            if (searchMethod.equals("descEditSearch")) searchType = "descEditSearch";
            if (searchMethod.equals("recentImageSearch")) {
              int searchTypeIndex = target.indexOf("recentImageSearch");
              int ampersandIndex = target.indexOf("&", searchTypeIndex);
              if (ampersandIndex < 0) {
                String message = "RecentImageSearch was expecting ampersand parameter searchTypeIndex:" + searchTypeIndex;
                return HttpUtil.sendMessage(request, mapping, message);
              }
              String nextChar = target.substring(ampersandIndex, ampersandIndex + 1);
              s_log.debug("execute() nextChar:" + nextChar);
              if ("&".equals(nextChar)) {
                searchType = "recentImageSearch";
              } else {
                String message = "RecentImageSearch with bad nextChar:" + Html.esc(nextChar) + " target:" + Html.esc(target);
                return HttpUtil.sendMessage(request, mapping, message);
              }
            }
          }

          if (form instanceof RecentImagesForm && HttpUtil.isPost(request)) {
            s_log.debug("execute() form is RecentImagesForm");
            searchType = "recentImageSearch";
          }
          
          //A.log("searchType:" + searchType + " target:" + target);
          if (searchType != null) {
            return super.execute(mapping, form, request, response);
          } else if ((searchMethod == null || searchMethod.isEmpty()) && !HttpUtil.isPost(request) && (request.getQueryString() == null || request.getQueryString().isEmpty())) {
             // the bare address: a page to search from, not an error (2026-12-27)
             return new ActionForward(target != null && target.contains("recentSearchResults.do")
                 ? "/recentSearchResults.do?searchMethod=recentImageSearch&daysAgo=30" : "/filters.do", true);
          } else {
             int caseNumber = AntwebUtil.getCaseNumber();
             String shortTarget = target;
             shortTarget = target.substring(0);
             s_log.warn("execute() case#:" + caseNumber + " searchType null for target:" + shortTarget + "...");
             return HttpUtil.sendMessage(request, mapping, "This address is not a complete search. <a href=\"" + AntwebProps.getDomainApp() + "/filters.do\">Open Advanced search</a> to start one.");
          }           
        } catch (SearchException e) {
          s_log.error("execute() se:" + e);
          return HttpUtil.sendMessage(request, mapping, Html.esc(e.getMessage()));
        } catch (NoSuchMethodException e) {
            s_log.error("execute() nsme:" + e);
            return HttpUtil.sendMessage(request, mapping, "The search could not be run.");  // was a blank page (2026-10-28)
        } catch (SQLException e) {
            s_log.error("execute() e:" + e + " " + HttpUtil.getRequestInfo(request));
            return HttpUtil.sendMessage(request, mapping, "The search could not be run. Please try again.");
        } catch (Exception e) {
          s_log.error("execute() e:" + e);
          AntwebUtil.logStackTrace(e);
          return HttpUtil.sendMessage(request, mapping, "The search could not be run.");
        } finally {
            DBUtil.close(connection, this, dbMethodName);
        }
    }

    private void searchLog(String str) {
      s_searchLog.info(str);
      LogMgr.appendLog("searches.txt", str, true);
    }

    public ActionForward advancedSearch(ActionMapping mapping, ActionForm form,
        HttpServletRequest request, HttpServletResponse response)
          throws IOException, ServletException, SearchException, SQLException {

        AdvancedSearchForm advancedSearchForm = (AdvancedSearchForm) form;

        SearchParameters searchParameters = new SearchParameters(advancedSearchForm);
        // The Family box of the search page (23 Dec 2026): "Formicidae (ants)" is formicidae; sent empty, the box
        // was cleared and every family is searched. A search for ants only that finds nothing says when other
        // families match (OtherFamilies.html, written by search/searchNoResults.jsp).
        searchParameters.setFamily(OtherFamilies.family(searchParameters.getFamily()));
        String familyParam = request.getParameter("family");
        searchParameters.setFamilyCleared(familyParam != null && familyParam.trim().isEmpty());
        request.setAttribute("otherFamiliesSearch", searchParameters);

        String resultRank = advancedSearchForm.getResultRank();
        if (!Rank.isLegit(resultRank)) resultRank = "specimen";
        // an output the search does not know is the list (2026-12-21: output=speciesList gave a blank page)
        String output = Output.known(advancedSearchForm.getOutput());
        s_log.debug("advancedSearch() resultRank:" + resultRank + " output:" + output); // statusSet:" + searchParameters.getStatusSet());

        /* Just use specimen as default. See above 3 lines.
        if (!Rank.isLegit(resultRank)) {
            int caseNumber = AntwebUtil.getCaseNumber();
            String message = "case#:" + caseNumber + ". Rank:" + resultRank + " not valid. Please report behavior to " + AntwebUtil.getAdminEmail();
            s_log.warn("advancedSearch() " + message);
            return HttpUtil.sendMessage(request, mapping, message);
        }
*/
        // What was searched, said under the heading of every result view (web/search/searchSummary.jsp, 2026-12-21).
        // A view of ticked names (ticked=1) shows the search as typed: the name criterion of the whole search (allName),
        // not the ticked names, which the notice under the line lists (22 Dec 2026).
        request.setAttribute("searchSummaryLine", "1".equals(request.getParameter("ticked"))
            ? AdvancedSearchAction.getSearchLineOfAll(searchParameters, request.getParameter("allName"), request.getParameter("allSearchType"))
            : AdvancedSearchAction.getSearchLine(searchParameters));
        // the same line with its names and places linked to their pages (searchSummary.jsp; D-699)
        request.setAttribute("searchSummaryHtml", AdvancedSearchAction.getSearchLineHtml(searchParameters, "1".equals(request.getParameter("ticked")),
            request.getParameter("allName"), request.getParameter("allSearchType"), AntwebProps.getDomainApp()));
        // Hints for a search that finds nothing (web/search/searchNoResults.jsp): a year as a date, a collector's initials.
        java.util.List<String> searchHints = SearchHints.of(searchParameters);
        // (an old name: OldNameNote, written by the same page with its links)
        request.setAttribute("searchHints", searchHints);
        // Red-flagged specimens the search leaves out (Brian Fisher, 23 Dec 2026): counted once here for every view,
        // said in one line with a link by the top part (search/resultTop.jsp). Not for a download (a file has no line).
        if (!Output.DOWNLOAD.equals(output)) {
            AdvancedSearchAction redFlagCount = new AdvancedSearchAction();
            redFlagCount.setServlet(servlet);
            request.setAttribute("redFlaggedNotShown", redFlagCount.redFlaggedNotShown(request, searchParameters));
        }
        return doAdvancedSearch(searchParameters, resultRank, output, request, response, mapping);
    }

    /** What a visitor is told when too many searches that are not paged run at once. */
    public static final String BUSY = "Too many searches of this kind are running. Please try again in a minute, or log in.";

    /**
     * The answer to a visitor's search that has to wait (a visitor, 22 Dec 2026: it was a bare message page): the
     * page of an empty result with the top part of every result view (web/search/resultTop.jsp): the heading of the
     * view asked for, the Searched line with Edit search (set by advancedSearch before the search runs), the tools,
     * the sentence as the count line and a Try again link to the same address (search/searchNoResults.jsp). The
     * page gets an empty result of its own with the request, so it shows no rows an earlier search left in the
     * session, and the session is not changed. The HTTP status is as before (200).
     */
    private ActionForward busy(HttpServletRequest request, ActionMapping mapping) {
        request.setAttribute("advancedSearchResults", new AdvancedSearchResults());
        request.setAttribute("resultEmptyLine", BUSY);
        request.setAttribute("resultBusy", Boolean.TRUE);
        request.setAttribute("isSearchPage", "true");
        return mapping.findForward("advanced");
    }

/*
	at org.calacademy.antweb.search.GenericSearch.getListFromRset(GenericSearch.java:621)
	at org.calacademy.antweb.search.AdvancedSearch.createInitialResults(AdvancedSearch.java:308)
	at org.calacademy.antweb.search.AdvancedSearch.setResults(AdvancedSearch.java:340)
	at org.calacademy.antweb.search.GenericSearch.getResults(GenericSearch.java:46)
	at org.calacademy.antweb.search.AdvancedSearchAction.getSearchResults(AdvancedSearchAction.java:198)
	at org.calacademy.antweb.search.SearchAction.doAdvancedSearch(SearchAction.java:117)
	at org.calacademy.antweb.search.SearchAction.advancedSearch(SearchAction.java:100)
	*/
    private ActionForward doAdvancedSearch(SearchParameters searchParameters, String resultRank, String output
        , HttpServletRequest request, HttpServletResponse response, ActionMapping mapping) 
        throws IOException, ServletException, SearchException, SQLException {

      boolean fullSearchSlot = false;
      try {
        // No limit for an administrator, except on the lists by genus and subfamily: above the limit those are counted over
        // the whole search by one grouped query (wholeOfSearch below), complete and in seconds. Without a limit every specimen
        // was read (all ants by genus 62 s, by subfamily a timeout, on staging; 24 Dec 2026).
        if (LoginMgr.isAdmin(request) && !isGroupedList(resultRank, output)) {
          SearchAction.setTempSpecimenSearchLimit(noSpecimenSearchLimit);   
          s_log.debug("doAdvancedSearch() use limit:" + noSpecimenSearchLimit);
        }

        HttpSession session = request.getSession();

        // The specimen list is paged (SearchPaging, 2026-10-21): a COUNT and one page of rows.
        if ((resultRank == null || "".equals(resultRank) || ResultRank.SPECIMEN.equals(resultRank))
            && (output == null || "".equals(output) || Output.LIST.equals(output))) {
          return doPagedSpecimenSearch(searchParameters, request, mapping);
        }
        if (Output.FIELD_GUIDE.equals(output)) return doFieldGuide(searchParameters, request, mapping);
        if (Output.DOWNLOAD.equals(output)) {
            // The specimen records of the search: a login first (Brian Fisher, 23 Dec 2026: "Downloads need a login
            // again"; open to visitors for one day, 2026-12-22). A visitor gets a redirect to the log-in page, which
            // says why and returns to the result view they were on (util.DownloadLogin). The cap of a logged-in user:
            // DownloadLogin.cap.
            if (!ResultRank.isTaxonRank(resultRank)) {
                ActionForward loginFirst = org.calacademy.antweb.util.DownloadLogin.forSearch(request);
                if (loginFirst != null) return loginFirst;
                return doDownloadSpecimens(searchParameters, request, response, mapping);
            }
            // a list by species, genus or subfamily: its table (names and counts, no specimen records; open to every
            // visitor), from the full search below
        }
        if (Output.COMPARE_IMAGES.equals(output) || Output.VIEW_IMAGES.equals(output)) {
            // Its two queries read every matching specimen with an image: for visitors who are not logged in, a few
            // at a time, like the other searches that are not paged.
            boolean acquired = false;
            if (LoginMgr.getAccessLogin(request) == null) {
                acquired = s_fullSearchLimiter.tryAcquire();
                if (!acquired) return busy(request, mapping);
            }
            try {
                return doCompareImages(searchParameters, request, mapping, Output.VIEW_IMAGES.equals(output));
            } finally {
                if (acquired) s_fullSearchLimiter.release();
            }
        }
        session.removeAttribute("advancedSearchPaging");

        if (LoginMgr.getAccessLogin(request) == null) {
          fullSearchSlot = s_fullSearchLimiter.tryAcquire();
          if (!fullSearchSlot) return busy(request, mapping);
        }

		Date startTime = new Date();
        String execTime = null;
        
        String types = searchParameters.getTypes();
        String imagesOnly = searchParameters.getImagesOnly();
        //A.log("doAdvancedSearch() imagesOnly:" + imagesOnly);

          String redFlagOption = searchParameters.getRedFlagOption();
          A.log("doAdvancedSearch() redFlagOption:" + redFlagOption);


        AdvancedSearchAction searchAction = new AdvancedSearchAction();
        searchAction.setServlet(servlet);

        // A list by genus or subfamily of a search above the limit is counted by the database and needs no specimen: it is
        // counted FIRST, and the specimens are read only when that fails or takes too long (25 Dec 2026: all ants by genus
        // read 50,000 specimens, 43 s on staging, before it was counted). Below the limit: one count more, and as before.
        TaxonTable.Whole wholeCounts = null;
        if (isGroupedList(resultRank, output) && !"1".equals(request.getParameter("ticked"))) {
            Connection wholeConnection = null;
            String wholeName = DBUtil.getDbMethodName("SearchAction.wholeCounts()");
            try {
                wholeConnection = DBUtil.getConnection(org.calacademy.antweb.util.AntwebDataSources.get(request.getServletContext(), "mediumConPool"), wholeName);
                AdvancedSearch wholeSearch = searchAction.buildSearch(wholeConnection, searchParameters);
                int total = wholeSearch.countPaged();
                if (countsWholeSearch(resultRank, total)) wholeCounts = wholeOfSearch(wholeSearch, resultRank, total, null,
                    LoginMgr.isAdmin(request) ? AdvancedSearch.TAXON_COUNTS_MAX_MS_ADMIN : AdvancedSearch.TAXON_COUNTS_MAX_MS);
            } catch (Exception e) {
                s_log.warn("doAdvancedSearch() the " + resultRank + " list is counted from the rows held, not the whole search e:" + e);
            } finally {
                DBUtil.close(wholeConnection, this, wholeName);
            }
        }

        // The switch Names on the Species list and the Map of a search (D-748): the choice restricts the search itself
        java.util.Map<String, Integer> namesCounts = namesOfViews(resultRank, output, request.getParameter("ticked")) ? new java.util.LinkedHashMap<>() : null;
        ArrayList<ResultItem> searchResults = wholeCounts != null ? new ArrayList<>()
            : namesCounts != null ? searchAction.getSearchResults(request, searchParameters, request.getParameter(CompareImages.NAMES_VIEW), namesCounts)
            : searchAction.getSearchResults(request, searchParameters);
        namesSwitch(request, namesCounts);
        // Rows the query returned, before "Images only" and "Types only" (2026-10-28): truncation is decided on these.
        int queryRowCount = searchResults == null ? 0 : searchResults.size();

		//A.log("SearchAction.doAdvancedSearch() 1 list:" + searchResults.get(0).getDateCollectedStart());
			                 
        if (searchResults == null) {
            //s_log.warn("doAdvancedSearch() searchResults=null for searchParameters:" + searchParameters);
            return mapping.findForward("failure");
        }
        if (AntwebProps.isDevMode()) {
          //s_log.warn("advancedSearch() searchParameters:" + searchParameters);
          s_log.info("search results returned " + searchResults.size() + " results");
        }
        
        String title = searchAction.getSearchTitle(searchParameters);
        
        AdvancedSearchResults results = new AdvancedSearchResults();
        results.setRset(searchResults);
        ArrayList<String> myFilters = new ArrayList<>();
        if (imagesOnly != null && imagesOnly.equals("on")) {
            myFilters.add("images");
        }
        if (types != null && types.equals("on")) {
            myFilters.add("types");
        }
        //s_log.info("doAdvancedSearch() with filters:" + myFilters + " it has " + results.getSpecimens().size() + " specimens");
        results.setResultsWithFilters(myFilters);   // throws Exception    

        // A list by genus or subfamily of a search with more specimens than a result holds (final review of the
        // search tools, 24 Dec 2026: it was counted from the first 50,000 specimens and said "these counts are
        // incomplete"): every number of the page is counted over the whole search by the database; if that fails or
        // takes too long the whole page is as before, and says so as before (wholeOfSearch).
        // (counted above, before the specimens: wholeCounts)
        if (wholeCounts != null) {
            results.setTaxaOfSearch(wholeCounts.taxa(resultRank));
            request.setAttribute("taxonCountsOfSearch", wholeCounts);
        }

        // The Download of a list by species, genus or subfamily (2026-12-21): the table the page shows, as a file.
        // Nothing of it is kept in the session.
        if (Output.DOWNLOAD.equals(output)) {
            ArrayList<ResultItem> taxa = ResultRank.SUBFAMILY.equals(resultRank) ? results.getSubfamilyList()
                : ResultRank.GENUS.equals(resultRank) ? results.getGenusList() : results.getSpeciesList();
            String rank = ResultRank.SUBFAMILY.equals(resultRank) || ResultRank.GENUS.equals(resultRank) ? resultRank : ResultRank.SPECIES;
            sendFile(response, downloadFileName(rank), wholeCounts != null ? TaxonTable.tsv(wholeCounts, taxa, rank) : TaxonTable.tsv(results.getResults(), taxa, rank));
            searchLog("doAdvancedSearch() download of the " + rank + " table rows:" + (taxa == null ? 0 : taxa.size()) + " title:" + searchAction.getSearchTitle(searchParameters));
            return null;
        }
          
        //A.log("SearchAction.doAdvancedSearch() size:" + results.getResults().size() + " params:" + searchParameters);        

		//A.log("SearchAction.doAdvancedSearch() 2 list:" + results.getResults().get(0).getDateCollectedStart());			                      
        // setMap(connection, session);

        SearchState.keep(request, "advancedSearchResults", results);
        SearchState.keep(request, "fullAdvancedSearchResults", results.getResults());
        // the specimens of this search, for the wording of the Download (ResultCounts.downloadTitle)
        request.setAttribute("resultSpecimenTotal", specimensOfList(wholeCounts, results.getResults().size()));
        session.removeAttribute("searchResults");
        SearchState.keep(request, "searchTitle", title);
        request.setAttribute("searchListNotFound", searchAction.listsNotFound(request, searchParameters));   // 2026-12-09
        session.setAttribute(FieldGuideResultsAction.SEARCH_CASTE, searchParameters.getCaste());   // field guide caste (2026-10-27)
        //A.log("SearchAction.doAdvancedSearch() resultRank:" + resultRank);
        
        ActionForward forward = null;
        
        if (results != null) {
          request.setAttribute("isSearchPage", "true");
          String greaterThanModifier = "";
          if (resultRank == null || "".equals(resultRank)) resultRank = ResultRank.SPECIMEN;

          if (ResultRank.SPECIMEN.equals(resultRank)) {
            int resultSetSize = results.getResults().size();

            if (queryRowCount >= SearchAction.getSpecimenSearchLimit()) {
                greaterThanModifier = " (Search Results truncated due to result set size).";
                // the count line of the page says so plainly at its end (ResultCounts.truncated, 22 Dec 2026)
                request.setAttribute("resultTruncatedAt", SearchAction.getSpecimenSearchLimit());
            }

            String resultSetModifier = org.calacademy.antweb.Formatter.commaFormat(resultSetSize) + (resultSetSize == 1 ? " specimen" : " specimens") + greaterThanModifier;
            SearchState.keep(request, "resultSetModifier", resultSetModifier);          
          } else {                    
            ArrayList<ResultItem> taxonList = null;
            if (resultRank.equals(ResultRank.SUBFAMILY)) taxonList = results.getSubfamilyList(); 
            if (resultRank.equals(ResultRank.GENUS)) taxonList = results.getGenusList(); 
            if (resultRank.equals(ResultRank.SPECIES)) taxonList = results.getSpeciesList(); 
                      
            SearchState.keep(request, "taxonList", taxonList);

            int resultSetSize = specimensOfList(wholeCounts, results.getResults().size());

            // (a list by genus or subfamily counted over the whole search is not cut: wholeCounts)
            if (truncatedAt(queryRowCount, wholeCounts) > 0) {
                greaterThanModifier = "  (Search Results truncated due to result set size).";
                // the count line of the page says so plainly at its end (ResultCounts.truncated, 22 Dec 2026)
                request.setAttribute("resultTruncatedAt", truncatedAt(queryRowCount, wholeCounts));
            }

            if (taxonList == null || resultRank == null) AntwebUtil.log("SearchAction.doAdvancedSearch() taxonList:" + taxonList + " resultRank:" + resultRank);

            // "158 species (from 5,007 specimens)": separators, "1 genus (from 1 specimen)", no full stop (2026-12-21;
            // lower case nouns since the wording review of 22 Dec 2026)
            String resultSetModifier = SearchLinks.listHeading(resultRank, taxonList == null ? null : taxonList.size(), resultSetSize) + greaterThanModifier;
            SearchState.keep(request, "resultSetModifier", resultSetModifier);

            // B54, 2026-10-27: names not identified to genus are not in the species list; their specimens are
            // still in the search. The page says how many and links to the same search listed by specimen.
            if (resultRank.equals(ResultRank.SPECIES)) {
              int notIdentified = results.getSpecimensNotIdentifiedToGenus();
              request.setAttribute("specimensNotIdentifiedToGenus", notIdentified);
              if (notIdentified > 0) request.setAttribute("specimenViewQuery", AdvancedSearchResults.specimenViewQuery(request.getParameterMap()));
            }
          }

          if (output == null || "".equals(output)) output = Output.LIST;
          if (Output.LIST.equals(output)) {
            if (ResultRank.SPECIMEN.equals(resultRank)) {
              forward = mapping.findForward("advanced");
            } else {
              forward = mapping.findForward("advancedTaxon");          
            }
          }
          if (Output.isPlaceRows(output) && !results.getResults().isEmpty()) {
            request.setAttribute("placeRows", PlaceRows.of(results.getResults(), Output.COLLECTIONS.equals(output), request.getAttribute("resultTruncatedAt") instanceof Integer));
            return mapping.findForward("placeRows");
          }
          if (Output.isPlaceRows(output)) return mapping.findForward("advanced");
          // a map of no specimens: the results page says nothing matches (Lucas Ralambo 2026-12-14: an empty map page)
          if ((Output.MAP_LOCALITY.equals(output) || Output.MAP_SPECIMEN.equals(output)) && results.getResults().isEmpty()) {
            return mapping.findForward("advanced");
          }
          if (Output.MAP_LOCALITY.equals(output) || Output.MAP_SPECIMEN.equals(output)) {

            // Code copied from MapResultsAction.java.  
			Map map = null;
			Connection connection = null;
            String dbMethodName = DBUtil.getDbMethodName("SearchAction.doAdvancedSearch()");
			try {
				DataSource dataSource = org.calacademy.antweb.util.AntwebDataSources.get(request.getServletContext(), "conPool");
				connection = DBUtil.getConnection(dataSource, dbMethodName);
				title = SearchLinks.viewHeading("map", null);   // "Map" (2026-12-21: the view name)
				// the dots follow the search's red flag option: red-flagged specimens the search shows are on the
				// map, marked in their popups (23 Dec 2026; the map always left them out)
				map = new MapResultsAction().getMap(results.getResults(), null, null, resultRank, output, title, true,
				    "1".equals(request.getParameter("ticked")), AdvancedSearch.redFlagOptionUsed(searchParameters.getRedFlagOption(),
				        searchParameters.getSpecimenCode(), searchParameters.getSpecimenCodeSearchType()), connection); // nulls are taxonList, chosenList; ticked: "3 names:"
				// red-flagged specimens and possible outliers are marked, for everyone (Brian Fisher, 27 Dec 2026, D-718)
				if (map != null) {
				    try {
				        AdvancedSearch marksSearch = AdvancedSearchAction.tickedView(searchAction.buildSearch(connection, searchParameters), request);
				        // the marks of the names shown (the switch Names, D-748)
				        if (namesCounts != null && CompareImages.namesChoice(request.getParameter(CompareImages.NAMES_VIEW)) != null)
				            marksSearch.restrictToNames(request.getParameter(CompareImages.NAMES_VIEW));
				        map.addMarks(marksSearch.mapMarks());
				    } catch (SQLException e) {   // the map stays, without marks
				        s_log.warn("doAdvancedSearch() map marks of the names shown e:" + e);
				    } catch (SearchException e) {   // the map stays, without marks
				        s_log.warn("doAdvancedSearch() map marks e:" + e);
				    }
				}
				// a search cut at its limit says so on the map's count line too (a visitor, 22 Dec 2026: the map gave
				// 50,000 specimens as the total of a search of 66,393), as the Species list does
				if (map != null && map.getSubtitle() != null && request.getAttribute("resultTruncatedAt") instanceof Integer)
				    map.setSubtitle(ResultCounts.truncated(map.getSubtitle(), (Integer) request.getAttribute("resultTruncatedAt")));
			} catch (IndexOutOfBoundsException e2) {
			  String message = "Case#:" + AntwebUtil.getCaseNumber() + " e:" + Html.esc(e2) + " target:" + Html.esc(HttpUtil.getTarget(request));
			  s_log.warn("execute() message:" + message);
			  request.setAttribute("message", message);
			  return mapping.findForward("message");                   
			} catch (SQLException e) {
				s_log.error("execute() e:" + e);
				throw e;
			} finally {
				DBUtil.close(connection, this, dbMethodName);
			}  
			
			String sizeStr = map.getChosenList() == null ? "null" : "" + map.getChosenList().size();
			s_log.debug("SearchAction.doAdvancedSearch() resultRank:" + resultRank + " title:" + map.getTitle() + " chosenList.size:" + sizeStr + " map:" + map);

            String pageTitle = "";
            //if (Output.MAP_LOCALITY.equals(output)) pageTitle += map.getPointCounter() + " localities.";
            //if (Output.MAP_SPECIMEN.equals(output)) pageTitle += map.getPointCounter() + " specimen.";

            s_log.debug("SearchAction.doAdvancedSearch() title:" + title + " pageTitle:" + pageTitle);

            pageTitle = " " + map.getTitle();
            
			//session.setAttribute("title", pageTitle);  // now redundant. Could change the client code as well.
			session.setAttribute("map", map);
			session.setAttribute("chosenList", map.getChosenList());
			// dynamicMap.jsp shows this request's map under its own title (2026-12-21): the title left in the
			// session by an earlier big map headed a search's map ("Map of Diana" over a Mayotte search).
			request.setAttribute("map", map);
			request.setAttribute("mapTitle", map.getTitle());

			return mapping.findForward("dynamicMap");
          }

          SearchState.keep(request, "resultRank", resultRank);        
          execTime = HttpUtil.finish(request, startTime);
          searchLog("doAdvancedSearch() time:" + execTime + " title:" + title);		    

          //A.log("doAdvancedSearch() forward:" + forward);          
          return forward;

        } else {
            //A.log("doAdvancedSearch() failure");  
            return mapping.findForward("failure");
        }
      } finally {
        if (fullSearchSlot) s_fullSearchLimiter.release();
        SearchAction.undoSetTempSpecimenSearchLimit();        
      }
    }

    /**
     * Advanced search with Output "Compare images" (2026-12-10): the images of a few species side by side
     * (CompareImages; web/search/compareImages.jsp). The page's data goes in the request; nothing is kept in the session.
     */
    private ActionForward doCompareImages(SearchParameters searchParameters, HttpServletRequest request, ActionMapping mapping,
                                          boolean view) throws SearchException, SQLException {
        Date startTime = new Date();
        AdvancedSearchAction searchAction = new AdvancedSearchAction();
        searchAction.setServlet(servlet);
        String title = searchAction.getSearchTitle(searchParameters);
        CompareImages compare = null;
        java.util.List<String> notFound = null;
        Connection connection = null;
        String imagesFromParam = request.getParameter(CompareImages.IMAGES_FROM);
        String dbMethodName = DBUtil.getDbMethodName("SearchAction.doCompareImages()");
        try {
            DataSource dataSource = org.calacademy.antweb.util.AntwebDataSources.get(request.getServletContext(), "mediumConPool");
            connection = DBUtil.getConnection(dataSource, dbMethodName);
            AdvancedSearch search = AdvancedSearchAction.tickedView(searchAction.buildSearch(connection, searchParameters), request);
            // Images from (2026-12-22): all of AntWeb for the species of a search with a place, or imagesFrom=search
            String imagesFrom = request.getParameter(CompareImages.IMAGES_FROM);
            search.setNamesView(request.getParameter(CompareImages.NAMES_VIEW));   // the switch Names (D-715)
            search.setInventory(Inventory.of(request.getParameterMap()));   // opened from a list of names (D-747)
            if (view) search.setViewCaste(request.getParameter(CompareImages.VIEW_CASTE));   // one caste (D-699)
            int imagesPage = SearchPaging.pageFromParam(request.getParameter("page"));
            // View images (2026-12-22): one specimen per species unless the address says one=0 (all specimens), the
            // search has one species or it is a pasted list of codes (CompareImages.showsOne)
            // A pasted list of codes, in either view: all its specimens, or with one=1 one per species among them
            // (CompareImages.setListOne, 23 Dec 2026)
            compare = view ? search.viewImages(imagesPage, request.getParameter(CompareImages.ONE), imagesFrom)
                : search.compareImages(imagesPage, request.getParameter(CompareImages.ONE), imagesFrom);
            notFound = searchAction.listsNotFound(search);
        } finally {
            DBUtil.close(connection, this, dbMethodName);
        }
        if (compare.getNamesCounts() != null) request.setAttribute("namesSwitch", compare);   // search/namesSwitch.jsp
        request.setAttribute("compareImagesJson", compare.toJson(AntwebProps.getImgDomainApp(), AntwebProps.getDomainApp()));
        // nothing to show (not the chooser, not a pasted list of codes, whose rows say what became of each code)
        // Its count line then says so and nothing follows (22 Dec 2026): "No specimens match this search." or "None of
        // these 4,565 specimens has images." (it read "Sorry, nothing matches your request. No specimen of this
        // search has an image of the ant (head, profile or dorsal).")
        // View images, One per species, with no species to show while the search has imaged specimens that are not
        // species (Brian Fisher, 23 Dec 2026, item 5: "The specimens and images are shown, never "no results" or an
        // empty gallery"): the count line of a result with only unidentified specimens, or what the species lack,
        // and a link to All specimens (compareImages-body.jsp). Without a choice in the address such a search opens
        // with all its specimens (CompareImages.showsOne).
        SearchTally tally = view ? compare.getTally() : null;
        if (compare.getViewCaste() != null) {   // one caste: what the whole search has besides is not said here
            tally = null;
            if (compare.imageCount() == 0 && compare.anyCasteImaged()) {
                request.setAttribute("resultEmptyLine", ResultCounts.viewImages(0, 0, false, 0, 0, compare.getSearchSpecimens(), false, compare.getViewCaste()));
                request.setAttribute("resultEmptyAllCastes", Boolean.TRUE);
            }
        }
        if (tally != null && compare.imageCount() == 0 && tally.imaged > 0 && !compare.isChooser() && !compare.isPastedList()) {
            request.setAttribute("resultEmptyLine", tally.unidentifiedSpecimens() == tally.specimens
                ? ResultCounts.onlyUnidentified(tally.specimens, tally.imaged, tally.unidentifiedRank())
                : tally.otherFamilySpecimens() == tally.specimens
                ? ResultCounts.onlyOtherFamilies(tally.specimens, tally.imaged, tally.otherFamilyCount(), null)
                : ResultCounts.noSpeciesImaged(tally.species(), tally.imaged));
            request.setAttribute("resultEmptyShowAll", Boolean.TRUE);
        } else
        // The unidentified material of a search that has species too, said apart under the count line of View
        // images: "50 specimens identified only to genus (4 imaged): show them" (the link: SearchLinks.narrowed)
        // only when some of it has an image: View images shows images (Brian Fisher, 24 Dec 2026: it offered "41
        // specimens identified only to genus: show them" and none of the 41 had an image)
        if (tally != null && tally.unidentifiedSpecimens() > 0 && tally.unidentifiedSpecimens() < tally.specimens && tally.unidentifiedImaged() > 0) {
            request.setAttribute("unidentifiedLine", ResultCounts.unidentifiedWithImages(tally.unidentifiedSpecimens(), tally.unidentifiedImaged(), tally.unidentifiedRank()));
            request.setAttribute("unidentifiedShow", ResultCounts.showImaged(tally.unidentifiedImaged()));
            java.util.Map<String, String> criteria = tally.unidentifiedCriteria();
            String query = HttpUtil.getQueryStringNoQuestionMark(request);
            if (criteria != null && query != null) request.setAttribute("unidentifiedHref", AntwebProps.getDomainApp() + "/advancedSearch.do?" + SearchLinks.narrowed(query, criteria, true));   // the imaged ones: the link says so
        }
        // The specimens of other families of a search that has ants too, said apart under the count line of View
        // images (the audit rows, item 4): "4 specimens in other families (not ants; 1 imaged)"
        if (tally != null && tally.otherFamilySpecimens() > 0 && tally.otherFamilySpecimens() < tally.specimens)
            request.setAttribute("otherFamiliesLine", ResultCounts.otherFamilies(tally.otherFamilySpecimens(), tally.otherFamilyImaged(), tally.otherFamilyCount()));
        if (request.getAttribute("resultEmptyShowAll") == null && request.getAttribute("resultEmptyAllCastes") == null && compare.imageCount() == 0 && !compare.isChooser() && !compare.isPastedList()) {
            request.setAttribute("resultEmptyLine", compare.getSearchSpecimens() < 0 ? "No specimen of this search has images."
                : compare.noImagesLine());
            // From: This search (imagesFrom=search) on a search with a place: the controls are not shown on an empty
            // page, so a link leads back to the images of its species from all of AntWeb (compareImages-body.jsp)
            // (only after that choice: without it a search with nothing imaged has tried all of AntWeb already)
            if ("search".equals(compare.getImagesFrom()) && "search".equals(imagesFromParam) && (compare.getSearchSpecimens() > 0 || compare.getListedName() != null)) request.setAttribute("resultEmptyFromAll", Boolean.TRUE);
        }
        request.setAttribute("compareImagesTitle", title);
        if (compare.getListedName() != null) request.setAttribute("listedLine", ResultCounts.listed(compare));   // which list, and what it has without images
        if (compare.getSearchSpecimens() >= 0) request.setAttribute("resultSpecimenTotal", compare.getSearchSpecimens());   // for the wording of the Download
        request.setAttribute("viewImages", view ? "true" : null);
        request.setAttribute("searchListNotFound", notFound);
        request.setAttribute("isSearchPage", "true");
        String execTime = HttpUtil.finish(request, startTime);
        searchLog("doCompareImages() time:" + execTime + " species:" + compare.speciesWithImages() + " images:" + compare.imageCount() + " title:" + title);
        return mapping.findForward("compareImages");
    }

    /** "antweb-search-specimens-2026-12-21.txt": the name of a search's download (what: specimens, species, genus, subfamily). */
    public static String downloadFileName(String what) {
        String kind = what == null ? "specimens" : what.replaceAll("[^A-Za-z]", "");
        return "antweb-search-" + (kind.isEmpty() ? "specimens" : kind) + "-" + java.time.LocalDate.now() + ".txt";
    }

    private static void startFile(HttpServletResponse response, String fileName) {
        response.setContentType("text/tab-separated-values; charset=UTF-8");
        response.setHeader("Content-Disposition", "attachment; filename=\"" + fileName + "\"");
        response.setHeader("Cache-Control", "no-store");
    }

    private static void sendFile(HttpServletResponse response, String fileName, String text) throws IOException {
        startFile(response, fileName);
        response.getWriter().write(text);
    }

    /**
     * Advanced search with Output "download" (2026-12-21, Brian Fisher): the specimen records of THIS search as a
     * tab-delimited file, sent as the answer of the link itself. Before, the Download button opened a popup whose
     * frame (getSearchList.do) read the last search of the visit and wrote a file under web/data/search/ to link. The
     * rules of that download stay: logged-in users only (the caller sends a visitor to the log-in page,
     * DownloadLogin.forSearch; open to visitors for one day, 2026-12-22), at most DownloadLimits.MAX_RECORDS specimens
     * (administrators all; DownloadLogin.cap), in the order of the list (sortBy, sortOrder; the list's own when none is given), the
     * columns of Specimen.getDataHeader(). Nothing is read from or kept for the next request.
     */
    /** The last column of the download of a search that shows red-flagged specimens: "Red-flagged" or empty. */
    public static final String RED_FLAG_DOWNLOAD_HEADER = "\tRedFlagged";

    private ActionForward doDownloadSpecimens(SearchParameters searchParameters, HttpServletRequest request,
                                              HttpServletResponse response, ActionMapping mapping) throws SearchException, SQLException, IOException {
        Date startTime = new Date();
        int cap = org.calacademy.antweb.util.DownloadLogin.cap(LoginMgr.getAccessLogin(request));
        // never a file without a login, whoever calls this
        if (DownloadLimits.needsLogin(cap)) return org.calacademy.antweb.util.DownloadLogin.forSearch(request);
        AdvancedSearchAction searchAction = new AdvancedSearchAction();
        searchAction.setServlet(servlet);
        int matching = 0;
        int written = 0;
        Connection connection = null;
        String dbMethodName = DBUtil.getDbMethodName("SearchAction.doDownloadSpecimens()");
        try {
            DataSource dataSource = org.calacademy.antweb.util.AntwebDataSources.get(request.getServletContext(), "conPool");
            connection = DBUtil.getConnection(dataSource, dbMethodName);
            AdvancedSearch search = AdvancedSearchAction.tickedView(searchAction.buildSearch(connection, searchParameters), request);
            // the specimens of the names the list shows (the switch Names, D-748)
            if (!"1".equals(request.getParameter("ticked")) && CompareImages.namesChoice(request.getParameter(CompareImages.NAMES_VIEW)) != null)
                search.restrictToNames(request.getParameter(CompareImages.NAMES_VIEW));
            matching = search.countPaged();
            String orderBy = search.pageOrder(SearchPaging.listSort(request.getParameter("sortBy"), search.isSpecimenCodeList()), request.getParameter("sortOrder"));
            ArrayList<String> codes = new ArrayList<>();
            for (ResultItem item : search.getPage(orderBy, cap > 0 ? cap : matching, 0)) codes.add(item.getCode());
            // the search has run: from here on the answer is the file
            startFile(response, downloadFileName("specimens"));
            java.io.PrintWriter writer = response.getWriter();
            // a type search (2026-12-21): two more columns at the end, as its rows show them (TypeOf)
            boolean typeSearch = TypeOf.isTypeSearch(org.calacademy.antweb.TypeStatus.typesOrCategory(searchParameters.getTypes(), searchParameters.getTypeCategory()), searchParameters.getTypeDesignation(), searchParameters.getTypeOf());
            // a search that shows red-flagged specimens (23 Dec 2026): a last column says which they are; the file of a
            // search that leaves them out (the default) has the columns it always had
            boolean redFlagColumn = !org.calacademy.antweb.home.SpecimenDb.FLAG_EXCLUDE.equals(search.redFlagOptionUsed());
            writer.write(Specimen.getDataHeader() + (typeSearch ? TypeOf.DOWNLOAD_HEADER : "") + (redFlagColumn ? RED_FLAG_DOWNLOAD_HEADER : "") + "\n");
            for (String code : codes) {
                Specimen specimen = new Specimen(code, null, connection, false);   // without its images
                writer.write(specimen.getData(connection)
                    + (typeSearch ? TypeOf.downloadColumns(specimen.getTypeStatus(), searchParameters.getTypeOf(), specimen.getTaxonName(), specimen.getStatus()) : "")
                    + (redFlagColumn ? "\t" + (specimen.isRedFlagged() ? ResultCounts.RED_FLAGGED : "") : "") + "\n");
                ++written;
            }
        } finally {
            DBUtil.close(connection, this, dbMethodName);
        }
        String execTime = HttpUtil.finish(request, startTime);
        searchLog("doDownloadSpecimens() time:" + execTime + " written:" + written + " matching:" + matching + " title:" + searchAction.getSearchTitle(searchParameters));
        return null;
    }

    /** Species in the field guide of a search; a search with more says so (fieldGuideNote). */
    public static final int FIELD_GUIDE_MAX_SPECIES = 200;

    /** What the field guide page says when the species could not be read (the page keeps its tool bar). */
    public static final String FIELD_GUIDE_FAILED = "The field guide could not be made. Please try again, or try another view of this search.";

    /** The line of a field guide that does not hold every species of its search; null when it does. */
    public static String fieldGuideNote(int speciesOfSearch) {
        return FieldGuideOptions.note(speciesOfSearch, speciesOfSearch, null, false, FIELD_GUIDE_MAX_SPECIES);
    }

    /**
     * Advanced search with Output "fieldGuide" (2026-12-21, Brian Fisher): the field guide of the species of the whole
     * search, run by species from the request's own parameters. Before, the tool bar's Field guide posted the rows of
     * the page shown (the species of 200 specimens) to fieldGuideResults.do, which reads the last result list of the
     * visit and answered "Request Error" from any other view. At most FIELD_GUIDE_MAX_SPECIES species, by name; the
     * page says when the search has more. Ticked species of the Species list arrive as a list of names (ticked=1: the
     * notice over the tool bar says so; the heading is "Field guide" either way). Open to every visitor since 21 Dec 2026 (it was for logged-in users). The images are of the caste searched for,
     * else workers. Nothing is read from or kept for the next request.
     */
    private ActionForward doFieldGuide(SearchParameters searchParameters, HttpServletRequest request, ActionMapping mapping)
        throws SearchException, SQLException {
        // No login (Brian Fisher, 21 Dec 2026): as Compare images and Map of a search; at most FIELD_GUIDE_MAX_SPECIES species.
        Date startTime = new Date();
        AdvancedSearchAction searchAction = new AdvancedSearchAction();
        searchAction.setServlet(servlet);
        String title = searchAction.getSearchTitle(searchParameters);
        // The guide's own choices, from the address (2026-12-22): Names, Only species with images, Caste; a default
        // writes nothing and runs the queries the guide ran before.
        FieldGuideOptions options = FieldGuideOptions.of(request.getParameter(CompareImages.NAMES_VIEW), request.getParameter(FieldGuideOptions.NAMES),
            request.getParameter(FieldGuideOptions.IMAGED), request.getParameter(FieldGuideOptions.CASTE), searchParameters.getCaste());
        String caste = options.caste;
        java.util.List<String[]> species = null;
        int speciesOfSearch = 0;
        int namesOfSearch = 0;
        int namedOfSearch = 0;     // the names of the choice of the switch Names, with or without images
        java.util.Map<String, Integer> namesCounts = null;   // the numbers of the switch
        int[] taxaOfSearch = null; // the same by kind: species, subspecies, morphospecies (D-732)
        int speciesOfViews = 0;    // the species of the search as the Species list counts them: the N of "of N species"
        Connection connection = null;
        String dbMethodName = DBUtil.getDbMethodName("SearchAction.doFieldGuide()");
        try {
            DataSource dataSource = org.calacademy.antweb.util.AntwebDataSources.get(request.getServletContext(), "mediumConPool");
            connection = DBUtil.getConnection(dataSource, dbMethodName);
            AdvancedSearch search = AdvancedSearchAction.tickedView(searchAction.buildSearch(connection, searchParameters), request);
            // Every name of the search (one query), then one for the status and the images of the species of their
            // genera and one for the curated morphospecies: the numbers of the switch Names (D-715); the limit comes
            // after the filters.
            species = search.speciesOfSearch(Integer.MAX_VALUE);
            namesOfSearch = species.size();
            java.util.Set<String> genera = new java.util.TreeSet<>();
            for (String[] row : species) if (row[1] != null) genera.add(row[1]);
            java.util.Set<String> valid = new java.util.HashSet<>(), imaged = new java.util.HashSet<>();
            FieldGuideResultsAction.speciesInfo(connection, genera, options.imagedOnly, valid, imaged);
            java.util.Set<String> curated = FieldGuideOptions.keysOf(species, search.curatedNames());
            final java.util.List<String[]> everyName = species;
            namesCounts = new java.util.LinkedHashMap<>();
            for (String choice : java.util.List.of(org.calacademy.antweb.StatusSet.LIST_VALID, org.calacademy.antweb.StatusSet.LIST_VETTED, org.calacademy.antweb.StatusSet.LIST_ALL))
                namesCounts.put(choice, options.names(choice).filter(everyName, valid, curated, imaged).size());
            namedOfSearch = options.imaged(false).filter(everyName, valid, curated, imaged).size();
            species = options.filter(everyName, valid, curated, imaged);
            speciesOfSearch = species.size();
            if (species.size() > FIELD_GUIDE_MAX_SPECIES) species = new ArrayList<>(species.subList(0, FIELD_GUIDE_MAX_SPECIES));
            // the number the other views say (the audit rows, 23 Dec 2026): one count, by their rule
            taxaOfSearch = search.countTaxaOfSearch();
            speciesOfViews = taxaOfSearch[0] + taxaOfSearch[1] + taxaOfSearch[2];
            if (!options.imagedOnly) namesCounts.put(org.calacademy.antweb.StatusSet.LIST_ALL, Math.max(speciesOfViews, namesOfSearch));   // the number of the count line
            // a search with no specimens at all (asked only when it has no species): the page says so as every other
            // view does, without tools or options (final review, 24 Dec 2026)
            if (namesOfSearch == 0 && speciesOfViews == 0 && search.countPaged() == 0) request.setAttribute("resultNoSpecimens", Boolean.TRUE);
            request.setAttribute("searchListNotFound", searchAction.listsNotFound(search));
        } finally {
            DBUtil.close(connection, this, dbMethodName);
        }

        org.calacademy.antweb.geolocale.LocalityOverview overview = (org.calacademy.antweb.geolocale.LocalityOverview) OverviewMgr.getOverview(request);
        FieldGuide fieldGuide = new FieldGuide();
        fieldGuide.setOverview(overview);
        fieldGuide.setRank("genus");
        fieldGuide.setExtent(overview.getExtent());
        fieldGuide.setTitle(title);
        ArrayList<Taxon> taxa = new ArrayList<>();
        java.util.Map<String, String> casteNotes = new java.util.HashMap<>();   // taxon name -> "No image of a queen: a worker is shown."
        connection = null;
        dbMethodName = DBUtil.getDbMethodName("SearchAction.doFieldGuide() taxa");
        try {
            DataSource dataSource = org.calacademy.antweb.util.AntwebDataSources.get(request.getServletContext(), "conPool");
            connection = DBUtil.getConnection(dataSource, dbMethodName);
            taxa = FieldGuideResultsAction.speciesTaxa(species, caste, overview, connection, casteNotes);
            // Only species with images: an entry whose picture could not be read after all is left out too
            if (options.imagedOnly) taxa.removeIf(t -> !FieldGuideResultsAction.hasPhotograph(t));
        } catch (AntwebException e) {
            s_log.error("doFieldGuide() e:" + e + " " + HttpUtil.getRequestInfo(request));
            // the field guide page with the reason: it keeps the tool bar, the Searched line and Edit search
            request.setAttribute("fieldGuideFailed", FIELD_GUIDE_FAILED);
            taxa = new ArrayList<>();
        } finally {
            DBUtil.close(connection, this, dbMethodName);
        }
        fieldGuide.setTaxa(taxa);
        boolean filteredAway = options.filtered() && speciesOfSearch == 0 && namesOfSearch > 0;   // the note says so
        if (taxa.isEmpty() && !filteredAway && request.getAttribute("fieldGuideFailed") == null) request.setAttribute("searchEmptyNote", request.getAttribute("resultNoSpecimens") != null ? ResultCounts.NO_SPECIMENS : "No taxon of this search has a page to show in a field guide.");
        request.setAttribute("fieldGuideOptions", options);
        // The count line under the tools (22 Dec 2026): what the guide SHOWS, from what was read above: "10 valid
        // species of 27 species" and the switch Names on the same line (the names a choice leaves out were a yellow bar
        // under a line that said "27 species"); All specimen names: "27 species". The specimens would need a query.
        request.setAttribute("fieldGuideCounts", ResultCounts.fieldGuide(namesOfSearch, namedOfSearch, speciesOfSearch, options.names, options.imagedOnly, speciesOfViews, taxaOfSearch));
        request.setAttribute("fieldGuideHint", ResultCounts.fieldGuideHint(namedOfSearch, speciesOfSearch, options.imagedOnly));
        // the switch Names on that line (search/namesSwitch.jsp, D-715), where the choices differ; ticked names are what was asked for
        CompareImages namesSwitch = new CompareImages(null);
        namesSwitch.setNames(options.names, namesCounts);
        if (namesSwitch.getNamesCounts() != null && !"1".equals(request.getParameter("ticked"))) request.setAttribute("namesSwitch", namesSwitch);
        if (request.getAttribute("namesSwitch") != null) request.setAttribute("fieldGuideEntries", ResultCounts.fieldGuideEntries(taxaOfSearch));
        request.setAttribute("fieldGuideCasteNotes", casteNotes);

        request.setAttribute("fieldGuide", fieldGuide);
        request.setAttribute("title", "Species Field Guide");
        request.setAttribute("chosenTaxa", taxa);
        request.setAttribute("fieldGuideOfSearch", Boolean.TRUE);
        if ("1".equals(request.getParameter("ticked"))) request.setAttribute("fieldGuideTicked", Boolean.TRUE);
        request.setAttribute("fieldGuideNote", FieldGuideOptions.note(speciesOfSearch, namesOfSearch, options.names, options.imagedOnly, FIELD_GUIDE_MAX_SPECIES));
        request.setAttribute("isSearchPage", "true");
        String execTime = HttpUtil.finish(request, startTime);
        searchLog("doFieldGuide() time:" + execTime + " species:" + taxa.size() + " of:" + speciesOfSearch + " title:" + title);
        return mapping.findForward("fieldGuide");
    }

    /**
     * Advanced search, specimen list: one page of SearchPaging.PAGE_SIZE specimens in the order chosen
     * (sortBy, sortOrder) and the total from a COUNT query. The page's rows are the session's
     * advancedSearchResults (Map, Compare and Field Guide tools work on them; checkboxes index them).
     * The search itself is kept as advancedSearchPaging for the Download Data box (getSearchList.do).
     */
    private ActionForward doPagedSpecimenSearch(SearchParameters searchParameters, HttpServletRequest request, ActionMapping mapping)
        throws SearchException, SQLException {
        HttpSession session = request.getSession();
        Date startTime = new Date();
        int page = SearchPaging.pageFromParam(request.getParameter(SearchPaging.PAGE_PARAM));
        String sortOrder = request.getParameter("sortOrder");

        AdvancedSearchAction searchAction = new AdvancedSearchAction();
        searchAction.setServlet(servlet);
        String title = searchAction.getSearchTitle(searchParameters);

        SearchPaging paging = null;
        ArrayList<ResultItem> rows = null;
        java.util.List<String> notFound = null;
        Connection connection = null;
        String dbMethodName = DBUtil.getDbMethodName("SearchAction.doPagedSpecimenSearch()");
        try {
            DataSource dataSource = org.calacademy.antweb.util.AntwebDataSources.get(request.getServletContext(), "mediumConPool");
            connection = DBUtil.getConnection(dataSource, dbMethodName);
            AdvancedSearch search = AdvancedSearchAction.tickedView(searchAction.buildSearch(connection, searchParameters), request);
            int total = search.countPaged();
            notFound = searchAction.listsNotFound(search);
            // The switch Names (D-748): the specimens of the names chosen. Without a choice the names are counted only
            // for a search within the limit of rows (the count would slow every page of a larger one).
            String namesChoice = CompareImages.namesChoice(request.getParameter(CompareImages.NAMES_VIEW));
            if (!"1".equals(request.getParameter("ticked")) && total > 0 && (namesChoice != null || total < NAMES_COUNT_MAX)) {
                try {
                    namesSwitch(request, search.restrictToNames(namesChoice));
                    if (namesChoice != null) total = search.countPaged();
                } catch (SQLException e) {
                    s_log.warn("doPagedSpecimenSearch() the names of the search are not counted, the list shows every specimen e:" + e);
                    search = AdvancedSearchAction.tickedView(searchAction.buildSearch(connection, searchParameters), request);
                }
            }
            // No sort given: by taxon name, then code, or a pasted list of codes as pasted; the page's Sort by box says which
            String sortBy = SearchPaging.listSort(request.getParameter("sortBy"), search.isSpecimenCodeList());
            paging = new SearchPaging(total, page, sortBy, sortOrder, searchParameters);
            paging.setCodeList(search.isSpecimenCodeList());
            // the search's own number of specimens with images, for the count line of a list of more than one page
            // (24 Dec 2026: it gave the number of the first 200 rows); one more COUNT query, only then
            if (total > SearchPaging.PAGE_SIZE) paging.setImaged(search.countPagedImaged(AdvancedSearch.IMAGED_COUNT_MAX_MS));
            paging.setQueryString(request.getQueryString());  // for advancedSearchResults.do (F25)
            rows = search.getPage(search.pageOrder(paging.getSortBy(), paging.getSortOrder()), SearchPaging.PAGE_SIZE, paging.getOffset());
        } finally {
            DBUtil.close(connection, this, dbMethodName);
        }

        AdvancedSearchResults results = new AdvancedSearchResults();
        results.setKeepOrder(true);
        results.setRset(rows);
        results.setResultsWithFilters(new ArrayList<>());  // "Images only" and "Types only" are in the query

        SearchState.keep(request, "advancedSearchResults", results);
        SearchState.keep(request, "fullAdvancedSearchResults", results.getResults());
        session.setAttribute("advancedSearchPaging", paging);
        session.removeAttribute("searchResults");
        session.removeAttribute("taxonList");
        SearchState.keep(request, "searchTitle", title);
        request.setAttribute("searchListNotFound", notFound);   // names or codes of a pasted list that found nothing (2026-12-09)
        session.setAttribute(FieldGuideResultsAction.SEARCH_CASTE, searchParameters.getCaste());   // field guide caste (2026-10-27)
        SearchState.keep(request, "resultSetModifier", DownloadLimits.count(paging.getTotal()));
        SearchState.keep(request, "resultRank", ResultRank.SPECIMEN);

        request.setAttribute("isSearchPage", "true");
        request.setAttribute("searchPaging", paging);
        String path = AntwebProps.getDomainApp() + "/advancedSearch.do";
        String queryString = request.getQueryString();
        if (paging.hasPrevious()) request.setAttribute("searchPagingPrevUrl", SearchPaging.pageUrl(path, queryString, paging.getPage() - 1));
        if (paging.hasNext()) request.setAttribute("searchPagingNextUrl", SearchPaging.pageUrl(path, queryString, paging.getPage() + 1));

        String execTime = HttpUtil.finish(request, startTime);
        searchLog("doPagedSpecimenSearch() time:" + execTime + " page:" + paging.getPage() + " total:" + paging.getTotal() + " title:" + title);
        return mapping.findForward("advanced");
    }

    public ActionForward descEditSearch(ActionMapping mapping, ActionForm form,
        HttpServletRequest request, HttpServletResponse response)
          throws IOException, ServletException, SearchException {
            
        HttpSession session = request.getSession();
        SearchParameters searchParameters =
            new SearchParameters((RecentImagesForm) form);
            
        String project = searchParameters.getProject();

        searchLog("descEditSearch() project:" + project);
        
        DescEditSearchAction searchAction = new DescEditSearchAction();
        searchAction.setServlet(servlet);
        ArrayList<ResultItem> searchResults = searchAction.getSearchResults(request, response, searchParameters);
        DescEditSearchResults results = new DescEditSearchResults();
        try {
            results.setRset(searchResults);
            results.setProject(project);
            results.setResults();
        } catch (Exception e) {
            s_log.error("descEditSearch() e:" + e);
        } 
        session.setAttribute("searchResults", results);

        if (results != null) {
            return mapping.findForward("success");
        } else {
            return mapping.findForward("failure");
        }
    }

    public ActionForward recentImageSearch(ActionMapping mapping, ActionForm form,
        HttpServletRequest request, HttpServletResponse response)
          throws IOException, ServletException, SearchException {
            
		Date startTime = new Date(); // for HttpUtil.finish(request, startTime);
            
        HttpSession session = request.getSession();
        SearchParameters searchParameters = new SearchParameters((RecentImagesForm) form);
            
        String project = searchParameters.getProject();
        searchLog("recentImageSearch() shortParams:" + searchParameters.toStringShort());

        RecentImageSearchAction searchAction = new RecentImageSearchAction();
        searchAction.setServlet(servlet);
        ArrayList<ResultItem> searchResults = searchAction.getSearchResults(request, response, searchParameters);
        RecentImageSearchResults results = new RecentImageSearchResults();
        try {
            results.setRset(searchResults);
            results.setProject(project);
            results.setResults();
        } catch (Exception e) {
            s_log.error("error setting results in new search action " + e);
        } 
        session.setAttribute("searchResults", results);

		HttpUtil.finish(request, startTime);

        if (results != null) {
            return mapping.findForward("success");
        } else {
            return mapping.findForward("failure");
        }
    }    

    public static void setSpecimenSearchLimit(int limit) {
      specimenSearchLimit = limit;
    }
    public static void setTempSpecimenSearchLimit(int limit) {
      tempSpecimenSearchLimit.set(limit);
    }
    public static void undoSetTempSpecimenSearchLimit() {
      tempSpecimenSearchLimit.remove();
    }
    /** A list by genus or subfamily of a search cut at its limit: its numbers are counted over the whole search. */
    static boolean countsWholeSearch(String resultRank, int queryRowCount) {
        return queryRowCount >= getSpecimenSearchLimit() && (ResultRank.GENUS.equals(resultRank) || ResultRank.SUBFAMILY.equals(resultRank));
    }

    /**
     * A list by genus or subfamily, or its Download: above the limit it is counted by one grouped query. Not a map,
     * which is drawn from the specimens held and must say that they are not all (code review of pull request 533).
     */
    /**
     * Whether a view takes the choice of the switch Names by restricting the search (D-748; Brian Fisher, 29 Dec 2026
     * and 1 Jan 2027): the Species list of a search and its download, and its Map. Not a view of ticked names, which
     * are what was asked for. View images, Compare images and the field guide apply the choice themselves.
     */
    public static boolean namesOfViews(String resultRank, String output, String ticked) {
        if ("1".equals(ticked)) return false;
        if (Output.MAP_LOCALITY.equals(output) || Output.MAP_SPECIMEN.equals(output)) return true;
        return ResultRank.SPECIES.equals(resultRank) && (output == null || output.isEmpty() || Output.LIST.equals(output) || Output.DOWNLOAD.equals(output));
    }

    /** The switch of such a view (search/namesSwitch.jsp): shown when a choice is made or the choices differ; its label is "Names". */
    static void namesSwitch(HttpServletRequest request, java.util.Map<String, Integer> namesCounts) {
        if (namesCounts == null || namesCounts.isEmpty()) return;
        CompareImages namesSwitch = new CompareImages(null);
        namesSwitch.setNames(CompareImages.namesChoice(request.getParameter(CompareImages.NAMES_VIEW)), namesCounts);
        if (namesSwitch.getNamesCounts() == null) return;
        request.setAttribute("namesSwitch", namesSwitch);
        request.setAttribute("namesSwitchPlain", Boolean.TRUE);
    }

    public static boolean isGroupedList(String resultRank, String output) {
        return (ResultRank.GENUS.equals(resultRank) || ResultRank.SUBFAMILY.equals(resultRank))
            && (output == null || output.isEmpty() || Output.LIST.equals(output) || Output.DOWNLOAD.equals(output));
    }

    /**
     * The counts of the whole search for such a list, and its genera or subfamilies put into results; null, with
     * results as they were, when the search is not cut, or the count failed or took more than
     * AdvancedSearch.TAXON_COUNTS_MAX_MS in all: then every number of the page is of the specimens held.
     */
    public static TaxonTable.Whole wholeOfSearch(AdvancedSearch search, String resultRank, int queryRowCount, AdvancedSearchResults results) {
        return wholeOfSearch(search, resultRank, queryRowCount, results, AdvancedSearch.TAXON_COUNTS_MAX_MS);
    }

    /** results: null when they are not there yet (the count comes before the specimens are read); maxMs: the time allowed. */
    public static TaxonTable.Whole wholeOfSearch(AdvancedSearch search, String resultRank, int queryRowCount, AdvancedSearchResults results, int maxMs) {
        if (!countsWholeSearch(resultRank, queryRowCount)) return null;
        long start = System.currentTimeMillis();
        try {
            TaxonTable.Whole whole = search.wholeSearch(resultRank, maxMs);
            if (results != null) results.setTaxaOfSearch(whole.taxa(resultRank));
            String line = "doAdvancedSearch() " + resultRank + " list counted over the whole search: " + whole.specimens + " specimens in "
                + (System.currentTimeMillis() - start) + " ms";
            s_searchLog.info(line);
            LogMgr.appendLog("searches.txt", line, true);
            return whole;
        } catch (Exception e) {
            s_log.warn("wholeOfSearch() the " + resultRank + " list is counted from the rows held, not the whole search, after "
                + (System.currentTimeMillis() - start) + " ms e:" + e);
            return null;
        }
    }

    /** The specimens a list says it is made from (heading, wording of Download): the whole search's when it was
     *  counted (whole), else those held. */
    public static int specimensOfList(TaxonTable.Whole whole, int held) {
        return whole != null ? whole.specimens : held;
    }

    /** The limit a list was cut at, for the sentence that says so; 0: not cut, or counted over the whole search. */
    public static int truncatedAt(int queryRowCount, TaxonTable.Whole whole) {
        return whole == null && queryRowCount >= getSpecimenSearchLimit() ? getSpecimenSearchLimit() : 0;
    }

    public static int getSpecimenSearchLimit() {
      int temp = tempSpecimenSearchLimit.get();
      if (temp > 0) return temp;
      
      if (AntwebProps.isDevMode()) {
        return devSpecimenSearchLimit;
      } else {
        return specimenSearchLimit;
      }
    }
    public static boolean isTempSpecimenSearchLimit() {
        return tempSpecimenSearchLimit.get() > 0;
    }    

/*    private void finalizeOldResults(HttpSession session, String searchResultsType) {
        GenericSearchResults oldResults = (GenericSearchResults) session.getAttribute(searchResultsType);
        if (oldResults != null) {
            try {
                oldResults.finalize();
            } catch (Throwable e) {
                s_log.error("finalizeOldResults() e:" + e);
            }
        }
    }
   */ 

}
