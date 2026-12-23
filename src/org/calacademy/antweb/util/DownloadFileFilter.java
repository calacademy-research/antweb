package org.calacademy.antweb.util;

import java.io.IOException;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.calacademy.antweb.Login;

/**
 * A generated download file is fetched only by the login that made it, or by an administrator (Brian Fisher, 23 Dec
 * 2026). Mapped in web.xml to /web/data/specimenData/* and /web/data/search/*, the two folders the downloads write
 * files into and link by address (DownloadFiles): every request for anything there passes here before Tomcat serves
 * the file (Caddy serves no file itself; it sends *.txt on to Tomcat).
 *
 *   - a visitor (no login, or the login without an account of "Browse"): a redirect to the log-in page of a
 *     download (DownloadLogin: one sentence, and back to the page the link was on);
 *   - a logged-in user who is not the maker named in the file's name (DownloadFiles.mayFetch), also for a visitor's
 *     or half-written file: 403 with one plain line;
 *   - the maker and administrators: the file, marked not to be kept by any cache on the way; a .txt of the taxon
 *     folder that no login made (a cached page of a taxon in a place, not personal): any logged-in user.
 *
 * The links of the pages are unchanged, so they keep working for the maker. Tests:
 * tests/unit/test_downloads_need_login.py, tests/e2e/test_downloads_need_login.py, DownloadFilesTest.
 */
public class DownloadFileFilter implements Filter {

    @Override
    public void doFilter(ServletRequest req, ServletResponse res, FilterChain chain) throws IOException, ServletException {
        HttpServletRequest request = (HttpServletRequest) req;
        HttpServletResponse response = (HttpServletResponse) res;
        response.setHeader("Cache-Control", "private, no-store");

        Login login = LoginMgr.getAccessLogin(request);
        if (!DownloadLogin.hasAccount(login)) {
            response.sendRedirect(request.getContextPath() + DownloadLogin.fileLoginPath(request));
            return;
        }

        String path = request.getServletPath();
        if (request.getPathInfo() != null) path = (path == null ? "" : path) + request.getPathInfo();
        if (path == null) path = "";
        String dir = path.startsWith(DownloadFiles.TAXON_DIR + "/") ? DownloadFiles.TAXON_DIR
            : path.startsWith(DownloadFiles.SEARCH_DIR + "/") ? DownloadFiles.SEARCH_DIR : null;
        String name = dir == null ? null : path.substring(dir.length() + 1);
        if (!DownloadFiles.mayFetch(dir, name, login.getId(), Boolean.TRUE.equals(login.isAdmin()))) {
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            response.setContentType("text/plain;charset=UTF-8");
            response.getWriter().write(DownloadFiles.REFUSED);
            return;
        }
        response.setHeader("X-Content-Type-Options", "nosniff");
        chain.doFilter(req, res);
    }
}
