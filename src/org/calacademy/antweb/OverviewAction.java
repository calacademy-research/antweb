package org.calacademy.antweb;

import java.sql.*;
import java.io.*; 
import java.util.*;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import javax.sql.DataSource;

import org.apache.struts.action.*;

import org.calacademy.antweb.util.*;
import org.calacademy.antweb.home.*;
import org.calacademy.antweb.geolocale.*;

import org.apache.commons.logging.Log; 
import org.apache.commons.logging.LogFactory;

/**
 * The place pages and their lists (form overviewForm): /project.do, /projects.do, /museum.do, /museums.do,
 * /bioregion.do, /bioregions.do, /region.do, /regions.do, /subregion.do, /subregions.do, /country.do, /island.do,
 * /countries.do, /adm1.do, /adm1s.do (overview-body.jsp, overviews-body.jsp), and /geolocale.do, which redirects to
 * a geolocale's page: id=, regionName=, subregionName=, countryName=, adm1Name= (with countryName, else a unique
 * adm1 name) are read in this order, each one given replacing the one before; an unknown one gives a message. The
 * page type comes from the request URL; places come from memory (GeolocaleMgr, ProjectMgr, MuseumMgr, BioregionMgr).
 * action=recalc, by a curator and POST only, recounts the place (long connection pool): its list and counts, its image
 * numbers, and last the stored totals of its lists (recountListTotals: the page's Subfamilies, Genera and Species). Page
 * text through DescriptionAction; the image numbers through setPlaceImages (PlaceImageCountDb). Docs: docs/flows/places.md,
 * docs/numbers.md rows 20 to 37. Tests: tests/e2e/test_place_pages.py, tests/e2e/test_place_image_counts.py,
 * tests/e2e/test_overview_editor.py, tests/e2e/test_place_recalc.py, tests/unit/test_recalc_view_totals.py.
 */
public final class OverviewAction extends DescriptionAction {

    private static final Log s_log = LogFactory.getLog(OverviewAction.class);
    
    public ActionForward execute(ActionMapping mapping, ActionForm form,
        HttpServletRequest request, HttpServletResponse response)
        throws IOException, ServletException {

      if (!GeolocaleMgr.isInitialized()) {
		  request.setAttribute("message", "Server Initializing...");
		  return mapping.findForward("message");
      }

      HttpUtil.setUtf8(request, response);       

      Login accessLogin = LoginMgr.getAccessLogin(request);
      //Group accessGroup = accessLogin.getGroup();
      
      OverviewForm overviewForm = (OverviewForm) form;
	  String action = overviewForm.getAction();

      if (HttpUtil.tooBusyForBots(request)) { return HttpUtil.sendMessage(request, mapping, "Too busy for bots."); }

      Connection connection = null;
      String dbMethodName = DBUtil.getDbMethodName("OverviewAction.execute()");
      try {
        DataSource dataSource = null;

        if (!"recalc".equals(action)) dataSource = getDataSource(request, "conPool");
          else dataSource = getDataSource(request, "longConPool");

        connection = DBUtil.getConnection(dataSource, dbMethodName, HttpUtil.getTarget(request));

        // Recalculate changes data: curators only, and only by POST (the Recalculate button,
        // so the form token is checked); a GET with action=recalc just shows the page.
        boolean isRecalc = "recalc".equals(action) && LoginMgr.isCurator(request) && HttpUtil.isPost(request);

        AntwebMgr.populate(connection);

        // Like to check AntewbMgr.isPopulated()?  Otherwise sometimes... NPE. When?

        String uri = HttpUtil.getRequestURI(request);

        String name = overviewForm.getName();    
        int id = overviewForm.getId();
           
        s_log.debug("execute() name:" + name + " uri:" + uri);

        if (uri.contains("/projects.do")) {
            ArrayList<Project> projects = ProjectMgr.getAntProjects();
            request.setAttribute("overviews", projects);
            return mapping.findForward("projects");   
        }
        if (uri.contains("/project.do")) {
          if (name != null && !"".equals(name)) {
            String projectName = ProjectMgr.getProjectName(name);
            ProjectDb projectDb = new ProjectDb(connection);

            Project project = projectDb.getProject(projectName);
            if (project == null) {
              request.setAttribute("message", "Project:" + Html.esc(name) + " not found.");
              return mapping.findForward("message");
            }

            if (isRecalc) {
                // The taxon child counts first (the region, museum and bioregion recounts include
                // their crawl too), then the project's own counts.
                new ProjTaxonCountDb(connection).childrenCountCrawl(projectName);
                projectDb.updateCounts(projectName);
                new PlaceImageCountDb(connection).updatePlace(PlaceImageCountDb.PROJECT, projectName);
                ProjectMgr.populate(connection, true);
                recountListTotals(connection, project);
                //A.log("Project:" + projectName + " action:" + action);
            }

            if (HttpUtil.isPost(request)) {
              boolean success = saveDescriptionEdit(overviewForm, project, accessLogin
                , request, connection);   
              if (!success) return mapping.findForward("message");
            }
            prepareDescriptionEdit(project, accessLogin, request, connection);
  
            OverviewMgr.setOverview(request, project);  
            request.setAttribute("overview", project); setPlaceImages(request, project, connection);
            //A.log("execute() 2 statusSet:" + (String) request.getSession().getAttribute("statusSet"));
                
            return mapping.findForward("project");
          } else {
              request.setAttribute("message", "Project not found.");
              return mapping.findForward("message");
          }          
        }

        if (uri.contains("/museums.do")) {
              ArrayList<Museum> museums = MuseumMgr.getMuseums();
              request.setAttribute("overviews", museums);
              return mapping.findForward("museums");  
        }
        if (uri.contains("/museum.do")) {
           String museumCode = overviewForm.getCode();        
           if (museumCode == null) {
             museumCode = overviewForm.getName();        
           }
 
           if (museumCode != null && !"".equals(museumCode)) {
              // Recalculate on a museum page: curators and administrators (decided 2026-10-27;
              // isRecalc already requires a curator login and a POST).
              if (isRecalc) {		
                new TaxonDb(connection).setSubfamilyChartColor();
              	
	  	   	    MuseumDb museumDb = new MuseumDb(connection);
  	  		    museumDb.populate(museumCode);
                new PlaceImageCountDb(connection).updatePlace(PlaceImageCountDb.MUSEUM, museumCode);
   
                MuseumMgr.populate(connection, true);
                StatsPageAction.forget();   // the statistics page reads this list: count its tables again at the next visit
                recountListTotals(connection, MuseumMgr.getMuseum(museumCode));
              }						

              Museum museum = MuseumMgr.getMuseum(museumCode);
              // *** museum.setName(museumCode);
              if (museum == null) {
                request.setAttribute("message", "Museum not found");          
                return mapping.findForward("message");
              }

              if (HttpUtil.isPost(request)) {
                boolean success = saveDescriptionEdit(overviewForm,  museum, accessLogin
                 , request, connection);   
                if (!success) return mapping.findForward("message");
              }
              prepareDescriptionEdit(museum, accessLogin, request, connection);
  
              OverviewMgr.setOverview(request, museum); 
              museum.setMap(new ObjectMapDb(connection).getMuseumMap(museum.getCode()));

              request.setAttribute("overview", museum); setPlaceImages(request, museum, connection);
              return mapping.findForward("museum");  
           } else {
              request.setAttribute("message", "Museum not found.");
              return mapping.findForward("message");       
           }
        }          

        if (uri.contains("/bioregions.do")) {
              ArrayList<Bioregion> bioregions = BioregionMgr.getBioregions();
              request.setAttribute("overviews", bioregions);
              return mapping.findForward("bioregions"); 
        }
        if (uri.contains("/bioregion.do")) {
           if (name != null && !"".equals(name)) {

               if (isRecalc) {
                   new TaxonDb(connection).setSubfamilyChartColor();

                   BioregionDb bioregionDb = new BioregionDb(connection);
                   bioregionDb.populate(name);
                   // populate(name) rebuilds the bioregion's list without its introduced and endemic flags; set them
                   // again as the nightly does after its populate (introduced first). Without this the page kept
                   // "Endemic 142" while endemic.do listed 17 (Oceania, 2026-11-05).
                   bioregionDb.calcIntroduced();
                   bioregionDb.calcEndemic();
                   new PlaceImageCountDb(connection).updatePlace(PlaceImageCountDb.BIOREGION, name);

                   BioregionMgr.populate(connection, true);
                   StatsPageAction.forget();   // the statistics page reads this list: count its tables again at the next visit
                   recountListTotals(connection, BioregionMgr.getBioregion(name));
               }


               Bioregion bioregion = BioregionMgr.getBioregion(name);
              if (bioregion == null) {
                request.setAttribute("message", "Bioregion not found");          
                return mapping.findForward("message");
              }

              if (HttpUtil.isPost(request)) {
                boolean success = saveDescriptionEdit(overviewForm,  bioregion, accessLogin
                 , request, connection);   
                if (!success) return mapping.findForward("message");
              }
              prepareDescriptionEdit(bioregion, accessLogin, request, connection);

              OverviewMgr.setOverview(request, bioregion);
              request.setAttribute("overview", bioregion); setPlaceImages(request, bioregion, connection);
              return mapping.findForward("bioregion");  
           } else {
              request.setAttribute("message", "Bioregion not found.");
              return mapping.findForward("message");        
           }
        }

        if (uri.contains("/geolocale.do")) {            
          Geolocale geolocale = null;
          if (id > 0) {
            geolocale = GeolocaleMgr.getGeolocale(id);
            if (geolocale == null) {
                request.setAttribute("message", "Geolocale:" + id + " not found");          
                return mapping.findForward("message");            
            }
          }
          
          // These are convenient for bigMap.do
          String regionName = overviewForm.getRegionName();
          if (regionName != null) {
            geolocale = GeolocaleMgr.getGeolocale(regionName);
            if (geolocale == null) {
                request.setAttribute("message", "region:" + Html.esc(regionName) + " not found");          
                return mapping.findForward("message");            
            }
          }
          String subregionName = overviewForm.getSubregionName();
          if (subregionName != null) {
            geolocale = GeolocaleMgr.getGeolocale(subregionName);
            if (geolocale == null) {
                request.setAttribute("message", "Subregion:" + Html.esc(subregionName) + " not found");          
                return mapping.findForward("message");            
            }
          }
          String countryName = overviewForm.getCountryName();
          if (countryName != null) {
            geolocale = GeolocaleMgr.getGeolocale(countryName);
            if (geolocale == null) {
                request.setAttribute("message", "Country:" + Html.esc(countryName) + " not found");          
                return mapping.findForward("message");            
            }
          }
          String adm1Name = overviewForm.getAdm1Name();
          if (adm1Name != null) {
              if (countryName != null) {
                  geolocale = GeolocaleMgr.getAdm1(adm1Name, countryName);
                  if (geolocale == null) {
                      request.setAttribute("message", "Adm1:" + Html.esc(adm1Name) + " not found");
                      return mapping.findForward("message");
                  }
              } else {
                  geolocale = GeolocaleMgr.getAdm1IfUnique(adm1Name);
                  if (geolocale == null) {
                      request.setAttribute("message", "Unique Adm1:" + Html.esc(adm1Name) + " not found");
                      return mapping.findForward("message");
                  }
              }
          }

          if (geolocale == null) {
              s_log.error("execute() geolocale not found in request. " + HttpUtil.getRequestInfo(request));

              request.setAttribute("message", "Geolocale not found");
              return mapping.findForward("message");
          }

		  String url = geolocale.getThisPageTarget();

		  //HttpUtil.getUrl(url);  // Needed? Guess not.
          HttpUtil.sendRedirect(url, request, response);
		  return null;          
        }
        
        if (uri.contains("/regions.do")) { 
              ArrayList<Geolocale> geolocales = GeolocaleMgr.getRegions();
              request.setAttribute("overviews", geolocales);
              return mapping.findForward("regions");
        }        
        if (uri.contains("/region.do")) {            
          Geolocale geolocale = null;
          String key = null;
          if (id > 0) {
            geolocale = GeolocaleMgr.getGeolocale(id);
            key = "id:" + id; 
          } else if (name != null) {            
            geolocale = GeolocaleMgr.getGeolocale(name, "region");
            key = "name:" + name;
          }
          if ((id > 0 || name != null) && geolocale == null) {
            request.setAttribute("message", Html.esc(key) + " not found.");
            return mapping.findForward("message");
          }            
            
          if (geolocale != null) {    
              if (HttpUtil.isPost(request)) {
                boolean success = saveDescriptionEdit(overviewForm,  geolocale, accessLogin
                 , request, connection);   
                if (!success) return mapping.findForward("message");
              }                
              prepareDescriptionEdit(geolocale, accessLogin, request, connection);
              OverviewMgr.setOverview(request, geolocale);
              request.setAttribute("overview", geolocale); setPlaceImages(request, geolocale, connection);
              return mapping.findForward("region");
           } else {
              // No id or name (bare region.do): the list of regions, not "Region not found." (2026-10-22)
              request.setAttribute("overviews", GeolocaleMgr.getRegions());
              return mapping.findForward("regions");
           }
        }
        
        if (uri.contains("/subregions.do")) {  
              ArrayList<Geolocale> geolocales = GeolocaleMgr.getSubregions();
              request.setAttribute("overviews", geolocales);
              return mapping.findForward("subregions");
        }        
        if (uri.contains("/subregion.do")) {
           Geolocale geolocale = null;
           String key = null;
           if (id > 0) {
             geolocale = GeolocaleMgr.getGeolocale(id);
             key = "id:" + id; 
           } else if (name != null) {            
             geolocale = GeolocaleMgr.getGeolocale(name, "subregion");
             key = "name:" + name;
           }
           if ((id > 0 || name != null) && geolocale == null) {
             request.setAttribute("message", Html.esc(key) + " not found.");
             return mapping.findForward("message");
           }
           if (geolocale != null) {
              if (HttpUtil.isPost(request)) {
                boolean success = saveDescriptionEdit(overviewForm,  geolocale, accessLogin
                 , request, connection);   
                if (!success) return mapping.findForward("message");
              }
              prepareDescriptionEdit(geolocale, accessLogin, request, connection);
              OverviewMgr.setOverview(request, geolocale);
              request.setAttribute("overview", geolocale); setPlaceImages(request, geolocale, connection);
              return mapping.findForward("subregion");
           } else {
              // No id or name (bare subregion.do): the list of subregions, not "Subregion not found." (2026-10-22)
              request.setAttribute("overviews", GeolocaleMgr.getSubregions());
              return mapping.findForward("subregions");
           }
        }   

        if (uri.contains("/countries.do")) {          
            // Valid countries only (Brian Fisher, 2026-12-28, D-737): the list also held the rows of old names and
            // other spellings ("Republic of Moldova", "Cape Verde"), which have no page of their own.
            ArrayList<Geolocale> geolocales = GeolocaleMgr.getValidGeolocales("country");
            if (geolocales == null) geolocales = new ArrayList<>();   // start-up: the places are not loaded yet
            java.util.Collections.sort(geolocales);
            request.setAttribute("overviews", geolocales);
            return mapping.findForward("countries");
        }  

        if (uri.contains("/country.do") || uri.contains("/island.do")) {
          Geolocale geolocale = null;
          String key = null;
          if (id > 0) {
            geolocale = GeolocaleMgr.getGeolocale(id);
            key = "id:" + id; 
          } else if (name != null) {            
            geolocale = GeolocaleMgr.getGeolocale(name, "country");
            key = "name:" + name;
          }
          if ((id > 0 || name != null) && geolocale == null) {
            request.setAttribute("message", Html.esc(key) + " not found.");
            return mapping.findForward("message");
          }

		  if (isRecalc && geolocale != null) {  // no place given: nothing to recalculate
			GeolocaleDb geolocaleDb = new GeolocaleDb(connection);
			geolocaleDb.updateCounts(geolocale.getId());
			new PlaceImageCountDb(connection).updatePlace(PlaceImageCountDb.GEOLOCALE, "" + geolocale.getId());
			GeolocaleMgr.populate(connection, true, false);
			recountListTotals(connection, GeolocaleMgr.getGeolocale(geolocale.getId()));
			s_log.debug("execute() AntwebMgr.populate()");
		  }

          if (geolocale != null) {
            if (HttpUtil.isPost(request)) {
              boolean success = saveDescriptionEdit(overviewForm, geolocale, accessLogin
                , request, connection);   
              if (!success) return mapping.findForward("message");
            }
            prepareDescriptionEdit(geolocale, accessLogin, request, connection);

            geolocale = GeolocaleMgr.getGeolocale(geolocale.getId());
            OverviewMgr.setOverview(request, geolocale);
			geolocale.setMap(new ObjectMapDb(connection).getGeolocaleMap(geolocale.getId()));
            request.setAttribute("overview", geolocale); setPlaceImages(request, geolocale, connection); 
            return mapping.findForward("country");
          } else {
            request.setAttribute("message", "Country not found.");
            return mapping.findForward("message");
          }              
        }

        /*
          Specimens: 5,748
          Images: 22,008
          Imaged Specimens: 5,312

          Subfamilies: 19
          Genera: 564
          Species/Subspecies: 13,808
       */
        if (uri.contains("/adm1s.do")) {          
          ArrayList<Geolocale> geolocales = GeolocaleMgr.getAdm1sWithSpecimen();
          request.setAttribute("overviews", geolocales);
          return mapping.findForward("adm1s");  
        }              

        if (uri.contains("/adm1.do")) {
        
          if (overviewForm.getCountry() != null && overviewForm.getCountryName() != null) {
            String message = "Shouldn't specify country and countryName.";
            //s_log.warn("execute() " + message + " requestInfo:" + HttpUtil.getRequestInfo(request));
            request.setAttribute("message", message);
            return mapping.findForward("message");
          }
        
          Geolocale geolocale = null;   
          String key = null;            
          if (id > 0) {
            geolocale = GeolocaleMgr.getGeolocale(id);
            key = "id:" + id; 
          } else if (name != null) {            
			String country = overviewForm.getCountry();  
			if (country == null) {
			   //s_log.error("execute() country is null for " + HttpUtil.getRequestInfo(request));
               request.setAttribute("message", "Invalid request. Must include a country to uniquely specimen an Adm1 in adm1.do.");
               return mapping.findForward("message");
 			}
 			
            //A.log("execute() country:" + country + " id:" + id);
            geolocale = GeolocaleMgr.getAnyAdm1(name, country);  // getGeolocale(name, "adm1");
            key = "name:" + name;

            String geoString = " geolocale:" + geolocale;
            if (geolocale != null) geoString += " id:" + geolocale.getId() + " name:" + geolocale.getName() + " parent:" + geolocale.getParent() + " georank:" + geolocale.getGeorank();
            //A.log("OverviewAction.execute() name:" + name + " country:" + country + geoString);

	        if (geolocale == null && GeolocaleMgr.isIsland(name)) {
              geolocale = GeolocaleMgr.getIsland(name);
              //A.log("OverviewAction.execute() geolocale:" + geolocale + " id:" + geolocale.getId() + " georank:" + geolocale.getGeorank());
              OverviewMgr.setOverview(request, geolocale);   
              geolocale.setMap(new ObjectMapDb(connection).getGeolocaleMap(geolocale.getId()));
              request.setAttribute("overview", geolocale); setPlaceImages(request, geolocale, connection); 
              return mapping.findForward("island");              
            }
          }
          
          //A.log("execute() Adm1.do geolocale:" + geolocale + " geoId:" + geolocale.getId() + " id:" + id + " name:" + name);          
          if ((id > 0 || name != null) && (geolocale == null || geolocale.getId() == 0)) {
            //A.log("execute() Adm1.do not found");
            request.setAttribute("message", Html.esc(key) + " not found.");
            return mapping.findForward("message");
          }
          
		  if (isRecalc && geolocale != null) {  // no place given: nothing to recalculate
			GeolocaleDb geolocaleDb = new GeolocaleDb(connection);
			geolocaleDb.updateCounts(geolocale.getId());
			new PlaceImageCountDb(connection).updatePlace(PlaceImageCountDb.GEOLOCALE, "" + geolocale.getId());
			GeolocaleMgr.populate(connection, true, false);
			recountListTotals(connection, GeolocaleMgr.getGeolocale(geolocale.getId()));
			s_log.debug("execute() geolocale:" + geolocale.getName() + " recalculated.");
		  }
		            
          if (geolocale != null) {
            if (HttpUtil.isPost(request)) {
              boolean success = saveDescriptionEdit(overviewForm, geolocale, accessLogin
                , request, connection);   
              if (!success) return mapping.findForward("message");
            }
            prepareDescriptionEdit(geolocale, accessLogin, request, connection);

            geolocale = GeolocaleMgr.getGeolocale(geolocale.getId());
            OverviewMgr.setOverview(request, geolocale);            
			geolocale.setMap(new ObjectMapDb(connection).getGeolocaleMap(geolocale.getId()));
            request.setAttribute("overview", geolocale); setPlaceImages(request, geolocale, connection); 
            return mapping.findForward("adm1");  
          } else {
            request.setAttribute("message", "Adm1 not found.");
            return mapping.findForward("message");
          }          
        }   
      } catch (SQLException e) {
          s_log.error("execute() e:" + e);
      } finally {
          DBUtil.close(connection, this, dbMethodName);
      }

      // Reached after a database error (2026-10-26, finding F17: it returned null, a blank page with HTTP 200).
        request.setAttribute("message", "The page could not be built (database error). Please try again later.");
        return mapping.findForward("message");
    }

    /**
     * The last step of "Update statistics" (action=recalc), in every branch that recounts a place (project, museum,
     * bioregion, country and island, adm1): the stored totals of the place's lists (place_view_total: the page's
     * Subfamilies, Genera and Species, the headers of its lists in the default view) are counted again for this one
     * place (PlaceViewTotalDb.recountPlace). Called after the place's list and counts are rebuilt and its manager is
     * populated again, with the place the page is then shown for (the key setPlaceImages reads the totals by).
     * Until 2026-11-10 only the daily update counted these totals, so after the button the page and its list disagreed
     * until the next daily update (staging, bioregion Nearctic: the genus list had 91 genera, the page said Genera 90).
     * Never fails the page: a count that fails is logged and the place's totals are removed (see recountPlace).
     */
    static void recountListTotals(Connection connection, Overview place) {
        if (place == null) return;
        new PlaceViewTotalDb(connection).recountPlace(place);
    }

    /**
     * The image numbers of the place (PlaceImageCountDb) for overview-body.jsp: request attribute
     * "placeImages", null when not computed (yet) or when the table is missing.
     */
    static void setPlaceImages(HttpServletRequest request, Overview overview, Connection connection) {
        String type = null;
        String key = null;
        if (overview instanceof Geolocale) { type = PlaceImageCountDb.GEOLOCALE; key = "" + ((Geolocale) overview).getId(); }
        else if (overview instanceof Project) { type = PlaceImageCountDb.PROJECT; key = overview.getName(); }
        else if (overview instanceof Museum) { type = PlaceImageCountDb.MUSEUM; key = ((Museum) overview).getCode(); }
        else if (overview instanceof Bioregion) { type = PlaceImageCountDb.BIOREGION; key = overview.getName(); }
        if (type == null || key == null) return;
        try {
            request.setAttribute("placeImages", new PlaceImageCountDb(connection).read(type, key));
            // Genera and Species as the place's lists in the default view show them (2026-11-04; -1: not counted yet)
            org.calacademy.antweb.home.PlaceViewTotalDb viewTotals = new org.calacademy.antweb.home.PlaceViewTotalDb(connection);
            request.setAttribute("placeViewTotals", viewTotals.read(overview));
            if (overview instanceof Museum) request.setAttribute("museumHeld", viewTotals.readHeld(overview));   // D-725
            try {   // images of specimens from here (D-732); without them the page keeps its other charts
                request.setAttribute("placeImagingRow", imagingRow(connection, overview));
            } catch (SQLException e) {
                s_log.warn("setPlaceImages() imagingRow " + type + " " + key + " e:" + e);
            }
            // the bar of species imaged (2026-12-11): the stored names of the list, the imaged ones counted now
            java.util.List<String> speciesNames = viewTotals.speciesNames(overview);
            if (!speciesNames.isEmpty()) {
                int imaged = org.calacademy.antweb.home.StatisticsDb.antImagedNamesKept(connection, speciesNames).size();
                request.setAttribute("placeImagedSpecies", new int[] {imaged, speciesNames.size()});
                // the chart of species per subfamily counts the same names (2026-12-21)
                try {   // the same names by kind (D-732); without them the page keeps its other charts
                    request.setAttribute("placeTaxonKinds", taxonKinds(connection, overview));
                } catch (SQLException e) {
                    s_log.warn("setPlaceImages() taxonKinds " + type + " " + key + " e:" + e);
                }
                request.setAttribute("placeSpeciesBySubfamily", viewTotals.speciesBySubfamily(overview));
            }
            try {
                setPlaceRichness(request, connection, overview);
            } catch (RuntimeException e) {
                s_log.warn("setPlaceRichness() " + type + " " + key + " e:" + e);
            }
        } catch (SQLException e) {
            s_log.warn("setPlaceImages() " + type + " " + key + " e:" + e);
        }
    }

    /**
     * {species, subspecies, morphospecies} of the stored names of a place's default list: the taxa its page counts, by kind (Brian
     * Fisher, 28 Dec 2026, D-732). Null when not stored (yet). A name without a taxon row, or no longer valid (changed since the daily update), is in none of the three: the page then
     * leaves the kinds out, because they do not add up to its number. Read here, not in PlaceViewTotalDb: no nightly code changes.
     */
    public static int[] taxonKinds(Connection connection, Overview overview) throws SQLException {
        String[] tk = org.calacademy.antweb.home.PlaceViewTotalDb.typeAndKey(overview);
        if (tk == null || !LicenseUpdateDb.tableExists(connection, "place_view_name")) return null;
        try (PreparedStatement stmt = connection.prepareStatement(
                "select sum(t.status = 'valid' and t.taxarank = 'species'), sum(t.status = 'valid' and t.taxarank = 'subspecies'),"
                + " sum(t.status = 'morphotaxon'), count(*) from place_view_name v join taxon t on t.taxon_name = v.taxon_name"
                + " where v.list_type = ? and v.list_key = ?")) {
            stmt.setString(1, tk[0]);
            stmt.setString(2, tk[1]);
            try (ResultSet r = stmt.executeQuery()) {
                return r.next() && r.getInt(4) > 0 ? new int[] {r.getInt(1), r.getInt(2), r.getInt(3)} : null;
            }
        }
    }

    /**
     * The place's stored row of Imaging progress (bioregion, country, museum), for "Image coverage, specimens from ..." (D-732): its valid
     * species and subspecies, and those with an image of a specimen from there; null for another place, or one not counted, or a country with
     * none: "0 of 805" for Borneo would mislead, its specimens are recorded under Malaysia, Indonesia and Brunei (the table's Images says 0).
     */
    public static org.calacademy.antweb.home.ImagingProgressDb.Row imagingRow(Connection connection, Overview overview) throws SQLException {
        String kind = null, key = null;
        if (overview instanceof Museum) { kind = org.calacademy.antweb.home.ImagingProgressDb.MUSEUM; key = ((Museum) overview).getCode(); }
        else if (overview instanceof Bioregion) { kind = org.calacademy.antweb.home.ImagingProgressDb.BIOREGION; key = overview.getName(); }
        else if (overview instanceof Geolocale && "country".equals(((Geolocale) overview).getGeorank())) { kind = org.calacademy.antweb.home.ImagingProgressDb.COUNTRY; key = "" + ((Geolocale) overview).getId(); }
        if (kind == null || key == null) return null;
        org.calacademy.antweb.home.ImagingProgressDb.Row row = new org.calacademy.antweb.home.ImagingProgressDb(connection).read(kind, key);
        if (row == null || row.imagedHere < 0 || row.imagedHere == 0 && overview instanceof Geolocale) return null;
        return row;
    }

    /**
     * The stored Species of these geolocales by id (place_view_total, written by the daily update's
     * PlaceViewTotalDb: the "Species, subspecies and morphospecies" each page shows); a geolocale not counted is
     * missing. Read here, not in PlaceViewTotalDb, so this page change does not touch nightly code.
     */
    static java.util.Map<Integer, Integer> geolocaleSpecies(Connection connection, List<Integer> ids) throws SQLException {
        java.util.Map<Integer, Integer> out = new java.util.HashMap<>();
        if (ids.isEmpty() || !LicenseUpdateDb.tableExists(connection, "place_view_total")) return out;
        StringBuilder in = new StringBuilder();
        for (int i = 0; i < ids.size(); i++) in.append(i == 0 ? "?" : ",?");
        try (PreparedStatement stmt = connection.prepareStatement("select list_key, n from place_view_total"
                + " where list_type = 'geolocale' and taxarank = 'species' and list_key in (" + in + ")")) {
            for (int i = 0; i < ids.size(); i++) stmt.setString(i + 1, "" + ids.get(i));
            try (ResultSet r = stmt.executeQuery()) {
                while (r.next()) {
                    try { out.put(Integer.parseInt(r.getString(1)), r.getInt(2)); } catch (NumberFormatException e) { /* not an id */ }
                }
            }
        }
        return out;
    }

    /**
     * The Bolton World Catalog page (Brian Fisher, 2026-12-12): the number of species per country, as the bioregion
     * pages show, but valid species only: each country's Valid species and subspecies (geolocale.valid_species_count,
     * the daily update), the number its own page shows. Read from the table, not the cached countries: the daily
     * update writes it and the site is not restarted after it.
     */
    static void setValidSpeciesPerCountry(HttpServletRequest request, Connection connection) throws SQLException {
        List<Geolocale> countries = GeolocaleMgr.getValidCountries();
        if (countries == null || countries.size() < 2) return;
        java.util.Map<Integer, Integer> valid = new java.util.HashMap<>();
        try (PreparedStatement stmt = connection.prepareStatement(
                "select id, valid_species_count from geolocale where georank = 'country'");
             ResultSet r = stmt.executeQuery()) {
            while (r.next()) valid.put(r.getInt(1), r.getInt(2));
        }
        List<PlaceCharts.Bar> bars = new ArrayList<>();
        for (Geolocale c : countries) {
            Integer n = valid.get(c.getId());
            if (n != null) bars.add(new PlaceCharts.Bar(c.getName(), c.getThisPageTarget(), n));
        }
        String html = PlaceCharts.richness("Valid species and subspecies by country", "Valid species and subspecies of each country,"
            + " as its own page counts them (morphospecies not counted), most first; a name opens that country.", bars, RICHNESS_BARS);
        if (!html.isEmpty()) request.setAttribute("placeRichness", html);
    }

    /**
     * The Bolton World Catalog page (Brian Fisher, 2026-12-12): beside the countries, each bioregion's Valid species
     * / subspecies (bioregion.valid_species_count, the number its own page shows). Request attribute
     * placeRichness2 (chart/placeCharts.jsp).
     */
    static void setValidSpeciesPerBioregion(HttpServletRequest request, Connection connection) throws SQLException {
        java.util.Map<String, Integer> valid = new java.util.HashMap<>();
        try (PreparedStatement stmt = connection.prepareStatement("select name, valid_species_count from bioregion");
             ResultSet r = stmt.executeQuery()) {
            while (r.next()) valid.put(r.getString(1), r.getInt(2));
        }
        List<PlaceCharts.Bar> bars = new ArrayList<>();
        java.util.List<Bioregion> bioregions = BioregionMgr.getBioregions();
        if (bioregions != null) for (Bioregion b : bioregions) {
            Integer n = valid.get(b.getName());
            if (n != null) bars.add(new PlaceCharts.Bar(b.getTitle() == null || b.getTitle().isBlank() ? b.getName() : b.getTitle(), b.getThisPageTarget(), n));
        }
        String html = PlaceCharts.richness("Valid species and subspecies by bioregion", "Valid species and subspecies of each bioregion,"
            + " as its own page counts them (morphospecies not counted), most first; a name opens that bioregion.", bars, RICHNESS_BARS);
        if (!html.isEmpty()) request.setAttribute("placeRichness2", html);
    }

    /** A museum's valid species per country, by museum code, with when they were counted (a day's cache). */
    private static final java.util.concurrent.ConcurrentHashMap<String, Object[]> museumCountries = new java.util.concurrent.ConcurrentHashMap<>();
    private static final long MUSEUM_COUNTRIES_MS = 24L * 3600 * 1000;

    /**
     * A museum page (Brian Fisher, 2026-12-12): per country, the valid species of the museum's specimens from there:
     * valid species and subspecies names, not fossils (the museum's own Valid species count), counted on the
     * specimens identified to them; morphospecies not counted. Counted at the first view and kept a day; a count
     * that takes more than 20 s, or fails, shows no chart.
     */
    static void setMuseumValidSpeciesPerCountry(HttpServletRequest request, Connection connection, String code) throws SQLException {
        if (code == null || code.isBlank()) return;
        Object[] cached = museumCountries.get(code);
        java.util.Map<String, Integer> perCountry;
        if (cached != null && System.currentTimeMillis() - (Long) cached[0] < MUSEUM_COUNTRIES_MS) {
            @SuppressWarnings("unchecked") java.util.Map<String, Integer> c = (java.util.Map<String, Integer>) cached[1];
            perCountry = c;
        } else {
            perCountry = new java.util.HashMap<>();
            try (PreparedStatement stmt = connection.prepareStatement("select s.country, count(distinct s.taxon_name)"
                    + " from specimen s join taxon t on t.taxon_name = s.taxon_name where s.museum = ?"
                    + " and t.taxarank in ('species', 'subspecies') and t.status = 'valid' and t.fossil = 0"
                    + " and s.country is not null and s.country <> '' group by s.country")) {
                stmt.setString(1, code);
                stmt.setQueryTimeout(20);
                try (ResultSet r = stmt.executeQuery()) {
                    while (r.next()) perCountry.put(r.getString(1), r.getInt(2));
                }
            }
            museumCountries.put(code, new Object[] {System.currentTimeMillis(), perCountry});
        }
        // one bar a country page: two spellings of one country keep the larger count (distinct names do not add up)
        java.util.Map<Integer, PlaceCharts.Bar> byCountry = new java.util.HashMap<>();
        for (java.util.Map.Entry<String, Integer> e : perCountry.entrySet()) {
            Geolocale country = GeolocaleMgr.getCountry(e.getKey());
            if (country == null || !country.isValid()) continue;   // a country name AntWeb does not use: no page to open
            PlaceCharts.Bar had = byCountry.get(country.getId());
            if (had == null || had.value < e.getValue()) byCountry.put(country.getId(), new PlaceCharts.Bar(country.getName(), country.getThisPageTarget(), e.getValue()));
        }
        List<PlaceCharts.Bar> bars = new ArrayList<>(byCountry.values());
        String html = PlaceCharts.richness("Valid species and subspecies by country", "Valid species and subspecies (not fossils) of"
            + " this museum's specimens from each country, most first; morphospecies not counted. A name opens that country.", bars, RICHNESS_BARS);
        if (!html.isEmpty()) request.setAttribute("placeRichness", html);
    }

    private static void addAll(List<Geolocale> parts, List<? extends Geolocale> children) {
        if (children != null) parts.addAll(children);
    }

    /** Most bars in the chart of species per part of a place. */
    static final int RICHNESS_BARS = 30;

    /**
     * The chart of species per part of a place (Brian Fisher, 2026-12-11): a country's adm1s, a subregion's or a
     * bioregion's countries, each with the Species stored for its own page (PlaceViewTotalDb, the daily update).
     * Morphospecies count here, on purpose: country and region lists are curated, so their morphospecies mean
     * something (Brian Fisher 2026-12-12). The Bolton World Catalog and museum charts count valid species only.
     * Request attribute placeRichness (HTML, chart/placeCharts.jsp); nothing for other places.
     */
    static void setPlaceRichness(HttpServletRequest request, Connection connection, Overview overview) throws SQLException {
        List<Geolocale> parts = new ArrayList<>();
        String title;
        String word;
        // getValidChildren takes the parent's georank, not the children's (null for a wrong one)
        if (overview instanceof Island) {
            return;
        } else if (overview instanceof Country) {
            addAll(parts, GeolocaleMgr.getValidChildren(overview.getName(), "country"));
            title = "Taxa by adm1";
            word = "adm1";
        } else if (overview instanceof Region) {
            addAll(parts, GeolocaleMgr.getValidChildren(overview.getName(), "region"));   // Brian Fisher 2026-12-12
            title = "Taxa by subregion";
            word = "subregion";
        } else if (overview instanceof Subregion) {
            addAll(parts, GeolocaleMgr.getValidChildren(overview.getName(), "subregion"));
            title = "Taxa by country";
            word = "country";
        } else if (overview instanceof Bioregion) {
            List<Geolocale> countries = GeolocaleMgr.getValidCountries();
            if (countries != null) for (Geolocale c : countries) if (overview.getName().equals(c.getBioregion())) parts.add(c);
            title = "Taxa by country";
            word = "country";
        } else if (overview instanceof Museum) {
            setMuseumValidSpeciesPerCountry(request, connection, ((Museum) overview).getCode());
            return;
        } else if (overview instanceof Project && Project.WORLDANTS.equals(overview.getName())) {
            setValidSpeciesPerCountry(request, connection);
            setValidSpeciesPerBioregion(request, connection);
            return;
        } else {
            return;
        }
        if (parts.size() < 2) return;
        List<Integer> ids = new ArrayList<>();
        for (Geolocale g : parts) ids.add(g.getId());
        java.util.Map<Integer, Integer> species = geolocaleSpecies(connection, ids);
        List<PlaceCharts.Bar> bars = new ArrayList<>();
        for (Geolocale g : parts) {
            Integer n = species.get(g.getId());
            if (n != null) bars.add(new PlaceCharts.Bar(g.getName(), g.getThisPageTarget(), n));
        }
        String html = PlaceCharts.richness(title, "Species, subspecies and curated morphospecies on each " + word + "'s list, as its own page"
            + " counts them, most first; a name opens that " + word + ".", bars, RICHNESS_BARS);
        if (!html.isEmpty()) request.setAttribute("placeRichness", html);
    }
}
