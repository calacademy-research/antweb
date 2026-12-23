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
 * (administrators: no cap). A login is needed (Brian Fisher, 23 Dec 2026: "Downloads need a login again"; for one
 * day, 2026-12-22, a visitor got the file): a visitor's request is answered with a redirect to the log-in page, which
 * says why and returns to the taxon page (DownloadLogin.forTaxon), before anything is read or written. Files are
 * written under a temporary name and moved into place when complete. Files older than a day are removed here, at
 * each request, at start-up and every night (DownloadFiles.cleanUp, bin/clearDisk.py). The file is fetched by its
 * address only by the login that made it or an administrator (DownloadFileFilter). A place page gives only the
 * specimens collected in that place (SpecimenDb.getDownloadFromWhere); before, it gave every specimen, worldwide, of
 * the names on the place's list.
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
        // Specimen records: a login first (23 Dec 2026). A visitor gets the log-in page, never a file or a message of
        // the action.
        ActionForward loginFirst = DownloadLogin.forTaxon(request); if (loginFirst != null) return loginFirst;
        Login accessLogin = LoginMgr.getAccessLogin(request);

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

        File dir = new File(AntwebProps.getDocRoot() + DIR);
        String fileName = DownloadLimits.taxonFileName(new java.text.SimpleDateFormat("yyyyMMdd-HHmmss").format(new Date()),
            accessLogin.getId(), overview.getName(), taxonName,
            randomToken());  // not guessable, and two requests in one second no longer share a file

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
            int cap = DownloadLogin.cap(accessLogin);   // 5,000; administrators none (a visitor did not get here)
            ArrayList<String> codes = specimenDb.getDownloadSpecimenCodes(overview, taxon.getFamily(), taxon.getSubfamily(), taxon.getGenus(), species, subspecies, cap);

            new Utility().createDirectory(DIR);
            // generated files older than a day, and any file a visitor's download left (DownloadFiles)
            DownloadFiles.cleanUp(new File(AntwebProps.getDocRoot()), System.currentTimeMillis());
            // Written under another name and moved into place when complete: no request serves half a file.
            File temp = new File(dir, DownloadLimits.tempFileName(fileName, randomToken()).substring(1));
            File target = new File(dir, fileName.substring(1));
            try {
                writeFile(codes, temp.getPath(), connection);
                try {
                    java.nio.file.Files.move(temp.toPath(), target.toPath(), java.nio.file.StandardCopyOption.ATOMIC_MOVE,
                        java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                } catch (java.nio.file.AtomicMoveNotSupportedException e) {
                    java.nio.file.Files.move(temp.toPath(), target.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                }
            } catch (IOException e) {
                s_log.error("execute() file not made:" + fileName + " e:" + e);
                request.setAttribute("message", "The download could not be made.");
                return mapping.findForward("justMessage");
            } finally {
                if (temp.exists()) temp.delete();   // a write that failed leaves nothing behind
            }

            String message = linkMessage(fileName);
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
        }
    }

    /** The answer of the box: the link to the file. */
    private static String linkMessage(String fileName) {
        String url = AntwebProps.getDomainApp() + DIR + fileName;
        return "<li><a href=\"" + Html.escAttr(url) + "\" target=\"new\">Download the tab-delimited file</a></li>";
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
