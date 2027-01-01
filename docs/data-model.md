# AntWeb data model

The tables of AntWeb's MySQL database `ant`: what each one holds, which code writes it, which code and pages read it,
which numbers on the site come from it, and whether it is still in use. Written from the code on master of
2026-10-21 (road map step 3). Brian Fisher's rule for this page: every number traceable to its source, so each
table names the code that writes it and the rows of [numbers.md](numbers.md) that show it.

**How the table list was made, and how sure it is.** The repository has no full schema dump. The list comes from
`tools/datamodel/list_tables.py`, which replays every `db/upgrade/<version>/*.sql` file in version order
(CREATE, ALTER, RENAME, DROP; also views), adds the tables the Java code creates itself (`CREATE TABLE IF NOT
EXISTS` in `src/`), and takes columns of the oldest tables (created before 2010, before the upgrade scripts) from
the test schemas in `test/` and `tests/`. It finds **70 tables and 7 views** (after the catch-up file of
2026-10-22, below; two of the tables are name patterns for dated copies the code makes). Production has 83
tables and 7 views (since 2026-10-23): the same, plus 13 dated backups (section 13). The 14 old unused tables and 1
old view it also had were archived and dropped on 2026-10-23 (section 13, "Dropped already"). The upgrade files are working notes
as much as scripts: some say they were never run, some mix pasted output with SQL, and some changes were made by
hand on the server. So the live database can differ, and where it is known to differ this page says so (for
example: on 2026-10-21 `museum.specimen_subfamily_dist_json` was smaller on staging than `db/upgrade/6.2`
creates it). To compare with the live schema, run on the production host, antweb-prod (how to log in:
[runbook.md](runbook.md); read-only):

```
F=/root/antweb/etc/db.properties
sed -n 's/^password=//p' "$F" | docker exec -i antweb_mysql_1 sh -c 'IFS= read -r p; MYSQL_PWD="$p" exec mysql -B -N -u "$1" ant -e "SELECT c.table_name, c.column_name, c.column_type, t.table_type FROM information_schema.columns c JOIN information_schema.tables t USING (table_schema, table_name) WHERE c.table_schema = DATABASE() ORDER BY c.table_name, c.ordinal_position"' sh "$(sed -n 's/^user=//p' "$F")" > /root/live-schema.tsv
python3 /root/antweb/tools/datamodel/list_tables.py --compare /root/live-schema.tsv
```

The password goes to MySQL on standard input, so it never appears on a command line. `--compare` lists tables and
views that exist only live or only in the repository, and column differences.

**The live snapshot.** The first such run, on production on 2026-10-22 (1,412 rows: 97 tables and 8 views), was
committed as `doc/schema/live-schema-2026-10-22.tsv`. On 2026-10-23 it was replaced by
[`doc/schema/live-schema-2026-10-23.tsv`](../doc/schema/live-schema-2026-10-23.tsv) (1,282 rows: 83 tables and 7
views): the same rows without the 14 old tables and 1 view dropped that day and with `upload.group_name`
varchar(100) (`db/upgrade/8.115/2026-10-23-drop-old-tables-widen-group-name.sql`; made from the 2026-10-22 file, and
checked against production after the drop: docs/runbook.md, "Drop the old unused tables"). Each file is: table, column,
type and table type, tab separated, no header, nothing else (no data, no keys, no defaults). It lives in `doc/`
(not `docs/`) because `doc/` is the folder the AntWeb container sees (`/antweb/deploy/doc`, read-only), so the
running site can read it. What it showed, and what was done:

- Tables production has that no file in the repository creates (made before the upgrade scripts, about 2010:
  `project`, `proj_taxon`, `image`, `ant_group`, `artist`, `copyright`, `group_image`, and 6 small old ones), columns
  added or widened by hand on the server, and changes of old upgrade files that were never run (for example
  `db/upgrade/6.16` drops `favorite_images`, `similar_species` and `groups_project`, which production still has).
  [`db/upgrade/8.115/2026-10-22-schema-catch-up.sql`](../db/upgrade/8.115/2026-10-22-schema-catch-up.sql) brings
  the repository's SQL to production: it creates those tables with production's columns, adds and retypes columns,
  drops four columns and twelve tables and views that only the repository had (none exists on production, none is
  read by the code). Every statement is guarded, so on production the file changes nothing; tested on 2026-10-22 on
  a local MySQL with a copy of production's structure (no change, also when run twice) and with a database built from
  the repository's SQL (after the file it matches the snapshot, except the allow-listed tables below).
- 27 tables and 1 view production had that the repository does not create: 13 dated backups from October 2026 and 14
  old tables and 1 view that nothing reads. The backups have sections in section 13 with drop dates; the 14 old
  tables and the view were archived to `/mnt/backup/archive/old_tables_20261023.sql.gz` and dropped on 2026-10-23
  (Brian's yes of 2026-10-22; section 13, "Dropped already").

**Keeping the repository and production the same.** Two checks use the snapshot:

1. CI: `list_tables.py --check` (below) also fails when the repository's SQL and the snapshot differ in any way
   not on its allow-list: tables whose names say they are dated backups (`_bak_`, `_backup_`, `_deleted_`, or a
   date at the end: `BACKUP_PATTERN`), and old unused tables and views not yet dropped (`LIVE_ONLY_UNUSED`, empty
   since 2026-10-23). So a
   new table or column needs its `db/upgrade` file (named `YYYY-MM-DD-...sql`) in the same pull request. A change in
   a file dated after the snapshot (a later day) counts as pending, also a drop, and so is a table the code creates itself (`CREATE TABLE IF NOT EXISTS` in `src/`): CI prints a notice, not
   an error. The order is: merge, run the
   file on staging and production, then refresh the snapshot (until then the daily check on production lists the
   change, which is expected).
2. Production, daily: the count check (`countCheck.do`, run after the nightly run) compares the live database's
   tables and columns with the snapshot (`SchemaCheck.java`) and lists every table or column added, removed or
   retyped since then, except dated backups (and so also a real table whose name ends in a date: name new tables
   without one). Read-only. Its summary goes to admin.log with the count check's; it sends no email (a possible
   follow-up: an admin alert when a change is found).

When production changes on purpose (an upgrade file run, a backup table dropped), refresh the snapshot: run the
command above on antweb-prod, copy `/root/live-schema.tsv` into the repository as
`doc/schema/live-schema-<date>.tsv` (the newest file is used; delete the old one in the same pull request), and
fix whatever `--check` then reports (usually: remove a dropped table from `LIVE_ONLY_UNUSED` and its section).

**Keeping this page complete.** CI (`.github/workflows/tests.yaml`, step "Data model doc has a section for every
table") runs `python3 tools/datamodel/list_tables.py --check`: it fails when a table or view that the repository's
SQL creates, or that the live snapshot has, has no section here (a heading of the form `### ` followed by the name in backticks), when a section names a table the SQL does not know or has dropped (a dropped table goes to "Dropped already" in
section 13), when a table has two sections, or when the SQL and the snapshot differ (above).
A new table therefore needs its `db/upgrade` file (or its `CREATE TABLE IF NOT EXISTS` in the code) and a section.
`python3 tools/datamodel/list_tables.py` prints every table with its columns and the file that created it.

Contents: [1. Overview](#1-overview) · [2. Every table and its status](#2-every-table-and-its-status) ·
[3. Names and specimens](#3-names-and-specimens) · [4. Places](#4-places) ·
[5. Species lists of places](#5-species-lists-of-places) · [6. Images](#6-images) ·
[7. Page text and history](#7-page-text-and-history) · [8. Uploads, name updates and jobs](#8-uploads-name-updates-and-jobs) ·
[9. Accounts, groups and security](#9-accounts-groups-and-security) · [10. Site operation](#10-site-operation) ·
[11. Reference tables loaded once](#11-reference-tables-loaded-once) · [12. Views](#12-views) ·
[13. Obsolete and backup tables](#13-obsolete-and-backup-tables) · [14. Findings](#14-findings)

## 1. Overview

AntWeb stores **specimens** (one row per pinned or alcohol specimen, keyed by its specimen code) and **names**
(the `taxon` table: AntWeb's copy of the AntCat catalog, replaced every morning, plus morphospecies and other names
curators upload). Each specimen is filed under one name (`specimen.taxon_name`) and belongs to the curator group
that uploaded it (`specimen.access_group` = `ant_group.id`). **Images** are photographs of specimens
(`image.image_of_id` = specimen code), one row per shot (head, profile, dorsal, ventral, label, field).

Everything else is about **places**, and each kind of place has its own table and its own species list:

| Place | Table (key) | Its species list (key) | How a specimen belongs to it |
|---|---|---|---|
| country, adm1 (state/province), region, subregion; islands are countries or adm1s with `is_island = 1` | `geolocale` (`id`; `georank` says which) | `geolocale_taxon` (`geolocale_id`, `taxon_name`) | `specimen.country`, `adm1`, `island_country` (an island that is its own country, Hawaii and Galapagos Islands: its name in `country` and in `island_country` since 2026-11-11, never its political parent's; flows/places.md); a region or subregion through its countries |
| project (curated regional lists such as Madagascar, plus `worldants`, `allantwebants`, `fossilants`) | `project` (`project_name`) | `proj_taxon` (`project_name`, `taxon_name`) | the specimens of the names on the list |
| museum (owning institution) | `museum` (`code`) | `museum_taxon` (`code`, `taxon_name`) | `specimen.museum`, set from `ownedby` by nightly set 3 |
| bioregion (Afrotropical, Malagasy, ...) | `bioregion` (`name`) | `bioregion_taxon` (`bioregion_name`, `taxon_name`) | `specimen.bioregion`, set at upload from the country (and adm1) |

The species-list tables are where most numbers on the site come from: each row is one name on one place's list, with
its counts (subfamilies, genera, species, specimens, images under it) and flags (endemic, introduced). The nightly
run rebuilds them from the specimens (sets 2 and 3), counts images (set 4), and writes the totals into the place
row (`PlaceTotals`, `PlaceImageCountDb`). The home page totals are one row of `statistics`. See
[flows/nightly.md](flows/nightly.md) for the order.

There are **no foreign keys** in the schema (none in any upgrade file): every link below is by value, mostly by
name strings. `taxon_name` is AntWeb's own lowercase key, the subfamily joined to the rest of the name (for
example `myrmicinaeadelomyrmex sc04` in `db/upgrade/6.7`); specimen codes are lowercase too (`casent0106322`). A
renamed or deleted name therefore leaves rows elsewhere pointing at nothing; the nightly run and `OrphansDb`
clean these up.

```mermaid
erDiagram
    ant_group ||--o{ login : "login.group_id"
    ant_group ||--o{ specimen : "specimen.access_group"
    ant_group ||--o{ upload : "upload.group_id"
    login ||--o{ upload : "upload.login_id"
    upload ||--o{ specimen : "specimen.upload_id"
    taxon ||--o{ specimen : "specimen.taxon_name"
    taxon ||--o{ taxon : "parent_taxon_name"
    taxon ||--o{ homonym : "same taxon_name, other author"
    specimen ||--o{ image : "image.image_of_id = code"
    specimen ||--o{ specimen_name_update : "code, access_group"
    image_upload ||--o{ image : "image.image_upload_id"
    geolocale ||--o{ geolocale : "parent (name)"
    geolocale ||--o{ geolocale_taxon : "geolocale_id"
    project ||--o{ proj_taxon : "project_name"
    museum ||--o{ museum_taxon : "code"
    bioregion ||--o{ bioregion_taxon : "bioregion_name = name"
    taxon ||--o{ geolocale_taxon : "taxon_name"
    taxon ||--o{ proj_taxon : "taxon_name"
    taxon ||--o{ museum_taxon : "taxon_name"
    taxon ||--o{ bioregion_taxon : "taxon_name"
    specimen }o--|| museum : "specimen.museum = code"
    specimen }o--|| bioregion : "specimen.bioregion = name"
    specimen }o--|| geolocale : "country, adm1 (names)"
    taxon ||--o{ description_edit : "taxon_name"
    geolocale ||--o{ place_image_count : "place_key"
    geolocale ||--o{ imaging_progress : "place_key (country)"
    taxon {
        varchar taxon_name "key"
        varchar taxarank
        varchar status
        varchar current_valid_name
        tinyint fossil
        int antcat_id
    }
    specimen {
        varchar code "key"
        varchar taxon_name
        int access_group
        varchar country
        varchar adm1
        varchar museum
        varchar bioregion
        varchar status
    }
    geolocale {
        int id
        varchar name
        varchar georank
        varchar parent
        int specimen_count
    }
    geolocale_taxon {
        int geolocale_id
        varchar taxon_name
        int specimen_count
        tinyint is_endemic
        varchar source
    }
```

## 2. Every table and its status

Status: **in use** (the code reads and writes it); **read only** (the code reads it, nothing writes it);
**admin query only** (only a saved query of the admin Query page, `query.do`, reads it); **unused**
(nothing in `src/`, `web/`, `api/` or `bin/` that runs reads or writes it); **backup** (a copy made before a change, never
read: candidate to drop); **run-time backup** (dated copies the code makes before a bulk change). The evidence for
unused and backup is a search of the code for SQL that names the table (2026-10-21). "(2021)" in a status means the table is known to have existed in production then: it is in the list of tables converted to InnoDB on 2021-04-08 (`db/upgrade/8.56/2021-04-08.sql`), the last full list of tables in the repository.

| Table | Section | Status |
|---|---|---|
| `specimen` | [3](#specimen) | in use |
| `taxon` | [3](#taxon) | in use |
| `homonym` | [3](#homonym) | in use |
| `replaced_homonym` | [3](#replaced_homonym) | in use (2026-12-30) |
| `status_act` | [3](#status_act) | in use (2026-12-30) |
| `taxon_prop` | [3](#taxon_prop) | in use |
| `geolocale` | [4](#geolocale) | in use |
| `project` | [4](#project) | in use |
| `museum` | [4](#museum) | in use |
| `bioregion` | [4](#bioregion) | in use |
| `statistics` | [4](#statistics) | in use |
| `geolocale_taxon` | [5](#geolocale_taxon) | in use |
| `proj_taxon` | [5](#proj_taxon) | in use |
| `museum_taxon` | [5](#museum_taxon) | in use |
| `bioregion_taxon` | [5](#bioregion_taxon) | in use |
| `geolocale_taxon_dispute` | [5](#geolocale_taxon_dispute) | in use |
| `geolocale_taxon_kept` | [5](#geolocale_taxon_kept) | in use (2026-12-31) |
| `morphospecies_recognized` | [5](#morphospecies_recognized) | in use (2027-01-01) |
| `proj_taxon_dispute` | [5](#proj_taxon_dispute) | in use |
| `geolocale_taxon_log`, `geolocale_taxon_log_detail` | [5](#geolocale_taxon_log) | in use |
| `proj_taxon_log`, `proj_taxon_log_detail` | [5](#proj_taxon_log) | in use |
| `taxon_set_parked` | [5](#taxon_set_parked) | in use (2026-10-19) |
| `place_genus_curation` | [5](#place_genus_curation) | in use (2026-11-02) |
| `place_specimen_name` | [5](#place_specimen_name) | in use (2026-11-02) |
| `place_update` | [4](#place_update) | in use (2026-11-16; report mode) |
| `list_removal_log` | [5](#list_removal_log) | in use (2026-11-03) |
| `image` | [6](#image) | in use |
| `group_image` | [6](#group_image) | in use |
| `image_upload`, `image_uploaded` | [6](#image_upload) | in use |
| `image_upload_refused` | [6](#image_upload_refused) | in use (2026-10-18) |
| `image_like` | [6](#image_like) | in use |
| `place_image_count` | [6](#place_image_count) | in use (2026-10-20) |
| `imaging_progress` | [6](#imaging_progress) | in use (2026-11-08) |
| `imaging_unimaged` | [6](#imaging_unimaged) | in use (2026-11-11) |
| `artist` | [6](#artist) | in use |
| `copyright` | [6](#copyright) | in use |
| `license` | [6](#license) | unused |
| `artist_group` | [6](#artist_group) | unused (2021) |
| `measurement` | [6](#measurement) | in use (API only, 2026-10-07) |
| `description_edit` | [7](#description_edit) | in use |
| `description_hist` | [7](#description_hist) | in use |
| `description_homonym` | [7](#description_homonym) | in use |
| `object_edit`, `object_hist` | [7](#object_edit) | in use |
| `event` | [7](#event) | in use |
| `upload` | [8](#upload) | in use |
| `upload_line` | [8](#upload_line) | in use |
| `worldants_upload` | [8](#worldants_upload) | in use |
| `specimen_name_update` | [8](#specimen_name_update) | in use (2026-10-20) |
| `antcat_spelling_history` | [8](#antcat_spelling_history) | with `spelling=report` or `apply` (2026-12-24) |
| `antcat_last_names` | [8](#antcat_last_names) | with `spelling=report` or `apply` (2026-12-24) |
| `specimen_name_decision` | [8](#specimen_name_decision) | with `spelling=report` or `apply` (2026-12-24) |
| `specimen_date_checked` | [8](#specimen_date_checked) | in use (2026-12-30) |
| `distribution_outlier` | [8](#distribution_outlier) | in use (2026-12-16) |
| `distribution_outlier_answer` | [8](#distribution_outlier_answer) | in use (2026-12-17) |
| `distribution_outlier_flagged` | [8](#distribution_outlier_flagged) | in use (2026-12-23) |
| `outlier_setting` | [8](#outlier_setting) | in use (2026-12-22) |
| `genus_concept_rule` | [8](#genus_concept_rule) | in use (2026-11-03) |
| `background_job` | [8](#background_job) | in use (2026-10-20) |
| `daily_update_step` | [8](#daily_update_step) | in use (2026-11-07) |
| `object_map` | [8](#object_map) | in use |
| `ant_group` | [9](#ant_group) | in use |
| `group_count` | [9](#group_count) | in use (2026-10-22) |
| `login` | [9](#login) | in use |
| `login_project`, `login_country` | [9](#login_project) | in use |
| `password_reset` | [9](#password_reset) | in use (2026-10-16) |
| `remember_token` | [9](#remember_token) | in use (2026-10-16) |
| `server` | [10](#server) | in use |
| `operation_lock` | [10](#operation_lock) | unused (candidate for removal) |
| `long_request` | [10](#long_request) | in use |
| `admin_alerts` | [10](#admin_alerts) | in use |
| `user_agent`, `user_agent_whitelist` | [10](#user_agent) | in use |
| `country` | [11](#country) | unused (its reader is never called) |
| `un_country` | [11](#un_country) | admin query only |
| `adm1` | [11](#adm1) | unused (its reader is never called) |
| `country_bioregion` | [11](#country_bioregion) | unused (2021) |
| `lookup` | [11](#lookup) | unused |
| `antwiki_taxon_country` | [11](#antwiki_taxon_country) | unused (reader never called) |
| `antwiki_valid_taxa`, `antwiki_fossil_taxa` | [11](#antwiki_valid_taxa) | unused (their admin queries were removed 2026-10-22) |
| `ancillary` | [11](#ancillary) | unused (its admin query was removed 2026-10-22) |
| `taxon_country` | [11](#taxon_country) | unused; dropped by `db/upgrade/6.16` but still on production (2026-10-22) |
| 7 views | [12](#12-views) | `api3_1_specimen`, `taxon_image` in use (API); the other 5 unused |
| `team_member` | [13](#team_member) | unused (2021) |
| `user_agentbak` | [13](#user_agentbak) | backup |
| 13 dated backups of October 2026 | [13](#13-obsolete-and-backup-tables) | backup, drop after the date given (production only, not in the repository's SQL) |
| 14 old tables and 1 view on production only | [13](#dropped-already) | dropped 2026-10-23 (archived) |
| `login_inactive_backup_*`, `description_sanitize_backup_*` | [13](#login_inactive_backup_) | run-time backup |

## 3. Names and specimens

### `specimen`

**Purpose.** One row per specimen record: a physical ant (or, for other families, insect) specimen in a collection,
as uploaded by its curator group. The center of the data model: every count of specimens on the site is a count of
these rows.

**Key.** `code`, the lowercase specimen code (e.g. `casent0106322`; primary key in `db/upgrade/4.59`). An upload
first deletes the group's specimens (`specimen.access_group`), then inserts the file's.

**Key columns.**

| Column | Meaning |
|---|---|
| `taxon_name` | the name the specimen is filed under (AntWeb key, see section 1); the current valid name when the upload or the nightly name update moved it |
| `original_taxon_name` | the name in the curator's file when it differs from `taxon_name` ("Uploaded As") |
| `status` | the status of `taxon_name` at upload: `valid`, `unrecognized`, `morphotaxon`, `indetermined`, `unidentifiable` (the five statuses counted on place pages, `PlaceImageCountDb.COUNTABLE`), or a non-valid AntCat status (`synonym`, `homonym`, ...; `Status.java`) |
| `subfamily`, `genus`, `species`, `subspecies`, `family`, `tribe`, `subgenus`, `speciesgroup`, `kingdom_name` ... `order_name` | the name parts as uploaded |
| `access_group`, `access_login`, `upload_id` | group, login and upload that loaded it (`ant_group.id`, `login.id`, `upload.upload_id`) |
| `country`, `adm1`, `adm2`, `island_country`, `region`, `subregion`, `bioregion` | place names; `region`, `subregion`, `island_country` and (if empty) `bioregion` are derived at upload from the `geolocale` row of the country (`SpecimenUploadParse`). `island_country`: the name of the flagged island (`geolocale.is_island`) the specimen is from, else null; since 2026-11-11 (Brian Fisher: an oceanic island is its own country) `country` holds the same name, before that the political parent (United States for Hawaii). The column stays as the marker of an island's specimen; the one-time move of the stored specimens: `tools/place/island_countries.py` (tables `island_countries_backup_*`) |
| `museum` | museum code, set by nightly set 3 where the code is a whole word of `ownedby` (`MuseumDb.specimenMuseumDml`, `ownedByPattern`) |
| `ownedby`, `locatedat`, `collectedby`, `determinedby`, `collectioncode`, `localitycode`, `localityname` | as uploaded |
| `localitycode`, `collectioncode` (detail) | spaces, `%`, `#` and apostrophes removed; stored as written since 2026-10-22 (locality codes were URL-encoded before: `docs/flows/specimen-upload.md` 3b) |
| `decimal_latitude`, `decimal_longitude` (float, decimal degrees), `latlonmaxerror` (text), `elevation` (int, metres), `elevationmaxerror` | coordinates and elevation as uploaded |
| `datecollectedstart`, `datecollectedend`, `datedetermined` | dates as normalised strings (varchar(20)); the `...str` columns keep the text as uploaded |
| `caste`, `subcaste`, `life_stage`, `medium`, `type_status`, `habitat`, `microhabitat`, `method` | as uploaded; `caste` is also recomputed from `life_stage` (`SpecimenDb.updateCaste`) |
| `is_introduced`, `is_endemic` | flags (0/1) |
| `image_count` | number of images of this specimen, nightly set 4 (`ImageCountDb.countSpecimenImages`) |
| `previous_determinations` | earlier identifications, newest first, separated by ` \| ` (TaxonWorks upload; `db/upgrade/8.110`) |
| `adm1_verbatim` | the state the curator uploaded, kept when the coordinates give another one (Places from coordinates, decided 2026-11-16: the derived state goes into `adm1`); empty until the apply mode of the daily place step (`db/upgrade/9.4.0/2026-11-16-place-update.sql`) |
| `taxonworks_co_id` | TaxonWorks collection object id (CAS nightly upload) |
| `flag`, `issue` | upload checks (red flag and its reason); the answer "wrong" on `possibleOutliers.do` (`OutlierReviewDb.flagWrong`, only on a specimen that has no flag and no issue yet; set again after each upload of the group, `OutlierReviewDb.reapplyWrong`, until the name or place is corrected or the answer is reopened; which specimens: [`distribution_outlier_flagged`](#distribution_outlier_flagged)) |
| `other` | every uploaded column AntWeb has no column for (longtext) |
| `line_num`, `backup_file_name` | where the row came from in the uploaded file |

**Written by.** The specimen upload: `AntwebUpload.saveSpecimen` after `SpecimenUploadDb.deleteSpecimens`
(curator file upload, `upload.do?action=specimenUpload`, and the nightly CAS TaxonWorks upload in set 1; see
[flows/specimen-upload.md](flows/specimen-upload.md)). The nightly name update (`SpecimenNameUpdate`, set 1)
changes `taxon_name` and `original_taxon_name`. Set 3: `museum` (`MuseumDb.populateSpecimenMuseum`). Set 4:
`image_count`. `SpecimenDb.updateCaste`, `updateSpecimenStatus`, `updateSpecimenLocalityCode`,
`updateParsedDates` (admin data jobs, `utilData.do`).

**Read by.** Nearly everything: specimen, collection and locality pages, taxon pages (`Species.setChildren`,
`Taxon`), maps (`Map`), searches (`AdvancedSearch`, `GenericSearch`), downloads, the place counts
(`PlaceTotals`, `PlaceImageCountDb`, `GeolocaleTaxonDb.generateGeolocaleTaxaFromSpecimens`, `MuseumDb`,
`BioregionDb`), `CountCheck` and `CountInvariants`, the API (`/specimens`, `/geoSpecimens` through the view
[`api3_1_specimen`](#api3_1_specimen)).

**Numbers.** [numbers.md](numbers.md#2-inventory) #2, #4 (through `statistics`), #26 and #74 (Specimens of a place),
#35 (Specimens per Subfamily pie), #40, #43, #50 to #53 (habitat, microhabitat, method), #63, #64 to #72, #100.

**Indexes and the place queries** (2026-11-09). Each place reads its specimens by one condition, which must be able to
use an index (production 2026-11-09: an adm1 read by `adm1 = X` alone used none, and the nightly Place list totals
walked every ant specimen per state, 4 hours). Production's indexes: `PRIMARY` (`code`), `code_type` (`code`,
`type_status`), `col_code_idx` (`collectioncode`), `col_museum_idx` (`museum`), `country_adm1_idx` (`country`, `adm1`),
`county_idx` (`adm2`), `created`, `genus_species_idx` (`genus`, `species`), `loc_code_idx` (`localitycode`),
`specimen_taxon_name` (`taxon_name`), `subfamily`. Since then: `island_country_idx` (`island_country`) and `bioregion_idx`
(`bioregion`), both on production by 2026-12-31, and `adm1_idx` (`adm1`, 2026-12-31).

| Place | Condition | Index |
|---|---|---|
| adm1 | `country = <its parent> and adm1 = <its name>` (B26, fixed 2026-11-09; `Geolocale.adm1Criteria`) | `country_adm1_idx` |
| country | `country = X`, then `island_country = X and not (country <=> X)` (`PlaceTaxonNotes.placeSpecimenParts`; some queries still `country = X or island_country = X`) | `country_adm1_idx`; the second part `island_country_idx` (to add) |
| island | `island_country = X` (the same specimens as `country = X` once the stored specimens are moved, 2026-11-11) | `island_country_idx` (to add) |
| museum | `museum = X` | `col_museum_idx` |
| bioregion | `bioregion = X` | `bioregion_idx` (to add) |
| region, subregion | the specimens of their countries (`Geolocale.regionSpecimensSql`) | as countries |
| project | the names on its list (`proj_taxon`) | `specimen_taxon_name` |

`island_country_idx` and `bioregion_idx` are added online by `db/upgrade/9.3.1/2026-11-09-specimen-place-indexes.sql`
(ALGORITHM=INPLACE, LOCK=NONE; production at a quiet time; rollback in the file). Until then those reads scan the table.
Test: `home.PlaceViewTotalDbTest` (EXPLAIN on the test database: the adm1 and country queries can use `country_adm1_idx`).

**The box of place names of Advanced Search** (2026-12-31, decision D-763) searches a name in four columns at once:
`country`, `island_country`, `adm1`, `adm2` (`AdvancedSearch.placesCondition`). MySQL answers that from indexes only
when each column starts an index; `adm1` did not (it is the second column of `country_adm1_idx`), so every query of
such a search read the whole table (1.7 s each on production, 29 s for one View images page). `adm1_idx` (`adm1`)
was added online on staging and production on 2026-12-31; record and rollback:
`db/upgrade/9.6.0/2026-12-31-specimen-adm1-index.sql`. Test: `search.PlacesBoxIndexDbTest` (without the index the
plan is a full read, with it an index merge of the four indexes). A new condition that joins several place columns
with OR needs an index that starts with each of them. Nothing checks that a server still has these indexes: the
test makes its own, and the schema check compares columns only.

**Status.** In use.

### `taxon`

**Purpose.** Every name AntWeb knows: AntWeb's copy of the AntCat catalog (rows with `antcat = 1`, deleted and
loaded again every morning by nightly set 1), plus names AntCat does not have that came with specimen uploads or
species lists (morphospecies such as `sp. ma01`, indeterminate names, placeholders AntWeb makes to keep the
hierarchy complete).

**Key.** `taxon_name` (AntWeb's key, section 1).

**Key columns.**

| Column | Meaning |
|---|---|
| `taxarank` | `family`, `subfamily`, `tribe`, `genus`, `subgenus`, `species`, `subspecies` (`Rank.java`) |
| `status` | `valid`, `synonym`, `homonym`, `unavailable`, `unidentifiable`, `original combination`, `obsolete combination`, `obsolete classification`, `collective group name`, `excluded from formicidae`, `unavailable misspelling`, `unavailable uncategorized` (AntCat), or AntWeb's own `unrecognized`, `morphotaxon`, `indetermined` (`Status.java`) |
| `current_valid_name`, `current_valid_rank`, `current_valid_parent` | for a non-valid name, the valid name AntCat points to |
| `antcat` (1 = from AntCat), `antcat_id` | AntCat's taxon id (https://www.antcat.org/catalog/ANTCAT_ID) |
| `fossil` | 1 = fossil |
| `parent_taxon_name`, `parent`, `family` ... `subspecies` | the hierarchy and the name parts |
| `author_date`, `author_date_html`, `authors`, `year`, `available`, `original_combination`, `was_original_combination` | nomenclature from AntCat |
| `source`, `insert_method` | which load made the row (e.g. a species list file, `addMissingGenus`, `homononymMirroringTaxon`) |
| `access_group` | the group whose upload made a non-AntCat name |
| `image_count` | images of the taxon's specimens and of the taxa under it, set 4 (`ImageCountDb.updateTaxonImageCount`) |
| `subfamily_count`, `genus_count`, `species_count`, `specimen_count` | what the API's `/taxa` returns: copied at the end of each nightly run from the name's Global row (`proj_taxon`, project `allantwebants`; 0 without one) by `TaxonApiCountDb` (since 2026-10-26; no code wrote them before, finding B11) |
| `type` | 1 = a species (not a morphospecies) with at least one specimen with a type status, set 3 (`TaxonDb.crawlForType`) |
| `chart_color` | the subfamily's colour in pie charts, set 1 (`TaxonDb.setSubfamilyChartColor`) |
| `bioregion`, `country` | AntCat's distribution text, as exported |

**Written by.** Set 1, AntCat import (`SpeciesListUploader.worldantsFetchAndReload`, `SpeciesListUploadDb.prepareDatabase`
deletes `antcat = 1` rows; see [flows/antcat-to-antweb.md](flows/antcat-to-antweb.md) section 3). Specimen uploads
add names (`SpecimenUploadProcess.processLine`, `UploadDb.insertGenus`, `insertSubfamily`) and delete orphans
(`SpecimenUploadDb.deleteTaxonOrphans`). Set 2 deletes species and genera without specimens or AntCat source
(`TaxonDb.deleteSpeciesWithoutSpecimenOrAntcatSource`). Set 1, after the name update: the parent of every counted ant
species and subspecies identified to genus is set to its genus row where that row exists; no genus row is ever made,
names whose genus row is missing are reported (`TaxonParentDb.repair`, B36 in [numbers.md](numbers.md)). Admin tools: `TaxonDb.renameTaxon`, `combineTaxa`,
`deleteTaxon`, `OrphansDb`.

**Read by.** Every taxon page and list (cached in memory by `TaxonMgr`), all place counts (they join list rows to
`taxon` for rank, status and family), the API `/taxa` (`api.py`, class with `__tablename__ = 'taxon'`).

**Numbers.** #1, #3 (through `statistics`), #6 (`TaxonMgr.getValidSpeciesCount`), #11 and #12 (Global Data), #54,
#56, #61, #103, #104.

**Status.** In use. Note: the API maps `subfamily_count`, `genus_count`, `species_count`, `specimen_count` of this
table (#103, "taxon columns that no current code writes"); `db/upgrade/4.150/2013-06-19.sql` adds and then drops
them, but production has them (snapshot of 2026-10-22; `db/upgrade/8.115` records them). Nothing in the code writes
them, so the API shows whatever values they last got.

### `homonym`

**Purpose.** AntCat names that are homonyms of a name in `taxon` (the same `taxon_name` string for a different
taxon, e.g. a junior homonym with another author). `taxon` can hold only one row per name string; the others are
kept here.

**Key columns.** As `taxon` (the table was created from it, `db/upgrade/5.15`), plus count columns.

**Written by.** Set 1 AntCat import (`SpeciesListUploadDb.prepareDatabase` deletes `antcat = 1` rows; the import
inserts them), `WorldantsUploadDb.deleteHomonymsWithoutTaxa`, `TaxonDb.fixHtmlAuthorDates`.

**Read by.** Homonym pages (`Homonym`, `description.do` for a homonym), `HomonymDb`, the upload's name rule
(`CurrentValidNameRule`, `SharedNames.fromHomonymTable`), admin queries.

**Numbers.** None directly.

**Status.** In use.

### `replaced_homonym`

**Purpose.** The homonyms of AntCat that another name replaced, with that name (D-756, 2026-12-30): the page of the
current name says where the history under the replaced name is ("For the history of this species under the replaced
name Anoplolepis longipes (Jerdon, 1851), see AntCat"), and a homonym AntWeb has no page for answers "X is a homonym,
replaced by Y". Unlike `homonym`, it holds every such homonym, also one whose spelling no name in `taxon` shares.

**Key columns.** `antcat_id` (key; of the homonym), `name`, `author_date`, `current_taxon_name` (`taxon.taxon_name` of
the replacing name), `current_name`, `has_history` (1: the homonym was in use as a name; only then the line is shown).

**Written by.** Set 1 AntCat import (`upload.ReplacedHomonyms.Collector.store`, called by `SpeciesListUpload`): rewritten
whole when the export's rows of status homonym were read; left as it is otherwise. Created when the
site starts (`LoginMgr`, `ReplacedHomonyms.ensureSchema`); `db/upgrade/9.6.0/2026-12-30-replaced-homonym.sql` records it.

**Read by.** `home.TaxonDb` (the line of a valid species or subspecies page), `util.NotFound.taxon(name, connection)`.

**Status.** In use (2026-12-30).

### `status_act`

**Purpose.** The published treatment that supports a name's current taxonomic status, AntCat's phrase (D-766, 2026-12-30): "Synonym of Iridomyrmex anceps
(Roger, 1863) in Heterick & Shattuck, 2011: 40 PDF", with links to the reference and the PDF. Shown in the note at the
top of the page of an old name, and under the type status of a type specimen of that name.

**Key columns.** `antcat_id` (key; of the name), `act_html` (safe HTML). A name without a clear act has no row.

**Written by.** Set 1 AntCat import (`upload.StatusAct.Collector.store`, called by `SpeciesListUpload`), from the export's
column `status act html`: rewritten whole when filled cells were read, emptied when the export has no such column.
Created when the site starts (`LoginMgr`, `StatusAct.ensureSchema`); `db/upgrade/9.6.0/2026-12-30-status-act.sql` records it.

**Read by.** `StatusAct.of`: `home.TaxonDb.getFullTaxon`, `SpecimenAction`, `BigMapAction`.

**Status.** In use (2026-12-30).

### `taxon_prop`

**Purpose.** Properties of a taxon chosen by curators: the default specimen whose images represent the taxon
(`prop` ending in `Specimen`), the bioregion map and the introduced-species map.

**Key columns.** `taxon_name`, `prop` (property name), `value`, `login_id` (who set it), `created`.

**Written by.** `ImagePickDb.setDefaultSpecimen` (`defaultSpecimen.do`), `TaxonPropDb.updateMapProp`
(Bioregion and Introduced Map managers), set 5 `TaxonPropDb.deleteConflictedDefaultImages`, `OrphansDb.deleteTaxon`.

**Read by.** Taxon pages (default images), `BioregionMapMgrAction`, `IntroducedMapMgrAction`, `TaxonPropMgr`.

**Numbers.** None.

**Status.** In use.

## 4. Places

### `geolocale`

**Purpose.** Countries, first-level divisions (adm1: states, provinces, regions of Madagascar), UN regions and
subregions: the geographic places of the site (`country.do`, `adm1.do`, `region.do`, `subregion.do`, and the island
pages).

**Key.** `id`. `name` is unique within its parent.

**Key columns.**

| Column | Meaning |
|---|---|
| `georank` | `region`, `subregion`, `country`, `adm1` (`adm2` exists in `Georank.java`) |
| `parent` | name of the place above (a country's subregion, an adm1's country) |
| `region`, `subregion` | the UN region and subregion of a country |
| `is_valid` | 1 = a real current place (0 = an alias or misspelling; `valid_name` then names the valid place) |
| `is_live` | 1 = shown on the site |
| `is_island` | 1 = an island that is its own country in AntWeb (Hawaii, Galapagos Islands; Brian Fisher, 2026-11-11): page `island.do`, specimens matched by `specimen.island_country`, stored with `specimen.country` = its name. `country` on such a row names its political parent, for reference and for the line on the parent's page only |
| `is_un` | 1 = a UN member country |
| `is_use_children`, `is_use_parent_region` | how a country's map and region are chosen |
| `bioregion`, `alt_bioregion` | the bioregion of the place (used at upload to set `specimen.bioregion`) |
| `iso3code`, `isocode` | ISO 3166 codes |
| `centroid`, `bounding_box` (and `_fixed`, a manual override), `extent`, `coords`, `map` | map data |
| `source`, `rev` | where the place came from (`Geonames`, `Flickr`, ...), revision |
| `subfamily_count`, `genus_count`, `species_count`, `valid_species_count` | counted from the place's list (`PlaceTotals.writeListedCounts`, set 2) |
| `specimen_count` | Specimens: the specimens of the species and subspecies rows of the list, counted status, ants only (set 2) |
| `endemic_species_count`, `introduced_species_count` | rows flagged on the list |
| `image_count`, `imaged_specimen_count` | all image files; specimens with an image of the ant, set 4 (`PlaceImageCountDb`) |
| `taxon_subfamily_dist_json`, `specimen_subfamily_dist_json` | the two pie charts (JSON, varchar(5000) per `db/upgrade/6.3`), written by `PlaceTotals.writePies` |
| `chart_color` | the place's colour in the pies of a list of places |
| `admin_notes` | notes for admins |
| `specimen_local_count` | not named in any SQL of the code (see section 14) |

**Written by.** The Geolocale manager (`editGeolocale.do`: `GeolocaleDb.createGeolocale`, `updateGeolocale`,
`deleteGeolocale`; see [guides/manager-tools.md](guides/manager-tools.md)); a country's rename to its current name
(`tools/place/country_rename.py`, 2026-11-10: the row keeps its id, the old name stays as a not-valid row, and the
name is carried to every table that keeps it; [runbook.md](runbook.md), "Renaming a country"); specimen uploads add adm1s
(`GeolocaleDb.addAdm1FromSpecimenData`); set 2 (`GeolocaleDb.updateCounts`, `PlaceTotals`); set 4
(`PlaceImageCountDb.updateAll`); the Recalculate button of a place page (`updatePlace`); `updateColor`.

**Read by.** All place pages and lists of places (cached by `GeolocaleMgr`), the upload (country and adm1 checks),
the API `/geolocales`, `CountCheck`, `CountInvariants`.

**Numbers.** #20 to #37 (place pages), #73 to #77 (lists of places), #108 to #111 (API).

**Status.** In use.

### `project`

**Purpose.** Projects: curated species lists with their own page, most of them regional (e.g. Madagascar,
Bay Area), plus the site-wide lists `worldants` (every AntCat name), `allantwebants` (every name with a specimen,
the Global column) and `fossilants`.

**Key.** `project_name`.

**Key columns.** `project_title`, `root`, `scope` (`PROJECT` or `GLOBAL`), `is_live`, `species_list_mappable`,
`display_key`, `source`, `specimenimage1` to `3` and `authorimage` (page images), `coords`, the same count and pie
columns as `geolocale`.

**Written by.** The Project manager (`ProjectDb.save`, `update`), set 3 (`ProjectDb.updateCounts`, `PlaceTotals`),
set 4 (`PlaceImageCountDb`), `SpeciesListUploadDb.updateProjectUploadDate`.

**Read by.** Project pages and lists (cached by `ProjectMgr`), `CountCheck`, `CountInvariants`.

**Numbers.** #20 to #37, #73 to #77.

**Status.** In use. The `project` table has no CREATE in the repository (it predates the upgrade scripts).

### `museum`

**Purpose.** Institutions that own specimens (CASC, MCZC, ...): the museum pages.

**Key.** `code` (the institution code that appears in `specimen.ownedby`).

**Key columns.** `name`, `title`, `active`, and the count and pie columns as `geolocale`.

**Written by.** The Museum manager (`MuseumDb.saveMuseum`, `deleteByCode`), set 3 (`MuseumDb.populate`,
`PlaceTotals`), set 4 (`PlaceImageCountDb`), and after each specimen upload (`SpecimenUpload.importSpecimens`).

**Read by.** Museum pages (`museum.do`, `museums.do`), `CountInvariants`.

**Numbers.** #18, #19 (statsPage Museum Data, through `museum_taxon`), #20 to #37, #73 to #77.

**Status.** In use. **Live schema differs:** `db/upgrade/6.2` creates the two pie columns as varchar(10000); on
staging they are smaller (evidently varchar(1000), commit d5520415 of 2026-10-21, after an upload rolled back with
"Data too long for column specimen_subfamily_dist_json"). The code now fits the JSON to the column's size; the
optional `db/upgrade/8.114/2026-10-21-museum-chart-columns.sql` widens them to varchar(5000) like the other places.

### `bioregion`

**Purpose.** The biogeographic regions (Afrotropical, Malagasy, Neotropical, ...): the bioregion pages.

**Key.** `name`.

**Key columns.** `title`, `description`, `extent`, `locality`, and the count and pie columns as `geolocale`.

**Written by.** Set 3 (`BioregionDb.populate`, `calcEndemic`, `calcIntroduced`, `PlaceTotals`), set 4
(`PlaceImageCountDb`), `updateColor`.

**Read by.** Bioregion pages, the API `/bioregions`, `CountInvariants`.

**Numbers.** #17 (statsPage, through `bioregion_taxon`), #20 to #37, #73 to #77, #114, #115.

**Status.** In use.

### `statistics`

**Purpose.** Site totals over time: one row each time they are computed. The home page and `statsPage.do` show the
latest row; the admin page `statistics.do` shows the history.

**Key columns.** `id`, `created`, `action` (what triggered it), `login_id`, `exec_time`, and the totals:
`specimens`, `specimens_imaged`, `total_images`, `species_imaged`, `valid_species_imaged`, `extant_taxa`,
`total_taxa`, `proj_taxa`, `geolocale_taxa`, `geolocale_taxa_endemic`, `geolocale_taxa_introduced`,
`bioregion_taxa`, `museum_taxa`; since 2026-11-06 the home page numbers (`StatisticsDb.HOME_COLUMNS`, added by
`ensureHomeColumns`, null in older rows): `living_species`, `fossil_species`, `living_species_specimens`,
`living_species_imaged`, `fossil_species_imaged`, `living_subspecies`, `morphospecies`, `morphospecies_imaged`.

**Written by.** `StatisticsDb.populateStatistics`: after each specimen upload (`UploadAction`) and, since
2026-10-21, every night in set 4 (`UtilDataAction`).

**Read by.** `AntwebMgr.populateStats` (home page, `genInc/statistics.jsp`), `StatisticsAction` (`statistics.do`),
`CountInvariants` (check `home`), `ImagingProgressDb.trend` (the trend of `imagingProgress.do`: the last row of each
day since 2026-10-28).

**Numbers.** #1 to #5, #7 to #10, #97, #128.

**Status.** In use.

### `place_update`

**Purpose.** What the coordinates say a specimen's country and state should be, per daily run (Places from
coordinates, decided by Brian Fisher 2026-11-16: the coordinates decide; one week of reports first). Until the apply
mode exists every row is a proposal (mode `report`); from then on the step writes the proposal into `specimen` and marks
the row `applied = 1`.

**Key.** `id`; indexes on (`run_date`, `upload_group`) and `code`.

**Key columns.** `run_date`, `mode` (report, apply), `code` (specimen.code), `upload_group` (ant_group.name), `field`
(country or adm1), `stored_value` (not `stored`: a reserved word in MySQL), `proposed` (AntWeb's valid name), `basis`, `flag` (another state within the stated
error), `note`, `applied`.

**Written by.** `tools/place/place_daily.py` (host cron `tools/place/antweb-place-daily.cron`, 09:10 Pacific, after
the daily update): it runs `tools/place/place_corrections.py` (read-only) for every group and loads its
`corrections.csv`; one transaction replaces the same day's rows; runs older than 60 days are deleted. Created by
`db/upgrade/9.4.0/2026-11-16-place-update.sql`.

**Read by.** Admins in MySQL for now (the report by collection); a page follows with the apply mode.

**Status.** In use (report mode).

## 5. Species lists of places

The four list tables have the same shape: one row per name on one place's list, with counts of what is under that
name at that place (`subfamily_count`, `genus_count`, `species_count`, `specimen_count`, `image_count`), and
`source` (where the row came from: `specimen`, `antcat`, `curator`, `speciesListTool`, `worldants`, ...).
`bin/taxonSetBackup.sh` dumps all four weekly to `/mnt/antweb/web/bak/taxonSets/`.

### `geolocale_taxon`

**Purpose.** The species list of each country, adm1, region and subregion.

**Key.** (`geolocale_id`, `taxon_name`), unique (`db/upgrade/7.9`).

**Key columns.** The counts above; `is_endemic`, `is_introduced` (0/1); `source`; `rev`; `insert_method`;
`created`, `modified`; `specimen_local_count` (not named in any SQL of the code).

**Written by.** Set 2: `GeolocaleTaxonDb.generateGeolocaleTaxaFromSpecimens` (deletes and re-inserts the
specimen-derived rows: valid names, and since 2026-10-29 the genus rows of specimens of the other counted statuses), `GeolocaleTaxonCountDb.childrenCountCrawl`, `calcEndemic`; set 1: AntCat rows
(`SpeciesListUploadDb.prepareDatabase`); set 3: names moved to the current valid name
(`TaxonSetDb.updateTaxonSetTaxonNames`); set 4: `image_count`; curators' species list tool (`SpeciesListDb`,
`GeolocaleTaxonDb.insertItem`, `deleteItem`).

**Read by.** Country, adm1, region and subregion taxon lists and pages, endemic and introduced pages
(`EndemicAction`, `IntroducedAction`), `PlaceTotals`, `CountCheck`, `CountInvariants`, the API `/geolocaleTaxa`,
`/unimagedGeolocaleTaxa`.

**Numbers.** #20 to #25, #34, #40 to #42, #44, #48, #78, #79, #112, #113, #117, #118.

**Status.** In use.

### `proj_taxon`

**Purpose.** The species list of each project, including the three site-wide lists (`worldants`, `allantwebants`,
`fossilants`, see [`project`](#project)).

**Key.** (`project_name`, `taxon_name`).

**Key columns.** The counts above; `is_endemic`; `source`; `rev`; `created`.

**Written by.** Set 1 (`worldants` replaced, `allantwebants` regenerated: `ProjTaxonDb.regenerateAllAntweb`, every
counted name, a genus only with a species row or a specimen, the rule of 2026-11-02), every
specimen upload (`allantwebants`), set 3 (`ProjTaxonCountDb.curatedProjectsCountCrawl`, names moved), set 4
(`image_count`), set 2 (`ProjTaxonDb.cleanupLists`: `cleanupSpeciesListProxyRecords`, `verifyProjTaxon`, before any
project list is counted; set 5 until 2026-11-12), curators' species list tool and
species list upload (`ProjTaxonDb.insertItem`, `delete`).

**Read by.** Project pages and lists, the Global column of every taxon list (`allantwebants`), `Project` counts,
`PlaceTotals`, `CountInvariants`, admin queries.

**Numbers.** #20 to #22, #26, #34, #35, #40 to #44, #48.

**Status.** In use. No CREATE in the repository (predates the upgrade scripts).

### `museum_taxon`

**Purpose.** The species list of each museum: the names of its specimens and their higher taxa.

**Key.** (`code`, `taxon_name`).

**Written by.** Set 3 (`MuseumDb.populate`: delete the museum's rows, `insertSpecies`, `insertTaxon`,
`populateHigherTaxa`, counts), set 4 (`image_count`), `OrphansDb.deleteTaxon`.

**Read by.** Museum taxon lists, `StatisticsDb` (statsPage Museum Data), `MuseumTaxonDb.getStatisticsByMuseum`,
`PlaceTotals`.

**Numbers.** #18, #19, #20 to #22, #40 to #42, #44.

**Status.** In use.

### `bioregion_taxon`

**Purpose.** The species list of each bioregion.

**Key.** (`bioregion_name`, `taxon_name`).

**Key columns.** The counts above; `is_endemic`, `is_introduced`; `source`; `insert_method`.

**Written by.** Set 1 (AntCat bioregion rows), set 3 (`BioregionDb.populate`, `BioregionTaxonDb.insertSpecies`,
`insertTaxon`, `calcEndemic`), set 4 (`image_count`), `OrphansDb.deleteTaxon`.

**Read by.** Bioregion taxon lists, endemic and introduced pages, `StatisticsDb` (statsPage Bioregion Data), the API
`/bioregionTaxa`.

**Numbers.** #17, #20 to #25, #40 to #42, #44, #78, #79, #116, #118.

**Status.** In use.

### `geolocale_taxon_dispute`

**Purpose.** Names a curator removed from a country's or adm1's list although specimens put them there: the nightly
rebuild (set 2) removes them again (`generateGeolocaleTaxaFromSpecimens`).

**Key columns.** `geolocale_id`, `taxon_name`, `source`, `rev`, `curator_id`, `created`, `reason` (since 2026-11-03,
nullable varchar(255): the curator's "Reason for removing (shown with the name)" in the Species List Tool, optional;
`TaxonSetLogDb.insertDispute(taxonSet, reason)`; added at startup by `ListRemovalLog.ensureSchema`, record
`db/upgrade/8.115/2026-11-03-list-removal-log.sql`).

**Written by.** `GeolocaleTaxonLogDb.insertDispute`, `removeDispute` (curators' species list tool, `SpeciesListDb`).

**Read by.** `GeolocaleTaxonLogDb.getDispute(s)`, set 2, admin query; the view All specimen names, which shows the
removed names collected in the place, marked "removed from the list by <curator> (<date>): <reason>"
(`ListView.loadRemovals`, Brian Fisher 2026-11-03: transparency).

**Numbers.** Indirectly #20 to #26 (rows it removes are not counted).

**Status.** In use.

### `geolocale_taxon_kept`

A curator's entry on the list of a place, kept when a specimen's or AntCat's row replaces its source (decision D-759;
class `home.CuratorEntryKept`). `geolocale_taxon` has one row for a name on a place's list, with one source, and the
rows from specimens are deleted and rebuilt by every daily update; without this table a curator's entry of a valid
species went with its specimen.

| Column | Type | Meaning |
|---|---|---|
| `geolocale_id` | int | the place (key, with `taxon_name`) |
| `taxon_name` | varchar(128), as in `taxon` | the name |
| `source` | varchar(30) | the curator's source the row had: `curator`, `speciesList`, `speciesListTool`, `speciesListUpload` |
| `created` | timestamp | when it was kept |

Written by `GeolocaleTaxonDb` where it replaces a source (`insertItem`, `setTaxonSet`); a row goes when a curator
removes the name from the place's list (`delete`). The daily rebuild of the place lists puts back every kept entry
whose row is gone (`restoreKeptCuratorEntries`), before it adds the rows from specimens, for a name AntWeb still has
that is not in dispute at the place. Created when the site starts (`LoginMgr`), never inside the daily update's
transaction; record: `db/upgrade/9.6.0/2026-12-31-geolocale-taxon-kept.sql`. No page reads it.

In `geolocale_taxon`, `insert_method = 'stateEntryUp'` marks the rows that a curator's entry for a province added on
its country and above (decision D-758), species rows and the genus and subfamily rows made with them. The daily
rebuild takes those out that still have a passed-up curator source, makes them again from the province entries that
are there, puts back the ones something else stands for (the name on a place below; for a genus or subfamily, a row
under it), and records the rest in `list_removal_log` (job "daily update: the province entry behind this row was
removed").

### `morphospecies_recognized`

Morphospecies a curator recognized through a list entry that has since left its list (decision D-767; class
`home.MorphoLocalSpecimen`). A morphospecies stays on a place's list only while an AntWeb specimen from the place
carries the name; before the daily update takes a curator's entry off, it writes the name here, so the name stays
curated wherever its specimens are.

| Column | Type | Meaning |
|---|---|---|
| `taxon_name` | varchar(128), as in `taxon` | the morphospecies (key) |
| `geolocale_id` | int | the place whose list the first such entry was on |
| `source` | varchar(64) | the source that entry had |
| `recorded` | datetime | when it was written |

Written by the daily rebuild of the place lists (`MorphoLocalSpecimen.remove`); read by `ListView.vettedCondition`
(the Curated view and the curated counts). Never emptied. The removed list rows themselves are in `list_removal_log`.
Created when the site starts (`LoginMgr`); record: `db/upgrade/9.6.0/2027-01-01-morphospecies-recognized.sql`.

### `proj_taxon_dispute`

**Purpose.** The same for project lists.

**Key columns.** `project_name`, `taxon_name`, `source`, `rev`, `curator_id`, `created`, `reason` (since 2026-11-03, as
`geolocale_taxon_dispute.reason`).

**Written by.** `ProjTaxonLogDb.insertDispute`, `removeDispute`. **Read by.** `ProjTaxonLogDb`,
`ProjTaxonDb.regenerateAllAntweb`, admin query.

**Status.** In use.

### `geolocale_taxon_log`

**Purpose.** History of curators' edits of a geolocale list: `geolocale_taxon_log` has one row per saved
version (`log_id`, `geolocale_id`, `curator_id`, `created`, `is_current`), `geolocale_taxon_log_detail` (heading
below) the rows of the list at that version.

**Written by.** `GeolocaleTaxonLogDb.archiveSpeciesList` (each save of the species list tool).

**Read by.** The curation history pages (`GeolocaleTaxonLogDb.getGeolocaleTaxonLogs`, `getCurations`,
`getCuratorLogins`).

**Status.** In use.

### `geolocale_taxon_log_detail`

The rows of a geolocale list at one saved version: `log_id`, `geolocale_id`, `taxon_name` and the count columns.
Written and read with [`geolocale_taxon_log`](#geolocale_taxon_log). In use.

### `proj_taxon_log`

History of curators' edits of project lists, as [`geolocale_taxon_log`](#geolocale_taxon_log): `log_id`,
`project_name`, `curator_id`, `created`, `is_current`. Written by `ProjTaxonLogDb.archiveSpeciesList`, read by
`ProjTaxonLogDb.getProjTaxonLogs`, `getCuratorLogins`. In use.

### `proj_taxon_log_detail`

The rows of a project list at one saved version. Written and read by `ProjTaxonLogDb`. In use.

### `taxon_set_parked`

**Purpose.** A curator's row of a geolocale or project list whose name disappeared from `taxon` when a cleanup ran
(set 2 `dataCleanup`, an upload's orphan step). The row is kept here and put back when the name exists again
(Brian, 2026-10-19).

**Key columns.** `list_type` (`geolocale` or `project`), `list_key` (geolocale id or project name), `taxon_name`,
`source`, `created`, `parked`, `restored` (when it was put back; NULL = still waiting).

**Written by.** `CuratorTaxonSetDb` (park, `restore` at the start of set 2 and `utilData.do?action=restoreParkedTaxonSets`),
`SpecimenNameUpdate` (moves parked entries with a renamed name). Created by the application
(`CuratorTaxonSetDb.ensureSchema`); record and undo in `db/upgrade/8.113/2026-10-19-taxon-set-parked.sql`.

**Read by.** The same classes.

**Status.** In use.

### `place_genus_curation`

**Purpose.** The Not curated column of genus lists (Brian Fisher, 2026-11-02; replaces Other specimens): per place and
genus, the specimens of the genus collected there (not red-flagged, ants) and those whose name is not curated (neither
a valid name nor a curated morphospecies, `ListView.notCuratedCondition`), split into uncurated morphospecies (names and
specimens), specimens identified only to genus, and other names (unrecognized).

**Key.** (`list_type`, `list_key`, `taxon_name`). `list_type`: `country`, `adm1`, `museum`, `bioregion`; `list_key`:
the country's name (as `specimen.country`/`island_country`), the adm1's geolocale id (since 2026-11-09: its specimens by
`specimen.country` = its parent and `specimen.adm1` = its name, B26 fixed; until then the adm1's name), the museum's
code, the bioregion's name; `taxon_name`: the genus row's (subfamily + genus).

**Key columns.** `specimens`, `not_curated`, `morpho_names`, `morpho_specimens`, `indet_specimens`, `other_specimens`,
`counted`.

**Written by.** Set 4 and `utilData.do?action=placeGenusCuration` (`PlaceGenusCurationDb.fillAll`, one kind per
transaction). Created by the application; record and undo in `db/upgrade/8.115/2026-11-02-place-genus-curation.sql`.

**Read by.** Genus lists (`ListView.loadGenusRows`, `PlaceGenusCurationDb.read`), the genus page in the view Not curated
(`BrowseAction`).

**Status.** In use (2026-11-02).

### `place_view_total`

**Purpose.** The place page's Subfamilies, Genera and Species (Brian Fisher, 2026-11-04): the rows each place's subfamily, genus and species
lists show in their default view (Curated; on the AntCat list and Fossil Ants their Curated, which counts the fossil
names), counted with the
list page's own code (`TaxaPage.fetchChildren`, `loadCollected`, `findGenusRows`), so each number equals the header of
the list it opens.

**Key.** (`list_type`, `list_key`, `taxarank`). `list_type`: `geolocale` (key the geolocale id), `bioregion` (name),
`museum` (code), `project` (name), as `PlaceImageCountDb`; `taxarank`: `subfamily`, `genus` or `species`; for the
AntCat list and Fossil Ants also `validspecies` (2026-11-11): the species rows of their view Valid (`view_name`
`valid`), the page's "Valid species / subspecies" there.

**Key columns.** `view_name` (the view counted), `n`, `counted`.

**Written by.** Set 4 and `utilData.do?action=placeViewTotals` (`PlaceViewTotalDb.fillAll`, after `placeGenusCuration`).
Since 2026-11-09 only the places whose data changed are counted again (`place_view_total_state`), each place committed
on its own; `&param=all` and Sundays count every place. One place between two daily updates (2026-11-10):
`PlaceViewTotalDb.recountPlace`, called by the "Update statistics" button of a place page (`OverviewAction`,
`action=recalc`) and by the admin jobs for one place (`utilData.do?action=geolocaleCountCrawl&num=`,
`populateBioregion&name=`, `populateMuseum&code=`, `projectCountCrawl&name=`): that place's rows only; a count that
fails removes them, and the admin job's answer says "list totals not recounted: ..." with the reason (2026-11-11).
Created by the application (`PlaceViewTotalDb.ensureSchema`, at start-up in `LoginMgr`; only a missing table is
created, so a count inside a job's transaction runs no CREATE TABLE and commits nothing); record and undo in
`db/upgrade/8.116/2026-11-04-place-view-total.sql`.

**Read by.** Place pages (`OverviewAction.setPlaceImages`, overview-body.jsp), the Valid species list header
(`TaxaPageAction`). A place not counted yet shows its stored totals.

**Status.** In use (2026-11-04).

### `place_view_total_state`

**Purpose.** What each place's `place_view_total` rows were counted from (2026-11-09, Brian Fisher: the nightly step
took 60 minutes to 4 hours counting every place every night): the counting rules (`PlaceViewTotalDb.RULES`) and a
fingerprint (counts and crc32 checksums of the place's list rows with their taxon rows, the specimen names stored for it
in `place_specimen_name` with their specimens, its disputes, and the curated morphospecies among the place's own names:
part `c`, since 2026-11-10; before, one checksum of all of AntWeb's curated morphospecies, part `v`, which changed every
place's fingerprint at once). The parts are `l`, `s`, `d`, `c`, `r`, separated by `;`. A place whose
fingerprint and rules are the same, counted within 7 days and whose specimen names were stored again since it was last
compared, keeps its totals.

**Key.** (`list_type`, `list_key`), as `place_view_total`. **Key columns.** `rules`, `fingerprint`, `counted` (last
counted), `checked` (last compared).

**Written by.** `PlaceViewTotalDb.fill` (nightly after set 4, `utilData.do?action=placeViewTotals`) and, for one place,
`PlaceViewTotalDb.recountPlace` (2026-11-10: "Update statistics" on a place page, the admin jobs for one place; the
place's row is written with its totals, or removed with them when its count fails; its `fingerprint` is then the mark
"one place, counted between two daily updates", which equals no fingerprint, so the next daily update counts the place
once more, 2026-11-11). Created by the
application (`PlaceViewTotalDb.ensureSchema`); record and undo in `db/upgrade/9.3.1/2026-11-09-place-view-total-state.sql`.
Rows of places not counted that night go with their totals.

**Read by.** `PlaceViewTotalDb.fill` only. Deleting every row makes the next run count every place.

**Status.** In use (2026-11-09).

### `place_view_name`

**Purpose.** The names of each place's species list in its default view (2026-12-11, Brian Fisher: "we care how many of
the species from that place are imaged"), stored with the place's `place_view_total` rows, so the place page can show
"Species imaged: N of M" without building the list (11 s for Madagascar). The page counts the imaged names at page time
(`StatisticsDb.antImagedNamesKept`; images change every day, the list only when the place is counted again).

**Key.** (`list_type`, `list_key`, `taxon_name`), `list_type` and `list_key` as `place_view_total`.

**Written by.** `PlaceViewTotalDb.countAndStore` (`storeNames`: the place's rows replaced), in the nightly fill and
`recountPlace`; removed with the place (`removePlace`). Created by the application (`PlaceViewTotalDb.ensureSchema`).

**Read by.** `PlaceViewTotalDb.speciesNames`, from `OverviewAction.setPlaceImages` (request attribute
`placeImagedSpecies`, chart/placeCharts.jsp).

**Status.** In use (2026-12-11).

### `place_specimen_name`

**Purpose.** The not red-flagged ant specimens collected in each place, by name, counted with `place_genus_curation`
(same `list_type`, `list_key`): the genus lists read the names collected in a place from here, not from the specimen
table (2026-11-02, speed). An adm1's key is its geolocale id since 2026-11-09 (its specimens by its country and name,
B26 fixed; the name until then, so two states of one name shared their rows).

**Key.** (`list_type`, `list_key`, `taxon_name`). **Key columns.** `specimens`, `counted`.

**Written by.** As `place_genus_curation`. **Read by.** `ListView.loadStoredPlaceSpecimens`, `ListView.hereCondition`.

**Status.** In use (2026-11-02).

### `list_removal_log`

**Purpose.** The record of every name removed from a country's, adm1's, region's, subregion's or project's species
list, by a curator or by a job (Brian Fisher, 2026-11-03: "We need transparency: transparency in source, and if
something is deleted, we still need transparency").

**Key.** `id` (auto). **Key columns.** `list_type` ('geolocale' or 'project'), `list_key` (geolocale id or project
name), `taxon_name`, `source` (of the removed row), `removed_by_login` (the curator, or null), `removed_by_job` (the job,
or null), `reason` (the curator's or the job's, or null), `removed_at`. Indexes (`list_type`, `list_key`, `taxon_name`)
and (`removed_at`).

**Written by.** `home.ListRemovalLog`, just before each delete, by the same condition: the Species List Tool's save
(`SpeciesListDb.saveTaxonSet`: curator and reason, one batch per save); nightly set 2's clean-up (`TaxonSetDb.dataCleanup`:
"nightly clean-up: morphospecies with no specimens", `GeolocaleTaxonDb` and `ProjTaxonDb.deleteUncuratedMorphosWithoutSpecimen`;
"nightly clean-up: name no longer in AntWeb", `deleteGeolocaleTaxaWithoutTaxon` and the project rows without a taxon;
the curators' rows of those names are parked first, `taxon_set_parked`, and come back); the orphan tool
(`OrphansDb.deleteTaxon`: "orphan tool: name deleted"); since 2026-11-12 the clean-up of the project lists, set 2
(`ProjTaxonDb.cleanupLists`, every row: "list clean-up: genus with no species row or specimen", "list clean-up:
Species List Tool proxy row with no children"; until then these rows of set 5 were not recorded), and the rebuild of
the AntWeb-wide list for a genus that was on the list before it and is off it afterwards ("AntWeb-wide list rebuilt:
genus with no species row or specimen"; `source` is the one the row had before the rebuild, which gives every row its
own). Not the routine rebuilds (the rows from specimens deleted and inserted again
each night, the AntCat rows of set 1, the rows of the Global list allantwebants that its rebuild puts on the list
again). A genus the AntCat import puts on the Fossil Ants list every day without a species there is taken off every
day and recorded once (`ListRemovalLog.recordWhereOnce`): no new record while the newest record of that list and name
is the same in job, reason and source and was written by a job. No table says when a list row was added, so the row's
source tells a curator's row (a curator source, or "proxy" + one): its removal is always recorded; and a curator's own
removal in between is a newer, different record, after which the job's next removal is recorded again. A deadlock
while a record is written is passed on to the caller (the database has rolled back its transaction). The record of
the project list clean-ups and of the rebuild (`recordWhereOnce`) comes first and decides (since 2026-11-12; Brian
Fisher, 2026-11-03: no job deletes list entries without a record a curator can see): when it cannot be written, a lock
wait timeout included, the row is not deleted (`ProjTaxonDb.deleteProjTaxon`); the daily clean-up says so as an error
of its step, which is rolled back, and the rebuild at an upload leaves the genus row on the list. The other records
(`recordWhere`: the data clean-up of set 2, the orphan tool; `record`: the Species List Tool's save) still log a
failure other than a deadlock and go on. Created at startup when missing (`ListRemovalLog.ensureSchema`, from `LoginMgr`; DDL only when missing, as a
CREATE commits an open transaction). Record: `db/upgrade/8.115/2026-11-03-list-removal-log.sql`.

**One-off data scripts** that delete list rows write the same record first, with the delete's condition on alias `l`
(`ListRemovalLog.scriptSql` gives it):

```
insert into list_removal_log (list_type, list_key, taxon_name, source, removed_by_job, reason, removed_at)
  select 'geolocale', l.geolocale_id, l.taxon_name, l.source, 'script 2026-11-03 <name>', '<why>', now()
  from geolocale_taxon l where <the delete's condition>;
-- projects: 'project', l.project_name ... from proj_taxon l
```

**Read by.** The view All specimen names of a place's species list (`ListView.loadRemovals`, with the disputes; one load
per page): a removed name collected in the place is shown, marked "removed from the list by <curator or job> (<date>):
<reason>", the newest record of each name that is not on the list now.

**Status.** In use (2026-11-03).

## 6. Images

### `image`

**Purpose.** One row per image file of a specimen (the files are under `/mnt/antweb/images/<code>/` and served from
static.antweb.org).

**Key.** `id` (was `uid`, renamed in `db/upgrade/8.0`).

**Key columns.** `image_of_id` (the specimen code), `source_table` (`specimen`), `shot_type` (`h` head, `p`
profile, `d` dorsal, `v` ventral, `l` label, `f` field; `PlaceImageCountDb`), `shot_number`, `artist`
(`artist.id`), `copyright` (`copyright.id`), `license`, `upload_date`, `has_tiff`, `image_upload_id`, `modified`.

**Written by.** The Image Uploader (`ImageDb.insertImage`, one row per saved file, with its `group_image` row; see
[flows/image-upload.md](flows/image-upload.md)), `ImageDb.deleteImage`, `updateHasTif`, `ArtistDb.moveToArtist`.

**Read by.** Specimen and taxon pages (`Specimen.setImages`), image searches, the counts of set 4
(`ImageCountDb`, `PlaceImageCountDb`), `CountCheck`, `CountInvariants`, statsPage image tables
(`ImageDb.getImageStats`), the API `/images`.

**Numbers.** #3 to #5, #13 to #16, #27 to #33, #54 to #58, #61 to #64, #99, #104, #106, #107, #117.

**Status.** In use. No CREATE in the repository (predates the upgrade scripts); the columns above are from the code
and a 2018 listing pasted in `db/upgrade/7.9/2018-01-11.sql`.

### `group_image`

**Purpose.** Which curator group uploaded each image (`group_id`, `image_id`).

**Written by.** `ImageDb.insertImage`, `deleteImage`. **Read by.** `ImageDb.getSpecimenImageWithClause`,
`getImageGroupIds`, recent-image search (`GenericSearch`), admin query.

**Status.** In use. No CREATE in the repository.

### `image_score`

**Purpose.** One row per image (head, profile or dorsal; never labels) with measures of its high JPEG: `file_exists`,
`bytes`, `width`, `height`, `lap_var` and `tenengrad` (sharpness), `contrast`, `bg_frac` (share of plain background),
`error`, `scorer_version`, `scored_at` (Brian Fisher, 2026-12-14: score every image, improve the scoring little by
little).

**Key.** `image_id` (= `image.id`); `image_of_id` is the specimen code.

**Written by.** `tools/imagepick/image_score_nightly.py` (cron 22:00 Pacific, `image-score.cron`), which creates the
table on its first run. **Read by.** Nothing on the site yet; the suggestion (`search/Suggestion.java`) changes only
after the scores are compared with the curators' picks.

### `image_upload`

**Purpose.** One row per Image Uploader session (a batch of files): `group_id`, `curator_id`, `artist_id`,
`copyright_year`, `license`, `image_count`, `complete`, `created`. Its files are in `image_uploaded`: one row per
file (`image_upload_id`, `filename`, `code`, `shot`, `number`, `ext`, `reuploaded`, `error_message`).

**Written by.** `ImageUploadDb.saveImageUpload`, `saveImageUploaded`, `completeImageUpload`, `markUploadedDone`,
`updateImageCount` (`imageUploadBatch.do`).

**Read by.** The upload report (`imageUploadReport.do`), `listImageUploads`, curator counts (`LoginDb`).

**Numbers.** #84, #93, #94.

**Status.** In use.

### `image_uploaded`

The files of an image upload, see [`image_upload`](#image_upload). In use.

### `image_upload_refused`

**Purpose.** Files of an image upload that were not saved, and why: `image_upload_id`, `filename`, `reason`,
`source` (`server` or `browser`), `created` (Brian, 2026-10-18). Shown under "Not saved" in the upload report and
counted in the upload-complete email.

**Written by.** `ImageUploadRefusedDb.record`. **Read by.** `ImageUploadRefusedDb`, `ImageUploadReport`,
`LoginMgr`. Created by the application; record in `db/upgrade/8.111`.

**Numbers.** #94.

**Status.** In use.

### `image_like`

**Purpose.** "Likes" of an image by a logged-in user: `image_id`, `login_id`, `group_id`, `created`.

**Written by.** `PictureLikeAction.likeSpecimenImage`. **Read by.** `ImageDb.getLikesLinkList`.

**Status.** In use.

### `place_image_count`

**Purpose.** The image numbers of every place, by shot type (Brian, 2026-10-20). One row per place and shot type,
plus three summary rows: `*all` (all files; specimens with any image), `*ant` (images that are not labels;
specimens with at least one: "Imaged specimens"), `*label_only` (specimens whose only images are labels).

**Key.** (`place_type`, `place_key`, `shot_type`). `place_type`: `geolocale`, `project`, `museum`, `bioregion`;
`place_key`: the place's key (geolocale id, project name, museum code, bioregion name).

**Key columns.** `image_count` (images of that shot type), `specimen_count` (specimens with at least one),
`computed`.

**Written by.** Set 4 (`PlaceImageCountDb.updateAll`), the Recalculate button (`updatePlace`). The rule for which
specimens belong to a place is the same as for the place's Specimens number (class comment of `PlaceImageCountDb`).
Created by the application; record and undo in `db/upgrade/8.113/2026-10-20-place-image-count.sql`.

**Working tables (since 2026-11-11).** While set 4 counts, the step holds the specimens that have an image (about
67,000 of 917,000; the nine `specimen` columns the counting reads: `code`, `taxon_name`, `status`, `country`, `adm1`,
`island_country`, `museum`, `bioregion`, `flag`) in three session-private TEMPORARY tables with the same rows,
`tmp_place_image_specimen_a`, `_b` and `_c` (MySQL cannot read one temporary table twice in a statement, and the
regions count reads the specimens three times). They are made at the start of the step, dropped at its end, seen by no
other session, and are not part of the schema (no upgrade script, not in the schema check). The numbers written are
those of the statements that read `specimen` itself; `utilData.do?action=placeImageCountCompare` (admins, read-only)
counts both ways and lists every place that differs.

**Read by.** Place pages (`PlaceImageCountDb.read`), `CountInvariants` (`place.images`).

**Numbers.** #27 to #32, #75, #76, #109.

**Status.** In use.

### `imaging_progress`

**Purpose.** The imaging progress page (`imagingProgress.do`, Brian Fisher, 2026-11-08): valid living ant species and
subspecies imaged (a photo of the ant anywhere in AntWeb; label photos never count), for all of AntWeb and by
bioregion, country, genus and museum, with the unimaged names that have specimens in AntWeb (the imaging labs' work
queue). One row per place.

**Key.** (`place_type`, `place_key`). `place_type`: `all` (keys `living`, the headline: valid living species and
subspecies; `living-species`, species only, equal to `statistics.living_species` and `living_species_imaged`;
`fossil`), `bioregion` (its name), `country` (the geolocale id), `genus` (subfamily + genus, the genus taxon_name),
`museum` (its code).

**Key columns.** `place_name`, `parent_name` (country: name and bioregion; genus: genus and subfamily), `total` (the
valid living species and subspecies: of the place's list in the Valid view for bioregions and countries, of the genus,
with a specimen at the museum), `imaged`, `imaged_here` (a photo of the ant of a specimen collected there:
`specimen.bioregion`, `specimen.country` or `island_country` for island countries, the museum's own specimens; null
for `all` and `genus`), `unimaged_with_specimens` (not imaged, at least one specimen record in AntWeb),
`unimaged_casc` (of those, a specimen with museum CASC), `computed`.

**Written by.** The daily update, set 4, after the statistics row (step `imagingProgress` of `dailyUpdate.do`;
`ImagingProgressDb.fill`: one grouped query per kind of place, then the rows replaced in one transaction, with the
unimaged list, `imaging_unimaged`); admins: `utilData.do?action=imagingProgress`. The rows of kind `all` and `genus`
are written only together with the list, and only when the list has total minus imaged names (below). Created by the
application (`ImagingProgressDb.ensureSchema`, at start-up in `LoginMgr` and before the fill); record and undo in
`db/upgrade/9.4.0/2026-11-08-imaging-progress.sql`.

**Read by.** `ImagingProgressAction` (`imagingProgress.do`: the page, the genus view `genus=`, the CSV
`format=csv`; the unimaged list from `imaging_unimaged`), `NumberChecks.imagingProgress` (count check
`imaging.progress`).

**Numbers.** #124 to #128.

**Status.** In use.

### `imaging_unimaged`

**Purpose.** The unimaged list of the imaging progress page as of the last fill (review of PR #341, 2026-11-11): one
row per valid living ant species or subspecies with no photo of the ant, in the list's order (names with CASC specimens
first, then most specimens, then name). Stored so that the page's "Still to image" and the rows of its CSV are always
of the same moment. Until then the list was read live at the first request after a fill and kept in memory only, so
after a restart or a deploy it was read again with whatever had changed since the counts (staging 2026-11-10: page
"Still to image: 2,773", CSV 2,780 names).

**Key.** `pos` (the place in the list, from 1).

**Key columns.** `taxon_name`, `subfamily`, `genus`, `species`, `taxarank`, `specimens` (specimen records of the name
anywhere in AntWeb), `casc_specimens`, `museums` (codes, alphabetical, separated by a blank), `computed`.

**Written by.** `ImagingProgressDb.fill`, in the transaction that replaces the rows of `imaging_progress`: the rows
of all of AntWeb (kind `all`), the genus rows and the list (`UNIMAGED_SQL`) are counted one after the other, compared
(`listDifference`: the list has total minus imaged names; each genus has its total minus imaged names), counted again
when data changed in between (3 tries) and written together. When the list and the headline still differ, none of the
three is written: yesterday's rows and list stay, which agree, and the compute.log line says FAILED. Created by the
application (`ImagingProgressDb.ensureSchema`, at start-up); record and undo in
`db/upgrade/9.4.0/2026-11-11-imaging-unimaged.sql`.

**Read by.** `ImagingProgressAction` (the CSV `format=csv` and the genus view `genus=`, `ImagingProgressDb.unimaged`),
`NumberChecks.imagingProgress` (the stored list has total minus imaged names). Where the stored list is not the list
of the stored counts (`ImagingProgressDb.listStored`: counts stored before this table existed), the page says the
progress is not counted yet and the CSV answers 503, until the next fill.

**Numbers.** #126.

**Status.** In use (2026-11-11).

### `artist`

**Purpose.** Photographers credited on images (`image.artist`): `id`, `name`, `active`, `curator_id`, `created`.

**Written by.** The Photographers manager (`ArtistDb.createArtist`, `saveArtist`, `deleteArtist`). **Read by.**
`ArtistMgr`, image pages, `artists.do`.

**Numbers.** #92.

**Status.** In use. No CREATE in the repository.

### `copyright`

**Purpose.** Copyright holders and years for images (`image.copyright`): `id`, `year`, and the holder text.

**Written by.** `CopyrightDb.newCopyright` (called by `CopyrightDb` when an image upload needs a year not yet in the table). **Read by.**
`CopyrightDb.getCopyrights` (Image Uploader).

**Status.** In use. No CREATE in the repository.

### `license`

**Purpose.** Image licences (renamed column `uid` to `id` in `db/upgrade/8.0`). No SQL in the code reads or writes
it; `image.license` is written as the constant 1 (`ImageDb.insertImage`). The site licence is CC BY 4.0 since
2026-10-29 (`util/License.java`); `image_upload.license` records `License.LINE` for new uploads, older rows keep the
BY-SA/GFDL text they were saved with.

**Status.** Unused by the code. Candidate to drop after checking that `image.license` = 1 means the same licence
everywhere.

### `artist_group`

**Purpose.** Old link between photographers and groups (`db/upgrade/4.57` deletes rows from it). In the 2021
table list. No SQL in the code.

**Status.** Unused. Candidate to drop.

### `measurement`

**Purpose.** Ant body-size measurements from the myrmetrics dataset (Zhao, Boyko et al.): one row per image, trait
and data release, with the keypoints, scale and quality flags of the machine measurement
(`db/upgrade/8.106/2026-10-07.sql` describes every column). `value` is in `unit` (mm); `value_px` in pixels;
`px_per_mm` and `scale_*` give the scale used.

**Written by.** `api/v3.1/load_measurements.py` (run by hand per data release). **Read by.** The API
`/v3.1/measurements` (`api.py`), which joins `specimen_code` to the specimen through
[`api3_1_specimen`](#api3_1_specimen).

**Numbers.** None in numbers.md yet.

**Status.** In use (API only).

## 7. Page text and history

### `description_edit`

**Purpose.** The text sections of taxon pages and specimen pages, one row per taxon (or specimen `code`) and
section `title` (for example `taxonomichistory`, the AntCat history loaded every night; other titles are
curators' texts such as biology or identification). `content` is HTML.

**Key columns.** `taxon_name` or `code`, `title`, `content`, `is_manual_entry`, `access_group`, `access_login`
(who wrote it), `created`, `edit_id`.

**Written by.** Curators on the description page (`DescriptionAction.writeField`), set 1 (all
`taxonomichistory` rows deleted and re-inserted, `UploadDb` / `SpeciesListUploadDb.prepareDatabase`), the admin
sanitizer (`SanitizeDescriptionsAction`), renames (`TaxonDb.renameTaxon`).

**Read by.** Taxon and specimen pages (`DescEditDb`, `Specimen.setDescription`), recent edits
(`AntwebFunctions.genRecentDescEdits`), curator counts (`LoginDb.setDescEditCounts`), `SpecimenNameUpdate`
(reasons from the AntCat history), `OrphansDb`.

**Numbers.** #81 (Description Edits of a curator).

**Status.** In use.

### `description_hist`

**Purpose.** Earlier versions of `description_edit` rows: each save copies the old version here first.

**Written by.** `DescriptionAction.writeField` (the history table of the save). **Read by.** The edit history of a
page (`DescriptionAction.getDescEditHistory`, `DescHistory`), `LoginDb.setDescEditCounts`.

**Status.** In use.

### `description_homonym`

**Purpose.** The text sections of homonyms (as `description_edit`, with `author_date` to tell the homonyms apart).

**Written by.** Set 1 (taxonomic history of homonyms), `SanitizeDescriptionsAction`. **Read by.**
`Homonym.setDescription`.

**Status.** In use.

### `object_edit`

**Purpose.** The text sections of place, project and museum pages: `object_key` (the place), `title` (the section),
`content`, `access_login`, `created`. `object_hist` (heading below) keeps the earlier versions.

**Written by.** `DescriptionAction.writeField` (place pages), `PageTextKeys` (moves the text when a place is
renamed), `SanitizeDescriptionsAction`. **Read by.** `DescEditDb.readFieldForEdit`, `getDescription`.

**Status.** In use.

### `object_hist`

Earlier versions of `object_edit` rows. Written by `DescriptionAction.writeField` and moved by `PageTextKeys`; read
by `DescHistory`. In use.

### `event`

**Purpose.** A log of curator events (`name`, `operation`, `curator_id`, `created`), written when a description is
saved (`DescriptionAction` -> `EventDb.addEvent`) and listed on the admin Query page (`QueryAction` ->
`EventDb.getEvents`).

**Status.** In use.

## 8. Uploads, name updates and jobs

### `upload`

**Purpose.** One row per specimen upload (curator file or TaxonWorks): who, which group, the report file and the
counts of what was loaded.

**Key columns.** `upload_id` (the number written into `specimen.upload_id`; `id` is the row id), `login_id`,
`group_id`, `group_name`, `log_file_name` (the upload report), `backup_dir_file`, `specimens`, `subfamilies`,
`genera`, `species`, `collections`, `localities`, `ungeoreferenced`, `flagged`, `created`. `group_name` is
varchar(100), the width of `ant_group.name` (varchar(64) until 2026-10-23, widened by
`db/upgrade/8.115/2026-10-23-drop-old-tables-widen-group-name.sql`; an 81-character group name had made an upload row
insert fail on 2026-10-21). `SpecimenUploadDb.insertUploadRow` cuts a longer group name to the column's width (read
from `information_schema` on every upload, at most 100, `GROUP_NAME_WIDTH`) and refuses a file name longer than its
64-character column.

**Written by.** `SpecimenUploadDb.updateUpload`, `UploadDb.updateCounts` (end of each upload, `UploadAction`,
`SpecimenUploadJob`). **Read by.** `listSpecimenUploads`, group and curator pages (`GroupDb`, `LoginDb.setUploadCounts`),
`UploadMgr`, `CountCheck`, `CountInvariants`, `logMgr.do`, `tools/staging/refresh-from-prod.sh`.

**Numbers.** #80, #82, #83, #85 to #91. Note B14 in numbers.md: `species` counts distinct epithets, not names.

**Status.** In use.

### `upload_line`

**Purpose.** The lines of a group's last uploaded specimen file (`file_name`, `line_num`, `display_line_num`, `line`,
`group_id`), so the upload report can show a line by number.

**Written by.** `UploadDb.removeUploadLines`, `addUploadLine` (`LineNumMgr`, at each upload). **Read by.**
`UploadDb.getUploadLine`.

**Status.** In use.

### `worldants_upload`

**Purpose.** One row per AntCat import (set 1): `operation`, `validate_message`, `file_size`,
`orig_worldants_count`, `backup_file_name`, `log_file_name`, `exec_time`, `created`.

**Written by.** `WorldantsUploadDb.insertWorldantsUpload`, `updateWorldantsUpload`. **Read by.** The admin query
`worldantsUploads` (`query.do`), `WorldantsUploadDb.getWorldantsChangeCount` (the size guard).

**Status.** In use.

### `genus_concept_rule`

**Purpose.** Old genus concepts approved by Brian Fisher (2026-11-03): in a bioregion, the morphospecies and indets of an old
genus belong to a new genus (rule 1: Mesoponera in the Afrotropical and Malagasy bioregions = Xiphopelta). The nightly name
update and the specimen upload move them, keeping the code part of the name and recording the reason.

**Key.** `id` (auto); unique (`old_genus`, `bioregion`). **Key columns.** `old_genus`, `bioregion`, `new_genus` (genus taxon
names), `status` ('approved' or 'rejected'), `approved_by`, `approved_at`, `note`.

**Written by.** `upload.GenusConceptRuleDb` (`ensureSchema` creates it and seeds rule 1 when empty); the admin page
`genusConceptRules.do` (Approve / Reject a proposal). **Read by.** `upload.GenusConceptRule` (nightly name update,
`SpecimenUploadProcess`), `upload.GenusConceptProposals` (proposals leave out decided pairs).

**Status.** In use (2026-11-03).

### `specimen_name_update`

**Purpose.** The record of the nightly name update (Brian, 2026-10-18): one row per specimen it moved to another
name (`mode = 'changed'`) or would move (`would_change`).

**Key columns.** `run_date`, `mode`, `code`, `access_group`, `uploaded_name`, `old_name`, `new_name`,
`antcat_status`, `reason` (from AntCat's taxonomic history, with the reference), `antcat_id`.

**Written by.** `SpecimenNameUpdateDb.insert` (set 1, `SpecimenNameUpdate.runLocked`; "Preview now" on
`nameUpdates.do`). Created by the application; record and undo in
`db/upgrade/8.113/2026-10-20-specimen-name-update.sql`.

**Read by.** `nameUpdates.do` (`SpecimenNameUpdateDb.getLines`, `getRuns`), the specimen page's Name History
(`SpecimenNameHistory`), `CountCheck`.

**Status.** In use.

### `antcat_spelling_history`

**Purpose.** The changes of name between two complete AntCat files, by AntCat ID (Brian Fisher, 2026-12-24; D-613,
D-676): a name AntCat respells keeps its specimens. One row per AntCat ID and change.

**Key columns.** `antcat_id`, `old_name`, `new_name` (without subfamily, small letters), `kind` (`respelling` is followed
by itself; the others only with `decision = 'yes'`), `first_seen` (the date of the AntCat file), `decision`,
`decided_by`, `decided_on`, `note`.

**Written by.** `SpellingHistoryDb` at the AntCat import (set 1), only with `spelling=report` or `apply` in
`etc/name-update.properties`; `tools/names/load_spelling_history.py` makes the SQL for approved lists. Created by the
application; record and undo in `db/upgrade/9.6.0/2026-12-24-antcat-spelling-history.sql`.

**Read by.** `SpecimenNameUpdate`, `SpecimenUploadProcess`, `SpellingHistoryLists`.

**Status.** Made only when the switch is on.

### `antcat_last_names`

**Purpose.** The names of the last complete AntCat file, by AntCat ID; the next file is compared with it.

**Key columns.** `antcat_id`, `subfamily`, `genus`, `species`, `subspecies`, `status`.

**Written by.** `SpellingHistoryDb`, after each complete AntCat file (an incomplete one is not kept).

**Read by.** `SpellingHistoryDb`.

**Status.** Made only when the switch is on.

### `specimen_name_decision`

**Purpose.** A person's decision for one specimen under one uploaded name (homonyms and divided species). It holds only
while the specimen is uploaded under that name, and is no rule for the name.

**Key columns.** `code`, `old_name`, `antcat_id`, `decided_by`, `decided_on`, `note`.

**Written by.** The SQL of `tools/names/load_spelling_history.py`.

**Read by.** `SpecimenNameUpdate`, `SpecimenUploadProcess`.

**Status.** Made only when the switch is on.

### `distribution_outlier`

**Purpose.** Species distribution outliers (Brian Fisher, proposal of 2026-12-11): the specimens of a valid ant
species that lie far outside the species' other records, proposed to the specimen's upload group for review. One row
per specimen.

**Key.** `code` (specimen.code); indexes on `group_id` and on `taxon_name`, `place`.

**Key columns.** `taxon_name` (the species), `reason` (`far`: far from the species' main population, measured
against the species' own range, see `curate/OutlierRules`; `only in bioregion`: the species' only specimen of its
bioregion while it has at least 10 elsewhere), `km` and `nearest_code` (far only: whole kilometres to the nearest
place outside the outlier's group and a specimen of it), `group_id` (specimen.access_group), `computed`, `place` (the
place as a key: "latitude,longitude" with five decimals, or "none:" and the country; with `taxon_name` it is what a
curator answers for), `latitude`, `longitude`, `country`, `bioregion` (of the place, for the list and its filters).
A table of 2026-12-16 without the place columns is dropped and made anew by `ensureSchema`.

**Written by.** `OutlierDb.fill` (the rules: `curate/OutlierRules`, rule of 2026-12-17), which replaces every row in
one transaction. It reads the specimens of valid species and subspecies (no morphospecies, no fossils), ants only, not
red-flagged. For a species with at least 5 collecting sites (places within 50 km are one site), far is more than half
the width of its range (the third quartile of the distances between its sites), never less than 500 km; places that
far from the main population are outliers unless they are more than a fifth of the species' places. With fewer sites:
more than 1,000 km from the nearest other place. The country plays no part (until 2026-12-17 AntCat's type locality
explained a record). A place where the species is introduced (`specimen.is_introduced`,
`geolocale_taxon.is_introduced` of the country) is left out before the range is measured and is never an outlier. Started by administrators with "Count again" on
`possibleOutliers.do` or `distributionOutliers.do` (not part of the daily update, and it has no schedule: each count is started by an
administrator). Created by the application
(`OutlierDb.ensureSchema`); record and undo in `db/upgrade/9.6.0/2026-12-16-distribution-outlier.sql`.

**Read by.** `OutlierDb.counts` (total, by reason, by subfamily, by upload group) for the administrators' counts
page `distributionOutliers.do` (`OutlierCountsAction`); `OutlierReviewDb` (rows, counts, the filters' values, open
places by group) for the curators' page "Possible distribution outliers", `possibleOutliers.do`
(`OutlierReviewAction`): one row for a species at a place, the farthest first, a curator's own group only. That page
lists a far record only from its shown limit on (1,000 km, `OutlierReviewDb.SHOWN_KM`, until an administrator sets
another on the page: table [`outlier_setting`](#outlier_setting); lowered as the list is worked down); the only
specimen of a bioregion is always listed. `OutlierAnswerDb.open`, `openPlaces`, `openByGroup`.

**Status.** In use (2026-12-16).

### `distribution_outlier_answer`

**Purpose.** The curators' answers to proposed distribution outliers (Brian Fisher, proposal of 2026-12-11: each
upload group answers for its own specimens, administrators for any; 2026-12-17: one answer for a species at a place
covers all its specimens there, also one uploaded later). One row for a species at a place: the last answer given.
Kept apart from `distribution_outlier`, whose rows are replaced at each recount, and from `specimen`, whose rows are
replaced by each upload, so an answer survives both.

**Key.** `taxon_name`, `place` (as `distribution_outlier.place`).

**Key columns.** `answer` (`correct`: the species was collected there; `wrong`: the identification or the place is
wrong; `unsure`: looked at, stays open), `note` (up to 500 characters), `login_id`, `answered`.

**Written by.** `OutlierAnswerDb.save`, called by the curators' page "Possible distribution outliers"
(`possibleOutliers.do`, `OutlierReviewAction`, `OutlierReviewDb.answer`): a POST with the form token, the species and
place checked against `distribution_outlier` (for a curator: a row of the curator's group within the shown limit) and
only while the place is open (no answer, or `unsure`): an answer `correct` or `wrong` is changed through Reopen only,
also by an administrator. The answer `wrong` also
red-flags every specimen of that species at that place, of every upload group, that has no flag and no issue text
of its own (`specimen.flag` = red, the reason with who and when in `specimen.issue`; `OutlierReviewDb.flagWrong`;
a specimen with an earlier flag or issue is left as it is and counted in the page's sentence), and records each in
[`distribution_outlier_flagged`](#distribution_outlier_flagged). An upload writes the group's specimens anew
without the flag, so each upload sets it again for every answer `wrong` (`SpecimenUpload.importSpecimens` calls
`OutlierReviewDb.reapplyWrong`); a specimen whose name or place was corrected no longer matches and stays
unflagged. Reopen (administrators; `OutlierReviewDb.reopen`) deletes the answer and takes away the flags it set:
exactly the recorded specimens.
Created by the application when the first answer is saved
(`OutlierAnswerDb.ensureSchema`, called by `save` only; a read creates nothing, and while the table is missing every
proposal is open); record and undo in `db/upgrade/9.6.0/2026-12-17-distribution-outlier-answer.sql`. A table in the
shape of 2026-12-16 (key `code`, no `place` column; no code used it, but its SQL file may have been run by hand) is
dropped and made anew by `ensureSchema` only when it is empty; one that holds rows is left alone: reads take it as
no answers, an answer is refused, the upload step skips with one log line, and the page says that an administrator
must look (`OutlierAnswerDb.oldShapeWithRows`).

**Read by.** `OutlierAnswerDb.get`, `open`, `openPlaces` and `openByGroup` (proposals whose species and place have no
answer, or "not sure"); `OutlierReviewDb` (the answer of each row, and the choice open / answered / all on
`possibleOutliers.do`). The recount (`OutlierDb.fill`) reads no red-flagged specimen, so a place answered `wrong`
is no row of `distribution_outlier` after the next count; it deletes no answer. The page's list "Answered places"
(`OutlierReviewDb.answered`) reads this table itself: every answer `correct` or `wrong`, with how many specimens it
flags now and whether the place still is a candidate, and Reopen for administrators.

**Status.** In use (2026-12-17).

### `distribution_outlier_flagged`

**Purpose.** Which specimens an answer "wrong" on `possibleOutliers.do` red-flagged, so that Reopen takes away
exactly those flags and no other (Brian Fisher, 2026-12-23: an earlier flag or issue of a specimen is kept).

**Key.** `code` (specimen.code).

**Key columns.** `taxon_name`, `place` (the answer: the key of
[`distribution_outlier_answer`](#distribution_outlier_answer)), `issue` (the reason written to `specimen.issue`),
`flagged` (when).

**Written by.** `OutlierReviewDb.answer` for "wrong" and `OutlierReviewDb.reapplyWrong` after an upload of the
group (`SpecimenUpload.importSpecimens`): one row for each specimen whose flag was set, the row of a specimen
flagged again replaced. `OutlierReviewDb.reopen` clears `flag` and `issue` of the answer's recorded specimens, each
only while its flag is red and its issue still is the recorded text, and deletes the rows. Created by the
application when the first answer "wrong" is saved (`OutlierReviewDb.ensureFlagged`); never in an upload, which runs
in a transaction: while the table is missing the upload step flags nothing and writes one log line. Record and undo
in `db/upgrade/9.6.0/2026-12-23-distribution-outlier-flagged.sql`.

**Read by.** `OutlierReviewDb.reopen`; `OutlierReviewDb.answered` (how many specimens an answer flags now, on the
list "Answered places" of `possibleOutliers.do`).

**Status.** In use (2026-12-23).

### `outlier_setting`

**Purpose.** The settings of the species distribution outliers that an administrator changes on the page, without a
deploy. One setting so far: `shown_km`, the shown limit of the curators' page "Possible distribution outliers"
(`possibleOutliers.do`): a far record is listed from this distance to the species' other records on (Brian Fisher,
2026-12-17: start with the extreme records and lower the limit as the list is worked down).

**Key.** `name`.

**Key columns.** `value` (text; for `shown_km` a whole number of km from 500, the rule's own floor, to 20,000),
`changed_by` (who changed it last, as the admin log names a login), `changed_at`.

**Written by.** `OutlierSettingDb.set`, called by `OutlierReviewAction` when an administrator sends the form "Show
records farther than ... km" on `possibleOutliers.do` (a POST with the form token; a curator's POST changes nothing;
every attempt is written to admin.log). Created by the application when the first setting is saved
(`OutlierSettingDb.ensureSchema`, called by `set` only; a read creates nothing); record and undo in
`db/upgrade/9.6.0/2026-12-22-outlier-setting.sql`.

**Read by.** `OutlierSettingDb.shownKm` at each request of `possibleOutliers.do`. While the table or the row is
missing, or the value is no number within the bounds, the limit is `OutlierReviewDb.SHOWN_KM` (1,000 km).

**Status.** In use (2026-12-22).

### `specimen_date_checked`

**Purpose.** The curators' mark "Checked, right" for a date of 1905 that a spreadsheet may have made from a year (Brian
Fisher, 2026-12-29, D-742): the upload report lists such a date (D-690) until it is marked. No specimen is changed.

**Key.** `code`, `field` (`start`, `end` or `determined`).

**Key columns.** `date_value` (the date that was checked: when an upload brings another one, that one is listed again),
`checked_by` (`login.name`), `checked_on`.

**Written by.** `CheckedDates.mark` and `takeBack` (POST `/datesToCheck.do`, form token; curators for their own upload
group, administrators for any). Created with the first mark (`CheckedDates.ensureSchema`); record and undo in
`db/upgrade/9.6.0/2026-12-30-specimen-date-checked.sql`.

**Read by.** `AntwebUpload.noteYearMadeADate` (every specimen upload, the nightly TaxonWorks upload too; once an
upload), `datesToCheck.do` (`DatesToCheckAction`).

**Status.** In use (2026-12-30).

### `feedback`

**Purpose.** Answers given with the Feedback button on the search and tool pages (Brian Fisher, 2026-12-19: ask users
right away what works). One row an answer.

**Key.** `id` (auto).

**Key columns.** `created`, `verdict` (`yes` or `no`: was the page useful), `comment` (up to 2000 characters, may be
empty), `email` (for a reply, may be empty), `page` (the path of the page, no query; for a search with its view,
"/advancedSearch.do (Compare images)"; since 2026-12-23 for a taxon page with rank, name and tab,
"/description.do (species: Mystrium rogeri, tab Images)", and for a specimen page with its code,
"/specimen.do (CASENT0172015)": `Feedback.pageText`, fixed patterns only), `login_id` (0 when not signed in).
Since 2026-12-23 the status of the answer, set by an administrator on `feedback.do`: `status` (`new` as it arrives,
`progress`, `done`, `noaction`; keyed, the administrators' red badge counts `new`), `status_note` (what was done, up
to 500 characters), `status_by` (`login.id`, 0 while nobody set one), `status_at` (null while nobody set one).

**Written by.** `FeedbackAction` (POST `/feedback.do`, after the human check, at most 10 an hour per network) through
`Feedback.save`. Created by the application (`Feedback.ensureSchema`); record and undo in
`db/upgrade/9.6.0/2026-12-19-feedback.sql`. The status: `Feedback.setStatus` (POST `/feedback.do` with `op=status`,
administrators, form token); the four columns are added to an existing table by `Feedback.ensureSchema` when missing
(its rows become `new`); record and undo in `db/upgrade/9.6.0/2026-12-23-feedback-status.sql`.

Since 2026-12-29 (decision D-743) a report of something amiss is an answer with `verdict` `err`: the link "See something
amiss? Let us know." opens the form as a report. `group_id` is the upload group (`ant_group.id`) of the reported
record (a specimen's own; a collection's or a locality's when all its specimens are of one group), `0` for none and
for every other answer. `notified_at` is when the notice went to that group's curator (`FeedbackReports.notifyNow`),
`null` while it waits; the daily update sends what waits (`FeedbackReports.runNotices`, in the step Feedback digest).
A curator lists and sets the status of the reports of the own group only (`FeedbackReports.mayHandle`). Record and
undo: `db/upgrade/9.6.0/2026-12-29-feedback-reports.sql`.

**Read by.** `Feedback.recent` for the admin page `/feedback.do`.

**Status.** In use (2026-12-19).

### `background_job`

**Purpose.** Uploads and admin data jobs run in the background with a status page (`jobStatus.do`): one row per job
(Brian, 2026-10-20).

**Key columns.** `kind` (`upload`, `data`, or `extract`: a data extract for a collaborator, `dataExtract.do`, since
2026-11-10; its row is the record of who made which extract), `action`, `title`, `login_id`, `login_name`, `group_id`, `status`
(`queued`, `running`, `finished`, `failed`, `interrupted`), `step`, `result`, `result_link`, `created`, `started`,
`finished`.

**Written by.** `BackgroundJobDb` (via `BackgroundJobs`; the SQL names the table through the constant
`BackgroundJobDb.TABLE`). **Read by.** `jobStatus.do`, the Curate page, `countCheck.do?job=N`, `dataExtract.do`. Created by the
application; record in `db/upgrade/8.113/2026-10-20-background-job.sql`.

**Status.** In use.

### `daily_update_step`

**Purpose.** The Daily update page (`dailyUpdate.do`, Brian Fisher, 2026-11-07): one row per step of each daily update
(the Scheduler's run at 05:00 Pacific), so the page shows which step runs, what comes next and how long each step
usually takes.

**Key.** (`run_start`, `step`). `step` is a key of `DailyUpdate.STEPS` (antcatImport ... countCheck, end); the row
`end` marks a completed run.

**Key columns.** `step_order`, `started`, `ended` (null while it runs), `result` (`ok`, `failed`, `skipped`; null while
it runs), `detail`.

**Written by.** `DailyUpdate` (marks in `Scheduler` and `UtilDataAction` set 1; `DailyUpdateDb`, on its own thread and
autocommit connection, never in the nightly transaction). **Read by.** `dailyUpdate.do` (page and `?format=json`); the
usual time of a step is the median of its ok rows in the last 7 completed runs. Created by the application; record and
undo in `db/upgrade/9.3.0/2026-11-07-daily-update-step.sql`. Rows older than 400 days are deleted at each run's start.

**Status.** In use (2026-11-07).

### `object_map`

**Purpose.** Pre-computed map data (the Google map function text) of a country, adm1, museum, group or taxon:
`geolocale_id`, `museum_code`, `group_id`, `taxon_name`, `google_map_function`, `title`, `subtitle`, `info`.

**Written by.** Set 5 (`ObjectMapDb.genObjectMaps`), uploads (the group's map), `UtilDataAction`. **Read by.** Map
pages (`ObjectMapDb.getMap`: `BigMapAction`, `OverviewAction`, `AdvancedSearchAction`).

**Status.** In use. On staging set 5 is skipped, so staging maps can be older than production's.

## 9. Accounts, groups and security

### `ant_group`

**Purpose.** Curator groups (institutions or teams that upload specimens and images). Renamed from `groups` in
`db/upgrade/8.0/2020-02-12.sql`.

**Key columns.** `id`, `name`, `abbrev`, `admin_login_id`, `upload_specimens` (the group's specimen records:
`specimen.access_group` = its id; a group counts as one with specimens when it is above 0), `first_specimen_upload`,
`last_specimen_upload`, `upload_count`.

**Written by.** The Groups manager (`GroupDb.saveGroup`, `updateGroup`, `deleteById`), uploads
(`SpecimenUploadDb.updateSpecimenUploadDate`, `UploadDb.updateGroup`; `upload_specimens` of the uploading group,
`GroupDb.updateUploadSpecimens`), `UploaderOnboarding`, and since 2026-11-11 the daily update, as the last statement
of set 3 (`GroupDb.recountUploadSpecimens`: `upload_specimens` of every group, written only where the stored number
is still the one the set read, so a number an upload wrote meanwhile stays; until then a change of a group's
specimens outside its own upload left the number stale until its next upload).

**Read by.** Group pages (`groups.do`, `group.do`), searches and admin queries that show the group name, the upload.
`upload_specimens > 0`: the upload groups in memory (`GroupMgr`, the group menu of the advanced search), the groups
`groups.do` lists and the group counts count (`GroupDb.getUploadGroups`, `GroupCountDb.LISTED_GROUPS_SQL`; the group
counts run in set 3 before the recount, so they list by the numbers of the day before), and the count check
(`admin.statistics`: each such group's number = its specimens).

**Numbers.** #85, #98.

**Status.** In use. Created in the repository only by `db/upgrade/8.115` (from production's columns). `name` is
varchar(100) on production; `upload.group_name` was varchar(64) until 2026-10-23, when it was widened to
varchar(100) to match (an 81-character group name had made an upload row insert fail; PR #232 cut it in code).

### `group_count`

**Purpose.** Today's numbers of each upload group's specimens (Brian Fisher, 2026-10-22, question Q13 in
[numbers.md](numbers.md)): what groups.do, group.do and curator.do show, instead of the numbers written at the
group's last upload (`upload` keeps those, and the upload reports show them).

**Key.** `group_id` (`ant_group.id`), one row per group (numbers 0 when it has no specimens). Row `group_id = 0`
(`GroupCountDb.ALL_GROUPS`, since 2026-10-22, Q8) is the Totals row of groups.do: the specimens of every listed group
together, so a species, genus, collection or locality found by two groups counts once.

**Key columns.** `specimens`, `collections`, `localities`, `ungeoreferenced`, `flagged`, `subfamilies`, `genera`,
`species` (the rule of `GroupCountDb.countColumns`, also used by `UploadDb.getCounts`; since 2026-10-22, Q8, `species`
counts distinct full names of species and subspecies of the five counted statuses, ants, identified to genus), `counted`
(time of the nightly count).

**Written by.** Nightly set 3 (`GroupCountDb.recountAll`). Created by the application (`CREATE TABLE IF NOT EXISTS`,
`GroupCountDb.createTable`); to undo, `drop table group_count` (the pages then show the last upload's numbers again).

**Read by.** `GroupCountDb.apply` (groups.do, group.do, curator.do), `GroupDb.getUploadGroups` (order of groups.do),
`NumberChecks.adminGroups` (`admin.groups`).

**Numbers.** #83, #86 to #88, #91.

**Status.** In use (2026-10-22).

### `login`

**Purpose.** User accounts (curators, admins, uploaders).

**Key columns.** `id`, `name` (login name), `email`, `first_name`, `last_name`, `password` (a
`pbkdf2_sha256$iterations$salt$hash` string since `db/upgrade/8.107`, 2026-10-14; never plain text), `group_id`,
`is_admin`, `is_upload_specimens`, `is_upload_images`, `last_login`, `created`, `session_version` (raised to end
all sessions), `must_reset`, `inactive`, `inactive_since` (`db/upgrade/8.112`).

**Written by.** `LoginDb.saveLogin`, `updateLogin`, `updateLastLogin`, `changePassword`, `PasswordResetDb`,
`InactiveAccountDb`, `UploaderOnboarding`, `EditLoginAction`, `LoginEdit`. **Read by.** Login, curator pages
(`curators.do`), `LoginMgr`, `RememberMeMgr`.

**Numbers.** #80 to #84 (counts kept per login, computed at startup from `upload`, `image_upload`,
`description_edit`, `description_hist`).

**Status.** In use. Staging's copy is scrubbed after each refresh (`tools/staging/scrub.sql`).

### `login_project`

**Purpose.** Which projects (`login_project`: `login_id`, `project_name`) and countries (`login_country`, heading
below: `login_id`, `country`) a curator may edit the species lists of.

**Written by.** `LoginDb.updateLoginProjects`, `updateLoginCountries`, `ProjectDb.updateProjects`. **Read by.**
`LoginEdit`, `InactiveAccountDb`, `PasswordResetDb.getCampaignAccounts`.

**Status.** In use.

### `login_country`

Countries a curator may edit, see [`login_project`](#login_project). In use.

### `password_reset`

**Purpose.** One row per emailed password reset (or reactivation) link: `login_id`, `token_hash` (SHA-256 of the
token; the token itself is never stored), `created`, `expires`, `used_at`, `requested_ip`.

**Written by.** `PasswordResetDb.insertToken`, `consumeToken`, `invalidateOutstanding`. **Read by.**
`PasswordResetDb` (rate limits, `findValidLoginId`). Created by the application; record in `db/upgrade/8.108`.
Emptied on staging by `scrub.sql`.

**Status.** In use.

### `remember_token`

**Purpose.** "Keep me logged in": one row per remembered browser (`login_id`, `selector`, `token_hash`,
`prev_hash`, `rotated`, `session_version`, `user_agent`, `created`, `last_used`, `expires`).

**Written by.** `RememberTokenDb` (insert, rotate, delete), `InactiveAccountDb`. **Read by.**
`RememberTokenDb.findBySelector`. Created by the application; record in `db/upgrade/8.109`.

**Status.** In use.

## 10. Site operation

### `server`

**Purpose.** One row of server switches: `is_down_time` (the site shows a downtime notice), `debug`.

**Written by.** `ServerDb.toggleDownTime`, `setServerDebug` (`serverStatus.do`). **Read by.** `ServerDb`,
`SessionRequestFilter`, `ServerStatusAction`, `WorldantsUploadDb`.

**Status.** In use.

### `operation_lock`

**Purpose.** An old lock that kept two long operations from running together (`operation`, `locked`, `curator`,
`curator_id`, `duration_millis`, `unlock_op`).

**Written by.** Nothing. **Read by.** Nothing since 2026-11-09: the Server Status row "Is Image Upload locked" and
the classes `OperationLock` and `OperationLockDb` were removed (Brian Fisher). Image uploads went one file per
request on 2026-10-17 and nothing had set the lock since; Server Status now shows "Image upload in progress" from
`BusyStatus`, and uploads use the upload flag and `BackgroundJobs`.

**Status.** Unused; the table is kept for now. Candidate for removal (drop it in a `db/upgrade` script).

### `long_request`

**Purpose.** Requests that took long, and the cache of slow pages (`url`, `dir_file`, `millis`, `cache_type`,
`cached`, `is_bot`, `is_logged_in`, `busy_connections`, `request_info`).

**Written by.** `AntwebCacheMgr` (`insertLongRequest`, `reCacheItem`, `deleteOldLongRequests`, ...). **Read by.**
`AntwebCacheMgr` (browse, description, field guide and taxa pages).

**Status.** In use.

### `admin_alerts`

**Purpose.** Messages for admins shown on admin pages until acknowledged (`alert`, `acknowledged`, `created`).

**Written by.** `AdminAlertMgr.add`, `remove`, `removeAll`. **Read by.** `AdminAlertMgr.loadAlerts`, admin query.

**Status.** In use.

### `user_agent`

**Purpose.** User agents (browsers and bots) seen by the site (`user_agent`: `name`, `created`) and the allowed
ones (`user_agent_whitelist`, heading below).

**Written by.** `UserAgentDb.saveAgent` (`SessionRequestFilter`). **Read by.** `UserAgentDb.getKnownAgents`,
`flagWhiteList`.

**Status.** In use.

### `user_agent_whitelist`

User agents marked as allowed, see [`user_agent`](#user_agent). Written and read by `UserAgentDb`. In use.

## 11. Reference tables loaded once

### `country`

**Purpose.** Old list of country names and ISO codes (`name`, `iso_code`), from `db/upgrade/4.49` (2012).
`un_country` (heading below: `name`, `un_region`, `un_subregion`, `bioregion`, 2015) and `adm1` (`name`) are the
same kind of list. Countries and adm1s now live in `geolocale`.

**Read by.** `CountryDb.populate` and `Adm1Db.populate`, which nothing calls (the call in `SpecimenUploadParse` is
commented out); `un_country` also by the admin query `importedCountryData`. **Written by.** Nothing.

**Status.** `country` and `adm1`: unused (only uncalled code reads them); `un_country`: admin query only.
Candidates to drop together with `CountryDb`, `Adm1Db` and the query.

### `un_country`

See [`country`](#country). Admin query only.

### `adm1`

See [`country`](#country). In the 2021 table list; no CREATE in the repository; read only by the uncalled
`Adm1Db`. Unused.

### `country_bioregion`

Old mapping of countries to bioregions (older than the upgrade scripts; `db/upgrade/3.0.7` updates it, 2010). In the 2021 table list. No SQL in the code.
Unused; candidate to drop (replaced by `geolocale.bioregion`).

### `lookup`

Handle-value pairs from `db/upgrade/6.10` (2016). No SQL in the code (the word "lookup" in the code is the specimen
list lookup page, not this table). Unused; candidate to drop.

### `antwiki_taxon_country`

**Purpose.** Country records of names imported from AntWiki (`db/upgrade/5.37`, 2015). Read only by
`AntwikiTaxonCountryDb`, which nothing calls. Unused; candidate to drop.

### `antwiki_valid_taxa`

Lists of valid (`antwiki_valid_taxa`) and fossil (`antwiki_fossil_taxa`, heading below) names imported from
AntWiki in 2016 (`db/upgrade/6.10`). Two admin queries compared them with AntWeb's names; nothing updates them,
so the comparison was with 2016 data, and the queries were removed on 2026-10-22. Unused; candidates to drop.

### `antwiki_fossil_taxa`

See [`antwiki_valid_taxa`](#antwiki_valid_taxa).

### `ancillary`

Old "ancillary" pages (title, file name, contents, project), from before 2011. Its only reader, the admin query
`ancillaryFiles`, was removed on 2026-10-22. Unused; candidate to drop.

### `taxon_country`

Old per-country name records. `db/upgrade/6.16/2017-01-16.sql` backs it up (`taxon_country_bak`) and drops it,
but production still has it (2021 table list; snapshot of 2026-10-22: `taxon_name`, `country`, `project_name`,
`created`), so the drop was not run. No SQL in the code (a comment in `SpeciesListUpload` still mentions it). Unused; candidate
to drop.

## 12. Views

Views are stored queries. Only two are used. Production has these 7 (snapshot of 2026-10-23; the eighth,
`darwin_core_2_test`, was dropped that day, section 13). `tapir_specimen`
(2012, TAPIR, retired) and `image_count` (2012) were views in the upgrade files but production has neither view
(it has a table named `image_count`, section 13); `db/upgrade/8.115` drops them where they exist.

### `api3_1_specimen`

Specimen records joined to their taxon, with Darwin Core names (`occurrenceId`, `specimen_code`, `taxon_name`,
`fossil`, `taxon_status`, `ownerInstitutionCode`, ...). Last defined in `db/upgrade/8.77/2022-06-19.sql`. **Read
by** the API v3.1 (`api.py`, `__tablename__ = 'api3_1_specimen'`): `/specimens` and `/measurements`. In use. A new
`specimen` column reaches the API only if this view is redefined.

### `taxon_image`

Images joined to specimens and taxa, defined in `db/upgrade/8.77/2022-06-19.sql`. **Read by** the API
(`__tablename__ = 'taxon_image'`, `/taxaImages`). In use.

### `api3_specimen`

Older API view (`db/upgrade/7.9`, redefined in `8.56`). No reader. Unused; candidate to drop.

### `darwin_core_2`

Darwin Core view of the specimens (`db/upgrade/7.0`). **In use, by a reader outside this repository:** the Academy's
IPT (ipt.calacademy.org, resource `antweb`) publishes AntWeb to GBIF every Monday at 12:00 Pacific from
`select * from darwin_core_2` (44 columns) and `select * from darwin_core_multimedia`, read from a copy of this
database kept at the Academy (restored from the daily dump, about a day and a half behind; found 2026-11-11). The
IPT maps the columns by position: do not drop the view, and do not change the number, order or names of its columns.
No code in the repository reads it (a commented-out test in `api.py` mentions it).

### `darwin_core_3`

As `darwin_core_2` (`db/upgrade/8.77`). No reader. Unused.

### `darwin_core_multimedia`

Darwin Core multimedia view: one row per image (`db/upgrade/8.77`, redefined by
`db/upgrade/9.4.0/2026-11-11-darwin-core-multimedia-medium.sql`). **In use:** the image rows of the GBIF archive, read
by the Academy's IPT as `darwin_core_2` above (ten columns, mapped by position). Since 2026-11-11 (Brian Fisher) the
address is the medium image at static.antweb.org (`.../<code>_<shot>_<number>_med.jpg`, as `SpecimenImage.getMedium`;
it was the `_high.jpg` address of www.antweb.org, which the bot shield refused to GBIF); who wants a larger view comes
to AntWeb through the link to the specimen's page. Nothing else changed: the rights holder is the image's copyright
line. Test:
`tests/unit/test_gbif_image_view.py`.

### `tempgeoview`

A temporary view over three geolocale rows (`db/upgrade/6.16`, 2017). No reader. Obsolete; candidate to drop.

## 13. Obsolete and backup tables

None of these is read by the code (search of `src/`, `web/`, `api/`, `bin/` for SQL naming the table, 2026-10-22).
Nothing is dropped without Brian's yes. Before dropping one: confirm it still exists (the snapshot query in the
introduction), dump it to `/mnt/backup` (`mysqldump ant <table> | gzip > /mnt/backup/<table>-<date>.sql.gz`), drop
it on staging, then on production, then refresh the snapshot and remove it here and from `LIVE_ONLY_UNUSED` in
`tools/datamodel/list_tables.py`. The drop of 2026-10-23 (docs/runbook.md, "Drop the old unused tables") is the worked
example.

### Tables the repository's SQL knows

| Table | Made | Evidence |
|---|---|---|
| `user_agentbak` | 2023-01-17, `db/upgrade/8.85` | copy of `user_agent` before it was emptied |
| `team_member` | 2011, `db/upgrade/4.3` | an old staff table with images in the database; the team page (`web/team/staff.jsp`) is static HTML; Brian's to-do list plans to drop it about 2026-10-27 |

### `user_agentbak`

Backup, see the table above. Drop proposed.

### `team_member`

Obsolete, see the table above.

### Backups of the non-ant re-filing (2026-11-08)

Made by `db/upgrade/9.3.1/2026-11-08-nonant-family-placeholder.sql` (non-ants filed under "(formicidae)" re-filed under their family; the rollback is in the file's header). **Backup, drop after about 2026-12-08.**

### `nonant_fix_20261108_specimen`

The re-filed specimens before the change (code, taxon_name, subfamily, genus, species, subspecies, status, family): the rollback restores from it.

### `nonant_fix_20261108_work`

Each re-filed specimen with its old and new name parts.

### `nonant_fix_20261108_newtaxa`

The taxon rows the change added (copies of the old rows under the new names).

### `nonant_fix_20261108_oldtaxa`

The old taxon rows no specimen used any more, removed by the change.

### `nonant_fix_20261108_proj_taxon`

The list rows of those old names, removed.

### `nonant_fix_20261108_geolocale_taxon`

The place rows of those old names, removed.

### `nonant_fix_20261108_bioregion_taxon`

The bioregion rows of those old names, removed.

### `nonant_fix_20261108_museum_taxon`

The museum rows of those old names, removed.

### `api_key`

Free registered API keys (step 6, decided by Brian Fisher 2026-11-07/08; created by `db/upgrade/9.4.0/2026-11-08-api-keys.sql`). One row per key: who registered (name, email, institution, project), level (registered, collaborator, admin), status (pending until the email link is followed, active, revoked), limits per key (NULL = the level's default), dates. The key is never stored: only its SHA-256 (`key_hash`) and its first characters (`prefix`) for display; the email confirmation token likewise only as a hash. Written by the API through its own login `antweb_api_usage`, which may write only `last_used` here (and read only the key lookup columns: `id, key_hash, level, status`, the four limits, `last_used`), `api_usage_daily` and `api_rate`. The API v4 (`api/v3.1/api_keys.py`) reads the key's level, status and limits here on every keyed request and sets `last_used` (at most once a minute). Registrations are written by the web application (apiKey.do, apiKeyConfirm.do; changes on the admin page apiKeys.do; `home/ApiKeyDb`, which also creates the table at startup if missing). While a registration is pending, `prefix` and `key_hash` hold random stand-ins (`p_...`), because both columns are required and unique; the key is made when the link is followed.

### `api_usage_daily`

Requests, records and refusals (HTTP 429) per API key and day; `key_id` 0 = all requests without a key. Read by the admin page with the registrations list (Brian: who registered and what they did).

Since PR 3 (2026-11-08) also the daily limits of keyed requests in API v4: a request is added to its key's row of the day (UTC) before it is answered, its records are reserved there and the unused part given back afterwards, so paging with `offset` stops at the key's records a day (`api/v3.1/api_keys.py`).

### `api_rate`

Short-lived counters of the API v4 limits (step 6 PR 3, decided by Brian Fisher 2026-11-08; created by `db/upgrade/9.4.0/2026-11-08-api-rate.sql`), shared by the three gunicorn workers of the API container. One row per caller and period: `bucket` is `key:<api_key.id>` or `ip:<SHA-256 of the visitor's IP with a salt of the day>` (the IP itself is never stored), `period` `m` is the minute starting at `start` (requests a minute, keys and visitors without a key), `d` the UTC day (requests and records a day of visitors without a key; keys count their days in `api_usage_daily`). The API deletes rows older than two days (index on `start`). Written only by the login `antweb_api_usage` (select, insert, update, delete on this table). Not for reports: use `api_usage_daily`.

### Dated backups on production (October 2026)

Copies made by hand on production before a change in October 2026 (the to-do list of the AntWeb project records
each change and, for most, the date to delete the copy). They are in the snapshot of 2026-10-22, not in the
repository's SQL (CI allows them by name: `_bak_`, `_backup_`, `_deleted_` or a date at the end). Status of each:
**backup, drop after the date given** ("about" dates are from the to-do list; the others are 30 days after the date
in the name, as no date was set).

| Table | What it keeps | Drop after |
|---|---|---|
| `login_spam_deleted_2026_10_14` | the 9,715 spam logins deleted on 2026-10-14 | 2026-11-13 |
| `login_deleted_2026_10_16` | the testLogin row removed in the account cleanup of 2026-10-16 | 2026-11-15 |
| `login_project_backup_2026_10_16`, `login_project_backup_3yr_2026_10_16` | `login_project` rows before the account cleanup (admins removed; curators unused for 3 years) | 2026-11-15 |
| `login_project_deleted_2026_10_16` | the `login_project` rows that cleanup deleted | 2026-11-15 |
| `login_rights_backup_2026_10_16`, `login_rights_backup_3yr_2026_10_16` | login rights (admin, upload, group) before the same cleanup | 2026-11-15 |
| `login_project_20261018` | orphan curator-project rows deleted on 2026-10-18 (projects no longer in `project`) | about 2026-11-18 |
| `specimen_badcode_backup_20261018` | four specimens with odd codes deleted on 2026-10-18 (groups 57 and 52) | about 2026-11-18 |
| `geolocale_taxon_bak_20261019`, `proj_taxon_bak_20261019` | the regional and project lists before the lost morphospecies were restored (2026-10-19) | about 2026-11-19 |
| `image_upload_bak_20261019` | `image_upload.created` before the upload dates were corrected (2026-10-19; the undo is in the to-do list) | about 2026-11-19 |
| `ant_group_abbrev_bak_20261020` | `ant_group.abbrev` before the group short names were set (2026-10-20) | about 2026-11-20 |
| `image_upload_license_bak_20261029`, `license_bak_20261029` | the stored licence texts before they were set to CC BY 4.0 (made by the application at its first start with LicenseUpdateDb, 2026-10-29; rollback in db/upgrade/8.115/2026-10-29-license.sql) | about 2026-11-29 |

The run-time backups `login_inactive_backup_20261018` and `description_sanitize_backup_20261016_200412` on
production are the tables of the two patterns below (to-do list: delete about 2026-11-18 and 2026-11-16).

After dropping dated backups on production, refresh the snapshot (introduction) in a pull request that also removes
their sections here: until then CI keeps asking for a section for each table the snapshot has.

### `login_spam_deleted_2026_10_14`

Backup, see the table above.

### `login_deleted_2026_10_16`

Backup, see the table above.

### `login_project_backup_2026_10_16`

Backup, see the table above.

### `login_project_backup_3yr_2026_10_16`

Backup, see the table above.

### `login_project_deleted_2026_10_16`

Backup, see the table above.

### `login_rights_backup_2026_10_16`

Backup, see the table above.

### `login_rights_backup_3yr_2026_10_16`

Backup, see the table above.

### `login_project_20261018`

Backup, see the table above.

### `specimen_badcode_backup_20261018`

Backup, see the table above.

### `geolocale_taxon_bak_20261019`

Backup, see the table above.

### `proj_taxon_bak_20261019`

Backup, see the table above.

### `image_upload_bak_20261019`

Backup, see the table above.

### `ant_group_abbrev_bak_20261020`

Backup, see the table above.

### `image_upload_license_bak_20261029`

Backup, see the table above.

### `license_bak_20261029`

Backup, see the table above.

### Run-time backups

The two run-time backups below are made by the code on purpose and are part of an undo; they should be dropped
after a retention period that Brian sets (not decided yet).

### `login_inactive_backup_*`

`login_inactive_backup_YYYYMMDD`: a copy of the `login` rows an admin made inactive on that day
(`/inactiveAccounts.do`, `InactiveAccountDb`, `InactiveAccounts.backupTableName`), for the undo. Run-time backup.

### `description_sanitize_backup_*`

`description_sanitize_backup_YYYYMMDD_HHMMSS`: the rows of `description_edit`, `description_homonym` and
`object_edit` before the admin description sanitizer changed them (`SanitizeDescriptionsAction`), with the reasons
and the new content. Run-time backup.

### Dropped already

The upgrade scripts drop these, and production does not have them (snapshot of 2026-10-22): `groups` (renamed
`ant_group`), `image_catalog`, `image_catalog2`, `imagebak`, `object_edit20151210`, `proj_taxon20160804`,
`proj_taxon20160809`, `proj_taxonprod`, `project20160804`, `project20160809`, and the views `dwc_image`,
`dwc_specimen`, `valid_taxa`. `db/upgrade/8.115` (2026-10-22) drops, where they exist, the tables and views the
repository described but production no longer had: `command` (2014, `db/upgrade/5.18`, never read),
`description_edit_plazi20150601` (2015 copy of the Plazi page texts), `proj_taxon20170422` and `project20170422`
(2017 copies), `favorite_images_bak`, `similar_species_bak`, `taxon_country_bak` (2017 copies), `taxon_prop20170617`,
`museumbak`, `login_project_bak`, and the views `tapir_specimen` and `image_count`.

On 2026-10-23 (Brian's yes of 2026-10-22) the 14 old tables and 1 view that production had, that no file in the
repository created (or that an upgrade file dropped without being run there) and that nothing read, were archived to
`/mnt/backup/archive/old_tables_20261023.sql.gz` (structure and rows of the 14 tables, and the view's definition;
the same file on staging) and dropped by `db/upgrade/8.115/2026-10-23-drop-old-tables-widen-group-name.sql`, staging
first, then production (docs/runbook.md, "Drop the old unused tables (2026-10-23)", also how to restore them). They
were: the view `darwin_core_2_test` (a test copy of `darwin_core_2`, the Darwin Core export view over `specimen`; its
definition is also pasted in `db/upgrade/8.56/2021-06-21.sql`, a file that says it was not executed), and these
tables (`proj_taxont` is `proj_taxonT` on production, with a capital T):

| Table | Columns (production) | What it seems to be |
|---|---|---|
| `afro_types_tmp` | `antcat_id`, `valid_genus`, `valid_species`, `valid_subspecies`, `description_year`, `type_country`, `multi_country_types` | a temporary list of Afrotropical names with the country of their type, for a one-off analysis |
| `artist_copy` | `uid`, `artist`, `created`, `active`, `artist_orig` | a copy of the artist list made while artist names were cleaned up (`artist_orig` = the old name) |
| `description` | `taxon_name`, `title`, `content`, `rankfocus`, `proj_name` | the taxon page text before 2010; `description_edit` was made as a copy of it (`db/upgrade/3.1`, `3.3`) and replaced it |
| `favorite_images` | `taxon_name`, `specimen`, `project_name`, `created`, `access_group`, `access_login` | the old choice of a taxon's favorite specimen images; `db/upgrade/6.16` (2017) copies it to `favorite_images_bak` and drops it, but production still has it |
| `groups_project` | `group_id`, `project_name` | the pre-2011 link of curator groups to projects (`login_project` was made from it in `db/upgrade/4.1.1`); dropped by `db/upgrade/6.16`, still on production |
| `homepage` | `content_type`, `content` | pieces of the old home page text (`db/upgrade/5.0.10`, 2013, updates it); the home page no longer reads it |
| `image_backup` | the columns of `image` | an undated copy of `image` (it has `image_upload_id`, so made after 2019) |
| `image_count` | `subfamily`, `genus`, `species`, `project_name`, `the_count` (all tinyint) | a table that replaced the 2012 view of the same name (images per name and project); the tinyint columns suggest it was made from an empty result; no reader (the code's `image_count` is a column of other tables) |
| `image_count_materialized` | `subfamily`, `genus`, `species`, `project_name`, `the_count` | a stored copy of the 2012 `image_count` view; dropped by `db/upgrade/5.1.19` (2013), still on production |
| `junkspec` | `code`, `taxon_name`, name parts, `other`, `type` | specimen rows set aside during an old cleanup |
| `proj_taxont` | the columns of `proj_taxon` (named `proj_taxonT` on production, with a capital T) | a temporary copy of `proj_taxon` |
| `similar_species` | `taxon_name`, `similar_species`, `proj_name` | old "similar species" lists; `db/upgrade/6.16` copies it to `similar_species_bak` and drops it, still on production |
| `synonymy` | `taxon_name`, `synonym_name` | the synonym list from before the AntCat import; only `TaxonDb.javaBak` (not compiled) names it |
| `temp_image_artist` | `filename`, `specimencode`, `author_name`, `date_upload`, `image_of_id`, `shot_type`, `shot_number` | a temporary import of image photographers, used to fill `image.artist` |

## 14. Findings

From writing this page (2026-10-21), updated with the live snapshot (2026-10-22). Each needs a decision unless it
says done.

1. **The live schema was not in the repository.** Done 2026-10-22: the snapshot (names and types) is committed and
   `db/upgrade/8.115` brings the repository's SQL to it; CI and the daily count check keep them together (see the
   introduction). Still missing: keys, indexes, NOT NULL and defaults of the tables no file created before 8.115
   (`project`, `proj_taxon`, `image`, `ant_group`, `artist`, `copyright`, `group_image`, ...). Proposal: commit a
   `mysqldump --no-data` of production as `db/schema.sql` (structure only, no data).
2. **Differences found by the snapshot** (all recorded in `db/upgrade/8.115`): `taxon.subfamily_count`,
   `genus_count`, `species_count`, `specimen_count` exist on production (the API /taxa reads them, numbers.md #103;
   nothing writes them); `taxon_country`, `favorite_images`, `similar_species`, `groups_project`,
   `image_count_materialized` were dropped by upgrade files that were not run on production (the last four were
   finally dropped on 2026-10-23, section 13); `image_count` was a table, not a view (dropped 2026-10-23); columns the code uses that no file added (`login.upload_as`, `image_uploaded.specimen_data_exists`,
   `specimen.is_male`, `is_worker`, `is_queen`, `ant_group.last_specimen_upload`, `image.source_table`, `has_tiff`,
   `shot_number`, ...). No code reads a column or table production lacks: the four columns
   only the repository had (`bioregion.biogeographicregion`, `geolocale_taxon.modified`,
   `project.endemic_species_count`, `specimen.is_endemic`) are named only in comments or commented-out code.
3. **Column sizes that do not match between tables:** `ant_group.name` varchar(100), `upload.group_name`
   varchar(64) (an 81-character group name made an upload row insert fail; PR #232 handled it in code). Done
   2026-10-23: `upload.group_name` widened to varchar(100) (`db/upgrade/8.115/2026-10-23-drop-old-tables-widen-group-name.sql`). (Harmless the other way:
   `LoginEdit.MAX_UPLOAD_AS` says `login.upload_as` is varchar(100); production has varchar(128).)
4. **Tables nothing reads:** `license`, `artist_group`, `country_bioregion`, `lookup`, `antwiki_taxon_country`,
   `taxon_country`, `team_member`, `user_agentbak`, and 5 of the 7 views (section 13; the 14 old production-only
   tables and 1 view were dropped on 2026-10-23); the 13 dated backups of October 2026 have drop dates. `country`, `un_country`, `adm1` are read only by
   classes nothing calls. `operation_lock` is unused since 2026-11-09 (neither read nor written; candidate for removal).
5. **Columns written or kept that no SQL in the code names:** `geolocale.georanktype`, `georanktypeloc`,
   `woe_id`; `geolocale.specimen_local_count`, `geolocale_taxon.specimen_local_count` (added in 2018,
   `db/upgrade/7.9`), also on `museum` and `bioregion` (production); `specimen.speciesauthor`; `taxon.old_speciesgroup`.
   (Search of the string literals of the Java, JSP and API code; a `select *` still returns them.)
6. **Numbers with unclear sources**, from numbers.md: API /taxa counts (#103, columns with no writer); the upload
   and group Species counts (#88, B14: distinct epithets); curator counts computed only at startup (#80 to #84,
   B22). Nothing in this review adds to that list.
7. **No foreign keys.** Every link is by value; a misspelled country in `specimen.country` or a deleted name
   leaves rows that count nowhere. The count checks (`CountInvariants`) cover the totals, not the links.
