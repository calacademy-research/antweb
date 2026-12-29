package org.calacademy.antweb.upload;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.apache.regexp.RE;
import org.apache.regexp.RESyntaxException;
import org.calacademy.antweb.Formatter;
import org.calacademy.antweb.*;
import org.calacademy.antweb.geolocale.Country;
import org.calacademy.antweb.geolocale.Geolocale;
import org.calacademy.antweb.home.SpecimenUploadDb;
import org.calacademy.antweb.util.*;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.*;

/**
 * First stage of each specimen line (parseLine): turns a line of the file into a specimen record and a
 * taxon record. Maps the header's column names to specimen columns (buildHeaderArrayList,
 * buildColumnTranslations; unknown columns go to the specimen's other XML), checks the specimen code,
 * coordinates and names, cleans the taxonomy (subfamily from the genus, the one indet form, synonymised
 * genera), maps country, adm1 and bioregion to AntWeb's names, cleans locality and collection codes, and
 * red-flags coordinates outside the country or adm1. Refusals and corrections go to the report (MessageMgr).
 * Docs: docs/flows/specimen-upload.md (sections 2.1, 3 step 7, 3b).
 * Tests: UploadNightlyDecisionsTest, SubfamilyFromGenusTest, LocalityCodePlainTest, UploadDecisions1028Test,
 * CountrySpellingTest.
 */
public abstract class SpecimenUploadParse extends SpecimenUploadProcess {

/* 
    Biota Data is uploaded through the curator interface.  It loads data from the "Biota Database"
    (a Windows client database that Michele Esposito uses).  The data is exported from Biota,
    and the data file uploaded.  Biota application is no longer under active development.    
*/

    private static final Log s_log = LogFactory.getLog(SpecimenUploadParse.class);

    /** Is this combination a valid name itself? It has no other current name (Atta cephalotes: cephalotes is also a genus). */
    private boolean isValidCombination(String subfamily, String genusName, String speciesName, String subspeciesName) {
        if (Utility.isBlank(speciesName) || Taxon.isMorphoOrIndet(speciesName)) return false;
        String name = subfamily + genusName + " " + speciesName + (Utility.isBlank(subspeciesName) ? "" : " " + subspeciesName);
        try {
            Taxon taxon = new org.calacademy.antweb.home.TaxonDb(getConnection()).getTaxon(name);
            return taxon != null && org.calacademy.antweb.Status.VALID.equals(taxon.getStatus());
        } catch (SQLException e) {
            s_log.warn("isValidCombination() name:" + name + " e:" + e);
            return false;
        }
    }

    /** Is this combination a taxon AntWeb knows with a current valid name from AntCat? (GitHub #95) */
    private boolean isKnownCombination(String subfamily, String genusName, String speciesName, String subspeciesName) {
        if (Utility.isBlank(speciesName) || Taxon.isMorphoOrIndet(speciesName)) return false;
        String name = subfamily + genusName + " " + speciesName;
        if (!Utility.isBlank(subspeciesName)) name += " " + subspeciesName;
        try {
            Taxon taxon = new org.calacademy.antweb.home.TaxonDb(getConnection()).getTaxon(name);
            return taxon != null && !Utility.isBlank(taxon.getCurrentValidName());
        } catch (SQLException e) {
            s_log.warn("isKnownCombination() name:" + name + " e:" + e);
            return false;
        }
    }

    static int MAXLENGTH = 80;

    /** The garbled values (GarbledText) already said in this upload's report, "column: value"; no more than GARBLED_SHOWN. */
    private final HashSet<String> garbledSeen = new HashSet<>();      // every different "column: value" of the upload
    private static final char GARBLED_SPLIT = '\u0001';   // between the whole "column: value" and what the report shows of it
    private final ArrayList<String> garbledPending = new ArrayList<>(); // those of the line being read
    static final int GARBLED_SHOWN = 40;
    private final HashSet<String> garbledListed = new HashSet<>();   // the values listed in the report (the first GARBLED_SHOWN)
    private boolean isGarbledShown(String value) { return garbledListed.contains(value); }
    private int[] placeAtLineStart;   // MessageMgr.placeCounts() when the line being read started


    /**
     * Brian Fisher, 2026-11-03: only a morphospecies or indet (or a line without species) moves with a synonym genus to
     * the valid genus, as GenusSynonymRule decides for the nightly name update; a species name stays.
     */
    public static boolean movesWithSynonymGenus(String speciesName, String subspeciesName) {
        if (Utility.isBlank(speciesName)) return true;
        String rest = speciesName.trim() + (Utility.isBlank(subspeciesName) ? "" : " " + subspeciesName.trim());
        return Taxon.isMorphoOrIndet("x " + rest);
    }

    /** Set by parseLine() for the line being read: {synonym genus, valid genus} taxon names when the genus was moved, else null. */
    private String[] synonymGenusMove;

    /**
     * The name a line was uploaded as when parseLine() moved its synonym genus to the valid genus (a morphospecies,
     * indet or name AntCat does not know: "lioponera (indet)" from Phyracaces): the synonym genus with the rest of
     * the name, "dorylinaephyracaces (indet)". Null when the genus was not moved or the name is not under the valid genus.
     */
    public static String uploadedNameBeforeGenusMove(String taxonName, String[] move) {
        if (taxonName == null || move == null || move[0] == null || move[1] == null) return null;
        if (!taxonName.startsWith(move[1] + " ")) return null;
        return move[0] + taxonName.substring(move[1].length());
    }

    String currentDateFunction = "now()";  // for mysql 

    SpecimenUploadDb m_specimenUploadDb;

    private ArrayList<String> m_headerArrayList;

    private final HashSet<String> taxonomyHeaders = new HashSet<>(Arrays.asList(
            "kingdom_name", "phylum_name", "class_name", "order_name", "specimencode", "family", "subfamily", "tribe",
            "genus", "subgenus", "speciesgroup", "species", "subspecies"));

    // Fields that must never contain whitespace. Deliberately excludes specimencode
    // (spaces auto-corrected, see MessageMgr.specimenIdSpacesRemoved) and taxon_name
    // (legitimately contains a space between genus and species).
    private final HashSet<String> noWhitespaceHeaders = new HashSet<>(Arrays.asList(
            "subfamily", "genus", "species", "subspecies"));

    private final SpecimenXML specimenXML = new SpecimenXML();

    SpecimenUploadParse(Connection connection) {
      
        super(connection);
    }

    //public abstract boolean importSpecimens(UploadFile uploadFile, Group group) throws SQLException, TestException, AntwebException;
        
    protected String parseLine(String theLine, int lineNum, Hashtable specimenItem, Hashtable taxonItem
      , ArrayList<String> otherColumns, ArrayList<String> colList, String shortFileName, Login curator)
      throws SQLException, AntwebException {

        Group accessGroup = curator.getGroup();
        identifiedOnlyTo = null;

        Date startTime = new Date();
        StringBuilder otherInfo = new StringBuilder(32);
        String otherColumn;
        String errorMessage = null;            
		String code = null;

        try {      
           
            RE tab = new RE("\t");
            RE multipleSpaces = new RE(" +");
            RE multipleQuotes = new RE("\"{3}");
            RE badXML = new RE("['\"&/<>]");          
            Formatter formatter = new Formatter();
            ArrayList<String> elements;

            float lat;
            float lon;

            if (otherInfo.length() > 0) {
                otherInfo.delete(0, otherInfo.length());
            }
            otherInfo.append("<features>");

            boolean debugLine = false;
            // || theLine.contains("0000105982")
            if (AntwebProps.isDevMode() && true && theLine.contains("32-004941")) {
                debugLine = true;
            }

            //String s = (String) specimenItem.get("localitycode");
            //A.log("XXX1 localityCode:" + s);

            // A field in CSV quoting ("a ""b"" c", as TaxonWorks and Excel write it) is read as it was meant (a "b" c),
            // 2026-12-25; only what is not CSV quoting still loses its triple quotes.
            String[] fields = theLine.split("\t", -1);
            for (int i = 0; i < fields.length; i++) {
                String plain = UploadUtil.csvUnquote(fields[i]);
                fields[i] = plain != null ? plain : multipleQuotes.subst(fields[i], "");
            }
            theLine = String.join("\t", fields);

            //s_log.warn("parseLine() theLine:" + theLine);

            String[] loopComponents = tab.split(theLine);
            elements = new ArrayList<>(Arrays.asList(loopComponents));
            int colIndex = 0;
            garbledPending.clear();
            nameAuthorYear = null;
            placeAtLineStart = getMessageMgr().placeCounts();

            for (String next : elements) {
                String element = multipleSpaces.subst(next.trim(), " ");

                element = Utility.customTrim(element, "'");
                element = Utility.customTrim(element, "\"");
                if (element == null) element = "";



                //A.log("parseLine() next:" + next + " element:" + element);
                // if (colIndex == 0) code = element;
                // colIndex:27  colList:27  otherColumns:27
                if (colIndex < colList.size() && colIndex < otherColumns.size()) {
                    if (colList.get(colIndex) != null) {
                        String col = colList.get(colIndex);
                        col = col.toLowerCase();

                        // 2026-11-25: accents damaged before the upload ("Li" + a square-root sign + "ge"): said in the report,
                        // uploaded as sent. The first GARBLED_SHOWN distinct values only: a whole damaged file would fill the report.
                        // The columns AntWeb maps only: the others go unread into the record's other columns.
                        // The report names the column as the curator's file does (LifeStageSex, not caste; review of #420).
                        if (GarbledText.is(element, !GarbledText.isNameColumn(col))) garbledPending.add(GarbledText.columnLabel(fileHeader(colIndex, col), col) + ": " + element + GARBLED_SPLIT + GarbledText.columnLabel(fileHeader(colIndex, col), col) + ": " + GarbledText.excerpt(element, !GarbledText.isNameColumn(col)));   // said once the line's code is known
 
                        /* This code block handles columns and headers as listed and defined in AntwebUpload */
                    if (taxonomyHeaders.contains(col)) {
                            element = element.toLowerCase();
                        }

                        // a hybrid, "invicta x richteri" (D-700): stored as one word, before the check for spaces
                        if (col.equals("species")) {
                            String hybrid = org.calacademy.antweb.util.HybridName.epithet(element);
                            if (hybrid != null) element = hybrid;
                        }

                        if (noWhitespaceHeaders.contains(col) && element.contains(" ")) {
                            errorMessage = "whitespace in taxonomic field col:" + col + " element:" + element;
                            getMessageMgr().addToMessages(MessageMgr.whitespaceInTaxonField, Html.esc(col + ": " + element));
                            return errorMessage;
                        }

                        if (col.equals("kingdom_name")) {
                            //s_log.warn("parseLine() col:" + col + " element:" + element);
                            if (element.equals("")) element = "animalia";
                        }
                        if (col.equals("phylum_name")) {
                            //s_log.warn("parseLine() col:" + col + " element:" + element);
                            if (element.equals("")) element = "arthropoda";
                        }
                        if (col.equals("class_name")) {
                            //s_log.warn("parseLine() col:" + col + " element:" + element);
                            if (element.equals("")) element = "insecta";
                        }                                
                        if (col.equals("order_name")) {
                            //s_log.warn("parseLine() col:" + col + " element:" + element);
                            if (element.equals("")) element = "hymenoptera";
                        }
                        if (col.equals("family")) {
                            //s_log.warn("parseLine() col:" + col + " element:" + element);
                            if (element.equals("")) element = "formicidae";
                        }

                        if (col.equals("species")) {
                          element = Utility.makeASCII(element);
                        }        

                        if (goodTaxonHeaders.contains(col)) {
                            // A.log("parseLine() col:" + col + " element:" + element);
                            if (!"".equals(element) && element != null && !"type".equals(col)) { // Specimen can have this but not taxon
                              taxonItem.put(col, element);
                            }
                        }

                        //s = (String) specimenItem.get("localitycode");
                        //if ("Brazil".equals(s)) A.log("XXX2 localityCode:" + s + " col:" + col);

                        if (col.equals("code")) {
                           String lowerCode = element.toLowerCase();
                           String newCode = new Formatter().removeSpaces(lowerCode);
                           if (!lowerCode.equals(newCode)) {
                               getMessageMgr().addToMessages(MessageMgr.specimenIdSpacesRemoved, Html.esc(newCode));
                           }
                           if (!"".equals(newCode) && !UploadUtil.isValidSpecimenCode(newCode)) {
                               errorMessage = "invalid character in specimen code:" + newCode;
                               getMessageMgr().addToMessages(MessageMgr.invalidSpecimenCode, Html.esc(newCode));
                               return errorMessage;
                           }
                           code = newCode;
                           specimenItem.put(col, newCode);
                           getMessageMgr().setCurrentCode(newCode);   // this line's report messages list the code (MessageMgr)
                           //A.log("parseLine() code col:" + col + " element:" + element);
                        } else {
                           if (!"".equals(element) && element != null) {
                             specimenItem.put(col, element);
                             // A.log("parseLine() not code col:" + col + " element:" + element);
                           }
                        }

                        //s = (String) specimenItem.get("localitycode");
                        //if ("Brazil".equals(s)) A.log("XXX3 localityCode:" + s + " col:" + col);

                    } else {
                        /* Columns that require data type conversion are not listed above so that here
                           they cam be handled manually.  adding them to the hashtable.
                            See AntwebUpload.saveHash() for manual handling of elevation, datecollectedstart
                              , access_group, access_login, decimal_longitude, decimal_latitude
                              , datedetermined
                         */

                        //s = (String) specimenItem.get("localitycode");
                        //if ("Brazil".equals(s)) A.log("XXX4 localityCode:" + (String) specimenItem.get("localitycode") + " colIndex:" + colIndex);

                        boolean otherColumnFound = false;

                        if (isNameAuthorColumn(otherColumns.get(colIndex))) {   // for a name of two or more species (D-693)
                            nameAuthorYear = element;
                            ++colIndex;
                            continue;
                        }
                         
                        if (otherColumns.get(colIndex).equals("loclongitude")) {
                            otherColumnFound = true;
                            Float number = convertGeorefToDecimal(element.toLowerCase());
                            if (number >= -180 && number <= 180) {
								specimenItem.put("decimal_longitude", number);
								lon = number * 1000;
								if ((int) lon == 0) {
									element = "";
									specimenItem.put("decimal_longitude", (float) -999.9);
								}
                            } else {                              
						      //String heading = "<b>Invalid lat/lon <font color=red>(not uploaded):</font></b>";
							  //getMessageMgr().addToMessageStrings(heading, (String) specimenItem.get("code")); 
						      getMessageMgr().addToMessages(MessageMgr.invalidLatLon, Html.esc(specimenItem.get("code"))); 
						      errorMessage = "invalidLongitude for code:" + code;
						      break;
                            }
                        }

                        if (otherColumns.get(colIndex).equals("loclatitude")) {
                            otherColumnFound = true;
                            Float number = convertGeorefToDecimal(element.toLowerCase());
                            if (number >= -90 && number <= 90) {
								specimenItem.put("decimal_latitude", number);
								lat = number * 1000;
								//A.log("parseLine() lat:" + lat + " number:" + number);
								if ((int) lat == 0) {
									element = "";
									specimenItem.put("decimal_latitude", (float) -999.9);
								}
                            } else {                              
							  //String heading = "<b>Invalid lat/lon <font color=red>(not uploaded):</font></b>";
							  //getMessageMgr().addToMessageStrings(heading, (String) specimenItem.get("code")); 
							  getMessageMgr().addToMessages(MessageMgr.invalidLatLon, Html.esc(specimenItem.get("code"))); 
							  errorMessage =  "invalidLatitude for code:" + code;
							  break;							  
                            }
                        }

                        //s = (String) specimenItem.get("localitycode");
                        //if ("Brazil".equals(s)) A.log("XXX7 localityCode:" + s + " other:" + otherColumns.get(colIndex));

                        // Elevation is inserted into the database as a simple number so that it is searchable.
                        //   and added to the hashtable in it's original form for display.
                        if (otherColumns.get(colIndex).equals("elevation")) {
                            otherColumnFound = true;
                            Integer elevation = getElevationFromString(element, lineNum);
                            if (elevation != null) {
                                specimenItem.put("elevation", elevation);
                            }
                        } 
                        
                        if (!otherColumnFound) {
                            //String heading = "<b>Unrecognized Column <font color=red>(ignored):</font></b>";
                            //getMessageMgr().addToMessageStrings(heading, (String) otherColumns.get(colIndex));
                            // Once per column, not per line (2026-10-30): "Columns ignored (not AntWeb columns): N".
                            getMessageMgr().addToMessagesOnce(MessageMgr.unrecognizedColumn, Html.esc(otherColumns.get(colIndex)));
                        }
                         
                        if (!element.equals("")) {
                            otherColumn = otherColumns.get(colIndex);
                            otherColumn = badXML.subst(otherColumn, "");
                            //A.log("parseLine() otherColumn:" + otherColumn);
                            element = formatter.replaceBadXML(element);
                            otherInfo.append("<" + otherColumn + ">" + element + "</" + otherColumn + ">");
                        }
                    }

                    //s = (String) specimenItem.get("localitycode");
                    //if ("Brazil".equals(s)) A.log("XXX5 localityCode:" + s + " other:" + otherColumns.get(colIndex));

                    ++colIndex;
                
                } else {  //  if ((colIndex < colList.size()) && (colIndex < otherColumns.size())) {
                    String message = "parseLine() - Something wrong with specimen.  colIndex:" + colIndex + " colList.size:" + colList.size() + " otherColumns.size:" + otherColumns.size();
                    if (specimenItem.containsKey("code")) {
                        message += " code:" + specimenItem.get("code");
                    } else {
                        message += " code:?";
                    }
                    
                    //String heading = "<b>Invalid Column Count <font color=red>(Not uploaded)</font></b>";
                    //getMessageMgr().addToMessageSets(heading, (String) specimenItem.get("code"));
                    getMessageMgr().addToMessages(MessageMgr.invalidColumn, Html.esc(specimenItem.get("code")));
                    s_log.error(message);
                    errorMessage = "invalid column for code:" + code;
                    break;
                }
            } // end for looping through columns

            //A.log("XXX10 localityCode:" + (String) specimenItem.get("localitycode"));
            // ONCE WE HAVE THE COLUMNS PARSED, NOW WE CAN TOUCH DATA...
  
		/*
		Add two more tests. Both upload anyway, just warnings. 
		  If we use a different subfamily from the one enterered.
		  If the specimen is not an ant.
		*/

            String subfamilyName = (String) taxonItem.get("subfamily"); // The one the user entered. We prefer the one inferred from genus.
            String genusName = (String) taxonItem.get("genus");
            String speciesName = (String) taxonItem.get("species");
            String subspeciesName = (String) taxonItem.get("subspecies");
            // As written in the file, for the "Name corrected" report lines (2026-10-29).
            String writtenName = Formatter.initCap(genusName == null ? "" : genusName.trim())
                + " " + (speciesName == null ? "" : speciesName.trim()) + " " + (subspeciesName == null ? "" : subspeciesName.trim());
            // Brian Fisher, 2026-10-28: a line identified only to genus or only to subfamily is filed as indet (below)
            // and listed in the report (SpecimenUploadProcess.processLine).
            identifiedOnlyTo = identifiedOnlyTo(subfamilyName, genusName, speciesName);
            synonymGenusMove = null;
            
			/*  
			  (1). if species name blank = change to (indet)
			  (2). if genus name blank = change to (subfamily) name
			  (3). if subfamily blank, then change to (formicidae) [in this case the genus would also be (Formicidae)
			  For species, there are a couple of other changes that would be helpful.
			  if there is a ? at the end of  species name, have it removed
			  if there is only "sp." for species name,  change to (indet)
			  Also, the field subfamily is not available in all the SCAN data.
   	        */
   	        
   	        // Safe to assume? A non-ant could be created if it's subfamily was omitted as an ant...
            if (Utility.isBlank(subfamilyName)) {
              subfamilyName = "(formicidae)";
            }

            // A subfamily is a name, never a placeholder: "(Ampulicinae)" in an upload file is
            // read as "ampulicinae". Kept in parentheses it re-created the broken genus rows
            // (ampulicinae)ampulex and (pepsinae)pepsis, which every later upload of those
            // genera then copied (GitHub #94). "(formicidae)" is AntWeb's own placeholder for a
            // missing subfamily and is left alone.
            subfamilyName = stripSubfamilyParentheses(subfamilyName);
            // "(Formicidae)" as typed in a file is the ant placeholder too (review of #333).
            if ("(formicidae)".equalsIgnoreCase(subfamilyName.trim())) subfamilyName = "(formicidae)";

            // Brian Fisher, 2026-11-08: a non-ant without a subfamily is filed under its own family (or the higher group
            // given as family, "(coleoptera)") in parentheses, never under the ant placeholder "(formicidae)" (5,098
            // specimens of University of Utah and CAS were: "(formicidae)(curculionidae) (curculionidae)").
            String nonAntPlaceholder = nonAntSubfamilyPlaceholder((String) taxonItem.get("family"));
            if (nonAntPlaceholder != null && "(formicidae)".equals(subfamilyName)) {
              subfamilyName = nonAntPlaceholder;
            }

            // Non-ants only with their full classification (Brian Fisher, 2026-11-05): refused here, before any name work.
            String nonAnt = nonAntRefusal((String) taxonItem.get("family"), subfamilyName, genusName,
                SpecimenUploadParse::isKnownAntSubfamily, SpecimenUploadParse::isAntcatAntGenus);
            if (nonAnt != null) {
              getMessageMgr().addToMessages(nonAnt, Html.esc(Formatter.initCap(subfamilyName) + " " + Formatter.initCap(genusName == null ? "" : genusName)
                  + (taxonItem.get("family") == null ? " (no family given)" : " (family " + taxonItem.get("family") + ")")));
              errorMessage = "nonAnt:" + nonAnt;
              return errorMessage;
            }

            // Brian Fisher, 2026-11-07: a genus name in the species column is listed for the curator, the line loaded as
            // given (Marcio Pie Ant Lab, 2019: genus "Pyramica", species "strumigenys" stayed an unrecognized name for years).
            // Only a combination AntCat does not know: Atta cephalotes, Solenopsis azteca are real (production 11-07).
            final String fGenus = genusName, fSpecies = speciesName, fSubspecies = subspeciesName, fSubfamily = subfamilyName;
            if (flagSpeciesIsGenusName(speciesName, SpecimenUploadParse::isAntcatAntGenus,
                () -> isKnownCombination(genusSubfamily(fGenus, fSubfamily), fGenus, fSpecies, fSubspecies)
                    || isValidCombination(genusSubfamily(fGenus, fSubfamily), fGenus, fSpecies, fSubspecies))) {
              getMessageMgr().addToMessages(MessageMgr.speciesIsGenusName, Html.esc(writtenName.trim()));
            }
            
            // If it is blank, make it a specified indet.
            if (Utility.isBlank(genusName) || "(indet)".equals(genusName)) {
              if (subfamilyName.startsWith("(")) {
                genusName = subfamilyName;  // "(formicidae)", or a non-ant's family placeholder "(libellulidae)"
              } else {
                genusName = "(" + subfamilyName + ")";
              }
            }         

    		// We ignore the subfamily column. Use genus to derive.
     	    if (!Genus.isIndet(genusName)) {
     	        // Perhaps replace subfamilyName with the parent of the genus...
			    Genus genus = TaxonMgr.getGenusFromName(genusName);

                // A synonymized genus (e.g. Wasmannia, now Allomerus) is not found above, and its
                // records used to be refused as "No valid Subfamily For Genus" (GitHub #95).
                boolean keepSynonymGenus = false;
                if (genus == null) {
                    Genus synonymGenus = TaxonMgr.getSynonymGenusFromName(genusName);
                    Genus validGenus = TaxonMgr.getCurrentValidGenus(synonymGenus);
                    if (validGenus != null) {
                        if (isKnownCombination(synonymGenus.getSubfamily(), genusName, speciesName, subspeciesName)
                            || !movesWithSynonymGenus(speciesName, subspeciesName)) {
                            // AntCat has a current valid name for this combination (e.g. Wasmannia
                            // auropunctata -> Allomerus auropunctatus). Keep it as uploaded; the
                            // species step replaces the whole name ("Recognized invalid species").
                            // Brian Fisher, 2026-11-03: a species name AntCat does not know is kept as uploaded too
                            // (it was moved to the valid genus): the same epithet in the senior genus may be another
                            // species. The nightly name update lists it for the AntCat editors (no_combo) and moves it
                            // once AntCat has the combination.
                            keepSynonymGenus = true;
                        } else {
                            // Morphospecies and indets: move to the current valid genus.
                            getMessageMgr().addToMessages(MessageMgr.synonymGenusReplaced,
                                Html.esc(Formatter.initCap(genusName) + " -> " + Formatter.initCap(validGenus.getName())));
                            // Brian Fisher, 2026-11-03: the name as uploaded is kept ("Uploaded As"), as the nightly
                            // name update keeps it when it moves older specimens (GenusSynonymRule).
                            synonymGenusMove = new String[] {synonymGenus.getTaxonName(), validGenus.getTaxonName()};
                            genusName = validGenus.getName();
                            genus = validGenus;
                        }
                    }
                }
			    //if (genus != null) A.log("parseLine() genusName:" + genusName + " genus:" + genus + " genusSubfamily:" + genus.getSubfamily());

                //if ("antweb1008548".equals(code)) AntwebUtil.log("parseLine() 1 code:" + code + " not ant? genus:" + genusName + " genus:" + genus);

			    if (genus != null) {
                  // If we find it, use it.
				  String subfamily = genus.getSubfamily();

                  // Note that below we report (for dev) about nonAntTaxa. There are nonAntTaxa where we do find the genus as well. Ex: antweb1008548
                  //if ("antweb1008548".equals(code)) AntwebUtil.log("parseLine() 2 code:" + code + " not ant? subfamily:" + subfamily);

                    /*
  If a specimen (perhaps a non-ant) is uploaded without family and is given the ant default: (formicidae)
    Then how do we automate replacement when the problem is corrected?
  if the specimen's subfamily is different (for instance: gryllinae) and the old one is '(formicidae)'
    then delete that genus outright from the database

    This problem manifested for specimen: MBCENT0000589 and was resolved with:
      delete from taxon where taxon_name = "(formicidae)brachytrupes";

    Could we automate this? There are other potentially troublesome past
      select access_group, taxon_name, taxarank, family, subfamily, genus, species, created, source from taxon where line_num is null and taxarank = "genus" order by source, created, taxon_name;

 */

                    // Should this be: (formicidae) ?
                  // Brian Fisher, 2026-10-27: a line without a subfamily ("(formicidae)") simply takes the genus's
                  // subfamily; only a subfamily the file gave and AntCat does not use for the genus is listed here
                  // (the check compared with "(Formicidae)", so every line without a subfamily was listed).
                  // Brian Fisher, 2026-10-30: a genus AntWeb has only as a non-ant ('(schlettereriinae)schlettererius',
                  // the uploaded subfamily kept in parentheses) is not a replacement: nothing is changed, and the line
                  // is listed once, under "Not ants (not in AntCat)" (the same test, Taxon.isAnt).
                  if (isPreferredSubfamilyReplacement(subfamilyName, subfamily, genusName, Taxon::isAnt)) {
 					  String displayTaxonName = Taxon.makeDescriptionLink(subfamily + genusName, Taxon.displaySubfamilyGenus(subfamily, genusName));
					  getMessageMgr().addToMapMessages(MessageMgr.preferredSubfamilyForGenusReplaced, Html.esc(subfamilyName), displayTaxonName);                  
                      //A.log("parseLine() preferredSubfamilyForGenusReplaced: subfamily:" + subfamily + " subfamilyName:" + subfamilyName + " genus:" + genus + " genusName:" + genusName + " displayTaxonName:" + displayTaxonName);
                  }
                  // Brian Fisher, 2026-11-08 (review of #333): a genus row left under the ant placeholder
                  // ("(formicidae)zanna", made before the non-ant rule) never puts a non-ant back under "(formicidae)".
                  subfamilyName = subfamilyFromGenusRow(subfamilyName, subfamily, nonAntPlaceholder);
				} else if (keepSynonymGenus) {
				  subfamilyName = TaxonMgr.getSynonymGenusFromName(genusName).getSubfamily();
				} else if (!subfamilyFromGenus(subfamilyName, genusName, SpecimenUploadParse::antcatSubfamilyOfGenus).equals(subfamilyName)) {
				  // Brian Fisher, 2026-10-22: no subfamily in the file, or "(indet)", and the genus is an AntCat genus
				  // (found above only when it is current valid, or a synonym of one): take the genus's subfamily, so
				  // '(indet)decamorium decem' is 'myrmicinaedecamorium decem' and counts under its genus.
				  subfamilyName = subfamilyFromGenus(subfamilyName, genusName, SpecimenUploadParse::antcatSubfamilyOfGenus);
				} else {
				  // If we don't find it, maybe it is not an ant. Then insert it, no error message.
				  if (keepsUnknownGenus(subfamilyName, Subfamily::isValidAntSubfamily)) {
					// Brian Fisher, 2026-10-22: kept, but said in the report when the line is given as an ant (family
					// formicidae, or none) and its genus is not an ant genus in AntCat ('(indet)termes': Termes is a
					// termite) or is not a name at all.
					// Only a line that is still an ant by name (no subfamily: '(formicidae)termes'); a line with a
					// non-ant subfamily is listed once, under "Not ants (not in AntCat)" (2026-10-30).
					// A missing subfamily ("(indet)", "undet") is still listed here (review of #306: isAntGenus("indet", ...) is false).
					if (isGenusNotInAntcat(genusName, (String) taxonItem.get("family"))
					    && (isMissingSubfamily(subfamilyName) || isAntGenus(subfamilyName, genusName, Taxon::isAnt))) {
					  getMessageMgr().addToMessages(MessageMgr.genusNotInAntcat, Html.esc(Formatter.initCap(genusName)
					    + (isMissingSubfamily(subfamilyName) ? " (no subfamily)" : " (subfamily " + subfamilyName + ")")));
					}
					if (false && AntwebProps.isDevMode()) {
					  String displayCode = "<a href='" + AntwebProps.getDomainApp() + "/specimen.do?code=" + Html.url(code) + "'>" + Html.esc(code) + "</a>";
					  getMessageMgr().addToMessages(MessageMgr.nonAntTaxa, displayCode); 
					  // No error code. Allowed.                 
					}
				  } else {
				    if (Taxon.isMorphoOrIndet(genusName)) {
				      //A.log("parseLine() isMorphoOrIndet:" + genusName);
				    } else {
  		 	 	 	  // No valid subfamily found for this genus.
					  getMessageMgr().addToMessages(MessageMgr.noValidSubfamilyForGenus, Html.esc(genusName));
					  //A.log("parseLine() no valid subfamily found for subfamily:" + subfamilyName + " genus:" + genusName + " lineNum:" + LineNumMgr.getDisplayLineNum(lineNum));
					  errorMessage = "no validSubfamilyForGenus:" + genusName;                  				  
                    }
				  }
				}
            }
        
            // "sp." or "sp", any case (2026-10-30: as the indet tool, tools/data/indet_form.py)
            if (Utility.isBlank(speciesName) || UploadUtil.isSpEpithet(speciesName)) {
              speciesName = "(indet)";
            }
            speciesName = Formatter.stripString(speciesName, "?");
            // Brian Fisher, 2026-10-28: "indet", "Indet", "indet.", "undet" in the species column is filed exactly as a
            // blank species: "<Genus> (indet)", the one form for a specimen identified only to genus.
            speciesName = UploadUtil.normalizeIndetEpithet(speciesName);
            // Brian Fisher, 2026-11-08: a non-ant's species column that only repeats its group ("(curculionidae)" under
            // genus "(curculionidae)") or reads "_indet_" means not identified to species: "(indet)", not a morphospecies.
            speciesName = nonAntIndetSpecies(speciesName, genusName, (String) taxonItem.get("family"));
			if (speciesName.contains(" ")) {
			  int spaceIndex = speciesName.indexOf(" ");
			  String tempSpeciesName = speciesName.substring(0, spaceIndex);
			  subspeciesName = speciesName.substring(spaceIndex + 1);
			  speciesName = tempSpeciesName;
             // A.log("parseLine() null for speciesName:" + speciesName + " spaceIndex:" + spaceIndex);
  	  	    }
            // Brian Fisher, 2026-10-29: a specimen counts at each rank it is identified to, and no further. Species indet
            // (or blank) with a subspecies value: filed as "<Genus> (indet)", the subspecies dropped. "indet" (undet, sp.,
            // (indet)) as the subspecies: filed under genus + species. Uploads replace all of a group's records, so the
            // upload itself files these lines correctly; the report lists each one (UploadUtil.indetColumns).
            UploadUtil.IndetColumns indetColumns = UploadUtil.indetColumns(speciesName, subspeciesName);
            if (indetColumns.kind != null) {
              speciesName = indetColumns.species;
              subspeciesName = null;
              taxonItem.remove("subspecies");
              specimenItem.remove("subspecies");
              if (errorMessage == null) {
                getMessageMgr().addToMessages(indetColumns.kind, Html.esc(UploadUtil.indetColumnsLine(
                    LineNumMgr.getDisplayLineNum(lineNum), code, writtenName, indetColumns, Formatter.initCap(genusName))));
              }
            }
            if (speciesName.contains("\"") 
              || subspeciesName != null && subspeciesName.contains(" "))
            {
                String tempName = speciesName;
                if (subspeciesName != null && subspeciesName.contains(" ")) tempName += " " + subspeciesName;
                getMessageMgr().addToMessages(MessageMgr.invalidSpeciesName, Html.esc(tempName));
                errorMessage = "invalid name for species:" + tempName;
                //A.log("parseLine() errorMessage:" + errorMessage);
            }

			if (LineNumMgr.getDisplayLineNum(lineNum) == 0) {
			  s_log.warn("parseLine() line:" + lineNum + " displayLineNum:" + LineNumMgr.getDisplayLineNum(lineNum)
				+ " subfamily:" + subfamilyName + " genusName:" + genusName + " speciesName:" + speciesName + " errorMessage:" + errorMessage);
			}
            //if ("utic00201495".equals(code)) A.log("parseLine() lineNum:" + LineNumMgr.getDisplayLineNum(lineNum) + " speciesName:" + speciesName + " errorMessage:" + errorMessage);

            if (errorMessage == null) {
			  taxonItem.put("subfamily", subfamilyName);
			  specimenItem.put("subfamily", subfamilyName);
			  taxonItem.put("genus", genusName);
			  specimenItem.put("genus", genusName);
			  if (!Utility.isBlank(speciesName)) {
			  taxonItem.put("species", speciesName);
			  specimenItem.put("species", speciesName);
			  //A.log("parseLine() lineNum:" + lineNum + " genus:" + genusName + " speciesName:" + speciesName + " errorMessage:" + errorMessage);
			  }
			  if (!Utility.isBlank(subspeciesName)) {
				taxonItem.put("subspecies", subspeciesName);
				specimenItem.put("subspecies", subspeciesName);			
			  }
			}
			
            String country = (String) specimenItem.get("country");
            Country validCountry = null;

            if (country == null) {
                AntwebUtil.count("countryMissing");
                //A.log("parseLine() code:" + code + " countryMissingCount:" + AntwebUtil.getCount("countryMissing") + " lineNum:" + lineNum + " countryMissing:" + country);
				// the code too (2026-11-03, Michele Esposito): the section links the list of codes, as Adm1 is missing does
				getMessageMgr().addCountWithDetail(MessageMgr.countryMissing, (String) specimenItem.get("code"));
                String adm1 = (String) specimenItem.get("adm1");
				Geolocale inferCountry = GeolocaleMgr.inferCountry(adm1);
                //A.log("parseLine() adm1:" + adm1 + " country:" + inferCountry);            
				if (inferCountry != null) country = inferCountry.getName();
            }
            if (country != null) {
				validCountry = GeolocaleMgr.getValidCountry(country);  // May change, for instance USA to United States.
				if (validCountry == null) {
				  // 2026-11-10: the same country written with other capitals, accents or blanks (México, MEXICO) is stored
				  // under AntWeb's name, as tools/place/place_fix.py does for the specimens already stored; without this
				  // the next upload of the file brought the other spelling back. The report lists each change.
				  validCountry = GeolocaleMgr.getCountrySpelledLike(country);
				  if (validCountry != null) {
				    getMessageMgr().addToMessages(MessageMgr.countrySpellingCorrected, countrySpellingLine(country, validCountry.getName()));
				  }
				}
				if (validCountry != null) {
				  country = validCountry.getName();  
				  String region = validCountry.getRegion();
				  String subregion = validCountry.getSubregion();
                  // a country row without a region or subregion: none stored (Hashtable.put(null) threw; 2026-11-11)
                  putOrRemove(specimenItem, "region", region);
                  putOrRemove(specimenItem, "subregion", subregion);
				}
				boolean isValidCountry = GeolocaleMgr.isValidCountry(country);   // CountryDb.isValid(getConnection(), element);
				boolean notBlank = Utility.notBlank(country);
				if (!isValidCountry && notBlank && !"Port of Entry".equals(country)) {
				  getMessageMgr().addToMessages(MessageMgr.notValidCountries, Html.esc(country));
				}
                specimenItem.put("country", country);
            }

            String listedAdm1 = (String) specimenItem.get("adm1");
            String adm1 = listedAdm1;
            if (adm1 == null) {
              if (validCountry != null && validCountry.hasLiveValidAdm1()) {
                //A.log("parseLine() adm:" + adm1 + " validCountry:" + validCountry + " hasAdm1:" + validCountry.hasLiveValidAdm1());
                getMessageMgr().addToMessages(MessageMgr.adm1Missing, Html.esc(validCountry.getName()), (String) specimenItem.get("code"));              
              }
            } else {
				if (adm1.contains("’")) {
				  adm1 = Formatter.replace(adm1, "‘", "'");
				  adm1 = Formatter.replace(adm1, "’", "'");
				  specimenItem.put("adm1", adm1);
				  //A.log("parseLine() swap:" + element + " for:" + listedAdm1);
				}				
			}

            // Brian Fisher, 2026-11-11: "An oceanic island or archipelago with its own ant fauna is its own country in
            // AntWeb. Its specimens never count toward the political parent." A record whose adm1 or country names such a
            // place (United States + Hawaii or Oahu, Ecuador + Galapagos, country Galapagos Islands; Mauritius + Rodrigues)
            // is filed under the place's own name, with its region and subregion (RecordPlace). Until now the country
            // stored was the political parent (United States, Ecuador) and the island only in island_country, so every
            // count of the parent included the island. The adm1 goes only when it was the place's own name or an old
            // name of it; any other adm1 stays as the file wrote it.
            RecordPlace ownCountry = GeolocaleMgr.getRecordPlace(country, adm1);
            Country islandCountry = null;
            if (ownCountry != null) {
                country = ownCountry.place.getName();
                specimenItem.put("country", country);
                // the place row's region and subregion where it has them, else the record keeps its own (as the one-time
                // update of the stored specimens does: RecordPlace.rowValueOr)
                putOrRemove(specimenItem, "region", RecordPlace.rowValueOr(ownCountry.place.getRegion(), (String) specimenItem.get("region")));
                putOrRemove(specimenItem, "subregion", RecordPlace.rowValueOr(ownCountry.place.getSubregion(), (String) specimenItem.get("subregion")));
                adm1 = ownCountry.adm1;
                putOrRemove(specimenItem, "adm1", adm1);
                if (ownCountry.isIsland()) islandCountry = ownCountry.place;
            }
            //A.log("parseLine() thisAdm1:" + adm1 + " country:" + country + " islandCountry:" + islandCountry);

            if (adm1 != null && country != null && ownCountry == null) {
				// 2026-11-19 (Brian Fisher: a merged duplicate state is a synonym, so anyone's use of it is translated): the
				// valid state is stored, not only used for the checks below. An old name (Nimba County -> Nimba) or another
				// spelling of a valid state or old name (grand-est -> Grand Est) is stored as the valid state and listed in the
				// upload report; until now the uploaded name stayed on the specimen and kept it off the state's page.
				Geolocale validAdm1 = GeolocaleMgr.getAdm1ToStore(adm1, country);
				if (validAdm1 != null) {
				  if (!validAdm1.getName().equals(adm1)) {
				    // 2026-11-20 (Brian Fisher): the same name written otherwise is listed apart from another name of the state
				    // Brian Fisher, 2026-12-05 (adm0, adm1, adm2 are a place hierarchy): a finer unit given as adm1 (United
				    // Kingdom: Kent) is stored as its adm1 (England) and kept as the adm2 when the file has none.
				    // Review of #428: found by spelling too (KENT); with an adm2 in the file the report says the county is not kept.
				    String fileAdm2 = (String) specimenItem.get("adm2");
				    Geolocale finerRow = GeolocaleMgr.getFinerUnit(adm1, country);
				    String finer = finerRow == null ? null : finerRow.getName();
				    // an adm2 in the Adm1 column has its own section (review of #428: not "another name" of the adm1)
				    String section = MessageMgr.adm1RecognizedSection(adm1, validAdm1.getName(), finer != null);
				    String adm2ToStore = GeolocaleMgr.getAdm2ToStore(adm1, country, fileAdm2);
				    if (adm2ToStore != null) specimenItem.put("adm2", adm2ToStore);
				    getMessageMgr().addToMessages(section, countrySpellingLine(country + ": " + adm1,
				        GeolocaleMgr.storedAdm1Text(validAdm1.getName(), finer, fileAdm2,
				            finerRow != null && fileAdm2 != null && GeolocaleMgr.getFinerUnit(fileAdm2, country) == finerRow)));
				    specimenItem.put("adm1", validAdm1.getName());
				  }
				  adm1 = validAdm1.getName(); // also used for bioregion validation
				}

				boolean isValidAdm1 = GeolocaleMgr.isValid(adm1, country);
				boolean notBlank = Utility.notBlank(adm1);
                // 2026-11-12: an adm1 that is an island's name was never reported here (the island's records passed this
                // way with their adm1). They no longer do (ownCountry above), so such an adm1 here belongs to a record of
                // another country (Mexico + Hawaii) and is reported like any state the country does not have.

				if (!isValidAdm1 && notBlank) {
				  //String heading = "<b>Not valid Antweb Adm1</b> ";

				  // We will here lead to a tool that allows curators to select a mapping, if they don't want to change their data.
				  // It will show specimens that use this "bad" adm1 name.
				  // At least it will show what the valid adm1 names are for a given country.
				  String encodedAdm1 = HttpUtil.encode(adm1);
				  String encodedCountry = HttpUtil.encode(country);
				  String addAdm1Link = AntwebProps.getDomainApp() + "/adm1Mgr.do?adm1Name=" + encodedAdm1 + "&countryName=" + encodedCountry + "&groupId=" + accessGroup.getId();

                  //A.log("parseLine() addAdm1Link:" + addAdm1Link + " code:" + code);
				  String adm1LogMessage = "";
                  adm1LogMessage = "<a href='" + Html.escAttr(addAdm1Link) + "'>" + Html.esc(adm1) + "</a>";
                  //A.log("parseLine() adm1LogMessage:" + adm1LogMessage);

				  getMessageMgr().addToMessages(MessageMgr.notValidAdm1, adm1LogMessage);  

				  // A.log("parseLine() heading:" + heading + " listedAdm1:" + listedAdm1 + " country:" + country);

                  // Don't automatically add. Later we will delete the non-valid specimen adm1 that don't have valid_names.
                  // Then we can add individually when we find the valid_name to automate the mapping.
                  // For now, logging up the upload logs is enough.
                  //(new GeolocaleDb(getConnection())).addAdm1FromSpecimenData(listedAdm1, country, group.getId()); // These will be added as invalid. May then have a valid_name set by an admin.
				}
            }

			/*
			Derive bioregion from country if null during specimen upload
			  If country with only 1 bioregion, use it.
			  If an alternate, use the adm1 bioregion.
				If no adm1 present, or adm1 has no bioregion, don't specify.

            This code figures bioregions. Bit complicated.  A bioregion can be specified
            for a specimen, but it will be overridden if there is an adm1 set and it has
            a different bioregion. Otherwise the bioregion must be in either the country's
            bioregion or alt_bioregion.
            United States, China, India, Nepal, Bhutan and Indonesia have alternatives.
			*/

            String listedBioregion = (String) specimenItem.get("bioregion");
            if (listedBioregion == null) listedBioregion = (String) specimenItem.get("biogeographicregion");
			String useBioregion = GeolocaleMgr.getGeolocaleBioregion(country, adm1); // return country or adm1 as appropriate.
            if (useBioregion != null) {
              if (!useBioregion.equals(listedBioregion)) {
				  String bioregionStr = "";
				  if (listedBioregion != null && !useBioregion.equals(listedBioregion)) bioregionStr = " instead of " + listedBioregion;
				  String message = "Using " + useBioregion + bioregionStr + " for country:" + country;
				  if (adm1 != null && !"".equals(adm1)) message += " adm1:" + adm1;

				  String detail = "code:" + code + " country:" + country + " adm1:" + adm1 + " useBioregion:" + useBioregion + " listedBioregion:" + listedBioregion;
				  getMessageMgr().addToMessages(MessageMgr.correctedBioregion, Html.esc(message), detail);
	          }
            } else {
              if (BioregionMgr.isValid(listedBioregion)) {
                useBioregion = listedBioregion;
              } else {
                // listed bioregion is not valid. Report to the curator?
              }
            }
            if (useBioregion != null) {
				specimenItem.put("bioregion", useBioregion);
			}
			
            otherInfo.append("</features>");
            //A.log("parseLine() otherInfo:" + otherInfo);            
            String isInvalid = specimenXML.isInvalid(otherInfo.toString());
            specimenXML.reset();
            if (isInvalid != null) {
              //s_log.warn("importSpeciments() invalid is null.  otherInfo:" + otherInfo.toString());
              throw new AntwebException("<b>Invalid Column<font color=red>(Not uploaded)</font>:</b>" + "  " + isInvalid);
            } else {
              specimenItem.put("other", otherInfo.toString());
            }

            // Before we are done with specimen...
            //   If an island, change country, adm1 and bioregion to reflect...
            //A.log("parseLine() adm1:" + adm1 + " listedAdm1:" + listedAdm1 + " country:" + country + " islandCountry:" + islandCountry);
            if (islandCountry != null) {
                // Begin Island Adjust
                //A.log("parseLine() name:" + islandCountry.getName() + " country:" + islandCountry.getCountry());

              // 2026-11-11 (Brian Fisher, above): the country is the island's own name (set above), no longer its
              // political parent (islandCountry.getCountry(): United States, Ecuador). island_country stays as the
              // marker of a flagged island this round, so everything that finds an island's specimens by it still does.
              if (islandCountry.getName() != null) {
                  if (islandCountry.getBioregion() != null) specimenItem.put("bioregion", islandCountry.getBioregion());
                  specimenItem.put("island_country", islandCountry.getName());
              } else {
                  s_log.warn("parseLine() lineNum:" + lineNum + " code:" + code + " bioregion:" + islandCountry.getBioregion() + " country:" + islandCountry.getCountry() + " name:" + islandCountry.getName());
              }
			  //String heading = "<b>Adm1 upgraded to Island Country</b> ";
			  //String message = islandCountry.getName();
			  //getMessageMgr().addToMessages(MessageMgr.adm1UpgradeToIsland, message);   
			}

            //A.log("parseLine() 2 taxonItem:" + taxonItem);

            if (taxonItem.get("subspecies") != null) {
              taxonItem.put("rank", Rank.SUBSPECIES);
            } else {
              taxonItem.put("rank", Rank.SPECIES);
            }

            // Called casteNotes here because we derive the caste and subcaste from it.
            // In the upload file it is called caste or lifestagesex.
            String casteNotes = (String) specimenItem.get("caste"); 
            if (casteNotes != null) {
              specimenItem.put("life_stage", casteNotes);
            }
            String[] casteValues = Caste.getCasteValues(casteNotes); 
            String caste = casteValues[0];
            String subcaste = casteValues[1];
            if (casteNotes == null) {
              //getMessageMgr().addToMessages(MessageMgr.noCasteNotes); // lifeStage field
              getMessageMgr().flag("noCasteNotes"); 
            }
            if (casteNotes != null &&  caste == null) {
              getMessageMgr().addToMessages(MessageMgr.unrecognizedCaste, Html.esc(casteNotes)); 
            }
            if (caste != null) specimenItem.put("caste", caste);
            if (subcaste != null) specimenItem.put("subcaste", subcaste);

            String taxonName = UploadUtil.makeName(specimenItem);
            if (taxonName == null) {
              if (code != null) {
                errorMessage = "makeTaxonNameError code:" + code;
                getMessageMgr().addToMessages(MessageMgr.makeTaxonNameError, Html.esc(code));

/*           // Would be good to load even though bad taxonomic info with a flag. But unintended consequences.
                if (AntwebProps.isDevMode()) {
                  specimenItem.put("flag", "red");
                  A.log("parseLine() flagged:" + code);
                } */

              } else {
                errorMessage = "code Not Found In Line line:" + lineNum + " displayLine:" + LineNumMgr.getDisplayLineNum(lineNum);
                getMessageMgr().addToMessages(MessageMgr.codeNotFoundInLine, "line:" + LineNumMgr.getDisplayLineNum(lineNum));
              }
                getMessageMgr().uncountRefusedPlaces(placeAtLineStart);   // a refused line is not a specimen (review of #420)
                return errorMessage;
            } else {
              specimenItem.put("taxon_name", taxonName);
              taxonItem.put("taxon_name", taxonName);            
              String uploadedAs = uploadedNameBeforeGenusMove(taxonName, synonymGenusMove);
              if (uploadedAs != null) specimenItem.put("original_taxon_name", uploadedAs);
              synonymGenusMove = null;
            }      
            
//if ("casent0187122".equals(code)) A.log("parseLine() 1");                  
            taxonItem.put("source", shortFileName);
            taxonItem.put("line_num", Integer.valueOf(lineNum).toString());
            taxonItem.put("access_group", accessGroup.getId());
            
            //if (!taxonItem.containsKey("fossil")) taxonItem.put("fossil", 0);

            specimenItem.put("line_num", Integer.valueOf(lineNum).toString());
            specimenItem.put("access_group", accessGroup.getId());
            specimenItem.put("access_login", curator.getId());

            // put a subfamily in front of the TOC
            if (taxonItem.containsKey("toc") && !"".equals(taxonItem.get("toc"))) {
                if (taxonItem.containsKey("subfamily") && !"".equals(taxonItem.get("subfamily"))) {
                    taxonItem.put("toc", taxonItem.get("subfamily") + (String) taxonItem.get("toc"));
                } else {
                    taxonItem.put("toc", null);
                }
            }
            
            if (AntwebProps.isDevMode()) {
              // A.log("parseLine() code:" + (String) specimenItem.get("code") + " withinCountry:" + isWithinCountryBounds(specimenItem) + " withingAdm1:" + isWithinAdm1Bounds(specimenItem));
            }

            cleanCollectionCode(specimenItem);

            Coordinate coord = getCoordinate(specimenItem);
            cleanLocalityCode(specimenItem, coord);

            String withinCountryBoundsMsg = isWithinCountryBounds(specimenItem, coord);
			if (withinCountryBoundsMsg != null) {
				String displayCode = "<a href='" + AntwebProps.getDomainApp() + "/specimen.do?code=" + Html.url(specimenItem.get("code")) + "'>" + Html.esc(specimenItem.get("code")) + "</a>";
				getMessageMgr().addToMessages(MessageMgr.latLonNotInCountryBounds, displayCode, withinCountryBoundsMsg);  	
                specimenItem.put("flag", "red");
			    specimenItem.put("issue", MessageMgr.latLonNotInCountryBounds);  							
			} else {
				//if (AntwebProps.isCAS(group) || AntwebProps.isDavis(group)) {
				  String withinAdm1BoundsMsg = isWithinAdm1Bounds(specimenItem);
				  if (withinAdm1BoundsMsg != null) {
					String displayCode = "<a href='" + AntwebProps.getDomainApp() + "/specimen.do?code=" + Html.url(specimenItem.get("code")) + "'>" + Html.esc(specimenItem.get("code")) + "</a>";
					getMessageMgr().addToMessages(MessageMgr.latLonNotInAdm1Bounds, displayCode, withinAdm1BoundsMsg);  				
                    specimenItem.put("flag", "red");
   			        specimenItem.put("issue", MessageMgr.latLonNotInAdm1Bounds);  							
				  }
				//}
            }
            
            setHigherTaxonomicHierarchy(specimenItem);
            setHigherTaxonomicHierarchy(taxonItem);

            /*
            if (curator.isAdmin()) {
              // boolean isAllAscii = Utility.isAllASCII(speciesName);
              String isAscii = Utility.getASCII(speciesName);
              if ("false".equals(isAscii)) {
                // isAllAscii has been modified to return a corrected String if the space is a 160.    Use it now?

                // s_log.warn("parseLine() Non ASCII characters.  lineNum:" + lineNum + " for taxonName:" + taxonName + " species:" + speciesName + " isAllAscii:" + isAllAscii);
                //getUploadDetails().getNonAsciiTaxonNameSet().add(taxonName);
                //String heading = "<b>Non ASCII TaxonNames <font color=red>(not uploaded)</font></b>";
                //getMessageMgr().addToMessageSets(heading, taxonName);
                //getMessageMgr().addToMessages(MessageMgr.nonASCII, taxonName);
                //ok = false;
              }
            }
            */
            //A.log("parseLine() logFileName:" + getUploadDetails().getLogFileName());

        } catch (RESyntaxException e) {
            s_log.error("parseLine() e:" + e);
            //AntwebUtil.errorStackTrace(e);
            errorMessage = "e:" + e;
        }

        // Damaged accents of this line (reviews of #420): said at the end of parseLine, so a line refused anywhere above
        // (errorMessage set) is not counted, and the report names this line's code. The email counts the different
        // values; the report lists the first GARBLED_SHOWN of them, each with the codes of every line that has it.
        // The place counts of the email follow the same rule: a line refused after its place checks is not counted.
        // (A line processLine skips later keeps its damaged values counted and listed: they are in the curator's file.)
        if (errorMessage != null) getMessageMgr().uncountRefusedPlaces(placeAtLineStart);
        if (errorMessage == null) {
            for (String pending : garbledPending) {
                // counted by the whole value, shown as its excerpt (D-735 shortens only what is shown: two long notes
                // with the same damaged place are two values; review of #557)
                int split = pending.indexOf(GARBLED_SPLIT);
                String whole = pending.substring(0, split), value = pending.substring(split + 1);
                String shown = Html.esc(value);
                if (garbledSeen.add(whole)) {
                    getMessageMgr().countGarbled();
                    if (!isGarbledShown(value) && garbledListed.size() < GARBLED_SHOWN) {
                        garbledListed.add(value);
                        getMessageMgr().addToMessages(MessageMgr.garbledText, shown);
                    } else if (isGarbledShown(value)) {
                        getMessageMgr().addRepeat(MessageMgr.garbledText, shown);
                    }
                } else if (isGarbledShown(value)) {
                    getMessageMgr().addRepeat(MessageMgr.garbledText, shown);
                }
            }
        }

        Profiler.profile("parseLine", startTime);

        //if ("casent0187122".equals(code)) A.log("parseLine() code:" + code + " ok:" + ok);

        return errorMessage;  // end parseLine()
    }

	private static final int s_countryOutOfBounds = 0;
	private static String s_withinBoundsCountry;
	private static int s_withinBoundsCountryCount = 0;
	private static int s_lastCountryCount = 0;

    private static final HashMap<String, String> latLonHash = new HashMap<>();

    private static Coordinate getCoordinate(Hashtable specimenItem) {
		Object latObj = specimenItem.get("decimal_latitude");
		Object lonObj = specimenItem.get("decimal_longitude");
		if (latObj == null || lonObj == null) {
          //s_log.warn("getCoordinate() no lat/lon for code:" + specimenItem.get("code"));	
          return null;	
		}
		if (
		     "-999.9".equals(latObj.toString()) || "-999.9".equals(lonObj.toString())
		  || "".equals(latObj.toString()) || "".equals(lonObj.toString())		
		   ) {
		   //A.log("getCoordinate() true. latObj or lonObj = -999.9 which means it wasn't entered at all.");
		   return null;
		}
        Float lat = (Float) latObj;
        Float lon = (Float) lonObj;
        return new Coordinate(lon, lat);
    }

    /** The upload report's line for a country stored under AntWeb's spelling (GeolocaleMgr.getCountrySpelledLike):
     *  "México -> Mexico", HTML escaped; the report page shows the two as "In your file" and "AntWeb". */
    public static String countrySpellingLine(String uploaded, String stored) {
        return Html.esc(uploaded + " -> " + stored);
    }

    /** A code with a double quote is listed in the upload report with the code it is stored as (UploadUtil.quotesToDash). */
    private void reportQuotes(String code, String kind) {
        if (code == null || !code.contains("\"")) return;
        getMessageMgr().addToMessages(MessageMgr.codeQuoteReplaced,
            Html.esc(kind + " code " + code + " stored as " + UploadUtil.quotesToDash(code)));
    }

    public void cleanLocalityCode(Hashtable specimenItem, Coordinate coord) {
        String code = (String) specimenItem.get("code");
        reportQuotes((String) specimenItem.get("localitycode"), "locality");
        String localityCode = plainLocalityCode((String) specimenItem.get("localitycode"), coord);
        if (localityCode != null) {
            specimenItem.put("localitycode", localityCode);
        } else {
            A.iLog(7, "cleanLocalityCode() null locality for code:" + code, 1000);
        }
    }

    /**
     * The locality code as it is stored: plain text, never URL-encoded (2026-10-22).
     *
     * UploadUtil.cleanCode removes spaces, %, # and apostrophes, as before. A code that is missing, "Null" or
     * shorter than 5 characters, on a specimen with coordinates, becomes "loc" (or the short code) followed by
     * "lat,lon", as before.
     *
     * Until 2026-10-22 the code was then passed through HttpUtil.encodePath (ISO-8859-1), so "Ahi <5m" was
     * stored as "Ahi%3C5m", "Français" as "Fran%E7ais" and any character outside ISO-8859-1 (a curly
     * apostrophe) as "%3F". Links encoded that once more (locality.do?code=Ahi%253C5m). Every link builder
     * encodes the plain code once (Html.url, UTF-8); the database lookups compare the plain code
     * (LocalityDb.getLocalityByCode). docs/flows/specimen-upload.md, "Locality and collection codes".
     */
    public static String plainLocalityCode(String localityCode, Coordinate coord) {
        if (localityCode != null) {
            localityCode = UploadUtil.cleanCode(localityCode);
            // specimen.localitycode is utf8mb3: a character outside the Basic Multilingual Plane (an emoji) would fail
            // the insert. It becomes "?", as the old encoding made it.
            localityCode = localityCode.replaceAll("[^\\u0000-\\uFFFF]", "?");
        }
        if (("Null".equals(localityCode) || localityCode == null || localityCode.length() < 5)
                && coord != null && coord.getLat() != 0 && coord.getLon() != 0) {
            String latLon = "" + coord.getLat() + "," + coord.getLon();
            if ("Null".equals(localityCode) || localityCode == null) localityCode = "loc";
            localityCode = UploadUtil.cleanCode(localityCode + latLon);
        }
        return localityCode;
    }

    /**
     * The collection code as it is stored: UploadUtil.cleanCode of the value given. A specimen without a collection code
     * (none given, or nothing left after cleaning) is stored without one (null) and is in no collection (Brian Fisher,
     * 2026-10-30). Until then it got a random one-off code ("tc" + a number, UploadUtil.createCode, now removed), a
     * different one at every upload, and each counted as a collection of its own (groups.do Collections).
     */
    public void cleanCollectionCode(Hashtable specimenItem) {
        String collectionCode = (String) specimenItem.get("collectioncode");
        reportQuotes(collectionCode, "collection");
        specimenItem.remove("collectioncode");
        collectionCode = storedCollectionCode(collectionCode);
        if (collectionCode != null) specimenItem.put("collectioncode", collectionCode);
    }

    private static void putOrRemove(Hashtable specimenItem, String key, String value) {
        if (value == null) specimenItem.remove(key);
        else specimenItem.put(key, value);
    }

    /** The collection code stored for a value given in the upload: cleaned, or null when there is none (2026-10-30). */
    public static String storedCollectionCode(String given) {
        String collectionCode = UploadUtil.cleanCode(given);
        if (collectionCode == null || collectionCode.trim().isEmpty()) return null;
        return collectionCode;
    }

    private String isWithinCountryBounds(Hashtable specimenItem, Coordinate coord) {
        boolean isWithinBounds = true;

        if (coord == null) return null;
        float lat = coord.getLat();
        float lon = coord.getLon();

        String country = (String) specimenItem.get("country");
        //A.log("isWithinBounds() specimen country:" + country + " adm1:" + adm1 + " lat:" + lat + " lon:" + lon);

        if (country == null) return null;

        if (!country.equals(s_withinBoundsCountry)) {
          s_lastCountryCount = s_withinBoundsCountryCount;
          s_withinBoundsCountryCount = 1;
          s_withinBoundsCountry = country;
        } else {
          ++s_withinBoundsCountryCount;
        }
        //A.log("isWithinBounds() country:" + country + " s_country:" + s_withinBoundsCountry + " count:" + s_withinBoundsCountryCount);
        
        Geolocale geoCountry = GeolocaleMgr.getCountry(country);
        if (geoCountry != null) {
          // Test lat/lon

          isWithinBounds = geoCountry.isWithinBounds(lat, lon);
          //A.log("isWithinBounds:" + isWithinBounds);
                    
          // Currently Fiji breaks in Locality.isWithinBounds(). For now, return true;
          //if ("Fiji".equals(country) || "French Polynesia".equals(country)) return true;
          
          if (!isWithinBounds) {
            ++ s_adm1OutOfBounds;          
            //A.log("isWithinBounds() FALSE geoCountry:" + country + " coords:" + geoCountry.getCoords() + " boundingBox:" + geoCountry.getBoundingBox() + " lat:" + lat + " lon:" + lon);            
          }
        } {
          // geoCountry not found
        }

        if (!isWithinBounds) {
          //if (s_withinBoundsCountryCount == 1) A.log("isWithinBounds() code:" + specimenItem.get("code") + " country:" + country + " boundingBox:" + geoCountry.getBoundingBoxStr() + " lat:" + lat + " lon:" + lon + " countryOutOfBounds:" + s_countryOutOfBounds + " lastCountryCount:" + s_lastCountryCount);
          String logMsg = "code:" + specimenItem.get("code") + " country:" + country + " boundingBox:" + geoCountry.getBoundingBoxStr() + " lat:" + lat + " lon:" + lon;
          return logMsg;
  	  	  //LogMgr.appendLog("outOfBounds"  + group.getId() + ".txt", logMsg);
        }        
        
        return null; // Return a message in case of issue.
    }

	private static int s_adm1OutOfBounds = 0;
	private static String s_withinBoundsAdm1;
	private static int s_withinBoundsAdm1Count = 0;
	private static int s_lastAdm1Count = 0;

    private String isWithinAdm1Bounds(Hashtable specimenItem) {
        boolean isWithinBounds = true;
  
        String adm1 = (String) specimenItem.get("adm1");    
        if (adm1 == null) return null;
        if ("Cauca".equals(adm1)) return null;
        if ("Galapagos".equals(adm1)) return null;
        
        String country = (String) specimenItem.get("country");    
        //A.log("isWithinBounds() code:" + specimenItem.get("code") + " country:" + country + " adm1:" + adm1 + " lat:" + lat + " lon:" + lon);
        
        Coordinate coord = getCoordinate(specimenItem);
        if (coord == null) return null;
        float lat = coord.getLat();
        float lon = coord.getLon();
        
      // Check the bounds
        if (!adm1.equals(s_withinBoundsAdm1)) {
          s_lastAdm1Count = s_withinBoundsAdm1Count;
          s_withinBoundsAdm1Count = 1;
          s_withinBoundsAdm1 = adm1;
        } else {
          ++s_withinBoundsAdm1Count;
        }
        //A.log("isWithinBounds() adm1:" + adm1 + " s_adm1:" + s_withinBoundsAdm1 + " count:" + s_withinBoundsAdm1Count);

        Geolocale geoAdm1 = GeolocaleMgr.getAdm1(adm1, country);
        if (geoAdm1 != null) {
          // Test lat/lon
          //if (!geoAdm1.getIsValid()) return true; // We only complain about valid adm1 out of bounds.

          isWithinBounds = geoAdm1.isWithinBounds(lat, lon);
          //A.log("isWithinBounds() geoAdm1:" + geoAdm1.getName() + " withinBounds:" + isWithinBounds);

          // Currently Fiji breaks in Locality.isWithinBounds(). For now, return true;
          //if ("Fiji".equals(country) || "French Polynesia".equals(country)) return true;

          if (!isWithinBounds) {
            ++ s_adm1OutOfBounds;
            //A.log("isWithinAdm1Bounds() FALSE geoAdm1:" + adm1 + " centroid:" + geoAdm1.getCentroid() + " boundingBox:" + geoAdm1.getBoundingBox() + " lat:" + lat + " lon:" + lon);            
          }
        } {
          // A.log("isWithinAdm1Bounds() adm1:" + adm1 + " not found.");
          // geoAdm1 not found
        }

        if (!isWithinBounds) {
          //if (s_withinBoundsAdm1Count == 1) A.log("isWithinBounds() code:" + specimenItem.get("code") + " adm1:" + adm1 + " boundingBox:" + geoAdm1.getBoundingBoxStr() + " lat:" + lat + " lon:" + lon + " adm1OutOfBounds:" + s_adm1OutOfBounds + " lastAdm1Count:" + s_lastAdm1Count);
          String logMsg = "code:" + specimenItem.get("code") + " adm1:" + adm1 + " boundingBox:" + geoAdm1.getBoundingBoxStr() + " lat:" + lat + " lon:" + lon;
  	  	  return logMsg;
  	  	  //LogMgr.appendLog("outOfBounds"  + group.getId() + ".txt", logMsg);
        }        
        
        return null;
    }
    
    protected ArrayList<String> getHeaderArrayList() {
    /* the important columns in specimen
       *Mark Note.  toc is not among the headers as far as I can tell.
       These are lowercased from the specimen headers.

       Header/db field anomalies.  (This list could be incomplete.)
         Biota:LocXYAccuracy          Spec:LatLonMaxError      DB:locxyaccuracy        UI:Lat. Lon. max error
         Biota:DateCollected(Start)   Spec:DateCollectedStart  DB:datecollectedstart   UI:Date collected
         Biota:DateCollected(End)     Spec:DateCollectedEnd    DB:datecollectedend     UI:Date collected end

       Specimen Header Array - This is the only place that should require addition for most cases 
         (not requiring data type transformation, and where the header name equals the database column 
         
          To be added: 
          Added: medium, locxyaccuracy, microhabitat, datedetermined, determinedby
            , "specimennotes", "dnaextractionnotes", "localitynotes", "elevationmaxerror" 
          Do not add (manually handled below): datescollected, loclatitude, loclongitude, elevation
          To be removed: 1st instance of duplicates.  toc.                
          , "elevation"  - elevation added by Mark on May 25, 2011         
       */

       if (m_headerArrayList != null) return m_headerArrayList;
       m_headerArrayList = buildHeaderArrayList();
       return m_headerArrayList;
    }

    /** Every specimen-file header the upload reads into a specimen field (lower case). UploadLineColumns builds on it. */
    public static java.util.List<String> knownHeaders() {
        return java.util.Collections.unmodifiableList(buildHeaderArrayList());
    }

    private static ArrayList<String> buildHeaderArrayList() {
       ArrayList<String> m_headerArrayList = new ArrayList<>();
       m_headerArrayList.add("specimencode");
       m_headerArrayList.add("subfamily");
       m_headerArrayList.add("tribe");
       m_headerArrayList.add("genus");
       m_headerArrayList.add("species");
       m_headerArrayList.add("[species]genus");
       m_headerArrayList.add("speciesgenus");
       m_headerArrayList.add("subgenus");
       m_headerArrayList.add("speciesgroup");
       m_headerArrayList.add("speciesname");
       m_headerArrayList.add("subspecies");
       m_headerArrayList.add("typestatus");
       m_headerArrayList.add("country");
       m_headerArrayList.add("biogeographic region");
       m_headerArrayList.add("biogeographicregion");
       m_headerArrayList.add("bioregion");
       m_headerArrayList.add("adm1");
       m_headerArrayList.add("adm2");
       m_headerArrayList.add("localityname");
       m_headerArrayList.add("localitycode");
       m_headerArrayList.add("collectioncode");
       m_headerArrayList.add("habitat");
       m_headerArrayList.add("method");
       m_headerArrayList.add("ownedby");
       m_headerArrayList.add("locatedat");
       m_headerArrayList.add("collectedby");
       m_headerArrayList.add("toc");
       m_headerArrayList.add("lifestagesex");
       m_headerArrayList.add("medium");
       //m_headerArrayList.add("collxyaccuracy");
       m_headerArrayList.add("locxyaccuracy");
       m_headerArrayList.add("latlonmaxerror");
       m_headerArrayList.add("microhabitat");
       m_headerArrayList.add("determinedby");
       m_headerArrayList.add("specimennotes");
       m_headerArrayList.add("dnaextractionnotes");
       m_headerArrayList.add("dnanotes");
       m_headerArrayList.add("localitynotes");
       m_headerArrayList.add("elevationmaxerror");
       m_headerArrayList.add("collectionnotes");
       m_headerArrayList.add("datecollectedstart");
       m_headerArrayList.add("datecollected(start)");
       m_headerArrayList.add("datecollectedend");
       m_headerArrayList.add("datecollected(end)");
       m_headerArrayList.add("family");
       m_headerArrayList.add("datedetermined");
       m_headerArrayList.add("kingdom");
       m_headerArrayList.add("phylum");
       m_headerArrayList.add("class");
       m_headerArrayList.add("order");           

   // if (!(group.getId() == 1))
       m_headerArrayList.add("collxyaccuracy");

       m_headerArrayList.add("taxonworks_co_id");

       // Optional. Previous determinations, newest first, separated by " | ".
       m_headerArrayList.add(PREVIOUS_DETERMINATIONS_HEADER);

      return m_headerArrayList; 
    }

    /** Optional specimen-file column (any case): previous determinations as text. */
    public static final String PREVIOUS_DETERMINATIONS_HEADER = "previousdeterminations";
    public static final String PREVIOUS_DETERMINATIONS_COLUMN = "previous_determinations";

    /**
     * The specimen table column a specimen-file header is stored in, or null when the
     * header is not one of the specimen columns (it then goes to the "other" XML).
     * Same rules as SpecimenUpload.getSpecimenColumns(): case-insensitive, trimmed.
     */
    public static String specimenColumnForHeader(String header) {
        if (header == null) return null;
        String head = header.toLowerCase().trim();
        if (!buildHeaderArrayList().contains(head)) return null;
        String translated = buildColumnTranslations().get(head);
        return translated != null ? translated : head;
    }

    private String[] fileHeaders;

    /** The header line of the file being read, so the report can name a column as the curator's file does. */
    protected void setFileHeaders(String headerLine) {
        fileHeaders = headerLine == null ? null : headerLine.split("\t", -1);
    }

    /** The file's own name of column colIndex; the AntWeb name when the header is not known. */
    String fileHeader(int colIndex, String col) {
        if (fileHeaders == null || colIndex >= fileHeaders.length) return col;
        // A byte-order mark on the first header and quotes around a header are not part of the name (review of #420).
        String head = fileHeaders[colIndex].replace("\uFEFF", "").trim();
        if (head.length() >= 2 && (head.charAt(0) == '"' || head.charAt(0) == '\'')
            && head.charAt(head.length() - 1) == head.charAt(0)) head = head.substring(1, head.length() - 1).trim();
        return head.isEmpty() ? col : head;
    }

    protected Hashtable<String, String> getColumnTranslations() {
        return buildColumnTranslations();
    }

    private static Hashtable<String, String> buildColumnTranslations() {
        // *Thau Note:  Somewhat goofy way to match specimen field names to  
        // the database schema.  There's a better way to do this, but I don't have time now!
        // Mark Note.  If the column in the specimen file differs from the database field, map it.
        // Add it here AND above to the headerArrayList!

        Hashtable<String, String> columnTranslations = new Hashtable<>();
        //     put ( specimen header, db column name )
        columnTranslations.put("speciesgenus", "genus");
        columnTranslations.put("specimencode", "code");
        columnTranslations.put("speciesname", "species");
        columnTranslations.put("[species]genus", "genus");
        columnTranslations.put("typestatus", "type_status");
        columnTranslations.put("biogeographicregion", "biogeographicregion");
        columnTranslations.put("lifestagesex", "caste");
        columnTranslations.put("datecollected(start)", "datecollectedstart");
        columnTranslations.put("datecollected(end)", "datecollectedend");
        //columnTranslations.put("datecollectedstart", "datecollectedstartstr");
        //columnTranslations.put("datecollectedend", "datecollectedendstr");        
        columnTranslations.put("locxyaccuracy", "latlonmaxerror");
        columnTranslations.put("kingdom", "kingdom_name");
        columnTranslations.put("phylum", "phylum_name");
        columnTranslations.put("class", "class_name");
        columnTranslations.put("order", "order_name");  
        columnTranslations.put("dnanotes", "dnaextractionnotes");   
     
        // Michelle (CAS) records some info in collxyaccuracy that is NOT simply used as a collectionnotes
        // field.  Jack (Utah) does.
        //if (!(group.getId() == 1))
        
        columnTranslations.put("collxyaccuracy", "collectionnotes");        

        columnTranslations.put(PREVIOUS_DETERMINATIONS_HEADER, PREVIOUS_DETERMINATIONS_COLUMN);
        
        return columnTranslations;
    }


    private String displayStringArray(String[] stringArray) {
      String string = "";
      for (int i = 0 ; i < stringArray.length ; ++i) {
        string += " i:" + i + " " + stringArray[i];
      }    
      return string;
    }

    private static int figuredElevation = 0;
    private static int greaterThanElevation = 0;
    private static int rangeElevation = 0;
    private static int decimalElevation = 0;
    private static int unfathomableElevation = 0;

    void elevationReport() {
      s_log.info("FiguredElevations:" + figuredElevation
              + " greaterThanElevation:" + greaterThanElevation
              + " decimalElevation:" + decimalElevation
              + " rangeElevation:" + rangeElevation
              + " unfathomableElevation:" + unfathomableElevation);
    }
    
    private Integer getElevationFromString(String element, int lineNum) {
        if (element == null || element.equals("")) return null;
        Integer elevation = null;
        String elemStr = element.toLowerCase();
        try {
            //s_log.warn("getElevationFromString() 1 elevation:" + elemStr);
            int commaIndex = elemStr.indexOf(",");
            if (commaIndex > 0) {
                elemStr = elemStr.substring(0, commaIndex) + elemStr.substring(commaIndex + 1);
                //A.log("getElevationFromString() has , in elevation:" + element + " elemStr:" + elemStr + " commaIndex:" + commaIndex);            
            }            
            
            if (elemStr.indexOf("\"") == 0) {
                elemStr = elemStr.substring(1);
                //A.log("getElevationFromString()  1 has \" in elevation:" + element + " elemStr:" + elemStr);            
                if (elemStr.indexOf("\"") == elemStr.length() - 1) {
                    elemStr = elemStr.substring(0, elemStr.length() -1);
                    //A.log("getElevationFromString() 2 \" in elevation:" + element + " elemStr:" + elemStr);                            
                }
            }                        
            
            if (elemStr.indexOf("m") > 0) {
                elemStr = elemStr.substring(0, elemStr.indexOf("m"));

                if (figuredElevation < 100) {
                  //s_log.warn("getElevationFromString() has m elevation:" + element + " elemStr:" + elemStr);            
                }
            }
            if (elemStr.contains("ca ")) {
                elemStr = elemStr.substring(elemStr.indexOf("ca ") + 3);      
                //s_log.warn("getElevationFromString() has ca elevation:" + element + " elemStr:" + elemStr);
            }
            if (elemStr.contains("<")) {
                ++greaterThanElevation;
                elemStr = elemStr.substring(elemStr.indexOf("<") + 1);
                //s_log.warn("getElevationFromString() GreaterThan elevation:" + element + " elevation:" + elemStr);
            }
            if (elemStr.contains(">")) {
                ++greaterThanElevation;
                elemStr = elemStr.substring(elemStr.indexOf(">") + 1);
                //s_log.warn("getElevationFromString() GreaterThan elevation:" + element + " elevation:" + elemStr);
            }
            if (elemStr.contains("~")) {
                ++greaterThanElevation;
                elemStr = elemStr.substring(elemStr.indexOf("~") + 1);
                //s_log.warn("getElevationFromString() GreaterThan elevation:" + element + " elevation:" + elemStr);
            }        
            if (elemStr.indexOf("-") >= 1) {
                // We take the average of the two
                ++rangeElevation;
                String lowRange = elemStr.substring(0, elemStr.indexOf("-")).trim();
                elemStr = elemStr.substring(elemStr.indexOf("-") + 1).trim();
                double averageElev = (Integer.parseInt(lowRange) + Integer.parseInt(elemStr)) / 2d;
                int averageElevInt = Double.valueOf(averageElev).intValue();
                elemStr = Integer.valueOf(averageElevInt).toString();
                //s_log.warn("getElevationFromString() RangeElevation elevation:" + element + " elevation:" + elemStr);
            }
            if (elemStr.indexOf("to") >= 1) {
                // We take the average of the two
                ++rangeElevation;
                String lowRange = elemStr.substring(0, elemStr.indexOf("to")).trim();
                elemStr = elemStr.substring(elemStr.indexOf("to") + 2).trim();
                double averageElev = (Integer.parseInt(lowRange) + Integer.parseInt(elemStr)) / 2d;
                int averageElevInt = Double.valueOf(averageElev).intValue();
                elemStr = Integer.valueOf(averageElevInt).toString();
                //s_log.warn("getElevationFromString() RangeElevation elevation:" + element + " elevation:" + elemStr);
            }
            if (elemStr.contains("+")) {
                ++greaterThanElevation;
                elemStr = elemStr.substring(0, elemStr.indexOf("+"));
                //s_log.warn("getElevationFromString() GreaterThan elevation:" + element + " elevation:" + elemStr);
            }      
            if (elemStr.indexOf(".") > 0) {
                ++decimalElevation;
                elemStr = elemStr.substring(0, elemStr.indexOf("."));
                elemStr = new BigDecimal(elemStr).intValue() + "";
               //s_log.warn("getElevationFromString() decimal Elevation elevation:" + element + " elevation:" + elemStr);
            }        
            elemStr = elemStr.trim();

            elevation = Integer.valueOf(elemStr);
            ++figuredElevation;
        } catch (Exception e) {
            ++unfathomableElevation;
            //s_log.error("getElevationFromString() unfathomable elevation:" + element + " line:" + lineNum + " elevation:" + elemStr + " e:" + e);

            //String heading = "<b>Incorrect elevation format</b>";   
            //getMessageMgr().addToMessageStrings(heading, "Line:" + lineNum + " elevation:" + element);          
            getMessageMgr().addToMessages(MessageMgr.incorrectElevationFormat, "Line:" + lineNum + " elevation:" + Html.esc(element));          
        }
        return elevation;
    }
    

    public void handleWorldAntsSpeciesCheck(String taxonName, Status status, String family, String subfamily, String genus) {

      Date startTime = new Date();
          
       s_log.error("handleWorldAntsSpeciesCheck() Specimen Upload no longer uses handleWorlAntsSpeciesCheck(), except via addMissingGenus() or homononymMirroringTaxon.");
       //if (AntwebProps.isDevMode()) AntwebUtil.logStackTrace();
       //if (true) return;

       // This is overriding the same method in AntwebUpload.java
       if (Status.UNRECOGNIZED.equals(status.getValue())) {         
            // getUploadDetails().getPassWorldantsSpeciesCheckSet().add(taxonName);
         //String heading = "<b>Taxon names not found in Bolton World Catalog.  <font color=green>(uploaded)</font></b>";
         //if (AntwebProps.isDevMode()) heading += "SpecimenUpload.handleWorldantsSpeciesCheck()";
         String displayName = Taxon.makeDescriptionLink(taxonName);

         //getMessageMgr().addToMessageSets(heading, displayName);
         getMessageMgr().addToMessages(MessageMgr.taxonNameNotFoundInBolton, displayName);
         //return;  // We do want to upload these, and flag them.
       } else if (Status.usesCurrentValidName(status.getValue())) {
         s_log.error("handleWorldAntsSpeciesCheck() This shouldn't happen.  Didn't we swap out and go with the currentValidName?  taxonName:" + taxonName);
       } else {
         s_log.info("handleWorldAntsSpeciesCheck() status:" + status.getValue() + " not handled for taxon:" + taxonName);
       }
	  Profiler.profile("handleWorldAntsSpeciesCheck", startTime);       
    }
    
    

    /** identifiedOnlyTo() answers. */
    public static final String GENUS = "genus";
    public static final String SUBFAMILY = "subfamily";

    /**
     * How far a line of the file is identified when it has no species (Brian Fisher, 2026-10-28), from the subfamily,
     * genus and species columns as given: GENUS when it gives a genus (not a placeholder such as "(indet)") but no
     * species; SUBFAMILY when it gives a subfamily (not a missing one, see isMissingSubfamily) but no genus and no
     * species; otherwise null. Both are uploaded with species "(indet)" (status indetermined, as "(indet)" typed in
     * the species column), the genus or "(Subfamily)" in the genus place: Pheidole (indet), (Myrmicinae) (indet).
     */
    public static String identifiedOnlyTo(String subfamilyName, String genusName, String speciesName) {
        // 2026-10-28: "sp.", "indet", "undet", "(indet)" (any case, trailing period) count as no species: these lines are
        // filed as "(indet)" too and belong in the same report section.
        // A trailing "?" is stripped by the parse ("indet?" is filed as "(indet)"), so it is stripped here too.
        String species = speciesName == null ? null : Formatter.stripString(speciesName, "?").trim();
        if (!Utility.isBlank(species) && !UploadUtil.isSpEpithet(species) && !UploadUtil.isIndetEpithet(species)) return null;
        boolean hasGenus = !Utility.isBlank(genusName) && org.calacademy.antweb.home.PlaceTotals.isIdentifiedToGenus(genusName.trim());
        if (hasGenus) return GENUS;
        boolean noGenus = Utility.isBlank(genusName) || "(indet)".equals(genusName.trim());
        if (noGenus && !isMissingSubfamily(subfamilyName)) return SUBFAMILY;
        return null;
    }

    /**
     * A subfamily value that says nothing (Brian Fisher, 2026-10-22): none, AntWeb's placeholder "(formicidae)", or
     * "indet" / "(indet)" / "undet" typed in the file.
     */
    public static boolean isMissingSubfamily(String subfamilyName) {
        if (subfamilyName == null) return true;
        String s = subfamilyName.trim().toLowerCase(Locale.ROOT);
        if (s.startsWith("(") && s.endsWith(")") && s.length() > 2) s = s.substring(1, s.length() - 1).trim();
        return s.isEmpty() || "formicidae".equals(s) || "indet".equals(s) || "undet".equals(s);
    }

    /**
     * The subfamily of an upload line (Brian Fisher, 2026-10-22): when the file gave none or "(indet)" and the genus is
     * an AntCat genus, the subfamily of that genus ('(indet)decamorium decem' becomes 'myrmicinaedecamorium decem');
     * otherwise the subfamily as given. antcatSubfamily: genus name -> its subfamily in AntCat, or null.
     */
    public static String subfamilyFromGenus(String subfamilyName, String genusName, java.util.function.Function<String, String> antcatSubfamily) {
        if (!isMissingSubfamily(subfamilyName) || genusName == null || genusName.isBlank()
            || !org.calacademy.antweb.home.PlaceTotals.isIdentifiedToGenus(genusName)) return subfamilyName;
        String fromGenus = antcatSubfamily.apply(genusName.trim().toLowerCase(Locale.ROOT));
        return fromGenus == null || fromGenus.isBlank() ? subfamilyName : fromGenus;
    }

    /** The subfamily AntCat gives a genus (any status; a valid genus row first), or null when AntCat has no such ant genus. */
    static String antcatSubfamilyOfGenus(String genusName) {
        ArrayList<Genus> genera;
        try {
            genera = TaxonMgr.getGenera();
        } catch (RuntimeException e) {
            return null;   // names not loaded
        }
        String found = null;
        for (Genus g : genera) {
            if (!genusName.equals(g.getName()) || g.getSubfamily() == null || !Subfamily.isValidAntSubfamily(g.getSubfamily())) continue;
            if (Status.VALID.equals(g.getStatus())) return g.getSubfamily();
            if (found == null) found = g.getSubfamily();
        }
        return found;
    }

    /** A subfamily AntWeb has for the ants, in any status (valid, unavailable, incertae_sedis ...). */
    static boolean isKnownAntSubfamily(String subfamily) {
        if (subfamily == null) return false;
        if (Subfamily.isValidAntSubfamily(subfamily)) return true;
        java.util.List<Taxon> all = TaxonMgr.getSubfamilies();
        if (all != null) for (Taxon t : all) if (subfamily.equals(t.getName()) && t.isAnt()) return true;
        return "incertae_sedis".equals(subfamily);
    }

    /**
     * Whether the species column holds a genus name (Brian Fisher, 2026-11-07): one word of letters that is a genus of
     * isGenus (AntCat's ant genera, valid or synonym). Placeholders "(indet)" and morphospecies codes are never one.
     * Many real epithets match a genus name (Atta cephalotes, Solenopsis azteca), so the upload flags it only when
     * AntCat does not know the combination (flagSpeciesIsGenusName): Pyramica strumigenys, Tetramorium triglyphothrix.
     */
    public static boolean flagSpeciesIsGenusName(String species, java.util.function.Predicate<String> isGenus,
            java.util.function.BooleanSupplier isKnownName) {
        return speciesIsGenusName(species, isGenus) && !isKnownName.getAsBoolean();
    }

    /** The subfamily of an AntCat genus (valid or synonym), else the one given: for the known-name lookup. */
    private static String genusSubfamily(String genusName, String given) {
        if (Utility.isBlank(genusName)) return given;
        Genus g = TaxonMgr.getGenusFromName(genusName);
        if (g == null) g = TaxonMgr.getSynonymGenusFromName(genusName);
        return g != null && !Utility.isBlank(g.getSubfamily()) ? g.getSubfamily() : given;
    }

    public static boolean speciesIsGenusName(String species, java.util.function.Predicate<String> isGenus) {
        if (species == null) return false;
        String s = species.trim().toLowerCase(Locale.ROOT);
        if (!s.matches("[a-z]{3,}")) return false;
        return isGenus.test(s);
    }

    /** A genus AntCat has (current valid, or a synonym of one): the line is an ant whatever its subfamily says. */
    static boolean isAntcatAntGenus(String genus) {
        if (genus == null || genus.isBlank()) return false;
        return TaxonMgr.getGenusFromName(genus) != null || TaxonMgr.getSynonymGenusFromName(genus) != null;
    }

    /**
     * Genus names confirmed as not ants by Brian Fisher (2026-11-05): a line that files one under Formicidae (or no
     * family) is not loaded. Lower case. (University of Utah's file gives their families correctly; they looked like ants
     * only because the upload filed every non-ant without a subfamily under "(formicidae)", fixed 2026-11-08.)
     */
    public static final java.util.Set<String> KNOWN_NON_ANT_GENERA = java.util.Set.of(
        "leptinus", "cremastocheilus", "olixon", "thaumatodryinus");

    /**
     * Non-ants are loaded only with their full classification (Brian Fisher, 2026-11-05; claude/antweb-list-design-rules.md):
     * the message key of a line's refusal, or null to load it.
     * - Family Formicidae (or none, which the upload reads as Formicidae): a subfamily that is not an ant subfamily
     *   ("Pselaphinae", "(clavigerini)"), or a genus on KNOWN_NON_ANT_GENERA, is refused. A genus AntCat does not know with
     *   no subfamily is loaded and listed for the curator ("Genus not in AntCat: check whether this is an ant").
     * - Another family (a non-ant): loaded as given, with or without a subfamily (subfamilies are not used in every
     *   group; Brian Fisher, 2026-11-05).
     * family: the family column as given (blank: Formicidae); isAntSubfamily: Subfamily.isValidAntSubfamily.
     */
    public static String nonAntRefusal(String family, String subfamily, String genus, java.util.function.Predicate<String> isAntSubfamily) {
        return nonAntRefusal(family, subfamily, genus, isAntSubfamily, g -> false);
    }

    /**
     * The same, with isAntGenus: a subfamily AntWeb does not know is still an ant line when its genus is an AntCat ant
     * genus (production 2026-11-05: Ecitoninae with Eciton, Field Museum; Heteroponerinae with Heteroponera, Marcio Pie
     * Ant Lab and UTIC; neither subfamily name is in AntWeb's taxon table). Only a subfamily unknown to AntWeb with no
     * ant genus is refused (Pselaphinae, Clavigerini, Scydmaeninae).
     */
    public static String nonAntRefusal(String family, String subfamily, String genus, java.util.function.Predicate<String> isAntSubfamily,
            java.util.function.Predicate<String> isAntGenus) {
        String fam = family == null || family.isBlank() ? "formicidae" : family.trim().toLowerCase(Locale.ROOT);
        boolean noSubfamily = isMissingSubfamily(subfamily);
        String g = genus == null ? "" : genus.trim().toLowerCase(Locale.ROOT);
        boolean hasGenus = !g.isEmpty() && !g.startsWith("(") && !Genus.isIndet(g);
        if ("formicidae".equals(fam)) {
            if (!noSubfamily) {
                String sub = subfamily.trim().toLowerCase(Locale.ROOT).replace("(", "").replace(")", "");
                if (!isAntSubfamily.test(sub) && !(hasGenus && isAntGenus.test(g))) return MessageMgr.nonAntSubfamilyUnderFormicidae;
            }
            if (hasGenus && KNOWN_NON_ANT_GENERA.contains(g)) return MessageMgr.knownNonAntGenusUnderFormicidae;
            return null;
        }
        // another family (a non-ant): loaded as given; a subfamily is not required (Brian Fisher, 2026-11-05: subfamilies
        // are not used in every group as they are in ants)
        return null;
    }

    /**
     * Whether an upload line given as an ant (family formicidae, or none) has a genus that is not an ant genus in AntCat
     * (called once the AntCat lookups found none): not a morphogenus or indet placeholder (those are AntWeb's own).
     */
    public static boolean isGenusNotInAntcat(String genusName, String family) {
        if (genusName == null || genusName.isBlank() || !org.calacademy.antweb.home.PlaceTotals.isIdentifiedToGenus(genusName)
            || Taxon.isMorphoOrIndet(genusName)) return false;
        return family == null || family.isBlank() || "formicidae".equalsIgnoreCase(family.trim());
    }

    /**
     * Whether a line's subfamily is listed under "Preferred Subfamily For Genus" (Brian Fisher, 2026-10-27): the file
     * gave a subfamily and the genus's subfamily in AntCat (antcatSubfamily) is another one. A missing subfamily
     * ("(formicidae)", "indet") is not listed: the line just takes the genus's subfamily.
     */
    public static boolean isPreferredSubfamilyReplacement(String givenSubfamily, String antcatSubfamily) {
        if (isMissingSubfamily(givenSubfamily) || antcatSubfamily == null) return false;
        return !antcatSubfamily.equalsIgnoreCase(givenSubfamily.trim());
    }

    /**
     * As above, for the genus row AntWeb found (Brian Fisher, 2026-10-30, Phil Ward's upload): only an ant genus. A
     * non-ant genus row ('(schlettereriinae)schlettererius': AntCat has no such genus; AntWeb keeps the uploaded
     * subfamily in parentheses) differs from the file's 'schlettereriinae' only by the parentheses; nothing is
     * replaced, and the line is listed under "Not ants (not in AntCat)" instead. isAnt: Taxon::isAnt.
     */
    public static boolean isPreferredSubfamilyReplacement(String givenSubfamily, String genusSubfamily, String genusName,
                                                          java.util.function.Predicate<String> isAnt) {
        return isAntGenus(genusSubfamily, genusName, isAnt) && isPreferredSubfamilyReplacement(givenSubfamily, genusSubfamily);
    }

    /**
     * Whether a subfamily + genus is an ant: the test of "Not ants (not in AntCat)" (Taxon.isAnt on the taxon name,
     * subfamily then genus: its subfamily is an AntCat subfamily, or AntWeb's "(formicidae)" placeholder). Used for the
     * report's "Preferred Subfamily For Genus", "Genus not in AntCat" and "Morpho Genera" (2026-10-30).
     */
    public static boolean isAntGenus(String subfamily, String genusName, java.util.function.Predicate<String> isAnt) {
        return isAnt.test((subfamily == null ? "" : subfamily) + (genusName == null ? "" : genusName));
    }

    /**
     * A line whose genus AntCat does not know (not a synonym, no subfamily from AntCat): whether it is still uploaded
     * (Brian Fisher, 2026-10-27, curators rely on it). Yes when the file gave no subfamily ("(formicidae)") or a
     * subfamily that is not a valid ant subfamily (a non-ant); such lines given as ants are listed under "Genus not
     * in AntCat". No (refused as "No valid Subfamily For Genus", unless the genus is a morpho or indet name) when the
     * file gave a valid ant subfamily. The old check compared with "(Formicidae)" and reached the same answer only
     * because "(formicidae)" is not a valid subfamily; this says it.
     */
    public static boolean keepsUnknownGenus(String subfamilyName, java.util.function.Predicate<String> isValidAntSubfamily) {
        return isMissingSubfamily(subfamilyName) || !isValidAntSubfamily.test(subfamilyName);
    }

    /** A family value without parentheses, lower case ("(Coleoptera)" -> "coleoptera"); "" for none. */
    static String familyKey(String family) {
        if (family == null) return "";
        String f = family.trim().toLowerCase(Locale.ROOT);
        while (f.length() > 1 && f.startsWith("(") && f.endsWith(")")) f = f.substring(1, f.length() - 1).trim();
        return f;
    }

    /**
     * The subfamily placeholder of a non-ant line without a subfamily (Brian Fisher, 2026-11-08): its family, or the
     * higher group given as family, in parentheses ("scarabaeidae" -> "(scarabaeidae)", "(coleoptera)" ->
     * "(coleoptera)"). null for an ant (family Formicidae or none): ants keep "(formicidae)" until their genus gives
     * the subfamily.
     */
    public static String nonAntSubfamilyPlaceholder(String family) {
        String f = familyKey(family);
        if (f.isEmpty() || "formicidae".equals(f)) return null;
        // A taxon name is subfamily + genus + " " + species: a space inside the placeholder would break it
        // ("Coleoptera Curculionidae" -> "(coleoptera_curculionidae)"; review of #333).
        return "(" + f.replaceAll("\\s+", "_") + ")";
    }

    /**
     * The subfamily of a line whose genus AntWeb has (review of #333, 2026-11-08): the genus row's subfamily, except
     * that a non-ant (nonAntPlaceholder not null) keeps its own subfamily when the genus row is under the ant
     * placeholder "(formicidae)", a row made before non-ants were filed under their family.
     */
    public static String subfamilyFromGenusRow(String lineSubfamily, String genusRowSubfamily, String nonAntPlaceholder) {
        if (nonAntPlaceholder != null && "(formicidae)".equalsIgnoreCase(genusRowSubfamily == null ? "" : genusRowSubfamily.trim())) {
            return lineSubfamily;
        }
        return genusRowSubfamily;
    }

    /**
     * A non-ant's species column that means "not identified to species" (Brian Fisher, 2026-11-08): the group repeated
     * in parentheses ("(curculionidae)" with genus "(curculionidae)" or family Curculionidae) or "_indet_" -> "(indet)".
     * Anything else, and every ant line, is returned unchanged.
     */
    public static String nonAntIndetSpecies(String species, String genus, String family) {
        if (species == null || nonAntSubfamilyPlaceholder(family) == null) return species;
        String sp = species.trim().toLowerCase(Locale.ROOT);
        if ("_indet_".equals(sp)) return "(indet)";
        if (sp.length() > 2 && sp.startsWith("(") && sp.endsWith(")")) {
            String inner = familyKey(sp);
            if (inner.equals(familyKey(family)) || inner.equals(familyKey(genus))) return "(indet)";
        }
        return species;
    }

    /** "(Ampulicinae)" -> "Ampulicinae"; "(formicidae)" (AntWeb's placeholder) and other values unchanged. */
    public static String stripSubfamilyParentheses(String subfamilyName) {
        if (subfamilyName == null) return null;
        String s = subfamilyName.trim();
        if (s.length() > 2 && s.startsWith("(") && s.endsWith(")") && s.indexOf('(', 1) < 0
                && !"(formicidae)".equalsIgnoreCase(s)) {
            return s.substring(1, s.length() - 1).trim();
        }
        return subfamilyName;
    }
}
