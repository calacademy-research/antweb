# AntWeb's decisions

Every decision Brian Fisher has made about AntWeb since October 2026, with its history. 699 decisions,
2026-10-11 to 2026-12-25.

Two files, one job each:

- **This file, docs/decisions.md:** every decision, with its history. An old decision is never deleted; it is marked
  as replaced.
- **[docs/definitions.md](definitions.md):** what each number, label and term means today. Current rules only.

Where the two disagree, the later decision wins and both files are corrected.

**Two kinds of number.** A decision has a permanent number of the form D-001 (three digits, never reused). A
definition in definitions.md has an id of the form D-NUM-5 or D-IMG-4 (letters for its section). "Applied" below
names the definitions a decision led to.

**What each entry holds.** Number, date and area in its heading; the decision in plain words; Brian Fisher's own
words where the record has them; the reason; the status (current, replaced by D-nnn, or for later); and where it
is applied (pull request, definition, test, and the note it was recorded in).

**Areas:** counts, images, names, places, search, lists, downloads and access, API, uploads, design, releases,
how we work.

**How this file was first put together (2026-12-23).** From the project's working notes of October to December
2026: the session notes, the place page statistics specification, the list design rules, the how-we-work note and
the messages of 23 December. The wording of an entry is the note's wording of the decision. "Reason: not recorded
in the notes" means the notes give the decision without its reason; it is not a guess. Examples and test cases
Brian gave are in the tests and in definitions.md, not here.

**Left out of this public file.** The repository is public. Security details, server addresses, logins, email
content and remarks about named people are kept in a private project note under the same decision numbers. Such
an entry keeps its number, date and area here and says "Details kept privately".


## Keeping this file up to date (D-RULE; Brian Fisher, 2026-12-23)

1. A decision is recorded here the same day, in the pull request that carries it out. If there is no pull request
   that day, one small documentation pull request a day records the day's decisions.
2. To add a decision: take the next free number, add the entry at the end of "The decisions, in date order", and
   add its line to the index under its area. To replace a decision: add the new one, then change the old one's
   status to "replaced by D-nnn". Never delete or renumber an entry.
3. A pull request that changes a count, a label, a list, a filter, access or a default names the decision numbers
   it follows (and the definition ids, as before). The code review checks this.
4. Before Brian Fisher is asked anything, both files are searched. If a new idea conflicts with a decision, the old
   decision is quoted and he is asked.
5. A dated copy of both files is kept in the project's files and refreshed whenever they change. GitHub is the
   original; the copy says so.
6. `tests/unit/test_decisions_file.py` checks this file's form: numbers unique and consecutive, every "replaced
   by" pointing at a real number, index and entries matching, and a date, an area and a status on every entry.


## Index by area

One line for each decision: number, date, status, first words. Current ones first, then "for later", then replaced.


### counts (55)

- D-068 · 2026-10-22 · current · Q7 ants only everywhere (statsPage, home); Q8 groups.do Species = distinct full names of the counted...
- D-069 · 2026-10-22 · current · Names not identified to genus never count as species (specimens still counted); a missing subfamily is...
- D-072 · 2026-10-22 · current · Names not identified to genus never count as species anywhere; their specimens still count.
- D-102 · 2026-10-28 · current · Upload groups pages (groups.do, group.do): Species follow the same counting rule.
- D-147 · 2026-10-30 · current · Upload report: non-ants listed once under "Not ants (not in AntCat)"; each ignored column counted once;...
- D-155 · 2026-10-30 · current · A red-flagged specimen never counts, in any view, on any list; for images they are left out of counts...
- D-218 · 2026-11-07 · current · Nightly run page for curators and admins: every step with status, start, end, duration, usual time; yellow...
- D-302 · 2026-11-11 · current · A real count-check difference turns the Count check step yellow and emails the admins (known findings...
- D-331 · 2026-11-18 · current · Daily update page shows the count check as "Check after the update" and gives the update's own time up to...
- D-503 · 2026-12-21 · current · Every data write goes through a gate: plan file Brian can read, small trial, his yes, full run,...
- D-578 · 2026-12-23 · current · A specimen contributes to taxonomic counts up to the finest rank at which it has been identified, and no...
- D-585 · 2026-12-23 · current · Audit rows of the counting rule: A search (7 items), B place pages (own PR), C API (own PR after #523;...
- D-590 · 2026-12-23 · current · A genus known in a place (also bioregion, museum, project) only from an "(indet)", unidentifiable or...
- D-732 · 2026-12-28 · current · Taxon policy, version 1.0: "taxa" for species, subspecies and morphospecies counted one by one; species only at species rank; names only for names; page How AntWeb counts; image coverage worldwide and from here.
- D-729 · 2026-12-27 · current · Museum pages document a collection, geographic pages the known fauna: both counting rules stay; list headers say names.
- D-728 · 2026-12-27 · current · Names are not species: counts say so everywhere; "(indet)" rows on a list of their own; museum breakdown.
- D-725 · 2026-12-27 · current · A museum's page and lists show everything it holds; genera without species-level identifications have their own line.
- D-611 · 2026-12-24 · current · The unrecognized-genus change goes on as built: a genus known in a place only from an unidentifiable...
- D-615 · 2026-12-24 · current · Type specimens: the specimen and the name are separate. Only the specimen receives the type mark. A...
- D-616 · 2026-12-24 · current · The values of the type status field fall in three groups and a remainder. A, name-bearing types:...
- D-620 · 2026-12-24 · current · The groups of type status values are approved: A, name-bearing types (holotype, lectotype, neotype,...
- D-621 · 2026-12-24 · current · "Type/Syntype" (2 records) is group A for now and goes on the review list. Neoparatype,...
- D-622 · 2026-12-24 · current · A mixed value, one that names two or more different kinds of type (such as "Holotype, Paratype"),...
- D-623 · 2026-12-24 · current · Rule of 8 December, recorded here: a pin holding the holotype and paratypes without codes of their...
- D-624 · 2026-12-24 · current · A type whose name does not match an AntCat name keeps its status and its group, and counts like any...
- D-625 · 2026-12-24 · current · "holotype (?)" in AntCat's type text is not converted to syntype as a general rule. The agreed...
- D-626 · 2026-12-24 · current · AntWeb counts specimen records. Where a number of types could be read as individuals, the wording...
- D-628 · 2026-12-24 · current · The review of the group C records (424 by the first count) is a scientific curation project of its...
- D-630 · 2026-12-24 · current · No stored column for the category now. One shared rule works the category out from the original...
- D-639 · 2026-12-24 · current · The types counting rule is approved. Type specimen records in group A (name-bearing: holotype,...
- D-640 · 2026-12-24 · current · The number is called "type specimen records" everywhere. It is not a count of individual ants or of...
- D-641 · 2026-12-24 · current · The types change is not released until group C is visible. In the same change: on the species page...
- D-642 · 2026-12-24 · current · The unrecognized-genus change is held until the spelling reconciliation is live; then its count is...
- D-657 · 2026-12-24 · current · A name whose type specimen records are all red-flagged shows a separate line on its species page,...
- D-664 · 2026-12-24 · current · An old type label on a specimen that is not type material is kept as written in one agreed...
- D-717 · 2026-12-27 · current · AntWeb reads three TaxonWorks texts on type status: a review text stands before the type status...
- D-704 · 2026-12-26 · current · A category of its own for historical type labels on specimens that are not type material: not...
- D-689 · 2026-12-24 · current · The step for old type labels is approved again, with its conditions: on staging the tests pass, one...
- D-665 · 2026-12-24 · current · The 23 old type labels (D-664) go live on Sunday 27 December on two conditions. One: the full...
- D-668 · 2026-12-24 · current · Names with more than one primary type record: a review list only, for Tuesday 29 December, no...
- D-669 · 2026-12-24 · current · Formica megacephala, for Tuesday 29 December: before Brian decides about the 49 records marked...
- D-677 · 2026-12-24 · current · The unrecognized-genus change stays held. Brian first gets the figure of genera that would still...
- D-680 · 2026-12-24 · current · The unrecognized-genus change is held in its present form. Brian proposes one policy by evidence: an...
- D-719 · 2026-12-27 · current · Every map counts unique map points, and recorded localities apart from them; the same numbers on every map.
- D-720 · 2026-12-27 · current · A recorded locality is a locality code, without one the name in its place; never merged; no data changed.
- D-600 · 2026-12-23 · for later · Species-richness option for the API (approved spec; roadmap, not built before the search tools are right)....
- D-619 · 2026-12-24 · for later · Roadmap, a priority for 2027: a "Type of" relationship. The specimen is linked to the AntCat name (by...
- D-631 · 2026-12-24 · for later · Roadmap, 2027. (1) Four separate measures: type specimen records; individual type specimens; names...
- D-645 · 2026-12-24 · for later · For January 2027: "Type of" links a specimen to an AntCat protonym, independently of its present...
- D-646 · 2026-12-24 · for later · For January 2027: the 61 mixed type status values are reviewed one by one. The test case is...
- D-647 · 2026-12-24 · for later · For January 2027: a read-only check for names with more than one holotype, lectotype or neotype...
- D-648 · 2026-12-24 · for later · For January 2027, a question for Brian to settle: Formica megacephala has 1 neotype and 49 CASENT...
- D-649 · 2026-12-24 · for later · For January 2027, a question for Brian: should a genus identification count for a place when only...
- D-650 · 2026-12-24 · for later · For January 2027: four numbers for the type imaging project, each defined apart: type specimen...
- D-604 · 2026-12-24 · replaced by D-631 · For the later list, not now: three numbers for types: type specimens, names represented by types, and...
- D-603 · 2026-12-24 · replaced by D-615 · Type specimens: one rule everywhere. A specimen counts as a type when it has a type status, whatever...

### images (33)

- D-747 · 2026-12-30 · current · Tools opened from an inventory stay in the inventory; images are the representative ones from all of AntWeb by default, with a choice to limit them to the scope...
- D-740 · 2026-12-29 · current · A logged-in curator no longer sees "Pick" under every specimen: a button "Pick images" stands beside Fourth image, off when the page opens...
- D-736 · 2026-12-28 · current · Imaging progress keeps counting red-flagged specimens in "Unimaged but with specimens" and "At CASC": they can still be photographed.
- D-702 · 2026-12-26 · current · The images pages open with the shot the visitor chose last (All, Head, Profile, Dorsal)...
- D-017 · 2026-10-17 · current · A decision on access, security or server operations. Details kept privately.
- D-037 · 2026-10-20 · current · Place and project Images are counted from the image table; the statistics table has four sections with...
- D-044 · 2026-10-20 · current · Faults it listed that touch the search tools and are worth re-checking in the audit: search counts kept in...
- D-048 · 2026-10-20 · current · Imaged specimens: at least one image of the ant; label-only specimens are named apart ("N additional...
- D-049 · 2026-10-20 · current · Images line: "Images" = all files with Ant images and Label images under it.
- D-089 · 2026-10-27 · current · Images default to anywhere on every page, the place's specimens first and marked, with a link to "only...
- D-090 · 2026-10-27 · current · The caste line says "worker" (not "normal"); every "N Images" of a name counts ant images only; the column...
- D-096 · 2026-10-27 · current · Image files = every file; Images = of the ant only (head, profile, dorsal, ventral, field, any view that...
- D-121 · 2026-10-29 · current · Date ranges saved as the first day; guessed month or day flagged in report notes; licence CC BY 4.0...
- D-124 · 2026-10-29 · current · Licence is CC BY 4.0 everywhere, including all CAS images; stored upload texts were updated; API replies...
- D-142 · 2026-10-30 · current · Specimen rows are greyed only when the specimen has no images at all; a label-only specimen is not greyed.
- D-160 · 2026-11-02 · current · Images column of a genus row: "N species imaged" (labels never count); a species row: "N Images" or "No...
- D-172 · 2026-11-03 · current · Genus list columns: Species, Not curated (stored nightly, linking to the genus page's Not curated view),...
- D-215 · 2026-11-06 · current · Images column dash on a row means none imaged, separate from the Species dash (Palearctic Acropyga is not...
- D-217 · 2026-11-06 · current · Home page counts valid living ant species, species rank only, and says so; fossil species apart; species...
- D-224 · 2026-11-07 · current · Home page numbers box: specimen records; valid living species (+ fossil); with specimens (%); imaged (%);...
- D-314 · 2026-11-14 · current · Label-only specimens on species images pages: alternative B. Shown in both views (all of AntWeb and place...
- D-381 · 2026-11-29 · current · Geolocale lists' Images counts are read in one query per kind of place, imaged specimens only; numbers...
- D-444 · 2026-12-11 · current · "Species imaged: N of M" counts the species of the place's list in its default view, not specimens.
- D-500 · 2026-12-21 · current · Found, for Brian's decision on what each number means: imaged specimens disagree between pages (Madagascar...
- D-556 · 2026-12-23 · current · Label photos still show in View images when someone asks for labels, and on the specimen page; they never...
- D-561 · 2026-12-23 · current · The Imaged column uses "any image that is not a label", by the one shared rule also used by the Compare...
- D-562 · 2026-12-23 · current · The chooser counts a species as having images by "any image that is not a label" (ventral-only and...
- D-566 · 2026-12-23 · current · Images page header "N Species Imaged", "(N imaged)" on browse, the "Non-imaged" lists and the taxon list's...
- D-712 · 2026-12-26 · current · "Image Search" is removed: the administrators' button on a genus Images page. It listed every...
- D-714 · 2026-12-26 · current · The Images page of a genus, species or subfamily has the choice of the fourth image...
- D-715 · 2026-12-27 · current · View images and Compare images have the switch Names of the lists, with the number of species...
- D-716 · 2026-12-27 · current · The chooser of Compare images says what to do once: the button is "View all images (55 specimens)"...
- D-041 · 2026-10-20 · for later · Imaging progress page wanted: valid species + subspecies imaged / total, overall and by bioregion,...


### names (32)

- D-769 · 2027-01-01 · current · The old-genus proposal Ravavy in Indomalaya to Tapinoma is rejected: the nine CAS specimens of Ravavy th01 and np01 stay Ravavy...
- D-766 · 2026-12-30 · current · The page of an old name gives the published treatment that supports its current taxonomic status (AntCat's phrase, with paper, page and links) in place of AntWeb's own sentence; the same line under the type status of a type specimen.
- D-756 · 2026-12-30 · current · The page of a name that replaced a homonym says where the history under the replaced name is ("For the history of this species under the replaced name Anoplolepis longipes (Jerdon, 1851), see AntCat"); a homonym without a page answers "X is a homonym, replaced by Y".
- D-730 · 2026-12-27 · current · Museum entry for Dresden (SMTD).
- D-731 · 2026-12-27 · current · A museum says "valid extant species and subspecies"; four more stored counts for each museum.
- D-012 · 2026-10-16 · current · Curators edit only their assigned projects and regions; taxon rename/combine is admin-only; data-changing...
- D-025 · 2026-10-18 · current · Nightly current-valid-name update for every specimen of every institution; no email and no daily report...
- D-126 · 2026-10-29 · current · (a) Every genus page has an indet line. (b) A "not recorded from <place>" notice with links. (c) Country...
- D-127 · 2026-10-29 · current · Every genus page has an "(indet)" line. TEST: Lividopone (indet).
- D-143 · 2026-10-30 · current · Heading on taxon and homonym pages is "Taxonomic history (from AntCat)".
- D-186 · 2026-11-04 · current · Old genus concepts page gets a "Will move" column (names, specimens, codes); AntCat species are labelled...
- D-203 · 2026-11-05 · current · Old genus concepts approved: Mesoponera in Palearctic -> Xiphopelta; Bothriomyrmex in Indomalaya ->...
- D-231 · 2026-11-07 · current · Data fix rule used: a wrong old name is not put in original_taxon_name when the daily name update would...
- D-339 · 2026-11-19 · current · Geolocale Manager refuses a new second valid state written alike (making valid, rename, move); the daily...
- D-425 · 2026-12-07 · current · A homonym page cites its own address with authorDate (no stray parameters); a taxonName link to a homonym...
- D-461 · 2026-12-16 · current · "(indet)" and morphospecies codes are upright, the genus in italics, wherever names are listed.
- D-589 · 2026-12-23 · current · The AntCat export for AntWeb gets the three proposed column changes; the second one is tested with a...
- D-599 · 2026-12-23 · current · A read-only audit of names that are not current: whether the daily name update ran every day, how many...
- D-613 · 2026-12-24 · current · Principle for names AntCat respells: a change in the spelling of a name in AntCat must never, by itself,...
- D-614 · 2026-12-24 · current · The 39 unrecognized names that differ from a valid AntCat name only by the ending are called "unrecognized...
- D-629 · 2026-12-24 · current · The spelling history is developed as a permanent part of the nightly update. It keeps old spelling,...
- D-632 · 2026-12-24 · current · Two lists of 12 names are kept apart in every note. List A: 12 of the 39 ending variants, 93...
- D-636 · 2026-12-24 · current · The archived AntCat files (web/upload/<date>-worldants.txt, one for every AntCat file AntWeb...
- D-667 · 2026-12-24 · current · The spelling result of Sunday 27 December: nothing is written before Brian's yes. He gets one...
- D-674 · 2026-12-24 · current · The spelling table is checked against the AntCat file of the day before anything is written, not...
- D-675 · 2026-12-24 · current · The 890 specimens of the approved list of 24 December (68 names; the names chat of AntCat made...
- D-676 · 2026-12-24 · current · AntWeb follows AntCat's changes of spelling permanently and by itself, on six conditions shown...
- D-681 · 2026-12-24 · current · The spelling mechanism covers taxon lists too, also entries that no specimen has. An entry keeps its source;...
- D-682 · 2026-12-24 · current · The four Florida specimens of Camponotus abdominalis are approved for Camponotus floridanus, these four only....
- D-687 · 2026-12-24 · current · The 894 specimens of the updated dry run may move to their current names on production, after the...
- D-644 · 2026-12-24 · for later · For January 2027, first: the spelling reconciliation. It works on stored specimens and on future...
- D-679 · 2026-12-24 · for later · For the 2027 road map: a permanent page for administrators, Name reconciliation report: how many...

### places (125)

- D-749 · 2026-12-30 · current · A curated morphospecies is recognized for all of AntWeb (D-SP-4 kept); its place on a list needs evidence there; inventories add up upward...
- D-737 · 2026-12-28 · current · The countries page lists valid countries only; the daily update sets the counts of country rows that are not valid to 0.
- D-734 · 2026-12-28 · current · Madagascar's page text: today's numbers, endemism of the native species, and 485 curated morphospecies "many of which may be undescribed species", no estimate.
- D-733 · 2026-12-28 · current · Places given by a program: correct only what is shown to be wrong; keep detail that refines a label; exact type localities are added from AntCat, from a list seen first.
- D-034 · 2026-10-20 · current · 'f' = field photo. Place totals are all on the same set (specimens collected here, name on the list)....
- D-045 · 2026-10-20 · current · Every number on a page carries its definition on the page.
- D-046 · 2026-10-20 · current · Display order of the groups: Taxonomic diversity; Endemism and introduced species; Specimen holdings;...
- D-047 · 2026-10-20 · current · Specimens: "Ant specimens collected in this country and identified to a species, morphospecies, or...
- D-050 · 2026-10-20 · current · Shot letters: h head, p profile, d dorsal, v ventral, f field image, l label; others "other".
- D-051 · 2026-10-20 · current · Valid species / subspecies: "Currently valid, formally named, living (non-fossil) species and subspecies...
- D-052 · 2026-10-20 · current · "Species / subspecies" = every name on the list including unidentified taxa.
- D-053 · 2026-10-20 · current · Introduced: "Species introduced by humans that are not native to this place's bioregion, based on AntWeb's...
- D-060 · 2026-10-21 · current · Port of Entry = interceptions: hidden as a place, never in place totals or the introduced list; a "Port of...
- D-062 · 2026-10-21 · current · Standard charts on every place-type page (one shared chart set, readable on phones, numbers matching the...
- D-066 · 2026-10-21 · current · Ants only on place pages: other families are not counted or listed there.
- D-067 · 2026-10-21 · current · Fossil taxa are not in place totals.
- D-071 · 2026-10-22 · current · Port of Entry is interceptions: a species list only, no specimen or image numbers, never in a place total...
- D-073 · 2026-10-22 · current · A specimen filed under a junior synonym belongs to the valid species (specimens and images).
- D-100 · 2026-10-28 · current · Endemic = valid names only; morphospecies count in Species but never in Endemic; Endemic <= Valid species...
- D-111 · 2026-10-28 · current · Museums and bioregions count Specimens like countries (sum of the list rows).
- D-112 · 2026-10-28 · current · Endemic = valid names only; morphospecies never; Endemic is never more than Valid species; an introduced...
- D-115 · 2026-10-29 · current · Backlog idea: resolve "Not valid AntWeb adm1" notes from the record's coordinates with ADM1 polygons...
- D-141 · 2026-10-30 · current · A "not recorded from <place>" notice ignores red-flagged specimens (Lividopone in Mozambique shows...
- D-154 · 2026-10-30 · current · Genera = valid genera + morphogenera; Subfamilies = valid subfamilies only, everywhere.
- D-156 · 2026-11-02 · current · B2 renaming a place carries the new name to child places, valid-name links and curators' rights; B3...
- D-163 · 2026-11-02 · current · No bioregion = not introduced, everywhere; introduced is marked in the Introduced Map Manager.
- D-164 · 2026-11-02 · current · AntWeb's bioregion scheme is the standard, applied as it is; China, Mexico, Indonesia by adm1; Sichuan is...
- D-183 · 2026-11-04 · current · Overview Genera and Species (and Subfamilies) equal the default list's header on every kind of place,...
- D-184 · 2026-11-04 · current · Groups (museum/collection group pages) keep their own Species number (valid names and all morphospecies);...
- D-185 · 2026-11-04 · current · "Update statistics" is removed from region and subregion pages (they never recount).
- D-192 · 2026-11-04 · current · Overview diversity numbers are links: Subfamilies, Genera, Species / subspecies / morphospecies open the...
- D-198 · 2026-11-04 · current · Every number on a place page is linked to, and equals, the header of the list it opens. TEST: Madagascar...
- D-207 · 2026-11-05 · current · Place numbers are counted like their lists (nightly "Place list totals counted"); bioregion Update...
- D-241 · 2026-11-09 · current · A state (adm1) takes its specimens by its country and its name together; specimens with an adm1 and no...
- D-243 · 2026-11-09 · current · Agreed in principle: an island country's adm1 is the first level that exists below it (arrondissements;...
- D-248 · 2026-11-09 · current · Place list totals are recounted only for changed places, with a full recount weekly (Sunday); when what a...
- D-249 · 2026-11-09 · current · Stray adm1 rows "Martinique" and "Guadeloupe" (no list rows, children or specimens) are deleted with...
- D-259 · 2026-11-09 · current · An adm1 takes the specimens whose country is its parent and whose adm1 is its name; the same rule for...
- D-262 · 2026-11-10 · current · Fix the place data before the extract goes to the collaborator; by script now, not by waiting for re-uploads.
- D-266 · 2026-11-10 · current · Coordinates decide, one map, names only as fallback (for records without coordinates); AntWeb fills the...
- D-269 · 2026-11-10 · current · Madagascar uses the current regions and is kept up to date (24: Vatovavy, Fitovinany, Ambatosoa added as...
- D-270 · 2026-11-10 · current · AntWeb is updated first to the most current country and state names; the TaxonWorks load follows;...
- D-271 · 2026-11-10 · current · Places follow coordinates: a record with coordinates gets the region or state its coordinates fall in,...
- D-273 · 2026-11-10 · current · Bioregion: AntWeb's published list and maps are the standard; a valid state with one bioregion or a...
- D-275 · 2026-11-10 · current · Brian's aim: fix place data deficiencies.
- D-277 · 2026-11-10 · current · Draft rules R1 to R6 (proposed by Claude; Brian's yes to each not recorded in this note): country and...
- D-278 · 2026-11-10 · current · Madagascar: provinces are converted to regions (current regions, 24); Seychelles: La Digue = Inner...
- D-281 · 2026-11-10 · current · AntWeb's bioregion definitions are the ones published on AntWeb (bioregionCountryList.do and the maps);...
- D-284 · 2026-11-10 · current · Realms: excluding Miami from the Nearctic is not practical; find a published regionalization or accept...
- D-285 · 2026-11-10 · current · Fix the place data by script before an extract is sent, not by waiting for re-uploads; rule used: country...
- D-289 · 2026-11-10 · current · Hawaii: country United States and state Hawaii; AntWeb then files the specimen under the island Hawaii,...
- D-290 · 2026-11-10 · current · Place name pairs are tested with data (AntWeb's own georeferenced specimens), not approved by hand.
- D-291 · 2026-11-10 · current · Accurate shape files are required.
- D-294 · 2026-11-10 · current · Country names are the current names; an old name is kept as a not-valid place pointing to the current one,...
- D-298 · 2026-11-11 · current · An oceanic island or archipelago with its own ant fauna is its own country in AntWeb; its specimens never...
- D-299 · 2026-11-11 · current · AntWeb keeps Mauritius, Reunion, Rodrigues, Mayotte as separate countries on purpose; GBIF conformity is...
- D-303 · 2026-11-11 · current · Valid species first, then the line with morphospecies, same lines, order and links on every place page.
- D-306 · 2026-11-12 · current · Endemics count AntCat names too: a valid name on exactly one country's list is endemic whatever the row's...
- D-307 · 2026-11-12 · current · Endemic: on that place's list and no other of its kind, whatever the row's source; names AntCat places...
- D-312 · 2026-11-13 · current · FMNH no longer uploads, so AntWeb fixes its Galapagos specimens itself (25 moved to Galapagos Islands,...
- D-317 · 2026-11-15 · current · Madagascar: the 24 regions are live; the 6 provinces are not live (still valid; pages open by link;...
- D-318 · 2026-11-16 · current · Madagascar province leftovers, option A: non-CAS specimens with coordinates are moved from the province to...
- D-335 · 2026-11-19 · current · States follow the current administrative units; do not ask, take the current units, update about once a...
- D-340 · 2026-11-19 · current · Guadeloupe and Martinique: the arrondissements are the states (Pointe-à-Pitre, Basse-Terre;...
- D-341 · 2026-11-19 · current · Duplicate valid states (339 pairs) become old names (synonyms) of the kept state and their specimens move;...
- D-342 · 2026-11-19 · current · Old coarser units (Kenya provinces, UK nations, Ireland provinces, Philippine regions, Uganda regions,...
- D-344 · 2026-11-20 · current · States (adm1) adopt ISO 3166-2 and follow ISO's names as written, long ones too; review about once a year;...
- D-345 · 2026-11-20 · current · For countries written in another script (Egypt, Russia, Thailand, Iran, India and others) the state keeps...
- D-346 · 2026-11-20 · current · Not changed to ISO: Madagascar (ISO has the six provinces; AntWeb uses the 24 regions) and the Central...
- D-347 · 2026-11-20 · current · Store the two- and three-letter ISO country codes and the states' ISO codes.
- D-349 · 2026-11-20 · current · Follows ISO as written: Veracruz de Ignacio de la Llave, Pwani merged into Coast, Wilayah Persekutuan...
- D-350 · 2026-11-20 · current · A state project (e.g. washingtondcants) finds a renamed state through its old name.
- D-354 · 2026-11-21 · current · English names for the states of 25 countries written in another script (Attica, Isfahan, Basra, Muscat,...
- D-355 · 2026-11-21 · current · Country page line "Adm1 names follow ISO 3166-2."; not shown for islands, countries with no ISO code, the...
- D-356 · 2026-11-21 · current · Empty states ISO does not have are retired only after Brian reviews the retire list (species lists checked...
- D-358 · 2026-11-21 · current · Pages say "adm1", not "State".
- D-360 · 2026-11-22 · current · A stored adm1 that is a valid adm1 of the country is never overwritten from coordinates: the label is...
- D-361 · 2026-11-24 · current · The daily place step runs in apply mode (09:10): it writes adm1 from coordinates, at most 5,000 a day,...
- D-363 · 2026-11-24 · current · Madagascar: every former province is replaced by its region (in TaxonWorks too); DIANA/SAVA written Diana,...
- D-366 · 2026-11-25 · current · Rule 2: when the stored adm1 is not a known unit and the specimen has coordinates, the daily step sets the...
- D-369 · 2026-11-25 · current · United Kingdom: counties and districts are the adm1s; England, Scotland, Wales, Northern Ireland are not.
- D-370 · 2026-11-25 · current · Coarser units given up are marked not valid and kept in the table (57 units: Uganda, Kenya, Dominican...
- D-371 · 2026-11-25 · current · An empty adm1 within 1 km of a border, or within a stated error under 50 km, gets the adm1 of its point;...
- D-372 · 2026-11-25 · current · Antwerpen is a valid adm1 of Belgium; old row Antwerp points to it.
- D-374 · 2026-11-25 · current · A state's box is corrected only when AntWeb's box lies inside the boundary file's shape and is much...
- D-375 · 2026-11-25 · current · Rule 2 detail: a stored adm1 with no adm1 row of the country (case, accents and spaces do not count) is...
- D-378 · 2026-11-28 · current · French Guiana is placed by commune (IGN file in the repo); Saint-Georges arrondissement = Camopi, Ouanary,...
- D-379 · 2026-11-28 · current · Count check: places the daily place step moved specimens to or from after the daily count are shown as...
- D-384 · 2026-11-30 · current · Blank bioregions: fix now the specimens whose adm1 has one bioregion (329), and the daily place step fills...
- D-385 · 2026-11-30 · current · SAM-HYM-C027950 (Crematogaster malahelo paratype, Kaloy) moved from the old province Antananarivo to...
- D-386 · 2026-12-05 · current · GADM level 1 is the reference for which level is adm1; ISO 3166-2 for how names are written; where they...
- D-392 · 2026-12-05 · current · adm0, adm1, adm2 are a place hierarchy: whatever is the adm0, the next level down is its adm1.
- D-393 · 2026-12-05 · current · United Kingdom: the four nations are the adm1s; counties and districts are adm2s (223 adm2 rows); a county...
- D-394 · 2026-12-05 · current · Channel Islands and Isle of Man are not part of the UK (left as retired rows). Open: retire the country...
- D-396 · 2026-12-05 · current · Adm0, adm1, adm2 are a hierarchy; GADM level 1 is the adm1 (exceptions recorded: Madagascar, Finland,...
- D-399 · 2026-12-06 · current · Belgium: 3 adm1s (Région de Bruxelles-Capitale, Région wallonne, Vlaams Gewest); the 10 provinces are adm2s.
- D-400 · 2026-12-06 · current · Fiji: 5 adm1s (Central, Eastern, Northern, Western, Rotuma); the 14 provinces are adm2s.
- D-402 · 2026-12-06 · current · Azerbaijan 10, Kosovo 7, Latvia 5, Lithuania 10, Malta 5, Slovenia 12 valid adm1s at GADM level 1; names:...
- D-403 · 2026-12-06 · current · Kalimantan Timur's box is right; the flagged specimens lie in Kalimantan Utara (split off 2012). An admin...
- D-404 · 2026-12-06 · current · The daily place step skips the nine countries moved by hand: United Kingdom, Belgium, Fiji, Azerbaijan,...
- D-405 · 2026-12-06 · current · An adm1's bounding box is built from its units only when every unit has a box; a box from some units is...
- D-415 · 2026-12-07 · current · The Channel Islands country row stays (no specimens, but a species list of 41 names that cannot be split...
- D-416 · 2026-12-07 · current · Work on all countries at once, not one at a time. Rule in practice: GADM level 1 is the adm1, except where...
- D-417 · 2026-12-07 · current · Serbia: adm1s are GADM level 1 written as ISO 3166-2:RS (24 okrug and Beograd); 144 municipalities are...
- D-418 · 2026-12-07 · current · Cleanup: Bangladesh 8 valid adm1s ("... Division" rows are other names); Estonia 15 (Tartu becomes...
- D-419 · 2026-12-07 · current · Bounding boxes of the adm1s of seven countries (and Serbia) come from GADM 4.1 level 1 outlines with a...
- D-429 · 2026-12-07 · current · The rule as recorded: "GADM level 1 is the adm1, except where GADM 4.1 still shows a level the country has...
- D-430 · 2026-12-07 · current · Jersey, Guernsey and Isle of Man are their own countries; no specimens under the UK; the "Channel Islands"...
- D-440 · 2026-12-09 · current · Endemic and introduced pages carry his headings and texts; the default view is written "All AntWeb" (#454).
- D-446 · 2026-12-12 · current · Species counts of curated lists (country, region, bioregion) may be quoted; All AntWeb's is not quoted as...
- D-455 · 2026-12-15 · current · After a data correction the affected places are recounted the same day.
- D-569 · 2026-12-23 · current · Place pages and lists stay ants only (the Family field changes only the search).
- D-584 · 2026-12-23 · current · The place-page exception is WIDENED: a genus known in a place only from an "(indet)", unidentifiable or...
- D-587 · 2026-12-23 · current · Region (adm1) corrections for Madagascar specimens without coordinates: records at "Ranomafana 7 km W"...
- D-588 · 2026-12-23 · current · Three CAS specimens labelled "Tampon" are from Le Tampon, Réunion (bioregion Malagasy), collected 7 and 8...
- D-654 · 2026-12-24 · current · The Specimens number of a place page must equal the search for the same place. "(indet)" and...
- D-658 · 2026-12-24 · current · Specimens under an unrecognized name count as specimens on place pages, so that the page equals the...
- D-659 · 2026-12-24 · current · Project pages: red-flagged specimens are taken out of the Specimens number, and nothing else...
- D-660 · 2026-12-24 · current · Specimens identified only to family get their own row in "specimens by subfamily" on a place page,...
- D-686 · 2026-12-24 · current · Myrmica assimilis comes off the curated lists of Brazil and South America provisionally: no specimen supports...
- D-758 · 2026-12-31 · current · A curator's entry for a province reaches the country's list and the lists above it (applies D-749)...
- D-761 · 2026-12-31 · current · A bioregion's countries, chart and counts take every valid country and territory, live page or not; a place without a page is plain text; heading "Countries and territories"...
- D-765 · 2027-01-01 · current · Every valid place is a link on bioregion pages (list and chart); "Not Live" is not said to visitors; a place without records says "No records currently available in AntWeb."; Chagos Islands is made live...
- D-324 · 2026-11-18 · for later · Long-term goal: one curated shape file for adm0 and adm1 (including islands), kept by AntWeb and used by...
- D-367 · 2026-11-25 · replaced by D-393 · United Kingdom: adm1s are counties and districts; the four nations are not valid adm1s.


### search (115)

- D-772 · 2027-01-01 · current · Two or more pasted specimen codes are listed in the order pasted until a sort is chosen, over the pages and in the downloads; the Sort by box says "Pasted order"...
- D-748 · 2026-12-30 · current · Names on every search view, Curated included in every search; a free search opens with All specimen names; an inventory restriction is a separate operation...
- D-739 · 2026-12-29 · current · The button "Overview of all species" stays and opens the Images tab of the taxon; the old address is redirected there...
- D-738 · 2026-12-29 · current · On View images and Compare images the switch Names is labelled "Names (taxa with images):"; its numbers count only the taxa that have an image...
- D-063 · 2026-10-21 · current · Search results are paged, 200 a page; "See all" is removed and gets no bulk replacement.
- D-064 · 2026-10-21 · current · Non-ant specimens stay in AntWeb and stay findable by search; they are kept off place pages (taxa lists,...
- D-086 · 2026-10-26 · current · Search fixes: Sort by keeps the search; pasted code lists split on line breaks and tabs; the specimen code...
- D-092 · 2026-10-27 · current · Search by species leaves out names not identified to genus, with a line "K specimens not identified to...
- D-094 · 2026-10-27 · current · a curator Pheidole request: Advanced Search needs a box to paste a list of species; the images view of a...
- D-095 · 2026-10-27 · current · A value of several words is one phrase; "equals" is an exact match; a taxon name "equals" matches the...
- D-109 · 2026-10-28 · current · The hidden search setting "Project" is removed.
- D-173 · 2026-11-03 · current · Sorting search results keeps the pasted specimen codes.
- D-197 · 2026-11-04 · current · Map/Compare opened without a search show "session expired".
- D-208 · 2026-11-05 · current · Map and Compare from a result page say "the 200 specimens on this page, of N found".
- D-265 · 2026-11-10 · current · Draft definition of the country search (two points awaited Brian: Hawaii inside United States; conflicts...
- D-272 · 2026-11-10 · current · Country search definition: every ant specimen record whose country in AntWeb is the country, in AntWeb's...
- D-280 · 2026-11-10 · current · What must be reproducible is the country search: it has a written definition that does not change; the...
- D-328 · 2026-11-18 · current · The Advanced Search result title says how each box was searched ("contains", "is not", "is one of N codes").
- D-338 · 2026-11-19 · current · Compare results lists every chosen specimen; one without images of the views says "No image of these views...
- D-439 · 2026-12-09 · current · Advanced Search takes pasted lists of names and codes (his rule of that day for a species name in a list...
- D-445 · 2026-12-12 · current · Picked images come first, then types.
- D-447 · 2026-12-14 · current · Stated aim for 9.6.0: one set of tools on place pages (Overview, Taxa, Images) and Advanced Search...
- D-449 · 2026-12-14 · current · Fact then: new Compare images takes up to 10 species, no login.
- D-450 · 2026-12-14 · current · Image auto-pick stays as it is: curator's pick, else a specimen AntWeb suggests, marked "suggested".
- D-451 · 2026-12-14 · current · Search map: one colour per species with a legend; the legend counts sites; the rarest species are drawn...
- D-452 · 2026-12-14 · current · Field guides, like every tool that shows one specimen per species, use the curator's pick, else the...
- D-453 · 2026-12-15 · current · "Zoom to an area": draw a box on one image and all zoom to the same box (#475 live).
- D-454 · 2026-12-15 · current · A dimorphic species gets a suggested minor worker and a suggested major; the minor worker shows by...
- D-457 · 2026-12-16 · current · In a pasted list a species name finds that species only; a subspecies is found only by its own three-word...
- D-458 · 2026-12-16 · current · Title of a mixed pasted list with Contains reads "Name is or contains one of N names" (#477, waited for...
- D-459 · 2026-12-16 · current · TEST used in his team email: five Pheidole without subspecies as the Compare images example.
- D-460 · 2026-12-16 · current · Locality maps (more than 1,000 specimens) stay one red; no species colours there.
- D-466 · 2026-12-17 · current · Records flagged as distribution outliers are shown in another colour on maps (not built yet).
- D-471 · 2026-12-18 · current · No tool with a different function is removed until its replacement is live and checked.
- D-472 · 2026-12-18 · current · Compare images is for a few species (up to 10; above that a chooser of up to 10); it is a different tool...
- D-474 · 2026-12-19 · current · Design from first principles; his own requests are tests, not the source of the design.
- D-475 · 2026-12-19 · current · Option A: one smart box (home and header); Option B (all filters open, grouped) is kept as "All filters".
- D-476 · 2026-12-19 · current · The new form is the default, with a link "Use the classic form"; switching back is counted and asks once...
- D-477 · 2026-12-19 · current · The home page search box is the entry point; it leads to Advanced Search with the filters there.
- D-478 · 2026-12-19 · current · Audience order: taxonomists and curators first, students and public second.
- D-479 · 2026-12-19 · current · Keep AntWeb's look; change layout and tools only.
- D-480 · 2026-12-19 · current · First-principles rules agreed with the brief: suggestions with counts; progressive disclosure; facets with...
- D-481 · 2026-12-19 · current · The first view depends on the search: pasted specimen codes open View images; 2 to 10 names open Compare...
- D-482 · 2026-12-19 · current · Each screen: mockup approved by Brian before code; its own pull request with the test first; eye check on...
- D-483 · 2026-12-19 · current · A decision on access, security or server operations. Details kept privately.
- D-484 · 2026-12-19 · current · Pasted codes open View images with a label column (a curator's imaging-upload check).
- D-488 · 2026-12-20 · current · Adm1 follows the country: after choosing Madagascar the Adm1 list holds only Madagascar's. TEST:...
- D-489 · 2026-12-20 · current · Collector has "is exactly"; Method takes a list. TEST: Method "Malaise, sifted litter"; exact collector.
- D-490 · 2026-12-20 · current · Typing two places on one line works, and the example button gives the same with one click on Search. TEST:...
- D-491 · 2026-12-20 · current · A search gives a species list as well as a specimen list (Specimens / Species list in the tool bar);...
- D-492 · 2026-12-20 · current · Every result tool carries its search in the address, never in the session; the old second row on specimen...
- D-494 · 2026-12-20 · current · The small map on taxon pages has no legend; Enlarge Map has it. TEST: Adetomyrma genus page.
- D-495 · 2026-12-21 · current · Every review finding is addressed unless untrue or not useful.
- D-496 · 2026-12-21 · current · The field guide of a search is open to visitors (first 200 species).
- D-499 · 2026-12-21 · current · Type search: a field "Type of (protonym)" beside Type status, the protonym cleaned as AntCat cleans it;...
- D-504 · 2026-12-21 · current · Fact: AntWeb shows only TaxonWorks type material; it ignores VerbatimTypeStatus. specimen.type_status is...
- D-505 · 2026-12-21 · current · Found: 14 CAS types are left out by AntWeb's type search though their pages show the status; 82 TaxonWorks...
- D-506 · 2026-12-21 · current · Examples are key for the user's experience: keep example buttons that return results.
- D-507 · 2026-12-21 · current · Header box: bioregion names work like region names; museums and projects stay out of the box (reached by...
- D-508 · 2026-12-21 · current · Header box lists subspecies under a genus; an old name leads to its current name and to AntCat ("X: now...
- D-510 · 2026-12-21 · current · Login only where a view is costly: field guides, old comparison pages and Overview of all species open to...
- D-511 · 2026-12-21 · current · The field guide of a search is kept.
- D-516 · 2026-12-22 · current · The top part of the result views gets a wording and design review; then one top part for all views (#513:...
- D-517 · 2026-12-22 · current · A map of few species is coloured by species with a legend whatever the number of specimens (built: 10...
- D-518 · 2026-12-22 · current · Testing method: a case book of real searches run through every tool, automated (controls present, counts...
- D-519 · 2026-12-22 · current · New search page gets Collection code in its Collecting box; search pages get the Feedback button (from a...
- D-520 · 2026-12-22 · current · Searched line wording: "Genus is Mystrium · 3 ticked names: … · Place is Madagascar"; "Name is one of 3...
- D-521 · 2026-12-22 · current · In the count lines of a search "species" are the distinct names identified to genus (valid, morphospecies,...
- D-522 · 2026-12-22 · current · One word for one thing in the result views: "localities" (not points, places or sites).
- D-524 · 2026-12-22 · current · The fourth image can be the Label, a Map of the specimen, or a Map of the species; he liked the three...
- D-525 · 2026-12-22 · current · Opens with one specimen per species, with the option for all specimens ("Show: One per species
- D-526 · 2026-12-22 · current · First rule for pasted codes: no "One per species" on a code list.
- D-527 · 2026-12-22 · current · From a search with a place the species come from the search and their images from all of AntWeb by...
- D-528 · 2026-12-22 · current · The "Show results as" bar sits on one line.
- D-529 · 2026-12-22 · current · a curator's two reports are faults to fix: the Zoom tool must exist for a pasted code list; choosing shot...
- D-530 · 2026-12-22 · current · The bold line over the map leads with the number of names, then specimens and localities.
- D-531 · 2026-12-22 · current · Field guide of a search: options Names (Valid or All names), Only species with images, Caste; it opens on...
- D-534 · 2026-12-23 · current · Feedback button also on taxon and specimen pages.
- D-535 · 2026-12-23 · current · "Zoom all to one part" also shows on View images of any search. TEST: a curator's 14 codes CASENT0172015...
- D-539 · 2026-12-23 · current · A pasted code list also has the Show switch between all specimens and one per species; it still opens with...
- D-542 · 2026-12-23 · current · Under "One per species" a subspecies keeps its own row.
- D-545 · 2026-12-23 · current · Field guides, maps and Compare images stay open to visitors.
- D-551 · 2026-12-23 · current · Header box accepts the place first as well as the taxon first. TEST: "Tapinoma Malagasy" works; "Malagasy...
- D-563 · 2026-12-23 · current · The same number shown on two pages or two views must match; one shared rule and one test for each definition.
- D-565 · 2026-12-23 · current · A species with only a ventral, field or other image of the ant shows that image in its column with the...
- D-567 · 2026-12-23 · current · The number beside a suggestion equals the number of results the search returns when it is clicked; the...
- D-568 · 2026-12-23 · current · New search page shows a Family field "Formicidae (ants)" under More filters that can be changed or...
- D-721 · 2026-12-27 · current · The legend of a large map is closed at first; a click opens it.
- D-718 · 2026-12-27 · current · Every map marks red-flagged specimens and possible outliers, for visitors and curators alike...
- D-571 · 2026-12-23 · current · Red-flagged specimens left out by default in every view, count, suggestion number, map and download; one...
- D-572 · 2026-12-23 · current · Port of Entry stays in the search form's Country list: hidden as a place, never in place lists or totals,...
- D-576 · 2026-12-23 · current · If the suggestion counts use too much memory on staging, that part is taken out and the rest of its batch...
- D-577 · 2026-12-23 · current · When images are zoomed a switch "Move: All together | One image" (All together default; Shift-drag a...
- D-593 · 2026-12-23 · current · View images: "All specimens" opens with From = This search; "One per species" keeps opening with From =...
- D-710 · 2026-12-26 · current · A type search that finds nothing says why and gives the next step...
- D-709 · 2026-12-26 · current · The search page has an example for the type specimen of a junior synonym...
- D-708 · 2026-12-26 · current · A search that finds nothing has one Edit search link, in the Searched line...
- D-707 · 2026-12-26 · current · The type search takes a later combination of a name too, and leads to AntCat when AntWeb has no type...
- D-706 · 2026-12-26 · current · An advanced search for an old name that finds nothing says what the name is today, with links...
- D-607 · 2026-12-24 · current · Header search box, order of suggestions: a full name typed exactly comes first ("Formica rufa"), then...
- D-608 · 2026-12-24 · current · Header search box, Enter: when what was typed has exactly one match, Enter opens it directly ("Mystrium...
- D-609 · 2026-12-24 · current · Compare images takes up to 10 species, 10 included; above 10, the chooser. Every kind of entry...
- D-653 · 2026-12-24 · current · The faults found by the final review of the search tools go out in two pull requests. The first...
- D-656 · 2026-12-24 · current · Compare images of a pasted list of specimen codes stays as it is (it shows what View images shows...
- D-685 · 2026-12-24 · current · An administrator's search that takes more than 30 seconds is an open production fault. After the second...
- D-699 · 2026-12-25 · current · View images can show one caste, and the names and places of the Searched line open their pages...
- D-763 · 2026-12-31 · current · An index on specimen.adm1, so the box of place names of Advanced Search is answered from indexes (29 s to 5 s for View images of two countries)...
- D-191 · 2026-11-04 · for later · Map and Compare keep working on the page shown (200) for now; the label says "the 200 specimens on this...
- D-456 · 2026-12-15 · for later · Zoom stage 2, lining images up automatically by the ant's outline, is NOT to be built now: it stays on the...
- D-579 · 2026-12-23 · for later · LATER LIST: a search filter "Identification level" (named species, morphospecies, only to genus, only to...
- D-594 · 2026-12-23 · for later · Later batch, display only: when "One per species" uses all of AntWeb, its line gives both numbers, for...
- D-497 · 2026-12-21 · replaced by D-739 · Remove the old Compare Selected tool ("Overview of all species") from taxon pages; one name: "Compare images".
- D-470 · 2026-12-18 · replaced by D-609 · Every kind of entry (specimen, name, code, place) gets the same tools: list, View images, Map, Download;...
- D-509 · 2026-12-21 · replaced by D-607 · Header box order: a species whose epithet is typed exactly comes before the genus. Still an open question...
- D-750 · 2026-12-30 · replaced by D-749 · A specimen of a regionally curated taxon from an area whose own curated list lacks it is shown and marked "Not on <area>'s curated list"; absence from a list is never a red flag...


### lists (56)

- D-746 · 2026-12-30 · current · AntWeb has taxon inventories and specimen searches; taxon membership, specimen evidence and image source are independent (D-SYS-1)...
- D-093 · 2026-10-27 · current · Introduced and endemic lists hold no synonyms (AW5); worker is used when no caste is chosen (AW17);...
- D-103 · 2026-10-28 · current · A specimen counts at each rank it is identified to, and no further; Species = valid + morphospecies only;...
- D-104 · 2026-10-28 · current · Species / subspecies = valid + morphotaxon only (not indet, unidentifiable, unrecognized). Valid species =...
- D-105 · 2026-10-28 · current · Genera and subfamilies count genus-only specimens (for example Lioponera indet).
- D-108 · 2026-10-28 · current · Names AntCat calls unidentifiable (Formica pratensis nuda, Myrmica bessarabicus) stay off the default...
- D-113 · 2026-10-28 · current · Names AntCat calls unidentifiable stay off default species lists; one notes block "Notes on specimen and...
- D-125 · 2026-10-29 · current · Bioregion lists from AntCat take valid names only, as countries do (Formica had reached the Afrotropical...
- D-134 · 2026-10-30 · current · Genera on any list = valid genera plus morphogenera, with no parenthesised names; a genus name like...
- D-135 · 2026-10-30 · current · Subfamilies on any list = valid subfamilies only.
- D-136 · 2026-10-30 · current · Same rules for places and bioregions, but defaults differ: geolocales and curated projects default to...
- D-137 · 2026-10-30 · current · Status selector choices are valid / validmorpho / all / fossil; the old choices are removed and old links...
- D-139 · 2026-10-30 · current · The images-view header names the status choice; worldants and fossilants have their own status sets.
- D-140 · 2026-10-30 · current · One red-flag rule on every list (SpecimenDb.notRedFlagged); list rows follow the number rules.
- D-157 · 2026-11-02 · current · List design approved (rules in the list design rules note); visitors do not see "Edit Species List"; lists...
- D-161 · 2026-11-02 · current · "Not curated" column: specimens of the genus there whose name is not curated; same number in Valid and...
- D-162 · 2026-11-02 · current · Bolton refresh replaces all AntWiki list rows (none should remain); unmatched rows are listed for Brian.
- D-165 · 2026-11-02 · current · Four views on every list: Valid, Curated (default everywhere; renamed from "Vetted"), All specimen names,...
- D-166 · 2026-11-02 · current · Sources of a name: Specimen, Curated, Literature, AntCat; specimens trump every other source; a genus...
- D-167 · 2026-11-02 · current · Curated morphospecies: any curator may curate and edit any place's list; each change is recorded with...
- D-168 · 2026-11-02 · current · Literature rows come from Bolton's "Distribution:" lines only; trust Bolton over AntWiki; no AntWiki rows...
- D-170 · 2026-11-03 · current · Transparency: a removed name with specimens there stays visible in All specimen names, marked "removed...
- D-171 · 2026-11-03 · current · Approved genus rule: Mesoponera in the Afrotropical and Malagasy bioregions is Xiphopelta (rules of this...
- D-175 · 2026-11-03 · current · Rows added to a list from specimens say "N Specimens" (not "N here").
- D-177 · 2026-11-03 · current · The Fossil ants list shows morphotaxa (option a).
- D-178 · 2026-11-03 · current · Transparency: every name on a list shows its source; a removed name stays visible with who, when and why;...
- D-180 · 2026-11-03 · current · A genus without a parent gets its subfamily row on the list (B78; Fossil ants 15 incertae sedis genera...
- D-181 · 2026-11-03 · current · Wording "N Specimens"; curators cannot add "(indet)" names with the Species List Tool.
- D-182 · 2026-11-04 · current · Before any change to lists, list views or place numbers, read the list design rules and follow them; never...
- D-190 · 2026-11-04 · current · Genus list placeholder rows such as "(dorylinae)" in All specimen names show "N Specimens" in the Species...
- D-193 · 2026-11-04 · current · List notes are folded under an arrow: "Notes on specimen and image counts".
- D-194 · 2026-11-04 · current · A row that is not on the place's list opens its name in the place in All specimen names (the default view...
- D-195 · 2026-11-04 · current · "_indet_" names are filed as "(indet)" at upload; existing ones are renamed.
- D-199 · 2026-11-04 · current · Placeholder genus rows for a subfamily show "N Specimens"; "_indet_" = "(indet)"; "About this list" is...
- D-201 · 2026-11-05 · current · Fossil-only genera appear only in the Fossil view (not in Valid, Curated or All).
- D-202 · 2026-11-05 · current · Fossil-only genera appear only in the Fossil view; rows added from specimens carry no Introduced/Endemic...
- D-211 · 2026-11-06 · current · View Fossil on genus and subfamily lists means genera/subfamilies with fossil species: extinct rows plus...
- D-216 · 2026-11-06 · current · A genus list's Fossil view is a list of genera with fossil species; fossil pages never say "living".
- D-219 · 2026-11-07 · current · Curated names that have AntWeb specimens get a Map link on the list.
- D-222 · 2026-11-07 · current · Fossil view: lists of genera and subfamilies with fossil species.
- D-226 · 2026-11-07 · current · Project lists (Fossil Ants, All AntWeb ants): AntCat proxy genus rows with no species on the list are not...
- D-234 · 2026-11-08 · current · A non-ant without a subfamily is filed under "(family)" (or the higher group given as family), never under...
- D-300 · 2026-11-11 · current · Valid species first, then with morphospecies, on every list; every number is the header of the list it...
- D-309 · 2026-11-12 · current · A genus stays on a list only with a species row or a specimen of it there; red-flagged specimens do not...
- D-348 · 2026-11-20 · current · Place lists hold each state once (Panama doubling fixed); spelling-only states go to their own upload...
- D-365 · 2026-11-24 · current · 515 empty states that ISO does not have were retired; the ISO line is on country pages.
- D-493 · 2026-12-20 · current · A search can be shown as a Species list (choice on the form and in the tool bar). TEST: Comoros + Mayotte:...
- D-523 · 2026-12-22 · current · Ticking does not move the rows; "3 ticked" with "Clear ticks"; "Download this table" for the table,...
- D-552 · 2026-12-23 · current · "Download this table" stays open to visitors.
- D-666 · 2026-12-24 · current · California is closed, no repair. The 733 specimens that California's species list leaves out...
- D-754 · 2026-12-30 · current · A red-flagged specimen alone does not put a taxon on a place's list; a curator's entry or a literature record still does...
- D-767 · 2027-01-01 · current · A valid species may be on a place's list from a source outside a specimen; a morphospecies needs an AntWeb specimen from the place, else it leaves the list (recorded, still recognized)...
- D-759 · 2026-12-31 · current · A curator's entry on a place's list is kept beside a specimen or AntCat record and outlives it (applies D-754)...
- D-752 · 2026-12-30 · for later · For later: a curator retrieves the differences between an inventory and its specimens by clicking a count...
- D-755 · 2026-12-30 · for later · The recognition of a morphospecies belongs to the morphospecies, not to one list entry; three curator actions with three effects; test the removal of the last entry first...
- D-122 · 2026-10-29 · replaced by D-136 · Species lists default to all counted statuses, so the header equals the Species number; the status choice...

### downloads and access (26)

- D-003 · 2026-10-11 · current · A decision on access, security or server operations. Details kept privately.
- D-005 · 2026-10-12 · current · A decision on access, security or server operations. Details kept privately.
- D-010 · 2026-10-16 · current · A decision on access, security or server operations. Details kept privately.
- D-011 · 2026-10-16 · current · A decision on access, security or server operations. Details kept privately.
- D-078 · 2026-10-23 · current · A decision on access, security or server operations. Details kept privately.
- D-129 · 2026-10-29 · current · a curator needed the Pheidole contact sheets plus index, not the image files: the future advanced-search...
- D-279 · 2026-11-10 · current · A collaborator (Maël Doré, Ants of the Nearctic) gets the three-country extract (United States, Canada,...
- D-288 · 2026-11-10 · current · A collaborator extract holds ants only.
- D-297 · 2026-11-11 · current · GBIF and Lens get medium-size image addresses only (static.antweb.org ..._med.jpg) for every image; no...
- D-311 · 2026-11-13 · current · AntCat: no New user form (sign-up is the way in); the developer page and the three Turbo Native routes are...
- D-336 · 2026-11-19 · current · The Daily update page is for administrators only; its JSON stays public.
- D-409 · 2026-12-07 · current · A decision on access, security or server operations. Details kept privately.
- D-448 · 2026-12-14 · current · Fact then: "Download Data" meant three things (a place's species list; a taxon's specimens; a search's...
- D-512 · 2026-12-21 · current · Download of a search open to visitors at its cap (read from "login only if costly").
- D-514 · 2026-12-21 · current · Login only where a page is costly for the server; visitors get the first 200 species on field guides,...
- D-546 · 2026-12-23 · current · Every download of specimen records, from search results and from taxon pages, needs a login: 5,000 records...
- D-547 · 2026-12-23 · current · Opening data to people who are not logged in always needs Brian's yes; "only if costly" was about server...
- D-553 · 2026-12-23 · current · A generated download file can be fetched only by the logged-in user who made it, or an administrator; the...
- D-554 · 2026-12-23 · current · Result pages and upload reports stay open as they are.
- D-557 · 2026-12-23 · current · The login rule also covers cached taxon-by-place lists if they hold specimen records.
- D-559 · 2026-12-23 · current · Remove the "Browse" button and the Anonymous login; end open Anonymous sessions when it goes live; the...
- D-634 · 2026-12-24 · current · The upload line of a specimen: any curator can open it (D-080, D-610), but a curator of another...
- D-635 · 2026-12-24 · current · Upload reports stay public (D-554). The sections a public report can open are checked over several...
- D-549 · 2026-12-23 · for later · The help and downloads pages are out of date; wanted: a dynamic way to generate help (to-do, not a build...
- D-059 · 2026-10-21 · replaced by D-546 · Download guards: genus/species only, 5,000-record cap, admins exempt; search results paged 200 a page,...
- D-065 · 2026-10-21 · replaced by D-546 · Download guards: genus or species only on taxon pages, 5,000-record cap, administrators exempt,...


### API (45)

- D-008 · 2026-10-13 · current · A decision on access, security or server operations. Details kept privately.
- D-026 · 2026-10-18 · current · A decision on access, security or server operations. Details kept privately.
- D-032 · 2026-10-19 · current · Unknown API parameters return 400 with the accepted names and "did you mean"; no aliases. Later: explicit...
- D-042 · 2026-10-20 · current · API access plan: Brian does NOT want free bulk downloads; free keys in exchange for registration and...
- D-054 · 2026-10-20 · current · Free API keys as the exchange (name, institution, purpose, terms: cite, no bulk copying); limits per key...
- D-055 · 2026-10-20 · current · The API call for unimaged taxa follows the rule: imaged only with an image of the ant, labels never count.
- D-087 · 2026-10-26 · current · Anonymous callers get at most a few heavy API requests at once (logged-in exempt); radius search is in km...
- D-132 · 2026-10-29 · current · API replies carry the licence CC BY 4.0.
- D-151 · 2026-10-30 · current · AntCat: the history-item API adds relational fields; protonym delete is editor-only; a fresh setup creates...
- D-158 · 2026-11-02 · current · Closed-API wording: "closed while we add free registered API keys".
- D-220 · 2026-11-07 · current · API keys: issued automatically, with a registrations list Brian views (who, when, purpose, activity);...
- D-221 · 2026-11-07 · current · AntCat data licence CC BY 4.0; no AntCat grace period (keys enforced from go-live); a very small no-key...
- D-233 · 2026-11-08 · current · A decision on access, security or server operations. Details kept privately.
- D-236 · 2026-11-08 · current · /v3.1/ front door is JSON: status closed, documentation, terms, terms of use, guide for programs...
- D-238 · 2026-11-08 · current · Drafted, to confirm: /v4/ with keys and limits (429/401), no-key 1,250 records/day, UTC days, 429 for key...
- D-240 · 2026-11-09 · current · A decision on access, security or server operations. Details kept privately.
- D-250 · 2026-11-09 · current · A decision on access, security or server operations. Details kept privately.
- D-251 · 2026-11-09 · current · No-key daily records 1,250; API days reset at midnight UTC.
- D-254 · 2026-11-09 · current · v3.1 ends when v4 opens (410 signpost); AntCat /v1 stays (its only API; keys are added to it).
- D-255 · 2026-11-09 · current · API page and llms.txt wording as revised by Brian: CC BY 4.0, no "bulk access", collectionCode no longer...
- D-256 · 2026-11-09 · current · A decision on access, security or server operations. Details kept privately.
- D-258 · 2026-11-09 · current · Registration pages (apiKey.do, apiKeyConfirm.do) stay closed until switched on; admin list apiKeys.do.
- D-260 · 2026-11-09 · current · When v4 opens, v3.1 ends; no period in which v3.1 still answers data (410 signpost); AntCat /v1 stays and...
- D-261 · 2026-11-09 · current · v4 without a key: 25 records an answer, 1,250 a day per address; free key 500 an answer, 50,000 a day;...
- D-263 · 2026-11-10 · current · What must be reproducible through the API is the country search (United States, Canada, Mexico), not the...
- D-295 · 2026-11-10 · current · Country search: every ant specimen whose country in AntWeb is that country; an island that is its own...
- D-308 · 2026-11-12 · current · API v4 is open on production; v3.1 data routes answer 410; registration for free keys is open; v4 is ants...
- D-310 · 2026-11-13 · current · Free keys keep total=true counted to the end; watch the API keys page for abuse (revoke, or keep unlimited...
- D-313 · 2026-11-13 · current · A non-ant specimenCode under the ants-only default gets a familiesNote in metaData.
- D-320 · 2026-11-16 · current · /v4/images gives photographer and uploader (with ids and links) and static image addresses (a colleague,...
- D-329 · 2026-11-18 · current · API /specimens and /geoSpecimens (and v4) give lifeStageAnts and mixedLifeStage for specimens whose life...
- D-343 · 2026-11-19 · current · Noted as fact that day: AntWeb API v3.1 has ended; valid states are read from the country pages or the...
- D-389 · 2026-12-05 · current · A decision on access, security or server operations. Details kept privately.
- D-397 · 2026-12-05 · current · A decision on access, security or server operations. Details kept privately.
- D-422 · 2026-12-07 · current · A decision on access, security or server operations. Details kept privately.
- D-426 · 2026-12-07 · current · A decision on access, security or server operations. Details kept privately.
- D-583 · 2026-12-23 · current · The API needs a free key, in one step and not in stages: a request without a key gets no data, only the...
- D-595 · 2026-12-23 · current · API lists of names: "(indet)" names, placeholders and unidentifiable or unrecognized names are left out by...
- D-596 · 2026-12-23 · current · The API documentation distinguishes throughout between the number of names and the number of distinct...
- D-597 · 2026-12-23 · current · The API list change is approved with his wording: "allNames=true" keeps the previous name-selection...
- D-605 · 2026-12-24 · current · API v3.1 ended on 12 November 2026 (D-308) and is not reopened; it needs no new retirement date. On 24...
- D-606 · 2026-12-24 · current · The API page is corrected now, in #530 (class 1): the title no longer says "AntWeb API Version 3.1";...
- D-598 · 2026-12-23 · for later · The four list endpoints that report only the number of names in the response get a full total in a...
- D-408 · 2026-12-06 · replaced by D-583 · Observed: the v4 API lets an anonymous caller make about 5 specimen requests in a row (then 429), 25...
- D-555 · 2026-12-23 · replaced by D-583 · Change nothing on the API yet; he wants usage from the logs and a staged proposal for requiring a free...


### uploads (78)

- D-773 · 2027-01-01 · current · The daily update warns when a CAS specimen collected in the last five years has no latitude or longitude: a yellow step that names the collections, and one email per new list...
- D-771 · 2027-01-01 · current · Distribution outliers start with the extreme records: the list and the yellow map marks show records beyond 5,000 km, then 4,000; species on the Introduced ants list are left out...
- D-768 · 2027-01-01 · current · On the staging server the upload copies, its copies of the AntCat files included, are kept 7 days; the archive kept for good (D-636) is production's...
- D-742 · 2026-12-29 · current · A date of 1905 that a curator has checked and found right is marked "Checked, right" and not listed again unless the date changes (revises D-690)...
- D-735 · 2026-12-28 · current · Public upload reports stay as they are; one change: the section of damaged text shows the damaged place, not the whole value.
- D-019 · 2026-10-18 · current · Upload email goes to both the uploader and the "upload as" curator when they differ; not for CAS (group...
- D-020 · 2026-10-18 · current · Curate page: delete Orphan Manager, Type Status Manager, the Countries and Bioregions lists, the Curious...
- D-024 · 2026-10-18 · current · Keep and test the online Species List Tool ("Edit Species List" on country pages); remove...
- D-036 · 2026-10-20 · current · Name update rule: a specimen filed under a valid name never moves, except back to its uploaded name when...
- D-038 · 2026-10-20 · current · Upload reports give the same reason and citation as the Name update report; uploads keep a shared name as...
- D-039 · 2026-10-20 · current · Curate page has three groups (Your account / Your uploads / Names and checks); "Name update report",...
- D-040 · 2026-10-20 · current · A decision on access, security or server operations. Details kept privately.
- D-070 · 2026-10-22 · current · Group pages show today's numbers recounted nightly, last upload date separate (Q13); Description Edits...
- D-075 · 2026-10-22 · current · Group pages show today's numbers, recounted in the daily update; last upload date apart; orphaned images...
- D-076 · 2026-10-23 · current · Quotes in locality and collection codes become "-" and are listed in the upload report.
- D-079 · 2026-10-24 · current · Numbers page (statsPage): Q7 counts ants only; Q8 groups Totals are distinct over all groups; Q9 orphaned...
- D-080 · 2026-10-24 · current · Any curator can see one line of an upload file of any group's specimen upload; Worldants and species-list...
- D-083 · 2026-10-24 · current · Orphaned images (305 codes, 1,142 images): lists with photo links go to the owning groups (EcoFoG, CAS,...
- D-110 · 2026-10-28 · current · Upload: the uploaded name is kept when AntCat's valid name is not in AntWeb (own report section); a blank...
- D-116 · 2026-10-29 · current · Curators are not emailed for each small mistake: the upload corrects such lines itself and lists them in...
- D-117 · 2026-10-29 · current · Add an uploader: the admin edits and sends the welcome email from the page (from [address], reply-to and...
- D-118 · 2026-10-29 · current · New specimen upload report accepted: tool-page look, summary box, grouped sections Not loaded / Corrected...
- D-144 · 2026-10-30 · current · Indet tool and upload: "<Genus> sp." and "sp" (any case) are indet; morphospecies such as "sp 1" or "sp....
- D-146 · 2026-10-30 · current · "Upload as" works only for real curators; an upload file that cannot be read to the end is rolled back.
- D-159 · 2026-11-02 · current · Upload report order: name changes first; other collections' duplicate codes at the bottom as "Already in...
- D-169 · 2026-11-03 · current · Specimens of morphospecies and indets in a genus that AntCat makes a junior synonym of one valid genus...
- D-176 · 2026-11-03 · current · Upload report: "Country is missing" lists its specimen codes; a genus outside its native region folds its...
- D-187 · 2026-11-04 · current · Upload report: no colour bars; a red count means something to fix, gray means a note; counts are in...
- D-200 · 2026-11-05 · current · Non-ants in uploads are welcome but never filed as ants: refused when Formicidae/no family with a...
- D-205 · 2026-11-05 · current · Utah data: a curator re-uploads himself on production; Brian sends him the heads-up email.
- D-206 · 2026-11-05 · current · A decision on access, security or server operations. Details kept privately.
- D-209 · 2026-11-05 · current · Non-ants in uploads are welcome but never filed as ants; refused: an ant line with a non-ant subfamily or...
- D-225 · 2026-11-07 · current · Upload summary counts in specimens.
- D-227 · 2026-11-07 · current · New upload flag "Species column holds a genus name", raised only when AntCat does not know the...
- D-242 · 2026-11-09 · current · The job status page is named "Uploads and data jobs" everywhere; "Your uploads" has a Curate link; Server...
- D-244 · 2026-11-09 · current · CAS geography fixes go into TaxonWorks: Claude provides the data (specimen, coordinates, derived adm1), a...
- D-245 · 2026-11-09 · current · During a long daily update, specimen uploads queue and start right after; image uploads are not held.
- D-264 · 2026-11-10 · current · No country but coordinates: the country is derived from the coordinates (marked as derived). Coordinates...
- D-267 · 2026-11-10 · current · The Academy's TaxonWorks project keeps Country, adm1, adm2 and BiogeographicRegion as predicates on the...
- D-268 · 2026-11-10 · current · TaxonWorks gets predicates Country, adm1, BiogeographicRegion on the collecting event (not the geographic...
- D-274 · 2026-11-10 · current · A point more than 1 km (or the stated error) outside its stated country, or in the water, is flagged in...
- D-282 · 2026-11-10 · current · A specimen with coordinates but no country: derive the country; coordinates in conflict with the stated...
- D-286 · 2026-11-10 · current · Upload accepts the same country spelling variants (capitals, accents, blanks).
- D-327 · 2026-11-18 · current · State bounding boxes that wrongly flag specimens in upload reports are corrected from shapes (Betsiboka,...
- D-337 · 2026-11-19 · current · The upload stores the valid state for an old state name or another spelling ("Nimba County" -> Nimba,...
- D-352 · 2026-11-21 · current · Upload report: a country or adm1 AntWeb recognizes under another name or spelling goes in its own group...
- D-357 · 2026-11-21 · current · TaxonWorks: once AntWeb's adm1 names are done, Claude prepares an Excel sheet of CAS adm1 values that...
- D-364 · 2026-11-24 · current · AntWeb's check of AntCat names is the upload report section "Recognized invalid species"; weekly AntCat to...
- D-376 · 2026-11-25 · current · Uploads that are not UTF-8 are refused (since 2026-10-28); accents damaged before the upload get their own...
- D-377 · 2026-11-27 · current · Curators are told at upload: damaged accents (with the file's own column names) and place problems...
- D-382 · 2026-11-30 · current · Red-flag curation view: list, filter, download (curators see their group, administrators all); fixes are...
- D-398 · 2026-12-06 · current · Upload: another name of an adm2 resolves to the adm2; a unit written in the Adm1 column is stored as the...
- D-424 · 2026-12-07 · current · Upload group page opened while the curators list is still loading after a restart shows "None" and keeps a...
- D-467 · 2026-12-17 · current · Outlier answers are by place (one answer for a species at a locality); show only records beyond 1,000 km...
- D-473 · 2026-12-18 · current · Requests to an upload group ask only for changes known to be correct, each with the correct value and its...
- D-501 · 2026-12-21 · current · CAS type data is fixed in TaxonWorks, never only in AntWeb (the daily CAS upload overwrites it); other...
- D-502 · 2026-12-21 · current · A specimen code belongs to one upload group; the same code under two groups is refused at upload as a...
- D-580 · 2026-12-23 · current · The curators' page "Possible distribution outliers" (outliers, part 2) is merged, after he saw the...
- D-592 · 2026-12-23 · current · The outliers list is useful, but nothing is sent to a working group yet: he reviews the list himself...
- D-610 · 2026-12-24 · current · Upload files: any curator can see the upload line behind a specimen, for any group (D-080). Whole...
- D-637 · 2026-12-24 · current · The DNANotes field is shown to the public. The upload reads it into "DNA extraction notes", which...
- D-661 · 2026-12-24 · current · A caste text "Female" is never turned into worker or queen by a rule. The request to the TaxonWorks...
- D-673 · 2026-12-24 · current · The old type labels go live the same night on the two conditions of D-665. The staging update...
- D-678 · 2026-12-24 · current · The TaxonWorks export is compared column by column with what AntWeb reads: columns left out on...
- D-683 · 2026-12-24 · current · AntWeb is to have, from TaxonWorks: otherCatalogNumbers (highest priority; several identifiers, searchable,...
- D-684 · 2026-12-24 · current · The warnings about the TaxonWorks export are approved, at different levels: a required column missing stops...
- D-688 · 2026-12-24 · current · The upload line of the 34,875 Field Museum specimens of the upload of 1 November 2018 is lowered by one,...
- D-690 · 2026-12-25 · current · An upload report warns about dates of 1905 that a spreadsheet may have made from a year alone...
- D-693 · 2026-12-25 · current · When a name stands for more than one species and the file gives no author, the uploader chooses which one is...
- D-694 · 2026-12-25 · current · No new Field Museum records are taken from GBIF; work on museum data goes to the South African Museum (Iziko)...
- D-695 · 2026-12-25 · current · Go for production for the 894 specimens under 68 names of the dry run of 24 December 16:20, and for...
- D-696 · 2026-12-25 · current · The place of specimen MEM201285 is corrected on AntWeb (Michoacán, Mexico, not Michigan), and its owner gets a list...
- D-697 · 2026-12-25 · current · Go for production for the second list of names: 11 names, 43 specimens, after the 894, with its own...
- D-703 · 2026-12-26 · current · The Mississippi Entomological Museum has one upload group, number 8; group 84 is deleted...
- D-701 · 2026-12-26 · current · A new file of a curator is loaded on the live site before he is asked for corrections...
- D-700 · 2026-12-26 · current · A hybrid keeps the name the curator wrote and counts for its genus, never as a species...
- D-698 · 2026-12-25 · current · Quotation marks inside an uploaded text are stored as the curator wrote them...
- D-581 · 2026-12-23 · replaced by D-592 · A message to a working group about the outliers list may be drafted, but he addresses and sends it, and...


### design (104)

- D-770 · 2027-01-01 · current · The column header "Type specimen records" of a search's species list stands on two lines, so the column is narrower; the words stay...
- D-753 · 2026-12-30 · current · The words for missing coordinates, specimens and images: "georeferenced specimens" for a taxon or inventory, "specimens without coordinates" for records, "map point" only for a point on a map...
- D-751 · 2026-12-30 · current · Headings and words of inventories and searches: "All names" on inventories, "All specimen names" on searches, "Imaged specimens (this search)"...
- D-745 · 2026-12-29 · current · Curator and administrator tools are behind two switches only, Edit page and Pick images; Delete, Edit Species List and administrative notes are shown with Edit page, permissions unchanged...
- D-744 · 2026-12-29 · current · No pie charts: the lists of places show bars of their table, as the place pages do...
- D-743 · 2026-12-29 · current · "See something amiss? Let us know." opens the feedback form on every page; the report is kept on AntWeb with the upload group of its record and the curator who got the old email is told automatically...
- D-722 · 2026-12-27 · current · The home page fills the window at every width; the text keeps its column; photos of the day are files of the site.
- D-726 · 2026-12-27 · current · Place pages: no "(the number opens it)"; one line says that a number opens its list.
- D-727 · 2026-12-27 · current · Words of museum and place pages: they describe the collection; counts are holdings recorded in AntWeb.
- D-723 · 2026-12-27 · current · Header of the Images pages: tools, counts, then the controls in one row (Names, Caste, Shot, Fourth image).
- D-705 · 2026-12-26 · current · A historical type label is shown in two rows: Type status (Not type material or Requires review)...
- D-013 · 2026-10-17 · current · The page editor is TinyMCE 8 on all curator edit forms, one editor and one save path everywhere text is...
- D-014 · 2026-10-17 · current · Any curator may edit page text (no extra restriction); settings stay with assigned curators and admins....
- D-016 · 2026-10-17 · current · Pages are responsive (the old separate mobile layout is removed); HOL links removed; AntShare removed; Ant...
- D-018 · 2026-10-17 · current · Previous determinations are shown on specimen pages (filled by the TaxonWorks upload).
- D-029 · 2026-10-19 · current · Home page links: first amber and underlined, then (10-20, after users said it looked like an error) white...
- D-030 · 2026-10-19 · current · Curator-added list entries whose name is temporarily missing (a morphospecies with no specimens at that...
- D-033 · 2026-10-20 · current · Duplicate specimen codes held by another group are expected (other institutions keep them); a per-group...
- D-035 · 2026-10-20 · current · Home links white and underlined, button white outline (amber and yellow looked like an error to users).
- D-056 · 2026-10-20 · current · Admin control labels on place pages: "Update statistics", "Update specimen map", "Clear cached map";...
- D-057 · 2026-10-20 · current · The group edit form is to be reworked in plain labels; short name = AntCat institution code where one...
- D-061 · 2026-10-21 · current · Login page under Places and projects: admins see "Not needed: administrators can edit every project and...
- D-074 · 2026-10-22 · current · Home and statistics pages count ants only.
- D-091 · 2026-10-27 · current · Admin "Subtaxon total" reads "Total of the <column> column: N ... (administrators only; ...)", with the *...
- D-097 · 2026-10-27 · current · With no caste chosen, the worker is shown.
- D-098 · 2026-10-27 · current · Habitat, microhabitat and method summaries count collection events; a specimen without a collection code...
- D-101 · 2026-10-28 · current · List notes: one block titled "Notes on specimen and image counts" in Brian's wording; it says "the <place>...
- D-106 · 2026-10-28 · current · Genus list row without species: "No species, N specimens identified to genus only". Species list line: "N...
- D-107 · 2026-10-28 · current · One form for genus-only names: "Pheidole (indet)" (sorts first); a typed "indet" in uploads becomes "(indet)".
- D-114 · 2026-10-28 · current · Genus-only names are written "<Genus> (indet)".
- D-120 · 2026-10-29 · current · Curator view of public pages (step 6): curators see what the public sees by default; a toggle shows...
- D-123 · 2026-10-29 · current · The label is "Species / subspecies / morphospecies" on all place pages.
- D-128 · 2026-10-29 · current · "indet" in the subspecies column is dropped (Gnamptogenys striatula-complex indet becomes Gnamptogenys...
- D-130 · 2026-10-29 · current · Blank-name cleanups are safe by design: one preview night, then deletes (etc/cleanup.properties).
- D-133 · 2026-10-30 · current · Every curator can edit Notes on taxon, homonym and specimen pages.
- D-138 · 2026-10-30 · current · "Extant and fossil" wording appears only when the place has fossil subfamilies; subfamily lists offer one...
- D-145 · 2026-10-30 · current · No random collection codes are made; stored random codes ("tc" + number) stay until a one-time cleanup...
- D-148 · 2026-10-30 · current · An AntCat change alert compares each worldants import with the previous one.
- D-152 · 2026-10-30 · current · The CAS red-flag genus/region list (31 pairs) is deferred.
- D-153 · 2026-10-30 · current · a curator fixes his own subspecies and date issues.
- D-174 · 2026-11-03 · current · Upload report links say what they open ("specimen codes", "open in Advanced Search").
- D-196 · 2026-11-04 · current · Species List Tool: subfamily links show ant subfamilies only (not Acridinae, Apinae, Mantinae).
- D-210 · 2026-11-05 · current · Species List Tool works with Advanced Search and takes ant subfamilies only.
- D-212 · 2026-11-06 · current · Statistics page Valid Fossil row (Museum Data and Global Data): columns "Subfamilies with fossil species"...
- D-223 · 2026-11-07 · current · User-facing text says "daily update", never "nightly" (AntWeb is global).
- D-229 · 2026-11-07 · current · A daily update page (dailyUpdate.do, JSON form, banner, email) shows each day's run; requires login.
- D-232 · 2026-11-07 · current · The 05:00 run is the "daily update", never "nightly".
- D-235 · 2026-11-08 · current · A non-ant specimen page shows its family placeholder as Subfamily and "Not an ant".
- D-239 · 2026-11-08 · current · Imaging progress page (imagingProgress.do) linked from home and the statistics page (drafted).
- D-252 · 2026-11-09 · current · Red-flagged specimens: their photos are out of every image count; pages that show photos and the...
- D-257 · 2026-11-09 · current · The statistics page counts again after "Update statistics" on a bioregion or museum.
- D-276 · 2026-11-10 · current · Do not write inferences as facts in notes to collaborators (drop "it looks as if it was cut short on our...
- D-283 · 2026-11-10 · current · Notes and extracts for collaborators state facts and the definition, no inferences; never call a bioregion...
- D-287 · 2026-11-10 · current · Coordinates check tolerance is 1 km (or the specimen's stated error), not 10 km: a point in the water must...
- D-292 · 2026-11-10 · current · "Update statistics" on a place also recounts its Subfamilies, Genera, Species numbers.
- D-301 · 2026-11-11 · current · The Daily update page is an admin report, linked first in the admins' Reports and on the Technical page;...
- D-304 · 2026-11-11 · current · Fossil pages never say "living".
- D-305 · 2026-11-12 · current · Owned by = the owning institution (decides the museum page); Located at = the collection where the...
- D-316 · 2026-11-14 · current · Data extract admin page (dataExtract.do): ants only; the two valid country names with a comma are taken...
- D-322 · 2026-11-18 · current · a researcher's error list is handled in stages: stage 1 the CAS fixes in a doc for a CAS curator (caste...
- D-326 · 2026-11-18 · current · a CAS curator can fix any image (any collection), but specimen/caste data only for CAS.
- D-330 · 2026-11-18 · current · Daily update has a "Box check" step listing states whose stored box flags at least 10 and 20% of their own...
- D-332 · 2026-11-18 · current · Log Manager links the Antweb Info Log. Query Manager has "possibleDuplicateSpecimenCodes" (codes equal...
- D-333 · 2026-11-18 · current · The "Museums populated" line says "N specimens changed museum"; a specimen's museum comes from ownedBy,...
- D-353 · 2026-11-21 · current · The word on the site is "adm1", not "State".
- D-359 · 2026-11-21 · current · "adm1", not "State".
- D-373 · 2026-11-25 · current · Notes to curators are written as: what AntWeb uses, what their file has, where the data goes; no foreign...
- D-383 · 2026-11-30 · current · A group short name is required for every group; groups without one are listed on the groups page.
- D-391 · 2026-12-05 · current · On bioregionCountryList.do, a country's variants are labelled "other names of the country:", so they are...
- D-395 · 2026-12-05 · current · Every page carries og:site_name "AntWeb" and og:type "website" (for Wikipedia's Citoid).
- D-406 · 2026-12-06 · current · The phrase is "bounding box"; the bounding box email is in plain words and sent once per list of places.
- D-412 · 2026-12-07 · current · Slow species pages were Brian's objective 1: species pages load specimens in batches (500 codes a query);...
- D-413 · 2026-12-07 · current · "Cite this page" must take clicks on desktop; the citation uses the taxon's own address (taxon.getUrl()),...
- D-414 · 2026-12-07 · current · a designer's header and footer redesign (#440: search in the black header, footer with link columns and...
- D-431 · 2026-12-08 · current · Dates are shown without the database's time part; the specimen page's Type row shows only for a type....
- D-432 · 2026-12-08 · current · Brian noticed three faults on the new header and footer: (1) a thin white vertical line by the "AntWeb"...
- D-434 · 2026-12-08 · current · Review's proposed design rules (not confirmed as Brian's in this note): nothing wider than the phone...
- D-435 · 2026-12-08 · current · Standing findings (Claude's): raw database timestamps on species, list and specimen pages; specimen page...
- D-436 · 2026-12-08 · current · Footer option A (fat footer, every link an existing page); image-use rules: link in the footer, text on...
- D-437 · 2026-12-08 · current · "Favorite images".
- D-441 · 2026-12-09 · current · Specimen, collection and locality pages hide rows without a value behind "Show N empty fields" (#454,...
- D-442 · 2026-12-09 · current · The site is written "AntWeb" in tab titles, headings, page text, emails and tooltips.
- D-443 · 2026-12-09 · current · "AntWeb" (never "Antweb"); "All AntWeb" for the default view.
- D-464 · 2026-12-17 · current · Distribution outliers: the country plays no part; a record far from the species' other records is...
- D-465 · 2026-12-17 · current · Administrators get one list of all flagged records with filters and a download; curators the same for...
- D-498 · 2026-12-21 · current · Header search box: bioregions are added; museums and projects stay out (they have menus).
- D-513 · 2026-12-21 · current · Drop the link to the Bolton catalogue.
- D-515 · 2026-12-21 · current · AntCat's terms "Protonym" and "Current valid name"; never invented wording such as "filed under".
- D-532 · 2026-12-22 · current · Feedback list shows people's names, not login ids, with the view and layout; Curate page sections in...
- D-533 · 2026-12-22 · current · "3 ticked names: A, B, C" in the Searched line; "localities"; tool names the same on every page ("View...
- D-536 · 2026-12-23 · current · "Restart server now" is the last item of Administrator functions.
- D-538 · 2026-12-23 · current · Feedback needs managing: a red dot for new answers, a click to mark one dealt with, Claude reviews daily;...
- D-540 · 2026-12-23 · current · Home page lower section is too boxy and has too much text: simplify (#519).
- D-543 · 2026-12-23 · current · The mission sentence goes back on the home page.
- D-548 · 2026-12-23 · current · The login page reached from Download says in one sentence why a login is needed.
- D-550 · 2026-12-23 · current · Outliers part 2 (#516): fix its four faults; first test is the Nearctic ants working group: a way to send...
- D-558 · 2026-12-23 · current · The API's specimen total is checked against the home page's (918,746 on 23 Dec).
- D-591 · 2026-12-23 · current · The Curate page has one link for distribution outliers, "Possible distribution outliers". Administrators...
- D-602 · 2026-12-24 · current · The layout fault on genus and subfamily pages (head image and small map dropped below the text on...
- D-691 · 2026-12-25 · current · Genus, subfamily and family pages show head, profile and dorsal side by side, as species pages do...
- D-760 · 2026-12-31 · current · "Research Collections" throughout, never "Project Collections"; a shorter introduction of the Museums page...
- D-764 · 2027-01-01 · current · The lists of places fit a phone: a wide table scrolls in its own box, the page is never wider than the screen; the Museums heading is "Kinds of Collections"...
- D-655 · 2026-12-24 · for later · The enlarged map of a genus page uses the same rule as the map of a search: where species share a...
- D-468 · 2026-12-17 · replaced by D-743 · No separate "Report this record" link: the "See something amiss" link is enough, but its text carries the...


### releases (19)

- D-204 · 2026-11-05 · current · The release gate is enforced by GitHub after a week of clean runs.
- D-214 · 2026-11-06 · current · Release 9.3.0 is held until the home page numbers (#327) go out.
- D-228 · 2026-11-07 · current · Drafts for Brian (release notes, announcements) go in an editable Claude Doc; announcement posted with...
- D-321 · 2026-11-17 · current · The release gate is a required GitHub check on master (admins can bypass).
- D-334 · 2026-11-19 · current · AntCat: GitHub requires the release gate on master.
- D-351 · 2026-11-20 · current · No release notes until the whole round of place updates is done, about two weeks; the road map doc's Step...
- D-362 · 2026-11-24 · current · The release gate opens inside 04:45 to 08:15 once today's daily update has ended.
- D-428 · 2026-12-07 · current · No release until the list is finished.
- D-463 · 2026-12-16 · current · 9.6.0 is released when all its tasks are done; do not ask before.
- D-544 · 2026-12-23 · current · Merge rule by class (1 display, 2 results, 3 data and permissions with his yes after a plain-words sheet);...
- D-582 · 2026-12-23 · current · Three more releases, then no new review round before the counts are right; then one review with the wider...
- D-651 · 2026-12-24 · current · The types change (branch fix/types-one-rule, pull request #532) is merged on 25 December 2026. This...
- D-672 · 2026-12-24 · current · Code of the daily update may be merged after a clean run of staging's daily update that Claude...
- D-692 · 2026-12-25 · current · Pull request 538 (the memory fix) was merged before its full test run had ended. One case, not a new rule...
- D-724 · 2026-12-27 · current · One page added to the list of expected pages, as the only correction after a full run, needs a short rerun only.
- D-711 · 2026-12-26 · current · When a correction after a full test run changes only test files, only the failed and the...
- D-713 · 2026-12-26 · current · 23 slow tests of uploads, recounts and outlier answers are left out of a pull request's full...
- D-757 · 2026-12-31 · current · A daily update or names import started by hand on staging counts as the staging update of a pull request that changes daily-update code...
- D-570 · 2026-12-23 · for later · No new features until the new search tools are right: finish agreed work; audit pages since #483 against...


### how we work (84)

- D-741 · 2026-12-29 · current · The code review of a pull request may be sent at full price, at once, when a change already waits on staging; the half-price queue stays the default...
- D-001 · 2026-10-11 · current · A decision on access, security or server operations. Details kept privately.
- D-002 · 2026-10-11 · current · A decision on access, security or server operations. Details kept privately.
- D-004 · 2026-10-12 · current · AntCat has no active maintainers; AntCat work is done in-house like AntWeb.
- D-006 · 2026-10-13 · current · AntCat pipeline scripts (TaxonWorks sync, Bolton comparison) are never added to...
- D-007 · 2026-10-13 · current · AntCat taxon browser colours: unavailable misspellings brown (#8a5a00) with a legend entry and no label;...
- D-009 · 2026-10-16 · current · No user emails in the middle of a burst of changes; wait about a week. Before any group email Claude shows...
- D-015 · 2026-10-17 · current · Rules: any improvement on one site is evaluated for the other; every fix adds a test to the pre-deploy run...
- D-022 · 2026-10-18 · current · While Brian Fisher is away Claude keeps working: it merges documentation and test-only changes itself;...
- D-027 · 2026-10-18 · current · A decision on access, security or server operations. Details kept privately.
- D-028 · 2026-10-18 · current · Claude's standing job is to find out what every piece of AntWeb, then AntCat, does (every page, link,...
- D-031 · 2026-10-19 · current · Dates are shown in Pacific time.
- D-043 · 2026-10-20 · current · Method adopted from it: every number shown has a recount and an invariant in the count check; invariants...
- D-058 · 2026-10-20 · current · Every number shown on the site is validated by a test and explains itself on the page.
- D-077 · 2026-10-23 · current · A decision on access, security or server operations. Details kept privately.
- D-081 · 2026-10-24 · current · TaxonWorks upload waits at most 30 minutes for an archive built after the request; if an older archive is...
- D-082 · 2026-10-24 · current · Rule: before any change touching a server path, mount, key or big table, check it on production read-only...
- D-084 · 2026-10-25 · current · The restart after the nightly run stays off (nightlyRestart off); heap use does not climb from night to night.
- D-085 · 2026-10-25 · current · A decision on access, security or server operations. Details kept privately.
- D-088 · 2026-10-27 · current · Principle: AntWeb exists to help people identify what they found: a user picks a place and gets tools to...
- D-099 · 2026-10-27 · current · One definition carried to every place.
- D-119 · 2026-10-29 · current · Claude reviews run once per merge candidate, not per push; audits pause at a $10 reserve.
- D-131 · 2026-10-29 · current · Rule: read the review before every merge.
- D-150 · 2026-10-30 · current · Claude reviews and audits use the Batch API; reviews run only with the full-e2e label or by hand.
- D-179 · 2026-11-03 · current · The same day anything changes on an AntCat server from this project, add a dated entry to...
- D-188 · 2026-11-04 · current · Nightly jobs count as tested by the morning nightly-log test.
- D-189 · 2026-11-04 · current · Backlog idea: species distribution outliers (a specimen far outside the species' known range) proposed for...
- D-213 · 2026-11-06 · current · Merge allowed with a dated list of known failures (max 7 days per entry).
- D-230 · 2026-11-07 · current · Step 6 order: API keys; imaging progress; search tools (a curator Pheidole heads); bioregion from...
- D-237 · 2026-11-08 · current · Helpers are used when credits are spare.
- D-246 · 2026-11-09 · current · Merges wait until the daily update has ended (gate reads the daily update status, not only the clock).
- D-247 · 2026-11-09 · current · After a week of step times, revisit the longest daily update steps.
- D-253 · 2026-11-09 · current · AntCat releases are done like AntWeb's.
- D-293 · 2026-11-10 · current · Read every "Should fix" item of the automatic review before a merge, whatever the gate says; do not ask...
- D-296 · 2026-11-11 · current · The daily update is changed stage by stage.
- D-315 · 2026-11-14 · current · Coordination board between the chats: each chat reads it at the start of each turn and before any staging...
- D-319 · 2026-11-16 · current · Emails to curators: short, what is wrong and what to do; plain "Galapagos" (no accent). One batch PR per...
- D-323 · 2026-11-18 · current · Brian asked to merge the same night: daily-update code may be checked by an admin-started full run on...
- D-325 · 2026-11-18 · current · Page speed: keep the 4 s limit in the production speed check.
- D-368 · 2026-11-25 · current · A decision on access, security or server operations. Details kept privately.
- D-380 · 2026-11-28 · current · An automatic review that keeps finding smaller edge cases is stopped when two reviews ask for opposite...
- D-387 · 2026-12-05 · current · Brian agreed to items 1-4 of CAS IT's development-process email: test-first gate check, standing rule,...
- D-388 · 2026-12-05 · current · The only escape from the test-first check is a comment from Brian's account "Test-first: exempt (Brian...
- D-390 · 2026-12-05 · current · A decision on access, security or server operations. Details kept privately.
- D-401 · 2026-12-06 · current · Standing rules for the test-first check: a docs-only or tests-only PR passes; a Dependabot PR that changes...
- D-407 · 2026-12-06 · current · A decision on access, security or server operations. Details kept privately.
- D-410 · 2026-12-07 · current · A decision on access, security or server operations. Details kept privately.
- D-411 · 2026-12-07 · current · The automatic review does not converge: merge on "No blocking issues" once the should-fix points are fixed...
- D-420 · 2026-12-07 · current · Places must close today; from 12-08 the work is user-facing needs for ant research.
- D-421 · 2026-12-07 · current · Emails held for a quiet week: a CAS curator (UK change live), a designer, a curator, FMNH (Kalimantan Utara).
- D-423 · 2026-12-07 · current · AntCat's types work reads the AntWeb specimen dump as unquoted TSV (no quote handling); the dump has 58...
- D-427 · 2026-12-07 · current · Plan for user-facing review: screenshots of main page types at laptop and phone width, every screenshot...
- D-433 · 2026-12-08 · current · Correction recorded: the "cut-off numbers" on phone lists in that review were made by the screenshot tool...
- D-438 · 2026-12-08 · current · Design changes that users see go to Brian first; both sites deploy on merge; no deploy blocks.
- D-469 · 2026-12-17 · current · Everything he is given to run or paste somewhere else, whose result has to come back, is labelled with the...
- D-485 · 2026-12-19 · current · User testing (a CAS curator, the Madagascar team) only once the whole set is live and polished; Claude...
- D-486 · 2026-12-20 · current · The review team is used for every new design; in time the whole site is redone with it.
- D-487 · 2026-12-20 · current · Persona review planned (not run on 20 Dec): seven personas, read-only, scenarios from the search-and-tools...
- D-537 · 2026-12-23 · current · Do not stop for a small question: keep going.
- D-541 · 2026-12-23 · current · Brian looks at changes on production, not on staging.
- D-560 · 2026-12-23 · current · Anything he has to run, read or decide is in the chat itself, never a pointer to a project note.
- D-564 · 2026-12-23 · current · Settled definitions are fixed: one file with dates; helpers read it first; the gate names the definitions;...
- D-573 · 2026-12-23 · current · Overview of all species stays; Curate sections and links alphabetical with Restart last; no Bolton link...
- D-574 · 2026-12-23 · current · Before asking him a question, look for the answer in the record of his decisions. If it is there, follow...
- D-575 · 2026-12-23 · current · A report on a release is kept to three parts: what is live, what is wrong, what is needed from him. It is...
- D-586 · 2026-12-23 · current · When a part of a batch is live and checked on production, it is reported in one line.
- D-601 · 2026-12-23 · current · The record of his decisions is kept on GitHub in two files: docs/definitions.md (what each number, label...
- D-612 · 2026-12-24 · current · The four lines about the decision record (D-601) are now in the project instructions, under "Decision...
- D-617 · 2026-12-24 · current · The counting rule for types is approved only after Brian has seen the vocabulary: one table, one row...
- D-618 · 2026-12-24 · current · Before the types change merges: the species-level rule changed as in D-615; separate regression tests...
- D-627 · 2026-12-24 · current · The types change is not merged until Brian has seen the exact vocabulary and the revised totals....
- D-633 · 2026-12-24 · current · #528 and #530 merge after the daily update by the usual rules and are then reviewed on production....
- D-638 · 2026-12-24 · current · The key the code review of pull requests uses to call Claude from GitHub was replaced on 24...
- D-643 · 2026-12-24 · current · The day closes with what is running (the historical spelling dry run, pull requests #530 and #531)...
- D-652 · 2026-12-24 · current · Order on staging for 24 December: #530 (API page), #531 (this record), then the types change #532...
- D-662 · 2026-12-24 · current · The work recorded on 24 December "for January" is not left for January. One change that moves...
- D-663 · 2026-12-24 · current · The closing note of 24 December is sent when #530 and #531 are live. It goes through everything...
- D-670 · 2026-12-24 · current · Brian is written to only when something fails or needs his decision. Otherwise he gets one...
- D-671 · 2026-12-24 · current · The docket of 24 December is cleared the same day and night, one change after the other: types...
- D-762 · 2026-12-31 · current · Order of work: #569, the AntCat status references, the built inventory image and field guide changes, then the review of database queries, before further Advanced Search work...
- D-021 · 2026-10-18 · replaced by D-544 · Working without Brian: docs and test-only changes Claude merges; approved code and fixes after a full e2e...
- D-023 · 2026-10-18 · replaced by D-570 · New features wait during the documentation/cleanup phase; security fixes, bug fixes and removals of dead...
- D-149 · 2026-10-30 · replaced by D-541 · UX changes go to staging first and stay there until Brian has evaluated them.
- D-462 · 2026-12-16 · replaced by D-544 · "Merge when tested, you review on production afterwards"; one short daily list with links; anything he...

## The decisions, in date order


### D-001 · 2026-10-11 · how we work

- **Decision:** A decision on access, security or server operations. Details kept privately.
- **Reason:** kept privately
- **Status:** current
- **Applied:** recorded in: private project note

### D-002 · 2026-10-11 · how we work

- **Decision:** A decision on access, security or server operations. Details kept privately.
- **Reason:** kept privately
- **Status:** current
- **Applied:** recorded in: private project note

### D-003 · 2026-10-11 · downloads and access

- **Decision:** A decision on access, security or server operations. Details kept privately.
- **Reason:** kept privately
- **Status:** current
- **Applied:** recorded in: private project note

### D-004 · 2026-10-12 · how we work

- **Decision:** AntCat has no active maintainers; AntCat work is done in-house like AntWeb.
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: notes 10-11

### D-005 · 2026-10-12 · downloads and access

- **Decision:** A decision on access, security or server operations. Details kept privately.
- **Reason:** kept privately
- **Status:** current
- **Applied:** recorded in: private project note

### D-006 · 2026-10-13 · how we work

- **Decision:** AntCat pipeline scripts (TaxonWorks sync, Bolton comparison) are never added to calacademy-research/antcat; they live in bpescador/antcat-pipelines.
- **Brian's words:** "Do NOT add them to calacademy-research/antcat" (note's wording)
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: notes 10-11

### D-007 · 2026-10-13 · how we work

- **Decision:** AntCat taxon browser colours: unavailable misspellings brown (#8a5a00) with a legend entry and no label; homonyms magenta (#d1339a).
- **Brian's words:** Brian OK
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: notes 10-11

### D-008 · 2026-10-13 · API

- **Decision:** A decision on access, security or server operations. Details kept privately.
- **Reason:** kept privately
- **Status:** current
- **Applied:** recorded in: private project note

### D-009 · 2026-10-16 · how we work

- **Decision:** No user emails in the middle of a burst of changes; wait about a week. Before any group email Claude shows the exact subject, body and sender; nothing is sent until Brian approves.
- **Brian's words:** rules of 10-16
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: todo

### D-010 · 2026-10-16 · downloads and access

- **Decision:** A decision on access, security or server operations. Details kept privately.
- **Reason:** kept privately
- **Status:** current
- **Applied:** recorded in: private project note

### D-011 · 2026-10-16 · downloads and access

- **Decision:** A decision on access, security or server operations. Details kept privately.
- **Reason:** kept privately
- **Status:** current
- **Applied:** pull request #163; recorded in: private project note

### D-012 · 2026-10-16 · names

- **Decision:** Curators edit only their assigned projects and regions; taxon rename/combine is admin-only; data-changing admin actions are POST-only with a "Run it" confirm page; image delete is own-group only.
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** pull request #115, #126; recorded in: todo (#115, #126)

### D-013 · 2026-10-17 07:26 · design

- **Decision:** The page editor is TinyMCE 8 on all curator edit forms, one editor and one save path everywhere text is edited; field history with one-click restore.
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** pull request #131, #134; recorded in: todo (#131, #134)

### D-014 · 2026-10-17 · design

- **Decision:** Any curator may edit page text (no extra restriction); settings stay with assigned curators and admins. Curators may clear a field (confirmed action, kept in history).
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** pull request #132; recorded in: todo (#132)

### D-015 · 2026-10-17 · how we work

- **Decision:** Rules: any improvement on one site is evaluated for the other; every fix adds a test to the pre-deploy run where possible.
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: todo

### D-016 · 2026-10-17 · design

- **Decision:** Pages are responsive (the old separate mobile layout is removed); HOL links removed; AntShare removed; Ant Course links to antcourse.org; Plazi table replaced by a TreatmentBank search link; Bay Area promo off the home page; Flickr code removed (unused about 15 years).
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** pull request #134, #138, #139, #140; recorded in: todo (#134, #138, #139, #140)

### D-017 · 2026-10-17 · images

- **Decision:** A decision on access, security or server operations. Details kept privately.
- **Reason:** kept privately
- **Status:** current
- **Applied:** pull request #137, #157; recorded in: private project note

### D-018 · 2026-10-17 · design

- **Decision:** Previous determinations are shown on specimen pages (filled by the TaxonWorks upload).
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** pull request #138; recorded in: todo (#138)

### D-019 · 2026-10-18 16:47 · uploads

- **Decision:** Upload email goes to both the uploader and the "upload as" curator when they differ; not for CAS (group 1), not for the nightly. Curators may add new images to other groups' specimens.
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: todo

### D-020 · 2026-10-18 17:17 · uploads

- **Decision:** Curate page: delete Orphan Manager, Type Status Manager, the Countries and Bioregions lists, the Curious Query box and all "Access direct by..." boxes; keep Favorites / Image Likes; "Recalculate Your Museums" works for curators' own museums; description.do?antcatId=N keeps working, documented and tested.
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: todo

### D-021 · 2026-10-18 17:48 · how we work

- **Decision:** Working without Brian: docs and test-only changes Claude merges; approved code and fixes after a full e2e on staging, one at a time, production checked after; anything new, any production data change, any server command waits for Brian.
- **Reason:** not recorded in the notes.
- **Status:** replaced by D-544 (merge rule by class, 23 Dec 07:33)
- **Applied:** recorded in: todo

### D-022 · 2026-10-18 17:48 · how we work

- **Decision:** While Brian Fisher is away Claude keeps working: it merges documentation and test-only changes itself; merges approved code changes and fixes only after the full end-to-end run passes on staging, one at a time, never during the daily update or an upload, and checks production afterwards; anything new or needing his decision goes on the "Waiting for Brian" list with a recommendation.
- **Reason:** He works on other projects and prompts Claude to keep going.
- **Status:** current
- **Applied:** where it differs from the merge rule of 2026-12-23, the merge rule holds; recorded in: project note how-we-work

### D-023 · 2026-10-18 · how we work

- **Decision:** New features wait during the documentation/cleanup phase; security fixes, bug fixes and removals of dead code still go out.
- **Brian's words:** "Rule (Brian 10-18 15:42)"
- **Reason:** not recorded in the notes.
- **Status:** replaced by D-570 (phase ended; new freeze 23 Dec 09:11)
- **Applied:** recorded in: todo

### D-024 · 2026-10-18 · uploads

- **Decision:** Keep and test the online Species List Tool ("Edit Species List" on country pages); remove uploadSpeciesList, speciesListMove.do, speciesListToolAdd.do, reloadSpecimenList, removeSpecimenList. Keep the name checker, renamed "Check names against AntCat".
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: todo (10-18 15:51, 17:17)

### D-025 · 2026-10-18 · names

- **Decision:** Nightly current-valid-name update for every specimen of every institution; no email and no daily report file; each change in a table; one "Name updates" page on Curate (admins all groups, curators own group, newest first, filters).
- **Brian's words:** approved 15:40
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: todo

### D-026 · 2026-10-18 · API

- **Decision:** A decision on access, security or server operations. Details kept privately.
- **Reason:** kept privately
- **Status:** current
- **Applied:** recorded in: private project note

### D-027 · 2026-10-18 · how we work

- **Decision:** A decision on access, security or server operations. Details kept privately.
- **Reason:** kept privately
- **Status:** current
- **Applied:** recorded in: private project note

### D-028 · 2026-10-18 · how we work

- **Decision:** Claude's standing job is to find out what every piece of AntWeb, then AntCat, does (every page, link, tool, job, table and script), write it down in plain language, say who uses it and whether it works, and give a keep, rename, merge or remove recommendation with a reason. Brian Fisher decides; Claude carries it out.
- **Reason:** Nobody else knows what each piece does, and without that nothing can be kept, removed or used with confidence.
- **Status:** current
- **Applied:** docs/ in the repository and the function catalog (docs/catalog); recorded in: project note how-we-work

### D-029 · 2026-10-19 · design

- **Decision:** Home page links: first amber and underlined, then (10-20, after users said it looked like an error) white underlined, button white outline; one see-through dark panel per text block, three columns; World Ant Collections button and six museum links.
- **Brian's words:** "yellow-on-black boxes did not work" (as the note reports)
- **Reason:** not recorded in the notes.
- **Status:** current (later home page work (#519))
- **Applied:** pull request #188, #190, #193; recorded in: todo (#188, #190, #193)

### D-030 · 2026-10-19 · design

- **Decision:** Curator-added list entries whose name is temporarily missing (a morphospecies with no specimens at that moment) are parked, not deleted, and restored when the name returns.
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** pull request #180; recorded in: todo (#180)

### D-031 · 2026-10-19 · how we work

- **Decision:** Dates are shown in Pacific time.
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** pull request #173; recorded in: todo (#173)

### D-032 · 2026-10-19 · API

- **Decision:** Unknown API parameters return 400 with the accepted names and "did you mean"; no aliases. Later: explicit names specimenCode, collectingEventCode, localityCode, with Darwin Core terms documented.
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** pull request #179; recorded in: todo (#179; backlog)

### D-033 · 2026-10-20 08:21 · design

- **Decision:** Duplicate specimen codes held by another group are expected (other institutions keep them); a per-group report is useful but low priority.
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: todo

### D-034 · 2026-10-20 09:38 · places

- **Decision:** 'f' = field photo. Place totals are all on the same set (specimens collected here, name on the list). Region and subregion pages count only specimens collected in their countries. The Specimens definition points to the public Show Specimen Taxa link.
- **Brian's words:** | spec
- **Reason:** not recorded in the notes.
- **Status:** current (amended by D-654: a place's Specimens equals the search for the place, not the sum of the list rows)
- **Applied:** pull request #191, #192; recorded in: todo (#191, #192)

### D-035 · 2026-10-20 11:24 · design

- **Decision:** Home links white and underlined, button white outline (amber and yellow looked like an error to users).
- **Brian's words:** "now"
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: todo (10-20)

### D-036 · 2026-10-20 13:00 · uploads

- **Decision:** Name update rule: a specimen filed under a valid name never moves, except back to its uploaded name when that name is valid again (revived names go back); shared names (homonyms) are held for the curator; each change stores the AntCat reason, reference and id.
- **Brian's words:** "revived names go back" (as the note reports)
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** pull request #189; recorded in: todo (#189)

### D-037 · 2026-10-20 · images

- **Decision:** Place and project Images are counted from the image table; the statistics table has four sections with one-line definitions; Images must be >= Imaged specimens.
- **Reason:** not recorded in the notes.
- **Status:** current (image definitions of 20 Oct / 27 Oct / 23 Dec)
- **Applied:** pull request #191; recorded in: todo (#191)

### D-038 · 2026-10-20 · uploads

- **Decision:** Upload reports give the same reason and citation as the Name update report; uploads keep a shared name as uploaded; category "name shared by two or more AntCat taxa".
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** pull request #204, #206; recorded in: todo (#204, #206)

### D-039 · 2026-10-20 · uploads

- **Decision:** Curate page has three groups (Your account / Your uploads / Names and checks); "Name update report", "Check the counts"; a Download column on the specimen upload list; "Upload group" wording; Add an uploader in one step; group number read-only; delete refuses non-empty groups.
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** pull request #207, #208; recorded in: todo (#207, #208)

### D-040 · 2026-10-20 · uploads

- **Decision:** A decision on access, security or server operations. Details kept privately.
- **Reason:** kept privately
- **Status:** current
- **Applied:** recorded in: private project note

### D-041 · 2026-10-20 · images

- **Decision:** Imaging progress page wanted: valid species + subspecies imaged / total, overall and by bioregion, country, genus, with the list of unimaged valid taxa; a taxon is imaged only if a specimen has an image of the ant (shot type not 'l').
- **Brian's words:** "I still have no idea how we are doing"
- **Reason:** not recorded in the notes.
- **Status:** for later (check: built or on the later list)
- **Applied:** recorded in: todo (feature backlog)

### D-042 · 2026-10-20 · API

- **Decision:** API access plan: Brian does NOT want free bulk downloads; free keys in exchange for registration and terms; API for questions, not copying (limits, no "give me everything", capped results); a clear over-limit message instead of a silent block; bulk access only case by case, his decision.
- **Brian's words:** "they never give back"
- **Reason:** not recorded in the notes.
- **Status:** current (API analysis of 23 Dec)
- **Applied:** recorded in: todo (feature backlog); todo (API access plan)

### D-043 · 2026-10-20 · how we work

- **Decision:** Method adopted from it: every number shown has a recount and an invariant in the count check; invariants run on every place every run; pages carry numbers as data attributes so tests compare the shown value with the database.
- **Reason:** not recorded in the notes.
- **Status:** current (docs/numbers.md and the count check; definitions file of 23 Dec)
- **Applied:** recorded in: number-inventory-10-20

### D-044 · 2026-10-20 · images

- **Decision:** Faults it listed that touch the search tools and are worth re-checking in the audit: search counts kept in the session (two tabs show each other's totals; B20); "imaged" counts that include label-only images (B20, B21, B13); the images view header that repeated one number ("N X Imaged (out of N Total)", B10); mapComparison "(N X Mapped)" counting every child, mapped or not (B19); numbers and their link targets using different rules (B15); API unimagedGeolocaleTaxa using image_count > 1 (B9).
- **Reason:** not recorded in the notes.
- **Status:** current (B9 named again by Brian 23 Dec 09:00; B20 seen again 21 Dec (filter dropped with three searches in one session))
- **Applied:** recorded in: number-inventory-10-20

### D-045 · 2026-10-20 · places

- **Decision:** Every number on a page carries its definition on the page.
- **Brian's words:** | spec; hww
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-046 · 2026-10-20 · places

- **Decision:** Display order of the groups: Taxonomic diversity; Endemism and introduced species; Specimen holdings; Image documentation.
- **Brian's words:** | spec
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-047 · 2026-10-20 · places

- **Decision:** Specimens: "Ant specimens collected in this country and identified to a species, morphospecies, or unidentified taxon", followed by the public link "List all specimens collected in <place>" (also on the species list page).
- **Brian's words:** | spec; defs D-SPM-2
- **Reason:** not recorded in the notes.
- **Status:** current (amended by D-654 and D-658 to D-660)
- **Applied:** not recorded.

### D-048 · 2026-10-20 · images

- **Decision:** Imaged specimens: at least one image of the ant; label-only specimens are named apart ("N additional specimens").
- **Brian's words:** | spec; defs D-IMG-4
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-049 · 2026-10-20 · images

- **Decision:** Images line: "Images" = all files with Ant images and Label images under it.
- **Brian's words:** | spec (struck)
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: 2026-10-27

### D-050 · 2026-10-20 · places

- **Decision:** Shot letters: h head, p profile, d dorsal, v ventral, f field image, l label; others "other".
- **Brian's words:** | spec
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-051 · 2026-10-20 · places

- **Decision:** Valid species / subspecies: "Currently valid, formally named, living (non-fossil) species and subspecies ... Excludes morphospecies and unidentified taxa."
- **Brian's words:** | spec; defs D-SP-2
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-052 · 2026-10-20 · places

- **Decision:** "Species / subspecies" = every name on the list including unidentified taxa.
- **Brian's words:** | spec
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** definition D-SP-1; recorded in: 2026-10-28 (D-SP-1)

### D-053 · 2026-10-20 /21 · places

- **Decision:** Introduced: "Species introduced by humans that are not native to this place's bioregion, based on AntWeb's introduced-species list"; they count in Species, Valid species and Specimens where introduced; never a synonym.
- **Brian's words:** | spec; defs D-INT-1
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-054 · 2026-10-20 · API

- **Decision:** Free API keys as the exchange (name, institution, purpose, terms: cite, no bulk copying); limits per key and per visitor; no "give me everything" route; answers capped; a clear over-limit message instead of a silent block; bulk only case by case.
- **Brian's words:** "they never give back"
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: todo (API access plan)

### D-055 · 2026-10-20 /22 · API

- **Decision:** The API call for unimaged taxa follows the rule: imaged only with an image of the ant, labels never count.
- **Brian's words:** "I still have no idea how we are doing"
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** definition D-IMG-6; recorded in: todo (Imaging progress); defs D-IMG-6

### D-056 · 2026-10-20 · design

- **Decision:** Admin control labels on place pages: "Update statistics", "Update specimen map", "Clear cached map"; "Reload Overview Manager" removed from place pages.
- **Brian's words:** | spec
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-057 · 2026-10-20 · design

- **Decision:** The group edit form is to be reworked in plain labels; short name = AntCat institution code where one exists; required for new groups.
- **Brian's words:** | todo (10-20)
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-058 · 2026-10-20 · how we work

- **Decision:** Every number shown on the site is validated by a test and explains itself on the page.
- **Brian's words:** "Every number shown on the site must be validated by a test, so new code cannot undo past progress."
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** definition D-NUM-1; recorded in: defs D-NUM-1; hww

### D-059 · 2026-10-21 · downloads and access

- **Decision:** Download guards: genus/species only, 5,000-record cap, admins exempt; search results paged 200 a page, "See all" removed; later every download button points to the API (register, token); non-ant specimens stay in AntWeb but off place pages (search only).
- **Reason:** not recorded in the notes.
- **Status:** replaced by D-546 (23 Dec 07:43: every download of specimen records needs a login; 5,000 for users, none for admins)
- **Applied:** recorded in: todo (feature backlog)

### D-060 · 2026-10-21 · places

- **Decision:** Port of Entry = interceptions: hidden as a place, never in place totals or the introduced list; a "Port of Entry interceptions" search link on the introduced species project page; poeants kept as a species list without specimen/image numbers. International Pest Ant Registry = established species, counts normally.
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: todo (10-21, 10-22)

### D-061 · 2026-10-21 · design

- **Decision:** Login page under Places and projects: admins see "Not needed: administrators can edit every project and country"; curators "None assigned yet".
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: todo

### D-062 · 2026-10-21 · places

- **Decision:** Standard charts on every place-type page (one shared chart set, readable on phones, numbers matching the statistics table), design first.
- **Reason:** not recorded in the notes.
- **Status:** current (built in #447-#467 (place charts))
- **Applied:** recorded in: todo (feature backlog)

### D-063 · 2026-10-21 · search

- **Decision:** Search results are paged, 200 a page; "See all" is removed and gets no bulk replacement.
- **Brian's words:** | todo (Downloads, Brian 10-21)
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-064 · 2026-10-21 · search

- **Decision:** Non-ant specimens stay in AntWeb and stay findable by search; they are kept off place pages (taxa lists, Show Specimen Taxa, counts).
- **Brian's words:** "On 21 October I decided that non-ant specimens stay findable by search and are kept off place pages" (restated 23 Dec 09:06)
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** definition D-SPM-5; recorded in: todo; defs D-SPM-5

### D-065 · 2026-10-21 · downloads and access

- **Decision:** Download guards: genus or species only on taxon pages, 5,000-record cap, administrators exempt, nofollow/robots; when the API is ready every download button and message points to the API (register, key) for data.
- **Brian's words:** | todo (Downloads)
- **Reason:** not recorded in the notes.
- **Status:** replaced by D-546
- **Applied:** not recorded.

### D-066 · 2026-10-21 · places

- **Decision:** Ants only on place pages: other families are not counted or listed there.
- **Brian's words:** | defs D-NUM-4
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-067 · 2026-10-21 · places

- **Decision:** Fossil taxa are not in place totals.
- **Brian's words:** "no"
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** definition D-NAM-7; recorded in: defs D-NAM-7

### D-068 · 2026-10-22 21:45 · counts

- **Decision:** Q7 ants only everywhere (statsPage, home); Q8 groups.do Species = distinct full names of the counted statuses, Totals = distinct over all groups; Q9 "N images of M specimen codes not in AntWeb"; Q12 "Unimaged" = no photo of the ant anywhere in AntWeb, labels never count; the per-place variant is labelled "no image from this place".
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: todo

### D-069 · 2026-10-22 · counts

- **Decision:** Names not identified to genus never count as species (specimens still counted); a missing subfamily is taken from the genus via AntCat at upload; non-ant genus and junk names are flagged in upload reports.
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: todo

### D-070 · 2026-10-22 · uploads

- **Decision:** Group pages show today's numbers recounted nightly, last upload date separate (Q13); Description Edits count taxon + place + project texts, all versions.
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: todo

### D-071 · 2026-10-22 · places

- **Decision:** Port of Entry is interceptions: a species list only, no specimen or image numbers, never in a place total or the introduced list; the pest registry's established species count normally. TEST: "Port of Entry" must not show in the country list.
- **Brian's words:** | todo (10-22); defs D-PL-6; todo-current
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-072 · 2026-10-22 · counts

- **Decision:** Names not identified to genus never count as species anywhere; their specimens still count.
- **Brian's words:** "do NOT count as species anywhere"
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** definition D-NAM-5; recorded in: defs D-NAM-5

### D-073 · 2026-10-22 · places

- **Decision:** A specimen filed under a junior synonym belongs to the valid species (specimens and images).
- **Brian's words:** "A specimen filed under a junior synonym belongs to the valid species."
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** definition D-SPM-3; recorded in: defs D-SPM-3

### D-074 · 2026-10-22 · design

- **Decision:** Home and statistics pages count ants only.
- **Brian's words:** "Ants only everywhere."
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** definition D-NUM-4; recorded in: defs D-NUM-4

### D-075 · 2026-10-22 · uploads

- **Decision:** Group pages show today's numbers, recounted in the daily update; last upload date apart; orphaned images report "N images of M specimen codes not in AntWeb".
- **Brian's words:** "Today's numbers."
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** definition D-NUM-7, D-OTH-2; recorded in: todo (10-22); defs D-NUM-7, D-OTH-2

### D-076 · 2026-10-23 12:14 · uploads

- **Decision:** Quotes in locality and collection codes become "-" and are listed in the upload report.
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** pull request #256; recorded in: todo (#256)

### D-077 · 2026-10-23 · how we work

- **Decision:** A decision on access, security or server operations. Details kept privately.
- **Reason:** kept privately
- **Status:** current
- **Applied:** recorded in: private project note

### D-078 · 2026-10-23 · downloads and access

- **Decision:** A decision on access, security or server operations. Details kept privately.
- **Reason:** kept privately
- **Status:** current
- **Applied:** recorded in: private project note

### D-079 · 2026-10-24 · uploads

- **Decision:** Numbers page (statsPage): Q7 counts ants only; Q8 groups Totals are distinct over all groups; Q9 orphaned images read "N images of M codes"; Q12 unimaged; the poeants project shows no numbers; the page shows a counted-at line.
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** pull request #270; recorded in: notes 10-24 (#270)

### D-080 · 2026-10-24 · uploads

- **Decision:** Any curator can see one line of an upload file of any group's specimen upload; Worldants and species-list files are admin-only; "Line Number" is removed from the admin section.
- **Reason:** not recorded in the notes.
- **Status:** current (confirmed by D-610; amended by D-634: a curator of another group sees only the columns AntWeb uses)
- **Applied:** pull request #274; recorded in: notes 10-24 (#274)

### D-081 · 2026-10-24 · how we work

- **Decision:** TaxonWorks upload waits at most 30 minutes for an archive built after the request; if an older archive is uploaded there is an alert and an email.
- **Reason:** not recorded in the notes.
- **Status:** current (project instructions now say "waits up to 90 minutes for a fresh archive")
- **Applied:** pull request #272; recorded in: notes 10-24 (#272)

### D-082 · 2026-10-24 · how we work

- **Decision:** Rule: before any change touching a server path, mount, key or big table, check it on production read-only and say so in the PR; watch a new alert's real output for its first day; a fix is done only when a production check shows it worked.
- **Brian's words:** "Rule (Brian 10-24)"
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: notes 10-24

### D-083 · 2026-10-24 · uploads

- **Decision:** Orphaned images (305 codes, 1,142 images): lists with photo links go to the owning groups (EcoFoG, CAS, UFV); a fourth list (8 groups, 32 codes) is held until answers return; delete or move only with a backup table and a preview.
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: notes 10-24; a person's name is left out here; kept privately

### D-084 · 2026-10-25 08:17 · how we work

- **Decision:** The restart after the nightly run stays off (nightlyRestart off); heap use does not climb from night to night.
- **Brian's words:** "Decision: leave nightlyRestart off." (note's wording)
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: 2026-10-25_sunday-checks

### D-085 · 2026-10-25 · how we work

- **Decision:** A decision on access, security or server operations. Details kept privately.
- **Reason:** kept privately
- **Status:** current
- **Applied:** recorded in: private project note

### D-086 · 2026-10-26 · search

- **Decision:** Search fixes: Sort by keeps the search; pasted code lists split on line breaks and tabs; the specimen code box is a textarea; long lists work up to about 1,000 codes.
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** pull request #285; recorded in: todo (#285)

### D-087 · 2026-10-26 · API

- **Decision:** Anonymous callers get at most a few heavy API requests at once (logged-in exempt); radius search is in km (default 5 km); status filters are case-insensitive.
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** pull request #286; recorded in: todo (#286)

### D-088 · 2026-10-27 12:21 · how we work

- **Decision:** Principle: AntWeb exists to help people identify what they found: a user picks a place and gets tools to view and identify. Specimen counts per place; images from anywhere. Enhancements should serve this.
- **Brian's words:** "Principle (Brian 12:21)"
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: todo; todo (10-27)

### D-089 · 2026-10-27 12:28 · images

- **Decision:** Images default to anywhere on every page, the place's specimens first and marked, with a link to "only from <place>"; specimen counts stay per place; Images column reads "N Images (M from <place>)"; "no image in AntWeb" stays; the species page shows imaged castes ("Imaged: worker (3 specimens)").
- **Brian's words:** AW26
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** definition D-IMG-7; recorded in: todo; todo (AW26); defs D-IMG-7

### D-090 · 2026-10-27 12:50 · images

- **Decision:** The caste line says "worker" (not "normal"); every "N Images" of a name counts ant images only; the column header stays "Images" with the line "Images: images of the ant (head, profile, dorsal and other views); label images are not counted."; "5 Images + label".
- **Brian's words:** "it is transparent; that is what keeps us from guessing"
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: todo

### D-091 · 2026-10-27 20:27 · design

- **Decision:** Admin "Subtaxon total" reads "Total of the <column> column: N ... (administrators only; ...)", with the * note in plain words.
- **Brian's words:** | todo (10-28)
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** pull request #292; recorded in: todo (#292)

### D-092 · 2026-10-27 · search

- **Decision:** Search by species leaves out names not identified to genus, with a line "K specimens not identified to genus" (B54); results shown again re-run the search (F25).
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** pull request #289, #290; recorded in: todo (#289, #290)

### D-093 · 2026-10-27 · lists

- **Decision:** Introduced and endemic lists hold no synonyms (AW5); worker is used when no caste is chosen (AW17); CollectionNotes move to notes (AW24).
- **Brian's words:** "this must be the bug people have mentioned" (AW24)
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: todo

### D-094 · 2026-10-27 · search

- **Decision:** a curator Pheidole request: Advanced Search needs a box to paste a list of species; the images view of a search shows one tile per species in the pasted order with the name under each; Compare accepts the same chosen set, keeps the order, lets the user choose caste and view, and must work with large sets; a PDF per clade. Design first.
- **Reason:** not recorded in the notes.
- **Status:** current (built in #447-#467 and later; check order and caste/view choice)
- **Applied:** recorded in: todo (10-27 section); a person's name is left out here; kept privately

### D-095 · 2026-10-27 · search

- **Decision:** A value of several words is one phrase; "equals" is an exact match; a taxon name "equals" matches the whole name or its last part, not a suffix; a search over 50,000 specimens takes the first 50,000 by specimen code, every time.
- **Brian's words:** | defs D-LST-6
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-096 · 2026-10-27 · images

- **Decision:** Image files = every file; Images = of the ant only (head, profile, dorsal, ventral, field, any view that is not a label); Label images named apart, never under Images.
- **Brian's words:** restated 23 Dec 08:44 and 09:00
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** definition D-IMG-1; recorded in: spec (note of 12-23); hww; defs D-IMG-1 to 3

### D-097 · 2026-10-27 · design

- **Decision:** With no caste chosen, the worker is shown.
- **Brian's words:** | todo (AW17)
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-098 · 2026-10-27 · design

- **Decision:** Habitat, microhabitat and method summaries count collection events; a specimen without a collection code is its own event; "alate male" is a male.
- **Brian's words:** | defs D-NUM-9, D-NUM-10
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-099 · 2026-10-27 · how we work

- **Decision:** One definition carried to every place.
- **Brian's words:** "We need to carry our definitions to every place: consistency will keep us sane."
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** definition D-NUM-2; recorded in: defs D-NUM-2

### D-100 · 2026-10-28 11:51 · places

- **Decision:** Endemic = valid names only; morphospecies count in Species but never in Endemic; Endemic <= Valid species on every place; introduced records never make a species non-endemic at home.
- **Brian's words:** "codes not comparable between collections" (note's reason)
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: notes 10-28

### D-101 · 2026-10-28 12:33 · design

- **Decision:** List notes: one block titled "Notes on specimen and image counts" in Brian's wording; it says "the <place> overview page".
- **Brian's words:** approved 12:40
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: notes 10-28

### D-102 · 2026-10-28 16:09 · counts

- **Decision:** Upload groups pages (groups.do, group.do): Species follow the same counting rule.
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: notes 10-28

### D-103 · 2026-10-28 · lists

- **Decision:** A specimen counts at each rank it is identified to, and no further; Species = valid + morphospecies only; Valid species = valid only; genera and subfamilies count genus-only specimens.
- **Brian's words:** "A specimen counts at each rank it is identified to, and no further."
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** definition D-NUM-5, D-SP-1; recorded in: notes 10-28; notes 10-28; defs D-NUM-5, D-SP-1

### D-104 · 2026-10-28 · lists

- **Decision:** Species / subspecies = valid + morphotaxon only (not indet, unidentifiable, unrecognized). Valid species = valid only.
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: notes 10-28

### D-105 · 2026-10-28 · lists

- **Decision:** Genera and subfamilies count genus-only specimens (for example Lioponera indet).
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: notes 10-28

### D-106 · 2026-10-28 · design

- **Decision:** Genus list row without species: "No species, N specimens identified to genus only". Species list line: "N specimens identified only to genus are not listed here ... Show all specimens".
- **Brian's words:** wording as in the note
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: notes 10-28

### D-107 · 2026-10-28 · design

- **Decision:** One form for genus-only names: "Pheidole (indet)" (sorts first); a typed "indet" in uploads becomes "(indet)".
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: notes 10-28

### D-108 · 2026-10-28 · lists

- **Decision:** Names AntCat calls unidentifiable (Formica pratensis nuda, Myrmica bessarabicus) stay off the default species lists and out of Species.
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: notes 10-28

### D-109 · 2026-10-28 · search

- **Decision:** The hidden search setting "Project" is removed.
- **Brian's words:** decision 7
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: notes 10-28

### D-110 · 2026-10-28 · uploads

- **Decision:** Upload: the uploaded name is kept when AntCat's valid name is not in AntWeb (own report section); a blank species is filed as (indet) with report sections; uploads are UTF-8 only.
- **Brian's words:** decisions 8-10
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: notes 10-28

### D-111 · 2026-10-28 · places

- **Decision:** Museums and bioregions count Specimens like countries (sum of the list rows).
- **Brian's words:** | defs D-SPM-2, D-PL-7
- **Reason:** not recorded in the notes.
- **Status:** current (amended by D-654: every kind of place counts Specimens as the search does, not as the sum of the list rows)
- **Applied:** not recorded.

### D-112 · 2026-10-28 · places

- **Decision:** Endemic = valid names only; morphospecies never; Endemic is never more than Valid species; an introduced record elsewhere never makes a species non-endemic at home.
- **Brian's words:** | notes 10-28; defs D-END-1
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-113 · 2026-10-28 · lists

- **Decision:** Names AntCat calls unidentifiable stay off default species lists; one notes block "Notes on specimen and image counts" in his wording; genus list "No species, N specimens identified to genus only".
- **Brian's words:** | notes 10-28
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-114 · 2026-10-28 · design

- **Decision:** Genus-only names are written "<Genus> (indet)".
- **Brian's words:** | notes 10-28; defs D-NAM-4
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-115 · 2026-10-29 10:52 · places

- **Decision:** Backlog idea: resolve "Not valid AntWeb adm1" notes from the record's coordinates with ADM1 polygons loaded once into the database; suggest or fill adm1 at upload and report it as a correction.
- **Reason:** not recorded in the notes.
- **Status:** current (later GADM decision (adm1-level-decision-gadm))
- **Applied:** recorded in: notes 10-28

### D-116 · 2026-10-29 11:03 · uploads

- **Decision:** Curators are not emailed for each small mistake: the upload corrects such lines itself and lists them in the report; the upload-complete email gets one summary line ("N lines were corrected, M not loaded ...; see the report").
- **Brian's words:** wording approved 11:03
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: notes 10-28

### D-117 · 2026-10-29 11:33 · uploads

- **Decision:** Add an uploader: the admin edits and sends the welcome email from the page (from [address], reply-to and copy to the admin, signed with the admin's name); the mailto link is removed.
- **Brian's words:** | notes 10-28
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: notes 10-28

### D-118 · 2026-10-29 11:44 · uploads

- **Decision:** New specimen upload report accepted: tool-page look, summary box, grouped sections Not loaded / Corrected / Red-flagged / Notes, line links for logged-in curators, unexplained skipped lines counted.
- **Brian's words:** "previews reviewed and accepted"
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: notes 10-28

### D-119 · 2026-10-29 12:01 · how we work

- **Decision:** Claude reviews run once per merge candidate, not per push; audits pause at a $10 reserve.
- **Brian's words:** "we have been wasting money"
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: notes 10-28

### D-120 · 2026-10-29 12:01 · design

- **Decision:** Curator view of public pages (step 6): curators see what the public sees by default; a toggle shows admin/curator information (EXIF on image pages, extra specimen information, [Edit] [History] links); overview pages get an "Edit" button that switches into edit mode.
- **Brian's words:** "cluttered" (his complaint, as the note reports it)
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** `web/common/editToggle.jsp`: place pages since 2026-12-11, taxon and specimen pages since 2026-12-28 (Brian's report of 28 December 07:28); recorded in: notes 10-28

### D-121 · 2026-10-29 14:02 · images

- **Decision:** Date ranges saved as the first day; guessed month or day flagged in report notes; licence CC BY 4.0 everywhere including all CAS images; old licence text inside image files left alone.
- **Brian's words:** | notes 10-29
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: notes 10-29

### D-122 · 2026-10-29 14:02 · lists

- **Decision:** Species lists default to all counted statuses, so the header equals the Species number; the status choice is not carried from page to page.
- **Brian's words:** | notes 10-29
- **Reason:** not recorded in the notes.
- **Status:** replaced by D-136 (10-30: geolocales and curated projects default valid; bioregions, museums default validmorpho (check which holds))
- **Applied:** recorded in: notes 10-29; 2026-11-02 (four views; Curated default)

### D-123 · 2026-10-29 14:02 · design

- **Decision:** The label is "Species / subspecies / morphospecies" on all place pages.
- **Brian's words:** | notes 10-29
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: notes 10-29

### D-124 · 2026-10-29 14:27 · images

- **Decision:** Licence is CC BY 4.0 everywhere, including all CAS images; stored upload texts were updated; API replies carry the licence; old BY-SA metadata inside image files is left alone.
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: notes 10-29

### D-125 · 2026-10-29 15:00 · lists

- **Decision:** Bioregion lists from AntCat take valid names only, as countries do (Formica had reached the Afrotropical list through six unidentifiable or unavailable names).
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: notes 10-29

### D-126 · 2026-10-29 15:30 · names

- **Decision:** (a) Every genus page has an indet line. (b) A "not recorded from <place>" notice with links. (c) Country and adm1 lists get genus rows for specimens identified only to genus (Genera can rise; Species unchanged).
- **Brian's words:** "Approved 15:30"
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** pull request #305; recorded in: notes 10-29 (#305)

### D-127 · 2026-10-29 15:30 · names

- **Decision:** Every genus page has an "(indet)" line. TEST: Lividopone (indet).
- **Brian's words:** | notes 10-29
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-128 · 2026-10-29 · design

- **Decision:** "indet" in the subspecies column is dropped (Gnamptogenys striatula-complex indet becomes Gnamptogenys striatula-complex). Species indet with a subspecies is filed as <Genus> (indet) and the report says the subspecies was ignored.
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: notes 10-28

### D-129 · 2026-10-29 · downloads and access

- **Decision:** a curator needed the Pheidole contact sheets plus index, not the image files: the future advanced-search tool should produce tiled sheets (PDF) with an index first.
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: notes 10-28; a person's name is left out here; kept privately

### D-130 · 2026-10-29 · design

- **Decision:** Blank-name cleanups are safe by design: one preview night, then deletes (etc/cleanup.properties).
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: notes 10-29

### D-131 · 2026-10-29 · how we work

- **Decision:** Rule: read the review before every merge.
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: notes 10-29

### D-132 · 2026-10-29 · API

- **Decision:** API replies carry the licence CC BY 4.0.
- **Brian's words:** | notes 10-29
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-133 · 2026-10-30 20:34 · design

- **Decision:** Every curator can edit Notes on taxon, homonym and specimen pages.
- **Brian's words:** "YES"
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: notes 10-30

### D-134 · 2026-10-30 · lists

- **Decision:** Genera on any list = valid genera plus morphogenera, with no parenthesised names; a genus name like "(Amblyoponinae)" is undetermined.
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** pull request #307; recorded in: notes 10-30 (#307; "Brian's decisions today")

### D-135 · 2026-10-30 · lists

- **Decision:** Subfamilies on any list = valid subfamilies only.
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: notes 10-30

### D-136 · 2026-10-30 · lists

- **Decision:** Same rules for places and bioregions, but defaults differ: geolocales and curated projects default to valid; bioregions, museums and allantwebants default to valid + morpho.
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: notes 10-30

### D-137 · 2026-10-30 · lists

- **Decision:** Status selector choices are valid / validmorpho / all / fossil; the old choices are removed and old links map to the nearest choice.
- **Brian's words:** "I have no idea what they mean"
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: notes 10-30

### D-138 · 2026-10-30 · design

- **Decision:** "Extant and fossil" wording appears only when the place has fossil subfamilies; subfamily lists offer one Valid choice when the place has no fossil subfamily.
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** pull request #309; recorded in: notes 10-30 (#309)

### D-139 · 2026-10-30 · lists

- **Decision:** The images-view header names the status choice; worldants and fossilants have their own status sets.
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** pull request #309; recorded in: notes 10-30 (#309)

### D-140 · 2026-10-30 · lists

- **Decision:** One red-flag rule on every list (SpecimenDb.notRedFlagged); list rows follow the number rules.
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** pull request #307; recorded in: notes 10-30 (#307)

### D-141 · 2026-10-30 · places

- **Decision:** A "not recorded from <place>" notice ignores red-flagged specimens (Lividopone in Mozambique shows "Lividopone is not recorded from Mozambique" until the flags clear; correct under the rule).
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: notes 10-30

### D-142 · 2026-10-30 · images

- **Decision:** Specimen rows are greyed only when the specimen has no images at all; a label-only specimen is not greyed.
- **Reason:** not recorded in the notes.
- **Status:** current (check against the image definitions restated 23 Dec (label-only is not "imaged"))
- **Applied:** pull request #310; recorded in: notes 10-30 (#310)

### D-143 · 2026-10-30 · names

- **Decision:** Heading on taxon and homonym pages is "Taxonomic history (from AntCat)".
- **Brian's words:** answer 2
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** pull request #310; recorded in: notes 10-30 (#310)

### D-144 · 2026-10-30 · uploads

- **Decision:** Indet tool and upload: "<Genus> sp." and "sp" (any case) are indet; morphospecies such as "sp 1" or "sp. A" never are.
- **Brian's words:** answer 3
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** pull request #310; recorded in: notes 10-30 (#310)

### D-145 · 2026-10-30 · design

- **Decision:** No random collection codes are made; stored random codes ("tc" + number) stay until a one-time cleanup that needs Brian's yes.
- **Brian's words:** answer 4
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: notes 10-30

### D-146 · 2026-10-30 · uploads

- **Decision:** "Upload as" works only for real curators; an upload file that cannot be read to the end is rolled back.
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** pull request #310; recorded in: notes 10-30 (#310)

### D-147 · 2026-10-30 · counts

- **Decision:** Upload report: non-ants listed once under "Not ants (not in AntCat)"; each ignored column counted once; multi-bioregion section lists taxa; one line-number column; tiles equal the sum of their sections; Last Upload is shown for pre-2018 uploads too.
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** pull request #306, #309; recorded in: notes 10-30 (#306, #309)

### D-148 · 2026-10-30 · design

- **Decision:** An AntCat change alert compares each worldants import with the previous one.
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** pull request #307; recorded in: notes 10-30 (#307)

### D-149 · 2026-10-30 · how we work

- **Decision:** UX changes go to staging first and stay there until Brian has evaluated them.
- **Brian's words:** "leave it all day tomorrow on staging for me to test"
- **Reason:** not recorded in the notes.
- **Status:** replaced by D-541 (23 Dec 07:11: Brian looks on production, not staging)
- **Applied:** recorded in: notes 10-30

### D-150 · 2026-10-30 · how we work

- **Decision:** Claude reviews and audits use the Batch API; reviews run only with the full-e2e label or by hand.
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** pull request #308; recorded in: notes 10-30 (#308)

### D-151 · 2026-10-30 · API

- **Decision:** AntCat: the history-item API adds relational fields; protonym delete is editor-only; a fresh setup creates the app database user.
- **Brian's words:** answers 5-7
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: notes 10-30 (AntCat #1588)

### D-152 · 2026-10-30 · design

- **Decision:** The CAS red-flag genus/region list (31 pairs) is deferred.
- **Brian's words:** "requires a lot of thought"
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: notes 10-30

### D-153 · 2026-10-30 · design

- **Decision:** a curator fixes his own subspecies and date issues.
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: notes 10-30; a person's name is left out here; kept privately

### D-154 · 2026-10-30 · places

- **Decision:** Genera = valid genera + morphogenera; Subfamilies = valid subfamilies only, everywhere.
- **Brian's words:** "Genera = valid genera + morphogenera."; "Subfamilies = valid subfamilies only"
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** definition D-NAM-8, D-NAM-9; recorded in: defs D-NAM-8, D-NAM-9

### D-155 · 2026-10-30 · counts

- **Decision:** A red-flagged specimen never counts, in any view, on any list; for images they are left out of counts everywhere.
- **Brian's words:** "A red-flagged specimen never counts, in any view, on any list."; "A red-flagged specimen is still a specimen and still imaged, but for counting images exclude them everywhere; we want to bring them back into the fold later."
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** definition D-NUM-6; recorded in: rules; defs D-NUM-6

### D-156 · 2026-11-02 09:07 · places

- **Decision:** B2 renaming a place carries the new name to child places, valid-name links and curators' rights; B3 curators see only their own group's uploads, admins all; B4 a specimen with no bioregion is never introduced; new: assign a bioregion from coordinates when a specimen has none.
- **Reason:** not recorded in the notes.
- **Status:** current (B3 is about whole upload files and upload lists; the single line of D-080 stays open to any curator: D-610)
- **Applied:** recorded in: todo

### D-157 · 2026-11-02 13:13 · lists

- **Decision:** List design approved (rules in the list design rules note); visitors do not see "Edit Species List"; lists default to the Curated view.
- **Brian's words:** "APPROVED"
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** pull request #316; recorded in: todo (#316)

### D-158 · 2026-11-02 13:46 · API

- **Decision:** Closed-API wording: "closed while we add free registered API keys".
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: todo

### D-159 · 2026-11-02 13:59 · uploads

- **Decision:** Upload report order: name changes first; other collections' duplicate codes at the bottom as "Already in AntWeb (nothing to do)"; lower sections closed; the email names name changes first.
- **Brian's words:** after a CAS curator found the report overwhelming
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** pull request #318; recorded in: todo (#318); a person's name is left out here; kept privately

### D-160 · 2026-11-02 18:40 · images

- **Decision:** Images column of a genus row: "N species imaged" (labels never count); a species row: "N Images" or "No Images", never a dash.
- **Brian's words:** "we will go crazy if we are not consistent"
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** definition D-LST-2; recorded in: rules; defs D-LST-2

### D-161 · 2026-11-02 19:44 · lists

- **Decision:** "Not curated" column: specimens of the genus there whose name is not curated; same number in Valid and Curated, hidden in All specimen names; hover "N specimens not curated".
- **Brian's words:** | rules; defs D-LST-9
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-162 · 2026-11-02 · lists

- **Decision:** Bolton refresh replaces all AntWiki list rows (none should remain); unmatched rows are listed for Brian.
- **Brian's words:** "none should remain" (as the note reports)
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: todo

### D-163 · 2026-11-02 · places

- **Decision:** No bioregion = not introduced, everywhere; introduced is marked in the Introduced Map Manager.
- **Brian's words:** "No bioregion = not introduced, everywhere."
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** definition D-INT-1; recorded in: defs D-INT-1; rules

### D-164 · 2026-11-02 /10 · places

- **Decision:** AntWeb's bioregion scheme is the standard, applied as it is; China, Mexico, Indonesia by adm1; Sichuan is Indomalaya; if it cannot be followed the work stops and the definitions are worked on.
- **Brian's words:** | rules; defs D-PL-4
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-165 · 2026-11-02 · lists

- **Decision:** Four views on every list: Valid, Curated (default everywhere; renamed from "Vetted"), All specimen names, Fossil (only when there are fossil names); shown as buttons; the header count follows the view; the view is in the address.
- **Brian's words:** | rules; defs D-LST-1
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-166 · 2026-11-02 · lists

- **Decision:** Sources of a name: Specimen, Curated, Literature, AntCat; specimens trump every other source; a genus stays only with a species row or a specimen there.
- **Brian's words:** "Specimens always trump every other source"; "A genus stays on a place's list only with a species row of that genus or a specimen of it there."
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** definition D-LST-3; recorded in: rules; defs D-LST-3

### D-167 · 2026-11-02 · lists

- **Decision:** Curated morphospecies: any curator may curate and edit any place's list; each change is recorded with curator and date; un-curating everywhere is an admin action.
- **Brian's words:** | rules; defs D-SP-4
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-168 · 2026-11-02 /03 · lists

- **Decision:** Literature rows come from Bolton's "Distribution:" lines only; trust Bolton over AntWiki; no AntWiki rows remain. TEST: US state Georgia's removals.
- **Brian's words:** "trust Bolton over AntWiki"
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** definition D-LST-11; recorded in: rules; defs D-LST-11

### D-169 · 2026-11-03 08:50 · uploads

- **Decision:** Specimens of morphospecies and indets in a genus that AntCat makes a junior synonym of one valid genus move automatically (nightly and upload), code part kept, reason recorded. Misspelled genera are only listed for curators, never auto-corrected; no epithet guessing for old combinations ("combination not in AntCat").
- **Brian's words:** | todo (11-03)
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: todo

### D-170 · 2026-11-03 09:47 · lists

- **Decision:** Transparency: a removed name with specimens there stays visible in All specimen names, marked "removed from the list (date)" with who and why; a removal is a dispute and can be undone.
- **Brian's words:** "We need transparency: transparency in source, and if something is deleted, we still need transparency."; "this is the transparency we need"
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** definition D-LST-10; recorded in: rules; defs D-LST-10

### D-171 · 2026-11-03 10:35 · lists

- **Decision:** Approved genus rule: Mesoponera in the Afrotropical and Malagasy bioregions is Xiphopelta (rules of this kind approved one by one; 11-05 also Bothriomyrmex/Indomalaya to Chronoxenus).
- **Brian's words:** | rules; notes 11-05; defs D-OTH-4
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-172 · 2026-11-03 11:28 · images

- **Decision:** Genus list columns: Species, Not curated (stored nightly, linking to the genus page's Not curated view), Sp. imaged (number only), Map, Source. Literature-only genus rows and curator-added (indet) rows are removed; the Species List Tool refuses (indet) names on place lists.
- **Brian's words:** | claude/2026-11-03_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** pull request #316, #318; recorded in: todo (#316, #318)

### D-173 · 2026-11-03 11:28 · search

- **Decision:** Sorting search results keeps the pasted specimen codes.
- **Brian's words:** | claude/2026-11-03_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-174 · 2026-11-03 16:27 · design

- **Decision:** Upload report links say what they open ("specimen codes", "open in Advanced Search").
- **Brian's words:** | claude/2026-11-03_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-175 · 2026-11-03 16:27 · lists

- **Decision:** Rows added to a list from specimens say "N Specimens" (not "N here").
- **Brian's words:** | claude/2026-11-03_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-176 · 2026-11-03 16:27 · uploads

- **Decision:** Upload report: "Country is missing" lists its specimen codes; a genus outside its native region folds its specimens under "N specimens"; details pages are capped at 10,000 lines with "... and N more".
- **Brian's words:** | claude/2026-11-03_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: 11-04 upload report rules

### D-177 · 2026-11-03 16:55 · lists

- **Decision:** The Fossil ants list shows morphotaxa (option a).
- **Brian's words:** | claude/2026-11-03_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-178 · 2026-11-03 · lists

- **Decision:** Transparency: every name on a list shows its source; a removed name stays visible with who, when and why; no job removes list entries without a record; "All specimen names" shows removed names marked. Bolton over AntWiki for 2018 removals.
- **Brian's words:** "Transparency (Brian 11-03)"
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: todo

### D-179 · 2026-11-03 · how we work

- **Decision:** The same day anything changes on an AntCat server from this project, add a dated entry to claude/antcat-server-log.md.
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: todo

### D-180 · 2026-11-03 · lists

- **Decision:** A genus without a parent gets its subfamily row on the list (B78; Fossil ants 15 incertae sedis genera shown under an Incertae sedis row).
- **Brian's words:** | claude/2026-11-03_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-181 · 2026-11-03 · lists

- **Decision:** Wording "N Specimens"; curators cannot add "(indet)" names with the Species List Tool.
- **Brian's words:** | rules; todo (11-03)
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-182 · 2026-11-04 07:39 · lists

- **Decision:** Before any change to lists, list views or place numbers, read the list design rules and follow them; never choose a view or count rule from the code alone; a case the rules do not cover waits for Brian and is then written into the rules.
- **Brian's words:** | claude/2026-11-04_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** definition D-LST-1; recorded in: rules; defs D-LST-1

### D-183 · 2026-11-04 08:30 · places

- **Decision:** Overview Genera and Species (and Subfamilies) equal the default list's header on every kind of place, counted nightly; the definitions say which list each number opens.
- **Brian's words:** | claude/2026-11-04_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-184 · 2026-11-04 08:30 · places

- **Decision:** Groups (museum/collection group pages) keep their own Species number (valid names and all morphospecies); there are no lists there.
- **Brian's words:** | claude/2026-11-04_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-185 · 2026-11-04 08:30 · places

- **Decision:** "Update statistics" is removed from region and subregion pages (they never recount).
- **Brian's words:** | claude/2026-11-04_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-186 · 2026-11-04 08:30 · names

- **Decision:** Old genus concepts page gets a "Will move" column (names, specimens, codes); AntCat species are labelled as the evidence.
- **Brian's words:** | claude/2026-11-04_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-187 · 2026-11-04 08:30 · uploads

- **Decision:** Upload report: no colour bars; a red count means something to fix, gray means a note; counts are in specimens; file line numbers only in "Not loaded".
- **Brian's words:** | claude/2026-11-04_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-188 · 2026-11-04 08:30 · how we work

- **Decision:** Nightly jobs count as tested by the morning nightly-log test.
- **Brian's words:** | claude/2026-11-04_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-189 · 2026-11-04 09:11 · how we work

- **Decision:** Backlog idea: species distribution outliers (a specimen far outside the species' known range) proposed for review like the old-genus concepts.
- **Brian's words:** | claude/2026-11-04_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-190 · 2026-11-04 13:01 · lists

- **Decision:** Genus list placeholder rows such as "(dorylinae)" in All specimen names show "N Specimens" in the Species column, linked to the specimens identified only to subfamily in the place; regions, subregions and projects keep "-".
- **Brian's words:** | claude/2026-11-04_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-191 · 2026-11-04 14:41 · search

- **Decision:** Map and Compare keep working on the page shown (200) for now; the label says "the 200 specimens on this page, of 141,728 found"; Map, Compare and Field Guide are to be revisited to act on the whole search (phase 6).
- **Brian's words:** "powerful but not optimized" (as noted)
- **Reason:** not recorded in the notes.
- **Status:** for later (later whole-search work)
- **Applied:** recorded in: claude/2026-11-04_session_notes.md

### D-192 · 2026-11-04 · places

- **Decision:** Overview diversity numbers are links: Subfamilies, Genera, Species / subspecies / morphospecies open the Curated (default) list; Valid species opens the Valid list.
- **Brian's words:** | claude/2026-11-04_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-193 · 2026-11-04 · lists

- **Decision:** List notes are folded under an arrow: "Notes on specimen and image counts".
- **Brian's words:** | claude/2026-11-04_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-194 · 2026-11-04 · lists

- **Decision:** A row that is not on the place's list opens its name in the place in All specimen names (the default view showed 0 specimens).
- **Brian's words:** | claude/2026-11-04_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-195 · 2026-11-04 · lists

- **Decision:** "_indet_" names are filed as "(indet)" at upload; existing ones are renamed.
- **Brian's words:** | claude/2026-11-04_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-196 · 2026-11-04 · design

- **Decision:** Species List Tool: subfamily links show ant subfamilies only (not Acridinae, Apinae, Mantinae).
- **Brian's words:** | claude/2026-11-04_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-197 · 2026-11-04 · search

- **Decision:** Map/Compare opened without a search show "session expired".
- **Brian's words:** | claude/2026-11-04_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-198 · 2026-11-04 · places

- **Decision:** Every number on a place page is linked to, and equals, the header of the list it opens. TEST: Madagascar 8/62/867/1,353; Mozambique 8/77/288/323 (staging 11-05).
- **Brian's words:** "Every number on a place page is the header of the list its link opens."
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** definition D-NUM-3; recorded in: rules; notes 11-05; defs D-NUM-3

### D-199 · 2026-11-04 · lists

- **Decision:** Placeholder genus rows for a subfamily show "N Specimens"; "_indet_" = "(indet)"; "About this list" is closed by default. TEST: Madagascar placeholder rows (amblyoponinae) 1, (dorylinae) 1, (myrmicinae) 6, (ponerinae) 2.
- **Brian's words:** | rules; notes 11-05
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-200 · 2026-11-05 13:03 · uploads

- **Decision:** Non-ants in uploads are welcome but never filed as ants: refused when Formicidae/no family with a subfamily AntWeb does not have and no AntCat ant genus, or Formicidae with a confirmed non-ant genus; unknown genus with no subfamily is loaded and listed; a non-ant with its own family is loaded, subfamily not required.
- **Brian's words:** | claude/2026-11-05_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-201 · 2026-11-05 · lists

- **Decision:** Fossil-only genera appear only in the Fossil view (not in Valid, Curated or All).
- **Brian's words:** | claude/2026-11-05_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-202 · 2026-11-05 · lists

- **Decision:** Fossil-only genera appear only in the Fossil view; rows added from specimens carry no Introduced/Endemic mark and show Images like other rows. TEST: Ukraine Oecophylla; New Caledonia obscurior_cf; Comoros amd_01.
- **Brian's words:** | claude/2026-11-05_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-203 · 2026-11-05 · names

- **Decision:** Old genus concepts approved: Mesoponera in Palearctic -> Xiphopelta; Bothriomyrmex in Indomalaya -> Chronoxenus; the 5 split cases are done by hand (FMNH will not; CAS will if found).
- **Brian's words:** | claude/2026-11-05_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-204 · 2026-11-05 · releases

- **Decision:** The release gate is enforced by GitHub after a week of clean runs.
- **Brian's words:** "yes"
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: claude/2026-11-05_session_notes.md

### D-205 · 2026-11-05 · uploads

- **Decision:** Utah data: a curator re-uploads himself on production; Brian sends him the heads-up email.
- **Brian's words:** | claude/2026-11-05_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** a person's name is left out here; kept privately

### D-206 · 2026-11-05 · uploads

- **Decision:** A decision on access, security or server operations. Details kept privately.
- **Reason:** kept privately
- **Status:** current
- **Applied:** recorded in: private project note

### D-207 · 2026-11-05 · places

- **Decision:** Place numbers are counted like their lists (nightly "Place list totals counted"); bioregion Update statistics keeps the endemic/introduced flags.
- **Brian's words:** | claude/2026-11-05_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-208 · 2026-11-05 · search

- **Decision:** Map and Compare from a result page say "the 200 specimens on this page, of N found".
- **Brian's words:** | notes 11-05 (#324)
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: later replaced by tools that carry the whole search (12-20, 12-21)

### D-209 · 2026-11-05 · uploads

- **Decision:** Non-ants in uploads are welcome but never filed as ants; refused: an ant line with a non-ant subfamily or genus; loaded and listed: unknown genus without subfamily; a non-ant with its own family loads without a subfamily. TEST: CASENT0631731 shows Subfamily "(scarabaeidae)", "Not an ant".
- **Brian's words:** | notes 11-05; notes 11-08; defs D-OTH-4
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-210 · 2026-11-05 · design

- **Decision:** Species List Tool works with Advanced Search and takes ant subfamilies only.
- **Brian's words:** "works perfect"
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: notes 11-05

### D-211 · 2026-11-06 15:00-16:33 · lists

- **Decision:** View Fossil on genus and subfamily lists means genera/subfamilies with fossil species: extinct rows plus living genera/subfamilies that have valid fossil species on the same list.
- **Brian's words:** "a list of genera should include all the genera derived from the list of fossil species"; "it is a list of genera with fossil species"
- **Reason:** not recorded in the notes.
- **Status:** current (replaces 11-05 wording "fossil-only genera only in Fossil view" for what the Fossil view lists)
- **Applied:** recorded in: claude/2026-11-06_session_notes.md

### D-212 · 2026-11-06 · design

- **Decision:** Statistics page Valid Fossil row (Museum Data and Global Data): columns "Subfamilies with fossil species" and "Genera with fossil species", equal to the Fossil list headers; the count check uses the same rule.
- **Brian's words:** | claude/2026-11-06_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-213 · 2026-11-06 · how we work

- **Decision:** Merge allowed with a dated list of known failures (max 7 days per entry).
- **Brian's words:** | claude/2026-11-06_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-214 · 2026-11-06 · releases

- **Decision:** Release 9.3.0 is held until the home page numbers (#327) go out.
- **Brian's words:** | claude/2026-11-06_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** pull request #327

### D-215 · 2026-11-06 · images

- **Decision:** Images column dash on a row means none imaged, separate from the Species dash (Palearctic Acropyga is not fossil-only: valid extant A. paleartica, 4 specimens).
- **Brian's words:** | claude/2026-11-06_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-216 · 2026-11-06 · lists

- **Decision:** A genus list's Fossil view is a list of genera with fossil species; fossil pages never say "living".
- **Brian's words:** "fossil ants are fossil: how can you mention living in the same phrase"
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** definition D-NAM-7; recorded in: defs D-NAM-7

### D-217 · 2026-11-06 · images

- **Decision:** Home page counts valid living ant species, species rank only, and says so; fossil species apart; species with specimens and species imaged follow from it.
- **Brian's words:** | defs D-SP-5, D-SWS-1, D-IMG-5
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-218 · 2026-11-07 07:45 · counts

- **Decision:** Nightly run page for curators and admins: every step with status, start, end, duration, usual time; yellow over 1.5x usual, red when failed; public banner one plain line ("AntWeb is updating its counts, about 30 minutes left"); email to Brian on failure or over 2x usual.
- **Brian's words:** "yes to everything"
- **Reason:** not recorded in the notes.
- **Status:** current (check: dailyUpdate.do is this page)
- **Applied:** recorded in: todo

### D-219 · 2026-11-07 09:23 · lists

- **Decision:** Curated names that have AntWeb specimens get a Map link on the list.
- **Brian's words:** | claude/2026-11-07_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-220 · 2026-11-07 20:26 · API

- **Decision:** API keys: issued automatically, with a registrations list Brian views (who, when, purpose, activity); limits as proposed to start, reviewed with that list; separate AntWeb and AntCat keys, same process; copies of notices to Brian only.
- **Brian's words:** | claude/2026-11-07_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-221 · 2026-11-07 20:26 · API

- **Decision:** AntCat data licence CC BY 4.0; no AntCat grace period (keys enforced from go-live); a very small no-key level (proposed 5/min, 50/day, 25 records); email CAS IT about the CAS IT /v1/ blocker threshold before AntCat go-live.
- **Brian's words:** | claude/2026-11-07_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: 11-09: no-key daily records 1,250; 23 Dec 08:24/08:40: API change nothing yet; a person's name is left out here; kept privately

### D-222 · 2026-11-07 · lists

- **Decision:** Fossil view: lists of genera and subfamilies with fossil species.
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: todo (9.3.0 notes)

### D-223 · 2026-11-07 · design

- **Decision:** User-facing text says "daily update", never "nightly" (AntWeb is global).
- **Brian's words:** "daily update"
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: claude/2026-11-07_session_notes.md

### D-224 · 2026-11-07 · images

- **Decision:** Home page numbers box: specimen records; valid living species (+ fossil); with specimens (%); imaged (%); refreshed by "Run statistics" and the daily update.
- **Brian's words:** | claude/2026-11-07_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-225 · 2026-11-07 · uploads

- **Decision:** Upload summary counts in specimens.
- **Brian's words:** | claude/2026-11-07_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-226 · 2026-11-07 · lists

- **Decision:** Project lists (Fossil Ants, All AntWeb ants): AntCat proxy genus rows with no species on the list are not counted; counts follow the list.
- **Brian's words:** "count like the list" (as noted)
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: claude/2026-11-07_session_notes.md

### D-227 · 2026-11-07 · uploads

- **Decision:** New upload flag "Species column holds a genus name", raised only when AntCat does not know the combination; existing cases are left for the groups' next upload report.
- **Brian's words:** "if they show up on the specimen report we are good"
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: claude/2026-11-07_session_notes.md

### D-228 · 2026-11-07 · releases

- **Decision:** Drafts for Brian (release notes, announcements) go in an editable Claude Doc; announcement posted with Brian's wording.
- **Brian's words:** | claude/2026-11-07_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: 23 Dec 08:40: what Brian must read goes in the chat itself

### D-229 · 2026-11-07 · design

- **Decision:** A daily update page (dailyUpdate.do, JSON form, banner, email) shows each day's run; requires login.
- **Brian's words:** | claude/2026-11-07_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-230 · 2026-11-07 · how we work

- **Decision:** Step 6 order: API keys; imaging progress; search tools (a curator Pheidole heads); bioregion from coordinates, then outliers; charts, then page restyle; content alongside.
- **Brian's words:** | claude/2026-11-07_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: 23 Dec 09:11: no new features until search tools are right; a person's name is left out here; kept privately

### D-231 · 2026-11-07 · names

- **Decision:** Data fix rule used: a wrong old name is not put in original_taxon_name when the daily name update would move it back; it is noted in previous determinations.
- **Brian's words:** | claude/2026-11-07_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-232 · 2026-11-07 · design

- **Decision:** The 05:00 run is the "daily update", never "nightly".
- **Brian's words:** | hww; defs D-OTH-3
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-233 · 2026-11-08 09:10 · API

- **Decision:** A decision on access, security or server operations. Details kept privately.
- **Reason:** kept privately
- **Status:** current
- **Applied:** recorded in: private project note

### D-234 · 2026-11-08 · lists

- **Decision:** A non-ant without a subfamily is filed under "(family)" (or the higher group given as family), never under the ant placeholder "(formicidae)"; a species that only repeats the group, or "_indet_", becomes "(indet)".
- **Brian's words:** | claude/2026-11-08_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-235 · 2026-11-08 · design

- **Decision:** A non-ant specimen page shows its family placeholder as Subfamily and "Not an ant".
- **Brian's words:** | claude/2026-11-08_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-236 · 2026-11-08 · API

- **Decision:** /v3.1/ front door is JSON: status closed, documentation, terms, terms of use, guide for programs (/llms.txt), contact, citation; the 503 links the terms; the API page has a section "Access and terms of use"; texts approved by Brian (revision 2).
- **Brian's words:** | claude/2026-11-08_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-237 · 2026-11-08 · how we work

- **Decision:** Helpers are used when credits are spare.
- **Brian's words:** "engage helpers"
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: claude/2026-11-08_session_notes.md

### D-238 · 2026-11-08 · API

- **Decision:** Drafted, to confirm: /v4/ with keys and limits (429/401), no-key 1,250 records/day, UTC days, 429 for key holders omits "get a key"; apiKey.do registration opens only by a server setting; button-click activation; admin list apiKeys.do with usage and CSV.
- **Brian's words:** | claude/2026-11-08_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: 11-09 decisions

### D-239 · 2026-11-08 · design

- **Decision:** Imaging progress page (imagingProgress.do) linked from home and the statistics page (drafted).
- **Brian's words:** | claude/2026-11-08_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-240 · 2026-11-09 08:31 · API

- **Decision:** A decision on access, security or server operations. Details kept privately.
- **Reason:** kept privately
- **Status:** current
- **Applied:** recorded in: private project note

### D-241 · 2026-11-09 08:40 · places

- **Decision:** A state (adm1) takes its specimens by its country and its name together; specimens with an adm1 and no country no longer count for a state (B26).
- **Brian's words:** "yes"
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: claude/2026-11-09_session_notes.md

### D-242 · 2026-11-09 11:48 · uploads

- **Decision:** The job status page is named "Uploads and data jobs" everywhere; "Your uploads" has a Curate link; Server Status links the running job, shows "Last finished job" and "Image upload in progress"; the "Uptime Fail On Purpose" toggle is removed.
- **Brian's words:** "yes"
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: claude/2026-11-09_session_notes.md

### D-243 · 2026-11-09 11:50 · places

- **Decision:** Agreed in principle: an island country's adm1 is the first level that exists below it (arrondissements; communes where none).
- **Brian's words:** | claude/2026-11-09_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: 11-11/12 islands as own countries; claude/adm1-level-decision-gadm.md (December)

### D-244 · 2026-11-09 12:09 · uploads

- **Decision:** CAS geography fixes go into TaxonWorks: Claude provides the data (specimen, coordinates, derived adm1), a CAS curator enters it; aim is to keep the geolocale manager current from coordinates instead of Statoids/Google lookups; the coordinates-to-places design comes after the API work.
- **Brian's words:** | claude/2026-11-09_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** a person's name is left out here; kept privately

### D-245 · 2026-11-09 · uploads

- **Decision:** During a long daily update, specimen uploads queue and start right after; image uploads are not held.
- **Brian's words:** | claude/2026-11-09_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-246 · 2026-11-09 · how we work

- **Decision:** Merges wait until the daily update has ended (gate reads the daily update status, not only the clock).
- **Brian's words:** | claude/2026-11-09_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: project instructions: merge when dailyUpdate.do shows finished

### D-247 · 2026-11-09 · how we work

- **Decision:** After a week of step times, revisit the longest daily update steps.
- **Brian's words:** "we can't have 4 hrs of daily updates"
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: claude/2026-11-09_session_notes.md

### D-248 · 2026-11-09 · places

- **Decision:** Place list totals are recounted only for changed places, with a full recount weekly (Sunday); when what a list shows changes, the rules version is bumped so all places recount.
- **Brian's words:** | claude/2026-11-09_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-249 · 2026-11-09 · places

- **Decision:** Stray adm1 rows "Martinique" and "Guadeloupe" (no list rows, children or specimens) are deleted with backup in the island cleanup.
- **Brian's words:** "yes"
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: claude/2026-11-09_session_notes.md

### D-250 · 2026-11-09 · API

- **Decision:** A decision on access, security or server operations. Details kept privately.
- **Reason:** kept privately
- **Status:** current
- **Applied:** recorded in: private project note

### D-251 · 2026-11-09 · API

- **Decision:** No-key daily records 1,250; API days reset at midnight UTC.
- **Brian's words:** | claude/2026-11-09_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-252 · 2026-11-09 · design

- **Decision:** Red-flagged specimens: their photos are out of every image count; pages that show photos and the photographer/upload counts are unchanged; a curation view of red flags (CAS first) is to do.
- **Brian's words:** | claude/2026-11-09_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-253 · 2026-11-09 · how we work

- **Decision:** AntCat releases are done like AntWeb's.
- **Brian's words:** | claude/2026-11-09_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-254 · 2026-11-09 afternoon · API

- **Decision:** v3.1 ends when v4 opens (410 signpost); AntCat /v1 stays (its only API; keys are added to it).
- **Brian's words:** | claude/2026-11-09_session_notes_part2.md
- **Reason:** not recorded in the notes.
- **Status:** current (v3.1 data ended on 2026-11-12 and is not reopened: D-605)
- **Applied:** pull request #348 (v4 opened 2026-11-12, D-308); recorded in: notes of 2026-11-09

### D-255 · 2026-11-09 afternoon · API

- **Decision:** API page and llms.txt wording as revised by Brian: CC BY 4.0, no "bulk access", collectionCode no longer accepted; documentation address https://www.antweb.org/api.do everywhere.
- **Brian's words:** | claude/2026-11-09_session_notes_part2.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-256 · 2026-11-09 afternoon · API

- **Decision:** A decision on access, security or server operations. Details kept privately.
- **Reason:** kept privately
- **Status:** current
- **Applied:** recorded in: private project note

### D-257 · 2026-11-09 afternoon · design

- **Decision:** The statistics page counts again after "Update statistics" on a bioregion or museum.
- **Brian's words:** | claude/2026-11-09_session_notes_part2.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-258 · 2026-11-09 afternoon · API

- **Decision:** Registration pages (apiKey.do, apiKeyConfirm.do) stay closed until switched on; admin list apiKeys.do.
- **Brian's words:** | claude/2026-11-09_session_notes_part2.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-259 · 2026-11-09 · places

- **Decision:** An adm1 takes the specimens whose country is its parent and whose adm1 is its name; the same rule for every number, list, view and download of the place.
- **Brian's words:** "The same rule for every number, list, view and download of the place."
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** definition D-SPM-1; recorded in: defs D-SPM-1

### D-260 · 2026-11-09 · API

- **Decision:** When v4 opens, v3.1 ends; no period in which v3.1 still answers data (410 signpost); AntCat /v1 stays and gets keys.
- **Brian's words:** "when v4 opens, v3.1 ends. There is no period in which v3.1 still answers data"
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: project note claude/api-and-browse-login-findings-2026-12-23.md; notes 11-09 part 2

### D-261 · 2026-11-09 · API

- **Decision:** v4 without a key: 25 records an answer, 1,250 a day per address; free key 500 an answer, 50,000 a day; "total=true" without a filter needs a key.
- **Brian's words:** | api-and-browse findings; notes 11-08; todo-now
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-262 · 2026-11-10 08:13 · places

- **Decision:** Fix the place data before the extract goes to the collaborator; by script now, not by waiting for re-uploads.
- **Brian's words:** answer 1
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: place-rules-draft

### D-263 · 2026-11-10 08:13 · API

- **Decision:** What must be reproducible through the API is the country search (United States, Canada, Mexico), not the bioregion; reproducible means the search has a written definition that does not change (the data may evolve; no frozen copy). The definition goes on the API page and in the extract's manifest.
- **Brian's words:** answers 2-3
- **Reason:** not recorded in the notes.
- **Status:** current (check: is the definition on the API page)
- **Applied:** recorded in: place-rules-draft

### D-264 · 2026-11-10 08:13 · uploads

- **Decision:** No country but coordinates: the country is derived from the coordinates (marked as derived). Coordinates in conflict with the stated country: an entry in the upload report for the curator; a stated country is never overwritten.
- **Brian's words:** answer 4
- **Reason:** not recorded in the notes.
- **Status:** current (11-10 16:02 for states (places follow coordinates))
- **Applied:** recorded in: place-rules-draft

### D-265 · 2026-11-10 08:35 · search

- **Decision:** Draft definition of the country search (two points awaited Brian: Hawaii inside United States; conflicts follow the file): stored country = the file's country in AntWeb's valid form; no other filter; islands filed under the country included; no-country records in no search, but counted; conflicts follow the file and go to the upload report.
- **Brian's words:** | claude/2026-11-10_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: afternoon: Hawaii decision

### D-266 · 2026-11-10 12:42 · places

- **Decision:** Coordinates decide, one map, names only as fallback (for records without coordinates); AntWeb fills the state itself at upload and in the daily update, marked "from coordinates"; what the curator wrote is kept and shown. The same values still go to TaxonWorks (as a load file per collecting event) for filtering there.
- **Brian's words:** "I agree with this approach: coordinates decide, one map, names only as fallback, and AntWeb fills the state itself instead of TaxonWorks being corrected by hand. But we still want to add the data to TaxonWorks: we need it to also filter data in TaxonWorks."
- **Reason:** not recorded in the notes.
- **Status:** current (supersedes "suggestions only" and draft rules R1-R6; level by GADM (12-05))
- **Applied:** recorded in: place-authority-design

### D-267 · 2026-11-10 12:50 · uploads

- **Decision:** The Academy's TaxonWorks project keeps Country, adm1, adm2 and BiogeographicRegion as predicates on the collecting event; these are what AntWeb's upload reads. Load file format as the TaxonWorks team gave it; count collecting events, not specimens; where TaxonWorks holds a different bioregion, a separate file for Brian to decide.
- **Brian's words:** "if you can do it that way go for it"
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: place-authority-design

### D-268 · 2026-11-10 13:16 · uploads

- **Decision:** TaxonWorks gets predicates Country, adm1, BiogeographicRegion on the collecting event (not the geographic area), in the TaxonWorks team's load file format, with the collecting event id as eighth column.
- **Brian's words:** "if you can do it that way go for it"
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: claude/2026-11-10_session_notes.md

### D-269 · 2026-11-10 13:24 · places

- **Decision:** Madagascar uses the current regions and is kept up to date (24: Vatovavy, Fitovinany, Ambatosoa added as valid states).
- **Brian's words:** "use 23 regions: we need to keep this up to date" (count corrected to 24 the same hour)
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: place-authority-design

### D-270 · 2026-11-10 15:14 · places

- **Decision:** AntWeb is updated first to the most current country and state names; the TaxonWorks load follows; TaxonWorks' current names are not replaced by AntWeb's older ones.
- **Brian's words:** "It takes me too much to update AntWeb names: we want them updated."
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: claude/2026-11-10_session_notes.md

### D-271 · 2026-11-10 16:02 · places

- **Decision:** Places follow coordinates: a record with coordinates gets the region or state its coordinates fall in, nothing else weighed; a point just off the coast gets the one state within 1 km; the map's current name is AntWeb's valid name; TaxonWorks gets the same values; AntWeb is updated first.
- **Brian's words:** "The rule (Brian 16:02)"
- **Reason:** not recorded in the notes.
- **Status:** current (GADM level decision 12-05/12-07 for the level)
- **Applied:** recorded in: todo-now; place-authority-design

### D-272 · 2026-11-10 · search

- **Decision:** Country search definition: every ant specimen record whose country in AntWeb is the country, in AntWeb's valid form; no other filter; records with no country are in no search and are counted; when coordinates and the stated country conflict, the search follows the stated country and the record goes to the upload report.
- **Brian's words:** "Definitions being written (Brian 11-10)"
- **Reason:** not recorded in the notes.
- **Status:** current (islands part REVERSED 11-11 16:10 (oceanic islands are their own countries))
- **Applied:** recorded in: todo-now

### D-273 · 2026-11-10 · places

- **Decision:** Bioregion: AntWeb's published list and maps are the standard; a valid state with one bioregion or a country with one decides it; record how each specimen's bioregion was set.
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: todo-now

### D-274 · 2026-11-10 · uploads

- **Decision:** A point more than 1 km (or the stated error) outside its stated country, or in the water, is flagged in the upload report; the stated country is kept until the curator settles it; no country but coordinates: derived.
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: todo-now; place-authority-design

### D-275 · 2026-11-10 · places

- **Decision:** Brian's aim: fix place data deficiencies.
- **Brian's words:** "we need to address these data deficiencies ... just need to work on place"
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: place-rules-draft

### D-276 · 2026-11-10 · design

- **Decision:** Do not write inferences as facts in notes to collaborators (drop "it looks as if it was cut short on our side").
- **Brian's words:** answer 5
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: place-rules-draft

### D-277 · 2026-11-10 · places

- **Decision:** Draft rules R1 to R6 (proposed by Claude; Brian's yes to each not recorded in this note): country and state become the valid spelling or valid name of the same place, never a different place; bioregion always derived (state's, else country's); nothing guessed from locality text; every change recorded with old value, new value and reason; a "Place updates" page and a "Place problems" section in the upload report.
- **Reason:** not recorded in the notes.
- **Status:** current (partly built (place fix tool, daily place step); check what is live)
- **Applied:** recorded in: place-rules-draft

### D-278 · 2026-11-10 afternoon · places

- **Decision:** Madagascar: provinces are converted to regions (current regions, 24); Seychelles: La Digue = Inner Islands; new state Outer Islands.
- **Brian's words:** Brian agreed
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: place-authority-design; claude/2026-11-10_session_notes.md

### D-279 · 2026-11-10 morning · downloads and access

- **Decision:** A collaborator (Maël Doré, Ants of the Nearctic) gets the three-country extract (United States, Canada, Mexico) with no fields left out and verified complete; Maël and Brian must be able to make such a request through the API without Claude.
- **Brian's words:** | claude/2026-11-10_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-280 · 2026-11-10 morning · search

- **Decision:** What must be reproducible is the country search: it has a written definition that does not change; the data may evolve; nothing is frozen.
- **Brian's words:** | claude/2026-11-10_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-281 · 2026-11-10 morning · places

- **Decision:** AntWeb's bioregion definitions are the ones published on AntWeb (bioregionCountryList.do and the maps); apply them exactly, do not ask about them; if they cannot be applied, stop and work on the definitions.
- **Brian's words:** "There is no correct bioregion, but we need a definition that can be applied, at least when there is lat long, and hopefully if an island or adm1 is provided."
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: claude/2026-11-10_session_notes.md

### D-282 · 2026-11-10 morning · uploads

- **Decision:** A specimen with coordinates but no country: derive the country; coordinates in conflict with the stated country: an entry in the upload report so the curator verifies it.
- **Brian's words:** | claude/2026-11-10_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-283 · 2026-11-10 morning · design

- **Decision:** Notes and extracts for collaborators state facts and the definition, no inferences; never call a bioregion "correct" or "wrong", say what the definition gives and what it cannot decide.
- **Brian's words:** | claude/2026-11-10_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-284 · 2026-11-10 morning · places

- **Decision:** Realms: excluding Miami from the Nearctic is not practical; find a published regionalization or accept that United States and Nearctic differ, as for Mexico.
- **Brian's words:** | claude/2026-11-10_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-285 · 2026-11-10 morning · places

- **Decision:** Fix the place data by script before an extract is sent, not by waiting for re-uploads; rule used: country = the valid name (old name or a spelling differing only by capitals, accents, blanks); bioregion = the valid state's when it has exactly one, else the country's when it has exactly one, else unchanged.
- **Brian's words:** | claude/2026-11-10_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-286 · 2026-11-10 morning · uploads

- **Decision:** Upload accepts the same country spelling variants (capitals, accents, blanks).
- **Brian's words:** | claude/2026-11-10_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-287 · 2026-11-10 afternoon · design

- **Decision:** Coordinates check tolerance is 1 km (or the specimen's stated error), not 10 km: a point in the water must be flagged.
- **Brian's words:** | claude/2026-11-10_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-288 · 2026-11-10 afternoon · downloads and access

- **Decision:** A collaborator extract holds ants only.
- **Brian's words:** | claude/2026-11-10_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-289 · 2026-11-10 afternoon · places

- **Decision:** Hawaii: country United States and state Hawaii; AntWeb then files the specimen under the island Hawaii, bioregion Oceania.
- **Brian's words:** | claude/2026-11-10_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-290 · 2026-11-10 afternoon · places

- **Decision:** Place name pairs are tested with data (AntWeb's own georeferenced specimens), not approved by hand.
- **Brian's words:** | claude/2026-11-10_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-291 · 2026-11-10 late · places

- **Decision:** Accurate shape files are required.
- **Brian's words:** "We need accurate shape files: you need to find them."
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: claude/2026-11-10_session_notes.md

### D-292 · 2026-11-10 · design

- **Decision:** "Update statistics" on a place also recounts its Subfamilies, Genera, Species numbers.
- **Brian's words:** | claude/2026-11-10_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-293 · 2026-11-10 · how we work

- **Decision:** Read every "Should fix" item of the automatic review before a merge, whatever the gate says; do not ask Brian to approve what data can test.
- **Brian's words:** | claude/2026-11-10_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-294 · 2026-11-10 · places

- **Decision:** Country names are the current names; an old name is kept as a not-valid place pointing to the current one, never deleted (11-19).
- **Brian's words:** "the most current name is the valid name"
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** definition D-PL-1; recorded in: defs D-PL-1

### D-295 · 2026-11-10 /11 · API

- **Decision:** Country search: every ant specimen whose country in AntWeb is that country; an island that is its own country is not part of its parent. TEST: country=Hawaii; country=Galapagos Islands (763 ants without a key on 11-12).
- **Brian's words:** "Country search: every ant specimen record whose country in AntWeb is the country."
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** definition D-SPM-4; recorded in: defs D-SPM-4; todo-now

### D-296 · 2026-11-11 09:47 · how we work

- **Decision:** The daily update is changed stage by stage.
- **Brian's words:** "I prefer stage by stage on this"
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: todo-now

### D-297 · 2026-11-11 11:20 · downloads and access

- **Decision:** GBIF and Lens get medium-size image addresses only (static.antweb.org ..._med.jpg) for every image; no rights-holder change; no opening in the shield; Brian does not want his time spent on GBIF/Lens details.
- **Brian's words:** "simpler not to" (rights holder)
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** pull request #343; recorded in: todo-now (#343)

### D-298 · 2026-11-11 16:10 · places

- **Decision:** An oceanic island or archipelago with its own ant fauna is its own country in AntWeb; its specimens never count toward the political parent; continental-shelf islands stay adm1s; the list is explicit and Brian's. This round: Hawaii and Galapagos Islands. The parent's page carries a note ("Hawaii has its own page and is not counted here.").
- **Brian's words:** "An oceanic island or archipelago with its own ant fauna is its own country in AntWeb. Its specimens never count toward the political parent. Test: would you put it in the same key as the parent?"
- **Reason:** not recorded in the notes.
- **Status:** current (reverses 11-10 (Hawaii under United States))
- **Applied:** definition D-PL-3; recorded in: todo-now; rules; defs D-PL-3

### D-299 · 2026-11-11 · places

- **Decision:** AntWeb keeps Mauritius, Reunion, Rodrigues, Mayotte as separate countries on purpose; GBIF conformity is not a goal.
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: todo-now

### D-300 · 2026-11-11 · lists

- **Decision:** Valid species first, then with morphospecies, on every list; every number is the header of the list it opens; no "living" on the fossil page. Fossil Ants and the AntCat list get the views Valid and Curated.
- **Brian's words:** "Brian's rule"
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: todo-now

### D-301 · 2026-11-11 · design

- **Decision:** The Daily update page is an admin report, linked first in the admins' Reports and on the Technical page; every curator or admin page must have a way in (test).
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** pull request #342; recorded in: todo-now (#342)

### D-302 · 2026-11-11 · counts

- **Decision:** A real count-check difference turns the Count check step yellow and emails the admins (known findings excluded).
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: todo-now

### D-303 · 2026-11-11 · places

- **Decision:** Valid species first, then the line with morphospecies, same lines, order and links on every place page.
- **Brian's words:** "We want valid species first - that is the rule for all lists, after that is with morpho - like in all the lists."
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** definition D-SP-3; recorded in: defs D-SP-3

### D-304 · 2026-11-11 · design

- **Decision:** Fossil pages never say "living".
- **Brian's words:** "fossil ants are fossil: how can you mention living in the same phrase"
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** definition D-NAM-7; recorded in: defs D-NAM-7

### D-305 · 2026-11-12 06:50 · design

- **Decision:** Owned by = the owning institution (decides the museum page); Located at = the collection where the specimen is held; Specimen notes = the specimen's state (not found, damaged, on loan). No display change.
- **Brian's words:** sent to a curator 11-12
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: todo-now; a person's name is left out here; kept privately

### D-306 · 2026-11-12 14:11 · places

- **Decision:** Endemics count AntCat names too: a valid name on exactly one country's list is endemic whatever the row's source (Galapagos Islands 10 becomes 28). A name AntCat files in an island goes on the island's list only.
- **Brian's words:** "NO use Antcat names too"
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: todo-now

### D-307 · 2026-11-12 14:11 · places

- **Decision:** Endemic: on that place's list and no other of its kind, whatever the row's source; names AntCat places only there count too. TEST: Galapagos Islands goes from 10 to 28.
- **Brian's words:** "NO use Antcat names too"
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** definition D-END-1; recorded in: rules; todo-now; defs D-END-1

### D-308 · 2026-11-12 18:00 · API

- **Decision:** API v4 is open on production; v3.1 data routes answer 410; registration for free keys is open; v4 is ants only by default on routes that read specimens by place (allFamilies=true for the rest); total=true without a filter needs a key; the country filter compares the stored country.
- **Reason:** not recorded in the notes.
- **Status:** current (confirmed by D-605)
- **Applied:** pull request #348; recorded in: todo-now (#348)

### D-309 · 2026-11-12 · lists

- **Decision:** A genus stays on a list only with a species row or a specimen of it there; red-flagged specimens do not keep a genus; no list row is deleted when the record of its removal cannot be written.
- **Brian's words:** list design rules 11-02, transparency rule 11-03
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** pull request #346, #347; recorded in: todo-now (#346, #347)

### D-310 · 2026-11-13 15:31 · API

- **Decision:** Free keys keep total=true counted to the end; watch the API keys page for abuse (revoke, or keep unlimited counts for collaborator/admin keys). Counts are limited to 3 s without a key, 20 s with.
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** pull request #353; recorded in: todo-now (#353)

### D-311 · 2026-11-13 ~16:00 · downloads and access

- **Decision:** AntCat: no New user form (sign-up is the way in); the developer page and the three Turbo Native routes are removed; AntCat API keys are ON in production (lists need a key; /v1/taxa/429011 answers without).
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: todo-now (AntCat #1612, #1599)

### D-312 · 2026-11-13 18:20 · places

- **Decision:** FMNH no longer uploads, so AntWeb fixes its Galapagos specimens itself (25 moved to Galapagos Islands, with backup).
- **Brian's words:** "FMNH no longer uploads, fix them" (as the note reports)
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: todo-now

### D-313 · 2026-11-13 · API

- **Decision:** A non-ant specimenCode under the ants-only default gets a familiesNote in metaData.
- **Reason:** not recorded in the notes.
- **Status:** current (Family field decision of 23 Dec 09:10 (same idea on filters.do))
- **Applied:** pull request #353; recorded in: todo-now (#353)

### D-314 · 2026-11-14 06:53 · images

- **Decision:** Label-only specimens on species images pages: alternative B. Shown in both views (all of AntWeb and place only), after the imaged specimens of their group, cell "Label only", first label in head/profile/dorsal views; never counted as imaged; the note counts them apart.
- **Brian's words:** "I have to go with alternative B to make sure these label images are shown: from a user perspective, seeing a label image is useful at times and easy to skip over when not needed"
- **Reason:** not recorded in the notes.
- **Status:** current (consistent with the image definitions restated 23 Dec)
- **Applied:** pull request #356; definition D-IMG-9; recorded in: todo-now (#356); todo-now; defs D-IMG-9

### D-315 · 2026-11-14 15:15 · how we work

- **Decision:** Coordination board between the chats: each chat reads it at the start of each turn and before any staging deploy; every background wait gets a fallback wake-up.
- **Reason:** not recorded in the notes.
- **Status:** current (project instructions)
- **Applied:** recorded in: todo-now

### D-316 · 2026-11-14 · design

- **Decision:** Data extract admin page (dataExtract.do): ants only; the two valid country names with a comma are taken whole, picked or typed. Extracts for collaborators are made by an admin (Maël Doré: 198,786 specimens).
- **Brian's words:** Brian's yes 15:48 for the production test
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** pull request #355, #356; recorded in: todo-now (#355, #356)

### D-317 · 2026-11-15 09:19 · places

- **Decision:** Madagascar: the 24 regions are live; the 6 provinces are not live (still valid; pages open by link; uploads still load); Vatovavy Fitovinany is not valid.
- **Brian's words:** "do all three"
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: todo-now

### D-318 · 2026-11-16 08:46 · places

- **Decision:** Madagascar province leftovers, option A: non-CAS specimens with coordinates are moved from the province to the region of their coordinates (902 moved); CAS ones go through TaxonWorks or a CAS curator.
- **Brian's words:** option A
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: todo-now; a person's name is left out here; kept privately

### D-319 · 2026-11-16 · how we work

- **Decision:** Emails to curators: short, what is wrong and what to do; plain "Galapagos" (no accent). One batch PR per staging run.
- **Brian's words:** "Brian's rule (11-16)"
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: todo-now

### D-320 · 2026-11-16 · API

- **Decision:** /v4/images gives photographer and uploader (with ids and links) and static image addresses (a colleague, AntWiki).
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** pull request #364; recorded in: todo-now (#364); a person's name is left out here; kept privately

### D-321 · 2026-11-17 17:51 · releases

- **Decision:** The release gate is a required GitHub check on master (admins can bypass).
- **Brian's words:** "yes"
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: claude/2026-11-18_session_notes.md

### D-322 · 2026-11-18 12:10 · design

- **Decision:** a researcher's error list is handled in stages: stage 1 the CAS fixes in a doc for a CAS curator (caste checks, swapped photo pairs, scale bars); stage 2 later the 453 scale-bar cases and the 30 non-CAS caste records to their curators.
- **Brian's words:** | claude/2026-11-18_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** a person's name is left out here; kept privately

### D-323 · 2026-11-18 19:51 · how we work

- **Decision:** Brian asked to merge the same night: daily-update code may be checked by an admin-started full run on staging instead of waiting for 05:00.
- **Brian's words:** | claude/2026-11-18_session_notes_part2.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-324 · 2026-11-18 · places

- **Decision:** Long-term goal: one curated shape file for adm0 and adm1 (including islands), kept by AntWeb and used by AntWeb and TaxonWorks; boxes and centres computed from shapes, never typed; "inside the shape" replaces "inside the box". Interim: wrong boxes are set from shapes before curators change more data on the report's advice.
- **Brian's words:** "if we had a curated shape file for adm1s and adm0 (including islands) we could also use that in TW to determine our GA ... it is really the best long term solution: otherwise we need to maintain our own predicates in the system."
- **Reason:** not recorded in the notes.
- **Status:** for later (on the later list (no new features, 23 Dec))
- **Applied:** recorded in: place-authority-design

### D-325 · 2026-11-18 · how we work

- **Decision:** Page speed: keep the 4 s limit in the production speed check.
- **Brian's words:** | claude/2026-11-18_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-326 · 2026-11-18 · design

- **Decision:** a CAS curator can fix any image (any collection), but specimen/caste data only for CAS.
- **Brian's words:** | claude/2026-11-18_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** a person's name is left out here; kept privately

### D-327 · 2026-11-18 · uploads

- **Decision:** State bounding boxes that wrongly flag specimens in upload reports are corrected from shapes (Betsiboka, Analanjirofo, then 24 more); long term the curated shape file replaces boxes.
- **Brian's words:** | claude/2026-11-18_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-328 · 2026-11-18 evening · search

- **Decision:** The Advanced Search result title says how each box was searched ("contains", "is not", "is one of N codes").
- **Brian's words:** | claude/2026-11-18_session_notes_part2.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-329 · 2026-11-18 evening · API

- **Decision:** API /specimens and /geoSpecimens (and v4) give lifeStageAnts and mixedLifeStage for specimens whose life stage names more than one caste.
- **Brian's words:** | claude/2026-11-18_session_notes_part2.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-330 · 2026-11-18 evening · design

- **Decision:** Daily update has a "Box check" step listing states whose stored box flags at least 10 and 20% of their own specimens: step goes yellow, one email, admin alert at most weekly.
- **Brian's words:** | claude/2026-11-18_session_notes_part2.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-331 · 2026-11-18 evening · counts

- **Decision:** Daily update page shows the count check as "Check after the update" and gives the update's own time up to its start.
- **Brian's words:** | claude/2026-11-18_session_notes_part2.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-332 · 2026-11-18 evening · design

- **Decision:** Log Manager links the Antweb Info Log. Query Manager has "possibleDuplicateSpecimenCodes" (codes equal once case, punctuation, a short suffix and leading zeros are ignored).
- **Brian's words:** | claude/2026-11-18_session_notes_part2.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-333 · 2026-11-18 evening · design

- **Decision:** The "Museums populated" line says "N specimens changed museum"; a specimen's museum comes from ownedBy, last museum in code order wins (unchanged rule, one pass).
- **Brian's words:** | claude/2026-11-18_session_notes_part2.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-334 · 2026-11-19 16:00 · releases

- **Decision:** AntCat: GitHub requires the release gate on master.
- **Brian's words:** "yes"
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: claude/2026-11-19_session_notes.md

### D-335 · 2026-11-19 19:12 · places

- **Decision:** States follow the current administrative units; do not ask, take the current units, update about once a year (Norway's 15 counties of 2024, Nepal's 7 provinces, Iceland 8, Oman 11).
- **Brian's words:** "no real biological questions here ... follow as much as possible where the current data suggests: adm1s will keep changing; we need to just keep updating them; maybe like once a year"
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: claude/2026-11-19_session_notes.md

### D-336 · 2026-11-19 · downloads and access

- **Decision:** The Daily update page is for administrators only; its JSON stays public.
- **Brian's words:** | claude/2026-11-19_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-337 · 2026-11-19 · uploads

- **Decision:** The upload stores the valid state for an old state name or another spelling ("Nimba County" -> Nimba, "grand-est" -> Grand Est), with a report section "State stored under AntWeb's name".
- **Brian's words:** | claude/2026-11-19_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-338 · 2026-11-19 · search

- **Decision:** Compare results lists every chosen specimen; one without images of the views says "No image of these views for this specimen."
- **Brian's words:** | claude/2026-11-19_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: 23 Dec 09:00: show a ventral/field/other image with the view named instead of an empty column

### D-339 · 2026-11-19 · names

- **Decision:** Geolocale Manager refuses a new second valid state written alike (making valid, rename, move); the daily box check lists such pairs ("DUPLICATE STATES"), yellow.
- **Brian's words:** | claude/2026-11-19_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-340 · 2026-11-19 · places

- **Decision:** Guadeloupe and Martinique: the arrondissements are the states (Pointe-à-Pitre, Basse-Terre; Fort-de-France, Le Marin, Saint-Pierre, La Trinité); state "Martinique" made not valid.
- **Brian's words:** | claude/2026-11-19_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: 11-11/12 islands rule in list design rules; December adm1 level decision (GADM)

### D-341 · 2026-11-19 · places

- **Decision:** Duplicate valid states (339 pairs) become old names (synonyms) of the kept state and their specimens move; 19:01 yes to batch 4: Denmark Danish names kept, Krung Thep Maha Nakhon -> Bangkok, Autonomous Region in Muslim Mindanao -> ARMM, Norway "Fylke"/"county" copies.
- **Brian's words:** "yes"
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: claude/2026-11-19_session_notes.md

### D-342 · 2026-11-19 · places

- **Decision:** Old coarser units (Kenya provinces, UK nations, Ireland provinces, Philippine regions, Uganda regions, etc.) are converted to current states by coordinates, then the emptied coarse units are made not valid; Thailand "Changwat" is not a state: make it not valid.
- **Brian's words:** | claude/2026-11-19_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: claude/uk-adm1-hierarchy-change.md, claude/adm1-level-decision-gadm.md (December)

### D-343 · 2026-11-19 · API

- **Decision:** Noted as fact that day: AntWeb API v3.1 has ended; valid states are read from the country pages or the database.
- **Brian's words:** | claude/2026-11-19_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current (confirmed by D-605)
- **Applied:** recorded in: notes of 2026-11-19

### D-344 · 2026-11-20 · places

- **Decision:** States (adm1) adopt ISO 3166-2 and follow ISO's names as written, long ones too; review about once a year; the site explains that names follow ISO.
- **Brian's words:** "we just follow their usage"
- **Reason:** not recorded in the notes.
- **Status:** current (claude/adm1-level-decision-gadm.md (December) for the level)
- **Applied:** recorded in: claude/2026-11-20_session_notes.md

### D-345 · 2026-11-20 · places

- **Decision:** For countries written in another script (Egypt, Russia, Thailand, Iran, India and others) the state keeps an English name and the ISO form becomes an old name; Latin-script countries take ISO's name.
- **Brian's words:** | claude/2026-11-20_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-346 · 2026-11-20 · places

- **Decision:** Not changed to ISO: Madagascar (ISO has the six provinces; AntWeb uses the 24 regions) and the Central African Republic (ISO has the pre-2020 prefectures).
- **Brian's words:** | claude/2026-11-20_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-347 · 2026-11-20 · places

- **Decision:** Store the two- and three-letter ISO country codes and the states' ISO codes.
- **Brian's words:** | claude/2026-11-20_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-348 · 2026-11-20 · lists

- **Decision:** Place lists hold each state once (Panama doubling fixed); spelling-only states go to their own upload report section.
- **Brian's words:** | claude/2026-11-20_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-349 · 2026-11-20 · places

- **Decision:** Follows ISO as written: Veracruz de Ignacio de la Llave, Pwani merged into Coast, Wilayah Persekutuan Kuala Lumpur, Pulau Pinang; KwaZulu-Natal kept; Lithuania's states are the 60 municipalities; Czech states are the kraj regions.
- **Brian's words:** | claude/2026-11-20_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: 11-21: Bern, not Berne

### D-350 · 2026-11-20 · places

- **Decision:** A state project (e.g. washingtondcants) finds a renamed state through its old name.
- **Brian's words:** | claude/2026-11-20_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-351 · 2026-11-20 late · releases

- **Decision:** No release notes until the whole round of place updates is done, about two weeks; the road map doc's Step 6 list is the to-do for the place work.
- **Brian's words:** | claude/2026-11-20_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-352 · 2026-11-21 · uploads

- **Decision:** Upload report: a country or adm1 AntWeb recognizes under another name or spelling goes in its own group "Recognized under AntWeb's place names (nothing to fix)" with its own tile, not counted as corrected; headings say adm1, not State.
- **Brian's words:** "I don't think we should tell uploaders to change their data if we recognize their adm1s"
- **Reason:** not recorded in the notes.
- **Status:** current (replaces 11-19 section "State stored under AntWeb's name")
- **Applied:** recorded in: claude/2026-11-21_session_notes.md

### D-353 · 2026-11-21 · design

- **Decision:** The word on the site is "adm1", not "State".
- **Brian's words:** | claude/2026-11-21_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-354 · 2026-11-21 · places

- **Decision:** English names for the states of 25 countries written in another script (Attica, Isfahan, Basra, Muscat, Moscow); Bern, not Berne; accents dropped to the English spelling (Hyogo, Mazandaran, Fars).
- **Brian's words:** | claude/2026-11-21_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-355 · 2026-11-21 · places

- **Decision:** Country page line "Adm1 names follow ISO 3166-2."; not shown for islands, countries with no ISO code, the 49 codes ISO gives no subdivisions (Réunion, Puerto Rico ...) and Kosovo.
- **Brian's words:** | claude/2026-11-21_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-356 · 2026-11-21 · places

- **Decision:** Empty states ISO does not have are retired only after Brian reviews the retire list (species lists checked first).
- **Brian's words:** | claude/2026-11-21_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-357 · 2026-11-21 · uploads

- **Decision:** TaxonWorks: once AntWeb's adm1 names are done, Claude prepares an Excel sheet of CAS adm1 values that differ from AntWeb's names, with a prompt; Brian sends it to the TW project.
- **Brian's words:** | claude/2026-11-21_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-358 · 2026-11-21 · places

- **Decision:** Pages say "adm1", not "State".
- **Brian's words:** | defs D-PL-2
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-359 · 2026-11-21 · design

- **Decision:** "adm1", not "State".
- **Brian's words:** | defs D-PL-2
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-360 · 2026-11-22 · places

- **Decision:** A stored adm1 that is a valid adm1 of the country is never overwritten from coordinates: the label is right, the coordinates are in doubt (North Grimston).
- **Brian's words:** | claude/2026-11-24_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: 11-25 rule 2 covers not-known adm1s only

### D-361 · 2026-11-24 · places

- **Decision:** The daily place step runs in apply mode (09:10): it writes adm1 from coordinates, at most 5,000 a day, with a backup table per day; countries with doubtful boundary files are held on a skip list (Fiji, Belize until checked).
- **Brian's words:** | claude/2026-11-24_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-362 · 2026-11-24 · releases

- **Decision:** The release gate opens inside 04:45 to 08:15 once today's daily update has ended.
- **Brian's words:** | claude/2026-11-24_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-363 · 2026-11-24 · places

- **Decision:** Madagascar: every former province is replaced by its region (in TaxonWorks too); DIANA/SAVA written Diana, Sava; country names Czechia, Democratic Republic of the Congo, Türkiye.
- **Brian's words:** | claude/2026-11-24_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-364 · 2026-11-24 · uploads

- **Decision:** AntWeb's check of AntCat names is the upload report section "Recognized invalid species"; weekly AntCat to TaxonWorks diff agreed (Sundays).
- **Brian's words:** | claude/2026-11-24_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-365 · 2026-11-24 · lists

- **Decision:** 515 empty states that ISO does not have were retired; the ISO line is on country pages.
- **Brian's words:** | claude/2026-11-24_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-366 · 2026-11-25 17:41 ET · places

- **Decision:** Rule 2: when the stored adm1 is not a known unit and the specimen has coordinates, the daily step sets the adm1 from the point and the original text stays in adm1_verbatim.
- **Brian's words:** "yes"
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: claude/2026-11-25_session_notes.md

### D-367 · 2026-11-25 (restated 12-05) · places

- **Decision:** United Kingdom: adm1s are counties and districts; the four nations are not valid adm1s.
- **Brian's words:** "Brian 11-25"
- **Reason:** not recorded in the notes.
- **Status:** replaced by D-393 (SUPERSEDED 12-05 evening: nations are the adm1s, counties the adm2s)
- **Applied:** recorded in: notes 12-05

### D-368 · 2026-11-25 · how we work

- **Decision:** A decision on access, security or server operations. Details kept privately.
- **Reason:** kept privately
- **Status:** current
- **Applied:** recorded in: private project note

### D-369 · 2026-11-25 · places

- **Decision:** United Kingdom: counties and districts are the adm1s; England, Scotland, Wales, Northern Ireland are not.
- **Brian's words:** | claude/2026-11-25_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: claude/uk-adm1-hierarchy-change.md, claude/adm1-level-decision-gadm.md (December)

### D-370 · 2026-11-25 · places

- **Decision:** Coarser units given up are marked not valid and kept in the table (57 units: Uganda, Kenya, Dominican Republic, Philippines, Morocco, Fiji, Malawi, Ireland, Nepal); Madagascar's six provinces stay valid, not live.
- **Brian's words:** | claude/2026-11-25_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-371 · 2026-11-25 · places

- **Decision:** An empty adm1 within 1 km of a border, or within a stated error under 50 km, gets the adm1 of its point; the flag stays.
- **Brian's words:** "yes"
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: claude/2026-11-25_session_notes.md

### D-372 · 2026-11-25 · places

- **Decision:** Antwerpen is a valid adm1 of Belgium; old row Antwerp points to it.
- **Brian's words:** | claude/2026-11-25_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-373 · 2026-11-25 · design

- **Decision:** Notes to curators are written as: what AntWeb uses, what their file has, where the data goes; no foreign administrative terms without the AntWeb field (EcoFog: Guadeloupe adm1 Basse-Terre, Pointe-à-Pitre; Martinique adm1 Fort-de-France, La Trinité, Le Marin, Saint-Pierre; adm2 is the municipality).
- **Brian's words:** | claude/2026-11-25_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-374 · 2026-11-25 · places

- **Decision:** A state's box is corrected only when AntWeb's box lies inside the boundary file's shape and is much smaller, or does not cover it; never when the file's shape is the smaller one.
- **Brian's words:** | claude/2026-11-25_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-375 · 2026-11-25 evening · places

- **Decision:** Rule 2 detail: a stored adm1 with no adm1 row of the country (case, accents and spaces do not count) is read and proposed like an empty one; a country without states is left alone.
- **Brian's words:** | claude/2026-11-25_session_notes_part2.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-376 · 2026-11-25 evening · uploads

- **Decision:** Uploads that are not UTF-8 are refused (since 2026-10-28); accents damaged before the upload get their own upload report section.
- **Brian's words:** | claude/2026-11-25_session_notes_part2.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-377 · 2026-11-27 · uploads

- **Decision:** Curators are told at upload: damaged accents (with the file's own column names) and place problems (unknown adm1, coordinates outside the country or adm1) appear in the upload report, the status page and the summary of the upload-complete email; the unknown-adm1 heading asks for no fix (AntWeb sets the adm1 from the coordinates).
- **Brian's words:** | claude/2026-11-28_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-378 · 2026-11-28 · places

- **Decision:** French Guiana is placed by commune (IGN file in the repo); Saint-Georges arrondissement = Camopi, Ouanary, Régina, Saint-Georges, the rest stays Cayenne; Guadeloupe and Martinique are placed automatically; Oman, American Samoa, Monaco stay held.
- **Brian's words:** | claude/2026-11-28_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-379 · 2026-11-28 · places

- **Decision:** Count check: places the daily place step moved specimens to or from after the daily count are shown as pending, not as differences.
- **Brian's words:** | claude/2026-11-28_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-380 · 2026-11-28 · how we work

- **Decision:** An automatic review that keeps finding smaller edge cases is stopped when two reviews ask for opposite fixes, and this is said.
- **Brian's words:** | claude/2026-11-28_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-381 · 2026-11-29 · images

- **Decision:** Geolocale lists' Images counts are read in one query per kind of place, imaged specimens only; numbers must not change (accented adm1 names such as Atlántico included).
- **Brian's words:** | claude/2026-11-30_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: 23 Dec 08:44: settled image definitions (Images = of the ant, any non-label view)

### D-382 · 2026-11-30 · uploads

- **Decision:** Red-flag curation view: list, filter, download (curators see their group, administrators all); fixes are made in the source data and the next upload clears the flag.
- **Brian's words:** | claude/2026-11-30_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-383 · 2026-11-30 · design

- **Decision:** A group short name is required for every group; groups without one are listed on the groups page.
- **Brian's words:** | claude/2026-11-30_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-384 · 2026-11-30 · places

- **Decision:** Blank bioregions: fix now the specimens whose adm1 has one bioregion (329), and the daily place step fills a blank bioregion from the state it writes; adm1s with two bioregions and specimens with only coordinates wait for the curated shape file (AntWeb has no bioregion boundaries as data).
- **Brian's words:** "go ahead" (as noted)
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: claude/2026-11-30_session_notes.md

### D-385 · 2026-11-30 · places

- **Decision:** SAM-HYM-C027950 (Crematogaster malahelo paratype, Kaloy) moved from the old province Antananarivo to Analamanga, the adm1 of the CAS Kaloy specimens.
- **Brian's words:** | claude/2026-11-30_session_notes.md
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-386 · 2026-12-05 19:55 · places

- **Decision:** GADM level 1 is the reference for which level is adm1; ISO 3166-2 for how names are written; where they disagree on the level (Slovenia, Malta) follow GADM. Stay as they are: Philippines, Malawi, Saint Kitts and Nevis. To move by the UK recipe: Belgium, Fiji, Azerbaijan, Slovenia, Malta, Lithuania, Latvia, Kosovo.
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: notes 12-06; adm1-level-decision-gadm

### D-387 · 2026-12-05 · how we work

- **Decision:** Brian agreed to items 1-4 of CAS IT's development-process email: test-first gate check, standing rule, real-browser tests; the sheet, standby and agents are left out.
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: notes 12-05; a person's name is left out here; kept privately

### D-388 · 2026-12-05 · how we work

- **Decision:** The only escape from the test-first check is a comment from Brian's account "Test-first: exempt (Brian <date>: <words>)"; Claude never writes one without Brian's words.
- **Reason:** not recorded in the notes.
- **Status:** current (standing rules of 12-06 add automatic passes)
- **Applied:** recorded in: notes 12-05

### D-389 · 2026-12-05 · API

- **Decision:** A decision on access, security or server operations. Details kept privately.
- **Reason:** kept privately
- **Status:** current
- **Applied:** recorded in: private project note

### D-390 · 2026-12-05 · how we work

- **Decision:** A decision on access, security or server operations. Details kept privately.
- **Reason:** kept privately
- **Status:** current
- **Applied:** recorded in: private project note

### D-391 · 2026-12-05 · design

- **Decision:** On bioregionCountryList.do, a country's variants are labelled "other names of the country:", so they are not read as accepted adm1s.
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** pull request #428; recorded in: notes 12-05 (#428)

### D-392 · 2026-12-05 · places

- **Decision:** adm0, adm1, adm2 are a place hierarchy: whatever is the adm0, the next level down is its adm1.
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: notes 12-06

### D-393 · 2026-12-05 /06 · places

- **Decision:** United Kingdom: the four nations are the adm1s; counties and districts are adm2s (223 adm2 rows); a county name such as Kent resolves to its nation.
- **Reason:** not recorded in the notes.
- **Status:** current (replaces 11-25)
- **Applied:** pull request #428, #430; recorded in: notes 12-06 (#428, #430)

### D-394 · 2026-12-05 · places

- **Decision:** Channel Islands and Isle of Man are not part of the UK (left as retired rows). Open: retire the country row "Channel Islands" (Jersey and Guernsey exist).
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: notes 12-06

### D-395 · 2026-12-05 · design

- **Decision:** Every page carries og:site_name "AntWeb" and og:type "website" (for Wikipedia's Citoid).
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** pull request #429; recorded in: notes 12-06 (#429)

### D-396 · 2026-12-05 /06 · places

- **Decision:** Adm0, adm1, adm2 are a hierarchy; GADM level 1 is the adm1 (exceptions recorded: Madagascar, Finland, Luxembourg, Nepal, Taiwan, Greece, Sri Lanka stay); ISO 3166-2 decides the spelling; coordinates decide when a record's adm1 disagrees; Channel Islands row kept.
- **Brian's words:** "adm0 adm1 adm2 are place hierarchies: if UK = adm0 then I think Wales has to be adm1."
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** definition D-PL-2; recorded in: defs D-PL-2; todo (12-07); project note claude/adm1-level-decision-gadm.md (not read)

### D-397 · 2026-12-05 · API

- **Decision:** A decision on access, security or server operations. Details kept privately.
- **Reason:** kept privately
- **Status:** current
- **Applied:** recorded in: private project note

### D-398 · 2026-12-06 04:13 · uploads

- **Decision:** Upload: another name of an adm2 resolves to the adm2; a unit written in the Adm1 column is stored as the adm2 whatever the file's adm2 holds (a finer place there is dropped and reported).
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** pull request #432; recorded in: notes 12-06 part 2 (#432)

### D-399 · 2026-12-06 04:39 · places

- **Decision:** Belgium: 3 adm1s (Région de Bruxelles-Capitale, Région wallonne, Vlaams Gewest); the 10 provinces are adm2s.
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: notes 12-06 part 2

### D-400 · 2026-12-06 04:39 · places

- **Decision:** Fiji: 5 adm1s (Central, Eastern, Northern, Western, Rotuma); the 14 provinces are adm2s.
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: notes 12-06 part 2

### D-401 · 2026-12-06 08:56 Madagascar · how we work

- **Decision:** Standing rules for the test-first check: a docs-only or tests-only PR passes; a Dependabot PR that changes only dependency files passes without his yes; an e2e-only PR passes on a red staging run with master's code; a PR that changes the check itself still needs his exemption comment. He does not want to be asked for a yes all the time.
- **Brian's words:** "I agree with the Table so a YES to those rules"
- **Reason:** not recorded in the notes.
- **Status:** current (merge rule by class of 23 Dec governs merges)
- **Applied:** recorded in: notes 12-06

### D-402 · 2026-12-06 12:13 · places

- **Decision:** Azerbaijan 10, Kosovo 7, Latvia 5, Lithuania 10, Malta 5, Slovenia 12 valid adm1s at GADM level 1; names: Lithuania's counties as ISO writes them, the other five GADM's names.
- **Brian's words:** "looks good to me"
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: notes 12-06 parts 2 and 3

### D-403 · 2026-12-06 12:21 · places

- **Decision:** Kalimantan Timur's box is right; the flagged specimens lie in Kalimantan Utara (split off 2012). An admin note "box checked 2026-12-06" stops the email listing it; upload reports still tell the collections. Asking JTLC and FMNH to change the adm1 is an email by Brian, not during a burst of changes.
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: notes 12-06 part 3

### D-404 · 2026-12-06 · places

- **Decision:** The daily place step skips the nine countries moved by hand: United Kingdom, Belgium, Fiji, Azerbaijan, Kosovo, Latvia, Lithuania, Malta, Slovenia.
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** pull request #434; recorded in: notes 12-06 part 2 (#434)

### D-405 · 2026-12-06 · places

- **Decision:** An adm1's bounding box is built from its units only when every unit has a box; a box from some units is worse than none.
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: notes 12-06 parts 2 and 3

### D-406 · 2026-12-06 · design

- **Decision:** The phrase is "bounding box"; the bounding box email is in plain words and sent once per list of places.
- **Brian's words:** Brian approved the wording
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** pull request #435; recorded in: notes 12-06 part 2 (#435)

### D-407 · 2026-12-06 · how we work

- **Decision:** A decision on access, security or server operations. Details kept privately.
- **Reason:** kept privately
- **Status:** current
- **Applied:** recorded in: private project note

### D-408 · 2026-12-06 · API

- **Decision:** Observed: the v4 API lets an anonymous caller make about 5 specimen requests in a row (then 429), 25 records each.
- **Reason:** not recorded in the notes.
- **Status:** replaced by D-583 (API analysis of 23 Dec)
- **Applied:** recorded in: notes 12-06 part 3

### D-409 · 2026-12-07 06:01 Madagascar · downloads and access

- **Decision:** A decision on access, security or server operations. Details kept privately.
- **Reason:** kept privately
- **Status:** current
- **Applied:** recorded in: private project note

### D-410 · 2026-12-07 · how we work

- **Decision:** A decision on access, security or server operations. Details kept privately.
- **Reason:** kept privately
- **Status:** current
- **Applied:** recorded in: private project note

### D-411 · 2026-12-07 · how we work

- **Decision:** The automatic review does not converge: merge on "No blocking issues" once the should-fix points are fixed or answered; do not chase every new round.
- **Reason:** not recorded in the notes.
- **Status:** current (merge rule by class, 23 Dec)
- **Applied:** recorded in: notes 12-07 (lesson)

### D-412 · 2026-12-07 · design

- **Decision:** Slow species pages were Brian's objective 1: species pages load specimens in batches (500 codes a query); content unchanged. The page's size (a row per specimen, 2,000 listed) is not changed; paging the specimen list would be a design change.
- **Brian's words:** "objective 1"
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** pull request #437; recorded in: notes 12-07 (#437)

### D-413 · 2026-12-07 · design

- **Decision:** "Cite this page" must take clicks on desktop; the citation uses the taxon's own address (taxon.getUrl()), not the visited address; no double slash in hierarchy links.
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** pull request #439, #441; recorded in: notes 12-07 part 2 (#441, from a designer's #439); a person's name is left out here; kept privately

### D-414 · 2026-12-07 · design

- **Decision:** a designer's header and footer redesign (#440: search in the black header, footer with link columns and logos, version in the footer; removes the image-use paragraph, timestamp and "hosted and supported by" line) is a design change: not merged as is; it goes into the design pass for Brian.
- **Reason:** not recorded in the notes.
- **Status:** current (later design work (design-review-2026-12-08))
- **Applied:** pull request #440; recorded in: notes 12-07 part 2; a person's name is left out here; kept privately

### D-415 · 2026-12-07 · places

- **Decision:** The Channel Islands country row stays (no specimens, but a species list of 41 names that cannot be split between Jersey and Guernsey); the "retire" item is dropped.
- **Brian's words:** option 1
- **Reason:** not recorded in the notes.
- **Status:** current (replaces the open item of 12-05)
- **Applied:** recorded in: notes 12-07 part 2

### D-416 · 2026-12-07 · places

- **Decision:** Work on all countries at once, not one at a time. Rule in practice: GADM level 1 is the adm1, except where GADM still shows a level the country has abolished. Madagascar (regions), Finland, Luxembourg, Nepal, Taiwan (ISO's 22), Greece (13 regions and Athos) and Sri Lanka (9 provinces) stay as they are.
- **Reason:** not recorded in the notes.
- **Status:** current (refines 12-05 19:55)
- **Applied:** recorded in: notes 12-07 part 2

### D-417 · 2026-12-07 · places

- **Decision:** Serbia: adm1s are GADM level 1 written as ISO 3166-2:RS (24 okrug and Beograd); 144 municipalities are adm2s; Vojvodina is not an adm1. Serbia and Ghana are on the daily skip list.
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** pull request #438; recorded in: notes 12-07 part 2 (#438)

### D-418 · 2026-12-07 · places

- **Decision:** Cleanup: Bangladesh 8 valid adm1s ("... Division" rows are other names); Estonia 15 (Tartu becomes Tartumaa); Guinea-Bissau 9; Ghana 16 (seven regions of 2018 added; Brong-Ahafo stays unlinked).
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: notes 12-07 part 2

### D-419 · 2026-12-07 · places

- **Decision:** Bounding boxes of the adm1s of seven countries (and Serbia) come from GADM 4.1 level 1 outlines with a 0.01 degree margin; the United Kingdom and Fiji keep their own boxes.
- **Reason:** not recorded in the notes.
- **Status:** current (replaces boxes built from units (12-06))
- **Applied:** recorded in: notes 12-07 part 2

### D-420 · 2026-12-07 · how we work

- **Decision:** Places must close today; from 12-08 the work is user-facing needs for ant research.
- **Brian's words:** (note's summary of Brian)
- **Reason:** not recorded in the notes.
- **Status:** current (23 Dec 09:11: no new features until the search tools are right)
- **Applied:** recorded in: notes 12-07 part 2

### D-421 · 2026-12-07 · how we work

- **Decision:** Emails held for a quiet week: a CAS curator (UK change live), a designer, a curator, FMNH (Kalimantan Utara).
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: notes 12-07 part 2; a person's name is left out here; kept privately

### D-422 · 2026-12-07 · API

- **Decision:** A decision on access, security or server operations. Details kept privately.
- **Reason:** kept privately
- **Status:** current
- **Applied:** recorded in: private project note

### D-423 · 2026-12-07 · how we work

- **Decision:** AntCat's types work reads the AntWeb specimen dump as unquoted TSV (no quote handling); the dump has 58 fields that start with a quote mark.
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: notes 12-07 part 2

### D-424 · 2026-12-07 · uploads

- **Decision:** Upload group page opened while the curators list is still loading after a restart shows "None" and keeps a group's current admin curator selected (no error).
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** pull request #445; recorded in: notes 12-07 part 3 (#445)

### D-425 · 2026-12-07 · names

- **Decision:** A homonym page cites its own address with authorDate (no stray parameters); a taxonName link to a homonym (Homonym Report links) must land on the homonym page, not the valid name's page.
- **Reason:** not recorded in the notes.
- **Status:** current (check: is the redirect fixed)
- **Applied:** pull request #446; recorded in: notes 12-07 part 3 (#446; fix listed for 12-08)

### D-426 · 2026-12-07 · API

- **Decision:** A decision on access, security or server operations. Details kept privately.
- **Reason:** kept privately
- **Status:** current
- **Applied:** recorded in: private project note

### D-427 · 2026-12-07 · how we work

- **Decision:** Plan for user-facing review: screenshots of main page types at laptop and phone width, every screenshot read; a click check on every visible control; the link checker fails on "//".
- **Reason:** not recorded in the notes.
- **Status:** current (production review rule of 23 Dec)
- **Applied:** recorded in: notes 12-07 parts 2 and 3

### D-428 · 2026-12-07 · releases

- **Decision:** No release until the list is finished.
- **Brian's words:** "No release until this list is finished (Brian)"
- **Reason:** not recorded in the notes.
- **Status:** current (9.5.0 released 12-12; 9.6.0 rule of 23 Dec)
- **Applied:** recorded in: todo

### D-429 · 2026-12-07 · places

- **Decision:** The rule as recorded: "GADM level 1 is the adm1, except where GADM 4.1 still shows a level the country has abolished or that does not govern." ISO 3166-2 is the reference for how names are written. No other country needs a move; about 40 "mixed" countries differ in spelling only.
- **Brian's words:** "Rule (Brian Fisher, 12-05, confirmed 12-07)"
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: adm1-level-decision-gadm

### D-430 · 2026-12-07 · places

- **Decision:** Jersey, Guernsey and Isle of Man are their own countries; no specimens under the UK; the "Channel Islands" row is kept as it is.
- **Brian's words:** option 1
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: adm1-level-decision-gadm

### D-431 · 2026-12-08 20:53 · design

- **Decision:** Dates are shown without the database's time part; the specimen page's Type row shows only for a type. TEST: casent0101371 shows "Type: yes".
- **Brian's words:** "looks good on staging"
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: notes 12-09

### D-432 · 2026-12-08 · design

- **Decision:** Brian noticed three faults on the new header and footer: (1) a thin white vertical line by the "AntWeb" logo (the logo's white square on black); (2) the home page's third column does not line up; (3) too much empty black in the footer.
- **Brian's words:** owner-noticed (as the review reports)
- **Reason:** not recorded in the notes.
- **Status:** current (later header/home work (#519))
- **Applied:** recorded in: design-review-12-08

### D-433 · 2026-12-08 · how we work

- **Decision:** Correction recorded: the "cut-off numbers" on phone lists in that review were made by the screenshot tool (it scrolled the tables sideways); screenshots must be taken at rest.
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: design-review-12-08

### D-434 · 2026-12-08 · design

- **Decision:** Review's proposed design rules (not confirmed as Brian's in this note): nothing wider than the phone screen; no number or name shown cut off; counts with thousands separators; dates year-month-day with no "00:00:00.0"; no "Type: false", no "Antarctica_region"; scientific names in italics; on a phone the picture and map come under the title; at most a few hundred records a page.
- **Reason:** not recorded in the notes.
- **Status:** current (check against search-and-tools design brief)
- **Applied:** recorded in: design-review-12-08

### D-435 · 2026-12-08 · design

- **Decision:** Standing findings (Claude's): raw database timestamps on species, list and specimen pages; specimen page shows "Type: false" and empty labels; API page shows "Current View: allantwebants" above its title; the species page's taxonomic history is one long block; browse.do is one very long page.
- **Reason:** not recorded in the notes.
- **Status:** current (check which are fixed)
- **Applied:** recorded in: eyetest-findings-12-08

### D-436 · 2026-12-08 · design

- **Decision:** Footer option A (fat footer, every link an existing page); image-use rules: link in the footer, text on the image page; "Favorite images"; home lower section in two columns; logo centred vertically; choosing a suggestion in the header search goes at once; Go buttons kept for now.
- **Brian's words:** "yes to staging: it looks great; so when it passes proceed to releasing it to production"
- **Reason:** not recorded in the notes.
- **Status:** current (lower section: 2026-12-23 06:39)
- **Applied:** recorded in: notes 12-08

### D-437 · 2026-12-08 · design

- **Decision:** "Favorite images".
- **Brian's words:** | notes 12-08
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-438 · 2026-12-08 · how we work

- **Decision:** Design changes that users see go to Brian first; both sites deploy on merge; no deploy blocks.
- **Brian's words:** | notes 12-08; hww
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-439 · 2026-12-09 · search

- **Decision:** Advanced Search takes pasted lists of names and codes (his rule of that day for a species name in a list is not quoted in the notes).
- **Brian's words:** | notes 12-09; notes 12-16
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: 2026-12-16 for the subspecies part

### D-440 · 2026-12-09 · places

- **Decision:** Endemic and introduced pages carry his headings and texts; the default view is written "All AntWeb" (#454).
- **Brian's words:** | notes 12-09
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** pull request #454

### D-441 · 2026-12-09 · design

- **Decision:** Specimen, collection and locality pages hide rows without a value behind "Show N empty fields" (#454, waited for his yes).
- **Brian's words:** | notes 12-09
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** pull request #454

### D-442 · 2026-12-09 · design

- **Decision:** The site is written "AntWeb" in tab titles, headings, page text, emails and tooltips.
- **Brian's words:** | notes 12-09; defs D-OTH-3
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-443 · 2026-12-09 · design

- **Decision:** "AntWeb" (never "Antweb"); "All AntWeb" for the default view.
- **Brian's words:** | notes 12-09
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-444 · 2026-12-11 · images

- **Decision:** "Species imaged: N of M" counts the species of the place's list in its default view, not specimens.
- **Brian's words:** "we care how many of the species from that place are imaged"
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** definition D-IMG-5; recorded in: defs D-IMG-5

### D-445 · 2026-12-12 · search

- **Decision:** Picked images come first, then types.
- **Brian's words:** | defs D-IMG-8
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-446 · 2026-12-12 · places

- **Decision:** Species counts of curated lists (country, region, bioregion) may be quoted; All AntWeb's is not quoted as fact; Bolton and museum charts count valid species only.
- **Brian's words:** | defs D-SP-6
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-447 · 2026-12-14 · search

- **Decision:** Stated aim for 9.6.0: one set of tools on place pages (Overview, Taxa, Images) and Advanced Search results. Open questions then: one bar everywhere (Compare images, Map, Field guide, Download) and its order; old comparison gives way to the new Compare images; Map and Field guide without a login; one wording for the three downloads.
- **Reason:** not recorded in the notes.
- **Status:** current (answered since: old Compare removed (21 Dec); field guide, maps, Compare open to visitors, downloads need login (23 Dec))
- **Applied:** recorded in: tools-inventory-12-14

### D-448 · 2026-12-14 · downloads and access

- **Decision:** Fact then: "Download Data" meant three things (a place's species list; a taxon's specimens; a search's specimens, genus or species only, at most 5,000). Place field guide hides Species above 700 species (2,000 for admins).
- **Reason:** not recorded in the notes.
- **Status:** current (downloads rule of 23 Dec 07:43 and 08:24 ("Download this table" stays open))
- **Applied:** recorded in: tools-inventory-12-14

### D-449 · 2026-12-14 · search

- **Decision:** Fact then: new Compare images takes up to 10 species, no login.
- **Reason:** not recorded in the notes.
- **Status:** current (the limit is settled: D-609)
- **Applied:** recorded in: tools-inventory-12-14

### D-450 · 2026-12-14 · search

- **Decision:** Image auto-pick stays as it is: curator's pick, else a specimen AntWeb suggests, marked "suggested".
- **Brian's words:** "keep it the way it is now"
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** definition D-IMG-8; recorded in: queue (old content); defs D-IMG-8

### D-451 · 2026-12-14 · search

- **Decision:** Search map: one colour per species with a legend; the legend counts sites; the rarest species are drawn last (#473).
- **Brian's words:** | notes 12-14, 12-15
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** pull request #473

### D-452 · 2026-12-14 /16 · search

- **Decision:** Field guides, like every tool that shows one specimen per species, use the curator's pick, else the suggested specimen (9.6.0 task).
- **Brian's words:** | notes 12-16 (Open); queue (old content)
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-453 · 2026-12-15 · search

- **Decision:** "Zoom to an area": draw a box on one image and all zoom to the same box (#475 live).
- **Brian's words:** | notes 12-15
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** pull request #475

### D-454 · 2026-12-15 · search

- **Decision:** A dimorphic species gets a suggested minor worker and a suggested major; the minor worker shows by default, the major when the caste selector asks (#476).
- **Brian's words:** | notes 12-15; defs D-IMG-8
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** pull request #476

### D-455 · 2026-12-15 · places

- **Decision:** After a data correction the affected places are recounted the same day.
- **Brian's words:** | notes 12-15, 12-16; project note claude/data-correction-procedure.md (not read)
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-456 · 2026-12-15 · search

- **Decision:** Zoom stage 2, lining images up automatically by the ant's outline, is NOT to be built now: it stays on the later list.
- **Brian's words:** "Lining images up automatically by the ant's outline (Zoom stage 2 in the 15 December notes) stays on the later list." (restated 23 Dec 10:39)
- **Reason:** not recorded in the notes.
- **Status:** for later
- **Applied:** recorded in: session notes 12-15; chat 23 Dec

### D-457 · 2026-12-16 · search

- **Decision:** In a pasted list a species name finds that species only; a subspecies is found only by its own three-word name. TEST: the list with Pheidole megacephala gives 4 columns on Compare images, not 14.
- **Brian's words:** "if a subspecies was asked for it needs to be in the list"
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** definition D-NAM-6; recorded in: notes 12-16; defs D-NAM-6

### D-458 · 2026-12-16 · search

- **Decision:** Title of a mixed pasted list with Contains reads "Name is or contains one of N names" (#477, waited for his look, then merged). TEST: name list "Mystrium rogeri" + "Stigmatomma" with Contains: "Name is or contains one of 2 names".
- **Brian's words:** | notes 12-15, 12-16
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** pull request #477

### D-459 · 2026-12-16 · search

- **Decision:** TEST used in his team email: five Pheidole without subspecies as the Compare images example.
- **Brian's words:** | notes 12-16
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-460 · 2026-12-16 · search

- **Decision:** Locality maps (more than 1,000 specimens) stay one red; no species colours there.
- **Brian's words:** | notes 12-16; defs D-LST-5
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: 2026-12-22 for maps of few species

### D-461 · 2026-12-16 · names

- **Decision:** "(indet)" and morphospecies codes are upright, the genus in italics, wherever names are listed.
- **Brian's words:** "I think the genus should be in italics: Pheidole mg048"
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** definition D-NAM-3, D-NAM-4; recorded in: notes 12-16; defs D-NAM-3, D-NAM-4

### D-462 · 2026-12-16 · how we work

- **Decision:** "Merge when tested, you review on production afterwards"; one short daily list with links; anything he dislikes is reverted or adjusted the same day; emails, production data changes and account settings still go to him first.
- **Brian's words:** "Merge when tested, you review on production afterwards"
- **Reason:** not recorded in the notes.
- **Status:** replaced by D-544 (2026-12-23 07:33 (rule by class))
- **Applied:** recorded in: notes 12-16

### D-463 · 2026-12-16 · releases

- **Decision:** 9.6.0 is released when all its tasks are done; do not ask before.
- **Brian's words:** | notes 12-16
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: sharpened 2026-12-23 09:11

### D-464 · 2026-12-17 06:40 · design

- **Decision:** Distribution outliers: the country plays no part; a record far from the species' other records is highlighted unless the species is known to be introduced there.
- **Brian's words:** "If a species is not known to be introduced, any record more than 1,000 km from another should be highlighted"
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** definition D-OTH-1; recorded in: notes 12-17; defs D-OTH-1

### D-465 · 2026-12-17 07:04 · design

- **Decision:** Administrators get one list of all flagged records with filters and a download; curators the same for their own group. TEST: every Nearctic species with issues, for the Nearctic project's taxonomic check.
- **Brian's words:** | notes 12-17
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-466 · 2026-12-17 07:13 · search

- **Decision:** Records flagged as distribution outliers are shown in another colour on maps (not built yet).
- **Brian's words:** | notes 12-17
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-467 · 2026-12-17 08:10 · uploads

- **Decision:** Outlier answers are by place (one answer for a species at a locality); show only records beyond 1,000 km at first and lower the limit as the list is worked down; floor 500 km; "wrong" sets the red flag until a corrected upload.
- **Brian's words:** | notes 12-17; queue (old content)
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-468 · 2026-12-17 08:20 · design

- **Decision:** No separate "Report this record" link: the "See something amiss" link is enough, but its text carries the page's address.
- **Brian's words:** | notes 12-17
- **Reason:** not recorded in the notes.
- **Status:** replaced by D-743
- **Applied:** not recorded.

### D-469 · 2026-12-17 · how we work

- **Decision:** Everything he is given to run or paste somewhere else, whose result has to come back, is labelled with the chat and project it returns to: a terminal block starts with "# WHERE: <machine>" and "# RETURN TO: <chat> (<project>)"; a prompt for another chat starts with "RETURN TO: <chat> (<project>)".
- **Reason:** He runs many chats and terminals at once and loses track of where a result belongs.
- **Status:** current
- **Applied:** project note how-we-work; recorded in: project note how-we-work

### D-470 · 2026-12-18 · search

- **Decision:** Every kind of entry (specimen, name, code, place) gets the same tools: list, View images, Map, Download; Compare images only when there are few species.
- **Brian's words:** "only when the results have fewer than 10 species"
- **Reason:** not recorded in the notes.
- **Status:** replaced by D-609
- **Applied:** definition D-LST-4; recorded in: brief; defs D-LST-4

### D-471 · 2026-12-18 · search

- **Decision:** No tool with a different function is removed until its replacement is live and checked.
- **Brian's words:** | brief; rf 12-20
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-472 · 2026-12-18 · search

- **Decision:** Compare images is for a few species (up to 10; above that a chooser of up to 10); it is a different tool from View images.
- **Brian's words:** "only when the results have fewer than 10 species"
- **Reason:** not recorded in the notes.
- **Status:** current (confirmed by D-609: up to 10, 10 included)
- **Applied:** definition D-LST-4; recorded in: defs D-LST-4; brief

### D-473 · 2026-12-18 · uploads

- **Decision:** Requests to an upload group ask only for changes known to be correct, each with the correct value and its basis.
- **Brian's words:** "only ask them to change what we really know is correct ... do the research to provide the right answer"
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: notes 12-18

### D-474 · 2026-12-19 04:54 · search

- **Decision:** Design from first principles; his own requests are tests, not the source of the design.
- **Brian's words:** | brief
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-475 · 2026-12-19 05:51 · search

- **Decision:** Option A: one smart box (home and header); Option B (all filters open, grouped) is kept as "All filters".
- **Brian's words:** | brief; notes 12-19
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-476 · 2026-12-19 05:51 · search

- **Decision:** The new form is the default, with a link "Use the classic form"; switching back is counted and asks once what was missing; usage is counted (toolUse) and feedback is collected at once.
- **Brian's words:** | brief
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-477 · 2026-12-19 · search

- **Decision:** The home page search box is the entry point; it leads to Advanced Search with the filters there.
- **Brian's words:** | brief; notes 12-19
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-478 · 2026-12-19 · search

- **Decision:** Audience order: taxonomists and curators first, students and public second.
- **Brian's words:** | brief
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-479 · 2026-12-19 · search

- **Decision:** Keep AntWeb's look; change layout and tools only.
- **Brian's words:** | brief
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-480 · 2026-12-19 · search

- **Decision:** First-principles rules agreed with the brief: suggestions with counts; progressive disclosure; facets with counts; every state is a link (search in the address); preview counts before a heavy view; images get the space; fast on a slow connection and a phone; one name for each tool.
- **Brian's words:** | brief
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-481 · 2026-12-19 · search

- **Decision:** The first view depends on the search: pasted specimen codes open View images; 2 to 10 names open Compare images; one genus opens View images by species; one code opens the specimen page.
- **Brian's words:** | brief
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-482 · 2026-12-19 · search

- **Decision:** Each screen: mockup approved by Brian before code; its own pull request with the test first; eye check on desktop and phone; full suite on staging.
- **Brian's words:** | brief
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: merge rule of 2026-12-23 07:33 for the checks

### D-483 · 2026-12-19 · search

- **Decision:** A decision on access, security or server operations. Details kept privately.
- **Reason:** kept privately
- **Status:** current
- **Applied:** recorded in: private project note

### D-484 · 2026-12-19 · search

- **Decision:** Pasted codes open View images with a label column (a curator's imaging-upload check).
- **Brian's words:** | brief (scenario 2)
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** a person's name is left out here; kept privately

### D-485 · 2026-12-19 · how we work

- **Decision:** User testing (a CAS curator, the Madagascar team) only once the whole set is live and polished; Claude drafts the test list, Brian works through it first, then sends.
- **Brian's words:** | brief; notes 12-19
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** a person's name is left out here; kept privately

### D-486 · 2026-12-20 06:50 · how we work

- **Decision:** The review team is used for every new design; in time the whole site is redone with it.
- **Brian's words:** "thank the new agents, they are doing a great job"
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: handoff-2026-12-20

### D-487 · 2026-12-20 · how we work

- **Decision:** Persona review planned (not run on 20 Dec): seven personas, read-only, scenarios from the search-and-tools design brief, the classic form (advSearch.do) as baseline; first-minute problems block.
- **Reason:** not recorded in the notes.
- **Status:** current (production review rule 23 Dec; "try real tasks" point of 23 Dec 09:11)
- **Applied:** recorded in: handoff-12-20-persona-review

### D-488 · 2026-12-20 · search

- **Decision:** Adm1 follows the country: after choosing Madagascar the Adm1 list holds only Madagascar's. TEST: Madagascar then Adm1 (24 regions only).
- **Brian's words:** | vcheck; notes handoff-2026-12-20; rf 12-21-staging-508
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-489 · 2026-12-20 · search

- **Decision:** Collector has "is exactly"; Method takes a list. TEST: Method "Malaise, sifted litter"; exact collector.
- **Brian's words:** | vcheck; handoff-2026-12-20
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-490 · 2026-12-20 · search

- **Decision:** Typing two places on one line works, and the example button gives the same with one click on Search. TEST: Comoros and Mayotte species list (158 species), typed and by the example button.
- **Brian's words:** | vcheck; handoff-2026-12-20; rf 12-21-staging-508
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-491 · 2026-12-20 · search

- **Decision:** A search gives a species list as well as a specimen list (Specimens / Species list in the tool bar); ticked species are what View images, Map, Compare images and Field guide use, the button shows the number, and Back keeps the ticks. TEST: Comoros and Mayotte species list, tick the three Anochetus, press View images, Map, Compare images, Field guide, Back each time. TEST: a specimen result switched to the species list.
- **Brian's words:** | handoff-2026-12-20; vcheck
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-492 · 2026-12-20 · search

- **Decision:** Every result tool carries its search in the address, never in the session; the old second row on specimen lists is removed.
- **Brian's words:** | rf 12-20; handoff-2026-12-20
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-493 · 2026-12-20 · lists

- **Decision:** A search can be shown as a Species list (choice on the form and in the tool bar). TEST: Comoros + Mayotte: 158 species.
- **Brian's words:** | handoff-2026-12-20; rf 12-21-staging-508
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-494 · 2026-12-20 · search

- **Decision:** The small map on taxon pages has no legend; Enlarge Map has it. TEST: Adetomyrma genus page.
- **Brian's words:** | handoff-2026-12-20; vcheck
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-495 · 2026-12-21 08:59 · search

- **Decision:** Every review finding is addressed unless untrue or not useful.
- **Brian's words:** | rf 12-21
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-496 · 2026-12-21 14:25 · search

- **Decision:** The field guide of a search is open to visitors (first 200 species).
- **Brian's words:** | rf 12-21-staging-508
- **Reason:** not recorded in the notes.
- **Status:** current (restated 23 Dec 07:43 (field guides, maps, Compare images stay open))
- **Applied:** recorded in: review-findings-12-21-staging-508

### D-497 · 2026-12-21 · search

- **Decision:** Remove the old Compare Selected tool ("Overview of all species") from taxon pages; one name: "Compare images".
- **Brian's words:** "remove"
- **Reason:** not recorded in the notes.
- **Status:** replaced by D-739 (29 Dec 2026)
- **Applied:** recorded in: review-findings-12-21-staging-508; rf 12-21-staging-508; release-9.6.0-draft

### D-498 · 2026-12-21 · design

- **Decision:** Header search box: bioregions are added; museums and projects stay out (they have menus).
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: review-findings-12-21-staging-508

### D-499 · 2026-12-21 · search

- **Decision:** Type search: a field "Type of (protonym)" beside Type status, the protonym cleaned as AntCat cleans it; result columns Protonym / Type status / Current valid name; no tick box; the ordinary name search unchanged. Suggestions include subspecies and old names ("X: now Y", synonym note with AntCat link).
- **Brian's words:** "Every protonym has a type; not every protonym is a current valid name."; "filed under makes no sense"; wants "original Protonym and current valid name"
- **Reason:** not recorded in the notes.
- **Status:** current (open question 23 Dec: what counts as a type specimen)
- **Applied:** definition D-NAM-10, D-TYP-1; recorded in: review-findings-12-21-staging-508; rf 12-21-staging-508; defs D-TYP-1, D-NAM-10

### D-500 · 2026-12-21 · images

- **Decision:** Found, for Brian's decision on what each number means: imaged specimens disagree between pages (Madagascar 6,176 vs 7,317; CASC 14,650 vs 14,700; Mystrium 255 vs 254), localities (Mystrium 464 / 450 vs 512 / 464), species (Mystrium 14 valid, 16 Species tab, 38 search list; Madagascar 2,957 list vs 2,947 field guide).
- **Reason:** not recorded in the notes.
- **Status:** current (definitions file and audit of 23 Dec)
- **Applied:** recorded in: review-findings-12-21-staging-508

### D-501 · 2026-12-21 · uploads

- **Decision:** CAS type data is fixed in TaxonWorks, never only in AntWeb (the daily CAS upload overwrites it); other museums' type data is fixed by their curators at the source (Brian sends the email).
- **Brian's words:** "Rules already agreed (do not re-decide)"
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: chat-brief-types

### D-502 · 2026-12-21 · uploads

- **Decision:** A specimen code belongs to one upload group; the same code under two groups is refused at upload as a "Duplicate Entry". Check for the code under every group before concluding a type is missing.
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: chat-brief-types

### D-503 · 2026-12-21 · counts

- **Decision:** Every data write goes through a gate: plan file Brian can read, small trial, his yes, full run, confirmation count, rollback written down (data-correction-procedure).
- **Reason:** not recorded in the notes.
- **Status:** current (class 3 of the merge rule, 23 Dec)
- **Applied:** recorded in: chat-brief-types

### D-504 · 2026-12-21 · search

- **Decision:** Fact: AntWeb shows only TaxonWorks type material; it ignores VerbatimTypeStatus. specimen.type_status is free text from the upload; search has "Type status" and "Type specimens only"; lists and place statistics have a Types column.
- **Reason:** not recorded in the notes.
- **Status:** current (amended by D-664 for one wording; open question 23 Dec: type = "type status not empty" everywhere)
- **Applied:** recorded in: chat-brief-types; types-inventory

### D-505 · 2026-12-21 · search

- **Decision:** Found: 14 CAS types are left out by AntWeb's type search though their pages show the status; 82 TaxonWorks types whose code another group holds; 233 "holotype (?)" are an agreed rule, not errors; a missing type status can be deliberate (read Specimen notes "Type Note: ...", e.g. CASENT0904820). Which source wins is Brian's decision (task 2).
- **Reason:** not recorded in the notes.
- **Status:** current (narrowed by D-625: the treatment of the 233 "holotype (?)" stands for those records only)
- **Applied:** recorded in: types-inventory

### D-506 · 2026-12-21 /22 · search

- **Decision:** Examples are key for the user's experience: keep example buttons that return results.
- **Brian's words:** "examples are key for user experience" (as recorded in the chat summary)
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: chat 21 to 22 Dec

### D-507 · 2026-12-21 · search

- **Decision:** Header box: bioregion names work like region names; museums and projects stay out of the box (reached by the menus); fossil must be easy to find in the menus. TEST: "Malagasy".
- **Brian's words:** | rf 12-21-staging-508; defs D-LST-7; chat 21 Dec
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-508 · 2026-12-21 · search

- **Decision:** Header box lists subspecies under a genus; an old name leads to its current name and to AntCat ("X: now Y"). TEST: Ochetellus itoi abbotti (a synonym; subspecies were not shown under the genus).
- **Brian's words:** | rf 12-21-staging-508; release-9.6.0 additions
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-509 · 2026-12-21 night · search

- **Decision:** Header box order: a species whose epithet is typed exactly comes before the genus. Still an open question to him whether the genus should always be first.
- **Brian's words:** not recorded in the notes; the question was open until D-607.
- **Reason:** not recorded in the notes.
- **Status:** replaced by D-607
- **Applied:** recorded in: open

### D-510 · 2026-12-21 · search

- **Decision:** Login only where a view is costly: field guides, old comparison pages and Overview of all species open to visitors with a cap of 200 species.
- **Brian's words:** | todo-current; rf 12-21-staging-508
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: 2026-12-23 07:43 for downloads (field guides, maps, Compare images stay open)

### D-511 · 2026-12-21 · search

- **Decision:** The field guide of a search is kept.
- **Brian's words:** "it uses the ticks"
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: chat 21 Dec

### D-512 · 2026-12-21 · downloads and access

- **Decision:** Download of a search open to visitors at its cap (read from "login only if costly").
- **Brian's words:** | todo-current
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: 2026-12-23 07:43

### D-513 · 2026-12-21 /22 · design

- **Decision:** Drop the link to the Bolton catalogue.
- **Brian's words:** "I say drop it"
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: chat 21 to 22 Dec

### D-514 · 2026-12-21 · downloads and access

- **Decision:** Login only where a page is costly for the server; visitors get the first 200 species on field guides, Overview of all species and maps by species.
- **Brian's words:** | todo-current
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: 2026-12-23 07:43 for data

### D-515 · 2026-12-21 · design

- **Decision:** AntCat's terms "Protonym" and "Current valid name"; never invented wording such as "filed under".
- **Brian's words:** "filed under makes no sense"
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** definition D-NAM-10; recorded in: defs D-NAM-10

### D-516 · 2026-12-22 13:23 · search

- **Decision:** The top part of the result views gets a wording and design review; then one top part for all views (#513: name of the view, Searched line as typed with Edit search and Feedback, a bar naming the ticked names, tool buttons that keep their labels, one count line, one row of controls, help behind "Tips"). Merge authority 14:25 and 18:58.
- **Brian's words:** "good idea to have someone review the wording and design of this top part"
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** pull request #513; recorded in: top; handoff-2026-12-22-evening; release-9.6.0 additions

### D-517 · 2026-12-22 15:38 · search

- **Decision:** A map of few species is coloured by species with a legend whatever the number of specimens (built: 10 species or fewer; otherwise one dot per locality and the page says why). TEST: four names Mystrium rogeri, mysticum, camillae, voeltzkowi.
- **Brian's words:** "why are all the dots red and not colored by species with a legend"; "great solution"
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** definition D-LST-5; recorded in: queue; defs D-LST-5; release-9.6.0 additions

### D-518 · 2026-12-22 18:20 · search

- **Decision:** Testing method: a case book of real searches run through every tool, automated (controls present, counts agree, no scroll jump), a curator's cases first; helpers see pages before staging; testers may use the live site read-only.
- **Brian's words:** "just like a CAS curator" (testing on the live site read-only)
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: rf 12-22; handoff-2026-12-22-evening; a person's name is left out here; kept privately

### D-519 · 2026-12-22 · search

- **Decision:** New search page gets Collection code in its Collecting box; search pages get the Feedback button (from a curator's email; merge authority given 18:58).
- **Brian's words:** | rf 12-22; handoff-2026-12-22-evening
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** a person's name is left out here; kept privately

### D-520 · 2026-12-22 · search

- **Decision:** Searched line wording: "Genus is Mystrium · 3 ticked names: … · Place is Madagascar"; "Name is one of 3 names" was to be improved. TEST: Mystrium in Madagascar with three ticked names (barrybressleri, eques, janovitzi).
- **Brian's words:** "Genus is Mystrium · 3 ticked names: … · Place is Madagascar"
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: top (decision point 1); chat 22 Dec

### D-521 · 2026-12-22 · search

- **Decision:** In the count lines of a search "species" are the distinct names identified to genus (valid, morphospecies, "(indet)"), with the kinds said: "27 species (10 named, 16 morphospecies, 1 not identified)". TEST: Mystrium + Madagascar gives 27 species.
- **Brian's words:** | defs D-LST-8
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-522 · 2026-12-22 · search

- **Decision:** One word for one thing in the result views: "localities" (not points, places or sites).
- **Brian's words:** | defs D-OTH-3; top
- **Reason:** not recorded in the notes.
- **Status:** current; its word for a pair of coordinates was replaced by D-719 ("map points")
- **Applied:** not recorded.

### D-523 · 2026-12-22 · lists

- **Decision:** Ticking does not move the rows; "3 ticked" with "Clear ticks"; "Download this table" for the table, Download in the tool bar for the specimen records (#513, under his merge authority).
- **Brian's words:** | release-9.6.0 additions; top
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** pull request #513

### D-524 · 2026-12-22 · search

- **Decision:** The fourth image can be the Label, a Map of the specimen, or a Map of the species; he liked the three options. TEST: the Mayotte page.
- **Brian's words:** | chat 22 Dec; release-9.6.0 additions
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-525 · 2026-12-22 · search

- **Decision:** Opens with one specimen per species, with the option for all specimens ("Show: One per species
- **Brian's words:** All specimens").
- **Reason:** not recorded in the notes.
- **Status:** current (defs D-IMG-8)
- **Applied:** definition D-IMG-8; recorded in: "which I think is what most people want to see first, and then give the option for all specimens"

### D-526 · 2026-12-22 · search

- **Decision:** First rule for pasted codes: no "One per species" on a code list.
- **Brian's words:** | defs S-12
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: 2026-12-23 06:10

### D-527 · 2026-12-22 · search

- **Decision:** From a search with a place the species come from the search and their images from all of AntWeb by default, with a switch "From: This search | All of AntWeb". TEST: the Mayotte page; Mystrium in Mayotte.
- **Brian's words:** "if you are trying to ID a species known from Mayotte you would want to see all images for those species ... that should be the default"
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** definition D-IMG-7; recorded in: defs D-IMG-7; top (point 5)

### D-528 · 2026-12-22 · search

- **Decision:** The "Show results as" bar sits on one line.
- **Brian's words:** | vcheck
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-529 · 2026-12-22 · search

- **Decision:** a curator's two reports are faults to fix: the Zoom tool must exist for a pasted code list; choosing shot 2 or 3 changes the image in place without the page jumping. TEST: CASENT0172015 to CASENT0172028, shot 1/2/3 at default and large image size.
- **Brian's words:** | rf 12-22
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** a person's name is left out here; kept privately

### D-530 · 2026-12-22 · search

- **Decision:** The bold line over the map leads with the number of names, then specimens and localities.
- **Brian's words:** "the number of names should also be listed in bold"
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** definition D-LST-5; recorded in: defs D-LST-5

### D-531 · 2026-12-22 · search

- **Decision:** Field guide of a search: options Names (Valid or All names), Only species with images, Caste; it opens on valid names; heading always "Field guide" (#512, #513).
- **Brian's words:** | release-9.6.0 additions; top
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** pull request #512, #513

### D-532 · 2026-12-22 · design

- **Decision:** Feedback list shows people's names, not login ids, with the view and layout; Curate page sections in alphabetical order.
- **Brian's words:** | handoff-2026-12-22-evening; chat 22 Dec
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-533 · 2026-12-22 · design

- **Decision:** "3 ticked names: A, B, C" in the Searched line; "localities"; tool names the same on every page ("View images", "Compare images").
- **Brian's words:** | top; defs D-OTH-3
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-534 · 2026-12-23 04:12 · search

- **Decision:** Feedback button also on taxon and specimen pages.
- **Brian's words:** "YES"
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: queue; chat 23 Dec

### D-535 · 2026-12-23 04:12 · search

- **Decision:** "Zoom all to one part" also shows on View images of any search. TEST: a curator's 14 codes CASENT0172015 to CASENT0172028.
- **Brian's words:** "YES"
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: queue; rf 12-22; a person's name is left out here; kept privately

### D-536 · 2026-12-23 04:12 · design

- **Decision:** "Restart server now" is the last item of Administrator functions.
- **Brian's words:** "YES"
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: queue

### D-537 · 2026-12-23 04:12 · how we work

- **Decision:** Do not stop for a small question: keep going.
- **Brian's words:** "you should not have stopped because of a question like this better to just keep going."
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: chat 23 Dec

### D-538 · 2026-12-23 05:37 · design

- **Decision:** Feedback needs managing: a red dot for new answers, a click to mark one dealt with, Claude reviews daily; (06:03) the badge refreshes about once an hour.
- **Brian's words:** "now that we are adding feedback everywhere we need a system to manage them"; "once an hour might be useful"
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: queue; chat 23 Dec

### D-539 · 2026-12-23 06:10 · search

- **Decision:** A pasted code list also has the Show switch between all specimens and one per species; it still opens with All specimens. TEST: CASENT0005966, CASENT0101240, CASENT0101670, CASENT0104561, CASENT0103190, CASENT0101609 in both Show settings.
- **Brian's words:** | queue (#520); defs S-12
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-540 · 2026-12-23 06:39 · design

- **Decision:** Home page lower section is too boxy and has too much text: simplify (#519).
- **Brian's words:** "the boxy layout at the bottom could be improved, maybe we have too much text"
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** pull request #519; recorded in: queue

### D-541 · 2026-12-23 07:11 · how we work

- **Decision:** Brian looks at changes on production, not on staging.
- **Brian's words:** "I don't want to see on staging: I prefer to see on production"
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: queue; vcheck

### D-542 · 2026-12-23 07:20 · search

- **Decision:** Under "One per species" a subspecies keeps its own row.
- **Brian's words:** | chat 23 Dec
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-543 · 2026-12-23 07:20 · design

- **Decision:** The mission sentence goes back on the home page.
- **Brian's words:** | queue; chat 23 Dec
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-544 · 2026-12-23 07:33 · releases

- **Decision:** Merge rule by class (1 display, 2 results, 3 data and permissions with his yes after a plain-words sheet); each pull request names "Class:" and "Agreed by Brian:"; a production review with pictures and the review team after every release, and a morning report. (07:40) New empty tables or columns holding no specimen, taxon, image or place records are class 2.
- **Brian's words:** | vcheck; queue
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-545 · 2026-12-23 07:43 · search

- **Decision:** Field guides, maps and Compare images stay open to visitors.
- **Brian's words:** "Field guides, maps and Compare images stay open to visitors."
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: queue 2b; vcheck

### D-546 · 2026-12-23 07:43 · downloads and access

- **Decision:** Every download of specimen records, from search results and from taxon pages, needs a login: 5,000 records for logged-in users, no limit for administrators; a visitor who clicks Download gets the login page with one sentence saying why and then returns to the same page.
- **Brian's words:** "Downloads need a login again. ... Every download of specimen records, from search results and from taxon pages, requires a login: 5,000 limit for logged-in users, none for administrators. A visitor who clicks Download gets the login page with one sentence saying why, then returns to the same page. Field guides, maps and Compare images stay open to visitors. This is my yes to build and merge it."
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: queue 2b; vcheck

### D-547 · 2026-12-23 07:43 · downloads and access

- **Decision:** Opening data to people who are not logged in always needs Brian's yes; "only if costly" was about server load, not about giving away data.
- **Brian's words:** "opening data to people who aren't logged in always needs my yes."
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: vcheck; queue

### D-548 · 2026-12-23 07:43 · design

- **Decision:** The login page reached from Download says in one sentence why a login is needed.
- **Brian's words:** | queue 2b
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-549 · 2026-12-23 07:53 · downloads and access

- **Decision:** The help and downloads pages are out of date; wanted: a dynamic way to generate help (to-do, not a build order).
- **Brian's words:** "we need to find a dynamic solution for generating great help information"
- **Reason:** not recorded in the notes.
- **Status:** for later
- **Applied:** recorded in: chat 23 Dec

### D-550 · 2026-12-23 07:56 · design

- **Decision:** Outliers part 2 (#516): fix its four faults; first test is the Nearctic ants working group: a way to send a group the specimen records the rule flagged. Needs his yes after a plain-words sheet; not given.
- **Brian's words:** "I want a way to send the group the specimen records that were flagged by this rule"; "#516: send me the plain-words sheet."
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** pull request #516; recorded in: queue; chat 23 Dec

### D-551 · 2026-12-23 08:08 · search

- **Decision:** Header box accepts the place first as well as the taxon first. TEST: "Tapinoma Malagasy" works; "Malagasy Tapinoma" must work too.
- **Brian's words:** "I wonder if the second option could also work?"
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: queue 2a

### D-552 · 2026-12-23 08:24 · lists

- **Decision:** "Download this table" stays open to visitors.
- **Brian's words:** "'Download this table', the result pages and the upload reports stay open as they are."
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: queue 2b

### D-553 · 2026-12-23 08:24 · downloads and access

- **Decision:** A generated download file can be fetched only by the logged-in user who made it, or an administrator; the files visitors generated on 22 and 23 December are deleted when this goes live.
- **Brian's words:** "a generated download file can only be fetched by the logged-in user who made it, or by an administrator. When it goes live, also delete the leftover generated files that visitors made on 22 and 23 December."
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: queue 2b

### D-554 · 2026-12-23 08:24 · downloads and access

- **Decision:** Result pages and upload reports stay open as they are.
- **Brian's words:** "'Download this table', the result pages and the upload reports stay open as they are."
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: queue 2b

### D-555 · 2026-12-23 08:24 · API

- **Decision:** Change nothing on the API yet; he wants usage from the logs and a staged proposal for requiring a free key, as its own pull request with his yes.
- **Brian's words:** "Change nothing before that"; "why is v3.1 still open… I thought it was temp"
- **Reason:** not recorded in the notes.
- **Status:** replaced by D-583 (the question "why is v3.1 still open" is answered by D-605: only its front door and site check answer; data ended 2026-11-12)
- **Applied:** recorded in: queue 2b2

### D-556 · 2026-12-23 08:40 · images

- **Decision:** Label photos still show in View images when someone asks for labels, and on the specimen page; they never make a specimen "imaged".
- **Brian's words:** "Label-only photos: no, they don't count as 'imaged'. ... Label photos still show on the specimen page and in View images when someone asks for labels."
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: queue 2a

### D-557 · 2026-12-23 08:40 · downloads and access

- **Decision:** The login rule also covers cached taxon-by-place lists if they hold specimen records.
- **Brian's words:** "including the login rule for cached taxon-by-place lists if they hold specimen records"
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: queue 2b

### D-558 · 2026-12-23 08:40 · design

- **Decision:** The API's specimen total is checked against the home page's (918,746 on 23 Dec).
- **Brian's words:** | queue 2b2; chat 23 Dec
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-559 · 2026-12-23 08:40 · downloads and access

- **Decision:** Remove the "Browse" button and the Anonymous login; end open Anonymous sessions when it goes live; the login page says in one sentence that an account is free, with the link to register.
- **Brian's words:** "'Browse': yes, remove the button and the Anonymous login in the downloads pull request. End any open Anonymous sessions when it goes live. The login page says in one sentence that an account is free, with the link to register."
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: queue 2b

### D-560 · 2026-12-23 08:40 · how we work

- **Decision:** Anything he has to run, read or decide is in the chat itself, never a pointer to a project note.
- **Brian's words:** "From now on, put anything I need to run, read or decide on in the chat itself… Never send me to a project document for it"
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: hww

### D-561 · 2026-12-23 08:44 · images

- **Decision:** The Imaged column uses "any image that is not a label", by the one shared rule also used by the Compare chooser and the rows page.
- **Brian's words:** | queue 2a; hww
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-562 · 2026-12-23 08:44 · images

- **Decision:** The chooser counts a species as having images by "any image that is not a label" (ventral-only and field-only count, label-only does not); tests for ventral-only, field-only and label-only specimens. TEST: Mystrium + Madagascar chooser 14 against 13 on the other views.
- **Brian's words:** | queue 2a; hww
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-563 · 2026-12-23 08:46 · search

- **Decision:** The same number shown on two pages or two views must match; one shared rule and one test for each definition.
- **Brian's words:** "The definitions we settled in October are fixed. New code follows them; it never makes its own."
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: hww; queue 2b3

### D-564 · 2026-12-23 08:46 · how we work

- **Decision:** Settled definitions are fixed: one file with dates; helpers read it first; the gate names the definitions; a mismatch is a blocker; never ask him what is in the file.
- **Brian's words:** "The definitions we settled in October are fixed. New code follows them; it never makes its own… Never ask me to decide something that's already in the file."
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: hww; queue 2b3

### D-565 · 2026-12-23 09:00 · search

- **Decision:** A species with only a ventral, field or other image of the ant shows that image in its column with the view named, not an empty column (next class 1 batch; not built yet).
- **Brian's words:** | queue 2a; defs D-IMG-11
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-566 · 2026-12-23 09:00 · images

- **Decision:** Images page header "N Species Imaged", "(N imaged)" on browse, the "Non-imaged" lists and the taxon list's images view header all follow the shared rule (images of the ant only).
- **Brian's words:** | queue 2a; chat 23 Dec
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-567 · 2026-12-23 09:06 · search

- **Decision:** The number beside a suggestion equals the number of results the search returns when it is clicked; the search's results are not changed; a test compares the two numbers.
- **Brian's words:** "the number beside a suggestion must equal the number of results the search returns when it's clicked ... Don't change what the search returns. Add a test that compares the two numbers."
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** definition D-LST-12; recorded in: queue 2a; defs D-LST-12

### D-568 · 2026-12-23 09:10 · search

- **Decision:** New search page shows a Family field "Formicidae (ants)" under More filters that can be changed or cleared; when an ants-only search finds nothing but other families match, one sentence with a link ("No ants found. 12 specimens in other families match: show them."); the Searched line names the family when it is not Formicidae; suggestion counts follow the family chosen. TEST: genus Apis with the default, with Family Apidae, with Family cleared.
- **Brian's words:** "Class 2, and this is my yes ... Tests: genus Apis with the default, with Family Apidae and with Family cleared."
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: queue 2a

### D-569 · 2026-12-23 09:10 · places

- **Decision:** Place pages and lists stay ants only (the Family field changes only the search).
- **Brian's words:** | queue 2a
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not recorded.

### D-570 · 2026-12-23 09:11 · releases

- **Decision:** No new features until the new search tools are right: finish agreed work; audit pages since #483 against his decisions; try the real tasks live as a visitor and as a curator; one list in the chat, worst first (page, what is wrong, which decision it breaks, fixed or not); class 1 and 2 fixed without asking; new ideas on a list for later; 9.6.0 announced only when nothing is left that gives a wrong number, exposes data or stops someone finishing a task.
- **Brian's words:** "No new features until the new search tools are right"
- **Reason:** not recorded in the notes.
- **Status:** for later
- **Applied:** pull request #483; recorded in: queue; hww

### D-571 · 2026-12-23 09:54 · search

- **Decision:** Red-flagged specimens left out by default in every view, count, suggestion number, map and download; one line with a link when some are left out; marked when shown; a pasted code list always shows every code, marked.
- **Brian's words:** "a red-flagged specimen never counts, in any view, on any list" (30 Oct rule)
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: chat 23 Dec

### D-572 · 2026-12-23 09:54 · search

- **Decision:** Port of Entry stays in the search form's Country list: hidden as a place, never in place lists or totals, but searchable.
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: chat 23 Dec

### D-573 · 2026-12-23 09:54 · how we work

- **Decision:** Overview of all species stays; Curate sections and links alphabetical with Restart last; no Bolton link dropped until he names it.
- **Brian's words:** "Your three defaults are fine"
- **Reason:** not recorded in the notes.
- **Status:** current, except "Overview of all species stays": replaced by D-739 (29 Dec 2026)
- **Applied:** recorded in: chat 23 Dec

### D-574 · 2026-12-23 09:54 · how we work

- **Decision:** Before asking him a question, look for the answer in the record of his decisions. If it is there, follow it and tell him in one line. Ask only when the record has no answer or two decisions conflict.
- **Brian's words:** "Before you ask me a question, look for the answer in the decisions digest. If it's there, follow it and tell me in one line. Ask me only when the digest has no answer or two decisions conflict."
- **Reason:** He was asked about a default he had settled the day before.
- **Status:** current
- **Applied:** this file, rule 4; project note how-we-work; recorded in: chat of 2026-12-23

### D-575 · 2026-12-23 09:54 · how we work

- **Decision:** A report on a release is kept to three parts: what is live, what is wrong, what is needed from him. It is sent when the change is live and checked on production, or if something blocks it.
- **Brian's words:** "Keep it to three parts: what's live, what's wrong, what you need from me."
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** reports in the chat; recorded in: chat of 2026-12-23

### D-576 · 2026-12-23 09:54 · search

- **Decision:** If the suggestion counts use too much memory on staging, that part is taken out and the rest of its batch goes on; the download login does not wait for it.
- **Brian's words:** "If the suggestion counts use too much memory on staging, take that part out and send the rest of the bundle on. The download login must not wait for it."
- **Reason:** The download login was the more urgent part of the batch.
- **Status:** current
- **Applied:** pull request #521 (the counts stayed in: staging memory was fine); recorded in: chat of 2026-12-23

### D-577 · 2026-12-23 10:39 · search

- **Decision:** When images are zoomed a switch "Move: All together | One image" (All together default; Shift-drag a shortcut); same in both views and with touch; one image may be zoomed alone if simple; Reset puts all back in line; the page link keeps each image's position; one Tips line says the tool zooms to the same place in each picture and one image can be moved to line up the part. Class 1.
- **Brian's words:** "moving one image alone is part of getting the search tools right"
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: chat 23 Dec

### D-578 · 2026-12-23 12:38 · counts

- **Decision:** A specimen contributes to taxonomic counts up to the finest rank at which it has been identified, and no further; each distinct taxon counted once; "(indet)" never a species (left out of species counts, species with images, coverage, richness, One per species, the Compare chooser; included in specimens, specimens with images, image totals, All specimens, maps, downloads); one exception: place pages leave a genus known only from "(indet)" out of Genera and the Valid/Curated genus lists (4 Nov); count line and "Unidentified material" section as in the project's working notes; unidentifiable/unrecognized names are neither.
- **Brian's words:** full text: the project's working notes
- **Reason:** not recorded in the notes.
- **Status:** current (supersedes 2026-10-20 "Species / subspecies ... including ... unidentified taxa" in search count lines)
- **Applied:** recorded in: chat 23 Dec

### D-579 · 2026-12-23 12:38 · search

- **Decision:** LATER LIST: a search filter "Identification level" (named species, morphospecies, only to genus, only to subfamily, only to family).
- **Reason:** not recorded in the notes.
- **Status:** for later
- **Applied:** recorded in: chat 23 Dec

### D-580 · 2026-12-23 14:38 · uploads

- **Decision:** The curators' page "Possible distribution outliers" (outliers, part 2) is merged, after he saw the read-only check of its tables.
- **Brian's words:** "yes merge 516"
- **Reason:** Class 3 (data and permissions): his yes after seeing in plain words what changes and how to undo it.
- **Status:** current
- **Applied:** pull request #516 (live 2026-12-23); recorded in: chat of 2026-12-23

### D-581 · 2026-12-23 14:39 · uploads

- **Decision:** A message to a working group about the outliers list may be drafted, but he addresses and sends it, and only after the results have been judged useful.
- **Brian's words:** "you can draft it but I will address it but first we need to evaluate if the results are useful"
- **Reason:** The list had not yet been looked at with real data.
- **Status:** replaced by D-592
- **Applied:** no email sent; recorded in: chat of 2026-12-23

### D-582 · 2026-12-23 14:47 · releases

- **Decision:** Three more releases, then no new review round before the counts are right; then one review with the wider pictures and real tasks on the live site; then 9.6.0. Site text items (the Participate, Contact, User Guide, Technology, Press and Staff pages, project intro texts, museum labels, duplicate country rows, the Madagascar text) are done in the batch of releases before 9.7.0.
- **Brian's words:** "lets deal with that in the next batch of releases before we do 9.7.0"
- **Reason:** The list of open items was long; this keeps it moving without another review round first.
- **Status:** current
- **Applied:** the work list; recorded in: chat of 2026-12-23

### D-583 · 2026-12-23 14:52 · API

- **Decision:** The API needs a free key, in one step and not in stages: a request without a key gets no data, only the message that a free key is needed and where to register. The API front pages and the site check stay open.
- **Brian's words:** "there is no issue to shut this down: just direct them to the key request: I don't see the issue ... I think you are making this way too complicated"; "we want them to have keys right? so we know who they are?"
- **Reason:** AntWeb wants to know who uses its data; registering takes a minute.
- **Status:** current
- **Applied:** pull request #523 (live 2026-12-23); rollback setting described in docs/runbook.md; recorded in: chat of 2026-12-23

### D-584 · 2026-12-23 15:10 · places

- **Decision:** The place-page exception is WIDENED: a genus known in a place only from an "(indet)", unidentifiable or unrecognized name stays out of Genera and of the Valid and Curated genus lists; it appears under All specimen names (same reason as 4 Nov).
- **Brian's words:** "NO CHANGE to the Valid and Curated genus lists ... Widen the exception in docs/definitions.md and the decisions digest to say so."
- **Reason:** not recorded in the notes.
- **Status:** current (goes on as built: D-611)
- **Applied:** recorded in: chat 23 Dec

### D-585 · 2026-12-23 15:10 · counts

- **Decision:** The audit rows of the counting rule (D-578) are fixed in three parts: A, search (seven items: Compare images with "(indet)" and unrecognized names as columns, pasted code lists, the genus list, non-ants said apart, the field guide line, the map legend, ticking rows); B, place pages, in its own pull request (the All specimen names header counts species only and says what else is listed); C, API lists, in its own pull request after the key requirement, with the announcement text shown to Brian first. A search that finds non-ants says they are not ants, never "unrecognized names", and still shows them.
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** part A: pull request #528; part B: pull request #524; part C: pull request #526; recorded in: chat of 2026-12-23

### D-586 · 2026-12-23 15:10 · how we work

- **Decision:** When a part of a batch is live and checked on production, it is reported in one line.
- **Brian's words:** "When a part is live and checked on production, report it in one line."
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** reports in the chat; recorded in: chat of 2026-12-23

### D-587 · 2026-12-23 15:25 · places

- **Decision:** Region (adm1) corrections for Madagascar specimens without coordinates: records at "Ranomafana 7 km W" belong to Ranomafana National Park (Vatovavy); the records AntWeb's own data settles are corrected; one named record is Boeny; (15:35) Nosy Mangabe is Ambatosoa and Vohiparara is Haute Matsiatra. 23 specimens in all, staging first, with a backup table and a written rollback.
- **Brian's words:** "these refer to Ranomafana National Park ... can you fix those"; "yes to Three more that AntWeb's own records settle"
- **Reason:** The regions were missing or wrong and AntWeb's own records of the same localities settle them.
- **Status:** current
- **Applied:** data correction procedure; the correction file is prepared and not yet run; recorded in: chat of 2026-12-23

### D-588 · 2026-12-23 15:25 · places

- **Decision:** Three CAS specimens labelled "Tampon" are from Le Tampon, Réunion (bioregion Malagasy), collected 7 and 8 November 1947; the correction is asked of TaxonWorks, where CAS data is corrected.
- **Brian's words:** "ask TW to fix as follows including the fixed dates"
- **Reason:** CAS records are corrected at the source, TaxonWorks, and reach AntWeb with the next upload.
- **Status:** current
- **Applied:** request posted on the coordination board; recorded in: chat of 2026-12-23

### D-589 · 2026-12-23 15:35 · names

- **Decision:** The AntCat export for AntWeb gets the three proposed column changes; the second one is tested with a staging file first.
- **Brian's words:** "My recommendation: yes to all three, I agree"
- **Reason:** Read-only counts showed 524 rows skipped by the import, 350 of them with a valid name under another subfamily.
- **Status:** current
- **Applied:** with the AntCat project; staging test pending; recorded in: chat of 2026-12-23

### D-590 · 2026-12-23 15:45 · counts

- **Decision:** A genus known in a place (also bioregion, museum, project) only from an "(indet)", unidentifiable or unrecognized name is out of Genera and of the Valid and Curated genus lists; it stays if the place also has a valid species or a curated morphospecies of it from any source; it appears under All specimen names; it comes back at the next daily update when the name is corrected; the Genera number always equals the list it opens; the genus list's All specimen names header counts genera only and says what else is listed; a placeholder such as "(myrmicinae)" never counts as a genus.
- **Brian's words:** "Curated is valid names plus curated morphospecies, and an unrecognized name is neither."
- **Reason:** not recorded in the notes.
- **Status:** current (widens the 4 Nov exception; goes on as built, unidentifiable names included: D-611); replaced in part by D-725 for museums
- **Applied:** recorded in: chat 23 Dec; full text the project's working notes

### D-591 · 2026-12-23 16:25 · design

- **Decision:** The Curate page has one link for distribution outliers, "Possible distribution outliers". Administrators get the "Count again" button and the link to the counts on that page.
- **Brian's words:** "why two links: makes it confusing: why not just give admin a button on the curator link?"
- **Reason:** Two links for one tool were confusing.
- **Status:** current
- **Applied:** pull request #525; recorded in: chat of 2026-12-23

### D-592 · 2026-12-23 16:31 · uploads

- **Decision:** The outliers list is useful, but nothing is sent to a working group yet: he reviews the list himself first, which takes a week or more.
- **Brian's words:** "I will not eamil them yet: I need to review the list first"; "the ones I just looked at are real issues that have gone overlooked before"
- **Reason:** He wants to know the list before others work from it.
- **Status:** current
- **Applied:** no email sent; a draft is kept; recorded in: chat of 2026-12-23

### D-593 · 2026-12-23 17:50 · search

- **Decision:** View images: "All specimens" opens with From = This search; "One per species" keeps opening with From = All of AntWeb; a From choice the visitor makes is kept when they switch.
- **Brian's words:** "\"All specimens\" opens with This search, as built. \"One per species\" keeps opening with All of AntWeb. A From choice the visitor makes is kept when they switch."
- **Reason:** All specimens of a place search are that place's specimens; the count lines say "from all of AntWeb" where a number is counted there.
- **Status:** current
- **Applied:** pull request #522 (live 2026-12-23); definition D-IMG-7; recorded in: chat of 2026-12-23

### D-594 · 2026-12-23 17:50 · search

- **Decision:** Later batch, display only: when "One per species" uses all of AntWeb, its line gives both numbers, for example "140 species with images, from all of AntWeb · 122 with images from this search". The second number must equal the one All specimens shows. If it slows the page it is left out and he is told.
- **Brian's words:** "If that slows the page, leave it out and tell me."
- **Reason:** So the two views' numbers can be compared on one line.
- **Status:** for later
- **Applied:** not built yet; recorded in: chat of 2026-12-23

### D-595 · 2026-12-23 19:18 · API

- **Decision:** API lists of names: "(indet)" names, placeholders and unidentifiable or unrecognized names are left out by default; synonyms and other names that are not current stay in the default list, each with its status.
- **Brian's words:** "A synonym is a legitimate scientific name with a taxonomic history. An indet is a statement about the level of identification of a specimen. They should be treated differently."
- **Reason:** Researchers must be able to look up historical names and reconcile them with current taxonomy.
- **Status:** current
- **Applied:** pull request #526; definition D-NUM-5; recorded in: chat of 2026-12-23

### D-596 · 2026-12-23 19:18 · API

- **Decision:** The API documentation distinguishes throughout between the number of names and the number of distinct species. Synonyms stay discoverable but never increase a species richness count: a locality with specimens under three synonymous names and their accepted name contributes one species.
- **Brian's words:** "Synonyms should remain discoverable but should never inflate species richness."
- **Reason:** A count of names is not a count of species; researchers asking "how many species" need the difference stated.
- **Status:** current
- **Applied:** pull request #526 (API page, llms.txt, docs/flows/api.md); recorded in: chat of 2026-12-23

### D-597 · 2026-12-23 19:46 · API

- **Decision:** The API list change is approved with his wording: "allNames=true" keeps the previous name-selection behavior of each endpoint; "status=valid" gives valid names only and excludes morphospecies; "status=valid,morphotaxon" gives both, on the five list endpoints that take several values; a status filter excludes synonyms, it does not resolve them, so valid names only can underestimate species richness and all names can overestimate it. The announcement is published after deployment, with the real date.
- **Brian's words:** "Approved with the revised wording."; "Filtering by valid status excludes synonyms rather than converting them to their accepted names."; "I prefer \"previous name-selection behavior\" because the underlying data will continue to change."
- **Reason:** A researcher could underestimate richness with valid names only, just as they could overestimate it by counting all names.
- **Status:** current
- **Applied:** pull request #526; announcement in GitHub Discussions when live; recorded in: chat of 2026-12-23

### D-598 · 2026-12-23 19:46 · API

- **Decision:** The four list endpoints that report only the number of names in the response get a full total in a separate follow-up pull request, on the roadmap under API consistency. It does not delay the list change.
- **Brian's words:** "Yes, let the totals for the other four endpoints wait. I would make them a separate follow-up task for API consistency. There is no reason to delay this release."
- **Reason:** It is an addition, not part of the counting rule.
- **Status:** for later
- **Applied:** not built yet; recorded in: chat of 2026-12-23

### D-599 · 2026-12-23 19:50 · names

- **Decision:** A read-only audit of names that are not current: whether the daily name update ran every day, how many specimens and place-list rows are under names that are not valid, by status, which the update would move by itself and which need a curator or AntCat, unrecognized names that differ from a valid name only by the ending, and whether recent synonyms moved. No data is changed; the findings come with a recommendation.
- **Brian's words:** "That is a data quality issue independent of the API."; "Change no data. Give me the findings with a recommendation, not only the counts."
- **Reason:** The API lists return names as filed, so names left under a synonym matter for every count.
- **Status:** current
- **Applied:** audit block given for production; results pending; recorded in: chat of 2026-12-23; 2026-12-24 04:15: the block is given again and the report is to say, in plain words, specimens by status of name and how many can be corrected automatically or need a curator or AntCat

### D-600 · 2026-12-23 19:54 · counts

- **Decision:** Species-richness option for the API (approved spec; roadmap, not built before the search tools are right). (1) Sources: specimens, curated entries, literature and AntCat type localities together, as the Valid and Curated views; specimens alone is an option; the answer says how many species have a specimen from the place and how many are known only from the other sources. (2) First version: country, island, adm1 and bioregion. (3) Fossils out by default. (4) Each species counts once whatever number of its subspecies is recorded; a place known only from a subspecies counts its species; the number of subspecies is given separately. (5) The morphospecies number is curated morphospecies; uncurated morphospecies are their own number, never added in; named species and morphospecies are always two numbers. (6) Names a curator removed from a place's list stay out. (7) Of the named species, how many are introduced there. (8) The named species must equal the Valid list once subspecies are rolled up and synonyms resolved; a species that appears only because a synonym was resolved is listed. Also: synonyms are resolved before counting; homonyms and names shared by two AntCat taxa are never resolved automatically and go in "unresolved names" with unrecognized and unidentifiable names; "(indet)" and red-flagged specimens never count; the answer states its sources and the date of the data.
- **Brian's words:** "For biodiversity research, one of the most fundamental questions someone will ask AntWeb is how many species are known from a particular place. Ideally, AntWeb should provide that answer directly, with a transparent and reproducible definition of what was counted."
- **Reason:** The lists return names, not distinct species; a defensible species count should not have to be rebuilt by each researcher.
- **Status:** for later
- **Applied:** definition D-SP-7 (subspecies roll up, richness only); not built; recorded in: chat of 2026-12-23

### D-601 · 2026-12-23 20:03 · how we work

- **Decision:** The record of his decisions is kept on GitHub in two files: docs/definitions.md (what each number, label and term means today) and docs/decisions.md (every decision, numbered, with its history). A decision is recorded the same day; a pull request that changes a count, label, list, filter, access or default names the decision numbers it follows; both files are searched before he is asked anything; a dated copy is kept in the project files.
- **Brian's words:** "Put the record of my decisions on GitHub now, in its own documentation pull request."; "An old decision is never deleted. It is marked as replaced."
- **Reason:** So nothing depends on one chat's workspace and no settled question is asked again.
- **Status:** current
- **Applied:** this file; README.md; tests/unit/test_decisions_file.py; recorded in: chat of 2026-12-23

### D-602 · 2026-12-24 04:15 · design

- **Decision:** The layout fault on genus and subfamily pages (head image and small map dropped below the text on desktop, from #522) is fixed by the change in #528; #522 is not reverted. #528 merges when the daily update has ended and the gate is open; then a genus page and a subfamily page are checked on production at desktop and phone width. Genus and subfamily pages, including pages with long text and a map, are added to the automatic picture checks.
- **Brian's words:** "Wait for the fix in #528. Don't revert #522."; "Add genus and subfamily pages to the automatic picture checks, including pages with long text and a map."
- **Reason:** A revert would take the counting rule in search, Move: One image and the scroll bar off the site for hours; the fault blocks nobody.
- **Status:** current
- **Applied:** to be applied in pull request #528 and in the picture workflow (branch feat/production-review-shots); recorded in: chat of 2026-12-24

### D-603 · 2026-12-24 04:15 · counts

- **Decision:** Type specimens: one rule everywhere. A specimen counts as a type when it has a type status, whatever its current name, morphospecies included. Red-flagged specimens never count. A type status value that plainly says it is not a type does not count; "holotype (?)" stays a type status, as agreed (D-505). Specimen.getIsType is changed to match. Before merging: the distinct values of the type status field with their counts; how many specimens gain the type mark; the specimens with both a type status and a morphospecies name, by owner group, for curators to review, never left out silently.
- **Brian's words:** "Types: one rule everywhere. A specimen counts as a type when it has a type status, whatever its current name, morphospecies included. Red-flagged specimens never count."; "Never leave them out silently."
- **Reason:** The code had two rules: the search and the Types column counted a type status that is not empty; the type mark on lists also required a name that is not a morphospecies.
- **Status:** replaced by D-615 (and D-616: the groups of values)
- **Applied:** to be applied in its own pull request (branch fix/types-one-rule; class 2); definition D-TYP-2; replaces item 1 of "Not settled by the notes" in definitions.md; recorded in: chat of 2026-12-24

### D-604 · 2026-12-24 04:15 · counts

- **Decision:** For the later list, not now: three numbers for types: type specimens, names represented by types, and imaged type specimens.
- **Brian's words:** "For the later list, not now: three numbers, type specimens, names represented by types, and imaged type specimens."
- **Reason:** not recorded in the notes.
- **Status:** replaced by D-631 (four separate measures, with part records never counted as individuals)
- **Applied:** not built; see D-619: name-bearing types are reported apart from other type material; recorded in: chat of 2026-12-24

### D-605 · 2026-12-24 04:15 · API

- **Decision:** API v3.1 ended on 12 November 2026 (D-308) and is not reopened; it needs no new retirement date. On 24 December its data address still answered "ended", also with up=1. "March 2027" is only when the /v3.1/ parts of the Cloudflare rules go; before that the uptime check, the smoke run and the tests move off /v3.1/. Entries that say v3.1 is still open are corrected. Low priority: from the logs that still exist, count the calls to /v3.1/ data addresses, leaving out AntWeb's own checks, to know whether anyone still needs telling.
- **Brian's words:** "API v3.1: not a conflict. It ended on 12 November (D-308) ... It is not reopened and needs no new retirement date. \"March 2027\" is only when the /v3.1/ parts of the Cloudflare rules go."
- **Reason:** The record held both "v3.1 ends when v4 opens" and a later remark that it was still open; only its front door and site check still answer.
- **Status:** current
- **Applied:** corrects the status notes of D-254, D-343 and D-555; uptime check, smoke run and tests still to move off /v3.1/; recorded in: chat of 2026-12-24

### D-606 · 2026-12-24 04:15 · API

- **Decision:** The API page is corrected now, in #530 (class 1): the title no longer says "AntWeb API Version 3.1"; the Admin Note and the "Up" parameter (up=1, HTTP 503) go; the Limit text no longer says "while AntWeb moves to registered API keys"; the Version 4 section no longer says "When version 4 opens, version 3.1 data endpoints will return HTTP 410"; every example address uses /v4/, the page says once that a key is needed, and each example is tested with a key; "total=true without a filter requires an API key" goes, since every data request needs one.
- **Brian's words:** "Fix the API page now, in #530 (class 1). It still misleads readers"
- **Reason:** The page described the API as it was before 12 November and before the key requirement of 23 December (D-583).
- **Status:** current
- **Applied:** to be applied in pull request #530; recorded in: chat of 2026-12-24

### D-607 · 2026-12-24 04:15 · search

- **Decision:** Header search box, order of suggestions: a full name typed exactly comes first ("Formica rufa"), then an exact genus ("Atta"), then an exact species epithet ("rufa"), then partial matches. If a word is both a genus and an epithet, the genus comes first. This is how it works already; a test is added for each case. This settles the open question of D-509.
- **Brian's words:** "a full name typed exactly comes first (\"Formica rufa\"), then an exact genus (\"Atta\"), then an exact species epithet (\"rufa\"), then partial matches. If a word is both a genus and an epithet, the genus comes first. This is how it works now."
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** tests to be added (next batch); replaces D-509; recorded in: chat of 2026-12-24

### D-608 · 2026-12-24 04:15 · search

- **Decision:** Header search box, Enter: when what was typed has exactly one match, Enter opens it directly ("Mystrium Madagascar" + Enter opened a page with one link). With several matches, the page of matches stays. Class 1, next batch.
- **Brian's words:** "when what was typed has exactly one match, Enter opens it directly ... With several matches, keep that page."
- **Reason:** A page with a single link is a click with no choice to make.
- **Status:** current
- **Applied:** to be applied in the next class 1 batch; recorded in: chat of 2026-12-24

### D-609 · 2026-12-24 04:15 · search

- **Decision:** Compare images takes up to 10 species, 10 included; above 10, the chooser. Every kind of entry (specimen, name, code, place) still gets the same tools: list, View images, Map, Download. This replaces "fewer than 10" (D-470).
- **Brian's words:** "Compare images: up to 10 species, 10 included. Above 10, the chooser. This replaces \"fewer than 10\"."
- **Reason:** The record held both "up to 10" (D-449, D-472) and "fewer than 10" (D-470).
- **Status:** current
- **Applied:** definition D-LST-4; `CompareImages.MAX_SPECIES`; recorded in: chat of 2026-12-24

### D-610 · 2026-12-24 04:15 · uploads

- **Decision:** Upload files: any curator can see the upload line behind a specimen, for any group (D-080). Whole upload files, their previews and downloads, and upload lists: own group only, administrators all (D-156, B3). If the code does anything else today, Brian is told before it is changed.
- **Brian's words:** "any curator can check the line for a specimen: this will help people double check data"
- **Reason:** A single line lets a curator double check a record; whole files stay with their group.
- **Status:** current (amended by D-634: a curator of another group sees only the columns AntWeb uses)
- **Applied:** confirms D-080 and D-156 (B3), which concern different pages; a check of the code against this is still to do; recorded in: chat of 2026-12-24

### D-611 · 2026-12-24 04:15 · counts

- **Decision:** The unrecognized-genus change goes on as built: a genus known in a place only from an unidentifiable name stays off Genera and the Valid and Curated lists, the same as for "(indet)" (D-584, D-590). Its specimens still count as specimens and stay under All specimen names. With the read-only count on production, the genera and places affected are listed in two groups, with examples of each: those with real specimens there, and those known only from literature, AntCat or curated entries. The limit of 23 December stands: wait for Brian only if a country loses more than three genera.
- **Brian's words:** "As built is right, and it goes on. A genus known in a place only from an unidentifiable name stays off Genera and the Valid and Curated lists, the same as for \"(indet)\""
- **Reason:** An unidentifiable name is no more evidence of a species of the genus in the place than "(indet)" is.
- **Status:** current (amended by D-633, then by D-642: held until the spelling reconciliation is live, then run again)
- **Applied:** to be applied in its own pull request (branch fix/unrecognized-genus-out; daily-update code, waits one staging daily update); definitions D-NUM-5, D-LST-1, D-LST-14; recorded in: chat of 2026-12-24

### D-612 · 2026-12-24 04:15 · how we work

- **Decision:** The four lines about the decision record (D-601) are now in the project instructions, under "Decision record".
- **Brian's words:** "The four decision-record lines are now in the project instructions."
- **Reason:** So every chat of the project follows the record, not only the one that built it.
- **Status:** current
- **Applied:** project instructions; recorded in: chat of 2026-12-24

### D-613 · 2026-12-24 04:36 · names

- **Decision:** Principle for names AntCat respells: a change in the spelling of a name in AntCat must never, by itself, make a recognized specimen identification unrecognized in AntWeb. The original determination stays available, the current placement follows the AntCat taxon ID, and the history of the change is kept. Previous spellings are not entered in AntCat as misspellings to serve the synchronization.
- **Brian's words:** "a change in the spelling of a name in AntCat must never, by itself, make a recognized specimen identification unrecognized in AntWeb. The original determination stays available, the current placement follows the AntCat taxon ID, and the history of the change is kept. Previous spellings are not entered in AntCat as misspellings to serve the synchronization."
- **Reason:** The read-only audit of 24 December (D-599) found specimens under names AntCat had respelled in November now shown as unrecognized, though their identification had not changed.
- **Status:** current
- **Applied:** not built yet (see D-614: design only); recorded in: chat of 2026-12-24

### D-614 · 2026-12-24 04:36 · names

- **Decision:** The 39 unrecognized names that differ from a valid AntCat name only by the ending are called "unrecognized names requiring spelling reconciliation", not misspellings. A read-only report comes first: no new AntCat records, no specimen moved, nothing corrected on spelling similarity alone. Brian Fisher makes the nomenclatural and grammatical decisions; AntCat's editor helps with the database side only where needed. No emails to curators until the discrepancies we caused ourselves are taken out. A table of previous spellings kept by AntCat taxon ID (filled each night by comparing the new AntCat file with the last one) is to be assessed as a design only: class 3, nothing built.
- **Brian's words:** "Label them \"unrecognized names requiring spelling reconciliation\", not misspellings. I make the nomenclatural and grammatical decisions." "This is a read-only report first. No new AntCat records, no specimen moved, nothing corrected on spelling similarity alone. No emails to curators until the discrepancies we caused ourselves are taken out." "Report the design and the list of specimens that would move; build nothing yet (class 3)."
- **Reason:** Some of the names are AntCat's own earlier spellings; which of the others are errors is a nomenclatural question, not one of similar spelling.
- **Status:** current (carried forward by D-629: the mechanism may be developed; no production writes before the dry run is reviewed)
- **Applied:** request to AntCat on the coordination board (24 December); report in the chat; recorded in: chat of 2026-12-24

### D-615 · 2026-12-24 04:43 · counts

- **Decision:** Type specimens: the specimen and the name are separate. Only the specimen receives the type mark. A morphospecies name, or an (indet), never receives one because a specimen under it carries a type designation. The specimen's recorded type status is kept as written, whatever its current identification. By situation (specimen / name): holotype or paratype of a valid species, filed under it: mark / mark. Type of a junior synonym: mark / mark for the synonym, not for the valid name (needs the "Type of" relationship, D-619; until then the page does what it does today: the mark goes to the name the specimen is filed under). Type of a published name, now identified as a morphospecies: mark / none. Morphospecies or manuscript name with a designation made before publication: designation kept and shown, on the review list / none. Specimen identified only to genus, with a type status: designation kept and shown, on the review list / none. The review list is a list of its own; the red flag is never used for it, because a red-flagged specimen counts nowhere; specimens already red-flagged stay uncounted. A designation for a name AntCat does not have is shown but not counted in the Types number until AntCat has the name.
- **Brian's words:** "Only the specimen receives the type mark. A morphospecies name, or an (indet), never receives one because a specimen under it carries a type designation. The specimen's recorded type status is kept as written, whatever its current identification."; "The review list is a list of its own. Never use the red flag for it: a red-flagged specimen counts nowhere."; "A designation for a name AntCat does not have is shown but not counted in the Types number until AntCat has the name."
- **Reason:** The audit of 24 December showed 295 specimens with a type status under 86 morphospecies names; this morning's rule (D-603) would have given those names the type mark too.
- **Status:** current (one sentence is replaced by D-624: a type whose name AntCat does not have keeps its status and group, counts, and is reported apart as "not yet linked to an AntCat name")
- **Applied:** replaces D-603 ("Types number = type status not empty, morphospecies included"); definition D-TYP-2; code on branch fix/types-one-rule (TypeStatus.isTypeSpecimen, TypeStatus.nameTakesMark; tests TypeStatusTest, TypeNameMarkTest), not merged; not built yet: "not counted until AntCat has the name" (needs the name in the type status matched to AntCat); recorded in: chat of 2026-12-24

### D-616 · 2026-12-24 04:43 · counts

- **Decision:** The values of the type status field fall in three groups and a remainder. A, name-bearing types: holotype, lectotype, neotype, syntype. B, other type material: paratype, paralectotype. C, historical, informal or uncertain: kept, searchable, shown as written, not counted as A or B until Brian decides; here belong topotype, hypotype, plesiotype, homotype, allotype, cotype, "type" alone, "possibly...", "unknown type of...", "one of type series", "holotype (?)". Not a type status at all: worker, male, queen, collector names, "CHK for...", vouchers, "not labelled as type", "same nest series"; these stop counting. A value such as "paratype, DNA voucher" stays in B. Clear misspellings go to their word (lecotype, holotpye, holoype).
- **Brian's words:** "A. Name-bearing types: holotype, lectotype, neotype, syntype. B. Other type material: paratype, paralectotype. C. Historical, informal or uncertain: kept, searchable, shown as written, not counted as A or B until I decide."; "Not a type status at all: worker, male, queen, collector names, "CHK for...", vouchers, "not labelled as type", "same nest series". These stop counting."; "Clear misspellings go to their word (lecotype, holotpye, holoype)."
- **Reason:** The field is free text from the uploads: 36,633 specimens, 18,690 distinct values (production, 24 December); about 160 specimens carry a value that is no type status ("worker" 104), and the first rule counted them.
- **Status:** current (the groups, approved by D-620); the placements left open are settled by D-621 and D-622 (a mixed value is C, not A); the counting rule itself waits for D-617 and D-627
- **Applied:** definition D-TYP-2; code on branch fix/types-one-rule (TypeStatus.groupOf, TypeStatus.groupSql), not merged; placed by Claude and waiting for Brian: neoparatype, lectoparatype, allolectotype and any other word with "type" in it go to C; a value with both kinds ("Holotype, Paratype of ...") goes to A; recorded in: chat of 2026-12-24

### D-617 · 2026-12-24 04:43 · how we work

- **Decision:** The counting rule for types is approved only after Brian has seen the vocabulary: one table, one row per kind of value (not the 18,690 values), with specimens, proposed group and one or two examples, the totals for A, B, C and "not a type", and what happens to today's 36,338. The types change is not merged before that. Fact recorded with it: the 233 "holotype (?)" of the 21 December inventory (D-505) are AntCat's type text; on AntWeb those specimens are syntypes, and no type status on production contains a question mark.
- **Brian's words:** "TYPES: MY DECISIONS. Do not merge the types change yet."; "I approve the counting rule after I have seen it."
- **Reason:** not recorded in the notes.
- **Status:** current (tightened by D-627: no merge until Brian has seen the exact vocabulary and the revised totals)
- **Applied:** read-only block types-audit-2 (vocabulary, review lists, names in the texts); recorded in: chat of 2026-12-24

### D-618 · 2026-12-24 04:43 · how we work

- **Decision:** Before the types change merges: the species-level rule changed as in D-615; separate regression tests for the specimen mark and the name mark, covering every situation of D-615, plus a red-flagged type; one staging daily update first. A read-only review list per owner group for the 295 specimens under morphospecies names and for those under (indet): code, name on AntWeb, type status text, the name in that text, and whether AntCat has it. Emails to curators wait until after the release burst, and Brian approves each one. The CAS specimen casent0103113 goes on the coordination board for the TaxonWorks chat.
- **Brian's words:** "Separate regression tests for the specimen mark and the name mark, covering every situation in point 1, plus a red-flagged type. One staging daily update first, as you proposed."; "Emails to curators wait until after the release burst, and I approve each one."
- **Reason:** not recorded in the notes.
- **Status:** current (the merge itself is held by D-627)
- **Applied:** tests TypeStatusTest and TypeNameMarkTest on branch fix/types-one-rule; review list in the read-only block types-audit-2; board entry for casent0103113; recorded in: chat of 2026-12-24

### D-619 · 2026-12-24 04:43 · counts

- **Decision:** Roadmap, a priority for 2027: a "Type of" relationship. The specimen is linked to the AntCat name (by AntCat ID) of which it is a type, independent of its current determination. Goal: for every available ant species-group name, where its name-bearing type is deposited, whether it is imaged, and whether the images are on AntWeb. The imaging statistics then report name-bearing types apart from other type material. First step, read-only and after the current queue: how many type status values already name the taxon ("Holotype of Acropyga dimorpha"), how many of those match exactly one AntCat name, and what TaxonWorks type material and the AntCat type records can add.
- **Brian's words:** "A "Type of" relationship: the specimen linked to the AntCat name (by AntCat ID) of which it is a type, independent of its current determination. Goal: for every available ant species-group name, where its name-bearing type is deposited, whether it is imaged, and whether the images are on AntWeb."
- **Reason:** A type belongs to a name, not to the specimen's current identification; the type of a junior synonym should mark the synonym, not the valid name (D-615).
- **Status:** for later
- **Applied:** not built; first counts in the read-only block types-audit-2 (part c); see D-604 (three type numbers); recorded in: chat of 2026-12-24

### D-620 · 2026-12-24 05:05 · counts

- **Decision:** The groups of type status values are approved: A, name-bearing types (holotype, lectotype, neotype, syntype); B, other type material (paratype, paralectotype); C, historical or uncertain designations. The interface shows these three categories. The original text is always kept as written, misspellings included; the category stands beside it, for searching and counting.
- **Brian's words:** "Groups A, B and C are approved. The interface shows three categories: A, name-bearing types; B, other type material; C, historical or uncertain designations. The original text is always kept as written, misspellings included; the category is stored beside it, for searching and counting."
- **Reason:** not recorded in the notes.
- **Status:** current ("stored beside it" is settled by D-630: no stored column, one shared rule). It confirms D-616; with D-626 it replaces D-603.
- **Applied:** branch fix/types-one-rule (TypeStatus.Group and its labels; TypeStatusTest), held: not merged; definition D-TYP-2

### D-621 · 2026-12-24 05:05 · counts

- **Decision:** "Type/Syntype" (2 records) is group A for now and goes on the review list. Neoparatype, lectoparatype and allolectotype are group C. Topotype and homotype are kept and shown, and never counted as types.
- **Brian's words:** "\"Type/Syntype\" (2): A for now, on the review list. Neoparatype, lectoparatype, allolectotype: C. Topotype and homotype: kept, never counted as types."
- **Reason:** not recorded in the notes.
- **Status:** current (answers the open points of D-616)
- **Applied:** branch fix/types-one-rule (TypeStatusTest), held; definition D-TYP-2

### D-622 · 2026-12-24 05:05 · counts

- **Decision:** A mixed value, one that names two or more different kinds of type (such as "Holotype, Paratype"), is group C until it has been reviewed one by one. A repeat of one kind ("Paratype, Paratype") is not mixed.
- **Brian's words:** "Mixed values such as \"Holotype, Paratype\": C until reviewed one by one."
- **Reason:** One record can stand for several individuals or parts; which of them is the name-bearing type has to be read from the notes.
- **Status:** current (replaces the proposal of 24 Dec 04:50 that a mixed value takes the name-bearing kind)
- **Applied:** branch fix/types-one-rule (TypeStatus.kinds, TypeStatusTest.testAMixedValueIsGroupCUntilReviewed), held; definition D-TYP-2

### D-623 · 2026-12-24 05:05 · counts

- **Decision:** Rule of 8 December, recorded here: a pin holding the holotype and paratypes without codes of their own is the holotype. First case, Neivamyrmex foveolatus (from AntWeb's own specimen notes): MZSP0082412 is a pin with 2 males and is group A; MZSP0082413 (the head) and MZSP0082414 (the genitalia) of one of them are part records and stay in C. Three records, two individuals, matching the holotype and one paratype of the original description. The museum's own upload stays the source: no edit on AntWeb.
- **Brian's words:** "My rule of 8 December (a pin holding the holotype and paratypes without codes of their own is the holotype) makes MZSP0082412 A. The two part records stay in C. The museum's own upload stays the source; no edit on AntWeb."
- **Reason:** The specimen notes show what each record is.
- **Status:** current. NOT applied in the code: the rule reads the value only, and all three records carry the same mixed value, so all three are C until a per-record review result has a place to be kept (the "Type of" fields of D-631) or the museum changes its upload (D-501).
- **Applied:** not applied; the three records are printed by the read-only block (part f); recorded in: chat of 2026-12-24

### D-624 · 2026-12-24 05:05 · counts

- **Decision:** A type whose name does not match an AntCat name keeps its status and its group, and counts like any other. Such records are reported apart as "not yet linked to an AntCat name".
- **Brian's words:** "A type whose name does not match AntCat keeps its status and its group. Report those separately as \"not yet linked to an AntCat name\"."
- **Reason:** not recorded in the notes.
- **Status:** current. It replaces the sentence of D-615, "A designation for a name AntCat does not have is shown but not counted in the Types number until AntCat has the name."
- **Applied:** branch fix/types-one-rule (the rule reads the value and the red flag only: TypeStatusTest.testTheGroupDoesNotDependOnAnyNameAndTopotypeHomotypeNeverCount), held; read-only block part b

### D-625 · 2026-12-24 05:05 · counts

- **Decision:** "holotype (?)" in AntCat's type text is not converted to syntype as a general rule. The agreed treatment of the 233 records of the 21 December inventory (AntWeb's label stays syntype) stands for those 233 only.
- **Brian's words:** "\"holotype (?)\" in AntCat: no general conversion to syntype. The agreed treatment of the 233 stands for them only."
- **Reason:** not recorded in the notes.
- **Status:** current (narrows D-505)
- **Applied:** no code; recorded in: chat of 2026-12-24

### D-626 · 2026-12-24 05:05 · counts

- **Decision:** AntWeb counts specimen records. Where a number of types could be read as individuals, the wording is "type specimen records". A head and the genitalia of one ant can be two records.
- **Brian's words:** "AntWeb counts specimen records. Say \"type specimen records\" where a number could be read as individuals."
- **Reason:** Part records exist (the Neivamyrmex foveolatus case: three records, two individuals).
- **Status:** current
- **Applied:** branch fix/types-one-rule: tooltip of the Types column of a search's species list; held. Still to word: "N with type specimens" in the count lines (counts species, left as it is), "Type specimens:" on taxon pages, "List of type specimens from the museum", the "Has type specimens" icon title.

### D-627 · 2026-12-24 05:05 · how we work

- **Decision:** The types change is not merged until Brian has seen the exact vocabulary and the revised totals. Values that are not a type status at all (158 by the first count) go on a data cleaning list per owner group. No curator emails.
- **Brian's words:** "Hold the merge until I have seen the exact vocabulary and the revised totals. This replaces any earlier conditional yes."; "Incorrect field contents (158) go on a data cleaning list per owner group."; "No curator emails."
- **Reason:** not recorded in the notes.
- **Status:** current (first condition lifted by D-639; a condition added by D-641; the merge allowed for 25 December by D-651)
- **Applied:** read-only block types-audit-2.sh (parts a and e), to be run by Brian; nothing pushed

### D-628 · 2026-12-24 05:05 · counts

- **Decision:** The review of the group C records (424 by the first count) is a scientific curation project of its own. It goes to the chat "AntCat: Bradley and types", with a file: code, owner group, name on AntWeb, type status text, caste, locality, specimen notes.
- **Brian's words:** "The review of the 424 group C records is a scientific curation project of its own. It goes to the chat \"AntCat: Bradley and types\". Give it the file: code, owner group, name on AntWeb, type status text, caste, locality, specimen notes."
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** the file is written by the read-only block (part d, group-c.tsv on the server); handing it over is still to do

### D-629 · 2026-12-24 05:05 · names

- **Decision:** The spelling history is developed as a permanent part of the nightly update. It keeps old spelling, new spelling, AntCat taxon ID and date, and every intermediate spelling. A respelling (same ID, same genus, same rank) is told apart from a change of combination, status or identity. The uploaded determination is never overwritten. Ambiguous matches, reused spellings and changed IDs are held for review. If a night's AntCat file is incomplete, nothing is recorded. First a historical dry run from the archived AntCat files, read-only. No production writes, the table itself included, until Brian has reviewed the dry run. Until then every archived AntCat file is kept.
- **Brian's words:** "Go ahead with developing the mechanism as a permanent part of the nightly update"; "First a historical dry run from the archived AntCat files, read-only ... No production writes, including the table itself, until I have reviewed it. Until then keep every archived AntCat file."; 05:12: "Report also: which dates the archived AntCat files cover, the gaps, the ambiguous matches, and the specimens that would be reconciled, by owner group. If a cleanup would delete any archived AntCat file, exclude them before tonight's 21:00 run: that is my yes for that one change."
- **Reason:** Principle D-613.
- **Status:** current. It carries D-614 forward: the design may now be developed; the class 3 hold on production writes stays.
- **Applied:** design note and read-only block (spelling-history-design.md, spelling-dry-run.sh). Checked on master 0d9e687c, 24 Dec: no cleanup deletes web/upload/<date>-worldants.txt (bin/admin.sh runs only bin/clearDisk.py, which touches Tomcat's logs, last year's web/log/bak folder and the generated download files), so no change was needed for the 21:00 run.

### D-630 · 2026-12-24 05:12 · counts

- **Decision:** No stored column for the category now. One shared rule works the category out from the original text everywhere on AntWeb.
- **Brian's words:** "No stored column now, and no sheet needed. One shared rule works the category out from the original text everywhere on AntWeb."
- **Reason:** not recorded in the notes.
- **Status:** current (settles "the category is stored beside it" of D-620)
- **Applied:** branch fix/types-one-rule: TypeStatus.groupOf (Java) and TypeStatus.groupSql (the same steps in SQL), compared on 82 example values; held

### D-631 · 2026-12-24 05:12 · counts

- **Decision:** Roadmap, 2027. (1) Four separate measures: type specimen records; individual type specimens; names represented by type material; names whose name-bearing type is imaged. Part records (head, genitalia) must not count as individuals. (2) For the "Type of" design, these fields are designed together: original type status; standardized type status; category; "Type of" (AntCat ID); verification status (inferred, verified, uncertain, disputed); evidence; verified by and date. (3) A global type imaging report from AntCat and AntWeb together, by genus, institution and country: available names with a documented name-bearing type, how many are located, how many are imaged.
- **Brian's words:** "Four separate measures: type specimen records; individual type specimens; names represented by type material; names whose name-bearing type is imaged. Part records (head, genitalia) must not count as individuals."; "For the \"Type of\" design in 2027, put these fields on the roadmap to be designed together: original type status; standardized type status; category; \"Type of\" (AntCat ID); verification status (inferred, verified, uncertain, disputed); evidence; verified by and date."; "a global type imaging report from AntCat and AntWeb together. By genus, institution and country: available names with a documented name-bearing type, how many are located, how many are imaged."
- **Reason:** not recorded in the notes.
- **Status:** for later (2027). It extends D-619 and replaces the "three numbers" of D-604.
- **Applied:** not built; first read-only counts in types-audit-2.sh part g

### D-632 · 2026-12-24 05:12 · names

- **Decision:** Two lists of 12 names are kept apart in every note. List A: 12 of the 39 ending variants, 93 specimens, all from other groups, still unrecognized (Axinidris gabonica, Baracidris pilosa, Iridomyrmex neocaledonica, six Leptanilloides, Microdaceton tibialis, Myopias maligna, Philidris cordata); they need the spelling mechanism. List B: the 12 CAS names of 17 December, corrected in TaxonWorks, 46 specimens (Cyphoidris spinosa; Leptanilloides amazonus, biconstrictus, improvisus, legionarius, sculpturatus; Philidris brunnea, cordata, cordata fusca, protensa, stewartii, laevigata; 11 applied, 1 already matching). Five names are on both lists.
- **Brian's words:** "They are different lists. Please keep them apart in the notes."
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** spelling-dry-run.sh parts 5b (list A) and 6 (list B); recorded in: chat of 2026-12-24

### D-633 · 2026-12-24 05:12 · how we work

- **Decision:** #528 and #530 merge after the daily update by the usual rules and are then reviewed on production. The types change and the unrecognized-genus change wait until Brian has seen their numbers. No production data corrections and no curator emails.
- **Brian's words:** "#528 and #530: merge after the daily update by the usual rules, then review them on production. The types change and the unrecognized-genus change wait until I have seen their numbers. No production data corrections and no curator emails."
- **Reason:** not recorded in the notes.
- **Status:** current (amends D-611; for the types change replaced by D-639 and D-651, for the unrecognized-genus change by D-642)
- **Applied:** recorded in: chat of 2026-12-24

### D-634 · 2026-12-24 05:12 · downloads and access

- **Decision:** The upload line of a specimen: any curator can open it (D-080, D-610), but a curator of another group sees only the columns AntWeb uses. Columns that AntWeb ignores or does not show on the specimen page, and the raw text of the line, are shown only to the owning group and administrators. Whole upload files are own group only (D-156). Built as one shared rule (UploadLineColumns): a column counts as used when the upload reads it into a specimen field and the public specimen page prints that field.
- **Brian's words:** "My rule stands: any curator can open the upload line of a specimen (D-080); whole files are own group only; upload reports stay public (D-554). One change: a curator of another group sees only the columns AntWeb uses. Columns that AntWeb ignores or does not show on the specimen page (for example UnpublishedType, OnLoan, DNANotes, "DNA prepared by", dataGeneralizations), and the raw text of the line, are shown only to the owning group and administrators. This narrows access, so my agreement here is the yes: build it, test it as a curator of another group, and merge it by the usual rules."
- **Reason:** other groups' unpublished type designations, loans and working notes are not AntWeb data.
- **Status:** current (amends D-080 and D-610)
- **Applied:** branch fix/upload-line-columns-by-group (class 3, his yes above); UploadLineColumnsTest, tests/e2e/test_upload_line_columns.py

### D-635 · 2026-12-24 05:12 · downloads and access

- **Decision:** Upload reports stay public (D-554). The sections a public report can open are checked over several groups for unpublished names, notes or locality details that the public specimen page does not show; the findings go to Brian. Nothing in the reports is changed before he answers.
- **Brian's words:** "Then check the sections a public report can open, over several groups, and tell me if any shows unpublished names, notes or locality details that the public specimen page does not show. Change nothing in the reports before I answer."
- **Reason:** not recorded in the notes.
- **Status:** current (open: his answer after the check)
- **Applied:** read of the code 24 Dec; look at real reports of several groups still to do

### D-636 · 2026-12-24 05:19 · names

- **Decision:** The archived AntCat files (web/upload/<date>-worldants.txt, one for every AntCat file AntWeb loaded) are protected from routine cleanup and kept for good. The retention policy, the storage they need and any gaps in the archive are documented. Both lists of 12 names are test cases of the historical spelling dry run: how many of the 93 unrecognized specimens (list A) would have been reconciled correctly, and that the 46 CAS specimens already corrected through TaxonWorks (list B) would stay unchanged; exceptions are investigated.
- **Brian's words:** "Approved to protect archived AntCat files from routine cleanup. Please document the retention policy, current storage requirements and any gaps in the archive."; "These files are becoming an important resource for reconstructing the history of taxonomic changes, independently of the immediate spelling problem."; "For the historical spelling dry run, use both lists of 12 as test cases."
- **Reason:** The files are the record of taxonomic changes, beyond the spelling problem.
- **Status:** current. D-768 (1 Jan 2027) says it holds for production's archive; the staging server's copies are not the archive.
- **Applied:** branch docs/antcat-archive-retention (docs/antcat-archive-retention.md; bin/clearDisk.py isAntcatArchive; tests/unit/test_antcat_archive_kept.py), local, not pushed; storage figures and gaps to be filled from spelling-dry-run.sh (part 1, part 2, TEST CASES)

### D-637 · 2026-12-24 05:26 · uploads

- **Decision:** The DNANotes field is shown to the public. The upload reads it into "DNA extraction notes", which the public specimen page prints; so on the upload line it is among the columns a curator of another group sees (D-634).
- **Brian's words:** "show to public the DNANotes field"
- **Reason:** The public specimen page already prints the field; hiding it on the upload line alone would hide nothing.
- **Status:** current (settles the one column of D-634's examples that the rule shows)
- **Applied:** branch fix/upload-line-columns-by-group, as built (UploadLineColumns: DNANotes is a shown column); no change to the specimen page; recorded in: chat of 2026-12-24

### D-638 · 2026-12-24 05:45 · how we work

- **Decision:** The key the code review of pull requests uses to call Claude from GitHub was replaced on 24 December by one without an expiry date, in each repository that has one, because the gate depends on that review and the old key was about to expire. After a day of the new key working, the review moves to the connection that needs no stored key (the CI route of the Claude Console); the key is kept until that connection has passed a test on a pull request, and is deleted only with Brian Fisher's yes. Details kept privately.
- **Brian's words:** "done: after testing for a day lets try the direct route you suggested"
- **Reason:** A key that expires stops the review, and with it the gate; a connection without a stored key has nothing to expire or to paste.
- **Status:** current
- **Applied:** the review workflows (claude-review, claude-audit) use the new key from 24 December; the no-key connection: not built, from 25 December; recorded in: chat of 2026-12-24

### D-639 · 2026-12-24 06:38 · counts

- **Decision:** The types counting rule is approved. Type specimen records in group A (name-bearing: holotype, lectotype, neotype, syntype) and group B (other type material: paratype, paralectotype) count, without red-flagged records. Group C is kept, shown and searchable, not counted. "type" alone, typus and cotype stay in C and "syntype" is never inferred from them; topotype and homotype stay in C and never count; mixed values stay in C for now. The uploaded text is always kept. Two vocabulary fixes are part of it: a doubled or swapped letter in a type word goes to its word ("paratyype" is B), and the bare letters "typ" inside another word or code are no type word. Production, 24 Dec, by the final rule: 36,338 counted today, 35,948 after (A 20,792, B 15,156); group C 479; 158 values that are not a type status; 48 red-flagged.
- **Brian's words:** "Types counting rule: approved. A and B count, without red-flagged records. C is kept, shown and searchable, not counted. \"type\" alone, typus and cotype stay in C; never infer \"syntype\" from them. Topotype and homotype stay in C and never count, as decided. The uploaded text is always kept. Mixed values stay in C for now. Include your two vocabulary fixes."
- **Reason:** he had seen the exact vocabulary and the totals of production (the condition of D-627).
- **Status:** current
- **Applied:** not yet: pull request of branch fix/types-one-rule (TypeStatus, TypeStatusTest); definition D-TYP-2. Amends D-616, D-620 to D-622 (approves them); lifts the first condition of D-627.

### D-640 · 2026-12-24 06:38 · counts

- **Decision:** The number is called "type specimen records" everywhere. It is not a count of individual ants or of names.
- **Brian's words:** "Call the number \"type specimen records\" everywhere. It is not a count of individual ants or of names."
- **Reason:** a head and the genitalia of one ant can be two records; a name can have many records.
- **Status:** current
- **Applied:** not yet: same pull request (the species table's column and its download, the museum's list link, the species summary, the mark's title); definition D-TYP-3. Confirms D-626. Left as they are, because they count species, not records: "N with type specimens" in a search's count line.

### D-641 · 2026-12-24 06:38 · counts

- **Decision:** The types change is not released until group C is visible. In the same change: on the species page a separate line, clearly different from the type mark, "Type status requires review", with a link to those specimens; the same status in search. No name with historical type material may lose every sign of it. Brian is given the 91 names that lose the stored mark, by reason (only C records, not a type status, red-flagged), and the revised totals. If this is not ready on 24 December, the whole types change waits for January. 91 is right (confirmed on production, 24 December 07:39). A second count gave 71 because it asked only for names with no counted record left (55 with only group C records, 13 with only red-flagged records, 1 mixed, 1 with a value that is no type status, 1 "(indet)"); it left out 20 "(indet)" names that do have counted type specimens filed under them. An "(indet)" name never carries the name mark, so these lose it too; their 55 type specimens stay counted.
- **Brian's words:** "Do not release this until group C is visible. Add to the same change: on the species page, a separate line, clearly different from the type mark, such as \"Type status requires review\", with a link to those specimens; the same status in search. Then no name with historical type material loses every sign of it. Give me the 91 names by reason (only C records, not a type status, red-flagged) and the revised totals. If this is not ready today, the whole types change waits for January."
- **Reason:** 91 names lose the type mark under the rule, most of them because their only records are "type" alone.
- **Status:** current
- **Applied:** not yet: same pull request (TaxonPages.typeReviewHtml, common/typeReviewNote.jsp, the search's Type category, SpecimenShow.typeBadgeFor; tests/e2e/test_type_review.py); read-only block 6 (the names by reason). Adds a condition to D-627.

### D-642 · 2026-12-24 06:38 · counts

- **Decision:** The unrecognized-genus change is held until the spelling reconciliation is live; then its count is run again and the remaining cases go to Brian.
- **Brian's words:** "Unrecognized genus: hold until the spelling reconciliation is live, then rerun and bring me the remaining cases."
- **Reason:** three of the genera that would leave a country's list (Microdaceton in Liberia and Côte d'Ivoire, Baracidris in Kenya) are there under names AntCat respelled in November: the genus is really there.
- **Status:** current (dated by D-662: rerun after the spelling reconciliation is live, planned 28 December)
- **Applied:** not yet (branch fix/unrecognized-genus-out is not pushed). Amends D-611 and D-633 (the change was to go on as built, then to wait for its numbers).

### D-643 · 2026-12-24 06:38 · how we work

- **Decision:** The day closes with what is running (the historical spelling dry run, pull requests #530 and #531) and one closing note to Brian: what is live, what is held and what it waits for, what is first in January. No production data corrections and no curator emails.
- **Brian's words:** "Finish what is running (block 2, #530, #531), then send me one closing note: what is live, what is held and what it waits for, what is first in January." and "No production data corrections and no curator emails."
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** the closing note in the chat, 24 Dec 2026. Repeats D-627 and D-633 on corrections and emails.

### D-644 · 2026-12-24 06:38 · names

- **Decision:** For January 2027, first: the spelling reconciliation. It works on stored specimens and on future uploads, needs no resubmission by a curator, and keeps the uploaded name and the reason for each change. Documented AntCat spelling changes are kept apart from typing errors in an upload; no AntCat record is created for an unpublished error.
- **Brian's words:** "Spelling reconciliation first: works on stored specimens and future uploads, needs no resubmission, keeps the uploaded name and the reason for each change. Documented AntCat spelling changes are kept apart from typing errors in an upload; do not create AntCat records for unpublished errors."
- **Reason:** "the great flaw in antweb is that we have curators that don't resubmit their data" (Brian, 24 Dec 2026 06:27).
- **Status:** for later (recorded for January 2027; dated by D-662: the result is shown on 27 December, live on 28 December if Brian says yes; D-667: what the table holds)
- **Applied:** not yet. Carries D-613, D-614, D-629 and D-636 forward.

### D-645 · 2026-12-24 06:38 · counts

- **Decision:** For January 2027: "Type of" links a specimen to an AntCat protonym, independently of its present identification. The 733 type specimen records whose named taxon is not among AntCat's current names and the 2,734 whose text names no taxon belong to this work. The wording of the species-level mark is reviewed then ("Includes type material"), because a morphospecies has no type of its own.
- **Brian's words:** "\"Type of\": links a specimen to an AntCat protonym, independently of its present identification. The 733 unlinked and 2,734 unnamed records belong here. Review the wording of the species-level mark then (\"Includes type material\"), because a morphospecies has no type of its own."
- **Reason:** most of the 733 are original combinations and respelled names, so the match has to be to protonyms, not to current names.
- **Status:** for later (recorded for January 2027; D-662 and D-663: it gets a date in the week after 24 December, or the reason it waits)
- **Applied:** not yet. Carries D-619, D-624 and D-631 forward.

### D-646 · 2026-12-24 06:38 · counts

- **Decision:** For January 2027: the 61 mixed type status values are reviewed one by one. The test case is Neivamyrmex foveolatus, MZSP0082412: that record holds the holotype and the paratype.
- **Brian's words:** "The 61 mixed records, one by one. Neivamyrmex foveolatus MZSP0082412 is the test case: it holds the holotype and the paratype."
- **Reason:** not recorded in the notes.
- **Status:** for later (recorded for January 2027; D-662 and D-663: it gets a date in the week after 24 December, or the reason it waits)
- **Applied:** not yet. Carries D-622 and D-623 forward.

### D-647 · 2026-12-24 06:38 · counts

- **Decision:** For January 2027: a read-only check for names with more than one holotype, lectotype or neotype record, or with conflicting primary types; parts that have their own codes are marked as parts. Review lists only, no change of data.
- **Brian's words:** "A read-only check for names with more than one holotype, lectotype or neotype record, or with conflicting primary types; parts with their own codes marked as parts. Review lists only."
- **Reason:** not recorded in the notes.
- **Status:** for later (recorded for January 2027; dated by D-668: the review list on 29 December)
- **Applied:** not yet. Related: the 112 names with more than one holotype, lectotype or neotype of the type inventory of 21 Dec 2026.

### D-648 · 2026-12-24 06:38 · counts

- **Decision:** For January 2027, a question for Brian to settle: Formica megacephala has 1 neotype and 49 CASENT records marked "paratype". A neotype has no paratypes; what should the status of those 49 records be?
- **Brian's words:** "Formica megacephala: 1 neotype and 49 CASENT records marked \"paratype\". A neotype has no paratypes; what should their status be?"
- **Reason:** not recorded in the notes.
- **Status:** for later (recorded for January 2027; D-669: the publication is quoted first, 29 December); open question
- **Applied:** not yet. CAS type data is corrected in TaxonWorks, never only in AntWeb (D-501).

### D-649 · 2026-12-24 06:38 · counts

- **Decision:** For January 2027, a question for Brian: should a genus identification count for a place when only the species name is unresolved? List entries without specimens, and museum or project lists, are looked at separately.
- **Brian's words:** "Unrecognized genus, a question for me: should a genus identification count for a place when only the species name is unresolved? List entries without specimens, and museum or project lists, are looked at separately."
- **Reason:** of the 49 genus-and-place cases counted on production, 46 have real specimens there under an unidentifiable or unrecognized species name.
- **Status:** for later (recorded for January 2027; D-662 and D-663: it gets a date in the week after 24 December, or the reason it waits); open question
- **Applied:** not yet. Bears on D-584, D-590 and D-611.

### D-650 · 2026-12-24 06:38 · counts

- **Decision:** For January 2027: four numbers for the type imaging project, each defined apart: type specimen records; individual type specimens; names with name-bearing type material; names whose name-bearing type is adequately imaged.
- **Brian's words:** "Four numbers for the type imaging project, each defined apart: type specimen records; individual type specimens; names with name-bearing type material; names whose name-bearing type is adequately imaged."
- **Reason:** not recorded in the notes.
- **Status:** for later (recorded for January 2027; D-662 and D-663: it gets a date in the week after 24 December, or the reason it waits)
- **Applied:** not yet. Refines the four measures of D-631 (the fourth is now "adequately imaged"); definition D-TYP-3 lists the measures.

### D-651 · 2026-12-24 06:45 · releases

- **Decision:** The types change (branch fix/types-one-rule, pull request #532) is merged on 25 December 2026. This is Brian Fisher's yes for the merge. The conditions he set stand: group C visible in the same change (D-641), the two vocabulary fixes (D-639), the wording "type specimen records" (D-640), a clean full run on staging, a code review without a blocker, one daily update on staging with the change, and an open gate after production's daily update of that day has ended.
- **Brian's words:** "Merge types chnages tomorrow: go for merge on 25 December"
- **Reason:** the change reads the stored type flag at the daily update, so it needs one daily update on staging first; that is the night of 24 to 25 December.
- **Status:** current (answers the "today, or it waits for January" of D-641)
- **Applied:** pull request #532; on staging from the evening of 24 December; recorded in: chat of 2026-12-24

### D-652 · 2026-12-24 07:05 · how we work

- **Decision:** Order on staging for 24 December: #530 (API page), #531 (this record), then the types change #532 in the evening, which stays on staging overnight and is merged on 25 December. The types change has priority on staging over the search fixes and everything else. Then the closing note. No new reviews on 24 December.
- **Brian's words:** "Types (#532): good. Staging this evening, merge on 25 December as agreed. It has priority on staging over everything below." and "Then the closing note, as planned. No new reviews today."
- **Reason:** staging holds one pull request at a time, and the types change must be there through the daily update.
- **Status:** current
- **Applied:** the work list of 24 December; recorded in: chat of 2026-12-24

### D-653 · 2026-12-24 07:05 · search

- **Decision:** The faults found by the final review of the search tools go out in two pull requests. The first holds only the seven worst: (1) wrong status icons on genus and subfamily lists; (2) the caste buttons of Compare images count only specimens that have the view shown; (3) a count line that reads "84 specimens · 99 workers with images, from all of AntWeb"; (4) genus and subfamily tallies stop at 50,000 specimens; (5) lists cut off at the right on a phone; (6) "Contains" on the classic form finds only exact matches when names are pasted; (7) with eight species, the codes of Compare images run into the next column. It goes to staging on 24 December only if it delays none of #530, #531 and the types change; otherwise after the types merge. The about 40 smaller faults go in a second pull request, later; the list is kept; anything that is a matter of taste is left out. After each release the seven are checked on production, on a computer and on a phone, and Brian is told which are fixed.
- **Brian's words:** "Search tools: First pull request: only the seven worst faults. It goes to staging today only if it does not delay #530, #531 or types; otherwise after the types merge. The 40 smaller ones: a second pull request, later. Keep the list. Leave out anything that is a matter of taste. After each release, check the seven on production, on a computer and on a phone, and tell me which are fixed."
- **Reason:** not recorded in the notes.
- **Status:** current (carries out "No new features until the new search tools are right")
- **Applied:** not yet (two local branches); recorded in: chat of 2026-12-24

### D-654 · 2026-12-24 07:05 · places

- **Decision:** The Specimens number of a place page must equal the search for the same place. "(indet)" and uncurated morphospecies count as specimens; red-flagged specimens and non-ants never do. Everything on the page that uses the same count is corrected with it: Specimens, Imaged specimens and the specimens by subfamily. The species, genera and subfamily numbers do not change. One rule for every kind of place (country, adm1, bioregion, museum, region). It is built after the types merge, not together with it, so that it is clear which change moved a number, with a test that the place page and the search give the same number. Counted on production on 24 December: country and adm1 pages sum only the rows of the place's species list, which leave those names out (Mayotte 1,696 on the page, 1,801 in the search: 93 specimens of uncurated morphospecies and 12 of "(indet)"; Madagascar 116,888 against 141,632); bioregion and museum pages already count them and differ from the search only by red-flagged specimens (Malagasy 2, CASC 261). Proceratiinae: 1,473 for the bioregion Malagasy is Madagascar 1,328, Seychelles 97 and Mauritius 48; the page of Madagascar shows 510 because 758 specimens of uncurated morphospecies and 60 of "(indet)" are left out.
- **Brian's words:** "Place page specimens: a fault, already decided. \"(indet)\" and uncurated morphospecies count as specimens; red-flagged specimens and non-ants never do. The place page must equal the search for the same place" and "Bioregion and country: one rule for every kind of place" and "Build it after the types merge, not together with it, so that we can tell which change moved a number. Add a test that the place page and the search give the same number."
- **Reason:** the general rule of taxonomic counts (D-578): a specimen always counts as a specimen, whatever the rank it is identified to.
- **Status:** current (amends D-034, D-047 and D-111: the number is no longer the sum of the list rows; dated by D-662: live on 26 December)
- **Applied:** not yet; definition D-SPM-2; read-only count of ten places on production, 24 Dec 2026; recorded in: chat of 2026-12-24

### D-655 · 2026-12-24 07:05 · design

- **Decision:** The enlarged map of a genus page uses the same rule as the map of a search: where species share a locality the dot is split. Display only.
- **Brian's words:** "Genus page map: use the same rule as the search map, the split dot. Record it for January, display only."
- **Reason:** the two maps of the same specimens gave different locality counts in their legends (one dot per species on the genus page, split dots in the search).
- **Status:** for later (first recorded for January 2027; by D-662 it is display work that goes in whenever staging is free)
- **Applied:** not yet; recorded in: chat of 2026-12-24

### D-656 · 2026-12-24 07:05 · search

- **Decision:** Compare images of a pasted list of specimen codes stays as it is (it shows what View images shows for the list).
- **Brian's words:** "Compare images of a pasted code list: leave as it is. Record it for January."
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** no change; recorded in: chat of 2026-12-24

### D-657 · 2026-12-24 07:21 · counts

- **Decision:** A name whose type specimen records are all red-flagged shows a separate line on its species page, "Type records flagged for review", linked to those records. They are not counted and the name gets no type mark. If the line cannot be added safely before the types change goes to staging on the evening of 24 December, the types change is merged without it and the line follows in the next pull request. Brian is given the 13 names with the reason for each red flag.
- **Brian's words:** "The 13 names whose type records are all red-flagged: show a separate line, \"Type records flagged for review\", linked to those records. Not counted, no type mark. If it cannot be added safely before staging this evening, merge types without it and add it in the next pull request. List the 13 with the reason for each red flag."
- **Reason:** no name with type material loses every sign of it (D-641); a red-flagged record is still never counted (D-639).
- **Status:** current
- **Applied:** not yet; definition D-TYP-2; recorded in: chat of 2026-12-24

### D-658 · 2026-12-24 07:21 · places

- **Decision:** Specimens under an unrecognized name count as specimens on place pages, so that the page equals the search. They never count as species.
- **Brian's words:** "Unrecognized names: their specimens count on place pages, so that the page equals the search. They never count as species."
- **Reason:** the same as D-654; on production the search counts 1,255 such specimens for the United States that its page leaves out.
- **Status:** current (adds to D-654)
- **Applied:** not yet; definition D-SPM-2; recorded in: chat of 2026-12-24

### D-659 · 2026-12-24 07:21 · places

- **Decision:** Project pages: red-flagged specimens are taken out of the Specimens number, and nothing else changes.
- **Brian's words:** "Projects: take out red-flagged specimens, nothing else."
- **Reason:** a project has no place of its own and so no search to equal; on production its page already counts everything else (the largest curated project: 255 red-flagged specimens are the whole difference).
- **Status:** current
- **Applied:** not yet; definition D-SPM-2; recorded in: chat of 2026-12-24

### D-660 · 2026-12-24 07:21 · places

- **Decision:** Specimens identified only to family get their own row in "specimens by subfamily" on a place page, so that the rows add up to Specimens.
- **Brian's words:** "Specimens identified only to family: give them their own row in \"specimens by subfamily\", so that the rows add up to the total."
- **Reason:** such specimens have no subfamily (Madagascar 389, United States 673), so without a row the chart is short of the total.
- **Status:** current
- **Applied:** not yet; definition D-SPM-2; recorded in: chat of 2026-12-24

### D-661 · 2026-12-24 07:21 · uploads

- **Decision:** A caste text "Female" is never turned into worker or queen by a rule. The request to the TaxonWorks side about the CAS specimens whose caste AntWeb cannot read is drafted and shown to Brian first; it is not posted before he has seen it.
- **Brian's words:** "TaxonWorks request on castes: draft it and show it to me. Do not post it. \"Female\" is never turned into worker or queen by rule."
- **Reason:** "Female" does not say which caste the ant is; the caste has to come from the source of the record.
- **Status:** current; the draft was seen and corrected by Brian at 07:25 ("Count again, ants only, with each record in one group, so that the groups add up to the total. Leave non-ants out of the voucher question. Then post it without coming back to me. Questions only, no edits in TaxonWorks.")
- **Applied:** posted 24 December 07:35: 7,567 ants with a text that gives no caste (7,033 "Female", 282 DNA vouchers, 252 others) and 118 vouchers without a text; definition D-NUM-10 is unchanged

### D-662 · 2026-12-24 07:21 · how we work

- **Decision:** The work recorded on 24 December "for January" is not left for January. One change that moves numbers goes live per day, in this order: Friday 25 December, types (nothing may delay it; before the merge Brian is told why the first count gave 91 names losing the mark and the second 71). Saturday 26 December, place counts (D-654, D-658 to D-660), with one line in the release notes saying why the specimen numbers of countries and regions rise; California's 733 specimens of valid names that are not on its list are traced and reported, and nothing is changed there yet. Sunday 27 December, the spelling result is shown to Brian before anything is written: the names and specimens that would change, a review list (Monomorium opacior and the three names with a different epithet) and why 30 names (439 specimens) are unrecognized. Monday 28 December, spelling live if Brian says yes; then the unrecognized-genus list is run again and the remaining cases go to him. Display work (the seven search faults, the smaller ones, the split dot on genus maps) goes in between, whenever staging is free. A date that is not realistic is said so, with the date that can be kept.
- **Brian's words:** "do not leave this work for January, because by then nobody will remember the details" and "One change that moves numbers per day, in this order" and "If a date is not realistic, tell me and give the date you can keep."
- **Reason:** his words: by January nobody will remember the details.
- **Status:** current (gives dates to D-642, D-644, D-654 and D-655, which were recorded for January 2027 or without a date; California closed by D-666; dates and conditions agreed by Brian, 24 December 07:25)
- **Applied:** the work list of 24 December; recorded in: chat of 2026-12-24

### D-663 · 2026-12-24 07:21 · how we work

- **Decision:** The closing note of 24 December is sent when #530 and #531 are live. It goes through everything recorded "for January" that day and gives each item a date in the following week, or says in one line why it has to wait and for what. Each entry must be understandable without the conversation: what is wrong, an example, what Brian decided, the next step. No new questions on 24 December unless something blocks the types merge.
- **Brian's words:** "Go through everything you recorded \"for January\" today. Give each item a date in the next week, or say in one line why it has to wait and for what. Each entry must be understandable without this conversation: what is wrong, an example, what I decided, the next step." and "No new questions today unless something blocks the types merge."
- **Reason:** the same as D-662.
- **Status:** current (amends D-643: the note also dates every "for January" item of D-644 to D-650)
- **Applied:** the closing note in the chat, 24 Dec 2026

### D-664 · 2026-12-24 07:57 · counts

- **Decision:** An old type label on a specimen that is not type material is kept as written in one agreed wording, "type of <original name, author, year> (historical type label; not type material)". Exactly this wording is group C (historical or uncertain designation): shown, found by a type search, never counted. For CAS specimens it is written in TaxonWorks' verbatimTypeStatus, and AntWeb's upload reads that field for this one wording only, and only when typeStatus is empty; every other verbatimTypeStatus stays unread.
- **Brian's words:** "type of <original name, author, year> (historical type label; not type material)" (the wording, agreed in the chat about AntCat's types and passed on by the coordination board)
- **Reason:** not recorded in the notes.
- **Status:** current for keeping the label; its category is amended by D-704 (amends D-504 for this one wording; amended by D-665: live only on two conditions)
- **Applied:** not yet; branch feat/historical-type-label (TypeStatus.HISTORICAL_LABEL, TaxonWorksTransformer.typeStatus; TypeStatusTest, TypeStatusDbTest, TaxonWorksTransformFixtureTest); definition D-TYP-2 gets a sentence when it is live; recorded in: chat of 2026-12-24

### D-665 · 2026-12-24 12:05 · counts

- **Decision:** The 23 old type labels (D-664) go live on Sunday 27 December on two conditions. One: the full run on staging is clean, and the extra step is also tested in SQL. Two: a comparison before and after shows that only these 23 CAS specimens change; they land in group C and are not counted. If any other specimen gets a type status or changes group, the work stops and Brian is shown the list.
- **Brian's words:** "yes, merge it as planned for Sunday 27 December, on two conditions" and "a before and after comparison shows that only these 23 CAS specimens change. They land in group C and are not counted. If any other specimen gets a type status or changes group, stop and show me."
- **Reason:** not recorded in the notes.
- **Status:** current (Brian's yes for D-664, a class 3 change)
- **Applied:** not yet; the SQL test is TypeStatusDbTest (every pull request, MySQL 8.4); the comparison is a read-only script, run on production before the merge (old rule against new rule, 0 differences expected), on staging around one daily update, and on production around the daily updates that bring the labels, because the 23 labels are written in TaxonWorks only after the change is live; recorded in: chat of 2026-12-24

### D-666 · 2026-12-24 12:05 · lists

- **Decision:** California is closed, no repair. The 733 specimens that California's species list leaves out belong to 46 valid names that curators removed from that list. The specimens count for California (D-658 and D-654); the names stay off the list.
- **Brian's words:** "CALIFORNIA: closed. No repair. The specimens count, the names stay off the list, as decided. Record it."
- **Reason:** the trace of 24 December showed no fault: the names were removed by curators.
- **Status:** current (closes the California question of D-662)
- **Applied:** nothing to change; the specimens count with the place counts change (planned 26 December); recorded in: chat of 2026-12-24

### D-667 · 2026-12-24 12:05 · names

- **Decision:** The spelling result of Sunday 27 December: nothing is written before Brian's yes. He gets one short table with the 21 names whose ending changed, the 4 names on the review list and the 30 other names by reason. Monomorium opacior (57 specimens): the table says which species the synonym's AntCat ID (440706) belongs to, so that he can see whether any of these specimens could be that species. The 13 homonyms: the replacement name of each is listed as a proposal only, and the names once used for more than one species are marked, first Camponotus abdominalis (38 specimens, Field Museum).
- **Brian's words:** "no writes before my yes." and "A replacement name is the same taxon, but old determinations may be broader. Mark the cases where the old name was used for more than one species, starting with Camponotus abdominalis"
- **Reason:** a replacement name is the same taxon, but an old determination may have been meant more broadly.
- **Status:** current (adds to D-644 and D-662)
- **Applied:** not yet; shown on 27 December; recorded in: chat of 2026-12-24

### D-668 · 2026-12-24 12:05 · counts

- **Decision:** Names with more than one primary type record: a review list only, for Tuesday 29 December, no change of data. The 12 names with contradicting kinds (for example holotype and lectotype) come first. A group is added, "one specimen, probably two codes, within the same owner": at least 19 CAS names have an ANTWEB code and a CASENT code (for example Bothriomyrmex cuculus, ANTWEB1008369 and CASENT0911475); label text, caste and images are compared before they are called two specimens. Names whose codes stand next to each other (for example Camponotus bryani, CASENT0249095 and CASENT0249096) are kept apart: they may be parts or castes of one type, or an error. The records of Ponera grandis MZSP65800 and MZSP65801 (CAS) and of Dinoponera grandis MZSP0065800 and MZSP0065801 (MZSP), which look like the same pins, are shown together. The 15 names of the MZSP wait for an answer already asked for; nobody is written to.
- **Brian's words:** "a review list only, no data changes.", "Compare label text, caste and images before calling them two specimens.", "Put the 12 names with contradicting kinds first." and "Do not write to anyone."
- **Reason:** not recorded in the notes.
- **Status:** current (adds to D-647 and gives it a date: 29 December)
- **Applied:** not yet; recorded in: chat of 2026-12-24

### D-669 · 2026-12-24 12:05 · counts

- **Decision:** Formica megacephala, for Tuesday 29 December: before Brian decides about the 49 records marked "paratype" beside the neotype, he is given a quotation of what the publication that designated the neotype says about other specimens. If the 49 lose their type status, the former status stays in the specimen notes.
- **Brian's words:** "before I decide, quote what the publication that designated the neotype says about other specimens. If the 49 lose their type status, the former status stays in the specimen notes."
- **Reason:** a neotype has no paratypes (D-648).
- **Status:** current (gives D-648 its next step and a date: 29 December); open question
- **Applied:** not yet. CAS type data is corrected in TaxonWorks (D-501); recorded in: chat of 2026-12-24

### D-670 · 2026-12-24 12:05 · how we work

- **Decision:** Brian is written to only when something fails or needs his decision. Otherwise he gets one message, after the types merge, with the totals before and after. The types change is merged on 25 December about 06:15 Pacific; pull request #533 waits if time is short.
- **Brian's words:** "Write to me again only when something fails or needs my decision. Otherwise: one message after the types merge, with the before and after totals." and "#533 waits if time is short."
- **Reason:** not recorded in the notes.
- **Status:** current (adds to D-663: after the closing note)
- **Applied:** recorded in: chat of 2026-12-24

### D-671 · 2026-12-24 13:57 · how we work

- **Decision:** The docket of 24 December is cleared the same day and night, one change after the other: types (#532), the search faults (#533), place counts, the old type labels, spelling (built and tested, no production write before Brian's yes), then the second search batch and the genus map dots. A change that fails is put aside with one line, and the next one goes on. Brian gets one line when something goes live, fails or needs his decision. Place counts must be live before 04:45, so that the 05:00 update of 25 December writes the new numbers.
- **Brian's words:** "NEW ORDER: clear the docket today and tonight. This replaces the dates 25 to 28 December."
- **Reason:** not recorded in the notes.
- **Status:** current (replaces the dates of D-651, D-662, D-664, D-665 and D-670)
- **Applied:** recorded in: chat of 2026-12-24

### D-672 · 2026-12-24 13:57 · releases

- **Decision:** Code of the daily update may be merged after a clean run of staging's daily update that Claude starts by hand; it need not wait for the 05:00 run. Every other test and the release gate stay as they are.
- **Brian's words:** "Do not wait for the 05:00 staging update. Start it by hand (schedule.do?action=run, "Run it"), as you did on 18 November for #377 and #378, and count a clean run as the nightly check. All other tests and the gate stay as they are."
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** recorded in: chat of 2026-12-24

### D-673 · 2026-12-24 13:57 · uploads

- **Decision:** The old type labels go live the same night on the two conditions of D-665. The staging update does not include the TaxonWorks upload, so that step is tested apart on staging. When the change is live, one specimen gets its label in TaxonWorks first, then the other 22.
- **Brian's words:** "My two conditions stay. The update by hand on 18 November did not include the TaxonWorks upload, so test that step separately on staging."
- **Reason:** not recorded in the notes.
- **Status:** current (dates D-665)
- **Applied:** recorded in: chat of 2026-12-24

### D-674 · 2026-12-24 13:57 · names

- **Decision:** The spelling table is checked against the AntCat file of the day before anything is written, not against the export of 15 August. Nothing is written in production before a separate yes from Brian.
- **Brian's words:** "Check the table against today's AntCat file, not the one of 15 August. No production write before my yes, which I will send separately."
- **Reason:** not recorded in the notes. An example of why it matters: Monomorium nuptialis of the August export is Monomorium nuptiale in the file of 21 December.
- **Status:** current (adds to D-613)
- **Applied:** recorded in: chat of 2026-12-24

### D-675 · 2026-12-24 15:38 · names

- **Decision:** The 890 specimens of the approved list of 24 December (68 names; the names chat of AntCat made the list) are moved to the names AntCat has today: staging first, a backup, then the usual release steps. The 4 Camponotus abdominalis from Florida stay on hold. The uploaded name, the type status text, the owner group and the curator history stay; the old and new name, the AntCat ID, the reason and the date of each move are recorded. Afterwards Brian gets a report: specimens moved and exceptions, uploaded names recoverable, the Florida four unchanged, the 60 type records before and after, country lists, unrecognized names left by owner group, and after the next daily update that nothing went back.
- **Brian's words:** "Yes, I approve the 890 specimen updates, following staging, backup and the established release procedure. Keep the four Florida Camponotus abdominalis specimens on hold."
- **Reason:** not recorded in the notes.
- **Status:** current (carries out D-613)
- **Applied:** recorded in: chat of 2026-12-24

### D-676 · 2026-12-24 15:38 · names

- **Decision:** AntWeb follows AntCat's changes of spelling permanently and by itself, on six conditions shown on staging first: (1) documented changes of a stable AntCat ID are followed, a reversal too; (2) an old spelling resolves for existing specimens and for later uploads; (3) a new identification by the curator takes precedence; (4) a decision about single specimens (homonyms, divided species) is never a rule for the name, and ambiguous names stay for review; (5) a second run without new data changes nothing; (6) a missing, incomplete or unexpectedly changed AntCat file stops it, and the problem is reported.
- **Brian's words:** "Permanent automatic spelling reconciliation is also approved for documented, unambiguous changes, subject to the following conditions."
- **Reason:** not recorded in the notes.
- **Status:** current (adds to D-613; separate from D-675)
- **Applied:** recorded in: chat of 2026-12-24

### D-677 · 2026-12-24 15:38 · counts

- **Decision:** The unrecognized-genus change stays held. Brian first gets the figure of genera that would still leave a place's list (27 on 24 December) from a script anyone can run again, and the remaining cases one by one.
- **Brian's words:** "I want the reproducible figure of 27 and the remaining cases individually before deciding on that change. Keep the genus change held."
- **Reason:** not recorded in the notes.
- **Status:** current (adds to D-642)
- **Applied:** recorded in: chat of 2026-12-24

### D-678 · 2026-12-24 15:38 · uploads

- **Decision:** The TaxonWorks export is compared column by column with what AntWeb reads: columns left out on purpose are told apart from columns that should have been read. A regression test uses a representative export with filled columns, and an expected column that disappears or changes its name gives an explicit warning.
- **Brian's words:** "Expected columns that disappear or change names should generate an explicit warning."
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** PR #540 (TaxonWorksColumns, TaxonWorksColumnsTest): of the 93 columns of the export of 24 December, 50 are read and 43 are left out, each with its reason; recorded in: chat of 2026-12-24

### D-679 · 2026-12-24 15:38 · names

- **Decision:** For the 2027 road map: a permanent page for administrators, Name reconciliation report: how many specimens each AntCat change moved, which collections, which names remain unresolved and why, without running scripts.
- **Brian's words:** "I would also add a permanent administrative Name reconciliation report to the 2027 roadmap."
- **Reason:** not recorded in the notes.
- **Status:** for later (2027 road map, his own date)
- **Applied:** recorded in: chat of 2026-12-24

### D-680 · 2026-12-24 16:08 · counts

- **Decision:** The unrecognized-genus change is held in its present form. Brian proposes one policy by evidence: an identification is judged at each rank by itself, so a specimen identified only to a recognized genus, or under an unresolved epithet with a reliable current genus, supports the genus in the place but no species; a genus since divided goes to review; a literature name without independent support does not count. The 27 remaining cases are examined one by one first.
- **Brian's words:** "The central principle is that the reliability of an identification should be evaluated independently at each taxonomic rank."
- **Reason:** not recorded in the notes.
- **Status:** current (held). The policy would reverse D-584, D-590 and D-611. Brian, 2026-12-24 16:44: the question waits until the name reconciliation is live and the genus count has been run again ("lets wait on 3 as you suggest"); until then D-611 stands and the change is not put live. Answers D-649 when he decides
- **Applied:** not yet; recorded in: chat of 2026-12-24

### D-681 · 2026-12-24 16:08 · names

- **Decision:** The spelling mechanism covers taxon lists too, also entries that no specimen has. An entry keeps its source; a curator's additions and removals are kept.
- **Brian's words:** "Historical spelling reconciliation must also cover taxon lists that have no associated specimens."
- **Reason:** not recorded in the notes.
- **Status:** current (adds to D-676)
- **Applied:** not yet; recorded in: chat of 2026-12-24

### D-682 · 2026-12-24 16:09 · names

- **Decision:** The four Florida specimens of Camponotus abdominalis are approved for Camponotus floridanus, these four only. A historical taxonomic concept (a species since divided) is a category of its own: always an explicit decision with its basis, never an automatic update, no new determination and none attributed to a person. No production write before Brian has reviewed the updated dry run (894 to move, 0 held).
- **Brian's words:** "Read-only. No production writes until I have reviewed the updated dry run."
- **Reason:** not recorded in the notes.
- **Status:** current (amends D-675: the four are no longer on hold)
- **Applied:** not yet; recorded in: chat of 2026-12-24

### D-683 · 2026-12-24 16:08 · uploads

- **Decision:** AntWeb is to have, from TaxonWorks: otherCatalogNumbers (highest priority; several identifiers, searchable, shown, downloadable, in the API), PreparedBy and DatePrepared, verbatimLabel (with its line breaks; content and access reviewed before it is public), and the written elevation where the number is missing, without inferring a number. For recordNumber and the remarks he sees definitions and examples first. Designs and estimates come first; no schema change before he has reviewed them; apart from the release work now going.
- **Brian's words:** "Please prepare the design and implementation estimates before making database changes."
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not yet; recorded in: chat of 2026-12-24

### D-684 · 2026-12-24 16:08 · uploads

- **Decision:** The warnings about the TaxonWorks export are approved, at different levels: a required column missing stops the upload; a record without its code is refused; an optional column missing, a new column, and a column that had values and has none (with the previous and the current count) are told to the administrators; a column that is meant to be empty gives no repeated warning. One permanent document maps all columns: destination, transformation, visibility, search, downloads, API, and the reason for any left out.
- **Brian's words:** "Avoid repeated warnings for legitimately empty optional columns."
- **Reason:** not recorded in the notes.
- **Status:** current (adds to D-678)
- **Applied:** not yet; recorded in: chat of 2026-12-24

### D-685 · 2026-12-24 16:08 · search

- **Decision:** An administrator's search that takes more than 30 seconds is an open production fault. After the second search batch the times before and after are measured and compared.
- **Brian's words:** "A search taking more than 30 seconds deserves a measured performance comparison after the second search batch."
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not yet; recorded in: chat of 2026-12-24

### D-686 · 2026-12-24 16:08 · places

- **Decision:** Myrmica assimilis comes off the curated lists of Brazil and South America provisionally: no specimen supports it, its source is AntWiki. The source is kept and the name stays visible under All specimen names or the historical view.
- **Brian's words:** "Exclude the unsupported Myrmica assimilis occurrence from the curated Brazil and South America lists provisionally, retaining its source and visibility in the appropriate historical view."
- **Reason:** not recorded in the notes.
- **Status:** current
- **Applied:** not yet; recorded in: chat of 2026-12-24

### D-687 · 2026-12-24 16:33 · names

- **Decision:** The 894 specimens of the updated dry run (68 names, 0 held) may move to their current names on production, after the staging test and a backup. This ends the wait of D-682.
- **Brian's words:** "yes for 1 and 2"
- **Reason:** not recorded in the notes.
- **Status:** current (completes D-682)
- **Applied:** not yet; recorded in: chat of 2026-12-24

### D-688 · 2026-12-24 16:33 · uploads

- **Decision:** The upload line of the 34,875 Field Museum specimens of the upload of 1 November 2018 is lowered by one, with a dated backup. No other field changes.
- **Brian's words:** "yes for 1 and 2"
- **Reason:** the stored line is one too high for every specimen of that file; the 37 other files checked are right.
- **Status:** current
- **Applied:** 2026-12-24 16:44, 34,875 specimens (backup table specimen_line_bak_20261224); recorded in: chat of 2026-12-24

### D-689 · 2026-12-24 18:48 · counts

- **Decision:** The step for old type labels is approved again, with its conditions: on staging the tests pass, one full daily update runs without a new error, and no existing specimen changes its type status or its group because of the step (the 468 TaxonWorks specimens with a verbatim type status and no type status stay as they are). If one fails: no merge, and Brian is told what failed. After it is live, one specimen is sent first; Brian checks it on AntWeb before the other 22 and one more, CASENT0908459, are sent. The merge may be tonight, 24 December, when all conditions are met, instead of 27 December (Brian, 18:52).
- **Brian's words:** "If any of these fails, do not merge; tell me what failed."
- **Reason:** not recorded in the notes.
- **Status:** current (adds to D-664 and D-665)
- **Applied:** 2026-12-24 21:12, pull request #535 (all conditions met; the full TaxonWorks export of 21 December gives the same result with the old and the new code); recorded in: chat of 2026-12-24

### D-690 · 2026-12-25 04:55 · uploads

- **Decision:** An upload report warns about dates of 1905 that a spreadsheet may have made from a year alone (23 January to 18 July 1905 = the years 1850 to 2026 read as day numbers). In Notes, for the start, end and determination dates, also for the TaxonWorks upload; the record is loaded unchanged.
- **Brian's words:** "I agree build it"
- **Reason:** 306 such dates were found wrong in the records on 25 December 2026, 152 of them of type specimens.
- **Status:** current
- **Applied:** pull request "Upload report: dates of 1905 made from a year"; class 2; recorded in: chat of 2026-12-25

### D-691 · 2026-12-25 06:22 · design

- **Decision:** Genus, subfamily and family pages show head, profile and dorsal side by side, whole, as species pages do since 21 December, and name the species and the specimen shown. The example is a specimen of a valid species; of a morphospecies only when no valid species has an image; of "(indet)" only when nothing else has (06:33; the last two steps are Claude's, so that no page loses its picture).
- **Brian's words:** "for the higher taxa, I think the examples should be a valid species not an indet"; "I really like that the species pages now show head profile dorsal: can you do that for the other taxon pages too: genus and subfamily?"
- **Reason:** "it is fantastic: it really improves the page"
- **Status:** current
- **Applied:** web/taxonPage-body.jsp, TaxonPages.shownSpecimenHtml; recorded in: chat of 2026-12-25

### D-692 · 2026-12-25 06:10 · releases

- **Decision:** Pull request 538 (the memory fix) was merged before its full test run had ended, because production kept stopping. One case, not a new rule: the merge rule stays.
- **Brian's words:** "I agree"
- **Reason:** The change was small, changed no data and could be undone with one revert.
- **Status:** current
- **Applied:** pull request #538; recorded in: chat of 2026-12-25

### D-693 · 2026-12-25 07:00 · uploads

- **Decision:** When an uploaded name stands for more than one species (a homonym) and the file gives no author and year, the upload report lets the uploader choose which one is meant. An author and year in the file decide by themselves.
- **Brian's words:** "we need a mechanisms in the specimen report for the uploader to choose which homonym it refers to if they author and date are not provided"; 2026-12-26 04:55, to "May I merge the homonym choice (the uploader picks which homonym a name refers to) once its tests on staging are clean?": "yes to both"
- **Reason:** AntWeb cannot know which species is meant from the name alone.
- **Status:** current
- **Applied:** `SharedNameChoices`, nameUpdates.do?choose= (`NameUpdatesAction.chooseHtml`), column NameAuthorYear and TaxonWorks' scientificNameAuthorship; `SharedNameChoicesTest`, `SpellingHistoryDbTest`; class 3; recorded in: chat of 2026-12-25

### D-694 · 2026-12-25 08:14 · uploads

- **Decision:** No new Field Museum records are taken from GBIF (8,769 codes there are not in AntWeb, 8,480 of them named only to family). The effort on museum data goes to the South African Museum (Iziko) first.
- **Brian's words:** "leave them out: don't take any new records from gbif"; "I think our efforts are better spent working with south africa"
- **Reason:** The core problems of the Field Museum data can only be corrected at the source.
- **Status:** current
- **Applied:** nothing loaded; the comparison was read-only; recorded in: chat of 2026-12-25

### D-695 · 2026-12-25 09:04 · uploads

- **Decision:** Go for production for exactly the list of the second dry run (24 December 16:20): 894 specimens, 68 names, none held. A backup table first, with how to restore it; stop if any count differs from the dry run; every uploaded identification, determiner and type status text is kept. The four Florida specimens of Camponotus abdominalis are recorded as "historical taxonomic concept, not reexamined, no new determination". Afterwards the live pages are checked, the types too, and the result goes on the coordination board.
- **Brian's words:** "Go for production, for exactly this list. Make a backup table first and tell me how to restore it. Stop if any count differs from the dry run."
- **Reason:** He has reviewed the updated dry run; this was the last condition of D-687.
- **Status:** current
- **Applied:** after the demonstration on staging (D-676, D-687); recorded in: chat of 2026-12-25
- **History:** 2026-12-25 11:35, staging: 890 moved, 4 waited (Leptothorax angustinodus, Proceratium eocenicum), because AntCat keeps each former combination as a record of its own (460540, 446647) and the rule took it for another ant with the same name. A name a person said yes to is no longer stopped by such a record; the list of 894 is unchanged.

### D-696 · 2026-12-25 09:26 · uploads

- **Decision:** The place of specimen MEM201285 is corrected on AntWeb at once: Michoacán, Mexico, instead of Michigan, United States ("Mich." on the label; the locality is Jiquilpan). The owner of the group gets a detailed list of corrections for all its records, because its next upload would bring the old place back.
- **Brian's words:** "I think we should correct this now but also produce a detailed correction list"
- **Reason:** with the corrected name alone AntWeb would list a tropical army ant for Michigan.
- **Status:** current
- **Applied:** production, 25 Dec 2026 09:31, one record, backup table specimen_bak_20261225_mem201285; the list was sent the same day; recorded in: chat of 2026-12-25

### D-697 · 2026-12-25 10:02 · uploads

- **Decision:** Go for production for the second list of names: 11 names, 43 specimens (dry run of 25 December 09:24), after the 894 of D-695 are confirmed, with its own backup and its own undo. Seven names are rules for future uploads; four are decisions for one specimen each. The names without a match (Simopone lumistiorum, Simopone bakongo, Paratrechina lujae, Trachymyrmex borgmeieri) are kept and reported.
- **Brian's words:** "yes: and if something can be done today do it today"
- **Reason:** the dry run was clean: 43 of 43 would move, nothing unresolved.
- **Status:** current
- **Applied:** after D-695; recorded in: chat of 2026-12-25

### D-698 · 2026-12-25 12:09 · uploads

- **Decision:** Quotation marks inside an uploaded text are stored as the curator wrote them: "Pygmy forest", not ""Pygmy forest"". A field in the quoting of a spreadsheet or TaxonWorks file is read as it was meant. In the CAS file of 21 December this changes 284 texts of 279 specimens (notes, locality and method texts only; no name, date, place field or type status); they are corrected at the next daily update, other groups' texts at their next upload.
- **Brian's words:** "yes" (to "May I merge the quotation mark correction once its tests are clean?", with the list of every text before and after)
- **Reason:** the doubled marks were shown on specimen pages, and in 19 texts a mark at the start or end was lost.
- **Status:** current
- **Applied:** `UploadUtil.csvUnquote`, `CsvUnquoteTest`; class 3; recorded in: chat of 2026-12-25

### D-699 · 2026-12-25 14:16 · search

- **Decision:** View images gets the Caste choice of Compare images: All (as it opens), Worker, Major / soldier, Queen, Male, only the castes that have images, with their numbers. The count line says which caste is shown ("5 species with images, one queen each"), and the caste chosen on a species' image page goes along. In the "Searched:" line of every result view the names and places searched exactly open their pages: subfamily, genus, species, country, first division, bioregion, region and subregion.
- **Brian's words:** "this is part of getting the search tools right: so do as you state: build it today so it is live tomorrow if you can't do it today"
- **Reason:** "don't we want a way to just view one caste?"; and from View images "it is hard to get back" to the species page.
- **Status:** current
- **Applied:** `CompareImages` (VIEW_CASTE), `AdvancedSearchAction.getSearchLineHtml`; `ViewImagesCasteTest`, `ImagedSpeciesAgreeDbTest`; class 3; recorded in: chat of 2026-12-25

### D-700 · 2026-12-26 06:12 · uploads

- **Decision:** A hybrid of two species ("Solenopsis invicta x richteri") keeps the name as the curator wrote it. The specimen counts as a specimen and for its genus and subfamily, never as a species, and a search for either parent lists it under its own name.
- **Brian's words:** "I agree with the plan for hybrids"; before it: "we need to see how TW handles hypbrids and also gbif"
- **Reason:** a specimen counts up to the finest rank it is identified to. TaxonWorks' hybrid names are for plants only; GBIF files such a specimen at the genus; the zoological Code gives no names to hybrids, so AntCat has none.
- **Status:** current
- **Applied:** `HybridName` (stored "invicta_x_richteri", status indetermined, shown with spaces), upload report section "Hybrids"; `HybridNameTest`; class 3; recorded in: chat of 2026-12-26

### D-701 · 2026-12-26 06:12 · uploads

- **Decision:** The new file of the Mississippi Entomological Museum (group 8) is loaded on the live site first; the email comes after, with the link to the upload report, and says what is to be corrected where. Codes another collection uploaded first are not a question to the curator: AntWeb keeps the first record.
- **Brian's words:** "I think it should be uploaded to production first so he can view it and we can send the report link too"; "antweb will not add them if another group has already added them - so what are you asking here?"
- **Reason:** the curator can look at his own records and knows exactly what to change.
- **Status:** current
- **Applied:** backup table first; recorded in: chat of 2026-12-26

### D-702 · 2026-12-26 06:33 · images

- **Decision:** The images pages remember the shot chosen last (Head, Profile, Dorsal or All), also between visits. A link that names a shot still shows that shot to everybody. The place and the caste stay as they are: from the page's address only.
- **Brian's words:** "usually the setting for all for example were saved between sessions but now they are not"
- **Reason:** since 21 December the pages read the shot from the address only, and people had to choose "All" on every page.
- **Status:** current
- **Applied:** `HttpUtil.shotView`, `PageScope.shot`; `PageScopeTest`, `tests/e2e/test_scope_from_address.py`; class 2; recorded in: chat of 2026-12-26

### D-703 · 2026-12-26 06:36 · uploads

- **Decision:** The Mississippi Entomological Museum has one upload group: number 8, renamed from "Curator Joe MacGown", with every login of the museum in it. The empty second group, number 84, is deleted.
- **Brian's words:** "yes do this: I suggest one MEM group"
- **Reason:** with two groups of one museum, a file could be loaded into the wrong one.
- **Status:** current
- **Applied:** on the Upload groups page of the live site; recorded in: chat of 2026-12-26

### D-704 · 2026-12-26 10:25 · counts

- **Decision:** A third category stands beside recognized type status and "requires review": historical type label, not type material. It holds specimens with a type label that are confirmed not to be type material. They are not counted as types, not listed under "requires review", and have a search of their own. Only the exact forms agreed with the AntCat types chat go into it; every other historical or uncertain designation stays under "requires review".
- **Brian's words:** "Historical type label — not type material" (the name of the category; decided in the chat AntCat: Bradley and types and passed on by the coordination board)
- **Reason:** a confirmed "no" is an answer, not an open question.
- **Status:** current (amends D-664: that wording leaves group C)
- **Applied:** `TypeStatus.LABEL_FORM`, `REVIEW_FORM`, group D; `TypeStatusTest`, `TypeStatusDbTest`, `TaxonWorksTransformer`; class 3, his yes in the chat AntWeb: Operations, 26 December 12:15: "yes: May I merge the historical type label change into the live site once its staging update and full test run are clean?"; recorded in: chat of 2026-12-26

### D-705 · 2026-12-26 10:34 · design

- **Decision:** A historical type label is shown in two rows, both read from the one stored value: "Type status: Not type material" or "Type status: Requires review", with the AntCat link beside it, and "Historical type label:" with the label's own words in curly quotation marks, a dash and the name.
- **Brian's words:** passed on by the coordination board from the chat AntCat: Bradley and types, 26 December, 10:34
- **Reason:** the status and the label's own words are two facts; one line mixed them.
- **Status:** current
- **Applied:** `SpecimenShow.typeBadgeFor`, `typeStatusCell`; `SpecimenShowTest`; recorded in: chat of 2026-12-26

### D-706 · 2026-12-26 13:25 · search

- **Decision:** An advanced search for an old name that finds nothing says what the name is ("Ochetellus itoi abbotti is a synonym of Ochetellus glaber"), with a link to the same search for the current valid name and a link to the old name in AntCat, whether the name was typed in the Taxon name box or in the boxes Genus, Species and Subspecies.
- **Brian's words:** "so do it now: It should also say that the name is now Ochetellus glaber, with links to that search and to AntCat."
- **Reason:** a user asked for it; the search box did it since 21 December (D-508), the advanced search only in part.
- **Status:** current
- **Applied:** `search/OldNameNote.java`; `ResultViewsTest`, `tests/e2e/test_search_old_name.py`; class 2; recorded in: chat of 2026-12-26

### D-707 · 2026-12-26 13:37 · search

- **Decision:** The type search ("Type of") takes a later combination of a name too: "Ochetellus itoi" also finds the syntype of Iridomyrmex itoi, the name as first described, and the page says which name that is. When AntWeb has no type specimen of the name, the page says so and leads to AntCat, which says where the types are.
- **Brian's words:** "so if he wanted to find the type images of Ochetellus itoi abbotti: isn't that what he wanted to find; doesn't our new box allow him to see if we have images of Ochetellus itoi abbotti"
- **Reason:** a type status names the taxon as first described; a user knows the later combination, and the search found nothing.
- **Status:** current (completes D-499)
- **Applied:** `TypeOf.describedAs`, `OldNameNote.typesHtml`; `TypeOfSearchTest`, `tests/e2e/test_search_old_name.py`; class 2; recorded in: chat of 2026-12-26

### D-708 · 2026-12-26 13:41 · search

- **Decision:** A search that finds nothing has one link "Edit search", in the Searched line; the second one beside "No specimens match this search." is gone.
- **Brian's words:** "I see two edit search links here maybe three should be just one"
- **Reason:** both led to the same page.
- **Status:** current
- **Applied:** `web/search/searchNoResults.jsp`; `tests/e2e/test_browser.py`, `test_lucas_feedback.py`, `test_search_faults_b.py`; class 1; recorded in: chat of 2026-12-26

### D-709 · 2026-12-26 14:58 · search

- **Decision:** The search page's examples include the type specimen of a name that is a junior synonym today: Iridomyrmex itoi, now Ochetellus glaber.
- **Brian's words:** "I think we should add a example of search for a type specimen of a name that is currently a junior synonym so that it is clear that antweb has this new function that did not really exist before"
- **Reason:** finding a type under the name it was described with is new, and an example shows it at once.
- **Status:** current
- **Applied:** `web/search/filters-body.jsp`; `tests/unit/test_filters_page.py`, `tests/e2e/test_browser.py`; class 1; recorded in: chat of 2026-12-26

### D-710 · 2026-12-26 16:10 · search

- **Decision:** A type search that finds nothing says why, and gives the most useful next step on a line of its own. Types that the filters leave out: "No type specimens match your current filters. Show all 3 type specimens" (one: "Show the type specimen"). Only red-flagged ones: "No unflagged type specimens are recorded for this name. Show 2 red-flagged type records". None: "AntWeb has no type specimens recorded for this name. Originally described as Iridomyrmex itoi abbotti. View type material and depository information in AntCat" (the original combination only when it differs). A name AntWeb does not have: "AntWeb does not recognize this name. Check the spelling or edit your search." Records that require review are offered under those words, never as type specimens. The Searched line sets names in italics.
- **Brian's words:** 16:10 "I prefer the second version for AntWeb. It is shorter, easier to scan and gives the researcher a clear next step."; 16:18 "Approved with the following refinements"; "No further wording approval needed."; "make this the standard approach to all empty search results: explain why the search returned nothing and provide the most useful next action"
- **Reason:** the researcher sees at once whether to change the search or to look elsewhere; the standard type count stays what it is.
- **Status:** current; completes D-707. The words "edit your search" are a second link beside Edit search (D-708) on the page of an unknown name only.
- **Later:** a spelling suggestion ("Did you mean Mystrium rogeri?"); links to historical type labels; the same approach for every empty search result.
- **Applied:** `TypesNote`, `web/search/searchNoResults.jsp`; `TypeOfSearchTest`, `RedFlagDefaultDbTest`, `tests/e2e/test_search_old_name.py`; class 1; recorded in: chat of 2026-12-26

### D-711 · 2026-12-26 18:33 · releases

- **Decision:** When a correction after a full test run changes only test files, only the failed and the corrected tests are run again.
- **Brian's words:** "yes add the rule please: May I add this rule: when a correction changes only test files, only the failed and corrected tests are run again?"
- **Reason:** three full runs of 26 Dec were repeated for faults in the tests, not in the site.
- **Status:** current; adds to D-544.
- **Applied:** `tools/release/correction.py`, `gate.py`; `tests/unit/test_release_correction.py`; recorded in: chat of 2026-12-26

### D-712 · 2026-12-26 19:29 · images

- **Decision:** "Image Search" is removed: the administrators' button on a genus Images page. It listed every specimen of the genus, with and without images.
- **Brian's words:** 19:25 "that is my point: no one checked if it is working: it gets all specimens with and without images"; 19:29 "yes remove it"
- **Reason:** its link used a setting the search does not know; View images and "With images only" do the job.
- **Status:** current
- **Applied:** `web/common/pageToolLinks.jsp`; `tests/unit/test_links_to_the_search.py` (every link to the search uses settings it knows); class 1; recorded in: chat of 2026-12-26

### D-713 · 2026-12-26 19:34 · releases

- **Decision:** 23 slow tests of uploads, recounts and outlier answers are left out of a pull request's full run unless the change touches uploads, counts or outliers. Every night all tests run.
- **Brian's words:** 19:34 "yes: May I leave those 11 tests out of daytime runs when the change doesn't touch uploads, counts or outliers?"; 19:37 "yes: May I leave those 12 tests out of daytime runs too, on the same condition?"
- **Reason:** "I hope you can get that organized so we are spending our day working and not waiting"; the 23 take about 41 of the 68 minutes.
- **Status:** current; adds to D-544.
- **Applied:** `tests/e2e/areas.toml` [night], `gate.py` (works the choice out again); the daily full run moves from 13:17 to 22:17 Pacific; `tests/unit/test_night_tests.py`; recorded in: chat of 2026-12-26

### D-714 · 2026-12-26 19:21 · images

- **Decision:** The Images page of a genus, species or subfamily has the choice of the fourth image that place pages have (D-524): Label, Map of specimen, and Map of species (genus page) or Map of genus (subfamily page). From these pages every option leads back to the page it started from.
- **Brian's words:** "For any Image page like species genus and subfamily, I thought we had a plan to show an option to switch out the label image for a map of the specimen ... or map of species (for genus page)"; "make sure you click on each option and see if you can get back to the staring page"; "unified look: we have the option to switch out labels only partly applied"
- **Reason:** one look on every images page; View images and Compare images had no link back to the Images page.
- **Status:** current; widens D-524.
- **Applied:** `web/common/fourthImageSwitch.jsp`, `ImageRowMaps`, `SearchLinks.imagesPage` ("Back to the Images page"); `tests/e2e/test_compare_images.py`; class 2; recorded in: chat of 2026-12-26

### D-715 · 2026-12-27 04:28 · images

- **Decision:** View images and Compare images have the switch Names of the lists, with the number of species with images on each button: "Valid 1 | Curated 17 | All specimen names 32". They open with the choice of the page they were opened from; a search of its own opens with All specimen names. The same switch, in the same place, is to come on the other views of a search (Species list, Map, Field guide).
- **Brian's words:** 04:17 "we need to think of an elegant solution that allows us a more universal approach: I think what you offered works, if someone will read all the details: we can start with that to see if we can find a simpler approach"; 04:28 "yes; great solution"
- **Reason:** the Images page of Eburopone said 17 species imaged, the two tools opened from it 32: the page's choice was dropped without a word. A switch needs no sentence to be read.
- **Status:** current; completed by D-748, which replaces the sentence "They open with the choice of the page they were opened from" by an explicit inventory restriction
- **Applied:** `web/search/namesSwitch.jsp`, `CompareImages.namesCounts`, `AdvancedSearch.curatedNames` (the rule of the view Curated, D-LST-1); `ImagedSpeciesAgreeDbTest`, `tests/e2e/test_names_switch.py`; class 2; recorded in: chat of 2026-12-27

### D-716 · 2026-12-27 04:47 · images

- **Decision:** The chooser of Compare images says what to do once: the button is "View all images (55 specimens)", without "in rows", and the line under it on rows and columns is gone.
- **Brian's words:** "I was looking at one page and have a question if we need \"in rows\" here"
- **Reason:** the page said the same three times; the words on rows and columns explained nothing a visitor needs before the click.
- **Status:** current
- **Applied:** `ResultCounts.viewAll`, `web/search/compareImages-body.jsp`; `ResultCountsTest`; class 1; recorded in: chat of 2026-12-27

### D-717 · 2026-12-27 05:29 · counts

- **Decision:** AntWeb reads the VerbatimTypeStatus of TaxonWorks in three more ways; no new field. One: a text that says the type status requires review stands before the structured type status, in the display and in the counts (not counted as a type). Two: "type status requires review: <name>", for specimens whose labels have no type word, is read as such. Three: "original type series (role unresolved): <name>", for specimens of the original series of a name whose lectotype cannot be recognized among them, is shown as "Original type series. Individual status as lectotype or paralectotype unresolved."; it counts as type material, not as a name-bearing type.
- **Brian's words:** "yes I approve" (to: "Do you approve AntWeb reading the TaxonWorks text in these three ways?")
- **Reason:** TaxonWorks has no kind of type for "requires review" or for "original series, role unknown"; doubt about the role is not doubt about membership.
- **Before:** D-616 ("one of type series" is group C, not counted) stays: it is a text without proof that the specimen belongs to the original series. D-664 stays: "not type material" beside a structured type status is not read.
- **Status:** current
- **Applied:** `TypeStatus.REVIEW_TEXT`, `SERIES_FORM`, `overridesTypeStatus`; `TaxonWorksTransformer.typeStatus`; `TypeStatusTest`, `TypeStatusDbTest`, `TaxonWorksTransformFixtureTest`, `test_taxonworks_type_label`; class 3; recorded in: chat of 2026-12-27

### D-718 · 2026-12-27 06:28 · search

- **Decision:** Every map marks red-flagged specimens (a black dot with a white cross) and possible distribution outliers (a yellow dot with a dark ring), with a popup that says why and a line in the legend. One map for everyone: visitors see what curators see. A red-flagged specimen on the map is still counted nowhere. A possible outlier that a curator answers as right is an ordinary dot again; answered as wrong it is red-flagged. The public map says "possible outlier" and nothing of answers, names or notes.
- **Brian's words:** 06:24 "if you click map: you also get to see redlisted: which is not bad but we should find a way to color redlisted dots: that would be very useful"; "we could also color dots that are flagged in the outlier report"; 06:28 "I don't like changing the maps for visitors and curators: so my vote is that the proposed curator map is what the public gets"
- **Reason:** a wrong place is seen best on a map, and one map for all needs no explanation.
- **Before:** replaces D-571 for maps only (lists, counts, suggestions and downloads still leave red-flagged specimens out); builds D-466.
- **Status:** current
- **Applied:** `MapMarks`, `Map.addMarks`, `web/maps/sdk/drawMap.js` (`antwebMapMarks`); `MapMarksDbTest`, `tests/unit/test_map_marks.py`, `tests/e2e/test_map_marks.py`; class 2; recorded in: chat of 2026-12-27

### D-719 · 2026-12-27 12:19 · counts

- **Decision:** Every large map of AntWeb says the same numbers, counted by one rule: "1,404 specimens · 302 unique map points · 17 specimens without coordinates" and under it "333 recorded localities". The specimens without coordinates are a link to them. Links under the numbers: View localities, View collections, View specimens, How are these counted? The dots and the legend count map points, and say so. No number of collections on the maps.
- **Brian's words:** 11:50 "we need to think about a solution for the following that is well justified and transparent"; 12:12 "Use unique map points consistently on all maps."; "Make the number without coordinates clickable. Also calculate the number of specimens without coordinates so we can decide which is more useful to display."; 12:19 "for now I think we settled the locality issue for mapping correct?"
- **Reason:** the map of the genus Eburopone said 306 localities and the map of its search 333 for the same 1,404 specimens: one counted pairs of coordinates, the other locality codes, and both called them localities.
- **Before:** replaces D-522 for pairs of coordinates (they were called localities). D-530 stays: the line of a search still starts with its number of species or names. D-655 stays (split dots).
- **Status:** current
- **Applied:** `MapCounts`, `MapLinks`, `PlaceRows`, `ResultCounts.map`, `web/maps/sdk/drawMap.js`, `web/documentation/mapCounts-body.jsp`; definitions D-NUM-11, D-NUM-12, D-LST-5; `MapCountsTest`, `tests/unit/test_map_counts.py`, `tests/e2e/test_map_counts.py`; class 2; recorded in: chat of 2026-12-27

### D-720 · 2026-12-27 12:19 · counts

- **Decision:** AntWeb counts recorded localities, not physical places: one for each locality code; a specimen without a code counts by its locality name within its country and adm1. Localities are never merged, also with the same name or coordinates. A page explains the rule, with codes that are missing, shared between institutions or tied to several coordinates. No locality or collection data is changed for this.
- **Brian's words:** 12:12 "Explain exactly how AntWeb groups them, including what happens when locality codes are missing, duplicated across institutions or associated with different coordinates."; "Do not merge or alter existing locality or collection data as part of this change."
- **Reason:** AntWeb can count records reliably; it cannot always tell whether two records mean the same place.
- **Status:** current
- **Applied:** `MapCounts.localityKey`, `mapCounts.do`; definition D-NUM-12; `MapCountsTest`; class 2; recorded in: chat of 2026-12-27

### D-721 · 2026-12-27 13:03 · search

- **Decision:** The legend of a large map is closed at first: one line, "Legend (10 names)". A click opens it, another closes it. The two lines that say what the marks of possible outliers and red-flagged specimens mean stay in view.
- **Brian's words:** "for the big map with a big legend, can there be a way to toggle on and off the legend, I think it should be toggled off and if someone wants to see it they toggle it on"
- **Reason:** an open legend covers part of the map.
- **Before:** on a phone it was closed at first since 23 December 2026.
- **Status:** current
- **Applied:** `web/maps/sdk/drawMap.js` (`addLegend`, `placeLegend`); `tests/unit/test_map_split_dots.py`, `tests/e2e/test_browser.py`; class 1; recorded in: chat of 2026-12-27

### D-722 · 2026-12-27 13:50 · design

- **Decision:** The home page fills the window at every width: the photo, the dark layer and the band under it run from edge to edge, the text keeps its column of 1,000 px. The photos are twelve favorites of the curators, chosen by Brian, one a day in turn; each is 2,200 px wide or more, a file of the site made from the TIFF of the specimen. On a phone the photo is a strip at the top.
- **Brian's words:** 13:03 "the home page looks different, te white space on both sides but the banner on top and bottom fill"; 13:50 "I like both new versions since it scales to the screen size"; 14:07 "we could scan the favorites to find great images that are also large enough"; 14:27 his list of twelve specimens
- **Reason:** the menu and the footer filled the window and the page between them did not.
- **Before:** 1,000 px wide between white margins; seven photos, one for each day of the week, of 740 to 1,115 px.
- **Status:** current
- **Applied:** `web/common/antweb.css`, `web/common/responsive.css`, `web/common/antweb.jquery.js`, `web/image/home/`; `tests/e2e/test_wide_home_and_images_head.py`; class 1; recorded in: chat of 2026-12-27

### D-723 · 2026-12-27 13:50 · design

- **Decision:** The header of every Images page (subfamily, genus, species, places) reads from top to bottom: the tools, the count line, what the counts are of, then the controls in one row: Names, Caste, Shot, Fourth image. The row breaks between controls, never inside one. The words of the controls stay as they are.
- **Brian's words:** 13:03 "genus page (might be the same for species too) the header text layout looks like it could be improved"; 13:50 "the genus page looks better organized"
- **Reason:** counts, five controls and tools stood in three uneven columns.
- **Status:** current
- **Applied:** `web/taxonChildImages.jsp`, `web/taxonomicPageImages-body.jsp`, `web/common/antweb.css` (`.images_head`); `tests/e2e/test_wide_home_and_images_head.py`; class 1; recorded in: chat of 2026-12-27

### D-724 · 2026-12-27 15:20 · releases

- **Decision:** When one line added to the list of expected pages (the actions of `tests/e2e/expectations.json`) is the only correction after a full test run, a short rerun is enough: the failed tests and the test that opens every page. Changing or removing a line, or adding a second one, still needs the full run.
- **Brian's words:** "yes: One question to save this hour next time. When I add a new page to the site, its name must also be added to that list. If that one added line is the only correction after a full run, a short rerun would be just as safe. Changing or removing an existing line would still need the full run. May I add this exception to the rule?"
- **Reason:** #552 lost its first full run (2,294 passed, 1 failed) to one missing line.
- **Status:** current; adds to D-711.
- **Applied:** `tools/release/correction.py` (`added_page`, `settle`), `gate.py`; `tests/unit/test_release_correction.py`; class 1 (release tools only); recorded in: chat of 2026-12-27

### D-725 · 2026-12-27 15:35 · counts

- **Decision:** On a museum's page Genera and Species count everything the museum holds, and its lists open with All specimen names, with Valid and Curated one click away. A line (name: D-727) opens the list of the genera without a species-level identification. Valid species stays as it is. The Statistics page keeps living and fossil genera apart. Countries, bioregions and projects keep D-590.
- **Brian's words:** "for museums: it is an uncurated view to what they have: so if you remove the 5 from the list: how can we know they actually have these exciting records that need to be studied" (15:31); "yes to your suggested changes" (15:35).
- **Reason:** A museum's list says what is in its collection. The Curated list hid five genera of CASC (Alloformica, Daceton, Orectognathus, Paratopula, Vombisidris) known there only from specimens identified to genus.
- **Status:** current; replaces D-590 in part (museums)
- **Applied:** `StatusSet.defaultChoice`, `PlaceNameGroups.heldTally`, `PlaceViewTotalDb.countAndStoreHeld`, `web/overview-body.jsp`; class 2; definitions D-NUM-5, D-LST-1, D-LST-14; recorded in: chat of 2026-12-27

### D-726 · 2026-12-27 15:35 · design

- **Decision:** The words "(the number opens it)" and the names of the views leave the texts of the place pages. One line above the table says that a number opens its list (words: D-727). The numbers do not change.
- **Brian's words:** "do you use "(the number opens it)" eleswhere? to me that phrase does not make sense" (15:35); "I approve; thank you" to the new words (15:37).
- **Reason:** The phrase did not say that a click on the number shows the list.
- **Status:** current
- **Applied:** `web/overview-body.jsp`; class 1; recorded in: chat of 2026-12-27

### D-727 · 2026-12-27 16:00 · design

- **Decision:** The words of a museum page describe the collection. Above the table: "These counts reflect the museum's specimens recorded in AntWeb. Select a number to view the corresponding list." Rows "Genera" ("8 extant and 1 fossil"), "Genera without species-level identifications" and "Species, subspecies and morphospecies". Genus list header "308 genera · 5 without species-level identifications", with a separate link "Specimens identified only to subfamily or family". A morphospecies is a species-level identification. The page says that the last row counts names. The same terms on geographic and project pages where the rule is the same.
- **Brian's words:** "A museum page should describe the collection and help visitors discover material of interest."; "Names are not identified to subfamily or family. Specimens are."; "I believe it should" (a morphospecies counts as a species-level identification); "Please use the same terminology consistently across museum, geographic and project pages wherever the underlying counting rules are the same."
- **Reason:** The words of 15:37 explained the database. Many museums have collections that are not digitized yet.
- **Status:** current; replaces the words of D-726 and, in the text of Valid species, "living (non-fossil)" of D-051 by "extant"
- **Applied:** `web/overview-body.jsp`, `web/taxonomicPage-body.jsp`, `PlaceNameGroups.HeldTally`; class 2 with D-725; recorded in: chat of 2026-12-27

### D-728 · 2026-12-27 16:14 · counts

- **Decision:** (1) Species lists of all geographic, museum and project pages: header "120 species · 2 unidentifiable or unrecognized names"; the specimens identified only to genus have a separate link with the number of specimen records. (2) Every morphospecies is a species-level identification, on a curated list or not. (3) The museum page says "4,247 valid extant names, 4,633 morphospecies and 1 valid fossil name"; curated or not is shown in the detailed lists. (4) Under the table: "Counts represent names recorded in AntWeb. Different morphospecies names may refer to the same biological species." (5) Everywhere in AntWeb a count of names is kept apart from a count of distinct species. (6) Roadmap: tell apart morphospecies, tentative identifications (cf.), indications of affinity (near) and specimens identified only to genus.
- **Brian's words:** "Yes, change the species list header on all geographic, museum and project pages."; "A morphospecies can be well characterized by a taxonomist without having been added to a curated list."; "We should never inadvertently present a count of names as a measure of species richness."
- **Reason:** "Valid or curated" joined two different things and made the other morphospecies look less legitimate. No counting rule changes. Not changed: country, bioregion and project pages count curated morphospecies only (D-SP-3), and the planned richness answer keeps uncurated morphospecies apart (D-600); both told to him the same day.
- **Status:** current (its rules; its words are those of D-732 since 28 December: "taxa", and another sentence beside the counts); replaces the header words of 2026-12-23 (D-LST-13) and extends D-596 from the API to the whole site
- **Applied:** points 1 to 4 with D-725; point 5: place pages now, a review of the other pages follows; recorded in: chat of 2026-12-27

### D-729 · 2026-12-27 16:19 · counts

- **Decision:** Both counting rules stay. A museum page documents the holdings: every morphospecies counts, curated or not. A geographic page documents the known fauna: valid names and curated morphospecies count, the other morphospecies are available separately, because independently assigned codes may duplicate one another. The text beside the counts says so. The rule of project pages stays for now. A species list header that counts species, subspecies and morphospecies one by one says "120 species, subspecies and morphospecies", never "120 species". Species richness keeps curated morphospecies and reports the uncurated ones apart; before it is built, "curated morphospecies" is defined for that purpose (see the list in docs/ROADMAP.md). No other counting change in this release.
- **Brian's words:** "A museum page documents what is represented in a collection. A country page documents what is known to occur in a country."; "A curator adding a morphospecies to a list does not necessarily establish that it is distinct from every other morphospecies on that list."; "No other counting changes for this release."
- **Reason:** Three researchers may each give another code to the same undescribed species: all three belong in the museum inventories, but would inflate the fauna of Madagascar.
- **Status:** current (the header now says "120 taxa" with the three kinds: D-732); adds to D-725 and D-728, keeps D-600 with open questions
- **Applied:** `StatusSet.speciesNames`, `web/overview-body.jsp`; with D-725; recorded in: chat of 2026-12-27

### D-730 · 2026-12-27 16:32 · names

- **Decision:** AntWeb has a museum entry for Dresden: code SMTD, name "SMTD, Dresden", title "Senckenberg Museum für Tierkunde, Dresden".
- **Brian's words:** "yes" (to "May I add the Dresden museum (SMTD) to AntWeb?")
- **Reason:** 116 type pins of Dresden stood under Görlitz (SMNG) in TaxonWorks; without the entry they would have no owner on AntWeb once corrected there.
- **Status:** current
- **Applied:** 2026-12-27 16:33 in the Museum Manager of www.antweb.org; recorded in: chat of 2026-12-27


### D-731 · 2026-12-27 17:50 · names

- **Decision:** A museum's page and its Valid list say "Valid extant species and subspecies", and the page breaks its species down as "4,247 valid extant species and subspecies, 4,633 morphospecies and 1 valid fossil species". The daily update stores four more counts for each museum (fossil genera, genera without species-level identifications, valid extant names, valid fossil names). Until a museum is counted by the new rule, its page says that its counts are being counted again.
- **Brian's words:** "The 4,247 should be explicitly described as valid extant species and subspecies, since the fossil species is counted separately."; "Yes, approve the four additional stored counts for all 34 museums and the revised daily counting rules."; "Confirm that the new wording does not appear alongside incompatible old counts before the update."
- **Reason:** The page counts the fossil species on its own, so the reader must see that the first number leaves it out.
- **Status:** current
- **Applied:** `web/overview-body.jsp`, `StatusSet.validHeadingOfMuseum`; definition D-SP-2; recorded in: chat of 2026-12-27

### D-732 · 2026-12-28 05:09 · counts

- **Decision:** The standing terminology policy of AntWeb, version 1.0. (1) "Taxa" is the word for the units of an inventory: valid species, valid subspecies and eligible morphospecies, each counted once. The ICZN glossary's definition ("a taxonomic unit, whether named or not") is cited, and kept apart from the working rule of counting. (2) Species, subspecies and morphospecies are said separately in inventory summaries; a compact display gives them or links to them. (3) "Species" only for counts at species rank (it stays as the name of lists and buttons); "valid species and subspecies" where both are counted. "Names" only for names: synonyms, combinations, unrecognized names. (4) An inventory count is never presented as species richness. A species and its subspecies can both be in it; the share of subspecies is not the size of that overlap, because some species are represented only by subspecies. (5) Morphospecies are provisional taxonomic hypotheses: several may be one species, one may hold several. Krell (2004) is cited for the limits of sorting, not as an error rate of AntWeb. Leaving morphospecies out can underestimate poorly studied faunas; researchers choose and report their rule. (6) Names with `_nr` and `_cf` stay as they are until the discussion of January 2027; no meaning is read from the text of a code. (7) Image coverage has two measures, by the calculations there are: worldwide, and images of specimens from the place or the collection. (8) Beside the counts: "Taxon counts include species, subspecies and eligible morphospecies. These counts describe the inventory and may differ from species richness." with a link to "How AntWeb counts", adjusted where an inventory leaves morphospecies out. (9) The page of the map counts becomes "How AntWeb counts", with a version and a date; its old address stays. (10) The citation names the inventory and view and the day of the AntCat import. The nine wordings: search "26 taxa (9 species, 1 subspecies, 16 morphospecies)"; map "26 taxa · 4,565 specimens · 362 unique map points"; View and Compare images "13 taxa with images · One specimen per taxon"; field guide "26 taxa" with the kinds; Images page "17 of 28 taxa have images (61%)"; bar "Image coverage — worldwide: 1,219 of 1,354 taxa (90%)"; "Taxa and specimens by subfamily"; "Valid species and subspecies by country"; "Diana, Madagascar".
- **Brian's words:** "Yes, adopt the policy with your five corrections and the following refinements."; "No calculation changes are authorized as part of this wording release."; "This is now our standing terminology policy. Future changes should address demonstrated scientific or implementation problems and be documented as revisions to the policy."
- **Reason:** A reader must be able to understand and reproduce a count. "Names" (D-728) was wrong for units that are counted as taxa: synonyms and unrecognized names are not among them.
- **Also:** the genus lists of a place head the columns "Taxa" and "Taxa imaged" (they said "Species" and "Sp. imaged" over the same counts), by point 3.
- **Not taken over:** a count of the most specific taxa only (his draft gave it as iNaturalist's method; iNaturalist rolls subspecies up to species); a common definition for cf., aff. and near.
- **Status:** current; replaces the words of D-728 and D-729, and "State/Province" on adm1 pages
- **Applied:** `TaxonWords`, `ResultCounts`, `StatusSet`, `PlaceNameGroups`, `PlaceCharts`, `CitationView`, `web/documentation/howAntWebCounts-body.jsp`; definition D-TAX-1; class 2, because pages show numbers they did not show before (the three kinds, the second image coverage), no existing number changes; roadmap: reproducible inventory exports, species richness; recorded in: chat of 2026-12-28

### D-733 · 2026-12-28 07:08 · places

- **Decision:** Places and map points that a georeferencing program gave our own specimens are corrected only where they are shown to be wrong. Detail that a person added to refine a poor label, or that comes from the original description, stays. Of the corrections made in TaxonWorks on 28 December, 86 specimens get back the province that AntCat's type locality or their own label supports; the other corrections stay. Then the exact type localities of AntCat are added, from a list Brian sees first.
- **Brian's words:** "I wanted you to correct known mistakes that you could see was a mistake not remove detailed information that was added to refine a bad label or from the original description" (06:54); "do A: ... restore the 86 today and keep the rest. Then add the exact type localities from AntCat, from a list you see first." (07:08)
- **Reason:** A correction meant for about a hundred specimens had changed about 3,000. A place that is not on the label is not by itself an error.
- **Status:** current
- **Applied:** data in TaxonWorks, no code; the work is done in the chats for type specimens and for georeferencing; recorded in: chat of 2026-12-28

### D-734 · 2026-12-28 11:36 · places

- **Decision:** The text (Contents) of Madagascar's page gives today's numbers: 869 valid species and subspecies, 829 of them native, 731 of these (88%) endemic, 40 introduced. The number of morphospecies is not given as an estimate of undescribed species: "AntWeb also lists 485 curated morphospecies from Madagascar, many of which may be undescribed species."
- **Brian's words:** "yes update like this: As of December 2026, 869 valid species …" (06:36); "perfect: "AntWeb also lists 485 curated morphospecies from Madagascar, many of which may be undescribed species."" (11:36); "just replace: a recent with the" (11:44)
- **Reason:** The older text said 96% endemic. Its morning version, "estimated to be more than 485 undescribed species", disagreed with How AntWeb counts (D-732): a count of morphospecies is no estimate of species.
- **Status:** current
- **Applied:** page text on production, 28 December 06:39, 11:36 and 11:45, older texts in the page's history; recorded in: chat of 2026-12-28

### D-735 · 2026-12-28 14:57 · uploads

- **Decision:** The check of the public upload reports asked for in D-635 is done: 16 reports of 16 groups and 28 of their detail pages were read on production, and none shows unpublished type designations, loans, DNA or working notes. The reports stay public and as they are. One change: the section "Garbled characters" printed each damaged value whole (40 notes of one group, one of them a letter) under the file's own column name CollXYAccuracy, which reads as a coordinate column. It now shows the damaged place with about 90 characters around it, and names the column "CollXYAccuracy (read as Collection notes)". Reports already written do not change.
- **Brian's words:** "regarding reports this is the only issue that should be addressed"
- **Reason:** The values are collection notes, which the public specimen page prints, so nothing was exposed that the specimen page does not show; but a report needs only enough of a value to find it in the source file.
- **Status:** current (closes the check of D-635)
- **Applied:** `GarbledText.excerpt`, `GarbledText.columnLabel`, `SpecimenUploadParse`; `GarbledTextTest`, `IslandParseLineTest`; class 1; recorded in: chat of 2026-12-28

### D-736 · 2026-12-28 17:46 · images

- **Decision:** Imaging progress keeps counting red-flagged specimens in "Unimaged but with specimens" and "At CASC" of every row, and in its download. This is an exception to D-NUM-6 ("A red-flagged specimen never counts, in any view, on any list"), found in the code on 28 December 2026 by the code review of pull request #556 and until then recorded nowhere. Everything else on the page follows D-NUM-6: photos of red-flagged specimens do not make a name imaged, and a museum's "Valid living species and subspecies" leaves out names whose only specimens there are red-flagged.
- **Brian's words:** "I think it is fine to keep counting them as imaged specimens" (answering: "Should Imaging progress keep counting red-flagged specimens in "Unimaged but with specimens" and "At CASC" (a red-flagged specimen can still be photographed), or should they be left out there too, as everywhere else?")
- **Reason:** These two numbers say what can be photographed now; a red-flagged specimen is still a specimen in a drawer.
- **Status:** current
- **Applied:** no code change (`ImagingProgressDb.SPECIMENS`, `UNIMAGED_SQL`); definition D-NUM-6 names the exception; docs/definitions.md "Not settled by the notes" point 3 marked settled; How AntWeb counts says it; recorded in: chat of 2026-12-28


### D-737 · 2026-12-28 19:33 · places

- **Decision:** The countries page (countries.do) lists valid countries only. The daily update sets the specimen, image file and imaged specimen counts of country rows that are not valid to 0. Nothing is deleted: the rows of old names and other spellings stay, so an old name keeps leading to the right country.
- **Brian's words:** "yes" (to: "Shall I change the countries page to list only valid countries and zero the old counts on the alias rows?")
- **Reason:** Found by the site review of 28 December 2026 and checked in the database: 8 country rows that are not valid carried 115,733 specimens ("Republic of Moldova 25,944", "New Guinea 34,298", "Wallis and Futuna Islands 13,624", "Cape Verde 4,339"), while no specimen is stored under any of these names. The page listed them beside the valid countries and its pie charts counted them; no count job visits such a row, so a number it once got stayed.
- **Status:** current
- **Applied:** `OverviewAction` (countries.do), `GeolocaleDb.clearCountsOfNotValidCountries` in nightly set 2; `RegionCountDbTest`; class 3 (it writes counts of place rows), his yes above; daily-update code, so one staging daily update before the merge; recorded in: chat of 2026-12-28


### D-738 · 2026-12-29 05:03 · search

- **Decision:** On View images and Compare images the switch Names says what its numbers count: "Names (taxa with images):" (it was "Names:"). The numbers count only the taxa that have an image, so they are lower than the taxa of the same search on the map. No number changes. A field guide keeps "Names".
- **Brian's words:** "yes make the change: LIKE THIS: Names with images: Valid 415 · Curated 589 · All specimen names 689" (05:03); "yes: Shall I use "Names (taxa with images):" instead of "Names with images:"?" (07:49)
- **Reason:** for Diana, Madagascar, the switch read 689 and the map of the same search 966 taxa; the label did not say that it counts images. The words shown are "taxa with images", not his "Names with images": the terminology policy D-732 keeps "names" for names and calls the counted units taxa (D-TAX-1 has "Only taxa with images"), and the code review held the first wording for that. Asked on 29 Dec 06:55 ("Shall I use "Names (taxa with images):" instead of "Names with images:"?") he answered at 07:49: "yes".
- **Status:** current; adds to D-715, follows D-732.
- **Applied:** `web/search/namesSwitch.jsp`, `web/search/fieldGuide-body.jsp`; definition D-LST-4; `tests/unit/test_names_switch.py`; class 2; recorded in: chat of 2026-12-29


### D-739 · 2026-12-29 04:55 · search

- **Decision:** The button "Overview of all species" (genera on a subfamily, specimens on a species) stays and opens the Images tab of the taxon. The old address (getComparison.do, the old Compare Images) is redirected to the Images tab; the Tools page links to the Images tab too. The old page showed the same four pictures without the choices Names, Caste, Shot and Fourth image (D-714). From now on a change to a shared tool names every page that shows the same thing, and the release pictures include a genus Images tab, a page with a map as fourth image and the old address.
- **Brian's words:** "the correction I thought was to just update the link to go to the new tool"; "why delete the button?"; "yes proceed with the plan and once live let me know so I can evaluate the changes"
- **Reason:** on 21 Dec he said "remove" for the old tool (D-497); on 23 Dec "Overview of all species stays" was put to him as one of three defaults without saying that it reversed D-497 (D-573); on 27 Dec the new choices went to the Images tab only, and the button kept leading to the older page.
- **Status:** current; replaces D-497 and the first point of D-573.
- **Applied:** `web/common/pageToolLinks.jsp`, `BrowseAction`, `TaxonPages.imagesTabOfOldOverview`, `web/tools-body.jsp`; `TaxonPagesTest`, `tests/e2e/test_field_guide_compare.py`, `tests/e2e/test_login_needed.py`; class 2; recorded in: chat of 2026-12-29

### D-740 · 2026-12-29 06:25 · images

- **Decision:** Picking the images of a taxon is not editing its text, so it gets a switch of its own. A button "Pick images" stands in the row beside Fourth image, off when the page opens. Pressed, it reads "Done picking", and only then the links Pick and Unpick appear under each specimen. The same switch on every page that offers Pick (the page inventory names them). Agreed, not built yet.
- **Brian's words:** "pick is not the same as edit (adding text in a text box) so for that option maybe we need "pick" and not "edit" to pick images"; "add yes to your proposal"
- **Reason:** a curator who only reads a page saw a Pick link under every specimen; the unified tools give text editing an on and off switch (Edit page) and image picking had none.
- **Status:** current
- **Applied:** not built yet; recorded with the pull request "See something amiss opens the feedback form"; recorded in: chat of 2026-12-29

### D-741 · 2026-12-29 09:15 · how we work

- **Decision:** The code review of a pull request normally waits in the half-price queue. When a change already waits on staging for its review, the review may be asked at once at full price. The queue stays the default, and a version that has its review is not reviewed again when the full-run label is set.
- **Brian's words:** "OK" (to: "an option is to send the review at full price when a change is already waiting on staging")
- **Reason:** on 29 Dec 2026 the queued review of one pull request took two and a half hours and the label then asked for a second review of the same version.
- **Status:** current
- **Applied:** pull request "Review at once on request" (#559); class 1; recorded in: chat of 2026-12-29

### D-742 · 2026-12-29 12:27 · uploads

- **Decision:** The note about dates of 1905 (D-690) lists a date until a curator confirms it. Each listed date gets a mark "Checked, right" in the upload report; a date so marked is not listed again unless the date itself changes. One small new table holds the marks. D-690 stands otherwise. With it goes a check sheet of all listed dates of an upload, sorted by how likely each is wrong.
- **Brian's words:** "agree this is a better approach: 1. A quick way to check all 117. ... 2. "Checked, right" so it stops repeating. ... That adds one small new table and changes D-690 from "always list" to "list until confirmed"."
- **Reason:** a curator checked a sample of the 117 dates of the CAS upload and found them right; a note that repeats every day for dates already checked is no longer read.
- **Status:** current
- **Applied:** `CheckedDates`, `DatesToCheckAction` (datesToCheck.do, linked from the section of the upload report and from the Curate page), table `specimen_date_checked`; `CheckedDatesTest`, `CheckedDatesDbTest`, `tests/e2e/test_dates_to_check.py`; pull request "Dates of 1905: Checked, right"; recorded with the pull request "See something amiss opens the feedback form"; recorded in: chat of 2026-12-29

### D-743 · 2026-12-29 15:41 · design

- **Decision:** The link reads "See something amiss? Let us know." and opens the feedback form, on every page that had the email link. The report is kept on AntWeb with the page and, for a specimen, a collection or a locality, the upload group of the record, and has a status. The form replaces the mail program, not the routing: the curator who got the old email (the curator of the record's upload group; where there is none, the AntWeb address) is told by email automatically, with the address of the record on the first line, the report, and the reporter's address as the reply address when one was left. Nobody forwards reports by hand. A notice that cannot be sent at once (the limits on email, or no mail) never loses the report: it is kept and sent with the next daily update. Curators see and set the status of the reports of their own upload group and of no other; administrators see all feedback. The upload group is shown in the feedback list.
- **Brian's words:** "Yes, replace the email link with the feedback form on all pages, but retain the existing email routing logic."; "I do not want to introduce a manual step where someone has to review and forward each submission to the appropriate curator."; "For the link, use "See something amiss? Let us know.""; "Curators should be able to view and resolve feedback associated with their own upload group, but not other groups. Administrators should retain access to all feedback."; "Just make sure rate limits on email notifications do not result in lost feedback."; "I never liked the emails since there was no link in the email and no information to go on"
- **Reason:** the email link left no record on AntWeb and no status, and its email gave the curator no link to open; a form without the routing would have made the administrator pass every report on.
- **Status:** current; replaces D-468 for the mechanism (one link for the page stays).
- **Applied:** `FeedbackReports`, `Feedback` (columns group_id, notified_at), `FeedbackAction`, `web/common/feedbackButton.jsp`, the nine pages with the link, `web/util/feedback-body.jsp`; `FeedbackReportTest`, `FeedbackReportDbTest`, `tests/e2e/test_feedback_reports.py`; class 3 (email to curators, who sees the list); recorded in: chat of 2026-12-29

### D-744 · 2026-12-29 18:13 · design

- **Decision:** AntWeb draws no pie charts. The lists of places (countries, museums, projects, bioregions, regions, subregions, adm1s) show their numbers as the place pages do: bars of the same table, "Specimens by ..." and "Image files by ...", the largest 20 with a way to show all.
- **Brian's words:** "this still has pie charts and they should have been converted to bar charts - make sure we have no more [pie] charts and make the data presenation uniform, like we do now for countries and adm1 normally"; (18:24) "Proceed with the other agreed changes, including replacing the remaining pie charts."
- **Reason:** one way of showing the same kind of number on every page; the slices of a pie with many places cannot be read or compared.
- **Status:** current.
- **Applied:** `web/overviews-body.jsp` (`PlaceCharts.richness`), `web/chart/pieChart.jsp` and the d3pie script removed; `tests/unit/test_no_pie_charts.py`, `tests/e2e/test_numbers_pages.py`; class 1; recorded in: chat of 2026-12-29

### D-745 · 2026-12-29 18:13 · design

- **Decision:** Curator and administrator tools are behind two switches only, "Edit page" and "Pick images" (D-740). "Edit page" also covers Delete on the image page with its Curator and Admin Information, Edit Species List and the administrators' list of parts on a place's or project's list, and the Admin Note of the lists of places. The permissions of each tool are unchanged and Delete still asks before it deletes. The button is shown only to a viewer who has a tool on that page, and nothing is hidden from a viewer who has no button.
- **Brian's words:** "I confirm two switches, Edit page and Pick images."; "Include Edit Species List, Delete and administrative notes under Edit page. Retain the existing permissions and require confirmation for deletion."; "The principle is that when you are logged in as an administrator, you should normally see AntWeb as a researcher sees it."
- **Reason:** a logged-in curator or administrator sees the page a researcher sees and cannot delete or edit by a stray click; tools appear when asked for.
- **Status:** current; extends D-120 (Edit page) and D-740 (Pick images).
- **Applied:** `web/common/editToggle.jsp`, `web/common/pickSwitch.jsp`, `web/bigPicture-body.jsp`, `web/taxonomicPage-body.jsp`, `web/overviews-body.jsp`, `web/taxonChildImageSet.jsp`; `tests/unit/test_place_edit_toggle.py`, `tests/unit/test_pick_switch.py`, `tests/e2e/test_list_sources.py`; class 1; recorded in: chat of 2026-12-29

### D-746 · 2026-12-30 10:03 · lists

- **Decision:** AntWeb gives two complementary ways to its data. A taxon inventory is the taxa included in a place, museum, project or taxonomic group under the Names setting; a name can be in it through specimens, published records, classification or a curator. A specimen search is the specimens that match the criteria and the taxa those specimens carry. Three things are independent everywhere: which taxa are included, which specimens are the evidence within the scope, and which images illustrate the taxa. An image from outside the scope never adds a specimen or an occurrence. Every view keeps its selection, scope and filters in an address that reproduces it; a change from an inventory to a search or back is said in words; every view says what it counts; automatic tests compare the identities of taxa and specimens across views and every difference in counts must be explained. The full text is D-SYS-1 in definitions.md.
- **Brian's words:** "Yes, I agree with establishing the distinction between taxon inventories and specimen searches as a fundamental principle across AntWeb."; "I think we need to distinguish three independent things throughout AntWeb. 1. Which taxa are included in the inventory or search. 2. Which specimens provide the evidence within the selected scope. 3. Which images are used to illustrate those taxa. Changing the source of the images should never change the underlying inventory, specimen evidence or geographic distribution."; "Please record this as the overarching rule and proceed with implementation. Resolve the remaining details using these principles without returning to me for individual page decisions."; (09:30, the start) "we have two systems ... search based tools and a seperate curated based tools ... we need a full comparision of where these two approaches break down and then we need to decide how to navigate these differences"
- **Reason:** On 30 Dec 2026 Reunion's curated list had 59 taxa, the search opened from it 64 on its Species list and 58 in View images: Plagiolepis mu01 is on the list without a Reunion specimen, and the Names choice was applied by some search views only. The decisions were recorded view by view and no rule said that there are two systems.
- **Status:** current.
- **Applied:** not built yet; order of releases: identity comparison as an automatic test; this record; tools of an inventory stay in it (D-747); Names on all search views and the inventory restriction (D-748); headings and renames (D-751); downloads; maps; museums, projects, bioregions and higher taxa, each by its own source of membership; recorded in: chat of 2026-12-30

### D-747 · 2026-12-30 10:03 · images

- **Decision:** View images, Compare images and Field guide opened from an inventory show the taxa of that inventory in its Names setting, a listed taxon without a local specimen included (Reunion, Curated: all 59 with Plagiolepis mu01). The default image is the representative image from all of AntWeb; a choice limits the images to the scope: "All AntWeb / Reunion only" for a country, "This museum", "This project", "This search". The source specimen of an image can be reached from the image. "Only taxa with images" (29 Dec) is independent of the image source: with "Reunion only" and the box unticked a taxon without a local image stays and says so. A map of an inventory keeps the geographic scope and never plots specimens from outside it because a listed taxon occurs elsewhere; it accounts for the taxa without mappable records. Downloads are two: Download taxa (the inventory's taxa, those without specimens included, with the source of each where known) and Download specimens.
- **Brian's words:** "When I open View images, Compare images or Field guide from the curated species list of Réunion, I expect to retain all 59 taxa, including Plagiolepis mu01. Keep the existing default of representative images from all of AntWeb, with the option to restrict images to the selected place, museum, project or search. Retain the Only taxa with images choice agreed yesterday."; "For maps, retain the selected geographic scope and account for taxa without mappable records. For downloads, distinguish Download taxa from Download specimens. The taxon download should retain inventory records without specimens and their sources where available."
- **Reason:** the button View images on a place's list opened a specimen search without a word, so a listed taxon without a local specimen dropped out; a poor local photograph must not replace a good representative image by default.
- **Status:** current; widens D-527 (images from all of AntWeb by default) to museums and projects; the entry points of the Images tab of 29 Dec stand.
- **Applied:** first part: View images and Compare images opened from a page or list of a place, museum, bioregion or project (`search.Inventory`, address part `inventory=`, `AdvancedSearch.images`, `web/common/overviewHeading.jsp`), tests `InventoryImagesDbTest` and `tests/e2e/test_names_switch.py`; the Field guide of a place, museum, bioregion or project has the names of its list in the list's Names setting and says which (`FieldGuideAction.fetchListed`; until then every determined name, whatever the list showed). Still to build: in the Field guide the choice of images, and the Names setting in the guide of a subfamily's genera (opened from a subfamily page, `common/pageToolLinks.jsp`); "Only taxa with images" with a row for a taxon without one, the choice named "<scope> only", the map, the two downloads; recorded in: chat of 2026-12-30

### D-748 · 2026-12-30 10:09 · search

- **Decision:** Every view of a search has the Names setting and applies it: Valid, Curated and All specimen names, in every search, a free search included. Curated in a search is the valid taxa plus the curated morphospecies (D-749: recognized by a curator on any list) that the matching specimens carry. A free search opens with All specimen names. A restriction to one named inventory is a separate operation and a separate part of the address, shown to the visitor, so the same link always gives the same result; from an inventory two operations are offered, "View specimens of listed taxa" and "Search all specimens from Réunion", and a search of a place with an inventory offers the restriction in one click ("Restrict to Réunion's curated species list"). Curated never says that each specimen determination of a listed taxon was reviewed. History of the day: at 10:09 Curated was to be offered only for a search that carries a named inventory; withdrawn at 11:41 after the examples of D-749.
- **Brian's words:** (11:41) "This also resolves our earlier question about Advanced Search. Curated should be available in all specimen searches, including free searches, and should include valid taxa plus globally curated morphospecies represented by matching specimens. A restriction to a particular inventory remains a separate operation."; (10:09) "Free specimen searches should offer Valid and All specimen names, with All specimen names as the default." [the default stands; "Curated becomes available when the search is explicitly associated with a named inventory" is withdrawn]; "Where a free search corresponds to an existing geographic inventory, please make it easy to apply that restriction directly from the search results. For example, “Restrict to Réunion's curated species list.”"; "Keep the Names setting and the inventory restriction separate in the URL, as you suggest. Both should be visible to the user and reproducible when the link is shared."; "Curated refers to membership in a particular inventory. It does not imply that every specimen determination associated with a listed taxon has been individually reviewed or verified."
- **Reason:** one address parameter (namesView=curated) was read by some views of a search and ignored by others (Réunion, 30 Dec: Species list and Map 64 taxa, View images Curated 58); with curated morphospecies recognized for all of AntWeb (D-749) Curated has one meaning in every search.
- **Status:** current; completes D-715 and replaces its sentence "They open with the choice of the page they were opened from" (the carry-over is now the explicit inventory restriction).
- **Applied:** not built yet; recorded in: chat of 2026-12-30. Built in part on 2027-01-02: the switch Names on the Species list, the Map and the Specimens list of a search, each applying the choice (`AdvancedSearch.restrictToNames`, `SearchAction.namesSwitch`, `web/search/namesSwitch.jsp`; tests `SearchNamesChoiceDbTest`, `tests/unit/test_names_switch_search_views.py`, `tests/e2e/test_names_switch_search_views.py`). Still to build: the Localities and Collections views, the genus and subfamily lists, and the inventory restriction as its own part of the address.

### D-749 · 2026-12-30 10:09 · places

- **Decision:** Two things are kept apart. (1) Taxonomic recognition is global: a morphospecies is curated once a curator has put it on any list (D-SP-4, kept), and from then on it is treated as a valid species is for membership of inventories and for distribution, while it stays a morphospecies. (2) Geographic occurrence needs evidence for the area: a recognized taxon is in the inventory of a place through an eligible specimen collected there, a curator's entry for that place, an accepted literature record, or an occurrence in a place below it; inventories add up upward (province, country, bioregion, global), each taxon once. A curator's entry for another country alone puts a taxon on no other country's list. The source of each occurrence stays shown (specimens, AntWeb curator, literature; all that apply). The rules for red-flagged specimens, excluded records and name reconciliation still apply. A morphospecies is the same taxon wherever its code is used only as far as AntWeb's taxon name (subfamily, genus and code) is the same; a code used independently by two people in one genus is one taxon to AntWeb (to keep in view). To find out, without a new field or workflow now: what happens when the last curator's entry of a morphospecies is removed. History of the day: at 10:09 curation was to pass upward only and never to a neighbouring place; reversed at 11:41 after the examples below; the words "sideways curation" are dropped.
- **Brian's words:** (11:41) "Option 3. Keep the existing behaviour. All 13 occurrences should remain in the Curated views."; "I was wrong to assume that each morphospecies had to be added manually to each geographic inventory."; "The important distinction is that we curate the taxonomic identity of a morphospecies, while its geographic distribution is established by specimens, curator entries and literature records."; "Once a morphospecies has been recognized by an AntWeb curator, it should be treated in the same way as a valid species for purposes of inventory membership and distribution, while retaining its status as a morphospecies."; "I would therefore retain D-SP-4 and clarify its meaning. Taxonomic recognition is global. Geographic occurrence requires evidence for the geographic area concerned. Geographic inventories continue to aggregate upwards."; "No individual review or manual addition of the 13 occurrences is necessary."; (10:09, the upward rule, which stands) "if curated for Madagascar is shuold show up as curated for Malagasy"
- **Reason:** checked on production 30 Dec 2026: Tapinoma mg04 is in Comoros' Curated view with 14 Comoros specimens and a curator's entry only on Madagascar's list; 13 such occurrences of seven morphospecies in Comoros (5), Mayotte (4), Mauritius (3) and Seychelles (1). A described species gets no approval per country either; requiring one for a recognized morphospecies would hide real distributions and ask curators to approve the same morphospecies on hundreds of lists.
- **Status:** current; keeps and clarifies D-SP-4; replaces D-750.
- **Applied:** this is how the lists work today (`ListView.vettedCondition`); nothing to build for it. Upward: all 485 curated morphospecies of Madagascar are on the Malagasy curated list (529); checked 31 Dec 2026 in the daily rebuild and the Species List Tool's own insert (`UpwardListsDbTest`): a specimen of a province is on the lists of its country, subregion and region, a curator's entry for a country goes up to subregion and region, and every name of a bioregion's list is on the AntWeb-wide list. A curator's entry for a province goes up too since D-758 (31 Dec 2026)

### D-750 · 2026-12-30 10:31 · search

- **Decision:** In a search restricted to a regional curated inventory (for example Malagasy), a specimen from a constituent area whose own curated list does not have the taxon stays in the results and on the map, visible by default, with the words "Not on Réunion's curated list" (list, map popup and legend; a marker or outline of its own on maps). A search restricted to Réunion's curated inventory does not include it. The words never say or imply "unverified occurrence", "questionable identification", "unreviewed specimen" or "distribution requires confirmation". Absence from a curated list never makes a red flag by itself; the independent reasons for a red flag still apply. Such a taxon is never added to the area's curated list automatically.
- **Brian's words:** "I also agree with retaining specimens of taxa that are curated for the bioregion but absent from the corresponding country’s curated inventory. These are precisely the records that may reveal new distributions or determinations that need investigation."; "Please use the wording “Not on Réunion's curated list” rather than “Not on Réunion's list.”"; "Absence from a curated inventory does not necessarily mean that the specimen identification is incorrect or has not been reviewed."; "Keep these records visible in regional specimen searches and distinguish them on maps without treating them as red-flagged records. They should not automatically be added to the country's curated inventory."; (10:50) "Absence from a country's curated list should never in itself trigger a red flag. Existing independent reasons for red-flagging a specimen still apply."
- **Reason:** hiding these specimens would remove the records a curator needs to find; a taxon missing from a list says nothing about one specimen's identification.
- **Status:** replaced by D-749 (withdrawn the same day, 11:41: "Please withdraw the earlier instruction to mark these records as “Not on Réunion's curated list” or give them special map markers. They legitimately belong to the Curated view."). What stays, in D-749 and D-NUM-6: absence from a list is never a red flag by itself.
- **Applied:** never built

### D-751 · 2026-12-30 10:03 · design

- **Decision:** The visitor is not told about AntWeb's architecture; headings, counts and controls show the difference. An inventory is headed with its place and view and one line of setting and count ("Réunion: Species list", "Curated · 59 taxa"); a search with what was searched ("Search results: Specimens collected in Réunion", "All specimen names · 1,798 specimens · 64 taxa"). The Names choices of an inventory are Valid, Curated, All names (All names keeps the union of listed names and names on specimens); those of a search are Valid, (Curated,) All specimen names. The column Imaged of a search's species list reads "Imaged specimens (this search)", and every image count says its scope. Counts are worked out again whenever a filter changes; taxa, specimens, images and field guide entries are named apart. A sentence on how many inventory taxa are absent from a search is shown only when the search carries an inventory restriction.
- **Brian's words:** "I agree with All names on inventory pages, retaining the union, and All specimen names on searches. I also agree with Imaged specimens (this search) and identifying the geographic or other scope of image counts."; "For the headings, keep them simple."; "Recalculate the counts whenever the filters change. Continue using taxa consistently and distinguish taxa, specimens, images and field guide entries."
- **Reason:** both kinds of page put the place name in a grey line, so nothing showed which question was being answered; "All specimen names" on Réunion's list held a name without a specimen there; "Imaged" 0 stood beside a species with 73 images.
- **Status:** current; changes the label "All specimen names" of inventory pages in the definitions (D-SP-3) to "All names" when built. His examples are written with a dash; the pages use the site's own punctuation.
- **Applied:** not built yet; recorded in: chat of 2026-12-30

### D-752 · 2026-12-30 10:50 · lists

- **Decision:** From a geographic inventory a curator can open, by a click on a count: listed taxa without local specimens; taxa on local specimens that are absent from the curated list; listed taxa without local images; listed taxa without georeferenced specimens (also named 10:03: listed taxa with images only from elsewhere; taxa supported only by literature or curator records). No new dashboard now; the design of D-746 to D-751 keeps these selections easy. The investigation of single inventory records goes on beside the software work; no inventory is changed without the evidence.
- **Brian's words:** "I would also like to retain the ability to retrieve the differences you are now identifying automatically. Eventually, a curator should be able to click on a count and retrieve: Listed taxa without local specimens. Taxa represented by local specimens but absent from the curated list. Listed taxa without local images. Listed taxa without georeferenced specimens. Please record this as a future curator feature, but do not let it delay the current work."; "The absence of local specimens alone is insufficient grounds for removing them."; "We do not need to resolve every data discrepancy before improving the tools that allow us to find them."
- **Reason:** the identity comparison of 30 Dec found seven listed taxa without a local specimen in three countries (Réunion: Plagiolepis mu01; Comoros: Carebara fas01, Nesomyrmex mg27, Ponera petila; Mayotte: Camponotus radamae, Carebara fas01, Nesomyrmex mg27): the differences are themselves collection-management information.
- **Status:** for later.
- **Applied:** not built; recorded so that the design keeps it possible; recorded in: chat of 2026-12-30

### D-753 · 2026-12-30 11:28 · design

- **Decision:** Georeferencing describes the data of a specimen; mapping describes how they are shown; the two words are not interchangeable, because a specimen with coordinates can still be left off a map for another reason. The words: a taxon or an inventory is described by "georeferenced specimens" ("No georeferenced specimens in AntWeb"; inside an inventory "No georeferenced specimens from Réunion in AntWeb"; "59 taxa · 56 with georeferenced specimens · 3 without"; the filter "Taxa without georeferenced specimens"). Specimen records that cannot be mapped because coordinates are missing are "specimens without coordinates" (the map line of D-719 and the search filter keep these words). One specimen: "No geographic coordinates recorded in AntWeb." "Map point" is only an actual point on a map, as when several specimens share one; a specimen is never said to "have no map point". Specimens left off a map for another reason than missing coordinates are accounted for separately. Also: "No specimens recorded in AntWeb" and "No images available in AntWeb".
- **Brian's words:** (11:56) "Use “georeferenced specimens” when describing geographic coverage of a taxon or inventory, and “specimens without coordinates” when describing individual specimen records that cannot be mapped because coordinates are missing."; "For an individual specimen, use “No geographic coordinates recorded in AntWeb.”"; "Retain “map point” when referring to an actual point on a map, particularly when explaining that multiple specimens may share a point. Avoid saying that a specimen “has no map point.”"; "Where specimens are excluded from a map for reasons other than missing coordinates, account for those separately."; "No further wording approval is needed."; (11:28) ""map point" is short and sweet but maybe we should think of using a more percise term"
- **Reason:** the three cell texts of 29 Dec did not say where the lack is; and "has no map point" (live 30 Dec 11:04) mixed the data of a specimen with its display.
- **Status:** current; extends the cell texts agreed on 29 Dec; D-719's map line and D-OTH-3 are unchanged.
- **Applied:** the line of one specimen: `web/dynamicMap-body.jsp` ("No geographic coordinates recorded in AntWeb."; a specimen that has coordinates and no map reads "This specimen has coordinates but is not shown on a map."), tests `tests/unit/test_review_557.py` and `tests/e2e/test_map_marks.py`; the other words (headings, cells, map lines) not built yet; recorded in: chat of 2026-12-30

### D-754 · 2026-12-30 11:50 · lists

- **Decision:** A red-flagged specimen alone does not put a taxon on the list of a place. With one or more eligible specimens the taxon is on the list; with only red-flagged specimens it is not; with only red-flagged specimens and a curator's entry or a literature record for the place it is. A red-flagged specimen neither makes an occurrence nor undoes other evidence of one. This is the behaviour expected; whether the lists do exactly this today is checked with the identity comparison (D-746).
- **Brian's words:** "Please confirm that a red-flagged specimen alone cannot establish membership in a geographic inventory. Independent curator or literature records should continue to support membership."; "A red-flagged specimen should not establish an occurrence. Equally, it should not invalidate independent evidence of occurrence."
- **Reason:** red-flagged specimens are left out of every count (D-NUM-6); the same must hold for whether a name is on a list at all.
- **Status:** current.
- **Applied:** checked 31 Dec 2026 in the daily rebuild of country, bioregion and museum lists (`RedFlagAloneDbTest`) and, for the names a page adds from specimens, in `PlaceTaxonNotesDbTest`: a red-flagged specimen alone lists nothing, and a curator's entry or an AntCat record stands beside it. The curator's entry is kept beside the specimen since D-759 (31 Dec 2026); recorded in: chat of 2026-12-30

### D-755 · 2026-12-30 11:50 · lists

- **Decision:** For later, its own piece of work: the recognition of a morphospecies belongs to the morphospecies, not to one geographic list entry. Three curator actions are different decisions and must have different effects: removing a geographic list entry removes that source of occurrence evidence; correcting or flagging a specimen determination corrects the specimen evidence; withdrawing the recognition of a morphospecies removes its curated status everywhere. Today the recognition is read from the existence of a curator's entry on some list (D-SP-4), so removing the last such entry could withdraw the recognition everywhere. To find out first, on a copy of the site: what happens when the last curator's entry is removed; and what happens when a curator removes an entry of a place where eligible specimens remain and the morphospecies is curated elsewhere. Then whether the existing data can hold the recognition. Also for later: a morphospecies tied to a reference specimen and to the person who set up its code; until then it is identified by its full taxon name (the limit written in D-749, accepted). No new field or workflow in the current release; today's behaviour stays.
- **Brian's words:** "The removal of the last curator entry is a genuine concern. Removing a geographic occurrence should not inadvertently withdraw recognition of a morphospecies throughout AntWeb."; "Please test both what happens when the last curator entry is removed and what happens when a curator removes a geographic entry but eligible specimens remain in that country and the morphospecies is curated elsewhere."; "My longer-term preference is that curated status belongs to the morphospecies itself, independently of its geographic distribution. Please determine whether that can be achieved using the existing data structure and record it as a separate issue if necessary."; "Do not introduce a new field or workflow as part of the current release."; "I accept the existing method of identifying morphospecies by their full taxon name. Document the limitation in D-749."
- **Reason:** if the Madagascar entry of Hypoponera amd_31 were found wrong and removed, the morphospecies should not leave the Curated views of Comoros, Mayotte, Mauritius and Seychelles, where specimens carry it.
- **Status:** for later.
- **Applied:** not built; the two tests on a copy of the site come first; recorded in: chat of 2026-12-30

### D-756 · 2026-12-30 20:37 · names

- **Decision:** The page of a valid species or subspecies that replaced a homonym shows one line under the taxonomic history, without opening it: "For the history of this species under the replaced name Anoplolepis longipes (Jerdon, 1851), see AntCat", linked to the homonym's record in AntCat. Only for a homonym that was in use as a name (its own history has a line about its status besides "homonym of" and "Replacement name"): 255 homonyms, 252 current names on 30 Dec 2026. An address of the taxon pages for such a homonym that has no page in AntWeb answers "X (author) is a homonym, replaced by Y. Its history is in AntCat." instead of "AntWeb has no taxon named X" (the search box and the field guide: not built yet). On a subspecies page the sentence says "this subspecies". From AntCat's export with the daily import (the rows of status homonym, column "homonym replaced by"), never from a list kept by hand.
- **Brian's words:** his yes of 20:37 was given in the chat AntCat: Operations (coordination board, entry of 30 Dec 20:50 PT: "Brian says YES (20:37 PT) to the line on replaced names"); in the chat AntWeb: Operations, 20:41: "Read the coordination board, entry of 30 Dec 20:50 PT from AntCat: Operations (line on replaced names, Brian says yes). Build point 1, and point 2 if it is easy."
- **Reason:** a user's report (30 Dec 2026, Anoplolepis gracilipes: no "Status as species" references between 1893 and 1995). No data is missing: in those years the species was called Anoplolepis longipes (Jerdon, 1851), a junior homonym that Bolton replaced in 1995; AntCat keeps those references on the homonym's record, and AntWeb has no page for a homonym unless a living name shares its spelling.
- **Status:** current. Not part of it, for later: the eight valid names that were once the junior synonym of a name that is now their own synonym (the same gap for another reason).
- **Applied:** `src/org/calacademy/antweb/upload/ReplacedHomonyms.java` (rule, table replaced_homonym, sentences), `SpeciesListUpload` (the import), `TaxonDb`, `web/taxonPage-body.jsp`, `util/NotFound.taxon(name, connection)`; tests `ReplacedHomonymsTest`, `tests/e2e/test_replaced_homonyms.py`; recorded in: chat of 2026-12-30

### D-757 · 2026-12-31 04:56 · releases

- **Decision:** For a pull request that changes daily-update code, a daily update or an import of AntCat's names started by hand on staging counts as the "one staging daily update" the merge rule asks for. The order of a recount by hand on staging: the import (when names change), set 2, set 3, set 4, the place list totals, then a restart, and only then the full test run.
- **Brian's words:** (30 Dec 2026 20:16, for the dates of 1905) "yes do this : I am starting the hand update on staging now, since it does no harm either way. Does a hand-started daily update on staging count as the "one daily update" for #563, so that I merge it tonight if everything is green?"; (31 Dec 2026 04:56, for the replaced names) "yes to both 1 and 2", the second question being "May an import of AntCat's names started by hand on staging count as its staging update, as it did for #563?"
- **Reason:** waiting for staging's own 05:00 update costs a day; the update started by hand runs the same code on the same data.
- **Status:** current (adds to the merge rule of 23 Dec 2026).
- **Applied:** pull requests #563 and #567; the order of the recount was learnt on 30 Dec 2026, when a full run failed on numbers that the place list totals had not yet recounted; recorded in: chat of 2026-12-31

### D-758 · 2026-12-31 09:06 · places

- **Decision:** A curator's entry for a province (state, adm1) reaches the list of its country and the lists above it, as D-749 says for every list ("inventories add up upward"). A new entry goes up when it is made; the daily update passes up the entries made before. Not over a removal: a name a curator removed from the country's list is not put back from a province. Removing a province's entry takes the name off the country's list (and the lists above) at the next daily update only when no other source remains there: another province's entry, the country's own entry or a specimen keeps it. For that, what provinces' entries put above them is made again by every daily update. The rows this adds are marked (insert_method "stateEntryUp"), so they can be told from a curator's entry for the country itself.
- **Brian's words:** "yes to the following:" ... "2. Province entries reaching the country's list (your rule that lists add up upward): shall I build it? It would add 332 morphospecies names to the lists of 5 countries, and to the lists above them. No specimen record changes."; (12:53) "please make sure that removing a provincial entry removes the taxon from the country inventory only when no other qualifying source remains. Also distinguish between the number of distinct morphospecies and the number of additions to country inventories when reporting the results."
- **Reason:** counted on production 31 Dec 2026 (read-only): 436 curator's entries on province lists; 334 of them (332 names, all morphospecies, 10 provinces in 5 countries) are species or subspecies that are not on the country's list. A specimen of a province did go up, and a curator's entry for a country did; only a curator's entry for a province stopped at the province.
- **Status:** current (applies D-749).
- **Applied:** `GeolocaleTaxonDb.insert` (a curator's entry for a state goes up, its country found among the countries), `deletePassedUpStateEntries`, `passUpCuratorEntriesOfStates` and `restoreSupportedPassedUpRows` (steps of the daily rebuild of the place lists: the rows the provinces' entries added are taken out, made again from the entries that are there, put back where something else stands for them, and the rest recorded in list_removal_log); a country's own entry replaces a row passed up from a province (`insertItem`); `UpwardListsDbTest`; recorded in: chat of 2026-12-31

### D-759 · 2026-12-31 09:06 · lists

- **Decision:** A curator's entry on the list of a place is kept when a specimen or an AntCat record gives the same name there. While that evidence is there the list shows it as before ("specimen", "AntCat"); when it goes (the specimen is red-flagged, renamed or removed; AntCat no longer gives the place), the curator's entry is on the list again at the next daily update. A curator who removes the name removes it for good. Entries rewritten before this change left no trace and cannot be found again.
- **Brian's words:** "yes to the following:" ... "3. Keeping a curator's entry beside a specimen, so a later red flag or rename of that specimen does not remove the name: shall I build it? It changes how the daily update marks the source of list entries and deletes nothing."; and D-754: "A red-flagged specimen should not establish an occurrence. Equally, it should not invalidate independent evidence of occurrence."
- **Reason:** a place's list holds one row for a name, with one source; a specimen's row replaced the curator's and is deleted and rebuilt every day, so the curator's entry went with the specimen. Counted on production 31 Dec 2026: of the 209 curator's entries of valid species on country lists none has a specimen from that country, which is what the rewriting leaves; 1,005 entries of morphospecies have both, because a specimen's row is made for valid names only.
- **Status:** current (applies D-754). It holds for valid names; a morphospecies follows D-767.
- **Applied:** `CuratorEntryKept` (table geolocale_taxon_kept, created when the site starts), `GeolocaleTaxonDb` (kept where a source is replaced; put back by `restoreKeptCuratorEntries` in the daily rebuild; forgotten in `delete`); `UpwardListsDbTest`; db/upgrade/9.6.0/2026-12-31-geolocale-taxon-kept.sql; recorded in: chat of 2026-12-31

### D-760 · 2026-12-31 12:53 · design

- **Decision:** The word is "Research Collections", everywhere; "Project Collections" is not used, because Projects are a separate thing in AntWeb. The introduction of the Museums page becomes: "AntWeb includes specimens from institutional, personal and research collections. Specimens are associated with a collection through the 'Owned by' field in their specimen records."
- **Brian's words:** "Research Collections. Use this consistently. We already have Projects as a separate concept in AntWeb. I would simplify the Museums introduction to "AntWeb includes specimens from institutional, personal and research collections. Specimens are associated with a collection through the 'Owned by' field in their specimen records.""
- **Reason:** museums.do said "Project Collections" in its introduction and "Research Collections" in its definitions; the old introduction tried to define a museum so that it covered private persons too.
- **Status:** current.
- **Applied:** `web/overviews-body.jsp` (museums.do); `tests/unit/test_collections_and_territories.py`, `tests/e2e/test_collections_and_territories.py`; recorded in: chat of 2026-12-31

### D-761 · 2026-12-31 12:53 · places

- **Decision:** The membership of a bioregion follows the accepted geographic hierarchy: its list of countries, its chart and its summary counts take every valid country and territory, whether or not that place's own page is live. A place without a published page is shown as plain text, without a link. The heading is "Countries and territories" wherever it fits. For all bioregions (found on Malagasy: Chagos Islands was in the chart and not in the "Countries:" line).
- **Brian's words:** "Countries and territories. Include Chagos Islands. All valid geographic units should be included in both the list and the chart, regardless of whether their individual pages are live. Where a page is unavailable, display the name without a link. Apply this principle across all bioregions."; "Whether a page has been published is an administrative decision. It should have no bearing on the geographic composition of a bioregion or its biodiversity statistics."; "Geographic membership and data availability are independent."
- **Reason:** the "Countries:" line took live countries only (`BioregionDb.getCountryNames`, is_live = 1) and the chart every valid one, so one page gave two memberships.
- **Status:** current. One part is taken back by D-765 (1 Jan 2027): a place that is not live is a link again, not plain text. Whether Chagos Islands' own page is made live is a separate question (Brian, the same message: "maybe we should make chagos live?"; on 31 Dec 2026 it has 1 specimen, of 1 valid species).
- **Applied:** `BioregionDb.fillCountries` (every valid country, live or not, and which have no page; one query), `Bioregion.getChildrenListDisplay` (the heading; no link for a place without a page); the chart and the counts already took every valid place. Not yet: the lists of regions and subregions, which show visitors the live places only, and other "Countries" headings; and the three countries whose adm1s lie in two bioregions (D-PL-4: China, Mexico, Indonesia), each of which stands on one bioregion's line only, the one of its country row (seen on production 2026-12-31: China under Palearctic, Mexico under Neotropical, Indonesia under Indomalaya), as before this change; `junit:BioregionPlacesTest`, `junit:BioregionPlacesDbTest`, `tests/unit/test_collections_and_territories.py`, `tests/e2e/test_collections_and_territories.py`; recorded in: chat of 2026-12-31

### D-762 · 2026-12-31 12:53 · how we work

- **Decision:** The order of the work from 31 Dec 2026: (1) complete #569 and verify the inventory corrections; (2) review and release the AntCat taxonomic status references; (3) complete the inventory image and field guide changes already built; (4) the review of the database queries (values from an address that reach query text); (5) the remaining inventory and Advanced Search work. A confirmed serious security fault goes before everything. The status references show the published treatment that supports the current taxonomic status, in the neutral TaxonWorks wording, with the agreed two-reference rule; the staging examples are Iridomyrmex bicknelli formosae, Strumigenys eggersi cubaensis, Iridomyrmex bicknelli azureus, Phacota and the type specimen FOCOL0176.
- **Brian's words:** "Security. Finish the three items already underway today, then prioritize the database query security review before undertaking further substantial changes to Advanced Search. Any confirmed serious vulnerability takes immediate priority."; "The proposed inventory and search harmonization will involve considerable changes to how queries are constructed. It makes sense to understand the security of the existing query handling before extending it."; "What we agreed to display is the published treatment supporting the current taxonomic status, using the neutral TaxonWorks convention."
- **Reason:** the check of sort orders (31 Dec 2026) found nothing, but says nothing about the other conditions of the queries.
- **Status:** current.
- **Applied:** the order of the work list (claude/overnight-queue.md); recorded in: chat of 2026-12-31

### D-763 · 2026-12-31 14:09 · search

- **Decision:** The specimen table gets an index on adm1 (adm1_idx), added online on staging and then on production, so that a search with the box of place names is answered from indexes. Nothing else changes: the box still searches each name as a country, an island country, an adm1 or an adm2.
- **Brian's words:** (13:20) "I just tested one thing on advanced search and It took a very long time to return"; (14:06) "it was not slow before: I have often tested this"; (14:09) "yes: May I add the index on `specimen.adm1`, on staging first and then on production? You would run one short block on each server."
- **Reason:** measured on production 31 Dec 2026: the condition of the box read all 883,873 specimens for every query of a search (1.7 s for one count of Mayotte), because adm1 started no index; View images of Comoros and Mayotte took 29 s, the specimen list of Mayotte 5.7 s against 0.16 s with the Country field. After the index: 5.4 s and 0.3 s. What made it slower than Brian remembers was not found: the full read is as old as the box (11 Dec 2026); View images runs about 15 queries for a page.
- **Status:** current.
- **Applied:** staging 31 Dec 2026 16:23 PT, production 16:30 PT (by Brian, with a block); record and rollback `db/upgrade/9.6.0/2026-12-31-specimen-adm1-index.sql`; `search.PlacesBoxIndexDbTest`; docs/data-model.md; recorded in: chat of 2026-12-31

### D-764 · 2027-01-01 05:04 · design

- **Decision:** The lists of places (museums.do, countries.do and the other lists of the same page) fit the screen of a phone. A table that is wider than the screen scrolls sideways in its own box; the page itself is never wider than the screen. On the Museums page the heading "Kinds of Collections AntWeb" becomes "Kinds of Collections".
- **Brian's words:** (05:04) "yes: May I merge the phone-width fix for the Museums, Countries and other place-list pages once its tests pass on staging?"; (05:42) "Yes, proceed with the mobile layout fix once the browser tests pass. Please make sure wide tables can be scrolled independently without making the entire page wider than the phone screen."; "On Museums, please change \"Kinds of Collections AntWeb\" to only \"Kinds of Collections.\""
- **Reason:** museums.do and countries.do were 990 px wide on a 390 px screen, their numbers off the screen (reviews of 30 Dec 2026 and 1 Jan 2027, which call it a fault that stops a visitor in the first minute): the body of the page was one floated box, as wide as its widest content, so its table was never put into a scroll box.
- **Status:** current.
- **Applied:** `web/overviews-body.jsp`, `web/common/antweb.css` ("Lists of places"); `tests/unit/test_phone_width_pages.py`, `tests/e2e/test_browser.py` (test_phone_list_of_places_fits_screen); recorded in: chat of 2027-01-01

### D-765 · 2027-01-01 05:51 · places

- **Decision:** A place's page works and gives its data whether or not the place is marked live, so it is reached like any other: on a bioregion's page every valid country and territory is a link, in the line of places and in the chart. "Live" stays an internal mark (menus, lists of places, the small maps of the daily update); the red line "This location is Not Live." is no longer shown to visitors, curators still see it. A place without records says "No records currently available in AntWeb." Chagos Islands is made live. This takes back one part of D-761 (plain text for a place that is not live).
- **Brian's words:** (05:42) "go ahead and make chagos LIve since we have information that should be shared"; "My preference is that every valid geographic unit with publishable biodiversity data have an accessible page, even if nobody has written an introduction. Please investigate the purpose of the live designation across AntWeb before making the chart labels plain text. I would prefer to retain useful links wherever possible."; (05:51) "link every valid place in both the list and the chart across all bioregions. If the geographic page functions and provides access to data, it should be accessible regardless of its live designation. Please also investigate whether we still need the public-facing message \"This location is Not Live.\" If it simply indicates that the editorial content is incomplete, I would remove the message and retain the designation internally if needed. For places without records, display \"No records currently available in AntWeb.\""
- **Reason:** D-761's plain text rested on reading "not live" as "no page". Read in the code and in D-317 on 1 Jan 2027: a place that is not live is "still valid; pages open by link; uploads still load"; the mark decides only the Georegions menu, the lists of places visitors see, the small place maps, and the red notice. Its counts and lists are kept up to date.
- **Status:** current.
- **Applied:** `Bioregion.getChildrenListDisplay` (every place a link), `web/overview-body.jsp` (the notice for curators only; the sentence of an empty place); `junit:BioregionPlacesTest`, `junit:BioregionPlacesDbTest`, `tests/unit/test_collections_and_territories.py`, `tests/unit/test_place_links_images_counts.py`, `tests/e2e/test_collections_and_territories.py`, `tests/e2e/test_browser.py`. Chagos Islands live: set by hand on production on 1 Jan 2027 (geolocale editor). Not yet: the lists of regions and subregions still show visitors the live places only; recorded in: chat of 2027-01-01

### D-766 · 2026-12-30 09:07 · names

- **Decision:** Where AntCat names the published treatment that supports the current taxonomic status of a name, its phrase stands in the note at the top of the name's page in place of AntWeb's own sentence, so the status is not said twice: "Iridomyrmex bicknelli formosae: Synonym of Iridomyrmex anceps (Roger, 1863) in Heterick & Shattuck, 2011: 40 PDF." The current valid name follows with its link, author and year; where the phrase already names the current valid name, that name in the phrase is the link to its AntWeb page and no sentence repeats it (1 Jan 2027), while a phrase that does not name it ("Treated as a species in ...") keeps the sentence. The same line stands under the type status of a type specimen of that name. Where AntCat has no clear act the page keeps its present sentence; AntWeb never works the act out from the history text. "Show full taxonomic history" stays below. At most two papers; the wording is AntCat's (its decision D-20261230-5). From the column "status act html" of AntCat's export, with the daily import.
- **Brian's words:** given in the chat AntCat: Bradley and types and reported on the coordination board, not quoted there: his go of 30 Dec 09:07 for both steps (the export's column and its display on AntWeb); 12:10, specimen pages: "YES"; 12:16, the wording and the rule. His principle, as the board gives it: whenever a name has changed in status, the taxonomic action, author, year, page and link to the publication are immediately visible alongside its current status.
  (31 Dec 2026 12:53, what the line is) "What we agreed to display is the published treatment supporting the current taxonomic status, using the neutral TaxonWorks convention." (D-762)
  (1 Jan 2027 08:23, after the five examples on staging) "Where the synonym statement already gives the current valid name, please remove the subsequent sentence repeating that name. Link the valid name directly to its AntWeb page and retain the AntCat link. Where the current valid name provides additional information, as in azureus, retain it."; "The absence of a reference is preferable to an incorrect attribution"; "For type specimens, continue to keep the original type designation clearly separated from the subsequent taxonomic treatment."; "No further approval is needed for #573."
- **Reason:** a visitor (30 Dec 2026) could not find who made Iridomyrmex bicknelli formosae a synonym of I. anceps. The paper was there, but inside the collapsed history; pages of old combinations have no history at all.
- **Status:** current; first written as D-757 and then D-764 on its branch, numbers taken by other decisions. For later: a link to the exact page of the PDF.
- **Applied:** `src/org/calacademy/antweb/upload/StatusAct.java` (table status_act), `SpeciesListUpload` (the import), `TaxonDb`, `TaxonPages.nameNoteHtml`, `web/common/nameNote.jsp`, the three pages of a specimen; tests `StatusActTest`, `tests/e2e/test_status_act.py`; recorded in: coordination board, 2026-12-30

### D-767 · 2027-01-01 11:48 · lists

- **Decision:** What puts a name on the list of a place depends on the kind of name. A valid species may be on the list from a source outside a specimen: AntCat, a publication, a curator's knowledge of material in another museum; a curator's entry of a valid species stays without a specimen, and stays when a specimen comes and goes (D-759). A morphospecies needs at least one eligible AntWeb specimen from the place (an ant, not red-flagged; it need not be imaged or georeferenced). A curator's entry of a morphospecies with no such specimen leaves the list of the country or state at the daily update, and the rows above it (subregion, region) go when no place below has the name; every removal is recorded, and the rows at risk are backed up before the first run on production. The morphospecies stays recognized as curated wherever its specimens are: curation establishes recognition of the code, specimens establish its distribution. Four places that are islands or regions, whose specimens are recorded under the political countries, are left alone by name until AntWeb can tell which specimens belong to them (Borneo, Micronesia, Barrow Island, Macaronesia), and so is any place AntWeb has no specimen from at all; their curators' lists stand. A morphospecies whose only specimens from the place are red-flagged leaves the list like the others (a red-flagged specimen is no evidence, D-754) until someone looks at the specimens; once they are moved to their current genus they carry a new name, which is on the list when a curator enters it. A state that is left alone holds the row its entry puts on its country. Project lists are not changed by this. What the daily update does not judge (built 1 Jan 2027): a curator's own entry on a subregion or region (only the rows passed up from below go; specimens make no list rows for a morphospecies, so the lists below cannot say whether a specimen from there has the name), a place that is not valid (an old name), and a row of a morphospecies from a source other than a curator; these are counted on production before anything is done about them. The rule of the same morning (06:28: a curated name that a specimen came to stand for goes with the specimen, for every kind of name) was not put into use and is replaced by this one for valid species.
- **Brian's words:** (11:48) "how about a valid species can be added based on a source outside of a speicmen (antcat, another publiation, another museum) but a morphospecies requires a speicmen; I think that approach would be better"; (11:53) "Also remove the morphospecies from the country or higher region if there is no actual specimen to back it up: this is an important cleanup: I am sure their names have changed and antweb never updates itself"; (06:28, his example) "Plagiolepis mu01 was idenified now as a different species, I see now that name is still on the list and needs to be removed: but also if Plagiolepis mu01 was then described as a valid species then it should also be taken off the list"; (11:53, two single entries) "both of these should be removed"
  (13:53, on the names the dry run listed) "the morpho species look real: so if they were in antweb at one point what happened to him?"; (14:01, on morphospecies whose specimens are red-flagged for a genus outside its native bioregion and that the old-genus rules cannot decide) "if that is the case, then they would need to be removed until somone looks at the specimen"
- **Reason:** a described species has a published identity outside AntWeb; a morphospecies code means something only through the specimens that carry it, and AntWeb never updated lists when those specimens were identified or the species described. No history of determinations is needed: today's specimens decide. Counted on production 1 Jan 2027: 1,145 curator's entries of morphospecies on country lists, 110 of them with no specimen recorded from the country; 97 of the 110 are on four island or region places whose specimens are recorded under other countries (Borneo 74, Micronesia 12, Barrow Island 10, Macaronesia 1). A dry run of the rule on production the same day (13:50) listed 131 rows (114 on countries, 17 on states): 86 on Borneo and Micronesia, where the names' specimens are under Malaysia (Sabah, Sarawak) and Palau; 14 names in Australia and the Philippines whose specimens there are all red-flagged for a genus outside its native bioregion (old Sphinctomyrmex, Cerapachys, Paratrechina, Gnamptogenys; with their state rows); and 14 names with no specimen from the country at all (Costa Rica 5, Papua New Guinea 4, Kenya, the Philippines, South Africa, Spain and the United States 1 each). 110 of the 117 names were recognized only through an entry that would go.
- **Status:** current (D-759 and D-754 stand; changes D-SYS-1 for morphospecies).
- **Applied:** `home.MorphoLocalSpecimen` (the daily step, called in `GeolocaleTaxonDb.generateGeolocaleTaxaFromSpecimens`; table morphospecies_recognized, read by `ListView.vettedCondition`); `MorphoLocalSpecimenDbTest`; db/upgrade/9.6.0/2027-01-01-morphospecies-recognized.sql. The two single entries were removed on production on 1 Jan 2027 11:59 after a backup (a valid species with no specimen in AntWeb on the list of a United States state and, passed up, of the United States, a mix-up of that state with the country of the same name; a curator's entry of a valid species on an island of the Comoros that Brian had already taken off the country). Recorded in: chat of 2027-01-01

### D-768 · 2027-01-01 09:25 · uploads

- **Decision:** On the staging server the copies of uploaded files are kept 7 days (before: 14), and this includes staging's own copies of the AntCat files. The archive of AntCat files that is protected from routine cleanup and kept for good (D-636) is the one on production. A leftover folder of test files of an AntCat change that is live may be deleted from staging; two other folders stay until it is known what they are for (one of them is the boundary cache of the place tools, for the Georeferencing chat to say).
- **Brian's words:** "yes" to the question: "May I tell the health-check chat yes to deleting /root/pr1657 and to 7 days for staging's upload copies including its AntCat file copies, and no for now to /root/tonight and the shapes folder?"
- **Reason:** the monthly server check of 1 Jan 2027 found the staging disk 79% full; staging's copies repeat what production archives.
- **Status:** current
- **Applied:** answered on the coordination board, 2027-01-01 09:27; the change of the cleanup's days is not built yet

### D-769 · 2027-01-01 14:10 · names

- **Decision:** The proposed old-genus rule "Ravavy in Indomalaya to Tapinoma" is rejected: the nine CAS specimens of Ravavy th01 and Ravavy np01 stay in Ravavy and are never moved by the daily update. The Bioregion Map Manager already has Indomalaya for Ravavy, so the specimens carry no red flag and nothing is changed there.
- **Brian's words:** "Ravavy in Indomalaya to Tapinoma (9 CAS specimens): these are good records and true"; to "Shall I click Reject on the Ravavy in Indomalaya proposal?": "yes reject"
- **Reason:** the rule was proposed because AntCat moved the one Indomalayan species it had in Ravavy (Ravavy indicus) to Tapinoma; the morphospecies are Ravavy.
- **Status:** current
- **Applied:** rejected on production on the Old genus concepts page, 2027-01-01 14:11; recorded in: chat of 2027-01-01

### D-770 · 2027-01-01 17:34 · design

- **Decision:** On the species list of a search the column header "Type specimen records" stands on two lines. The words stay as they are (the column counts type specimen records of the search, not type specimens of the species); the column is narrower and the place columns gain the room.
- **Brian's words:** (14:40) "\"Type specimen records\" change it to just \"Type specimens\""; after the reason the words stay, (15:23) "How can we make it look better, we need to shorten the column width: maybe two rows of texts for the header?"; (15:37) "I am not convinced the two lines will work; it could throw off he whole table: so I am not sure: do a before and after to check"; after the two pictures, (17:34) "also fine for the two line column header for types"
- **Reason:** measured on the Comoros and Mayotte list on production: the column goes from 158 to 111 px and the table from 669 to 622 px; the header row grows from 24 to 40 px; no other column or row changes.
- **Status:** current
- **Applied:** `web/search/advancedSearchResultsByTaxon-body.jsp` (th.tt_two); `tests/unit/test_type_records_header_two_lines.py`; class 1; recorded in: chat of 2027-01-01

### D-771 · 2027-01-01 18:16 · uploads

- **Decision:** Distribution outliers, how the list is worked. (1) The list of possible outliers and the yellow marks on maps start with the extreme records: the shown limit is 5,000 km (it was 1,000 km); when those records are addressed and understood it goes to 4,000 km, and so on down (the plan of D-467). (2) A species on the Introduced ants list (project introducedants) is left out of the check everywhere; until now only a country where the species was marked introduced was left out. (3) A species' only specimen of a bioregion stays listed whatever the distance. (4) An answer stays one answer for a species at a place (D-467); a button for one answer for a species in a whole country, and a link from a map's yellow mark to the form for a logged-in curator, are to be built.
- **Brian's words:** (18:08) "I think our system of flagging yellow records is capturing too many records: can we start with only the extreme outliers - I thought that was the plan: we need to ignore introduced species from the check"; (18:16) "lets start with 5,000 and when those are addressed and understood we can then move it to 4,000"; "I agree: a species on the Introduced ants list is left out of the check everywhere"; on the only specimen of a bioregion: "keep these in the list ... those could be interesting"; (17:51) "now that I see the yellow circles everywhere there has to be a quick way to go to the form to see they are fine"
- **Reason:** counted on production on 1 Jan 2027: at 1,000 km the list had 5,397 open places with 8,443 specimens, led by widespread species with scattered records (Formica sanguinea 72 places, Lasius flavus 61, Leptothorax muscorum 44, Tetramorium immigrans 36); at 5,000 km 493 places, plus 74 only-in-bioregion rows. Lepisiota capensis, established in Madagascar, was listed at 18 places. The known cost: a wrong identification of a tramp species far from anywhere is no longer listed.
- **Status:** current (extends D-467 and D-718)
- **Applied:** `OutlierDb.NOT_ON_THE_INTRODUCED_LIST` in `OutlierDb.SPECIMENS_SQL`, `OutlierDbTest`; definition D-OTH-1. On production on 2027-01-01 under Brian's login: the shown limit set to 5,000 km (567 open places, 909 specimens); the 18 open places of Lepisiota capensis answered "Correct record" ("its and invasive ant: mark it correct for Madagascar and anywhere in Africa"); Lepisiota capensis (native Afrotropical), Tetramorium immigrans (native Palearctic) and Anochetus graeffei (native Indomalaya, Australasia, Oceania) added to the Introduced ants list, which had 259 species ("add these two to the introduced list"; "also add Anochetus graeffei: bu not the others"). Cardiocondyla nuda was not added: its records outside Australasia and the Pacific are most likely misidentifications (Seifert 2003, 2008; Seifert, Okita and Heinze 2017). Class 2; recorded in: chat of 2027-01-01. Built on 2027-01-02: the link "Review" in the pop-up of a map's yellow mark, for a logged-in curator (`web/maps/sdk/drawMap.js`, `OutlierReviewDb.speciesOfCode`); with the species filter set, the button "Correct record for all N open places in <country>" (`OutlierReviewDb.answerCountry`: each place gets its own answer, a curator only where the curator's group has a listed specimen; only "correct"); a subspecies of a listed species is left out with it (review of the first pull request)

### D-772 · 2027-01-01 07:12 · search

- **Decision:** A search for two or more pasted specimen codes lists its specimens in the order the codes were pasted, until the visitor chooses a sort: on the Specimens list, over its pages, and in both downloads. The Sort by box then says "Pasted order". A search without pasted codes keeps its order (taxon name, then code). The classic form no longer sends a sort that nobody chose.
- **Brian's words:** (07:12) "yes do this: Pasted-code order on search results"
- **Reason:** a curator who pastes a list of codes from a spreadsheet or a loan list compares the result with that list line by line; sorted by taxon name the two no longer line up.
- **Status:** current
- **Applied:** `AdvancedSearch.pageOrder`, `SearchPaging.listSort`, `web/specimenReport.jsp`; tests `RedFlagDefaultDbTest`, `SearchPagingReshowTest`, `tests/e2e/test_search_code_lists.py`; class 2

### D-773 · 2027-01-01 17:59 · uploads

- **Decision:** The daily update has a step "Coordinates check". It lists the specimens of the California Academy of Sciences (upload group 1) that were collected in this calendar year or the five before it and have no latitude or no longitude, by collection code, with the locality code, the number of specimens and one specimen code. While there is one the step is yellow on the Daily update page; an email goes to the administrators when the list names a collection the last email did not. The correction is made in TaxonWorks and arrives with the next nightly upload. Older specimens are left out of the warning: museum material from before GPS often has no coordinates, and a list of thousands would hide the new ones. "No coordinates" is the maps' rule (D-NUM-11): a missing value or an exact 0 in either of the two. A specimen without a collecting date is not listed. Which collections the last email named is kept in memory only, so after a restart of the site a list that still stands is emailed once more. The five years are Claude's choice under "resolve the remaining details" (D-746); Brian can change the number.
- **Brian's words:** (17:52) "all my specimens have to have lat long"; (17:59) "the point is I record coordinates: so that means it would be good to get a warning for any record that doesn't"; (17:51) "I just found out the someone is entering data without Lat long: I think there are 16 specimen"
- **Reason:** 16 CAS specimens of four collections of 2022 to 2024 (BLF44366, BLF43661, BLF43303, BLF44805) had reached AntWeb without coordinates and nothing said so; they were found by chance on a search. They are on no map, and the place and distribution checks cannot read them.
- **Status:** current
- **Applied:** `CoordinatesCheck` (step `coordinatesCheck` of `DailyUpdate.STEPS`, started in `Scheduler` after the box check); tests `CoordinatesCheckDbTest`, `DailyUpdateTest`; docs/runbook.md; class 2 (a new line on an administrators' page and an email to administrators; read-only)

## Older answers carried over from the definitions file (S-1 to S-16)

These rows were the "Superseded" section of [definitions.md](definitions.md) until 2026-12-23. They stay here so nobody brings an older answer back. "Now" names the definition that holds today.

| # | Older (date) | Replaced by (date) | Now |
|---|---|---|---|
| S-1 | 2026-10-21, Q2: morphospecies and indet names count as species ("yes but we should indicate when it does"); five statuses counted | 2026-10-28, counting rules | D-SP-1: valid names and morphospecies only; indet names never |
| S-2 | 2026-10-21, Q1: "maybe we should split it always: how many species and how many subspecies" | 2026-11-06 (home page counts species only) and 2026-11-11 (place lines "Valid species / subspecies", "Species / subspecies / morphospecies") | D-NAM-6 |
| S-3 | 2026-10-27, B67: a curated project counts its subfamily rows of every status | 2026-10-30 | D-NAM-9: valid subfamilies only, curated projects too |
| S-4 | 2026-10-27, B70: Endemic counts flagged names of any counted status | 2026-10-28 | D-END-1: valid names only (Introduced keeps the counted statuses) |
| S-5 | 2026-10-21, Q10: a specimen with an adm1 and no country counts for the state ("yes, but that is a data problem we need to fix") | 2026-11-09, B26 fixed | D-SPM-1: an adm1 takes the specimens with its country and its name; the others are reported to the curator |
| S-6 | 2026-11-25: the United Kingdom's counties and districts are its adm1s; 2026-12-05 (same day, earlier): Wales and Northern Ireland as other names of the country | 2026-12-05 and 2026-12-06 | D-PL-2: the four nations are the adm1s, counties are adm2; GADM level 1 decides the level |
| S-7 | 2026-11-10: an island filed under a country is part of it (Hawaii under United States) | 2026-11-11 | D-PL-3 |
| S-8 | 2026-10-29: every counted status on every list; 2026-10-30: status choice of four (Valid species, Valid species + morphospecies, All names, Fossil species) and the "Names from" selector | 2026-11-02 | D-LST-1: the four views |
| S-9 | 2026-10-20, place page statistics specification: "Images: Total images associated with specimens from this country, including ant and specimen-label images", with "Ant images" and "Label images" as subcategories of Images (display order line 4); Q6 text of 2026-10-21: image counts "keep counting every file, labels included, as labelled" | 2026-10-27 (Brian Fisher changed it), restated 2026-12-23 | D-IMG-1 to D-IMG-3: "Images" means images of the ant only; every file is "Image files"; label images are never counted under Images. Do not copy the old line |
| S-10 | 2026-10-22: the images view's list "with no image from this place" | 2026-10-27 (option A, pictures from anywhere) | D-IMG-6, D-IMG-7: "with no image in AntWeb" |
| S-11 | 2026-11-09: CAS place fixes are made in TaxonWorks first | 2026-11-10 | D-PL-2: coordinates decide and AntWeb fills the adm1 itself; the corrected data then goes to TaxonWorks |
| S-12 | 2026-12-22 (first): View images' "One per species" is not offered for a pasted list of codes | 2026-12-23 | a pasted list has the Show switch too, and still opens with All specimens (D-IMG-8) |
| S-13 | 2026-10-20, display order: "Species / subspecies", then "Valid species / subspecies"; "Species / subspecies" = all names on the list "including valid names, morphospecies, and unidentified taxa" | 2026-10-28 (unidentified taxa are not species), 2026-11-04 and 2026-11-11 (valid first; the second line is the Curated view) | D-SP-1, D-SP-3; the wide count lives on in All specimen names only (in the search's count lines until 2026-12-23: S-16) |
| S-14 | 2026-10-28: the Images column of a genus row is "N Images", every image of the genus anywhere in AntWeb; 2026-11-02 (afternoon): the column "Other specimens" | 2026-11-02 (18:40 and 19:44) | D-LST-2: "N species imaged"; D-LST-9: Not curated |
| S-15 | 2026-10-20: Endemic is "named species and subspecies ... Excludes morphospecies and fossils" (unrecognized names counted) | 2026-10-28 and 2026-11-12 | D-END-1: valid names only, AntCat names too |
| S-16 | 2026-10-20, count line of a search: "Species / subspecies" = all names "including valid names, morphospecies, and unidentified taxa"; as worded 2026-12-22: "27 species (10 named, 16 morphospecies, 1 not identified)", "(indet)" names counted among the species of a search and among its "N with images" | 2026-12-23 (12:38): the general rule of taxonomic counts, site-wide ("This supersedes my 20 October count line. My 28 October rule applies across AntWeb.") | D-NUM-5, D-LST-8: "(indet)" is never a species, in a search either; its specimens are said apart ("50 specimens identified only to genus (4 imaged): show them") and listed as Unidentified material |
