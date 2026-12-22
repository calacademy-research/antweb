package org.calacademy.antweb.search;

import java.io.IOException;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.*;
import javax.sql.DataSource;

import org.apache.struts.action.*;

import java.sql.*;
import java.util.*;

import org.calacademy.antweb.Map;
import org.calacademy.antweb.home.*;
import org.calacademy.antweb.util.*;
import org.calacademy.antweb.search.FieldGuide;
import org.calacademy.antweb.*;
import org.calacademy.antweb.Formatter;
import org.calacademy.antweb.geolocale.*;

import org.apache.commons.logging.Log; 
import org.apache.commons.logging.LogFactory;


/**
 * /fieldGuideResults.do: a field guide (search/fieldGuide.jsp) of the rows chosen on a search's results
 * (common/specimen_list.js), logged-in users only (Check.loginForFeature). Chosen specimens give their species;
 * chosen taxa (the session's taxonList) give those species, genera or subfamilies; each with a map and the images
 * of one caste (fieldGuideCaste: the request's, else the search's, session attribute searchCaste, else worker;
 * decided 2026-10-27). Tables taxon, specimen, image. Docs: docs/flows/search.md. Tests:
 * test/org/calacademy/antweb/search/SearchRulesTest.java, tests/e2e/test_login_needed.py.
 */
public final class FieldGuideResultsAction extends ResultsAction {

    private static final Log s_log = LogFactory.getLog(FieldGuideResultsAction.class);

    public ActionForward execute(ActionMapping mapping, ActionForm form,
        HttpServletRequest request, HttpServletResponse response)
        throws IOException, ServletException {

        ActionForward loginNeeded = org.calacademy.antweb.util.Check.loginForFeature(request); if (loginNeeded != null) return loginNeeded;

        Locale locale = getLocale(request);
        HttpSession session = request.getSession();
        ActionForward forward = null;
        TaxaFromSearchForm taxaForm = (TaxaFromSearchForm) form;

        Overview overview = null;
        try {
            overview = OverviewMgr.getAndSetOverview(request);
        } catch (AntwebException e) {
            return OverviewMgr.returnMessage(request, mapping, e);
        }

        LocalityOverview localityOverview = (LocalityOverview) overview;

        if (taxaForm.getTaxa() != null || taxaForm.getChosen() != null) {

			String title = null;
			Taxon taxon = null;

			String[] chosen = taxaForm.getChosen();
			ArrayList<String> chosenList = new ArrayList<>(Arrays.asList(chosen));
			ArrayList<ResultItem> chosenResults = null;
			ArrayList<Taxon> chosenTaxa = null;

            String resultRank = taxaForm.getResultRank();
			if (resultRank == null) resultRank = ResultRank.SPECIMEN;
			
			// The caste chosen in the search; worker when none was chosen (decided 2026-10-27; was always queen).
			String caste = fieldGuideCaste(taxaForm.getCaste(), searchCaste(session.getAttribute(SEARCH_CASTE), session.getAttribute("advancedSearchResults")));
            s_log.debug("FieldGuideResultsAction.execute() caste:" + caste);
		
			AdvancedSearchResults searchResults = (AdvancedSearchResults) session.getAttribute("advancedSearchResults");      
			if (searchResults == null) {
	          s_log.warn("execute() WST. searchResults is null. Sending to login.");
			  return mapping.findForward("goToLogin");
			}

            if (ResultRank.SPECIMEN.equals(resultRank)) {
				chosenResults = getChosenResultsFromResults(chosenList, searchResults.getResults());
				forward = mapping.findForward("fieldGuideByTaxon");
				title = "Species Field Guide";  
				s_log.debug("execute() chosenResults (specimens) count:" + chosenResults.size());
			} else if (ResultRank.isTaxonRank(resultRank)) {
			    // The taxaList is the list of taxons for which we want to see specimens.
				// The chosenList is the selected values from the taxaList
				// The searchResults are the specimen level data. 
				ArrayList<ResultItem> taxonList = (ArrayList) session.getAttribute("taxonList");
				if (searchResults == null) return mapping.findForward("sessionExpired");
				
				chosenResults = getSpecimensForTaxaFromResults(chosenList, taxonList, searchResults.getResults());
				
				//if (ResultRank.SPECIES.equals(resultRank)) chosenResults = getSpecimensForTaxaFromResults(chosenList, taxonList, searchResults.getResults());
				//if (ResultRank.GENUS.equals(resultRank)) chosenResults = getSpecimensForTaxaFromResults(chosenList, taxonList, searchResults.getResults());
				//if (ResultRank.SUBFAMILY.equals(resultRank)) chosenResults = getSpecimensForTaxaFromResults(chosenList, taxonList, searchResults.getResults());
				forward = mapping.findForward("fieldGuideByTaxon");
				title = new Formatter().capitalizeFirstLetter(resultRank) + " Field Guide";
				s_log.debug("execute() chosenResults (taxon) count:" + chosenResults.size());   // For Bay Area ants Marin: 383
			} else {
			    String message = "Unsupported Result Rank for Field Guide:" + Html.esc(resultRank);
			    s_log.error("execute() " + message);
			    request.setAttribute("message", message);
			    return mapping.findForward("message");
            }
            FieldGuide fieldGuide = new FieldGuide();
            Connection connection = null;
            String dbMethodName = DBUtil.getDbMethodName("FieldGuideResultsAction.execute()");
            try {
              DataSource dataSource = getDataSource(request, "conPool");
              connection = DBUtil.getConnection(dataSource, dbMethodName);
    		  fieldGuide.setOverview(localityOverview);
    		  String fgRank = "species"; if (ResultRank.SPECIES.equals(resultRank)) fgRank = "genus";
			  fieldGuide.setRank(fgRank);

              if (localityOverview.getExtent() == null) s_log.warn("execute() localityOverview:" + localityOverview + " has empty blank extent");
			  
			  fieldGuide.setExtent(localityOverview.getExtent());
              chosenTaxa = getChosenTaxa(request, chosenResults, resultRank, caste, localityOverview, connection);    
              s_log.debug("execute() (chosenTaxa) count:" + chosenTaxa.size());    // For Bay Area ants Marin: 81
			  fieldGuide.setTaxa(chosenTaxa);			  
		  	  fieldGuide.setTitle((String) session.getAttribute("searchTitle"));	
            } catch (SQLException | AntwebException e) {
                s_log.error("execute() e:" + e + " caught on request:" + AntwebUtil.getRequestInfo(request));
                s_log.info(AntwebUtil.getStackTrace(e));
            } finally {
               DBUtil.close(connection, this, dbMethodName);
            }
            s_log.debug("chosenTaxa count:" + chosenTaxa.size() + " chosenTaxa field guide taxa count:" + fieldGuide.getTaxa().size());

            // The heading says "selected results" only where rows were ticked (fieldGuide-body.jsp, 2026-12-21).
            ArrayList<ResultItem> listedTaxa = (ArrayList) session.getAttribute("taxonList");
            int listedRows = ResultRank.SPECIMEN.equals(resultRank) || listedTaxa == null ? searchResults.getResults().size() : listedTaxa.size();
            request.setAttribute("fieldGuideOfSelection", MapResultsAction.isSelection(request, chosen, listedRows));

            request.setAttribute("fieldGuide", fieldGuide);
            request.setAttribute("title", title);                
            request.setAttribute("chosenTaxa", chosenTaxa);
        } else {
            String message = "No taxa chosen/found for target:" + Html.esc(HttpUtil.getTarget(request));
            s_log.warn(message);
            request.setAttribute("message", message);
            return mapping.findForward("message");
        }

        saveToken(request);
        return forward;
    }

    /** Session attribute: the caste chosen in the last advanced search (SearchAction). */
    public static final String SEARCH_CASTE = "searchCaste";

    /**
     * The caste chosen in the last search (male, queen, worker, other), or null: none chosen, or the session's
     * results are a collection page's specimens (CollectionAction), not that search's.
     */
    public static String searchCaste(Object attribute, Object currentResults) {
        if (currentResults instanceof org.calacademy.antweb.Collection) return null;
        return attribute instanceof String ? (String) attribute : null;
    }

    /**
     * The caste of the field guide's images: a caste given with the request, else the caste chosen in the search,
     * else worker (decided by Brian Fisher 2026-10-27; before, field guides from a search always showed queens).
     */
    public static String fieldGuideCaste(String requestCaste, String searchCaste) {
        if (isCaste(requestCaste)) return requestCaste;
        if (isCaste(searchCaste)) return searchCaste;
        return Caste.WORKER;
    }

    private static boolean isCaste(String caste) {
        return Caste.MALE.equals(caste) || Caste.QUEEN.equals(caste) || Caste.WORKER.equals(caste) || Caste.OTHER.equals(caste);
    }

    /**
     * The field guide's pages for a list of species, {subfamily, genus, species} each (the field guide of a search,
     * SearchAction.doFieldGuide, 2026-12-21): the species' taxon with its map and the images of the caste, as
     * getChosenTaxa makes them for chosen rows. A name without a taxon is left out.
     */
    public static ArrayList<Taxon> speciesTaxa(List<String[]> species, String caste, LocalityOverview overview, Connection connection)
            throws SQLException, AntwebException {
        ArrayList<Taxon> taxa = new ArrayList<>();
        TaxonDb taxonDb = new TaxonDb(connection);
        for (String[] row : species) {
            // A species name of the specimens without one taxon row (none, or one in two subfamilies: getFullTaxon
            // throws for both) is left out; it failed the whole guide (2026-12-21, Genus is Camponotus).
            Taxon taxon = null;
            try {
                taxon = taxonDb.getFullTaxon(Family.FORMICIDAE, row[0], row[1], row[2], null, Rank.SPECIES);
            } catch (AntwebException e) {
                s_log.warn("speciesTaxa() left out " + row[0] + " " + row[1] + " " + row[2] + ": " + e);
                continue;
            }
            if (taxon == null) continue;
            taxon.setMap(new Map(taxon, overview, connection));
            taxon.setImages(connection, overview, caste);
            taxa.add(taxon);
        }
        Collections.sort(taxa);
        return taxa;
    }

    // If we want all specimens for a taxa instead of all qualifiying specimens of a taxa:
    private ArrayList<Taxon> getChosenTaxa(HttpServletRequest request, ArrayList<ResultItem> chosenResults
            , String resultRank, String caste, Overview overview, Connection connection) throws SQLException, AntwebException {
        ArrayList<Taxon> chosenTaxa = new ArrayList<>();

        s_log.debug("getChosenTaxa() chosenResults:" + chosenResults.size() + " resultRank:" + resultRank + " overview:" + overview);
        String distinctTaxonName = "";
        Collections.sort(chosenResults);  // Must be sorted here in order to remove duplicates
        for (ResultItem resultItem : chosenResults) {
            if (resultItem.getTaxonName().equals(distinctTaxonName)) continue;
            distinctTaxonName = resultItem.getTaxonName();
            if (overview == null) overview = ProjectMgr.getProject(Project.ALLANTWEBANTS);
                Taxon taxon = null;
				if (ResultRank.SPECIES.equals(resultRank) || ResultRank.SPECIMEN.equals(resultRank)) {
                    taxon = new TaxonDb(connection).getFullTaxon(Family.FORMICIDAE, resultItem.getSubfamily(), resultItem.getGenus(), resultItem.getSpecies(), null, Rank.SPECIES);
                    if (taxon == null) {
                      s_log.error("getChoseTaxa() subfamily:" + resultItem.getSubfamily() + " species:" + resultItem.getSpecies() + " genus:" + resultItem.getGenus());
                      // Last time this happened (in dev env) it was a data problem, remedied by a production database reload.
                      continue;
                    }
             	// taxon.setChildrenLocalized(project);
			} else {
  				 if (ResultRank.GENUS.equals(resultRank)) {
                    taxon = new TaxonDb(connection).getFullTaxon(Family.FORMICIDAE, resultItem.getSubfamily(), resultItem.getGenus(), null, null, resultRank);
                } else if (ResultRank.SUBFAMILY.equals(resultRank)) {
                    //taxon = Taxon.getInstance(connection, Family.FORMICIDAE, resultItem.getSubfamily(), resultItem.getSubfamily(), null, null, resultRank);  // Subfamily mentionned twice was a bug?
                    taxon = new TaxonDb(connection).getFullTaxon(Family.FORMICIDAE, resultItem.getSubfamily(), null, null, null, resultRank);
                }                  
	   		      //taxon.setChildren(project);
			}
            Map map = new Map(taxon, (LocalityOverview) overview, connection);
            taxon.setMap(map);	  			  

            //taxon.setImages(overview, false);                 
            taxon.setImages(connection, overview, caste);
            chosenTaxa.add(taxon);
        }
        Collections.sort(chosenTaxa);
        return chosenTaxa;
    }

    protected ArrayList<ResultItem> getSpecimensForTaxaFromResults(ArrayList<String> chosenList
            , ArrayList<ResultItem> theTaxa, ArrayList<ResultItem> searchResults) {
        ArrayList<ResultItem> theSpecimens = new ArrayList<>();
        ResultItem thisItem;
        int thisChosen = 0;
  
        for (String chosenListNext : chosenList) {
            thisChosen = Integer.parseInt(chosenListNext);
            thisItem = theTaxa.get(thisChosen);
            for (ResultItem resultItem : searchResults) {
                if (java.util.Objects.equals(thisItem.getSpecies(), resultItem.getSpecies())   // null-safe (2026-10-28)
                  && java.util.Objects.equals(thisItem.getGenus(), resultItem.getGenus())
                   ) {
                   //s_log.info("getSpecimensForTaxaFromResults() added - thisItem.species:" + resultItem.getCode());
                    theSpecimens.add(resultItem);
                }
            }    
        }   
        s_log.debug("getSpecimensForTaxaFromResults() chosenList:" + chosenList.size()
            + " theTaxa:" + theTaxa.size()
            + " searchResults:" + searchResults.size()
            + " theSpecimens:" + theSpecimens.size());
          // for Bay Area Ants Marin: chosenList:63 theTaxa:63 searchResults:333 theSpecimens:383
        return theSpecimens;
    }

/*
    // If we only wanted qualifying specimens on the map, as opposed to all for the taxon, this...
    private ArrayList<Taxon> getChosenTaxa(HttpServletRequest request, ArrayList<ResultItem> chosenResults
            , String resultRank, String project, Connection connection) {
        
        ArrayList<Taxon> chosenTaxa = new ArrayList();

        //s_log.warn("getChosenTaxa() chosenResults:" + chosenResults.size() + " resultRank:" + resultRank + " project:" + project);            
        
        String distinctTaxonName = "";
        Taxon taxon = null;
        ArrayList specimenList = new ArrayList();
        for (ResultItem resultItem : chosenResults) {
          if (!resultItem.getTaxonName().equals(distinctTaxonName)) {  // new taxon set in specimen list

            if (taxon != null) {  // finish and add the last one
              taxon.setMap(new Map(specimenList, connection));
              chosenTaxa.add(taxon);         
              specimenList = new ArrayList();
            }
            distinctTaxonName = resultItem.getTaxonName();

                if ((project == null) || ("".equals(project))) project = "allantwebants";

				if ((resultRank.equals("species") || (resultRank.equals("specimen")))) {
                  taxon = Taxon.getInstance(connection, resultItem.getSpecies(), resultItem.getGenus(), "species");
	//  			  taxon.setChildrenLocalized(project);
				} else {
  				  if (resultRank.equals("genus")) {
                    taxon = Taxon.getInstance(connection, resultItem.getGenus(), null, resultRank);
                  } else if (resultRank.equals("subfamily")) {
                    taxon = Taxon.getInstance(connection, resultItem.getSubfamily(), null, resultRank);                
                  }                  
	   		      //taxon.setChildren(project);
				}
				
				// Only if we want all specimens for the taxon.  If we want result set specimens...
                //org.calacademy.antweb.Map map = new org.calacademy.antweb.Map(taxon, project, connection);
                //taxon.setMap(map);	  			  

                taxon.setImages(project, false);                 
           
          } // end if new taxon

          specimenList.add(resultItem.getCode());

        } // end for loop
        if (taxon != null) {  // finish and add the last one
        s_log.warn("getChosenTaxa add taxon:" + taxon + " with specimenList:" + specimenList);
          taxon.setMap(new Map(specimenList, connection));
          chosenTaxa.add(taxon);         
        }                 
                 
        return chosenTaxa;
    }

*/
}



