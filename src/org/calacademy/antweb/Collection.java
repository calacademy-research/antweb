package org.calacademy.antweb;

import java.sql.*;
import java.util.ArrayList;

import org.calacademy.antweb.search.*;

import org.apache.commons.logging.Log; 
import org.apache.commons.logging.LogFactory;

/**
 * One collection: the specimens that share a collection code (specimen.collectioncode), with the collecting data
 * (collected by, start and end dates, method, habitat, microhabitat, notes), its Locality, the groups that
 * uploaded the specimens, and one result row per specimen (getResults(), so CollectionAction can also store it as
 * the session's search results for the Download Data box). Filled by home/CollectionDb (collection.do,
 * bigMap.do?collection=); LocalityDb makes one per collection code of a locality (makeCollectionFromRset). Shown
 * by collection-body.jsp and locality-body.jsp. Docs: docs/flows/places.md, docs/numbers.md rows 65 and 66.
 */
public class Collection extends AdvancedSearchResults {

    private static final Log s_log = LogFactory.getLog(Collection.class);

    private String code = "";
    private String habitat = "";
    private String microhabitat= "";
    private String method = "";
    private String collectedBy = "";
    private Locality locality;
    protected String collectionNotes = "";
    private String dateCollectedStart = "";
    private String dateCollectedEnd = "";
    private final SearchResults specimenResults = new SearchResults();
    private final java.util.Set<String> redFlagged = new java.util.HashSet<>();   // the codes of its red-flagged specimens

    /** One of the collection's specimens is red-flagged (CollectionDb). */
    public void addRedFlagged(String code) { redFlagged.add(code); }

    /** How many of the collection's specimens are red-flagged. */
    public int getRedFlagged() { return redFlagged.size(); }

    /** The page lists and counts no red-flagged specimen (D-NUM-6) and says how many there are; the map of the collection
     *  (BigMapAction, which does not call this) keeps them. */
    public void leaveOutRedFlagged() {
        specimenResults.getResults().removeIf(item -> redFlagged.contains(item.getCode()));
    }

    public SearchResults getSpecimenResults() {
      return specimenResults;
    }


    private ArrayList<Group> groupList = new ArrayList<>();
    
    protected Map map;
    
    public Collection makeCollectionFromRset(ResultSet rset) throws SQLException {

        Collection collection = null;
        if (rset != null) {
            collection = new Collection();
            //ResultSetMetaData meta = rset.getMetaData();
            collection.setHabitat(rset.getString(rset.findColumn("habitat")));
            collection.setMicrohabitat(rset.getString(rset.findColumn("microhabitat")));
            collection.setMethod(rset.getString(rset.findColumn("method")));
            collection.setCollectedBy(rset.getString(rset.findColumn("collectedby")));
            collection.setCode(rset.getString(rset.findColumn("collectioncode")));
            collection.setDateCollectedStart(rset.getString("datecollectedstart"));
            // the locality page's table (2026-12-21): the last day and the number of specimens, from the same grouped query
            collection.setDateCollectedEnd(rset.getString("datecollectedend"));
            collection.setSpecimenCount(rset.getInt("specimens"));
        }
        return collection;
    }
    
    
    public static ResultItem makeResultItem(ResultSet rset) throws SQLException { //, ResultSetMetaData meta
        ResultItem result = new ResultItem();
        result.setCaste(rset.getString(rset.findColumn("caste")));
        result.setCode(rset.getString(rset.findColumn("code")));
        //A.log("makeResultItem() code:" + result.getCode());
        result.setGenus(rset.getString(rset.findColumn("genus")));
        result.setSpecies(rset.getString(rset.findColumn("species")));
        result.setLocalityName(rset.getString(rset.findColumn("localityname")));
        result.setFullName(result.getGenus() + " " + result.getSpecies());
        result.setPageParams("rank=species&genus=" + result.getGenus() + "&name=" + result.getSpecies());
        result.setType(rset.getString(rset.findColumn("type_status")));
        result.setAdm1(rset.getString(rset.findColumn("adm1")));    // No adm2?  County?
        result.setAdm2(rset.getString(rset.findColumn("adm2")));    // This was added.  12/13/2011
        result.setCountry(rset.getString(rset.findColumn("country")));
        if (rset.getInt(rset.findColumn("images")) > 0) {
            result.setHasImages(true);
        }
        // the collection page's Images column (2026-12-21): images of the ant and label images apart (ImageCounts), from
        // the numbers the query already counts; the museum code for the Owned by link
        int labelImages = rset.getInt(rset.findColumn("labelcount"));
        result.setLabelCount(labelImages);
        result.setImageCount(Math.max(0, rset.getInt(rset.findColumn("images")) - labelImages));
        result.setMuseumCode(rset.getString(rset.findColumn("museum")));
        //Mark added Feb 2013
        result.setHabitat(rset.getString(rset.findColumn("habitat")));
        result.setMicrohabitat(rset.getString(rset.findColumn("microhabitat")));
        result.setDecimalLatitude(rset.getFloat(rset.findColumn("decimal_latitude")));
        result.setDecimalLongitude(rset.getFloat(rset.findColumn("decimal_longitude")));  
        result.setElevation(rset.getString(rset.findColumn("elevation"))); 
        result.setMethod(rset.getString(rset.findColumn("method")));          
        result.setDnaExtractionNotes(rset.getString(rset.findColumn("dnaextractionnotes")));
        result.setDeterminedBy(rset.getString(rset.findColumn("determinedby")));
        result.setCollectedBy(rset.getString(rset.findColumn("collectedby")));
        result.setDateCollectedStart(rset.getString(rset.findColumn("datecollectedstart")));
        result.setAccessGroup(rset.getInt(rset.findColumn("access_group")));
        result.setGroupName(rset.getString(rset.findColumn("groupname")));                    
        result.setOwnedBy(rset.getString(rset.findColumn("ownedby")));        
        return result;
    }
    
    
    // We override both GenericSearchResults.getResultsAsTaxon() and GenericSearchResults.sortBy()
    // This method allows getResultsAsTaxon to work correctly...
    public ArrayList<ResultItem> getResults() {
        if (getSpecimenResults().getResults() == null) return new ArrayList<>();
        return getSpecimenResults().getResults();
    }

    /** The specimens of this collection code at the locality whose page lists it (LocalityDb); 0 when not counted. */
    private int specimenCount = 0;
    public int getSpecimenCount() {
        return specimenCount;
    }
    public void setSpecimenCount(int specimenCount) {
        this.specimenCount = specimenCount;
    }

    public String getCode() {
        return code;
    }
    public void setCode(String code) {
        this.code = code;
    }
    
    public String getCollectionCode() {
        return code;
    }
    public void setCollectionCode(String collectionCode) {
        this.code = collectionCode;
    }
        
    public String getHabitat() {
        return habitat;
    }
    public void setHabitat(String habitat) {
        this.habitat = habitat;
    }

    public String getMicrohabitat() {
        return microhabitat;
    }
    public void setMicrohabitat(String microhabitat) {
        this.microhabitat = microhabitat;
    }
    
    public String getCollectionNotes() {
        return collectionNotes;
    }
    public void setCollectionNotes(String collectionNotes) {
        this.collectionNotes = collectionNotes;
    }        
    
    public String getMethod() {
        return method;
    }
    
    public Locality getLocality() {
        return locality;
    }
    public void setLocality(Locality locality) {
        this.locality = locality;
    }
    public void setMethod(String method) {
        this.method = method;
    }

    public String getCollectedBy() {
        return collectedBy;
    }
    public void setCollectedBy(String collectedBy) {
        this.collectedBy = collectedBy;
    }
    
    public String getDateCollectedStart() {
        return dateCollectedStart;
    }
    public void setDateCollectedStart(String dateCollectedStart) {
        this.dateCollectedStart = dateCollectedStart;
    }
    public String getDateCollectedEnd() {
        return dateCollectedEnd;
    }
    public void setDateCollectedEnd(String dateCollectedEnd) {
        this.dateCollectedEnd = dateCollectedEnd;
    }
           
    public Map getMap() {
        return map;
    }
    public void setMap(Map map) {
        this.map = map;
    }    

    public ArrayList<Group> getGroupList() {
      return this.groupList;
    }
    public void setGroupList(ArrayList<Group> groupList) {
      this.groupList = groupList;
    }
    public void addToGroupList(Group group) {
      if (!getGroupList().contains(group)) 
      getGroupList().add(group);
    }            

   public String getInstitutionsStr() {
     String institutionsStr = "";
     ArrayList<Group> groupList = getGroupList();
     int i = 0;
     for (Group group : groupList) {
       ++i;
       if (i > 1) institutionsStr += ", ";
       institutionsStr += group.getName();
     }
     return institutionsStr;
  }        
  
  public String getAmissEmail() {
    String amissEmail = "antweb@antweb.org";  
    if (getGroupList().size() == 1) {
      amissEmail = getGroupList().get(0).getAdminEmail();
    }
    s_log.debug("getAmissEmail() size:" + getGroupList().size() + " amissEmail:" + amissEmail);
    return amissEmail;
  }

  public String toString() {
    return "Collection code:" + code;
  }

}
