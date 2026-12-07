package test.org.calacademy.antweb.util;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import junit.framework.TestCase;

import org.calacademy.antweb.geolocale.LocalityOverview;
import org.calacademy.antweb.util.BoxCheck;

/**
 * The daily box check (BoxCheck, 2026-11-18): a state whose box flags many of its own specimens is listed, a state
 * with a few badly georeferenced specimens is not. Betsiboka's old box (before 2026-11-18) flagged Phil Ward's correct
 * UC Davis records.
 */
public class BoxCheckTest extends TestCase {

    /** A box checked as the upload checks it (LocalityOverview.isWithinBounds: box plus 0.2 degree). */
    static BoxCheck.Box box(double left, double bottom, double right, double top) {
        return new BoxCheck.Box() {
            public boolean hasBox() { return true; }
            public boolean isWithin(double lat, double lon) {
                return LocalityOverview.isWithinBounds(left, bottom, right, top, lat, lon);
            }
        };
    }

    static final BoxCheck.Box NO_BOX = new BoxCheck.Box() {
        public boolean hasBox() { return false; }
        public boolean isWithin(double lat, double lon) { return true; }
    };

    public void testWrongBoxListedFewStraysNot() {
        Map<String, BoxCheck.Tally> t = new LinkedHashMap<>();
        // A box too far east: 40 of 50 specimens out of bounds
        BoxCheck.Box wrong = box(46.94, -18.5, 48.0, -16.0);
        BoxCheck.add(t, "Madagascar", "Betsiboka", wrong, -17.0, 46.5, 40);
        BoxCheck.add(t, "Madagascar", "Betsiboka", wrong, -17.0, 47.0, 10);
        // A right box with 12 strays out of 500 (2%)
        BoxCheck.Box right = box(-124.4, 32.5, -114.1, 42.0);
        BoxCheck.add(t, "United States", "California", right, 37.0, -122.0, 488);
        BoxCheck.add(t, "United States", "California", right, 10.0, -84.0, 12);
        // 5 of 6 out of bounds: too few to say the box is wrong
        BoxCheck.Box small = box(10.0, 10.0, 11.0, 11.0);
        BoxCheck.add(t, "Niger", "Agadez", small, 17.0, 8.0, 5);
        BoxCheck.add(t, "Niger", "Agadez", small, 10.5, 10.5, 1);
        // no box: counted, never flagged; not a valid state: not counted
        BoxCheck.add(t, "Niger", "Tahoua", NO_BOX, 15.0, 5.0, 30);
        BoxCheck.add(t, "Niger", "Nowhere", null, 15.0, 5.0, 30);

        List<BoxCheck.Tally> wrongBoxes = BoxCheck.wrongBoxes(t.values(), BoxCheck.MIN_FLAGGED, BoxCheck.PERCENT);
        assertEquals(1, wrongBoxes.size());
        assertEquals("Betsiboka", wrongBoxes.get(0).adm1);
        assertEquals(40, wrongBoxes.get(0).flagged);
        assertEquals(50, wrongBoxes.get(0).specimens);
        assertEquals(12, t.get("United States\tCalifornia").flagged);
        assertEquals(0, t.get("Niger\tTahoua").flagged);
        assertNull(t.get("Niger\tNowhere"));
        assertEquals(1, BoxCheck.withoutBox(t.values()));

        String line = BoxCheck.line(wrongBoxes, BoxCheck.withoutBox(t.values()));
        assertTrue(line, line.startsWith("Box check: 1 state's box flags many of its own specimens"));
        assertTrue(line, line.contains("Betsiboka (Madagascar) 40 of 50"));
        assertTrue(line, line.endsWith("; 1 states with specimens have no box (not checked)"));
    }

    public void testAllWellAndThreshold() {
        Map<String, BoxCheck.Tally> t = new LinkedHashMap<>();
        BoxCheck.Box b = box(0.0, 0.0, 1.0, 1.0);
        BoxCheck.add(t, "A", "a", b, 0.5, 0.5, 40);
        BoxCheck.add(t, "A", "a", b, 5.0, 5.0, 10);     // exactly 20% and 10 specimens: listed
        BoxCheck.add(t, "B", "b", b, 0.5, 0.5, 41);
        BoxCheck.add(t, "B", "b", b, 5.0, 5.0, 10);     // just under 20%: not listed
        List<BoxCheck.Tally> w = BoxCheck.wrongBoxes(t.values(), BoxCheck.MIN_FLAGGED, BoxCheck.PERCENT);
        assertEquals(1, w.size());
        assertEquals("a", w.get(0).adm1);
        assertEquals("Box check: ok", BoxCheck.line(BoxCheck.wrongBoxes(new java.util.ArrayList<>(), 10, 20), 0));
    }

    public void testBoxAcrossTheDateLine() {
        Map<String, BoxCheck.Tally> t = new LinkedHashMap<>();
        BoxCheck.Box fiji = box(177.0, -21.0, -178.0, -12.0);   // left > right: wraps the 180 meridian
        BoxCheck.add(t, "Fiji", "Eastern", fiji, -18.0, 179.5, 20);
        BoxCheck.add(t, "Fiji", "Eastern", fiji, -18.0, -179.5, 20);
        assertEquals(0, t.get("Fiji\tEastern").flagged);
    }

    public void testListedAtMostTen() {
        Map<String, BoxCheck.Tally> t = new LinkedHashMap<>();
        BoxCheck.Box b = box(0.0, 0.0, 1.0, 1.0);
        for (int i = 0; i < 12; i++) BoxCheck.add(t, "C", "s" + i, b, 5.0, 5.0, 20 + i);
        List<BoxCheck.Tally> w = BoxCheck.wrongBoxes(t.values(), BoxCheck.MIN_FLAGGED, BoxCheck.PERCENT);
        assertEquals(12, w.size());
        assertEquals("s11", w.get(0).adm1);   // worst first
        assertTrue(BoxCheck.line(w, 0).contains("; and 2 more."));
    }

    /** A state marked "box checked" in its admin note: named after "box checked", not a warning (North Dakota, 2026-11-19). */
    public void testCheckedStateLeftOut() {
        Map<String, BoxCheck.Tally> t = new LinkedHashMap<>();
        BoxCheck.Box nd = box(-104.05, 45.935, -96.554, 49.001);
        BoxCheck.Box checkedNd = new BoxCheck.Box() {
            public boolean hasBox() { return true; }
            public boolean isWithin(double lat, double lon) { return nd.isWithin(lat, lon); }
            public boolean checked() { return BoxCheck.isChecked("2026-11-19: Box Checked: misfiled UTEP records near Logan, Utah"); }
        };
        BoxCheck.add(t, "United States", "North Dakota", checkedNd, 47.0, -100.0, 81);
        BoxCheck.add(t, "United States", "North Dakota", checkedNd, 41.9143, -111.3355, 27);
        BoxCheck.Box wrong = box(131.9467, 4.3053, 132.3167, 4.6604);
        BoxCheck.add(t, "Palau", "Sonsorol", wrong, 5.3538, 132.2291, 355);
        BoxCheck.add(t, "Palau", "Sonsorol", wrong, 4.4, 132.0, 355);

        List<BoxCheck.Tally> w = BoxCheck.wrongBoxes(t.values(), BoxCheck.MIN_FLAGGED, BoxCheck.PERCENT);
        List<BoxCheck.Tally> c = BoxCheck.checkedStates(t.values(), BoxCheck.MIN_FLAGGED, BoxCheck.PERCENT);
        assertEquals(1, w.size());
        assertEquals("Sonsorol", w.get(0).adm1);
        assertEquals(1, c.size());
        assertEquals("North Dakota", c.get(0).adm1);
        String line = BoxCheck.line(w, c, 0);
        assertTrue(line, line.startsWith("Box check: 1 state's box flags"));
        assertTrue(line, line.endsWith("; box checked (specimens to correct, no warning): North Dakota (United States) 27 of 108"));

        // only checked states: the line starts "Box check: ok" (no warning)
        List<BoxCheck.Tally> none = new java.util.ArrayList<>();
        assertEquals("Box check: ok; box checked (specimens to correct, no warning): North Dakota (United States) 27 of 108",
            BoxCheck.line(none, c, 0));
        assertFalse(BoxCheck.isChecked(null));
        assertFalse(BoxCheck.isChecked("box extended north"));
    }

    /**
     * The email (Brian Fisher, 2026-12-06: "no one can understand a box check"; the phrase is "bounding box"): what is
     * wrong, what it does to curators, each place with its numbers, how to fix it. Nothing about places that need no
     * action (marked "box checked", or without a box).
     */
    public void testTheEmailSaysWhatIsWrongAndHowToFixIt() {
        Map<String, BoxCheck.Tally> t = new LinkedHashMap<>();
        BoxCheck.add(t, "Belgium", "Région wallonne", box(4.0, 50.0, 4.1, 50.1), 50.5, 5.5, 7572);
        BoxCheck.add(t, "Belgium", "Région wallonne", box(4.0, 50.0, 4.1, 50.1), 50.05, 4.05, 2630);
        BoxCheck.add(t, "Indonesia", "Kalimantan Timur", box(1.0, 1.0, 2.0, 2.0), 9.0, 9.0, 124);
        BoxCheck.add(t, "Indonesia", "Kalimantan Timur", box(1.0, 1.0, 2.0, 2.0), 1.5, 1.5, 45);
        BoxCheck.add(t, "Niger", "Nowhere", NO_BOX, 1.0, 1.0, 5);
        List<BoxCheck.Tally> wrong = BoxCheck.wrongBoxes(t.values(), BoxCheck.MIN_FLAGGED, BoxCheck.PERCENT);
        assertEquals("2 places have a wrong bounding box", BoxCheck.emailSubject(wrong, new java.util.ArrayList<>()));
        String body = BoxCheck.emailBody(wrong, new java.util.ArrayList<>());
        assertTrue(body, body.startsWith("These places have a bounding box that does not fit their own specimens. Until it is corrected,"
            + " upload reports will wrongly tell curators that these specimens' coordinates are outside the place.\n\n"));
        assertTrue(body, body.contains("- Région wallonne (Belgium): 7,572 of its 10,202 specimens are outside its bounding box\n"));
        assertTrue(body, body.contains("- Kalimantan Timur (Indonesia): 124 of 169\n"));
        assertTrue(body, body.contains("To fix: open the place in the Geolocale Manager and correct \"bounding box fixed\" (left, bottom, right, top)."
            + " If the bounding box is right and the specimens are wrong, write \"box checked\" in the place's admin note;"
            + " it is then no longer reported."));
        assertFalse(body, body.contains("no box") || body.contains("Nowhere") || body.contains("Box check"));

        List<BoxCheck.Tally> one = wrong.subList(0, 1);
        assertEquals("1 place has a wrong bounding box", BoxCheck.emailSubject(one, new java.util.ArrayList<>()));
        assertTrue(BoxCheck.emailBody(one, new java.util.ArrayList<>()).startsWith("This place has a bounding box that does not fit its own specimens."));

        // two valid places written alike are said in words of their own
        List<String> twins = java.util.Arrays.asList("Italy: Sicilia / Sicily");
        assertEquals("1 pair of places written alike", BoxCheck.emailSubject(new java.util.ArrayList<>(), twins));
        String both = BoxCheck.emailBody(wrong, twins);
        assertTrue(both, both.contains("Valid places of one country written alike (make one an old name of the other in the Geolocale Manager):\n- Italy: Sicilia / Sicily"));
    }

    /** The same places as in the last email are not emailed again the next day (the step stays yellow). */
    public void testTheSameListIsEmailedOnce() {
        BoxCheck.forgetEmailed();
        try {
            List<BoxCheck.Tally> none = new java.util.ArrayList<>();
            BoxCheck.Noter taken = (subject, body) -> true;
            List<String> two = java.util.Arrays.asList("Italy: Sicilia / Sicily", "Peru: Lima / Lima Province");
            assertTrue(BoxCheck.tell(none, two, taken));
            assertFalse(BoxCheck.tell(none, two, taken));
            assertFalse("a place fixed since: nothing new", BoxCheck.tell(none, two.subList(1, 2), taken));
            assertTrue("a new place: emailed",
                BoxCheck.tell(none, java.util.Arrays.asList("Peru: Lima / Lima Province", "Chile: Maule / Maulé"), taken));
            // review of #435: a subject without a list of places written alike
            assertEquals("0 pairs of places written alike", BoxCheck.emailSubject(none, null));
        } finally {
            BoxCheck.forgetEmailed();
        }
    }

    private static List<BoxCheck.Tally> oneWrong() {
        Map<String, BoxCheck.Tally> t = new LinkedHashMap<>();
        BoxCheck.add(t, "Madagascar", "Betsiboka", box(1.0, 1.0, 2.0, 2.0), 9.0, 9.0, 124);
        BoxCheck.add(t, "Madagascar", "Betsiboka", box(1.0, 1.0, 2.0, 2.0), 1.5, 1.5, 45);
        return BoxCheck.wrongBoxes(t.values(), BoxCheck.MIN_FLAGGED, BoxCheck.PERCENT);
    }

    /**
     * Review of #435: a place that is listed, fixed (a day with nothing listed) and wrong again is emailed again; and a
     * list is remembered as emailed only when the daily update took the warning (a set run by hand takes none: the
     * next daily update then still sends the email).
     */
    public void testFixedAndWrongAgainIsEmailedAndOnlyATakenWarningCounts() {
        BoxCheck.forgetEmailed();
        try {
            List<String> none = new java.util.ArrayList<>();
            List<String> subjects = new java.util.ArrayList<>();
            BoxCheck.Noter taken = (subject, body) -> { subjects.add(subject); return true; };
            assertTrue(BoxCheck.tell(oneWrong(), none, taken));
            assertFalse("the same list the next day: no email", BoxCheck.tell(oneWrong(), none, taken));
            assertFalse("nothing listed: nothing to say", BoxCheck.tell(new java.util.ArrayList<>(), none, taken));
            assertTrue("fixed, then wrong again: emailed", BoxCheck.tell(oneWrong(), none, taken));
            assertEquals(java.util.Arrays.asList("1 place has a wrong bounding box", null, "1 place has a wrong bounding box"), subjects);

            BoxCheck.forgetEmailed();
            assertFalse("no daily update took the warning", BoxCheck.tell(oneWrong(), none, (subject, body) -> false));
            assertTrue("so the next daily update still sends it", BoxCheck.tell(oneWrong(), none, taken));
        } finally {
            BoxCheck.forgetEmailed();
        }
    }
}
