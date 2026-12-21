package org.calacademy.antweb.util;

//import java.util.*;

import org.apache.struts.action.*;
import jakarta.servlet.http.*;

import org.calacademy.antweb.*;
import org.calacademy.antweb.geolocale.*;
import org.calacademy.antweb.util.*;

import org.apache.commons.logging.Log; 
import org.apache.commons.logging.LogFactory;

/**
 * Finds the place or collection a page is about (the "overview"): a project, museum, geolocale (country, adm1,
 * island), region, subregion or bioregion, from the request parameters (project, museumCode, geolocaleId,
 * regionName, subregionName, countryName, adm1Name, bioregionName), else allantwebants (All AntWeb). Never from
 * the session (2026-12-21): until then a request that named no place took the one the visit saw last, and the JSPs
 * read the session when they drew the page, so a second browser tab or the last place visited changed the heading,
 * the title and the links of another page. Sets it on the request for the JSPs (getOverview); an unknown name
 * gives an AntwebException and the message page. Used by the taxon, list, map, search, specimen and download
 * actions. Reads the in-memory managers only. Docs: docs/flows/taxon-pages.md, docs/flows/places.md. Tests:
 * PublicPagesLowFindingsTest, PageScopeTest, tests/unit/test_scope_from_address.py, tests/e2e/test_taxon_pages.py,
 * tests/e2e/test_scope_from_address.py.
 */
public class OverviewMgr {

    private static final Log s_log = LogFactory.getLog(OverviewMgr.class);

    /** The place of this request, as its action resolved it from the address (getAndSetOverview, setOverview);
     *  All AntWeb when the action set none. For the JSPs. */
    public static Overview getOverview(HttpServletRequest request) {
      Object overview = request.getAttribute("overview");
      if (overview instanceof Overview) return (Overview) overview;
      return allAntweb();
    }

    /** True when the address of the request names a place (PageScope.placeKind). */
    public static boolean namesPlace(HttpServletRequest request) {
      return PageScope.placeKind(request::getParameter, isAdm1Page(request)) != null;
    }

    private static boolean isAdm1Page(HttpServletRequest request) {
      String target = HttpUtil.getTarget(request);
      return target != null && target.contains("adm1.do");
    }
    /** The view of a visit that has chosen none: the loaded project (title "All Antweb"), so that pages name it by
     *  its title and not by the key allantwebants (2026-12-09). A bare one only before the projects are loaded. */
    static Overview allAntweb() {
      Overview loaded = null;
      try {
        loaded = ProjectMgr.getProject(Project.ALLANTWEBANTS);
      } catch (RuntimeException e) {
        // not loaded yet (every page view just after a restart), so only at debug level
        s_log.debug("allAntweb() the loaded project could not be read: " + e);
      }
      return loaded != null ? loaded : new Project(Project.ALLANTWEBANTS);
    }

    public static void setOverview(HttpServletRequest request, Overviewable overview) {      
      // JSP pages will get overview from the request this way. Not kept in the session (2026-12-21).
      request.setAttribute("overview", overview);       
    }

    /** A page about no place (a map of a specimen, a collection or a locality): All AntWeb, whatever the address says. */
    public static void setNoPlace(HttpServletRequest request) {
      setOverview(request, allAntweb());
    }

    // This can and should be called once per request. Fetch and set.
    public static Overview getAndSetOverview(HttpServletRequest request) throws AntwebException {
        Overview overview = OverviewMgr.findOverview(request);

        if (overview == null) overview = allAntweb();
        OverviewMgr.setOverview(request, overview);   
        return overview;
    }

    /*
    This could be extended to handle old requests. Could be a lookup table populated by GeolocaleMgr.
     */
    private static Overview getProject(String projectName) {
        Overview overview = ProjectMgr.getProject(projectName, false); // Do not default to Allantwebants
        if (overview != null) return overview;

        return GeolocaleMgr.getGeolocaleFromProjectName(projectName);
    }
    
    public static Overview findOverview(HttpServletRequest request) throws AntwebException {

        //A.log("findOverview() sort:" + request.getParameter("sortBy") + " " + request.getParameter("sortOrder"));

        boolean debug = false && AntwebProps.isDevMode();
        String hasParams = null;
        Overview overview = null;

        // An address that names no place is about All AntWeb (2026-12-21; until then: the place of the session).
        if (PageScope.placeKind(request::getParameter, isAdm1Page(request)) == null) return allAntweb();
        
		String projectName = request.getParameter("project");
		if (projectName == null) projectName = request.getParameter("projectName");
		//A.log("getOverview() 1 projectName:" + projectName);
		if (projectName != null) {
          hasParams = "project overview";
		  //overview = ProjectMgr.getProject(projectName, false); // Do not default to Allantwebants
          overview = getProject(projectName); // Do not default to Allantwebants

            // A.log("getOverview() projectName:" + projectName + " overview:" + overview);
		} else {        
			String museumCode = request.getParameter("museumCode");
			if (museumCode != null) {
              hasParams = "museum overview";
              overview = MuseumMgr.getMuseum(museumCode);
              if (overview == null) throw new AntwebException("Museum not found for museumCode:" + museumCode);
			  //s_log.warn("getOverview() museumCode:" + museumCode + " overview:" + overview);
			} else {
				String geolocaleIdStr = request.getParameter("geolocaleId");
				if (geolocaleIdStr != null) {
                  hasParams = "geolocale overview";
				  int geolocaleId;
				  try {
				    geolocaleId = Integer.parseInt(geolocaleIdStr.trim());
				  } catch (NumberFormatException e) {
				    throw new AntwebException("Geolocale not found for geolocaleId:" + geolocaleIdStr);
				  }
				  overview = GeolocaleMgr.getGeolocale(geolocaleId);
                  if (overview == null) throw new AntwebException("Geolocale not found for geolocaleId:" + geolocaleIdStr);
				} else {
					String regionName = request.getParameter("regionName");
					if (regionName != null) {
                      hasParams = "region overview";
					  overview = GeolocaleMgr.getRegion(regionName);
                      if (overview == null) throw new AntwebException("Region not found for regionName:" + regionName);
					} else {
						String subregionName = request.getParameter("subregionName");
						if (subregionName != null) {
                          hasParams = "subregion overview";
						  overview = GeolocaleMgr.getSubregion(subregionName);
                          if (overview == null) throw new AntwebException("Subregion not found for subregionName:" + subregionName);
						} else {
							String countryName = request.getParameter("countryName");
							String adm1Name = request.getParameter("adm1Name");
							if (countryName != null && adm1Name == null) {
                              hasParams = "adm1 overview";
							  overview = GeolocaleMgr.getCountry(countryName);
                              if (overview == null) throw new AntwebException("Country not found for countryName:" + countryName);
							} else {
								if (isAdm1Page(request)) {
                                  hasParams = "adm1 overview";
								  adm1Name = request.getParameter("name");
								}
								if (adm1Name != null) {
								  if (GeolocaleMgr.isIsland(adm1Name)) {
                                    hasParams = "island overview";
								    overview = GeolocaleMgr.getIsland(adm1Name);
								  } else {
								    if (countryName == null) {
                                      hasParams = "country overview";
 								      countryName = request.getParameter("country");
                                    }

                                    overview = GeolocaleMgr.getAnyAdm1(adm1Name, countryName);

								    if (overview == null && adm1Name != null) {
                                        //A.log("findOverview() adm1Name:" + adm1Name + " param:" + request.getParameter("adm1Name"));
                                        throw new AntwebException("Adm1 not found countryName:" + countryName + " adm1Name:" + adm1Name);
                                    }
								    if (overview == null) {
                                        s_log.info("findOverview() Not found Adm1:" + adm1Name + " Using countryName:" + countryName + " for overview:" + overview + " param:" +  request.getParameter("adm1Name"));
                                        if (overview == null) throw new AntwebException("Overview not found");
                                    }
								  }
                                  //A.log("getOverview() adm1Name:" + adm1Name + " country:" + countryName + " overview:" + overview); // + " country:" + ((Adm1)overview).getParent());								  
								} else {      
									String bioregionName = request.getParameter("bioregionName");
									if (bioregionName != null) {
                                      hasParams = "bioregion overview";
									  overview = BioregionMgr.getBioregion(bioregionName);
                                      if(overview == null) throw new AntwebException("Bioregion not found bioregionName:" + bioregionName);
									  //if (overview == null) s_log.warn("getOverview() bioregionName:" + bioregionName + " bioregion:" + overview);
									} else {
                                        // not reached: placeKind above returned null
										overview = allAntweb();
									}
								}
							}
						}
					}
				}
			}
		}
		
		if (hasParams != null && overview == null) throw new AntwebException("Not found:" + hasParams);

        //s_log.info("findOverview() overview:" + overview + " class:" + overview.getClass() + " queryString:" + request.getQueryString());
        if (overview == null) s_log.error("Overview not found for url:" + HttpUtil.getRequestInfo(request));

        return overview;
    }

    public static ActionForward returnMessage(HttpServletRequest request, ActionMapping mapping, AntwebException e) {
        String message = Html.esc(e.toString()) + " for " + Html.esc(HttpUtil.getRequestReferer(request)) + " " + DateUtil.getFormatDateTimeStr();

        Logger.iLog("Overview not found see notFound.log", 20);
        LogMgr.appendLog("notFound.log", message);

        message += ". <br><br>If you think this request should have been fulfilled, please email this error message to " + AntwebUtil.getAdminEmail() + ".";
        message += " Please indicate where you found the link, if not evident in the message. Thank you.";
        request.setAttribute("message", message);
        return mapping.findForward("message");
    }

    /*
    public static ActionForward returnMessage(HttpServletRequest request, ActionMapping mapping) {
      String message = "Overview not found for " + HttpUtil.getRequestReferer(request) + " " + DateUtil.getFormatDateTimeStr();
      message += ". <br><br>If you think this request should have been fulfilled, please email this error message to " + AntwebUtil.getAdminEmail() + ".";
      message += " Please indicate where you found the link, if not evident in the message. Thank you.";
      request.setAttribute("message", message);
      return mapping.findForward("message");        
    }    
*/
    // This only gets called in cases of species list. Only Project and Geolocale are managed by the Species List Tool.
    public static Overview getOverview(String name) {
        Overview overview = null;
        boolean isProject = Project.isProjectName(name);
        if (isProject) {
          Project project = ProjectMgr.getProject(name);
          if (project != null) overview = project;
        } else {
          Geolocale geolocale = GeolocaleMgr.getGeolocale(name);
          if (geolocale != null) overview = geolocale;
        }
        return overview;
    }

}

