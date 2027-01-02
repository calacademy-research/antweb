# Release 3a0f08e9

Pictures of www.antweb.org taken by a browser as a visitor (no login, GET requests only), before and after the release 3a0f08e998abbedf419bf1f413d28dc762ad5aba went live. For the review team: task tester, consistency auditor, layout critic.

### Before

No pictures yet.

Before the deploy only the changed pages are taken. For the fixed set and the tasks, the pictures before this release are the ones after the release before it: `2026-12-31-4cfdfcdf/after/`.

### After

No pictures yet.

### What the release changed

0 files changed.

### One more page or click

`gh api -X POST repos/calacademy-research/antweb/actions/workflows/prod-review-shots.yaml/dispatches -f ref=master -f 'inputs[label]=after' -f 'inputs[sha]=3a0f08e998abbedf419bf1f413d28dc762ad5aba' -f 'inputs[extra]=["/about.do"]'`

`extra` is a JSON list: an address ("/page.do?x=1"), or a list of steps (`[{"do":"goto","path":"/filters.do"},{"do":"click","sel":"#af_submit"}]`); `only` takes page and task keys. The pictures land in `2027-01-01-3a0f08e9/after/more-<run>/`.

