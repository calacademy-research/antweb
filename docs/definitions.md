# AntWeb's settled definitions

Brian Fisher, 2026-12-23: "The definitions we settled in October are fixed. New code follows them; it never makes its
own."

This is the one list of what AntWeb's words and numbers mean. It was put together on 2026-12-23 from
[numbers.md](numbers.md), [data-model.md](data-model.md), [flows/places.md](flows/places.md),
[flows/search.md](flows/search.md), [flows/taxon-pages.md](flows/taxon-pages.md),
[flows/home-and-statistics.md](flows/home-and-statistics.md), [flows/api.md](flows/api.md), the texts the pages show
under their numbers, the count code and its tests, and the project's notes: the place page statistics specification (Brian Fisher,
2026-10-20), the list design rules (agreed 2026-11-02 to 2026-11-13), "Settled definitions: images" and "Settled
definitions are fixed" of the working notes (2026-12-23), and the record of his later decisions. Where a
definition is told at length elsewhere, the "Settled" line names the place; this file is the one that decides.

**Current rules only.** This file says what each number, label and term means today. Every decision behind it, with
its history and the older answers it replaced, is in [decisions.md](decisions.md). Where the two disagree, the later
decision wins and both files are corrected.

**Two kinds of number.** An id of the form D-NUM-5 or D-IMG-4 (letters for the section) is a definition in this
file. A number of the form D-001 (three digits) is a decision in decisions.md. A line "Decisions:" under a heading
names the decisions a definition rests on.

## Rules of use

1. New code follows these definitions. It never makes its own.
2. Every helper and reviewer that touches a count, a label, a list or a filter reads this file first.
3. A pull request that changes a count, a label, a list or a filter names the definitions it uses (by their numbers
   here, for example "D-IMG-4"). The code review checks the change against this file. A mismatch is a blocker.
4. Each definition has ONE shared rule in the code and ONE test. The same number shown on two pages must match.
5. Changing a definition means saying that it is a change, quoting the settled one, and giving the reason. Nobody is
   asked to decide again something that is in this file.

How to read an entry: **Definition** (Brian Fisher's words in quotation marks where the record has them);
**Settled** (the date he settled it, and where it is recorded); **Shown** (the pages); **Shared rule** (the one
place in the code, `file:line` as of 2026-12-23, or "no shared rule yet" with the copies); **Test** (the test that
pins it, or "no test yet"). `junit:` tests are under `test/`, `e2e:` under `tests/e2e/`, `unit:` under
`tests/unit/`, `inv:` and `cc:` are checks of the count check (`countCheck.do`, numbers.md section 1).
`tests/unit/test_definitions_file.py` checks this file's form.

Where two decisions disagree, the later one of Brian Fisher's wins; the older one is kept in
[decisions.md](decisions.md) (marked as replaced, and for the answers of October and November in its table S-1 to
S-16). The last section lists only what that rule could not settle.

## 0. Inventories and searches

### D-SYS-1 Taxon inventories and specimen searches

Decisions: D-746, D-747, D-748, D-749, D-751, D-753, D-754, D-767 ([decisions.md](decisions.md)). The rule above all the others. Parts of it are how
AntWeb works today and parts are still to be built: the field "Shown" says which. Until a part is built, the definition it
changes (D-LST-4, D-IMG-7, and every definition that names the inventory view "All specimen names": D-LST-1, D-SP-3, D-NUM-5, D-NAM-9, D-TAX-1, D-LST-4, D-LST-9, D-LST-10, D-LST-13, D-LST-14; each carries a note) describes the pages.

- **Definition:** (Brian Fisher's text, 30 Dec 2026) AntWeb provides two complementary ways of accessing biodiversity information.
  A *taxon inventory* comprises the taxa included in a selected geographic area, museum, project or taxonomic group under the
  applicable Names setting. Inventory membership may be established through specimens, published records, taxonomic
  classification or curator contributions, as appropriate to the inventory. A *specimen search* comprises the specimens matching
  the selected search criteria and the taxa represented by those specimens. Every view preserves the underlying selection, its
  scope and its filters. A change from an inventory to a specimen search, or vice versa, is explicitly identified. Selections and
  restrictions are retained in shareable addresses. Taxon membership, specimen evidence and image source are independent.
  Selecting an image from outside the current scope does not add a specimen or an occurrence to that scope. Each view identifies
  what is counted and accounts for any differences arising from image availability, coordinates, grouping, taxonomic treatment or
  additional filters. Automated tests compare the identities of the underlying taxa and specimens across views and verify that
  differences are explained by the applicable rules.
  *Three questions, kept apart on every page:* which taxa are included; which specimens are the evidence within the scope;
  which images illustrate the taxa. The test case is *Plagiolepis* mu01 in Réunion: on the curated inventory (no, since D-767, 1 Jan 2027: a morphospecies
  needs a specimen from the place; before: yes); a specimen
  from Réunion in AntWeb (no); images in AntWeb (yes, from elsewhere); in a field guide and in the images of Réunion's inventory
  (no, with the list, since D-767; before: yes); in a search for specimens collected in Réunion (no); its specimens from elsewhere as points in Réunion (no).
  *Names.* An inventory offers Valid, Curated and All names (the union of listed names and names on specimens). A search
  offers Valid, Curated and All specimen names in every view, a free search included, and a free search opens with All
  specimen names. Curated is the valid taxa plus the curated morphospecies (D-SP-4). A restriction of a search to one named
  inventory is a separate operation and a part of the address of its own. Curated never means that each specimen
  determination of a listed taxon was reviewed (D-748).
  *Recognition and occurrence.* Taxonomic recognition is global: once a curator has put a morphospecies on any list it is
  curated for all of AntWeb and is treated as a valid species is for membership and distribution, staying a morphospecies
  (D-SP-4, D-NAM-3). Geographic occurrence needs evidence for the area. For a valid taxon: an eligible specimen collected there, a curator's
  entry for that place, AntCat's record, an accepted literature record, or an occurrence in a place below it. For a
  morphospecies: an eligible AntWeb specimen collected there, and nothing else (D-767, Brian Fisher, 1 Jan 2027: "a valid species can be
  added based on a source outside of a speicmen (antcat, another publiation, another museum) but a morphospecies requires a
  speicmen"). What the daily update does about it: a curator's entry of a morphospecies leaves the list of a country or state
  when no such specimen is there, and the rows that entry passed up to the subregion and region go when no place below has
  the name; each removal is recorded, and the morphospecies stays curated (recognized). Not judged by the daily update, so
  still on their lists without a specimen: Borneo, Micronesia, Barrow Island and Macaronesia (islands and regions whose
  specimens are recorded under the political countries); any place AntWeb has no specimen from; a curator's own entry on a
  subregion or region; a row of a morphospecies from a source other than a curator (to be counted on production before
  anything is done about it); project lists. Inventories add up upward
  (province, country, bioregion, global), each taxon once. A curator's entry for another country alone puts a taxon on no
  other country's list. The source of an occurrence is shown; a taxon known in a place from specimens only is no warning.
  Absence from a list is never a red flag by itself (D-NUM-6) (D-749). A red-flagged specimen alone puts no taxon on a list, and
  undoes no other evidence (D-754; to be verified on the lists).
  *Images.* The default image of a taxon is its representative image from all of AntWeb (D-IMG-7, D-IMG-8); a choice limits
  images to the scope ("Réunion only", "This museum", "This project", "This search"); "Only taxa with images" is a separate
  choice (D-747).
  *Not included:* an image is never evidence of occurrence; the absence of a specimen in AntWeb never removes a valid name
  from a curated inventory (a morphospecies: see Recognition and occurrence, D-767).
- **Settled:** 2026-12-30 (D-746 to D-753; D-750 withdrawn the same day). D-SP-4 is kept: checked on production, Tapinoma mg04
  is in Comoros' Curated view through 14 Comoros specimens with a curator's entry only on Madagascar's list.
- **Shown:** *Works today:* curated morphospecies are recognized for all of AntWeb and a place's Curated view holds those with
  a specimen there, and no longer those a curator entered for a country or state with no specimen from it (since D-767,
  1 Jan 2027; the lists the daily update does not judge are named under Recognition and occurrence); inventories add up upward (checked: Madagascar to Malagasy);
  View images and Compare images take images from all of AntWeb by default (D-IMG-7). *Still to build:* the tools of an
  inventory staying in the inventory (View images, Compare images and Field guide of a place, museum, bioregion or project do since
  D-747's first part; Map and Download do not); the Names setting on every view of a search
  (built in part on 2 Jan 2027: the Species list, the Map and the Specimens list of a search show the switch and apply a
  choice to their rows, points and download; without a choice they show all specimen names, and a search of 50,000
  specimens or more shows no switch until a choice is in its address; the Localities and Collections views, the genus and
  subfamily lists and the old download `searchList.do` do not apply it yet); a link from a search to an
  inventory restriction (the part of the address is built: `inventory=`, `search.Inventory`; a result or a form that leaves the list says so); "All names" on inventories; the headings; the image-source choice for museums and projects; Download taxa and
  Download specimens; the map accounting; the words of D-753 other than the sentence of a single specimen (built: see D-OTH-3).
- **Shared rule:** no shared rule yet: the Names setting is applied in copies, by the lists (`ListView.vettedCondition`), by View
  images and Compare images (`CompareImages`) by the field guide (`FieldGuideOptions`) and by the views of a search (`AdvancedSearch.restrictToNames`, which reads `CompareImages.namesSql`); to be one rule that every inventory
  view and every search view reads (D-746).
- **Test:** `InventoryImagesDbTest` and `tests/e2e/test_names_switch.py` compare the taxa of an inventory with those of View images, Compare images and the Field guide; Map and Download have none yet.

## 1. Numbers in general

### D-NUM-1 Every number has a test

- **Definition:** "Every number shown on the site must be validated by a test, so new code cannot undo past progress."
  A new number gets a row in numbers.md with its test.
- **Settled:** 2026-10-20; numbers.md, opening paragraph.
- **Shown:** every page and API route that shows a number (numbers.md section 2, 136 kinds).
- **Shared rule:** `tools/numbers/check_numbers_doc.py` (`tools/numbers/check_numbers_doc.py:1`), run by CI.
- **Test:** CI step "Every number on the site names its test" in `.github/workflows/tests.yaml`.

### D-NUM-2 One definition everywhere; the same number on two pages matches

- **Definition:** "We need to carry our definitions to every place: consistency will keep us sane." A number that is
  shown on two pages is the same number, computed by the same rule.
- **Settled:** 2026-10-27; numbers.md section 1 "Definitions". Restated 2026-12-23 (this file, rule 4).
- **Shown:** everywhere.
- **Shared rule:** the count check, `CountInvariants` (`src/org/calacademy/antweb/util/CountInvariants.java:60`) and
  `NumberChecks` (`src/org/calacademy/antweb/util/NumberChecks.java:37`), compares every stored number with the
  number it must equal.
- **Test:** `e2e:test_count_check.py`; `e2e:test_numbers_live.py`.

### D-NUM-3 Every number on a place page is the header of the list its link opens

- **Definition:** "Every number on a place page is the header of the list its link opens." The list header always
  counts the rows of the view shown.
- **Settled:** 2026-11-04, as four rules 2026-11-11; numbers.md "The rule of the place page's list numbers".
- **Shown:** country, adm1, island, region, subregion, bioregion, museum and project pages; `taxonomicPage.do`.
- **Shared rule:** `PlaceViewTotalDb` (`src/org/calacademy/antweb/home/PlaceViewTotalDb.java:95`), which counts the
  rows of each place's lists with the list page's own code.
- **Test:** `e2e:test_numbers_lists.py::test_list_headers_equal_place_numbers_of_every_kind`; `inv:place.view.totals`.

### D-NUM-4 Ants only

- **Definition:** "Ants only everywhere." Counts are of Formicidae. Specimens of other families stay in AntWeb but
  are not counted on place pages, the home page or the statistics page. The scope is place pages, lists and their
  numbers, not the search: non-ant specimens stay findable by search (D-SPM-5).
- **Settled:** 2026-10-21 (place pages), 2026-10-22 (everywhere, Q7); numbers.md sections 3 and 5.2.
- **Shown:** place pages, home page, `statsPage.do`, lists, the API's country search and the data extract. Search:
  as the search returns (D-SPM-5).
- **Shared rule:** `PlaceTotals.ANTS` (`src/org/calacademy/antweb/home/PlaceTotals.java:325`) and
  `PlaceTotals.validAntTaxonCondition` (`src/org/calacademy/antweb/home/PlaceTotals.java:336`).
- **Test:** `junit:NumberDecisionsDbTest#testStatsPageAndHomeCountAntsIdentifiedToGenusOnly`; `inv:stats.nonants`.

### D-NUM-5 The general rule of taxonomic counts (site-wide), and its one exception

> Label, changed by D-SYS-1 (D-751), not yet built: on an inventory (the list of a place, museum, bioregion, project or taxon) the view named "All specimen names" here will be labelled "All names"; in a search the label stays "All specimen names". Until built, this definition describes the pages.

Decisions: D-578 (the general rule), D-584 and D-590 (the place exception, widened), D-725 (not on museums), D-155 (red-flagged specimens) ([decisions.md](decisions.md)).

- **Definition:** GENERAL RULE, site-wide: "a specimen contributes to taxonomic counts up to the finest rank at which
  it has been identified, and no further. Each distinct taxon is counted once."

  | Identification | Specimen | Subfamily | Genus | Species |
  |---|---|---|---|---|
  | Pheidole megacephala | yes | yes | yes | yes |
  | Pheidole mg001 | yes | yes | yes | yes |
  | Pheidole (indet) | yes | yes | yes | no |
  | Solenopsis invicta x richteri (a hybrid, D-700) | yes | yes | yes | no |
  | Myrmicinae (indet) | yes | yes | no | no |
  | Formicidae (indet) | yes | no | no | no |

  "A placeholder such as "(myrmicinae)" in the genus field never counts as a genus."

  ONE EXCEPTION, place pages (the rule of 2026-11-04 stays): "a genus known in a place only from "(indet)" specimens
  is left out of the place page's Genera number and out of the Valid and Curated genus lists. It appears under All
  specimen names. Reason: the default place list is the trusted one, and the number must equal the list it opens.
  Search results follow the general rule." NOT ON MUSEUMS since 2026-12-27 (D-725): "for museums: it is an uncurated
  view to what they have"; a museum's Genera and Species count everything it holds, its lists open with All specimen
  names, and "Genera without species-level identifications" (a morphospecies counts as such an
  identification, curated or not; "(indet)" and names AntCat does not know do not) says which genera are known there only from such names. Reason: a
  curator must see from the museum's page that it holds records to study (CASC: Daceton, Orectognathus and three more).
  WIDENED the same day (2026-12-23, 15:10): the exception holds for a genus
  known in a place only from an "(indet)", unidentifiable or unrecognized name: "NO CHANGE to the Valid and Curated
  genus lists. A genus known in a place only from an unidentifiable or unrecognized name stays out of Genera and out
  of both lists, for the same reason as my 4 November rule. Check that it appears under All specimen names."
  MADE SO FOR UNRECOGNIZED NAMES, and for every kind of list (2026-12-23, 15:45): "A genus known in a place only from
  an unrecognized name comes out of Genera and of the Valid and Curated genus lists". "Reason: my 2 November rule.
  Curated is valid names plus curated morphospecies, and an unrecognized name is neither." So the exception holds
  for "(indet)", unidentifiable and unrecognized names alike: "1. The genus stays on the lists if the place also has
  a valid species or a curated morphospecies of it from any source (specimen, curated entry, literature or AntCat).
  2. A genus that comes out appears under All specimen names, with its specimens. 3. It comes back by itself at the
  next daily update when the name is corrected or AntCat adds it. 4. The same rule on every kind of list: places,
  bioregions, museums and projects. The Genera number always equals the list it opens." (Point 4 no longer holds for
  museums, D-725; their Genera number still equals the list it opens, All specimen names.) Nothing is stored against
  such a genus: the lists and the stored Genera are counted from the statuses of the names at each daily update.
  This was a change of the code, not of the rule: until then the code took an unrecognized name as evidence of its
  genus, and the genus was counted in Genera and listed in Valid and Curated. Not changed, and reported to him the
  same day (his point 7, "Don't change it"): a genus known in a place only from morphospecies that are not curated
  stays in Genera and on both lists, with no species in the view and its specimens under Not curated (D-LST-3).

  What follows from it, in his words: "(indet)" is left out of "species, named species and morphospecies counts;
  species with images; imaging coverage (numerator and denominator); species richness; One per species; the Compare
  images species chooser." "(indet)" is included in "specimens; specimens with images; image totals (images of the
  ant only, labels never); View images "All specimens"; Compare images by specimen code; specimen maps; specimen
  downloads (login still required)." "Names AntCat calls unidentifiable or unrecognized are not "(indet)" and not
  species (28 October). Their specimens still count as specimens. Show them on their own line so the numbers add
  up". "Red-flagged specimens stay out of all of this (30 October)." Every new feature is checked against this rule
  ("so I don't have to revisit it").
- **Settled:** 2026-12-23 (12:38, Brian Fisher: "This replaces any earlier prompt from me today about "(indet)"";
  "My 28 October rule applies across AntWeb"; it "supersedes my 20 October count line", see [decisions.md](decisions.md), S-16). First
  settled 2026-10-28 in the words "A specimen counts at each rank it is identified to, and no further." (numbers.md
  "Counting rules", which replaced the answer of 2026-10-21: [decisions.md](decisions.md), S-1); the exception 2026-11-04 (D-LST-1),
  widened to unidentifiable and unrecognized names 2026-12-23 (15:10, part B of the audit rows of this rule) and
  made so for unrecognized names, on places, bioregions, museums and projects, 2026-12-23 (15:45: "Class 2, and this
  is my yes").
- **Shown:** Subfamilies, Genera, Species and Specimens of every place and list; every count line and list of a
  search's result views (D-LST-8); every other count of taxa on the site.
- **Shared rule:** place pages and lists, in SQL: `PlaceTotals.rankCondition`
  (`src/org/calacademy/antweb/home/PlaceTotals.java:275`). The result views of a search, in Java, from the batch
  after pull request 521: the class IdentificationLevel of the search package (the five rows of the table, the
  placeholders, unidentifiable and unrecognized names), read by every count of those views.
- **Test:** `junit:PlaceTotalsDbTest#testSpecimensCountAtEachRankTheyAreIdentifiedTo`; from the batch after pull
  request 521: IdentificationLevelTest (the table row by row), IndetSearchDbTest (the searches he asked for) and
  PlaceIndetGenusDbTest (the exception). The widened exception, from the place pages change of 2026-12-23:
  PlaceUnresolvedNamesDbTest pins the unidentifiable case. From the change of 2026-12-23 (15:45, the pull request
  after 524): the same test class pins the unrecognized case on a country, a museum, a bioregion and a project (out
  of Genera, Valid and Curated; under All specimen names; it stays with a valid species from the literature or a
  curated morphospecies; it comes back when the name is valid; the stored Genera equals the Curated list), and
  ListViewTest the rule of the genus rows (ListView.keepGenus and BEYOND_GENUS_STATUSES: valid names and
  morphospecies are the evidence of a genus, an unrecognized name is not).

### D-NUM-6 Red-flagged specimens

- **Definition:** "A red-flagged specimen is still a specimen and still imaged, but for counting images exclude them
  everywhere; we want to bring them back into the fold later." A list row made from specimens never comes from a
  red-flagged specimen. Pages that show photos keep showing theirs, and numbers that count the pictures a page shows
  follow the pictures shown. Photographer and image upload numbers count work done and keep them. "A red-flagged
  specimen never counts, in any view, on any list." The red flag follows the current Bioregion Map Manager and
  Introduced Map Manager: the daily update checks every specimen again, not only at upload. The scope is lists and
  the numbers of places and names. Search: as the search returns; nothing is settled for it. As found in the code
  on 2026-12-23, a search leaves red-flagged specimens out unless its red flag option asks for them
  (`SpecimenDb.getFlagCriteria` in `AdvancedSearch.buildWhere`). One exception (2026-12-28, Brian Fisher, D-736: "I
  think it is fine to keep counting them"): Imaging progress counts red-flagged specimens in "Unimaged but with
  specimens" and "At CASC" of every row and in its download, because they can still be photographed
  (`ImagingProgressDb.SPECIMENS`, `UNIMAGED_SQL`).
- **Settled:** 2026-10-30 (lists), 2026-11-02 (follows the current map), 2026-11-09 (images); numbers.md "Red
  flags"; list design rules "Red flags and the biogeographic rules".
- **Shown:** every list from specimens; every Images, Imaged and species imaged number.
- **Shared rule:** `SpecimenDb.notRedFlagged` (`src/org/calacademy/antweb/home/SpecimenDb.java:702`) where the
  query joins the specimen; `StatisticsDb.NOT_RED_FLAGGED_IMAGE`
  (`src/org/calacademy/antweb/home/StatisticsDb.java:358`) on the image table alone.
- **Test:** `junit:NumberDecisionsDbTest#testPhotosOfRedFlaggedSpecimensAreNotCounted`;
  `junit:GeneraRuleDbTest#testListsFromSpecimensLeaveOutRedFlags`.

### D-NUM-7 Upload group numbers are today's numbers

- **Definition:** "Today's numbers." Groups, group and curator pages show the group's specimens as they are today,
  recounted in the daily update; an upload's own row keeps that upload's numbers. Species of a group follow D-SP-1.
- **Settled:** 2026-10-22 (Q13); Species rule 2026-10-28 (D7); numbers.md sections 5 and 5.2.
- **Shown:** `groups.do`, `group.do`, `curator.do`.
- **Shared rule:** `GroupCountDb.countColumns` (`src/org/calacademy/antweb/home/GroupCountDb.java:119`).
- **Test:** `inv:admin.groups`.

### D-NUM-8 Collaborating institutions

- **Definition:** the number of collaborating institutions is the number of museums on the Museums list.
- **Settled:** 2026-10-27 (B73); numbers.md section 3.
- **Shown:** `statsPage.do`, `museums.do`.
- **Shared rule:** `MuseumMgr.getMuseumCount` (`src/org/calacademy/antweb/util/MuseumMgr.java:50`).
- **Test:** `junit:CountRules20261027Test#testInstitutionsAreTheMuseumsListed`.

### D-NUM-9 Collection events

- **Definition:** habitat, microhabitat and method summaries count collection events; a specimen without a
  collection code is a collection event of its own. The Collections list of a search has one row for each collection code,
  whatever its case, and counts the specimens without a code apart. Maps give no number of collections.
- **Settled:** 2026-10-27 (B72); numbers.md section 3.
- **Shown:** species pages, field guides; the Collections list of a search.
- **Shared rule:** `Species.COLLECTION_EVENTS` (`src/org/calacademy/antweb/Species.java:829`); the Collections list:
  `PlaceRows` (`src/org/calacademy/antweb/search/PlaceRows.java:22`).
- **Test:** `junit:CountRules20261027Test#testSpecimensWithoutACollectionCodeAreCollectionEventsOfTheirOwn`;
  `junit:MapCountsTest#testLocalitiesAndCollections`.

### D-NUM-11 Unique map points

> Not changed by D-753 (30 Dec 2026); see the note at D-OTH-3.

- **Definition:** a map point is a distinct pair of latitude and longitude among the specimens; an exact 0 or a missing
  value in either of the two is no coordinates, as on every map before (the code of the maps, not new). Every large map counts them the same way: "1,404 specimens · 302 unique map points · 17 specimens
  without coordinates", the last a link to those specimens. The numbers in the legend are map points too. REPLACED
  (2026-12-27): "localities" for both coordinate pairs (genus maps) and locality codes (search maps).
- **Settled:** 2026-12-27 (12:12 and 12:19); D-719.
- **Shown:** over every large map of a search, a taxon, a country, an adm1, a museum or a group; map legends.
- **Shared rule:** `MapCounts` (`src/org/calacademy/antweb/MapCounts.java:23`).
- **Test:** `junit:MapCountsTest`; `e2e:test_map_counts.py`.

### D-NUM-12 Recorded localities

- **Definition:** a recorded locality is a place as it was recorded: a distinct locality code, whatever its case. A
  specimen without a code counts by its locality name, whatever its case, within its country and adm1; one with neither has no recorded
  locality. Localities are never merged: codes with the same name or the same coordinates are different localities.
  One code used by several institutions, or with several coordinates, is one locality. Codes that AntWeb made from
  coordinates at upload ("loc...") count like any other. The physical places may be fewer: AntWeb does not judge that.
- **Settled:** 2026-12-27 (12:12 and 12:19); D-720.
- **Shown:** the second line over every large map ("333 recorded localities"); the Localities list of a search.
- **Shared rule:** `MapCounts.localityKey` (`src/org/calacademy/antweb/MapCounts.java:48`); the list: `PlaceRows`
  (`src/org/calacademy/antweb/search/PlaceRows.java:22`).
- **Test:** `junit:MapCountsTest`; `e2e:test_map_counts.py`.

### D-NUM-10 Caste

- **Definition:** the caste of a specimen is read from its Life Stage field; "alate male" is a male; subcaste counts
  count only within their caste.
- **Settled:** 2026-10-27 (B69); numbers.md section 3.
- **Shown:** statistics page Images table, species pages' imaged castes, Compare images and View images Caste buttons.
- **Shared rule:** `Caste.getCasteValues` (`src/org/calacademy/antweb/Caste.java:338`).
- **Test:** `junit:CountRules20261027Test#testAlateMaleIsAMale`.

## 2. Specimens

### D-SPM-1 Which specimens are a place's

- **Definition:** a country: `specimen.country` is its name. An island that is its own country: the island's name
  (D-PL-3). An adm1: `specimen.country` is its parent country AND `specimen.adm1` is its name. A museum:
  `specimen.museum`. A bioregion: `specimen.bioregion`. A region or subregion: the specimens of its countries. "The
  same rule for every number, list, view and download of the place."
- **Settled:** adm1 by country and name 2026-11-09 (B26); islands 2026-11-11; flows/places.md "Which specimens are a
  place's". See [decisions.md](decisions.md), S-5.
- **Shown:** every place page, list, map, download and the API's place filters.
- **Shared rule:** `Geolocale.adm1Criteria` (`src/org/calacademy/antweb/geolocale/Geolocale.java:705`) and the
  criteria method above it for the other geolocales.
- **Test:** `inv:geo.adm1.country`; `junit:IslandCountryDbTest`.

### D-SPM-2 Specimens of a place page

Decisions: D-654, D-658 to D-660 (24 Dec 2026: the place page equals the search; one rule for every kind of place; unrecognized
names; projects; the row for specimens identified only to family) ([decisions.md](decisions.md)).

- **Definition:** the Specimens of a place page are every ant specimen of the place that is not red-flagged, whatever
  its name: a species, a morphospecies (curated or not), "(indet)", a name identified only to genus or family, a name
  AntCat calls unidentifiable or does not know. "The place page must equal the search for the same place." Non-ants
  and red-flagged specimens never count. The same specimens make Imaged specimens, Images and "specimens by
  subfamily", where the specimens identified only to family have their own row, "so that the rows add up to the
  total". One rule for every kind of place: country, state or province, island, bioregion, museum; a region or
  subregion counts the specimens of its countries, each once. A project is not a place: its Specimens are the
  specimens, collected anywhere, of the species and subspecies on its list, without the red-flagged ones ("take out
  red-flagged specimens, nothing else").
  The species, genus and subfamily numbers do not change: they are counted from the place's list (D-NUM-5, D-SP-*),
  and a specimen of an unrecognized name never makes a species. The Specimens column of a species list keeps the
  count of each row.
- **Example:** Mayotte showed 1,696 specimens; a search for Mayotte finds 1,801 (93 specimens of morphospecies no
  curator listed, 12 "(indet)"). Madagascar: 116,888 on the page, 141,632 in the search (production, 24 Dec 2026).
- **Replaces:** "Ant specimens collected in this country and identified to a species, morphospecies, or unidentified
  taxon. The number is the sum of the place's list rows, on every kind of place" (2026-10-20 and 2026-10-28, decision
  D4): a country's or state's list has rows only for valid names and curated morphospecies, so that sum left the
  other specimens out, and no list count left out red-flagged specimens.
- **Settled:** 2026-12-24 (Brian Fisher, 07:05 and 07:21 Pacific).
- **Shown:** place pages, lists of places, the chart "Taxa and specimens by subfamily" (until 2026-12-28 "Species and specimens per subfamily", D-732), the API's place counts.
- **Shared rule:** `PlaceSpecimens.counted` (`src/org/calacademy/antweb/home/PlaceSpecimens.java:75`): `counted`, `of`, `count`,
  `slices`; the images through `PlaceImageCountDb.sources`.
- **Test:** `junit:PlaceEqualsSearchDbTest`; `inv:place.totals.specimens`; `inv:place.pies`;
  `tests/e2e/test_place_equals_search.py`; `tests/e2e/test_place_recalc.py`.

### D-SPM-3 A specimen filed under a junior synonym belongs to the valid species

- **Definition:** "A specimen filed under a junior synonym belongs to the valid species." Its specimens and its
  images count under the valid name on museum, bioregion and project lists.
- **Settled:** 2026-10-22 (B38); images 2026-10-28 (decision D3, "images follow the Specimens rule"); numbers.md
  sections 3 and 5.
- **Shown:** list rows' Specimens and Images; place Images and Imaged specimens.
- **Shared rule:** `PlaceTotals.specimensByListNameSql` (`src/org/calacademy/antweb/home/PlaceTotals.java:488`) and
  `PlaceTotals.imagesByListNameSql` (`src/org/calacademy/antweb/home/PlaceTotals.java:537`).
- **Test:** `junit:PlaceImageCountDbTest#testImagesOfASynonymCountUnderTheValidName`.

### D-SPM-4 Country search

- **Definition:** "Country search: every ant specimen record whose country in AntWeb is the country." An island
  that is its own country is not part of its political parent.
- **Settled:** 2026-11-10, islands 2026-11-11; flows/api.md.
- **Shown:** the API's `country=`, the data extract (`tools/export/specimen_extract.py`), Advanced Search.
- **Shared rule:** no shared rule yet: copies at `api/v3.1/api.py`, `tools/export/specimen_extract.py` and
  `AdvancedSearch` (`src/org/calacademy/antweb/search/AdvancedSearch.java:1`).
- **Test:** `e2e:test_island_countries.py`.

### D-SPM-5 Non-ant specimens

- **Definition:** non-ant specimens stay findable by search and are kept off place pages. As found in the code on
  2026-12-23, the search forms send `family=formicidae`, so a search returns other families only when the family
  criterion is changed or left out.
- **Settled:** 2026-10-21; Brian Fisher's message of 2026-12-23 ("On 21 October I decided that non-ant specimens stay
  findable by search and are kept off place pages"); numbers.md section 3 "Ants only".
- **Shown:** Advanced Search and its result views (findable); place pages, lists, home page (not counted).
- **Shared rule:** place numbers: `PlaceTotals.ANTS` (`src/org/calacademy/antweb/home/PlaceTotals.java:325`); search: the family criterion
  of `AdvancedSearch` (`src/org/calacademy/antweb/search/AdvancedSearch.java:227`).
- **Test:** `inv:stats.nonants`.

## 3. Names

### D-NAM-1 Valid name

- **Definition:** a valid name is a name AntCat calls valid. "The names AntCat calls valid."
- **Settled:** 2026-11-02 (views of lists); numbers.md "Views of lists".
- **Shown:** every list, count and status icon.
- **Shared rule:** `taxon.status = 'valid'`, as in `PlaceTotals.VALID_CONDITION`
  (`src/org/calacademy/antweb/home/PlaceTotals.java:378`).
- **Test:** `junit:StatusChoiceTest`.

### D-NAM-2 Synonym

- **Definition:** a synonym is never listed or counted as a name of its own: not in Species, Endemic or Introduced
  ("no synonyms"). Its specimens belong to the valid species (D-SPM-3).
- **Settled:** 2026-10-27 (B70), 2026-10-22 (B38); numbers.md section 3.
- **Shown:** lists, `endemic.do`, `introduced.do`.
- **Shared rule:** `PlaceTotals.flaggedCondition` (`src/org/calacademy/antweb/home/PlaceTotals.java:813`) and
  `TaxonSetDb.renameToValid` (`src/org/calacademy/antweb/home/TaxonSetDb.java:18`).
- **Test:** `junit:CountRules20261027Test#testEndemicAndIntroducedListsAndNumbersShareTheStatusRule`.

### D-NAM-3 Morphospecies

> Kept by D-SYS-1 (D-749, 30 Dec 2026): a curated morphospecies is recognized for all of AntWeb; its place on a list needs evidence there.

- **Definition:** a morphospecies (status morphotaxon) counts as a species together with valid names (D-SP-1), never
  toward endemism ("a morphospecies code from one collection is not comparable with another's"), and is not a valid
  name. A morphospecies is "curated" once a curator has put it on a list (D-SP-4). Morphospecies codes are not
  italicized; the genus stays in italics.
- **Settled:** 2026-10-22 (endemism), 2026-10-28 (counting), 2026-11-02 (curated), 2026-12-16 (not in italics);
  numbers.md sections 5 and 5.1; project record of 2026-12-16.
- **Shown:** lists, place pages, search results, anywhere a name is written.
- **Shared rule:** `PlaceTotals.SPECIES_STATUSES` (`src/org/calacademy/antweb/home/PlaceTotals.java:72`); italics:
  `SciName.html` (`src/org/calacademy/antweb/util/SciName.java:40`).
- **Test:** `junit:CountRules20261028Test`; `unit:test_italic_names_sections_map_zoom.py`.

### D-NAM-4 "(indet)": identified only to genus

- **Definition:** a specimen identified only to genus has one name, `<Genus> (indet)`, the epithet in parentheses.
  It is not a species and is never counted as one; its genus counts as a genus and its specimens count as
  specimens. "(indet)" is not a valid name and is not italicized. "_indet_" in an upload is "(indet)". In a search
  it is never among the species: its specimens are said apart on the count line and listed under the species as
  "Unidentified material" (D-NUM-5, D-LST-8; until 2026-12-23 it was counted among the names of a search, S-16).
- **Settled:** 2026-10-28 (one form, not a species), 2026-11-04 ("_indet_"), 2026-12-16 (not in italics),
  2026-12-23 (never a species in a search either);
  numbers.md "Names not identified to genus" and "Counting rules"; list design rules "Rows".
- **Shown:** genus pages ("Not identified to species: Lividopone (indet), 45 specimens (4 imaged)"), lists (view All
  specimen names only), search results.
- **Shared rule:** `PlaceTotals.countsAsSpecies` (`src/org/calacademy/antweb/home/PlaceTotals.java:132`); the line
  under species lists: `GenusOnly` (`src/org/calacademy/antweb/home/GenusOnly.java:26`).
- **Test:** `e2e:test_numbers_lists.py::test_species_lists_show_valid_names_and_morphospecies_only`.

### D-NAM-5 Names not identified to genus

- **Definition:** names not identified to genus (the genus part is indet, (indet), or a subfamily in parentheses)
  "do NOT count as species anywhere" (species totals, endemism, the species counts of lists). Their specimens still
  count in the specimen totals. No placeholder genus rows are made for them.
- **Settled:** 2026-10-22; numbers.md "Names not identified to genus".
- **Shown:** every species count; a search's Species list, under the species, as "Unidentified material" (D-LST-8;
  until 2026-12-23 one line, "N specimens not identified to genus (not counted as species)").
- **Shared rule:** `PlaceTotals.identifiedToGenus` (`src/org/calacademy/antweb/home/PlaceTotals.java:306`) and its
  Java twin `PlaceTotals.isIdentifiedToGenus`.
- **Test:** `junit:TaxonTreeCountDbTest#testANameNotIdentifiedToGenusIsNotASpecies`.

### D-NAM-6 Subspecies

- **Definition:** subspecies are counted with species where the label says "species / subspecies" (place pages,
  lists); the home page counts species rank only and says so. In a pasted list of names a species name finds that
  species only; a subspecies must be in the list by its own name.
- **Settled:** place lines 2026-11-11; home page 2026-11-06; pasted lists 2026-12-16; numbers.md rows 1, 22, 23 and
  "The rule of the place page's list numbers". See [decisions.md](decisions.md), S-2.
- **Shown:** place pages, lists, home page, Advanced Search.
- **Shared rule:** `PlaceTotals.VALID_CONDITION` (`src/org/calacademy/antweb/home/PlaceTotals.java:378`) for
  "species / subspecies"; `StatisticsDb.LIVING_SPECIES_SQL` (`src/org/calacademy/antweb/home/StatisticsDb.java:578`)
  for species rank only.
- **Test:** `junit:PlaceTotalsDbTest#testHomeNumbersOf20261106`.

### D-NAM-7 Fossil

- **Definition:** fossil taxa are not in place totals ("no"), except on a museum's page, whose Genera and Species count
  everything the museum holds and say how many are fossil (D-725, 2026-12-27); Valid species are extant. Fossils have
  their own list (Fossil Ants) and their own view. On Fossil Ants and the AntCat list the fossil names count, and
  those pages never say "living": "fossil ants are fossil: how can you mention living in the same phrase". A genus
  list's Fossil view is "a list of genera with fossil species, not of fossil genera".
- **Settled:** 2026-10-21 (Q5), 2026-11-06 (genera with fossil species), 2026-11-11 (Fossil Ants wording);
  numbers.md sections 5 and 5.1.
- **Shown:** place pages, lists (Fossil button), `project.do?name=fossilants`, `statsPage.do`.
- **Shared rule:** `t.fossil = 0` in `PlaceTotals.VALID_CONDITION`
  (`src/org/calacademy/antweb/home/PlaceTotals.java:378`); the two lists' own views: `StatusSet.OWN_SET_CHOICES`
  (`src/org/calacademy/antweb/StatusSet.java:106`).
- **Test:** `e2e:test_fossil_page_counts.py`.

### D-NAM-8 Genera

- **Definition:** "Genera = valid genera + morphogenera." A genus value with parentheses and a subfamily or family
  name is undetermined, never a genus. Genus names AntCat does not know are not genera; they stay on the lists.
- **Settled:** 2026-10-30; numbers.md "Genera and subfamilies rule".
- **Shown:** Genera of every place and, the same number, Bioregion Data of the Statistics page (2026-12-27); a museum's
  Genera are its living and extinct genera together, the Statistics page says them apart (Valid Extant, Valid Fossil); the subfamily rows' "N Genera", upload groups, the API's genusCount.
- **Shared rule:** `PlaceTotals.countsAsGenus` (`src/org/calacademy/antweb/home/PlaceTotals.java:170`).
- **Test:** `junit:GeneraRuleDbTest#testJavaAndSqlGenusRulesAgree`.

### D-NAM-9 Subfamilies

> Label, changed by D-SYS-1 (D-751), not yet built: on an inventory (the list of a place, museum, bioregion, project or taxon) the view named "All specimen names" here will be labelled "All names"; in a search the label stays "All specimen names". Until built, this definition describes the pages.

- **Definition:** "Subfamilies = valid subfamilies only", everywhere, curated projects too. Unknown subfamily names
  stay on the lists but are not counted. The placeholder "(formicidae)" is not counted either; since 2026-12-27 it is
  no row of the list in All specimen names: the link "Specimens identified only to subfamily or family" under the
  header opens those specimens (D-LST-14, D-728: "Names are not identified to subfamily or family. Specimens are.").
- **Settled:** 2026-10-30; numbers.md "Genera and subfamilies rule". See [decisions.md](decisions.md), S-3.
- **Shown:** Subfamilies of every place and the Formicidae row of every list.
- **Shared rule:** `PlaceTotals.countsAsSubfamily` (`src/org/calacademy/antweb/home/PlaceTotals.java:205`).
- **Test:** `junit:GeneraRuleDbTest#testSubfamiliesCountValidSubfamiliesOnly`.

### D-NAM-10 The words for names: protonym and current valid name

- **Definition:** AntWeb's labels use AntCat's terms, "Protonym" and "Current valid name", never invented wording
  such as "filed under". Almost every search wants the current valid name or the morphospecies code; only a type
  search needs the protonym. The protonym shown and searched is the cleaned one, without joiner words such as "var."
  or "subsp.".
- **Settled:** 2026-12-21; flows/search.md (type search); project record of 2026-12-21.
- **Shown:** search page, result views, specimen pages.
- **Shared rule:** `CleanName` (`src/org/calacademy/antweb/search/CleanName.java:21`) for the cleaned protonym;
  labels: no shared rule yet: copies at `web/search/filters-body.jsp` and `web/specimen-body.jsp`.
- **Test:** `junit:TypeOfSearchTest`.

### D-NAM-11 A name that replaced a homonym

- **Definition:** the page of a valid species or subspecies that replaced a homonym shows, under the taxonomic history
  and without opening it, "For the history of this species under the replaced name Anoplolepis longipes (Jerdon, 1851),
  see AntCat" ("this subspecies" on the page of a subspecies), linked to the homonym in AntCat; one sentence for each
  such homonym. Only for a homonym that was in use as a name: its own history in AntCat has a line that says more than
  "homonym of" and "Replacement name", namely one with "Status as species", "Status as subspecies", "Subspecies of",
  "Senior synonym of" or "Material referred" (these five give AntCat's own list of homonyms with citations, 255 on 30
  Dec 2026). The link to the current name is given only when AntWeb has its page. A homonym that AntWeb has no page for answers "X (author)
  is a homonym, replaced by Y. Its history is in AntCat." in place of "AntWeb has no taxon named X".
- **Settled:** 2026-12-30 (D-756).
- **Shown:** species and subspecies pages (`description.do`); the not-found answer of the taxon pages (`description.do`,
  `browse.do`, `images.do`). Not yet: the search box and the field guide, which still answer "AntWeb has no taxon named X".
- **Shared rule:** `ReplacedHomonyms.hasStatusHistory` (`src/org/calacademy/antweb/upload/ReplacedHomonyms.java:60`).
- **Test:** `junit:ReplacedHomonymsTest`.

### D-NAM-12 The published treatment behind an old name's current status

- **Definition:** the note at the top of the page of a name that is not valid gives AntCat's phrase for the published
  treatment that supports its current taxonomic status, at most two papers with page and links ("Synonym of Iridomyrmex anceps (Roger, 1863) in Heterick &
  Shattuck, 2011: 40 PDF"), then the current valid name with author and year. Where the phrase itself names the current
  valid name, that name in the phrase is the link to its page and it is not said again. Without such a phrase (AntCat has no clear
  act) the note keeps AntWeb's sentence, with the author and year of the current name ("Phacota is a synonym of
  Monomorium Mayr, 1855."). The phrase is shown as AntCat gives it; the limit of two papers is AntCat's. A type specimen (its type status counts as a type)
  shows the phrase of the name in its type status under that status; nothing when that name is valid or has no phrase.
- **Settled:** 2026-12-30, 2026-12-31 and 2027-01-01 (D-766, D-762).
- **Shown:** the Overview, list and Images views of a taxon; the Overview, Images and Map views of a specimen. Not on a
  specimen's own note about its present name, and not in the hints of a search.
- **Shared rule:** `StatusAct.clean` (`src/org/calacademy/antweb/upload/StatusAct.java:36`).
- **Test:** `junit:StatusActTest`.

## 4. Species and valid species

### D-TAX-1 Taxon, taxa (the words of the counts)

> Label, changed by D-SYS-1 (D-751), not yet built: on an inventory (the list of a place, museum, bioregion, project or taxon) the view named "All specimen names" here will be labelled "All names"; in a search the label stays "All specimen names". Until built, this definition describes the pages.

Decisions: D-732 (taxon policy, version 1.0) ([decisions.md](decisions.md)).

- **Definition:** a taxon is "a taxonomic unit, whether named or not" (ICZN glossary). The working rule of AntWeb's species-level
  inventories: the taxa counted are the valid species, the valid subspecies and the morphospecies the inventory includes
  (D-SP-1), each once, and the three are said separately: "26 taxa (9 species, 1 subspecies, 16 morphospecies)". A species and
  its subspecies can both be in a count. The count describes the inventory; it is not species richness (D-SP-7).

  | Word | Used for |
  |---|---|
  | taxa | species, subspecies and morphospecies counted one by one |
  | species | counts at species rank only; the names of the list and the navigation ("Species"); the numbers of a field guide's own pages, which gives a species and its subspecies one page ("valid species and curated morphospecies") |
  | One per taxon, Only taxa with images | the switches of View images and the field guide (until 2026-12-28 "One per species", "Only species with images") |
  | valid species and subspecies | counts of both, without morphospecies (also "N valid species and subspecies without images") |
  | names | synonyms, combinations, "(indet)", unidentifiable and unrecognized names; rows of All specimen names that hold any of these; a list a visitor pastes |
  | specimens | specimen records |

- **Settled:** 2026-12-28 05:09 (Brian Fisher; it replaces "names" and "species, subspecies and morphospecies" of 27 December in the count lines).
- **Shown:** every count line of a search, every species list and Images page, the place pages and their charts,
  `howAntWebCounts.do`.
- **Shared rule:** `TaxonWords` (`src/org/calacademy/antweb/util/TaxonWords.java:19`) for the words; the counting is D-SP-1 and D-NUM-5.
- **Test:** `junit:TaxonWordsTest`; `unit:test_taxon_words.py`.

### D-SP-1 Species (the count "Species, subspecies and morphospecies")

- **Definition:** names of rank species or subspecies with status valid or morphotaxon only, ants, identified to
  genus. Indetermined, unidentifiable and unrecognized names "never count as species".
  They are said as taxa, with the three kinds (D-TAX-1; until 2026-12-28 the line under the table of every place page said that the number counts
  names: "Different morphospecies names may refer to the same biological species"). The number is no count of biological species. "We should never inadvertently present a
  count of names as a measure of species richness" (D-728, all of AntWeb; richness: D-SP-7). A morphospecies is a
  species-level identification whether or not it is on a curated list. A geographic page documents the known fauna and
  counts the curated ones only (D-SP-3: codes assigned independently may stand for the same species), so do project
  pages; a museum page documents the collection and counts all (D-725, D-729).
- **Settled:** 2026-10-28; numbers.md "Counting rules". See [decisions.md](decisions.md), S-1.
- **Shown:** place pages, list headers, genus rows' Species, upload groups, the API's speciesCount.
- **Shared rule:** `PlaceTotals.countsAsSpecies` (`src/org/calacademy/antweb/home/PlaceTotals.java:132`) with
  `PlaceTotals.SPECIES_STATUSES` (`src/org/calacademy/antweb/home/PlaceTotals.java:72`).
- **Test:** `junit:CountRules20261028Test`; `inv:place.totals.species`.

### D-SP-2 Valid species

- **Definition:** "Currently valid, formally named, extant species and subspecies. Excludes morphospecies and
  unidentified taxa." (the text on every place page; until 2026-12-27 "living (non-fossil)", the same rule: D-727).
- **Settled:** 2026-10-20 (place page statistics specification; unchanged 2026-10-28); numbers.md "Counting
  rules", row 23.
- **Shown:** place pages ("Valid species and subspecies"; on a museum's page and list "Valid extant species and
  subspecies", because its fossil species are counted apart: D-731), lists (view Valid), `statsPage.do`.
- **Shared rule:** `PlaceTotals.VALID_CONDITION` (`src/org/calacademy/antweb/home/PlaceTotals.java:378`).
- **Test:** `inv:place.totals.species`; `junit:StatusChoiceTest`.

### D-SP-3 The species lines of a place page, and their order

> Changed by D-SYS-1 (D-751), not yet built: the line that names the view "All specimen names" will say "All names" on inventories. Until built, this definition describes the pages.

- **Definition:** "We want valid species first - that is the rule for all lists, after that is with morpho - like in
  all the lists." First "Valid species and subspecies" (the rows of the list's view Valid), then
  "Taxa: species, subspecies and morphospecies" (until 2026-12-28 "Species, subspecies and morphospecies", D-732; the rows of the view the list opens with: Curated; a museum's: All specimen names, D-725). The same lines, order and
  links on every place page.
- **Settled:** 2026-11-11; numbers.md "The rule of the place page's list numbers". The order of the groups of a
  place page is of 2026-10-20: Taxonomic diversity; Endemism and introduced species; Specimen holdings; Image
  documentation. See [decisions.md](decisions.md), S-13.
- **Shown:** every place page; Fossil Ants and the AntCat list.
- **Shared rule:** `web/overview-body.jsp` (`web/overview-body.jsp:266`) for the lines; the numbers:
  `PlaceViewTotalDb` (`src/org/calacademy/antweb/home/PlaceViewTotalDb.java:95`).
- **Test:** `e2e:test_fossil_page_counts.py`; `e2e:test_numbers_lists.py::test_list_headers_equal_place_numbers_of_every_kind`.

### D-SP-4 Curated morphospecies

> Kept and clarified by D-SYS-1 (D-749, 30 Dec 2026): recognition is global; "where its specimens were collected" is the evidence of occurrence in that place, not a second act of curation.
> Changed by D-767 (1 Jan 2027). Settled text: "a morphospecies is curated when it is on any list entry a curator wrote". Now also: a morphospecies stays curated after the daily update took its curator's entry off a list for want of a specimen from that place (its name is kept in the table morphospecies_recognized), and a morphogenus stays curated through such a morphospecies. Reason, Brian Fisher: "a morphospecies requires a speicmen"; curation recognizes the code, specimens give its distribution. A morphospecies whose specimens are later moved to another name (a new genus) is a new name: it is curated when a curator enters it.

- **Definition:** a morphospecies is curated when it is on any list entry a curator wrote (sources curator,
  speciesList, speciesListTool, speciesListUpload). Once curated it is in the Curated view of every place where it
  is on the list or where its specimens were collected. A curator who removes it from one place's list takes it off
  that place only; un-curating it everywhere is an admin action (its curators' entries removed and its row deleted from
  morphospecies_recognized; there is no page for it). Any curator may curate and may edit any place's
  list; every change is recorded with the curator and the date.
- **Settled:** 2026-11-02; list design rules "Curated morphospecies"; numbers.md "Views of lists".
- **Shown:** the Curated view of every list; the row "Taxa: species, subspecies and morphospecies" of place pages (D-732).
- **Shared rule:** `ListView.vettedCondition` (`src/org/calacademy/antweb/ListView.java:104`) with
  `CuratorTaxonSetDb.CURATOR_SOURCES` (`src/org/calacademy/antweb/home/CuratorTaxonSetDb.java:42`) and
  `MorphoLocalSpecimen.recognizedCondition` (`src/org/calacademy/antweb/home/MorphoLocalSpecimen.java`).
- **Test:** `junit:ListViewTest`; `junit:PlaceTaxonNotesDbTest`; `junit:MorphoLocalSpecimenDbTest`.

### D-SP-5 Valid living ant species (home page)

- **Definition:** valid ant species, species rank only, identified to genus, not fossil; fossil species shown apart.
- **Settled:** 2026-11-06 (release 9.3.0); numbers.md row 1.
- **Shown:** home page box "AntWeb in numbers"; `statsPage.do` Global Data (Extant, Valid species).
- **Shared rule:** `StatisticsDb.LIVING_SPECIES_SQL` (`src/org/calacademy/antweb/home/StatisticsDb.java:578`).
- **Test:** `junit:PlaceTotalsDbTest#testHomeNumbersOf20261106`; `inv:home`.

### D-SP-6 Which species counts may be quoted

- **Definition:** country, region and bioregion lists are curated, so their species counts (morphospecies included)
  are meaningful. All AntWeb holds every morphospecies; its count is not quoted as fact. The Bolton World Catalog and
  the museums' species-per-country charts count valid species only.
- **Settled:** 2026-12-12; project record of that day.
- **Shown:** place charts, `statsPage.do`, museum pages.
- **Shared rule:** no shared rule yet: copies at `PlaceCharts` (`src/org/calacademy/antweb/util/PlaceCharts.java:1`).
- **Test:** no test yet.

### D-SP-7 Species richness of a place: subspecies roll up to their species (richness only)

Decisions: D-600 (species richness, points 1 to 8) ([decisions.md](decisions.md)).

- **Definition:** in a species-richness count each species counts once, whatever number of its subspecies is
  recorded. A place known only from a subspecies counts its species. The number of subspecies is given separately.
  This is the richness definition only: the place page's "Species / subspecies" number (D-SP-1) does not change,
  and an answer that gives a richness count says that it differs from that number.
- **Settled:** 2026-12-23 19:54, Brian Fisher (species-richness option for the API; on the roadmap, not built).
- **Shown:** nowhere yet.
- **Shared rule:** no shared rule yet.
- **Test:** no test yet.

## 5. Species with specimens

### D-SWS-1 Species with specimens

- **Definition:** valid living ant species (D-SP-5) with at least one specimen record in AntWeb. Imaged is at most
  with specimens, which is at most valid living species.
- **Settled:** 2026-11-06; numbers.md rows 1, 3 and 122.
- **Shown:** home page, `statsPage.do`, the imaging progress page ("unimaged, with specimens").
- **Shared rule:** `StatisticsDb.LIVING_SPECIES_WITH_SPECIMENS_SQL`
  (`src/org/calacademy/antweb/home/StatisticsDb.java:580`).
- **Test:** `e2e:test_home_numbers.py::test_home_box_numbers_nest_and_shares_are_right`.

## 6. Images

The four definitions D-IMG-1 to D-IMG-4 were settled on 20 October 2026 and restated on 23 December 2026. They are
the ones on the place pages (working notes, "Settled definitions: images": "do not ask again"; "one shared rule in
the code for all views"). "Images" means images of the ant only. The place page specification of 2026-10-20
counted labels under "Images" and called images of the ant "Ant images"; Brian Fisher changed that on 2026-10-27
and restated it on 2026-12-23 ([decisions.md](decisions.md), S-9). The repository records the same decision as Q6 of 2026-10-21 ("a specimen is not
imaged, or a species is not imaged, if it has only label images") and as "Definitions" of 2026-10-27 (numbers.md
section 1). Label images still show on the specimen page and in View images when someone asks for labels.

### D-IMG-1 Image files

- **Definition:** Image files: every image file, of the ant and of labels.
- **Settled:** 2026-10-20; this naming 2026-10-27, restated 2026-12-23; working notes "Settled definitions:
  images"; numbers.md section 1 "Definitions".
- **Shown:** place pages ("Image files"), lists of places, upload lists and reports, photographers, the API's
  `imageCount`.
- **Shared rule:** no shared rule yet (a count of every image row): the text is `ImageCounts.FILES_DEFINITION`
  (`src/org/calacademy/antweb/ImageCounts.java:29`); copies of the count at `PlaceImageCountDb`
  (`src/org/calacademy/antweb/home/PlaceImageCountDb.java:141`) and `AdvancedSearch.IMAGE_COUNT`
  (`src/org/calacademy/antweb/search/AdvancedSearch.java:1076`).
- **Test:** `unit:test_image_counts_defined.py`.

### D-IMG-2 Images

- **Definition:** Images: images showing the ant, meaning head, profile, dorsal, ventral, field and any other view that isn't a label.
- **Settled:** 2026-10-20; this naming 2026-10-27, restated 2026-12-23; working notes "Settled definitions:
  images"; numbers.md section 1 "Definitions".
- **Shown:** every "Images" number: place pages, the Images column of every list, home page, `statsPage.do`,
  specimen rows ("5 Images + label"), the API's `antImageCount`.
- **Shared rule:** `StatisticsDb.ANT_IMAGE` (`src/org/calacademy/antweb/home/StatisticsDb.java:345`): shot type is
  not `l`. The line under every list or table with an Images number: `web/common/imagesDefinition.jsp`
  (`web/common/imagesDefinition.jsp:4`).
- **Test:** `unit:test_image_counts_defined.py`.

### D-IMG-3 Label images

- **Definition:** Label images: images of specimen labels, always named as such and never counted under Images.
- **Settled:** 2026-10-20; this naming 2026-10-27, restated 2026-12-23; working notes "Settled definitions:
  images"; numbers.md section 1 "Definitions".
- **Shown:** next to the number of images ("5 Images + label", "5 Images + 2 labels", "Label only", "No Images"), or
  in their own row or column (place pages, the statistics page's Images table); the API's `labelImageCount`.
- **Shared rule:** `ImageCounts.text` (`src/org/calacademy/antweb/ImageCounts.java:39`) for the wording;
  `StatisticsDb.LABEL_IMAGES_SQL` (`src/org/calacademy/antweb/home/StatisticsDb.java:533`) for the count.
- **Test:** `unit:test_image_counts_defined.py::test_specimen_counts_show_labels_apart`.

### D-IMG-4 Imaged specimen

- **Definition:** Imaged specimen: a specimen with at least one image of the ant; label-only specimens don't count.
- **Settled:** 2026-10-20 (place pages: "Specimens with at least one image of the ant. Excludes specimens with only
  label images"), restated 2026-12-23 (this wording); numbers.md Q6 (2026-10-21) and B71 (2026-10-27).
- **Shown:** place pages ("Imaged specimens"), home page, "(M imaged)" on browse and species pages, the Imaged
  column of result lists, "with images" in result count lines.
- **Shared rule:** `StatisticsDb.ANT_IMAGED` (`src/org/calacademy/antweb/home/StatisticsDb.java:381`) in SQL;
  `Specimen.getHasImages` (`src/org/calacademy/antweb/Specimen.java:689`) in Java.
- **Test:** `junit:CountRules20261027Test#testASpecimenWithOnlyLabelPhotosIsNotImaged`.

### D-IMG-5 Species imaged

- **Definition:** a species is imaged when a specimen filed under it has an image of the ant, anywhere in AntWeb;
  label images never count. On the home page: valid living ant species imaged, with its share of valid living
  species. On a place page: "we care how many of the species from that place are imaged": "Species imaged: N of M"
  (the bar's words until 2026-12-28), the taxa of the place's list in its default view (valid names and curated morphospecies; a museum's: every valid name
  and morphospecies it holds, D-725), not specimens imaged. Since 2026-12-28 (D-732) the bar says "Image coverage — worldwide", and a second one
  "Image coverage — specimens from China" (a museum: "specimens from this collection") the valid species and subspecies with an image of a specimen
  from there, as Imaging progress counts them ("Imaged from here"), of the valid species and subspecies.
- **Settled:** 2026-10-21 (Q6), 2026-11-06 (home page), 2026-12-11 (place pages count species); numbers.md row 3;
  data-model.md `place_view_name`.
- **Shown:** home page, `statsPage.do`, genus rows' "Taxa imaged", the images view's header, place charts.
- **Shared rule:** `StatisticsDb.LIVING_SPECIES_IMAGED_SQL` (`src/org/calacademy/antweb/home/StatisticsDb.java:581`)
  for the home page; for any set of names `StatisticsDb.antImagedNames`
  (`src/org/calacademy/antweb/home/StatisticsDb.java:391`; a place page reads it through `antImagedNamesKept`).
- **Test:** `inv:stats.imaged`; `junit:PlaceTotalsDbTest#testHomeNumbersOf20261106`.

### D-IMG-6 Unimaged

- **Definition:** "Unimaged" always means no photo of the ant anywhere in AntWeb; label photos never count.
- **Settled:** 2026-10-22 (Q12); numbers.md section 5.2.
- **Shown:** `taxonomicPage.do?isImaged=false`, the images view's "with no image in AntWeb", the API's
  `/unimagedGeolocaleTaxa`, the imaging progress page.
- **Shared rule:** `StatisticsDb.antImagedNames` (`src/org/calacademy/antweb/home/StatisticsDb.java:391`).
- **Test:** `e2e:test_numbers_images.py::test_no_image_list_names_the_children_without_pictures`.

### D-IMG-7 Images from anywhere

> Changed by D-SYS-1 (D-747). Built: opened from the page or list of a place, museum, bioregion or project, View images and Compare images take the taxa of its list in the Names setting (`search.Inventory`, address part `inventory=`), a listed taxon without a local specimen included, and a line names the list, its taxa and those without images. The Field guide opened there has the names of the list in the same setting. Not yet built: a row for a taxon without images, and the choice named "<scope> only" (it reads "This search").

Decisions: D-593 (View images: the default From of each view) ([decisions.md](decisions.md)).

- **Definition:** "Keep the best pictures from anywhere (people looking at a list want a picture of the species)."
  Specimen counts stay per place; images help identification wherever the specimen came from. The Images number of a
  list row is the name's images in all of AntWeb; a species images page shows the place's specimens first. Compare
  images and View images of a search with a place take the species from the search and their images from all of
  AntWeb by default: "if you are trying to ID a species known from Mayotte you would want to see all images for those
  species ... that should be the default".
- **Settled:** 2026-10-27 (lists and images pages), 2026-12-22 (search views); numbers.md "Images from anywhere";
  flows/search.md.
- **Shown:** lists' Images column, `images.do`, Compare images, View images (switch "From").
- **Shared rule:** `ImagesAnywhere` (`src/org/calacademy/antweb/ImagesAnywhere.java:25`) for lists and pages;
  `CompareImages.imagesFromAll` (`src/org/calacademy/antweb/search/CompareImages.java:118`) for the search views.
- **Test:** `unit:test_images_anywhere.py`; `unit:test_images_from_all_antweb.py`.

### D-IMG-8 One specimen for a species: picked, else suggested

- **Definition:** where one specimen stands for a species, it is the curator's pick, else the specimen AntWeb
  suggests, labelled "suggested". The suggested worker by default; the suggested major only when the caste selector
  selects major. Compare images shows picked images first, then types. View images opens with one specimen per
  taxon ("One per taxon" since 2026-12-28, D-732, before "One per species"): "which I think is what most people want to see first, and then give the option for all specimens".
- **Settled:** 2026-12-12 (picked before types), 2026-12-14 and 2026-12-15 (suggested), 2026-12-22 (View images
  default); data-model.md; flows/search.md.
- **Shown:** species pages, place image lists, Compare images, View images, field guides.
- **Shared rule:** `Suggestion.BETTER` (`src/org/calacademy/antweb/search/Suggestion.java:38`): a full head, profile
  and dorsal set, a non-type before a type, the photographer's pick rate, the code. Not one rule yet: the search
  views repeat the order in `CompareImages.onePerSpecies` (`src/org/calacademy/antweb/search/CompareImages.java:229`).
- **Test:** `junit:CompareImagesTest`; `unit:test_view_images_one_per_species.py`.

### D-IMG-9 Label-only specimens are shown, never counted

- **Definition:** a specimen whose only images are labels is shown on a species images page after the imaged
  specimens, its cell saying "Label only". It is never counted as imaged.
- **Settled:** 2026-11-14; flows/taxon-pages.md.
- **Shown:** `images.do` of a species, View images of a pasted list of codes.
- **Shared rule:** `ImageCounts.text` (`src/org/calacademy/antweb/ImageCounts.java:39`).
- **Test:** `unit:test_image_counts_defined.py::test_specimen_counts_show_labels_apart`.

### D-IMG-10 Shot types

- **Definition:** "h head, p profile, d dorsal, v ventral, f field image, l label; other letters shown as 'other'."
  Every shot that is not `l` is an image of the ant (D-IMG-2).
- **Settled:** 2026-10-20; place page statistics specification.
- **Shown:** place pages ("N head, N profile, N dorsal, N ventral, and N field"), specimen pages, View images.
- **Shared rule:** `ImageShots.name` (`src/org/calacademy/antweb/ImageShots.java:29`) for the names; `StatisticsDb.ANT_IMAGE`
  (`src/org/calacademy/antweb/home/StatisticsDb.java:345`) for "not a label".
- **Test:** `junit:ImageShotsTest`.

### D-IMG-11 Compare images: a species with only another view of the ant

- **Definition:** in Compare images, when a species has only a ventral, field or other image of the ant, that image
  is shown in its column with the view named, in place of an empty column. Not built yet (2026-12-23): for the next
  class 1 batch.
- **Settled:** 2026-12-23; Brian Fisher's message of that day.
- **Shown:** Compare images.
- **Shared rule:** no shared rule yet: not built; the columns are read with `shot_type in ('h', 'p', 'd')` in
  `AdvancedSearch` (`src/org/calacademy/antweb/search/AdvancedSearch.java:1`).
- **Test:** no test yet.

## 7. Endemic

### D-END-1 Endemic

- **Definition:** a name counts toward endemism only if its status is valid. A country: "Valid species and
  subspecies recorded for this country and no other country in AntWeb." An adm1: no other adm1. A bioregion: no
  other bioregion. A region or subregion: "native species found only in that region". Valid countries only. Only
  native rows count: introduced species never count toward endemism ("NO"), and an introduced record elsewhere does
  not make a species non-endemic at home. Morphospecies, indetermined, unidentifiable and unrecognized names and
  fossils never count. "Endemism is calculated from AntWeb records only." The source of the list row does not matter:
  "NO use Antcat names too", so a name AntCat places only in one country, with no specimen in AntWeb, is endemic
  there. Red-flagged specimens never count.
- **Settled:** 2026-10-20 (place page text), 2026-10-21 (Q3, Q4), 2026-10-22 (no morphospecies), 2026-10-28 (valid
  names only), 2026-11-12 (AntCat names count); list design rules "Endemic"; numbers.md
  "Counting rules" and section 5.1. See [decisions.md](decisions.md), S-4.
- **Shown:** country, adm1 and bioregion pages, lists of places, `endemic.do`, the lists' Endemic mark.
- **Shared rule:** `PlaceTotals.endemicEligible` (`src/org/calacademy/antweb/home/PlaceTotals.java:101`) with
  `PlaceTotals.ENDEMIC_STATUSES` (`src/org/calacademy/antweb/home/PlaceTotals.java:92`) and
  `PlaceTotals.nativeRow` (`src/org/calacademy/antweb/home/PlaceTotals.java:112`), used by every endemism query.
- **Test:** `junit:CountRules20261028Test#testEndemicCountsValidNamesOnly`;
  `e2e:test_numbers_endemic.py::test_endemic_names_follow_the_endemism_rule`.

## 8. Introduced

### D-INT-1 Introduced

- **Definition:** "Species introduced by humans that are not native to this place's bioregion, based on AntWeb's
  introduced-species list." A name is introduced in a bioregion the introduced map does not mark native. "No
  bioregion = not introduced, everywhere." Introduced species count in Species, Valid species and Specimens of the
  place where they are introduced. The Introduced number counts flagged names with a counted status, never a
  synonym. A subregion or region takes the flags of its countries. Species intercepted at ports of entry are not
  introduced (D-PL-6).
- **Settled:** 2026-10-20 (place page text), 2026-10-21 (Q4), 2026-10-27 (B70), 2026-10-28 (D6, regions),
  2026-11-02 (no bioregion; marked in the Introduced Map Manager, not by ticking the genus as native), 2026-11-05
  (a row added from specimens carries the mark only when the name is on the place's introduced list; a
  morphospecies never); numbers.md sections 3 and 5; list design rules.
- **Shown:** place pages, `introduced.do`, the lists' Introduced mark, specimen pages.
- **Shared rule:** `TaxonPropMgr.isIntroducedIn` (`src/org/calacademy/antweb/util/TaxonPropMgr.java:63`); the
  number: `PlaceTotals.flaggedCondition` (`src/org/calacademy/antweb/home/PlaceTotals.java:813`).
- **Test:** `junit:AuditTlFixesTest#testNoBioregionIsNotIntroduced`;
  `e2e:test_numbers_endemic.py::test_a_place_without_a_bioregion_has_no_introduced_species`.

## 9. Places

### D-PL-1 Country (adm0)

- **Definition:** AntWeb takes the current country names; "the most current name is the valid name". An old name is
  kept as a not-valid place whose valid name is the current one, never deleted, so anyone's use of it is translated.
- **Settled:** 2026-11-10 (current names), 2026-11-19 (never deleted); runbook.md "Renaming a country";
  flows/places.md "Old names in links".
- **Shown:** `countries.do`, `bioregionCountryList.do`, upload reports, every place filter.
- **Shared rule:** `GeolocaleMgr.currentCountryName` (`src/org/calacademy/antweb/util/GeolocaleMgr.java:1355`).
- **Test:** `e2e:test_geography_names_page.py`.

### D-PL-2 Adm1

- **Definition:** "adm0 adm1 adm2 are place hierarchies: if UK = adm0 then I think Wales has to be adm1." Whatever
  AntWeb treats as the country, the first level below it is its adm1 and the next its adm2. GADM level 1 decides
  which level is the adm1; ISO 3166-2 decides how the names are written ("we just follow their usage"), in English
  for countries written in another script. Where a record's stored adm1 disagrees with where its coordinates fall,
  the coordinates decide. Pages say "adm1", not "State".
- **Settled:** 2026-11-10 and 2026-11-16 (coordinates decide), 2026-11-20 (ISO 3166-2 names), 2026-11-21 ("adm1"),
  2026-12-05 (hierarchy), 2026-12-06 (GADM level 1); flows/places.md "Adm1 and adm2: a place hierarchy". See
  [decisions.md](decisions.md), S-6.
- **Shown:** country pages' lists of adm1s, `adm1.do`, `bioregionCountryList.do`, upload reports, search.
- **Shared rule:** `GeolocaleMgr` (`src/org/calacademy/antweb/util/GeolocaleMgr.java:1015`, the adm2 marker) and
  `Country.adm1NamesNote` (`src/org/calacademy/antweb/geolocale/Country.java:136`).
- **Test:** `junit:Adm1SpellingTest`; `unit:test_uk_adm1_hierarchy_sql.py`.

### D-PL-3 Island

- **Definition:** "An oceanic island or archipelago with its own ant fauna is its own country in AntWeb. Its
  specimens never count toward the political parent. Test: would you put it in the same key as the parent?"
  Continental-shelf islands stay adm1s.
- **Settled:** 2026-11-11; flows/places.md "Islands that are their own country". See [decisions.md](decisions.md), S-7.
- **Shown:** `island.do`, country pages, lists, the API's `country=`, the data extract.
- **Shared rule:** `RecordPlace` (`src/org/calacademy/antweb/upload/RecordPlace.java:48`).
- **Test:** `junit:IslandCountryTest`; `e2e:test_island_countries.py`.

### D-PL-4 Bioregion

- **Definition:** AntWeb's current bioregion definitions are the standard, applied exactly as they are: the list on
  `bioregionCountryList.do` and the maps on AntWeb. Every specimen gets its bioregion from its place: the country's
  bioregion, except China, Mexico and Indonesia, where each adm1 has its own (Sichuan is Indomalaya since
  2026-11-02; Taiwan is a country). Bolton's regions are never used directly. The Bioregion Map Manager says where
  each genus is native. A bioregion's specimens are those with that `specimen.bioregion`.
  If the definitions cannot be followed as they are, the work stops and the definitions are worked on; cases are not
  asked one by one.
  A bioregion's page lists every valid country and territory of the bioregion under "Countries and territories",
  whether or not the place is live, and every one of them is a link (the page of a place that is not live opens
  and gives its data).
- **Settled:** 2026-11-02 (the scheme), 2026-11-10 (applied as it is); list design rules "AntWeb's bioregion
  scheme"; flows/places.md. 2026-12-31 (the list of places on a bioregion's page); 2027-01-01 (every place a link). Decisions: D-761, D-765.
- **Shown:** `bioregion.do`, `bioregionCountryList.do`, search, the header search box.
- **Shared rule:** no shared rule yet: copies at `BioregionDb` (`src/org/calacademy/antweb/home/BioregionDb.java:1`)
  and the Bioregion Map Manager's data.
- **Test:** `e2e:test_geography_names_page.py`, `e2e:test_collections_and_territories.py`,
  `junit:BioregionPlacesTest`, `junit:BioregionPlacesDbTest`.

### D-PL-5 Region and subregion

- **Definition:** a region or subregion counts the specimens collected in its countries (an island that is its own
  country by its own name: Hawaii is in Polynesia and Oceania). Endemic and Introduced come from its countries
  (D-END-1, D-INT-1).
- **Settled:** 2026-10-21 (Q3), 2026-10-28 (D6), 2026-11-11 (islands); numbers.md; flows/nightly.md.
- **Shown:** `region.do`, `subregion.do`, their lists.
- **Shared rule:** `GeolocaleDb.HIGHER_INTRODUCED_SQL` (`src/org/calacademy/antweb/home/GeolocaleDb.java:1151`) and
  the endemism queries beside it.
- **Test:** `e2e:test_region_counts.py`.

### D-PL-6 Project

- **Definition:** a project is a species list a curator keeps. Port of Entry is "a species list of species recorded
  at ports of entry", without specimen and image numbers; its species are not established introductions and are not
  counted in any place total or the introduced-species list.
- **Settled:** 2026-10-22 (Q11); numbers.md section 5.2.
- **Shown:** `project.do`, `projects.do`.
- **Shared rule:** `Project.isSpeciesListOnly` (`src/org/calacademy/antweb/Project.java:52`).
- **Test:** `inv:place.totals.specimens` (the check skips it with a note).

### D-PL-7 Museum

- **Definition:** a museum's specimens are those with its `specimen.museum`; its Specimens are its ant specimens that
  are not red-flagged, whatever their name, as for every kind of place (D-SPM-2, 2026-12-24; from 2026-10-28 until
  then the sum of its list rows). The collaborating institutions are the museums listed (D-NUM-8).
- **Settled:** 2026-12-24 (D-SPM-2), 2026-10-27 (B73); numbers.md.
- **Shown:** `museum.do`, `museums.do`.
- **Shared rule:** `PlaceSpecimens.counted` (`src/org/calacademy/antweb/home/PlaceSpecimens.java:75`).
- **Test:** `inv:place.totals.specimens`.

## 10. Types and type status

### D-TYP-1 Type search

- **Definition:** "Every protonym has a type; not every protonym is a current valid name." A type search lets the
  user give the protonym, valid or not, together with the type status, and never applies a name-status filter. An
  ordinary name search stays on the current valid name or the morphospecies code.
- **Settled:** 2026-12-21; flows/search.md.
- **Shown:** the search page ("Type of"), the Searched line ("Type of 2 names: A, B").
- **Shared rule:** `TypeOf` (`src/org/calacademy/antweb/search/TypeOf.java:179`).
- **Test:** `junit:TypeOfSearchTest`.

### D-TYP-2 Type specimen record (the type mark, the Types number)

- **Definition:** the specimen and the name are separate. **The specimen record** carries the type mark and counts
  as a type when its type status value is in group A (name-bearing types: holotype, lectotype, neotype, syntype) or
  group B (other type material: paratype, paralectotype) and it is not red-flagged (D-NUM-6), whatever its current
  identification: valid name, synonym, morphospecies or identified only to genus. **Group C** (historical or
  uncertain designations: cotype, "type" alone, allotype, topotype, homotype, hypotype, plesiotype, neoparatype,
  lectoparatype, allolectotype, "possibly...", "unknown type of...", "one of type series", any value with a question
  mark, and mixed values that name two different kinds, such as "Holotype, Paratype", until reviewed one by one) is
  kept, searchable and shown as written, and not counted; topotype and homotype are never counted as types.
  "original type series (role unresolved): <name>" (since 2026-12-27, D-717) is group B: type material of a name
  with a designated lectotype, where nobody knows which specimen is the lectotype; not name-bearing. "type status
  requires review: <name>" (D-717) is group C: under review, and its labels have no type word. For CAS both, and every
  text that says the status requires review, stand before the type status that TaxonWorks gives as well.
  A type label whose status is unresolved is group C too, in the form 'historical type label (requires review):
  “label words” of <name>' (the name may be missing). **Group D** (historical type label, not type material; since
  2026-12-26, D-704) is a specimen with a type label that is confirmed not to be type material: 'historical type label
  (not type material): “label words” of <name>', and the wording before it, 'type of <name> (historical type label; not
  type material)' (D-664). It is not counted, not under "requires review", not found by a type search, and has a Type
  category of its own in search. Both forms are shown in two rows, Type status and Historical type label (D-705); for
  CAS they come from TaxonWorks' verbatimTypeStatus when typeStatus is empty.
  "Type/Syntype" is A for now, on the review list. A repeat of one kind ("Paratype, Paratype") is not mixed;
  "paratype, DNA voucher" stays in B; clear misspellings (lecotype, holotpye, holoype) go to their word. **Not a
  type status at all** (worker, male, queen, collector names, "CHK for...", vouchers, "not labelled as type", "same
  nest series") is no designation; such records go on a data cleaning list per owner group. **The category** (A, B,
  C or D; shown as "name-bearing type", "other type material", "historical or uncertain designation", "historical type
  label — not type material") is worked out
  from the original text by one shared rule everywhere on AntWeb and is never stored; the original text is always
  shown as written, misspellings included. The current name of the specimen is no part of the rule, and neither is
  whether AntCat has the name in the text: a type whose name does not match an AntCat name keeps its status and its
  group, counts, and is reported apart as "not yet linked to an AntCat name". **The name**: a species name carries
  the type mark when a counted type specimen record is filed under it; a morphospecies name, a name identified only
  to genus or an "(indet)" never does. Until the "Type of" relationship exists (decisions D-619, D-631), the type of
  a junior synonym marks the name the specimen is filed under, not the synonym. Records with a type designation
  under a morphospecies or "(indet)" name go on a review list of their own, never the red flag. **Lines on the species
  page**: a name with group C records shows "Type status requires review: N type specimen records", linked to those
  records (D-641); a name whose type specimen records are all red-flagged shows "Type records flagged for review",
  linked to them, not counted and without the mark (D-657). The counting rule was approved on 2026-12-24 after
  Brian Fisher had seen the vocabulary and the totals (D-639); the merge is set for 25 December 2026 (D-651); until
  then master still counts every type status that is not empty.
- **Settled:** 2026-12-24 04:43, 05:05 and 05:12, Brian Fisher (decisions D-615, D-616, D-620 to D-627, D-630; they
  replace D-603; approved by D-639, with D-640, D-641, D-651, D-657): "Only the specimen receives the type mark."; "Groups A, B and C are approved."; "One shared rule
  works the category out from the original text everywhere on AntWeb."
- **Shown:** the type mark of specimen pages and lists, the search's Types column and type counts (A and B); the
  search's "Type specimens only" filter and the type search find A, B and C; the type mark of a species in a list.
- **Shared rule:** no shared rule yet on master: copies at `Specimen.getIsType`, `TaxonDb.crawlForType` and the
  search's type status conditions. The one rule is TypeStatus.java (the groups and their labels, the specimen's
  mark, the name's mark, each in a Java and an SQL form), on branch fix/types-one-rule, held; this entry gets its
  file and line when that pull request is merged.
- **Test:** TypeStatusTest (the groups on example values from production, mixed values, the specimen's mark in each
  situation, a red-flagged type) and TypeNameMarkTest (the name's mark in each situation), on the same branch;
  no test yet on master.

### D-TYP-3 "Type specimen records": the word for a number of types

- **Definition:** AntWeb counts specimen records, not individuals. Where a number of types could be read as
  individuals, the wording is "type specimen records". One ant can be several records (a pin, its head, its
  genitalia), and one pin can hold several individuals; part records never count as individuals. Four separate
  measures are kept apart, for the roadmap of 2027: type specimen records; individual type specimens; names
  with name-bearing type material; names whose name-bearing type is adequately imaged (decisions D-631, D-650).
- **Settled:** 2026-12-24 05:05, Brian Fisher (decisions D-626, D-640): "AntWeb counts specimen records. Say \"type specimen
  records\" where a number could be read as individuals."
- **Shown:** the tooltip of the Types column of a search's species list (branch fix/types-one-rule, held). Still to
  word: "Type specimens:" on taxon pages, "List of type specimens from the museum", the "Has type specimens" icon
  title. "N with type specimens" in the count lines counts
  taxa (the word since 2026-12-28, D-732; until then "species"), not specimens, and stays.
- **Shared rule:** no shared rule yet: a wording, applied page by page.
- **Test:** no test yet.

## 11. Lists and their columns

### D-LST-1 The four views of a list

> Changed by D-SYS-1 (D-751), not yet built: on an inventory the fourth view will be labelled "All names"; "All specimen names" stays the label of searches. Until built, this definition describes the pages.

- **Definition:** every list has the same four views, on every kind of place and every rank: **Valid** (the names
  AntCat calls valid, extant), **Curated** (the default, except on museums: Valid plus the curated morphospecies), **All specimen
  names** (Curated plus every other name of a specimen collected there), **Fossil** (valid fossil names; shown only
  when the list has fossil names). Shown as buttons, not a menu. The header count always follows the chosen view
  ("89 Valid genera", "95 Genera (valid and curated)"; a species list in All specimen names: D-LST-13). The same
  default, Curated, on places, bioregions
  and projects. A museum's lists open with All specimen names (D-725, 2026-12-27; until then "the same default,
  Curated, on places, bioregions, museums and projects": a museum's list is not curated, it says what the museum holds). A genus known in the place only from an "(indet)", unidentifiable or unrecognized name appears only
  under All specimen names, on every kind of list (D-NUM-5, the exception as widened 2026-12-23; the genus list's
  header there: D-LST-14); a genus known only from fossils only in
  Fossil. A link to a name that is not on the list opens it in All specimen names.
  The view is in the address, never in the session. "Read this document before any change to lists, list views or
  place numbers ... never choose a view or a counting rule from the code alone."
- **Settled:** 2026-11-02, 2026-11-04 (read first; links), 2026-11-05 (fossil-only genera); list design rules "The
  four views"; numbers.md "Views of lists". See [decisions.md](decisions.md), S-8.
- **Shown:** `taxonomicPage.do`, `browse.do`, `images.do`, on countries, adm1s, regions, subregions, bioregions,
  museums, projects and All AntWeb.
- **Shared rule:** `StatusSet.LIST_CHOICES` (`src/org/calacademy/antweb/StatusSet.java:71`) and
  `StatusSet.listChoice` (`src/org/calacademy/antweb/StatusSet.java:433`).
- **Test:** `junit:StatusChoiceTest`; `e2e:test_status_choice.py`; `e2e:test_list_sources.py`.

### D-LST-2 The Images column of a list

- **Definition:** a genus row shows, in the column "Taxa imaged" (until 2026-12-28 "Sp. imaged", "N species imaged"; D-732), "of the species of the genus in the view, how many have at
  least one image of the ant (labels never count)"; the link opens the genus's images page. A species row shows the
  images of the ant (D-IMG-2) of the name in all of AntWeb (D-IMG-7), "N Images" or "No Images", never a dash:
  "we will go crazy if we are not consistent". See [decisions.md](decisions.md), S-14.
- **Settled:** 2026-10-27, 2026-10-28, 2026-11-02 (18:40, "N species imaged"), 2026-11-05 (rows added from
  specimens); list design rules "Images column"; numbers.md rows 41, 44.
- **Shown:** every list with an Images column; the images view's header ("17 of 28 taxa have images (61%), valid and curated"; Valid: "40 of 98 valid species and
  subspecies have images (41%)"; until 2026-12-28 "N Valid species imaged (out of M valid species)", D-732).
- **Shared rule:** `StatisticsDb.ANT_IMAGES_OF_SPECIMEN` (`src/org/calacademy/antweb/home/StatisticsDb.java:371`);
  the header: `StatusSet.imagedHeading` (`src/org/calacademy/antweb/StatusSet.java:621`).
- **Test:** `inv:list.images`; `e2e:test_numbers_images.py::test_images_page_child_counts_equal_the_list_rows`.

### D-LST-3 Genus rows and the source of a row

- **Definition:** one line per row; columns Taxon name, Author date, Taxa (count, or a dash; headed "Species" until 2026-12-28, D-732), Not curated
  (D-LST-9), Images, Map, Source. A placeholder row for a subfamily shows "N Specimens" in its Taxa column (since 2026-12-27 only on the
  list of its own that the header links, "Specimens identified only to subfamily or family": D-LST-14). "A genus stays on a place's list only with a
  species row of that genus or a specimen of it there." In the views Valid and Curated a genus row is shown when the
  genus has species in the view, or is a valid genus with a valid name or a morphospecies on the list or collected
  there, or has a list entry of its own that is not from specimens (a curator or the literature records the genus).
  "(indet)", unidentifiable and unrecognized names are no evidence of a genus (D-NUM-5, 2026-12-23, 15:45), also
  when the genus row was made for a curator's or AntCat's entry of such a name (a row with a source "proxy..."). A
  genus known only from morphospecies that are not curated is shown, with a dash for its species and its Not curated
  number (Acropyga in Mozambique; reported 2026-12-23, "Don't change it"). The source of a row is shown as specimen, curated,
  literature (Bolton's catalogue only) or AntCat ("From the AntCat import"). "Specimens always trump every other
  source": a name with a specimen in the place shows Specimen.
- **Settled:** 2026-11-02, 2026-11-04 (placeholder rows), 2026-12-23 (15:10 and 15:45: unidentifiable and
  unrecognized names); list design rules "Where a name on a list comes from" and "Rows"; numbers.md "Views of lists".
- **Shown:** genus lists of every place.
- **Shared rule:** `ListView.keepGenus` (`src/org/calacademy/antweb/ListView.java:715`) and `ListView.sourceKind`
  (`src/org/calacademy/antweb/ListView.java:752`).
- **Test:** `junit:ListViewTest`; `e2e:test_list_sources.py`.

### D-LST-4 The tools of a result, and Compare images

> Label, changed by D-SYS-1 (D-751), not yet built: on an inventory (the list of a place, museum, bioregion, project or taxon) the view named "All specimen names" here will be labelled "All names"; in a search the label stays "All specimen names". Until built, this definition describes the pages.

> Changed by D-SYS-1 (D-747, D-748). Built: View images, Compare images and Field guide opened from an inventory stay in it, and the inventory is a part of the address of its own (`inventory=`). Not yet built: the same for Map and Download, and the Names setting on every view of a search. For those this definition describes the pages as they are.

- **Definition:** every kind of entry (specimen, name, code, place) gets the same set of tools (list, View images,
  map, download). Compare images takes up to 10 species, 10 included; above 10 it offers the chooser (decision
  D-609, 2026-12-24, which replaces "only when the results have fewer than 10 species" of 2026-12-18). View images
  and Compare images are different tools. A tool with a different function is not removed until its replacement is
  live.
- **Names shown:** View images, Compare images and the field guide of a search have the switch Names (Valid, Curated, All specimen names; D-LST-1)
  with the number of taxa (on the first two: with images) on each button; on the first two the switch is labelled
  "Names (taxa with images)" so that its numbers are not read as all taxa of the search (decision D-738, 2026-12-29); they open with the choice of the page they were opened
  from, and with All specimen names from a search (decision D-715, 2026-12-27).
- **Settled:** 2026-12-18; the limit 2026-12-24 (Brian Fisher, decision D-609); flows/search.md.
- **Shown:** the tool bar of every result view; the tool row of taxon and place pages.
- **Shared rule:** `web/search/compareImagesLink.jsp` (`web/search/compareImagesLink.jsp:1`) for the tool bar;
  `CompareImages.MAX_SPECIES` (`src/org/calacademy/antweb/search/CompareImages.java:29`); the switch Names:
  `CompareImages.namesSql` and `namesCounts`, `AdvancedSearch.curatedNames`, `web/search/namesSwitch.jsp`.
- **Test:** `junit:CompareImagesTest`; `junit:ImagedSpeciesAgreeDbTest#testTheNamesSwitch`; `e2e:test_compare_images.py`;
  `e2e:test_names_switch.py`.

### D-LST-5 Maps of a search

- **Definition:** a map with one dot per map point, not per species, stays one colour (red). A map of a few names is coloured
  by species with a legend ("why are all the dots red and not colored by species with a legend"). The bold line over
  the map leads with its number of taxa ("26 taxa", since 2026-12-28, D-732; until then "names" or "species": "the
  number of names should also be listed in bold"), then the numbers of
  D-NUM-11 and D-NUM-12. Localities at one map point share a dot, whose popup names them.
- **Settled:** 2026-12-16 (one colour for localities), 2026-12-22 (colours by species, names line),
  2026-12-27 (one dot per map point, D-719); flows/search.md.
- **Shown:** the Map view of a search; large taxon maps.
- **Shared rule:** `MapMode` (`src/org/calacademy/antweb/search/MapMode.java:29`) and `ResultCounts.map`
  (`src/org/calacademy/antweb/search/ResultCounts.java:1`).
- **Test:** `unit:test_map_mode.py`; `junit:ResultViewsTest`.

### D-LST-6 Search values

- **Definition:** a value of several words is one phrase; "equals" is an exact match; a taxon name "equals" matches
  the whole name or its last part, not a suffix. A search over 50,000 specimens takes the first 50,000 by specimen
  code, every time.
- **Settled:** 2026-10-27; numbers.md section 5.3; flows/search.md.
- **Shown:** Advanced Search and every result view.
- **Shared rule:** `AdvancedSearch` (`src/org/calacademy/antweb/search/AdvancedSearch.java:1`).
- **Test:** `junit:SearchRulesTest#testSeveralWordsAreOnePhrase`.

### D-LST-7 The header search box

- **Definition:** bioregion names (for example Malagasy) work in the box like region names. Museums and projects
  stay out of the box; they are reached through the menus.
- **Settled:** 2026-12-21; flows/search.md.
- **Shown:** the search box of every page and its suggestions.
- **Shared rule:** `GeolocaleMgr.getPlaceNames` (`src/org/calacademy/antweb/util/GeolocaleMgr.java:235`) and
  `SmartSuggest` (`src/org/calacademy/antweb/search/SmartSuggest.java:24`).
- **Test:** `junit:SmartSuggestTest`.

### D-LST-8 "Species" in the count lines of a search

- **Definition:** the result views of a search follow the general rule of taxonomic counts (D-NUM-5): the species
  counted are the distinct names of the search's specimens that are identified to species: species, subspecies and
  morphospecies, said as "26 taxa (9 species, 1 subspecies, 16 morphospecies)" since 2026-12-28 (D-732, D-TAX-1; before: "4 species (2 named, 2 morphospecies)" and "3 species with images"). "(indet)" names, names identified only to subfamily or family and names AntCat calls unidentifiable
  or unrecognized are never among them. Count line, for example: "4 taxa (2 species, 2 morphospecies) · 220
  specimens · 14 imaged specimens" and "3 taxa with images · 50 specimens identified only to genus (4 imaged):
  show them". "Say "identified to genus or higher" when the ranks are mixed. Leave the part out when there are
  none." Species list: "below the species, visually separate, a section "Unidentified material" with each "(indet)"
  name, its specimens and its imaged specimens, all clickable. It is never in the species count. The same for
  specimens identified only to subfamily or family." "A result with only unidentified specimens says, for example,
  "0 species · 37 specimens · 12 imaged specimens. All 37 are identified only to genus." (since 2026-12-28 these lines say "0 taxa", D-732; Brian's words of 23 December are quoted) The specimens and images
  are shown, never "no results" or an empty gallery." Unidentifiable and unrecognized names are shown "on their own
  line so the numbers add up". "N taxa with images" of a search counts the same taxa (those with an imaged
  specimen, D-IMG-4), on the Species list, View images and the Compare images chooser alike.
  REPLACED (2026-12-23, see [decisions.md](decisions.md), S-16): the wording of 2026-12-22 that counted "(indet)" names among the
  species of a search, "27 species (10 named, 16 morphospecies, 1 not identified)", after the "Species /
  subspecies" of 2026-10-20 ("including valid names, morphospecies, and unidentified taxa"). Do not bring it back.
- **Settled:** 2026-12-23 (12:38, Brian Fisher, class 2); it replaces the wording of 2026-12-22 and the count line
  of 2026-10-20. Later list (not built): a search filter "Identification level" (named species, morphospecies, only
  to genus, only to subfamily, only to family).
- **Shown:** every result view of a search.
- **Shared rule:** `AdvancedSearchResults.countsAsSpecies` (`src/org/calacademy/antweb/search/AdvancedSearchResults.java:1`); the lines:
  `ResultCounts` (`src/org/calacademy/antweb/search/ResultCounts.java:1`). From the batch after pull request 521
  both read the class IdentificationLevel (D-NUM-5) and the tally of the search's specimens (SearchTally).
- **Test:** `junit:ResultCountsTest`; `e2e:test_numbers_search.py::test_search_by_species_leaves_out_names_not_identified_to_genus`;
  from the batch after pull request 521: IndetCountsTest, IndetSearchDbTest and the browser tests named test_indet.

### D-LST-9 Not curated

> Label, changed by D-SYS-1 (D-751), not yet built: on an inventory (the list of a place, museum, bioregion, project or taxon) the view named "All specimen names" here will be labelled "All names"; in a search the label stays "All specimen names". Until built, this definition describes the pages.

- **Definition:** the Not curated number of a genus row is "the specimens of the genus collected in the place (not
  red-flagged) whose name is not curated: not a valid species and not a curated morphospecies": uncurated
  morphospecies, "(indet)" specimens and names AntCat does not know. The same number in Valid and Curated; hidden
  in All specimen names. Hover "N specimens not curated". The click opens the view Not curated, whose header gives
  the breakdown. "Genus rows and Not curated: unidentifiable and unrecognized names get their own line, apart from
  "identified to genus only"": the header says, for example, "3,392 specimens not curated: 298 morphospecies (2,820
  specimens), 560 identified only to genus, 12 under unidentifiable or unrecognized names", and its parts add up to
  the number. Under a species list in Valid or Curated the names left out are said in two lines: "N specimens
  identified only to genus are not listed here: ..." and "N specimens under unidentifiable or unrecognized names are
  not listed here: ...".
- **Settled:** 2026-11-02 (19:44); list design rules "Not curated column". It replaced "Other specimens" of the
  same afternoon. The own line of unidentifiable and unrecognized names: 2026-12-23 (15:10).
- **Shown:** genus lists of countries, adm1s, museums and bioregions; the view Not curated of a genus page.
- **Shared rule:** `PlaceGenusCurationDb` (`src/org/calacademy/antweb/home/PlaceGenusCurationDb.java:288`), counted in the daily update.
  The stored parts are unchanged; from the place pages change of 2026-12-23 the page groups and words them in the
  class PlaceNameGroups of the home package (the header) and GenusOnly (the two lines).
- **Test:** `junit:PlaceGenusCurationDbTest`; `e2e:test_list_sources.py`; from the place pages change of 2026-12-23:
  PlaceNameGroupsTest and PlaceUnresolvedNamesDbTest.

### D-LST-10 Transparency: removed names stay visible

> Label, changed by D-SYS-1 (D-751), not yet built: on an inventory (the list of a place, museum, bioregion, project or taxon) the view named "All specimen names" here will be labelled "All names"; in a search the label stays "All specimen names". Until built, this definition describes the pages.

- **Definition:** "We need transparency: transparency in source, and if something is deleted, we still need
  transparency." A name with specimens collected in the place that a curator removed from the list is shown in All
  specimen names, marked "removed from the list (date)", with who removed it and why; Valid and Curated leave it
  out. A removal is a dispute and can be undone. No job deletes a list entry without a record a curator can see.
  Indets are not removed one by one. A wrong label is fixed at the specimen.
- **Settled:** 2026-11-03; list design rules "Principle: transparency" and "Removed names stay visible".
- **Shown:** All specimen names of every list; the Species List Tool; the list removal record.
- **Shared rule:** `ListRemovalLog` (`src/org/calacademy/antweb/home/ListRemovalLog.java:35`).
- **Test:** `junit:PlaceTaxonNotesDbTest`.

### D-LST-11 Literature rows

- **Definition:** the literature source of a list is the "Distribution:" line of each species in Bolton's catalogue,
  not AntWiki and not AntCat; every literature row carries its source; "trust Bolton over AntWiki". The goal is
  that no AntWiki rows remain.
- **Settled:** 2026-11-02, 2026-11-03; list design rules "Literature".
- **Shown:** the Source icon "literature" of list rows.
- **Shared rule:** `ListView.sourceKind` (`src/org/calacademy/antweb/ListView.java:752`).
- **Test:** `e2e:test_list_sources.py`.

### D-LST-12 Search form suggestion count

- **Definition:** "The number beside a suggestion must equal the number of results the search returns when it's
  clicked." "If the search returns non-ants or red-flagged specimens, the count includes them; if it leaves them
  out, the count does too. Don't change what the search returns."
- **Settled:** 2026-12-23; Brian Fisher's message of that day.
- **Shown:** the suggestions of Collector, Method, Habitat and Owned by on the search page and the classic form.
- **Shared rule:** no shared rule yet: `FieldValues` (`src/org/calacademy/antweb/search/FieldValues.java:74`) counts every specimen with
  the value, while the search it starts adds the conditions of `AdvancedSearch.buildWhere`
  (`src/org/calacademy/antweb/search/AdvancedSearch.java:198`). To be one condition shared with the search.
- **Test:** no test yet (to add: a test that compares the two numbers).

### D-LST-13 The header of All specimen names

> Label, changed by D-SYS-1 (D-751), not yet built: on an inventory (the list of a place, museum, bioregion, project or taxon) the view named "All specimen names" here will be labelled "All names"; in a search the label stays "All specimen names". Until built, this definition describes the pages.

- **Definition:** "120 taxa (110 species, 2 subspecies, 8 morphospecies) · 2 unidentifiable or unrecognized names" (D-732; until 2026-12-28 "120 species, subspecies and morphospecies", D-729) and, linked under the header, "57 specimen
  records identified only to genus" (Brian Fisher, 27 Dec 2026, D-728: "Move specimens identified only to genus to a
  separate link below the header. Include the number of specimen records in that link"; "Names are not identified to
  subfamily or family. Specimens are."). The rows "(indet)" are on the list the link opens, not on the species list; the
  header's parts add up to the rows shown. Species are valid names and morphospecies (D-NUM-5), curated or not. A part is
  left out when there is none; species are always said. On a genus's page (`browse.do`) the "(indet)" row stays and the
  header says "specimens identified only to genus" without a number. Non-ants are on no place list (D-NUM-5). Until
  2026-12-27: "120 species · 14 names identified only to genus · 2 unidentifiable or unrecognized names". The counting
  rule is the same.
- **Settled:** 2026-12-27 (16:14 and 16:19, D-728 and D-729). Before: 2026-12-23 (15:10, Brian Fisher, part B of the audit rows of the general rule: "Class 2, and this is
  my yes"). Until then "N Species (all specimen names)", N every row, "(indet)", unidentifiable and unrecognized
  names counted as species.
- **Shown:** the species list of a place, museum, bioregion, project or All AntWeb in the view All specimen names
  (`taxonomicPage.do`), and the species of a genus there in the same view (`browse.do`). In the view Not curated of
  a genus the rows are said the same way under its header ("Listed: 1 species · 1 name identified only to genus").
- **Shared rule:** from the place pages change of 2026-12-23: the class PlaceNameGroups of the home package (what a
  row is, and the header's words), written against the place rules `PlaceTotals.countsAsSpecies`
  (`src/org/calacademy/antweb/home/PlaceTotals.java:132`) and `PlaceTotals.isIdentifiedToGenus`
  (`src/org/calacademy/antweb/home/PlaceTotals.java:313`). To ask the search's class IdentificationLevel (D-NUM-5)
  once both are on master, so that places and searches read one rule.
- **Test:** `e2e:test_status_choice.py` (every header and the rows its page lists); from the place pages change of
  2026-12-23: PlaceNameGroupsTest (the words), PlaceUnresolvedNamesDbTest
  (the parts add up to the rows of a place's list; a cricket is on no list) and the browser tests named
  test_all_specimen_names_header.

### D-LST-14 The genus header of All specimen names

> Label, changed by D-SYS-1 (D-751), not yet built: on an inventory (the list of a place, museum, bioregion, project or taxon) the view named "All specimen names" here will be labelled "All names"; in a search the label stays "All specimen names". Until built, this definition describes the pages.

Decisions: D-590, D-725 ([decisions.md](decisions.md)).

- **Definition:** Of every place, museum and project (`PlaceNameGroups.heldTally`): "308 genera · 5 without species-level
  identifications"; the placeholder rows are not on the list: "Specimens identified only to subfamily or family" is a link
  of its own under the header ("Names are not identified to subfamily or family. Specimens are.", D-727). A genus without a species-level identification is one of the genera, not
  added to them. On a museum's page the first number is the page's Genera (D-725); on a country, adm1, region, bioregion
  or project it can be more than the page's Genera, which is the number of the Curated list (D-NUM-5).
  REPLACED (2026-12-27), the words of 2026-12-23: "the genus list's All specimen names header counts genera only, then says what else is listed. A
  placeholder such as "(myrmicinae)" never counts as a genus." The genera it counts are the rows of the place's
  Curated genus list, so its first number is the place's Genera ("The Genera number always equals the list it
  opens", D-NUM-5). Then, each part left out when there is none: the genera known only from names not identified to
  species or not recognized (valid genera known in the place only from "(indet)", unidentifiable or unrecognized
  names: the exception of D-NUM-5), the names identified only to subfamily or family (the placeholder rows), the
  unidentifiable or unrecognized genus names, the morphogenera not curated, and any other row as "other names", for
  example "89 genera · 2 genera known only from names not identified to species or not recognized · 3 names
  identified only to subfamily or family". The parts add up to the rows shown." (end of the replaced words)
  The same header on the genera of a subfamily in a place. The headers of Valid, Curated and Fossil are unchanged (D-LST-1).
- **Settled:** 2026-12-27 (15:35 and 16:00, D-725 and D-727). Before: 2026-12-23 (15:45, Brian Fisher: "Same pull request ... Class 2, and this is my yes"). Until then "N
  Genera (all specimen names)", N every row, placeholders and such genera counted. The words of the parts after
  "genera" were chosen to match D-LST-13 and reported to him the same day.
- **Shown:** the genus list of a place, museum, bioregion, project or All AntWeb in the view All specimen names
  (`taxonomicPage.do`), and the genera of a subfamily there in the same view (`browse.do`).
- **Shared rule:** the class PlaceNameGroups of the home package (HeldTally, heldTally: what a genus or subfamily row
  is and the header's words; withoutPlaceholders), which asks `ListView.countsWhatIsHeld` where it holds,
  PlaceTotals.isCountedGenus, and the place rule `PlaceTotals.isIdentifiedToGenus` (`src/org/calacademy/antweb/home/PlaceTotals.java:313`).
- **Test:** PlaceNameGroupsTest (the words and what a row is), PlaceViewTotalDbTest (a museum's stored Genera are the
  header's), PlaceUnresolvedNamesDbTest (the rows of a country, a museum, a bioregion and a project; a placeholder is
  never a genus), `e2e:test_status_choice.py::test_a_museum_shows_what_it_holds` and the browser test
  test_genus_list_headers_all_specimen_names_counts_genera_only_and_its_parts_add_up.

## 12. Also settled

### D-OTH-1 Distribution outliers

- **Definition:** country has no place in the rule: if a species is not known to be introduced, a record far from
  every other record of the species is highlighted. The work starts with the extreme records and the distance limit
  is lowered over time. One answer per species at a locality covers all its specimens there, whatever the upload
  group; the button that answers "Correct record" for a species in a whole country gives each open place there its
  own answer (2 Jan 2027). A species on the Introduced ants list (project introducedants) is left out of the check
  everywhere, with its subspecies (1 Jan 2027). On production the list starts at 5,000 km (the shown limit is a setting an
  administrator changes on the outliers page, `OutlierSettingDb`; while nothing is stored, as on a new database, it is
  1,000 km, the smallest distance that is counted at all); when those records are addressed and understood the limit goes to
  4,000 km (1 Jan 2027). A species' only specimen of a bioregion is listed whatever the distance ("those could be
  interesting").
- **Settled:** 2026-12-17; 2027-01-01 (introduced species, 5,000 km, only-in-bioregion kept); data-model.md (outlier tables); project record of those days.
- **Shown:** the outliers pages (curators and admins); on every map, for everyone, a yellow dot with a dark ring where a proposal is open (`MapMarks`, D-718); for a logged-in curator the mark's pop-up has the link "Review" to the outliers form (2 Jan 2027).
- **Shared rule:** `OutlierRules` (`src/org/calacademy/antweb/curate/OutlierRules.java:41`); the species judged: `OutlierDb.SPECIMENS_SQL`.
- **Test:** `junit:OutlierRulesTest`; `junit:OutlierDbTest`.

### D-OTH-2 Orphaned images

- **Definition:** "N images of M specimen codes that are not in AntWeb": both numbers are shown.
- **Settled:** 2026-10-22 (Q9); numbers.md section 5.2.
- **Shown:** `orphanedImages.do`.
- **Shared rule:** `OrphanedImages.COUNTS_SQL` (`src/org/calacademy/antweb/OrphanedImages.java:35`).
- **Test:** `inv:stats.images`.

### D-OTH-3 Words on pages

> Not changed by D-753 (30 Dec 2026): a "map point" is only an actual point on a map, and "specimens without coordinates" stays the wording for records that cannot be mapped for that reason. D-753 adds "georeferenced specimens" for the coverage of a taxon or an inventory, and the sentence of a single specimen, "No geographic coordinates recorded in AntWeb."; a specimen is never said to "have no map point". The sentence of a single specimen is on its map page (`web/dynamicMap-body.jsp`, test `tests/e2e/test_map_marks.py`).

- **Definition:** the site is written "AntWeb". The run at 05:00 is the "daily update", never "nightly". One word
  for one thing in the result views: a "map point" is a pair of coordinates, a "recorded locality" a place as recorded
  (D-NUM-11, D-NUM-12); not "points", "places" or "sites" for either.
- **Settled:** 2026-11-07 (daily update), 2026-12-22 (wording of the result views), 2026-12-27 (map points and recorded localities); "AntWeb": project record,
  December 2026; flows/nightly.md; flows/search.md.
- **Shown:** every public page and email.
- **Shared rule:** no shared rule yet: the texts are in the pages; the result views' count lines are in
  `ResultCounts` (`src/org/calacademy/antweb/search/ResultCounts.java:1`).
- **Test:** `unit:test_result_views_wording.py`.

### D-OTH-4 Non-ants and old genus concepts in uploads

- **Definition:** non-ants are welcome but never filed as ants: a line filed as an ant with a subfamily or genus that
  is not an ant's is not loaded; a genus AntCat does not know, with no subfamily, is loaded and listed for the
  curator ("Genus not in AntCat (not an ant?)"). Where every species AntCat moved out of an old genus in one
  bioregion went to one genus, a rule approved by Brian Fisher, one by one, moves that bioregion's morphospecies and
  indets of the old genus (approved: Mesoponera in the Afrotropical and Malagasy bioregions is Xiphopelta).
- **Settled:** 2026-11-02 and 2026-11-03 (genus concepts), 2026-11-05 (non-ants); list design rules.
- **Shown:** upload reports; the Name update report; `genusConceptRules.do`.
- **Shared rule:** `GenusConceptRule` (`src/org/calacademy/antweb/upload/GenusConceptRule.java:28`); non-ants:
  `SpecimenUploadParse` (`src/org/calacademy/antweb/upload/SpecimenUploadParse.java:1623`).
- **Test:** `junit:GenusConceptRuleTest`.

### D-OTH-5 The upload line of a specimen: who sees which columns

- **Definition:** any curator can open the upload line behind a specimen, for any group. The owning group and
  administrators see every column and the raw text of the line. A curator of another group sees only the columns
  AntWeb uses: a column counts as used when the upload reads it into a specimen field and the public specimen page
  prints that field; of the classification, the ranks its Classification line prints (order, family, subfamily,
  genus, species, subspecies), not kingdom, phylum, class, tribe, subgenus or species group. Columns AntWeb ignores or does not show (for example UnpublishedType, OnLoan, "DNA prepared
  by", dataGeneralizations) and the raw text are left out, with one sentence saying so. DNANotes is shown: the
  public specimen page prints it. Whole upload files, their downloads and the upload lists are own group only,
  administrators all. Upload reports stay public.
- **Settled:** 2026-12-24 04:15, 05:12 and 05:26, Brian Fisher (decisions D-610, D-634, D-635, D-637; D-080, D-156,
  D-554): "a curator of another group sees only the columns AntWeb uses."
- **Shown:** `logMgr.do` (the specimen page's "Upload File Line", the line links of an upload report).
- **Shared rule:** `UploadLineColumns` (`src/org/calacademy/antweb/upload/UploadLineColumns.java:22`) decides the
  columns; `UploadFileAction.mayReadLine` decides who may open a line; `UploadLineColumns.seesWholeLine` (by the
  file) and `seesWholeDetails` (a specimen's stored details, by the specimen's group) decide who sees everything.
- **Test:** `junit:UploadLineColumnsTest`; `tests/e2e/test_upload_line_columns.py`.

## Not settled by the notes

Only what the notes and the later-wins rule do not settle. Read: the place page statistics specification
(2026-10-20), the list design rules (2026-11-02 to 2026-11-13), the working notes' two sections on settled
definitions (2026-12-23), numbers.md and the flows. The session notes of October and November were not read one by
one.

1. **Type specimen (the Types number).** SETTLED 2026-12-24 (Brian Fisher, decisions D-615, D-616 and D-620 to D-627,
   which replace D-603): D-TYP-2 and D-TYP-3. It stays in this list only so its number is not reused.
2. **Which species "N taxa with images" of a search counts (until 2026-12-28 "N species with images").** SETTLED 2026-12-23 (Brian Fisher): the species of
   the search by the general rule of taxonomic counts (D-NUM-5, D-LST-8: named species and morphospecies, never
   "(indet)") that have an imaged specimen (D-IMG-4); one number on the Species list, View images and the Compare
   images chooser. It stays in this list only so its number is not reused.
3. **Red-flagged specimens on Imaging progress.** SETTLED 2026-12-28 (Brian Fisher, decision D-736): Imaging progress
   keeps counting them in "Unimaged but with specimens" and "At CASC"; the exception is written in D-NUM-6. It stays
   in this list only so its number is not reused.
