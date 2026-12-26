# Release 4e633ecc

Pictures of www.antweb.org taken by a browser as a visitor (no login, GET requests only), before and after the release 4e633eccc3a0a049485451d10d6176704e65bc6f went live. For the review team: task tester, consistency auditor, layout critic.

### Before

No pictures yet.

Before the deploy only the changed pages are taken. For the fixed set and the tasks, the pictures before this release are the ones after the release before it: `2026-12-25-e3bfbeac/after/`.

### After

- Taken 2026-12-25 18:39:08 UTC, workflow run 51830498407; the page header showed commit 4e633ec at the start and 4e633ec at the end.
- 186 pictures (desktop 1,440 px and phone 390 px wide, full page, cut at 12,000 px): `after/`, one line a picture in `after/index.tsv`.
- Pages (38): home, genus, species, specimen, country, search_specimens, search_species, search_images, search_map, search_compare, search_field_guide, compare_codes, map_four_names, login, country_small, indet_specimens, indet_species, indet_images, subfamily, images, browse, adm1, bioregion, genus_list, species_list, museum, filters, classic_search, view_images_codes, big_map, big_picture, statistics, imaging, about, cite, endemic, introduced, not_found
- Tasks, a picture after each step (21): task_places_typed, task_places_example, task_country_adm1, task_specimens_to_species, task_box_genus, task_box_country, task_box_genus_country, task_box_code, task_classic_compare, task_genus_map, task_compare_zoom, task_view_images_show, task_download_visitor, task_filters_more, task_red_flags, task_other_families, task_compare_views, task_link_header, task_link_footer, task_link_tools, task_map_split_dot
- Controls not present, a note and not a failure (1): task_link_header phone step 2 (clicked): control not present
- Requests stopped because they were not GET or named a forbidden address: 18 (meta.json).

### What the release changed

68 files changed since 9ce5982e962aded2ccdb015eb53748f9e7471936.
- `.github/workflows/tests.yaml`
- `docs/catalog/actions.csv`
- `docs/catalog/actions.md`
- `docs/catalog/coverage-gaps.md`
- `docs/decisions.md`
- `docs/flows/places.md`
- `docs/flows/search.md`
- `docs/guides/what-stays-in-memory.md`
- `docs/runbook.md`
- `src/org/calacademy/antweb/BigMapAction.java`
- `src/org/calacademy/antweb/BrowseAction.java`
- `src/org/calacademy/antweb/Map.java`
- `src/org/calacademy/antweb/MapSample.java`
- `src/org/calacademy/antweb/Taxon.java`
- `src/org/calacademy/antweb/TaxonPages.java`
- `src/org/calacademy/antweb/search/AdvancedSearch.java`
- `src/org/calacademy/antweb/search/CompareImages.java`
- `src/org/calacademy/antweb/search/MapResultsAction.java`
- `src/org/calacademy/antweb/search/OtherFamilies.java`
- `src/org/calacademy/antweb/search/ResultCounts.java`
- `src/org/calacademy/antweb/search/SearchAction.java`
- `src/org/calacademy/antweb/search/SearchPaging.java`
- `src/org/calacademy/antweb/search/SmartSearch.java`
- `src/org/calacademy/antweb/search/SmartSuggest.java`
- `src/org/calacademy/antweb/util/MemoryWatch.java`
- `src/org/calacademy/antweb/util/ServerStatusAction.java`
- `src/org/calacademy/antweb/util/SessionRequestFilter.java`
- `src/org/calacademy/antweb/util/VisitMemory.java`
- `test/org/calacademy/antweb/TaxonPagesTest.java`
- `test/org/calacademy/antweb/search/ImagedSpeciesAgreeDbTest.java`
- `test/org/calacademy/antweb/search/ResultCountsTest.java`
- `test/org/calacademy/antweb/search/SearchCapTalliesDbTest.java`
- `test/org/calacademy/antweb/search/SearchFaultsTest.java`
- `test/org/calacademy/antweb/search/SmartSuggestTest.java`
- `test/org/calacademy/antweb/util/CountRules20261028Test.java`
- `test/org/calacademy/antweb/util/MemoryWatchTest.java`
- `test/org/calacademy/antweb/util/VisitMemoryTest.java`
- `tests/e2e/areas.toml`
- `tests/e2e/snapshots.json`
- `tests/e2e/test_browser.py`
- `tests/e2e/test_layout_faults.py`
- `tests/e2e/test_memory_after_visits.py`
- `tests/e2e/test_search_faults_b.py`
- `tests/e2e/test_smart_box.py`
- `tests/e2e/test_taxonworks_type_label.py`
- `tests/unit/test_adv_output_bar.py`
- `tests/unit/test_compare_images_button.py`
- `tests/unit/test_compare_images_columns.py`
- `tests/unit/test_map_split_dots.py`
- `tests/unit/test_place_links_images_counts.py`
- `tests/unit/test_result_top.py`
- `tests/unit/test_result_top_review.py`
- `tests/unit/test_result_views_wording.py`
- `tests/unit/test_small_fixes.py`
- `tests/unit/test_taxon_pages_review.py`
- `web/common/responsive.css`
- `web/dynamicMap-body.jsp`
- `web/maps/drawGoogleMap.js`
- `web/maps/sdk/drawMap.js`
- `web/search/advancedSearch-body.jsp`
- `web/search/advancedSearchResults-body.jsp`
- `web/search/advancedSearchResultsByTaxon-body.jsp`
- `web/search/compareImages-body.jsp`
- `web/search/compareImagesLink.jsp`
- `web/search/fieldGuide-body.jsp`
- `web/search/searchNoResults.jsp`
- `web/taxonPage-body.jsp`
- `web/util/serverStatus-body.jsp`

Pages taken because they use changed files:

- home: web/common/responsive.css
- genus: src/org/calacademy/antweb/BrowseAction.java, src/org/calacademy/antweb/Map.java, src/org/calacademy/antweb/MapSample.java, src/org/calacademy/antweb/Taxon.java, src/org/calacademy/antweb/TaxonPages.java, web/common/responsive.css ...
- species: src/org/calacademy/antweb/BrowseAction.java, src/org/calacademy/antweb/Map.java, src/org/calacademy/antweb/MapSample.java, src/org/calacademy/antweb/Taxon.java, src/org/calacademy/antweb/TaxonPages.java, web/common/responsive.css ...
- specimen: src/org/calacademy/antweb/Map.java, src/org/calacademy/antweb/MapSample.java, web/common/responsive.css, web/maps/drawGoogleMap.js, web/maps/sdk/drawMap.js
- country: web/common/responsive.css, web/maps/drawGoogleMap.js, web/maps/sdk/drawMap.js
- search_specimens: src/org/calacademy/antweb/search/AdvancedSearch.java, src/org/calacademy/antweb/search/CompareImages.java, src/org/calacademy/antweb/search/OtherFamilies.java, src/org/calacademy/antweb/search/ResultCounts.java, src/org/calacademy/antweb/search/SearchAction.java, src/org/calacademy/antweb/search/SearchPaging.java ...
- search_species: src/org/calacademy/antweb/search/AdvancedSearch.java, src/org/calacademy/antweb/search/CompareImages.java, src/org/calacademy/antweb/search/OtherFamilies.java, src/org/calacademy/antweb/search/ResultCounts.java, src/org/calacademy/antweb/search/SearchAction.java, src/org/calacademy/antweb/search/SearchPaging.java ...
- search_images: src/org/calacademy/antweb/search/AdvancedSearch.java, src/org/calacademy/antweb/search/CompareImages.java, src/org/calacademy/antweb/search/OtherFamilies.java, src/org/calacademy/antweb/search/ResultCounts.java, src/org/calacademy/antweb/search/SearchAction.java, src/org/calacademy/antweb/search/SearchPaging.java ...
- search_map: src/org/calacademy/antweb/Map.java, src/org/calacademy/antweb/MapSample.java, src/org/calacademy/antweb/search/AdvancedSearch.java, src/org/calacademy/antweb/search/CompareImages.java, src/org/calacademy/antweb/search/OtherFamilies.java, src/org/calacademy/antweb/search/ResultCounts.java ...
- search_compare: src/org/calacademy/antweb/search/AdvancedSearch.java, src/org/calacademy/antweb/search/CompareImages.java, src/org/calacademy/antweb/search/OtherFamilies.java, src/org/calacademy/antweb/search/ResultCounts.java, src/org/calacademy/antweb/search/SearchAction.java, src/org/calacademy/antweb/search/SearchPaging.java ...
- search_field_guide: src/org/calacademy/antweb/search/AdvancedSearch.java, src/org/calacademy/antweb/search/CompareImages.java, src/org/calacademy/antweb/search/OtherFamilies.java, src/org/calacademy/antweb/search/ResultCounts.java, src/org/calacademy/antweb/search/SearchAction.java, src/org/calacademy/antweb/search/SearchPaging.java ...
- compare_codes: src/org/calacademy/antweb/search/AdvancedSearch.java, src/org/calacademy/antweb/search/CompareImages.java, src/org/calacademy/antweb/search/OtherFamilies.java, src/org/calacademy/antweb/search/ResultCounts.java, src/org/calacademy/antweb/search/SearchAction.java, src/org/calacademy/antweb/search/SearchPaging.java ...
- map_four_names: src/org/calacademy/antweb/Map.java, src/org/calacademy/antweb/MapSample.java, src/org/calacademy/antweb/search/AdvancedSearch.java, src/org/calacademy/antweb/search/CompareImages.java, src/org/calacademy/antweb/search/OtherFamilies.java, src/org/calacademy/antweb/search/ResultCounts.java ...
- login: web/common/responsive.css
- country_small: web/common/responsive.css, web/maps/drawGoogleMap.js, web/maps/sdk/drawMap.js
- indet_specimens: src/org/calacademy/antweb/search/SearchAction.java, web/common/responsive.css, web/dynamicMap-body.jsp, web/maps/drawGoogleMap.js, web/maps/sdk/drawMap.js, web/search/advancedSearch-body.jsp ...
- indet_species: src/org/calacademy/antweb/search/SearchAction.java, web/common/responsive.css, web/dynamicMap-body.jsp, web/maps/drawGoogleMap.js, web/maps/sdk/drawMap.js, web/search/advancedSearch-body.jsp ...
- indet_images: src/org/calacademy/antweb/search/SearchAction.java, web/common/responsive.css, web/dynamicMap-body.jsp, web/maps/drawGoogleMap.js, web/maps/sdk/drawMap.js, web/search/advancedSearch-body.jsp ...
- subfamily: src/org/calacademy/antweb/BrowseAction.java, src/org/calacademy/antweb/Taxon.java, src/org/calacademy/antweb/TaxonPages.java, web/common/responsive.css, web/maps/drawGoogleMap.js, web/maps/sdk/drawMap.js ...
- images: src/org/calacademy/antweb/BrowseAction.java, src/org/calacademy/antweb/Taxon.java, src/org/calacademy/antweb/TaxonPages.java, web/common/responsive.css
- browse: src/org/calacademy/antweb/BrowseAction.java, src/org/calacademy/antweb/Taxon.java, src/org/calacademy/antweb/TaxonPages.java, web/common/responsive.css, web/maps/drawGoogleMap.js, web/maps/sdk/drawMap.js
- adm1: web/common/responsive.css, web/maps/drawGoogleMap.js, web/maps/sdk/drawMap.js
- bioregion: web/common/responsive.css, web/maps/drawGoogleMap.js, web/maps/sdk/drawMap.js
- genus_list: src/org/calacademy/antweb/Taxon.java, src/org/calacademy/antweb/TaxonPages.java, web/common/responsive.css
- species_list: src/org/calacademy/antweb/Taxon.java, src/org/calacademy/antweb/TaxonPages.java, web/common/responsive.css
- museum: web/common/responsive.css, web/maps/drawGoogleMap.js, web/maps/sdk/drawMap.js
- filters: src/org/calacademy/antweb/search/AdvancedSearch.java, src/org/calacademy/antweb/search/CompareImages.java, src/org/calacademy/antweb/search/OtherFamilies.java, src/org/calacademy/antweb/search/ResultCounts.java, src/org/calacademy/antweb/search/SearchPaging.java, src/org/calacademy/antweb/search/SmartSearch.java ...
- classic_search: src/org/calacademy/antweb/search/AdvancedSearch.java, src/org/calacademy/antweb/search/CompareImages.java, src/org/calacademy/antweb/search/OtherFamilies.java, src/org/calacademy/antweb/search/ResultCounts.java, src/org/calacademy/antweb/search/SearchPaging.java, src/org/calacademy/antweb/search/SmartSearch.java ...
- view_images_codes: src/org/calacademy/antweb/search/AdvancedSearch.java, src/org/calacademy/antweb/search/CompareImages.java, src/org/calacademy/antweb/search/OtherFamilies.java, src/org/calacademy/antweb/search/ResultCounts.java, src/org/calacademy/antweb/search/SearchAction.java, src/org/calacademy/antweb/search/SearchPaging.java ...
- big_map: src/org/calacademy/antweb/BigMapAction.java, src/org/calacademy/antweb/Map.java, src/org/calacademy/antweb/MapSample.java, web/common/responsive.css, web/dynamicMap-body.jsp, web/maps/drawGoogleMap.js ...
- big_picture: web/common/responsive.css
- statistics: web/common/responsive.css
- imaging: web/common/responsive.css
- about: web/common/responsive.css
- cite: web/common/responsive.css
- endemic: web/common/responsive.css
- introduced: web/common/responsive.css
- not_found: src/org/calacademy/antweb/BrowseAction.java, web/common/responsive.css, web/maps/drawGoogleMap.js, web/maps/sdk/drawMap.js, web/taxonPage-body.jsp

**Changed files with no example page (ask for one with the input `extra`):**

- `src/org/calacademy/antweb/search/MapResultsAction.java`: the action of /mapResults.do, of which no example page is listed
- `src/org/calacademy/antweb/util/ServerStatusAction.java`: the action of /serverStatus.do, of which no example page is listed
- `web/util/serverStatus-body.jsp`: used by /serverStatus.do, of which no example page is listed

### One more page or click

`gh api -X POST repos/calacademy-research/antweb/actions/workflows/prod-review-shots.yaml/dispatches -f ref=master -f 'inputs[label]=after' -f 'inputs[sha]=4e633eccc3a0a049485451d10d6176704e65bc6f' -f 'inputs[extra]=["/about.do"]'`

`extra` is a JSON list: an address ("/page.do?x=1"), or a list of steps (`[{"do":"goto","path":"/filters.do"},{"do":"click","sel":"#af_submit"}]`); `only` takes page and task keys. The pictures land in `2026-12-25-4e633ecc/after/more-<run>/`.

