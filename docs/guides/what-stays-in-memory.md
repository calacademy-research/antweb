# What stays in memory between two pages

Written after production stopped answering three times on 24 and 25 December 2026. Every page view of a robot is a new
visit, and every visit kept its map (up to 5,000 specimens) for half an hour. No single page was wrong, so neither the
tests nor the reviews, which look at pages and at changes, could see it. This list answers one question for everything
the application keeps after a page has been sent: **how much can it become, and what stops it growing?**

Add a line here when a change keeps something new. Rule: nothing kept for a visitor who is not logged in may grow with
the size of a taxon or of a place, and nothing kept for the whole site may be keyed by what a visitor types, unless it
has a limit.

## Kept with a visit (session)

| What | Set by | How large | What limits it |
|---|---|---|---|
| `taxon` | taxon pages, big map, big picture | one taxon with its children's names and countries; until 25 Dec also its map, up to 5,000 specimens | the map is dropped when the page has been sent (`VisitMemory`); a visit of one page is kept 5 minutes, not 30 |
| `map` | big map, map of results, locality, collection | up to 5,000 specimens | dropped when the page has been sent (`VisitMemory`) |
| `showTaxon`, `mykids` | comparison and map comparison pages | a taxon and its children, each with a map | the same objects as `taxon`; the children's maps stay: at most 200 children for a visitor. **Read by no page: to be removed** |
| `collection`, `advancedSearchResults` (collection page) | collection page | the specimens of one collection | one collection; needed by its Compare and Map buttons |
| `searchResults`, `advancedSearchResults`, `fullAdvancedSearchResults`, `taxonList`, `taxaToCompare`, `chosenList` | search, compare, map and field guide of results | the rows shown; `full...` holds the whole list | the visitor's row limits; a logged-in user may load a very large list. **To be measured after the second search batch** |
| `theImage`, `theImageTaxon`, `specimen` | big picture, big map | one image, one specimen | one object each |
| `museumMap` | specimen upload | a count per museum | curators only |
| `thisLogin`, `antwebGroups`, `thisGroup`, `validationReport`, `speciesListToolProps`, `orphanedImages` and one-line notices | curator and administrator pages | small lists | login needed |

## Kept for the whole site (static)

| What | Keyed by | What limits it |
|---|---|---|
| Lists of taxa, places, museums, projects, groups, logins, bioregions, artists, uploads, common names, old names, suggestions (`TaxonMgr`, `GeolocaleMgr`, `MuseumMgr`, `ProjectMgr`, `GroupMgr`, `LoginMgr`, `BioregionMgr`, `ArtistMgr`, `UploadMgr`, `CommonNames`, `FieldValues`, `AllAntwebMgr`, `TaxonPropMgr`) | the data | replaced as a whole, not added to |
| `MapMgr.s_maps` | taxon name | switched off (nothing is put in) |
| `BadActorMgr`, `Feedback.s_recent`, `PasswordResetMgr.s_ipRequests` | visitor's address | emptied or trimmed at 10,000 (or the class's own limit) |
| `UserAgentTracker.requestLinkList` | each request | `MAX_QUEUE_SIZE` |
| `PageTracker.trackerMap`, `DBUtil.s_stmtTimeMap`, `DBUtil.s_queryStatsMap`, `ImageUtil.notTifList` | request, query, image | switched off or without a caller |
| `DBUtil.connectionRequestMap` | open database connection | removed when it is given back; as many as the pools have |
| `Map.displayMapHash`, `ProfileCounter`, `Profiler`, `A.s_logiSet`, `AntwebUtil.countHash`, `PlaceTotals.s_columnLength`, `Asset.CACHE` | fixed names in the code | the number of those names |
| `OverviewAction.museumCountries`, `LoginMgr.imageUploadCounts`, `PasswordResetMgr.s_versions` | museum, group, login that exist | their number |
| `Upload.s_reportExists`, `Emailer` counts, `BusyStatus`, `ImageUploadGate`, `CountCheckJob.s_reports` | uploads, emails and jobs since the start | small entries, some dozens a day |

## How it is watched

- `MemoryWatch` looks every 5 minutes, writes one line an hour to `memory.log` and emails before the memory is full, with
  the list of what fills it (runbook, "Memory warning").
- `tests/e2e/test_memory_after_visits.py`, in every full run on staging: 280 separate visits, then counts the maps and
  specimens left in memory.
