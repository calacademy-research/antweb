package org.calacademy.antweb;

import java.sql.*;
import java.io.*; 
import java.util.*;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.*;
import javax.sql.DataSource;

import org.apache.struts.action.*;

import org.calacademy.antweb.util.*;
import org.calacademy.antweb.home.*;

import org.calacademy.antweb.geolocale.*;

import org.apache.commons.logging.Log; 
import org.apache.commons.logging.LogFactory;

/**
 * /speciesListDownload.do (form dummyForm): the Tab-delimited link of a place's Download Species box
 * (common/overviewHeading.jsp). Logged-in users only (Check.initLogin). Writes the species list of the place
 * (OverviewMgr: a project, geolocale, bioregion or museum; ProjTaxonDb, GeolocaleTaxonDb, BioregionTaxonDb, MuseumTaxonDb) as plain text:
 * Subfamily, Genus, Species, Subspecies, Author Date, each line ending with a carriage return. An
 * empty list gives "Overview:... not found.". Disallowed for robots. Tests: tests/unit/test_download_guards.py.
 */
public class SpeciesListDownloadAction extends AntwebAction {

    private static final Log s_log = LogFactory.getLog(SpeciesListDownloadAction.class);
    
    public ActionForward execute(ActionMapping mapping, ActionForm form,
        HttpServletRequest request, HttpServletResponse response)
        throws IOException, ServletException {

        HttpSession session = request.getSession();

        ActionForward a = Check.initLogin(request, mapping); if (a != null) return a;

        Overview overview = null;
        try {
            overview = OverviewMgr.getAndSetOverview(request);
        } catch (AntwebException e) {
            return OverviewMgr.returnMessage(request, mapping, e);
        }

        Connection connection = null;
        String dbMethodName = DBUtil.getDbMethodName("SpeciesListDownloadAction.execute()");
        try {

          DataSource dataSource = getDataSource(request, "conPool");
          connection = DBUtil.getConnection(dataSource, dbMethodName);

          ArrayList<Taxon> taxa = null;
          String message = null;

          s_log.debug("execute() overview:" + overview); //projectName:" + projectName + " museumCode:" + museumCode);

          TaxonSetDb taxonSetDb = null;
          
          if (overview instanceof Project) {
            taxonSetDb = new ProjTaxonDb(connection);
            taxa = taxonSetDb.getTaxa(overview.getName());   // a project's list by its key
          } else
          if (overview instanceof Geolocale) {
            // the page's own place (2026-12-21): by name another place of the same name could be read (an adm1's
            // name is not unique)
            taxonSetDb = new GeolocaleTaxonDb(connection);
            taxa = taxonSetDb.getTaxa(overview);
          } else
          if (overview instanceof Bioregion) {
            // bioregion pages have Download Data since 2026-12-21
            taxonSetDb = new BioregionTaxonDb(connection);
            taxa = taxonSetDb.getTaxa(overview);
          } else
          if (overview instanceof Museum) {
            taxonSetDb = new MuseumTaxonDb(connection);
              taxa = taxonSetDb.getTaxa(((Museum) overview).getCode());
          }

          if (taxa == null || taxa.size() == 0) {
              message = "Overview:" + Html.esc(overview) + " not found.";
          }

          if (message != null) {
              request.setAttribute("message", message);
              return mapping.findForward("message");
          }

          String output = "Subfamily\tGenus\tSpecies\tSubspecies\tAuthor Date\r";

          String line = "";
          for (Taxon taxon : taxa) {
            line = taxon.getPrettySubfamily() + "\t" + taxon.getPrettyGenus() + "\t" + taxon.getPrettySpecies() + "\t" + taxon.getPrettySubspecies() + "\t" + taxon.getAuthorDate() + "\r";            
            output += line;
          }

          response.setContentType("text/plain");
          Writer writer = response.getWriter();
          writer.write(output);
          return null;  
            
        } catch (SQLException e) {
          s_log.warn("execute() e:" + e);
        } finally {
          DBUtil.close(connection, dbMethodName);
        }

        return mapping.findForward("success");  
    }
    
}
