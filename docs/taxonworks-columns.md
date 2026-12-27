# The TaxonWorks export and AntWeb: all 93 columns

The export of the CAS project (Darwin Core archive, `data.tsv`) is loaded every night. This page says for every column where it goes, how it changes on the way, who sees it, and why a column is left out (docs/decisions.md D-678, D-684). The code keeps the same lists in `src/org/calacademy/antweb/upload/TaxonWorksColumns.java`; `tests/unit/test_taxonworks_columns_doc.py` fails when this page and the lists differ. A column that is added, renamed or read differently is changed in both.

"Records" is the number of the 270,143 records of the export of 24 December 2026 that have a value.

## What happens when a column changes

| What is found | What AntWeb does |
|---|---|
| A required column is missing | The upload stops and nothing changes. The administrators get an alert every night until it is back. |
| A record has no `catalogNumber` | The record is not loaded. The alert gives the number of such records and up to ten TaxonWorks collection object numbers. |
| An optional column is missing | The file is loaded. One alert to the administrators. |
| A column that is read had values and has none now | The file is loaded. One alert, with the number of the last file. |
| A new column | The file is loaded. One alert. |
| A column that was empty before | Nothing is said. |

An alert is given once, and again only when the fault had gone away and comes back. The numbers of the last file are kept beside it on the server (`taxonworksColumns.properties`).

## Columns that are read (50; optional: 2)

Search = the field of the advanced search. Download = the column of the specimen download (people who are logged in). API = the field of `/v4/specimens`.

| Column | Records | Goes to | Change on the way | Seen on the specimen page by | Search | Download | API |
|---|---:|---|---|---|---|---|---|
| `catalogNumber` | 270,136 | specimen.code | lower case; a record without it is not loaded and is named in the alert | everyone | Specimen code | SpecimenCode | specimenCode |
| `preparations` | 268,812 | specimen.medium | as written | everyone | Medium | Medium | medium |
| `country` | 266,819 | specimen.country | used only when CollectingEvent:Country is empty and AntWeb knows the country | everyone | Country | Country | country |
| `stateProvince` | 257,777 | none of its own | only helps to decide which adm2 to take | no | no | no | no |
| `county` | 25,404 | specimen.adm2 | used only when CollectingEvent:adm2 is empty and the country and adm1 agree | everyone | Adm2 | Adm2 | no |
| `eventDate` | 253,237 | specimen.datecollectedstart, datecollectedend | split at "/" into start and end | everyone | Date collected | DateCollectedStart, DateCollectedEnd | dateCollectedStart, dateCollectedEnd |
| `fieldNumber` | 270,065 | specimen.collectioncode | "eventID:" in front is taken off | everyone | Collection code | CollectionCode | collectionCode |
| `maximumElevationInMeters` | 2,001 | specimen.elevation | with the minimum ("100 - 250"); AntWeb keeps one number | everyone | Elevation | Elevation | minimumElevationInMeters |
| `minimumElevationInMeters` | 215,769 | specimen.elevation | with the maximum, if any | everyone | Elevation | Elevation | minimumElevationInMeters |
| `samplingProtocol` | 121,263 | specimen.method | as written | everyone | Method | Method | samplingMethod |
| `habitat` | 209,845 | specimen.habitat | as written | everyone | Habitat | Habitat | habitat |
| `verbatimLocality` | 262,141 | specimen.localityname | as written | everyone | Locality name | LocalityName | localityName |
| `identifiedBy` | 95,622 | specimen.determinedby | as written | everyone | no | DeterminedBy | determinedBy |
| `dateIdentified` | 135,807 | specimen.datedetermined | as a date; the text is kept too | everyone | no | DateDetermined | dateDetermined |
| `kingdom` | 270,138 | specimen.kingdom_name | as written | not shown on the page | no | no | kingdom |
| `phylum` | 270,138 | specimen.phylum_name | as written | not shown on the page | no | no | phylum |
| `class` | 270,138 | specimen.class_name | as written | not shown on the page | no | no | class |
| `order` | 270,126 | specimen.order_name | as written | not shown on the page | no | no | order |
| `family` | 269,742 | specimen.family | part of the name; AntCat decides for a known genus | everyone | Family | no | family |
| `subfamily` | 269,260 | specimen.subfamily | part of the name; AntCat decides for a known genus | everyone | Subfamily | Subfamily | subfamily |
| `genus` | 268,273 | specimen.genus | part of the name; the name as uploaded is kept when AntWeb files it under another | everyone | Genus | Genus | genus |
| `specificEpithet` | 194,055 | specimen.species | part of the name; when empty, the last word of otu_name (rank genus) | everyone | Species | Species | species |
| `infraspecificEpithet` | 3,504 | specimen.subspecies | part of the name | everyone | Species name | Species | subspecies |
| `taxonRank` | 270,138 | none of its own | says where the last word of otu_name goes (species or subspecies) | no | no | no | no |
| `previousIdentifications` (optional) | 4,531 | specimen.previous_determinations | as written, newest first | everyone (Name History) | no | no | no |
| `scientificNameAuthorship` (optional) | 268,323 | not stored | read only for a name of two or more species: the author and year say which one (D-693) | nobody | no | no | no |
| `typeStatus` | 25,703 | specimen.type_status | as written; wins over VerbatimTypeStatus | everyone | Type status | TypeStatus | type |
| `institutionCode` | 269,594 | specimen.ownedby | CAS is written CASC | everyone | Owned by | OwnedBy | ownedBy |
| `recordedBy` | 260,241 | specimen.collectedby | as written | everyone | Collected by | CollectedBy | collectedBy |
| `decimalLatitude` | 260,414 | specimen.decimal_latitude | as a number | everyone | on the map | LocLatitude | decimalLatitude |
| `decimalLongitude` | 260,414 | specimen.decimal_longitude | as a number | everyone | on the map | LocLongitude | decimalLongitude |
| `TW:DataAttribute:CollectionObject:DatePrepared` | 83,430 | the specimen's other fields (no column of its own) | as written | administrators | no | no | no |
| `TW:DataAttribute:CollectionObject:LifeStageSex` | 267,343 | specimen.life_stage, caste, subcaste | caste and subcaste are read from the text | everyone | Life stage, Caste | LifeStageSex | lifeStageSex, caste, subcaste |
| `TW:DataAttribute:CollectionObject:LocatedAt` | 25,904 | specimen.locatedat | as written | everyone | Located at | LocatedAt | locatedAt |
| `TW:DataAttribute:CollectionObject:MolProjectNotes` | 82,452 | specimen.dnaextractionnotes | as written | everyone | DNA notes | DNANotes | no |
| `TW:DataAttribute:CollectionObject:PreparedBy` | 108,304 | the specimen's other fields (no column of its own) | as written | administrators | no | no | no |
| `TW:DataAttribute:CollectionObject:SpeciesGroup` | 34,416 | specimen.speciesgroup | as written | not shown on the page | no | no | no |
| `TW:DataAttribute:CollectionObject:SpecimenNotes` | 103,667 | specimen.specimennotes | as written | everyone | Specimen notes | SpecimenNotes | specimenNotes |
| `TW:DataAttribute:CollectionObject:VerbatimTypeStatus` (optional) | 26,150 | specimen.type_status | only when typeStatus is empty and the text has exactly one of the agreed forms of a historical type label (D-664, D-704); beside a filled typeStatus too when the text says that the status requires review, or "original type series (role unresolved): <name>" (D-717); every other text is left out (D-504) | everyone | Type status | TypeStatus | type |
| `TW:DataAttribute:CollectingEvent:adm1` | 262,501 | specimen.adm1 | written as AntWeb's name of the state | everyone | Adm1 | Adm1 | adm1 |
| `TW:DataAttribute:CollectingEvent:adm2` | 48,731 | specimen.adm2 | as written | everyone | Adm2 | Adm2 | no |
| `TW:DataAttribute:CollectingEvent:BiogeographicRegion` | 269,569 | specimen.bioregion | only when AntWeb's own country and state give none; a difference stands in the upload report | everyone | Bioregion | Bioregion | bioregion |
| `TW:DataAttribute:CollectingEvent:CollectionNotes` | 20,049 | specimen.collectionnotes | as written | everyone | no | CollectionNotes | collectionNotes |
| `TW:DataAttribute:CollectingEvent:Country` | 269,448 | specimen.country | written as AntWeb's name of the country | everyone | Country | Country | country |
| `TW:DataAttribute:CollectingEvent:LocalityCode` | 260,400 | specimen.localitycode | as written | everyone | Locality code | LocalityCode | filter localityCode |
| `TW:DataAttribute:CollectingEvent:LocalityNotes` | 128,067 | specimen.localitynotes | as written | everyone | no | LocalityNotes | localityNotes |
| `TW:DataAttribute:CollectingEvent:Microhabitat` | 153,217 | specimen.microhabitat | as written | everyone | Microhabitat | Microhabitat | microhabitat |
| `TW:DataAttribute:CollectingEvent:VerbatimCoordinateUncertainty` | 43,381 | specimen.latlonmaxerror | as written | everyone | no | LatLonMaxError | latLonMaxError |
| `TW:Internal:otu_name` | 53,718 | part of the name | its last word, when specificEpithet is empty (morphospecies) | everyone | Species | Species | species |
| `TW:Internal:elevation_precision` | 434 | specimen.elevationmaxerror | as written | everyone | no | ElevationMaxError | no |
| `TW:Internal:collection_object_id` | 270,143 | the link to TaxonWorks | as written | people who are logged in | no | no | no |

## Columns that are not read (43)

A column of this list may disappear without an alert: nothing is lost.

| Column | Records | Why it is not read |
|---|---:|---|
| `id` | 270,143 | the same for every record, or a number of TaxonWorks' own |
| `basisOfRecord` | 270,143 | the same for every record, or a number of TaxonWorks' own |
| `occurrenceID` | 270,143 | the same for every record, or a number of TaxonWorks' own |
| `recordNumber` | 28 | AntWeb has no field for it (D-683) |
| `otherCatalogNumbers` | 264,226 | nearly always the specimen's own code again (264,196 of 264,226 on 24 December 2026); AntWeb has no field for it (D-683) |
| `individualCount` | 270,143 | the same for every record, or a number of TaxonWorks' own |
| `year` | 253,237 | eventDate is read |
| `month` | 153,082 | eventDate is read |
| `day` | 253,030 | eventDate is read |
| `startDayOfYear` | 253,030 | eventDate is read |
| `endDayOfYear` | 100,088 | eventDate is read |
| `verbatimElevation` | 217,969 | minimumElevationInMeters and maximumElevationInMeters are read; 1,940 records have a written elevation and no number (D-683) |
| `verbatimEventDate` | 15,796 | eventDate is read |
| `identifiedByID` | 23 | identifiedBy is read |
| `nomenclaturalCode` | 270,138 | the same for every record, or a number of TaxonWorks' own |
| `higherClassification` | 270,138 | made from the genus and species columns, or taken from AntCat |
| `tribe` | 255,660 | made from the genus and species columns, or taken from AntCat |
| `scientificName` | 270,138 | made from the genus and species columns, or taken from AntCat |
| `institutionID` | 259,429 | the same for every record, or a number of TaxonWorks' own |
| `recordedByID` | 11,039 | recordedBy is read |
| `verbatimCoordinates` | 261,080 | decimalLatitude, decimalLongitude and VerbatimCoordinateUncertainty are read |
| `verbatimLatitude` | 261,080 | decimalLatitude, decimalLongitude and VerbatimCoordinateUncertainty are read |
| `verbatimLongitude` | 261,080 | decimalLatitude, decimalLongitude and VerbatimCoordinateUncertainty are read |
| `footprintWKT` | 260,414 | decimalLatitude, decimalLongitude and VerbatimCoordinateUncertainty are read |
| `coordinateUncertaintyInMeters` | 41,788 | decimalLatitude, decimalLongitude and VerbatimCoordinateUncertainty are read |
| `geodeticDatum` | 651 | decimalLatitude, decimalLongitude and VerbatimCoordinateUncertainty are read |
| `georeferenceProtocol` | 261,091 | decimalLatitude, decimalLongitude and VerbatimCoordinateUncertainty are read |
| `georeferenceRemarks` | 260,414 | decimalLatitude, decimalLongitude and VerbatimCoordinateUncertainty are read |
| `georeferenceSources` | 260,414 | decimalLatitude, decimalLongitude and VerbatimCoordinateUncertainty are read |
| `georeferencedBy` | 267,289 | decimalLatitude, decimalLongitude and VerbatimCoordinateUncertainty are read |
| `georeferencedDate` | 235,394 | decimalLatitude, decimalLongitude and VerbatimCoordinateUncertainty are read |
| `occurrenceStatus` | 270,143 | the same for every record, or a number of TaxonWorks' own |
| `occurrenceRemarks` | 19 | AntWeb has no field for it (D-683) |
| `identificationRemarks` | 4 | AntWeb has no field for it (D-683) |
| `eventRemarks` | 32 | AntWeb has no field for it (D-683) |
| `verbatimLabel` | 1,572 | AntWeb has no field for it (D-683) |
| `TW:DataAttribute:CollectingEvent:MadagascarAntRegion` | 138,904 | AntWeb has no field for it |
| `TW:DataAttribute:CollectingEvent:MadagascarAntSubregion` | 137,744 | AntWeb has no field for it |
| `TW:DataAttribute:CollectingEvent:ProtectedArea` | 8,575 | AntWeb has no field for it |
| `TW:DataAttribute:CollectingEvent:VerbatimCollectionCode` | 269,159 | fieldNumber is read |
| `TW:Internal:collecting_event_id` | 270,139 | the same for every record, or a number of TaxonWorks' own |
| `TW:Internal:dwc_occurrence_id` | 270,143 | the same for every record, or a number of TaxonWorks' own |
