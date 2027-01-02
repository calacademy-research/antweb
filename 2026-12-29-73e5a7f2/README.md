# Release 73e5a7f2

Pictures of www.antweb.org taken by a browser as a visitor (no login, GET requests only), before and after the release 73e5a7f2fd9a36d46b4aef4bdc1699626d87a05f went live. For the review team: task tester, consistency auditor, layout critic.

### Before

No pictures yet.

Before the deploy only the changed pages are taken. For the fixed set and the tasks, the pictures before this release are the ones after the release before it: `2026-12-29-368b26f5/after/`.

### After

- Taken 2026-12-29 15:52:40 UTC, workflow run 52556965662; the page header showed commit 73e5a7f at the start and 73e5a7f at the end.
- 148 pictures (desktop 1,440 px and phone 390 px wide, full page, cut at 12,000 px): `after/`, one line a picture in `after/index.tsv`.
- Pages (19): home, genus, species, specimen, country, search_specimens, search_species, search_images, search_map, search_compare, search_field_guide, compare_codes, map_four_names, login, country_small, indet_specimens, indet_species, indet_images, big_map
- Tasks, a picture after each step (21): task_places_typed, task_places_example, task_country_adm1, task_specimens_to_species, task_box_genus, task_box_country, task_box_genus_country, task_box_code, task_classic_compare, task_genus_map, task_compare_zoom, task_view_images_show, task_download_visitor, task_filters_more, task_red_flags, task_other_families, task_compare_views, task_link_header, task_link_footer, task_link_tools, task_map_split_dot
- **Failed (4):** specimen desktop step 1 (goto): MAP NOT DRAWN after 30 s (no tiles or no dots); big_map desktop step 1 (goto): MAP NOT DRAWN after 30 s (no tiles or no dots); specimen phone step 1 (goto): MAP NOT DRAWN after 30 s (no tiles or no dots); big_map phone step 1 (goto): MAP NOT DRAWN after 30 s (no tiles or no dots)
- Controls not present, a note and not a failure (1): task_link_header phone step 2 (clicked): control not present
- Requests stopped because they were not GET or named a forbidden address: 18 (meta.json).

### What the release changed

5 files changed since 368b26f5a5e49d65cb042cbbc7b1f66df1404115.
- `.github/workflows/tests.yaml`
- `docs/flows/nightly.md`
- `src/org/calacademy/antweb/home/ObjectMapDb.java`
- `test/org/calacademy/antweb/home/GroupMapsDbTest.java`
- `tests/unit/test_map_counts.py`

Pages taken because they use changed files:

- genus: src/org/calacademy/antweb/home/ObjectMapDb.java
- species: src/org/calacademy/antweb/home/ObjectMapDb.java
- specimen: src/org/calacademy/antweb/home/ObjectMapDb.java
- search_map: src/org/calacademy/antweb/home/ObjectMapDb.java
- map_four_names: src/org/calacademy/antweb/home/ObjectMapDb.java
- big_map: src/org/calacademy/antweb/home/ObjectMapDb.java

### One more page or click

`gh api -X POST repos/calacademy-research/antweb/actions/workflows/prod-review-shots.yaml/dispatches -f ref=master -f 'inputs[label]=after' -f 'inputs[sha]=73e5a7f2fd9a36d46b4aef4bdc1699626d87a05f' -f 'inputs[extra]=["/about.do"]'`

`extra` is a JSON list: an address ("/page.do?x=1"), or a list of steps (`[{"do":"goto","path":"/filters.do"},{"do":"click","sel":"#af_submit"}]`); `only` takes page and task keys. The pictures land in `2026-12-29-73e5a7f2/after/more-<run>/`.

