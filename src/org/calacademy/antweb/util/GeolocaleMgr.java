package org.calacademy.antweb.util;

import org.apache.commons.collections4.map.MultiKeyMap;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.calacademy.antweb.Formatter;
import org.calacademy.antweb.Overview;
import org.calacademy.antweb.Utility;
import org.calacademy.antweb.geolocale.*;
import org.calacademy.antweb.home.GeolocaleDb;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.sql.Connection;
import java.sql.SQLException;
import java.text.Normalizer;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * In-memory places (table geolocale, through GeolocaleDb): regions, subregions, countries, adm1s and islands,
 * as a tree (deep) and as a flat list (shallow), plus the place names for the search box. Loaded by AntwebMgr
 * at start-up (about 12 seconds) and on util.do?action=reloadAntwebMgr. Lookups by name or id, validity of a
 * country or adm1 for uploads, a place's bioregion, and the adm1 lists of countryAdm1List.do. Docs:
 * docs/flows/places.md. Islands that are their own country (2026-11-11): getRecordPlace, getIslandsOf; IslandCountryTest.
 * The country of an AntCat type locality (2026-11-12): getAntcatFiling, getOwnCountryParents; AntcatLocalityTest.
 * Tests: PreviousDeterminationsTest, tests/unit/test_small_fixes.py, CountrySpellingTest
 * (a country written with other capitals, accents or blanks, for the specimen upload), PlaceBioregionTest (the
 * bioregion a country and state give an uploaded specimen), OldPlaceNamesTest (an old name in a link).
 */
public class GeolocaleMgr extends Manager {

    private static final Log s_log = LogFactory.getLog(GeolocaleMgr.class);

    // This is a deep copy. Used for menus.
    private static volatile ArrayList<Region> s_regions;

    // Used for most of the getGeolocale() methods.
    private static volatile ArrayList<Geolocale> s_geolocales;

    // For Taxon Name Search Autocomplete    
    private static volatile List<String> placeNamesList;

    private static volatile ArrayList<Adm1> adm1List;

    /** map of all country names, not just valid ones
     */
    private static volatile Map<String, Country> countryNameMap;

    /** For the specimen upload (getCountrySpelledLike): normalName of the name -> the valid country, islands left
     *  out, and a normalized name that two valid countries share left out. Built together with countryNameMap.
     */
    private static volatile Map<String, Country> countrySpellingMap;

    /**
     * key is pair of adm1Name, countryName, value is the Adm1 object
     */
    private static volatile MultiKeyMap<String, Adm1> adm1CountryMap = new MultiKeyMap<>();

    /** For the specimen upload (adm1ToStore): country + adm1SpellingKey of a state name -> the valid state it is a
     *  spelling of (its own name, or an old name that leads to it). A key that leads to two valid states is left out.
     *  Built together with adm1CountryMap (2026-11-19). */
    private static volatile Map<String, Adm1> adm1SpellingMap = new HashMap<>();

    public static boolean isInitialized() {
        return s_regions != null;
    }

    // One reload at a time; released in finally (2026-10-29), so a failed load no longer blocks every later reload.
    private static final java.util.concurrent.atomic.AtomicBoolean s_oneAtATime = new java.util.concurrent.atomic.AtomicBoolean(false);

    public static void populate(Connection connection, boolean forceReload, boolean initialRun) throws SQLException {
        if (!forceReload && s_regions != null) return;

        Date startTime = new Date();

        if (s_regions == null || forceReload) {
            if (!s_oneAtATime.compareAndSet(false, true)) return;
            try {
                // about 12 seconds. Maybe move into postInitialize? Probably needed.
                GeolocaleMgr.populateDeep(connection, true);
                GeolocaleMgr.populateShallow(connection, true);
                // For Place Name Search Autocomplete
                placeNamesList = new GeolocaleDb(connection).getPlaceNames();
            } finally {
                s_oneAtATime.set(false);
            }
        }
        logDeep(s_regions);
    }

    //Called through UtilAction to, in a separate thread.
    public static void postInitialize(Connection connection) {
        //A.log("postInitialize BEFORE");
        GeolocaleDb.buildGetChildrenWithTaxonHash(connection);
        //A.log("postInitialize AFTER");  // This takes almost a 55 seconds on dev laptop.
    }

    private static void populateDeep(Connection connection, boolean forceReload) throws SQLException {
        if (!forceReload && s_regions != null) return;

        GeolocaleDb geolocaleDb = new GeolocaleDb(connection);
        // deep crawl through subregion, countries and adm1.  Use for Georegion menu.
        ArrayList<Region> regions = geolocaleDb.getRegions(true);
        int dropped = pruneOldNameCountries(regions);
        if (dropped > 0) s_log.warn("populateDeep() " + dropped + " states left out under old names of countries (not their own)");
        s_regions = regions;
    }

    /**
     * 2026-11-20: the database compares a child's parent with a country's name without accents, so the old name Panamá
     * (id 8818, not valid, under Central America) was given every state of Panama (id 91) and the states were loaded
     * twice (the daily box check listed each beside itself). A country that is not valid keeps only the states whose
     * parent is its own name exactly; valid countries are left as they are (a state whose parent is written with other
     * accents or capitals stays found). Returns how many states were left out.
     */
    public static int pruneOldNameCountries(List<? extends Geolocale> regions) {
        int dropped = 0;
        if (regions == null) return 0;
        for (Geolocale region : regions) {
            if (region == null || region.getChildren() == null) continue;
            for (Geolocale subregion : region.getChildren()) {
                if (subregion == null || subregion.getChildren() == null) continue;
                for (Geolocale country : subregion.getChildren()) {
                    if (country == null || country.getIsValid() || country.getChildren() == null) continue;
                    ArrayList<Geolocale> own = ownChildren(country.getName(), country.getChildren());
                    dropped += country.getChildren().size() - own.size();
                    country.setChildren(own);
                }
            }
        }
        return dropped;
    }

    private static void populateShallow(Connection connection, boolean forceReload) {

        if (!forceReload && s_geolocales != null) return;

        //A.log("populateShallow forceReload:" + forceReload + " s_geolocales:" + s_geolocales);

        // Every structure is built into locals and published at the end (2026-10-29): requests no longer see
        // a half-filled list during a reload, and islands and the adm1 map no longer keep the previous load's
        // objects (renamed or deleted adm1s used to stay valid until restart).
        ArrayList<Geolocale> geolocales = new ArrayList<>();
        ArrayList<Country> newIslands = new ArrayList<>();
        for (Region region : s_regions) {
            geolocales.add(region);
            for (Subregion subregion : region.getSubregions()) {
                geolocales.add(subregion);
                for (Country country : subregion.getAllCountries()) {
                    geolocales.add(country);
                    if (country.isIsland()) newIslands.add(country);
                    //A.log("populateShallow() country:" + country);
                    //if ("Albania".equals(country.toString())) A.log("populateShallow() country:" + country + " id:" + country.getId());
                    //if (adm1.getParent().equals("Venezuela")) A.log("populateShallow() country:" + country + " id:" + adm1.getId() + " adm1:" + adm1.getName());
                    geolocales.addAll(country.getAllAdm1s());
                }
            }
        }

        GeolocaleDb geolocaleDb = new GeolocaleDb(connection);
        //A.log("populateShallow() 1 c:" + countInstances("Albania", s_geolocales));

        // Get all of the countries that don't have parents set, as we won't find them in the above process.
        geolocales.addAll(geolocaleDb.getGeolocales("country", "none", false));
        //A.log("populateShallow() 2 c:" + countInstances("Albania", geolocales));

        // Each state once (2026-11-20): a country reached twice (Panama, id 91, and its old name Panamá, id 8818, both
        // under Central America) brought its states in twice, and the daily box check listed every state of Panama as a
        // duplicate. The places list and the state list both keep each state once; the count dropped is logged.
        int twice = onePlacePerId(geolocales);
        if (twice > 0) s_log.warn("populateShallow() " + twice + " states reached twice (a country reached twice); each kept once");
        ArrayList<Adm1> newAdm1List = geolocales.stream()
                .filter(Geolocale::isAdm1)
                .map(adm1 -> (Adm1) adm1)
                .collect(Collectors.toCollection(ArrayList::new));

        MultiKeyMap<String, Adm1> newAdm1CountryMap = new MultiKeyMap<>();
        newAdm1List.forEach(adm1 -> newAdm1CountryMap.put(adm1.getName(), adm1.getCountry(), adm1));
        // built before either map is published, so an upload line never pairs a new exact map with an old spelling map
        Map<String, Adm1> newAdm1SpellingMap = adm1sBySpelling(newAdm1List, newAdm1CountryMap);

        // A country name twice (for example once under its subregion and once without a parent) used to throw
        // here and stop the load; the first is kept and the duplicate logged.
        Map<String, Country> newCountryNameMap = geolocales.stream().filter(Geolocale::isCountry)
            .map(country -> (Country) country).collect(Collectors.toMap(Country::getName, Function.identity(),
                (a, b) -> { s_log.warn("populateShallow() country name twice:" + a.getName() + " ids:" + a.getId() + "," + b.getId()); return a; }));

        Collections.sort(geolocales);

        islands = newIslands;
        adm1List = newAdm1List;
        adm1CountryMap = newAdm1CountryMap;
        adm1SpellingMap = newAdm1SpellingMap;
        countrySpellingMap = countriesBySpelling(newCountryNameMap.values());
        countryNameMap = newCountryNameMap;
        s_geolocales = geolocales;
    }

    private static int countInstances(String instance, ArrayList<Geolocale> geolocales) {
        if (instance == null) return 0;
        int c = 0;
        for (Geolocale g : geolocales) {
            if (instance.equals(g.toString())) {
                ++c;
            }
        }
        return c;
    }

    private static void logDeep(ArrayList<Region> regions) {
        int geolocaleCount = 0;
        for (Region region : regions) {
            ++geolocaleCount;
            //A.log("region:" + region + " size:" + region.getSubregions().size());
            for (Subregion subregion : region.getSubregions()) {
                ++geolocaleCount;
                //A.log("  subregion:" + subregion + " size:" + subregion.getCountries().size());
                for (Country country : subregion.getAllCountries()) {
                    ++geolocaleCount;
                    //if ("Venezuela".equals(country.getName())) A.log("    country:" + country + " size:" + country.getAllAdm1s().size());
                    for (Adm1 adm1 : country.getAllAdm1s()) {
                        ++geolocaleCount;
                        //if ("Venezuela".equals(adm1.getParent())) A.log("      adm1:" + adm1);
                    }
                }
            }
        }
        //A.log("logDeep() geolocaleCount:" + geolocaleCount);
    }

    // For Taxon Name Search Autocomplete
    public static List<String> getPlaceNames(String text) {
        if (placeNamesList == null) {
            s_log.debug("GeolocaleMgr.getPlaceNames(text) initializing...");
            return null;
        }
        if (text == null) {
            s_log.warn("GeolocaleMgr.getPlaceNames(text) text is null");
            return null;
        }
        text = text.toLowerCase();
        //A.log("TaxonMgr.getPrettyTaxaNames(text) text:" + text + " prettyTaxaListSize:" + prettyTaxaNamesList.size());
        String[] texts = text.split(" ");
        List<String> placeNamesSubset = new ArrayList<>();
        int i = 0;
        for (String placeName : placeNamesList) {
            boolean containsAll = true;
            for (String s : texts) {
                //log("getPlaceNames() text:" + text + " j:" + texts[j] + " placeName:" + placeName);
                if (!placeName.toLowerCase().contains(s)) {
                    containsAll = false;
                    break;
                }
            }
            if (containsAll) {
                placeNamesSubset.add(placeName);
                ++i;
                if (i > 6000) break; // Greater than 8044 - the number of valid adm1 (5516)
            }
        }
        //A.log("TaxonMgr.getPrettyTaxaNames(q) returning size:" + prettyTaxaNamesSubset.size());
        return placeNamesSubset;
    }


    public static ArrayList<Geolocale> getValidChildren(String parent, String georank) {
        //A.log("getValidChildren()");
        for (Region region : GeolocaleMgr.getDeepRegions()) {
            //A.log("getValidChildren() region:" + region + " size:" + region.getSubregions().size());
            if (Georank.region.equals(georank)) {
                if (region.getName().equals(parent)) {
                    return region.getValidChildren(); //region.getSubregions();
                }
            } else {
                //A.log("region:" + region + " size:" + region.getSubregions().size());
                for (Subregion subregion : region.getSubregions()) {
                    if (Georank.subregion.equals(georank)) {
                        if (subregion.getName().equals(parent)) {
                            return subregion.getValidChildren(); //.getCountries();
                        }
                    } else {
                        //A.log("  subregion:" + subregion + " size:" + subregion.getCountries().size());
                        for (Country country : subregion.getAllCountries()) {  // Do not excludes ones not live.
                            //if ("South America".equals(subregion.getName())) A.log("    country:" + country + " size:" + subregion.getCountries().size() + " georank:" + georank  + " parent:" + parent);
                            if (Georank.country.equals(georank)) {
                                if (country.getName().equals(parent)) {
                                    return country.getValidChildren(); //.getAdm1s();
                                }
                            } else {
                                return null;
                            }
                        }
                    }
                }
            }
        }
        return null;
    }

    // Deep copy.
    public static ArrayList<Region> getDeepRegions() {
        return s_regions;
    }


    // These need to be removed/changed. Affecting Species List Tool. Use Ids there.
    // Convenience method
    public static int getGeolocaleId(String name) {
        Geolocale geolocale = getGeolocale(name);
        if (geolocale == null) return 0;
        return geolocale.getId();
    }

    public static @Nullable Geolocale getGeolocale(String name) {
        if (!AntwebMgr.isPopulated()) return null;
//      try {
        if (Utility.isNumber(name)) {
            int i = Integer.parseInt(name);
            //A.log("GeolocaleMgr.getGeolocale(String) i:" + i + " geo:" + geolocale);
            return getGeolocale(i);
        }

        Geolocale geolocale = getRegion(name);
        if (geolocale != null) return geolocale;

        geolocale = getSubregion(name);
        if (geolocale != null) return geolocale;

        geolocale = getCountry(name);
        if (geolocale != null) return geolocale;

        geolocale = getAdm1(name);
        //A.log("getGeolocale(name) BEING USED for adm1. Searching for Adm1 by name not allowed. Stop it. name:" + name);
        // This can be used in non-critical ways. For instance, Place Names search box. Will almost always be right.
        return geolocale;
    }

    // To be removed... because not unique.
    private static Geolocale getAdm1(String adm1Name) {
        for (Geolocale geolocale : s_geolocales) {
            if ("adm1".equals(geolocale.getGeorank()) && geolocale.getName().equals(adm1Name)) return geolocale;
        }
        return null;
    }

    public static Geolocale getAdm1IfUnique(String adm1Name) {
        Geolocale adm1 = null;
        for (Geolocale geolocale : s_geolocales) {
            if ("adm1".equals(geolocale.getGeorank()) && geolocale.getName().equals(adm1Name)) {
                if (adm1 == null) {
                    adm1 = geolocale;
                } else {
                    return null;  // It was not unique
                }
            }
        }
        return adm1;
    }

    public static @Nullable Adm1 getAdm1(int geolocaleId) {
        return adm1List.stream().filter(geolocale -> geolocale.getId() == geolocaleId)
                .findFirst().orElse(null);
    }

    public static @Nullable Geolocale getGeolocale(int geolocaleId) {
        if (s_geolocales == null) return null;   // not loaded yet (the site is starting)
        return s_geolocales.stream().filter(geolocale -> geolocale.getId() == geolocaleId)
                .findFirst().orElse(null);
    }

    public static @Nullable Geolocale getGeolocale(String name, String georank) {

        if ("adm1".equals(georank)) {
            s_log.warn("getGeolocale(name, georank) Illegal adm1 need parent to be unique");
            // We should return her
        }

        if (!"region".equals(georank) && !"subregion".equals(georank) && !"country".equals(georank)) {
            s_log.warn("getGeolocale() invalid call. Adm1 must include country.");
            AntwebUtil.logShortStackTrace();
        }

        if (name == null) {
            //s_log.error("getGeolocale() georank:" + georank + ", name is null, ");
            return null;
        }

        if (!AntwebMgr.isPopulated()) return null;

        for (Geolocale geolocale : s_geolocales) {
            if (georank.equals(geolocale.getGeorank()) && name.equals(geolocale.getName())) {
                //A.log("getGeolocale() name:" + name + " georank:" + georank + " found:" + geolocale);
                return geolocale;
            }
        }
        //A.log("getGeolocale() name:" + name + " georank:" + georank + " not found.");
        return null;
    }

    public static ArrayList<Geolocale> getGeolocales() {
        return s_geolocales;
    }

    public static @Nullable ArrayList<Geolocale> getLiveGeolocales() {
        if (s_geolocales == null) return null; // Could happen due to server initialization.

        return s_geolocales.stream().filter(Geolocale::getIsLive).collect(Collectors.toCollection(ArrayList::new));
    }

    /**
     * Get valid geolocales with a specific rank
     *
     * @param georank The rank to search for.
     * @return An arraylist of valid geolocales with the specified rank
     */
    public static @Nullable ArrayList<Geolocale> getValidGeolocales(@NotNull String georank) {
        // Ensure that antweb has loaded data
        AntwebMgr.isPopulated();

        if (s_geolocales == null) return null; // Could happen due to server initialization.

        return s_geolocales.stream()
                .filter(Geolocale::getIsValid)
                .filter(geolocale -> geolocale.getGeorank().equals(georank))
                .collect(Collectors.toCollection(ArrayList::new));
    }

    public static @Nullable ArrayList<Geolocale> getGeolocales(String georank) {
        return GeolocaleMgr.getGeolocales(georank, false);
    }

    /**
     * Get all geolocales that match one or more conditions
     *
     * @param georank filter geolocales by georank. If null, get all georanks
     * @param onlyValid true if results should include only valid geolocales, false if invalid geolocales should be included
     * @return An ArrayList of geolocales that match the parameters
     */
    public static @Nullable ArrayList<Geolocale> getGeolocales(@Nullable String georank, boolean onlyValid) {

        AntwebMgr.isPopulated();

        if (s_geolocales == null) return null; // Could happen due to server initialization.

        Stream<Geolocale> geolocaleStream = s_geolocales.stream();

        if (onlyValid) {
            geolocaleStream = geolocaleStream.filter(Geolocale::getIsValid);
        }

        // Filter by georank, or get all if null
        if (georank != null) {
            geolocaleStream = geolocaleStream.filter(geolocale -> geolocale.getGeorank().equals(georank));
        }

        return geolocaleStream.collect(Collectors.toCollection(ArrayList::new));
    }

    // Convenience methods:
    public static ArrayList<Geolocale> getAllCountries() {
        return GeolocaleMgr.getGeolocales("country");
    }

    public static @Nullable ArrayList<Geolocale> getValidCountries() {
        ArrayList<Geolocale> validCountries = GeolocaleMgr.getValidGeolocales("country");
        Collections.sort(validCountries);
        return validCountries;
    }

    /** The valid states, or null while the state list is not loaded (start-up): for the Geolocale Manager's duplicate
     *  check, which then waits (review of #387, the pull request that added it). getValidAdm1s() itself is unchanged. */
    public static @Nullable ArrayList<Geolocale> getValidAdm1sOrNull() {
        return adm1List == null ? null : getValidAdm1s();
    }

    public static @NotNull ArrayList<Geolocale> getValidAdm1s() {
        return adm1List.stream().filter(Adm1::isValid).collect(Collectors.toCollection(ArrayList::new));
    }

    public static ArrayList<Geolocale> getAllAdm1s() {
        return new ArrayList<>(adm1List);
    }

    // Return deep copies
    public static Geolocale getDeepGeolocale(String name, String georank) {
        if (Geolocale.ADM1.equals(georank)) {
            s_log.warn("getDeepGeolocale() fix. Adm1 not supported.");
            AntwebUtil.logShortStackTrace();
        }
        if (Geolocale.REGION.equals(georank)) return GeolocaleMgr.getRegion(name);
        if (Geolocale.SUBREGION.equals(georank)) return GeolocaleMgr.getSubregion(name);
        if (Geolocale.COUNTRY.equals(georank)) return GeolocaleMgr.getCountry(name);
        // if (Geolocale.ADM1.equals(georank)) return GeolocaleMgr.getAdm1(name);  // Unsupported.
        return null;
    }

    public static Geolocale getDeepGeolocale(int id) {
        Geolocale geolocale = getGeolocale(id);
        if (geolocale == null) return null;
        return getDeepGeolocale(geolocale.getName(), geolocale.getGeorank());
    }

    public static Region getRegion(String name) {
        if (s_regions == null || name == null) return null;
        for (Region region : s_regions) {
            if (name.equals(region.getName())) return region;
        }
        return null;
    }

    // To Be deprecated. Replace with getDeepRegions()
    public static ArrayList<Geolocale> getRegions() {
        return GeolocaleMgr.getGeolocales("region");
    }

    public static ArrayList<Geolocale> getSubregions() {
        return GeolocaleMgr.getGeolocales("subregion");
    }

    public static Subregion getSubregion(String name) {
        if (name == null) return null;
        if (s_regions == null) return null;
        for (Region region : s_regions) {
            for (Subregion subregion : region.getSubregions()) {
                if (name.equals(subregion.getName())) return subregion;
            }
        }
        return null;
    }

    public static @Nullable Country getCountry(String name) {
        if (name == null) return null;
        if (s_regions == null) return null;

        /*
        // Queensland is not in list of countries.
        if (AntwebProps.isDevMode() && "Queensland".equals(name)) {
            A.log("name:" + name + " size:" + countryNameMap.size() + " mapped:" + countryNameMap.get(name));
            for (String cName : countryNameMap.keySet()) {
                A.log("getCountry() name:" + cName);
            }
        }
        */

        return countryNameMap.get(name);
    }

    /*
    public static Country getLiveCountry(String name) {
      if (name == null) return null;
      if (s_regions == null) return null;
      for (Region region : s_regions) {
        if (region.getIsLive()) 
        for (Subregion subregion : region.getSubregions()) {
          if (subregion.getIsLive())
          for (Country country : subregion.getAllCountries()) {
            if (country.getIsLive())
            if (name.equals(country.getName())) return country;
          }
        }
      }
      return null;
    }
*/
    public static Country getCountryWithLowerCaseNoSpace(String name) {
        if (s_regions == null) return null;
        for (Region region : s_regions) {
            for (Subregion subregion : region.getSubregions()) {
                for (Country country : subregion.getAllCountries()) {
                    String countryName = country.getName().toLowerCase();
                    countryName = new Formatter().removeSpaces(countryName);
                    if (name.equals(countryName)) return country;
                }
            }
        }
        return null;
    }

    public static ArrayList<Geolocale> getCountries() {
        return GeolocaleMgr.getGeolocales("country");
    }
    // if (!AntwebMgr.isPopulated()) return null;

    public static @Nullable Geolocale getAnyCountry(String countryName) {
        if (countryName == null) return null;
        ArrayList<Geolocale> countries = getCountries();
        if (countries == null) return null; // Could happen due to server initialization.
        for (Geolocale geolocale : getCountries()) {
            if (countryName.equals(geolocale.getName())) return geolocale;
        }
        return null;
    }


    /**
     * A country name may be for an invalid or non-UN country.  The (Antweb) valid country will be returned.
     * I.E: "Iran (Islamic Republic of)" will return Iran.
     */
    public static @Nullable Country getValidCountry(String country) {
        return validCountry(countryNameMap, country);
    }

    /** getValidCountry on a given map of country names (all names, not just valid ones); the tests call it without a database. */
    public static @Nullable Country validCountry(Map<String, Country> countryNames, String country) {
        if (countryNames == null) {
            return null;
        }
        Country matchingCountry = countryNames.get(country);

        if (matchingCountry == null) {
            return null;
        }

        if (matchingCountry.isValid()) {
            return matchingCountry;
        }

        // country is not valid, return the Country that this points to
        return countryNames.get(matchingCountry.getValidName());
    }

    /**
     * A place name without capitals, accents or extra blanks: "México", "MEXICO" and "  mexico " all give "mexico".
     * The same rule as normal() in tools/place/place_fix.py, the tool that corrects the specimens already stored, so
     * that an upload does not bring back what the tool corrected: Unicode NFKD, accents (combining marks) removed,
     * small letters (ß as ss), blanks at both ends removed and several blanks made one. A letter that is not a plain
     * letter plus an accent stays what it is (ø is not o). Wherever that tool takes two names as the same, so does
     * this (compared for every Unicode character, 2026-11-10); this also takes a dotless ı as i and removes the vowel
     * signs of some non-Latin scripts, which the tool keeps. Never null. Needs no database and no loaded places.
     */
    public static String normalName(String name) {
        if (name == null) return "";
        String s = Normalizer.normalize(name, Normalizer.Form.NFKD).replaceAll("\\p{M}+", "");
        // small, capital, small: the middle step turns ß into SS, so Straße and STRASSE agree
        s = s.toLowerCase(Locale.ROOT).toUpperCase(Locale.ROOT).toLowerCase(Locale.ROOT);
        StringBuilder normal = new StringBuilder(s.length());
        for (String word : s.split("[\\s\\p{Z}\\x1c-\\x1f\\x85]+")) {
            if (word.isEmpty()) continue;
            if (normal.length() > 0) normal.append(' ');
            normal.append(word);
        }
        return normal.toString();
    }

    /**
     * normalName of the name -> country, for the valid countries that are not islands. A normalized name that two
     * of them share is left out: the upload does not choose between them.
     */
    public static Map<String, Country> countriesBySpelling(Collection<Country> countries) {
        Map<String, Country> bySpelling = new HashMap<>();
        Set<String> shared = new HashSet<>();
        for (Country country : countries) {
            if (country == null || country.getName() == null || !country.isValid() || country.isIsland()) continue;
            String normal = normalName(country.getName());
            if (normal.isEmpty()) continue;
            Country other = bySpelling.putIfAbsent(normal, country);
            if (other != null && !other.getName().equals(country.getName())) {
                shared.add(normal);
                s_log.warn("countriesBySpelling() two valid countries differ only by capitals, accents or blanks:"
                    + other.getName() + ", " + country.getName() + ". Neither is used to correct an uploaded spelling.");
            }
        }
        bySpelling.keySet().removeAll(shared);
        return bySpelling;
    }

    /**
     * The valid country a name is another spelling of: the one valid country, not an island, that differs from the
     * name only by capitals, accents or blanks ("México", "MEXICO", "  panamá ": Mexico, Mexico, Panama). Null when
     * there is none ("Equador") or more than one. Only the specimen upload calls it (SpecimenUploadParse.parseLine),
     * after getValidCountry found nothing, and lists the change in the upload report
     * (MessageMgr.countrySpellingCorrected). Pages, counts and the AntCat import keep the exact getValidCountry.
     */
    public static @Nullable Country getCountrySpelledLike(String name) {
        return countrySpelledLike(countrySpellingMap, name);
    }

    /** getCountrySpelledLike on a given map (countriesBySpelling); the tests call it without a database. */
    public static @Nullable Country countrySpelledLike(Map<String, Country> bySpelling, String name) {
        if (bySpelling == null || name == null) return null;
        return bySpelling.get(normalName(name));
    }

    /**
     * For the TaxonWorks upload (TaxonWorksTransformer), which passes a country on only when AntWeb knows it: a name
     * AntWeb has as a country (valid or an old name, as getCountry), or another spelling of one valid country
     * (getCountrySpelledLike). False before the places are loaded.
     */
    public static boolean isCountryOrSpelling(String name) {
        return isCountryOrSpelling(countryNameMap, countrySpellingMap, name);
    }

    /** isCountryOrSpelling on given maps; the tests call it without a database. */
    public static boolean isCountryOrSpelling(Map<String, Country> countryNames, Map<String, Country> bySpelling, String name) {
        if (countryNames == null || name == null) return false;
        return countryNames.containsKey(name) || countrySpelledLike(bySpelling, name) != null;
    }


    // Convenience method
    public static int getCountryId(String name) {
        Geolocale country = getCountry(name);
        if (country == null) return 0;
        return country.getId();
    }

    public static ArrayList<String> getValidCountryList() {
        // Used by generic list.do and ListAction.java.  Better to use objects (getValidCountries()).
        ArrayList<String> validCountryList = new ArrayList<>();

        ArrayList<Geolocale> validCountries = GeolocaleMgr.getGeolocales("country", true);
        for (Geolocale country : validCountries) {
            validCountryList.add(country.getName());
        }
        return validCountryList;
    }

    public static boolean isValid(String adm1Name, String countryName) {
        Geolocale adm1 = GeolocaleMgr.getAdm1(adm1Name, countryName);
        if (adm1 != null) {
            return adm1.getIsValid();
        }
        return false;
    }

    public static boolean isValid(String countryName) {
        Geolocale country = GeolocaleMgr.getCountry(countryName);
        if (country != null) {
            return country.getIsValid();
        }
        return false;
    }
    
    
    
/*
298 getCountries
250 getValidCountries

    public static boolean isValid(String name) {
      ArrayList<Geolocale> geolocales = getGeolocales();
      for (Geolocale geolocale : geolocales) {
A.log("isValid() " + name + " = " + geolocale.getName() + "?");
        if (geolocale.getName().equals(name)) {
          return true;
        }
      }      
      return false; 
    }
*/

    public static boolean isValidCountry(String name) {
        Country country = countryNameMap.get(name);
        if (country == null) { return false; }
        return country.isValid();
    }

    public static boolean isValidAdm1(String name) {
        ArrayList<Geolocale> validAdm1s = getValidAdm1s();
        for (Geolocale geolocale : validAdm1s) {
            if (geolocale.getName().equals(name))
                return true;
        }
        return false;
    }

    public static ArrayList<Geolocale> getAdm1s() {
        return new ArrayList<>(adm1List);
    }

    public static @NotNull ArrayList<Geolocale> getAdm1sWithSpecimen() {
        return adm1List.stream()
                .filter(adm1 -> adm1.getSpecimenCount() > 0)
                .collect(Collectors.toCollection(ArrayList::new));
    }

    public static @Nullable Geolocale inferCountry(String adm1Name) {
        // Will only return if unique
        if (adm1List == null) return null; // could be server initializing

        if (adm1Name == null) return null;

        Geolocale adm1 = null;
        for (Geolocale geolocale : adm1List) {
            if (adm1Name.equals(geolocale.getName())) {
                if (adm1 != null) return null; // Didn't find a unique adm1.
                adm1 = geolocale;
            }
        }
        if (adm1 != null) {
            return getValidCountry(adm1.getParent());
        }
        return null;
    }

    public static @Nullable Geolocale getAnyAdm1(String adm1Name, String countryName) {
        if (!AntwebMgr.isPopulated()) return null;
        if (adm1Name == null) return null;
        if (countryName == null) {
            Geolocale country = inferCountry(adm1Name);
            if (country == null) {
                //s_log.info("getAnyAdm1(" + adm1Name + ", " + countryName + ") must included countryName.");
                return null;
            } else countryName = country.getName();
        }
        return adm1CountryMap.get(adm1Name, countryName);
    }

    /** Only from valid countries!
     * @param adm1Name The adm1 to search for
     * @param countryName The country the Adm1 is in. Will be converted to valid country if invalid
     * @return The matching Adm1 from the valid country or null if not found
     */
    public static @Nullable Geolocale getAdm1(String adm1Name, String countryName) {
        Country country = GeolocaleMgr.getValidCountry(countryName);
        if (country == null) return null; // Could be server initializing.

        Adm1 matching_adm1 = adm1CountryMap.get(adm1Name, country.getName());

        if (matching_adm1 != null && matching_adm1.isValid()) {
            return matching_adm1;
        }
        return null;

    }

    /**
     * Will return the adm1, or the validName adm1 if the found adm1 is not valid.
     * <p>
     * todo document what conditions will make this return null
     * <p>
     * todo should we match adm1's parent against getValidCountry?
     *
     * @param adm1    The name of the adm1 to search for
     * @param country The country name to match from. Must exactly match the adm1's getParent()
     * @return The valid adm1 or null if not found.
     */
    public static @Nullable Geolocale getValidAdm1(String adm1, String country) {
        return validAdm1(adm1CountryMap, adm1, country);
    }

    /** getValidAdm1 on a given map (key: adm1 name, country name); the tests call it without a database. */
    public static @Nullable Adm1 validAdm1(MultiKeyMap<String, Adm1> adm1s, String adm1, String country) {
        if (adm1s == null) return null;
        Adm1 exact = validAdm1Exact(adm1s, adm1, country);
        if (exact != null) return exact;
        // 2026-11-14: a transliterated name may end in an apostrophe (the Russian soft sign: "Amurskaya Oblast'" in the
        // CAS TaxonWorks upload). Until #351 the upload cut a final apostrophe off every value, so such a name met
        // AntWeb's old name "Amurskaya Oblast" (valid: Amur); since #351 it was reported as "Not valid Antweb adm1"
        // (11-14: 17 CAS specimens, 7 Russian oblasts). The name as written first (Yemen's valid "Şan'ā'" keeps its
        // apostrophe); only when that is not known, the name without its final apostrophe.
        if (adm1s.get(adm1, country) != null) return null;   // known as written (an old name that leads nowhere): no second try
        if (adm1 != null && adm1.length() > 1 && adm1.endsWith("'")) {
            return validAdm1Exact(adm1s, adm1.substring(0, adm1.length() - 1), country);
        }
        return null;
    }

    private static @Nullable Adm1 validAdm1Exact(MultiKeyMap<String, Adm1> adm1s, String adm1, String country) {
        Adm1 matching_adm1 = adm1s.get(adm1, country);

        if (matching_adm1 == null) {
            return null;
        }

        if (matching_adm1.isValid()) {return matching_adm1;}

        Adm1 valid_adm1 = adm1s.get(matching_adm1.getValidName(), country);
        // 2026-12-06: a name may lead to the valid state through other names (another name of a finer unit: Durham ->
        // Durham, County -> England). At most a few steps, so that rows naming each other end.
        for (int step = 0; step < 4 && valid_adm1 != null && !valid_adm1.isValid() && valid_adm1 != matching_adm1; step++) {
            String next = valid_adm1.getValidName();
            valid_adm1 = next == null || next.trim().isEmpty() ? null : adm1s.get(next, country);
        }

        if (valid_adm1 == null) {
            // This will show up in the upload report.
            //s_log.warn("getValidAdm1 " + adm1 + " with valid name: " + matching_adm1.getValidName() + " with country " + country + " not found in adm1CountryMap");
            return null;
        }

        if (valid_adm1.isValid()) {     // todo is this really necessary? are there any adm1's whose validName isn't valid?
            return valid_adm1;
        }
        return null;
    }

    /**
     * The name of a state (adm1) without what does not tell two states apart (2026-11-19): normalName (capitals,
     * accents, blanks), with hyphens, slashes and underscores read as a blank and apostrophes, quotes, periods, commas
     * and brackets left out. "Grand-Est", "grand est" and "GRAND EST." are one key; so are "Murang'A" and "Muranga",
     * "Taita/Taveta" and "Taita Taveta". "St. Elizabeth" is not "Saint Elizabeth" (another word): that takes an old
     * name in the Geolocale Manager. Never null.
     */
    public static String adm1SpellingKey(String name) {
        if (name == null) return "";
        String s = name.replaceAll("[-\u2010-\u2015/_]", " ").replaceAll("['\u2018\u2019\u02bb\u02bc\u02bf\u02be`\u00b4.,()\\[\\]\"]", "");
        return normalName(s);
    }

    /**
     * country, a separator and adm1SpellingKey -> the valid state, for every valid state (by its own name) and every old
     * name that leads to a valid state of the same country (valid_name). A key that leads to two different valid
     * states is left out and logged: the upload does not choose between them (2026-11-19, after the duplicate valid
     * states of the 2021 Geonames and Geonet loads were merged).
     */
    public static Map<String, Adm1> adm1sBySpelling(Collection<Adm1> adm1Rows, MultiKeyMap<String, Adm1> adm1s) {
        Map<String, Adm1> bySpelling = new HashMap<>();
        Set<String> shared = new HashSet<>();
        if (adm1Rows == null) return bySpelling;
        for (Adm1 row : adm1Rows) {
            if (row == null || row.getName() == null || row.getCountry() == null) continue;
            Adm1 target = validAdm1(adm1s, row.getName(), row.getCountry());
            if (target == null) continue;
            String key = row.getCountry() + "\u0000" + adm1SpellingKey(row.getName());
            if (key.endsWith("\u0000")) continue;
            Adm1 other = bySpelling.putIfAbsent(key, target);
            if (other != null && other != target && !other.getName().equals(target.getName())) {
                shared.add(key);
                s_log.warn("adm1sBySpelling() two valid states of " + row.getCountry() + " are written alike: " + other.getName()
                    + ", " + target.getName() + " (" + row.getName() + "). Neither is used to correct an uploaded spelling.");
            }
        }
        bySpelling.keySet().removeAll(shared);
        return bySpelling;
    }

    /**
     * The state name the specimen upload stores for an uploaded state (2026-11-19, Brian Fisher: a merged duplicate is
     * a synonym, so that anyone's use of it is translated): the valid state when the name is a valid state, an old name
     * of one (valid_name: "Nimba County" -> Nimba), or written like one of those with other capitals, accents, blanks
     * or punctuation ("grand-est" -> Grand Est); null when none (the upload then keeps the name and reports it as not
     * valid). Until 2026-11-19 the upload found the valid state but stored the uploaded name, so an old name stayed on
     * the specimen and kept it off the state's page.
     */
    public static @Nullable Adm1 adm1ToStore(MultiKeyMap<String, Adm1> adm1s, Map<String, Adm1> bySpelling, String adm1, String country) {
        if (adm1 == null || country == null) return null;
        Adm1 valid = validAdm1(adm1s, adm1, country);
        if (valid != null) return valid;
        // a row of this exact name that leads nowhere (a unit split up) stays as the curator's mapping says: no
        // second try by spelling (validAdm1's rule; review of #382)
        if (bySpelling == null || (adm1s != null && adm1s.get(adm1, country) != null)) return null;
        return bySpelling.get(country + "\u0000" + adm1SpellingKey(adm1));
    }

    /**
     * Another valid state of the country written like this name (adm1SpellingKey): the duplicate the Geolocale Manager
     * refuses to make valid (2026-11-19: 269 such pairs, from the 2021 Geonames and Geonet loads, had to be merged).
     * id: the row being saved, left out. Null when there is none.
     */
    public static @Nullable Geolocale validStateWrittenAlike(Collection<? extends Geolocale> validAdm1s, String country, String name, int id) {
        if (validAdm1s == null || country == null || name == null) return null;
        String key = adm1SpellingKey(name);
        if (key.isEmpty()) return null;
        for (Geolocale g : validAdm1s) {
            if (g == null || g.getId() == id || !g.isValid() || !country.equals(g.getParent())) continue;
            if (key.equals(adm1SpellingKey(g.getName()))) return g;
        }
        return null;
    }

    /**
     * The pairs of valid states of one country written alike ("Kenya: Nairobi / Nairobi City" would not be one: another
     * word), as "country: name / name", sorted. The daily update's box check lists them (BoxCheck.run).
     */
    public static List<String> duplicateValidStates(Collection<? extends Geolocale> validAdm1s) {
        Map<String, List<String>> byKey = new TreeMap<>();
        Set<Integer> seen = new HashSet<>();      // one row met twice is not a pair (2026-11-20)
        Set<Geolocale> same = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        if (validAdm1s != null) {
            for (Geolocale g : validAdm1s) {
                if (g == null || !g.isValid() || g.getParent() == null || g.getName() == null) continue;
                if (g.getId() > 0 ? !seen.add(g.getId()) : !same.add(g)) continue;     // no id: the same object met twice
                String key = adm1SpellingKey(g.getName());
                if (key.isEmpty()) continue;
                byKey.computeIfAbsent(g.getParent() + "\u0001" + key, k -> new ArrayList<>()).add(g.getName());
            }
        }
        List<String> out = new ArrayList<>();
        for (Map.Entry<String, List<String>> e : byKey.entrySet()) {
            if (e.getValue().size() < 2) continue;
            List<String> names = new ArrayList<>(e.getValue());
            Collections.sort(names);
            out.add(e.getKey().substring(0, e.getKey().indexOf('\u0001')) + ": " + String.join(" / ", names));
        }
        return out;
    }

    /** Removes from the list every state (adm1) met a second time (same id), the first kept; returns how many were
     *  removed. Other places are left alone. Unit-tested. */
    public static int onePlacePerId(List<Geolocale> places) {
        int before = places.size();
        Set<Integer> ids = new HashSet<>();
        places.removeIf(g -> g != null && g.isAdm1() && g.getId() > 0 && !ids.add(g.getId()));
        return before - places.size();
    }

    /** The children whose parent is the given name exactly (2026-11-20): the database compares names without accents,
     *  so an old name of a country (Panamá) was given the states of the country (Panama). Unit-tested. */
    public static <T extends Geolocale> ArrayList<T> ownChildren(String name, List<T> children) {
        ArrayList<T> own = new ArrayList<>();
        if (children == null) return own;
        for (T child : children) {
            if (child != null && (name == null || child.getParent() == null || name.equals(child.getParent()))) own.add(child);
        }
        return own;
    }

    /** geolocale.source of an adm1 row that is a finer unit (an adm2) of the valid adm1 in its valid_name: the United
     *  Kingdom's counties and districts under its four nations (Brian Fisher, 2026-12-05: adm0, adm1, adm2 are a place
     *  hierarchy). The name is still recognized in the adm1 column; the upload stores the adm1 and the unit as the adm2.
     *  Another name of such a unit has the unit in its valid_name (2026-12-06). */
    public static final String ADM2_SOURCE = "adm2";

    /**
     * The finer unit (an adm2 kept as an adm1 row, ADM2_SOURCE) the file's adm1 names, or null: the row of this exact
     * name, else the one row of the country written like it (adm1SpellingKey: KENT, "Kent."), the way adm1ToStore finds
     * the adm1 (review of #428: KENT was stored as England and the county lost). Two finer units written alike: none.
     * A row of the exact name that is not a finer unit (an old name: Nimba County) is not one by spelling either.
     * Another name of a unit gives the unit (unitOf).
     */
    public static @Nullable Adm1 finerUnit(MultiKeyMap<String, Adm1> adm1s, String adm1, String country) {
        if (adm1s == null || adm1 == null || country == null) return null;
        Adm1 row = adm1s.get(adm1, country);
        if (row != null) return unitOf(adm1s, row, country);
        String key = adm1SpellingKey(adm1);
        if (key.isEmpty()) return null;
        Adm1 found = null;
        for (Adm1 other : adm1s.values()) {
            if (other == null || !country.equals(other.getCountry()) || other.isValid()) continue;
            if (!key.equals(adm1SpellingKey(other.getName()))) continue;
            Adm1 unit = unitOf(adm1s, other, country);
            if (unit == null) continue;
            if (found != null && found != unit) return null;
            found = unit;
        }
        return found;
    }

    /**
     * The finer unit a row that is not valid stands for, or null: the row itself when its valid_name is a valid adm1
     * (Kent -> England), else the unit its valid_name leads to (2026-12-06: another name of a unit, Durham -> Durham,
     * County -> England; Belgium's Brabant-Wallon -> Brabant wallon -> Région wallonne). The unit is the last row before
     * the valid adm1 and must carry the marker; a name of the adm1 itself (Eng. -> England) is not a unit.
     */
    private static @Nullable Adm1 unitOf(MultiKeyMap<String, Adm1> adm1s, Adm1 row, String country) {
        Adm1 at = row;
        for (int step = 0; step < 4 && at != null && !at.isValid(); step++) {
            String next = at.getValidName();
            Adm1 to = next == null || next.trim().isEmpty() ? null : adm1s.get(next, country);
            if (to == null || to == at) return null;
            if (to.isValid()) return isFinerUnit(at) ? at : null;
            at = to;
        }
        return null;
    }

    /** Whether a geolocale.source value is the marker ADM2_SOURCE. Capitals and blanks around it aside, the way MySQL
     *  compares the value in the data change that sets it by hand (review of #428: a row marked "ADM2" would be taken
     *  as another name of its adm1, and the county dropped without a message). */
    public static boolean isAdm2Source(String source) {
        return source != null && ADM2_SOURCE.equalsIgnoreCase(source.trim());
    }

    private static boolean isFinerUnit(Adm1 row) {
        return !row.isValid() && isAdm2Source(row.getSource()) && row.getName() != null
            && row.getValidName() != null && !row.getValidName().trim().isEmpty();
    }

    /**
     * The adm2 the upload stores when the file's adm1 is such a finer unit and the file gives no adm2, or the same
     * unit written otherwise ("kent"): the unit's own name ("Kent" for adm1 Kent or KENT, stored as adm1 England, adm2
     * Kent; review of #428: the report said "adm2 Kent" while "kent" was stored), whatever the file's adm2 column
     * holds (Brian Fisher, 2026-12-06). Null when the adm1 is not a finer unit: the file's adm2 stays, and an old name
     * of the adm1 itself (Nimba County) is not an adm2.
     */
    public static @Nullable String adm2ToStore(MultiKeyMap<String, Adm1> adm1s, String adm1, String country, String adm2) {
        // Brian Fisher, 2026-12-06 (Fiji: adm1 Kadavu, adm2 Tavuki is stored as Eastern / Kadavu): the unit in the Adm1
        // column is the adm2 whatever the file's adm2 column holds; a finer place there is not kept (the report says so)
        Adm1 row = finerUnit(adm1s, adm1, country);
        return row == null ? null : row.getName();
    }

    /**
     * What the upload report says an uploaded adm1 was stored as: the valid adm1; for a finer unit also what became of
     * it (review of #428: with an adm2 in the file the county is not kept, and the curator is told).
     */
    public static String storedAdm1Text(String validAdm1, String finer, String fileAdm2) {
        return storedAdm1Text(validAdm1, finer, fileAdm2, false);
    }

    /** sameUnit: the file's adm2 names the same unit (itself, written otherwise, or another name of it: Adm1 Durham
     *  and adm2 Durham are both Durham, County; review of #432: such a line was told its adm2 was not kept). */
    public static String storedAdm1Text(String validAdm1, String finer, String fileAdm2, boolean sameUnit) {
        if (finer == null) return validAdm1;
        if (fileAdm2 == null || fileAdm2.trim().isEmpty()) return validAdm1 + " (adm1), " + finer + " kept as adm2";
        if (sameUnit || adm1SpellingKey(finer).equals(adm1SpellingKey(fileAdm2))) return validAdm1 + " (adm1), adm2 " + finer;
        return validAdm1 + " (adm1), " + finer + " kept as adm2; your adm2 " + fileAdm2.trim() + " is not kept";
    }

    /** adm2ToStore on the loaded places (SpecimenUploadParse.parseLine). */
    public static @Nullable String getAdm2ToStore(String adm1, String country, String adm2) {
        return adm2ToStore(adm1CountryMap, adm1, country, adm2);
    }

    /** finerUnit on the loaded places (SpecimenUploadParse.parseLine). */
    public static @Nullable Adm1 getFinerUnit(String adm1, String country) {
        return finerUnit(adm1CountryMap, adm1, country);
    }

    /** adm1ToStore on the loaded places (the specimen upload, SpecimenUploadParse.parseLine). Null before they are loaded. */
    public static @Nullable Adm1 getAdm1ToStore(String adm1, String country) {
        return adm1ToStore(adm1CountryMap, adm1SpellingMap, adm1, country);
    }

    public static String getRegionsDisplay() {
        String newLine = "\r\n";
        String indent = "  ";
        StringBuilder display = new StringBuilder();
        for (Region region : s_regions) {
            display.append(newLine).append(region);
            for (Subregion subregion : region.getSubregions()) {
                display.append(newLine).append(indent).append(subregion);
                for (Country country : subregion.getLiveCountries()) {
                    display.append(newLine).append(indent).append(indent).append(country);
                    for (Adm1 adm1 : country.getAllAdm1s()) {
                        display.append(newLine).append(indent).append(indent).append(indent).append(adm1);
                    }
                }
            }
        }
        return display.toString();
    }

    public static String getGeoregionsDisplayHtml() {
        String newLine = "<br>";
        String indent = "&nbsp;&nbsp;&nbsp;&nbsp;";
        StringBuilder display = new StringBuilder("<h3>Georegions</h3><br>");
        for (Region region : s_regions) {
            display.append(newLine).append(region.getTag());
            for (Subregion subregion : region.getSubregions()) {
                display.append(newLine).append(indent).append(subregion.getTag());
                for (Country country : subregion.getLiveCountries()) {
                    if (country.getIsValid()) {
                        display.append(newLine).append(indent).append(indent).append(country.getTag());
                        display.append(" - ").append(country.getBioregion()).append(" + ").append(country.getSpecimenCount());
                    }
                    for (Adm1 adm1 : country.getValidAdm1s()) {
                        display.append(newLine).append(indent).append(indent).append(indent).append(adm1.getTag());
                    }
                }
            }
        }
        return display.toString();
    }

    /**
     * The bioregion the specimen upload stores for a country and state (adm1). The valid countries and states, the
     * list on bioregionCountryList.do, are AntWeb's definition (Brian Fisher, 2026-11-10): the state's bioregion when
     * the state is valid, or is an old name that points to a valid state, and has exactly one; otherwise the
     * country's when the country has exactly one; otherwise null (the upload then keeps the bioregion of the
     * curator's file when that is a bioregion name). A row for an old state name that points to no valid state
     * gives nothing, whatever bioregion it holds: such rows were filled with the country's first bioregion when
     * they were made. The same rule as decide() in tools/place/place_fix.py, which corrects the specimens already
     * stored.
     * The country too is the valid country: the row itself when it is valid, the valid row an old name points to
     * otherwise (USA: United States), and its bioregion is read from that row, whoever calls (review of PR #341,
     * 2026-11-10; until then the row was read by the name as written, so an old name gave its own row's bioregion,
     * often blank, and the function was right only because the upload replaces an old name before it asks:
     * SpecimenUploadParse.parseLine, the one caller, which the TaxonWorks upload goes through as well). A country row
     * that is not valid and points to no valid country gives nothing, like such a state's row. The cases are pinned on
     * both sides: PlaceBioregionTest and tests/unit/test_place_fix.py.
     */
    public static String getGeolocaleBioregion(String countryName, String adm1Name) {
        return geolocaleBioregion(countryNameMap, adm1CountryMap, countryName, adm1Name);
    }

    /** getGeolocaleBioregion on given maps (all country names; adm1 name and country name); the tests call it without a database. */
    public static @Nullable String geolocaleBioregion(Map<String, Country> countryNames, MultiKeyMap<String, Adm1> adm1s,
                                                      String countryName, String adm1Name) {
        if (countryNames == null) return null;
        String useBioregion = null;

        Country validCountry = validCountry(countryNames, countryName);
        if (validCountry != null && !validCountry.isValid()) validCountry = null;   // an old name that points to a row that is not valid
        Adm1 adm1 = validCountry == null || adm1Name == null ? null : validAdm1(adm1s, adm1Name, validCountry.getName());
        if (adm1 != null) {
            useBioregion = adm1.getTheOneBioregion();
        }
        if (useBioregion == null && validCountry != null) {
            useBioregion = validCountry.getTheOneBioregion();
        }
        return useBioregion;
    }


    public static String getAdm1CountryData() {
        StringBuilder adm1CountryData = new StringBuilder();

        ArrayList<Geolocale> geolocales = GeolocaleMgr.getGeolocales();
        ArrayList<Region> regions = GeolocaleMgr.getDeepRegions();

        for (Region region : regions) {

            for (Subregion subregion : region.getSubregions()) {

                for (Country country : subregion.getAllCountries()) {
                    if (!country.isValid()) continue;
                    for (Adm1 adm1 : country.getAllAdm1s()) {
                        if (adm1.getIsValid()) {
                            String line = adm1 + "\t" + country + "\r";
                            adm1CountryData.append(line);
                        }
                    }
                }
            }
        }
        return adm1CountryData.toString();
    }


    public static String getAcceptedAdm1CountryData() {
        StringBuilder adm1CountryData = new StringBuilder();

        ArrayList<Region> regions = GeolocaleMgr.getDeepRegions();

        for (Region region : regions) {

            for (Subregion subregion : region.getSubregions()) {

                for (Country country : subregion.getAllCountries()) {
                    if (!country.isValid()) continue;
                    for (Adm1 adm1 : country.getAllAdm1s()) {
                        if (!adm1.isValid() && adm1.getValidName() == null) continue;
                        String line = adm1 + "\t" + country + "\r";
                        adm1CountryData.append(line);
                    }
                }
            }
        }
        return adm1CountryData.toString();
    }

    public static boolean isAccepted(Adm1 candidate) {
        ArrayList<Region> regions = GeolocaleMgr.getDeepRegions();

        for (Region region : regions) {

            for (Subregion subregion : region.getSubregions()) {

                for (Country country : subregion.getAllCountries()) {
                    if (!country.isValid()) continue;
                    for (Adm1 adm1 : country.getAllAdm1s()) {
                        if (!adm1.isValid() && adm1.getValidName() == null) continue;
                        if (candidate.getId() == adm1.getId()) return true;
                    }
                }
            }
        }
        return false;
    }

    /*
         Because Hawaii is in a separate bioregion from United States we treat it as a country
        (stored in Geolocale table with georank = "country".
    */

    private static volatile ArrayList<Country> islands = new ArrayList<>();

    public static ArrayList<Country> getIslands() {
        return islands;
    }

    public static Country getIsland(String element) {
        for (Country island : islands) {
            if (island.getName().equals(element)) {
                return island;
            }
        }
        return null;
    }

    public static boolean isIsland(String name) {
        return getIsland(name) != null;
    }

    public static Country getValidIsland(String name) {
        Country validIsland = null;
        Country island = getIsland(name);
        if (island != null) {
            if (island.isValid()) {
                validIsland = island;
            } else {
                validIsland = getIsland(island.getValidName());
            }
        }
        //A.log("getValidIsland() name:" + name + " island:" + validIsland);
        return validIsland;
    }

    /**
     * The country an uploaded record is filed under when its country or adm1 names a place AntWeb treats as a country
     * of its own (Brian Fisher, 2026-11-11: an oceanic island with its own ant fauna is its own country; RecordPlace):
     * United States + Hawaii or Oahu: Hawaii; Ecuador + Galapagos: Galapagos Islands. Null for every other record and
     * before the places are loaded.
     */
    public static @Nullable org.calacademy.antweb.upload.RecordPlace getRecordPlace(String country, String adm1) {
        return org.calacademy.antweb.upload.RecordPlace.of(countryNameMap, adm1CountryMap, adm1List, country, adm1);
    }

    /**
     * Where the AntCat import files a name with this type locality, given the valid country of the text before the
     * parentheses (getValidCountry, as the import always resolved it): "Ecuador (Galapagos Is)": Galapagos Islands, by
     * the upload's rule for the place in the parentheses; "Indonesia (Java)": Indonesia. parents: getOwnCountryParents(),
     * once per import. Null when the country is null (AntcatLocality, 2026-11-12).
     */
    public static @Nullable org.calacademy.antweb.upload.AntcatLocality.Filing getAntcatFiling(Set<String> parents, Country before, String locality) {
        return org.calacademy.antweb.upload.AntcatLocality.filing(countryNameMap, adm1CountryMap, adm1List, parents, before, locality);
    }

    /** The countries that have places which are countries of their own (United States, Ecuador, Mauritius): AntcatLocality. */
    public static Set<String> getOwnCountryParents() {
        return org.calacademy.antweb.upload.AntcatLocality.parentsOfOwnCountries(countryNameMap, adm1CountryMap, adm1List);
    }

    /**
     * The valid islands whose political parent (geolocale.country) is this country: Hawaii for United States, Galapagos
     * Islands for Ecuador. They have their own pages and their specimens are not the country's (Brian Fisher,
     * 2026-11-11); the country's page says so (Country.ownPagesNote).
     */
    public static List<Country> getIslandsOf(String countryName) {
        return islandsOf(islands, countryName);
    }

    /** getIslandsOf on a given list of islands; the tests call it without a database. */
    public static List<Country> islandsOf(Collection<Country> islands, String countryName) {
        List<Country> list = new ArrayList<>();
        if (islands == null || countryName == null) return list;
        for (Country island : islands) {
            if (island != null && island.isValid() && island.isIsland() && island.getName() != null
                    && countryName.equals(island.getCountry()) && !countryName.equals(island.getName())) list.add(island);
        }
        list.sort(Comparator.comparing(Country::getName));
        return list;
    }

    /**
     * The current name of a country that a link names by an old name (2026-11-10, OldPlaceNames): when AntWeb has
     * the name as a not-valid country whose valid name is a valid country, that country's name ("USA": "United
     * States"). Null when the name is a valid country, is not known, or is an old name without a valid name: such a
     * link is left as it is. Names are compared exactly, as everywhere in the places.
     */
    public static @Nullable String currentCountryName(String name) {
        return currentCountryName(countryNameMap, name);
    }

    /** currentCountryName on a given map of country names (all names, not just valid ones); the tests call it without a database. */
    public static @Nullable String currentCountryName(Map<String, Country> countryNames, String name) {
        if (countryNames == null || name == null) return null;
        Country old = countryNames.get(name);
        if (old == null || old.isValid() || noValidName(old.getValidName())) return null;
        Country current = countryNames.get(old.getValidName());
        if (current == null || !current.isValid() || name.equals(current.getName())) return null;
        return current.getName();
    }

    /**
     * The current name of an adm1 (state) of a valid country that a link names by an old name: when the country has
     * the name as a not-valid adm1 whose valid name is a valid adm1 of the same country, that adm1's name ("MA" in
     * United States: "Massachusetts"). Null otherwise, as currentCountryName.
     */
    public static @Nullable String currentAdm1Name(String adm1Name, String countryName) {
        return currentAdm1Name(adm1CountryMap, adm1Name, countryName);
    }

    /** currentAdm1Name on a given map (key: adm1 name, country name); the tests call it without a database. */
    public static @Nullable String currentAdm1Name(MultiKeyMap<String, Adm1> adm1s, String adm1Name, String countryName) {
        if (adm1s == null || adm1Name == null || countryName == null) return null;
        Adm1 old = adm1s.get(adm1Name, countryName);
        if (old == null || old.isValid() || noValidName(old.getValidName())) return null;
        // through other old names too, as the upload reads them (2026-12-06: Durham -> Durham, County -> England)
        Adm1 current = validAdm1Exact(adm1s, adm1Name, countryName);
        if (current == null || !current.isValid() || adm1Name.equals(current.getName())) return null;
        return current.getName();
    }

    /** The valid name column also holds the text "none" (and "null") for no valid name. */
    private static boolean noValidName(String validName) {
        if (validName == null) return true;
        String v = validName.trim();
        return v.isEmpty() || "none".equalsIgnoreCase(v) || "null".equals(v);
    }


    /** The state of a state project: by its name, or, when that name has become an old name, the state it leads to
     *  (2026-11-20: states under their ISO 3166-2 names; Washington, D.C. is now District of Columbia). */
    private static @Nullable Geolocale projectAdm1(String adm1Name, String countryName) {
        Geolocale adm1 = getAdm1(adm1Name, countryName);
        if (adm1 != null) return adm1;
        Country country = getValidCountry(countryName);
        return country == null ? null : getValidAdm1(adm1Name, country.getName());
    }

    public static Overview getGeolocaleFromProjectName(String projectName) {

        // United States Adm1
        if ("alabamaants".equals(projectName)) return projectAdm1("Alabama", "United States");
        if ("alaskaants".equals(projectName)) return projectAdm1("Alaska", "United States");
        if ("arizonaants".equals(projectName)) return projectAdm1("Arizona", "United States");
        if ("arkansasants".equals(projectName)) return projectAdm1("Arkansas", "United States");
        if ("californiaants".equals(projectName)) return projectAdm1("California", "United States");
        if ("coloradoants".equals(projectName)) return projectAdm1("Colorado", "United States");
        if ("connecticutants".equals(projectName)) return projectAdm1("Connecticut", "United States");
        if ("delawareants".equals(projectName)) return projectAdm1("Delaware", "United States");
        if ("floridaants".equals(projectName)) return projectAdm1("Florida", "United States");
        if ("georgiaants".equals(projectName)) return projectAdm1("Georgia", "United States");
        if ("idahoants".equals(projectName)) return projectAdm1("Idaho", "United States");
        if ("illinoisants".equals(projectName)) return projectAdm1("Illinois", "United States");
        if ("indianaants".equals(projectName)) return projectAdm1("Indiana", "United States");
        if ("iowaants".equals(projectName)) return projectAdm1("Iowa", "United States");
        if ("kansasants".equals(projectName)) return projectAdm1("Kansas", "United States");
        if ("kentuckyants".equals(projectName)) return projectAdm1("Kentucky", "United States");
        if ("louisianaants".equals(projectName)) return projectAdm1("Louisiana", "United States");
        if ("maineants".equals(projectName)) return projectAdm1("Maine", "United States");
        if ("marylandants".equals(projectName)) return projectAdm1("Maryland", "United States");
        if ("massachusettsants".equals(projectName)) return projectAdm1("Massachusetts", "United States");
        if ("michiganants".equals(projectName)) return projectAdm1("Michigan", "United States");
        if ("minnesotaants".equals(projectName)) return projectAdm1("Minnesota", "United States");
        if ("mississippiants".equals(projectName)) return projectAdm1("Mississippi", "United States");
        if ("missouriants".equals(projectName)) return projectAdm1("Missouri", "United States");
        if ("montanaants".equals(projectName)) return projectAdm1("Montana", "United States");
        if ("nebraskaants".equals(projectName)) return projectAdm1("Nebraska", "United States");
        if ("nevadaants".equals(projectName)) return projectAdm1("Nevada", "United States");
        if ("newhampshireants".equals(projectName)) return projectAdm1("New Hampshire", "United States");
        if ("newjerseyants".equals(projectName)) return projectAdm1("New Jersey", "United States");
        if ("newmexicoants".equals(projectName)) return projectAdm1("New Mexico", "United States");
        if ("newyorkants".equals(projectName)) return projectAdm1("New York", "United States");
        if ("northcarolinaants".equals(projectName)) return projectAdm1("North Carolina", "United States");
        // the project is northdakotaants (the return was inside this comment until PR #291 run 2, so Ohio was never found)
        if ("northdakotaants".equals(projectName) || "northdakotaantsants".equals(projectName)) return projectAdm1("North Dakota", "United States");
        if ("ohioants".equals(projectName)) return projectAdm1("Ohio", "United States");
        if ("oklahomaants".equals(projectName)) return projectAdm1("Oklahoma", "United States");
        if ("oregonants".equals(projectName)) return projectAdm1("Oregon", "United States");
        if ("pennsylvaniaants".equals(projectName)) return projectAdm1("Pennsylvania", "United States");
        if ("rhodeislandants".equals(projectName)) return projectAdm1("Rhode Island", "United States");
        if ("southcarolinaants".equals(projectName)) return projectAdm1("South Carolina", "United States");
        if ("southdakotaants".equals(projectName)) return projectAdm1("South Dakota", "United States");
        if ("tennesseeants".equals(projectName)) return projectAdm1("Tennessee", "United States");
        if ("texasants".equals(projectName)) return projectAdm1("Texas", "United States");
        if ("utahants".equals(projectName)) return projectAdm1("Utah", "United States");
        if ("vermontants".equals(projectName)) return projectAdm1("Vermont", "United States");
        if ("virginiaants".equals(projectName)) return projectAdm1("Virginia", "United States");
        if ("washingtonants".equals(projectName)) return projectAdm1("Washington", "United States");
        if ("washingtondcants".equals(projectName)) return projectAdm1("Washington, D.C.", "United States");
        if ("westvirginiaants".equals(projectName)) return projectAdm1("West Virginia", "United States");
        if ("wisconsinants".equals(projectName)) return projectAdm1("Wisconsin", "United States");
        if ("wyomingants".equals(projectName)) return projectAdm1("Wyoming", "United States");

        // Other country adm1s
        if ("newsouthwalesants".equals(projectName)) return projectAdm1("New South Wales", "Australia");
        if ("southaustraliaants".equals(projectName) || "southaustrailiaants".equals(projectName)) return projectAdm1("South Australia", "Australia");
        if ("westernaustraliaants".equals(projectName)) return projectAdm1("Western Australia", "Australia");
        if ("queenslandants".equals(projectName)) return projectAdm1("Queensland", "Australia");
        if ("victoriaants".equals(projectName)) return projectAdm1("Victoria", "Australia");
        if ("northernterritoryants".equals(projectName)) return projectAdm1("Northern Territory", "Australia");
        if ("tasmaniaants".equals(projectName)) return projectAdm1("Tasmania", "Australia");
        if ("australiancapitalterritoryants".equals(projectName)) return projectAdm1("Australian Capital Territory", "Australia");
        if ("quebecants".equals(projectName)) return projectAdm1("Quebec", "Canada");
        if ("albertaants".equals(projectName)) return projectAdm1("Alberta", "Canada");
        if ("britishcolumbiaants".equals(projectName)) return projectAdm1("British Columbia", "Canada");
        if ("novascotiaants".equals(projectName)) return projectAdm1("Nova Scotia", "Canada");
        if ("ontarioants".equals(projectName)) return projectAdm1("Ontario", "Canada");
        if ("newbrunswickants".equals(projectName)) return projectAdm1("New Brunswick", "Canada");
        if ("saskatchewanants".equals(projectName)) return projectAdm1("Saskatchewan", "Canada");
        if ("manitobaants".equals(projectName)) return projectAdm1("Manitoba", "Canada");
        if ("newfoundlandandlabradorants".equals(projectName)) return projectAdm1("Newfoundland and Labrador", "Canada");
        if ("northwestterritoriesants".equals(projectName)) return projectAdm1("Northwest Territories", "Canada");
        if ("nunavutants".equals(projectName)) return projectAdm1("Nunavut", "Canada");
        if ("princeedwardislandants".equals(projectName)) return projectAdm1("Prince Edward Island", "Canada");
        if ("yukonants".equals(projectName)) return projectAdm1("Yukon", "Canada");

/*  Species lists found on live server, in antweb container, here: /mnt/antweb/web/workingdir
      The country species lists were:
    mexicoants_speciesList.txt
    serbiaants_speciesList.txt
    chinaants_speciesList.txt
    micronesiaants_speciesList.txt
    seychellesants_speciesList.txt
    albertaants_speciesList.txt
    greeceants_speciesList.txt
    sloveniaants_speciesList.txt
    alicanteants_speciesList.txt
    comorosants_speciesList.txt
    solomonsants_speciesList.txt
    costaricaants_speciesList.txt
    netherlandsants_speciesList.txt
    creteants_speciesList.txt
    indiaants_speciesList.txt
    newguineaants_speciesList.txt
    croatiaants_speciesList.txt
    czechants_speciesList.txt
    iranants_speciesList.txt
    newzealandants_speciesList.txt
    ecuadorants_speciesList.txt
    italyants_speciesList.txt
    kenyaants_speciesList.txt
    westernaustraliaants_speciesList.txt
    austriaants_speciesList.txt
    fijiants_speciesList.txt
    paraguayants_speciesList.txt
    macaronesiaants_speciesList.txt
    barrowants_speciesList.txt
    madants_speciesList.txt
    philippinesants_speciesList.txt
    tanzaniaants_speciesList.txt
    xishuangbannaants_speciesList.txt
    malagasyants_speciesList.txt
    belgiumants_speciesList.txt
    martiniqueants_speciesList.txt
    queenslandants_speciesList.txt
    borneoants_speciesList.txt
    franceants_speciesList.txt
    matogrossodosulants_speciesList.txt
    tokelauants_speciesList.txt
    britishcolumbiaants_speciesList.txt
    frenchpolynesiaants_speciesList.txt
    mauritiusants_speciesList.txt
    reunionants_speciesList.txt
    uaeants_speciesList.txt
    galapagosants_speciesList.txt
    mayotteants_speciesList.txt
    saudiants_speciesList.txt
*/


        // ... incomplete list

        // countries
        String maybeCountry = Formatter.initCap(projectName);
        if (maybeCountry == null) return null;
        int i = maybeCountry.indexOf("ants");
        if (i > 0) maybeCountry = maybeCountry.substring(0, i);
        Country country = GeolocaleMgr.getCountry(maybeCountry);
        //A.log("maybeCountry:" + maybeCountry + " country:" + country);
        if (country != null) return country;

        // Countries that have spaces in names.
        if ("matogrossodosulants".equals(projectName)) return GeolocaleMgr.getCountry("Mato Grosso do Sul");
        if ("matogrossoants".equals(projectName)) return GeolocaleMgr.getCountry("Mato Grosso");
        if ("costaricaants".equals(projectName)) return GeolocaleMgr.getCountry("Costa Rica");

        // Why are these showing up in logs as unfound?
        if ("creteants".equals(projectName)) return GeolocaleMgr.getCountry("Crete");
        if ("alicanteants".equals(projectName)) return GeolocaleMgr.getCountry("Alicante");

        return null;
    }

}

