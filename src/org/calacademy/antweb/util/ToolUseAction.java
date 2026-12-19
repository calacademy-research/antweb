package org.calacademy.antweb.util;

import java.io.IOException;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.apache.struts.action.ActionForm;
import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionMapping;

import org.calacademy.antweb.AntwebAction;

/**
 * /toolUse.do: how often each results tool is used, by week (ToolUse; util/toolUse.jsp), admins only (Check.admin).
 * Read-only. Tests: ToolUseTest, tests/e2e/expectations.json.
 */
public final class ToolUseAction extends AntwebAction {

    public ActionForward execute(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response)
        throws IOException, ServletException {
        ActionForward c = Check.admin(request, mapping); if (c != null) return c;
        request.setAttribute("toolUseWeeks", ToolUse.byWeek(ToolUse.lines()));
        return mapping.findForward("success");
    }
}
