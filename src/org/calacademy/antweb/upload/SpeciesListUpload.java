package org.calacademy.antweb.upload;

import java.io.*;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.*;

import org.apache.regexp.*;

import org.apache.struts.upload.FormFile;

import java.sql.*;
import java.util.Date;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;

import org.calacademy.antweb.*;
import org.calacademy.antweb.util.*;
import org.calacademy.antweb.geolocale.*;
import org.calacademy.antweb.home.*;
import org.calacademy.antweb.curate.speciesList.*;

/**
 * SpeciesListUpload is invoked by curate.do (UploadAction) to handle "project files".  For a given project -
 * generally a bioregion, but also Bolton (fossil:extinct.xls, worldants:extant.xls), and Encyclopedia of Life) - there
 * is a text file (or it could have an xls extension).  This will be uploaded through the 
 * UploadAction interface.  It will be uploaded from the client machine to the server.
 * If for instance Arizona is selected as the project and ariazonaants.txt as the file then... 
 *
 * First the file is copied to the server's working dir:
 * {$workingdir}/[project].txt
 *   where $workingdir is on production:/antweb/workingdir and on my dev box:/Users/mark/dev/calAcademy/workingdir
 * 
 * And then it is copied to the project's data directory... {$antweb.home}/[project]/[project]_project.txt
 *   where $antweb.home is on production:/data/antweb and on my dev box: /usr/local/tomcat/webapps/antweb
 *   Either way, pointed to by /usr/local/antweb
 *
 * So we might end up with these files, for instance:
 *   /home/antweb/workingdir/arizonaants.txt
 *   /data/antweb/arizona/arizonaants_project.txt
 *
 * or on my dev box:
 *   /Users/mark/dev/calAcademy/workingdir/arizonaants.txt
 *   /usr/local/tomcat/webapps/antweb/arizona/arizonaants_project.txt
 *
 */

/*
Proper results uploading arizona: (in dev Jan 13, 2011.  Mark.

Here are the latest and greatest statistics: 230686 specimens
14079 extant valid taxa
11483 specimens imaged
5025 species imaged 

After Worldants upload:
Here are the latest and greatest statistics: 230686 specimens
14070 extant valid taxa
11483 specimens imaged
5025 species imaged 
*/
 
 /*
    SpeciesListUpload gets called from UploadAction in the case of species list files and Bolton (which
is a sort of species list (with a description field which goes into description_edit).  
ImportSpeciesList() is called in either case (with an isWorldAnts boolean property) and 
generateBiogeographicRegions() in the case of Bolton.

      importSpeciesList()
          importProjectByValidity()
            saveProjectTaxon()
              saveTaxon()
            saveDescription()
         generateBiogeographicRegions()  - and then for all project
           createBioGeoProjectFile
           importProject()
           generateAndSaveHomePage()
*/

public class SpeciesListUpload extends AntwebUpload {
    private static final Log s_log = LogFactory.getLog(SpeciesListUpload.class);

    private final SpeciesListUploadDb m_speciesListUploadDb;
    private int totalTaxonCountryPrimaryKeyViolations = 0;

    // AntCat localities of this import whose place in parentheses is not known (AntcatLocality.Filing.note), each once,
    // and the countries that get such notes (read once per import).
    private final java.util.Set<String> placesNotKnown = new java.util.TreeSet<>();
    private java.util.Set<String> ownCountryParents = null;
    // Note (review of PR #347, 2026-11-12): one number for the whole application, set at the end of each import. An AntCat
    // import started by hand while set 1's import runs would overwrite it, and set 1's compute.log line would then show
    // the other import's count. Only that line reads it; nothing is counted from it.
    private static volatile int s_lastPlacesNotKnown = 0;

    /** How many localities the last AntCat import listed under "Place in parentheses not a known island name" (the compute.log line). */
    public static int lastPlacesNotKnown() {
        return s_lastPlacesNotKnown;
    }
    private final int totalFossils = 0;
    private final int totalNotFossils = 0;
    
    public SpeciesListUpload(Connection connection) {
      super(connection, "worldants");

      m_speciesListUploadDb = new SpeciesListUploadDb(getConnection());      
    }
    
    
    /*
    Two primary access methods. Would be good if they shared more code.
    UtilDataAction (called from scheduler)
      SpeciesListUploader(connection)).worldantsFetchAndReload();	
      SpeciesListUploader.worldantsReload()
        speciesListUpload.reloadSpeciesList()
          speciesListUpload.importSpeciesList(4)
    */
    
    private UploadDetails importSpeciesList(String project, UploadFile uploadFile, int accessGroupId) throws AntwebException, SQLException, IOException {
        UploadDetails uploadDetails = null;
        String fileLoc = uploadFile.getFileLoc();
        String fileNameBase = uploadFile.getFileNameBase();
        String encoding = uploadFile.getEncoding();
        //boolean isBioRegion = uploadFile.getIsBioRegion();
        //s_log.warn("importSpeciesList() project:" + project + " fileNameBase:" + fileNameBase + " fileLoc:" + fileLoc);
        uploadDetails = importSpeciesList(project, fileLoc, fileNameBase, encoding, accessGroupId);
        return uploadDetails;
    }

    String validateMessage;
    public void setValidateMessage(String message) {
        validateMessage = message;
    }
    public String getValidateMessage() {
        return validateMessage;
    }

    private UploadDetails importSpeciesList(String project, UploadFile uploadFile, int accessGroupId, boolean singleUpload)  throws AntwebException, SQLException, IOException {
        // isBioGeoRegion = isWorldAnts on first call

        /* 
         * Anything that's in the headers list goes into the taxon table.  
         * Anything that's not, goes into the description table
         * except for country, which gets put into the taxon_country table
         * this is only really used for the world ants
         */
        UploadDetails uploadDetails = new UploadDetails("importWorldants");
        String returnStr = "failure";
        
        String fileName = uploadFile.getFileName();
        String fileLoc = uploadFile.getFileLoc();
        
        if (!uploadFile.exists()) {
            returnStr = "importSpeciesList(" + singleUpload + ") uploadFileLoc:" + fileLoc + " does not exist.";
            //s_log.error(returnStr);
            throw new AntwebException(returnStr);
          //return new UploadDetails("importWorldants", returnStr);
        }
        
        s_log.info("importSpeciesList(" + singleUpload + ") - importing " + project + " fileLoc: " + fileLoc);   //  " fileName:" + fileName + " isBioGeoRegion:" + uploadFile.getIsBioRegion()

  //LogMgr.logAntQuery(getConnection(), "projectTaxaCountByProjectRank", "Before worldants upload Proj_taxon worldants counts");
  //LogMgr.logAntBattery(getConnection(), "projectTaxonCounts", "before worldants upload Proj_taxon worldants counts");

        ArrayList<String> preStats = null;
        try {
          if (singleUpload)
            preStats = ProjTaxonDb.getProjectStatistics(project, getConnection());

            A.log("importSpeciesList() project:" + project + " singleUpload:" + singleUpload + " preStats:" + preStats);
        } catch (SQLException e) {
            s_log.error("importSpeciesList(" + singleUpload + ") unable to setPreUploadStatistics e:" + e); // XXX was regen
            throw e;
        }

		// Worldants is a special case.  Download the file and load it.
		if ("worldants".equals(project)) {
		    int origWorldantsCount = new TaxonDb(getConnection()).getWorldantsCount();
		    String message = new SpeciesListUploader(getConnection()).validateWorldantsFile(fileLoc, origWorldantsCount);
            setValidateMessage(message);
            if (!"success".equals(message)) {
                s_log.error("importSpeciesList(4) validateWorldantsFile not success. Message:" + message);
                uploadDetails.setMessage(message);
                return uploadDetails;
            }
		}

        // What AntCat calls each name by its ID, before last night's names are deleted (SpellingHistory, 2026-12-24).
        if (Project.WORLDANTS.equals(project)) recordSpellings(fileLoc, uploadFile.getEncoding());

        // The AntCat bioregion rows are removed only once the file has passed the check above (was before it).
        if (Project.WORLDANTS.equals(project)) { // always does
          new BioregionTaxonDb(getConnection()).deleteSource("antcat");
        }

        // first flag the records that will be updated.  We did delete.  Now we update the 
        // pending flag, and the delete the ones that remain pending after import, so as to 
        // not lose the valid or antcat properties from the bolton upload.
        getSpeciesListUploadDb().prepareDatabase(project);

		// Not ideal, but the uploadDetails is created here. Validate info from above is not present.
        uploadDetails = importSpeciesList(project, uploadFile, accessGroupId);
        //if (AntwebProps.isDevOrStageMode()) s_log.info("importSpeciesList(4) 1 uploadDetails:" + uploadDetails);

        if (uploadDetails == null) {
            s_log.error("uploadSpeciesList() uploadDetails is null");
        }
        uploadDetails.setPreUploadStatistics(preStats);

        // LogMgr.logAntQuery(getConnection(), "projectTaxaCountByProjectRank", "After worldants upload Proj_taxon worldants counts");
        //LogMgr.logAntBattery(getConnection(), "projectTaxonCounts", "after worldants upload Proj_taxon worldants counts");
        // getSpeciesListUploadDb().deletePendingData(); 

        // CLEAN UP METHODS.
        TaxonSetDb.updateTaxonSetTaxonNames(getConnection());

        boolean skip = AntwebProps.isDevMode();
        if (!skip) {
            new ProjTaxonDb(getConnection()).regenerateAllAntweb();
        } else {
            s_log.debug("Warning ProjTaxonDb.regenerateAllAntweb() is skipped in Dev. See SpeciesListUpload.java:169");
        }

        //A.log("uploadSpeciesList() fossils:" + totalFossils);
        //A.log("uploadSpeciesList() NOT fossils:" + totalNotFossils);

        new WorldantsUploadDb(getConnection()).deleteHomonymsWithoutTaxa();

        try {
          if (singleUpload)
            uploadDetails.setPostUploadStatistics(ProjTaxonDb.getProjectStatistics(project, getConnection()));
        } catch (SQLException e) {
            s_log.error("importSpeciesList(4) singleUpload:" + singleUpload + "  unable to setPostUploadStatistics" + e); // XXX was regen
            throw e;
        }

        if (uploadDetails.getMessage().equals("success")) {        
          getSpeciesListUploadDb().updateProjectUploadDate(project);
          s_log.info("importSpeciesList(" + singleUpload + ") - done generating home page");
        } else {
          s_log.error("importSpeciesList(" + singleUpload + ") No success at importing project:" + project + " fileLoc:" + fileLoc);
        }
        if (AntwebProps.isDevOrStageMode()) s_log.info("importSpeciesList() 2 uploadDetails:" + uploadDetails);
        return uploadDetails;
    }

    /**
     * The changes of name in this file (SpellingHistoryDb.record), only with spelling=report or apply in
     * etc/name-update.properties. A failure never stops the import: the next complete file is compared with the last
     * recorded one, so the night's changes are found then.
     */
    private void recordSpellings(String fileLoc, String encoding) {
        if (SpecimenNameUpdate.OFF.equals(SpellingHistoryDb.mode())) return;
        String line;
        java.sql.Savepoint before = null;
        try {
            SpellingHistoryDb db = new SpellingHistoryDb(getConnection());
            db.ensureSchema();
            if (!getConnection().getAutoCommit()) before = getConnection().setSavepoint();
            line = db.record(SpellingHistoryDb.readFile(fileLoc, encoding), java.time.LocalDate.now().toString());
        } catch (Exception e) {
            s_log.error("recordSpellings() e:" + e);
            line = SpellingHistoryDb.stop("the AntCat file could not be compared (" + e + ")");
            try { if (before != null) getConnection().rollback(before); } catch (SQLException e2) { s_log.error("recordSpellings() rollback e:" + e2); }
            try { new SpellingHistoryDb(getConnection()).stopAndRemember("the AntCat file could not be compared (" + e + ")"); } catch (Exception e2) { s_log.error("recordSpellings() stop not kept e:" + e2); }
        }
        LogMgr.appendLog("compute.log", "  " + line, true);
        if (SpellingHistoryDb.stopped() != null) {
            try {
                org.calacademy.antweb.util.AdminAlertMgr.add("Name reconciliation stopped: " + SpellingHistoryDb.stopped()
                    + ". No specimen was moved to a new spelling; the next complete AntCat file starts it again.", getConnection());
            } catch (Exception e) {
                s_log.warn("recordSpellings() admin alert not added: " + e);
            }
        }
    }

    /** Written to compute.log after a successful nightly AntCat import; tests/e2e/numbers_sample.py reads it. */
    public static final String BIOREGION_VALID_LOG = "bioregion lists from AntCat: valid names only (2026-10-29)";

    /** The name is in AntWeb and valid: only such names go on a country or bioregion list from AntCat. */
    private boolean isValidForPlaceList(String currentValidName) throws SQLException {
        if (currentValidName == null || currentValidName.isEmpty()) return false;
        Taxon current = TaxonMgr.getTaxon(currentValidName);
        if (current == null) current = new TaxonDb(getConnection()).getTaxon(currentValidName);
        return current != null && current.isValid();
    }

    public UploadDetails importSpeciesList(String project, String fileName, String fileNameBase
        , String encoding, int accessGroupId) throws AntwebException, IOException, SQLException {
          
        UploadDetails uploadDetails = new UploadDetails("failure");

        int lineNum = 1;

        String returnStr = null;   
        //A.log("importSpeciesList() project:" + project + " fileName:" + fileName + " fileNameBase:" + fileNameBase + " encoding:" + encoding);
        LogMgr.appendLog("worldantsLog.txt", DateUtil.getFormatDateTimeStr(new Date()) + " import:" + fileName);
               
        boolean isWorldants = Project.WORLDANTS.equals(project);

        ArrayList<String> colList = new ArrayList<>();
        ArrayList<String> descriptionList = new ArrayList<>();
        
        int i = 0;
        try {
            RE tab = new RE("\t");

            String[] components;

            BufferedReader in = Files.newBufferedReader(Paths.get(fileName), Charset.forName(encoding));

                    
            if (in == null) {
                returnStr = "importSpeciesList() BufferedReader is null for file:" + fileName;
                s_log.error(returnStr);
                throw new AntwebException(returnStr);
                //return new UploadDetails("importWorldants", returnStr);
            }
            
            // parse the header 
            String theLine = in.readLine();
            if (theLine == null) {
                returnStr = "importSpeciesList() null line.  Perhaps empty file:" + fileName + "?";
                s_log.error(returnStr);
                throw new AntwebException(returnStr);
                //return new UploadDetails("importWorldants", returnStr);
            }
            theLine = theLine.toLowerCase();

            /* To handle an added column mimic what has been done with authorDate.  The header is "author date",
               the column is "author_date".  Search on author.  Poorly designed, but all mods are in order to
               upload, are in this method.
             */

            components = tab.split(theLine);
            //String theHead;
            ArrayList<String> headers = new ArrayList<>(Arrays.asList(components));
            int headCount = 0;
            int homonymCount = 0;
            // The names that replaced a homonym (2026-12-30): gathered from the rows of status homonym, stored after the loop.
            ReplacedHomonyms.Collector replacedHomonyms = new ReplacedHomonyms.Collector();
            // The published treatment that supports a name's current status (AntCat's column "status act html", 2026-12-30): of every row, stored after the loop.
            StatusAct.Collector statusActs = new StatusAct.Collector();
            
            int countryHeader = -1;

            int referenceIdHeader = -1;
            int bioregionHeader = -1;

            int subfamilyHeader = -1;
            int genusHeader = -1;
            int speciesHeader = -1;
            int subspeciesHeader = -1;
            int authorDateHeader = -1;
            int validHeader = -1;
            int statusHeader = -1;
            int currentValidRankHeader = -1;
            int antcatIdHeader = -1;
            int fossilHeader = -1;

            for (String theHead : headers) { 
                theHead = getGoodHeader(theHead);

                if (!"subfamily".equals(theHead) && theHead.contains("subfamily")) {
                  // We should not have a header that contains subfamily but is not subfamily.
                  s_log.warn("importSpeciesList() theHead like subfamily:" + theHead);
                }

                boolean isGoodTaxonHeader = goodTaxonHeaders.contains(theHead);
                
                //A.log("importSpeciesList() header:" + theHead + " isGoodTaxonHeader:" + isGoodTaxonHeader);

                if (isGoodTaxonHeader) {
                    colList.add(theHead);
                    descriptionList.add(null);
                    switch (theHead) {
                        case "subfamily":
                            subfamilyHeader = headCount;
                            break;
                        case "genus":
                            genusHeader = headCount;
                            break;
                        case "species":
                            speciesHeader = headCount;
                            break;
                        case "subspecies":
                            subspeciesHeader = headCount;
                            break;
                        case "author_date":
                            // A.log("importSpeciesList authorDate header found");
                            authorDateHeader = headCount;

                            break;
                        case "country":
                            countryHeader = headCount;
                            break;
                        case "bioregion":
                            bioregionHeader = headCount;
                            break;
                        case "reference_id":
                            referenceIdHeader = headCount;

                            break;
                        case "status":
                            statusHeader = headCount;
                            break;
                        case "current_valid_rank":
                            currentValidRankHeader = headCount;
                            break;
                        case "antcat_id":
                            antcatIdHeader = headCount;
                            break;
                        case "fossil":
                            fossilHeader = headCount;
                            break;
                    }
                } else {
                    descriptionList.add(theHead);
                    colList.add(null);
                    A.iLog(2, "importSpeciesList(5) descriptionList.size:" + descriptionList.size() + " colList:" + colList.size(), 300);
                }
                headCount++;
            }

            if (! (
                   colList.contains("subfamily")
                && colList.contains("genus")
                && colList.contains("species")
              )) {
                s_log.error(returnStr  + " colList:" + colList);
                returnStr = "Species file required header not included for " + fileName;
                throw new AntwebException(returnStr);
                //return new UploadDetails("importWorldants", returnStr);
            }

            String element;

            TaxonHash taxonHash = new TaxonHash();
            Hashtable<String, Object> description = new Hashtable<>();

            //s_log.warn("importSpeciesListByValidity() project:" + project);

            while (theLine != null) {            
                theLine = in.readLine();
                ++lineNum;

                //if (AntwebProps.isDevMode() && lineNum < 16000) continue;

                if (AntwebProps.isDevMode() && lineNum < 3) s_log.debug("Line:" + theLine);

                if (theLine == null) continue;
                
                taxonHash.clear();      
                description.clear();

                String theLineBefore = theLine;
//                theLine = AntFormatter.escapeQuotes(theLine);
                if (false
                        && AntwebProps.isDevMode()
                        && !theLine.equals(theLineBefore)
                        && lineNum > 28 && lineNum < 31
                   ) {
                     s_log.debug("importSpeciesList() lineNum:" + lineNum + " theLine:" + theLine); // + " theLineBefore:" + theLineBefore);
                }
                
                components = tab.split(theLine);
                ArrayList<String> elements = new ArrayList<>(Arrays.asList(components));
                Iterator<String> iter = elements.iterator();

				String taxonName;
				String status = null;
				String currentValidRank = null;
				int antcatId = 0;
			
                String thisSubfamily = "";
                String thisGenus = "";
                String thisSpecies = "";
                String thisSubspecies = "";
                String thisAuthorDate = null;
                
                String thisCountry = null;
                String thisBioregion = null;
                boolean isFossil = false;

                int index = 0;

                String goodLineStatus = "true";

                RE multipleSpaces = new RE(" +");
                while (iter.hasNext() && index < headers.size()) {
                    // This loop will populate the hashtable of elements (fields).
                    element = iter.next();
                    element = multipleSpaces.subst(element.trim(), " ");                    
                    if (element == null)  s_log.error("importSpeciesList() 2 element is null");
                    //A.log("importSpeciesList() innerloop element:" + element);

                    String theElementBefore = element;
                    try {
                        element = Utility.customTrim(element, "'");
                        element = Utility.customTrim(element, "\"");
                    } catch (AntwebException e) {
                        s_log.warn("importSpeciesList() e:" + e.getMessage());
                    }
                    if (!element.equals(theElementBefore)) {
                      //getMessageMgr().addToMapMessages(MessageMgr.badQuotations, getLineIdStr(lineNum, antcatId), theElementBefore);
                      //goodLineStatus = "Bad quotation marks";
                    }
                    
                    if (colList.get(index) != null) {

                        //A.log("importSpeciesList() ");
                        String header = headers.get(index);

                        if (!(
                            header.contains("author")
                          || header.contains("country")
                          || header.contains("bioregion")
                          ) ) {
                          element = element.toLowerCase();
                        } // else A.log("Not lowercasing " + headers.get(index) + " value:" + element);
                        
                        // Here we populate vars from data for use below...
                        if (index == statusHeader) {
                            // AntCat #1617, 2026-11-14: "unjustified emendation" is filed as a synonym (Status.fromAntcat)
                            element = Status.fromAntcat(element);
                            status = element;
                        }
                        if (index == currentValidRankHeader) {
                            currentValidRank = element;
                            //A.log("currentValidRank:" + currentValidRank);
                        }
                        //A.iLog("importSpeciesList() index:" + index, 100000);  // + " currentValidRank:" + currentValidRank
                        if (index == speciesHeader) {
                          thisSpecies = element.toLowerCase();
                          if (thisSpecies != null && !"".equals(thisSpecies)) {

                            // Subspecies can either be in their own column, or concatenated with the species (backwards compatible)
                            if (thisSpecies.contains(" ")) {
                                int spaceIndex = thisSpecies.indexOf(" ");
                                String speciesStr = thisSpecies.substring(0, spaceIndex);
                                thisSubspecies = thisSpecies.substring(spaceIndex + 1);
                                element = speciesStr;
                                thisSpecies = speciesStr;
                                // This may be overridden by a subspecies column
                                //A.log("buildLineItems() col:" + Rank.SUBSPECIES + " element:" + thisSubspecies);
                                taxonHash.put(Rank.SUBSPECIES, thisSubspecies);
                                
                                //A.log("importSpeciesList() species with space - spaceIndex:" + spaceIndex + " element:" + element + " species:" + thisSpecies + " subspecies:" + thisSubspecies);
                            }
                          }
                        }
                        if (index == subspeciesHeader) {
                          thisSubspecies = element.toLowerCase();
                        }
                        if (index == authorDateHeader) {
                          // element = UploadUtil.cleanHtml(element); // This line would take the <i>...</i> out.
                          //if (element != null && element.contains("<")) A.log("importSpeciesList HTML!!! authorDate:" + thisAuthorDate + " element:" + element);
                        }


                        if (index == countryHeader) {
                          thisCountry = element;
                          //A.log("importSpeciesList() index:" + index + " thisCountry:" + thisCountry);
                        }
                        if (index == bioregionHeader) {
                          thisBioregion = element;
                        }
                        if (index == fossilHeader) {
                          isFossil = "true".equals(element);
                        }
                        //if (index == fossilHeader) A.log("importSpeciesList isFossil:" + isFossil + " element:" + element + " fossilHeader:" + fossilHeader);

                        try {
                          if (index == antcatIdHeader) antcatId = Integer.parseInt(element);
                        } catch (NumberFormatException e) {
                          s_log.warn("importSpeciesList() skipping line:" + lineNum + " column:" + index + " element:" + element + " e:" + e); 
                          //String heading = "Trouble parsing lines:";
                          String message = getLineIdStr(lineNum, antcatId); //"lineNum:" + lineNum;
                          //getMessageMgr().addToMessageStrings(heading, message);                           
                          getMessageMgr().addToMessages(MessageMgr.troubleParsingLines, message); 
                          goodLineStatus = "Number Format";

                          // readLine() above does not seem to handle blank lines.  They get skipped, count not incremented.                          
                        }

						String column = colList.get(index);
						String elementSubfamily = Taxon.getSubfamilyFromName(element);
						try {                        
							if ("current_valid_name".equals(column) && elementSubfamily != null) {
  
							  int subfamilyLength = elementSubfamily.length();
							  //A.log("importSpeciesList() elementSubfamily:" + elementSubfamily + " element:" + element + " l:" + subfamilyLength);
							  if (elementSubfamily != null) {
								if (" ".equals(element.substring(subfamilyLength, subfamilyLength + 1))) {
								  String newElement = elementSubfamily + element.substring(subfamilyLength + 1);
								  //A.log("importSpeciesList() elementSubfamily:" + elementSubfamily + " newElement:" + newElement);
								  element = newElement;
								}
							  }
							  //A.log("importSpeciesList() column:" + column + " element:" + element);
							}
						} catch (StringIndexOutOfBoundsException e) {
						  s_log.debug("importSpeciesList() column:" + column + " element:" + element + " elementSubfamily:" + elementSubfamily + " e:" + e);
						}

                        if (element != null && !"".equals(element)) {
                            String col = colList.get(index);
                            
                            //if (col.contains("country")) A.log("importSpeciesList () col:" + col + " element:" + element);
                            
                            taxonHash.put(col, element);
                        }
                    } else if (descriptionList.get(index) != null) {
                        if (!element.equals("")) {
                            description.put(descriptionList.get(index), element);
                            //A.log("importSpeciesList() key:" + descriptionList.get(index) + " element:" + element);
                        }
                    }
                    index++;
                } // end while header columns
                
                if (!"true".equals(goodLineStatus)) {
                  s_log.warn("Not inserting line:" + lineNum + " " + goodLineStatus);
                  continue;    
                }

                taxonHash.put("insert_method", "speciesListUpload");                                     
                taxonHash.put("source", project);
                taxonHash.put("access_group", accessGroupId);

                //A.log("importSpeciesList() worldants:" + isWorldants + " country:" + thisCountry + " bioregion:" + thisBioregion);
                // set the rank
                if (isWorldants) {
                    taxonHash.put("antcat", "1");                    
                    if (Rank.FAMILY.equals(currentValidRank)) {
                        taxonHash.put("taxon_name", "formicidae");
                        taxonHash.put("rank", Rank.FAMILY);                     
                        taxonHash.put("subfamily", "");   
                        new ProjTaxonDb(getConnection()).addProjectFamily(project);
                        //getSpeciesListUploadDb().specialFormicidaeHandling(project);             
                        //s_log.warn("importSpeciesListByValidity in formicidae +++++ taxonHash:" + taxonHash);                
                    } else if (Rank.SUBSPECIES.equals(currentValidRank)) {
                        // Antweb does not currently handle rank of subspecies.  So we munge it.
                        // In the future we are likely to want to not concatenate the two into one, but to store each.
                      
                        // This logic will go away.  World ants has no species for some subspecies 
                        if (thisSpecies == null || "".equals(thisSpecies)) {
                          thisSpecies = "(" + taxonHash.get("genus") + ")";
                          // A.log("insertSpeciesList() species empty for antcatId:" + antcatId + "  Using:" + thisSpecies); 
                        }                      
                        taxonHash.put("species", thisSpecies);
                        taxonHash.put("subspecies", thisSubspecies);                      

                        taxonHash.put("rank", Rank.SUBSPECIES);
                    } else {
                        if (currentValidRank != null) {
                          taxonHash.put("rank", currentValidRank);
                        } else {
                          s_log.debug("Was NPE. null currentValidRank.");
                        } 
                    }                    
                } else {  // other species lists
                    // Brian Fisher, 2026-10-28: "indet", "Indet", "indet.", "undet" as the species is "(indet)", the
                    // one form for identified only to genus (the same name the specimen upload gives).
                    Object listedSpecies = taxonHash.get(Rank.SPECIES);
                    if (listedSpecies instanceof String && UploadUtil.isIndetEpithet((String) listedSpecies)) {
                        taxonHash.put(Rank.SPECIES, UploadUtil.INDET_EPITHET);
                    }
                    // 2026-10-29, as the specimen upload (UploadUtil.indetColumns): species indet with a subspecies is
                    // "<Genus> (indet)"; "indet" as the subspecies is dropped. Listed in the report.
                    Object listedSubspecies = taxonHash.get(Rank.SUBSPECIES);
                    if (listedSubspecies instanceof String && !((String) listedSubspecies).trim().isEmpty()
                        && taxonHash.get(Rank.GENUS) instanceof String && !((String) taxonHash.get(Rank.GENUS)).isEmpty()) {
                        Object sp = taxonHash.get(Rank.SPECIES);
                        UploadUtil.IndetColumns ic = UploadUtil.indetColumns(sp instanceof String ? (String) sp : null, (String) listedSubspecies);
                        if (ic.kind != null) {
                            String genus = org.calacademy.antweb.Formatter.initCap((String) taxonHash.get(Rank.GENUS));
                            String written = genus + " " + (sp == null ? "" : sp) + " " + listedSubspecies;
                            taxonHash.put(Rank.SPECIES, ic.species);
                            taxonHash.remove(Rank.SUBSPECIES);
                            getMessageMgr().addToMessages(ic.kind, Html.esc(UploadUtil.indetColumnsLine(lineNum, null, written, ic, genus)));
                        }
                    }
                    if (taxonHash.get(Rank.GENUS) == null || taxonHash.get(Rank.GENUS).equals("")) {
                        taxonHash.put("rank", Rank.SUBFAMILY);                      
                    } else if (taxonHash.get(Rank.SPECIES) == null || taxonHash.get(Rank.SPECIES).equals("")) {
                        taxonHash.put("rank", Rank.GENUS);                      
                    } else if (taxonHash.get(Rank.SUBSPECIES) == null || taxonHash.get(Rank.SUBSPECIES).equals("")) {
                        taxonHash.put("rank", Rank.SPECIES);  
                    } else {
                        taxonHash.put("rank", Rank.SUBSPECIES);
                    }
                }

                // We wait until here to define it because the salient info could change above.                  
                taxonName = UploadUtil.makeName(taxonHash);
                //if (AntwebProps.isDevMode()) A.log("taxonName:" + taxonName);

                //A.log("importSpeciesList() taxonName:" + taxonName);
                if (taxonName == null) {
                    s_log.warn("importSpeciesList() taxonName:null lineNum:" + getLineIdStr(lineNum, antcatId));
                    getMessageMgr().addToMessages(MessageMgr.taxonNameNotFoundInAntcatUpload, getLineIdStr(lineNum, antcatId));
                } else {  
                    // For Worldants, only valid records of selected ranks will be inserted

                    taxonHash.put("taxon_name", taxonName);
                    taxonHash.put("line_num", lineNum);

                    String debugTaxonName = "xxxx";
                    // String debugTaxonName = "dorylinaecerapachys mayri brachynodus"; // "dolichoderinaecolobopsis macrocephala";
                    //String debugTaxonName = "formicinaemyrmotemnus"; //"myrmicinaetetramorium vernicosum"; // "formicinaephasmomyrmex";
                    //String debugTaxonName = taxonName; // Debug all lines...
                    // A.log("importSpeciesList() lineNum:" + lineNum + " taxonName:" + taxonName);

                    String currentValidName = taxonName;
                    
                    boolean ignoreTaxon = false;
                    if (isWorldants) {
                        // Also of a name AntWeb has no page for: a type specimen can carry it.
                        Object statusAct = description.get(StatusAct.COLUMN);
                        if (statusAct != null) statusActs.add(antcatId, statusAct.toString());

                        if (! (
                            Rank.FAMILY.equals(currentValidRank)
                         || Rank.SUBFAMILY.equals(currentValidRank)
                         // || (Rank.TRIBE.equals(currentValidRank))                        
                         || Rank.GENUS.equals(currentValidRank)
                         // || (Rank.SUBGENUS.equals(currentValidRank))                        
                         || Rank.SPECIES.equals(currentValidRank)
                         || Rank.SUBSPECIES.equals(currentValidRank)
                          ) ) {
                            if (taxonName.contains(debugTaxonName)) s_log.debug("importSpeciesList() 1 ignoreTaxon because unrecognized rank");
                            ignoreTaxon = true;
                        }

                        if (Status.HOMONYM.equals(status)) {
                            ++homonymCount;
                            //A.log("importSpeciesList() inserting homonym:" + taxonName + " homonymCount:" + homonymCount);
                            
                            Object replacedBy = description.get(ReplacedHomonyms.COLUMN);
                            if (replacedBy != null) {
                                Object authorDate = taxonHash.get("author_date");
                                Object history = description.get("taxonomichistory");
                                replacedHomonyms.add(antcatId, (String) taxonHash.get("genus"), thisSpecies, thisSubspecies,
                                    authorDate == null ? null : authorDate.toString(), replacedBy.toString(),
                                    history == null ? null : history.toString());
                            }

                            setHigherTaxonomicHierarchy(taxonHash);

                            saveHomonym(taxonHash);

                            description.put("taxon_name", taxonName);
                            if (thisAuthorDate != null) description.put("author_date", thisAuthorDate);
                            saveDescriptionHomonym(description);

                            if (taxonName.contains(debugTaxonName)) s_log.debug("importSpeciesList() ignoreTaxon because status is homyym");
                            ignoreTaxon = true;
                        }

                        // Completely exclude from import.
                        if (Status.excludeFromImport(status)) {
                            if (taxonName.contains(debugTaxonName)) s_log.debug("importSpeciesList() ignoreTaxon because excludeFromImport(" + status + ")");
                            ignoreTaxon = true;
                        }

                        // if current valid name is the same as the taxon_name, ignore.
                        if (Status.usesCurrentValidName(status) && taxonName.equals(taxonHash.get("current_valid_name"))) {
                            if (taxonName.contains(debugTaxonName)) s_log.debug("importSpeciesList() skip because taxonName:" + taxonName + " = " + taxonHash.get("current_valid_name"));
                            ignoreTaxon = true;
                        }

                          String t = (String) taxonHash.get("current_valid_name");
                          if (t != null && !t.equals("") && !t.equals(taxonName)) {

                            // Must go to database, unless we start adding inserted taxa to TaxonMgr.
                            DummyTaxon currentValidTaxon = new DummyTaxonDb(getConnection()).getDummyTaxon(t);
                            if (currentValidTaxon != null) {
								currentValidName = t;                            
                            } else {
	                            if (taxonName.contains(debugTaxonName)) s_log.debug("importSpeciesList() CurrentValidName:" + t + " not found for taxonName:" + taxonName + " of status:" + status);
                                ignoreTaxon = true;
							}
                          }

						/*
						// Are these automatically added in the post process when we generate bioregion data from geolocale data?
						if (thisBioregion != null) {
						  Bioregion bioregion = BioregionMgr.getBioregion(thisBioregion);                    
						  //if (bioregion != null) A.log("importSpeciesList()  SET SOURCE! taxonName:" + taxonName + " bioregion:" + bioregion);
			 			}
                        */
                    } else {
                        currentValidName = setStatusAndCurrentValidName(taxonName, taxonHash);
					    if (taxonName.contains(debugTaxonName)) s_log.debug("importSpeciesList() SET currentValidName:" + currentValidName + " from taxonName:" + taxonName);
                    }

                    if (Rank.FAMILY.equals(currentValidRank)) {
                        taxonHash.log("importSpeciesList() FAMILY" + " project:" + project);
                    }

                    if (taxonName.contains(debugTaxonName)) s_log.debug("importSpeciesList() taxonName:" + taxonName + " currentValidRank:" + currentValidRank + " status:" + status + " thisCountry:" + thisCountry + " ignore:" + ignoreTaxon + " currentValidName:" + currentValidName);

                    if (!ignoreTaxon) {
                        //A.log("importSpeciesList() currentValidRank:" + currentValidRank + " status:" + status);

                        int c = saveTaxonAndProjTaxon(taxonHash, project);

                        if (taxonName.contains(debugTaxonName)) s_log.debug("importSpeciesList() 8 c:" + c + " taxonName:" + taxonName + " currentValidRank:" + currentValidRank + " status:" + status + " thisCountry:" + thisCountry + " ignore:" + ignoreTaxon + " currentValidName:" + currentValidName);

                        // c is 0 when the taxon row already existed and was updated rather than inserted
                        // (e.g. a placeholder from a specimen upload that preceded AntCat). Still write
                        // taxonomichistory and the antcat geolocale_taxon rows in that case (#63).
                        if (c > 0 || (isWorldants && wasLastSaveAnUpdate())) {
                          description.put("taxon_name", taxonName); // We do NOT use currentValidName here, so as not to overwrite.
                          description.put("proj_name", project);  // This is not used.  ?
                          saveDescriptionEdit(description);

						  // Use the worldants country to populate geolocale_taxon... 
						  if (thisCountry != null && !"".equals(thisCountry) && !isFossil) {						
							// The country AntCat names is the text before the parenthesis ("Ecuador (Galapagos Is)": Ecuador),
							// resolved as it always was.
							String tempCountry = AntcatLocality.countryPart(thisCountry);
							Country country = GeolocaleMgr.getValidCountry(tempCountry);
							// 2026-11-12 (Brian Fisher, 2026-11-11: an oceanic island with its own ant fauna is its own country
							// in AntWeb and never counts toward its political parent): when the place in the parentheses is such
							// a country by the upload's rule (RecordPlace: Ecuador + Galapagos, United States + Hawaii), the name
							// is filed under it only. Until now the parentheses were dropped, so every name described from the
							// Galapagos was on Ecuador's list. Every other locality: the country before the parentheses, and
							// when that country has island countries and the place is not a name AntWeb knows, the report says so.
							if (country != null) {
							  if (ownCountryParents == null) ownCountryParents = GeolocaleMgr.getOwnCountryParents();
							  AntcatLocality.Filing filing = GeolocaleMgr.getAntcatFiling(ownCountryParents, country, thisCountry);
							  if (filing != null) {
							    country = filing.country;
							    if (filing.note != null && placesNotKnown.add(filing.note)) {
							      getMessageMgr().addToMessages(MessageMgr.antcatPlaceNotKnown, Html.esc(filing.note));
							    }
							  }
							}
                            if (taxonName.contains(debugTaxonName)) s_log.debug("importSpeciesList() 9 taxonName:" + taxonName + " status:" + status + " country:" + country);
							if (country != null) {
							  //if (taxonName.contains(debugTaxonName))
							  if (taxonName.contains(debugTaxonName)) s_log.debug("importSpeciesList() 10 taxonName:" + taxonName + " thisCountry:" + thisCountry + " country:" + country + " currentValidName:" + currentValidName);
							  //if (taxonName.contains("achycondyla") && country.getName() != null) && country.getName().contains("adagascar")) A.log("importSpeciesList() madagascar taxonName:" + taxonName + "   pachycondyla currentValidName:" + currentValidName);
                              //if (taxonName.contains("dorylinaecerapachys") || currentValidName.contains("dorylinaecerapachys")) A.log("importSpeciesList() taxonName:" + taxonName + " currentValidName:" + currentValidName + " status:" + status + " ignoreTaxon:" + ignoreTaxon);

                              Taxon current = TaxonMgr.getTaxon(currentValidName);
                              if (current == null) {
                                  current = new TaxonDb(getConnection()).getTaxon(currentValidName);

                                  if (taxonName.contains(debugTaxonName)) s_log.debug("importSpeciesList() 11 currentValidName:" + currentValidName + " not found in TaxonMgr. Found in DB:" + current);
                                  // If we load a small worldants and then try to load a big one, taxa will not be in the taxonMgr.
                                  // If this happens a lot, good to know. Hopefully fast enough. Remove the log message.
                              }
                              if (current != null) {
                                  if (current.isValid()) {
                                      new GeolocaleTaxonDb(getConnection()).setTaxonSet(country, currentValidName, Source.ANTCAT);
                                  }
                              }
							} else {
							  getMessageMgr().addToMessages(MessageMgr.countryNotFound, Html.esc(tempCountry)); 
							  //A.log("country not found:" + thisCountry + " tempCountry:" + tempCountry);
							}
						  }

                          if (taxonName.contains(debugTaxonName)) s_log.debug("importSpeciesList() 12 taxonName:" + taxonName + " bioregion:" + thisBioregion + " fossil:" + isFossil);

						  // Use the worldants bioregion to populate bioregion_taxon... 						
						  if (thisBioregion != null && !"".equals(thisBioregion) && !isFossil) {
                            Bioregion bioregion = BioregionMgr.getBioregion(thisBioregion);           
						    // Only a valid name goes on a bioregion list, as for countries above (Brian Fisher, 2026-10-29: Formica
						    // was an Afrotropical genus through six unidentifiable or unavailable names, such as Formica chufejif
						    // Forskal 1775 from Yemen, which have no current valid name and were listed under their own name).
						    if (bioregion != null && isValidForPlaceList(currentValidName)) {
						      boolean inserted = new BioregionTaxonDb(getConnection()).insertTaxon(bioregion.getName(), currentValidName, "importSpeciesList", Source.ANTCAT);
                              if (inserted) {
                                i = i + 1;
                                //if ("dorylinaedorylus erraticus".equals(currentValidName)) A.log("importSpeciesList() inserted:" + inserted + " i:" + i + " bioregion:" + bioregion + " currentValidName:" + currentValidName);
						      }
						    }
						  }

						  // IF FOSSIL, ADD TO THE FOSSIL LIST.
						  if (isFossil) {
							  ++fossilCount;
							  //A.log("importSpeciesList() fossilCount:" + fossilCount + " Add to fossil list taxonName:" + taxonName);
							  Project fossilants = ProjectMgr.getProject("fossilants"); 
							  new ProjTaxonDb(getConnection()).insert(fossilants, currentValidName, Source.ANTCAT);
						  }                   
                        } else {
							if (taxonName.contains(debugTaxonName)) s_log.debug("importSpeciesList() 13 Not inserted taxonName:" + taxonName + " c:" + c);
                        }
                        
                        if (taxonName.equals("formicidae") && !"worldants".equals(project)) {
                          s_log.warn("importSpeciesList() non-worldants insertion of formicidae.  lineNum:" + lineNum + " source:" + fileNameBase);
                        }  

                    } else {
                        //A.log("importSpeciesList() Not uploading " + taxonName + " status:" + status + " currentValidRank:" + currentValidRank);
                    }

                }                              
            } // end while loop through lines
            in.close();
            if (isWorldants) {
                // Never stops the import: the line on the page of the current name is an extra.
                try {
                    String stored = replacedHomonyms.store(getConnection());
                    s_log.warn("importSpeciesList() " + stored);
                    LogMgr.appendLog("compute.log", "  AntCat import: " + stored, true);
                } catch (Exception e) {
                    s_log.error("importSpeciesList() replaced homonyms not stored e:" + e);
                }
                try {
                    String stored = statusActs.store(getConnection(), descriptionList.contains(StatusAct.COLUMN));
                    s_log.warn("importSpeciesList() " + stored);
                    LogMgr.appendLog("compute.log", "  AntCat import: " + stored, true);
                } catch (Exception e) {
                    s_log.error("importSpeciesList() status acts not stored e:" + e);
                }
            }

            returnStr = "success";
        } catch (FileNotFoundException e) {
            returnStr = "importSpeciesList() c1 project:" + project + " e" + e;
            s_log.error(returnStr);
            throw new AntwebException(returnStr);
        } catch (RESyntaxException e) {
            returnStr = "importSpeciesList() c2 project:" + project + " fileName:" + fileName + " e" + e;
            s_log.error(returnStr);
            throw new AntwebException(returnStr);
        } catch (MissingResourceException e) {
            returnStr = "importSpeciesList() c3 project:" + project + " fileName:" + fileName + " e" + e;
            s_log.error(returnStr);
            throw new AntwebException(returnStr);
        } catch (IndexOutOfBoundsException e) {
            returnStr = "importSpeciesList() project:" + project + " e" + e;
            s_log.error(returnStr);
            throw new AntwebException(returnStr);
        }

        if (AntwebProps.isDevMode()) {
            // debugging here:
            int reportTaxonCountryPrimaryKeyViolations = SpeciesListUploadDb.reportTaxonCountryPrimaryKeyViolations();
            totalTaxonCountryPrimaryKeyViolations += reportTaxonCountryPrimaryKeyViolations;
            if (reportTaxonCountryPrimaryKeyViolations > 0) {
              s_log.info("importSpeciesList() project:" + project
                + " taxonCountryPrimaryKeyViolations:" + reportTaxonCountryPrimaryKeyViolations        
                + " totalTaxonCountryPrimaryKeyViolations:" + totalTaxonCountryPrimaryKeyViolations);
            }
        }      

        s_lastPlacesNotKnown = placesNotKnown.size();
        uploadDetails = new UploadDetails("importWorldants", returnStr);
        uploadDetails.setRecordCount(lineNum-2);
        return uploadDetails;
    }
    
    private static int fossilCount = 0;

    public UploadDetails reloadSpeciesList(String project, int accessGroupId) throws AntwebException, SQLException, IOException {
      // Called only from UploadAction. This is half of the fetch and reload process.
      // This is only ever done for Worldants anymore.

		UploadDetails uploadDetails = null;

        if (!Project.WORLDANTS.equals(project)) s_log.error("reloadSpeciesList() Investigate... not only done for worldants? project:" + project);

        String root = null;
        String query = "";
		PreparedStatement stmt = null;
		ResultSet rset = null;
        try {
            query = "select root from project where project_name = ?";
            stmt = DBUtil.getPreparedStatement(getConnection(), "SpeciesListUpload.reloadSpeciesList()", query);
            stmt.setString(1, project);
            rset = stmt.executeQuery();
            while (rset.next()) {
              root = rset.getString("root");
            }

			uploadDetails = reloadSpeciesList(root, project, accessGroupId, true);
        } catch (SQLException e) {
          s_log.error("reloadSpeciesList(" + project + ") e:" + e);
          throw e;
        } finally {
          DBUtil.close(stmt, rset, "SpeciesListUpload.reloadSpeciesList()");
        }

        return uploadDetails;
    }
        
    public UploadDetails reloadSpeciesList(String root, String project, int accessGroupId, boolean singleUpload) throws AntwebException, SQLException, IOException {
      /* Generally the file is fetched from the project directory.  In dev, they can be
         fetched from the working dir (to enable rapid update with server.
         On dev machine: cd workingdir/
         then: scp mjohnson@antweb.org:/home/mjohnson/links/workingdir/*ants.txt .
         then: run the "Reload all Project Files" option
      */
        String baseDir = AntwebProps.getDocRoot() + Project.getSpeciesListDir(); // + root + "/";
        //A.log("reloadSpeciesList(4) baseDir:" + baseDir + " root:" + root + " project:" + project);
        return reloadSpeciesList(baseDir, root, project, UploadFile.getSpeciesListTail(), accessGroupId, singleUpload);
    }

    public UploadDetails reloadSpeciesList(String baseDir, String root, String project, String tail, int accessGroupId, boolean singleUpload) throws AntwebException, SQLException, IOException {
        // Can be called directly below in dev mode, for rapid reload of all projects from workingdir
        String fileName = project + tail;

        fileName = root + "/" + fileName;  // For reloads, the root, is the projectName

        String fileLoc = baseDir + fileName;
        UploadFile uploadFile = new UploadFile(baseDir, fileName, "", null);

        uploadFile.setRoot(AntwebProps.getDocRoot()); 
        uploadFile.setIsReload(true);   

        //A.log("SpeciesListUpload.reloadSpeciesList(6) fileLoc:" + fileLoc);

		if ("worldants".equals(project)) {
		    int origWorldantsCount = new TaxonDb(getConnection()).getWorldantsCount();
		    String message = new SpeciesListUploader(getConnection()).validateWorldantsFile(fileLoc, origWorldantsCount);
		    //A.log("SpeciesListUpload.reloadSpeciesList(6) message:" + message);
            if (!"success".equals(message)) {
              return new UploadDetails(message);
            }
		}        

        if (!uploadFile.exists()) {
          s_log.warn("reloadSpeciesList(6) does NOT exist uploadFile:" + uploadFile.getFileLoc());
          return new UploadDetails("File Not Found:" + uploadFile.getFileLoc(), "worldantsReload"); 
        } else {
          // The web/workingdir always has one copy of the latest... in theory.
          String webWorkingDir = uploadFile.getRoot() + "web/workingdir/";
          String webWorkingDirCopy = webWorkingDir + project + UploadFile.getSpeciesListTail();

          //A.log("reloadSpeciesList() DOES exist uploadFile:" + uploadFile.getFileLoc() + " webWorkidngDirCopy:" + webWorkingDirCopy);
          try {
            Utility.makeDirTree(webWorkingDir);          
            //A.log("reloadSpeciesList(6) fileLoc:" + uploadFile.getFileLoc() + " workingDir:"+ webWorkingDirCopy);
            Utility.copyFile(uploadFile.getFileLoc(), webWorkingDirCopy);
          } catch (IOException e) {
            s_log.error("reloadSpeciesListFile(6) copyFile e:" + e);
            throw e;
          }    
        }
        
        UploadDetails uploadDetails = importSpeciesList(project, uploadFile, accessGroupId, singleUpload);
        uploadDetails.setOperation("worldantsReload");

        // The import's own answer ("success", or why it stopped); it was overwritten with "success" until 2026-10-27.
        if (uploadDetails.getMessage() == null) uploadDetails.setMessage("success");
        
        return uploadDetails;
    }

    private String getGoodHeader(String head) {
      String goodHead = null;
      try {
        RE multipleSpaces = new RE(" +");
        if (goodTaxonHeaders.contains(head)) goodHead = head;
        String spaceLessHead = multipleSpaces.subst(head, "");
        if (goodTaxonHeaders.contains(spaceLessHead)) goodHead = spaceLessHead;
        String underScoreHead = multipleSpaces.subst(head, "_");
        if (goodTaxonHeaders.contains(underScoreHead)) goodHead = underScoreHead;

        //A.log("getGoodHeader() head:" + head + " goodHead:" + goodHead);

        if ("taxonomic history html".equals(head) || "taxonomic history".equals(head)) goodHead = "taxonomichistory";

        if (goodHead == null) goodHead = head;
        goodHead = goodHead.trim();
      } catch (RESyntaxException e) {
        s_log.error("getGoodHeader() e:" + e);
        return head;
      }
      return goodHead;
    }

    private String getLineIdStr(int lineNum, int antcatId) {
      if (antcatId == 0) {
        return "lineNum:" + lineNum;
      } else {
        return "antcatId:" + antcatId;
      }
    } 
    
    private String makeNameUpToSpecies(Hashtable taxonHash) {

        StringBuffer sb = new StringBuffer();

        if (validNameKey("subfamily", taxonHash)) {
            sb.append((String) taxonHash.get("subfamily"));
        }

        if (validNameKey("genus", taxonHash)) {
            sb.append((String) taxonHash.get("genus"));
        }

        //        if (validNameKey("subgenus", taxonHash)) {
        //            sb.append(" (" + (String) taxonHash.get("subgenus") + ")");
        //        } else if (validNameKey("speciesgroup", taxonHash)) {
        //            sb.append(" (" + (String) taxonHash.get("speciesgroup") + ")");
        //        }

        return sb.toString();
    }

    private boolean validNameKey(String key, Hashtable taxonHash) {
        boolean valid = false;
        if (taxonHash.containsKey(key)
                && !taxonHash.get(key).equals("null")
                && !taxonHash.get(key).equals("")) {
            valid = true;
        }
        return valid;
    }    
    
    public SpeciesListUploadDb getSpeciesListUploadDb() {
      return m_speciesListUploadDb;
    }
    

    
}
