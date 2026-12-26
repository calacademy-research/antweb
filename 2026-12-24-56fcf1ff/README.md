# Release 56fcf1ff

Pictures of www.antweb.org taken by a browser as a visitor (no login, GET requests only), before and after the release 56fcf1ff9c503d507528b7e805cb500fcde663de went live. For the review team: task tester, consistency auditor, layout critic.

### Before

No pictures yet.

Before the deploy only the changed pages are taken. For the fixed set and the tasks, the pictures before this release are the ones after the release before it: `2026-12-24-db326024/after/`.

### After

- Taken 2026-12-24 09:05:54 UTC, workflow run 51551707948; the page header showed commit 56fcf1f at the start and 56fcf1f at the end.
- 186 pictures (desktop 1,440 px and phone 390 px wide, full page, cut at 12,000 px): `after/`, one line a picture in `after/index.tsv`.
- Pages (38): home, genus, species, specimen, country, search_specimens, search_species, search_images, search_map, search_compare, search_field_guide, compare_codes, map_four_names, login, country_small, indet_specimens, indet_species, indet_images, subfamily, images, browse, adm1, bioregion, genus_list, species_list, museum, filters, classic_search, view_images_codes, big_map, big_picture, statistics, imaging, about, api, cite, endemic, introduced
- Tasks, a picture after each step (21): task_places_typed, task_places_example, task_country_adm1, task_specimens_to_species, task_box_genus, task_box_country, task_box_genus_country, task_box_code, task_classic_compare, task_genus_map, task_compare_zoom, task_view_images_show, task_download_visitor, task_filters_more, task_red_flags, task_other_families, task_compare_views, task_link_header, task_link_footer, task_link_tools, task_map_split_dot
- Controls not present, a note and not a failure (1): task_link_header phone step 2 (clicked): control not present
- Requests stopped because they were not GET or named a forbidden address: 18 (meta.json).

### What the release changed

15 files changed since db32602443194921e794ceefc19c549ad109ef1a.
- `.github/workflows/tests.yaml`
- `docs/catalog/actions.csv`
- `docs/catalog/actions.md`
- `docs/data-model.md`
- `src/org/calacademy/antweb/curate/OutlierCountsAction.java`
- `src/org/calacademy/antweb/curate/OutlierReviewAction.java`
- `src/org/calacademy/antweb/home/OutlierReviewDb.java`
- `test/org/calacademy/antweb/curate/OutlierCountsActionTest.java`
- `test/org/calacademy/antweb/curate/OutlierReviewActionTest.java`
- `test/org/calacademy/antweb/home/OutlierReviewDbTest.java`
- `tests/e2e/test_distribution_outliers.py`
- `tests/e2e/test_tool_pages_style.py`
- `tests/unit/test_curate_links_alphabetical.py`
- `tests/unit/test_curator_pages_are_linked.py`
- `web/curate/curate-body.jsp`

Pages taken because they use changed files:

- home: src/org/calacademy/antweb/home/OutlierReviewDb.java (every page)
- genus: src/org/calacademy/antweb/home/OutlierReviewDb.java (every page)
- species: src/org/calacademy/antweb/home/OutlierReviewDb.java (every page)
- specimen: src/org/calacademy/antweb/home/OutlierReviewDb.java (every page)
- country: src/org/calacademy/antweb/home/OutlierReviewDb.java (every page)
- search_specimens: src/org/calacademy/antweb/home/OutlierReviewDb.java (every page)
- search_species: src/org/calacademy/antweb/home/OutlierReviewDb.java (every page)
- search_images: src/org/calacademy/antweb/home/OutlierReviewDb.java (every page)
- search_map: src/org/calacademy/antweb/home/OutlierReviewDb.java (every page)
- search_compare: src/org/calacademy/antweb/home/OutlierReviewDb.java (every page)
- search_field_guide: src/org/calacademy/antweb/home/OutlierReviewDb.java (every page)
- compare_codes: src/org/calacademy/antweb/home/OutlierReviewDb.java (every page)
- map_four_names: src/org/calacademy/antweb/home/OutlierReviewDb.java (every page)
- login: src/org/calacademy/antweb/home/OutlierReviewDb.java (every page)
- country_small: src/org/calacademy/antweb/home/OutlierReviewDb.java (every page)
- indet_specimens: src/org/calacademy/antweb/home/OutlierReviewDb.java (every page)
- indet_species: src/org/calacademy/antweb/home/OutlierReviewDb.java (every page)
- indet_images: src/org/calacademy/antweb/home/OutlierReviewDb.java (every page)
- subfamily: src/org/calacademy/antweb/home/OutlierReviewDb.java (every page)
- images: src/org/calacademy/antweb/home/OutlierReviewDb.java (every page)
- browse: src/org/calacademy/antweb/home/OutlierReviewDb.java (every page)
- adm1: src/org/calacademy/antweb/home/OutlierReviewDb.java (every page)
- bioregion: src/org/calacademy/antweb/home/OutlierReviewDb.java (every page)
- genus_list: src/org/calacademy/antweb/home/OutlierReviewDb.java (every page)
- species_list: src/org/calacademy/antweb/home/OutlierReviewDb.java (every page)
- museum: src/org/calacademy/antweb/home/OutlierReviewDb.java (every page)
- filters: src/org/calacademy/antweb/home/OutlierReviewDb.java (every page)
- classic_search: src/org/calacademy/antweb/home/OutlierReviewDb.java (every page)
- view_images_codes: src/org/calacademy/antweb/home/OutlierReviewDb.java (every page)
- big_map: src/org/calacademy/antweb/home/OutlierReviewDb.java (every page)
- big_picture: src/org/calacademy/antweb/home/OutlierReviewDb.java (every page)
- statistics: src/org/calacademy/antweb/home/OutlierReviewDb.java (every page)
- imaging: src/org/calacademy/antweb/home/OutlierReviewDb.java (every page)
- about: src/org/calacademy/antweb/home/OutlierReviewDb.java (every page)
- api: src/org/calacademy/antweb/home/OutlierReviewDb.java (every page)
- cite: src/org/calacademy/antweb/home/OutlierReviewDb.java (every page)
- endemic: src/org/calacademy/antweb/home/OutlierReviewDb.java (every page)
- introduced: src/org/calacademy/antweb/home/OutlierReviewDb.java (every page)

**Not taken (cap of 20 pages beyond the fixed set):** daily_update, not_found

**Changed files with no example page (ask for one with the input `extra`):**

- `src/org/calacademy/antweb/curate/OutlierCountsAction.java`: the action of /distributionOutliers.do, of which no example page is listed
- `web/curate/curate-body.jsp`: used by /curate.do, of which no example page is listed

### One more page or click

`gh api -X POST repos/calacademy-research/antweb/actions/workflows/prod-review-shots.yaml/dispatches -f ref=master -f 'inputs[label]=after' -f 'inputs[sha]=56fcf1ff9c503d507528b7e805cb500fcde663de' -f 'inputs[extra]=["/about.do"]'`

`extra` is a JSON list: an address ("/page.do?x=1"), or a list of steps (`[{"do":"goto","path":"/filters.do"},{"do":"click","sel":"#af_submit"}]`); `only` takes page and task keys. The pictures land in `2026-12-24-56fcf1ff/after/more-<run>/`.

