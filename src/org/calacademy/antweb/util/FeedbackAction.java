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
 * GET, admins only (Check.admin): the newest 500 answers with who sent each (util/feedback.jsp, feedback-body.jsp). Tests: FeedbackTest,
 * tests/e2e/test_feedback.py, tests/e2e/expectations.json.
 */
public final class FeedbackAction extends AntwebAction {

    private static final Log s_log = LogFactory.getLog(FeedbackAction.class);

    public ActionForward execute(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response)
        throws IOException, ServletException {
        response.setHeader("Cache-Control", "no-store");
        if (!HttpUtil.isPost(request)) {
            ActionForward c = Check.admin(request, mapping); if (c != null) return c;
            Connection connection = null;
            String name = DBUtil.getDbMethodName("FeedbackAction.list()");
            try {
                DataSource dataSource = getDataSource(request, "conPool");
                connection = DBUtil.getConnection(dataSource, name);
                request.setAttribute("feedback", Feedback.recent(connection, 500));
            } catch (Exception e) {
                s_log.error("list e:" + e);
                request.setAttribute("feedbackError", "The answers could not be read: " + e.getMessage());
            } finally {
                DBUtil.close(connection, this, name);
            }
            return mapping.findForward("success");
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
                Feedback.save(connection, entry, login == null ? 0 : login.getId());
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
