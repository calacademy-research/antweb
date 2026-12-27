# Release gate

`tools/release/gate.sh PR [--nightly-checked] [--daily-update-checked] [--daily-update-ended] [--no-review "reason"]` says whether a pull request may be merged to
master (which deploys production): one line per check, then GATE OPEN or GATE CLOSED. Claude runs it before every
merge and pastes the result into the pull request. It only reads the GitHub API (gh), the repository and the
production daily update status (checks 6 and 8, one request).

| # | Check | Passes when |
|---|---|---|
| 1 | tests | the Tests workflow (compile, unit tests) passed on the PR head |
| 2 | staging | the head was deployed to staging and its full e2e run (label full-e2e) finished; failures only as check 3 allows |
| 3 | known | every failure is in `tests/e2e/known-failures.toml` (test, reason, decided_by, decided, expires; at most 7 days) and no entry has expired |
| 4 | nightly | the PR changes no nightly code (`NIGHTLY_PATHS` in gate.py), or `--nightly-checked`: a staging nightly (or a by-hand run of the changed sets through schedule.do) of this commit ran clean and the morning tests passed |
| 5 | review | the latest Claude review is of the head and starts "No blocking issues", or `--no-review "reason"` |
| 6 | window | not between 04:45 Pacific and the end of today's daily update (read from `dailyUpdate.do?format=json`; at the latest 08:15). No run of today opens it before 05:15, read by the gate or by hand. The HTML form of the page has no date and never opens the window. If the status cannot be read, `--daily-update-ended` says a person read that the run that started today has ended (from 05:15). This is not `--daily-update-checked`: "not running" is also true before today's run starts |
| 7 | rollback | the PR text has a "Rollback:" line |
| 8 | daily | the daily update is not running on production: one GET of `dailyUpdate.do?format=json` (no sign-in; `ANTWEB_DAILY_UPDATE_URL` to read it elsewhere, for example through a tunnel). If it cannot be read (Cloudflare challenge, no network, an answer the gate does not know) the check says "unknown - check dailyUpdate.do by hand" and fails, unless `--daily-update-checked` says it was read by hand and is not running |
| 11 | testfirst | a PR that changes code brings a test that failed on the code before the change (below), or Brian's account commented `Test-first: exempt <head sha> (Brian <date>: <words>)` for the head. Docs, tests and the version files alone need nothing |
| 12 | class | the PR text has a line "Class: N, because ..." and N is the class the gate works out from the changed files (`CLASS_RULES` in gate.py), or higher; the checks of the higher of the two apply |
| 13 | agreed | the PR text has a line "Agreed by Brian: <date>, <his words>" |
| 14 | yes | class 3 only: a line "Brian's yes: <date>, <his words>" in the PR text or in a comment of a member or collaborator |
| 15 | defs | a PR that changes `src/**`, `web/**/*.jsp`, `web/**/*.js` or `api/**` has a line "Definitions:" naming "### " headings of `docs/definitions.md` (at the head), or "Definitions: none (no count, label, list or filter changes)"; an unknown name fails with the valid names; while the file does not exist the names are not checked |

The classes (Brian Fisher, 2026-12-23; `docs/runbook.md`, "Release gate and the three classes"): 1 DISPLAY, 2 RESULTS,
3 DATA; the highest class of any changed file. The gate prints the class and the files that decided it before the
checks. Class 2 and 3 pass check 2 only with the full run. Class 1 also passes it with the pull request's own quick run
(event pull_request, "quick run" in its e2e timing note) when the run's latest attempt began after the head was staged
and no other deploy came in between; not when the PR changes how the quick run chooses its tests (`E2E_SELECTION_FILES`).
The gate cannot read which areas a quick run covered (they are in the job summary only), so it takes only the run the
workflow itself chose from the PR's files. A Java file under src is judged by the changed lines of the PR's diff (and the unchanged lines GitHub shows next to them):
class 3 when a string there writes rows to a table that holds records, changes or removes structure, or writes to a
table the lines do not name (a String constant of the file, TABLE = "feedback", is read at the head); when GitHub
gives no patch (too large a diff) the whole file at the head is judged that way. Rows written to tables without records, and new empty tables or columns on them, are class 2.
A `db/upgrade/**.sql` is read too: only CREATE TABLE and ALTER TABLE ... ADD COLUMN / ADD KEY on tables outside
`RECORD_TABLES` make it class 2; anything else is class 3, with the statement that decided it.

After the merge: production deployed this commit (Deploy workflow, header commit), a read-only production smoke
run, and the next production nightly ran clean including set 5 (compute.log).

Decided by Brian Fisher, 2026-11-05 (claude/antweb-release-gate-draft.md in the project): Claude runs the gate by
hand for a week; then it becomes a required check on master (a repository setting; Brian's yes 2026-11-17).

## Test first (check 11; Brian Fisher, 2026-12-05)

Joe Russack (CAS) reviewed the pull requests since October: the tests went in with the fixes, so nothing showed that
a test would have caught its bug (#116 login from species pages, #258 the mount check, #264 merged with a failing
check, AntCat #1633 the API key button). The rule, adapted from the CAS dev-process skill (calacademy-research/cas-ai,
`skills/dev-process/bin/test_first.py`): write the test, watch it fail on the current code, then fix.

The **Test first** workflow (`.github/workflows/test-first.yaml`, every PR to master; no secrets) runs
`tools/release/test_first.py` on base (where the PR leaves master) and head:

- **Python unit tests** (`tests/unit/test_*.py`; as a script, or under pytest when the file defines test functions
  without a `__main__` block) and **Java tests** (`test/**/*Test.java`, with a MySQL 8.4): on a copy of base with the
  PR's test files, then on the head. A Java test that does not compile on base counts as red: it uses what the change
  adds.
- **e2e tests** (`tests/e2e/test_*.py`) need a site with the old code. Production never runs a PR's code (review of
  #427: a PR could change the workflow or the tests, and some GETs write). So: put master on staging, run the PR's
  e2e tests against it (Actions > End-to-end tests > Run workflow, branch = the PR's, full off), see the new or
  changed test fail, then stage the PR as usual. The gate finds that run itself: an e2e run of the head that failed
  in a test function the PR adds or changes, while staging had the tree of one of the newest 50 master commits. The
  annotations name a test without its file, so a test name that another e2e file also uses is no evidence: give a new
  test a name of its own.
- A new test that imports what the PR adds is red on base (an ImportError), as a Java test that does not compile on
  base: this shows the test needs the change, not that the old code was wrong.
- A test red on both sides could not run in the job (it needs a container this job lacks): "unjudged", listed, no
  evidence.

The only way past is a PR comment from Brian's GitHub account (`bpescador`), one line in his own words:
`Test-first: exempt <head sha, 7 or more characters> (Brian 2026-12-05: <why>)`. It counts only for that commit: a
later push needs a new comment (as check 4's `nightly-checked: <sha>`). Claude works through the same account and never writes that line
unless Brian gave the words in chat. The newest such comment counts until it is deleted: deleting it withdraws the
exemption.

Standing rules (Brian Fisher, 2026-12-06: "I agree with the Table so a YES to those rules", so that he is not asked
for a yes on every such PR):

| Case | Rule |
|---|---|
| Docs-only or tests-only PR | passes, no test needed |
| Dependabot PR that changes only dependency files (`api/*/requirements.txt`; `tests/e2e/requirements.txt` is tests-only anyway) | passes, no test needed; the Tests workflow and the security scan still run. Only while every commit is Dependabot's own (author Dependabot, committed and signed by GitHub): a commit pushed by anyone else (also "Update branch" on the PR page) ends the rule for that PR; "@dependabot rebase" keeps it |
| PR whose only new test is an end-to-end test | passes when an e2e run on staging failed in that test while staging had master's code |
| PR that changes the check itself (`tools/release/test_first.py`, the Test first workflow) | Brian's exemption comment, after reading the change |

The exemption rests on the author of the comment (`bpescador`). Claude works through the same account, so the control
is a convention: Claude writes the line only with Brian's words from chat, quoted in it.

A PR that was already open when the check (or a change to it) was merged has no Test first run for its head until a
commit is pushed to it, or it is closed and reopened.

The gate counts only the Test first runs of `.github/workflows/test-first.yaml` started by the pull request itself (not
a by-hand run, which takes any base). A PR that changes `tools/release/test_first.py` or that workflow produces its own
Test first result, so it passes check 11 only with Brian's exemption comment, written after reading the change.
Markdown counts as "not code" only at the top level and under `docs/`: Markdown elsewhere (`web/help/*.md`) is served
by the site.

Run the check by hand:
`python3 tools/release/test_first.py run --base $(git merge-base origin/master HEAD)` (add `--java` with a MySQL
container named mysql on the network given by `--java-network`).

## The gate as a GitHub check (2026-11-17)

`.github/workflows/release-gate.yaml` runs the gate and writes the commit status
`release-gate` on its head: green for GATE OPEN, red with the first failing check otherwise; the run's summary has
each PR's full output. It runs again on a finished Tests,
End-to-end tests, Deploy Staging, Claude review or Test first run of this repository (not of a fork's PR), every hour at :07 and at
04:46 Pacific; never on a pull request event itself (see below). A finished run of a PR's head gates only that PR; the hourly, 04:46 and manual
runs, and runs with no PR (Deploy Staging serves a merge of the staged head), gate every open PR
(`tools/release/gate_targets.py`, 2026-11-18: re-gating every PR on every event could reach the API's hourly limit).

- Check 2 asks that the PR's full e2e run started while staging had the PR's code: the last staging deploy before
  the run was of the head or of its `merge -s ours` staging commit (same files, the head's tree), and no deploy of
  other code started before the run ended. It passes a PR that
  changes only files outside the site (`NO_SITE_PATHS`: docs, unit tests, the production smoke and
  speed checks, the release tools, this workflow, and the place tools that are only run by hand (`HAND_RUN_PLACE_TOOLS`: `iso_states.py`,
  `build_iso3166_2.py`, the two ISO files, `country_rename.py`, `island_countries.py`, `place_fix.py`; a unit test checks
  that the daily place report imports or reads none of them); not the daily place report, which the
  host's cron runs and which writes to the database).
- Check 4: Claude writes a PR comment with the line `nightly-checked: <head sha>` once the staging nightly ran that
  commit clean (morning compute.log and tests read). It is tied to the sha: it never passes another commit. Only
  comments of members and collaborators count.
- Checks 6 and 8 depend on the time: a status stays as written until the next run (hourly, and at 04:46 Pacific),
  so Claude still runs the gate by hand at merge time.
- The workflow starts on finished runs (Tests, End-to-end tests, Deploy Staging, Claude review, Test first), hourly
  and by hand, never on a pull request event (2026-12-06: every `pull_request_target` run ended as startup_failure).
  Its file and the gate's code come from master, so a PR cannot change what writes its own status. No PR code runs
  in it. A change of a PR's text alone (the Rollback: line) is read by the next hourly run.
- Check 2 and the staging procedure: the PR is staged as `git checkout --detach <head>; git merge -s ours
  origin/staging`, a commit with the head's tree; the full e2e run is for the PR head (label full-e2e).
- Check 8 reads `dailyUpdate.do?format=json` through an SSH tunnel to production (the Deploy key, pinned host keys).
- The gate's code and the known-failures list come from master: a new known failure is merged in its own PR first.

By hand, the gate still runs as before (`python3 tools/release/gate.py N`), with `--nightly-checked` and
`--daily-update-checked` when those were read by hand, and `--daily-update-ended` inside 04:45 to 08:15 when
today's run was read as ended.
Tests: tests/unit/test_release_gate.py.

## A full run that failed only because of its tests

Brian Fisher, 26 Dec 2026: "when a correction changes only test files, only the failed and corrected tests are run
again". 11 of 21 full runs of 25 and 26 December had failed, several of them because a test, not the site, was out of date.

1. Correct the test, push. Staging keeps the site it has (or stage the new head: the same site).
2. `gh workflow run e2e.yaml --ref BRANCH -f correction_of=RUN_ID` (RUN_ID: the full run that failed). It takes minutes.
3. The gate accepts it for check 2 when, worked out again from GitHub: the full run was of an earlier commit of the
   branch and staging had that commit all the time; since then only files of `TEST_FILES` in `correction.py` changed; at
   most 10 tests failed; every failed and every corrected test ran again and passed on the same site.

Anything else changed (a page, a script, `conftest.py`, `antweb.py`, a recorded page): a full run.
