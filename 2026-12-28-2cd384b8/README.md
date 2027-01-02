# Release 2cd384b8

Pictures of www.antweb.org taken by a browser as a visitor (no login, GET requests only), before and after the release 2cd384b868f4666e11cd836358457dd6833de34e went live. For the review team: task tester, consistency auditor, layout critic.

### Before

No pictures yet.

Before the deploy only the changed pages are taken. For the fixed set and the tasks, the pictures before this release are the ones after the release before it: `2026-12-28-8b89c9fa/after/`.

### After

No pictures yet.

### What the release changed

0 files changed.

### One more page or click

`gh api -X POST repos/calacademy-research/antweb/actions/workflows/prod-review-shots.yaml/dispatches -f ref=master -f 'inputs[label]=after' -f 'inputs[sha]=2cd384b868f4666e11cd836358457dd6833de34e' -f 'inputs[extra]=["/about.do"]'`

`extra` is a JSON list: an address ("/page.do?x=1"), or a list of steps (`[{"do":"goto","path":"/filters.do"},{"do":"click","sel":"#af_submit"}]`); `only` takes page and task keys. The pictures land in `2026-12-28-2cd384b8/after/more-<run>/`.

