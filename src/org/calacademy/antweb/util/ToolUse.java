package org.calacademy.antweb.util;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

import jakarta.servlet.http.HttpServletRequest;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;

/**
 * Usage count per results tool (Brian Fisher, 2026-12-18: "I wonder if anyone uses the field guide"; the request logs
 * cannot tell people from crawlers that pass as browsers). Each use of a tool writes one line to web/log/toolUse.txt
 * (on the host, kept across rebuilds): date, tool, "signed in" or "visitor". Crawlers (bot user agents, scripts, no
 * user agent) are left out. The admin page toolUse.do (ToolUseAction, util/toolUse.jsp) sums the lines by week,
 * newest first. Called from SessionRequestFilter for every request; never throws. Test: ToolUseTest.
 */
public final class ToolUse {

    private static final Log s_log = LogFactory.getLog(ToolUse.class);

    public static final String FILE = "toolUse.txt";

    private ToolUse() {
    }

    /** The tool a request uses, or null when it is no results tool. path: the servlet path (/advancedSearch.do). */
    public static String tool(String path, String output) {
        if (path == null) return null;
        switch (path) {
            case "/advancedSearch.do":
                if ("viewImages".equals(output)) return "View images";
                if ("compareImages".equals(output)) return "Compare images";
                if ("mapSpecimen".equals(output) || "mapLocality".equals(output)) return "Map (search)";
                if ("fieldGuide".equals(output)) return "Field guide";   // views of a search since 2026-12-21
                if ("download".equals(output)) return "Download";
                return "List (search)";
            case "/getComparison.do": return "Old compare";
            case "/fieldGuide.do":
            case "/fieldGuideResults.do": return "Field guide";
            case "/bigMap.do":
            case "/mapComparison.do": return "Map";
            case "/getSearchList.do": return "Download";
            default: return null;
        }
    }

    private static final String[] CRAWLER_WORDS = {"bot", "crawl", "spider", "slurp", "python", "curl", "wget", "java/",
        "go-http", "httpclient", "okhttp", "scrapy", "headless", "fetch", "monitor", "zabbix"};

    /** A user agent that is not a person's browser. */
    public static boolean isCrawler(String userAgent) {
        if (userAgent == null || userAgent.trim().isEmpty()) return true;
        String ua = userAgent.toLowerCase(Locale.ROOT);
        for (String w : CRAWLER_WORDS) if (ua.contains(w)) return true;
        return !ua.contains("mozilla");
    }

    /** One use is the first look (review of #489): not a later page, a re-sort, or a map opened from a View images row. */
    public static boolean firstLook(String page, String sorted, String from) {
        if (page != null && !page.trim().isEmpty() && !"1".equals(page.trim())) return false;
        if (sorted != null && !sorted.trim().isEmpty()) return false;
        return from == null || from.trim().isEmpty();
    }

    /** Writes the line for this request, if it is a tool used by a person. Never throws. */
    public static void record(HttpServletRequest request) {
        try {
            // the path first: a parameter is read (which parses a POST body) only on the search page, and only after
            // SessionRequestFilter's setUtf8 (review of #489)
            String path = request.getServletPath();
            if (tool(path, null) == null) return;
            String tool = "/advancedSearch.do".equals(path) ? tool(path, request.getParameter("output")) : tool(path, null);
            if (!firstLook(request.getParameter("page"), request.getParameter("sorted"), request.getParameter("from"))) return;
            if (tool == null || isCrawler(request.getHeader("User-Agent"))) return;
            String who = LoginMgr.getAccessLogin(request) != null ? "signed in" : "visitor";
            LogMgr.appendWebLog(FILE, LocalDate.now() + "\t" + tool + "\t" + who);
        } catch (Exception e) {
            s_log.warn("record() e:" + e);
        }
    }

    /** Week (its Monday, yyyy-MM-dd), newest first, to tool to {visitors, signed in}. Lines that do not parse are skipped. */
    public static Map<String, Map<String, int[]>> byWeek(List<String> lines) {
        Map<String, Map<String, int[]>> weeks = new TreeMap<>(Collections.reverseOrder());
        for (String line : lines) {
            String[] f = line.split("\t");
            if (f.length != 3) continue;
            LocalDate d;
            try {
                d = LocalDate.parse(f[0].trim());
            } catch (Exception e) {
                continue;
            }
            String week = d.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).toString();
            int[] n = weeks.computeIfAbsent(week, k -> new TreeMap<>()).computeIfAbsent(f[1].trim(), k -> new int[2]);
            n["signed in".equals(f[2].trim()) ? 1 : 0]++;
        }
        return weeks;
    }

    /** The lines written so far (none when the file is missing). */
    public static List<String> lines() {
        try {
            File f = new File(LogMgr.getWebLogRoot(), FILE);
            return f.isFile() ? Files.readAllLines(f.toPath(), StandardCharsets.UTF_8) : Collections.emptyList();
        } catch (Exception e) {
            s_log.warn("lines() e:" + e);
            return Collections.emptyList();
        }
    }
}
