package org.calacademy.antweb.search;

import org.calacademy.antweb.*;
import org.calacademy.antweb.util.*;

import java.util.*;
import java.util.Date;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.io.Serializable;
import java.sql.*;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;

/**
 * Class GenericSearch has the methods used by all the different types of
 * search. The methods generally overridden by subclasses are
 * createInitialResults() which is where the initial query string is, and
 * sometimes getListFromRset() which turns the results of the inital query into
 * an arraylist of searchitems.
 */

public class GenericSearch implements Serializable {

    private static final Log s_log = LogFactory.getLog(GenericSearch.class);

    protected String name;
    protected String taxonName;
    protected String searchType;
    //protected String imagesOnly;
    protected String types;
    protected String project;
    protected int geolocaleId;
    protected Connection connection;
    protected ArrayList<ResultItem> results;
    protected final Pattern inQuotes = Pattern.compile("(\".*?\")");

    public ArrayList<ResultItem> getResults() throws SearchException, SQLException {

        if (results == null) {
            setResults();
        }

        //A.log("GenericSearch.getResults() list:" + results.get(0).getDateCollectedStart());
        return results;
    }

    public void setResults() throws SearchException, SQLException {
        //A.log("GenericSearch.setResults()");
        //    first do a big search getting images, types, and the validity
        //    then for the invalid ones - do another search to get the valid names
        //    put all of these in an array
        //    then filter out the ones that aren't in the project, if there is one
        // the result classes will figure out how to deal with the image only
        // searches and type only searches

        ResultSet rset = null;

        Date startDate = new Date();

        // get the initial result set
        ArrayList<ResultItem> initialResults = createInitialResults();

        Date now = new Date();
        s_log.debug("setResults() took " + (now.getTime() - startDate.getTime()) + " initialSize:" + initialResults.size());

        // for each invalid name, get the valid version
        //ArrayList validResults = getValidVersion(initialResults);

        // now filter out based on project - the reason we can't do this in the
        // initial query is that junior synonyms may not be part of a project, but
        // their valid names may be - we want these to show up, so we need two
        // steps here. In theory we could do it in one query - but I'm afraid
        // that one query would become too complicated to understand and debug (Thau).
        ArrayList<ResultItem> thisProjectResults = filterByProject(initialResults, project);

        // same kind of thing with types
        //ArrayList typeLookup = setResultTypes(imageLookup, project);

        this.results = thisProjectResults;

    }

    protected ArrayList<ResultItem> filterByProject(ArrayList<ResultItem> currentList, String project) throws SQLException {
        //A.log("GenericSearch.filterByProject() project:" + project);
        if (project == null
                || project.length() <= 0
                || project.equals(Project.WORLDANTS)
                || project.equals(Project.ALLANTWEBANTS)
                || project.equals("default")
                || currentList == null
                || currentList.size() == 0) {
            return currentList;
        }

        ArrayList<ResultItem> theList = new ArrayList<>();
        ArrayList<String> addedList = new ArrayList<>();

        Iterator<ResultItem> currIter = currentList.iterator();
        ResultItem thisItem = null;
        String theQuery = "select taxon.taxon_name from taxon, proj_taxon where taxon.taxon_name in ";
        String theIn = "";
        StringBuffer inBuffer = new StringBuffer();
        String thisName = "";

        while (currIter.hasNext()) {
            thisItem = currIter.next();
            thisName = thisItem.getName();
            thisName = AntFormatter.escapeQuotes(thisName);
            if (!addedList.contains(thisName)) {

                if (inBuffer.length() != 0) {
                    inBuffer.append(",");
                }

                inBuffer.append("'");
                inBuffer.append(thisName);
                inBuffer.append("'");
                addedList.add(thisName);
            }
        }
        theQuery += "(" + inBuffer + ") ";
        theQuery += " and proj_taxon.project_name = '" + AntFormatter.escapeQuotes(project) + "' and ";
        theQuery += " taxon.taxon_name = proj_taxon.taxon_name";

        Statement stmt = null;
        ResultSet rset = null;
        try {
            stmt = connection.createStatement();
            Date startTime = new Date();
            rset = stmt.executeQuery(theQuery);
            DBUtil.profileQuery("filterByProject", startTime, theQuery);

            ArrayList<String> resArray = new ArrayList<>();
            while (rset.next()) {
                resArray.add(rset.getString(1));
            }

            for (ResultItem resultItem : currentList) {
                thisItem = resultItem;
                if (resArray.contains(thisItem.getName())) {
                    theList.add(thisItem);
                }
            }
            return theList;
        } catch (SQLException e) {
            s_log.error("filterByProject() query:" + theQuery + " " + e);
            throw e;
        } finally {
            DBUtil.close(stmt, rset, this, "filterByProject()");
        }
    }

    // to speed this up a bit, there are two passes.
    // the first pass deals with cases where we have the specimen code
    // in this case we can execute just one query to get the types of all
    // of these
    // The second pass deals with cases where we don't have the specimen
    // code.  For these, we'll execute a prepared statement
    //
    protected ArrayList<SearchItem> setResultTypes(ArrayList<SearchItem> currentList, String project) throws SQLException {
        //A.log("GenericSearch.setResultTypes() project:" + project);

        if (currentList == null || currentList.size() == 0) {
            return currentList;
        }

        Iterator<SearchItem> currIter = currentList.iterator();
        SearchItem thisItem = null;
        String family, subfamily, genus, species, code = null;
        StringBuffer theQuery = new StringBuffer();
        ArrayList<String> where = new ArrayList<>();
        HashMap<String, String> specimens = new HashMap<>();
        String type = "";

        Date startTime = new Date();
        Date now = new Date();

        String preparedQuery =
                "select specimen.type_status from specimen";

        if (project != null
                && project.length() > 0
                && !project.equals(Project.WORLDANTS)
                && !project.equals(Project.ALLANTWEBANTS)
        ) {
            preparedQuery += ", proj_taxon ";
        }

        preparedQuery += " where " + org.calacademy.antweb.TypeStatus.designationSql("specimen") + " and " + org.calacademy.antweb.home.SpecimenDb.notRedFlagged("specimen") + " ";   // any type designation (TypeStatus A, B, C), not red-flagged

        if (project != null
                && project.length() > 0
                && !project.equals(Project.WORLDANTS)
                && !project.equals(Project.ALLANTWEBANTS)
        ) {
            preparedQuery += " and proj_taxon.project_name = '" + AntFormatter.escapeQuotes(project) + "' ";
            preparedQuery += " and proj_taxon.taxon_name = specimen.taxon_name ";
        }
        preparedQuery += " and specimen.family = ? and specimen.subfamily = ? and specimen.genus = ? and specimen.species = ?";

        PreparedStatement prepStmt = null;
        ResultSet rset = null;
        try {
            prepStmt = connection.prepareStatement(preparedQuery);

            while (currIter.hasNext()) {

                thisItem = (SearchItem) currIter.next();
                family = AntFormatter.escapeQuotes(thisItem.getFamily());
                subfamily = AntFormatter.escapeQuotes(thisItem.getSubfamily());
                genus = AntFormatter.escapeQuotes(thisItem.getGenus());
                species = AntFormatter.escapeQuotes(thisItem.getSpecies());
                code = AntFormatter.escapeQuotes(thisItem.getCode());

                // maintain a list of specimen codes for the second part
                if (code != null) {
                    specimens.put(code, "");
                } else {
                    prepStmt.setString(1, family);
                    prepStmt.setString(2, subfamily);
                    prepStmt.setString(3, genus);
                    prepStmt.setString(4, species);

                    rset = prepStmt.executeQuery();
                    while (rset.next()) {
                        type = rset.getString(1);
                        if (type.length() > 0) {
                            thisItem.setType(type);
                        }
                    }
                }
            }

        } catch (SQLException e) {
            s_log.error("setResultTypes() 1 theQuery:" + theQuery + " e:" + e);
            AntwebUtil.logStackTrace(e);
            throw e;
        } finally {
            DBUtil.close(prepStmt, rset, this, "setResultTypes() 1");
        }


        now = new Date();
        //s_log.info("doing the preps took " + (now.getTime() - startTime.getTime()));
        startTime = now;

        // now do the specimen code part
        // first get the codes and put them in the hash
        if (specimens.keySet().size() > 0) {
            theQuery.append("select code, type_status from specimen where code in ");
            StringBuffer specString = new StringBuffer();
            Set<String> specs = specimens.keySet();
            for (String spec : specs) {
                if (specString.length() > 0) {
                    specString.append(",");
                }
                specString.append("'");
                specString.append(spec);
                specString.append("'");
            }
            theQuery.append("(");
            theQuery.append(specString);
            theQuery.append(")");

            now = new Date();
            //s_log.info("preparing the specimen query took " + (now.getTime() - startTime.getTime()));
            startTime = now;

            Statement stmt = null;
            rset = null;
            try {
                stmt = connection.createStatement();
                rset = stmt.executeQuery(theQuery.toString());

                now = new Date();
                //s_log.info("executing the specimen query took " + (now.getTime() - startTime.getTime()));
                startTime = now;

                while (rset.next()) {
                    code = rset.getString(1);
                    type = rset.getString(2);
                    if (type.length() > 0) {
                        specimens.put(code, type);
                    }
                }
            } catch (SQLException e) {
                s_log.error("setResultTypes() 2 theQuery:" + theQuery + " e:" + e);
                AntwebUtil.logShortStackTrace(e);
                throw e;
            } finally {
                DBUtil.close(stmt, rset, this, "setResultTypes() 2");
            }
        }

        now = new Date();
        //s_log.info("parsing the specimen query took " + (now.getTime() - startTime.getTime()));
        startTime = now;

        // now loop through the items, setting the code as appropriate

        currIter = currentList.iterator();
        while (currIter.hasNext()) {
            thisItem = (SearchItem) currIter.next();
            code = AntFormatter.escapeQuotes(thisItem.getCode());

            if (specimens.containsKey(code)) {
                thisItem.setType((String) specimens.get(code));
            }
        }

        now = new Date();
        //s_log.info("setting the items took " + (now.getTime() - startTime.getTime()));
        startTime = now;

        return currentList;
    }

    protected ArrayList<ResultItem> createInitialResults() throws SearchException, SQLException {
        //A.log("GenericSearch.createInitialResults()");

        // Need Subspecies logic?!

        // Added family Jul 22, 2018

        String theQuery = null;
        String genus = null;
        String species = null;
        String subspecies = null;

        // if this query has more than one term assume the first is the genus and the rest is the species
        if (name.contains(" ")) {
            StringTokenizer toke = new StringTokenizer(name, " ");
            genus = toke.nextToken();
            species = toke.nextToken();
        }

        theQuery = "select sp.taxon_name, sp.family, sp.subfamily, sp.genus, sp.species, sp.subspecies, sp.type_status, sp.code "
                + " , sp.stutus "
                + " , sp.life_stage, sp.caste, sp.subcaste"
                + " , sp.medium, sp.specimennotes "
                + " , count(image.id) as imagecount "
                + " from specimen as sp "
                + " left outer join image on sp.code = image.image_of_id "
                + " where (";

        if (genus != null && species != null) {
            theQuery += getSearchString("sp.genus", "equals", genus)
                    + " and " + getSearchString("sp.species", "equals", species)
                    + ") ";
        } else {
            theQuery += getSearchString("sp.family", searchType, name)
                    + " or " + getSearchString("sp.subfamily", searchType, name)
                    + " or " + getSearchString("sp.genus", searchType, name)
                    + " or " + getSearchString("sp.species", searchType, name) + ") ";
        }
        theQuery += " group by sp.taxon_name, sp.family, sp.subfamily, sp.genus, sp.species, sp.type_status, sp.code, sp.status"
                + " , sp.life_stage, sp.caste, sp.subcaste, sp.medium, sp.specimennotes ";

        A.log("createInitialResults() query:" + theQuery);

        Statement stmt = null;
        ResultSet rset = null;
        try {
            stmt = connection.createStatement();
            rset = stmt.executeQuery(theQuery);
            return getListFromRset(GENERIC, rset, null, theQuery);
        } catch (SQLException e) {
            s_log.error("createInitialResults() query:" + theQuery + " e:" + e);
            throw e;
        } finally {
            DBUtil.close(stmt, rset, this, "createInitialResults()");
        }
    }

    protected ArrayList<ResultItem> getListFromRset(ResultSet rset, SearchItem synonymousItem, String theQuery, int numToShow) throws SQLException {
        //A.log("GenericSearch.getListFromRset(rset..)"); 
        ArrayList<ResultItem> bigList = getListFromRset(GENERIC, rset, synonymousItem, theQuery);
        ArrayList<ResultItem> smallList = new ArrayList<>();
        int loop = 0;
        int bigListSize = bigList.size();
        while (loop < numToShow && loop < bigListSize) {
            smallList.add(bigList.get(loop));
            loop++;
        }
        return smallList;
    }

    public static final int GENERIC = 0;
    public static final int RECENT_IMAGE = 1;
    public static final int ADVANCED = 2;
    public static int IMAGEPICK = 3;
    public static int BAY_AREA = 4;
    public static final int DESC_EDIT = 5;
    public static final int SEARCH = 6;

    protected ArrayList<ResultItem> getListFromRset(int searchType, ResultSet rset, SearchItem synonymousItem, String theQuery) throws SQLException {
        //A.log("GenericSearch.getListFromRset(searchType...)"); 
        ArrayList<ResultItem> theList = new ArrayList<>();
        String family = null;
        String subfamily = null;
        String genus = null;
        String species = null;
        String subspecies = null;
        String code = null;
        int imageCount = 0;
        String type = null;
        ArrayList<String> rank = null;
        String typeOriginalCombination = null;
        Iterator<String> rankIterator = null;
        //ResultItem item = null;
        String thisRank = null;
        boolean hasImages = false;
        boolean hasTypes = false;
        //int valid = 0;
        String status = null;
        String country = null;
        String adm1 = null;
        String adm2 = null;
        String localityName = null;
        String localityCode = null;
        String collectionCode = null;
        String lifeStage = null;
        String caste = null;
        String subcaste = null;
        String medium = null;
        String specimenNotes = null;
        String artist = null;
        String group = null;
        String shotType = null;
        String shotNumber = null;
        String uploadDate = null;
        int imageId = -1;

        // Added Feb 1, 2013 by markj
        String habitat = "";
        String microhabitat = "";
        String method = "";
        String dnaExtractionNotes = "";
        String determinedBy = "";
        String collectedBy = "";
        String museumCode = "";
        String dateCollectedStart = null;
        int accessGroup = 0;
        String groupName = "";
        String ownedBy = "";

        // added May 14, 2016 by Mark
        String locatedAt = "";

        String elevation = "";
        float decimalLatitude = 0;
        float decimalLongitude = 0;

        String museum = null;
        String created = null;
        String bioregion = null;

        int uploadId = 0;

        int counter = 0;
        try {
            ResultSetMetaData meta = rset.getMetaData();
            //s_log.info("getListFromRset() searchType:" + searchType + " meta.columnCount:" + meta.getColumnCount() + " query:" + theQuery);

// RecentImageSearch.java  first columns: taxon.valid, specimen.code, specimen.taxon_name, image.shot_type, image.shot_number
// AdvancedSearch.java     first columns: taxon.taxon_name, taxon.subfamily, taxon.genus, taxon.species, taxon.valid, sp.type, sp.code
// ImagePickSearch.java    first columns: taxon.taxon_name, taxon.subfamily, taxon.genus, taxon.species, favorite_images.specimen
// BayAreaSearch.java      first columns: taxon.subfamily, taxon.genus, taxon.species, taxon.taxon_name, taxon.valid, sp.county
// Search.java             first columns: taxon.taxon_name, taxon.subfamily, taxon.genus, taxon.species, sp.type, sp.code, taxon.valid

            while (rset.next()) {

                //A.log("getListFromRset() counter:" + counter);            

                counter++;

// Won't this always be. Shouldn't we test the criteria, not the query? Field list will trigger these, no?                
/*
select specimen.code, specimen.taxon_name, image.shot_type, image.shot_number, image.id, image.upload_date
  , artist.artist, ant_group.name, specimen.toc, specimen.subfamily, specimen.genus, specimen.species
  , specimen.subspecies from  ant_group, artist, group_image, image
  left join specimen on specimen.code = image.image_of_id where group_image.image_id = image.id  
    and ant_group.id=group_image.group_id  and image.upload_date is not null
    and artist.id = image.artist  
    and image.upload_date > '1745-07-31 13:31:53' 
    group by specimen.taxon_name, specimen.subfamily, specimen.genus, specimen.species, specimen.subspecies , image.shot_type, image.shot_number, image.upload_date, ant_group.name  order by image.upload_date desc, specimen.code, image.shot_type, image.shot_number
    To fix, see antweb/doc/dbDebug.txt. Must turn off sql_mode: ONLY_FULL_GROUP_BY in my.cnf.
*/

                if (theQuery.contains("taxon_name"))
                    name = rset.getString(rset.findColumn("taxon_name"));

                /* Advanced search will always have family. DescEdit and recentEdit search only has subfamily." */
                if (theQuery.contains("family"))
                    // and the instance of family is not actually a subfamily...
                    if (theQuery.indexOf("family") != theQuery.indexOf("subfamily") + 3) {
                        family = rset.getString(rset.findColumn("family"));
                        //A.log("getListFromRSet() found family:" + family);
                    } else {
                        //A.log("getListFromRSet() They are the same. Dodged a bullet on that one. fi:" + theQuery.indexOf("family") + " si:" + (theQuery.indexOf("subfamily") + 3) + " query:" + theQuery);
                    }
                if (theQuery.contains("subfamily"))
                    subfamily = rset.getString(rset.findColumn("subfamily"));
                if (theQuery.contains("genus"))
                    genus = rset.getString(rset.findColumn("genus"));
                if (theQuery.contains("species"))
                    species = rset.getString(rset.findColumn("species"));
                if (theQuery.contains("subspecies")) {
                    subspecies = rset.getString(rset.findColumn("subspecies"));
                    //A.log("getListFromRSet() subspecies:" + subspecies);
                }
                if (theQuery.contains("code")) {
                    code = rset.getString(rset.findColumn("code"));
                    if ("fmnhins0000049526".equals(code)) s_log.debug("getListFromRSet() code:" + code);
                }
                if (theQuery.contains("country"))
                    country = rset.getString(rset.findColumn("country"));
                if (theQuery.contains("adm1"))
                    adm1 = rset.getString(rset.findColumn("adm1"));
                if (theQuery.contains("adm2"))
                    adm2 = rset.getString(rset.findColumn("adm2"));
                if (theQuery.contains("localityname"))
                    localityName = rset.getString(rset.findColumn("localityname"));
                if (theQuery.contains("localitycode"))
                    localityCode = rset.getString(rset.findColumn("localitycode"));
                if (theQuery.contains("collectioncode"))
                    collectionCode = rset.getString(rset.findColumn("collectioncode"));
                if (theQuery.contains("life_stage"))
                    lifeStage = rset.getString(rset.findColumn("life_stage"));
                if (theQuery.contains("sp.caste"))
                    caste = rset.getString(rset.findColumn("caste"));
                if (theQuery.contains("subcaste"))
                    subcaste = rset.getString(rset.findColumn("subcaste"));
                if (theQuery.contains("medium"))
                    medium = rset.getString(rset.findColumn("medium"));
                if (theQuery.contains("specimennotes"))
                    specimenNotes = rset.getString(rset.findColumn("specimennotes"));
                if (theQuery.contains("artist.name"))
                    artist = rset.getString(rset.findColumn("artist.name"));
                if (theQuery.contains("group_name"))
                    group = rset.getString(rset.findColumn("group_name"));
                // (the rule of an image of the ant, CompareImages.ANT_IMAGE, names the column with a comma too: not a column read)
                if (theQuery.replace(CompareImages.ANT_IMAGE, "").contains("shot_type,"))  // comma to differentiate from a join condition inclusion
                    shotType = rset.getString(rset.findColumn("shot_type"));
                if (theQuery.contains("shot_number"))
                    shotNumber = rset.getString(rset.findColumn("shot_number"));
                //if (theQuery.contains("created")) // was upload_date, same thing.
                //    uploadDate = rset.getString(rset.findColumn("created"));
                if (theQuery.contains("upload_date")) // was upload_date, same thing.
                    uploadDate = rset.getString(rset.findColumn("upload_date"));
                if (theQuery.contains("image.id,")) {                  // comma included to exclude count(id)
                    imageId = rset.getInt(rset.findColumn("image.id")); // changed in release 8.6 from uid  Was uid. Then id.
                    //A.log("found id is it really? imageID:" + imageId + " query:" + theQuery);
                }
                if (theQuery.contains("imagecount"))
                    imageCount = rset.getInt(rset.findColumn("imagecount"));
                if (theQuery.contains("type") && !(searchType == RECENT_IMAGE))  // contains shot_type
                    type = rset.getString(rset.findColumn("type_status"));
                if (theQuery.contains("status"))
                    status = rset.getString(rset.findColumn("status"));
                if (theQuery.contains("habitat"))
                    habitat = rset.getString(rset.findColumn("habitat"));
                if (theQuery.contains("microhabitat"))
                    microhabitat = rset.getString(rset.findColumn("microhabitat"));
                if (theQuery.contains("method"))
                    method = rset.getString(rset.findColumn("method"));
                //A.log("getListFromRset() dnaExtractionNotes:" + dnaExtractionNotes);                      
                if (theQuery.contains("dnaextractionnotes"))
                    dnaExtractionNotes = rset.getString(rset.findColumn("dnaextractionnotes"));
                if (theQuery.contains("determinedby"))
                    determinedBy = rset.getString(rset.findColumn("determinedby"));
                if (theQuery.contains("collectedby"))
                    collectedBy = rset.getString(rset.findColumn("collectedby"));
                if (theQuery.contains("museum"))
                    museumCode = rset.getString(rset.findColumn("museum"));
                if (theQuery.contains("datecollectedstart"))
                    dateCollectedStart = rset.getString(rset.findColumn("datecollectedstart"));
                if (theQuery.contains("access_group"))
                    accessGroup = rset.getInt(rset.findColumn("access_group"));
                if (theQuery.contains("ant_group.name")) { // was groupname
                    groupName = rset.getString(rset.findColumn("ant_group.name"));
                }
                if (theQuery.contains("ownedby"))
                    ownedBy = rset.getString(rset.findColumn("ownedby"));

                if (theQuery.contains("locatedat"))
                    locatedAt = rset.getString(rset.findColumn("locatedat"));

                if (theQuery.contains("elevation"))
                    elevation = rset.getString(rset.findColumn("elevation"));
                if (theQuery.contains("decimal_latitude"))
                    decimalLatitude = rset.getFloat(rset.findColumn("decimal_latitude"));
                if (theQuery.contains("decimal_longitude"))
                    decimalLongitude = rset.getFloat(rset.findColumn("decimal_longitude"));

                if (theQuery.contains("created"))
                    created = rset.getString(rset.findColumn("created"));

                if (theQuery.contains("museum"))
                    museum = rset.getString(rset.findColumn("museum"));

                if (theQuery.contains("bioregion"))
                    bioregion = rset.getString(rset.findColumn("bioregion"));

                if (theQuery.contains("upload_id"))
                    uploadId = rset.getInt(rset.findColumn("upload_id"));
                //A.log("GenericSearch.getListFromRSet() uploadId:" + uploadId);

                //if (theQuery.contains("flag"))
                //    flag = rset.getString(rset.findColumn("flag"));
                //if (theQuery.contains("issue"))
                //    issue = rset.getString(rset.findColumn("issue"));

                rank = Rank.getRankList(name, subfamily, genus, species, subspecies);
                rankIterator = rank.iterator();
                while (rankIterator.hasNext()) {
                    thisRank = (String) rankIterator.next();

                    //A.log("GenericSearch().getListFromRSet() name:" + name + " adm1:" + adm1 + " adm2:" + adm2); // got it.
                    ResultItem resultItem = new ResultItem(name, code, family, subfamily, genus, species, subspecies
                            , thisRank, imageCount, type, null                      // was hasImages instead of imageCount
                            , status, country, adm1, adm2, localityName, localityCode  //valid was in place of status
                            , collectionCode
                            , lifeStage, caste, subcaste
                            , medium, specimenNotes, artist, group, shotType, shotNumber, uploadDate, imageId
                            , habitat, microhabitat, method, dnaExtractionNotes, determinedBy, collectedBy, museumCode
                            , dateCollectedStart, accessGroup, groupName, ownedBy, locatedAt
                            , elevation, decimalLatitude, decimalLongitude
                            , museum, created, bioregion, uploadId
                    );

                    //A.log("GenericSearch.getListFromRset() dateCollected:" + dateCollectedStart + " searchItem.dateCollected:" + resultItem.getDateCollectedStart());
                    //AntwebUtil.logStackTrace();
                    //A.log("getListFromRSet() code:" + code + " created:" + created + " uploadId:" + resultItem.getUploadId());
                    //A.log("getListFromRset() resultItem.dateCollected:" + resultItem.getDateCollectedStart());
                    if (theQuery.contains(" as labelcount")) resultItem.setLabelCount(rset.getInt(rset.findColumn("labelcount")));
                    if (theQuery.contains(" as redflagged")) resultItem.setRedFlagged(rset.getBoolean(rset.findColumn("redflagged")));
                    if (theQuery.contains(" as antimages")) resultItem.setAntImageCount(rset.getInt(rset.findColumn("antimages")));
                    theList.add(resultItem);
                    //A.log("GenericSearch().getListFromRSet() 1st:" + theList.get(0));
                }
            }
        } catch (SQLException e) {
            s_log.error("getListFromRset() e:" + e + " query:" + theQuery);
            AntwebUtil.logShortStackTrace(e);
            throw e;
        }

        // AntwebUtil.logStackTrace();
		/*
			at org.calacademy.antweb.search.GenericSearch.getListFromRset(GenericSearch.java:624)
			at org.calacademy.antweb.search.AdvancedSearch.createInitialResults(AdvancedSearch.java:300)
			at org.calacademy.antweb.search.AdvancedSearch.setResults(AdvancedSearch.java:332)
			at org.calacademy.antweb.search.GenericSearch.getResults(GenericSearch.java:46)
			at org.calacademy.antweb.search.AdvancedSearchAction.getSearchResults(AdvancedSearchAction.java:196)
			at org.calacademy.antweb.search.SearchAction.doAdvancedSearch(SearchAction.java:117)
			at org.calacademy.antweb.search.SearchAction.advancedSearch(SearchAction.java:100)
		*/

        return theList;
    }

    public void setConnection(Connection connection) {
        this.connection = connection;
    }

    public String getOperator(String searchType) {
        String operator = null;
        switch (searchType) {
            case "equals":
            case "equal":
                operator = "=";
                break;
            case "notEquals":
            case "notEqual":
                operator = "!=";
                break;
            case "contains":
            case "begins":
            case "ends":
                operator = "like";
                break;
            case "greaterThanOrEqual":
                operator = ">=";
                break;
            case "lessThanOrEqual":
                operator = "<=";
                break;
        }
        return operator;
    }

    private String getLeftPercent(String searchType) {
        String leftPercent = null;
        switch (searchType) {
            case "equals":
            case "equal":
            case "notEquals":
            case "notEqual":
            case "begins":
            case "greaterThanOrEqual":
            case "lessThanOrEqual":
                leftPercent = "";
                break;
            case "contains":
            case "ends":
                leftPercent = "%";
                break;
        }
        return leftPercent;
    }

    private String getRightPercent(String searchType) {
        String rightPercent = null;
        switch (searchType) {
            case "equals":
            case "equal":
            case "notEquals":
            case "notEqual":
            case "ends":
            case "greaterThanOrEqual":
            case "lessThanOrEqual":
                rightPercent = "";
                break;
            case "contains":
            case "begins":
                rightPercent = "%";
                break;
        }
        return rightPercent;
    }


    /**
     * The value escaped for a single-quoted MySQL literal: backslashes and apostrophes. A double quote stays one
     * character (AntFormatter.escapeQuotes doubled it, and inside '...' MySQL keeps both, so a value with a
     * double quote never matched; 2026-10-22).
     */
    static String singleQuoted(String value) {
        return value.replace("\\", "\\\\").replace("'", "''");
    }

    /**
     * The search clause for a locality or collection code. Codes have no spaces (UploadUtil.cleanCode), so a
     * value in one pair of double quotes with no space inside is one code, taken as it is: the locality page
     * links its specimens as localityCode="<code>", and a code may itself contain a double quote or a comma
     * (KM55""805, loc-18.9,47.5). Anything else is read as getSearchString reads it.
     */
    public String getCodeSearchString(String property, String searchType, String value) {
        String v = value == null ? "" : value.trim();
        if (v.length() >= 2 && v.startsWith("\"") && v.endsWith("\"") && !v.matches(".*\\s.*")) {
            String type = searchType == null ? "equals" : searchType;
            String operator = getOperator(type);
            if (operator == null) return " 1=1";
            return property + " " + operator + " '" + getLeftPercent(type) + singleQuoted(v.substring(1, v.length() - 1))
                + getRightPercent(type) + "'";
        }
        return getSearchString(property, searchType, value);
    }

    /** Code fields: codes have no spaces (UploadUtil.cleanCode), so a value may be a pasted list of codes. */
    static final Set<String> CODE_PROPERTIES = Set.of("sp.code", "sp.localitycode", "sp.collectioncode");

    /**
     * The search type used for a code box (CODE_PROPERTIES) with this many entries: a list of two or more codes is
     * matched exactly ("equals"), whatever was chosen except "not equals" (2026-11-17, Brian Fisher: 275 pasted codes
     * with Contains took over a minute). A list of parts of codes ("0123456 0123457") therefore finds only specimens
     * whose whole code is one of them; one entry keeps Contains. The results page says "equals" for such a list
     * (AdvancedSearchAction) and the form's help says so (search/instruct.jsp).
     */
    public static String codeSearchType(String property, String searchType, int entries) {
        if (!CODE_PROPERTIES.contains(property) || entries < 2 || isNegative(searchType)) return searchType;
        if (searchType == null || "contains".equals(searchType) || "equal".equals(searchType) || "equals".equals(searchType)) return "equals";
        return searchType;
    }

    public static boolean isNegative(String searchType) {
        return "notEquals".equals(searchType) || "notEqual".equals(searchType);
    }

    /**
     * The entries of a search box value (decided by Brian Fisher 2026-10-27). Entries are separated by commas;
     * an entry with several words is one phrase ("Santa Cruz" matches Santa Cruz, not Santa or Cruz). Double
     * quotes still mark one entry (a phrase that contains a comma). Code fields (CODE_PROPERTIES) also take a
     * list separated by spaces, tabs or line breaks (a list pasted from a spreadsheet, 2026-10-26). Spaces inside
     * a phrase are made single; empty entries are dropped.
     */
    public static List<String> searchEntries(String property, String value) {
        ArrayList<String> elements = new ArrayList<>();
        if (value == null) return elements;
        Matcher m = Pattern.compile("(\".*?\")").matcher(value);
        while (m.find()) {
            String quoted = m.group();
            elements.add(quoted.substring(1, quoted.length() - 1));
        }
        String rest = m.replaceAll(",");
        // The taxon name box also takes one name per line (a list pasted from a spreadsheet, 2026-12-09); a tab
        // inside a line (genus and species in two cells) becomes the space between the words below.
        String separators = CODE_PROPERTIES.contains(property) ? "[,\\s]+" : "sp.taxon_name".equals(property) ? "[,\\r\\n]+" : ",";
        for (String e : rest.split(separators)) elements.add(e);
        ArrayList<String> entries = new ArrayList<>();
        for (String e : elements) {
            String entry = e.trim().replaceAll("\\s+", " ");
            if (!entry.isEmpty()) entries.add(entry);
        }
        // A list of names pasted with authors ("Mystrium rogeri Forel, 1899"): the comma splits off the year, which
        // is not a name. Only in a list; one entry alone is searched as typed.
        if ("sp.taxon_name".equals(property) && entries.size() > 1) {
            entries.removeIf(entry -> entry.matches("\\(?\\d{4}[a-z]?\\)?"));
            // A name given twice (with or without its author, in any case) is one name (2026-12-21: the summary
            // counted it twice, the banner did not).
            java.util.Set<String> seen = new java.util.HashSet<>();
            entries.removeIf(entry -> !seen.add(String.join(" ", nameWords(entry)).toLowerCase()));
        }
        return entries;
    }

    /** A value for a MySQL LIKE pattern: %, _ and the backslash match only themselves. */
    public static String likeLiteral(String value) {
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    /**
     * The words of a name of a list: genus, species and, if given, subspecies. "Camponotus (Myrmosericus) hova" is
     * Camponotus hova (the subgenus is left out); "Mystrium rogeri Forel" is Mystrium rogeri (a spreadsheet's author
     * is not a subspecies: a third word counts only when it starts with a small letter; what follows it is left out).
     * The second word is the species whatever its case ("Pheidole JTL202", a morphospecies code). One word stays one.
     */
    public static String[] nameWords(String entry) {
        String[] w = entry.trim().replaceAll("\\s+", " ").replaceFirst("^(\\S+) \\([^)]*\\) ", "$1 ").split(" ");
        if (w.length <= 2) return w;
        // "Camponotus hova var. radamae": the rank word is left out. "Camponotus hova de Andrade": a particle of
        // an author's name starts with a small letter and is not a subspecies.
        if (RANK_WORDS.contains(w[2].toLowerCase()) && w.length == 3) return new String[] {w[0], w[1]};   // "... var." and no more
        int third = RANK_WORDS.contains(w[2].toLowerCase()) ? 3 : 2;
        boolean subspecies = Character.isLowerCase(w[third].charAt(0)) && !AUTHOR_PARTICLES.contains(w[third]);
        return subspecies ? new String[] {w[0], w[1], w[third]} : new String[] {w[0], w[1]};
    }

    private static final java.util.Set<String> RANK_WORDS = new java.util.HashSet<>(java.util.Arrays.asList(
        "var.", "var", "subsp.", "subsp", "ssp.", "ssp", "st.", "r.", "f.", "forma", "natio"));
    static final java.util.Set<String> AUTHOR_PARTICLES = new java.util.HashSet<>(java.util.Arrays.asList(
        "de", "da", "do", "dos", "das", "del", "della", "di", "du", "van", "von", "der", "den", "le", "la", "el", "af", "zu", "ter", "ten", "et", "and", "in"));

    /** An entry that is a name with more than the name: its author ("Mystrium rogeri Forel") or a subgenus. */
    private static boolean isNameWithMore(String entry) {
        String[] w = nameWords(entry);
        return (w.length == 2 || w.length == 3) && w.length < entry.trim().split("\\s+").length;
    }

    /**
     * Is the taxon name box's value a list of names, to be searched as names whatever the search type (the form's
     * default is "Contains")? Yes when it was pasted (it has a line break) and holds at least one name of two or
     * three words, or when an entry carries its author or a subgenus. A list typed with commas ("formica ruf,
     * formica fus") is not: with "Contains" it stays a search for parts of names. 2026-12-10.
     */
    public static boolean isNameList(String value) {
        if (value == null || value.trim().startsWith("(")) return false;
        boolean pasted = value.trim().matches("(?s).*[\\r\\n].*");
        for (String entry : searchEntries("sp.taxon_name", value)) {
            if (isNameWithMore(entry)) return true;
            if (pasted && (nameWords(entry).length == 2 || nameWords(entry).length == 3)) return true;
        }
        return false;
    }

    /**
     * The taxon name box with "equals" or "not equals" (decided 2026-10-27). A specimen's taxon_name starts with
     * its subfamily ("formicinaeformica rufa"), so before, "equals" was a suffix match and "rufa" also found
     * "pseudorufa". Now an entry matches the whole name, the name without its subfamily ("formica rufa") or the
     * last words of the name after a space ("rufa": the species or subspecies part). Not equals: none of them.
     */
    public static String getTaxonNameEqualsString(String searchType, String value) {
        boolean negative = isNegative(searchType);
        // "contains" comes here only for a list of names (isNameList): its names are matched as names, its other
        // entries (a genus alone) stay parts of a name.
        boolean contains = "contains".equals(searchType);
        StringBuilder sb = new StringBuilder();
        List<String> entries = searchEntries("sp.taxon_name", value);
        // A list of names (two or more entries, 2026-12-09: pasted from a spreadsheet): each name of two words is
        // that species only (Brian Fisher 2026-12-16: "if a subspecies was asked for it needs to be in the list";
        // from 12-09 to 12-16 a species brought its subspecies), each name of three words that subspecies only,
        // found through the taxon table as one "in" list, so a list of
        // hundreds of names stays quick. One-word entries, one name alone and "not equals" are searched as before.
        StringBuilder names = new StringBuilder();
        boolean oneWithMore = entries.size() == 1 && isNameWithMore(entries.get(0));   // one name with its author
        if (!negative && (entries.size() > 1 || oneWithMore)) {
            List<String> rest = new ArrayList<>();
            for (String entry : entries) {
                String[] w = nameWords(entry);
                if (w.length != 2 && w.length != 3) {
                    rest.add(entry);
                    continue;
                }
                names.append(names.length() == 0 ? "(" : " or (")
                     .append("t.genus = '").append(singleQuoted(w[0])).append("' and t.species = '").append(singleQuoted(w[1])).append("'");
                if (w.length == 3) names.append(" and t.subspecies = '").append(singleQuoted(w[2])).append("' and t.taxarank = 'subspecies')");
                else names.append(" and t.taxarank = 'species')");   // that species only (2026-12-16; a subspecies is found by its own name)
            }
            if (names.length() > 0) {
                sb.append("sp.taxon_name in (select t.taxon_name from taxon t where ").append(names).append(")");
                if (rest.isEmpty()) return sb.toString();
                entries = rest;
            }
        }
        for (String entry : entries) {
            String q = singleQuoted(entry);
            String one = contains ? "sp.taxon_name like '%" + singleQuoted(likeLiteral(entry)) + "%'"
                : "(sp.taxon_name = '" + q + "' or sp.taxon_name = concat(sp.subfamily, '" + q + "')"
                + " or sp.taxon_name like '% " + singleQuoted(likeLiteral(entry)) + "'"
                // one word may be a genus: all its specimens (2026-12-21: "Camponotus" in a pasted list found nothing)
                + (entry.indexOf(' ') < 0 ? " or sp.genus = '" + q + "')" : ")");
            if (sb.length() > 0) sb.append(negative ? " and " : " or ");
            sb.append(negative ? "not " + one : one);
        }
        if (names.length() > 0) return "(" + sb + ")";
        return sb.length() == 0 ? " 1 = 1 " : sb.toString();
    }

    protected String getSearchString(String property, String searchType, String value) {
        //A.log("GenericSearch.getSearchString)");
        if (searchType == null) {
            //if ("sp.ownedBy".equals(property))
            searchType = "equals";
            //s_log.warn("getSearchString() searchType:" + searchType + " for property:" + property + " value:" + value);
        }
        //A.log("getSearchString() property:" + property);

        StringBuffer sb = new StringBuffer();
        String operator;
        String leftPercent;
        String rightPercent;

        operator = getOperator(searchType);
        if (operator == null)
            return " 1=1"; // This is new to avoid malformed queries.  Fairly untested performance wise.
        leftPercent = getLeftPercent(searchType);
        rightPercent = getRightPercent(searchType);

        //A.log("getSearchString() property:" + property + " ");
        // A parenthesized list of quoted names is passed straight into an IN clause, so only accept a strictly formed one.
        if ("sp.taxon_name".equals(property) && value != null && value.matches("\\(\\s*'[^'\\\\]*'(\\s*,\\s*'[^'\\\\]*')*\\s*\\)")) {
            s_log.debug("getSearchString() value:" + value);
            return property + " in " + value;
        }
        //A.log("getSearchString() property:" + property + " value:" + value);

        List<String> elements = searchEntries(property, value);
        // A list in a code box (two or more codes, pasted from a spreadsheet) is matched exactly, as one "in" list:
        // with "contains" every code was a "like '%code%'" over the whole specimen table, and 275 pasted codes took
        // over a minute (Brian Fisher, 2026-11-17; "equals" 0.2 s). One code keeps "contains" (a part of a code).
        searchType = codeSearchType(property, searchType, elements.size());
        if (CODE_PROPERTIES.contains(property) && elements.size() > 1 && "equals".equals(searchType)) {
            StringBuilder in = new StringBuilder(property).append(" in (");
            for (int i = 0; i < elements.size(); i++) {
                in.append(i == 0 ? "'" : ", '").append(singleQuoted(elements.get(i))).append("'");
            }
            return in.append(")").toString();
        }
        // Several entries: any of them may match; for "not equals", none of them may (2026-10-27: was "or",
        // so "not equals A, B" matched every specimen).
        String join = isNegative(searchType) ? " and " : " or ";
        for (String thisElement : elements) {
            if (sb.length() > 0) sb.append(join);
            sb.append(property);
            sb.append(" ");
            sb.append(operator);
            sb.append(" '");
            sb.append(leftPercent);
            sb.append(singleQuoted(thisElement));
            sb.append(rightPercent);
            sb.append("'");
        }
        //sb.append(")");

        String returnStr = sb.toString();
        //A.log("getSearchString() 4 returnStr:" + returnStr);

        // debugging
        if ("sp.caste like '%male%'".equals(returnStr)) {
            returnStr = "sp.caste = 'male'";
            s_log.debug("getSearchString() returnStr:" + returnStr);
        }
        if ("sp.caste like '%worker%'".equals(returnStr))
            returnStr = "sp.caste = 'worker'";
        if ("sp.caste like '%queen%'".equals(returnStr))
            returnStr = "sp.caste = 'queen'";
        if ("sp.caste like '%other%'".equals(returnStr))
            returnStr = "sp.caste = 'other'";

        //A.log("GenericSearch. VERIFY returnStr:" + returnStr);
        //A.log("getSearchString() GROUPNAME property:" + property + " value:" + value); // + " id:" + group.getId());
        if (property.contains("groupName")) {
            Group group = GroupMgr.getGroup(value);
            if (group != null) {
                returnStr = "access_group = " + group.getId();
            } else {
                // No such group: no specimens (there is no groupName column; the query failed and the page was blank).
                returnStr = " 1 = 0 ";
            }
        }

        if (returnStr == null || returnStr.equals("")) {
            returnStr = " 1 = 1 ";
        }

        //A.log("getSearchString() property:" + property + " searchType:" + searchType + " value:" + value + " returnStr:" + returnStr);

        return returnStr;
    }

    protected String getDateSearchString(String property, String searchType, String value) {
        String searchStr = null;
        String operator = searchType == null ? null : getOperator(searchType);
        // Only plain date characters may reach the SQL; anything else matches nothing (as an unparseable date did before).
        // An unknown comparison matches nothing too (2026-10-28: "null" in the SQL failed the search).
        // A year alone ("2007") is not a date to the database and matched nothing (2026-12-21): the whole year for
        // "on", its first day for "on or after", its last for "on or before" (SearchHints; the page says so).
        String yearCondition = SearchHints.yearCondition(property, searchType, value);
        if (yearCondition != null) return yearCondition;
        if (operator == null || value == null || !value.matches("[0-9A-Za-z/.: -]{1,30}")) return " 1 = 0 ";
        searchStr = property + " " + operator + " " + "convert('" + AntFormatter.escapeQuotes(value) + "', DATE)";
        return searchStr;
    }

    public String getSearchType() {
        return this.searchType;
    }

    public void setSearchType(String searchType) {
        this.searchType = searchType;
    }

    public String getName() {
        return this.name;
    }
    public void setName(String name) {
        this.name = name.trim();
    }

    public String getTaxonName() {
        return this.taxonName;
    }
    public void setTaxonName(String name) {
        this.taxonName = name;
    }

    public String getProject() {
        return this.project;
    }

    public void setProject(String project) {
        this.project = project;
    }

    public int getGeolocaleId() {
        return geolocaleId;
    }
    public void setGeolocaleId(int geolocaleId) {
        this.geolocaleId = geolocaleId;
    }    

    public String getTypes() {
        return this.types;
    }

    public void setTypes(String types) {
        this.types = types;
    }

}
