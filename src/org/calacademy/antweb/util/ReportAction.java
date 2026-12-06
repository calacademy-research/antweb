package org.calacademy.antweb.util;

import org.calacademy.antweb.AntwebAction;

import java.util.*;

import java.io.IOException;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.*;
import javax.sql.DataSource;

import org.apache.struts.action.*;
import java.sql.*;
import java.io.Writer;

import org.apache.commons.logging.Log; 
import org.apache.commons.logging.LogFactory;

    
/**
 * /countryAdm1List.do and /bioregionCountryList.do (public): the Countries and Adm1s report
 * (reports/countryAdm1List.jsp) and the place names list (reports/bioregionCountryList.jsp, since 2026-11-29: every
 * valid country A to Z with its ISO code and bioregion, its valid adm1s, and the other spellings an upload translates
 * to each, GeographyNames; action=geographyNames downloads it as a tab-separated file).
 * action=antwebAdm1s and action=acceptedAdm1s download the adm1 lists as text (GeolocaleMgr). Read-only. Docs:
 * docs/catalog/actions.csv (no functional e2e test).
 */
public final class ReportAction extends AntwebAction {

    private static final Log s_log = LogFactory.getLog(ReportAction.class);

	public ActionForward execute(ActionMapping mapping, ActionForm form,
		HttpServletRequest request, HttpServletResponse response)
		throws IOException, ServletException {

		String target = HttpUtil.getTarget(request);

		HttpUtil.setUtf8(request, response);

        s_log.debug("ReportAction.execute() target:" + target);

        DynaActionForm df = (DynaActionForm) form;
        String action = (String) df.get("action");
        if ("antwebAdm1s".equals(action)) {
          s_log.debug("Action:" + action);
          //return (mapping.findForward("countryAdm1Data"));
          String adm1CountryData = GeolocaleMgr.getAdm1CountryData();
          response.setContentType("application/json;charset=UTF-8");
		  response.setContentType("application/txt");
          response.setHeader("Content-disposition", "attachment; filename=antwebAdm1s.txt");
		  //response.setCharacterEncoding("");
		  //response.setContentLength(747044);
		  Writer writer = response.getWriter();
		  writer.write(adm1CountryData);
		  return null;
        }
        if ("acceptedAdm1s".equals(action)) {
          s_log.debug("Action:" + action);
          //return (mapping.findForward("countryAdm1Data"));
          String adm1CountryData = GeolocaleMgr.getAcceptedAdm1CountryData();
          response.setContentType("application/json;charset=UTF-8");
		  response.setContentType("application/txt");
          response.setHeader("Content-disposition", "attachment; filename=acceptedAdm1s.txt");
		  //response.setCharacterEncoding("");
		  //response.setContentLength(747044);
		  Writer writer = response.getWriter();
		  writer.write(adm1CountryData);
		  return null;
        }
         
        // The preferred country and adm1 spellings, as a file (the same as tools/place/geography_names.py writes)
        if ("geographyNames".equals(action)) {
          List<GeographyNames.Name> names = geographyNames(request);
          if (names == null) {
            response.sendError(HttpServletResponse.SC_SERVICE_UNAVAILABLE, "The place list could not be read; try again later.");
            return null;
          }
          response.setContentType("text/tab-separated-values;charset=UTF-8");
          response.setHeader("Content-disposition", "attachment; filename=antweb-geography-names.tsv");
          response.getWriter().write(GeographyNames.tsv(names));
          return null;
        }

        if (target != null && target.contains("countryAdm1List")) {
          return mapping.findForward("countryAdm1List");
        }

        if (target != null && target.contains("bioregionCountryList")) {
          // Phil Ward, 2026-11-29: the preferred spelling of every country and adm1, with what an upload translates to it
          request.setAttribute("geographyNames", geographyNames(request));
          return mapping.findForward("bioregionCountryList");
        }
        
        return null;
	}	
	

    /** Every valid country with its valid adm1s and their variants (GeographyNames), from table geolocale; null on a database error. */
    private List<GeographyNames.Name> geographyNames(HttpServletRequest request) {
        String dbMethodName = DBUtil.getDbMethodName("ReportAction.geographyNames()");
        Connection connection = null;
        Statement stmt = null;
        ResultSet rset = null;
        try {
            connection = DBUtil.getConnection(getDataSource(request, "conPool"), dbMethodName);
            stmt = connection.createStatement();
            rset = stmt.executeQuery("select georank, parent, name, is_valid, valid_name, is_live, isoCode, bioregion, source from geolocale"
                + " where georank in ('country', 'adm1')");
            List<GeographyNames.Row> rows = new ArrayList<>();
            while (rset.next()) {
                rows.add(new GeographyNames.Row(rset.getString(1), rset.getString(2), rset.getString(3), rset.getInt(4) == 1, rset.getString(5),
                    rset.getInt(6) == 1, rset.getString(7), rset.getString(8), rset.getString(9)));
            }
            return GeographyNames.countries(rows);
        } catch (SQLException e) {
            s_log.error("geographyNames() e:" + e);
            return null;
        } finally {
            DBUtil.close(connection, stmt, rset, this, dbMethodName);
        }
    }

}
