package org.calacademy.antweb.util;

import java.io.IOException;
import java.sql.Connection;
import java.util.LinkedHashMap;
import java.util.Map;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import javax.sql.DataSource;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.apache.struts.action.ActionForm;
import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionMapping;

import com.google.gson.Gson;

import org.calacademy.antweb.AntwebAction;
import org.calacademy.antweb.Login;

/**
 * /feedback.do (Brian Fisher, 2026-12-19): POST, anyone, from the Feedback button of the tool pages
 * (common/feedbackButton.jsp): checks the answer (Feedback.Entry.problem), the human check (Turnstile), at most
 * Feedback.MAX_PER_HOUR an hour from one network, then stores it; answers JSON {"ok":true} or {"error":"..."}.
 * GET, admins only (Check.admin): the answers of a tab (tab=open, the default: New and In progress; done; noaction;
 * all), the newest 500, with who sent each and its status (util/feedback.jsp, feedback-body.jsp).
 * Since 2026-12-29 (D-743): an answer with verdict "err" is a report of something amiss (FeedbackReports): kept with
 * the upload group of its record, and that group's curator is told by email. A curator (a login of an upload group
 * that is no administrator) gets the list and the status change for the reports of the own group only; everything
 * else below is the administrator's.
 * GET format=tsv, admins only: the open answers as tab-separated text and nothing else (Feedback.tsv), for the daily
 * review.
 * POST op=status, admins only (Check.admin; the form token is checked by SessionRequestFilter as for every POST of a
 * signed-in person): id, status, note, tab: sets the status of one answer (Feedback.setStatus), then redirects to
 * the list on the same tab at that row (POST, redirect, GET); admin.log. Never by GET.
 * Tests: FeedbackTest, FeedbackStatusTest, FeedbackStatusDbTest, tests/unit/test_feedback_management.py,
 * tests/e2e/test_feedback.py, tests/e2e/test_feedback_management.py, tests/e2e/expectations.json.
 */
public final class FeedbackAction extends AntwebAction {

    private static final Log s_log = LogFactory.getLog(FeedbackAction.class);
    /** Session attribute: what the last status change did, shown once on the list. */
    public static final String FLASH = "feedbackFlash";
    static final int SHOWN = 500;

    public ActionForward execute(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response)
        throws IOException, ServletException {
        response.setHeader("Cache-Control", "no-store");
        // A curator sees and closes the reports of something amiss of the own upload group (2026-12-29, D-743);
        // everything else of this page is the administrator's, as before.
        Login viewer = LoginMgr.getAccessLogin(request);
        boolean viewerIsAdmin = viewer != null && viewer.isAdmin();
        int curatorGroup = viewer != null && !viewerIsAdmin && viewer.isCurator() ? viewer.getGroupId() : 0;
        if (!HttpUtil.isPost(request)) {
            if (curatorGroup <= 0) {
                ActionForward c = Check.admin(request, mapping); if (c != null) return c;
            }
            Connection connection = null;
            String name = DBUtil.getDbMethodName("FeedbackAction.list()");
            try {
                DataSource dataSource = getDataSource(request, "conPool");
                connection = DBUtil.getConnection(dataSource, name);
                if ("tsv".equals(request.getParameter("format"))) {
                    if (curatorGroup > 0) {   // the export is the administrator's: a curator is turned away as before
                        ActionForward c = Check.admin(request, mapping); if (c != null) return c;
                        return null;
                    }
                    String text = Feedback.tsv(Feedback.list(connection, "open", SHOWN));
                    response.setContentType("text/plain;charset=UTF-8");
                    response.setHeader("X-Content-Type-Options", "nosniff");
                    response.getWriter().write(text);
                    return null;
                }
                String tab = Feedback.tabOf(request.getParameter("tab"));
                request.setAttribute("feedbackTab", tab);
                if (curatorGroup > 0) {
                    request.setAttribute("feedback", Feedback.listOfGroup(connection, tab, curatorGroup, SHOWN));
                    request.setAttribute("feedbackCounts", Feedback.countsOfGroup(connection, curatorGroup));
                    request.setAttribute("feedbackOfGroup", FeedbackReports.groupName(String.valueOf(curatorGroup)));
                } else {
                    request.setAttribute("feedback", Feedback.list(connection, tab, SHOWN));
                    request.setAttribute("feedbackCounts", Feedback.counts(connection));
                }
                Object flash = request.getSession().getAttribute(FLASH);
                if (flash != null) {
                    request.getSession().removeAttribute(FLASH);
                    request.setAttribute(FLASH, flash);
                }
            } catch (Exception e) {
                s_log.error("list e:" + e);
                request.setAttribute("feedbackError", "The answers could not be read: " + e.getMessage());
            } finally {
                DBUtil.close(connection, this, name);
            }
            return mapping.findForward("success");
        }
        if ("status".equals(request.getParameter("op"))) {
            // An administrator sets the status of one answer, a curator that of a report of the own group
            // (Feedback.setStatus checks the row). The form token was checked before this action ran.
            if (curatorGroup <= 0) {
                ActionForward c = Check.admin(request, mapping); if (c != null) return c;
            }
            Login admin = LoginMgr.getAccessLogin(request);
            int id = 0;
            try {
                id = Integer.parseInt(String.valueOf(request.getParameter("id")).trim());
            } catch (NumberFormatException e) {
                // 0: not found
            }
            String status = request.getParameter("status");
            String result;
            Connection connection = null;
            String name = DBUtil.getDbMethodName("FeedbackAction.status()");
            try {
                DataSource dataSource = getDataSource(request, "conPool");
                connection = DBUtil.getConnection(dataSource, name);
                String problem = Feedback.setStatus(connection, id, status, request.getParameter("note"), admin == null ? 0 : admin.getId(),
                    curatorGroup <= 0, curatorGroup);
                result = problem == null ? "Answer " + id + " is now " + Feedback.statusLabel(status) + "." : "Nothing changed: " + problem;
            } catch (Exception e) {
                s_log.error("status e:" + e);
                result = "Nothing changed: the status could not be saved just now.";
            } finally {
                DBUtil.close(connection, this, name);
            }
            LogMgr.appendLog("admin.log", DateUtil.getFormatDateTimeStr() + " feedback status by login:" + (admin == null ? 0 : admin.getId())
                + " answer:" + id + " status:" + (Feedback.isStatus(status) ? status : "unknown") + " result:" + result);
            request.getSession().setAttribute(FLASH, result);
            return new ActionForward("/feedback.do?tab=" + Feedback.tabOf(request.getParameter("tab")) + (id > 0 ? "#fb-" + id : ""), true);
        }
        Feedback.Entry entry = new Feedback.Entry(request.getParameter("verdict"), request.getParameter("comment"),
            request.getParameter("email"), request.getParameter("page"),
            request.getParameter("output"), request.getParameter("resultRank"),   // of the page the form was on: its view
            request.getParameter("pageRank"), request.getParameter("pageTaxon"),   // a taxon page: its taxon
            request.getParameter("pageCode"));                                     // a specimen page: its code
        String error = entry.problem();
        if (error == null) {
            Turnstile.Result bot = Turnstile.check(request);
            if (bot == Turnstile.Result.UNAVAILABLE) error = "The human check could not be verified just now. Please try again in a minute.";
            else if (bot != Turnstile.Result.PASSED) error = "Please complete the human check.";
        }
        if (error == null && !Feedback.allow(HttpUtil.getClientIpAddress(request), System.currentTimeMillis()))
            error = "Thank you, we have many answers from your network this hour. Please try again later.";
        if (error == null) {
            Connection connection = null;
            String name = DBUtil.getDbMethodName("FeedbackAction.save()");
            try {
                DataSource dataSource = getDataSource(request, "conPool");
                connection = DBUtil.getConnection(dataSource, name);
                Login login = LoginMgr.getLogin(request);
                if (FeedbackReports.REPORT.equals(entry.verdict)) {
                    // a report of something amiss: kept with the upload group of its record, then its curator is told
                    int group = FeedbackReports.groupOf(connection, entry.page);
                    int saved = Feedback.save(connection, entry, login == null ? 0 : login.getId(), group);
                    FeedbackReports.notifyNow(connection, saved, group, entry);
                } else {
                    Feedback.save(connection, entry, login == null ? 0 : login.getId());
                }
            } catch (Exception e) {
                s_log.error("save e:" + e);
                error = "Your answer could not be saved just now. Please try again later.";
            } finally {
                DBUtil.close(connection, this, name);
            }
        }
        Map<String, Object> out = new LinkedHashMap<>();
        if (error == null) out.put("ok", true); else out.put("error", error);
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write(new Gson().toJson(out));
        return null;
    }
}
