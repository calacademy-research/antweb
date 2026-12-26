# Release db326024

Pictures of www.antweb.org taken by a browser as a visitor (no login, GET requests only), before and after the release db32602443194921e794ceefc19c549ad109ef1a went live. For the review team: task tester, consistency auditor, layout critic.

### Before

No pictures yet.

Before the deploy only the changed pages are taken. For the fixed set and the tasks, the pictures before this release are the ones after the release before it: `2026-12-24-d0d4f825/after/`.

### After

- Taken 2026-12-24 07:43:47 UTC, workflow run 51538474328; the page header showed commit db32602 at the start and db32602 at the end.
- 186 pictures (desktop 1,440 px and phone 390 px wide, full page, cut at 12,000 px): `after/`, one line a picture in `after/index.tsv`.
- Pages (38): home, genus, species, specimen, country, search_specimens, search_species, search_images, search_map, search_compare, search_field_guide, compare_codes, map_four_names, login, country_small, indet_specimens, indet_species, indet_images, subfamily, images, browse, adm1, bioregion, genus_list, species_list, museum, filters, classic_search, view_images_codes, big_map, big_picture, statistics, imaging, about, api, cite, endemic, introduced
- Tasks, a picture after each step (21): task_places_typed, task_places_example, task_country_adm1, task_specimens_to_species, task_box_genus, task_box_country, task_box_genus_country, task_box_code, task_classic_compare, task_genus_map, task_compare_zoom, task_view_images_show, task_download_visitor, task_filters_more, task_red_flags, task_other_families, task_compare_views, task_link_header, task_link_footer, task_link_tools, task_map_split_dot
- Controls not present, a note and not a failure (1): task_link_header phone step 2 (clicked): control not present
- Requests stopped because they were not GET or named a forbidden address: 18 (meta.json).

### What the release changed

22 files changed since d2448c32b176fd32525314f0e4116d246dfcf8c6.
- `.github/workflows/tests.yaml`
- `docs/numbers.md`
- `src/org/calacademy/antweb/BrowseAction.java`
- `src/org/calacademy/antweb/home/GenusOnly.java`
- `src/org/calacademy/antweb/home/PlaceNameGroups.java`
- `src/org/calacademy/antweb/home/PlaceTotals.java`
- `test/org/calacademy/antweb/home/PlaceNameGroupsTest.java`
- `test/org/calacademy/antweb/home/PlaceTotalsDbTest.java`
- `test/org/calacademy/antweb/home/PlaceUnresolvedNamesDbTest.java`
- `test/org/calacademy/antweb/util/CountRules20261028Test.java`
- `tests/e2e/numbers_sample.py`
- `tests/e2e/test_browser.py`
- `tests/e2e/test_count_check.py`
- `tests/e2e/test_list_sources.py`
- `tests/e2e/test_numbers_live.py`
- `tests/e2e/test_status_choice.py`
- `tests/unit/test_list_notes.py`
- `tools/localsite/place-names-fixture.sql`
- `web/common/taxonSetHeaderNotes.jsp`
- `web/showBrowse-body.jsp`
- `web/taxonReportBody.jsp`
- `web/taxonomicPage-body.jsp`

Pages taken because they use changed files:

- home: src/org/calacademy/antweb/home/PlaceNameGroups.java (every page), src/org/calacademy/antweb/home/PlaceTotals.java (every page)
- genus: src/org/calacademy/antweb/BrowseAction.java, src/org/calacademy/antweb/home/GenusOnly.java, src/org/calacademy/antweb/home/PlaceNameGroups.java (every page), src/org/calacademy/antweb/home/PlaceTotals.java (every page)
- species: src/org/calacademy/antweb/BrowseAction.java, src/org/calacademy/antweb/home/GenusOnly.java, src/org/calacademy/antweb/home/PlaceNameGroups.java (every page), src/org/calacademy/antweb/home/PlaceTotals.java (every page)
- specimen: src/org/calacademy/antweb/home/PlaceNameGroups.java (every page), src/org/calacademy/antweb/home/PlaceTotals.java (every page)
- country: src/org/calacademy/antweb/home/PlaceNameGroups.java (every page), src/org/calacademy/antweb/home/PlaceTotals.java (every page)
- search_specimens: src/org/calacademy/antweb/home/PlaceNameGroups.java (every page), src/org/calacademy/antweb/home/PlaceTotals.java (every page)
- search_species: src/org/calacademy/antweb/home/PlaceNameGroups.java (every page), src/org/calacademy/antweb/home/PlaceTotals.java (every page)
- search_images: src/org/calacademy/antweb/home/PlaceNameGroups.java (every page), src/org/calacademy/antweb/home/PlaceTotals.java (every page)
- search_map: src/org/calacademy/antweb/home/PlaceNameGroups.java (every page), src/org/calacademy/antweb/home/PlaceTotals.java (every page)
- search_compare: src/org/calacademy/antweb/home/PlaceNameGroups.java (every page), src/org/calacademy/antweb/home/PlaceTotals.java (every page)
- search_field_guide: src/org/calacademy/antweb/home/PlaceNameGroups.java (every page), src/org/calacademy/antweb/home/PlaceTotals.java (every page)
- compare_codes: src/org/calacademy/antweb/home/PlaceNameGroups.java (every page), src/org/calacademy/antweb/home/PlaceTotals.java (every page)
- map_four_names: src/org/calacademy/antweb/home/PlaceNameGroups.java (every page), src/org/calacademy/antweb/home/PlaceTotals.java (every page)
- login: src/org/calacademy/antweb/home/PlaceNameGroups.java (every page), src/org/calacademy/antweb/home/PlaceTotals.java (every page)
- country_small: src/org/calacademy/antweb/home/PlaceNameGroups.java (every page), src/org/calacademy/antweb/home/PlaceTotals.java (every page)
- indet_specimens: src/org/calacademy/antweb/home/PlaceNameGroups.java (every page), src/org/calacademy/antweb/home/PlaceTotals.java (every page)
- indet_species: src/org/calacademy/antweb/home/PlaceNameGroups.java (every page), src/org/calacademy/antweb/home/PlaceTotals.java (every page)
- indet_images: src/org/calacademy/antweb/home/PlaceNameGroups.java (every page), src/org/calacademy/antweb/home/PlaceTotals.java (every page)
- subfamily: src/org/calacademy/antweb/BrowseAction.java, src/org/calacademy/antweb/home/GenusOnly.java, src/org/calacademy/antweb/home/PlaceNameGroups.java (every page), src/org/calacademy/antweb/home/PlaceTotals.java (every page)
- images: src/org/calacademy/antweb/BrowseAction.java, src/org/calacademy/antweb/home/GenusOnly.java, src/org/calacademy/antweb/home/PlaceNameGroups.java (every page), src/org/calacademy/antweb/home/PlaceTotals.java (every page)
- browse: src/org/calacademy/antweb/BrowseAction.java, src/org/calacademy/antweb/home/GenusOnly.java, src/org/calacademy/antweb/home/PlaceNameGroups.java (every page), src/org/calacademy/antweb/home/PlaceTotals.java (every page), web/common/taxonSetHeaderNotes.jsp, web/showBrowse-body.jsp ...
- adm1: src/org/calacademy/antweb/home/PlaceNameGroups.java (every page), src/org/calacademy/antweb/home/PlaceTotals.java (every page)
- bioregion: src/org/calacademy/antweb/home/PlaceNameGroups.java (every page), src/org/calacademy/antweb/home/PlaceTotals.java (every page)
- genus_list: src/org/calacademy/antweb/home/GenusOnly.java, src/org/calacademy/antweb/home/PlaceNameGroups.java (every page), src/org/calacademy/antweb/home/PlaceTotals.java (every page), web/common/taxonSetHeaderNotes.jsp, web/taxonReportBody.jsp, web/taxonomicPage-body.jsp
- species_list: src/org/calacademy/antweb/home/GenusOnly.java, src/org/calacademy/antweb/home/PlaceNameGroups.java (every page), src/org/calacademy/antweb/home/PlaceTotals.java (every page), web/common/taxonSetHeaderNotes.jsp, web/taxonReportBody.jsp, web/taxonomicPage-body.jsp
- museum: src/org/calacademy/antweb/home/PlaceNameGroups.java (every page), src/org/calacademy/antweb/home/PlaceTotals.java (every page)
- filters: src/org/calacademy/antweb/home/PlaceNameGroups.java (every page), src/org/calacademy/antweb/home/PlaceTotals.java (every page)
- classic_search: src/org/calacademy/antweb/home/PlaceNameGroups.java (every page), src/org/calacademy/antweb/home/PlaceTotals.java (every page)
- view_images_codes: src/org/calacademy/antweb/home/PlaceNameGroups.java (every page), src/org/calacademy/antweb/home/PlaceTotals.java (every page)
- big_map: src/org/calacademy/antweb/home/PlaceNameGroups.java (every page), src/org/calacademy/antweb/home/PlaceTotals.java (every page)
- big_picture: src/org/calacademy/antweb/home/PlaceNameGroups.java (every page), src/org/calacademy/antweb/home/PlaceTotals.java (every page)
- statistics: src/org/calacademy/antweb/home/PlaceNameGroups.java (every page), src/org/calacademy/antweb/home/PlaceTotals.java (every page)
- imaging: src/org/calacademy/antweb/home/PlaceNameGroups.java (every page), src/org/calacademy/antweb/home/PlaceTotals.java (every page)
- about: src/org/calacademy/antweb/home/PlaceNameGroups.java (every page), src/org/calacademy/antweb/home/PlaceTotals.java (every page)
- api: src/org/calacademy/antweb/home/PlaceNameGroups.java (every page), src/org/calacademy/antweb/home/PlaceTotals.java (every page)
- cite: src/org/calacademy/antweb/home/PlaceNameGroups.java (every page), src/org/calacademy/antweb/home/PlaceTotals.java (every page)
- endemic: src/org/calacademy/antweb/home/PlaceNameGroups.java (every page), src/org/calacademy/antweb/home/PlaceTotals.java (every page)
- introduced: src/org/calacademy/antweb/home/PlaceNameGroups.java (every page), src/org/calacademy/antweb/home/PlaceTotals.java (every page)

**Not taken (cap of 20 pages beyond the fixed set):** daily_update, not_found

### One more page or click

`gh api -X POST repos/calacademy-research/antweb/actions/workflows/prod-review-shots.yaml/dispatches -f ref=master -f 'inputs[label]=after' -f 'inputs[sha]=db32602443194921e794ceefc19c549ad109ef1a' -f 'inputs[extra]=["/about.do"]'`

`extra` is a JSON list: an address ("/page.do?x=1"), or a list of steps (`[{"do":"goto","path":"/filters.do"},{"do":"click","sel":"#af_submit"}]`); `only` takes page and task keys. The pictures land in `2026-12-24-db326024/after/more-<run>/`.

