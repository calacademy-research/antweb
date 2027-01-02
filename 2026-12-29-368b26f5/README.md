# Release 368b26f5

Pictures of www.antweb.org taken by a browser as a visitor (no login, GET requests only), before and after the release 368b26f5a5e49d65cb042cbbc7b1f66df1404115 went live. For the review team: task tester, consistency auditor, layout critic.

### Before

No pictures yet.

Before the deploy only the changed pages are taken. For the fixed set and the tasks, the pictures before this release are the ones after the release before it: `2026-12-28-2cd384b8/after/`.

### After

No pictures yet.

### What the release changed

0 files changed.

### One more page or click

`gh api -X POST repos/calacademy-research/antweb/actions/workflows/prod-review-shots.yaml/dispatches -f ref=master -f 'inputs[label]=after' -f 'inputs[sha]=368b26f5a5e49d65cb042cbbc7b1f66df1404115' -f 'inputs[extra]=["/about.do"]'`

`extra` is a JSON list: an address ("/page.do?x=1"), or a list of steps (`[{"do":"goto","path":"/filters.do"},{"do":"click","sel":"#af_submit"}]`); `only` takes page and task keys. The pictures land in `2026-12-29-368b26f5/after/more-<run>/`.

