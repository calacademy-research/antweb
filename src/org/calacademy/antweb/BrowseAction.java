package org.calacademy.antweb;

import java.io.*;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.*;
import org.apache.struts.action.*;
import java.sql.*;
import java.util.Date;
import java.util.MissingResourceException;

import javax.sql.DataSource;

import org.calacademy.antweb.home.TaxonDb;
import org.calacademy.antweb.home.HomonymDb;

import org.calacademy.antweb.upload.UploadAction;
import org.calacademy.antweb.util.*;
import org.calacademy.antweb.util.exception.*;
import org.calacademy.antweb.geolocale.*;

import org.apache.commons.logging.Log; 
import org.apache.commons.logging.LogFactory;

/**
 * The taxon pages: /description.do (Overview, taxonPage.jsp; homonymPage.jsp for a homonym), /browse.do (the child
 * list, showBrowse.jsp), /images.do (imagePage.jsp), and the compare tools /getComparison.do (comparison.jsp) and
 * /mapComparison.do (mapComparison.jsp; form browseForm in session scope; the oneView.do mapping is commented out).
 * The page type comes from the request URL. Finds the place (OverviewMgr), redirects taxonName= and antcatId= to the
 * taxon's page, reads the taxon (TaxonDb.getFullTaxon, else HomonymDb.getFullHomonym), its row in the place's list,
 * the view (StatusSet.getStatusSet; ListView for the genus rows of a subfamily and the genus page's line; the view Not
 * curated of a genus, home.PlaceGenusCurationDb), the
 * not-recorded notice and indet line (PlaceTaxonNotes), images,
 * children and map. The comparisons (getComparison.do, mapComparison.do) are open to every visitor since 2026-12-22:
 * a visitor without a login gets the first taxa (util.VisitorLimits), two pages of each kind at a time
 * (ConcurrencyLimiter); logged-in users get every taxon. Page text is saved and prepared by DescriptionAction. Docs:
 * docs/flows/taxon-pages.md (the full code path), docs/flows/places.md (compare tools), docs/numbers.md rows 38 to
 * 57. Tests: tests/e2e/test_taxon_pages.py, tests/e2e/test_page_content.py, tests/e2e/test_field_guide_compare.py,
 * tests/e2e/test_login_needed.py, tests/unit/test_login_only_where_costly.py.
 */
public class BrowseAction extends DescriptionAction {

    private static final Log s_log = LogFactory.getLog(BrowseAction.class);

    // Up to 2 of each comparison built at the same time for visitors who are not logged in (finding F2).
    private static final ConcurrencyLimiter s_mapComparisonLimiter = new ConcurrencyLimiter(2);
    private static final ConcurrencyLimiter s_getComparisonLimiter = new ConcurrencyLimiter(2);
    private static final ConcurrencyLimiter s_rowMapsLimiter = new ConcurrencyLimiter(2);   // setRowMaps, no place

    /**
     * True when the taxon is of exactly this rank. Not instanceof: Species extends Genus extends Subfamily extends
     * Family, so "taxon instanceof Subfamily" is true on every genus and species page too. 2026-11-17 (Jack Longino,
     * Brian Fisher: species images pages had become slow): the genus rows of the whole subfamily and the subfamily rows
     * of the family, meant for subfamily and family pages, were read on every genus and species page (about 5 of the
     * 7 seconds of images.do for Pheidole megacephala on staging), and the Fossil button of a subfamily page checked the
     * whole family.
     */
    public static boolean isRank(Taxon taxon, String rank) {
        return taxon != null && rank != null && rank.equals(taxon.getRank());
    }

    /**
     * The small maps of a taxon's Images tab (Brian Fisher, 2026-12-26: the choice of the fourth image as on place
     * pages, D-524): the places of the page's species or genera, or of the specimens photographed, for
     * common/rowMaps.jsp. Nothing is read unless the address asks for a map in Shot "All".
     */
    private static void setRowMaps(HttpServletRequest request, Connection connection, Taxon taxon, Overview overview) {
        String kind = ImageRowMaps.shownOnTaxon(taxon.getRank(), HttpUtil.shotView(request), request.getParameter(ImageRowMaps.FOURTH));
        if (ImageRowMaps.LABEL.equals(kind)) return;
        String place = ImageRowMaps.placeCondition(overview.getSearchCriteria());
        ImageRowMaps.Points maps;
        if (ImageRowMaps.SPECIMEN.equals(kind)) {
            if (HttpUtil.isBot(request)) {   // the codes of every specimen of a species in one query: not for robots
                request.setAttribute("rowMapsBusy", Boolean.TRUE);
                return;
            }
            maps = ImageRowMaps.loadSpecimens(connection, ImageRowMaps.rowCodes(taxon.getChildren()));
        } else {
            String condition = ImageRowMaps.taxonCondition(taxon.getRank(), taxon.getSubfamily(), taxon.getGenus(), place);
            if (condition == null) return;
            // In all of AntWeb a query reads every specimen of the genus or subfamily: not for robots, and two at a time
            // (review of #547); the page then shows the labels and says why.
            if (place == null && (HttpUtil.isBot(request) || !s_rowMapsLimiter.tryAcquire())) {
                request.setAttribute("rowMapsBusy", Boolean.TRUE);
                return;
            }
            try {
                maps = ImageRowMaps.loadTaxon(connection, ImageRowMaps.rowsOf(taxon.getRank()), condition, place == null);
            } finally {
                if (place == null) s_rowMapsLimiter.release();
            }
        }
        if (maps == null) return;   // a failed query: the labels, never an error
        request.setAttribute("rowMapsJson", maps.toJson());
        request.setAttribute("rowMapsKind", kind);
        if (place == null) {
            request.setAttribute("rowMapsAnywhere", Boolean.TRUE);
        } else if (ImageRowMaps.MAP.equals(kind)) {
            String view = ImageRowMaps.placeViewJson(ImageRowMaps.placeBox(overview));
            if (view != null) request.setAttribute("rowMapsView", view);
        }
    }

    /*
    BrowseAction called with browseForm in session:
      browse.do, navigateHierarchy, getComparison, oneView, mapComparison, description.do,
    in request:
      imagePickImageGetter, descriptionEdit,
    */

    public ActionForward execute(ActionMapping mapping, ActionForm form,
        HttpServletRequest request, HttpServletResponse response)
        throws IOException, ServletException {

        boolean logTimes = AntwebProps.isDevMode() && false;
        if (logTimes) A.log("execute() sort:" + request.getParameter("sortBy") + " " + request.getParameter("sortOrder"));

        String message = null;
        Date startTime = new Date();

        AntwebMgr.isPopulated(); // will force populate 

        if (logTimes) A.log("execute() after AntwebMgr.populate()");

        //if (!AntwebProps.isDevOrStageMode())
        //AntwebSystem.cpuCheck();

        // 1st check without connection.
        if (HttpUtil.tooBusyForBots(request)) { return HttpUtil.sendMessage(request, mapping, "Too busy for bots."); }


        ActionForward a = Check.init(Check.TAXON, request, mapping); if (a != null) return a;
        ActionForward d = Check.valid(request, mapping); if (d != null) return d;

        Check.adminTest(request, mapping);

        if (ProjectMgr.hasMoved(request, response)) return null;

        if (logTimes) A.log("execute() 1");

        HttpSession session = request.getSession();
        Login accessLogin = LoginMgr.getAccessLogin(request);

        BrowseForm browseForm = (BrowseForm) form;
        String rank = browseForm.getRank();
        //boolean local = browseForm.getLocal(); // unnecessary now because non-global is the default.
        boolean global = browseForm.getGlobal();

        if (logTimes) A.log("execute() 1.1");

        // When and why would we want to do this?
        // Not for: http://localhost/antweb/description.do?subfamily=formicinae&genus=camponotus
        String queryString = request.getQueryString();

        if (logTimes) A.log("execute() 1.2 queryString:" + queryString);

        if (queryString == null) {
          request.setAttribute("message", "Invalid: no query string");
          return mapping.findForward("message");
        }
        //if (!queryString.contains("?")) queryString = "?" + queryString;
        boolean isPost = HttpUtil.isPost(request);

        if (rank == null || "".equals(rank)) rank = inferredRank(queryString);

        if (Rank.SUBGENUS.equals(rank)) rank = Rank.GENUS;

        if (logTimes) A.log("execute() 2 rank:" + rank);

        String family = browseForm.getFamily();
        String subfamily = browseForm.getSubfamily();
        String genus = browseForm.getGenus();
        //String subgenus = browseForm.getSubgenus();
        String species = browseForm.getSpecies();
        // "species=invicta x richteri", as the page writes a hybrid's name, opens it too (stored invicta_x_richteri, D-700)
        String hybrid = org.calacademy.antweb.util.HybridName.epithet(species);
        if (hybrid != null) species = hybrid;
        String subspecies = browseForm.getSubspecies();
        String[] chosen = browseForm.getChosen();
        String authorDate = browseForm.getAuthorDate();

        String name = browseForm.getName();
        if (name != null) {
          if (Rank.FAMILY.equals(rank)) family = name;
          if (Rank.SUBFAMILY.equals(rank)) subfamily = name;
          if (Rank.GENUS.equals(rank)) genus = name;
          if (Rank.SPECIES.equals(rank)) {
            if (name.contains(" ")) {
              rank = Rank.SUBSPECIES;
              species = name.substring(0, name.indexOf(" "));
              subspecies = name.substring(name.indexOf(" ") + 1);
            } else {
              species = name;
            }
          }
        }

        Overview overview = null;
        try {
            overview = OverviewMgr.getAndSetOverview(request);
        } catch (AntwebException e) {
            return OverviewMgr.returnMessage(request, mapping, e);
        }

        String title = overview.getTitle(); 
        //A.log("execute() title:" + title + " overview:" + overview);

        if (logTimes) A.log("execute() 3");

        // This block of code will handle a request that comes in with a taxonName parameter 
        // by building up and redirecting to a new request.
        boolean hasQueryString = queryString != null;
        if (browseForm.getTaxonName() != null && !"".equals(browseForm.getTaxonName()) || browseForm.getAntcatId() != 0) {
          //session.setAttribute("statusSet", StatusSet.ALL);
          A.log("execute() redirect taxonName:" + browseForm.getTaxonName() + " antcatId:" + browseForm.getAntcatId());
          return taxonNameRedirect(browseForm, mapping, request, response);
        } else if (hasQueryString && queryString.contains("antcatId=")) {
            request.setAttribute("message", "Enter an AntCat ID in the url.");
            return mapping.findForward("message");
        } else if (hasQueryString && queryString.contains("taxonName=")) {
            request.setAttribute("message", "Enter a taxon name in the url.");
            return mapping.findForward("message");
        }
                
        if (family == null && subfamily == null && genus == null && species == null) {
            return NotFound.forward(request, mapping, NotFound.taxon(null), null);   // the not-found page (2026-12-21)
        }
        			
        // Some requests have "&;" in the queryString.  EOL data feed?
        String correctedUrl = HttpUtil.redirectCorrectedUrl(request, response);      // Can't.  Response committed.  Diagnostic.
        if (correctedUrl != null) {
          message = "Error found with URL.  Try this link <a href=\"" + Html.escAttr(correctedUrl) + "\">here</a>.";
          request.setAttribute("message", message);
          return mapping.findForward("message");
        }

        if (logTimes) A.log("execute() 4");

        if("specimen".equals(rank)) {
           message = "Invalid request.";
           if (browseForm.getCode() != null) {
              String link =  AntwebProps.getDomainApp() + "/specimen.do?code=" + Html.url(browseForm.getCode());
              message += "  Try:<a href='" + Html.escAttr(link) + "'>" + Html.esc(link) + "</a>";
           } else {
              message += "  Description.do requests are for taxa, not specimens.";
           }
           request.setAttribute("message", message);
           return mapping.findForward("message");
        }
     
        if (Taxon.getTaxonOfRank(rank) == null) {
             message = "Bad rank:" + Html.esc(rank);
             s_log.info("execute() " + message + " " + AntwebUtil.getRequestInfo(request));  // request details in the log only (F12)
             request.setAttribute("message", message);
             return mapping.findForward("message");
        }
  
        String cacheType = "";            
        // This class (BrowseAction) handles description.do, browse.do, images.do, getComparison, oneView, mapComparison, imagePickImageGetter struts actions.
        String requestUrl = HttpUtil.getRequestURL(request);
        if (requestUrl.contains("description.do")) cacheType = "description";
        if (requestUrl.contains("browse.do")) cacheType = "browse";
        if (requestUrl.contains("images.do")) cacheType = "images";
        if (requestUrl.contains("mapComparison.do")) cacheType = "mapComparison";                     
        if (requestUrl.contains("getComparison.do")) cacheType = "getComparison";
        if (requestUrl.contains("oneView.do")) cacheType = "oneView";
        boolean isGenCache = false;  // parameter has been passed in with url indicating that this request response will be cached.
        boolean isCachable = false;  // One of the struts action types that may be cached (browse.do and description.do)
        if ("true".equals(browseForm.getGenCache())) isGenCache = true;                
        if ("browse".equals(cacheType) || "images".equals(cacheType)) {
           isCachable = true;
        } else if ("description".equals(cacheType)) {   // Nov 13, 2013
           isCachable = false;
        }
        // getComparison.do (Overview of all species) and mapComparison.do (Maps by species) are open to every visitor
        // since 2026-12-22 (Brian Fisher, 21 Dec 2026: a login only where a tool is costly): a visitor without a login
        // gets the first taxa and a line that says so (util.VisitorLimits, below), a few such pages at a time.
        // The old overview is the Images tab now (D-739, 29 Dec 2026): old links and bookmarks land there. The ticked
        // names are read from the request: the form is kept in the session and may still hold an earlier choice.
        if ("getComparison".equals(cacheType) && TaxonPages.oldOverviewGoesToImagesTab(request.getParameter("shot"), request.getParameterValues("chosen"))) {
            HttpUtil.sendRedirect(AntwebProps.getDomainApp() + "/" + TaxonPages.imagesTabOfOldOverview(HttpUtil.getQueryStringNoQuestionMark(request)), request, response);
            return null;
        }
        boolean comparison = "mapComparison".equals(cacheType) || "getComparison".equals(cacheType);

        boolean getChildImages = false;
        boolean getChildMaps = false;
        String theParameter = mapping.getParameter(); 
          //s_log.warn("execute() theParameter:" + theParameter);
        if (theParameter != null) {
          if (theParameter.contains("getChildImages")) getChildImages = true;
          if (theParameter.contains("getChildMaps")) getChildMaps = true;
        }
		//if (AntwebProps.isDevMode() || logTimes) { 
		if ("browse".equals(cacheType)) {
		  getChildImages = true; // We need this.
		  getChildMaps = false; 
		  /* Was false. July 23rd. Was commented: // Don't need this. So we know to display a map link or not.
		     But we do want a map link here:
              http://localhost/antweb/browse.do?genus=anonychomyrma&species=dimorpha&rank=species&project=allantwebants	
             Will leave the code here unchanged but change the logic in the jsp to display the map link.	  
		  */
		}
		if ("mapComparison".equals(cacheType)) {
		  getChildImages = true;
		  getChildMaps = true;
		}

        //A.log("execute() cacheType:" + cacheType + " getChildImages:" + getChildImages + " getChildMaps:" + getChildMaps + " overview:" + overview);

        Taxon taxon = null;

        Connection connection = null;
        String dbMethodName = DBUtil.getDbMethodName("BrowseAction.execute()");
        ConcurrencyLimiter comparisonLimiter = null;
        boolean loggedIn = LoginMgr.getAccessLogin(request) != null;

        try {
        
          if ("mapComparison".equals(cacheType) && !loggedIn) {
            if (s_mapComparisonLimiter.tryAcquire()) {
              comparisonLimiter = s_mapComparisonLimiter;
            } else {
              message = "Simultaneous map comparison limit exceeded.  Please try again later, or log in for unrestricted access.";  // message to bots
              request.setAttribute("message", message);
              //s_log.warn("execute() message:" + message);
              return mapping.findForward("message");
            }
          }
          if ("getComparison".equals(cacheType) && !loggedIn) {
            if (s_getComparisonLimiter.tryAcquire()) {
              comparisonLimiter = s_getComparisonLimiter;
            } else {
              message = "Simultaneous get comparison limit exceeded.  Please try again later, or log in for unrestricted access.";  // message to bots
              request.setAttribute("message", message);
              //s_log.warn("execute() message:" + message);
              return mapping.findForward("message");
            }
          }        
        
		  DataSource dataSource = getDataSource(request, "conPool");
          //s_log.info("execute() uniqueNumber:" + uniqueNumber + " request:" + HttpUtil.getTarget(request));

		  String target = HttpUtil.getTarget(request);
		  // Overdue resource check outs here may be isolated by utilizing two connections.
          // From: docker-compose exec antweb bash
          // ls /data/antweb/web/log/unclosedConnections/
		  connection = DBUtil.getConnection(dataSource, dbMethodName, target);

		  if (connection == null) {
		      message = "execute() Null connection !!!" + Html.esc(AntwebUtil.getRequestInfo(request));
              s_log.error(message);
		      throw new AntwebException(message);
          }

          SessionRequestFilter.processRequest(request, connection);

		  // 2nd check with connection.
          if (HttpUtil.tooBusyForBots(connection, request)) { return HttpUtil.sendMessage(request, mapping, "Too busy for bots."); }

		  TaxonDb taxonDb = new TaxonDb(connection);

          // To be removed when threat of lost geolocale_taxa has passed.
          //(new GeolocaleTaxonDb(connection)).hasCalMorphos(); 

		  if (logTimes) A.log("execute() 5 time:" +  AntwebUtil.millisSince(startTime));

		  /* --- Here is where we fetch the Taxon or Homonym --- */

		  if (!"homonym".equals(browseForm.getStatus()) && browseForm.getAuthorDate() == null) {
			if (taxon == null) {
              if (logTimes) A.log("execute  () family:" + family + " subfamily:" + subfamily + " genus:" + genus + " species:" + species + " subspecies:" + subspecies + " rank:" + rank);

              //Add this check to field guide too..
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
                  //s_log.info("execute() " + checkMessage + " requestInfo:" + AntwebUtil.getRequestInfo(request));
              } else {

                  taxon = taxonDb.getFullTaxon(family, subfamily, genus, species, subspecies, rank);

              }
              //if (logTimes) A.log("execute() taxon.getSource:" + taxon.getSource() + " desc:" + taxon.getDescription().size());
			}
		  }
		  if (taxon == null) {
			// Perhaps it is a Homonym...
			taxon = new HomonymDb(connection).getFullHomonym(family, subfamily, genus, species, subspecies, authorDate);
            //A.log("execute() homonym:" + taxon);
			/* See the homonyms of /description.do?subfamily=formicinae&genus=camponotus
			They are actually of rank: subgenus
			*/
		  }              
		  //if (taxon != null) A.log("execute() authorDate:" + browseForm.getAuthorDate() + " class:" + taxon.getClass());

		  if (taxon == null) {
			  // the not-found page: title, plain sentence, links (2026-12-21)
			  String typedTaxon = NotFound.taxonTyped(request.getParameter("subfamily"), request.getParameter("genus"), request.getParameter("species"), request.getParameter("subspecies"), request.getParameter("name"));
			  if (NotFound.openTodaysName(typedTaxon, connection, request, response)) return null;   // an old spelling opens today's page (D-675)
			  // One sentence (2026-12-22): the name, AntCat's search for an old name, the close names.
			  message = NotFound.withSuggestions(NotFound.taxon(typedTaxon, connection), typedTaxon);
			  return NotFound.forward(request, mapping, message, typedTaxon);
		  }

          if (!Status.VALID.equals(taxon.getStatus()) && Project.WORLDANTS.equals(overview.getName())) {
            // Should we only change this if in worldants?
              Overview allantwebants = ProjectMgr.getProject(Project.ALLANTWEBANTS);
              OverviewMgr.setOverview(request, allantwebants);
              overview = allantwebants;
          }
          //A.log("execute() 2 desc:" + taxon.getDescription().size());

		  taxon.initTaxonSet(connection, overview);

          // This is only used to specify homonym.
          String statusStr = browseForm.getStatus();
          String statusSetStr = StatusSet.getStatusSet(browseForm.getStatusSet(), request, overview);
          String statusSetSize = StatusSet.getStatusSetSize(request);
          
          taxon.setStatusSetStr(statusSetStr);
          taxon.setStatusSetSize(statusSetSize);
	      //A.log("execute() statusStr:" + statusStr + " statusSetStr:" + statusSetStr + " statusSetSize:" + statusSetSize);

          if (logTimes) A.log("execute() family:" + family + " subfamily:" + subfamily + " genus:" + genus
            + " species:" + species + " subspecies:" + subspecies + " rank:" + rank + " overview:" + overview
            + " statusStr:" + statusStr + " statusSetStr:" + statusSetStr + " resetProject:" + browseForm.getResetProject()
            + " taxon.status:" + taxon.getStatus());

		  if (taxon.getTaxonSet() == null) {
              // if (!ProjectDb.projectHasTaxon(projectName, taxon, connection)) {
			  message = "Taxon:" + Html.esc(taxon.getTaxonName()) + " not found for overview:" + Html.esc(overview);
			  request.setAttribute("message", message);
			  return mapping.findForward("message");
		  }

		  // Brian Fisher, 2026-10-29 (PlaceTaxonNotes): a genus page names its specimens identified only to genus ("Not
		  // identified to species: Lividopone (indet), 45 specimens (4 imaged)"), and a genus or species page opened for a
		  // place that has no record of it says so ("Lividopone is not recorded from Afrotropical."). Read here, shown by
		  // web/common/genusIndetLine.jsp and web/common/notRecorded.jsp. A failure costs the note, never the page.
		  if (("description".equals(cacheType) || "browse".equals(cacheType) || "images".equals(cacheType)) && !(taxon instanceof Homonym)) {
		    String targetDo = cacheType + ".do";
		    try {
		      String notice = PlaceTaxonNotes.notRecorded(connection, taxon, overview, taxon.getTaxonSet().exists(), targetDo);
		      if (notice != null) request.setAttribute(PlaceTaxonNotes.NOT_RECORDED, notice);
		      // 2026-10-30: in a place that selects specimens, the line names every specimen collected there under a name not
		      // on the species list ("Specimens collected here not on the species list: 3 (names: ...)"), the indet name being
		      // one of them; elsewhere (all of AntWeb) the indet line as before. 2026-11-02 (views): names not in the list of
		      // the current view, shown in Valid and Curated (in All specimen names those names are on the list itself).
		      String placeCriteria = PlaceTaxonNotes.placeSpecimenCriteria(overview);
		      boolean placeSelectsSpecimens = placeCriteria != null && !placeCriteria.isEmpty();
		      if (Rank.GENUS.equals(taxon.getRank()) && placeSelectsSpecimens) {
		        PlaceTaxonNotes.OtherNames.Genus g = ListView.hasViews(overview)
		            ? ListView.genusOtherNames(connection, overview, statusSetStr, taxon.getSubfamily(), taxon.getGenus()) : null;
		        String search = HttpUtil.isBot(request) ? null : PlaceTaxonNotes.placeSearchUrl(overview);
		        String line = g == null ? null : PlaceTaxonNotes.otherNamesLineHtml(g,
		            search == null ? null : search + "&" + PlaceTaxonNotes.searchParams(g, false), targetDo, overview);
		        if (line != null) request.setAttribute(PlaceTaxonNotes.INDET_LINE, line);
		      } else if (Rank.GENUS.equals(taxon.getRank())) {
		        int[] nm = PlaceTaxonNotes.countIndet(connection, taxon.getTaxonName(), overview);
		        if (nm != null) {
		          String line = PlaceTaxonNotes.indetLineHtml(taxon.getPrettyName(), nm[0], nm[1],
		              PlaceTaxonNotes.indetUrl(targetDo, taxon.getSubfamily(), taxon.getGenus(), overview));
		          if (line != null) request.setAttribute(PlaceTaxonNotes.INDET_LINE, line);
		        }
		      }
		    } catch (SQLException e) {
		      s_log.warn("execute() place notes taxon:" + taxon.getTaxonName() + " overview:" + overview + " e:" + e);
		    }
		  }

		  String facet = HttpUtil.getFacet(request);
		  taxon.setChangeViewOptions(connection, overview, facet);
						
		  //A.log("execute() saveDescriptionEdit accessGroup:" + accessGroup + " taxon:" + taxon); 
		  boolean success = saveDescriptionEdit(browseForm, taxon, accessLogin, request, connection);   
		  if (!success) return mapping.findForward("message");
		  prepareDescriptionEdit(taxon, accessLogin, request, connection);

		  if (accessLogin != null) getDescEditHistory(taxon, connection, request);

		  taxon.setBrowserParams(queryString);
		  //A.log("execute() setBrowserParams:" + queryString);
		  //taxon.setSimilar(projectName);

		  if (logTimes) A.log("execute() setImages() before");

		  String caste = Caste.DEFAULT; //ALL;
		  if ("images".equals(cacheType)) {
		    caste = Caste.getCaste(browseForm.getCaste(), request);
            //A.log("execute() caste:" + caste);
  		    //taxon.setImages(overview, caste);
          } else {
  		    //taxon.setImages(null, caste); // Do not use overview to select images on the overview page. Do for images.do.
  		    // Otherwise, no image here: http://localhost/antweb/description.do?genus=aphaenogaster&species=fulva&rank=species&countryName=Madagascar
          }

          String subgenus = browseForm.getSubgenus();
          //A.log("execute() subgenus:" + subgenus);

  		  taxon.setImages(connection, overview, caste);

		  // A species' Overview always shows the name's picture (2026-12-21): when the page's place has no imaged
		  // specimen of the name, the default one of all of AntWeb (the picked specimen, else the one AntWeb suggests).
		  if ("description".equals(cacheType) && taxon.isSpeciesOrSubspecies() && !(taxon instanceof Homonym)
		      && TaxonPages.overviewShots(taxon.getImages()).isEmpty() && !Project.ALLANTWEBANTS.equals(overview.getName())) {
		    Overview allAntweb = ProjectMgr.getProject(Project.ALLANTWEBANTS);
		    if (allAntweb != null) taxon.setImages(connection, allAntweb, Caste.DEFAULT);
		  }

		  // Whose pictures a genus, subfamily or family page shows (2026-12-25): the species and the specimen.
		  if ("description".equals(cacheType) && !taxon.isSpeciesOrSubspecies() && !(taxon instanceof Homonym)) {
		    try {
		      request.setAttribute("overviewSpecimen", TaxonPages.shownSpecimenHtml(connection, taxon.getImages()));
		    } catch (SQLException e) {
		      s_log.warn("execute() overviewSpecimen taxon:" + taxon.getTaxonName() + " e:" + e);
		    }
		  }

		  // 2026-10-27 (Brian Fisher): the species page says which castes are imaged (specimens from anywhere,
		  // label images do not count), each linked to the images page of that caste. docs/numbers.md row 120.
		  if ("description".equals(cacheType) && taxon.isSpeciesOrSubspecies() && !(taxon instanceof Homonym)) {
		    try {
		      request.setAttribute("imagedCastes", ImagedCastes.toHtml(ImagedCastes.count(connection, taxon.getTaxonName()),
		          AntwebProps.getDomainApp() + "/images.do?" + taxon.getBrowserParams()));
		    } catch (SQLException e) {
		      s_log.warn("execute() imagedCastes taxon:" + taxon.getTaxonName() + " e:" + e);
		    }
		  }

		  if (logTimes) A.log("execute() statusSetStr:" + statusSetStr);

		  //A.log("execute() cacheType:" + cacheType + " childImages:" + getChildImages + " childMaps:" + getChildMaps);

		  if (!"description".equals(cacheType)) {
			//StatusSet statusSet = new StatusSet(StatusSet.ALL); //statusSetStr); // Sep 2017
			StatusSet statusSet = StatusSet.listStatusSet(statusSetStr, overview.getName());
			// Brian Fisher, 2026-10-30: the status choice filters the rows of a list (species of a genus, genera of a
			// subfamily). A species or subspecies page lists the specimens of one name: the choice does not apply there
			// (with "valid" a morphospecies page listed no specimens at all), every counted status is listed, and the
			// page shows no selector (statusesDisplay.jsp). The AntCat list and Fossil Ants keep their own sets.
			if (taxon.isSpeciesOrSubspecies() && !StatusSet.hasOwnStatusSets(overview.getName())) statusSet = new StatusSet(StatusSet.ALL);

			/*  
                Investigation Sep 20 2018. Bug. If one goes to a worldants page and then searches
                on a non-valid page, no specimens or images will show up. From this page:
                https://www.antweb.org/browse.do?genus=rhopalothrix&species=jtl014&rank=species
                go to worldants, back and refresh would have emptied list. Fixed.		
			
			    Investigation Aug 20 2018. The above line was in place causing the status selector
				to not work. Not sure what "statusSet=vald browse bug" might result. By using the
				statusSetStr above we have the selector working correctly on this page:
   	  	        http://localhost/antweb/browse.do?subfamily=dolichoderinae&rank=subfamily&bioregionName=Neotropical		
			*/
              
			// 2026-10-27 (Brian Fisher): images help identification wherever the specimen came from. The images page of
			// a species reached with a place shows every imaged specimen of the name, the place's first and marked;
			// placeOnly=true narrows it to the place's specimens. Specimen counts (browse.do) stay per place.
			boolean imagesFromAnywhere = "images".equals(cacheType) && taxon.isSpeciesOrSubspecies() && ImagesAnywhere.hasPlaceSpecimens(overview);
			boolean placeOnly = "true".equals(request.getParameter(ImagesAnywhere.PLACE_ONLY));
			if (imagesFromAnywhere) global = !placeOnly;

			// A visitor's maps are read after the cut, for the taxa shown only (VisitorLimits).
			boolean mapsAfterCut = comparison && getChildMaps && VisitorLimits.capFor(accessLogin != null) > 0;
			taxon.setChildren(connection, overview, statusSet, getChildImages, getChildMaps && !mapsAfterCut, caste, global, subgenus);
			// The fourth image of a row (fourth=map or specimen, Shot "All"): the maps of the page from one query.
			if ("images".equals(cacheType) && !(taxon instanceof Homonym)) setRowMaps(request, connection, taxon, overview);
			// 2026-11-02: the Fossil button only when the children of the list have fossil names here (one EXISTS query)
			if (!global && !taxon.isSpeciesOrSubspecies()) {
			  ListView.setHasFossil(request, connection, overview, Rank.getNextRank(taxon.getRank()),
			      isRank(taxon, Rank.FAMILY) ? null : taxon.getSubfamily(), isRank(taxon, Rank.GENUS) ? taxon.getGenus() : null);
			}
			// 2026-11-02 (views): the genus rows of a subfamily in a place, as on the genus list: Species, Not curated and
			// species imaged in the view, and the rows the view shows (ListView.GenusRows; the header counts the rows shown).
			if (isRank(taxon, Rank.SUBFAMILY) && !global && ListView.hasViews(overview) && org.calacademy.antweb.home.GenusOnly.typeAndKey(overview) != null) {
			  try {
			    ListView.GenusRows genusRows = ListView.loadGenusRows(connection, overview, statusSetStr, taxon.getSubfamily());
			    taxon.setChildren(genusRows.filter(taxon.getChildren()));
			    // All specimen names of every place, museum and project: no placeholder row among the genera (27 Dec 2026, D-725, D-728)
			    if (ListView.countsWhatIsHeld(overview, statusSetStr)) taxon.setChildren(org.calacademy.antweb.home.PlaceNameGroups.withoutPlaceholders(taxon.getChildren()));
			    request.setAttribute(PlaceTaxonNotes.GENUS_ROWS, genusRows);
			  } catch (SQLException | RuntimeException e) {
			    s_log.warn("execute() genus rows taxon:" + taxon.getTaxonName() + " overview:" + overview + " e:" + e);
			  }
			}

			// 2026-11-03 (B77): the subfamily rows of the family in a place: their Genera are the genus rows of their browse
			// pages in the view (ListView.SubfamilyRows), as on the place's subfamily list.
			if (isRank(taxon, Rank.FAMILY) && !global && ListView.hasViews(overview) && org.calacademy.antweb.home.GenusOnly.typeAndKey(overview) != null) {
			  try {
			    request.setAttribute(PlaceTaxonNotes.SUBFAMILY_ROWS, ListView.loadSubfamilyRows(connection, overview, statusSetStr));
			  } catch (SQLException | RuntimeException e) {
			    s_log.warn("execute() subfamily rows taxon:" + taxon.getTaxonName() + " overview:" + overview + " e:" + e);
			  }
			}

			// 2026-11-02: a genus in a place in the view Not curated (reached from the genus row's Not curated number): the
			// header gives the stored breakdown ("3,392 specimens not curated: 298 morphospecies (2,820 specimens), 572
			// identified only to genus"); the rows added from specimens collected here show their specimens (one genus read).
			if (isRank(taxon, Rank.GENUS) && !global && StatusSet.LIST_NOT_CURATED.equals(statusSetStr)) {
			  org.calacademy.antweb.home.PlaceGenusCurationDb.Row ncRow = org.calacademy.antweb.home.PlaceGenusCurationDb.read(connection, overview,
			      taxon.getSubfamily(), taxon.getGenus());
			  // 2026-12-23 (Brian Fisher, 15:10): unidentifiable and unrecognized names said apart from "identified only to
			  // genus" (PlaceNameGroups.notCuratedHeader: the stored parts, grouped for the page)
			  if (ncRow != null) request.setAttribute(PlaceTaxonNotes.NOT_CURATED_HEADER,
			      org.calacademy.antweb.home.PlaceNameGroups.notCuratedHeader(connection, overview, ncRow));
			}
			// The rows added from specimens collected here (not on the list) say how many were collected here, linked to them:
			// in the view Not curated, and (2026-11-03: they showed a dash) in Curated and All specimen names on country and
			// adm1 pages, the places whose lists take those names from specimens (ListView.addsSpecimenNames). One genus read.
			if (isRank(taxon, Rank.GENUS) && !global && (StatusSet.LIST_NOT_CURATED.equals(statusSetStr) || ListView.addsSpecimenNames(overview))) {
			  try {
			    ListView.PlaceSpecimens genusSpecimens = ListView.loadPlaceSpecimens(connection, overview, taxon.getSubfamily(), taxon.getGenus());
			    if (genusSpecimens != null) request.setAttribute(PlaceTaxonNotes.PLACE_SPECIMENS, genusSpecimens);
			  } catch (SQLException | RuntimeException e) {
			    s_log.warn("execute() place specimens taxon:" + taxon.getTaxonName() + " overview:" + overview + " e:" + e);
			  }
			}

			if (imagesFromAnywhere) {
			  request.setAttribute("imagesPlaceOnly", placeOnly);
			  request.setAttribute("imagesFromPhrase", ImagesAnywhere.fromPhrase(overview));
			  if (!placeOnly) request.setAttribute("imagesPlaceCodes", taxon.getPlaceCodes());
			}

			if (comparison) {
			  taxon.setChildren(VisitorLimits.limit(taxon.getChildren(), accessLogin != null, VisitorLimits.TAXON,
			      Rank.getPluralRank(Rank.getNextRank(taxon.getRank())),
			      "mapComparison".equals(cacheType) ? VisitorLimits.MAPS : VisitorLimits.OVERVIEW, request::setAttribute));
			  if (mapsAfterCut && overview instanceof LocalityOverview && taxon.getChildren() != null) {
			    for (Taxon child : taxon.getChildren()) child.setMap(new Map(child, (LocalityOverview) overview, connection));
			  }
			}

            if (logTimes) A.log("execute() childrenSize:" + taxon.getChildren().size());

			//taxon.setChildren(projectObj, statusSet, getChildImages, getChildMaps);                    
		  }
		  //if (logTimes) s_log.warn("execute() *** taxon:" + taxon + " class:" + taxon.getClass() + " getChildImages:" + getChildImages);   

		  if (logTimes) A.log("execute() after setChildren time:" +  AntwebUtil.millisSince(startTime) + " cachetype:" + cacheType + " getChildImages:" + getChildImages);

/*
A page like this has no map, so shouldn't be calculated.
  https://www.antweb.org/browse.do?subfamily=ponerinae&rank=subfamily&adm1Name=Atakora&countryName=Benin

We are showin the full map of ponerinae for every adm1.
  https://www.antweb.org/browse.do?subfamily=ponerinae&rank=subfamily&adm1Name=Atakora&countryName=Benin
  We should probably generate a single ponerinae map and store it in taxon_props table.
  No. See Map:493. We do seem to use it.
  
*/

		  Map map = null;
		  if ("description".equals(cacheType) || "images".equals(cacheType)) { // || "browse".equals(cacheType)) { // || "images".equals(cacheType)) { // Wait, don't need on images page!? ) {
		    if (overview instanceof LocalityOverview) {
			 
		/*
			  if ("ponerinae".equals(taxon.getTaxonName())) {
			     s_log.warn("execute() INVESTIGATE too much, too long? taxon:" + taxon + " overview:" + overview);
			  }
*/
              LocalityOverview localityOverview = (LocalityOverview) overview;
              //A.log("execute() getMap(" + taxon + ", " + localityOverview + ")");
              map = MapMgr.getMap(taxon, localityOverview, connection);
			}// else if (overview instanceof Geolocale) {
            //  Project project = GeolocaleMgr.getProject((Geolocale)overview);
            //  map = new Map(taxon, project, connection);
            //  A.log("execute() 2 cacheType:" + cacheType + " overview:" + overview + " map:" + map);
            //}
		  } if ("mapComparison".equals(cacheType)) {
		    if (overview instanceof LocalityOverview) {
			  taxon.setMap(new Map(taxon, (LocalityOverview) overview, connection, 1));
            }
		  } else {
			  // was: taxon.setMap(new Map(taxon, (LocalityOverview) overview, connection, 1));
			  // taxon.setMap(new Map(taxon, connection));
			  // This could perform quickly, without fetching the rows.  Just so we know if we need a map link.
			  //taxon.setHasMap(taxon, projectName, connection)              
		  }

          //A.log("execute() map:" + map + " cacheType:" + cacheType);
		  
		  if (map != null) taxon.setMap(map);

		  // The Map tab of the taxon's tab row (common/taxonTabs.jsp, 2026-12-21): the same answer on every page of the
		  // taxon. The pages that draw the map know it; the others read one row. The family's tab leads to the maps of
		  // its subfamilies.
		  boolean taxonHasMap = TaxonPages.isMapTooLarge(taxon.getRank());
		  if (!taxonHasMap && !(taxon instanceof Homonym)) {
		    Map knownMap = map != null ? map : taxon.getMap();   // mapComparison.do read one point above
		    if (knownMap != null) {
		      taxonHasMap = knownMap.hasPoints();
		    } else if (overview instanceof LocalityOverview) {
		      try {
		        taxonHasMap = Map.hasGeoreferenced(taxon, (LocalityOverview) overview, connection);
		      } catch (SQLException e) {
		        s_log.warn("execute() hasGeoreferenced taxon:" + taxon.getTaxonName() + " overview:" + overview + " e:" + e);
		      }
		    }
		  }
		  request.setAttribute(TaxonPages.HAS_MAP, taxonHasMap);

		  if (logTimes) A.log("execute() after setMap time:" +  AntwebUtil.millisSince(startTime));

/*
		  // This code will potentially record the cached page.
		  //A.log("execute() finishing taxon:" + taxon.getTaxonName() + " isGenCache:" + isGenCache + " isCachable:" + isCachable + " isGetCache:" + isGetCache);
		  if (!isGenCache && isCachable && !isGetCache) {
			// if &genCache=true then just return results to the calling code that will write to the system.  Do not cache or record.  Done in the AntwebCacheMgr.finish()
			  int busy = DBUtil.getNumBusyConnections(dataSource);
			  AntwebCacheMgr.finish(request, connection, busy, startTime, cacheType, overview, taxon.getTaxonName());
		  }
*/


            if (taxon == null) {
                // the not-found page (2026-12-21; it said "for overview:<key>" on the bare message page)
                String typedTaxon = NotFound.taxonTyped(request.getParameter("subfamily"), request.getParameter("genus"), request.getParameter("species"), request.getParameter("subspecies"), request.getParameter("name"));
                if (NotFound.openTodaysName(typedTaxon, connection, request, response)) return null;   // an old spelling opens today's page (D-675)
                message = NotFound.withSuggestions(NotFound.taxon(typedTaxon, connection), typedTaxon);
                if (UploadAction.isInUploadProcess()) {
                    // An upload is currently in process.  Request that this process be re-attempted shortly.
                    message += "  A curator is currently in the process of an Upload.  Please try again shortly.";
                    s_log.info("execute() " + message);
                } else {
                    s_log.info("execute() " + message + "  No upload in process.");
                }
                LogMgr.appendLog("noExists.txt", new Date() + " - " + AntwebUtil.getRequestInfo(request));

                if (logTimes) A.log("execute() return no taxon found time:" +  AntwebUtil.millisSince(startTime));

                return NotFound.forward(request, mapping, message, typedTaxon);
            }

            if ("oneView".equals(cacheType)) chosen = (String[]) session.getAttribute("chosen");
            //A.log("execute() scope:" + mapping.getScope() + " showTaxon:" + taxon + " chosen:" + chosen + " cacheType:" + cacheType);
            if (chosen != null) {
                taxon.filterChildren(chosen);
            }

            // A.log("execute() scope:" + mapping.getScope() + " rank:" + taxon.getRank());
            // if ("request".equals(mapping.getScope())) {

            request.getSession().setAttribute("taxon", taxon);

            request.setAttribute("taxon", taxon);
            request.setAttribute("showTaxon", taxon);

            //session.setAttribute("taxon", taxon);

            // Not kept in the visit since 2026-12-25: showTaxon and mykids (no page read them).

            //A.log("execute() taxon:" + taxon + " taxonImages:" + taxon.getImages() );
            //OpenGraphMgr.setOGTitle(Taxon.getPrettyTaxonName(taxon.getTaxonName()));
            request.setAttribute("ogTitle", Taxon.getPrettyTaxonName(taxon.getTaxonName()));
            if (taxon.getImages() != null) {
                SpecimenImage headShot = taxon.getImages().get("h");
                if (headShot != null) {
                    String ogImage = headShot.getMedres();
                    //A.log("execute() ogImg:" + ogImg);
                    //OpenGraphMgr.setOGImage(ogImg);
                    request.setAttribute("ogImage", ogImage);
                } else s_log.debug("No Open Graph Image set. No headshot");

                if (AntwebDebug.isDebugTaxon(taxon.getTaxonName())) s_log.debug("has d image:" + taxon.getImages().get("d"));

            }

            String execTime = HttpUtil.finish(request, startTime);
            taxon.setExecTime(execTime);

            // Set a transactional control token to prevent double posting
            // This was removed because Tokens in forms where messing with luke's new functionality.
            // saveToken(request);

            if (taxon instanceof Homonym) {
                if (logTimes) A.log("execute() return homonym time:" +  AntwebUtil.millisSince(startTime));

                return mapping.findForward("homonym");
            }

            if (rank.equals("specimen")) {
                if (logTimes) A.log("execute() return specimen time:" +  AntwebUtil.millisSince(startTime));

                return mapping.findForward("specimen");
            // only the old one-view page (getComparison.do?shot=, oneView.do) has that forward: images.do?shot=h was a
            // blank page (29 Dec 2026)
            } else if (request.getParameter("shot") != null && mapping.findForward("oneView") != null) {
                if (logTimes) A.log("execute() return oneView time:" +  AntwebUtil.millisSince(startTime));

                return mapping.findForward("oneView");
            } else {
                if (logTimes) A.log("execute() return success time:" +  AntwebUtil.millisSince(startTime));

                return mapping.findForward("success");
            }

        } catch (MissingResourceException e) {
			// This was around the new Map() command above, but we seemed to be not closing the db connection.
			message = "e:" + Html.esc(e) + " MissingResource overview:"+ Html.esc(overview.getName());
        } catch (SQLException e) {
            message = "Exception caught on request.";
            boolean beBriefInDevMode = true;
            if (!HttpUtil.isBot(request) || AntwebProps.isDevMode()) {
                s_log.error("execute() message:" + message + " e:" + e + " requestInfo:" + HttpUtil.getShortRequestInfo(request));
            }
        } catch (TaxonNotFoundException e) {
            // The not-found page (2026-12-21): the page showed the lookup's own line ("Taxon not found for
            // family:null subfamily:null genus:zzqxnonsense ..."), which goes to the log only.
            message = e.getMessage();
            String logMessage = message + " " + HttpUtil.getTarget(request) + " referrer:" + HttpUtil.getReferrerUrl(request);
            A.log("execute() message:" + logMessage);
            LogMgr.appendWebLog("taxonNotFound.txt", logMessage, true);
            String typedTaxon = NotFound.taxonTyped(request.getParameter("subfamily"), request.getParameter("genus"), request.getParameter("species"), request.getParameter("subspecies"), request.getParameter("name"));
            if (NotFound.openTodaysName(typedTaxon, connection, request, response)) return null;   // an old spelling opens today's page (D-675)
            return NotFound.forward(request, mapping, NotFound.withSuggestions(NotFound.taxon(typedTaxon, connection), typedTaxon), typedTaxon);
        } catch (AntwebException e) {
            message = "e:" + Html.esc(e);
        } finally {
//		  ResourceTracker.remove(dbMethodName + " " + target);

            if (comparisonLimiter != null) comparisonLimiter.release();
        
            QueryProfiler.profile(cacheType, startTime);	        
            if (!DBUtil.close(connection, this, dbMethodName)) {
               s_log.error("execute() DBUtil.close error on dbMethodName:" + dbMethodName);
               AntwebUtil.logStackTrace();
            }

            int alertMins = 8;
            long minsSince = AntwebUtil.minsSince(startTime);
            if (minsSince >= alertMins) {
                s_log.error("execute() request over alertMins:" + minsSince + " request:" + HttpUtil.getRequestInfo(request));
            }
            //s_log.info("execute() closing uniqueNumber:" + uniqueNumber);
        }

        // Error handling.
        s_log.error("execute() END " + message + " " + AntwebUtil.getRequestInfo(request));
        request.setAttribute("message", message);
        return mapping.findForward("message");
    }

    protected ActionForward taxonNameRedirect(BrowseForm browseForm, ActionMapping mapping
      , HttpServletRequest request, HttpServletResponse response) {

	  String taxonName = browseForm.getTaxonName();
	  
      //A.log("taxonNameRedirect taxonName:" + taxonName);	  
	  if (taxonName != null && Formatter.containsUppercase(taxonName)) {
        // It must be a pretty taxon name. Convert.
		String commonName = Formatter.initCap(taxonName);
	    String fromPrettyName = Taxon.getTaxonNameFromPrettyName(commonName);
	    //A.log("taxonNameRedirect() fromPrettyName:" + fromPrettyName + " taxonName:" + taxonName);
	    if (fromPrettyName != null)
  	      taxonName = fromPrettyName;
	  }
	  
	  int antcatId = browseForm.getAntcatId();
	  Connection connection = null;
      String dbMethodName = DBUtil.getDbMethodName("BrowseAction.taxonNameRedirect()");
	  try {
		DataSource dataSource = getDataSource(request, "conPool");
		connection = DBUtil.getConnection(dataSource, dbMethodName);

		// &matches=names (the search box's line "1,234 more names: show all"; a user, 2026-12-21): the page that lists
		// every name of the text, also when the text is exactly a name.
		String typedForList = browseForm.getTaxonName();
		if ("names".equals(request.getParameter("matches")) && typedForList != null && !typedForList.trim().isEmpty())
		  return org.calacademy.antweb.search.SmartSearch.answer(typedForList, connection, mapping, request, response, true);

		Taxon fetchTaxon = null;
		
		String authorDate = browseForm.getAuthorDate();
		// fetch with taxon name
		if (taxonName != null && !"".equals(taxonName)) {
		  if (!"homonym".equals(browseForm.getStatus()) && authorDate == null)
              //A.log("4");

            //String commonName = Formatter.initCap(taxonName);
              //A.log("6 commonName:" + commonName);
              
			fetchTaxon = new TaxonDb(connection).getTaxon(taxonName);
		  if (fetchTaxon == null) {
              //A.log("5");
			if (authorDate == null) 
			  fetchTaxon = new HomonymDb(connection).getHomonym(taxonName);
			else 
			  fetchTaxon = new HomonymDb(connection).getHomonym(taxonName, authorDate);
		  } 
		  if (fetchTaxon == null) {
            String commonTaxonName = CommonNames.get(taxonName);
            if (commonTaxonName != null) {
              //A.log("6");
              fetchTaxon = new TaxonDb(connection).getTaxon(commonTaxonName);
            }		  
		  }
		}

		String fetchStr = "null";
		if (fetchTaxon != null) fetchStr = fetchTaxon.getTaxonName();
		s_log.debug("taxonNameRedirect() antcatId:" + antcatId + " taxonName:" + taxonName + " fetchStr:" + fetchStr + " resetProject:" + browseForm.getResetProject());

		// fetch with Antcat ID
		if (fetchTaxon == null && antcatId != 0) {

		  TaxonDb taxonDb = new TaxonDb(connection);
          taxonName = taxonDb.getTaxonNameFromAntcatId("taxon", antcatId);

		  if (taxonName == null) {
			request.setAttribute("message", "Taxon name not found for antcatId:" + Html.esc(antcatId));
			return mapping.findForward("message");
		  }
		  fetchTaxon = new TaxonDb(connection).getTaxon(taxonName);

		  if (fetchTaxon == null) {
			fetchTaxon = new HomonymDb(connection).getHomonym(browseForm.getAntcatId());
			if (fetchTaxon != null) taxonName = fetchTaxon.getTaxonName();
		  }
		}
		
		if (fetchTaxon != null) {
		  String target = HttpUtil.getTarget(request);
		  String targetDo = "description.do";
		  if (target.contains("browse.do")) targetDo = "browse.do";
			else if (target.contains("images.do")) targetDo = "images.do";
		  
		  String url = fetchTaxon.getUrl(targetDo);
		  // The place of the address goes with the redirect (2026-12-21): until then the next page took it from the session.
		  url += PageScope.placeQuery(request::getParameter);
          if (browseForm.getResetProject()) url += "&resetProject=true";
		  s_log.debug("taxonNameRedirect() resetProject:" + browseForm.getResetProject() + " taxon:" + fetchTaxon + " url:" + url);
		  HttpUtil.sendRedirect(url, request, response);  
		  return null;
        } else {
		  // Not a taxon name (the search box sends its text here): what was typed exactly (a specimen code, a place)
		  // is opened; otherwise the page that lists the matches, or the not-found page in plain words (reviewers
		  // 2026-12-21; search.SmartSearch, util.NotFound). Before: codes of a few known prefixes went to the specimen
		  // page, everything else got "<name> does not exist in the database".
		  String typed = browseForm.getTaxonName() != null ? browseForm.getTaxonName() : taxonName;
		  if (typed == null || typed.trim().isEmpty()) return NotFound.forward(request, mapping, NotFound.nothing(typed), typed);
		  return org.calacademy.antweb.search.SmartSearch.answer(typed, connection, mapping, request, response);
		}
	  } catch (IOException | SQLException e) {
		s_log.warn("execute() fetchTaxon e:" + e);
	  } finally {
		DBUtil.close(connection, this, dbMethodName);
	  }
	  return mapping.findForward("error");
    }

    private String inferredRank(String queryString) {

        //A.log("inferredRank() queryString:" + queryString);
        // remove &orderBy=species which would throw off inference.
        String testString = HttpUtil.getTargetMinusParam(queryString, "orderBy");
        //A.log("inferredRank() 1 testString:" + testString);

        testString = HttpUtil.getTargetMinusParam(testString, "orderby");
        //A.log("inferredRank() 2 testString:" + testString);
        //A.log("inferredRank() queryString:" + queryString + " testString:" + testString);

        if(testString.contains("subspecies"))return Rank.SUBSPECIES;
        if(testString.contains("species"))return Rank.SPECIES;
        if(testString.contains("genus") &&!queryString.contains("subgenus"))return Rank.GENUS;
        if(testString.contains("subgenus"))return Rank.SUBGENUS;
        if(testString.contains("subfamily"))return Rank.SUBFAMILY;
        if(testString.contains("family"))return Rank.FAMILY;
        return null;
    }


}
