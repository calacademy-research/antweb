package test.org.calacademy.antweb.util;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import junit.framework.TestCase;

import org.apache.commons.collections4.map.MultiKeyMap;
import org.calacademy.antweb.geolocale.Adm1;
import org.calacademy.antweb.upload.MessageMgr;
import org.calacademy.antweb.upload.SpecimenUploadParse;
import org.calacademy.antweb.util.GeolocaleMgr;

/**
 * The state (adm1) the specimen upload stores (2026-11-19). That day 269 duplicate valid states (one row from the 2021
 * Geonames load, one from the Geonet load: Nimba County and Nimba, Grand-Est and Grand Est) were merged: the duplicate
 * became an old name of the kept state (not valid, valid_name = the kept state), Brian Fisher: "we need synonyms to
 * translate anyone use of the invalid member". The upload found the valid state of an old name but stored the name as
 * the file wrote it, so a re-upload put "Nimba County" back on the specimen and took it off Nimba's page. Now:
 *   - a valid state is stored as it is;
 *   - an old name is stored as its valid state;
 *   - a name written like a valid state or an old name with other capitals, accents, blanks or punctuation is stored
 *     as that valid state ("grand-est", "NIMBA COUNTY", "Murang'A");
 *   - a key two valid states share is not used; another word ("St. Elizabeth" for Saint Elizabeth) is not a spelling;
 *     a name of another country's state is not used;
 *   - the report sections are in the Recognized group, not counted as corrected (2026-11-21, Brian Fisher).
 * No database: the rows are made here (GeolocaleMgr.adm1sBySpelling, adm1ToStore). IslandParseLineTest runs the same
 * through SpecimenUploadParse.parseLine.
 */
public class Adm1SpellingTest extends TestCase {

    private final MultiKeyMap<String, Adm1> adm1s = new MultiKeyMap<>();
    private final List<Adm1> rows = new ArrayList<>();

    private void adm1(String name, String country, boolean valid, String validName) {
        Adm1 a = new Adm1();
        a.setName(name);
        a.setGeorank("adm1");
        a.setParent(country);
        a.setIsValid(valid);
        a.setValidName(validName);
        adm1s.put(name, country, a);
        rows.add(a);
    }

    @Override
    protected void setUp() {
        // production's rows after the merges of 2026-11-19
        adm1("Nimba", "Liberia", true, null);
        adm1("Nimba County", "Liberia", false, "Nimba");
        adm1("Grand Est", "France", true, null);
        adm1("Grand-Est", "France", false, "Grand Est");
        adm1("Murang'a", "Kenya", true, null);
        adm1("Murang'A", "Kenya", false, "Murang'a");
        adm1("Taita Taveta", "Kenya", true, null);
        adm1("Taita/Taveta", "Kenya", false, "Taita Taveta");
        adm1("Saint Elizabeth", "Jamaica", true, null);
        adm1("St. Elizabeth", "Jamaica", false, "Saint Elizabeth");
        adm1("Lima", "Peru", true, null);
        adm1("Lima region", "Peru", false, "Lima");
        adm1("Toliara", "Madagascar", false, null);              // an old unit split up: leads nowhere
        adm1("Atsimo-Andrefana", "Madagascar", true, null);
    }

    private String stored(String name, String country) {
        Map<String, Adm1> bySpelling = GeolocaleMgr.adm1sBySpelling(rows, adm1s);
        Adm1 a = GeolocaleMgr.adm1ToStore(adm1s, bySpelling, name, country);
        return a == null ? null : a.getName();
    }

    /**
     * Brian Fisher, 2026-12-05: adm0, adm1, adm2 are a place hierarchy; the United Kingdom's nations are its adm1s and
     * its counties and districts the adm2s. A file with adm1 = Kent is stored as adm1 England, adm2 Kent: the row of a
     * finer unit (source "adm2", valid_name its adm1) gives the adm2 when the file has none. An old name of the adm1
     * itself (Nimba County) is not an adm2. Since 2026-12-06 the unit is the adm2 whatever the file's adm2 column holds.
     */
    public void testAFinerUnitGivenAsAdm1IsStoredAsAdm2UnderItsAdm1() {
        adm1("England", "United Kingdom", true, null);
        adm1("Kent", "United Kingdom", false, "England");
        adm1s.get("Kent", "United Kingdom").setSource(GeolocaleMgr.ADM2_SOURCE);
        assertEquals("England", stored("Kent", "United Kingdom"));
        assertEquals("Kent", GeolocaleMgr.adm2ToStore(adm1s, "Kent", "United Kingdom", null));
        assertEquals("Kent", GeolocaleMgr.adm2ToStore(adm1s, "Kent", "United Kingdom", "  "));
        // Brian Fisher, 2026-12-06 (Fiji: adm1 Kadavu, adm2 Tavuki -> Eastern / Kadavu): the unit in the Adm1 column is
        // the adm2; a finer place in the file's adm2 column is not kept
        assertEquals("Kent", GeolocaleMgr.adm2ToStore(adm1s, "Kent", "United Kingdom", "Canterbury"));
        assertNull("the adm1 itself", GeolocaleMgr.adm2ToStore(adm1s, "England", "United Kingdom", null));
        assertNull("an old name is not a finer unit", GeolocaleMgr.adm2ToStore(adm1s, "Nimba County", "Liberia", null));
        assertNull("not a row", GeolocaleMgr.adm2ToStore(adm1s, "Atlantis", "United Kingdom", null));
        assertNull(GeolocaleMgr.adm2ToStore(adm1s, null, "United Kingdom", null));
        assertNull(GeolocaleMgr.adm2ToStore(null, "Kent", "United Kingdom", null));
    }

    /** Review of #428: a county written otherwise (KENT) was stored as England with no adm2, and the county was lost.
     *  The finer unit is found the way the adm1 is (by spelling), and kept under its own name. */
    public void testAFinerUnitWrittenOtherwiseIsStillKeptAsAdm2() {
        adm1("England", "United Kingdom", true, null);
        adm1("Kent", "United Kingdom", false, "England");
        adm1s.get("Kent", "United Kingdom").setSource(GeolocaleMgr.ADM2_SOURCE);
        adm1("St. Helens", "United Kingdom", false, "England");
        adm1s.get("St. Helens", "United Kingdom").setSource(GeolocaleMgr.ADM2_SOURCE);
        for (String written : new String[] {"KENT", "kent ", "Kent.", " Kent"}) {
            assertEquals(written, "England", stored(written, "United Kingdom"));
            assertEquals(written, "Kent", GeolocaleMgr.adm2ToStore(adm1s, written, "United Kingdom", null));
        }
        assertEquals("St. Helens", GeolocaleMgr.adm2ToStore(adm1s, "ST HELENS", "United Kingdom", ""));
        assertEquals("Kent", GeolocaleMgr.adm2ToStore(adm1s, "KENT", "United Kingdom", "Canterbury"));
        // review of #428 (third): the file's adm2 is the same county written otherwise: AntWeb's name of it is stored,
        // as the report says ("England (adm1), adm2 Kent")
        assertEquals("Kent", GeolocaleMgr.adm2ToStore(adm1s, "Kent", "United Kingdom", "kent"));
        assertEquals("Kent", GeolocaleMgr.adm2ToStore(adm1s, "KENT", "United Kingdom", " KENT. "));
        assertEquals("Kent", GeolocaleMgr.adm2ToStore(adm1s, "KENT", "United Kingdom", "Kent"));
        assertNull("another country", GeolocaleMgr.adm2ToStore(adm1s, "KENT", "Liberia", null));
        assertNull("an old name written otherwise is not a finer unit", GeolocaleMgr.adm2ToStore(adm1s, "NIMBA COUNTY", "Liberia", null));
        assertEquals("Kent", GeolocaleMgr.finerUnit(adm1s, "kent", "United Kingdom").getName());
        assertNull(GeolocaleMgr.finerUnit(adm1s, "England", "United Kingdom"));
    }

    /** No guess between two finer units written alike under different adm1s. */
    public void testTwoFinerUnitsWrittenAlikeAreNotGuessed() {
        adm1("England", "United Kingdom", true, null);
        adm1("Wales", "United Kingdom", true, null);
        adm1("St Helens", "United Kingdom", false, "Wales");
        adm1s.get("St Helens", "United Kingdom").setSource(GeolocaleMgr.ADM2_SOURCE);
        adm1("St. Helens", "United Kingdom", false, "England");
        adm1s.get("St. Helens", "United Kingdom").setSource(GeolocaleMgr.ADM2_SOURCE);
        assertEquals("the exact name", "St Helens", GeolocaleMgr.adm2ToStore(adm1s, "St Helens", "United Kingdom", null));
        assertNull(GeolocaleMgr.adm2ToStore(adm1s, "ST HELENS", "United Kingdom", null));
    }

    /**
     * Review of #430 and Belgium (2026-12-06: 582 specimens stored under "Brabant-Wallon", an old name of the province
     * Brabant wallon): another name of a finer unit names the unit, not the adm1 (valid_name = the unit, source adm2).
     * The upload stores the adm1 the unit lies in and the unit's own name as the adm2, so one county is not split
     * across two adm2 values ("Durham" and "Durham, County").
     */
    public void testAnotherNameOfAFinerUnitIsStoredUnderTheUnitsName() {
        adm1("England", "United Kingdom", true, null);
        adm1("Durham, County", "United Kingdom", false, "England");
        adm1s.get("Durham, County", "United Kingdom").setSource(GeolocaleMgr.ADM2_SOURCE);
        adm1("Durham", "United Kingdom", false, "Durham, County");
        adm1s.get("Durham", "United Kingdom").setSource(GeolocaleMgr.ADM2_SOURCE);
        adm1("Co. Durham", "United Kingdom", false, "Durham");                    // a name of a name, not marked
        adm1("Nowhere", "United Kingdom", false, "Gone");                         // leads nowhere
        adm1("Loop A", "United Kingdom", false, "Loop B");
        adm1("Loop B", "United Kingdom", false, "Loop A");
        for (String written : new String[] {"Durham", "DURHAM", "Durham, County", "durham county", "Co. Durham"}) {
            assertEquals(written, "England", stored(written, "United Kingdom"));
            assertEquals(written, "Durham, County", GeolocaleMgr.adm2ToStore(adm1s, written, "United Kingdom", null));
            assertEquals(written, "Durham, County", GeolocaleMgr.finerUnit(adm1s, written, "United Kingdom").getName());
        }
        assertNull(stored("Nowhere", "United Kingdom"));
        assertNull("rows that name each other end, they do not hang", stored("Loop A", "United Kingdom"));
        assertNull(GeolocaleMgr.finerUnit(adm1s, "Loop A", "United Kingdom"));
        assertNull(GeolocaleMgr.finerUnit(adm1s, "Nowhere", "United Kingdom"));
        // review of #432: a link by such a name leads to the adm1's page, as the upload reads the name
        assertEquals("England", GeolocaleMgr.currentAdm1Name(adm1s, "Co. Durham", "United Kingdom"));
        assertEquals("England", GeolocaleMgr.currentAdm1Name(adm1s, "Durham, County", "United Kingdom"));
        assertNull(GeolocaleMgr.currentAdm1Name(adm1s, "Loop A", "United Kingdom"));
        // a name of the adm1 itself is still not a finer unit
        adm1("Eng.", "United Kingdom", false, "England");
        assertEquals("England", stored("Eng.", "United Kingdom"));
        assertNull(GeolocaleMgr.finerUnit(adm1s, "Eng.", "United Kingdom"));
    }

    /** Review of #428: with an adm2 in the file, the county in the adm1 column is not kept; the report says so.
     *  Since 2026-12-06 the county is kept and the file's finer adm2 is not. */
    public void testTheReportLineSaysWhatBecameOfTheFinerUnit() {
        assertEquals("England", GeolocaleMgr.storedAdm1Text("England", null, null));
        assertEquals("England (adm1), Kent kept as adm2", GeolocaleMgr.storedAdm1Text("England", "Kent", null));
        assertEquals("England (adm1), Kent kept as adm2", GeolocaleMgr.storedAdm1Text("England", "Kent", " "));
        assertEquals("England (adm1), Kent kept as adm2; your adm2 Canterbury is not kept",
            GeolocaleMgr.storedAdm1Text("England", "Kent", "Canterbury"));
        // review of #432: the file's adm2 is another name of the same unit
        assertEquals("England (adm1), adm2 Durham, County", GeolocaleMgr.storedAdm1Text("England", "Durham, County", "Durham", true));
        assertEquals("England (adm1), adm2 Kent", GeolocaleMgr.storedAdm1Text("England", "Kent", "kent"));
    }

    /** Review of #428 (second): the marker is typed by hand in the data change, and MySQL compares it without regard
     *  to capitals or trailing blanks; the upload reads it the same way, so a row marked "ADM2 " is not silently taken
     *  as another name of England (which would drop the county). */
    public void testTheMarkerIsReadWithOtherCapitalsOrBlanks() {
        adm1("England", "United Kingdom", true, null);
        adm1("Kent", "United Kingdom", false, "England");
        adm1s.get("Kent", "United Kingdom").setSource(" ADM2 ");
        assertEquals("Kent", GeolocaleMgr.adm2ToStore(adm1s, "Kent", "United Kingdom", null));
        assertEquals("Kent", GeolocaleMgr.adm2ToStore(adm1s, "KENT", "United Kingdom", null));
        adm1s.get("Kent", "United Kingdom").setSource("adm2x");
        assertNull(GeolocaleMgr.adm2ToStore(adm1s, "Kent", "United Kingdom", null));
        assertTrue(GeolocaleMgr.isAdm2Source("Adm2"));
        assertFalse(GeolocaleMgr.isAdm2Source(null));
        assertFalse(GeolocaleMgr.isAdm2Source("geolocaleMgr"));
    }

    /** Review of #428 (second): "Kent -> England (adm1), Kent kept as adm2" stood under "adm1 recognized under another
     *  name", as if Kent were another name of England. An adm2 in the Adm1 column has its own section, recognized
     *  (nothing to fix), whatever its spelling. */
    public void testAnAdm2InTheAdm1ColumnHasItsOwnReportSection() {
        String key = MessageMgr.adm2GivenAsAdm1;
        assertEquals(key, MessageMgr.adm1RecognizedSection("Kent", "England", true));
        assertEquals(key, MessageMgr.adm1RecognizedSection("KENT", "England", true));
        assertEquals(MessageMgr.adm1NameCorrected, MessageMgr.adm1RecognizedSection("Nimba County", "Nimba", false));
        assertEquals(MessageMgr.adm1SpellingStored, MessageMgr.adm1RecognizedSection("nimba", "Nimba", false));
        assertTrue(MessageMgr.RECOGNIZED_SECTIONS.contains(key));
        assertFalse(MessageMgr.CORRECTED.contains(key));
        String heading = MessageMgr.getMessageDisplay(key);
        assertTrue(heading, heading.contains("<b>adm2 written in the Adm1 column"));
        assertFalse(heading, heading.contains("another name"));
        assertNull(MessageMgr.attention(key, heading));
        MessageMgr m = new MessageMgr();
        m.addToMessages(key, SpecimenUploadParse.countrySpellingLine("United Kingdom: Kent", "England (adm1), Kent kept as adm2"));
        assertEquals(0, m.getCorrectedCount());
        assertEquals(1, m.getRecognizedCount());
        for (MessageMgr.ReportSection sec : m.reportSections()) {
            if (key.equals(sec.key)) assertEquals(MessageMgr.RECOGNIZED, sec.kind);
        }
    }

    public void testValidStatesAreStoredAsTheyAre() {
        assertEquals("Nimba", stored("Nimba", "Liberia"));
        assertEquals("Grand Est", stored("Grand Est", "France"));
        assertEquals("Murang'a", stored("Murang'a", "Kenya"));
    }

    public void testAnOldNameIsStoredAsItsValidState() {
        assertEquals("Nimba", stored("Nimba County", "Liberia"));
        assertEquals("Grand Est", stored("Grand-Est", "France"));
        assertEquals("Taita Taveta", stored("Taita/Taveta", "Kenya"));
        assertEquals("Saint Elizabeth", stored("St. Elizabeth", "Jamaica"));
        assertEquals("Lima", stored("Lima region", "Peru"));
    }

    public void testOtherCapitalsAccentsBlanksAndPunctuation() {
        assertEquals("Nimba", stored("NIMBA COUNTY", "Liberia"));
        assertEquals("Nimba", stored("  nimba  county ", "Liberia"));
        assertEquals("Grand Est", stored("grand-est", "France"));
        assertEquals("Grand Est", stored("GRAND EST.", "France"));
        assertEquals("Murang'a", stored("Muranga", "Kenya"));
        assertEquals("Murang'a", stored("MURANG’A", "Kenya"));
        assertEquals("Taita Taveta", stored("Taita-Taveta", "Kenya"));
        assertEquals("Lima", stored("LIMA REGION", "Peru"));
    }

    public void testNoGuessing() {
        // another word is not a spelling; an old name of it does that ("St. Elizabeth" above)
        assertNull(stored("St Elisabeth", "Jamaica"));
        // a name of another country's state
        assertNull(stored("Nimba", "Guinea"));
        assertNull(stored("Grand Est", "Germany"));
        // an old unit that leads nowhere, and a name AntWeb does not know
        assertNull(stored("Toliara", "Madagascar"));
        // a row that leads nowhere is not overridden by a valid state written alike (review of #382)
        adm1("Atsimo Andrefana", "Madagascar", false, null);
        assertNull(stored("Atsimo Andrefana", "Madagascar"));
        assertEquals("Atsimo-Andrefana", stored("ATSIMO-ANDREFANA", "Madagascar"));
        assertNull(stored("Atlantis", "Liberia"));
        assertNull(stored(null, "Liberia"));
        assertNull(stored("Nimba", null));
    }

    /** Two valid states written alike (as before the merges): the spelling is not used, the exact names still are. */
    public void testAKeyTwoValidStatesShareIsNotUsed() {
        adm1("Ombella-M'Poko", "Central African Republic", true, null);
        adm1("Ombella-Mpoko", "Central African Republic", true, null);
        assertNull(stored("OMBELLA MPOKO", "Central African Republic"));
        assertEquals("Ombella-Mpoko", stored("Ombella-Mpoko", "Central African Republic"));
        assertEquals("Ombella-M'Poko", stored("Ombella-M'Poko", "Central African Republic"));
    }

    public void testTheKey() {
        assertEquals("grand est", GeolocaleMgr.adm1SpellingKey("Grand-Est"));
        assertEquals("grand est", GeolocaleMgr.adm1SpellingKey("  GRAND   EST. "));
        assertEquals("taita taveta", GeolocaleMgr.adm1SpellingKey("Taita/Taveta"));
        assertEquals("muranga", GeolocaleMgr.adm1SpellingKey("Murang’A"));
        assertEquals("rif dimashq", GeolocaleMgr.adm1SpellingKey("Rīf Dimashq"));
        assertEquals("", GeolocaleMgr.adm1SpellingKey(null));
    }

    /** 2026-11-21 (Brian Fisher): an adm1 AntWeb recognizes is not a correction for the curator: its own group,
     *  "Recognized ... (nothing to fix)", not counted as corrected; the heading says adm1, not State. */
    public void testTheReportSectionsAreRecognizedNotCorrected() {
        for (String key : new String[] {MessageMgr.adm1NameCorrected, MessageMgr.adm1SpellingStored}) {
            assertFalse(key, MessageMgr.CORRECTED.contains(key));
            assertTrue(key, MessageMgr.RECOGNIZED_SECTIONS.contains(key));
            String heading = MessageMgr.getMessageDisplay(key);
            assertTrue(heading, heading.contains("<b>adm1 "));
            assertFalse(heading, heading.contains("State"));
            assertNull(MessageMgr.attention(key, heading));
        }
        MessageMgr m = new MessageMgr();
        m.addToMessages(MessageMgr.adm1NameCorrected, SpecimenUploadParse.countrySpellingLine("Spain: Canary Islands", "Canarias"));
        m.addToMessages(MessageMgr.adm1NameCorrected, SpecimenUploadParse.countrySpellingLine("Spain: Canary Islands", "Canarias"));
        m.addToMessages(MessageMgr.adm1SpellingStored, SpecimenUploadParse.countrySpellingLine("Cuba: Guantanamo", "Guantánamo"));
        m.addToMessages(MessageMgr.notValidAdm1, "Nowhere");     // an adm1 AntWeb does not know: still a note
        assertEquals(0, m.getCorrectedCount());
        assertEquals(3, m.getRecognizedCount());
        int notes = m.getNoteCount();
        assertEquals(1, notes);
        for (MessageMgr.ReportSection sec : m.reportSections()) {
            if (MessageMgr.RECOGNIZED_SECTIONS.contains(sec.key)) assertEquals(sec.key, MessageMgr.RECOGNIZED, sec.kind);
        }
    }
}
