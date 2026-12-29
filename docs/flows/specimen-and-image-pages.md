# Specimen and image pages: specimen.do, specimenImages.do, bigPicture.do, locality.do, collection.do

Read from the code on master at commit e81a8945 (2026-10-22). Paths are relative to the repo root; Java classes are under `src/org/calacademy/antweb/`. Traffic: production Tomcat log, 2026-10-11 to 2026-10-18 (8 days). The map page `bigMap.do` is in [places.md](places.md).

## In plain words

Every specimen has its own page, reached from the specimen lists of taxon pages, collections, localities and search results, from GBIF and from the persistent identifier (`antweb.org/specimen/CASENT0103190` style links):

- **Specimen page** (`specimen.do`, 49,584 requests in 8 days): the name it is filed under, the **Species Distribution Status** (the value recorded for the specimen, as it is; since 2026-10-27, decided by Brian Fisher, a recorded "Native" in a bioregion outside the genus's native range is no longer shown as "Possibly introduced" but keeps "Native" with a separate note below it), then **Locality Information** (bioregion, country, adm1 and adm2 linked to their place pages, locality name linked to `locality.do`, coordinates, elevation), **Collection Information** (collection code linked to `collection.do`, collector, dates, museum, habitat, method), **Specimen Information** (caste, located at, owned by, determined by and date, type status, medium, notes, Uploaded As, the upload group), the **Name History** (since 2026-10-21: name updates, uploaded vs filed name, previous determinations), the page text curators write, and Images / Map links. Curators and admins see more (upload record, admin information).
- **Specimen images** (`specimenImages.do`, 31,523): every image of the specimen, head, profile, dorsal, label ...; the heading counts images of the ant and label images apart ("5 Images + label", "Label only", "No Images"; Brian Fisher 2026-10-27, docs/numbers.md section 1 Definitions), as do the specimen's page (admin data), the specimen rows of browse.do and the advanced search, and recent images
- **One image** (`bigPicture.do`, 8,435): one image at full size, with the photographer, copyright and licence; administrators see its EXIF data; a curator of the owning group can delete it (POST only). Since 2026-12-21: Previous and Next links over the specimen's images in the order of the thumbnails (head, profile, dorsal, ventral, label, field of number 1, then the further numbers; the left and right arrow keys follow them), the shot name under each thumbnail with the current one marked, "Back to specimen", a line under the image with the photographer and the licence (CC BY 4.0), "Large JPEG" beside "Original file (TIFF, downloads)", alt text on the image, and the upload day without the time (no line when the image has no date). The rules are `ImageShots` (`ImageShotsTest`, `tests/unit/test_image_page.py`). The Images tab (`specimenImages.do`) shows the shot name under each thumbnail. "Cite this page" of the specimen page names the specimen code and taxon and gives the persistent identifier (`Specimen.getCitation()`, `getPersistentUrl()`; `SpecimenCitationTest`).
- **Locality** (`locality.do`, 1,262): one collecting place: name, coordinates, country, and the collection events there ("N collections"). Red-flagged specimens are not counted; a line says how many and shows them (D-NUM-6).
- **Collection** (`collection.do`, 123,310: mostly crawlers): one collection event: the locality, date, method and habitat, and every specimen collected in it, red-flagged ones left out in the same way.

Nothing is cached: each request reads the database.

## URLs

| URL | What it shows |
|---|---|
| `specimen.do?code=casent0103190` (or `?name=`, any case) | Specimen page |
| `specimenImages.do?code=` (or `?name=`) | The specimen's images |
| `bigPicture.do?name=<code>&shot=h&number=1` (or `code=`, or `imageId=`) | One image |
| `locality.do?code=<locality code>` (or `name=`; bots must use the code) | Locality page |
| `collection.do?name=<collection code>` | Collection page |
| `bigpicture.do`, `specimenimages.do` | Lower-case aliases (old links) |

## Code path

- **`SpecimenAction.execute()`** (`specimen.do`, `specimenImages.do`; form `SpecimenForm`): `code` (else `name`) lower-cased; `OverviewMgr.getAndSetOverview()` (the place, as for taxon pages); `specimen.isSpecimen(connection)` (by the code alone; a code typed with spaces, "CASENT 0005966", redirects to the specimen of the code without them); `specimen.init()` and `fullInit()` read the specimen, its images, its group and page text; `saveDescriptionEdit()` / `prepareDescriptionEdit()` (the page-text editor); `new Map(specimenList, connection)` (the specimen's point); `TaxonPropDb.getDefaultFor()` (taxa that use it as default image); `upload.SpecimenNameHistory.html()` (Name History, request attribute `nameHistory`). Forward `success` -> `specimen.jsp` + `specimen-body.jsp` (title "<Genus species> <CODE> - AntWeb") or `specimenImages.jsp` + `specimenImages-body.jsp` (title "<Genus species> <CODE>: Images - AntWeb"); the specimen's map, `bigMap.do?specimen=`, is titled "<Genus species> <CODE>: Map - AntWeb". Since 2026-12-21 the three views print the same title pattern, tabs (Overview, Images, Map, the current one marked) and type status badge from `util.SpecimenShow`; the Overview shows the head, profile, dorsal and label image (lowest number of each) whole, in a row (`SpecimenShow.overviewShots`), and a part (`code-Dnn`) without images links the images of the whole specimen (request attribute `baseCodeWithImages`).
- **`BigPictureAction.execute()`** (form `SpecimenImageForm`; a request with no code, name or imageId answers "Must specify code and shot, or imageId." before any database work; until 2026-10-26 `validate()` sent it to the home page, F21): `ImageDb.getSpecimenImage(imageId)` or `(code, shot, number)`; the delete branch (curator of the image's group or admin, POST only, `ImageDb.deleteImage()`); `new Specimen(code, allantwebants, connection, true)`. JSP `bigPicture.jsp` + `bigPicture-body.jsp` (title "Closeup of the <view> of Specimen <code>"), EXIF for admins (`util/Exif*`).
- **`LocalityAction.execute()`**: `LocalityDb.getLocalityByCode(code)`, else `getLocalityByCodeOrName(name)`; a bot asking by name only is refused; `new Map(locality)` in the session for the map link. JSP `locality.jsp` + `locality-body.jsp` (title "Locality <name> - AntWeb", heading "Locality: <name>"); its collections are a sortable table (`common/sortTable.js`) with the dates and the number of specimens of each, from the one grouped query of `LocalityDb`.
- **`CollectionAction.execute()`**: `CollectionDb.getCollection(name)` (specimens of the collection with their image counts and groups); the collection is also put in the session as `advancedSearchResults` so that Download Data, Map and Compare work on it. JSP `collection.jsp` + `collection-body.jsp` (title "Collection <code> - AntWeb", heading "Collection: <code>"); its specimens are a sortable, filterable table (Code, Taxon, Caste, Type status, Images, Owned by) with a link to the same specimens in the advanced search. Both pages have the Cite this page control (`common/siteNav.jsp`, `citeTool.jsp`) and name their fields as the specimen page does.

## Tables read

[`specimen`](../data-model.md#specimen), [`image`](../data-model.md#image), [`taxon`](../data-model.md#taxon), [`taxon_prop`](../data-model.md#taxon_prop), [`description_edit`](../data-model.md#description_edit), [`specimen_name_update`](../data-model.md#specimen_name_update) (Name History), [`upload`](../data-model.md#upload) (upload record), [`ant_group`](../data-model.md#ant_group), [`artist`](../data-model.md#artist), [`copyright`](../data-model.md#copyright), [`license`](../data-model.md#license) (image credits), [`image_like`](../data-model.md#image_like) (favourites).

## Numbers shown

[numbers.md](../numbers.md) #63 (image count, admin), #64 (specimenImages "N Images"), #65 (collection "N specimens of M species"), #66 (locality "N collections", now partly validated by `test_specimen_pages.py::test_locality_page_lists_the_specimens_collection`).

## Answers to unknown codes (pinned by the tests)

Message page, HTTP 200: the not-found page (title "Not found - AntWeb") "No specimen with the code <code>." with links to the search page and Browse taxa (specimen and images pages; util.NotFound; the specimen is looked up by its code alone, whatever place the session is in); "Image not found for code:<code> shot:<shot> number:<n>"; "Must specify code and shot, or imageId."; "Locality not found for name:... or code:..."; "Collection not found - name:<code>."; a collection code with spaces, `%`, `#` or `'`: "Unsatisfactory collection code name. Perhaps looking for <cleaned code>?".

## Known issues

[public-pages-findings.md](public-pages-findings.md), all fixed 2026-10-26: F1 (busy check unused), F12 (debugging text in the locality and collection not-found messages; now in the log only), F21 (bigPicture.do without a code showed the home page; now a message). Tests: `test_specimen_pages.py::test_not_found_message_has_no_request_details`, `test_big_picture_without_parameters_is_a_message`.

## Tests

| Test | What it pins |
|---|---|
| `tests/e2e/test_specimen_pages.py::test_specimen_page_sections` | a georeferenced, imaged specimen found through the API: title, Locality / Collection / Specimen Information, Located at, Owned by, links to its images, locality, collection and map |
| `test_specimen_pages.py::test_specimen_by_name_parameter` | `name=` and upper case |
| `test_specimen_pages.py::test_specimen_images_page_and_image_page` | specimenImages "N Images", its first image on bigPicture.do |
| `test_specimen_pages.py::test_locality_page_lists_the_specimens_collection`, `test_collection_page_lists_the_specimen` | the specimen's locality and collection pages list it |
| `test_specimen_pages.py::test_unknown_code_message`, `test_lower_case_aliases` | the messages above, old lower-case addresses |
| `test_specimen_name_history.py`, `test_previous_determinations.py` | Name History and previous determinations |
| `test_exif_view.py` | EXIF on bigPicture.do (admins) |
| `test_specimen_pages.py::test_image_page_navigation_labels_and_licence`, `::test_images_tab_names_each_thumbnail`, `::test_specimen_citation_is_the_persistent_identifier` | image page links, names and licence; Images tab names; specimen citation (2026-12-21) |
| `test_browser_clicks.py::test_arrow_keys_step_through_a_specimens_images` | arrow keys on bigPicture.do |
| `test_page_content.py`, `test_site_links.py`, `test_browser.py` | fingerprints, links (with map popups), JavaScript |
| `test_page_editor.py`, `test_field_history.py` | the specimen page text (agreed test record CASENT0922067) |
| `test_browser_next_batch.py`, `tests/unit/test_back_to_search.py` | the link back to the search above the specimen's title (2026-12-22) |

## Back to the search (2026-12-22)

A specimen opened from a result of the search (the Specimens view, View images, a map popup, Compare images) shows "‹ Back to the specimens of the search" (or "View images", "the map", "Compare images", "the species list": named from the `output` and `resultRank` of the search's address) above its title, on the Overview and the Images tab. Nothing on the server takes part and the result views are not involved: `common/backToSearch.jsp` writes a hidden line, and `common/backToSearch.js` (`AntwebBackToSearch.decide`) shows it when `document.referrer` is `advancedSearch.do` with its criteria, or `advancedSearchResults.do`, on this site. The tab remembers the address (`sessionStorage`, key `antweb.backToSearch`, with the specimen's code) so that the link stays over the specimen's own pages (Overview, Images, Map, a large image); reached from any other page, or by a typed address, the link is not shown and what was remembered is dropped. The map of the ticked rows (`mapResults.do`) is a posted form and cannot be linked back to. The Map tab (`bigMap.do`) and the large image page do not show the link themselves.
