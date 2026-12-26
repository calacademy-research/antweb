package org.calacademy.antweb.upload;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.TreeMap;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;

import org.calacademy.antweb.Group;
import org.calacademy.antweb.Status;
import org.calacademy.antweb.Taxon;
import org.calacademy.antweb.home.CuratorTaxonSetDb;
import org.calacademy.antweb.util.GroupMgr;
import org.calacademy.antweb.util.LogMgr;
import org.calacademy.antweb.util.TaxonPropMgr;

/**
 * Nightly name update (2026-10, approved by Brian Fisher 10-18): existing specimens of every group
 * follow AntCat name changes without a new upload.
 *
 * A specimen gets its name when its file is uploaded: if the uploaded name is then a synonym (or
 * obsolete combination, misspelling...) it is filed under the current valid name and the uploaded
 * name is kept as original_taxon_name ("Uploaded As"). Before this step nothing re-checked that later:
 * when AntCat synonymized a name after the upload, the specimen stayed on the old name and dropped
 * out of both species pages until the group uploaded again.
 *
 * Each night, after the AntCat import and the TaxonWorks upload (set 1), this step applies the
 * upload's own rule (CurrentValidNameRule, the decision of SpecimenUploadProcess.setStatusAndCurrentValidName)
 * to the uploaded name of every specimen, and moves the specimen if the answer differs from the
 * name it is filed under now. Each specimen moved (or, in report mode, that would move) is a row in
 * specimen_name_update, shown on the Name updates page (nameUpdates.do). Sets 2 to 5 then rebuild
 * the lists, counts and maps from the new names.
 *
 * Each row also records why (Brian Fisher, 2026-10-20): the taxonomic reason with AntCat's reference,
 * read from AntCat's taxonomic history as the AntCat import stored it that night (description_edit,
 * title taxonomichistory), and the AntCat id of the taxon whose history gave it (NameUpdateReason,
 * AntcatHistory). This is the specimen's taxonomic history.
 *
 * Left alone: specimens filed under a name AntCat calls valid while their uploaded name points
 * elsewhere (listed per run as mode kept_valid, for a spot check); morphospecies and indets; specimens filed under a homonym placeholder taxon; names
 * whose current valid name is a homonym or has no taxon row (the step never creates taxa; since 2026-10-28 a
 * specimen filed under such a missing name, by an older upload, goes back to its uploaded name); uploaded
 * names AntCat does not know; names with another non-valid status (unavailable, homonym, ...).
 *
 * Second pass (Brian Fisher, 2026-11-03; GenusSynonymRule): a morphospecies or indet filed under a genus
 * AntCat makes a junior synonym of one valid genus moves to that genus with its code ("dorylinaephyracaces
 * (indet)" -> "dorylinaelioponera (indet)"), its reason the old genus's AntCat history; a name filed without
 * a subfamily ("(formicidae)pyramica ludovici") is filed as the upload would file it now (Strumigenys
 * ludovici), or, a morphospecies or indet, under its genus's subfamily. The uploaded name stays as
 * original_taxon_name. The one exception to "never creates taxa": the taxon row of such a morphospecies or
 * indet name (insert_method genusSynonymMove, apply mode only). Left: a species name AntCat does not know in a
 * synonym genus (AntCat has no record of most past combinations; never moved by guess), listed per run as mode
 * no_combo for the AntCat editors, with the senior genus; a species AntCat does not know without subfamily in a
 * valid genus, and a genus name in two subfamilies (counted); a genus AntCat does not have (often a
 * misspelling, never corrected by guess), listed per run as mode no_genus for the curator.
 *
 * Third pass (Brian Fisher, 2026-11-03; GenusConceptRule): an approved old genus concept moves a bioregion's
 * morphospecies and indets of an old genus that stays valid elsewhere to the new genus (Mesoponera in the
 * Afrotropical and Malagasy regions is Xiphopelta), the code part kept, the uploaded name kept, the reason
 * naming the rule and who approved it. Only the specimens of the rule's bioregions move.
 *
 * Old spellings (Brian Fisher, 2026-12-24; SpellingHistory): a specimen under a name AntCat has respelled since goes to
 * today's spelling of the same AntCat ID, the uploaded name kept, unless the change is held for a person. Its own
 * switch, spelling=off|report|apply in the same file; no line = off.
 *
 * Switch: etc/name-update.properties (mode=off|report|apply, maxChanges); no file = off.
 * Docs: docs/flows/antcat-to-antweb.md, docs/flows/nightly.md. Table: db/upgrade/8.113/2026-10-20-specimen-name-update.sql.
 */
public class SpecimenNameUpdate {

    private static final Log s_log = LogFactory.getLog(SpecimenNameUpdate.class);

    public static final String CONFIG = "/antweb/deploy/etc/name-update.properties";

    public static final String OFF = "off";
    public static final String REPORT = "report";
    public static final String APPLY = "apply";
    public static final int DEFAULT_MAX_CHANGES = 50000;

    /** specimen_name_update.mode values. */
    public static final String CHANGED = "changed";
    public static final String WOULD_CHANGE = "would_change";
    /** Specimens left for the curator: their name belongs to two or more AntCat taxa (SharedNames). Replaced at each run. */
    public static final String SHARED = "shared_name";
    /**
     * Specimens left where they are because they are filed under a name AntCat calls valid, while their
     * uploaded name points elsewhere (Outcome.CURRENT_VALID; Brian Fisher, 2026-10-20: listed so they can
     * be spot-checked before apply). new_name is where the uploaded name points. Replaced at each run.
     */
    public static final String KEPT_VALID = "kept_valid";
    /**
     * Specimens filed without a subfamily ("(formicidae)stumigenys ...") whose genus AntCat does not have under
     * that name, often a misspelling (Brian Fisher, 2026-11-03): never corrected by guess, listed for the
     * curator. Replaced at each run.
     */
    public static final String NO_GENUS = "no_genus";
    /**
     * Specimens left under a synonym genus with a species name AntCat does not know (Brian Fisher, 2026-11-03:
     * AntCat has no record of most past combinations, "(formicidae)pyramica ludovici"; the epithet is never moved
     * into the senior genus by guess). new_name is the senior genus AntCat gives (its genus row), or empty. The
     * list goes to the AntCat editors; once AntCat has the combination the species rule moves the specimens.
     * Replaced at each run.
     */
    public static final String NO_COMBINATION = "no_combo";

    public static final String PLACEHOLDER_INSERT_METHOD = SharedNameReport.PLACEHOLDER_INSERT_METHOD;

    // ---------------------------------------------------------------- settings

    public static final class Settings {
        public final String mode;
        public final int maxChanges;
        public final String note;   // why the mode is off, for the log
        public Settings(String mode, int maxChanges, String note) {
            this.mode = mode;
            this.maxChanges = maxChanges;
            this.note = note;
        }
        public String toString() { return "mode=" + mode + " maxChanges=" + maxChanges + (note != null ? " (" + note + ")" : ""); }
    }

    public static Settings readSettings() {
        return readSettings(new File(CONFIG));
    }

    /** No file: off. Read at each run, so a change needs no restart. */
    public static Settings readSettings(File file) {
        if (file == null || !file.isFile()) return new Settings(OFF, DEFAULT_MAX_CHANGES, "no etc/name-update.properties");
        Properties p = new Properties();
        try (InputStream in = new FileInputStream(file)) {
            p.load(in);
        } catch (IOException e) {
            s_log.error("readSettings() could not read " + file + " e:" + e);
            return new Settings(OFF, DEFAULT_MAX_CHANGES, "could not read " + file.getName());
        }
        return parseSettings(p);
    }

    /** mode: off, report or apply (anything else: off). maxChanges: a positive number, default 50000. A # starts a comment. */
    public static Settings parseSettings(Properties p) {
        String mode = value(p.getProperty("mode"));
        String note = null;
        if (mode == null || mode.isEmpty()) {
            mode = OFF;
            note = "no mode in the settings file";
        } else {
            mode = mode.toLowerCase();
            if (!OFF.equals(mode) && !REPORT.equals(mode) && !APPLY.equals(mode)) {
                note = "unknown mode '" + mode + "'";
                mode = OFF;
            }
        }
        int max = DEFAULT_MAX_CHANGES;
        String m = value(p.getProperty("maxChanges"));
        if (m != null && !m.isEmpty()) {
            try {
                int v = Integer.parseInt(m.replace(",", "").replace("_", ""));
                if (v > 0) max = v;
            } catch (NumberFormatException e) {
                // keep the default
            }
        }
        return new Settings(mode, max, note);
    }

    private static String value(String v) {
        if (v == null) return null;
        int hash = v.indexOf('#');
        if (hash >= 0) v = v.substring(0, hash);
        return v.trim();
    }

    // ---------------------------------------------------------------- the decision for one name

    public enum Outcome {
        CHANGE("moved"),
        UNCHANGED("already right"),
        MORPHO_OR_INDET("morphospecies or indet"),
        // One category since 2026-10-20 (Brian Fisher): "homonym" and "filed under a homonym placeholder"
        // were the same thing found another way (SharedNameReport.involved).
        SHARED_NAME("name shared by two or more AntCat taxa, for the curator"),
        CURRENT_VALID("filed under a name AntCat still calls valid"),
        NOT_IN_ANTCAT("uploaded name not in AntCat"),
        NO_TARGET("current valid name has no taxon row"),
        OTHER_STATUS("other status"),
        // Second pass (GenusSynonymRule; Brian Fisher, 2026-11-03).
        GENUS_NOT_IN_ANTCAT("genus not in AntCat (no subfamily), for the curator"),
        GENUS_AMBIGUOUS("genus name in two or more subfamilies"),
        SPECIES_NOT_IN_ANTCAT("species not in AntCat, filed without subfamily"),
        COMBINATION_NOT_IN_ANTCAT("combination with a synonym genus not in AntCat, for the AntCat editors"),
        NO_VALID_GENUS("genus without a valid genus to go to");

        public final String label;
        Outcome(String label) { this.label = label; }
    }

    public static final class Decision {
        public final Outcome outcome;
        public final String newName;            // CHANGE only
        public final String newOriginalName;    // CHANGE only: uploaded name, or null when the specimen goes back to it
        public final List<String> candidates;   // SHARED_NAME only: the valid names the shared name can stand for, or null when not known
        public final String reason;             // SHARED_NAME only: SharedNameReport.reason
        Decision(Outcome outcome, String newName, String newOriginalName) {
            this(outcome, newName, newOriginalName, null, null);
        }
        Decision(Outcome outcome, String newName, String newOriginalName, List<String> candidates, String reason) {
            this.outcome = outcome;
            this.newName = newName;
            this.newOriginalName = newOriginalName;
            this.candidates = candidates;
            this.reason = reason;
        }
        static Decision of(Outcome outcome) { return new Decision(outcome, null, null); }
        public String toString() { return outcome + (newName != null ? " -> " + newName : ""); }
    }

    /**
     * What happens to the specimens of one group uploaded as uploadedName and filed under currentName.
     * rule is CurrentValidNameRule.decide(uploadedName); isPlaceholder tells the homonym placeholder
     * taxa (insert_method homononymMirroringTaxon) apart. Pure: tested in SpecimenNameUpdateTest.
     */
    public static Decision decide(String uploadedName, String currentName, java.util.function.Predicate<String> isPlaceholder, CurrentValidNameRule.Result rule) {
        return decide(uploadedName, currentName, isPlaceholder, rule, false, false);
    }

    public static Decision decide(String uploadedName, String currentName, java.util.function.Predicate<String> isPlaceholder, CurrentValidNameRule.Result rule, boolean uploadedIsHomonym) {
        return decide(uploadedName, currentName, isPlaceholder, rule, uploadedIsHomonym, false);
    }

    /**
     * currentIsValid: AntCat calls the name the specimen is filed under valid. Brian Fisher, 2026-10-20: a
     * specimen filed under a valid name never moves to another name through its uploaded name's synonymy;
     * it is listed apart (CURRENT_VALID). The one move still made from a valid name: the uploaded name
     * itself is valid again (resurrected from synonymy), and the specimen goes back to the name the curator gave.
     */
    public static Decision decide(String uploadedName, String currentName, java.util.function.Predicate<String> isPlaceholder, CurrentValidNameRule.Result rule, boolean uploadedIsHomonym, boolean currentIsValid) {
        return decide(uploadedName, currentName, isPlaceholder, rule, uploadedIsHomonym, currentIsValid, (SharedNames) null);
    }

    /** shared: the candidates of the filed or uploaded name when shared (as SharedNameReport.candidates), otherwise null. */
    public static Decision decide(String uploadedName, String currentName, java.util.function.Predicate<String> isPlaceholder, CurrentValidNameRule.Result rule, boolean uploadedIsHomonym, boolean currentIsValid, List<String> shared) {
        SharedNames names = shared == null || shared.size() < 2 ? null : SharedNames.of(java.util.Map.of(Taxon.getPrettyTaxonName(currentName), shared));
        return decide(uploadedName, currentName, isPlaceholder, rule, uploadedIsHomonym, currentIsValid, names);
    }

    /**
     * Names of two or more AntCat taxa (Brian Fisher, 2026-10-20): never moved; the curator is asked to
     * confirm the identification (Pachycondyla sauteri: Cryptopone sauteri or Ectomomyrmex sauteri). Whether
     * a name is one is SharedNameReport.involved(), the same test the specimen upload makes: the shared
     * names, the homonym table (uploadedIsHomonym), AntCat's status homonym, a current valid name that is
     * only a homonym, a homonym placeholder taxon. Until 2026-10-20 the homonym table and the placeholders
     * gave separate outcomes ("homonym", "filed under a homonym placeholder") that were left alone without
     * a word; now all are SHARED_NAME and listed. Only a specimen that would otherwise move (or is listed
     * as kept on a valid name) is held: one that stays anyway is not listed.
     */
    public static Decision decide(String uploadedName, String currentName, java.util.function.Predicate<String> isPlaceholder, CurrentValidNameRule.Result rule, boolean uploadedIsHomonym, boolean currentIsValid, SharedNames shared) {
        Decision d = decideMove(uploadedName, currentName, rule, currentIsValid);
        boolean held = d.outcome == Outcome.CHANGE || d.outcome == Outcome.CURRENT_VALID
            || (d.outcome == Outcome.OTHER_STATUS && Status.HOMONYM.equals(rule.status));
        if (!held) return d;
        SharedNameReport.Held h = SharedNameReport.involved(currentName, uploadedName, rule, uploadedIsHomonym, isPlaceholder, shared);
        if (h == null) return d;
        return new Decision(Outcome.SHARED_NAME, null, null, h.candidates, SharedNameReport.reason(h, currentName, uploadedName));
    }

    private static Decision decideMove(String uploadedName, String currentName, CurrentValidNameRule.Result rule, boolean currentIsValid) {
        if (Taxon.isMorphoOrIndet(uploadedName) || Taxon.isMorphoOrIndet(currentName)) return Decision.of(Outcome.MORPHO_OR_INDET);
        if (currentIsValid && rule.kind == CurrentValidNameRule.Kind.REPLACE) {
            // Already where the uploaded name points (moved at upload): nothing was held back.
            if (currentName.equals(rule.validTaxonName)) return Decision.of(Outcome.UNCHANGED);
            return Decision.of(Outcome.CURRENT_VALID);
        }
        String newName;
        switch (rule.kind) {
            case REPLACE:
                newName = rule.validTaxonName;
                break;
            case TARGET_IS_HOMONYM:
                // The upload would file it under a placeholder for the homonym: a move, held (decide).
                newName = rule.taxonName;
                break;
            case KEEP:
                // A name that is valid again (resurrected): the specimen goes back to the uploaded name.
                if (Status.VALID.equals(rule.status)) {
                    newName = uploadedName;
                    break;
                }
                return Decision.of(Outcome.OTHER_STATUS);
            case NOT_IN_ANTCAT:
                return Decision.of(Outcome.NOT_IN_ANTCAT);
            case INDET:
            case MORPHO:
                return Decision.of(Outcome.MORPHO_OR_INDET);
            case TARGET_MISSING:
                // Brian Fisher, 2026-10-28: the current valid name has no taxon in AntWeb yet, so the specimen
                // belongs under its uploaded name, as the upload now files it. A specimen an older upload filed
                // under that missing name (or another name AntCat does not call valid) goes back to the uploaded
                // name; one filed under a valid name stays (no move away from a valid name).
                if (currentIsValid || uploadedName.equals(currentName)) return Decision.of(Outcome.NO_TARGET);
                newName = uploadedName;
                break;
            default:   // NO_CURRENT_VALID_NAME, TARGET_SAME
                return Decision.of(Outcome.NO_TARGET);
        }
        if (newName == null || newName.equals(currentName)) return Decision.of(Outcome.UNCHANGED);
        return new Decision(Outcome.CHANGE, newName, newName.equals(uploadedName) ? null : uploadedName);
    }

    // ---------------------------------------------------------------- the second pass: genera (Brian Fisher, 2026-11-03)

    /** What the second pass does with the specimens of one group uploaded as uploadedName and filed under currentName. */
    public static final class GenusDecision {
        public final Outcome outcome;
        /** The rule's answer that decided (for the reason), or null. */
        public final GenusSynonymRule.Result rule;
        public final String newName;            // CHANGE only
        public final String newOriginalName;    // CHANGE only: the uploaded name, or null when the specimen goes to it
        GenusDecision(Outcome outcome, GenusSynonymRule.Result rule, String newName, String newOriginalName) {
            this.outcome = outcome;
            this.rule = rule;
            this.newName = newName;
            this.newOriginalName = newOriginalName;
        }
        public String toString() { return outcome + (newName != null ? " -> " + newName : ""); }
    }

    /**
     * onUploaded, onCurrent: GenusSynonymRule.decide for the uploaded and the filed name (the same object when
     * they are the same name). A move worked out from the uploaded name comes first, so that a specimen moved
     * from "(formicidae)pyramica ludovici" to Strumigenys ludovici follows AntCat later on (the first pass does
     * not: the uploaded name is a morphospecies name by its parentheses). As in the first pass, a specimen filed
     * under a name AntCat calls valid is not moved away from it by its uploaded name (CURRENT_VALID, not listed).
     * Anything else is said by the filed name's answer. Pure: tested in GenusSynonymRuleTest.
     */
    public static GenusDecision decideGenus(String uploadedName, String currentName, GenusSynonymRule.Result onUploaded,
                                            GenusSynonymRule.Result onCurrent, boolean currentIsValid) {
        GenusSynonymRule.Result g = null;
        boolean fromUploaded = false;
        if (onUploaded != null && onUploaded.moves()) {
            g = onUploaded;
            fromUploaded = !uploadedName.equals(currentName);
        } else if (onCurrent != null && onCurrent.moves()) {
            g = onCurrent;
        }
        if (g == null) {
            GenusSynonymRule.Result r = onCurrent != null ? onCurrent : onUploaded;
            return new GenusDecision(r == null ? Outcome.UNCHANGED : genusOutcome(r.kind), r, null, null);
        }
        if (g.newName.equals(currentName)) return new GenusDecision(Outcome.UNCHANGED, g, null, null);
        if (fromUploaded && currentIsValid) return new GenusDecision(Outcome.CURRENT_VALID, g, null, null);
        return new GenusDecision(Outcome.CHANGE, g, g.newName, g.newName.equals(uploadedName) ? null : uploadedName);
    }

    /**
     * Whether current is what an approved old genus concept makes of name: its genus is a rule's old genus and current
     * is the rule's new genus with the same code part (GenusConceptRule.decide). Pure: tested in GenusConceptRuleTest.
     */
    public static boolean byConceptRule(List<GenusConceptRule.Rule> rules, String name, String current) {
        if (rules == null || name == null || current == null) return false;
        String genus = GenusSynonymRule.genusPart(name);
        String rest = name.substring(genus.length());
        if (rest.isBlank()) return false;
        for (GenusConceptRule.Rule r : rules) {
            if (r.oldGenus.equals(genus) && current.equals(r.newGenus + rest)) return true;
        }
        return false;
    }

    static Outcome genusOutcome(GenusSynonymRule.Kind kind) {
        switch (kind) {
            case GENUS_NOT_IN_ANTCAT: return Outcome.GENUS_NOT_IN_ANTCAT;
            case GENUS_AMBIGUOUS: return Outcome.GENUS_AMBIGUOUS;
            case NOT_IN_ANTCAT: return Outcome.SPECIES_NOT_IN_ANTCAT;
            case COMBINATION_NOT_IN_ANTCAT: return Outcome.COMBINATION_NOT_IN_ANTCAT;
            case NO_VALID_GENUS: return Outcome.NO_VALID_GENUS;
            case SHARED_NAME: return Outcome.SHARED_NAME;
            default: return Outcome.UNCHANGED;   // NONE: nothing for this pass
        }
    }

    /**
     * Second-pass candidates: specimens whose filed or uploaded name is in a synonym genus (the genus row,
     * subfamily+genus, is the part of the name before the first space) or has a placeholder subfamily
     * (GenusSynonymRule.PLACEHOLDER_SUBFAMILIES). One scan of specimen, as candidatesSql().
     */
    static String genusCandidatesSql() {
        StringBuilder placeholders = new StringBuilder();
        for (String p : GenusSynonymRule.PLACEHOLDER_SUBFAMILIES) {
            placeholders.append(" or s.taxon_name like '").append(p).append("%' or s.original_taxon_name like '").append(p).append("%'");
        }
        return "select s.access_group, coalesce(nullif(s.original_taxon_name, ''), s.taxon_name) uploaded, s.taxon_name, count(*) n"
            + " from specimen s"
            + " left join taxon g on g.taxon_name = substring_index(s.taxon_name, ' ', 1)"
            + " left join taxon gu on gu.taxon_name = substring_index(s.original_taxon_name, ' ', 1)"
            + " where s.taxon_name like '% %' and ("
            + "    (g.taxarank = 'genus' and g.status = '" + Status.SYNONYM + "')"
            + " or (gu.taxarank = 'genus' and gu.status = '" + Status.SYNONYM + "')"
            + placeholders + ")"
            + " group by s.access_group, uploaded, s.taxon_name"
            + " order by s.access_group, uploaded, s.taxon_name";
    }

    /**
     * Third-pass candidates (GenusConceptRule): specimens filed under a morphospecies or indet name of an old genus
     * that has a rule, in a bioregion some rule names (the rule itself decides per genus and bioregion), grouped
     * by bioregion too. The genus names and bioregions come from genus_concept_rule rows (an admin form), so they
     * are bound as parameters (conceptCandidatesParams, in the same order), and the genus is compared exactly
     * (substring_index), not with LIKE, where the "_" of a morphogenus name would be a wildcard (review of #321).
     */
    public static String conceptCandidatesSql(List<GenusConceptRule.Rule> rules) {
        int genera = GenusConceptRule.oldGenera(rules).size();
        int bioregions = GenusConceptRule.bioregions(rules).size();
        String where = genera == 0 || bioregions == 0 ? "1 = 0"
            : "substring_index(s.taxon_name, ' ', 1) in (" + marks(genera) + ") and s.taxon_name like '% %'"
              + " and s.bioregion in (" + marks(bioregions) + ")";
        return "select s.access_group, coalesce(nullif(s.original_taxon_name, ''), s.taxon_name) uploaded, s.taxon_name, s.bioregion, count(*) n"
            + " from specimen s"
            + " where " + where
            + " group by s.access_group, uploaded, s.taxon_name, s.bioregion"
            + " order by s.access_group, uploaded, s.taxon_name, s.bioregion";
    }

    /** The parameters of conceptCandidatesSql, in order: the old genera, then the bioregions (none when either is empty). */
    public static List<String> conceptCandidatesParams(List<GenusConceptRule.Rule> rules) {
        List<String> genera = new ArrayList<>(GenusConceptRule.oldGenera(rules));
        List<String> bioregions = new ArrayList<>(GenusConceptRule.bioregions(rules));
        List<String> out = new ArrayList<>();
        if (genera.isEmpty() || bioregions.isEmpty()) return out;
        out.addAll(genera);
        out.addAll(bioregions);
        return out;
    }

    private static String marks(int n) {
        return String.join(", ", java.util.Collections.nCopies(n, "?"));
    }

    /**
     * The approved old genus concepts, or null when they cannot be read. Then the second and third passes are skipped
     * that night (review of #324: without the rules the second pass would move names an approved rule moved earlier back
     * to the old genus); the first pass goes on.
     */
    static List<GenusConceptRule.Rule> approvedConceptRules(Connection connection) {
        try {
            return new GenusConceptRuleDb(connection).approved();
        } catch (SQLException | RuntimeException e) {
            s_log.error("approvedConceptRules() old genus concept rules not read, second and third passes skipped: " + e);
            return null;
        }
    }

    /** True when an earlier pass of this run already has a change for these specimens (group, uploaded and current name). */
    public static boolean alreadyMoved(List<Change> changes, int groupId, String uploaded, String current) {
        for (Change c : changes) {
            if (c.groupId == groupId && c.oldName.equals(current) && java.util.Objects.equals(c.uploadedName, uploaded)) return true;
        }
        return false;
    }

    /** Apply mode changes nothing when more specimens than maxChanges would move in one run. */
    public static boolean overCap(int specimens, int maxChanges) {
        return specimens > maxChanges;
    }

    // ---------------------------------------------------------------- one run

    /** The specimens of one (group, uploaded name, current name) that move to one new name. */
    public static final class Change {
        public final int groupId;
        public final String uploadedName;
        public final String oldName;
        public final String newName;
        public final String newOriginalName;
        public final String antcatStatus;
        public final NameUpdateReason reason;
        public final List<String[]> specimens = new ArrayList<>();   // code, bioregion
        /**
         * Second pass: the genus row (e.g. dorylinaelioponera) of a morphospecies or indet name that has no taxon
         * row yet; apply mode makes it (createMovedTaxon). Null otherwise.
         */
        String newTaxonGenus;
        /** A person's decision for one specimen: only this code. Null: every specimen of the group and names. */
        String code;
        /** Third pass (GenusConceptRule): only the specimens of this bioregion. Null: any bioregion. */
        String bioregion;
        public Change(int groupId, String uploadedName, String oldName, String newName, String newOriginalName, String antcatStatus) {
            this(groupId, uploadedName, oldName, newName, newOriginalName, antcatStatus, null);
        }
        Change(int groupId, String uploadedName, String oldName, String newName, String newOriginalName, String antcatStatus, NameUpdateReason reason) {
            this.groupId = groupId;
            this.uploadedName = uploadedName;
            this.oldName = oldName;
            this.newName = newName;
            this.newOriginalName = newOriginalName;
            this.antcatStatus = antcatStatus;
            this.reason = reason;
        }
    }

    public static final class Summary {
        public String requestedMode;
        public String rowMode;          // CHANGED, WOULD_CHANGE, or null when nothing ran
        public int specimens;
        public int names;
        public final Map<Integer, Integer> byGroup = new TreeMap<>();
        public final Map<Outcome, Integer> skipped = new LinkedHashMap<>();
        public boolean capped;
        public int maxChanges;
        public int parkedRenamed;
        public int sharedSpecimens;     // held back: name shared by two or more AntCat taxa
        public int keptValidSpecimens;  // left on a name AntCat calls valid (listed on the page)
        public int genusSpecimens;      // of specimens: moved by the second pass (genus synonym or no subfamily, GenusSynonymRule)
        public int noGenusSpecimens;    // left: no subfamily and a genus AntCat does not have (listed on the page)
        public int noCombinationSpecimens;  // left: species not in AntCat under a synonym genus (listed for the AntCat editors)
        public int conceptSpecimens;    // of specimens: moved by an approved old genus concept (GenusConceptRule)
        public int spellingSpecimens;   // under an old spelling of the same AntCat taxon (of specimens, unless only reported)
        public boolean spellingReportOnly;
        public int spellingHeldSpecimens;
        public String spellingStopped;  // why old spellings were left alone in this run (the AntCat file), or null
        public int spellingListRows, spellingListRowsRemoved;   // list entries under an old spelling; of these left, because a curator removed the name there
        public boolean spellingListsMoved;
        public final Map<String, String> spellingHeld = new TreeMap<>();   // old spelling, why a person has to decide
        public int taxaCreated;         // taxon rows made for moved morphospecies and indets (apply only)
        public long millis;
        public String note;             // skipped / failed

        public String line() {
            StringBuilder b = new StringBuilder("name update: ");
            if (rowMode == null) {
                return b.append(note == null ? "nothing done" : note).toString();
            }
            String modeLabel = CHANGED.equals(rowMode) ? "apply: changed" : (capped ? "apply refused: above maxChanges=" + maxChanges + ", nothing changed" : "report: would change");
            b.append(String.format("%,d", specimens)).append(" specimens in ").append(byGroup.size()).append(" groups (").append(modeLabel).append(")");
            if (!byGroup.isEmpty()) {
                b.append(" [");
                int i = 0;
                for (Map.Entry<Integer, Integer> e : byGroup.entrySet()) {
                    if (i++ > 0) b.append(", ");
                    if (i > 12) { b.append("..."); break; }
                    b.append(groupLabel(e.getKey())).append(" ").append(e.getValue());
                }
                b.append("]");
            }
            b.append(", ").append(names).append(" names");
            int skippedTotal = 0;
            StringBuilder s = new StringBuilder();
            for (Map.Entry<Outcome, Integer> e : skipped.entrySet()) {
                if (e.getKey() == Outcome.UNCHANGED || e.getValue() == 0) continue;
                skippedTotal += e.getValue();
                if (s.length() > 0) s.append(", ");
                s.append(e.getValue()).append(" ").append(e.getKey().label);
            }
            if (skippedTotal > 0) b.append("; left alone (names): ").append(s);
            if (genusSpecimens > 0) b.append("; of these, by genus synonym or missing subfamily: ").append(String.format("%,d", genusSpecimens))
                .append(taxaCreated > 0 ? " (" + taxaCreated + " morphospecies/indet taxa added)" : "");
            if (spellingSpecimens > 0) b.append(spellingReportOnly ? "; listed only, AntCat respelled the name: " : "; of these, AntCat respelled the name: ")
                .append(String.format("%,d", spellingSpecimens));
            if (spellingStopped != null) b.append("; OLD SPELLINGS NOT FOLLOWED in this run: ").append(spellingStopped);
            if (spellingListRows > 0) b.append(spellingListsMoved ? "; list entries moved to AntCat's spelling: " : "; list entries under an old spelling: ").append(spellingListRows);
            if (spellingListRowsRemoved > 0) b.append("; list entries left, a curator removed the name there: ").append(spellingListRowsRemoved);
            if (spellingHeldSpecimens > 0) b.append("; old spellings held for a person: ").append(spellingHeldSpecimens).append(" specimens, ")
                .append(spellingHeld.size()).append(" names");
            if (conceptSpecimens > 0) b.append("; of these, by an approved old genus concept: ").append(String.format("%,d", conceptSpecimens));
            if (sharedSpecimens > 0) b.append("; for the curator to confirm (shared name): ").append(sharedSpecimens).append(" specimens");
            if (noGenusSpecimens > 0) b.append("; genus not in AntCat (no subfamily), for the curator: ").append(noGenusSpecimens).append(" specimens");
            if (noCombinationSpecimens > 0) b.append("; combination not in AntCat, for the AntCat editors: ").append(noCombinationSpecimens).append(" specimens");
            if (parkedRenamed > 0) b.append("; parked list entries moved: ").append(parkedRenamed);
            b.append("; ").append(String.format("%.1f", millis / 60000.0)).append(" min. See the Name update report (nameUpdates.do).");
            if (note != null) b.append(" ").append(note);
            return b.toString();
        }
    }

    static String groupLabel(int groupId) {
        try {
            Group g = GroupMgr.getGroup(groupId);
            if (g != null && g.getAbbrev() != null && !g.getAbbrev().isEmpty()) return g.getAbbrev();
            if (g != null && g.getName() != null) return g.getName();
        } catch (RuntimeException e) {
            // GroupMgr not loaded (tests)
        }
        return "group " + groupId;
    }

    /**
     * Runs the step once, unless a specimen upload is running (then it does nothing). While it runs,
     * uploads are refused ("nightly name update"). mode REPORT records what would change; APPLY
     * changes the specimens (or, above maxChanges, records them as would_change and changes nothing).
     * The caller commits.
     */
    public static Summary runLocked(Connection connection, String mode, int maxChanges) throws SQLException {
        return runLocked(connection, mode, maxChanges, SpellingHistoryDb.mode());
    }

    static Summary runLocked(Connection connection, String mode, int maxChanges, String spellingMode) throws SQLException {
        String lockName = "nightly name update";
        if (!UploadAction.claimUploadProcess(lockName)) {
            Summary s = new Summary();
            s.requestedMode = mode;
            s.note = "skipped: an upload is running (" + UploadAction.getIsInUploadProcess() + ")";
            return s;
        }
        try {
            return run(connection, mode, maxChanges, null, spellingMode);
        } finally {
            UploadAction.releaseUploadProcess(lockName);   // only if still ours
        }
    }

    /** Candidates: names that can change. Everything else is filed under its uploaded name and that name is not a synonym etc. */
    static String candidatesSql() {
        return "select s.access_group, coalesce(nullif(s.original_taxon_name, ''), s.taxon_name) uploaded, s.taxon_name, count(*) n"
            + " from specimen s"
            + " left join taxon tu on tu.taxon_name = coalesce(nullif(s.original_taxon_name, ''), s.taxon_name)"
            + " where (s.original_taxon_name is not null and s.original_taxon_name != '' and s.original_taxon_name != s.taxon_name)"
            + "    or tu.status in " + Status.usesCurrentValidNameSqlList()
            + " group by s.access_group, uploaded, s.taxon_name"
            + " order by s.access_group, uploaded, s.taxon_name";
    }

    /** Specimens under their uploaded name when AntWeb has no recognized name for it: an old spelling, perhaps. */
    static String unrecognizedSql() {
        return "select s.access_group, s.taxon_name uploaded, s.taxon_name, count(*) n"
            + " from specimen s left join taxon t on t.taxon_name = s.taxon_name"
            + " where (s.original_taxon_name is null or s.original_taxon_name = '' or s.original_taxon_name = s.taxon_name)"
            + "   and s.taxon_name is not null and (t.taxon_name is null or t.status = '" + Status.UNRECOGNIZED + "')"
            + " group by s.access_group, s.taxon_name"
            + " order by s.access_group, s.taxon_name";
    }

    static final String SPECIMENS_SQL = "select code, bioregion from specimen"
        + " where access_group = ? and taxon_name = ? and coalesce(nullif(original_taxon_name, ''), taxon_name) = ?";

    /**
     * Added to SPECIMENS_SQL and UPDATE_SQL of every move of a name: a specimen a person decided under this uploaded name
     * is moved only by its decision, never with the others of the name (else it would go back and forth every night
     * when the old name is a valid one). old_name has no subfamily: "pheidole mutica" for "myrmicinaepheidole mutica".
     */
    static final String UNDECIDED_SQL = " and not exists (select 1 from " + SpellingHistoryDb.BY_SPECIMEN + " d where d.code = specimen.code"
        + " and d.antcat_id > 0 and right(coalesce(nullif(specimen.original_taxon_name, ''), specimen.taxon_name), char_length(d.old_name)) = d.old_name)";

    // Read at the start of every run; the table is only ever added (nothing creates it here).
    private static volatile boolean s_decisions = false;

    private static String undecided() { return s_decisions ? UNDECIDED_SQL : ""; }

    /** Added to SPECIMENS_SQL and UPDATE_SQL for a third-pass move (one bioregion). */
    static final String BIOREGION_SQL = " and bioregion = ?";

    static final String UPDATE_SQL = "update specimen set taxon_name = ?, original_taxon_name = ?, status = ?,"
        + " family = ?, subfamily = ?, tribe = ?, genus = ?, subgenus = ?, species = ?, subspecies = ?"
        + " where access_group = ? and taxon_name = ? and coalesce(nullif(original_taxon_name, ''), taxon_name) = ?";

    public static Summary run(Connection connection, String mode, int maxChanges) throws SQLException {
        return run(connection, mode, maxChanges, null);
    }

    /** shared: the names shared by two or more AntCat taxa; null reads them (sharedNames). */
    public static Summary run(Connection connection, String mode, int maxChanges, SharedNames shared) throws SQLException {
        return run(connection, mode, maxChanges, shared, OFF);
    }

    /** spellingMode: off, report (old spellings are listed, not moved) or apply (moved like every other change). */
    public static Summary run(Connection connection, String mode, int maxChanges, SharedNames shared, String spellingMode) throws SQLException {
        long start = System.currentTimeMillis();
        Summary summary = new Summary();
        summary.requestedMode = mode;
        summary.maxChanges = maxChanges;
        if (!REPORT.equals(mode) && !APPLY.equals(mode)) {
            summary.note = "off";
            return summary;
        }
        new SpecimenNameUpdateDb(connection).ensureSchema();
        s_decisions = new SpellingHistoryDb(connection).tablesExist();
        for (Outcome o : Outcome.values()) summary.skipped.put(o, 0);

        Timestamp runDate;
        try (Statement stmt = connection.createStatement(); ResultSet r = stmt.executeQuery("select now()")) {
            r.next();
            runDate = r.getTimestamp(1);
        }

        Set<String> placeholders = SharedNameReport.placeholders(connection);   // as the upload reads them

        boolean spelling = REPORT.equals(spellingMode) || APPLY.equals(spellingMode);
        if (spelling && SpellingHistoryDb.stopped() != null) {
            summary.spellingStopped = SpellingHistoryDb.stopped();
            spelling = false;
        }
        SpellingHistory.Index spellings = spelling ? new SpellingHistoryDb(connection).index() : SpellingHistory.Index.EMPTY;
        // the specimens whose species a curator chose: no longer listed as waiting for a decision
        java.util.Set<String> chosenCodes = new java.util.HashSet<>();
        if (!spellings.isEmpty()) for (SpellingHistoryDb.SpecimenDecision s : new SpellingHistoryDb(connection).specimenDecisions())
            if (spellings.valid(s.antcatId) != null) chosenCodes.add(s.code + "\t" + s.oldName);
        CurrentValidNameRule.Lookup lookup = CurrentValidNameRule.plainLookup(connection, spellings);
        Map<String, CurrentValidNameRule.Result> ruleCache = new java.util.HashMap<>();
        Map<String, Boolean> homonymCache = new java.util.HashMap<>();
        Map<String, Boolean> currentValidCache = new java.util.HashMap<>();
        if (shared == null) shared = sharedNames(connection);
        Reasons reasons = new Reasons(connection);
        List<Change> changes = new ArrayList<>();
        List<Change> spellingOnly = new ArrayList<>();   // spelling=report: listed as would_change, never moved
        List<Change> held = new ArrayList<>();
        List<Change> keptValid = new ArrayList<>();
        Set<String> names = new HashSet<>();

        List<Object[]> candidates = new ArrayList<>();
        try (Statement stmt = connection.createStatement(); ResultSet r = stmt.executeQuery(candidatesSql())) {
            while (r.next()) candidates.add(new Object[] {r.getInt(1), r.getString(2), r.getString(3)});
        }
        // Old spellings: only the names AntCat respelled are added, so every other count of the run stays as it was.
        if (!spellings.isEmpty()) try (Statement stmt = connection.createStatement(); ResultSet r = stmt.executeQuery(unrecognizedSql())) {
            while (r.next()) {
                SpellingHistory.Answer a = lookup.respelled(r.getString(2));
                if (a == null) continue;
                if (a.held != null) {
                    summary.spellingHeld.put(r.getString(2), a.held);
                    summary.spellingHeldSpecimens += r.getInt(4);
                } else {
                    candidates.add(new Object[] {r.getInt(1), r.getString(2), r.getString(3)});
                }
            }
        }
        for (Object[] c : candidates) {
            int groupId = (Integer) c[0];
            String uploaded = (String) c[1];
            String current = (String) c[2];
            if (uploaded == null || current == null) continue;
            CurrentValidNameRule.Result rule = ruleCache.get(uploaded);
            if (rule == null) {
                rule = CurrentValidNameRule.decide(uploaded, lookup);
                ruleCache.put(uploaded, rule);
            }
            Boolean uploadedHomonym = homonymCache.get(uploaded);
            if (uploadedHomonym == null) {
                uploadedHomonym = lookup.isHomonym(uploaded);
                homonymCache.put(uploaded, uploadedHomonym);
            }
            Boolean currentValid = currentValidCache.get(current);
            if (currentValid == null) {
                CurrentValidNameRule.TaxonRow cur = lookup.getTaxon(current);
                currentValid = cur != null && Status.VALID.equals(cur.status);
                currentValidCache.put(current, currentValid);
            }
            // The same detection as the specimen upload (SharedNameReport.involved, 2026-10-20).
            Decision d = decide(uploaded, current, placeholders::contains, rule, uploadedHomonym, currentValid, shared);
            // A name a person decided (a yes on its row) is not held again as a shared name or a homonym.
            if (d.outcome == Outcome.SHARED_NAME && rule.respelling != null && "yes".equals(rule.respelling.row.decision)) {
                d = decideMove(uploaded, current, rule, currentValid);
            }
            if (d.outcome == Outcome.SHARED_NAME) {
                summary.skipped.merge(d.outcome, 1, Integer::sum);
                CurrentValidNameRule.TaxonRow row = lookup.getTaxon(current);
                Change h = new Change(groupId, uploaded, current, "", null, row == null ? null : row.status,
                    new NameUpdateReason(d.reason, null));
                addSpecimens(connection, h);
                if (!h.specimens.isEmpty()) held.add(h);
                continue;
            }
            if (d.outcome == Outcome.CURRENT_VALID) {
                // Listed for a spot check: filed under current (valid), the uploaded name points to rule.validTaxonName.
                summary.skipped.merge(d.outcome, 1, Integer::sum);
                Change k = new Change(groupId, uploaded, current, rule.validTaxonName == null ? "" : rule.validTaxonName, null, rule.uploadedStatus, null);
                addSpecimens(connection, k);
                if (!k.specimens.isEmpty()) keptValid.add(k);
                continue;
            }
            if (d.outcome != Outcome.CHANGE) {
                summary.skipped.merge(d.outcome, 1, Integer::sum);
                continue;
            }
            CurrentValidNameRule.TaxonRow oldRow = lookup.getTaxon(current);
            Change change = new Change(groupId, uploaded, current, d.newName, d.newOriginalName, oldRow == null ? null : oldRow.status,
                rule.respelling != null ? NameUpdateReason.respelled(rule.respelling) : reasons.get(uploaded, current, d.newName));
            addSpecimens(connection, change);
            if (change.specimens.isEmpty()) continue;
            if (rule.respelling != null) {
                summary.spellingSpecimens += change.specimens.size();
                if (!APPLY.equals(spellingMode)) {
                    spellingOnly.add(change);
                    continue;
                }
            }
            changes.add(change);
            summary.specimens += change.specimens.size();
            summary.byGroup.merge(groupId, change.specimens.size(), Integer::sum);
            names.add(current + "\t" + d.newName);
        }

        // One specimen at a time, by a person's decision (homonyms, divided species; Brian Fisher, 2026-12-24): only while
        // it is uploaded under the decided name, and only to a name that is valid today.
        if (!spellings.isEmpty()) for (SpellingHistoryDb.SpecimenDecision s : new SpellingHistoryDb(connection).specimenDecisions()) {
            if (!s.oldName.equals(spellings.withoutSubfamily(s.uploaded))) continue;   // another identification since
            if (s.antcatId == SharedNameChoices.TAKEN_BACK) {
                // a choice taken back (D-693): filed under the uploaded name again, then held as before
                CurrentValidNameRule.TaxonRow was = s.filed.equals(s.uploaded) ? null : lookup.getTaxon(s.uploaded);
                if (was == null) continue;
                CurrentValidNameRule.TaxonRow filedRow = lookup.getTaxon(s.filed);
                Change back = new Change(s.groupId, s.uploaded, s.filed, s.uploaded, null, filedRow == null ? null : filedRow.status,
                    new NameUpdateReason("the curator took the choice of species back", null));
                back.code = s.code;
                back.specimens.add(new String[] {s.code, s.bioregion});
                summary.spellingSpecimens++;
                if (!APPLY.equals(spellingMode)) { spellingOnly.add(back); continue; }
                changes.add(back);
                summary.specimens++;
                summary.byGroup.merge(s.groupId, 1, Integer::sum);
                names.add(s.filed + "\t" + s.uploaded);
                continue;
            }
            SpellingHistory.Name now = spellings.valid(s.antcatId);
            String target = now == null ? null : now.taxonName();
            CurrentValidNameRule.TaxonRow row = target == null ? null : lookup.getTaxon(target);
            if (row == null || !Status.VALID.equals(row.status)) {
                summary.spellingHeld.put(s.oldName + " (" + s.code + ")", "AntCat " + s.antcatId + " is not one valid name today");
                summary.spellingHeldSpecimens++;
                continue;
            }
            if (target.equals(s.filed)) continue;
            CurrentValidNameRule.TaxonRow oldRow = lookup.getTaxon(s.filed);
            Change change = new Change(s.groupId, s.uploaded, s.filed, target, target.equals(s.uploaded) ? null : s.uploaded,
                oldRow == null ? null : oldRow.status, NameUpdateReason.decidedForSpecimen(s.oldName, now, s.note));
            change.code = s.code;
            change.specimens.add(new String[] {s.code, s.bioregion});
            summary.spellingSpecimens++;
            if (!APPLY.equals(spellingMode)) {
                spellingOnly.add(change);
                continue;
            }
            changes.add(change);
            summary.specimens++;
            summary.byGroup.merge(s.groupId, 1, Integer::sum);
            names.add(s.filed + "\t" + target);
        }

        // Second pass (Brian Fisher, 2026-11-03): a morphospecies or indet in a synonym genus goes to the valid
        // genus; a name filed without a subfamily ("(formicidae)pyramica ludovici") goes where the upload would
        // file it now. GenusSynonymRule decides; the moves go through the same cap, rows and update as above.
        List<Change> noGenus = new ArrayList<>();
        List<Change> noCombination = new ArrayList<>();
        // the approved old genus concepts, read once per run (third pass below; the second pass leaves their moves alone)
        List<GenusConceptRule.Rule> conceptRules = approvedConceptRules(connection);
        GenusSynonymRule.Genera genera = GenusSynonymRule.plainGenera(connection);
        Map<String, GenusSynonymRule.Result> genusCache = new java.util.HashMap<>();
        List<Object[]> genusCandidates = new ArrayList<>();
        if (conceptRules != null) try (Statement stmt = connection.createStatement(); ResultSet r = stmt.executeQuery(genusCandidatesSql())) {
            while (r.next()) genusCandidates.add(new Object[] {r.getInt(1), r.getString(2), r.getString(3)});
        }
        for (Object[] c : genusCandidates) {
            int groupId = (Integer) c[0];
            String uploaded = (String) c[1];
            String current = (String) c[2];
            if (uploaded == null || current == null) continue;
            GenusSynonymRule.Result onUploaded = genusRule(uploaded, lookup, genera, genusCache);
            GenusSynonymRule.Result onCurrent = uploaded.equals(current) ? onUploaded : genusRule(current, lookup, genera, genusCache);
            Boolean currentValid = currentValidCache.get(current);
            if (currentValid == null) {
                CurrentValidNameRule.TaxonRow cur = lookup.getTaxon(current);
                currentValid = cur != null && Status.VALID.equals(cur.status);
                currentValidCache.put(current, currentValid);
            }
            GenusDecision gd = decideGenus(uploaded, current, onUploaded, onCurrent, currentValid);
            // A name the third pass made from where this pass would file the uploaded name stays (review of #321:
            // "(formicidae)mesoponera (indet)" -> Mesoponera (indet) -> Xiphopelta (indet) -> back again every night)
            if (gd.outcome == Outcome.CHANGE && byConceptRule(conceptRules, gd.newName, current)) {
                summary.skipped.merge(Outcome.UNCHANGED, 1, Integer::sum);
                continue;
            }
            GenusSynonymRule.Result g = gd.rule;
            if (gd.outcome == Outcome.CHANGE && g.kind == GenusSynonymRule.Kind.SPECIES_RULE) {
                // A species name: the shared-name hold of the first pass and of the upload (SharedNameReport).
                SharedNameReport.Held h = SharedNameReport.involved(g.rebuiltName, g.rebuiltName, g.speciesRule,
                    lookup.isHomonym(g.rebuiltName), placeholders::contains, shared);
                if (h != null) gd = new GenusDecision(Outcome.SHARED_NAME, g, null, null);
            }
            if (gd.outcome == Outcome.SHARED_NAME) {
                summary.skipped.merge(gd.outcome, 1, Integer::sum);
                SharedNameReport.Held h = SharedNameReport.involved(g.rebuiltName, g.rebuiltName, g.speciesRule,
                    lookup.isHomonym(g.rebuiltName), placeholders::contains, shared);
                String why = h != null ? SharedNameReport.reason(h, g.rebuiltName, g.rebuiltName)
                    : "name is shared by two or more AntCat taxa; please confirm the identification";
                Change hc = new Change(groupId, uploaded, current, "", null, null, new NameUpdateReason(why, null));
                addSpecimens(connection, hc);
                if (!hc.specimens.isEmpty()) held.add(hc);
                continue;
            }
            if (gd.outcome == Outcome.GENUS_NOT_IN_ANTCAT) {
                summary.skipped.merge(gd.outcome, 1, Integer::sum);
                Change nc = new Change(groupId, uploaded, current, "", null, null, null);
                addSpecimens(connection, nc);
                if (!nc.specimens.isEmpty()) noGenus.add(nc);
                continue;
            }
            if (gd.outcome == Outcome.COMBINATION_NOT_IN_ANTCAT) {
                summary.skipped.merge(gd.outcome, 1, Integer::sum);
                CurrentValidNameRule.TaxonRow genusRow = g.genus == null ? null : lookup.getTaxon(g.genus);
                Change cc = new Change(groupId, uploaded, current, g.validGenus == null ? "" : g.validGenus, null,
                    genusRow == null ? null : genusRow.status, null);
                addSpecimens(connection, cc);
                if (!cc.specimens.isEmpty()) noCombination.add(cc);
                continue;
            }
            if (gd.outcome != Outcome.CHANGE) {
                summary.skipped.merge(gd.outcome, 1, Integer::sum);
                continue;
            }
            CurrentValidNameRule.TaxonRow target = lookup.getTaxon(gd.newName);
            String newTaxonGenus = null;
            if (target == null) {
                // Only a morphospecies or indet gets a new taxon row, under its (valid) genus row.
                if (!Taxon.isMorphoOrIndet(gd.newName)) {
                    summary.skipped.merge(Outcome.NO_TARGET, 1, Integer::sum);
                    continue;
                }
                newTaxonGenus = GenusSynonymRule.genusPart(gd.newName);
            }
            Change change = new Change(groupId, uploaded, current, gd.newName, gd.newOriginalName, genusStatus(g, lookup),
                genusReason(reasons, g, uploaded, current, gd.newName));
            change.newTaxonGenus = newTaxonGenus;
            addSpecimens(connection, change);
            if (change.specimens.isEmpty()) continue;
            changes.add(change);
            summary.specimens += change.specimens.size();
            summary.genusSpecimens += change.specimens.size();
            summary.byGroup.merge(groupId, change.specimens.size(), Integer::sum);
            names.add(current + "\t" + gd.newName);
        }

        // Third pass (Brian Fisher, 2026-11-03): approved old genus concepts (GenusConceptRule), e.g. Mesoponera in the
        // Afrotropical and Malagasy regions is Xiphopelta. Morphospecies and indets of those bioregions only.
        List<Object[]> conceptCandidates = new ArrayList<>();
        // the second pass's changes: the third pass skips their specimens, not its own other bioregions (review of #324)
        List<Change> beforeThirdPass = new ArrayList<>(changes);
        if (conceptRules != null) try (java.sql.PreparedStatement stmt = connection.prepareStatement(conceptCandidatesSql(conceptRules))) {
            List<String> params = conceptCandidatesParams(conceptRules);
            for (int i = 0; i < params.size(); i++) stmt.setString(i + 1, params.get(i));
            try (ResultSet r = stmt.executeQuery()) {
                while (r.next()) conceptCandidates.add(new Object[] {r.getInt(1), r.getString(2), r.getString(3), r.getString(4)});
            }
        }
        Map<String, NameUpdateReason> conceptReasons = new java.util.HashMap<>();
        for (Object[] c : conceptCandidates) {
            int groupId = (Integer) c[0];
            String uploaded = (String) c[1];
            String current = (String) c[2];
            String bioregion = (String) c[3];
            if (uploaded == null || current == null || bioregion == null) continue;
            GenusConceptRule.Move move = GenusConceptRule.decide(conceptRules, current, bioregion, lookup);
            if (move == null || move.newName.equals(current)) continue;
            if (alreadyMoved(beforeThirdPass, groupId, uploaded, current)) continue;   // the second pass moved them this run
            String key = move.rule.oldGenus + "\t" + bioregion;
            NameUpdateReason reason = conceptReasons.get(key);
            if (reason == null) {
                reason = GenusConceptRule.reason(move.rule, bioregion, reasons.info(move.rule.newGenus).antcatId);
                conceptReasons.put(key, reason);
            }
            CurrentValidNameRule.TaxonRow oldGenusRow = lookup.getTaxon(move.rule.oldGenus);
            Change change = new Change(groupId, uploaded, current, move.newName, move.newName.equals(uploaded) ? null : uploaded,
                oldGenusRow == null ? null : oldGenusRow.status, reason);
            change.bioregion = bioregion;
            if (lookup.getTaxon(move.newName) == null) change.newTaxonGenus = move.rule.newGenus;
            addSpecimens(connection, change);
            if (change.specimens.isEmpty()) continue;
            changes.add(change);
            summary.specimens += change.specimens.size();
            summary.conceptSpecimens += change.specimens.size();
            summary.byGroup.merge(groupId, change.specimens.size(), Integer::sum);
            names.add(current + "\t" + move.newName);
        }
        summary.names = names.size();

        boolean apply = APPLY.equals(mode);
        if (apply && overCap(summary.specimens, maxChanges)) {
            summary.capped = true;
            apply = false;
        }
        summary.rowMode = apply ? CHANGED : WOULD_CHANGE;

        SpecimenNameUpdateDb db = new SpecimenNameUpdateDb(connection);
        db.deletePreview();   // the page shows only the latest preview; changed rows are the history
        if (apply) {
            Set<String> created = new HashSet<>();
            for (Change change : changes) {
                if (change.newTaxonGenus != null && created.add(change.newName)
                        && createMovedTaxon(connection, change.newName, change.newTaxonGenus, change.groupId)) {
                    summary.taxaCreated++;
                }
                applyChange(connection, change);
            }
        }
        db.insert(runDate, summary.rowMode, changes);
        db.insert(runDate, WOULD_CHANGE, spellingOnly);
        summary.spellingReportOnly = !spellingOnly.isEmpty();
        db.deleteShared();   // the list for the curators is the latest run's
        db.insert(runDate, SHARED, held);
        for (Change h : held) summary.sharedSpecimens += h.specimens.size();
        db.deleteMode(KEPT_VALID);   // likewise the list of names kept on a valid name
        db.insert(runDate, KEPT_VALID, keptValid);
        for (Change k : keptValid) summary.keptValidSpecimens += k.specimens.size();
        db.deleteMode(NO_GENUS);   // and the list of genera AntCat does not have
        db.insert(runDate, NO_GENUS, noGenus);
        for (Change n : noGenus) summary.noGenusSpecimens += n.specimens.size();
        db.deleteMode(NO_COMBINATION);   // and the list of combinations for the AntCat editors
        db.insert(runDate, NO_COMBINATION, noCombination);
        for (Change n : noCombination) summary.noCombinationSpecimens += n.specimens.size();
        summary.parkedRenamed = moveParkedListEntries(connection, lookup, apply);
        if (!spellings.isEmpty()) {
            // Lists keep names that no specimen has (a project's Philidris cordata; Brian Fisher, 2026-12-24).
            SpellingHistoryLists.Result lists = SpellingHistoryLists.follow(connection, spellings, apply && APPLY.equals(spellingMode));
            summary.spellingListRows = lists.moved;
            summary.spellingListRowsRemoved = lists.keptOut;
            summary.spellingListsMoved = apply && APPLY.equals(spellingMode);
        }

        summary.millis = System.currentTimeMillis() - start;
        if (summary.capped) {
            s_log.warn("run() " + summary.specimens + " specimens would change, above maxChanges=" + maxChanges + ": nothing changed");
        }
        return summary;
    }

    private static GenusSynonymRule.Result genusRule(String name, CurrentValidNameRule.Lookup lookup, GenusSynonymRule.Genera genera,
                                                     Map<String, GenusSynonymRule.Result> cache) throws SQLException {
        GenusSynonymRule.Result r = cache.get(name);
        if (r == null) {
            r = GenusSynonymRule.decide(name, lookup, genera);
            cache.put(name, r);
        }
        return r;
    }

    /** specimen_name_update.antcat_status of a second-pass move: the uploaded species name's status, else the genus's. */
    private static String genusStatus(GenusSynonymRule.Result g, CurrentValidNameRule.Lookup lookup) throws SQLException {
        if (g.kind == GenusSynonymRule.Kind.SPECIES_RULE && g.speciesRule != null) return g.speciesRule.uploadedStatus;
        CurrentValidNameRule.TaxonRow row = g.genus == null ? null : lookup.getTaxon(g.genus);
        return row == null ? null : row.status;
    }

    /**
     * The reason of a second-pass move: a genus move, the old genus's AntCat history (Wasmannia as junior synonym
     * of Allomerus); a species name, the first pass's reason from the name it stood for (myrmicinaepyramica
     * ludovici, or the name it is filed under once it had a subfamily) to the new name; a name only placed in its
     * subfamily, that.
     */
    private static NameUpdateReason genusReason(Reasons reasons, GenusSynonymRule.Result g, String uploaded, String current, String newName) {
        switch (g.kind) {
            case GENUS_MOVE:
                return reasons.genus(g.genus, g.validGenus);
            case SPECIES_RULE: {
                boolean placeholderFiled = GenusSynonymRule.placeholderGenus(GenusSynonymRule.genusPart(current)) != null;
                String old = placeholderFiled ? g.rebuiltName : current;
                return reasons.get(old.equals(newName) ? uploaded : g.rebuiltName, old, newName);
            }
            default:
                return reasons.subfamilyPlaced(g.genus);
        }
    }

    /**
     * The taxon row of a moved morphospecies or indet (Brian Fisher, 2026-11-03), as the specimen upload makes one
     * for a new morphospecies/indet name (saveTaxon of the line's taxon item): status morphotaxon or indetermined
     * by the name, family, subfamily, tribe and genus of its genus row, the parent that genus row, species and
     * subspecies the code part of the name; insert_method genusSynonymMove. False when it exists already or the
     * genus row is gone.
     */
    static boolean createMovedTaxon(Connection connection, String taxonName, String genusTaxonName, int groupId) throws SQLException {
        try (PreparedStatement stmt = connection.prepareStatement("select 1 from taxon where taxon_name = ?")) {
            stmt.setString(1, taxonName);
            try (ResultSet r = stmt.executeQuery()) { if (r.next()) return false; }
        }
        String family = null, subfamily = null, tribe = null, genus = null;
        boolean found = false;
        try (PreparedStatement stmt = connection.prepareStatement(
                "select family, subfamily, tribe, genus from taxon where taxon_name = ? and taxarank = 'genus'")) {
            stmt.setString(1, genusTaxonName);
            try (ResultSet r = stmt.executeQuery()) {
                if (r.next()) {
                    found = true;
                    family = r.getString(1);
                    subfamily = r.getString(2);
                    tribe = r.getString(3);
                    genus = r.getString(4);
                }
            }
        }
        if (!found) return false;
        String[] parts = GenusSynonymRule.speciesParts(taxonName);
        String status = Taxon.isIndet(taxonName) ? Status.INDETERMINED : Status.MORPHOTAXON;   // as CurrentValidNameRule.decide
        try (PreparedStatement stmt = connection.prepareStatement("insert into taxon (taxon_name, taxarank, status, family, subfamily, tribe,"
                + " genus, species, subspecies, parent_taxon_name, insert_method, source, access_group) values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)")) {
            int i = 1;
            stmt.setString(i++, taxonName);
            stmt.setString(i++, parts[1] == null ? org.calacademy.antweb.Rank.SPECIES : org.calacademy.antweb.Rank.SUBSPECIES);
            stmt.setString(i++, status);
            stmt.setString(i++, family == null ? "formicidae" : family);
            stmt.setString(i++, subfamily);
            stmt.setString(i++, tribe);
            stmt.setString(i++, genus);
            stmt.setString(i++, parts[0]);
            stmt.setString(i++, parts[1]);
            stmt.setString(i++, genusTaxonName);
            stmt.setString(i++, GenusSynonymRule.INSERT_METHOD);
            stmt.setString(i++, "nightly name update");
            stmt.setInt(i, groupId);
            return stmt.executeUpdate() > 0;
        }
    }

    private static void addSpecimens(Connection connection, Change change) throws SQLException {
        try (PreparedStatement stmt = connection.prepareStatement(SPECIMENS_SQL + undecided() + (change.bioregion != null ? BIOREGION_SQL : ""))) {
            stmt.setInt(1, change.groupId);
            stmt.setString(2, change.oldName);
            stmt.setString(3, change.uploadedName);
            if (change.bioregion != null) stmt.setString(4, change.bioregion);
            try (ResultSet r = stmt.executeQuery()) {
                while (r.next()) change.specimens.add(new String[] {r.getString(1), r.getString(2)});
            }
        }
    }

    /**
     * The names shared by two or more AntCat taxa: SharedNames.load(), read the same way by the specimen
     * upload and nameUpdates.do (the AntCat export the nightly import loaded; the homonym table without it).
     */
    static SharedNames sharedNames(Connection connection) {
        return SharedNames.load(connection);
    }

    /**
     * The reason of each move, from the taxon table (status, antcat_id) and the taxonomic history the
     * AntCat import stored in description_edit. One per (old, new) name; each taxon is read once.
     * If the history cannot be read the move still happens, with the AntCat status as its reason.
     */
    static final class Reasons {
        private final Connection connection;
        private final Map<String, NameUpdateReason> byNames = new java.util.HashMap<>();
        private final Map<String, NameUpdateReason.TaxonInfo> taxa = new java.util.HashMap<>();
        private boolean failed = false;
        private boolean noAuthorDate = false;

        Reasons(Connection connection) {
            this.connection = connection;
        }

        /** True once the taxon table or the history could not be read (the reasons then have no references). */
        boolean failed() {
            return failed;
        }

        /**
         * One reason per (old, new) pair, the same for every group: the uploaded name counts only when
         * the specimen goes back to it (valid again). 2026-10-20 preview: keyed on the uploaded name, the
         * reason followed that name's status and history, so groups that uploaded Camponotus pylartes
         * and Colobopsis pylartes got different reasons for Colobopsis pylartes -> C. impressa.
         */
        NameUpdateReason get(String uploaded, String oldName, String newName) {
            boolean back = newName.equals(uploaded);
            String key = oldName + "\t" + newName + "\t" + back;
            NameUpdateReason r = byNames.get(key);
            if (r == null) {
                r = back ? NameUpdateReason.validAgain(info(oldName), info(newName)) : NameUpdateReason.of(info(oldName), info(newName));
                byNames.put(key, r);
            }
            return r;
        }

        /** The reason of a genus move (GenusSynonymRule), one per pair of genera: the old genus's AntCat history. */
        NameUpdateReason genus(String oldGenus, String newGenus) {
            String key = "genus\t" + oldGenus + "\t" + newGenus;
            NameUpdateReason r = byNames.get(key);
            if (r == null) {
                r = NameUpdateReason.genusSynonym(info(oldGenus), info(newGenus));
                byNames.put(key, r);
            }
            return r;
        }

        /** A name filed without a subfamily, now in its genus's subfamily. */
        NameUpdateReason subfamilyPlaced(String genus) {
            String key = "subfamily\t" + genus;
            NameUpdateReason r = byNames.get(key);
            if (r == null) {
                String subfamily = null;
                if (!failed) {
                    try (PreparedStatement stmt = connection.prepareStatement("select subfamily from taxon where taxon_name = ?")) {
                        stmt.setString(1, genus);
                        try (ResultSet rs = stmt.executeQuery()) { if (rs.next()) subfamily = rs.getString(1); }
                    } catch (SQLException e) {
                        s_log.warn("Reasons.subfamilyPlaced() subfamily not read. e:" + e);
                    }
                }
                r = NameUpdateReason.subfamilyPlaced(info(genus), subfamily);
                byNames.put(key, r);
            }
            return r;
        }

        NameUpdateReason.TaxonInfo info(String taxonName) {
            NameUpdateReason.TaxonInfo info = taxa.get(taxonName);
            if (info != null) return info;
            String status = null;
            Integer antcatId = null;
            String history = null;
            if (!failed) {
                try {
                    try (PreparedStatement stmt = connection.prepareStatement("select status, antcat_id from taxon where taxon_name = ?")) {
                        stmt.setString(1, taxonName);
                        try (ResultSet r = stmt.executeQuery()) {
                            if (r.next()) {
                                status = r.getString(1);
                                int id = r.getInt(2);
                                antcatId = r.wasNull() ? null : id;
                            }
                        }
                    }
                    try (PreparedStatement stmt = connection.prepareStatement(
                            "select content from description_edit where taxon_name = ? and title = 'taxonomichistory' and code is null")) {
                        stmt.setString(1, taxonName);
                        try (ResultSet r = stmt.executeQuery()) {
                            while (r.next()) history = r.getString(1);   // as the taxon page: the last one
                        }
                    }
                } catch (SQLException e) {
                    failed = true;
                    s_log.warn("Reasons.info() taxonomic history not read, reasons without references. e:" + e);
                }
            }
            String authorDate = null;   // the author of an unnecessary replacement name (Lioponera lata: Brown, 1975)
            if (!failed && !noAuthorDate) {
                try (PreparedStatement stmt = connection.prepareStatement("select author_date from taxon where taxon_name = ?")) {
                    stmt.setString(1, taxonName);
                    try (ResultSet r = stmt.executeQuery()) {
                        if (r.next()) authorDate = r.getString(1);
                    }
                } catch (SQLException e) {
                    noAuthorDate = true;
                    s_log.warn("Reasons.info() author_date not read. e:" + e);
                }
            }
            info = new NameUpdateReason.TaxonInfo(Taxon.getPrettyTaxonName(taxonName), status, antcatId, AntcatHistory.parse(history), authorDate);
            taxa.put(taxonName, info);
            return info;
        }
    }

    /**
     * The status a moved specimen gets: that of the taxon it now belongs to, as an upload gives it. A move back to an
     * uploaded name that AntCat does not call valid (TARGET_MISSING) keeps that name's status; it was always "valid".
     * Valid when the taxon has no status.
     */
    public static String specimenStatus(String targetTaxonStatus) {
        return targetTaxonStatus == null || targetTaxonStatus.isBlank() ? Status.VALID : targetTaxonStatus;
    }

    private static void applyChange(Connection connection, Change change) throws SQLException {
        String[] cols = new String[7];
        String targetStatus = null;
        try (PreparedStatement stmt = connection.prepareStatement(
                "select family, subfamily, tribe, genus, subgenus, species, subspecies, status from taxon where taxon_name = ?")) {
            stmt.setString(1, change.newName);
            try (ResultSet r = stmt.executeQuery()) {
                if (r.next()) {
                    for (int i = 0; i < 7; i++) cols[i] = r.getString(i + 1);
                    targetStatus = r.getString(8);
                }
            }
        }
        try (PreparedStatement stmt = connection.prepareStatement(UPDATE_SQL + (change.bioregion != null ? BIOREGION_SQL : "")
                + (change.code != null ? " and code = ?" : undecided()))) {
            stmt.setString(1, change.newName);
            stmt.setString(2, change.newOriginalName);
            stmt.setString(3, specimenStatus(targetStatus));
            for (int i = 0; i < 7; i++) stmt.setString(4 + i, cols[i]);
            stmt.setInt(11, change.groupId);
            stmt.setString(12, change.oldName);
            stmt.setString(13, change.uploadedName);
            if (change.bioregion != null) stmt.setString(14, change.bioregion);
            if (change.code != null) stmt.setString(change.bioregion != null ? 15 : 14, change.code);
            stmt.executeUpdate();
        }
        // As the upload does (processLine): introduced or not depends on the name and the bioregion.
        try (PreparedStatement stmt = connection.prepareStatement("update specimen set is_introduced = ? where code = ? and access_group = ?")) {
            int n = 0;
            for (String[] sp : change.specimens) {
                boolean introduced;
                try {
                    introduced = TaxonPropMgr.isIntroduced(change.newName, sp[1]);
                } catch (RuntimeException e) {
                    return;   // taxon properties not loaded: leave the flags as they are
                }
                stmt.setInt(1, introduced ? 1 : 0);
                stmt.setString(2, sp[0]);
                stmt.setInt(3, change.groupId);
                stmt.addBatch();
                if (++n % 500 == 0) stmt.executeBatch();
            }
            stmt.executeBatch();
        }
    }

    /**
     * Curator list entries parked by the cleanups (taxon_set_parked, PR #180) under a name that has
     * since become a synonym etc. are moved to the current valid name, so that the restore puts them
     * back under the name the list shows. (List rows themselves are moved every night by the AntCat
     * import, TaxonSetDb.updateTaxonSetTaxonNames.) Returns the number of parked entries moved (or, in
     * report mode, that would be moved).
     */
    static int moveParkedListEntries(Connection connection, CurrentValidNameRule.Lookup lookup, boolean apply) throws SQLException {
        new CuratorTaxonSetDb(connection).ensureSchema();
        List<String[]> rows = new ArrayList<>();
        String query = "select p.list_type, p.list_key, p.taxon_name, t.current_valid_name from taxon_set_parked p"
            + " join taxon t on t.taxon_name = p.taxon_name"
            + " where p.restored is null and t.status in " + Status.usesCurrentValidNameSqlList()
            + " and t.current_valid_name is not null";
        try (Statement stmt = connection.createStatement(); ResultSet r = stmt.executeQuery(query)) {
            while (r.next()) rows.add(new String[] {r.getString(1), r.getString(2), r.getString(3), r.getString(4)});
        }
        int moved = 0;
        for (String[] row : rows) {
            String target = lookup.getCurrentValidTaxonName(row[3]);
            if (target == null || target.equals(row[2])) continue;
            ++moved;
            if (!apply) continue;
            boolean exists;
            try (PreparedStatement stmt = connection.prepareStatement(
                    "select 1 from taxon_set_parked where list_type = ? and list_key = ? and taxon_name = ?")) {
                stmt.setString(1, row[0]);
                stmt.setString(2, row[1]);
                stmt.setString(3, target);
                try (ResultSet r = stmt.executeQuery()) { exists = r.next(); }
            }
            String dml = exists
                ? "delete from taxon_set_parked where list_type = ? and list_key = ? and taxon_name = ?"
                : "update taxon_set_parked set taxon_name = ? where list_type = ? and list_key = ? and taxon_name = ?";
            try (PreparedStatement stmt = connection.prepareStatement(dml)) {
                int i = 1;
                if (!exists) stmt.setString(i++, target);
                stmt.setString(i++, row[0]);
                stmt.setString(i++, row[1]);
                stmt.setString(i, row[2]);
                stmt.executeUpdate();
            }
        }
        if (moved > 0 && apply) LogMgr.appendLog("taxonSet.log", "SpecimenNameUpdate parked entries moved to the current valid name:" + moved, true);
        return moved;
    }

    /** One line in compute.log. */
    public static void log(Summary summary) {
        LogMgr.appendLog("compute.log", "  " + summary.line(), true);
    }
}
