# Release 8c1b3ac2

Pictures of www.antweb.org taken by a browser as a visitor (no login, GET requests only), before and after the release 8c1b3ac2ae3b162226b8e488f8a7d7e2daaee081 went live. For the review team: task tester, consistency auditor, layout critic.

### Before

No pictures yet.

Before the deploy only the changed pages are taken. For the fixed set and the tasks, the pictures before this release are the ones after the release before it: `2026-12-24-0d9e687c/after/`.

### After

- Taken 2026-12-24 16:40:10 UTC, workflow run 51626078031; the page header showed commit 8c1b3ac at the start and 8c1b3ac at the end.
- 186 pictures (desktop 1,440 px and phone 390 px wide, full page, cut at 12,000 px): `after/`, one line a picture in `after/index.tsv`.
- Pages (38): home, genus, species, specimen, country, search_specimens, search_species, search_images, search_map, search_compare, search_field_guide, compare_codes, map_four_names, login, country_small, indet_specimens, indet_species, indet_images, subfamily, images, browse, adm1, bioregion, genus_list, species_list, museum, filters, classic_search, view_images_codes, big_map, big_picture, statistics, imaging, about, cite, endemic, introduced, not_found
- Tasks, a picture after each step (21): task_places_typed, task_places_example, task_country_adm1, task_specimens_to_species, task_box_genus, task_box_country, task_box_genus_country, task_box_code, task_classic_compare, task_genus_map, task_compare_zoom, task_view_images_show, task_download_visitor, task_filters_more, task_red_flags, task_other_families, task_compare_views, task_link_header, task_link_footer, task_link_tools, task_map_split_dot
- Controls not present, a note and not a failure (1): task_link_header phone step 2 (clicked): control not present
- Requests stopped because they were not GET or named a forbidden address: 18 (meta.json).

### What the release changed

9 files changed since 0d9e687c1a723544ef924ed6e5a20f0c7c9b636e.
- `.github/workflows/tests.yaml`
- `tests/e2e/test_browser.py`
- `tests/unit/test_api_key_required_docs.py`
- `tests/unit/test_api_page_examples.py`
- `tests/unit/test_api_params.py`
- `tests/unit/test_compare_images_feedback.py`
- `web/common/responsive.css`
- `web/documentation/api/apiV3_1-body.jsp`
- `web/search/compareImages-body.jsp`

Pages taken because they use changed files:

- home: web/common/responsive.css
- genus: web/common/responsive.css
- species: web/common/responsive.css
- specimen: web/common/responsive.css
- country: web/common/responsive.css
- search_specimens: web/common/responsive.css, web/search/compareImages-body.jsp
- search_species: web/common/responsive.css, web/search/compareImages-body.jsp
- search_images: web/common/responsive.css, web/search/compareImages-body.jsp
- search_map: web/common/responsive.css, web/search/compareImages-body.jsp
- search_compare: web/common/responsive.css, web/search/compareImages-body.jsp
- search_field_guide: web/common/responsive.css, web/search/compareImages-body.jsp
- compare_codes: web/common/responsive.css, web/search/compareImages-body.jsp
- map_four_names: web/common/responsive.css, web/search/compareImages-body.jsp
- login: web/common/responsive.css
- country_small: web/common/responsive.css
- indet_specimens: web/common/responsive.css, web/search/compareImages-body.jsp
- indet_species: web/common/responsive.css, web/search/compareImages-body.jsp
- indet_images: web/common/responsive.css, web/search/compareImages-body.jsp
- subfamily: web/common/responsive.css
- images: web/common/responsive.css
- browse: web/common/responsive.css
- adm1: web/common/responsive.css
- bioregion: web/common/responsive.css
- genus_list: web/common/responsive.css
- species_list: web/common/responsive.css
- museum: web/common/responsive.css
- filters: web/common/responsive.css
- classic_search: web/common/responsive.css
- view_images_codes: web/common/responsive.css, web/search/compareImages-body.jsp
- big_map: web/common/responsive.css
- big_picture: web/common/responsive.css
- statistics: web/common/responsive.css
- imaging: web/common/responsive.css
- about: web/common/responsive.css
- cite: web/common/responsive.css
- endemic: web/common/responsive.css
- introduced: web/common/responsive.css
- not_found: web/common/responsive.css

**Changed files with no example page (ask for one with the input `extra`):**

- `web/documentation/api/apiV3_1-body.jsp`: used by /apiV3.1.do, of which no example page is listed

### One more page or click

`gh api -X POST repos/calacademy-research/antweb/actions/workflows/prod-review-shots.yaml/dispatches -f ref=master -f 'inputs[label]=after' -f 'inputs[sha]=8c1b3ac2ae3b162226b8e488f8a7d7e2daaee081' -f 'inputs[extra]=["/about.do"]'`

`extra` is a JSON list: an address ("/page.do?x=1"), or a list of steps (`[{"do":"goto","path":"/filters.do"},{"do":"click","sel":"#af_submit"}]`); `only` takes page and task keys. The pictures land in `2026-12-24-8c1b3ac2/after/more-<run>/`.

