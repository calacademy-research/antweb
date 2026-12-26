# Release 0d9e687c

Pictures of www.antweb.org taken by a browser as a visitor (no login, GET requests only), before and after the release 0d9e687c1a723544ef924ed6e5a20f0c7c9b636e went live. For the review team: task tester, consistency auditor, layout critic.

### Before

No pictures yet.

Before the deploy only the changed pages are taken. For the fixed set and the tasks, the pictures before this release are the ones after the release before it: `2026-12-24-906015a6/after/`.

### After

- Taken 2026-12-24 12:27:48 UTC, workflow run 51584805829; the page header showed commit 0d9e687 at the start and 0d9e687 at the end.
- 166 pictures (desktop 1,440 px and phone 390 px wide, full page, cut at 12,000 px): `after/`, one line a picture in `after/index.tsv`.
- Pages (28): home, genus, species, specimen, country, search_specimens, search_species, search_images, search_map, search_compare, search_field_guide, compare_codes, map_four_names, login, country_small, indet_specimens, indet_species, indet_images, subfamily, browse, adm1, bioregion, museum, filters, classic_search, view_images_codes, big_map, not_found
- Tasks, a picture after each step (21): task_places_typed, task_places_example, task_country_adm1, task_specimens_to_species, task_box_genus, task_box_country, task_box_genus_country, task_box_code, task_classic_compare, task_genus_map, task_compare_zoom, task_view_images_show, task_download_visitor, task_filters_more, task_red_flags, task_other_families, task_compare_views, task_link_header, task_link_footer, task_link_tools, task_map_split_dot
- Controls not present, a note and not a failure (1): task_link_header phone step 2 (clicked): control not present
- Requests stopped because they were not GET or named a forbidden address: 18 (meta.json).
- One more page or click, asked later: `after/more-51586083834/`
- One more page or click, asked later: `after/more-51608458153/`

### What the release changed

27 files changed since 906015a6fd8d5081b00cac09b494de61dc0cdad5.
- `.github/workflows/tests.yaml`
- `src/org/calacademy/antweb/Map.java`
- `src/org/calacademy/antweb/search/AdvancedSearch.java`
- `src/org/calacademy/antweb/search/AdvancedSearchResults.java`
- `src/org/calacademy/antweb/search/CompareImages.java`
- `src/org/calacademy/antweb/search/FieldGuideOptions.java`
- `src/org/calacademy/antweb/search/IdentificationLevel.java`
- `src/org/calacademy/antweb/search/ResultCounts.java`
- `src/org/calacademy/antweb/search/SearchAction.java`
- `src/org/calacademy/antweb/search/SearchTally.java`
- `test/org/calacademy/antweb/maps/MapLegendCountsTest.java`
- `test/org/calacademy/antweb/search/AuditRowsDbTest.java`
- `test/org/calacademy/antweb/search/AuditRowsTest.java`
- `test/org/calacademy/antweb/search/CompareImagesTest.java`
- `test/org/calacademy/antweb/search/FieldGuideOptionsTest.java`
- `test/org/calacademy/antweb/search/ResultCountsTest.java`
- `tests/e2e/test_browser.py`
- `tests/e2e/test_field_guide_compare.py`
- `tests/unit/test_code_list_one_per_species.py`
- `tests/unit/test_map_split_dots.py`
- `tests/unit/test_result_views_wording.py`
- `tools/localsite/indet-fixture.sql`
- `web/maps/drawGoogleMap.js`
- `web/maps/sdk/drawMap.js`
- `web/search/advancedSearchResultsByTaxon-body.jsp`
- `web/search/compareImages-body.jsp`
- `web/search/fieldGuide-body.jsp`

Pages taken because they use changed files:

- genus: src/org/calacademy/antweb/Map.java, web/maps/drawGoogleMap.js, web/maps/sdk/drawMap.js
- species: src/org/calacademy/antweb/Map.java, web/maps/drawGoogleMap.js, web/maps/sdk/drawMap.js
- specimen: src/org/calacademy/antweb/Map.java, web/maps/drawGoogleMap.js, web/maps/sdk/drawMap.js
- country: web/maps/drawGoogleMap.js, web/maps/sdk/drawMap.js
- search_specimens: src/org/calacademy/antweb/search/AdvancedSearch.java, src/org/calacademy/antweb/search/AdvancedSearchResults.java, src/org/calacademy/antweb/search/CompareImages.java, src/org/calacademy/antweb/search/FieldGuideOptions.java, src/org/calacademy/antweb/search/IdentificationLevel.java, src/org/calacademy/antweb/search/ResultCounts.java ...
- search_species: src/org/calacademy/antweb/search/AdvancedSearch.java, src/org/calacademy/antweb/search/AdvancedSearchResults.java, src/org/calacademy/antweb/search/CompareImages.java, src/org/calacademy/antweb/search/FieldGuideOptions.java, src/org/calacademy/antweb/search/IdentificationLevel.java, src/org/calacademy/antweb/search/ResultCounts.java ...
- search_images: src/org/calacademy/antweb/search/AdvancedSearch.java, src/org/calacademy/antweb/search/AdvancedSearchResults.java, src/org/calacademy/antweb/search/CompareImages.java, src/org/calacademy/antweb/search/FieldGuideOptions.java, src/org/calacademy/antweb/search/IdentificationLevel.java, src/org/calacademy/antweb/search/ResultCounts.java ...
- search_map: src/org/calacademy/antweb/Map.java, src/org/calacademy/antweb/search/AdvancedSearch.java, src/org/calacademy/antweb/search/AdvancedSearchResults.java, src/org/calacademy/antweb/search/CompareImages.java, src/org/calacademy/antweb/search/FieldGuideOptions.java, src/org/calacademy/antweb/search/IdentificationLevel.java ...
- search_compare: src/org/calacademy/antweb/search/AdvancedSearch.java, src/org/calacademy/antweb/search/AdvancedSearchResults.java, src/org/calacademy/antweb/search/CompareImages.java, src/org/calacademy/antweb/search/FieldGuideOptions.java, src/org/calacademy/antweb/search/IdentificationLevel.java, src/org/calacademy/antweb/search/ResultCounts.java ...
- search_field_guide: src/org/calacademy/antweb/search/AdvancedSearch.java, src/org/calacademy/antweb/search/AdvancedSearchResults.java, src/org/calacademy/antweb/search/CompareImages.java, src/org/calacademy/antweb/search/FieldGuideOptions.java, src/org/calacademy/antweb/search/IdentificationLevel.java, src/org/calacademy/antweb/search/ResultCounts.java ...
- compare_codes: src/org/calacademy/antweb/search/AdvancedSearch.java, src/org/calacademy/antweb/search/AdvancedSearchResults.java, src/org/calacademy/antweb/search/CompareImages.java, src/org/calacademy/antweb/search/FieldGuideOptions.java, src/org/calacademy/antweb/search/IdentificationLevel.java, src/org/calacademy/antweb/search/ResultCounts.java ...
- map_four_names: src/org/calacademy/antweb/Map.java, src/org/calacademy/antweb/search/AdvancedSearch.java, src/org/calacademy/antweb/search/AdvancedSearchResults.java, src/org/calacademy/antweb/search/CompareImages.java, src/org/calacademy/antweb/search/FieldGuideOptions.java, src/org/calacademy/antweb/search/IdentificationLevel.java ...
- country_small: web/maps/drawGoogleMap.js, web/maps/sdk/drawMap.js
- indet_specimens: src/org/calacademy/antweb/search/SearchAction.java, web/maps/drawGoogleMap.js, web/maps/sdk/drawMap.js, web/search/advancedSearchResultsByTaxon-body.jsp, web/search/compareImages-body.jsp, web/search/fieldGuide-body.jsp
- indet_species: src/org/calacademy/antweb/search/SearchAction.java, web/maps/drawGoogleMap.js, web/maps/sdk/drawMap.js, web/search/advancedSearchResultsByTaxon-body.jsp, web/search/compareImages-body.jsp, web/search/fieldGuide-body.jsp
- indet_images: src/org/calacademy/antweb/search/SearchAction.java, web/maps/drawGoogleMap.js, web/maps/sdk/drawMap.js, web/search/advancedSearchResultsByTaxon-body.jsp, web/search/compareImages-body.jsp, web/search/fieldGuide-body.jsp
- subfamily: web/maps/drawGoogleMap.js, web/maps/sdk/drawMap.js
- browse: web/maps/drawGoogleMap.js, web/maps/sdk/drawMap.js
- adm1: web/maps/drawGoogleMap.js, web/maps/sdk/drawMap.js
- bioregion: web/maps/drawGoogleMap.js, web/maps/sdk/drawMap.js
- museum: web/maps/drawGoogleMap.js, web/maps/sdk/drawMap.js
- filters: src/org/calacademy/antweb/search/AdvancedSearch.java, src/org/calacademy/antweb/search/AdvancedSearchResults.java, src/org/calacademy/antweb/search/CompareImages.java, src/org/calacademy/antweb/search/FieldGuideOptions.java, src/org/calacademy/antweb/search/IdentificationLevel.java, src/org/calacademy/antweb/search/ResultCounts.java ...
- classic_search: src/org/calacademy/antweb/search/AdvancedSearch.java, src/org/calacademy/antweb/search/AdvancedSearchResults.java, src/org/calacademy/antweb/search/CompareImages.java, src/org/calacademy/antweb/search/FieldGuideOptions.java, src/org/calacademy/antweb/search/IdentificationLevel.java, src/org/calacademy/antweb/search/ResultCounts.java ...
- view_images_codes: src/org/calacademy/antweb/search/AdvancedSearch.java, src/org/calacademy/antweb/search/AdvancedSearchResults.java, src/org/calacademy/antweb/search/CompareImages.java, src/org/calacademy/antweb/search/FieldGuideOptions.java, src/org/calacademy/antweb/search/IdentificationLevel.java, src/org/calacademy/antweb/search/ResultCounts.java ...
- big_map: src/org/calacademy/antweb/Map.java, web/maps/drawGoogleMap.js, web/maps/sdk/drawMap.js
- not_found: web/maps/drawGoogleMap.js, web/maps/sdk/drawMap.js

### One more page or click

`gh api -X POST repos/calacademy-research/antweb/actions/workflows/prod-review-shots.yaml/dispatches -f ref=master -f 'inputs[label]=after' -f 'inputs[sha]=0d9e687c1a723544ef924ed6e5a20f0c7c9b636e' -f 'inputs[extra]=["/about.do"]'`

`extra` is a JSON list: an address ("/page.do?x=1"), or a list of steps (`[{"do":"goto","path":"/filters.do"},{"do":"click","sel":"#af_submit"}]`); `only` takes page and task keys. The pictures land in `2026-12-24-0d9e687c/after/more-<run>/`.

