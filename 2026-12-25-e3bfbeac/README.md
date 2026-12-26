# Release e3bfbeac

Pictures of www.antweb.org taken by a browser as a visitor (no login, GET requests only), before and after the release e3bfbeac55a8ac33e3702f399579fc0649f04b5c went live. For the review team: task tester, consistency auditor, layout critic.

### Before

No pictures yet.

Before the deploy only the changed pages are taken. For the fixed set and the tasks, the pictures before this release are the ones after the release before it: `2026-12-24-fbb48257/after/`.

### After

- Taken 2026-12-25 05:19:21 UTC, workflow run 51730817302; the page header showed commit e3bfbea at the start and e3bfbea at the end.
- 186 pictures (desktop 1,440 px and phone 390 px wide, full page, cut at 12,000 px): `after/`, one line a picture in `after/index.tsv`.
- Pages (38): home, genus, species, specimen, country, search_specimens, search_species, search_images, search_map, search_compare, search_field_guide, compare_codes, map_four_names, login, country_small, indet_specimens, indet_species, indet_images, subfamily, images, browse, adm1, bioregion, genus_list, species_list, museum, filters, classic_search, view_images_codes, big_map, big_picture, statistics, imaging, about, api, cite, endemic, introduced
- Tasks, a picture after each step (21): task_places_typed, task_places_example, task_country_adm1, task_specimens_to_species, task_box_genus, task_box_country, task_box_genus_country, task_box_code, task_classic_compare, task_genus_map, task_compare_zoom, task_view_images_show, task_download_visitor, task_filters_more, task_red_flags, task_other_families, task_compare_views, task_link_header, task_link_footer, task_link_tools, task_map_split_dot
- Controls not present, a note and not a failure (1): task_link_header phone step 2 (clicked): control not present
- Requests stopped because they were not GET or named a forbidden address: 18 (meta.json).

### What the release changed

41 files changed since fbb482576f241353a75d0b1f4e1da20df1527e5a.
- `.github/workflows/tests.yaml`
- `docs/decisions.md`
- `docs/definitions.md`
- `docs/flows/specimen-upload.md`
- `docs/numbers.md`
- `src/org/calacademy/antweb/TypeStatus.java`
- `src/org/calacademy/antweb/geolocale/Geolocale.java`
- `src/org/calacademy/antweb/home/GeolocaleDb.java`
- `src/org/calacademy/antweb/home/PlaceImageCountDb.java`
- `src/org/calacademy/antweb/home/PlaceSpecimens.java`
- `src/org/calacademy/antweb/home/PlaceTotals.java`
- `src/org/calacademy/antweb/home/ProjectDb.java`
- `src/org/calacademy/antweb/upload/TaxonWorksTransformer.java`
- `src/org/calacademy/antweb/util/CountCheck.java`
- `src/org/calacademy/antweb/util/CountInvariants.java`
- `src/org/calacademy/antweb/util/NumberChecks.java`
- `src/org/calacademy/antweb/util/PlaceCharts.java`
- `src/org/calacademy/antweb/util/UtilDataAction.java`
- `test/org/calacademy/antweb/TypeStatusDbTest.java`
- `test/org/calacademy/antweb/TypeStatusTest.java`
- `test/org/calacademy/antweb/home/PlaceEqualsSearchDbTest.java`
- `test/org/calacademy/antweb/home/PlaceImageCountDbTest.java`
- `test/org/calacademy/antweb/home/PlaceTotalsDbTest.java`
- `test/org/calacademy/antweb/home/RegionCountDbTest.java`
- `test/org/calacademy/antweb/home/TaxonTreeCountDbTest.java`
- `test/org/calacademy/antweb/upload/TaxonWorksTransformFixtureTest.java`
- `test/org/calacademy/antweb/util/CountInvariantsTest.java`
- `test/org/calacademy/antweb/util/CountRules20261028Test.java`
- `test/org/calacademy/antweb/util/CountRules20261030Test.java`
- `test/org/calacademy/antweb/util/NumberChecksTest.java`
- `test/org/calacademy/antweb/util/PlaceChartsTest.java`
- `tests/e2e/areas.toml`
- `tests/e2e/test_count_check.py`
- `tests/e2e/test_numbers_search.py`
- `tests/e2e/test_place_equals_search.py`
- `tests/e2e/test_place_image_counts.py`
- `tests/e2e/test_place_recalc.py`
- `tests/e2e/test_region_counts.py`
- `tests/e2e/test_taxonworks_type_label.py`
- `tools/release/gate.py`
- `web/overview-body.jsp`

Pages taken because they use changed files:

- home: src/org/calacademy/antweb/TypeStatus.java (every page), src/org/calacademy/antweb/home/PlaceTotals.java (every page), src/org/calacademy/antweb/home/ProjectDb.java (every page)
- genus: src/org/calacademy/antweb/TypeStatus.java (every page), src/org/calacademy/antweb/home/PlaceTotals.java (every page), src/org/calacademy/antweb/home/ProjectDb.java (every page), src/org/calacademy/antweb/upload/TaxonWorksTransformer.java
- species: src/org/calacademy/antweb/TypeStatus.java (every page), src/org/calacademy/antweb/home/PlaceImageCountDb.java, src/org/calacademy/antweb/home/PlaceTotals.java (every page), src/org/calacademy/antweb/home/ProjectDb.java (every page), src/org/calacademy/antweb/upload/TaxonWorksTransformer.java
- specimen: src/org/calacademy/antweb/TypeStatus.java (every page), src/org/calacademy/antweb/home/PlaceImageCountDb.java, src/org/calacademy/antweb/home/PlaceSpecimens.java, src/org/calacademy/antweb/home/PlaceTotals.java (every page), src/org/calacademy/antweb/home/ProjectDb.java (every page)
- country: src/org/calacademy/antweb/TypeStatus.java (every page), src/org/calacademy/antweb/geolocale/Geolocale.java, src/org/calacademy/antweb/home/GeolocaleDb.java, src/org/calacademy/antweb/home/PlaceTotals.java (every page), src/org/calacademy/antweb/home/ProjectDb.java (every page), web/overview-body.jsp
- search_specimens: src/org/calacademy/antweb/TypeStatus.java (every page), src/org/calacademy/antweb/home/PlaceSpecimens.java, src/org/calacademy/antweb/home/PlaceTotals.java (every page), src/org/calacademy/antweb/home/ProjectDb.java (every page)
- search_species: src/org/calacademy/antweb/TypeStatus.java (every page), src/org/calacademy/antweb/home/PlaceTotals.java (every page), src/org/calacademy/antweb/home/ProjectDb.java (every page)
- search_images: src/org/calacademy/antweb/TypeStatus.java (every page), src/org/calacademy/antweb/home/PlaceImageCountDb.java, src/org/calacademy/antweb/home/PlaceTotals.java (every page), src/org/calacademy/antweb/home/ProjectDb.java (every page)
- search_map: src/org/calacademy/antweb/TypeStatus.java (every page), src/org/calacademy/antweb/home/PlaceTotals.java (every page), src/org/calacademy/antweb/home/ProjectDb.java (every page)
- search_compare: src/org/calacademy/antweb/TypeStatus.java (every page), src/org/calacademy/antweb/home/PlaceImageCountDb.java, src/org/calacademy/antweb/home/PlaceTotals.java (every page), src/org/calacademy/antweb/home/ProjectDb.java (every page)
- search_field_guide: src/org/calacademy/antweb/TypeStatus.java (every page), src/org/calacademy/antweb/home/PlaceTotals.java (every page), src/org/calacademy/antweb/home/ProjectDb.java (every page)
- compare_codes: src/org/calacademy/antweb/TypeStatus.java (every page), src/org/calacademy/antweb/home/PlaceImageCountDb.java, src/org/calacademy/antweb/home/PlaceTotals.java (every page), src/org/calacademy/antweb/home/ProjectDb.java (every page)
- map_four_names: src/org/calacademy/antweb/TypeStatus.java (every page), src/org/calacademy/antweb/home/PlaceTotals.java (every page), src/org/calacademy/antweb/home/ProjectDb.java (every page)
- login: src/org/calacademy/antweb/TypeStatus.java (every page), src/org/calacademy/antweb/home/PlaceTotals.java (every page), src/org/calacademy/antweb/home/ProjectDb.java (every page)
- country_small: src/org/calacademy/antweb/TypeStatus.java (every page), src/org/calacademy/antweb/home/PlaceTotals.java (every page), src/org/calacademy/antweb/home/ProjectDb.java (every page), web/overview-body.jsp
- indet_specimens: src/org/calacademy/antweb/TypeStatus.java (every page), src/org/calacademy/antweb/home/PlaceTotals.java (every page), src/org/calacademy/antweb/home/ProjectDb.java (every page)
- indet_species: src/org/calacademy/antweb/TypeStatus.java (every page), src/org/calacademy/antweb/home/PlaceTotals.java (every page), src/org/calacademy/antweb/home/ProjectDb.java (every page)
- indet_images: src/org/calacademy/antweb/TypeStatus.java (every page), src/org/calacademy/antweb/home/PlaceTotals.java (every page), src/org/calacademy/antweb/home/ProjectDb.java (every page)
- subfamily: src/org/calacademy/antweb/TypeStatus.java (every page), src/org/calacademy/antweb/home/PlaceTotals.java (every page), src/org/calacademy/antweb/home/ProjectDb.java (every page), src/org/calacademy/antweb/upload/TaxonWorksTransformer.java
- images: src/org/calacademy/antweb/TypeStatus.java (every page), src/org/calacademy/antweb/home/PlaceImageCountDb.java, src/org/calacademy/antweb/home/PlaceTotals.java (every page), src/org/calacademy/antweb/home/ProjectDb.java (every page), src/org/calacademy/antweb/upload/TaxonWorksTransformer.java
- browse: src/org/calacademy/antweb/TypeStatus.java (every page), src/org/calacademy/antweb/home/PlaceSpecimens.java, src/org/calacademy/antweb/home/PlaceTotals.java (every page), src/org/calacademy/antweb/home/ProjectDb.java (every page), src/org/calacademy/antweb/upload/TaxonWorksTransformer.java
- adm1: src/org/calacademy/antweb/TypeStatus.java (every page), src/org/calacademy/antweb/geolocale/Geolocale.java, src/org/calacademy/antweb/home/GeolocaleDb.java, src/org/calacademy/antweb/home/PlaceTotals.java (every page), src/org/calacademy/antweb/home/ProjectDb.java (every page), web/overview-body.jsp
- bioregion: src/org/calacademy/antweb/TypeStatus.java (every page), src/org/calacademy/antweb/geolocale/Geolocale.java, src/org/calacademy/antweb/home/GeolocaleDb.java, src/org/calacademy/antweb/home/PlaceTotals.java (every page), src/org/calacademy/antweb/home/ProjectDb.java (every page), web/overview-body.jsp
- genus_list: src/org/calacademy/antweb/TypeStatus.java (every page), src/org/calacademy/antweb/geolocale/Geolocale.java, src/org/calacademy/antweb/home/GeolocaleDb.java, src/org/calacademy/antweb/home/PlaceTotals.java (every page), src/org/calacademy/antweb/home/ProjectDb.java (every page), src/org/calacademy/antweb/upload/TaxonWorksTransformer.java
- species_list: src/org/calacademy/antweb/TypeStatus.java (every page), src/org/calacademy/antweb/geolocale/Geolocale.java, src/org/calacademy/antweb/home/GeolocaleDb.java, src/org/calacademy/antweb/home/PlaceTotals.java (every page), src/org/calacademy/antweb/home/ProjectDb.java (every page), src/org/calacademy/antweb/upload/TaxonWorksTransformer.java
- museum: src/org/calacademy/antweb/TypeStatus.java (every page), src/org/calacademy/antweb/geolocale/Geolocale.java, src/org/calacademy/antweb/home/GeolocaleDb.java, src/org/calacademy/antweb/home/PlaceTotals.java (every page), src/org/calacademy/antweb/home/ProjectDb.java (every page), web/overview-body.jsp
- filters: src/org/calacademy/antweb/TypeStatus.java (every page), src/org/calacademy/antweb/home/PlaceTotals.java (every page), src/org/calacademy/antweb/home/ProjectDb.java (every page)
- classic_search: src/org/calacademy/antweb/TypeStatus.java (every page), src/org/calacademy/antweb/home/PlaceTotals.java (every page), src/org/calacademy/antweb/home/ProjectDb.java (every page)
- view_images_codes: src/org/calacademy/antweb/TypeStatus.java (every page), src/org/calacademy/antweb/home/PlaceTotals.java (every page), src/org/calacademy/antweb/home/ProjectDb.java (every page)
- big_map: src/org/calacademy/antweb/TypeStatus.java (every page), src/org/calacademy/antweb/home/PlaceSpecimens.java, src/org/calacademy/antweb/home/PlaceTotals.java (every page), src/org/calacademy/antweb/home/ProjectDb.java (every page)
- big_picture: src/org/calacademy/antweb/TypeStatus.java (every page), src/org/calacademy/antweb/home/PlaceImageCountDb.java, src/org/calacademy/antweb/home/PlaceTotals.java (every page), src/org/calacademy/antweb/home/ProjectDb.java (every page)
- statistics: src/org/calacademy/antweb/TypeStatus.java (every page), src/org/calacademy/antweb/home/PlaceTotals.java (every page), src/org/calacademy/antweb/home/ProjectDb.java (every page)
- imaging: src/org/calacademy/antweb/TypeStatus.java (every page), src/org/calacademy/antweb/home/PlaceTotals.java (every page), src/org/calacademy/antweb/home/ProjectDb.java (every page)
- about: src/org/calacademy/antweb/TypeStatus.java (every page), src/org/calacademy/antweb/home/PlaceTotals.java (every page), src/org/calacademy/antweb/home/ProjectDb.java (every page)
- api: src/org/calacademy/antweb/TypeStatus.java (every page), src/org/calacademy/antweb/home/PlaceTotals.java (every page), src/org/calacademy/antweb/home/ProjectDb.java (every page)
- cite: src/org/calacademy/antweb/TypeStatus.java (every page), src/org/calacademy/antweb/home/PlaceTotals.java (every page), src/org/calacademy/antweb/home/ProjectDb.java (every page)
- endemic: src/org/calacademy/antweb/TypeStatus.java (every page), src/org/calacademy/antweb/geolocale/Geolocale.java, src/org/calacademy/antweb/home/GeolocaleDb.java, src/org/calacademy/antweb/home/PlaceTotals.java (every page), src/org/calacademy/antweb/home/ProjectDb.java (every page)
- introduced: src/org/calacademy/antweb/TypeStatus.java (every page), src/org/calacademy/antweb/geolocale/Geolocale.java, src/org/calacademy/antweb/home/GeolocaleDb.java, src/org/calacademy/antweb/home/PlaceTotals.java (every page), src/org/calacademy/antweb/home/ProjectDb.java (every page)

**Not taken (cap of 20 pages beyond the fixed set):** daily_update, not_found

**Changed files with no example page (ask for one with the input `extra`):**

- `src/org/calacademy/antweb/util/UtilDataAction.java`: the action of /utilData.do, of which no example page is listed

### One more page or click

`gh api -X POST repos/calacademy-research/antweb/actions/workflows/prod-review-shots.yaml/dispatches -f ref=master -f 'inputs[label]=after' -f 'inputs[sha]=e3bfbeac55a8ac33e3702f399579fc0649f04b5c' -f 'inputs[extra]=["/about.do"]'`

`extra` is a JSON list: an address ("/page.do?x=1"), or a list of steps (`[{"do":"goto","path":"/filters.do"},{"do":"click","sel":"#af_submit"}]`); `only` takes page and task keys. The pictures land in `2026-12-25-e3bfbeac/after/more-<run>/`.

