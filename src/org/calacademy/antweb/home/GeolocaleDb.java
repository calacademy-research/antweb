package org.calacademy.antweb.home;

import java.util.*;
import java.sql.*;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;

import org.calacademy.antweb.*;
import org.calacademy.antweb.geolocale.*;
import org.calacademy.antweb.curate.geolocale.*;
import org.calacademy.antweb.util.*;
import org.calacademy.antweb.Formatter;

/**
 * The places of table geolocale (regions, subregions, countries, adm1s, islands) and their species lists.
 * Reads them for GeolocaleMgr (cache) and the place pages (OverviewAction); creates, edits and deletes them
 * (editGeolocale.do, geolocaleMgr.do); lists them for the Species List Tool. Nightly set 2 (updateCounts): child
 * counts of geolocale_taxon (GeolocaleTaxonCountDb), specimen counts and totals, endemic and introduced flags,
 * colours and charts. Tables geolocale, geolocale_taxon, specimen, taxon. Docs: docs/flows/places.md,
 * docs/flows/nightly.md (set 2), docs/numbers.md. Tests: RegionCountDbTest, PlaceTotalsDbTest, ManagerToolsDbTest.
 */
public class GeolocaleDb extends AntwebDb {

    private static final Log s_log = LogFactory.getLog(GeolocaleDb.class);

    public GeolocaleDb(Connection connection) {
      super(connection);
    }

    public Region getRegion(String name) {
      return (Region) getGeolocale(name, "region");      
    }
    public Subregion getSubregion(String name) {
      return (Subregion) getGeolocale(name, "subregion");      
    }
    public Country getCountry(String name) {
      return (Country) getGeolocale(name, "country");      
    }
/*
    // Must have the country to be unique    
    public Adm1 getAdm1(String name) {
      return (Adm1) getGeolocale(name, "adm1");      
    }
*/    

    public Geolocale getAdm1(String adm1, String country) {
       int id = 0;
       String query = "select id from geolocale where name = ? and parent = ?";
       PreparedStatement stmt = null;
       ResultSet rset = null;
       try {
            stmt = DBUtil.getPreparedStatement(getConnection(), "GeolocaleDb.getAdm1(adm1, country)", query);
            stmt.setString(1, adm1);
            stmt.setString(2, country);
            rset = stmt.executeQuery();
            while (rset.next()) {
              id = rset.getInt("id");
            }
        } catch (SQLException e) {
            s_log.error("getAdm1(" + adm1 + ", " + country + ") e:" + e);
        } finally {
            DBUtil.close(stmt, rset, "GeolocaleDb.getAdm1(adm1, country)");
        }
       if (id > 0) return getGeolocale(id);
       return null;
    }
    
    public Geolocale getGeolocale(int id) {   
        Geolocale geolocale = null;

        String query;
        Statement stmt = null;
        ResultSet rset = null;

        //name = AntFormatter.escapeQuotes(name);
        try {
            query = "select * "
/*
              + "id, name, isoCode, iso3Code "
              + ", georank, is_valid, valid_name, is_un, g.source, g.bioregion, g.alt_bioregion" 
              + ", parent, region, subregion, country " 
              + ", g.extent, g.coords, g.map, is_use_children, is_use_parent_region, g.is_island, g.is_live"
              + ", g.centroid, g.centroid_fixed, g.bounding_box, g.bounding_box_fixed, admin_notes " 
              + ", g.created "
              + ", g.subfamily_count, g.genus_count, g.species_count, g.valid_species_count, g.specimen_count, g.image_count "
              + ", g.imaged_specimen_count, g.taxon_subfamily_dist_json, g.specimen_subfamily_dist_json, g.chart_color"
              + ", g.endemic_species_count, g.introduced_species_count"
			  + ", g.rev, g.georank_type"                 
	  		  //+ " , g.specimenImage1, g.specimenImage2, g.specimenImage3, g.specimenImage1Link, g.specimenImage2Link, g.specimenImage3Link, g.author, g.authorImage, g.authorbio "               
*/
              + " from geolocale g "  // left join project on id = geolocale_id"
              + " where id = " + id
              + " order by name"              
              ;


            if (false && AntwebProps.isDevMode() && 7 == id) {  // Madagascar
              s_log.info("getGeolocale(" + id + ") query:" + query);
              AntwebUtil.logStackTrace();
            }
/*
select g.bioregion from geolocale where name in ('Comoros', 'Ethiopia', 'Macaronesia', 'New Guinea', 'Philippines', 'Saudi Arabia', 'Solomon Islands', 'Timor-Leste', 'United Arab Emirates');
*/

            stmt = DBUtil.getStatement(getConnection(), "GeolocaleDb.getGeolocale(int)");
            rset = stmt.executeQuery(query);

            while (rset.next()) {
              String georank = rset.getString("georank");

              if ("region".equals(georank)) geolocale = new Region();
              if ("subregion".equals(georank)) geolocale = new Subregion();
              if ("country".equals(georank)) geolocale = new Country();
              if ("adm1".equals(georank)) geolocale = new Adm1();
              if (geolocale == null) return null;  // another georank (2026-10-28: was a NullPointerException)

              geolocale.setGeorank(georank);
              geolocale = popGeolocale(geolocale, rset, false);
                              
              return geolocale;
            }
        } catch (SQLException e) {
            s_log.error("getGeolocale(int) e:" + e);
        } finally {
            DBUtil.close(stmt, rset, "GeolocaleDb.getGeolocale(int)");
        }
        return null;
    }

    // if Adm1, must have the country to be unique. Use getAdm1(name, parent).
    public Geolocale getGeolocale(String name, String georank) {   
        if ("adm1".equals(georank)) {
          s_log.info("getGeolocale(name, georank) needs parent to adequately specify and adm1:" + name);
          return null;
        }
        // Alternate.  Be aware of diacritic issue. Mexico (country is not México (adm1).
        Geolocale geolocale = null;
        if (Georank.REGION.equals(georank)) geolocale = new Region();
        if (Georank.SUBREGION.equals(georank)) geolocale = new Subregion();
        if (Georank.COUNTRY.equals(georank)) geolocale = new Country();
        if (Georank.ADM1.equals(georank)) geolocale = new Adm1();

        String query = "";
        PreparedStatement stmt = null;
        ResultSet rset = null;

        try {
            query = "select * "
/*
              + "id, name, isoCode, iso3Code, georank, is_valid, valid_name, is_un, source, bioregion, alt_bioregion "
              + ", parent, region, subregion, country " 
              + ", extent, coords, map, is_use_children, is_use_parent_region, is_island, is_live"
              + ", g.centroid, g.centroid_fixed, g.bounding_box, g.bounding_box_fixed, admin_notes "
              + ", created "
              + ", subfamily_count, genus_count, species_count, valid_species_count, specimen_count, image_count "
              + " , imaged_specimen_count, taxon_subfamily_dist_json, specimen_subfamily_dist_json, chart_color "  
              + " , endemic_species_count, g.introduced_species_count"    
			  + ", g.rev, g.georank_type"        
             // + " , specimenImage1, specimenImage2, specimenImage3, specimenImage1Link, specimenImage2Link, specimenImage3Link, author, authorImage, authorbio "               
 */
              + " from geolocale g " // left join project on id = geolocale_id"
              + " where name = ?"
              + " and georank = ?"
              + " order by name"
             // + "  COLLATE utf8_bin"  
              ;
             //is_live, 

             // This query can fail and yet run successfully from MySQL. Something to do with character sets.
             // Try inserting a special character name from the GeolocaleMgr and it will insert, but then fail to fetch. 
             // But it is fetched elsewhere. What gives? Simply reports MySQLException.
             
            //if (AntwebProps.isDevMode() && "Madagascar".equals(name)) s_log.warn("getGeolocale(name, georank) query:" + query);
            //if (AntwebProps.isDevMode() && id == 19) s_log.warn("getGeolocale(name, georank) query:" + query);

            stmt = DBUtil.getPreparedStatement(getConnection(), "GeolocaleDb.getGeolocale()", query);
            stmt.setString(1, name);
            stmt.setString(2, georank);
            rset = stmt.executeQuery();

            if (geolocale == null) {
              s_log.warn("getGeolocale() name:" + name + " georank:" + georank + " query:" + query);
              return null;  // another georank (2026-10-28: was a NullPointerException)
            }

            geolocale.setGeorank(georank); 
            if (rset.next()) {
              geolocale = popGeolocale(geolocale, rset, false);

              return geolocale; 
            }
            
        } catch (SQLException e) {
            s_log.error("getGeolocale() name:" + name + " georank:" + georank + " e:" + e + " query:" + query + " sqlstate:" + e.getSQLState());
             //+  " message:" + e.getMessage() + " code:" + e.getErrorCode()   Message is null and code is 0.

        } finally {
            DBUtil.close(stmt, rset, "GeolocaleDb.getGeolocale()");
        }
        return null;
    }

    public ArrayList<Geolocale> getGeolocales(String georank, String parent, boolean withChildren) {
        String orderBy = "name";
        return getGeolocales(georank, parent, withChildren, orderBy);
    }
        
    public ArrayList<Geolocale> getGeolocales(String georank, String parent, boolean withChildren, String orderBy) {
        return getGeolocales(georank, parent, withChildren, false, orderBy);
    }
    
    private ArrayList<Geolocale> getGeolocales(String georank, String parent, boolean withChildren, boolean liveOnly, String orderBy) {
        // Called during GeolocaleMgr.populate();  "none" is a valid value for parent.
        //A.log("getGeolocales(" + georank + ", " + parent + ", ...");
                
        ArrayList<Geolocale> geolocaleArray = new ArrayList<>();

        //if ("Venezuela".equals(parent)) A.log("getGeolocales() georank:" + georank + " parent:" + parent);

        List<String> params = new ArrayList<>();
        String rankClause = "";
        if (georank != null) {
          rankClause = " and georank = ?";
          params.add(georank);
        }

        String parentClause = "";
        if ("none".equals(parent)) {
            // This is invoked by the GeolocaleMgr to get ALL...
            parentClause = " and parent is null";
        } else if (parent != null) {
            parentClause = " and parent = ?";
            params.add(parent);
        }

        if (georank == null) {
          // These will show up as children, so exclude from the main query.
          //rankClause = " and georank != 'adm1'";
        }
          
        String liveClause = "";
        if (liveOnly) liveClause = " and is_live = 1 ";

        String orderByClause = " order by ";
        orderBy = orderByColumn(orderBy);
        if (orderBy != null) orderByClause += orderBy + ", ";
        orderByClause += "name collate utf8_unicode_ci, valid_name";
           // + " order by " + orderBy + " georank desc, name, valid_name"; //is_valid desc, 

        String query;
        PreparedStatement stmt = null;
        ResultSet rset = null;

        try {
            query = "select * "
               /*
              + " id, name, isoCode, iso3Code, georank, is_valid, valid_name, is_un, g.source, g.bioregion, g.alt_bioregion "
              + ", parent, region, subregion, country " 
              + ", g.extent, g.coords, g.map, is_use_children, is_use_parent_region, g.is_live, g.is_island"
              + ", g.centroid, g.centroid_fixed, g.bounding_box, g.bounding_box_fixed, admin_notes "
              + ", g.created "
              + ", g.subfamily_count, g.genus_count, g.species_count, g.specimen_count, g.image_count "
              + " , g.imaged_specimen_count, g.taxon_subfamily_dist_json, g.specimen_subfamily_dist_json, g.chart_color "
              + " , g.endemic_species_count, g.introduced_species_count"
              + ", g.rev, g.georank_type"
              //+ " , g.specimenImage1, g.specimenImage2, g.specimenImage3, g.specimenImage1Link, g.specimenImage2Link, g.specimenImage3Link, g.author, g.authorImage, g.authorbio "               
                  */
              + " from geolocale g " // left join project on id = geolocale_id"
              + " where 1 = 1"
              + rankClause
              + parentClause
              + liveClause
              + orderByClause;

			//A.log("getGeolocales(" + georank + ", " + parent + ", " + withChildren + ", " + liveOnly + ", " + orderBy + " query:" + query);

            //String testParent = "Eastern Asia";
            if (query.equals("United States")) s_log.debug("GeolocaleDb.getGeolocale(5) query:" + query);

            stmt = DBUtil.getPreparedStatement(getConnection(), "GeolocaleDb.getGeolocales()", query);
            for (int p = 0; p < params.size(); p++) stmt.setString(p + 1, params.get(p));
            rset = stmt.executeQuery();
            
            int i = 0;
            while (rset.next()) {
              ++i;
              georank = rset.getString("georank");
              String name = rset.getString("name");
 
              Geolocale geolocale = null;
              //if (georank == null) geolocale = new Geolocale();
              if ("region".equals(georank)) geolocale = new Region();
              if ("subregion".equals(georank)) geolocale = new Subregion();
              if ("country".equals(georank)) geolocale = new Country();
              if ("adm1".equals(georank)) geolocale = new Adm1();
              if (geolocale == null) continue;  // another georank (adm2, ...): left out (2026-11-02: a NullPointerException stopped the load)
              
              geolocale.setGeorank(georank); 

//			  A.log("getGeolocales() georank:" + georank + " parent:" + parent);
              
              geolocale = popGeolocale(geolocale, rset, withChildren);
              							
              //if ("Venezuela".equals(parent)) A.log("getGeolocales(5) name:" + geolocale.getName());              							
              							
              geolocaleArray.add(geolocale);
            }
        } catch (SQLException e) {
            s_log.error("getGeolocales() e:" + e + " state:" + e.getSQLState() + " nextE:" + e.getNextException());
            AntwebUtil.logStackTrace(e);            
        } finally {
            DBUtil.close(stmt, rset, "GeolocaleDb.getGeolocales()");
        }
        
        return geolocaleArray;
    }
   
    private Geolocale popGeolocale(Geolocale geolocale, ResultSet rset, boolean withChildren)
      throws SQLException {
	  
	  try {	  
		  geolocale.setId(rset.getInt("id"));
		  geolocale.setName(rset.getString("name"));
	 
		  geolocale.setIsValid(rset.getInt("is_valid") == 1);
		  geolocale.setValidName(rset.getString("valid_name"));
		  geolocale.setIsUn(rset.getInt("is_un") == 1);
		  geolocale.setIsoCode(rset.getString("isoCode"));
		  geolocale.setIso3Code(rset.getString("iso3Code"));
		  geolocale.setSource(rset.getString("source"));
		  geolocale.setRegion(rset.getString("region"));
		  geolocale.setSubregion(rset.getString("subregion"));
		  geolocale.setCountry(rset.getString("country"));
		  geolocale.setBioregion(rset.getString("bioregion"));
		  geolocale.setAltBioregion(rset.getString("alt_bioregion"));	  
		  geolocale.setParent(rset.getString("parent"));
          //if ("Kansas".equals(geolocale.getName())) A.log("populate() Kansas " + geolocale.getCountry() + " parent:" + geolocale.getParent());
		  geolocale.setIsLive(rset.getInt("is_live") == 1);
		  geolocale.setExtent(rset.getString("extent"));
		  geolocale.setCoords(rset.getString("coords"));
		  geolocale.setMapImage(rset.getString("map"));
	  
		  geolocale.setCentroid(rset.getString("centroid"));
		  geolocale.setCentroidFixed(rset.getString("centroid_fixed"));
	    
		  geolocale.setBoundingBox(rset.getString("bounding_box"));
		  geolocale.setBoundingBoxFixed(rset.getString("bounding_box_fixed"));
		  geolocale.setAdminNotes(rset.getString("admin_notes")); 


		  geolocale.setCreated(rset.getTimestamp("created"));
		  geolocale.setIsUseChildren(rset.getInt("is_use_children") == 1);
		  geolocale.setIsUseParentRegion(rset.getInt("is_use_parent_region") == 1);
		  geolocale.setIsIsland(rset.getInt("is_island") == 1);
          //if ("Greece".equals(geolocale.getName())) A.log("GeolocaleDb 1 name:" + geolocale.getName() + " isUseChildren:" + geolocale.getIsUseChildren());

		  if (withChildren && !"adm1".equals(geolocale.getGeorank())) {
		  // This functionality could exist in a Georank class.
			String childRank = null;
			if ("region".equals(geolocale.getGeorank())) childRank = "subregion";
			if ("subregion".equals(geolocale.getGeorank())) childRank = "country";
			if ("country".equals(geolocale.getGeorank())) childRank = "adm1";
			if (childRank != null) { // && geolocale.getIsValid()) {
			  geolocale.setChildren(getGeolocales(childRank, geolocale.getName(), true));
			  //if ("adm1".equals(childRank) && "Venezuela".equals(geolocale.getName())) A.log("GeolocaleDb.popGeolocale() name:" + geolocale.getName() + " size:" + geolocale.getChildren().size());
			}
		  }
	  
		  geolocale.setSubfamilyCount(rset.getInt("subfamily_count"));
		  geolocale.setGenusCount(rset.getInt("genus_count"));
		  geolocale.setSpeciesCount(rset.getInt("species_count"));
          geolocale.setValidSpeciesCount(rset.getInt("valid_species_count"));
		  geolocale.setSpecimenCount(rset.getInt("specimen_count"));
		  geolocale.setImageCount(rset.getInt("image_count"));
		  geolocale.setImagedSpecimenCount(rset.getInt("imaged_specimen_count"));
		  geolocale.setTaxonSubfamilyDistJson(rset.getString("taxon_subfamily_dist_json"));
		  geolocale.setSpecimenSubfamilyDistJson(rset.getString("specimen_subfamily_dist_json"));
		  geolocale.setChartColor(rset.getString("chart_color"));             
	
		  geolocale.setEndemicSpeciesCount(rset.getInt("endemic_species_count"));
		  geolocale.setIntroducedSpeciesCount(rset.getInt("introduced_species_count"));
	      geolocale.setRev(rset.getInt("rev"));
	
		  Hashtable<String, String> description = new DescEditDb(getConnection()).getDescription(geolocale.getName());
		  geolocale.setDescription(description);   
		  
		  geolocale.setAlternatives(getAlternatives(geolocale.getName(), geolocale.getGeorank()));
	
		  if (AntwebProps.isDevMode() && geolocale.getName().contains("Alabama")) {
		  //if (geolocale.getName().contains("San Jos")) {
			//A.log("popGeolocale() id:" + geolocale.getId() + " name:" + geolocale.getName() + " parent:" + geolocale.getParent() + " bounds:" + geolocale.getBoundingBox());
  	        //AntwebUtil.logShortStackTrace(14);
		  }

	  } catch (SQLException e) {
		s_log.warn("popGeolocale() e:" + e);
		AntwebUtil.logStackTrace(e);
   	  }

	  return geolocale;
    }
    
    // Just Id and name, useful for drop down list.
    public String getAlternatives(String name, String georank) throws SQLException {
        String alternatives = "";
        String query;
        PreparedStatement stmt = null;
        ResultSet rset = null;
        try {
            query = "select name from geolocale where valid_name = ? and georank = ? order by name";
            stmt = DBUtil.getPreparedStatement(getConnection(), "GeolocaleDb.getAlternatives()", query);
            stmt.setString(1, name);
            stmt.setString(2, georank);
            rset = stmt.executeQuery();
         
            int i = 0;
            while (rset.next()) {
              ++i;
              if (i > 1) alternatives += "; ";
              alternatives += rset.getString("name");
            }
        } catch (SQLException e) {
            s_log.error("getAlternatives() e:" + e);
            throw e;
        } finally {
            DBUtil.close(stmt, rset, "GeolocaleDb.getAlternatives()");
        }
        return alternatives;
    }    
       
    public ArrayList<Region> getRegions() {
        return getRegions(false);
    }    
    public ArrayList<Region> getRegions(boolean withChildren) {
        ArrayList<Region> regions = new ArrayList<>();
        for (Geolocale geolocale : getGeolocales("region", null, withChildren)) {
          regions.add((Region) geolocale);
        }        
        return regions;
    }

    public ArrayList<Subregion> getSubregions(String region) {
        return getSubregions(region, false);
    }   
    public ArrayList<Subregion> getSubregions(String region, boolean withChildren) {
        ArrayList<Subregion> subregions = new ArrayList<>();
        for (Geolocale geolocale : getGeolocales("subregion", region, withChildren)) {
          subregions.add((Subregion) geolocale);
        }
        return subregions;
    }

    public ArrayList<Country> getCountries() {
        return getCountries(null);
    }
    public ArrayList<Country> getCountries(String unSubregion) {
        return getCountries(unSubregion, false);
    }
    public ArrayList<Country> getCountries(String unSubregion, boolean withChildren) {
        ArrayList<Country> countries = new ArrayList<>();
        for (Geolocale geolocale : getGeolocales("country", unSubregion, withChildren)) {
          countries.add((Country) geolocale);
        }
        return countries;
    }

    public ArrayList<Adm1> getAdm1s(String country) {
        //return getGeolocales("adm1", country, false);

        ArrayList<Adm1> adm1s = new ArrayList<>();
        for (Geolocale geolocale : getGeolocales("adm1", country, false)) {
          adm1s.add((Adm1) geolocale);
        }
        return adm1s;
    }

    public ArrayList<Adm1> getAdm1s(String country, String orderBy) {
        //return getGeolocales("adm1", country, false);

        ArrayList<Adm1> adm1s = new ArrayList<>();
        for (Geolocale geolocale : getGeolocales("adm1", country, false, false, orderBy)) {
          adm1s.add((Adm1) geolocale);
        }
        return adm1s;
    }

    // Just Id and name, useful for drop down list.
    public ArrayList<Geolocale> getValidChildren(String parent) throws SQLException {
        ArrayList<Geolocale> validChildren = new ArrayList<>();

        String query = "select id, name from geolocale where parent = ? and is_valid = 1 order by name";
        PreparedStatement stmt = null;
        ResultSet rset = null;
        try {
            stmt = DBUtil.getPreparedStatement(getConnection(), "GeolocaleDb.getValidChildren()", query);
            stmt.setString(1, parent);
            rset = stmt.executeQuery();
            while (rset.next()) {
              Geolocale child = new Geolocale();
              child.setId(rset.getInt("id"));
              child.setName(rset.getString("name"));
              child.setParent(parent);
              validChildren.add(child);
            }
        } catch (SQLException e) {
            s_log.error("getValidChildren() e:" + e);
            throw e;
        } finally {
            DBUtil.close(stmt, rset, "GeolocaleDb.getValidChildren()");
        }
        return validChildren;
    }
    
    public ArrayList<String> getValidGeolocaleNames(String georank) {
        return getGeolocaleNames(georank, 1);
    }
    public ArrayList<String> getGeolocaleNames(String georank) {
        return getGeolocaleNames(georank, -1);
    }    
    public ArrayList<String> getGeolocaleNames(String georank, int isValid) {
        ArrayList<String> validGeolocales = new ArrayList<>();

        // isValid.  1:true, 0:false, -1:N/A.
        String isValidClause = "";
        if (isValid == 1) isValidClause = " and is_valid = 1";
        if (isValid == 0) isValidClause = " and is_valid = 0";

        String query = "select name from geolocale where georank = ?" + isValidClause + " order by name";
        PreparedStatement stmt = null;
        ResultSet rset = null;
        try {
            stmt = DBUtil.getPreparedStatement(getConnection(), "GeolocaleDb.getValidGeolocaleNames()", query);
            stmt.setString(1, georank);
            rset = stmt.executeQuery();
            while (rset.next()) {
              validGeolocales.add(rset.getString("name"));
            }
        } catch (SQLException e) {
            s_log.error("getValidGeolocaleNames() e:" + e);
        } finally {
            DBUtil.close(stmt, rset, "GeolocaleDb.getValidGeolocaleNames()");
        }
        return validGeolocales;
    }

    public String createGeolocale(EditGeolocaleForm form) throws SQLException {
        String message = null;

        if (Formatter.hasSpecialCharacter(form.getName())) {
          message = "createGeolocale() special character(s) detected in: " + form.getName();
          s_log.error(message);
          return message;
        }

        String cols = "name, georank, source";
        List<Object> params = new ArrayList<>();
        params.add(form.getName());
        params.add(form.getGeorank());
        params.add(form.getSource());
        if (form.getParent() != null) {
          cols += ", parent";
          params.add(form.getParent());
        }
        // This will always be blank at creation.
        if ("adm1".equals(form.getGeorank())) {
          cols += ", georank_type";
          params.add("Province");
        }
        cols += ", is_valid";
        params.add(Boolean.FALSE);

        String dml = "insert into geolocale (" + cols + ") values (" + placeholders(params.size()) + ")";
        try {
            if (executeBound(dml, params, "GeolocaleDb.createGeolocale()") > 0) message = "success";
        } catch (SQLException e) {
            s_log.error("createGeolocale() e:" + e);
            throw e;
        }
        return message;
    }    
    
    /** How many places name this one as their parent (the countries of a subregion, the adm1s of a country). */
    public int getChildCount(Geolocale geolocale) throws SQLException {
        String childRank = Georank.getChild(geolocale.getGeorank());
        if (childRank == null || geolocale.getName() == null) return 0;
        PreparedStatement stmt = null;
        ResultSet rset = null;
        try {
            stmt = DBUtil.getPreparedStatement(getConnection(), "GeolocaleDb.getChildCount()",
                "select count(*) from geolocale where parent = ? and georank = ?");
            stmt.setString(1, geolocale.getName());
            stmt.setString(2, childRank);
            rset = stmt.executeQuery();
            return rset.next() ? rset.getInt(1) : 0;
        } finally {
            DBUtil.close(stmt, rset, "GeolocaleDb.getChildCount()");
        }
    }

    /** Delete a place and its species list rows (geolocale_taxon); the caller checks it has no child places. */
    public boolean deleteGeolocale(int id) throws SQLException {
        boolean success = false;
        Statement stmt = null;

        String dml = null;
        try {

            dml = "delete from geolocale where id = " + id;
            //A.log("deleteGeolocale() dml:" + dml);

            stmt = DBUtil.getStatement(getConnection(), "GeolocaleDb.deleteGeolocale()");
            int x = stmt.executeUpdate(dml);
            if (x > 0) {
              success = true;
              stmt.executeUpdate("delete from geolocale_taxon where geolocale_id = " + id);
            }
        } catch (SQLException e) {
            s_log.error("deleteGeolocale() e:" + e);
            throw e;
        } finally {
            DBUtil.close(stmt, null, "GeolocaleDb.deleteGeolocale()");
        }   
        return success;
    }   

    public String updateGeolocale(EditGeolocaleForm form) throws SQLException {
        String returnVal = "Update successful.";

        Geolocale geolocale = getGeolocale(form.getId());
        if (geolocale == null) return "Geolocale id:" + form.getId() + " not found";

        // Every value is a bound parameter. Columns are set in the same order as before; a column may
        // appear twice (valid_name), the last value wins as before.
        List<String> sets = new ArrayList<>();
        List<Object> params = new ArrayList<>();

        sets.add("is_valid = ?"); params.add(form.isValid());
        if (form.getGeorank() != null) { sets.add("georank = ?"); params.add(form.getGeorank()); }
        sets.add("name = ?"); params.add(form.getName());
        sets.add("isoCode = ?"); params.add(form.getIsoCode());
        sets.add("iso3Code = ?"); params.add(form.getIso3Code());
        sets.add("is_un = ?"); params.add(form.isUn());
        sets.add("is_live = ?"); params.add(form.isLive());
        sets.add("source = ?"); params.add(form.getSource());
        sets.add("admin_notes = ?"); params.add(form.getAdminNotes());

        if (form.getCountry() != null) { sets.add("country = ?"); params.add(form.getCountry()); }

        if (form.getValidName() != null) { sets.add("valid_name = ?"); params.add(form.getValidName()); }
        if (form.getValidNameId() > 0) {
          Geolocale validNameGeolocale = getGeolocale(form.getValidNameId());
          if (validNameGeolocale != null) { sets.add("valid_name = ?"); params.add(validNameGeolocale.getName()); }
        }
        if (form.getValidNameId() == -1) { sets.add("valid_name = ?"); params.add(null); }

        if (form.getParent() != null) { sets.add("parent = ?"); params.add(form.getParent()); }

        // If we set the subregion, the region will be set as well.
        Geolocale subregion = GeolocaleMgr.getSubregion(form.getParent());
        if (subregion != null) form.setRegion(subregion.getParent());

        if (form.getRegion() != null) { sets.add("region = ?"); params.add(form.getRegion()); }
        if (form.getBioregion() != null) { sets.add("bioregion = ?"); params.add(form.getBioregion()); }
        else if (form.isClearBioregion()) { sets.add("bioregion = ?"); params.add(null); }
        if (form.getAltBioregion() != null) { sets.add("alt_bioregion = ?"); params.add(form.getAltBioregion()); }
        else if (form.isClearAltBioregion()) { sets.add("alt_bioregion = ?"); params.add(null); }

        if (form.getCentroidFixed() != null) {
          sets.add("centroid_fixed = ?"); params.add("".equals(form.getCentroidFixed()) ? null : form.getCentroidFixed());
        }
        if (form.getBoundingBoxFixed() != null) {
          sets.add("bounding_box_fixed = ?"); params.add("".equals(form.getBoundingBoxFixed()) ? null : form.getBoundingBoxFixed());
        }
        if (form.getMapImage() != null && !"".equals(form.getMapImage())) {
          sets.add("map = ?"); params.add(form.getMapImage());
        }
        sets.add("is_use_children = ?"); params.add(form.isUseChildren());
        sets.add("is_use_parent_region = ?"); params.add(form.isUseParentRegion());
        sets.add("is_island = ?"); params.add(form.isIsland());

        params.add(form.getId());
        String dml = "update geolocale set " + String.join(", ", sets) + " where id = ?";

        // A rename moves the page text (object_edit) and its history (object_hist), keyed by the
        // name, in the same transaction (PageTextKeys). If the new name already has page text,
        // nothing is saved. If another place still has the old name, the text stays with it.
        String oldName = geolocale.getName();
        String newName = form.getName();
        boolean renamed = oldName != null && newName != null && !"".equals(newName) && !oldName.equals(newName);
        Connection conn = getConnection();
        boolean autoCommit = conn.getAutoCommit();
        try {
            conn.setAutoCommit(false);
            boolean shared = renamed && isNameUsedByOther(oldName, form.getId());
            if (renamed && !shared) {
                String refusal = PageTextKeys.refusal(conn, oldName, newName);
                if (refusal != null) {
                    conn.rollback();
                    s_log.warn("updateGeolocale() id:" + form.getId() + " rename refused, " + newName + " has page text");
                    return NOT_SAVED + refusal;
                }
            }
            executeBound(dml, params, "GeolocaleDb.updateGeolocale()");
            if (renamed && !shared) {
                int[] moved = PageTextKeys.move(conn, oldName, newName);
                if (moved[0] + moved[1] > 0) {
                    returnVal += " Renamed " + Html.esc(oldName) + " to " + Html.esc(newName) + ": its page text ("
                        + moved[0] + (moved[0] == 1 ? " field" : " fields") + ", " + moved[1]
                        + (moved[1] == 1 ? " earlier version" : " earlier versions") + ") moved with it.";
                }
                s_log.info("updateGeolocale() id:" + form.getId() + " renamed " + oldName + " to " + newName
                    + ", object_edit rows moved:" + moved[0] + " object_hist rows moved:" + moved[1]);
            } else if (shared) {
                returnVal += " Another place is still named " + Html.esc(oldName)
                    + ", so the page text under that name stays with it; this place starts without page text.";
            }
            if (renamed) returnVal += carryRename(conn, geolocale, oldName, newName);
            conn.commit();
        } catch (SQLException e) {
            try { conn.rollback(); } catch (SQLException e2) { /* the first error is the one to report */ }
            s_log.error("updateGeolocale() id:" + form.getId() + " e:" + e + " dml:" + dml);
            throw e;
        } finally {
            try { conn.setAutoCommit(autoCommit); } catch (SQLException e) { /* ignore */ }
        }
        return returnVal;
    }

    /**
     * The places under a renamed place and the curators assigned to it refer to it by name, so a rename
     * carries the new name to them, in updateGeolocale()'s transaction (2026-11-02):
     * - its child places' parent (region: subregions; subregion: countries; country: adm1s);
     * - the region and subregion columns of the places below a renamed region or subregion, and the
     *   country column of a renamed country's adm1s;
     * - places that name it as their valid name (same rank; for an adm1, same country);
     * - a renamed country's curator assignments (login_country.country).
     * If another place of the same rank still has the old name (for an adm1: in the same country), the
     * old name is ambiguous and nothing is carried; the message says so.
     * Returns the text added to the save message ("" when there was nothing to carry).
     */
    String carryRename(Connection conn, Geolocale place, String oldName, String newName) throws SQLException {
        String rank = place.getGeorank();
        if (rank == null) return "";
        boolean isAdm1 = "adm1".equals(rank);
        String sameRankSql = "select count(*) from geolocale where name = ? and georank = ? and id <> ?"
            + (isAdm1 ? " and parent <=> ?" : "");
        try (PreparedStatement s = conn.prepareStatement(sameRankSql)) {
            s.setString(1, oldName);
            s.setString(2, rank);
            s.setInt(3, place.getId());
            if (isAdm1) s.setString(4, place.getParent());
            try (ResultSet r = s.executeQuery()) {
                if (r.next() && r.getInt(1) > 0) {
                    s_log.warn("carryRename() id:" + place.getId() + " another " + rank + " is still named " + oldName + "; nothing carried");
                    return " Another " + Html.esc(rank) + " is still named " + Html.esc(oldName)
                        + ", so places and curators that refer to that name were left unchanged.";
                }
            }
        }
        List<String> done = new ArrayList<>();
        String childRank = Georank.getChild(rank);
        if (childRank != null && !"".equals(childRank) && !isAdm1) {
            int n = carry(conn, "update geolocale set parent = ? where parent = ? and georank = ?", newName, oldName, childRank);
            if (n > 0) done.add(n + " " + (n == 1 ? childRank : Georank.getPluralRank(childRank)) + " (their parent)");
        }
        if ("region".equals(rank)) {
            int n = carry(conn, "update geolocale set region = ? where region = ? and georank in ('subregion', 'country', 'adm1')", newName, oldName);
            if (n > 0) done.add(n + (n == 1 ? " place" : " places") + " below it (their region)");
        }
        if ("subregion".equals(rank)) {
            int n = carry(conn, "update geolocale set subregion = ? where subregion = ? and georank in ('country', 'adm1')", newName, oldName);
            if (n > 0) done.add(n + (n == 1 ? " place" : " places") + " below it (their subregion)");
        }
        if ("country".equals(rank)) {
            carry(conn, "update geolocale set country = ? where country = ? and georank = 'adm1'", newName, oldName);
        }
        int synonyms = isAdm1
            ? carry(conn, "update geolocale set valid_name = ? where valid_name = ? and georank = ? and parent <=> ? and id <> ?",
                newName, oldName, rank, place.getParent(), place.getId())
            : carry(conn, "update geolocale set valid_name = ? where valid_name = ? and georank = ? and id <> ?",
                newName, oldName, rank, place.getId());
        if (synonyms > 0) done.add(synonyms + (synonyms == 1 ? " place" : " places") + " that name it as valid name");
        if ("country".equals(rank)) {
            // A curator who has both names keeps one row.
            int n = carry(conn, "delete a from login_country a join login_country b on a.login_id = b.login_id"
                + " where a.country = ? and b.country = ?", oldName, newName);
            n += carry(conn, "update login_country set country = ? where country = ?", newName, oldName);
            if (n > 0) done.add(n + (n == 1 ? " curator assignment" : " curator assignments"));
        }
        s_log.info("carryRename() id:" + place.getId() + " " + oldName + " -> " + newName + ": " + done);
        if (done.isEmpty()) return "";
        return " The new name was carried to " + String.join(", ", done) + ".";
    }

    private static int carry(Connection conn, String sql, Object... params) throws SQLException {
        try (PreparedStatement s = conn.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) s.setObject(i + 1, params[i]);
            return s.executeUpdate();
        }
    }

    /** Start of updateGeolocale()'s message when nothing was saved. */
    public static final String NOT_SAVED = "Nothing was saved. ";

    /** True if a geolocale other than id has this name (names are not unique across georanks). */
    private boolean isNameUsedByOther(String name, int id) throws SQLException {
        try (PreparedStatement s = getConnection().prepareStatement("select count(*) from geolocale where name = ? and id <> ?")) {
            s.setString(1, name);
            s.setInt(2, id);
            try (ResultSet r = s.executeQuery()) {
                return r.next() && r.getInt(1) > 0;
            }
        }
    }
    
    public ArrayList<SpeciesListable> fetchSpeciesLists(Login login) throws SQLException {
        return fetchSpeciesLists(login, true);
    }    
    // SpeciesListable is an interface implemented by Project and Geolocale.  Country and Adm1.
    public ArrayList<SpeciesListable> fetchSpeciesLists(Login login, boolean isGetAdm1) throws SQLException {
      int loginId = login.getId();
      
      // A 0 adminId implies admin and will not restrict the search
      ArrayList<SpeciesListable> speciesListList = new ArrayList<>();
        
      //A.log("fetchSpeciesLists() groupId:" + loginId);        
      Statement stmt = null;
      ResultSet rset = null;
      try {
          stmt = DBUtil.getStatement(getConnection(), "fetchSpeciesLists()");
        
          String theQuery;
          if (loginId == 0 || login.isAdmin()) {
            theQuery = "select g.id, g.name, g.is_use_children from geolocale g"
               + " where g.georank = 'country'"
               + " and g.is_valid = 1"
               + " order by g.name"
               ;
          } else {            
            theQuery = "select g.id, g.name, g.is_use_children from geolocale g, login_country lc"
               + " where lc.login_id = " + loginId
               + " and lc.country = g.name"
               + " and g.georank = 'country'"
               + " and g.is_valid = 1"
               + " order by g.name"
               ;
          } 
          
          //A.log("fetchSpeciesLists() theQuery:" + theQuery);
          rset = stmt.executeQuery(theQuery);
          String name, type;
          int id = 0;          
		  //A.log("fetchSpeciesLists(login) name:" + name + " isGetAdm1:" + isGetAdm1);              

          while (rset.next()) {
              id = rset.getInt("id");
              name = rset.getString("name");
              //type = rset.getString("type");
                //s_log.info("fetchSpeciesLists() name:" + projectName);    
              
    	      boolean isUseChildren = rset.getInt("is_use_children") == 1;

				//if ("Greece".equals(name)) A.log("GeolocaleDb 2 name:" + name + " isUseChildren:" + isUseChildren);


				// For Manage login we want all of the countries.  But we don't want United States, yes we do.

//              if (!isUseChildren || isGetAdm1) {            				  
                  Geolocale country = new Country();
                  country.setId(id);
				  country.setName(name);       
				  country.setIsUseChildren(isUseChildren); 
				  country.setType(SpeciesListable.COUNTRY);
				  speciesListList.add(country);

				  if (isGetAdm1) {   // UseChildren) {
				    fetchSubSpeciesLists(name, speciesListList);
                    //A.log("fetchSpeciesLists(login) name:" + name + " isUseChildren:" + isUseChildren + " isGetAdm1:" + isGetAdm1);              
				  }
              // }

//if ("Greece".equals(name)) A.log("GeolocaleDb 3 name:" + name + " isUseChildren:" + country.getIsUseChildren());

          }
      } catch (SQLException e) {
         s_log.error("fetchSpeciesLists() e:" + e + " loginId:" + loginId);
         AntwebUtil.logStackTrace(e);
      } finally {
        DBUtil.close(stmt, rset, "fetchSpeciesLists()");
      }
 
	  if (false && AntwebProps.isDevMode()) {
	    s_log.warn("fetchSpeciesLists(login, " + isGetAdm1 + ") loginId:" + loginId + " size:" + speciesListList.size());  
        AntwebUtil.logStackTrace();
      }
      return speciesListList;
    } 
 
    public ArrayList<SpeciesListable> fetchSubSpeciesLists(String parent, ArrayList<SpeciesListable> speciesListList) throws SQLException {
        
     // A.log("fetchSubSpeciesLists() groupId:" + loginId);        
      Statement stmt = null;
      ResultSet rset = null;
      try {
          stmt = DBUtil.getStatement(getConnection(), "fetchSubSpeciesLists()");
        
          String theQuery = "select g.id, g.name, g.parent from geolocale g"
               + " where g.georank = 'adm1'"
               + " and g.is_valid = 1"
               + " and g.is_live = 1"
               + " and g.parent = " + DBUtil.sqlLiteral(parent)  // a country with an apostrophe (2026-10-28)
               + " order by g.name"
               ;
               
          //A.log("fetchSubSpeciesLists() theQuery:" + theQuery);

          rset = stmt.executeQuery(theQuery);
          String name, type;
          int id = 0;
          
          while (rset.next()) {
              id = rset.getInt("id");
              name = rset.getString("name");
              parent = rset.getString("parent");
              //type = rset.getString("type");
                //s_log.info("fetchSubSpeciesLists() name:" + projectName);    
              
              Geolocale adm1 = new Adm1();
              adm1.setId(id);
              adm1.setName(name);     
              adm1.setParent(parent);   
              adm1.setType(SpeciesListable.ADM1);
              //A.log("fetchSubSubSpeciesLists() name:" + name + " type:" + adm1.getType());              
              speciesListList.add(adm1);
          }
            
      } catch (SQLException e) {
         s_log.error("fetchSubSpeciesLists() e:" + e);
         AntwebUtil.logStackTrace(e);
      } finally {
        DBUtil.close(stmt, rset, "fetchSubSpeciesLists()");
      }

      return speciesListList;
    }    


// ------------- Get From Specimen Data ----------------------
    
    public Geolocale getFromSpecimenData(int geolocaleId) {

        Geolocale geolocale = new Geolocale();
        geolocale.setId(geolocaleId);

        getSpecimenCount(geolocale);
        // image_count is not taken from here any more: the per-taxon image counts it summed are only
        // filled in by nightly set 4, after this runs (set 2). See PlaceImageCountDb.

        //A.log("getFromSpecimenData() geolocaleId:" + geolocale.getId() + " s:" + geolocale.getSpecimenCount() + " i:" + geolocale.getImageCount());
    
        return geolocale;
    }
    // The place's Specimens number (PlaceSpecimens, since 2026-12-24, Brian Fisher: the place page equals the search
    // for the same place): its ant specimens that are not red-flagged, whatever their name; regions and subregions:
    // the specimens of their countries. Until then the sum of the specimen counts of the species and subspecies rows
    // of its list, which left out uncurated morphospecies, "(indet)" and names AntCat does not know.
    public void getSpecimenCount(Geolocale geolocale) {
      try {
        geolocale.setSpecimenCount(PlaceSpecimens.count(getConnection(), PlaceTotals.GEOLOCALE, "" + geolocale.getId()));
      } catch (SQLException e) {
        s_log.error("getSpecimenCount() e:" + e);
      }
    }
    

// ------------- Populate Geolocale_Taxon -----------------------

    /**
     * Sets specimen_count, image_count and imaged_specimen_count of the country rows that are not valid to 0, and
     * returns how many rows it changed. Such a row is an old name or another spelling of a valid country
     * (valid_name): no specimen is stored under it and no count job visits it, so a number it once got stayed
     * for good (28 Dec 2026: 8 rows with 115,733 specimens, "Republic of Moldova 25,944" on the countries page).
     * Brian Fisher, 2026-12-28, D-737. The row itself stays: old names keep leading to the right country.
     */
    public int clearCountsOfNotValidCountries() throws SQLException {
        String dml = "update geolocale set specimen_count = 0, image_count = 0, imaged_specimen_count = 0"
            + " where georank = 'country' and (is_valid = 0 or is_valid is null)"
            + " and (coalesce(specimen_count, 0) <> 0 or coalesce(image_count, 0) <> 0 or coalesce(imaged_specimen_count, 0) <> 0)";
        try (Statement stmt = getConnection().createStatement()) {
            return stmt.executeUpdate(dml);
        }
    }

    /*
    Note that Geolocale are handled differently from Museums.  Taxa in the geolocales on the
    subregion level are stored in the geolocale_taxon table.
    */
        
    public void updateCounts() throws SQLException {
    
      // Update the image_count and specimen_count of geolocales.
      // allCountCrawls will be calling GeolocaleTaxonCountDb.countCrawls() (and the other overviews)
      // which will aggregate these into the counts available on overview pages and taxonomic pages.

  	  LogMgr.appendLog("compute.log", "  Populating Geolocales", true);    
  	      
      s_log.info("updateCounts() Adm1s..."); // This stage is way slow. 1hr+
      updateAdm1Counts();

      s_log.info("updateCounts() Countries...");
      updateCountryCounts();

      // country rows that are not valid (old names, aliases) are counted by nobody: their old numbers go (D-737)
      int cleared = clearCountsOfNotValidCountries();
      if (cleared > 0) LogMgr.appendLog("compute.log", "  Counts of " + cleared + " country rows that are not valid set to 0", true);

      s_log.info("updateCounts() Subregions...");
      updateSubregionCounts();

      s_log.info("updateCounts() Regions...");
      updateRegionCounts();

      // These really should be in GeolocaleTaxonDb, though they operate on both.
      // Introduced first (Q4, docs/numbers.md; until 2026-10-28 after endemic): endemism counts native rows only.
      calcIntroduced();
      calcEndemic();

      updateColors();

	  //LogMgr.appendLog("compute.log", "Geolocales populated", true);                    
    }
            
    public void updateAdm1Counts() throws SQLException {
      ArrayList<Geolocale> adm1List = GeolocaleMgr.getValidAdm1s();
      // Every valid adm1, live or not (2026-10-27, finding B44): until then only live adm1s were recounted, so an
      // adm1 that is not live kept numbers of years ago next to a current list (production 10-27: Castile-Leon,
      // Spain, is_live 0, showed 0 subfamilies, 5 species and 39 specimens; its list has 2 subfamilies and 6
      // species, and a recount gives 15 specimens).
      long start = System.currentTimeMillis();
      int notLive = 0;
      for (Geolocale geolocale : adm1List) {
        if (!geolocale.isLive()) ++notLive;
        updateCounts(geolocale.getId());
      }
      String line = adm1List.size() + " adm1s (" + notLive + " not live) in " + (System.currentTimeMillis() - start) / 1000 + " s";
      s_log.info("updateAdm1Counts() " + line);
  	  LogMgr.appendLog("compute.log", "    Adm1s populated: " + line, true);
    }
    public void updateCountryCounts() throws SQLException {
      ArrayList<Geolocale> countryList = GeolocaleMgr.getValidCountries();
      for (Geolocale geolocale : countryList) {
        updateCounts(geolocale.getId());
      }
	  LogMgr.appendLog("compute.log", "    Countries populated", true);
    }
    public void updateSubregionCounts() throws SQLException {
      ArrayList<Geolocale> subregionList = GeolocaleMgr.getGeolocales("subregion");
      for (Geolocale geolocale : subregionList) {
        updateCounts(geolocale.getId());
      }
	  // countCheck.do reads REGION_RULE_LOG: the region and subregion counts of the nightly run are by the 2026-10-20 rule.
	  LogMgr.appendLog("compute.log", "    Subregions populated (" + REGION_RULE_LOG + ")", true);
    }
    /**
     * Words in the compute.log lines of the subregion and region counts since 2026-10-20 (specimens
     * collected in their countries); CountCheck treats region differences as pending until a nightly
     * run has written them.
     */
    public static final String REGION_RULE_LOG = "specimens collected in their countries";

    public void updateRegionCounts() throws SQLException {
      ArrayList<Geolocale> regionList = GeolocaleMgr.getGeolocales("region");
      for (Geolocale geolocale : regionList) {
        updateCounts(geolocale.getId());
      }
	  LogMgr.appendLog("compute.log", "    Regions populated (" + REGION_RULE_LOG + ")", true);
    }
           
    private void updateCountsFromSpecimenData(int geolocaleId) {
      //A.log("updateCountsFromSpecimenData() geolocaleId:" + geolocaleId);
      // set the image_count and specimen_count in the geolocale table.
      Geolocale geolocale = getFromSpecimenData(geolocaleId);
      if (geolocale == null) {
        s_log.error("updateCountsFromSpecimenData() geolocale not found for id:" + geolocaleId);
        return;
      }

      String dml = null;
      Statement stmt = null;      
      try {
          stmt = DBUtil.getStatement(getConnection(), "updateCountsFromSpecimenData()");
          int x = 0;

          // image_count and imaged_specimen_count: PlaceImageCountDb (nightly set 4, Recalculate).
          dml = "update geolocale " 
            + " set specimen_count = " + geolocale.getSpecimenCount()
            + " where id = " + geolocale.getId();

          //A.log("updateCountsFromSpecimenData() dml:" + dml);
          x = stmt.executeUpdate(dml);
        
      } catch (SQLException e) {
          s_log.error("updateCountsFromSpecimenData() e:" + e);
      } finally {
          DBUtil.close(stmt, null, "updateCountsFromSpecimenData()");
      }      
    }
                  
    public void updateCounts(int geolocaleId) throws SQLException {
        // Crawl the Geolocale_taxon table to find the counts.
      new GeolocaleTaxonCountDb(getConnection()).childrenCountCrawl(geolocaleId);

      updateCountsFromSpecimenData(geolocaleId);

      // update fields (title, image_count, subfamily_count, genus_count, species_count).                    
      finish(geolocaleId); 
    }

    // ------------ Introduced ---------------

	/* First we will loop through the taxon_prop introducedMaps. 
		 For each, select the geolocale_taxon records for that taxon.
		   For each, select the geolocale (and it's bioregion).
			 If that bioregion is in the introducedMap as true, update the geolocale_taxon.
	   Finally, calculate the number of introducedSpecies and update the geolocale record with it.06-03
	*/

    public int calcIntroduced() {
      // Set all to false prior to setting specifics to true below...
      updateGeolocaleTaxonField("introduced", 0, null);
      updateGeolocaleFieldCount("introduced", 0, 0);
      
      int n = calcIntroducedGeolocales();
      // Subregions and regions (Brian Fisher, 2026-10-28): Introduced counted the way Endemic is for them; until then
      // their Introduced was 0 (only countries and adm1s were flagged).
      n += calcHigherIntroduced();
      // The Introduced number of every geolocale = its flagged rows (the rows of introduced.do).
      try {
        PlaceTotals.writeCountsFromFlags(getConnection(), PlaceTotals.GEOLOCALE, "introduced");
      } catch (SQLException e) {
        s_log.error("calcIntroduced() counts from flags e:" + e);
      }
      return n;
    }

    /**
     * Brian Fisher, 2026-10-28: subregions and regions count Introduced the same way they count Endemic
     * (calcHigherEndemism): a name flagged introduced on the list of one of its countries is flagged introduced on the
     * subregion's list, and a name flagged on a subregion's list on its region's list. The rows must be on the list.
     */
    public static final String[] HIGHER_INTRODUCED_SQL = {
        higherFlagSql("introduced", "country", "subregion"),
        higherFlagSql("introduced", "subregion", "region")};

    /**
     * SQL: flag (is_[field] = 1) the rows of each [upper] geolocale's list whose name is flagged on the list of one of its
     * [lower] geolocales (lower.parent = upper.name). The derived table is materialized (distinct), so MySQL reads the
     * table it updates.
     */
    public static String higherFlagSql(String field, String lower, String upper) {
        if (!"introduced".equals(field) && !"endemic".equals(field)) throw new IllegalArgumentException(field);
        return "update geolocale_taxon gt join (select distinct u.id uid, lgt.taxon_name from geolocale_taxon lgt"
            + " join geolocale lg on lg.id = lgt.geolocale_id and lg.georank = '" + lower + "' and lg.is_valid = 1"
            + " join geolocale u on u.name = lg.parent and u.georank = '" + upper + "'"
            + " where lgt.is_" + field + " = 1) x on x.uid = gt.geolocale_id and x.taxon_name = gt.taxon_name"
            + " set gt.is_" + field + " = 1";
    }

    public int calcHigherIntroduced() {
      int c = 0;
      for (String dml : HIGHER_INTRODUCED_SQL) {
        try (Statement stmt = getConnection().createStatement()) {
          c += stmt.executeUpdate(dml);
        } catch (SQLException e) {
          s_log.error("calcHigherIntroduced() dml:" + dml + " e:" + e);
        }
      }
      return c;
    }

    public int calcIntroducedGeolocales() {
      Statement stmt = null;
      ResultSet rset = null;
      int totCount = 0;

      try {
        stmt = DBUtil.getStatement(getConnection(), "calcIntroducedGeolocales()");

        // Loop through all of the geolocale_taxa records of taxa on the introduced list.
        String query = "select gt.geolocale_id, gt.taxon_name, g.bioregion"
          + " from geolocale_taxon gt, geolocale g"
          + " where gt.geolocale_id = g.id"
          + " and g.georank in ('country', 'adm1')"
          + " and taxon_name in " 
          + "     (select pt.taxon_name from proj_taxon pt, taxon t " 
          + "      where pt.taxon_name = t.taxon_name and (t.taxarank = 'species' or t.taxarank = 'subspecies') "
          + "        and project_name = 'introducedants')"
		  + " order by geolocale_id";

		s_log.debug("calcIntroducedGeolocales() query:" + query);

        // Break on geolocale to record the count.
        int lastGeolocaleId = 0;
        int count = 0;

        rset = stmt.executeQuery(query);
        while (rset.next()) {          
          int geolocaleId = rset.getInt("geolocale_id");
          String taxonName = rset.getString("taxon_name");
          String bioregion = rset.getString("bioregion");

          // If a break on geolocale, then update the count appropriately.
          if (lastGeolocaleId != 0 && lastGeolocaleId != geolocaleId) {
            // A break has occured.
            //A.log("calcIntroduceGeolocales() geolocaleId:" + geolocaleId + " lastGeolocaleId:" + lastGeolocaleId + " count:" + count);
            updateGeolocaleFieldCount("introduced", lastGeolocaleId, count);
            count = 0;
          }

          // If the taxon is introduced in this bioregion then flag it as such.
          boolean isIntroduced = TaxonPropMgr.isIntroduced(taxonName, bioregion);

          if (isIntroduced) {
            //if (2 == geolocaleId) A.log("calcIntroducedGeolocales() isIntroduced:" + isIntroduced + " taxonName:" + taxonName + " bioregion:" + bioregion);          
             ++totCount;
             ++count;
          }
          
          //if (taxonName.contains("corde")) A.log("calcIntroducedGeolocales() isIntroduced:" + isIntroduced + " geolocaleId:" + geolocaleId + " taxonName:" + taxonName + " bioregion:" + bioregion);          
          if (isIntroduced) {
            updateGeolocaleTaxonField("introduced", geolocaleId, taxonName);
		  }

          lastGeolocaleId = geolocaleId;          
        }
        // After the loop is complete, update the last record that didn't "break on".
        if (count > 0) {
          updateGeolocaleFieldCount("introduced", lastGeolocaleId, count);          
        }      

      } catch (SQLException e) {
        s_log.error("calcIntroducedGeolocales() e:" + e);
      } finally {
        DBUtil.close(stmt, rset, "calcIntroducedGeolocales()");
      }
      return totCount;
    }    


    // ------------ Endemic ---------------

    /* 
       Endemic means that the ant is only found in one place. Could be endemic to a 
       country, or an adm1, or a mountain. Distinct from Introduced, this is calculated 
       directly from geolocale/taxon data and stored in the geolocale_taxon as a flag, 
       and the geolocale as a count.
    */

    public int calcEndemic() {
      int c = 0;
      // Set all to false prior to setting specifics to true below...
      c += updateGeolocaleTaxonField("endemic", 0, null);
      c += updateGeolocaleFieldCount("endemic", 0, 0);
      
      c += calcCountryEndemism();
      c += calcAdm1Endemism();

      //if (!AntwebProps.isDevMode())
      calcHigherEndemism();

      // The Endemic number of every geolocale = its flagged rows (the rows of endemic.do), 2026-10-21:
      // also for the countries, subregions and regions whose flags calcHigherEndemism() set.
      try {
        PlaceTotals.writeCountsFromFlags(getConnection(), PlaceTotals.GEOLOCALE, "endemic");
      } catch (SQLException e) {
        s_log.error("calcEndemic() counts from flags e:" + e);
      }
      return c;
    }

// ----------------
        
    /**
     * Brian Fisher, 2026-10-22 and 2026-10-28 (docs/numbers.md Q3, Q4): a name is endemic to a country when it is on the
     * native rows (not flagged introduced) of exactly one country's list; only valid species and subspecies, not fossil,
     * ants, identified to genus (PlaceTotals.endemicEligible). Until 2026-10-28: every counted status but morphotaxon, and
     * introduced rows counted (a species introduced in Reunion was not endemic to Madagascar).
     */
    public static final String COUNTRY_ENDEMIC_SQL = "select gt.taxon_name taxon_name, max(gt.geolocale_id) geolocale_id, count(*) count"
        + " from geolocale g, geolocale_taxon gt, taxon"
        + " where g.id = gt.geolocale_id and taxon.taxon_name = gt.taxon_name"
        + " and g.georank = 'country'"
        + " and " + PlaceTotals.endemicEligible("taxon")
        + " and " + PlaceTotals.nativeRow("gt")
        + " group by gt.taxon_name having count(*) = 1"
        + " order by geolocale_id";

    /**
     * An adm1: the name is endemic to the adm1's country (its flag, set just before) and on the native rows of exactly one
     * adm1 list; the same taxon conditions.
     */
    public static final String ADM1_ENDEMIC_SQL = "select gt.taxon_name taxon_name, max(gt.geolocale_id) geolocale_id, count(*) count"
        + " from geolocale g, geolocale_taxon gt, taxon"
        + " where g.id = gt.geolocale_id and taxon.taxon_name = gt.taxon_name"
        + " and g.georank = 'adm1'"
        + " and (gt.taxon_name, g.parent) in (select gt.taxon_name, g.name from geolocale g, geolocale_taxon gt where g.id = gt.geolocale_id and gt.is_endemic = 1)"
        + " and " + PlaceTotals.endemicEligible("taxon")
        + " and " + PlaceTotals.nativeRow("gt")
        + " group by gt.taxon_name having count(*) = 1"
        + " order by geolocale_id";

    private int calcCountryEndemism() {
      s_log.debug("calcCountryEndemism() query:" + COUNTRY_ENDEMIC_SQL);
      return calcEndemism(COUNTRY_ENDEMIC_SQL);
    }

    private int calcAdm1Endemism() {
      return calcEndemism(ADM1_ENDEMIC_SQL);
    }
        
    private int calcEndemism(String query) {
      int c = 0;
      Statement stmt = null;
      ResultSet rset = null;
      try {
        stmt = DBUtil.getStatement(getConnection(), "calcEndemism()");

        //A.log("calcEndemism() query:" + query);
        //AntwebUtil.logShortStackTrace();

        rset = stmt.executeQuery(query);    
        
        int lastGeolocaleId = 0;
        int count = 0;
        while (rset.next()) {
          int geolocaleId = rset.getInt("geolocale_id");
          String taxonName = rset.getString("taxon_name");

          //if (GeolocaleMgr.getGeolocale(geolocaleId).getGeorank().equals("adm1")) A.log("calcEndemism() adm1:" + geolocaleId);

          c += updateGeolocaleTaxonField("endemic", geolocaleId, taxonName);

          // If a break on geolocale, then update the count appropriately.
          if (lastGeolocaleId != 0 && lastGeolocaleId != geolocaleId) {
            // A break has occured.
            c += updateGeolocaleFieldCount("endemic", lastGeolocaleId, count);          
            count = 0;
          }
          // Counted after the break (2026-10-21): it was counted before, so the first species of each
          // place was added to the previous place.
          ++count;
          
          lastGeolocaleId = geolocaleId;          
        }
        // After the loop is complete, update the last record that didn't "break on".
        if (count > 0) {
          c += updateGeolocaleFieldCount("endemic", lastGeolocaleId, count);          
        }        
      } catch (SQLException e) {
        s_log.error("calcEndemism() query:" + query + " e:" + e);
      } finally {
        DBUtil.close(stmt, rset, this, "calcEndemism()");
      }    
      return c;
    }

// ---

    //private static int s_debugCount = 0;
    // Next two methods are used for both endemic and introduced.  
    private int updateGeolocaleFieldCount(String field, int geolocaleId, int count) {
        int c = 0;
        String updateDml = "update geolocale set " + field + "_species_count = ";
        if (geolocaleId == 0) {
          updateDml += 0;
        } else {
          updateDml += count + " where id = " + geolocaleId;
        }

        //if (geolocaleId == 134) {
        //  ++ s_debugCount;
        //  A.log("updateGeolocaleFieldCount() debugCount:" + s_debugCount + "field:" + field + " id:" + geolocaleId + " dml:" + updateDml);
        //}

        Statement stmt = null;
        try {
			stmt = DBUtil.getStatement(getConnection(), "updateGeolocaleFieldCount()");
			c = stmt.executeUpdate(updateDml);
        } catch (SQLException e) {
            s_log.error("updateGeolocaleFieldCount() e:" + e);
        } finally {
            DBUtil.close(stmt, null, this, "updateGeolocaleFieldCount()");
        }
        return c;
    }

    // Will set to true (1)
    private int updateGeolocaleTaxonField(String field, int geolocaleId, String taxonName) {
        int c = 0;
        String updateDml = "update geolocale_taxon set is_" + field + " = "; // will be is_endemic or is_introduced
        if (geolocaleId == 0) {
          updateDml += "false";
        } else {
          updateDml += "true where geolocale_id = " + geolocaleId + " and taxon_name = '" + taxonName + "'"; 
        }
            
        Statement stmt = null;
        try {
			stmt = DBUtil.getStatement(getConnection(), "updateGeolocaleTaxonField()");
			c = stmt.executeUpdate(updateDml);
        } catch (SQLException e) {
            s_log.error("updateGeolocaleTaxonField() e:" + e);
        } finally {
			DBUtil.close(stmt, null, this, "updateGeolocaleTaxonField()");
        }
        return c;
    }

// ----------------

    /**
     * Regions and subregions (Brian Fisher, 2026-10-21, docs/numbers.md Q3: "native species found only in that region"):
     * a name is endemic to a subregion when its native rows (not flagged introduced) on country lists are all in countries
     * of that subregion (country.parent), and to a region when they are all in countries of its subregions; the same
     * taxon conditions as countries (PlaceTotals.endemicEligible) and the same country lists (of any validity, as
     * COUNTRY_ENDEMIC_SQL). A country without a valid subregion counts as outside every subregion. The row must be on the
     * subregion's or region's list. Until 2026-10-28 a subregion or region flagged only the names endemic to one of its
     * countries (calcHigherEndemismCountry, calcHigherEndemismSubregion); a name found in two countries of the same
     * subregion was not endemic to it. (The adm1-to-country step is gone: a name endemic to an adm1 is endemic to its
     * country by ADM1_ENDEMIC_SQL.)
     */
    public static final String[] HIGHER_ENDEMIC_SQL = {higherEndemicSql("subregion"), higherEndemicSql("region")};

    public static String higherEndemicSql(String upper) {
        if (!"subregion".equals(upper) && !"region".equals(upper)) throw new IllegalArgumentException(upper);
        String place = "subregion".equals(upper) ? "s.id" : "r.id";
        return "update geolocale_taxon gt join (select ct.taxon_name, max(" + place + ") uid from geolocale_taxon ct"
            + " join geolocale c on c.id = ct.geolocale_id and c.georank = 'country'"
            + " join taxon t on t.taxon_name = ct.taxon_name"
            + " left join geolocale s on s.name = c.parent and s.georank = 'subregion' and s.is_valid = 1"
            + ("region".equals(upper) ? " left join geolocale r on r.name = s.parent and r.georank = 'region' and r.is_valid = 1" : "")
            + " where " + PlaceTotals.endemicEligible("t") + " and " + PlaceTotals.nativeRow("ct")
            + " group by ct.taxon_name having count(distinct coalesce(" + place + ", 0)) = 1 and min(coalesce(" + place + ", 0)) > 0) x"
            + " on x.uid = gt.geolocale_id and x.taxon_name = gt.taxon_name"
            + " set gt.is_endemic = 1";
    }

    public int calcHigherEndemism() {
        int c = 0;
        for (String dml : HIGHER_ENDEMIC_SQL) {
            try (Statement stmt = getConnection().createStatement()) {
                c += stmt.executeUpdate(dml);
            } catch (SQLException e) {
                s_log.error("calcHigherEndemism() dml:" + dml + " e:" + e);
            }
        }
        s_log.debug("calcHigherEndemism() c:" + c);
        return c;
    }
    	
    private void updateColors() throws SQLException {
      String[] colors = HttpUtil.getColors();

      ArrayList<Geolocale> subregionList = GeolocaleMgr.getGeolocales("subregion");    
      int i = 0;
      // A.log("updateColors() subregions:" + subregionList);    

      for (Geolocale subregion : subregionList) {
        //A.log("updateColors() colors:" + colors[i]);    

        updateColor(subregion.getId(), colors[i % colors.length]);
        ++i;      
      }

      ArrayList<Geolocale> regionList = GeolocaleMgr.getGeolocales("region");    
      i = 0;
      for (Geolocale region : regionList) {
        updateColor(region.getId(), colors[i % colors.length]);
        ++i;      
      }
    }

    private void updateColor(int id, String color) throws SQLException {
      UtilDb utilDb = new UtilDb(getConnection());
      utilDb.updateField("geolocale", "chart_color", "'" + color + "'", "id = " + id );
    }

    public String finish() throws SQLException {
        for (Geolocale region : GeolocaleMgr.getGeolocales("region")) {
            updateValidSpeciesCount(region.getId());
        }
        for (Geolocale subregion : GeolocaleMgr.getGeolocales("subregion")) {
            updateValidSpeciesCount(subregion.getId());
        }
        for (Geolocale country : GeolocaleMgr.getGeolocales("country")) {
          updateValidSpeciesCount(country.getId());
        }
        for (Geolocale adm1 : GeolocaleMgr.getGeolocales("adm1")) {
            updateValidSpeciesCount(adm1.getId());
        }

        //if (AntwebProps.isDevMode()) return "Geolocale Finished (early in dev)";

        // Why like this? Doesn't seem right.
        for (Geolocale subregion : GeolocaleMgr.getGeolocales("subregion")) {
            finish(subregion.getId());
        }
        return "Geolocale Finished";
    }

    private String finish(int geolocaleId) throws SQLException {
        updateCountableTaxonData(geolocaleId);
        // Valid species and subspecies (2026-10-21): until then only finish() wrote it, and nothing called
        // finish(), so every geolocale kept the number of the last time someone ran it by hand.
        updateValidSpeciesCount(geolocaleId);
        // imaged_specimen_count: PlaceImageCountDb (nightly set 4, Recalculate), labels not counted.
        makeCharts(geolocaleId);
      return "Geolocale Finished:" + geolocaleId;
    }

    private void updateCountableTaxonData(int geolocaleId) throws SQLException {
        // Subfamilies (2026-10-20), Genera and Species (2026-10-21): counted directly as the rows of that
        // rank on the place's list with a counted status (PlaceTotals). The old roll-up, sum(genus_count) or
        // sum(species_count) over the list rows, was wrong whenever a row count was stale or of the wrong
        // rank (Subfamilies 0 on staging's Madagascar with 8 subfamilies listed). Checked by CountInvariants.
        PlaceTotals.writeListedCounts(getConnection(), PlaceTotals.GEOLOCALE, "" + geolocaleId);
    }    
      
    /** Subfamily rows on the geolocale's list whose taxon has a counted status (PlaceTotals). */
    int getListedSubfamilyCount(int geolocaleId) throws SQLException {
        return PlaceTotals.count(getConnection(), PlaceTotals.listedCountSql(PlaceTotals.GEOLOCALE, PlaceTotals.SUBFAMILY), "" + geolocaleId);
    }

    public String getSpecimenLocaleClause(Geolocale geolocale) {
      String clause = null;
      
      if ("adm1".equals(geolocale.getGeorank())) {
        // B26, fixed 2026-11-09: the state's country and name
        clause = " country = " + DBUtil.sqlLiteral(geolocale.getParent()) + " and adm1 = " + DBUtil.sqlLiteral(geolocale.getName());
        //A.log("getSpecimenLocaleClause() clause:" + clause);
      } else {

        String countryList = getCountryList(geolocale);
        if (countryList == null) {
          s_log.info("getImagedSpecimenCount() geolocale:" + geolocale + " id:" + geolocale.getId() + " No Country List.");
          return null;
        }
        clause = " country in " + countryList;
      }   
      return clause;
    }

    private String getCountryList(Geolocale geolocale) {
      String countryList = "";
      String query = null;
      Statement stmt = null;
      ResultSet rset = null;
      try {
        stmt = DBUtil.getStatement(getConnection(), "getCountryList()");

        if ("region".equals(geolocale.getGeorank())) {
          query = "select distinct country.name from geolocale region, geolocale subregion, geolocale country " 
            + " where region.name = subregion.parent and subregion.name = country.parent "
            + " and country.name not like \"%'%\""
            + " and region.id = " + geolocale.getId();
        } else {
          if ("subregion".equals(geolocale.getGeorank())) {
            query = "select distinct country.name from geolocale subregion, geolocale country " 
              + " where subregion.name = country.parent "
              + " and country.name not like \"%'%\""
              + " and subregion.id = " + geolocale.getId();
          } else {
            if ("country".equals(geolocale.getGeorank())) {
              query = "select distinct country.name from geolocale country " 
                + " where country.name not like \"%'%\""
                + "   and country.id = " + geolocale.getId();
            } else {
              s_log.error("getCountryList() unsupported georank:" + geolocale.getGeorank());
              return null;
            }
          }
        }
        
        //A.log("getCountryList() rank:" + geolocale.getGeorank() + " query:" + query);
        rset = stmt.executeQuery(query);
      
        int i = 0;
        while (rset.next()) {
          if (i == 0) countryList += "('";
          if (i > 0) countryList += ",'";
          countryList += rset.getString("name");
          countryList += "'";
          ++i;
        }
        countryList += ")";

        if (i == 0) return null;

        //A.log("getCountryList() countryList:" + countryList);       
      } catch (SQLException e) {
        s_log.error("getCountryList() e:" + e);
      } finally {
        DBUtil.close(stmt, rset, "getCountryList()");
      } 
      return countryList;    
    }

    private void updateValidSpeciesCount(int geolocaleId) throws SQLException {
        PlaceTotals.writeValidSpecies(getConnection(), PlaceTotals.GEOLOCALE, "" + geolocaleId);
    }

    private int getValidSpeciesCount(int geolocaleId) {
        int validSpeciesCount = 0;
        String query = null;
        Statement stmt = null;
        ResultSet rset = null;
        try {
            stmt = DBUtil.getStatement(getConnection(), "getValidSpeciesCount()");

            query = "select count(*) count from taxon, geolocale_taxon gt where taxon.taxon_name = gt.taxon_name"
                    + " and taxarank in ('species', 'subspecies') and status = 'valid' and fossil = 0"
                    + " and geolocale_id = " + geolocaleId;

            rset = stmt.executeQuery(query);
            while (rset.next()) {
                validSpeciesCount = rset.getInt("count");
            }

        } catch (SQLException e2) {
            s_log.error("getValidSpeciesCount() e:" + e2 + " query:" + query);
        } finally {
            DBUtil.close(stmt, rset, "getValidSpeciesCount()");
        }
        if (geolocaleId == 172) s_log.debug("getValidSpeciesCount() id:" + geolocaleId + " count:" + validSpeciesCount);

        return validSpeciesCount;
    }
        
    // --- Charts ---
        
    public void makeCharts() throws SQLException {
      for (Geolocale subregion : GeolocaleMgr.getGeolocales("subregion")) {
        makeCharts(subregion.getId());
      }  
    }     
            
    // The two pies (PlaceTotals.speciesPieSql, specimenPieSql; 2026-10-21): "Species per Subfamily" adds up
    // to Species (it counted rank species only, no subspecies), "Specimens per Subfamily" to Specimens.
    public void makeCharts(int geolocaleId) throws SQLException {
      PlaceTotals.writePies(getConnection(), PlaceTotals.GEOLOCALE, "" + geolocaleId);
    }


/*
mysql> select count(distinct parent, taxon_name, georank) from geolocale g, geolocale_taxon gt where gt.geolocale_id = g.id;
| count(distinct parent, taxon_name, georank) |
+---------------------------------------------+
|                                       73658 |

mysql> select distinct parent, taxon_name, georank from geolocale g, geolocale_taxon gt where gt.geolocale_id = g.id;
...
| Zimbabwe                         | pseudomyrmecinaetetraponera gerdae                          | adm1      |
+----------------------------------+-------------------------------------------------------------+-----------+
90623 rows in set (0.48 sec)

mysql> select count(*) from geolocale g, geolocale_taxon gt where gt.geolocale_id = g.id group by parent, taxon_name, georank;
90623 rows in set (1.51 sec)


Use this query to drive the creation of a HashMap
    select parent, taxon_name, georank from geolocale g, geolocale_taxon gt where gt.geolocale_id = g.id group by parent, taxon_name, georank;
For each value fetched from
    getChildrenWithTaxon(String taxonName, String georank, Geolocale parent)
insert into the HashMap using a string joined key. Akin to this:
    String key = String.join(":", type, subType, id) ;
    productMap.put(key, product);
Have parallel methods:
    getChildrenWithTaxon(String taxonName, String georank, Geolocale parent)      // used to fetch from HashMap or DB, for app use.
    getChildrenWithTaxonDB(String taxonName, String georank, Geolocale parent)    // used to build the HashMap
    getChildrenWithTaxonHash(String taxonName, String georank, Geolocale parent)    // used to fetch from the HashMap

*/



    // Interface to rest of application.
    public ArrayList<Geolocale> getChildrenWithTaxon(String taxonName, String georank, Geolocale parent) {
        ArrayList<Geolocale> children = null;

        //A.log("getChildrenWithTaxon() taxonName:" + taxonName + " georank:" + georank + " parent:" + parent);
        //A.log("getChildrenWithTaxon() shortStackTrace: " + AntwebUtil.getShortStackTrace());

        String parentName = null;
        if (parent == null) {
            //s_log.error("getChildrenWithTaxon() taxonName:" + taxonName + " georank:" + georank + " parent:" + parent);
        } else {
            parentName = parent.getName();   // as the hash keys and the bound query below (no escaping)
        }
        //s_log.info("getChildrenWithTaxon() taxonName:" + taxonName + " georank:" + georank + " parent:" + parent);

        boolean isDebug = ServerDebug.isDebug("isDebug");

        boolean useHash = true;
        boolean usedHash = false;
        if (useHash) {
            children = getChildrenWithTaxonHash(taxonName, georank, parentName);
            if (children != null) usedHash = true;
        }
            //} else {
        if (children == null && !s_buildComplete) {   // || isDebug)
            children = getChildrenWithTaxonDB(taxonName, georank, parentName);
        }

        if (children == null) return new ArrayList<>();

        if (isDebug) {
            //s_log.warn("getChildrenWithTaxon() buildComplete:" + s_buildComplete + " useHash:" + useHash + " usedHash:" + usedHash + " children:" + children);
            s_log.warn("getChildrenWithTaxon() taxonName:" + taxonName + " georank:" + georank + " parent:" + parent + " children:" + children);
        }

        return children;
    }

    // To support Change View options
	private ArrayList<Geolocale> getChildrenWithTaxonDB(String taxonName, String georank, String parentName) {
        ArrayList<Geolocale> geolocales = new ArrayList<>();
        PreparedStatement stmt = null;
        ResultSet rset = null;
        // Bound values (2026-10-27): a name with an apostrophe (Cote d'Ivoire) made the query fail, so its adm1s
        // were never offered.
		String query = "select name, id, georank, parent"
		   + " from geolocale g, geolocale_taxon gt" 
		   + " where gt.geolocale_id = g.id"
		   + "  and gt.taxon_name = ?"
		   + " and g.georank = ?";
         if (parentName != null) {
             query += " and g.parent = ?";
         }

 	    query += " order by name";
        try {
            Geolocale geolocale = null;

            stmt = getConnection().prepareStatement(query);
            stmt.setString(1, taxonName);
            stmt.setString(2, georank);
            if (parentName != null) stmt.setString(3, parentName);
            rset = stmt.executeQuery();

            while (rset.next()) {
              geolocale = null;
              //String georank = rset.getString("georank");
              if ("region".equals(georank)) geolocale = new Region();
              if ("subregion".equals(georank)) geolocale = new Subregion();
              if ("country".equals(georank)) geolocale = new Country();
              if ("adm1".equals(georank)) geolocale = new Adm1();
              
              geolocale.setGeorank(georank);
              geolocale.setId(rset.getInt("id"));
              geolocale.setName(rset.getString("name"));
              geolocale.setParent(rset.getString("parent"));
              geolocales.add(geolocale);
            }
        } catch (SQLException e) {
            s_log.error("getChildrenWithTaxon() for taxonName:" + taxonName + " query:" + query + " e:" + e);
            //throw e;
        } finally {
            DBUtil.close(stmt, rset, this, "getChildrenWithTaxon()");
        }  
        //A.log("getChidrenWithTaxon() size:" + geolocales.size() + " query:" + query);          
        return geolocales;
	 }

    // HashMap implementation.
    private static HashMap<String, ArrayList<Geolocale>> childrenWithTaxonHash = null;
    private static boolean s_buildComplete = false;

    public static void buildGetChildrenWithTaxonHash(Connection connection) {
        // Built aside and then put in place: pages read the map meanwhile (it was emptied and filled while in use).
        HashMap<String, ArrayList<Geolocale>> hash = new HashMap<String, ArrayList<Geolocale>>();

        GeolocaleDb geolocaleDb = new GeolocaleDb(connection);

            Statement stmt = null;
            ResultSet rset = null;
            try {
                stmt = DBUtil.getStatement(connection, "buildGetChildrenWithTaxonHash()");
                String query = "select taxon_name, georank, parent from geolocale g, geolocale_taxon gt where gt.geolocale_id = g.id group by parent, taxon_name, georank";
                rset = stmt.executeQuery(query);
                while (rset.next()) {
                    String taxonName = rset.getString("taxon_name");
                    String georank = rset.getString("georank");
                    String parentName = rset.getString("parent");

                    String key = String.join(":", taxonName, georank, parentName);

                    ArrayList<Geolocale> childrenArray = geolocaleDb.getChildrenWithTaxonDB(taxonName, georank, parentName);

                    hash.put(key, childrenArray);
                }
                childrenWithTaxonHash = hash;
                s_buildComplete = true;
            } catch (Exception e) {
                s_log.error("buildGetChildrenWithTaxonHash() e:" + e);
            } finally {
                DBUtil.close(stmt, rset, "buildGetChildrenWithTaxonHash()");
            }
            //A.log("buildGetChildrenWithTaxonHash() size:" + childrenWithTaxonHash.size());
    }

    public ArrayList<Geolocale> getChildrenWithTaxonHash(String taxonName, String georank, String parentName) {
        String key = String.join(":", taxonName, georank, parentName);

        if (childrenWithTaxonHash == null) return null;

        return childrenWithTaxonHash.get(key);
    }


	// ------------------------------------------------------------------




    public ArrayList<Geolocale> getParentlessCountries() {
      ArrayList<Geolocale> parentlessCountries = new ArrayList<>();
      Statement stmt = null;
      ResultSet rset = null;
      try {
        stmt = DBUtil.getStatement(getConnection(), "getParentlessCountries()");                        
        String query = "select id, name, source from geolocale where parent is null and georank = 'country' order by name";
        rset = stmt.executeQuery(query);
        while (rset.next()) {
          Geolocale parentlessCountry = new Geolocale();
          parentlessCountry.setId(rset.getInt("id"));
          parentlessCountry.setName(rset.getString("name"));
          parentlessCountry.setSource(rset.getString("source"));
          parentlessCountries.add(parentlessCountry);
        }
      } catch (Exception e) {
        s_log.error("getParentlessCountries() e:" + e);
      } finally {
        DBUtil.close(stmt, rset, "getParentlessCountries()");
      } 
      return parentlessCountries;
    }  
        
    public void addAdm1FromSpecimenData(String adm1, String country, int accessGroupId) {
        String source = "specimen" + accessGroupId;
        String dml = "insert into geolocale (name, georank, parent, source, is_valid, rev) " 
          + " values ('" + AntFormatter.escapeQuotes(adm1) + "', 'adm1', '" + AntFormatter.escapeQuotes(country) + "', '" + source + "', 0, " + AntwebProps.getRev() + ")";

		//A.log("addAddm1FromSpecimenData() 1 adm1:" + adm1 + " country:" + country + " accessGroupId:" + accessGroupId + " x:" + " dml:" + dml);

        Statement stmt = null;
        try {
            stmt = DBUtil.getStatement(getConnection(), "GeolocaleDb.addAdm1FromSpecimenData()");
            int x = stmt.executeUpdate(dml);        

		//A.log("addAddm1FromSpecimenData() 2 adm1:" + adm1 + " country:" + country + " accessGroupId:" + accessGroupId + " x:" + x + " dml:" + dml);

        } catch (SQLIntegrityConstraintViolationException e) {
            // no problem. Set the valid name...
        } catch (SQLException e) {
            s_log.error("addAdm1FromSpecimenData() e:" + e + " dml:" + dml);
        } finally {
            DBUtil.close(stmt, null, "GeolocaleDb.addAdm1FromSpecimenData()");
        }
    }

    public void adjustGeolocale(EditGeolocaleForm form) {
      // Called from the Geolocale Mgr individual update feature.
      List<Object> params = new ArrayList<>();
      params.add(form.isValid());
      params.add(form.isLive());
      String validNameClause = "";
      Geolocale validNameGeolocale = null;
      if (form.getValidNameId() > 0) {
         validNameGeolocale = getGeolocale(form.getValidNameId());
         if (validNameGeolocale != null) { validNameClause = ", valid_name = ?"; params.add(validNameGeolocale.getName()); }
      }
      if (form.getValidNameId() == -1) {
         validNameClause = ", valid_name = null";
      }
      if ("".equals(validNameClause) && form.getValidName() != null) {
         validNameClause = ", valid_name = ?"; params.add(form.getValidName());
      }
      params.add(AntwebProps.getRev());
      params.add(form.getId());
      try {
        executeBound("update geolocale set is_valid = ?, is_live = ?" + validNameClause + ", rev = ? where id = ?", params, "adjustGeolocale()");
      } catch (SQLException e) {
        s_log.warn("adjustGeolocale() e:" + e);
      }
    }




    public void updateRev(int id, int rev) {
	  Statement stmt = null;
	  String dml = null;
	  try {
		stmt = DBUtil.getStatement(getConnection(), "updateRev()");
		dml = "update geolocale set rev = " + rev + " where id = " + id;
		stmt.executeUpdate(dml);

		//A.log("updateRev() dml:" + dml);
	  } catch (SQLException e) {
		s_log.warn("updateRev() e:" + e);
	  } finally {
		DBUtil.close(stmt, "updateRev()");
	  }
    }


    // ---- Bound-parameter helpers ----

    /** Columns the Geolocale Mgr may sort by (request values are never put into SQL). */
    private static final Set<String> ORDER_BY_COLUMNS = Set.of(
        "id", "name", "parent", "is_valid", "valid_name", "is_live", "source", "region", "subregion",
        "bioregion", "alt_bioregion", "georank", "georank_type", "country", "created", "isoCode", "iso3Code",
        "is_un", "is_island", "rev", "subfamily_count", "genus_count", "species_count", "specimen_count", "image_count");

    /** The column for an orderBy value ("isValid", "validName", "g.created", "name"...), or null if not allowed. */
    static String orderByColumn(String orderBy) {
        if (orderBy == null) return null;
        String o = orderBy.trim();
        if (o.startsWith("g.")) o = o.substring(2);
        if ("isValid".equals(o)) o = "is_valid";
        if ("isLive".equals(o)) o = "is_live";
        if ("validName".equals(o)) o = "valid_name";
        return ORDER_BY_COLUMNS.contains(o) ? o : null;
    }

    private static String placeholders(int n) {
        return String.join(", ", Collections.nCopies(n, "?"));
    }

    /** Run an insert, update or delete with bound parameters (String, Boolean, Integer or null). */
    private int executeBound(String sql, List<?> params, String name) throws SQLException {
        PreparedStatement stmt = null;
        try {
            stmt = DBUtil.getPreparedStatement(getConnection(), name, sql);
            for (int i = 0; i < params.size(); i++) {
                Object v = params.get(i);
                if (v == null) stmt.setNull(i + 1, Types.VARCHAR);
                else if (v instanceof Boolean) stmt.setBoolean(i + 1, (Boolean) v);
                else if (v instanceof Integer) stmt.setInt(i + 1, (Integer) v);
                else stmt.setString(i + 1, v.toString());
            }
            return stmt.executeUpdate();
        } finally {
            DBUtil.close(stmt, null, name);
        }
    }
    

    // These are Geolocale with duplicate names.
    public ArrayList<Geolocale> getBlackList() {
      ArrayList<Geolocale> blackList = new ArrayList<>();
      Statement stmt = null;
      ResultSet rset = null;
      try {
        stmt = DBUtil.getStatement(getConnection(), "getBlackList()");                        
        String query = "select id, name, georank from geolocale where name in (select name from geolocale group by name having count(*) > 1) order by georank desc, is_valid desc, name, valid_name";
        rset = stmt.executeQuery(query);
        while (rset.next()) {
          Geolocale geo = new Geolocale();
          geo.setId(rset.getInt("id"));
          geo.setName(rset.getString("name"));
          geo.setGeorank(rset.getString("georank"));
          blackList.add(geo);
        }
      } catch (Exception e) {
        s_log.error("getBlackList() e:" + e);
      } finally {
        DBUtil.close(stmt, rset, "getBlackList()");
      } 
      return blackList;
    }      
 

// --------------- AutoComplete -----------------
    // To support autoComplete search box.
    public List<String> getPlaceNames() {
      return getPlaceNames("");
    }
    public List<String> getPlaceNames(String text) {
      return getPlaceNames(text, false);
    }
    public List<String> getPlaceNames(String text, boolean asHtml) {
        List<String> placeNames = new ArrayList<>();
        String placeName = null;

        PreparedStatement stmt = null;
        ResultSet rset = null;
        String query = "select name, parent, georank from geolocale " 
          + " where name like ?"
          + "   and is_live = 1"
          + " order by georank desc, name, parent"
          ;

        try {            
            stmt = getConnection().prepareStatement(query);
            String t = text == null ? "" : text.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
            stmt.setString(1, "%" + t + "%");
            rset = stmt.executeQuery();

            int count = 0;
            while (rset.next()) {
                placeName = rset.getString("name");
                String parent = rset.getString("parent");
                String georank = rset.getString("georank");
                if ("adm1".equals(georank)) placeName = placeName + ", " + parent;                
                if (asHtml) placeName = "<br><a href='" + AntwebProps.getDomainApp() + "/place.do?placeName=" + Html.escAttr(Html.url(placeName)) + "'>" + Html.esc(placeName) + "</a>";
                placeNames.add(placeName);
            }
        } catch (SQLException e) {
            s_log.error("getPlaceNames() exception:" + e + " query:" + query);
        } finally {
            DBUtil.close(stmt, rset, "this", "getPlaceNames()");
        }
        
        //A.log("getPlaceNames() placeNames:" + placeNames.size() + " query:" + query);        
        return placeNames;    
    }

// --------------- End AutoComplete -----------------

   public void updateGeolocaleParentHierarchy() throws SQLException {

     // First update the subregions of Adm1.
     if (!AntwebProps.isDevModeSkipping()) {
       ArrayList<Geolocale> adm1s = GeolocaleMgr.getAdm1s();
       for (Geolocale adm1 : adm1s) {
         String parentName = adm1.getParent();
         Geolocale parent = GeolocaleMgr.getCountry(parentName);
         String subregion = parent.getParent();
         //A.log("update adm1:" + adm1.getName() + " to have subregion:" + subregion);   
         updateSubregion(adm1.getId(), subregion);    
       }
       GeolocaleMgr.populate(getConnection(), true, false); // force reload, initalRun
     } else {
         s_log.warn("uppdateGeolocaleParentHierarchy() DEV MODE SKIPPING");
     }
          
     // Update all geolocale_taxa where the region is null;
     ArrayList<Geolocale> geolocales = GeolocaleMgr.getGeolocales();     
     for (Geolocale geolocale : geolocales) {
       String subregionName = geolocale.getSubregion();
       Subregion subregion = GeolocaleMgr.getSubregion(subregionName);
       if (subregion == null) {
         //A.log("Subregion is null for subregionName:" + subregionName);
         continue;
       }
       String region = subregion.getRegion();
       //A.log("Update geolocale:" + geolocale.getName() + " set region:" + region + " for subregion:" + subregion);
       updateRegion(geolocale.getId(), region);
     }     
   }
   
    private void updateSubregion(int geolocaleId, String subregion) {
        String updateDml = "update geolocale set subregion = '" + subregion + "' where id = " + geolocaleId; 
            
        Statement stmt = null;
        try {
			stmt = DBUtil.getStatement(getConnection(), "updateSubregion()");
			stmt.executeUpdate(updateDml);
        } catch (SQLException e) {
            s_log.error("updateSubregion() e:" + e);
        } finally {
			DBUtil.close(stmt, null, this, "updateSubregion()");
        }
    }   
    private void updateRegion(int geolocaleId, String region) {
        String updateDml = "update geolocale set region = '" + region + "' where id = " + geolocaleId; 
            
        Statement stmt = null;
        try {
			stmt = DBUtil.getStatement(getConnection(), "updateRegion()");
			stmt.executeUpdate(updateDml);
        } catch (SQLException e) {
            s_log.error("updateRegion() e:" + e);
        } finally {
			DBUtil.close(stmt, null, this, "updateRegion()");
        }
    }   

 }

