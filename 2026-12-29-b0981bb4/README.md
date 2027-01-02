# Release b0981bb4

Pictures of www.antweb.org taken by a browser as a visitor (no login, GET requests only), before and after the release b0981bb480b941373efb2e54673d17c930b6aa93 went live. For the review team: task tester, consistency auditor, layout critic.

### Before

No pictures yet.

Before the deploy only the changed pages are taken. For the fixed set and the tasks, the pictures before this release are the ones after the release before it: `2026-12-29-73e5a7f2/after/`.

### After

- Taken 2026-12-29 22:45:21 UTC, workflow run 52630129510; the page header showed commit b0981bb at the start and b0981bb at the end.
- 186 pictures (desktop 1,440 px and phone 390 px wide, full page, cut at 12,000 px): `after/`, one line a picture in `after/index.tsv`.
- Pages (38): home, genus, species, specimen, country, search_specimens, search_species, search_images, search_map, search_compare, search_field_guide, compare_codes, map_four_names, login, country_small, indet_specimens, indet_species, indet_images, subfamily, images, browse, adm1, bioregion, genus_list, species_list, museum, filters, classic_search, view_images_codes, big_map, big_picture, statistics, imaging, about, api, cite, endemic, introduced
- Tasks, a picture after each step (21): task_places_typed, task_places_example, task_country_adm1, task_specimens_to_species, task_box_genus, task_box_country, task_box_genus_country, task_box_code, task_classic_compare, task_genus_map, task_compare_zoom, task_view_images_show, task_download_visitor, task_filters_more, task_red_flags, task_other_families, task_compare_views, task_link_header, task_link_footer, task_link_tools, task_map_split_dot
- **Failed (4):** specimen desktop step 1 (goto): MAP NOT DRAWN after 30 s (no tiles or no dots); big_map desktop step 1 (goto): MAP NOT DRAWN after 30 s (no tiles or no dots); specimen phone step 1 (goto): MAP NOT DRAWN after 30 s (no tiles or no dots); big_map phone step 1 (goto): MAP NOT DRAWN after 30 s (no tiles or no dots)
- Controls not present, a note and not a failure (1): task_link_header phone step 2 (clicked): control not present
- Requests stopped because they were not GET or named a forbidden address: 18 (meta.json).

### What the release changed

56 files changed since 73e5a7f2fd9a36d46b4aef4bdc1699626d87a05f.
- `.github/workflows/tests.yaml`
- `docs/decisions.md`
- `docs/definitions.md`
- `docs/flows/specimen-and-image-pages.md`
- `docs/numbers.md`
- `src/org/calacademy/antweb/BrowseAction.java`
- `src/org/calacademy/antweb/Collection.java`
- `src/org/calacademy/antweb/CollectionAction.java`
- `src/org/calacademy/antweb/Locality.java`
- `src/org/calacademy/antweb/TaxonPages.java`
- `src/org/calacademy/antweb/curate/OutlierReviewAction.java`
- `src/org/calacademy/antweb/home/CollectionDb.java`
- `src/org/calacademy/antweb/home/LocalityDb.java`
- `src/org/calacademy/antweb/search/ResultCounts.java`
- `src/org/calacademy/antweb/search/SearchAction.java`
- `src/org/calacademy/antweb/upload/GarbledText.java`
- `src/org/calacademy/antweb/upload/SpecimenUploadParse.java`
- `src/org/calacademy/antweb/upload/UploadReportPage.java`
- `src/org/calacademy/antweb/util/CountCheckAction.java`
- `src/org/calacademy/antweb/util/NotFound.java`
- `src/org/calacademy/antweb/util/SpecimenShow.java`
- `test/org/calacademy/antweb/TaxonPagesTest.java`
- `test/org/calacademy/antweb/curate/OutlierReviewActionTest.java`
- `test/org/calacademy/antweb/search/ResultCountsTest.java`
- `test/org/calacademy/antweb/upload/GarbledTextTest.java`
- `test/org/calacademy/antweb/upload/IslandParseLineTest.java`
- `test/org/calacademy/antweb/upload/UploadReportPageTest.java`
- `test/org/calacademy/antweb/util/CountCheckTest.java`
- `test/org/calacademy/antweb/util/NotFoundTest.java`
- `test/org/calacademy/antweb/util/SpecimenShowTest.java`
- `tests/e2e/test_browser.py`
- `tests/e2e/test_compare_images.py`
- `tests/e2e/test_field_guide_compare.py`
- `tests/e2e/test_login_needed.py`
- `tests/e2e/test_numbers_images.py`
- `tests/e2e/test_numbers_search.py`
- `tests/e2e/test_possible_outliers_answers.py`
- `tests/e2e/test_specimen_pages.py`
- `tests/e2e/test_taxon_pages.py`
- `tests/unit/test_compare_images_move_one.py`
- `tests/unit/test_download_guards.py`
- `tests/unit/test_field_guide_options.py`
- `tests/unit/test_names_switch.py`
- `tests/unit/test_numbers_search_fixes.py`
- `tests/unit/test_review_554.py`
- `tests/unit/test_review_round_two.py`
- `tests/unit/test_taxon_page_tools.py`
- `tests/unit/test_taxon_pages_review.py`
- `web/collection-body.jsp`
- `web/common/pageToolLinks.jsp`
- `web/documentation/howAntWebCounts-body.jsp`
- `web/locality-body.jsp`
- `web/search/compareImages-body.jsp`
- `web/search/fieldGuide-body.jsp`
- `web/search/namesSwitch.jsp`
- `web/tools-body.jsp`

Pages taken because they use changed files:

- home: src/org/calacademy/antweb/Collection.java (every page), src/org/calacademy/antweb/Locality.java (every page), src/org/calacademy/antweb/home/CollectionDb.java (every page), src/org/calacademy/antweb/home/LocalityDb.java (every page)
- genus: src/org/calacademy/antweb/BrowseAction.java, src/org/calacademy/antweb/Collection.java (every page), src/org/calacademy/antweb/Locality.java (every page), src/org/calacademy/antweb/TaxonPages.java, src/org/calacademy/antweb/home/CollectionDb.java (every page), src/org/calacademy/antweb/home/LocalityDb.java (every page) ...
- species: src/org/calacademy/antweb/BrowseAction.java, src/org/calacademy/antweb/Collection.java (every page), src/org/calacademy/antweb/Locality.java (every page), src/org/calacademy/antweb/TaxonPages.java, src/org/calacademy/antweb/home/CollectionDb.java (every page), src/org/calacademy/antweb/home/LocalityDb.java (every page) ...
- specimen: src/org/calacademy/antweb/Collection.java (every page), src/org/calacademy/antweb/Locality.java (every page), src/org/calacademy/antweb/home/CollectionDb.java (every page), src/org/calacademy/antweb/home/LocalityDb.java (every page), src/org/calacademy/antweb/upload/SpecimenUploadParse.java, src/org/calacademy/antweb/util/SpecimenShow.java
- country: src/org/calacademy/antweb/Collection.java (every page), src/org/calacademy/antweb/Locality.java (every page), src/org/calacademy/antweb/home/CollectionDb.java (every page), src/org/calacademy/antweb/home/LocalityDb.java (every page)
- search_specimens: src/org/calacademy/antweb/Collection.java (every page), src/org/calacademy/antweb/Locality.java (every page), src/org/calacademy/antweb/home/CollectionDb.java (every page), src/org/calacademy/antweb/home/LocalityDb.java (every page), src/org/calacademy/antweb/search/ResultCounts.java, src/org/calacademy/antweb/search/SearchAction.java ...
- search_species: src/org/calacademy/antweb/Collection.java (every page), src/org/calacademy/antweb/Locality.java (every page), src/org/calacademy/antweb/home/CollectionDb.java (every page), src/org/calacademy/antweb/home/LocalityDb.java (every page), src/org/calacademy/antweb/search/ResultCounts.java, src/org/calacademy/antweb/search/SearchAction.java ...
- search_images: src/org/calacademy/antweb/Collection.java (every page), src/org/calacademy/antweb/Locality.java (every page), src/org/calacademy/antweb/home/CollectionDb.java (every page), src/org/calacademy/antweb/home/LocalityDb.java (every page), src/org/calacademy/antweb/search/ResultCounts.java, src/org/calacademy/antweb/search/SearchAction.java ...
- search_map: src/org/calacademy/antweb/Collection.java (every page), src/org/calacademy/antweb/Locality.java (every page), src/org/calacademy/antweb/home/CollectionDb.java (every page), src/org/calacademy/antweb/home/LocalityDb.java (every page), src/org/calacademy/antweb/search/ResultCounts.java, src/org/calacademy/antweb/search/SearchAction.java ...
- search_compare: src/org/calacademy/antweb/Collection.java (every page), src/org/calacademy/antweb/Locality.java (every page), src/org/calacademy/antweb/home/CollectionDb.java (every page), src/org/calacademy/antweb/home/LocalityDb.java (every page), src/org/calacademy/antweb/search/ResultCounts.java, src/org/calacademy/antweb/search/SearchAction.java ...
- search_field_guide: src/org/calacademy/antweb/Collection.java (every page), src/org/calacademy/antweb/Locality.java (every page), src/org/calacademy/antweb/home/CollectionDb.java (every page), src/org/calacademy/antweb/home/LocalityDb.java (every page), src/org/calacademy/antweb/search/ResultCounts.java, src/org/calacademy/antweb/search/SearchAction.java ...
- compare_codes: src/org/calacademy/antweb/Collection.java (every page), src/org/calacademy/antweb/Locality.java (every page), src/org/calacademy/antweb/home/CollectionDb.java (every page), src/org/calacademy/antweb/home/LocalityDb.java (every page), src/org/calacademy/antweb/search/ResultCounts.java, src/org/calacademy/antweb/search/SearchAction.java ...
- map_four_names: src/org/calacademy/antweb/Collection.java (every page), src/org/calacademy/antweb/Locality.java (every page), src/org/calacademy/antweb/home/CollectionDb.java (every page), src/org/calacademy/antweb/home/LocalityDb.java (every page), src/org/calacademy/antweb/search/ResultCounts.java, src/org/calacademy/antweb/search/SearchAction.java ...
- login: src/org/calacademy/antweb/Collection.java (every page), src/org/calacademy/antweb/Locality.java (every page), src/org/calacademy/antweb/home/CollectionDb.java (every page), src/org/calacademy/antweb/home/LocalityDb.java (every page)
- country_small: src/org/calacademy/antweb/Collection.java (every page), src/org/calacademy/antweb/Locality.java (every page), src/org/calacademy/antweb/home/CollectionDb.java (every page), src/org/calacademy/antweb/home/LocalityDb.java (every page)
- indet_specimens: src/org/calacademy/antweb/Collection.java (every page), src/org/calacademy/antweb/Locality.java (every page), src/org/calacademy/antweb/home/CollectionDb.java (every page), src/org/calacademy/antweb/home/LocalityDb.java (every page), src/org/calacademy/antweb/search/SearchAction.java, web/search/compareImages-body.jsp ...
- indet_species: src/org/calacademy/antweb/Collection.java (every page), src/org/calacademy/antweb/Locality.java (every page), src/org/calacademy/antweb/home/CollectionDb.java (every page), src/org/calacademy/antweb/home/LocalityDb.java (every page), src/org/calacademy/antweb/search/SearchAction.java, web/search/compareImages-body.jsp ...
- indet_images: src/org/calacademy/antweb/Collection.java (every page), src/org/calacademy/antweb/Locality.java (every page), src/org/calacademy/antweb/home/CollectionDb.java (every page), src/org/calacademy/antweb/home/LocalityDb.java (every page), src/org/calacademy/antweb/search/SearchAction.java, web/search/compareImages-body.jsp ...
- subfamily: src/org/calacademy/antweb/BrowseAction.java, src/org/calacademy/antweb/Collection.java (every page), src/org/calacademy/antweb/Locality.java (every page), src/org/calacademy/antweb/TaxonPages.java, src/org/calacademy/antweb/home/CollectionDb.java (every page), src/org/calacademy/antweb/home/LocalityDb.java (every page) ...
- images: src/org/calacademy/antweb/BrowseAction.java, src/org/calacademy/antweb/Collection.java (every page), src/org/calacademy/antweb/Locality.java (every page), src/org/calacademy/antweb/TaxonPages.java, src/org/calacademy/antweb/home/CollectionDb.java (every page), src/org/calacademy/antweb/home/LocalityDb.java (every page) ...
- browse: src/org/calacademy/antweb/BrowseAction.java, src/org/calacademy/antweb/Collection.java (every page), src/org/calacademy/antweb/Locality.java (every page), src/org/calacademy/antweb/TaxonPages.java, src/org/calacademy/antweb/home/CollectionDb.java (every page), src/org/calacademy/antweb/home/LocalityDb.java (every page) ...
- adm1: src/org/calacademy/antweb/Collection.java (every page), src/org/calacademy/antweb/Locality.java (every page), src/org/calacademy/antweb/home/CollectionDb.java (every page), src/org/calacademy/antweb/home/LocalityDb.java (every page)
- bioregion: src/org/calacademy/antweb/Collection.java (every page), src/org/calacademy/antweb/Locality.java (every page), src/org/calacademy/antweb/home/CollectionDb.java (every page), src/org/calacademy/antweb/home/LocalityDb.java (every page)
- genus_list: src/org/calacademy/antweb/Collection.java (every page), src/org/calacademy/antweb/Locality.java (every page), src/org/calacademy/antweb/TaxonPages.java, src/org/calacademy/antweb/home/CollectionDb.java (every page), src/org/calacademy/antweb/home/LocalityDb.java (every page)
- species_list: src/org/calacademy/antweb/Collection.java (every page), src/org/calacademy/antweb/Locality.java (every page), src/org/calacademy/antweb/TaxonPages.java, src/org/calacademy/antweb/home/CollectionDb.java (every page), src/org/calacademy/antweb/home/LocalityDb.java (every page)
- museum: src/org/calacademy/antweb/Collection.java (every page), src/org/calacademy/antweb/Locality.java (every page), src/org/calacademy/antweb/home/CollectionDb.java (every page), src/org/calacademy/antweb/home/LocalityDb.java (every page)
- filters: src/org/calacademy/antweb/Collection.java (every page), src/org/calacademy/antweb/Locality.java (every page), src/org/calacademy/antweb/home/CollectionDb.java (every page), src/org/calacademy/antweb/home/LocalityDb.java (every page), src/org/calacademy/antweb/search/ResultCounts.java
- classic_search: src/org/calacademy/antweb/Collection.java (every page), src/org/calacademy/antweb/Locality.java (every page), src/org/calacademy/antweb/home/CollectionDb.java (every page), src/org/calacademy/antweb/home/LocalityDb.java (every page), src/org/calacademy/antweb/search/ResultCounts.java
- view_images_codes: src/org/calacademy/antweb/Collection.java (every page), src/org/calacademy/antweb/Locality.java (every page), src/org/calacademy/antweb/home/CollectionDb.java (every page), src/org/calacademy/antweb/home/LocalityDb.java (every page), src/org/calacademy/antweb/search/ResultCounts.java, src/org/calacademy/antweb/search/SearchAction.java ...
- big_map: src/org/calacademy/antweb/Collection.java (every page), src/org/calacademy/antweb/Locality.java (every page), src/org/calacademy/antweb/home/CollectionDb.java (every page), src/org/calacademy/antweb/home/LocalityDb.java (every page), src/org/calacademy/antweb/upload/SpecimenUploadParse.java, src/org/calacademy/antweb/util/SpecimenShow.java
- big_picture: src/org/calacademy/antweb/Collection.java (every page), src/org/calacademy/antweb/Locality.java (every page), src/org/calacademy/antweb/home/CollectionDb.java (every page), src/org/calacademy/antweb/home/LocalityDb.java (every page)
- statistics: src/org/calacademy/antweb/Collection.java (every page), src/org/calacademy/antweb/Locality.java (every page), src/org/calacademy/antweb/home/CollectionDb.java (every page), src/org/calacademy/antweb/home/LocalityDb.java (every page)
- imaging: src/org/calacademy/antweb/Collection.java (every page), src/org/calacademy/antweb/Locality.java (every page), src/org/calacademy/antweb/home/CollectionDb.java (every page), src/org/calacademy/antweb/home/LocalityDb.java (every page)
- about: src/org/calacademy/antweb/Collection.java (every page), src/org/calacademy/antweb/Locality.java (every page), src/org/calacademy/antweb/home/CollectionDb.java (every page), src/org/calacademy/antweb/home/LocalityDb.java (every page)
- api: src/org/calacademy/antweb/Collection.java (every page), src/org/calacademy/antweb/Locality.java (every page), src/org/calacademy/antweb/home/CollectionDb.java (every page), src/org/calacademy/antweb/home/LocalityDb.java (every page)
- cite: src/org/calacademy/antweb/Collection.java (every page), src/org/calacademy/antweb/Locality.java (every page), src/org/calacademy/antweb/home/CollectionDb.java (every page), src/org/calacademy/antweb/home/LocalityDb.java (every page)
- endemic: src/org/calacademy/antweb/Collection.java (every page), src/org/calacademy/antweb/Locality.java (every page), src/org/calacademy/antweb/home/CollectionDb.java (every page), src/org/calacademy/antweb/home/LocalityDb.java (every page)
- introduced: src/org/calacademy/antweb/Collection.java (every page), src/org/calacademy/antweb/Locality.java (every page), src/org/calacademy/antweb/home/CollectionDb.java (every page), src/org/calacademy/antweb/home/LocalityDb.java (every page)

**Not taken (cap of 20 pages beyond the fixed set):** daily_update, not_found

**Changed files with no example page (ask for one with the input `extra`):**

- `src/org/calacademy/antweb/CollectionAction.java`: the action of /collection.do, of which no example page is listed
- `src/org/calacademy/antweb/util/CountCheckAction.java`: the action of /countCheck.do, of which no example page is listed
- `web/collection-body.jsp`: used by /collection.do, /prepareCompareResults.do, of which no example page is listed
- `web/documentation/howAntWebCounts-body.jsp`: no page that uses it was found
- `web/locality-body.jsp`: used by /locality.do, of which no example page is listed
- `web/search/namesSwitch.jsp`: no page that uses it was found
- `web/tools-body.jsp`: used by /tools.do, of which no example page is listed

### One more page or click

`gh api -X POST repos/calacademy-research/antweb/actions/workflows/prod-review-shots.yaml/dispatches -f ref=master -f 'inputs[label]=after' -f 'inputs[sha]=b0981bb480b941373efb2e54673d17c930b6aa93' -f 'inputs[extra]=["/about.do"]'`

`extra` is a JSON list: an address ("/page.do?x=1"), or a list of steps (`[{"do":"goto","path":"/filters.do"},{"do":"click","sel":"#af_submit"}]`); `only` takes page and task keys. The pictures land in `2026-12-29-b0981bb4/after/more-<run>/`.

