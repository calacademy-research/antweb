package org.calacademy.antweb.util;

import java.util.*;
import java.time.*;
import java.time.format.*;

import java.text.*;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;

import org.apache.commons.lang3.StringUtils;

/**
 * Date helpers: formatted date and time strings for logs and pages, and the parsing of collection dates from
 * uploaded files (normalizeUploadDate, getConstructDateStr, constructDate: full dates, year and month, year
 * only; day "00" is the 1st, month "00" January; strict, so 2010/02/30 is not a date). Used by the specimen
 * upload (AntwebUpload) and SpecimenDb. runTests is a manual check called only from AntwebUtil.main. Docs:
 * docs/flows/specimen-upload.md. Tests: UploadNightlyDecisionsTest.
 */
public abstract class DateUtil {

  private static final Log s_log = LogFactory.getLog(DateUtil.class);

  public static int getYear() {
    return Year.now().getValue();
  }

  public static String runTests() {
    String o = "";

    o += "<br>" + DateUtil.testConstructDateStr("1 May 2011");
    o += "<br>" + DateUtil.testConstructDateStr("2011-05-02");
    o += "<br>" + DateUtil.testConstructDateStr("2011-05-00");
    o += "<br>" + DateUtil.testConstructDateStr("2012-00-00");
    o += "<br>" + DateUtil.testConstructDateStr("2011-05");
    o += "<br>" + DateUtil.testConstructDateStr("2011");
    o += "<br>" + DateUtil.testConstructDateStr("11 Dec 1995");
    o += "<br>" + DateUtil.testConstructDateStr("May 1 2011");
    o += "<br>" + DateUtil.testConstructDateStr("May 1, 2011");
    o += "<br>" + DateUtil.testConstructDateStr("29.v.1986");
    o += "<br>" + DateUtil.testConstructDateStr("iv.1976");
    o += "<br>" + DateUtil.testConstructDateStr("11-14.ii.2007");
    o += "<br>" + DateUtil.testConstructDateStr("10.VIII.1987");
    o += "<br>" + DateUtil.testConstructDateStr("12 2012");
    o += "<br>" + DateUtil.testConstructDateStr("10 12 2012"); // How do we know? Flag this!
    o += "<br>" + DateUtil.testConstructDateStr("21-Jul-99");
    o += "<br>" + DateUtil.testConstructDateStr("21-Jul-1699");
    o += "<br>" + DateUtil.testConstructDateStr("21-Jul-2222");
    o += "<br>" + DateUtil.testConstructDateStr("08/1957");
    o += "<br>" + DateUtil.testConstructDateStr("1986/00/00");
    o += "<br>" + DateUtil.testConstructDateStr("2017/");
    o += "<br>" + DateUtil.testConstructDateStr("1986/10/");
    o += "<br>" + DateUtil.testConstructDateStr("1898/1899");
    o += "<br>" + DateUtil.testConstructDateStr("02/1933");
    o += "<br>" + DateUtil.testConstructDateStr("19/10/2013");
    o += "<br>" + DateUtil.testConstructDateStr("1915-7-00");
    o += "<br>" + DateUtil.testConstructDateStr("1995-11-27");
    o += "<br>" + DateUtil.testConstructDateStr("2010/08/12");
    o += "<br>" + DateUtil.testConstructDateStr("11/08/2011");
    o += "<br>" + DateUtil.testConstructDateStr("11-Oct-2015");
    o += "<br>" + DateUtil.testConstructDateStr("1996-10-06");
    o += "<br>" + DateUtil.testConstructDateStr("4/2/69");
    o += "<br>" + DateUtil.testConstructDateStr("04/02/69");
    o += "<br>" + DateUtil.testConstructDateStr("1995-08-31");
    o += "<br>" + DateUtil.testConstructDateStr("1962-08-28");
    o += "<br>" + DateUtil.testConstructDateStr("7/28/1958");
    o += "<br>" + DateUtil.testConstructDateStr("7/28/1958");
    o += "<br>" + DateUtil.testConstructDateStr("7/94");
    o += "<br>" + DateUtil.testConstructDateStr("1/22");
    o += "<br>" + DateUtil.testConstructDateStr("12/22");
    return o;
  }

  public static Date getFormatDateShort(String dateStr) {
    Date theDay = null;
    try {
      // handle date in the format like log4j: 2008-08-28 09:46:55
      DateFormat formatter = new SimpleDateFormat("yyyy-MM");
      theDay = formatter.parse(dateStr);
      //A.log("DateUtil.getFormatDateShort() theDayStr:" + dateStr + " theDay:" + theDay);
    } catch (ParseException e) {
      return null;
    }
    return theDay;
  }

  public static Date getFormatDateShortShort(String dateStr) {
    Date theDay = null;
    try {
      // handle date in the format like log4j: 2008-08-28 09:46:55
      DateFormat formatter = new SimpleDateFormat("yyyy");
      theDay = formatter.parse(dateStr);
      //A.log("DateUtil.getFormatDateShortShort() theDayStr:" + dateStr + " theDay:" + theDay);
    } catch (ParseException e) {
      return null;
    }
    return theDay;
  }

  public static String getAccessFormatDateTimeStr(Date theDate) {
    // Not used.  This is the format of access_log.
    return getFormatDateStr(theDate, "dd/mon/yyyy:HH:mm:ss");
  }

  public static String getFormatDateTimeStr() {
    Date theDate = new Date();
    return getFormatDateStr(theDate, "yyyy-MM-dd HH:mm:ss");
  }

  public static String getFormatDateTimeMilliStr() {
    Date theDate = new Date();
    return getFormatDateStr(theDate, "yyyy-MM-dd HH:mm:ss.SSS");
  }

  public static String getFormatDateStr() {
    Date theDate = new Date();
    return getFormatDateStr(theDate, "yyyy-MM-dd");
  }

  public static String getFormatDateTimeStr(Date theDate) {
    return getFormatDateStr(theDate, "yyyy-MM-dd HH:mm:ss");
  }

  public static String getFormatDateStr(String dateStr) {
    // With an input like: 2012-03-27 15:48:09.0 will return: 2012-03-27
    Date theDate = null;
    try {
      theDate = new SimpleDateFormat("yyyy-MM-dd").parse(dateStr);
    } catch (ParseException e) {
      s_log.error("e:" + e + " theDate:" + dateStr);
    }
    if (theDate == null) return null;  // format(null) threw
    String formatDate = getFormatDateStr(theDate, "yyyy-MM-dd");
    //A.log("getFormatDateStr() dateStr:" + dateStr + " theDate:" + theDate + " formatDate:" + formatDate);
    return formatDate;
  }


  // Here we allow a date like 1980-09-00. The day can be 0 meaning unspecified.
  public static String formatDateStr(String theDate) {
    if (theDate == null) return null;
    try {
      Date utilDate = new SimpleDateFormat("yyyy-MM-dd").parse(theDate);
      // A.log("formatDateStr() dateCollectedStartStr:" + dateCollectedStartStr + " utilDate:" + utilDate);
      return utilDate.toString();
    } catch (ParseException e) {
      s_log.debug("formatDateStr() theDate:" + theDate + " e:" + e);
      // no action taken.
    }
    return null;
  }

  // Antweb Preferred format. How the String dates are stored in specimen table dateCollectedStart and dateCollectedEnd
  public static String getFormatDateStr(Date theDate) {
    String formatDate = getFormatDateStr(theDate, "yyyy-MM-dd");
    //A.log("DateUtil.getFormatDateStr() theDate:" + theDate + " formatDate:" + formatDate);
    return formatDate;
  }

  public static String getFormatDateStr(Date theDate, String format) {
    return new SimpleDateFormat(format).format(theDate);
  }

  // For pages: a date as visitors read it, never the database's "2026-01-20 00:00:00.0". Nothing for no date.
  public static String day(Date theDate) {
    return theDate == null ? "" : getFormatDateStr(theDate, "yyyy-MM-dd");
  }

  // A moment, to the minute: "2026-12-05 05:08".
  public static String dayTime(Date theDate) {
    return theDate == null ? "" : getFormatDateStr(theDate, "yyyy-MM-dd HH:mm");
  }

  // Take an String of unknown date format and return a string in the correct format. Used for Specimen upload.
  // A range ("8-11 Feb 2010") gives its first day (Brian Fisher, 2026-10-29); the end date column uses getConstructEndDateStr.
  public static String getConstructDateStr(String dateStr) {
    return constructDateStr(dateStr, false);
  }

  /** As getConstructDateStr, for the end date column (datecollectedend): a range gives its last day ("8-11 Feb 2010" is 2010-02-11). */
  public static String getConstructEndDateStr(String dateStr) {
    return constructDateStr(dateStr, true);
  }

  private static String constructDateStr(String dateStr, boolean end) {
    if (dateStr == null) return null;
    Date date;
    try {
      date = end ? constructEndDate(dateStr) : constructDate(dateStr);
    } catch (RuntimeException e) {  // e.g. "1/2/3x": NumberFormatException out of handleDMYy. Not a date, as for other text.
      s_log.debug("getConstructDateStr() dateStr:" + dateStr + " e:" + e);
      return null;
    }
    if (date == null) return null;
    String formatString = getFormatDateStr(date);
    return formatString;
  }

  private static final java.util.regex.Pattern NUMERIC_DATE = java.util.regex.Pattern.compile("^(\\d{1,2})/(\\d{1,2})/(\\d{2}|\\d{4})$");

  /**
   * True when dateStr is a date like "05/04/2013" or "5/4/13": both of its first two numbers could be the month (1 to 12)
   * and they differ, so reading it as month/day (as AntWeb does) is a guess. The upload lists such lines under
   * "Date read as month/day (please check)" (Brian Fisher, 2026-10-29). "19/10/2013" (day first, the month cannot be 19)
   * and "05/05/2013" (the same either way) are not ambiguous; neither is a value that is not a date.
   */
  public static boolean isAmbiguousMonthDay(String dateStr) {
    if (dateStr == null) return false;
    java.util.regex.Matcher m = NUMERIC_DATE.matcher(normalizeUploadDate(dateStr));
    if (!m.matches()) return false;
    int a = Integer.parseInt(m.group(1));
    int b = Integer.parseInt(m.group(2));
    if (a < 1 || a > 12 || b < 1 || b > 12 || a == b) return false;
    return constructDate(dateStr) != null;
  }

  private static final java.util.regex.Pattern DATE_WITH_DAY = java.util.regex.Pattern.compile("^([\\p{L}\\d]+)[^\\p{L}\\d]+([\\p{L}\\d]+)[^\\p{L}\\d]+([\\p{L}\\d]+)[.]?$");
  private static final java.util.regex.Pattern TIME_OF_DAY = java.util.regex.Pattern.compile("(?:T|\\s+)\\d{1,2}:\\d{2}.*$");

  /**
   * The year (1850 to this year) that a spreadsheet turns into this date when it reads a year alone as a day number:
   * 1940 becomes 1905-04-23 (day 0 is 1899-12-30). 0 when no year does, or when the file's text has no day of its own
   * ("1905", "May 1905", "1905-05-00"): a spreadsheet always writes a full date.
   */
  public static int yearReadAsDayNumber(String dateStr, String isoDate) {
    if (dateStr == null || isoDate == null || !isoDate.startsWith("1905-")) return 0;
    java.util.regex.Matcher m = DATE_WITH_DAY.matcher(TIME_OF_DAY.matcher(dateStr.trim()).replaceFirst(""));
    if (!m.matches()) return 0;
    for (int i = 1; i <= 3; i++) if (m.group(i).matches("0+")) return 0;
    try {
      long year = java.time.temporal.ChronoUnit.DAYS.between(java.time.LocalDate.of(1899, 12, 30), java.time.LocalDate.parse(isoDate));
      return year >= 1850 && year <= java.time.Year.now().getValue() ? (int) year : 0;
    } catch (java.time.format.DateTimeParseException e) {
      return 0;
    }
  }

  /** "1905-04-23" as "23 April 1905". */
  public static String longDate(String isoDate) {
    return java.time.LocalDate.parse(isoDate).format(java.time.format.DateTimeFormatter.ofPattern("d MMMM yyyy", java.util.Locale.ENGLISH));
  }

  /**
   * The date dateStr gives in this format, or null. Strict (Brian Fisher, 2026-10-27): the whole value must match,
   * and a month or day out of range is not a date. Before, "19/10/2013" read as month 19 became 2014-07-10, a day
   * "00" became the last day of the month before, and "2011-05-02 xyz" was read as 2011-05-02.
   */
  static Date format(String format, String dateStr) {
    if (dateStr == null) return null;
    SimpleDateFormat sdf = new SimpleDateFormat(format, Locale.US);
    sdf.setLenient(false);
    ParsePosition pos = new ParsePosition(0);
    Date returnDate = sdf.parse(dateStr, pos);
    if (returnDate == null || pos.getErrorIndex() >= 0 || pos.getIndex() != dateStr.length()) return null;
    return returnDate;
  }

  private static final java.util.regex.Pattern ZERO_DAY = java.util.regex.Pattern.compile("^(\\d{4})([-/])(\\d{1,2})\\2(0{1,2})$");
  private static final java.util.regex.Pattern DATE_TIME = java.util.regex.Pattern.compile("^\\d{4}-\\d{2}-\\d{2}[T ]\\d{2}:\\d{2}(:\\d{2}(\\.\\d+)?)?Z?$");
  private static final java.util.regex.Pattern ZERO_MONTH = java.util.regex.Pattern.compile("^(\\d{4})([-/])(0{1,2})(\\2(0{0,2}))?$");
  private static final java.util.regex.Pattern DASHED_NUMERIC = java.util.regex.Pattern.compile("^(\\d{1,2})-(\\d{1,2})-(\\d{4})$");

  /**
   * An upload date as typed, made ready for parsing (Brian Fisher, 2026-10-27): trimmed, a trailing "/" or "-"
   * dropped ("1986/10/" is "1986/10"), and a day "00" (day not known) stored as the 1st ("2011-05-00" is
   * 2011-05-01), a time after a full date dropped, a month "00" as January ("1986/00/00" is 1986-01-01), as "2011-05" and "2011" are.
   */
  public static String normalizeUploadDate(String dateStr) {
    if (dateStr == null) return null;
    String s = dateStr.trim();
    while (s.length() > 4 && (s.endsWith("/") || s.endsWith("-"))) s = s.substring(0, s.length() - 1).trim();
    if (DATE_TIME.matcher(s).matches()) s = s.substring(0, 10);  // "2012-03-27 15:48:09.0", "2012-03-27T00:00:00Z"
    // "10-12-2012" is read as "10/12/2012" (2026-11-02): it was taken for a range and stored as 2012-01-01, with no
    // note. Now month/day as for slashes, and listed as "Date read as month/day (please check)" when either could be.
    java.util.regex.Matcher dashed = DASHED_NUMERIC.matcher(s);
    if (dashed.matches()) s = dashed.group(1) + "/" + dashed.group(2) + "/" + dashed.group(3);
    java.util.regex.Matcher m = ZERO_MONTH.matcher(s);
    if (m.matches()) return m.group(1) + "-01-01";
    m = ZERO_DAY.matcher(s);
    if (m.matches() && !"0".equals(m.group(3)) && !"00".equals(m.group(3))) return m.group(1) + "-" + m.group(3) + "-01";
    return s;
  }

  private static Date newFormat(String format, String dateStr) {
    Date date = null;
    try {
      //if ("2010/08/12".equals(dateStr)) A.log("newFormat() dateStr:" + dateStr + " date:" + date);
      ZoneId defaultZoneId = ZoneId.systemDefault();
      // STRICT: 2010/02/30 is not a date (SMART, the default, made it 2010/02/28). "uuuu": STRICT needs it for the year.
      DateTimeFormatter formatter = DateTimeFormatter.ofPattern(format.replace("yyyy", "uuuu")).withResolverStyle(ResolverStyle.STRICT);
      LocalDate localDate = LocalDate.parse(dateStr, formatter);
      date = Date.from(localDate.atStartOfDay(defaultZoneId).toInstant());
      //A.log("newFormat() dateStr:" + dateStr + " date:" + date);
    } catch (Exception e) {
      //A.log("newFormat() dateStr:" + dateStr + " step:" + s_debugStep + " e:" + e);
      //AntwebUtil.logShortStackTrace();
    }
    return date;
  }

  private static int s_debugStep = 0;
  public static String testConstructDateStr(String dateStr) {
    if (dateStr == null) return null;
    // try {
    String constructedDate = getConstructDateStr(dateStr);
    String msg = "testConstructDateStr() dateStr:" + dateStr + " formatted:" + constructedDate + " step:" + s_debugStep;
    return msg;
  }
  // Method designed to take scrappy user entered dates and return Antweb formatted Date.
  // Null when the value is not a date (the upload then lists it under "Invalid Date ..." and stores no date).
    // A range gives its first day ("8-11 Feb 2010" is 2010-02-08; Brian Fisher, 2026-10-29).
    public static Date constructDate(String dateStr) {
      return constructDate(dateStr, false);
    }

    /** As constructDate, for an end date: a range gives its last day ("8-11 Feb 2010" is 2010-02-11). */
    public static Date constructEndDate(String dateStr) {
      return constructDate(dateStr, true);
    }

    private static Date constructDate(String dateStr, boolean end) {
      if (dateStr == null) return null;
      try {
        return constructDateStrict(normalizeUploadDate(dateStr), end);
      } catch (RuntimeException e) {  // e.g. "1/2/3x": NumberFormatException out of handleDMYy
        s_log.debug("constructDate() dateStr:" + dateStr + " e:" + e);
        return null;
      }
    }

    /**
     * A date range ("8-11 Feb 2010", "8\u201311 Feb 2010" with an en dash, "1 Feb - Mar 2010", "11-14.ii.2007", "Jan-Mar 2010",
     * "2010-2011"): its first day, or with end its last day (Brian Fisher, 2026-10-29; until then always the last day).
     * The last day is what follows the dash ("11 Feb 2010"); the first day is what comes before it, completed with the
     * month and year written after the dash ("8" and "11 Feb 2010" give "8 Feb 2010"). When the first day cannot be
     * read, or would come after the last, the last day is given, as before. Null when the value is not a range of dates.
     */
    private static Date rangeDate(String dateStr, boolean end) {
      String s = dateStr.replace('\u2013', '-').replace('\u2014', '-');
      int i = s.indexOf(" - ");
      int len = 3;
      if (i < 0) {
        i = s.indexOf('-');
        len = 1;
      }
      if (i < 0) return null;
      String left = s.substring(0, i).trim();
      String right = s.substring(i + len).trim();
      if (right.isEmpty()) return null;
      Date last = constructDateStrict(normalizeUploadDate(right), end);
      if (end || last == null || left.isEmpty()) return last;
      Date first = rangeStart(left, right);
      if (first == null || first.after(last)) return last;
      return first;
    }

    /** The first day of a range: the part before the dash on its own, or completed with the end of the part after it. */
    private static Date rangeStart(String left, String right) {
      Date d = constructDateStrict(normalizeUploadDate(left), false);
      if (d != null) return d;
      for (int p = 1; p < right.length(); p++) {
        char c = right.charAt(p);
        if (c != ' ' && c != '.' && c != '/') continue;
        String candidate = left + right.substring(p);
        if (candidate.contains("-")) continue;   // no second range
        d = constructDateStrict(normalizeUploadDate(candidate), false);
        if (d != null) return d;
      }
      return null;
    }

    private static Date constructDateStrict(String dateStr) {
      return constructDateStrict(dateStr, false);
    }

    private static Date constructDateStrict(String dateStr, boolean end) {
      if (dateStr == null || dateStr.isEmpty()) return null;

      Date returnDate = null;

      // Antweb preferred format
      if (returnDate == null) returnDate = format("yyyy-MM-dd", dateStr);
      if (returnDate == null) returnDate = format("dd-MMM-yyyy", dateStr);
      if (returnDate == null) returnDate = format("yyyy-MMM-dd", dateStr);
      if (returnDate == null) returnDate = format("dd MMM yyyy", dateStr);
      if (returnDate == null) returnDate = format("MMM dd yyyy", dateStr);
      if (returnDate == null) returnDate = format("dd-MMM-yy", dateStr);
      if (returnDate == null) returnDate = format("MMM dd, yyyy", dateStr);
      if (returnDate == null) returnDate = newFormat("yyyy/MM/dd", dateStr);

      if (returnDate == null) returnDate = format("MM/dd/yyyy", dateStr); // Was dd/MM/yyyy

      if (returnDate == null) returnDate = format("MM/yyyy", dateStr);
      if (returnDate == null) returnDate = format("yyyy/MM", dateStr);
      if (returnDate == null) returnDate = format("yyyy/", dateStr);
      if (returnDate == null) returnDate = format("MM yyyy", dateStr);
      if (returnDate == null) returnDate = format("dd MM yyyy", dateStr);

      if (returnDate != null) s_debugStep = 1;

      // NOT preferred. JOrivel uses them. Can not be parsed by Natty below.
      if (returnDate == null) {
        returnDate = format("dd/MM/yyyy", dateStr);
        s_debugStep = 6;
      }

      if (returnDate == null) {
        // Not a simply parsed date.  perhaps it is like: 8-11 Feb 2010   or like: 1 Feb - Mar 2010 (also with an en dash)
        if (dateStr.contains("-") || dateStr.indexOf('\u2013') >= 0 || dateStr.indexOf('\u2014') >= 0) {
          returnDate = rangeDate(dateStr, end);
          s_debugStep = 7;
        }
      }

      if (returnDate == null) {
        if (format("yyyy-MM", dateStr) != null) {  // Like: 2011-05
          returnDate = getDate(dateStr + "-01");
          s_debugStep = 8;
        }
      }

      if (returnDate == null) {
        if (dateStr.contains(" ")) {
          int firstSpaceI = dateStr.indexOf(" ");
          int secondSpaceI = dateStr.indexOf(" ", firstSpaceI + 1);
          if (firstSpaceI > 0) {
            if (secondSpaceI < 0) {
              A.p("constructDateStr(" + dateStr + ") mo year");
            } else {
              A.p("constructDateStr(" + dateStr + ") day mo year");
              // if mo > 12 error
            }
            returnDate = getDate(dateStr);
          }
          s_debugStep = 9;
        }
      }


      if (returnDate == null) {
        if (format("yyyy", dateStr) != null) {  // Like: 2011
          returnDate = getDate(dateStr + "-01-01");
          s_debugStep = 10;
        }
      }

      if (returnDate == null) {
        if (dateStr.contains(".")) {
          returnDate = DateUtil.romanConvertDate(dateStr);
          s_debugStep = 11;
        }
      }

      // This is the new way. Pretty cumbersome, right?
      if (returnDate == null) {
        try {
          DateTimeFormatter formatter = DateTimeFormatter.ofPattern("E MMM dd HH:mm:ss z uuuu").withLocale(Locale.US);
          ZonedDateTime zdt = ZonedDateTime.parse(dateStr, formatter);
          LocalDate ld = zdt.toLocalDate();
          DateTimeFormatter fLocalDate = DateTimeFormatter.ofPattern("uuuu-MM-dd");  // what getDate reads
          String output = ld.format(fLocalDate);
          returnDate = getDate(output);
          s_debugStep = 13;
        } catch (DateTimeParseException e) {
        } catch (Exception e) {
          s_log.debug("constructDate() 1 dateStr:" + dateStr + " e:" + e);
        }
      }

      // Jul 2002
      if (returnDate == null) {
        returnDate = format("MMM yyyy", dateStr);
        s_debugStep = 14;
      }

      // 1995
      if (returnDate == null) {
        returnDate = format("yyyy", dateStr);
        s_debugStep = 15;
      }

      if (returnDate == null) {
        s_debugStep = 16;
        return null;
      }

      if (returnDate.after(new Date())) {
        s_debugStep = 17;
        return null;
      }

      Date validCutoff = getDate("1700-01-01");  // was "1700-0-01": month 0, read leniently as December 1699
      if (returnDate.before(validCutoff)) {
          //A.log("constructDate() dateStr:" + dateStr + " returnDate:" + returnDate + " is before validCutoff:" + validCutoff);

          // If Ex: 21-Jul-99 misread earlier, here we fix.
          returnDate = notFuture(handleDdMmmYy(dateStr));
          if (returnDate != null) {
            s_debugStep = 18;
            //A.log("constructDate() 1 dateStr:" + dateStr + " returnDate: " + returnDate);
            return returnDate;
          }

          // If Ex: 4/6/66 misread earlier, here we fix.
          returnDate = notFuture(handleDMYy(dateStr));
          //A.log("constructDate() 2 dateStr:" + dateStr + " returnDate: " + returnDate);
          s_debugStep = 21;
          if (returnDate != null) return returnDate;

          // If Ex: 7/94 misread earlier, here we fix.
          returnDate = notFuture(handleMYy(dateStr));
          //A.log("constructDate() 2 dateStr:" + dateStr + " returnDate: " + returnDate);
          s_debugStep = 22;
          if (returnDate != null) return returnDate;


          s_debugStep = 19;
          return null;
      }

      return returnDate;
    }


  /** The date, or null when it is after now (a collection date cannot be in the future). */
  private static Date notFuture(Date date) {
    return date != null && date.after(new Date()) ? null : date;
  }

  /**
   * The four-digit year of a two-digit collection year (2026-10-29): 20yy unless that is after this year,
   * then 19yy. Before, years up to 50 became 20yy, so "3/4/45" (collected 1945) was stored as 2045, a
   * date in the future. Pure: tested in AuditTjFixesTest.
   */
  static int fullYear(int twoDigitYear) {
    int thisYear = java.time.Year.now().getValue();
    int year = 2000 + twoDigitYear;
    return year > thisYear ? year - 100 : year;
  }

  private static Date handleDdMmmYy(String dateStr) {
    //String dateStr = "21-Jul-99"; Because of University of Pretoria
    int indexOfSecondHyphen = dateStr.indexOf('-', 6);
    if (indexOfSecondHyphen < 6) return null;
    if (dateStr.length() > 9) return null;
    String shortYear = dateStr.substring(indexOfSecondHyphen + 1);
    int year = fullYear(Integer.parseInt(shortYear));
    dateStr = dateStr.substring(0, indexOfSecondHyphen + 1) + year;
    //A.log("message-body.jsp i:" + indexOfSecondHyphen + " year:" + year + " dateStr:" + dateStr + " l:" + dateStr.length());
    Date date = format("dd-MMM-yyyy", dateStr);
    return date;
  }


  private static Date handleDMYy(String dateStr) {
    //String dateStr = "1/6/66"; // Would be Jan 6, 1966. Takes a bit of work.
    //A.log("handleDMYy() dateStr:" + dateStr);

    int indexOfFirstHyphen = dateStr.indexOf('/');
    if (indexOfFirstHyphen < 1 || indexOfFirstHyphen > 3) return null; // Nope, won't support 1985/10

    int indexOfSecondHyphen = dateStr.indexOf('/', indexOfFirstHyphen + 1);

    //A.log("handleDMYy() dateStr:" + dateStr + " 11:" + indexOfFirstHyphen + " i2:" + indexOfSecondHyphen);

    if (indexOfSecondHyphen < 2) return null;
    if (dateStr.length() > 8) return null;
    String shortYear = dateStr.substring(indexOfSecondHyphen + 1);

    //A.log("handleDMYy() dateStr:" + dateStr + " shortYear:" + shortYear);

    int year = fullYear(Integer.parseInt(shortYear));
    dateStr = dateStr.substring(0, indexOfSecondHyphen + 1) + year;
    String firstNum = dateStr.substring(0, indexOfFirstHyphen);
    int firstNumInt = Integer.parseInt(firstNum);
    Date date = null;
    if (firstNumInt <= 12) {  // Sufficient check??
      date = format("MM/dd/yyyy", dateStr);
    } else {
      date = format("dd/MM/yyyy", dateStr);
    }
    s_log.debug("handleDMYy() i:" + indexOfSecondHyphen + " year:" + year + " dateStr:" + dateStr + " l:" + dateStr.length() + " firstNum:" + firstNum + " date:" + date);
    return date;
  }


  private static Date handleMYy(String dateStr) {
    //String dateStr = "7/94";
    int slashes = StringUtils.countMatches(dateStr, "/");
    if (slashes != 1) return null;

    int indexOfSlash = dateStr.indexOf('/');
    String mon = dateStr.substring(0, indexOfSlash);
    String shortYear = dateStr.substring(indexOfSlash + 1);
    //A.log("handleMYy() mon:" + mon + " year:" + shortYear);
    int year = fullYear(Integer.parseInt(shortYear));
    dateStr = year + "-" + mon + "-01";
    //A.log("handleMYy year:" + year + " mon:" + mon + " dateStr:" + dateStr + " l:" + dateStr.length());
    Date date = format("yyyy-MM-dd", dateStr);
    return date;
  }


  // Basciallly just for validation. Have a dateStr in our preferred format and want a date object.
    // Strict, as format(): "2011-02-30" and "2011-05-00" are not dates.
    public static Date getDate(String dateStr) {
        return format("yyyy-MM-dd", dateStr);
    }

    public static boolean isDate(String dateStr) {
      Date date = DateUtil.constructDate(dateStr);
      return date != null;
    }

  private static Date getTruncatedDate(String truncDatesCollected) {
    // Perhaps it's like: may 2003
    Date returnDate = getDate("1 " + truncDatesCollected);
    if (returnDate != null) return returnDate;

    // Perhaps it's like: 2003
    returnDate = getDate("1 Jan " + truncDatesCollected);
      return returnDate;
  }

    private static String trimDay(String day) {
      if (day == null) return day;
      if (day.contains("-")) day = day.substring(0, day.indexOf("-"));
      return day;
    }

    private static Date romanConvertDate(String theDate) {
      String dateStr = romanConvertDateStr(theDate);
      if (dateStr != null && dateStr.matches("\\d{4}-\\d{2}")) dateStr += "-01";  // "iv.1976": April 1976
      Date date = getDate(dateStr);
      return date;
    }
    private static String romanConvertDateStr(String theDate) {
      if (theDate.contains(".")) {
        int firstPeriodI = theDate.indexOf(".");
        int secondPeriodI = theDate.indexOf(".", firstPeriodI + 1);
        String day = null, mo = null, year = null;
        if (secondPeriodI > 0) {
          day = theDate.substring(0, firstPeriodI);
          day = DateUtil.trimDay(day);
          mo = theDate.substring(firstPeriodI + 1, secondPeriodI);
          mo = getRomanMonth(mo);
          year = theDate.substring(secondPeriodI + 1);
          //A.p("romanConvertDate() firstPeriodI:" + firstPeriodI + " secondPeriodI:" + secondPeriodI + " year:" + year + " mo:" + mo + " day:" + day);
          return year + "-" + mo + "-" + day;        
        } else {
          mo = theDate.substring(0, firstPeriodI);
          mo = getRomanMonth(mo);
          year = theDate.substring(firstPeriodI + 1);
          return year + "-" + mo;
        }        
      }
      return theDate;
    }

    private static String getRomanMonth(String mo) {
      String month = mo;
      if (mo == null) return null;
      mo = mo.toLowerCase();
      if (mo.equals("i")) month = "01";
      if (mo.equals("ii")) month = "02";
      if (mo.equals("iii")) month = "03";
      if (mo.equals("iv")) month = "04";
      if (mo.equals("v")) month = "05";
      if (mo.equals("vi")) month = "06";
      if (mo.equals("vii")) month = "07";
      if (mo.equals("viii")) month = "08";
      if (mo.equals("ix")) month = "09";
      if (mo.equals("x")) month = "10";
      if (mo.equals("xi")) month = "11";
      if (mo.equals("xii")) month = "12";
      return month;
    }

}


