# Release fbb48257

Pictures of www.antweb.org taken by a browser as a visitor (no login, GET requests only), before and after the release fbb482576f241353a75d0b1f4e1da20df1527e5a went live. For the review team: task tester, consistency auditor, layout critic.

### Before

No pictures yet.

Before the deploy only the changed pages are taken. For the fixed set and the tasks, the pictures before this release are the ones after the release before it: `2026-12-24-d6ad0fc7/after/`.

### After

- Taken 2026-12-24 23:56:38 UTC, workflow run 51689913281; the page header showed commit fbb4825 at the start and fbb4825 at the end.
- 186 pictures (desktop 1,440 px and phone 390 px wide, full page, cut at 12,000 px): `after/`, one line a picture in `after/index.tsv`.
- Pages (38): home, genus, species, specimen, country, search_specimens, search_species, search_images, search_map, search_compare, search_field_guide, compare_codes, map_four_names, login, country_small, indet_specimens, indet_species, indet_images, subfamily, images, browse, adm1, bioregion, genus_list, species_list, museum, filters, classic_search, view_images_codes, big_map, big_picture, statistics, imaging, about, cite, endemic, introduced, not_found
- Tasks, a picture after each step (21): task_places_typed, task_places_example, task_country_adm1, task_specimens_to_species, task_box_genus, task_box_country, task_box_genus_country, task_box_code, task_classic_compare, task_genus_map, task_compare_zoom, task_view_images_show, task_download_visitor, task_filters_more, task_red_flags, task_other_families, task_compare_views, task_link_header, task_link_footer, task_link_tools, task_map_split_dot
- Controls not present, a note and not a failure (1): task_link_header phone step 2 (clicked): control not present
- Requests stopped because they were not GET or named a forbidden address: 18 (meta.json).

### What the release changed

29 files changed since d6ad0fc78ebe02ee6d98317846e9d6bdbb056e0b.
- `.github/workflows/tests.yaml`
- `src/org/calacademy/antweb/search/AdvancedSearch.java`
- `src/org/calacademy/antweb/search/AdvancedSearchAction.java`
- `src/org/calacademy/antweb/search/AdvancedSearchResults.java`
- `src/org/calacademy/antweb/search/ResultCounts.java`
- `src/org/calacademy/antweb/search/ResultItem.java`
- `src/org/calacademy/antweb/search/SearchAction.java`
- `src/org/calacademy/antweb/search/TaxonTable.java`
- `test/org/calacademy/antweb/search/AuditRowsDbTest.java`
- `test/org/calacademy/antweb/search/IndetSearchDbTest.java`
- `test/org/calacademy/antweb/search/ResultCountsTest.java`
- `test/org/calacademy/antweb/search/RowStatusIconTest.java`
- `test/org/calacademy/antweb/search/SearchCapTalliesDbTest.java`
- `test/org/calacademy/antweb/search/SearchRulesTest.java`
- `tests/e2e/areas.toml`
- `tests/e2e/test_browser.py`
- `tests/e2e/test_search_name_lists.py`
- `tests/e2e/test_search_seven_worst.py`
- `tests/unit/test_compare_images_columns.py`
- `tests/unit/test_numbers_search_fixes.py`
- `tests/unit/test_result_top.py`
- `tests/unit/test_result_top_review.py`
- `web/common/responsive.css`
- `web/common/responsive.js`
- `web/common/statusDisplayRow.jsp`
- `web/search/advancedSearch-body.jsp`
- `web/search/advancedSearchResults-body.jsp`
- `web/search/advancedSearchResultsByTaxon-body.jsp`
- `web/search/compareImages-body.jsp`

Pages taken because they use changed files:

- home: web/common/responsive.css, web/common/responsive.js
- genus: web/common/responsive.css, web/common/responsive.js
- species: web/common/responsive.css, web/common/responsive.js
- specimen: web/common/responsive.css, web/common/responsive.js
- country: web/common/responsive.css, web/common/responsive.js
- search_specimens: src/org/calacademy/antweb/search/AdvancedSearch.java, src/org/calacademy/antweb/search/AdvancedSearchAction.java, src/org/calacademy/antweb/search/AdvancedSearchResults.java, src/org/calacademy/antweb/search/ResultCounts.java, src/org/calacademy/antweb/search/ResultItem.java, src/org/calacademy/antweb/search/SearchAction.java ...
- search_species: src/org/calacademy/antweb/search/AdvancedSearch.java, src/org/calacademy/antweb/search/AdvancedSearchAction.java, src/org/calacademy/antweb/search/AdvancedSearchResults.java, src/org/calacademy/antweb/search/ResultCounts.java, src/org/calacademy/antweb/search/ResultItem.java, src/org/calacademy/antweb/search/SearchAction.java ...
- search_images: src/org/calacademy/antweb/search/AdvancedSearch.java, src/org/calacademy/antweb/search/AdvancedSearchAction.java, src/org/calacademy/antweb/search/AdvancedSearchResults.java, src/org/calacademy/antweb/search/ResultCounts.java, src/org/calacademy/antweb/search/ResultItem.java, src/org/calacademy/antweb/search/SearchAction.java ...
- search_map: src/org/calacademy/antweb/search/AdvancedSearch.java, src/org/calacademy/antweb/search/AdvancedSearchAction.java, src/org/calacademy/antweb/search/AdvancedSearchResults.java, src/org/calacademy/antweb/search/ResultCounts.java, src/org/calacademy/antweb/search/ResultItem.java, src/org/calacademy/antweb/search/SearchAction.java ...
- search_compare: src/org/calacademy/antweb/search/AdvancedSearch.java, src/org/calacademy/antweb/search/AdvancedSearchAction.java, src/org/calacademy/antweb/search/AdvancedSearchResults.java, src/org/calacademy/antweb/search/ResultCounts.java, src/org/calacademy/antweb/search/ResultItem.java, src/org/calacademy/antweb/search/SearchAction.java ...
- search_field_guide: src/org/calacademy/antweb/search/AdvancedSearch.java, src/org/calacademy/antweb/search/AdvancedSearchAction.java, src/org/calacademy/antweb/search/AdvancedSearchResults.java, src/org/calacademy/antweb/search/ResultCounts.java, src/org/calacademy/antweb/search/ResultItem.java, src/org/calacademy/antweb/search/SearchAction.java ...
- compare_codes: src/org/calacademy/antweb/search/AdvancedSearch.java, src/org/calacademy/antweb/search/AdvancedSearchAction.java, src/org/calacademy/antweb/search/AdvancedSearchResults.java, src/org/calacademy/antweb/search/ResultCounts.java, src/org/calacademy/antweb/search/ResultItem.java, src/org/calacademy/antweb/search/SearchAction.java ...
- map_four_names: src/org/calacademy/antweb/search/AdvancedSearch.java, src/org/calacademy/antweb/search/AdvancedSearchAction.java, src/org/calacademy/antweb/search/AdvancedSearchResults.java, src/org/calacademy/antweb/search/ResultCounts.java, src/org/calacademy/antweb/search/ResultItem.java, src/org/calacademy/antweb/search/SearchAction.java ...
- login: web/common/responsive.css, web/common/responsive.js
- country_small: web/common/responsive.css, web/common/responsive.js
- indet_specimens: src/org/calacademy/antweb/search/SearchAction.java, web/common/responsive.css, web/common/responsive.js, web/common/statusDisplayRow.jsp, web/search/advancedSearch-body.jsp, web/search/advancedSearchResults-body.jsp ...
- indet_species: src/org/calacademy/antweb/search/SearchAction.java, web/common/responsive.css, web/common/responsive.js, web/common/statusDisplayRow.jsp, web/search/advancedSearch-body.jsp, web/search/advancedSearchResults-body.jsp ...
- indet_images: src/org/calacademy/antweb/search/SearchAction.java, web/common/responsive.css, web/common/responsive.js, web/common/statusDisplayRow.jsp, web/search/advancedSearch-body.jsp, web/search/advancedSearchResults-body.jsp ...
- subfamily: web/common/responsive.css, web/common/responsive.js
- images: web/common/responsive.css, web/common/responsive.js
- browse: web/common/responsive.css, web/common/responsive.js
- adm1: web/common/responsive.css, web/common/responsive.js
- bioregion: web/common/responsive.css, web/common/responsive.js
- genus_list: web/common/responsive.css, web/common/responsive.js
- species_list: web/common/responsive.css, web/common/responsive.js
- museum: web/common/responsive.css, web/common/responsive.js
- filters: src/org/calacademy/antweb/search/AdvancedSearch.java, src/org/calacademy/antweb/search/AdvancedSearchAction.java, src/org/calacademy/antweb/search/AdvancedSearchResults.java, src/org/calacademy/antweb/search/ResultCounts.java, src/org/calacademy/antweb/search/ResultItem.java, src/org/calacademy/antweb/search/TaxonTable.java ...
- classic_search: src/org/calacademy/antweb/search/AdvancedSearch.java, src/org/calacademy/antweb/search/AdvancedSearchAction.java, src/org/calacademy/antweb/search/AdvancedSearchResults.java, src/org/calacademy/antweb/search/ResultCounts.java, src/org/calacademy/antweb/search/ResultItem.java, src/org/calacademy/antweb/search/TaxonTable.java ...
- view_images_codes: src/org/calacademy/antweb/search/AdvancedSearch.java, src/org/calacademy/antweb/search/AdvancedSearchAction.java, src/org/calacademy/antweb/search/AdvancedSearchResults.java, src/org/calacademy/antweb/search/ResultCounts.java, src/org/calacademy/antweb/search/ResultItem.java, src/org/calacademy/antweb/search/SearchAction.java ...
- big_map: web/common/responsive.css, web/common/responsive.js
- big_picture: web/common/responsive.css, web/common/responsive.js
- statistics: web/common/responsive.css, web/common/responsive.js
- imaging: web/common/responsive.css, web/common/responsive.js
- about: web/common/responsive.css, web/common/responsive.js
- cite: web/common/responsive.css, web/common/responsive.js
- endemic: web/common/responsive.css, web/common/responsive.js
- introduced: web/common/responsive.css, web/common/responsive.js
- not_found: web/common/responsive.css, web/common/responsive.js

### One more page or click

`gh api -X POST repos/calacademy-research/antweb/actions/workflows/prod-review-shots.yaml/dispatches -f ref=master -f 'inputs[label]=after' -f 'inputs[sha]=fbb482576f241353a75d0b1f4e1da20df1527e5a' -f 'inputs[extra]=["/about.do"]'`

`extra` is a JSON list: an address ("/page.do?x=1"), or a list of steps (`[{"do":"goto","path":"/filters.do"},{"do":"click","sel":"#af_submit"}]`); `only` takes page and task keys. The pictures land in `2026-12-24-fbb48257/after/more-<run>/`.

