# Release 4cfdfcdf

Pictures of www.antweb.org taken by a browser as a visitor (no login, GET requests only), before and after the release 4cfdfcdf562c20d007ef133b0097bb15789cb344 went live. For the review team: task tester, consistency auditor, layout critic.

### Before

No pictures yet.

Before the deploy only the changed pages are taken. For the fixed set and the tasks, the pictures before this release are the ones after the release before it: `2026-12-31-f8fcc9c0/after/`.

### After

- Taken 2026-12-31 09:10:35 UTC, workflow run 52937034854; the page header showed commit 4cfdfcd at the start and 4cfdfcd at the end.
- 186 pictures (desktop 1,440 px and phone 390 px wide, full page, cut at 12,000 px): `after/`, one line a picture in `after/index.tsv`.
- Pages (38): home, genus, species, specimen, country, search_specimens, search_species, search_images, search_map, search_compare, search_field_guide, compare_codes, map_four_names, login, country_small, indet_specimens, indet_species, indet_images, subfamily, images, browse, adm1, bioregion, genus_list, species_list, museum, filters, classic_search, view_images_codes, big_map, big_picture, statistics, imaging, about, api, cite, endemic, introduced
- Tasks, a picture after each step (21): task_places_typed, task_places_example, task_country_adm1, task_specimens_to_species, task_box_genus, task_box_country, task_box_genus_country, task_box_code, task_classic_compare, task_genus_map, task_compare_zoom, task_view_images_show, task_download_visitor, task_filters_more, task_red_flags, task_other_families, task_compare_views, task_link_header, task_link_footer, task_link_tools, task_map_split_dot
- **Failed (4):** specimen desktop step 1 (goto): MAP NOT DRAWN after 30 s (no tiles or no dots); big_map desktop step 1 (goto): MAP NOT DRAWN after 30 s (no tiles or no dots); specimen phone step 1 (goto): MAP NOT DRAWN after 30 s (no tiles or no dots); big_map phone step 1 (goto): MAP NOT DRAWN after 30 s (no tiles or no dots)
- Controls not present, a note and not a failure (1): task_link_header phone step 2 (clicked): control not present
- Requests stopped because they were not GET or named a forbidden address: 18 (meta.json).

### What the release changed

26 files changed since f8fcc9c0f132051a9541f43ad78bcdcdf6eded26.
- `.github/workflows/tests.yaml`
- `WEB-INF/struts-config.xml`
- `db/upgrade/9.6.0/2026-12-30-specimen-date-checked.sql`
- `docs/catalog/actions.csv`
- `docs/catalog/actions.md`
- `docs/catalog/coverage-gaps.md`
- `docs/data-model.md`
- `docs/decisions.md`
- `docs/flows/specimen-upload.md`
- `docs/guides/curate-page.md`
- `docs/numbers.md`
- `src/org/calacademy/antweb/curate/DatesToCheckAction.java`
- `src/org/calacademy/antweb/upload/AntwebUpload.java`
- `src/org/calacademy/antweb/upload/CheckedDates.java`
- `src/org/calacademy/antweb/upload/MessageMgr.java`
- `src/org/calacademy/antweb/upload/UploadReportPage.java`
- `test/org/calacademy/antweb/upload/CheckedDatesDbTest.java`
- `test/org/calacademy/antweb/upload/CheckedDatesTest.java`
- `tests/e2e/areas.toml`
- `tests/e2e/expectations.json`
- `tests/e2e/test_dates_to_check.py`
- `tests/e2e/test_tool_pages_style.py`
- `tests/unit/test_curate_links_alphabetical.py`
- `web/curate/curate-body.jsp`
- `web/curate/datesToCheck-body.jsp`
- `web/curate/datesToCheck.jsp`

Pages taken because they use changed files:

- home: WEB-INF/struts-config.xml (every page)
- genus: WEB-INF/struts-config.xml (every page)
- species: WEB-INF/struts-config.xml (every page)
- specimen: WEB-INF/struts-config.xml (every page)
- country: WEB-INF/struts-config.xml (every page)
- search_specimens: WEB-INF/struts-config.xml (every page)
- search_species: WEB-INF/struts-config.xml (every page)
- search_images: WEB-INF/struts-config.xml (every page)
- search_map: WEB-INF/struts-config.xml (every page)
- search_compare: WEB-INF/struts-config.xml (every page)
- search_field_guide: WEB-INF/struts-config.xml (every page)
- compare_codes: WEB-INF/struts-config.xml (every page)
- map_four_names: WEB-INF/struts-config.xml (every page)
- login: WEB-INF/struts-config.xml (every page)
- country_small: WEB-INF/struts-config.xml (every page)
- indet_specimens: WEB-INF/struts-config.xml (every page)
- indet_species: WEB-INF/struts-config.xml (every page)
- indet_images: WEB-INF/struts-config.xml (every page)
- subfamily: WEB-INF/struts-config.xml (every page)
- images: WEB-INF/struts-config.xml (every page)
- browse: WEB-INF/struts-config.xml (every page)
- adm1: WEB-INF/struts-config.xml (every page)
- bioregion: WEB-INF/struts-config.xml (every page)
- genus_list: WEB-INF/struts-config.xml (every page)
- species_list: WEB-INF/struts-config.xml (every page)
- museum: WEB-INF/struts-config.xml (every page)
- filters: WEB-INF/struts-config.xml (every page)
- classic_search: WEB-INF/struts-config.xml (every page)
- view_images_codes: WEB-INF/struts-config.xml (every page)
- big_map: WEB-INF/struts-config.xml (every page)
- big_picture: WEB-INF/struts-config.xml (every page)
- statistics: WEB-INF/struts-config.xml (every page)
- imaging: WEB-INF/struts-config.xml (every page)
- about: WEB-INF/struts-config.xml (every page)
- api: WEB-INF/struts-config.xml (every page)
- cite: WEB-INF/struts-config.xml (every page)
- endemic: WEB-INF/struts-config.xml (every page)
- introduced: WEB-INF/struts-config.xml (every page)

**Not taken (cap of 20 pages beyond the fixed set):** daily_update, not_found

**Changed files with no example page (ask for one with the input `extra`):**

- `web/curate/curate-body.jsp`: used by /curate.do, of which no example page is listed
- `web/curate/datesToCheck-body.jsp`: no page that uses it was found
- `web/curate/datesToCheck.jsp`: no page that uses it was found

### One more page or click

`gh api -X POST repos/calacademy-research/antweb/actions/workflows/prod-review-shots.yaml/dispatches -f ref=master -f 'inputs[label]=after' -f 'inputs[sha]=4cfdfcdf562c20d007ef133b0097bb15789cb344' -f 'inputs[extra]=["/about.do"]'`

`extra` is a JSON list: an address ("/page.do?x=1"), or a list of steps (`[{"do":"goto","path":"/filters.do"},{"do":"click","sel":"#af_submit"}]`); `only` takes page and task keys. The pictures land in `2026-12-31-4cfdfcdf/after/more-<run>/`.

