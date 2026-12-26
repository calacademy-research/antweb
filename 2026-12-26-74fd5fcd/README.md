# Release 74fd5fcd

Pictures of www.antweb.org taken by a browser as a visitor (no login, GET requests only), before and after the release 74fd5fcde66d84ef1a71c40cdac207d999dfb240 went live. For the review team: task tester, consistency auditor, layout critic.

### Before

No pictures yet.

Before the deploy only the changed pages are taken. For the fixed set and the tasks, the pictures before this release are the ones after the release before it: `2026-12-25-4e633ecc/after/`.

### After

- Taken 2026-12-26 08:39:11 UTC, workflow run 51922908524; the page header showed commit 74fd5fc at the start and 74fd5fc at the end.
- 166 pictures (desktop 1,440 px and phone 390 px wide, full page, cut at 12,000 px): `after/`, one line a picture in `after/index.tsv`.
- Pages (28): home, genus, species, specimen, country, search_specimens, search_species, search_images, search_map, search_compare, search_field_guide, compare_codes, map_four_names, login, country_small, indet_specimens, indet_species, indet_images, subfamily, images, browse, genus_list, species_list, filters, classic_search, view_images_codes, big_map, not_found
- Tasks, a picture after each step (21): task_places_typed, task_places_example, task_country_adm1, task_specimens_to_species, task_box_genus, task_box_country, task_box_genus_country, task_box_code, task_classic_compare, task_genus_map, task_compare_zoom, task_view_images_show, task_download_visitor, task_filters_more, task_red_flags, task_other_families, task_compare_views, task_link_header, task_link_footer, task_link_tools, task_map_split_dot
- Controls not present, a note and not a failure (1): task_link_header phone step 2 (clicked): control not present
- Requests stopped because they were not GET or named a forbidden address: 18 (meta.json).

### What the release changed

43 files changed since 66be475bf948d6f544472e1b1d9c283ce031e42b.
- `.github/workflows/tests.yaml`
- `docs/README.md`
- `docs/decisions.md`
- `docs/flows/specimen-upload.md`
- `docs/flows/test-gaps-uploads-nightly.md`
- `docs/taxonworks-columns.md`
- `src/org/calacademy/antweb/search/AdvancedSearch.java`
- `src/org/calacademy/antweb/search/AdvancedSearchAction.java`
- `src/org/calacademy/antweb/search/CompareImages.java`
- `src/org/calacademy/antweb/search/ResultCounts.java`
- `src/org/calacademy/antweb/search/SearchAction.java`
- `src/org/calacademy/antweb/upload/AntwebUpload.java`
- `src/org/calacademy/antweb/upload/MessageMgr.java`
- `src/org/calacademy/antweb/upload/SpeciesListUpload.java`
- `src/org/calacademy/antweb/upload/SpecimenNameUpdate.java`
- `src/org/calacademy/antweb/upload/SpecimenUploadParse.java`
- `src/org/calacademy/antweb/upload/SpellingHistoryDb.java`
- `src/org/calacademy/antweb/upload/TaxonWorksColumns.java`
- `src/org/calacademy/antweb/upload/TaxonWorksNightly.java`
- `src/org/calacademy/antweb/upload/TaxonWorksTransformer.java`
- `src/org/calacademy/antweb/upload/TaxonWorksUploader.java`
- `src/org/calacademy/antweb/upload/UploadReportPage.java`
- `src/org/calacademy/antweb/upload/UploadUtil.java`
- `src/org/calacademy/antweb/util/DateUtil.java`
- `test/org/calacademy/antweb/Decisions1029Test.java`
- `test/org/calacademy/antweb/search/ImagedSpeciesAgreeDbTest.java`
- `test/org/calacademy/antweb/search/ViewImagesCasteTest.java`
- `test/org/calacademy/antweb/upload/CsvUnquoteTest.java`
- `test/org/calacademy/antweb/upload/SpellingHistoryDbTest.java`
- `test/org/calacademy/antweb/upload/TaxonWorksColumnsTest.java`
- `test/org/calacademy/antweb/upload/TaxonWorksNightlyDecisionsTest.java`
- `test/org/calacademy/antweb/upload/TaxonWorksTransformFixtureTest.java`
- `test/org/calacademy/antweb/upload/fixtures/taxonworks-export-2026-12.tsv`
- `tests/e2e/test_browser.py`
- `tests/unit/test_code_list_one_per_species.py`
- `tests/unit/test_result_top.py`
- `tests/unit/test_review_batch_three.py`
- `tests/unit/test_taxonworks_columns_doc.py`
- `tests/unit/test_view_images_default.py`
- `tests/unit/test_view_images_one_per_species.py`
- `web/common/pageToolLinks.jsp`
- `web/search/compareImages-body.jsp`
- `web/search/searchSummary.jsp`

Pages taken because they use changed files:

- genus: src/org/calacademy/antweb/upload/SpeciesListUpload.java, src/org/calacademy/antweb/upload/TaxonWorksColumns.java, src/org/calacademy/antweb/upload/TaxonWorksNightly.java, src/org/calacademy/antweb/upload/TaxonWorksTransformer.java, src/org/calacademy/antweb/upload/TaxonWorksUploader.java, web/common/pageToolLinks.jsp
- species: src/org/calacademy/antweb/upload/SpeciesListUpload.java, src/org/calacademy/antweb/upload/TaxonWorksColumns.java, src/org/calacademy/antweb/upload/TaxonWorksNightly.java, src/org/calacademy/antweb/upload/TaxonWorksTransformer.java, src/org/calacademy/antweb/upload/TaxonWorksUploader.java, web/common/pageToolLinks.jsp
- specimen: src/org/calacademy/antweb/upload/SpecimenNameUpdate.java, src/org/calacademy/antweb/upload/SpecimenUploadParse.java
- search_specimens: src/org/calacademy/antweb/search/AdvancedSearch.java, src/org/calacademy/antweb/search/AdvancedSearchAction.java, src/org/calacademy/antweb/search/CompareImages.java, src/org/calacademy/antweb/search/ResultCounts.java, src/org/calacademy/antweb/search/SearchAction.java, src/org/calacademy/antweb/upload/SpecimenNameUpdate.java ...
- search_species: src/org/calacademy/antweb/search/AdvancedSearch.java, src/org/calacademy/antweb/search/AdvancedSearchAction.java, src/org/calacademy/antweb/search/CompareImages.java, src/org/calacademy/antweb/search/ResultCounts.java, src/org/calacademy/antweb/search/SearchAction.java, web/search/compareImages-body.jsp ...
- search_images: src/org/calacademy/antweb/search/AdvancedSearch.java, src/org/calacademy/antweb/search/AdvancedSearchAction.java, src/org/calacademy/antweb/search/CompareImages.java, src/org/calacademy/antweb/search/ResultCounts.java, src/org/calacademy/antweb/search/SearchAction.java, web/search/compareImages-body.jsp ...
- search_map: src/org/calacademy/antweb/search/AdvancedSearch.java, src/org/calacademy/antweb/search/AdvancedSearchAction.java, src/org/calacademy/antweb/search/CompareImages.java, src/org/calacademy/antweb/search/ResultCounts.java, src/org/calacademy/antweb/search/SearchAction.java, web/search/compareImages-body.jsp ...
- search_compare: src/org/calacademy/antweb/search/AdvancedSearch.java, src/org/calacademy/antweb/search/AdvancedSearchAction.java, src/org/calacademy/antweb/search/CompareImages.java, src/org/calacademy/antweb/search/ResultCounts.java, src/org/calacademy/antweb/search/SearchAction.java, web/search/compareImages-body.jsp ...
- search_field_guide: src/org/calacademy/antweb/search/AdvancedSearch.java, src/org/calacademy/antweb/search/AdvancedSearchAction.java, src/org/calacademy/antweb/search/CompareImages.java, src/org/calacademy/antweb/search/ResultCounts.java, src/org/calacademy/antweb/search/SearchAction.java, web/search/compareImages-body.jsp ...
- compare_codes: src/org/calacademy/antweb/search/AdvancedSearch.java, src/org/calacademy/antweb/search/AdvancedSearchAction.java, src/org/calacademy/antweb/search/CompareImages.java, src/org/calacademy/antweb/search/ResultCounts.java, src/org/calacademy/antweb/search/SearchAction.java, web/search/compareImages-body.jsp ...
- map_four_names: src/org/calacademy/antweb/search/AdvancedSearch.java, src/org/calacademy/antweb/search/AdvancedSearchAction.java, src/org/calacademy/antweb/search/CompareImages.java, src/org/calacademy/antweb/search/ResultCounts.java, src/org/calacademy/antweb/search/SearchAction.java, web/search/compareImages-body.jsp ...
- indet_specimens: src/org/calacademy/antweb/search/SearchAction.java, web/search/compareImages-body.jsp, web/search/searchSummary.jsp
- indet_species: src/org/calacademy/antweb/search/SearchAction.java, web/search/compareImages-body.jsp, web/search/searchSummary.jsp
- indet_images: src/org/calacademy/antweb/search/SearchAction.java, web/search/compareImages-body.jsp, web/search/searchSummary.jsp
- subfamily: src/org/calacademy/antweb/upload/SpeciesListUpload.java, src/org/calacademy/antweb/upload/TaxonWorksColumns.java, src/org/calacademy/antweb/upload/TaxonWorksNightly.java, src/org/calacademy/antweb/upload/TaxonWorksTransformer.java, src/org/calacademy/antweb/upload/TaxonWorksUploader.java, web/common/pageToolLinks.jsp
- images: src/org/calacademy/antweb/upload/SpeciesListUpload.java, src/org/calacademy/antweb/upload/TaxonWorksColumns.java, src/org/calacademy/antweb/upload/TaxonWorksNightly.java, src/org/calacademy/antweb/upload/TaxonWorksTransformer.java, src/org/calacademy/antweb/upload/TaxonWorksUploader.java, web/common/pageToolLinks.jsp
- browse: src/org/calacademy/antweb/upload/SpeciesListUpload.java, src/org/calacademy/antweb/upload/SpecimenNameUpdate.java, src/org/calacademy/antweb/upload/SpecimenUploadParse.java, src/org/calacademy/antweb/upload/TaxonWorksColumns.java, src/org/calacademy/antweb/upload/TaxonWorksNightly.java, src/org/calacademy/antweb/upload/TaxonWorksTransformer.java ...
- genus_list: src/org/calacademy/antweb/upload/SpeciesListUpload.java, src/org/calacademy/antweb/upload/TaxonWorksColumns.java, src/org/calacademy/antweb/upload/TaxonWorksNightly.java, src/org/calacademy/antweb/upload/TaxonWorksTransformer.java, src/org/calacademy/antweb/upload/TaxonWorksUploader.java
- species_list: src/org/calacademy/antweb/upload/SpeciesListUpload.java, src/org/calacademy/antweb/upload/TaxonWorksColumns.java, src/org/calacademy/antweb/upload/TaxonWorksNightly.java, src/org/calacademy/antweb/upload/TaxonWorksTransformer.java, src/org/calacademy/antweb/upload/TaxonWorksUploader.java
- filters: src/org/calacademy/antweb/search/AdvancedSearch.java, src/org/calacademy/antweb/search/AdvancedSearchAction.java, src/org/calacademy/antweb/search/CompareImages.java, src/org/calacademy/antweb/search/ResultCounts.java
- classic_search: src/org/calacademy/antweb/search/AdvancedSearch.java, src/org/calacademy/antweb/search/AdvancedSearchAction.java, src/org/calacademy/antweb/search/CompareImages.java, src/org/calacademy/antweb/search/ResultCounts.java
- view_images_codes: src/org/calacademy/antweb/search/AdvancedSearch.java, src/org/calacademy/antweb/search/AdvancedSearchAction.java, src/org/calacademy/antweb/search/CompareImages.java, src/org/calacademy/antweb/search/ResultCounts.java, src/org/calacademy/antweb/search/SearchAction.java, web/search/compareImages-body.jsp ...
- big_map: src/org/calacademy/antweb/upload/SpecimenNameUpdate.java, src/org/calacademy/antweb/upload/SpecimenUploadParse.java, web/search/searchSummary.jsp
- not_found: web/common/pageToolLinks.jsp

### One more page or click

`gh api -X POST repos/calacademy-research/antweb/actions/workflows/prod-review-shots.yaml/dispatches -f ref=master -f 'inputs[label]=after' -f 'inputs[sha]=74fd5fcde66d84ef1a71c40cdac207d999dfb240' -f 'inputs[extra]=["/about.do"]'`

`extra` is a JSON list: an address ("/page.do?x=1"), or a list of steps (`[{"do":"goto","path":"/filters.do"},{"do":"click","sel":"#af_submit"}]`); `only` takes page and task keys. The pictures land in `2026-12-26-74fd5fcd/after/more-<run>/`.

