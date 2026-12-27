package org.calacademy.antweb;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.calacademy.antweb.geolocale.*;
import org.calacademy.antweb.home.SpecimenDb;
import org.calacademy.antweb.util.*;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.*;

/*

Project name	Project ID	Billing account	Billing account ID	Actions 
AntwebMaps	antwebmaps	Antweb Billing Account	00B8DA-F275DE-514F4E

Project ID:      project-674782366643
Project Number:  674782366643

Clicked on "Add Billing" Aug 21, 2018, 5:46 PM

APIs associated:
  Directions API
  Distance Matrix API
  Elevation API
  Javascript Dynamic Maps
  Places API
  Geocoding API

Initial error message on maps linked to here:
  https://developers.google.com/maps/documentation/javascript/error-messages?utm_source=maps_js&utm_medium=degraded&utm_campaign=billing#api-key-and-billing-errors

Google for Non-profits:   
  http://www.google.com/earth/outreach/grants/software/mapsapi.html
  https://support.google.com/nonprofits/answer/3367237?hl=en&ref_topic=3247651
  
Google Cloud Platform for antwebmaps
  https://console.cloud.google.com/home/dashboard?project=antwebmaps

https://console.cloud.google.com/billing/00B8DA-F275DE-514F4E?folder&organizationId

re.mark.johnson@gmail.com and bfisher@calacademy.org are set up as billing administrators.  

According to our new Display Map Counter (counting the number of times that the googleMapInclude.jsp 
  is included in a requested page) was about 70,000 today. That means about 2,100,000 maps per month. 
  This puts us about 4x above the minimum required to consider "Contact Sales for volume discounts".
    
*/

public class Map {

    private ArrayList<String> chosenList;
    public static int displayMapCount = 0;
    private static final java.util.concurrent.ConcurrentHashMap<String, Integer> displayMapHash = new java.util.concurrent.ConcurrentHashMap<>();  // written by request threads

    private String title;
    private String subtitle;

    private String info;

    protected String staticMapParams;
    protected ArrayList<Coordinate> points = new ArrayList<>();
    protected ArrayList<Specimen> mapSpecimens = new ArrayList<>();

    protected String mapName = "";
    protected String googleMapFunction = "";

    protected boolean isLocality = false;
    protected boolean isCollection = false;

    protected String taxonName = "";
    protected String localityName = "";
    protected String localityCode = "";
    protected String collectionCode = "";

    boolean mapLocalities = false;
    // a taxon map (2026-12-21): one line per point for its popup (locality, country, date), and what the legend lists
    private ArrayList<String> pointDetails;
    private String legendBy;
    private LegendCounts legendCounts;

    /**
     * The localities of each name on a taxon's map, for its legend (production review of 9.5.0, 23 Dec 2026: the
     * legend had lost "(N localities)"). The map has ONE dot per pair of coordinates, of the first specimen read
     * there, so the dots of a name are not its localities (a reviewer, the same day: "Mystrium rogeri (78
     * localities)" where the map of the search said 149). Here every specimen with coordinates adds its place to its
     * own name, so a name counts each of its places once, whoever has the dot. Names as the map's points carry them
     * ("Mystrium rogeri", a subspecies with its third word); by genus: the genus alone, each place once.
     */
    public static final class LegendCounts {
        private final java.util.Map<String, java.util.Set<String>> species = new java.util.LinkedHashMap<>(), genera = new java.util.LinkedHashMap<>();

        public void add(String genus, String speciesName, String subspecies, float lon, float lat) {
            String g = new Formatter().capitalizeFirstLetter(genus);
            String name = g + " " + speciesName + (subspecies != null ? " " + subspecies : "");
            String place = lon + "," + lat;
            species.computeIfAbsent(name, k -> new java.util.HashSet<>()).add(place);
            genera.computeIfAbsent(String.valueOf(g), k -> new java.util.HashSet<>()).add(place);
        }

        /**
         * The localities of the legend's grey line "other species (N)" (the names beyond its colours), each place
         * once (Brian Fisher, 23 Dec 2026, the audit rows: "Map legend, "other species": count a shared locality
         * once."; the page added up the numbers of those names, so a place two of them share counted twice).
         * dotNames: the name of each dot of the map, as the page gets them; colours: the colours of the legend
         * (MapMode.MAX_COLOURED_SPECIES). The names with a colour of their own are chosen as the page's script
         * chooses them (web/maps/sdk/drawMap.js, speciesColours): with more names than colours, the colours less
         * one go to the names with most dots, then by name. -1: every name has a colour, there is no grey line.
         */
        public int otherLocalities(java.util.List<String> dotNames, String legendBy, int colours) {
            boolean byGenus = "genus".equals(legendBy);
            java.util.Map<String, Integer> dots = new java.util.HashMap<>();
            if (dotNames != null) for (String name : dotNames) {
                String key = name == null ? "" : name.trim();
                if (key.equals("null") || key.equals("undefined")) key = "";
                if (byGenus) key = key.split(" ")[0];
                dots.merge(key.isEmpty() ? "(no name)" : key, 1, Integer::sum);
            }
            if (dots.size() <= colours) return -1;
            java.util.List<String> order = new ArrayList<>(dots.keySet());
            order.sort((a, b) -> dots.get(a).intValue() != dots.get(b).intValue() ? dots.get(b) - dots.get(a) : a.compareTo(b));
            java.util.Set<String> own = new java.util.HashSet<>(order.subList(0, Math.max(0, colours - 1)));
            java.util.Set<String> places = new java.util.HashSet<>();
            for (java.util.Map.Entry<String, java.util.Set<String>> e : (byGenus ? genera : species).entrySet())
                if (!own.contains(e.getKey().trim())) places.addAll(e.getValue());
            return places.size();
        }

        /** Name to its localities with coordinates, in the order first read; legendBy "genus": by genus. */
        public java.util.Map<String, Integer> counts(String legendBy) {
            java.util.Map<String, Integer> out = new java.util.LinkedHashMap<>();
            for (java.util.Map.Entry<String, java.util.Set<String>> e : ("genus".equals(legendBy) ? genera : species).entrySet()) out.put(e.getKey(), e.getValue().size());
            return out;
        }
    }
    public static final int SPECIMEN_LIST_MAX_POINTS = 8000;   // maps of a list of specimens (search results)
    public static int MAXMAPPOINTS = 5000;  // was safely 1000, but we miss some results from madagasy.  Then was 5000

    // Now it is set to allow all again... will we find memory problems?
    public String getTaxonName() {
        return taxonName;
    }

    public String getLocalityCode() {
        return localityCode;
    }

    public String getCollectionCode() {
        return collectionCode;
    }

    private Date cached;

    private static final Log s_log = LogFactory.getLog(Map.class);


    public Map() {
        super();
        if (AntwebProps.isDevOrStageMode()) MAXMAPPOINTS = 50000;
    }

    public Map(Taxon taxon, Connection connection) {
        this(taxon, ProjectMgr.getProject(Project.ALLANTWEBANTS), connection, MAXMAPPOINTS, false);
    }

    public Map(Taxon taxon, LocalityOverview overview, Connection connection) {
        this(taxon, overview, connection, MAXMAPPOINTS, false);
    }

    public Map(Taxon taxon, LocalityOverview overview, Connection connection, boolean geolocaleFocus) {
        // geolocaleFocus passed all the way from the client. By default we show all specimens of a taxa in a geolocale.
        this(taxon, overview, connection, MAXMAPPOINTS, geolocaleFocus);
    }

    public Map(Taxon taxon, LocalityOverview overview, Connection connection, int maxMapPoints) {
        this(taxon, overview, connection, maxMapPoints, false);
    }

    // The enlarged map of a genus (Brian Fisher, 24 Dec 2026, D-655: "use the same rule as the search map, the split
    // dot"): a dot per species at each locality, as the map of a search has, so maps/sdk/drawMap.js splits the dots of
    // the localities that species share. The other maps of a taxon have one dot per locality.
    private boolean dotPerName = false;

    /** The enlarged map of a taxon (BigMapAction): of a genus with a dot per species at each locality, else as Map(taxon, ...). */
    public static Map enlarged(Taxon taxon, LocalityOverview overview, Connection connection, boolean geolocaleFocus) {
        return new Map(taxon, overview, connection, MAXMAPPOINTS, geolocaleFocus, taxon.isGenusRank());
    }

    private Map(Taxon taxon, LocalityOverview overview, Connection connection, int maxMapPoints, boolean geolocaleFocus) {
        this(taxon, overview, connection, maxMapPoints, geolocaleFocus, false);
    }

    private Map(Taxon taxon, LocalityOverview overview, Connection connection, int maxMapPoints, boolean geolocaleFocus, boolean dotPerName) {
        // taxon or specimen

        this.dotPerName = dotPerName;
        setPoints(taxon, overview, connection, maxMapPoints, geolocaleFocus);
        legendBy = TaxonPages.mapLegendBy(taxon.getRank());

        //long thisTime = new GregorianCalendar().getTimeInMillis();
        long thisRand = new Random().nextLong();

        taxonName = taxon.getPrettyName();

        setMapName("map" + thisRand);
        setGoogleMapFunction();
        if (maxMapPoints > 1 && hasPoints()) {
            String fromWhere = taxonSpecimensFromWhere(taxon, overview, geolocaleFocus);
            if (fromWhere != null) addMarks(MapMarks.read(connection, fromWhere.replace(SpecimenDb.getFlagCriteria(), SpecimenDb.getFlagCriteria(SpecimenDb.FLAG_INCLUDE))));
        }
    }

    /** Marks red-flagged specimens and possible outliers on this map (MapMarks; Brian Fisher, 27 Dec 2026, D-718): after
     *  its function, so the map's own dots, counts and legend stay as they are. A map without a dot has none. */
    public Map addMarks(java.util.List<MapMarks.Mark> marks) {
        if (googleMapFunction != null && !googleMapFunction.isEmpty()) googleMapFunction += MapMarks.js(getMapName(), marks);
        return this;
    }

    public Map(Locality locality) {
        super();

        isLocality = true;
        setPoints(locality);

        locality.setMap(this);

        //long thisTime = new GregorianCalendar().getTimeInMillis();
        long thisRand = new Random().nextLong();

        setMapName("map" + thisRand);
        //A.log("Map(Locality) name is " + getMapName() + " for map:" + this);
        setGoogleMapFunction();
    }

    public Map(Collection collection) {
        super();

        isCollection = true;
        setPoints(collection);

        collection.setMap(this);

        //long thisTime = new GregorianCalendar().getTimeInMillis();
        long thisRand = new Random().nextLong();

        setMapName("map" + thisRand);
        //s_log.warn("Map(Locality) name is " + getMapName() + " for map:" + this);
        setGoogleMapFunction();
    }

    public Map(ArrayList<String> specimens, Connection connection) {
        super();
        setChosenList(specimens);
        if (specimens != null && specimens.size() > 0) {
            long thisTime = new GregorianCalendar().getTimeInMillis();
            setMapName("map" + thisTime);

            setPoints(specimens, connection);
            setGoogleMapFunction();
            if (hasPoints() && specimens.size() <= MapMarks.MAX) {
                StringBuilder codes = new StringBuilder();
                for (String code : specimens) codes.append(codes.length() == 0 ? "" : ", ").append(DBUtil.sqlLiteral(code));
                addMarks(MapMarks.read(connection, " from specimen as sp where sp.code in (" + codes + ")"));
            }
        }
    }

    public Map(ArrayList<String> specimens, boolean mapLocalities, int searchResultsSize, int localitySize, String info, Connection connection) {
        this(specimens, mapLocalities, searchResultsSize, localitySize, info, SpecimenDb.FLAG_EXCLUDE, connection);
    }

    /**
     * The red flag option of a map of chosen specimens: "exclude" for every stored map (places, museums, groups) and
     * every list, so a red-flagged specimen is never a dot there. The map of a search follows the search's own
     * option (Brian Fisher, 23 Dec 2026; search.AdvancedSearch.redFlagOptionUsed): a search that shows red-flagged
     * specimens maps them, each popup marked "Red-flagged" (pointDetails).
     */
    private String redFlagOption = SpecimenDb.FLAG_EXCLUDE;

    public Map(ArrayList<String> specimens, boolean mapLocalities, int searchResultsSize, int localitySize, String info, String redFlagOption, Connection connection) {
        super();
        this.redFlagOption = redFlagOption;
        setChosenList(specimens);
        // This is not the same as a Map(Locality). These are specimen codes but one for each locality to be mapped.
        setIsMapLocalities(mapLocalities);
        setInfo(info);
        if (specimens != null && specimens.size() > 0) {
            long thisTime = new GregorianCalendar().getTimeInMillis();

            setMapName("map" + thisTime);

            setPoints(specimens, searchResultsSize, localitySize, connection);
            setGoogleMapFunction();
        }
    }

    public String getStaticMapParams() {
        return staticMapParams;
    }

    public void setStaticMapParams(String staticMapParams) {
        this.staticMapParams = staticMapParams;
    }

    public void setStaticMapParams(Taxon taxon, Overview overview) {
        ArrayList<String> terms = new ArrayList<>();

        this.staticMapParams = "";

        if (Utility.notBlank(taxon.getSubfamily())) {
            terms.add("subfamily%3d%27" + taxon.getSubfamily() + "%27");
        }

        if (Utility.notBlank(taxon.getGenus())) {
            terms.add("genus%3d%27" + taxon.getGenus() + "%27");
        }

        if (Utility.notBlank(taxon.getSpecies())) {
            terms.add("species%3d%27" + taxon.getSpecies() + "%27");
        }

        if (Utility.notBlank(taxon.getSubspecies())) {
            terms.add("subspecies%3d%27" + taxon.getSubspecies() + "%27");
        }

        if (Utility.notBlank(overview.toString()) && !overview.equals(Project.WORLDANTS)) {
            //String term = "project+like+%27%25" + project + "%25%27";
            String term = "project+like+%27%25" + overview + "%25%27";
            terms.add(term);
            s_log.warn("setStaticMapParams() CORRECT? overview:" + overview + " terms:" + terms);
        }

        String andedTerms = Utility.andify(terms);
        andedTerms = andedTerms.replaceAll(" ", "+");

        //A.log("setStaticMapParams() taxonName:" + taxon.getTaxonName() + " + andedTerms:" + andedTerms);
        setStaticMapParams(andedTerms);
    }

    public boolean hasPoints() {
        return getPoints() != null && getPoints().size() > 0;
    }

    public ArrayList<Coordinate> getPoints() {
        return points;
    }

    public void setPoints(ArrayList<Coordinate> points) {
        this.points = points;
    }

    // MarkMap
    public void setPoints(Collection collection) {
        this.points = new ArrayList<>();
        Locality loc = collection.getLocality();
        if (loc == null) {
            //s_log.warn("setPoints() loc is null for collection:" + collection);
            return;
        }
        float thisLon = loc.getDecimalLongitude();
        float thisLat = loc.getDecimalLatitude();
        if (thisLon != 0.0 && thisLat != 0.0) {
            points.add(new Coordinate(thisLon, thisLat));
            //s_log.warn("setPoints(locality) lon:" + thisLon + " lat:" + thisLat);
        } else {
            //s_log.warn("setPoints(locality) no points");
        }
        collectionCode = collection.getCode();  // What?
    }

    // MarkMap
    public void setPoints(Locality locality) {
        this.points = new ArrayList<>();

        float thisLon = locality.getDecimalLongitude();
        float thisLat = locality.getDecimalLatitude();
        if (thisLon != 0.0 && thisLat != 0.0) {
            points.add(new Coordinate(thisLon, thisLat));
            //s_log.warn("setPoints(locality) lon:" + thisLon + " lat:" + thisLat);
        } else {
            //s_log.warn("setPoints(locality) no points");
        }
        localityCode = locality.getLocalityCode();
        localityName = locality.getLocalityName();
        //A.log("setPoints(localityName) locality:" + localityName);
    }


    private static boolean flip = false;

    private boolean isFlip() {
        flip = !flip;
        return flip;
    }

    public void setPoints(ArrayList<String> specimens, Connection connection) {
        // usually the specimenCount is the same size as specimens.size(), but not in the case of locality mapping.
        setPoints(specimens, specimens.size(), 0, connection);
    }

    public void setPoints(ArrayList<String> specimens, int specimenCount, int localityCount, Connection connection) {

        this.points = new ArrayList<>();
        if (specimens.size() > 0) {
            String firstClause = SpecimenDb.getFlagCriteria(redFlagOption);
            if (specimens.size() == 1) firstClause = " 1 = 1 ";
            // a map that shows red-flagged specimens marks their popups (one line of detail a dot)
            boolean markRedFlagged = !SpecimenDb.FLAG_EXCLUDE.equals(redFlagOption) && !isMapLocalities();
            ArrayList<String> redFlagDetails = new ArrayList<>();
            boolean anyRedFlagged = false;
            String theQuery = "select decimal_latitude, decimal_longitude, code, country, adm1, taxon_name, genus, species, subspecies, localityname, localitycode, flag" 
              + " from specimen where " + firstClause;

            if (AntwebProps.isDevMode()) {
                StatusSet statusSet = new StatusSet(StatusSet.VALID_EXTANT);
                String statusCriteria = statusSet.getCriteria("specimen");
                //A.log("setPoints() A statusCriteria:"+statusCriteria);
               // Do we like this? Want to add to theQuery?
            }

            theQuery += " and code in ";
            
            //A.log("setPoints(ArrayList<String> specimens 1");            
            
            String thisSpec;
            
            theQuery += "(";
            
            int i = 0;
            for (String specimen : specimens) {
                if (i >= 1) theQuery += ",";
                i = i + 1;
                theQuery += DBUtil.sqlLiteral(specimen);   // quoted and escaped (2026-10-29): was pasted in raw
            }
            theQuery += ")";
            theQuery += " order by species";
            
            // The cap of a specimen-list map, kept here (2026-10-29): it was written into the shared MAXMAPPOINTS,
            // so every taxon map made afterwards had a different cap (8000 instead of 5000) until restart.
            final int maxPoints = SPECIMEN_LIST_MAX_POINTS;
            //MAXMAPPOINTS = 10000;
            
			//MAXMAPPOINTS = 50000;
			//MAXMAPPOINTS = 25000;
  
            //A.log("setPoints() maxMapPoints:" + MAXMAPPOINTS);
            
			Statement stmt = null;
			ResultSet rset = null;
			try {
				stmt = DBUtil.getStatement(connection, "Map.setPoints(specimens)");
				rset = stmt.executeQuery(theQuery);            
                float thisLat, thisLon;
                //String thisGenus, thisSpecies, thisSubspecies, thisCode, thisName;
                Specimen specimen;
                String key;
                HashMap<String, Integer> tracker = new HashMap<>();
                int nonUniqueLocalities = 0;
                int keyCount = 0;
                int pointCount = 0;
                int totalPointCount = 0;  // for if we exceed MAXMAPPOINTS
                int chosenListSize = 0;
                boolean isDiscard = false;

                while (rset.next()) {
                    ++chosenListSize;
                    if (pointCount >= maxPoints) isDiscard = true;  // to avoid java.lang.OutOfMemoryError: Java heap space

                    thisLat = rset.getFloat("decimal_latitude");
                    thisLon = rset.getFloat("decimal_longitude");
                    String taxonName = rset.getString("taxon_name");
                    
                    if (thisLon != 0.0 && thisLat != 0.0) {
                        key = taxonName + ":" + thisLon + ":" + thisLat;
                        // a red-flagged specimen a search shows has a dot of its own, so its popup can say so even
                        // where a specimen of the same name without a flag was collected at the same place
                        String pointFlag = rset.getString("flag");
                        boolean pointRedFlagged = pointFlag != null && "red".equalsIgnoreCase(pointFlag.trim());
                        if (markRedFlagged && pointRedFlagged) key += ":red-flagged";
                        
						String adm1 = rset.getString("adm1");
						//if ("Minnesota".equals(adm1)) A.slog("setPoints() adm1:" + adm1);
												
                        if (tracker.containsKey(key)) {
                            keyCount = tracker.get(key);
                            ++keyCount;
                            tracker.put(key, keyCount);
                            ++nonUniqueLocalities;
                            
                            //Uncomment the s_log to see a list of the nonUniqueLocalities... 
                            //Maybe modify ObjectMapsDb.genMuseumObjectMap(Museum museum) so you can tell which are for which musuem.
                            //s_log.warn("setPoints() tracker added key: " + key + " keyCount:" + keyCount);
                            // build a query like: select museum, taxon_name, localitycode, decimal_longitude, decimal_latitude from specimen where taxon_name = "formicinaepolyrhachis schistacea" and decimal_longitude = "39.82587" order by decimal_longitude;
                            // to see the offending records.
                        } else {
                            specimen = new Specimen();
                            specimen.setCode(rset.getString("code"));
                            specimen.setName(taxonName);
                            specimen.setGenus(rset.getString("genus"));
                            specimen.setSpecies(rset.getString("species"));
                            specimen.setSubspecies(rset.getString("subspecies"));
                            String localityCode = rset.getString("localitycode");
                            String localityName = rset.getString("localityname");    
                            if (localityCode != null) specimen.setLocalityCode(HttpUtil.encode(localityCode));
                            if (localityName != null) specimen.setLocalityName(HttpUtil.encode(localityName));
                                                    
                            tracker.put(key, 1);
                            //A.log("setPoints(ArrayList<String> specimens coord:" + coord); // isDiscard:" + isDiscard);
                            if (!isDiscard) {
                              Coordinate coord = new Coordinate(thisLon, thisLat);
                              points.add(coord);
                              ++pointCount;
                              ++totalPointCount;
                              mapSpecimens.add(specimen);
                              redFlagDetails.add(pointRedFlagged ? org.calacademy.antweb.search.ResultCounts.RED_FLAGGED : "");
                              if (pointRedFlagged) anyRedFlagged = true;
                            } else {
                              ++totalPointCount;
                            }
                        }
                    }
                }

                if (markRedFlagged && anyRedFlagged) pointDetails = redFlagDetails;

                boolean debugMap = false;
                //debugMap = (pointCount != localityCount) || tracker.size() > 0;
                if (debugMap) A.slog("setPoints(ArrayList<Specimens>, Connection) "
                  + " specimenCount:" + specimenCount + " chosenSpecimens:" + specimens.size()
                  + " chosenListSize:" + chosenListSize + " pointCount:" + pointCount + " localityCount:" + localityCount + " keyCount:" + keyCount); // + " theQuery:" + theQuery);

                // in plain words (2026-12-21; it read "Specimens:1033 Localities:239 Unique Mappable:228")
                // the numbers of the line, for the count line of a search's map (search.ResultCounts.map, 22 Dec 2026)
                listStats = new int[] {specimenCount, localityCount, pointCount, totalPointCount};
                if (specimenCount > 1)  // Looks silly to report 1 specimen, 1 point
                    setSubtitle(statsLine(specimenCount, localityCount, pointCount, totalPointCount, maxPoints));
				addToInfo(" chosenListSize:" + chosenListSize);
                addToInfo(" mapPoints:" + pointCount);
                addToInfo(" totalPointCount:" + totalPointCount);
                if (nonUniqueLocalities > 0) addToInfo(" nonUniqueLocalities:" + nonUniqueLocalities);
            } catch (SQLException e) {
                s_log.warn("setPoints(ArrayList<Specimen>, Connection) in Map: e:" + e);
                //org.calacademy.antweb.util.AntwebUtil.logStackTrace(e);
            } finally {
                DBUtil.close(stmt, rset, this, "Map.setPoints(specimens)");
            }
        }
    }

    public static String reportStats() {
      return "nfSM:" + nonFucusedSubfamilyMaps + " aNfSM:" + adm1NonFucusedSubfamilyMaps;
    }
    public static int nonFucusedSubfamilyMaps = 0;
    public static int adm1NonFucusedSubfamilyMaps = 0;

    private void setPoints(Taxon taxon, LocalityOverview overview, Connection connection, int maxMapPoints, boolean geolocaleFocus) {
        
        boolean persist = taxon.isSubfamilyRank() && !geolocaleFocus; // or genus?
        if (persist) {
          ++nonFucusedSubfamilyMaps;
          // Oops, not so easy to persist a map, is it?
          // We could persist these maps and fetch them without calculation. 
        }
        if (taxon.isSubfamilyRank() && !geolocaleFocus && overview instanceof Adm1) {
          ++adm1NonFucusedSubfamilyMaps;
          // We could choose to not display these. Would do so in the BrowseAction class.
        }

        // maxMapPoints of 1 (or less; no caller passes less) asks only whether a map should exist: one record.
        // A larger value is the most points drawn (never more than MAXMAPPOINTS), sampled evenly (MapSample).

        //A.log("setPoints() taxon:" + taxon + " localityOverview:" + overview + " maxMapPoints:" + maxMapPoints + " geolocaleFocus:" + geolocaleFocus);
     
        String fromWhere = taxonSpecimensFromWhere(taxon, overview, geolocaleFocus);
        if (fromWhere == null) return;
        String name = overview.getName();

        // The locality name, country and collection date travel with each point for its popup (2026-12-21); same
        // query, three more columns. No ORDER BY: the sample below is taken evenly whatever the order of the rows
        // (until 2026-12-21 "order by SECOND(sp.created)" and the first MAXMAPPOINTS localities, which left whole
        // continents empty on the map of a large subfamily).
        String query = "select sp.decimal_longitude, sp.decimal_latitude, sp.code, sp.taxon_name, sp.genus, sp.species, sp.subspecies, localitycode"
          + ", sp.localityname, sp.country, sp.datecollectedstart" + fromWhere;

        // a value of 1 asks only whether a map should exist: stop at the first point
        boolean existenceOnly = maxMapPoints <= 1;
        int cap = Math.min(Math.max(1, maxMapPoints), MAXMAPPOINTS);

        Statement stmt = null;
        ResultSet rset = null;
        try {
            stmt = DBUtil.getStatement(connection, "Map.setPoints(taxon)");
            rset = stmt.executeQuery(query);
            MapSample<ArrayList<String[]>> sample = new MapSample<>(cap);
            java.util.HashSet<String> unmappableLocalities = new java.util.HashSet<>();
            LegendCounts counted = new LegendCounts();
            legendCounts = counted;
            int counter = 0;
            while (rset.next()) {
                ++counter;
                float lon = rset.getFloat("decimal_longitude");
                float lat = rset.getFloat("decimal_latitude");
                if (lon != 0.0 && lat != 0.0) {
                    // the legend's numbers: every name counts its own places, also where another name's specimen
                    // was read first and is the dot (LegendCounts)
                    if (!existenceOnly) counted.add(rset.getString("genus"), rset.getString("species"), rset.getString("subspecies"), lon, lat);
                    // one point per pair of coordinates, the first row read there; on the enlarged map of a genus
                    // one per species there (dotPerName), for the localities the sample keeps
                    ArrayList<String[]> here = sample.item(lon, lat);
                    if (here == null ? sample.contains(lon, lat)
                        : !dotPerName || hasName(here, rset.getString("species"), rset.getString("subspecies"))) continue;
                    String[] row = new String[] { String.valueOf(lon), String.valueOf(lat), rset.getString("code"), rset.getString("genus")
                        , rset.getString("species"), rset.getString("subspecies")
                        , TaxonPages.pointDetail(rset.getString("localityname"), rset.getString("country"), rset.getString("datecollectedstart")) };
                    if (here != null) { here.add(row); continue; }
                    here = new ArrayList<>(1);
                    here.add(row);
                    sample.offer(lon, lat, here);
                    if (existenceOnly) break;
                } else {
                    unmappableLocalities.add(rset.getString("localitycode"));
                }
            }

            pointDetails = new ArrayList<>();
            java.util.List<ArrayList<String[]>> places = sample.items();
            for (ArrayList<String[]> place : places) for (String[] row : place) {
                points.add(new Coordinate(Float.parseFloat(row[0]), Float.parseFloat(row[1])));
                Specimen spec = new Specimen();
                spec.setCode(row[2]);
                spec.setGenus(row[3]);
                spec.setSpecies(row[4]);
                spec.setSubspecies(row[5]);
                mapSpecimens.add(spec);
                pointDetails.add(row[6]);
            }

            // Taxon maps do not have a title
            int localityCount = sample.distinct() + unmappableLocalities.size();
            setSubtitle(TaxonPages.mapSummary(counter, localityCount, places.size(), sample.isCapped()));

            setInfo("Specimen:" + counter + " localities:" + localityCount + " distinctMappableCount:" + sample.distinct() + " distinctUnmappableCount:" + unmappableLocalities.size() + " " + reportStats());
        } catch (SQLException e) {
            s_log.error("setPoints(5) e:" + e + " taxon:" + taxon + " name:" + name + " query:" + query);
        } finally {
            DBUtil.close(stmt, rset, this, "Map.setPoints(taxon)");
        }
    }

    // A row of this species (and subspecies) among the rows kept for a locality (setPoints; row[4], row[5]).
    private static boolean hasName(java.util.List<String[]> rows, String species, String subspecies) {
        for (String[] row : rows) if (java.util.Objects.equals(row[4], species) && java.util.Objects.equals(row[5], subspecies)) return true;
        return false;
    }

    /**
     * True when the taxon has a specimen with coordinates in the place: one row read (limit 1), for the Map tab of
     * taxon pages that do not draw the map themselves (2026-12-21). False when the map cannot be made (the family).
     */
    public static boolean hasGeoreferenced(Taxon taxon, LocalityOverview overview, Connection connection) throws SQLException {
        String fromWhere = taxonSpecimensFromWhere(taxon, overview, false);
        if (fromWhere == null) return false;
        Statement stmt = null;
        ResultSet rset = null;
        try {
            stmt = DBUtil.getStatement(connection, "Map.hasGeoreferenced()");
            rset = stmt.executeQuery("select 1" + fromWhere + " and sp.decimal_latitude != 0 and sp.decimal_longitude != 0 limit 1");
            return rset.next();
        } finally {
            DBUtil.close(stmt, rset, "Map", "Map.hasGeoreferenced()");
        }
    }

    /**
     * " from specimen as sp ... where ..." for the specimens of a taxon in a place (the map's points), or null when
     * the taxon cannot be mapped (no overview, or nothing narrower than the family).
     */
    static String taxonSpecimensFromWhere(Taxon taxon, LocalityOverview overview, boolean geolocaleFocus) {
        if (overview == null) {
          s_log.info("setPoints() overview:null");
          return null;
        }
        if (taxon == null) {
          s_log.info("setPoints(taxon, project, connection, maxMapPoints) taxon is null.  WSS");
          return null;
        }

        String name = overview.getName();

        //A.log("setPoints(taxon, localityOverview, connection) taxon:" + taxon + " overview:" + overview);
 
        String query;
        ArrayList<String> terms = new ArrayList<>();

        String locality;

        boolean useProject = overview instanceof Project;
        if (name.equals(Project.WORLDANTS) || name.equals("ALLANTWEBANTS") || "null".equals(name)) useProject = false;
        // geolocaleFocus is passed all the way from the web page to indicate query restiction and resulting zoom.
        boolean useGeolocale = geolocaleFocus && overview instanceof Geolocale;

        // Antarctica overview.getClass = org.calacademy.antweb.geolocale.Country

        //A.log("setPoints(5) useGeolocale:" + useGeolocale + " geolocaleFocus:" + geolocaleFocus + " overview:" + overview + " instance:" + (overview instanceof Geolocale));
        boolean useBioregion = overview instanceof Bioregion;

        if (!useProject && !useGeolocale && !useBioregion && Utility.isBlank(taxon.getGenus())) {
            A.log("setPoints(5) Insufficient Criteria");
            return null;
        }

        query = " from specimen as sp";

        if (useProject) {
            query += ", proj_taxon";
        }
        //if (useGeolocale) query += ", geolocale_taxon";
        
        query += " where " + SpecimenDb.getFlagCriteria();
        if (useProject) {
            query += " and proj_taxon.taxon_name = sp.taxon_name";
        }
        //if (useGeolocale) query += " and geolocale_taxon.taxon_name = sp.taxon_name";

        if (Utility.notBlank(taxon.getSubfamily())) {
          terms.add("sp.subfamily= '" + AntFormatter.escapeQuotes(taxon.getSubfamily()) + "'");
        }
        if (Utility.notBlank(taxon.getGenus())) {
          terms.add("sp.genus= '" + AntFormatter.escapeQuotes(taxon.getGenus())  + "'");
        }
        if (Utility.notBlank(taxon.getSpecies())) {
          terms.add("sp.species= '" + AntFormatter.escapeQuotes(taxon.getSpecies())  + "'");
        }
        if (Utility.notBlank(taxon.getSubspecies())) {
          terms.add("sp.subspecies= '" + AntFormatter.escapeQuotes(taxon.getSubspecies())  + "'");
        }

        if (terms.size() == 0) {
          return null;
        }
        //terms.add("sp.decimal_longitude is not null");
        //terms.add("sp.decimal_latitude is not null");

        if (useBioregion) {
            terms.add("sp.bioregion = " + DBUtil.sqlLiteral(name));
        }

        if (useProject) {
          locality = overview.getLocality();
          if (locality != null && locality.length() > 0 && !locality.equals("null"))  {
            terms.add("sp." + locality);
          }    
          terms.add("proj_taxon.project_name = " + DBUtil.sqlLiteral(name));
        }

        if (useGeolocale) {
          //terms.add("geolocale_taxon.geolocale_id = " + ((Geolocale) overview).getId());
          if (overview instanceof Country) {
            terms.add("sp.country = " + DBUtil.sqlLiteral(overview.getName()));
          }
          if (overview instanceof Adm1) {
            terms.add("sp.country = " + DBUtil.sqlQuote(((Adm1) overview).getParent()));
            terms.add("sp.adm1 = " + DBUtil.sqlLiteral(overview.getName()));
          }
        }

        /*
        if (AntwebProps.isDevMode()) {  // if statusSet != null
            //StatusSet statusSet = new StatusSet(StatusSet.VALID_EXTANT);
            StatusSet statusSet = new StatusSet(StatusSet.VALID_WITH_FOSSIL);
            String statusCriteria = statusSet.getCriteria("sp");
            //A.log("setPoints() B statusCriteria:" + statusCriteria);

            terms.add(statusCriteria);
        }
*/

        query += " and " + Utility.andify(terms);
        return query;
    }
 
    public String getGoogleMapFunction() {
        return googleMapFunction;
    }
    public void setGoogleMapFunction(String googleMapFunction) {
        //A.log("setGoogleMapFunction() function:" + googleMapFunction);
        this.googleMapFunction = googleMapFunction;
    }
    
    /**
     * Creates a function string to execute in JavaScript
     * The googleMapFunction to set.
     */
    public void setGoogleMapFunction() {
         
        //A.log("setGoogleMapFunction() points:" + points);
        //	AntwebUtil.infoStackTrace();
        
        StringBuffer theString;
        String googleString = null;
        if (getPoints() != null && getPoints().size() > 0) {
          //ArrayList clearPoints = clearZeros(getPoints());
          String latArray = getJavaScriptArray(getPoints(),"lat");
          String lonArray = getJavaScriptArray(getPoints(),"lon");
          if (latArray != null && lonArray != null) {
            
              theString = new StringBuffer();

              if (isLocality) {
                theString.append("drawGoogleMapLocality(");
              } else if (isCollection) {
                theString.append("drawGoogleMapCollection(");      
              } else if (isMapLocalities()) {
                theString.append("drawGoogleMapLocalities(");      
              } else {                
                theString.append("drawGoogleMapSpecimens(");
              }
              
              if (getPoints().size() > 1) {
                theString.append("'small', ");
                theString.append("'" + getMapName() + "',");
                theString.append(latArray);
                theString.append(",");
                theString.append(lonArray);
              } else {
                // If it is a single point, as would be a locality or collection.
                theString.append("'small', ");
                theString.append("'" + getMapName() + "',");
                theString.append(getPoints().get(0).getLat());
                theString.append(",");
                theString.append(getPoints().get(0).getLon());
              }
              theString.append(",");
//A.log("setGoogleMapFunction() isLocality:" + isLocality + " isCollection:" + isCollection + " isMapLocality:" + isMapLocalities());
//if (AntwebProps.isDevMode()) AntwebUtil.logStackTrace();
 
              // Locality names and codes and collection codes are sent form-encoded (HttpUtil.encode), as they
              // always were and as the maps stored in object_map hold them; drawMap.js decodes them once
              // before showing them and building the popup link (2026-10-22: the popups showed
              // "West+Bengal%2C+India" and linked locality.do?code=loc22.8%252C88.3). Missing values are ''.
              if (isLocality) {
                  theString.append("new Array(" + jsString(formEncode(localityName)) + "),new Array(" + jsString(formEncode(localityCode)) + ")");
              } else if (isCollection) {
                  theString.append("new Array(" + jsString(formEncode(collectionCode)) + ")");
              } else if (isMapLocalities()) {
                //A.slog("localityNames:" + getJavaScriptSpecimenArray(getMapSpecimens(), "localityname"));
                  theString.append(getJavaScriptSpecimenArray(getMapSpecimens(), "localityname"));
                  theString.append(",");
                //A.slog("localityCodes:" + getJavaScriptSpecimenArray(getMapSpecimens(), "localitycode"));
                  theString.append(getJavaScriptSpecimenArray(getMapSpecimens(), "localitycode"));
              } else { // specimens
                  theString.append(getJavaScriptSpecimenArray(getMapSpecimens(), "name"));
                  theString.append(",");
                  theString.append(getJavaScriptSpecimenArray(getMapSpecimens(), "code"));
                  theString.append(",");
                  theString.append(getJavaScriptSpecimenArray(getMapSpecimens(), "images"));
              }
              theString.append(", '" + AntwebProps.getDomainApp() + "/'");
              // a map of localities of a search: the counts of each locality's popup (2026-12-21)
              if (isMapLocalities() && !isLocality && !isCollection && localityCounts != null) theString.append(localityCountArrays());
              // a taxon map: a line of detail for each popup, and what its legend lists (genera on a subfamily's map)
              if (pointDetails != null && legendBy != null && !isLocality && !isCollection && !isMapLocalities()) {
                  theString.append(", ").append(jsStringArray(pointDetails)).append(", ").append(jsString(legendBy));
                  // the localities of each name of the legend, counted from every specimen (LegendCounts): the page
                  // has one dot per locality and cannot count them from its dots
                  if (legendCounts != null) {
                      java.util.Map<String, Integer> byName = legendCounts.counts(legendBy);
                      java.util.List<String> numbers = new ArrayList<>();
                      for (Integer n : byName.values()) numbers.add(String.valueOf(n));
                      theString.append(", ").append(jsStringArray(new ArrayList<>(byName.keySet()))).append(", new Array(").append(String.join(",", numbers)).append(")");
                      // and the localities of the grey line "other species (N)", each place once (-1: no such line)
                      java.util.List<String> dotNames = new ArrayList<>();
                      for (Specimen dot : getMapSpecimens()) dotNames.add(specimenName(dot));
                      theString.append(", ").append(legendCounts.otherLocalities(dotNames, legendBy, org.calacademy.antweb.search.MapMode.MAX_COLOURED_SPECIES));
                      if (dotPerName) theString.append(", true");
                  }
              } else if (pointDetails != null && !isLocality && !isCollection && !isMapLocalities()) {
                  // the map of a search that shows red-flagged specimens: the detail line of each popup, no legend choice
                  theString.append(", ").append(jsStringArray(pointDetails));
              }

              theString.append(");");

              googleString = theString.toString();
          }
        } else {
          // AntwebUtil.logStackTrace();
          A.log("Map.setGoogleMapFunction() no points found. localityCode:" + localityCode  + " collectionCode:" + collectionCode);
        }

        //String googleStringSnippet = "";
        //if (googleString != null) googleStringSnippet = googleString.substring(0, 100);
        //A.log("setGoogleMapFunction() googleStringSnippet:" + googleStringSnippet + "... locality:" + isLocality + " collection:" + isCollection + " points:" + getPoints().size());

        //A.log("setGoogleMapFunction() points.size:" + getPoints().size() + " locality:" + isLocality + " function:" + googleString);
        //A.slog("setGoogleMapFunction() points.size:" + getPoints().size());

        setGoogleMapFunction(googleString);
    }

//private static String s_googleString;

    public String getJavaScriptArray(ArrayList<Coordinate> points, String coord) {
        
        StringBuffer theArrayString = new StringBuffer();
        boolean foundPoint = false;
        theArrayString.append("new Array(");
        
//        Iterator theIter = points.iterator();
        //Coordinate thisCoord;
        float thisFloat;
        
//        while (theIter.hasNext()) {
        for (Coordinate coords : points) {
//            coords = (Coordinate) theIter.next();
            if (coord.equals("lat")) {    
                thisFloat = coords.getLat();
            } else {
                thisFloat = coords.getLon();
            }
            if (thisFloat != 0.0) {
                
                if (foundPoint) {
                    theArrayString.append(",");
                } else {
                    foundPoint = true;
                }
                theArrayString.append(Float.valueOf(thisFloat));
            }
        }

        theArrayString.append(")");
       // A.slog("getJavascriptArray() " + coord + ":" + points.size());
        
        if (foundPoint) {
            return theArrayString.toString();
        } else {
            return null;
        }
    }
    
    public String getJavaScriptSpecimenArray(ArrayList<Specimen> specimens, String field) {
        return javaScriptSpecimenArray(specimens, field);
    }

    /** The name of a specimen's dot, as the page gets it: "Mystrium rogeri", a subspecies with its third word. */
    static String specimenName(Specimen specimen) {
        String value = new Formatter().capitalizeFirstLetter(specimen.getGenus()) + " " + specimen.getSpecies();
        if (specimen.getSubspecies() != null) value += " " + specimen.getSubspecies();
        return value;
    }

    /** new Array('...','...') of one field of each specimen (static: tested without a server). */
    public static String javaScriptSpecimenArray(ArrayList<Specimen> specimens, String field) {
        
        StringBuffer theArrayString = new StringBuffer();
        boolean foundPoint = false;
        theArrayString.append("new Array(");
        
//        Iterator theIter = specimens.iterator();
//        Specimen thisSpecimen;
        String value="";
        Formatter format = new Formatter();
        SpecimenImage specImage;
//        while (theIter.hasNext()) {
        //int i = 0;
        for (Specimen specimen : specimens) {
//            thisSpecimen = (Specimen) theIter.next();
            //i = i + 1;
            value = ""; // not the previous specimen's value when this one has none
            switch (field) {
                case "name":
                    value = specimenName(specimen);
                    break;
                case "code":
                    value = specimen.getCode();
                    break;
                case "localitycode":
                    value = specimen.getLocalityCode();
                    break;
                case "localityname":
                    value = specimen.getLocalityName();
                    break;
                case "images":
                    if (specimen.getImages() != null) {
                        specImage = specimen.getImages().get("p1");
                        if (specImage != null) {
                            value = specImage.getLowres();
                        }
                    } else {
                        value = "";
                    }
                    break;
                default:
                    //i = i - 1; // because we didn't find something to add.
                    break;
            }
            if (foundPoint) {
                theArrayString.append(",");
            } else {
                foundPoint = true;
            }
            theArrayString.append(jsString(value));
        }

        theArrayString.append(")");
        
        if (foundPoint) {
            return theArrayString.toString();
        } else {
            return null;
        }
    }

    /** What the dots of a map of specimens are (a reviewer on staging, 23 Dec 2026: it said one dot per species at each
     *  locality, directly above the legend's line about split dots; since those, species that share a
     *  locality share one dot, split into their colours). maps/sdk/drawMap.js looks for these words in the count
     *  line and then leaves its own line about split dots out of the legend. */
    public static final String DOT_PER_LOCALITY = "One dot per locality, split where species share it.";

    /**
     * The line over the map of a list of specimens (a search, a museum, a group), in plain words (2026-12-21, Brian
     * Fisher): "1,033 specimens at 239 localities; 228 localities have coordinates" for a map of localities
     * (localityCount above 0), "412 specimens at 97 localities. One dot per locality, split where species share it." for a map
     * of specimens (wording review, 22 Dec 2026: one word, "localities", where it said points and places). When the map holds fewer than there are (its cap), it says how many of how many.
     */
    public static String statsLine(int specimenCount, int localityCount, int pointCount, int totalPointCount, int maxPoints) {
        String specimens = String.format(java.util.Locale.US, "%,d %s", specimenCount, specimenCount == 1 ? "specimen" : "specimens");
        boolean cut = totalPointCount > pointCount;
        if (localityCount > 0) {
            String at = specimens + String.format(java.util.Locale.US, " at %,d %s; ", localityCount, localityCount == 1 ? "locality" : "localities");
            if (cut) return at + String.format(java.util.Locale.US, "the map shows %,d of the %,d localities with coordinates", pointCount, totalPointCount)
                + String.format(java.util.Locale.US, " (the first %,d by species name; narrow the search to see the others)", pointCount);
            return at + String.format(java.util.Locale.US, "%,d %s", pointCount, pointCount == 1 ? "locality has coordinates" : "localities have coordinates");
        }
        String once = " " + DOT_PER_LOCALITY;
        // how the points shown were chosen (2026-12-21): the rows come by species name and the map stops at its cap
        if (cut) return specimens + String.format(java.util.Locale.US, "; the map shows %,d of %,d localities (the first %,d by species name).",
            pointCount, totalPointCount, pointCount) + once;
        return specimens + String.format(java.util.Locale.US, " at %,d %s.", pointCount, pointCount == 1 ? "locality" : "localities") + once;
    }

    /**
     * The line of a search's map leads with the number of species mapped (2026-12-22, Brian Fisher): "26 species:
     * 4,524 specimens at 401 localities; 373 localities have coordinates". "species" for a count; "names" only for
     * what the visitor ticked (ticked: "3 names: ...", wording review of 22 Dec 2026). Nothing counted, or no line:
     * the line as it is.
     */
    public static String namesLine(int count, boolean ticked, String line) {
        if (line == null || count <= 0) return line;
        String noun = !ticked ? "species" : count == 1 ? "name" : "names";
        return String.format(java.util.Locale.US, "%,d %s: ", count, noun) + line;
    }

    // A map of localities made from a search: per locality, the specimens and species of the search there, keyed by
    // the (lower case) code of the specimen that stands for the locality (MapResultsAction.localityCounts).
    private java.util.Map<String, int[]> localityCounts = null;

    /** Sets the counts shown in each locality's popup and writes the map function again with them. */
    public void setLocalityCounts(java.util.Map<String, int[]> counts) {
        this.localityCounts = counts;
        if (counts != null && isMapLocalities() && getPoints() != null && !getPoints().isEmpty()) setGoogleMapFunction();
    }

    // ",[3,1,...],[2,1,...]": the specimens and the species of the search at each point's locality.
    private String localityCountArrays() {
        StringBuilder specimens = new StringBuilder(), species = new StringBuilder();
        for (Specimen specimen : getMapSpecimens()) {
            String code = specimen.getCode() == null ? "" : specimen.getCode().toLowerCase();
            int[] n = localityCounts.get(code);
            if (specimens.length() > 0) { specimens.append(','); species.append(','); }
            specimens.append(n == null ? 0 : n[0]);
            species.append(n == null ? 0 : n[1]);
        }
        return ",[" + specimens + "],[" + species + "]";   // literals: new Array(3) would be three empty places
    }

    /** new Array('...','...') of plain strings, each a safe JavaScript string. */
    public static String jsStringArray(java.util.List<String> values) {
        StringBuilder sb = new StringBuilder("new Array(");
        for (int i = 0; i < values.size(); i++) {
            if (i > 0) sb.append(',');
            sb.append(jsString(values.get(i)));
        }
        return sb.append(')').toString();
    }

    /** Form-encoded (spaces as +), the way locality names and codes travel in the map data; null is "". */
    static String formEncode(String value) {
        if (value == null) return "";
        return HttpUtil.encode(value);
    }

    /**
     * A JavaScript string literal (single quotes) for the map function: quotes, backslashes, line breaks
     * and the characters that could end the script element are escaped. null is ''.
     */
    public static String jsString(String value) {
        if (value == null || "null".equals(value)) return "''";
        StringBuilder sb = new StringBuilder(value.length() + 2).append('\'');
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '\\': sb.append("\\\\"); break;
                case '\'': sb.append("\\'"); break;
                case '"': sb.append("\\\""); break;
                case '\n': sb.append("\\n"); break;
                case '\r': sb.append("\\r"); break;
                case '<': case '>': case '&': case '\u2028': case '\u2029':
                    sb.append(String.format("\\u%04x", (int) c)); break;
                default:
                    if (c < 0x20) sb.append(String.format("\\u%04x", (int) c));
                    else sb.append(c);
            }
        }
        return sb.append('\'').toString();
    }

    public String getMapName() {
        return mapName;
    }
    public void setMapName(String mapName) {
        this.mapName = mapName;
    }
    
    public boolean isLocality() {
      return isLocality;
    }

    public boolean isCollection() {
      return isCollection;
    }
    
    public int getPointCount() {
      return mapSpecimens.size();
    }
    
    public ArrayList<Specimen> getMapSpecimens() {
        return mapSpecimens;
    }
    public void setMapSpecimens(ArrayList<Specimen> mapSpecimens) {
        this.mapSpecimens = mapSpecimens;
    }


    public static void addToDisplayMapCount() {
      ++displayMapCount;
    }
    public static int getDisplayMapCount() {
      return displayMapCount;
    }

    public static void addToDisplayMapCount(String objectName) {
      if (objectName == null) return;
      displayMapHash.merge(objectName, 1, Integer::sum);
      //A.log("addToDisplayMapCount() count:" + count);    
    }
    public static String getDisplayMapHashCounts() {
      String counts = "";
      int i = 0;
      for (String key : displayMapHash.keySet()) {
        ++i;
        if (i > 1) counts += ", ";
        counts += key + ":" + displayMapHash.get(key);
      }
      s_log.debug("getDisplayMapHashCounts() counts:" + counts);
      return counts;
    }    

    
    // ---
    
    private String note;

    /** A line under the map's title, e.g. why it shows localities instead of specimens (2026-12-14); plain text. */
    public String getNote() {
        return note;
    }
    public void setNote(String note) {
        this.note = note;
    }

    public void setTitle(String title) {
      this.title = title;
    }
    public String getTitle() {
      return this.title;
    }

    // The numbers lines kept with a map (also in the stored object maps): of a specimen list, and of a taxon.
    private static final java.util.regex.Pattern LIST_SUBTITLE = java.util.regex.Pattern.compile(
        "Specimens:(\\d+)(?: Localities:(\\d+))? (Unique Mappable|Mapped):(\\d+)(?: \\(of (\\d+)\\))?( \\(maximum\\))?");
    private static final java.util.regex.Pattern TAXON_SUBTITLE = java.util.regex.Pattern.compile(
        "(\\d+) Specimens, (\\d+) Localities, (\\d+) Mappable( \\(maximum\\))?");

    /**
     * The numbers line of a large map as shown (2026-12-21): "5,007 specimens, 147 localities, 116 of them mappable"
     * for the kept "Specimens:5007 Localities:147 Unique Mappable:116", with a tooltip saying what mappable means.
     * The kept text is not changed (maps made earlier are read from the database); another text is shown as it is.
     */
    public static String subtitleHtml(String subtitle) {
        if (subtitle == null) return "";
        String specimens, localities, points, of = null;
        boolean mapped = false, maximum;
        java.util.regex.Matcher m = LIST_SUBTITLE.matcher(subtitle.trim());
        if (m.matches()) {
            specimens = m.group(1); localities = m.group(2); mapped = "Mapped".equals(m.group(3));
            points = m.group(4); of = m.group(5); maximum = m.group(6) != null;
        } else {
            m = TAXON_SUBTITLE.matcher(subtitle.trim());
            if (!m.matches()) return subtitle;
            specimens = m.group(1); localities = m.group(2); points = m.group(3); maximum = m.group(4) != null;
        }
        try {
            long specimenCount = Long.parseLong(specimens), pointCount = Long.parseLong(points);
            StringBuilder b = new StringBuilder();
            b.append(Formatter.commaFormat(specimenCount)).append(specimenCount == 1 ? " specimen" : " specimens");
            boolean ofThem = false;
            if (localities != null) {
                long localityCount = Long.parseLong(localities);
                b.append(", ").append(Formatter.commaFormat(localityCount)).append(localityCount == 1 ? " locality" : " localities");
                ofThem = !mapped && pointCount <= localityCount;
            }
            b.append(", <span class='map_mappable' title='Mappable: localities with coordinates, shown as points on the map'>")
             .append(Formatter.commaFormat(pointCount));
            if (mapped) {
                b.append(" mapped");
                if (of != null) b.append(" (of ").append(Formatter.commaFormat(Long.parseLong(of))).append(" mappable)");
            } else {
                b.append(ofThem ? " of them mappable" : " mappable");
            }
            b.append("</span>");
            if (maximum) b.append(" (maximum)");
            return b.toString();
        } catch (NumberFormatException e) {
            return subtitle;
        }
    }

    // A map of a list of specimens: {specimens, localities (0: a map of specimens), points drawn, points without the cap}.
    private int[] listStats = null;

    /** The numbers of a map of a list of specimens: {specimens, localities, points drawn, points without the cap};
     *  null when the map is of something else or its points could not be read. */
    public int[] getListStats() {
        return listStats == null ? null : listStats.clone();
    }

    public void setSubtitle(String subtitle) {
      this.subtitle = subtitle;
    }
    public String getSubtitle() {
      return this.subtitle;
    }
     

    public void setInfo(String info) {
      this.info = info;
    }
    public String getInfo() {
      return this.info;
    }
    public void addToInfo(String info) {
      if (this.info == null) this.info = info;
      else this.info += info;
    }
                
    public void setChosenList(ArrayList<String> chosenList) {
      this.chosenList = chosenList;
    }
    public ArrayList<String> getChosenList() {
      return this.chosenList;
    }

    public void setIsMapLocalities(boolean mapLocalities) {
      this.mapLocalities = mapLocalities;
    }
    public boolean isMapLocalities() {
      return mapLocalities;
    }

    public void setCached(Date date) {
      cached = date;
    }
    public Date getCached() {
      return cached;
    }

}


