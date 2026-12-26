# Release 906015a6

Pictures of www.antweb.org taken by a browser as a visitor (no login, GET requests only), before and after the release 906015a6fd8d5081b00cac09b494de61dc0cdad5 went live. For the review team: task tester, consistency auditor, layout critic.

### Before

No pictures yet.

Before the deploy only the changed pages are taken. For the fixed set and the tasks, the pictures before this release are the ones after the release before it: `2026-12-24-56fcf1ff/after/`.

### After

- Taken 2026-12-24 11:29:23 UTC, workflow run 51575491479; the page header showed commit 906015a at the start and 906015a at the end.
- 146 pictures (desktop 1,440 px and phone 390 px wide, full page, cut at 12,000 px): `after/`, one line a picture in `after/index.tsv`.
- Pages (18): home, genus, species, specimen, country, search_specimens, search_species, search_images, search_map, search_compare, search_field_guide, compare_codes, map_four_names, login, country_small, indet_specimens, indet_species, indet_images
- Tasks, a picture after each step (21): task_places_typed, task_places_example, task_country_adm1, task_specimens_to_species, task_box_genus, task_box_country, task_box_genus_country, task_box_code, task_classic_compare, task_genus_map, task_compare_zoom, task_view_images_show, task_download_visitor, task_filters_more, task_red_flags, task_other_families, task_compare_views, task_link_header, task_link_footer, task_link_tools, task_map_split_dot
- Controls not present, a note and not a failure (1): task_link_header phone step 2 (clicked): control not present
- Requests stopped because they were not GET or named a forbidden address: 18 (meta.json).
- One more page or click, asked later: `after/more-51576647242/`
- One more page or click, asked later: `after/more-51577184335/`

### What the release changed

13 files changed since 56fcf1ff9c503d507528b7e805cb500fcde663de.
- `.github/workflows/tests.yaml`
- `api/v3.1/api.py`
- `api/v3.1/api_v4.py`
- `docs/flows/api.md`
- `tests/e2e/antweb.py`
- `tests/e2e/areas.toml`
- `tests/e2e/test_api.py`
- `tests/e2e/test_api_taxon_lists.py`
- `tests/unit/test_api_taxon_lists.py`
- `tests/unit/test_e2e_api_access.py`
- `tools/api/set-names-since.sh`
- `web/documentation/api/apiV3_1-body.jsp`
- `web/llms.txt`

**Changed files with no example page (ask for one with the input `extra`):**

- `web/documentation/api/apiV3_1-body.jsp`: used by /apiV3.1.do, of which no example page is listed

### One more page or click

`gh api -X POST repos/calacademy-research/antweb/actions/workflows/prod-review-shots.yaml/dispatches -f ref=master -f 'inputs[label]=after' -f 'inputs[sha]=906015a6fd8d5081b00cac09b494de61dc0cdad5' -f 'inputs[extra]=["/about.do"]'`

`extra` is a JSON list: an address ("/page.do?x=1"), or a list of steps (`[{"do":"goto","path":"/filters.do"},{"do":"click","sel":"#af_submit"}]`); `only` takes page and task keys. The pictures land in `2026-12-24-906015a6/after/more-<run>/`.

