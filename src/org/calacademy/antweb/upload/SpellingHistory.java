package org.calacademy.antweb.upload;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import org.calacademy.antweb.Status;

/**
 * The history of AntCat's spellings, by AntCat taxon ID (Brian Fisher, 2026-12-24, D-613): "a change in the spelling
 * of a name in AntCat never, by itself, makes a recognized specimen identification unrecognized in AntWeb".
 *
 * Every nightly AntCat import reloads all names, and a specimen is matched to its name by text, so a specimen under
 * Monomorium mictilis became unrecognized the night AntCat wrote Monomorium mictile, though it is the same taxon
 * (AntCat 440651). This class compares two consecutive complete AntCat files by ID (changes) and answers what an old
 * spelling is called today (Index.resolve). The database part is SpellingHistoryDb.
 *
 * What it moves: only a RESPELLING, the same word with another ending under the same ID, genus and rank, whose taxon
 * is valid today. Everything else (a new combination, another rank, another epithet, a respelling in the same night as
 * a change of status, one old spelling of two IDs) is recorded and held until a person decides (Row.decision).
 * Pure: tested in SpellingHistoryTest.
 */
public final class SpellingHistory {

    private SpellingHistory() {}

    /** A species or subspecies name of one AntCat file. The parts are in small letters; subspecies "" when there is none. */
    public static final class Name {
        public final int antcatId;
        public final String subfamily, genus, species, subspecies, status;

        public Name(int antcatId, String subfamily, String genus, String species, String subspecies, String status) {
            this.antcatId = antcatId;
            this.subfamily = low(subfamily);
            this.genus = low(genus);
            this.species = low(species);
            this.subspecies = low(subspecies);
            this.status = low(status);
        }

        /** "monomorium mictile", "philidris cordatus fuscus". */
        public String key() { return genus + " " + species + (subspecies.isEmpty() ? "" : " " + subspecies); }

        /** The name as AntWeb stores it: "myrmicinaemonomorium mictile". */
        public String taxonName() { return subfamily + key(); }

        boolean sameAs(Name o) { return key().equals(o.key()) && status.equals(o.status) && subfamily.equals(o.subfamily); }

        public String toString() { return antcatId + " " + key() + " (" + status + ")"; }
    }

    private static String low(String v) { return v == null ? "" : v.trim().toLowerCase(); }

    public enum Kind {
        RESPELLING("respelling"),
        COMBINATION("combination"),             // the genus differs: AntCat's status and current valid name decide
        RANK("rank"),
        OTHER("other"),                         // another epithet under the same ID: never followed by itself
        RESPELLING_WITH_STATUS("respelling_status");

        public final String code;
        Kind(String code) { this.code = code; }
        public static Kind of(String code) {
            for (Kind k : values()) if (k.code.equals(code)) return k;
            return OTHER;
        }
    }

    /** One change of name under one AntCat ID between two files. decision: "yes", "no" or null (nobody decided). */
    public static final class Row {
        public final int antcatId;
        public final String oldName, newName, oldStatus, newStatus;   // names without subfamily (Name.key)
        public final Kind kind;
        public final String firstSeen;                                  // yyyy-mm-dd of the file with the new name, or null
        public final String decision;
        /** The note of a decision for one specimen (SpellingHistoryDb.decidedFor); null on every row of the history. */
        public String note;

        public Row(int antcatId, String oldName, String newName, String oldStatus, String newStatus, Kind kind, String firstSeen, String decision) {
            this.antcatId = antcatId;
            this.oldName = oldName;
            this.newName = newName;
            this.oldStatus = oldStatus;
            this.newStatus = newStatus;
            this.kind = kind;
            this.firstSeen = firstSeen;
            this.decision = decision;
        }
        public String toString() { return antcatId + " " + oldName + " -> " + newName + " (" + kind.code + ")"; }
    }

    /** Two epithets that are one word with another ending: they share all but the last letters. */
    public static boolean sameWord(String a, String b) {
        if (a.equals(b)) return true;
        int shorter = Math.min(a.length(), b.length());
        int n = 0;
        while (n < shorter && a.charAt(n) == b.charAt(n)) n++;
        return n >= 3 && n >= shorter - 4 && Math.abs(a.length() - b.length()) <= 3;
    }

    public static Kind kindOf(Name old, Name now) {
        if (!old.genus.equals(now.genus)) return Kind.COMBINATION;
        if (old.subspecies.isEmpty() != now.subspecies.isEmpty()) return Kind.RANK;
        if (!sameWord(old.species, now.species) || !sameWord(old.subspecies, now.subspecies)) return Kind.OTHER;
        return old.status.equals(now.status) ? Kind.RESPELLING : Kind.RESPELLING_WITH_STATUS;
    }

    /** At least this share of the last complete file's names, and at most this share of its IDs gone. */
    static final double MIN_SHARE = 0.99;
    static final double MAX_GONE = 0.01;

    /**
     * Why this file is not compared, or null when it is complete: "an incomplete AntCat file records nothing". The next
     * complete file is then compared with the last complete one, so no change is lost, only dated later.
     */
    public static String incomplete(Map<Integer, Name> last, Map<Integer, Name> now) {
        if (now.isEmpty()) return "the file has no species names";
        if (last.isEmpty()) return null;
        if (now.size() < MIN_SHARE * last.size()) return now.size() + " names, " + last.size() + " in the last complete file";
        int gone = 0;
        for (Integer id : last.keySet()) if (!now.containsKey(id)) gone++;
        if (gone > MAX_GONE * last.size()) return gone + " of " + last.size() + " AntCat IDs are missing";
        return null;
    }

    /** More changes of name than this in one file are not believed (the largest night of 2021 to 2026 had about 430). */
    static final int MAX_CHANGES = 1000;

    /** Why the changes between two files that both look complete are not recorded, or null. */
    public static String unexpected(List<Row> changes) {
        if (changes.size() <= MAX_CHANGES) return null;
        return changes.size() + " names changed in one file, more than " + MAX_CHANGES;
    }

    /** The changes of name between two complete files, by AntCat ID. */
    public static List<Row> changes(Map<Integer, Name> last, Map<Integer, Name> now, String firstSeen) {
        List<Row> rows = new ArrayList<>();
        for (Map.Entry<Integer, Name> e : now.entrySet()) {
            Name old = last.get(e.getKey());
            Name name = e.getValue();
            if (old == null || old.key().equals(name.key())) continue;
            rows.add(new Row(e.getKey(), old.key(), name.key(), old.status, name.status, kindOf(old, name), firstSeen, null));
        }
        return rows;
    }

    // ---------------------------------------------------------------- what an old spelling is called today

    /** target: the name today, or null; held: why it is not followed (null when it is). */
    public static final class Answer {
        public final Name target;
        public final Row row;
        public final String held;
        public Answer(Name target, Row row, String held) {
            this.target = target;
            this.row = row;
            this.held = held;
        }
        public String toString() { return held != null ? "held: " + held : "-> " + target; }
    }

    /** The history rows and the names of the last complete file, ready to answer. */
    public static final class Index {
        public static final Index EMPTY = new Index(List.of(), Map.of());

        private final Map<String, List<Row>> byOldName = new HashMap<>();
        private final Map<Integer, Name> latest;
        private final Map<String, Set<Integer>> idsOfName = new HashMap<>();
        private final Set<String> subfamilies = new TreeSet<>();

        public Index(Collection<Row> rows, Map<Integer, Name> latest) {
            this.latest = latest;
            for (Row r : rows) byOldName.computeIfAbsent(r.oldName, k -> new ArrayList<>()).add(r);
            for (Name n : latest.values()) {
                idsOfName.computeIfAbsent(n.key(), k -> new TreeSet<>()).add(n.antcatId);
                if (!n.subfamily.isEmpty()) subfamilies.add(n.subfamily);
            }
        }

        public boolean isEmpty() { return byOldName.isEmpty(); }
        public int size() { return byOldName.size(); }

        /** A stored name without its subfamily ("myrmicinaemanica mutica" gives "manica mutica"), or null. */
        public String withoutSubfamily(String taxonName) {
            if (taxonName == null) return null;
            String name = taxonName.toLowerCase(), found = null;
            for (String subfamily : subfamilies) {
                if (name.startsWith(subfamily) && name.length() > subfamily.length()) found = name.substring(subfamily.length());
            }
            return found;
        }

        /** Today's name of an AntCat ID a person gave, when it is valid; otherwise null. */
        public Name valid(int antcatId) {
            Name n = latest.get(antcatId);
            return n != null && Status.VALID.equals(n.status) ? n : null;
        }

        /** The answer for an old spelling without its subfamily, or null when AntCat never respelled this name. */
        public Answer resolve(String oldName) {
            List<Row> rows = byOldName.get(oldName);
            if (rows == null) return null;
            // A person's yes chooses its rows; a no takes its rows out.
            List<Row> use = new ArrayList<>();
            boolean yes = false;
            for (Row r : rows) if ("yes".equals(r.decision)) yes = true;
            for (Row r : rows) if (yes ? "yes".equals(r.decision) : !"no".equals(r.decision)) use.add(r);
            if (use.isEmpty()) return new Answer(null, rows.get(0), "a person decided not to follow it");
            Row row = use.get(0);
            Map<Integer, Row> ids = new LinkedHashMap<>();
            for (Row r : use) ids.putIfAbsent(r.antcatId, r);
            if (ids.size() > 1) return new Answer(null, row, "the old spelling belonged to " + ids.size() + " AntCat taxa " + new TreeSet<>(ids.keySet()));
            Set<Integer> today = idsOfName.get(oldName);
            if (today != null && !(yes && onlyOldCombinations(today))) return new Answer(null, row, "AntCat uses this spelling today " + today);
            Name now = latest.get(row.antcatId);
            if (now == null) return new Answer(null, row, "AntCat " + row.antcatId + " is no longer in the file");
            Answer step = heldStep(use, now);
            if (step != null) return step;
            if (!yes && !now.genus.equals(oldName.substring(0, oldName.indexOf(' ')))) return new Answer(null, row, "respelled, then moved to the genus " + now.genus);
            if (!Status.VALID.equals(now.status)) return new Answer(null, row, "AntCat " + row.antcatId + " is not valid today (" + now.status + ")");
            return new Answer(now, row, null);
        }

        /**
         * AntCat keeps a former combination as a record of its own ("Leptothorax angustinodus" 460540, obsolete
         * combination): that record is the old name itself, no other ant, so it does not stop a change a person
         * said yes to. A name of any other status (valid, synonym, homonym) still does.
         */
        private boolean onlyOldCombinations(Set<Integer> ids) {
            for (Integer id : ids) if (!Status.OBSOLETE_COMBINATION.equals(latest.get(id).status)) return false;
            return true;
        }

        /** The whole way from the old spelling to today's name (A to B, later B to C) must be respellings or decided. */
        private Answer heldStep(List<Row> first, Name now) {
            List<Row> step = first;
            Set<String> seen = new TreeSet<>();
            while (!step.isEmpty()) {
                for (Row r : step) {
                    if (r.kind != Kind.RESPELLING && !"yes".equals(r.decision)) return new Answer(null, r, "not a plain respelling (" + r.kind.code + ")");
                }
                String name = step.get(step.size() - 1).newName;
                if (name.equals(now.key()) || !seen.add(name)) return null;
                step = new ArrayList<>();
                for (Row r : byOldName.getOrDefault(name, List.of())) {
                    if (r.antcatId == now.antcatId && !"no".equals(r.decision)) step.add(r);
                }
            }
            // The rows end before today's name: a night was not recorded. The same word is enough, anything else waits.
            String[] a = first.get(0).oldName.split(" "), b = now.key().split(" ");
            boolean same = a.length == b.length && sameWord(a[1], b[1]) && (a.length < 3 || sameWord(a[2], b[2]));
            return same ? null : new Answer(null, first.get(0), "today's name is " + now.key() + ", and how it came to it is not recorded");
        }

        /** The same for a name as AntWeb stores it, with its subfamily ("myrmicinaemonomorium mictilis"). */
        public Answer resolveTaxonName(String taxonName) {
            if (taxonName == null || byOldName.isEmpty()) return null;
            String name = taxonName.toLowerCase();
            Answer found = null;
            for (String subfamily : subfamilies) {
                if (!name.startsWith(subfamily)) continue;
                Answer a = resolve(name.substring(subfamily.length()));
                if (a != null) found = a;
            }
            return found;
        }
    }
}
