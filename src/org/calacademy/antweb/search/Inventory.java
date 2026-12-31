package org.calacademy.antweb.search;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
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
 * inventory=geolocale:62, museum:CASC, bioregion:Malagasy, project:name. A name that is no list gives no restriction.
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

    static String key(Overview list) {
        if (list instanceof Geolocale) return "geolocale:" + ((Geolocale) list).getId();
        if (list instanceof Museum) return ((Museum) list).getCode() == null ? null : "museum:" + ((Museum) list).getCode();
        if (list instanceof Bioregion) return "bioregion:" + list.getName();
        if (list instanceof Project) return "project:" + list.getName();
        return null;
    }

    /** The inventory of an address, or null: no parameter, or no such list. */
    public static Inventory of(String param) {
        int colon = param == null ? -1 : param.indexOf(':');
        if (colon < 1) return null;
        String kind = param.substring(0, colon).trim(), value = param.substring(colon + 1).trim();
        if (value.isEmpty()) return null;
        Overview list = null;
        if ("geolocale".equals(kind)) {
            try { list = GeolocaleMgr.getGeolocale(Integer.parseInt(value)); } catch (NumberFormatException e) { return null; }
        } else if ("museum".equals(kind)) list = MuseumMgr.getMuseum(value);
        else if ("bioregion".equals(kind)) list = BioregionMgr.getBioregion(value);
        else if ("project".equals(kind)) list = ProjectMgr.getProject(value, false);
        return list == null || StatusSet.hasOwnStatusSets(list.getName()) ? null : new Inventory(list);
    }

    /** The place, museum, bioregion or project as its page names it. */
    public String getName() {
        return list.getDisplayName();
    }

    /**
     * The species, subspecies and morphospecies of the list in each choice of the switch Names (StatusSet.LIST_VALID,
     * LIST_VETTED, LIST_ALL), by choice. The names collected in the place are read once, as the list's page reads them
     * (ListView.loadPlaceSpecimens): a subquery of the specimen table in each view would scan it each time. Fossils as
     * on the list: Valid and Curated leave them out by their own criteria.
     */
    public Map<String, Set<String>> namesByChoice(Connection connection) throws SQLException {
        String here = ListView.addsSpecimenNames(list)
            ? ListView.hereCondition("taxon", ListView.loadPlaceSpecimens(connection, list, null, null)) : null;
        Map<String, Set<String>> all = new LinkedHashMap<>();
        for (String choice : new String[] {StatusSet.LIST_VALID, StatusSet.LIST_VETTED, StatusSet.LIST_ALL}) {
            String query = TaxaPage.viewQueryHere(list, "species", true, StatusSet.listStatusSet(choice), "taxon.taxon_name as taxon_name", "", here);
            Set<String> names = new LinkedHashSet<>();
            try (Statement stmt = connection.createStatement(); ResultSet r = stmt.executeQuery(query)) {
                while (r.next()) names.add(r.getString(1));
            }
            all.put(choice, names);
        }
        return all;
    }
}
