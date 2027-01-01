package org.calacademy.antweb.search;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.calacademy.antweb.ListView;
import org.calacademy.antweb.Museum;
import org.calacademy.antweb.Overview;
import org.calacademy.antweb.Project;
import org.calacademy.antweb.StatusSet;
import org.calacademy.antweb.TaxaPage;
import org.calacademy.antweb.geolocale.Bioregion;
import org.calacademy.antweb.geolocale.Geolocale;
import org.calacademy.antweb.util.BioregionMgr;
import org.calacademy.antweb.util.GeolocaleMgr;
import org.calacademy.antweb.util.MuseumMgr;
import org.calacademy.antweb.util.ProjectMgr;

/**
 * The inventory a view of images was opened from (Brian Fisher, 30 Dec 2026, D-746 and D-747): the list of names of a
 * place, museum, bioregion or project. Its taxa are the rows of that list in the Names setting, by the list's own query
 * (TaxaPage.viewQuery), whether or not a specimen was collected there: Plagiolepis mu01 is on Reunion's curated list and
 * has no Reunion specimen, and View images opened from the list lost it. The criteria of the search beside it stay what
 * they were: which specimens are from the place. The restriction is a part of the address of its own (D-748):
 * inventory=geolocale:62, museum:CASC, bioregion:Malagasy, project:name. A value that is
 * no list, and an address with criteria of its own beside the list (of), another place or family too, give a plain search.
 * Test: InventoryImagesDbTest.
 */
public final class Inventory {

    /** The address parameter. */
    public static final String PARAM = "inventory";

    private final Overview list;

    public Inventory(Overview list) {
        this.list = list;
    }

    /** "&inventory=geolocale:62" for a link from the page of this list; "" when it is none of the four kinds. */
    public static String param(Overview list) {
        String key = key(list);
        return key == null ? "" : "&" + PARAM + "=" + java.net.URLEncoder.encode(key, java.nio.charset.StandardCharsets.UTF_8);
    }

    /** Not All AntWeb (every name there is), nor the AntCat list and Fossil Ants (views of their own, StatusSet). */
    private static boolean isList(Overview list) {
        return list != null && !Project.ALLANTWEBANTS.equals(list.getName()) && !StatusSet.hasOwnStatusSets(list.getName());
    }

    static String key(Overview list) {
        if (!isList(list)) return null;
        if (list instanceof Geolocale) return "geolocale:" + ((Geolocale) list).getId();
        if (list instanceof Museum) return ((Museum) list).getCode() == null ? null : "museum:" + ((Museum) list).getCode();
        if (list instanceof Bioregion) return "bioregion:" + list.getName();
        if (list instanceof Project) return "project:" + list.getName();
        return null;
    }

    // What an address may hold beside the list: its place, the red flag option, and how the view shows things. With any
    // other criterion (a genus, a date) it asks for certain specimens: a search, not the list.
    private static final Set<String> BESIDE = Set.of(PARAM, "searchMethod", "advanced", "family", "country", "adm1", "bioregion", "project",
        "region", "subregion", "museumCode", "museumCodeSearchType", "redFlagOption", "sortBy", "sortOrder", "resultRank", "output", "one", "page",
        "ticked", "ciBack", "imagesFrom", "fourth", "imgView", "sorted", "t", "x", "y", CompareImages.NAMES_VIEW, CompareImages.VIEW_CASTE, SearchLinks.IMAGES_PAGE);

    /** What a tick box or hidden field of the classic form says when it asks for nothing ("none" can be a criterion). */
    private static final Set<String> NOTHING = Set.of("off", "false");

    /** The inventory this request's page shows: View images and Compare images have one; the other views of a search do
     *  not yet (D-747). Null: a specimen search. */
    public static Inventory shownBy(Map<String, String[]> params) {
        String output = first(params, "output");
        return Output.VIEW_IMAGES.equals(output) || Output.COMPARE_IMAGES.equals(output) ? of(params) : null;
    }

    /** The sentence of a result whose address names a list while the page shows a specimen search (D-SYS-1: a change from
     *  an inventory to a specimen search is explicitly identified); null when there is nothing to say. Plain text. */
    public static String leftLine(Map<String, String[]> params) {
        String value = first(params, PARAM);
        if (value.isEmpty() || shownBy(params) != null) return null;
        String name = listName(value);
        return name == null ? "This is a specimen search: the list of names in this address was not found. It has the taxa of the specimens found."
            : "This is a specimen search, not the list of names of " + name + ": it has the taxa of the specimens found.";
    }

    /** The inventory of a request, or null: none in the address, or the address is a search of its own. */
    public static Inventory of(Map<String, String[]> params) {
        String[] value = params.get(PARAM);
        if (value == null || value.length == 0) return null;
        boolean ticked = "1".equals(first(params, "ticked"));
        for (String key : params.keySet()) {
            if (first(params, key).isEmpty() || BESIDE.contains(key) || NOTHING.contains(first(params, key)) || ("statusSet".equals(key) && "all".equals(first(params, key)))) continue;
            if (key.toLowerCase(Locale.ROOT).endsWith("searchtype") || (ticked && "name".equals(key))) continue;   // no criterion by itself; the ticked names
            return null;
        }
        if (org.calacademy.antweb.home.SpecimenDb.FLAG_ONLY.equals(first(params, "redFlagOption"))) return null;   // the red-flagged specimens: a search
        if (params.containsKey("family") && !FieldValues.FORM_FAMILY.equals(OtherFamilies.family(first(params, "family")))) return null;   // the lists are of ants
        Inventory inventory = of(value[0]);
        return inventory == null || !inventory.isOwnPlace(params) ? null : inventory;
    }

    private static final Set<String> PLACE = Set.of("country", "adm1", "bioregion", "project", "region", "subregion", "museumCode");

    /** The place of the address is the list's own, as the links of its page write it (overviewHeading.jsp): another place,
     *  one more (a museum beside the country) or none asks for other specimens than the list's: a search. */
    private boolean isOwnPlace(Map<String, String[]> params) {
        Map<String, String> own = new java.util.HashMap<>(), asked = new java.util.HashMap<>();
        if (list instanceof Museum) own.put("museumCode", ((Museum) list).getCode());
        else {
            String criteria = CompareImages.placeSearch(list.getSearchCriteria());
            for (String part : (criteria == null ? "" : criteria).split("&")) {
                int eq = part.indexOf('=');
                if (eq > 0) own.put(part.substring(0, eq), java.net.URLDecoder.decode(part.substring(eq + 1), java.nio.charset.StandardCharsets.UTF_8));
            }
        }
        own.replaceAll((key, value) -> value == null ? "" : value.trim().toLowerCase(Locale.ROOT));
        for (String key : PLACE) if (!first(params, key).isEmpty()) asked.put(key, first(params, key).toLowerCase(Locale.ROOT));
        return own.equals(asked);
    }

    private static String first(Map<String, String[]> params, String key) {
        String[] v = params.get(key);
        return v == null || v.length == 0 || v[0] == null ? "" : v[0].trim();
    }

    /** The inventory of a parameter's value, or null: no such list, or the lists are not loaded yet (after a restart). */
    static Inventory of(String param) {
        int colon = param == null ? -1 : param.indexOf(':');
        if (colon < 1) return null;
        String kind = param.substring(0, colon).trim(), value = param.substring(colon + 1).trim();
        if (value.isEmpty()) return null;
        Overview list = null;
        try {
            if ("geolocale".equals(kind)) list = GeolocaleMgr.getGeolocale(Integer.parseInt(value));
            else if ("museum".equals(kind)) list = MuseumMgr.getMuseum(value);
            else if ("bioregion".equals(kind)) list = BioregionMgr.getBioregion(value);
            else if ("project".equals(kind)) list = ProjectMgr.getProject(value, false);
        } catch (RuntimeException e) {   // no number, or the lists are not loaded yet
            return null;
        }
        return isList(list) ? new Inventory(list) : null;
    }

    /** The name of the list of a parameter's value, for the search form (filters-body.jsp): Edit search of a view opened
     *  from a list leads to a specimen search, and the form says so (D-SYS-1). Null: no such list. */
    public static String listName(String param) {
        Inventory inventory = of(param);
        return inventory == null ? null : inventory.getName();
    }

    /** The place, museum, bioregion or project as its page names it. */
    public String getName() {
        return list.getDisplayName();
    }

    /** The names of the list in each choice of the switch Names. */
    public static final class Names {
        /** StatusSet.LIST_VALID, LIST_VETTED, LIST_ALL: every name of the list in it, "(indet)" too. */
        final Map<String, Set<String>> byChoice = new LinkedHashMap<>();
        /** Those that count as taxa (IdentificationLevel: valid names and morphospecies, never "(indet)"). */
        final Set<String> taxa = new HashSet<>();
        private final Map<String, String> displayed = new LinkedHashMap<>();   // taxon name to "genus species subspecies", lower case

        public Set<String> of(String choice) {
            return byChoice.get(choice == null ? StatusSet.LIST_ALL : choice);
        }

        private final Set<String> subspecies = new HashSet<>(), morphospecies = new HashSet<>();   // of the taxa; the others are species

        /** The taxa of a choice, its kinds said separately (D-TAX-1): "59 taxa (41 species, 2 subspecies, 16 morphospecies)". */
        public String taxaWords(String choice) {
            int all = 0, sub = 0, morpho = 0;
            for (String name : taxaOf(choice)) {
                ++all;
                if (morphospecies.contains(name)) ++morpho; else if (subspecies.contains(name)) ++sub;
            }
            return org.calacademy.antweb.util.TaxonWords.taxa(all - sub - morpho, sub, morpho);
        }

        /** The names of a choice that count as taxa. */
        public List<String> taxaOf(String choice) {
            List<String> out = new ArrayList<>();
            for (String name : of(choice)) if (taxa.contains(name)) out.add(name);
            return out;
        }

        /** The names of the list among the ticked ones, given as a list shows them ("Plagiolepis mu01"), one a line. */
        public Set<String> ticked(String lines) {
            Set<String> asked = new HashSet<>(), out = new LinkedHashSet<>();
            for (String line : (lines == null ? "" : lines).split("[\\r\\n,]+")) asked.add(line.trim().toLowerCase(Locale.ROOT));
            for (Map.Entry<String, String> e : displayed.entrySet()) if (asked.contains(e.getValue()) || asked.contains(e.getKey().toLowerCase(Locale.ROOT))) out.add(e.getKey());
            return out;
        }
    }

    /**
     * The names of the list in each choice of the switch Names. The names collected in the place are read once, as the
     * list's page reads them (ListView.loadPlaceSpecimens): a subquery of the specimen table in each view would scan it
     * each time. Fossils as on the list: Valid and Curated leave them out by their own criteria.
     */
    public Names names(Connection connection) throws SQLException {
        String here = ListView.addsSpecimenNames(list)
            ? ListView.hereCondition("taxon", ListView.loadPlaceSpecimens(connection, list, null, null)) : null;
        Names all = new Names();
        for (String choice : new String[] {StatusSet.LIST_VALID, StatusSet.LIST_VETTED, StatusSet.LIST_ALL}) {
            String query = TaxaPage.viewQueryHere(list, "species", true, StatusSet.listStatusSet(choice),
                "taxon.taxon_name as taxon_name, taxon.genus as genus, taxon.species as species, taxon.subspecies as subspecies, taxon.status as status", "", here);
            Set<String> names = new LinkedHashSet<>();
            try (Statement stmt = connection.createStatement(); ResultSet r = stmt.executeQuery(query)) {
                while (r.next()) {
                    String name = r.getString(1), subspecies = r.getString(4);
                    names.add(name);
                    all.displayed.put(name, (r.getString(2) + " " + r.getString(3) + (subspecies == null || subspecies.isEmpty() ? "" : " " + subspecies)).toLowerCase(Locale.ROOT));
                    IdentificationLevel level = IdentificationLevel.of("formicidae", null, r.getString(2), r.getString(3), r.getString(5));
                    if (level.countsAsSpecies()) all.taxa.add(name);
                    if (level == IdentificationLevel.MORPHOSPECIES) all.morphospecies.add(name);
                    else if (subspecies != null && !subspecies.isEmpty()) all.subspecies.add(name);
                }
            }
            all.byChoice.put(choice, names);
        }
        Set<String> every = all.byChoice.get(StatusSet.LIST_ALL);   // no choice has a name that All specimen names lacks
        for (Set<String> names : all.byChoice.values()) if (names != every) every.addAll(names);
        return all;
    }
}
