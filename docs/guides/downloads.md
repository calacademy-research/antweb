# Specimen downloads and search results: what can be downloaded

AntWeb does not offer free bulk downloads of specimen data (Brian Fisher, 2026-10-21). Downloads from the web pages are for one genus or species, or for one search, and hold at most 5,000 records. Larger data sets will come only through the API with registered tokens (planned for the coming weeks). Until then, people who need more write to antweb@antweb.org.

## Every download of specimen records needs a login

Brian Fisher, 23 Dec 2026: "Downloads need a login again. My 'only if it is costly' of 21 Dec was about server load, not about giving away data. Every download of specimen records, from search results and from taxon pages, requires a login: 5,000 limit for logged-in users, none for administrators. A visitor who clicks Download gets the login page with one sentence saying why, then returns to the same page. Field guides, maps and Compare images stay open to visitors." (For one day, 2026-12-22, the two downloads were open to visitors.)

- **The rule, in one place:** `DownloadLimits.capFor(hasAccount, isAdmin)`: a visitor is refused, a logged-in user gets at most 5,000 records (`MAX_RECORDS`), an administrator all. Who has an account: `DownloadLogin.hasAccount` (a login with an id).
- **Accounts are free and made on the log-in page:** a user name, a password and the "Create Account" button of `login.do` (`LoginAction.createAccount`, with the Cloudflare Turnstile check when it is enabled). The page says so: "An AntWeb account is free: enter a user name and a password above and press Create Account." The "Browse" button of that page, which gave a login without an account ("Anonymous") that passed every "is logged in" check, is gone (Brian Fisher, 23 Dec 2026): a request that still posts its value gets the log-in page; a session that still holds such a login is a visitor's at its next request (`LoginMgr.getAccessLogin`, `LoginMgr.sessionLogin`), and none can be put in a session (`LoginMgr.setAccessLogin`).
- **A visitor's request** for a download address is answered with a redirect to the log-in page, `login.do?why=download&target=<page>`: no file, no rows, no message of the download. The page says: "Please log in to download specimen records. An AntWeb account is free." (`DownloadLogin.SENTENCE`, shown by `login-body.jsp` for `why=download`; kept through a wrong password).
- **After the login** the person is on the page they were on: the result view or taxon page (the request's Referer when it is a page of this site), else the list of the same search or the page of the taxon. Never a download address, never another site (`Check.relativeTarget`; `LoginAction` checks the target again).
- **The Download controls stay visible** to a visitor. On a result view the button is the same link, its title "The specimen records of this search as a tab-delimited file. You need to log in first; it is free."; on a taxon page it is a link to the log-in page that returns to that page (`#download_data_login`, title "A tab-delimited file of the specimens of this taxon. You need to log in first; it is free."), and the page has no download box.
- **Open to visitors as before:** field guides, maps, Compare images, View images, the species list and its "Download this table" (names with counts, no specimen records).

## What a logged-in user can download

| Where | What you get | Limits |
|---|---|---|
| **Download** on a genus, species or subspecies page (`getSpecimenList.do`) | A tab-delimited file of the specimens of that taxon. On a place page, only the specimens collected in that place. | Login needed (a visitor: the log-in page, above). Genus, species or subspecies only: a family or subfamily gets the message "Downloads are available for a genus or species. For larger data sets, contact antweb@antweb.org about API access." At most 5,000 records; with more, the file has the first 5,000 (by specimen code) and the box says "This download is limited to 5,000 records (N match). ..." Admins: no cap. When the taxon has more specimens in the page's place than the file holds, the Download tool (its tooltip) and the box say so before the file is made: "This taxon has 66,393 specimens; the download gives the first 5,000. For larger data sets, contact antweb@antweb.org about API access." (`VisitorLimits.downloadNote`, from the number the page already has). |
| **Download** on the result views of a search (`advancedSearch.do?...&output=download`) | A tab-delimited file of the specimen records of that search, in the order of the list, sent as the answer of the link. | Login needed (a visitor: the log-in page, above). At most 5,000 records; a view that knows the number says "Download gives the first 5,000 of N specimen records. ..." Admins: no cap. |
| **Download this table** on the species list of a search (`...&resultRank=species&output=download`) | The table of the list: one row per species (genus, subfamily) with its counts. No specimen records. | Open to every visitor. |
| The old Download Data box (`getSearchList.do`; no page links to it since 2026-12-21) | A tab-delimited file of the specimens the last search of the session found. | Login needed (a visitor: the log-in page). At most 5,000 records. Admins: no cap. |
| Advanced search results page (`advancedSearch.do`) | 200 specimens a page, "Showing 1–200 of 141,728", with Previous and Next. | The old "See all" link (10,000 records on one page) is gone. |

## The generated files: who fetches them, and their cleanup

The taxon download and the old box write a file and link it by address: `web/data/specimenData/<yyyyMMdd-HHmmss>-<login id>-<place>-<taxon>-<32 random hex>.txt` and `web/data/search/<date time>-<login id>-<32 random hex>search.txt`. (The Download of a search's result views writes no file: it is sent as the answer.) Every file of the taxon download is written as `tmp-<random>-<name>.txt` and moved to its name when complete, so no request serves half a file.

- **A file is fetched only by the login that made it, or by an administrator** (Brian Fisher, 23 Dec 2026). `util.DownloadFileFilter` is mapped in `WEB-INF/web.xml` to `/web/data/specimenData/*` and `/web/data/search/*`: every request for anything in the two folders passes it before Tomcat serves the file (Caddy serves no file itself). The maker is the login id in the file's name (`DownloadFiles.makerOf`). A visitor gets a redirect to the log-in page of a download (the sentence above; back to the page the link was on); another logged-in user gets HTTP 403 with the line "This download file was made by another login. Please make the download again from the page."; a visitor's or half-written file is refused the same way (administrators excepted). A `.txt` of `specimenData` that no login made (a cached page `<place>-<taxon>.txt`, not personal; no code writes one today, `AntwebCacheMgr.CACHING_OFF`) is served to any logged-in user, never to a visitor. Served files carry `Cache-Control: private, no-store`. The links on the pages are unchanged.
- **Cleanup** (`DownloadFiles.cleanUp`; `DownloadFiles.deletes` is the rule): as the two folders were always cleaned, every `.txt` of `specimenData` (generated files and cached pages alike) and every `...search.txt` of `search` once older than a day; new, every file a visitor's download left, whatever its age (`<yyyyMMdd>-visitor-<place>-<taxon>.txt`, written on 22 and 23 Dec 2026 while the taxon download was open, and their `tmp-...` forms). It runs when the application starts (`AppContextListener`), at each download that writes a file, and every night at 21:00 by the same patterns (`bin/clearDisk.py`, `cleanDownloadFiles`). Only in these two folders: subfolders, links, other file types and everything else under `web/data` stay.

## Which specimens a place download holds

The same specimens the place's numbers count (`SpecimenDb.getDownloadFromWhere`):

- country: `specimen.country`; island: `specimen.island_country`; adm1: `specimen.adm1`. An island that is its own
  country (Hawaii, Galapagos Islands) is not in its political parent's download (2026-11-11: its specimens are stored
  under the island's name; flows/places.md);
- region and subregion: the specimens of their countries (`Geolocale.getSpecimenPlaceJoin`);
- museum: the museum's own specimens (`specimen.museum`); bioregion: `specimen.bioregion`;
- project: the specimens of the names on the project's list (`proj_taxon`); allantwebants: all specimens.

Before 2026-10-21 every place used its taxon list only, so a country file held every specimen, worldwide, of the names on the country's list (Reunion, family Formicidae: 35,851 specimens, 1,778 of them collected in Reunion).

## The paged search list

`SearchAction.doPagedSpecimenSearch` runs a `COUNT(*)` for the total and one query per page (`AdvancedSearch.countPaged`, `getPage`: `ORDER BY ... LIMIT 200 OFFSET n`). The sort (`sortBy`, `sortOrder`) goes into the `ORDER BY` (`SearchPaging.orderBy`, a fixed list of columns, specimen code last), so it applies before paging. "Images only" and "Types only" are SQL conditions there.

The session's `advancedSearchResults` holds the current page only, so **Map Results**, **Compare Images** and **Create Field Guide** on that page work on the specimens of that page (they use checkbox numbers within it). The search itself is kept in the session (`advancedSearchPaging`) so that Download Data can read it again, up to 5,000 records.

Searches by taxon (results by species, genus or subfamily) and the map outputs still read up to 50,000 specimens (admins: no limit) as before; their lists are shown 200 at a time.

## Crawlers

Links that run a specimen search ("List all specimens collected in ...", museum type lists, group and locality links) carry `rel="nofollow"`, and `robots.txt` disallows `/advancedSearch.do`, `/getSpecimenList.do`, `/getSearchList.do` and `/speciesListDownload.do`.

## What is still open

- The API is not covered by the login rule of 23 Dec 2026 and knows no AntWeb login. What it gives depends on the server's settings (`api/v3.1/api.py`, `docs/flows/api.md`): with `v4Open=true`, `/v4/` serves specimen records to anyone with a free registered API key, a data request without a key gets 401 with where to register (since 23 Dec 2026; `v4KeyRequired=false` would bring back the small no-key level) and `/v3.1/` has ended (410); without it, `/v4/` answers administrators' keys only and `/v3.1/` data routes answer 503 unless the request carries `up=1`, then without a key, `maxLimit` records a request (default 500) with `offset`.
- `speciesListDownload.do` gives the species list of a place (names, not specimen records), to logged-in users, and is not capped.
- Files written before 2026-10-21 under `web/data/specimenData/` stay until the next download there removes files older than a day.

Code: `util/DownloadLimits.java`, `util/DownloadLogin.java`, `util/DownloadFiles.java`, `util/DownloadFileFilter.java`, `bin/clearDisk.py`, `util/SpecimenListAction.java`, `search/SearchListAction.java`, `search/SearchPaging.java`, `search/SearchAction.java`, `search/AdvancedSearch.java`, `web/search/advancedSearchResults-body.jsp`, `web/search/searchPager.jsp`. Tests: `test/.../util/DownloadGuardsTest.java`, `test/.../home/DownloadGuardsDbTest.java`, `test/.../util/DownloadLoginTest.java`, `test/.../util/DownloadFilesTest.java`, `test/.../util/TaxonDownloadTest.java`, `tests/unit/test_download_guards.py`, `tests/unit/test_downloads_need_login.py`, `tests/e2e/test_download_guards.py`, `tests/e2e/test_downloads_need_login.py`, `tests/e2e/test_browser_clicks.py`.
