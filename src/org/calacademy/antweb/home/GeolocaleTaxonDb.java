package org.calacademy.antweb.home;

import java.util.*;
import java.sql.*;

import java.util.Date;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;

import org.calacademy.antweb.*;
import org.calacademy.antweb.Formatter;
import org.calacademy.antweb.util.*;
import org.calacademy.antweb.geolocale.*;

/**
 * The species lists of countries, adm1s, regions and subregions (table geolocale_taxon). Reads a place's list,
 * a taxon's countries and per-place statistics (statistics.do); inserts, updates and deletes rows for curators
 * (Species List Tool, through SpeciesListDb) and the AntCat import (SpeciesListUpload). Nightly set 2:
 * generateGeolocaleTaxaFromSpecimens rebuilds the specimen rows, without the names in geolocale_taxon_dispute.
 * Admin repairs through utilData.do (parentage checks, geolocaleTaxonFix). Tables geolocale_taxon,
 * geolocale_taxon_dispute, specimen, taxon. Docs: docs/flows/nightly.md (set 2), docs/numbers.md.
 * Tests: CuratorTaxonSetTest, tests/e2e/test_curator_species_lists.py.
 */
public class GeolocaleTaxonDb extends EditableTaxonSetDb {
    
    private static final Log s_log = LogFactory.getLog(GeolocaleTaxonDb.class);
        
    public GeolocaleTaxonDb(Connection connection) {
      super(connection);
    }
    
/*
  Called from SpeciesListMapping on the save function.
  When removing a taxon from geolocale_taxon, if it is a morpho, if it is removed from the only
  geolocale it is in, then delete the taxon too (if it has no specimens).
  Allow the description_edit to be orphaned. This was ProjTaxonDb documentation.  Uncertain.

Description of Source.

NO! This is not true now:
"specimen" is king. They get blown away and recreated from specimen data. We like that.
* - No longer is specimen king. We do not rename curator to specimen as we tried. Curator is king.

We never blow away "speciesList" or "curator" records. But specimen can overwrite, and then be blown away.
  These will be displayed on the site as "Curator".

"antwiki" can be blown away, but will not overwrite the source of specimen.
  These will be displayed on the site as "Literature".
*/

    // --------------------------------------------------------------------------------------
    // Satisfies the abstract method of EditableTaxonSetDb.
    public TaxonSet get(String speciesListName, String taxonName) throws SQLException {
        int geolocaleId = GeolocaleMgr.getGeolocaleId(speciesListName);
        return get(geolocaleId, taxonName);
    }

    public TaxonSet get(int geolocaleId, String taxonName) throws SQLException {
        String query;
        GeolocaleTaxon geolocaleTaxon = null;
        Statement stmt = null;
        ResultSet rset = null;
        try {

            stmt = DBUtil.getStatement(getConnection(), "get()");
            query = "select geolocale_id, taxon_name, source, rev, is_introduced "
               + " from geolocale_taxon " 
               + " where geolocale_id = " + geolocaleId
               + " and taxon_name = " + DBUtil.sqlLiteral(taxonName);

            rset = stmt.executeQuery(query);
            while (rset.next()) {
                geolocaleTaxon = new GeolocaleTaxon();
                geolocaleTaxon.setGeolocaleId(rset.getInt("geolocale_id"));
                geolocaleTaxon.setTaxonName(rset.getString("taxon_name"));
                geolocaleTaxon.setSource(rset.getString("source"));
                geolocaleTaxon.setRev(rset.getInt("rev"));
                geolocaleTaxon.setIsIntroduced(rset.getInt("is_introduced") == 1);

                if (geolocaleTaxon.getGeolocaleId() == 10) s_log.debug(" get() Mayotte introduced:" + geolocaleTaxon.getIsIntroduced());
            }
          //A.log("getTaxonSet() query:" + query);


        } catch (SQLException e) {
            s_log.error("get() e:" + e);
            throw e;
        } finally {
            DBUtil.close(stmt, "get()");
        }
        return geolocaleTaxon;
    }

    public ArrayList<TaxonSet> getTaxonSetList(String taxaRank, int geolocaleId) throws SQLException {
        ArrayList<TaxonSet> taxonSetList = new ArrayList<>();
        String query;
        Statement stmt = null;
        ResultSet rset;
        try {

            stmt = DBUtil.getStatement(getConnection(), "getTaxonSetList()");
            query = "select gt.geolocale_id, gt.taxon_name, gt.source, gt.rev, gt.is_introduced "
                    + " from geolocale_taxon gt, taxon "
                    + " where taxon.taxon_name = gt.taxon_name "
                    + "  and taxon.taxarank = " + DBUtil.sqlQuote(taxaRank)
                    + "  and geolocale_id = " + geolocaleId
                    ;

            rset = stmt.executeQuery(query);
            while (rset.next()) {
                GeolocaleTaxon geolocaleTaxon = new GeolocaleTaxon();
                geolocaleTaxon.setGeolocaleId(rset.getInt("geolocale_id"));
                geolocaleTaxon.setTaxonName(rset.getString("taxon_name"));
                geolocaleTaxon.setSource(rset.getString("source"));
                geolocaleTaxon.setRev(rset.getInt("rev"));
                geolocaleTaxon.setIsIntroduced(rset.getInt("is_introduced") == 1);
                taxonSetList.add(geolocaleTaxon);

                //if (geolocaleTaxon.getGeolocaleId() == 10) A.log(" getTaxonSetList() Mayotte introduced:" + geolocaleTaxon.getIsIntroduced());

            }
        } catch (SQLException e) {
            s_log.error("getTaxonSetList() e:" + e);
            throw e;
        } finally {
            DBUtil.close(stmt, "getTaxonSetList()");
        }
        return taxonSetList;
    }



    // --------------------- Recursive Insertion ---------------------------
    /**    Recursive method. Follow a pattern like this. But, for performance, do not insert a pair as per s_queryGovernor.

      insert species adm1
        insert genus adm1
          insert subfamily adm1
            insert family adm1
      insert species country
        insert genus country
          insert subfamily country
            insert family country
      insert species subregion
        insert genus subregion
          insert subfamily subregion
            insert familly subregion
      insert species region
        insert genus region
          insert subfamily region
            insert familly region
    */    
    // Doubly recursive. Will insert records for all taxon parents and all geolocale parents.

    public void resetQueryGovernors() {
      s_queryInsertGovernor = new HashSet<>();
      s_queryUpdateGovernor = new HashSet<>();
    }
    public void clearQueryGovernors() {
      s_queryInsertGovernor = null;
      s_queryUpdateGovernor = null;
    }

    // All insertion should happen here.
    // Satisfies the abstract method of EditableTaxonSetDb.
    // Called from SpeciesListTool and by setTaxonSet() and insertGeolocaleTaxaFromSpecimens() and populateFromAntwikiData(), checkGeolocaleParentage() below.
    public int insert(Overview overview, String taxonName, String source) throws SQLException {
        /*
        if (taxonName.contains("dorylinaecerapachys")) { // && "Madagascar".equals(overview)) {
            A.log("insert('" + overview.getName() + "', '" + taxonName + "', '" + source + "')");
            if ("Madagascar".equals(overview.getName())) {
                AntwebUtil.logStackTrace();
            }
        }*/
        //s_log.warn("insert() taxonName:" + taxonName);

      Geolocale geolocale = (Geolocale) overview;

      // it is a genus or subfamily. Record it in the list so that we can efficiently avoid re-queries.
      String key = geolocale.getId() + taxonName;
      
      // If a method is using the queryGovernor to save time on insertions
      //   it must call resetQueryGovernor beforehand and clearQueryGovernor afterwards.
      if (s_queryInsertGovernor != null) {
        if (s_queryInsertGovernor.contains(key)) {
          return 0;
        }
        s_queryInsertGovernor.add(key);
      }

      int insertCount = 0;    

      TaxonSet dispute = new GeolocaleTaxonLogDb(getConnection()).getDispute(geolocale.getId(), taxonName);  
      if (dispute != null) {
        //A.log("insert() DISPUTE geolocaleId:" + geolocale.getId() + " taxonName:" + taxonName);
        return 0;
      }

      try {
		  insertCount = insertItem(geolocale, taxonName, source);

	      if (!source.contains(TaxonSet.PROXY)) source = TaxonSet.PROXY + source;
	
		  // Lists add up upward (D-749). A state's specimen reaches its country by the country's own row of the daily
		  // update; a curator's entry for a state has no such row, so it goes up here (Brian Fisher, 31 Dec 2026).
		  boolean stateEntryOfACurator = "adm1".equals(geolocale.getGeorank()) && Taxon.isSpeciesOrSubspecies(taxonName) && CuratorEntryKept.isCuratorsOwn(source.startsWith(TaxonSet.PROXY) ? source.substring(TaxonSet.PROXY.length()) : source);
		  if (stateEntryOfACurator || (!"adm1".equals(geolocale.getGeorank()) && !"region".equals(geolocale.getGeorank()))) {
			// The parent of a state is a country: found among the countries, since a state can have the name of a region
			Geolocale parentGeolocale = stateEntryOfACurator ? GeolocaleMgr.getValidCountry(geolocale.getParent())
			    : GeolocaleMgr.getGeolocale(geolocale.getParent());
			if (parentGeolocale == null) {
			  s_log.debug("insert() parent is null for parent:" + geolocale.getName() + "!");
			  return insertCount;
			}
			// The rows a state's entry adds above it carry their own insert_method, so they can be told apart
			// from a curator's entry for the country itself (and taken out again: db/upgrade, D-749).
			String methodBefore = m_insertMethod;
			if (stateEntryOfACurator) m_insertMethod = STATE_ENTRY_UP;
			try {
			  insertCount += insert(parentGeolocale, taxonName, source); // parent geolocale recursive call.
			} finally {
			  m_insertMethod = methodBefore;
			}
		  }
	  
		  if ("formicidae".equals(taxonName)) {
			//A.log("insert() formicidae. name:" + geolocale.getName() + " id:" + geolocale.getId() + " insertCount:" + insertCount);
			return insertCount;
		  }
	  
		  String parentTaxonName = Taxon.getParentTaxonNameFromName(taxonName);
		  if (parentTaxonName == null || parentTaxonName.equals(taxonName)) {
			//String parentTaxonName = TaxonMgr.getTaxon(taxonName).getParentTaxonName();      
			//A.log("insert() parentTaxonName:" + parentTaxonName + " for taxonName:" + taxonName);
			return insertCount;
		  }

		  insertCount += insert(geolocale, parentTaxonName, source); // parent taxon recursive call

      } catch (Exception e) {      
        s_log.debug("insert() e:" + e);
        throw e;
      }
      
      return insertCount;
    }
    
     // All updates should happen here? Recursive.
    public int update(Overview overview, String taxonName, String source) throws SQLException {
        /*
          if (taxonName.contains("dorylinaecerapachys")) {
            s_log.warn("update() name:" + overview.getName() + "' taxonName:" + taxonName + " source:" + source );
            AntwebUtil.logStackTrace();
        } */

      Geolocale geolocale = (Geolocale) overview;

      // it is a genus or subfamily. Record it in the list so that we can efficiently avoid re-queries.
      String key = geolocale.getId() + taxonName;
      
      // If a method is using the queryGovernor to save time on insertions
      //   it must call resetQueryGovernor beforehand and clearQueryGovernor afterwards.
      if (s_queryUpdateGovernor != null) {
        if (s_queryUpdateGovernor.contains(key)) {
          return 0;
        }
        s_queryUpdateGovernor.add(key);
      }

      int updateCount = 0;    

      try {
		  updateCount = updateItem(geolocale.getId(), taxonName, source);

	      if (!source.contains(TaxonSet.PROXY)) source = TaxonSet.PROXY + source;
	
		  if (!"adm1".equals(geolocale.getGeorank()) && !"region".equals(geolocale.getGeorank())) {
			Geolocale parentGeolocale = GeolocaleMgr.getGeolocale(geolocale.getParent());
			if (parentGeolocale == null) {
			  s_log.debug("update() parent is null for parent:" + geolocale.getName() + "!");
			  return updateCount;
			}
			updateCount += update(parentGeolocale, taxonName, source); // parent geolocale recursive call.
		  }
	  
		  if ("formicidae".equals(taxonName)) {
			//A.log("insert() formicidae. name:" + geolocale.getName() + " id:" + geolocale.getId() + " insertCount:" + insertCount);
			return updateCount;
		  }
	  
		  String parentTaxonName = Taxon.getParentTaxonNameFromName(taxonName);
		  if (parentTaxonName == null || parentTaxonName.equals(taxonName)) {
			//String parentTaxonName = TaxonMgr.getTaxon(taxonName).getParentTaxonName();      
			//A.log("insert() parentTaxonName:" + parentTaxonName + " for taxonName:" + taxonName);
			return updateCount;
		  }

		  updateCount += update(geolocale, parentTaxonName, source); // parent taxon recursive call

      } catch (Exception e) {      
        s_log.debug("update() e:" + e);
        throw e;
      }
      
      return updateCount;
    }

    // Preferred method
    public int delete(Overview overview, String taxonName) throws SQLException {
      // By id (2026-11-02): a place found again by its name could be another place of that name (an adm1 "Georgia").
      if (overview instanceof Geolocale) return delete("" + ((Geolocale) overview).getId(), taxonName);
      return delete(overview.getName(), taxonName);
    }

    // Satisfies the abstract method of EditableTaxonSetDb.
    public int delete(String speciesListName, String taxonName) throws SQLException {
        
      int geolocaleId = GeolocaleMgr.getGeolocaleId(speciesListName);
      int c = 0;  
      String delete = null;
      ResultSet rset1 = null;
      Statement stmt1 = null;
      try {
        stmt1 = DBUtil.getStatement(getConnection(), "delete()");

        delete = "delete from geolocale_taxon " 
          + " where geolocale_id = " + geolocaleId 
          + "   and taxon_name = " + DBUtil.sqlLiteral(taxonName);
        //A.log("removeFromTaxonSet() 1 delete:" + delete);
        c = stmt1.executeUpdate(delete);
        CuratorEntryKept.forget(getConnection(), geolocaleId, taxonName);   // removed by a curator: not put back (D-754)

        // if taxon is in no other geolocale
        // and has no specimens!? then delete the taxon outright, and the allantweb
        // projTaxon record.
        String query = "select count(geolocale_id) from geolocale_taxon " 
          + " where taxon_name = " + DBUtil.sqlLiteral(taxonName);

        //A.log("delete() 2 query:" + query);

        rset1 = stmt1.executeQuery(query);
        while (rset1.next()) {
          int count = rset1.getInt(1);
          if (count == 0) {  // Apparently not in worldants or any other project

            query = "select count(code) from specimen "
              + " where taxon_name = " + DBUtil.sqlLiteral(taxonName);

            //A.log("delete() 3 query:" + query);

            try (Statement stmt2 = getConnection().createStatement(); ResultSet rset2 = stmt2.executeQuery(query)) {
              while (rset2.next()) {
                // Only a morphotaxon is deleted outright, as when it is removed from a project list
                // (ProjTaxonDb.delete): a valid or AntCat name (or a genus, which has no specimens filed under
                // its own name) stays in the taxon table. Nor while a project, bioregion or museum list holds it:
                // deleteTaxon removes every project row (a curated project lost the name with the country row).
                TaxonDb taxonDb = new TaxonDb(getConnection());
                if (rset2.getInt(1) == 0 && Taxon.isMorpho(taxonName) && !taxonDb.isOnAnyList(taxonName)) {
                  taxonDb.deleteTaxon(taxonName);
                }
              }
            }
          }
        }        
      } catch (SQLException e) {
        s_log.error("delete() geolocaleId:" + geolocaleId + " e:" + e + " delete:" + delete);
        throw e;
      } finally {
        DBUtil.close(stmt1, rset1, "this", "delete()");
      }  
      return c;      
    }    

    // Satisfies the abstract method of EditableTaxonSetDb.
    public boolean hasTaxonSetSpecies(String speciesListName, String genus) throws SQLException {
        int geolocaleId = GeolocaleMgr.getGeolocaleId(speciesListName);
        String fromWhereClause = "from geolocale_taxon where geolocale_id = " + geolocaleId;
        return super.hasTaxonSetSpecies(speciesListName, genus, fromWhereClause);
    }
    // Satisfies the abstract method of EditableTaxonSetDb.
    public boolean hasTaxonSetGenera(String speciesListName, String subfamily) throws SQLException {
        int geolocaleId = GeolocaleMgr.getGeolocaleId(speciesListName);
        String fromWhereClause = "from geolocale_taxon where geolocale_id = " + geolocaleId;
        return super.hasTaxonSetGenera(speciesListName, subfamily, fromWhereClause);
    }


	 
// ------------------------- support methods -----------------------------
    private boolean hasItem(int id, String taxonName) throws SQLException {
        String query;
        Statement stmt = null;
        try {
            stmt = DBUtil.getStatement(getConnection(), "hasItem()");
            query = "select 'x' as x from geolocale_taxon"
               + " where geolocale_id = " + id
               + " and taxon_name = " + DBUtil.sqlLiteral(taxonName);
            ResultSet rset = stmt.executeQuery(query);
            while (rset.next()) {
                String x = (String) rset.getObject("x");
                return true;
            }
            stmt.close();
        } catch (SQLException e) {
            s_log.error("hasItem() id:" + id + " taxonName:" + taxonName);
            throw e;
        } finally {
            DBUtil.close(stmt, "hasItem()");
        }
        //A.log("hasItem() exists:" + exists + " query:" + query);
        return false;    
    }
    
    static boolean isPassedUpCuratorSource(String source) {
        return source != null && source.startsWith(TaxonSet.PROXY) && CuratorEntryKept.isCuratorsOwn(source.substring(TaxonSet.PROXY.length()));
    }

    private void makeCuratorsOwn(int geolocaleId, String taxonName, String source) throws SQLException {
        try (PreparedStatement stmt = getConnection().prepareStatement("update geolocale_taxon set source = ?, insert_method = 'insertItem'"
                + " where geolocale_id = ? and taxon_name = ?")) {
            stmt.setString(1, source);
            stmt.setInt(2, geolocaleId);
            stmt.setString(3, taxonName);
            stmt.executeUpdate();
        }
    }

    /** insert_method of the rows insertItem writes: STATE_ENTRY_UP while a curator's entry for a state is passed up. */
    public static final String STATE_ENTRY_UP = "stateEntryUp";
    private String m_insertMethod = "insertItem";

    // Only to be used by the recursive insert above, which takes care of parents.
    private int insertItem(Geolocale geolocale, String taxonName, String source) throws SQLException {

        /*
        if (taxonName.contains("podzolica")) {
          A.log("insertItem(" + geolocale.getId() + ", " + taxonName + ", " + source + ")");
          //AntwebUtil.logStackTrace();
        }
        */

        // We can't insert. Already exists. Update source if priority allows.
		TaxonSet taxonSet = get(geolocale.getId(), taxonName);
		if (taxonSet != null) {
            // A curator's own entry for this place replaces a row that a place below passed up ("proxy" + a curator's
            // source): the name is then here in its own right and stays when the entry below is removed (D-758).
            if (CuratorEntryKept.isCuratorsOwn(source) && isPassedUpCuratorSource(taxonSet.getSource())) {
              makeCuratorsOwn(geolocale.getId(), taxonName, source);
              return 0;
            }
            if (Source.aTrumpsB(source, taxonSet.getSource())) {
              // The curator's entry is kept beside the stronger source (CuratorEntryKept, D-754)
              CuratorEntryKept.keep(getConnection(), geolocale.getId(), taxonName, taxonSet.getSource(), source);
              update(geolocale, taxonName, source);  
            }
            // Not the other order: a name that a specimen or AntCat put on the list first is not made a curator's
            // entry here. The Species List Tool shows such a name ticked and writes every ticked name again at each
            // save (SpeciesListDb.saveTaxonSet), so that would turn a whole list into curator's entries, and a
            // red-flagged specimen alone would then keep its name on the list (D-754, D-755).
            return 0;
        }          

/*	        
    // Brian:  record was showing up in Madagascar because myrmicinaepyramica hoplites is found in Madagascar according to Antcat and it's current valid name is myrmicinaestrumigenys hoplites. Let me know how you would like that handled.
	at org.calacademy.antweb.home.GeolocaleTaxonDb.insert(GeolocaleTaxonDb.java:146)
	at org.calacademy.antweb.home.GeolocaleTaxonDb.setTaxonSet(GeolocaleTaxonDb.java:389)
	at org.calacademy.antweb.upload.SpeciesListUpload.importSpeciesList(SpeciesListUpload.java:693)
        if (false && "myrmicinaestrumigenys hoplites".equals(taxonName) && geolocale.getId() == 7) {
          A.log("insertItem(" + geolocale.getId() + ", " + taxonName + ", " + source + ") taxonSet:" + taxonSet); // Source trumps existing:" + taxonSet.getSource());
          AntwebUtil.logStackTrace();              
        }
*/          
        String dml;
        Statement stmt = null;
        int count = 0;
        try {
            stmt = DBUtil.getStatement(getConnection(), "insertItem()");
            dml = "insert into geolocale_taxon (geolocale_id, taxon_name, insert_method, source)"
              + " values (" + geolocale.getId() + ", " + DBUtil.sqlQuote(taxonName) + ", '" + m_insertMethod + "', " + DBUtil.sqlQuote(source) + ")";

            count = stmt.executeUpdate(dml);
            //A.log("insertItem() id:" + id + " taxonName:" + taxonName + " source:" + source + " count:" + count);
	    } catch (SQLException e) {
          s_log.debug("insertItem() e:" + e + " source:" + source);
          throw e;
        } finally {
            DBUtil.close(stmt, "insertItem()");
        }
        return count;   		
	}

    // insert or update as necessary.
	public int setTaxonSet(Geolocale geolocale, String taxonName, String source) throws SQLException {
      int c = 0;
      int geolocaleId = geolocale.getId();
      TaxonSet taxonSet = get(geolocaleId, taxonName);
/*
      if ("dorylinaecerapachys mayri brachynodus".equals(taxonName) && "Madagascar".equals(geolocale.getName())) {
          A.log("setTaxonSet geolocale:" + geolocale + " taxonName:" + taxonName + " taxonSet:" + taxonSet);
      }
*/
      if (taxonSet == null) {
        insert(geolocale, taxonName, source);
      } else {
        if (!source.equals(taxonSet.getSource())) {
          if (Source.aTrumpsB(source, taxonSet.getSource())) {
            s_log.debug("setTaxonSet() calling updateItem (SHOULD BE RECURSIVE?) with geolocaleId:" + geolocaleId + " taxonName:" + taxonName + " source:" + source);
            CuratorEntryKept.keep(getConnection(), geolocaleId, taxonName, taxonSet.getSource(), source);   // D-754
            c = updateItem(geolocaleId, taxonName, source); // *** SHOULD BE RECURSIVE.
          }
        }
      }
      return c;
	}
	
	// *** SHOULD ONLY BE USED BY RECURSIVE ABOVE. NEED TO UPDATE PARENT SOURCE TO BE PROXY...
    private int updateItem(int id, String taxonName, String source) throws SQLException {
        String dml = null;
        Statement stmt = null;
        int count = 0;
        try {
            stmt = DBUtil.getStatement(getConnection(), "updateItem()");

            dml = "update geolocale_taxon set source = " + DBUtil.sqlQuote(source) + " where geolocale_id = " + id
              + " and taxon_name = " + DBUtil.sqlLiteral(taxonName);

//if (!AntwebProps.isDevMode()) // For testing
            count = stmt.executeUpdate(dml);
//else A.log("updateItem() id:" + id + " taxonName:" + taxonName + " source:" + source + " count:" + count);

	    } catch (SQLException e) {
          s_log.debug("updateItem e:" + e + " source:" + source);
          throw e;
        } finally {
            DBUtil.close(stmt, "updateItem()");
        }
        return count;      
	}	

	// *** SHOULD ONLY BE USED BY RECURSIVE ABOVE. NEED TO UPDATE PARENT SOURCE TO BE PROXY...
    protected int deleteItem(int id, String taxonName) throws SQLException {
        String dml = null;
        Statement stmt = null;
        int count = 0;
        try {
            stmt = DBUtil.getStatement(getConnection(), "deleteItem()");

            dml = "delete from geolocale_taxon where geolocale_id = " + id
              + " and taxon_name = " + DBUtil.sqlLiteral(taxonName);
            count = stmt.executeUpdate(dml);
        } finally {
            DBUtil.close(stmt, "deleteItem()");
        }
        return count;
    }    
    	 

    // Satisfies TaxonSetDb abstract method.
    public ArrayList<Taxon> getTaxa(String name) throws SQLException {
        Geolocale geolocale = GeolocaleMgr.getGeolocale(name);  
        
        return super.getTaxa(geolocale);
    }

// -----------------------------------------------------------
    

int s_adm1Specimen = 0;
int s_speciesListTool = 0;
int s_specimen = 0;
int s_other = 0;
int s_found = 0;
int s_notFound = 0;

    private void reportOnTaxonSetItem(String speciesListName, String taxonName) throws SQLException {

        int geolocaleId = GeolocaleMgr.getGeolocaleId(speciesListName);
            
        String query = "";
        Statement stmt = null;
        ResultSet rset = null;
        try {
            stmt = DBUtil.getStatement(getConnection(), "reportOnTaxonSet()");
            query = "select source from geolocale_taxon where geolocale_id = " + geolocaleId + " and taxon_name = " + DBUtil.sqlLiteral(taxonName);

            rset = stmt.executeQuery(query);
            boolean found = false;
            while (rset.next()) {
              found = true;
              String source = (String) rset.getObject("source");
			  if ("specimen".equals(source)) {
			    ++s_specimen;
			  } else if ("specimenListTool".equals(source)) { 
			    ++s_speciesListTool;
			  } if ("adm1Specimen".equals(source)) {
			    ++s_adm1Specimen;
			  } else {
			    ++s_other;
			  }
              s_log.debug("reportOnTaxonSet() taxonName:" + taxonName + " source:" + source);
           }
           //A.log("reportOnTaxonSet() query:" + query);

           if (found) ++s_found; else ++s_notFound;

        } catch (SQLException e) {
            s_log.error("reportOnTaxonSet() e:" + e);
            throw e;
        } finally {
            DBUtil.close(stmt, "reportOnTaxonSet()");
        }
    }
    
    /** Most rows the Taxa outside their native bioregions report lists (the total counts them all). */
    public static final int TAXA_OUTSIDE_SHOWN = 2000;

    public String getTaxaOutsideOfNativeBioregion() throws SQLException {
        StringBuffer buffer = new StringBuffer();
        
        ArrayList<String> taxaOutside = new ArrayList<>();
        HashSet<String> bioregionMapsNotFound = new HashSet<>();
        HashSet<String> genusNotFound = new HashSet<>();
        
        // Loop through all geolocale...
        //String query = "select taxon_name, group_concat(distinct g.bioregion) bioregions from geolocale_taxon gt, geolocale g where gt.geolocale_id = g.id group by taxon_name";
        //String query = "select taxon_name, gt.geolocale_id id, g.name, g.bioregion bioregion, gt.is_introduced from geolocale_taxon gt, geolocale g where gt.geolocale_id = g.id order by g.georank desc, g.name";

String query = "select taxon_name, gt.geolocale_id id, g.name, g.bioregion bioregion from geolocale_taxon gt, geolocale g where gt.geolocale_id = g.id "
+ " and taxon_name not in (select taxon_name from proj_taxon where project_name = 'introducedants') " 
+ " and taxon_name not in (select taxon_name from proj_taxon where project_name = 'fossilants') " 
+ " order by g.georank desc, g.name";

        Statement stmt = null;
        ResultSet rset = null;
        
        int total = 0;
        try {
            String lastGeorank = "";
            stmt = DBUtil.getStatement(getConnection(), "getTaxaOutsideOfNativeBioregion()");

            rset = stmt.executeQuery(query);
            while (rset.next()) {
              
              String taxonName = (String) rset.getObject("taxon_name");
              
              if (!Taxon.isSpeciesOrSubspecies(taxonName)) continue;
              
              String id = "" + rset.getObject("id");
              Geolocale geolocaleOfRow = GeolocaleMgr.getGeolocale(id);
              if (geolocaleOfRow == null) continue; // not in memory (for example not valid)
              String  georank = geolocaleOfRow.getGeorank();
              if (!lastGeorank.equals(georank)) {
                if (total < TAXA_OUTSIDE_SHOWN) buffer.append("<br><br><h2>" + Formatter.initCap(georank) + "</h2>");
                lastGeorank = georank;
              }

              String name = (String) rset.getObject("name");              

/*
              Boolean isIntroduced = (Boolean) rset.getBoolean("is_introduced");
              if (isIntroduced) {
                //A.log("getTaxaOutsideOfNativeBioregion() introduced:" + taxonName);
                continue;
              }
*/

              String genus = Taxon.getGenusTaxonNameFromName(taxonName);
              if (genus == null) {
                genusNotFound.add(taxonName);
                //A.log("getTaxaOutsideOfNativeBioregion() genus not found for taxonName:" + taxonName);
                continue;
              }

              String bioregionMap = new TaxonPropDb(getConnection()).getBioregionMap(genus);
              if (bioregionMap == null) {
                bioregionMapsNotFound.add(genus);
                //A.log("getTaxaOutsideOfNativeBioregion() no bioregionMap found for genus:" + genus);
                continue;
              }

             // String bioregions = (String) rset.getObject("bioregions");
              String bioregion = (String) rset.getObject("bioregion");
			  boolean isNative = TaxonPropMgr.isBioregionNative(bioregion, bioregionMap);
			  if (!isNative) {
                  ++total;
                  if (total > TAXA_OUTSIDE_SHOWN) continue;  // counted, not listed (2026-10-22: page size)
			  
				  //taxaOutside.add(taxonName);
				  String idLink = "<a href='" + AntwebProps.getDomainApp() + "/geolocale.do?id=" + Html.url(id) + "'>" + Html.esc(id) + "</a>";
                  String taxonLink = "<a href='" + AntwebProps.getDomainApp() + "/description.do?taxonName=" + Html.url(taxonName) + "'>" + Html.esc(taxonName) + "</a>";
				  String message = "geolocale:" + Html.esc(name) + "(" + idLink + ") taxonName:" + taxonLink;
				  buffer.append("<br>" + message);
				  s_log.debug("getTaxaOutsideOfNativeBioregion() " + message);
				  //bioregion:" + bioregion + " is not native for genus:" + genus + " bioregionMap:" + bioregionMap);		    
			  }
           }
           String totalStr = "total:" + total;
           if (total > TAXA_OUTSIDE_SHOWN) totalStr += " (the first " + TAXA_OUTSIDE_SHOWN + " are listed above)";
           buffer.append("<br><br>" + totalStr);
           s_log.debug("getTaxaOutsideOfNativeBioregion() " + totalStr);

           String bioregionsNotFound = "bioregionMapsNotFound:" + Html.esc(bioregionMapsNotFound.toString());
           buffer.append("<br><br>" + bioregionsNotFound);           
           s_log.debug("getTaxaOutsideOfNativeBioregion() " + bioregionsNotFound);

           String genusNotFoundStr = "genusNotFound:" + Html.esc(genusNotFound.toString());
           buffer.append("<br><br>" + genusNotFoundStr);
           s_log.debug("getTaxaOutsideOfNativeBioregion() " + genusNotFoundStr);

        } catch (SQLException e) {
            s_log.error("getTaxaOutsideOfNativeBioregion() e:" + e);
            throw e;
        } finally {
            DBUtil.close(stmt, "getTaxaOutsideOfNativeBioregion()");
        }

        return buffer.toString();
    }

// --------------------------------------------------------------------------------------

	public String generateGeolocaleTaxaFromSpecimens() throws SQLException {

        Date startTime = new Date();
        int deleteTotal = 0;
        String deleteMorphoStr = "";
        int insertTotal = 0;

        deleteTotal = deleteGeolocaleTaxaFromSpecimens();
        deleteMorphoStr += deleteUncuratedMorphosWithoutSpecimen();
        // Before the rows from specimens come back: a curator's entry that had become a specimen's row is a curator's
        // again, whether or not the specimen is still there (D-754); and a curator's entry for a state is on its
        // country's list (D-749). The rows from specimens then take their places over them as before.
        clearQueryGovernors();   // what an earlier run on this object remembered as "already inserted" was deleted above
        // What the states' entries put above them is made again every day from the entries that are there today:
        // a name whose only source was a state's entry that a curator has removed leaves the country's list, and a
        // name with another source (a second state, the country's own entry, a specimen) stays (Brian Fisher, 31 Dec 2026).
        java.util.List<String[]> passedUpBefore = deletePassedUpStateEntries();
        int restored = restoreKeptCuratorEntries();
        int passedUp = passUpCuratorEntriesOfStates();
        insertTotal = insertGeolocaleTaxaFromSpecimens();
        // after the rows from specimens are back, so that a row a specimen stands for is neither missed nor recorded as removed
        clearQueryGovernors();
        int[] supported = restoreSupportedPassedUpRows(passedUpBefore);
        deleteMorphoStr += "curatorEntriesRestored:" + restored + " stateEntriesPassedUp:" + passedUp + " (rows before:" + passedUpBefore.size()
            + ", kept for another source:" + supported[0] + ", gone:" + supported[1] + ") ";

        new UtilDb(getConnection()).deleteFrom("geolocale_taxon", "where (geolocale_id, taxon_name) in (select geolocale_id, taxon_name from geolocale_taxon_dispute)");

      return "deleteTotal:" + deleteTotal + " insertTotal:" + insertTotal + " " + deleteMorphoStr;
	}
		
    /**
     * Puts back every kept curator's entry whose row is gone (CuratorEntryKept), with the rows above it as when the
     * curator entered it (insert). Returns the number put back.
     */
    public int restoreKeptCuratorEntries() throws SQLException {
        int count = 0;
        for (CuratorEntryKept.Entry entry : CuratorEntryKept.missing(getConnection())) {
            Geolocale geolocale = GeolocaleMgr.getGeolocale(entry.geolocaleId);
            if (geolocale == null) continue;   // a place no longer in use
            insert(geolocale, entry.taxonName, entry.source);
            ++count;
        }
        if (count > 0) s_log.info("restoreKeptCuratorEntries() put back:" + count);
        return count;
    }

    /** The job name in list_removal_log of a row above a state that lost its source. */
    public static final String JOB_STATE_ENTRY_GONE = "daily update: the province entry behind this row was removed";

    /**
     * Takes out every row that states' entries put above them (insert_method stateEntryUp, still with the source of a
     * row passed up from a curator's entry: species, and the genus and subfamily rows made with them), and returns
     * them as {geolocale_id, taxon_name, source, taxarank, georank}. passUpCuratorEntriesOfStates then makes again those whose
     * state entry is still there, and restoreSupportedPassedUpRows puts back those that something else stands for.
     */
    public java.util.List<String[]> deletePassedUpStateEntries() throws SQLException {
        String where = " gt.insert_method = '" + STATE_ENTRY_UP + "'"
            + " and gt.source in ('proxycurator', 'proxyspeciesList', 'proxyspeciesListTool', 'proxyspeciesListUpload')";
        java.util.List<String[]> rows = new ArrayList<>();
        try (Statement stmt = getConnection().createStatement()) {
            try (ResultSet rset = stmt.executeQuery("select gt.geolocale_id, gt.taxon_name, gt.source, t.taxarank, g.georank from geolocale_taxon gt"
                    + " left join taxon t on t.taxon_name = gt.taxon_name left join geolocale g on g.id = gt.geolocale_id where" + where
                    + " order by gt.geolocale_id, gt.taxon_name")) {
                while (rset.next()) rows.add(new String[] {rset.getString(1), rset.getString(2), rset.getString(3), rset.getString(4), rset.getString(5)});
            }
            stmt.executeUpdate("delete gt from geolocale_taxon gt where" + where);
        }
        return rows;
    }

    /**
     * Of the rows deletePassedUpStateEntries took out that the states' entries did not make again: a row comes back
     * when something else stands for it, namely the same name on the list of a place below (a country's own entry
     * under a subregion's row) or, for a genus, subfamily or family row, a row of the list under it. The others are
     * gone, and recorded in list_removal_log. Lowest rank first, so a genus finds its species, and within a rank the
     * country before its subregion and region, so a row above finds the one below. A row that stands for a curator's
     * entry (own or passed up) comes back as it was; one that stands for something else, such as AntCat, comes back
     * with that source, as insert would have written it, so no list names a curator who is not there.
     * Returns {put back, gone}.
     */
    public int[] restoreSupportedPassedUpRows(java.util.List<String[]> before) throws SQLException {
        int back = 0;
        java.util.List<ListRemovalLog.Entry> gone = new ArrayList<>();
        String[] order = {"subspecies", "species", "genus", "subfamily", "family"};
        // of several rows a row can stand for, a curator's (own or passed up) before the others
        String curatorsFirst = " order by gt.source in ('curator', 'speciesList', 'speciesListTool', 'speciesListUpload', 'proxycurator',"
            + " 'proxyspeciesList', 'proxyspeciesListTool', 'proxyspeciesListUpload') desc, gt.source limit 1";
        try (PreparedStatement there = getConnection().prepareStatement("select 1 from geolocale_taxon where geolocale_id = ? and taxon_name = ?");
             PreparedStatement below = getConnection().prepareStatement("select gt.source from geolocale p join geolocale c on c.parent = p.name and c.is_valid = 1"
                 + " and ((p.georank = 'country' and c.georank = 'adm1') or (p.georank = 'subregion' and c.georank = 'country')"
                 + " or (p.georank = 'region' and c.georank in ('subregion', 'country')))"
                 + " join geolocale_taxon gt on gt.geolocale_id = c.id and gt.taxon_name = ? where p.id = ?" + curatorsFirst);
             PreparedStatement under = getConnection().prepareStatement("select gt.source from geolocale_taxon gt join taxon t on t.taxon_name = gt.taxon_name"
                 + " where gt.geolocale_id = ? and t.parent_taxon_name = ? and t.taxon_name <> ?" + curatorsFirst);
             PreparedStatement put = getConnection().prepareStatement("insert into geolocale_taxon (geolocale_id, taxon_name, insert_method, source)"
                 + " values (?, ?, ?, ?)")) {
            String[] levels = {"country", "subregion", "region"};
            for (String rank : order) {
              for (String level : levels) {
                for (String[] row : before) {
                    String rowRank = row[3] == null ? "species" : row[3];
                    if (!rank.equals(rowRank) && !("family".equals(rank) && !java.util.Arrays.asList(order).contains(rowRank))) continue;
                    String rowLevel = java.util.Arrays.asList(levels).contains(row[4]) ? row[4] : "region";
                    if (!level.equals(rowLevel)) continue;
                    int place = Integer.parseInt(row[0]);
                    there.setInt(1, place);
                    there.setString(2, row[1]);
                    try (ResultSet r = there.executeQuery()) { if (r.next()) continue; }   // made again from a state's entry
                    boolean supported = false;
                    String standsFor = null;
                    boolean speciesRow = "species".equals(rowRank) || "subspecies".equals(rowRank);
                    if (speciesRow) {   // the same name on the list of a place below
                        below.setString(1, row[1]);
                        below.setInt(2, place);
                        try (ResultSet r = below.executeQuery()) { if (supported = r.next()) standsFor = r.getString(1); }
                    } else {            // a genus, subfamily or family row: a row of this list under it
                        under.setInt(1, place);
                        under.setString(2, row[1]);
                        under.setString(3, row[1]);
                        try (ResultSet r = under.executeQuery()) { if (supported = r.next()) standsFor = r.getString(1); }
                    }
                    if (supported) {
                        put.setInt(1, place);
                        put.setString(2, row[1]);
                        // A specimen's source is not taken over: the next daily update deletes every row with it, and only a
                        // row marked stateEntryUp is looked at again, so the name could drop out a day later.
                        boolean asItWas = standsFor == null || standsFor.contains(Source.SPECIMEN) || CuratorEntryKept.isCuratorsOwn(standsFor)
                            || isPassedUpCuratorSource(standsFor);
                        put.setString(3, asItWas ? STATE_ENTRY_UP : "insertItem");
                        put.setString(4, asItWas ? row[2] : standsFor.contains(TaxonSet.PROXY) ? standsFor : TaxonSet.PROXY + standsFor);
                        put.executeUpdate();
                        ++back;
                    } else {
                        gone.add(new ListRemovalLog.Entry(ListRemovalLog.GEOLOCALE, row[0], row[1], row[2], null, JOB_STATE_ENTRY_GONE,
                            "the curator's entry for a province that put this name here is no longer there"));
                    }
                }
              }
            }
        }
        if (!gone.isEmpty()) ListRemovalLog.record(getConnection(), gone);
        if (back > 0 || !gone.isEmpty()) s_log.info("restoreSupportedPassedUpRows() put back:" + back + " gone:" + gone.size());
        return new int[] {back, gone.size()};
    }

    /**
     * A curator's own entry on the list of a state that is not on the country's list is put there, as insert does
     * for a new one since 31 Dec 2026 (D-749): the entries made before that, and any whose row above was removed.
     * Returns the number of state entries passed up.
     */
    public int passUpCuratorEntriesOfStates() throws SQLException {
        java.util.List<Object[]> rows = new ArrayList<>();
        String query = "select gt.geolocale_id, gt.taxon_name, gt.source from geolocale_taxon gt"
            + " join geolocale a on a.id = gt.geolocale_id and a.georank = 'adm1' and a.is_valid = 1"
            + " join geolocale c on c.name = a.parent and c.georank = 'country' and c.is_valid = 1"
            + " join taxon t on t.taxon_name = gt.taxon_name and t.taxarank in ('species', 'subspecies')"   // names, not genus rows
            + " left join geolocale_taxon up on up.geolocale_id = c.id and up.taxon_name = gt.taxon_name"
            + " left join geolocale_taxon_dispute d on d.geolocale_id = c.id and d.taxon_name = gt.taxon_name"
            + " where gt.source in ('curator', 'speciesList', 'speciesListTool', 'speciesListUpload')"
            + " and up.taxon_name is null and d.taxon_name is null order by gt.geolocale_id, gt.taxon_name";
        Statement stmt = null;
        ResultSet rset = null;
        try {
            stmt = DBUtil.getStatement(getConnection(), "passUpCuratorEntriesOfStates()");
            rset = stmt.executeQuery(query);
            while (rset.next()) rows.add(new Object[] {rset.getInt(1), rset.getString(2), rset.getString(3)});
        } finally {
            DBUtil.close(stmt, rset, "this", "passUpCuratorEntriesOfStates()");
        }
        int count = 0;
        for (Object[] row : rows) {
            Geolocale state = GeolocaleMgr.getGeolocale((Integer) row[0]);
            if (state == null) continue;
            Geolocale country = GeolocaleMgr.getValidCountry(state.getParent());
            if (country == null) continue;
            String source = (String) row[2];
            String methodBefore = m_insertMethod;
            m_insertMethod = STATE_ENTRY_UP;
            try {
                insert(country, (String) row[1], source.contains(TaxonSet.PROXY) ? source : TaxonSet.PROXY + source);
            } finally {
                m_insertMethod = methodBefore;
            }
            ++count;
        }
        if (count > 0) s_log.info("passUpCuratorEntriesOfStates() passed up:" + count);
        return count;
    }

    private int deleteSource(String source) throws SQLException {
        String dml = null;
        Statement stmt = null;
        int count = 0;
        try {
            stmt = DBUtil.getStatement(getConnection(), "deleteSource()");

            dml = "delete from geolocale_taxon where source like " + DBUtil.sqlQuote("%" + source + "%");
             // + " and taxon_name in (select taxon_name from taxon where status = 'valid')"; // Why this criteria?
            count = stmt.executeUpdate(dml);

        } finally {
            DBUtil.close(stmt, "deleteSource()");
        }
        return count;
    }
    		
	private int deleteGeolocaleTaxaFromSpecimens() throws SQLException {
	
      int deleteTotal = deleteSource("specimen");
      s_log.debug("specimen deleteTotal:" + deleteTotal);

      return deleteTotal;
	}

    /*
    DML below uses an alias to allow deletion from a table that is also in the subquery.
    */    
    String deleteUncuratedMorphosWithoutSpecimen() throws SQLException {
        return deleteUncuratedMorphosWithoutSpecimen(BlankNameCleanup.isOn());
    }

    // blankSafe: BlankNameCleanup (2026-10-29); the old NOT IN deleted nothing while any specimen had no taxon name.
    public String deleteUncuratedMorphosWithoutSpecimen(boolean blankSafe) throws SQLException {
        String dml 
          = " delete from geolocale_taxon where taxon_name in ("
          + "   select taxon_name from ("
          + "     select t.taxon_name from geolocale_taxon gt, taxon t "
          + "     where gt.taxon_name = t.taxon_name "
          + "     and t.taxarank in ('species', 'subspecies') "
          + "     and t.status = 'morphotaxon' "
          + "     and gt.source = '" + Source.SPECIMEN + "'" // Corrected
          + "     and " + BlankNameCleanup.morphoNoSpecimen(blankSafe)
          + "   ) alias"
          + " )"
          // 2026-10-29: only the rows from specimens; it deleted the curators' rows of the name too (on every place).
          + " and source = '" + Source.SPECIMEN + "'";
        //s_log.warn("deleteUncuratedMorphosWithoutSpecimen() query:" + dml);
        // Brian Fisher, 2026-11-03 (transparency): the rows are recorded before they go (ListRemovalLog), same condition
        ListRemovalLog.recordWhere(getConnection(), ListRemovalLog.GEOLOCALE, "l.source = '" + Source.SPECIMEN + "' and l.taxon_name in"
            + " (select t.taxon_name from taxon t where t.taxarank in ('species', 'subspecies') and t.status = 'morphotaxon' and "
            + BlankNameCleanup.morphoNoSpecimen(blankSafe) + ")", ListRemovalLog.JOB_MORPHO_NO_SPECIMEN, ListRemovalLog.REASON_MORPHO_NO_SPECIMEN);
        Statement stmt = null;
        int c = 0;
        try {
            stmt = DBUtil.getStatement(getConnection(), "deleteUncuratedMorphosWithoutSpecimen()");
            c = stmt.executeUpdate(dml);
        } catch (SQLException e) {
            s_log.error("deleteUncuratedMorphosWithoutSpecimen() e:" + e + " dml:" + dml);
            throw e;
        } finally {
            DBUtil.close(stmt, "deleteUncuratedMorphosWithoutSpecimen()");
        }
        String message = "GeolocaleTaxonDb.deleteUncuratedMorphosWithoutSpecimen:" + c + " ";
        return message;
    }

    public String deleteGeolocaleTaxaWithoutTaxon() throws SQLException {
      String dmlWhereClause = "where taxon_name not in (select taxon_name from taxon)";
      // 2026-11-03 (transparency): recorded before the delete (ListRemovalLog); curators' rows were parked first
      ListRemovalLog.recordWhere(getConnection(), ListRemovalLog.GEOLOCALE, "l.taxon_name not in (select taxon_name from taxon)",
          ListRemovalLog.JOB_NO_TAXON, ListRemovalLog.REASON_NO_TAXON);
      int retVal = new UtilDb(getConnection()).deleteFrom("geolocale_taxon", dmlWhereClause);
      return retVal + " deleteGeolocaleTaxaWithoutTaxon. ";
    }

    private HashSet<String> s_queryInsertGovernor;
    private HashSet<String> s_queryUpdateGovernor;
    public static int s_updateCount = 0;
    private static int s_insertCount = 0;
    private static int s_constraintCount = 0;

    /**
     * Brian Fisher, 2026-10-29 (docs/numbers.md section 5, "a specimen counts at each rank it is identified to"): the
     * country and adm1 lists take valid names only from specimens (the query above), so a genus known in a country only
     * from specimens identified to genus ("Lividopone (indet)", 45 specimens, some from Mozambique) or from names of the
     * other counted statuses (morphospecies, unrecognized, unidentifiable) was on no list: not on the Mozambique genus
     * list, not in its Genera. Its genus row (taxon.parent_taxon_name, an ant genus row of a counted status) is added;
     * the name itself is not. Columns country, adm1, taxon_name: the genus row's name. Red-flagged specimens are left
     * out as above.
     */
    public static final String GENUS_ROWS_STATUSES = "('unrecognized', 'morphotaxon', 'indetermined', 'unidentifiable')";

    public static final String GENUS_ROWS_FROM_SPECIMENS_SQL = genusRowsFromSpecimensSql("country") + " union " + genusRowsFromSpecimensSql("island_country");

    private static String genusRowsFromSpecimensSql(String countryColumn) {
        return "select distinct s." + countryColumn + " country, s.adm1 adm1, g.taxon_name taxon_name"
            + " from specimen s join taxon t on t.taxon_name = s.taxon_name join taxon g on g.taxon_name = t.parent_taxon_name"
            + " where s.status in " + GENUS_ROWS_STATUSES
            + " and " + SpecimenDb.getAntSpecimenCriteria("s")
            + " and " + SpecimenDb.notRedFlagged("s") + " and s." + countryColumn + " is not null"
            + " and t.taxarank in ('species', 'subspecies') and " + PlaceTotals.identifiedToGenus("t")
            + " and g.taxarank = 'genus' and g.family = 'formicidae' and g.status in " + PlaceTotals.COUNTABLE;
    }

    /** On the "Set 2 done" line of compute.log once set 2 has built the lists by this rule; the e2e tests wait for it. */
    public static final String GENUS_ROWS_LOG = "genus rows from every specimen identified to genus (2026-10-29)";

    private int insertGeolocaleTaxaFromSpecimens() throws SQLException {
        
        s_updateCount = 0;
        s_insertCount = 0;
        s_constraintCount = 0;
        
        int specimenCount = 0;
        int insertCount = 0;
        String query = "";
        Statement stmt = null;
        ResultSet rset = null;

		HashSet<String> unfoundCountries = new HashSet<>();
		HashSet<String> unfoundAdm1s = new HashSet<>();

        try {
            stmt = DBUtil.getStatement(getConnection(), "insertGeolocaleTaxaFromSpecimens()");

            String clause = "";
            //if (AntwebProps.isDevMode()) clause = " and country = 'Chile'";

            query = "select distinct country, adm1, taxon_name "
                    + " from specimen where (status = 'valid')"
                    + " and " + SpecimenDb.getAntSpecimenCriteria("specimen")  // non-ants: by search only (2026-10-21)
                    + " and " + SpecimenDb.notRedFlagged("specimen") + " and country is not null"
                    + clause

                    + " union "

                    + "select distinct island_country, adm1, taxon_name " // adm1 will generally be null
                    + " from specimen where (status = 'valid')"
                    + " and " + SpecimenDb.getAntSpecimenCriteria("specimen")
                    + " and " + SpecimenDb.notRedFlagged("specimen") + " and island_country is not null"
                    + clause

                    // Brian Fisher, 2026-10-29: a specimen counts at each rank it is identified to. The genus of a specimen
                    // identified only to genus (Lividopone (indet) in Mozambique), or to a name that is not on these lists
                    // (morphospecies, unrecognized), is on the country's and adm1's list: its genus row, with the subfamily
                    // and family rows above it (insert() adds the parents). The name itself is not added, so no species
                    // row and no Species or Specimens number changes.
                    + " union " + GENUS_ROWS_FROM_SPECIMENS_SQL

                    + " order by country, adm1, taxon_name"
            ;
            s_log.debug("insertGeolocaleTaxaFromSpecimens() 1 query:" + query);
            rset = stmt.executeQuery(query);

            Geolocale country = null;
            Geolocale adm1 = null;
            String lastCountryName = null;
            String lastTaxonName = null;
            int count = 0;

            while (rset.next()) {
                ++specimenCount;
                if (specimenCount % 10000 == 0)
                    s_log.info("insertGeolocaleTaxaFromSpecimens() specimenCount:" + specimenCount);

                //if (AntwebProps.isDevMode() && (specimenCount % 2000) == 0) throw new AntwebException("test");

                String taxonName = rset.getString("taxon_name");
                String countryName = rset.getString("country");
                String adm1Name = rset.getString("adm1");

                if (false && AntwebProps.isDevMode()) {
                    if ("Colorado".equals(adm1Name)) A.log("country:" + countryName + " adm1:" + adm1Name);
                    if (!"Colorado".equals(adm1Name)) continue;
                }

                boolean countryChanged = !countryName.equals(lastCountryName);
                lastCountryName = countryName;
                if (countryChanged) resetQueryGovernors();

                // Update the country records
                country = GeolocaleMgr.getValidCountry(countryName);
                if (country == null) {
                    unfoundCountries.add(countryName);
                    //A.log("insertGeolocaleTaxaFromSpecimens() Country not found:" + countryName);
                    continue;
                }

                //if ("Colorado".equals(adm1Name)) A.log("insertGeolcoaleTaxaFromSpecimen() country:" + country + " adm1Name:" + adm1Name);
                // Rows inserted (count was a running total added again on each line: the total grew quadratically).
                if (taxonName != null) insertCount += insert(country, taxonName, "specimen");

                // Update the Adm1 records
                if (adm1Name != null) {
                    adm1 = GeolocaleMgr.getValidAdm1(adm1Name, countryName);

                    //if ("Colorado".equals(adm1Name)) A.log("insertGeolocaleTaxaFromSpecimens() 1 adm1:" + adm1 + " taxonName:" + taxonName + " count:" + count);

                    if (adm1 == null) {
                        unfoundAdm1s.add(adm1Name);
                        //A.log("insertGeolocaleTaxaFromSpecimens() Adm1 not found:" + adm1Name);
                        continue;
                    }
                    if (adm1 != null && taxonName != null) {
                        //if ("Colorado".equals(adm1Name)) A.log("insertGeolocaleTaxaFromSpecimens() 2 adm1:" + adm1 + " taxonName:" + taxonName + " count:" + count);
                        insertCount += insert(adm1, taxonName, "specimen");
                    }
                }

                //if (count > 1) return "testing";
                //A.log("insertGeolocaleTaxonSpecimens() insertCount:" + insertCount + " country:" + country + " adm1:" + adm1 + " taxonName:" + taxonName);              

                //reportOnTaxonSetItem(countryName, taxonName);
            }
        } catch (SQLException e) {
            s_log.warn("insertGeolocaleTaxaFromSpecimen() e:" + e);
            throw e;
        } finally {
            DBUtil.close(stmt, "insertGeolocaleTaxaFromSpecimens()");
        }
        s_log.debug("insertGeolocaleTaxaFromSpecimens() unfoundCountries:" + unfoundCountries);
        //A.log("insertGeolocaleTaxaFromSpecimens() unfoundAdm1:" + unfoundAdm1s);
        s_log.debug("insertGeolocaleTaxaFromSpecimens() s_constraintCount:" + s_constraintCount);
        return insertCount;
    }
    

// -------------------- an ----------------------

// -----------------  Population Support methods ------------------------


// -------------------- Populate Geolocale Taxon Source=specimen from specimen data -------------------

// 6398 geolocale_taxon Geolocale parentage records created. 6314 geolocale_taxon Taxon parentage records created.  3.73 mins
// 569 geolocale_taxon Geolocale parentage records created. 725 geolocale_taxon Taxon parentage records created.  2.77 mins
// 395 geolocale_taxon Geolocale parentage records created. 725 geolocale_taxon Taxon parentage records created. 2.67 mins 


/*
SOME OF THE SOURCES ARE fixTaxonParentage. This obscures the true source which depends on it's children (prefer specimen over literature).
This query shows that we could reclaim that data.

mysql> select gt.taxon_name, gt.geolocale_id, gt.source from geolocale_taxon gt, taxon t where gt.taxon_name = t.taxon_name and (t.parent_taxon_name, geolocale_id) in (select taxon_name, geolocale_id from geolocale_taxon where source = "fixTaxonParentage");

*/

    public String testGeolocaleTaxonParentage() throws SQLException {
      boolean fixIt = false;

      String message = "";
      message += checkGeolocaleParentage(fixIt);
      message += checkTaxonParentage(fixIt);
      
      return message;
    }
    
    public String fixGeolocaleTaxonParentage() throws SQLException {
      boolean fixIt = true;
      //boolean fixIt = false;
      
      if (fixIt) {
        try {
          if (true || !AntwebProps.isDevMode()) {
            deleteSource(TaxonSet.PROXY);
            //deleteSource("fixGeolocaleParentage");
            //deleteSource("fixTaxonParentage");
          }
        } catch (SQLException e) {
          A.log("geolocaleTaxonParentage() e:" + e);
          throw e;
        }
      }
      String message = "";
      message += checkGeolocaleParentage(fixIt);
      message += checkTaxonParentage(fixIt);
      
      return message;
    }
    
    private String lastLine = "";

/*
If this order by source and updates all, shouldn't we run in reverse order. No correct as is. Here is the source order:
select group_concat( distinct source) from geolocale_taxon order by source;
  antwiki,curator,proxyantwiki,proxycurator,proxyproxyspecimen,proxyspeciesList,proxyspeciesListTool,proxyspecimen,speciesList,speciesListTool,specimen
*/    
    public String checkGeolocaleParentage(boolean fixIt) throws SQLException {
      // Verify that all geolocale_taxon records have a record present for the geolocale's parent, with the taxon_name.
      int outOfIntegrity = 0;
      int fixed = 0;      
      String query = "select gt.taxon_name, gt.geolocale_id, gt.source " 
        + " from geolocale_taxon gt, geolocale g " 
        + " where gt.geolocale_id = g.id " 
        + " order by gt.source, gt.geolocale_id"        
        ; 
      s_log.debug("checkGeolocaleParentage() query:" + query);
        
      Statement stmt = null;      
      try {
      
          resetQueryGovernors();     
      
          stmt = DBUtil.getStatement(getConnection(), "checkGeolocaleParentage()");
          ResultSet rset = stmt.executeQuery(query);
          while (rset.next()) {
            String taxonName = rset.getString("taxon_name");
            int geolocaleId = rset.getInt("geolocale_id");
            String source = rset.getString("source");

            Geolocale geolocale = GeolocaleMgr.getGeolocale(geolocaleId);
            if (geolocale == null || "region".equals(geolocale.getGeorank())) continue;
            Geolocale parentGeolocale = GeolocaleMgr.getGeolocale(geolocale.getParent());

            // Debug flag for one country; the parent may be missing (handled just below).
            boolean d = "Chile".equals(geolocale.getName()) || (parentGeolocale != null && "Chile".equals(parentGeolocale.getName()));
            if (parentGeolocale == null) {
              String message = "null parentGeolocale for geolocaleId:" + geolocaleId + " name:" + geolocale.getName() + " parent:" + geolocale.getParent();
              if (!message.equals(lastLine)) {
                if (d) s_log.debug("checkGeolocaleParentage() " + message);
              }
              lastLine = message;
            } else {
              int parentGeolocaleId = parentGeolocale.getId();
              TaxonSet taxonSet = get(parentGeolocaleId, taxonName);
              if (taxonSet == null) {
                ++outOfIntegrity;
                if (fixIt) {
                  // a curator's entry of a state passed up by this repair is marked like one passed up by insert
                  // or by the daily update, so the daily update keeps rebuilding it (D-758)
                  boolean fromAState = "adm1".equals(geolocale.getGeorank()) && Taxon.isSpeciesOrSubspecies(taxonName)
                      && CuratorEntryKept.isCuratorsOwn(source != null && source.startsWith(TaxonSet.PROXY) ? source.substring(TaxonSet.PROXY.length()) : source);
                  String methodBefore = m_insertMethod;
                  if (fromAState) m_insertMethod = STATE_ENTRY_UP;
                  try {
                  fixed += insert(parentGeolocale, taxonName, TaxonSet.PROXY + source);
                  } finally {
                    m_insertMethod = methodBefore;
                  }
                  //fixed += insert(parentGeolocale, taxonName, "fixGeolocaleParentage");
                } else {
                  s_log.debug("checkGeolocaleParentage() outOfIntegrity:" + outOfIntegrity + " fixed:" + fixed + " parentGeolocale:" + parentGeolocaleId + " (" + parentGeolocale.getName() + ") taxonName:" + taxonName + " source:" + source);
                }
                if(d) s_log.debug("checkGeolocaleParentage() outOfIntegrity:" + outOfIntegrity + " fixed:" + fixed + " parentGeolocale:" + parentGeolocaleId + " (" + parentGeolocale.getName() + ") taxonName:" + taxonName + " source:" + source);
              }
            }
          }
          
          clearQueryGovernors();

      } catch (SQLException e) {
        s_log.error("checkGeolocaleParentage() e:" + e);
        throw e;
      } finally {
        DBUtil.close(stmt, null, "checkGeolocaleParentage()");
      }
      String appendStr =  ".";
      if (fixIt) appendStr = ", " + fixed + " inserted. ";
      String message = outOfIntegrity + " geolocale_taxon Geolocale Parentage records missing" + appendStr;     
      return message;    
    }

    public String checkTaxonParentage(boolean fixIt) throws SQLException {
      // Verify that all geolocale_taxon records have a record present for the geolocale's parent, with the taxon_name.
      int outOfIntegrity = 0;
      int fixed = 0;
      String query = "select gt.taxon_name, gt.geolocale_id, gt.source, t.parent_taxon_name " 
        + " from geolocale_taxon gt, taxon t "
        + " where gt.taxon_name = t.taxon_name " 
        + " and (t.parent_taxon_name, gt.geolocale_id) not in (select taxon_name, geolocale_id from geolocale_taxon) " 
        + " order by gt.source, gt.taxon_name"
        ; 
      s_log.debug("checkTaxonParentage() query:" + query);
      Statement stmt = null;      
      try {
          resetQueryGovernors();     
      
          stmt = DBUtil.getStatement(getConnection(), "checkTaxonParentage()");
          ResultSet rset = stmt.executeQuery(query);
          while (rset.next()) {
            String taxonName = rset.getString("taxon_name");
            int geolocaleId = rset.getInt("geolocale_id");
            String source = rset.getString("source");
            String parentTaxonName = rset.getString("parent_taxon_name");

            if ("hymenoptera".equals(parentTaxonName)) continue;
            
            Geolocale geolocale = GeolocaleMgr.getGeolocale(geolocaleId);
            if (geolocale == null) continue; // not in memory (for example not valid): skipped
          boolean d = "Chile".equals(geolocale.getName());
            
            String geolocaleName = geolocale.getName();
            ++outOfIntegrity;
			if (fixIt) {
              fixed += insert(geolocale, taxonName, TaxonSet.PROXY + source);			
              //fixed += insert(geolocale, parentTaxonName, "fixTaxonParentage");
            } else {
              s_log.debug("checkTaxonParentage() outOfIntegrity:" + outOfIntegrity + " parentTaxonName:" + parentTaxonName + " geolocaleId:" + geolocaleId + "(" + geolocaleName + ") source:" + source);
            }
            if (d) s_log.debug("checkTaxonParentage() outOfIntegrity:" + outOfIntegrity + " parentTaxonName:" + parentTaxonName + " geolocaleId:" + geolocaleId + "(" + geolocaleName + ") source:" + source);

          }
          
          clearQueryGovernors();
          
      } catch (SQLException e) {
        s_log.error("checkTaxonParentage() e:" + e);
        throw e;
      } finally {
        DBUtil.close(stmt, null, "checkTaxonParentage()");
      }
      String appendStr = ".";
      if (fixIt) appendStr = ", " + fixed + " inserted. ";
      String message = outOfIntegrity + " geolocale_taxon Taxon Parentage records" + appendStr;
      return message;      
    }


// -----

    static int s_fixed = 0;

    public String setSpecimenSource() throws SQLException {
      int outOfIntegrity = 0;
      s_fixed = 0;      
      String query = "select distinct country, subfamily, genus from specimen where country is not null";
      s_log.debug("setSpecimenSource() query:" + query);
        
      Statement stmt = null;      
      try {
          stmt = DBUtil.getStatement(getConnection(), "setSpecimenSource()");
          ResultSet rset = stmt.executeQuery(query);
          while (rset.next()) {
            String countryName = rset.getString("country");
            String subfamily = rset.getString("subfamily");
            String genus = rset.getString("genus");

            String genusName = subfamily + genus;
            String subfamilyName = subfamily;
            
            Country country = GeolocaleMgr.getCountry(countryName);
            if (country == null) {
              s_log.debug("setSpecimenSource() country:" + countryName + " not found.");
              continue;
            }
            String subregionName = country.getSubregion();
            Subregion subregion = GeolocaleMgr.getSubregion(subregionName);
            String regionName = country.getRegion();
            Region region = GeolocaleMgr.getRegion(regionName);
            
            setTaxonSet(country, genusName, Source.SPECIMEN);
            setTaxonSet(country, subfamilyName, Source.SPECIMEN);
            setTaxonSet(subregion, genusName, Source.SPECIMEN);
            setTaxonSet(subregion, subfamilyName, Source.SPECIMEN);
            setTaxonSet(region, genusName, Source.SPECIMEN);
            setTaxonSet(region, subfamilyName, Source.SPECIMEN);
            ++s_fixed;
          }

      } catch (SQLException e) {
        s_log.error("setSpecimenSource() e:" + e);
        throw e;
      } finally {
        DBUtil.close(stmt, null, "setSpecimenSource()");
      }
      String appendStr =  ".";
      //if (fixIt) appendStr = ", " + fixed + " inserted. ";
      String message = s_fixed + "(x6) geolocale_taxon Taxon parentage records fixed" + appendStr;     
      return message;    
    }


// -----


    String updateTaxonNames() throws SQLException {
      // For each of the following geolocale_taxon, update the taxon_name with the current_valid_name.
      Statement stmt = null;
	  String taxonName = null;
	  String currentValidName = null;
	  int geolocaleId = 0;
        String tableName = null;
	  String whereClause = null;      
	  int c = 0;   
  
      try {
          String query = "select g.id geolocale_id, t.taxon_name, t.current_valid_name " 
            + " from taxon t, geolocale_taxon gt, geolocale g " 
            + " where t.taxon_name = gt.taxon_name and gt.geolocale_id = g.id " 
            + " and t.status != 'valid' " 
            + " and current_valid_name is not null " 
            + " and current_valid_name != t.taxon_name";
          stmt = DBUtil.getStatement(getConnection(), "updateTaxonNames()");

          ResultSet rset = stmt.executeQuery(query);
          while (rset.next()) {
            taxonName = rset.getString("taxon_name");
            currentValidName = rset.getString("current_valid_name");
            geolocaleId = rset.getInt("geolocale_id");
            
            tableName = "geolocale_taxon";
            whereClause = "geolocale_id = " + geolocaleId;

            c += updateTaxonSetTaxonName(tableName, taxonName, currentValidName, whereClause);            
          }        
      } catch (SQLException e) {
        s_log.error("updateTaxonNames() e:" + e);
        throw e;
      } finally {
        DBUtil.close(stmt, null, "updateTaxonNames()");
      }
      int kept = CuratorEntryKept.followNames(getConnection());   // the entries kept beside a specimen too (D-759)
      return c + " Geolocale Taxon Names updated to current valid Taxon Names" + (kept > 0 ? " (kept curator's entries:" + kept + ")" : "") + ".  ";
    }

// ---------------------------------------------------------------------------------------


    // To be called like
    // (new GeolocaleTaxonDb(connection)).hasCalMorphos();
    public boolean hasCalMorphos() throws SQLException {
      boolean retVal = false;
      String query = "select taxon_name from geolocale_taxon where geolocale_id = 392 and taxon_name = 'myrmicinaeaphaenogaster us-ca01'";
      Statement stmt = null;
      try {
          stmt = DBUtil.getStatement(getConnection(), "HasCalMorphos()");
          ResultSet rset = stmt.executeQuery(query);
          while (rset.next()) {
            String taxonName = rset.getString("taxon_name");
            return true;
          }        
      } catch (SQLException e) {
        s_log.error("HasCalMorphos() e:" + e);
        throw e;
      } finally {
          DBUtil.close(stmt, null, "hasCalMorphos()");
      }
      s_log.warn("HasCalMorphos() no morphos found in California");
      AdminAlertMgr.add("No California Morphos", getConnection());
      return false;
    }    

    public ArrayList<Country> getCountries(String taxonName) throws SQLException {
        ArrayList<Country> countries = new ArrayList<>();
        Statement stmt = null;
        ResultSet rset = null;
        String query = null;
        try {
            Country country = null;
            // taxonName is quoted where it is used (no escaping here, it would be doubled).
            query =
                " select g.id, g.name, g.parent, g.bioregion, g.georank, g.region, g.subregion" 
              + " from geolocale_taxon gt, geolocale g" 
              + " where gt.taxon_name= " + DBUtil.sqlLiteral(taxonName)
              + "   and g.id = gt.geolocale_id"
              //+ "   and g.is_use_children = 0"
              + "   and g.bioregion not in ('NULL', 'none')"
              + "   and g.georank = 'country'"
              + " order by g.region, g.name";

            //A.log("setGeolocales() query:" + query);
            stmt = DBUtil.getStatement(getConnection(), "getCountries()");
            rset = stmt.executeQuery(query);
            int i = 0;
            while (rset.next()) {
              ++i;
              country = new Country();
              country.setId(rset.getInt("id"));
              country.setName(rset.getString("name"));
              country.setParent(rset.getString("parent"));
              country.setGeorank(rset.getString("georank"));
              country.setSubregion(rset.getString("subregion"));
              country.setRegion(rset.getString("region"));
              //geolocale.setTitle(rset.getString("project_title"));
              //geolocale.setSource(rset.getString("source"));
              country.setBioregion(rset.getString("bioregion"));
              //geolocale.setDisplayKey(rset.getString("display_key"));
              //A.log("setGeolocales() i:" + i + " geolocale:" + geolocale);
              countries.add(country);
            }

        } catch (SQLException e) {
            s_log.error("getCountries() for taxonName:" + taxonName + " query:" + query + " e:" + e);
            throw e;
        } finally {
            DBUtil.close(stmt, rset, this, "getCountries()");
        }            
        return countries;
    }

// --- Statistics ---

    public static ArrayList<ArrayList<String>> getStatisticsByGeolocale(Connection connection) //ArrayList<ArrayList<String>>
        throws SQLException {
        Statement stmt = connection.createStatement();              

        String query = "select geolocale.name, geolocale_id, count(*) from geolocale_taxon, geolocale " 
          + " where geolocale_taxon.geolocale_id = geolocale.id group by geolocale.name, geolocale_id order by count(*) desc";

        ResultSet resultSet = stmt.executeQuery(query);

        ArrayList<ArrayList<String>> statistics = new ArrayList<>();

        while (resultSet.next()) {
            String geolocaleName = resultSet.getString(1);
            int geolocaleId = resultSet.getInt(2);
            statistics.add(GeolocaleTaxonDb.getStatistics(geolocaleName, geolocaleId, connection));
        }                        
        stmt.close();
        return statistics;
    }
    
    public static ArrayList<String> getStatistics(String geolocaleName, int geolocaleId, Connection connection) 
        throws SQLException {
        ArrayList<String> statistics = new ArrayList<>();
        //HashMap<String, String> stats = new HashMap<String, String>();

        String query = "select count(*) from taxon, geolocale_taxon where taxon.taxon_name = geolocale_taxon.taxon_name and taxon.fossil = 1 and geolocale_taxon.geolocale_id = '" + geolocaleId + "' and taxarank=\"subfamily\"";
        Statement stmt2 = connection.createStatement();              
        ResultSet resultSet2 = stmt2.executeQuery(query);
        int extinctSubfamily = 0;
        while (resultSet2.next()) {
            extinctSubfamily = resultSet2.getInt(1);
        }
        query = "select count(*) from taxon, geolocale_taxon where taxon.taxon_name = geolocale_taxon.taxon_name and taxon.fossil = 1 and geolocale_taxon.geolocale_id = " + geolocaleId + " and taxarank=\"genus\"";
        resultSet2 = stmt2.executeQuery(query);
        int extinctGenera= 0;
        while (resultSet2.next()) {
            extinctGenera = resultSet2.getInt(1);
        }
        query = "select count(*) from taxon, geolocale_taxon where taxon.taxon_name = geolocale_taxon.taxon_name and taxon.fossil = 1 and geolocale_taxon.geolocale_id = " + geolocaleId + " and taxarank in ('species', 'subspecies')";
        resultSet2 = stmt2.executeQuery(query);
        int extinctSpecies = 0;
        while (resultSet2.next()) {
            extinctSpecies = resultSet2.getInt(1);
        }
        query = "select count(*) from taxon, geolocale_taxon where taxon.taxon_name = geolocale_taxon.taxon_name and taxon.fossil = 0 and geolocale_taxon.geolocale_id = " + geolocaleId + " and taxarank=\"subfamily\"";
        resultSet2 = stmt2.executeQuery(query);
        int extantSubfamily = 0;
        while (resultSet2.next()) {
            extantSubfamily = resultSet2.getInt(1);
        }
        query = "select count(*) from taxon, geolocale_taxon where taxon.taxon_name = geolocale_taxon.taxon_name and taxon.fossil = 0 and geolocale_taxon.geolocale_id = " + geolocaleId + " and taxarank=\"genus\"";
        resultSet2 = stmt2.executeQuery(query);
        int extantGenera = 0;
        while (resultSet2.next()) {
            extantGenera = resultSet2.getInt(1);
        }
        query = "select count(*) from taxon, geolocale_taxon where taxon.taxon_name = geolocale_taxon.taxon_name and taxon.fossil = 0 and geolocale_taxon.geolocale_id = " + geolocaleId + " and taxarank in ('species', 'subspecies')";
        resultSet2 = stmt2.executeQuery(query);
        int extantSpecies = 0;
        while (resultSet2.next()) {
            extantSpecies = resultSet2.getInt(1);
        }
        query = "select count(*) from taxon, geolocale_taxon where taxon.taxon_name = geolocale_taxon.taxon_name  and geolocale_taxon.geolocale_id = " + geolocaleId + " and status='valid' and taxarank=\"subfamily\"";
        resultSet2 = stmt2.executeQuery(query);
        int validSubfamily = 0;
        while (resultSet2.next()) {
            validSubfamily = resultSet2.getInt(1);
        }
        query = "select count(*) from taxon, geolocale_taxon where taxon.taxon_name = geolocale_taxon.taxon_name and geolocale_taxon.geolocale_id = " + geolocaleId + " and status='valid' and taxarank=\"genus\"";
        resultSet2 = stmt2.executeQuery(query);
        int validGenera = 0;
        while (resultSet2.next()) {
            validGenera = resultSet2.getInt(1);
        }
        query = "select count(*) from taxon, geolocale_taxon where taxon.taxon_name = geolocale_taxon.taxon_name and geolocale_taxon.geolocale_id = " + geolocaleId + " and status='valid' and taxarank in ('species', 'subspecies')";
        resultSet2 = stmt2.executeQuery(query);
        int validSpecies = 0;
        while (resultSet2.next()) {
            validSpecies = resultSet2.getInt(1);
        }
        
        query = "select count(*) from taxon, geolocale_taxon where taxon.taxon_name = geolocale_taxon.taxon_name and geolocale_taxon.geolocale_id = " + geolocaleId 
          + " and taxon.status = 'valid' and taxarank in ('species', 'subspecies') and geolocale_taxon.image_count > 0";   // species only (B64)
        resultSet2 = stmt2.executeQuery(query);
        int validImagedSpecies = 0;
        while (resultSet2.next()) {
            validImagedSpecies = resultSet2.getInt(1);
        }   
                
        query = "select count(*) from taxon, geolocale_taxon where taxon.taxon_name = geolocale_taxon.taxon_name and geolocale_taxon.geolocale_id = " + geolocaleId;
        resultSet2 = stmt2.executeQuery(query);
        int totalTaxa = 0;
        while (resultSet2.next()) {
            totalTaxa = resultSet2.getInt(1);
        }

       statistics.add(geolocaleName); 
       statistics.add("" + extinctSubfamily);
       statistics.add("" + extantSubfamily); 
       statistics.add("" + validSubfamily);
       statistics.add("" + (extinctSubfamily + extantSubfamily));
       statistics.add("" + extinctGenera); 
       statistics.add("" + extantGenera);
       statistics.add("" + validGenera);
       statistics.add("" + (extinctGenera + extantGenera)); 
       statistics.add("" + extinctSpecies); 
       statistics.add("" + extantSpecies); 
       statistics.add("" + validSpecies); 
       statistics.add("" + validImagedSpecies); 
       statistics.add("" + (extinctSpecies + extantSpecies));  
       statistics.add("" + totalTaxa);
       statistics.add("" + geolocaleId); // 15: not shown; the links of statistics.do?byGeolocale name the place by id (B64)

        // A.log("getProjectStatistics() statistics:" + statistics);                    
        return statistics;
    }

// Test ------------------

    public String geolocaleTaxonFix() throws SQLException {
        String message = " executed.";
        String logMessage = geolocaleTaxonFixCountries();
        logMessage += geolocaleTaxonFixAdm1s();
        LogMgr.newLog("geolocaleTaxonFix.log", logMessage);
        return message;
    }
    public String geolocaleTaxonFixCountries() throws SQLException {
        String message = "";
        ArrayList<Geolocale> countries = GeolocaleMgr.getCountries();
        Collections.sort(countries);
        for (Geolocale geolocale : countries) {
            // Hawaii and Galapagos Islands do exist within countries
            message += fixGeolocaleTaxaSpeciesCount(geolocale);
        }
        return message;
    }
    public String geolocaleTaxonFixAdm1s() throws SQLException {
        String message = "";
        ArrayList<Geolocale> adm1s = GeolocaleMgr.getValidAdm1s();
        Collections.sort(adm1s);
        for (Geolocale geolocale : adm1s) {
            if (geolocale.isLive())
                message += fixGeolocaleTaxaSpeciesCount(geolocale);
        }
        return message;
    }

    private String fixGeolocaleTaxaSpeciesCount(Geolocale geolocale) throws SQLException {
        String message = "";
        ArrayList<TaxonSet> genusSetList = getTaxonSetList("genus", geolocale.getId());
        for (TaxonSet taxonSet : genusSetList) {
            //A.log("TaxonName:" + taxonSet.getTaxonName());
            message += testGeolocaleTaxonSpeciesCount(geolocale, taxonSet.getTaxonName());
        }
        return message;
    }

    private String testGeolocaleTaxonSpeciesCount(Geolocale geolocale, String genusName) throws SQLException {
        String message = "";
        Statement stmt = null;
        ResultSet rset = null;
    //    String taxonName = "amblyoponinaemystrium";

        int taxonSetCount = getGeolocaleTaxonCount(geolocale, genusName);

        String query = "select geolocale_id, taxon_name, species_count, source, created from geolocale_taxon "
                + "where taxon_name = " + DBUtil.sqlQuote(genusName)
                + " and geolocale_id = " + geolocale.getId()
                + " and species_count != " + taxonSetCount;
        //A.log("testGeolocaleTaxon() query:" + query);
        try {
            stmt = DBUtil.getStatement(getConnection(), "geolocalesTaxonTest()");
            rset = stmt.executeQuery(query);
            while (rset.next()) {
                int geolocaleId = rset.getInt("geolocale_id");
                String taxonName = rset.getString("taxon_name");
                int speciesCount = rset.getInt("species_count");
                String source = rset.getString("source");
                String created = DateUtil.getFormatDateTimeStr(rset.getTimestamp("created"));
                //http://localhost/antweb/taxonomicPage.do?rank=genus&countryName=Mayotte
                message += " <br><br><a href='https://www.antweb.org/taxonomicPage.do?rank=genus&countryName=" + geolocale.getName() + "'>"
                        + geolocale.getName() + "</a> " + taxonName + " speciesCount:" + speciesCount + " taxonSetCount:" + taxonSetCount
                        + " source:" + source + " + created:" + created + "\n";

                //s_log.warn("fixGeolocaleTaxonSpeciesCount() FIX TURNED OFF");
                fixGeolocaleTaxonSpeciesCount(geolocale, taxonName, taxonSetCount);
            }
            //A.log("geolocalesTaxonTest() query:" + query);
        } catch (SQLException e) {
            s_log.error("geolocalesTaxonTest() for query:" + query + " e:" + e);
            throw e;
        } finally {
            DBUtil.close(stmt, rset, this, "geolocalesTaxonTest()");
        }
        return message;
    }

    private void fixGeolocaleTaxonSpeciesCount(Geolocale geolocale, String taxonName, int taxonSetCount) throws SQLException {
        String dml = null;
        Statement stmt = null;
        try {
            stmt = DBUtil.getStatement(getConnection(), "fixGeolocaleTaxonCount()");
            dml = "update geolocale_taxon set species_count = " + taxonSetCount
              + " where geolocale_id = " + geolocale.getId()
              + " and taxon_name = " + DBUtil.sqlLiteral(taxonName);
            stmt.executeUpdate(dml);
        } catch (SQLException e) {
            s_log.error("fixGeolocaleTaxonCount() e:" + e + " dml:" + dml);
            throw e;
        } finally {
            DBUtil.close(stmt, "fixGeolocaleTaxonCount()");
        }
    }

    public int getGeolocaleTaxonCount(Geolocale geolocale, String parentTaxonName) throws SQLException {
        String message = "";
        Statement stmt = null;
        ResultSet rset = null;
        // The rule of the nightly count (Geolocale.getCountChildrenQuery): species and subspecies rows of a counted
        // status (2026-10-22; before: every row whose parent is the name, any rank and status, so an unavailable name
        // or a subspecies of an unavailable combination raised the genus row).
        String query = "select count(*) count from geolocale_taxon where taxon_name in "
                + " (select taxon.taxon_name from taxon where taxon.parent_taxon_name = " + DBUtil.sqlQuote(parentTaxonName)
                + "   and taxon.taxarank in ('species', 'subspecies')" + new StatusSet(StatusSet.ALL).getAndCriteria()
                + " and " + PlaceTotals.identifiedToGenus("taxon")
                + " and " + PlaceTotals.speciesStatusCondition("taxon") + ") "   // 2026-10-28: valid names and morphospecies
                + " and geolocale_id = " + geolocale.getId()
                ;
        //A.log("testGeolocaleTaxon() query:" + query);
        try {
            stmt = DBUtil.getStatement(getConnection(), "getGeolocaleTaxonCount()");
            rset = stmt.executeQuery(query);
            while (rset.next()) {
                return rset.getInt("count");
            }
            //A.log("geolocalesTaxonTest() query:" + query);
        } catch (SQLException e) {
            s_log.error("getGeolocaleTaxonCount() for query:" + query + " e:" + e);
            throw e;
        } finally {
            DBUtil.close(stmt, rset, this, "getGeolocaleTaxonCount()");
        }
        return 0;
    }

        
}