package test.org.calacademy.antweb.upload;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.LinkedHashMap;
import java.util.Map;

import junit.framework.TestCase;

import org.apache.commons.collections4.map.MultiKeyMap;
import org.calacademy.antweb.Genus;
import org.calacademy.antweb.Group;
import org.calacademy.antweb.Login;
import org.calacademy.antweb.Subfamily;
import org.calacademy.antweb.Taxon;
import org.calacademy.antweb.geolocale.Adm1;
import org.calacademy.antweb.geolocale.Country;
import org.calacademy.antweb.geolocale.Geolocale;
import org.calacademy.antweb.geolocale.Region;
import org.calacademy.antweb.upload.AntwebUpload;
import org.calacademy.antweb.upload.MessageMgr;
import org.calacademy.antweb.util.GeolocaleMgr;
import org.calacademy.antweb.util.GroupMgr;
import org.calacademy.antweb.util.TaxonMgr;

/**
 * The upload's own line parser (SpecimenUploadParse.parseLine) on records of islands that are their own country
 * (Brian Fisher, 2026-11-11: "An oceanic island or archipelago with its own ant fauna is its own country in AntWeb. Its
 * specimens never count toward the political parent."). IslandCountryTest tests the rule (RecordPlace); this test runs
 * a file's header and lines through parseLine itself and reads the specimen it would store: country, island_country,
 * adm1, region, subregion, bioregion, and the red flag of the bounds check.
 *
 * No database. parseLine reads the places, taxa and groups AntWeb keeps in memory (GeolocaleMgr, TaxonMgr, GroupMgr);
 * the test puts production's place rows of 2026-11-11 there (the private caches, by reflection: there is no other way
 * in without a database) and puts back what was there afterwards. The upload object is made with no connection;
 * parseLine does not use one.
 *
 * Region and subregion (automatic review, 2026-11-11): the island row's value where it has one, otherwise the record
 * keeps the value of the country its file wrote, and the text "none" is never stored: the rule of
 * tools/place/island_countries.py for the specimens already stored (RecordPlace.rowValueOr).
 */
public class IslandParseLineTest extends TestCase {

    private static final String HEADER = "specimencode\tsubfamily\tgenus\tspecies\tcountry\tadm1\tloclatitude\tloclongitude";

    private final Map<String, Country> countries = new LinkedHashMap<>();
    private final MultiKeyMap<String, Adm1> adm1s = new MultiKeyMap<>();
    private final ArrayList<Adm1> adm1Rows = new ArrayList<>();
    private final Map<Field, Object> before = new LinkedHashMap<>();
    private Object upload;
    private Group group;
    private int line;

    private Country country(int id, String name, String region, String subregion, String politicalParent, boolean island, boolean valid,
                            String validName, String bioregion, String box) {
        Country c = new Country();
        c.setId(id);
        c.setName(name);
        c.setGeorank("country");
        c.setParent(subregion);
        c.setRegion(region);
        c.setSubregion(subregion);
        c.setCountry(politicalParent);
        c.setIsIsland(island);
        c.setIsValid(valid);
        c.setValidName(validName);
        c.setBioregion(bioregion);
        c.setBoundingBox(box);
        countries.put(name, c);
        return c;
    }

    private void adm1(int id, String name, String parent, boolean valid, String validName, String bioregion) {
        Adm1 a = new Adm1();
        a.setId(id);
        a.setName(name);
        a.setGeorank("adm1");
        a.setParent(parent);
        a.setIsValid(valid);
        a.setValidName(validName);
        a.setBioregion(bioregion);
        adm1s.put(name, parent, a);
        adm1Rows.add(a);
    }

    private void set(Class<?> owner, String field, Object value) throws Exception {
        Field f = owner.getDeclaredField(field);
        f.setAccessible(true);
        if (!before.containsKey(f)) before.put(f, f.get(null));
        f.set(null, value);
    }

    /** The places in memory, from the rows of this test (again after a test changed a row). */
    private void placesInMemory() throws Exception {
        ArrayList<Country> islands = new ArrayList<>();
        for (Country c : countries.values()) if (c.isIsland()) islands.add(c);
        ArrayList<Geolocale> all = new ArrayList<>(countries.values());
        all.addAll(adm1Rows);
        set(GeolocaleMgr.class, "s_regions", new ArrayList<Region>());
        set(GeolocaleMgr.class, "s_geolocales", all);
        set(GeolocaleMgr.class, "adm1List", adm1Rows);
        set(GeolocaleMgr.class, "countryNameMap", countries);
        set(GeolocaleMgr.class, "countrySpellingMap", GeolocaleMgr.countriesBySpelling(countries.values()));
        set(GeolocaleMgr.class, "adm1CountryMap", adm1s);
        set(GeolocaleMgr.class, "adm1SpellingMap", GeolocaleMgr.adm1sBySpelling(adm1Rows, adm1s));
        set(GeolocaleMgr.class, "islands", islands);
    }

    /** Production's rows of 2026-11-11 (boxes: Hawaii's and the Galapagos' own; the United States' holds Hawaii). */
    @Override
    protected void setUp() throws Exception {
        country(97, "United States", "Americas", "North America", null, false, true, "none", "Nearctic", "-179.2, 18.9, -66.9, 71.4");
        country(103, "Ecuador", "Americas", "South America", null, false, true, null, "Neotropical", "-92.1, -5.0, -75.2, 1.7");
        country(9, "Mauritius", "Africa", "Eastern Africa", null, false, true, null, "Malagasy", null);
        country(423, "Hawaii", "Oceania", "Polynesia", "United States", true, true, "none", "Oceania", "-160.5, 18.9, -154.8, 22.3");
        country(1721, "Galapagos Islands", "Americas", "South America", "Ecuador", true, true, null, "Neotropical", "-92.05, -1.4101, -89.2402, 1.70");
        country(1732, "Galapagos", null, "South America", "Galapagos", true, false, "Galapagos Islands", "Neotropical", null);
        country(8864, "Galápagos", null, "South America", null, true, false, "Galapagos Islands", "Neotropical", null);
        country(12, "Reunion", "Africa", "Eastern Africa", "Reunion", false, true, null, "Malagasy", null);
        country(8865, "Rodrigues", "Africa", "Eastern Africa", null, false, true, null, "Malagasy", null);
        country(98, "Mexico", "Americas", "Central America", null, false, true, null, "Neotropical", null);
        country(160, "Liberia", "Africa", "Western Africa", null, false, true, null, "Afrotropical", null);
        adm1(620, "Galapagos", "Ecuador", false, "Galapagos Islands", "Neotropical");
        adm1(2394, "Galápagos", "Ecuador", false, "Galapagos Islands", "Neotropical");
        adm1(1017, "Oahu", "United States", false, "Hawaii", "Nearctic");
        adm1(691, "Rodrigues", "Mauritius", false, "Rodrigues", "Malagasy");      // after the tool gave it its valid name
        adm1(446, "California", "United States", true, null, "Nearctic");
        adm1(5562, "Nimba", "Liberia", true, null, "Afrotropical");                // merged 2026-11-19: Nimba County leads to Nimba
        adm1(3042, "Nimba County", "Liberia", false, "Nimba", "Afrotropical");
        placesInMemory();

        Subfamily myrmicinae = new Subfamily();
        myrmicinae.setFamily("formicidae");
        myrmicinae.setSubfamily("myrmicinae");
        myrmicinae.setStatus("valid");
        myrmicinae.setRank("subfamily");
        Genus pheidole = new Genus();
        pheidole.setFamily("formicidae");
        pheidole.setSubfamily("myrmicinae");
        pheidole.setGenus("pheidole");
        pheidole.setStatus("valid");
        pheidole.setRank("genus");
        HashMap<String, Taxon> genera = new HashMap<>();
        genera.put("myrmicinaepheidole", pheidole);
        HashMap<String, Taxon> taxa = new HashMap<>(genera);
        taxa.put("myrmicinae", myrmicinae);
        set(TaxonMgr.class, "s_subfamilies", new ArrayList<Taxon>(Arrays.asList(myrmicinae)));
        set(TaxonMgr.class, "s_genera", genera);
        set(TaxonMgr.class, "s_species", new HashMap<String, Taxon>());
        set(TaxonMgr.class, "s_taxa", taxa);

        group = new Group();
        group.setId(21);
        group.setName("Test group");
        set(GroupMgr.class, "s_groups", new ArrayList<Group>(Arrays.asList(group)));

        Constructor<?> make = Class.forName("org.calacademy.antweb.upload.SpecimenUpload").getDeclaredConstructor(java.sql.Connection.class);
        make.setAccessible(true);
        upload = make.newInstance((java.sql.Connection) null);
    }

    @Override
    protected void tearDown() throws Exception {
        for (Map.Entry<Field, Object> e : before.entrySet()) e.getKey().set(null, e.getValue());
    }

    private Method method(String name, Class<?>... types) throws Exception {
        for (Class<?> c = upload.getClass(); c != null; c = c.getSuperclass()) {
            try {
                Method m = c.getDeclaredMethod(name, types);
                m.setAccessible(true);
                return m;
            } catch (NoSuchMethodException e) {
                // the class above
            }
        }
        throw new NoSuchMethodException(name);
    }

    /** One line of a file with HEADER, through the upload's own column mapping and parseLine: the specimen to store. */
    @SuppressWarnings("unchecked")
    private Hashtable<String, Object> parse(String country, String adm1, String lat, String lon) throws Exception {
        ArrayList<String> columns = (ArrayList<String>) method("getSpecimenColumns", String.class).invoke(upload, HEADER);
        ArrayList<String> others = (ArrayList<String>) method("getOtherColumns", String.class).invoke(upload, HEADER);
        Login curator = new Login();
        curator.setGroupId(group.getId());
        Hashtable<String, Object> specimen = new Hashtable<>();
        ++line;
        String theLine = "test" + String.format("%07d", line) + "\tmyrmicinae\tpheidole\tmegacephala\t" + country + "\t" + adm1 + "\t" + lat + "\t" + lon;
        Object error = method("parseLine", String.class, int.class, Hashtable.class, Hashtable.class, ArrayList.class, ArrayList.class,
            String.class, Login.class).invoke(upload, theLine, line, specimen, new Hashtable<String, Object>(), others, columns, "islands.txt", curator);
        assertNull(country + " + " + adm1 + ": " + error, error);
        assertEquals("myrmicinaepheidole megacephala", specimen.get("taxon_name"));
        return specimen;
    }

    private Hashtable<String, Object> parse(String country, String adm1) throws Exception {
        return parse(country, adm1, "", "");
    }

    /** A line of a file that also has an adm2 column. */
    @SuppressWarnings("unchecked")
    private Hashtable<String, Object> parseWithAdm2(String country, String adm1, String adm2) throws Exception {
        String header = HEADER + "\tadm2";
        ArrayList<String> columns = (ArrayList<String>) method("getSpecimenColumns", String.class).invoke(upload, header);
        ArrayList<String> others = (ArrayList<String>) method("getOtherColumns", String.class).invoke(upload, header);
        Login curator = new Login();
        curator.setGroupId(group.getId());
        Hashtable<String, Object> specimen = new Hashtable<>();
        ++line;
        String theLine = "test" + String.format("%07d", line) + "\tmyrmicinae\tpheidole\tmegacephala\t" + country + "\t" + adm1 + "\t\t\t" + adm2;
        Object error = method("parseLine", String.class, int.class, Hashtable.class, Hashtable.class, ArrayList.class, ArrayList.class,
            String.class, Login.class).invoke(upload, theLine, line, specimen, new Hashtable<String, Object>(), others, columns, "uk.txt", curator);
        assertNull(country + " + " + adm1 + " + " + adm2 + ": " + error, error);
        return specimen;
    }

    /** country, island_country, adm1, region, subregion, bioregion ("-" where the specimen has none). */
    private static String place(Hashtable<String, Object> specimen) {
        StringBuilder out = new StringBuilder();
        for (String key : new String[] {"country", "island_country", "adm1", "region", "subregion", "bioregion"}) {
            out.append(out.length() == 0 ? "" : " | ").append(specimen.get(key) == null ? "-" : specimen.get(key));
        }
        return out.toString();
    }

    private String report() {
        MessageMgr messages = ((AntwebUpload) upload).getMessageMgr();
        messages.compileMessages(group);
        return messages.getMessagesReport();
    }

    static final String HAWAII = "Hawaii | Hawaii | - | Oceania | Polynesia | Oceania";
    static final String GALAPAGOS = "Galapagos Islands | Galapagos Islands | - | Americas | South America | Neotropical";

    public void testHawaiiInEveryFormAFileWrites() throws Exception {
        assertEquals(HAWAII, place(parse("United States", "Hawaii")));
        assertEquals(HAWAII, place(parse("Hawaii", "")));
        assertEquals("USA is respelled first", HAWAII, place(parse("united states", "Hawaii")));
        // Oahu (row 1017) is an old name of Hawaii: the record is Hawaii's and the adm1 goes
        assertEquals(HAWAII, place(parse("United States", "Oahu")));
        assertEquals(HAWAII, place(parse("Hawaii", "Oahu")));
        assertEquals(HAWAII, place(parse("Hawaii", "Hawaii")));
    }

    /**
     * An adm1 that is an island's name moves only a record of the island's political parent, of the island itself, or
     * with no country (review, 2026-11-12). Mexico + adm1 Hawaii stays Mexico, with the adm1 as written, and the
     * report lists it as a state Mexico does not have.
     */
    public void testAnIslandsNameAsTheAdm1OfAnotherCountry() throws Exception {
        assertEquals("Mexico | - | Hawaii | Americas | Central America | Neotropical", place(parse("Mexico", "Hawaii")));
        assertEquals("Mexico | - | Galapagos | Americas | Central America | Neotropical", place(parse("Mexico", "Galapagos")));
        assertEquals("United States | - | Galapagos Islands | Americas | North America | Nearctic", place(parse("United States", "Galapagos Islands")));
        String report = report();
        assertTrue(report, report.contains("<b>Not valid AntWeb adm1</b>") && report.contains("adm1Name=Hawaii&amp;countryName=Mexico")
            && report.contains("adm1Name=Galapagos&amp;countryName=Mexico") && report.contains("adm1Name=Galapagos+Islands&amp;countryName=United+States"));
        // no country in the file: the island by the adm1 (Hawaii), or through the country the adm1 belongs to (the
        // row Galapagos of Ecuador: the upload takes Ecuador, then the island)
        assertEquals(HAWAII, place(parse("", "Hawaii")));
        assertEquals(GALAPAGOS, place(parse("", "Galapagos")));
        assertEquals(HAWAII, place(parse("", "Oahu")));
    }

    public void testGalapagosInEveryFormAFileWrites() throws Exception {
        assertEquals(GALAPAGOS, place(parse("Ecuador", "Galapagos")));
        assertEquals(GALAPAGOS, place(parse("Ecuador", "Galápagos")));
        assertEquals(GALAPAGOS, place(parse("Galapagos Islands", "")));
        assertEquals("an old name of the island as the country", GALAPAGOS, place(parse("Galapagos", "")));
        assertEquals(GALAPAGOS, place(parse("Galápagos", "")));
    }

    /** An adm1 the island has no row for is kept as written, and is not reported as a state AntWeb does not know. */
    public void testAnAdm1TheIslandHasNoRowForIsKept() throws Exception {
        assertEquals("Hawaii | Hawaii | Maui | Oceania | Polynesia | Oceania", place(parse("Hawaii", "Maui")));
        assertEquals("Galapagos Islands | Galapagos Islands | Isabela | Americas | South America | Neotropical", place(parse("Galapagos Islands", "Isabela")));
        // the control: a state AntWeb does not know in a country that is not such a place is reported, as before
        assertEquals("United States | - | Atlantis | Americas | North America | Nearctic", place(parse("United States", "Atlantis")));
        // "Not valid AntWeb adm1" links each name to the adm1 manager (adm1Mgr.do?adm1Name=...)
        String report = report();
        assertTrue(report, report.contains("<b>Not valid AntWeb adm1</b>") && report.contains("adm1Name=Atlantis&amp;countryName=United+States"));
        assertFalse(report, report.contains("adm1Name=Maui") || report.contains("adm1Name=Isabela"));
    }

    /** A line with HEADER and the given taxon through parseLine: its error (null when it would be loaded). */
    private Object parseTaxon(String subfamily, String genus, String country, String adm1) throws Exception {
        return parseTaxon(subfamily, genus, "sp1", country, adm1);
    }

    private Object parseTaxon(String subfamily, String genus, String species, String country, String adm1) throws Exception {
        ArrayList<?> columns = (ArrayList<?>) method("getSpecimenColumns", String.class).invoke(upload, HEADER);
        ArrayList<?> others = (ArrayList<?>) method("getOtherColumns", String.class).invoke(upload, HEADER);
        Login curator = new Login();
        curator.setGroupId(group.getId());
        ++line;
        String theLine = "test" + String.format("%07d", line) + "\t" + subfamily + "\t" + genus + "\t" + species + "\t" + country + "\t" + adm1 + "\t\t";
        return method("parseLine", String.class, int.class, Hashtable.class, Hashtable.class, ArrayList.class, ArrayList.class,
            String.class, Login.class).invoke(upload, theLine, line, new Hashtable<String, Object>(), new Hashtable<String, Object>(), others, columns, "garbled.txt", curator);
    }

    /**
     * A line parseLine refuses after its adm1 check (a species name with a quote: invalidSpeciesName) adds nothing to
     * the email's count of adm1 names AntWeb does not know; a loaded line with the same adm1 does (review of #420).
     */
    public void testALineRefusedAfterThePlaceChecksIsNotCounted() throws Exception {
        MessageMgr messages = ((AntwebUpload) upload).getMessageMgr();
        int before = messages.getUnknownAdm1Count();
        assertNotNull(parseTaxon("myrmicinae", "pheidole", "mega\"cephala", "United States", "Lemuria"));
        assertEquals("a refused line is not counted", before, messages.getUnknownAdm1Count());
        parse("United States", "Lemuria");
        assertEquals("a loaded line is", before + 1, messages.getUnknownAdm1Count());
    }

    /** The codes the report keeps for one line of a section (MessageMgr.Test.codesByLine). */
    private int codesOf(String key, String reportLine) throws Exception {
        MessageMgr messages = ((AntwebUpload) upload).getMessageMgr();
        Method getTest = MessageMgr.class.getDeclaredMethod("getTest", String.class);
        getTest.setAccessible(true);
        Object test = getTest.invoke(messages, key);
        Field f = test.getClass().getDeclaredField("codesByLine");
        f.setAccessible(true);
        Object codes = ((Map<?, ?>) f.get(test)).get(reportLine);
        return codes == null ? 0 : ((org.calacademy.antweb.util.SpecimenCodes) codes).count();
    }

    /** Two long values with the same damaged place and different endings are two values for the email's count: the
     *  report shortens only what it shows (D-735; review of #557). */
    public void testLongGarbledValuesAreCountedByTheWholeValue() throws Exception {
        MessageMgr messages = ((AntwebUpload) upload).getMessageMgr();
        StringBuilder same = new StringBuilder("Li\u221a\u00a8ge ");
        while (same.length() < 150) same.append("the same words ");
        parse("United States", same + "ending one");
        parse("United States", same + "ending two");
        assertEquals("two different values", 2, messages.getGarbledCount());
        parse("United States", same + "ending one");
        assertEquals("a repeat is not counted again", 2, messages.getGarbledCount());
    }

    /**
     * Damaged accents (#420, reviews): each different value is counted once for the email and listed once in the report,
     * with the codes of every line that has it; a refused line is not counted; past GARBLED_SHOWN values only the count
     * grows.
     */
    public void testGarbledValuesInParseLine() throws Exception {
        MessageMgr messages = ((AntwebUpload) upload).getMessageMgr();
        String damaged = "Li\u221a\u00a8ge";      // "Liège" saved in one encoding and read in another
        for (int i = 0; i < 3; i++) {
            messages.setCurrentLine(line + 1);   // as SpecimenUpload's loop does before each parseLine
            parse("United States", damaged);
        }
        messages.setCurrentLine(0);
        assertEquals("one different value", 1, messages.getGarbledCount());
        assertEquals("the codes of all three lines", 3, codesOf(MessageMgr.garbledText, "adm1: " + damaged));
        Field lineCounts = MessageMgr.class.getDeclaredMethod("getTest", String.class).getReturnType().getDeclaredField("fileLineCounts");
        lineCounts.setAccessible(true);
        Method getTest = MessageMgr.class.getDeclaredMethod("getTest", String.class);
        getTest.setAccessible(true);
        assertEquals("and their file lines", Integer.valueOf(3),
            ((Map<?, ?>) lineCounts.get(getTest.invoke(messages, MessageMgr.garbledText))).get("adm1: " + damaged));
        // a refused line (a subfamily that is not an ant, with no ant genus) adds nothing
        assertNotNull(parseTaxon("pselaphinae", "batrisodes", "United States", "Namur\u221a\u00a9"));
        assertEquals("a refused line is not counted", 1, messages.getGarbledCount());
        assertEquals(0, codesOf(MessageMgr.garbledText, "adm1: Namur\u221a\u00a9"));
        // many different values: all counted, the first GARBLED_SHOWN listed
        for (int i = 0; i < 45; i++) parse("United States", "Place" + i + "\u221a\u00a9");
        assertEquals(46, messages.getGarbledCount());
        assertEquals("listed", 1, codesOf(MessageMgr.garbledText, "adm1: Place38\u221a\u00a9"));
        assertEquals("past the first 40: counted, not listed", 0, codesOf(MessageMgr.garbledText, "adm1: Place40\u221a\u00a9"));
        parse("United States", "Place44\u221a\u00a9");
        assertEquals("a repeat of a value not listed adds no code", 0, codesOf(MessageMgr.garbledText, "adm1: Place44\u221a\u00a9"));
        assertEquals(46, messages.getGarbledCount());
        // the report's section counts the values as the email does, not the 40 listed
        report();
        MessageMgr.ReportSection section = null;
        for (MessageMgr.ReportSection s : messages.reportSections()) if (MessageMgr.garbledText.equals(s.key)) section = s;
        assertNotNull(section);
        assertEquals("value", section.unit);
        assertEquals(46, section.count);
    }

    /** The report names a damaged value's column as the curator's file does (review of #420), and says what AntWeb reads CollXYAccuracy as (D-735). */
    public void testGarbledValueNamesTheFileColumn() throws Exception {
        String header = "SpecimenCode\tSubfamily\tGenus\tSpecies\tCountry\tAdm1\tLocLatitude\tLocLongitude\tCollXYAccuracy";
        method("setFileHeaders", String.class).invoke(upload, header);   // as importSpecimens: before the header is lowercased
        ArrayList<?> columns = (ArrayList<?>) method("getSpecimenColumns", String.class).invoke(upload, header.toLowerCase());
        ArrayList<?> others = (ArrayList<?>) method("getOtherColumns", String.class).invoke(upload, header.toLowerCase());
        try {
            Login curator = new Login();
            curator.setGroupId(group.getId());
            ++line;
            String damaged = "Li\u221a\u00a8ge";
            String theLine = "test" + String.format("%07d", line) + "\tmyrmicinae\tpheidole\tmegacephala\tUnited States\t" + damaged + "\t\t\t" + damaged;
            assertNull(method("parseLine", String.class, int.class, Hashtable.class, Hashtable.class, ArrayList.class, ArrayList.class,
                String.class, Login.class).invoke(upload, theLine, line, new Hashtable<String, Object>(), new Hashtable<String, Object>(), others, columns, "header.txt", curator));
            assertEquals(1, codesOf(MessageMgr.garbledText, "Adm1: " + damaged));
            assertEquals(1, codesOf(MessageMgr.garbledText, "CollXYAccuracy (read as Collection notes): " + damaged));   // D-735: what AntWeb reads it as
            assertEquals(0, codesOf(MessageMgr.garbledText, "CollXYAccuracy: " + damaged));
            assertEquals(0, codesOf(MessageMgr.garbledText, "collectionnotes: " + damaged));
        } finally {
            method("setFileHeaders", String.class).invoke(upload, (Object) null);
        }
    }

    /** A byte-order mark and quotes around a header are not shown as part of the column's name (review of #420). */
    public void testFileHeaderDropsByteOrderMarkAndQuotes() throws Exception {
        method("setFileHeaders", String.class).invoke(upload, "\uFEFFSpecimenCode\t\"Adm1\"\t'Country'\t \tGenus");
        try {
            java.lang.reflect.Method head = method("fileHeader", int.class, String.class);
            assertEquals("SpecimenCode", head.invoke(upload, 0, "code"));
            assertEquals("Adm1", head.invoke(upload, 1, "adm1"));
            assertEquals("Country", head.invoke(upload, 2, "country"));
            assertEquals("collectionnotes", head.invoke(upload, 3, "collectionnotes"));   // blank header: AntWeb's name
            assertEquals("caste", head.invoke(upload, 9, "caste"));                       // past the header: AntWeb's name
        } finally {
            method("setFileHeaders", String.class).invoke(upload, (Object) null);
        }
    }

    /** Mauritius + adm1 Rodrigues: the country Rodrigues (not flagged as an island: no island_country). */
    public void testRodriguesOfMauritius() throws Exception {
        assertEquals("Rodrigues | - | - | Africa | Eastern Africa | Malagasy", place(parse("Mauritius", "Rodrigues")));
        assertEquals("Rodrigues | - | - | Africa | Eastern Africa | Malagasy", place(parse("Rodrigues", "")));
        assertEquals("Mauritius | - | - | Africa | Eastern Africa | Malagasy", place(parse("Mauritius", "")));
    }

    public void testEveryOtherRecordIsStoredAsBefore() throws Exception {
        assertEquals("United States | - | California | Americas | North America | Nearctic", place(parse("United States", "California")));
        assertEquals("Ecuador | - | - | Americas | South America | Neotropical", place(parse("Ecuador", "")));
        assertEquals("Reunion | - | - | Africa | Eastern Africa | Malagasy", place(parse("Reunion", "")));
    }

    /**
     * The island row has no region or subregion (null, blank, or the text "none" or "null"): the record keeps those of
     * the country its file wrote, as the one-time update keeps the stored specimen's (new_value in
     * tools/place/island_countries.py). The text "none" is never stored. Before: the value was removed on null and
     * "none" was stored.
     */
    public void testAnIslandRowWithoutRegionKeepsTheRecordsOwn() throws Exception {
        Country hawaii = countries.get("Hawaii");
        for (String none : new String[] {null, "", "none", "null", " None "}) {
            hawaii.setRegion(none);
            hawaii.setSubregion(none);
            assertEquals("row value [" + none + "]", "Hawaii | Hawaii | - | Americas | North America | Oceania", place(parse("United States", "Hawaii")));
            assertEquals("row value [" + none + "]", "Hawaii | Hawaii | - | Americas | North America | Oceania", place(parse("United States", "Oahu")));
            // the file wrote the island itself: there is no other value, and none is stored
            assertEquals("row value [" + none + "]", "Hawaii | Hawaii | - | - | - | Oceania", place(parse("Hawaii", "")));
        }
        // one of the two
        hawaii.setRegion("Oceania");
        hawaii.setSubregion("none");
        assertEquals("Hawaii | Hawaii | - | Oceania | North America | Oceania", place(parse("United States", "Hawaii")));
    }

    /**
     * The coordinates of an island's record are checked against the island's own bounding box (before: the political
     * parent's). San Francisco lies in the box of the United States and outside Hawaii's.
     */
    public void testCoordinatesAreCheckedAgainstTheIslandsBox() throws Exception {
        Hashtable<String, Object> honolulu = parse("United States", "Hawaii", "21.3", "-157.86");
        assertEquals(HAWAII, place(honolulu));
        assertNull("inside Hawaii's box", honolulu.get("flag"));

        Hashtable<String, Object> wrong = parse("United States", "Hawaii", "37.77", "-122.42");
        assertEquals(HAWAII, place(wrong));
        assertEquals("red", wrong.get("flag"));
        assertEquals(MessageMgr.latLonNotInCountryBounds, wrong.get("issue"));

        Hashtable<String, Object> mainland = parse("United States", "California", "37.77", "-122.42");
        assertNull(mainland.get("flag"));

        // the Galapagos box as widened on 2026-11-11; a point on the mainland of Ecuador is outside it
        assertNull(parse("Ecuador", "Galapagos", "-0.74", "-90.3").get("flag"));
        assertEquals("red", parse("Ecuador", "Galapagos", "-1.677", "-79.645").get("flag"));
        assertNull(parse("Ecuador", "", "-1.677", "-79.645").get("flag"));
    }

    /**
     * 2026-11-19: an old state name, or a valid state or old name written with other capitals, accents, blanks or
     * punctuation, is stored as the valid state (Nimba County -> Nimba), and the report lists it under "adm1 recognized
     * under another name" (until 2026-11-21 "State stored under AntWeb's name"). Before, the valid state was found but
     * the uploaded name stored.
     */
    public void testAnOldStateNameIsStoredAsTheValidState() throws Exception {
        String nimba = "Liberia | - | Nimba | Africa | Western Africa | Afrotropical";
        assertEquals(nimba, place(parse("Liberia", "Nimba")));
        assertEquals(nimba, place(parse("Liberia", "Nimba County")));
        assertEquals(nimba, place(parse("Liberia", "NIMBA COUNTY")));
        assertEquals(nimba, place(parse("Liberia", "nimba")));
        String report = report();
        assertTrue(report, report.contains("adm1 recognized under another name") && report.contains("Liberia: Nimba County -&gt; Nimba")
            && report.contains("Liberia: NIMBA COUNTY -&gt; Nimba"));
        assertFalse(report, report.contains("Liberia: Nimba -&gt;"));
        assertFalse(report, report.contains("adm1Name=Nimba"));
        // 2026-11-20: "nimba" is Nimba written otherwise: its own section, after the other names, not a correction
        int names = report.indexOf("adm1 recognized under another name"), spelling = report.indexOf("adm1 written with other capitals");
        assertTrue(report, names >= 0 && spelling > names && report.indexOf("Liberia: nimba -&gt; Nimba") > spelling
            && report.indexOf("Liberia: Nimba County -&gt; Nimba") < spelling);
        assertFalse(MessageMgr.CORRECTED.contains(MessageMgr.adm1SpellingStored));
    }

    /**
     * Brian Fisher, 2026-12-05 (adm0, adm1, adm2 are a place hierarchy): a United Kingdom county in the Adm1 column is
     * stored as adm1 = its nation, adm2 = the county. Review of #428 (second): through parseLine itself, so that the
     * specimen to store is checked (the helpers are tested in Adm1SpellingTest): the county by its name or written
     * otherwise, the file's own adm2 kept, and the report lists it under its own heading, not as another name of England.
     */
    public void testAUnitedKingdomCountyInTheAdm1ColumnIsStoredUnderItsNationWithTheCountyAsAdm2() throws Exception {
        country(77, "United Kingdom", "Europe", "Northern Europe", null, false, true, null, "Palearctic", null);
        adm1(9001, "England", "United Kingdom", true, null, "Palearctic");
        adm1(9002, "Kent", "United Kingdom", false, "England", "Palearctic");
        adm1s.get("Kent", "United Kingdom").setSource(GeolocaleMgr.ADM2_SOURCE);
        adm1(9003, "Eng.", "United Kingdom", false, "England", "Palearctic");      // another name of England itself
        // review of #432: another name of a county, through parseLine (stored adm2 and report section)
        adm1(9004, "Durham, County", "United Kingdom", false, "England", "Palearctic");
        adm1s.get("Durham, County", "United Kingdom").setSource(GeolocaleMgr.ADM2_SOURCE);
        adm1(9005, "Durham", "United Kingdom", false, "Durham, County", "Palearctic");
        adm1s.get("Durham", "United Kingdom").setSource(GeolocaleMgr.ADM2_SOURCE);
        placesInMemory();

        for (String written : new String[] {"Durham", "DURHAM", "Durham, County"}) {
            Hashtable<String, Object> durham = parse("United Kingdom", written);
            assertEquals(written, "England", durham.get("adm1"));
            assertEquals(written, "Durham, County", durham.get("adm2"));
        }
        assertEquals("Durham, County", parseWithAdm2("United Kingdom", "Durham", "Durham").get("adm2"));
        Hashtable<String, Object> kent = parse("United Kingdom", "Kent");
        assertEquals("England", kent.get("adm1"));
        assertEquals("Kent", kent.get("adm2"));
        Hashtable<String, Object> capitals = parse("United Kingdom", "KENT");
        assertEquals("England", capitals.get("adm1"));
        assertEquals("the county under AntWeb's name of it", "Kent", capitals.get("adm2"));
        Hashtable<String, Object> noAdm2 = parseWithAdm2("United Kingdom", "Kent", "");
        assertEquals("England", noAdm2.get("adm1"));
        assertEquals("Kent", noAdm2.get("adm2"));
        Hashtable<String, Object> own = parseWithAdm2("United Kingdom", "Kent", "Canterbury");
        assertEquals("England", own.get("adm1"));
        assertEquals("the county is the adm2; the file's finer place is not kept (Brian Fisher, 2026-12-06)", "Kent", own.get("adm2"));
        assertEquals("the same county written otherwise in the file's adm2", "Kent", parseWithAdm2("United Kingdom", "Kent", "KENT").get("adm2"));
        Hashtable<String, Object> england = parseWithAdm2("United Kingdom", "England", "Kent");
        assertEquals("England", england.get("adm1"));
        assertEquals("Kent", england.get("adm2"));
        Hashtable<String, Object> plain = parse("United Kingdom", "England");
        assertEquals("England", plain.get("adm1"));
        assertNull("no adm2 is made up", plain.get("adm2"));
        Hashtable<String, Object> other = parse("United Kingdom", "Eng.");
        assertEquals("England", other.get("adm1"));
        assertNull("another name of the adm1 is not an adm2", other.get("adm2"));
        assertNull("an old name elsewhere is not an adm2", parse("Liberia", "Nimba County").get("adm2"));

        String report = report();
        int finer = report.indexOf("adm2 written in the Adm1 column"), names = report.indexOf("adm1 recognized under another name");
        assertTrue(report, finer >= 0 && names >= 0);
        String finerPart = finer < names ? report.substring(finer, names) : report.substring(finer);
        String namesPart = names < finer ? report.substring(names, finer) : report.substring(names);
        assertTrue(finerPart, finerPart.contains("United Kingdom: Kent -&gt; England (adm1), Kent kept as adm2")
            && finerPart.contains("United Kingdom: KENT -&gt; England (adm1), Kent kept as adm2")
            && finerPart.contains("United Kingdom: Kent -&gt; England (adm1), Kent kept as adm2; your adm2 Canterbury is not kept"));
        assertTrue(finerPart, finerPart.contains("United Kingdom: Durham -&gt; England (adm1), Durham, County kept as adm2")
            && finerPart.contains("United Kingdom: DURHAM -&gt; England (adm1), Durham, County kept as adm2")
            && finerPart.contains("United Kingdom: Durham -&gt; England (adm1), adm2 Durham, County"));
        assertFalse(finerPart, finerPart.contains("Durham is not kept"));
        assertFalse(namesPart, namesPart.contains("Kent") || namesPart.contains("KENT") || namesPart.contains("Durham"));
        assertTrue(namesPart, namesPart.contains("United Kingdom: Eng. -&gt; England") && namesPart.contains("Liberia: Nimba County -&gt; Nimba"));
    }

    /** The caches are put back: another test in the same run sees what it would have seen. */
    public void testThePlacesInMemoryArePutBack() throws Exception {
        Object mine = GeolocaleMgr.getCountry("Hawaii");
        assertSame(countries.get("Hawaii"), mine);
        tearDown();
        assertNotSame(mine, GeolocaleMgr.getCountry("Hawaii"));
        setUp();
    }
}
