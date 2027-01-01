package org.calacademy.antweb.search;

import java.io.*;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.servlet.http.HttpServletResponse;
import javax.sql.DataSource;

import org.apache.struts.action.Action;
import org.apache.struts.action.ActionForm;
import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionMapping;

import java.sql.*;
import java.util.*;
import java.util.Date;

import org.calacademy.antweb.*;
import org.calacademy.antweb.home   .*;
import org.calacademy.antweb.util.*;
import org.calacademy.antweb.search.*;
import org.calacademy.antweb.geolocale.*;

import org.apache.commons.logging.Log; 
import org.apache.commons.logging.LogFactory;
import org.calacademy.antweb.util.exception.TaxonNotFoundException;

/**
 * /fieldGuide.do: a printable field guide (search/fieldGuide.jsp) of a taxon's children in a place (subfamily,
 * genus, species parameters; "Create Field Guide" on a taxon page) or of every taxon of one rank in a place (rank=;
 * the Field Guides menu of a place's species list), with images, maps and habitat summaries (FieldGuide, TaxaPage;
 * tables taxon, specimen, image). Open to every visitor since 2026-12-22 (Brian Fisher, 21 Dec 2026: a login only
 * where a tool is costly): a visitor without a login gets the first 200 taxa, cut before their images, maps and
 * habitats are read, and a line that says so (util.VisitorLimits), 3 such field guides at a time; logged-in users
 * get every taxon. Read-only. Docs: docs/flows/places.md. Tests: VisitorLimitsTest,
 * tests/unit/test_login_only_where_costly.py, tests/e2e/test_field_guide_compare.py, test_login_needed.py.
 */
public final class FieldGuideAction extends AntwebAction {

    private static final Log s_log = LogFactory.getLog(FieldGuideAction.class);
    
    // Up to 3 field guides built at the same time for visitors who are not logged in (the old check
    // "count > 2" before counting let 3 run); thread-safe since 2026-10-26 (finding F2).
    private final static int MAX_SIMULTANEOUS_EXECUTES = 3;
    private static final ConcurrencyLimiter s_limiter = new ConcurrencyLimiter(MAX_SIMULTANEOUS_EXECUTES);
    
	public ActionForward execute(ActionMapping mapping, ActionForm form,
		HttpServletRequest request, HttpServletResponse response)
		throws IOException, ServletException {

        ActionForward d = Check.valid(request, mapping); if (d != null) return d;

        Login accessLogin = LoginMgr.getAccessLogin(request);

		Date startTime = new Date(); // for AntwebUtil.finish(request, startTime);

        HttpSession session = request.getSession();
        //if (session.getAttribute("activeSession") == null) return mapping.findForward("sessionExpired");
        
    	FieldGuide fieldGuide = new FieldGuide();
		FieldGuideForm fieldGuideForm = (FieldGuideForm) form;

		String rank = fieldGuideForm.getRank();
		String subfamily = fieldGuideForm.getSubfamily();
		String genus = fieldGuideForm.getGenus();
		String species = fieldGuideForm.getSpecies();
		String subspecies = fieldGuideForm.getSubspecies();

        Overview overview = null;
        try {
            overview = OverviewMgr.getAndSetOverview(request);
        } catch (AntwebException e) {
            return OverviewMgr.returnMessage(request, mapping, e);
        }

        LocalityOverview localityOverview = null;        
        if (overview instanceof LocalityOverview) {
            localityOverview = (LocalityOverview) overview;
        }
                    
		if (rank != null && rank.length() == 0) {
			rank = null;
		}
	
		if (rank == null) {
		  if (subspecies != null && !subspecies.equals("")) {
		    rank = "subspecies";
		  } else if (species != null && !species.equals("")) {
		    rank = "species";
          } else if  (genus != null && !genus.equals("")) {
            rank = "genus";
          } else rank = "subfamily";
		}

		// The same check as the list page (TaxaPageAction), before the rank is used for anything (2026-12-31).
		if (!Rank.isFieldGuideRank(rank)) {
			request.setAttribute("message", "invalid rank:" + Html.esc(rank));
			return mapping.findForward("message");
		}
	
		String caste = fieldGuideForm.getCaste();
		if (AntwebProps.isDevMode() && Caste.DEFAULT.equals(caste)) {
		  caste = Caste.QUEEN;
        }
        s_log.debug("FieldGuideAction.execute() caste:" + caste);
        
        boolean held = false;
        if (LoginMgr.getAccessLogin(request) == null) {
            held = s_limiter.tryAcquire();
            if (!held) {
                LogMgr.appendLog("throttle.txt", DateUtil.getFormatDateTimeStr(new Date()) + " " + AntwebUtil.getRequestInfo(request));
                String message = "Only " + MAX_SIMULTANEOUS_EXECUTES + " simultaneous field guide creation requests allowed at a time... try again shortly or log in for unrestricted access.";
                request.setAttribute("message", message);
                return mapping.findForward("message");
            }
        }

		String results = null;
		ArrayList<Taxon> theTaxa = null;
		Connection connection = null;
        String dbMethodName = DBUtil.getDbMethodName("FieldGuideAction.execute()");
		try {
			DataSource dataSource = getDataSource(request, "conPool");

            connection = DBUtil.getConnection(dataSource, dbMethodName);

            //if (DBUtil.isServerBusy(dataSource, request)) {
            if (DBStatus.isServerBusy(connection, request)) {
              return mapping.findForward("message");
            }

            /*
   		    // Caching Logic Part I
            boolean isGetCache = "true".equals(fieldGuideForm.getGetCache());  // this forces the fetching from cache if available.
            String data = null;               
            boolean isGenCache = "true".equals(fieldGuideForm.getGenCache());

            if (!isGenCache) {
              // Return a cache paged if not logged in, and cached.              
              boolean fetchFromCache = AntwebCacheMgr.isFetchFromCache(accessLogin, isGetCache);              
              s_log.debug("execute() fetchFromCache:" + fetchFromCache);
              if (fetchFromCache) {
                data = AntwebCacheMgr.fetchFromCache("fieldGuide", subfamily, genus, rank, overview);
                if (data != null) {
                  //if (AntwebProps.isDevOrStageMode())
                    s_log.info("execute() Fetched cached page.  subfamily:" + subfamily + " genus:" + genus + " rank:" + rank + " overview:" + overview.getName() + " cacheType:fieldGuide");              
                  PrintWriter out = response.getWriter();
                  out.println(data);
                  return null;
                } else {
                  if (isGetCache) {
                    String message = "not fetched from cache.  Subfamily:" + Html.esc(subfamily) + " genus:" + Html.esc(genus) + " rank:" + Html.esc(rank) + " overview:" + Html.esc(overview.getName()) + " cacheType:fieldGuide";
                    //if (AntwebProps.isDevOrStageMode()) 
                      s_log.info("Execute() " + message); 
                    request.setAttribute("message", message);
                    return mapping.findForward("message");
                  }
                }
              }
            }
            */

			fieldGuide.setOverview(overview);
			fieldGuide.setRank(rank);

            if (localityOverview != null) {
                if (Utility.isBlank(localityOverview.getExtent())) s_log.info("execute() overview:" + overview + " has empty blank extent");
                fieldGuide.setExtent(localityOverview.getExtent());
            }
            
            s_log.debug("execute() overview:" + overview + " subfamily:" + subfamily);

			if (subfamily != null || genus != null || species != null) {
    		    // Taxon Field Guides

                Taxon taxon = null;

                String checkMessage = null;
                if (Rank.SUBFAMILY.equals(rank) && (subfamily == null))
                    checkMessage = "Must specify subfamily:" + subfamily + " to get taxon of rank:" + rank + ". ";
                if (Rank.GENUS.equals(rank) && (genus == null))
                    checkMessage = "Must specify genus:" + genus + " to get taxon of rank:" + rank + ". ";
                if (Rank.SPECIES.equals(rank) && (genus == null || species == null))
                    checkMessage = "Must specify genus:" + genus + " and species:" + species + " to get taxon of rank:" + rank + ". ";
                if (Rank.SUBSPECIES.equals(rank) && (genus == null || species == null || subspecies == null))
                    checkMessage = "Must specify genus:" + genus + ", species:" + species + " and subspecies:" + subspecies + " to getFullTaxon of rank:" + rank + ". ";
                if (checkMessage != null) {
                    s_log.info("execute() " + checkMessage + " requestInfo:" + AntwebUtil.getRequestInfo(request));
                } else {
                    taxon = new TaxonDb(connection).getFullTaxon(subfamily, genus, species, subspecies, rank);
                }

                if (taxon == null) {
                    String message = "taxon not found for subfamily:" + Html.esc(subfamily) + " genus:" + Html.esc(genus) + " species:" + Html.esc(species) + " subfamily:" + Html.esc(subfamily);
                    s_log.error("execute() " + message);
                    request.setAttribute("message", message);
                    return mapping.findForward("message");
                }

                fieldGuide.setShowTaxon(taxon);
                // the Map tab of the taxon's tab row (common/taxonTabs.jsp, 2026-12-21): one row read
                request.setAttribute(TaxonPages.HAS_MAP, TaxonPages.isMapTooLarge(taxon.getRank())
                    || (localityOverview != null && org.calacademy.antweb.Map.hasGeoreferenced(taxon, localityOverview, connection)));

				if (taxon.getRank().equals(Rank.SPECIES) || taxon.getRank().equals(Rank.SUBSPECIES)) {
					taxon.setChildrenLocalized(connection, overview);
				} else {
					taxon.setChildren(connection, overview);
				}
				theTaxa = taxon.getChildren();
                s_log.debug("execute() rank:" +  rank + " order:" + taxon.getOrderName() + " family:" + taxon.getFamily() + " subfamily:" + subfamily + " genus:" + genus + " species:" + species + " taxa.size:" + theTaxa.size());


				fieldGuide.setTitle(subfamily, genus, species, overview.getName());
				// a visitor without a login: the first taxa only, cut before the costly part (setMembers)
				fieldGuide.setTaxa(VisitorLimits.limit(theTaxa, accessLogin != null, VisitorLimits.TAXON,
				    Rank.getPluralRank(Rank.getNextRank(taxon.getRank())), VisitorLimits.FIELD_GUIDE, request::setAttribute));
				
				fieldGuide.setMembers(connection, overview);
			} else { 
			    // Regional Field Guides
                s_log.debug("execute() rank:" + rank + " overview:" + overview + " caste:" + caste);
         		
         		TaxaPage taxaPage = new TaxaPage();

				boolean withImages = true;     // Mark.  Temp.  True creates performance problems;
				if (Project.ALLANTWEBANTS.equals(overview)) withImages = false;
                // the taxa of the place's list in its Names setting (D-747, 30 Dec 2026), by the list page's own query: the
                // setting of the address, which the link of the list writes, or the one the list opens with. It read
                // "all determined" whatever the list showed, so a guide opened from Curated had morphospecies nobody curated.
                String namesChoice = StatusSet.getStatusSet(request, overview);
				String successMsg = fetchListed(taxaPage, connection, overview, rank, caste, namesChoice);
				request.setAttribute("fieldGuideNames", StatusSet.choiceLabel(namesChoice, rank, overview.getName()));
                if (successMsg != null) {
                    request.setAttribute("message", successMsg);
                    return mapping.findForward("message");
                }
                // With withImages set, a request like this will take 2/5 minutes...  Really, still?
                //   http://localhost/antweb/taxonomicPage.do?rank=genus&project=allantwebants
				fieldGuide.setTitle("of " + Rank.getPluralRank(rank) + " in " + overview.getTitle());				
				// a visitor without a login: the first taxa only, cut before the costly part (setMembers)
				fieldGuide.setTaxa(VisitorLimits.limit(taxaPage.getChildren(), accessLogin != null,
				    overview instanceof Project || overview instanceof Museum ? VisitorLimits.LIST : VisitorLimits.PLACE,
				    Rank.getPluralRank(rank), VisitorLimits.FIELD_GUIDE, request::setAttribute));
				fieldGuide.setMembers(connection, overview);                
                s_log.debug("after");
			}

			/*
   		    // Caching Logic Part II
            if (!isGenCache && !isGetCache) {
                int busy = DBUtil.getNumBusyConnections(dataSource);  
                // A.log("execute() rank:" + rank + " subfamily:" + subfamily + " genus:" + genus);                                            
                AntwebCacheMgr.finish(request, connection, busy, startTime, "fieldGuide", subfamily, genus, rank, overview);
            }
			*/

            request.setAttribute("fieldGuide", fieldGuide);

		} catch (SQLException e) {
			s_log.error("execute() 1 e:" + e + " subfamily:" + subfamily + " genus:" + genus + " species:" + species + " subspecies:" + subspecies + " overview:" + overview.getName() + " rank:" + rank);

		} catch (ClassCastException e) {
            String message = "Specimen level field guides not supported.";
            request.setAttribute("message", message);
            if (AntwebProps.isDevMode()) AntwebUtil.logStackTrace(e);
            //s_log.error("execute() 1 e:" + e + " requestInfo:" + AntwebUtil.getRequestInfo(request));	
            return mapping.findForward("message");  		
        } catch (NumberFormatException e) {
            if (AntwebProps.isDevMode()) AntwebUtil.logStackTrace(e);
            String message = Html.esc(e.toString());
            s_log.error("execute() 2 e:" + e + " requestInfo:" + AntwebUtil.getRequestInfo(request));	
            request.setAttribute("message", message);
            return mapping.findForward("message");
        } catch (ArrayIndexOutOfBoundsException e) {
            s_log.warn("FieldGuideForm:" + fieldGuideForm);
            AntwebUtil.logStackTrace(e);
        } catch (TaxonNotFoundException e) {
            // the not-found page (2026-12-21); the lookup's own line goes to the log only
            String message = e.getMessage();
            String logMessage = message + " " + HttpUtil.getTarget(request) + " referrer:" + HttpUtil.getReferrerUrl(request);
            LogMgr.appendWebLog("taxonNotFound.txt", logMessage, true);
            String typedTaxon = NotFound.taxonTyped(request.getParameter("subfamily"), request.getParameter("genus"), request.getParameter("species"), request.getParameter("subspecies"), request.getParameter("name"));
            return NotFound.forward(request, mapping, NotFound.withSuggestions(NotFound.taxon(typedTaxon), typedTaxon), typedTaxon);
        } catch (Exception e) {
            s_log.error("execute() 3 e:" + e);
            AntwebUtil.logStackTrace(e);
		} finally {
		    if (held) s_limiter.release();
            QueryProfiler.profile("fieldGuide", startTime);   
            DBUtil.close(connection, this, dbMethodName);
		}

		// Set a transactional control token to prevent double posting
	    saveToken(request);
		
        HttpUtil.finish(request, startTime);
          
        try {
          request.setAttribute("fieldGuideTaxaHashCode", fieldGuide.getTaxa().hashCode());  
        } catch (NullPointerException e) {
          s_log.error("execute() NPE on fieldGuildeTaxaHashCode.");
        }
        /* This is added to help us trap the "Incorrect fieldGuide taxa" condition.  After
           server restart the field guide returned is correct, but it's taxa has a 1 as
           it's hashcode and the set is empty */
		//s_log.warn("fieldGuide taxaSize:" + fieldGuide.getTaxa().size() + " request:" + request + " fieldGuide:" + fieldGuide + " theTaxa:" + fieldGuide.getTaxa() + " hashCode:" + fieldGuide.getTaxa().hashCode());
        
		return mapping.findForward("fieldGuideByTaxon");
	}

    /** The rows of a place's list of this rank in a Names setting, as its page shows them: the steps of TaxaPageAction.execute, to change together with it. */
    public static String fetchListed(TaxaPage taxaPage, Connection connection, Overview overview, String rank, String caste, String namesChoice) throws SQLException {
        if ((Rank.GENUS.equals(rank) && ListView.readsPlaceSpecimens(overview)) || (Rank.SPECIES.equals(rank) && ListView.addsSpecimenNames(overview)))
            taxaPage.loadCollected(connection, overview, rank);
        String message = taxaPage.fetchChildren(connection, overview, rank, false, true, false, true, caste, StatusSet.listStatusSet(namesChoice, overview.getName()));
        if (message != null) return message;
        // the rows the page leaves out: in Valid and Curated a genus known there only from specimens identified to genus
        if (Rank.GENUS.equals(rank)) taxaPage.findGenusRows(connection, overview, namesChoice);
        // and in All specimen names the rows of specimens identified only to genus or higher, which have links of their own (D-725, D-728)
        if (ListView.countsWhatIsHeld(overview, namesChoice) && taxaPage.getChildren() != null)
            taxaPage.getChildren().removeIf(t -> Rank.SPECIES.equals(rank) ? PlaceNameGroups.isUnidentified(t) : PlaceNameGroups.isPlaceholderRow(t));
        return null;
    }
}
