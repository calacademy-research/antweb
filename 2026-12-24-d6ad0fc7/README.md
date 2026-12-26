# Release d6ad0fc7

Pictures of www.antweb.org taken by a browser as a visitor (no login, GET requests only), before and after the release d6ad0fc78ebe02ee6d98317846e9d6bdbb056e0b went live. For the review team: task tester, consistency auditor, layout critic.

### Before

No pictures yet.

Before the deploy only the changed pages are taken. For the fixed set and the tasks, the pictures before this release are the ones after the release before it: `2026-12-24-8c1b3ac2/after/`.

### After

- Taken 2026-12-24 22:59:48 UTC, workflow run 51682459503; the page header showed commit d6ad0fc at the start and d6ad0fc at the end.
- 186 pictures (desktop 1,440 px and phone 390 px wide, full page, cut at 12,000 px): `after/`, one line a picture in `after/index.tsv`.
- Pages (38): home, genus, species, specimen, country, search_specimens, search_species, search_images, search_map, search_compare, search_field_guide, compare_codes, map_four_names, login, country_small, indet_specimens, indet_species, indet_images, subfamily, images, browse, adm1, bioregion, genus_list, species_list, museum, filters, classic_search, view_images_codes, big_map, big_picture, statistics, imaging, about, api, cite, endemic, introduced
- Tasks, a picture after each step (21): task_places_typed, task_places_example, task_country_adm1, task_specimens_to_species, task_box_genus, task_box_country, task_box_genus_country, task_box_code, task_classic_compare, task_genus_map, task_compare_zoom, task_view_images_show, task_download_visitor, task_filters_more, task_red_flags, task_other_families, task_compare_views, task_link_header, task_link_footer, task_link_tools, task_map_split_dot
- Controls not present, a note and not a failure (1): task_link_header phone step 2 (clicked): control not present
- Requests stopped because they were not GET or named a forbidden address: 18 (meta.json).

### What the release changed

54 files changed since a7d8d1212a7b57878a9e01ddd48e3396329f0735.
- `.github/workflows/tests.yaml`
- `src/org/calacademy/antweb/Species.java`
- `src/org/calacademy/antweb/Specimen.java`
- `src/org/calacademy/antweb/Taxon.java`
- `src/org/calacademy/antweb/TaxonPages.java`
- `src/org/calacademy/antweb/TypeStatus.java`
- `src/org/calacademy/antweb/home/TaxonDb.java`
- `src/org/calacademy/antweb/search/AdvancedSearch.java`
- `src/org/calacademy/antweb/search/AdvancedSearchAction.java`
- `src/org/calacademy/antweb/search/AdvancedSearchForm.java`
- `src/org/calacademy/antweb/search/GenericSearch.java`
- `src/org/calacademy/antweb/search/GenericSearchResults.java`
- `src/org/calacademy/antweb/search/SearchAction.java`
- `src/org/calacademy/antweb/search/SearchParameters.java`
- `src/org/calacademy/antweb/search/SearchTally.java`
- `src/org/calacademy/antweb/search/TaxonTable.java`
- `src/org/calacademy/antweb/search/TypeOf.java`
- `src/org/calacademy/antweb/search/TypeSearch.java`
- `src/org/calacademy/antweb/util/SpecimenShow.java`
- `test/org/calacademy/antweb/SpecimenSummaryWordsTest.java`
- `test/org/calacademy/antweb/TaxonPagesTest.java`
- `test/org/calacademy/antweb/TypeNameMarkTest.java`
- `test/org/calacademy/antweb/TypeStatusDbTest.java`
- `test/org/calacademy/antweb/TypeStatusSqlCheck.java`
- `test/org/calacademy/antweb/TypeStatusTest.java`
- `test/org/calacademy/antweb/search/RedFlagDefaultDbTest.java`
- `test/org/calacademy/antweb/search/ResultViewsTest.java`
- `test/org/calacademy/antweb/search/TaxonTableTest.java`
- `test/org/calacademy/antweb/search/TypeOfSearchTest.java`
- `test/org/calacademy/antweb/util/SpecimenShowTest.java`
- `tests/e2e/areas.toml`
- `tests/e2e/test_download_guards.py`
- `tests/e2e/test_downloads_need_login.py`
- `tests/e2e/test_species_table.py`
- `tests/e2e/test_type_review.py`
- `tests/unit/test_dates_shown.py`
- `tests/unit/test_phone_width_pages.py`
- `tests/unit/test_release_gate.py`
- `tests/unit/test_specimen_page_show.py`
- `tests/unit/test_type_of_search.py`
- `tools/release/gate.py`
- `web/common/isType.jsp`
- `web/common/taxonTitle.jsp`
- `web/common/typeReviewNote.jsp`
- `web/dynamicMap-body.jsp`
- `web/imagePage-body.jsp`
- `web/overview-body.jsp`
- `web/search/advancedSearchResultsByTaxon-body.jsp`
- `web/search/filters-body.jsp`
- `web/showBrowse-body.jsp`
- `web/specimen-body.jsp`
- `web/specimenImages-body.jsp`
- `web/specimenReport.jsp`
- `web/taxonPage-body.jsp`

Pages taken because they use changed files:

- home: src/org/calacademy/antweb/TypeStatus.java (every page)
- genus: src/org/calacademy/antweb/Species.java, src/org/calacademy/antweb/Taxon.java, src/org/calacademy/antweb/TaxonPages.java, src/org/calacademy/antweb/TypeStatus.java (every page), src/org/calacademy/antweb/home/TaxonDb.java, web/common/taxonTitle.jsp ...
- species: src/org/calacademy/antweb/Species.java, src/org/calacademy/antweb/Taxon.java, src/org/calacademy/antweb/TaxonPages.java, src/org/calacademy/antweb/TypeStatus.java (every page), src/org/calacademy/antweb/home/TaxonDb.java, web/common/taxonTitle.jsp ...
- specimen: src/org/calacademy/antweb/Specimen.java, src/org/calacademy/antweb/TypeStatus.java (every page), src/org/calacademy/antweb/util/SpecimenShow.java, web/common/taxonTitle.jsp, web/specimen-body.jsp
- country: src/org/calacademy/antweb/TypeStatus.java (every page), web/overview-body.jsp
- search_specimens: src/org/calacademy/antweb/Specimen.java, src/org/calacademy/antweb/TypeStatus.java (every page), src/org/calacademy/antweb/search/AdvancedSearch.java, src/org/calacademy/antweb/search/AdvancedSearchAction.java, src/org/calacademy/antweb/search/AdvancedSearchForm.java, src/org/calacademy/antweb/search/GenericSearch.java ...
- search_species: src/org/calacademy/antweb/TypeStatus.java (every page), src/org/calacademy/antweb/search/AdvancedSearch.java, src/org/calacademy/antweb/search/AdvancedSearchAction.java, src/org/calacademy/antweb/search/AdvancedSearchForm.java, src/org/calacademy/antweb/search/GenericSearch.java, src/org/calacademy/antweb/search/GenericSearchResults.java ...
- search_images: src/org/calacademy/antweb/TypeStatus.java (every page), src/org/calacademy/antweb/search/AdvancedSearch.java, src/org/calacademy/antweb/search/AdvancedSearchAction.java, src/org/calacademy/antweb/search/AdvancedSearchForm.java, src/org/calacademy/antweb/search/GenericSearch.java, src/org/calacademy/antweb/search/GenericSearchResults.java ...
- search_map: src/org/calacademy/antweb/TypeStatus.java (every page), src/org/calacademy/antweb/search/AdvancedSearch.java, src/org/calacademy/antweb/search/AdvancedSearchAction.java, src/org/calacademy/antweb/search/AdvancedSearchForm.java, src/org/calacademy/antweb/search/GenericSearch.java, src/org/calacademy/antweb/search/GenericSearchResults.java ...
- search_compare: src/org/calacademy/antweb/TypeStatus.java (every page), src/org/calacademy/antweb/search/AdvancedSearch.java, src/org/calacademy/antweb/search/AdvancedSearchAction.java, src/org/calacademy/antweb/search/AdvancedSearchForm.java, src/org/calacademy/antweb/search/GenericSearch.java, src/org/calacademy/antweb/search/GenericSearchResults.java ...
- search_field_guide: src/org/calacademy/antweb/TypeStatus.java (every page), src/org/calacademy/antweb/search/AdvancedSearch.java, src/org/calacademy/antweb/search/AdvancedSearchAction.java, src/org/calacademy/antweb/search/AdvancedSearchForm.java, src/org/calacademy/antweb/search/GenericSearch.java, src/org/calacademy/antweb/search/GenericSearchResults.java ...
- compare_codes: src/org/calacademy/antweb/TypeStatus.java (every page), src/org/calacademy/antweb/search/AdvancedSearch.java, src/org/calacademy/antweb/search/AdvancedSearchAction.java, src/org/calacademy/antweb/search/AdvancedSearchForm.java, src/org/calacademy/antweb/search/GenericSearch.java, src/org/calacademy/antweb/search/GenericSearchResults.java ...
- map_four_names: src/org/calacademy/antweb/TypeStatus.java (every page), src/org/calacademy/antweb/search/AdvancedSearch.java, src/org/calacademy/antweb/search/AdvancedSearchAction.java, src/org/calacademy/antweb/search/AdvancedSearchForm.java, src/org/calacademy/antweb/search/GenericSearch.java, src/org/calacademy/antweb/search/GenericSearchResults.java ...
- login: src/org/calacademy/antweb/TypeStatus.java (every page)
- country_small: src/org/calacademy/antweb/TypeStatus.java (every page), web/overview-body.jsp
- indet_specimens: src/org/calacademy/antweb/TypeStatus.java (every page), src/org/calacademy/antweb/search/SearchAction.java, web/common/taxonTitle.jsp, web/dynamicMap-body.jsp, web/search/advancedSearchResultsByTaxon-body.jsp, web/specimenReport.jsp
- indet_species: src/org/calacademy/antweb/TypeStatus.java (every page), src/org/calacademy/antweb/search/SearchAction.java, web/common/taxonTitle.jsp, web/dynamicMap-body.jsp, web/search/advancedSearchResultsByTaxon-body.jsp, web/specimenReport.jsp
- indet_images: src/org/calacademy/antweb/TypeStatus.java (every page), src/org/calacademy/antweb/search/SearchAction.java, web/common/taxonTitle.jsp, web/dynamicMap-body.jsp, web/search/advancedSearchResultsByTaxon-body.jsp, web/specimenReport.jsp
- subfamily: src/org/calacademy/antweb/Species.java, src/org/calacademy/antweb/Taxon.java, src/org/calacademy/antweb/TaxonPages.java, src/org/calacademy/antweb/TypeStatus.java (every page), src/org/calacademy/antweb/home/TaxonDb.java, web/common/taxonTitle.jsp ...
- images: src/org/calacademy/antweb/Species.java, src/org/calacademy/antweb/Taxon.java, src/org/calacademy/antweb/TaxonPages.java, src/org/calacademy/antweb/TypeStatus.java (every page), src/org/calacademy/antweb/home/TaxonDb.java, web/common/taxonTitle.jsp ...
- browse: src/org/calacademy/antweb/Species.java, src/org/calacademy/antweb/Specimen.java, src/org/calacademy/antweb/Taxon.java, src/org/calacademy/antweb/TaxonPages.java, src/org/calacademy/antweb/TypeStatus.java (every page), src/org/calacademy/antweb/home/TaxonDb.java ...
- adm1: src/org/calacademy/antweb/TypeStatus.java (every page), web/overview-body.jsp
- bioregion: src/org/calacademy/antweb/TypeStatus.java (every page), web/overview-body.jsp
- genus_list: src/org/calacademy/antweb/Species.java, src/org/calacademy/antweb/Taxon.java, src/org/calacademy/antweb/TaxonPages.java, src/org/calacademy/antweb/TypeStatus.java (every page), src/org/calacademy/antweb/home/TaxonDb.java, web/common/isType.jsp
- species_list: src/org/calacademy/antweb/Species.java, src/org/calacademy/antweb/Taxon.java, src/org/calacademy/antweb/TaxonPages.java, src/org/calacademy/antweb/TypeStatus.java (every page), src/org/calacademy/antweb/home/TaxonDb.java, web/common/isType.jsp
- museum: src/org/calacademy/antweb/TypeStatus.java (every page), web/overview-body.jsp
- filters: src/org/calacademy/antweb/TypeStatus.java (every page), src/org/calacademy/antweb/search/AdvancedSearch.java, src/org/calacademy/antweb/search/AdvancedSearchAction.java, src/org/calacademy/antweb/search/AdvancedSearchForm.java, src/org/calacademy/antweb/search/GenericSearch.java, src/org/calacademy/antweb/search/GenericSearchResults.java ...
- classic_search: src/org/calacademy/antweb/TypeStatus.java (every page), src/org/calacademy/antweb/search/AdvancedSearch.java, src/org/calacademy/antweb/search/AdvancedSearchAction.java, src/org/calacademy/antweb/search/AdvancedSearchForm.java, src/org/calacademy/antweb/search/GenericSearch.java, src/org/calacademy/antweb/search/GenericSearchResults.java ...
- view_images_codes: src/org/calacademy/antweb/TypeStatus.java (every page), src/org/calacademy/antweb/search/AdvancedSearch.java, src/org/calacademy/antweb/search/AdvancedSearchAction.java, src/org/calacademy/antweb/search/AdvancedSearchForm.java, src/org/calacademy/antweb/search/GenericSearch.java, src/org/calacademy/antweb/search/GenericSearchResults.java ...
- big_map: src/org/calacademy/antweb/Specimen.java, src/org/calacademy/antweb/TypeStatus.java (every page), src/org/calacademy/antweb/util/SpecimenShow.java, web/common/taxonTitle.jsp, web/dynamicMap-body.jsp
- big_picture: src/org/calacademy/antweb/TypeStatus.java (every page)
- statistics: src/org/calacademy/antweb/TypeStatus.java (every page)
- imaging: src/org/calacademy/antweb/TypeStatus.java (every page)
- about: src/org/calacademy/antweb/TypeStatus.java (every page)
- api: src/org/calacademy/antweb/TypeStatus.java (every page)
- cite: src/org/calacademy/antweb/TypeStatus.java (every page)
- endemic: src/org/calacademy/antweb/TypeStatus.java (every page)
- introduced: src/org/calacademy/antweb/TypeStatus.java (every page)

**Not taken (cap of 20 pages beyond the fixed set):** daily_update, not_found

**Changed files with no example page (ask for one with the input `extra`):**

- `web/common/typeReviewNote.jsp`: no page that uses it was found
- `web/specimenImages-body.jsp`: used by /specimenImages.do, of which no example page is listed

### One more page or click

`gh api -X POST repos/calacademy-research/antweb/actions/workflows/prod-review-shots.yaml/dispatches -f ref=master -f 'inputs[label]=after' -f 'inputs[sha]=d6ad0fc78ebe02ee6d98317846e9d6bdbb056e0b' -f 'inputs[extra]=["/about.do"]'`

`extra` is a JSON list: an address ("/page.do?x=1"), or a list of steps (`[{"do":"goto","path":"/filters.do"},{"do":"click","sel":"#af_submit"}]`); `only` takes page and task keys. The pictures land in `2026-12-24-d6ad0fc7/after/more-<run>/`.

