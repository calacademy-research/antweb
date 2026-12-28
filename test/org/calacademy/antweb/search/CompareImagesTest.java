package test.org.calacademy.antweb.search;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import junit.framework.TestCase;

import com.google.gson.Gson;

import org.calacademy.antweb.search.CompareImages;

/**
 * Compare images (2026-12-10, the ant team in Madagascar): the images of a few species side by side, one column a
 * species, one view (head, profile, dorsal) and one caste (worker, major or soldier, queen, male) at a time.
 * The page's data: columns in the order the names were pasted, type specimens first in each column.
 */
public class CompareImagesTest extends TestCase {

    public void testCasteOfASpecimen() {
        assertEquals("worker", CompareImages.casteKey("worker", null));
        assertEquals("worker", CompareImages.casteKey("Worker", "minor"));
        assertEquals("major", CompareImages.casteKey("worker", "major/soldier"));
        assertEquals("major", CompareImages.casteKey("worker", "Soldier"));
        assertEquals("queen", CompareImages.casteKey("queen", "alate/dealate"));
        assertEquals("male", CompareImages.casteKey("male", ""));
        assertEquals("other", CompareImages.casteKey(null, null));
        assertEquals("other", CompareImages.casteKey("larva", ""));
    }

    public void testTypesComeFirst() {
        assertEquals(0, CompareImages.typeRank("Holotype of Camponotus hova"));
        assertEquals(0, CompareImages.typeRank("lectotype"));
        assertEquals(0, CompareImages.typeRank("neotype"));
        assertEquals(1, CompareImages.typeRank("syntype of Formica hova"));
        assertEquals(2, CompareImages.typeRank("paratype"));
        assertEquals(2, CompareImages.typeRank("Paralectotype of X y"));
        assertEquals(3, CompareImages.typeRank("type"));
        assertEquals(9, CompareImages.typeRank(""));
        assertEquals(9, CompareImages.typeRank(null));
        // "holotype" inside "not the holotype" is not guessed at: any text naming a kind of type counts as that kind
        assertEquals("holotype", CompareImages.typeLabel("Holotype of Camponotus hova"));
        assertEquals("paralectotype", CompareImages.typeLabel("Paralectotype of X y"));
        assertEquals("type", CompareImages.typeLabel("type of something"));
        assertEquals("", CompareImages.typeLabel(null));
    }

    private static void add(CompareImages c, String code, String genus, String species, String subspecies, String caste,
                            String subcaste, String type, String country, String shot, int number) {
        c.add(code, genus, species, subspecies, caste, subcaste, type, country, shot, number);
    }

    @SuppressWarnings("unchecked")
    public void testColumnsInThePastedOrderWithTypesFirst() {
        CompareImages c = new CompareImages(Arrays.asList("Mystrium rogeri", "Camponotus (Myrmosericus) hova", "Zzgenus none"));
        add(c, "casent0000002", "camponotus", "hova", null, "worker", "", "", "Madagascar", "h", 1);
        add(c, "casent0000002", "camponotus", "hova", null, "worker", "", "", "Madagascar", "p", 1);
        add(c, "casent0000002", "camponotus", "hova", null, "worker", "", "", "Madagascar", "h", 2);
        add(c, "casent0000001", "camponotus", "hova", null, "worker", "major/soldier", "", "Comoros", "h", 1);
        add(c, "casent0000009", "camponotus", "hova", null, "queen", "", "Syntype of Formica hova", "Madagascar", "d", 1);
        add(c, "casent0000005", "camponotus", "hova", "radamae", "worker", "", "", "Madagascar", "h", 1);
        add(c, "casent0000007", "mystrium", "rogeri", "", "male", "", "", "Madagascar", "h", 1);
        add(c, "casent0000003", "anochetus", "goodmani", null, "worker", "", "", "Madagascar", "h", 1);
        add(c, "casent0000003", "anochetus", "goodmani", null, "worker", "", "", "Madagascar", "l", 1);   // labels are left out

        Map<String, Object> data = new Gson().fromJson(c.toJson(), Map.class);
        List<Map<String, Object>> columns = (List<Map<String, Object>>) data.get("columns");
        // pasted names first, in their order, a subspecies after its species, a pasted name without images kept;
        // names that were not pasted (a search by genus) follow by name
        assertEquals(Arrays.asList("Mystrium rogeri", "Camponotus hova", "Camponotus hova radamae", "Zzgenus none", "Anochetus goodmani"),
            Arrays.asList(columns.stream().map(col -> col.get("name")).toArray()));
        assertEquals("description.do?genus=camponotus&species=hova&subspecies=radamae&rank=subspecies", columns.get(2).get("url"));
        assertEquals("description.do?genus=mystrium&species=rogeri&rank=species", columns.get(0).get("url"));
        assertEquals(0, ((List<?>) columns.get(3).get("specimens")).size());

        List<Map<String, Object>> hova = (List<Map<String, Object>>) columns.get(1).get("specimens");
        // the syntype first, then by country (Comoros before Madagascar), then by code
        assertEquals(Arrays.asList("casent0000009", "casent0000001", "casent0000002"),
            Arrays.asList(hova.stream().map(s -> s.get("code")).toArray()));
        assertEquals("syntype", hova.get(0).get("type"));
        assertEquals("queen", hova.get(0).get("caste"));
        assertEquals("major", hova.get(1).get("caste"));
        assertEquals("Comoros", hova.get(1).get("country"));
        Map<String, List<Double>> shots = (Map<String, List<Double>>) hova.get(2).get("shots");
        assertEquals(Arrays.asList(1.0, 2.0), shots.get("h"));
        assertEquals(Arrays.asList(1.0), shots.get("p"));
        assertNull(shots.get("d"));
        List<Map<String, Object>> anochetus = (List<Map<String, Object>>) columns.get(4).get("specimens");
        assertNull(((Map<String, Object>) anochetus.get(0).get("shots")).get("l"));

        assertEquals(4, c.speciesWithImages());
        assertEquals(8, c.imageCount());
        // the JSON goes inside a script element: no "<" as written
        add(c, "x</script>", "a", "b", null, "worker", "", "", "<i>", "h", 1);
        assertFalse(c.toJson().contains("<"));
    }

    @SuppressWarnings("unchecked")
    public void testAPastedNameWithItsAuthorIsThatSpecies() {
        CompareImages c = new CompareImages(Arrays.asList("Mystrium rogeri Forel", "Pheidole JTL202"));
        add(c, "casent0000007", "mystrium", "rogeri", "", "male", "", "", "Madagascar", "h", 1);
        add(c, "jtl000001", "pheidole", "jtl202", "", "worker", "", "", "Costa Rica", "h", 1);
        List<Map<String, Object>> columns = (List<Map<String, Object>>) new Gson().fromJson(c.toJson(), Map.class).get("columns");
        assertEquals(Arrays.asList("Mystrium rogeri", "Pheidole jtl202"), Arrays.asList(columns.stream().map(col -> col.get("name")).toArray()));
    }
    /** Brian 2026-12-12: the type images are often poor; the images curators picked for a species come first, then types. */
    @SuppressWarnings("unchecked")
    public void testPickedSpecimensComeFirstThenTypes() {
        CompareImages c = new CompareImages(Arrays.asList("Camponotus hova"));
        add(c, "casent0000009", "camponotus", "hova", null, "worker", "", "Holotype of Camponotus hova", "Madagascar", "h", 1);
        add(c, "casent0000001", "camponotus", "hova", null, "worker", "", "", "Comoros", "h", 1);
        add(c, "casent0000004", "camponotus", "hova", null, "worker", "", "", "Madagascar", "h", 1);
        add(c, "casent0000008", "camponotus", "hova", null, "worker", "", "paratype", "Madagascar", "h", 1);
        assertEquals(new java.util.TreeSet<>(Arrays.asList("casent0000001", "casent0000004", "casent0000008", "casent0000009")), c.codes());
        c.setPicked(new java.util.HashSet<>(Arrays.asList("casent0000004", "casent0000008", "notshown")));
        List<Map<String, Object>> columns = (List<Map<String, Object>>) new Gson().fromJson(c.toJson(), Map.class).get("columns");
        List<Map<String, Object>> hova = (List<Map<String, Object>>) columns.get(0).get("specimens");
        // picked first (a picked paratype before a picked specimen that is no type), then the holotype, then the rest
        assertEquals(Arrays.asList("casent0000008", "casent0000004", "casent0000009", "casent0000001"),
            Arrays.asList(hova.stream().map(s -> s.get("code")).toArray()));
        assertEquals(Boolean.TRUE, hova.get(0).get("picked"));
        assertEquals(Boolean.TRUE, hova.get(1).get("picked"));
        assertEquals(Boolean.FALSE, hova.get(2).get("picked"));
    }

    private static void addSet(CompareImages c, String code, String species, String caste, String type) {
        for (String shot : new String[] {"h", "p", "d"}) add(c, code, "camponotus", species, null, caste, "", type, "Madagascar", shot, 1);
    }

    /**
     * Brian 2026-12-13: where no curator picked a specimen for a species and caste, AntWeb suggests one, marked
     * "suggested": a full head, profile and dorsal set first, a non-type before a type, then the photographers curators
     * pick most often (their pick rate), then the code. One suggestion per caste with no pick; a pick of that caste wins.
     */
    @SuppressWarnings("unchecked")
    public void testSuggestedWhereNoCuratorPicked() {
        CompareImages c = new CompareImages(Arrays.asList("Camponotus hova", "Camponotus x"));
        addSet(c, "casent0000009", "hova", "worker", "Holotype of Camponotus hova");
        add(c, "casent0000001", "camponotus", "hova", null, "worker", "", "", "Madagascar", "h", 1);   // head only
        addSet(c, "casent0000002", "hova", "worker", "");
        addSet(c, "casent0000003", "hova", "worker", "");
        addSet(c, "casent0000005", "hova", "queen", "");
        addSet(c, "casent0000020", "x", "worker", "");
        addSet(c, "casent0000021", "x", "worker", "");
        addSet(c, "casent0000022", "x", "male", "paratype");
        c.setPicked(new java.util.HashSet<>(Arrays.asList("casent0000020")));
        Map<String, Double> rate = new java.util.HashMap<>();
        rate.put("casent0000002", 0.10);
        rate.put("casent0000003", 0.30);
        rate.put("casent0000001", 0.90);   // the best photographer, but no full set
        rate.put("casent0000021", 0.99);   // a worker of a species whose worker was picked: no suggestion
        c.setSuggested(rate);
        List<Map<String, Object>> columns = (List<Map<String, Object>>) new Gson().fromJson(c.toJson(), Map.class).get("columns");
        List<Map<String, Object>> hova = (List<Map<String, Object>>) columns.get(0).get("specimens");
        List<Map<String, Object>> x = (List<Map<String, Object>>) columns.get(1).get("specimens");
        java.util.Set<Object> hovaSuggested = new java.util.HashSet<>();
        for (Map<String, Object> s : hova) if (Boolean.TRUE.equals(s.get("suggested"))) hovaSuggested.add(s.get("code"));
        assertEquals(new java.util.HashSet<>(Arrays.asList("casent0000003", "casent0000005")), hovaSuggested);
        // suggested specimens come before types and the rest
        assertEquals("casent0000003", hova.get(0).get("code"));
        assertEquals("casent0000009", hova.get(2).get("code"));
        java.util.Set<Object> xSuggested = new java.util.HashSet<>();
        for (Map<String, Object> s : x) if (Boolean.TRUE.equals(s.get("suggested"))) xSuggested.add(s.get("code"));
        // the worker was picked: no worker suggested; the male's only specimen is a paratype: still the best there is
        assertEquals(new java.util.HashSet<>(Arrays.asList("casent0000022")), xSuggested);
        assertEquals(Boolean.TRUE, x.get(0).get("picked"));
        assertEquals(Boolean.FALSE, x.get(0).get("suggested"));
    }

    /** Brian Fisher 2026-12-15: one suggested minor worker and one suggested major (in Pheidole the one suggestion for
        both landed on a major, and no minor worker was marked). A picked major leaves the minor its suggestion. */
    @SuppressWarnings("unchecked")
    public void testAMinorWorkerAndAMajorAreEachSuggested() {
        CompareImages c = new CompareImages(Arrays.asList("Pheidole ala", "Pheidole b"));
        add(c, "casent0000031", "pheidole", "ala", null, "worker", "", "", "Madagascar", "h", 1);
        add(c, "casent0000031", "pheidole", "ala", null, "worker", "", "", "Madagascar", "p", 1);
        add(c, "casent0000031", "pheidole", "ala", null, "worker", "", "", "Madagascar", "d", 1);
        add(c, "casent0000032", "pheidole", "ala", null, "worker", "", "", "Madagascar", "h", 1);
        add(c, "casent0000032", "pheidole", "ala", null, "worker", "", "", "Madagascar", "p", 1);
        add(c, "casent0000032", "pheidole", "ala", null, "worker", "", "", "Madagascar", "d", 1);
        add(c, "casent0000041", "pheidole", "ala", null, "worker", "major/soldier", "", "Madagascar", "h", 1);
        add(c, "casent0000041", "pheidole", "ala", null, "worker", "major/soldier", "", "Madagascar", "p", 1);
        add(c, "casent0000041", "pheidole", "ala", null, "worker", "major/soldier", "", "Madagascar", "d", 1);
        add(c, "casent0000051", "pheidole", "b", null, "worker", "", "", "Madagascar", "h", 1);
        add(c, "casent0000051", "pheidole", "b", null, "worker", "", "", "Madagascar", "p", 1);
        add(c, "casent0000051", "pheidole", "b", null, "worker", "", "", "Madagascar", "d", 1);
        add(c, "casent0000061", "pheidole", "b", null, "worker", "major/soldier", "", "Madagascar", "h", 1);
        c.setPicked(new java.util.HashSet<>(Arrays.asList("casent0000061")));
        Map<String, Double> rate = new java.util.HashMap<>();
        rate.put("casent0000041", 0.9);
        rate.put("casent0000032", 0.5);
        c.setSuggested(rate);
        List<Map<String, Object>> columns = (List<Map<String, Object>>) new Gson().fromJson(c.toJson(), Map.class).get("columns");
        java.util.Set<Object> ala = new java.util.HashSet<>(), b = new java.util.HashSet<>();
        for (Map<String, Object> s : (List<Map<String, Object>>) columns.get(0).get("specimens")) if (Boolean.TRUE.equals(s.get("suggested"))) ala.add(s.get("code"));
        for (Map<String, Object> s : (List<Map<String, Object>>) columns.get(1).get("specimens")) if (Boolean.TRUE.equals(s.get("suggested"))) b.add(s.get("code"));
        assertEquals(new java.util.HashSet<>(Arrays.asList("casent0000032", "casent0000041")), ala);
        assertEquals(new java.util.HashSet<>(Arrays.asList("casent0000051")), b);
    }

    /** A pasted list of specimen codes (Michele Esposito 2026-12-18: about 270 CASENT codes of 217 species): one row a
        specimen, in the pasted order, whatever the species; codes matched without regard to case. */
    @SuppressWarnings("unchecked")
    public void testASpecimenListIsShownBySpecimenInThePastedOrder() {
        CompareImages c = new CompareImages(null);
        c.setSpecimenOrder(Arrays.asList("CASENT0000003", "casent0000001", "CASENT0000002", "CASENT0000009"));
        add(c, "casent0000001", "camponotus", "hova", null, "worker", "", "", "Madagascar", "h", 1);
        add(c, "casent0000002", "pheidole", "ala", null, "queen", "", "Holotype of Pheidole ala", "Comoros", "p", 1);
        add(c, "casent0000003", "mystrium", "rogeri", null, "male", "", "", "Madagascar", "d", 2);
        Map<String, Object> data = new Gson().fromJson(c.toJson(), Map.class);
        assertEquals(Boolean.TRUE, data.get("bySpecimen"));
        assertEquals(4.0, data.get("listed"));
        List<Map<String, Object>> rows = (List<Map<String, Object>>) data.get("rows");
        assertEquals(3, rows.size());
        assertEquals("casent0000003", rows.get(0).get("code"));
        assertEquals("casent0000001", rows.get(1).get("code"));
        assertEquals("casent0000002", rows.get(2).get("code"));
        assertEquals("Mystrium rogeri", rows.get(0).get("name"));
        assertEquals("holotype", rows.get(2).get("type"));
        assertEquals("queen", rows.get(2).get("caste"));
        assertTrue(((Map<String, Object>) rows.get(0).get("shots")).containsKey("d"));
        assertTrue(c.isBySpecimen());
        // a search by names keeps its columns and has no rows
        Map<String, Object> names = new Gson().fromJson(new CompareImages(Arrays.asList("Mystrium rogeri")).toJson(), Map.class);
        assertNull(names.get("bySpecimen"));
        assertNull(names.get("rows"));
    }

    /** The limits say what to do for the kind of search: a list of codes is split, a search by names is narrowed. */
    public void testTheLimitsSayWhatToDo() {
        String list = CompareImages.tooManySpecimens(412);
        assertTrue(list, list.contains(CompareImages.MAX_SPECIMENS + " specimens"));
        assertTrue(list, list.contains("412"));
        assertTrue(list, list.contains("Split the list"));
        String species = CompareImages.tooManySpecies(217);
        assertTrue(species, species.contains("10 species"));
        assertTrue(species, species.contains("217"));
        assertTrue(species, species.contains("specimen codes"));
    }

    /** Every pasted entry is accounted for (review of 18 Dec): in the pasted order, each code once, as imaged, found
        without a head, profile or dorsal image, or not matched by the search; with the counts of the input report. */
    @SuppressWarnings("unchecked")
    public void testEveryPastedCodeIsAccountedFor() {
        CompareImages c = new CompareImages(null);
        // the page gets each code once (AdvancedSearch pages over the distinct codes) and the list as pasted for the report
        c.setSpecimenOrder(CompareImages.distinctCodes(Arrays.asList("CASENT0001154", "CASENT0001069", "casent0001154", "NO-MATCH-EXAMPLE", "CASENT0000777")));
        c.setRawPasted(Arrays.asList("CASENT0001154", "CASENT0001069", "casent0001154", "NO-MATCH-EXAMPLE", "CASENT0000777"));
        c.setFoundCodes(new java.util.HashSet<>(Arrays.asList("casent0001154", "casent0001069", "casent0000777")));
        add(c, "casent0001069", "mystrium", "rogeri", null, "worker", "", "", "Madagascar", "h", 1);
        add(c, "casent0001069", "mystrium", "rogeri", null, "worker", "", "", "Madagascar", "h", 2);
        add(c, "casent0001154", "mystrium", "rogeri", null, "worker", "", "", "Madagascar", "p", 1);
        Map<String, Object> data = new Gson().fromJson(c.toJson(), Map.class);
        Map<String, Object> report = (Map<String, Object>) data.get("report");
        assertEquals(5.0, report.get("pasted"));
        assertEquals(1.0, report.get("repeated"));
        assertEquals(1.0, report.get("unmatched"));
        assertEquals(1.0, report.get("noImages"));
        assertEquals(2.0, report.get("imaged"));
        assertEquals(1.0, report.get("species"));
        List<Map<String, Object>> entries = (List<Map<String, Object>>) data.get("entries");
        assertEquals(4, entries.size());
        assertEquals("casent0001154", entries.get(0).get("code"));
        assertEquals("imaged", entries.get(0).get("status"));
        assertEquals("casent0001069", entries.get(1).get("code"));
        assertEquals("NO-MATCH-EXAMPLE", entries.get(2).get("code"));
        assertEquals("noMatch", entries.get(2).get("status"));
        assertEquals("noImages", entries.get(3).get("status"));
    }

    /** Brian Fisher 18 Dec: a pasted list of codes shows every image of each specimen, with the label at hand and a
        map of the specimen or its species: label shots are kept for a code list (not for species), and each row
        carries its taxon name for the species map. A specimen with only a label image is "labelOnly". */
    @SuppressWarnings("unchecked")
    public void testACodeListKeepsLabelsAndTaxonNames() {
        CompareImages c = new CompareImages(null);
        c.setSpecimenOrder(Arrays.asList("casent0001154", "casent0002000"));
        c.setFoundCodes(new java.util.HashSet<>(Arrays.asList("casent0001154", "casent0002000")));
        c.add("casent0001154", "mystrium", "rogeri", null, "worker", "", "", "Madagascar", "h", 1, "amblyoponinaemystrium rogeri");
        c.add("casent0001154", "mystrium", "rogeri", null, "worker", "", "", "Madagascar", "l", 1, "amblyoponinaemystrium rogeri");
        c.add("casent0002000", "mystrium", "mysticum", null, "worker", "", "", "Madagascar", "l", 1, "amblyoponinaemystrium mysticum");
        Map<String, Object> data = new Gson().fromJson(c.toJson(), Map.class);
        List<Map<String, Object>> rows = (List<Map<String, Object>>) data.get("rows");
        assertEquals(2, rows.size());
        assertTrue(((Map<String, Object>) rows.get(0).get("shots")).containsKey("l"));
        assertEquals("amblyoponinaemystrium rogeri", rows.get(0).get("taxonName"));
        List<Map<String, Object>> entries = (List<Map<String, Object>>) data.get("entries");
        assertEquals("imaged", entries.get(0).get("status"));
        assertEquals("labelOnly", entries.get(1).get("status"));
        Map<String, Object> report = (Map<String, Object>) data.get("report");
        assertEquals(1.0, report.get("imaged"));
        assertEquals(1.0, report.get("labelOnly"));
        // a search by names keeps only head, profile and dorsal
        CompareImages names = new CompareImages(Arrays.asList("Mystrium rogeri"));
        names.add("casent0001154", "mystrium", "rogeri", null, "worker", "", "", "Madagascar", "l", 1, "amblyoponinaemystrium rogeri");
        assertEquals(0, names.imageCount());
    }

    /** Michele Esposito 18 Dec: after an imaging upload she checks each pasted specimen's images, file and photographer;
        a code list carries the photographer and upload date of every shot. */
    @SuppressWarnings("unchecked")
    public void testACodeListCarriesPhotographerAndUploadDate() {
        CompareImages c = new CompareImages(null);
        c.setSpecimenOrder(Arrays.asList("casent0001154"));
        c.add("casent0001154", "mystrium", "rogeri", null, "worker", "", "", "Madagascar", "h", 1, "amblyoponinaemystrium rogeri");
        c.credit("casent0001154", "h", 1, "Michele Esposito", "2026-12-10 16:26:32");   // the date only is shown
        c.credit("casent0001154", "p", 1, "Ryan Perry", "2026-12-11");   // a shot not read: no credit kept
        Map<String, Object> data = new Gson().fromJson(c.toJson(), Map.class);
        Map<String, Object> row = ((List<Map<String, Object>>) data.get("rows")).get(0);
        Map<String, Object> credits = (Map<String, Object>) row.get("credits");
        assertEquals("Michele Esposito \u00b7 2026-12-10", credits.get("h_1"));
        assertNull(credits.get("p_1"));
    }

    /** Brian Fisher 18 Dec: View images replaces the old comparison of selected specimens, so it shows at least what that
        showed: every shot of each specimen, ventral and second shots included. */
    @SuppressWarnings("unchecked")
    public void testACodeListKeepsEveryShot() {
        CompareImages c = new CompareImages(null);
        c.setSpecimenOrder(Arrays.asList("casent0001069"));
        c.add("casent0001069", "mystrium", "rogeri", null, "worker", "", "", "Madagascar", "h", 1, "t");
        c.add("casent0001069", "mystrium", "rogeri", null, "worker", "", "", "Madagascar", "h", 2, "t");
        c.add("casent0001069", "mystrium", "rogeri", null, "worker", "", "", "Madagascar", "v", 1, "t");
        Map<String, Object> row = ((List<Map<String, Object>>) new Gson().fromJson(c.toJson(), Map.class).get("rows")).get(0);
        Map<String, Object> shots = (Map<String, Object>) row.get("shots");
        assertEquals(2, ((List<Object>) shots.get("h")).size());
        assertTrue(shots.containsKey("v"));
        // a species comparison still keeps only head, profile and dorsal
        CompareImages names = new CompareImages(Arrays.asList("Mystrium rogeri"));
        names.add("casent0001069", "mystrium", "rogeri", null, "worker", "", "", "Madagascar", "v", 1, "t");
        assertEquals(0, names.imageCount());
    }

    /** View images in pages of MAX_SPECIMENS (Brian Fisher 18 Dec: a limit gives a way forward, never a refusal):
        the codes of one page, distinct, in order; page numbers kept in range. */
    public void testViewImagesPages() {
        List<String> codes = new java.util.ArrayList<>();
        for (int i = 0; i < 650; i++) codes.add("CASENT" + i);
        codes.add("casent0");   // a repeat (any case) counts once
        assertEquals(650, CompareImages.distinctCodes(codes).size());
        assertEquals(3, CompareImages.pages(650));
        assertEquals(1, CompareImages.pages(0));
        assertEquals("CASENT300", CompareImages.page(CompareImages.distinctCodes(codes), 2).get(0));
        assertEquals(50, CompareImages.page(CompareImages.distinctCodes(codes), 3).size());
        assertEquals(CompareImages.MAX_SPECIMENS, CompareImages.page(CompareImages.distinctCodes(codes), 99).size() == 50 ? CompareImages.MAX_SPECIMENS : -1);
        assertEquals(3, CompareImages.clampPage(99, 650));
        assertEquals(1, CompareImages.clampPage(-4, 650));
    }

    /** Review of #489: codes past the image-row limit are "notShown", not "without images"; a code list sends its rows
        only (no species columns twice). */
    @SuppressWarnings("unchecked")
    public void testCodesPastTheImageLimitAreNotShownAndColumnsAreNotSentTwice() {
        CompareImages c = new CompareImages(null);
        c.setSpecimenOrder(Arrays.asList("casent0000001", "casent0000002", "casent0000003"));
        c.setFoundCodes(new java.util.HashSet<>(Arrays.asList("casent0000001", "casent0000002", "casent0000003")));
        c.add("casent0000001", "mystrium", "rogeri", null, "worker", "", "", "Madagascar", "h", 1, "t");
        c.setReadUpTo("casent0000002");   // the rows were cut at this code: it and the codes not read are "not shown"
        Map<String, Object> data = new Gson().fromJson(c.toJson(), Map.class);
        List<Map<String, Object>> entries = (List<Map<String, Object>>) data.get("entries");
        assertEquals("imaged", entries.get(0).get("status"));
        assertEquals("notShown", entries.get(1).get("status"));
        assertEquals("notShown", entries.get(2).get("status"));
        assertTrue(((List<Object>) data.get("columns")).isEmpty());
    }

    /** Over MAX_SPECIES the page is a chooser: the species with their imaged specimens, most first (reviews of 18 Dec). */
    @SuppressWarnings("unchecked")
    public void testAChooserListsTheSpeciesToChooseFrom() {
        CompareImages c = new CompareImages(null);
        c.setChooser(Arrays.asList(new String[] {"camponotus", "hova", "", "40"}, new String[] {"camponotus", "quadrimaculatus", "", "55"},
                                   new String[] {"camponotus", "robustus", "minor", "3"}));
        Map<String, Object> data = new Gson().fromJson(c.toJson(), Map.class);
        List<Map<String, Object>> ch = (List<Map<String, Object>>) data.get("chooser");
        assertEquals(3, ch.size());
        assertEquals("Camponotus quadrimaculatus", ch.get(0).get("name"));
        assertEquals(55.0, ch.get(0).get("specimens"));
        assertEquals("Camponotus robustus minor", ch.get(2).get("name"));
        assertEquals(10.0, data.get("chooserMax"));
        assertTrue(c.isChooser());
    }

    /** Review of #489: a specimen with images but no species name is a row under its genus, not "No images". */
    @SuppressWarnings("unchecked")
    public void testASpecimenWithoutASpeciesNameKeepsItsRow() {
        CompareImages c = new CompareImages(null);
        c.setSpecimenOrder(Arrays.asList("casent0000005"));
        c.setFoundCodes(new java.util.HashSet<>(Arrays.asList("casent0000005")));
        c.add("casent0000005", "pheidole", null, null, "worker", "", "", "Madagascar", "h", 1, "t");
        Map<String, Object> data = new Gson().fromJson(c.toJson(), Map.class);
        List<Map<String, Object>> rows = (List<Map<String, Object>>) data.get("rows");
        assertEquals(1, rows.size());
        assertEquals("Pheidole (indet)", rows.get(0).get("name"));
        assertEquals("imaged", ((List<Map<String, Object>>) data.get("entries")).get(0).get("status"));
    }

    /** Review of #489: "not shown" follows the codes actually read, not a string order (MySQL's collation differs). */
    @SuppressWarnings("unchecked")
    public void testNotShownFollowsTheCodesRead() {
        CompareImages c = new CompareImages(null);
        c.setSpecimenOrder(Arrays.asList("casent-b", "casent_a", "casent.c"));
        c.setFoundCodes(new java.util.HashSet<>(Arrays.asList("casent-b", "casent_a", "casent.c")));
        c.add("casent_a", "mystrium", "rogeri", null, "worker", "", "", "Madagascar", "h", 1, "t");
        c.add("casent-b", "mystrium", "rogeri", null, "worker", "", "", "Madagascar", "h", 1, "t");
        c.setReadUpTo("casent.c");   // read in MySQL's order: _a, -b, then cut at .c
        List<Map<String, Object>> e = (List<Map<String, Object>>) new Gson().fromJson(c.toJson(), Map.class).get("entries");
        assertEquals("imaged", e.get(0).get("status"));   // casent-b was read in full
        assertEquals("imaged", e.get(1).get("status"));
        assertEquals("notShown", e.get(2).get("status"));
    }

    // Place and taxon pages link View images and Compare species as an Advanced Search within the page's place
    // (Brian Fisher, 2026-12-18): only the fields Advanced Search has; a museum's name is none (no link from it).
    public void testAPagesPlaceBecomesSearchFields() {
        assertEquals("", CompareImages.placeSearch(null));
        assertEquals("&country=Madagascar", CompareImages.placeSearch("subregion=Eastern Africa&country=Madagascar"));
        assertEquals("&country=United+States&adm1=New+York", CompareImages.placeSearch("country=United States&adm1=New York"));
        assertEquals("&bioregion=Malagasy", CompareImages.placeSearch("bioregion=Malagasy"));
        assertEquals("&project=fijiants", CompareImages.placeSearch("project=fijiants"));
        assertEquals("&country=C%C3%B4te+d%27Ivoire", CompareImages.placeSearch("country=C\u00f4te d'Ivoire"));
        // a region and a subregion are search fields since 2026-12-21 (their countries: AdvancedSearch.regionCondition)
        assertEquals("&region=Africa", CompareImages.placeSearch("region=Africa"));
        assertEquals("&subregion=Eastern+Africa", CompareImages.placeSearch("subregion=Eastern Africa"));
        assertNull(CompareImages.placeSearch("museum=California Academy of Sciences"));
    }

    // View images, the fourth column (Brian Fisher 19 Dec): the label, a map of the specimen or a map of its species,
    // switched in the column's head. Each row carries its specimen's point; the page its species' points (rounded to
    // 0.01 degree, each place once).
    @SuppressWarnings("unchecked")
    public void testRowsCarryTheSpecimenAndSpeciesPoints() {
        CompareImages c = new CompareImages(null);
        c.setSpecimenOrder(Arrays.asList("casent0000007", "casent0000008"));
        c.setFoundCodes(new java.util.HashSet<>(Arrays.asList("casent0000007", "casent0000008")));
        c.add("casent0000007", "mystrium", "rogeri", null, "worker", "", "", "Madagascar", "h", 1, "myrmicinaemystrium rogeri");
        c.add("casent0000008", "mystrium", "rogeri", null, "worker", "", "", "Madagascar", "h", 1, "myrmicinaemystrium rogeri");
        c.setPoint("casent0000007", -18.9, 47.5);
        c.addSpeciesPoint("myrmicinaemystrium rogeri", -18.9, 47.5);
        c.addSpeciesPoint("myrmicinaemystrium rogeri", -18.9, 47.5);   // the same place once
        c.addSpeciesPoint("myrmicinaemystrium rogeri", -12.31, 49.29);
        Map<String, Object> data = new Gson().fromJson(c.toJson(), Map.class);
        List<Map<String, Object>> rows = (List<Map<String, Object>>) data.get("rows");
        assertEquals(Arrays.asList(-18.9, 47.5), rows.get(0).get("point"));
        assertNull(rows.get(1).get("point"));   // not georeferenced
        Map<String, Object> sp = (Map<String, Object>) data.get("speciesPoints");
        assertEquals(2, ((List<Object>) sp.get("myrmicinaemystrium rogeri")).size());
    }

    // Compare images of a search with a place (Brian Fisher, 2026-12-22, from the page of Mayotte): the species are
    // those the search finds; their images come from all of AntWeb unless the address says imagesFrom=search.
    public void testImagesComeFromAllOfAntWebWhenTheSearchHasAPlace() {
        assertTrue(CompareImages.imagesFromAll(null, true));
        assertTrue(CompareImages.imagesFromAll("", true));
        assertTrue(CompareImages.imagesFromAll("all", true));
        assertFalse(CompareImages.imagesFromAll("search", true));
        assertFalse(CompareImages.imagesFromAll(" Search ", true));
        // a search without a place is not widened, whatever the address says: its specimens are the species' specimens
        assertFalse(CompareImages.imagesFromAll(null, false));
        assertFalse(CompareImages.imagesFromAll("all", false));
    }

    public void testASearchHasAPlaceWhenAPlaceFieldIsFilled() {
        org.calacademy.antweb.search.AdvancedSearch s = new org.calacademy.antweb.search.AdvancedSearch();
        assertFalse(s.hasPlaceCriteria());
        s.setGenus("anochetus");
        assertFalse(s.hasPlaceCriteria());
        s.setCountry("Mayotte");
        assertTrue(s.hasPlaceCriteria());
        for (String field : new String[] {"adm1", "adm2", "bioregion", "places", "region", "subregion"}) {
            s = new org.calacademy.antweb.search.AdvancedSearch();
            if ("adm1".equals(field)) s.setAdm1("Toliara");
            if ("adm2".equals(field)) s.setAdm2("Marin");
            if ("bioregion".equals(field)) s.setBioregion("Malagasy");
            if ("places".equals(field)) s.setPlaces("Comoros\nMayotte");
            if ("region".equals(field)) s.setRegion("Africa");
            if ("subregion".equals(field)) s.setSubregion("Eastern Africa");
            assertTrue(field, s.hasPlaceCriteria());
        }
        s = new org.calacademy.antweb.search.AdvancedSearch();
        s.setCountry("  ");
        assertFalse(s.hasPlaceCriteria());
    }

    /** The species of a search with the imaged specimens each has in all of AntWeb: {genus, species, subspecies, count, taxon name}. */
    private static List<String[]> speciesRows() {
        return Arrays.asList(
            new String[] {"anochetus", "grandidieri", null, "12", "ponerinaeanochetus grandidieri"},
            new String[] {"anochetus", "madagascarensis", null, "7", "ponerinaeanochetus madagascarensis"},
            new String[] {"anochetus", "pattersoni", null, "0", "ponerinaeanochetus pattersoni"},   // no image anywhere
            new String[] {"pheidole", "megacephala", null, "40", "myrmicinaepheidole megacephala"},
            new String[] {"pheidole", "megacephala", "scabrior", "3", "myrmicinaepheidole megacephala scabrior"},
            new String[] {"pheidole", "(indet)", null, "900", "myrmicinaepheidole (indet)"});
    }

    public void testSpeciesAreCountedByTheirImagesAnywhere() {
        // a species and its subspecies count once; a species without an image anywhere does not count; nor does
        // "(indet)", which is not a species (23 Dec 2026, the audit rows: it counted toward the 10)
        assertEquals(3, CompareImages.imagedSpecies(speciesRows()));
        assertEquals(0, CompareImages.imagedSpecies(null));
    }

    public void testOnlyNamedSpeciesAreWidened() {
        // "(indet)" is every unidentified specimen of the genus in AntWeb: its images stay those of the search
        assertEquals(Arrays.asList("ponerinaeanochetus grandidieri", "ponerinaeanochetus madagascarensis",
            "myrmicinaepheidole megacephala", "myrmicinaepheidole megacephala scabrior"), CompareImages.widenNames(speciesRows()));
        assertEquals("'a b', 'o''neil x'", CompareImages.quotedNames(Arrays.asList("a b", "o'neil x")));
        assertEquals("''", CompareImages.quotedNames(java.util.Collections.emptyList()));
    }

    @SuppressWarnings("unchecked")
    public void testSpecimensOfTheSearchAreMarkedAmongThoseOfAllAntWeb() {
        CompareImages c = new CompareImages(null);
        // the search (Mayotte) found one imaged specimen; the widened read adds two from elsewhere
        c.add("casent0000001", "anochetus", "grandidieri", null, "worker", "", "", "Mayotte", "h", 1);
        java.util.Set<String> ofSearch = new java.util.HashSet<>(c.codes());
        c.add("casent0000001", "anochetus", "grandidieri", null, "worker", "", "", "Mayotte", "h", 1);   // read again: counted once
        c.add("casent0000002", "anochetus", "grandidieri", null, "worker", "", "", "Madagascar", "h", 1);
        c.add("casent0000003", "anochetus", "grandidieri", null, "queen", "", "holotype", "Madagascar", "h", 1);
        c.setInSearch(ofSearch);
        c.setImagesFrom("all");
        assertEquals(3, c.imageCount());
        Map<String, Object> data = new Gson().fromJson(c.toJson(), Map.class);
        assertEquals("all", data.get("imagesFrom"));
        List<Map<String, Object>> specimens = (List<Map<String, Object>>) ((List<Map<String, Object>>) data.get("columns")).get(0).get("specimens");
        assertEquals(3, specimens.size());
        for (Map<String, Object> s : specimens)
            assertEquals(s.get("code") + "", "casent0000001".equals(s.get("code")), s.get("inSearch"));
    }

    @SuppressWarnings("unchecked")
    public void testASearchWithoutAPlaceSaysNothingAboutWhereImagesComeFrom() {
        CompareImages c = new CompareImages(null);
        c.add("casent0000001", "anochetus", "grandidieri", null, "worker", "", "", "Mayotte", "h", 1);
        Map<String, Object> data = new Gson().fromJson(c.toJson(), Map.class);
        assertFalse(data.containsKey("imagesFrom"));
        Map<String, Object> s = ((List<Map<String, Object>>) ((List<Map<String, Object>>) data.get("columns")).get(0).get("specimens")).get(0);
        assertFalse(s.containsKey("inSearch"));
    }

    /** A reviewer on staging, 23 Dec 2026 (Mystrium in Madagascar): the chooser said "14 species with images" and
     *  View images of all specimens, opened from it, "13 species with images". The chooser counted taxon names, the
     *  view distinct genus and species (a species and its subspecies once). Both count the same thing with the same
     *  code: the taxon names of the search, named to genus and species, with an image (speciesWithImages). */
    @SuppressWarnings("unchecked")
    public void testChooserAndViewImagesCountTheSameSpeciesWithImages() {
        List<String[]> rows = new java.util.ArrayList<>(speciesRows());   // megacephala and megacephala scabrior: two names
        rows.add(new String[] {"Pheidole", "megacephala", "scabrior", "2", "myrmicinaepheidole megacephala scabrior"});   // a name twice: once
        rows.add(new String[] {"pheidole", "", null, "4", "myrmicinaepheidole"});   // not named to species: not a species
        // "Pheidole (indet)" with 900 imaged specimens: a name not identified to species is never a species
        assertEquals(4, CompareImages.speciesWithImages(rows).size());
        rows.add(new String[] {"pheidole", "mg01", null, "3", "myrmicinaepheidole mg01", "indetermined"});   // by its status too
        rows.add(new String[] {"pheidole", "mg02", null, "3", "myrmicinaepheidole mg02", "morphotaxon"});     // a morphospecies counts
        assertEquals(5, CompareImages.speciesWithImages(rows).size());
        assertEquals(0, CompareImages.speciesWithImages(null).size());
        CompareImages chooser = new CompareImages(null);
        chooser.setSearchSpecimens(4565);
        chooser.setChooser(rows);
        Map<String, Object> data = new Gson().fromJson(chooser.toJson(), Map.class);
        assertEquals("4,565 specimens \u00b7 5 taxa with images", data.get("countLine"));
        assertEquals("the chooser lists what it counts", 5, ((List<Object>) data.get("chooser")).size());
        CompareImages view = new CompareImages(null);
        view.setSpecimenOrder(new java.util.ArrayList<>());
        view.setSearchSpecimens(4565);
        view.setSpeciesWithImages(rows);
        view.setPaging(1, 1, 968, false);
        data = new Gson().fromJson(view.toJson(), Map.class);
        assertTrue(String.valueOf(data.get("countLine")), String.valueOf(data.get("countLine")).startsWith("5 taxa with images \u00b7 968 specimens with images"));
    }

    @SuppressWarnings("unchecked")
    public void testTheChooserOfAllAntWebListsSpeciesWithImagesAnywhere() {
        CompareImages c = new CompareImages(null);
        c.setImagesFrom("all");
        c.setChooser(speciesRows());
        Map<String, Object> data = new Gson().fromJson(c.toJson(), Map.class);
        List<Map<String, Object>> chooser = (List<Map<String, Object>>) data.get("chooser");
        java.util.Set<String> names = new java.util.HashSet<>();
        for (Map<String, Object> m : chooser) names.add((String) m.get("name"));
        assertFalse("a species without an image is not offered", names.contains("Anochetus pattersoni"));
        assertTrue(names.contains("Anochetus grandidieri"));
        assertEquals("all", data.get("imagesFrom"));
    }

    // View images, One per species (Brian Fisher, 2026-12-22: "what if I just want one of each species?"): one
    // specimen stands for each species, chosen as Compare images' One per species shows it on its opening caste: the
    // specimen a curator picked, else the one AntWeb suggests; a minor worker before a major, then queen, male, other.
    private static CompareImages.Candidate cand(String taxon, String code, String caste, String subcaste, String type,
                                                boolean fullSet, boolean picked, double rate) {
        return new CompareImages.Candidate(taxon, code, caste, subcaste, type, fullSet, picked, rate);
    }

    public void testOnePerSpeciesIsOnInTheAddressOnly() {
        assertTrue(CompareImages.isOne("1"));
        assertFalse(CompareImages.isOne(null));
        assertFalse(CompareImages.isOne(""));
        assertFalse(CompareImages.isOne("0"));
    }

    // One per species is the default of View images (Brian Fisher, 2026-12-22: "which I think is what most people
    // want to see first, and then give the option for all specimens"): no parameter is one per species when the
    // search has more than one species with images; one=0 is all specimens; one=1 (old links) one per species.
    public void testViewImagesOpensWithOnePerSpecies() {
        assertTrue("several species", CompareImages.showsOne(null, false, 26));
        assertTrue(CompareImages.showsOne("", false, 2));
        assertFalse("one species: all its imaged specimens", CompareImages.showsOne(null, false, 1));
        assertFalse("no species named to species: the specimens", CompareImages.showsOne(null, false, 0));
        assertFalse("a pasted list of codes is shown as pasted", CompareImages.showsOne(null, true, 26));
        assertFalse(CompareImages.showsOne("1", true, 26));
        assertFalse("one=0: all specimens", CompareImages.showsOne("0", false, 26));
        assertTrue("one=1: one per species", CompareImages.showsOne("1", false, 26));
        assertTrue("one=1 is kept for one species too (the address asks)", CompareImages.showsOne("1", false, 1));
        assertTrue(CompareImages.showsOne(" 1 ", false, 26));
        assertTrue("another value is the default", CompareImages.showsOne("yes", false, 26));
        assertTrue(CompareImages.isAll("0"));
        assertTrue(CompareImages.isAll(" 0 "));
        assertFalse(CompareImages.isAll(null));
        assertFalse(CompareImages.isAll("1"));
    }

    /** The switch "Show: One per species | All specimens" is offered where one per species makes sense. */
    public void testTheShowSwitchIsOfferedWhereItMakesSense() {
        assertTrue(CompareImages.oneOffered(null, false, 26));
        assertFalse("one species, opened with all its specimens: no switch", CompareImages.oneOffered(null, false, 1));
        assertFalse("never for a pasted list of codes", CompareImages.oneOffered(null, true, 26));
        assertFalse(CompareImages.oneOffered("0", true, 26));
        assertTrue("after All specimens the way back is there", CompareImages.oneOffered("0", false, 0));
        assertTrue("after one=1 the way to all specimens is there", CompareImages.oneOffered("1", false, 1));
    }

    public void testThePageSaysWhetherTheSwitchIsOffered() {
        CompareImages c = new CompareImages(null);
        c.setSpecimenOrder(new java.util.ArrayList<>());
        c.setOnePerSpecies(true);
        c.setOneOffered(true);
        Map<String, Object> data = new com.google.gson.Gson().fromJson(c.toJson(null, null), Map.class);
        assertEquals(Boolean.TRUE, data.get("onePerSpecies"));
        assertEquals(Boolean.TRUE, data.get("oneOffered"));
        CompareImages all = new CompareImages(null);
        all.setSpecimenOrder(new java.util.ArrayList<>());
        data = new com.google.gson.Gson().fromJson(all.toJson(null, null), Map.class);
        assertNull(data.get("onePerSpecies"));
        assertNull(data.get("oneOffered"));
    }

    public void testThePickedSpecimenStandsForItsSpecies() {
        Map<String, String> one = CompareImages.onePerSpecies(Arrays.asList(
            cand("ponerinaeanochetus grandidieri", "casent0000001", "worker", "", "", true, false, 0.9),
            cand("ponerinaeanochetus grandidieri", "casent0000002", "worker", "", "holotype", false, true, 0.0),
            cand("ponerinaeanochetus grandidieri", "casent0000003", "worker", "", "", true, false, 0.5)));
        assertEquals("a curator's pick wins over a fuller set", "casent0000002", one.get("ponerinaeanochetus grandidieri"));
        assertEquals(1, one.size());
    }

    public void testWithoutAPickTheSuggestedSpecimen() {
        // a full head, profile and dorsal set first, a non-type before a type, then the photographer's rate, then the code
        Map<String, String> one = CompareImages.onePerSpecies(Arrays.asList(
            cand("t a", "c1", "worker", "", "", false, false, 0.9),
            cand("t a", "c2", "worker", "", "paratype", true, false, 0.9),
            cand("t a", "c3", "worker", "", "", true, false, 0.2),
            cand("t a", "c4", "worker", "", "", true, false, 0.7),
            cand("t a", "c5", "worker", "", "", true, false, 0.7)));
        assertEquals("c4", one.get("t a"));
    }

    public void testAMinorWorkerStandsForADimorphicSpecies() {
        Map<String, String> one = CompareImages.onePerSpecies(Arrays.asList(
            cand("myrmicinaepheidole megacephala", "major1", "worker", "major", "", true, true, 0.9),   // the pick is a major
            cand("myrmicinaepheidole megacephala", "queen1", "queen", "", "", true, true, 0.9),
            cand("myrmicinaepheidole megacephala", "minor1", "worker", "minor", "", true, false, 0.1)));
        assertEquals("the minor worker, as Compare images opens on Worker", "minor1", one.get("myrmicinaepheidole megacephala"));
    }

    public void testWithoutAWorkerTheNextCaste() {
        assertEquals("major1", CompareImages.onePerSpecies(Arrays.asList(
            cand("t a", "male1", "male", "", "", true, true, 0.9),
            cand("t a", "queen1", "queen", "", "", true, true, 0.9),
            cand("t a", "major1", "worker", "soldier", "", false, false, 0.0))).get("t a"));
        assertEquals("queen1", CompareImages.onePerSpecies(Arrays.asList(
            cand("t a", "male1", "male", "", "", true, false, 0.9),
            cand("t a", "larva1", "larva", "", "", true, false, 0.9),
            cand("t a", "queen1", "queen", "", "", true, false, 0.1))).get("t a"));
        assertEquals("a specimen without a caste when there is nothing else", "x2", CompareImages.onePerSpecies(Arrays.asList(
            cand("t a", "x1", null, null, "", false, false, 0.0),
            cand("t a", "x2", "", "", "", true, false, 0.0))).get("t a"));
    }

    public void testOneSpecimenForEachNameWhateverTheOrderRead() {
        Map<String, String> one = CompareImages.onePerSpecies(Arrays.asList(
            cand("t b", "b1", "worker", "", "", true, false, 0.0),
            cand("T A", "a2", "worker", "", "", true, false, 0.0),
            cand("t b", "b0", "worker", "", "", true, false, 0.0),
            cand("t a", "a1", "worker", "", "", true, false, 0.0)));
        assertEquals(2, one.size());
        assertEquals("names are matched without regard to case", "a1", one.get("t a"));
        assertEquals("b0", one.get("t b"));
        assertTrue(CompareImages.onePerSpecies(null).isEmpty());
    }

    @SuppressWarnings("unchecked")
    public void testThePageOfOnePerSpeciesSaysSoAndMarksItsRows() {
        CompareImages c = new CompareImages(null);
        c.setSpecimenOrder(Arrays.asList("casent0000001", "casent0000002"));
        c.setFoundCodes(new java.util.HashSet<>(Arrays.asList("casent0000001", "casent0000002")));
        c.setPaging(1, 1, 2, false);   // 2 species
        c.setOnePerSpecies(true);
        c.setImagesFrom("all");
        c.add("casent0000001", "anochetus", "grandidieri", null, "worker", "", "", "Madagascar", "h", 1, "ponerinaeanochetus grandidieri");
        c.add("casent0000002", "anochetus", "madagascarensis", null, "worker", "", "", "Mayotte", "h", 1, "ponerinaeanochetus madagascarensis");
        c.setInSearch(java.util.Collections.singleton("casent0000002"));
        c.setPicked(java.util.Collections.singleton("casent0000001"));
        c.setSuggested(null);
        Map<String, Object> data = new Gson().fromJson(c.toJson(), Map.class);
        assertEquals(Boolean.TRUE, data.get("onePerSpecies"));
        assertEquals("all", data.get("imagesFrom"));
        assertEquals(2.0, data.get("total"));
        List<Map<String, Object>> rows = (List<Map<String, Object>>) data.get("rows");
        assertEquals(Boolean.TRUE, rows.get(0).get("picked"));
        assertEquals(Boolean.FALSE, rows.get(0).get("inSearch"));
        assertEquals(Boolean.TRUE, rows.get(1).get("suggested"));
        assertEquals(Boolean.TRUE, rows.get(1).get("inSearch"));
        // every specimen of a search (not one per species): the page is not marked so
        CompareImages all = new CompareImages(null);
        all.setSpecimenOrder(Arrays.asList("casent0000001"));
        assertFalse(new Gson().fromJson(all.toJson(), Map.class).containsKey("onePerSpecies"));
    }

    // ---- a pasted list of codes: Show, One per species | All specimens (Brian Fisher, 23 Dec 2026) ----

    private static CompareImages sixCodesOfFiveSpecies() {
        CompareImages c = new CompareImages(null);
        List<String> codes = Arrays.asList("CASENT0000011", "CASENT0000012", "CASENT0000013", "CASENT0000014", "CASENT0000015", "CASENT0000016");
        c.setSpecimenOrder(codes);
        c.setRawPasted(codes);
        c.setPaging(1, 1, 6, true);
        c.setFoundCodes(new java.util.HashSet<>(Arrays.asList("casent0000011", "casent0000012", "casent0000013", "casent0000014", "casent0000015", "casent0000016")));
        add(c, "casent0000011", "mystrium", "rogeri", null, "worker", "", "", "Madagascar", "h", 1);
        add(c, "casent0000012", "camponotus", "hova", null, "worker", "", "", "Madagascar", "h", 1);
        add(c, "casent0000013", "pheidole", "ala", null, "worker", "", "", "Madagascar", "h", 1);
        add(c, "casent0000014", "tetramorium", "bicarinatum", null, "worker", "", "", "Madagascar", "h", 1);
        add(c, "casent0000015", "mystrium", "rogeri", null, "worker", "", "", "Madagascar", "h", 1);
        add(c, "casent0000015", "mystrium", "rogeri", null, "worker", "", "", "Madagascar", "p", 1);
        add(c, "casent0000015", "mystrium", "rogeri", null, "worker", "", "", "Madagascar", "d", 1);
        add(c, "casent0000016", "strumigenys", "exiguaevitae", null, "worker", "", "", "Madagascar", "h", 1);
        c.setPicked(new java.util.HashSet<>());
        c.setSuggested(null);
        return c;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, String> stands(Map<String, Object> data) {
        Map<String, String> out = new java.util.LinkedHashMap<>();
        for (Map<String, Object> r : (List<Map<String, Object>>) data.get("rows")) out.put((String) r.get("code"), (String) r.get("stand"));
        return out;
    }

    /** Six codes of five species: the switch is offered, the page opens with all specimens in the pasted order, and
        each row names the specimen of the list that stands for its species (here the one with a full set of views). */
    @SuppressWarnings("unchecked")
    public void testACodeListWithMoreSpecimensThanSpeciesOffersOnePerSpecies() {
        Map<String, Object> data = new Gson().fromJson(sixCodesOfFiveSpecies().toJson(), Map.class);
        assertEquals(Boolean.TRUE, data.get("oneOffered"));
        assertNull("all specimens is the default", data.get("onePerSpecies"));
        assertEquals(6, ((List<Object>) data.get("rows")).size());
        assertEquals("casent0000011", ((List<Map<String, Object>>) data.get("rows")).get(0).get("code"));
        Map<String, String> stands = stands(data);
        assertEquals("casent0000015", stands.get("casent0000011"));
        assertEquals("casent0000015", stands.get("casent0000015"));
        assertEquals("casent0000012", stands.get("casent0000012"));
        assertEquals("5 taxa with images \u00b7 One specimen per taxon", data.get("oneLine"));
    }

    /** The address says one=1: the page's data says so; the rows and the report of the codes are the same. */
    @SuppressWarnings("unchecked")
    public void testACodeListShowsOnePerSpeciesWhenAsked() {
        CompareImages c = sixCodesOfFiveSpecies();
        c.setListOne(true);
        Map<String, Object> data = new Gson().fromJson(c.toJson(), Map.class);
        assertEquals(Boolean.TRUE, data.get("onePerSpecies"));
        assertEquals(Boolean.TRUE, data.get("oneOffered"));
        assertEquals(6, ((List<Object>) data.get("rows")).size());
        assertEquals(6, ((List<Object>) data.get("entries")).size());
        assertEquals(6.0, ((Map<String, Object>) data.get("report")).get("pasted"));
    }

    /** Every specimen of another species: no switch, also when the address asks for one per species. */
    public void testACodeListOfDifferentSpeciesHasNoSwitch() {
        CompareImages c = new CompareImages(null);
        c.setSpecimenOrder(Arrays.asList("casent0000001", "casent0000002"));
        c.setPaging(1, 1, 2, true);
        add(c, "casent0000001", "camponotus", "hova", null, "worker", "", "", "Madagascar", "h", 1);
        add(c, "casent0000002", "pheidole", "ala", null, "queen", "", "", "Comoros", "p", 1);
        c.setListOne(true);
        Map<?, ?> data = new Gson().fromJson(c.toJson(), Map.class);
        assertNull(data.get("oneOffered"));
        assertNull(data.get("onePerSpecies"));
        assertNull(data.get("oneLine"));
    }

    /** The specimen that stands for a species is chosen among the specimens of the list by the rule of View images:
        the first caste the species has (a minor worker before a queen), there the curator's pick, else a full set of
        views, a non-type before a type, the photographer's pick rate, the code. */
    public void testTheStandingSpecimenIsChosenAmongTheSpecimensOfTheList() {
        CompareImages c = new CompareImages(null);
        c.setSpecimenOrder(Arrays.asList("casent0000021", "casent0000022", "casent0000023", "casent0000031", "casent0000032", "casent0000041", "casent0000042"));
        c.setPaging(1, 1, 7, true);
        // Mystrium rogeri: a picked queen, a worker, a picked worker: the picked worker
        add(c, "casent0000021", "mystrium", "rogeri", null, "queen", "", "", "Madagascar", "h", 1);
        add(c, "casent0000022", "mystrium", "rogeri", null, "worker", "", "", "Madagascar", "h", 1);
        add(c, "casent0000023", "mystrium", "rogeri", null, "worker", "", "", "Madagascar", "h", 1);
        // Camponotus hova: a type and a non-type, same views: the non-type
        add(c, "casent0000031", "camponotus", "hova", null, "worker", "", "Holotype of Camponotus hova", "Madagascar", "h", 1);
        add(c, "casent0000032", "camponotus", "hova", null, "worker", "", "", "Madagascar", "h", 1);
        // Pheidole ala: the same but for the photographer's pick rate
        add(c, "casent0000041", "pheidole", "ala", null, "worker", "", "", "Madagascar", "h", 1);
        add(c, "casent0000042", "pheidole", "ala", null, "worker", "", "", "Madagascar", "h", 1);
        c.setPicked(new java.util.HashSet<>(Arrays.asList("casent0000021", "casent0000023")));
        Map<String, Double> rate = new java.util.HashMap<>();
        rate.put("casent0000042", 0.5);
        c.setSuggested(rate);
        Map<String, String> stands = stands(new Gson().fromJson(c.toJson(), Map.class));
        assertEquals("casent0000023", stands.get("casent0000021"));
        assertEquals("casent0000023", stands.get("casent0000022"));
        assertEquals("casent0000032", stands.get("casent0000031"));
        assertEquals("casent0000042", stands.get("casent0000041"));
    }

    /** A reviewer on staging, 23 Dec 2026: with Show = One per species every row of a pasted list carried a green
        "suggested" badge. The specimen of a row is the one of the visitor's own list that stands for its species;
        AntWeb suggests nothing there: no row says "suggested". "picked" stays on the specimen that stands for its
        species when it is a curator's pick (the choice among the list's specimens followed the pick), and on no
        other row. A search that is not a pasted list keeps its marks. */
    @SuppressWarnings("unchecked")
    public void testAPastedListWithOnePerSpeciesHasNoSuggestedBadge() {
        CompareImages c = new CompareImages(null);
        c.setSpecimenOrder(Arrays.asList("casent0000021", "casent0000022", "casent0000023", "casent0000031", "casent0000032", "casent0000061"));
        c.setPaging(1, 1, 6, true);
        // Mystrium rogeri: a picked queen, a worker, a picked worker: the picked worker stands for it
        add(c, "casent0000021", "mystrium", "rogeri", null, "queen", "", "", "Madagascar", "h", 1);
        add(c, "casent0000022", "mystrium", "rogeri", null, "worker", "", "", "Madagascar", "h", 1);
        add(c, "casent0000023", "mystrium", "rogeri", null, "worker", "", "", "Madagascar", "h", 1);
        // Camponotus hova: two workers, none picked
        add(c, "casent0000031", "camponotus", "hova", null, "worker", "", "", "Madagascar", "h", 1);
        add(c, "casent0000032", "camponotus", "hova", null, "worker", "", "", "Madagascar", "h", 1);
        // Pheidole ala: the only specimen of its species in the list
        add(c, "casent0000061", "pheidole", "ala", null, "worker", "", "", "Madagascar", "h", 1);
        c.setPicked(new java.util.HashSet<>(Arrays.asList("casent0000021", "casent0000023")));
        c.setSuggested(new java.util.HashMap<>());
        c.setListOne(true);
        Map<String, Object> data = new Gson().fromJson(c.toJson(), Map.class);
        assertEquals(Boolean.TRUE, data.get("onePerSpecies"));
        java.util.Set<String> picked = new java.util.TreeSet<>();
        for (Map<String, Object> r : (List<Map<String, Object>>) data.get("rows")) {
            assertFalse(r.get("code") + " of a pasted list says \"suggested\"", Boolean.TRUE.equals(r.get("suggested")));
            if (Boolean.TRUE.equals(r.get("picked"))) picked.add((String) r.get("code"));
        }
        assertEquals("picked: only the pick that stands for its species", java.util.Collections.singleton("casent0000023"), picked);
        // all specimens of the list (no one=1): the rows carry what they did
        c.setListOne(false);
        data = new Gson().fromJson(c.toJson(), Map.class);
        picked.clear();
        for (Map<String, Object> r : (List<Map<String, Object>>) data.get("rows")) if (Boolean.TRUE.equals(r.get("picked"))) picked.add((String) r.get("code"));
        assertEquals(new java.util.TreeSet<>(Arrays.asList("casent0000021", "casent0000023")), picked);
    }

    /** A search that is not a pasted list (View images, One per species) still marks the suggested specimen. */
    @SuppressWarnings("unchecked")
    public void testOnePerSpeciesOfASearchKeepsItsSuggestedBadge() {
        CompareImages c = new CompareImages(null);
        c.setSpecimenOrder(Arrays.asList("casent0000031"));
        c.setPaging(1, 1, 1, false);
        c.setOnePerSpecies(true);
        add(c, "casent0000031", "camponotus", "hova", null, "worker", "", "", "Madagascar", "h", 1);
        c.setSuggested(new java.util.HashMap<>());
        Map<String, Object> data = new Gson().fromJson(c.toJson(), Map.class);
        assertEquals(Boolean.TRUE, ((List<Map<String, Object>>) data.get("rows")).get(0).get("suggested"));
    }

    /** Specimens not identified to species are not one species: each stays (and stands for itself), and the line
        counts them apart; a specimen with a label image only stays too. The switch is offered only when a row would go. */
    public void testUnidentifiedAndLabelOnlySpecimensOfAListStay() {
        CompareImages c = new CompareImages(null);
        c.setSpecimenOrder(Arrays.asList("casent0000051", "casent0000052", "casent0000053", "casent0000054", "casent0000055"));
        c.setPaging(1, 1, 5, true);
        add(c, "casent0000051", "camponotus", "(indet)", null, "worker", "", "", "Madagascar", "h", 1);
        add(c, "casent0000052", "camponotus", "(indet)", null, "worker", "", "", "Madagascar", "h", 1);
        add(c, "casent0000053", "mystrium", "rogeri", null, "worker", "", "", "Madagascar", "l", 1);
        Map<?, ?> data = new Gson().fromJson(c.toJson(), Map.class);
        assertNull("no row would go: no switch", data.get("oneOffered"));
        add(c, "casent0000054", "mystrium", "rogeri", null, "worker", "", "", "Madagascar", "h", 1);
        add(c, "casent0000055", "mystrium", "rogeri", null, "worker", "", "", "Madagascar", "h", 1);
        @SuppressWarnings("unchecked")
        Map<String, Object> more = new Gson().fromJson(c.toJson(), Map.class);
        assertEquals(Boolean.TRUE, more.get("oneOffered"));
        Map<String, String> stands = stands(more);
        assertEquals("casent0000051", stands.get("casent0000051"));
        assertEquals("casent0000052", stands.get("casent0000052"));
        assertEquals("casent0000053", stands.get("casent0000053"));
        assertEquals("casent0000054", stands.get("casent0000055"));
        assertEquals("1 taxon with images \u00b7 One specimen per taxon \u00b7 2 specimens not identified to species", more.get("oneLine"));
    }
    /** Brian Fisher, 23 Dec 2026: "when a species has only a ventral, field or other image of the ant, show that
     *  image in its column with the view named, in place of an empty column." The column's data names one such
     *  image (other): ventral before field before any other view, never a label; a species with a head, profile or
     *  dorsal image has none, and its other views stay out of the columns as before. */
    @SuppressWarnings("unchecked")
    public void testAColumnWithOnlyAnotherViewOfTheAntNamesIt() {
        CompareImages c = new CompareImages(Arrays.asList("Mystrium onlyfield", "Mystrium onlyventral", "Mystrium onlyx", "Mystrium onlylabel", "Mystrium rogeri"));
        add(c, "casent0000071", "mystrium", "onlyfield", null, "worker", "", "", "Madagascar", "f", 2);
        add(c, "casent0000071", "mystrium", "onlyfield", null, "worker", "", "", "Madagascar", "l", 1);
        add(c, "casent0000072", "mystrium", "onlyventral", null, "worker", "", "", "Madagascar", "f", 1);
        add(c, "casent0000073", "mystrium", "onlyventral", null, "worker", "", "", "Madagascar", "v", 1);
        add(c, "casent0000074", "mystrium", "onlyx", null, "worker", "", "", "Madagascar", "x", 1);
        add(c, "casent0000075", "mystrium", "onlylabel", null, "worker", "", "", "Madagascar", "l", 1);
        add(c, "casent0000076", "mystrium", "rogeri", null, "worker", "", "", "Madagascar", "h", 1);
        add(c, "casent0000076", "mystrium", "rogeri", null, "worker", "", "", "Madagascar", "v", 1);
        add(c, "casent0000077", "mystrium", "rogeri", null, "worker", "", "", "Madagascar", "v", 1);
        c.setSuggested(new java.util.HashMap<>());
        Map<String, Object> data = new Gson().fromJson(c.toJson(), Map.class);
        Map<String, Map<String, Object>> byName = new java.util.HashMap<>();
        for (Map<String, Object> col : (List<Map<String, Object>>) data.get("columns")) byName.put((String) col.get("name"), col);
        Map<String, Object> field = (Map<String, Object>) byName.get("Mystrium onlyfield").get("other");
        assertNotNull("a species with only a field image has an empty column", field);
        assertEquals("casent0000071", field.get("code"));
        assertEquals("f", field.get("shot"));
        assertEquals(2.0, field.get("number"));
        assertEquals("field", field.get("view"));
        Map<String, Object> ventral = (Map<String, Object>) byName.get("Mystrium onlyventral").get("other");
        assertEquals("ventral before field", "casent0000073", ventral.get("code"));
        assertEquals("v", ventral.get("shot"));
        assertEquals("ventral", ventral.get("view"));
        Map<String, Object> x = (Map<String, Object>) byName.get("Mystrium onlyx").get("other");
        assertEquals("x", x.get("shot"));
        assertEquals("other view", x.get("view"));
        assertNull("a label is never shown as an image of the ant", byName.get("Mystrium onlylabel").get("other"));
        assertNull(byName.get("Mystrium rogeri").get("other"));
        for (String name : new String[] {"Mystrium onlyfield", "Mystrium onlyventral", "Mystrium onlyx", "Mystrium onlylabel"})
            assertTrue(name, ((List<Object>) byName.get(name).get("specimens")).isEmpty());
        List<Map<String, Object>> rogeri = (List<Map<String, Object>>) byName.get("Mystrium rogeri").get("specimens");
        assertEquals("the columns keep head, profile and dorsal specimens only", 1, rogeri.size());
        assertFalse(((Map<String, Object>) rogeri.get(0).get("shots")).containsKey("v"));
    }

    /** One rule of the suggested specimen (Suggestion.BETTER: a full set, a non-type, the photographer's pick rate,
     *  then the code), read by every entry point: the suggestion of a column (setSuggested), One per species
     *  (onePerSpecies) and the order of a list of specimens (Suggestion.reorder) give the same specimen. */
    @SuppressWarnings("unchecked")
    public void testEveryEntryPointSuggestsTheSameSpecimen() {
        String[][] cases = {
            // {code, type status, shots, rate}
            {"casent0000081", "", "h", "0.9"}, {"casent0000082", "Holotype of x", "hpd", "0.9"}, {"casent0000083", "", "hpd", "0.2"},
            {"casent0000084", "", "hpd", "0.6"}, {"casent0000085", "", "hpd", "0.6"}};
        for (int drop = 0; drop < 4; drop++) {   // without the best, the next one: every step of the rule decides once
            CompareImages c = new CompareImages(null);
            Map<String, Double> rate = new java.util.HashMap<>();
            Map<String, org.calacademy.antweb.search.Suggestion.Key> keys = new java.util.HashMap<>();
            List<CompareImages.Candidate> candidates = new ArrayList<>();
            List<String[]> rows = new ArrayList<>();
            for (String[] k : cases) {
                if (drop >= 1 && k[0].endsWith("84")) continue;
                if (drop >= 2 && k[0].endsWith("85")) continue;
                if (drop >= 3 && k[0].endsWith("83")) continue;
                for (char shot : k[2].toCharArray()) add(c, k[0], "mystrium", "rogeri", null, "worker", "", k[1], "Madagascar", String.valueOf(shot), 1);
                double r = Double.parseDouble(k[3]);
                rate.put(k[0], r);
                boolean full = k[2].length() == 3, type = !k[1].isEmpty();
                keys.put(k[0], new org.calacademy.antweb.search.Suggestion.Key(full, type, r));
                candidates.add(new CompareImages.Candidate("mystrium rogeri", k[0], "worker", "", k[1], full, false, r));
                rows.add(new String[] {k[0]});
            }
            c.setSuggested(rate);
            String suggested = null;
            Map<String, Object> data = new Gson().fromJson(c.toJson(), Map.class);
            for (Map<String, Object> sp : (List<Map<String, Object>>) ((List<Map<String, Object>>) data.get("columns")).get(0).get("specimens"))
                if (Boolean.TRUE.equals(sp.get("suggested"))) suggested = (String) sp.get("code");
            String one = CompareImages.onePerSpecies(candidates).get("mystrium rogeri");
            String listed = org.calacademy.antweb.search.Suggestion.reorder(rows, keys).get(0)[0];
            String expected = new String[] {"casent0000084", "casent0000085", "casent0000083", "casent0000082"}[drop];
            assertEquals("the column's suggestion, case " + drop, expected, suggested);
            assertEquals("One per species, case " + drop, expected, one);
            assertEquals("the order of a list, case " + drop, expected, listed);
        }
    }
    /** The local test site, 23 Dec 2026: View images named a field image "view f" (the page had its own list of
     *  names, with ventral only). The names of the views come from one place, ImageShots, sent with the page's data:
     *  head, profile, dorsal, ventral, label, field; the page says "other view" for a letter without a name. */
    @SuppressWarnings("unchecked")
    public void testTheNamesOfTheViewsComeFromImageShots() {
        CompareImages c = new CompareImages(null);
        c.setSpecimenOrder(Arrays.asList("casent0000091"));
        c.setPaging(1, 1, 1, true);
        add(c, "casent0000091", "mystrium", "rogeri", null, "worker", "", "", "Madagascar", "f", 1);
        Map<String, Object> names = (Map<String, Object>) new Gson().fromJson(c.toJson(), Map.class).get("viewNames");
        assertNotNull("the page's data has no names of the views", names);
        assertEquals("field", names.get("f"));
        assertEquals("ventral", names.get("v"));
        for (char shot : org.calacademy.antweb.ImageShots.ORDER.toCharArray())
            assertEquals(org.calacademy.antweb.ImageShots.name(String.valueOf(shot)).toLowerCase(), names.get(String.valueOf(shot)));
    }
}
