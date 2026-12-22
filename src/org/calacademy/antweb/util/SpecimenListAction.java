package org.calacademy.antweb.util;

import java.io.*;
import java.util.*;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.*;
import javax.sql.DataSource;

import org.apache.struts.action.*;

import java.sql.*;
import java.util.Date;

import org.calacademy.antweb.*;
import org.calacademy.antweb.home.*;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;

/**
 * getSpecimenList.do: the Download Data button of a taxon page (pageToolLinks.jsp).
 * Writes a tab-delimited file of the specimens of the taxon on that page and returns a link to it
 * (shown in the download box, an iframe).
 *
 * Limits (Brian Fisher, 2026-10-21; DownloadLimits, docs/guides/downloads.md): a
 * genus, species or subspecies only (no family or subfamily files); at most 5,000 specimens
 * (administrators: no cap). Open to visitors without a login since 2026-12-22 (Brian Fisher, 21 Dec 2026: a login
 * only where a tool is costly), at the same cap (VisitorLimits.downloadCap), a few visitors at a time
 * (DownloadLimiter) and under a file name without a login id. A place page gives only the specimens collected in that place
 * (SpecimenDb.getDownloadFromWhere); before, it gave every specimen, worldwide, of the names on
 * the place's list.
 */
public final class SpecimenListAction extends AntwebAction {

    private static final Log s_log = LogFactory.getLog(SpecimenListAction.class);

    static final String DIR = "/web/data/specimenData";

    // Files are kept a day: long enough to fetch, and the folder does not grow.
    static final long KEEP_MILLIS = 24L * 60 * 60 * 1000;

    public ActionForward execute(
            ActionMapping mapping, ActionForm form,
            HttpServletRequest request, HttpServletResponse response)
            throws IOException, ServletException {

        ActionForward a = Check.valid(request, mapping);
        if (a != null) return a;
        Login accessLogin = LoginMgr.getAccessLogin(request);   // null: a visitor

        Date startTime = new Date();
        DynaActionForm df = (DynaActionForm) form;

        Overview overview = null;
        try {
            overview = OverviewMgr.getAndSetOverview(request);
        } catch (AntwebException e) {
            return OverviewMgr.returnMessage(request, mapping, e);
        }

        String taxonName = (String) df.get("taxonName");
        // taxonName becomes part of a file name: plain taxon names only (no paths).
        if (taxonName == null || !taxonName.matches("[A-Za-z0-9 ._()-]{1,200}") || taxonName.contains("..")) {
            request.setAttribute("message", "Invalid taxon name.");
            return mapping.findForward("justMessage");
        }

        // The file is written with one query a specimen: visitors a few at a time.
        boolean loggedIn = accessLogin != null;
        if (!DownloadLimiter.tryAcquire(loggedIn)) {
            request.setAttribute("message", DownloadLimiter.BUSY);
            return mapping.findForward("justMessage");
        }

        Connection connection = null;
        String dbMethodName = DBUtil.getDbMethodName("SpecimenListAction.execute()");
        try {
            DataSource dataSource = getDataSource(request, "conPool");
            connection = DBUtil.getConnection(dataSource, dbMethodName);

            if (DBStatus.isServerBusy(connection, request)) {
                return mapping.findForward("message");
            }

            Taxon taxon = new TaxonDb(connection).getTaxon(taxonName);
            if (taxon == null || taxon.getRank() == null) {
                s_log.warn("execute() taxon not found:" + taxonName);
                request.setAttribute("message", "Taxon not found.");
                return mapping.findForward("justMessage");
            }
            String rank = taxon.getRank();
            if (!DownloadLimits.isDownloadRank(rank)) {
                request.setAttribute("message", DownloadLimits.RANK_REFUSED);
                return mapping.findForward("justMessage");
            }

            String subspecies = Rank.SUBSPECIES.equals(rank) ? taxon.getSubspecies() : null;
            String species = Rank.GENUS.equals(rank) ? null : taxon.getSpecies();

            SpecimenDb specimenDb = new SpecimenDb(connection);
            int matching = specimenDb.countDownloadSpecimens(overview, taxon.getFamily(), taxon.getSubfamily(), taxon.getGenus(), species, subspecies);
            if (matching < 0) {
                request.setAttribute("message", "Downloads are not available on this page.");
                return mapping.findForward("justMessage");
            }
            int cap = VisitorLimits.downloadCap(accessLogin != null, LoginMgr.isAdmin(accessLogin));
            ArrayList<String> codes = specimenDb.getDownloadSpecimenCodes(overview, taxon.getFamily(), taxon.getSubfamily(), taxon.getGenus(), species, subspecies, cap);

            new Utility().createDirectory(DIR);
            DownloadLimits.removeOldFiles(new File(AntwebProps.getDocRoot() + DIR), ".txt", System.currentTimeMillis() - KEEP_MILLIS);
            String fileName = DownloadLimits.taxonFileName(new java.text.SimpleDateFormat("yyyyMMdd-HHmmss").format(new Date()),
                accessLogin == null ? null : accessLogin.getId(), overview.getName(), taxonName,
                randomToken());  // not guessable, and two requests in one second no longer share a file
            String fullPath = AntwebProps.getDocRoot() + DIR + fileName;
            writeFile(codes, fullPath, connection);

            String url = AntwebProps.getDomainApp() + DIR + fileName;
            String message = "<li><a href=\"" + Html.escAttr(url) + "\" target=\"new\">Download the tab-delimited file</a></li>";
            if (DownloadLimits.isCapped(matching, cap)) {
                message += "<p>" + Html.esc(DownloadLimits.capMessage(matching)) + "</p>";
            }
            s_log.debug("execute() taxon:" + taxonName + " overview:" + overview + " matching:" + matching + " written:" + codes.size());
            request.setAttribute("message", message);
            return mapping.findForward("justMessage");

        } catch (SQLException e) {
            s_log.error("execute() e:" + e);
            request.setAttribute("message", "The download could not be made.");
            return mapping.findForward("justMessage");
        } finally {
            QueryProfiler.profile("specimenList", startTime);
            DBUtil.close(connection, this, dbMethodName);
            DownloadLimiter.release(loggedIn);
        }
    }

    private static final java.security.SecureRandom RANDOM = new java.security.SecureRandom();

    /** 32 hex characters (128 random bits). */
    public static String randomToken() {
        byte[] bytes = new byte[16];
        RANDOM.nextBytes(bytes);
        StringBuilder sb = new StringBuilder(32);
        for (byte b : bytes) sb.append(String.format("%02x", b));
        return sb.toString();
    }

    private void writeFile(ArrayList<String> codes, String fullPath, Connection connection) throws SQLException {
        StringBuilder dataBuffer = new StringBuilder();
        dataBuffer.append(Specimen.getDataHeader()).append("\n");
        int count = 0;
        for (String code : codes) {
            ++count;
            Specimen specimen = Specimen.getShallowInstance(code, connection);
            dataBuffer.append(specimen.getData(connection)).append("\n");
            if (count % 1000 == 0) {
                LogMgr.appendFile(fullPath, dataBuffer.toString());
                dataBuffer = new StringBuilder();
            }
        }
        LogMgr.appendFile(fullPath, dataBuffer.toString());
    }
}
