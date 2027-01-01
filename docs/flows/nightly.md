# The nightly run: Scheduler and sets 1 to 5

Read from the code on master at commit 5b0c1d5 (2026-10-18). Paths are relative to the repo root; Java classes are under `src/org/calacademy/antweb/`. Durations are the ones written in code comments (production, older measurements) and should be read as rough. "Check" means the code suggests it but it should be confirmed on staging or in the logs.

## In plain words

Every morning at 5:00 Pacific, AntWeb recomputes everything that depends on names and specimens, in five steps ("sets") that run one after the other and take until about 8 AM:

1. **Set 1, names and CAS specimens:** load the AntCat catalog ([antcat-to-antweb.md](antcat-to-antweb.md)), then upload the CAS specimens from TaxonWorks ([specimen-upload.md](specimen-upload.md) section 5), then (when switched on) move existing specimens whose name AntCat has changed to the current valid name ([antcat-to-antweb.md](antcat-to-antweb.md) section 7). Can take up to about two hours because it waits for TaxonWorks.
2. **Set 2, countries and states:** remove names nobody uses any more, rebuild the country and adm1 species lists from the specimens, recount every country and adm1.
3. **Set 3, projects, museums, bioregions:** recount projects, rebuild museum and bioregion lists and counts, move list entries to current valid names, mark species with type specimens.
4. **Set 4, images:** count images for every taxon, then for every place (country, adm1, island, region, subregion, project, museum, bioregion) its Images, the images of each view and its Imaged specimens, straight from the image table (since 2026-10-20). Since 2026-11-09 no image number counts the images of red-flagged specimens (Brian Fisher; [numbers.md](../numbers.md) section 5); the "Set 4 done" line says so (`StatisticsDb.RED_FLAG_IMAGES_RULE_LOG`).
5. **Set 5, maps and checks:** drop default-specimen choices that no longer fit, rebuild the map data of countries, adm1s, museums and groups, reload all caches (the tidying of project lists moved to set 2 on 2026-11-12: it removed rows the earlier sets had counted).

While a set runs, specimen uploads are refused ("re-computation process"). Since 2026-10-18 the container is **not** restarted after the run (it used to be, around 8 AM); a restart only happens if set 1 is still running after 3.5 hours, or if an admin asks for one. On staging, set 5 is skipped because the 4 GB droplet runs out of memory; the caches are reloaded instead.

---

## 1. How the run starts

| Piece | Code | What |
|---|---|---|
| Timer | `util/SessionRequestFilter.runTask()` (line 325), `nextLaunchTime()` (line 338), `scheduleNextRun()`, `CustomTask` (line 358) | At startup (filter `init`), a `java.util.Timer` is set for the next 05:00:00 in the JVM's time zone (Pacific). Each run schedules the next one, also after a failure. Not in dev mode. |
| Launch hour | `Scheduler.LAUNCHTIME = 5` (line 33) | |
| TaxonWorks early request (2026-11-10) | `TaxonWorksNightly.scheduleEarlyRequest` (from `runTask()`), `earlyRequest()` | 04:35, 25 minutes before the run: the CAS archive's download link is requested once so that TaxonWorks builds a fresh archive before set 1 reaches the upload (a request only; one line "TaxonWorks early request: ..." in compute.log; off without `etc/taxonworks.properties`). See [specimen-upload.md](specimen-upload.md) section 5, step 5 (it only helps once the TaxonWorks project's maximum archive age is under one day). |
| Admin, by hand | `schedule.do?action=run` (`WEB-INF/struts-config.xml` line 603), optionally `&num=1..5` for one set | `Scheduler.execute()` (line 84): admin only, POST confirmation (`PostOnly.confirm`), then the same `doAction()`; the browser waits for the whole run. |
| One set, by hand | `utilData.do?action=set1` ... `set5` (struts line 588) | `UtilDataAction` directly: admin, POST confirmation (line 109). `utilData.do?action=<step>` runs one step of a set (the list in `UtilDataAction.ACTIONS`, line 46). |

The secure code: `Scheduler.doAction()` creates a one-time 128-bit code (`AntwebUtil.getSecureCode()`) and calls `http://localhost:8080/utilData.do?action=setN&param=allow&secureCode=...` on the container itself (`AntwebProps.getThisDomainApp()`). `UtilDataAction` accepts the call without a login when the code matches (`isSecureCode`, line 100). The code is cleared at the end of the run (`resetSecureCode()`).

## 2. `Scheduler.doAction()` (line 138)

1. Wait until `ServerStatusAction.isReady()` (checks every 60 seconds in production).
2. If `UtilDataAction.isInComputeProcess()`: log "Already in compute proceess" to compute.log and stop.
3. Set the compute flag to "run", log "Begin run" (compute.log).
4. For each set in order: `Scheduler.runSet()`, `HttpUtil.fetchUrl(url, SET_READ_TIMEOUT_MS)` with a 4-hour read timeout (line 40; before #62 the 5-minute default made set 1 time out every night). **A failed set stops the run** (Brian Fisher, 2026-10-27): the answer is an "Unexpected error" page or the set's own error "Error. The work not yet saved was undone for action:setN ..." (`UtilDataAction.handleException()`, the set's open work rolled back; steps that commit part way keep their part; until 2026-11-02 the text said "No changes made"; `Scheduler.setFailure()`), or the call itself failed (`IOException`: timeout, connection refused). Then the remaining sets and every step of 6 below are skipped, compute.log gets "Scheduler FAILED in set N after M mins: <reason>. The remaining sets and the steps after the run were skipped.", and the administrators get an admin alert ("Nightly: Scheduler FAILED ...") and an email to antweb@antweb.org ("AntWeb: tonight's nightly run stopped (a set failed)"; `Scheduler.notifySetFailed()`). A run started by hand (`schedule.do`) then ends as "Did not complete". Until 2026-10-27 only "Unexpected error" stopped the run (a text no set answers with), so a failed set was followed by the others and compute.log said "completed". What the failed set and the sets before it committed stays; the counts the later sets write are not updated that night. Test: `UploadNightlyDecisionsTest#testFailedSetIsRecognised`.
5. Staging (`AntwebProps.isStageMode()`, full run only): set 5 is skipped and "set5 skipped on staging (memory)" is logged (line 230).
6. End of a full run (`num == 0`, line 250):
   - first (since 2026-10-22) the log size check (`LogSizeCheck.run`): compute.log "Log size check: ok", or the list of log files over 1 GB and a disk over 85%, also added as an admin alert and emailed to antweb@antweb.org (runbook, "Log sizes and rotation");
   - then (since 2026-11-18) the box check (`BoxCheck.run`, step "Box check" of the daily update): compute.log "Box check: ok", or the states whose stored box flags at least 10 and at least 20% of their own specimens with coordinates as out of bounds (the upload check, box plus 0.2 degree), worst first; the step then ends yellow (one email per run) and an admin alert is added at most once a week. Fix: the bounding box fixed of the state in the Geolocale Manager (runbook, "A state's box flags correct specimens"). Since 2026-11-19 the same step lists the pairs of valid states of one country written alike ("DUPLICATE STATES: ...", the rule of the upload, `GeolocaleMgr.adm1SpellingKey`) and then also ends yellow: make one an old name of the other (untick Valid, set Valid name); the Geolocale Manager refuses to make such a second state valid (`EditGeolocaleAction.duplicateState`);
   - `etc/scheduler.properties` has `nightlyRestart=true` (`isNightlyRestartOn()`, line 51, read now): `AntwebSystem.setIsRestart(true)`, compute.log "Nightly restart requested ... heap used ..."; the host restarts the container within 5 minutes (section 5);
   - otherwise: if set 5 was skipped, `AntwebMgr.populate(connection, true)` reloads all caches (line 261); compute.log "Nightly restart skipped (off ...) heap used ..." (memory is logged so slow growth can be watched).
7. Finally: compute flag cleared, secure code cleared, "End run" (compute.log).

## 3. `UtilDataAction` around each set

`execute()` (from line 60):

1. The action must be in `ACTIONS` (else 404).
2. Admin login, or the scheduler's secure code; a browser request must also pass the POST confirmation.
3. `setInComputeProcess(action)` (line 136): the flag now holds e.g. "set2"; it is cleared in `finally`. This is the flag that blocks curator uploads (`Check.compute`).
4. Connection from `longConPool`, auto-commit off (line 140); `doAction()`; `commit()` (line 154); any exception: `handleException()` (line 182) rolls back and answers "Error. No changes made for action:...".
5. A whole set is one transaction, except where the code commits on its own (set 1: see [antcat-to-antweb.md](antcat-to-antweb.md) section 4 and the TaxonWorks upload).

## 4. The sets step by step

Times are from comments in `UtilDataAction.doAction()` (production unless stated) and are old; compute.log has the real ones.

### Set 1 (line 222): names and CAS specimens, about 12 minutes plus up to 30 minutes of waiting plus the upload

| Step | Code | Writes |
|---|---|---|
| `worldantsFetchAndReload` | `SpeciesListUploader.worldantsFetchAndReload()`, then `ProjTaxonCountDb.childrenCountCrawl("worldants")` | see [antcat-to-antweb.md](antcat-to-antweb.md): `taxon`, `homonym`, taxonomic history, `proj_taxon`, `geolocale_taxon`, `bioregion_taxon`, `museum_taxon`, `worldants_upload` |
| `taxonFinish` | `TaxonDb.setSubfamilyChartColor()` (35 s) | `taxon` chart colours |
| TaxonWorks | `TaxonWorksNightly.run(connection, 30)` | CAS specimens, see [specimen-upload.md](specimen-upload.md) section 5 |
| name update | `UtilDataAction.nightlyNameUpdate()` -> `SpecimenNameUpdate.runLocked()`; setting `etc/name-update.properties` (no file = off); skipped if the AntCat import failed or an upload is running; commits on its own | `specimen` (apply mode), `specimen_name_update`, `taxon_set_parked`, `taxon` (apply mode: rows for morphospecies/indets moved with a synonym genus, since 2026-11-03); a second pass moves morphospecies and indets of synonym genera and names filed without a subfamily (`GenusSynonymRule`); a third pass moves a bioregion's morphospecies and indets by an approved old genus concept (table `genus_concept_rule`, approved on genusConceptRules.do from proposals made from AntCat's data; e.g. Mesoponera in the Afrotropical and Malagasy regions is Xiphopelta); see [antcat-to-antweb.md](antcat-to-antweb.md) section 7 |
| taxon parents (since 2026-10-22, B36 in [numbers.md](../numbers.md)) | `UtilDataAction.nightlyTaxonParents()` -> `TaxonParentDb.repair()`: every ant species and subspecies of a counted status that is its own current valid name and is identified to genus gets its genus row as parent, where that row exists; no genus row is ever made (names not identified to genus are left alone; names whose genus row is missing are listed in the log line, valid ones also in an admin alert at most weekly: an AntCat import problem); when it changed a row, recounts the worldants list and rebuilds Global (allantwebants); commits on its own; compute.log "taxon parents (B36): ..." | `taxon`, `proj_taxon` (worldants, allantwebants) |
| cache | `TaxonMgr.populate(connection, true, false)` | in-memory taxon cache |

### Set 2 (line 233): countries and adm1s, about 44 minutes

| Step | Code | What it computes / writes |
|---|---|---|
| `dataCleanup` | `TaxonDb.deleteSpeciesWithoutSpecimenOrAntcatSource()`, `deleteGeneraWithoutSpecimenOrAntcatSource()` (`home/TaxonDb.java`), `TaxonSetDb.dataCleanup()`, `home/BlankNameCleanup` | first puts back curator list rows parked on an earlier night whose name exists again (`CuratorTaxonSetDb.restore()`, table `taxon_set_parked`, since 2026-10-19). Blank names (Brian Fisher, 2026-10-29): the deletes below were written "not in (select taxon_name from specimen)", which deletes nothing as soon as one specimen has a NULL name (or subfamily or genus); `BlankNameCleanup` has blank-safe rules (NOT EXISTS; a specimen of blank name protects nothing, a blank name row is never deleted, a genus row without subfamily is left alone). The first run only previews them: it keeps the old rules and writes to compute.log the line "blank-name-safe cleanup preview (2026-10-29)" and, per cleanup, how many rows the old and the blank-safe rule delete now, with examples; from the next run (compute.log has that line) the blank-safe rules delete. `etc/cleanup.properties` with `blankNameCleanup=preview` keeps the old rules (and the nightly preview), `blankNameCleanup=on` starts the blank-safe rules at once. The same mode applies to the upload's cleanups (orphans of the group's source, indets without specimens). Then deletes species, subspecies and genera from `taxon` that are neither AntCat names (project `worldants`) nor used by any specimen; parks curator rows (sources curator, speciesList, speciesListTool, speciesListUpload) of `geolocale_taxon` and `proj_taxon` whose taxon is gone; deletes morphos without specimens from `geolocale_taxon` (source specimen; until 2026-10-29 also the curators' rows of the name) and `proj_taxon` (not curator rows); deletes `geolocale_taxon` rows without a taxon, and `proj_taxon` rows (not `worldants`) without a taxon |
| project list clean-up (set 2 since 2026-11-12) | `ProjTaxonDb.cleanupLists()` | takes the rows off project lists that go once their children are gone: `proj_taxon` rows with source `proxyspeciesListTool` that have no children in that project (`cleanupSpeciesListProxyRecords`), and genus rows of every project but `worldants` by the rule agreed with Brian Fisher on 2026-11-02, "A genus stays on a place's list only with a species row of that genus or a specimen of it there" (`verifyProjTaxon` -> `removeGenusRowsWithoutSpeciesOrSpecimen`, one query per project: a species row is a row of the list whose name has the genus row as parent, the "<Genus> (indet)" name of specimens identified only to genus included; a project's specimens are those of its listed names, so there the species row decides; on the AntWeb-wide list a genus also stays while AntWeb has a specimen of it that is not red-flagged, `SpecimenDb.notRedFlagged`, read through the index `genus_species_idx`). The rebuild of the AntWeb-wide list at each upload applies the same method (`rebuildAllAntwebList`), so that list no longer gains a genus at an upload that the clean-up takes off the next morning; when a record cannot be written there (a lock wait timeout on `list_removal_log`), that genus row stays, with the source it had before the rebuild, the rows after it that need a record stay too, those that need none (put on the list by the rebuild itself) still go, and the upload goes on: this step takes the rows kept off the next morning and records them (review of #352, 2026-11-14; until then the first failure ended the rule for the whole list). Right after the data clean-up and before the first count of a project list (the Global recount below), on production and staging alike, so every number stored later in the run is counted from the lists as they stay. Until 2026-11-12 the two ran in set 5 (production only), after set 3 had stored the project totals and set 4 the statistics row: the removed rows were still in those numbers and the count check reported them every day (production 11-12, 6 rows removed: `place.totals.genus` fossilants 259 stored and 258 listed, allantwebants 536 and 535; `admin.statistics` proj_taxa 70,419 and 70,413). A genus row that loses its last species later in the same run (a synonym's row renamed to a valid name of another genus, `updateTaxonSets` below or set 3's rename) stays until the next daily update, on the list and in the numbers alike. Every row removed is recorded in `list_removal_log`, but not the same record day after day: the AntCat import puts the same fossil genera without species back on the Fossil Ants list every day (staging 2026-11-12: dissimulodorylus, pseudosirex, formicites, myrmicites) and this step takes them off every day, so the first record stands; a row with a curator's source, and a removal after a curator's own, are recorded again (`ListRemovalLog.recordWhereOnce`) (`ListRemovalLog`, jobs "list clean-up: genus with no species row or specimen" and "list clean-up: Species List Tool proxy row with no children"; Brian Fisher, 2026-11-03: no job deletes list entries without a record a curator can see). The record first, then the delete: a row whose record cannot be written (a lock wait timeout on `list_removal_log` while a Species List Tool save holds it, any other error) is not deleted, and that is an error of the step ("... no record could be written of the removal of <name> from the list of <project>, so the row is not deleted: ..."), which is rolled back as below; until 2026-11-12 the failure was logged and the row deleted without a record. The line names the rows by project and name, up to ten per project (administrators read compute.log in the Log Manager, `logMgr.do`): "Project lists cleaned: N names removed in S s; fossilants 1: <name>; madants 12: <ten names> and 2 more" (the numbers count names: a name whose row is on a list twice is one); The step has its own commit and rollback (`UtilDataAction.cleanProjectLists`, as the two recounts after it): the data clean-up's work is committed first, so a deadlock in here cannot undo it; after an error the step's own removals and records are rolled back and the line reads "Project lists cleaned: NOT done, no row removed (...)"; the set goes on, and the next daily update cleans the lists |
| `generateGeolocaleTaxaFromSpecimens` (12 min) | `GeolocaleTaxonDb.generateGeolocaleTaxaFromSpecimens()` (line 660) | deletes the specimen-derived rows of `geolocale_taxon` and inserts them again from `specimen` (country and adm1 of each specimen's `taxon_name`, valid names only, with their genus, subfamily and family rows; since 2026-10-29 also the genus row of every specimen of another counted status identified to genus, such as "Lividopone (indet)" or a morphospecies, without the name itself: `GENUS_ROWS_FROM_SPECIMENS_SQL`, compute.log "Set 2 done (...; genus rows from every specimen identified to genus (2026-10-29))"); removes rows listed in `geolocale_taxon_dispute` |
| `geolocaleCountCrawl` (30 min) | `GeolocaleDb.updateCounts()` (line 867) | for every live adm1, every valid country, subregion and region: child counts in `geolocale_taxon` (`GeolocaleTaxonCountDb.childrenCountCrawl`; since 2026-11-03 it first adds the missing parent rows, the genus row of every counted species and the subfamily row of every counted genus, `ParentRows`, B76; so do the counts of projects, museums and bioregions in set 3, whose "Set 3 done" line says so), `geolocale.specimen_count`, subfamily/genus/species counts (not `image_count` / `imaged_specimen_count` any more: until 2026-10-20 `image_count` was the sum of `geolocale_taxon.image_count`, read here before set 4 had filled those in again, so Madagascar showed 3,435 images instead of about 29,700; set 4 now writes both); then endemic and introduced flags (`calcEndemic`, `calcIntroduced`; since 2026-10-28 subregions and regions get the introduced flags of their countries and subregions, as endemic, `calcHigherIntroduced`) and colours. Since 2026-10-28 a genus row's Species and the place's Species count valid names and morphospecies only (docs/numbers.md section 5, counting rules). Logs "Populating Geolocales", "Adm1s populated", ..., to compute.log. **Specimens of a list name** (`geolocale_taxon.specimen_count`, `Geolocale.getCountSpecimensQuery()`): the list's species and subspecies rows are first set to 0 (since 2026-10-20; before, a name whose specimens were gone kept its old number), then counted: country, island, adm1: specimens collected there (`specimen.country` / `island_country` / `adm1`), countable status. **Regions and subregions** (since 2026-10-20, `Geolocale.regionSpecimensSql()`): the specimens that the pages of their countries count (valid countries whose parent is the subregion, or a subregion of the region; islands by `island_country`; collected there, countable status, name on that country's list), each specimen once, name also on the region's list; before, every specimen of the list's names anywhere in the world (Brian Fisher: "no one believes our numbers"). `geolocale.specimen_count` (Specimens on the page) is the sum of those rows, and the "Specimens per Subfamily" chart (`specimen_subfamily_dist_json`) is the same sum by subfamily (before: every specimen of the names on the list, anywhere, for every kind of place). The compute.log lines "Subregions populated (specimens collected in their countries)" and "Regions populated (...)" mark runs with this rule (countCheck.do treats region differences as pending until one has run) |
| `updateTaxonSets` (before the count, since 2026-10-21) | `TaxonSetDb.updateTaxonSetTaxonNames()`, `updateTaxonSetSources()` | list rows of synonyms renamed to (merged into) their current valid name, in all four kinds of lists |
| (`geolocaleTaxonFix`, removed 2026-10-22) | `GeolocaleTaxonDb.geolocaleTaxonFix()` | ran after the count and rewrote the Species of every country and adm1 genus row with every list row under the genus, any status or rank (docs/numbers.md B37); now an admin job only (`utilData.do?action=geolocaleTaxonFix`), by the count's rule |

### Set 3 (line 243): projects, museums, bioregions, about 15 minutes

| Step | Code | What |
|---|---|---|
| `projectCountCrawl` (0.7 min, plus the list recount) | `ProjectDb.updateCounts()`, then (since 2026-10) `ProjTaxonCountDb.curatedProjectsCountCrawl()` | project totals (`project`; `image_count` and `imaged_specimen_count` come from set 4 since 2026-10-20); "Projects counts computed". Then the counts on the species list of every live project except worldants and allantwebants (`proj_taxon`: synonym rows renamed to the valid name (since 2026-10-22), set to 0, then counted from the specimens, a synonym's specimens under the valid name); "Project species-list counts crawled: N projects". Before 2026-10 these list counts were only recounted when a curator saved the list or pressed Recalculate, and went stale (found by countCheck.do) |
| `populateMuseum` (8 min) | `MuseumDb.populate()` then `updateMuseum()` | per museum: delete its `museum_taxon` rows, set `specimen.museum`, rebuild `museum_taxon` from specimens (species; since 2026-10-22 synonym rows renamed to the valid name right away; then higher taxa), child counts (a synonym's specimens under the valid name), museum fields (since 2026-10-28 Specimens = the sum of the list's species and subspecies rows, `PlaceTotals.writeListedSpecimens`); "Museums populated" |
| `populateBioregion` (5.5 min) | `BioregionDb.populate()` (line 291) | per bioregion: reset counts, rebuild `bioregion_taxon` from specimens (since 2026-10-22 synonym rows renamed to the valid name right away) and higher taxa, child counts (a synonym's specimens under the valid name), fields (since 2026-10-28 Specimens = the sum of the list's species and subspecies rows); then endemic and introduced for bioregions; "Bioregions populated" |
| sources | `TaxonSetDb.updateTaxonSetSources()` | recompute the `source` column of `proj_taxon`, `bioregion_taxon`, `geolocale_taxon` (until 2026-10-22 the whole `updateTaxonSets`, which also renamed list rows after the counts: docs/numbers.md B38) |
| group counts (since 2026-10-22) | `GroupCountDb.recountAll()` | `group_count`: today's numbers of every upload group's specimens (groups.do, group.do, curator.do); "Group counts: N groups ..." |
| `crawlForType` | `TaxonDb.crawlForType()` (line 722) | `taxon.type` reset, then `type = 1` for species (not morphos) with at least one specimen with a type status; "Types Crawl completed" |
| group specimen counts (since 2026-11-11) | `GroupDb.recountUploadSpecimens()` | `ant_group.upload_specimens` of every group = its specimen records (`specimen.access_group` = its id; 0 without specimens). Until then only a group's own upload wrote the number, so a correction, a deletion or a clean-up of a group's specimens left it stale and the count check (`admin.statistics`, "specimens (statistics.do by upload, live) = ant_group.upload_specimens") reported a real difference every day until the group's next upload (production 2026-11-11: group 52, no upload for months, 21,102 specimens, stored 21,099). The last statement of set 3, right before its commit: a changed `ant_group` row is locked until the commit, and an upload of that group that ends meanwhile waits for it. So the group counts above list the groups by the numbers of the day before: a group whose number goes to or from 0 enters or leaves groups.do's list and the Totals row one day later. Two plain selects and one bound update per changed group (one UPDATE with the specimen count as a subquery would keep shared locks on the specimen rows until the set commits). A number is written only where the stored one is still the one read (`and upload_specimens <=> ?`): the set's selects read the data as of the set's first read, and an upload that ended since wrote a newer number, which stays (such groups are counted as left). One row at a time; a failure is said in the line with what was written before it, and the set goes on. "Group specimen counts: N groups recounted, M numbers changed (group 52: 21099 to 21102; ...)[, K left as stored (written by an upload since ...: group 9)] in S s"; after a failure "... M numbers changed (...), then FAILED (...)" |

### Set 4 (line 253): images, about 15 minutes

| Step | Code | What |
|---|---|---|
| `imageCountCrawl` | `ImageCountDb.imageCountCrawls()` (line 22) | image counts per specimen, species, genus, subfamily, family, then in `geolocale_taxon`, `proj_taxon`, `bioregion_taxon`, `museum_taxon` (the "N Images" of each taxon on a place's image pages). Since 2026-10-20 the counts of a country, adm1, island, region, subregion, museum or bioregion list are of the images of that place's specimens only (regions and subregions: the specimens of their countries, as in set 2) (before: of every specimen of the name, anywhere), the rows are set to 0 first; since 2026-10-22 the genus, subfamily and family rows are added up by the taxon tree (`parent_taxon_name`, as the specimen counts), not by the specimen's genus column, so a synonym's images count in the genus of its valid name (B40 in [numbers.md](../numbers.md)); since 2026-11-09 a taxon's and a list row's counts leave out red-flagged specimens (`ImageCountDb.SPECIES_IMAGES_SQL`, `StatisticsDb.ANT_IMAGES_OF_SPECIMEN`; the specimen's own `image_count` still counts all its images); "Image Count Crawl completed" |
| `placeImageCounts` (since 2026-10-20) | `PlaceImageCountDb.updateAll()` | for every place, from the `image` table joined to the specimens that the place's Specimens number counts (country, adm1, island: `specimen.country` / `adm1` (and `specimen.country` = the adm1's parent since 2026-11-09, B26) / `island_country`, countable status, name on the list; region and subregion (since 2026-10-20): the specimens of their countries, see set 2; bioregion, museum (since 2026-10-28, as their Specimens): `specimen.bioregion` / `specimen.museum`, countable status, a name on the list or a synonym of one (counted under the valid name), before: all their specimens; project: names on the list (curated projects: and their synonyms, since 2026-10-28), anywhere, any status; every kind: not red-flagged, since 2026-11-09): table `place_image_count` (one row per place and shot type, plus `*all`, `*ant` and `*label_only`; created by the application, record and undo in `db/upgrade/8.113/2026-10-20-place-image-count.sql`), and `image_count` (all files, labels too) and `imaged_specimen_count` (an image of the ant, labels not counted) of `geolocale`, `project`, `museum`, `bioregion`. Two grouped queries per source (islands, countries, adm1s, regions and subregions, bioregion, museum, project; all places at once), done by MySQL. Since 2026-11-11 (the daily update in one hour) they read the specimens from a working set of the specimens that have an image (about 67,000 of 917,000; three session-private TEMPORARY tables with the same rows, made at the start of the step from one plain SELECT and dropped at its end; no commit, no lock on `specimen`) instead of the `specimen` table: every source joins `image` on the specimen's code, so the rows and the numbers are the same (the header of `PlaceImageCountDb` has the statements and their cost). Until then the 14 queries read every specimen of every place, imaged or not: 13.6 minutes on production on 2026-11-10. If the working set cannot be made (for example no right to create temporary tables), the old statements run and the line says "imaged specimens: working set not used (...)". compute.log "Place image counts: imaged specimens N in S s (read S s, stored S s, checked S s, copies S s, statements prepared S s); geolocale N places with images in S s (islands S s, countries S s, adm1s S s, regions and subregions S s, written S s); bioregion N places with images in S s (counted S s, written S s); ...". `utilData.do?action=placeImageCounts&name=<geolocale, bioregion, museum or project>` redoes one kind. `utilData.do?action=placeImageCountCompare` (admins; writes nothing to the site's tables; takes as long as the old step, 10 to 14 minutes) counts every place with the old statements and with the new and lists every place whose numbers differ; one line in compute.log ("Place image count comparison: ..."), the report on the job's page. The Recalculate button of a place page redoes that place. Checked by countCheck.do ("place images") |
| `placeGenusCuration` (since 2026-11-02) | `PlaceGenusCurationDb.fillAll()` | the Not curated column of genus lists (Brian Fisher, 2026-11-02): for every country (specimen.country or island_country, each specimen once), adm1 (specimen.country = its parent and specimen.adm1 = its name, keyed by its geolocale id: B26 fixed 2026-11-09; before: specimen.adm1, keyed by the name), museum and bioregion, the not red-flagged ant specimens by name (`place_specimen_name`, which the genus lists read instead of the specimen table), then per genus the specimens and those whose name is not curated (neither valid nor a curated morphospecies: uncurated morphospecies, names identified only to genus, unrecognized names) with their parts (`place_genus_curation`). One grouped query per kind of place, each kind replaced in one transaction; created by the application, record and undo in `db/upgrade/8.115/2026-11-02-place-genus-curation.sql`. Its own try in set 4 (a failure leaves the cells empty, the rest of set 4 runs). compute.log "Not curated counted: country N places, M genus rows in S s; ...". `utilData.do?action=placeGenusCuration&name=<country, adm1, museum or bioregion>` redoes one kind |
| `imagingProgress` (since 2026-11-08) | `ImagingProgressDb.fill()` | the imaging progress page (`imagingProgress.do`, Brian Fisher, 2026-11-08), after the statistics row: valid living ant species and subspecies imaged (a photo of the ant anywhere in AntWeb, labels never count, nor photos of red-flagged specimens since 2026-11-09) for all of AntWeb and every bioregion, country, genus and museum, with imaged from here, unimaged with specimens in AntWeb and with a CASC specimen (`imaging_progress`). One grouped query per kind of place, then the table replaced in one transaction, together with the unimaged list (`imaging_unimaged`, 2026-11-11: the list the CSV and the genus view show is the one of the counts, also after a restart; the rows of all of AntWeb, the genus rows and the list are counted one after the other, counted again up to 3 times when data changed between them, and written only together and only when the list has total minus imaged names, else yesterday's stay and the line says "FAILED for all, genus and the unimaged list (...)"); its own step of the daily update (`dailyUpdate.do`) and its own try in set 4. Estimated 1 to 3 minutes on production. compute.log "Imaging progress counted: N of M valid living species and subspecies imaged; ... rows in S s; U unimaged names listed". `utilData.do?action=imagingProgress` redoes it (run it once after the deploy of 2026-11-11 on a server that has counts but no stored list: until then its page says "not counted yet"). The page's trend starts on 2026-11-12 (`ImagingProgressDb.RULE_SINCE`: the first daily update on production that leaves out photos of red-flagged specimens) |

### Place list totals (after set 4)

`Scheduler.runPlaceListTotals` -> `PlaceViewTotalDb.fillAll()` on a direct connection (not the long pool): the place
pages' Subfamilies, Genera and Species, the rows each place's lists show in their default view, counted with the list
page's own code (`place_view_total`). After `placeGenusCuration`, whose stored specimen names the lists read.
compute.log: "Place list totals counted: N places in S s (M recounted, K unchanged); recounted because: <reason> <places>,
...; comparing S s, counting S s" (the reasons are listed below; "; recounted because" is left out when no place was
counted again). A place that fails adds "; FAILED for N places (their stored totals are shown), e.g. ...", and a run
that counted none starts "Place list totals counted: FAILED, 0 places". The morning check reads the number of places
and the word FAILED (`tests/e2e/test_nightly_jobs_ran.py`, `test_place_list_totals_counted_every_place`); the release
gate does not read this line (its check 8 asks `dailyUpdate.do` whether the daily update is running). On Sundays every place is
counted again ("full count"; 2026-11-15: 2,440 places in 17 min), the other days only the places whose data changed
(2026-11-14: 50 places in 2.5 min). The Daily update page therefore compares this step with the same kind of day
(`DailyUpdateDb.STEPS_BY_DAY_KIND`): on a Sunday the median of the last 4 full counts, on other days of the last 7
partial ones; an earlier run's kind is what it recorded (its line, now also the step's message: full when it recounted
at least ten times as many places as it left unchanged), so a weekday full count after a change of the counting rules
joins the full counts. When no earlier run of the expected kind exists, the longest recorded run is the usual time
(never none, so a hung step still emails); on a weekday with no partial run among the last 120 runs that is likely a full count (about 17 min), so a hung 2.5-minute step would email only after about 34 min. The first Sunday with the weekday median emailed "running long" for a full
count of normal length (2026-11-15). A line with "FAILED for N places" now also ends the step as failed (email).

- Production 2026-11-09: 60 minutes on 11-07 and 11-08, about 4 hours on 11-09. Causes: an adm1's specimens were read
  by `specimen.adm1 = X` alone, which no index serves (the index is `country_adm1_idx` (country, adm1)), so MySQL walked
  every ant specimen for each state (the plan flipped with the table statistics); every place was counted every night;
  and one transaction per 100 places held metadata locks on `specimen`, `taxon` and the lists for minutes (an online
  ALTER TABLE timed out waiting for one that morning).
- Since 2026-11-09 (Brian Fisher): an adm1 by its country and name (B26 fixed; index `country_adm1_idx`), a country
  by `specimen.country`, then `island_country` apart (`PlaceTaxonNotes.placeSpecimenParts`, each part its own index;
  `island_country_idx` and `bioregion_idx` came with `db/upgrade/9.3.1/2026-11-09-specimen-place-indexes.sql`, before
  that those parts scanned); only the places whose data changed are counted again: a fingerprint per place
  (`place_view_total_state`: its list rows with their taxon rows, tonight's stored specimen names with their
  specimens, its disputes, the curated morphospecies among its names (until 2026-11-10: all of AntWeb's), the rules
  `PlaceViewTotalDb.RULES`). Specimen dates are no
  signal: every upload, the nightly CAS TaxonWorks upload among them, deletes its group's specimens and loads them
  again. Counted again: a changed fingerprint, specimen names not stored again since the last comparison (the Not
  curated count failed), a count older than 7 days, new rules, missing totals; every place on Sundays and with
  `utilData.do?action=placeViewTotals&param=all`. Each place is committed on its own (autocommit).
- Bump `PlaceViewTotalDb.RULES` when what a list shows changes (ListView, StatusSet, TaxaPage, PlaceTotals), so the next
  run counts every place.
- One place between two daily updates (2026-11-10): whatever rebuilds one place's list outside the daily update counts
  that place's totals again, `PlaceViewTotalDb.recountPlace(place)`: the "Update statistics" button of a place page
  (`OverviewAction`, `action=recalc`: project, museum, bioregion, country, island, adm1) and the admin jobs for one
  place (`utilData.do?action=geolocaleCountCrawl&num=<id>`, `populateBioregion&name=`, `populateMuseum&code=`,
  `projectCountCrawl&name=`). It writes that place's totals and state only (`fill()` is not used for one place: it
  removes the rows of every place it is not given), through the same per-place method as the daily fill
  (`countAndStore`). Before, the button rebuilt the list and left the totals of the last daily update: staging
  2026-11-10, after 2,215 Mexican specimens became Nearctic and "Update statistics" on the bioregion Nearctic, its genus
  list had 91 genera and the page said Genera 90 (Indomalaya: species list 3,785, page 3,784). A count that fails is
  logged, never fails the page, and removes the place's totals and state, as the daily fill does for a failed place: the
  page shows the place's own counts (`data-view-counted="false"`) until the next daily update counts it ("new place").
  Not counted again here: the jobs for every place run by hand (run `placeViewTotals` after them), a save in the Species
  List Tool, a species list upload, a specimen upload and "Recalculate Your Museums" (they do not recount the place's
  other numbers either; the daily update does). Tests: `PlaceViewTotalDbTest` (the four tests on one place),
  `tests/e2e/test_place_recalc.py`, `tests/unit/test_recalc_view_totals.py`.
- Review of PR #341 (2026-11-11), the count of one place:
  - the state it stores is the mark "one place, counted between two daily updates" (`PlaceViewTotalDb.ONE_PLACE`), not
    a fingerprint, so the next daily update counts that place once more and its line says "data changed N (counted for
    one place since the last daily update N)". A country's or adm1's lists are counted from the specimens as they are
    now, the fingerprint's specimen names are those the last daily update stored: with a fingerprint taken at the
    count, specimens added, the place counted, and the specimens taken away again before the next daily update gave
    the same fingerprint as the day before, "unchanged", and a stale total for up to 7 days;
  - the admin jobs for one place end as the button does (`UtilDataAction.finishOnePlace`): first the place's image
    numbers (`PlaceImageCountDb.updatePlace`), then its list totals. `MuseumDb.populate(code)` and
    `BioregionDb.populate(name)` write the place's Images and Imaged specimens with queries that count red-flagged
    specimens' images; the jobs for one museum or one bioregion stopped there, so the place showed them until the
    next daily update (the geolocale and project jobs already ran the image recount);
  - a count that fails is said in the job's answer, on the job page: "...; list totals not recounted: <reason> (the
    place's page shows its own counts for Subfamilies, Genera and Species until the next daily update)"; before it was
    a warning in the server log and the job answered "populated";
  - `PlaceViewTotalDb.ensureSchema` creates only a missing table and runs at start-up (`LoginMgr`): CREATE TABLE, also
    IF NOT EXISTS on a table that exists, commits the transaction it runs in, and the first count of one place after
    a restart committed the admin job's work so far.
  Tests: `PlaceViewTotalDbTest#testAPlaceCountedBetweenTwoDailyUpdatesIsCountedAgainByTheNext`,
  `#testTheSchemaCheckCommitsNothingWhenTheTablesExist`, `util.OnePlaceJobDbTest`, `tests/unit/test_recalc_view_totals.py`.
- Production 2026-11-10 (a Tuesday, the first daily update with the fingerprints): "1987 recounted, 0 unchanged", 584 s.
  Cause: the curated morphospecies were in every place's fingerprint as one checksum of all of AntWeb's
  (`globalFingerprint`), so one curator's entry for a morphospecies anywhere, or one curated morphospecies whose
  specimens were renamed or lost, changed every fingerprint. What the daily update rewrites every day (specimens of CAS
  deleted and loaded again, list rows deleted and inserted again, counts, the stored specimen names) changes no
  fingerprint: `PlaceViewTotalDbTest#testTheDailySequenceRecountsOnlyThePlacesThatChanged`. Since 2026-11-10 each place
  takes the curated morphospecies among its own names (list rows and stored specimen names; `curatedPart`, the rule of
  `ListView.vettedCondition` read once per run): a curated morphospecies counts again the places that have the name.
  The first run after the change counts every place once more (the stored fingerprints have the old form).
- The line also says why places were counted again and what took the time: "...(12 recounted, 1975 unchanged);
  recounted because: data changed 12 (list rows 3, specimen names 10, curated morphospecies 1); comparing 20 s,
  counting 4 s". Reasons: data changed (with the parts: list rows, specimen names, removed names, curated
  morphospecies, what a museum holds (the rule of the museums' numbers, 2026-12-27, D-725: only they were counted
  again), or "fingerprint of an earlier version"), new place, totals missing, rules changed, counted over 7 days
  ago, specimen names not stored again since the last count, full count.

### Set 5 (line 262): maps and checks, about 51 minutes; skipped on staging

| Step | Code | What |
|---|---|---|
| `deleteConflictedDefaultImages` | `TaxonPropDb.deleteConflictedDefaultImages()` (line 302) | deletes `taxon_prop` default-specimen choices (`...Specimen` properties) whose specimen is now filed under another name |
| `genObjectMaps` (49 min before the group maps were added) | `ObjectMapDb.genObjectMaps()` | map data for every country, museum and adm1 (a group map is made at upload time, and since 2026-12-28 every stored one is made again here, after the others: each group with its own commit and rollback, so one that fails keeps its old map and undoes nothing; compute.log: "Group maps: N stored, none failed, in S s") |
| (moved) | `ProjTaxonDb.cleanupLists()` | `cleanupSpeciesListProxyRecords` and `verifyProjTaxon` ran here until 2026-11-12; they run in set 2 now, before the lists are counted (above). No step of set 5 changes a table an earlier set counted: `taxon_prop` (default images), `object_map`, the caches. Both remain admin jobs (`utilData.do?action=verifyProjTaxon`, `cleanupSpeciesListProxyRecords`; `UtilDataAction.cleanListsByHand`); run by hand they count the list totals of a project that lost a row again (`PlaceViewTotalDb.recountProjects`, 2026-11-11), and the project's stored totals and the statistics row follow at the next daily update. When the clean-up met a database error the job's answer says "FAILED: ..." and what it removed and recorded is rolled back (2026-11-12; before, the answer was as after a run that found nothing) |
| caches | `AntwebMgr.populate(connection, true)` | reloads every in-memory manager (taxa, geolocales, projects, museums, groups, ...); pages show "initializing" meanwhile; also increments the specimen upload id |

### Where the time goes (lines with times, 2026-11-10)

Three compute.log lines say how long their parts took, so a slow step can be read from the log (Brian Fisher,
2026-11-10: a faster daily update; production that day: museums 5 minutes, image counts 8, place image counts 13.6):

- "Museums populated (N museums, specimen.museum S s, museum numbers S s, species rows S s, synonym rows S s, higher
  taxa S s, counts S s, totals S s; N new or reloaded specimens given a museum, M specimens changed museum)": the parts of `MuseumDb.populate(code)` over all museums. `specimen.museum`:
  until 2026-11-18, per museum, `update specimen set museum = null where museum = X` and `update specimen set museum = X
  where ownedBy regexp ...` (no index serves the regexp: the specimen table was read once per museum, 175 to 202 s a day
  in November). Since then `MuseumDb.populateAllSpecimenMuseums`, once for all museums before their numbers: the
  same patterns, matched by MySQL on each distinct ownedBy text (a temporary table keyed by the text's md5), the last
  museum in code order that matches wins, as before; then two UPDATEs write only the specimens whose museum changes
  (a code with no matching text is emptied, a code no museum has is left): first those with no museum (an upload
  inserts its rows without one, and every night's TaxonWorks load reloads all CAS specimens, so the first number is
  about 270,000 on production), then the others (the second number, 0 on most days). Production 2026-11-19:
  specimen.museum 32 s (about 3 minutes before); a read-only check found 0 of 918,373 specimens different from the
  old passes. `MuseumOwnerDbTest` compares it byte for byte
  with the old passes. One difference in the museum numbers: a specimen whose ownedBy names two museums used to be
  counted in the first museum's numbers before the second took it; now only in the museum it ends up with.
- "TaxonWorks load times: unzip and convert S s, delete S s, read the file S s, check S s, save S s, report lines and
  orphan names S s, AntWeb list S s, name cache S s, file checks and copy S s, group counts and maps S s, global counts
  S s, upload report S s, commit S s" (since 2026-11-18, `UploadTimes`; TaxonWorksNightly): where the CAS load's
  minutes go ("check" is `parseLine` of each record, "save" its `processLine`), before deciding on saving records in
  batches.
- "Image Count Crawl completed (specimens S s, taxa S s, roll-up S s, geolocale lists S s (taxon tree S s, queries S s,
  roll-up S s, writes S s, N updates), project lists ..., bioregion lists ..., museum lists ...)":
  `ImageCountDb.imageCountCrawls`. Each list kind (since 2026-11-29 timed in parts, `CountDb.imageCrawlTimes`): the
  taxon tree read once, one query per place (run and its rows read), the roll-up to the ancestors in memory, and one
  UPDATE per name in a place's sums, ancestors included (an UPDATE for a name not on the list changes no row). The
  UPDATEs already go in set 4's one transaction, so batching them saved nothing on staging and was not kept.
  Since 2026-11-30 the geolocale lists run one query per kind of place (`GeolocaleTaxonCountDb.groupedImageQuery`:
  islands, adm1s, countries, regions and subregions) instead of one per place, reading only the imaged specimens (after
  the reset a name with no image here needs no row); a place of no such kind keeps its own query. Staging: the
  per-place queries of the geolocale lists 154 s (11-29); the grouped ones 57 s (11-30, same numbers: 0 rows changed).
- "Place image counts: imaged specimens N in S s (read S s, stored S s, checked S s, copies S s, statements prepared
  S s); geolocale N places with images in S s (islands S s, countries S s, adm1s S s, regions and subregions S s,
  written S s); bioregion N places with images in S s (counted S s, written S s); ...": first the working set of the
  specimens that have an image (since 2026-11-11: read with one SELECT, stored in a session table, checked against
  `specimen`, copied twice, and each counting statement prepared once without running it), then
  each kind of place: the four sources of the geolocale kind (`PlaceImageCountDb.sources`), two grouped queries each,
  and the writing of its rows. "imaged specimens: working set not used (reason), the old statements ran" in the place
  of the first part means the step read the `specimen` table as before 2026-11-11 (same numbers, about ten minutes
  more).

The lines still begin with the same words (the tests and the morning check look for the beginning).

## 5. Restart logic

| Piece | Where | Rule |
|---|---|---|
| Host poll | `bin/reboot_checker.sh`, host cron every 5 minutes | `curl http://127.0.0.1:8081/util.do?action=isRestart` (10 s). Answer `<b>true</b>` or a page containing `case#`: `docker restart antweb_antweb_1` and a line in `../logs/detail/rebootCheck.log`. `<b>false</b>`: nothing. Empty (no answer in 10 s): counted; the third in a row (15 minutes) restarts the container unless it started under 10 minutes ago, and leaves `logs/web/restart-notice.txt`, which the application emails about a minute after start-up (`RestartNotice`, 2026-12-18). `--dry-run` prints the URL and the answer. |
| App answer | `util/UtilAction` (`isRestart`, line 230) calls `AntwebSystem.isRestart()` | false while any upload holds the upload flag (a curator's, the image uploader's or the nightly TaxonWorks upload); true if `Scheduler.isStuckInSet1()`; true if `AntwebSystem.setIsRestart(true)` was called |
| Stuck in set 1 | `Scheduler.isStuckInSet1()` (line 299), `SET1_STUCK_MINUTES = 210` (line 297) | the compute flag contains "set1" and was set at least 210 minutes ago (8:30 AM for the 5 AM run); checked each time the host asks; logged once to compute.log |
| After the run | `Scheduler.doAction()` line 250 | only with `nightlyRestart=true` in `etc/scheduler.properties` (host `/root/antweb/etc/`, container `/antweb/deploy/etc/`, gitignored, read at the end of each run); off since 2026-10-18 |
| Manual | `utilData.do?action=setIsRestart&param=true` (admin) | sets the flag; `param=false` clears it |
| Hourly watchdog | `/root/antweb-watchdog.sh` on the host (not in the repo), minute 15 | restarts the container when a Java thread is above 95% CPU in two snapshots 30 s apart and the container has been up more than 12 hours (6-hour cooldown); see section 8 |

After any restart AntWeb needs 2 to 4 minutes to load its caches. A restart during a set loses that set's uncommitted work; the run is not resumed (the next attempt is the next 5:00).

## 6. Staging differences

- Set 5 skipped in the nightly run; caches reloaded instead (`AntwebMgr.populate`). An admin can still run `utilData.do?action=set5`.
- The AntCat size guard always passes on staging (`validateWorldantsFile()`), so staging loads whatever file it gets.
- Staging fetches the same `antcat-export` file as production (from antcat-prod, 10.124.0.5; tests/unit/test_antcat_export_address.py).
- TaxonWorks: runs only if `/root/antweb-next/etc/taxonworks.properties` exists on staging.
- Upload emails are off by default on staging.

## 7. Logs

| Log | Content |
|---|---|
| `web/log/compute.log` | Begin/End of each run, per-step lines written by the Db classes ("Populating Geolocales", "Museums populated", ...), the name update line ("name update: N specimens in M groups (mode)", "name update: off", "... FAILED"), staging set 5 skip, restart decision with heap use, "Scheduler FAILED", "set1 still running after 210 minutes" |
| `web/log/admin.log` | "worldantsFetchAndReload: <result>", "taxonWorksNightly: <result>", "Scheduler complete." (manual runs) |
| `web/log/taxonworksNightly.log` | one line per TaxonWorks run (and the "waiting" line) |
| `web/log/worldants/<date>-fetchAndReloadWorldants.html` | AntCat import report |
| `web/log/specimen/<date>-taxonWorksUpload.html` | TaxonWorks upload report |
| `web/log/getUrl.txt` | each set URL requested (secure code masked by `HttpUtil.forLog`) |
| `web/log/geolocaleTaxonFix.log`, `taxonSet.log` | step details |
| Tomcat log (`docker logs antweb_antweb_1`) | everything else, including a set's "Error. No changes made" |
| host `../logs/detail/rebootCheck.log`, `/var/log/antweb-watchdog.log` | restarts |

Admins read the web/log files through `logMgr.do`; only the upload report folders are public.

### The Daily update page (2026-11-07)

`dailyUpdate.do` (administrators only since 2026-11-19; before, curators too) shows where a full run is, step by step: the 17 steps of
`DailyUpdate.STEPS` (AntCat import, TaxonWorks upload, name update, set 1 clean-up, sets 2 to 4, imaging progress,
place list totals, set 5, log size check, box check, statistics page, API taxon counts, cache reload, check after the
update, end), each with its status (done,
running, waiting, skipped, failed), start, end, duration and usual time (median of the last 7 completed runs). A step
over 1.5 times its usual time (and at least a minute over) is yellow, a failed one red. Pages say "daily update",
never "nightly" (Brian Fisher, 2026-11-07); class names keep "nightly".

- Recording: `Scheduler.doAction` (full runs only: `run`, all sets) calls `DailyUpdate.beginRun()`, then
  `DailyUpdate.start(step)` where each step begins (set 1's TaxonWorks upload, name update and clean-up in
  `UtilDataAction`), `skip(step, why)`, `noteFailed` / `noteResult` (from the step's own compute.log line),
  `failRun` when a set fails, `schedulerFinished` in its finally block. The run ends when its count check job ends
  (`CountCheckJob.startAfterNightly`; at most 90 minutes). Since 2026-11-18 (Brian Fisher, decision 2 of the one-hour
  plan) that step is labelled "Check after the update": it only reads, so the page gives the update's own time up to
  the moment it starts ("started 05:00, update finished 06:13 (73 min), check after it ended 06:20"; `updateEnded`),
  and the minutes left leave it out. The JSON keeps its keys: `ended` is still the end of the whole run. Rows go to `daily_update_step` on a thread of its own and an
  autocommit connection of its own: recording never touches the run's transaction and never throws into it.
- Email to antweb@antweb.org, once per step and run: a step failed (not again for a failed set: the Scheduler's own
  email covers it), or a step ran over twice its usual time and at least 5 minutes over (checked every minute).
- Banner: visitors' red dot says "AntWeb is running its daily update (about N minutes left)."; the Curate page and the
  header next to Curate show curators "Step N of M: <step>, started HH:MM Pacific, usually X min; next: <step>";
  for administrators it links to the page (since 2026-11-19 the page is for administrators only).
- `dailyUpdate.do?format=json` (no login, no personal data): `{"runs":[...]}`, the last 2 runs, newest first, each with
  `started`, `ended` (null while running), `state` (running, ok, failed) and `steps` (`name`, `label`, `state`, `started`,
  `ended`, `usual_seconds`, `message`); times ISO 8601 without zone, Pacific. Read by the production morning check.
- Tests: `DailyUpdateTest` (logic, JSON shape), `DailyUpdateDbTest` (table), `tests/e2e/test_daily_update.py`.

## 8. Known weak points (details and tests in [test-gaps-uploads-nightly.md](test-gaps-uploads-nightly.md))

- Fixed 2026-10-27: a set that fails ("Error. No changes made ...") now stops the run, logs FAILED and alerts (section 2, step 4). Before, the Scheduler stopped only on "Unexpected error" and went on with the next set.
- In the 8-day production traffic sample used by the function catalog (2026-10-11 to 10-18), `utilData.do?action=set1` was requested 8 times but sets 2 to 5 only 3 times each. Something stopped the run after set 1 on about 5 nights (check compute.log for those dates; candidates: deploy restarts during the run, the hourly watchdog, the set 1 connection being closed by the pool after 60 minutes).
- `longConPool` destroys a connection held longer than 3600 seconds (`WEB-INF/struts-configDbAnt.xml` line 82). Set 1 holds one connection for the AntCat import, up to 30 minutes of TaxonWorks waiting and the upload; set 5 runs about 51 minutes.
- The hourly watchdog can restart the container in the middle of a set if a set thread is busy at minute 15 and the container has been up for 12 hours (more likely now that the nightly restart is off).
- `UtilDataAction` does not refuse to start when another compute is running, and clears the shared flag when it ends; an admin running a set by hand during the nightly can let curator uploads in while the nightly is still running, and an admin `schedule.do` during the nightly replaces and then clears the secure code.
