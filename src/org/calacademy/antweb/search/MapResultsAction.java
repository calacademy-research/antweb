package org.calacademy.antweb.search;

import java.io.IOException;

import java.util.*;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.servlet.http.HttpServletResponse;
import javax.sql.DataSource;

import org.apache.struts.action.ActionForm;
import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionMapping;
import java.sql.*;

import org.calacademy.antweb.Map;  // not redundant.  To disambiguate.
import org.calacademy.antweb.MapCounts;
import org.calacademy.antweb.util.*;

import org.apache.commons.logging.Log; 
import org.apache.commons.logging.LogFactory;

/**
 * /mapResults.do: a map (dynamicMap.jsp) of the rows chosen on a search's or a collection page's results, logged-in
 * users only (Check.loginForFeature). getMap is also used by SearchAction (output=mapSpecimen or mapLocality) and
 * AdvancedSearchAction.getGoogleMap: chosen specimens, or the specimens of chosen species (taxonList); with
 * output=mapLocality, one dot per map point; with more than 1,000 specimens, a colour per species when the map can
 * show them (MapMode: up to 10 species and 5,000 dots), else one dot per map point. Puts map, chosenList and title in
 * the session. Reads table specimen (org.calacademy.antweb.Map). Docs: docs/flows/search.md. Tests:
 * tests/e2e/test_login_needed.py.
 */
public final class MapResultsAction extends ResultsAction {

    private static final Log s_log = LogFactory.getLog(MapResultsAction.class);

    public ActionForward execute(ActionMapping mapping, ActionForm form,
        HttpServletRequest request, HttpServletResponse response)
        throws IOException, ServletException { 

        ActionForward loginNeeded = org.calacademy.antweb.util.Check.loginForFeature(request); if (loginNeeded != null) return loginNeeded;

        // Extract attributes we will need
        Locale locale = getLocale(request);
        HttpSession session = request.getSession();

        if (session.getAttribute("activeSession") == null) {
          s_log.debug("MapResultsAction no activeSession.");
          return mapping.findForward("sessionExpired");
        }
        
        TaxaFromSearchForm taxaForm = (TaxaFromSearchForm) form;
        List taxa = null;

        String[] chosen = taxaForm.getChosen();
        ArrayList<String> chosenList = null;

        if (chosen != null) { 
          chosenList = new ArrayList<>(Arrays.asList(chosen));
        }

        String resultRank = taxaForm.getResultRank();
        if (resultRank == null) resultRank = (String) session.getAttribute("resultRank");
        if (resultRank == null) resultRank = ResultRank.SPECIMEN;
        String output = taxaForm.getOutput();
        if (output == null) output = (String) session.getAttribute("output");
        if (output == null) output = Output.LIST;

        s_log.debug("MapResultsAction.execute() formVal:" + taxaForm.getResultRank() + " resultRank:" + resultRank);
               
		AdvancedSearchResults advancedSearchResults = (AdvancedSearchResults) session.getAttribute("advancedSearchResults");
		ArrayList<ResultItem> searchResults = advancedSearchResults.getResults();
		
        ArrayList<ResultItem> taxonList = (ArrayList) session.getAttribute("taxonList");
		
		Map map = null;
        Connection connection = null;
        String dbMethodName = DBUtil.getDbMethodName("MapResultsAction.execute()");
        try {
            DataSource dataSource = getDataSource(request,"conPool");
            connection = DBUtil.getConnection(dataSource, dbMethodName);
            String title = SearchLinks.viewHeading("map", null);   // "Map"
            // the rows ticked on the result list: names the visitor chose
            map = getMap(searchResults, taxonList, chosenList, resultRank, output, title, true, chosenList != null && !chosenList.isEmpty(), connection);
        } catch (IndexOutOfBoundsException e2) {
		  String message = "Case#:" + AntwebUtil.getCaseNumber() + " e:" + Html.esc(e2) + " target:" + Html.esc(HttpUtil.getTarget(request));
		  s_log.warn("execute() message:" + message);
		  request.setAttribute("message", message);
		  return mapping.findForward("message");                   
        } catch (SQLException e) {
            s_log.error("execute() e:" + e);
            AntwebUtil.logStackTrace(e);
            // a message (2026-10-28): the page went on with no map and failed
            request.setAttribute("message", "The map could not be made. Please try again.");
            return mapping.findForward("message");
        } finally {
			DBUtil.close(connection, this, dbMethodName);
		}  
		        
        String sizeStr = map.getChosenList() == null ? "null" : "" + map.getChosenList().size();
        s_log.debug("MapResultsAction.execute() resultRank:" + resultRank + " title:" + map.getTitle() + " chosenList.size:" + sizeStr + " map:" + map);

        // The page title says "selected results" only where rows were ticked (dynamicMap.jsp, 2026-12-21).
        int listedRows = ResultRank.SPECIMEN.equals(resultRank) || taxonList == null ? searchResults.size() : taxonList.size();
        request.setAttribute("mapOfSelection", isSelection(request, chosen, listedRows));

        session.setAttribute("title", map.getTitle());  // now redundant. Could change the client code as well.
        session.setAttribute("map", map);
        session.setAttribute("chosenList", map.getChosenList());

        return mapping.findForward("success");
    }
    
    /**
     * Whether the rows sent are a selection: some rows ticked, not all of the rows listed and not through the
     * Select all box (its name is sent with the form where the box is inside it).
     */
    static boolean isSelection(HttpServletRequest request, String[] chosen, int listedRows) {
        return chosen != null && chosen.length > 0 && chosen.length < listedRows && request.getParameter("selectall") == null;
    }

    public Map getMap(ArrayList<ResultItem> searchResults, ArrayList<ResultItem> taxonList, ArrayList<String> chosenList, String resultRank
      , String output, String title, Connection connection) {
        return getMap(searchResults, taxonList, chosenList, resultRank, output, title, false, false, connection);
    }

    /**
     * withNames: the map's line leads with the number of species mapped ("26 species: ...", the maps of a search and
     * of ticked rows; the stored maps of museums and places keep their line). ticked: the map is of names the visitor
     * ticked, and says "3 names: ..." (ResultCounts.map).
     */
    public Map getMap(ArrayList<ResultItem> searchResults, ArrayList<ResultItem> taxonList, ArrayList<String> chosenList, String resultRank
      , String output, String title, boolean withNames, boolean ticked, Connection connection) {
        return getMap(searchResults, taxonList, chosenList, resultRank, output, title, withNames, ticked, org.calacademy.antweb.home.SpecimenDb.FLAG_EXCLUDE, connection);
    }

    /**
     * redFlagOption: the red flag option of the search whose rows are mapped (AdvancedSearch.redFlagOptionUsed; 23 Dec
     * 2026): the map of a search that shows red-flagged specimens shows their dots too and marks their popups. Every
     * other map leaves them out ("exclude"), as before.
     */
    public Map getMap(ArrayList<ResultItem> searchResults, ArrayList<ResultItem> taxonList, ArrayList<String> chosenList, String resultRank
      , String output, String title, boolean withNames, boolean ticked, String redFlagOption, Connection connection) {
        Map map = null;
		boolean mapLocalities = false;
        String titleAddendum = "";
		
		int specimenCount = searchResults.size();   
        int localityCount = 0;
                
        java.util.List<String> countedCodes = null;   // the specimens mapped, before they are cut to one per locality
        java.util.List<String> mappedCodes = null;    // the same for every kind of map (the names of the line)
        MapMode.Mode mode = null;     // a search's map of more than 1,000 specimens: coloured by species, or why not
        MapMode.Dots dots = null;
        int manySpecies = 0;
        String info = "searchResults:" + searchResults.size();
        if (taxonList != null) info += " taxonList:" + taxonList.size();
        if (chosenList != null) info += " chosenList:" + chosenList.size();
        
        //A.log("getMap(searchResults... output:" + output + " resultRank:" + resultRank);

	    if (Output.MAP_LOCALITY.equals(output)) { // for instance museums.
			chosenList = getSpecimensFromResults(chosenList, searchResults);
            int beforeChosenListSize = chosenList.size();
            countedCodes = chosenList;
            mappedCodes = chosenList;
			mapLocalities = true; 
			chosenList = getLocalitiesFromSpecimens(chosenList, searchResults);       
            localityCount = chosenList.size();
            info += " localities:" + localityCount;
			//if (title.contains("AFRC")) s_log.warn("getMap() beforeSize:" + beforeChosenListSize + " afterSize:"  + chosenList.size() + " info:" + info);                             
		} else if (ResultRank.SPECIMEN.equals(resultRank) || ResultRank.SPECIES.equals(resultRank)) {
            String titleTaxaClause = "";		
	        if (ResultRank.SPECIMEN.equals(resultRank)) {
			  chosenList = getSpecimensFromResults(chosenList, searchResults);
            } else {
  			  chosenList = getSpecimensCodesForTaxaFromResults(chosenList, taxonList, searchResults, connection);  
            }

            specimenCount = chosenList.size();
            mappedCodes = chosenList;
            info += " chosenList(specimen):" + chosenList.size();
   		    // If too many results, then map one from each location.
			int maxChosenListSize = MapMode.SMALL_MAP_SPECIMENS;
			s_log.debug("getMap(searchResults... chosenListSize:" + chosenList.size());
			// More than 1,000 specimens (Brian Fisher, 22 Dec 2026: four names, 2,078 specimens, all dots red and no
			// legend): the map of a search still colours its species when it can show them (MapMode.decide: the names
			// are no more than the legend's colours and the dots no more than it draws well). The dots, one specimen per
			// species at each locality, come from the rows held here, so the map reads one specimen per dot and never
			// every specimen. The stored maps of museums and places (withNames false) are as they were.
			if (withNames && chosenList.size() > maxChosenListSize) {
				dots = MapMode.dots(chosenList, searchResults);
				manySpecies = Math.max(namesMapped(chosenList, searchResults), dots.names);
				mode = MapMode.decide(manySpecies, dots.dots);
			}
			if (mode != null && mode.coloured()) {
				mapLocalities = false;
				info += " chosenList(species at localities):" + dots.codes.size();
				chosenList = new ArrayList<>(dots.codes);
			} else if (chosenList.size() > maxChosenListSize) {
				mapLocalities = true; 
				int beforeChosenListSize = chosenList.size();
				countedCodes = chosenList;
				chosenList = getLocalitiesFromSpecimens(chosenList, searchResults);
				
				localityCount = chosenList.size();
				info += " chosenList(localities):" + chosenList.size();

				s_log.warn("getMap() beforeSize:" + beforeChosenListSize + " afterSize:"  + chosenList.size());     
				// the page says so in the line over the map (ResultCounts.map: "One dot per map point")
			} else { 
			    mapLocalities = false;
   	   	  	    //titleEnd = " specimens" + titleTaxaClause + ")";			
			}

		} else {
		    s_log.warn("getMap() mapping of higher 'group by's not yet supported.");
		}	

        //if (title.contains("CASC")) s_log.warn("getMap() chosenList.size:" + chosenList.size() + " mapLocalities:" + mapLocalities + " specimenCount:" + specimenCount + " localityCount:" + localityCount + " info:" + info);

		map = new Map(chosenList, mapLocalities, specimenCount, localityCount, info, redFlagOption, connection);	
		// each locality's popup says how many specimens and species of these results are there (2026-12-21)
		if (mapLocalities) map.setLocalityCounts(localityCounts(countedCodes, chosenList, searchResults));

		// "26 names: 4,524 specimens at 401 localities; ..." (2026-12-22): counted from the rows held here, no query
		// The map of a search: the line is the view's count line (one form for every result view, 22 Dec 2026;
		// ResultCounts.map). A map of localities says specimens and localities once and why it is one dot per locality
		// (it was a second, yellow line), a map of one specimen has a line too, and one without a point says so.
		// The numbers are of every specimen mapped, on every kind of map (MapCounts, D-719): specimens, unique map
		// points, specimens without coordinates, recorded localities.
		if (mappedCodes != null) {
		    MapCounts counts = MapCounts.of(mappedCodes, searchResults);
		    if (withNames) {
		        int names = namesMapped(mappedCodes, searchResults);
		        map.setSubtitle(ResultCounts.map(names, ticked, counts, map.getPointsDrawn(), !mapLocalities,
		            mode == null || mode.coloured() ? null : ResultCounts.mapWhy(mode, names, manySpecies, ticked, dots.dots)));
		        // the specimens that are not species (identified only to genus, subfamily or family) are said as on the
		        // other views (24 Dec 2026: the map said "26 species: 4,565 specimens" and nothing of the 41)
		        SearchTally mapped = talliedMapped(mappedCodes, searchResults);
		        map.setSubtitle(ResultCounts.mapUnidentified(map.getSubtitle(), mapped.unidentifiedSpecimens(), mapped.unidentifiedRank()));
		    } else {   // the stored map of a museum, a group or a place
		        map.setSubtitle(counts.text("", MapCounts.cutNote(map.getPointsDrawn(), counts.points(), false)));
		    }
		}

		map.setTitle(title);
		
		//A.log("MapResultsAction.getMap() title:" + map.getTitle() + " resultRank:" + resultRank); //+ " chosenList:" + map.getChosenList() + " searchResults:" + searchResults);
        return map;
    }
    
    /**
     * For a map of localities: the specimens and the distinct species of the results at each locality
     * (MapCounts.localityKey; a locality with two pairs of coordinates has two dots, and both popups give the numbers of the
     * whole locality, which is what their link "List these specimens" opens), keyed by the lower-case code of the specimen that stands for the locality on the map
     * (localityCodes: one specimen code per locality). specimenCodes: the specimens that count; null for every result.
     * Value: {specimens, species}.
     */
    public static java.util.Map<String, int[]> localityCounts(java.util.Collection<String> specimenCodes,
            java.util.List<String> localityCodes, java.util.List<ResultItem> searchResults) {
        java.util.Set<String> counted = specimenCodes == null ? null : new HashSet<>(specimenCodes);
        java.util.Map<String, Integer> specimens = new java.util.HashMap<>();
        java.util.Map<String, java.util.Set<String>> species = new java.util.HashMap<>();
        java.util.Map<String, String> keyOfCode = new java.util.HashMap<>();
        for (ResultItem item : searchResults) {
            if (item == null || item.getCode() == null) continue;
            String key = localityKey(item);
            // neither a locality code nor a name: the dot stands for the specimens at its coordinates
            if (key == null && MapCounts.located(item.getDecimalLongitude(), item.getDecimalLatitude()))
                key = MapCounts.dotKey(null, item.getDecimalLongitude(), item.getDecimalLatitude());
            keyOfCode.put(item.getCode(), key);
            if (key == null || (counted != null && !counted.contains(item.getCode()))) continue;
            specimens.merge(key, 1, Integer::sum);
            String name = item.getFullName() != null ? item.getFullName() : item.getGenus() + " " + item.getSpecies();
            species.computeIfAbsent(key, k -> new HashSet<>()).add(name.toLowerCase());
        }
        java.util.Map<String, int[]> counts = new java.util.HashMap<>();
        if (localityCodes != null) for (String code : localityCodes) {
            String key = keyOfCode.get(code);
            if (key == null || !specimens.containsKey(key)) continue;
            counts.put(code.toLowerCase(), new int[] {specimens.get(key), species.get(key).size()});
        }
        return counts;
    }

    /**
     * The names mapped: the distinct names of the specimens, counted as the species list of the same search counts
     * them (AdvancedSearchResults.getSpeciesList: the species, named and morphospecies, by their full name; "(indet)"
     * names, names identified only to subfamily or family and names AntCat calls unidentifiable or unrecognized are
     * not species: the one rule of taxonomic counts, IdentificationLevel, 23 Dec 2026). specimenCodes: the specimens mapped; null for every result.
     */
    /** The tally (SearchTally, the one rule of taxonomic counts) of the specimens the map stands for. */
    public static SearchTally talliedMapped(java.util.Collection<String> specimenCodes, java.util.List<ResultItem> searchResults) {
        java.util.Set<String> counted = specimenCodes == null ? null : new HashSet<>(specimenCodes);
        java.util.List<ResultItem> rows = new ArrayList<>();
        if (searchResults != null) for (ResultItem item : searchResults) {
            if (item == null) continue;
            if (counted != null && !counted.contains(item.getCode())) continue;
            rows.add(item);
        }
        return SearchTally.of(rows);
    }

    public static int namesMapped(java.util.Collection<String> specimenCodes, java.util.List<ResultItem> searchResults) {
        java.util.Set<String> counted = specimenCodes == null ? null : new HashSet<>(specimenCodes);
        java.util.Set<String> names = new HashSet<>();
        if (searchResults != null) for (ResultItem item : searchResults) {
            if (item == null || !AdvancedSearchResults.countsAsSpecies(item)) continue;
            if (counted != null && !counted.contains(item.getCode())) continue;
            names.add(item.getFullName());
        }
        return names.size();
    }

    private ArrayList<String> getSpecimensCodesForTaxaFromResults(ArrayList<String> chosenList
      , ArrayList<ResultItem> taxonList, ArrayList<ResultItem> searchResults, Connection connection) {
        /*
           advancedSearchResults gets create by the initial search.  It is specimen level data.  JSP display it.
           Map and Compare both reduce this set, eliminating unimaged or unlocated.
           fullAdvancedSearchResults is the initial set.  Duplicated, kludgy.
           taxonList is the distinct set of taxons from the advancedSearchResults
           selectedTaxa is the list of selected taxa from the taxonList.
           In order to map from species, we will need to manually select the advancedSearchResults 
             that are in the selectedTaxa.
           */
        //A.log("getSpecimensCodesForTaxaFromResults()");

		ArrayList<String> codeList = new ArrayList<>();
		ArrayList<ResultItem> resultItems = searchResults;
        
        // Added to allow a null chosenList. Use all.
		if (chosenList == null) {
          for (ResultItem item : searchResults) {
			codeList.add(item.getCode());
          }          		
		  return codeList;
		}
        for (String chosen : chosenList) {
          if (chosen == null) s_log.warn("getSpecimensCodesForTaxafromResults() chosenList:" + chosenList);
          int thisChosen = Integer.parseInt(chosen);
          ResultItem selectedTaxon = taxonList.get(thisChosen);
          for (ResultItem item : searchResults) {
			try {
              //s_log.warn("getSpecimensCodesForTaxaFromResults() selectedTaxon.getFullName():" + selectedTaxon.getFullName() 
              //  + " item.getFullName():" + item.getFullName() + " item.getCode():" + item.getCode());
              if (selectedTaxon.getFullName().equals(item.getFullName())) {
                codeList.add(item.getCode());
              }
			} catch (IndexOutOfBoundsException e) {
				s_log.warn("getSpecimensCodesForTaxaFromResults() thisChosen:" + thisChosen + " searchResults:" + searchResults);
				throw e;
			}
          }
        }
        //s_log.warn("getSpecimensCodesForTaxaFromResults() codeList.size:" + codeList.size() 
        // + " selectedTaxa.size:" + selectedTaxa.size() + " theResults.size:" + theResults.size() 
        // + " codeList:" + codeList);
        return codeList;
    }    

    // NOT: for getSpecimensFromResults(ArrayList<String> chosen, ArrayList<ResultItem> searchResults) see superclass
    /* this takes a list of numbers representing which items were chosen,
       and the list of search results, and hands back a list of the specimens chosen
       based on the numbers */
    protected ArrayList<String> getSpecimensFromResults(ArrayList<String> chosenList, ArrayList<ResultItem> searchResults) 
      throws IndexOutOfBoundsException {
        ArrayList<String> codeList = new ArrayList<>();

        // Added to allow a null chosenList. Use all.
		if (chosenList == null) {
          for (ResultItem item : searchResults) {
			codeList.add(item.getCode());
          }          		
		  return codeList;
		}
        ResultItem thisItem = null;
        int thisChosen = 0;
        s_log.debug("getSpecimensFromResults()");
        for (String chosen : chosenList) {
            thisChosen = Integer.parseInt(chosen);
            thisItem = searchResults.get(thisChosen);
            codeList.add(thisItem.getCode());
        }
        
        return codeList;
    }

    /**
     * One specimen code per dot of a map by locality: the first specimen of each recorded locality at each map point
     * (MapCounts; until 27 Dec 2026 the first specimen of each locality, so a locality whose first specimen had no
     * coordinates was not on the map, and one with two pairs of coordinates had one dot). No specimen with
     * coordinates: the first specimen, so the map can say that none has any.
     */
    public static ArrayList<String> getLocalitiesFromSpecimens(ArrayList<String> chosenList, java.util.List<ResultItem> searchResults) {
        ArrayList<String> codeList = new ArrayList<>();
        HashSet<String> seen = new HashSet<>();
        java.util.Map<String, ResultItem> byCode = new java.util.LinkedHashMap<>();
        for (ResultItem item : searchResults) byCode.put(item.getCode(), item);
        String first = null;
        for (String code : chosenList == null ? new ArrayList<>(byCode.keySet()) : chosenList) {
            ResultItem item = byCode.get(code);
            if (item == null) continue;
            if (first == null) first = item.getCode();
            float lon = item.getDecimalLongitude(), lat = item.getDecimalLatitude();
            if (MapCounts.located(lon, lat) && seen.add(MapCounts.dotKey(localityKey(item), lon, lat))) codeList.add(item.getCode());
        }
        if (codeList.isEmpty() && first != null) codeList.add(first);
        return codeList;
    }

    private static String localityKey(ResultItem item) {
        return MapCounts.localityKey(item.getLocalityCode(), item.getLocalityName(), item.getCountry(), item.getAdm1());
    }

}
