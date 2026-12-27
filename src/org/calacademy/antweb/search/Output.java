package org.calacademy.antweb.search;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;

/**
 * Values of the advanced search's output field: list (the default), mapSpecimen, mapLocality and compareImages. Read by
 * SearchAction, MapResultsAction and the callers of AdvancedSearchAction.getGoogleMap (ObjectMapDb,
 * UtilDataAction).
 */
public final class Output {

    private static final Log s_log = LogFactory.getLog(Output.class);

    public static final String LIST = "list";
    public static final String MAP_SPECIMEN = "mapSpecimen";
    public static final String MAP_LOCALITY = "mapLocality";
    /** The images of a few species side by side (CompareImages, 2026-12-10). */
    public static final String COMPARE_IMAGES = "compareImages";
    /** Every image of the search's specimens, by specimen, in pages (2026-12-18; CompareImages in specimen mode). */
    public static final String VIEW_IMAGES = "viewImages";

    /** The field guide of the species of the search, from the search's own address (2026-12-21). */
    public static final String FIELD_GUIDE = "fieldGuide";

    /** The tab-delimited file of the search: specimen records, or the species table when resultRank is a taxon rank (2026-12-21). */
    public static final String DOWNLOAD = "download";

    /** The recorded localities and the collections of the search, one row each (PlaceRows, 27 Dec 2026): the links under
     *  the numbers over a map. */
    public static final String LOCALITIES = "localities";
    public static final String COLLECTIONS = "collections";

    /** Localities or Collections. */
    public static boolean isPlaceRows(String output) {
        return LOCALITIES.equals(output) || COLLECTIONS.equals(output);
    }

    private static final java.util.Set<String> KNOWN = java.util.Set.of(LOCALITIES, COLLECTIONS, LIST, MAP_SPECIMEN, MAP_LOCALITY, COMPARE_IMAGES, VIEW_IMAGES, FIELD_GUIDE, DOWNLOAD);

    /** The output as the search reads it: one it knows, else the list (2026-12-21: an unknown one gave a blank page); none stays none. */
    public static String known(String output) {
        if (output == null || output.isEmpty() || KNOWN.contains(output)) return output;
        return LIST;
    }

    public Output() {
    }
    
}
