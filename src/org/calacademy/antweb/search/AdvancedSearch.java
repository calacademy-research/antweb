package org.calacademy.antweb.search;

import org.calacademy.antweb.*;
import org.calacademy.antweb.util.*;
import org.calacademy.antweb.home.SpecimenDb;

import java.util.*;
import java.util.Date;
import java.io.Serializable;
import java.sql.*;

import org.apache.commons.logging.Log; 
import org.apache.commons.logging.LogFactory;
    
/** Class Advanced does the searching for the advanced_search.jsp page */
public class AdvancedSearch extends GenericSearch implements Serializable {

/*
    To effect Advanced Search, fields must be included/touched in these places...
      web/search/advancedSearch-body.jsp
      Here.  src/org/calacademy/antweb/search/AdvancedSearch.java
      src/org/calacademy/antweb/search/AdvancedSearchForm.java
        or TaxaSearchForm.java
          or SearchForm.java
      src/org/calacademy/antweb/search/AdvancedSearchAction.java
      src/org/calacademy/antweb/search/SearchParameters.java
      src/org/calacademy/antweb/search/ResultItem.java
      src/org/calacademy/antweb/search/GenericSearchResults.java

      Maybe:
        src/org/calacademy/antweb/search/GenericSearch.java
*/

    private static final Log s_log = LogFactory.getLog(AdvancedSearch.class);

    private String family;
    private String familySearchType;
    private String subfamily;
    private String subfamilySearchType;
    private String genus;
    private String genusSearchType;
    private String species;
    private String speciesSearchType;
    private String subspecies;
    private String subspeciesSearchType;
    private String locatedAt;
    private String locatedAtSearchType;

    private String country;
    private String bioregion;
    private String adm1;

    private String adm2;
    private String adm2SearchType;

    private String typeDesignation;
    private String typeOf;   // "Type of (protonym)" (2026-12-21): the type specimens of a name as first described, TypeOf
    private String typeCategory;   // "Type category" (2026-12-24): TypeStatus group A, B or C of the type status as written

    private String localityName;
    private String localityNameSearchType;
    private String localityCode;
    private String places;   // the box of place names (2026-12-11): country, island country, adm1 or adm2
    private String region;       // a region's or subregion's page (2026-12-21): the specimens of its countries
    private String subregion;
    private String listProject;  // a project's page (2026-12-21): the specimens of its species list
    private String localityCodeSearchType;
    private String collectionCode;
    private String collectionCodeSearchType;
    private String specimenCode;
    private String specimenCodeSearchType;
    private String habitat;
    private String habitatSearchType;
    private String ownedBy;
    private String ownedBySearchType;
    private String collectedBy;
    private String collectedBySearchType;
    private String museumCode;
    private String museumCodeSearchType;
    private String method;
    private String methodSearchType;
    private String microhabitat;
    private String microhabitatSearchType;
    private String lifeStage;
    private String lifeStageSearchType;
    private String caste;
    private String casteSearchType;
    private String subcaste;
    private String subcasteSearchType;    
    private String medium;
    private String mediumSearchType;
    private String specimenNotes;
    private String specimenNotesSearchType;    
	private String dnaExtractionNotes;
	private String dnaExtractionNotesSearchType;
	private String determinedBy;
	private String determinedBySearchType;
	private String dateCollectedStart;
	private String dateCollectedStartSearchType;

	// Currently these are also here. Useful for incoming parameters?
	private String dateCollected;
	private String dateCollectedSearchType;


	private String groupName;
	private String groupNameSearchType;	    
	                	
	private String elevation;
	private String elevationSearchType;
		
	private String validNames;
	private String statusSet;

	private String created;
	private String createdSearchType;
	
	private int uploadId;
	
	public static String s_query;
	    
    protected ArrayList<ResultItem> createInitialResults() throws SearchException, SQLException {

        ResultSet rset = null;
        String theQuery = null;
        try {
            String fieldList = FIELD_LIST;
            String where = buildWhere() + namesRestriction;   // the switch Names of the Species list and Map (restrictToNames)

            theQuery = "select " + fieldList
                + ", count(image.id) as imagecount"
                // the specimen's images of the ant itself, for the Imaged column of the Species list (TaxonTable)
                + ", " + CompareImages.ANT_IMAGES_OF_ROW + " as antimages"
                // red-flagged, as the paged list reads it: such a record never counts as a type (TaxonTable.countedType)
                + ", max(" + SpecimenDb.redFlagged("sp") + ") as redflagged"
                + " from specimen as sp " 
                + " left outer join image on (sp.code = image.image_of_id)"  //  and image.shot_type != \"l\"
                + " left outer join ant_group on sp.access_group = ant_group.id "
                + where;

            // One fixed order (decided 2026-10-27): a search with more matches than the limit
            // (50,000 specimens) always returns the same specimens. Before, every other search
            // reversed the order, so the same search alternated between two different sets.
            String sortString = SPECIMEN_ORDER;
            
            theQuery
                += " group by " + fieldList 
                + " order by " + sortString
                + " limit " + SearchAction.getSpecimenSearchLimit();

            s_query = theQuery;

            // Statement and result set closed (2026-10-28: they stayed open with up to 50,000 rows).
  		    try (Statement stmt = connection.createStatement()) {
              Date startTime = new Date();
		      rset = stmt.executeQuery(theQuery);
              DBUtil.profileQuery("AdvancedSearch", startTime, theQuery);
		      ArrayList<ResultItem> itemList = getListFromRset(GenericSearch.ADVANCED, rset, null, theQuery);
		      return itemList;
            } finally {
              if (rset != null) try { rset.close(); } catch (SQLException e) { s_log.debug("createInitialResults() rset close e:" + e); }
            }
        } catch (SQLException e) {
            s_log.error("createInitialResults() e:" + e + " query:" + theQuery);
            throw e;
        }
    }

    /**
     * The elevation box is one number (meters): "1,000" and "1 000" are 1000 (2026-10-28). The comma made two
     * entries, "1" and "000", so "at least 1,000 m" matched almost every specimen. Anything else is unchanged.
     */
    public static String elevationValue(String value) {
        if (value == null) return null;
        String number = value.replaceAll("[,\\s]", "");
        return number.matches("-?[0-9]{1,6}") ? number : value;
    }

    /** The columns of a specimen row of the advanced search (ResultItem, getListFromRset). */
    static final String FIELD_LIST = " sp.taxon_name, sp.family, sp.subfamily, sp.genus, sp.species, sp.subspecies, sp.status, sp.type_status, sp.code " 
                + ", sp.toc, sp.country, sp.adm1, sp.adm2, sp.localityname" 
                + ", sp.life_stage, sp.caste, sp.subcaste"
                + ", sp.medium, sp.specimennotes, sp.localitycode, sp.collectioncode, sp.created"  // Added Dec, 6, 2012 Mark
                + ", sp.habitat, sp.microhabitat, sp.collectedby, sp.museum, sp.datecollectedstart, sp.access_group " 
                + ", sp.determinedby, sp.method, sp.dnaextractionnotes, sp.ownedby, sp.locatedat"
                + ", sp.elevation, sp.decimal_longitude, sp.decimal_latitude"  //Added Feb 1, 2013.                  
                + ", ant_group.name, sp.museum"
                + ", sp.bioregion, upload_id"
               // + ", sp.flag, issue"
                    ;

    /**
     * " where ..." of the advanced search: red flag option and every criterion of the form. Throws
     * SearchException when the criteria are not enough (see sufficientCriteria). Used by the full
     * search (createInitialResults) and the paged specimen list (countPaged, getPage).
     */
    protected String buildWhere() throws SearchException {

		int sufficientCriteria = 3;   
        //  We expect to receive status and family so have 2 already by default. If family
        // is removed, or a special status is selected, we might lower the sufficientCriteria.        	

            String theQuery = " where " + redFlagCriteria();

/* 
  if you want synoynms, which doesn't seem to make sense here
theQuery += " from taxon left outer join specimen as sp on taxon.taxon_name = sp.taxon_name left outer " +
                     " join image on sp.code = image.image_of_id  ";    

*/    
            ArrayList<String> where = new ArrayList<>();

            //where.add(" taxon.family = \"formicidae\"");
            //where.add(" 1=1 ");

            // Name is taxonName. duh.
            if (name != null && name.length() > 0) {
                // "equals": the whole name or its last part, not a suffix (decided 2026-10-27; was "ends").
                // A strict list "('a', 'b')" (built by the site) still goes to getSearchString as an IN list.
                boolean inList = name.trim().startsWith("(");
                if (!inList && ("equals".equals(searchType) || isNegative(searchType))) {
                    where.add(getTaxonNameEqualsString(searchType, name));
                } else if ("contains".equals(searchType) && isNameList(name)) {
                    // a pasted list of names, or a name with its author: searched as names (2026-12-10)
                    where.add(getTaxonNameEqualsString("contains", name));
                } else {
                    where.add(getSearchString("sp.taxon_name", searchType, name));
                }
            }

            if (family != null && family.length() > 0) {
                where.add(getSearchString("sp.family", familySearchType, family));
                if (!"Formicidae".equals(family)) --sufficientCriteria;  // bar is lowered
                if ("notEquals".equals(familySearchType)) --sufficientCriteria;  // bar is lowered            
                  //sp.family != 'Formicidae'                
            } else {
                --sufficientCriteria;  // if Formicidae is removed, one less criteria but bar is just as high
                // The search page (filters.do) sends no status choice: with its Family box cleared one criterion is
                // enough, as with the box filled (Brian Fisher, 23 Dec 2026: genus Apis with Family cleared finds
                // its specimens). The classic form sends its status choice, and asks what it did.
                if (getStatusSet() == null || getStatusSet().isEmpty()) --sufficientCriteria;
            }

            // "none": the blank first option of the classic form's lists (isNoChoice), not a name
            if (subfamily != null && subfamily.length() > 0 && !isNoChoice(subfamily)) {
                where.add(getSearchString("sp.subfamily", subfamilySearchType, subfamily));
            }
            if (genus != null && genus.length() > 0 && !isNoChoice(genus)) {
                where.add(getSearchString("sp.genus", genusSearchType, genus));
            }
            if (species != null && species.length() > 0) {
                where.add(getSearchString("sp.species", speciesSearchType, species));
            }
            if (isNoChoice(subspecies)) {   // "none": the species itself, without its subspecies (the type lines of a species page)
                where.add("sp.subspecies is null or sp.subspecies = ''");
            } else if (subspecies != null && subspecies.length() > 0) {
                where.add(getSearchString("sp.subspecies", subspeciesSearchType, subspecies));
            }
            if (country != null && country.length() > 0) {
              if ("null".equals(country)) {
                where.add("sp.country is null");
              } else {
                String safeCountry = DBUtil.escapeQuotes(country);
                if (GeolocaleMgr.isIsland(safeCountry)) {
                    where.add("sp.island_country='" + safeCountry + "'");
                } else {
                    where.add("sp.country='" + safeCountry + "'");
                }
              }
            }
            String placesSql = placesCondition(places);
            if (placesSql != null) where.add(placesSql);
            // A region's, subregion's or project's page links here with region=, subregion= or project= (reviews of
            // 21 Dec: the three were ignored, so "List all specimens collected in Africa" listed all of AntWeb).
            String regionSql = placeWhere();
            if (regionSql != null) where.add(regionSql);
            String projectSql = projectWhere();
            if (projectSql != null) where.add(projectSql);
            if (adm1 != null && adm1.length() > 0) {
              if ("null".equals(adm1)) {
                where.add("sp.adm1 is null");
              } else {
                String safeAdm1 = DBUtil.escapeQuotes(adm1);              
                where.add("sp.adm1='" + safeAdm1 + "'");
              }
            }

            if (adm2 != null && adm2.length() > 0) {
                String adm2SearchStr = getSearchString("sp.adm2", adm2SearchType, adm2);
                where.add(" (" + adm2SearchStr + ") ");
                //A.log("createInitialResults() adm2:" + adm2 + " adm2SearchType:" + adm2SearchType + " searchString:" + adm2SearchStr);
            }

            if (bioregion != null
                && bioregion.length() > 0) {
                where.add("sp.bioregion='" + DBUtil.escapeQuotes(bioregion) + "'");
            }
            if (typeDesignation != null && typeDesignation.length() > 0) {
                //where.add("sp.type='" + typeDesignation + "'");
                where.add("sp.type_status like '%" + DBUtil.escapeQuotes(typeDesignation) + "%'");
            }
            String typeOfSql = TypeOf.condition(typeOf, typeCategory);
            if (typeOfSql != null) where.add(typeOfSql);
            String typeCategorySql = TypeStatus.categorySql("sp", typeCategory);   // name-bearing, other type material, requires review, or a historical type label
            if (typeCategorySql != null) where.add(typeCategorySql);
            if (method != null && method.length() > 0) {
                where.add(getSearchString("sp.method", methodSearchType, method));
            }
            if (microhabitat != null && microhabitat.length() > 0) {
                where.add(getSearchString("sp.microhabitat", microhabitatSearchType, microhabitat));
            }
            if (habitat != null && habitat.length() > 0) {
                where.add(getSearchString("sp.habitat", habitatSearchType, habitat));
            }
            if (localityName != null && localityName.length() > 0) {
                where.add(getSearchString("sp.localityname", localityNameSearchType, localityName));
            }
            if (localityCode != null && localityCode.length() > 0) {
                where.add(getCodeSearchString("sp.localitycode", localityCodeSearchType, localityCode));
            }
            if (locatedAt != null && locatedAt.length() > 0) {
                where.add(getSearchString("sp.locatedat", locatedAtSearchType, locatedAt));
            }
            if (collectionCode != null && collectionCode.length() > 0) {
                where.add(getCodeSearchString("sp.collectioncode", collectionCodeSearchType, collectionCode));
            }
            if (collectedBy != null && collectedBy.length() > 0) {
                where.add(getSearchString("sp.collectedby", collectedBySearchType, collectedBy));
            }
            
            if (museumCode != null && museumCode.length() > 0) {
                where.add(getSearchString("sp.museum", museumCodeSearchType, museumCode));
            }
            //A.log("createInitialResults() museumCode:" + museumCode + " where:" + where);  
            if (specimenCode != null && specimenCode.length() > 0) {
                where.add(getSearchString("sp.code", specimenCodeSearchType, specimenCode));
            }
            if (lifeStage != null && lifeStage.length() > 0) {
                where.add(getSearchString("sp.life_stage", lifeStageSearchType, lifeStage));
            }
            if (caste != null && caste.length() > 0) {
                where.add(getSearchString("sp.caste", casteSearchType, caste));
            }
            //A.log("AdvancedSearch().createInitialResults() antwebSucaste:" + subcaste);
            if (subcaste != null && subcaste.length() > 0) {
                String translateSubcaste = subcaste;
                if (subcaste.equals("alateDealate")) translateSubcaste = "alate/dealate";
                if (subcaste.equals("majorSoldier")) translateSubcaste = "major/soldier";
                if (subcaste.equals("larvaPupa")) translateSubcaste = "larva/pupa";
                where.add(getSearchString("sp.subcaste", subcasteSearchType, translateSubcaste));
            }
            if (medium != null && medium.length() > 0) {
                where.add(getSearchString("sp.medium", mediumSearchType, medium));
            }
            if (specimenNotes != null && specimenNotes.length() > 0) {
                where.add(getSearchString("sp.specimennotes", specimenNotesSearchType, specimenNotes));
            }
            
			//A.log("createInitialResults() medium:" + medium);
            
            // This would not work for: DMNH (Denver Museum).  Handled above.
            if (ownedBy != null && ownedBy.length() > 0) {
                where.add(getSearchString("sp.ownedBy", ownedBySearchType, ownedBy));
            }

			if (false && AntwebProps.isDevMode()) {
  			  //A.log("microhabitat:" + microhabitat + " microhabitatSearchType:" + microhabitatSearchType);
			  AntwebUtil.logStackTrace();
			}

            // (microhabitat is added above; it was added twice, 2026-10-28)
           
            //A.log("createInitialResults() dnaExtractionNotes:" + dnaExtractionNotes);
            if (dnaExtractionNotes != null && dnaExtractionNotes.length() > 0) {
                where.add(getSearchString("sp.dnaextractionnotes", dnaExtractionNotesSearchType, dnaExtractionNotes));
            }
            if (determinedBy != null && determinedBy.length() > 0) {
                where.add(getSearchString("sp.determinedby", determinedBySearchType, determinedBy));
            }
            

            if (dateCollected != null && dateCollected.length() > 0) {
                //A.log("createInitialResults() dateCollectedSearchType:" + dateCollectedSearchType + " dateCollected:" + dateCollected); // + " str:" + getSearchString("name", groupNameSearchType, groupName));

                where.add(getDateSearchString("sp.datecollectedstart", dateCollectedSearchType, dateCollected));
            }

            //A.log("createInitialResults() groupName:" + groupName + " groupNameSearchType:" + groupNameSearchType);
            if (groupName != null && groupName.length() > 0) {
//                where.add(getSearchString("ant_group.name", groupNameSearchType, groupName)); // This don't for group searches. Break map generation. Why was it like this?
                  String groupNameStr = getSearchString("groupName", groupNameSearchType, groupName);
                  A.log("groupNameStr:" + groupNameStr);
                  where.add(groupNameStr);
            }

/*             
http://localhost/antweb/advancedSearch.do?searchMethod=advancedSearch&advanced=true&isIgnoreInsufficientCriteria=false&collGroupOpen=none&specGroupOpen=&geoGroupOpen=none&typeGroupOpen=&searchType=contains&name=&familySearchType=equals&family=Formicidae&subfamilySearchType=contains&subfamily=&genusSearchType=contains&genus=&speciesSearchType=contains&species=&subspeciesSearchType=contains&subspecies=&bioregion=&country=&adm1=&adm2SearchType=contains&adm2=&localityNameSearchType=contains&localityName=&localityCodeSearchType=contains&localityCode=&habitatSearchType=contains&habitat=&elevationSearchType=greaterThanOrEqual&elevation=&methodSearchType=contains&method=&microhabitatSearchType=equals&microhabitat=&collectedBySearchType=equals&collectedBy=&collectionCodeSearchType=contains&collectionCode=&dateCollectedSearchType=greaterThanOrEqual&dateCollected=&specimenCodeSearchType=contains&specimenCode=&locatedAtSearchType=contains&locatedAt=&lifeStageSearchType=contains&lifeStage=&casteSearchType=contains&caste=&mediumSearchType=contains&medium=&specimenNotesSearchType=contains&specimenNotes=&dnaExtractionNotesSearchType=contains&dnaExtractionNotes=&ownedBySearchType=contains&ownedBy=&createdSearchType=equals&created=&groupNameSearchType=equals&groupName="Archbold+Biological+Station"&uploadId=0&type=&types=off&statusSet=all&imagesOnly=off&resultRank=specimen&output=list&x=29&y=16
            if ((accessGroup > 0)) {
                where.add(getSearchString("access_group", "equals", (new Integer(accessGroup)).toString()));
            }
*/

            if (withoutCoordinates) where.add(NO_COORDINATES);
            if (getElevation() != null && getElevation().length() > 0) {
                where.add(getSearchString("sp.elevation", elevationSearchType, elevationValue(elevation)));
            }
            // dateCollectedStart?  What about the criteria above?  Reconcile.
            //if ((getDateCollected() != null) && (getDateCollected().length() > 0)) {
            //    where.add(getSearchString("sp.dateCollectedStart", dateCollectedSearchType, dateCollected));
            //} // *** this commented out Nov 28, 2017

/*
            // If we are not logged in, a checkbox for valid.  If we are, a drop down list of statuses.
            if ((getValidNames() != null) && (getValidNames().length() > 0)) {
                //where.add("taxon.valid=1");
                where.add("sp.status = 'valid'");
            } else {
              // A.log("createInitialResults() statusSet:" + getStatusSet());        
           }
*/ 
            //A.log("createInitialResults() validNames:" + getValidNames() + " statusSet:" + getStatusSet());

            // A type search never filters by the status of the name (Brian Fisher, 2026-12-21): the classic form sends
            // statusSet=all for every visitor, and "all" is five statuses, so types under a homonym, an unavailable
            // name or any other status were left out. The criterion it was is not asked for in its place.
            if (TypeOf.isTypeSearch(TypeStatus.typesOrCategory(getTypes(), typeCategory), typeDesignation, typeOf)) {
                if (getStatusSet() != null && getStatusSet().length() > 0) --sufficientCriteria;
            } else if (getStatusSet() != null && getStatusSet().length() > 0) {
                String statusCriteria = new StatusSet(getStatusSet()).getCriteria("sp");

                if (!"all".equals(getStatusSet()) 
                 && !"valid".equals(getStatusSet())
                 && !"complete".equals(getStatusSet())
                   ) --sufficientCriteria;

                //A.log("createInitialResults() statusSet:" + getStatusSet() + " statusCriteria:" + statusCriteria);

                where.add(statusCriteria);
            }
            
            if (created != null && created.length() > 0) {
                String createdStr = getSearchString("sp.created", createdSearchType, created);
                A.log("createdStr:" + createdStr);
                where.add(createdStr);
            }
            
            if (uploadId > 0) {
                where.add("sp.upload_id= " + uploadId );

			}
            for (String whereCondition : where) {
                theQuery += " and (" + whereCondition + ")";
            }

            if (!isIgnoreInsufficientCriteria() && where.size() < sufficientCriteria) {
              // defaults criteria:[sp.family = 'Formicidae',  sp.status in ('valid', 'unrecognized', 'morphotaxon', 'indetermined', 'unidentifiable')]
              // The criteria go to the log only (2026-10-28): the message is shown on the page.
              s_log.info("buildWhere() insufficient criteria - sufficientCriteria:" + sufficientCriteria + " criteria:" + where);
              throw new SearchException("Not enough search criteria. Please add more to the search.");
            }
            return theQuery;
    }

    // Paged specimen list (advanced search results page, 2026-10-21): a COUNT query for the total and
    // one query per page (LIMIT/OFFSET), so a page never loads the whole result set. The "Images only"
    // and "Types only" boxes, filtered in Java for the full search, are SQL conditions here.
    private static final String PAGED_FROM = " from specimen as sp left outer join ant_group on sp.access_group = ant_group.id ";

    // Built once: reading rows (getListFromRset) overwrites the "name" field, a criterion of buildWhere().
    private String pagedWhere = null;

    /** A criterion was changed after the conditions were built (OtherFamilies.count): they are built again. */
    void forgetWhere() {
        pagedWhere = null;
        wholeWhere = null;
    }

    public String getPagedWhere() throws SearchException {
        if (pagedWhere != null) return pagedWhere;
        String w = buildWhere();
        // Images only: specimens with an image of the ant (ImageCounts.antImageSql; a label image alone is no image
        // of the specimen: 23 Dec 2026, it was any image file)
        if ("on".equals(getImagesOnly())) w += pagedImagedSql();
        if ("on".equals(getTypes())) w += " and " + TypeStatus.designationSql("sp");   // any type designation (TypeStatus A, B, C: C stays searchable); red flags: the search's own option
        w += namesRestriction;   // the switch Names of the Species list and Map (restrictToNames); "" for every other view
        pagedWhere = w;
        return w;
    }

    // The Species list and the Map of a search (Brian Fisher, 29 Dec 2026 and 1 Jan 2027, D-SYS-1: "Every view preserves
    // the underlying selection"): the choice of the switch Names restricts the search itself, so every number of the
    // page, each place column, the map and the download are of the names chosen. "": all specimen names.
    private String namesRestriction = "";

    /**
     * Restricts this search to the names of a choice of the switch Names (CompareImages.namesChoice: valid, curated;
     * anything else: all specimen names, no restriction) and returns the numbers of the switch: the species of the
     * WHOLE search each choice shows, each name once as the Species list counts them (countTaxaOfSearch). The curated
     * morphospecies are those of the whole search (ListView.vettedCondition); a fossil's valid name is among All
     * specimen names only (CompareImages.FOSSIL_NAME). Call it before the rows are read. Not for View images, Compare
     * images or the field guide, which apply the choice themselves.
     */
    public java.util.Map<String, Integer> restrictToNames(String choice) throws SearchException, SQLException {
        namesRestriction = "";
        forgetWhere();
        String whereAll = getPagedWhere();
        List<String> curated = curatedNames(whereAll);
        String validSql = CompareImages.namesSql(org.calacademy.antweb.StatusSet.LIST_VALID, curated).replaceFirst("^ and ", "");
        String curatedSql = CompareImages.namesSql(org.calacademy.antweb.StatusSet.LIST_VETTED, curated).replaceFirst("^ and ", "");
        java.util.Map<String, Integer> counts = new java.util.LinkedHashMap<>();
        String query = "select coalesce(sum(v), 0), coalesce(sum(c), 0), count(*) from (select max(" + validSql + ") v, max(" + curatedSql + ") c,"
            + " lower(trim(sp.genus)) g, lower(trim(sp.species)) s, lower(trim(coalesce(sp.subspecies, ''))) ssp"
            + pagedFrom(whereAll) + whereAll + NAMED_TO_SPECIES + IdentificationLevel.speciesSql("sp") + " group by g, s, ssp) x";
        Date startTime = new Date();
        try (Statement stmt = connection.createStatement(); ResultSet rset = stmt.executeQuery(query)) {
            DBUtil.profileQuery("AdvancedSearch.restrictToNames", startTime, "namesCounts");
            rset.next();
            counts.put(org.calacademy.antweb.StatusSet.LIST_VALID, rset.getInt(1));
            counts.put(org.calacademy.antweb.StatusSet.LIST_VETTED, rset.getInt(2));
            counts.put(org.calacademy.antweb.StatusSet.LIST_ALL, rset.getInt(3));
        }
        String c = CompareImages.namesChoice(choice);
        if (c != null) {
            namesRestriction = CompareImages.namesSql(c, curated);
            forgetWhere();
        }
        return counts;
    }

    // A view narrowed by ticks on the Species list (address parameter ticked=1): the name criterion is the ticked
    // names; the search had allName (with allSearchType) there before, or no name at all.
    private boolean tickedView = false;
    private String allName = null, allSearchType = null;
    private String wholeWhere = null;

    /**
     * This search is a view of the names ticked on the Species list (22 Dec 2026): what a pasted list of codes
     * "did not find" is then asked of the WHOLE search (getWholeWhere), which had the name criterion allName with
     * allSearchType before the ticks (null or empty: none).
     */
    public void setTickedView(String allName, String allSearchType) {
        this.tickedView = true;
        this.allName = allName == null ? "" : allName.trim();
        this.allSearchType = allSearchType == null || allSearchType.trim().isEmpty() ? "contains" : allSearchType.trim();
        this.wholeWhere = null;
    }

    public boolean isTickedView() {
        return tickedView;
    }

    /**
     * The criteria of the whole search: of a view narrowed by ticks, those it had before the ticks (the name
     * criterion is allName, not the ticked names); of any other search its own (getPagedWhere). The search's name
     * and its own criteria are left as they were.
     */
    public String getWholeWhere() throws SearchException {
        String own = getPagedWhere();
        if (!tickedView) return own;
        if (wholeWhere != null) return wholeWhere;
        String keptName = name, keptType = searchType;
        try {
            name = allName;
            searchType = allSearchType;
            pagedWhere = null;
            wholeWhere = getPagedWhere();
        } catch (SearchException e) {   // the whole search cannot be built: the view's own criteria, as before
            wholeWhere = own;
        } finally {
            name = keptName;
            searchType = keptType;
            pagedWhere = own;
        }
        return wholeWhere;
    }

    /**
     * For each pasted list of this search (names with "Equals"; specimen, collection or locality codes), the note
     * that says which entries found no specimen (SearchListCheck.message); empty when there is no list or every
     * entry found one. One "select distinct" per list over the search's own criteria. Call it before reading rows
     * (getResults overwrites the name).
     */
    public List<String> listsNotFound() throws SearchException, SQLException {
        List<String> notes = new ArrayList<>();
        String where = getPagedWhere();
        String name = getName();
        // (not for a view narrowed by ticks: its names are rows ticked on the Species list, not a pasted list)
        if (!tickedView && name != null && !name.trim().startsWith("(")
            && ("equals".equals(getSearchType()) || ("contains".equals(getSearchType()) && isNameList(name)))) {
            List<String> entries = searchEntries("sp.taxon_name", name);
            int names = 0;
            for (String entry : entries) if (nameWords(entry).length == 2 || nameWords(entry).length == 3) ++names;
            if (names > 0 && (entries.size() > 1 || isNameList(name))) {
                List<String[]> rows = new ArrayList<>();
                for (String[] row : distinct("sp.genus, sp.species, sp.subspecies", 3, where)) rows.add(row);
                // every entry is counted, as the summary counts them (2026-12-21: "2 of 4" beside "one of 5"), and
                // an entry of one word (a genus) that found nothing is listed too
                addNote(notes, SearchListCheck.message("names", entries.size(),
                    SearchListCheck.namesNotFound(entries, rows, "contains".equals(getSearchType()))));
            }
        }
        for (String note : FormerPlaces.notes(placeNames(places))) notes.add(org.calacademy.antweb.util.Html.esc(note));   // 2026-12-14
        // the entered places that matched nothing (2026-12-21: after "Search anyway" the search used the rest and said nothing)
        List<String> placeEntries = placeNames(places);
        if (placeEntries.size() > 1) {
            addNote(notes, SearchListCheck.message("places", placeEntries.size(),
                SearchListCheck.placesNotFound(placeEntries, distinct("sp.country, sp.island_country, sp.adm1, sp.adm2", 4, where))));
        }
        // A view narrowed by ticks (22 Dec 2026: "9 of 14 specimen codes found no specimens" named the codes of the
        // species not ticked): a code is not found only when the whole search does not find it.
        String codesWhere = getWholeWhere();
        addCodeNote(notes, "specimen codes", "sp.code", specimenCode, specimenCodeSearchType, codesWhere);
        addCodeNote(notes, "collection codes", "sp.collectioncode", collectionCode, collectionCodeSearchType, codesWhere);
        addCodeNote(notes, "locality codes", "sp.localitycode", localityCode, localityCodeSearchType, codesWhere);
        return notes;
    }

    private static void addNote(List<String> notes, String note) {
        if (note != null) notes.add(note);
    }

    private void addCodeNote(List<String> notes, String what, String property, String value, String searchType, String where) throws SQLException {
        if (value == null || isNegative(searchType)) return;
        List<String> entries = searchEntries(property, value);
        if (entries.size() < 2) return;
        java.util.Set<String> found = new java.util.HashSet<>();
        for (String[] row : distinct(property, 1, where)) found.add(row[0]);
        addNote(notes, SearchListCheck.message(what, entries.size(), SearchListCheck.codesNotFound(entries, found)));
    }

    private List<String[]> distinct(String columns, int n, String where) throws SQLException {
        String query = "select distinct " + columns + pagedFrom(where) + where;
        List<String[]> rows = new ArrayList<>();
        Statement stmt = null;
        ResultSet rset = null;
        try {
            stmt = connection.createStatement();
            Date startTime = new Date();
            rset = stmt.executeQuery(query);
            DBUtil.profileQuery("AdvancedSearch.listsNotFound", startTime, query);
            while (rset.next()) {
                String[] row = new String[n];
                for (int i = 0; i < n; i++) row[i] = rset.getString(i + 1);
                rows.add(row);
            }
            return rows;
        } catch (SQLException e) {
            s_log.error("listsNotFound() e:" + e + " query:" + query);
            throw e;
        } finally {
            DBUtil.close(stmt, rset, this, "listsNotFound()");
        }
    }

    /**
     * Compare images (2026-12-10): the head, profile and dorsal images of the search's specimens, by species.
     * Meant for a few species: a search with more than CompareImages.MAX_SPECIES imaged species is refused in plain
     * words (SearchException, shown on the message page). Two queries over the search's own criteria: the count of
     * imaged species, then the image rows (at most CompareImages.MAX_IMAGES; more are cut and the page says so).
     * Call it before reading rows (getResults overwrites the name).
     */
    public CompareImages compareImages() throws SearchException, SQLException {
        return images(false, 1, "0", null);
    }

    /** Compare images on a page of a pasted code list (review of #489: Next must reach codes 301 and on). */
    public CompareImages compareImages(int page) throws SearchException, SQLException {
        return images(false, page, "0", null);
    }

    /**
     * Compare images with the address's "Images from" (2026-12-22, Brian Fisher): a search with a place among its
     * criteria names the species; their images are read from all of AntWeb's specimens of those species, unless
     * imagesFrom is "search" (CompareImages.imagesFromAll). One query lists the search's species with their imaged
     * specimens anywhere (the count of species, and the chooser over 10); then the search's own image rows as before,
     * and one more query for the images of those species' other specimens (picked specimens and types first, at most
     * CompareImages.MAX_IMAGES rows). The specimens the search itself found are marked.
     */
    public CompareImages compareImages(int page, String imagesFrom) throws SearchException, SQLException {
        return images(false, page, "0", imagesFrom);
    }

    /** With the address's one (23 Dec 2026): a pasted list of specimen codes shows one specimen per species when it
     *  is 1 (CompareImages.setListOne); a comparison of species keeps its own switch, after "#". */
    public CompareImages compareImages(int page, String oneParam, String imagesFrom) throws SearchException, SQLException {
        return images(false, page, oneParam, imagesFrom);
    }

    /** A place among the criteria: country, adm1, adm2, the Places list, bioregion, region or subregion. */
    public boolean hasPlaceCriteria() {
        for (String v : new String[] {country, adm1, adm2, places, bioregion, region, subregion})
            if (v != null && !v.trim().isEmpty()) return true;
        return false;
    }

    // An image of the ant (any image that is not a label: ImageCounts.antImageSql) of a specimen s2 of the taxon
    // name of the outer row t.
    private String imagedAnywhere() {
        return " from specimen s2 join image i2 on i2.image_of_id = s2.code and " + org.calacademy.antweb.ImageCounts.antImageSql("i2")
            + " where s2.taxon_name = t.taxon_name and " + redFlagCriteria().replace("flag", "s2.flag");
    }

    // The search's names, named to species, with an image of the ant somewhere in AntWeb: the names a view reads
    // from all of AntWeb (CompareImages.shownWhere).
    private List<String> namesImagedAnywhere(Statement stmt, String where) throws SQLException {
        List<String> names = new ArrayList<>();
        String query = "select t.taxon_name from (select sp.taxon_name" + pagedFrom(where) + where + NAMED_TO_SPECIES + " and sp.species not like '(%'"
            + " group by sp.taxon_name) t where exists (select 1" + imagedAnywhere() + ")";
        try (ResultSet r = stmt.executeQuery(query)) {
            while (r.next()) names.add(r.getString(1));
        }
        return names;
    }

    // The species with images of what a view shows, each name with its imaged specimens: the one query of the
    // chooser of Compare images and of View images of all specimens (CompareImages.imagedByNameSql). names: null
    // for the search's own specimens, else the names read from all of AntWeb.
    /** The tally of the search's specimens, counted by the database (SearchTally.ofCounts): one row a name. */
    private SearchTally tally(Statement stmt, String where) throws SQLException {
        return tally(stmt, where, 0);
    }

    /** maxMs: the database stops the query after that time (0: no limit) and a SQLException is thrown. */
    private SearchTally tally(Statement stmt, String where, int maxMs) throws SQLException {
        // two queries, the specimens and those with an image: one with every specimen joined to its images and counted
        // apart took too long for a search of all ants (25 Dec 2026)
        long end = System.currentTimeMillis() + maxMs;
        String columns = SearchTally.COUNT_COLUMNS + ", " + SearchTally.COUNT_SQL_FAMILY;
        java.util.Map<List<String>, String[]> rows = new java.util.LinkedHashMap<>();
        String query = "select " + hint(maxMs, end) + columns + ", count(*)" + pagedFrom(where) + where + " group by " + columns;
        Date startTime = new Date();
        try (ResultSet r = stmt.executeQuery(query)) {
            DBUtil.profileQuery("AdvancedSearch.tally", startTime, query);
            while (r.next()) rows.put(sixColumns(r), new String[] {r.getString(1), r.getString(2), r.getString(3), r.getString(4), r.getString(5), r.getString(7), "0", r.getString(6)});
        }
        query = "select " + hint(maxMs, end) + columns + ", count(distinct sp.code)" + pagedFrom(where) + IMAGED_JOIN + where + " group by " + columns;
        startTime = new Date();
        try (ResultSet r = stmt.executeQuery(query)) {
            DBUtil.profileQuery("AdvancedSearch.tally imaged", startTime, query);
            while (r.next()) {
                String[] row = rows.get(sixColumns(r));
                if (row != null) row[6] = r.getString(7);
            }
        }
        return SearchTally.ofCounts(new ArrayList<>(rows.values()));
    }

    /** The specimens that have an image of the ant, one row an image (count(distinct sp.code)). */
    private static final String IMAGED_JOIN = " join image on image.image_of_id = sp.code and " + CompareImages.ANT_IMAGE + " ";

    // The key of a tally row: its six names, without case and accents, as the database groups them.
    private static List<String> sixColumns(ResultSet r) throws SQLException {
        List<String> key = new ArrayList<>();
        for (int i = 1; i <= 6; i++) key.add(r.getString(i) == null ? null
            : java.text.Normalizer.normalize(r.getString(i), java.text.Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(java.util.Locale.ROOT).trim());
        return key;
    }

    // The time left of maxMs milliseconds for the next query, as the database's hint; "" without a limit; a
    // SQLException when it is used up.
    private static String hint(int maxMs, long end) throws SQLException {
        if (maxMs <= 0) return "";
        long left = end - System.currentTimeMillis();
        if (left < 1) throw new SQLException("the time of " + maxMs + " ms is used up");
        return "/*+ MAX_EXECUTION_TIME(" + left + ") */ ";
    }

    private List<String[]> imagedByName(Statement stmt, String where, List<String> names) throws SQLException {
        List<String[]> rows = new ArrayList<>();
        String query = CompareImages.imagedByNameSql(pagedFrom(where), where, redFlagCriteria(), names);
        Date startTime = new Date();
        try (ResultSet r = stmt.executeQuery(query)) {
            DBUtil.profileQuery("AdvancedSearch.imagedByName", startTime, query);
            while (r.next()) rows.add(new String[] {r.getString(1), r.getString(2), r.getString(3), r.getString(4), r.getString(5), r.getString(6), r.getString(7)});
        }
        return rows;
    }

    /**
     * View images (2026-12-18, Brian Fisher; replaces the old comparison of selected specimens): every image of the
     * search's specimens, one row a specimen, MAX_SPECIMENS a page. A pasted list of codes keeps its order (pages over
     * its distinct codes); any other search is ordered by genus, species, subspecies and code. No species limit.
     */
    public CompareImages viewImages(int page) throws SearchException, SQLException {
        return images(true, page, "0", null);
    }

    /**
     * View images with "One per species" (2026-12-22, Brian Fisher: "what if I just want one of each species?"): one
     * row a species or subspecies named to species ("(indet)" names are left out), MAX_SPECIMENS names a page, by
     * name; its specimen is the one CompareImages.onePerSpecies chooses (the curator's pick, else the suggested
     * specimen; a minor worker where there is one). With a place among the criteria the specimen is the best of all
     * AntWeb unless imagesFrom is "search". Queries: the search's names that have an image (one query: total and
     * pages), the imaged specimens of the page's names (one row a specimen, at most MAX_CANDIDATES) and their picks;
     * then the rows of the chosen specimens as for any page of View images. A pasted list of codes shows all its
     * specimens; with one=1 one per species among them, chosen from the rows of its page (CompareImages.setListOne).
     * oneParam: the address parameter one. One per species is the default (CompareImages.showsOne): "0" is all
     * specimens, and a search without the parameter whose names query finds fewer than two names shows all its
     * specimens (that one query is then the only extra cost).
     */
    public CompareImages viewImages(int page, String oneParam, String imagesFrom) throws SearchException, SQLException {
        return images(true, page, oneParam, imagesFrom);
    }

    private static String quoted(List<String> codes) {
        StringBuilder b = new StringBuilder();
        for (String c : codes) b.append(b.length() == 0 ? "" : ", ").append("'").append(c.replace("\\", "\\\\").replace("'", "''")).append("'");
        return b.length() == 0 ? "''" : b.toString();
    }

    // View images: the caste shown, or null for all (CompareImages.VIEW_CASTE; Brian Fisher, 25 Dec 2026, D-699)
    private String viewCaste = null;

    public void setViewCaste(String param) {
        viewCaste = CompareImages.casteChoice(param);
    }

    // View images and Compare images: the names shown, or null for all specimen names (CompareImages.NAMES_VIEW, D-715)
    private String namesView = null;

    public void setNamesView(String param) {
        namesView = CompareImages.namesChoice(param);
    }

    // View images and Compare images opened from a list of names (D-747): their taxa are the list's, not the search's
    private Inventory inventory = null;

    public void setInventory(Inventory inventory) {
        this.inventory = inventory;
    }

    // Of the taxa of an inventory, those with an image of the ant somewhere in AntWeb: read from all of AntWeb whether
    // or not a specimen of theirs is among the search's. "(indet)" is no taxon to look for elsewhere.
    private List<String> listedImagedAnywhere(Statement stmt, java.util.Collection<String> listed) throws SQLException {
        List<String> names = new ArrayList<>();
        if (listed.isEmpty()) return names;
        String query = "select t.taxon_name from taxon t where t.taxon_name in (" + CompareImages.quotedNames(listed) + ") and coalesce(t.species, '') != ''"
            + " and t.species not like '(%' and exists (select 1" + imagedAnywhere() + ")";
        Date startTime = new Date();
        try (ResultSet r = stmt.executeQuery(query)) {
            DBUtil.profileQuery("AdvancedSearch.listedImagedAnywhere", startTime, "listed:" + listed.size());
            while (r.next()) names.add(r.getString(1));
        }
        return names;
    }

    /** The marks of the map of this search (MapMarks, D-718): its red-flagged specimens, whatever its red flag option,
     *  and its possible outliers. */
    public List<org.calacademy.antweb.MapMarks.Mark> mapMarks() throws SearchException {
        String option = getRedFlagOption(), kept = pagedWhere;
        try {
            setRedFlagOption(SpecimenDb.FLAG_INCLUDE);
            pagedWhere = null;
            String where = getPagedWhere();
            return org.calacademy.antweb.MapMarks.read(connection, pagedFrom(where) + where);
        } finally {
            setRedFlagOption(option);
            pagedWhere = kept;
        }
    }

    /** The curated morphospecies among the names of this search (the field guide's switch Names). */
    public List<String> curatedNames() throws SearchException, SQLException {
        return curatedNames(getPagedWhere());
    }

    /** The valid names of a search that are fossils' (CompareImages.FOSSIL_NAME): in All specimen names only. */
    private List<String> fossilNames(String where) throws SQLException {
        List<String> fossils = new ArrayList<>();
        for (String[] row : distinct("sp.taxon_name", 1, where + " and sp.status = '" + org.calacademy.antweb.Status.VALID + "' and " + CompareImages.FOSSIL_NAME)) if (row[0] != null) fossils.add(row[0]);
        return fossils;
    }

    /** The curated morphospecies among the names of a search (ListView.vettedCondition, the rule of the view Curated). */
    private List<String> curatedNames(String where) throws SQLException {
        List<String> curated = new ArrayList<>(), morpho = new ArrayList<>();
        for (String[] row : distinct("sp.taxon_name", 1, where + " and sp.status = '" + org.calacademy.antweb.Status.MORPHOTAXON + "'")) if (row[0] != null) morpho.add(row[0]);
        try (Statement stmt = connection.createStatement()) {
            for (int i = 0; i < morpho.size(); i += 1000) {
                // the names themselves, not table taxon: a specimen's name need not have a row there
                StringBuilder names = new StringBuilder();
                for (String name : morpho.subList(i, Math.min(morpho.size(), i + 1000)))
                    names.append(names.length() == 0 ? "" : ", ").append("row(").append(CompareImages.quotedNames(List.of(name))).append(", null, null)");
                String query = "select a.taxon_name from (values " + names + ") as a (taxon_name, genus, subfamily) where " + org.calacademy.antweb.ListView.vettedCondition("a");
                Date startTime = new Date();
                try (ResultSet r = stmt.executeQuery(query)) {
                    while (r.next()) curated.add(r.getString(1));
                }
                DBUtil.profileQuery("AdvancedSearch.curatedNames", startTime, "curatedNames");
            }
        }
        return curated;
    }

    /** The numbers of the switch Names, of the whole search (whereAll) whatever its choice. anywhere: the images are
     *  read from all of AntWeb; caste: the one shown, or null; known: the rows the view has read already when it shows
     *  every name, or null. */
    private void names(CompareImages compare, Statement stmt, String whereAll, String choice, List<String> curated, boolean anywhere, String caste, List<String[]> known) throws SQLException {
        List<String[]> rows = choice == null && known != null ? known : imagedByNameAndCaste(stmt, whereAll, anywhere ? namesImagedAnywhere(stmt, whereAll) : null);
        compare.setNames(choice, CompareImages.namesCounts(CompareImages.ofCaste(rows, caste), curated, fossilNames(whereAll)));
    }

    // The images of the names of a list, each query run once a page: the rows are read for every name of the list, for the
    // numbers of the switch Names, and those of the choice shown are taken from them.
    private final class ListedImages {
        private final java.util.Set<String> all, shown;
        private List<String> anywhereAll = null;
        private final java.util.Map<Boolean, List<String[]>> rows = new HashMap<>();

        ListedImages(java.util.Set<String> all, java.util.Set<String> shown) {
            this.all = all;
            this.shown = new java.util.HashSet<>();
            for (String name : shown) this.shown.add(name.toLowerCase(java.util.Locale.ROOT));
        }

        private boolean isShown(String name) {
            return name != null && shown.contains(name.toLowerCase(java.util.Locale.ROOT));
        }

        private List<String> anywhereAll(Statement stmt) throws SQLException {
            if (anywhereAll == null) anywhereAll = listedImagedAnywhere(stmt, all);
            return anywhereAll;
        }

        /** The names shown with an image of the ant somewhere in AntWeb. */
        List<String> anywhere(Statement stmt) throws SQLException {
            List<String> names = new ArrayList<>();
            for (String name : anywhereAll(stmt)) if (isShown(name)) names.add(name);
            return names;
        }

        /** One row a name and caste, of every name of the list (imagedByNameAndCaste). */
        List<String[]> all(Statement stmt, String whereAll, boolean anywhere) throws SQLException {
            if (!rows.containsKey(anywhere)) rows.put(anywhere, imagedByNameAndCaste(stmt, whereAll, anywhere ? anywhereAll(stmt) : null));
            return rows.get(anywhere);
        }

        /** Those of the names shown. */
        List<String[]> shown(Statement stmt, String whereAll, boolean anywhere) throws SQLException {
            List<String[]> out = new ArrayList<>();
            for (String[] row : all(stmt, whereAll, anywhere)) if (isShown(row[4])) out.add(row);
            return out;
        }
    }

    // The switch Names of a view opened from a list, each choice's number of the names the list has in it, and the line
    // that names the list and its taxa without images. A view of ticked names has neither.
    private void listedNames(CompareImages compare, Statement stmt, String whereAll, String choice, Inventory.Names listed, ListedImages images,
                             boolean anywhere, String caste) throws SQLException {
        if (tickedView) return;
        List<String[]> rows = images.all(stmt, whereAll, anywhere);
        compare.setNames(choice, CompareImages.listedCounts(CompareImages.ofCaste(rows, caste), listed.byChoice));
        compare.setListed(inventory.getName(), listed.taxaOf(choice), listed.taxaWords(choice), CompareImages.ofCaste(rows, null), anywhere, SpecimenDb.FLAG_EXCLUDE.equals(redFlagOptionUsed()));
    }

    // imagedByName with one row a name and caste (CompareImages.ofCaste, casteCounts): one query for the rows of the
    // caste shown and for the numbers on the caste buttons.
    private List<String[]> imagedByNameAndCaste(Statement stmt, String where, List<String> names) throws SQLException {
        List<String[]> rows = new ArrayList<>();
        String query = CompareImages.imagedByNameAndCasteSql(pagedFrom(where), where, redFlagCriteria(), names);
        Date startTime = new Date();
        try (ResultSet r = stmt.executeQuery(query)) {
            DBUtil.profileQuery("AdvancedSearch.imagedByNameAndCaste", startTime, query);
            while (r.next()) rows.add(new String[] {r.getString(1), r.getString(2), r.getString(3), r.getString(4), r.getString(5), r.getString(6), r.getString(7), r.getString(8)});
        }
        return rows;
    }

    private CompareImages images(boolean view, int page, String oneParam, String imagesFrom) throws SearchException, SQLException {
        final String searchWhere = getPagedWhere();
        String name = getName();
        CompareImages compare = new CompareImages(name != null && !name.trim().startsWith("(") ? searchEntries("sp.taxon_name", name) : null);
        // A pasted list of specimen codes (Michele Esposito 2026-12-18): shown by specimen, limited by specimens, not species.
        List<String> codeList = specimenCode != null && !isNegative(specimenCodeSearchType) ? searchEntries("sp.code", specimenCode) : null;
        boolean listMode = codeList != null && codeList.size() >= 2;
        // one caste (D-699): View images of a search; a pasted list of codes shows its specimens whatever their caste
        String caste = view && !listMode ? viewCaste : null;
        String onlyCaste = CompareImages.casteSql(caste);
        // the switch Names (D-715): every number and image of the page is of the names chosen; a pasted list of codes
        // and a view of ticked names show what was asked for
        final boolean offersNames = !listMode && !tickedView;
        final String namesChoice = offersNames ? namesView : null;
        // opened from a list of names (D-747): the taxa are the list's in each choice, those without a specimen in the
        // search included; the search's own names that are not on the list are no part of it
        // (names ticked on the list or in the chooser: those of them it has, whatever the choice)
        final Inventory.Names listed = inventory != null && !listMode ? inventory.names(connection) : null;
        // (a ticked name that is not on the list, such as one shown by "show them" of the red-flagged, is found by the search)
        final java.util.Set<String> listedAll = listed == null ? null : tickedView ? new java.util.LinkedHashSet<>(listed.ticked(name)) : listed.of(null);
        if (listed != null && tickedView) for (String[] row : distinct("sp.taxon_name", 1, searchWhere)) if (row[0] != null) listedAll.add(row[0]);
        final java.util.Set<String> listedShown = listed == null || tickedView ? listedAll : listed.of(namesChoice);
        // (the names that count as taxa, as in the line that names the list; of a ticked name not on the list, all but "(indet)")
        if (listed != null) compare.setInventory(inventory.getName(), (int) listedShown.stream().filter(n -> listed.taxa.contains(n) || (!listed.of(null).contains(n) && !n.contains(" ("))).count(), SpecimenDb.FLAG_EXCLUDE.equals(redFlagOptionUsed()));
        final ListedImages listedImages = listed == null ? null : new ListedImages(listedAll, listedShown);
        final String whereAll = searchWhere + (listed == null ? "" : " and sp.taxon_name in (" + CompareImages.quotedNames(listedAll) + ")");
        final List<String> curated = offersNames && listed == null ? curatedNames(whereAll) : new ArrayList<>();
        final String where = listed == null ? whereAll + CompareImages.namesSql(namesChoice, curated)
            : searchWhere + " and sp.taxon_name in (" + CompareImages.quotedNames(listedShown) + ")";
        List<String[]> byCaste = null;   // the imaged specimens of the view, by name and caste
        if (listMode) compare.setSpecimenOrder(codeList);
        // a pasted list: all its specimens unless the address says one=1 (one per species among them, 23 Dec 2026)
        if (listMode) compare.setListOne(CompareImages.isOne(oneParam));
        else if (view) compare.setSpecimenOrder(new ArrayList<>());   // by specimen; the page's codes are set below
        // Images from all of AntWeb (2026-12-22): Compare images, and View images with One per species; never a pasted
        // list of codes. View images of every specimen stays the specimens of the search by default; From is offered
        // there too (a tester, 22 Dec 2026: one ticked species without an image among the search's specimens said "0
        // specimens with images" and had no From, while Compare images showed its images from all of AntWeb), and
        // it reads all of AntWeb when that is chosen (imagesFrom=all) or when the search has no imaged specimen at
        // all (widenAll, settled where its specimens are counted), for at most CompareImages.MAX_WIDEN_NAMES names.
        // View images: one per species unless the address says all (one=0); settled below, once the names are known
        boolean one = view && !listMode && !CompareImages.isAll(oneParam);
        final boolean scoped = hasPlaceCriteria() || listed != null;   // a museum's or project's list has its scope too (D-747)
        boolean offersFrom = scoped && !listMode;
        boolean widen = CompareImages.imagesFromAll(imagesFrom, scoped) && !listMode && (!view || one);
        boolean widenAll = false;   // View images, all specimens, from all of AntWeb
        boolean namesAnywhere = false;   // names holds the search's names with an image anywhere in AntWeb
        List<String> widenNames = null;
        // a pasted list of codes reads every shot (Brian Fisher 18 Dec: what the old comparison showed, and more)
        String from = pagedFrom(where) + " join image on image.image_of_id = sp.code"
            // Compare images reads every image of the ant (not labels): its columns show head, profile and dorsal;
            // a species with only another view shows that one (CompareImages.otherView, 23 Dec 2026)
            + (compare.isBySpecimen() ? " " : " and " + CompareImages.ANT_IMAGE + " ");
        Statement stmt = null;
        ResultSet rset = null;
        // species, not names: a species and its subspecies count once ("up to 10 species")
        // (kept under its own name: query is reused for every statement below; 22 Dec 2026, staging: the count of
        // the search's specimens had taken its place and any search with over 10 specimens opened the chooser)
        // only species: "(indet)" and names not recognized do not count toward the 10 (the audit rows, 23 Dec 2026)
        final String imagedSpeciesQuery = CompareImages.imagedSpeciesCountSql(from, where);
        String query = imagedSpeciesQuery;
        String pageWhere = where;
        String rowsFrom = from;   // the image rows of the page are read from here
        java.util.Set<String> oneInSearch = null;
        try {
            stmt = connection.createStatement();
            Date startTime = new Date();
            // the images that make a specimen "imaged": any image that is not a label (Brian Fisher, 23 Dec 2026:
            // the definition of the place pages, everywhere; head, profile and dorsal alone left out a specimen
            // with only a ventral or a field image)
            String antImage = CompareImages.ANT_IMAGE_JOIN;
            String flagOk = redFlagCriteria();
            List<String> names = new ArrayList<>();
            List<String> anywhere = new ArrayList<>();   // the search's names, named to species, with an image anywhere in AntWeb
            if (view && one) {   // One per species: the names it would show
                // The names View images of all specimens, the chooser and the Species list count, by their query
                // and rule (imagedByName, CompareImages.speciesWithImages): a name not identified to species,
                // "(indet)", is never a row here and is in none of the three numbers (settled; 23 Dec 2026).
                if (widen) anywhere = listed != null ? listedImages.anywhere(stmt) : namesImagedAnywhere(stmt, where);
                byCaste = listed != null ? listedImages.shown(stmt, whereAll, widen) : imagedByNameAndCaste(stmt, where, widen ? anywhere : null);
                List<String[]> shown = CompareImages.speciesWithImages(CompareImages.ofCaste(byCaste, caste));
                // by name; "(indet)" after the named species of its genus, as in the lists
                shown.sort(java.util.Comparator.comparing((String[] r) -> String.valueOf(r[0])).thenComparing(r -> String.valueOf(r[1]).startsWith("(") ? 1 : 0)
                    .thenComparing(r -> String.valueOf(r[1])).thenComparing(r -> r[2] == null ? "" : r[2]).thenComparing(r -> String.valueOf(r[4])));
                for (String[] r : shown) names.add(r[4]);
                // the default (2026-12-22): a search with one species opens with all its imaged specimens
                namesAnywhere = widen;
                one = CompareImages.showsOne(oneParam, listMode, names.size());
                widen = widen && one;
            }
            if (view) compare.setOneOffered(CompareImages.oneOffered(oneParam, listMode, names.size()));
            // The specimens of the search, for the count line of the view ("463 specimens · 21 workers with images",
            // "None of these 4,565 specimens has images."; 22 Dec 2026): one COUNT, as the specimen list makes for
            // its pages. Not for a pasted list of codes, whose line reports the codes.
            if (!listMode) {
                query = "select count(distinct sp.code)" + pagedFrom(where) + where;
                startTime = new Date();
                rset = stmt.executeQuery(query);
                DBUtil.profileQuery("AdvancedSearch.images specimens of the search", startTime, query);
                compare.setSearchSpecimens(rset.next() ? rset.getInt(1) : 0);
                rset.close();
                // View images: what the search's specimens add up to by the one rule of taxonomic counts (Brian
                // Fisher, 23 Dec 2026): the unidentified material is said apart, and a result with only
                // unidentified specimens says so and shows them (SearchTally)
                if (view) compare.setTally(tally(stmt, where));
            }
            if (offersFrom) compare.setImagesFrom(widen ? "all" : "search");
            if (listMode) {   // pages over the pasted codes, in their order
                List<String> codes = CompareImages.distinctCodes(codeList);
                if (tickedView) {
                    // narrowed by ticks (22 Dec 2026): the codes of the species not ticked are left out, not shown
                    // as "No match in this search"; a code the whole search does not find keeps its row
                    java.util.Set<String> inView = new java.util.HashSet<>(), inWhole = new java.util.HashSet<>();
                    for (String[] row : distinct("sp.code", 1, where)) inView.add(row[0]);
                    String whole = getWholeWhere();
                    for (String[] row : distinct("sp.code", 1, whole)) inWhole.add(row[0]);
                    codes = CompareImages.codesOfTickedView(codes, inView, inWhole);
                }
                int p = CompareImages.clampPage(page, codes.size());
                List<String> slice = CompareImages.page(codes, p);
                compare.setSpecimenOrder(slice);
                compare.setPaging(p, CompareImages.pages(codes.size()), codes.size(), true);
                compare.setRawPasted(codeList);
                pageWhere = where + " and sp.code in (" + quoted(slice) + ")";
            } else if (view && one) {   // One per species: pages over the search's names, one specimen each
                int p = CompareImages.clampPage(page, names.size());
                List<String> pageNames = CompareImages.page(names, p);
                String inNames = " and sp.taxon_name in (" + CompareImages.quotedNames(pageNames) + ")";
                // the specimens a curator picked among those of the page's names
                java.util.Set<String> picked = new java.util.HashSet<>();
                query = "select distinct tp.value from taxon_prop tp join specimen sp on sp.code = tp.value"
                    + " where tp.prop in ('workerSpecimen', 'queenSpecimen', 'maleSpecimen')" + inNames;
                rset = stmt.executeQuery(query);
                while (rset.next()) picked.add(rset.getString(1).toLowerCase());
                rset.close();
                java.util.Map<Integer, Double> rates;
                try {
                    rates = Suggestion.artistPickRates(connection);
                } catch (SQLException e) {   // without rates the choice still prefers full sets and non-types
                    rates = new HashMap<>();
                }
                // one row an imaged specimen of the page's names: its caste, type status, views and head photographer
                query = "select sp.taxon_name, sp.code, sp.caste, sp.subcaste, sp.type_status, max(image.shot_type = 'h'), max(image.shot_type = 'p'), max(image.shot_type = 'd'),"
                    + " substring_index(group_concat(image.artist order by (image.shot_type = 'h') desc, image.shot_number), ',', 1)"
                    // the specimens the view shows (CompareImages.shownWhere): of "(indet)" the search's own only
                    + pagedFrom(where) + antImage + CompareImages.shownWhere(where, flagOk, widen ? anywhere : null) + onlyCaste + inNames
                    + " group by sp.code, sp.taxon_name, sp.caste, sp.subcaste, sp.type_status limit " + (CompareImages.MAX_CANDIDATES + 1);
                startTime = new Date();
                rset = stmt.executeQuery(query);
                DBUtil.profileQuery("AdvancedSearch.viewImages one per species candidates", startTime, query);
                List<CompareImages.Candidate> candidates = new ArrayList<>();
                while (rset.next()) {
                    if (candidates.size() >= CompareImages.MAX_CANDIDATES) { compare.setTruncated(true); break; }
                    String code = rset.getString(2);
                    double rate = 0.0;
                    try { rate = rates.getOrDefault(Integer.parseInt(String.valueOf(rset.getString(9)).trim()), 0.0); } catch (NumberFormatException e) { }
                    candidates.add(new CompareImages.Candidate(rset.getString(1), code, rset.getString(3), rset.getString(4), rset.getString(5),
                        rset.getInt(6) == 1 && rset.getInt(7) == 1 && rset.getInt(8) == 1, code != null && picked.contains(code.toLowerCase()), rate));
                }
                rset.close();
                java.util.Map<String, String> chosen = CompareImages.onePerSpecies(candidates);
                List<String> slice = new ArrayList<>();
                for (String n : pageNames) {
                    String code = n == null ? null : chosen.get(n.trim().toLowerCase());
                    if (code != null) slice.add(code);
                }
                compare.setSpecimenOrder(slice);
                compare.setPaging(p, CompareImages.pages(names.size()), names.size(), false);
                compare.setOnePerSpecies(true);
                compare.setViewCaste(caste, CompareImages.casteCounts(byCaste, true));
                compare.setImagedByCaste(byCaste);
                // the page's rows: the chosen specimens, wherever they were collected
                rowsFrom = " from specimen as sp join image on image.image_of_id = sp.code ";
                pageWhere = " where " + flagOk + " and sp.code in (" + quoted(slice) + ")";
                if (widen) {   // which of them the search itself finds
                    oneInSearch = new java.util.HashSet<>();
                    for (String[] row : distinct("sp.code", 1, where + " and sp.code in (" + quoted(slice) + ")")) oneInSearch.add(row[0]);
                }
            } else if (view) {   // pages over the search's specimens with an image, by taxon name and code
                // with the species they belong to, for the count line ("13 species with images · 184 specimens with images")
                // From all of AntWeb: every imaged specimen of the search's names, and the search's own imaged
                // specimens (its "(indet)" ones are not read from elsewhere)
                String viewWhere = where;
                String fromParam = imagesFrom == null ? "" : imagesFrom.trim().toLowerCase();
                boolean chosenAll = offersFrom && "all".equals(fromParam), chosenSearch = "search".equals(fromParam);
                int total = 0, everyCaste = 0;   // a caste without images here is not looked for in all of AntWeb: the page says "No queen with images."
                // twice at most: the search's own specimens; then, when All of AntWeb is chosen or the search has no
                // imaged specimen (and This search was not chosen), those of its names in all of AntWeb
                for (int pass = 0; pass < 2; pass++) {
                    boolean wantAll = pass == 0 ? chosenAll : offersFrom && !chosenSearch && !widenAll && everyCaste == 0 && !compare.isFromCapped();
                    if (pass == 1 && !wantAll) break;
                    if (wantAll) {
                        if (!namesAnywhere) {   // the search's names with an image of the ant anywhere in AntWeb
                            anywhere = listed != null ? listedImages.anywhere(stmt) : namesImagedAnywhere(stmt, where);
                            namesAnywhere = true;
                        }
                        if (anywhere.size() > CompareImages.MAX_WIDEN_NAMES) compare.setFromCapped(chosenAll);   // the page says so
                        else if (!anywhere.isEmpty()) {
                            widenAll = true;
                            viewWhere = CompareImages.shownWhere(where, flagOk, anywhere);
                        } else if (pass == 1) break;
                    }
                    if (pass == 1 && !widenAll) break;
                    // one row a taxon name with its specimens that have an image of the ant: the query and the count
                    // of the chooser of Compare images (CompareImages.imagedByNameSql, speciesWithImages; 23 Dec
                    // 2026: this page counted specimens with any image, a label alone too, and said "20" where the
                    // chooser said "19"). The specimens are the sum (a specimen has one name).
                    List<String[]> foundByCaste = listed != null ? listedImages.shown(stmt, whereAll, widenAll) : imagedByNameAndCaste(stmt, where, widenAll ? anywhere : null);
                    List<String[]> foundNames = CompareImages.ofCaste(foundByCaste, caste);
                    int found = CompareImages.imagedSpecimens(foundNames);
                    everyCaste = caste == null ? found : CompareImages.imagedSpecimens(CompareImages.ofCaste(foundByCaste, null));
                    if (pass == 1 && everyCaste == 0) { widenAll = false; viewWhere = where; break; }   // nothing anywhere either
                    if (pass == 1) compare.setShownInstead(true);   // the count line says why (ResultCounts.viewImagesInstead)
                    total = found;
                    byCaste = foundByCaste;
                    compare.setSpeciesWithImages(foundNames);
                }
                if (offersFrom) { compare.setImagesFrom(widenAll ? "all" : "search"); compare.setImagesFromExplicit(true); }
                compare.setViewCaste(caste, CompareImages.casteCounts(byCaste, false));
                compare.setImagedByCaste(byCaste);
                int p = CompareImages.clampPage(page, total);
                // by name, then code, as the page's line says (2026-12-21: taxon_name starts with the subfamily, so the
                // pages ran by subfamily); "(indet)" after the named species of its genus, as in the specimen list
                // the specimens counted above: those with an image of the ant (their label images are shown with them)
                query = "select sp.code" + pagedFrom(where) + antImage + viewWhere + onlyCaste + " group by sp.code order by min(sp.genus), min(sp.species like '(%'), min(sp.species), min(sp.subspecies), sp.code limit "
                    + CompareImages.MAX_SPECIMENS + " offset " + ((p - 1) * CompareImages.MAX_SPECIMENS);
                rset = stmt.executeQuery(query);
                List<String> slice = new ArrayList<>();
                while (rset.next()) slice.add(rset.getString(1));
                rset.close();
                compare.setSpecimenOrder(slice);
                compare.setPaging(p, CompareImages.pages(total), total, false);
                pageWhere = viewWhere + " and sp.code in (" + quoted(slice) + ")";
                if (widenAll) {   // which of them the search itself finds
                    oneInSearch = new java.util.HashSet<>();
                    for (String[] row : distinct("sp.code", 1, where + " and sp.code in (" + quoted(slice) + ")")) oneInSearch.add(row[0]);
                }
            } else if (widen) {   // Compare images, images from all of AntWeb: the species of the search, each with
                // its imaged specimens anywhere (no image needed among the search's own specimens)
                // What View images of all specimens shows and counts with From: All of AntWeb, by the same query
                // (CompareImages.imagedByNameSql; 23 Dec 2026, staging: this counted the imaged specimens of EVERY
                // name of the search in all of AntWeb, so "Mystrium (indet)", imaged only outside Madagascar, was a
                // 14th species here and not on the rows page, which reads "(indet)" from the search alone).
                List<String[]> species = listed != null ? CompareImages.ofCaste(listedImages.shown(stmt, whereAll, true), null)
                    : imagedByName(stmt, where, namesImagedAnywhere(stmt, where));
                if (listed != null) listedNames(compare, stmt, whereAll, namesChoice, listed, listedImages, true, null);
                else if (offersNames) names(compare, stmt, whereAll, namesChoice, curated, true, null, species);
                if (CompareImages.imagedSpecies(species) > CompareImages.MAX_SPECIES) {
                    compare.setChooser(species);
                    compare.setViewAllSpecimens(CompareImages.imagedSpecimens(species));
                    return compare;
                }
                widenNames = CompareImages.widenNames(species);
            } else {   // Compare images: a few species
                query = imagedSpeciesQuery;
                startTime = new Date();
                rset = stmt.executeQuery(query);
                DBUtil.profileQuery("AdvancedSearch.compareImages count", startTime, query);
                int found = rset.next() ? rset.getInt(1) : 0;
                rset.close();
                if (listed != null) listedNames(compare, stmt, whereAll, namesChoice, listed, listedImages, false, null);
                else if (offersNames) names(compare, stmt, whereAll, namesChoice, curated, false, null, null);
                if (found > CompareImages.MAX_SPECIES) {   // a chooser, not a refusal (reviews of 18 Dec)
                    // by taxon name, as View images counts its species (CompareImages.speciesWithImages)
                    List<String[]> species = imagedByName(stmt, where, null);
                    compare.setChooser(species);
                    // what View images, all specimens, counts for this search (the same rows): the number on the
                    // chooser's button that leads there (22 Dec 2026)
                    compare.setViewAllSpecimens(CompareImages.imagedSpecimens(species));
                    return compare;
                }
            }
            if (view && listed != null) listedNames(compare, stmt, whereAll, namesChoice, listed, listedImages, one ? widen : widenAll, caste);
            else if (view && offersNames) names(compare, stmt, whereAll, namesChoice, curated, one ? widen : widenAll, caste, byCaste);
            query = "select sp.code, sp.genus, sp.species, sp.subspecies, sp.caste, sp.subcaste, sp.type_status, sp.country, image.shot_type, image.shot_number, sp.taxon_name, ia.name, image.upload_date, sp.status, sp.family"
                + rowsFrom + " left join artist ia on ia.id = image.artist " + pageWhere + " order by sp.code, image.shot_type, image.shot_number limit " + (CompareImages.MAX_IMAGES + 1);
            startTime = new Date();
            rset = stmt.executeQuery(query);
            DBUtil.profileQuery("AdvancedSearch.compareImages", startTime, query);
            int rows = 0;
            while (rset.next()) {
                if (++rows > CompareImages.MAX_IMAGES) {
                    compare.setTruncated(true);
                    compare.setReadUpTo(rset.getString(1));   // rows come by code: codes from this one on were not all read
                    break;
                }
                compare.add(rset.getString(1), rset.getString(2), rset.getString(3), rset.getString(4), rset.getString(5), rset.getString(6),
                    rset.getString(7), rset.getString(8), rset.getString(9), rset.getInt(10), rset.getString(11), rset.getString(14), rset.getString(15));
                if (compare.isBySpecimen()) compare.credit(rset.getString(1), rset.getString(9), rset.getInt(10), rset.getString(12), rset.getString(13));
            }
            if (widenNames != null && !compare.isBySpecimen()) {
                // the search's own specimens are read (above) and marked; now every imaged specimen of its species:
                // those a curator picked first, then types, so a cut at MAX_IMAGES keeps what the page shows first
                java.util.Set<String> ofSearch = new java.util.HashSet<>(compare.codes());
                rset.close();
                if (!widenNames.isEmpty()) {
                    query = "select sp.code, sp.genus, sp.species, sp.subspecies, sp.caste, sp.subcaste, sp.type_status, sp.country, image.shot_type, image.shot_number, sp.taxon_name, sp.status, sp.family"
                        + " from specimen as sp" + CompareImages.ANT_IMAGE_JOIN
                        + " where " + redFlagCriteria() + " and sp.taxon_name in (" + CompareImages.quotedNames(widenNames) + ")"
                        + " order by (sp.code in (select tp.value from taxon_prop tp where tp.prop in ('workerSpecimen', 'queenSpecimen', 'maleSpecimen'))) desc,"
                        + " (sp.type_status is null or sp.type_status = ''), sp.code, image.shot_type, image.shot_number limit " + (CompareImages.MAX_IMAGES + 1);
                    startTime = new Date();
                    rset = stmt.executeQuery(query);
                    DBUtil.profileQuery("AdvancedSearch.compareImages all AntWeb", startTime, query);
                    int more = 0;
                    while (rset.next()) {
                        if (++more > CompareImages.MAX_IMAGES) { compare.setTruncated(true); break; }
                        compare.add(rset.getString(1), rset.getString(2), rset.getString(3), rset.getString(4), rset.getString(5), rset.getString(6),
                            rset.getString(7), rset.getString(8), rset.getString(9), rset.getInt(10), rset.getString(11), rset.getString(12), rset.getString(13));
                    }
                }
                compare.setInSearch(ofSearch);
            }
            if (compare.isBySpecimen()) {   // the matched codes, imaged or not: "no image" is told from "no match"
                java.util.Set<String> matched = new java.util.HashSet<>();
                for (String[] row : distinct("sp.code", 1, pageWhere)) matched.add(row[0]);
                compare.setFoundCodes(matched);
                if (oneInSearch != null) compare.setInSearch(oneInSearch);
                points(stmt, compare, pagedFrom(pageWhere), pageWhere);
            }
            compare.setPicked(pickedSpecimens(compare.codes()));
            // red-flagged specimens are marked where the search shows them (23 Dec 2026); a search that leaves them
            // out has none to mark and is not asked
            if (!SpecimenDb.FLAG_EXCLUDE.equals(redFlagOptionUsed())) {
                java.util.Set<String> readCodes = new java.util.TreeSet<>(compare.codes());
                readCodes.addAll(compare.otherCodes());   // a column may show one of them (another view of the ant)
                compare.setRedFlagged(redFlaggedAmong(readCodes));
            }
            try {
                compare.setSuggested(Suggestion.photographerRates(connection, compare.codes()));
            } catch (SQLException e) {   // without rates the suggestion still prefers full sets and non-types
                s_log.warn("compareImages() photographer rates e:" + e);
                compare.setSuggested(null);
            }
            return compare;
        } catch (SQLException e) {
            s_log.error("compareImages() e:" + e + " query:" + query);
            throw e;
        } finally {
            DBUtil.close(stmt, rset, this, "compareImages()");
        }
    }

    /** Of these codes, the specimens a curator picked to stand for a taxon (taxon_prop workerSpecimen, queenSpecimen, maleSpecimen). */
    private java.util.Set<String> pickedSpecimens(java.util.Collection<String> codes) throws SQLException {
        java.util.Set<String> picked = new java.util.HashSet<>();
        if (codes.isEmpty()) return picked;
        StringBuilder in = new StringBuilder();
        for (int i = 0; i < codes.size(); i++) in.append(i == 0 ? "?" : ", ?");
        String query = "select distinct value from taxon_prop where prop in ('workerSpecimen', 'queenSpecimen', 'maleSpecimen') and value in (" + in + ")";
        try (java.sql.PreparedStatement ps = connection.prepareStatement(query)) {
            int i = 0;
            for (String code : codes) ps.setString(++i, code);
            try (ResultSet rset = ps.executeQuery()) {
                while (rset.next()) picked.add(rset.getString(1));
            }
        }
        return picked;
    }

    // The species of the search with a name to genus and species (the field guide has a page for each).
    private static final String NAMED_TO_SPECIES = " and sp.genus is not null and sp.genus != '' and sp.species is not null and sp.species != ''";

    /**
     * The species of the whole search, by name: {subfamily, genus, species}, at most limit (2026-12-21, the field guide
     * of a search: it covered only the species on the page of 200 specimens shown). One row a species: a species and
     * its subspecies are one. "(indet)" names come after the named species of their genus.
     */
    public List<String[]> speciesOfSearch(int limit) throws SearchException, SQLException {
        String where = getPagedWhere();
        // the species of the search by the one rule of taxonomic counts (IdentificationLevel, 23 Dec 2026): "(indet)"
        // names and names AntCat calls unidentifiable or unrecognized are not species and have no page in the guide
        String query = "select sp.subfamily, sp.genus, sp.species" + pagedFrom(where) + where + NAMED_TO_SPECIES + IdentificationLevel.speciesSql("sp")
            + " group by sp.subfamily, sp.genus, sp.species order by sp.genus, (sp.species like '(%'), sp.species, sp.subfamily"
            + " limit " + Math.max(0, limit);
        List<String[]> rows = new ArrayList<>();
        Statement stmt = null;
        ResultSet rset = null;
        try {
            stmt = connection.createStatement();
            Date startTime = new Date();
            rset = stmt.executeQuery(query);
            DBUtil.profileQuery("AdvancedSearch.speciesOfSearch", startTime, query);
            while (rset.next()) rows.add(new String[] {rset.getString(1), rset.getString(2), rset.getString(3)});
            return rows;
        } catch (SQLException e) {
            s_log.error("speciesOfSearch() e:" + e + " query:" + query);
            throw e;
        } finally {
            DBUtil.close(stmt, rset, this, "speciesOfSearch()");
        }
    }

    /** How many species speciesOfSearch would list without a limit. */
    public int countSpeciesOfSearch() throws SearchException, SQLException {
        String where = getPagedWhere();
        // counted as speciesOfSearch lists them (the same groups): a count of distinct values leaves out a species whose
        // specimens have no subfamily, which the list shows
        String query = "select count(*) from (select sp.subfamily, sp.genus, sp.species" + pagedFrom(where) + where + NAMED_TO_SPECIES + IdentificationLevel.speciesSql("sp")
            + " group by sp.subfamily, sp.genus, sp.species) species_of_search";
        Statement stmt = null;
        ResultSet rset = null;
        try {
            stmt = connection.createStatement();
            rset = stmt.executeQuery(query);
            return rset.next() ? rset.getInt(1) : 0;
        } catch (SQLException e) {
            s_log.error("countSpeciesOfSearch() e:" + e + " query:" + query);
            throw e;
        } finally {
            DBUtil.close(stmt, rset, this, "countSpeciesOfSearch()");
        }
    }

    /** {species, subspecies, morphospecies} of the search, each name once and a subspecies under its own name, as the Species list
     *  counts them, for the count line of the field guide (D-732): by the conditions of the search; a name filed with two statuses counts once, as a morphospecies,
     *  one without a status as a species, and a stored text "null" is no subspecies (SearchTally does the same). */
    public int[] countTaxaOfSearch() throws SearchException, SQLException {
        String where = getPagedWhere();
        String query = "select sum(m = 0 and ssp in ('', 'null')), sum(m = 0 and ssp not in ('', 'null')), sum(m) from (select max(coalesce(sp.status = 'morphotaxon', 0)) m,"
            + " lower(trim(sp.genus)) g, lower(trim(sp.species)) s, lower(trim(coalesce(sp.subspecies, ''))) ssp"
            + pagedFrom(where) + where + NAMED_TO_SPECIES + IdentificationLevel.speciesSql("sp") + " group by g, s, ssp) x";
        try (Statement stmt = connection.createStatement(); ResultSet rset = stmt.executeQuery(query)) {
            return rset.next() ? new int[] {rset.getInt(1), rset.getInt(2), rset.getInt(3)} : new int[3];
        }
    }

    /** The longest the grouped count of a list by genus or subfamily may run, in milliseconds: after that the list is
     *  counted from the specimens the result holds, and says that its counts are incomplete, as before. */
    public static final int TAXON_COUNTS_MAX_MS = 8000;

    /** The same for an administrator, whose searches had no limit of specimens before (a page is given up by
     *  Cloudflare after 100 seconds). */
    public static final int TAXON_COUNTS_MAX_MS_ADMIN = 60000;

    /**
     * The specimens of the WHOLE search by genus (or subfamily) and country, counted by the database in one grouped
     * query: the rows of the lists by genus and subfamily of a search with more specimens than a result holds
     * (SearchAction.getSpecimenSearchLimit; final review of the search tools, 24 Dec 2026: such a list was counted
     * from the first 50,000 specimens). Specimens, specimens with an image of the ant (CompareImages.ANT_IMAGE, as
     * TaxonTable.antImaged) and type specimen records (TypeStatus.sqlCounted, as TaxonTable.countedType). The same conditions as the
     * search itself and its paged views (getPagedWhere).
     */
    public TaxonTable.Whole taxonCounts(String rank) throws SearchException, SQLException {
        return taxonCounts(rank, 0);
    }

    /** maxMs: the query is stopped by the database after that time (0: no limit) and a SQLException is thrown. */
    public TaxonTable.Whole taxonCounts(String rank, int maxMs) throws SearchException, SQLException {
        boolean bySubfamily = "subfamily".equals(rank);
        String where = getPagedWhere();
        String groups = "sp.family, sp.subfamily" + (bySubfamily ? "" : ", sp.genus") + ", sp.country";
        // two queries, as in tally: the specimens and types, then the specimens with an image
        long end = System.currentTimeMillis() + maxMs;
        String names = "sp.family, sp.subfamily, " + (bySubfamily ? "''" : "sp.genus") + ", sp.country, ";
        String query = "select " + hint(maxMs, end) + names + "count(*), 0,"
            + " count(case when sp.type_status is not null and sp.type_status <> '' and " + TypeStatus.sqlCounted("sp") + " then 1 end)"
            + pagedFrom(where) + where + " group by " + groups;
        TaxonTable.Whole whole = new TaxonTable.Whole(bySubfamily ? "subfamily" : "genus");
        Statement stmt = null;
        ResultSet rset = null;
        try {
            stmt = connection.createStatement();
            Date startTime = new Date();
            rset = stmt.executeQuery(query);
            DBUtil.profileQuery("AdvancedSearch.taxonCounts", startTime, query);
            while (rset.next()) whole.add(rset.getString(1), rset.getString(2), rset.getString(3), rset.getString(4), rset.getInt(5), rset.getInt(6), rset.getInt(7));
            rset.close();
            query = "select " + hint(maxMs, end) + names + "count(distinct sp.code)" + pagedFrom(where) + IMAGED_JOIN + where + " group by " + groups;
            startTime = new Date();
            rset = stmt.executeQuery(query);
            DBUtil.profileQuery("AdvancedSearch.taxonCounts imaged", startTime, query);
            while (rset.next()) whole.add(rset.getString(1), rset.getString(2), rset.getString(3), rset.getString(4), 0, rset.getInt(5), 0);
            return whole;
        } catch (SQLException e) {
            s_log.warn("taxonCounts() e:" + e + " query:" + query);
            throw e;
        } finally {
            DBUtil.close(stmt, rset, this, "taxonCounts()");
        }
    }

    /** The tally of the WHOLE search by the one rule of taxonomic counts, counted by the database (tally): what a
     *  list by genus says about other families and names that are not genera, for a search above the limit. */
    private SearchTally tallyOfSearch(int maxMs) throws SearchException, SQLException {
        String where = getPagedWhere();
        Statement stmt = null;
        try {
            stmt = connection.createStatement();
            return tally(stmt, where, maxMs);
        } finally {
            DBUtil.close(stmt, null, this, "tallyOfSearch()");
        }
    }

    /**
     * Number of specimens the search finds that have an image of the ant (ImageCounts.antImageSql: a label image
     * alone is no image of the specimen), for the count line of the paged list: "4,565 specimens · 183 with images".
     * Only one part of that line, so never a reason to fail or to wait: stopped by the database after maxMs
     * milliseconds, and -1 (not known: the line then gives the number of the rows shown) when stopped or failed.
     */
    public int countPagedImaged(int maxMs) throws SearchException {
        String where = getPagedWhere();
        String query = "select /*+ MAX_EXECUTION_TIME(" + maxMs + ") */ count(*)" + pagedFrom(where) + where + pagedImagedSql();
        Statement stmt = null;
        ResultSet rset = null;
        try {
            stmt = connection.createStatement();
            Date startTime = new Date();
            rset = stmt.executeQuery(query);
            DBUtil.profileQuery("AdvancedSearch.countPagedImaged", startTime, query);
            return rset.next() ? rset.getInt(1) : -1;
        } catch (SQLException e) {
            s_log.warn("countPagedImaged() not known e:" + e + " query:" + query);
            return -1;
        } finally {
            DBUtil.close(stmt, rset, this, "countPagedImaged()");
        }
    }

    /** The longest the count of the specimens with images may hold up the list of specimens, in milliseconds. */
    public static final int IMAGED_COUNT_MAX_MS = 4000;

    /** The clause of "has an image of the ant" on the paged list's specimen (the one Images only uses). */
    public static String pagedImagedSql() {
        return " and exists (select 1 from image where image.image_of_id = sp.code and " + CompareImages.ANT_IMAGE + ")";
    }

    /**
     * The numbers of a list by genus or subfamily over the whole search, complete or not at all: taxonCounts and, for
     * a list by genus, the tally of its second line, in maxMs milliseconds TOGETHER (code review of pull request 533:
     * each had its own 8 seconds). When the time is up, or a query fails, a SQLException: the caller then shows the
     * list as counted from the specimens held, every number of it, with the sentence that it is incomplete.
     */
    public TaxonTable.Whole wholeSearch(String rank, int maxMs) throws SearchException, SQLException {
        long end = System.currentTimeMillis() + maxMs;
        if (maxMs < 1) throw new SQLException("wholeSearch() no time");
        TaxonTable.Whole whole = taxonCounts(rank, maxMs);
        if ("genus".equals(rank)) {
            long left = end - System.currentTimeMillis();
            if (left < 1) throw new SQLException("wholeSearch() the time of " + maxMs + " ms is used up");
            whole.tally = tallyOfSearch((int) left);
        }
        return whole;
    }

    /** Number of specimens the search finds (the paged list's total). */
    public int countPaged() throws SearchException, SQLException {
        String where = getPagedWhere();
        String query = "select count(*)" + pagedFrom(where) + where;
        Statement stmt = null;
        ResultSet rset = null;
        try {
            stmt = connection.createStatement();
            Date startTime = new Date();
            rset = stmt.executeQuery(query);
            DBUtil.profileQuery("AdvancedSearch.countPaged", startTime, query);
            return rset.next() ? rset.getInt(1) : 0;
        } catch (SQLException e) {
            s_log.error("countPaged() e:" + e + " query:" + query);
            throw e;
        } finally {
            DBUtil.close(stmt, rset, this, "countPaged()");
        }
    }

    // The ant_group join only when the query uses it (the left join on its key never changes the rows).
    // ------------------------------------------------------------------------------------ red-flagged specimens
    // Brian Fisher, 30 Oct 2026: "A red-flagged specimen never counts, in any view, on any list." 23 Dec 2026, 09:54:
    // "the new search page leaves out red-flagged specimens by default, in every view, count, suggestion number, map
    // and download ... When some are left out, say so in one line with a link ... When shown, each row is marked as
    // red-flagged. A pasted list of specimen codes always shows every code, with red-flagged ones marked."
    // One rule for every query of the search: redFlagCriteria(), the condition of SpecimenDb.getFlagCriteria for the
    // option the search runs with (redFlagOptionUsed). The forms send the option (the classic form's list; the search
    // page's hidden field, FieldValues.FORM_RED_FLAG); a link without one (a place's or an upload report's) runs as
    // it did. Tests: RedFlagDefaultDbTest, tests/unit/test_red_flag_default.py.

    /** The specimen code box holds a list of codes to show: two or more entries, not "is none of" (the list the
     *  Searched line calls "Specimen code is one of N codes", AdvancedSearchAction.addCodes). */
    public static boolean isSpecimenCodeList(String specimenCode, String specimenCodeSearchType) {
        if (specimenCode == null || isNegative(specimenCodeSearchType)) return false;
        return searchEntries("sp.code", specimenCode).size() >= 2;
    }

    public boolean isSpecimenCodeList() {
        return isSpecimenCodeList(specimenCode, specimenCodeSearchType);
    }

    /**
     * The red flag option a search runs with: the one asked for (exclude, include, only; none: as include), except
     * that a list of specimen codes always shows every code, so "exclude" is not applied to it ("only" still is).
     */
    public static String redFlagOptionUsed(String option, String specimenCode, String specimenCodeSearchType) {
        if (SpecimenDb.FLAG_ONLY.equals(option)) return option;
        if (isSpecimenCodeList(specimenCode, specimenCodeSearchType)) return SpecimenDb.FLAG_INCLUDE;
        return option;
    }

    public String redFlagOptionUsed() {
        return redFlagOptionUsed(getRedFlagOption(), specimenCode, specimenCodeSearchType);
    }

    /** The red flag condition of every query of this search (the specimen's flag column, no alias). */
    String redFlagCriteria() {
        return SpecimenDb.getFlagCriteria(redFlagOptionUsed());
    }

    /**
     * The red-flagged specimens this search leaves out: those that meet every other criterion (Images only and
     * ticked names too), counted exactly with one more query, the search's own with "is red-flagged"
     * (SpecimenDb.redFlagged) in place of "is not". 0, without a query, when the search leaves none out (they are
     * shown, or it is a list of specimen codes). Costs about what the search's own count costs.
     */
    public int countRedFlaggedNotShown() throws SearchException, SQLException {
        if (!SpecimenDb.FLAG_EXCLUDE.equals(redFlagOptionUsed())) return 0;
        String where = getPagedWhere();
        String leftOut = " where " + redFlagCriteria();
        if (!where.startsWith(leftOut)) return 0;   // never: buildWhere starts with the condition
        where = " where (" + SpecimenDb.redFlagged(null) + ")" + where.substring(leftOut.length());
        String query = "select count(*)" + pagedFrom(where) + where;
        Statement stmt = null;
        ResultSet rset = null;
        try {
            stmt = connection.createStatement();
            Date startTime = new Date();
            rset = stmt.executeQuery(query);
            DBUtil.profileQuery("AdvancedSearch.countRedFlaggedNotShown", startTime, query);
            return rset.next() ? rset.getInt(1) : 0;
        } catch (SQLException e) {
            s_log.error("countRedFlaggedNotShown() e:" + e + " query:" + query);
            throw e;
        } finally {
            DBUtil.close(stmt, rset, this, "countRedFlaggedNotShown()");
        }
    }

    /** Of these codes, the red-flagged specimens (SpecimenDb.redFlagged): the ones a view marks. */
    public java.util.Set<String> redFlaggedAmong(java.util.Collection<String> codes) throws SQLException {
        java.util.Set<String> red = new java.util.HashSet<>();
        if (codes == null || codes.isEmpty()) return red;
        StringBuilder in = new StringBuilder();
        for (int i = 0; i < codes.size(); i++) in.append(i == 0 ? "?" : ", ?");
        String query = "select code from specimen where " + SpecimenDb.redFlagged(null) + " and code in (" + in + ")";
        try (java.sql.PreparedStatement ps = connection.prepareStatement(query)) {
            int i = 0;
            for (String code : codes) ps.setString(++i, code);
            try (ResultSet rset = ps.executeQuery()) {
                while (rset.next()) red.add(rset.getString(1));
            }
        }
        return red;
    }

    private static String pagedFrom(String uses) {
        return uses.contains("ant_group") ? PAGED_FROM : " from specimen as sp ";
    }

    private static final String IMAGE_COUNT = "(select count(*) from image where image.image_of_id = sp.code)";
    /** The specimen's label images (2026-10-27: rows show "N Images + label", ImageCounts). */
    private static final String LABEL_COUNT = "(select count(*) from image where image.image_of_id = sp.code and lower(trim(image.shot_type)) = 'l')";

    /**
     * The order of the specimen list for a sort of the Sort by box: SearchPaging.orderBy, and for "Pasted order" the
     * place of each code in the pasted list (its first place, when pasted twice), the arrow turning it round. Codes
     * are compared as the column compares them, without case. A search that is not a list of codes: by taxon name.
     */
    public String pageOrder(String sortBy, String sortOrder) {
        if (!SearchPaging.PASTED.equals(sortBy)) return SearchPaging.orderBy(sortBy, sortOrder);
        if (!isSpecimenCodeList()) return SearchPaging.orderBy("taxonname", sortOrder);
        StringBuilder field = new StringBuilder("field(sp.code");
        for (String code : CompareImages.distinctCodes(searchEntries("sp.code", specimenCode))) field.append(", ").append(DBUtil.sqlLiteral(code));
        field.append(")");
        // 0: a code that is not in the list as pasted; none today (a list is matched exactly), last if there ever is one
        return field + " = 0, " + field + ("down".equals(sortOrder) ? " desc" : "") + ", sp.code";
    }

    /**
     * One page of specimens, in the order given (pageOrder), limit rows from offset. Two
     * queries: the page's codes (a narrow sort, fast even deep in the list), then their rows.
     */
    public ArrayList<ResultItem> getPage(String orderBy, int limit, int offset) throws SearchException, SQLException {
        String where = getPagedWhere();
        String codeQuery = "select sp.code" + (orderBy.contains("imagecount") ? ", " + IMAGE_COUNT + " as imagecount" : "")
            + pagedFrom(where + orderBy) + where
            + " order by " + orderBy
            + " limit " + Math.max(0, limit) + " offset " + Math.max(0, offset);
        ArrayList<String> codes = new ArrayList<>();
        Statement stmt = null;
        ResultSet rset = null;
        String query = codeQuery;
        try {
            stmt = connection.createStatement();
            Date startTime = new Date();
            rset = stmt.executeQuery(codeQuery);
            DBUtil.profileQuery("AdvancedSearch.getPage codes", startTime, codeQuery);
            while (rset.next()) codes.add(rset.getString(1));
            DBUtil.close(stmt, rset, this, "getPage()");
            stmt = null;
            rset = null;
            if (codes.isEmpty()) return new ArrayList<>();

            StringBuilder in = new StringBuilder();
            for (String code : codes) {
                if (in.length() > 0) in.append(", ");
                in.append("'").append(code.replace("\\", "\\\\").replace("'", "''")).append("'");
            }
            query = "select " + FIELD_LIST + ", " + IMAGE_COUNT + " as imagecount, " + LABEL_COUNT + " as labelcount"
                + ", (" + SpecimenDb.redFlagged("sp") + ") as redflagged"   // the row is marked when a search shows it (23 Dec 2026)
                + PAGED_FROM + " where sp.code in (" + in + ")";
            s_query = codeQuery;
            stmt = connection.createStatement();
            startTime = new Date();
            rset = stmt.executeQuery(query);
            DBUtil.profileQuery("AdvancedSearch.getPage rows", startTime, query);
            ArrayList<ResultItem> rows = getListFromRset(GenericSearch.ADVANCED, rset, null, query);
            // Back in the order of the codes.
            java.util.HashMap<String, Integer> position = new java.util.HashMap<>();
            for (int i = 0; i < codes.size(); i++) position.put(codes.get(i), i);
            rows.sort(java.util.Comparator.comparingInt(r -> position.getOrDefault(r.getCode(), Integer.MAX_VALUE)));
            return rows;
        } catch (SQLException e) {
            s_log.error("getPage() e:" + e + " query:" + query);
            throw e;
        } finally {
            DBUtil.close(stmt, rset, this, "getPage()");
        }
    }

    public static String getQuery() {
      return s_query;
    }
    
    /** The order of the specimen rows (always the same, see createInitialResults). */
    static final String SPECIMEN_ORDER = " sp.code";
    
/*
remove as...
group by all select fields except count
remove taxon entirely
add status to specimen
*/
    
    public void setResults() throws SearchException, SQLException {
        //  first do a big search getting images, types, and the validity
        //  then for the invalid ones - do another search to get the valid names
        //  put all of these in an array
        //  then filter out the ones that aren't in the project, if there is one
        //  the result classes will figure out how to deal with the image only
        //  searches and type only searches

        Date startDate = new Date();
        
        ArrayList<ResultItem> initialResults = createInitialResults();

        Date now = new Date();
        //A.log("setResults() took:" + (now.getTime() - startDate.getTime()) + " size:" + initialResults.size());
        startDate = now;
        this.results = initialResults;
    }

    public String getFamily() {
        return family;
    }
    public void setFamily(String family) {
        this.family = family;
    }
    public String getFamilySearchType() {
        return familySearchType;
    }
    public void setFamilySearchType(String familySearchType) {
        this.familySearchType = familySearchType;
    }
        
    /** The blank first option of the classic form's subfamily and genus lists is sent as "none": no choice, whatever
     *  its case ("None" was searched as a name until 23 Dec 2026). Also AdvancedSearchAction.isEmptyChoice. */
    public static boolean isNoChoice(String value) {
        return value != null && "none".equalsIgnoreCase(value.trim());
    }

    public String getSubfamily() {
        return subfamily;
    }
    public void setSubfamily(String subfamily) {
        this.subfamily = subfamily;
    }
    public String getSubfamilySearchType() {
        return subfamilySearchType;
    }
    public void setSubfamilySearchType(String subfamilySearchType) {
        this.subfamilySearchType = subfamilySearchType;
    }
    
    public String getGenus() {
        return this.genus;
    }
    public void setGenus(String genus) {
        this.genus = genus;
    }
    public String getGenusSearchType() {
        return this.genusSearchType;
    }
    public void setGenusSearchType(String genusSearchType) {
        this.genusSearchType = genusSearchType;
    }
    
    public String getSpecies() {
        return this.species;
    }
    public void setSpecies(String species) {
        this.species = species;
    }
    public String getSpeciesSearchType() {
        return this.speciesSearchType;
    }
    public void setSpeciesSearchType(String speciesSearchType) {
        this.speciesSearchType = speciesSearchType;
    }
    
    public String getSubspecies() {
        return this.subspecies;
    }
    public void setSubspecies(String subspecies) {
        this.subspecies = subspecies;
    }
    public String getSubspeciesSearchType() {
        return this.subspeciesSearchType;
    }
    public void setSubspeciesSearchType(String subspeciesSearchType) {
        this.subspeciesSearchType = subspeciesSearchType;
    }
        
    public String getLifeStage() {
        return lifeStage;
    }
    public void setLifeStage(String lifeStage) {
        this.lifeStage = lifeStage;
    }
    public String getLifeStageSearchType() {
        return lifeStageSearchType;
    }
    public void setLifeStageSearchType(String lifeStageSearchType) {
        this.lifeStageSearchType = lifeStageSearchType;
    }        
    public String getCaste() {
        return caste;
    }
    public void setCaste(String caste) {
        //A.log("AdvancedSearch.setSubcaste() caste:" + caste);
        this.caste = caste;
    }
    public String getCasteSearchType() {
        return casteSearchType;
    }
    public void setCasteSearchType(String casteSearchType) {
        this.casteSearchType = casteSearchType;
    }
    public String getSubcaste() {
        return subcaste;
    }
    public void setSubcaste(String subcaste) {
        //A.log("AdvancedSearch.setSubcaste() subcaste:" + subcaste);
        //AntwebUtil.logShortStackTrace();
        this.subcaste = subcaste;
    }
    public String getSubcasteSearchType() {
        return subcasteSearchType;
    }
    public void setSubcasteSearchType(String subcasteSearchType) {
        this.subcasteSearchType = subcasteSearchType;
    }
        
    public String getMedium() {
        return medium;
    }
    public void setMedium(String medium) {
      /*
    2023-01-11T18:49:51,936 WARN http-nio-8080-exec-6 org.calacademy.antweb.util.AntwebUtil - warnStackTrace() trace:org.calacademy.antweb.util.StackTraceException
	at org.calacademy.antweb.search.AdvancedSearch.setMedium(AdvancedSearch.java:553)
	at org.calacademy.antweb.search.AdvancedSearchAction.getSearchResults(AdvancedSearchAction.java:319)
	at org.calacademy.antweb.search.AdvancedSearchAction.getSearchResults(AdvancedSearchAction.java:217)
	at org.calacademy.antweb.search.SearchAction.doAdvancedSearch(SearchAction.java:174)
	at org.calacademy.antweb.search.SearchAction.advancedSearch(SearchAction.java:137)
    */
        this.medium = medium;
    }
    public String getMediumSearchType() {
        return mediumSearchType;
    }
    public void setMediumSearchType(String mediumSearchType) {
        this.mediumSearchType = mediumSearchType;
    }
         
    public String getSpecimenNotes() {
        return specimenNotes;
    }
    public void setSpecimenNotes(String specimenNotes) {
        // s_log.warn("setSpecimenNotes:" + specimenNotes);    
        this.specimenNotes = specimenNotes;
    }
    public String getSpecimenNotesSearchType() {
        return specimenNotesSearchType;
    }
    public void setSpecimenNotesSearchType(String specimenNotesSearchType) {
        this.specimenNotesSearchType = specimenNotesSearchType;
    }
     
    public String getDnaExtractionNotes() {
        return dnaExtractionNotes;
    }
    public void setDnaExtractionNotes(String dnaExtractionNotes) {
        // s_log.warn("setdnaExtractionNotes:" + dnaExtractionNotes);    
        this.dnaExtractionNotes = dnaExtractionNotes;
    }
    public String getDnaExtractionNotesSearchType() {
        return dnaExtractionNotesSearchType;
    }
    public void setDnaExtractionNotesSearchType(String dnaExtractionNotesSearchType) {
        this.dnaExtractionNotesSearchType = dnaExtractionNotesSearchType;
    }
                
    public String getAdm2() {
        return this.adm2;
    }
    public void setAdm2(String adm2)
    {
        this.adm2 = adm2;
       // AntwebUtil.logShortStackTrace();
    }
    public String getAdm2SearchType() {
        return this.adm2SearchType;
    }
    public void setAdm2SearchType(String adm2SearchType) {
        this.adm2SearchType = adm2SearchType;
    }

    public String getHabitat() {
        return habitat;
    }
    public void setHabitat(String string) {
        habitat = string;
    }    
    public String getHabitatSearchType() {
        return habitatSearchType;
    }
    public void setHabitatSearchType(String habitatSearchType) {
        this.habitatSearchType = habitatSearchType;
    }
    
    public String getLocalityName() {
        return this.localityName;
    }
    public void setLocalityName(String localityName) {
        this.localityName = localityName;
    }  
    public String getLocalityNameSearchType() {
        return this.localityNameSearchType;
    }
    public void setLocalityNameSearchType(String localityNameSearchType) {
        this.localityNameSearchType = localityNameSearchType;
    }

    public String getLocatedAt() {
        return locatedAt;
    }
    public void setLocatedAt(String locatedAt) {
        this.locatedAt = locatedAt;
    }    
    public String getLocatedAtSearchType() {
        return locatedAtSearchType;
    }
    public void setLocatedAtSearchType(String locatedAtSearchType) {
        this.locatedAtSearchType = locatedAtSearchType;
    }


    public String getLocalityCode() {
        return this.localityCode;
    }
    public String getPlaces() {
        return places;
    }
    public void setPlaces(String places) {
        this.places = places;
    }

    /** Most place names one search takes (the box of place names). */
    public static final int MAX_PLACES = 200;

    /**
     * The names in the box of place names (Brian Fisher, 2026-12-11: "paste a series of adm1s? like Marin, Sonoma, or a
     * couple of countries"): one per line, or separated by commas, semicolons or tabs; trimmed, each once (whatever its
     * case), at most MAX_PLACES. Unit-tested (PlaceListSearchTest).
     */
    public static java.util.List<String> placeNames(String text) {
        java.util.List<String> out = new java.util.ArrayList<>();
        if (text == null) return out;
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (String part : text.split("[\\r\\n,;\\t]+")) {
            String name = part.trim();
            if (name.isEmpty() || !seen.add(name.toLowerCase(java.util.Locale.ROOT))) continue;
            out.add(name);
            if (out.size() >= MAX_PLACES) break;
        }
        return out;
    }

    public String getRegion() { return region; }
    public void setRegion(String region) { this.region = region; }
    public String getSubregion() { return subregion; }
    public void setSubregion(String subregion) { this.subregion = subregion; }
    public String getListProject() { return listProject; }
    public void setListProject(String listProject) { this.listProject = listProject; }

    /** This search's region or subregion condition; null when neither is given, or a country is (the narrower place:
     *  a country page's link names its subregion too, and an old link must not come back empty). */
    public String placeWhere() {
        if (country != null && !country.trim().isEmpty()) return null;
        return regionCondition(region, subregion);
    }

    /** This search's project condition (projectCondition), or null. */
    public String projectWhere() {
        return projectCondition(listProject);
    }

    /**
     * The specimens collected in a region or subregion, as its page counts them (Geolocale.regionCountriesSql, Brian
     * Fisher 2026-10-20): those of its valid countries, an island by specimen.island_country, any other country by
     * specimen.country. A subregion's countries are those whose parent it is; a region's those of its subregions. The
     * subregion, when given, is used alone (it is the narrower place). null when both are empty. The search adds no
     * status or list condition: the link says "every record, under any name".
     */
    public static String regionCondition(String region, String subregion) {
        String parents;
        if (subregion != null && !subregion.trim().isEmpty()) {
            parents = "(" + DBUtil.sqlLiteral(subregion.trim()) + ")";
        } else if (region != null && !region.trim().isEmpty()) {
            parents = "(select sr.name from geolocale sr where sr.georank = 'subregion' and sr.parent = " + DBUtil.sqlLiteral(region.trim()) + ")";
        } else {
            return null;
        }
        String countries = "select c.name from geolocale c where c.georank = 'country' and c.is_valid = 1 and coalesce(c.is_island, 0) = ";
        return "(sp.country in (" + countries + "0 and c.parent in " + parents + ")"
            + " or sp.island_country in (" + countries + "1 and c.parent in " + parents + "))";
    }

    /**
     * The specimens of a project, as its page counts them ("Specimens, collected anywhere, of the species and
     * subspecies on this project's list"; PlaceTotals.listSpecimensFrom): filed under a name on the list, or under a
     * name AntCat no longer uses whose current valid name is on the list (not for the AntCat list, which holds every
     * name itself). null (no condition) for all of AntWeb, an empty value and anything that is not a project name.
     */
    public static String projectCondition(String project) {
        if (project == null) return null;
        String name = project.trim().toLowerCase(java.util.Locale.ROOT);
        if (!name.matches("[a-z0-9_]{1,60}") || Project.ALLANTWEBANTS.equals(name) || "default".equals(name)) return null;
        String key = DBUtil.sqlLiteral(name);
        String onList = "sp.taxon_name in (select pt.taxon_name from proj_taxon pt where pt.project_name = " + key + ")";
        if (Project.WORLDANTS.equals(name)) return "(" + onList + ")";
        return "(" + onList + " or sp.taxon_name in (select st.taxon_name from proj_taxon pt join taxon st on st.current_valid_name = pt.taxon_name"
            + " where pt.project_name = " + key + " and " + org.calacademy.antweb.home.PlaceTotals.renamedCondition("st") + "))";
    }

    /** The condition of the box of place names: each name as country, island country, adm1 or adm2; null when empty. */
    public static String placesCondition(String text) {
        // a former place (a province of Madagascar) is searched as itself and as its current places (2026-12-14)
        // an entry written with its kind ("country:Georgia", 2026-12-21) is searched as that kind only
        java.util.List<String> plain = new java.util.ArrayList<>();
        java.util.List<String> exact = new java.util.ArrayList<>();
        for (String entry : placeNames(text)) {
            String[] q = qualifiedPlace(entry);
            if (q == null) { plain.add(entry); continue; }
            String name = "'" + placeQuoted(q[1]) + "'";
            if ("country".equals(q[0])) exact.add("sp.country = " + name + " or sp.island_country = " + name);
            else if (q[2] == null) exact.add("sp." + q[0] + " = " + name);
            else exact.add("(sp." + q[0] + " = " + name + " and (sp.country = '" + placeQuoted(q[2]) + "' or sp.island_country = '" + placeQuoted(q[2]) + "'))");
        }
        java.util.List<String> names = FormerPlaces.expand(plain);
        if (names.isEmpty() && exact.isEmpty()) return null;
        StringBuilder in = new StringBuilder();
        for (String n : names) {
            if (in.length() > 0) in.append(',');
            in.append('\'').append(placeQuoted(n)).append('\'');
        }
        String list = "(" + in + ")";
        String all = names.isEmpty() ? "" : "sp.country in " + list + " or sp.island_country in " + list + " or sp.adm1 in " + list
            + " or sp.adm2 in " + list;
        for (String e : exact) all += (all.isEmpty() ? "" : " or ") + e;
        return "(" + all + ")";
    }

    private static String placeQuoted(String name) {
        return name.replace("\\", "\\\\").replace("'", "''");
    }

    private static final java.util.regex.Pattern QUALIFIED_PLACE =
        java.util.regex.Pattern.compile("(?i)^(country|adm1|adm2)\\s*:\\s*(.+?)(?:\\s+\\(([^()]+)\\))?$");

    /**
     * An entry of the box of place names written with its kind, for a name that two kinds of place share (2026-12-21:
     * "Georgia" is a country and a state of the United States): "country:Georgia", "adm1:Georgia",
     * "adm1:Georgia (United States)" (the adm1 of that country only), "adm2:Marin". Returns {kind, name, country or
     * null}, or null for a plain name. A country's own name keeps its brackets ("country:Korea (South)" has no parent).
     */
    public static String[] qualifiedPlace(String entry) {
        if (entry == null) return null;
        java.util.regex.Matcher m = QUALIFIED_PLACE.matcher(entry.trim());
        if (!m.matches()) return null;
        String kind = m.group(1).toLowerCase(java.util.Locale.ROOT);
        if ("country".equals(kind)) return new String[] {kind, entry.trim().substring(entry.trim().indexOf(':') + 1).trim(), null};
        return new String[] {kind, m.group(2).trim(), m.group(3) == null ? null : m.group(3).trim()};
    }

    /** An entry as the results page names it: "Georgia (country)", "Georgia (adm1, United States)"; a plain name as it is. */
    public static String placeLabel(String entry) {
        String[] q = qualifiedPlace(entry);
        if (q == null) return entry;
        return q[1] + " (" + q[0] + (q[2] == null ? "" : ", " + q[2]) + ")";
    }

    public void setLocalityCode(String localityCode) {
        this.localityCode = localityCode;
    }  
    public String getLocalityCodeSearchType() {
        return localityCodeSearchType;
    }
    public void setLocalityCodeSearchType(String localityCodeSearchType) {
        this.localityCodeSearchType = localityCodeSearchType;
    }


    public String getCollectionCode() {
        return this.collectionCode;
    }
    public void setCollectionCode(String collectionCode) {
        this.collectionCode = collectionCode;
    }
    public String getCollectionCodeSearchType() {
        return this.collectionCodeSearchType;
    }
    public void setCollectionCodeSearchType(String collectionCodeSearchType) {
        this.collectionCodeSearchType = collectionCodeSearchType;
    }

    public String getCollectedBy() {
        return collectedBy;
    }
    public void setCollectedBy(String string) { 
        collectedBy = string;
    }
    public String getCollectedBySearchType() {
        return this.collectedBySearchType;
    }
    public void setCollectedBySearchType(String collectedBySearchType) {
        this.collectedBySearchType = collectedBySearchType;
    }

    public String getMuseumCode() {
        return museumCode;
    }
    public void setMuseumCode(String museumCode) { 
        this.museumCode = museumCode;
    }
    public String getMuseumCodeSearchType() {
        return this.museumCodeSearchType;
    }
    public void setMuseumCodeSearchType(String museumCodeSearchType) {
        this.museumCodeSearchType = museumCodeSearchType;
    }

    public String getSpecimenCode() {
        return this.specimenCode;
    }
    public void setSpecimenCode(String specimenCode) {
        this.specimenCode = specimenCode;
    }
    public String getSpecimenCodeSearchType() {
        return this.specimenCodeSearchType;
    }
    public void setSpecimenCodeSearchType(String specimenCodeSearchType) {
        this.specimenCodeSearchType = specimenCodeSearchType;
    }    
    
    public String getMethod() {
        return method;
    }
    public void setMethod(String string) {
        method = string;
    }
    public String getMethodSearchType() {
        return methodSearchType;
    }
    public void setMethodSearchType(String methodSearchType) {
        this.methodSearchType = methodSearchType;
    }

	public String getMicrohabitat() {
		return microhabitat;
	}
	public void setMicrohabitat(String microhabitat) {
		this.microhabitat = microhabitat;
	}

    public String getMicrohabitatSearchType() {
        return microhabitatSearchType;
    }
    public void setMicrohabitatSearchType(String microhabitatSearchType) {
        this.microhabitatSearchType = microhabitatSearchType;
    }
    
    public String getCountry() {
        return this.country;
    }
    public void setCountry(String country) {
        this.country = country;
    }

    public String getBioregion() {
        return this.bioregion;
    }
    public void setBioregion(String bioregion) {
        this.bioregion = bioregion;
    }
    
    public String getadm1() {
        return this.adm1;
    }
    public void setAdm1(String adm1) {
        this.adm1 = adm1;
    }

    public String getTypeDesignation() {
        return this.typeDesignation;
    }
    public void setTypeDesignation(String typeDesignation) {
        this.typeDesignation = typeDesignation;
    }
    public String getTypeOf() {
        return this.typeOf;
    }
    public String getTypeCategory() {
        return this.typeCategory;
    }
    public void setTypeCategory(String typeCategory) {
        this.typeCategory = typeCategory;
    }
    public void setTypeOf(String typeOf) {
        this.typeOf = typeOf;
    }

    public String getOwnedBy() {
        return ownedBy;
    }
    public void setOwnedBy(String string) {
        ownedBy = string;
    }
    public String getOwnedBySearchType() {
        return ownedBySearchType;
    }
    public void setOwnedBySearchType(String ownedBySearchType) {
        this.ownedBySearchType = ownedBySearchType;
    }    

	public String getDeterminedBy() {
		return determinedBy;
	}	
	public void setDeterminedBy(String determinedBy) {	
		this.determinedBy = determinedBy;
	}

	public String getDateCollectedStart() {
		return dateCollectedStart;
	}
	public void setDateCollectedStart(String dateCollectedStart) {
		this.dateCollectedStart = dateCollectedStart;
	}
   	
	public String getGroupName() {
	    return this.groupName;
	}
	public void setGroupName(String groupName) {
        //A.log("AdvancedSearch.getGroupName() groupName:" + groupName);	
	    this.groupName = groupName;
	}
		
       
	public String getValidNames() {
	    return this.validNames;
	}
	public void setValidNames(String validNames) {
  	    this.validNames = validNames;
	}

	public String getStatusSet() {
	    return this.statusSet;
	}
	public void setStatusSet(String statusSet) {
  	    this.statusSet = statusSet;
	}

	public String getElevation() {
        return this.elevation;	
	}
	public void setElevation(String elevation) {
	    this.elevation = elevation;
	}
	public String getElevationSearchType() {
	    return this.elevationSearchType;
	}
	public void setElevationSearchType(String elevationSearchType) {
	    this.elevationSearchType = elevationSearchType;
	}    

	public String getDateCollected() {
	    return this.dateCollected;
	}
	public void setDateCollected(String dateCollected) {
	    this.dateCollected = dateCollected;
	}
	public String getDateCollectedSearchType() {
	    return this.dateCollectedSearchType;
	}
	public void setDateCollectedSearchType(String dateCollectedSearchType) {
	    this.dateCollectedSearchType = dateCollectedSearchType;
	}
	
	public String getCreated() {
	    return this.created;
	}
	public void setCreated(String created) {
	    this.created = created;
	}	    	    
	public String getCreatedSearchType() {
	    return this.createdSearchType;
	}
	public void setCreatedSearchType(String createdSearchType) {
	    this.createdSearchType = createdSearchType;
	}
	
	public int getUploadId() {
	  return uploadId;
	} 
	public void setUploadId(int uploadId) {
	  this.uploadId = uploadId;
	}

    boolean ignoreInsufficientCriteria = false;
    public boolean isIgnoreInsufficientCriteria() {
      return ignoreInsufficientCriteria;
    }
    public void setIsIgnoreInsufficientCriteria(boolean ignoreInsufficientCriteria) {
      this.ignoreInsufficientCriteria = ignoreInsufficientCriteria;
    }

    private String imagesOnly = null;
    /** Specimens without coordinates, as every map reads them (MapCounts.located: a 0 is none). */
    static final String NO_COORDINATES = "sp.decimal_latitude is null or sp.decimal_longitude is null or sp.decimal_latitude = 0 or sp.decimal_longitude = 0";
    private boolean withoutCoordinates = false;
    /** coordinates=none in the address: only specimens without coordinates; any other value: no criterion. */
    public void setCoordinates(String coordinates) {
        withoutCoordinates = isWithoutCoordinates(coordinates);
    }
    public static boolean isWithoutCoordinates(String coordinates) {
        return coordinates != null && "none".equalsIgnoreCase(coordinates.trim());
    }

    private String redFlagOption = null;

    public String getImagesOnly() {
        return this.imagesOnly;
    }
    public void setImagesOnly(String imagesOnly) {
        this.imagesOnly = imagesOnly;
    }

    public String getRedFlagOption() {
        return this.redFlagOption;
    }
    public void setRedFlagOption(String redFlagOption) {
        //A.log("setRedFlagOption() redFlagOption:" + redFlagOption);
        this.redFlagOption = redFlagOption;
    }

    

    // View images, the fourth column (Brian Fisher 19 Dec): each specimen's place, and the places its species is known
    // from (every georeferenced specimen of the species, rounded to 0.01 degree, each place once; capped at
    // CompareImages.MAX_SPECIES_POINTS for the page). A failure leaves the maps empty, never the images.
    private void points(java.sql.Statement stmt, CompareImages compare, String from, String pageWhere) {
        String query = null;
        try {
            query = "select distinct sp.code, sp.decimal_latitude, sp.decimal_longitude" + from + pageWhere
                + " and sp.decimal_latitude is not null and sp.decimal_longitude is not null";
            try (java.sql.ResultSet r = stmt.executeQuery(query)) {
                while (r.next()) compare.setPoint(r.getString(1), r.getDouble(2), r.getDouble(3));
            }
            java.util.Set<String> names = compare.taxonNamesShown();
            if (names.isEmpty()) return;
            StringBuilder in = new StringBuilder();
            for (String n : names) in.append(in.length() == 0 ? "" : ",").append("'").append(AntFormatter.escapeQuotes(n)).append("'");
            query = "select taxon_name, round(decimal_latitude, 2), round(decimal_longitude, 2) from specimen where taxon_name in (" + in
                + ") and decimal_latitude is not null and decimal_longitude is not null group by 1, 2, 3 limit " + (CompareImages.MAX_SPECIES_POINTS + 1);
            try (java.sql.ResultSet r = stmt.executeQuery(query)) {
                while (r.next()) compare.addSpeciesPoint(r.getString(1), r.getDouble(2), r.getDouble(3));
            }
        } catch (SQLException e) {
            s_log.warn("compareImages() points e:" + e + " query:" + query);
        }
    }
}
