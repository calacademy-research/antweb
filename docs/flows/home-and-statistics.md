# Home page and statistics page

Read from the code on master at commit e81a8945 (2026-10-22). Paths are relative to the repo root; Java classes are under `src/org/calacademy/antweb/`. Traffic: production Tomcat log, 2026-10-11 to 2026-10-18 (8 days): `/` 2,615, `index.do` 109, `statsPage.do` 18.

## In plain words

**The home page** (`/`, old address `index.do`) has: the header (search boxes, menus, version), a background photo of a specimen with links to it and its species (twelve favorites of the curators, one a day in turn: `antweb.jquery.js`, files in `web/image/home/`; since 2026-12-27 the page fills the window and the text keeps a column of 1,000 px, D-722), the **Current Statistics** box (valid species and subspecies, specimen records, species and subspecies imaged, specimens imaged, total specimen images; "More" opens the statistics page), the mission text (two sentences and a link to About AntWeb), **Recent Images** and **Recent Edits** ("More" opens the recent images search), a slideshow of the subfamilies, and under it one band of three columns (since 2026-12-23): **Contribute** (the button How to participate, to documentation.do), **Community** (specimen contributors, curators, photographers, staff) and **More** (World Ant Collections, Ant Course). The band has its own solid dark background at every width, is one column at 768 px and below, and touches the footer. Until 2026-12-23 the lower section was four blocks (AntWeb Community, "Meet the rest of the team!", Ant Course, World Ant Collections with its six museums) with 180 words and 18 links; Museums is in the menu and the footer, and the six collections (Basel, Berlin, Copenhagen, Geneva, Genoa, Oxford) are listed on worldants.do. All of this text is written in `web/index-body.jsp`; none of it is stored in the database.

The home page itself does no database work. Its changing parts are files written by other code and pasted in by `FileUtil.getContent()`:

| Part | File (under the web root) | Written by | When |
|---|---|---|---|
| AntWeb in numbers (until 2026-11-06 Current Statistics) | `web/genInc/statistics.jsp` | `home.StatisticsDb.populateStatistics()` | after each specimen upload (`UploadAction.runStatistics`) and in nightly set 4 |
| Recent Images | `web/genInc/recentImages_gen_inc.html` | `imageUploader.ImageUploaderAction.writeRecentImages()` | after an image upload saves images (`ImageUploadBatchAction`), at start-up (`AntwebMgr.genRecentContent`), `utilData.do?action=genRecentContent` (Technical page) |
| Recent Edits | `web/genInc/recentDescEdits.html` | `util.AntwebFunctions.genRecentDescEdits()` (the last manual page-text edits) | after each page-text save (`DescriptionAction`), at start-up, `genRecentContent` |
| Slideshow, background | `common/slideshow_homepage.jsp`, the page's script | static |

**The statistics page** (`statsPage.do`, "Antweb Statistics") shows: Current Statistics (the same five numbers, from memory: `TaxonMgr.getValidSpeciesCount()` and the latest `statistics` row in `AntwebMgr`; under the specimen records, the number of collaborating institutions = the museums of the Museums list, `MuseumMgr.getMuseumCount()`, linked to museums.do, since 2026-10-27, was the fixed text "21"), Global Data (valid extant and fossil subfamilies, genera, species, subspecies), Images (per specimen status: total, worker, male, queen, other), Imaged Species (per taxon status), Bioregion Data and Museum Data (valid extant and fossil). These tables are live queries on every request. The table rows link to plain name lists (`taxaList.do?rank=...&project=...`).

## URLs

| URL | What it shows |
|---|---|
| `/`, `index.do` | Home page (`index.jsp` + `index-body.jsp`, title "AntWeb") |
| `statsPage.do` | Statistics page (`util/statsPage.jsp` + `statsPage-body.jsp`, title "Antweb Statistics") |
| `taxaList.do?rank=subfamily&status=valid&project=allantwebants` (`bioregionName=`, `museumCode=`, `geolocaleName=`, `extant=0|1`, `imaged=0|1`) | Plain list of names (`util/list.jsp`) |
| `recentSearchResults.do?searchMethod=recentImageSearch&daysAgo=30` | Recent images ([search.md](search.md)) |

## Code path

- Home: `struts-config.xml` maps `/` and `/index` straight to `index.jsp` (no Action). `index-body.jsp` includes `genInc/statistics.jsp`, `genInc/recentImages_gen_inc.html`, `genInc/recentDescEdits.html` through `FileUtil.getContent()`, and `common/slideshow_homepage.jsp`.
- Statistics: `StatsPageAction.execute()`: `ImageDb.getImageStats()`, `ImageDb.getImageTaxonStats()`, `StatisticsDb.getExtantData()`, `getFossilData()`, `getBioregionData()`, `getExtantMuseumData()`, `getFossilMuseumData()`; the Current Statistics numbers come from `TaxonMgr` and `AntwebMgr` (memory).
- `TaxaListAction.execute()`: one `select taxon_name from taxon` with the rank, status, fossil and image conditions and the place's list (`proj_taxon`, `bioregion_taxon`, `museum_taxon`, `geolocale_taxon`), bound parameters.

## Tables read

Home: none at request time ([`statistics`](../data-model.md#statistics), [`image`](../data-model.md#image), [`description_edit`](../data-model.md#description_edit) when the files are written). Statistics page: [`taxon`](../data-model.md#taxon), [`image`](../data-model.md#image), [`specimen`](../data-model.md#specimen), [`bioregion_taxon`](../data-model.md#bioregion_taxon), [`museum_taxon`](../data-model.md#museum_taxon), [`statistics`](../data-model.md#statistics) (at start-up).

## Numbers shown

[numbers.md](../numbers.md) #1 to #5 and #122 (home page), #6 to #19 and #123 (statistics page).

Since 2026-11-06 (Brian Fisher, release 9.3.0) the home page box is "AntWeb in numbers" (`StatisticsDb.homeBoxHtml`):
specimen records; valid living ant species (AntCat, species only, + fossil species apart); species with specimens in
AntWeb and species imaged, each with its share of the valid living species; images of ants of N specimens (+ label
images). It separates global diversity (AntCat) from AntWeb's coverage. statsPage.do adds the subspecies, morphospecies
and imaged fossils. The numbers are columns of the statistics row (`StatisticsDb.HOME_COLUMNS`, added to older tables
by `ensureHomeColumns`), recounted every morning by the count check (`inv:home`).

## Known issues

[public-pages-findings.md](public-pages-findings.md) F14 (the statistics page's live queries run on every request).

## Tests

| Test | What it pins |
|---|---|
| `tests/e2e/test_home_and_stats.py::test_home_page_sections` | title, the five statistics written into the page, the link to statsPage.do, Recent activity, the band's three columns and their links |
| `tests/unit/test_home_page_band.py` | the band's headings, words, links and styles; the mission's two sentences; no space above the footer on the home page |
| `test_browser.py::test_home_page_band_at_1280px`, `_at_768px`, `_at_390px` | three equal columns side by side under 220 px tall; one column on a tablet and a phone, links 44 px tall; the band touches the footer |
| `test_home_and_stats.py::test_old_home_address` | index.do |
| `test_home_and_stats.py::test_statistics_page_sections`, `test_taxa_list_of_a_project` | the six sections of statsPage.do and its valid species number; taxaList.do |
| `test_home_page_links.py` | every link on the home page |
| `test_numbers_pages.py`, count invariants `inv:home` | the numbers (numbers.md #1 to #12) |
| `test_world_ant_collections.py` | the World Ant Collections pages and photos |
| `test_header_version.py`, `test_browser.py` | the header, JavaScript, phone width |

**Images (2026-10-27, Brian Fisher).** "Images" means images of the ant on both pages: "N total specimen images + N
labels" (label images apart; StatisticsDb.TOTAL_IMAGES_SQL, LABEL_IMAGES_SQL; the stored number follows the rule after
the next nightly run), the statsPage Images table counts images of the ant by status and caste with a Label images
column, and Imaged Species counts names with an image of the ant. Definitions: docs/numbers.md section 1.

**Red-flagged specimens (2026-11-09, Brian Fisher).** No image or imaged number of either page counts the images of a
red-flagged specimen ("still a specimen and still imaged, but for counting images exclude them everywhere"):
species imaged, images of ants, imaged specimens, label images, the statsPage Images table and Imaged Species
(`StatisticsDb.NOT_RED_FLAGGED_IMAGE`, `SpecimenDb.notRedFlagged`). Both pages say so next to the numbers. The stored
numbers follow the rule after the next nightly run (pending until then). docs/numbers.md section 5.
