package org.calacademy.antweb.upload;

import org.calacademy.antweb.util.AntwebProps;

import org.calacademy.antweb.util.*;

import org.calacademy.antweb.util.AntwebProps;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.tuple.Pair;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.calacademy.antweb.TypeStatus;
import org.calacademy.antweb.util.GeolocaleMgr;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Turns the data.tsv of a CAS TaxonWorks Darwin Core archive into an AntWeb specimen file (transformFile):
 * renames columns (directHeaderTranslations), builds the date range, collection code, elevation, owner (CAS
 * to CASC) and previous determinations, and leaves out records whose column count is wrong (getSkippedRecords).
 * Used by TaxonWorksUploader (manual TaxonWorks upload and the nightly job). Files only, no database.
 * Docs: docs/flows/specimen-upload.md (section 2.2).
 * Tests: TaxonWorksTransformFixtureTest (fixtures/taxonworks-data.tsv), PreviousDeterminationsTest.
 */
public class TaxonWorksTransformer extends Transformer {


    private static final Log s_log = LogFactory.getLog(TaxonWorksTransformer.class);

    // The columns to be written in the output file. Using a list to specify column order.
    private final List<String> outputColumnOrder = new LinkedList<>();


    // list of TW headers and their AntWeb counterparts
    private final Pair<String, String>[] directHeaderTranslations = new Pair[]{
            Pair.of("catalogNumber", "SpecimenCode"),
            Pair.of("identifiedBy", "DeterminedBy"),
            Pair.of("dateIdentified", "DateDetermined"),
            Pair.of("TW:DataAttribute:CollectionObject:LifeStageSex", "LifeStageSex"),
            Pair.of("preparations", "Medium"),
            Pair.of("TW:DataAttribute:CollectionObject:PreparedBy", "PreparedBy"),
            Pair.of("TW:DataAttribute:CollectionObject:DatePrepared", "DatePrepared"),
            Pair.of("TW:DataAttribute:CollectionObject:LocatedAt", "LocatedAt"),
            Pair.of("typeStatus", "TypeStatus"),
//            Pair.of("institutionCode", "OwnedBy"),    // convert CAS to CASC
            Pair.of("TW:DataAttribute:CollectionObject:SpecimenNotes", "SpecimenNotes"),
            Pair.of("TW:DataAttribute:CollectionObject:MolProjectNotes", "DNANotes"),
            Pair.of("recordedBy", "CollectedBy"),
            Pair.of("habitat", "Habitat"),
            Pair.of("TW:DataAttribute:CollectingEvent:Microhabitat", "Microhabitat"),
            Pair.of("samplingProtocol", "Method"),
            // Collection notes (Brian Fisher, 2026-10-27). Was "CollXYAccuracy", the old Biota name that the specimen
            // upload also stores in collectionnotes (SpecimenUploadParse.buildColumnTranslations), so the column was
            // already right; the name now says what it is.
            Pair.of("TW:DataAttribute:CollectingEvent:CollectionNotes", "CollectionNotes"),
            Pair.of("verbatimLocality", "LocalityName"),
            Pair.of("TW:DataAttribute:CollectingEvent:LocalityCode", "LocalityCode"),
            Pair.of("TW:DataAttribute:CollectingEvent:adm2", "Adm2"),
            Pair.of("TW:DataAttribute:CollectingEvent:adm1", "Adm1"),
            Pair.of("TW:DataAttribute:CollectingEvent:Country", "Country"),
            Pair.of("decimalLatitude", "LocLatitude"),
            Pair.of("decimalLongitude", "LocLongitude"),
            Pair.of("TW:DataAttribute:CollectingEvent:BiogeographicRegion", "BiogeographicRegion"),
            Pair.of("TW:DataAttribute:CollectingEvent:LocalityNotes", "LocalityNotes"),
            Pair.of("TW:Internal:elevation_precision", "ElevationMaxError"),
            Pair.of("genus", "[Species]Genus"),
            Pair.of("specificEpithet", "SpeciesName"),
            Pair.of("infraspecificEpithet", "Subspecies"),
//            Pair.of("subgenus", "Subgenus"),  // not included in export
            Pair.of("TW:DataAttribute:CollectionObject:SpeciesGroup", "SpeciesGroup"),
            Pair.of("subfamily", "Subfamily"),    // not included in export
            Pair.of("family", "Family"),
            Pair.of("order", "Order"),
            Pair.of("class", "Class"),
            Pair.of("phylum", "Phylum"),
            Pair.of("kingdom", "Kingdom"),
            Pair.of("TW:DataAttribute:CollectingEvent:VerbatimCoordinateUncertainty", "LocXYAccuracy"),
            Pair.of("TW:Internal:collection_object_id", "taxonworks_co_id"),
    };

    // Darwin Core previousIdentifications (newest first, entries separated by " | ") is
    // stored as is in specimen.previous_determinations. Optional: older exports lack it.
    static final String PREVIOUS_IDENTIFICATIONS_IN = "previousIdentifications";
    static final String PREVIOUS_DETERMINATIONS_OUT = "previousDeterminations";

    static final String NAME_AUTHORSHIP_IN = "scientificNameAuthorship", NAME_AUTHOR_OUT = "NameAuthorYear";

    static final String VERBATIM_TYPE_STATUS_IN = "TW:DataAttribute:CollectionObject:verbatimTypeStatus";

    /**
     * The export's column of that predicate, whatever its capitals (the name is typed by people in TaxonWorks:
     * verbatimTypeStatus, VerbatimTypeStatus), or null when the export has none.
     */
    static String verbatimTypeStatusColumn(java.util.List<String> headers) {
        for (String h : headers) if (VERBATIM_TYPE_STATUS_IN.equalsIgnoreCase(h.trim())) return h;
        return null;
    }

    /**
     * The type status of a record: TaxonWorks' typeStatus (its type material). Only when that is empty and
     * verbatimTypeStatus has exactly one of the agreed forms of a historical type label (TypeStatus.LABEL_FORM and
     * REVIEW_FORM, 2026-12-26; TaxonWorks has no kind of type material for it), that text as written. A text that says
     * the status requires review, or that the specimen is of the original type series with its role unresolved, stands
     * before a filled typeStatus too (TypeStatus.overridesTypeStatus, 2026-12-27, D-717). Every other
     * verbatimTypeStatus stays unused (D-504).
     */
    static String typeStatus(String typeStatus, String verbatimTypeStatus) {
        if (TypeStatus.overridesTypeStatus(verbatimTypeStatus)) return verbatimTypeStatus.trim();
        if (StringUtils.isBlank(typeStatus) && TypeStatus.isHistoricalLabel(verbatimTypeStatus)) return verbatimTypeStatus.trim();
        return typeStatus;
    }

    /** previousIdentifications value as stored: trimmed, blank becomes null. */
    public static String previousDeterminations(String previousIdentifications) {
        if (previousIdentifications == null) return null;
        String value = previousIdentifications.trim();
        return value.isEmpty() ? null : value;
    }

    public TaxonWorksTransformer() {
        for (Pair<String, String> pair : directHeaderTranslations) {
            outputColumnOrder.add(pair.getRight());
        }

        // generated columns go here
        List<String> generatedOutputColumns = Arrays.asList(
                "datecollectedstart",
                "datecollectedend",
                "elevation",
                "ElevationMaxError",
                "ownedby",
                "collectioncode",   // taken from fieldNumber, strip 'eventID:' prefix
                NAME_AUTHOR_OUT,   // from scientificNameAuthorship, when the export has it
                PREVIOUS_DETERMINATIONS_OUT   // from previousIdentifications, when the export has it
        );
        outputColumnOrder.addAll(generatedOutputColumns);
    }

    // TaxonWorks writes one record per line, fields separated by tabs. Quote marks are
    // ordinary characters: a value such as  "Smith" collection  must not start a quoted
    // field (that merged columns and stopped uploads). See readLines() for "..." values.
    private final CSVFormat csvInputFormat = CSVFormat.TDF.builder()
            .setAllowMissingColumnNames(true)
            .setHeader()
            .setSkipHeaderRecord(true)
            .setQuote(null)
            .setIgnoreSurroundingSpaces(false)
            .build();

    /**
     * Copy the file, turning a field written in CSV quoting ("a ""b"" c") into its plain
     * value (a "b" c). Other fields, including ones that merely contain quote marks,
     * are left alone.
     */
    static void unquoteFields(Path inputFile, Path outputFile) throws IOException {
        try (BufferedReader in = Files.newBufferedReader(inputFile, java.nio.charset.StandardCharsets.UTF_8);
             BufferedWriter out = Files.newBufferedWriter(outputFile, java.nio.charset.StandardCharsets.UTF_8)) {
            String line;
            while ((line = in.readLine()) != null) {
                String[] fields = line.split("\t", -1);
                for (int i = 0; i < fields.length; i++) {
                    String f = fields[i];
                    if (f.length() >= 2 && f.startsWith("\"") && f.endsWith("\"")
                            && f.substring(1, f.length() - 1).replace("\"\"", "").indexOf('"') < 0) {
                        fields[i] = f.substring(1, f.length() - 1).replace("\"\"", "\"");
                    }
                }
                out.write(String.join("\t", fields));
                out.write('\n');
            }
        }
    }

    /**
     * Transform a TaxonWorks .tsv file into an AntWeb-compatible file. Renames headers, applies data transformations.
     *
     * @param inputFile  Path to the TW .tsv file to be read
     * @param outputFile Path that the transformed file will be written to
     * @return An error message string? Might be used in the future
     */
    private final List<String> skippedRecords = new ArrayList<>();

    /** Records left out by the last transformFile() because their column count was wrong. */
    public List<String> getSkippedRecords() {
        return skippedRecords;
    }

    private final List<String> columnWarnings = new ArrayList<>();
    private final Map<String, Integer> filledByColumn = new HashMap<>();
    private final List<String> withoutCode = new ArrayList<>();
    private boolean requiredColumnMissing = false;

    /** Columns of the last file that are missing, renamed or new (TaxonWorksColumns.check, D-678). */
    public List<String> getColumnWarnings() {
        return columnWarnings;
    }

    /** Column of the last file to the number of records with a value in it (TaxonWorksColumns.news). */
    public Map<String, Integer> getFilledByColumn() {
        return filledByColumn;
    }

    /** The last file lacked a column the conversion cannot do without. */
    public boolean isRequiredColumnMissing() {
        return requiredColumnMissing;
    }

    public String transformFile(Path inputFile, Path outputFile) throws AntwebException {
        skippedRecords.clear();
        columnWarnings.clear();
        filledByColumn.clear();
        withoutCode.clear();
        requiredColumnMissing = false;

        String errMsg = null;

        CSVFormat csvOutputFormat = CSVFormat.TDF.builder()
                .setAllowMissingColumnNames(true)
                .setHeader(outputColumnOrder.toArray(new String[0]))
                .build();

        Path plainInput = inputFile.resolveSibling(inputFile.getFileName() + ".plain");
        try {
            unquoteFields(inputFile, plainInput);
        } catch (IOException e) {
            return "transformFile() e:" + e;
        }

        int c = 0;
        try (Reader in = Files.newBufferedReader(plainInput, java.nio.charset.StandardCharsets.UTF_8);
            BufferedWriter writer = Files.newBufferedWriter(outputFile);
            CSVParser csvParser = new CSVParser(in, csvInputFormat);
            CSVPrinter csvPrinter = new CSVPrinter(writer, csvOutputFormat)) {
            List<String> headers = csvParser.getHeaderNames();
            TaxonWorksColumns.Result columns = TaxonWorksColumns.check(headers);
            columnWarnings.addAll(columns.warnings);
            requiredColumnMissing = !columns.missingRequired.isEmpty();
            // Refused before a record is read, with every missing column named (until 2026-12-24: the first one only).
            if (requiredColumnMissing) return "The TaxonWorks file cannot be loaded. " + String.join(" ", columnWarnings);
            int[] filled = new int[headers.size()];
            for (CSVRecord record : csvParser) {
                c++;
                if (!record.isConsistent()) {
                    // Fewer or more columns than the header: usually a line break or tab inside
                    // a text field in TaxonWorks. Skip this record rather than the whole file.
                    String code = record.isSet("catalogNumber") ? record.get("catalogNumber") : "";
                    skippedRecords.add("line " + record.getRecordNumber() + " (" + record.size() + " of "
                        + csvParser.getHeaderNames().size() + " columns)" + (code.isEmpty() ? "" : " catalogNumber " + code));
                    continue;
                }
                for (int i = 0; i < filled.length; i++) if (StringUtils.isNotBlank(record.get(i))) filled[i]++;
                List<String> transformed = transformLine(record);
                if (!transformed.isEmpty()) {
                    csvPrinter.printRecord(transformed);
                }
            }
            for (int i = 0; i < filled.length; i++) filledByColumn.put(headers.get(i), filled[i]);
            if (!withoutCode.isEmpty()) {
                columnWarnings.add(withoutCode.size() + (withoutCode.size() == 1 ? " record has" : " records have") + " no catalogNumber and cannot be loaded (TaxonWorks collection object "
                    + String.join(", ", withoutCode.subList(0, Math.min(10, withoutCode.size()))) + (withoutCode.size() > 10 ? ", ..." : "") + ").");
            }
        } catch (AntwebException | RuntimeException e) {
            errMsg = "transformFile() record " + c + ": " + e;
            return errMsg;
        } catch (FileNotFoundException e) {
            errMsg = "transformFile() e:" + e;
            return errMsg;
        } catch (IOException e) {
            errMsg = "transformFile() e:" + e;
            return errMsg;
        } finally {
            try { Files.deleteIfExists(plainInput); } catch (IOException ignore) { }
        }

        return errMsg;
    }


    private List<String> transformLine(CSVRecord line) throws AntwebException  {

        Map<String, String> row = new HashMap<>();

        if (StringUtils.isBlank(line.get("catalogNumber")) || StringUtils.equals(line.get("catalogNumber"), "\"\"")) {
            withoutCode.add(line.get("TW:Internal:collection_object_id"));   // the record's number in TaxonWorks, to find it there
            return Collections.emptyList();
        }

        // perform direct header translations
        for (Pair<String, String> pair : directHeaderTranslations) {
            String oldName = pair.getLeft();
            try {
                String value = line.get(oldName);
                row.put(pair.getRight(), value);
            } catch (Exception e) {
                //A.log("transformLines() e for oldName:" + oldName + " right:" + pair.getRight() + " line:" + line);
                if (!AntwebProps.isDevMode()) throw e;
            }
        }

        // a historical type label stands in verbatimTypeStatus (older exports may lack the column)
        String verbatimColumn = verbatimTypeStatusColumn(line.getParser().getHeaderNames());
        if (verbatimColumn != null) {
            row.put("TypeStatus", typeStatus(row.get("TypeStatus"), line.get(verbatimColumn)));
        }

        // the author and year of the name, read only for a name of two or more species (SharedNameChoices, D-693)
        if (line.getParser().getHeaderNames().contains(NAME_AUTHORSHIP_IN)) row.put(NAME_AUTHOR_OUT, line.get(NAME_AUTHORSHIP_IN));

        // copy otu_name into SpeciesName (SpeciesName will be blank if there's an OTU value)
        if (StringUtils.isBlank(line.get("specificEpithet")) && StringUtils.isNotBlank(line.get("TW:Internal:otu_name"))) {
            String otu_name = line.get("TW:Internal:otu_name");

            // for a subspecies name,
            // Plagiolepis jerdonii jerdonii-rogeri
            String[] name_parts = otu_name.split(" ");
            String finest_name = name_parts[name_parts.length-1];

            switch (line.get("taxonRank")) {
                case "genus":
                    row.put("SpeciesName", finest_name);
                    break;

                case "species":
                    row.put("Subspecies", finest_name);
                    break;
            }
        }

        // split date collected into two columns
        Pair<String, String> dates = splitDate(line.get("eventDate"));
        row.put("datecollectedstart", dates.getLeft());
        row.put("datecollectedend", dates.getRight());

        // trim eventid: from collecting events
        row.put("collectioncode", StringUtils.removeStart(line.get("fieldNumber"), "eventID:"));

        // use auto-generated country if not overridden
        if (StringUtils.isEmpty(line.get("TW:DataAttribute:CollectingEvent:Country"))) {
            String country = line.get("country");
            // only include if country is recognized by antweb
            // I think it's easier to debug if we don't transform it into the valid country name here
            // 2026-11-10: also a country written with other capitals, accents or blanks than AntWeb's name (it was
            // dropped here and the specimen loaded as "country missing"). It is passed on as TaxonWorks wrote it;
            // the upload of the line stores AntWeb's name and lists it under "Country written with other capitals, accents or blanks" (recognized, nothing to fix).
            if (StringUtils.isNotEmpty(country)) {
                if (GeolocaleMgr.isCountryOrSpelling(country)) {
                    row.put("Country", line.get("country"));
                }
            }
        }

        // disabled until GeoBoundaries is added as a data source for TW, generated stateProvince is too inconsistent
        /*if (StringUtils.isEmpty(line.get("TW:DataAttribute:CollectingEvent:adm1"))) {
            String stateProvince = line.get("stateProvince");
            if (StringUtils.isNotEmpty(stateProvince)) {
                row.put("Adm1", stateProvince);
            }
        }*/

        // validate ADM data
        row.put("Adm2", setAdm2(
                line.get("TW:DataAttribute:CollectingEvent:Country"),
                line.get("TW:DataAttribute:CollectingEvent:adm1"),
                line.get("TW:DataAttribute:CollectingEvent:adm2"),
                line.get("country"),
                line.get("stateProvince"),
                line.get("county")));

        row.put("elevation", buildElevation(
                line.get("minimumElevationInMeters"),
                line.get("maximumElevationInMeters")));

        row.put("ownedby", setOwnedBy(line.get("institutionCode")));

        if (line.isMapped(PREVIOUS_IDENTIFICATIONS_IN)) {
            row.put(PREVIOUS_DETERMINATIONS_OUT, previousDeterminations(line.get(PREVIOUS_IDENTIFICATIONS_IN)));
        }

        return outputColumnOrder
                .stream()
                .map(row::get)
                .collect(Collectors.toList());
    }


}
