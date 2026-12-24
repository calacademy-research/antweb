package org.calacademy.antweb.geolocale;

import java.sql.*;
import java.util.*;
import jakarta.servlet.http.*;

import org.apache.commons.logging.Log; 
import org.apache.commons.logging.LogFactory;
import org.calacademy.antweb.Formatter;
import org.calacademy.antweb.util.*;
import org.calacademy.antweb.home.*;
import org.calacademy.antweb.*;

/**
 * A place of the geolocale table: region, subregion, country (or island) or adm1, held in memory by GeolocaleMgr
 * (subclasses Region, Subregion, Country, Adm1, made by GeolocaleDb by georank). Holds the row (name, parent, ISO
 * codes, bioregion, valid and live flags, is_use_children, is_island, page text; coordinates in LocalityOverview)
 * and its species list geolocale_taxon. As an Overview it gives the place's links (geolocale.do?id=, the page of
 * getTargetDo(), taxonomicPage.do?geolocaleId=), the list SQL and the Countable count queries: a place's specimens
 * are those collected there (island_country, adm1 or country) of a counted status; regions and subregions count
 * the specimens of their valid countries (regionCountriesSql, regionSpecimensSql, since 2026-10-20). Docs:
 * docs/flows/places.md, docs/numbers.md rows 20 to 37, docs/data-model.md (geolocale, geolocale_taxon). Tests:
 * PlaceTotalsDbTest, tests/e2e/test_place_pages.py, test_region_counts.py.
 */
public class Geolocale extends LocalityOverview implements SpeciesListable, Countable, Comparable<Geolocale> {

    // Places without a name sort last, consistently (both null: equal), so a sort never breaks its contract.
    public int compareTo(Geolocale other) {
        String a = getName();
        String b = other == null ? null : other.getName();
        if (a == null) return b == null ? 0 : 1;
        if (b == null) return -1;
        return a.compareTo(b);
    }

    private static final Log s_log = LogFactory.getLog(Geolocale.class);

    private int id;
    protected String name;
    private String georank;
    protected boolean isValid;
    private boolean isUn;
    private String isoCode;
    private String iso3Code;
    private boolean isLive; // This is actually from project.  Do not set through UI.  Used in menus.
    private String source;
    private String validName;
    private String parent;
    private String region;
    private String subregion;
    private String country;
    private String bioregion;
    private String altBioregion;
    
    private String locality;
    private Timestamp created;
    private boolean isUseChildren;
    private boolean isUseParentRegion;
    private boolean isIsland;    

    protected String specimenImage1;
    protected String specimenImage2;
    protected String specimenImage3;
    protected String specimenImage1Link;
    protected String specimenImage2Link;
    protected String specimenImage3Link;
    protected String author;
    protected String authorBio;
    protected String authorImage;
    protected String authorImageTag;  // kind of transient    

    private int rev;

    private Hashtable<String, String> description;

    /*
    // should be abstract.
    public String getNavLink(HttpServletRequest request, String thisPage, String view) {
        return null;
    }
*/
    public String getNavLink(HttpServletRequest request, String thisPage, String view) {
        String navLink = "";
        String delim = "&";
        if (!thisPage.contains("?")) delim = "?";
        String link = thisPage + delim + getParams();
        // Escaped (2026-10-28): thisPage is the request's own address.
        if (link.contains("images=true") && !LoginMgr.isCurator(request)) {
            navLink = Html.esc(getName());
        } else {
            navLink = "<a href='" + Html.escAttr(link) + "'>" + Html.esc(getName()) + "</a>";
        }
        if (view != null && !view.equals("")) navLink += " - " + view;
        //A.log("regionNav.jsp !O view:" + view);
        return navLink;
    }

    private transient ArrayList<Geolocale> children = new ArrayList<>();

    public static final String REGION = "region";
    public static final String SUBREGION = "subregion";
    public static final String COUNTRY = "country";
    public static final String ADM1 = "adm1";

    public String alternatives;
    
    public String type = SpeciesListable.COUNTRY;    
    

/*    
    // This gets set, but only for Country and Adm1 in which there is a 1-1 mapping.
    private transient Project project = null;
    public void setProject(Project project) {
      this.project = project;
    }
    public Project getProject() {
      return this.project;
    }
   */ 
    public Geolocale() {
    }    
    
    // SpeciesListable
    public String getKey() {
      //return getName();
      return "" + getId(); // Switched back on Oct 27, 2018. For Adm1, name is insufficient for a key. ?
      // If a problem shows up somewhere, it should be using getName. Yes?
    }

    public String getOverviewLink() {
      String link = AntwebProps.getDomainApp() + "/geolocale.do?id=" + getKey();
      return link;    
    }
    public String getListLink() {
      String link = AntwebProps.getDomainApp() + "/taxonomicPage.do?rank=species&geolocaleId=" + getKey();
      return link;    
    }    

    
    public int getId() {
      return id;
    }
    public void setId(int id) {
      this.id = id;
    }
    
    public String getName() {
        return name;
    }
    public void setName(String name) {
        this.name = name;
    }

    public String getTitle() {
      return getName();
    }

    public String getGeorank() {
        return georank;
    }
    public void setGeorank(String georank) {
        this.georank = georank;
    }
    public String getPrettyGeorank() {
      return georank;
    }

    public boolean isValid() { return getIsValid(); }
    public boolean getIsValid() {
        return isValid;
    }
    public void setIsValid(boolean isValid) {
        this.isValid = isValid;
    }

    public boolean isUn() {
        return isUn;
    }
    public void setIsUn(boolean isUn) {
        this.isUn = isUn;
    }

    public String getIsoCode() {
        return isoCode;
    }
    public void setIsoCode(String isoCode) {
        this.isoCode = isoCode;
    }
    public String getIso3Code() {
        return iso3Code;
    }
    public void setIso3Code(String iso3Code) {
        this.iso3Code = iso3Code;
    }
    
    public String getSource() {
        return source;
    }
    public void setSource(String source) {
        this.source = source;
    }
    
    public String getValidName() {
        return validName;
    }
    public void setValidName(String validName) {
        this.validName = validName;
    }

    public String getParent() {
        return parent;
    }
    public void setParent(String parent) {
        this.parent = parent;
    }

    public String getRegion() {
        return region;
    }
    public void setRegion(String region) {
        this.region = region;
    }


    public String getSubregion() {
        return subregion;
    }
    public void setSubregion(String subregion) {
        this.subregion = subregion;
    }
        
    public String getCountry() {
        return country;
    }
    public void setCountry(String country) {
        this.country = country;
    }
    
    // in Geolocale
    public String getTheOneBioregion() {
        String returnVal = getBioregion();
        if (getAltBioregion() != null) returnVal = null;
         //A.log("getTheOneBioregion() name:" + getName() + " returnVal:" + returnVal + " bioregion:" + getBioregion() + " alt:" + getAltBioregion());
        return returnVal;
    }
    
    
    public String getBioregion() {
        return bioregion;
    }
    public void setBioregion(String bioregion) {
        this.bioregion = noBioregion(bioregion) ? null : bioregion;
    }

    /** Older saves of Edit Geolocale stored the menu's "None" as the text "none": that means no bioregion. */
    static boolean noBioregion(String bioregion) {
        return bioregion == null || bioregion.trim().isEmpty() || "none".equalsIgnoreCase(bioregion.trim()) || "null".equals(bioregion.trim());
    }
    
    public String getAltBioregion() {
        return altBioregion;
    }
    public void setAltBioregion(String altBioregion) {
        this.altBioregion = noBioregion(altBioregion) ? null : altBioregion;
    }    

    /*
       Live is used to indicate when an adm1 should show up in the Geolocale hierarchy.
       For example, the "States" in USA, or "Prov." in Canada.  We only have adm1s live for
       countries that have enough distribution data so that the adm1s ant lists mean something.
       If we could pull more distribution data from adm1s on antmaps could then make all valid live
     */
    public boolean isLive() { return getIsLive(); }
    public boolean getIsLive() {
        return isLive;
    }
    public void setIsLive(boolean isLive) {
        this.isLive = isLive;
    }

    public String getLocality() {
      // These fired against specimen table.  What about subregion?  Bioregion?
      if (Georank.region.equals(getGeorank())) {
        return "";
      }
      if (Georank.subregion.equals(getGeorank())) {
        return "";
      }

      // Misguided, I think.  Currently all geolocale.is_use_parent_region = 0.
      //if (getIsUseParentRegion()) {
      //  return " region = '" + getRegion() + "'";
      //}

        s_log.debug("getLocality() isIsland:" + isIsland());

        // Names quoted as SQL literals (2026-10-28): a name with an apostrophe broke the query.
        if (isIsland()) {
          return " island_country = " + DBUtil.sqlLiteral(getName());
      }

      if (Georank.country.equals(getGeorank())) {
        return " country = " + DBUtil.sqlLiteral(getName());
      }
      if (Georank.adm1.equals(getGeorank())) {
        // B26, fixed 2026-11-09: the state's country and name (adm1Criteria), as its other numbers
        return " country = " + DBUtil.sqlLiteral(getParent()) + " and adm1 = " + DBUtil.sqlLiteral(getName());
      }
      if (Georank.adm2.equals(getGeorank())) {
        return " adm2 = " + DBUtil.sqlLiteral(getName());
      }      
      return "";
    }
    // In order to support the LocalityOverview
    public void setLocality(String locality) {
      // Does nothing.  We construct in the get method.
    //  this.locality = locality;
    }
    
    public Timestamp getCreated() {
        return created;
    }
    public void setCreated(Timestamp created) {
        this.created = created;
    }    

    public ArrayList<Geolocale> getChildren() {
      return children;
    }
    public void setChildren(ArrayList<Geolocale> children) {
      this.children = children;
    }        
    public ArrayList<Geolocale> getValidChildren() {
      ArrayList<Geolocale> validChildren = new ArrayList<>();
      for (Geolocale child : getChildren()) {
        if (child.getIsValid()) {
          validChildren.add(child);
          //s_log.warn("getValidChildren() geolocale:" + getName() + " validChild:" + child);
        }
      }
      return validChildren;
    }
    
    public boolean getIsUseChildren() {
        return isUseChildren;
    }
    public void setIsUseChildren(boolean isUseChildren) {
        this.isUseChildren = isUseChildren;
    }    
    
    public boolean getIsUseParentRegion() {
        return isUseParentRegion;
    }
    public void setIsUseParentRegion(boolean isUseParentRegion) {
        this.isUseParentRegion = isUseParentRegion;
    }    
    
    // Also see GeolocaleMgr.isIsland().
    public boolean isIsland() {
        return getIsIsland();
    }
    public boolean getIsIsland() {
        return isIsland;
    }
    public void setIsIsland(boolean isIsland) {
        this.isIsland = isIsland;
    } 
        
    public int getRev() {
      return rev;
    }
    public void setRev(int rev) {
      this.rev = rev;
    }

	public String getTag() {
        return "<a href=\"" + Html.escAttr(getThisPageTarget()) + "\">" + Html.esc(getName()) + "</a>";
	}

    public String getRoot() {
      String name = getName();
      name = new Formatter().removeSpaces(name);
      name = name.toLowerCase();
      return name;
    }
    
    public String getAuthor() {
        return author;
    }
    public void setAuthor(String author) {
        this.author = author;
    }

    public String getAuthorBio() {
        return authorBio;
    }
    public void setAuthorBio(String authorBio) {
        this.authorBio = authorBio;
    }
    public String getSpecimenImage1() {
        return specimenImage1;
    }
    public void setSpecimenImage1(String specimenImage1) {
        this.specimenImage1 = specimenImage1;
    }
    public String getSpecimenImage2() {
        return specimenImage2;
    }
    public void setSpecimenImage2(String specimenImage2) {
        this.specimenImage2 = specimenImage2;
    }
    public String getSpecimenImage3() {
        return specimenImage3;
    }
    public void setSpecimenImage3(String specimenImage3) {
        this.specimenImage3 = specimenImage3;
    }
    

    public String getSpecimenImage1Link() {
        return specimenImage1Link;
    }
    public void setSpecimenImage1Link(String specimenImage1Link) {
        this.specimenImage1Link = specimenImage1Link;
    }

    public String getSpecimenImage2Link() {
        return specimenImage2Link;
    }
    public void setSpecimenImage2Link(String specimenImage2Link) {
        this.specimenImage2Link = specimenImage2Link;
    }

    public String getSpecimenImage3Link() {
        return specimenImage3Link;
    }
    public void setSpecimenImage3Link(String specimenImage3Link) {
        this.specimenImage3Link = specimenImage3Link;
    }

    public String getAuthorImage() {
        return authorImage;
    }
    public void setAuthorImage(String authorImage) {
        this.authorImage = authorImage;

        // This is so no broken image shows up on the project page prior to adding it.
        authorImageTag = "";
        if (authorImage != null && !authorImage.equals("")) {
          authorImageTag = "<img src=\"" + AntwebProps.getImgDomainApp() + "/" + Project.getSpeciesListDir() + getRoot() + "/" + getAuthorImage() + "\">";
          s_log.debug("setAuthorImage() authorImageTag:" + authorImageTag);
        }        
    }        
        
    public boolean isCanShowSpecimenTaxa() {
        return isCountry() && !getIsUseChildren() || isAdm1();
    }
	public boolean isCountry() {
	  return Georank.country.equals(getGeorank());
	}

	public boolean isAdm1() {
	  return Georank.adm1.equals(getGeorank());
	}
    
    
    public String getLink() {  
      return "<a href='" + AntwebProps.getDomainApp() + "/geolocale.do?id=" + getId() + "'>" + Html.esc(getName()) + "</a>";
    }

    
    public void setAlternatives(String alternatives) {
      this.alternatives = alternatives;
    }
    public String getAlternatives() {
      return this.alternatives;
    }
    
    public String getType() { 
      return type; 
    }
    public void setType(String type) {
      this.type = type;
    }

        
// --- Implement Overviewable  

    public String getTaxonSetTable() {
      return "geolocale_taxon";
    }
    public String getTable() {
        return "geolocale";
    }

    public String getHeading() {
      return ""; // Should not happen.  Subclasses.
    }
    public String getChildrenHeading() {
      return ""; // Should not happen.  Subclasses.
    }
    
    public String getTargetDo() {
      return ""; // Should not happen.  Subclasses.
    }
    public String getPluralTargetDo() {
      return ""; // Should not happen.  Subclasses.
    } 
    public String getThisPageTarget() {
	  String encodedName = HttpUtil.encode(getName());
      return AntwebProps.getDomainApp() + "/" + getTargetDo() + "?name=" + encodedName; 
    }
        
    public String getAltThisPageTarget() {
      return AntwebProps.getDomainApp() + "/" + getTargetDo() + "?id=" + getId();    
    }

	public String getThisPageTag() {
      // The address is the page's own (the display name was appended to it: ?name=MadagascarMadagascar).
      return "<a href=\"" + Html.escAttr(getThisPageTarget()) + "\">" + Html.esc(getName()) + "</a>";
	}
    
    public String getDisplayName() {
      String displayName = null;
      if (getName() != null) displayName = getName();
      //s_log.warn("getDisplayname() displayName:" + displayName + " code:" + getCode() + " title:" + getTitle() + " name:" + getName());
      return displayName;
    }
    public String getShortDisplayName() {
      //return new Integer(getId()).toString();
      return getName();
    }    

    public String getParams() {
      // This could be removed as all of the subclasses override this method.
      if ("region".equals(getGeorank())) return "regionName=" + getName();
      if ("subregion".equals(getGeorank())) return "subregionName=" + getName();
      if ("country".equals(getGeorank())) return "countryName=" + getName();
      if ("adm1".equals(getGeorank())) return "countryName=" + getParent() + "&adm1Name=" + getName();      

      //A.log("getParams() georank:" + getGeorank() + " id:" + getId());
      return "geolocaleId=" + getId();   
    }  

    public String getSearchCriteria() {
      return null;  // Will be overridden by subclasses.
    }
    
    public String getFetchChildrenClause() {
  	  return ", geolocale_taxon where geolocale_taxon.taxon_name = taxon.taxon_name"
  	        + " and geolocale_id = '" + getId() + "'";      
    }   
    
//    public String getChosenImageClause() {
    public String getSpecimenTaxonSetClause() {
      return "geolocale_taxon where geolocale_taxon.taxon_name = specimen.taxon_name "
            + " and geolocale_taxon.geolocale_id = '"  + getId() + "'";
    }       
                
    public TaxonSet getTaxonSet(String taxonName, String rank, Connection connection) throws SQLException {
      TaxonSet taxonSet = new GeolocaleTaxon(this, taxonName, rank);
      try {
        taxonSet.init(connection);
      } catch (SQLException e) {
        // Thrown, as Bioregion.getTaxonSet does (2026-10-28): the page showed the name with every count 0.
        s_log.error("getTaxonSet(taxonName, rank, conn) e:" + e);
        throw e;
      }
      return taxonSet;      
    }             
    
    public String getRecalcLink() {
      // Only pages that recount (OverviewAction: country, island, adm1); region and subregion pages showed a button that
      // did nothing (2026-11-04, Brian Fisher: remove it)
      if (!"country".equals(getGeorank()) && !"adm1".equals(getGeorank()) && !"island".equals(getGeorank())) return "";
      return "<a href='" + getThisPageTarget() + "&action=recalc'>Update statistics</a>";    
    }

    public String getGoogleMapFunctionLink() {
      String genLink = "<a href='" + AntwebProps.getDomainApp() + "/utilData.do?action=genGoogleMapFunction&num=" + getId() + "'>Update specimen map</a>";
      String delLink = " | <a href='" + AntwebProps.getDomainApp() + "/utilData.do?action=delGoogleMapFunction&num=" + getId() + "' title='Delete the stored map'>Clear cached map</a>";
      return genLink + delLink;
    }
        
// ---------- Describable Interface ----------------

    public Hashtable<String, String> getDescription() {
        if (description == null) description = new Hashtable<>();
        return description;
    }
    public void setDescription(Hashtable<String, String> description) {
        this.description = description;
    }

    public boolean hasDescription(String title) {
      Set<String> keys = getDescription().keySet();
      for (String key : keys) {
        if (key.equals(title)) return true;
      }
      return false;
    }

    // -------------------- Countable Implementation ---------------------

    // was getCountSpecimensLocalQuery() Now is the default.
    // The specimens of each name on this place's list, as its "Specimens" number counts them
    // (getSpecimenPlaceJoin / getSpecimenPlaceCriteria): collected here, of a countable status.
    // Regions and subregions: since 2026-10-20 only the specimens collected in their countries (before:
    // every specimen of the name, anywhere in the world).
    public String getCountSpecimensQuery() {
      String query = "select count(*) count, s.taxon_name taxonName from specimen s"
          + getSpecimenPlaceJoin()
          + " join geolocale_taxon gt on s.taxon_name = gt.taxon_name"
          + " where gt.geolocale_id = " + getId()
          + getSpecimenPlaceCriteria()
          + " and s.status in " + StatusSet.getCountables()
          + " group by s.taxon_name";
      return query;
    }

    public String getCountChildrenQuery(String rank) {
        String rankClause = " taxon.taxarank = '" + rank + "'";
        if (Rank.SPECIES.equals(rank)) {
          rankClause = " (taxon.taxarank = 'species' or taxon.taxarank = 'subspecies') "
              // a genus row's Species: names identified to genus only (Brian Fisher, 2026-10-22; PlaceTotals.identifiedToGenus),
              // of status valid or morphotaxon (2026-10-28, PlaceTotals.SPECIES_STATUSES; every list, curated projects too)
              + " and " + org.calacademy.antweb.home.PlaceTotals.identifiedToGenus("taxon")
              + " and " + org.calacademy.antweb.home.PlaceTotals.speciesStatusCondition("taxon") + " ";
        }

        String query = "select count(taxon.parent_taxon_name) count, taxon.parent_taxon_name parentTaxonName from taxon "
          + " join geolocale_taxon gt on taxon.taxon_name = gt.taxon_name " 
          + " where " + rankClause
          // a subfamily row's Genera: valid genera and morphogenera, no placeholders (2026-10-30, PlaceTotals.childCountCondition)
          + org.calacademy.antweb.home.PlaceTotals.childCountCondition(rank, "taxon")
          + new StatusSet(StatusSet.ALL).getAndCriteria()
          + "   and gt.geolocale_id = " + getId()
          + " group by parentTaxonName ";
        return query;    
    }
    
// *** Do we need this? It was wrong until 2018-10-28. rankClause was just rank!
    public String getCountGrandChildrenQuery(String rank, String column) {
       
        String rankClause = " taxon.taxarank = '" + rank + "'";
	        if (Rank.SPECIES.equals(rank)) { 
          rankClause = " (taxon.taxarank = 'species' or taxon.taxarank = 'subspecies') ";
        }
        
        // parent is a genus
        String query = "select sum(gt." + column + ") sum, taxon.parent_taxon_name parentTaxonName " 
            + " from taxon " 
            + " join geolocale_taxon gt on taxon.taxon_name = gt.taxon_name " 
            + "  where " + rankClause
            + new StatusSet(StatusSet.ALL).getAndCriteria()
            + "   and gt.geolocale_id = " + getId()
            + "  group by parentTaxonName";
        return query;
    }
    
    public String getUpdateCountSQL(String parentTaxonName, String columnName, int count) {
        String updateCountSQL = "update geolocale_taxon set " + columnName + " = '" + count + "'" //, source='" + Source.SPECIMEN + "'" 
            + " where geolocale_id = " + getId() 
            + " and taxon_name = " + org.calacademy.antweb.util.DBUtil.sqlQuote(parentTaxonName);   // quoted (2026-10-29): a name with ' broke the update
        return updateCountSQL;    
    }

    public String getUpdateImageCountSQL(String taxonName, int sum) { //, String rank) {
        String updateSql = "update geolocale_taxon set image_count = " + sum 
            + " where geolocale_id = " + getId() 
            + " and taxon_name = " + org.calacademy.antweb.util.DBUtil.sqlQuote(taxonName);
        return updateSql;    
    }
    
    public String getImageCountQuery(String taxonName) {
        String theQuery = " select image_count from geolocale_taxon " 
            + " where taxon_name = \"" + taxonName + "\" "
		    + " and geolocale_id = " + getId();
        return theQuery;    
    }

    /**
     * The specimens of this place, as the specimen counts take them (getCountSpecimensQuery):
     * islands by specimen.island_country, adm1s by their country and name (adm1Criteria; B26, fixed
     * 2026-11-09), countries by specimen.country; regions and subregions by getSpecimenPlaceJoin()
     * (their countries). Specimen alias s. Names as SQL literals (DBUtil.sqlLiteral).
     */
    public String getSpecimenPlaceCriteria() {
      String name = getName() == null ? "" : getName();
      if (isIsland()) return " and s.island_country = " + DBUtil.sqlLiteral(name);
      if (Georank.ADM1.equals(getGeorank())) return adm1Criteria("s", getParent(), name);
      if (Georank.COUNTRY.equals(getGeorank())) return " and s.country = " + DBUtil.sqlLiteral(name);
      return "";
    }

    /**
     * The specimens of an adm1 (state, province), B26 fixed 2026-11-09 (Brian Fisher): collected in its country and
     * with its name, " and a.country = 'parent' and a.adm1 = 'name'" (a: the specimen table's alias). The country is
     * matched exactly as the country pages match theirs (specimen.country = the country's name). A specimen with this
     * adm1 and another country, or none, is not the state's (before: every adm1 of that name took it). Both columns
     * together use the index country_adm1_idx (country, adm1); adm1 alone used no index (production 2026-11-09: the
     * nightly Place list totals walked every ant specimen for each state, 4 hours). An adm1 without a parent country
     * takes no specimens. Prepared statements: ADM1_CONDITION with the parameters (parent, name).
     */
    public static String adm1Criteria(String alias, String parent, String name) {
      return " and " + alias + ".country = " + DBUtil.sqlLiteral(parent) + " and " + alias + ".adm1 = " + DBUtil.sqlLiteral(name);
    }

    /** adm1Criteria with bound parameters (parent country, adm1 name), for the specimen table aliased s. */
    public static final String ADM1_CONDITION = " and s.country = ? and s.adm1 = ?";

    /** Region or subregion page (not an island): its specimens are those of its countries. */
    public boolean isCountedFromCountries() {
      return !isIsland() && (Georank.REGION.equals(getGeorank()) || Georank.SUBREGION.equals(getGeorank()));
    }

    /**
     * Regions and subregions: a join (specimen alias s) to the specimens collected in their countries,
     * each specimen once (regionSpecimensSql). Empty for other places.
     */
    public String getSpecimenPlaceJoin() {
      if (!isCountedFromCountries()) return "";
      return " join (select distinct rs.code from (" + regionSpecimensSql(" and r.id = " + getId()) + ") rs) rsc on rsc.code = s.code";
    }

    /** Countable specimen statuses (StatusSet.getCountables). */
    public static final String COUNTABLE = "('valid', 'unrecognized', 'morphotaxon', 'indetermined', 'unidentifiable')";

    /**
     * The countries of regions and subregions (Brian Fisher, 2026-10-20): columns rid (region or
     * subregion id), cid, cname (country id and name), island (1: an island, its specimens are those
     * with specimen.island_country = cname, as on its own page). A subregion's countries are the valid
     * countries whose parent is the subregion; a region's are those of its subregions. rFilter: extra
     * condition on the region or subregion (alias r), e.g. " and r.id = 7" or " and r.id = ?" (then
     * the statement has 2 parameters), "" for all of them.
     */
    public static String regionCountriesSql(String rFilter) {
      String country = " c.georank = 'country' and c.is_valid = 1";
      String place = " and coalesce(r.is_island, 0) = 0" + rFilter;
      return "select r.id rid, c.id cid, c.name cname, coalesce(c.is_island, 0) island"
          + " from geolocale r join geolocale c on c.parent = r.name"
          + " where r.georank = 'subregion' and" + country + place
          + " union all"
          + " select r.id rid, c.id cid, c.name cname, coalesce(c.is_island, 0) island"
          + " from geolocale r join geolocale sr on sr.parent = r.name and sr.georank = 'subregion'"
          + " join geolocale c on c.parent = sr.name"
          + " where r.georank = 'region' and" + country + place;
    }

    /**
     * The specimens of regions and subregions: one row (k = region or subregion id, code, taxon_name)
     * for every specimen that the page of one of its countries counts (collected there, of a countable
     * status, identified to a name on that country's list). A specimen can come twice (an island and
     * its country in the same subregion): count distinct codes. rFilter as in regionCountriesSql; with
     * " and r.id = ?" the statement has 4 parameters.
     */
    public static String regionSpecimensSql(String rFilter) {
      return regionSpecimensSql(rFilter, "specimen", "specimen");
    }

    /**
     * The same statement reading the specimens from two tables with the specimen columns it names (alias s): byCountry
     * for the countries (specimen.country), byIsland for the islands (specimen.island_country). "specimen" twice gives
     * the statement above, character for character. Two names because the daily update's place image counts pass
     * session-private (TEMPORARY) tables of the specimens that have images, and MySQL cannot read one temporary table
     * twice in a statement (PlaceImageCountDb, 2026-11-11).
     */
    public static String regionSpecimensSql(String rFilter, String byCountry, String byIsland) {
      String rc = "(" + regionCountriesSql(rFilter) + ")";
      String list = " join geolocale_taxon ct on ct.geolocale_id = rc.cid and ct.taxon_name = s.taxon_name";
      String status = " and s.status in " + COUNTABLE;
      return "select rc.rid k, s.code code, s.taxon_name taxon_name from " + rc + " rc"
          + " join " + byCountry + " s on s.country = rc.cname" + list
          + " where rc.island = 0" + status
          + " union all"
          + " select rc.rid k, s.code code, s.taxon_name taxon_name from " + rc + " rc"
          + " join " + byIsland + " s on s.island_country = rc.cname" + list
          + " where rc.island = 1" + status;
    }

    /**
     * The specimens of regions and subregions as their pages count them since 2026-12-24 (Brian Fisher: the place page
     * equals the search, one rule for every kind of place; PlaceSpecimens): one row (k = region or subregion id, code)
     * for every specimen collected in one of its valid countries, whatever its name or status; the caller keeps ants
     * that are not red-flagged (PlaceSpecimens.counted). A specimen can come twice (an island and its country in the
     * same subregion): count distinct codes. rFilter and the two tables as in regionSpecimensSql, which stays the rule
     * of the LIST rows of a region (the Specimens column of its species list: names on its countries' lists).
     */
    public static String regionPlaceSpecimensSql(String rFilter, String byCountry, String byIsland) {
      String rc = "(" + regionCountriesSql(rFilter) + ")";
      return "select rc.rid k, s.code code from " + rc + " rc"
          + " join " + byCountry + " s on s.country = rc.cname"
          + " where rc.island = 0"
          + " union all"
          + " select rc.rid k, s.code code from " + rc + " rc"
          + " join " + byIsland + " s on s.island_country = rc.cname"
          + " where rc.island = 1";
    }

    // Images of each taxon on the list (geolocale_taxon.image_count, "N Images" on the place's image
    // pages): since 2026-10-20 only the images of the specimens of this place (before: of all
    // specimens of the name, anywhere), the same specimens as the list's specimen counts (regions and
    // subregions: the specimens of their countries).
    // CountDb.imageCountCrawl() adds the species rows up to their genus, subfamily and family rows by the
    // taxon tree (parent_taxon_name; 2026-10-22, B40), so the order no longer matters.
    public String getTaxonImageCountQuery() {
      String query = "select s.taxon_name taxonName, s.family family, s.subfamily subfamily " 
           + ", s.genus genus, s.species species, count(i.id) imageSum"   // ant images only (2026-10-27)
           + " from specimen s" + getSpecimenPlaceJoin()
           + org.calacademy.antweb.home.StatisticsDb.ANT_IMAGES_OF_SPECIMEN
           + " join geolocale_taxon gt on s.taxon_name = gt.taxon_name "
           + " where gt.geolocale_id = " + getId()
           + getSpecimenPlaceCriteria()
           + " and s.status in " + StatusSet.getCountables()
           + " group by s.taxon_name, s.family, s.subfamily, s.genus, s.species"
           + " order by s.family, s.subfamily, s.genus, s.taxon_name";
      return query;
    }

// -------------------------

    
    public String toString() {
      return getName();
    }

    public String toLog() {
      return getName() + " isoCode:" + getIsoCode() + " iso3Code:" + getIso3Code() + " isIsland:" + isIsland();
    }

    // Used from browse pages.
    public String getChangeViewOptions(String taxonName, String otherUrl, Connection connection) {
        String changeViewOptions = "";
        GeolocaleDb geolocaleDb = new GeolocaleDb(connection);
        
		ArrayList<Geolocale> regions = geolocaleDb.getChildrenWithTaxon(taxonName, "region", null);

        //A.log("getChangeViewOptions() taxonName:" + taxonName + " otherUrl:" + otherUrl + " regions:" + regions);    

		for (Geolocale region : regions) {
      	  changeViewOptions += "<li><a href='" + Html.escAttr(otherUrl + (otherUrl != null && otherUrl.contains("?") ? "&" : "?") + region.getParams()) + "'>" + Html.esc(region.getName()) + "</a></li>";
		  ArrayList<Geolocale> subregions = geolocaleDb.getChildrenWithTaxon(taxonName, "subregion", region);
		  for (Geolocale subregion : subregions) {
			changeViewOptions += "<li>&nbsp;&nbsp;<a href='" + Html.escAttr(otherUrl + (otherUrl != null && otherUrl.contains("?") ? "&" : "?") + subregion.getParams()) + "'>" + Html.esc(subregion.getName()) + "</a></li>";
			ArrayList<Geolocale> countries = geolocaleDb.getChildrenWithTaxon(taxonName, "country", subregion);
			for (Geolocale country : countries) {
  			  changeViewOptions += "<li>&nbsp;&nbsp;&nbsp;&nbsp;<a href='" + Html.escAttr(otherUrl + (otherUrl != null && otherUrl.contains("?") ? "&" : "?") + country.getParams()) + "'>" + Html.esc(country.getName()) + "</a></li>";
			  ArrayList<Geolocale> adm1s = geolocaleDb.getChildrenWithTaxon(taxonName, "adm1", country);
			  for (Geolocale adm1 : adm1s) {
			    if (adm1.isLive()) {
                    A.log("getChangeViewOptions() options:" + adm1.getName());
                    changeViewOptions += "<li>&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;<a href='" + Html.escAttr(otherUrl + (otherUrl != null && otherUrl.contains("?") ? "&" : "?") + adm1.getParams()) + "'>" + Html.esc(adm1.getName()) + "</a></li>";

                }
			  }
			}
		  }
		}
        return changeViewOptions;
    } 

    // Used from taxonomic pages
    public String getChangeViewOptions(String otherUrl) {
        String changeViewOptions = "";
  	    boolean isOverviewPage = otherUrl.contains(getTargetDo());

        if (REGION.equals(getGeorank())) {
          ArrayList<Geolocale> regions = GeolocaleMgr.getRegions();
          changeViewOptions += "<li>Regions</li>";
          for (Geolocale region: regions) {
            if (!getName().equals(region.getName())) {            
 			  if (isOverviewPage) {
			    changeViewOptions += "<li>&nbsp;&nbsp;<a href='" + Html.escAttr(region.getThisPageTarget()) + "'>" + Html.esc(region.getName()) + "</a></li>";
			  } else {
                changeViewOptions += "<li>&nbsp;&nbsp;<a href='" + Html.escAttr(otherUrl + (otherUrl != null && otherUrl.contains("?") ? "&" : "?") + region.getParams()) + "'>" + Html.esc(region.getName()) + "</a></li>";
              }
            }
          }
        }

        if (SUBREGION.equals(getGeorank())) {
          ArrayList<Geolocale> subregions = GeolocaleMgr.getSubregions();
          changeViewOptions += "<li>Subregions</li>";
          for (Geolocale subregion: subregions) {
            if (!getName().equals(subregion.getName())) {
 			  if (isOverviewPage) {
			    changeViewOptions += "<li>&nbsp;&nbsp;<a href='" + Html.escAttr(subregion.getThisPageTarget()) + "'>" + Html.esc(subregion.getName()) + "</a></li>";
			  } else {
                changeViewOptions += "<li>&nbsp;&nbsp;<a href='" + Html.escAttr(otherUrl + (otherUrl != null && otherUrl.contains("?") ? "&" : "?") + subregion.getParams()) + "'>" + Html.esc(subregion.getName()) + "</a></li>";
              }
            }  
          }
        }
        
        if (COUNTRY.equals(getGeorank())) {
          ArrayList<Geolocale> countries = GeolocaleMgr.getValidCountries();
          changeViewOptions += "<li>Countries</li>";
          for (Geolocale country : countries) {
            if (!getName().equals(country.getName())) {
 			  if (isOverviewPage) {
			    changeViewOptions += "<li>&nbsp;&nbsp;<a href='" + Html.escAttr(country.getThisPageTarget()) + "'>" + Html.esc(country.getName()) + "</a></li>";
			  } else {
                changeViewOptions += "<li>&nbsp;&nbsp;<a href='" + Html.escAttr(otherUrl + (otherUrl != null && otherUrl.contains("?") ? "&" : "?") + country.getParams()) + "'>" + Html.esc(country.getName()) + "</a></li>";
              }
            }
          }
        }
        if (ADM1.equals(getGeorank()))  {
            changeViewOptions += "<li>Adm1</li>";
            Geolocale parent = GeolocaleMgr.getDeepGeolocale(getParent(), COUNTRY);
            if (parent == null) return "";
            ArrayList<Geolocale> adm1s = parent.getChildren();
            for (Geolocale adm1 : adm1s) {
              if (adm1.isLive()) {
                  if (!getName().equals(adm1.getName())) {
                      if (isOverviewPage) {
                          changeViewOptions += "<li>&nbsp;&nbsp;<a href='" + Html.escAttr(adm1.getThisPageTarget()) + "'>" + Html.esc(adm1.getName()) + "</a></li>";
                      } else {
                          changeViewOptions += "<li>&nbsp;&nbsp;<a href='" + Html.escAttr(otherUrl + (otherUrl != null && otherUrl.contains("?") ? "&" : "?") + adm1.getParams()) + "'>" + Html.esc(adm1.getName()) + "</a></li>";
                      }
                  }
              }
            }
        }

        if (!"".equals(changeViewOptions) && !Project.isPerformanceSensitive(otherUrl)) changeViewOptions = Overview.selectSeparator + changeViewOptions;

        return changeViewOptions;
    }

    public String getChildrenListDisplay(String validOrLive, String overviewOrList, String rank) {  
      if ("adm1".equals(getGeorank())) return "";
      Geolocale geolocale = GeolocaleMgr.getDeepGeolocale(getName(), getGeorank());
      if (geolocale == null) {
        //s_log.warn("getChildrenListDisplay() name:" + getName() + " georank:" + getGeorank() + " geolocale:" + geolocale);
        return "";
      }
      ArrayList<Geolocale> children = geolocale.getChildren();
      if (children.isEmpty()) return "";
      int i = 0;
      String display = "";
      for (Geolocale child : children) {
        if ("valid".equals(validOrLive) && !child.getIsValid()) continue;
        if ("live".equals(validOrLive) && !child.getIsLive()) continue;        
        if ("list".equals(overviewOrList) && georank.equals("country") && !getIsUseChildren()) continue;
        ++i;
        if (i == 1) display = "<b>" + getChildrenHeading() + ":</b> ";
        if (i > 1) display += ", ";
        if ("overview".equals(overviewOrList))
          display += "<a href='" + Html.escAttr(child.getThisPageTarget()) + "'>" + Html.esc(child.getName()) + "</a>";
        if ("list".equals(overviewOrList))
          if (!georank.equals("country") || getIsUseChildren())
            display += "<a href='" + Html.escAttr(AntwebProps.getDomainApp() + "/taxonomicPage.do?rank=" + rank + "&" + child.getParams()) + "'>" + Html.esc(child.getName()) + "</a>";
      }
      // where the names come from, under a country's own list (2026-11-21)
      if (i > 0 && "overview".equals(overviewOrList) && geolocale instanceof Country) {
        String note = Country.adm1NamesNote(geolocale.getIsoCode(), geolocale.isIsland());
        if (!note.isEmpty()) display += "<br><span class=\"adm1-names-note\" style=\"font-size:smaller;color:#666\">" + Html.esc(note)
            + " <a href=\"https://www.iso.org/iso-3166-country-codes.html\">About ISO 3166-2</a></span>";
      }
      return display;
    }
    
}
