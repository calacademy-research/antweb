package org.calacademy.antweb.upload;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.*;
import java.util.Date;
import java.sql.*;

import org.calacademy.antweb.*;
import org.calacademy.antweb.Formatter;
import org.calacademy.antweb.util.*;
import org.calacademy.antweb.home.*;

import org.apache.regexp.*;

import org.apache.commons.logging.Log; 
import org.apache.commons.logging.LogFactory;

/**
 * Loads one specimen file for one group (importSpecimens): deletes the group's specimens, reads the file
 * line by line (parse: SpecimenUploadParse; checks, name resolution and save: SpecimenUploadProcess), then
 * writes the report sections, deletes the group's orphaned species, regenerates the allantwebants project
 * list, reloads the taxon cache and sets the group's last upload date. Called by Uploader.uploadSpecimenFile
 * (curator file, TaxonWorks, nightly TaxonWorks), inside the caller's database transaction.
 * Class chain: AntwebUpload > SpecimenUploadProcess > SpecimenUploadParse > SpecimenUpload.
 * Tables: specimen, taxon, upload_line, proj_taxon, ant_group. Docs: docs/flows/specimen-upload.md (sections 3, 8).
 * Tests: UploadSafetyTest, tests/e2e/test_specimen_upload_roundtrip.py.
 */
public class SpecimenUpload extends SpecimenUploadParse {
/* 
    Biota Data is uploaded through the curator interface.  It loads data from the "Biota Database"
    (a Windows client database that Michele Esposito uses).  The data is exported from Biota,
    and the data file uploaded.  Biota application is no longer under active development.
    
*/
    private static final Log s_log = LogFactory.getLog(SpecimenUpload.class);

    static int MAXLENGTH = 80;

    String currentDateFunction = "now()";  // for mysql 
    
    private final TreeSet illegitimateCountries = new TreeSet();
    private final TreeSet illegitimateBioregions = new TreeSet();

    SpecimenUpload(Connection connection) {
      super(connection);      
    }

    private String m_mode = "";
    
    private String getMode() {
      return m_mode;
    }
    private void setMode(String mode) {
      m_mode = mode;
    }

    SpecimenUpload(Connection connection, String mode) {
      super(connection);
      // Mode can be "full" or "incremental"
      setMode(mode);
      //setSpecimenUploadDb(new SpecimenUploadDb(getConnection()));       
    }
    
    void doPreliminaries(Group group) throws SQLException {
        // overridden by SpecimenUploadAugment
        new SpecimenUploadDb(getConnection()).dropSpecimens(group);
    }    
    
    public UploadDetails importSpecimens(UploadFile uploadFile, Curator curator, String action)
      throws SQLException, TestException, AntwebException
    {

        if (TaxonMgr.getSubfamilies().size() < 10) {
            throw new AntwebException("Taxon Mgr size discrepancy.");
        }

        getUploadDetails().setOperation(action);
        getUploadDetails().setCurator(curator);
        
        Group accessGroup = curator.getGroup();
     
	    Date startTime = new Date();

        // generate list of important columns in specimen table
        getHeaderArrayList();

        // generate map of translations from file headers to database columns for specimen table
        getColumnTranslations();

        try {

            LineNumMgr.init(uploadFile, getMessageMgr(), getConnection());

            BufferedReader in = Files.newBufferedReader(Paths.get(uploadFile.getFileLoc()), uploadFile.getCharset());

            // parse the header 
            String theLine = in.readLine();         
            setFileHeaders(theLine);   // as the curator wrote them, for the report
            theLine = theLine.toLowerCase();

            org.calacademy.antweb.util.BackgroundJobs.step("Removing the group's current specimens (the file replaces them).");
            UploadTimes times = getUploadDetails().getTimes();
            times.restart();
            doPreliminaries(accessGroup);
            times.lap("delete");
            long parseNanos = 0, saveNanos = 0, loopStart = System.nanoTime();
            org.calacademy.antweb.util.BackgroundJobs.startProgress("Reading and saving specimens", Paths.get(uploadFile.getFileLoc()));
                                
            // Get the header values
            ArrayList<String> colList = getSpecimenColumns(theLine);
            ArrayList<String> otherColumns = getOtherColumns(theLine);

            //s_log.info("importSpecimens() colList:" + colList.toString());
            theLine = in.readLine();

            int lineNum = 1; //was 2;

            Hashtable<String, Object> specimenItem = new Hashtable<>();
            Hashtable<String, Object> taxonItem = new Hashtable<>();
            
            int buildLineTotal = 0;
            int processLineTotal = 0;
            
            try {    
				boolean processedSome = false;
				
                while (theLine != null) {

                    int devCount = 0; //100;
                    if (AntwebProps.isDevMode() && devCount > 0) {
                        if (lineNum >= devCount) {
                            s_log.warn("importSpecimens() DEV MODE only processing devCount:" + devCount);
                            break;
                        }
                    }

                    LineNumMgr.setLineNum(lineNum);
                    getMessageMgr().setCurrentLine(lineNum);   // the report's rows link to this line (MessageMgr)
                    org.calacademy.antweb.util.BackgroundJobs.progress(lineNum);

                    Date startTimeLoop = new Date();    
                
                    if (theLine.trim().equals("")) {
                      //s_log.warn("importSpecimens() trim = emptyString");
                      theLine = in.readLine();
                      ++lineNum;
                      continue;
                    }                  
                  
                    if (theLine.contains("CASENT10156657")
                      || theLine.contains("JTL187227")) {
                      s_log.info("importSpecimens() lineNum:" + lineNum + " is " + theLine);
                    }

                    //Throwing a TestException will end execution upon discovery of a test condition.
                    //if (AntwebProps.isDevMode() && getSpecimenUploadDb().hasTaxon("dorylinaeaenictogiton")) {
                    if (AntwebProps.isDevMode() && false && lineNum > 3000) {
                      s_log.warn("importSpecimens() lineNum:" + lineNum);
                      throw new TestException(true);  // commit?
                    }
                                        
                    if ( true && lineNum % 10000 == 0) {  // was: AntwebProps.isDevOrStageMode()
                      if ("incremental".equals(getMode())) {
                         // getConnection().commit();  This doesn't help at all
                      }
                      //s_log.warn("importSpecimens() lineNum:" + lineNum
                      //  + " brt:" + getBadRankTaxonList() + " dbes:" + getUploadDetails().getDbErrorSet());
                        //" gsh:" + getUploadDetails().getPassGenusSubfamilyHash() + 
                        // " bsc:" + getUploadDetails().getPassWorldantsSpeciesCheckSet().size()
                    }

                    specimenItem.clear();
                    taxonItem.clear();
                    // The report lines' specimen lists: set when the code column is read (SpecimenUploadParse).
                    getMessageMgr().setCurrentCode(null);

                    // Used for the taxon's source. Something like specimen1.txt
                    String uploadFileName = uploadFile.getFileNameBase(); //uploadFile.getBackupFileName();
                    //A.log("importSpecimens could use backupFileName:" + uploadFile.getFileNameBase() + " instead of shortFileName:" + shortFileName);

					if (LineNumMgr.isGoodCarriageReturnLine(LineNumMgr.fileLine(lineNum))) {   // file numbering (header = 1)
						// Do the work to populate the specimenItem, taxonItem
						long t0 = System.nanoTime();
						int[] placeAtLineStart = getMessageMgr().placeCounts();   // a line processLine skips is not a specimen either (review of #420)
						String errorMessage = parseLine(theLine, lineNum, specimenItem, taxonItem, otherColumns, colList, uploadFileName, curator);
						parseNanos += System.nanoTime() - t0;
						if (errorMessage == null) {
						  ++buildLineTotal;
						  //if (!ok) A.log("importSpecimens() lineNum:" + lineNum + " theLine:" + theLine);

						  // This slows down the upload 20 -> 40 min. Could do on command only?
						  //A.log("importSpeciens() backupFile:" + uploadFile.getBackupFileName());
						  // Really? Not changing anything and wondering... what?

						  specimenItem.put("backupFileName", uploadFile.getBackupFileName());

						  long t1 = System.nanoTime();
						  boolean retVal = processLine(specimenItem, taxonItem, lineNum, uploadFileName, accessGroup);
						  saveNanos += System.nanoTime() - t1;
						  if (retVal) {
							++processLineTotal;
							processedSome = true;
						  } else { 
							getMessageMgr().uncountRefusedPlaces(placeAtLineStart);
							//A.log("processLine retVal:" + retVal + " lineNum:" + lineNum);
						  }
						} else {
						  //A.log("buildLine errorMessage:" + errorMessage + " lineNum:" + lineNum + " theLine:" + theLine);
						}
					} else {		
					  //A.log("CARRIAGERETURN lineNum:" + lineNum + " displayLineNum:" + LineNumMgr.getDisplayLineNum(lineNum) + " line:" + theLine);
					}			  

					theLine = in.readLine();
					++lineNum;   
					if (lineNum % 5000 == 0) s_log.debug("importSpecimens() lineNum:" + lineNum + " buildLineTotal:" + buildLineTotal + " processLineTotal:" + processLineTotal);
				
					//Profiler.profile("importSpecimenLoop", startTimeLoop);                     
		
  	  	        } // end while.
                // the loop: checking each line (parseLine), saving it (processLine), the rest (reading the file, progress)
                times.add("read the file", (System.nanoTime() - loopStart - parseNanos - saveNanos) / 1000000);
                times.add("check", parseNanos / 1000000);
                times.add("save", saveNanos / 1000000);
                times.restart();
                getMessageMgr().setCurrentCode(null);
                getMessageMgr().setCurrentLine(0);

				//A.log("importSpecimens() final lineNum:" + lineNum + " okTotal:" + okTotal); 
 
				// How to ascertain which museum to update?
				//(new MuseumDb.updateMuseum(museum, getConnection());
				org.calacademy.antweb.util.BackgroundJobs.step("All lines read. Checking names and updating species lists.");
				getUploadDetails().setBuildLineTotal(buildLineTotal);
				getUploadDetails().setProcessLineTotal(processLineTotal);

                // the lines after the header (lineNum is one past the last line read; it counted the header until
                // 2026-10-27, B62)
                getUploadDetails().setRecordCount(lineNum - 1);

                if (!processedSome) throw new AntwebException("No records processed");

                compileMessages(accessGroup);
                // getPassWorldantsSpeciesCheck added above
                // dbErrorSet added in AntwebUpload.saveSpecimen()

                String source = "specimen" + accessGroup.getId();
                boolean governed = true;
                if (AntwebProps.isDevMode()) governed = false;
                String message = new OrphansDb(getConnection()).deleteOrphanedSpeciesFromSource(source, governed); // Only if less than allowable size: governed.
                s_log.debug("deleteOrphanedSpeciesFromSource() returns:" + message);

                // This was below within the isDevMode test.
                if (message != null) {
                    getUploadDetails().setMessage(message);
                }
/*
                if (!AntwebProps.isDevMode()) {

                } else {
                    s_log.warn("importSpecimens() DEV MODE SKIPPING");
                }
*/
                times.lap("report lines and orphan names");

                // Distribution outliers answered "wrong" (Brian Fisher, 2026-12-17): the group's specimens were inserted
                // anew without their red flag, so set it again (OutlierReviewDb.reapplyWrong). Never stops the upload.
                try {
                    int again = new OutlierReviewDb(getConnection()).reapplyWrong(accessGroup.getId());
                    if (again > 0) s_log.warn("importSpecimens() Distribution outliers: " + again + " specimens red-flagged again from answers");
                } catch (SQLException | RuntimeException e) {
                    s_log.warn("importSpecimens() reapplyWrong e:" + e);
                }
                // For debugging purposes. See log file.
                ProfileCounter.report();
                ProfileCounter.reset();

            } catch (AntwebException e) {
              // No line saved, or a line stopped the upload: the group's specimens were already removed above, so the
              // upload must not be committed. The forward page makes the caller roll back (SpecimenUploadJob,
              // TaxonWorksNightly), as the report heading "Rollback occurred (not uploaded)" says. Nothing else runs
              // on the doomed transaction (the caches would be loaded from it).
              s_log.warn("importSpecimens() e:" + e);
              getUploadDetails().getMessageMgr().addToMessages(MessageMgr.noRecordsProcessed, Html.esc(e.getMessage()));
              getUploadDetails().setMessage(rolledBackMessage(e.getMessage()));
              getUploadDetails().setForwardPage("message");
              in.close();
              Profiler.profile("importSpecimens", startTime);
              return getUploadDetails();
            } catch (TestException e) {
              s_log.warn("TestException thrown");
              try {
                if (e.isCommit()) {
                  getConnection().commit();
                } else {
                  getConnection().rollback();
                }
              } catch (SQLException e2) {
                s_log.error("importSpecimens() rollback e:" + e2);
              }
            }

            s_log.info("importSpecimens() final lineNum:" + lineNum);
                
            in.close();
            // finally, you have to get rid of stuff in the Taxon table which is marked
            // as valid, but is not in any authority file, nor is in specimen.  This happens if
            // something is in specimen, and then removed

            s_log.info("importSpecimens() regenerateAllAntwebProject");
            // Date startTimex = new Date();

            if (AntwebProps.isDevMode()) { s_log.debug("DEV SKIPPING regenerateAllAntweb"); } else
            new ProjTaxonDb(getConnection()).regenerateAllAntweb();
            //Profiler.profile("regenerateAllAntweb", startTimex);
            getUploadDetails().getTimes().lap("AntWeb list");

            TaxonMgr.populate(getConnection(), true, false);
            getUploadDetails().getTimes().lap("name cache");

            //getSpecimenUploadDb().deleteTaxonOrphans();
            //(new OrphansDb(getConnection())).deleteOrphanViloma();

            // s_log.info("importSpecimens() done removing orphans");
            new SpecimenUploadDb(getConnection()).updateSpecimenUploadDate(accessGroup);
                
        } catch (IOException e) {
            s_log.error("importSpecimens()  (File input error?)  e:" + e);
            AntwebUtil.errorStackTrace(e);
            // The group's specimens may already have been removed (doPreliminaries): never commit a file read only
            // in part. The forward page makes the caller roll back (SpecimenUploadJob, TaxonWorksNightly).
            readFailed(getUploadDetails(), e);
        }

        Profiler.profile("importSpecimens", startTime);

        return getUploadDetails();
    }

    /**
     * A read error (for example a byte that is not UTF-8 in the middle of the file): the upload is rolled back, as
     * when no line was saved, and the report says why.
     */
    public static void readFailed(UploadDetails details, IOException e) {
        String reason = "the file could not be read to the end: " + (e == null ? "read error" : e.getClass().getSimpleName());
        details.getMessageMgr().addToMessages(MessageMgr.noRecordsProcessed, Html.esc(reason));
        details.setMessage(rolledBackMessage(reason));
        details.setForwardPage("message");
    }

    /** The message of an upload that is rolled back because no line was saved or a line stopped it. */
    public static String rolledBackMessage(String reason) {
        return "The upload was stopped and nothing was changed (" + Html.esc(reason == null ? "no reason given" : reason)
            + "). The group's specimens are as they were before the upload.";
    }

    private ArrayList<String> getArrayListEmptiesToo(String header) {
        /*
         * Replacement for:  // ArrayList<String> headers = new ArrayList<String>(Arrays.asList(header.split("\t")));
         *
         * The above would return one to few items which would monkeywrench the works.
         */
        ArrayList<String> headers = new ArrayList<>();
        int i = 0;
        int j;
        String head;
        while (header.indexOf("\t", i) > 0) {
            j = header.indexOf("\t", i);
            head = header.substring(i, j);
            //A.log("getArrayListEmptiesToo() head:" + head + " i:" + i + " j:" + j);
            i = j + 1;
            if ("".equals(head)) {
                head = " ";
                //s_log.warn("getArrayListEmptiesToo() head!:" + head);
            }
            headers.add(head);
        }

        head = header.substring(i);
        if ("".equals(head)) {
            head = " ";
        }
        //s_log.warn("getArrayListEmptiesToo() head:" + head + " i:" + i);
        headers.add(head);

        //s_log.warn("getArrayListEmptiesToo() size:" + headers.size() + " header:" + headers);
        return headers;
    }

    private ArrayList<String> getSpecimenColumns(String header) {
        
        // Somewhat goofy way to match biota field names to  
        // the database schema.  There's a better way to do this, but I don't have time now!
        Hashtable<String, String> columnTranslations = getColumnTranslations();
        
        String[] headers = header.split("\t", -1);  // -1 doesn't remove empty elements
        //A.log("getSpecimenColumns() header:" + header + " headers:" + headers);
        
        ArrayList<String> colList = new ArrayList<>();
                
        for (String theHead : headers) {
            theHead = theHead.trim();

            if (getHeaderArrayList().contains(theHead)) {
                if (columnTranslations.containsKey(theHead)) {
                    theHead = columnTranslations.get(theHead);
                }
                colList.add(theHead);
            } else {
                //s_log.warn("getSpecimenColumns() !!!!!! theHead not found:" + theHead);
                colList.add(null);
            }
        }

        //A.log("getSpecimenColumns() size:" + colList.size() + " colList:" + colList);
        //A.log("getSpecimenColumns(" + header + ") done");
        return colList;
    }
    
    private ArrayList<String> getOtherColumns(String header) {

        String[] headers = header.split("\t", -1);  // -1 doesn't remove empty list elements
        ArrayList<String> otherColumns = new ArrayList<>();
        
        //s_log.info("getOtherColumns(" + header + ")");
        
        RE multipleSpaces;
        RE badXML;
        RE tab;
        RE multipleQuotes;
        
        try {
            tab = new RE("\t");
            multipleSpaces = new RE(" +");
            multipleQuotes = new RE("\"{3}");
            badXML = new RE("['\"&/<>]");
            
            for (String theHead : headers) {
                theHead = theHead.trim();

                if (getHeaderArrayList().contains(theHead)) {
                    otherColumns.add(null);
                } else {
                    theHead = multipleSpaces.subst(theHead, "");
                    theHead = badXML.subst(theHead, "");

                    // s_log.warn("getOtherColumns() !!!!!! theHead not found:" + theHead);

                    otherColumns.add(theHead);
                }
            }    
        } catch (RESyntaxException e) {
            s_log.error("getOtherColumns(" + header + ") e:" + e);
        }
        //A.log("getOtherColumns() colList:" + otherColumns);
        return otherColumns;
    }

    private void compileMessages(Group group) throws SQLException {

        if (getBadRankTaxonList().size() > 0) {
            String badRankErrors = "";
            for (String badRank : getBadRankTaxonList()) {
              getMessageMgr().addToMessages(MessageMgr.badRankList, Html.esc(badRank));              
                //badRankErrors += "<br>&nbsp;&nbsp;&nbsp;" + error;
            }
            s_log.warn("compileMessages() UNREPORTED ? badRankTaxonList:" + badRankErrors);
            //String message = " <b>Parsing Errors (bad rank - <font color=red>skipped</font>)</b>" + badRankErrors;
            //getMessageMgr().getMessages().add(message);
            
        } else {
          //A.log("compileMessages() badRankTaxonList Check passed");
        }

        elevationReport();

        // Warn if Multiple Bioregions for non-introduced taxa.                                                     
        // New Query to be added to specimen upload report. Get the total and if > 0 display link to proper access_group.
        ArrayList<ArrayList<String>> multiBioregionList = new SpecimenDb(getConnection()).getMultiBioregionTaxaList(group.getId());
        if (multiBioregionList.size() > 1) { // The first record would be the header.
          // Create the link to the multiBioregionTaxa
            // One report line per taxon, with its bioregions (2026-10-30: was one line, a bare "list" link; the
            // section links that list, MessageMgr.reportSections).
            // At most 200 taxa in the report (review of #306: a CAS nightly can have thousands); the section links the full list.
            for (int i = 1; i < multiBioregionList.size() && i <= 200; i++) {
                ArrayList<String> row = multiBioregionList.get(i);
                getMessageMgr().addToMessages(MessageMgr.multipleBioregionsForNonIntroducedTaxa,
                    MessageMgr.multiBioregionLine(Taxon.makeDescriptionLink(row.get(0)), row.get(1)));
            }
        } 
        
        groupMorphoGenera(group);        
    }

    private void groupMorphoGenera(Group group) throws SQLException {

        String query = null;
        Statement stmt = null;
        ResultSet rset = null;
        try {
            stmt = DBUtil.getStatement(getConnection(), "groupMorphoGenera()");

            query = "select distinct subfamily, genus from taxon where (taxarank = 'species' or taxarank = 'subspecies') "
              + " and (subfamily, genus) in ( select subfamily, genus from taxon where taxarank = 'genus' and status = 'morphotaxon') "
              + " and genus not like '(%' and status = 'morphotaxon' and access_group = " + group.getId();

             s_log.debug("groupMorphoGenera() query:" + query);

            java.util.Map<String, String> genusLinks = new java.util.HashMap<>();
            rset = stmt.executeQuery(query);
            while (rset.next()) {
                //String code = (String) rset.getObject("code");
                String subfamily = (String) rset.getObject("subfamily");
                String genus = (String) rset.getObject("genus");
                // Not an ant ('(schlettereriinae)schlettererius'): listed under "Not ants (not in AntCat)" only (2026-10-30).
                if (!SpecimenUploadParse.isAntGenus(subfamily, genus, Taxon::isAnt)) continue;

                String prettyName = Formatter.initCap(subfamily) + " " + Formatter.initCap(genus);
                String taxonName = subfamily + genus;
                String genusLink = Taxon.makeDescriptionLink(taxonName, prettyName);        
                //String specimenLink = Specimen.makeReportLink(code);        

                getMessageMgr().addToMessages(MessageMgr.groupMorphoGenera, genusLink); //, specimenLink);  
                genusLinks.put(subfamily + "\t" + genus, genusLink);
            }
            rset.close();

            // The specimens of each morpho genus, in one query (the report line's "N specimens" list).
            // A failure here leaves the lines without their lists; the upload goes on.
            if (!genusLinks.isEmpty()) {
                String codesQuery = "select subfamily, genus, code from specimen where access_group = " + group.getId()
                  + " and (subfamily, genus) in (" + query + ") order by code";
                try {
                    rset = stmt.executeQuery(codesQuery);
                    while (rset.next()) {
                        String genusLink = genusLinks.get(rset.getString("subfamily") + "\t" + rset.getString("genus"));
                        if (genusLink != null) getMessageMgr().addCode(MessageMgr.groupMorphoGenera, genusLink, rset.getString("code"));
                    }
                } catch (SQLException e) {
                    s_log.warn("groupMorphoGenera() specimen codes not listed. e:" + e + " query:" + codesQuery);
                }
            }
        } catch (SQLException e) {
            s_log.error("groupMorphoGenera() e:" + e + " query:" + query);
            throw e;
        } finally {
            DBUtil.close(stmt, "groupMorphoGenera()");
        }
    } 
        
    
}
