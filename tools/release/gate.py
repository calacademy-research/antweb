#!/usr/bin/env python3
"""Release gate: may this pull request be merged to master (which deploys production)?

    python3 tools/release/gate.py PR_NUMBER [--nightly-checked] [--daily-update-checked] [--daily-update-ended] [--no-review "reason"]

Prints one line per check and then GATE OPEN or GATE CLOSED (exit 0 or 1). Claude runs it before every merge
and pastes the result into the pull request. The checks (decided by Brian Fisher, 2026-11-05; docs in
tools/release/README.md):

 1. tests     The "Tests" workflow (compile, unit tests) passed on the PR head.
 2. staging   The FULL end-to-end run of the PR head finished while staging had the head's code (the last staging
              deploy before the run was of the head, or of the "merge -s ours" staging commit with the head's files:
              staging_had_head); a failed test is allowed only if check 3 lists it. A PR that changes only files outside the site (NO_SITE_PATHS:
              docs, unit tests, production smoke and speed checks, release tools, the place tools run only by hand)
              needs no staging run.
 3. known     Every failure of that run is in tests/e2e/known-failures.toml, and no entry there has expired.
 4. nightly   A PR that changes nightly code (NIGHTLY_PATHS) has run through a staging nightly: --nightly-checked,
              or a PR comment line "nightly-checked: <head sha>", says Claude read the morning compute.log for this
              commit and the morning tests passed.
 5. review    The latest Claude review comment is for the head commit and starts "No blocking issues";
              --no-review "reason" when there is none (for example, the review credit is used up).
 6. window    Not between 04:45 and the end of today's daily update (Brian Fisher, 2026-11-24: "the merge gate should
              have logic that makes sense"; before, a fixed clock closed it until 08:15 though the update ended at
              05:55). From 04:45 Pacific the gate is closed until dailyUpdate.do says the run that started today has
              ended (finished or failed), and at the latest until 08:15, when check 8 alone decides. When the page
              cannot be read inside the window (from Claude's workspace it cannot; the HTML form of the page has
              no date and never opens it), --daily-update-ended says a person read on dailyUpdate.do that the run
              that started today has ended; it opens the window from 05:15 on (the run starts at 05:00, so none
              has ended before). The same floor holds when the gate reads the status itself: no run of today
              opens the window before 05:15, so a scheduled run that fails at 05:03 waits until 05:15 too. It is not --daily-update-checked ("not running", true also before today's run
              starts). Without it the window stays closed until 08:15.
 7. rollback  The PR text has a "Rollback:" line.
 8. daily     The daily update is not running on production now (dailyUpdate.do?format=json, the latest run's state).
              When the page cannot be read (Cloudflare challenge, no network, unexpected answer) the check fails as
              "unknown - check dailyUpdate.do by hand"; --daily-update-checked (the page was read by hand) lets it pass.

 (Checks 9 and 10 run after a deploy: the production smoke run and the morning check, docs/runbook.md.)
11. testfirst A PR that changes code brings a test that FAILED on the code before the change (Brian Fisher, 2026-12-05,
              after Joe Russack's review): the "Test first" workflow passed on the head (tools/release/test_first.py:
              unit and Java tests red on base and green on the head), or an e2e run of the head failed in test
              functions the PR adds or changes while staging had master's code (a recent master commit's tree), or
              Brian's account commented "Test-first: exempt <head sha> (Brian <date>: <words>)". Docs, tests and the version
              files alone need nothing.

Read-only: it only reads the GitHub API (through the gh command line tool), the repository, and one GET of the
production daily update status (no sign-in).
"""
import argparse
import ast
import datetime as dt
import fnmatch
import importlib.util
import json
import os
import re
import subprocess
import sys
import tomllib
import urllib.error
import urllib.request
from pathlib import Path
from zoneinfo import ZoneInfo

REPO = "calacademy-research/antweb"
ROOT = Path(__file__).resolve().parents[2]
KNOWN_FAILURES = ROOT / "tests/e2e/known-failures.toml"
PACIFIC = ZoneInfo("America/Los_Angeles")
CLOSED_FROM, CLOSED_UNTIL = dt.time(4, 45), dt.time(8, 15)
REVIEW_MARKER = "<!-- claude-review -->"
REVIEW_BOT = "github-actions[bot]"   # the account the review workflow posts as
MAX_KNOWN_DAYS = 7
# Check 8. The JSON form needs no sign-in (DailyUpdateAction); the HTML page needs a curator login and, like every page,
# is behind Cloudflare's challenge, so the gate reads the JSON. ANTWEB_DAILY_UPDATE_URL points it elsewhere (for
# example an SSH tunnel to Tomcat's local port, http://127.0.0.1:18081/dailyUpdate.do?format=json).
DAILY_UPDATE_URL = os.environ.get("ANTWEB_DAILY_UPDATE_URL", "https://www.antweb.org/dailyUpdate.do?format=json")
DAILY_UPDATE_TIMEOUT = 20
UNKNOWN_DAILY = "unknown - check dailyUpdate.do by hand"

# Code the nightly run executes (UtilDataAction's sets, the Scheduler, the counts and lists it fills). A PR that
# changes one of these waits for a staging nightly (check 4): 2026-11-03 count check, 2026-11-04 subfamilies,
# 2026-11-06 set 4 past the pool's 60 minutes were all found that way.
NIGHTLY_PATHS = [
    "src/org/calacademy/antweb/util/UtilDataAction.java",
    "src/org/calacademy/antweb/util/Scheduler.java",
    "src/org/calacademy/antweb/util/SchedulerCall.java",
    "src/org/calacademy/antweb/home/*Count*Db.java",
    "src/org/calacademy/antweb/home/Place*Db.java",
    "src/org/calacademy/antweb/home/PlaceSpecimens.java",   # the Specimens of every place page (2026-12-24)
    "src/org/calacademy/antweb/home/PlaceTotals.java",
    "src/org/calacademy/antweb/home/GeolocaleDb.java",
    "src/org/calacademy/antweb/home/BioregionDb.java",
    "src/org/calacademy/antweb/home/MuseumDb.java",
    "src/org/calacademy/antweb/home/StatisticsDb.java",
    "src/org/calacademy/antweb/home/TaxonSetDb.java",
    "src/org/calacademy/antweb/home/TaxonDb.java",
    "src/org/calacademy/antweb/home/ParentRows.java",
    "src/org/calacademy/antweb/upload/SpecimenNameUpdate.java",
    "src/org/calacademy/antweb/upload/SpeciesListUploader.java",
    "src/org/calacademy/antweb/upload/SpeciesListUpload.java",
    "src/org/calacademy/antweb/upload/SpellingHistory*.java",
    "src/org/calacademy/antweb/upload/TaxonWorks*.java",
    "src/org/calacademy/antweb/ListView.java",
    "WEB-INF/struts-configDbAnt.xml",
]


# Files that are not part of the site: a PR that changes only these needs no staging run (check 2). Production smoke
# and speed checks, unit tests, docs and the release tools run on GitHub or by hand, never on the site. So do the place
# tools that are only ever run by hand (tested by tests/unit; review of #393): not the place report the host's cron runs
# every day (place_daily.py, place_corrections.py, coordinate_country.py, adm1_shape_map.csv, its skip file and the
# cron line), which writes to the database, so it keeps the staging run. tests/e2e is not here: e2e tests run against
# staging.
HAND_RUN_PLACE_TOOLS = ["iso_states.py", "build_iso3166_2.py", "iso3166_2.tsv", "iso3166_countries.tsv", "english_names.tsv", "country_rename.py",
                        "island_countries.py", "place_fix.py", "empty_states.py", "adm1_boxes_gadm.py"]
NO_SITE_PATHS = [
    "docs/*", "release-notes/*", "tools/release/*", "tests/unit/*", "tests/smoke/*",
    *("tools/place/" + f for f in HAND_RUN_PLACE_TOOLS),
    ".github/workflows/prod-*.yaml", ".github/workflows/release-gate.yaml",
]

# Check 4 by a PR comment: Claude writes a line "nightly-checked: <head sha>" once the staging nightly ran that commit
# clean (morning compute.log and tests read). Tied to the sha, so it never passes another commit (reviews of ae01dd6
# and c3e1f3c: a label could stay on a newer or an older head); only members and collaborators count.
NIGHTLY_MARK = re.compile(r"^nightly-checked:\s*([0-9a-f]{7,40})\b", re.M)
TRUSTED = {"OWNER", "MEMBER", "COLLABORATOR"}


# check 11 shares its rules (what is code, the exemption line, which files are e2e tests) with the Test first workflow
_spec = importlib.util.spec_from_file_location("test_first", Path(__file__).with_name("test_first.py"))
test_first = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(test_first)


# ---- the checks, as plain functions (tests/unit/test_release_gate.py) ----

def nightly_checked_by_comment(comments, head):
    """True when a member or collaborator wrote "nightly-checked: <sha>" for this head (the sha, or its first 7 or more
    characters)."""
    for c in comments:
        if c.get("author_association") not in TRUSTED:
            continue
        for m in NIGHTLY_MARK.finditer(c.get("body") or ""):
            if head.startswith(m.group(1)):
                return True
    return False


def e2e_while_staged(e2e_start, e2e_end, staging_runs, tree_of, head_tree):
    """True when staging had the head's code for the whole full e2e run: the newest staging deploy that finished before
    the run started deployed the head's tree and succeeded, and no deploy of another tree started before the run ended
    (reviews of 7c371b0 and bf87d37: a PR staged before or during the run would otherwise pass check 2 for another PR).
    A deploy of the head's own commit has the head's tree, so it counts the same way."""
    stamp = lambda r: r.get("updated_at") or r.get("created_at") or ""
    before = [r for r in staging_runs if r.get("status", "completed") == "completed" and stamp(r) <= e2e_start]
    if not before:
        return False
    last = max(before, key=stamp)
    if last.get("conclusion") != "success" or tree_of(last["head_sha"]) != head_tree:
        return False
    # deploys that ran into the test run: created before it ended and not finished when it started (review of 1832d16:
    # one created before the last finished but still running at the start)
    during = [r for r in staging_runs if r is not last and (r.get("created_at") or "") <= e2e_end
              and not (r.get("status", "completed") == "completed" and stamp(r) <= e2e_start)]
    return all(tree_of(r["head_sha"]) == head_tree for r in during)


def no_site_code(files):
    """True when every changed file is outside the site (NO_SITE_PATHS): staging has nothing to run."""
    top_md = lambda f: "/" not in f and f.endswith(".md")   # README.md and the like: top level only (review of bf87d37)
    return bool(files) and all(top_md(f) or any(fnmatch.fnmatch(f, p) for p in NO_SITE_PATHS) for f in files)


def staged_by_tree(head_tree, staging_runs, tree_of):
    """The successful Deploy Staging run whose commit has the PR head's tree, or None. Claude pushes a PR to staging as
    a "merge -s ours" commit on top of the staging branch: a different commit with the same files (the PR head's tree),
    so the run is never for the head's own sha (2026-11-17: check 2 was closed by hand on every PR)."""
    # the newest deploy of that tree decides: a failed redeploy after a good one is not passed (review of c3e1f3c)
    for run in sorted(staging_runs, key=lambda r: r.get("created_at") or "", reverse=True):
        if run.get("status", "completed") == "completed" and tree_of(run["head_sha"]) == head_tree:
            return run if run.get("conclusion") == "success" else None
    return None

def window_closed(now):
    """True between 04:45 and 08:15 Pacific, the hours in which the daily update usually runs."""
    t = now.astimezone(PACIFIC).time()
    return CLOSED_FROM <= t < CLOSED_UNTIL


def todays_update_ended(status, headers, text, now):
    """("ended" | "not ended" | "unread", detail) for today's (Pacific) daily update, from the status JSON.
    "ended": the newest run started today and has ended, finished or failed. "not ended": the answer says it is
    running, or that the newest run is not today's (today's has not started). "unread": anything the gate cannot
    read a date from (no JSON, a challenge, a login page, the HTML page, an unknown state): only then may a person's
    reading stand in. The date is the first 10 characters of "started", which DailyUpdateAction writes in Pacific
    local time without an offset (DailyUpdate.iso)."""
    state, detail = daily_update_state(status, headers, text)
    if state == "unknown":
        return "unread", detail
    if state == "running":
        return "not ended", detail
    try:
        runs = json.loads(text)["runs"]
    except (ValueError, KeyError, TypeError):
        return "unread", "the answer is not the status JSON, so it has no start date (only the JSON opens the window)"
    if not runs:
        return "not ended", "no daily update recorded yet: today's has not started"
    started = str(runs[0].get("started") or "")
    today = now.astimezone(PACIFIC).date().isoformat()
    # the run of the window: started today at or after 04:45. A run started by hand at 01:30 is today's by date,
    # but the scheduled 05:00 run is still to come (review of effb987)
    if started[:10] != today or started[11:16] < CLOSED_FROM.strftime("%H:%M"):
        return "not ended", f"today's daily update has not started (the latest started {started or 'unknown'} Pacific)"
    return "ended", detail


# The daily update starts at 05:00: no scheduled run of today has ended before 05:15 (both paths). The floor rests on
# the 05:00 run being listed as running by 05:15; when its row is written was not checked for this floor, so a row
# written later than that (Tomcat restarting at 05:00) is not covered: check 8 is the rest.
BY_HAND_FROM = dt.time(5, 15)


def window_check(now, fetch, ended_by_hand=False):
    """(ok, text) for check 6. Outside 04:45 to 08:15 Pacific: open. Inside: open only once today's daily update has
    ended; fetch() returns (status, headers, text) or raises. ended_by_hand (--daily-update-ended): a person read on
    dailyUpdate.do that the run that started today has ended; used only when the gate could not read the status
    itself ("unread"), and not before 05:15. It is a flag of its own: --daily-update-checked says "not running",
    which is also true before today's run starts."""
    if not window_closed(now):
        return True, "outside the daily update window (04:45 to 08:15 Pacific)"
    try:
        answer = fetch()
    except Exception as e:  # no network, DNS, timeout, proxy refusal: only the fetch, so a fault in the reading shows
        state, detail = "unread", f"no answer ({e.__class__.__name__}: {str(e)[:120]})"
    else:
        state, detail = todays_update_ended(*answer, now)
    early = now.astimezone(PACIFIC).time() < BY_HAND_FROM
    if state == "ended" and early:   # a run started by hand at 04:46 that ended at 04:55: the 05:00 run is still to come
        return False, f"04:45 to 08:15 Pacific: a run of today has ended ({detail}), but before 05:15 the 05:00 run is still to come"
    if state == "ended":
        return True, f"today's daily update has ended ({detail})"
    if state == "unread":
        if ended_by_hand and not early:
            return True, f"today's daily update has ended: read by hand (--daily-update-ended; here: {detail[:60]})"
        return False, (f"04:45 to 08:15 Pacific and the daily update status could not be read ({detail}); when "
                       "dailyUpdate.do shows that the run started today has ended, rerun with --daily-update-ended "
                       "(from 05:15) and, for check 8, --daily-update-checked; otherwise open at 08:15")
    return False, f"04:45 to 08:15 Pacific and today's daily update has not ended ({detail}); open when it ends, at the latest 08:15"


def daily_update_state(status, headers, text):
    """("running" | "not running" | "unknown", detail) from one answer of dailyUpdate.do (format=json, or the HTML page).

    Conservative: only an answer that clearly says the latest run is not running gives "not running"; anything else
    (a Cloudflare challenge, a login page, an error, a state the gate does not know, a run with no end) is "unknown"
    or "running"."""
    h = {str(k).lower(): str(v) for k, v in (headers or {}).items()}
    text = text or ""
    if h.get("cf-mitigated", "").lower() == "challenge" or any(
            t in text for t in ("Just a moment", "cf-chl", "challenge-platform")):
        return "unknown", f"Cloudflare challenge (HTTP {status})"
    if status != 200:
        return "unknown", f"HTTP {status}"
    try:
        data = json.loads(text)
    except ValueError:
        data = None
    if data is None:
        # the HTML page (util/dailyUpdate-body.jsp, DailyUpdateAction.runCard): the latest run's state is in
        # <p id="daily-update-state" data-state="running|ok|failed">
        m = re.search(r'<[^>]*\bid="daily-update-state"[^>]*>', text)
        if m:
            sm = re.search(r'\bdata-state="([a-z]+)"', m.group(0))
            state = sm.group(1) if sm else ""
        elif 'id="daily-update-none"' in text:
            return "not running", "no daily update recorded yet"
        else:
            return "unknown", "the answer is neither the daily update JSON nor its page (a login page?)"
        if state == "running":
            return "running", "the page says the daily update is running"
        if state in ("ok", "failed"):
            return "not running", f"latest daily update {'finished' if state == 'ok' else 'failed'} (page)"
        return "unknown", f"unexpected state {state!r} on the page"
    runs = data.get("runs") if isinstance(data, dict) else None
    if not isinstance(runs, list):
        return "unknown", "no runs list in the JSON"
    if not runs:
        return "not running", "no daily update recorded yet"
    run = runs[0]   # newest first (DailyUpdateAction.load)
    if not isinstance(run, dict):
        return "unknown", "unexpected run in the JSON"
    state, started, ended = run.get("state"), run.get("started"), run.get("ended")
    if state == "running":
        return "running", f"the daily update started {started} Pacific is running"
    if state == "ok" and ended:
        return "not running", f"latest daily update {started} to {ended} Pacific finished"
    if state == "failed":
        # a failed run has ended (or stopped with the server); merging does not race it
        return "not running", f"latest daily update (started {started} Pacific) failed, not running"
    return "unknown", f"unexpected state {state!r} (ended {ended!r}) in the JSON"


def fetch_daily_update(url=None):
    """One GET of the daily update status; (status, headers, text). Errors (no network, DNS, timeout) raise OSError."""
    req = urllib.request.Request(url or DAILY_UPDATE_URL, method="GET",
                                 headers={"User-Agent": "antweb-release-gate", "Accept": "application/json"})
    try:
        with urllib.request.urlopen(req, timeout=DAILY_UPDATE_TIMEOUT) as r:
            return r.status, dict(r.headers), r.read().decode("utf-8", "replace")
    except urllib.error.HTTPError as e:
        return e.code, dict(e.headers or {}), (e.read().decode("utf-8", "replace") if e.fp else "")


def once(fetch):
    """fetch() made once: the same answer, or the same exception, on every call (checks 6 and 8 share one GET)."""
    answer = []

    def get():
        if not answer:
            try:
                answer.append(fetch())
            except Exception as e:
                answer.append(e)
        if isinstance(answer[0], Exception):
            raise answer[0]
        return answer[0]
    return get


def daily_update_checks(now, fetch, ended_by_hand, checked_by_hand):
    """((ok, text) of check 6, (ok, text) of check 8) from one GET of the daily update status: each flag reaches its
    own check only (--daily-update-ended check 6, --daily-update-checked check 8)."""
    status = once(fetch)
    return window_check(now, status, ended_by_hand), daily_check(status, checked_by_hand)


def daily_check(fetch, checked_by_hand):
    """(ok, text) for check 8. fetch() returns (status, headers, text) or raises."""
    try:
        answer = fetch()
    except Exception as e:  # no network, DNS, timeout, proxy refusal: only the fetch, so a fault in the reading shows
        state, detail = "unknown", f"no answer ({e.__class__.__name__}: {str(e)[:120]})"
    else:
        state, detail = daily_update_state(*answer)
    if state == "running":
        return False, f"the daily update is running on production ({detail}); wait until it ends"
    if state == "not running":
        return True, detail
    if checked_by_hand:
        return True, f"{UNKNOWN_DAILY} ({detail}); passed with --daily-update-checked (read by hand)"
    return False, f"{UNKNOWN_DAILY} ({detail}); when it is not running, rerun with --daily-update-checked"


def safe_gh(find):
    """(what find() gives, None), or (None, why) when GitHub did not answer: a failed gh call is a failed check 11,
    not a gate that stops without output for the other checks (review of #427). Used for the red e2e run on staging
    and for a Dependabot PR's commits (pr_author)."""
    try:
        return find(), None
    except (subprocess.CalledProcessError, json.JSONDecodeError, OSError) as e:   # not KeyError, TypeError: our faults
        detail = (getattr(e, "stderr", None) or str(e)).strip().splitlines()
        return None, f"{type(e).__name__}: {detail[-1] if detail else ''}"[:200]


def pr_author(opener, fetch_commits):
    """(author, error) to judge check 11 by: the opener; for a Dependabot PR what test_first.bump_author makes of the
    PR's commits (fetch_commits: every page of pulls/N/commits), and why they could not be read (reviews of #431)."""
    if opener != test_first.DEPENDABOT:
        return opener, None
    commits, error = safe_gh(fetch_commits)
    return (None, error) if error else (test_first.bump_author(opener, commits), None)


def test_first_state(files, exempt_words, tf_runs, red_staging_run, e2e_error=None, author=None, lookup_error=None,
                     commits_error=None):
    """(ok, text) for check 11. exempt_words: Brian's words from his exemption comment, or None; tf_runs: the "Test
    first" runs of the head, oldest first; red_staging_run: an e2e run of the head that failed in the PR's changed e2e
    test functions while staging had master's code, or None; author: what pr_author gives; lookup_error: why the
    search for that e2e run could not be made; commits_error: why a Dependabot PR's commits could not be read."""
    if not test_first.needs_test(files, author):
        if test_first.needs_test(files):
            return True, "Dependabot bump of dependency files only: no test needed (standing rule, Brian 2026-12-06)"
        return True, "no code changed (docs, tests, version files): no test needed"
    if exempt_words:
        return True, f"exempt: {exempt_words}"
    if commits_error and not test_first.needs_test(files, test_first.DEPENDABOT):   # only where the rule could pass it
        return False, f"could not read the PR's commits for the Dependabot rule ({commits_error}); run the gate again"
    if e2e_error:
        return False, f"could not read the PR's e2e tests ({e2e_error}); fix them, or Brian's exemption comment"
    own = [f for f in files if f in test_first.CHECK_FILES]
    if own:
        return False, (f"changes the test-first check itself ({', '.join(own)}), whose run then proves nothing: "
                       "Brian's exemption comment after reading the change")
    # only the pull_request runs of the workflow file count (a workflow_dispatch run takes any base; review of f44ab47)
    tf_runs = [r for r in tf_runs if r.get("event") == "pull_request" and r.get("path") == test_first.CHECK_FILES[1]]
    done = [r for r in tf_runs if r.get("status") == "completed" and r.get("conclusion") != "cancelled"]
    if done and done[-1].get("conclusion") == "success":
        return True, f"Test first passed, run {done[-1]['id']}"
    if red_staging_run:
        return True, f"red on staging with master's code: e2e run {red_staging_run['id']}"
    if lookup_error:
        return False, f"could not look for a red e2e run on staging ({lookup_error}); run the gate again"
    if not done:
        return False, "no finished Test first run for the head"
    return False, (f"Test first {done[-1]['conclusion']} (run {done[-1]['id']}): add a test that fails on the code "
                   "before the change, or an e2e run while staging has master's code, or Brian's exemption comment")


def changed_e2e_functions(pr_files, content_of):
    """The test function names (the part after the last ::) that the PR adds or changes in tests/e2e/test_*.py, from
    each file's patch (GitHub's PR files list) and its text at the head (content_of(path))."""
    names = set()
    for f in pr_files:
        if f.get("status") not in ("added", "modified") or not fnmatch.fnmatch(f["filename"], test_first.E2E):
            continue
        lines = test_first.added_lines(f.get("patch") or "")
        names |= {i.rsplit("::", 1)[-1] for i in test_first.changed_test_functions(content_of(f["filename"]), lines)}
    return names


def safe_changed_e2e_functions(pr_files, content_of):
    """(names, error): changed_e2e_functions, with an unreadable file or a gh error as check 11's failure instead of a
    gate run that does not finish (review of 9791f9f)."""
    for f in pr_files:
        if f.get("status") in ("added", "modified") and fnmatch.fnmatch(f["filename"], test_first.E2E):
            try:
                ast.parse(content_of(f["filename"]))
            except Exception as e:   # SyntaxError, or the contents API failing
                return set(), f"{f['filename']}: {type(e).__name__}"
    return changed_e2e_functions(pr_files, content_of), None


def unique_e2e_names(names, pr_paths, root=ROOT):
    """The names that no other e2e file (of master's checkout at root) defines as a test: a failure annotation names a
    test without its file, so a repeated name cannot say which test failed (review of 6e798a6)."""
    others = set()
    for f in sorted(Path(root).glob("tests/e2e/test_*.py")):
        if str(f.relative_to(root)) in pr_paths:
            continue
        try:
            tree = ast.parse(f.read_text(encoding="utf-8", errors="replace"))
        except SyntaxError:
            continue
        others |= {n.name for n in ast.walk(tree) if isinstance(n, (ast.FunctionDef, ast.AsyncFunctionDef))}
    return {n for n in names if n not in others}


def red_on_base_staging(failed, changed_functions):
    """True when a failed e2e test is one the PR adds or changes. The run's annotations name tests without their file
    ("test_y", "TestX::test_y", "test_y[param]": review of #427), so they are matched by function name."""
    return any(n.split("[", 1)[0].rsplit("::", 1)[-1] in changed_functions for n in failed)


def has_rollback(body):
    return bool(re.search(r"(?im)^\W*rollback\W*:", body or ""))


def nightly_files(files):
    return [f for f in files if any(fnmatch.fnmatch(f, p) for p in NIGHTLY_PATHS)]


def review_state(comments, head_sha):
    """(ok, text) for the latest Claude review comment of the PR."""
    # only the review workflow's own comments (review of #330: anyone could post one in that form)
    reviews = [c for c in comments if (c.get("body") or "").startswith(REVIEW_MARKER)
               and (c.get("user") or {}).get("login") == REVIEW_BOT]
    if not reviews:
        return False, "no Claude review comment"
    body = reviews[-1]["body"]
    m = re.search(r"Automatic review of ([0-9a-f]{7,40})", body)
    if not m or not head_sha.startswith(m.group(1)):
        return False, f"the review is of {m.group(1) if m else 'an unknown commit'}, not the head {head_sha[:7]}"
    text = body[len(REVIEW_MARKER):].replace("### Claude review", "", 1).strip()
    # the verdict line, with or without bold (the review of #409 wrote "**No blocking issues**")
    if not text.lstrip("*_ ").startswith("No blocking issues"):
        return False, "the review lists blocking issues: " + text.splitlines()[0][:120]
    return True, f"no blocking issues ({head_sha[:7]})"


def read_known_failures(path=KNOWN_FAILURES):
    if not path.exists():
        return []
    return tomllib.loads(path.read_text()).get("failure", [])


def known_failure_problems(entries, today):
    """Entries that are incomplete, expired, or allowed for longer than MAX_KNOWN_DAYS."""
    problems = []
    for e in entries:
        name = e.get("test", "?")
        missing = [k for k in ("test", "reason", "decided_by", "decided", "expires") if not e.get(k)]
        if missing:
            problems.append(f"{name}: missing {', '.join(missing)}")
            continue
        decided, expires = e["decided"], e["expires"]
        # dates only (a TOML datetime is a date subclass and would break the comparisons; review of #330)
        if not all(isinstance(x, dt.date) and not isinstance(x, dt.datetime) for x in (decided, expires)):
            problems.append(f"{name}: decided and expires must be dates (YYYY-MM-DD)")
        elif decided > today:
            problems.append(f"{name}: decided in the future ({decided})")
        elif expires < today:
            problems.append(f"{name}: expired {expires}")
        elif (expires - decided).days > MAX_KNOWN_DAYS:
            problems.append(f"{name}: allowed for {(expires - decided).days} days (at most {MAX_KNOWN_DAYS})")
    return problems


def failed_tests(annotations):
    """The names of the failed tests of an e2e run, from its annotations ("e2e failed tests" notice, "e2e
    failure" errors)."""
    names = set()
    for a in annotations:
        title, msg = a.get("title") or "", a.get("message") or ""
        if title == "e2e failed tests":
            m = re.match(r"\d+ failed: (.*)", msg, re.S)
            if m:
                names.update(n.strip() for n in re.split(r"[,;]", m.group(1)) if n.strip())
        elif title == "e2e failure":
            names.add(msg.split(":", 1)[0].strip())
    return names


def unlisted(failed, entries):
    allowed = {e.get("test", "").split("::")[-1] for e in entries} | {e.get("test", "") for e in entries}
    return sorted(n for n in failed if n not in allowed and n.split("::")[-1] not in allowed)


# ---- GitHub ----

def gh(path):
    """One GET of the GitHub API."""
    out = subprocess.run(["gh", "api", path], capture_output=True, text=True, check=True).stdout
    return json.loads(out) if out.strip() else None


def gh_all(path, key=None):
    """Every page of a list (review of #330: one page of 100 missed files, comments and runs on large PRs). key: the
    list inside each page's object ("workflow_runs", "jobs"); None for a plain list."""
    out = subprocess.run(["gh", "api", "--paginate", path], capture_output=True, text=True, check=True).stdout
    items, dec, i = [], json.JSONDecoder(), 0
    while i < len(out):
        while i < len(out) and out[i].isspace():
            i += 1
        if i >= len(out):
            break
        page, i = dec.raw_decode(out, i)
        items += (page.get(key) or []) if key else (page or [])
    return items


def raw_file(path, ref):
    """A file's text at a commit."""
    return subprocess.run(["gh", "api", "-H", "Accept: application/vnd.github.raw", f"repos/{REPO}/contents/{path}?ref={ref}"],
                          capture_output=True, text=True, check=True).stdout


_TREES = {}


def tree_of(sha):
    """The commit's tree (one API call per commit, kept for the run)."""
    if sha not in _TREES:
        _TREES[sha] = gh(f"repos/{REPO}/commits/{sha}")["commit"]["tree"]["sha"]
    return _TREES[sha]


def staging_had_head(head, run):
    """Whether staging ran the head's code for the whole full e2e run (e2e_while_staged), from the last staging deploys:
    of the head itself or of its "merge -s ours" staging commit (the head's tree)."""
    staging_runs = gh(f"repos/{REPO}/actions/workflows/deploy-staging.yaml/runs?branch=staging&per_page={STAGING_HISTORY}")["workflow_runs"]
    return e2e_while_staged(run["created_at"], run.get("updated_at") or run["created_at"], staging_runs, tree_of, tree_of(head))


STAGING_HISTORY = 15   # staging deploys read for check 2 (the newest ones)


def runs_for(sha, name):
    runs = gh_all(f"repos/{REPO}/actions/runs?head_sha={sha}&per_page=100", "workflow_runs")
    return sorted([r for r in runs if r["name"] == name], key=lambda r: r["created_at"])


def annotations_of(run_id):
    out = []
    for job in gh_all(f"repos/{REPO}/actions/runs/{run_id}/jobs?per_page=100", "jobs"):
        out += gh_all(f"repos/{REPO}/check-runs/{job['id']}/annotations?per_page=100")
    return out


def full_e2e_run(sha):
    """The latest finished FULL e2e run of this commit and its annotations, or (None, [])."""
    for run in reversed(runs_for(sha, "End-to-end tests")):
        if run["status"] != "completed" or run["conclusion"] == "cancelled":
            continue
        notes = annotations_of(run["id"])
        if any((a.get("title") == "e2e timing" and (a.get("message") or "").startswith("full run")) for a in notes):
            return run, notes
    return None, []


def main(argv=None):
    ap = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    ap.add_argument("pr", type=int)
    ap.add_argument("--daily-update-checked", action="store_true",
                    help="dailyUpdate.do on production was read by hand: the daily update is not running (check 8)")
    ap.add_argument("--daily-update-ended", action="store_true",
                    help="dailyUpdate.do on production was read by hand: the run that started TODAY has ended "
                         "(check 6, inside 04:45 to 08:15 Pacific). Not the same as not running: before today's run "
                         "starts, the page shows yesterday's, ended")
    ap.add_argument("--nightly-checked", action="store_true",
                    help="the morning compute.log and morning tests were read for this commit (check 4); also: "
                         "dailyUpdate.do was read by hand and the daily update is not running (check 8)")
    ap.add_argument("--no-review", metavar="REASON", help="no Claude review, and why (check 5)")
    args = ap.parse_args(argv)

    pr = gh(f"repos/{REPO}/pulls/{args.pr}")
    head = pr["head"]["sha"]
    pr_files = gh_all(f"repos/{REPO}/pulls/{args.pr}/files?per_page=100")
    files = [f["filename"] for f in pr_files]
    results = []

    def check(n, name, ok, text):
        results.append(ok)
        print(f"{n} {name:9} {'PASS' if ok else 'FAIL'}  {text}")

    print(f"Release gate, PR #{args.pr} ({pr['title']}), head {head[:7]}, "
          f"{dt.datetime.now(PACIFIC):%Y-%m-%d %H:%M} Pacific")

    tests = runs_for(head, "Tests")
    check(1, "tests", bool(tests) and tests[-1]["conclusion"] == "success",
          f"Tests {tests[-1]['conclusion'] or tests[-1]['status']}" if tests else "no Tests run for the head")

    run, notes = full_e2e_run(head)
    failed = failed_tests(notes) if run else set()
    entries = read_known_failures()
    if no_site_code(files):
        check(2, "staging", True, "no site code changed (" + ", ".join(sorted({Path(f).parts[0] for f in files})[:4]) + "): no staging run needed")
    elif not run:
        check(2, "staging", False, "no finished full e2e run for the head (add the full-e2e label)")
    elif not staging_had_head(head, run):
        check(2, "staging", False, "the head was not on staging for its whole full e2e run, or that run is older than the last "
              f"{STAGING_HISTORY} staging deploys (stage it, then run the full e2e again)")
    else:
        # a failed run passes only with named failures that are all listed: a run that failed without naming its
        # tests (a crash, a collection error) never passes (review of #330)
        check(2, "staging", run["conclusion"] == "success" or (bool(failed) and not unlisted(failed, entries)),
              f"full e2e {run['conclusion']} ({len(failed)} failed), run {run['id']}")

    problems = known_failure_problems(entries, dt.date.today())
    rest = unlisted(failed, entries)
    check(3, "known", not problems and not rest,
          "; ".join(problems + [f"not listed: {', '.join(rest)}"] if rest else problems)
          or f"{len(entries)} known failures listed, none expired")

    nightly = nightly_files(files)
    comments = gh_all(f"repos/{REPO}/issues/{args.pr}/comments?per_page=100")
    if nightly and nightly_checked_by_comment(comments, head):
        args.nightly_checked = True   # "nightly-checked: <head sha>" in a PR comment
    check(4, "nightly", not nightly or args.nightly_checked,
          "no nightly code changed" if not nightly else
          ("nightly checked (--nightly-checked)" if args.nightly_checked else
           f"nightly code changed ({', '.join(Path(f).name for f in nightly[:4])}): wait for a staging nightly, "
           "then --nightly-checked or a PR comment \"nightly-checked: <sha>\""))

    if args.no_review:
        check(5, "review", True, f"no review: {args.no_review}")
    else:
        ok, text = review_state(comments, head)
        check(5, "review", ok, text)

    window, daily = daily_update_checks(dt.datetime.now(dt.timezone.utc), fetch_daily_update, args.daily_update_ended, args.daily_update_checked)
    check(6, "window", *window)

    check(7, "rollback", has_rollback(pr.get("body")), "Rollback: line found" if has_rollback(pr.get("body"))
          else "no 'Rollback:' line in the PR text")

    check(8, "daily", *daily)

    exempt_words = test_first.exemption_from_comments(comments, head)
    # the standing rule for Dependabot counts only when every commit is Dependabot's own
    author, commits_error = pr_author((pr.get("user") or {}).get("login"),
                                      lambda: gh_all(f"repos/{REPO}/pulls/{args.pr}/commits?per_page=100"))
    red_run, e2e_error, lookup_error = None, None, None
    if test_first.needs_test(files, author) and not exempt_words:
        changed_functions, e2e_error = safe_changed_e2e_functions(pr_files, lambda path: raw_file(path, head))
        changed_functions = unique_e2e_names(changed_functions, [f["filename"] for f in pr_files])

        def find_red_run():
            # "master's code": the tree of any of the newest master commits (master may move on after the PR branched)
            master_trees = {c["commit"]["tree"]["sha"] for c in gh(f"repos/{REPO}/commits?sha=master&per_page=50")}
            staging_runs = gh(f"repos/{REPO}/actions/workflows/deploy-staging.yaml/runs?branch=staging&per_page={STAGING_HISTORY}")["workflow_runs"]
            for e2e in reversed(runs_for(head, "End-to-end tests")):
                if e2e["status"] != "completed" or e2e["conclusion"] != "failure":
                    continue
                if any(e2e_while_staged(e2e["created_at"], e2e.get("updated_at") or e2e["created_at"], staging_runs,
                                        tree_of, t) for t in master_trees) \
                        and red_on_base_staging(failed_tests(annotations_of(e2e["id"])), changed_functions):
                    return e2e
            return None

        if changed_functions:
            red_run, lookup_error = safe_gh(find_red_run)
    check(11, "testfirst", *test_first_state(files, exempt_words, runs_for(head, "Test first"), red_run, e2e_error,
                                              author, lookup_error, commits_error))

    ok = all(results)
    print("GATE OPEN" if ok else "GATE CLOSED")
    return 0 if ok else 1


if __name__ == "__main__":
    sys.exit(main())
