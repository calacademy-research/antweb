package org.calacademy.antweb;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.calacademy.antweb.geolocale.*;
import org.calacademy.antweb.home.ImageDb;
import org.calacademy.antweb.home.ImagePickDb;
import org.calacademy.antweb.search.Suggestion;
import org.calacademy.antweb.sort.*;
import org.calacademy.antweb.util.*;

import java.io.Serializable;
import java.math.BigDecimal;
import java.sql.*;
import java.util.Date;
import java.util.*;

/**
 * A name in AntWeb and the base class behind the taxon pages: Family, Specimen, Homonym, DummyTaxon and the
 * Kingdom, Phylum, Class and Order placeholders extend it, and Subfamily, Genus and Species (subspecies too) extend
 * Family in turn. Holds the name's fields from table taxon (rank, status, author and date, fossil, type, current
 * valid name), its row in the place's list (initTaxonSet, TaxonSet), its images (setImages: the default specimen of
 * each caste from taxon_prop, else a child's, else a specimen with a head shot), its children (setChildren, from
 * the place's list), the page text (description_edit), habitat summaries, map, the page addresses (browser params)
 * and the sorting of child lists (sortTaxa, package sort). Loaded by TaxonDb; used by the taxon pages
 * (BrowseAction: description.do, browse.do, images.do), lists, search and uploads. Docs: docs/flows/taxon-pages.md,
 * docs/data-model.md (taxon).
 */
public class Taxon implements Describable, Serializable, Comparable<Taxon> {

    public final static int MAX_DISPLAY = 2000;
      // May be overridden by a &limit= parameter in browse.do pages.

    public int compareTo(Taxon other) {
        //A.log("compareTo() fullName:" + getFullName() + " vs " + other.getFullName());
        if (getFullName() == null) return 1;
        if (other == null) {
          s_log.warn("compareTo() WST other is null. FullName:" + getFullName());
          return 1;
        }
        if (other.getFullName() == null) return 1;
        return getFullName().compareTo(other.getFullName());
    }

    private static final Log s_log = LogFactory.getLog(Taxon.class);

    protected Taxon parent;
    protected String name;
    //protected int taxonId;
    //protected int parentTaxonId;
    protected String parentTaxonName;
    
    protected String prettyName;
    protected String rank;
    protected String theXml;
    protected Hashtable<String, String> description;
    protected Vector<String> habitats;
    protected Vector<String> microhabitats;
    protected Vector<String> methods;
    protected String types;
    protected String elevations = "";
    protected String collectDateRange = "";
    protected ArrayList<Taxon> children;
    // 2026-10-27 (images from anywhere): the codes of the children (specimens) from the chosen place, when the
    // children were fetched from anywhere (Species.setChildren with global); null otherwise.
    protected Set<String> placeCodes;
    protected ArrayList similar;
    protected String similarComparisonString;
    protected String test;
    private Connection connection;

    protected String kingdomName;
    protected String phylumName;
    protected String className;
    protected String orderName;
    protected String family;
    protected String subfamily;
    protected String tribe;
    protected String genus;
    protected String subgenus;
    protected String speciesGroup;
    protected String species;
    protected String subspecies;

    protected String browserParams;
    protected Map map;
    protected String fullName;
    protected Hashtable<String, SpecimenImage> images;
    protected boolean hasImages;
    protected String code;
    //protected String nextRank = "";
    protected int childrenCount;
    protected int childImagesCount;
    protected int imageCount;
    protected int hasImagesCount = 0;
    
    protected int similarCount;    
    protected final Formatter myFormatter = new Formatter();
    protected String binomial = "";
    protected boolean fossil;
    protected boolean extant = false;
    protected String source;
    protected int lineNum = 0;
    protected String insertMethod;
    protected Timestamp created;
    protected String execTime;
    protected boolean isType = false;
    protected boolean isAntCat = false;
    protected boolean isPending = false;
    //protected String authorDate = "";

    protected int antcatId;
    protected String authorDate = "";
    protected String authorDateHtml = "";
    protected String authors = "";
    protected String year = "";
    protected String status = "";
    protected boolean isAvailable = false;
    protected String currentValidName = "";
    protected String currentValidTaxonName = "";
    protected String currentValidRank = "";
    protected String currentValidParent = "";
    protected boolean originalCombination = false;
    protected String wasOriginalCombination = "";
    protected String country = "";
    protected String bioregion = "";
    protected int holId;
    protected int groupId;

    private String chartColor;
    
    private String maleSpecimen;
    private String workerSpecimen;
    private String queenSpecimen;

    private String bioregionMap;  // only for genera
    private String introducedMap; // only for species
    
    protected Vector<String> homonymAuthorDates;
    //private ArrayList<Project> projects = null;
    private ArrayList<Country> countries;
    private ArrayList<Bioregion> bioregions;
    
    protected TaxonSet taxonSet;
    
    private String uploadDate;  // Used on the specimenReport.jsp

    private transient ArrayList<String> countryList;
    private transient ArrayList<String> adm1List;

    public boolean equals(Object o) {
      String thisTaxonName = getTaxonName();
      if (o == null) return false;
      String thatTaxonName = ((Taxon) o).getTaxonName();
        return thisTaxonName.equals(thatTaxonName);
    }
    
    protected String seeAlso;
    protected String alsoDatabased;

    //private static String debugCode = null;
    private static final String debugCode = "ponerinaethaumatomyrmex zeteki";

    /*
    // Called from getInstance() above.
    public void finishInstance(Connection connection) throws SQLException {
            
        //A.log("getInstance() taxon:" + taxon.getClass() + " isExtant:" + taxon.isExtant() + " subfamily:" + taxon.getSubfamily());

        init(connection);
        setDescription(new DescEditDb(connection).getDescEdits(this, false)); // false is isManualEntry
        setHabitats(connection);
        setMicrohabitats(connection);
        setMethods(connection);
        setTypes(connection);
              
        setElevations(connection);
        setCollectDateRange(connection);

        //setGeolocales();
        setCountries(new GeolocaleTaxonDb(connection).getCountries(getTaxonName()));
        setBioregions(new BioregionTaxonDb(connection).getBioregions(getTaxonName()));
        
        setHomonymAuthorDates(connection);

        // setSeeAlso()?
    }
*/
    public boolean isDummy() {
      return false;
    }

    public static Taxon getTaxon(Hashtable<String, Object> item) {
        String rank = (String) item.get("rank");
        Taxon taxon = getTaxonOfRank(rank);
        taxon.setKingdomName((String) item.get("kingdom_name"));
        taxon.setPhylumName((String) item.get("phylum_name"));
        taxon.setOrderName((String) item.get("order_name"));
        taxon.setClassName((String) item.get("class_name"));
        taxon.setFamily((String) item.get("family"));
        taxon.setSubfamily((String) item.get("subfamily"));

        taxon.setTribe((String) item.get("tribe"));
        taxon.setGenus((String) item.get("genus"));
        taxon.setSubgenus((String) item.get("subgenus"));
        taxon.setSpecies((String) item.get("species"));
        taxon.setSubspecies((String) item.get("subspecies"));

        taxon.setStatus((String) item.get("status"));
        taxon.setGroupId((Integer) item.get("access_group"));   // Why not this one?
        taxon.setSource((String) item.get("source"));

        //taxon.setLineNum((Integer) item.get("line_num"));
        //String lineNum = (String) item.get("line_num");
        //taxon.setLineNum(Integer.valueOf(lineNum).intValue());
        taxon.setLineNum(getIntFor(item, "line_num"));

        taxon.setInsertMethod((String) item.get("insert_method"));
        taxon.setCreated((Timestamp) item.get("created"));

        //taxon.setIsFossil((Integer) item.get("fossil") == 1);
        //String isFossilStr = (String) item.get("fossil");
        //int isFossil = 0; // arbitary default?
        //if (isFossilStr != null) isFossil = Integer.valueOf(isFossilStr).intValue();
        //taxon.setIsFossil(isFossil == 1);
        taxon.setIsFossil(getBoolFor(item, "fossil"));


        // taxon.setIsType((Integer) item.get("type") == 1);
        //String isTypeStr = (String) item.get("type");
        //int isType = Integer.valueOf(isTypeStr).intValue();
        //taxon.setIsType(isType == 1);
        taxon.setIsType(getBoolFor(item, "type"));

        //taxon.setIsAntCat((Integer) item.get("antcat") == 1);
        //String isAntCatStr = (String) item.get("antcat");
        //int isAntCat = Integer.valueOf(isAntCatStr).intValue();
        //taxon.setIsAntCat(isAntCat == 1);
        taxon.setIsAntCat(getBoolFor(item, "antcat"));

        //taxon.setAntcatId((Integer) item.get("antcat_id"));
        //String antcatId = (String) item.get("antcat_id");
        //taxon.setAntcatId(Integer.valueOf(antcatId).intValue());
        taxon.setAntcatId(getIntFor(item, "antcat_id"));

        //taxon.setIsPending((Integer) item.get("pending") == 1);
        //String isPendingStr = (String) item.get("pending");
        //int isPending = Integer.valueOf(isPendingStr).intValue();
        //taxon.setIsPending(isPending == 1);
        taxon.setIsPending(getBoolFor(item, "pending"));

        taxon.setAuthorDate((String) item.get("author_date"));
        taxon.setAuthorDateHtml((String) item.get("author_date_html"));
        taxon.setAuthors((String) item.get("authors"));
        taxon.setYear((String) item.get("year"));

        //taxon.setIsAvailable((Integer) item.get("available") == 1);
        //String isAvailableStr = (String) item.get("available");
        //int isAvailable = Integer.valueOf(isAvailableStr).intValue();
        //taxon.setIsAvailable(isAvailable == 1);
        taxon.setIsAvailable(getBoolFor(item, "available"));

        taxon.setCurrentValidName((String) item.get("current_valid_name"));
        taxon.setCurrentValidRank((String) item.get("current_valid_rank"));
        taxon.setCurrentValidParent((String) item.get("current_valid_parent"));

        //taxon.setIsOriginalCombination((Integer) item.get("original_combination") == 1);
        //String isOriginalCombinationStr = (String) item.get("original_combination");
        //int isOriginalCombination = Integer.valueOf(isOriginalCombinationStr).intValue();
        //taxon.setIsOriginalCombination(isOriginalCombination == 1);
        taxon.setIsOriginalCombination(getBoolFor(item, "original_combination"));

        taxon.setWasOriginalCombination((String) item.get("was_original_combination"));
        taxon.setParentTaxonName((String) item.get("parent_taxon_name"));
        //taxon.setImageCount((Integer) item.get("image_count") == 1);
        //taxon.setHolId((Integer) item.get("hol_id") == 1);
        taxon.setChartColor((String) item.get("chart_color"));
        // old_speciesGroup

        return taxon;
    }

    private static boolean getBoolFor(Hashtable item, String key) {
        String valueStr = (String) item.get(key);
        int intValue = 0; // arbitary default?
        if (valueStr != null) intValue = Integer.parseInt(valueStr);
        return intValue == 1;
    }
    private static int getIntFor(Hashtable item, String key) {
        String strValue = (String) item.get(key);
        int intValue = 0;
        if (strValue != null) intValue = Integer.parseInt(strValue);
        return intValue;
    }

    public void initTaxonSet(Connection connection, Overviewable overview) throws SQLException {
        // Overridden by Specimen only.

        if (taxonSet == null) { 
          TaxonSet taxonSet = overview.getTaxonSet(getTaxonName(), rank, connection);
          
          //if ("Mayotte".equals(overview.getName())) A.log("initTaxonSet() overview:" + overview + " class:" + taxonSet.getClass() + " rank:" + rank + " taxonSet:" + taxonSet + " size:" + taxonSet.getNextSubtaxon());

          setTaxonSet(taxonSet);
        }
    }

    //public ProjTaxon getProjTaxon() {
    //  return (ProjTaxon) getTaxonSet();
    //}    
    public TaxonSet getTaxonSet() {

      if (taxonSet == null) {
        // This is a backup ass covering maneuver in case the server does not set a Taxon's projTaxon,
        //   to avoid a null pointer exception.
        //s_log.error("getProjTaxon() taxonName:" + getTaxonName() + " rank:" + getRank());
        return new ProjTaxon("allantwebants", "formicidae", "family");
      }

      // Taxons only have one ProjTaxon at a time, depending on what was selected at request time, on the server.
      return taxonSet;
    }
    // Was setProjTaxon()
    public void setTaxonSet(TaxonSet taxonSet) {
        this.taxonSet = taxonSet;
    }
    
    
    public void setCountryList(ArrayList<String> countryList) {
      this.countryList = countryList;
    }
    public ArrayList<String> getCountryList() {
      return this.countryList;
    }
    public void setAdm1List(ArrayList<String> adm1List) {
      this.adm1List = adm1List;
    }
    public ArrayList<String> getAdm1List() {
      return this.adm1List;
    }
    public void setBioregionMap(String bioregionMap) {
      this.bioregionMap = bioregionMap;
    }
    public String getBioregionMap() {
      return this.bioregionMap;
    }     
    public ArrayList<Bioregion> getNativeBioregions() {
		String bioregionMap = getBioregionMap();
		return TaxonPropMgr.getNativeBioregionList(bioregionMap);
        //return bioregionsStr;
    }
    
    public void setIntroducedMap(String introducedMap) {
      this.introducedMap = introducedMap;
    }
    public String getIntroducedMap() {
      return this.introducedMap;
    }
    public String getIntroducedStr() {
        // True means native! Counter-intuitive.
		String introducedMap = getIntroducedMap();
		s_log.debug("getIntroducedStr() introducedMap:" + introducedMap);
		String introducedStr = TaxonPropMgr.getNonNativeBioregionsStr(introducedMap);
		return introducedStr;
    }
    public String getNativeStr() {
        // True means native! Counter-intuitive.
		String introducedMap = getIntroducedMap();
		//A.log("getNativeStr() introducedMap:" + introducedMap);
		String nativeStr = TaxonPropMgr.getNativeBioregionsStr(introducedMap);
		return nativeStr;
    }

    public String getPrettyConciseName() {
      String name = getPrettyName();
      try {
        name = removeParens(name);
      } catch (OutOfMemoryError e) {
        s_log.warn("getPrettyConciseName() name:" + name + " e:" + e);
      }
      return name;
    }

    public String removeParens(String name) {
      if (name == null) return null;

      // remove everything inside the parens and any extra spaces left over
      // return name.replaceAll("\\(.*?\\)", "").replaceAll("\\s+", " ");

      int i = 0;
      while (name.contains("(") && name.contains(")")) {
        ++i;
        if (i > 5) break;
        int lParenPos = name.indexOf("(");      
        int rParenPos = name.indexOf(")");
        name = name.substring(0, lParenPos) + name.substring(rParenPos + 1).trim();
      }
      return name;
    }

    public String getPrettyTaxonName() {
      return getPrettyName();
    }
    // Also see: getPrettyTaxonName(String taxonName)  below
    public String getPrettyName() {
        // So, for instance, myrmicinaecrematogaster aberrans assmuthi  =  Crematogaster aberrans assmuthi 

        if (prettyName == null) {
            setPrettyName();
        }
        //A.log("getPrettyName() prettyName:" + prettyName);
        return prettyName;
    }

    public void setPrettyName() {
        if (Rank.SPECIMEN.equals(getRank())) {
            this.prettyName = getFullName().toUpperCase();
        } else {
            this.prettyName = org.calacademy.antweb.util.HybridName.shown(new Formatter().capitalizeFirstLetter(getFullName()));
            if (subgenus != null && subgenus.length() > 0) {
                this.prettyName = new Formatter().capitalizeSubgenus(this.prettyName);
            }
        }
        //A.log("setPrettyName() rank:" + getRank() + " prettyName:" + this.prettyName + " subgenus:" + subgenus + " fullName:" + getFullName());
    }
    
    public static String getNoSubfamilyTaxonName(String taxonName) {
      // The Antcat current_valid_name does not include subfamily
      String noSubfamilyTaxonName = null;
      int inaeIndex = taxonName.indexOf("inae");
      
      if (inaeIndex == taxonName.length() - 4 || "incertae_sedis".equals(taxonName)) {
        // This is a subfamily.
        return taxonName;
      }
      
      if (taxonName.contains("inae")) {
        noSubfamilyTaxonName = taxonName.substring(inaeIndex + 4);
      }
      if (taxonName.contains("incertae_sedis")) {
        noSubfamilyTaxonName = taxonName.substring(INCERTAE_SEDIS.length());   // 14, was 15: lost the genus's first letter
      }
      s_log.debug("taxonName:" + taxonName + " noSubfamilyTaxonName:" + noSubfamilyTaxonName);
      return noSubfamilyTaxonName;      
    }
    
    /** The subfamily part of a genus without subfamily (incertae_sedisnoonilla). */
    static final String INCERTAE_SEDIS = "incertae_sedis";

    public String getLongPrettyTaxonName() {
      return Taxon.getLongPrettyTaxonName(getTaxonName());
    }
    public static String getLongPrettyTaxonName(String taxonName) {
      String longPrettyTaxonName = taxonName;
      int inaeIndex = taxonName.indexOf("inae");
      if (taxonName.contains("inae")) {
        longPrettyTaxonName = new Formatter().capitalizeFirstLetter(taxonName.substring(0, inaeIndex + 4)) + " " + new Formatter().capitalizeFirstLetter(taxonName.substring(inaeIndex + 4));
      }
      if (taxonName.contains("incertae_sedis")) {
        longPrettyTaxonName = "Incertae Sedis " + new Formatter().capitalizeFirstLetter(taxonName.substring(INCERTAE_SEDIS.length()));
      }
      //A.log("taxonName:" + taxonName + " prettyTaxonName:" + prettyTaxonName);
      return longPrettyTaxonName;
    }

    public String getTaxonNameDisplay() {
      return Taxon.getPrettyTaxonName(getTaxonName());
    }    

    public static String getDisplayName(String taxonName) {
      return Taxon.displayTaxonName(taxonName);    
    }
    public static String displayTaxonName(String taxonName) {
      return Taxon.getPrettyTaxonName(taxonName);
    }

    /** Link to a taxon page for upload reports. Values may come from a curator's file, so they are escaped. */
    public static String makeDescriptionLink(String taxonName) {
      return makeDescriptionLink(taxonName, displayTaxonName(taxonName));
    }
    public static String makeDescriptionLink(String taxonName, String display) {
      return "<a href='" + AntwebProps.getDomainApp() + "/description.do?taxonName=" + Html.url(taxonName) + "'>" + Html.esc(display) + "</a>";
    }

    // Not to be confused with Specimen.getTaxonPrettyName() or getPrettyTaxonName() above.
    public static String getPrettyTaxonName(String taxonName) {
      // This is preferred over displayTaxonName(taxonName)
      // myrmicinaecrematogaster aberrans assmuthi  =  Crematogaster aberrans assmuthi
      if (taxonName == null) return "";
      String prettyTaxonName = taxonName;
      int inaeIndex = taxonName.indexOf("inae");

      if (inaeIndex == taxonName.length() - 4 || "incertae_sedis".equals(taxonName)) {
        // This is a subfamily.
        return new Formatter().capitalizeFirstLetter(taxonName);
      }
      if (taxonName.contains("inae)")) {
        prettyTaxonName = taxonName.substring(inaeIndex + 5);
      } else if (taxonName.contains("inae")) {
        prettyTaxonName = taxonName.substring(inaeIndex + 4);
      }
      if (taxonName.contains("incertae_sedis")) {
        prettyTaxonName = taxonName.substring(14);
      }
      prettyTaxonName = prettyTaxonName.trim();      
      prettyTaxonName = new Formatter().capitalizeFirstLetter(prettyTaxonName);
      //A.log("taxonName:" + taxonName + " prettyTaxonName:" + prettyTaxonName);
      return org.calacademy.antweb.util.HybridName.shown(prettyTaxonName);
    }

    // Works for genus and up.
    public static String getTaxonNameFromPrettyName(String prettyName) {
      if ("Formicidae".equals(prettyName)) return "formicidae";
      
      String lowerName = prettyName.toLowerCase();
      
      // Maybe a subfamily?
      if (Subfamily.isValidAntSubfamily(lowerName)) return lowerName;

      // Maybe a genus?
      if (!prettyName.contains(" ")) {
        Genus genus = TaxonMgr.getGenusFromName(lowerName);
        if (genus != null) return genus.getTaxonName();
      }

      // Maybe a species or subspecies?
      String[] splitNames = lowerName.split(" ");
      String genusName = splitNames[0];
      Genus genus = TaxonMgr.getGenusFromName(genusName);

      //A.log("getTaxonNameFromPrettyName() prettyName:" + prettyName + " genus:" + genus + " genusName:" + genusName);

      if (genus != null) {
        return genus.getSubfamily() + stored(lowerName);
      }

      s_log.debug("getTaxonFromPrettyName() not found:" + prettyName);
      return null;
    }

    /** A name in small letters as it is stored: a hybrid, "solenopsis invicta x richteri", has one word for its epithet (D-700). */
    public static String stored(String lowerName) {
      int space = lowerName.indexOf(' ');
      String hybrid = space < 0 ? null : org.calacademy.antweb.util.HybridName.epithet(lowerName.substring(space + 1));
      return hybrid == null ? lowerName : lowerName.substring(0, space + 1) + hybrid;
    }

    // Works for genus and up.
    public static String getRankFromTaxonName(String prettyName) {
      if ("Formicidae".equals(prettyName)) return Rank.FAMILY;
      
      String lowerName = prettyName.toLowerCase();
      
      // Maybe a subfamily?
      if (Subfamily.isValidAntSubfamily(lowerName)) return Rank.SUBFAMILY;

      // Maybe a genus?
      if (!prettyName.contains(" ")) {
        Genus genus = TaxonMgr.getGenusFromName(lowerName);
        if (genus != null) return Rank.GENUS;
      }

      // Maybe a species or subspecies?
      String[] splitNames = lowerName.split(" ");
      String genusName = splitNames[0];
      Genus genus = TaxonMgr.getGenusFromName(genusName);

      if (genus != null) {
        return Rank.GENUS;
      }

      return Rank.SPECIES;
    }
    
    public String getPrettyFamily() {
      if (family == null) return "";
      return Formatter.initCap(family);
    }
    
    public String getPrettySubfamily() {
      if (subfamily == null) return "";
      return Formatter.initCap(subfamily);
    }

    public String getPrettyGenus() {
      if (genus == null) return "";
      return Formatter.initCap(genus);
    }

    public String getPrettySpecies() {
      if (species == null) return "";
      return org.calacademy.antweb.util.HybridName.shown(species);
    }

    public String getPrettySubspecies() {
      if (subspecies == null) return "";
      return subspecies;
    }

    public static String displaySubfamilyGenus(String subfamily, String genus) {
      String displaySubfamilyGenus = Formatter.initCap(subfamily) + " " + Formatter.initCap(genus);
      //A.log("taxonName:" + taxonName + " prettyTaxonName:" + prettyTaxonName);
      return displaySubfamilyGenus;        
    }
    
    public static String displaySubfamilyGenus(String subfamilyGenus) {
      // This subfamilyGenus is a taxonName.  For instance: incertis_sedisnoonilla
      String displaySubfamilyGenus = subfamilyGenus;
      String subfamily = "";
      String genus = "";
      int inaeIndex = subfamilyGenus.indexOf("inae");
      if (subfamilyGenus.contains("inae")) {
        subfamily = subfamilyGenus.substring(0, inaeIndex + 4);
        genus = subfamilyGenus.substring(inaeIndex + 4);
      }
      if (subfamilyGenus.contains("incertae_sedis")) {
        subfamily = subfamilyGenus.substring(0, INCERTAE_SEDIS.length());
        genus = subfamilyGenus.substring(INCERTAE_SEDIS.length());
      }
      displaySubfamilyGenus = Formatter.initCap(subfamily) + " " + Formatter.initCap(genus);
      //A.log("taxonName:" + taxonName + " prettyTaxonName:" + prettyTaxonName);
      return displaySubfamilyGenus;    
    }
   
    public static String displaySubfamilyGenusLinkToGenus(String subfamily, String genus) {
      String displaySubfamilyGenus = Html.esc(Formatter.initCap(subfamily))  + " <a href='" + AntwebProps.getDomainApp() + "/description.do?rank=genus&amp;genus=" + Html.url(genus) + "'>" + Html.esc(Formatter.initCap(genus)) + "</a>";
      //A.log("taxonName:" + taxonName + " prettyTaxonName:" + prettyTaxonName);
      return displaySubfamilyGenus;        
    }
        
    public static String displaySubfamilyGenusLinkToGenus(String subfamilyGenus) {
      //just like displaySubfamilyGenus but hyperlinks only the genus without specifying subfamily.
      
      String displaySubfamilyGenus = subfamilyGenus;
      String subfamily = "";
      String genus = "";
      int inaeIndex = subfamilyGenus.indexOf("inae");
      if (subfamilyGenus.contains("inae")) {
        subfamily = subfamilyGenus.substring(0, inaeIndex + 4);
        genus = subfamilyGenus.substring(inaeIndex + 4);
      }
      if (subfamilyGenus.contains("incertae_sedis")) {
        subfamily = subfamilyGenus.substring(0, INCERTAE_SEDIS.length());
        genus = subfamilyGenus.substring(INCERTAE_SEDIS.length());
      }
      displaySubfamilyGenus = Html.esc(Formatter.initCap(subfamily)) + " <a href='" + AntwebProps.getDomainApp() + "/description.do?rank=genus&amp;genus=" + Html.url(genus) + "'>" + Html.esc(Formatter.initCap(genus)) + "</a>";
      //A.log("taxonName:" + taxonName + " prettyTaxonName:" + prettyTaxonName);
      return displaySubfamilyGenus;    
    }    
    
    public void setHomonymAuthorDates(Connection connection) throws SQLException {
      Vector<String> homonymAuthorDates = new Vector<>();
        String taxonName = getTaxonName();
      Statement stmt = null;
      ResultSet rset = null;
      try {
        String query = "select author_date " 
            + " from homonym " 
            + " where taxon_name = " + DBUtil.sqlQuote(taxonName);
        stmt = DBUtil.getStatement(connection, "setHomonymAuthorDates()");
        rset = stmt.executeQuery(query);
        //A.log("setHomonymAuthorDates() query:" + query);
        while (rset.next()) {
            String authorDate = rset.getString("author_date");
            homonymAuthorDates.add(authorDate);
        }
        //A.log("setHomonymAuthorDates() homonymAuthorDates:" + homonymAuthorDates);        
      } finally {
        DBUtil.close(stmt, rset, this, "setHomonymAuthorDates()");
      }
      this.homonymAuthorDates = homonymAuthorDates;
    }

    public Vector<String> getHomonymAuthorDates() {
      return this.homonymAuthorDates;
    }

    /** The line "For the history of this species under the replaced name ..." (upload.ReplacedHomonyms), HTML; "" when none. */
    private String replacedHomonymsHtml = "";
    public String getReplacedHomonymsHtml() { return replacedHomonymsHtml == null ? "" : replacedHomonymsHtml; }
    public void setReplacedHomonymsHtml(String html) { this.replacedHomonymsHtml = html; }

    /** The published treatment that supports this name's current status, AntCat's phrase (upload.StatusAct), HTML; "" when AntCat has none. On a
     *  specimen: of the name in its type status. */
    private String statusActHtml = "";
    public String getStatusActHtml() { return statusActHtml == null ? "" : statusActHtml; }
    public void setStatusActHtml(String html) { this.statusActHtml = html; }

    public String getAlsoDatabased() {
      return alsoDatabased;
    }
    
    public void setAlsoDatabased(Connection connection) throws SQLException {
    
      if (AntwebProps.isDevMode()) {
        s_log.warn("setAlsoDatabased()");
        AntwebUtil.logStackTrace();
      }

      // Was used by SetSeeAlso()
      String seeAlsoSynonyms = "";
      String taxonName = getTaxonName();
      Statement stmt = null;
      ResultSet rset = null;
      try {
       // String synTaxonName = Taxon.getNoSubfamilyTaxonName(getTaxonName());

        String query = "select taxon.current_valid_name " 
            + " from taxon " 
            + " where taxon.taxon_name = " + DBUtil.sqlQuote(taxonName)
            + "   and status = 'synonym'"
          ;
        stmt = DBUtil.getStatement(connection, "setSeeAlsoSynonyms()");
        rset = stmt.executeQuery(query);
        //A.log("setSeeAlsoSynonyms() query:" + query);
        while (rset.next()) {
            String currentValidName = rset.getString("taxon.current_valid_name");
            if (taxonName.equals(currentValidName)) continue;
            if (!"".equals(seeAlsoSynonyms)) {
              seeAlsoSynonyms += ", ";
            }
            if (!"subfamily".equals(getRank())) {
              currentValidName = getSubfamily() + currentValidName;
            }
            seeAlsoSynonyms += "<a href='" + AntwebProps.getDomainApp() + "/description.do?taxonName=" + Html.escAttr(currentValidName) + "'>" + Html.esc(Taxon.displayTaxonName(currentValidName)) + "</a>";
        }
        //A.log("setSeeAlsoSynonyms() seeAlsoSynonyms:" + seeAlsoSynonyms);        
        //return seeAlsoSynonyms;
        if (!"".equals(seeAlsoSynonyms))
          alsoDatabased = seeAlsoSynonyms;
      } finally {
        DBUtil.close(stmt, rset, this, "setSeeAlsoSynonyms()");
      }
    }
    
    public String getSeeAlso() {
      return seeAlso;
    }    
    
    public void setSeeAlso()  throws SQLException {
        // Overridden by Species.  
    }    
    

    public String getDetails() {
      String taxonString = "kingdom:" + getKingdomName() + " phylum:" + getPhylumName() 
        + " class:" + getClassName() + " order:" + getOrderName()
        + " family:" + getFamily() + " subfamily:" + getSubfamily() 
        + " tribe:" + getTribe() + " genus:" + getGenus()
        + " subgenus:" + getSubgenus() + " speciesgroup:" + getSpeciesGroup()
        + " species:" + getSpecies() + " subspecies:" + getSubspecies();
      return "{" + taxonString + "}";
    }
  
    public String getDetailsComplete() {
      return "taxonName:{" + getTaxonName() + "} rank:" + getRank() + " " + getDetails();    
    }

    public static Taxon getTaxonOfRank(String rank) {
        /* Called by GenericSearchResults.java and FieldGuideAction.java */
        Taxon taxon = null;
        if (Rank.KINGDOM.equals(rank)) {
            taxon = new Kingdom();
        } else if (Rank.PHYLUM.equals(rank)) {
            taxon = new Phylum();
//        } else if (Rank.PHYLUM.equals(rank)) {
//            taxon = new org.calacademy.antweb.Class();
        } else if (Rank.ORDER.equals(rank)) {
            taxon = new Order();
        } else if (Rank.FAMILY.equals(rank)) {
            taxon = new Family();
        } else if (Rank.SUBFAMILY.equals(rank)) {
            taxon = new Subfamily();
        } else if (Rank.TRIBE.equals(rank)) {
            taxon = new Tribe();
        } else if (Rank.GENUS.equals(rank)) {
            taxon = new Genus();
        } else if (Rank.SPECIES.equals(rank)) {
            taxon = new Species();
        } else if (Rank.SUBSPECIES.equals(rank)) {
            taxon = new Subspecies();
        } else if (Rank.SPECIMEN.equals(rank)) {
            taxon = new Specimen();
        } else {
            return null;
        }
        taxon.setRank(rank);
        return taxon;
    }

        public static Taxon getTaxonOfRank(String subfamily, String genus, String species, String subspecies) {
          return getTaxonOfRank(subfamily, genus, null, species, subspecies);
        }

        public static Taxon getTaxonOfRank(String subfamily, String genus, String subgenus, String species, String subspecies) {
        Taxon taxon = null;
        if (genus != null && species != null && subspecies != null) {
            taxon = new Subspecies();
            taxon.setRank("subspecies");
            taxon.setSubfamily(subfamily);
            taxon.setGenus(genus);
            taxon.setSubgenus(subgenus);
            taxon.setSpecies(species);
            taxon.setSubspecies(subspecies);
        } else if (genus != null && species != null) {
            taxon = new Species();
            taxon.setRank("species");
            taxon.setSubfamily(subfamily);
            taxon.setGenus(genus);
            taxon.setSubgenus(subgenus);
            taxon.setSpecies(species);
        } else if (genus != null) {
            taxon = new Genus();
            taxon.setRank("genus");
            taxon.setSubfamily(subfamily);
            taxon.setGenus(genus);
        } else if (subfamily != null) {
            taxon = new Subfamily();
            taxon.setRank("subfamily");
            taxon.setSubfamily(subfamily);
        }
        return taxon;
    }

    
    public String getRank() {
        return rank;
    }
    public void setRank(String rank) {
        this.rank = rank;
    }
    public Set<String> getPlaceCodes() {
        return placeCodes;
    }
    public void setPlaceCodes(Set<String> placeCodes) {
        // Lower case once here; ImagesAnywhere.isFromPlace is called once per specimen on a species images page.
        this.placeCodes = placeCodes == null ? null : ImagesAnywhere.lowerCodes(placeCodes);
    }

    // Convenience method
    public boolean isSpeciesOrSubspecies() {
      return "species".equals(getRank()) || "subspecies".equals(getRank());
    }

    private boolean validNameKey(String value) {
        boolean valid = true;

        if (value == null) return false;

        if (value.equals("null")) valid = false;
        if (value.equals("")) valid = false;

        if (!valid) {
            if (AntwebProps.isDevMode()) {
                if (!value.equals("")) s_log.warn("validNameKey(" + value + ") is not valid");
            }
        }
        return valid;
    }

    /** Wacky code here Thau.  I (Mark) moved this code from Utility class and simplified. Strange it is not
     * just a get/set method with construction happening in the appropriate place.
     * First called from TaxonMgr.populate(TaxonMgr.java:43
     * */
    private String taxonName;
    public String getTaxonName() {

        if (taxonName == null) {
            taxonName = makeTaxonName();
        }

        //if (AntwebProps.isDevMode() && taxonName != null && taxonName.contains("ahngeri")) {
        //    A.log("getTaxonName() taxonName:" + taxonName);
        //    AntwebUtil.logShortStackTrace();
        //}

        return taxonName;
    }

    public String makeTaxonName() {
      // This is what gets persisted in the taxon_name field of the taxon table.

      if (getRank() != null) {
        String returnVal = null;
        if (getRank().equals("kingdom")) returnVal = getKingdomName(); 
        if (getRank().equals("phylum")) returnVal = getPhylumName(); 
        if (getRank().equals("class")) returnVal = getClassName(); 
        if (getRank().equals("order")) returnVal = getOrderName(); 
        if (getRank().equals("family")) returnVal = getFamily(); 
        if (returnVal != null) {
          return returnVal;
        }
      }

      StringBuffer sb = new StringBuffer();
      if (validNameKey(getSubfamily())) {
          sb.append(getSubfamily());
      }
      if (validNameKey(getGenus())) {
          sb.append(getGenus());
      }
      if (validNameKey(getSpecies())) {
          sb.append(" " + getSpecies());
      }
      if (validNameKey(getSubspecies())) {
          sb.append(" " + getSubspecies());
      }

      String returnVal =  sb.toString();

      //if (taxonName != null && taxonName.contains("ahngeri")) A.log("makeTaxonName() subfamily:" + getSubfamily() + " genus:" + getGenus() + " species:" + getSpecies() + " subspecies:" + getSubspecies() + " returnVal:" + returnVal);

      return returnVal;
    }

    public String getSimpleName() {
        // Used in site_nav.jsp.  Useful for species or specimen only.
        String simpleName = new Formatter().capitalizeFirstLetter(getGenus()) + " " + getPrettySpecies();
        if (getSubspecies() != null && !"".equals(getSubspecies())) simpleName += " " + getSubspecies();
        return simpleName;
    }
  
    public String getParentTaxonName() {
        return parentTaxonName;
    }
    public void setParentTaxonName(String parentTaxonName) {
        this.parentTaxonName = parentTaxonName;
    }

    public String getKingdomName() {
        return kingdomName;
    }
    public void setKingdomName(String kingdomName) {
        this.kingdomName = kingdomName;
    }
    public String getPhylumName() {
        return phylumName;
    }
    public void setPhylumName(String phylumName) {
        this.phylumName = phylumName;
    }
    public String getClassName() {
        return className;
    }
    public void setClassName(String className) {
        this.className = className;
    }
    public String getOrderName() {
        return orderName;
    }
    public void setOrderName(String orderName) {
        this.orderName = orderName;
    }
    public String getFamily() {
        return family;
    }
    public void setFamily(String family) {
        this.family = family;
    }
 
    public String getSubfamily() {
        return subfamily;
    }
    public void setSubfamily(String subfamily) {
        this.subfamily = subfamily;
    }
    
    public String getTribe() {
        return tribe;
    }
    public void setTribe(String tribe) {
        this.tribe = tribe;
    }

    public String getGenus() {
        return genus;
    }
    public void setGenus(String genus) {
        this.genus = genus;
    }
    
    public String getSubgenus() {
        return subgenus;
    }
    public void setSubgenus(String subgenus) {
        this.subgenus = subgenus;
    }
    
    public String getSpeciesGroup() {
        return speciesGroup;
    }
    public void setSpeciesGroup(String speciesGroup) {
        this.speciesGroup = speciesGroup;
    }

    public String getSpecies() {
        return species;
    }
    public void setSpecies(String species) {
        this.species = species;
    }

    public String getSubspecies() {
        return subspecies;
    }
    public void setSubspecies(String subspecies) {
        this.subspecies = subspecies;
    }

    public String getSpeciesSubspecies() {
      String retval = getSpecies();
      if (getSubspecies() != null) retval += " " + getSubspecies();
      return retval;
    }
    
    public Taxon getParent() {
        return parent;
    }
    public void setParent(Taxon parent) {
        this.parent = parent;
    }

    // For Taxon objects... getName() knows what to do.
    public void setName(String name) {
    } // implements Describable

    public String getName() {
        if (Rank.FAMILY.equals(getRank())) return getFamily();
        if (Rank.SUBFAMILY.equals(getRank())) return getSubfamily();
        if (Rank.GENUS.equals(getRank())) return getGenus();
        if (Rank.SPECIES.equals(getRank())) return getSpecies();
        if (Rank.SUBSPECIES.equals(getRank())) return getSubspecies();

        // Does not seem to be a problem now. Some dynamicMap-body.jso requests don't have a taxon.
        //   like: https://www.antweb.org/bigMap.do?adm1Name=Florida&countryName=United%20States
        // Shouldn't have a taxon object, so could be refactored.
        
        //s_log.info(String.format("getName() for taxonName: %s has no rank: %s %n%s",
        //        getTaxonName(), getRank(), AntwebUtil.getShortStackTrace()));

        return null;
    }

    public String getFullName() {
        // Overridden
        return getName();
    }

    public String toString() {
        if (getRank() == null) return null;
        return getName();
    }

    public String toFullString() {
        String fullString = "";

        fullString += " taxarank:" + getRank()
                + " taxonName:" + getTaxonName()
                + " kindgom:" + getKingdomName()
                + " phylum:" + getPhylumName()
                + " order:" + getOrderName()
                + " class:" + getClassName()
                + " family:" + getFamily()
                + " subfamily:" + getSubfamily()
                + " tribe:" + getTribe()
                + " genus:" + getGenus()
                + " subgenus:" + getSubgenus()
                + " species:" + getSpecies()
                + " subspecies:" + getSubspecies();

        // These come from the init method.
        fullString += " status:" + getStatus()
          + " groupId:" + getGroupId()
          + " source:" + getSource()
          + " lineNum:" + getLineNum()
          + " insertMethod:" + getInsertMethod()
          + " created:" + getCreated()
          + " fossil:" + getIsFossil()
          + " isType:" + getIsType()
          + " isAntCat:" + getIsAntCat()
          + " antcatId:" + getAntcatId()
          + " isPending:" + getIsPending()
          + " authorDate:" + getAuthorDate()
          + " authorDateHtml:" + getAuthorDateHtml()
          + " authors:" + getAuthors()
          + " year:" + getYear()
          + " isAvailable:" + getIsAvailable()
          + " currentValidName:" + getCurrentValidName()
          + " currentValidRank:" + getCurrentValidRank()
          + " currentValidParent:" + getCurrentValidParent()
          + " isOriginalCombination:" + getIsOriginalCombination()
          + " wasOriginalCombination:" + getWasOriginalCombination()
          + " parentTaxonName:" + getParentTaxonName()
          + " imageCount:" + getImageCount()
          + " holidId:" + getHolId()
          + " chartColor:" + getChartColor();
        // old_speciesGroup

        fullString += " defaultMale:" + getDefaultSpecimen(Caste.MALE)
          + " defaultWorker:" + getDefaultSpecimen(Caste.WORKER)
          + " defaultQueen:" + getDefaultSpecimen(Caste.QUEEN)
          + " bioregionMap:" + getBioregionMap()
          + " introduceMap:" + getIntroducedMap();

        return fullString;
    }

    public String diff(Taxon otherTaxon) {
        if (otherTaxon == null) return null;
        StringBuffer strBuf = new StringBuffer(1024);

        if (!Utility.equal(getTaxonName(), otherTaxon.getTaxonName())) strBuf.append(" taxonName:" + getTaxonName() + "/" + otherTaxon.getTaxonName());
        if (!Utility.equal(getRank(), otherTaxon.getRank())) strBuf.append(" taxarank:" + getRank() + "/" + otherTaxon.getRank());
        if (!Utility.equal(getKingdomName(), otherTaxon.getKingdomName())) strBuf.append(" kingdom:" + getKingdomName() + "/" + otherTaxon.getKingdomName());
        if (!Utility.equal(getPhylumName(), otherTaxon.getPhylumName())) strBuf.append(" phylumName:" + getPhylumName() + "/" + otherTaxon.getPhylumName());
        if (!Utility.equal(getOrderName(), otherTaxon.getOrderName())) strBuf.append(" order:" + getOrderName() + "/" + otherTaxon.getOrderName());
        if (!Utility.equal(getClassName(), otherTaxon.getClassName())) strBuf.append(" class:" + getClassName() + "/" + otherTaxon.getClassName());
        if (!Utility.equal(getFamily(), otherTaxon.getFamily())) strBuf.append(" family:" + getFamily() + "/" + otherTaxon.getFamily());
        if (!Utility.equal(getSubfamily(), otherTaxon.getSubfamily())) strBuf.append(" subfamaly:" + getSubfamily() + "/" + otherTaxon.getSubfamily());
        if (!Utility.equal(getTribe(), otherTaxon.getTribe())) strBuf.append(" tribe:" + getTribe() + "/" + otherTaxon.getTribe());
        if (!Utility.equal(getGenus(), otherTaxon.getGenus())) strBuf.append(" genus:" + getGenus() + "/" + otherTaxon.getGenus());
        if (!Utility.equal(getSubgenus(), otherTaxon.getSubgenus())) strBuf.append(" subgenus:" + getSubgenus() + "/" + otherTaxon.getSubgenus());
        if (!Utility.equal(getSpecies(), otherTaxon.getSpecies())) strBuf.append(" species:" + getSpecies() + "/" + otherTaxon.getSpecies());
        if (!Utility.equal(getSubspecies(), otherTaxon.getSubspecies())) strBuf.append(" subspecies:" + getSubspecies() + "/" + otherTaxon.getSubspecies());
        if (!Utility.equal(getStatus(), otherTaxon.getStatus())) strBuf.append(" status:" + getStatus() + "/" + otherTaxon.getStatus());
        if (!Utility.equal(getGroupId(), otherTaxon.getGroupId())) strBuf.append(" groupIdd:" + getGroupId() + "/" + otherTaxon.getGroupId());
        if (!Utility.equal(getSource(), otherTaxon.getSource())) strBuf.append(" source:" + getSource() + "/" + otherTaxon.getSource());
        //if (!Utility.equal(getLineNum(), otherTaxon.getLineNum())) strBuf.append(" lineNum:" + getLineNum() + "/" + otherTaxon.getLineNum());
        //if (!Utility.equal(getInsertMethod(), otherTaxon.getInsertMethod())) strBuf.append(" insertMethod:" + getInsertMethod() + "/" + otherTaxon.getInsertMethod());
        //if (!Utility.equal(getCreated(), otherTaxon.getCreated())) strBuf.append(" created:" + getCreated() + "/" + otherTaxon.getCreated());
        if (!Utility.equal(getIsFossil(), otherTaxon.getIsFossil())) strBuf.append(" isFossil:" + getIsFossil() + "/" + otherTaxon.getIsFossil());
        if (!Utility.equal(getIsType(), otherTaxon.getIsType())) strBuf.append(" isType:" + getIsType() + "/" + otherTaxon.getIsType());
        if (!Utility.equal(getIsAntCat(), otherTaxon.getIsAntCat())) strBuf.append(" isAntcat:" + getIsAntCat() + "/" + otherTaxon.getIsAntCat());
        if (!Utility.equal(getAntcatId(), otherTaxon.getAntcatId())) strBuf.append(" antcatId:" + getAntcatId() + "/" + otherTaxon.getAntcatId());
        if (!Utility.equal(getIsPending(), otherTaxon.getIsPending())) strBuf.append(" pending:" + getIsPending() + "/" + otherTaxon.getIsPending());
        if (!Utility.equal(getAuthorDate(), otherTaxon.getAuthorDate())) strBuf.append(" authorDate:" + getAuthorDate() + "/" + otherTaxon.getAuthorDate());
        if (!Utility.equal(getAuthorDateHtml(), otherTaxon.getAuthorDateHtml())) strBuf.append(" authorDateHtml:" + getAuthorDateHtml() + "/" + otherTaxon.getAuthorDateHtml());
        if (!Utility.equal(getAuthors(), otherTaxon.getAuthors())) strBuf.append(" authors:" + getAuthors() + "/" + otherTaxon.getAuthors());
        if (!Utility.equal(getYear(), otherTaxon.getYear())) strBuf.append(" year:" + getYear() + "/" + otherTaxon.getYear());
        if (!Utility.equal(getIsAvailable(), otherTaxon.getIsAvailable())) strBuf.append(" isAvailable:" + getIsAvailable() + "/" + otherTaxon.getIsAvailable());
        if (!Utility.equal(getCurrentValidName(), otherTaxon.getCurrentValidName())) strBuf.append(" currentValidName:" + getCurrentValidName() + "/" + otherTaxon.getCurrentValidName());
        if (!Utility.equal(getCurrentValidRank(), otherTaxon.getCurrentValidRank())) strBuf.append(" currentValidRank:" + getCurrentValidRank() + "/" + otherTaxon.getCurrentValidRank());
        if (!Utility.equal(getCurrentValidParent(), otherTaxon.getCurrentValidParent())) strBuf.append(" currentValidParent:" + getCurrentValidParent() + "/" + otherTaxon.getCurrentValidParent());
        if (!Utility.equal(getIsOriginalCombination(), otherTaxon.getIsOriginalCombination())) strBuf.append(" originalCombination:" + getIsOriginalCombination() + "/" + otherTaxon.getIsOriginalCombination());
        if (!Utility.equal(getWasOriginalCombination(), otherTaxon.getWasOriginalCombination())) strBuf.append(" originalCombination:" + getWasOriginalCombination() + "/" + otherTaxon.getWasOriginalCombination());
        if (!Utility.equal(getParentTaxonName(), otherTaxon.getParentTaxonName())) strBuf.append(" parentTaxonName:" + getParentTaxonName() + "/" + otherTaxon.getParentTaxonName());
        if (!Utility.equal(getImageCount(), otherTaxon.getImageCount())) strBuf.append(" imageCount:" + getImageCount() + "/" + otherTaxon.getImageCount());
        if (!Utility.equal(getHolId(), otherTaxon.getHolId())) strBuf.append(" holId:" + getHolId() + "/" + otherTaxon.getHolId());
        if (!Utility.equal(getChartColor(), otherTaxon.getChartColor())) strBuf.append(" chartColor:" + getChartColor() + "/" + otherTaxon.getChartColor());

        if (!Utility.equal(getDefaultSpecimen(Caste.MALE), otherTaxon.getDefaultSpecimen(Caste.MALE))) strBuf.append(" defaultMale:" + getDefaultSpecimen(Caste.MALE) + "/" + otherTaxon.getDefaultSpecimen(Caste.MALE));
        if (!Utility.equal(getDefaultSpecimen(Caste.WORKER), otherTaxon.getDefaultSpecimen(Caste.WORKER))) strBuf.append(" defaultWorker:" + getDefaultSpecimen(Caste.WORKER) + "/" + otherTaxon.getDefaultSpecimen(Caste.WORKER));
        if (!Utility.equal(getDefaultSpecimen(Caste.QUEEN), otherTaxon.getDefaultSpecimen(Caste.QUEEN))) strBuf.append(" defaultQueen:" + getDefaultSpecimen(Caste.QUEEN) + "/" + otherTaxon.getDefaultSpecimen(Caste.QUEEN));
        if (!Utility.equal(getBioregionMap(), otherTaxon.getBioregionMap())) strBuf.append(" bioregionMap:" + getBioregionMap() + "/" + otherTaxon.getBioregionMap());
        if (!Utility.equal(getIntroducedMap(), otherTaxon.getIntroducedMap())) strBuf.append(" introducedMap:" + getIntroducedMap() + "/" + otherTaxon.getIntroducedMap());

        String retVal = strBuf.toString();
        if (!"".equals(retVal)) return retVal;
        return null;
    }

    // This accessor/mutator is used by GenericSearchResults and specimenReport.jsp
    public String getUploadDate() {
        return uploadDate;
    }
    public void setUploadDate(String uploadDate) {
        this.uploadDate = uploadDate;
    }
    
    public String getTest() {
        return test;
    }
    public void setTest(String test) {
        this.test = test;
    }

    public String getNextRank() {
        return Rank.getNextRank(getRank());
    }
 
    public boolean getIsFossil() {
      return fossil;
    }
    public void setIsFossil(boolean fossil) {
      this.fossil = fossil;
    } 
    
    private static final int MAX_SAFE_CHILDREN_COUNT = 300;
        
    public static int getMaxSafeChildrenCount() {
      return MAX_SAFE_CHILDREN_COUNT;
    }
    
    public boolean useSafeMode() {
        if (
            getChildrenCount() > MAX_SAFE_CHILDREN_COUNT
            && "species".equals(getRank())
            ) {
            s_log.info("Using safe mode for rank:" + getRank() + " taxon:" + getTaxonName());
            return true;
        }
        return false;
    }
    
    public int getChildrenCount() {
        if (children != null) {
            return children.size();
        } else {
            return -1;
        }
    }

    public void setChildrenCount(int childrenCount) {
        this.childrenCount = childrenCount;
    }
    

    public void setDetails(Connection connection, boolean withImages) throws SQLException {
        String taxonName = AntFormatter.escapeQuotes(getTaxonName());
     	String query = "select antcat_id, type, type, fossil, author_date, status" 
     	+ " from taxon where taxon_name = '" + taxonName + "'";

        Statement stmt = null;
        ResultSet rset = null;
		try {		
			stmt = DBUtil.getStatement(connection, "setDetails");            		
			rset = stmt.executeQuery(query);

			//if (taxonName.contains("insularis")) A.log("setDetails() query:" + query);
			while (rset.next()) {
                setAntcatId(rset.getInt("antcat_id"));

				if (rset.getInt("type") == 1) {
				  setIsType(true);
				}                    
				if (rset.getInt("fossil") == 1) {
				  setIsFossil(true);
				}  
						
				setAuthorDate(rset.getString("author_date"));
				setStatus(rset.getString("status"));
			}
            
            
            //A.log("setDetails() taxonName:" + taxonName + " class:" + this.getClass());
            if (withImages && (Rank.SUBFAMILY.equals(getRank()) || isSpeciesOrSubspecies())) {
              ImagePickDb imagePickDb = new ImagePickDb(connection);
              setDefaultSpecimen(Caste.MALE, imagePickDb.getDefaultSpecimen(Caste.MALE, this));
              setDefaultSpecimen(Caste.WORKER, imagePickDb.getDefaultSpecimen(Caste.WORKER, this));
              setDefaultSpecimen(Caste.QUEEN, imagePickDb.getDefaultSpecimen(Caste.QUEEN, this));
            }   
        } catch (Exception e) {
          s_log.warn("setDetails() e:" + e + AntwebUtil.getAntwebStackTrace(e));
          throw e;        
        } finally {
            DBUtil.close(stmt, rset, this, "setDetails()");
        }
     }			
         
    public int getImageCount() {
        // To be deprecated?  Calculates all images below, regardless of project, perhaps not useful.
        //if (getHasImagesCount() != 0) return getHasImagesCount();
    
        int theCount = 0;
        if (images != null) {
          if (!images.isEmpty()) {
            theCount = images.size();
          }
        } else {
          if (this.imageCount == 0) {  
            theCount = getHasImagesCount();
          } else {
            return this.imageCount;
          }
        }
        //A.log("getImageCount() taxonName:" + getTaxonName() + " imageCount:" + theCount + " hasImageCount:" + getHasImagesCount());
        return theCount;
    }

    public void setImageCount(int imageCount) {
      this.imageCount = imageCount;
    }
    
    public boolean isImaged() { 
      return getHasImages(); 
    }

     
    public boolean getHasImages() {
        boolean hasEm = false;

        if (hasImages || images != null && !images.isEmpty()) {
            hasEm = true;
        }

        return hasEm;
    }

/*
Used to be used by the Taxon hiearchy in setChildren(). Now handled by taxonSets.
*/
    public void setHasImages(boolean hasImages) {
        this.hasImages = hasImages;
    }

    public void setHasImages(Connection connection) throws SQLException{
      setHasImages(connection, null);
    }
    public void setHasImages(Connection connection, Overview overview) throws SQLException {
    
        //if (AntwebProps.isDevMode()) AntwebUtil.logStackTrace();    
        String theQuery = null;
        boolean hasOne = false;
        int imageCount = 0;

        Statement stmt = null;
        ResultSet rset = null;
        try {
            if (overview != null) {
              theQuery = overview.getImageCountQuery(getTaxonName());
            } else {
              s_log.error("setHasImages() no overview for:" + getTaxonName());  // overview.getClass() threw here
              return;        
            }

            stmt = DBUtil.getStatement(connection, "setHasImages()");  
            rset = stmt.executeQuery(theQuery);

            while (rset.next()) {
                imageCount += rset.getInt(1);
            }

            if (imageCount > 0) {
                hasOne = true;
                setHasImagesCount(imageCount);
            }

            //A.log("setHasImages() imageCount:" + imageCount + " overview:" + overview + " query:" + theQuery);  //  && (theQuery.contains("acanthobius"))

        } catch (SQLException e) {
            s_log.error("setHasImages(" + overview + ") e:" + e + " query:" + theQuery);
            throw e;
        } finally {
            DBUtil.close(stmt, rset, this, "setHasImages()");
        }
        //A.log("setHasImages(" + overview + ") imageCount:" + imageCount + " query:" + theQuery);
    
        this.hasImages = hasOne;
    }   

    public int getHasImagesCount() {
      return hasImagesCount;
    }

    //  This is the count discovered during the setHasImages() method of the taxon subclass, or GenericSearchResults.java.  
    public void setHasImagesCount(int hasImagesCount) {
      this.hasImagesCount = hasImagesCount;
    }

    public Hashtable<String, SpecimenImage> getImages() {
        return images;
    }
    
    public void setImages(Hashtable<String, SpecimenImage> images) {
        // Not called very much. Common practice in Specimen and Species, and Taxon to directly set with this.images =

		if (false) {
			s_log.debug("setImages images:" + images);
			AntwebUtil.logStackTrace();
		}
    
        this.images = images;
    }

    public void setAllImages() {
        // Just like setImages(project) but gets all images instead of a single set
    }

    // theSort is a comma delimited string of image labels.  If you see something like
    // h|h1, that means if h is there show it, if not check if h1 is there
    // If you see something like * that means "everything else"
    public ArrayList<SpecimenImage> getImagesSorted(String theSort, boolean padding) {
        ArrayList<SpecimenImage> thisList = new ArrayList<>();
        Hashtable<String, SpecimenImage> theImages = getImages();
        ArrayList<String> notProcessed = new ArrayList<>(theImages.keySet());
        SpecimenImage blankImage = new SpecimenImage();
        //blankImage.setLowres("none");
        //blankImage.setMedres("none");
        //blankImage.setHighres("none");
        String[] components = theSort.split(",");
        String thisComponent = "";
        int loop;

        boolean addRest = false;
        int addHere = 0;
        for (loop = 0; loop < components.length; loop++)  {
            thisComponent = components[loop];
            String [] ors;
            if (thisComponent.equals("*")) {
                addRest = true;
                addHere = loop;
            } else {
                if (thisComponent.indexOf('|') != -1) {
                    ors = thisComponent.split("\\|");
                } else {
                    ors = new String[1];
                    ors[0] = thisComponent;
                }
                boolean foundOne = false;
                String thisHeader;
                int count = 0;
                do {
                    thisHeader = ors[count];
                    if (theImages.containsKey(thisHeader)){
                        thisList.add(theImages.get(thisHeader));
                        notProcessed.remove(thisHeader);
                        foundOne = true;
                    } 
                    count++;
                } while (!foundOne && count < ors.length);

                // add padding if necessary
                if (padding && !foundOne) {
                    thisList.add(blankImage);
                }
            }
        }
        
        if (addRest) {
            ArrayList<SpecimenImage> theRest = new ArrayList<>();
            for (String nextStr : notProcessed) {
              theRest.add(theImages.get(nextStr));
            }
            thisList.addAll(addHere, theRest); 
        }
        
        //A.log("getImagesSorted() theList:" + thisList);
        return thisList;
    }

    public boolean hasImage(String shot) {
        boolean hasImage = false;
        //s_log.warn("hasImage() images:" + images + " shot:" + shot);        
        if (images != null && images.size() > 0) {
          if (images.containsKey(shot)) {
              return true;
          } 
          if (shot.equals("h") && images.containsKey("h1")) {
              return true;
          }
          if (shot.equals("p") && images.containsKey("p1")) {
              return true;
          }
          if (shot.equals("h") && images.containsKey("h2")) {
              return true;
          }
          if (shot.equals("p") && images.containsKey("p2")) {
              return true;
          }

          // Added Jun 4, 2021 to allow image here to display: https://www.antweb.org/specimenImages.do?name=usnm609585
          if (shot.equals("d") && images.containsKey("d1")) {
              return true;
          }
          if (shot.equals("d") && images.containsKey("d2")) {
              return true;
          }

        }
        return hasImage;
    }

    public void setSimilarCount(int similarCount) {
        this.similarCount = similarCount;
    }

    public int getSimilarCount() {
        return similarCount;
    }

    public void setSimilarComparisonString(String theString) {
        this.similarComparisonString = theString;
    }

    public String getSimilarComparisonString() {
        return similarComparisonString;
    }

    public boolean getChildrenHaveImages() {
      if (children != null) {
        for (Taxon child : getChildren()) {
          if (child.getHasImages()) return true;
        }
      }
      return false;
    }
    
    // This would only work in cases where the children images have been loaded...
    public boolean getChildrenHaveImages(String shot) {
      if (children != null) {
        for (Taxon child : getChildren()) {
          if (child.hasImage(shot)) return true;
        }
      }
      return false;
    }

    /**
     * The children that are imaged: with at least one image of the ant, any image that is not a label (head,
     * profile, dorsal, ventral, field, any other view: ImageCounts), a red-flagged specimen left out (2026-11-09).
     * The header of images.do ("N ... imaged (out of M ...)") and browse.do's "(M imaged)" (Brian Fisher, 23 Dec
     * 2026: they counted head, profile and dorsal only, getUniqueChildImagesCount("p", "h", "d")).
     */
    public int getImagedChildrenCount() {
        if (getChildren() == null) return 0;
        int n = 0;
        for (Taxon child : new ArrayList<>(getChildren())) {   // a copy: the list may change under a reader
            if (isImagedChild(child)) ++n;
        }
        return n;
    }

    /** Whether a listed child counts as imaged: an image of the ant, and no red flag on a specimen. */
    public static boolean isImagedChild(Taxon child) {
        if (child == null || (child instanceof Specimen && ((Specimen) child).isRedFlagged())) return false;
        // (or, as before, a head, profile or dorsal image under any of the keys hasImage knows: never fewer than before)
        return (child.getImages() != null && ImageCounts.of(child.getImages())[0] > 0)
            || child.hasImage("p") || child.hasImage("h") || child.hasImage("d");
    }

    public int getUniqueChildImagesCount(String shot, String shot2, String shot3) {
        int theCount = 0;

        if (getChildren() != null) {

            // To avoid ConcurrentModificationException
            ArrayList<Taxon> children = getChildren();
            int childrenCount = children.size();
            Taxon[] childrenArray = new Taxon[childrenCount];
            children.toArray(childrenArray);

            for (Taxon taxon : childrenArray) {   // was getChildren()
                // 2026-11-17: a red-flagged specimen's photos are not counted (2026-11-09 rule); the header said
                // "(28 imaged)" where the genus page's indet line, counted in SQL, said 22 (Myrmica (indet)).
                if (taxon instanceof Specimen && ((Specimen) taxon).isRedFlagged()) continue;
                boolean hasImage = taxon.hasImage(shot);
                if (!hasImage) hasImage = taxon.hasImage(shot2);
                if (!hasImage) hasImage = taxon.hasImage(shot3);
                if (hasImage) {
                    theCount += 1;
                }
                if (taxonDebug()) s_log.debug("getUniqueChildImagesCount() for name:" + getTaxonName() + " shot:" + shot + " shot2:" + shot2 + " shot3:" + shot3 + " hasImage:" + hasImage + " theCount:" + theCount);
            }
        }
        return theCount;
    }

    // What?  Should be abstract if anything?
    public String getCode() {
        return code;
    }
    public void setCode(String code) {
        this.code = code;
    }

    protected String getThisWhereClause() {
      // This method is overridden by subclasses, and used by setImages(), maybe setChildren, etc...
      //if (AntwebProps.isDevMode()) AntwebUtil.logStackTrace();
      return "";
    }

/*
	setImages(overview, caste)
	  getChosenImageCode(overview, caste)
		getUnipickedDefault()
		  getUnpickedFromSpeciesSet()
			selectCodeByCaste()
		
	This genus (formicinaecataglyphis) does have a Brachypterous (in formicinaecataglyphis aenescens):
	http://localhost/antweb/images.do?subfamily=formicinae&genus=cataglyphis&rank=genus&project=allantwebants		
	
	
    Image Picking... documentation from Brian.
	Basically, for a genus or species that has workers, the same worker images should show up for caste=worker and caste=default.  
	  [stop here and ask questions if this does not seem clear]

	For the following, "default images"  are the images that are chosen to represent the species and "Default view" is equal to  "&caste=default"

	For testing, I think the first genus in the following provides a good example: 
	Worker: https://www.antweb.org/taxonomicPage.do?rank=genus&countryName=Madagascar&images=true&caste=worker
	Default: https://www.antweb.org/taxonomicPage.do?rank=genus&countryName=Madagascar&images=true&caste=default

	When viewing "caste=worker"
	This could be improved if we the default image is present if available.  So how about the following:

	Species:  Must be worker: Use default image when available, if not, use the first specimen that is worker

	Genus: Must be worker: choose from the first species (alphabetically) in genus for the given geolocal/region. 
	  Use default if available; if no default, select worker image from the first species with worker. 

	When viewing "caste=default"

	Species: same as Worker above but if no worker present for species, then first choose queen and if no queen, then male.

	[Thus in the example, above, a male would not be chosen to represent the genus, 
	  the same worker image should be found both caste=default and caste=worker

	Genus:
	Same as worker above but if no worker then choose queen and if no queen then male.  
	Choose worker: look alphabetically through species, choose default worker for species when available; 
	  if no worker, choose queen, if no queen choose male.    
    */

    private String selectCodeByCaste(ResultSet rset, String caste) 
      throws SQLException {
        ArrayList<String[]> rows = new ArrayList<>();
        while (rset.next()) rows.add(new String[] {rset.getString("code"), rset.getString("caste"), rset.getString("subcaste")});
        return selectCodeByCaste(rows, caste);
    }

    /** The choice of selectCodeByCaste over rows of code, caste, subcaste in query order (UnpickedBatchTest). */
    public static String selectCodeByCaste(java.util.List<String[]> rows, String caste) {
      
        /* Looking for a code with the given caste. Caste will be null, default, male, worker or queen.		
		 If looking for a worker. 
		   loop through to find the caste. If none found, take first queen. Otherwise take unassigned. Otherwise male.
		 If looking for a queen. 
		   loop through to find the caste. If none found, take first worker. Else null.
		 If looking for a male. 
		   loop through to find the caste. Else null.
		 */
      
        String selectedCode = null;
        String firstMale = null;
        String firstWorker = null;
        String firstQueen = null;
        String firstUndesignated = null;
        for (String[] row : rows) {
        
            String code = row[0];
            String rsetCaste = row[1];
            boolean isMale = "male".equals(rsetCaste);
            boolean isWorker = "worker".equals(rsetCaste);
            boolean isQueen = "queen".equals(rsetCaste);
 
            // Set in case we don't find what we are looking for...
            if (firstMale == null && isMale) firstMale = code;
            if (firstWorker == null && isWorker) firstWorker = code;
            if (firstQueen == null && isQueen) firstQueen = code;
            if (!isMale && !isWorker && !isQueen) firstUndesignated = code;

            // If you have found what you are looking for...
            if ("male".equals(caste) && isMale) return code;
            if ("worker".equals(caste) && isWorker) return code;
            if ("queen".equals(caste) && isQueen) return code;

			//String taxonName = rset.getString("taxon_name");
			//if (taxonName.contains("nochetus")) A.log("selectCodeByCaste() code:" + code + " male:" + isMale  + " worker:" + isWorker + " queen:" + isQueen);
            
            if ((caste == null || Caste.DEFAULT.equals(caste)) && isWorker) return code;

			// When searching on a subcaste, they must be exact.
			String rsetSubcaste = row[2];
			//if (taxonDebug()) A.log("selectCodeByCaste() caste:" + caste + " rsetCaste:" + rsetCaste + " code:" + code);
			if ("alateDealateQueen".equals(caste) && "alate/dealate".equals(rsetSubcaste)) return code;
			if ("ergatoidQueen".equals(caste) && "ergatoid".equals(rsetSubcaste) && "queen".equals(rsetCaste)) return code;
			if ("brachypterous".equals(caste) && "brachypterous".equals(rsetSubcaste)) return code;
			if ("majorSoldier".equals(caste) && "major/soldier".equals(rsetSubcaste)) return code;
			if ("normal".equals(caste) && "normal".equals(rsetSubcaste)) return code;
			if ("ergatoidMale".equals(caste) && "ergatoid".equals(rsetSubcaste) && "male".equals(rsetCaste)) return code;
			if ("alateMale".equals(caste) && "alate".equals(rsetSubcaste)) return code;
			if ("intercaste".equals(caste) && "intercaste".equals(rsetSubcaste)) return code;
			if ("gynandromorph".equals(caste) && "gynandromorph".equals(rsetSubcaste)) return code;
//			if ("brachypterous".equals(caste) && "brachypterous".equals(rsetSubcaste)) return code;
			if ("larvaPupa".equals(caste) && "larva/pupa".equals(rsetSubcaste)) return code;
        }

        // Return what we will settle for...
        if (caste == null || Caste.DEFAULT.equals(caste)) {
          if (firstWorker != null) return firstWorker;
          if (firstUndesignated != null) return firstUndesignated;
          if (firstQueen != null) return firstQueen;
          if (firstMale != null) return firstMale;
          return firstUndesignated; 
        }
        return null;        
    }

    /**
     * The specimen AntWeb suggests where no curator picked one (Brian Fisher, 2026-12-14; Suggestion): selectCodeByCaste
     * chooses the species (a row's fourth value, when there is one) and the caste as before; within that species, the
     * rows of that caste (and subcaste, for a subcaste) are ranked by Suggestion and the best is taken. keys null: the
     * old choice.
     */
    public static String suggestFromRows(java.util.List<String[]> rows, String caste, java.util.Map<String, Suggestion.Key> keys) {
        String first = selectCodeByCaste(rows, caste);
        if (first == null || keys == null) return first;
        String[] chosen = null;
        for (String[] row : rows) if (first.equals(row[0])) { chosen = row; break; }
        String name = chosen.length > 3 ? chosen[3] : null;
        String kind = casteKind(chosen[1]);
        boolean bySubcaste = caste != null && !Caste.DEFAULT.equals(caste) && !"worker".equals(caste) && !"queen".equals(caste) && !"male".equals(caste);
        java.util.List<String[]> same = new ArrayList<>();
        for (String[] row : rows) {
            if (name != null && !(row.length > 3 && name.equals(row[3]))) continue;
            if (!kind.equals(casteKind(row[1]))) continue;
            if (bySubcaste && !java.util.Objects.equals(chosen[2], row[2])) continue;
            same.add(row);
        }
        // A minor worker by default; a major only when the caste selector asks for majors, or when no minor worker is
        // imaged (Brian Fisher, 2026-12-15: in dimorphic genera the best-ranked worker was often a major).
        if ("worker".equals(kind) && !bySubcaste) {
            java.util.List<String[]> minors = new ArrayList<>();
            for (String[] row : same) if (!"major/soldier".equals(row[2])) minors.add(row);
            if (!minors.isEmpty()) same = minors;
        }
        return Suggestion.reorder(same, keys).get(0)[0];
    }

    private static String casteKind(String caste) {
        return "worker".equals(caste) || "queen".equals(caste) || "male".equals(caste) ? caste : "undesignated";
    }

    /** suggestFromRows, with the keys of the rows of the chosen species read here; on a failure, the old choice. */
    private static String suggestFromRows(Connection connection, java.util.List<String[]> rows, String caste) {
        String first = selectCodeByCaste(rows, caste);
        if (first == null) return null;
        String name = null;
        for (String[] row : rows) if (first.equals(row[0])) { name = row.length > 3 ? row[3] : null; break; }
        java.util.Set<String> codes = new java.util.LinkedHashSet<>();
        for (String[] row : rows) if (name == null || (row.length > 3 && name.equals(row[3]))) codes.add(row[0]);
        try {
            return suggestFromRows(rows, caste, Suggestion.keys(connection, codes));
        } catch (SQLException e) {
            s_log.warn("suggestFromRows() e:" + e);
            return first;
        }
    }

    // if Genus, see if we can get the pick from a species in our geolocale.
    /* Large genera (2026-10-29, Brian Fisher: Crematogaster and Pheidole had no image on the Afrotropical genus
       images page). The names of a genus in a place were put in one "in (...)" list; a list over 10,000 characters
       was dropped (no image at all) and only the first 50 names were checked for a picked default. The names are
       now checked in groups of NAMES_PER_QUERY, in their order, up to MAX_NAMES names (the cap keeps homonym pages,
       which can return 22,000 names, from running hundreds of queries). */
    public static final int NAMES_PER_QUERY = 250;
    public static final int MAX_NAMES = 5000;

    /** The names as SQL sets of at most NAMES_PER_QUERY names each, in order, at most MAX_NAMES names in all. */
    public static ArrayList<String> setStrChunks(java.util.List<String> names) {
      ArrayList<String> chunks = new ArrayList<>();
      if (names == null) return chunks;
      int last = Math.min(names.size(), MAX_NAMES);
      for (int from = 0; from < last; from += NAMES_PER_QUERY) {
        String setStr = SqlUtil.getSetStr(new ArrayList<>(names.subList(from, Math.min(from + NAMES_PER_QUERY, last))));
        if (setStr != null) chunks.add(setStr);
      }
      return chunks;
    }

    private String getDefaultFromSpeciesSet(Connection connection, String caste, ArrayList<String> speciesNameSet) throws SQLException {
      int last = Math.min(speciesNameSet.size(), MAX_NAMES);
      for (int from = 0; from < last; from += NAMES_PER_QUERY) {
        java.util.List<String> names = speciesNameSet.subList(from, Math.min(from + NAMES_PER_QUERY, last));
        String query = "select taxon_name, value from taxon_prop where taxon_name in " + SqlUtil.getSetStr(new ArrayList<>(names))
          + " and " + Caste.getPropsClause(caste);
        java.util.HashMap<String, String> picks = new java.util.HashMap<>();
        Statement stmt = null;
        ResultSet rset = null;
        try {
          stmt = DBUtil.getStatement(connection, "getDefaultFromSpeciesSet()");
          rset = stmt.executeQuery(query);
          while (rset.next()) picks.putIfAbsent(rset.getString("taxon_name"), rset.getString("value"));
        } finally {
          DBUtil.close(stmt, rset, this, "getDefaultFromSpeciesSet()");
        }
        for (String speciesName : names) {   // first picked name in list order, as before
          String pick = picks.get(speciesName);
          if (pick != null) {
            if (taxonDebug()) s_log.debug("getDefaultFromSpeciesSet() caste:" + caste + " pick:" + pick + " taxonName:" + getTaxonName());
            return pick;
          }
        }
      }
      return null;
    }

    // ??? *** Shouldn't we pass in the view here. To default to H...?

    private String getUnpickedFromSpeciesSet(Connection connection, String caste, ArrayList<String> speciesNameSet) {
      String shotClause = " and shot_type = 'h'";
      return getUnpickedFromSpeciesSet(connection, caste, speciesNameSet, shotClause);
    }
    private String getUnpickedFromSpeciesSetFlex(Connection connection, String caste, ArrayList<String> speciesNameSet) {
      String shotClause = " and (shot_type = 'h' or shot_type = 'p' or shot_type = 'd' or shot_type = 'v')";
      return getUnpickedFromSpeciesSet(connection, caste, speciesNameSet, shotClause);
    }
    private String getUnpickedFromSpeciesSet(Connection connection, String caste, ArrayList<String> speciesNameSet, String shotClause) {
      for (String speciesSetStr : setStrChunks(speciesNameSet)) {
        String code = getUnpickedFromSpeciesSet(connection, caste, speciesSetStr, shotClause);
        if (code != null) return code;
      }
      return null;
    }

    private String getUnpickedFromSpeciesSet(Connection connection, String caste, String speciesSetStr, String shotClause) {

        // For homonyms, speiesSetStr can be very long (765892 characters).
        //A.log("getUnpickedFromSpeciesSet() speciesSetString.length: " + speciesSetStr.length()); // + " stackTrace:" + AntwebUtil.getStackTrace());
        /*
        at org.calacademy.antweb.Taxon.getUnpickedFromSpeciesSet(Taxon.java:1635)
	    at org.calacademy.antweb.Taxon.getUnpickedFromSpeciesSetFlex(Taxon.java:1631)
	    at org.calacademy.antweb.Taxon.getUnpickedDefault(Taxon.java:1785)
	    at org.calacademy.antweb.Taxon.setImages(Taxon.java:1890)
	    at org.calacademy.antweb.BrowseAction.execute(BrowseAction.java:360)
         */
      String forceIndex = " FORCE INDEX (specimen_taxon_name)";
	  String query = "select code, taxon_name, caste, subcaste "
		  + " from specimen " +  forceIndex + ", image "
		  + " where specimen.code = image.image_of_id "
		  + shotClause
		  + " and shot_number = 1 "
		  + " and specimen.taxon_name in " + speciesSetStr
          + " and " + Caste.getSpecimenClause(caste)		  
		  + " order by specimen.species, code"
		  ;
      Statement stmt = null;
      ResultSet rset = null;    
      try {
        if (taxonDebug()) s_log.debug("getUnpickedFromSpeciesSet() query:" + query);

		stmt = DBUtil.getStatement(connection, "getUnpickedFromSpeciesSet()");
		rset = stmt.executeQuery(query);

		// now if we got a specimen, get its image information: the suggestion within the species the old rule chose
		ArrayList<String[]> rows = new ArrayList<>();
		while (rset.next()) rows.add(new String[] {rset.getString("code"), rset.getString("caste"), rset.getString("subcaste"), rset.getString("taxon_name")});
		String code = suggestFromRows(connection, rows, caste);
		if (taxonDebug()) s_log.debug("getUnpickedFromSpeciesSet() caste:" + caste + " code:" + code + " taxonName:" + getTaxonName()); // + " speciesSetStr:" + speciesSetStr);
        return code;

      } catch (Exception e) {
        s_log.error("getUnpickedFromSpeciesSet() e:" + e);
      } finally {
        DBUtil.close(stmt, rset, this, "getUnpickedFromSpeciesSet()");
      }    
      return null;
    }
    
    /*
     images.do speed (Brian Fisher, 2026-12-10). For a list of species or subspecies (Genus.setChildren with images)
     the specimen of each name without a picked default was chosen by getUnpickedDefault with two or three queries per
     name: the name if it is in the place (getSpeciesNameSet), its head shots, then any shot. unpickedDefaults reads
     the same rows for all the names at once; chooseUnpicked makes the same choice per name. While UNPICKED holds the
     map, setImages of a species or subspecies takes its choice from it (a name in the map with null: none).
     */
    public static final ThreadLocal<java.util.Map<String, String>> UNPICKED = new ThreadLocal<>();

    /** Per name: the head-shot rows' choice, else the any-shot rows' choice; null for a name not in the place. */
    public static java.util.Map<String, String> chooseUnpicked(java.util.List<String> names, java.util.Set<String> eligible,
            java.util.Map<String, java.util.List<String[]>> headRows, java.util.Map<String, java.util.List<String[]>> anyShotRows, String caste) {
        if (caste == null) caste = Caste.DEFAULT;
        java.util.Map<String, String> chosen = new HashMap<>();
        for (String name : names) {
            String code = null;
            if (eligible.contains(name)) {
                code = selectCodeByCaste(headRows.getOrDefault(name, new ArrayList<>()), caste);
                if (code == null) code = selectCodeByCaste(anyShotRows.getOrDefault(name, new ArrayList<>()), caste);
            }
            chosen.put(name, code);
        }
        return chosen;
    }

    /** The specimen getUnpickedDefault would choose for each species or subspecies name, read in a few queries. */
    public static java.util.Map<String, String> unpickedDefaults(Connection connection, Overview overview, String caste, java.util.List<String> names)
            throws SQLException {
        if (caste == null) caste = Caste.DEFAULT;
        java.util.Set<String> eligible = new HashSet<>();
        java.util.Map<String, java.util.List<String[]>> head = new HashMap<>();
        java.util.Map<String, java.util.List<String[]>> anyShot = new HashMap<>();
        // regions and subregions too (2026-12-21), as getUnpickedDefault
        {
            String overviewClause = overview != null ? overview.getFetchChildrenClause() : " where 1 = 1 ";
            for (String setStr : setStrChunks(new ArrayList<>(names))) {
                // as getSpeciesNameSet for one species or subspecies
                try (Statement stmt = connection.createStatement();
                     ResultSet rset = stmt.executeQuery("select taxon.taxon_name taxon_name from taxon" + overviewClause
                         + " and taxon.taxon_name in " + setStr
                         + " and taxarank in ('species', 'subspecies') and status in ('valid', 'morphotaxon', 'indetermined')")) {
                    while (rset.next()) eligible.add(rset.getString("taxon_name"));
                }
            }
            java.util.List<String> inPlace = new ArrayList<>();
            for (String name : names) if (eligible.contains(name)) inPlace.add(name);
            readRows(connection, caste, inPlace, " and shot_type = 'h'", head);
            java.util.List<String> noHead = new ArrayList<>();
            for (String name : inPlace) if (selectCodeByCaste(head.getOrDefault(name, new ArrayList<>()), caste) == null) noHead.add(name);
            readRows(connection, caste, noHead, " and (shot_type = 'h' or shot_type = 'p' or shot_type = 'd' or shot_type = 'v')", anyShot);
        }
        java.util.Map<String, String> chosen = chooseUnpicked(names, eligible, head, anyShot, caste);
        // the suggestion within each name's rows (Brian Fisher, 2026-12-14): the keys of all of them in a few reads
        java.util.Map<String, java.util.List<String[]>> used = new HashMap<>();
        java.util.Set<String> codes = new java.util.LinkedHashSet<>();
        for (java.util.Map.Entry<String, String> e : chosen.entrySet()) {
            if (e.getValue() == null) continue;
            java.util.List<String[]> rows = head.getOrDefault(e.getKey(), new ArrayList<>());
            if (selectCodeByCaste(rows, caste) == null) rows = anyShot.getOrDefault(e.getKey(), new ArrayList<>());
            used.put(e.getKey(), rows);
            for (String[] row : rows) codes.add(row[0]);
        }
        if (codes.isEmpty()) return chosen;
        try {
            java.util.Map<String, Suggestion.Key> keys = Suggestion.keys(connection, codes);
            for (java.util.Map.Entry<String, java.util.List<String[]>> e : used.entrySet())
                chosen.put(e.getKey(), suggestFromRows(e.getValue(), caste, keys));
        } catch (SQLException e) {
            s_log.warn("unpickedDefaults() suggestion e:" + e);
        }
        return chosen;
    }

    /** The rows of getUnpickedFromSpeciesSet for each name, in its order (code within a name). */
    private static void readRows(Connection connection, String caste, java.util.List<String> names, String shotClause,
            java.util.Map<String, java.util.List<String[]>> rows) throws SQLException {
        for (String setStr : setStrChunks(names)) {
            String query = "select code, taxon_name, caste, subcaste "
                + " from specimen FORCE INDEX (specimen_taxon_name), image "
                + " where specimen.code = image.image_of_id "
                + shotClause
                + " and shot_number = 1 "
                + " and specimen.taxon_name in " + setStr
                + " and " + Caste.getSpecimenClause(caste)
                + " order by specimen.taxon_name, specimen.species, code";
            try (Statement stmt = connection.createStatement(); ResultSet rset = stmt.executeQuery(query)) {
                while (rset.next()) {
                    rows.computeIfAbsent(rset.getString("taxon_name"), n -> new ArrayList<>())
                        .add(new String[] {rset.getString("code"), rset.getString("caste"), rset.getString("subcaste")});
                }
            }
        }
    }

    private ArrayList<String> getSpeciesNameSet(Connection connection, Overview overview, String statuses) {
      ArrayList<String> speciesNameSet = new ArrayList<>();
      Statement stmt = null;
      ResultSet rset = null;
      String query = null;
      try {
        // This works for genera.  Find a taxon with the genera, or subfamily, and use it.
        String overviewClause = " where 1 = 1 ";
        if (overview != null) overviewClause = overview.getFetchChildrenClause();
		query = "select taxon.taxon_name taxon_name from taxon"
		  + overviewClause
		  + getThisWhereClause()
		  //+ " and taxon.image_count > 0"   // Removed this.  Yes?
		  + " and taxarank in ('species', 'subspecies')"
		  + " and status in (" + statuses + ")"
          //  Above line added back in. Seems to work. Then this won't show an image: /description.do?species=acuta&genus=aphaenogaster&rank=species
		  + " order by status desc, taxon_name"
		  // + " limit 100"  // Dropped. Myrmicinae still seems to perform (10 seconds).
		  ;

		  stmt = DBUtil.getStatement(connection, "getSpeciesNameSet()");
		  rset = stmt.executeQuery(query);

          //if (taxonDebug())
          //A.log("getSpeciesNameSet() this:" + this.getClass() + " query:" + query);

          /* Sometimes, for homonyms, can be very large (22K+ records returned). Could be sped up by breaking out
             of loop below in cases. Would have to handel null returns in calling methods.
             Good: https://localhost/description.do?genus=carebara&species=silvestrii&rank=species
             Bad: https://localhost/description.do?genus=carebara&species=silvestrii&rank=species&authorDate=(Wheeler,%201928)
           */

           int i = 0;
           while (rset.next()) {
               i = i + 1;
               String taxonName = rset.getString("taxon_name");
               speciesNameSet.add(taxonName);
           }


      } catch (SQLException e) {
        s_log.error("getSpeciesNameSet() e:" + e);
      } finally {
        DBUtil.close(stmt, rset, this, "getSpeciesNameSet()");
      }

      return speciesNameSet;
    }

    // Should show all the genera and use images from the species. 
    private String getUnpickedDefault(Connection connection, Overview overview, String caste) throws SQLException {
        if (caste == null) caste = Caste.DEFAULT;
        // A genus, subfamily or family is shown by a valid species; by a morphospecies only when no valid species has an
        // image, by a specimen not identified to species only when nothing else has (Brian Fisher, 2026-12-25: "a valid
        // species not an indet"; "(indet)" sorts first and was taken for Mystrium). So no taxon loses its picture.
        if (!Rank.SPECIES.equals(getRank()) && !Rank.SUBSPECIES.equals(getRank())) {
          for (String status : EXAMPLE_STATUSES) {
            String code = getUnpickedDefault(connection, overview, caste, "'" + status + "'");
            if (code != null) return code;
          }
          return null;
        }
        return getUnpickedDefault(connection, overview, caste, "'valid', 'morphotaxon', 'indetermined'");
    }

    /** The order in which a higher taxon's example specimen is looked for. */
    static final String[] EXAMPLE_STATUSES = { "valid", "morphotaxon", "indetermined" };

    private String getUnpickedDefault(Connection connection, Overview overview, String caste, String statuses) throws SQLException {
        String chosenImageCode = null;
        ArrayList<String> speciesNameSet = new ArrayList<>();

        // Every kind of place, regions and subregions too (reviews of 21 Dec 2026: their images pages said "0 Genera
        // imaged (out of 143)" and showed a picture only for species with a curator's pick). They were skipped here
        // when one query a name made the page slow enough to be asked for twice; the species of a list are now read
        // in a few queries (unpickedDefaults) and a genus's names in groups (setStrChunks).
        speciesNameSet = getSpeciesNameSet(connection, overview, statuses);

        // Subfamilies are different.
        if (Rank.SUBFAMILY.equals(getRank())) {
          //A.log("getUnpickedDefault() subfamily speciesNameSet:" + speciesNameSet);
          chosenImageCode = getDefaultFromSpeciesSet(connection, caste, speciesNameSet);
          if (chosenImageCode != null) {
  	 	    //A.log("getUnpickedDefault() subfamily caste:" + caste + " overview:" + overview + " speciesNameSet:" + speciesNameSet + " chosenImageCode:" + chosenImageCode);
            return chosenImageCode;
          }
        }

        String speciesSetStr = SqlUtil.getSetStr(speciesNameSet);
		if (speciesSetStr == null) {
		  return null;
		}
		
		if (taxonDebug()) s_log.debug("caste:" + caste);

        if (Rank.GENUS.equals(getRank())) {
          if (Caste.DEFAULT.equals(caste)) {
            chosenImageCode = getDefaultFromSpeciesSet(connection, Caste.WORKER, speciesNameSet);
            if (chosenImageCode == null)
              chosenImageCode = getUnpickedFromSpeciesSet(connection, Caste.WORKER, speciesNameSet);
            if (chosenImageCode == null)
              chosenImageCode = getDefaultFromSpeciesSet(connection, Caste.QUEEN, speciesNameSet);
            if (chosenImageCode == null)
              chosenImageCode = getUnpickedFromSpeciesSet(connection, Caste.QUEEN, speciesNameSet);
            if (chosenImageCode == null)
              chosenImageCode = getDefaultFromSpeciesSet(connection, Caste.MALE, speciesNameSet);
            if (chosenImageCode == null)
              chosenImageCode = getUnpickedFromSpeciesSet(connection, Caste.MALE, speciesNameSet);
// DO WE NEED THESE?
//            if (chosenImageCode == null) 
//              chosenImageCode = getUnpickedFromSpeciesSetFlex(caste, speciesSetStr);
          } else {
            // ? Shouldn't do this if the caste represents a subcaste. For we won't find one. Image picking not supporting subcaste (yet). Performance.
            chosenImageCode = getDefaultFromSpeciesSet(connection, caste, speciesNameSet);
            if (taxonDebug()) s_log.debug("getUnpickedDefault() chosenImageCode:" + chosenImageCode);
            if (chosenImageCode == null) 
              chosenImageCode = getUnpickedFromSpeciesSet(connection, caste, speciesNameSet);
// Need these?
//            if (chosenImageCode == null) 
//              chosenImageCode = getUnpickedFromSpeciesSetFlex(caste, speciesSetStr);
          }

		  if (taxonDebug()) s_log.debug("getUnpickedDefault() " + getRank() + " taxonName:" + getTaxonName() + " caste:" + caste + " overview:" + overview + " chosenImageCode:" + chosenImageCode); // + " speciesNameSet:" + speciesNameSet + " speciesSetStr:" + speciesSetStr);
		  //AntwebUtil.logStackTrace();

          return chosenImageCode;          
        }

        chosenImageCode = getUnpickedFromSpeciesSet(connection, caste, speciesNameSet);
        // It would be nice here to know what the caste the retuned image code is, and
        // return the taxon's default for that caste if it is different. This would cause
        // us to use a default instead of a random in cases of species. If we request
        // a default, we don't here know what we are getting back.

        // This gets us a specimen even though there is no h image. See sculptinodis
        // on: http://localhost/antweb/taxonomicPage.do?rank=species&bioregionName=Malagasy&images=true&statusSetSize=max&statusSet=valid%20extant
        if (chosenImageCode == null) 
          chosenImageCode = getUnpickedFromSpeciesSetFlex(connection, caste, speciesNameSet);

		if (taxonDebug()) s_log.debug("getUnpickedDefault() rank:" + getRank() + " taxonName:" + getTaxonName() + " caste:" + caste + " overview:" + overview + " chosenImageCode:" + chosenImageCode); // + " speciesNameSet:" + speciesNameSet + " speciesSetStr:" + speciesSetStr);

        //A.log("getUnpickedDefault() species caste:" + caste + " overview:" + overview + " speciesNameSet:" + speciesSetStr + " chosenImageCode:" + chosenImageCode + " speciesSetStr:" + speciesSetStr);
        //AntwebUtil.logStackTrace();
        return chosenImageCode;
    }

    // Theses Defaults are Picked!
    public String getDefaultSpecimenLink(String caste) {
        String specimen = getDefaultSpecimen(caste);
        if (specimen == null) return null;
        String link = "<a href='" + AntwebProps.getDomainApp() + "/specimen.do?code=" + Html.escAttr(Html.url(specimen)) + "'>" + Html.esc(specimen) + "</a>";
        return link;
    }
    public String getDefaultSpecimen(String caste) {
        if (caste == null) return null;
        if (Caste.DEFAULT.equals(caste)) {
            return getDefaultSpecimen(Caste.WORKER);
        }
        if (Caste.MALE.equals(caste)) return maleSpecimen;
        if (Caste.WORKER.equals(caste)) return workerSpecimen;
        if (Caste.QUEEN.equals(caste)) return queenSpecimen;
        return null;
    }
    public void setDefaultSpecimen(String caste, String specimen) {
        if (caste == null || Caste.DEFAULT.equals(caste)) {
            s_log.warn("Must specimen male, worker or queen");
            return;
        }
        if (Caste.MALE.equals(caste)) this.maleSpecimen = specimen;
        if (Caste.WORKER.equals(caste)) this.workerSpecimen = specimen;
        if (Caste.QUEEN.equals(caste)) this.queenSpecimen = specimen;
    }



    /*
    // Used at all?
    public void setImages() throws SQLException {
    }
*/

    public void setImages(Connection connection, Overview overview) throws SQLException {
        setImages(connection, overview, Caste.DEFAULT);
        //A.log("setImages(" + overview + ")");
    }

    /**
     * This thread's time in setImages (2026-11-18, the Camponotus images page): [0] choosing a specimen without a picked
     * default (getUnpickedDefault), [1] reading its images. Genus.setChildren reports and resets it.
     */
    public static final ThreadLocal<long[]> IMAGE_NANOS = ThreadLocal.withInitial(() -> new long[2]);

    public void setImages(Connection connection, Overview overview, String caste) throws SQLException {

// Break here, not doubled.

      /* we have to get one good specimen and load up all the shots into the images hashtable
 
         This.images which is set, is only one set of the best images.  No counts.
 
         This method can set images that belong to taxons in the project, where the image itself is of 
         a specimen that is not in the project.  Email to Brian dated Feb 22nd, 2012 entitled, Taxon
         Image imprecision outlines, and there is a piece of documentation in taxonPage-body.jsp 
         around line 135.

         // imageSet: useDefaults, male, worker, queen

         Called from:
           for subfamily: Subfamily.setChildren(Subfamily.java:164)
           for genus: Genus.setChildren(Genus.java:179)
           for species: BrowseAction.execute(BrowseAction.java:387)
         
	   Overview could be an adm1, country, subregion, region, global
	   Perhaps a default specimen is selected for this taxon
	   A child taxon has a default set
	   Or, we will just select a suitable specimen from this taxon (with head shot)
	   
	   This is not exactly what happens, but is our intent:

	   Default pics for species...
		 choose in the descending priority:
		 caste=default
		 use picW available; if not
		 use unpicW, if not
		 use picQ, if not
		 use unpicQ, if not
		 use picM, if not
		 use unpicM  
        */  

        //A.log("setImages() taxonName:" + getTaxonName());
        Hashtable<String, SpecimenImage> myImages = new Hashtable<>();
        String chosenImageCode = null;
        
        if ("formicidae".equals(getTaxonName())) chosenImageCode = "antweb1008052";

        // Will exist (perhaps) for subfamily and species. Genera are determined at run-time.
        if (chosenImageCode == null) {
          chosenImageCode = getDefaultSpecimen(caste);
          //if (chosenImageCode != null) A.log("setImages() PICKED:" + chosenImageCode + " caste:" + caste + "  taxonName:" + getTaxonName());
        }

// Break here, not doubled.

        if (taxonDebug()) s_log.debug("setImages(" + overview + ", " + caste + ") 1 taxonName:" + getTaxonName() + " code:" + chosenImageCode);
        
		// well, no default Image, so try to find one good specimen for this family
        java.util.Map<String, String> unpicked = UNPICKED.get();
        boolean prefetched = chosenImageCode == null && unpicked != null && unpicked.containsKey(getTaxonName())
            && (Rank.SPECIES.equals(getRank()) || Rank.SUBSPECIES.equals(getRank()));
        if (prefetched) chosenImageCode = unpicked.get(getTaxonName());
        boolean picked = chosenImageCode != null && !prefetched;
        if (chosenImageCode == null && !prefetched) {
          long t0 = System.nanoTime();
          chosenImageCode = getUnpickedDefault(connection, overview, caste);
          IMAGE_NANOS.get()[0] += System.nanoTime() - t0;
          if (taxonDebug() && chosenImageCode != null) s_log.debug("setImages(" + overview + "," + caste + ") unPickedDefault:" + chosenImageCode + " taxonName:" + getTaxonName());
        }

// Break here, doubled

        if (taxonDebug()) s_log.debug("setImages(" + overview + ", " + caste + ") 2 taxonName:" + getTaxonName() + " code:" + chosenImageCode);

		if (chosenImageCode == null) {
		  if (taxonDebug()) s_log.debug("setImages() none found. Bail. TaxonName:" + getTaxonName());
		  return; 
        }

        // Found a good one. Load it into images.
		long t1 = System.nanoTime();
		ArrayList<SpecimenImage> specImages = new ImageDb(connection).getSpecimenImages(chosenImageCode);
		IMAGE_NANOS.get()[1] += System.nanoTime() - t1;
		for (SpecimenImage specImage : specImages) {
		  myImages.put(specImage.getShotType(), specImage);
		}
        if (taxonDebug()) s_log.debug("setImages(" + overview + ", " + caste + ") 3 taxonName:" + getTaxonName() + " code:" + chosenImageCode + " count:" + myImages.size());

// If break here, doubled.

        this.images = myImages;
        this.imageSuggested = !picked && (Rank.SPECIES.equals(getRank()) || Rank.SUBSPECIES.equals(getRank())) ? chosenImageCode : null;
    }

    private String imageSuggested = null;

    /** The specimen of this species' images when AntWeb suggested it (no curator pick; Brian Fisher, 2026-12-14), else null. */
    public String getImageSuggested() {
        return imageSuggested;
    }

    private boolean taxonDebug() {
      return true && AntwebDebug.isDebugTaxon(getTaxonName());
        /*
      return (
        true && (
           "formicidae".equals(getTaxonName())
        || "myrmicinaecrematogaster".equals(getTaxonName())
        || "myrmicinaeaphaenogaster acuta".equals(getTaxonName())
        || "myrmicinaecardiocondyla shuckardi sculptinodis".equals(getTaxonName()) 
        || "formicinaecamponotus hova radamae".equals(getTaxonName())
        || "dolichoderinaektunaxia jucunda".equals(getTaxonName())
        ));
*/
    }

    public static boolean isQuadrinomial(String taxonName) {
      String work = taxonName;
      for (int i = 1 ; i <= 3; ++i) {
        int spaceIndex = work.indexOf(" ");
        if (spaceIndex < 0) return false;
          //A.log("isQuadrinomial() taxonName:" + taxonName + " work:" + work + " i:" + i + " spaceIndex:" + spaceIndex);
        work = work.substring(spaceIndex + 1);
        if (i == 3) {	
          //A.log("isQuadrinomial() TRUE taxonName:" + taxonName + " work:" + work);
          return true;
        }
      }
      return false;
    }

    public static boolean isAnt(String taxonName) {
      if (taxonName == null) return false;
      
      if (taxonName.contains("(formicidae)")) return true;
      
      boolean returnVal = false;
      String subfamilyName = Taxon.getSubfamilyFromName(taxonName);

      ArrayList<Taxon> subfamilies = TaxonMgr.getSubfamilies(); 
      for (Taxon subfamily : subfamilies) {
        if (subfamily.getName().equals(subfamilyName)) {
          returnVal = true;
          break;
        }
      }
      
      //A.log("isAnt() taxonName:" + taxonName + " subfamilyName:" + subfamilyName + " returnVal:" + returnVal);
      return returnVal;
    }
    
    public boolean isAnt() {
        return "formicidae".equals(getFamily());
    }

    public static boolean isMorphoOrIndet(String taxonName) {
        return Taxon.isIndet(taxonName) || Taxon.isMorpho(taxonName);
    }

    public static boolean isIndet(String taxonName) {
        return taxonName.contains("undet") || taxonName.contains("indet")
            || org.calacademy.antweb.util.HybridName.is(taxonName);   // a hybrid counts for its genus, never as a species (D-700)
    }
    
    public static String getNotMorphoCriteria() {
      return Taxon.getNotMorphoCriteria("");
    }
    public static String getNotMorphoCriteria(String alias) {
      String notMorphoCriteria 
        = " " + alias + "taxon_name not like '%?%'"
        + " and " + alias + "taxon_name not like '%(indet)%'"
        + " and " + alias + "taxon_name not like '%1%'"
        + " and " + alias + "taxon_name not like '%2%'"
        + " and " + alias + "taxon_name not like '%3%'"
        + " and " + alias + "taxon_name not like '%4%'"
        + " and " + alias + "taxon_name not like '%5%'"
        + " and " + alias + "taxon_name not like '%6%'"
        + " and " + alias + "taxon_name not like '%7%'"
        + " and " + alias + "taxon_name not like '%8%'"
        + " and " + alias + "taxon_name not like '%9%'"
        + " and " + alias + "taxon_name not like '%-%'"
        + " and " + alias + "taxon_name not like '%\\_%'"
        + " and " + alias + "taxon_name not like '%(%'"
        + " and " + alias + "taxon_name not like '%)%'"
        + " and " + alias + "taxon_name not like '%.%'"
      ;
      return notMorphoCriteria;
    }
    
    public static String getNotQuadrinomialCriteria() {
      return Taxon.getNotQuadrinomialCriteria("");
    }
    public static String getNotQuadrinomialCriteria(String alias) {
      String notQuadrinomialCriteria 
        = " length(" + alias + "taxon_name) - length(replace(" + alias + "taxon_name, ' ', '')) < 3";
      return notQuadrinomialCriteria;
    }    
    
// select taxon_name from proj_taxon where taxon_name like '%?%' or taxon_name like '%1%' or taxon_name like '%2%' or taxon_name like '%3%' or taxon_name like '%4%' or taxon_name like '%5%' or taxon_name like '%6%' or taxon_name like '%7%' or taxon_name like '%8%' or taxon_name like '%9%' or taxon_name like '%-%' or taxon_name like '%\_%' or taxon_name like '%(%' or taxon_name like '%)%' or taxon_name like '%.%';
        
    
    public static boolean isMorpho(String taxonName) {
        // This should be modified to use the getSimpleName() method instead of receiving a parameter.
        boolean isMorpho = false;

        if (taxonName == null) return false;
        if (taxonName.contains("(indet)")) return false;  // Indets are not morphos.
        if (org.calacademy.antweb.util.HybridName.is(taxonName)) return false;

        // Single letter species or subspecies.  Morphos like: myrmicinaetetramorium a 
        String work = taxonName;
        for (int i = 1 ; i <= 3; ++i) {
          int spaceIndex = work.indexOf(" ");
          if (spaceIndex < 0) break;
          work = work.substring(spaceIndex + 1);
        }
        if (work.length() == 1) {
          //A.log("isMorpho() Last letter of taxonName:" + taxonName + " is singular, so isMorpho");
          return true;
        }

        isMorpho = taxonName.contains("1")
                || taxonName.contains("2")
                || taxonName.contains("3")
                || taxonName.contains("4")
                || taxonName.contains("5")
                || taxonName.contains("6")
                || taxonName.contains("7")
                || taxonName.contains("8")
                || taxonName.contains("9")
                || taxonName.contains("-")
                || taxonName.contains("_")
                || taxonName.contains("(")
                || taxonName.contains(")")
                || taxonName.contains(".");
        //if ("myrmicinaecrematogaster jtl-022".equals(taxonName)) s_log.warn("isMorphoSpecies(" + taxonName + ") isMorpho:" + isMorpho);
        return isMorpho;
    }		
    
    
    private transient String favoriteImagesProjectsStr;    
    public String getFavoriteImagesProjectsStr() {
       s_log.debug("getFavoriteImagesProjectsStr() str:" + favoriteImagesProjectsStr);
        return this.favoriteImagesProjectsStr;
    }    
    public void setFavoriteImagesProjectsStr(String favoriteImagesProjectsStr) {
        this.favoriteImagesProjectsStr = favoriteImagesProjectsStr;
    }   

    private transient Integer specimenCount;
    public void setSpecimenCount(Integer specimenCount) {
      this.specimenCount = specimenCount;
    }
    public int getSpecimenCount() {
      return this.specimenCount;
    }
    public boolean hasSpecimens() {
      return this.specimenCount != null && this.specimenCount > 0;
    }

    // BrowserParams should not start with a ?
    public String getBrowserParams() {
        return browserParams;
    }
    public void setBrowserParams(String browserParams) {

        //if (AntwebProps.isDevMode()) {
        //    A.log("setBrowserParams:" + browserParams);
        //    AntwebUtil.logShortStackTrace();
        //}

        if (browserParams.contains("?")) AntwebUtil.log("BrowserParams should not start with a ?:" + browserParams);

        if (browserParams != null) {
          String stripString = "&genCache=true";
          browserParams = Formatter.stripString(browserParams, stripString);
        }
        this.browserParams = browserParams;
    }
    
    public String getTaxonomicBrowserParams() {
        // Overridden by subclasses
        return "";
    }

    public String getTaxonomicBrowserParams(Overview overview) {
        String params = getTaxonomicBrowserParams();
        if (overview != null) {
            params += "&" + overview.getParams();
        }    
        return params;
    }    

    public void generateBrowserParams() {
        generateBrowserParams(null);
    }

    public void generateBrowserParams(Overview overview) {
        String theParams = getTaxonomicBrowserParams();
    
        if (overview != null) {
            
            theParams += "&" + overview.getParams();
        }
        setBrowserParams(theParams);
    }

    public String getBrowserParams(String rank, Overview overview) {
    // Similar functionality exists in TaxaPage.java
    // This one behaves differently.  Not overridden.
        int rankLevel = Rank.getRankLevel(rank);
        String params = "";
        if (rankLevel == Rank.getRankLevel(Rank.FAMILY)) params += "family=" + getFamily();
        if (rankLevel <= Rank.getRankLevel(Rank.SUBFAMILY)) params += "subfamily=" + getSubfamily();
        if (rankLevel <= Rank.getRankLevel(Rank.GENUS)) params += "&" + "genus=" + getGenus();
        if (rankLevel <= Rank.getRankLevel(Rank.SPECIES)) params += "&" + "species=" + getSpecies();
        if (rankLevel <= Rank.getRankLevel(Rank.SUBSPECIES)) params += "&" + "subspecies=" + getSubspecies();
        if (rankLevel == Rank.getRankLevel(Rank.SPECIMEN)) params = "code=" + getCode(); // += "&" + 
        params += "&rank=" + rank;
        if (overview != null) {
            params += "&" + overview.getParams();
        }         
        //A.log("getBrowserParams(" + rank + ", " + overview + ") params:" + params);
        return params;   
    }

    public boolean isBaseTaxon() {
      // Means that it can have specimens and should show the specimen report.  
        return isSpeciesOrSubspecies();
    }

    public String getSource() {
      return source;
    }
    public void setSource(String source) {
      this.source = source;
    }

    public int getLineNum() {
      return lineNum;
    }
    public void setLineNum(int lineNum) {
      this.lineNum = lineNum;
    }

    public String getLineNumLink() {
        if (Status.isWorldantsStatus(getStatus())) return "<a href='" + AntwebProps.getDomainApp() + "/logMgr.do?action=worldants&line=" + getLineNum() + "'>" + getLineNum() + "</a>";
        return "" + getLineNum();
    }

    public String getInsertMethod() {
      return insertMethod;
    }
    public void setInsertMethod(String insertMethod) {
      this.insertMethod = insertMethod;
    }

    public Timestamp getCreated() {
      return created;
    }
    public void setCreated(Timestamp created) {
      this.created = created;
    }

    public boolean isWorldAnts() {
        if (getSource() != null) {
            return Project.WORLDANTS.equals(getSource());
        }
        return false;
    }

    public boolean isValid() {
      // for convenience
      return getIsValid();
    }
    /* Valid comes from the Antcat upload (worldants) if it is an identified species.
       It may or may not have taxonomic history, but is a valid name.  */
    public boolean getIsValid() {
      return "valid".equals(getStatus());
    }

    /* Type is a denormalization indicating that there is taxonomic history for this 
    taxon.  It is populated at the end of the upload process in calculateTaxonIsValidNames()   */
    public boolean getIsType() {
      // The name's mark (TypeStatus.nameTakesMark; Brian, 2026-12-24 04:43): "A morphospecies name, or an (indet),
      // never receives one because a specimen under it carries a type designation."
      // "(indet)" anywhere in the name, as TypeStatus.nameMarkSql looks in the whole taxon_name
      if (!TypeStatus.nameTakesMark(getStatus(), getSubfamily() + getGenus() + " " + getSpecies() + " " + getSubspecies())) return false;
      //A.log("getIsType() getTaxonName(): " + getTaxonName() + " status:" + getStatus());
      return isType;
    }  
    public void setIsType(boolean isType) {
      this.isType = isType;
    } 
    
    public boolean addNotValidWarning() {
        return !isValid()
                && !Status.EXCLUDED_FROM_FORMICIDAE.equals(getStatus())
                && !Status.HOMONYM.equals(getStatus());
    }
 
    public boolean getIsAntCat() {
      return isAntCat;
    }
    
    public void setIsAntCat(boolean isAntCat) {
      this.isAntCat = isAntCat;
    }
    
    public boolean getIsPending() {
      return isPending;
    }
    
    public void setIsPending(boolean isPending) {
      this.isPending = isPending;
    }

    public boolean isExtant() {
      return extant;
    }
    public void setIsExtant(boolean extant) {
      this.extant = extant;
    }
    
    public Hashtable<String, String> getDescription() {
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

    // This is not being used
    public String getTheXml() {
        return theXml;
    }
    public void setTheXml(String theXml) {
        this.theXml = theXml;
    }
    

    public int getAntcatId() {
        return antcatId;
    }
    public void setAntcatId(int antcatId) {
        this.antcatId = antcatId;
    }

    public int getHolId() {
        return holId;
    }
    public void setHolId(int holId) {
        this.holId = holId;
    }

    public int getGroupId() {
        return groupId;
    }
    public void setGroupId(int groupId) {
        this.groupId = groupId;
    }

    public String getChartColor() {
        return chartColor;
    }
    public void setChartColor(String chartColor) {
        this.chartColor = chartColor;
    }    

    public String getAuthorDate() {
        return authorDate;
    }
    public void setAuthorDate(String authorDate) {
        this.authorDate = authorDate;
    }

    public String getAuthorDateHtml() {
        return authorDateHtml;
    }
    public void setAuthorDateHtml(String authorDateHtml) {
        this.authorDateHtml = authorDateHtml;
    }

    public String getAuthors() {
        return authors;
    }
    public void setAuthors(String authors) {
        this.authors = authors;
    }

    public String getYear() {
        return year;
    }
    public void setYear(String year) {
        this.year = year;
    }

    public String getStatus() {
        return status;
    }
    public void setStatus(String status) {
        this.status = status;
    }

    public boolean getIsAvailable() {
        return isAvailable;
    }
    public void setIsAvailable(boolean isAvailable) {
        this.isAvailable = isAvailable;
    }

    public String getCurrentValidName() {
        return currentValidName;
    }
    public void setCurrentValidName(String currentValidName) {
        this.currentValidName = currentValidName;
    }
 
    public String getCurrentValidTaxonName() {
        if (currentValidName == null) return null;
        return currentValidName.toLowerCase();
    }
  
    public String getCurrentValidRank() {
        return currentValidRank;
    }
    public void setCurrentValidRank(String currentValidRank) {
        this.currentValidRank = currentValidRank;
    }
    public String getCurrentValidParent() {
        return currentValidParent;
    }
    public void setCurrentValidParent(String currentValidParent) {
        this.currentValidParent = currentValidParent;
    }

    public boolean getIsOriginalCombination() {
        return originalCombination;
    }
    public void setIsOriginalCombination(boolean originalCombination) {
        this.originalCombination = originalCombination;
    }

    public String getWasOriginalCombination() {
        return wasOriginalCombination;
    }
    public void setWasOriginalCombination(String wasOriginalCombination) {
        this.wasOriginalCombination = wasOriginalCombination;
    }
       
    // TODO don't fetch entire row to see if it exists
    public boolean isExists(Connection connection) {
        // Check with the database.  Useful for OrphanDescEditsAction.java.
        boolean exists = false;  // a local: it overwrote the taxon's extant field
        String taxonName = getTaxonName();
        String theQuery = "";
        PreparedStatement stmt = null;
        theQuery = "select EXISTS(select * from taxon where taxon_name = ?)";
        ResultSet rset = null;
        try {
            stmt = DBUtil.getPreparedStatement(connection, "isExists", theQuery);
            stmt.setString(1, taxonName);
            rset = stmt.executeQuery();

            if (rset.next()) exists = rset.getBoolean(1);    // EXISTS() returns 0 if it doesn't exist; next() first, or it threw

        } catch (SQLException e) {
            s_log.error("isExists() for taxonName:" + taxonName + " exception:" + e + " theQuery:" + theQuery);
            // project:" + project + " 
        } finally {
            DBUtil.close(stmt, rset, this, "isExists()");
        }
        return exists;
    }

    // This is a slightly sloppy way to pass along a value in the Orphan Manager
    private String toTaxonName;
    public void setToTaxonName(String taxonName) {
      toTaxonName = taxonName;
    }
    public String getToTaxonName() {
      return toTaxonName;
    }

    public Vector<String> getHabitats() {
        return habitats;
    }
    public void setHabitats(Vector<String> habitats) {
        this.habitats = habitats;
    }

    // These is to support the field guide.  Should not exist.  OO backwards.    
    // Overriden by Species
    public void setHabitats(Connection connection) throws SQLException {
        // Override by Species

        // A.log("setHabitats() this:" + getClass());
      //AntwebUtil.logStackTrace();
      //if (true) return;

      //setHabitats(connection);
      //this.connection = null;
    }

    public Vector<String> getMicrohabitats() {
        return microhabitats;
    }    
    // These is to support the field guide.  Should not exist.  OO backwards.    
    // Override by Species
    public void setMicrohabitats(Connection connection) throws SQLException {
        // Override by Species

        // this.connection = connection;
      //setMicrohabitats(connection);
      //this.connection = null;
    }

    public Vector<String> getMethods() {
        return methods;
    }
    public void setMethods(Vector<String> methods) {
        this.methods = methods;
    }

    public void setTypes(Connection connection) {
      // Override by Species
    }

    public String getTypes() {
        return types;
    }
    /** Type specimen records of this name in group C (historical or uncertain designation), red-flagged ones left
     *  out: the species page's line "Type status requires review" (TypeStatus.reviewSql; Species.setTypes fills it). */
    private int typeReviewCount = 0;
    public int getTypeReviewCount() { return typeReviewCount; }
    public void setTypeReviewCount(int typeReviewCount) { this.typeReviewCount = typeReviewCount; }
    /** Type specimen records of this name (group A, B or C) on red-flagged specimens: the species page's line "Type
     *  records flagged for review" (TypeStatus.flaggedSql; Species.setTypes fills it). Not counted, no type mark. */
    private int typeFlaggedCount = 0;
    public int getTypeFlaggedCount() { return typeFlaggedCount; }
    public void setTypeFlaggedCount(int typeFlaggedCount) { this.typeFlaggedCount = typeFlaggedCount; }

    public void setTypes(String types) {
        this.types = types;
    }

    // This is to support the field guide.  Should not exist.  OO backwards.
    // override by Species.
    public void setMethods(Connection connection) throws SQLException {
        // Override by Species
    }

    public String getCollectDateRange() {
      return this.collectDateRange;
    }
    public void setCollectDateRange(Connection connection) {
        String collectDateRange = "";
        String taxonName = null;
        Statement stmt = null;
        ResultSet rset = null;
        try {
            taxonName = AntFormatter.escapeQuotes(getTaxonName());

            String theQuery =
              //  " select count(method), method " 
                " select min(dateCollectedStart), max(dateCollectedStart)"
              + " from specimen " 
              + " where taxon_name='" + taxonName + "'"
              + " and datecollectedstart is not null";

            stmt = DBUtil.getStatement(connection, "setCollectDateRange()");
            rset = stmt.executeQuery(theQuery);

            Date min = null;
            Date max = null;
            while (rset.next()) {
                min = rset.getTimestamp(1);
                max = rset.getTimestamp(2);
            }

            //A.log("getDateCollected() min:" + min + " max:" + max + " query:" + theQuery);

            if (min != null && min.equals(max)) {
              collectDateRange = "collected on " + DateUtil.day(min);
            } else {
              if (min != null) collectDateRange += "collected between " + DateUtil.day(min);
              if (max != null) collectDateRange += " and " + DateUtil.day(max);
            }
            //s_log.info("setCollectDateRange() collectDateRange:" + collectDateRange + " q:" + theQuery);
        } catch (Exception e) {
            s_log.error("setCollectDateRange() for taxonName:" + taxonName + " exception:" + e);
        } finally {
            DBUtil.close(stmt, rset, this, "setCollectDateRange()");
        }
        this.collectDateRange = collectDateRange;
      }

/*
    setElevations()
        called by Homonym.setElevations()


    public void setElevations(Connection connection) throws SQLException {
        this.connection = connection;
        setElevations();
        this.connection = null;
    }
*/
    public String getElevations() {
      return this.elevations;
    }

    public void setElevations(Connection connection) throws SQLException {
        //A.log("setElevations()");
        String elevations = "";
        String taxonName = null;
        Statement stmt = null;
        ResultSet rset = null;
        try {
            taxonName = AntFormatter.escapeQuotes(getTaxonName());
            
            String theQuery =
              //  " select count(method), method " 
                " select min(elevation), max(elevation), avg(elevation)" 
              + " from specimen " 
              + " where taxon_name='" + taxonName + "'"
              + " and elevation is not null and elevation > 0";

            stmt = DBUtil.getStatement(connection, "setElevations()");
            rset = stmt.executeQuery(theQuery);

            int min = 0;
            int max = 0;
            double avg = 0;
            int recordCount = 0;
            while (rset.next()) {
              recordCount++;
              min = rset.getInt(1);
              max = rset.getInt(2);
              avg = rset.getDouble(3);
            }

            if (min == max && min != 0) {
              elevations = "collected at " + max + " m";
              //s_log.info("setElevations() elevations:" + elevations + " q:" + theQuery);
            } else {
              if (min > 0) elevations += "collected from " + min + " ";
              if (max > 0) elevations += "- " + max + " meters";
              if (avg > 0) {
                int avgInt = new BigDecimal(avg).intValue();
                //bdAvg = avg.setScale(0,BigDecimal.ROUND_HALF_UP);                
                elevations += ", " + avgInt + " meters average";
              }
              //s_log.info("setElevations() elevations:" + elevations + " q:" + theQuery);
            }  
        } catch (SQLException e) {
            s_log.error("setElevations() for taxonName:" + taxonName + " exception:" + e);
            throw e;
        } finally {
            DBUtil.close(stmt, rset, this, "setElevations()");
        }
        this.elevations = elevations;
    }


    // Used by Change View 
    public String getOtherUrl(String strutsTarget) {
        String otherUrl = null;
		String targetUrl = null;

		String descUrl = null;
		String otherViewUrl = null;
		String targetName = null;
		String browseIcon = "";
	
        Formatter format = new Formatter();
        String domainApp = AntwebProps.getDomainApp();    
            
        if (getFamily() != null && getFamily().length() > 0) {
            otherUrl = domainApp + strutsTarget + "?family=" + getFamily() + "&rank=family";
            targetName = format.capitalizeFirstLetter(getFamily());
            if (Rank.FAMILY.equals(getRank())) targetUrl = otherViewUrl; else targetUrl = descUrl;
        }
        if (getSubfamily() != null && getSubfamily().length() > 0) {
            otherUrl = domainApp + strutsTarget + "?subfamily=" + getSubfamily() + "&rank=subfamily";
            targetName = format.capitalizeFirstLetter(getSubfamily());
            if (Rank.SUBFAMILY.equals(getRank())) targetUrl = otherViewUrl; else targetUrl = descUrl;
        }
        if (getGenus() != null && getGenus().length() > 0) {
            otherUrl = domainApp + strutsTarget + "?genus=" + getGenus() + "&rank=genus";
            targetName = format.capitalizeFirstLetter(getGenus());
            if (Rank.GENUS.equals(getRank())) targetUrl = otherViewUrl; else targetUrl = descUrl;
        }
        if (getSpecies() != null && getSpecies().length() > 0) {
            otherUrl = domainApp + strutsTarget + "?genus=" + getGenus() + "&species=" + getSpecies() + "&rank=species";
            if (Rank.SPECIMEN.equals(getRank())) {
                targetName = format.capitalizeFirstLetter(getGenus()) + " " + getSpecies();
            } else {
                targetName = format.capitalizeFirstLetter(getPrettyName());
            }
            if (Rank.SPECIES.equals(getRank())) targetUrl = otherViewUrl; else targetUrl = descUrl;
        }
        //A.log("getOtherUrl() strutsTarget:" + strutsTarget + " otherUrl:" + otherUrl);
        return otherUrl;
    }

    private String changeViewOptions = "";
    
    public void setChangeViewOptions(Connection connection, Overview overview, String facet) {

      //if (overview instanceof Project) return;

      String otherUrl = getOtherUrl(facet);
    
	  if (!Project.ALLANTWEBANTS.equals(overview.getName())) {
		  changeViewOptions += Project.getAllAntwebLi(otherUrl);           
	  }
	  if (!Project.WORLDANTS.equals(overview.getName())) {
		if (getIsValid()) {
			changeViewOptions += Project.getBoltonLi(otherUrl);
		}
	  }
	  if (!Project.FOSSILANTS.equals(overview.getName())) {
		if (getIsFossil()) {
			changeViewOptions += Project.getFossilLi(otherUrl);
		}
	  }
	  
	  String taxonOptions = null;
	  
	  if (
		  overview instanceof Geolocale
	   || overview instanceof Museum
	   || overview instanceof Bioregion
	   ) {
		taxonOptions = overview.getChangeViewOptions(getTaxonName(), otherUrl, connection);
	  }
	  
	  if (taxonOptions != null) {
		changeViewOptions += "<li>___________________</li>" + taxonOptions;
	  }

      //A.log("setChangeViewOptions() overview:" + overview + " facet:" + facet + " taxonOptions:" + taxonOptions + " changeViewOptions:" + changeViewOptions);
    }
    
    public String getChangeViewOptions() {
        return this.changeViewOptions;
    }

    public ArrayList<Geolocale> getGeolocales() {
        return new ArrayList<>(getCountries());
    }
    
    // Used to make the Distribution List.  Ordered by bioregion.
    public ArrayList<Country> getCountries() {
      return countries;
    }
    public void setCountries(ArrayList<Country> countries) {
      this.countries = countries;
    }
    // Used to make the Distribution List.
    public ArrayList<Bioregion> getBioregions() {
      return bioregions;
    }
    public void setBioregions(ArrayList<Bioregion> bioregions) {
      this.bioregions = bioregions;
    }
    
/*
    public Connection getConnection() {
        return connection;
    }
    public void setConnection(Connection connection) {
        this.connection = connection;
    }
*/

    public void filterChildren(String[] goodList) {
        if (getChildren() != null) {

//            Taxon thisChild;
            List<String> goodArrayList = Arrays.asList(goodList);
            ArrayList<Taxon> newChildren = new ArrayList<>();
            for (Taxon thisChild : getChildren()) {
//            Iterator iterator = children.iterator();
//            while (iterator.hasNext()) {
 //               thisChild = (Taxon) iterator.next();
                if (goodArrayList.contains(thisChild.getFullName())) {
                    newChildren.add(thisChild);
                }
            }
            this.children = newChildren;
        }
    }
    
    public ArrayList<Taxon> getChildren() {
        return children;
    }
    public void setChildren(ArrayList<Taxon> children) {
        this.children = children;
    }

    public void setChildren(Connection connection, String name) {
    }

    public void setChildren(Connection connection, Overview overview) throws SQLException, AntwebException {
        StatusSet statusSet = StatusSet.getInstance(overview.getName());
        setChildren(connection, overview, statusSet, false, false, Caste.DEFAULT, false, null);
    }
 
    // Overridden by the Subfamily, genus, species, subspecies.
    public void setChildren(Connection connection, Overview overview, StatusSet statusSet, boolean getImages, boolean getMaps, String caste, boolean global, String subgenus)
            throws SQLException, AntwebException {
        //A.log("setChildren(5) overview:" + overview + " getImages:" + getImages + " getMaps:" + getMaps + " caste:" + caste);
        this.children = new ArrayList<>();
    }
    
    public void setChildrenLocalized(Connection connection, Overview overview) throws SQLException {
        
    }


    private String statusSetStr;
    private String statusSetSize;
    
	public String getStatusSetStr() {
	    return statusSetStr;
	}
	public void setStatusSetStr(String statusSetStr) {
		this.statusSetStr = statusSetStr;
	}    
	public String getStatusSetSize() {
	    return statusSetSize;
	}
	public void setStatusSetSize(String statusSetSize) {
		this.statusSetSize = statusSetSize;
	}

    // Named ...Rank, not isGenus() etc.: a boolean isGenus() next to String getGenus() makes the
    // JavaBeans property "genus" read isGenus(), so <bean:write property="genus"> and ${taxon.genus}
    // printed "false" instead of the genus name.
    public boolean isSubfamilyRank() {
        return "class org.calacademy.antweb.Subfamily".equals(getClass().toString());
    }
    public boolean isGenusRank() {
        return "class org.calacademy.antweb.Genus".equals(getClass().toString());
    }
    public boolean isSpeciesRank() {
        return "class org.calacademy.antweb.Species".equals(getClass().toString());
    }
    public boolean isSubspeciesRank() {
        return "class org.calacademy.antweb.Subspecies".equals(getClass().toString());
    }


    public Map getMap() {
        return map;
    }
    public void setMap(Map map) {
        this.map = map;
    }

    public boolean hasMap() {
      boolean hasMap = false;

      // if we want to always pretend we have a map, and not load the map in all cases
      // of browseAction, then just do this:
      //hasMap = true;
      // See BrowseAction.java where we taxon.setMap(new Map(taxon, project, connection, 1));

      Map map = getMap();
      if (map != null) {
        if (map.hasPoints()) hasMap = true;
        //String function = map.getGoogleMapFunction();
        //if ((function != null) && (function.length() > 0)) return true;
        //A.log("hasMap() hasMap:" + hasMap + " map:" + map + " hasPoints:" + map.hasPoints());
      } else {
        //A.log("hasMap() hasMap:" + hasMap + " map:" + map);
      }
      return hasMap;
    }

    public String getBinomial() {
        //Formatter form = new Formatter();
        String binomial = "";
        String genus = getGenus();
        String species = getSpecies();
        if (Utility.notBlank(genus) && Utility.notBlank(species)) {
            binomial = myFormatter.capitalizeFirstLetter(genus) + " " + species;
        }
        return binomial;
    }
    
    public boolean hasSpecimenDataSummary() {
        // Only species may return true
        return false;
    }

    /**
     * "value:count" as stored by Species.setHabitats() and the like, split at the LAST colon: a habitat may itself
     * contain a colon ("Forest: primary:2"), which split(":") cut into the wrong label and count.
     */
    public static String[] splitValueCount(String valueCount) {
      if (valueCount == null) return new String[] {"", ""};
      int i = valueCount.lastIndexOf(':');
      if (i < 0) return new String[] {valueCount, ""};
      return new String[] {valueCount.substring(0, i), valueCount.substring(i + 1)};
    }

    /** "14" as a number with separators ("1,234"); -1 when it is not a count. */
    private static int summaryCount(String count) {
      try {
        return count == null ? -1 : Integer.parseInt(count.trim());
      } catch (NumberFormatException e) {
        return -1;
      }
    }

    /** Before a habitat: "found once in ", "found 12 times in " (was "1 times found in ", 2026-12-22). */
    public static String foundTimes(String count) {
      int n = summaryCount(count);
      if (n < 0) return "found in ";
      return n == 1 ? "found once in " : "found " + String.format(Locale.US, "%,d", n) + " times in ";
    }

    /** Before a microhabitat or a method: "1 time ", "14 times " (was "1 times "). */
    public static String times(String count) {
      int n = summaryCount(count);
      if (n < 0) return "";
      return String.format(Locale.US, "%,d", n) + (n == 1 ? " time " : " times ");
    }

    public String getSpecimenDataSummary(int maxCount) {
      String summary = "";
      if (getHabitats() != null && getHabitats().size() > 0) { 
        summary += "<p><b>Found most commonly in these habitats: </b>";

        // Habitats
        Enumeration<String> elements = getHabitats().elements();
        int habitatI = 0;
        StringBuilder habitatString = new StringBuilder();
        while (elements.hasMoreElements()) {
          ++habitatI;
          String comma = habitatI > 1 ?", ":"";
          String habitatCount = elements.nextElement();
          String[] habitatCountArray = splitValueCount(habitatCount);
          String habitatDesc = habitatCountArray[0];
          habitatDesc = habitatDesc.trim();
          String count = habitatCountArray[1];
          habitatString.append(comma + foundTimes(count) + Html.esc(habitatDesc));
          if (habitatI >= maxCount) break;
        }
        if (getHabitats().size() > maxCount) { 
          habitatString.append(", ...");
        } else habitatString.append(".");
        summary += habitatString.toString();  
      }

      if (getMicrohabitats() != null && getMicrohabitats().size() > 0) {
        summary += "<p><b>Found most commonly in these microhabitats: </b>";
        Enumeration<String> elements = getMicrohabitats().elements();
        int i = 0;
        StringBuilder microhabitatString = new StringBuilder();
        while (elements.hasMoreElements()) {
          ++i;
          String comma = i > 1 ?", ":"";
          String countStr = elements.nextElement();
          String[] countStrArray = splitValueCount(countStr);
          String desc = countStrArray[0];
          desc = desc.trim();
          String count2 = countStrArray[1];
          microhabitatString.append(comma + times(count2) + Html.esc(desc));
          if (i >= maxCount) break;   // maxCount entries, as habitats (2026-10-21: one more)
        }
        if (getMicrohabitats().size() > maxCount) { 
          microhabitatString.append(", ...");
        } else microhabitatString.append(".");        
        summary += microhabitatString.toString();
      }

      if (getMethods() != null && getMethods().size() > 0) {
        summary += "<p><b>Collected most commonly using these methods: </b>";
        Enumeration<String> elements = getMethods().elements();
        int i = 0;
        StringBuilder methodString = new StringBuilder();
        while (elements.hasMoreElements()) {
          ++i;
          String comma = i > 1 ?", ":"";
          String methodCount = elements.nextElement();
          String[] methodCountArray = splitValueCount(methodCount);
          String methodDesc = methodCountArray[0];
          methodDesc = methodDesc.trim();
          String count = methodCountArray[1];
          methodString.append(comma + times(count) + Html.esc(methodDesc));
          if (i >= maxCount) break;   // maxCount entries, as habitats (2026-10-21: one more)
        }
        if (getMethods().size() > maxCount) { 
          methodString.append(", ...");
        } else methodString.append(". ");
        summary += methodString.toString();
}

      //A.log("getSpecimenDataSummary(" + maxCount + ") elevation:" + getElevations());
      
      if (!getElevations().equals("")) {
        summary += "<p><b>Elevations: </b>" + getElevations();
      }
 
      if (!getCollectDateRange().equals("")) {
        summary += "<p><b>Collect Date Range: </b>" + getCollectDateRange();
      }
      
      //if (AntwebProps.isDevMode()) {
        //s_log.warn("getSpecimenDataSummary() types:" + getTypes());
      // an entry without type specimens has no line (it showed an empty "Type specimens:", 2026-12-22)
      if (getTypes() != null && !getTypes().trim().isEmpty() && !"null".equals(getTypes().trim())) {
        summary += "<p><b>Type specimen records: </b>" + getTypes();
      }
      
      return summary;
    }
    
    
    public static String getTaxonUrl(Connection connection, String taxonName) throws SQLException{
      /* Should probably 
            1.Construct a Taxon and 
            2.Call a nonstatic method to return url.  
            3.Consolidate functionality.

         But instead we do it the procedural way...
      */ 
        String query = null;
        Statement stmt = null;
        ResultSet rset = null;
        try {
            query = "select taxarank, family, subfamily, tribe, genus, subgenus, speciesgroup, species, subspecies "
              + " from taxon where taxon_name = '" + DBUtil.escapeQuotes(taxonName) +"'";

            stmt = connection.createStatement();
            rset = stmt.executeQuery(query);

            int rsetCount = 0;
            String href = null;
            while (rset.next()) {
              ++rsetCount;
              String rank = rset.getString("taxarank");
              String family = rset.getString("family");
              String subfamily = rset.getString("subfamily");
              String genus = rset.getString("genus");
              String species = rset.getString("species");
              String subspecies = rset.getString("subspecies");
              href = Taxon.makeLink(rank, subfamily, genus, species, subspecies);
            }
            
            if (rsetCount == 1) {
              return href;
            }
        } catch (SQLException e) {
            s_log.error("getTaxonUrl() e:" + e + " query:" + query);
            throw e;
        } finally {
            DBUtil.close(stmt, rset, "this", "getTaxonUrl() taxonName:" + taxonName);
        }

        return null;
    }

    private static String makeLink(String rank, String subfamily, String genus, String species, String subspecies) {
        // This makes something like: 
        //        Subfamily: <a href="http://www.antweb.org/description.do?genus=&name=&rank=
        Formatter format = new Formatter();

        String url = AntwebProps.getSecureDomainApp() + "/description.do?";
        String uri = null;        
        String name = null;
        String header = null;
        
        if (Rank.SUBFAMILY.equals(rank)) {
          header = "Subfamily:";
          uri = "&subfamily=" + subfamily 
              + "&rank=" + rank; 
          name = format.capitalizeFirstLetter(subfamily);
        } else if (Rank.GENUS.equals(rank)) {
          header = "Genus:"; 
          uri = "genus=" + genus
              + "&rank=" + rank;
          name = format.capitalizeFirstLetter(genus);
        } else if (Rank.SPECIES.equals(rank)) {
          header = "Species:";
          uri = "genus=" + genus 
              + "&species=" + species 
              + "&rank=" + rank; 
          name = format.capitalizeFirstLetter(genus) + " " + species;
        } else if (Rank.SUBSPECIES.equals(rank)) {
          header = "Subspecies:";
          uri = "genus=" + genus 
              + "&species=" + species 
              + "&subspecies=" + subspecies
              + "&rank=" + rank; 
          name = format.capitalizeFirstLetter(genus) + " " + species + " " + subspecies;        
        }

        String link = header + " " + "<a href=\"" + url + Html.escAttr(uri) + "\">" 
            + Html.esc(name)
            + "</a>";

        //s_log.info("makeLink() rank:" + rank + " subfamily:" + subfamily + " genus:" + genus + " species:" + species);                    

        return link;
    }

    public String getFullUrl() {
      return makeFullUrl(getRank(), getSubfamily(), getGenus(), getSpecies(), getSubspecies());
    }
    protected String makeFullUrl(String rank, String subfamily, String genus, String species, String subspecies) {
        //Formatter format = new Formatter();

        String url = AntwebProps.getDomainApp() + "/description.do?";
        String uri = null;        
       
        //A.log("makeUrl() rank:" + rank + " subfamily:" + subfamily + " genus:" + genus + " species:" + species + " subspecies:" + subspecies);
        if (rank.equals(Rank.FAMILY)) {
          uri = "family=" + family 
              + "&rank=" + rank;           
        } else if (rank.equals(Rank.SUBFAMILY)) {
          uri = "family=" + family 
              + "&subfamily=" + subfamily 
              + "&rank=" + rank; 
        } else if (rank.equals(Rank.GENUS)) {
          uri = "subfamily=" + subfamily 
              + "&genus=" + genus
              + "&rank=" + rank;
        } if (rank.equals(Rank.SPECIES)) {
          uri = "subfamily=" + subfamily 
              + "&genus=" + genus 
              + "&species=" + species 
              + "&rank=" + rank;         
        } if (rank.equals(Rank.SUBSPECIES)) {
          uri = "subfamily=" + subfamily 
              + "&genus=" + genus 
              + "&species=" + species 
              + "&subspecies=" + subspecies 
              + "&rank=" + rank; 
        }

        String link = url + uri;
        return link;
    }

    public String getUrl() {
       // This is the default
       return getUrl("description.do");
    }
    
    public String getUrl(String targetDo) {
      // description.do or browse.do or images.do 
      return makeUrl(targetDo, getRank(), getSubfamily(), getGenus(), getSpecies(), getSubspecies());
    }

    public String makeUrl(String rank, String subfamily, String genus, String species, String subspecies) {
      return makeUrl("description.do", getRank(), getSubfamily(), getGenus(), getSpecies(), getSubspecies());
    }
        
    protected String makeUrl(String targetDo, String rank, String subfamily, String genus, String species, String subspecies) {

        String url = AntwebProps.getDomainApp() + "/" + targetDo + "?";
        String uri = null;        
       // A.log("makeUrl() rank:" + rank + " family:" + family + " subfamily:" + subfamily + " genus:" + genus + " species:" + species);  
        if (rank.equals(Rank.FAMILY)) {
          uri = "family=" + family 
              + "&rank=" + rank;           
        } else if (rank.equals(Rank.SUBFAMILY)) {
          uri = "subfamily=" + subfamily 
              + "&rank=" + rank; 
        } else if (rank.equals(Rank.GENUS) || rank.equals(Rank.SUBGENUS)) {
          uri = "subfamily=" + subfamily 
              + "&genus=" + genus
              + "&rank=" + rank;
        } if (rank.equals(Rank.SPECIES)) {
          uri = "genus=" + genus 
              + "&species=" + species 
              + "&rank=" + rank;         
        } if (rank.equals(Rank.SUBSPECIES)) {
          uri = "genus=" + genus 
              + "&species=" + species 
              + "&subspecies=" + subspecies 
              + "&rank=" + rank; 
        }

        String link = url + uri;
        return link;
    }

    public static String getParentTaxonNameFromName(String taxonName) {
      if (taxonName == null) return null;

      if (taxonName.equals("formicidae")) return "hymenoptera";
      
      // if it is a species or subspecies:
      if (taxonName.contains(" ")) return taxonName.substring(0, taxonName.indexOf(" "));
      
      // if it is a subfamily:
      ArrayList<Taxon> subfamilies = TaxonMgr.getSubfamilies();
      for (Taxon subfamily : subfamilies) {
        if (taxonName.equals(subfamily.getTaxonName())) return "formicidae";
      }

      int inaeIndex = taxonName.indexOf("inae");
      if (inaeIndex > 0 && inaeIndex < 20) {
        return taxonName.substring(0, inaeIndex + 4);
      }

      return null; // shouldn't happen.
    }
    
    public static boolean isSpeciesOrSubspecies(String taxonName) {
      String rank = Taxon.getRankFromName(taxonName);
        return "species".equals(rank) || "subspecies".equals(rank);
    }
        
    public static String getRankFromName(String taxonName) {
      if ("formicidae".equals(taxonName)) return Rank.FAMILY;

      ArrayList<Taxon> subfamilies = TaxonMgr.getSubfamilies();
      for (Taxon subfamily : subfamilies) {
        if (taxonName.equals(subfamily.getTaxonName())) return Rank.SUBFAMILY;
      }

      //A.log("getRankFromName() subfamilies:" + subfamilies);
      
      if (!taxonName.contains(" ")) return Rank.GENUS;
      
      if (Taxon.getSubspeciesFromName(taxonName) != null) return Rank.SUBSPECIES;      
      
      return Rank.SPECIES;
    }

    public static String getSubfamilyFromName(String taxonName) {

      if (taxonName.contains("incertae_sedis")) return "incertae_sedis";

      ArrayList<Taxon> subfamilies = TaxonMgr.getSubfamilies();
      if (subfamilies == null) return null;
      
      List<String> names = new ArrayList<>();
      for (Taxon aSubfamily : subfamilies) names.add(aSubfamily.getSubfamily());
      String known = knownSubfamilyOf(taxonName, names);
      if (known != null) return known;

      // Doesn't seem to be an ant.  Search for "nae"
      if (taxonName.contains("nae")) {
        int indexOf = taxonName.indexOf("nae");
        if (indexOf <= 0) indexOf = taxonName.indexOf("tae");
        if (indexOf > 0) {
          String subfamily = taxonName.substring(0, indexOf + 3);
          if ("(".equals(subfamily.substring(0,1))) subfamily += ")";
          return subfamily;
        }
      }
      return null;
    }
    /**
     * The subfamily of the list that taxonName starts with, the longest when several do; else the longest one it
     * contains; else null. 2026-11-02: the first one contained won, so "paraponerinaeparaponera clavata" and
     * "heteroponerinae..." could be read as Ponerinae (and the genus as "inaeparaponera"), depending on list order.
     */
    public static String knownSubfamilyOf(String taxonName, java.util.Collection<String> subfamilies) {
      if (taxonName == null || subfamilies == null) return null;
      String best = null;
      for (String s : subfamilies) {
        if (s == null || s.isEmpty() || !taxonName.startsWith(s)) continue;
        if (best == null || s.length() > best.length()) best = s;
      }
      if (best != null) return best;
      for (String s : subfamilies) {
        if (s == null || s.isEmpty() || !taxonName.contains(s)) continue;
        if (best == null || s.length() > best.length()) best = s;
      }
      return best;
    }

    public static String getGenusFromName(String taxonName) {
      // Take what comes after the subfamily and before the first space
      String genus = null;
      String subfamily = Taxon.getSubfamilyFromName(taxonName);
      if (subfamily == null) {
        // A.log("getGenusFromName() subfamily null for taxonName:" + taxonName);
        return null;
      }
      if (taxonName.contains(" ")) {
        try {
          genus = taxonName.substring(subfamily.length(), taxonName.indexOf(" ")); 
        } catch (StringIndexOutOfBoundsException e) {
          // exeuponerinae?
          //s_log.error("getGenusFromName() taxonName:" + taxonName + " subfamily:" + subfamily + " e:" + e);        
        }
      } else {
        genus = taxonName.substring(subfamily.length());            
      }
      return genus;
    }
    public static String getGenusTaxonNameFromName(String taxonName) {
    
      String subfamily = Taxon.getSubfamilyFromName(taxonName);
      if (subfamily == null) return null;
      String genus = Taxon.getGenusFromName(taxonName);
      if (genus == null) return null;
      String subfamilyGenus = subfamily + genus;
      return subfamilyGenus;
    }
    
    public static String getSpeciesFromName(String taxonName) {
      // if there is a space, take what comes after the space and before the next space, if there is one.
      String species = null;
      if (!taxonName.contains(" ")) return null;
      int firstSpace = taxonName.indexOf(" ");
      int secondSpace = taxonName.indexOf(" ", firstSpace + 1);
      if (secondSpace <= 0) {
        species = taxonName.substring(firstSpace + 1);
      } else {
        try {
          species = taxonName.substring(firstSpace + 1, secondSpace); // - firstSpace);
          //A.log("getSpeciesFromName() taxonName:" + taxonName + " species:" + species + " 2nd:" + secondSpace + " 1st:" + firstSpace);
        } catch (StringIndexOutOfBoundsException e) {
          s_log.warn("getSpeciesFromName() taxonName:" + taxonName + " e:" + e + " 2nd:" + secondSpace + " 1st:" + firstSpace);
          return null;
        }
      }
      return species;
    }
    public static String getSubspeciesFromName(String taxonName) {
      // if there are two spaces, takes what comes after the second space.
      String subspecies = null;
      if (!taxonName.contains(" ")) return null;
      int firstSpace = taxonName.indexOf(" ");
      int secondSpace = taxonName.indexOf(" ", firstSpace + 1);
      if (secondSpace <= 0) {
        return null;
      } else {
        subspecies = taxonName.substring(secondSpace + 1);
      }
      return subspecies;
    }

	public void logData() {
	  int imagesHashCount = 0;
	  if (getImages() != null) imagesHashCount = getImages().size();
	  s_log.warn("logData for taxon:" + getPrettyName()
	   // + " childImagesCount:" + getChildImagesCount() 
		+ " getImageCount:" + getImageCount()
		+ " imagesHashCount:" + imagesHashCount
		//+ " hasImagesCount:" + getHasImagesCount()
		+ " antCat:" + getIsAntCat()
		+ " pending:" + getIsPending()
		);
	}
        
        
    public String getExecTime() {
        return execTime;
    }
    public void setExecTime(String execTime) {
        this.execTime = execTime;
    }

    public static void sortTaxa(String orderBy, ArrayList<Taxon> children) {
      sortTaxa(orderBy, children, null);
	}
    public static void sortTaxa(String orderBy, ArrayList<Taxon> children, Overview overview) {
        // Sort the ChildrenList

        if ("taxonName".equals(orderBy)) children.sort(new SortTaxaByGenusSpecies());
        if ("authorDate".equals(orderBy)) children.sort(new SortTaxaByAuthorDate());
        if ("images".equals(orderBy)) children.sort(new SortTaxaByImages());
        if ("genera".equals(orderBy)) children.sort(new SortTaxaByGenera());
        if ("subgenera".equals(orderBy)) {
            s_log.debug("taxonReportBody.jsp sort by subgenera");
            children.sort(new SortTaxaByGenusSubgenusSpecies());
        }
        if ("lifestage".equals(orderBy)) children.sort(new SortTaxaByLifeStage());
        if ("medium".equals(orderBy)) children.sort(new SortTaxaByMedium());
        if ("specimennotes".equals(orderBy)) children.sort(new SortTaxaBySpecimenNotes());

        if ("species".equals(orderBy)) children.sort(new SortTaxaBySpecies());
        if ("specimens".equals(orderBy)) children.sort(new SortTaxaBySpecimens());
        if ("specimensGlobal".equals(orderBy)) children.sort(new SortTaxaByGlobalChildCount());
        if ("specimens".equals(orderBy)) children.sort(new SortTaxaBySpecimens());
        if ("map".equals(orderBy)) children.sort(new SortTaxaByMap());
        if ("source".equals(orderBy)) children.sort(new SortTaxaBySource());
        if ("status".equals(orderBy)) children.sort(new SortTaxaByStatus());
        if ("type".equals(orderBy)) children.sort(new SortTaxaByIsType());
        if ("ie".equals(orderBy)) children.sort(new SortTaxaByIE(overview));
        if ("fromSpecimen".equals(orderBy)) children.sort(new SortTaxaByFromSpecimen());
	}
}

  
  
  
