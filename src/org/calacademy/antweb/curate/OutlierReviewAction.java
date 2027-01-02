package org.calacademy.antweb.curate;

import java.sql.Connection;
import java.sql.SQLException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntFunction;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import javax.sql.DataSource;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.apache.struts.action.ActionForm;
import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionMapping;

import org.calacademy.antweb.AntwebAction;
import org.calacademy.antweb.Formatter;
import org.calacademy.antweb.Login;
import org.calacademy.antweb.home.OutlierAnswerDb;
import org.calacademy.antweb.home.OutlierReviewDb;
import org.calacademy.antweb.home.OutlierReviewDb.Filter;
import org.calacademy.antweb.home.OutlierReviewDb.Options;
import org.calacademy.antweb.home.OutlierReviewDb.Row;
import org.calacademy.antweb.home.OutlierSettingDb;
import org.calacademy.antweb.util.*;

/**
 * The curators' page "Possible distribution outliers" (possibleOutliers.do; Brian Fisher, proposal of 2026-12-11,
 * https://claude.ai/artifact/W3xNigJ7QtYHFFfwE1NQ4F): records far outside their species' other records, to check.
 * One row for a species at a place, the farthest first, with the specimens there, the distance to the nearest record
 * outside the group of places, a link to the species' map, and three answers: "Correct record", "Wrong
 * identification or place", "Not sure" (which leaves the place on the list), with an optional note.
 *
 * Who: curators see and answer for the records of their own upload group (a groupId parameter is ignored for them);
 * administrators see every group, with a group filter and the open places by group; near the top they also have
 * "Count again" and the link to the counts page distributionOutliers.do (adminHtml; the Curate page has one link, to
 * this page: Brian Fisher, 2026-12-23), also before the first count. Everyone reads when the list was last counted
 * (countedHtml). The data and the shown limit
 * (far records under the limit are held back: Brian, 2026-12-17, "start with the extreme"): home/OutlierReviewDb.
 * The list shows the first MAX_ROWS places; format=tsv downloads every one. Administrators also have
 * format=specimens: the specimen records of the filter's places, one line for each specimen (specimensTsv), to send
 * to a working group (Brian Fisher, 2026-12-23); no limit on the lines; a curator who asks for it gets the page.
 *
 * The limit is a setting (home/OutlierSettingDb, table outlier_setting; 1,000 km while nothing is stored). The page
 * says it to everyone; administrators change it with the form under that sentence (POST shownKm with the form token,
 * a whole number from 500 to 20,000; the change is written to admin.log), curators cannot.
 *
 * GET parameters (the filter): show (open, answered, all), groupId (administrators), bioregion, mainBioregion,
 * country, subfamily, genus, project, taxonName, minKm. A value is kept only when it is one of the stored values
 * (OutlierReviewDb.options); in SQL every value is a statement parameter.
 * POST (the form token is checked by SessionRequestFilter): taxonName, place, answer, note, and the filter to go back
 * to. The species and place must be a row of distribution_outlier, for a curator one of the curator's group within
 * the shown limit, and the place must be open (no answer, or "not sure"): an answered place is changed through Reopen
 * only. A refused POST changes nothing, shows one sentence and is written to admin.log like every answer. The
 * answer is saved (OutlierAnswerDb) and the page redirects to the same list (Post/Redirect/Get) with one sentence.
 *
 * "Wrong" also red-flags every specimen of that species at that place, of every upload group (specimen.flag = 'red',
 * the reason with who and when in specimen.issue), so they leave searches, counts and maps. A specimen that has a
 * flag or an issue text already is left as it is (the sentence after the answer says how many), and each specimen
 * flagged is recorded (table distribution_outlier_flagged), so Reopen clears exactly those. An upload writes the
 * group's specimens anew without the flag (for CAS the daily update), so each upload sets it again for every answer
 * "wrong" (SpecimenUpload.importSpecimens calls OutlierReviewDb.reapplyWrong); a specimen whose name or place was
 * corrected in the upload no longer matches and stays unflagged. An answered place has no answer form; the row says
 * the specimens stay red-flagged, also after later uploads, until their name or place is corrected or the answer is
 * reopened. Reopen (administrators, on an answered row) deletes the answer, so the place is open again, and takes
 * away the red flags that answer set (OutlierReviewDb.reopen). "Count again" reads no red-flagged specimen, so a
 * place answered "wrong" leaves the list at the next count; the list "Answered places" under it (answeredHtml) reads
 * the answers table itself and keeps every answered place with its Reopen (Brian Fisher, 2026-12-23).
 *
 * Tests: OutlierReviewActionTest and OutlierReviewDbTest (unit), tests/e2e/test_possible_outliers.py.
 */
public final class OutlierReviewAction extends AntwebAction {

    private static final Log s_log = LogFactory.getLog(OutlierReviewAction.class);

    /** The answer value of the Reopen button (administrators). */
    public static final String REOPEN = "reopen";

    public static final int MAX_ROWS = 500;
    /** Specimen codes shown for a place before "and N more". */
    public static final int CODES_SHOWN = 5;
    private static final String FLASH = "possibleOutliersFlash";
    static final String PATH = "/possibleOutliers.do";
    /** The administrators' counts page (OutlierCountsAction) and the data job behind "Count again". */
    public static final String COUNTS_PATH = "/distributionOutliers.do";
    public static final String COUNT_AGAIN = "/utilData.do?action=distributionOutliers";

    public static final String HELP = ReportHelp.box(
        "Records that lie far outside the other records of their species. Each row is one species at one place, the farthest "
            + "first. Curators see the records of their own upload group. Administrators see every group.",
        "A record far outside a species' range is often a wrong identification or a wrong locality. It puts a wrong dot on "
            + "the species' map and a wrong name on a country's list. Some are real: a new record, or an introduction.",
        "Look at the specimen and its label, and at the species' map. Then answer. \"Correct record\": the species was "
            + "collected there. \"Wrong identification or place\": the specimens there are red-flagged, so they leave searches, "
            + "counts and maps; correct the data where it comes from (TaxonWorks for CAS, your upload file for other "
            + "collections) and upload again. \"Not sure\": the row stays on the list. A note is optional. "
            + "\"Download\" gives the whole list as a tab-separated file (opens in Excel).");

    public ActionForward execute(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
        ActionForward a = Check.initLogin(request, mapping); if (a != null) return a;
        ActionForward c = Check.curator(request, mapping); if (c != null) return c;

        Login accessLogin = LoginMgr.getAccessLogin(request);
        boolean isAdmin = LoginMgr.isAdmin(accessLogin);
        int groupId = RedFlagsAction.groupId(isAdmin, accessLogin == null ? null : accessLogin.getGroup(), request.getParameter("groupId"));
        boolean tsv = "tsv".equals(request.getParameter("format"));
        boolean post = HttpUtil.isPost(request) && request.getParameter("answer") != null;
        boolean limitPost = HttpUtil.isPost(request) && !post && request.getParameter("shownKm") != null;

        Connection connection = null;
        String dbMethodName = DBUtil.getDbMethodName("OutlierReviewAction.execute()");
        try {
            DataSource dataSource = getDataSource(request, "conPool");
            connection = DBUtil.getConnection(dataSource, dbMethodName);
            OutlierSettingDb settings = new OutlierSettingDb(connection);
            int shownKm = settings.shownKm();
            OutlierReviewDb db = new OutlierReviewDb(connection, shownKm);

            Filter filter = new Filter();
            filter.shownKm = shownKm;
            filter.groupId = Math.max(groupId, 0);
            Options options = new Options();
            if (groupId >= 0 && db.ready()) {
                options = db.options(isAdmin ? 0 : groupId, db.mainBioregions());
                String taxonName = cleanText(request.getParameter("taxonName"));
                // from the yellow dot of a map (drawMap.js, "Review"): the species of that specimen
                String ofCode = taxonName == null || taxonName.isEmpty() ? db.speciesOfCode(cleanText(request.getParameter("code"))) : null;
                if (ofCode != null) taxonName = ofCode;
                clean(filter, options, request.getParameter("show"), request.getParameter("bioregion"), request.getParameter("mainBioregion"),
                    request.getParameter("country"), request.getParameter("subfamily"), request.getParameter("genus"),
                    request.getParameter("project"), db.hasSpecies(taxonName) ? taxonName : null, request.getParameter("minKm"));
            }

            if (limitPost) {
                // administrators: the shown limit (the form under the limit sentence)
                Integer km = OutlierSettingDb.cleanLimit(request.getParameter("shownKm"));
                filter.taxonName = db.hasSpecies(cleanText(request.getParameter("filterTaxonName"))) ? cleanText(request.getParameter("filterTaxonName")) : null;
                String sentence = limitSentence(isAdmin, shownKm, km);
                if (isAdmin && km != null) {
                    settings.set(OutlierSettingDb.SHOWN_KM, String.valueOf(km), accessLogin.getName() + " (id " + accessLogin.getId() + ")");
                    filter.shownKm = km;
                }
                LogMgr.appendLog("admin.log", "possibleOutliers limit by " + accessLogin.getName() + " (id " + accessLogin.getId()
                    + "), asked " + oneLine(request.getParameter("shownKm")) + " km: " + sentence, true);
                request.getSession().setAttribute(FLASH, sentence);
                return new ActionForward(PATH + query(filter, isAdmin, null), true);
            }

            if (post) {
                String taxonName = request.getParameter("taxonName");
                String place = request.getParameter("place");
                String answer = request.getParameter("answer");
                // the filter to go back to: the species of the answer is not the species filter
                filter.taxonName = db.hasSpecies(cleanText(request.getParameter("filterTaxonName"))) ? cleanText(request.getParameter("filterTaxonName")) : null;
                String allIn = cleanText(request.getParameter(ALL_IN_COUNTRY));
                if (allIn != null && !allIn.isEmpty()) {
                    // one answer for the species in a whole country: only "Correct record" (OutlierReviewDb.answerCountry)
                    taxonName = cleanText(taxonName);
                    int places = OutlierAnswerDb.CORRECT.equals(answer) && groupId >= 0 && db.hasSpecies(taxonName)
                        ? db.answerCountry(isAdmin, filter, taxonName, allIn, request.getParameter("note"), accessLogin.getId(), accessLogin.getName()) : 0;
                    String said = countrySentence(places, taxonName, allIn);
                    LogMgr.appendLog("admin.log", "possibleOutliers " + oneLine(answer) + " for a whole country by " + accessLogin.getName()
                        + " (id " + accessLogin.getId() + ") for " + oneLine(taxonName) + " in " + oneLine(allIn) + ": " + said, true);
                    request.getSession().setAttribute(FLASH, said);
                    return new ActionForward(PATH + query(filter, isAdmin, null), true);
                }
                OutlierReviewDb.Result result = new OutlierReviewDb.Result();
                if (REOPEN.equals(answer)) result.saved = isAdmin && db.reopen(true, taxonName, place);
                else if (groupId >= 0) result = db.answer(isAdmin, groupId, taxonName, place, answer, request.getParameter("note"), accessLogin.getId(), accessLogin.getName());
                String sentence = resultSentence(result, taxonName, answer);
                LogMgr.appendLog("admin.log", "possibleOutliers " + oneLine(answer) + " by " + accessLogin.getName() + " (id " + accessLogin.getId()
                    + ") for " + oneLine(taxonName) + " at " + oneLine(place) + ": " + sentence, true);
                request.getSession().setAttribute(FLASH, sentence);
                return new ActionForward(PATH + query(filter, isAdmin, null), true);
            }

            if (specimensAsked(isAdmin, request.getParameter("format"))) {
                // administrators: every specimen of the filter's places, no limit on the lines
                response.setContentType("text/tab-separated-values;charset=UTF-8");
                response.setHeader("Content-disposition", "attachment; filename=antweb-outlier-specimens"
                    + (filter.bioregion != null && filter.bioregion.matches("[A-Za-z]{1,40}") ? "-" + filter.bioregion : "")
                    + (filter.groupId > 0 ? "-group" + filter.groupId : "") + ".tsv");
                response.getWriter().write(specimensTsv(db.specimens(filter), NameUpdatesAction::groupName, AntwebProps.getDomainApp()));
                return null;
            }

            if (tsv) {
                List<Row> rows = groupId < 0 ? new ArrayList<>() : db.rows(filter, 0);
                response.setContentType("text/tab-separated-values;charset=UTF-8");
                response.setHeader("Content-disposition", "attachment; filename=antweb-possible-outliers"
                    + (filter.groupId > 0 ? "-group" + filter.groupId : "") + ".tsv");
                response.getWriter().write(tsv(rows, OutlierReviewAction::loginName));
                return null;
            }

            StringBuilder html = new StringBuilder();
            Object flash = request.getSession().getAttribute(FLASH);
            if (flash != null) {
                request.getSession().removeAttribute(FLASH);
                html.append("<p class=\"aw-warn\" id=\"possible-outliers-flash\"><b>").append(Html.esc(flash.toString())).append("</b></p>");
            }
            html.append(HELP);
            if (new OutlierAnswerDb(connection).oldShapeWithRows()) html.append(oldShapeHtml());
            if (groupId < 0) {
                html.append("<div class=\"aw-card\" id=\"possible-outliers-report\"><p>Your login has no upload group, so there are no records to list.</p></div>");
            } else if (!db.ready()) {
                html.append("<div class=\"aw-card\" id=\"possible-outliers-report\"><p id=\"possible-outliers-not-counted\">The distribution "
                    + "outliers have not been counted on this server yet." + (isAdmin ? " \"Count again\" counts them." : "") + "</p>"
                    + (isAdmin ? adminHtml() : "") + "</div>");
            } else {
                Filter open = filter.copy();
                open.show = OutlierReviewDb.OPEN;
                OutlierReviewDb.Counts openCounts = db.counts(open);
                OutlierReviewDb.Counts listed = OutlierReviewDb.OPEN.equals(filter.show) ? openCounts : db.counts(filter);
                html.append(countedHtml(db.lastCounted()));
                if (isAdmin) html.append(adminHtml());
                html.append(limitHtml(shownKm, db.heldBack(filter.groupId)));
                if (isAdmin) html.append(limitForm(filter, Csrf.field(request)));
                Map<Integer, Integer> openByGroup = isAdmin ? db.openByGroup() : new LinkedHashMap<>();
                html.append(filterForm(isAdmin, filter, options, openByGroup));
                html.append("<div class=\"aw-card\" id=\"possible-outliers-report\">");
                html.append(countsHtml(openCounts.places, openCounts.specimens));
                if (isAdmin) html.append(groupsHtml(openByGroup));
                List<Row> shownRows = db.rows(filter, MAX_ROWS);
                html.append(countryForms(shownRows, filter, isAdmin, Csrf.field(request)));
                html.append(rowsHtml(shownRows, listed.places, isAdmin, filter, Csrf.field(request), OutlierReviewAction::loginName));
                html.append("</div>");
            }
            // every answered place, also one that left the list at a recount: Reopen stays reachable (also before a count)
            if (groupId >= 0) {
                html.append(answeredHtml(db.answered(filter.groupId), isAdmin, filter, Csrf.field(request), OutlierReviewAction::loginName));
            }
            request.setAttribute("html", html.toString());
        } catch (SQLException | java.io.IOException e) {
            s_log.error("execute() e:" + e);
            request.setAttribute("message", "The possible distribution outliers could not be read. Please try again later.");
            return mapping.findForward("message");
        } finally {
            DBUtil.close(connection, this, dbMethodName);
        }
        return mapping.findForward("success");
    }

    /** The name of who answered, as the page shows it; "login N" when the login is gone. */
    static String loginName(int loginId) {
        try {
            Login login = LoginMgr.getLogin(loginId);
            if (login != null && login.getName() != null && !login.getName().isEmpty()) return login.getName();
        } catch (RuntimeException e) {
            // not loaded
        }
        return "login " + loginId;
    }

    // ------------------------------------------------------------------------------------------- parameters

    /** A text parameter: trimmed, at most 128 characters (the columns' length), else null. */
    public static String cleanText(String value) {
        if (value == null || value.isBlank()) return null;
        String t = value.trim();
        return t.length() <= 128 ? t : null;
    }

    /** The value when it is one of the stored values, else null (no filter). */
    public static String pick(String value, List<String> stored) {
        String t = cleanText(value);
        return t != null && stored != null && stored.contains(t) ? t : null;
    }

    /** open (also for anything else), answered or all. */
    public static String cleanShow(String show) {
        if (OutlierReviewDb.ANSWERED.equals(show) || OutlierReviewDb.ALL.equals(show)) return show;
        return OutlierReviewDb.OPEN;
    }

    /** The least distance asked for, with the constant as the shown limit. */
    public static int cleanMinKm(String minKm) {
        return cleanMinKm(minKm, OutlierReviewDb.SHOWN_KM);
    }

    /** The least distance asked for: a whole number of km, never below the shown limit; anything else is the limit. */
    public static int cleanMinKm(String minKm, int shownKm) {
        if (minKm == null) return shownKm;
        try {
            String digits = minKm.trim().replace(",", "");
            if (!digits.matches("[0-9]{1,6}")) return shownKm;
            return Math.max(shownKm, Integer.parseInt(digits));
        } catch (NumberFormatException e) {
            return shownKm;
        }
    }

    /**
     * Sets the filter from the request's values: each kept only when the options hold it. taxonName is checked by the
     * caller. The least distance is measured against the filter's shown limit (f.shownKm, set before).
     */
    public static void clean(Filter f, Options o, String show, String bioregion, String mainBioregion, String country, String subfamily,
                             String genus, String project, String taxonName, String minKm) {
        f.show = cleanShow(show);
        f.bioregion = pick(bioregion, o.bioregions);
        f.mainBioregion = pick(mainBioregion, o.mainBioregions);
        f.country = pick(country, o.countries);
        f.subfamily = pick(subfamily, o.subfamilies);
        f.genus = pick(genus, o.genera);
        f.project = pick(project, o.projects);
        f.taxonName = taxonName;
        f.minKm = cleanMinKm(minKm, f.shownKm);
    }

    /** A request value for a log line: one line, at most 200 characters (a line break in it would forge a log entry). */
    static String oneLine(String s) {
        if (s == null) return "";
        String t = s.replaceAll("[\\r\\n\\t]+", " ");
        return t.length() > 200 ? t.substring(0, 200) : t;
    }

    /** The filter as request parameters, the defaults left out; groupId only for an administrator. */
    static Map<String, String> params(Filter f, boolean isAdmin) {
        Map<String, String> p = new LinkedHashMap<>();
        if (!OutlierReviewDb.OPEN.equals(f.show)) p.put("show", f.show);
        if (isAdmin && f.groupId > 0) p.put("groupId", String.valueOf(f.groupId));
        if (f.bioregion != null) p.put("bioregion", f.bioregion);
        if (f.mainBioregion != null) p.put("mainBioregion", f.mainBioregion);
        if (f.country != null) p.put("country", f.country);
        if (f.subfamily != null) p.put("subfamily", f.subfamily);
        if (f.genus != null) p.put("genus", f.genus);
        if (f.project != null) p.put("project", f.project);
        if (f.taxonName != null) p.put("taxonName", f.taxonName);
        if (f.minKm > f.shownKm) p.put("minKm", String.valueOf(f.minKm));
        return p;
    }

    /** The filter as a query string ("" or "?a=b&c=d", each value URL-encoded), with one more parameter when extra is not null. */
    public static String query(Filter f, boolean isAdmin, String extra) {
        StringBuilder b = new StringBuilder();
        if (extra != null) b.append(extra);
        for (Map.Entry<String, String> e : params(f, isAdmin).entrySet()) {
            b.append(b.length() == 0 ? "" : "&").append(e.getKey()).append('=').append(Html.url(e.getValue()));
        }
        return b.length() == 0 ? "" : "?" + b;
    }

    // ------------------------------------------------------------------------------------------- words

    private static String capital(String s) {
        return s == null || s.isEmpty() ? "" : s.substring(0, 1).toUpperCase(java.util.Locale.ROOT) + s.substring(1);
    }

    /** The species as a person reads it, escaped, the genus and species words in italics: "<i>Pheidole megacephala</i>". */
    public static String speciesHtml(String taxonName) {
        return SciName.name(Html.esc(OutlierCountsAction.speciesName(taxonName)));
    }

    static String answerWords(String answer) {
        if (OutlierAnswerDb.CORRECT.equals(answer)) return "Correct record";
        if (OutlierAnswerDb.WRONG.equals(answer)) return "Wrong identification or place";
        if (OutlierAnswerDb.UNSURE.equals(answer)) return "Not sure";
        return answer == null ? "" : answer;
    }

    /** The POST field of one answer for a species in a whole country: the country's name. */
    public static final String ALL_IN_COUNTRY = "allInCountry";

    /** The sentence shown after an answer for a whole country. */
    public static String countrySentence(int places, String taxonName, String country) {
        if (places <= 0) return "Nothing changed: no open place of that species in " + country + " is on your list.";
        return "Saved for " + OutlierCountsAction.speciesName(taxonName) + ": correct record at " + Formatter.commaFormat(places)
            + (places == 1 ? " place" : " places") + " in " + country + ".";
    }

    /**
     * With the species filter set: for each country where the species has two or more open places among the rows, one
     * form that answers "Correct record" for every open place of the species in that country (Brian Fisher, 1 Jan 2027).
     * Nothing without a species filter, and nothing for a country with one open place (its own row has the button).
     */
    public static String countryForms(List<Row> rows, Filter f, boolean isAdmin, String csrfField) {
        if (f == null || f.taxonName == null || f.taxonName.isEmpty() || rows == null) return "";
        Map<String, Integer> open = new java.util.TreeMap<>();
        for (Row r : rows) {
            if (r.isOpen() && f.taxonName.equals(r.taxonName) && r.country != null && !r.country.isEmpty()) open.merge(r.country, 1, Integer::sum);
        }
        StringBuilder b = new StringBuilder();
        String domainApp = AntwebProps.getDomainApp();
        for (Map.Entry<String, Integer> e : open.entrySet()) {
            if (e.getValue() < 2) continue;
            b.append("<form method=\"post\" action=\"").append(domainApp).append(PATH).append("\" class=\"aw-form outlier-answer-country\">")
             .append(csrfField).append(filterFields(f, isAdmin))
             .append("<input type=\"hidden\" name=\"taxonName\" value=\"").append(Html.escAttr(f.taxonName)).append("\">")
             .append("<input type=\"hidden\" name=\"").append(ALL_IN_COUNTRY).append("\" value=\"").append(Html.escAttr(e.getKey())).append("\">")
             .append("<label>Note <input type=\"text\" name=\"note\" maxlength=\"" + OutlierAnswerDb.NOTE_MAX + "\" size=\"40\"></label> ")
             .append("<button type=\"submit\" name=\"answer\" value=\"").append(OutlierAnswerDb.CORRECT).append("\">Correct record for all ")
             .append(rows.size() >= MAX_ROWS ? "" : Formatter.commaFormat(e.getValue()) + " ").append("open places in ").append(Html.esc(e.getKey())).append("</button></form>");
        }
        if (b.length() == 0) return "";
        return "<div id=\"possible-outliers-country\"><p>One answer for " + Html.esc(OutlierCountsAction.speciesName(f.taxonName))
            + " in a whole country (each place gets its own answer, and an administrator can reopen each):</p>" + b + "</div>";
    }

    /** The sentence shown after an answer. */
    public static String resultSentence(OutlierReviewDb.Result result, String taxonName, String answer) {
        if (result != null && !result.saved && OutlierReviewDb.OLD_SHAPE.equals(result.refused)) {
            return "Nothing changed: the answers table on this server has an old shape. An administrator must look at it.";
        }
        if (result != null && !result.saved && OutlierReviewDb.ANSWERED_ALREADY.equals(result.refused)) {
            return "Nothing changed: that place has an answer already. An administrator can reopen it.";
        }
        if (result == null || !result.saved) return "Nothing changed: that record is not on your list any more.";
        String species = OutlierCountsAction.speciesName(taxonName);
        if (OutlierAnswerDb.WRONG.equals(answer)) {
            return "Saved for " + species + ": wrong identification or place. " + Formatter.commaFormat(result.flagged)
                + (result.flagged == 1 ? " specimen was" : " specimens were") + " red-flagged."
                + (result.leftAsIs == 0 ? "" : " " + Formatter.commaFormat(result.leftAsIs) + (result.leftAsIs == 1
                    ? " specimen already had a flag or an issue and was left as it is."
                    : " specimens already had a flag or an issue and were left as they are."));
        }
        if (OutlierAnswerDb.UNSURE.equals(answer)) return "Saved for " + species + ": not sure. The record stays on the list.";
        if (REOPEN.equals(answer)) return "Reopened for " + species + ": the record is on the list again.";
        return "Saved for " + species + ": correct record.";
    }

    // ------------------------------------------------------------------------------------------- the page

    /** Shown while the answers table has the shape of part 1 and holds rows (OutlierAnswerDb.oldShape). */
    public static String oldShapeHtml() {
        return "<p class=\"aw-warn\" id=\"possible-outliers-old-answers\"><b>The answers table on this server has an old shape, so answers "
            + "cannot be saved or shown here yet. An administrator must look at it.</b></p>";
    }

    /** When the list was last counted (everyone reads it); "" when no row carries a time. */
    public static String countedHtml(java.util.Date counted) {
        if (counted == null) return "";
        return "<p id=\"possible-outliers-counted\">The list was last counted on "
            + new SimpleDateFormat("yyyy-MM-dd HH:mm").format(counted) + " (server time).</p>";
    }

    /**
     * Administrators only (Brian Fisher, 2026-12-23: one link on the Curate page, the administrators' controls on this
     * page): "Count again", the same link as on distributionOutliers.do (utilData.do?action=distributionOutliers, which
     * asks to confirm before it starts the count), and the link to the counts page. A curator never gets this.
     */
    public static String adminHtml() {
        String domainApp = AntwebProps.getDomainApp();
        return "<div class=\"aw-actions\" id=\"possible-outliers-admin\"><a class=\"aw-btn\" id=\"outliers-count-again\" href=\"" + domainApp + COUNT_AGAIN
            + "\">Count again</a> <a id=\"possible-outliers-counts-link\" href=\"" + domainApp + COUNTS_PATH
            + "\">Counts by reason, subfamily and upload group</a>"
            + " <span class=\"aw-note\">Administrators only. \"Count again\" asks you to confirm, then builds the list again from the "
            + "specimens as they are now (a background job).</span></div>";
    }

    /** The sentence of the shown limit (everyone reads it) and how many places wait below it. */
    public static String limitHtml(int shownKm, int heldBack) {
        return "<p id=\"possible-outliers-limit\">Records farther than " + Formatter.commaFormat(shownKm)
            + " km from the species&#39; other records are listed; the limit is lowered as the list is worked down."
            + " <span id=\"possible-outliers-held-back\">"
            + Formatter.commaFormat(heldBack) + "</span> open " + (heldBack == 1 ? "place is" : "places are")
            + " held back below the limit. A species' only specimen of a bioregion is always listed.</p>";
    }

    /** The filter as hidden fields of a POST form; the species filter travels as filterTaxonName (taxonName is the answer's own). */
    static String filterFields(Filter f, boolean isAdmin) {
        StringBuilder b = new StringBuilder();
        for (Map.Entry<String, String> e : params(f, isAdmin).entrySet()) {
            String name = "taxonName".equals(e.getKey()) ? "filterTaxonName" : e.getKey();
            b.append("<input type=\"hidden\" name=\"").append(name).append("\" value=\"").append(Html.escAttr(e.getValue())).append("\">");
        }
        return b.toString();
    }

    /**
     * Administrators: the form that changes the shown limit, with the form token and the filter to come back to.
     * @param csrfField the hidden field with the form token (Csrf.field), the same the answer forms carry
     */
    public static String limitForm(Filter f, String csrfField) {
        return "<form method=\"post\" action=\"" + AntwebProps.getDomainApp() + PATH + "\" class=\"aw-form\" id=\"possible-outliers-limit-form\">"
            + csrfField + filterFields(f, true)
            + "<label>Show records farther than <input type=\"number\" name=\"shownKm\" id=\"possible-outliers-limit-km\" min=\""
            + OutlierSettingDb.MIN_KM + "\" max=\"" + OutlierSettingDb.MAX_KM + "\" step=\"50\" required style=\"width:6em\" value=\"" + f.shownKm
            + "\"> km</label> <button type=\"submit\" id=\"possible-outliers-limit-save\">Save</button>"
            + " <span class=\"aw-note\">Administrators only. From " + Formatter.commaFormat(OutlierSettingDb.MIN_KM) + " to "
            + Formatter.commaFormat(OutlierSettingDb.MAX_KM) + " km; it holds for every curator at once.</span></form>";
    }

    /**
     * The sentence shown (and logged) after the limit form was sent.
     * @param km the limit asked for, cleaned (OutlierSettingDb.cleanLimit): null when it is no whole number within the bounds
     */
    public static String limitSentence(boolean isAdmin, int was, Integer km) {
        if (!isAdmin) return "Nothing changed: only an administrator sets the limit.";
        if (km == null) {
            return "Nothing changed: the limit must be a whole number from " + Formatter.commaFormat(OutlierSettingDb.MIN_KM) + " to "
                + Formatter.commaFormat(OutlierSettingDb.MAX_KM) + " km.";
        }
        return "Saved: records farther than " + Formatter.commaFormat(km) + " km from the species' other records are listed now (the limit was "
            + Formatter.commaFormat(was) + " km).";
    }

    public static String countsHtml(int openPlaces, int openSpecimens) {
        return "<p>Open with these filters: <b><span id=\"possible-outliers-open-places\">" + Formatter.commaFormat(openPlaces) + "</span></b> "
            + (openPlaces == 1 ? "place" : "places") + ", <span id=\"possible-outliers-open-specimens\">" + Formatter.commaFormat(openSpecimens)
            + "</span> " + (openSpecimens == 1 ? "specimen" : "specimens") + ".</p>";
    }

    /** Administrators: open places by upload group, each linked to the group's list. */
    public static String groupsHtml(Map<Integer, Integer> openByGroup) {
        if (openByGroup == null || openByGroup.isEmpty()) return "";
        String domainApp = AntwebProps.getDomainApp();
        StringBuilder b = new StringBuilder("<h2>Open places by upload group</h2><p>A place with specimens of two groups counts in both, "
            + "so the groups can add up to more than there are open places.</p><table class=\"aw-table\" id=\"possible-outliers-by-group\">"
            + "<tr><th>Upload group</th><th class=\"aw-num\">Open places</th></tr>");
        for (Map.Entry<Integer, Integer> e : openByGroup.entrySet()) {
            b.append("<tr><td><a href=\"").append(Html.escAttr(domainApp + PATH + "?groupId=" + e.getKey())).append("\">")
             .append(Html.esc(e.getKey() > 0 ? NameUpdatesAction.groupName(e.getKey()) : "(no group)")).append("</a></td><td class=\"aw-num\">")
             .append(Formatter.commaFormat(e.getValue())).append("</td></tr>");
        }
        return b.append("</table>").toString();
    }

    private static void select(StringBuilder b, String label, String name, String every, List<String> values, String chosen, boolean capital) {
        if (values.isEmpty()) return;
        b.append(Html.esc(label)).append(": <select name=\"").append(name).append("\" aria-label=\"").append(Html.escAttr(label))
         .append("\"><option value=\"\">").append(Html.esc(every)).append("</option>");
        for (String v : values) {
            b.append("<option value=\"").append(Html.escAttr(v)).append("\"").append(v.equals(chosen) ? " selected" : "").append(">")
             .append(Html.esc(capital ? capital(v) : v)).append("</option>");
        }
        b.append("</select> ");
    }

    public static String filterForm(boolean isAdmin, Filter f, Options o, Map<Integer, Integer> openByGroup) {
        String domainApp = AntwebProps.getDomainApp();
        StringBuilder b = new StringBuilder("<form method=\"get\" action=\"" + domainApp + PATH + "\" class=\"aw-card aw-row\" id=\"possible-outliers-filter\">");
        b.append("Show: <select name=\"show\" aria-label=\"Show\">");
        for (String show : new String[] {OutlierReviewDb.OPEN, OutlierReviewDb.ANSWERED, OutlierReviewDb.ALL}) {
            b.append("<option value=\"").append(show).append("\"").append(show.equals(f.show) ? " selected" : "").append(">").append(capital(show)).append("</option>");
        }
        b.append("</select> ");
        if (isAdmin) {
            b.append("Group: <select name=\"groupId\" aria-label=\"Group\"><option value=\"0\">All groups</option>");
            boolean chosenListed = false;
            for (Map.Entry<Integer, Integer> e : openByGroup.entrySet()) {
                if (e.getKey() <= 0) continue;
                if (e.getKey() == f.groupId) chosenListed = true;
                b.append("<option value=\"").append(e.getKey()).append("\"").append(e.getKey() == f.groupId ? " selected" : "").append(">")
                 .append(Html.esc(NameUpdatesAction.groupName(e.getKey()))).append(" (").append(Formatter.commaFormat(e.getValue())).append(")</option>");
            }
            if (f.groupId > 0 && !chosenListed) {     // a group with nothing open left is still the group shown
                b.append("<option value=\"").append(f.groupId).append("\" selected>").append(Html.esc(NameUpdatesAction.groupName(f.groupId))).append(" (0)</option>");
            }
            b.append("</select> ");
        }
        select(b, "Bioregion of the record", "bioregion", "Every bioregion", o.bioregions, f.bioregion, false);
        select(b, "Species mainly in", "mainBioregion", "Every bioregion", o.mainBioregions, f.mainBioregion, false);
        select(b, "Country", "country", "Every country", o.countries, f.country, false);
        select(b, "Subfamily", "subfamily", "Every subfamily", o.subfamilies, f.subfamily, true);
        select(b, "Genus", "genus", "Every genus", o.genera, f.genus, true);
        select(b, "Project", "project", "Every project", o.projects, f.project, false);
        b.append("At least <input type=\"number\" name=\"minKm\" aria-label=\"At least this many km\" min=\"").append(f.shownKm)
         .append("\" step=\"100\" style=\"width:6em\" value=\"").append(Math.max(f.minKm, f.shownKm)).append("\"> km ");
        if (f.taxonName != null) {
            b.append("<input type=\"hidden\" name=\"taxonName\" value=\"").append(Html.escAttr(f.taxonName)).append("\">");
        }
        b.append("<input type=\"submit\" value=\"Show\">");
        if (f.taxonName != null) {
            Filter every = f.copy();
            every.taxonName = null;
            b.append(" <span id=\"possible-outliers-species\">Only ").append(speciesHtml(f.taxonName)).append(". <a href=\"")
             .append(Html.escAttr(domainApp + PATH + query(every, isAdmin, null))).append("\">Show every species</a></span>");
        }
        return b.append("</form>").toString();
    }

    /**
     * The species' map of all AntWeb: bigMap.do with taxonName alone, as the Map tab of a taxon page links it
     * (common/taxonTabs.jsp). An address that names no place is about All AntWeb (OverviewMgr, 2026-12-21), so no
     * project or place parameter. Red-flagged specimens are not on the map.
     */
    public static String mapHref(String domainApp, String taxonName) {
        return domainApp + "/bigMap.do?taxonName=" + Html.url(taxonName);
    }

    private static String specimenLink(String domainApp, String code) {
        return "<a href=\"" + Html.escAttr(domainApp + "/specimen.do?code=" + Html.url(code)) + "\">" + Html.esc(code) + "</a>";
    }

    private static String coordinates(Row r) {
        return r.lat == null || r.lon == null ? "" : r.lat + ", " + r.lon;
    }

    private static String when(Row r) {
        return r.answered == null ? "" : new SimpleDateFormat("yyyy-MM-dd").format(r.answered);
    }

    /** The answer of a row: what, who and when, and the note. */
    private static String answerHtml(Row r, IntFunction<String> loginName) {
        if (r.answer == null) return "";
        StringBuilder b = new StringBuilder("<b>").append(Html.esc(answerWords(r.answer))).append("</b> (")
            .append(Html.esc(loginName.apply(r.answerLoginId))).append(", ").append(when(r)).append(")");
        if (r.note != null && !r.note.isEmpty()) b.append(": ").append(Html.esc(r.note));
        if (OutlierAnswerDb.WRONG.equals(r.answer)) b.append("<br>The specimens are red-flagged, also after later uploads, until their name or place is corrected or the answer is reopened.");
        return b.toString();
    }

    /** Reopen, for administrators, on an answered row: the answer is deleted and the place is open again. */
    private static String reopenHtml(Row r, String domainApp, String csrfField, String filterFields) {
        return "<form method=\"post\" action=\"" + domainApp + PATH + "\" class=\"aw-form outlier-reopen\">" + csrfField
            + "<input type=\"hidden\" name=\"taxonName\" value=\"" + Html.escAttr(r.taxonName) + "\">"
            + "<input type=\"hidden\" name=\"place\" value=\"" + Html.escAttr(r.place) + "\">" + filterFields
            + "<button type=\"submit\" name=\"answer\" value=\"" + REOPEN + "\">Reopen</button></form>";
    }

    /** The answer form of an open row: three buttons and a note, with the form token and the filter to come back to. */
    private static String formHtml(Row r, String domainApp, String csrfField, String filterFields) {
        return "<form method=\"post\" action=\"" + domainApp + PATH + "\" class=\"aw-form outlier-answer\">" + csrfField
            + "<input type=\"hidden\" name=\"taxonName\" value=\"" + Html.escAttr(r.taxonName) + "\">"
            + "<input type=\"hidden\" name=\"place\" value=\"" + Html.escAttr(r.place) + "\">" + filterFields
            + "<input type=\"text\" name=\"note\" maxlength=\"" + OutlierAnswerDb.NOTE_MAX + "\" placeholder=\"Note (optional)\" aria-label=\"Note\""
            + " value=\"" + (OutlierAnswerDb.UNSURE.equals(r.answer) ? Html.escAttr(r.note) : "") + "\"><br>"
            + "<button type=\"submit\" name=\"answer\" value=\"" + OutlierAnswerDb.CORRECT + "\">Correct record</button> "
            + "<button type=\"submit\" name=\"answer\" value=\"" + OutlierAnswerDb.WRONG + "\">Wrong identification or place</button> "
            + "<button type=\"submit\" name=\"answer\" value=\"" + OutlierAnswerDb.UNSURE + "\">Not sure</button></form>";
    }

    /**
     * The list: the download link, a sentence when more places exist than are shown, and a row for each place. Every
     * value is escaped; only an open row (no answer, or "not sure") has the answer form.
     * @param total how many places the filter holds (the rows are its first MAX_ROWS)
     * @param showGroup administrators: they see the upload group of a place's specimens, and Reopen on an answered row
     * @param csrfField the hidden field with the form token (Csrf.field)
     */
    public static String rowsHtml(List<Row> rows, int total, boolean showGroup, Filter f, String csrfField, IntFunction<String> loginName) {
        if (rows.isEmpty()) return "<p id=\"possible-outliers-none\">No records with these filters. Nothing to do.</p>";
        String domainApp = AntwebProps.getDomainApp();
        StringBuilder b = new StringBuilder("<p><a href=\"").append(Html.escAttr(domainApp + PATH + query(f, showGroup, "format=tsv")))
            .append("\" id=\"possible-outliers-download\">Download</a> (every place of this list, tab-separated)");
        if (showGroup) {
            b.append("; <a href=\"").append(Html.escAttr(domainApp + PATH + query(f, true, "format=specimens")))
             .append("\" id=\"possible-outliers-download-specimens\">Download the specimen records</a> (one line for each specimen of this list, "
                 + "with locality, collector, owner and the nearest other record; administrators only)");
        }
        if (total > MAX_ROWS) {
            b.append(". The first ").append(Formatter.commaFormat(MAX_ROWS)).append(" of ").append(Formatter.commaFormat(total))
             .append(" places are shown below; answer them or narrow the filters to see the others.");
        }
        b.append("</p><table class=\"aw-table\" id=\"possible-outliers-list\"><tr><th>Species</th><th>Answer</th><th>Country</th><th>Bioregion</th>")
         .append("<th>Latitude, longitude</th><th class=\"aw-num\">Specimens</th><th>Specimen codes</th><th>Distance to the nearest other record</th>")
         .append("<th>Nearest record</th>").append(showGroup ? "<th>Group</th>" : "").append("</tr>");
        // the answer's own taxonName is a field of the form: the species filter travels under another name
        String filterFields = filterFields(f, showGroup);
        int n = 0;
        for (Row r : rows) {
            if (++n > MAX_ROWS) break;
            // the row names its species, place and state (open: no answer, or "not sure") for scripts and the browser tests
            b.append("<tr class=\"outlier-row\" data-taxon=\"").append(Html.escAttr(r.taxonName)).append("\" data-place=\"")
             .append(Html.escAttr(r.place)).append("\" data-state=\"").append(r.isOpen() ? "open" : "answered").append("\"><td>")
             .append(speciesHtml(r.taxonName)).append(" <a href=\"")
             .append(Html.escAttr(mapHref(domainApp, r.taxonName))).append("\">Map</a></td>");
            // the answer beside the species: as the last column its buttons were off the screen (28 Dec 2026)
            b.append("<td>").append(answerHtml(r, loginName));
            if (r.isOpen()) b.append(formHtml(r, domainApp, csrfField, filterFields));
            else if (showGroup) b.append(reopenHtml(r, domainApp, csrfField, filterFields));
            b.append("</td>")
             .append("<td>").append(Html.esc(r.country)).append("</td>")
             .append("<td>").append(Html.esc(r.bioregion)).append("</td>")
             .append("<td>").append(coordinates(r)).append("</td>")
             .append("<td class=\"aw-num\">").append(Formatter.commaFormat(r.codes.size())).append("</td><td>");
            for (int i = 0; i < r.codes.size() && i < CODES_SHOWN; i++) b.append(i > 0 ? " " : "").append(specimenLink(domainApp, r.codes.get(i)));
            if (r.codes.size() > CODES_SHOWN) b.append(" and ").append(Formatter.commaFormat(r.codes.size() - CODES_SHOWN)).append(" more");
            b.append("</td><td>");
            if (r.km != null) b.append(Formatter.commaFormat(r.km)).append(" km");
            else b.append(Html.esc(OutlierCountsAction.reason(r.reason)));
            b.append("</td><td>").append(r.nearestCode == null || r.nearestCode.isEmpty() ? "" : specimenLink(domainApp, r.nearestCode)).append("</td>");
            if (showGroup) {
                b.append("<td>");
                boolean first = true;
                for (int g : r.groups) {
                    b.append(first ? "" : ", ").append(Html.esc(g > 0 ? NameUpdatesAction.groupName(g) : "(no group)"));
                    first = false;
                }
                b.append("</td>");
            }
            b.append("</tr>");
        }
        return b.append("</table>").toString();
    }

    /** A place key as a person reads it: "25.76000, -80.68000", or "No coordinates: kenya". */
    static String placeWords(String place) {
        if (place == null) return "";
        if (place.startsWith("none:")) return "No coordinates: " + place.substring(5);
        return place.replace(",", ", ");
    }

    /**
     * The list "Answered places" (Brian Fisher, 2026-12-23), under the list of candidates: every place with an answer
     * "correct" or "wrong", read from the answers table (OutlierReviewDb.answered), also one that is no candidate any
     * more: after "Count again" a place answered "wrong" leaves the list above, because its specimens are red-flagged.
     * Each line has the answer, who, when, how many specimens the answer red-flags now and whether the place is on
     * the list above; administrators have Reopen on every line. The last answered first, at most MAX_ROWS lines.
     * "" when nothing is answered.
     */
    public static String answeredHtml(List<OutlierReviewDb.Answered> answered, boolean isAdmin, Filter f, String csrfField, IntFunction<String> loginName) {
        if (answered == null || answered.isEmpty()) return "";
        String domainApp = AntwebProps.getDomainApp();
        String filterFields = filterFields(f, isAdmin);
        StringBuilder b = new StringBuilder("<div class=\"aw-card\" id=\"possible-outliers-answered-card\">"
            + "<h2 id=\"possible-outliers-answered-title\">Answered places</h2>"
            + "<p>Every place with the answer \"Correct record\" or \"Wrong identification or place\", also one that is not on the list above "
            + "any more: after the outliers are counted again, a place answered \"wrong\" leaves that list, because its specimens are "
            + "red-flagged. Its answer stays and flags the specimens again after each upload, until the answer is reopened. "
            + "Reopen deletes the answer and takes away the red flags that answer set. ");
        b.append(isAdmin ? "" : "Only an administrator can reopen an answer.");
        if (answered.size() > MAX_ROWS) {
            b.append(" The last ").append(Formatter.commaFormat(MAX_ROWS)).append(" of ").append(Formatter.commaFormat(answered.size()))
             .append(" answered places are shown.");
        }
        b.append("</p><table class=\"aw-table\" id=\"possible-outliers-answered\"><tr><th>Species</th><th>Place</th><th>Answer</th>"
            + "<th>Answered by</th><th>When</th><th class=\"aw-num\">Specimens red-flagged by this answer now</th><th>On the list above</th>")
         .append(isAdmin ? "<th>Reopen</th>" : "").append("</tr>");
        int n = 0;
        for (OutlierReviewDb.Answered a : answered) {
            if (++n > MAX_ROWS) break;
            b.append("<tr class=\"outlier-answered-row\" data-taxon=\"").append(Html.escAttr(a.taxonName)).append("\" data-place=\"")
             .append(Html.escAttr(a.place)).append("\"><td>").append(speciesHtml(a.taxonName)).append(" <a href=\"")
             .append(Html.escAttr(mapHref(domainApp, a.taxonName))).append("\">Map</a></td>")
             .append("<td>").append(Html.esc(placeWords(a.place))).append("</td>")
             .append("<td><b>").append(Html.esc(answerWords(a.answer))).append("</b>");
            if (a.note != null && !a.note.isEmpty()) b.append(": ").append(Html.esc(a.note));
            b.append("</td><td>").append(Html.esc(loginName.apply(a.loginId))).append("</td><td>")
             .append(a.answered == null ? "" : new SimpleDateFormat("yyyy-MM-dd").format(a.answered)).append("</td>")
             .append("<td class=\"aw-num\">").append(Formatter.commaFormat(a.flaggedNow)).append("</td><td>").append(a.listed ? "Yes" : "No").append("</td>");
            if (isAdmin) {
                b.append("<td><form method=\"post\" action=\"").append(domainApp).append(PATH).append("\" class=\"aw-form outlier-reopen-answered\">")
                 .append(csrfField)
                 .append("<input type=\"hidden\" name=\"taxonName\" value=\"").append(Html.escAttr(a.taxonName)).append("\">")
                 .append("<input type=\"hidden\" name=\"place\" value=\"").append(Html.escAttr(a.place)).append("\">").append(filterFields)
                 .append("<button type=\"submit\" name=\"answer\" value=\"").append(REOPEN).append("\">Reopen</button></form></td>");
            }
            b.append("</tr>");
        }
        return b.append("</table></div>").toString();
    }

    // ------------------------------------------------------------------------------------------- the download

    /**
     * The administrators' download of specimen records (format=specimens; Brian Fisher, 2026-12-23: "a way to send the
     * group the specimen records", the Nearctic ants working group first): the first line names the columns in plain
     * words, no comment lines.
     */
    public static final String SPECIMENS_HEADER = "Specimen code\tSpecies\tCountry\tAdm1 (state or province)\tLocality\tLatitude\tLongitude"
        + "\tBioregion\tCollected by\tDate collected\tUpload group\tOwned by\tMuseum\tWhy listed"
        + "\tDistance to the nearest other record of the species (km)\tNearest other record (specimen code)\tNearest other record: country"
        + "\tNearest other record: adm1\tNearest other record: locality\tNearest other record: latitude\tNearest other record: longitude"
        + "\tCurator's answer\tSpecimen page\n";

    private static String number(Double d) {
        return d == null ? "" : String.valueOf(d);
    }

    /**
     * One line for each listed specimen: its own record (country, adm1, locality, coordinates, collector, date, upload
     * group, owner, museum), why it is listed, the distance to the nearest other record of the species and that
     * record's code and place, the curator's answer when there is one, and the address of the specimen page.
     * @param groupName the name of an upload group
     * @param domainApp the site's address, for the specimen page
     */
    public static String specimensTsv(List<OutlierReviewDb.Record> records, IntFunction<String> groupName, String domainApp) {
        StringBuilder b = new StringBuilder(SPECIMENS_HEADER);
        for (OutlierReviewDb.Record r : records) {
            OutlierReviewDb.Detail s = r.specimen == null ? new OutlierReviewDb.Detail() : r.specimen;
            OutlierReviewDb.Detail n = r.nearest == null ? new OutlierReviewDb.Detail() : r.nearest;
            b.append(RedFlagsAction.cell(r.code)).append('\t').append(RedFlagsAction.cell(OutlierCountsAction.speciesName(r.taxonName))).append('\t')
             .append(RedFlagsAction.cell(s.country)).append('\t').append(RedFlagsAction.cell(s.adm1)).append('\t')
             .append(RedFlagsAction.cell(s.locality)).append('\t').append(number(s.lat)).append('\t').append(number(s.lon)).append('\t')
             .append(RedFlagsAction.cell(s.bioregion)).append('\t').append(RedFlagsAction.cell(s.collectedBy)).append('\t')
             .append(RedFlagsAction.cell(s.dateCollected)).append('\t')
             .append(s.groupId > 0 ? RedFlagsAction.cell(groupName.apply(s.groupId)) : "").append('\t')
             .append(RedFlagsAction.cell(s.ownedBy)).append('\t').append(RedFlagsAction.cell(s.museum)).append('\t')
             .append(RedFlagsAction.cell(OutlierCountsAction.reason(r.reason))).append('\t').append(r.km == null ? "" : r.km).append('\t')
             .append(RedFlagsAction.cell(r.nearestCode)).append('\t').append(RedFlagsAction.cell(n.country)).append('\t')
             .append(RedFlagsAction.cell(n.adm1)).append('\t').append(RedFlagsAction.cell(n.locality)).append('\t')
             .append(number(n.lat)).append('\t').append(number(n.lon)).append('\t')
             .append(RedFlagsAction.cell(answerWords(r.answer))).append('\t')
             .append(r.code == null ? "" : RedFlagsAction.cell(domainApp + "/specimen.do?code=" + Html.url(r.code))).append('\n');
        }
        return b.toString();
    }

    /** Is the download of specimen records asked for, by an administrator? A curator who asks gets the page. */
    public static boolean specimensAsked(boolean isAdmin, String format) {
        return isAdmin && "specimens".equals(format);
    }

    public static final String TSV_HEADER = "taxon_name\tspecies\tcountry\tbioregion\tlatitude\tlongitude\tspecimens\tcodes\treason\tkm"
        + "\tnearest_code\tgroup_id\tanswer\tanswered_by\tanswered\tnote\n";

    /** Every row, tab-separated, one for a species at a place; the codes (and the groups) of a place joined by a space. */
    public static String tsv(List<Row> rows, IntFunction<String> loginName) {
        StringBuilder b = new StringBuilder(TSV_HEADER);
        for (Row r : rows) {
            StringBuilder groups = new StringBuilder();
            for (int g : r.groups) groups.append(groups.length() == 0 ? "" : " ").append(g);
            b.append(RedFlagsAction.cell(r.taxonName)).append('\t').append(RedFlagsAction.cell(OutlierCountsAction.speciesName(r.taxonName))).append('\t')
             .append(RedFlagsAction.cell(r.country)).append('\t').append(RedFlagsAction.cell(r.bioregion)).append('\t')
             .append(r.lat == null ? "" : r.lat).append('\t').append(r.lon == null ? "" : r.lon).append('\t')
             .append(r.codes.size()).append('\t').append(RedFlagsAction.cell(String.join(" ", r.codes))).append('\t')
             .append(RedFlagsAction.cell(r.reason)).append('\t').append(r.km == null ? "" : r.km).append('\t')
             .append(RedFlagsAction.cell(r.nearestCode)).append('\t').append(groups).append('\t')
             .append(RedFlagsAction.cell(r.answer)).append('\t').append(r.answer == null ? "" : RedFlagsAction.cell(loginName.apply(r.answerLoginId))).append('\t')
             .append(when(r)).append('\t').append(RedFlagsAction.cell(r.note)).append('\n');
        }
        return b.toString();
    }
}
