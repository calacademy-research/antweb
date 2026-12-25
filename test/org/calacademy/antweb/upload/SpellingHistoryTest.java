package test.org.calacademy.antweb.upload;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import junit.framework.TestCase;

import org.calacademy.antweb.upload.SpellingHistory;
import org.calacademy.antweb.upload.SpellingHistory.Answer;
import org.calacademy.antweb.upload.SpellingHistory.Index;
import org.calacademy.antweb.upload.SpellingHistory.Kind;
import org.calacademy.antweb.upload.SpellingHistory.Name;
import org.calacademy.antweb.upload.SpellingHistory.Row;

/** The rules for a name AntCat respells (Brian Fisher, 2026-12-24, D-613): one test per case. */
public class SpellingHistoryTest extends TestCase {

    private static Name n(int id, String name, String status) {
        String[] p = name.split(" ");
        return new Name(id, "myrmicinae", p[0], p[1], p.length > 2 ? p[2] : null, status);
    }

    private static Map<Integer, Name> file(Name... names) {
        Map<Integer, Name> m = new HashMap<>();
        for (Name x : names) m.put(x.antcatId, x);
        return m;
    }

    private static Row row(int id, String from, String to, Kind kind, String decision) {
        return new Row(id, from, to, "valid", "valid", kind, "2026-11-23", decision);
    }

    public void testKinds() {
        assertEquals(Kind.RESPELLING, SpellingHistory.kindOf(n(1, "monomorium mictilis", "valid"), n(1, "monomorium mictile", "valid")));
        assertEquals(Kind.RESPELLING, SpellingHistory.kindOf(n(1, "philidris cordata fusca", "valid"), n(1, "philidris cordatus fuscus", "valid")));
        assertEquals(Kind.RESPELLING_WITH_STATUS, SpellingHistory.kindOf(n(1, "monomorium mictilis", "valid"), n(1, "monomorium mictile", "synonym")));
        assertEquals(Kind.COMBINATION, SpellingHistory.kindOf(n(1, "proceratium eocenicum", "valid"), n(1, "stigmatomma eocenicum", "valid")));
        assertEquals(Kind.RANK, SpellingHistory.kindOf(n(1, "formica alpina", "valid"), n(1, "formica adamsi alpina", "valid")));
        assertEquals(Kind.OTHER, SpellingHistory.kindOf(n(1, "camponotus arnoldi", "valid"), n(1, "camponotus babau", "valid")));
        // A letter inside the word is not an ending: a person decides (Strumigenys traegaordhi, now tragaordhi).
        assertEquals(Kind.OTHER, SpellingHistory.kindOf(n(1, "strumigenys traegaordhi", "valid"), n(1, "strumigenys tragaordhi", "valid")));
    }

    public void testOnlyAChangeOfNameUnderTheSameIdIsRecorded() {
        List<Row> rows = SpellingHistory.changes(
            file(n(1, "monomorium mictilis", "valid"), n(2, "pheidole same", "valid"), n(3, "pheidole gone", "valid"), n(5, "pheidole newstatus", "valid")),
            file(n(1, "monomorium mictile", "valid"), n(2, "pheidole same", "valid"), n(4, "pheidole gone", "valid"), n(5, "pheidole newstatus", "synonym")),
            "2026-11-23");
        assertEquals("[1 monomorium mictilis -> monomorium mictile (respelling)]", rows.toString());   // a changed ID (3, 4) is no respelling
    }

    public void testAnIncompleteFileIsNotCompared() {
        Map<Integer, Name> last = new HashMap<>(), few = new HashMap<>(), other = new HashMap<>(), good = new HashMap<>();
        for (int i = 1; i <= 1000; i++) {
            last.put(i, n(i, "pheidole a" + i, "valid"));
            if (i <= 980) few.put(i, n(i, "pheidole a" + i, "valid"));
            other.put(i + 20, n(i + 20, "pheidole a" + i, "valid"));     // as many names, 20 IDs gone
            if (i > 5) good.put(i, n(i, "pheidole a" + i, "valid"));
        }
        assertNotNull(SpellingHistory.incomplete(last, few));
        assertNotNull(SpellingHistory.incomplete(last, other));
        assertNotNull(SpellingHistory.incomplete(last, new HashMap<>()));
        assertNull(SpellingHistory.incomplete(last, good));
        assertNull(SpellingHistory.incomplete(new HashMap<>(), good));
    }

    private static String ask(Index i, String name) {
        Answer a = i.resolve(name);
        return a == null ? null : a.held != null ? "held: " + a.held : a.target.taxonName();
    }

    public void testAnOldSpellingGoesToTodaysNameOfItsId() {
        Index i = new Index(List.of(row(1, "monomorium mictilis", "monomorium mictile", Kind.RESPELLING, null)), file(n(1, "monomorium mictile", "valid")));
        assertEquals("myrmicinaemonomorium mictile", ask(i, "monomorium mictilis"));
        assertNull(ask(i, "monomorium mictile"));
        assertNull(ask(i, "pheidole never"));
        assertEquals("myrmicinaemonomorium mictile", i.resolveTaxonName("myrmicinaemonomorium mictilis").target.taxonName());
        assertNull(i.resolveTaxonName("formicinaemonomorium mictilis"));
        assertNull(i.resolveTaxonName(null));
    }

    public void testAChainOfTwoRespellings() {
        Row a = row(1, "pheidole alba", "pheidole albus", Kind.RESPELLING, null), b = row(1, "pheidole albus", "pheidole album", Kind.RESPELLING, null);
        Index i = new Index(List.of(a, b), file(n(1, "pheidole album", "valid")));
        assertEquals("myrmicinaepheidole album", ask(i, "pheidole alba"));
        assertEquals("myrmicinaepheidole album", ask(i, "pheidole albus"));
        // A later step that is no respelling holds the whole way.
        Index j = new Index(List.of(a, row(1, "pheidole albus", "pheidole nigra", Kind.OTHER, null)), file(n(1, "pheidole nigra", "valid")));
        assertTrue(ask(j, "pheidole alba").startsWith("held: not a plain respelling"));
        // A step nobody recorded: held unless it is still the same word.
        assertTrue(ask(new Index(List.of(a), file(n(1, "pheidole nigra", "valid"))), "pheidole alba").startsWith("held: today's name"));
        assertEquals("myrmicinaepheidole album", ask(new Index(List.of(a), file(n(1, "pheidole album", "valid"))), "pheidole alba"));
    }

    public void testHeld() {
        Row r = row(1, "pheidole alba", "pheidole albus", Kind.RESPELLING, null);
        // two IDs had the old spelling
        Index two = new Index(List.of(r, row(2, "pheidole alba", "pheidole albus", Kind.RESPELLING, null)), file(n(1, "pheidole albus", "valid"), n(2, "pheidole albus", "synonym")));
        assertTrue(ask(two, "pheidole alba").contains("belonged to 2 AntCat taxa [1, 2]"));
        // the old spelling is another taxon's name today
        assertTrue(ask(new Index(List.of(r), file(n(1, "pheidole albus", "valid"), n(9, "pheidole alba", "valid"))), "pheidole alba").contains("uses this spelling today [9]"));
        // the ID is gone, is not valid, moved to another genus
        assertTrue(ask(new Index(List.of(r), file()), "pheidole alba").contains("no longer in the file"));
        assertTrue(ask(new Index(List.of(r), file(n(1, "pheidole albus", "synonym"))), "pheidole alba").contains("not valid today"));
        assertTrue(ask(new Index(List.of(r), file(n(1, "monomorium albus", "valid"))), "pheidole alba").startsWith("held:"));
        for (Kind k : Kind.values()) {
            String a = ask(new Index(List.of(row(1, "pheidole alba", "pheidole albus", k, null)), file(n(1, "pheidole albus", "valid"))), "pheidole alba");
            assertEquals(k.code, k != Kind.RESPELLING, a.startsWith("held:"));
        }
    }

    public void testAPersonDecides() {
        Map<Integer, Name> now = file(n(440705, "monomorium opacius", "valid"), n(440706, "monomorium opacius", "synonym"));
        Row yes = row(440705, "monomorium opacior", "monomorium opacius", Kind.RESPELLING, "yes"), open = row(440706, "monomorium opacior", "monomorium opacius", Kind.RESPELLING, null);
        assertEquals(440705, new Index(List.of(open, yes), now).resolve("monomorium opacior").target.antcatId);
        // yes to a change that is no ending; no to a plain respelling
        assertEquals("myrmicinaestrumigenys tragaordhi", ask(new Index(List.of(row(1, "strumigenys traegaordhi", "strumigenys tragaordhi", Kind.OTHER, "yes")), file(n(1, "strumigenys tragaordhi", "valid"))), "strumigenys traegaordhi"));
        assertTrue(ask(new Index(List.of(row(1, "pheidole alba", "pheidole albus", Kind.RESPELLING, "no")), file(n(1, "pheidole albus", "valid"))), "pheidole alba").startsWith("held:"));
        // a yes never moves specimens to a name that is not valid
        assertTrue(ask(new Index(List.of(row(1, "pheidole alba", "pheidole albus", Kind.OTHER, "yes")), file(n(1, "pheidole albus", "synonym"))), "pheidole alba").startsWith("held:"));
    }

    /** AntCat keeps the former combination as a record of its own (found on staging, 2026-12-25: 4 specimens held). */
    public void testAFormerCombinationInAntcatDoesNotStopAYes() {
        String old = "leptothorax angustinodus", now = "temnothorax stenotyle";
        Row yes = row(450006, old, now, Kind.OTHER, "yes"), open = row(450006, old, now, Kind.OTHER, null);
        Name target = n(450006, now, "valid");
        assertEquals("myrmicinae" + now, ask(new Index(List.of(yes), file(target, n(460540, old, "obsolete combination"))), old));
        // without a person's yes it waits, as before
        assertTrue(ask(new Index(List.of(open), file(target, n(460540, old, "obsolete combination"))), old).contains("uses this spelling today [460540]"));
        // the spelling is the name of another ant, or of one more record: it waits, also with a yes
        for (String status : new String[] {"valid", "synonym", "homonym", "unavailable"}) {
            assertTrue(status, ask(new Index(List.of(yes), file(target, n(460540, old, status))), old).startsWith("held:"));
            assertTrue(status, ask(new Index(List.of(yes), file(target, n(460540, old, "obsolete combination"), n(9, old, status))), old).startsWith("held:"));
        }
    }
}
