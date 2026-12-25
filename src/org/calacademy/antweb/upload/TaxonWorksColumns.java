package org.calacademy.antweb.upload;

import java.util.*;

/**
 * Every column of the TaxonWorks Darwin Core export and what AntWeb does with it (docs/decisions.md D-678; compared
 * with the export of 2026-12-24, 93 columns, 270,143 records). check() compares the header line of a file with this
 * list, so that a column that disappears, changes its name or is new is reported instead of silently left out.
 * Used by TaxonWorksTransformer (READ is what it reads) and TaxonWorksNightly (the admin alert).
 * Docs: docs/flows/specimen-upload.md, 2.2. Test: TaxonWorksColumnsTest.
 */
public final class TaxonWorksColumns {

    private static final String CO = "TW:DataAttribute:CollectionObject:";
    private static final String CE = "TW:DataAttribute:CollectingEvent:";
    private static final String IN = "TW:Internal:";

    /** Read by the transformer; without one of them the file is refused. */
    public static final List<String> READ = List.of(
        "catalogNumber", "preparations", "country", "stateProvince", "county", "eventDate", "fieldNumber",
        "maximumElevationInMeters", "minimumElevationInMeters", "samplingProtocol", "habitat", "verbatimLocality",
        "identifiedBy", "dateIdentified", "kingdom", "phylum", "class", "order", "family", "subfamily", "genus",
        "specificEpithet", "infraspecificEpithet", "taxonRank", "typeStatus", "institutionCode", "recordedBy",
        "decimalLatitude", "decimalLongitude",
        CO + "DatePrepared", CO + "LifeStageSex", CO + "LocatedAt", CO + "MolProjectNotes", CO + "PreparedBy",
        CO + "SpeciesGroup", CO + "SpecimenNotes",
        CE + "adm1", CE + "adm2", CE + "BiogeographicRegion", CE + "CollectionNotes", CE + "Country",
        CE + "LocalityCode", CE + "LocalityNotes", CE + "Microhabitat", CE + "VerbatimCoordinateUncertainty",
        IN + "otu_name", IN + "elevation_precision", IN + "collection_object_id");

    /** Read when present; a file without them loads, and the missing column is a warning. */
    public static final List<String> READ_OPTIONAL = List.of(
        TaxonWorksTransformer.PREVIOUS_IDENTIFICATIONS_IN, TaxonWorksTransformer.NAME_AUTHORSHIP_IN, CO + "VerbatimTypeStatus");

    /** Not read on purpose, with the reason. */
    public static final Map<String, String> NOT_READ = notRead();

    private static Map<String, String> notRead() {
        Map<String, String> m = new LinkedHashMap<>();
        String fixed = "the same for every record, or a number of TaxonWorks' own";
        for (String c : new String[] {"id", "basisOfRecord", "occurrenceID", "individualCount", "nomenclaturalCode",
                "occurrenceStatus", "institutionID", IN + "collecting_event_id", IN + "dwc_occurrence_id"}) m.put(c, fixed);
        String dates = "eventDate is read";
        for (String c : new String[] {"year", "month", "day", "startDayOfYear", "endDayOfYear", "verbatimEventDate"}) m.put(c, dates);
        String names = "made from the genus and species columns, or taken from AntCat";
        for (String c : new String[] {"higherClassification", "tribe", "scientificName"}) m.put(c, names);
        String coordinates = "decimalLatitude, decimalLongitude and VerbatimCoordinateUncertainty are read";
        for (String c : new String[] {"verbatimCoordinates", "verbatimLatitude", "verbatimLongitude", "footprintWKT",
                "coordinateUncertaintyInMeters", "geodeticDatum", "georeferenceProtocol", "georeferenceRemarks",
                "georeferenceSources", "georeferencedBy", "georeferencedDate"}) m.put(c, coordinates);
        m.put("verbatimElevation", "minimumElevationInMeters and maximumElevationInMeters are read");
        m.put("identifiedByID", "identifiedBy is read");
        m.put("recordedByID", "recordedBy is read");
        m.put(CE + "VerbatimCollectionCode", "fieldNumber is read");
        String none = "AntWeb has no field for it";
        for (String c : new String[] {"recordNumber", "otherCatalogNumbers", "occurrenceRemarks", "identificationRemarks",
                "eventRemarks", "verbatimLabel", CE + "MadagascarAntRegion", CE + "MadagascarAntSubregion",
                CE + "ProtectedArea"}) m.put(c, none);
        return Collections.unmodifiableMap(m);
    }

    /** What check() found. */
    static final class Result {
        final List<String> missingRequired = new ArrayList<>();
        final List<String> warnings = new ArrayList<>();
    }

    /**
     * The header line of a file against the list. A column AntWeb reads that is missing is a warning that names the
     * column which may be its new name (the same letters, whatever its capitals, punctuation and prefix); a column that
     * stands in no list is a warning too. A column that is not read and disappears is not reported: nothing is lost.
     */
    static Result check(List<String> headers) {
        Result r = new Result();
        Set<String> present = new LinkedHashSet<>();
        for (String h : headers) if (h != null && !h.isBlank()) present.add(h.replace("\uFEFF", "").trim());
        Set<String> unknown = new LinkedHashSet<>(present);
        unknown.removeAll(READ);
        unknown.removeAll(READ_OPTIONAL);
        unknown.removeAll(NOT_READ.keySet());

        for (String c : READ) if (!present.contains(c)) {
            r.missingRequired.add(c);
            r.warnings.add("Column " + c + " is missing" + newName(c, unknown) + ". The file cannot be loaded without it.");
        }
        for (String c : READ_OPTIONAL) if (!present.contains(c)) {
            String same = sameLetters(c, unknown);
            // written with other capitals: the transformer finds VerbatimTypeStatus all the same
            if (same != null && c.equalsIgnoreCase(same) && c.endsWith("VerbatimTypeStatus")) {
                unknown.remove(same);
                r.warnings.add("Column " + c + " is now written " + same + ". It is still read.");
            } else {
                r.warnings.add("Column " + c + " is missing" + newName(c, unknown) + ". Its values are not loaded.");
            }
        }
        for (String c : unknown) r.warnings.add("Column " + c + " is new and is not read.");
        return r;
    }

    /**
     * What is new to say about a file (docs/decisions.md D-684). A column AntWeb reads that had values in the last file
     * and has none now is said with both numbers; one that was empty before stays unmentioned. A warning of check(), or
     * about records without a code, is said once: again only after it had gone away. last: the properties of the last
     * file (remember()), empty when there is none; then no column is called empty.
     */
    public static List<String> news(List<String> warnings, Map<String, Integer> filled, Properties last) {
        List<String> news = new ArrayList<>();
        for (List<String> list : List.of(READ, READ_OPTIONAL)) {
            for (String c : list) {
                Integer n = filled.get(c);
                int before = Integer.parseInt(last.getProperty("filled." + c, "0"));
                if (n != null && n == 0 && before > 0) {
                    news.add("Column " + c + " is empty: 0 records have a value; in the last file " + String.format(Locale.US, "%,d", before) + " had one.");
                }
            }
        }
        Collection<String> said = new HashSet<>();
        for (String key : last.stringPropertyNames()) if (key.startsWith("said.")) said.add(last.getProperty(key));
        for (String w : warnings) if (!said.contains(w)) news.add(w);
        return news;
    }

    /** What to keep of this file for the next call of news(): the values of each column and the warnings that stand. */
    public static Properties remember(List<String> warnings, Map<String, Integer> filled) {
        Properties p = new Properties();
        for (Map.Entry<String, Integer> e : filled.entrySet()) p.setProperty("filled." + e.getKey(), "" + e.getValue());
        for (int i = 0; i < warnings.size(); i++) p.setProperty("said." + i, warnings.get(i));
        return p;
    }

    private static String newName(String column, Set<String> unknown) {
        String same = sameLetters(column, unknown);
        if (same == null) return "";
        unknown.remove(same);
        return " (its new name may be " + same + ")";
    }

    private static String sameLetters(String column, Set<String> unknown) {
        for (String u : unknown) if (key(u).equals(key(column))) return u;
        return null;
    }

    /** The last part of a column's name, letters and digits only, in lower case. */
    private static String key(String column) {
        return column.substring(column.lastIndexOf(':') + 1).toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
    }

    private TaxonWorksColumns() { }
}
