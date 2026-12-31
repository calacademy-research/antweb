package org.calacademy.antweb.upload;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.calacademy.antweb.Group;
import org.calacademy.antweb.util.A;
import org.calacademy.antweb.util.AntwebProps;
import org.calacademy.antweb.util.Html;
import org.calacademy.antweb.util.HttpUtil;
import org.calacademy.antweb.util.LogMgr;
import org.calacademy.antweb.util.SpecimenCodes;

import java.util.*;
    
/**
 * The sections of an upload report. Each kind of message (lines not uploaded, names replaced, unknown
 * countries, red flags, ...) is a constant with its heading; the upload adds lines under them (addToMessages)
 * and, since 2026-10-21, the specimen codes each line concerns. getMessagesReport() builds the sections'
 * HTML for the report UploadDetails writes; some sections put their details in web/log/detail/. Used by the specimen and
 * TaxonWorks uploads and the AntCat (WorldAnts) import.
 * Docs: docs/flows/specimen-upload.md (section 3, step 11), docs/numbers.md.
 * Tests: UploadDecisions1028Test, SharedNameReportTest, UploadSafetyTest.
 */
public class MessageMgr {

    public MessageMgr() {
      init();
    }

    /** Only the section headings (getMessageDisplay): leaves the shared error list and message of a running upload alone. */
    private MessageMgr(boolean headingsOnly) {
      addTests();
    }
    // Built on first use (after the class's other static fields are set).
    private static final class Headings { static final MessageMgr MGR = new MessageMgr(true); }

    private static final Log s_log = LogFactory.getLog(MessageMgr.class);

    private Vector<String> s_messages = new Vector<>();
    public Vector<String> getMessages() {
      return s_messages;
    }
    // called with an empty vector by UploadAction.
    public void setMessages(Vector<String> vector) {
      s_messages = vector;
    }

    // Used by Worldants
    private static Vector<String> s_errors = new Vector<>();
    public static Vector<String> getErrors() {
        return s_errors;
    }
    // called with an empty vector by UploadAction.
    //public void setErrors(Vector<String> vector) {
    //    s_errors = vector;
    //}
    public static void addToErrors(String error) {
        if (getErrorCount() <= maxI)
          getErrors().add(error);
    }
    public static int getErrorCount() {
        return getErrors().size();
    }
    public static boolean hasErrors() {
        return getErrors().size() > 0;
    }
    private static final int maxI = 20;
    public static String getErrorsReport() {
        String errorReport = "<br>&nbsp;&nbsp;&nbsp;<h3>Errors:</h3> ";
        int i = 0;
        for (String error : getErrors()) {
          i = i + 1;
          // Escaped (2026-11-02): an error holds the failed query with values from the uploaded file.
          if (i <= maxI) errorReport += "<br><br>" + org.calacademy.antweb.util.Html.esc(error);
          if (i == maxI) errorReport += "<br>...";
        }
        return errorReport;
    }


    public static String s_message;
    // This is for a show stopper.  Bad column for instance.
    public void addMessage(String message) {
      s_message = message;
    }
    
    private String messageStr;
    public String getMessageStr() {
      return messageStr;
    }

    // Flag system is different from messages. Will create a message but just include a count.
    // Customized code below. Anti-pattern.
    private HashMap<String, Integer> flags = new HashMap<>();
    public void flag(String key) {
      //A.log("MessageMgr.flag() key:" + key);
      if (flags.get(key) == null) {
        flags.put(key, 1);
      } else {
        Integer v = flags.get(key);
        flags.put(key, v + 1);
      }
    }

    private final int maxMessageCount = 200;

    private final String SET = "set";
    private final String STR = "str";
    private final String MAP = "map";
    private final String NUM = "num";

    final ArrayList<Test> testList = new ArrayList<>();
    private ArrayList<Test> getTests() {
      return testList;
    }

    // Tests
    public static final String invalidSubfamily = "invalidSubfamily";
    public static final String invalidSubfamilyMap = "invalidSubfamilyMap";    
    public static final String generaAreHomonyms = "generaAreHomonyms";
    public static final String invalidSubfamilyForGenus = "invalidSubfamilyForGenus";
    public static final String noValidSubfamilyForGenus = "noValidSubfamilyForGenus";
    /** Brian Fisher, 2026-11-05: a non-ant is never filed as an ant (SpecimenUploadParse.nonAntRefusal). */
    public static final String nonAntSubfamilyUnderFormicidae = "nonAntSubfamilyUnderFormicidae";
    public static final String knownNonAntGenusUnderFormicidae = "knownNonAntGenusUnderFormicidae";
    public static final String preferredSubfamilyForGenusReplaced = "preferredSubfamilyForGenusReplaced";
    public static final String synonymGenusReplaced = "synonymGenusReplaced";
    public static final String genusConceptReplaced = "genusConceptReplaced";   // 2026-11-03, GenusConceptRule
    public static final String invalidSubfamilyForGenusReplaced = "invalidSubfamilyForGenusReplaced";
    public static final String databaseErrors = "databaseErrors";
    public static final String futureDateCollected = "futureDateCollected";
    public static final String futureDateDetermined = "futureDateDetermined";
    public static final String duplicateEntries = "duplicateEntries";
    public static final String taxonNamesAreHomonyms = "taxonNamesAreHomonyms";
    public static final String sharedNameKept = "sharedNameKept";
    public static final String unavailableQuadrinomial = "unavailableQuadrinomial";
    public static final String unrecognizedInvalidSpecies = "unrecognizedInvalidSpecies";
    public static final String recognizedInvalidSpecies = "recognizedInvalidSpecies";
    /** 2026-12-24: AntCat changed the spelling of the name; filed under the new spelling, the uploaded name kept. */
    public static final String respelledInAntcat = "respelledInAntcat";
    /** 2026-10-28: AntCat's current valid name has no taxon in AntWeb yet; the specimen keeps its uploaded name. */
    public static final String currentValidNameNotInAntweb = "currentValidNameNotInAntweb";
    public static final String taxonNameNotFoundInBolton = "taxonNameNotFoundInBolton";
    public static final String taxonNameNotFoundInAntcatUpload = "taxonNameNotFoundInAntcatUpload";
    public static final String taxonNamesUpdatedToBeCurrentValidName = "taxonNamesUpdatedToBeCurrentValidName";
    public static final String countryMissing = "countryMissing";
    public static final String adm1Missing = "adm1Missing";
    public static final String countryNotFound = "countryNotFound";
    /** AntCat import (2026-11-12): a locality of a country with island countries whose place in parentheses AntWeb does not know (AntcatLocality). */
    public static final String antcatPlaceNotKnown = "antcatPlaceNotKnown";
    public static final String ANTCAT_PLACE_NOT_KNOWN_HEADING = "Place in parentheses not a known island name (filed under the country before it)";
    public static final String notValidBioregion = "notValidBioregion";
    //public static final String adm1UpgradeToIsland = "adm1UpgradeToIsland";
    public static final String invalidLatLon = "invalidLatLon";
    public static final String notValidCountries = "notValidCountries";
    /** 2026-11-10: a country written with other capitals, accents or blanks than AntWeb's name (México): stored as
     *  AntWeb's name (Mexico), one line per spelling (GeolocaleMgr.getCountrySpelledLike). */
    public static final String countrySpellingCorrected = "countrySpellingCorrected";
    /** A state stored under AntWeb's valid state from another name of it, an old name or the name in another language
     *  ("Nimba County" -> Nimba; GeolocaleMgr.adm1ToStore, 2026-11-19); the same name written otherwise is
     *  adm1SpellingStored (2026-11-20). One line per country and uploaded name, with the stored name. */
    public static final String adm1NameCorrected = "adm1NameCorrected";
    /** 2026-11-20 (Brian Fisher): a state written like AntWeb's, other capitals, accents or punctuation only. Stored
     *  in AntWeb's spelling and listed apart from the other names; in the Recognized group (RECOGNIZED_SECTIONS), not a
     *  correction. */
    public static final String adm1SpellingStored = "adm1SpellingStored";
    /** An adm2 written in the Adm1 column (United Kingdom: Kent), stored under its adm1 (England) and kept as the adm2
     *  when the file has none (Brian Fisher, 2026-12-05: adm0, adm1, adm2 are a place hierarchy). Its own section
     *  (review of #428: under "adm1 recognized under another name" it read as if Kent were another name of England). */
    public static final String adm2GivenAsAdm1 = "adm2GivenAsAdm1";

    /** The section of an uploaded adm1 stored under another text: an adm2 in the Adm1 column, the same name written
     *  otherwise, or another name of the adm1. */
    public static String adm1RecognizedSection(String uploaded, String valid, boolean finerUnit) {
        if (finerUnit) return adm2GivenAsAdm1;
        return org.calacademy.antweb.util.GeolocaleMgr.adm1SpellingKey(uploaded).equals(org.calacademy.antweb.util.GeolocaleMgr.adm1SpellingKey(valid))
            ? adm1SpellingStored : adm1NameCorrected;
    }
    public static final String unrecognizedColumn = "unrecognizedColumn";
    public static final String invalidColumn = "invalidColumn";
    public static final String notValidAdm1 = "notValidAdm1";
    //public static final String noCasteNotes = "noCasteNotes";  
    public static final String unrecognizedCaste = "unrecognizedCaste";
    public static final String invalidDateCollectedStart = "invalidDateCollectedStart";
    public static final String invalidDateCollectedEnd = "invalidDateCollectedEnd";
    public static final String invalidDateDetermined = "invalidDateDetermined";
    /** 2026-10-29: a date like 05/04/2013, read as month/day though day/month is possible: listed in the Notes to check. */
    public static final String dateReadAsMonthDay = "dateReadAsMonthDay";
    /** 2026-12-25 (D-690): a date of 1905 that a spreadsheet makes from a year alone: listed in the Notes to check. */
    public static final String dateMadeFromYear = "dateMadeFromYear";

    public static final String makeTaxonNameError = "makeTaxonNameError";
    public static final String correctedBioregion = "correctedBioregion";
    public static final String latLonNotInCountryBounds = "latLonNotInCountryBounds";
    public static final String latLonNotInAdm1Bounds = "latLonNotInAdm1Bounds";
    //public static final String nonASCII = "nonASCII";
    public static final String incorrectElevationFormat = "incorrectElevationFormat";
    public static final String codeNotFound = "codeNotFound";
    public static final String emptyStringSubfamily = "emptyStringSubfamily";
    /** 2026-10-28: genus but no species: filed as "(indet)" (was "Empty String Species (not uploaded)"). */
    public static final String identifiedOnlyToGenus = "identifiedOnlyToGenus";
    public static final String hybrid = "hybrid";
    /** 2026-10-28: subfamily but no genus or species: filed as "(Subfamily) (indet)" (was "Empty String Genus (not uploaded)"). */
    public static final String identifiedOnlyToSubfamily = "identifiedOnlyToSubfamily";
    /** 2026-10-29: "indet" (undet, sp., (indet)) in the subspecies column: dropped, filed under genus + species. */
    public static final String subspeciesIndetDropped = UploadUtil.SUBSPECIES_INDET_DROPPED;
    /** 2026-10-29: species indet (or blank) with a subspecies value: filed as "<Genus> (indet)", subspecies dropped. */
    public static final String speciesIndetSubspeciesIgnored = UploadUtil.SPECIES_INDET_SUBSPECIES_IGNORED;
    public static final String subfamilyForGenusFoundInHomonym = "subfamilyForGenusFoundInHomonym";
    public static final String subfamilyGenusComboNotInBolton = "subfamilyGenusComboNotInBolton";        
    public static final String genusOutsideNativeBioregion = "genusOutsideNativeBioregion";    
    public static final String badQuotations = "badQuotations";
    public static final String troubleParsingLines = "troubleParsingLines";
    public static final String duplicatedRecord = "duplicatedRecord";    
    public static final String multipleBioregionsForNonIntroducedTaxa = "multipleBioregionsForNonIntroducedTaxa";
     public static final String parsingErrors = "parsingErrors";
    public static final String extraCarriageReturn = "extraCarriageReturn";
    public static final String groupMorphoGenera = "groupMorphoGenera";
// These should be at the end of the report
    public static final String nameNotInFamilyFormicidae = "nameNotInFamilyFormicidae";
    public static final String nonValidWorldantsDup = "nonValidWorldantsDup";
    public static final String badRankList = "badRankList";    
    public static final String noRecordsProcessed = "noRecordsProcessed";
    public static final String codeNotFoundInLine = "codeNotFoundInLine";
    public static final String nonAntTaxa = "nonAntTaxa";
    /** 2026-10-22: a line given as an ant whose genus is not an ant genus in AntCat (e.g. Termes), or not a name. Kept. */
    public static final String genusNotInAntcat = "genusNotInAntcat";
    /** 2026-11-07: the species column holds a genus name (genus "Pyramica", species "strumigenys"). Kept. */
    public static final String speciesIsGenusName = "speciesIsGenusName";
    public static final String codeQuoteReplaced = "codeQuoteReplaced";
    public static final String invalidSpeciesName = "invalidSpeciesName";
    public static final String specialCharacterFound = "specialCharacterFound";
    public static final String specimenIdSpacesRemoved = "specimenIdSpacesRemoved";
    public static final String whitespaceInTaxonField = "whitespaceInTaxonField";
    public static final String garbledText = "garbledText";   // 2026-11-25, GarbledText: accents damaged before the upload
    public static final String invalidSpecimenCode = "invalidSpecimenCode";
    // public static final String  = "";
    
     
    /*
     * The specimens of each report line (Brian Fisher, 2026-10-21: the Name updates page's "N specimens"
     * list of codes on every specimen report). While a line of the file is read and saved, the specimen
     * upload sets its code here (setCurrentCode); every message added meanwhile records the code against its
     * report line, and each line ends with "N specimens" and the codes, collapsed (SpecimenCodes, the same
     * markup as nameUpdates.do). Codes link to the specimen page, plain for sections marked "(not uploaded)".
     * Sections whose lines already name the code (CODES_IN_LINE) get no list. Each line lists at most
     * SpecimenCodes.MAX_CODES codes and the whole report at most MAX_REPORT_CODES, so a CAS upload's report
     * (about 265,000 records) stays small; past that a line gives its count only.
     */
    public static final int MAX_REPORT_CODES = 10000;
    /** The most lines a section's details page lists; the rest are counted ("… and N more"). */
    public static final int MAX_DETAILS = 10000;

    /** Report section titles of the decisions of 2026-10-28 (Brian Fisher). */
    public static final String HYBRID_HEADING = "Hybrids: counted for their genus, not as a species";
    public static final String IDENTIFIED_ONLY_TO_GENUS_HEADING = "Identified only to genus: filed as indet";
    public static final String IDENTIFIED_ONLY_TO_SUBFAMILY_HEADING = "Identified only to subfamily: filed as (Subfamily) indet";
    public static final String SUBSPECIES_INDET_DROPPED_HEADING = "Name corrected: 'indet' in the subspecies column dropped";
    public static final String SPECIES_INDET_SUBSPECIES_IGNORED_HEADING = "Name corrected: species indet, subspecies ignored, filed as &lt;Genus&gt; (indet)";
    public static final String DATE_READ_AS_MONTH_DAY_HEADING = "Date read as month/day (please check)";
    public static final String DATE_MADE_FROM_YEAR_HEADING = "Date in 1905 that may be a year changed by a spreadsheet (please check)";
    public static final String CURRENT_VALID_NAME_NOT_IN_ANTWEB_HEADING = "Current valid name in AntCat not yet in AntWeb: kept under the uploaded name";
    /** Brian Fisher, 2026-10-30 (Phil Ward's upload: Schlettererius, Typhoctes, Pepsis...): a line whose name is not an ant
     *  (Taxon.isAnt: its subfamily is not an AntCat subfamily) is listed here once, a note; not under "Preferred
     *  Subfamily For Genus" or "Morpho Genera", and not counted as corrected. Was "Names not in Family Formicidae". */
    public static final String NOT_ANTS_HEADING = "Not ants (not in AntCat): loaded as uploaded";
    /** 2026-10-30: each column of the file that is not an AntWeb column, once (was "Unrecognized Column (ignored)",
     *  added once per line and column: 241,821 "lines" for a 24,219-line file with 10 such columns). */
    public static final String COLUMNS_IGNORED_HEADING = "Columns ignored (not AntWeb columns)";

    /** Sections whose lines already give the specimen code (or line number): no list added. */
    static final Set<String> CODES_IN_LINE = new HashSet<>(Arrays.asList(
        "codeNotFound", "emptyStringSubfamily", "genusOutsideNativeBioregion",
        "invalidLatLon", "invalidColumn", "specimenIdSpacesRemoved", "invalidSpecimenCode", "nonAntTaxa",
        "makeTaxonNameError", "latLonNotInCountryBounds", "latLonNotInAdm1Bounds", "codeNotFoundInLine", "badRankList",
        "databaseErrors", "futureDateDetermined", "futureDateCollected", "noRecordsProcessed", "extraCarriageReturn",
        "multipleBioregionsForNonIntroducedTaxa", "unrecognizedColumn", "subspeciesIndetDropped",
        "speciesIndetSubspeciesIgnored"));

    private String currentCode;
    private int reportCodesLeft = MAX_REPORT_CODES;

    /*
     * The line of the file each report line came from (Brian Fisher, 2026-10-29: the report's rows link to the line
     * as uploaded, logMgr.do?action=uploadLog, as the specimen page does). The specimen upload sets the line being
     * read (setCurrentLine); every message added meanwhile records it against its report line. At most
     * MAX_LINES_PER_ROW lines per report line and MAX_REPORT_LINES for the whole report are linked (a link is about
     * 150 bytes; a CAS report stays under a megabyte); past that a report line gives its count only.
     */
    public static final int MAX_LINES_PER_ROW = 50;
    public static final int MAX_REPORT_LINES = 5000;
    private int currentLine = 0;
    private int reportLinesLeft = MAX_REPORT_LINES;

    /** The line number (as counted by the upload, the specimen's line_num) of the line being read, 0 between lines. */
    public void setCurrentLine(int lineNum) {
        currentLine = Math.max(lineNum, 0);
    }
    public int getCurrentLine() {
        return currentLine;
    }

    /** The code of the specimen line being read and saved, or null between lines (see above). */
    public void setCurrentCode(String code) {
        currentCode = code == null || code.isBlank() ? null : code;
    }
    public String getCurrentCode() {
        return currentCode;
    }

    /** Records a specimen code for a report line without adding to the line's total (for lines made after the
     *  file is read, such as the morpho genera, whose codes are read in one query). */
    public void addCode(String key, String line, String code) {
        Test test = getTest(key);
        if (test != null) test.recordCode(line, code);
    }

    /** Specimen code links (HTML) folded under "N specimens", like SpecimenCodes.html. One code per value: the only
     *  caller, SpecimenUploadProcess, adds the specimen's code link for each genusOutsideNativeBioregion line. */
    static String foldedSpecimens(List<String> codeLinks) {
        int n = codeLinks.size();
        return "<details class=\"specimen-codes\" style=\"display:inline\"><summary>" + String.format("%,d", n)
            + (n == 1 ? " specimen" : " specimens") + "</summary>" + String.join(", ", codeLinks) + "</details>";
    }

    /** The "N specimens" list of one report line, within the report's limit. */
    private String codesHtml(Test test, String line) {
        SpecimenCodes codes = test.codesByLine.get(line);
        if (codes == null || codes.count() == 0) return "";
        List<String> list = codes.codes();
        int n = Math.min(list.size(), Math.max(reportCodesLeft, 0));
        reportCodesLeft -= n;
        return SpecimenCodes.html(codes.count(), list.subList(0, n), AntwebProps.getDomainApp(), test.linkCodes());
    }

    // All of the tests below should have constants above, and vice versa.
    public void init() {
        s_message = null;
        s_messages = new Vector<>();
        s_errors = new Vector<>();
        flags = new HashMap<>();
        currentCode = null;
        reportCodesLeft = MAX_REPORT_CODES;
        currentLine = 0;
        reportLinesLeft = MAX_REPORT_LINES;
        refusedUnknownAdm1 = 0;
        refusedOutsidePlace = 0;
        garbledValues = 0;
        sectionByKey.clear();
        addTests();
    }

    private void addTests() {

      testList.add(new Test(noRecordsProcessed, STR, "<b>Rollback occurred. <font color=red>(not uploaded)</font></b>"));
      testList.add(new Test(duplicateEntries, SET, "<b>Duplicate Entries <font color=red>(not uploaded)</font></b>"));
      testList.add(new Test(invalidSubfamily, SET, "<b>Invalid Subfamily <font color=red>(not uploaded)</font></b>"));
      testList.add(new Test(invalidSubfamilyMap, MAP, "<b>Invalid Subfamily <font color=red>(not uploaded)</font></b>"));
      testList.add(new Test(generaAreHomonyms, SET, "<b>The Following Genera are Homonyms <font color=red>(not uploaded)</font></b>"));
      testList.add(new Test(invalidSubfamilyForGenus, SET, "<b>Invalid Subfamily For Genus <font color=red>(not uploaded)</font></b>"));
      testList.add(new Test(noValidSubfamilyForGenus, SET, "<b>No valid Subfamily For Genus <font color=red>(not uploaded)</font></b>"));
      testList.add(new Test(nonAntSubfamilyUnderFormicidae, SET, "<b>Not an ant subfamily, but filed as an ant (family Formicidae or none) <font color=red>(not uploaded)</font></b>"));
      testList.add(new Test(knownNonAntGenusUnderFormicidae, SET, "<b>Not an ant genus, but filed as an ant (family Formicidae or none) <font color=red>(not uploaded)</font></b>"));
      testList.add(new Test(synonymGenusReplaced, SET, "<b>Synonymized genus replaced with current valid genus from AntCat.org <font color=green>(uploaded)</font></b>"));
      testList.add(new Test(genusConceptReplaced, SET, "<b>Old genus concept: morphospecies or indet filed under the genus AntCat now uses in this region <font color=green>(uploaded)</font></b>"));
      testList.add(new Test(preferredSubfamilyForGenusReplaced, SET, "<b>Preferred Subfamily For Genus <font color=green>(uploaded)</font></b>"));
      testList.add(new Test(invalidSubfamilyForGenusReplaced, MAP, "<b>Invalid Subfamily for Genus.  Submitted subfamily replaced with valid subfamily <font color=green>(uploaded)</font></b>"));
      testList.add(new Test(databaseErrors, SET, "<b>Database Errors <font color=red>(not uploaded)</font></b>"));
      testList.add(new Test(futureDateCollected, SET, "<b>Date Collected (start or end) is in the future <font color=green>(uploaded)</font></b>"));
      testList.add(new Test(futureDateDetermined, SET, "<b>Date Determined is in the future <font color=green>(uploaded)</font></b>"));
      // Names of two or more AntCat taxa, and names AntCat has only as a junior homonym: SharedNameReport,
      // the same lines as the Name updates page (2026-10-20; replaces "Taxon names recognized as Homonyms").
      testList.add(new Test(sharedNameKept, SET, "<b>" + SharedNameReport.UPLOAD_HEADING + " <font color=green>(uploaded)</font></b>"));
      testList.add(new Test(taxonNamesAreHomonyms, SET, "<b>" + SharedNameReport.HOMONYM_ONLY_HEADING + " <font color=green>(uploaded)</font></b>"));
      testList.add(new Test(unavailableQuadrinomial, SET, "<b>Unavailable quadrinomial. Submission <font color=green>(uploaded)</font></b>"));
      testList.add(new Test(unrecognizedInvalidSpecies, SET, "<b>Unrecognized Invalid species.  Names not found in AntCat.org. Submission <font color=green>(uploaded)</font></b>"));
      testList.add(new Test(recognizedInvalidSpecies, SET, "<b>Recognized invalid species.  Submission replaced with current valid name from AntCat.org <font color=green>(uploaded)</font></b>"));
      testList.add(new Test(respelledInAntcat, SET, "<b>Spelling changed in AntCat.org. Submission filed under the new spelling <font color=green>(uploaded)</font></b>"));
      testList.add(new Test(currentValidNameNotInAntweb, SET, "<b>" + CURRENT_VALID_NAME_NOT_IN_ANTWEB_HEADING + " <font color=green>(uploaded)</font></b>"));
      testList.add(new Test(taxonNameNotFoundInBolton, SET, "<b>Taxon names not found in Bolton World Catalog <font color=green>(uploaded)</font></b>"));
      testList.add(new Test(taxonNameNotFoundInAntcatUpload, SET, "<b>Taxon names not found in Antcat upload <font color=red>(not uploaded)</font></b>"));
      testList.add(new Test(taxonNamesUpdatedToBeCurrentValidName, SET, "<b>Taxon names that need to be updated to current valid name<font color=green>(uploaded)</font></b>"));
      testList.add(new Test(countryMissing, NUM, "<b>Country is missing <font color=green>(uploaded)</font></b>"));
      testList.add(new Test(adm1Missing, SET, "<b>Adm1 is missing, but expected for these countries <font color=green>(uploaded)</font></b>"));
      testList.add(new Test(countryNotFound, SET, "<b>Country not found</b>"));
      testList.add(new Test(antcatPlaceNotKnown, SET, "<b>" + ANTCAT_PLACE_NOT_KNOWN_HEADING + "</b>"));
      testList.add(new Test(notValidBioregion, STR, "<b>Not valid AntWeb Biogeographic Regions</b> "));
      //testList.add(new Test(adm1UpgradeToIsland, STR, "<b>Adm1 upgraded to Island Country</b>"));
      testList.add(new Test(notValidCountries, STR, "<b>Not AntWeb valid countries</b>"));
      testList.add(new Test(countrySpellingCorrected, SET, "<b>Country written with other capitals, accents or blanks <font color=green>(uploaded in AntWeb's spelling)</font></b>"));
      testList.add(new Test(adm1NameCorrected, SET, "<b>adm1 recognized under another name <font color=green>(uploaded under AntWeb's adm1)</font></b>"));
      testList.add(new Test(adm1SpellingStored, SET, "<b>adm1 written with other capitals, accents or punctuation <font color=green>(uploaded in AntWeb's spelling)</font></b>"));
      testList.add(new Test(adm2GivenAsAdm1, SET, "<b>adm2 written in the Adm1 column <font color=green>(uploaded under its adm1)</font></b>"));
      testList.add(new Test(invalidLatLon, STR, "<b>Invalid lat/lon <font color=red>(not uploaded)</font></b>"));
      testList.add(new Test(unrecognizedColumn, STR, "<b>" + COLUMNS_IGNORED_HEADING + "</b>"));
      testList.add(new Test(invalidColumn, SET, "<b>Invalid Column Count <font color=red>(not uploaded)</font></b>"));
      testList.add(new Test(notValidAdm1, STR, "<b>Not valid AntWeb adm1</b> <font color=green>(uploaded as sent; where there are coordinates, AntWeb sets the adm1 from them the next morning and keeps your text)</font>: click a name to see the country's adm1 names"));   // no request to fix what AntWeb handles (Brian Fisher, 2026-11-21; review of #420)
      //testList.add(new Test(noCasteNotes, STR, "<b>No life stage/sex data. Undiscernable <a href='" + AntwebProps.getDomainApp() + "/casteDisplayPage.do'>caste</a></b>"));
      testList.add(new Test(unrecognizedCaste, STR, "<b>Unrecognized Caste</b>")); // Not a recognized <a href='" + AntwebProps.getDomainApp() + "/casteList.do'>caste</a>
      testList.add(new Test(invalidDateCollectedStart, STR, "<b>Invalid Date Collected Start <font color=green>(uploaded without this date)</font></b>"));
      testList.add(new Test(invalidDateCollectedEnd, STR, "<b>Invalid Date Collected End <font color=green>(uploaded without this date)</font></b>"));
      testList.add(new Test(invalidDateDetermined , STR, "<b>Invalid Date Determined <font color=green>(uploaded without this date)</font></b>"));
      testList.add(new Test(dateReadAsMonthDay, SET, "<b>" + DATE_READ_AS_MONTH_DAY_HEADING + " <font color=green>(uploaded)</font></b>"));
      testList.add(new Test(dateMadeFromYear, SET, "<b>" + DATE_MADE_FROM_YEAR_HEADING + " <font color=green>(uploaded)</font></b>"));
      testList.add(new Test(makeTaxonNameError, STR, "<b>Error constructing taxon name <font color=red>(not uploaded)</font></b>"));
      testList.add(new Test(latLonNotInCountryBounds, STR, "<b>Lat/Long not within country's bounds</b>", "red"));
      testList.add(new Test(latLonNotInAdm1Bounds, STR, "<b>Lat/Long not within adm1's bounds</b>", "red"));
      //testList.add(new Test(nonASCII, SET, "<b>Non ASCII TaxonNames <font color=red>(not uploaded)</font></b>"));
      testList.add(new Test(incorrectElevationFormat, STR, "<b>Incorrect elevation format</b>"));
      testList.add(new Test(codeNotFound, "set", "<b>Code not found <font color=red>(not uploaded)</font></b>"));
      testList.add(new Test(emptyStringSubfamily, "set", "<b>Empty String Subfamily <font color=red>(not uploaded)</font></b>"));
      testList.add(new Test(hybrid, SET, "<b>" + HYBRID_HEADING + " <font color=green>(uploaded)</font></b>"));
      testList.add(new Test(identifiedOnlyToGenus, SET, "<b>" + IDENTIFIED_ONLY_TO_GENUS_HEADING + " <font color=green>(uploaded)</font></b>"));
      testList.add(new Test(identifiedOnlyToSubfamily, SET, "<b>" + IDENTIFIED_ONLY_TO_SUBFAMILY_HEADING + " <font color=green>(uploaded)</font></b>"));
      testList.add(new Test(subspeciesIndetDropped, SET, "<b>" + SUBSPECIES_INDET_DROPPED_HEADING + " <font color=green>(uploaded)</font></b>"));
      testList.add(new Test(speciesIndetSubspeciesIgnored, SET, "<b>" + SPECIES_INDET_SUBSPECIES_IGNORED_HEADING + " <font color=green>(uploaded)</font></b>"));
      testList.add(new Test(subfamilyForGenusFoundInHomonym, "set", "<b>Subfamily For Genus Found in Homonym <font color=green>(uploaded)</font></b>"));
      testList.add(new Test(subfamilyGenusComboNotInBolton, MAP, "<b>Taxon Subfamily / Genus combinations not found in Bolton World Catalog <font color=green>(uploaded)</font></b>"));
      testList.add(new Test(genusOutsideNativeBioregion, MAP, "<b>Genus found outside of known native biogeographic region</b>", "red"));
      testList.add(new Test(badQuotations, MAP, "<b>Data field should not be in quotations <font color=red>(not uploaded)</font></b>"));
      testList.add(new Test(troubleParsingLines, STR, "<b>Trouble parsing lines</b>"));
      testList.add(new Test(duplicatedRecord, MAP, "<b>Duplicated record</b>"));
      testList.add(new Test(multipleBioregionsForNonIntroducedTaxa, SET, "<b>Multiple bioregions for non-introduced taxa</b>"));
      testList.add(new Test(parsingErrors, STR, "<b>Parsing Errors (bad rank?) - <font color=red>(not uploaded)</font></b>"));
      testList.add(new Test(extraCarriageReturn, SET, "<b>Extra Carriage Return? (inconsistent column count) in specimen records <font color=red>(not uploaded)</font></b>"));     
      testList.add(new Test(correctedBioregion, SET, "<b>Corrected <a href='" + AntwebProps.getDomainApp() + "/bioregionCountryList.do'>Biogeographic Regions</a></b>"));
      testList.add(new Test(groupMorphoGenera, SET, "<b>Morpho Genera (containing non-alphabetic characters) <font color=green>(uploaded)</font></b>"));
// These should be at the end of the report
      testList.add(new Test(nameNotInFamilyFormicidae, SET, "<b>" + NOT_ANTS_HEADING + "</b>"));
      testList.add(new Test(nonValidWorldantsDup, SET, "<b>Worldants record is not valid and is duplicated <font color=red>(not uploaded)</font></b>"));
      testList.add(new Test(badRankList, SET, "<b>Parsing Errors (bad rank) <font color=red>(not uploaded)</font></b>"));
      testList.add(new Test(codeNotFoundInLine, SET, "<b>Code not found <font color=red>(fix these)</font></b>"));     
      testList.add(new Test(nonAntTaxa, SET, "<b>Non-ant taxa <font color=green>(uploaded)</font></b>"));     
      testList.add(new Test(codeQuoteReplaced, SET, "<b>Locality or collection code with a double quote: each quote was replaced by - <font color=green>(uploaded)</font></b>"));
      testList.add(new Test(genusNotInAntcat, SET, "<b>Genus not in AntCat (not an ant?) <font color=green>(uploaded)</font></b>"));
      testList.add(new Test(speciesIsGenusName, SET, "<b>Species column holds a genus name: check the genus and species columns <font color=green>(uploaded)</font></b>"));
      testList.add(new Test(invalidSpeciesName, SET, "<b>Invalid species name <font color=red>(not uploaded)</font></b>"));

      testList.add(new Test(specialCharacterFound, SET, "<b>Special Character Found <font color=red>(not uploaded)</font></b>"));
			testList.add(new Test(specimenIdSpacesRemoved, SET, "<b>Spaces removed from specimen code (auto-corrected — please fix your source data)</b>"));
      testList.add(new Test(garbledText, SET, "<b>Garbled characters: accented letters were damaged before the upload <font color=green>(uploaded as sent)</font> — please save your source file as UTF-8 with the letters restored and upload again (column: value; the first " + SpecimenUploadParse.GARBLED_SHOWN + ")</b>"));
      testList.add(new Test(whitespaceInTaxonField, SET, "<b>Whitespace in taxonomic field <font color=red>(not uploaded)</font> — please fix your source data</b>"));
      testList.add(new Test(invalidSpecimenCode, SET, "<b>Specimen code with characters other than letters, digits and . _ : / ( ) # + - <font color=red>(not uploaded)</font> — please fix your source data</b>"));
    }     
    
    public static String getMessageDisplay(String key) {
      // Was new MessageMgr(), whose init() emptied the static error list of an upload running at that moment
      // (flagInclude.jsp calls this on every red-flagged specimen page).
      Test test = Headings.MGR.getTest(key);
      if (test != null) return test.getHeading();
      return key;
    }
    
    private Test getTest(String key) {
      for (Test test : testList) {
        if (test.getKey().equals(key)) 
          return test;
      }
      s_log.warn("getTest() Not supposed to happen. It did. Key:" + key);
      return null; // Never happen.
    }

    /** For tests: {lines kept for the details page, lines only counted}. */
    public int[] detailSizes(String key) {
      Test test = getTest(key);
      if (test == null) return new int[] {0, 0};
      return new int[] {test.details.size(), test.detailsMore};
    }

    public void addToMessages(String key) { 
      Test test = getTest(key);
      test.increment();
    }
    
    /** A counted message (NUM) whose detail page lists one line per occurrence (the specimen code; 2026-11-03). */
    public void addCountWithDetail(String key, String detail) {
      Test test = getTest(key);
      test.addDetail(detail);
      test.increment();
    }

    public void addToMessages(String key, String value) { 
        addToMessages(key, value, null);
    }

    public void addToMessages(String key, String value, String detail) { 
        Test test = getTest(key);
        if (value == null) value = "null";
        if (duplicateEntries.equals(key) && value.startsWith(DUPLICATE_OTHER_GROUP)) otherGroupDuplicates++;
        test.recordCode(value, currentCode);
        test.recordLine(value);
        test.add(value);
        test.addDetail(detail);
        test.increment();
    }
    
    /**
     * Adds a value once for the whole upload: a second add of the same value changes nothing, and no line or code is
     * recorded (2026-10-30: the columns of the file that are not AntWeb columns, counted as columns, not lines).
     */
    public void addToMessagesOnce(String key, String value) {
        Test test = getTest(key);
        if (test == null) return;
        if (value == null) value = "null";
        if (!test.onceValues.add(value)) return;
        test.add(value);
        test.increment();
    }

    /** A line of "Multiple bioregions for non-introduced taxa" (2026-10-30; was a bare "list" link): the taxon (a
     *  link, HTML) and its bioregions, as the database gives them ("Afrotropical,Malagasy"). */
    public static String multiBioregionLine(String taxonLinkHtml, String bioregions) {
        String regions = bioregions == null ? "" : String.join(", ", bioregions.split("\\s*,\\s*"));
        return taxonLinkHtml + ": " + Html.esc(regions);
    }

    public void addToMapMessages(String key, String key2, String value) { 
        Test test = getTest(key);
        if (value == null) value = "null";
        test.recordCode(key2, currentCode);
        test.recordLine(key2);
        test.add(key2, value);
        test.increment();
    }
   
    public String getMessagesReport() {        
      String logString = "";
      if (messageStr != null) {
        logString += messageStr;
      }

      if (hasErrors()) {
          logString += getErrorsReport();
      }

      Vector<String> messages = getMessages();
      boolean hasMessages = !messages.isEmpty();

      logString += "<h3>Errors:</h3>"; //<pre>
      int i = 0;
      for (String message : messages) {
  		  ++i;
		  //A.log("getMessagesReport() i:" + i + " message:" + message);
		  if (i > 1) logString += "<br><br>";
		  logString += "\r\r<b>" + i + "</b>:" + message;
      }

	  logString += "<h3>Passed Tests:</h3>";
	  i = 0;
	  for (Test test : getTests()) {
		  if (!test.isPassed()) continue;
		  ++i;
		  if (i > 1) logString += "<br>";
		  logString += "\r\r&nbsp;<b> " + i + "</b>:" + test.getHeading();
	  }          

	  //A.log("getMessagesReport() logString:" + logString);
      return logString;
    }

    public void compileMessages(Group group) {
      // Called from SpecimenUpload, where this code used to live.
      
        if (s_message != null) {
          getMessages().add(s_message);
        }

        int i = 0;
        for (Test test : getTests()) {
          ++i;
          test.setGroup(group);
          String message = test.toString();
          //A.log("MessageMgr.compileMessages() i:" + i + " count:" + test.getCount() + " key:" + test.getKey() + " type:" +  test.getType() + " test:" + test + " message:" + message);
          if (message != null) {
            //if (SET.equals(test.getType())) {
              // then add the total. Can't do it later for this type.
              //message += "total:" + test.getCount() + ")";
            //}
            if ("red".equals(test.getFlag())) {
              message = " <a title='Item uploaded but until the issue is resolved the item will be innaccessible through most AntWeb services.'><font color=red>(Red Flag)</font></a>" + message;
              addToRedFlagCount(test.getCount());
            }
            getMessages().add(message);
          }
        }  
                
        Integer introducedCount = flags.get("is_introduced");
        if (introducedCount != null && introducedCount > 0) {
          String curiousQuery = AntwebProps.getDomainApp() + "/list.do?action=introducedSpecimen&groupId=" + group.getId(); 
          String listLink = "<a href='" + curiousQuery + "'>list</a>";
          String message = " <b>Some specimens were flagged as introduced (total:" + introducedCount + "):</b> " + listLink;
          getMessages().add(message);
        }

        Integer noCasteNotesCount = flags.get("noCasteNotes");
        if (noCasteNotesCount != null && noCasteNotesCount > 0) {
          //String curiousQuery = AntwebProps.getDomainApp() + "/list.do?action=introducedSpecimen&groupId=" + group.getId(); 
          //String listLink = "<a href='" + curiousQuery + "'>list</a>";
          String message = " <b><a href='" + AntwebProps.getDomainApp() + "/casteDisplayPage.do'>Caste</a> is indiscernable (No life stage/sex data) (total:" + noCasteNotesCount + ").</b>"; // + listLink;  
          getMessages().add(message);
        }          
    }
    
    /*
     * The upload-complete email's summary (Brian Fisher, 2026-10-29; UploadNotice.attentionSummary()): how many
     * lines of the report need the curator's attention, so no one has to write to curators about small mistakes.
     *   not loaded: every section marked "(not uploaded)", and "Code not found (fix these)" (a line without a code).
     *   corrected:  the sections where AntWeb changed what the curator wrote and loaded the line (CORRECTED). A country
     *               or adm1 loaded under AntWeb's name from another name or spelling is not a correction: it is in the
     *               Recognized group (RECOGNIZED_SECTIONS, 2026-11-21), nothing for the curator to fix.
     * Red-flagged specimens are counted by compileMessages() (getRedFlagCount()). Every other section is a note
     * (adm1 or country not recognised, names not in AntCat, bioregion filled from the country, ...) and is not
     * counted: the email links to the report, which lists them.
     * The counts are the times a section was added to, which is once per line of the file.
     */
    public static final Set<String> CORRECTED = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList(
        subspeciesIndetDropped, speciesIndetSubspeciesIgnored,      // "Name corrected: ..."
        synonymGenusReplaced, recognizedInvalidSpecies,             // replaced with the current valid name
        genusConceptReplaced,                                       // old genus concept (GenusConceptRule)
        preferredSubfamilyForGenusReplaced, invalidSubfamilyForGenusReplaced,
        specimenIdSpacesRemoved, codeQuoteReplaced,                 // code changed
        invalidDateCollectedStart, invalidDateCollectedEnd, invalidDateDetermined))); // uploaded without the date

    /*
     * Brian Fisher, 2026-11-02 (Michele Esposito found the report overwhelming): name changes matter most, duplicates
     * of other collections' codes do not. Lines filed under AntCat's current name (or genus, or the genus's subfamily)
     * are "name changes", reported first and counted on their own; a duplicate of a code another group uploaded is
     * "already in AntWeb": nothing the curator can do, so it is not counted as not loaded (DUPLICATE_OTHER_GROUP).
     * A code given twice in the curator's own file stays "not loaded".
     */
    public static final Set<String> NAME_CHANGES = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList(
        recognizedInvalidSpecies, synonymGenusReplaced, preferredSubfamilyForGenusReplaced, invalidSubfamilyForGenusReplaced)));
    public static final String NAME_CHANGE = "nameChange";
    public static final String ALREADY_IN_ANTWEB = "alreadyInAntweb";
    /** The start of a duplicate row whose code another group uploaded (AntwebUpload.duplicateHolder). */
    public static final String DUPLICATE_OTHER_GROUP = "Code already in AntWeb, uploaded by ";
    private int otherGroupDuplicates = 0;

    /** "nameChange", "notLoaded", "corrected" or null (a note) for a report section (see CORRECTED, NAME_CHANGES). */
    public static String attention(String key, String heading) {
      if (NAME_CHANGES.contains(key)) return NAME_CHANGE;
      if (CORRECTED.contains(key)) return "corrected";
      if (codeNotFoundInLine.equals(key) || (heading != null && heading.contains("(not uploaded)"))) return "notLoaded";
      return null;
    }

    private int attentionCount(String kind) {
      int n = 0;
      for (Test test : getTests()) {
        if (kind.equals(attention(test.getKey(), test.getHeading()))) n += test.getCount();
      }
      return n;
    }

    /** Lines of the file not loaded, as listed in the report's "(not uploaded)" sections, without the codes other
     *  groups uploaded first (getAlreadyInAntwebCount). */
    public int getNotLoadedCount() {
      return Math.max(attentionCount("notLoaded") - otherGroupDuplicates, 0);
    }

    /** Lines not loaded because another group already uploaded the code (nothing for the curator to do). */
    public int getAlreadyInAntwebCount() {
      return otherGroupDuplicates;
    }

    /** Lines filed under AntCat's current valid name, genus or subfamily (NAME_CHANGES). */
    public int getNameChangeCount() {
      return attentionCount(NAME_CHANGE);
    }

    /** Lines loaded after AntWeb changed what the curator wrote (CORRECTED), other than name changes. */
    public int getCorrectedCount() {
      return attentionCount("corrected");
    }

    /** The place sections of the upload-complete email's summary (2026-11-27): specimens whose adm1 AntWeb does not
     *  know, whose coordinates lie outside their country or adm1, and values with damaged accents. */
    public int getUnknownAdm1Count() { return Math.max(sectionCount(notValidAdm1) - refusedUnknownAdm1, 0); }
    public int getOutsidePlaceCount() { return Math.max(placeCounts()[1] - refusedOutsidePlace, 0); }
    /** The lines of the two coordinates-outside sections, refused lines included (as getRedFlagCount counts them). */
    public int getOutsidePlaceLines() { return placeCounts()[1]; }
    /** The two place counts now (adm1 not known, outside the country or adm1), taken when a line starts (SpecimenUploadParse). */
    public int[] placeCounts() {
      return new int[] {sectionCount(notValidAdm1), sectionCount(latLonNotInCountryBounds) + sectionCount(latLonNotInAdm1Bounds)};
    }
    /** A line refused after its place checks (review of #420): what it added to the place sections is not a specimen,
     *  so the email does not count it. The report still lists the line. */
    public void uncountRefusedPlaces(int[] atLineStart) {
      if (atLineStart == null) return;
      int[] now = placeCounts();
      refusedUnknownAdm1 += Math.max(now[0] - atLineStart[0], 0);
      refusedOutsidePlace += Math.max(now[1] - atLineStart[1], 0);
    }
    private int refusedUnknownAdm1 = 0, refusedOutsidePlace = 0;
    /** A further line with a value already listed: its code and its file line, without adding to the section's count. */
    public void addRepeat(String key, String value) {
      Test test = getTest(key);
      if (test == null) return;
      test.recordCode(value, currentCode);
      test.recordLine(value);
    }
    /** The different values with damaged accents (GarbledText), not only the first ones the report lists (review of #420). */
    public int getGarbledCount() { return garbledValues; }
    private int garbledValues = 0;
    public void countGarbled() { ++garbledValues; }
    /** The damaged-accents section's count, in the report and its notes tile: every different value the upload counted
     *  (countGarbled), or the values listed when nothing was counted that way. */
    private int garbledSectionCount(Test test) { return garbledValues > 0 ? garbledValues : test.getCount(); }

    private int sectionCount(String key) {
      // placeCounts() runs for every line of a file (a CAS file has 265,000): the three sections are looked up once
      Test test = sectionByKey.get(key);
      if (test == null) {
        for (Test t : getTests()) {
          if (key.equals(t.getKey())) { test = t; sectionByKey.put(key, t); break; }
        }
      }
      return test == null ? 0 : test.getCount();
    }
    private final HashMap<String, Test> sectionByKey = new HashMap<>();

    /** Lines in the report's other sections (notes: neither corrected, not loaded nor red-flagged), with the
     *  specimens flagged as introduced and those whose caste is indiscernible. */
    public int getNoteCount() {
      int n = 0;
      for (Test test : getTests()) {
        if (NOTE.equals(kind(test))) n += garbledText.equals(test.getKey()) ? garbledSectionCount(test) : test.getCount();   // as its section (reportSections)
      }
      for (String flag : new String[] {"is_introduced", "noCasteNotes"}) {
        Integer c = flags.get(flag);
        if (c != null && c > 0) n += c;
      }
      return n;
    }

    /*
     * The upload report's groups (UploadReportPage, 2026-10-29), from the same rule as the email's counts:
     * attention() first ("notLoaded", "corrected"); of the other sections, the red-flagged ones (their specimens
     * are counted by getRedFlagCount()) and the notes.
     */
    public static final String NOT_LOADED = "notLoaded";
    public static final String CORRECTED_KIND = "corrected";
    public static final String RED_FLAG = "redFlag";
    public static final String NOTE = "note";
    /** 2026-11-21 (Brian Fisher: "I don't think we should tell uploaders to change their data if we recognize their
     *  adm1s"; a curator cannot get a report with 5,000 things to fix): a country or adm1 AntWeb recognized under
     *  another name or another spelling is loaded under AntWeb's name and listed in its own group, "nothing to fix";
     *  it is no longer counted as corrected (before: CORRECTED, "Other corrections (please fix in your data)"). */
    public static final String RECOGNIZED = "recognized";
    public static final Set<String> RECOGNIZED_SECTIONS = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList(
        countrySpellingCorrected, adm1NameCorrected, adm1SpellingStored, adm2GivenAsAdm1)));

    private static String kind(Test test) {
      String a = attention(test.getKey(), test.getHeading());
      if (a != null) return a;
      if (RECOGNIZED_SECTIONS.contains(test.getKey())) return RECOGNIZED;
      return "red".equals(test.getFlag()) ? RED_FLAG : NOTE;
    }

    /** Lines whose country or adm1 AntWeb recognized under another name or spelling (RECOGNIZED_SECTIONS). */
    public int getRecognizedCount() {
      int n = 0;
      for (Test test : getTests()) {
        if (RECOGNIZED.equals(kind(test))) n += test.getCount();
      }
      return n;
    }

    /** One section of the upload report: a check that found something. */
    public static final class ReportSection {
      public String key;
      /** The heading as before 2026-10-29, as HTML (MessageMgr's section texts, with their links). */
      public String headingHtml;
      /** NOT_LOADED, CORRECTED_KIND, RED_FLAG, RECOGNIZED or NOTE. */
      public String kind;
      /** The times the section was added to: once per line of the file (the email's counts); for "Columns ignored"
       *  the columns, for "Multiple bioregions" the taxa (unit). */
      public int count;
      /** What count counts, singular and plural: "line" (most sections), "column", "taxon". */
      public String unit = "line";
      public String units = "lines";
      /** A link to the section's details file, or null. */
      public String detailHref;
      /** A link that lists the section's specimens (country missing, introduced), or null. */
      public String listHref;
      public final List<ReportRow> rows = new ArrayList<>();
    }

    /** One row of a section: what the file said (and, for some, what AntWeb did), with its lines and specimens. */
    public static final class ReportRow {
      /** The report line as MessageMgr has always written it: HTML, escaped where it was added. */
      public String valueHtml;
      /** MAP sections: the values listed under the line's key (HTML). */
      public String detailHtml;
      /** "N specimens" and the collapsed codes (SpecimenCodes), or "". */
      public String codesHtml = "";
      /** {line_num, line as shown} of the first lines of the file this row came from. */
      public final List<int[]> lines = new ArrayList<>();
      /** All lines of the file this row came from (lines holds the first of them). */
      public int lineCount;
    }

    /**
     * The upload report's sections (UploadReportPage), in MessageMgr's order: every check that found something, and
     * the introduced and caste counts. Call after compileMessages(group) (the group, the details files and the
     * red-flag count are set there). The codes listed are limited again to MAX_REPORT_CODES for the whole report.
     */
    public List<ReportSection> reportSections() {
      reportCodesLeft = MAX_REPORT_CODES;
      List<ReportSection> sections = new ArrayList<>();
      for (Test test : getTests()) {
        if (test.getCount() <= 0 && test.isPassed()) continue;
        ReportSection sec = new ReportSection();
        sec.key = test.getKey();
        sec.headingHtml = test.getHeading();
        sec.kind = kind(test);
        sec.count = Math.max(test.getCount(), 1);
        if (unrecognizedColumn.equals(test.getKey())) {
          sec.unit = "column";
          sec.units = "columns";
        } else if (garbledText.equals(test.getKey())) {
          // every different value, as the email counts them, not only the GARBLED_SHOWN listed (review of #420)
          sec.unit = "value";
          sec.units = "values";
          sec.count = Math.max(garbledSectionCount(test), 1);
        } else if (multipleBioregionsForNonIntroducedTaxa.equals(test.getKey())) {
          sec.unit = "taxon";
          sec.units = "taxa";
          if (test.getGroup() != null) sec.listHref = AntwebProps.getDomainApp() + "/list.do?action=multiBioregionTaxaList&groupId=" + test.getGroup().getId();
        }
        if (test.getGroup() != null && !test.details.isEmpty()) {
          sec.detailHref = AntwebProps.getDomainApp() + "/web/log/detail/" + test.getKey() + test.getGroup().getId() + ".html";
          test.writeDetails();   // the page the link opens; written once per upload (toString may have written it already)
        }
        if (countryMissing.equals(test.getKey()) && test.getGroup() != null) {
          String groupName = test.getGroup().getName();
          sec.listHref = AntwebProps.getDomainApp() + "/advancedSearch.do?searchMethod=advancedSearch&advanced=true&country=null&groupName="
              + (groupName == null ? "" : HttpUtil.encode(groupName));
        }
        // the page where the curator marks a date "Checked, right" (D-742)
        if (dateMadeFromYear.equals(test.getKey()) && test.getGroup() != null) {
          sec.listHref = AntwebProps.getDomainApp() + "/datesToCheck.do?groupId=" + test.getGroup().getId();
        }
        test.addRows(sec);
        sections.add(sec);
      }
      Integer introduced = flags.get("is_introduced");
      if (introduced != null && introduced > 0) {
        ReportSection sec = new ReportSection();
        sec.key = "introduced";
        sec.headingHtml = "Some specimens were flagged as introduced";
        sec.kind = NOTE;
        sec.count = introduced;
        Group group = testList.isEmpty() ? null : testList.get(0).getGroup();
        if (group != null) sec.listHref = AntwebProps.getDomainApp() + "/list.do?action=introducedSpecimen&groupId=" + group.getId();
        sections.add(sec);
      }
      Integer noCaste = flags.get("noCasteNotes");
      if (noCaste != null && noCaste > 0) {
        ReportSection sec = new ReportSection();
        sec.key = "noCasteNotes";
        sec.headingHtml = "<a href='" + AntwebProps.getDomainApp() + "/casteDisplayPage.do'>Caste</a> is indiscernable (No life stage/sex data)";
        sec.kind = NOTE;
        sec.count = noCaste;
        sections.add(sec);
      }
      return sections;
    }

    /** The headings of the checks that found nothing, in MessageMgr's order (HTML). */
    public List<String> passedHeadings() {
      List<String> list = new ArrayList<>();
      for (Test test : getTests()) {
        if (test.isPassed() && test.getCount() <= 0) list.add(test.getHeading());
      }
      return list;
    }

    /** The show-stopper message of the upload (a bad column, for instance), or null. */
    public static String getStopMessage() {
      return s_message;
    }

    /** The section keys and their attention kind (for tests). */
    public Map<String, String> attentionByKey() {
      Map<String, String> m = new LinkedHashMap<>();
      for (Test test : getTests()) m.put(test.getKey(), attention(test.getKey(), test.getHeading()));
      return m;
    }

    int redFlagCount = 0;
    public void addToRedFlagCount(int c) {
      redFlagCount = redFlagCount + c;
    }
    public int getRedFlagCount() {
      return redFlagCount;
    }
    
    class Test {
      boolean isPassed = true;
      int addCount = 0;
      Group group;
      final String key;
      final String type;
      final String heading;
      String flag;

      String getFlag() { return flag; }
      int count = 0;

      final HashMap<String, TreeSet<String>> messageStringHash = new HashMap<>();
      final HashMap<String, HashSet<String>> messageSetsHash = new HashMap<>();
      final HashMap<String, HashMap<String, HashSet<String>>> messageMapsHash = new HashMap<>();

      final Vector<String> details = new Vector<>();
      int detailsMore = 0;            // details past MAX_DETAILS, counted only
      boolean detailsWritten = false; // the details page is written once (toString and reportSections both ask)

      /** The values added with addToMessagesOnce. */
      final HashSet<String> onceValues = new HashSet<>();

      /** Report line (value, or the bold key of a MAP line) -> its specimens. */
      final HashMap<String, SpecimenCodes> codesByLine = new HashMap<>();

      /** Report line -> the lines of the file it came from: {line_num, line as shown}, at most MAX_LINES_PER_ROW each. */
      final HashMap<String, List<int[]>> fileLinesByLine = new HashMap<>();
      final HashMap<String, Integer> fileLineCounts = new HashMap<>();

      void recordLine(String line) {
        if (currentLine <= 0 || line == null) return;
        List<int[]> lines = fileLinesByLine.computeIfAbsent(line, k -> new ArrayList<>());
        if (!lines.isEmpty() && lines.get(lines.size() - 1)[0] == currentLine) return;   // the same line twice
        fileLineCounts.merge(line, 1, Integer::sum);
        if (lines.size() < MAX_LINES_PER_ROW && reportLinesLeft > 0) {
          lines.add(new int[] {currentLine, LineNumMgr.getDisplayLineNum(currentLine)});
          --reportLinesLeft;
        }
      }

      void recordCode(String line, String code) {
        if (code == null || line == null || CODES_IN_LINE.contains(key)) return;
        codesByLine.computeIfAbsent(line, k -> new SpecimenCodes()).add(code);
      }

      /** Codes link to the specimen page unless the section's specimens were not uploaded. */
      boolean linkCodes() {
        return heading == null || !heading.contains("not uploaded");
      }

      Test(String key, String type, String heading, String flag) {
        this(key, type, heading);
        this.flag = flag;
      }
      
      Test(String key, String type, String heading) {
        // type should be in {"String", "Set", "Hash")
        this.key = key;
        this.type = type;
        this.heading = heading;
      }
      
      boolean isPassed() {
        return isPassed;
      }
      
      void setGroup(Group group) {
        this.group = group;
      }
      Group getGroup() {
        return this.group;
      }
            
      String getKey() {
        return key;
      }
      String getHeading() {
        return heading;
      }
      String getType() {
        return type;
      }      
      void increment() {
        ++count;
      }
      int getCount() {
        return count;
      }
      
      /* 
      Details are written to a log file which is linked to from the Upload Report.
      These are allowed to get long without mussing up the report.      
      */
      void addDetail(String detail) {
        if (detail == null) return;
        detailsWritten = false;
        // At most MAX_DETAILS lines (a CAS upload has ~270,000 lines; 2026-11-03 review): the rest only counted.
        if (details.size() < MAX_DETAILS) details.add(detail);
        else detailsMore++;
      }

      void writeDetails() {
        if (detailsWritten) return;
        if (details.size() > 0) {
            detailsWritten = true;
            // Written as .html (never .jsp: a .jsp under the web root is compiled and run by
            // Tomcat), with each curator-supplied detail HTML-escaped.
            String fileName = "detail/" + getKey() + getGroup().getId() + ".html";
            LogMgr.emptyLog(fileName);
            LogMgr.emptyLog("detail/" + getKey() + getGroup().getId() + ".jsp"); // old-style copy
            // one write for the whole page (was one per line)
            StringBuilder page = new StringBuilder("<html><head><meta charset=\"utf-8\"/></head><body>\n");
            for (String detail : details) page.append(Html.esc(detail)).append("<br>\n");
            if (detailsMore > 0) page.append(String.format("... and %,d more", detailsMore)).append("<br>\n");
            page.append("</body></html>");
            LogMgr.appendLog(fileName, page.toString());
        }
      }
      String getDetailLink() {
        if (getGroup() == null) return "";
        if (details.size() > 0) {
  	  	  return " (<a href='" + AntwebProps.getDomainApp() + "/web/log/detail/" + getKey() + getGroup().getId() + ".html'>details</a>)";
        }
        return "";
      }

      // STR or SET
      void add(String value) {
      
        if (value == null) {
          s_log.debug("MessageMgr.set() ignoring null");
        }
            
        isPassed = false;

        
        // A.log("MessageMgr.Test.add() key:" + key + " value:" + value);
        if (STR.equals(type)) {
		  if (messageStringHash.size() == maxMessageCount) s_log.warn("add() exceeeds maxMessageCount:");
		  if (messageStringHash.size() > maxMessageCount) return;
	
		  //A.log("addToMessageStrings() key:" + key + " value:" + value);
		  if (!messageStringHash.containsKey(key)) {
    	 	++addCount;
			TreeSet<String> valueSet = new TreeSet<>();
			valueSet.add(value);
			messageStringHash.put(key, valueSet);
		  } else {
			TreeSet<String> valueSet = messageStringHash.get(key);
		    if (!valueSet.contains(value)) ++addCount;
			valueSet.add(value);
		  }
        } else if (SET.equals(type)) {
		  if (messageSetsHash.size() == maxMessageCount) s_log.warn("add() exceeeds maxMessageCount:");
		  if (messageSetsHash.size() > maxMessageCount) return;

		  if (!messageSetsHash.containsKey(key)) {
      	    ++addCount;
			HashSet<String> valueSet = new HashSet<>();
			valueSet.add(value);
			messageSetsHash.put(key, valueSet);
		  } else {
			HashSet<String> valueSet = messageSetsHash.get(key);
            if (!valueSet.contains(value)) ++addCount;
			valueSet.add(value);
		  }        
        }      
      }
      
      // MAP
      void add(String key2, String value) {
            
		 // A.log("MessageMgr.add() key:" + key + " key2:" + key2);
	
		  if (messageMapsHash.size() == maxMessageCount) s_log.warn("addToMessageMaps() exceeeds maxMessageCount:");
		  if (messageMapsHash.size() > maxMessageCount) return;
	
		  if (!messageMapsHash.containsKey(key)) {
            ++addCount;
			HashMap<String, HashSet<String>> valueMap = new HashMap<>();
			HashSet<String> valueSet = new HashSet<>();
			valueSet.add(value);
			valueMap.put(key2, valueSet);
			messageMapsHash.put(key, valueMap);
		  } else {
			HashMap<String, HashSet<String>> valueMap = messageMapsHash.get(key);
			if (!valueMap.containsKey(key2)) {
              ++addCount;
			  HashSet<String> valueSet = new HashSet<>();
			  valueSet.add(value);
			  valueMap.put(key2, valueSet);  
			} else {        
			  HashSet<String> valueSet = valueMap.get(key2);
			  if (valueSet == null) {
				s_log.error("addToMessageMaps() key:" + key + " key2:" + key2 + " value:" + value);
			  } else { 
				valueSet.add(value);
			  }
			}
		  }      
      }
      
      /** The rows of this section for the upload report (reportSections()), sorted as in toString(). */
      void addRows(ReportSection sec) {
        List<String> values = new ArrayList<>();
        Map<String, HashSet<String>> mapValues = null;
        if (messageStringHash.containsKey(key)) values.addAll(messageStringHash.get(key));
        if (messageSetsHash.containsKey(key)) values.addAll(messageSetsHash.get(key));
        if (messageMapsHash.containsKey(key)) {
          mapValues = messageMapsHash.get(key);
          values.addAll(mapValues.keySet());
        }
        // By what the reader sees (the values are HTML: a link's address would decide the order otherwise).
        values.sort(Comparator.comparing((String v) -> v.replaceAll("<[^>]*>", "").toLowerCase()).thenComparing(v -> v));
        for (String value : values) {
          ReportRow row = new ReportRow();
          row.valueHtml = value;
          if (mapValues != null) {
            List<String> under = new ArrayList<>(mapValues.get(value));
            Collections.sort(under);
            row.detailHtml = String.join(", ", under);
            // The specimens of a genus outside its native region folded under their number, as the other sections'
            // specimens (Michele Esposito, 2026-11-03: a block of codes then "+N more" was hard to read).
            if (genusOutsideNativeBioregion.equals(key) && !under.isEmpty()) row.detailHtml = foldedSpecimens(under);
          }
          row.codesHtml = codesHtml(this, value);
          List<int[]> lines = fileLinesByLine.get(value);
          if (lines != null) row.lines.addAll(lines);
          row.lineCount = fileLineCounts.getOrDefault(value, row.lines.size());
          sec.rows.add(row);
        }
      }

      public String toString() {
        writeDetails();
      
        String returnStr = null;

        // NUM
        if (count > 0) {
          //A.log("toString() heading:" + heading);
          returnStr = "";
          String groupName = group.getName();
          if (groupName != null) groupName = HttpUtil.encode(groupName);
          if ("countryMissing".equals(getKey())) {
            //A.log("MessageMgr.Test.toString() group:" + groupName);
            String countLink = "<a href='" + AntwebProps.getDomainApp() + "/advancedSearch.do?searchMethod=advancedSearch&advanced=true&country=null&groupName=" + groupName + "'>" + getCount() + "</a>";
            returnStr += "<b>" + getHeading() + ":" + countLink + "</b>";          
          } else {
            returnStr += "<b>" + getHeading() + ":" + getCount() + "</b>";          
          }
        }

        // STR
        if (messageStringHash.size() > 0) {
            returnStr = "";    
            Set<String> keySet = messageStringHash.keySet();
            ArrayList<String> list = new ArrayList<>(keySet);
            Collections.sort(list);
            for (String key : list) {
                TreeSet<String> values = messageStringHash.get(key);
                String messages = "&nbsp;";
                String listSize = "";
                if (addCount > 1) {
                  // Would be nice if this was accurate. 1: Duplicate Entries (not uploaded) (details)
                  // the value is always 1. Could we count correctly.
                  listSize = " (total:" + addCount + ")";
                }
                String detailLink = getDetailLink();
                
                //String flagLink = "";
                //if (...
                
                messages += "<b>" + getHeading() + detailLink + listSize + ": </b>";  // was with "["
				String delimiter = ", ";
                if ("unrecognizedCaste".equals(key)) delimiter = "; ";
                int i = 0;
                for (String value : values) {
                    ++i;
                    if (i > 1) messages += delimiter;
                    messages += value + codesHtml(this, value);
                }                    
                if (key.contains("lines")) messages += "<br>* line numbers are approximate";

				returnStr += messages;    
            } 
        }
        
        // SET
        if (messageSetsHash.size() > 0) {
            returnStr = "";    
            Set<String> keySet = messageSetsHash.keySet();
            ArrayList<String> list = new ArrayList<>(keySet);
            //A.log("MessagMgr.toString() SET list:" + list + " size:" + list.size());            
            Collections.sort(list);
            for (String key : list) {
                //This is hard to sort. Text string, with line numbers. 22 will come before 3.
                HashSet<String> values = messageSetsHash.get(key);
                ArrayList<String> list2 = new ArrayList<>(values);
                //A.log("MessagMgr.toString() SET key:" + key + " list2:" + list2 + " size:" + list2.size());                 

                Collections.sort(list2);

                //A.log("MessagMgr.toString() 2 b list2:" + list2);                 

                String detailLink = getDetailLink();

                String listSize = " (total:" + getCount() + ")";
                
                String messages = "&nbsp;<b>" + getHeading() + detailLink + listSize + ": </b>";

                boolean printAsList = !"adm1Missing".equals(getKey());
                int i = 0;
                for (String value : list2) {
                  String codes = codesHtml(this, value);
                  if (printAsList) {
                    messages += "<br>&nbsp;&nbsp;" + value + codes;
                  } else {
                    if (i > 0) {
                      messages += ", &nbsp;" + value + codes;
                    } else {
                      messages += value + codes;
                    }
                    ++i;
                  }
                }
				returnStr += messages;    
            } 
    }
        
        // MAP
        if (messageMapsHash.size() > 0) {
            returnStr = "";    
            Set<String> keySet = messageMapsHash.keySet();
            ArrayList<String> list = new ArrayList<>(keySet);
            Collections.sort(list);
            for (String key1 : list) {
                HashMap<String, HashSet<String>> valueMap = messageMapsHash.get(key1);
                ArrayList<String> list2 = new ArrayList<>(valueMap.keySet());
                Collections.sort(list2);

                String detailLink = getDetailLink();
                
                String listSize = " (total:" + addCount + ")";

                String messages = "&nbsp;<b>" + getHeading() + detailLink + listSize + ": </b>";
                for (String key2 : list2) {            
                    messages += "<br>&nbsp;&nbsp;<b>" + key2 + "</b>: ";
                    HashSet<String> values = valueMap.get(key2);
    				int i = 0;
                    for (String value : values) {
                       ++i;
                       if (i > 1) messages += ", ";
                       messages += value; 
                    }
                    messages += codesHtml(this, key2);
                }
                //A.log("compileMessages() 3 key1:" + key1);
				returnStr += messages;    
            }    
        }           
        return returnStr;
      }
      
    }
    
}
