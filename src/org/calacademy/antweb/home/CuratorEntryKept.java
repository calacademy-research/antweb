package org.calacademy.antweb.home;

/**
 * Which sources of a row on a place's list are a curator's own entry.
 *
 * Until 1 Jan 2027 this class also kept a curator's entry beside a specimen's or AntCat's row (table
 * geolocale_taxon_kept, D-759) and put it back when the specimen was gone. Brian Fisher took that back on 1 Jan 2027
 * (D-766): "if a curated name goes to specimen, then the name does not stay if the specimen is no longer with that
 * name"; a red flag on the specimen removes the name as a rename does. Once a specimen stands for a name on a list,
 * the name goes with the specimen; a curator can enter it again. The table was never filled on production (0 rows
 * on 1 Jan 2027) and is no longer read or written; it is left in the database (record:
 * db/upgrade/9.6.0/2026-12-31-geolocale-taxon-kept.sql).
 */
public final class CuratorEntryKept {

    private CuratorEntryKept() {
    }

    /** A curator's own entry: not a row passed up from a place below, not a specimen, AntCat or literature row. */
    public static boolean isCuratorsOwn(String source) {
        return "curator".equals(source) || "speciesList".equals(source) || "speciesListTool".equals(source)
            || "speciesListUpload".equals(source);
    }
}
