package org.calacademy.antweb.upload;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.calacademy.antweb.Formatter;
import org.calacademy.antweb.util.A;
import org.calacademy.antweb.util.AntwebUtil;

import java.io.BufferedReader;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Hashtable;

/**
 * Helpers of the specimen upload: the specimen code check (isValidSpecimenCode), the one indet form
 * "(indet)" (normalizeIndetEpithet), locality and collection code cleaning (cleanCode, quotesToDash), taxon
 * name building (makeName) and date conversion.
 * Docs: docs/flows/specimen-upload.md (sections 2.1, 3b). Tests: LocalityCodePlainTest, UploadDecisions1028Test.
 */
public class UploadUtil {

    private static final Log s_log = LogFactory.getLog(UploadUtil.class);

    // Characters a specimen code may contain (after lower-casing and space removal), e.g.
    // casent0005428, antweb1032442, blf1862(05)-16, casent0123456-d01, mcz:ent:00012345.
    private static final java.util.regex.Pattern SPECIMEN_CODE = java.util.regex.Pattern.compile("[a-z0-9._:/()#+-]+");

    /** True if the specimen code uses only the allowed characters (letters, digits and . _ : / ( ) # + -). */
    public static boolean isValidSpecimenCode(String code) {
        return code != null && SPECIMEN_CODE.matcher(code).matches();
    }

    /** The one form of a species epithet for a specimen identified only to genus (Brian Fisher, 2026-10-28). */
    public static final String INDET_EPITHET = "(indet)";

    /**
     * True when a species epithet says "not identified to species" (Brian Fisher, 2026-10-28): "indet", "undet",
     * "_indet_" or "(indet)", in any case, with or without a trailing period ("Indet", "indet.", "UNDET."). Blank and "sp." are
     * handled by the specimen upload itself (SpecimenUploadParse.parseLine).
     */
    public static boolean isIndetEpithet(String species) {
        if (species == null) return false;
        String s = species.trim().toLowerCase(java.util.Locale.ROOT);
        if (s.endsWith(".")) s = s.substring(0, s.length() - 1).trim();
        // "_indet_" (Brian Fisher, 2026-11-04: seen in California, "(amblyoponinae) _indet_"): the word between underscores
        if (s.length() > 2 && s.startsWith("_") && s.endsWith("_")) s = s.substring(1, s.length() - 1);
        return "indet".equals(s) || "undet".equals(s) || INDET_EPITHET.equals(s);
    }

    /**
     * There is one form for a specimen identified only to genus: "Pheidole (indet)", in parentheses, so it sorts first
     * and is never read as a species epithet "indet" (Brian Fisher, 2026-10-28). Any isIndetEpithet value becomes
     * "(indet)"; anything else is returned unchanged.
     */
    public static String normalizeIndetEpithet(String species) {
        return isIndetEpithet(species) ? INDET_EPITHET : species;
    }

    /** IndetColumns.kind values: what indetColumns() corrected. */
    public static final String SUBSPECIES_INDET_DROPPED = "subspeciesIndetDropped";
    public static final String SPECIES_INDET_SUBSPECIES_IGNORED = "speciesIndetSubspeciesIgnored";

    /** The species and subspecies a line is filed under, and what was corrected (kind null: nothing). */
    public static final class IndetColumns {
        public final String species;
        public final String subspecies;
        public final String kind;
        /** The subspecies value as given, when it was dropped (kind not null). */
        public final String droppedSubspecies;
        IndetColumns(String species, String subspecies, String kind, String droppedSubspecies) {
            this.species = species;
            this.subspecies = subspecies;
            this.kind = kind;
            this.droppedSubspecies = droppedSubspecies == null ? null : droppedSubspecies.trim();
        }
    }

    /** "sp." or "sp", any case, surrounding spaces ignored: a species column that names no species (2026-10-30). */
    public static boolean isSpEpithet(String epithet) {
        if (epithet == null) return false;
        String s = epithet.trim();
        return "sp".equalsIgnoreCase(s) || "sp.".equalsIgnoreCase(s);
    }

    /** "sp.", "indet", "undet", "(indet)" (any case, trailing period or "?"): not identified at this rank. */
    static boolean isIndetLike(String epithet) {
        if (epithet == null) return false;
        String s = epithet.trim();
        while (s.endsWith("?")) s = s.substring(0, s.length() - 1).trim();
        return isIndetEpithet(s) || "sp".equalsIgnoreCase(s) || "sp.".equalsIgnoreCase(s);
    }

    /**
     * A specimen counts at each rank it is identified to, and no further (Brian Fisher, 2026-10-28/29). With a
     * subspecies value:
     *  - species blank or indet-like ("indet", "undet", "sp.", "(indet)"): identified only to genus, filed as
     *    "(indet)"; the subspecies value is dropped (Ocymyrmex indet karooicus is Ocymyrmex (indet)).
     *  - subspecies indet-like: identified to species, filed under genus + species; the subspecies value is dropped
     *    (Gnamptogenys striatula-complex indet is Gnamptogenys striatula-complex).
     * Anything else is returned unchanged (kind null).
     */
    public static IndetColumns indetColumns(String species, String subspecies) {
        if (subspecies == null || subspecies.trim().isEmpty()) return new IndetColumns(species, subspecies, null, null);
        if (species == null || species.trim().isEmpty() || isIndetLike(species)) {
            return new IndetColumns(INDET_EPITHET, null, SPECIES_INDET_SUBSPECIES_IGNORED, subspecies);
        }
        if (isIndetLike(subspecies)) return new IndetColumns(species, null, SUBSPECIES_INDET_DROPPED, subspecies);
        return new IndetColumns(species, subspecies, null, null);
    }

    /**
     * The value of a field written in CSV quoting: "a ""b"" c" is a "b" c; null for any other field. A value that is
     * itself in such quoting (a text pasted from a spreadsheet into TaxonWorks) is read once more. Until 2026-12-25
     * the doubled marks were stored and shown (CASENT0056016), and a quotation mark at the start was lost.
     */
    public static String csvUnquote(String field) {
        String value = null, f = field == null ? "" : field.trim();
        for (int i = 0; i < 2; i++) {
            if (f.length() < 2 || !f.startsWith("\"") || !f.endsWith("\"")) break;
            String inner = f.substring(1, f.length() - 1);
            if (inner.replace("\"\"", "").indexOf('"') >= 0) break;
            if (value != null && !inner.contains("\"\"")) break;   // "Smith" as a whole value: the caller trims it
            value = f = inner.replace("\"\"", "\"");
        }
        return value;
    }

    /**
     * The upload report line of an indetColumns() correction: line, code (if any), the name as written, and what it is
     * filed as. Species indet: "line 7, SAM-ENT-011940: Ocymyrmex indet karooicus -> Species indet: filed as Ocymyrmex
     * (indet); subspecies 'karooicus' ignored". Subspecies indet: "line 3, UTIC00201495: Gnamptogenys striatula-complex
     * indet -> filed as Gnamptogenys striatula-complex; 'indet' in the subspecies column dropped".
     */
    public static String indetColumnsLine(int displayLineNum, String code, String writtenName, IndetColumns ic, String genus) {
        String filed = ((genus == null ? "" : genus.trim()) + " " + ic.species).trim();
        String what = SPECIES_INDET_SUBSPECIES_IGNORED.equals(ic.kind)
            ? "Species indet: filed as " + filed + "; subspecies '" + ic.droppedSubspecies + "' ignored"
            : "filed as " + filed + "; '" + ic.droppedSubspecies + "' in the subspecies column dropped";
        return "line " + displayLineNum + (code == null || code.isEmpty() ? "" : ", " + code) + ": "
            + writtenName.trim().replaceAll("\\s+", " ") + " -> " + what;
    }

    static String getFirstLine(String fileName, String encoding) {
        String theLine = "";

        try (BufferedReader in =
                    new BufferedReader(new InputStreamReader(new FileInputStream(fileName), encoding))) {

            // parse the header (an empty file has none)
            theLine = in.readLine();
            theLine = theLine == null ? "" : theLine.toLowerCase();
        } catch (IOException e) {
            s_log.error("getFirstLine(" + fileName + ", " + encoding + ") e: " + e);
            //AntwebUtil.errorStackTrace(e);
        }
        return theLine;
    }

    static String convertDate(String startDate) {

        String newDate = "";
        try {
            SimpleDateFormat oldFormat = new SimpleDateFormat("dd MMM yyyy", java.util.Locale.ENGLISH);   // English month names, whatever the server's locale
            SimpleDateFormat newFormat = new SimpleDateFormat("yyyy-MM-dd");
            Date date = oldFormat.parse(startDate);
            newDate = newFormat.format(date);
        } catch (ParseException pe) {
            s_log.error("convertDate() startDate:" + startDate + " e:" + pe);
        }
        return newDate;
    }


    public static String makeName(Hashtable item) {

        StringBuilder sb = new StringBuilder(24);

        if (validNameKey("taxon_name", item)) {
            if ("formicidae".equals(item.get("taxon_name")))
                return "formicidae";
        }

        if (validNameKey("subfamily", item)) {
            if (item.get("subfamily").equals("formicidae")) {
                sb.append("formicidae");
            } else {
                sb.append((String) item.get("subfamily"));
            }
        } else return null;

        if (validNameKey("genus", item)) {
            sb.append((String) item.get("genus"));
        }
        //        if (validNameKey("subgenus", item)) {
        //            sb.append(" (" + (String) item.get("subgenus") + ")");
        //        } else if (validNameKey("speciesgroup", item)) {
        //            sb.append(" (" + (String) item.get("speciesgroup") + ")");
        //        }
        if (validNameKey("species", item)) {
            sb.append(" " + item.get("species"));
        }

        if (validNameKey("subspecies", item)) {
            sb.append(" " + item.get("subspecies"));
        }

        //A.log("makeName() name:"+ sb.toString());  

        return sb.toString();
    }

    static boolean validNameKey(String key, Hashtable item) {
        boolean valid = false;
        if (item.containsKey(key)) {
            String keyVal = (String) item.get(key);
            if (!keyVal.equals("null") && !keyVal.equals("")) {
                valid = true;
            }
        }
        return valid;
    }

/*
    public static String generateKey(String text) {
        String asciiSum = AntwebUtil.getAsciiSum(text);
        return asciiSum;
    }
*/


    // To be deprecated. Generate a temporary code if we don't like the existing one.
// Use genKey for locality and collection.
    public static String cleanCode(String code) {
      /* This method is useful for constructing codes of suitable quality for Antweb.
         Used for locality and collection when the entered value is insufficient */
    
      String cleanCode = code;
      if (cleanCode != null) {
        cleanCode = quotesToDash(cleanCode);
        if (cleanCode.contains("%")) cleanCode = Formatter.replace(cleanCode, "%", "");
        if (cleanCode.contains("#")) {
           cleanCode = Formatter.replace(cleanCode, "#", "");
           //A.log("cleanCode() code:" + code + " cleanCode:" + cleanCode);
        }

        if (cleanCode.contains("'")) cleanCode = Formatter.replace(cleanCode, "'", "");
        if (cleanCode.contains("'")) cleanCode = Formatter.replace(cleanCode, "'", ""); // same?
        if (cleanCode.contains(" ")) cleanCode = Formatter.replace(cleanCode, " ", "");
        //if (!Formatter.hasApha(code)) { }
      }

      //if (!cleanCode.equals(code)) A.log("cleanCode() code:" + code + " cleanCode:" + cleanCode);
      return cleanCode;
    }

    /**
     * A double quote in a locality or collection code becomes "-" (two in a row also become one "-"): Brian Fisher,
     * 2026-10-23. Spreadsheet exports double a quote ("" for "), so the same place arrived as two codes (KM55""805 and
     * KM55"805); both are now KM55-805. The upload report lists every code changed this way (MessageMgr.codeQuoteReplaced).
     */
    public static String quotesToDash(String code) {
        if (code == null || !code.contains("\"")) return code;
        return code.replace("\"\"", "-").replace("\"", "-");
    }

    // createCode() (a random "tc" + number collection code for a specimen without one) was removed 2026-10-30
    // (Brian Fisher): such a specimen is stored without a collection code (SpecimenUploadParse.storedCollectionCode).

    public static String cleanHtml(String str) {
      int x = 0;
      //if (AntwebProps.isDevMode()) x = 1/0;
      if (str == null) return null;
      String newStr = null;
      try {
		newStr = str.substring(0, str.indexOf("<i>")) + "et al." + str.substring(str.indexOf("</i>") + 4);
		//A.log("cleanHtml() str:" + str + " newStr:" + newStr);
      } catch (StringIndexOutOfBoundsException e) {
        return str;
      }
      return newStr;
    }
   
}


